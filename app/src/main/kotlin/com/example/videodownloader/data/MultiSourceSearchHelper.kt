package com.example.videodownloader.data

import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

data class MultiSourceSearchResult<S, R>(
  val items: List<R>,
  val failedSources: List<S> = emptyList(),
  val failedLabels: List<String> = emptyList(),
)

/** Pure orchestration helpers for multi-source search selection, parallel fan-out, interleaving, and deduplication. */
object MultiSourceSearchHelper {
  const val DEFAULT_PER_SOURCE_TIMEOUT_MS = 10_000L

  fun <T> toggleSelection(
    current: Set<T>,
    toggled: T,
    autoValue: T,
  ): Set<T> {
    if (toggled == autoValue) return setOf(autoValue)
    val withoutAuto = current.filterTo(LinkedHashSet()) { it != autoValue }
    if (!withoutAuto.add(toggled)) {
      withoutAuto.remove(toggled)
    }
    return if (withoutAuto.isEmpty()) setOf(autoValue) else withoutAuto
  }

  fun <T> normalizeSelection(
    raw: Collection<T>,
    autoValue: T,
  ): Set<T> {
    if (raw.isEmpty() || autoValue in raw) return setOf(autoValue)
    return raw.toCollection(LinkedHashSet())
  }

  fun <T> formatSelectionSummary(
    selected: Set<T>,
    autoValue: T,
    labelOf: (T) -> String,
  ): String {
    val clean = normalizeSelection(selected, autoValue)
    if (autoValue in clean) return labelOf(autoValue)
    val list = clean.toList()
    return when (list.size) {
      1 -> labelOf(list[0])
      2 -> "${labelOf(list[0])}, ${labelOf(list[1])}"
      else -> "${labelOf(list[0])} +${list.size - 1}"
    }
  }

  fun <R> mergeRoundRobin(
    perSourceResults: List<List<R>>,
    dedupeKey: (R) -> String,
  ): List<R> {
    val seen = HashSet<String>()
    val merged = mutableListOf<R>()
    val maxLen = perSourceResults.maxOfOrNull { it.size } ?: 0
    for (index in 0 until maxLen) {
      for (bucket in perSourceResults) {
        if (index < bucket.size) {
          val item = bucket[index]
          val key = normalizeDedupeKey(dedupeKey(item))
          if (key.isEmpty() || seen.add(key)) {
            merged.add(item)
          }
        }
      }
    }
    return merged
  }

  fun normalizeDedupeKey(raw: String): String =
    raw
      .lowercase(Locale.US)
      .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
      .trim()

  suspend fun <S, R> searchInParallel(
    sources: List<S>,
    timeoutMs: Long = DEFAULT_PER_SOURCE_TIMEOUT_MS,
    labelOf: (S) -> String,
    dedupeKey: (R) -> String,
    fetch: suspend (S) -> List<R>,
  ): MultiSourceSearchResult<S, R> =
    coroutineScope {
      val outcomes =
        sources.map { source ->
          async {
            try {
              val fetched = withTimeoutOrNull(timeoutMs) { fetch(source) }
              if (fetched == null) {
                Triple(source, emptyList<R>(), true)
              } else {
                Triple(source, fetched, false)
              }
            } catch (e: CancellationException) {
              throw e
            } catch (_: Exception) {
              Triple(source, emptyList<R>(), true)
            }
          }
        }.awaitAll()

      val failedSources = mutableListOf<S>()
      val buckets = mutableListOf<List<R>>()
      outcomes.forEach { (source, items, failed) ->
        if (failed) {
          failedSources.add(source)
        } else {
          buckets.add(items)
        }
      }
      MultiSourceSearchResult(
        items = mergeRoundRobin(buckets, dedupeKey),
        failedSources = failedSources,
        failedLabels = failedSources.map(labelOf),
      )
    }
}

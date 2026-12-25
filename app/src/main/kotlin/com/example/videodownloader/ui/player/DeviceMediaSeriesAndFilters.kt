package com.example.videodownloader.ui.player

import java.util.Locale

enum class HubMediaFilter {
  ALL,
  NEW,
  UNWATCHED,
  LONGEST,
  SHORTEST,
}

data class SeriesGroup(
  val seriesKey: String,
  val displayTitle: String,
  val episodes: List<DeviceMediaItem>,
  val watchedCount: Int,
) {
  val totalCount: Int get() = episodes.size
}

/**
 * Pure Kotlin helper for grouping episodic files (e.g. `Show.S01E02`, `Anime EP 03`, `Сериал серия 4`)
 * and applying New / Unwatched / Duration filters in the Player Library Hub.
 */
object SeriesGrouper {
  private val EPISODE_PATTERNS =
    listOf(
      Regex("""(?i)[.\s_\-\[\(]+S\d{1,2}\s*E\d{1,3}(?:$|[.\s_\-\]\)])"""),
      Regex("""(?i)[.\s_\-\[\(]+\d{1,2}x\d{1,3}(?:$|[.\s_\-\]\)])"""),
      Regex("""(?i)[.\s_\-\[\(]+(?:EP|E|Episode|Серия|серия|Сер|выпуск)\.?\s*\d{1,3}(?:$|[.\s_\-\]\)])"""),
      // Anime release style: "Title - 04 [1080p]" or "Title - 12v2" (requires dash separator & <=3 digits).
      Regex("""(?i)\s+[-–—]\s*\d{1,3}(?:v\d)?(?:$|[.\s_\-\[\(])"""),
    )

  fun extractSeriesTitle(rawTitle: String): String? {
    val base = DeviceMediaFileHelper.baseNameWithoutExtension(rawTitle).trim()
    for (regex in EPISODE_PATTERNS) {
      val match = regex.find(base) ?: continue
      val prefix = base.substring(0, match.range.first)
        .replace(Regex("""[._]+"""), " ")
        .replace(Regex("""[\s\-–—]+$"""), "")
        .trim()
      if (prefix.length >= 2) return prefix
    }
    return null
  }

  fun extractSeriesKey(rawTitle: String): String? =
    extractSeriesTitle(rawTitle)?.lowercase(Locale.US)

  fun groupSeries(
    items: List<DeviceMediaItem>,
    watchedUris: Set<String>,
  ): List<SeriesGroup> {
    val buckets = linkedMapOf<String, Pair<String, MutableList<DeviceMediaItem>>>()
    for (item in items) {
      val seriesTitle = extractSeriesTitle(item.title) ?: continue
      val key = seriesTitle.lowercase(Locale.US)
      val existing = buckets[key]
      if (existing != null) {
        existing.second += item
      } else {
        buckets[key] = seriesTitle to mutableListOf(item)
      }
    }
    return buckets.entries
      .filter { it.value.second.size >= 2 }
      .map { (key, pair) ->
        val sortedEps = pair.second.sortedBy { it.title.lowercase(Locale.US) }
        val watched = sortedEps.count { it.contentUri in watchedUris }
        SeriesGroup(
          seriesKey = key,
          displayTitle = pair.first,
          episodes = sortedEps,
          watchedCount = watched,
        )
      }
      .sortedBy { it.displayTitle.lowercase(Locale.US) }
  }

  fun applyFilter(
    items: List<DeviceMediaItem>,
    filter: HubMediaFilter,
    watchedUris: Set<String>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<DeviceMediaItem> {
    val sevenDaysMs = 7L * 24L * 60L * 60L * 1_000L
    return when (filter) {
      HubMediaFilter.ALL -> items
      HubMediaFilter.NEW ->
        items.filter { it.dateAddedMs > 0L && (nowMs - it.dateAddedMs) <= sevenDaysMs }
          .sortedByDescending { it.dateAddedMs }
      HubMediaFilter.UNWATCHED -> items.filterNot { it.contentUri in watchedUris }
      HubMediaFilter.LONGEST -> items.sortedByDescending { it.durationMs }
      HubMediaFilter.SHORTEST -> items.sortedBy { if (it.durationMs > 0L) it.durationMs else Long.MAX_VALUE }
    }
  }
}

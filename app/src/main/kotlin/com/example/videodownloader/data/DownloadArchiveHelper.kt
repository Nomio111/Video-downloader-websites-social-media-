package com.example.videodownloader.data

import java.net.URI
import java.util.Locale

data class DuplicateUrlCheckResult(
  val newUrls: List<String>,
  val duplicateUrls: List<String>,
  val inQueueUrls: List<String>,
) {
  val hasDuplicates: Boolean
    get() = duplicateUrls.isNotEmpty() || inQueueUrls.isNotEmpty()

  val totalSkipped: Int
    get() = duplicateUrls.size + inQueueUrls.size
}

/** Pure helper for normalizing URLs and checking downloads against the completed archive and queue. */
object DownloadArchiveHelper {
  const val MAX_ARCHIVE_URLS = 2_000

  fun normalizeArchiveUrl(rawUrl: String): String {
    val stripped = UrlParser.stripTrackingParameters(rawUrl.trim())
    if (stripped.isEmpty()) return ""
    val withoutFragment = stripped.substringBefore('#')
    val uri = runCatching { URI(withoutFragment) }.getOrNull() ?: return withoutFragment.lowercase(Locale.US)
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return withoutFragment.lowercase(Locale.US)
    val host = uri.rawAuthority?.lowercase(Locale.US) ?: return withoutFragment.lowercase(Locale.US)
    val rawPath = uri.rawPath.orEmpty()
    val path =
      when {
        rawPath.length > 1 && rawPath.endsWith('/') -> rawPath.trimEnd('/')
        else -> rawPath
      }
    val query = uri.rawQuery?.takeIf { it.isNotEmpty() }?.let { "?$it" }.orEmpty()
    return "$scheme://$host$path$query"
  }

  fun checkBatch(
    candidates: List<String>,
    archive: Set<String>,
    activeAndQueued: Set<String>,
  ): DuplicateUrlCheckResult {
    val normalizedArchive = archive.mapTo(HashSet(archive.size)) { normalizeArchiveUrl(it) }
    val normalizedQueue = activeAndQueued.mapTo(HashSet(activeAndQueued.size)) { normalizeArchiveUrl(it) }
    val newUrls = mutableListOf<String>()
    val duplicateUrls = mutableListOf<String>()
    val inQueueUrls = mutableListOf<String>()
    candidates.forEach { url ->
      val key = normalizeArchiveUrl(url)
      when {
        key.isEmpty() -> Unit
        key in normalizedQueue -> inQueueUrls.add(url)
        key in normalizedArchive -> duplicateUrls.add(url)
        else -> newUrls.add(url)
      }
    }
    return DuplicateUrlCheckResult(
      newUrls = newUrls,
      duplicateUrls = duplicateUrls,
      inQueueUrls = inQueueUrls,
    )
  }

  fun addToArchive(
    existing: Set<String>,
    vararg rawUrls: String?,
  ): Set<String> {
    val ordered = LinkedHashSet<String>(existing.size + rawUrls.size)
    ordered.addAll(existing)
    rawUrls.forEach { raw ->
      if (!raw.isNullOrBlank()) {
        val key = normalizeArchiveUrl(raw)
        if (key.isNotEmpty()) {
          ordered.remove(key)
          ordered.add(key)
        }
      }
    }
    while (ordered.size > MAX_ARCHIVE_URLS) {
      val iter = ordered.iterator()
      if (!iter.hasNext()) break
      iter.next()
      iter.remove()
    }
    return ordered
  }
}

package com.example.videodownloader.data

import com.example.videodownloader.ui.main.HistoryMediaFilter

enum class HistorySortOrder {
  NEWEST,
  OLDEST,
  LARGEST,
  NAME,
}

enum class HistorySizeFilter(val minBytes: Long) {
  ANY(0L),
  OVER_50_MB(50L * 1024L * 1024L),
  OVER_200_MB(200L * 1024L * 1024L),
}

enum class HistoryDateFilter {
  ANY,
  LAST_7_DAYS,
  OLDER_THAN_30_DAYS,
}

data class StorageBreakdown(
  val videoBytes: Long = 0L,
  val audioBytes: Long = 0L,
  val booksBytes: Long = 0L,
  val subtitlesBytes: Long = 0L,
  val otherBytes: Long = 0L,
  val cacheBytes: Long = 0L,
  val totalItems: Int = 0,
  val subtitleCount: Int = 0,
) {
  val totalMediaBytes: Long
    get() = videoBytes + audioBytes + booksBytes + subtitlesBytes + otherBytes

  val grandTotalBytes: Long
    get() = totalMediaBytes + cacheBytes
}

/** Pure helpers for downloaded media storage analytics, cleanup selection, and history sorting/filtering. */
object StorageCleanupHelper {
  const val MILLIS_PER_DAY = 86_400_000L
  val OLDER_THAN_DAY_OPTIONS: List<Int> = listOf(7, 14, 30, 90)

  private val BOOK_EXTENSIONS = setOf("epub", "pdf", "fb2", "mobi", "azw", "azw3", "djvu", "cbz", "cbr")
  private val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "sub", "lrc")
  private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "flv")
  private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "opus", "ogg", "flac", "wav", "aac")

  fun isBookItem(item: DownloadedItem): Boolean {
    val mime = item.mimeType.lowercase()
    val ext = item.fileName.substringAfterLast('.', "").lowercase()
    return mime.contains("epub") ||
      mime.contains("pdf") ||
      mime.contains("fictionbook") ||
      mime.contains("mobipocket") ||
      mime.contains("x-cbz") ||
      mime.contains("x-cbr") ||
      mime.contains("comicbook") ||
      ext in BOOK_EXTENSIONS
  }

  fun isSubtitleItem(item: DownloadedItem): Boolean {
    val mime = item.mimeType.lowercase()
    val ext = item.fileName.substringAfterLast('.', "").lowercase()
    return mime.contains("subrip") ||
      mime == "text/vtt" ||
      mime.contains("x-ssa") ||
      mime.contains("x-ass") ||
      ext in SUBTITLE_EXTENSIONS
  }

  fun subtitleItems(items: List<DownloadedItem>): List<DownloadedItem> =
    items.filter(::isSubtitleItem)

  fun computeBreakdown(
    items: List<DownloadedItem>,
    cacheBytes: Long,
  ): StorageBreakdown {
    var video = 0L
    var audio = 0L
    var books = 0L
    var subtitles = 0L
    var subtitleCount = 0
    var other = 0L
    items.forEach { item ->
      val size = item.sizeBytes.coerceAtLeast(0L)
      val mime = item.mimeType.lowercase()
      val ext = item.fileName.substringAfterLast('.', "").lowercase()
      when {
        isSubtitleItem(item) -> {
          subtitles += size
          subtitleCount++
        }
        isBookItem(item) -> books += size
        mime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> video += size
        mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> audio += size
        else -> other += size
      }
    }
    return StorageBreakdown(
      videoBytes = video,
      audioBytes = audio,
      booksBytes = books,
      subtitlesBytes = subtitles,
      otherBytes = other,
      cacheBytes = cacheBytes.coerceAtLeast(0L),
      totalItems = items.size,
      subtitleCount = subtitleCount,
    )
  }

  fun itemsOlderThanDays(
    items: List<DownloadedItem>,
    days: Int,
    nowMs: Long,
  ): List<DownloadedItem> {
    if (days <= 0) return emptyList()
    val cutoffMs = nowMs - days * MILLIS_PER_DAY
    return items.filter { it.dateAddedMs > 0L && it.dateAddedMs <= cutoffMs }
  }

  fun availableFolders(items: List<DownloadedItem>): List<String> =
    items
      .map { it.savedLocation.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .sortedWith(String.CASE_INSENSITIVE_ORDER)

  fun filterAndSort(
    items: List<DownloadedItem>,
    mediaFilter: HistoryMediaFilter,
    searchQuery: String,
    sortOrder: HistorySortOrder,
    sizeFilter: HistorySizeFilter,
    dateFilter: HistoryDateFilter,
    folderFilter: String?,
    nowMs: Long,
  ): List<DownloadedItem> {
    val q = searchQuery.trim()
    val sevenDaysAgo = nowMs - 7L * MILLIS_PER_DAY
    val thirtyDaysAgo = nowMs - 30L * MILLIS_PER_DAY
    val folderTarget = folderFilter?.takeIf { it.isNotBlank() }

    val filtered =
      items.filter { item ->
        if (!mediaFilter.matches(item)) return@filter false
        if (q.isNotEmpty() && !item.fileName.contains(q, ignoreCase = true) && !item.savedLocation.contains(q, ignoreCase = true)) {
          return@filter false
        }
        if (sizeFilter != HistorySizeFilter.ANY && item.sizeBytes < sizeFilter.minBytes) {
          return@filter false
        }
        if (folderTarget != null && !item.savedLocation.equals(folderTarget, ignoreCase = true)) {
          return@filter false
        }
        when (dateFilter) {
          HistoryDateFilter.ANY -> true
          HistoryDateFilter.LAST_7_DAYS -> item.dateAddedMs > 0L && item.dateAddedMs >= sevenDaysAgo
          HistoryDateFilter.OLDER_THAN_30_DAYS -> item.dateAddedMs > 0L && item.dateAddedMs <= thirtyDaysAgo
        }
      }

    return when (sortOrder) {
      HistorySortOrder.NEWEST -> filtered.sortedWith(compareByDescending<DownloadedItem> { it.dateAddedMs }.thenBy { it.fileName.lowercase() })
      HistorySortOrder.OLDEST -> filtered.sortedWith(compareBy<DownloadedItem> { if (it.dateAddedMs <= 0L) Long.MAX_VALUE else it.dateAddedMs }.thenBy { it.fileName.lowercase() })
      HistorySortOrder.LARGEST -> filtered.sortedWith(compareByDescending<DownloadedItem> { it.sizeBytes }.thenBy { it.fileName.lowercase() })
      HistorySortOrder.NAME -> filtered.sortedBy { it.fileName.lowercase() }
    }
  }
}

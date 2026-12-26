package com.example.videodownloader.data

import com.example.videodownloader.ui.main.HistoryMediaFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageCleanupHelperTest {

  private val nowMs = 1_760_000_000_000L
  private val dayMs = StorageCleanupHelper.MILLIS_PER_DAY
  private val mb = 1024L * 1024L

  private val sampleItems =
    listOf(
      DownloadedItem(
        id = "1",
        fileName = "zeta_movie.mp4",
        contentUri = "content://1",
        mimeType = "video/mp4",
        sizeBytes = 250L * mb,
        savedLocation = "Movies/VideoDownloader",
        dateAddedMs = nowMs - 40L * dayMs,
      ),
      DownloadedItem(
        id = "2",
        fileName = "alpha_track.mp3",
        contentUri = "content://2",
        mimeType = "audio/mpeg",
        sizeBytes = 10L * mb,
        savedLocation = "Music/VideoDownloader",
        dateAddedMs = nowMs - 2L * dayMs,
      ),
      DownloadedItem(
        id = "3",
        fileName = "beta_clip.mp4",
        contentUri = "content://3",
        mimeType = "video/mp4",
        sizeBytes = 80L * mb,
        savedLocation = "Movies/VideoDownloader/Clips",
        dateAddedMs = nowMs - 10L * dayMs,
      ),
      DownloadedItem(
        id = "4",
        fileName = "gamma_book.epub",
        contentUri = "content://4",
        mimeType = "application/epub+zip",
        sizeBytes = 5L * mb,
        savedLocation = "Download/VideoDownloader",
        dateAddedMs = 0L,
      ),
    )

  @Test
  fun computeBreakdown_aggregatesByCategoryAndCache() {
    val withSubtitleAndGif =
      sampleItems +
        listOf(
          DownloadedItem(
            id = "5",
            fileName = "movie_ru.srt",
            contentUri = "content://5",
            mimeType = "application/x-subrip",
            sizeBytes = 2L * mb,
            savedLocation = "Movies/VideoDownloader",
          ),
          DownloadedItem(
            id = "6",
            fileName = "funny.gif",
            contentUri = "content://6",
            mimeType = "image/gif",
            sizeBytes = 3L * mb,
            savedLocation = "Pictures/VideoDownloader",
          ),
        )
    val breakdown = StorageCleanupHelper.computeBreakdown(withSubtitleAndGif, cacheBytes = 15L * mb)
    assertEquals(330L * mb, breakdown.videoBytes)
    assertEquals(10L * mb, breakdown.audioBytes)
    assertEquals(5L * mb, breakdown.booksBytes)
    assertEquals(2L * mb, breakdown.subtitlesBytes)
    assertEquals(1, breakdown.subtitleCount)
    assertEquals(3L * mb, breakdown.otherBytes)
    assertEquals(15L * mb, breakdown.cacheBytes)
    assertEquals(350L * mb, breakdown.totalMediaBytes)
    assertEquals(365L * mb, breakdown.grandTotalBytes)
    assertEquals(6, breakdown.totalItems)
    assertEquals(listOf("5"), StorageCleanupHelper.subtitleItems(withSubtitleAndGif).map { it.id })
  }

  @Test
  fun itemsOlderThanDays_excludesUnknownDates() {
    val older30 = StorageCleanupHelper.itemsOlderThanDays(sampleItems, days = 30, nowMs = nowMs)
    assertEquals(listOf("1"), older30.map { it.id })

    val older7 = StorageCleanupHelper.itemsOlderThanDays(sampleItems, days = 7, nowMs = nowMs)
    assertEquals(setOf("1", "3"), older7.map { it.id }.toSet())
  }

  @Test
  fun availableFolders_returnsSortedDistinctLocations() {
    assertEquals(
      listOf(
        "Download/VideoDownloader",
        "Movies/VideoDownloader",
        "Movies/VideoDownloader/Clips",
        "Music/VideoDownloader",
      ),
      StorageCleanupHelper.availableFolders(sampleItems),
    )
  }

  @Test
  fun filterAndSort_supportsAllSortOrdersAndFilters() {
    val byLargest =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.LARGEST,
        HistorySizeFilter.ANY,
        HistoryDateFilter.ANY,
        null,
        nowMs,
      )
    assertEquals(listOf("1", "3", "2", "4"), byLargest.map { it.id })

    val byName =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.NAME,
        HistorySizeFilter.ANY,
        HistoryDateFilter.ANY,
        null,
        nowMs,
      )
    assertEquals(listOf("2", "3", "4", "1"), byName.map { it.id })

    val byOldest =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.OLDEST,
        HistorySizeFilter.ANY,
        HistoryDateFilter.ANY,
        null,
        nowMs,
      )
    assertEquals(listOf("1", "3", "2", "4"), byOldest.map { it.id })

    val over200 =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.NEWEST,
        HistorySizeFilter.OVER_200_MB,
        HistoryDateFilter.ANY,
        null,
        nowMs,
      )
    assertEquals(listOf("1"), over200.map { it.id })

    val last7d =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.NEWEST,
        HistorySizeFilter.ANY,
        HistoryDateFilter.LAST_7_DAYS,
        null,
        nowMs,
      )
    assertEquals(listOf("2"), last7d.map { it.id })

    val byFolder =
      StorageCleanupHelper.filterAndSort(
        sampleItems,
        HistoryMediaFilter.ALL,
        "",
        HistorySortOrder.NEWEST,
        HistorySizeFilter.ANY,
        HistoryDateFilter.ANY,
        "Movies/VideoDownloader/Clips",
        nowMs,
      )
    assertEquals(listOf("3"), byFolder.map { it.id })
  }
}

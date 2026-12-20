package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMediaLibraryHelperTest {

  private fun item(
    uri: String,
    title: String,
    folder: String,
    addedMs: Long,
    durMs: Long = 120_000L,
    isAudio: Boolean = false,
  ) =
    DeviceMediaItem(
      id = uri,
      title = title,
      contentUri = uri,
      mimeType = if (isAudio) "audio/mpeg" else "video/mp4",
      sizeBytes = 1024L,
      durationMs = durMs,
      dateAddedMs = addedMs,
      folderName = folder,
      folderKey = folder.lowercase(),
      isAudio = isAudio,
    )

  @Test
  fun extractFolderName_prefersBucketThenRelativePathThenFallback() {
    assertEquals("Telegram", DeviceMediaLibraryHelper.extractFolderName("Telegram", "Movies/Telegram/", "Fallback"))
    assertEquals("VideoDownloader", DeviceMediaLibraryHelper.extractFolderName(null, "Movies/VideoDownloader/", "Fallback"))
    assertEquals("Fallback", DeviceMediaLibraryHelper.extractFolderName("  ", "", "Fallback"))
  }

  @Test
  fun groupByFolder_sortsMarksNewBadgeAndFiltersBySearch() {
    val now = 1_000_000_000L
    val oldTs = now - DeviceMediaLibraryHelper.NEW_BADGE_WINDOW_MS - 10_000L
    val freshTs = now - 3_600_000L
    val items =
      listOf(
        item("u1", "ep1.mp4", "Telegram", oldTs),
        item("u2", "ep2.mp4", "Telegram", oldTs),
        item("u3", "clip.mp4", "Screenshots", freshTs),
        item("u4", "op.mp4", "3.anime", oldTs),
      )

    val byName = DeviceMediaLibraryHelper.groupByFolder(items, now, PlayerFolderSortOrder.NAME_ASC)
    assertEquals(listOf("3.anime", "Screenshots", "Telegram"), byName.map { it.displayName })
    assertFalse(byName[0].hasNewItems)
    assertTrue(byName[1].hasNewItems)
    assertFalse(byName[2].hasNewItems)

    val byCount = DeviceMediaLibraryHelper.groupByFolder(items, now, PlayerFolderSortOrder.COUNT_DESC)
    assertEquals("Telegram", byCount.first().displayName)

    val byRecent = DeviceMediaLibraryHelper.groupByFolder(items, now, PlayerFolderSortOrder.RECENT_DESC)
    assertEquals("Screenshots", byRecent.first().displayName)

    val searched = DeviceMediaLibraryHelper.groupByFolder(items, now, searchQuery = "anime")
    assertEquals(1, searched.size)
    assertEquals("3.anime", searched.first().displayName)
  }

  @Test
  fun recentItemsAndResumeProgress_workCorrectly() {
    val now = 10_000_000_000L
    val old = item("u1", "old.mp4", "Download", now - DeviceMediaLibraryHelper.RECENT_WINDOW_MS - 5000L)
    val recent = item("u2", "new.mp4", "Download", now - 10_000L)
    val recents = DeviceMediaLibraryHelper.recentItems(listOf(old, recent), now)
    assertEquals(listOf("u2"), recents.map { it.contentUri })

    assertEquals(0f, DeviceMediaLibraryHelper.computeResumeProgressFraction(0L, 100_000L), 0.001f)
    assertEquals(0f, DeviceMediaLibraryHelper.computeResumeProgressFraction(50_000L, 0L), 0.001f)
    assertEquals(0.5f, DeviceMediaLibraryHelper.computeResumeProgressFraction(50_000L, 100_000L), 0.001f)
    assertEquals(1.0f, DeviceMediaLibraryHelper.computeResumeProgressFraction(200_000L, 100_000L), 0.001f)
  }

  @Test
  fun playlistCrudHelpers_createAddRemoveRenameDelete() {
    val step1 = DeviceMediaLibraryHelper.createPlaylist(emptyList(), "Anime", listOf("u1"), id = "p1", nowMs = 100L)
    assertEquals(1, step1.size)
    assertEquals("Anime", step1[0].name)

    val step2 = DeviceMediaLibraryHelper.addItemsToPlaylist(step1, "p1", listOf("u1", "u2"))
    assertEquals(listOf("u1", "u2"), step2[0].itemUris)

    val step3 = DeviceMediaLibraryHelper.renamePlaylist(step2, "p1", "Favorites")
    assertEquals("Favorites", step3[0].name)

    val step4 = DeviceMediaLibraryHelper.removeItemFromPlaylist(step3, "p1", "u1")
    assertEquals(listOf("u2"), step4[0].itemUris)

    val step5 = DeviceMediaLibraryHelper.deletePlaylist(step4, "p1")
    assertTrue(step5.isEmpty())
  }
}

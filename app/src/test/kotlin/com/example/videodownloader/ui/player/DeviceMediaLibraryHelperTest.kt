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
  fun continueWatchingVideos_prioritizesMruThenSavedPositionsThenRecent() {
    val v1 = item("u1", "oldest.mp4", "Download", addedMs = 100L)
    val v2 = item("u2", "middle.mp4", "Download", addedMs = 200L)
    val v3 = item("u3", "newest.mp4", "Download", addedMs = 300L)
    val v4 = item("u4", "watched.mp4", "Download", addedMs = 50L)
    val v5 = item("u5", "resumed.mp4", "Download", addedMs = 60L)

    val ordered =
      DeviceMediaLibraryHelper.continueWatchingVideos(
        allVideos = listOf(v1, v2, v3, v4, v5),
        recentWatchedUris = listOf("u4", "missing", "u4", "u2"),
        savedPositions = mapOf("u5" to 10_000L, "u2" to 5_000L, "u1" to 2_000L),
        positionUpdatedAtMs = mapOf("u5" to 900L, "u1" to 1_200L, "u2" to 500L),
        maxCount = 4,
      )
    assertEquals(listOf("u4", "u2", "u1", "u5"), ordered.map { it.contentUri })

    val fallbackOnly =
      DeviceMediaLibraryHelper.continueWatchingVideos(
        allVideos = listOf(v1, v2, v3),
        recentWatchedUris = emptyList(),
        savedPositions = emptyMap(),
        maxCount = 10,
      )
    assertEquals(listOf("u3", "u2", "u1"), fallbackOnly.map { it.contentUri })

    val excluded =
      DeviceMediaLibraryHelper.continueWatchingVideos(
        allVideos = listOf(v1, v2, v3, v4),
        recentWatchedUris = listOf("u4", "u2"),
        savedPositions = mapOf("u1" to 2_000L),
        excludedUris = setOf("u4", "u1"),
        maxCount = 10,
      )
    assertEquals(listOf("u2", "u3"), excluded.map { it.contentUri })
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

  @Test
  fun mergeAndDedupe_andRecentItems_removeFileProviderAndPrimaryUriDuplicates() {
    val now = 10_000_000_000L
    val mediaStoreVideo =
      DeviceMediaItem(
        id = "ms-42",
        title = "clip.mp4",
        contentUri = "content://media/external/video/media/42",
        mimeType = "video/mp4",
        sizeBytes = 5_000_000L,
        durationMs = 60_000L,
        dateAddedMs = now - 5_000L,
        folderName = "VideoDownloader",
        folderKey = "videodownloader",
        isAudio = false,
      )
    val fileProviderCopy =
      mediaStoreVideo.copy(
        id = "fp-42",
        contentUri = "content://com.example.videodownloader.fileprovider/movies/clip.mp4",
        durationMs = 0L,
        dateAddedMs = now - 4_000L,
      )
    val externalPrimaryCopy =
      mediaStoreVideo.copy(
        id = "ep-42",
        contentUri = "content://media/external_primary/video/media/42",
        durationMs = 0L,
        dateAddedMs = now - 3_000L,
      )
    val otherVideo =
      mediaStoreVideo.copy(
        id = "ms-99",
        title = "clip.mp4",
        contentUri = "content://media/external/video/media/99",
        sizeBytes = 9_999_999L,
        dateAddedMs = now - 2_000L,
      )

    val merged = DeviceMediaLibraryHelper.mergeAndDedupe(listOf(mediaStoreVideo), listOf(fileProviderCopy, externalPrimaryCopy, otherVideo))
    assertEquals(listOf("content://media/external/video/media/99", "content://media/external/video/media/42"), merged.map { it.contentUri })
    // Kept primary MediaStore entry with real durationMs
    assertEquals(60_000L, merged.last().durationMs)

    val recents = DeviceMediaLibraryHelper.recentItems(listOf(mediaStoreVideo, fileProviderCopy, externalPrimaryCopy, otherVideo), now)
    assertEquals(2, recents.size)
  }

  @Test
  fun sanitizeRenamedFileName_preservesExtensionAndStripsIllegalChars() {
    assertEquals("MyClip.mp4", DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "My/Clip"))
    assertEquals("My Clip.mp4", DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "My Clip"))
    assertEquals("Custom.mkv", DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "Custom.mkv"))
    assertEquals("Spider-Man.2.mp4", DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "Spider-Man.2"))
    assertEquals("Dr.House.mp4", DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "Dr.House"))
    assertEquals(null, DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "VID_001.mp4"))
    assertEquals(null, DeviceMediaFileHelper.sanitizeRenamedFileName("VID_001.mp4", "   ///:*?   "))
    assertEquals("VID_001", DeviceMediaFileHelper.baseNameWithoutExtension("VID_001.mp4"))
  }
}

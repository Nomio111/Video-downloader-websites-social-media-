package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFolderHelperTest {

  @Test
  fun formatSafTreeFolderLabelDecodesPrimaryAndSdVolumes() {
    assertEquals(
      "Download/MyVideos",
      DownloadFolderHelper.formatSafTreeFolderLabel(
        "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FMyVideos",
      ),
    )
    assertEquals(
      "Internal storage",
      DownloadFolderHelper.formatSafTreeFolderLabel(
        "content://com.android.externalstorage.documents/tree/primary%3A",
      ),
    )
    assertEquals(
      "Storage (1A2B-3C4D)/Movies/Clips",
      DownloadFolderHelper.formatSafTreeFolderLabel(
        "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3AMovies%2FClips",
      ),
    )
    assertEquals(
      "Storage (1A2B-3C4D)",
      DownloadFolderHelper.formatSafTreeFolderLabel(
        "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3A",
      ),
    )
    assertEquals("Custom folder", DownloadFolderHelper.formatSafTreeFolderLabel(""))
    assertEquals("Custom folder", DownloadFolderHelper.formatSafTreeFolderLabel("not-a-tree-uri"))
  }

  @Test
  fun isVisibleMediaDocumentFiltersDirectoriesPartialAndZeroByteFiles() {
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("clip.mp4", "video/mp4", 1024L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("track.m4a", null, 512L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("audio.mp3", "application/octet-stream", 256L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("novel.epub", "application/epub+zip", 102400L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("manga_ch1.pdf", "application/pdf", 204800L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("manga_ch1.cbz", null, 307200L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("funny_cat.gif", "image/gif", 150_000L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("reaction.gif", null, 50_000L))

    assertFalse(DownloadFolderHelper.isVisibleMediaDocument("Subfolder", "vnd.android.document/directory", 4096L))
    assertFalse(DownloadFolderHelper.isVisibleMediaDocument("clip.mp4.part", "video/mp4", 2048L))
    assertFalse(DownloadFolderHelper.isVisibleMediaDocument(".hidden.mp4", "video/mp4", 2048L))
    assertFalse(DownloadFolderHelper.isVisibleMediaDocument("empty.mp4", "video/mp4", 0L))
    assertFalse(DownloadFolderHelper.isVisibleMediaDocument("notes.txt", "text/plain", 128L))
  }
}

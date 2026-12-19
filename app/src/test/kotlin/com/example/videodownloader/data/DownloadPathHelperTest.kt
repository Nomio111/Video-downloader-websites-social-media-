package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadPathHelperTest {

  @Test
  fun sanitizeFileNameAndSubfolderCleanUnsafeCharacters() {
    assertNull(DownloadPathHelper.sanitizeFileNameBase("   "))
    assertEquals("My_Video_2026", DownloadPathHelper.sanitizeFileNameBase("  My:Video/2026  "))
    assertNull(DownloadPathHelper.sanitizeSubfolderName(" / .. / "))
    assertEquals("Courses/Kotlin", DownloadPathHelper.sanitizeSubfolderName("Courses\\Kotlin/.."))
  }

  @Test
  fun resolveTargetFileNamePreservesExtensionWithoutDuplicating() {
    assertEquals("My Film.mp4", DownloadPathHelper.resolveTargetFileName("My Film", "old.mp4"))
    assertEquals("My Film.mp4", DownloadPathHelper.resolveTargetFileName("My Film.mp4", "old.mp4"))
    assertEquals("old.mp4", DownloadPathHelper.resolveTargetFileName("   ", "old.mp4"))
  }

  @Test
  fun appendAndExtractSubfolderWorkWithVideoDownloaderPaths() {
    assertEquals("Movies/VideoDownloader", DownloadPathHelper.appendSubfolder("Movies/VideoDownloader", null))
    assertEquals(
      "Movies/VideoDownloader/Courses",
      DownloadPathHelper.appendSubfolder("Movies/VideoDownloader", "Courses"),
    )
    assertEquals("Courses", DownloadPathHelper.extractSubfolderFromLocation("Movies/VideoDownloader/Courses"))
    assertEquals("", DownloadPathHelper.extractSubfolderFromLocation("Movies/VideoDownloader"))
  }
}

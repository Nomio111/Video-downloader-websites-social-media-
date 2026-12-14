package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {
  @Test
  fun versionComparatorHandlesSemverPrefixedTagsAndPrereleases() {
    assertTrue(AppVersionComparator.isNewerVersion("v1.1", "1.0"))
    assertTrue(AppVersionComparator.isNewerVersion("v1.0.1", "1.0"))
    assertTrue(AppVersionComparator.isNewerVersion("1.2.0", "1.1.9"))
    assertTrue(AppVersionComparator.isNewerVersion("v1.0", "1.0-beta"))

    assertFalse(AppVersionComparator.isNewerVersion("v1.0", "1.0"))
    assertFalse(AppVersionComparator.isNewerVersion("1.0.0", "1.0"))
    assertFalse(AppVersionComparator.isNewerVersion("0.9.9", "1.0"))
    assertFalse(AppVersionComparator.isNewerVersion("v1.0-rc1", "1.0"))
  }

  @Test
  fun releaseParserExtractsApkNotesAndIgnoresDraftsOrEmptyAssets() {
    val json =
      """
      {
        "tag_name": "v1.2",
        "name": "Browser & Timecode Update",
        "html_url": "https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/tag/v1.2",
        "draft": false,
        "prerelease": false,
        "body": "### What's New\r\n- **Added** ad blocker\r\n- **Added** queue persistence",
        "assets": [
          {
            "name": "checksums.txt",
            "size": 512,
            "browser_download_url": "https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/download/v1.2/checksums.txt"
          },
          {
            "name": "video.downloader.apk",
            "size": 74500000,
            "browser_download_url": "https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/download/v1.2/video.downloader.apk"
          }
        ]
      }
      """.trimIndent()

    val release = GitHubReleaseParser.parseLatestRelease(json)
    assertNotNull(release)
    release!!
    assertEquals("v1.2", release.tagName)
    assertEquals("1.2", release.normalizedVersion)
    assertEquals("Browser & Timecode Update", release.title)
    assertEquals("video.downloader.apk", release.apkFileName)
    assertEquals(74_500_000L, release.apkSizeBytes)
    assertTrue(release.releaseNotes.contains("What's New"))
    assertTrue(release.releaseNotes.contains("Added ad blocker"))

    val draftJson = """{"tag_name":"v1.3","draft":true,"assets":[{"name":"app.apk","browser_download_url":"https://example.com/app.apk"}]}"""
    assertNull(GitHubReleaseParser.parseLatestRelease(draftJson))

    val noApkJson = """{"tag_name":"v1.3","draft":false,"assets":[{"name":"source.zip","browser_download_url":"https://example.com/source.zip"}]}"""
    assertNull(GitHubReleaseParser.parseLatestRelease(noApkJson))

    assertNull(GitHubReleaseParser.parseLatestRelease("invalid"))
  }
}

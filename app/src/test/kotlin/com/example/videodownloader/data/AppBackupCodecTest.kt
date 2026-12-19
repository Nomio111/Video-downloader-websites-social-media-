package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppBackupCodecTest {

  @Test
  fun encodeAndDecodeRoundTripPreservesAllSettingsSitesAndBookmarks() {
    val input =
      AppBackupSnapshot(
        selectedQuality = VideoQuality.P1080,
        audioFormat = AudioFormat.MP3,
        audioBitrate = AudioBitrate.K320,
        includeSubtitles = true,
        preferredAudioLanguage = MediaLanguagePreference.ORIGINAL,
        preferredSubtitleLanguage = MediaLanguagePreference.RU,
        removeSponsors = true,
        embedAudioMetadata = false,
        embedLyrics = false,
        wifiOnlyDownloads = true,
        autoDownloadShared = true,
        useBrowserCookies = false,
        browserAdBlockEnabled = false,
        browserDarkModeEnabled = true,
        browserSearchEngine = BrowserSearchEngine.YANDEX,
        proxyUrl = "socks5://127.0.0.1:1080",
        downloadSpeedLimit = "2.5",
        scheduleEnabled = true,
        scheduleStartHour = 23,
        scheduleEndHour = 7,
        chargingOnly = true,
        stripTrackingEnabled = false,
        opdsCatalogUrl = "https://catalog.example.org/opds",
        themeMode = AppThemeMode.DARK,
        dynamicColorEnabled = true,
        appLanguage = AppLanguage.RU,
        customSites = listOf(QuickSiteShortcut("My Site", "https://example.org", "Notes", isCustom = true)),
        hiddenQuickSiteUrls = setOf("https://tiktok.com"),
        mediaBookmarks =
          listOf(
            MediaBookmark(
              id = "bm-1",
              kind = SavedMediaKind.MOVIE,
              title = "Sample \"Film\"",
              subtitle = "2026",
              targetUrl = "https://example.org/film",
              webUrl = "https://example.org/film",
              sourceLabel = "Archive.org",
              lastKnownCount = 12,
              newUpdatesCount = 2,
            ),
          ),
      )

    val decoded = AppBackupCodec.decode(AppBackupCodec.encode(input))
    assertEquals(input, decoded)
    assertNull(AppBackupCodec.decode(""))
    assertNull(AppBackupCodec.decode("{invalid"))
  }

  @Test
  fun backupCodec_roundTripsConfirmBeforeDeleteSetting() {
    val encoded = AppBackupCodec.encode(AppBackupSnapshot(confirmBeforeDelete = false))
    val decoded = requireNotNull(AppBackupCodec.decode(encoded))
    assertEquals(false, decoded.confirmBeforeDelete)
  }
}

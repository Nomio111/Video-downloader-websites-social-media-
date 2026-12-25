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

  @Test
  fun backupCodec_roundTripsFullPlayerLibraryAndSupportsV1Backups() {
    val playerLib =
      PlayerLibraryBackup(
        settings =
          BackupPlayerSettings(
            playbackSpeed = 1.25f,
            repeatCycleCode = 1,
            shuffleEnabled = true,
            resizeMode = 2,
            preferSoftwareDecoder = true,
            subtitleFontSizeCode = 2,
            backgroundVideoAudioEnabled = false,
            autoPlayNextEnabled = false,
            volumeBoostPercent = 150,
            pipControlModeCode = 2,
          ),
        playlists =
          listOf(
            BackupMediaPlaylist(
              id = "pl-1",
              name = "Избранное \"2026\"",
              itemUris = listOf("content://media/1", "content://media/2"),
              createdAtMs = 1_700_000_000_000L,
            ),
          ),
        bookmarksByKey =
          mapOf(
            "content://media/1" to
              listOf(
                BackupVideoBookmark(id = "vb-1", positionMs = 95_000L, label = "Key scene", createdAtMs = 123L),
              ),
          ),
        seriesPrefsByKey =
          mapOf(
            "frieren" to
              BackupSeriesPlaybackPref(
                audioLang = "ru",
                audioLabel = "AniLibria",
                subtitleModeCode = 1,
                skipOpeningSec = 90,
                updatedAtMs = 456L,
              ),
          ),
        watchedUris = setOf("content://media/1", "content://media/3"),
        positionsByKey =
          mapOf(
            "content://media/2" to BackupPlayerPosition(positionMs = 42_500L, updatedAtMs = 789L),
          ),
        playCountsByKey = mapOf("content://media/1" to 4),
        folderAliases = mapOf("movies" to "Фильмы"),
        hiddenFolderKeys = setOf("whatsapp"),
        pinnedFolderKeys = setOf("anime"),
        recentWatchedUris = listOf("content://media/2", "content://media/1"),
        hiddenContinueUris = setOf("content://media/3"),
        lastWatchedUri = "content://media/2",
      )

    val snapshot = AppBackupSnapshot(playerLibrary = playerLib)
    val decoded = requireNotNull(AppBackupCodec.decode(AppBackupCodec.encode(snapshot)))
    assertEquals(AppBackupSnapshot.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
    assertEquals(playerLib, decoded.playerLibrary)

    // Backward compatibility: legacy v1 JSON without playerLibrary still decodes cleanly.
    val legacyV1 = """{"schemaVersion":1,"selectedQuality":"P1080"}"""
    val decodedLegacy = requireNotNull(AppBackupCodec.decode(legacyV1))
    assertEquals(1, decodedLegacy.schemaVersion)
    assertEquals(VideoQuality.P1080, decodedLegacy.selectedQuality)
    assertNull(decodedLegacy.playerLibrary)
  }
}

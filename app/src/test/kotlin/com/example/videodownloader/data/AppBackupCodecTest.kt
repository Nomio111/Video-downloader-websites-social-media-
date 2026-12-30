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
            seekStepSeconds = 15,
            subtitleTextColorCode = 1,
            subtitleBgColorCode = 2,
            subtitleBgOpacityPercent = 0,
            subtitleEdgeStyleCode = 2,
            subtitleBottomPaddingPercent = 12,
            eqEnabled = true,
            eqPresetCode = 3,
            eqBassBoostStrength = 400,
            eqCustomBandLevelsMb = listOf(200, 0, -150, 100, 300),
            gestureBrightnessEnabled = false,
            gestureVolumeEnabled = true,
            gestureSeekEnabled = true,
            gestureDoubleTapEnabled = false,
            gestureLongPress2xEnabled = true,
            gesturePinchZoomEnabled = false,
            lockHintAutoHideSeconds = 5,
            smartRotationEnabled = false,
            autoPauseOnExit = true,
            pauseOnAudioUnplug = true,
            autoResumeOnAudioReconnect = true,
            autoResumeAfterCall = false,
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

    val bookReaderSettings =
      BackupBookReaderSettings(
        fitPageWidth = true,
        lockZoomAcrossPages = true,
        autoScrollSpeedDpPerSec = 72f,
        ttsSpeed = 1.3f,
        ttsPitch = 0.95f,
        ttsVoiceName = "ru-ru-x-ruf-network",
        ttsAutoAdvancePages = false,
        ttsBackgroundEnabled = true,
      )
    val snapshot = AppBackupSnapshot(playerLibrary = playerLib, bookReaderSettings = bookReaderSettings)
    val decoded = requireNotNull(AppBackupCodec.decode(AppBackupCodec.encode(snapshot)))
    assertEquals(AppBackupSnapshot.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
    assertEquals(playerLib, decoded.playerLibrary)
    assertEquals(bookReaderSettings, decoded.bookReaderSettings)

    // Backward compatibility: legacy v1 JSON without playerLibrary/bookReaderSettings still decodes cleanly.
    val legacyV1 = """{"schemaVersion":1,"selectedQuality":"P1080"}"""
    val decodedLegacy = requireNotNull(AppBackupCodec.decode(legacyV1))
    assertEquals(1, decodedLegacy.schemaVersion)
    assertEquals(VideoQuality.P1080, decodedLegacy.selectedQuality)
    assertNull(decodedLegacy.playerLibrary)
    assertNull(decodedLegacy.bookReaderSettings)
  }

  @Test
  fun backupCodec_applyToStore_sanitizesSpeedLimitAndClearsEmptyListsForV3() {
    val calls = mutableMapOf<String, Any?>()
    val fake =
      java.lang.reflect.Proxy.newProxyInstance(
        SettingsStore::class.java.classLoader,
        arrayOf(SettingsStore::class.java),
      ) { _, method, args ->
        when (method.name) {
          "setDownloadSpeedLimit", "setOpdsCatalogs", "setCustomSearchSources" -> {
            calls[method.name] = args?.firstOrNull()
            Unit
          }
          else -> null
        }
      } as SettingsStore
    calls["setOpdsCatalogs"] = listOf(OpdsCatalogEntry("id", "Name", "https://example.org/opds"))
    calls["setCustomSearchSources"] =
      listOf(CustomSearchSource("id", "Site", "https://example.org/?q={q}", CustomSourceType.WEB_SEARCH))
    AppBackupSnapshot.applyToStore(
      AppBackupSnapshot(
        schemaVersion = 3,
        downloadSpeedLimit = "not-a-speed",
        opdsCatalogs = emptyList(),
        customSearchSources = emptyList(),
      ),
      fake,
    )
    assertNull(calls["setDownloadSpeedLimit"])
    assertEquals(emptyList<OpdsCatalogEntry>(), calls["setOpdsCatalogs"])
    assertEquals(emptyList<CustomSearchSource>(), calls["setCustomSearchSources"])
  }
}

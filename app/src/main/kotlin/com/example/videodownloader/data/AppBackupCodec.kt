package com.example.videodownloader.data

import java.util.Locale

data class BackupPlayerSettings(
  val playbackSpeed: Float = 1.0f,
  val repeatCycleCode: Int = 0,
  val shuffleEnabled: Boolean = false,
  val resizeMode: Int = 0,
  val preferSoftwareDecoder: Boolean = false,
  val subtitleFontSizeCode: Int = 0,
  val backgroundVideoAudioEnabled: Boolean = true,
  val autoPlayNextEnabled: Boolean = true,
  val volumeBoostPercent: Int = 100,
  val pipControlModeCode: Int = 0,
  val seekStepSeconds: Int = 10,
  val subtitleTextColorCode: Int = 0,
  val subtitleBgColorCode: Int = 0,
  val subtitleBgOpacityPercent: Int = 0,
  val subtitleEdgeStyleCode: Int = 2,
  val subtitleBottomPaddingPercent: Int = 9,
  val eqEnabled: Boolean = false,
  val eqPresetCode: Int = 0,
  val eqBassBoostStrength: Int = 0,
  val eqCustomBandLevelsMb: List<Int> = emptyList(),
  val gestureBrightnessEnabled: Boolean = true,
  val gestureVolumeEnabled: Boolean = true,
  val gestureSeekEnabled: Boolean = true,
  val gestureDoubleTapEnabled: Boolean = true,
  val gestureLongPress2xEnabled: Boolean = true,
  val gesturePinchZoomEnabled: Boolean = true,
  val lockHintAutoHideSeconds: Int = 3,
  val smartRotationEnabled: Boolean = true,
  val autoPauseOnExit: Boolean = false,
  val pauseOnAudioUnplug: Boolean = true,
  val autoResumeOnAudioReconnect: Boolean = false,
  val autoResumeAfterCall: Boolean = true,
)

data class BackupBookReaderSettings(
  val fitPageWidth: Boolean = false,
  val lockZoomAcrossPages: Boolean = false,
  val autoScrollSpeedDpPerSec: Float = 48f,
  val ttsSpeed: Float = 1.0f,
  val ttsPitch: Float = 1.0f,
  val ttsVoiceName: String = "",
  val ttsAutoAdvancePages: Boolean = true,
  val ttsBackgroundEnabled: Boolean = true,
)

data class BackupMediaPlaylist(
  val id: String,
  val name: String,
  val itemUris: List<String> = emptyList(),
  val createdAtMs: Long = 0L,
)

data class BackupVideoBookmark(
  val id: String,
  val positionMs: Long,
  val label: String = "",
  val createdAtMs: Long = 0L,
)

data class BackupSeriesPlaybackPref(
  val audioLang: String? = null,
  val audioLabel: String? = null,
  val subtitleModeCode: Int = 0,
  val subtitleLang: String? = null,
  val subtitleLabel: String? = null,
  val skipOpeningSec: Int = 85,
  val updatedAtMs: Long = 0L,
)

data class BackupPlayerPosition(
  val positionMs: Long,
  val updatedAtMs: Long = 0L,
)

data class PlayerLibraryBackup(
  val settings: BackupPlayerSettings = BackupPlayerSettings(),
  val playlists: List<BackupMediaPlaylist> = emptyList(),
  val bookmarksByKey: Map<String, List<BackupVideoBookmark>> = emptyMap(),
  val seriesPrefsByKey: Map<String, BackupSeriesPlaybackPref> = emptyMap(),
  val watchedUris: Set<String> = emptySet(),
  val positionsByKey: Map<String, BackupPlayerPosition> = emptyMap(),
  val playCountsByKey: Map<String, Int> = emptyMap(),
  val folderAliases: Map<String, String> = emptyMap(),
  val hiddenFolderKeys: Set<String> = emptySet(),
  val pinnedFolderKeys: Set<String> = emptySet(),
  val recentWatchedUris: List<String> = emptyList(),
  val hiddenContinueUris: Set<String> = emptySet(),
  val lastWatchedUri: String? = null,
)

data class AppBackupSnapshot(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val audioFormat: AudioFormat = AudioFormat.M4A,
  val audioBitrate: AudioBitrate = AudioBitrate.AUTO,
  val includeSubtitles: Boolean = false,
  val preferredAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val preferredSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val removeSponsors: Boolean = false,
  val embedAudioMetadata: Boolean = true,
  val embedLyrics: Boolean = true,
  val wifiOnlyDownloads: Boolean = false,
  val autoDownloadShared: Boolean = false,
  val useBrowserCookies: Boolean = true,
  val browserAdBlockEnabled: Boolean = true,
  val browserDarkModeEnabled: Boolean = false,
  val browserSearchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  val browserUserAgentProfile: BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE,
  val browserCustomUserAgent: String? = null,
  val proxyUrl: String? = null,
  val downloadSpeedLimit: String? = null,
  val concurrentFragments: Int = DEFAULT_CONCURRENT_FRAGMENTS,
  val skipDuplicatesEnabled: Boolean = true,
  val confirmBeforeDelete: Boolean = true,
  val scheduleEnabled: Boolean = false,
  val scheduleStartHour: Int = 1,
  val scheduleEndHour: Int = 7,
  val chargingOnly: Boolean = false,
  val stripTrackingEnabled: Boolean = true,
  val opdsCatalogUrl: String? = null,
  val opdsCatalogs: List<OpdsCatalogEntry> = emptyList(),
  val customSearchSources: List<CustomSearchSource> = emptyList(),
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val dynamicColorEnabled: Boolean = false,
  val appLanguage: AppLanguage = AppLanguage.SYSTEM,
  val customSites: List<QuickSiteShortcut> = emptyList(),
  val hiddenQuickSiteUrls: Set<String> = emptySet(),
  val browserBlockedDomains: Set<String> = emptySet(),
  val mediaBookmarks: List<MediaBookmark> = emptyList(),
  val playerLibrary: PlayerLibraryBackup? = null,
  val bookReaderSettings: BackupBookReaderSettings? = null,
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 3

    fun fromStore(
      store: SettingsStore,
      playerLibrary: PlayerLibraryBackup? = null,
      bookReaderSettings: BackupBookReaderSettings? = null,
    ): AppBackupSnapshot =
      AppBackupSnapshot(
        selectedQuality = store.getSelectedQuality(),
        audioFormat = store.getAudioFormat(),
        audioBitrate = store.getAudioBitrate(),
        includeSubtitles = store.getIncludeSubtitles(),
        preferredAudioLanguage = store.getPreferredAudioLanguage(),
        preferredSubtitleLanguage = store.getPreferredSubtitleLanguage(),
        removeSponsors = store.getRemoveSponsors(),
        embedAudioMetadata = store.getEmbedAudioMetadata(),
        embedLyrics = store.isEmbedLyricsEnabled(),
        wifiOnlyDownloads = store.isWifiOnlyDownloadsEnabled(),
        autoDownloadShared = store.getAutoDownloadShared(),
        useBrowserCookies = store.isUseBrowserCookiesEnabled(),
        browserAdBlockEnabled = store.isBrowserAdBlockEnabled(),
        browserDarkModeEnabled = store.isBrowserDarkModeEnabled(),
        browserSearchEngine = store.getBrowserSearchEngine(),
        browserUserAgentProfile = store.getBrowserUserAgentProfile(),
        browserCustomUserAgent = store.getBrowserCustomUserAgent(),
        proxyUrl = store.getProxyUrl(),
        downloadSpeedLimit = store.getDownloadSpeedLimit(),
        concurrentFragments = store.getConcurrentFragments(),
        skipDuplicatesEnabled = store.isSkipDuplicatesEnabled(),
        confirmBeforeDelete = store.isConfirmBeforeDeleteEnabled(),
        scheduleEnabled = store.isScheduleEnabled(),
        scheduleStartHour = store.getScheduleStartHour(),
        scheduleEndHour = store.getScheduleEndHour(),
        chargingOnly = store.isChargingOnlyEnabled(),
        stripTrackingEnabled = store.isStripTrackingEnabled(),
        opdsCatalogUrl = store.getOpdsCatalogUrl(),
        opdsCatalogs = store.getOpdsCatalogs(),
        customSearchSources = store.getCustomSearchSources(),
        themeMode = store.getThemeMode(),
        dynamicColorEnabled = store.isDynamicColorEnabled(),
        appLanguage = store.getAppLanguage(),
        customSites = store.getCustomSites(),
        hiddenQuickSiteUrls = store.getHiddenQuickSiteUrls(),
        browserBlockedDomains = store.getBrowserBlockedDomains(),
        mediaBookmarks = store.getMediaBookmarks(),
        playerLibrary = playerLibrary,
        bookReaderSettings = bookReaderSettings,
      )

    fun applyToStore(snapshot: AppBackupSnapshot, store: SettingsStore) {
      store.setSelectedQuality(snapshot.selectedQuality)
      store.setAudioFormat(snapshot.audioFormat)
      store.setAudioBitrate(snapshot.audioBitrate)
      store.setIncludeSubtitles(snapshot.includeSubtitles)
      store.setPreferredAudioLanguage(snapshot.preferredAudioLanguage)
      store.setPreferredSubtitleLanguage(snapshot.preferredSubtitleLanguage)
      store.setRemoveSponsors(snapshot.removeSponsors)
      store.setEmbedAudioMetadata(snapshot.embedAudioMetadata)
      store.setEmbedLyricsEnabled(snapshot.embedLyrics)
      store.setWifiOnlyDownloadsEnabled(snapshot.wifiOnlyDownloads)
      store.setAutoDownloadShared(snapshot.autoDownloadShared)
      store.setUseBrowserCookiesEnabled(snapshot.useBrowserCookies)
      store.setBrowserAdBlockEnabled(snapshot.browserAdBlockEnabled)
      store.setBrowserDarkModeEnabled(snapshot.browserDarkModeEnabled)
      store.setBrowserSearchEngine(snapshot.browserSearchEngine)
      store.setBrowserUserAgentProfile(snapshot.browserUserAgentProfile)
      store.setBrowserCustomUserAgent(snapshot.browserCustomUserAgent?.trim()?.takeIf { it.isNotEmpty() })
      store.setProxyUrl(snapshot.proxyUrl?.trim()?.takeIf { it.isNotEmpty() && NetworkProxyHelper.isValidProxyUrl(it) })
      val validSpeedLimit =
        snapshot.downloadSpeedLimit
          ?.trim()
          ?.takeIf { it.isNotEmpty() && SpeedLimitParser.parse(it) is SpeedLimitParseResult.Valid }
      store.setDownloadSpeedLimit(validSpeedLimit)
      store.setConcurrentFragments(normalizeConcurrentFragments(snapshot.concurrentFragments))
      store.setSkipDuplicatesEnabled(snapshot.skipDuplicatesEnabled)
      store.setConfirmBeforeDeleteEnabled(snapshot.confirmBeforeDelete)
      store.setScheduleEnabled(snapshot.scheduleEnabled)
      store.setScheduleStartHour(snapshot.scheduleStartHour.coerceIn(0, 23))
      store.setScheduleEndHour(snapshot.scheduleEndHour.coerceIn(0, 23))
      store.setChargingOnlyEnabled(snapshot.chargingOnly)
      store.setStripTrackingEnabled(snapshot.stripTrackingEnabled)
      store.setOpdsCatalogUrl(snapshot.opdsCatalogUrl?.trim()?.takeIf { it.isNotEmpty() })
      val migratedOpds = OpdsCatalogCodec.migrateIfNeeded(snapshot.opdsCatalogs, snapshot.opdsCatalogUrl)
      if (snapshot.schemaVersion >= 3 || migratedOpds.isNotEmpty()) {
        store.setOpdsCatalogs(migratedOpds)
      }
      if (snapshot.schemaVersion >= 3 || snapshot.customSearchSources.isNotEmpty()) {
        store.setCustomSearchSources(snapshot.customSearchSources)
      }
      store.setThemeMode(snapshot.themeMode)
      store.setDynamicColorEnabled(snapshot.dynamicColorEnabled)
      store.setAppLanguage(snapshot.appLanguage)
      store.setCustomSites(snapshot.customSites)
      store.setHiddenQuickSiteUrls(snapshot.hiddenQuickSiteUrls)
      store.setBrowserBlockedDomains(snapshot.browserBlockedDomains)
      BrowserAdBlocker.customBlockedDomains = snapshot.browserBlockedDomains
      store.setMediaBookmarks(snapshot.mediaBookmarks)
    }
  }
}

/** Pure-Kotlin JSON codec for exporting and importing app settings, browser sites, and bookmarks. */
object AppBackupCodec {
  fun encode(snapshot: AppBackupSnapshot): String =
    StringBuilder(1024).apply {
      append('{')
      appendInt("schemaVersion", snapshot.schemaVersion, first = true)
      appendStr("selectedQuality", snapshot.selectedQuality.name)
      appendStr("audioFormat", snapshot.audioFormat.name)
      appendStr("audioBitrate", snapshot.audioBitrate.name)
      appendBool("includeSubtitles", snapshot.includeSubtitles)
      appendStr("preferredAudioLanguage", snapshot.preferredAudioLanguage.name)
      appendStr("preferredSubtitleLanguage", snapshot.preferredSubtitleLanguage.name)
      appendBool("removeSponsors", snapshot.removeSponsors)
      appendBool("embedAudioMetadata", snapshot.embedAudioMetadata)
      appendBool("embedLyrics", snapshot.embedLyrics)
      appendBool("wifiOnlyDownloads", snapshot.wifiOnlyDownloads)
      appendBool("autoDownloadShared", snapshot.autoDownloadShared)
      appendBool("useBrowserCookies", snapshot.useBrowserCookies)
      appendBool("browserAdBlockEnabled", snapshot.browserAdBlockEnabled)
      appendBool("browserDarkModeEnabled", snapshot.browserDarkModeEnabled)
      appendStr("browserSearchEngine", snapshot.browserSearchEngine.name)
      appendStr("browserUserAgentProfile", snapshot.browserUserAgentProfile.name)
      appendNullStr("browserCustomUserAgent", snapshot.browserCustomUserAgent)
      appendNullStr("proxyUrl", snapshot.proxyUrl)
      appendNullStr("downloadSpeedLimit", snapshot.downloadSpeedLimit)
      appendInt("concurrentFragments", snapshot.concurrentFragments)
      appendBool("skipDuplicatesEnabled", snapshot.skipDuplicatesEnabled)
      appendBool("confirmBeforeDelete", snapshot.confirmBeforeDelete)
      appendBool("scheduleEnabled", snapshot.scheduleEnabled)
      appendInt("scheduleStartHour", snapshot.scheduleStartHour)
      appendInt("scheduleEndHour", snapshot.scheduleEndHour)
      appendBool("chargingOnly", snapshot.chargingOnly)
      appendBool("stripTrackingEnabled", snapshot.stripTrackingEnabled)
      appendNullStr("opdsCatalogUrl", snapshot.opdsCatalogUrl)
      appendKey("opdsCatalogs")
      append('[')
      snapshot.opdsCatalogs.forEachIndexed { idx, entry ->
        if (idx > 0) append(',')
        append('{')
        appendStr("id", entry.id, first = true)
        appendStr("name", entry.name)
        appendStr("url", entry.url)
        appendBool("enabled", entry.enabled)
        append('}')
      }
      append(']')
      appendKey("customSearchSources")
      append('[')
      snapshot.customSearchSources.forEachIndexed { idx, entry ->
        if (idx > 0) append(',')
        append('{')
        appendStr("id", entry.id, first = true)
        appendStr("name", entry.name)
        appendStr("urlTemplate", entry.urlTemplate)
        appendStr("type", entry.type.code)
        appendBool("enabled", entry.enabled)
        append('}')
      }
      append(']')
      appendStr("themeMode", snapshot.themeMode.name)
      appendBool("dynamicColorEnabled", snapshot.dynamicColorEnabled)
      appendStr("appLanguage", snapshot.appLanguage.name)
      appendKey("customSites")
      append('[')
      snapshot.customSites.forEachIndexed { idx, site ->
        if (idx > 0) append(',')
        append('{')
        appendStr("name", site.name, first = true)
        appendStr("url", site.url)
        appendStr("subtitle", site.subtitle)
        appendBool("isCustom", site.isCustom)
        append('}')
      }
      append(']')
      appendKey("hiddenQuickSiteUrls")
      append('[')
      snapshot.hiddenQuickSiteUrls.forEachIndexed { idx, url ->
        if (idx > 0) append(',')
        appendJson(url)
      }
      append(']')
      appendKey("browserBlockedDomains")
      append('[')
      snapshot.browserBlockedDomains.forEachIndexed { idx, domain ->
        if (idx > 0) append(',')
        appendJson(domain)
      }
      append(']')
      appendKey("mediaBookmarks")
      append('[')
      snapshot.mediaBookmarks.forEachIndexed { idx, b ->
        if (idx > 0) append(',')
        append('{')
        appendStr("id", b.id, first = true)
        appendStr("kind", b.kind.name)
        appendStr("title", b.title)
        appendNullStr("subtitle", b.subtitle)
        appendNullStr("thumbnailUrl", b.thumbnailUrl)
        appendStr("targetUrl", b.targetUrl)
        appendStr("webUrl", b.webUrl)
        appendStr("sourceLabel", b.sourceLabel)
        appendNullStr("author", b.author)
        appendNullStr("authorId", b.authorId)
        appendInt("lastKnownCount", b.lastKnownCount)
        appendNullStr("latestReleaseLabel", b.latestReleaseLabel)
        appendInt("newUpdatesCount", b.newUpdatesCount)
        appendNullStr("latestUpdateLabel", b.latestUpdateLabel)
        appendLong("lastCheckedAtMs", b.lastCheckedAtMs)
        appendLong("addedAtMs", b.addedAtMs)
        append('}')
      }
      append(']')
      snapshot.playerLibrary?.let { lib ->
        appendKey("playerLibrary")
        appendPlayerLibrary(lib)
      }
      snapshot.bookReaderSettings?.let { br ->
        appendKey("bookReaderSettings")
        append('{')
        appendBool("fitPageWidth", br.fitPageWidth, first = true)
        appendBool("lockZoomAcrossPages", br.lockZoomAcrossPages)
        appendFloat("autoScrollSpeedDpPerSec", br.autoScrollSpeedDpPerSec)
        appendFloat("ttsSpeed", br.ttsSpeed)
        appendFloat("ttsPitch", br.ttsPitch)
        appendStr("ttsVoiceName", br.ttsVoiceName)
        appendBool("ttsAutoAdvancePages", br.ttsAutoAdvancePages)
        appendBool("ttsBackgroundEnabled", br.ttsBackgroundEnabled)
        append('}')
      }
      append('}')
    }.toString()

  fun decode(raw: String?): AppBackupSnapshot? {
    if (raw.isNullOrBlank()) return null
    val root = runCatching { DownloadQueueCodec.MiniJsonParser(raw).parseRootObject() }.getOrNull() ?: return null
    val version = (root["schemaVersion"] as? Number)?.toInt() ?: return null
    if (version < 1) return null

    val customSites =
      (root["customSites"] as? List<*>)
        ?.mapNotNull { entry ->
          val m = entry as? Map<*, *> ?: return@mapNotNull null
          val name = (m["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val url = (m["url"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          QuickSiteShortcut(
            name = name,
            url = url,
            subtitle = (m["subtitle"] as? String).orEmpty(),
            isCustom = (m["isCustom"] as? Boolean) ?: true,
          )
        }.orEmpty()

    val hiddenUrls =
      (root["hiddenQuickSiteUrls"] as? List<*>)
        ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
        ?.toSet()
        .orEmpty()

    val blockedDomains =
      (root["browserBlockedDomains"] as? List<*>)
        ?.mapNotNull { (it as? String)?.let(BrowserAdBlocker::extractNormalizedDomain) }
        ?.toCollection(LinkedHashSet())
        .orEmpty()

    val bookmarks =
      (root["mediaBookmarks"] as? List<*>)
        ?.mapNotNull { entry ->
          val m = entry as? Map<*, *> ?: return@mapNotNull null
          val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val kind = SavedMediaKind.entries.firstOrNull { it.name == (m["kind"] as? String) } ?: return@mapNotNull null
          val title = (m["title"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val targetUrl = (m["targetUrl"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val webUrl = (m["webUrl"] as? String)?.takeIf { it.isNotBlank() } ?: targetUrl
          val sourceLabel = (m["sourceLabel"] as? String).orEmpty()
          MediaBookmark(
            id = id,
            kind = kind,
            title = title,
            subtitle = m["subtitle"] as? String,
            thumbnailUrl = m["thumbnailUrl"] as? String,
            targetUrl = targetUrl,
            webUrl = webUrl,
            sourceLabel = sourceLabel,
            author = m["author"] as? String,
            authorId = m["authorId"] as? String,
            lastKnownCount = (m["lastKnownCount"] as? Number)?.toInt() ?: 0,
            latestReleaseLabel = m["latestReleaseLabel"] as? String,
            newUpdatesCount = (m["newUpdatesCount"] as? Number)?.toInt() ?: 0,
            latestUpdateLabel = m["latestUpdateLabel"] as? String,
            lastCheckedAtMs = (m["lastCheckedAtMs"] as? Number)?.toLong() ?: 0L,
            addedAtMs = (m["addedAtMs"] as? Number)?.toLong() ?: 0L,
          )
        }.orEmpty()

    val opdsCatalogs =
      (root["opdsCatalogs"] as? List<*>)
        ?.mapNotNull { entry ->
          val m = entry as? Map<*, *> ?: return@mapNotNull null
          val url = OpdsCatalogCodec.normalizeUrl(m["url"] as? String) ?: return@mapNotNull null
          val name = OpdsCatalogCodec.deriveName(m["name"] as? String, url)
          val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: url
          val enabled = (m["enabled"] as? Boolean) ?: true
          OpdsCatalogEntry(id = id, name = name, url = url, enabled = enabled)
        }.orEmpty()

    val customSearchSources =
      (root["customSearchSources"] as? List<*>)
        ?.mapNotNull { entry ->
          val m = entry as? Map<*, *> ?: return@mapNotNull null
          val url = CustomSearchSourceCodec.normalizeTemplateUrl(m["urlTemplate"] as? String) ?: return@mapNotNull null
          val name = CustomSearchSourceCodec.deriveName(m["name"] as? String, url)
          val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: url
          val type = CustomSourceType.fromCode(m["type"] as? String)
          val enabled = (m["enabled"] as? Boolean) ?: true
          CustomSearchSource(id = id, name = name, urlTemplate = url, type = type, enabled = enabled)
        }.orEmpty()

    return AppBackupSnapshot(
      schemaVersion = version,
      selectedQuality = enumOrDefault(root["selectedQuality"], VideoQuality.P720),
      audioFormat = enumOrDefault(root["audioFormat"], AudioFormat.M4A),
      audioBitrate = enumOrDefault(root["audioBitrate"], AudioBitrate.AUTO),
      includeSubtitles = (root["includeSubtitles"] as? Boolean) ?: false,
      preferredAudioLanguage = enumOrDefault(root["preferredAudioLanguage"], MediaLanguagePreference.AUTO),
      preferredSubtitleLanguage = enumOrDefault(root["preferredSubtitleLanguage"], MediaLanguagePreference.AUTO),
      removeSponsors = (root["removeSponsors"] as? Boolean) ?: false,
      embedAudioMetadata = (root["embedAudioMetadata"] as? Boolean) ?: true,
      embedLyrics = (root["embedLyrics"] as? Boolean) ?: true,
      wifiOnlyDownloads = (root["wifiOnlyDownloads"] as? Boolean) ?: false,
      autoDownloadShared = (root["autoDownloadShared"] as? Boolean) ?: false,
      useBrowserCookies = (root["useBrowserCookies"] as? Boolean) ?: true,
      browserAdBlockEnabled = (root["browserAdBlockEnabled"] as? Boolean) ?: true,
      browserDarkModeEnabled = (root["browserDarkModeEnabled"] as? Boolean) ?: false,
      browserSearchEngine = enumOrDefault(root["browserSearchEngine"], BrowserSearchEngine.DUCKDUCKGO),
      browserUserAgentProfile = enumOrDefault(root["browserUserAgentProfile"], BrowserUserAgentProfile.MOBILE),
      browserCustomUserAgent = (root["browserCustomUserAgent"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
      proxyUrl = (root["proxyUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
      downloadSpeedLimit = (root["downloadSpeedLimit"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
      concurrentFragments =
        normalizeConcurrentFragments((root["concurrentFragments"] as? Number)?.toInt() ?: DEFAULT_CONCURRENT_FRAGMENTS),
      skipDuplicatesEnabled = (root["skipDuplicatesEnabled"] as? Boolean) ?: true,
      confirmBeforeDelete = (root["confirmBeforeDelete"] as? Boolean) ?: true,
      scheduleEnabled = (root["scheduleEnabled"] as? Boolean) ?: false,
      scheduleStartHour = ((root["scheduleStartHour"] as? Number)?.toInt() ?: 1).coerceIn(0, 23),
      scheduleEndHour = ((root["scheduleEndHour"] as? Number)?.toInt() ?: 7).coerceIn(0, 23),
      chargingOnly = (root["chargingOnly"] as? Boolean) ?: false,
      stripTrackingEnabled = (root["stripTrackingEnabled"] as? Boolean) ?: true,
      opdsCatalogUrl = (root["opdsCatalogUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
      opdsCatalogs = opdsCatalogs,
      customSearchSources = customSearchSources,
      themeMode = enumOrDefault(root["themeMode"], AppThemeMode.SYSTEM),
      dynamicColorEnabled = (root["dynamicColorEnabled"] as? Boolean) ?: false,
      appLanguage = enumOrDefault(root["appLanguage"], AppLanguage.SYSTEM),
      customSites = customSites,
      hiddenQuickSiteUrls = hiddenUrls,
      browserBlockedDomains = blockedDomains,
      mediaBookmarks = bookmarks,
      playerLibrary = (root["playerLibrary"] as? Map<*, *>)?.let(::decodePlayerLibrary),
      bookReaderSettings = (root["bookReaderSettings"] as? Map<*, *>)?.let(::decodeBookReaderSettings),
    )
  }

  private fun decodeBookReaderSettings(m: Map<*, *>): BackupBookReaderSettings =
    BackupBookReaderSettings(
      fitPageWidth = (m["fitPageWidth"] as? Boolean) ?: false,
      lockZoomAcrossPages = (m["lockZoomAcrossPages"] as? Boolean) ?: false,
      autoScrollSpeedDpPerSec =
        ((m["autoScrollSpeedDpPerSec"] as? Number)?.toFloat() ?: 48f).takeIf { it.isFinite() } ?: 48f,
      ttsSpeed = ((m["ttsSpeed"] as? Number)?.toFloat() ?: 1.0f).takeIf { it.isFinite() } ?: 1.0f,
      ttsPitch = ((m["ttsPitch"] as? Number)?.toFloat() ?: 1.0f).takeIf { it.isFinite() } ?: 1.0f,
      ttsVoiceName = (m["ttsVoiceName"] as? String).orEmpty(),
      ttsAutoAdvancePages = (m["ttsAutoAdvancePages"] as? Boolean) ?: true,
      ttsBackgroundEnabled = (m["ttsBackgroundEnabled"] as? Boolean) ?: true,
    )

  private fun StringBuilder.appendPlayerLibrary(lib: PlayerLibraryBackup) {
    append('{')
    appendKey("settings", first = true)
    append('{')
    appendFloat("playbackSpeed", lib.settings.playbackSpeed, first = true)
    appendInt("repeatCycleCode", lib.settings.repeatCycleCode)
    appendBool("shuffleEnabled", lib.settings.shuffleEnabled)
    appendInt("resizeMode", lib.settings.resizeMode)
    appendBool("preferSoftwareDecoder", lib.settings.preferSoftwareDecoder)
    appendInt("subtitleFontSizeCode", lib.settings.subtitleFontSizeCode)
    appendBool("backgroundVideoAudioEnabled", lib.settings.backgroundVideoAudioEnabled)
    appendBool("autoPlayNextEnabled", lib.settings.autoPlayNextEnabled)
    appendInt("volumeBoostPercent", lib.settings.volumeBoostPercent)
    appendInt("pipControlModeCode", lib.settings.pipControlModeCode)
    appendInt("seekStepSeconds", lib.settings.seekStepSeconds)
    appendInt("subtitleTextColorCode", lib.settings.subtitleTextColorCode)
    appendInt("subtitleBgColorCode", lib.settings.subtitleBgColorCode)
    appendInt("subtitleBgOpacityPercent", lib.settings.subtitleBgOpacityPercent)
    appendInt("subtitleEdgeStyleCode", lib.settings.subtitleEdgeStyleCode)
    appendInt("subtitleBottomPaddingPercent", lib.settings.subtitleBottomPaddingPercent)
    appendBool("eqEnabled", lib.settings.eqEnabled)
    appendInt("eqPresetCode", lib.settings.eqPresetCode)
    appendInt("eqBassBoostStrength", lib.settings.eqBassBoostStrength)
    appendKey("eqCustomBandLevelsMb")
    append('[')
    lib.settings.eqCustomBandLevelsMb.forEachIndexed { idx, band ->
      if (idx > 0) append(',')
      append(band)
    }
    append(']')
    appendBool("gestureBrightnessEnabled", lib.settings.gestureBrightnessEnabled)
    appendBool("gestureVolumeEnabled", lib.settings.gestureVolumeEnabled)
    appendBool("gestureSeekEnabled", lib.settings.gestureSeekEnabled)
    appendBool("gestureDoubleTapEnabled", lib.settings.gestureDoubleTapEnabled)
    appendBool("gestureLongPress2xEnabled", lib.settings.gestureLongPress2xEnabled)
    appendBool("gesturePinchZoomEnabled", lib.settings.gesturePinchZoomEnabled)
    appendInt("lockHintAutoHideSeconds", lib.settings.lockHintAutoHideSeconds)
    appendBool("smartRotationEnabled", lib.settings.smartRotationEnabled)
    appendBool("autoPauseOnExit", lib.settings.autoPauseOnExit)
    appendBool("pauseOnAudioUnplug", lib.settings.pauseOnAudioUnplug)
    appendBool("autoResumeOnAudioReconnect", lib.settings.autoResumeOnAudioReconnect)
    appendBool("autoResumeAfterCall", lib.settings.autoResumeAfterCall)
    append('}')

    appendKey("playlists")
    append('[')
    lib.playlists.forEachIndexed { idx, pl ->
      if (idx > 0) append(',')
      append('{')
      appendStr("id", pl.id, first = true)
      appendStr("name", pl.name)
      appendKey("itemUris")
      appendStringList(pl.itemUris)
      appendLong("createdAtMs", pl.createdAtMs)
      append('}')
    }
    append(']')

    appendKey("bookmarksByKey")
    append('{')
    lib.bookmarksByKey.entries.forEachIndexed { idx, (key, list) ->
      if (idx > 0) append(',')
      appendJson(key)
      append(":[")
      list.forEachIndexed { bi, bm ->
        if (bi > 0) append(',')
        append('{')
        appendStr("id", bm.id, first = true)
        appendLong("positionMs", bm.positionMs)
        appendStr("label", bm.label)
        appendLong("createdAtMs", bm.createdAtMs)
        append('}')
      }
      append(']')
    }
    append('}')

    appendKey("seriesPrefsByKey")
    append('{')
    lib.seriesPrefsByKey.entries.forEachIndexed { idx, (key, pref) ->
      if (idx > 0) append(',')
      appendJson(key)
      append(":{")
      appendNullStr("audioLang", pref.audioLang, first = true)
      appendNullStr("audioLabel", pref.audioLabel)
      appendInt("subtitleModeCode", pref.subtitleModeCode)
      appendNullStr("subtitleLang", pref.subtitleLang)
      appendNullStr("subtitleLabel", pref.subtitleLabel)
      appendInt("skipOpeningSec", pref.skipOpeningSec)
      appendLong("updatedAtMs", pref.updatedAtMs)
      append('}')
    }
    append('}')

    appendKey("watchedUris")
    appendStringList(lib.watchedUris)

    appendKey("positionsByKey")
    append('{')
    lib.positionsByKey.entries.forEachIndexed { idx, (key, pos) ->
      if (idx > 0) append(',')
      appendJson(key)
      append(":{")
      appendLong("positionMs", pos.positionMs, first = true)
      appendLong("updatedAtMs", pos.updatedAtMs)
      append('}')
    }
    append('}')

    appendKey("playCountsByKey")
    append('{')
    lib.playCountsByKey.entries.forEachIndexed { idx, (key, count) ->
      if (idx > 0) append(',')
      appendJson(key)
      append(':')
      append(count)
    }
    append('}')

    appendKey("folderAliases")
    append('{')
    lib.folderAliases.entries.forEachIndexed { idx, (key, alias) ->
      if (idx > 0) append(',')
      appendJson(key)
      append(':')
      appendJson(alias)
    }
    append('}')

    appendKey("hiddenFolderKeys")
    appendStringList(lib.hiddenFolderKeys)

    appendKey("pinnedFolderKeys")
    appendStringList(lib.pinnedFolderKeys)

    appendKey("recentWatchedUris")
    appendStringList(lib.recentWatchedUris)

    appendKey("hiddenContinueUris")
    appendStringList(lib.hiddenContinueUris)

    appendNullStr("lastWatchedUri", lib.lastWatchedUri)
    append('}')
  }

  private fun StringBuilder.appendStringList(values: Collection<String>) {
    append('[')
    values.forEachIndexed { idx, value ->
      if (idx > 0) append(',')
      appendJson(value)
    }
    append(']')
  }

  private fun StringBuilder.appendFloat(name: String, value: Float, first: Boolean = false) {
    appendKey(name, first)
    append(if (value.isFinite()) value.toString() else "1.0")
  }

  private fun decodePlayerLibrary(map: Map<*, *>): PlayerLibraryBackup {
    val s = map["settings"] as? Map<*, *>
    val settings =
      BackupPlayerSettings(
        playbackSpeed = ((s?.get("playbackSpeed") as? Number)?.toFloat() ?: 1.0f).takeIf { it.isFinite() } ?: 1.0f,
        repeatCycleCode = (s?.get("repeatCycleCode") as? Number)?.toInt() ?: 0,
        shuffleEnabled = (s?.get("shuffleEnabled") as? Boolean) ?: false,
        resizeMode = (s?.get("resizeMode") as? Number)?.toInt() ?: 0,
        preferSoftwareDecoder = (s?.get("preferSoftwareDecoder") as? Boolean) ?: false,
        subtitleFontSizeCode = (s?.get("subtitleFontSizeCode") as? Number)?.toInt() ?: 0,
        backgroundVideoAudioEnabled = (s?.get("backgroundVideoAudioEnabled") as? Boolean) ?: true,
        autoPlayNextEnabled = (s?.get("autoPlayNextEnabled") as? Boolean) ?: true,
        volumeBoostPercent = (s?.get("volumeBoostPercent") as? Number)?.toInt() ?: 100,
        pipControlModeCode = (s?.get("pipControlModeCode") as? Number)?.toInt() ?: 0,
        seekStepSeconds = (s?.get("seekStepSeconds") as? Number)?.toInt() ?: 10,
        subtitleTextColorCode = (s?.get("subtitleTextColorCode") as? Number)?.toInt() ?: 0,
        subtitleBgColorCode = (s?.get("subtitleBgColorCode") as? Number)?.toInt() ?: 0,
        subtitleBgOpacityPercent = (s?.get("subtitleBgOpacityPercent") as? Number)?.toInt() ?: 0,
        subtitleEdgeStyleCode = (s?.get("subtitleEdgeStyleCode") as? Number)?.toInt() ?: 2,
        subtitleBottomPaddingPercent = (s?.get("subtitleBottomPaddingPercent") as? Number)?.toInt() ?: 9,
        eqEnabled = (s?.get("eqEnabled") as? Boolean) ?: false,
        eqPresetCode = (s?.get("eqPresetCode") as? Number)?.toInt() ?: 0,
        eqBassBoostStrength = (s?.get("eqBassBoostStrength") as? Number)?.toInt() ?: 0,
        eqCustomBandLevelsMb =
          (s?.get("eqCustomBandLevelsMb") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            .orEmpty(),
        gestureBrightnessEnabled = (s?.get("gestureBrightnessEnabled") as? Boolean) ?: true,
        gestureVolumeEnabled = (s?.get("gestureVolumeEnabled") as? Boolean) ?: true,
        gestureSeekEnabled = (s?.get("gestureSeekEnabled") as? Boolean) ?: true,
        gestureDoubleTapEnabled = (s?.get("gestureDoubleTapEnabled") as? Boolean) ?: true,
        gestureLongPress2xEnabled = (s?.get("gestureLongPress2xEnabled") as? Boolean) ?: true,
        gesturePinchZoomEnabled = (s?.get("gesturePinchZoomEnabled") as? Boolean) ?: true,
        lockHintAutoHideSeconds = (s?.get("lockHintAutoHideSeconds") as? Number)?.toInt() ?: 3,
        smartRotationEnabled = (s?.get("smartRotationEnabled") as? Boolean) ?: true,
        autoPauseOnExit = (s?.get("autoPauseOnExit") as? Boolean) ?: false,
        pauseOnAudioUnplug = (s?.get("pauseOnAudioUnplug") as? Boolean) ?: true,
        autoResumeOnAudioReconnect = (s?.get("autoResumeOnAudioReconnect") as? Boolean) ?: false,
        autoResumeAfterCall = (s?.get("autoResumeAfterCall") as? Boolean) ?: true,
      )

    val playlists =
      (map["playlists"] as? List<*>)
        ?.mapNotNull { entry ->
          val m = entry as? Map<*, *> ?: return@mapNotNull null
          val id = (m["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val name = (m["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val uris =
            (m["itemUris"] as? List<*>)
              ?.mapNotNull { (it as? String)?.trim()?.takeIf { u -> u.isNotEmpty() } }
              .orEmpty()
          BackupMediaPlaylist(
            id = id,
            name = name,
            itemUris = uris,
            createdAtMs = (m["createdAtMs"] as? Number)?.toLong() ?: 0L,
          )
        }.orEmpty()

    val bookmarksByKey =
      (map["bookmarksByKey"] as? Map<*, *>)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = (k as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val arr = v as? List<*> ?: return@mapNotNull null
          val items =
            arr.mapNotNull { entry ->
              val m = entry as? Map<*, *> ?: return@mapNotNull null
              val id = (m["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
              BackupVideoBookmark(
                id = id,
                positionMs = ((m["positionMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                label = (m["label"] as? String).orEmpty(),
                createdAtMs = (m["createdAtMs"] as? Number)?.toLong() ?: 0L,
              )
            }
          if (items.isEmpty()) null else key to items
        }?.toMap(LinkedHashMap())
        .orEmpty()

    val seriesPrefsByKey =
      (map["seriesPrefsByKey"] as? Map<*, *>)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = (k as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val m = v as? Map<*, *> ?: return@mapNotNull null
          key to
            BackupSeriesPlaybackPref(
              audioLang = (m["audioLang"] as? String)?.takeIf { it.isNotBlank() },
              audioLabel = (m["audioLabel"] as? String)?.takeIf { it.isNotBlank() },
              subtitleModeCode = (m["subtitleModeCode"] as? Number)?.toInt() ?: 0,
              subtitleLang = (m["subtitleLang"] as? String)?.takeIf { it.isNotBlank() },
              subtitleLabel = (m["subtitleLabel"] as? String)?.takeIf { it.isNotBlank() },
              skipOpeningSec = ((m["skipOpeningSec"] as? Number)?.toInt() ?: 85).coerceIn(15, 300),
              updatedAtMs = (m["updatedAtMs"] as? Number)?.toLong() ?: 0L,
            )
        }?.toMap(LinkedHashMap())
        .orEmpty()

    val positionsByKey =
      (map["positionsByKey"] as? Map<*, *>)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = (k as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val m = v as? Map<*, *> ?: return@mapNotNull null
          val pos = (m["positionMs"] as? Number)?.toLong() ?: return@mapNotNull null
          if (pos <= 0L) return@mapNotNull null
          key to BackupPlayerPosition(positionMs = pos, updatedAtMs = (m["updatedAtMs"] as? Number)?.toLong() ?: 0L)
        }?.toMap(LinkedHashMap())
        .orEmpty()

    val playCountsByKey =
      (map["playCountsByKey"] as? Map<*, *>)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = (k as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val count = (v as? Number)?.toInt() ?: return@mapNotNull null
          if (count <= 0) null else key to count
        }?.toMap(LinkedHashMap())
        .orEmpty()

    val folderAliases =
      (map["folderAliases"] as? Map<*, *>)
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = (k as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val alias = (v as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          key to alias.take(60)
        }?.toMap(LinkedHashMap())
        .orEmpty()

    fun readStringSet(raw: Any?): Set<String> =
      (raw as? List<*>)
        ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
        ?.toCollection(LinkedHashSet())
        .orEmpty()

    fun readStringList(raw: Any?): List<String> =
      (raw as? List<*>)
        ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
        ?.distinct()
        .orEmpty()

    return PlayerLibraryBackup(
      settings = settings,
      playlists = playlists,
      bookmarksByKey = bookmarksByKey,
      seriesPrefsByKey = seriesPrefsByKey,
      watchedUris = readStringSet(map["watchedUris"]),
      positionsByKey = positionsByKey,
      playCountsByKey = playCountsByKey,
      folderAliases = folderAliases,
      hiddenFolderKeys = readStringSet(map["hiddenFolderKeys"]),
      pinnedFolderKeys = readStringSet(map["pinnedFolderKeys"]),
      recentWatchedUris = readStringList(map["recentWatchedUris"]),
      hiddenContinueUris = readStringSet(map["hiddenContinueUris"]),
      lastWatchedUri = (map["lastWatchedUri"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
    )
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: Any?, default: T): T {
    val name = raw as? String ?: return default
    return enumValues<T>().firstOrNull { it.name == name } ?: default
  }

  private fun StringBuilder.appendKey(name: String, first: Boolean = false) {
    if (!first) append(',')
    appendJson(name)
    append(':')
  }

  private fun StringBuilder.appendStr(name: String, value: String, first: Boolean = false) {
    appendKey(name, first)
    appendJson(value)
  }

  private fun StringBuilder.appendNullStr(name: String, value: String?, first: Boolean = false) {
    appendKey(name, first)
    if (value == null) append("null") else appendJson(value)
  }

  private fun StringBuilder.appendBool(name: String, value: Boolean, first: Boolean = false) {
    appendKey(name, first)
    append(value)
  }

  private fun StringBuilder.appendInt(name: String, value: Int, first: Boolean = false) {
    appendKey(name, first)
    append(value)
  }

  private fun StringBuilder.appendLong(name: String, value: Long, first: Boolean = false) {
    appendKey(name, first)
    append(value)
  }

  private fun StringBuilder.appendJson(value: String) {
    append('"')
    for (ch in value) {
      when (ch) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\b' -> append("\\b")
        '\u000C' -> append("\\f")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> {
          if (ch.code < 0x20) {
            append(String.format(Locale.US, "\\u%04x", ch.code))
          } else {
            append(ch)
          }
        }
      }
    }
    append('"')
  }
}

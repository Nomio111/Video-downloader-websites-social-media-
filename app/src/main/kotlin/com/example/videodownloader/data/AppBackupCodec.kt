package com.example.videodownloader.data

import java.util.Locale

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
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 1

    fun fromStore(store: SettingsStore): AppBackupSnapshot =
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
      store.setDownloadSpeedLimit(snapshot.downloadSpeedLimit?.trim()?.takeIf { it.isNotEmpty() })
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
      if (migratedOpds.isNotEmpty()) {
        store.setOpdsCatalogs(migratedOpds)
      }
      if (snapshot.customSearchSources.isNotEmpty()) {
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

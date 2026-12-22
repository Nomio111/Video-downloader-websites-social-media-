package com.example.videodownloader.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface SettingsStore {
  fun getSelectedQuality(): VideoQuality
  fun setSelectedQuality(quality: VideoQuality)

  fun getLastVideoQuality(): VideoQuality = VideoQuality.P720
  fun setLastVideoQuality(quality: VideoQuality) = Unit

  fun getAudioFormat(): AudioFormat
  fun setAudioFormat(format: AudioFormat)

  fun getIncludeSubtitles(): Boolean
  fun setIncludeSubtitles(enabled: Boolean)

  fun getAutoDownloadShared(): Boolean
  fun setAutoDownloadShared(enabled: Boolean)

  fun getUpdateChannel(): EngineUpdateChannel
  fun setUpdateChannel(channel: EngineUpdateChannel)

  fun getLastAutoUpdateCheckMs(): Long
  fun setLastAutoUpdateCheckMs(timestampMs: Long)

  fun getCustomSites(): List<QuickSiteShortcut> = emptyList()
  fun setCustomSites(sites: List<QuickSiteShortcut>) = Unit

  fun getHiddenQuickSiteUrls(): Set<String> = emptySet()
  fun setHiddenQuickSiteUrls(urls: Set<String>) = Unit

  fun getBrowserHistory(): List<BrowserHistoryItem> = emptyList()
  fun setBrowserHistory(history: List<BrowserHistoryItem>) = Unit

  fun isBrowserAdBlockEnabled(): Boolean = true
  fun setBrowserAdBlockEnabled(enabled: Boolean) = Unit

  fun getBrowserCaptureFilter(): BrowserCaptureFilter = BrowserCaptureFilter.ALL
  fun setBrowserCaptureFilter(filter: BrowserCaptureFilter) = Unit

  fun isAutoCheckAppUpdatesEnabled(): Boolean = true
  fun setAutoCheckAppUpdatesEnabled(enabled: Boolean) = Unit

  fun getLastAppUpdateCheckMs(): Long = 0L
  fun setLastAppUpdateCheckMs(timestampMs: Long) = Unit

  fun getSkippedAppUpdateTag(): String? = null
  fun setSkippedAppUpdateTag(tag: String?) = Unit

  fun getRemoveSponsors(): Boolean = false
  fun setRemoveSponsors(enabled: Boolean) = Unit

  fun getEmbedAudioMetadata(): Boolean = true
  fun setEmbedAudioMetadata(enabled: Boolean) = Unit

  fun isWifiOnlyDownloadsEnabled(): Boolean = false
  fun setWifiOnlyDownloadsEnabled(enabled: Boolean) = Unit

  fun getDownloadFolderUri(): String? = null
  fun getDownloadFolderLabel(): String? = null
  fun setDownloadFolder(treeUri: String?, displayLabel: String?) = Unit

  fun getAudioBitrate(): AudioBitrate = AudioBitrate.AUTO
  fun setAudioBitrate(bitrate: AudioBitrate) = Unit

  fun isEmbedLyricsEnabled(): Boolean = true
  fun setEmbedLyricsEnabled(enabled: Boolean) = Unit

  fun getMusicSource(): MusicSource = MusicSource.AUTO
  fun setMusicSource(source: MusicSource) = Unit

  fun getHiddenHistoryItemIds(): Set<String> = emptySet()
  fun setHiddenHistoryItemIds(ids: Set<String>) = Unit

  fun getCinemaCategory(): CinemaCategory = CinemaCategory.ALL
  fun setCinemaCategory(category: CinemaCategory) = Unit

  fun getCinemaSource(): CinemaSource = CinemaSource.AUTO
  fun setCinemaSource(source: CinemaSource) = Unit

  fun isCinemaFullLengthOnly(): Boolean = false
  fun setCinemaFullLengthOnly(enabled: Boolean) = Unit

  fun getBookCategory(): BookCategory = BookCategory.ALL
  fun setBookCategory(category: BookCategory) = Unit

  fun getBookFormat(): BookFormat = BookFormat.PDF
  fun setBookFormat(format: BookFormat) = Unit

  fun getBookSource(): BookSource = BookSource.AUTO
  fun setBookSource(source: BookSource) = Unit

  fun isUseBrowserCookiesEnabled(): Boolean = true
  fun setUseBrowserCookiesEnabled(enabled: Boolean) = Unit

  fun getMediaBookmarks(): List<MediaBookmark> = emptyList()
  fun setMediaBookmarks(bookmarks: List<MediaBookmark>) = Unit

  fun getProxyUrl(): String? = null
  fun setProxyUrl(url: String?) = Unit

  fun getThemeMode(): AppThemeMode = AppThemeMode.SYSTEM
  fun setThemeMode(mode: AppThemeMode) = Unit

  fun isDynamicColorEnabled(): Boolean = false
  fun setDynamicColorEnabled(enabled: Boolean) = Unit

  fun getAppLanguage(): AppLanguage = AppLanguage.SYSTEM
  fun setAppLanguage(language: AppLanguage) = Unit

  fun getOpdsCatalogUrl(): String? = null
  fun setOpdsCatalogUrl(url: String?) = Unit

  fun getOpdsCatalogs(): List<OpdsCatalogEntry> =
    OpdsCatalogCodec.migrateIfNeeded(emptyList(), getOpdsCatalogUrl())

  fun setOpdsCatalogs(catalogs: List<OpdsCatalogEntry>) {
    setOpdsCatalogUrl(catalogs.firstOrNull { it.enabled }?.url)
  }

  fun getCustomSearchSources(): List<CustomSearchSource> = emptyList()
  fun setCustomSearchSources(sources: List<CustomSearchSource>) = Unit

  fun getHiddenCinemaSources(): Set<String> = emptySet()
  fun setHiddenCinemaSources(names: Set<String>) = Unit

  fun getHiddenMusicSources(): Set<String> = emptySet()
  fun setHiddenMusicSources(names: Set<String>) = Unit

  fun getHiddenBookSources(): Set<String> = emptySet()
  fun setHiddenBookSources(names: Set<String>) = Unit

  fun getSourceLabelOverrides(): Map<String, String> = emptyMap()
  fun setSourceLabelOverrides(overrides: Map<String, String>) = Unit

  fun hasPromptedNotificationPermission(): Boolean = false
  fun setPromptedNotificationPermission(prompted: Boolean) = Unit

  fun isBrowserDarkModeEnabled(): Boolean = false
  fun setBrowserDarkModeEnabled(enabled: Boolean) = Unit

  fun getPreferredAudioLanguage(): MediaLanguagePreference = MediaLanguagePreference.AUTO
  fun setPreferredAudioLanguage(language: MediaLanguagePreference) = Unit

  fun getPreferredSubtitleLanguage(): MediaLanguagePreference = MediaLanguagePreference.AUTO
  fun setPreferredSubtitleLanguage(language: MediaLanguagePreference) = Unit

  fun getDownloadSpeedLimit(): String? = null
  fun setDownloadSpeedLimit(limit: String?) = Unit

  fun isScheduleEnabled(): Boolean = false
  fun setScheduleEnabled(enabled: Boolean) = Unit

  fun getScheduleStartHour(): Int = 1
  fun setScheduleStartHour(hour: Int) = Unit

  fun getScheduleEndHour(): Int = 7
  fun setScheduleEndHour(hour: Int) = Unit

  fun isChargingOnlyEnabled(): Boolean = false
  fun setChargingOnlyEnabled(enabled: Boolean) = Unit

  fun isStripTrackingEnabled(): Boolean = true
  fun setStripTrackingEnabled(enabled: Boolean) = Unit

  fun getBrowserSearchEngine(): BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO
  fun setBrowserSearchEngine(engine: BrowserSearchEngine) = Unit

  fun getBrowserUserAgentProfile(): BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE
  fun setBrowserUserAgentProfile(profile: BrowserUserAgentProfile) = Unit

  fun getBrowserCustomUserAgent(): String? = null
  fun setBrowserCustomUserAgent(userAgent: String?) = Unit

  fun getConcurrentFragments(): Int = DEFAULT_CONCURRENT_FRAGMENTS
  fun setConcurrentFragments(count: Int) = Unit

  fun isSkipDuplicatesEnabled(): Boolean = true
  fun setSkipDuplicatesEnabled(enabled: Boolean) = Unit

  fun getDownloadedUrlArchive(): Set<String> = emptySet()
  fun setDownloadedUrlArchive(urls: Set<String>) = Unit

  fun getBrowserBlockedDomains(): Set<String> = emptySet()
  fun setBrowserBlockedDomains(domains: Set<String>) = Unit

  fun isConfirmBeforeDeleteEnabled(): Boolean = true
  fun setConfirmBeforeDeleteEnabled(enabled: Boolean) = Unit

  fun getMusicSources(): Set<MusicSource> = setOf(getMusicSource())
  fun setMusicSources(sources: Set<MusicSource>) {
    setMusicSource(sources.firstOrNull() ?: MusicSource.AUTO)
  }

  fun getCinemaSources(): Set<CinemaSource> = setOf(getCinemaSource())
  fun setCinemaSources(sources: Set<CinemaSource>) {
    setCinemaSource(sources.firstOrNull() ?: CinemaSource.AUTO)
  }

  fun getBookSources(): Set<BookSource> = setOf(getBookSource())
  fun setBookSources(sources: Set<BookSource>) {
    setBookSource(sources.firstOrNull() ?: BookSource.AUTO)
  }

  fun getWatchLaterItems(): List<WatchLaterItem> = emptyList()
  fun setWatchLaterItems(items: List<WatchLaterItem>) = Unit

  fun recordDownloadedUrls(vararg urls: String?) {
    if (urls.all { it.isNullOrBlank() }) return
    setDownloadedUrlArchive(DownloadArchiveHelper.addToArchive(getDownloadedUrlArchive(), *urls))
  }
}

/** Encodes/decodes custom quick sites as tab-separated lines for SharedPreferences storage. */
object QuickSiteCodec {
  fun encode(sites: List<QuickSiteShortcut>): String =
    sites.joinToString("\n") { site ->
      val cleanName = sanitizeField(site.name)
      val cleanUrl = sanitizeField(site.url)
      val cleanSubtitle = sanitizeField(site.subtitle)
      "$cleanName\t$cleanUrl\t$cleanSubtitle"
    }

  fun decode(raw: String?): List<QuickSiteShortcut> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw
      .lineSequence()
      .mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t', limit = 3)
        if (parts.size < 2) return@mapNotNull null
        val name = parts[0].trim()
        val url = UrlParser.normalizeUserUrl(parts[1]) ?: return@mapNotNull null
        val subtitle = parts.getOrNull(2)?.trim().orEmpty().ifEmpty { url }
        if (name.isEmpty()) return@mapNotNull null
        QuickSiteShortcut(
          name = name,
          url = url,
          subtitle = subtitle,
          isCustom = true,
        )
      }
      .toList()
  }

  private fun sanitizeField(value: String): String =
    value.replace(Regex("[\r\n\t]+"), " ").trim()
}

/** Encodes/decodes browser history entries as tab-separated lines for SharedPreferences storage. */
object BrowserHistoryCodec {
  const val MAX_ITEMS = 100

  fun encode(items: List<BrowserHistoryItem>): String =
    items.take(MAX_ITEMS).joinToString("\n") { item ->
      val cleanTitle = sanitizeField(item.title)
      val cleanUrl = sanitizeField(item.url)
      "${item.visitedAtMs}\t$cleanTitle\t$cleanUrl"
    }

  fun decode(raw: String?): List<BrowserHistoryItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw
      .lineSequence()
      .mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t', limit = 3)
        if (parts.size < 3) return@mapNotNull null
        val timestamp = parts[0].toLongOrNull() ?: return@mapNotNull null
        val title = parts[1].trim()
        val url = UrlParser.normalizeUserUrl(parts[2]) ?: return@mapNotNull null
        BrowserHistoryItem(
          url = url,
          title = title.ifEmpty { url },
          visitedAtMs = timestamp,
        )
      }
      .take(MAX_ITEMS)
      .toList()
  }

  private fun sanitizeField(value: String): String =
    value.replace(Regex("[\r\n\t]+"), " ").trim()
}

/** Persists lightweight user preferences in SharedPreferences. */
class AppPreferences(context: Context) : SettingsStore {
  private val prefs = context.getSharedPreferences("video_downloader_prefs", Context.MODE_PRIVATE)
  private val _themeModeFlow = MutableStateFlow(readThemeMode())
  val themeModeFlow: StateFlow<AppThemeMode> = _themeModeFlow.asStateFlow()
  private val _dynamicColorFlow = MutableStateFlow(readDynamicColorEnabled())
  val dynamicColorFlow: StateFlow<Boolean> = _dynamicColorFlow.asStateFlow()
  private val _languageFlow = MutableStateFlow(readAppLanguage())
  val languageFlow: StateFlow<AppLanguage> = _languageFlow.asStateFlow()
  private val _watchLaterItemsFlow = MutableStateFlow(readWatchLaterItems())
  val watchLaterItemsFlow: StateFlow<List<WatchLaterItem>> = _watchLaterItemsFlow.asStateFlow()

  private fun readWatchLaterItems(): List<WatchLaterItem> =
    WatchLaterCodec.decode(prefs.getString(KEY_WATCH_LATER_ITEMS, null))

  private fun readThemeMode(): AppThemeMode {
    val raw = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
    return AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
  }

  private fun readDynamicColorEnabled(): Boolean =
    prefs.getBoolean(KEY_DYNAMIC_COLOR, false)

  private fun readAppLanguage(): AppLanguage {
    val raw = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.name)
    return AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.SYSTEM
  }

  override fun getSelectedQuality(): VideoQuality {
    val name = prefs.getString(KEY_SELECTED_QUALITY, VideoQuality.P720.name)
    return VideoQuality.entries.firstOrNull { it.name == name } ?: VideoQuality.P720
  }

  override fun setSelectedQuality(quality: VideoQuality) {
    prefs.edit().apply {
      putString(KEY_SELECTED_QUALITY, quality.name)
      if (!quality.isAudioOnly && !quality.isGif) {
        putString(KEY_LAST_VIDEO_QUALITY, quality.name)
      }
    }.apply()
  }

  override fun getLastVideoQuality(): VideoQuality {
    val raw = prefs.getString(KEY_LAST_VIDEO_QUALITY, null)
    val saved = raw?.let { name -> VideoQuality.entries.firstOrNull { it.name == name } }
    if (saved != null && !saved.isAudioOnly && !saved.isGif) return saved
    val current = getSelectedQuality()
    return if (!current.isAudioOnly && !current.isGif) current else VideoQuality.P720
  }

  override fun setLastVideoQuality(quality: VideoQuality) {
    if (quality.isAudioOnly || quality.isGif) return
    prefs.edit().putString(KEY_LAST_VIDEO_QUALITY, quality.name).apply()
  }

  override fun getAudioFormat(): AudioFormat {
    val name = prefs.getString(KEY_AUDIO_FORMAT, AudioFormat.M4A.name)
    return AudioFormat.entries.firstOrNull { it.name == name } ?: AudioFormat.M4A
  }

  override fun setAudioFormat(format: AudioFormat) {
    prefs.edit().putString(KEY_AUDIO_FORMAT, format.name).apply()
  }

  override fun getIncludeSubtitles(): Boolean = prefs.getBoolean(KEY_SUBTITLES, false)

  override fun setIncludeSubtitles(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SUBTITLES, enabled).apply()
  }

  override fun getAutoDownloadShared(): Boolean = prefs.getBoolean(KEY_AUTO_DOWNLOAD_SHARED, false)

  override fun setAutoDownloadShared(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_SHARED, enabled).apply()
  }

  override fun getUpdateChannel(): EngineUpdateChannel {
    val name = prefs.getString(KEY_UPDATE_CHANNEL, EngineUpdateChannel.STABLE.name)
    return EngineUpdateChannel.entries.firstOrNull { it.name == name } ?: EngineUpdateChannel.STABLE
  }

  override fun setUpdateChannel(channel: EngineUpdateChannel) {
    prefs.edit().putString(KEY_UPDATE_CHANNEL, channel.name).apply()
  }

  override fun getLastAutoUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_AUTO_UPDATE_MS, 0L)

  override fun setLastAutoUpdateCheckMs(timestampMs: Long) {
    prefs.edit().putLong(KEY_LAST_AUTO_UPDATE_MS, timestampMs).apply()
  }

  override fun getCustomSites(): List<QuickSiteShortcut> =
    QuickSiteCodec.decode(prefs.getString(KEY_CUSTOM_SITES, null))

  override fun setCustomSites(sites: List<QuickSiteShortcut>) {
    prefs.edit().putString(KEY_CUSTOM_SITES, QuickSiteCodec.encode(sites)).apply()
  }

  override fun getHiddenQuickSiteUrls(): Set<String> =
    prefs.getStringSet(KEY_HIDDEN_QUICK_SITES, emptySet()).orEmpty().toSet()

  override fun setHiddenQuickSiteUrls(urls: Set<String>) {
    prefs.edit().putStringSet(KEY_HIDDEN_QUICK_SITES, urls.toSet()).apply()
  }

  override fun getBrowserHistory(): List<BrowserHistoryItem> =
    BrowserHistoryCodec.decode(prefs.getString(KEY_BROWSER_HISTORY, null))

  override fun setBrowserHistory(history: List<BrowserHistoryItem>) {
    prefs.edit().putString(KEY_BROWSER_HISTORY, BrowserHistoryCodec.encode(history)).apply()
  }

  override fun isBrowserAdBlockEnabled(): Boolean =
    prefs.getBoolean(KEY_BROWSER_AD_BLOCK, true)

  override fun setBrowserAdBlockEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_BROWSER_AD_BLOCK, enabled).apply()
  }

  override fun getBrowserCaptureFilter(): BrowserCaptureFilter {
    val raw = prefs.getString(KEY_BROWSER_CAPTURE_FILTER, BrowserCaptureFilter.ALL.name)
    return BrowserCaptureFilter.entries.firstOrNull { it.name == raw } ?: BrowserCaptureFilter.ALL
  }

  override fun setBrowserCaptureFilter(filter: BrowserCaptureFilter) {
    prefs.edit().putString(KEY_BROWSER_CAPTURE_FILTER, filter.name).apply()
  }

  override fun isAutoCheckAppUpdatesEnabled(): Boolean =
    prefs.getBoolean(KEY_AUTO_CHECK_APP_UPDATES, true)

  override fun setAutoCheckAppUpdatesEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_CHECK_APP_UPDATES, enabled).apply()
  }

  override fun getLastAppUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_APP_UPDATE_CHECK_MS, 0L)

  override fun setLastAppUpdateCheckMs(timestampMs: Long) {
    prefs.edit().putLong(KEY_LAST_APP_UPDATE_CHECK_MS, timestampMs).apply()
  }

  override fun getSkippedAppUpdateTag(): String? =
    prefs.getString(KEY_SKIPPED_APP_UPDATE_TAG, null)

  override fun setSkippedAppUpdateTag(tag: String?) {
    prefs.edit().putString(KEY_SKIPPED_APP_UPDATE_TAG, tag).apply()
  }

  override fun getRemoveSponsors(): Boolean = prefs.getBoolean(KEY_SPONSORBLOCK_REMOVE, false)

  override fun setRemoveSponsors(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SPONSORBLOCK_REMOVE, enabled).apply()
  }

  override fun getEmbedAudioMetadata(): Boolean =
    prefs.getBoolean(KEY_EMBED_AUDIO_METADATA, true)

  override fun setEmbedAudioMetadata(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_EMBED_AUDIO_METADATA, enabled).apply()
  }

  override fun isWifiOnlyDownloadsEnabled(): Boolean =
    prefs.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, false)

  override fun setWifiOnlyDownloadsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_WIFI_ONLY_DOWNLOADS, enabled).apply()
  }

  override fun getDownloadFolderUri(): String? =
    prefs.getString(KEY_DOWNLOAD_FOLDER_URI, null)?.takeIf { it.isNotBlank() }

  override fun getDownloadFolderLabel(): String? =
    prefs.getString(KEY_DOWNLOAD_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }

  override fun setDownloadFolder(treeUri: String?, displayLabel: String?) {
    prefs.edit().apply {
      if (treeUri.isNullOrBlank()) {
        remove(KEY_DOWNLOAD_FOLDER_URI)
        remove(KEY_DOWNLOAD_FOLDER_LABEL)
      } else {
        putString(KEY_DOWNLOAD_FOLDER_URI, treeUri)
        if (displayLabel.isNullOrBlank()) {
          remove(KEY_DOWNLOAD_FOLDER_LABEL)
        } else {
          putString(KEY_DOWNLOAD_FOLDER_LABEL, displayLabel)
        }
      }
      apply()
    }
  }

  override fun getAudioBitrate(): AudioBitrate {
    val raw = prefs.getString(KEY_AUDIO_BITRATE, AudioBitrate.AUTO.name)
    return AudioBitrate.entries.firstOrNull { it.name == raw } ?: AudioBitrate.AUTO
  }

  override fun setAudioBitrate(bitrate: AudioBitrate) {
    prefs.edit().putString(KEY_AUDIO_BITRATE, bitrate.name).apply()
  }

  override fun isEmbedLyricsEnabled(): Boolean = prefs.getBoolean(KEY_EMBED_LYRICS, true)

  override fun setEmbedLyricsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_EMBED_LYRICS, enabled).apply()
  }

  override fun getMusicSource(): MusicSource {
    val raw = prefs.getString(KEY_MUSIC_SOURCE, MusicSource.AUTO.name)
    return MusicSource.entries.firstOrNull { it.name == raw } ?: MusicSource.AUTO
  }

  override fun setMusicSource(source: MusicSource) {
    prefs.edit().putString(KEY_MUSIC_SOURCE, source.name).apply()
  }

  override fun getHiddenHistoryItemIds(): Set<String> {
    val raw = prefs.getString(KEY_HIDDEN_HISTORY_IDS, null).orEmpty()
    if (raw.isBlank()) return emptySet()
    return raw
      .lineSequence()
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .toCollection(LinkedHashSet())
  }

  override fun setHiddenHistoryItemIds(ids: Set<String>) {
    val encoded =
      ids
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()
        .takeLast(MAX_HIDDEN_HISTORY_IDS)
        .joinToString("\n")
    prefs.edit().apply {
      if (encoded.isEmpty()) remove(KEY_HIDDEN_HISTORY_IDS) else putString(KEY_HIDDEN_HISTORY_IDS, encoded)
      apply()
    }
  }

  override fun getCinemaCategory(): CinemaCategory {
    val raw = prefs.getString(KEY_CINEMA_CATEGORY, CinemaCategory.ALL.name)
    return CinemaCategory.entries.firstOrNull { it.name == raw } ?: CinemaCategory.ALL
  }

  override fun setCinemaCategory(category: CinemaCategory) {
    prefs.edit().putString(KEY_CINEMA_CATEGORY, category.name).apply()
  }

  override fun getCinemaSource(): CinemaSource {
    val raw = prefs.getString(KEY_CINEMA_SOURCE, CinemaSource.AUTO.name)
    return CinemaSource.entries.firstOrNull { it.name == raw } ?: CinemaSource.AUTO
  }

  override fun setCinemaSource(source: CinemaSource) {
    prefs.edit().putString(KEY_CINEMA_SOURCE, source.name).apply()
  }

  override fun isCinemaFullLengthOnly(): Boolean =
    prefs.getBoolean(KEY_CINEMA_FULL_LENGTH_ONLY, false)

  override fun setCinemaFullLengthOnly(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_CINEMA_FULL_LENGTH_ONLY, enabled).apply()
  }

  override fun getBookCategory(): BookCategory {
    val raw = prefs.getString(KEY_BOOK_CATEGORY, BookCategory.ALL.name)
    return BookCategory.entries.firstOrNull { it.name == raw } ?: BookCategory.ALL
  }

  override fun setBookCategory(category: BookCategory) {
    prefs.edit().putString(KEY_BOOK_CATEGORY, category.name).apply()
  }

  override fun getBookFormat(): BookFormat {
    val raw = prefs.getString(KEY_BOOK_FORMAT, BookFormat.PDF.name)
    return BookFormat.entries.firstOrNull { it.name == raw } ?: BookFormat.PDF
  }

  override fun setBookFormat(format: BookFormat) {
    prefs.edit().putString(KEY_BOOK_FORMAT, format.name).apply()
  }

  override fun getBookSource(): BookSource {
    val raw = prefs.getString(KEY_BOOK_SOURCE, BookSource.AUTO.name)
    return BookSource.entries.firstOrNull { it.name == raw } ?: BookSource.AUTO
  }

  override fun setBookSource(source: BookSource) {
    prefs.edit().putString(KEY_BOOK_SOURCE, source.name).apply()
  }

  override fun isUseBrowserCookiesEnabled(): Boolean =
    prefs.getBoolean(KEY_USE_BROWSER_COOKIES, true)

  override fun setUseBrowserCookiesEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_USE_BROWSER_COOKIES, enabled).apply()
  }

  override fun getMediaBookmarks(): List<MediaBookmark> =
    MediaBookmarkCodec.decode(prefs.getString(KEY_MEDIA_BOOKMARKS, null))

  override fun setMediaBookmarks(bookmarks: List<MediaBookmark>) {
    val encoded = MediaBookmarkCodec.encode(bookmarks)
    prefs.edit().putString(KEY_MEDIA_BOOKMARKS, encoded).apply()
  }

  override fun getProxyUrl(): String? =
    prefs.getString(KEY_PROXY_URL, null)?.trim()?.takeIf { it.isNotEmpty() }

  override fun setProxyUrl(url: String?) {
    val clean = url?.trim()?.takeIf { it.isNotEmpty() }
    prefs.edit().apply {
      if (clean == null) remove(KEY_PROXY_URL) else putString(KEY_PROXY_URL, clean)
      apply()
    }
    NetworkProxyHelper.proxyUrl = clean
  }

  override fun getThemeMode(): AppThemeMode = readThemeMode()

  override fun setThemeMode(mode: AppThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    _themeModeFlow.value = mode
  }

  override fun isDynamicColorEnabled(): Boolean = readDynamicColorEnabled()

  override fun setDynamicColorEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    _dynamicColorFlow.value = enabled
  }

  override fun getAppLanguage(): AppLanguage = readAppLanguage()

  override fun setAppLanguage(language: AppLanguage) {
    prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
    _languageFlow.value = language
  }

  override fun getOpdsCatalogUrl(): String? =
    prefs.getString(KEY_OPDS_CATALOG_URL, null)?.trim()?.takeIf { it.isNotEmpty() }

  override fun setOpdsCatalogUrl(url: String?) {
    val clean = url?.trim()?.takeIf { it.isNotEmpty() }
    prefs.edit().apply {
      if (clean == null) remove(KEY_OPDS_CATALOG_URL) else putString(KEY_OPDS_CATALOG_URL, clean)
      apply()
    }
  }

  override fun getOpdsCatalogs(): List<OpdsCatalogEntry> {
    val decoded = OpdsCatalogCodec.decode(prefs.getString(KEY_OPDS_CATALOGS, null))
    return OpdsCatalogCodec.migrateIfNeeded(decoded, getOpdsCatalogUrl())
  }

  override fun setOpdsCatalogs(catalogs: List<OpdsCatalogEntry>) {
    val encoded = OpdsCatalogCodec.encode(catalogs)
    val firstEnabled = catalogs.firstOrNull { it.enabled }?.url
    prefs.edit().apply {
      if (encoded.isBlank()) remove(KEY_OPDS_CATALOGS) else putString(KEY_OPDS_CATALOGS, encoded)
      if (firstEnabled == null) remove(KEY_OPDS_CATALOG_URL) else putString(KEY_OPDS_CATALOG_URL, firstEnabled)
      apply()
    }
  }

  private val _sourcesRevisionFlow = MutableStateFlow(0L)
  val sourcesRevisionFlow: StateFlow<Long> = _sourcesRevisionFlow.asStateFlow()

  override fun getCustomSearchSources(): List<CustomSearchSource> =
    CustomSearchSourceCodec.decode(prefs.getString(KEY_CUSTOM_SEARCH_SOURCES, null))

  override fun setCustomSearchSources(sources: List<CustomSearchSource>) {
    val encoded = CustomSearchSourceCodec.encode(sources)
    prefs.edit().apply {
      if (encoded.isBlank()) remove(KEY_CUSTOM_SEARCH_SOURCES) else putString(KEY_CUSTOM_SEARCH_SOURCES, encoded)
      apply()
    }
    _sourcesRevisionFlow.value++
  }

  override fun getHiddenCinemaSources(): Set<String> =
    prefs.getStringSet(KEY_HIDDEN_CINEMA_SOURCES, emptySet())?.toSet().orEmpty()

  override fun setHiddenCinemaSources(names: Set<String>) {
    prefs.edit().putStringSet(KEY_HIDDEN_CINEMA_SOURCES, names.toSet()).apply()
    _sourcesRevisionFlow.value++
  }

  override fun getHiddenMusicSources(): Set<String> =
    prefs.getStringSet(KEY_HIDDEN_MUSIC_SOURCES, emptySet())?.toSet().orEmpty()

  override fun setHiddenMusicSources(names: Set<String>) {
    prefs.edit().putStringSet(KEY_HIDDEN_MUSIC_SOURCES, names.toSet()).apply()
    _sourcesRevisionFlow.value++
  }

  override fun getHiddenBookSources(): Set<String> =
    prefs.getStringSet(KEY_HIDDEN_BOOK_SOURCES, emptySet())?.toSet().orEmpty()

  override fun setHiddenBookSources(names: Set<String>) {
    prefs.edit().putStringSet(KEY_HIDDEN_BOOK_SOURCES, names.toSet()).apply()
    _sourcesRevisionFlow.value++
  }

  override fun getSourceLabelOverrides(): Map<String, String> =
    SourceVisibilityHelper.decodeLabelOverrides(prefs.getString(KEY_SOURCE_LABEL_OVERRIDES, null))

  override fun setSourceLabelOverrides(overrides: Map<String, String>) {
    val encoded = SourceVisibilityHelper.encodeLabelOverrides(overrides)
    prefs.edit().apply {
      if (encoded.isBlank()) remove(KEY_SOURCE_LABEL_OVERRIDES) else putString(KEY_SOURCE_LABEL_OVERRIDES, encoded)
      apply()
    }
    _sourcesRevisionFlow.value++
  }

  override fun hasPromptedNotificationPermission(): Boolean =
    prefs.getBoolean(KEY_PROMPTED_NOTIF_PERM, false)

  override fun setPromptedNotificationPermission(prompted: Boolean) {
    prefs.edit().putBoolean(KEY_PROMPTED_NOTIF_PERM, prompted).apply()
  }

  override fun isBrowserDarkModeEnabled(): Boolean =
    prefs.getBoolean(KEY_BROWSER_DARK_MODE, false)

  override fun setBrowserDarkModeEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_BROWSER_DARK_MODE, enabled).apply()
  }

  override fun getPreferredAudioLanguage(): MediaLanguagePreference {
    val raw = prefs.getString(KEY_PREFERRED_AUDIO_LANG, null)
    return MediaLanguagePreference.entries.firstOrNull { it.name == raw }
      ?: MediaLanguagePreference.AUTO
  }

  override fun setPreferredAudioLanguage(language: MediaLanguagePreference) {
    prefs.edit().putString(KEY_PREFERRED_AUDIO_LANG, language.name).apply()
  }

  override fun getPreferredSubtitleLanguage(): MediaLanguagePreference {
    val raw = prefs.getString(KEY_PREFERRED_SUBTITLE_LANG, null)
    return MediaLanguagePreference.entries.firstOrNull { it.name == raw }
      ?: MediaLanguagePreference.AUTO
  }

  override fun setPreferredSubtitleLanguage(language: MediaLanguagePreference) {
    prefs.edit().putString(KEY_PREFERRED_SUBTITLE_LANG, language.name).apply()
  }

  override fun getDownloadSpeedLimit(): String? =
    prefs.getString(KEY_DOWNLOAD_SPEED_LIMIT, null)?.trim()?.takeIf { it.isNotEmpty() }

  override fun setDownloadSpeedLimit(limit: String?) {
    val clean = limit?.trim()?.takeIf { it.isNotEmpty() }
    prefs.edit().apply {
      if (clean == null) remove(KEY_DOWNLOAD_SPEED_LIMIT) else putString(KEY_DOWNLOAD_SPEED_LIMIT, clean)
      apply()
    }
  }

  override fun isScheduleEnabled(): Boolean =
    prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)

  override fun setScheduleEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SCHEDULE_ENABLED, enabled).apply()
  }

  override fun getScheduleStartHour(): Int =
    prefs.getInt(KEY_SCHEDULE_START_HOUR, 1).coerceIn(0, 23)

  override fun setScheduleStartHour(hour: Int) {
    prefs.edit().putInt(KEY_SCHEDULE_START_HOUR, hour.coerceIn(0, 23)).apply()
  }

  override fun getScheduleEndHour(): Int =
    prefs.getInt(KEY_SCHEDULE_END_HOUR, 7).coerceIn(0, 23)

  override fun setScheduleEndHour(hour: Int) {
    prefs.edit().putInt(KEY_SCHEDULE_END_HOUR, hour.coerceIn(0, 23)).apply()
  }

  override fun isChargingOnlyEnabled(): Boolean =
    prefs.getBoolean(KEY_CHARGING_ONLY, false)

  override fun setChargingOnlyEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_CHARGING_ONLY, enabled).apply()
  }

  override fun isStripTrackingEnabled(): Boolean =
    prefs.getBoolean(KEY_STRIP_TRACKING, true)

  override fun setStripTrackingEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_STRIP_TRACKING, enabled).apply()
  }

  override fun getBrowserSearchEngine(): BrowserSearchEngine {
    val raw = prefs.getString(KEY_BROWSER_SEARCH_ENGINE, null)
    return BrowserSearchEngine.entries.firstOrNull { it.name == raw }
      ?: BrowserSearchEngine.DUCKDUCKGO
  }

  override fun setBrowserSearchEngine(engine: BrowserSearchEngine) {
    prefs.edit().putString(KEY_BROWSER_SEARCH_ENGINE, engine.name).apply()
  }

  override fun getBrowserUserAgentProfile(): BrowserUserAgentProfile {
    val raw = prefs.getString(KEY_BROWSER_USER_AGENT_PROFILE, null)
    return BrowserUserAgentProfile.entries.firstOrNull { it.name == raw }
      ?: BrowserUserAgentProfile.MOBILE
  }

  override fun setBrowserUserAgentProfile(profile: BrowserUserAgentProfile) {
    prefs.edit().putString(KEY_BROWSER_USER_AGENT_PROFILE, profile.name).apply()
  }

  override fun getBrowserCustomUserAgent(): String? =
    prefs.getString(KEY_BROWSER_CUSTOM_USER_AGENT, null)?.trim()?.takeIf { it.isNotEmpty() }

  override fun setBrowserCustomUserAgent(userAgent: String?) {
    val normalized = userAgent?.trim()?.takeIf { it.isNotEmpty() }
    prefs.edit().apply {
      if (normalized == null) {
        remove(KEY_BROWSER_CUSTOM_USER_AGENT)
      } else {
        putString(KEY_BROWSER_CUSTOM_USER_AGENT, normalized)
      }
    }.apply()
  }

  override fun getConcurrentFragments(): Int =
    normalizeConcurrentFragments(prefs.getInt(KEY_CONCURRENT_FRAGMENTS, DEFAULT_CONCURRENT_FRAGMENTS))

  override fun setConcurrentFragments(count: Int) {
    prefs.edit().putInt(KEY_CONCURRENT_FRAGMENTS, normalizeConcurrentFragments(count)).apply()
  }

  override fun isSkipDuplicatesEnabled(): Boolean =
    prefs.getBoolean(KEY_SKIP_DUPLICATES, true)

  override fun setSkipDuplicatesEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SKIP_DUPLICATES, enabled).apply()
  }

  override fun getDownloadedUrlArchive(): Set<String> {
    val raw = prefs.getString(KEY_DOWNLOADED_URL_ARCHIVE, null).orEmpty()
    if (raw.isBlank()) return emptySet()
    return raw.lineSequence().filter { it.isNotBlank() }.toCollection(LinkedHashSet())
  }

  override fun setDownloadedUrlArchive(urls: Set<String>) {
    val trimmed = DownloadArchiveHelper.addToArchive(emptySet(), *urls.toTypedArray())
    prefs.edit().apply {
      if (trimmed.isEmpty()) {
        remove(KEY_DOWNLOADED_URL_ARCHIVE)
      } else {
        putString(KEY_DOWNLOADED_URL_ARCHIVE, trimmed.joinToString("\n"))
      }
    }.apply()
  }

  override fun getBrowserBlockedDomains(): Set<String> {
    val raw = prefs.getString(KEY_BROWSER_BLOCKED_DOMAINS, null).orEmpty()
    if (raw.isBlank()) return emptySet()
    return raw
      .lineSequence()
      .mapNotNull { BrowserAdBlocker.extractNormalizedDomain(it) }
      .toCollection(LinkedHashSet())
  }

  override fun setBrowserBlockedDomains(domains: Set<String>) {
    val normalized =
      domains
        .mapNotNull { BrowserAdBlocker.extractNormalizedDomain(it) }
        .toCollection(LinkedHashSet())
    prefs.edit().apply {
      if (normalized.isEmpty()) {
        remove(KEY_BROWSER_BLOCKED_DOMAINS)
      } else {
        putString(KEY_BROWSER_BLOCKED_DOMAINS, normalized.joinToString("\n"))
      }
    }.apply()
  }

  override fun isConfirmBeforeDeleteEnabled(): Boolean =
    prefs.getBoolean(KEY_CONFIRM_BEFORE_DELETE, true)

  override fun setConfirmBeforeDeleteEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_CONFIRM_BEFORE_DELETE, enabled).apply()
  }

  override fun getMusicSources(): Set<MusicSource> {
    val raw = prefs.getString(KEY_MUSIC_SOURCES, null).orEmpty()
    if (raw.isBlank()) return setOf(getMusicSource())
    val parsed = raw.split(',').mapNotNull { token -> MusicSource.entries.firstOrNull { it.name == token } }
    return MultiSourceSearchHelper.normalizeSelection(parsed, MusicSource.AUTO)
  }

  override fun setMusicSources(sources: Set<MusicSource>) {
    val normalized = MultiSourceSearchHelper.normalizeSelection(sources, MusicSource.AUTO)
    prefs.edit()
      .putString(KEY_MUSIC_SOURCES, normalized.joinToString(",") { it.name })
      .putString(KEY_MUSIC_SOURCE, normalized.first().name)
      .apply()
  }

  override fun getCinemaSources(): Set<CinemaSource> {
    val raw = prefs.getString(KEY_CINEMA_SOURCES, null).orEmpty()
    if (raw.isBlank()) return setOf(getCinemaSource())
    val parsed = raw.split(',').mapNotNull { token -> CinemaSource.entries.firstOrNull { it.name == token } }
    return MultiSourceSearchHelper.normalizeSelection(parsed, CinemaSource.AUTO)
  }

  override fun setCinemaSources(sources: Set<CinemaSource>) {
    val normalized = MultiSourceSearchHelper.normalizeSelection(sources, CinemaSource.AUTO)
    prefs.edit()
      .putString(KEY_CINEMA_SOURCES, normalized.joinToString(",") { it.name })
      .putString(KEY_CINEMA_SOURCE, normalized.first().name)
      .apply()
  }

  override fun getBookSources(): Set<BookSource> {
    val raw = prefs.getString(KEY_BOOK_SOURCES, null).orEmpty()
    if (raw.isBlank()) return setOf(getBookSource())
    val parsed = raw.split(',').mapNotNull { token -> BookSource.entries.firstOrNull { it.name == token } }
    return MultiSourceSearchHelper.normalizeSelection(parsed, BookSource.AUTO)
  }

  override fun setBookSources(sources: Set<BookSource>) {
    val normalized = MultiSourceSearchHelper.normalizeSelection(sources, BookSource.AUTO)
    prefs.edit()
      .putString(KEY_BOOK_SOURCES, normalized.joinToString(",") { it.name })
      .putString(KEY_BOOK_SOURCE, normalized.first().name)
      .apply()
  }

  override fun getWatchLaterItems(): List<WatchLaterItem> = readWatchLaterItems()

  override fun setWatchLaterItems(items: List<WatchLaterItem>) {
    val bounded = items.take(WatchLaterCodec.MAX_ITEMS)
    prefs.edit()
      .putString(KEY_WATCH_LATER_ITEMS, WatchLaterCodec.encode(bounded))
      .apply()
    _watchLaterItemsFlow.value = bounded
  }

  fun addWatchLaterUrl(rawUrl: String, title: String? = null): Boolean {
    val (updated, added) =
      WatchLaterHelper.addItem(
        existing = readWatchLaterItems(),
        rawUrl = rawUrl,
        title = title,
        stripTracking = isStripTrackingEnabled(),
      )
    if (added) {
      setWatchLaterItems(updated)
    }
    return added
  }

  private companion object {
    const val KEY_SELECTED_QUALITY = "selected_quality"
    const val KEY_LAST_VIDEO_QUALITY = "last_video_quality"
    const val KEY_AUDIO_FORMAT = "audio_format"
    const val KEY_SUBTITLES = "include_subtitles"
    const val KEY_AUTO_DOWNLOAD_SHARED = "auto_download_shared"
    const val KEY_UPDATE_CHANNEL = "update_channel"
    const val KEY_LAST_AUTO_UPDATE_MS = "last_auto_update_ms"
    const val KEY_CUSTOM_SITES = "custom_quick_sites"
    const val KEY_HIDDEN_QUICK_SITES = "hidden_quick_sites"
    const val KEY_BROWSER_HISTORY = "browser_history"
    const val KEY_BROWSER_AD_BLOCK = "browser_ad_block"
    const val KEY_BROWSER_CAPTURE_FILTER = "browser_capture_filter"
    const val KEY_AUTO_CHECK_APP_UPDATES = "auto_check_app_updates"
    const val KEY_LAST_APP_UPDATE_CHECK_MS = "last_app_update_check_ms"
    const val KEY_SKIPPED_APP_UPDATE_TAG = "skipped_app_update_tag"
    const val KEY_SPONSORBLOCK_REMOVE = "sponsorblock_remove"
    const val KEY_EMBED_AUDIO_METADATA = "embed_audio_metadata"
    const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
    const val KEY_DOWNLOAD_FOLDER_URI = "download_folder_uri"
    const val KEY_DOWNLOAD_FOLDER_LABEL = "download_folder_label"
    const val KEY_AUDIO_BITRATE = "audio_bitrate"
    const val KEY_EMBED_LYRICS = "embed_lyrics"
    const val KEY_MUSIC_SOURCE = "music_source"
    const val KEY_HIDDEN_HISTORY_IDS = "hidden_history_ids"
    const val KEY_CINEMA_CATEGORY = "cinema_category"
    const val KEY_CINEMA_SOURCE = "cinema_source"
    const val KEY_CINEMA_FULL_LENGTH_ONLY = "cinema_full_length_only"
    const val KEY_BOOK_CATEGORY = "book_category"
    const val KEY_BOOK_FORMAT = "book_format"
    const val KEY_BOOK_SOURCE = "book_source"
    const val KEY_USE_BROWSER_COOKIES = "use_browser_cookies"
    const val KEY_MEDIA_BOOKMARKS = "media_bookmarks"
    const val KEY_PROXY_URL = "proxy_url"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_DYNAMIC_COLOR = "dynamic_color"
    const val KEY_APP_LANGUAGE = "app_language"
    const val KEY_OPDS_CATALOG_URL = "opds_catalog_url"
    const val KEY_OPDS_CATALOGS = "opds_catalogs_multi"
    const val KEY_CUSTOM_SEARCH_SOURCES = "custom_search_sources"
    const val KEY_HIDDEN_CINEMA_SOURCES = "hidden_cinema_sources"
    const val KEY_HIDDEN_MUSIC_SOURCES = "hidden_music_sources"
    const val KEY_HIDDEN_BOOK_SOURCES = "hidden_book_sources"
    const val KEY_SOURCE_LABEL_OVERRIDES = "source_label_overrides"
    const val KEY_PROMPTED_NOTIF_PERM = "prompted_notif_perm"
    const val KEY_BROWSER_DARK_MODE = "browser_dark_mode"
    const val KEY_PREFERRED_AUDIO_LANG = "preferred_audio_lang"
    const val KEY_PREFERRED_SUBTITLE_LANG = "preferred_subtitle_lang"
    const val KEY_DOWNLOAD_SPEED_LIMIT = "download_speed_limit"
    const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
    const val KEY_SCHEDULE_START_HOUR = "schedule_start_hour"
    const val KEY_SCHEDULE_END_HOUR = "schedule_end_hour"
    const val KEY_CHARGING_ONLY = "charging_only"
    const val KEY_STRIP_TRACKING = "strip_tracking"
    const val KEY_BROWSER_SEARCH_ENGINE = "browser_search_engine"
    const val KEY_BROWSER_USER_AGENT_PROFILE = "browser_user_agent_profile"
    const val KEY_BROWSER_CUSTOM_USER_AGENT = "browser_custom_user_agent"
    const val KEY_CONCURRENT_FRAGMENTS = "concurrent_fragments"
    const val KEY_SKIP_DUPLICATES = "skip_duplicates"
    const val KEY_DOWNLOADED_URL_ARCHIVE = "downloaded_url_archive"
    const val KEY_BROWSER_BLOCKED_DOMAINS = "browser_blocked_domains"
    const val KEY_CONFIRM_BEFORE_DELETE = "confirm_before_delete"
    const val KEY_MUSIC_SOURCES = "music_sources_multi"
    const val KEY_CINEMA_SOURCES = "cinema_sources_multi"
    const val KEY_BOOK_SOURCES = "book_sources_multi"
    const val KEY_WATCH_LATER_ITEMS = "watch_later_items"
    const val MAX_HIDDEN_HISTORY_IDS = 500
  }
}

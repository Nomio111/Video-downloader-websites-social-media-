package com.example.videodownloader.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AppBackupCodec
import com.example.videodownloader.data.AppBackupSnapshot
import com.example.videodownloader.data.PlayerLibraryBackup
import com.example.videodownloader.data.AppLanguage
import com.example.videodownloader.data.AppPreferences
import com.example.videodownloader.data.AppReleaseInfo
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.data.AppUpdateDownloadEvent
import com.example.videodownloader.data.AppUpdateRepository
import com.example.videodownloader.data.AppVersionComparator
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserSearchEngine
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.DEFAULT_CONCURRENT_FRAGMENTS
import com.example.videodownloader.data.DownloadArchiveHelper
import com.example.videodownloader.data.DownloadFormatGuard
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.normalizeConcurrentFragments
import com.example.videodownloader.data.DownloadPathHelper
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadScheduleConfig
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.HistoryDateFilter
import com.example.videodownloader.data.HistorySizeFilter
import com.example.videodownloader.data.HistorySortOrder
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.StorageBreakdown
import com.example.videodownloader.data.StorageCleanupHelper
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.MediaPostProcessRequest
import com.example.videodownloader.data.CustomSearchSource
import com.example.videodownloader.data.CustomSearchSourceCodec
import com.example.videodownloader.data.CustomSourceType
import com.example.videodownloader.data.OpdsCatalogCodec
import com.example.videodownloader.data.OpdsCatalogEntry
import com.example.videodownloader.data.MediaSniffer
import com.example.videodownloader.data.NetworkProxyHelper
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.ProxyCheckResult
import com.example.videodownloader.data.ProxyConnectionTester
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.SpeedLimitParseResult
import com.example.videodownloader.data.SpeedLimitParser
import com.example.videodownloader.data.TimeRangeParseResult
import com.example.videodownloader.data.TimeRangeParser
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.WatchLaterHelper
import com.example.videodownloader.data.WatchLaterItem
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import com.example.videodownloader.service.DownloadQueueManager
import com.example.videodownloader.service.DownloadQueueState
import java.io.File
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainScreenViewModel(
  private val repository: VideoRepository,
  private val queueManager: DownloadQueueManager,
  private val settings: SettingsStore,
  initialEngineState: StateFlow<EngineInitState>,
  private val appUpdateRepository: AppUpdateRepository? = null,
  private val currentAppVersion: String = "1.0",
  private val proxyTester: (String?) -> ProxyCheckResult = { ProxyConnectionTester.testConnection(it) },
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val timeProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val localState =
    MutableStateFlow(
      LocalScreenState(
        selectedQuality = settings.getSelectedQuality(),
        lastVideoQuality = settings.getLastVideoQuality(),
        selectedAudioFormat = settings.getAudioFormat(),
        selectedAudioBitrate = settings.getAudioBitrate(),
        includeSubtitles = settings.getIncludeSubtitles(),
        selectedAudioLanguage = settings.getPreferredAudioLanguage(),
        selectedSubtitleLanguage = settings.getPreferredSubtitleLanguage(),
        removeSponsors = settings.getRemoveSponsors(),
        embedAudioMetadata = settings.getEmbedAudioMetadata(),
        embedLyrics = settings.isEmbedLyricsEnabled(),
        wifiOnlyDownloads = settings.isWifiOnlyDownloadsEnabled(),
        downloadFolderUri = settings.getDownloadFolderUri(),
        downloadFolderLabel = settings.getDownloadFolderLabel(),
        autoDownloadShared = settings.getAutoDownloadShared(),
        updateChannel = settings.getUpdateChannel(),
        engineVersion = repository.getEngineVersion(),
        hasCookies = repository.hasCookies(),
        useBrowserCookies = settings.isUseBrowserCookiesEnabled(),
        autoCheckAppUpdates = settings.isAutoCheckAppUpdatesEnabled(),
        proxyUrl = settings.getProxyUrl().orEmpty(),
        downloadSpeedLimit = settings.getDownloadSpeedLimit().orEmpty(),
        scheduleEnabled = settings.isScheduleEnabled(),
        scheduleStartHour = settings.getScheduleStartHour(),
        scheduleEndHour = settings.getScheduleEndHour(),
        chargingOnlyDownloads = settings.isChargingOnlyEnabled(),
        stripTrackingParams = settings.isStripTrackingEnabled(),
        browserSearchEngine = settings.getBrowserSearchEngine(),
        browserUserAgentProfile = settings.getBrowserUserAgentProfile(),
        browserCustomUserAgent = settings.getBrowserCustomUserAgent().orEmpty(),
        concurrentFragments = settings.getConcurrentFragments(),
        skipDuplicatesEnabled = settings.isSkipDuplicatesEnabled(),
        confirmBeforeDelete = settings.isConfirmBeforeDeleteEnabled(),
        archiveCount = settings.getDownloadedUrlArchive().size,
        opdsCatalogUrl = settings.getOpdsCatalogUrl().orEmpty(),
        opdsCatalogs = settings.getOpdsCatalogs(),
        customSearchSources = settings.getCustomSearchSources(),
        themeMode = settings.getThemeMode(),
        dynamicColorEnabled = settings.isDynamicColorEnabled(),
        appLanguage = settings.getAppLanguage(),
        watchLaterItems = settings.getWatchLaterItems(),
      ),
    )

  private var dismissedClipboardUrl: String? = null
  private val engineState: StateFlow<EngineInitState> = initialEngineState
  private var playlistFetchJob: Job? = null
  private var previewFetchJob: Job? = null
  private var clipboardPreviewJob: Job? = null
  private var watchLaterRefreshJob: Job? = null
  private var proxyTestJob: Job? = null
  private var appUpdateCheckJob: Job? = null
  private var appUpdateDownloadJob: Job? = null
  private val _apkInstallEvents = Channel<File>(Channel.BUFFERED)
  val apkInstallEvents = _apkInstallEvents.receiveAsFlow()
  private val _formatAutoSwitchEvents = Channel<VideoQuality>(Channel.BUFFERED)
  val formatAutoSwitchEvents = _formatAutoSwitchEvents.receiveAsFlow()
  private val previewCache =
    object : LinkedHashMap<String, VideoPreviewInfo>(16, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, VideoPreviewInfo>?,
      ): Boolean = size > 15
    }
  private val failedClipboardPreviewUrls = LinkedHashSet<String>()

  private fun getCachedPreview(key: String): VideoPreviewInfo? =
    synchronized(previewCache) { previewCache[key] }

  private fun putCachedPreview(key: String, info: VideoPreviewInfo) {
    synchronized(previewCache) { previewCache[key] = info }
  }

  private fun buildDirectGifPreview(normalized: String): VideoPreviewInfo {
    val gifTitle =
      MediaSniffer.deriveDisplayNameFromUrl(normalized)
        ?.substringBeforeLast('.')
        ?.replace('_', ' ')
        ?.takeIf { it.isNotBlank() }
        ?: "GIF animation"
    val gifHost = runCatching { URI(normalized).host?.removePrefix("www.") }.getOrNull()
    return VideoPreviewInfo(
      sourceUrl = normalized,
      title = gifTitle,
      uploader = gifHost,
      thumbnailUrl = normalized,
    )
  }

  val completedEvents = queueManager.completedEvents

  val uiState: StateFlow<MainUiState> =
    combine(localState, queueManager.state, initialEngineState) { local, queue, initState ->
      mergeUiState(local, queue, initState)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue =
        mergeUiState(localState.value, queueManager.state.value, initialEngineState.value),
    )

  init {
    refreshSavedItems()
    autoCheckForAppUpdateIfDue()
    viewModelScope.launch {
      initialEngineState.collect { initState ->
        if (initState is EngineInitState.Ready) {
          localState.update { it.copy(engineVersion = repository.getEngineVersion()) }
          val pendingInput = localState.value.urlInput
          if (pendingInput.isNotBlank() && localState.value.videoPreview == null) {
            schedulePreviewFetch(pendingInput, immediate = true)
          }
          val pendingClip = localState.value.clipboardSuggestionUrl
          if (!pendingClip.isNullOrBlank() && localState.value.clipboardPreview?.sourceUrl != pendingClip) {
            scheduleClipboardPreviewFetch(pendingClip)
          }
        }
      }
    }
    viewModelScope.launch {
      queueManager.completedEvents.collect {
        localState.update { it.copy(archiveCount = settings.getDownloadedUrlArchive().size) }
        refreshSavedItems()
      }
    }
    if (settings is AppPreferences) {
      viewModelScope.launch {
        settings.watchLaterItemsFlow.collect { items ->
          localState.update { it.copy(watchLaterItems = items) }
        }
      }
    }
  }

  private fun mergeUiState(
    local: LocalScreenState,
    queue: DownloadQueueState,
    initState: EngineInitState,
  ): MainUiState =
    MainUiState(
      urlInput = local.urlInput,
      clipboardSuggestionUrl = local.clipboardSuggestionUrl,
      clipboardPreview = local.clipboardPreview,
      isLoadingClipboardPreview = local.isLoadingClipboardPreview,
      selectedQuality = local.selectedQuality,
      lastVideoQuality = local.lastVideoQuality,
      formatOverride = local.formatOverride,
      selectedAudioFormat = local.selectedAudioFormat,
      selectedAudioBitrate = local.selectedAudioBitrate,
      includeSubtitles = local.includeSubtitles,
      selectedAudioLanguage = local.selectedAudioLanguage,
      selectedSubtitleLanguage = local.selectedSubtitleLanguage,
      removeSponsors = local.removeSponsors,
      embedAudioMetadata = local.embedAudioMetadata,
      embedLyrics = local.embedLyrics,
      wifiOnlyDownloads = local.wifiOnlyDownloads,
      downloadFolderUri = local.downloadFolderUri,
      downloadFolderLabel = local.downloadFolderLabel,
      autoDownloadShared = local.autoDownloadShared,
      isCutSectionEnabled = local.isCutSectionEnabled,
      cutStartInput = local.cutStartInput,
      cutEndInput = local.cutEndInput,
      customDownloadTitleInput = local.customDownloadTitleInput,
      customDownloadSubfolderInput = local.customDownloadSubfolderInput,
      scheduleEnabled = local.scheduleEnabled,
      scheduleStartHour = local.scheduleStartHour,
      scheduleEndHour = local.scheduleEndHour,
      chargingOnlyDownloads = local.chargingOnlyDownloads,
      stripTrackingParams = local.stripTrackingParams,
      browserSearchEngine = local.browserSearchEngine,
      browserUserAgentProfile = local.browserUserAgentProfile,
      browserCustomUserAgent = local.browserCustomUserAgent,
      concurrentFragments = local.concurrentFragments,
      skipDuplicatesEnabled = local.skipDuplicatesEnabled,
      confirmBeforeDelete = local.confirmBeforeDelete,
      archiveCount = local.archiveCount,
      pendingDuplicatePrompt = local.pendingDuplicatePrompt,
      pendingBatchUrlsDraft = local.pendingBatchUrlsDraft,
      isProcessingLocalMedia = local.isProcessingLocalMedia,
      backupStatusMessage = local.backupStatusMessage,
      updateChannel = local.updateChannel,
      engineVersion = local.engineVersion,
      engineInitState = initState,
      isDownloading = queue.isDownloading,
      isPaused = queue.isPaused,
      activeTask = queue.activeTask,
      pausedTask = queue.pausedTask,
      queuedTasks = queue.queuedTasks,
      progressPercent = queue.progressPercent,
      etaSeconds = queue.etaSeconds,
      statusMessage = queue.statusMessage ?: local.localStatusMessage,
      errorMessage = local.localErrorMessage ?: queue.errorMessage,
      lastFailedUrl = if (local.localErrorMessage != null) null else queue.lastFailedUrl,
      lastFailedOrigin = if (local.localErrorMessage != null) null else queue.lastFailedOrigin,
      canRetryLastFailed = (local.localErrorMessage == null && queue.lastFailedOptions != null),
      isUpdatingEngine = local.isUpdatingEngine,
      isClearingCache = local.isClearingCache,
      hasCookies = local.hasCookies,
      useBrowserCookies = local.useBrowserCookies,
      isLoadingPlaylist = local.isLoadingPlaylist,
      playlistPreview = local.playlistPreview,
      selectedPlaylistEntryUrls = local.selectedPlaylistEntryUrls,
      isLoadingPreview = local.isLoadingPreview,
      videoPreview = local.videoPreview,
      previewError = local.previewError,
      currentAppVersion = currentAppVersion,
      autoCheckAppUpdates = local.autoCheckAppUpdates,
      isCheckingAppUpdate = local.isCheckingAppUpdate,
      availableAppUpdate = local.availableAppUpdate,
      showAppUpdateDialog = local.showAppUpdateDialog,
      appUpdateCheckStatus = local.appUpdateCheckStatus,
      isDownloadingAppUpdate = local.isDownloadingAppUpdate,
      appUpdateDownloadProgress = local.appUpdateDownloadProgress,
      appUpdateDownloadedApkPath = local.appUpdateDownloadedApkPath,
      appUpdateDownloadError = local.appUpdateDownloadError,
      completedBannerItem = queue.completedBannerItem,
      downloadedItems =
        if (local.stagedDeletionIds.isEmpty()) {
          local.downloadedItems
        } else {
          local.downloadedItems.filterNot { it.id in local.stagedDeletionIds }
        },
      historyFilter = local.historyFilter,
      historySearchQuery = local.historySearchQuery,
      historySortOrder = local.historySortOrder,
      historySizeFilter = local.historySizeFilter,
      historyDateFilter = local.historyDateFilter,
      historyFolderFilter = local.historyFolderFilter,
      cacheSizeBytes = local.cacheSizeBytes,
      isDeletingBulk = local.isDeletingBulk,
      proxyUrl = local.proxyUrl,
      isTestingProxy = local.isTestingProxy,
      proxyCheckResult = local.proxyCheckResult,
      downloadSpeedLimit = local.downloadSpeedLimit,
      opdsCatalogUrl = local.opdsCatalogUrl,
      opdsCatalogs = local.opdsCatalogs,
      customSearchSources = local.customSearchSources,
      themeMode = local.themeMode,
      dynamicColorEnabled = local.dynamicColorEnabled,
      appLanguage = local.appLanguage,
      watchLaterItems = local.watchLaterItems,
      isRefreshingWatchLater = local.isRefreshingWatchLater,
    )

  fun addWatchLaterUrl(rawUrl: String, title: String? = null): Boolean {
    val (updated, added) =
      WatchLaterHelper.addItem(
        existing = settings.getWatchLaterItems(),
        rawUrl = rawUrl,
        title = title,
        stripTracking = localState.value.stripTrackingParams,
        nowMs = timeProvider(),
      )
    if (!added) return false
    settings.setWatchLaterItems(updated)
    localState.update { it.copy(watchLaterItems = updated) }
    refreshWatchLaterMetadata(force = false)
    return true
  }

  fun removeWatchLaterItem(id: String) {
    val updated = settings.getWatchLaterItems().filterNot { it.id == id }
    settings.setWatchLaterItems(updated)
    localState.update { it.copy(watchLaterItems = updated) }
  }

  fun clearWatchLater() {
    watchLaterRefreshJob?.cancel()
    settings.setWatchLaterItems(emptyList())
    localState.update { it.copy(watchLaterItems = emptyList(), isRefreshingWatchLater = false) }
  }

  fun refreshWatchLaterMetadata(force: Boolean = false) {
    if (watchLaterRefreshJob?.isActive == true && !force) return
    watchLaterRefreshJob?.cancel()
    val targets =
      settings.getWatchLaterItems().filter { force || (!it.metadataLoaded && !it.metadataFailed) }
    if (targets.isEmpty()) return
    watchLaterRefreshJob =
      viewModelScope.launch {
        localState.update { it.copy(isRefreshingWatchLater = true) }
        val preferredQuality = localState.value.selectedQuality
        try {
          targets.forEach { target ->
            val updatedItem =
              if (MediaSniffer.isDirectGifUrl(target.url)) {
                val gifTitle =
                  MediaSniffer.deriveDisplayNameFromUrl(target.url)
                    ?.substringBeforeLast('.')
                    ?.replace('_', ' ')
                    ?.takeIf { it.isNotBlank() }
                    ?: "GIF animation"
                target.copy(
                  title = target.title ?: gifTitle,
                  uploader = WatchLaterHelper.extractHost(target.url),
                  thumbnailUrl = target.url,
                  metadataLoaded = true,
                  metadataFailed = false,
                )
              } else if (engineState.value is EngineInitState.Ready) {
                val preview =
                  withContext(ioDispatcher) {
                    runCatching { repository.fetchVideoPreview(target.url) }.getOrNull()
                  }
                if (preview != null) {
                  WatchLaterHelper.applyPreview(target, preview, preferredQuality)
                } else {
                  target.copy(metadataFailed = true)
                }
              } else {
                target
              }
            val currentList = settings.getWatchLaterItems()
            if (currentList.any { it.id == target.id }) {
              val nextList = currentList.map { if (it.id == target.id) updatedItem else it }
              settings.setWatchLaterItems(nextList)
              localState.update { it.copy(watchLaterItems = nextList) }
            }
          }
        } finally {
          localState.update { it.copy(isRefreshingWatchLater = false) }
        }
      }
  }

  fun downloadWatchLaterItem(item: WatchLaterItem): Boolean {
    autoSwitchFromGifIfNeeded(item.url, ignoreCutSection = true)
    val local = localState.value
    val isGif = MediaSniffer.isDirectGifUrl(item.url)
    val options =
      DownloadRequestOptions(
        url = item.url,
        quality = if (isGif) VideoQuality.GIF else local.selectedQuality,
        audioFormat = local.selectedAudioFormat,
        includeSubtitles = if (isGif) false else local.includeSubtitles,
        isDirectGifFile = isGif,
        allowDirectFallback = isGif,
        customTitle = item.title?.let(DownloadPathHelper::sanitizeFileNameBase),
        removeSponsors = if (isGif) false else local.removeSponsors,
        embedAudioMetadata = if (isGif) false else local.embedAudioMetadata,
        audioBitrate = local.selectedAudioBitrate,
        embedLyrics = if (isGif) false else local.embedLyrics,
        audioLanguage = local.selectedAudioLanguage,
        subtitleLanguage = local.selectedSubtitleLanguage,
        customSubfolder = DownloadPathHelper.sanitizeSubfolderName(local.customDownloadSubfolderInput),
      )
    val ok = enqueueCustomDownload(options)
    if (ok) removeWatchLaterItem(item.id)
    return ok
  }

  fun downloadAllWatchLater(): Int {
    val items = settings.getWatchLaterItems()
    if (items.isEmpty()) return 0
    autoSwitchFromGifIfNeeded(items.map { it.url }, ignoreCutSection = true)
    val local = localState.value
    val optionsList =
      items.map { item ->
        val isGif = MediaSniffer.isDirectGifUrl(item.url)
        DownloadRequestOptions(
          url = item.url,
          quality = if (isGif) VideoQuality.GIF else local.selectedQuality,
          audioFormat = local.selectedAudioFormat,
          includeSubtitles = if (isGif) false else local.includeSubtitles,
          isDirectGifFile = isGif,
          allowDirectFallback = isGif,
          customTitle = item.title?.let(DownloadPathHelper::sanitizeFileNameBase),
          removeSponsors = if (isGif) false else local.removeSponsors,
          embedAudioMetadata = if (isGif) false else local.embedAudioMetadata,
          audioBitrate = local.selectedAudioBitrate,
          embedLyrics = if (isGif) false else local.embedLyrics,
          audioLanguage = local.selectedAudioLanguage,
          subtitleLanguage = local.selectedSubtitleLanguage,
          customSubfolder = DownloadPathHelper.sanitizeSubfolderName(local.customDownloadSubfolderInput),
        )
      }
    val ok = enqueueCustomDownloads(optionsList)
    if (ok) clearWatchLater()
    return if (ok) items.size else 0
  }

  fun refreshSavedItems() {
    viewModelScope.launch {
      val hiddenIds = settings.getHiddenHistoryItemIds()
      val items =
        runCatching { repository.loadSavedItems() }
          .getOrDefault(emptyList())
          .filterNot { item -> isHiddenFromHistory(item, hiddenIds) }
      val cacheBytes = runCatching { repository.getCacheSizeBytes() }.getOrDefault(0L)
      localState.update { it.copy(downloadedItems = items, cacheSizeBytes = cacheBytes) }
    }
  }

  fun removeFromHistory(item: DownloadedItem) {
    val updatedHidden = LinkedHashSet(settings.getHiddenHistoryItemIds()).apply {
      addAll(historyKeysFor(item))
    }
    settings.setHiddenHistoryItemIds(updatedHidden)
    localState.update { state ->
      state.copy(
        downloadedItems = state.downloadedItems.filterNot { it.id == item.id || it.contentUri == item.contentUri },
      )
    }
    if (queueManager.state.value.completedBannerItem?.id == item.id) {
      queueManager.dismissCompletedBanner()
    }
  }

  fun clearDownloadHistory() {
    val current = localState.value.downloadedItems
    if (current.isEmpty()) return
    val updatedHidden = LinkedHashSet(settings.getHiddenHistoryItemIds()).apply {
      current.forEach { addAll(historyKeysFor(it)) }
    }
    settings.setHiddenHistoryItemIds(updatedHidden)
    localState.update { it.copy(downloadedItems = emptyList()) }
    queueManager.dismissCompletedBanner()
  }

  fun restoreToHistory(items: List<DownloadedItem>) {
    if (items.isEmpty()) return
    val keysToRestore = items.flatMap(::historyKeysFor).toSet()
    val updatedHidden = LinkedHashSet(settings.getHiddenHistoryItemIds()).apply {
      removeAll(keysToRestore)
    }
    settings.setHiddenHistoryItemIds(updatedHidden)
    refreshSavedItems()
  }

  fun deleteSavedItem(item: DownloadedItem) {
    viewModelScope.launch {
      val deleted = runCatching { repository.deleteSavedItem(item) }.getOrDefault(false)
      if (deleted) {
        val currentHidden = settings.getHiddenHistoryItemIds()
        val keys = historyKeysFor(item)
        if (keys.any { it in currentHidden }) {
          settings.setHiddenHistoryItemIds(currentHidden - keys)
        }
        if (queueManager.state.value.completedBannerItem?.id == item.id) {
          queueManager.dismissCompletedBanner()
        }
        refreshSavedItems()
      } else {
        localState.update { it.copy(localErrorMessage = "Failed to delete ${item.fileName}") }
      }
    }
  }

  private fun isHiddenFromHistory(item: DownloadedItem, hiddenIds: Set<String>): Boolean =
    item.id in hiddenIds || (item.contentUri.isNotBlank() && item.contentUri in hiddenIds)

  private fun historyKeysFor(item: DownloadedItem): Set<String> =
    setOfNotNull(
      item.id.trim().takeIf { it.isNotEmpty() },
      item.contentUri.trim().takeIf { it.isNotEmpty() },
    )

  fun onUrlChanged(
    newValue: String,
    immediatePreview: Boolean = false,
  ) {
    val previousUrl = localState.value.urlInput
    val urlChanged = previousUrl != newValue
    val extractedNewUrl = UrlParser.extractUrl(newValue)
    localState.update {
      val matchesClipboard =
        it.clipboardSuggestionUrl != null &&
          (it.clipboardSuggestionUrl == newValue ||
            (extractedNewUrl != null && it.clipboardSuggestionUrl == extractedNewUrl))
      it.copy(
        urlInput = newValue,
        formatOverride = if (urlChanged) DownloadFormatOverride.AUTO else it.formatOverride,
        customDownloadTitleInput = if (urlChanged) "" else it.customDownloadTitleInput,
        localErrorMessage = null,
        clipboardSuggestionUrl = if (matchesClipboard) null else it.clipboardSuggestionUrl,
        clipboardPreview = if (matchesClipboard) null else it.clipboardPreview,
        isLoadingClipboardPreview = if (matchesClipboard) false else it.isLoadingClipboardPreview,
      )
    }
    queueManager.clearError()
    val looksLikePaste =
      immediatePreview || (newValue.length - previousUrl.length > 4 && UrlParser.normalizeUserUrl(newValue) != null)
    if (looksLikePaste) {
      autoSwitchFromGifIfNeeded(newValue)
    }
    schedulePreviewFetch(newValue, immediate = immediatePreview)
  }

  fun onClipboardTextChecked(clipboardText: String?) {
    val candidate = UrlParser.extractUrl(clipboardText)
    val currentUrl = localState.value.urlInput.trim()
    if (
      candidate != null &&
        candidate != currentUrl &&
        candidate != dismissedClipboardUrl
    ) {
      val changed = localState.value.clipboardSuggestionUrl != candidate
      localState.update {
        it.copy(
          clipboardSuggestionUrl = candidate,
          clipboardPreview = if (changed) getCachedPreview(candidate) else it.clipboardPreview,
          isLoadingClipboardPreview = if (changed) false else it.isLoadingClipboardPreview,
        )
      }
      if (changed || localState.value.clipboardPreview?.sourceUrl != candidate) {
        scheduleClipboardPreviewFetch(candidate)
      }
    }
  }

  private fun scheduleClipboardPreviewFetch(rawUrl: String) {
    val normalized = UrlParser.normalizeUserUrl(rawUrl)
    if (normalized == null || UrlParser.isPurePlaylistUrl(normalized)) {
      clipboardPreviewJob?.cancel()
      localState.update { it.copy(clipboardPreview = null, isLoadingClipboardPreview = false) }
      return
    }
    if (MediaSniffer.isDirectGifUrl(normalized)) {
      val gifPreview = buildDirectGifPreview(normalized)
      putCachedPreview(normalized, gifPreview)
      clipboardPreviewJob?.cancel()
      localState.update { it.copy(clipboardPreview = gifPreview, isLoadingClipboardPreview = false) }
      return
    }
    getCachedPreview(normalized)?.let { cached ->
      clipboardPreviewJob?.cancel()
      localState.update { it.copy(clipboardPreview = cached, isLoadingClipboardPreview = false) }
      return
    }
    if (synchronized(failedClipboardPreviewUrls) { normalized in failedClipboardPreviewUrls }) {
      return
    }
    if (engineState.value !is EngineInitState.Ready) return
    clipboardPreviewJob?.cancel()
    localState.update { it.copy(isLoadingClipboardPreview = true) }
    val job =
      viewModelScope.launch(ioDispatcher, start = CoroutineStart.LAZY) {
        try {
          val info = repository.fetchVideoPreview(normalized)
          if (currentCoroutineContext()[Job] !== clipboardPreviewJob) return@launch
          if (localState.value.clipboardSuggestionUrl != rawUrl) return@launch
          if (info != null) {
            putCachedPreview(normalized, info)
            localState.update {
              it.copy(clipboardPreview = info, isLoadingClipboardPreview = false)
            }
          } else {
            synchronized(failedClipboardPreviewUrls) {
              if (failedClipboardPreviewUrls.size > 30) {
                failedClipboardPreviewUrls.iterator().let { iter -> if (iter.hasNext()) { iter.next(); iter.remove() } }
              }
              failedClipboardPreviewUrls.add(normalized)
            }
            localState.update { it.copy(isLoadingClipboardPreview = false) }
          }
        } catch (_: CancellationException) {
          if (currentCoroutineContext()[Job] === clipboardPreviewJob) {
            localState.update { it.copy(isLoadingClipboardPreview = false) }
          }
        } catch (_: Throwable) {
          synchronized(failedClipboardPreviewUrls) {
            if (failedClipboardPreviewUrls.size > 30) {
              failedClipboardPreviewUrls.iterator().let { iter -> if (iter.hasNext()) { iter.next(); iter.remove() } }
            }
            failedClipboardPreviewUrls.add(normalized)
          }
          if (currentCoroutineContext()[Job] === clipboardPreviewJob) {
            localState.update { it.copy(isLoadingClipboardPreview = false) }
          }
        }
      }
    clipboardPreviewJob = job
    job.start()
  }

  fun acceptClipboardSuggestion(startImmediately: Boolean) {
    val suggested = localState.value.clipboardSuggestionUrl ?: return
    val cachedClipPreview =
      localState.value.clipboardPreview?.takeIf { it.sourceUrl == UrlParser.normalizeUserUrl(suggested) }
    clipboardPreviewJob?.cancel()
    dismissedClipboardUrl = suggested
    localState.update {
      it.copy(
        urlInput = suggested,
        formatOverride = if (it.urlInput != suggested) DownloadFormatOverride.AUTO else it.formatOverride,
        clipboardSuggestionUrl = null,
        clipboardPreview = null,
        isLoadingClipboardPreview = false,
        videoPreview = cachedClipPreview ?: it.videoPreview,
        localErrorMessage = null,
      )
    }
    autoSwitchFromGifIfNeeded(suggested)
    if (startImmediately) {
      startDownload()
    } else if (cachedClipPreview == null) {
      schedulePreviewFetch(suggested, immediate = true)
    }
  }

  fun dismissClipboardSuggestion() {
    clipboardPreviewJob?.cancel()
    dismissedClipboardUrl = localState.value.clipboardSuggestionUrl
    localState.update {
      it.copy(
        clipboardSuggestionUrl = null,
        clipboardPreview = null,
        isLoadingClipboardPreview = false,
      )
    }
  }

  fun onSharedTextReceived(sharedText: String?) {
    val extracted = UrlParser.extractUrl(sharedText) ?: return
    clipboardPreviewJob?.cancel()
    localState.update {
      it.copy(
        urlInput = extracted,
        formatOverride = if (it.urlInput != extracted) DownloadFormatOverride.AUTO else it.formatOverride,
        clipboardSuggestionUrl = null,
        clipboardPreview = null,
        isLoadingClipboardPreview = false,
        localErrorMessage = null,
        localStatusMessage = "Link pasted from Share menu",
      )
    }
    autoSwitchFromGifIfNeeded(extracted)
    if (localState.value.autoDownloadShared) {
      startDownload()
    } else {
      schedulePreviewFetch(extracted, immediate = true)
    }
  }

  fun refreshVideoPreview() {
    schedulePreviewFetch(localState.value.urlInput, immediate = true, forceRefresh = true)
  }

  fun cancelVideoPreview() {
    cancelPreviewFetchJob()
    localState.update { it.copy(isLoadingPreview = false) }
  }

  private fun cancelPreviewFetchJob() {
    previewFetchJob?.cancel()
    previewFetchJob = null
    repository.cancelPreviewFetch()
  }

  private fun schedulePreviewFetch(
    rawInput: String,
    immediate: Boolean = false,
    forceRefresh: Boolean = false,
  ) {
    cancelPreviewFetchJob()
    val normalized = UrlParser.normalizeUserUrl(rawInput)
    if (normalized == null || UrlParser.isPurePlaylistUrl(normalized)) {
      localState.update {
        it.copy(isLoadingPreview = false, videoPreview = null, previewError = false)
      }
      return
    }

    if (MediaSniffer.isDirectGifUrl(normalized)) {
      val gifPreview = buildDirectGifPreview(normalized)
      putCachedPreview(normalized, gifPreview)
      localState.update {
        it.copy(isLoadingPreview = false, videoPreview = gifPreview, previewError = false)
      }
      return
    }

    if (!forceRefresh) {
      val cached = getCachedPreview(normalized)
      if (cached != null) {
        localState.update {
          it.copy(isLoadingPreview = false, videoPreview = cached, previewError = false)
        }
        return
      }
    }

    localState.update { current ->
      current.copy(
        isLoadingPreview = false,
        videoPreview = current.videoPreview?.takeIf { it.sourceUrl == normalized },
        previewError = false,
      )
    }

    previewFetchJob =
      viewModelScope.launch {
        val init = engineState.first { it !is EngineInitState.Initializing }
        if (init !is EngineInitState.Ready) return@launch
        if (!immediate) {
          delay(PREVIEW_DEBOUNCE_MS)
        }
        if (UrlParser.normalizeUserUrl(localState.value.urlInput) != normalized) return@launch

        localState.update { it.copy(isLoadingPreview = true, previewError = false) }
        try {
          val info = repository.fetchVideoPreview(normalized)
          if (UrlParser.normalizeUserUrl(localState.value.urlInput) != normalized) return@launch
          if (info != null) {
            putCachedPreview(normalized, info)
            localState.update {
              it.copy(isLoadingPreview = false, videoPreview = info, previewError = false)
            }
          } else {
            localState.update {
              it.copy(isLoadingPreview = false, videoPreview = null, previewError = true)
            }
          }
        } catch (_: CancellationException) {
          localState.update { it.copy(isLoadingPreview = false) }
        } catch (_: Exception) {
          if (UrlParser.normalizeUserUrl(localState.value.urlInput) == normalized) {
            localState.update {
              it.copy(isLoadingPreview = false, videoPreview = null, previewError = true)
            }
          }
        }
      }
  }

  fun onQualitySelected(quality: VideoQuality) {
    settings.setSelectedQuality(quality)
    if (!quality.isAudioOnly && !quality.isGif) {
      settings.setLastVideoQuality(quality)
      localState.update { it.copy(selectedQuality = quality, lastVideoQuality = quality) }
    } else {
      localState.update { it.copy(selectedQuality = quality) }
    }
  }

  fun onFormatOverrideSelected(override: DownloadFormatOverride) {
    val current = localState.value
    val nextQuality =
      when (override) {
        DownloadFormatOverride.FORCE_GIF -> VideoQuality.GIF
        DownloadFormatOverride.FORCE_AUDIO -> VideoQuality.AUDIO
        DownloadFormatOverride.FORCE_VIDEO ->
          current.selectedQuality.takeUnless { it.isAudioOnly || it.isGif }
            ?: current.lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif }
            ?: DownloadFormatGuard.defaultNonGifVideoQuality
        DownloadFormatOverride.AUTO, DownloadFormatOverride.FORCE_RAW -> current.selectedQuality
      }
    settings.setSelectedQuality(nextQuality)
    if (!nextQuality.isAudioOnly && !nextQuality.isGif) {
      settings.setLastVideoQuality(nextQuality)
      localState.update {
        it.copy(
          formatOverride = override,
          selectedQuality = nextQuality,
          lastVideoQuality = nextQuality,
        )
      }
    } else {
      localState.update {
        it.copy(
          formatOverride = override,
          selectedQuality = nextQuality,
        )
      }
    }
  }

  fun keepGifForceForCurrentUrl() {
    settings.setSelectedQuality(VideoQuality.GIF)
    localState.update {
      it.copy(
        selectedQuality = VideoQuality.GIF,
        formatOverride = DownloadFormatOverride.FORCE_GIF,
        localErrorMessage = null,
      )
    }
  }

  fun onAudioFormatSelected(format: AudioFormat) {
    settings.setAudioFormat(format)
    localState.update { it.copy(selectedAudioFormat = format) }
  }

  fun onAudioBitrateSelected(bitrate: AudioBitrate) {
    settings.setAudioBitrate(bitrate)
    localState.update { it.copy(selectedAudioBitrate = bitrate) }
  }

  fun onEmbedLyricsChanged(enabled: Boolean) {
    settings.setEmbedLyricsEnabled(enabled)
    localState.update { it.copy(embedLyrics = enabled) }
  }

  fun syncAudioPreferences() {
    localState.update {
      it.copy(
        selectedQuality = settings.getSelectedQuality(),
        lastVideoQuality = settings.getLastVideoQuality(),
        selectedAudioFormat = settings.getAudioFormat(),
        selectedAudioBitrate = settings.getAudioBitrate(),
        includeSubtitles = settings.getIncludeSubtitles(),
        selectedAudioLanguage = settings.getPreferredAudioLanguage(),
        selectedSubtitleLanguage = settings.getPreferredSubtitleLanguage(),
        embedLyrics = settings.isEmbedLyricsEnabled(),
      )
    }
  }

  fun onIncludeSubtitlesChanged(enabled: Boolean) {
    settings.setIncludeSubtitles(enabled)
    localState.update { it.copy(includeSubtitles = enabled) }
  }

  fun onAudioLanguageSelected(language: MediaLanguagePreference) {
    settings.setPreferredAudioLanguage(language)
    localState.update { it.copy(selectedAudioLanguage = language) }
  }

  fun onSubtitleLanguageSelected(language: MediaLanguagePreference) {
    settings.setPreferredSubtitleLanguage(language)
    localState.update { it.copy(selectedSubtitleLanguage = language) }
  }

  fun onRemoveSponsorsChanged(enabled: Boolean) {
    settings.setRemoveSponsors(enabled)
    localState.update { it.copy(removeSponsors = enabled) }
  }

  fun onEmbedAudioMetadataChanged(enabled: Boolean) {
    settings.setEmbedAudioMetadata(enabled)
    localState.update { it.copy(embedAudioMetadata = enabled) }
  }

  fun onWifiOnlyDownloadsChanged(enabled: Boolean) {
    settings.setWifiOnlyDownloadsEnabled(enabled)
    queueManager.setWifiOnlyEnabled(enabled)
    localState.update { it.copy(wifiOnlyDownloads = enabled) }
  }

  fun onDownloadFolderSelected(treeUri: String, displayLabel: String) {
    val cleanLabel = displayLabel.trim().ifEmpty { "Custom folder" }
    settings.setDownloadFolder(treeUri, cleanLabel)
    localState.update {
      it.copy(
        downloadFolderUri = treeUri,
        downloadFolderLabel = cleanLabel,
        localErrorMessage = null,
      )
    }
    refreshSavedItems()
  }

  fun onResetDownloadFolder() {
    settings.setDownloadFolder(null, null)
    localState.update {
      it.copy(
        downloadFolderUri = null,
        downloadFolderLabel = null,
        localErrorMessage = null,
      )
    }
    refreshSavedItems()
  }

  fun onCutSectionEnabledChanged(enabled: Boolean) {
    localState.update { it.copy(isCutSectionEnabled = enabled, localErrorMessage = null) }
  }

  fun onCutStartChanged(newValue: String) {
    localState.update { it.copy(cutStartInput = newValue, localErrorMessage = null) }
  }

  fun onCutEndChanged(newValue: String) {
    localState.update { it.copy(cutEndInput = newValue, localErrorMessage = null) }
  }

  fun onCustomDownloadTitleChanged(newValue: String) {
    localState.update { it.copy(customDownloadTitleInput = newValue) }
  }

  fun onCustomDownloadSubfolderChanged(newValue: String) {
    localState.update { it.copy(customDownloadSubfolderInput = newValue) }
  }

  fun onScheduleEnabledChanged(enabled: Boolean) {
    settings.setScheduleEnabled(enabled)
    localState.update { it.copy(scheduleEnabled = enabled) }
    syncScheduleToQueue()
  }

  fun onScheduleWindowChanged(startHour: Int, endHour: Int) {
    val safeStart = ((startHour % 24) + 24) % 24
    val safeEnd = ((endHour % 24) + 24) % 24
    settings.setScheduleStartHour(safeStart)
    settings.setScheduleEndHour(safeEnd)
    localState.update { it.copy(scheduleStartHour = safeStart, scheduleEndHour = safeEnd) }
    syncScheduleToQueue()
  }

  fun onChargingOnlyDownloadsChanged(enabled: Boolean) {
    settings.setChargingOnlyEnabled(enabled)
    localState.update { it.copy(chargingOnlyDownloads = enabled) }
    syncScheduleToQueue()
  }

  fun onStripTrackingParamsChanged(enabled: Boolean) {
    settings.setStripTrackingEnabled(enabled)
    localState.update { it.copy(stripTrackingParams = enabled) }
  }

  fun onBrowserSearchEngineSelected(engine: BrowserSearchEngine) {
    settings.setBrowserSearchEngine(engine)
    localState.update { it.copy(browserSearchEngine = engine) }
  }

  fun onBrowserUserAgentProfileSelected(profile: BrowserUserAgentProfile) {
    settings.setBrowserUserAgentProfile(profile)
    localState.update { it.copy(browserUserAgentProfile = profile) }
  }

  fun onBrowserCustomUserAgentSaved(rawUserAgent: String) {
    val trimmed = rawUserAgent.trim()
    settings.setBrowserCustomUserAgent(trimmed.takeIf { it.isNotEmpty() })
    localState.update { it.copy(browserCustomUserAgent = trimmed) }
  }

  fun onConcurrentFragmentsSelected(count: Int) {
    val normalized = normalizeConcurrentFragments(count)
    settings.setConcurrentFragments(normalized)
    localState.update { it.copy(concurrentFragments = normalized) }
  }

  fun onSkipDuplicatesChanged(enabled: Boolean) {
    settings.setSkipDuplicatesEnabled(enabled)
    localState.update { it.copy(skipDuplicatesEnabled = enabled) }
  }

  fun onConfirmBeforeDeleteChanged(enabled: Boolean) {
    settings.setConfirmBeforeDeleteEnabled(enabled)
    localState.update { it.copy(confirmBeforeDelete = enabled) }
  }

  fun stageItemsForDeletion(items: List<DownloadedItem>) {
    if (items.isEmpty()) return
    val ids = items.mapTo(HashSet()) { it.id }
    localState.update { it.copy(stagedDeletionIds = it.stagedDeletionIds + ids) }
  }

  fun cancelStagedDeletion(items: List<DownloadedItem>) {
    if (items.isEmpty()) return
    val ids = items.mapTo(HashSet()) { it.id }
    localState.update { it.copy(stagedDeletionIds = it.stagedDeletionIds - ids) }
  }

  fun commitStagedDeletion(items: List<DownloadedItem>) {
    if (items.isEmpty()) return
    val ids = items.mapTo(HashSet()) { it.id }
    localState.update { it.copy(stagedDeletionIds = it.stagedDeletionIds - ids) }
    deleteSavedItemsBulk(items)
  }

  fun moveSavedItemsBulk(
    itemsToMove: List<DownloadedItem>,
    newSubfolder: String?,
  ) {
    if (itemsToMove.isEmpty() || localState.value.isProcessingLocalMedia) return
    val sanitizedSubfolder = DownloadPathHelper.sanitizeSubfolderName(newSubfolder)
    viewModelScope.launch {
      localState.update { it.copy(isProcessingLocalMedia = true, localErrorMessage = null) }
      val updatedMap = HashMap<String, DownloadedItem>()
      var movedCount = 0
      itemsToMove.forEach { item ->
        val updated =
          runCatching {
            repository.renameOrMoveSavedItem(item, newBaseName = null, newSubfolder = sanitizedSubfolder)
          }.getOrNull()
        if (updated != null) {
          updatedMap[item.id] = updated
          movedCount++
        }
      }
      localState.update { state ->
        state.copy(
          isProcessingLocalMedia = false,
          downloadedItems = state.downloadedItems.map { existing -> updatedMap[existing.id] ?: existing },
          localStatusMessage = "Moved $movedCount/${itemsToMove.size} files",
        )
      }
    }
  }

  fun clearDownloadedUrlArchive() {
    settings.setDownloadedUrlArchive(emptySet())
    localState.update {
      it.copy(
        archiveCount = 0,
        localStatusMessage = "Downloaded URL archive cleared",
      )
    }
  }

  fun dismissDuplicatePrompt() {
    localState.update { it.copy(pendingDuplicatePrompt = null) }
  }

  fun openBatchDialogWithUrls(rawText: String) {
    localState.update { it.copy(pendingBatchUrlsDraft = rawText) }
  }

  fun consumePendingBatchUrlsDraft() {
    localState.update { it.copy(pendingBatchUrlsDraft = null) }
  }

  fun confirmDuplicatePromptSkip() {
    val prompt = localState.value.pendingDuplicatePrompt ?: return
    localState.update { it.copy(pendingDuplicatePrompt = null) }
    if (prompt is PendingDuplicatePrompt.Batch && prompt.newOptions.isNotEmpty()) {
      localState.update {
        it.copy(localErrorMessage = null, localStatusMessage = "Added ${prompt.newOptions.size} links to queue")
      }
      queueManager.enqueueAll(prompt.newOptions)
    }
  }

  fun confirmDuplicatePromptDownloadAgain() {
    val prompt = localState.value.pendingDuplicatePrompt ?: return
    localState.update { it.copy(pendingDuplicatePrompt = null) }
    when (prompt) {
      is PendingDuplicatePrompt.Single ->
        enqueueDownloadRequest(
          options = prompt.options,
          clearInputIfIdle = prompt.clearInputIfIdle,
          normalizedInputUrl = prompt.normalizedInputUrl,
          bypassDuplicateCheck = true,
        )
      is PendingDuplicatePrompt.Batch -> {
        val all = prompt.newOptions + prompt.duplicateOptions
        if (all.isNotEmpty()) {
          localState.update {
            it.copy(localErrorMessage = null, localStatusMessage = "Added ${all.size} links to queue")
          }
          queueManager.enqueueAll(all)
        }
      }
    }
  }

  private fun activeAndQueuedArchiveKeys(): Set<String> {
    val q = queueManager.state.value
    val result = HashSet<String>()
    fun addOpts(opts: DownloadRequestOptions?) {
      if (opts == null) return
      val k1 = DownloadArchiveHelper.normalizeArchiveUrl(opts.url)
      if (k1.isNotEmpty()) result.add(k1)
      opts.pageUrl?.let { p ->
        val k2 = DownloadArchiveHelper.normalizeArchiveUrl(p)
        if (k2.isNotEmpty()) result.add(k2)
      }
    }
    addOpts(q.activeTask?.options)
    addOpts(q.pausedTask?.task?.options)
    q.queuedTasks.forEach { addOpts(it.options) }
    return result
  }

  private fun handleBatchDuplicateCheck(optionsList: List<DownloadRequestOptions>): Boolean {
    if (!localState.value.skipDuplicatesEnabled || optionsList.isEmpty()) {
      localState.update {
        it.copy(localErrorMessage = null, localStatusMessage = "Added ${optionsList.size} links to queue")
      }
      queueManager.enqueueAll(optionsList)
      return true
    }
    val archive = settings.getDownloadedUrlArchive()
    val inQueue = activeAndQueuedArchiveKeys()
    val newOptions = mutableListOf<DownloadRequestOptions>()
    val duplicateOptions = mutableListOf<DownloadRequestOptions>()
    var inQueueCount = 0
    optionsList.forEach { opts ->
      val keyPrimary = DownloadArchiveHelper.normalizeArchiveUrl(opts.pageUrl ?: opts.url)
      val keyDirect = DownloadArchiveHelper.normalizeArchiveUrl(opts.url)
      when {
        keyPrimary in inQueue || keyDirect in inQueue -> {
          inQueueCount++
          duplicateOptions.add(opts)
        }
        keyPrimary in archive || keyDirect in archive -> {
          duplicateOptions.add(opts)
        }
        else -> newOptions.add(opts)
      }
    }
    if (duplicateOptions.isNotEmpty()) {
      localState.update {
        it.copy(
          pendingDuplicatePrompt =
            PendingDuplicatePrompt.Batch(
              newOptions = newOptions,
              duplicateOptions = duplicateOptions,
              inQueueCount = inQueueCount,
            ),
        )
      }
      return false
    }
    localState.update {
      it.copy(localErrorMessage = null, localStatusMessage = "Added ${optionsList.size} links to queue")
    }
    queueManager.enqueueAll(optionsList)
    return true
  }

  fun enqueueBatchUrls(rawText: String): Int {
    val initState = engineState.value
    if (initState is EngineInitState.Initializing) {
      localState.update {
        it.copy(localErrorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return 0
    }
    if (initState is EngineInitState.Error) {
      localState.update { it.copy(localErrorMessage = initState.message) }
      return 0
    }
    val local = localState.value
    val urls = UrlParser.extractBatchUrls(rawText, stripTracking = local.stripTrackingParams)
    if (urls.isEmpty()) return 0
    autoSwitchFromGifIfNeeded(urls, ignoreCutSection = true)
    val effectiveQuality = localState.value.selectedQuality
    val subfolder = DownloadPathHelper.sanitizeSubfolderName(local.customDownloadSubfolderInput)
    val optionsList =
      urls.map { url ->
        DownloadRequestOptions(
          url = url,
          quality = effectiveQuality,
          audioFormat = local.selectedAudioFormat,
          includeSubtitles = local.includeSubtitles,
          removeSponsors = local.removeSponsors,
          embedAudioMetadata = local.embedAudioMetadata,
          audioBitrate = local.selectedAudioBitrate,
          embedLyrics = local.embedLyrics,
          audioLanguage = local.selectedAudioLanguage,
          subtitleLanguage = local.selectedSubtitleLanguage,
          customSubfolder = subfolder,
        )
      }
    return if (handleBatchDuplicateCheck(optionsList)) optionsList.size else 0
  }

  fun postProcessSavedItem(
    item: DownloadedItem,
    request: MediaPostProcessRequest,
  ) {
    if (localState.value.isProcessingLocalMedia) return
    viewModelScope.launch {
      localState.update {
        it.copy(
          isProcessingLocalMedia = true,
          localErrorMessage = null,
          localStatusMessage = "Processing ${item.fileName}...",
        )
      }
      try {
        val created = repository.postProcessSavedItem(item, request)
        localState.update { state ->
          state.copy(
            isProcessingLocalMedia = false,
            downloadedItems = listOf(created) + state.downloadedItems,
            localStatusMessage = "Created: ${created.fileName}",
            localErrorMessage = null,
          )
        }
      } catch (e: CancellationException) {
        localState.update { it.copy(isProcessingLocalMedia = false, localStatusMessage = null) }
        throw e
      } catch (e: Exception) {
        localState.update {
          it.copy(
            isProcessingLocalMedia = false,
            localStatusMessage = null,
            localErrorMessage = e.message?.takeIf { m -> m.isNotBlank() } ?: "Local processing failed",
          )
        }
      }
    }
  }

  fun exportBackupJson(
    playerLibrary: PlayerLibraryBackup? = null,
    bookReaderSettings: com.example.videodownloader.data.BackupBookReaderSettings? = null,
    markExported: Boolean = true,
  ): String {
    val encoded = AppBackupCodec.encode(AppBackupSnapshot.fromStore(settings, playerLibrary, bookReaderSettings))
    if (markExported) {
      localState.update { it.copy(backupStatusMessage = "Backup exported", localErrorMessage = null) }
    }
    return encoded
  }

  fun reportBackupExportResult(success: Boolean) {
    localState.update {
      if (success) {
        it.copy(backupStatusMessage = "Backup exported", localErrorMessage = null)
      } else {
        it.copy(backupStatusMessage = null, localErrorMessage = "Failed to export backup file.")
      }
    }
  }

  fun importBackupJson(
    rawJson: String,
    onRestorePlayerLibrary: ((PlayerLibraryBackup) -> Unit)? = null,
    onRestoreBookReaderSettings: ((com.example.videodownloader.data.BackupBookReaderSettings) -> Unit)? = null,
  ): Boolean {
    val snapshot = AppBackupCodec.decode(rawJson)
    if (snapshot == null) {
      localState.update {
        it.copy(
          backupStatusMessage = null,
          localErrorMessage = "Invalid backup JSON file.",
        )
      }
      return false
    }
    AppBackupSnapshot.applyToStore(snapshot, settings)
    snapshot.playerLibrary?.let { lib -> onRestorePlayerLibrary?.invoke(lib) }
    snapshot.bookReaderSettings?.let { br -> onRestoreBookReaderSettings?.invoke(br) }
    NetworkProxyHelper.proxyUrl = settings.getProxyUrl()
    SpeedLimitParser.globalLimitBytesPerSecond =
      SpeedLimitParser.bytesPerSecond(settings.getDownloadSpeedLimit())
    queueManager.setWifiOnlyEnabled(settings.isWifiOnlyDownloadsEnabled())
    queueManager.setScheduleConfig(
      DownloadScheduleConfig(
        enabled = settings.isScheduleEnabled(),
        startHour = settings.getScheduleStartHour(),
        endHour = settings.getScheduleEndHour(),
        chargingOnly = settings.isChargingOnlyEnabled(),
      ),
    )
    localState.update {
      it.copy(
        selectedQuality = settings.getSelectedQuality(),
        lastVideoQuality = settings.getLastVideoQuality(),
        selectedAudioFormat = settings.getAudioFormat(),
        selectedAudioBitrate = settings.getAudioBitrate(),
        includeSubtitles = settings.getIncludeSubtitles(),
        selectedAudioLanguage = settings.getPreferredAudioLanguage(),
        selectedSubtitleLanguage = settings.getPreferredSubtitleLanguage(),
        removeSponsors = settings.getRemoveSponsors(),
        embedAudioMetadata = settings.getEmbedAudioMetadata(),
        embedLyrics = settings.isEmbedLyricsEnabled(),
        wifiOnlyDownloads = settings.isWifiOnlyDownloadsEnabled(),
        autoDownloadShared = settings.getAutoDownloadShared(),
        useBrowserCookies = settings.isUseBrowserCookiesEnabled(),
        proxyUrl = settings.getProxyUrl().orEmpty(),
        downloadSpeedLimit = settings.getDownloadSpeedLimit().orEmpty(),
        scheduleEnabled = settings.isScheduleEnabled(),
        scheduleStartHour = settings.getScheduleStartHour(),
        scheduleEndHour = settings.getScheduleEndHour(),
        chargingOnlyDownloads = settings.isChargingOnlyEnabled(),
        stripTrackingParams = settings.isStripTrackingEnabled(),
        browserSearchEngine = settings.getBrowserSearchEngine(),
        browserUserAgentProfile = settings.getBrowserUserAgentProfile(),
        browserCustomUserAgent = settings.getBrowserCustomUserAgent().orEmpty(),
        concurrentFragments = settings.getConcurrentFragments(),
        skipDuplicatesEnabled = settings.isSkipDuplicatesEnabled(),
        confirmBeforeDelete = settings.isConfirmBeforeDeleteEnabled(),
        archiveCount = settings.getDownloadedUrlArchive().size,
        opdsCatalogUrl = settings.getOpdsCatalogUrl().orEmpty(),
        opdsCatalogs = settings.getOpdsCatalogs(),
        customSearchSources = settings.getCustomSearchSources(),
        themeMode = settings.getThemeMode(),
        dynamicColorEnabled = settings.isDynamicColorEnabled(),
        appLanguage = settings.getAppLanguage(),
        backupStatusMessage =
          "Restored: ${snapshot.mediaBookmarks.size} bookmarks, ${snapshot.customSites.size} sites",
        localErrorMessage = null,
      )
    }
    return true
  }

  private fun syncScheduleToQueue() {
    val local = localState.value
    queueManager.setScheduleConfig(
      DownloadScheduleConfig(
        enabled = local.scheduleEnabled,
        startHour = local.scheduleStartHour,
        endHour = local.scheduleEndHour,
        chargingOnly = local.chargingOnlyDownloads,
      ),
    )
  }

  fun renameOrMoveSavedItem(
    item: DownloadedItem,
    newBaseName: String?,
    newSubfolder: String?,
  ) {
    viewModelScope.launch {
      val updated =
        runCatching { repository.renameOrMoveSavedItem(item, newBaseName, newSubfolder) }
          .getOrNull()
      if (updated != null) {
        localState.update { state ->
          state.copy(
            downloadedItems =
              state.downloadedItems.map { existing ->
                if (existing.id == item.id || existing.contentUri == item.contentUri) updated else existing
              },
            localErrorMessage = null,
            localStatusMessage = "Saved: ${updated.fileName}",
          )
        }
      } else {
        localState.update {
          it.copy(localErrorMessage = "Could not rename or move file.")
        }
      }
    }
  }

  fun onAutoDownloadSharedChanged(enabled: Boolean) {
    settings.setAutoDownloadShared(enabled)
    localState.update { it.copy(autoDownloadShared = enabled) }
  }

  fun onUseBrowserCookiesChanged(enabled: Boolean) {
    settings.setUseBrowserCookiesEnabled(enabled)
    localState.update { it.copy(useBrowserCookies = enabled) }
  }

  fun onUpdateChannelSelected(channel: EngineUpdateChannel) {
    settings.setUpdateChannel(channel)
    localState.update { it.copy(updateChannel = channel) }
  }

  fun onHistoryFilterSelected(filter: HistoryMediaFilter) {
    localState.update { it.copy(historyFilter = filter) }
  }

  fun onHistorySearchQueryChanged(query: String) {
    localState.update { it.copy(historySearchQuery = query) }
  }

  fun onHistorySortOrderSelected(order: HistorySortOrder) {
    localState.update { it.copy(historySortOrder = order) }
  }

  fun onHistorySizeFilterSelected(filter: HistorySizeFilter) {
    localState.update { it.copy(historySizeFilter = filter) }
  }

  fun onHistoryDateFilterSelected(filter: HistoryDateFilter) {
    localState.update { it.copy(historyDateFilter = filter) }
  }

  fun onHistoryFolderFilterSelected(folder: String?) {
    localState.update { it.copy(historyFolderFilter = folder?.takeIf { f -> f.isNotBlank() }) }
  }

  fun resetHistorySortAndFilters() {
    localState.update {
      it.copy(
        historySortOrder = HistorySortOrder.NEWEST,
        historySizeFilter = HistorySizeFilter.ANY,
        historyDateFilter = HistoryDateFilter.ANY,
        historyFolderFilter = null,
      )
    }
  }

  fun deleteSavedItemsBulk(itemsToDelete: List<DownloadedItem>) {
    if (itemsToDelete.isEmpty() || localState.value.isDeletingBulk) return
    viewModelScope.launch {
      localState.update { it.copy(isDeletingBulk = true, localErrorMessage = null) }
      var deletedCount = 0
      var freedBytes = 0L
      val deletedIds = HashSet<String>()
      val hiddenKeysToRemove = HashSet<String>()
      val bannerItemId = queueManager.state.value.completedBannerItem?.id
      var clearBanner = false
      itemsToDelete.forEach { item ->
        val ok = runCatching { repository.deleteSavedItem(item) }.getOrDefault(false)
        if (ok) {
          deletedCount++
          freedBytes += item.sizeBytes.coerceAtLeast(0L)
          deletedIds.add(item.id)
          deletedIds.add(item.contentUri)
          hiddenKeysToRemove.addAll(historyKeysFor(item))
          if (bannerItemId != null && item.id == bannerItemId) {
            clearBanner = true
          }
        }
      }
      if (hiddenKeysToRemove.isNotEmpty()) {
        val currentHidden = settings.getHiddenHistoryItemIds()
        if (hiddenKeysToRemove.any { it in currentHidden }) {
          settings.setHiddenHistoryItemIds(currentHidden - hiddenKeysToRemove)
        }
      }
      if (clearBanner) {
        queueManager.dismissCompletedBanner()
      }
      val cacheBytes = runCatching { repository.getCacheSizeBytes() }.getOrDefault(0L)
      localState.update { state ->
        state.copy(
          isDeletingBulk = false,
          downloadedItems = state.downloadedItems.filterNot { it.id in deletedIds || it.contentUri in deletedIds },
          cacheSizeBytes = cacheBytes,
          localStatusMessage = "Deleted $deletedCount files (${formatFileSize(freedBytes)})",
        )
      }
    }
  }

  fun onProxyUrlSaved(rawProxyUrl: String): Boolean {
    val clean = rawProxyUrl.trim()
    if (!NetworkProxyHelper.isValidProxyUrl(clean)) {
      localState.update {
        it.copy(localErrorMessage = "Invalid proxy format. Use http://host:port or socks5://host:port")
      }
      return false
    }
    settings.setProxyUrl(clean.ifEmpty { null })
    NetworkProxyHelper.proxyUrl = clean.ifEmpty { null }
    proxyTestJob?.cancel()
    localState.update {
      it.copy(
        proxyUrl = clean,
        isTestingProxy = false,
        proxyCheckResult = null,
        localErrorMessage = null,
        localStatusMessage = if (clean.isEmpty()) "Proxy disabled" else "Proxy saved: $clean",
      )
    }
    return true
  }

  fun clearProxyCheckResult() {
    proxyTestJob?.cancel()
    localState.update { it.copy(isTestingProxy = false, proxyCheckResult = null) }
  }

  fun checkProxyConnection(rawProxyUrl: String) {
    val clean = rawProxyUrl.trim()
    proxyTestJob?.cancel()
    if (clean.isEmpty() || !NetworkProxyHelper.isValidProxyUrl(clean)) {
      localState.update {
        it.copy(isTestingProxy = false, proxyCheckResult = ProxyCheckResult.EmptyOrInvalid)
      }
      return
    }
    proxyTestJob =
      viewModelScope.launch {
        localState.update { it.copy(isTestingProxy = true, proxyCheckResult = null) }
        val result =
          try {
            withContext(ioDispatcher) { proxyTester(clean) }
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            ProxyCheckResult.Failure(e.message?.takeIf { it.isNotBlank() } ?: "Connection failed")
          }
        localState.update { it.copy(isTestingProxy = false, proxyCheckResult = result) }
      }
  }

  fun onDownloadSpeedLimitSaved(rawLimitInput: String): Boolean {
    when (val parsed = SpeedLimitParser.parse(rawLimitInput)) {
      SpeedLimitParseResult.Invalid -> {
        localState.update {
          it.copy(localErrorMessage = "Invalid speed limit. Enter MB/s (e.g. 2 or 1.5) or leave empty.")
        }
        return false
      }
      SpeedLimitParseResult.Unlimited -> {
        settings.setDownloadSpeedLimit(null)
        SpeedLimitParser.globalLimitBytesPerSecond = null
        localState.update {
          it.copy(
            downloadSpeedLimit = "",
            localErrorMessage = null,
            localStatusMessage = "Download speed limit removed",
          )
        }
        return true
      }
      is SpeedLimitParseResult.Valid -> {
        settings.setDownloadSpeedLimit(parsed.limit.normalizedInput)
        SpeedLimitParser.globalLimitBytesPerSecond = parsed.limit.bytesPerSecond
        localState.update {
          it.copy(
            downloadSpeedLimit = parsed.limit.normalizedInput,
            localErrorMessage = null,
            localStatusMessage = "Download speed limit: ${parsed.limit.ytDlpArg}/s",
          )
        }
        return true
      }
    }
  }

  fun onOpdsCatalogUrlSaved(rawUrl: String) {
    val clean = rawUrl.trim()
    settings.setOpdsCatalogUrl(clean.ifEmpty { null })
    val updated = if (clean.isEmpty()) emptyList() else OpdsCatalogCodec.migrateIfNeeded(emptyList(), clean)
    settings.setOpdsCatalogs(updated)
    localState.update {
      it.copy(
        opdsCatalogUrl = clean,
        opdsCatalogs = updated,
        localStatusMessage = if (clean.isEmpty()) "OPDS catalog reset to default" else "OPDS catalog saved",
      )
    }
  }

  fun addOpdsCatalog(rawName: String, rawUrl: String): Boolean {
    val normalizedUrl = OpdsCatalogCodec.normalizeUrl(rawUrl) ?: return false
    val current = localState.value.opdsCatalogs
    if (current.any { it.url.equals(normalizedUrl, ignoreCase = true) }) return true
    val entry =
      OpdsCatalogEntry(
        name = OpdsCatalogCodec.deriveName(rawName, normalizedUrl),
        url = normalizedUrl,
        enabled = true,
      )
    val next = current + entry
    settings.setOpdsCatalogs(next)
    localState.update {
      it.copy(
        opdsCatalogs = next,
        opdsCatalogUrl = next.firstOrNull { c -> c.enabled }?.url.orEmpty(),
        localStatusMessage = "Added OPDS: ${entry.name}",
      )
    }
    return true
  }

  fun toggleOpdsCatalog(id: String) {
    val next = localState.value.opdsCatalogs.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
    settings.setOpdsCatalogs(next)
    localState.update {
      it.copy(
        opdsCatalogs = next,
        opdsCatalogUrl = next.firstOrNull { c -> c.enabled }?.url.orEmpty(),
      )
    }
  }

  fun removeOpdsCatalog(id: String) {
    val next = localState.value.opdsCatalogs.filterNot { it.id == id }
    settings.setOpdsCatalogs(next)
    localState.update {
      it.copy(
        opdsCatalogs = next,
        opdsCatalogUrl = next.firstOrNull { c -> c.enabled }?.url.orEmpty(),
      )
    }
  }

  fun updateOpdsCatalog(id: String, rawName: String, rawUrl: String): Boolean {
    val normalizedUrl = OpdsCatalogCodec.normalizeUrl(rawUrl) ?: return false
    val current = localState.value.opdsCatalogs
    if (current.none { it.id == id }) return false
    if (current.any { it.id != id && it.url.equals(normalizedUrl, ignoreCase = true) }) return false
    val next =
      current.map { entry ->
        if (entry.id == id) {
          entry.copy(
            name = OpdsCatalogCodec.deriveName(rawName, normalizedUrl),
            url = normalizedUrl,
          )
        } else {
          entry
        }
      }
    settings.setOpdsCatalogs(next)
    localState.update {
      it.copy(
        opdsCatalogs = next,
        opdsCatalogUrl = next.firstOrNull { c -> c.enabled }?.url.orEmpty(),
      )
    }
    return true
  }

  fun addCustomSearchSource(rawName: String, rawUrl: String, explicitType: CustomSourceType? = null): Boolean {
    val normalizedUrl = CustomSearchSourceCodec.normalizeTemplateUrl(rawUrl) ?: return false
    val current = localState.value.customSearchSources
    if (current.any { it.urlTemplate.equals(normalizedUrl, ignoreCase = true) }) return true
    val resolvedType = explicitType ?: CustomSearchSourceCodec.inferType(normalizedUrl)
    val entry =
      CustomSearchSource(
        name = CustomSearchSourceCodec.deriveName(rawName, normalizedUrl),
        urlTemplate = normalizedUrl,
        type = resolvedType,
        enabled = true,
      )
    val next = current + entry
    settings.setCustomSearchSources(next)
    localState.update {
      it.copy(
        customSearchSources = next,
        localStatusMessage = "Added source: ${entry.name}",
      )
    }
    return true
  }

  fun updateCustomSearchSource(
    id: String,
    rawName: String,
    rawUrl: String,
    explicitType: CustomSourceType,
  ): Boolean {
    val normalizedUrl = CustomSearchSourceCodec.normalizeTemplateUrl(rawUrl) ?: return false
    val current = localState.value.customSearchSources
    if (current.none { it.id == id }) return false
    if (current.any { it.id != id && it.urlTemplate.equals(normalizedUrl, ignoreCase = true) }) return false
    val next =
      current.map { entry ->
        if (entry.id == id) {
          entry.copy(
            name = CustomSearchSourceCodec.deriveName(rawName, normalizedUrl),
            urlTemplate = normalizedUrl,
            type = explicitType,
          )
        } else {
          entry
        }
      }
    settings.setCustomSearchSources(next)
    localState.update { it.copy(customSearchSources = next) }
    return true
  }

  fun toggleCustomSearchSource(id: String) {
    val next = localState.value.customSearchSources.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
    settings.setCustomSearchSources(next)
    localState.update { it.copy(customSearchSources = next) }
  }

  fun removeCustomSearchSource(id: String) {
    val next = localState.value.customSearchSources.filterNot { it.id == id }
    settings.setCustomSearchSources(next)
    localState.update { it.copy(customSearchSources = next) }
  }

  fun onThemeModeSelected(mode: AppThemeMode) {
    settings.setThemeMode(mode)
    localState.update { it.copy(themeMode = mode) }
  }

  fun onDynamicColorChanged(enabled: Boolean) {
    settings.setDynamicColorEnabled(enabled)
    localState.update { it.copy(dynamicColorEnabled = enabled) }
  }

  fun onAppLanguageSelected(language: AppLanguage) {
    settings.setAppLanguage(language)
    localState.update { it.copy(appLanguage = language) }
  }

  fun startDownload() {
    val local = localState.value
    val initState = engineState.value
    if (initState is EngineInitState.Initializing) {
      localState.update {
        it.copy(localErrorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return
    }
    if (initState is EngineInitState.Error) {
      localState.update { it.copy(localErrorMessage = initState.message) }
      return
    }

    val normalizedUrl = UrlParser.normalizeUserUrl(local.urlInput)
    if (normalizedUrl == null) {
      localState.update {
        it.copy(localErrorMessage = "Please enter a valid URL (http:// or https://).")
      }
      return
    }
    val url =
      if (local.stripTrackingParams) {
        UrlParser.stripTrackingParameters(normalizedUrl)
      } else {
        normalizedUrl
      }

    if (UrlParser.isPurePlaylistUrl(url)) {
      if (local.isCutSectionEnabled) {
        localState.update {
          it.copy(localErrorMessage = "Disable \"Cut fragment\" before loading an entire playlist.")
        }
        return
      }
      loadPlaylist(url)
      return
    }

    val isDirectGif = MediaSniffer.isDirectGifUrl(url)
    val timeRange =
      if (local.isCutSectionEnabled && !isDirectGif) {
        when (val parsed = TimeRangeParser.parse(local.cutStartInput, local.cutEndInput)) {
          TimeRangeParseResult.Empty -> {
            localState.update {
              it.copy(localErrorMessage = "Enter a start or end timecode, or turn off Cut fragment.")
            }
            return
          }
          is TimeRangeParseResult.Error -> {
            localState.update { it.copy(localErrorMessage = parsed.message) }
            return
          }
          is TimeRangeParseResult.Valid -> parsed.range
        }
      } else {
        null
      }

    val activeOverride = local.formatOverride
    if (activeOverride == DownloadFormatOverride.AUTO && !isDirectGif && timeRange == null) {
      autoSwitchFromGifIfNeeded(url, ignoreCutSection = true)
    }
    val effectiveQuality = localState.value.selectedQuality

    cancelPreviewFetchJob()
    clipboardPreviewJob?.cancel()
    clipboardPreviewJob = null
    val resolvedTitle =
      DownloadPathHelper.sanitizeFileNameBase(local.customDownloadTitleInput)
        ?: localState.value.videoPreview
          ?.takeIf { it.sourceUrl == normalizedUrl || it.sourceUrl == url }
          ?.title
          ?.takeIf { it.isNotBlank() }
    val resolvedSubfolder = DownloadPathHelper.sanitizeSubfolderName(local.customDownloadSubfolderInput)

    enqueueDownloadRequest(
      DownloadRequestOptions(
        url = url,
        quality = if (isDirectGif && activeOverride == DownloadFormatOverride.AUTO) VideoQuality.GIF else effectiveQuality,
        audioFormat = local.selectedAudioFormat,
        includeSubtitles = if (isDirectGif && activeOverride == DownloadFormatOverride.AUTO) false else local.includeSubtitles,
        isDirectGifFile = isDirectGif && activeOverride == DownloadFormatOverride.AUTO,
        allowDirectFallback = isDirectGif || activeOverride == DownloadFormatOverride.FORCE_RAW || activeOverride == DownloadFormatOverride.FORCE_GIF,
        formatOverride = activeOverride,
        customTitle = resolvedTitle,
        timeRange = timeRange,
        removeSponsors = if (isDirectGif && activeOverride == DownloadFormatOverride.AUTO) false else local.removeSponsors,
        embedAudioMetadata = if (isDirectGif && activeOverride == DownloadFormatOverride.AUTO) false else local.embedAudioMetadata,
        audioBitrate = local.selectedAudioBitrate,
        embedLyrics = if (isDirectGif && activeOverride == DownloadFormatOverride.AUTO) false else local.embedLyrics,
        audioLanguage = local.selectedAudioLanguage,
        subtitleLanguage = local.selectedSubtitleLanguage,
        customSubfolder = resolvedSubfolder,
      ),
      clearInputIfIdle = false,
      normalizedInputUrl = url,
    )
  }

  fun loadPlaylist(urlOverride: String? = null) {
    val initState = engineState.value
    if (initState is EngineInitState.Initializing) {
      localState.update {
        it.copy(localErrorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return
    }
    if (initState is EngineInitState.Error) {
      localState.update { it.copy(localErrorMessage = initState.message) }
      return
    }

    val rawInput = urlOverride ?: localState.value.urlInput
    val url = UrlParser.normalizeUserUrl(rawInput)
    if (url == null) {
      localState.update {
        it.copy(localErrorMessage = "Please enter a valid playlist URL (http:// or https://).")
      }
      return
    }

    playlistFetchJob?.cancel()
    repository.cancelPlaylistFetch()
    playlistFetchJob =
      viewModelScope.launch {
        localState.update {
          it.copy(
            isLoadingPlaylist = true,
            playlistPreview = null,
            selectedPlaylistEntryUrls = emptySet(),
            localStatusMessage = "Loading playlist...",
            localErrorMessage = null,
          )
        }
        try {
          val info = repository.fetchPlaylist(url)
          if (info.entries.isEmpty()) {
            localState.update {
              it.copy(
                isLoadingPlaylist = false,
                localStatusMessage = null,
                localErrorMessage = "No downloadable videos found in this playlist.",
              )
            }
          } else if (info.entries.size == 1 && !UrlParser.isPurePlaylistUrl(url)) {
            val single = info.entries.first()
            localState.update {
              it.copy(isLoadingPlaylist = false, localStatusMessage = null)
            }
            enqueueDownloadRequest(
              DownloadRequestOptions(
                url = single.url,
                quality = localState.value.selectedQuality,
                audioFormat = localState.value.selectedAudioFormat,
                includeSubtitles = localState.value.includeSubtitles,
                customTitle = single.title,
                removeSponsors = localState.value.removeSponsors,
                embedAudioMetadata = localState.value.embedAudioMetadata,
                audioBitrate = localState.value.selectedAudioBitrate,
                embedLyrics = localState.value.embedLyrics,
              ),
              clearInputIfIdle = false,
              normalizedInputUrl = single.url,
            )
          } else {
            localState.update {
              it.copy(
                isLoadingPlaylist = false,
                localStatusMessage = null,
                playlistPreview = info,
                selectedPlaylistEntryUrls = info.entries.map { entry -> entry.url }.toSet(),
              )
            }
          }
        } catch (_: CancellationException) {
          localState.update {
            it.copy(
              isLoadingPlaylist = false,
              localStatusMessage = "Playlist loading cancelled",
            )
          }
        } catch (e: Exception) {
          localState.update {
            it.copy(
              isLoadingPlaylist = false,
              localStatusMessage = null,
              localErrorMessage = formatDownloadError(e.message, url),
            )
          }
        }
      }
  }

  fun cancelPlaylistLoad() {
    repository.cancelPlaylistFetch()
    playlistFetchJob?.cancel()
    playlistFetchJob = null
    localState.update {
      it.copy(isLoadingPlaylist = false, localStatusMessage = "Playlist loading cancelled")
    }
  }

  fun togglePlaylistEntry(entryUrl: String) {
    localState.update { current ->
      val next =
        if (entryUrl in current.selectedPlaylistEntryUrls) {
          current.selectedPlaylistEntryUrls - entryUrl
        } else {
          current.selectedPlaylistEntryUrls + entryUrl
        }
      current.copy(selectedPlaylistEntryUrls = next)
    }
  }

  fun selectAllPlaylistEntries() {
    localState.update { current ->
      val allUrls = current.playlistPreview?.entries?.map { it.url }?.toSet().orEmpty()
      current.copy(selectedPlaylistEntryUrls = allUrls)
    }
  }

  fun deselectAllPlaylistEntries() {
    localState.update { it.copy(selectedPlaylistEntryUrls = emptySet()) }
  }

  fun dismissPlaylistPreview() {
    localState.update {
      it.copy(playlistPreview = null, selectedPlaylistEntryUrls = emptySet())
    }
  }

  fun downloadSelectedPlaylistEntries() {
    val current = localState.value
    val playlist = current.playlistPreview ?: return
    val selectedUrls = current.selectedPlaylistEntryUrls
    val chosenEntries = playlist.entries.filter { it.url in selectedUrls }
    if (chosenEntries.isEmpty()) return

    autoSwitchFromGifIfNeeded(chosenEntries.map { it.url }, ignoreCutSection = true)
    val effectiveQuality = localState.value.selectedQuality

    val optionsList =
      chosenEntries.map { entry ->
        DownloadRequestOptions(
          url = entry.url,
          quality = effectiveQuality,
          audioFormat = current.selectedAudioFormat,
          includeSubtitles = current.includeSubtitles,
          customTitle = entry.title,
          removeSponsors = current.removeSponsors,
          embedAudioMetadata = current.embedAudioMetadata,
          audioBitrate = current.selectedAudioBitrate,
          embedLyrics = current.embedLyrics,
          audioLanguage = current.selectedAudioLanguage,
          subtitleLanguage = current.selectedSubtitleLanguage,
          customSubfolder = DownloadPathHelper.sanitizeSubfolderName(current.customDownloadSubfolderInput),
        )
      }

    localState.update {
      it.copy(
        urlInput = "",
        playlistPreview = null,
        selectedPlaylistEntryUrls = emptySet(),
        localErrorMessage = null,
        localStatusMessage = null,
      )
    }
    queueManager.enqueueAll(optionsList)
  }

  fun clearQueue() {
    queueManager.clearQueued()
  }

  fun enqueueCustomDownload(options: DownloadRequestOptions): Boolean {
    val initState = engineState.value
    if (initState is EngineInitState.Initializing) {
      localState.update {
        it.copy(localErrorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return false
    }
    if (initState is EngineInitState.Error) {
      localState.update { it.copy(localErrorMessage = initState.message) }
      return false
    }
    enqueueDownloadRequest(options, clearInputIfIdle = true, normalizedInputUrl = null)
    return true
  }

  fun enqueueCustomDownloads(optionsList: List<DownloadRequestOptions>): Boolean {
    if (optionsList.isEmpty()) return false
    val initState = engineState.value
    if (initState is EngineInitState.Initializing) {
      localState.update {
        it.copy(localErrorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return false
    }
    if (initState is EngineInitState.Error) {
      localState.update { it.copy(localErrorMessage = initState.message) }
      return false
    }
    return handleBatchDuplicateCheck(optionsList)
  }

  private fun autoSwitchFromGifIfNeeded(
    rawUrl: String,
    ignoreCutSection: Boolean = false,
  ): Boolean {
    val normalized = UrlParser.normalizeUserUrl(rawUrl) ?: return false
    return autoSwitchFromGifIfNeeded(listOf(normalized), ignoreCutSection = ignoreCutSection)
  }

  private fun autoSwitchFromGifIfNeeded(
    urls: List<String>,
    ignoreCutSection: Boolean = false,
  ): Boolean {
    val local = localState.value
    if (local.formatOverride != DownloadFormatOverride.AUTO) return false
    val hasTimeRange = !ignoreCutSection && local.isCutSectionEnabled
    val shouldSwitch =
      urls.any { url ->
        DownloadFormatGuard.shouldAutoSwitchFromGif(
          url = url,
          quality = local.selectedQuality,
          hasTimeRange = hasTimeRange,
          formatOverride = local.formatOverride,
        )
      }
    if (!shouldSwitch) return false
    val fallbackQuality =
      local.lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif }
        ?: DownloadFormatGuard.defaultNonGifVideoQuality
    settings.setSelectedQuality(fallbackQuality)
    settings.setLastVideoQuality(fallbackQuality)
    localState.update { it.copy(selectedQuality = fallbackQuality, lastVideoQuality = fallbackQuality) }
    _formatAutoSwitchEvents.trySend(fallbackQuality)
    return true
  }

  private fun enqueueDownloadRequest(
    options: DownloadRequestOptions,
    clearInputIfIdle: Boolean,
    normalizedInputUrl: String?,
    bypassDuplicateCheck: Boolean = false,
  ) {
    val fallbackQuality =
      localState.value.lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif }
        ?: DownloadFormatGuard.defaultNonGifVideoQuality
    val checkResult = DownloadFormatGuard.normalizeAndVerify(options, fallbackVideoQuality = fallbackQuality)
    val normalizedOptions = checkResult.options
    if (
      options.formatOverride == DownloadFormatOverride.AUTO &&
        options.quality == VideoQuality.GIF &&
        normalizedOptions.quality == fallbackQuality
    ) {
      if (localState.value.selectedQuality == VideoQuality.GIF) {
        settings.setSelectedQuality(normalizedOptions.quality)
        settings.setLastVideoQuality(normalizedOptions.quality)
        localState.update {
          it.copy(selectedQuality = normalizedOptions.quality, lastVideoQuality = normalizedOptions.quality)
        }
      }
      _formatAutoSwitchEvents.trySend(normalizedOptions.quality)
    }
    if (!bypassDuplicateCheck && localState.value.skipDuplicatesEnabled) {
      val keyPrimary = DownloadArchiveHelper.normalizeArchiveUrl(normalizedOptions.pageUrl ?: normalizedOptions.url)
      val keyDirect = DownloadArchiveHelper.normalizeArchiveUrl(normalizedOptions.url)
      val inQueueKeys = activeAndQueuedArchiveKeys()
      val inQueue = keyPrimary in inQueueKeys || keyDirect in inQueueKeys
      val inArchive =
        if (!inQueue) {
          val archive = settings.getDownloadedUrlArchive()
          keyPrimary in archive || keyDirect in archive
        } else {
          false
        }
      if (inQueue || inArchive) {
        localState.update {
          it.copy(
            pendingDuplicatePrompt =
              PendingDuplicatePrompt.Single(
                options = normalizedOptions,
                clearInputIfIdle = clearInputIfIdle,
                normalizedInputUrl = normalizedInputUrl,
                inQueue = inQueue,
              ),
          )
        }
        return
      }
    }
    val busyOrPaused = queueManager.state.value.isDownloading || queueManager.state.value.isPaused
    val clearedInput = !clearInputIfIdle && busyOrPaused
    localState.update {
      it.copy(
        urlInput =
          when {
            clearInputIfIdle -> it.urlInput
            busyOrPaused -> ""
            normalizedInputUrl != null -> normalizedInputUrl
            else -> it.urlInput
          },
        isLoadingPreview = false,
        videoPreview = if (clearedInput) null else it.videoPreview,
        previewError = if (clearedInput) false else it.previewError,
        localErrorMessage = null,
        localStatusMessage = null,
      )
    }
    queueManager.enqueue(normalizedOptions)
  }

  fun removeFromQueue(taskId: String) {
    queueManager.removeFromQueue(taskId)
  }

  fun moveQueuedTaskToTop(taskId: String) {
    queueManager.moveQueuedTaskToTop(taskId)
  }

  fun retryLastFailedDownload() {
    val initState = engineState.value
    if (initState is EngineInitState.Initializing || initState is EngineInitState.Error) return
    localState.update { it.copy(localErrorMessage = null) }
    queueManager.retryLastFailed()
  }

  fun retryLastFailedWithOverride(override: DownloadFormatOverride) {
    val initState = engineState.value
    if (initState is EngineInitState.Initializing || initState is EngineInitState.Error) return
    val fallbackQuality =
      localState.value.lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif }
        ?: DownloadFormatGuard.defaultNonGifVideoQuality
    localState.update { it.copy(localErrorMessage = null) }
    queueManager.retryLastFailedWithOverride(override, fallbackQuality)
  }

  fun pauseDownload() {
    queueManager.pauseActive()
  }

  fun resumeDownload() {
    queueManager.resumePaused()
  }

  fun cancelPausedDownload() {
    queueManager.cancelPaused()
  }

  fun cancelDownload() {
    queueManager.cancelActive()
  }

  fun dismissCompletedBanner() {
    queueManager.dismissCompletedBanner()
  }

  fun onCookiesSelected(uriString: String) {
    viewModelScope.launch {
      val imported = runCatching { repository.importCookies(uriString) }.getOrDefault(false)
      localState.update {
        if (imported) {
          it.copy(
            hasCookies = true,
            localStatusMessage = "cookies.txt attached",
            localErrorMessage = null,
          )
        } else {
          it.copy(localErrorMessage = "Could not read cookies.txt")
        }
      }
    }
  }

  fun onClearCookies() {
    repository.clearCookies()
    localState.update {
      it.copy(hasCookies = false, localStatusMessage = "cookies.txt removed")
    }
  }

  fun updateEngine() {
    val current = localState.value
    if (current.isUpdatingEngine || queueManager.state.value.isDownloading || queueManager.state.value.isPaused) return
    val channel = current.updateChannel
    viewModelScope.launch {
      localState.update {
        it.copy(
          isUpdatingEngine = true,
          localStatusMessage = "Updating yt-dlp (${channel.label})...",
          localErrorMessage = null,
        )
      }
      try {
        val status = repository.updateEngine(channel)
        val version = repository.getEngineVersion()
        val msg =
          when (status) {
            EngineUpdateStatus.DONE -> "yt-dlp updated (${version ?: channel.label})"
            EngineUpdateStatus.ALREADY_UP_TO_DATE ->
              "yt-dlp is already up to date (${version ?: channel.label})"
          }
        localState.update {
          it.copy(isUpdatingEngine = false, engineVersion = version, localStatusMessage = msg)
        }
      } catch (e: Exception) {
        localState.update {
          it.copy(
            isUpdatingEngine = false,
            localErrorMessage = "Failed to update yt-dlp: ${e.message ?: "unknown error"}",
          )
        }
      }
    }
  }

  fun clearEngineCache() {
    val current = localState.value
    if (current.isClearingCache || queueManager.state.value.isDownloading || queueManager.state.value.isPaused) return
    viewModelScope.launch {
      localState.update {
        it.copy(
          isClearingCache = true,
          localStatusMessage = "Clearing yt-dlp cache...",
          localErrorMessage = null,
        )
      }
      val ok = runCatching { repository.clearEngineCache() }.getOrDefault(false)
      val cacheBytes = runCatching { repository.getCacheSizeBytes() }.getOrDefault(0L)
      localState.update {
        it.copy(
          isClearingCache = false,
          cacheSizeBytes = cacheBytes,
          localStatusMessage = if (ok) "yt-dlp cache cleared" else "Download cache cleared",
        )
      }
    }
  }

  fun onAutoCheckAppUpdatesChanged(enabled: Boolean) {
    settings.setAutoCheckAppUpdatesEnabled(enabled)
    if (!enabled) {
      appUpdateCheckJob?.cancel()
      appUpdateCheckJob = null
    }
    localState.update {
      it.copy(
        autoCheckAppUpdates = enabled,
        isCheckingAppUpdate = if (enabled) it.isCheckingAppUpdate else false,
        showAppUpdateDialog = if (enabled) it.showAppUpdateDialog else false,
        appUpdateCheckStatus = if (!enabled) null else it.appUpdateCheckStatus,
      )
    }
  }

  fun checkForAppUpdatesManually() {
    val repo = appUpdateRepository ?: return
    if (localState.value.isCheckingAppUpdate || localState.value.isDownloadingAppUpdate) return
    appUpdateCheckJob?.cancel()
    appUpdateCheckJob =
      viewModelScope.launch {
        localState.update {
          it.copy(
            isCheckingAppUpdate = true,
            appUpdateCheckStatus = "Checking for app updates...",
          )
        }
        try {
          val latest = repo.fetchLatestRelease()
          settings.setLastAppUpdateCheckMs(timeProvider())
          if (latest != null && AppVersionComparator.isNewerVersion(latest.tagName, currentAppVersion)) {
            localState.update {
              it.copy(
                isCheckingAppUpdate = false,
                availableAppUpdate = latest,
                showAppUpdateDialog = true,
                appUpdateCheckStatus = "Update available: ${latest.tagName}",
                appUpdateDownloadError = null,
                appUpdateDownloadedApkPath = null,
                appUpdateDownloadProgress = 0f,
              )
            }
          } else {
            localState.update {
              it.copy(
                isCheckingAppUpdate = false,
                availableAppUpdate = null,
                showAppUpdateDialog = false,
                appUpdateCheckStatus = "You are using the latest version (v$currentAppVersion)",
              )
            }
          }
        } catch (_: CancellationException) {
          localState.update { it.copy(isCheckingAppUpdate = false) }
        } catch (e: Exception) {
          localState.update {
            it.copy(
              isCheckingAppUpdate = false,
              appUpdateCheckStatus = "Update check failed: ${e.message ?: "network error"}",
            )
          }
        }
      }
  }

  fun openAppUpdateDialog() {
    if (localState.value.availableAppUpdate == null) return
    localState.update { it.copy(showAppUpdateDialog = true, appUpdateDownloadError = null) }
  }

  fun dismissAppUpdateDialog(skipThisVersion: Boolean = false) {
    val tag = localState.value.availableAppUpdate?.tagName
    if (skipThisVersion && tag != null) {
      settings.setSkippedAppUpdateTag(tag)
    }
    localState.update { it.copy(showAppUpdateDialog = false) }
  }

  fun downloadAndInstallAppUpdate() {
    val existingPath = localState.value.appUpdateDownloadedApkPath
    if (existingPath != null) {
      val existingFile = File(existingPath)
      if (existingFile.isFile && existingFile.length() > 0L) {
        _apkInstallEvents.trySend(existingFile)
        return
      }
    }

    val repo = appUpdateRepository ?: return
    val release = localState.value.availableAppUpdate ?: return
    if (localState.value.isDownloadingAppUpdate) return

    appUpdateDownloadJob =
      viewModelScope.launch {
        localState.update {
          it.copy(
            isDownloadingAppUpdate = true,
            appUpdateDownloadProgress = 0f,
            appUpdateDownloadError = null,
            appUpdateDownloadedApkPath = null,
          )
        }
        try {
          repo.downloadUpdateApk(release).collect { event ->
            when (event) {
              is AppUpdateDownloadEvent.Progress -> {
                localState.update { it.copy(appUpdateDownloadProgress = event.percent) }
              }
              is AppUpdateDownloadEvent.Completed -> {
                localState.update {
                  it.copy(
                    isDownloadingAppUpdate = false,
                    appUpdateDownloadProgress = 100f,
                    appUpdateDownloadedApkPath = event.apkFile.absolutePath,
                    appUpdateDownloadError = null,
                  )
                }
                _apkInstallEvents.trySend(event.apkFile)
              }
            }
          }
        } catch (_: CancellationException) {
          localState.update {
            it.copy(isDownloadingAppUpdate = false, appUpdateDownloadProgress = 0f)
          }
        } catch (e: Exception) {
          localState.update {
            it.copy(
              isDownloadingAppUpdate = false,
              appUpdateDownloadError = e.message ?: "Failed to download APK",
            )
          }
        }
      }
  }

  fun cancelAppUpdateDownload() {
    appUpdateDownloadJob?.cancel()
    appUpdateDownloadJob = null
    appUpdateRepository?.cancelApkDownload()
    localState.update {
      it.copy(
        isDownloadingAppUpdate = false,
        appUpdateDownloadProgress = 0f,
        showAppUpdateDialog = false,
      )
    }
  }

  private fun autoCheckForAppUpdateIfDue() {
    val repo = appUpdateRepository ?: return
    if (!settings.isAutoCheckAppUpdatesEnabled()) return
    val now = timeProvider()
    val lastCheck = settings.getLastAppUpdateCheckMs()
    if (lastCheck > 0L && now - lastCheck < APP_UPDATE_CHECK_INTERVAL_MS) return

    appUpdateCheckJob =
      viewModelScope.launch {
        try {
          val latest = repo.fetchLatestRelease() ?: return@launch
          settings.setLastAppUpdateCheckMs(timeProvider())
          if (!AppVersionComparator.isNewerVersion(latest.tagName, currentAppVersion)) {
            return@launch
          }
          if (latest.tagName == settings.getSkippedAppUpdateTag()) {
            return@launch
          }
          if (!localState.value.autoCheckAppUpdates) return@launch
          localState.update {
            it.copy(
              availableAppUpdate = latest,
              showAppUpdateDialog = true,
              appUpdateDownloadError = null,
              appUpdateDownloadedApkPath = null,
              appUpdateCheckStatus = "Update available: ${latest.tagName}",
            )
          }
        } catch (_: CancellationException) {
          // Ignore cleanly.
        } catch (_: Exception) {
          // Silent failure during background startup check.
        }
      }
  }

  private companion object {
    const val PREVIEW_DEBOUNCE_MS = 650L
    const val APP_UPDATE_CHECK_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
  }
}

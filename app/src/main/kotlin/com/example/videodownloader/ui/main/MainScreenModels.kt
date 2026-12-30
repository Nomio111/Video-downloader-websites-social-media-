package com.example.videodownloader.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AppBackupCodec
import com.example.videodownloader.data.AppBackupSnapshot
import com.example.videodownloader.data.AppLanguage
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
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.WatchLaterItem
import com.example.videodownloader.data.formatDownloadError
import com.example.videodownloader.service.DownloadQueueManager
import com.example.videodownloader.service.DownloadQueueState
import java.io.File
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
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

enum class HistoryMediaFilter(val label: String) {
  ALL("All"),
  VIDEO("Video"),
  AUDIO("Audio"),
  BOOKS("Books"),
  GIF("GIF"),
  ;

  fun matches(item: DownloadedItem): Boolean =
    when (this) {
      ALL -> true
      VIDEO -> item.mimeType.startsWith("video/")
      AUDIO -> item.mimeType.startsWith("audio/")
      GIF -> item.mimeType.startsWith("image/")
      BOOKS ->
        !item.mimeType.startsWith("video/") &&
          !item.mimeType.startsWith("audio/") &&
          !item.mimeType.startsWith("image/")
    }
}

sealed interface PendingDuplicatePrompt {
  data class Single(
    val options: DownloadRequestOptions,
    val clearInputIfIdle: Boolean,
    val normalizedInputUrl: String?,
    val inQueue: Boolean,
  ) : PendingDuplicatePrompt

  data class Batch(
    val newOptions: List<DownloadRequestOptions>,
    val duplicateOptions: List<DownloadRequestOptions>,
    val inQueueCount: Int,
  ) : PendingDuplicatePrompt
}

data class MainUiState(
  val urlInput: String = "",
  val clipboardSuggestionUrl: String? = null,
  val clipboardPreview: VideoPreviewInfo? = null,
  val isLoadingClipboardPreview: Boolean = false,
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val lastVideoQuality: VideoQuality = VideoQuality.P720,
  val formatOverride: DownloadFormatOverride = DownloadFormatOverride.AUTO,
  val selectedAudioFormat: AudioFormat = AudioFormat.M4A,
  val selectedAudioBitrate: AudioBitrate = AudioBitrate.AUTO,
  val includeSubtitles: Boolean = false,
  val selectedAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val selectedSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val removeSponsors: Boolean = false,
  val embedAudioMetadata: Boolean = true,
  val embedLyrics: Boolean = true,
  val wifiOnlyDownloads: Boolean = false,
  val downloadFolderUri: String? = null,
  val downloadFolderLabel: String? = null,
  val autoDownloadShared: Boolean = false,
  val isCutSectionEnabled: Boolean = false,
  val cutStartInput: String = "",
  val cutEndInput: String = "",
  val customDownloadTitleInput: String = "",
  val customDownloadSubfolderInput: String = "",
  val scheduleEnabled: Boolean = false,
  val scheduleStartHour: Int = 1,
  val scheduleEndHour: Int = 7,
  val chargingOnlyDownloads: Boolean = false,
  val stripTrackingParams: Boolean = true,
  val browserSearchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  val browserUserAgentProfile: BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE,
  val browserCustomUserAgent: String = "",
  val concurrentFragments: Int = DEFAULT_CONCURRENT_FRAGMENTS,
  val skipDuplicatesEnabled: Boolean = true,
  val confirmBeforeDelete: Boolean = true,
  val archiveCount: Int = 0,
  val pendingDuplicatePrompt: PendingDuplicatePrompt? = null,
  val pendingBatchUrlsDraft: String? = null,
  val isProcessingLocalMedia: Boolean = false,
  val backupStatusMessage: String? = null,
  val updateChannel: EngineUpdateChannel = EngineUpdateChannel.STABLE,
  val engineVersion: String? = null,
  val engineInitState: EngineInitState = EngineInitState.Initializing,
  val isDownloading: Boolean = false,
  val isPaused: Boolean = false,
  val activeTask: QueuedDownloadTask? = null,
  val pausedTask: PausedDownloadTask? = null,
  val queuedTasks: List<QueuedDownloadTask> = emptyList(),
  val progressPercent: Float = 0f,
  val etaSeconds: Long = -1L,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val lastFailedUrl: String? = null,
  val lastFailedOrigin: DownloadOrigin? = null,
  val canRetryLastFailed: Boolean = false,
  val isUpdatingEngine: Boolean = false,
  val isClearingCache: Boolean = false,
  val hasCookies: Boolean = false,
  val useBrowserCookies: Boolean = true,
  val isLoadingPlaylist: Boolean = false,
  val playlistPreview: PlaylistInfo? = null,
  val selectedPlaylistEntryUrls: Set<String> = emptySet(),
  val isLoadingPreview: Boolean = false,
  val videoPreview: VideoPreviewInfo? = null,
  val previewError: Boolean = false,
  val currentAppVersion: String = "1.0",
  val autoCheckAppUpdates: Boolean = true,
  val isCheckingAppUpdate: Boolean = false,
  val availableAppUpdate: AppReleaseInfo? = null,
  val showAppUpdateDialog: Boolean = false,
  val appUpdateCheckStatus: String? = null,
  val isDownloadingAppUpdate: Boolean = false,
  val appUpdateDownloadProgress: Float = 0f,
  val appUpdateDownloadedApkPath: String? = null,
  val appUpdateDownloadError: String? = null,
  val completedBannerItem: DownloadedItem? = null,
  val downloadedItems: List<DownloadedItem> = emptyList(),
  val historyFilter: HistoryMediaFilter = HistoryMediaFilter.ALL,
  val historySearchQuery: String = "",
  val historySortOrder: HistorySortOrder = HistorySortOrder.NEWEST,
  val historySizeFilter: HistorySizeFilter = HistorySizeFilter.ANY,
  val historyDateFilter: HistoryDateFilter = HistoryDateFilter.ANY,
  val historyFolderFilter: String? = null,
  val cacheSizeBytes: Long = 0L,
  val isDeletingBulk: Boolean = false,
  val proxyUrl: String = "",
  val isTestingProxy: Boolean = false,
  val proxyCheckResult: ProxyCheckResult? = null,
  val downloadSpeedLimit: String = "",
  val opdsCatalogUrl: String = "",
  val opdsCatalogs: List<OpdsCatalogEntry> = emptyList(),
  val customSearchSources: List<CustomSearchSource> = emptyList(),
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val dynamicColorEnabled: Boolean = false,
  val appLanguage: AppLanguage = AppLanguage.SYSTEM,
  val watchLaterItems: List<WatchLaterItem> = emptyList(),
  val isRefreshingWatchLater: Boolean = false,
) {
  val filteredDownloadedItems: List<DownloadedItem>
    get() =
      StorageCleanupHelper.filterAndSort(
        items = downloadedItems,
        mediaFilter = historyFilter,
        searchQuery = historySearchQuery,
        sortOrder = historySortOrder,
        sizeFilter = historySizeFilter,
        dateFilter = historyDateFilter,
        folderFilter = historyFolderFilter,
        nowMs = System.currentTimeMillis(),
      )

  val hasActiveHistorySortOrFilter: Boolean
    get() =
      historySortOrder != HistorySortOrder.NEWEST ||
        historySizeFilter != HistorySizeFilter.ANY ||
        historyDateFilter != HistoryDateFilter.ANY ||
        !historyFolderFilter.isNullOrBlank()

  val availableHistoryFolders: List<String>
    get() = StorageCleanupHelper.availableFolders(downloadedItems)

  val storageBreakdown: StorageBreakdown
    get() = StorageCleanupHelper.computeBreakdown(downloadedItems, cacheSizeBytes)
}

internal data class LocalScreenState(
  val urlInput: String = "",
  val clipboardSuggestionUrl: String? = null,
  val clipboardPreview: VideoPreviewInfo? = null,
  val isLoadingClipboardPreview: Boolean = false,
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val lastVideoQuality: VideoQuality = VideoQuality.P720,
  val formatOverride: DownloadFormatOverride = DownloadFormatOverride.AUTO,
  val selectedAudioFormat: AudioFormat = AudioFormat.M4A,
  val selectedAudioBitrate: AudioBitrate = AudioBitrate.AUTO,
  val includeSubtitles: Boolean = false,
  val selectedAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val selectedSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val removeSponsors: Boolean = false,
  val embedAudioMetadata: Boolean = true,
  val embedLyrics: Boolean = true,
  val wifiOnlyDownloads: Boolean = false,
  val downloadFolderUri: String? = null,
  val downloadFolderLabel: String? = null,
  val autoDownloadShared: Boolean = false,
  val isCutSectionEnabled: Boolean = false,
  val cutStartInput: String = "",
  val cutEndInput: String = "",
  val customDownloadTitleInput: String = "",
  val customDownloadSubfolderInput: String = "",
  val scheduleEnabled: Boolean = false,
  val scheduleStartHour: Int = 1,
  val scheduleEndHour: Int = 7,
  val chargingOnlyDownloads: Boolean = false,
  val stripTrackingParams: Boolean = true,
  val browserSearchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  val browserUserAgentProfile: BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE,
  val browserCustomUserAgent: String = "",
  val concurrentFragments: Int = DEFAULT_CONCURRENT_FRAGMENTS,
  val skipDuplicatesEnabled: Boolean = true,
  val confirmBeforeDelete: Boolean = true,
  val stagedDeletionIds: Set<String> = emptySet(),
  val archiveCount: Int = 0,
  val pendingDuplicatePrompt: PendingDuplicatePrompt? = null,
  val pendingBatchUrlsDraft: String? = null,
  val isProcessingLocalMedia: Boolean = false,
  val backupStatusMessage: String? = null,
  val updateChannel: EngineUpdateChannel = EngineUpdateChannel.STABLE,
  val engineVersion: String? = null,
  val isUpdatingEngine: Boolean = false,
  val isClearingCache: Boolean = false,
  val hasCookies: Boolean = false,
  val useBrowserCookies: Boolean = true,
  val isLoadingPlaylist: Boolean = false,
  val playlistPreview: PlaylistInfo? = null,
  val selectedPlaylistEntryUrls: Set<String> = emptySet(),
  val isLoadingPreview: Boolean = false,
  val videoPreview: VideoPreviewInfo? = null,
  val previewError: Boolean = false,
  val autoCheckAppUpdates: Boolean = true,
  val isCheckingAppUpdate: Boolean = false,
  val availableAppUpdate: AppReleaseInfo? = null,
  val showAppUpdateDialog: Boolean = false,
  val appUpdateCheckStatus: String? = null,
  val isDownloadingAppUpdate: Boolean = false,
  val appUpdateDownloadProgress: Float = 0f,
  val appUpdateDownloadedApkPath: String? = null,
  val appUpdateDownloadError: String? = null,
  val localStatusMessage: String? = null,
  val localErrorMessage: String? = null,
  val downloadedItems: List<DownloadedItem> = emptyList(),
  val historyFilter: HistoryMediaFilter = HistoryMediaFilter.ALL,
  val historySearchQuery: String = "",
  val historySortOrder: HistorySortOrder = HistorySortOrder.NEWEST,
  val historySizeFilter: HistorySizeFilter = HistorySizeFilter.ANY,
  val historyDateFilter: HistoryDateFilter = HistoryDateFilter.ANY,
  val historyFolderFilter: String? = null,
  val cacheSizeBytes: Long = 0L,
  val isDeletingBulk: Boolean = false,
  val proxyUrl: String = "",
  val isTestingProxy: Boolean = false,
  val proxyCheckResult: ProxyCheckResult? = null,
  val downloadSpeedLimit: String = "",
  val opdsCatalogUrl: String = "",
  val opdsCatalogs: List<OpdsCatalogEntry> = emptyList(),
  val customSearchSources: List<CustomSearchSource> = emptyList(),
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val dynamicColorEnabled: Boolean = false,
  val appLanguage: AppLanguage = AppLanguage.SYSTEM,
  val watchLaterItems: List<WatchLaterItem> = emptyList(),
  val isRefreshingWatchLater: Boolean = false,
)

package com.example.videodownloader.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.service.DownloadQueueManager
import com.example.videodownloader.service.DownloadQueueState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
  val urlInput: String = "",
  val clipboardSuggestionUrl: String? = null,
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val selectedAudioFormat: AudioFormat = AudioFormat.M4A,
  val includeSubtitles: Boolean = false,
  val autoDownloadShared: Boolean = false,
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
  val isUpdatingEngine: Boolean = false,
  val isClearingCache: Boolean = false,
  val hasCookies: Boolean = false,
  val completedBannerItem: DownloadedItem? = null,
  val downloadedItems: List<DownloadedItem> = emptyList(),
)

private data class LocalScreenState(
  val urlInput: String = "",
  val clipboardSuggestionUrl: String? = null,
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val selectedAudioFormat: AudioFormat = AudioFormat.M4A,
  val includeSubtitles: Boolean = false,
  val autoDownloadShared: Boolean = false,
  val updateChannel: EngineUpdateChannel = EngineUpdateChannel.STABLE,
  val engineVersion: String? = null,
  val isUpdatingEngine: Boolean = false,
  val isClearingCache: Boolean = false,
  val hasCookies: Boolean = false,
  val localStatusMessage: String? = null,
  val localErrorMessage: String? = null,
  val downloadedItems: List<DownloadedItem> = emptyList(),
)

class MainScreenViewModel(
  private val repository: VideoRepository,
  private val queueManager: DownloadQueueManager,
  private val settings: SettingsStore,
  initialEngineState: StateFlow<EngineInitState>,
) : ViewModel() {

  private val localState =
    MutableStateFlow(
      LocalScreenState(
        selectedQuality = settings.getSelectedQuality(),
        selectedAudioFormat = settings.getAudioFormat(),
        includeSubtitles = settings.getIncludeSubtitles(),
        autoDownloadShared = settings.getAutoDownloadShared(),
        updateChannel = settings.getUpdateChannel(),
        engineVersion = repository.getEngineVersion(),
        hasCookies = repository.hasCookies(),
      ),
    )

  private var dismissedClipboardUrl: String? = null
  private val engineState: StateFlow<EngineInitState> = initialEngineState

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
    viewModelScope.launch {
      initialEngineState.collect { initState ->
        if (initState is EngineInitState.Ready) {
          localState.update { it.copy(engineVersion = repository.getEngineVersion()) }
        }
      }
    }
    viewModelScope.launch {
      queueManager.completedEvents.collect {
        refreshSavedItems()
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
      selectedQuality = local.selectedQuality,
      selectedAudioFormat = local.selectedAudioFormat,
      includeSubtitles = local.includeSubtitles,
      autoDownloadShared = local.autoDownloadShared,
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
      isUpdatingEngine = local.isUpdatingEngine,
      isClearingCache = local.isClearingCache,
      hasCookies = local.hasCookies,
      completedBannerItem = queue.completedBannerItem,
      downloadedItems = local.downloadedItems,
    )

  fun refreshSavedItems() {
    viewModelScope.launch {
      val items = runCatching { repository.loadSavedItems() }.getOrDefault(emptyList())
      localState.update { it.copy(downloadedItems = items) }
    }
  }

  fun deleteSavedItem(item: DownloadedItem) {
    viewModelScope.launch {
      val deleted = runCatching { repository.deleteSavedItem(item) }.getOrDefault(false)
      if (deleted) {
        if (queueManager.state.value.completedBannerItem?.id == item.id) {
          queueManager.dismissCompletedBanner()
        }
        refreshSavedItems()
      } else {
        localState.update { it.copy(localErrorMessage = "Failed to delete ${item.fileName}") }
      }
    }
  }

  fun onUrlChanged(newValue: String) {
    localState.update {
      it.copy(
        urlInput = newValue,
        localErrorMessage = null,
        clipboardSuggestionUrl =
          if (it.clipboardSuggestionUrl == newValue) null else it.clipboardSuggestionUrl,
      )
    }
    queueManager.clearError()
  }

  fun onClipboardTextChecked(clipboardText: String?) {
    val candidate = UrlParser.extractUrl(clipboardText)
    val currentUrl = localState.value.urlInput.trim()
    if (
      candidate != null &&
        candidate != currentUrl &&
        candidate != dismissedClipboardUrl
    ) {
      localState.update { it.copy(clipboardSuggestionUrl = candidate) }
    }
  }

  fun acceptClipboardSuggestion(startImmediately: Boolean) {
    val suggested = localState.value.clipboardSuggestionUrl ?: return
    dismissedClipboardUrl = suggested
    localState.update {
      it.copy(urlInput = suggested, clipboardSuggestionUrl = null, localErrorMessage = null)
    }
    if (startImmediately) {
      startDownload()
    }
  }

  fun dismissClipboardSuggestion() {
    dismissedClipboardUrl = localState.value.clipboardSuggestionUrl
    localState.update { it.copy(clipboardSuggestionUrl = null) }
  }

  fun onSharedTextReceived(sharedText: String?) {
    val extracted = UrlParser.extractUrl(sharedText) ?: return
    localState.update {
      it.copy(
        urlInput = extracted,
        clipboardSuggestionUrl = null,
        localErrorMessage = null,
        localStatusMessage = "Link pasted from Share menu",
      )
    }
    if (localState.value.autoDownloadShared) {
      startDownload()
    }
  }

  fun onQualitySelected(quality: VideoQuality) {
    settings.setSelectedQuality(quality)
    localState.update { it.copy(selectedQuality = quality) }
  }

  fun onAudioFormatSelected(format: AudioFormat) {
    settings.setAudioFormat(format)
    localState.update { it.copy(selectedAudioFormat = format) }
  }

  fun onIncludeSubtitlesChanged(enabled: Boolean) {
    settings.setIncludeSubtitles(enabled)
    localState.update { it.copy(includeSubtitles = enabled) }
  }

  fun onAutoDownloadSharedChanged(enabled: Boolean) {
    settings.setAutoDownloadShared(enabled)
    localState.update { it.copy(autoDownloadShared = enabled) }
  }

  fun onUpdateChannelSelected(channel: EngineUpdateChannel) {
    settings.setUpdateChannel(channel)
    localState.update { it.copy(updateChannel = channel) }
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

    val url = UrlParser.normalizeUserUrl(local.urlInput)
    if (url == null) {
      localState.update {
        it.copy(localErrorMessage = "Please enter a valid URL (http:// or https://).")
      }
      return
    }

    enqueueDownloadRequest(
      DownloadRequestOptions(
        url = url,
        quality = local.selectedQuality,
        audioFormat = local.selectedAudioFormat,
        includeSubtitles = local.includeSubtitles,
      ),
      clearInputIfIdle = false,
      normalizedInputUrl = url,
    )
  }

  fun enqueueCustomDownload(options: DownloadRequestOptions) {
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
    enqueueDownloadRequest(options, clearInputIfIdle = true, normalizedInputUrl = null)
  }

  private fun enqueueDownloadRequest(
    options: DownloadRequestOptions,
    clearInputIfIdle: Boolean,
    normalizedInputUrl: String?,
  ) {
    val busyOrPaused = queueManager.state.value.isDownloading || queueManager.state.value.isPaused
    localState.update {
      it.copy(
        urlInput =
          when {
            clearInputIfIdle -> it.urlInput
            busyOrPaused -> ""
            normalizedInputUrl != null -> normalizedInputUrl
            else -> it.urlInput
          },
        localErrorMessage = null,
        localStatusMessage = null,
      )
    }
    queueManager.enqueue(options)
  }

  fun removeFromQueue(taskId: String) {
    queueManager.removeFromQueue(taskId)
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
      localState.update {
        it.copy(
          isClearingCache = false,
          localStatusMessage = if (ok) "yt-dlp cache cleared" else "Download cache cleared",
        )
      }
    }
  }
}

package com.example.videodownloader

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.videodownloader.data.AppPreferences
import com.example.videodownloader.data.YoutubeDlVideoRepository
import com.example.videodownloader.notifications.DownloadNotifier
import com.example.videodownloader.service.DownloadQueueManager
import com.example.videodownloader.service.DownloadService
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EngineInitState {
  data object Initializing : EngineInitState

  data object Ready : EngineInitState

  data class Error(val message: String) : EngineInitState
}

/** Initializes yt-dlp/FFmpeg, download queue, and periodic yt-dlp update checks. */
class VideoDownloaderApp : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
  val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

  lateinit var preferences: AppPreferences
    private set

  lateinit var repository: YoutubeDlVideoRepository
    private set

  lateinit var queueManager: DownloadQueueManager
    private set

  override fun onCreate() {
    super.onCreate()
    preferences = AppPreferences(this)
    repository = YoutubeDlVideoRepository(this)
    queueManager =
      DownloadQueueManager(
        repository = repository,
        engineInitState = initState,
        scope = appScope,
        onStartForegroundService = {
          ContextCompat.startForegroundService(
            this,
            Intent(this, DownloadService::class.java),
          )
        },
        onTaskCompleted = { item ->
          DownloadNotifier.showDownloadComplete(this, item)
        },
        onPausedStateCleared = {
          DownloadNotifier.cancelPausedNotification(this)
        },
      )

    appScope.launch {
      try {
        YoutubeDL.getInstance().init(this@VideoDownloaderApp)
        FFmpeg.getInstance().init(this@VideoDownloaderApp)
        _initState.value = EngineInitState.Ready
        autoCheckEngineUpdatesIfDue()
      } catch (e: Exception) {
        _initState.value = EngineInitState.Error(e.message ?: "Failed to initialize downloader")
      }
    }
  }

  private suspend fun autoCheckEngineUpdatesIfDue() {
    val now = System.currentTimeMillis()
    val lastCheck = preferences.getLastAutoUpdateCheckMs()
    if (now - lastCheck < AUTO_UPDATE_INTERVAL_MS) return

    preferences.setLastAutoUpdateCheckMs(now)
    runCatching { repository.updateEngine(preferences.getUpdateChannel()) }
  }

  private companion object {
    const val AUTO_UPDATE_INTERVAL_MS = 3L * 24L * 60L * 60L * 1000L
  }
}

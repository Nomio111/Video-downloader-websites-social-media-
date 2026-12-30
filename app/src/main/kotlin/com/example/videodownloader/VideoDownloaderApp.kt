package com.example.videodownloader

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.CookieManager
import androidx.core.content.ContextCompat
import com.example.videodownloader.data.AndroidChargingStatusMonitor
import com.example.videodownloader.data.AndroidNetworkConnectivityMonitor
import com.example.videodownloader.data.AppPreferences
import com.example.videodownloader.data.DownloadScheduleConfig
import com.example.videodownloader.data.FileDownloadQueueStore
import com.example.videodownloader.data.GitHubAppUpdateRepository
import com.example.videodownloader.data.NativeRuntimeRepair
import com.example.videodownloader.data.NetscapeCookieFormatter
import com.example.videodownloader.data.NetworkProxyHelper
import com.example.videodownloader.data.SpeedLimitParser
import com.example.videodownloader.data.YoutubeDlVideoRepository
import com.example.videodownloader.notifications.DownloadNotifier
import com.example.videodownloader.service.DownloadQueueManager
import com.example.videodownloader.service.DownloadService
import com.example.videodownloader.ui.main.AppLauncherIconHelper
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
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

  lateinit var appUpdateRepository: GitHubAppUpdateRepository
    private set

  lateinit var queueManager: DownloadQueueManager
    private set

  val currentVersionName: String by lazy { resolveInstalledVersionName() }

  private val initInProgress = AtomicBoolean(false)
  private val queuePersistExecutor = Executors.newSingleThreadExecutor()

  override fun onCreate() {
    super.onCreate()
    AppLauncherIconHelper.ensureAtLeastOneMainLauncherEnabled(this)
    preferences = AppPreferences(this)
    NetworkProxyHelper.proxyUrl = preferences.getProxyUrl()
    SpeedLimitParser.globalLimitBytesPerSecond =
      SpeedLimitParser.bytesPerSecond(preferences.getDownloadSpeedLimit())
    repository =
      YoutubeDlVideoRepository(
        appContext = this,
        settingsStore = preferences,
        browserCookieProvider = ::collectWebViewCookiesForUrl,
      )
    appUpdateRepository = GitHubAppUpdateRepository(this, currentVersionName)
    val queueStore =
      FileDownloadQueueStore(
        file = File(filesDir, "download_queue_state.json"),
        asyncExecutor = queuePersistExecutor,
      )
    val networkMonitor = AndroidNetworkConnectivityMonitor(this)
    val chargingMonitor = AndroidChargingStatusMonitor(this)
    val initialSchedule =
      DownloadScheduleConfig(
        enabled = preferences.isScheduleEnabled(),
        startHour = preferences.getScheduleStartHour(),
        endHour = preferences.getScheduleEndHour(),
        chargingOnly = preferences.isChargingOnlyEnabled(),
      )
    queueManager =
      DownloadQueueManager(
        repository = repository,
        engineInitState = initState,
        scope = appScope,
        onStartForegroundService = {
          val cur = queueManager.state.value
          val taskTitle =
            cur.activeTask?.options?.customTitle?.takeIf { it.isNotBlank() }
              ?: cur.queuedTasks.firstOrNull()?.options?.customTitle?.takeIf { it.isNotBlank() }
          DownloadNotifier.updateProgressNotification(
            context = this,
            percent = cur.progressPercent,
            etaSeconds = cur.etaSeconds,
            queuedCount = cur.queuedTasks.size,
            statusLine = cur.statusMessage,
            taskTitle = taskTitle,
          )
          runCatching {
            ContextCompat.startForegroundService(
              this,
              Intent(this, DownloadService::class.java),
            )
          }
        },
        onTaskCompleted = { item ->
          DownloadNotifier.showDownloadComplete(this, item)
        },
        onPausedStateCleared = {
          DownloadNotifier.cancelPausedNotification(this)
        },
        onPausedStateShown = { paused, queuedCount ->
          DownloadNotifier.showPausedNotification(this, paused, queuedCount)
        },
        queueStore = queueStore,
        networkMonitor = networkMonitor,
        initialWifiOnly = preferences.isWifiOnlyDownloadsEnabled(),
        chargingMonitor = chargingMonitor,
        initialSchedule = initialSchedule,
        onTaskCompletedWithOptions = { _, options ->
          runCatching { preferences.recordDownloadedUrls(options.url, options.pageUrl) }
        },
      )

    val restoredState = queueManager.state.value
    restoredState.pausedTask?.let { paused ->
      DownloadNotifier.showPausedNotification(this, paused, restoredState.queuedTasks.size)
    }
    val retainedIds =
      buildSet {
        restoredState.pausedTask?.let { add(it.task.id) }
        restoredState.queuedTasks.forEach { add(it.id) }
      }

    appScope.launch {
      var lastFallbackNotifyMs = 0L
      var fallbackShowing = false
      queueManager.state.collect { state ->
        val active = state.activeTask
        if (active != null && !DownloadService.isForegroundActive) {
          val now = System.currentTimeMillis()
          if (!fallbackShowing || now - lastFallbackNotifyMs >= 500L) {
            lastFallbackNotifyMs = now
            fallbackShowing = true
            val title =
              active.options.customTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: runCatching { android.net.Uri.parse(active.options.url).host?.removePrefix("www.") }.getOrNull()
            DownloadNotifier.updateProgressNotification(
              context = this@VideoDownloaderApp,
              percent = state.progressPercent,
              etaSeconds = state.etaSeconds,
              queuedCount = state.queuedTasks.size,
              statusLine = state.statusMessage,
              taskTitle = title,
            )
          }
        } else if (active == null && (state.queuedTasks.isEmpty() || state.pausedTask != null) && fallbackShowing) {
          fallbackShowing = false
          DownloadNotifier.cancelProgressNotification(this@VideoDownloaderApp)
        }
      }
    }

    appScope.launch {
      repository.pruneOrphanedPartialJobs(retainedIds)
    }
    initializeEngine(checkUpdates = true)
  }

  fun retryEngineInit() {
    if (_initState.value is EngineInitState.Ready) return
    initializeEngine(checkUpdates = true)
  }

  private fun initializeEngine(checkUpdates: Boolean) {
    if (!initInProgress.compareAndSet(false, true)) return
    _initState.value = EngineInitState.Initializing
    appScope.launch {
      try {
        NativeRuntimeRepair.prepareBeforeInit(this@VideoDownloaderApp)
        YoutubeDL.getInstance().init(this@VideoDownloaderApp)
        FFmpeg.getInstance().init(this@VideoDownloaderApp)
        NativeRuntimeRepair.verifyAndRepairAfterInit(this@VideoDownloaderApp)
        if (checkUpdates && queueManager.state.value.activeTask == null) {
          autoCheckEngineUpdatesIfDue()
        }
        _initState.value = EngineInitState.Ready
      } catch (e: Exception) {
        _initState.value = EngineInitState.Error(e.message ?: "Failed to initialize downloader")
      } finally {
        initInProgress.set(false)
      }
    }
  }

  private suspend fun autoCheckEngineUpdatesIfDue() {
    val now = System.currentTimeMillis()
    val lastCheck = preferences.getLastAutoUpdateCheckMs()
    val currentVersion = repository.getEngineVersion().orEmpty().trim()
    val needsImmediateRefresh = currentVersion.isEmpty()
    if (!needsImmediateRefresh && now - lastCheck < AUTO_UPDATE_INTERVAL_MS) return

    val updated = runCatching { repository.updateEngine(preferences.getUpdateChannel()) }.isSuccess
    if (updated) {
      preferences.setLastAutoUpdateCheckMs(now)
    }
  }

  private fun collectWebViewCookiesForUrl(targetUrl: String): Map<String, String> {
    val manager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return emptyMap()
    val result = linkedMapOf<String, String>()
    for (lookupUrl in NetscapeCookieFormatter.cookieLookupUrls(targetUrl)) {
      val raw = runCatching { manager.getCookie(lookupUrl) }.getOrNull()?.trim()
      if (!raw.isNullOrBlank()) {
        result[lookupUrl] = raw
      }
    }
    return result
  }

  private fun resolveInstalledVersionName(): String =
    runCatching {
      val info =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
          @Suppress("DEPRECATION")
          packageManager.getPackageInfo(packageName, 0)
        }
      info.versionName?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "1.0"

  private companion object {
    const val AUTO_UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L
  }
}

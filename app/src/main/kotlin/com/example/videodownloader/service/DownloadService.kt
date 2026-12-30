package com.example.videodownloader.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.notifications.DownloadNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps video downloads alive in the background with live progress, pause, and cancel notifications. */
class DownloadService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var observerJob: Job? = null
  private var lastNotificationUpdateMs = 0L

  private var clearedPausedNotification = false
  private var lastNotifiedStatusCategory: String? = null
  private var lastNotifiedTaskId: String? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val app = application as VideoDownloaderApp
    if (intent?.action == ACTION_CANCEL_ALL) {
      app.queueManager.cancelAll()
      DownloadNotifier.cancelPausedNotification(this)
      stopForegroundAndSelf()
      return START_NOT_STICKY
    }

    val current = app.queueManager.state.value
    val initialTitle = resolveTaskTitle(current.activeTask)
    val initialNotification =
      DownloadNotifier.buildProgressNotification(
        context = this,
        percent = current.progressPercent,
        etaSeconds = current.etaSeconds,
        queuedCount = current.queuedTasks.size,
        statusLine = current.statusMessage,
        taskTitle = initialTitle,
      )
    val foregroundType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      } else {
        0
      }
    val startedForeground =
      runCatching {
        ServiceCompat.startForeground(
          this,
          DownloadNotifier.PROGRESS_NOTIFICATION_ID,
          initialNotification,
          foregroundType,
        )
      }.isSuccess

    if (!startedForeground) {
      isForegroundActive = false
      if (current.activeTask != null || current.queuedTasks.isNotEmpty()) {
        DownloadNotifier.updateProgressNotification(
          context = this,
          percent = current.progressPercent,
          etaSeconds = current.etaSeconds,
          queuedCount = current.queuedTasks.size,
          statusLine = current.statusMessage,
          taskTitle = initialTitle,
        )
      }
      stopSelf()
      return START_NOT_STICKY
    }
    isForegroundActive = true

    when (intent?.action) {
      ACTION_PAUSE -> {
        app.queueManager.pauseActive()
      }
      ACTION_RESUME -> {
        DownloadNotifier.cancelPausedNotification(this)
        clearedPausedNotification = true
        app.queueManager.resumePaused()
      }
      else -> {
        DownloadNotifier.cancelPausedNotification(this)
        clearedPausedNotification = true
      }
    }

    observeQueue(app)
    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    val app = application as? VideoDownloaderApp
    if (app != null) {
      app.queueManager.pauseActive()
      val paused = app.queueManager.state.value.pausedTask
      if (paused != null) {
        DownloadNotifier.showPausedNotification(
          context = this,
          pausedTask = paused,
          queuedCount = app.queueManager.state.value.queuedTasks.size,
        )
      }
    }
    stopForegroundAndSelf()
  }

  private fun observeQueue(app: VideoDownloaderApp) {
    if (observerJob?.isActive == true) return
    observerJob =
      serviceScope.launch {
        app.queueManager.state.collect { state ->
          val paused = state.pausedTask
          when {
            state.activeTask == null && paused != null -> {
              clearedPausedNotification = false
              DownloadNotifier.showPausedNotification(
                context = this@DownloadService,
                pausedTask = paused,
                queuedCount = state.queuedTasks.size,
              )
              stopForegroundAndSelf()
            }
            state.activeTask == null && state.queuedTasks.isEmpty() -> {
              DownloadNotifier.cancelPausedNotification(this@DownloadService)
              clearedPausedNotification = true
              stopForegroundAndSelf()
            }
            state.activeTask != null -> {
              if (!clearedPausedNotification) {
                DownloadNotifier.cancelPausedNotification(this@DownloadService)
                clearedPausedNotification = true
              }
              val now = System.currentTimeMillis()
              val category = statusCategory(state.statusMessage)
              val categoryChanged = category != lastNotifiedStatusCategory
              val taskChanged = state.activeTask.id != lastNotifiedTaskId
              if (taskChanged || categoryChanged || now - lastNotificationUpdateMs >= 350L) {
                lastNotificationUpdateMs = now
                lastNotifiedStatusCategory = category
                lastNotifiedTaskId = state.activeTask.id
                DownloadNotifier.updateProgressNotification(
                  context = this@DownloadService,
                  percent = state.progressPercent,
                  etaSeconds = state.etaSeconds,
                  queuedCount = state.queuedTasks.size,
                  statusLine = state.statusMessage,
                  taskTitle = resolveTaskTitle(state.activeTask),
                )
              }
            }
          }
        }
      }
  }

  private fun resolveTaskTitle(task: QueuedDownloadTask?): String? {
    val opts = task?.options ?: return null
    val custom = opts.customTitle?.trim()?.takeIf { it.isNotEmpty() }
    if (custom != null) return custom
    return runCatching {
      val host = android.net.Uri.parse(opts.url).host?.removePrefix("www.")
      host?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: opts.url
  }

  private fun statusCategory(statusMessage: String?): String {
    val msg = statusMessage?.lowercase().orEmpty()
    return when {
      msg.contains("retry") -> "retry"
      msg.contains("gif") -> "gif"
      msg.contains("prepar") -> "preparing"
      msg.contains("resum") -> "resuming"
      else -> "progress"
    }
  }

  private fun stopForegroundAndSelf() {
    isForegroundActive = false
    runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
    stopSelf()
  }

  override fun onDestroy() {
    isForegroundActive = false
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    @Volatile var isForegroundActive: Boolean = false
    const val ACTION_PAUSE = "com.example.videodownloader.action.PAUSE"
    const val ACTION_RESUME = "com.example.videodownloader.action.RESUME"
    const val ACTION_CANCEL_ALL = "com.example.videodownloader.action.CANCEL_ALL"
  }
}

/** Handles cancel actions from stopped-service paused notifications on Android 8+. */
class DownloadActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != DownloadService.ACTION_CANCEL_ALL) return
    val app = context.applicationContext as? VideoDownloaderApp ?: return
    app.queueManager.cancelAll()
    DownloadNotifier.cancelPausedNotification(context)
    DownloadNotifier.cancelProgressNotification(context)
  }
}

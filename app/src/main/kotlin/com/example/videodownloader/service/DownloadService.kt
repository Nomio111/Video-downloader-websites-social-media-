package com.example.videodownloader.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.videodownloader.VideoDownloaderApp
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

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val app = application as VideoDownloaderApp
    val current = app.queueManager.state.value
    val initialNotification =
      DownloadNotifier.buildProgressNotification(
        context = this,
        percent = current.progressPercent,
        etaSeconds = current.etaSeconds,
        queuedCount = current.queuedTasks.size,
        statusLine = current.statusMessage,
      )
    val foregroundType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      } else {
        0
      }
    ServiceCompat.startForeground(
      this,
      DownloadNotifier.PROGRESS_NOTIFICATION_ID,
      initialNotification,
      foregroundType,
    )

    when (intent?.action) {
      ACTION_CANCEL_ALL -> {
        app.queueManager.cancelAll()
        DownloadNotifier.cancelPausedNotification(this)
        stopForegroundAndSelf()
        return START_NOT_STICKY
      }
      ACTION_PAUSE -> {
        app.queueManager.pauseActive()
      }
      ACTION_RESUME -> {
        DownloadNotifier.cancelPausedNotification(this)
        app.queueManager.resumePaused()
      }
      else -> {
        DownloadNotifier.cancelPausedNotification(this)
      }
    }

    observeQueue(app)
    return START_NOT_STICKY
  }

  private fun observeQueue(app: VideoDownloaderApp) {
    if (observerJob?.isActive == true) return
    observerJob =
      serviceScope.launch {
        app.queueManager.state.collect { state ->
          val paused = state.pausedTask
          when {
            state.activeTask == null && paused != null -> {
              DownloadNotifier.showPausedNotification(
                context = this@DownloadService,
                pausedTask = paused,
                queuedCount = state.queuedTasks.size,
              )
              stopForegroundAndSelf()
            }
            state.activeTask == null && state.queuedTasks.isEmpty() -> {
              DownloadNotifier.cancelPausedNotification(this@DownloadService)
              stopForegroundAndSelf()
            }
            state.activeTask != null -> {
              DownloadNotifier.cancelPausedNotification(this@DownloadService)
              val now = System.currentTimeMillis()
              if (now - lastNotificationUpdateMs >= 350L) {
                lastNotificationUpdateMs = now
                DownloadNotifier.updateProgressNotification(
                  context = this@DownloadService,
                  percent = state.progressPercent,
                  etaSeconds = state.etaSeconds,
                  queuedCount = state.queuedTasks.size,
                  statusLine = state.statusMessage,
                )
              }
            }
          }
        }
      }
  }

  private fun stopForegroundAndSelf() {
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val ACTION_PAUSE = "com.example.videodownloader.action.PAUSE"
    const val ACTION_RESUME = "com.example.videodownloader.action.RESUME"
    const val ACTION_CANCEL_ALL = "com.example.videodownloader.action.CANCEL_ALL"
  }
}

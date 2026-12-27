package com.example.videodownloader.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.createLocalizedContext
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.service.DownloadService

/** Manages ongoing download progress, paused status, and completion notifications. */
object DownloadNotifier {
  const val PROGRESS_NOTIFICATION_ID = 1001
  const val PAUSED_NOTIFICATION_ID = 1002
  private const val PROGRESS_CHANNEL_ID = "video_downloads_progress"
  private const val COMPLETE_CHANNEL_ID = "video_downloads"

  private fun localizedContext(context: Context): Context {
    val app = context.applicationContext as? VideoDownloaderApp ?: return context
    return createLocalizedContext(context, app.preferences.getAppLanguage())
  }

  fun buildProgressNotification(
    context: Context,
    percent: Float,
    etaSeconds: Long,
    queuedCount: Int,
    statusLine: String?,
    taskTitle: String? = null,
  ): Notification {
    val lctx = localizedContext(context)
    ensureChannels(lctx)

    val openAppIntent = buildOpenAppIntent(context)
    val pauseIntent = buildServiceActionIntent(context, requestCode = 2, action = DownloadService.ACTION_PAUSE)
    val cancelIntent = buildServiceActionIntent(context, requestCode = 1, action = DownloadService.ACTION_CANCEL_ALL)

    val progressInt = percent.toInt().coerceIn(0, 100)
    val indeterminate = progressInt <= 0
    val formattedEta = formatEta(etaSeconds)
    val etaSuffix =
      if (formattedEta.isNotEmpty()) lctx.getString(R.string.notif_download_eta_suffix, formattedEta) else ""
    val cleanTaskTitle = taskTitle?.trim()?.takeIf { it.isNotEmpty() }
    val statusText = statusLine?.trim()?.takeIf { it.isNotEmpty() } ?: lctx.getString(R.string.notif_download_preparing)

    val title =
      if (indeterminate) {
        cleanTaskTitle ?: lctx.getString(R.string.notif_download_title_preparing)
      } else {
        "${lctx.getString(R.string.notif_download_title_active, progressInt)}$etaSuffix"
      }
    val body =
      when {
        !indeterminate && cleanTaskTitle != null -> "$cleanTaskTitle • $statusText"
        else -> statusText
      }

    val builder =
      NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_download)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setProgress(100, progressInt, indeterminate)
        .setContentIntent(openAppIntent)
        .addAction(0, lctx.getString(R.string.notif_action_pause), pauseIntent)
        .addAction(0, lctx.getString(R.string.notif_action_cancel), cancelIntent)

    if (queuedCount > 0) {
      builder.setSubText(lctx.getString(R.string.notif_download_queue_sub, queuedCount))
    }
    return builder.build()
  }

  fun updateProgressNotification(
    context: Context,
    percent: Float,
    etaSeconds: Long,
    queuedCount: Int,
    statusLine: String?,
    taskTitle: String? = null,
  ) {
    if (!hasNotificationPermission(context)) return
    val notification =
      buildProgressNotification(
        context = context,
        percent = percent,
        etaSeconds = etaSeconds,
        queuedCount = queuedCount,
        statusLine = statusLine,
        taskTitle = taskTitle,
      )
    runCatching {
      NotificationManagerCompat.from(context).notify(PROGRESS_NOTIFICATION_ID, notification)
    }
  }

  fun showPausedNotification(
    context: Context,
    pausedTask: PausedDownloadTask,
    queuedCount: Int,
  ) {
    if (!hasNotificationPermission(context)) return
    val lctx = localizedContext(context)
    ensureChannels(lctx)

    val openAppIntent = buildOpenAppIntent(context)
    val resumeIntent = buildServiceActionIntent(context, requestCode = 3, action = DownloadService.ACTION_RESUME)
    val cancelIntent = buildServiceActionIntent(context, requestCode = 4, action = DownloadService.ACTION_CANCEL_ALL)

    val progressInt = pausedTask.progressPercent.toInt().coerceIn(0, 100)
    val title =
      when {
        pausedTask.waitingForWifi -> lctx.getString(R.string.notif_download_wait_wifi, progressInt)
        pausedTask.waitingForNetwork -> lctx.getString(R.string.notif_download_wait_net, progressInt)
        else -> lctx.getString(R.string.notif_download_paused, progressInt)
      }
    val body = pausedTask.task.options.customTitle?.takeIf { it.isNotBlank() } ?: pausedTask.task.options.url

    val builder =
      NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_download)
        .setContentTitle(title)
        .setContentText(body)
        .setOngoing(false)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setProgress(100, progressInt, false)
        .setContentIntent(openAppIntent)
        .addAction(0, lctx.getString(R.string.notif_action_resume), resumeIntent)
        .addAction(0, lctx.getString(R.string.notif_action_cancel), cancelIntent)

    if (queuedCount > 0) {
      builder.setSubText(lctx.getString(R.string.notif_download_queue_sub, queuedCount))
    }

    runCatching {
      NotificationManagerCompat.from(context).notify(PAUSED_NOTIFICATION_ID, builder.build())
    }
  }

  fun cancelPausedNotification(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(PAUSED_NOTIFICATION_ID)
    }
  }

  fun showDownloadComplete(context: Context, item: DownloadedItem) {
    if (!hasNotificationPermission(context)) return
    val lctx = localizedContext(context)
    ensureChannels(lctx)

    val viewIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(item.contentUri), item.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val notifId = 2_000 + ((item.id.hashCode() and 0x7FFF_FFFF) % 100_000)
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notifId,
        viewIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val sizeLabel = formatFileSize(item.sizeBytes)
    val detail = "${item.fileName} ($sizeLabel) • ${item.savedLocation}"

    val notification =
      NotificationCompat.Builder(context, COMPLETE_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_download)
        .setContentTitle(lctx.getString(R.string.notif_download_complete))
        .setContentText(detail)
        .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(pendingIntent)
        .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(notifId, notification)
    }
  }

  private fun buildOpenAppIntent(context: Context): PendingIntent =
    PendingIntent.getActivity(
      context,
      0,
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  private fun buildServiceActionIntent(
    context: Context,
    requestCode: Int,
    action: String,
  ): PendingIntent {
    val intent = Intent(context, DownloadService::class.java).apply { this.action = action }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      PendingIntent.getForegroundService(context, requestCode, intent, flags)
    } else {
      PendingIntent.getService(context, requestCode, intent, flags)
    }
  }

  private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED
  }

  private fun ensureChannels(lctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = lctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return

    val progressChannel =
      NotificationChannel(
        PROGRESS_CHANNEL_ID,
        lctx.getString(R.string.notif_download_channel_progress),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = lctx.getString(R.string.notif_download_channel_progress_desc)
        setSound(null, null)
        setShowBadge(false)
      }
    manager.createNotificationChannel(progressChannel)

    val completeChannel =
      NotificationChannel(
        COMPLETE_CHANNEL_ID,
        lctx.getString(R.string.notif_download_channel_complete),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = lctx.getString(R.string.notif_download_channel_complete_desc)
      }
    manager.createNotificationChannel(completeChannel)
  }
}

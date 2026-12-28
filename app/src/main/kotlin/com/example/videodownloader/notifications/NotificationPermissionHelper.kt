package com.example.videodownloader.notifications

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class NotificationPermissionStatus {
  ENABLED,
  PROGRESS_CHANNEL_DISABLED,
  DISABLED,
}

/** Checks notification/channel state, stores one-time banner flag, and opens system settings. */
object NotificationPermissionHelper {
  private const val PREFS_NAME = "notification_hints"
  private const val KEY_BANNER_SHOWN_ONCE = "notif_banner_shown_once"
  const val PROGRESS_CHANNEL_ID = "video_downloads_progress_v2"

  fun checkStatus(context: Context): NotificationPermissionStatus {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return NotificationPermissionStatus.DISABLED
    }
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
      return NotificationPermissionStatus.DISABLED
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      val channel = manager?.getNotificationChannel(PROGRESS_CHANNEL_ID)
      if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
        return NotificationPermissionStatus.PROGRESS_CHANNEL_DISABLED
      }
    }
    return NotificationPermissionStatus.ENABLED
  }

  fun hasShownOneTimeBanner(context: Context): Boolean =
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_BANNER_SHOWN_ONCE, false)

  fun markOneTimeBannerShown(context: Context) {
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_BANNER_SHOWN_ONCE, true)
      .apply()
  }

  fun openNotificationSettings(context: Context, status: NotificationPermissionStatus) {
    val intent =
      when {
        status == NotificationPermissionStatus.PROGRESS_CHANNEL_DISABLED &&
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
          Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, PROGRESS_CHANNEL_ID)
          }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
          Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
          }
        else ->
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
          }
      }.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }

    runCatching { context.startActivity(intent) }
      .onFailure {
        runCatching {
          context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
          )
        }
      }
  }
}

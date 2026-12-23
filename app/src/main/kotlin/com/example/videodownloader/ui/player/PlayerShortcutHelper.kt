package com.example.videodownloader.ui.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.StandalonePlayerActivity

enum class PinPlayerShortcutResult {
  REQUESTED,
  UNSUPPORTED,
  FAILED,
}

/**
 * Handles standalone Video Player shortcuts:
 * 1. Pinned Home Screen shortcut (`ShortcutManagerCompat.requestPinShortcut`)
 * 2. Dynamic App Shortcut on long-press of the main app icon (`pushDynamicShortcut`)
 * 3. Separate launcher icon in the app drawer via `<activity-alias>` `.VideoPlayerLauncherAlias`
 */
object PlayerShortcutHelper {
  const val ACTION_OPEN_PLAYER = "com.example.videodownloader.ACTION_OPEN_PLAYER"
  const val PLAYER_SHORTCUT_ID = "video_player_standalone"
  const val PLAYER_LAUNCHER_ALIAS_CLASS = "com.example.videodownloader.VideoPlayerLauncherAlias"
  const val PLAYER_ACTIVITY_CLASS = "com.example.videodownloader.StandalonePlayerActivity"
  private const val ALIAS_SUFFIX = ".VideoPlayerLauncherAlias"
  private const val PLAYER_ACTIVITY_SUFFIX = ".StandalonePlayerActivity"

  fun isPlayerShortcutIntent(intent: Intent?): Boolean =
    isPlayerShortcutIntent(
      action = intent?.action,
      componentClassName = intent?.component?.className,
    )

  fun isPlayerShortcutIntent(action: String?, componentClassName: String?): Boolean {
    if (action == ACTION_OPEN_PLAYER) return true
    if (componentClassName == PLAYER_LAUNCHER_ALIAS_CLASS) return true
    if (componentClassName == PLAYER_ACTIVITY_CLASS) return true
    if (componentClassName?.endsWith(ALIAS_SUFFIX) == true) return true
    if (componentClassName?.endsWith(PLAYER_ACTIVITY_SUFFIX) == true) return true
    return false
  }

  /**
   * True when an incoming intent explicitly launches the main Downloader launcher entry
   * (so a running Activity previously opened in standalone player mode returns to the Downloader).
   */
  fun isMainDownloaderLaunchIntent(intent: Intent?): Boolean =
    isMainDownloaderLaunchIntent(
      action = intent?.action,
      componentClassName = intent?.component?.className,
    )

  fun isMainDownloaderLaunchIntent(action: String?, componentClassName: String?): Boolean {
    if (isPlayerShortcutIntent(action, componentClassName)) return false
    return action == Intent.ACTION_MAIN
  }

  fun createOpenPlayerIntent(context: Context): Intent =
    Intent(context, StandalonePlayerActivity::class.java).apply {
      action = ACTION_OPEN_PLAYER
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

  fun buildPlayerShortcutInfo(context: Context): ShortcutInfoCompat =
    ShortcutInfoCompat.Builder(context, PLAYER_SHORTCUT_ID)
      .setShortLabel(context.getString(R.string.player_shortcut_label))
      .setLongLabel(context.getString(R.string.player_shortcut_long_label))
      .setIcon(IconCompat.createWithResource(context, R.drawable.ic_player_shortcut))
      .setIntent(createOpenPlayerIntent(context))
      .build()

  fun syncDynamicPlayerShortcut(context: Context) {
    runCatching {
      ShortcutManagerCompat.pushDynamicShortcut(context, buildPlayerShortcutInfo(context))
    }
  }

  fun requestPinPlayerShortcut(context: Context): PinPlayerShortcutResult {
    syncDynamicPlayerShortcut(context)
    return runCatching {
      if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        return PinPlayerShortcutResult.UNSUPPORTED
      }
      val ok =
        ShortcutManagerCompat.requestPinShortcut(
          context,
          buildPlayerShortcutInfo(context),
          null,
        )
      if (ok) PinPlayerShortcutResult.REQUESTED else PinPlayerShortcutResult.FAILED
    }.getOrElse { PinPlayerShortcutResult.FAILED }
  }

  @StringRes
  fun pinShortcutMessageRes(result: PinPlayerShortcutResult): Int =
    when (result) {
      PinPlayerShortcutResult.REQUESTED -> R.string.player_shortcut_pin_requested
      PinPlayerShortcutResult.UNSUPPORTED -> R.string.player_shortcut_pin_unsupported
      PinPlayerShortcutResult.FAILED -> R.string.player_shortcut_pin_failed
    }

  fun requestPinPlayerShortcutWithToast(context: Context): PinPlayerShortcutResult {
    val result = requestPinPlayerShortcut(context)
    Toast.makeText(context, context.getString(pinShortcutMessageRes(result)), Toast.LENGTH_LONG).show()
    return result
  }

  private fun playerLauncherComponent(context: Context): ComponentName =
    ComponentName(context.packageName, "${context.packageName}$ALIAS_SUFFIX")

  fun isPlayerLauncherAliasEnabled(context: Context): Boolean =
    runCatching {
      val state = context.packageManager.getComponentEnabledSetting(playerLauncherComponent(context))
      state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

  fun setPlayerLauncherAliasEnabled(context: Context, enabled: Boolean): Boolean =
    runCatching {
      val targetState =
        if (enabled) {
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
      context.packageManager.setComponentEnabledSetting(
        playerLauncherComponent(context),
        targetState,
        PackageManager.DONT_KILL_APP,
      )
      syncDynamicPlayerShortcut(context)
      true
    }.getOrDefault(false)
}

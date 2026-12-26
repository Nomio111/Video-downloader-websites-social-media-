package com.example.videodownloader.ui.books

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.videodownloader.R
import com.example.videodownloader.StandaloneBookReaderActivity

enum class PinReaderShortcutResult {
  REQUESTED,
  UNSUPPORTED,
  FAILED,
}

/**
 * Handles standalone Book Reader shortcuts (mirroring [com.example.videodownloader.ui.player.PlayerShortcutHelper]):
 * 1. Pinned Home Screen shortcut (`ShortcutManagerCompat.requestPinShortcut`)
 * 2. Dynamic App Shortcut on long-press of the main app icon (`pushDynamicShortcut`)
 * 3. Separate launcher icon in the app drawer via `<activity-alias>` `.BookReaderLauncherAlias`
 */
object BookReaderShortcutHelper {
  const val ACTION_OPEN_BOOK_READER = "com.example.videodownloader.ACTION_OPEN_BOOK_READER"
  const val EXTRA_OPENED_FROM_APP = "opened_from_app"
  const val READER_SHORTCUT_ID = "book_reader_standalone"
  const val READER_LAUNCHER_ALIAS_CLASS = "com.example.videodownloader.BookReaderLauncherAlias"
  const val READER_ACTIVITY_CLASS = "com.example.videodownloader.StandaloneBookReaderActivity"
  private const val ALIAS_SUFFIX = ".BookReaderLauncherAlias"
  private const val READER_ACTIVITY_SUFFIX = ".StandaloneBookReaderActivity"

  fun isReaderShortcutIntent(intent: Intent?): Boolean =
    isReaderShortcutIntent(
      action = intent?.action,
      componentClassName = intent?.component?.className,
    )

  fun isReaderShortcutIntent(action: String?, componentClassName: String?): Boolean {
    if (action == ACTION_OPEN_BOOK_READER) return true
    if (componentClassName == READER_LAUNCHER_ALIAS_CLASS) return true
    if (componentClassName == READER_ACTIVITY_CLASS) return true
    if (componentClassName?.endsWith(ALIAS_SUFFIX) == true) return true
    if (componentClassName?.endsWith(READER_ACTIVITY_SUFFIX) == true) return true
    return false
  }

  fun createOpenReaderIntent(context: Context, fromApp: Boolean = false): Intent =
    Intent(context, StandaloneBookReaderActivity::class.java).apply {
      action = ACTION_OPEN_BOOK_READER
      if (fromApp) {
        putExtra(EXTRA_OPENED_FROM_APP, true)
      }
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

  fun buildReaderShortcutInfo(context: Context): ShortcutInfoCompat =
    ShortcutInfoCompat.Builder(context, READER_SHORTCUT_ID)
      .setShortLabel(context.getString(R.string.reader_shortcut_label))
      .setLongLabel(context.getString(R.string.reader_shortcut_long_label))
      .setIcon(IconCompat.createWithResource(context, R.drawable.ic_book_reader_shortcut))
      .setIntent(createOpenReaderIntent(context, fromApp = false))
      .build()

  fun syncDynamicReaderShortcut(context: Context) {
    runCatching {
      ShortcutManagerCompat.pushDynamicShortcut(context, buildReaderShortcutInfo(context))
    }
  }

  fun requestPinReaderShortcut(context: Context): PinReaderShortcutResult {
    syncDynamicReaderShortcut(context)
    return runCatching {
      if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        return PinReaderShortcutResult.UNSUPPORTED
      }
      val ok =
        ShortcutManagerCompat.requestPinShortcut(
          context,
          buildReaderShortcutInfo(context),
          null,
        )
      if (ok) PinReaderShortcutResult.REQUESTED else PinReaderShortcutResult.FAILED
    }.getOrElse { PinReaderShortcutResult.FAILED }
  }

  @StringRes
  fun pinShortcutMessageRes(result: PinReaderShortcutResult): Int =
    when (result) {
      PinReaderShortcutResult.REQUESTED -> R.string.reader_shortcut_pin_requested
      PinReaderShortcutResult.UNSUPPORTED -> R.string.reader_shortcut_pin_unsupported
      PinReaderShortcutResult.FAILED -> R.string.reader_shortcut_pin_failed
    }

  fun requestPinReaderShortcutWithToast(context: Context): PinReaderShortcutResult {
    val result = requestPinReaderShortcut(context)
    Toast.makeText(context, context.getString(pinShortcutMessageRes(result)), Toast.LENGTH_LONG).show()
    return result
  }

  private fun readerLauncherComponent(context: Context): ComponentName =
    ComponentName(context.packageName, READER_LAUNCHER_ALIAS_CLASS)

  fun isReaderLauncherAliasEnabled(context: Context): Boolean =
    runCatching {
      val state = context.packageManager.getComponentEnabledSetting(readerLauncherComponent(context))
      state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

  fun setReaderLauncherAliasEnabled(context: Context, enabled: Boolean): Boolean =
    runCatching {
      val targetState =
        if (enabled) {
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
      context.packageManager.setComponentEnabledSetting(
        readerLauncherComponent(context),
        targetState,
        PackageManager.DONT_KILL_APP,
      )
      syncDynamicReaderShortcut(context)
      true
    }.getOrDefault(false)
}

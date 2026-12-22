package com.example.videodownloader.ui.main

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import com.example.videodownloader.R

enum class AppLauncherIconStyle(
  val aliasClassName: String,
  @param:StringRes val labelRes: Int,
) {
  CHIBI(
    aliasClassName = "com.example.videodownloader.MainLauncherChibiAlias",
    labelRes = R.string.settings_app_icon_chibi,
  ),
  CLASSIC(
    aliasClassName = "com.example.videodownloader.MainLauncherClassicAlias",
    labelRes = R.string.settings_app_icon_classic,
  ),
}

/**
 * Switches between the default chibi anime girl launcher icon (`.MainLauncherChibiAlias`)
 * and the original minimalist downloader icon (`.MainLauncherClassicAlias`).
 */
object AppLauncherIconHelper {
  fun getCurrentStyle(context: Context): AppLauncherIconStyle =
    runCatching {
      val pm = context.packageManager
      val classicComponent = ComponentName(context.packageName, AppLauncherIconStyle.CLASSIC.aliasClassName)
      val state = pm.getComponentEnabledSetting(classicComponent)
      if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        AppLauncherIconStyle.CLASSIC
      } else {
        AppLauncherIconStyle.CHIBI
      }
    }.getOrDefault(AppLauncherIconStyle.CHIBI)

  fun setStyle(context: Context, target: AppLauncherIconStyle): Boolean =
    runCatching {
      val pm = context.packageManager
      val targetComponent = ComponentName(context.packageName, target.aliasClassName)
      // Enable the target alias first so there is never a gap with zero launcher entries.
      pm.setComponentEnabledSetting(
        targetComponent,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
      AppLauncherIconStyle.entries
        .filter { it != target }
        .forEach { other ->
          val otherComponent = ComponentName(context.packageName, other.aliasClassName)
          pm.setComponentEnabledSetting(
            otherComponent,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
          )
        }
      true
    }.getOrDefault(false)
}

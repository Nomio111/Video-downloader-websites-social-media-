package com.example.videodownloader.ui.main

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import com.example.videodownloader.R

enum class AppLauncherIconStyle(
  val aliasSuffix: String,
  @param:StringRes val labelRes: Int,
) {
  CHIBI(
    aliasSuffix = ".MainLauncherChibiAlias",
    labelRes = R.string.settings_app_icon_chibi,
  ),
  CLASSIC(
    aliasSuffix = ".MainLauncherClassicAlias",
    labelRes = R.string.settings_app_icon_classic,
  );

  val aliasClassName: String
    get() = "com.example.videodownloader$aliasSuffix"

  fun componentClassName(packageName: String): String = "$packageName$aliasSuffix"

  fun componentName(packageName: String): ComponentName =
    ComponentName(packageName, componentClassName(packageName))
}

/**
 * Switches between the default chibi anime girl launcher icon (`.MainLauncherChibiAlias`)
 * and the original minimalist downloader icon (`.MainLauncherClassicAlias`).
 *
 * Uses atomic [PackageManager.setComponentEnabledSettings] on Android 13+ (API 33+) so launchers
 * receive a single cohesive package update instead of racing enable/disable broadcasts that can
 * cause OEM launchers to drop the app icon from the app drawer.
 */
object AppLauncherIconHelper {
  fun getCurrentStyle(context: Context): AppLauncherIconStyle =
    runCatching {
      val pm = context.packageManager
      val pkg = context.packageName
      val classicState = pm.getComponentEnabledSetting(AppLauncherIconStyle.CLASSIC.componentName(pkg))
      if (classicState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        AppLauncherIconStyle.CLASSIC
      } else {
        AppLauncherIconStyle.CHIBI
      }
    }.getOrDefault(AppLauncherIconStyle.CHIBI)

  fun setStyle(context: Context, target: AppLauncherIconStyle): Boolean {
    val pm = context.packageManager
    val pkg = context.packageName
    return runCatching {
      applyAliasStates(pm, pkg, target)
      // Safety net: verify at least one main launcher alias resolves in PackageManager.
      if (!hasAnyMainLauncherEntry(pm, pkg)) {
        applyAliasStates(pm, pkg, AppLauncherIconStyle.CHIBI)
        return@runCatching false
      }
      true
    }.getOrElse {
      runCatching {
        pm.setComponentEnabledSetting(
          AppLauncherIconStyle.CHIBI.componentName(pkg),
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
          PackageManager.DONT_KILL_APP,
        )
      }
      false
    }
  }

  /**
   * Ensures at least one main launcher alias is enabled on startup, recovering if a previous OS
   * update or OEM launcher race ever left both aliases disabled.
   */
  fun ensureAtLeastOneMainLauncherEnabled(context: Context) {
    runCatching {
      val pm = context.packageManager
      val pkg = context.packageName
      if (!hasAnyMainLauncherEntry(pm, pkg)) {
        applyAliasStates(pm, pkg, AppLauncherIconStyle.CHIBI)
      }
    }
  }

  private fun applyAliasStates(
    pm: PackageManager,
    packageName: String,
    target: AppLauncherIconStyle,
  ) {
    val targetComponent = target.componentName(packageName)
    val otherComponents =
      AppLauncherIconStyle.entries
        .filter { it != target }
        .map { it.componentName(packageName) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val batch =
        buildList {
          add(
            PackageManager.ComponentEnabledSetting(
              targetComponent,
              PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
              PackageManager.DONT_KILL_APP,
            ),
          )
          otherComponents.forEach { other ->
            add(
              PackageManager.ComponentEnabledSetting(
                other,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
              ),
            )
          }
        }
      pm.setComponentEnabledSettings(batch)
    } else {
      // Enable the target alias first so there is never a gap with zero launcher entries.
      pm.setComponentEnabledSetting(
        targetComponent,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
      otherComponents.forEach { other ->
        pm.setComponentEnabledSetting(
          other,
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP,
        )
      }
    }
  }

  private fun hasAnyMainLauncherEntry(
    pm: PackageManager,
    packageName: String,
  ): Boolean {
    val mainIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        setPackage(packageName)
      }
    val matches =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(mainIntent, 0)
      }
    val allowedNames = AppLauncherIconStyle.entries.map { it.componentClassName(packageName) }.toSet()
    return matches.any { it.activityInfo?.name in allowedNames }
  }
}

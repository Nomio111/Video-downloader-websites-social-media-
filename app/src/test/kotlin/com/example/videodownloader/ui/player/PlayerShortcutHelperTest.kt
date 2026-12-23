package com.example.videodownloader.ui.player

import android.content.Intent
import com.example.videodownloader.R
import com.example.videodownloader.ui.main.AppLauncherIconStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerShortcutHelperTest {

  @Test
  fun recognizesPinnedAndDynamicPlayerShortcutAction() {
    assertTrue(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
    assertFalse(
      PlayerShortcutHelper.isMainDownloaderLaunchIntent(
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
  }

  @Test
  fun recognizesLauncherAliasComponentAsPlayerLaunch() {
    assertTrue(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = PlayerShortcutHelper.PLAYER_LAUNCHER_ALIAS_CLASS,
      )
    )
    assertTrue(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = "com.example.videodownloader.debug.VideoPlayerLauncherAlias",
      )
    )
    assertFalse(
      PlayerShortcutHelper.isMainDownloaderLaunchIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = PlayerShortcutHelper.PLAYER_LAUNCHER_ALIAS_CLASS,
      )
    )
    assertTrue(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = PlayerShortcutHelper.PLAYER_ACTIVITY_CLASS,
      )
    )
    assertFalse(
      PlayerShortcutHelper.isMainDownloaderLaunchIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = PlayerShortcutHelper.PLAYER_ACTIVITY_CLASS,
      )
    )
  }

  @Test
  fun distinguishesMainDownloaderLaunchAndShareIntents() {
    assertFalse(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
    assertTrue(
      PlayerShortcutHelper.isMainDownloaderLaunchIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
    assertFalse(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = Intent.ACTION_SEND,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
    assertFalse(
      PlayerShortcutHelper.isMainDownloaderLaunchIntent(
        action = Intent.ACTION_SEND,
        componentClassName = "com.example.videodownloader.MainActivity",
      )
    )
    assertFalse(
      PlayerShortcutHelper.isPlayerShortcutIntent(
        action = null,
        componentClassName = null,
      )
    )
  }

  @Test
  fun mapsPinShortcutResultsToDistinctStringResources() {
    assertEquals(
      R.string.player_shortcut_pin_requested,
      PlayerShortcutHelper.pinShortcutMessageRes(PinPlayerShortcutResult.REQUESTED),
    )
    assertEquals(
      R.string.player_shortcut_pin_unsupported,
      PlayerShortcutHelper.pinShortcutMessageRes(PinPlayerShortcutResult.UNSUPPORTED),
    )
    assertEquals(
      R.string.player_shortcut_pin_failed,
      PlayerShortcutHelper.pinShortcutMessageRes(PinPlayerShortcutResult.FAILED),
    )
  }

  @Test
  fun recognizesBothMainLauncherIconAliasesAsDownloaderLaunch() {
    AppLauncherIconStyle.entries.forEach { style ->
      assertFalse(
        PlayerShortcutHelper.isPlayerShortcutIntent(
          action = Intent.ACTION_MAIN,
          componentClassName = style.aliasClassName,
        )
      )
      assertTrue(
        PlayerShortcutHelper.isMainDownloaderLaunchIntent(
          action = Intent.ACTION_MAIN,
          componentClassName = style.aliasClassName,
        )
      )
    }
  }
}

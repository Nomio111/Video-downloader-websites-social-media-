package com.example.videodownloader

import android.content.Intent
import com.example.videodownloader.ui.player.PlayerShortcutHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityLaunchStateTest {

  @Test
  fun coldShortcutLaunchEntersStandaloneAndBackFinishesActivity() {
    val initial = MainActivityLaunchState()
    val outcome =
      initial.applyIntent(
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = null,
        sharedText = null,
        isWarmLaunch = false,
      )
    assertFalse(outcome.shouldHandleMediaOrShareIntent)
    assertTrue(outcome.state.launchStandalonePlayer)
    assertFalse(outcome.state.openedStandaloneOverDownloader)
    assertTrue(outcome.state.pendingOpenPlayerHub)

    val consumed = outcome.state.consumeOpenPlayerHub()
    assertFalse(consumed.pendingOpenPlayerHub)

    val (_, exitAction) = consumed.onExitStandalonePlayer()
    assertEquals(StandaloneExitAction.FINISH_ACTIVITY, exitAction)
  }

  @Test
  fun coldLauncherAliasLaunchEntersStandaloneMode() {
    val outcome =
      MainActivityLaunchState().applyIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = PlayerShortcutHelper.PLAYER_LAUNCHER_ALIAS_CLASS,
        mimeType = null,
        sharedText = null,
        isWarmLaunch = false,
      )
    assertTrue(outcome.state.launchStandalonePlayer)
    assertFalse(outcome.state.openedStandaloneOverDownloader)
    assertTrue(outcome.state.pendingOpenPlayerHub)
  }

  @Test
  fun warmShortcutLaunchOverDownloaderReturnsToDownloaderOnBack() {
    val downloaderState = MainActivityLaunchState()
    val warmOutcome =
      downloaderState.applyIntent(
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = null,
        sharedText = null,
        isWarmLaunch = true,
      )
    assertTrue(warmOutcome.state.launchStandalonePlayer)
    assertTrue(warmOutcome.state.openedStandaloneOverDownloader)

    val secondWarmOutcome =
      warmOutcome.state.applyIntent(
        action = PlayerShortcutHelper.ACTION_OPEN_PLAYER,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = null,
        sharedText = null,
        isWarmLaunch = true,
      )
    assertTrue(secondWarmOutcome.state.openedStandaloneOverDownloader)

    val (afterBack, exitAction) = secondWarmOutcome.state.onExitStandalonePlayer()
    assertEquals(StandaloneExitAction.RETURN_TO_DOWNLOADER, exitAction)
    assertFalse(afterBack.launchStandalonePlayer)
    assertFalse(afterBack.openedStandaloneOverDownloader)
    assertFalse(afterBack.pendingOpenPlayerHub)
    assertTrue(afterBack.pendingCloseStandalonePlayer)
    assertFalse(afterBack.consumeCloseStandalonePlayer().pendingCloseStandalonePlayer)
  }

  @Test
  fun mainLaunchAndNonBlankShareCloseStandaloneMode() {
    val standalone =
      MainActivityLaunchState(
        launchStandalonePlayer = true,
        openedStandaloneOverDownloader = false,
        pendingOpenPlayerHub = true,
      )

    val fromMain =
      standalone.applyIntent(
        action = Intent.ACTION_MAIN,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = null,
        sharedText = null,
        isWarmLaunch = true,
      )
    assertFalse(fromMain.shouldHandleMediaOrShareIntent)
    assertFalse(fromMain.state.launchStandalonePlayer)
    assertFalse(fromMain.state.pendingOpenPlayerHub)
    assertTrue(fromMain.state.pendingCloseStandalonePlayer)

    val fromShare =
      standalone.applyIntent(
        action = Intent.ACTION_SEND,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = "text/plain",
        sharedText = "https://example.com/video",
        isWarmLaunch = true,
      )
    assertTrue(fromShare.shouldHandleMediaOrShareIntent)
    assertFalse(fromShare.state.launchStandalonePlayer)
    assertTrue(fromShare.state.pendingCloseStandalonePlayer)
  }

  @Test
  fun blankShareAndViewKeepCurrentStandaloneMode() {
    val standalone = MainActivityLaunchState(launchStandalonePlayer = true)

    val blankShare =
      standalone.applyIntent(
        action = Intent.ACTION_SEND,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = "text/plain",
        sharedText = "   ",
        isWarmLaunch = true,
      )
    assertTrue(blankShare.state.launchStandalonePlayer)
    assertFalse(blankShare.state.pendingCloseStandalonePlayer)

    val viewMedia =
      standalone.applyIntent(
        action = Intent.ACTION_VIEW,
        componentClassName = "com.example.videodownloader.MainActivity",
        mimeType = "video/mp4",
        sharedText = null,
        isWarmLaunch = true,
      )
    assertTrue(viewMedia.state.launchStandalonePlayer)
    assertTrue(viewMedia.shouldHandleMediaOrShareIntent)
  }

  @Test
  fun switchingToDownloaderClearsStandaloneAndOpenFlags() {
    val standalone =
      MainActivityLaunchState(
        launchStandalonePlayer = true,
        openedStandaloneOverDownloader = true,
        pendingOpenPlayerHub = true,
      )
    val switched = standalone.switchToDownloader()
    assertFalse(switched.launchStandalonePlayer)
    assertFalse(switched.openedStandaloneOverDownloader)
    assertFalse(switched.pendingOpenPlayerHub)
  }
}

package com.example.videodownloader

import android.content.Intent
import android.os.Bundle
import com.example.videodownloader.ui.player.PlayerShortcutHelper

internal enum class StandaloneExitAction {
  FINISH_ACTIVITY,
  RETURN_TO_DOWNLOADER,
}

internal data class MainActivityLaunchState(
  val launchStandalonePlayer: Boolean = false,
  val openedStandaloneOverDownloader: Boolean = false,
  val pendingOpenPlayerHub: Boolean = false,
  val pendingCloseStandalonePlayer: Boolean = false,
) {
  data class IntentOutcome(
    val state: MainActivityLaunchState,
    val shouldHandleMediaOrShareIntent: Boolean,
  )

  fun applyIntent(
    action: String?,
    componentClassName: String?,
    mimeType: String?,
    sharedText: String?,
    isWarmLaunch: Boolean,
  ): IntentOutcome {
    if (PlayerShortcutHelper.isPlayerShortcutIntent(action, componentClassName)) {
      val openedOverDownloader =
        openedStandaloneOverDownloader || (isWarmLaunch && !launchStandalonePlayer)
      return IntentOutcome(
        state =
          copy(
            launchStandalonePlayer = true,
            openedStandaloneOverDownloader = openedOverDownloader,
            pendingOpenPlayerHub = true,
            pendingCloseStandalonePlayer = false,
          ),
        shouldHandleMediaOrShareIntent = false,
      )
    }
    if (PlayerShortcutHelper.isMainDownloaderLaunchIntent(action, componentClassName)) {
      val next =
        if (launchStandalonePlayer) {
          copy(
            launchStandalonePlayer = false,
            openedStandaloneOverDownloader = false,
            pendingOpenPlayerHub = false,
            pendingCloseStandalonePlayer = true,
          )
        } else {
          this
        }
      return IntentOutcome(state = next, shouldHandleMediaOrShareIntent = false)
    }
    if (action == Intent.ACTION_SEND && mimeType == "text/plain" && !sharedText.isNullOrBlank()) {
      val next =
        if (launchStandalonePlayer) {
          copy(
            launchStandalonePlayer = false,
            openedStandaloneOverDownloader = false,
            pendingOpenPlayerHub = false,
            pendingCloseStandalonePlayer = true,
          )
        } else {
          this
        }
      return IntentOutcome(state = next, shouldHandleMediaOrShareIntent = true)
    }
    return IntentOutcome(state = this, shouldHandleMediaOrShareIntent = true)
  }

  fun switchToDownloader(): MainActivityLaunchState =
    copy(
      launchStandalonePlayer = false,
      openedStandaloneOverDownloader = false,
      pendingOpenPlayerHub = false,
    )

  fun consumeOpenPlayerHub(): MainActivityLaunchState = copy(pendingOpenPlayerHub = false)

  fun consumeCloseStandalonePlayer(): MainActivityLaunchState =
    copy(pendingCloseStandalonePlayer = false)

  fun onExitStandalonePlayer(): Pair<MainActivityLaunchState, StandaloneExitAction> =
    if (openedStandaloneOverDownloader) {
      copy(
        launchStandalonePlayer = false,
        openedStandaloneOverDownloader = false,
        pendingOpenPlayerHub = false,
        pendingCloseStandalonePlayer = true,
      ) to StandaloneExitAction.RETURN_TO_DOWNLOADER
    } else {
      this to StandaloneExitAction.FINISH_ACTIVITY
    }

  fun writeToBundle(outState: Bundle) {
    outState.putBoolean(KEY_LAUNCH_STANDALONE_PLAYER, launchStandalonePlayer)
    outState.putBoolean(KEY_OPENED_STANDALONE_OVER_DOWNLOADER, openedStandaloneOverDownloader)
    outState.putBoolean(KEY_PENDING_OPEN_PLAYER_HUB, pendingOpenPlayerHub)
    outState.putBoolean(KEY_PENDING_CLOSE_STANDALONE_PLAYER, pendingCloseStandalonePlayer)
  }

  companion object {
    const val KEY_LAUNCH_STANDALONE_PLAYER = "launch_standalone_player"
    const val KEY_OPENED_STANDALONE_OVER_DOWNLOADER = "opened_standalone_over_downloader"
    const val KEY_PENDING_OPEN_PLAYER_HUB = "pending_open_player_hub"
    const val KEY_PENDING_CLOSE_STANDALONE_PLAYER = "pending_close_standalone_player"

    fun restoreFromBundle(savedInstanceState: Bundle): MainActivityLaunchState =
      MainActivityLaunchState(
        launchStandalonePlayer =
          savedInstanceState.getBoolean(KEY_LAUNCH_STANDALONE_PLAYER, false),
        openedStandaloneOverDownloader =
          savedInstanceState.getBoolean(KEY_OPENED_STANDALONE_OVER_DOWNLOADER, false),
        pendingOpenPlayerHub = savedInstanceState.getBoolean(KEY_PENDING_OPEN_PLAYER_HUB, false),
        pendingCloseStandalonePlayer =
          savedInstanceState.getBoolean(KEY_PENDING_CLOSE_STANDALONE_PLAYER, false),
      )
  }
}

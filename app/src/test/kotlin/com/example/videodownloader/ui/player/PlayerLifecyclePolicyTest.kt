package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLifecyclePolicyTest {

  @Test
  fun resolveOnStopAction_handlesOwnerPipConfigAndBackgroundAudio() {
    // Non-owner or config change must be ignored so overlapping Activity switches never pause live playback
    assertEquals(
      PlayerLifecyclePolicy.StopAction.IGNORE_NON_OWNER,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = false,
        isChangingConfigurations = false,
        inPipMode = false,
        closedFromPip = false,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    assertEquals(
      PlayerLifecyclePolicy.StopAction.IGNORE_NON_OWNER,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = true,
        inPipMode = false,
        closedFromPip = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    // Active PiP keeps playing undisturbed
    assertEquals(
      PlayerLifecyclePolicy.StopAction.KEEP_IN_PIP,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = false,
        inPipMode = true,
        closedFromPip = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    // Explicit close from PiP (X button or drag-to-dismiss) must pause instead of keeping bg audio alive
    assertEquals(
      PlayerLifecyclePolicy.StopAction.PAUSE_AND_SAVE,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = false,
        inPipMode = false,
        closedFromPip = true,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    // Minimizing with bg audio enabled detaches ONLY video track (0 ms audio gap!)
    assertEquals(
      PlayerLifecyclePolicy.StopAction.DETACH_VIDEO_KEEP_AUDIO,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = false,
        inPipMode = false,
        closedFromPip = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    // Disabled bg audio on video pauses & saves
    assertEquals(
      PlayerLifecyclePolicy.StopAction.PAUSE_AND_SAVE,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = false,
        inPipMode = false,
        closedFromPip = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    // Errors never detach/keep alive in bg
    assertEquals(
      PlayerLifecyclePolicy.StopAction.PAUSE_AND_SAVE,
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = true,
        isChangingConfigurations = false,
        inPipMode = false,
        closedFromPip = false,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        shouldKeepPlaying = true,
        hasError = true,
      ),
    )
  }

  @Test
  fun shouldStopOnTaskRemoved_respectsActiveClientErrorEndedAndBgAudio() {
    assertFalse(
      PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
        hasActiveClient = true,
        isPlayingOrReady = false,
        hasMediaItems = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
        hasActiveClient = false,
        isPlayingOrReady = true,
        hasMediaItems = true,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
        hasActiveClient = false,
        isPlayingOrReady = true,
        hasMediaItems = true,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
        hasActiveClient = false,
        isPlayingOrReady = true,
        hasMediaItems = true,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        hasError = true,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
        hasActiveClient = false,
        isPlayingOrReady = true,
        hasMediaItems = true,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        isEnded = true,
      ),
    )
  }

  @Test
  fun reloadAndPlayPauseFlashPolicies_preventSpuriousReloadsAndBufferingBlinks() {
    assertFalse(
      PlayerLifecyclePolicy.shouldReloadOnLoadRequest(
        currentItemKey = "k1",
        requestedItemKey = "k1",
        hasMediaItems = true,
        hasError = false,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldReloadOnLoadRequest(
        currentItemKey = "k1",
        requestedItemKey = "k1",
        hasMediaItems = true,
        hasError = true,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldReloadOnLoadRequest(
        currentItemKey = "k1",
        requestedItemKey = "k2",
        hasMediaItems = true,
        hasError = false,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldReloadOnLoadRequest(
        currentItemKey = "k1",
        requestedItemKey = "k1",
        hasMediaItems = true,
        hasError = false,
        isIdle = true,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldTriggerPlayPauseFlash(
        prevIsPlaying = true,
        nextIsPlaying = false,
        isPositionTrackingReady = true,
        hasError = false,
        inPipMode = false,
        isSeeking = false,
        isBuffering = true,
        isReadyState = false,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldTriggerPlayPauseFlash(
        prevIsPlaying = true,
        nextIsPlaying = false,
        isPositionTrackingReady = true,
        hasError = false,
        inPipMode = false,
        isSeeking = false,
        isBuffering = false,
        isReadyState = true,
      ),
    )
  }

  @Test
  fun miniPlayerPolicy_minimizesOnlyWhenActiveAndBackgroundAllowed() {
    assertTrue(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = false,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = false,
        isPlaying = true,
        playWhenReady = true,
      ),
    )
    assertTrue(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        isPlaying = false,
        playWhenReady = true,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = false,
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
        isPlaying = true,
        playWhenReady = true,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = false,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        isPlaying = false,
        playWhenReady = true,
        isEnded = true,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = false,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        isPlaying = false,
        playWhenReady = false,
      ),
    )
    assertFalse(
      PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
        hasError = true,
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        isPlaying = true,
        playWhenReady = true,
      ),
    )
    assertTrue(PlayerLifecyclePolicy.shouldShowMiniPlayer(hasCurrentItem = true, hasError = false, isMinimizedToMiniPlayer = true))
    assertFalse(PlayerLifecyclePolicy.shouldShowMiniPlayer(hasCurrentItem = false, hasError = false, isMinimizedToMiniPlayer = true))
    assertFalse(PlayerLifecyclePolicy.shouldShowMiniPlayer(hasCurrentItem = true, hasError = true, isMinimizedToMiniPlayer = true))
    assertFalse(PlayerLifecyclePolicy.shouldShowMiniPlayer(hasCurrentItem = true, hasError = false, isMinimizedToMiniPlayer = false))
  }
}

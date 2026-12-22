package com.example.videodownloader.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundAudioBridgeTest {

  @Test
  fun videoBackgroundAudioIsEnabledByDefault() {
    assertTrue(SavedPlayerSettings().backgroundVideoAudioEnabled)
  }

  @Test
  fun shouldHandoffToBackground_respectsAudioVideoTogglePipPlayStateAndErrors() {
    assertTrue(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = true,
        backgroundVideoAudioEnabled = false,
        inPipMode = false,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    assertTrue(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        inPipMode = false,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    assertFalse(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = false,
        inPipMode = false,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    assertFalse(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        inPipMode = true,
        shouldKeepPlaying = true,
        hasError = false,
      ),
    )
    assertFalse(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        inPipMode = false,
        shouldKeepPlaying = false,
        hasError = false,
      ),
    )
    assertFalse(
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        inPipMode = false,
        shouldKeepPlaying = true,
        hasError = true,
      ),
    )
  }
}

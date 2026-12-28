package com.example.videodownloader.ui.player

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerBehaviorAndStatsTest {

  @Test
  fun autoPausePolicy_respectsExitAndReconnectFlags() {
    assertFalse(
      PlayerAutoPausePolicy.effectiveKeepInBackground(
        isAudioOnly = true,
        backgroundVideoAudioEnabled = true,
        autoPauseOnExit = true,
      ),
    )
    assertTrue(
      PlayerAutoPausePolicy.effectiveKeepInBackground(
        isAudioOnly = false,
        backgroundVideoAudioEnabled = true,
        autoPauseOnExit = false,
      ),
    )
    assertTrue(
      PlayerAutoPausePolicy.shouldResumeOnHeadsetReconnect(
        settings = PlayerAutoPauseSettings(autoResumeOnAudioReconnect = true),
        pausedDueToBecomingNoisy = true,
        hasActiveMedia = true,
        hasError = false,
      ),
    )
    assertFalse(
      PlayerAutoPausePolicy.shouldResumeOnHeadsetReconnect(
        settings = PlayerAutoPauseSettings(autoResumeOnAudioReconnect = true),
        pausedDueToBecomingNoisy = false,
        hasActiveMedia = true,
        hasError = false,
      ),
    )
    assertTrue(
      PlayerAutoPausePolicy.shouldResumeAfterTransientFocusLoss(
        settings = PlayerAutoPauseSettings(autoResumeAfterCall = true),
        pausedDueToTransientFocusLoss = true,
        hasActiveMedia = true,
        hasError = false,
      ),
    )
  }

  @Test
  fun gestureSettings_sanitizesLockHintDuration() {
    assertEquals(2, PlayerGestureSettings.sanitizeLockHintSeconds(2))
    assertEquals(5, PlayerGestureSettings.sanitizeLockHintSeconds(5))
    assertEquals(PlayerGestureSettings.DEFAULT_LOCK_HINT_SECONDS, PlayerGestureSettings.sanitizeLockHintSeconds(99))
  }

  @Test
  fun smartRotationHelper_togglesCleanly() {
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
      SmartRotationHelper.resolveToggleTarget(
        isCurrentlyLandscape = false,
        videoWidth = 1920,
        videoHeight = 1080,
        smartRotationEnabled = true,
        alreadyAutoAligned = false,
      ),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
      SmartRotationHelper.resolveToggleTarget(
        isCurrentlyLandscape = true,
        videoWidth = 1920,
        videoHeight = 1080,
        smartRotationEnabled = true,
        alreadyAutoAligned = true,
      ),
    )
  }

  @Test
  fun mediaStatsHelper_formatsVideoAudioAndDecoderFields() {
    assertEquals("1920×1080 (1080p)", PlayerMediaStatsHelper.formatResolution(1920, 1080))
    assertEquals("3840×2160 (4K)", PlayerMediaStatsHelper.formatResolution(3840, 2160))
    assertEquals("24 fps", PlayerMediaStatsHelper.formatFps(24.0f))
    assertEquals("23.98 fps", PlayerMediaStatsHelper.formatFps(23.976f))
    assertEquals("4.50 Mbps", PlayerMediaStatsHelper.formatBitrate(4_500_000))
    assertEquals("320 kbps", PlayerMediaStatsHelper.formatBitrate(320_000))
    assertEquals("48 kHz • Stereo (2.0)", PlayerMediaStatsHelper.formatAudioLayout(48_000, 2))
    assertEquals("SW • c2.android.avc.decoder", PlayerMediaStatsHelper.formatDecoderBadge("c2.android.avc.decoder"))
    assertEquals("HW • OMX.qcom.video.decoder.avc", PlayerMediaStatsHelper.formatDecoderBadge("OMX.qcom.video.decoder.avc"))
    assertEquals("12.5 s (42%)", PlayerMediaStatsHelper.formatBuffer(12_500L, 42))
    assertEquals("2 / 100 (2.0%)", PlayerMediaStatsHelper.formatDroppedFrames(2L, 98L))
  }

  @Test
  fun tvCastSeekClamp_staysWithinBounds() {
    assertEquals(0L, TvCastSessionManager.computeClampedSeekTarget(5_000L, -15_000L, 60_000L))
    assertEquals(60_000L, TvCastSessionManager.computeClampedSeekTarget(55_000L, 15_000L, 60_000L))
    assertEquals(25_000L, TvCastSessionManager.computeClampedSeekTarget(10_000L, 15_000L, 0L))
  }
}

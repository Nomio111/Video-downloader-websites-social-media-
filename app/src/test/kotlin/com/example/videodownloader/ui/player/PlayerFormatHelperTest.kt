package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerFormatHelperTest {

  @Test
  fun supportsInAppPlayback_acceptsVideoAndAudioOnly() {
    assertTrue(PlayerFormatHelper.supportsInAppPlayback("video/mp4"))
    assertTrue(PlayerFormatHelper.supportsInAppPlayback("AUDIO/MPEG"))
    assertFalse(PlayerFormatHelper.supportsInAppPlayback("image/gif"))
    assertFalse(PlayerFormatHelper.supportsInAppPlayback("application/epub+zip"))
  }

  @Test
  fun nextPlaybackSpeed_cyclesThroughSupportedSpeeds() {
    assertEquals(1.0f, PlayerFormatHelper.nextPlaybackSpeed(0.75f), 0.001f)
    assertEquals(1.25f, PlayerFormatHelper.nextPlaybackSpeed(1.0f), 0.001f)
    assertEquals(1.5f, PlayerFormatHelper.nextPlaybackSpeed(1.25f), 0.001f)
    assertEquals(2.0f, PlayerFormatHelper.nextPlaybackSpeed(1.5f), 0.001f)
    assertEquals(0.75f, PlayerFormatHelper.nextPlaybackSpeed(2.0f), 0.001f)
    assertEquals("1x", PlayerFormatHelper.formatSpeedLabel(1.0f))
    assertEquals("1.5x", PlayerFormatHelper.formatSpeedLabel(1.5f))
    assertEquals("2x", PlayerFormatHelper.formatSpeedLabel(2.0f))
  }

  @Test
  fun formatPlayerTimeMs_formatsMinutesAndHours() {
    assertEquals("00:00", PlayerFormatHelper.formatPlayerTimeMs(-5_000L))
    assertEquals("01:23", PlayerFormatHelper.formatPlayerTimeMs(83_000L))
    assertEquals("1:02:05", PlayerFormatHelper.formatPlayerTimeMs(3_725_000L))
  }

  @Test
  fun previousAndNextIndex_handleBoundsAndSingleItem() {
    assertEquals(null, PlayerFormatHelper.previousIndex(0, 1))
    assertEquals(null, PlayerFormatHelper.nextIndex(0, 1))
    assertEquals(null, PlayerFormatHelper.previousIndex(0, 3))
    assertEquals(1, PlayerFormatHelper.nextIndex(0, 3))
    assertEquals(0, PlayerFormatHelper.previousIndex(1, 3))
    assertEquals(2, PlayerFormatHelper.nextIndex(1, 3))
    assertEquals(1, PlayerFormatHelper.previousIndex(2, 3))
    assertEquals(null, PlayerFormatHelper.nextIndex(2, 3))
  }
}

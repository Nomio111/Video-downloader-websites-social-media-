package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerEqualizerHelperTest {

  @Test
  fun resolveBandLevels_matches5BandPresetAndClampsToDeviceRange() {
    val settings = EqualizerSettings(enabled = true, preset = EqualizerPreset.BASS)
    assertEquals(
      listOf(650, 400, 0, -50, 100),
      EqualizerHelper.resolveBandLevelsMb(settings, bandCount = 5, minLevelMb = -1500, maxLevelMb = 1500),
    )
    assertEquals(
      listOf(500, 400, 0, -50, 100),
      EqualizerHelper.resolveBandLevelsMb(settings, bandCount = 5, minLevelMb = -500, maxLevelMb = 500),
    )
  }

  @Test
  fun resolveBandLevels_interpolatesForMoreBandsAndPreservesCustom() {
    val settings = EqualizerSettings(enabled = true, preset = EqualizerPreset.ROCK)
    val nine = EqualizerHelper.resolveBandLevelsMb(settings, bandCount = 9, minLevelMb = -1500, maxLevelMb = 1500)
    assertEquals(9, nine.size)
    assertEquals(450, nine.first())
    assertEquals(500, nine.last())

    val custom =
      EqualizerSettings(
        enabled = true,
        preset = EqualizerPreset.CUSTOM,
        customBandLevelsMb = listOf(100, 2000, -2000, 50, 0),
      )
    assertEquals(
      listOf(100, 1500, -1500, 50, 0),
      EqualizerHelper.resolveBandLevelsMb(custom, bandCount = 5, minLevelMb = -1500, maxLevelMb = 1500),
    )
  }

  @Test
  fun formatFreqAndBassConversions_workAccurately() {
    assertEquals("60 Hz", EqualizerHelper.formatBandFreq(60))
    assertEquals("1 kHz", EqualizerHelper.formatBandFreq(1000))
    assertEquals("3.6 kHz", EqualizerHelper.formatBandFreq(3600))
    assertEquals(50, EqualizerHelper.bassStrengthToPercent(500))
    assertEquals(750, EqualizerHelper.percentToBassStrength(75))
    assertEquals(1000, EqualizerHelper.sanitizeBassStrength(9999))
  }

  @Test
  fun seekStepHelper_cyclesAndSanitizes() {
    assertEquals(10, SeekStepHelper.sanitizeStepSeconds(7))
    assertEquals(10, SeekStepHelper.nextStepSeconds(5))
    assertEquals(15, SeekStepHelper.nextStepSeconds(10))
    assertEquals(30, SeekStepHelper.nextStepSeconds(15))
    assertEquals(5, SeekStepHelper.nextStepSeconds(30))
  }
}

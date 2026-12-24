package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerErrorAndSpeedHelperTest {

  @Test
  fun snapSpeed_clampsAndSnapsToFivePercentStep() {
    assertEquals(0.5f, PlayerSpeedHelper.snapSpeed(0.1f), 0.001f)
    assertEquals(3.0f, PlayerSpeedHelper.snapSpeed(5.0f), 0.001f)
    assertEquals(1.25f, PlayerSpeedHelper.snapSpeed(1.24f), 0.001f)
    assertEquals(1.75f, PlayerSpeedHelper.snapSpeed(1.76f), 0.001f)
    assertEquals(1.0f, PlayerSpeedHelper.snapSpeed(Float.NaN), 0.001f)
    assertEquals(1.0f, PlayerSpeedHelper.snapSpeed(Float.POSITIVE_INFINITY), 0.001f)
  }

  @Test
  fun formatSpeedLabel_formatsIntegersTenthsAndHundredths() {
    assertEquals("0.5x", PlayerSpeedHelper.formatSpeedLabel(0.5f))
    assertEquals("1x", PlayerSpeedHelper.formatSpeedLabel(1.0f))
    assertEquals("1.25x", PlayerSpeedHelper.formatSpeedLabel(1.25f))
    assertEquals("1.5x", PlayerSpeedHelper.formatSpeedLabel(1.5f))
    assertEquals("2x", PlayerSpeedHelper.formatSpeedLabel(2.0f))
    assertEquals("2.35x", PlayerSpeedHelper.formatSpeedLabel(2.35f))
    assertEquals("3x", PlayerSpeedHelper.formatSpeedLabel(3.0f))
  }

  @Test
  fun errorHelper_classifiesMedia3CodesAndDecoderToggle() {
    assertEquals(PlayerErrorCategory.CODEC_DECODER, PlayerErrorHelper.classifyErrorCode(4001))
    assertEquals(PlayerErrorCategory.CODEC_DECODER, PlayerErrorHelper.classifyErrorCode(4005))
    assertEquals(PlayerErrorCategory.FORMAT_OR_CORRUPTED, PlayerErrorHelper.classifyErrorCode(3001))
    assertEquals(PlayerErrorCategory.FORMAT_OR_CORRUPTED, PlayerErrorHelper.classifyErrorCode(3003))
    assertEquals(PlayerErrorCategory.FILE_OR_PERMISSION, PlayerErrorHelper.classifyErrorCode(2005))
    assertEquals(PlayerErrorCategory.FILE_OR_PERMISSION, PlayerErrorHelper.classifyErrorCode(2006))
    assertEquals(PlayerErrorCategory.AUDIO_OUTPUT, PlayerErrorHelper.classifyErrorCode(5001))
    assertEquals(PlayerErrorCategory.UNKNOWN, PlayerErrorHelper.classifyErrorCode(1000))

    assertTrue(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.CODEC_DECODER))
    assertTrue(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.FORMAT_OR_CORRUPTED))
    assertFalse(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.FORMAT_OR_CORRUPTED, errorCode = 3002))
    assertFalse(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.FORMAT_OR_CORRUPTED, errorCode = 3004))
    assertFalse(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.FILE_OR_PERMISSION))
    assertFalse(PlayerErrorHelper.shouldOfferDecoderToggle(PlayerErrorCategory.AUDIO_OUTPUT))
  }

  @Test
  fun isSoftwareCodecName_detectsAndroidAndGoogleSoftwareDecoders() {
    assertTrue(PlayerErrorHelper.isSoftwareCodecName("c2.android.avc.decoder"))
    assertTrue(PlayerErrorHelper.isSoftwareCodecName("OMX.google.aac.decoder"))
    assertTrue(PlayerErrorHelper.isSoftwareCodecName("c2.custom.sw.hevc"))
    assertFalse(PlayerErrorHelper.isSoftwareCodecName("c2.qti.avc.decoder"))
    assertFalse(PlayerErrorHelper.isSoftwareCodecName("OMX.Exynos.avc.dec"))
  }
}

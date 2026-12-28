package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSubtitleStyleHelperTest {

  @Test
  fun combineArgb_clampsOpacityAndPreservesRgb() {
    assertEquals(0x00FFFFFF, SubtitleStyleHelper.combineArgb(0xFFFFFF, -20))
    assertEquals(0xFF000000.toInt(), SubtitleStyleHelper.combineArgb(0x000000, 150))
    // 50% -> alpha 127 (0x7F)
    assertEquals(0x7F152238, SubtitleStyleHelper.combineArgb(0x152238, 50))
  }

  @Test
  fun sanitizers_clampOutOfRangeValues() {
    assertEquals(0, SubtitleStyleHelper.sanitizeOpacityPercent(-10))
    assertEquals(100, SubtitleStyleHelper.sanitizeOpacityPercent(140))
    assertEquals(2, SubtitleStyleHelper.sanitizeBottomPaddingPercent(0))
    assertEquals(30, SubtitleStyleHelper.sanitizeBottomPaddingPercent(60))
    assertEquals(0.18f, SubtitleStyleHelper.toBottomPaddingFraction(SubtitleStyleSettings(bottomPaddingPercent = 18)), 0.001f)
  }

  @Test
  fun isDefault_detectsCustomization() {
    assertTrue(SubtitleStyleSettings().isDefault)
    assertEquals(0, SubtitleStyleSettings().bgOpacityPercent)
    assertEquals(SubtitleEdgeStyle.OUTLINE, SubtitleStyleSettings().edgeStyle)
    assertFalse(SubtitleStyleSettings(textColor = SubtitleTextColor.YELLOW).isDefault)
    assertFalse(SubtitleStyleSettings(bgColor = SubtitleBgColor.NAVY).isDefault)
    assertFalse(SubtitleStyleSettings(bgOpacityPercent = 80).isDefault)
    assertFalse(SubtitleStyleSettings(edgeStyle = SubtitleEdgeStyle.DROP_SHADOW).isDefault)
    assertFalse(SubtitleStyleSettings(bottomPaddingPercent = 15).isDefault)
  }

  @Test
  fun enumFromCode_fallsBackSafely() {
    assertEquals(SubtitleTextColor.WHITE, SubtitleTextColor.fromCode(999))
    assertEquals(SubtitleBgColor.BLACK, SubtitleBgColor.fromCode(-1))
    assertEquals(SubtitleEdgeStyle.OUTLINE, SubtitleEdgeStyle.fromCode(42))
  }

  @Test
  fun presets_matchCleanBackgroundFreeDefaults() {
    assertEquals(SubtitleStyleSettings(), SubtitleStylePreset.CINEMA.settings)
    assertEquals(0, SubtitleStylePreset.ANIME.settings.bgOpacityPercent)
    assertEquals(SubtitleTextColor.YELLOW, SubtitleStylePreset.ANIME.settings.textColor)
    assertEquals(55, SubtitleStylePreset.BOXED.settings.bgOpacityPercent)
  }
}

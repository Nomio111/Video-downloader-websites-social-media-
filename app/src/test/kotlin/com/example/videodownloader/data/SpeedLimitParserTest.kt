package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedLimitParserTest {

  @Test
  fun parseHandlesUnlimitedDecimalMbsKilobytesAndInvalidInputs() {
    assertEquals(SpeedLimitParseResult.Unlimited, SpeedLimitParser.parse(null))
    assertEquals(SpeedLimitParseResult.Unlimited, SpeedLimitParser.parse("   "))
    assertEquals(SpeedLimitParseResult.Unlimited, SpeedLimitParser.parse("0"))
    assertEquals(SpeedLimitParseResult.Unlimited, SpeedLimitParser.parse("0.0"))

    val twoMb = SpeedLimitParser.parse("2") as SpeedLimitParseResult.Valid
    assertEquals(2L * 1024L * 1024L, twoMb.limit.bytesPerSecond)
    assertEquals("2M", twoMb.limit.ytDlpArg)
    assertEquals("2", twoMb.limit.normalizedInput)

    val fractionalMb = SpeedLimitParser.parse("1,5 МБ/с") as SpeedLimitParseResult.Valid
    assertEquals(1572864L, fractionalMb.limit.bytesPerSecond)
    assertEquals("1536K", fractionalMb.limit.ytDlpArg)
    assertEquals("1.5", fractionalMb.limit.normalizedInput)

    val kilobytes = SpeedLimitParser.parse("500К") as SpeedLimitParseResult.Valid
    assertEquals(500L * 1024L, kilobytes.limit.bytesPerSecond)
    assertEquals("500K", kilobytes.limit.ytDlpArg)
    assertEquals("500K", kilobytes.limit.normalizedInput)

    assertEquals(SpeedLimitParseResult.Invalid, SpeedLimitParser.parse("-5"))
    assertEquals(SpeedLimitParseResult.Invalid, SpeedLimitParser.parse("abc"))
    assertEquals(SpeedLimitParseResult.Invalid, SpeedLimitParser.parse("0.0001"))
    assertNull(SpeedLimitParser.ytDlpLimitRateArg(""))
    assertNull(SpeedLimitParser.bytesPerSecond("invalid"))
  }

  @Test
  fun buildVideoAndSubtitleSelectorsHonorLanguagePreferencesWithSafeFallback() {
    val autoSelector = buildVideoFormatSelector(VideoQuality.P720, MediaLanguagePreference.AUTO)
    assertTrue(autoSelector.startsWith("bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/"))

    val ruSelector = buildVideoFormatSelector(VideoQuality.P1080, MediaLanguagePreference.RU)
    assertTrue(ruSelector.contains("bestaudio[language^=ru]/"))
    assertTrue(ruSelector.endsWith("/best"))

    val enSelector = buildVideoFormatSelector(VideoQuality.BEST, MediaLanguagePreference.EN)
    assertTrue(enSelector.contains("bestvideo[ext=mp4]+bestaudio[language^=en]/"))

    val origSelector = buildVideoFormatSelector(VideoQuality.P720, MediaLanguagePreference.ORIGINAL)
    assertTrue(origSelector.contains("bestaudio[format_note*=original]/"))
    assertTrue(origSelector.contains("bestaudio[language_preference>0]/"))

    assertNull(buildAudioOnlyFormatSelector(MediaLanguagePreference.AUTO))
    assertTrue(buildAudioOnlyFormatSelector(MediaLanguagePreference.RU)!!.startsWith("bestaudio[language^=ru]/"))
    assertTrue(buildAudioOnlyFormatSelector(MediaLanguagePreference.EN)!!.startsWith("bestaudio[language^=en]/"))
    assertTrue(
      buildAudioOnlyFormatSelector(MediaLanguagePreference.ORIGINAL)!!
        .startsWith("bestaudio[format_note*=original]/"),
    )

    assertEquals("ru.*,en.*,ru,en", resolveSubtitleLangsArg(MediaLanguagePreference.AUTO))
    assertEquals("ru.*,ru", resolveSubtitleLangsArg(MediaLanguagePreference.RU))
    assertEquals("en.*,en", resolveSubtitleLangsArg(MediaLanguagePreference.EN))
    assertEquals(".*-orig,orig.*,orig", resolveSubtitleLangsArg(MediaLanguagePreference.ORIGINAL))
  }
}

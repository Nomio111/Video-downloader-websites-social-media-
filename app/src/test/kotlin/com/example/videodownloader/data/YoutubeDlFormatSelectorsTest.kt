package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeDlFormatSelectorsTest {

  @Test
  fun resolveSubtitleLangsArg_handlesAutoOriginalAndIsoLanguages() {
    assertEquals("ru.*,en.*,ru,en", resolveSubtitleLangsArg(MediaLanguagePreference.AUTO))
    assertEquals(".*-orig,orig.*,orig", resolveSubtitleLangsArg(MediaLanguagePreference.ORIGINAL))
    assertEquals("ru.*,ru", resolveSubtitleLangsArg(MediaLanguagePreference.RU))
    assertEquals("en.*,en", resolveSubtitleLangsArg(MediaLanguagePreference.EN))
    assertEquals("ja.*,ja", resolveSubtitleLangsArg(MediaLanguagePreference.JA))
    assertEquals("uk.*,uk", resolveSubtitleLangsArg(MediaLanguagePreference.UK))
    assertEquals("de.*,de", resolveSubtitleLangsArg(MediaLanguagePreference.DE))
    assertEquals("fr.*,fr", resolveSubtitleLangsArg(MediaLanguagePreference.FR))
    assertEquals("es.*,es", resolveSubtitleLangsArg(MediaLanguagePreference.ES))
    assertEquals("ko.*,ko", resolveSubtitleLangsArg(MediaLanguagePreference.KO))
    assertEquals("zh.*,zh", resolveSubtitleLangsArg(MediaLanguagePreference.ZH))
  }

  @Test
  fun buildAudioOnlyFormatSelector_usesIsoLanguageFilter() {
    assertNull(buildAudioOnlyFormatSelector(MediaLanguagePreference.AUTO))
    assertTrue(buildAudioOnlyFormatSelector(MediaLanguagePreference.JA)!!.startsWith("bestaudio[language^=ja]/"))
    assertTrue(
      buildAudioOnlyFormatSelector(MediaLanguagePreference.ORIGINAL)!!
        .startsWith("bestaudio[format_note*=original]/"),
    )
  }

  @Test
  fun buildVideoFormatSelector_usesIsoLanguageFilterAndFallback() {
    val jaSelector = buildVideoFormatSelector(VideoQuality.P720, MediaLanguagePreference.JA)
    assertTrue(jaSelector.contains("[height<=720]"))
    assertTrue(jaSelector.contains("[language^=ja]"))
    assertTrue(jaSelector.endsWith("best[height<=720]/best"))
  }
}

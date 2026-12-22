package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceVisibilityHelperTest {
  @Test
  fun encodeDecodeOverrides_roundTripsAndSanitizes() {
    val input =
      mapOf(
        SourceVisibilityHelper.key(SourceVisibilityHelper.PREFIX_CINEMA, "RUTUBE") to "RuTube HD",
        SourceVisibilityHelper.key(SourceVisibilityHelper.PREFIX_BOOK, "MANGADEX") to "Manga\tDex\nRU",
      )
    val encoded = SourceVisibilityHelper.encodeLabelOverrides(input)
    val decoded = SourceVisibilityHelper.decodeLabelOverrides(encoded)
    assertEquals("RuTube HD", decoded["cinema:RUTUBE"])
    assertEquals("Manga Dex RU", decoded["book:MANGADEX"])
  }

  @Test
  fun decodeBlank_returnsEmptyMap() {
    assertTrue(SourceVisibilityHelper.decodeLabelOverrides(null).isEmpty())
    assertTrue(SourceVisibilityHelper.decodeLabelOverrides("  \n ").isEmpty())
  }

  @Test
  fun resolveLabel_usesOverrideWhenPresentElseDefault() {
    val overrides = mapOf("music:SOUNDCLOUD" to "SC Custom")
    assertEquals(
      "SC Custom",
      SourceVisibilityHelper.resolveLabel(SourceVisibilityHelper.PREFIX_MUSIC, "SOUNDCLOUD", "SoundCloud", overrides),
    )
    assertEquals(
      "Deezer",
      SourceVisibilityHelper.resolveLabel(SourceVisibilityHelper.PREFIX_MUSIC, "DEEZER", "Deezer", overrides),
    )
  }
}

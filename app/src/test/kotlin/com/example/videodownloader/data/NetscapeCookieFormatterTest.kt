package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetscapeCookieFormatterTest {
  @Test
  fun returnsNullWhenNoCookiesProvided() {
    assertNull(NetscapeCookieFormatter.buildMergedCookiesTxt(emptyMap(), null))
    assertNull(NetscapeCookieFormatter.buildMergedCookiesTxt(mapOf("https://a.com" to "   "), "  "))
  }

  @Test
  fun formatsWebViewCookiesAndMergesWithExistingCookiesTxt() {
    val existing =
      """
      # Netscape HTTP Cookie File
      .youtube.com	TRUE	/	TRUE	1900000000	PREF	tz=UTC
      """.trimIndent()

    val merged =
      NetscapeCookieFormatter.buildMergedCookiesTxt(
        cookiesByUrl =
          mapOf(
            "https://cdn.example.com/video.mp4" to "session=abc=123; token=xyz\n",
          ),
        existingCookiesTxt = existing,
        nowEpochSeconds = 1_700_000_000L,
      )

    assertNotNull(merged)
    val lines = merged!!.lines().filter { it.isNotBlank() }
    assertEquals("# Netscape HTTP Cookie File", lines.first())
    assertEquals(1, lines.count { it.startsWith("# Netscape") })
    assertTrue(lines.any { it.contains(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tPREF\ttz=UTC") })
    assertTrue(lines.any { it.contains("cdn.example.com\tFALSE\t/\tFALSE\t") && it.endsWith("\tsession\tabc=123") })
    assertTrue(lines.any { it.contains("cdn.example.com\tFALSE\t/\tFALSE\t") && it.endsWith("\ttoken\txyz") })
  }
}

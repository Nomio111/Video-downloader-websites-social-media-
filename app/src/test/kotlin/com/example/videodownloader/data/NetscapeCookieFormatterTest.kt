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

  @Test
  fun marksSecurePrefixCookiesAndEmitsWildcardParentDomainForSubdomains() {
    val merged =
      NetscapeCookieFormatter.buildMergedCookiesTxt(
        cookiesByUrl =
          mapOf(
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ" to
              "__Secure-3PAPISID=abc123; __Host-3PLSID=xyz789; PREF=f6=80",
          ),
        existingCookiesTxt = null,
        nowEpochSeconds = 1_700_000_000L,
      )

    assertNotNull(merged)
    val lines = merged!!.lines().filter { it.isNotBlank() }
    assertTrue(lines.any { it.contains("m.youtube.com\tFALSE\t/\tTRUE\t") && it.endsWith("\t__Secure-3PAPISID\tabc123") })
    assertTrue(lines.any { it.contains(".youtube.com\tTRUE\t/\tTRUE\t") && it.endsWith("\t__Secure-3PAPISID\tabc123") })
    assertTrue(lines.any { it.contains("m.youtube.com\tFALSE\t/\tTRUE\t") && it.endsWith("\t__Host-3PLSID\txyz789") })
    assertTrue(lines.none { it.startsWith(".youtube.com\t") && it.endsWith("\t__Host-3PLSID\txyz789") })
    assertTrue(lines.any { it.contains(".youtube.com\tTRUE\t/\tFALSE\t") && it.endsWith("\tPREF\tf6=80") })
  }

  @Test
  fun cookieLookupUrlsExpandsYouTubeVkAndRutubeOrigins() {
    val ytLookups = NetscapeCookieFormatter.cookieLookupUrls("https://youtu.be/dQw4w9WgXcQ")
    assertTrue("https://www.youtube.com/" in ytLookups)
    assertTrue("https://m.youtube.com/" in ytLookups)
    assertTrue("https://youtube.com/" in ytLookups)
    assertTrue("https://music.youtube.com/" in ytLookups)
    assertTrue("https://accounts.google.com/" in ytLookups)

    val vkLookups = NetscapeCookieFormatter.cookieLookupUrls("https://vkvideo.ru/video-1_2")
    assertTrue("https://vk.com/" in vkLookups)
    assertTrue("https://vkvideo.ru/" in vkLookups)

    val rutubeLookups = NetscapeCookieFormatter.cookieLookupUrls("https://rutube.ru/video/abc/")
    assertTrue("https://rutube.ru/" in rutubeLookups)
  }
}

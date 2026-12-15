package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {
  @Test
  fun extractsPlainYoutubeUrl() {
    assertEquals(
      "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      UrlParser.extractUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
  }

  @Test
  fun extractsUrlFromSharedTextAndTrimsTrailingPunctuation() {
    assertEquals(
      "https://x.com/user/status/123456",
      UrlParser.extractUrl("Смотри видео: https://x.com/user/status/123456!"),
    )
  }

  @Test
  fun returnsNullForInvalidOrNonHttpUrls() {
    assertNull(UrlParser.extractUrl(null))
    assertNull(UrlParser.extractUrl("   "))
    assertNull(UrlParser.extractUrl("просто текст без ссылки"))
    assertNull(UrlParser.extractUrl("ftp://example.com/video.mp4"))
  }

  @Test
  fun normalizesBareDomainsAndLocalHosts() {
    assertEquals("https://vimeo.com/12345", UrlParser.normalizeUserUrl("vimeo.com/12345"))
    assertEquals(
      "http://localhost:8080/video.mp4",
      UrlParser.normalizeUserUrl("localhost:8080/video.mp4"),
    )
    assertEquals(
      "https://example.com/watch?v=1",
      UrlParser.normalizeUserUrl("  https://example.com/watch?v=1  "),
    )
    assertNull(UrlParser.normalizeUserUrl("not a link"))
    assertNull(UrlParser.normalizeUserUrl("ftp://example.com/video.mp4"))
  }

  @Test
  fun resolvesBrowserInputToUrlOrSearch() {
    assertEquals("https://rutube.ru/video/123", UrlParser.resolveBrowserInput("rutube.ru/video/123"))
    assertEquals(
      "https://duckduckgo.com/?q=nature+documentary",
      UrlParser.resolveBrowserInput("nature documentary"),
    )
    assertNull(UrlParser.resolveBrowserInput("   "))
  }

  @Test
  fun detectsPurePlaylistsAndPlaylistHints() {
    assertTrue(UrlParser.isPurePlaylistUrl("https://www.youtube.com/playlist?list=PLabc123"))
    assertTrue(UrlParser.isPurePlaylistUrl("https://rutube.ru/plst/4567"))
    assertTrue(UrlParser.isPurePlaylistUrl("https://soundcloud.com/artist/sets/album"))
    assertTrue(UrlParser.isPurePlaylistUrl("https://open.spotify.com/album/4aawyAB9vmqN3uQ7FjRGTy"))
    assertTrue(UrlParser.isPurePlaylistUrl("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"))
    assertFalse(UrlParser.isPurePlaylistUrl("https://open.spotify.com/track/3n3Ppam7vgaVa1iaRUc9Lp"))
    assertFalse(UrlParser.isPurePlaylistUrl("https://www.youtube.com/watch?v=abc&list=PLabc123"))

    assertTrue(UrlParser.hasPlaylistHint("https://www.youtube.com/watch?v=abc&list=PLabc123"))
    assertFalse(UrlParser.hasPlaylistHint("https://www.youtube.com/watch?v=abc"))
  }
}

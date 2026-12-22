package com.example.videodownloader.ui.player

import androidx.media3.common.MimeTypes
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPlaybackHelperTest {

  private fun media(
    url: String,
    type: DetectedMediaType,
    isDrmProtected: Boolean = false,
    title: String? = null,
    pageUrl: String? = "https://example.com/watch",
    referer: String? = null,
    origin: String? = null,
    userAgent: String? = null,
    ext: String? = null,
  ) =
    DetectedMedia(
      url = url,
      type = type,
      fileName = "clip",
      host = "cdn.example.com",
      title = title,
      pageUrl = pageUrl,
      referer = referer,
      origin = origin,
      userAgent = userAgent,
      extensionHint = ext,
      isDrmProtected = isDrmProtected,
    )

  @Test
  fun canStreamInPlayer_allowsNonDrmStreamsAndBlocksDrmGifAndDocs() {
    assertTrue(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/master.m3u8", DetectedMediaType.HLS)))
    assertTrue(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/manifest.mpd", DetectedMediaType.DASH)))
    assertTrue(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/video.mp4", DetectedMediaType.VIDEO)))
    assertTrue(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/audio.mp3", DetectedMediaType.AUDIO)))
    assertFalse(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/master.m3u8", DetectedMediaType.HLS, isDrmProtected = true)))
    assertFalse(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/anim.gif", DetectedMediaType.GIF)))
    assertFalse(StreamPlaybackHelper.canStreamInPlayer(media("https://cdn.example.com/book.pdf", DetectedMediaType.DOCUMENT)))
  }

  @Test
  fun resolveMimeTypeAndSupportsInAppPlayback_handlesHlsDashAndProgressive() {
    assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlaybackHelper.resolveStreamMimeType(media("https://x.com/stream", DetectedMediaType.HLS)))
    assertEquals(MimeTypes.APPLICATION_MPD, StreamPlaybackHelper.resolveStreamMimeType(media("https://x.com/stream", DetectedMediaType.DASH)))
    assertEquals("video/webm", StreamPlaybackHelper.resolveStreamMimeType(media("https://x.com/a.webm?token=1", DetectedMediaType.VIDEO)))
    assertEquals("audio/mp4", StreamPlaybackHelper.resolveStreamMimeType(media("https://x.com/a.m4a", DetectedMediaType.AUDIO)))

    assertTrue(PlayerFormatHelper.supportsInAppPlayback(MimeTypes.APPLICATION_M3U8))
    assertTrue(PlayerFormatHelper.supportsInAppPlayback("application/vnd.apple.mpegurl"))
    assertTrue(PlayerFormatHelper.supportsInAppPlayback(MimeTypes.APPLICATION_MPD))
  }

  @Test
  fun buildStreamRequest_attachesPrefixTitleHeadersAndUserAgent() {
    val req =
      StreamPlaybackHelper.buildStreamRequest(
        media =
          media(
            url = "https://cdn.example.com/master.m3u8",
            type = DetectedMediaType.HLS,
            title = "Live Stream",
            pageUrl = "https://example.com/page",
            origin = "https://example.com",
          ),
        fallbackTitle = "Fallback",
        fallbackUserAgent = "Mozilla/5.0 Test",
        cookie = "sid=abc",
        nowMs = 123L,
      )
    assertTrue(StreamPlaybackHelper.isStreamItemId(req.item.id))
    assertEquals("Live Stream", req.item.fileName)
    assertEquals(MimeTypes.APPLICATION_M3U8, req.item.mimeType)
    assertEquals("Mozilla/5.0 Test", req.userAgent)
    assertEquals("https://example.com/page", req.headers["Referer"])
    assertEquals("https://example.com", req.headers["Origin"])
    assertEquals("sid=abc", req.headers["Cookie"])

    StreamPlaybackBridge.put(req)
    assertEquals(req, StreamPlaybackBridge.get(req.item.id))
    StreamPlaybackBridge.remove(req.item.id)
    assertNull(StreamPlaybackBridge.get(req.item.id))
  }
}

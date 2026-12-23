package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFormatGuardTest {

  @Test
  fun documentUrl_correctsAudioQualityAndFlags() {
    val input =
      DownloadRequestOptions(
        url = "https://example.com/books/novel.pdf?download=1",
        quality = VideoQuality.AUDIO,
        isDirectAudioFile = true,
        includeSubtitles = true,
        removeSponsors = true,
        embedAudioMetadata = true,
        embedLyrics = true,
        timeRange = DownloadTimeRange(startSeconds = 10, endSeconds = 30),
        allowDirectFallback = false,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertNotNull(result.correctionReason)
    assertEquals(VideoQuality.BEST, result.options.quality)
    assertEquals("pdf", result.options.documentExtension)
    assertFalse(result.options.isDirectAudioFile)
    assertFalse(result.options.isDirectGifFile)
    assertFalse(result.options.includeSubtitles)
    assertFalse(result.options.removeSponsors)
    assertFalse(result.options.embedAudioMetadata)
    assertFalse(result.options.embedLyrics)
    assertNull(result.options.timeRange)
    assertTrue(result.options.allowDirectFallback)
  }

  @Test
  fun epubUrl_alreadyNormalized_notFlaggedAsCorrected() {
    val input =
      DownloadRequestOptions(
        url = "https://example.com/library/guide.EPUB#chapter1",
        quality = VideoQuality.BEST,
        documentExtension = "epub",
        allowDirectFallback = true,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertFalse(result.autoCorrected)
    assertNull(result.correctionReason)
    assertEquals("epub", result.options.documentExtension)
  }

  @Test
  fun directAudioUrl_correctsVideoQualityAndMatchesAudioFormat() {
    val cases =
      listOf(
        "https://cdn.example.com/track.mp3" to AudioFormat.MP3,
        "https://cdn.example.com/book.m4b?token=abc" to AudioFormat.M4A,
        "https://cdn.example.com/voice.opus" to AudioFormat.OPUS,
        "https://cdn.example.com/lossless.flac" to AudioFormat.FLAC,
      )

    for ((url, expectedFormat) in cases) {
      val input =
        DownloadRequestOptions(
          url = url,
          quality = VideoQuality.P720,
          audioFormat = if (expectedFormat == AudioFormat.MP3) AudioFormat.M4A else AudioFormat.MP3,
          includeSubtitles = true,
          removeSponsors = true,
          allowDirectFallback = false,
        )

      val result = DownloadFormatGuard.normalizeAndVerify(input)
      assertTrue("Expected auto-correction for $url", result.autoCorrected)
      assertEquals(VideoQuality.AUDIO, result.options.quality)
      assertEquals(expectedFormat, result.options.audioFormat)
      assertTrue(result.options.isDirectAudioFile)
      assertFalse(result.options.isDirectGifFile)
      assertNull(result.options.documentExtension)
      assertFalse(result.options.includeSubtitles)
      assertFalse(result.options.removeSponsors)
      assertTrue(result.options.allowDirectFallback)
    }
  }

  @Test
  fun directAudioUrl_mismatchedAudioFormatOnly_reportsAutoCorrected() {
    val input =
      DownloadRequestOptions(
        url = "https://cdn.example.com/song.mp3",
        quality = VideoQuality.AUDIO,
        audioFormat = AudioFormat.FLAC,
        isDirectAudioFile = true,
        allowDirectFallback = true,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertEquals(AudioFormat.MP3, result.options.audioFormat)
  }

  @Test
  fun gifUrl_switchesQualityToGif() {
    val input =
      DownloadRequestOptions(
        url = "https://media.example.com/anim.gif?size=full",
        quality = VideoQuality.BEST,
        includeSubtitles = true,
        removeSponsors = true,
        allowDirectFallback = false,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertEquals(VideoQuality.GIF, result.options.quality)
    assertTrue(result.options.isDirectGifFile)
    assertFalse(result.options.isDirectAudioFile)
    assertNull(result.options.documentExtension)
    assertFalse(result.options.includeSubtitles)
    assertFalse(result.options.removeSponsors)
    assertNull(result.options.timeRange)
    assertTrue(result.options.allowDirectFallback)
  }

  @Test
  fun queryBasedGifUrl_forcesGifEvenWhenAudioAndTimeRangeSelected() {
    val input =
      DownloadRequestOptions(
        url = "https://cdn.example.com/media?id=42&format=gif",
        quality = VideoQuality.AUDIO,
        audioFormat = AudioFormat.MP3,
        isDirectAudioFile = true,
        includeSubtitles = true,
        removeSponsors = true,
        timeRange = DownloadTimeRange(startSeconds = 0L, endSeconds = 10L),
        allowDirectFallback = false,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertEquals(VideoQuality.GIF, result.options.quality)
    assertTrue(result.options.isDirectGifFile)
    assertFalse(result.options.isDirectAudioFile)
    assertFalse(result.options.includeSubtitles)
    assertFalse(result.options.removeSponsors)
    assertNull(result.options.timeRange)
    assertTrue(result.options.allowDirectFallback)
  }

  @Test
  fun directMp4Url_clearsStaleFlagsAndPreservesUserQuality() {
    val input =
      DownloadRequestOptions(
        url = "https://cdn.example.com/video/movie.mp4?expires=999",
        quality = VideoQuality.P1080,
        isDirectAudioFile = true,
        isDirectGifFile = false,
        documentExtension = "pdf",
        allowDirectFallback = false,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertEquals(VideoQuality.P1080, result.options.quality)
    assertFalse(result.options.isDirectAudioFile)
    assertFalse(result.options.isDirectGifFile)
    assertNull(result.options.documentExtension)
    assertTrue(result.options.allowDirectFallback)
  }

  @Test
  fun hlsManifestUrl_clearsStaleAudioFlagWithoutForcingDirectFallback() {
    val input =
      DownloadRequestOptions(
        url = "https://cdn.example.com/stream/master.m3u8?auth=xyz",
        quality = VideoQuality.P720,
        isDirectAudioFile = true,
        allowDirectFallback = false,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertTrue(result.autoCorrected)
    assertEquals(VideoQuality.P720, result.options.quality)
    assertFalse(result.options.isDirectAudioFile)
    assertFalse(result.options.allowDirectFallback)
  }

  @Test
  fun regularWatchPage_isPassedThroughUnchanged() {
    val input =
      DownloadRequestOptions(
        url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        quality = VideoQuality.AUDIO,
        audioFormat = AudioFormat.MP3,
        includeSubtitles = true,
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertFalse(result.autoCorrected)
    assertNull(result.correctionReason)
    assertEquals(input, result.options)
  }

  @Test
  fun gifQualityOnFullVideoUrls_autoSwitchesTo720p() {
    val urls =
      listOf(
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "https://cdn.example.com/video/movie.mp4?expires=999",
        "https://cdn.example.com/stream/master.m3u8?auth=xyz",
      )

    for (url in urls) {
      val input = DownloadRequestOptions(url = url, quality = VideoQuality.GIF)
      val result = DownloadFormatGuard.normalizeAndVerify(input)
      assertTrue("Expected auto-correction for $url", result.autoCorrected)
      assertEquals("Expected 720p for $url", VideoQuality.P720, result.options.quality)
      assertFalse(result.options.isDirectGifFile)
      assertNotNull(result.correctionReason)
      assertTrue(DownloadFormatGuard.shouldAutoSwitchFromGif(url, VideoQuality.GIF, hasTimeRange = false))
    }
  }

  @Test
  fun gifQualityWithTimeRangeOnVideo_isPreservedForClipCreation() {
    val input =
      DownloadRequestOptions(
        url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        quality = VideoQuality.GIF,
        timeRange = DownloadTimeRange(startSeconds = 5L, endSeconds = 12L),
      )

    val result = DownloadFormatGuard.normalizeAndVerify(input)
    assertFalse(result.autoCorrected)
    assertEquals(VideoQuality.GIF, result.options.quality)
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif(input.url, VideoQuality.GIF, hasTimeRange = true))
  }

  @Test
  fun shouldAutoSwitchFromGif_ignoresDirectGifAudioAndDocuments() {
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://media.example.com/cat.gif", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://cdn.example.com/media?format=gif", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://tenor.com/view/funny-cat-gif-123456", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://media.tenor.com/abc/cat.mp4", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://giphy.com/gifs/funny-cat-xyz", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://i.imgur.com/abc123.gifv", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://video.twimg.com/tweet_video/abc123.mp4", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://cdn.example.com/uploads/99887766", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://cdn.example.com/song.mp3", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://example.com/book.pdf", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://vk.com/doc12345_67890?hash=abc", VideoQuality.GIF))
    assertFalse(DownloadFormatGuard.shouldAutoSwitchFromGif("https://www.youtube.com/watch?v=abc", VideoQuality.P720))
    assertTrue(DownloadFormatGuard.shouldAutoSwitchFromGif("https://www.youtube.com/watch?v=abc", VideoQuality.GIF))
    assertTrue(DownloadFormatGuard.shouldAutoSwitchFromGif("https://vk.com/video-123_456", VideoQuality.GIF))
    assertTrue(DownloadFormatGuard.shouldAutoSwitchFromGif("https://vkvideo.ru/video-123_456", VideoQuality.GIF))
  }

  @Test
  fun extractOriginFromUrl_handlesPortsAndInvalidUrls() {
    assertEquals("https://example.com", DownloadFormatGuard.extractOriginFromUrl("https://example.com/watch/123?a=b"))
    assertEquals("http://localhost:8080", DownloadFormatGuard.extractOriginFromUrl("http://localhost:8080/embed"))
    assertNull(DownloadFormatGuard.extractOriginFromUrl("javascript:void(0)"))
    assertNull(DownloadFormatGuard.extractOriginFromUrl(null))
  }

  @Test
  fun resolveEmbedHeaders_usesParentPageWhenAvailableAndFallsBackToEmbedUrl() {
    val cookies = mapOf("https://player.cdn" to "sid=1", "https://site.example" to "auth=2")
    val withParent =
      DownloadFormatGuard.resolveEmbedHeaders(
        embedUrl = "https://player.cdn/embed/42",
        parentPageUrl = "https://site.example:8443/movies/42",
        userAgent = "CustomUA/1.0",
        cookiesByUrl = cookies,
      )
    assertEquals("https://site.example:8443/movies/42", withParent.referer)
    assertEquals("https://site.example:8443", withParent.origin)
    assertEquals("CustomUA/1.0", withParent.userAgent)
    assertEquals(cookies, withParent.cookiesByUrl)

    val withoutParent =
      DownloadFormatGuard.resolveEmbedHeaders(
        embedUrl = "https://player.cdn/embed/42",
        parentPageUrl = null,
        userAgent = " ",
        cookiesByUrl = emptyMap(),
      )
    assertEquals("https://player.cdn/embed/42", withoutParent.referer)
    assertEquals("https://player.cdn", withoutParent.origin)
    assertNull(withoutParent.userAgent)
  }

  @Test
  fun isDirectVideoStreamUrl_matchesVideoAndManifestExtensions() {
    assertTrue(DownloadFormatGuard.isDirectVideoStreamUrl("https://cdn.example.com/a.mp4?t=1"))
    assertTrue(DownloadFormatGuard.isDirectVideoStreamUrl("https://cdn.example.com/live/index.m3u8"))
    assertTrue(DownloadFormatGuard.isDirectVideoStreamUrl("https://cdn.example.com/dash/manifest.mpd"))
    assertFalse(DownloadFormatGuard.isDirectVideoStreamUrl("https://player.example.com/embed/123"))
    assertFalse(DownloadFormatGuard.isDirectVideoStreamUrl("https://example.com/book.pdf"))
  }

  @Test
  fun manualOverride_bypassesAutoSwitchAndNormalizesFlags() {
    val videoUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    assertFalse(
      DownloadFormatGuard.shouldAutoSwitchFromGif(
        url = videoUrl,
        quality = VideoQuality.GIF,
        hasTimeRange = false,
        formatOverride = DownloadFormatOverride.FORCE_GIF,
      ),
    )

    val forceGif =
      DownloadFormatGuard.normalizeAndVerify(
        DownloadRequestOptions(
          url = videoUrl,
          quality = VideoQuality.P720,
          formatOverride = DownloadFormatOverride.FORCE_GIF,
          isDirectGifFile = true,
        ),
      )
    assertFalse(forceGif.autoCorrected)
    assertEquals(VideoQuality.GIF, forceGif.options.quality)
    assertEquals(DownloadFormatOverride.FORCE_GIF, forceGif.options.formatOverride)
    assertFalse("Must not mark non-GIF URL as raw direct GIF file", forceGif.options.isDirectGifFile)
    assertTrue(forceGif.options.allowDirectFallback)

    val forceVideo =
      DownloadFormatGuard.normalizeAndVerify(
        DownloadRequestOptions(
          url = "https://media.example.com/cat.gif",
          quality = VideoQuality.GIF,
          isDirectGifFile = true,
          formatOverride = DownloadFormatOverride.FORCE_VIDEO,
        ),
        fallbackVideoQuality = VideoQuality.P1080,
      )
    assertFalse(forceVideo.autoCorrected)
    assertEquals(VideoQuality.P1080, forceVideo.options.quality)
    assertFalse(forceVideo.options.isDirectGifFile)

    val forceAudio =
      DownloadFormatGuard.normalizeAndVerify(
        DownloadRequestOptions(
          url = "https://example.com/video.mp4",
          quality = VideoQuality.P720,
          formatOverride = DownloadFormatOverride.FORCE_AUDIO,
        ),
      )
    assertEquals(VideoQuality.AUDIO, forceAudio.options.quality)
    assertFalse(forceAudio.options.includeSubtitles)

    val forceRaw =
      DownloadFormatGuard.normalizeAndVerify(
        DownloadRequestOptions(
          url = "https://cdn.example.com/blob/999",
          quality = VideoQuality.P720,
          documentExtension = "pdf",
          formatOverride = DownloadFormatOverride.FORCE_RAW,
        ),
      )
    assertTrue(forceRaw.options.allowDirectFallback)
    assertNull(forceRaw.options.documentExtension)
  }
}

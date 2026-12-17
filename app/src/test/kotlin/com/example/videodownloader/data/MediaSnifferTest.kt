package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MediaSnifferTest {
  @Test
  fun detectsHlsDashAndDirectVideoRequestsWithHeaders() {
    val hls =
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/streams/master.m3u8?token=abc",
        method = "GET",
        headers =
          mapOf(
            "Referer" to "https://player.example.com/embed/1",
            "Origin" to "https://player.example.com",
            "User-Agent" to "CustomUA/1.0",
          ),
        pageUrl = "https://site.example.com/watch/1",
        pageTitle = "Sample Movie",
      )
    assertNotNull(hls)
    assertEquals(DetectedMediaType.HLS, hls!!.type)
    assertEquals("master.m3u8", hls.fileName)
    assertEquals("https://player.example.com/embed/1", hls.referer)
    assertEquals("https://player.example.com", hls.origin)
    assertEquals("CustomUA/1.0", hls.userAgent)

    val dash =
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/dash/manifest.mpd",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://site.example.com/watch/1",
        pageTitle = "Sample Movie",
      )
    assertNotNull(dash)
    assertEquals(DetectedMediaType.DASH, dash!!.type)
    assertEquals("https://site.example.com/watch/1", dash.referer)

    val mp4 =
      MediaSniffer.inspectNetworkRequest(
        url = "https://media.example.org/videos/episode_01.mp4",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://example.org/page",
        pageTitle = "Episode 1",
      )
    assertNotNull(mp4)
    assertEquals(DetectedMediaType.VIDEO, mp4!!.type)
    assertEquals("episode_01.mp4", mp4.fileName)
  }

  @Test
  fun ignoresSegmentsRangesTrackersAndStaticAssets() {
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/hls/seg-001.ts",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/dash/chunk_12.m4s",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/dash/init-v1.mp4",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/videoplayback?mime=video%2Fmp4&range=0-65535",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://doubleclick.net/ads/promo.mp4",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/app.js",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/video.mp4",
        method = "POST",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
  }

  @Test
  fun domCandidateSupportsExtensionlessVideoAndRejectsBlobUrls() {
    assertNull(
      MediaSniffer.fromDomCandidate(
        url = "blob:https://example.com/1234",
        mimeType = "video/mp4",
        pageUrl = "https://example.com",
        pageTitle = "Blob",
      ),
    )

    val domVideo =
      MediaSniffer.fromDomCandidate(
        url = "https://example.com/play.php?id=99",
        mimeType = "video/mp4",
        pageUrl = "https://example.com/watch",
        pageTitle = "Watch Video",
        width = 1920,
        height = 1080,
        durationSeconds = 125,
      )
    assertNotNull(domVideo)
    assertEquals(DetectedMediaType.VIDEO, domVideo!!.type)
    assertEquals("1080p", domVideo.qualityLabel)
    assertEquals(125, domVideo.durationSeconds)
  }

  @Test
  fun mergeCandidateDeduplicatesAndEnrichesMetadata() {
    val first =
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/movie.mp4",
        method = "GET",
        headers = mapOf("Referer" to "https://example.com/embed"),
        pageUrl = "https://example.com/watch",
        pageTitle = "Movie",
      )!!
    val second =
      MediaSniffer.fromDomCandidate(
        url = "https://cdn.example.com/movie.mp4",
        mimeType = "video/mp4",
        pageUrl = "https://example.com/watch",
        pageTitle = "Movie",
        width = 1280,
        height = 720,
        durationSeconds = 90,
      )!!

    val merged = MediaSniffer.mergeCandidate(listOf(first), second)
    assertEquals(1, merged.size)
    assertEquals("720p", merged.first().qualityLabel)
    assertEquals(90, merged.first().durationSeconds)
    assertEquals("https://example.com/embed", merged.first().referer)
  }

  @Test
  fun sanitizeFileTitleRemovesUnsafeAndPercentCharacters() {
    assertEquals(
      "100 Working Video Name",
      MediaSniffer.sanitizeFileTitle("  100% Working: Video/Name?  "),
    )
  }

  @Test
  fun filtersTinyDomVideosAndAdMarkersWithoutBlockingRealMovieNames() {
    assertNull(
      MediaSniffer.fromDomCandidate(
        url = "https://cdn.example.com/pixel.mp4",
        mimeType = "video/mp4",
        pageUrl = "https://example.com",
        pageTitle = "Tiny",
        width = 32,
        height = 32,
        durationSeconds = 10,
      ),
    )
    assertNull(
      MediaSniffer.fromDomCandidate(
        url = "https://cdn.example.com/short.mp4",
        mimeType = "video/mp4",
        pageUrl = "https://example.com",
        pageTitle = "Short",
        width = 640,
        height = 360,
        durationSeconds = 1,
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/ads/preroll_123.mp4",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
    assertNotNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/movies/Silent_Hill.mp4",
        method = "GET",
        headers = emptyMap(),
        pageUrl = null,
        pageTitle = null,
      ),
    )
  }

  @Test
  fun rankDetectedMediaPrioritizesStreamsAndLargerFiles() {
    val smallVideo =
      DetectedMedia("https://cdn.example.com/small.mp4", DetectedMediaType.VIDEO, "small.mp4", "cdn.example.com", fileSizeBytes = 500_000L)
    val bigVideo =
      DetectedMedia("https://cdn.example.com/big.mp4", DetectedMediaType.VIDEO, "big.mp4", "cdn.example.com", fileSizeBytes = 50_000_000L)
    val hlsMaster =
      DetectedMedia("https://cdn.example.com/master.m3u8", DetectedMediaType.HLS, "master.m3u8", "cdn.example.com", height = 1080)

    val ranked = MediaSniffer.rankDetectedMedia(listOf(smallVideo, bigVideo, hlsMaster))
    assertEquals(listOf(hlsMaster, bigVideo, smallVideo), ranked)
  }

  @Test
  fun detectsBookAndDocumentLinksFromDomNetworkAndDownloadListener() {
    val domDoc =
      MediaSniffer.fromDomCandidate(
        url = "https://books.example.com/files/dune.pdf",
        mimeType = "application/pdf",
        pageUrl = "https://books.example.com/book/dune",
        pageTitle = "Dune Page",
        linkTitle = "Download Dune (PDF)",
      )
    assertNotNull(domDoc)
    assertEquals(DetectedMediaType.DOCUMENT, domDoc!!.type)
    assertEquals("pdf", domDoc.extensionHint)
    assertEquals("Download Dune (PDF)", domDoc.title)

    val triggered =
      MediaSniffer.fromDownloadTrigger(
        url = "https://library.example.com/get?id=42",
        mimeType = "application/octet-stream",
        contentDisposition = "attachment; filename=\"Master_and_Margarita.epub\"",
        contentLengthBytes = 512_000L,
        pageUrl = "https://library.example.com/book/42",
        pageTitle = "Bulgakov",
        userAgent = "BrowserUA/1.0",
      )
    assertNotNull(triggered)
    assertEquals(DetectedMediaType.DOCUMENT, triggered!!.type)
    assertEquals("Master_and_Margarita.epub", triggered.fileName)
    assertEquals("Master_and_Margarita", triggered.title)
    assertEquals("epub", triggered.extensionHint)
    assertEquals(512_000L, triggered.fileSizeBytes)

    val fb2 =
      MediaSniffer.inspectNetworkRequest(
        url = "https://lib.example.org/dl/story.fb2",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://lib.example.org/1",
        pageTitle = "Story",
      )
    assertNotNull(fb2)
    assertEquals(DetectedMediaType.DOCUMENT, fb2!!.type)
    assertEquals("fb2", fb2.extensionHint)

    val cbz =
      MediaSniffer.inspectNetworkRequest(
        url = "https://manga.example.org/chapter_1.cbz",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://manga.example.org/1",
        pageTitle = "Ch1",
      )
    assertNotNull(cbz)
    assertEquals(DetectedMediaType.DOCUMENT, cbz!!.type)
    assertEquals("cbz", cbz.extensionHint)
  }

  @Test
  fun detectsAudiobookTracksFromNetworkDomAndDownloadTrigger() {
    val netMp3 =
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.audiobooks.org/books/dune_01.mp3",
        method = "GET",
        headers = mapOf("Referer" to "https://audiobooks.org/dune"),
        pageUrl = "https://audiobooks.org/dune",
        pageTitle = "Dune Audiobook",
      )
    assertNotNull(netMp3)
    assertEquals(DetectedMediaType.AUDIO, netMp3!!.type)
    assertEquals("mp3", netMp3.extensionHint)

    val domAudio =
      MediaSniffer.fromDomCandidate(
        url = "https://cdn.audiobooks.org/player/stream?id=7",
        mimeType = "audio/mpeg",
        pageUrl = "https://audiobooks.org/dune",
        pageTitle = "Dune Audiobook",
        durationSeconds = 950,
        linkTitle = "Chapter 1: Caladan",
      )
    assertNotNull(domAudio)
    assertEquals(DetectedMediaType.AUDIO, domAudio!!.type)
    assertEquals("Chapter 1: Caladan", domAudio.title)
    assertEquals(950, domAudio.durationSeconds)

    val triggeredM4b =
      MediaSniffer.fromDownloadTrigger(
        url = "https://audiobooks.org/get?file=9",
        mimeType = "application/octet-stream",
        contentDisposition = "attachment; filename=\"Sherlock_Holmes.m4b\"",
        contentLengthBytes = 42_000_000L,
        pageUrl = "https://audiobooks.org/sherlock",
        pageTitle = "Sherlock",
        userAgent = "BrowserUA",
      )
    assertNotNull(triggeredM4b)
    assertEquals(DetectedMediaType.AUDIO, triggeredM4b!!.type)
    assertEquals("m4b", triggeredM4b.extensionHint)
    assertEquals("Sherlock_Holmes.m4b", triggeredM4b.fileName)
  }

  @Test
  fun ignoresHlsAudioSegmentsAndMidStreamRangesWhileKeepingInitialVideoRange() {
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/hls/audio_00001.aac",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Movie",
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/dash/seg-12-v1-a1.m4a",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Movie",
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/dash/init-a1.m4a",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Movie",
      ),
    )
    assertNull(
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/movie.mp4",
        method = "GET",
        headers = mapOf("Range" to "bytes=65536-131071"),
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Movie",
      ),
    )

    val initialVideo =
      MediaSniffer.inspectNetworkRequest(
        url = "https://cdn.example.com/movie.mp4",
        method = "GET",
        headers = mapOf("Range" to "bytes=0-"),
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Movie",
      )
    assertNotNull(initialVideo)
    assertEquals(DetectedMediaType.VIDEO, initialVideo!!.type)

    val oggVideo =
      MediaSniffer.fromDomCandidate(
        url = "https://cdn.example.com/clip.ogg",
        mimeType = "video/ogg",
        pageUrl = "https://video.example.com/watch",
        pageTitle = "Ogg Video",
      )
    assertNotNull(oggVideo)
    assertEquals(DetectedMediaType.VIDEO, oggVideo!!.type)
  }
}

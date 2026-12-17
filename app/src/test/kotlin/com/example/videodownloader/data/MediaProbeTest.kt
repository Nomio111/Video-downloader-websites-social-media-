package com.example.videodownloader.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MediaProbeTest {
  private lateinit var server: HttpServer
  private var baseUrl: String = ""

  @Before
  fun setUp() {
    server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/tiny.mp4") { ex ->
      val body = ByteArray(2048)
      ex.responseHeaders.add("Content-Type", "video/mp4")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/real.mp4") { ex ->
      val total = 320 * 1024L
      ex.responseHeaders.add("Content-Type", "video/mp4")
      ex.responseHeaders.add("Content-Range", "bytes 0-0/$total")
      ex.sendResponseHeaders(206, 1L)
      ex.responseBody.use { it.write(byteArrayOf(0)) }
    }
    server.createContext("/html.mp4") { ex ->
      val body = "<html>Not a video</html>".toByteArray()
      ex.responseHeaders.add("Content-Type", "text/html")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/blank.m3u8") { ex ->
      val body =
        """
        #EXTM3U
        #EXT-X-TARGETDURATION:1
        #EXTINF:1.0,
        blank.ts
        #EXT-X-ENDLIST
        """.trimIndent().toByteArray()
      ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/subs.m3u8") { ex ->
      val body =
        """
        #EXTM3U
        #EXTINF:10.0,
        part1.vtt
        #EXT-X-ENDLIST
        """.trimIndent().toByteArray()
      ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/master.m3u8") { ex ->
      val body =
        """
        #EXTM3U
        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="Eng",URI="audio.m3u8"
        #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080
        video_1080.m3u8
        """.trimIndent().toByteArray()
      ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/video_1080.m3u8") { ex ->
      val body =
        """
        #EXTM3U
        #EXT-X-TARGETDURATION:10
        #EXTINF:10.0,
        seg0.ts
        #EXTINF:15.0,
        seg1.ts
        #EXT-X-ENDLIST
        """.trimIndent().toByteArray()
      ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.createContext("/book.epub") { ex ->
      val body = ByteArray(16 * 1024) { 0x50 }
      ex.responseHeaders.add("Content-Type", "application/epub+zip")
      ex.responseHeaders.add("Content-Disposition", "attachment; filename=\"VerifiedBook.epub\"")
      ex.responseHeaders.add("Content-Length", body.size.toString())
      if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
        ex.sendResponseHeaders(200, -1)
      } else {
        ex.sendResponseHeaders(200, body.size.toLong())
        ex.responseBody.use { it.write(body) }
      }
    }
    server.createContext("/fake_doc.pdf") { ex ->
      val body = "<html><body>Please login</body></html>".toByteArray()
      ex.responseHeaders.add("Content-Type", "text/html")
      if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
        ex.sendResponseHeaders(200, -1)
      } else {
        ex.sendResponseHeaders(200, body.size.toLong())
        ex.responseBody.use { it.write(body) }
      }
    }
    server.createContext("/chapter01.mp3") { ex ->
      val body = ByteArray(128 * 1024) { 0x49 }
      ex.responseHeaders.add("Content-Type", "audio/mpeg")
      ex.responseHeaders.add("Content-Disposition", "attachment; filename=\"Dune_Ch1.mp3\"")
      ex.responseHeaders.add("Content-Length", body.size.toString())
      if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
        ex.sendResponseHeaders(200, -1)
      } else {
        ex.sendResponseHeaders(200, body.size.toLong())
        ex.responseBody.use { it.write(body) }
      }
    }
    server.createContext("/click.mp3") { ex ->
      val body = ByteArray(4 * 1024) { 0x01 }
      ex.responseHeaders.add("Content-Type", "audio/mpeg")
      ex.responseHeaders.add("Content-Length", body.size.toString())
      if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
        ex.sendResponseHeaders(200, -1)
      } else {
        ex.sendResponseHeaders(200, body.size.toLong())
        ex.responseBody.use { it.write(body) }
      }
    }
    server.createContext("/valid.gif") { ex ->
      val gifBytes = buildFakeGifBytes(width = 320, height = 240, totalSize = 12 * 1024)
      ex.responseHeaders.add("Content-Type", "image/gif")
      ex.responseHeaders.add("Content-Disposition", "inline; filename=\"Cat_Bounce.gif\"")
      val slice = gifBytes.copyOfRange(0, 32)
      ex.responseHeaders.add("Content-Range", "bytes 0-31/${gifBytes.size}")
      ex.sendResponseHeaders(206, slice.size.toLong())
      ex.responseBody.use { it.write(slice) }
    }
    server.createContext("/tracker_pixel.gif") { ex ->
      val gifBytes = buildFakeGifBytes(width = 1, height = 1, totalSize = 43)
      ex.responseHeaders.add("Content-Type", "image/gif")
      ex.sendResponseHeaders(200, gifBytes.size.toLong())
      ex.responseBody.use { it.write(gifBytes) }
    }
    server.createContext("/small_icon.gif") { ex ->
      val gifBytes = buildFakeGifBytes(width = 32, height = 32, totalSize = 6 * 1024)
      ex.responseHeaders.add("Content-Type", "image/gif")
      ex.responseHeaders.add("Content-Range", "bytes 0-31/${gifBytes.size}")
      ex.sendResponseHeaders(206, 32L)
      ex.responseBody.use { it.write(gifBytes.copyOfRange(0, 32)) }
    }
    server.createContext("/fake_gif.gif") { ex ->
      val body = "<html>Not a GIF</html>".toByteArray()
      ex.responseHeaders.add("Content-Type", "text/html")
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    server.start()
    baseUrl = "http://127.0.0.1:${server.address.port}"
  }

  @After
  fun tearDown() {
    server.stop(0)
  }

  @Test
  fun rejectsTinyHtmlAndBlankStubsAndAcceptsRealVideo() = runTest {
    val probeClient = HttpMediaProbeClient()

    val tiny =
      probeClient.probe(
        DetectedMedia("$baseUrl/tiny.mp4", DetectedMediaType.VIDEO, "tiny.mp4", "127.0.0.1"),
      )
    assertTrue(tiny is ProbeOutcome.Rejected)

    val html =
      probeClient.probe(
        DetectedMedia("$baseUrl/html.mp4", DetectedMediaType.VIDEO, "html.mp4", "127.0.0.1"),
      )
    assertTrue(html is ProbeOutcome.Rejected)

    val blankHls =
      probeClient.probe(
        DetectedMedia("$baseUrl/blank.m3u8", DetectedMediaType.HLS, "blank.m3u8", "127.0.0.1"),
      )
    assertTrue(blankHls is ProbeOutcome.Rejected)

    val subsHls =
      probeClient.probe(
        DetectedMedia("$baseUrl/subs.m3u8", DetectedMediaType.HLS, "subs.m3u8", "127.0.0.1"),
      )
    assertTrue(subsHls is ProbeOutcome.Rejected)

    val realVideo =
      probeClient.probe(
        DetectedMedia("$baseUrl/real.mp4", DetectedMediaType.VIDEO, "real.mp4", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(320 * 1024L, realVideo.media.fileSizeBytes)

    val masterHls =
      probeClient.probe(
        DetectedMedia("$baseUrl/master.m3u8", DetectedMediaType.HLS, "master.m3u8", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(1080, masterHls.media.height)
    assertEquals(25, masterHls.media.durationSeconds)
    assertTrue("$baseUrl/video_1080.m3u8" in masterHls.suppressedChildUrls)
    assertTrue("$baseUrl/audio.m3u8" in masterHls.suppressedChildUrls)
  }

  @Test
  fun metadataExtractorEnrichesMp4ResolutionAndRejectsTinyStubs() = runTest {
    val enrichingClient =
      HttpMediaProbeClient(
        metadataExtractor = { _, _ ->
          ProbedVideoMetadata(width = 640, height = 360, durationSeconds = 180)
        },
      )
    val enriched =
      enrichingClient.probe(
        DetectedMedia("$baseUrl/real.mp4", DetectedMediaType.VIDEO, "real.mp4", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(360, enriched.media.height)
    assertEquals(180, enriched.media.durationSeconds)

    val pixelRejectingClient =
      HttpMediaProbeClient(
        metadataExtractor = { _, _ ->
          ProbedVideoMetadata(width = 32, height = 32, durationSeconds = 5)
        },
      )
    val rejected =
      pixelRejectingClient.probe(
        DetectedMedia("$baseUrl/real.mp4", DetectedMediaType.VIDEO, "real.mp4", "127.0.0.1"),
      )
    assertTrue(rejected is ProbeOutcome.Rejected)
  }

  @Test
  fun verifiesValidBookDocumentAndRejectsHtmlErrorPage() = runTest {
    val probeClient = HttpMediaProbeClient()

    val validBook =
      probeClient.probe(
        DetectedMedia("$baseUrl/book.epub", DetectedMediaType.DOCUMENT, "book.epub", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(DetectedMediaType.DOCUMENT, validBook.media.type)
    assertEquals("VerifiedBook.epub", validBook.media.fileName)
    assertEquals("epub", validBook.media.extensionHint)
    assertEquals(16L * 1024L, validBook.media.fileSizeBytes)

    val htmlFake =
      probeClient.probe(
        DetectedMedia("$baseUrl/fake_doc.pdf", DetectedMediaType.DOCUMENT, "fake_doc.pdf", "127.0.0.1"),
      )
    assertTrue(htmlFake is ProbeOutcome.Rejected)
  }

  @Test
  fun verifiesAudiobookAudioTracksAndRejectsTinyUiSounds() = runTest {
    val probeClient = HttpMediaProbeClient()

    val validAudio =
      probeClient.probe(
        DetectedMedia("$baseUrl/chapter01.mp3", DetectedMediaType.AUDIO, "chapter01.mp3", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(DetectedMediaType.AUDIO, validAudio.media.type)
    assertEquals("Dune_Ch1.mp3", validAudio.media.fileName)
    assertEquals("mp3", validAudio.media.extensionHint)
    assertEquals(128L * 1024L, validAudio.media.fileSizeBytes)

    val tinyUiSound =
      probeClient.probe(
        DetectedMedia("$baseUrl/click.mp3", DetectedMediaType.AUDIO, "click.mp3", "127.0.0.1"),
      )
    assertTrue(tinyUiSound is ProbeOutcome.Rejected)
  }

  @Test
  fun verifiesValidAnimatedGifAndRejectsTrackersSmallIconsAndHtml() = runTest {
    val probeClient = HttpMediaProbeClient()

    val validGif =
      probeClient.probe(
        DetectedMedia("$baseUrl/valid.gif", DetectedMediaType.GIF, "valid.gif", "127.0.0.1"),
      ) as ProbeOutcome.Verified
    assertEquals(DetectedMediaType.GIF, validGif.media.type)
    assertEquals("Cat_Bounce.gif", validGif.media.fileName)
    assertEquals(320, validGif.media.width)
    assertEquals(240, validGif.media.height)
    assertEquals(12L * 1024L, validGif.media.fileSizeBytes)

    assertTrue(
      probeClient.probe(
        DetectedMedia("$baseUrl/tracker_pixel.gif", DetectedMediaType.GIF, "tracker_pixel.gif", "127.0.0.1"),
      ) is ProbeOutcome.Rejected,
    )
    assertTrue(
      probeClient.probe(
        DetectedMedia("$baseUrl/small_icon.gif", DetectedMediaType.GIF, "small_icon.gif", "127.0.0.1"),
      ) is ProbeOutcome.Rejected,
    )
    assertTrue(
      probeClient.probe(
        DetectedMedia("$baseUrl/fake_gif.gif", DetectedMediaType.GIF, "fake_gif.gif", "127.0.0.1"),
      ) is ProbeOutcome.Rejected,
    )
  }

  private fun buildFakeGifBytes(width: Int, height: Int, totalSize: Int): ByteArray {
    val bytes = ByteArray(totalSize.coerceAtLeast(10))
    val header = "GIF89a".toByteArray(Charsets.US_ASCII)
    System.arraycopy(header, 0, bytes, 0, header.size)
    bytes[6] = (width and 0xFF).toByte()
    bytes[7] = ((width shr 8) and 0xFF).toByte()
    bytes[8] = (height and 0xFF).toByte()
    bytes[9] = ((height shr 8) and 0xFF).toByte()
    return bytes
  }
}

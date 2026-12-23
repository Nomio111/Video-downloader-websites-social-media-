package com.example.videodownloader.data

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class DirectMediaDownloaderTest {
  private lateinit var server: HttpServer
  private lateinit var tempDir: File
  private lateinit var payload: ByteArray
  private val observedRanges = mutableListOf<String?>()

  @Before
  fun setUp() {
    tempDir = Files.createTempDirectory("direct_dl_test").toFile()
    payload = ByteArray(512 * 1024) { idx -> (idx % 251).toByte() }
    observedRanges.clear()

    server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/movie.mp4") { ex ->
      val rangeHeader = ex.requestHeaders.getFirst("Range")
      observedRanges += rangeHeader
      val start =
        rangeHeader
          ?.removePrefix("bytes=")
          ?.substringBefore('-')
          ?.toLongOrNull()
          ?.toInt()
          ?.coerceIn(0, payload.size)
          ?: 0

      if (rangeHeader != null && start > 0) {
        val slice = payload.copyOfRange(start, payload.size)
        ex.responseHeaders.add("Content-Type", "video/mp4")
        ex.responseHeaders.add("Content-Range", "bytes $start-${payload.size - 1}/${payload.size}")
        ex.sendResponseHeaders(206, slice.size.toLong())
        ex.responseBody.use { out ->
          var pos = 0
          while (pos < slice.size) {
            val len = minOf(32 * 1024, slice.size - pos)
            out.write(slice, pos, len)
            out.flush()
            pos += len
          }
        }
      } else {
        ex.responseHeaders.add("Content-Type", "video/mp4")
        ex.sendResponseHeaders(200, payload.size.toLong())
        ex.responseBody.use { out ->
          var pos = 0
          while (pos < payload.size) {
            val len = minOf(32 * 1024, payload.size - pos)
            out.write(payload, pos, len)
            out.flush()
            Thread.sleep(20)
            pos += len
          }
        }
      }
    }
    server.createContext("/book_ch01.m4b") { ex ->
      val audioBytes = ByteArray(1024) { 0x41 }
      ex.responseHeaders.add("Content-Type", "audio/mp4")
      ex.sendResponseHeaders(200, audioBytes.size.toLong())
      ex.responseBody.use { it.write(audioBytes) }
    }
    server.createContext("/anim") { ex ->
      val gifBytes = "GIF89a".toByteArray(Charsets.US_ASCII) + ByteArray(512) { 0x20 }
      ex.responseHeaders.add("Content-Type", "image/gif")
      ex.sendResponseHeaders(200, gifBytes.size.toLong())
      ex.responseBody.use { it.write(gifBytes) }
    }
    server.start()
  }

  @After
  fun tearDown() {
    server.stop(0)
    tempDir.deleteRecursively()
  }

  @Test
  fun pausesAndResumesViaHttpRangeProducingExactFile() {
    val url = "http://127.0.0.1:${server.address.port}/movie.mp4"
    val options = DownloadRequestOptions(url = url, quality = VideoQuality.P720, customTitle = "Test Movie")
    val paused = AtomicBoolean(false)
    val connRef = AtomicReference<java.net.HttpURLConnection?>(null)

    try {
      DirectMediaDownloader.download(
        options = options,
        outputDir = tempDir,
        isPaused = { paused.get() },
        isCancelled = { false },
        activeConnectionRef = connRef,
        onProgress = { progress ->
          if (progress.percent >= 10f) {
            paused.set(true)
          }
        },
      )
      fail("Expected DownloadPausedException")
    } catch (_: DownloadPausedException) {
      // Expected
    }

    val partFile = tempDir.listFiles()?.firstOrNull { it.name.endsWith(".direct.part") }
    assertTrue("Partial file should be kept on pause", partFile != null && partFile.length() > 0L)
    val partialSize = partFile!!.length()
    assertTrue(partialSize < payload.size)

    paused.set(false)
    val finalFile =
      DirectMediaDownloader.download(
        options = options,
        outputDir = tempDir,
        isPaused = { false },
        isCancelled = { false },
        activeConnectionRef = connRef,
        onProgress = {},
      )

    assertEquals("bytes=$partialSize-", observedRanges.last())
    assertEquals(payload.size.toLong(), finalFile.length())
    assertArrayEquals(payload, finalFile.readBytes())
    assertTrue(tempDir.listFiles()?.none { it.name.endsWith(".direct.part") } == true)
  }

  @Test
  fun downloadsDirectAudiobookFilePreservingM4bExtension() {
    val url = "http://127.0.0.1:${server.address.port}/book_ch01.m4b"
    val options =
      DownloadRequestOptions(
        url = url,
        quality = VideoQuality.AUDIO,
        customTitle = "Dune - 01 Chapter",
        allowDirectFallback = true,
        isDirectAudioFile = true,
      )
    val result =
      DirectMediaDownloader.download(
        options = options,
        outputDir = tempDir,
        isPaused = { false },
        isCancelled = { false },
        activeConnectionRef = AtomicReference(null),
        onProgress = {},
      )
    assertEquals("Dune_-_01_Chapter.m4b", result.name)
    assertEquals(1024L, result.length())
  }

  @Test
  fun sniffExtensionFromBytes_detectsCommonMediaFormats() {
    assertEquals("gif", DirectMediaDownloader.sniffExtensionFromBytes("GIF89a\u0001\u0000".toByteArray(Charsets.US_ASCII)))
    assertEquals("gif", DirectMediaDownloader.sniffExtensionFromBytes("GIF87a\u0001\u0000".toByteArray(Charsets.US_ASCII)))
    assertEquals(
      "mp4",
      DirectMediaDownloader.sniffExtensionFromBytes(byteArrayOf(0, 0, 0, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())),
    )
    assertEquals("webm", DirectMediaDownloader.sniffExtensionFromBytes(byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())))
    assertEquals("flac", DirectMediaDownloader.sniffExtensionFromBytes("fLaC\u0000\u0000\u0000\u0022".toByteArray(Charsets.US_ASCII)))
    assertEquals("ogg", DirectMediaDownloader.sniffExtensionFromBytes("OggS\u0000\u0002".toByteArray(Charsets.US_ASCII)))
    assertEquals("mp3", DirectMediaDownloader.sniffExtensionFromBytes("ID3\u0004\u0000".toByteArray(Charsets.US_ASCII)))
    assertEquals("wav", DirectMediaDownloader.sniffExtensionFromBytes("RIFF\u0000\u0000\u0000\u0000WAVE".toByteArray(Charsets.US_ASCII)))
    assertEquals(null, DirectMediaDownloader.sniffExtensionFromBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04)))
  }

  @Test
  fun downloadsDirectGifPreservingGifExtension() {
    val url = "http://127.0.0.1:${server.address.port}/anim"
    val options =
      DownloadRequestOptions(
        url = url,
        quality = VideoQuality.GIF,
        customTitle = "Funny Cat",
        allowDirectFallback = true,
        isDirectGifFile = true,
      )
    val result =
      DirectMediaDownloader.download(
        options = options,
        outputDir = tempDir,
        isPaused = { false },
        isCancelled = { false },
        activeConnectionRef = AtomicReference(null),
        onProgress = {},
      )
    assertEquals("Funny_Cat.gif", result.name)
    assertTrue(result.length() > 6L)
  }
}

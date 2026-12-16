package com.example.videodownloader.data

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookDocumentDownloaderTest {
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun packPagesAsCbzCreatesValidOrderedComicArchive() {
    val pagesDir = tempFolder.newFolder("pages")
    val p1 = File(pagesDir, "001.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
    val p2 = File(pagesDir, "002.png").apply { writeBytes(byteArrayOf(5, 6, 7, 8, 9)) }
    val outCbz = File(tempFolder.root, "Chainsaw_Man_Ch1.cbz")

    BookDocumentDownloader.packPagesAsCbz(listOf(p1, p2), outCbz)

    assertTrue(outCbz.isFile)
    ZipFile(outCbz).use { zip ->
      val entries = zip.entries().toList().map { it.name }
      assertEquals(listOf("001.jpg", "002.png"), entries)
      assertEquals(4, zip.getInputStream(zip.getEntry("001.jpg")).readBytes().size)
      assertEquals(5, zip.getInputStream(zip.getEntry("002.png")).readBytes().size)
    }
  }

  @Test
  fun downloadDirectDocumentSendsCookiesRefererUserAgentAndUsesExtension() {
    var capturedCookie: String? = null
    var capturedReferer: String? = null
    var capturedUa: String? = null
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/download") { ex ->
      capturedCookie = ex.requestHeaders.getFirst("Cookie")
      capturedReferer = ex.requestHeaders.getFirst("Referer")
      capturedUa = ex.requestHeaders.getFirst("User-Agent")
      val payload = "PK\u0003\u0004epub-content".toByteArray()
      ex.responseHeaders.add("Content-Type", "application/epub+zip")
      ex.sendResponseHeaders(200, payload.size.toLong())
      ex.responseBody.use { it.write(payload) }
    }
    server.start()
    try {
      val baseUrl = "http://127.0.0.1:${server.address.port}"
      val targetUrl = "$baseUrl/download?id=99"
      val outDir = tempFolder.newFolder("out")
      val result =
        BookDocumentDownloader.download(
          options =
            DownloadRequestOptions(
              url = targetUrl,
              quality = VideoQuality.BEST,
              customTitle = "Browser Book",
              pageUrl = "$baseUrl/book/99",
              headers =
                DownloadHttpHeaders(
                  referer = "$baseUrl/book/99",
                  userAgent = "CustomBrowserUA/2.0",
                  cookiesByUrl = mapOf(targetUrl to "sid=42; theme=dark"),
                ),
              documentExtension = "epub",
            ),
          outputDir = outDir,
          isPaused = { false },
          isCancelled = { false },
          activeConnectionRef = AtomicReference(null),
          onProgress = {},
        )

      assertEquals("Browser_Book.epub", result.name)
      assertTrue(result.isFile && result.length() > 0L)
      assertEquals("sid=42; theme=dark", capturedCookie)
      assertEquals("$baseUrl/book/99", capturedReferer)
      assertEquals("CustomBrowserUA/2.0", capturedUa)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun downloadMangaChaptersBundlePacksOrderedUniquePagesIntoSingleCbzVolume() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/p1.jpg") { ex ->
      val b = byteArrayOf(1, 2, 3)
      ex.sendResponseHeaders(200, b.size.toLong())
      ex.responseBody.use { it.write(b) }
    }
    server.createContext("/p2.png") { ex ->
      val b = byteArrayOf(4, 5, 6, 7)
      ex.sendResponseHeaders(200, b.size.toLong())
      ex.responseBody.use { it.write(b) }
    }
    server.createContext("/p3.jpg") { ex ->
      val b = byteArrayOf(8, 9)
      ex.sendResponseHeaders(200, b.size.toLong())
      ex.responseBody.use { it.write(b) }
    }
    server.start()
    try {
      val baseUrl = "http://127.0.0.1:${server.address.port}"
      val outDir = tempFolder.newFolder("bundle_out")
      val result =
        BookDocumentDownloader.download(
          options =
            DownloadRequestOptions(
              url = BookJsonParser.buildMangaBundleUrl("md1", listOf("ch1", "ch2")),
              quality = VideoQuality.BEST,
              customTitle = "Chainsaw Man (Ch 1-2) [RU]",
              preferredBookFormat = BookFormat.CBZ,
            ),
          outputDir = outDir,
          isPaused = { false },
          isCancelled = { false },
          activeConnectionRef = AtomicReference(null),
          onProgress = {},
          mangaPageLoader = { chapterId ->
            when (chapterId) {
              "ch1" -> MangaPageSet(listOf("$baseUrl/p1.jpg", "$baseUrl/p2.png"))
              "ch2" -> MangaPageSet(listOf("$baseUrl/p3.jpg"))
              else -> null
            }
          },
        )

      assertEquals("Chainsaw_Man_(Ch_1-2)_[RU].cbz", result.name)
      assertTrue(result.isFile)
      ZipFile(result).use { zip ->
        val names = zip.entries().toList().map { it.name }
        assertEquals(listOf("ch001_001.jpg", "ch001_002.png", "ch002_001.jpg"), names)
        assertEquals(3, zip.getInputStream(zip.getEntry("ch001_001.jpg")).readBytes().size)
        assertEquals(4, zip.getInputStream(zip.getEntry("ch001_002.png")).readBytes().size)
        assertEquals(2, zip.getInputStream(zip.getEntry("ch002_001.jpg")).readBytes().size)
      }
    } finally {
      server.stop(0)
    }
  }
}

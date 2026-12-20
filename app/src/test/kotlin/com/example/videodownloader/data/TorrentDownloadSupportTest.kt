package com.example.videodownloader.data

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TorrentDownloadSupportTest {
  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun formatGuardAndBookTarget_recognizeTorrentUrls() {
    val url = "https://archive.org/download/night_of_the_living_dead/night_of_the_living_dead_archive.torrent?dl=1"
    assertEquals("torrent", DownloadFormatGuard.extractPathExtension(url))
    assertTrue(BookJsonParser.isBookOrMangaTarget(url))

    val checked =
      DownloadFormatGuard.normalizeAndVerify(
        DownloadRequestOptions(
          url = url,
          quality = VideoQuality.P1080,
          includeSubtitles = true,
          allowDirectFallback = false,
        ),
      )
    assertTrue(checked.autoCorrected)
    assertEquals(VideoQuality.BEST, checked.options.quality)
    assertEquals("torrent", checked.options.documentExtension)
    assertTrue(checked.options.allowDirectFallback)
  }

  @Test
  fun mediaSnifferAndFolderHelper_detectTorrentFilesAndMime() {
    val fromNet =
      MediaSniffer.inspectNetworkRequest(
        url = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso.torrent",
        method = "GET",
        headers = emptyMap(),
        pageUrl = "https://releases.ubuntu.com/24.04/",
        pageTitle = "Ubuntu Releases",
      )
    assertNotNull(fromNet)
    assertEquals(DetectedMediaType.DOCUMENT, fromNet!!.type)
    assertEquals("torrent", fromNet.extensionHint)

    val fromTrigger =
      MediaSniffer.fromDownloadTrigger(
        url = "https://example.org/get?id=123",
        mimeType = "application/x-bittorrent",
        contentDisposition = "attachment; filename=\"classic_film.torrent\"",
        contentLengthBytes = 512L,
        pageUrl = "https://example.org/",
        pageTitle = "Classic Film",
        userAgent = null,
      )
    assertNotNull(fromTrigger)
    assertEquals(DetectedMediaType.DOCUMENT, fromTrigger!!.type)
    assertEquals("torrent", fromTrigger.extensionHint)

    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("classic_film.torrent", "application/x-bittorrent", 512L))
    assertTrue(DownloadFolderHelper.isVisibleMediaDocument("classic_film.torrent", null, 512L))
  }

  @Test
  fun bookDocumentDownloader_downloadsSmallTorrentFileWithPreservedFilename() {
    val payload = "d8:announce26:https://tracker.example/an4:infod4:name8:test.mp4ee".toByteArray(Charsets.US_ASCII)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/files/ubuntu_linux.torrent") { exchange ->
      exchange.responseHeaders.add("Content-Type", "application/x-bittorrent")
      exchange.sendResponseHeaders(200, payload.size.toLong())
      exchange.responseBody.use { it.write(payload) }
    }
    server.start()
    try {
      val port = server.address.port
      val outDir: File = tempFolder.newFolder("torrent_out")
      val result =
        BookDocumentDownloader.download(
          options =
            DownloadRequestOptions(
              url = "http://127.0.0.1:$port/files/ubuntu_linux.torrent",
              quality = VideoQuality.BEST,
              documentExtension = "torrent",
            ),
          outputDir = outDir,
          isPaused = { false },
          isCancelled = { false },
          activeConnectionRef = AtomicReference(null),
          onProgress = {},
        )
      assertTrue(result.isFile)
      assertEquals("ubuntu_linux.torrent", result.name)
      assertEquals(payload.size.toLong(), result.length())
    } finally {
      server.stop(0)
    }
  }
}

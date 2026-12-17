package com.example.videodownloader.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserDomScannerTest {
  @Test
  fun parsesMediaAndEmbedFramesFilteringAdAndCaptchaIframes() {
    val pageUrl = "https://movies.example.com/watch/10"
    val rawJsResult =
      """"[{\"kind\":\"media\",\"url\":\"https://cdn.example.com/movie.mp4\",\"mime\":\"video/mp4\",\"width\":1280,\"height\":720,\"duration\":120,\"autoLoopMuted\":0,\"adHint\":0},{\"kind\":\"iframe\",\"url\":\"https://unknown-widget.example.org/frame\",\"width\":400,\"height\":300},{\"kind\":\"iframe\",\"url\":\"https://rutube.ru/play/embed/abc123\",\"width\":640,\"height\":360},{\"kind\":\"iframe\",\"url\":\"https://pagead2.googlesyndication.com/pagead/ads\",\"width\":300,\"height\":250},{\"kind\":\"iframe\",\"url\":\"https://www.google.com/recaptcha/api2/anchor\",\"width\":300,\"height\":80},{\"kind\":\"iframe\",\"url\":\"https://movies.example.com/watch/10\",\"width\":640,\"height\":360}]""""

    val output = BrowserDomScanner.parseScanOutput(rawJsResult, pageUrl)

    assertEquals(1, output.media.size)
    assertEquals("https://cdn.example.com/movie.mp4", output.media.single().url)
    assertEquals(720, output.media.single().height)

    // Ad network, recaptcha, and self-page iframe must be excluded; known video player ranks first.
    assertEquals(2, output.embeds.size)
    assertEquals("https://rutube.ru/play/embed/abc123", output.embeds.first().url)
    assertEquals("https://unknown-widget.example.org/frame", output.embeds[1].url)
    assertFalse(output.embeds.any { it.url.contains("googlesyndication") })
    assertFalse(output.embeds.any { it.url.contains("recaptcha") })
    assertFalse(output.embeds.any { it.url == pageUrl })
  }

  @Test
  fun extractionScriptTraversesShadowRootsAndNestedIframes() {
    val script = BrowserDomScanner.extractionScript
    assertTrue(script.contains("shadowRoot"))
    assertTrue(script.contains("iframe, frame"))
    assertTrue(script.contains("walkRoot(childDoc"))
    assertTrue(script.contains("inferDocumentMime"))
    assertTrue(script.contains("inferAudioMime"))
    assertTrue(script.contains("inferGifMime"))
    assertTrue(script.contains("querySelectorAll('audio')"))
    assertTrue(script.contains("querySelectorAll('img')"))
    assertTrue(script.contains("epub"))
    assertTrue(script.contains("fb2"))
    assertTrue(script.contains("cbz"))
    assertTrue(script.indexOf("iframe, frame") < script.indexOf("querySelectorAll('audio')"))
    assertTrue(script.indexOf("iframe, frame") < script.indexOf("querySelectorAll('img')"))
    assertTrue(script.indexOf("iframe, frame") < script.indexOf("a[href]"))
  }

  @Test
  fun convertsScannedDocumentAnchorCandidatesWithTitle() {
    val pageUrl = "https://books.example.com/item/1"
    val rawJsResult =
      """"[{\"kind\":\"media\",\"url\":\"https://books.example.com/dl/crime.epub\",\"mime\":\"application/epub+zip\",\"width\":0,\"height\":0,\"duration\":0,\"autoLoopMuted\":0,\"adHint\":0,\"title\":\"Crime and Punishment EPUB\"},{\"kind\":\"media\",\"url\":\"https://books.example.com/audio/ch01.mp3\",\"mime\":\"audio/mpeg\",\"width\":0,\"height\":0,\"duration\":740,\"autoLoopMuted\":0,\"adHint\":0,\"title\":\"Глава 1\"}]""""

    val output = BrowserDomScanner.parseScanOutput(rawJsResult, pageUrl)
    assertEquals(2, output.media.size)
    assertEquals("Crime and Punishment EPUB", output.media[0].title)
    assertEquals("Глава 1", output.media[1].title)

    val detected =
      BrowserDomScanner.toDetectedMedia(
        candidates = output.media,
        pageUrl = pageUrl,
        pageTitle = "Catalog Page",
        userAgent = "TestUA",
      )
    assertEquals(2, detected.size)
    assertEquals("Crime and Punishment EPUB", detected[0].title)
    assertEquals("epub", detected[0].extensionHint)
    assertEquals("Глава 1", detected[1].title)
    assertEquals("mp3", detected[1].extensionHint)
  }

  @Test
  fun convertsScannedGifImgCandidateToGifDetectedMedia() {
    val pageUrl = "https://giphy.com/gifs/cat-dance"
    val rawJsResult =
      """"[{\"kind\":\"media\",\"url\":\"https://media.giphy.com/media/cat/giphy.gif\",\"mime\":\"image/gif\",\"width\":480,\"height\":360,\"duration\":0,\"autoLoopMuted\":1,\"adHint\":0,\"title\":\"Dancing Cat\"}]""""

    val output = BrowserDomScanner.parseScanOutput(rawJsResult, pageUrl)
    assertEquals(1, output.media.size)

    val detected =
      BrowserDomScanner.toDetectedMedia(
        candidates = output.media,
        pageUrl = pageUrl,
        pageTitle = "Giphy Page",
        userAgent = "TestUA",
      )
    assertEquals(1, detected.size)
    assertEquals(com.example.videodownloader.data.DetectedMediaType.GIF, detected[0].type)
    assertEquals("Dancing Cat", detected[0].title)
    assertEquals("480×360", detected[0].qualityLabel)
    assertEquals("gif", detected[0].extensionHint)
  }
}

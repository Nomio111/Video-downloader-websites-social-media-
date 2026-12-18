package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramPublicParserTest {

  @Test
  fun telegramUrlDetectionAndPreviewNormalizationWork() {
    assertTrue(TelegramPublicParser.isTelegramPostUrl("https://t.me/some_channel/123"))
    assertTrue(TelegramPublicParser.isTelegramPostUrl("https://t.me/s/some_channel/123?single"))
    assertTrue(TelegramPublicParser.isTelegramPostUrl("https://telegram.me/news_feed/45"))

    assertFalse(TelegramPublicParser.isTelegramPostUrl("https://t.me/some_channel"))
    assertFalse(TelegramPublicParser.isTelegramPostUrl("https://example.com/some_channel/123"))

    assertEquals(
      "https://t.me/s/some_channel/123",
      TelegramPublicParser.toWebPreviewUrl("https://t.me/some_channel/123"),
    )
    assertNull(TelegramPublicParser.toWebPreviewUrl("https://t.me/some_channel"))
  }

  @Test
  fun parsePostHtmlExtractsVideoAudioAndDocumentLinks() {
    val videoHtml =
      """
      <html><head>
        <meta property="og:title" content="Fallback Title"/>
      </head><body>
        <div class="tgme_widget_message" data-post="chan/42">
          <div class="tgme_widget_message_text">Sample post &amp; clip</div>
          <video src="https://cdn.telesco.pe/file/clip.mp4?t=1&amp;v=2"></video>
        </div>
      </body></html>
      """.trimIndent()
    val videoInfo = TelegramPublicParser.parsePostHtml(videoHtml, "https://t.me/chan/42")
    assertNotNull(videoInfo)
    assertTrue(videoInfo!!.isVideo)
    assertFalse(videoInfo.isAudio)
    assertFalse(videoInfo.isDocument)
    assertEquals("https://cdn.telesco.pe/file/clip.mp4?t=1&v=2", videoInfo.mediaUrl)
    assertEquals("Sample post &amp; clip", videoInfo.title)

    val ogVideoHtml =
      """
      <html><head>
        <meta property="og:title" content="OG Clip"/>
        <meta property="og:video" content="https://cdn.example.org/og.mp4"/>
      </head><body></body></html>
      """.trimIndent()
    val ogInfo = TelegramPublicParser.parsePostHtml(ogVideoHtml, "https://t.me/chan/99")
    assertNotNull(ogInfo)
    assertTrue(ogInfo!!.isVideo)
    assertEquals("https://cdn.example.org/og.mp4", ogInfo.mediaUrl)
    assertEquals("OG Clip", ogInfo.title)

    val docHtml =
      """
      <div class="tgme_widget_message" data-post="chan/77">
        <a class="tgme_widget_message_document_wrap" href="https://cdn.example.org/book.fb2?dl=1">Book</a>
      </div>
      """.trimIndent()
    val docInfo = TelegramPublicParser.parsePostHtml(docHtml, "https://t.me/chan/77")
    assertNotNull(docInfo)
    assertTrue(docInfo!!.isDocument)
    assertEquals("fb2", docInfo.documentExtension)
    assertEquals("https://cdn.example.org/book.fb2?dl=1", docInfo.mediaUrl)
  }
}

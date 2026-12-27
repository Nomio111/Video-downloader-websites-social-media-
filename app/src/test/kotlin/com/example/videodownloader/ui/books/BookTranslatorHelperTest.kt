package com.example.videodownloader.ui.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTranslatorHelperTest {

  @Test
  fun guessSourceLanguage_detectsJapaneseKoreanChineseAndLatin() {
    assertEquals("ja", BookTranslatorHelper.guessSourceLanguage("こんにちは世界", "ru"))
    assertEquals("ko", BookTranslatorHelper.guessSourceLanguage("안녕하세요", "ru"))
    assertEquals("zh", BookTranslatorHelper.guessSourceLanguage("你好世界", "ru"))
    assertEquals("en", BookTranslatorHelper.guessSourceLanguage("Hello world", "ru"))
    assertEquals("ru", BookTranslatorHelper.guessSourceLanguage("Привет мир", "en"))
  }

  @Test
  fun splitIntoChunks_keepsParagraphsUnderLimit() {
    val longText = List(10) { "Sentence number $it is moderately long and clear." }.joinToString("\n")
    val chunks = BookTranslatorHelper.splitIntoChunks(longText, maxChunkChars = 150)
    assertTrue(chunks.size >= 3)
    assertTrue(chunks.all { it.length <= 150 })
  }

  @Test
  fun buildMyMemoryUrl_encodesQueryAndLangPair() {
    val url = BookTranslatorHelper.buildMyMemoryUrl("Hello world", "auto", "ru")
    assertTrue(url.contains("q=Hello+world"))
    assertTrue(url.contains("langpair=en%7Cru"))
  }

  @Test
  fun parseMyMemoryResponse_decodesUnicodeAndStatus() {
    val json =
      """{"responseData":{"translatedText":"\u041f\u0440\u0438\u0432\u0435\u0442, \"мир\"!"},"responseStatus":200}"""
    val parsed = BookTranslatorHelper.parseMyMemoryResponse(json)
    assertNotNull(parsed)
    assertEquals(200, parsed!!.first)
    assertEquals("Привет, \"мир\"!", parsed.second)

    assertNull(BookTranslatorHelper.parseMyMemoryResponse("""{"error":"missing"}"""))
  }
}

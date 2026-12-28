package com.example.videodownloader.ui.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTtsHelperTest {

  @Test
  fun splitForTts_splitsLongTextAtSentenceBoundaries() {
    val text = "First sentence. Second sentence! Third sentence? Fourth sentence. Fifth sentence."
    val chunks = BookTtsHelper.splitForTts(text, maxChunkLen = 40)
    assertTrue(chunks.size >= 2)
    assertTrue(chunks.all { it.length <= 40 })
  }

  @Test
  fun resolveNextPageToSpeak_skipsBlanksAndStopsAtChapterBoundary() {
    val pages =
      listOf(
        TextBookPage("Ch 1", "Hello"),
        TextBookPage("Ch 1", "   "),
        TextBookPage("Ch 1", "More ch 1"),
        TextBookPage("Ch 2", "Start ch 2"),
      )
    assertEquals(2, BookTtsHelper.resolveNextPageToSpeak(0, pages, autoAdvance = true, stopAtEndOfChapter = true))
    assertNull(BookTtsHelper.resolveNextPageToSpeak(2, pages, autoAdvance = true, stopAtEndOfChapter = true))
    assertEquals(3, BookTtsHelper.resolveNextPageToSpeak(2, pages, autoAdvance = true, stopAtEndOfChapter = false))
    assertNull(BookTtsHelper.resolveNextPageToSpeak(0, pages, autoAdvance = false, stopAtEndOfChapter = false))
  }

  @Test
  fun sortAndFilterVoices_prioritizesPreferredLanguageAndOnlineVoices() {
    val voices =
      listOf(
        TtsVoiceOption("v1", "English Local", "en-US", "en", isNetworkRequired = false, quality = 300),
        TtsVoiceOption("v2", "Russian Local", "ru-RU", "ru", isNetworkRequired = false, quality = 300),
        TtsVoiceOption("v3", "Russian Network", "ru-RU", "ru", isNetworkRequired = true, quality = 400),
      )
    val sorted = BookTtsHelper.sortAndFilterVoices(voices, languageFilter = "all", preferredLang = "ru")
    assertEquals("v3", sorted[0].name)
    assertEquals("v2", sorted[1].name)
    assertEquals("v1", sorted[2].name)

    val onlyEn = BookTtsHelper.sortAndFilterVoices(voices, languageFilter = "en", preferredLang = "ru")
    assertEquals(1, onlyEn.size)
    assertEquals("v1", onlyEn[0].name)
  }

  @Test
  fun sleepTimerHelpers_computeAndFormatCountdown() {
    assertNull(BookTtsHelper.computeRemainingSleepSec(null, 1_000L))
    assertEquals(65, BookTtsHelper.computeRemainingSleepSec(66_000L, 1_000L))
    assertEquals(0, BookTtsHelper.computeRemainingSleepSec(500L, 1_000L))
    assertEquals("1:05", BookTtsHelper.formatSleepCountdown(65))
    assertEquals("0:00", BookTtsHelper.formatSleepCountdown(-3))
  }
}

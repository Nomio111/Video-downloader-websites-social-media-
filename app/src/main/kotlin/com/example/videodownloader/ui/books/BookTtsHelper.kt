package com.example.videodownloader.ui.books

import java.util.Locale

enum class TtsSleepTimerOption(val minutes: Int?) {
  OFF(null),
  END_OF_CHAPTER(null),
  MIN_5(5),
  MIN_15(15),
  MIN_30(30),
  MIN_45(45),
  MIN_60(60),
}

data class TtsVoiceOption(
  val name: String,
  val displayLabel: String,
  val languageTag: String,
  val languageCode: String,
  val isNetworkRequired: Boolean,
  val quality: Int,
)

/** Pure JVM-testable helpers for Book Reader audiobook TTS. */
internal object BookTtsHelper {
  fun splitForTts(text: String, maxChunkLen: Int = 3400): List<String> {
    val clean = text.trim()
    if (clean.isEmpty()) return emptyList()
    if (clean.length <= maxChunkLen) return listOf(clean)

    val out = mutableListOf<String>()
    var start = 0
    while (start < clean.length) {
      val endLimit = (start + maxChunkLen).coerceAtMost(clean.length)
      if (endLimit >= clean.length) {
        val tail = clean.substring(start).trim()
        if (tail.isNotEmpty()) out += tail
        break
      }
      val slice = clean.substring(start, endLimit)
      val sentenceBreak =
        maxOf(
          slice.lastIndexOf(". "),
          slice.lastIndexOf("! "),
          slice.lastIndexOf("? "),
          slice.lastIndexOf("\n"),
        )
      val splitAt =
        if (sentenceBreak >= maxChunkLen / 3) {
          start + sentenceBreak + 1
        } else {
          val spaceBreak = slice.lastIndexOf(' ')
          if (spaceBreak > 0) start + spaceBreak else endLimit
        }
      val chunk = clean.substring(start, splitAt).trim()
      if (chunk.isNotEmpty()) out += chunk
      start = splitAt
      while (start < clean.length && clean[start].isWhitespace()) start++
    }
    return out
  }

  /**
   * Resolves the next non-blank page to speak after [currentPage].
   * Returns `null` when auto-advance is off, the end of book is reached, or the chapter ended
   * while [stopAtEndOfChapter] is enabled.
   */
  fun resolveNextPageToSpeak(
    currentPage: Int,
    pages: List<TextBookPage>,
    autoAdvance: Boolean,
    stopAtEndOfChapter: Boolean,
  ): Int? {
    if (!autoAdvance || pages.isEmpty()) return null
    val currentChapter = pages.getOrNull(currentPage)?.chapterTitle.orEmpty().trim()
    var next = currentPage + 1
    while (next < pages.size) {
      val nextPage = pages[next]
      val nextChapter = nextPage.chapterTitle.trim()
      if (
        stopAtEndOfChapter &&
        currentChapter.isNotEmpty() &&
        nextChapter.isNotEmpty() &&
        !nextChapter.equals(currentChapter, ignoreCase = true)
      ) {
        return null
      }
      if (nextPage.text.isNotBlank()) return next
      next++
    }
    return null
  }

  fun sortAndFilterVoices(
    voices: List<TtsVoiceOption>,
    languageFilter: String,
    preferredLang: String = Locale.getDefault().language.lowercase(Locale.US),
  ): List<TtsVoiceOption> {
    val filter = languageFilter.trim().lowercase(Locale.US)
    val filtered =
      if (filter.isEmpty() || filter == "all") {
        voices
      } else {
        voices.filter { it.languageCode.equals(filter, ignoreCase = true) }
      }
    return filtered.sortedWith(
      compareBy<TtsVoiceOption>(
        { !it.languageCode.equals(preferredLang, ignoreCase = true) },
        { !it.isNetworkRequired }, // Network voices (e.g. Google neural) usually sound more natural
        { -it.quality },
        { it.displayLabel.lowercase(Locale.US) },
      ),
    )
  }

  fun computeRemainingSleepSec(deadlineElapsedMs: Long?, nowElapsedMs: Long): Int? {
    if (deadlineElapsedMs == null) return null
    val remainingMs = (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
    return ((remainingMs + 999L) / 1000L).toInt()
  }

  fun formatSleepCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
  }
}

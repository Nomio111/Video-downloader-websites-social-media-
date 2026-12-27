package com.example.videodownloader.ui.player

import dev.ffmpegkit.whisper.WhisperSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerOfflineSubtitleHelperTest {

  @Test
  fun formatTimestamp_formatsSrtTimeCorrectly() {
    assertEquals("00:00:00,000", WhisperSrtFormatter.formatTimestamp(-50L))
    assertEquals("00:01:05,250", WhisperSrtFormatter.formatTimestamp(65_250L))
    assertEquals("01:02:03,004", WhisperSrtFormatter.formatTimestamp(3_723_004L))
  }

  @Test
  fun segmentsToSrt_skipsBlankAndClampsShortSegments() {
    val segments =
      listOf(
        WhisperSegment(1_000L, 1_000L, "Привет!"),
        WhisperSegment(2_000L, 3_000L, "   "),
        WhisperSegment(4_000L, 6_500L, "Как дела?"),
      )
    val srt = WhisperSrtFormatter.segmentsToSrt(segments)
    val expected =
      "1\n00:00:01,000 --> 00:00:01,200\nПривет!\n\n" +
        "2\n00:00:04,000 --> 00:00:06,500\nКак дела?\n"
    assertEquals(expected, srt)
  }

  @Test
  fun recommendedThreads_clampsToSafeMobileRange() {
    assertEquals(2, WhisperSrtFormatter.recommendedThreads(1))
    assertEquals(2, WhisperSrtFormatter.recommendedThreads(4))
    assertEquals(4, WhisperSrtFormatter.recommendedThreads(8))
    assertEquals(4, WhisperSrtFormatter.recommendedThreads(16))
    assertTrue(WhisperModelPreset.BASE_Q5.downloadUrl.endsWith("ggml-base-q5_1.bin"))
  }
}

package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerDualSubtitleHelperTest {

  @Test
  fun parseSrt_handlesMultiLineHtmlTagsAndLookup() {
    val srt =
      """
      1
      00:00:01,000 --> 00:00:03,500
      <i>Hello</i>, world!
      Second line

      2
      00:00:05,000 --> 00:00:08,000
      <b>Goodbye</b>
      """.trimIndent()

    val cues = DualSubtitleParser.parse(srt)
    assertEquals(2, cues.size)
    assertEquals("Hello, world!\nSecond line", DualSubtitleParser.findActiveCueText(cues, 1_500L))
    assertNull(DualSubtitleParser.findActiveCueText(cues, 4_000L))
    assertEquals("Goodbye", DualSubtitleParser.findActiveCueText(cues, 5_000L))
    assertNull(DualSubtitleParser.findActiveCueText(cues, 8_000L))
  }

  @Test
  fun parseVtt_handlesBomShortTimestampsAndCueSettings() {
    val vtt =
      "\uFEFFWEBVTT\n\nNOTE ignore me\n\n00:02.250 --> 00:05.500 align:start position:10%\nこんにちは\n"

    val cues = DualSubtitleParser.parse(vtt)
    assertEquals(1, cues.size)
    assertEquals(2_250L, cues[0].startMs)
    assertEquals(5_500L, cues[0].endMs)
    assertEquals("こんにちは", DualSubtitleParser.findActiveCueText(cues, 3_000L))
  }

  @Test
  fun parseAss_respectsCustomColumnOrderAndStripsOverrideTags() {
    val ass =
      """
      [Script Info]
      Title: Test

      [Events]
      Format: Layer, Start, End, Style, Text
      Dialogue: 0,0:00:10.50,0:00:13.25,Default,{\an8\pos(100,200)}Привет,\Nмир!\hTest
      """.trimIndent()

    val cues = DualSubtitleParser.parse(ass)
    assertEquals(1, cues.size)
    assertEquals(10_500L, cues[0].startMs)
    assertEquals(13_250L, cues[0].endMs)
    assertEquals("Привет,\nмир! Test", DualSubtitleParser.findActiveCueText(cues, 11_000L))
  }

  @Test
  fun findActiveCueText_appliesOffsetAndDeduplicatesOverlappingCues() {
    val cues =
      listOf(
        SubtitleCue(2_000L, 6_000L, "Line A"),
        SubtitleCue(2_500L, 5_000L, "Line A"),
        SubtitleCue(3_000L, 5_500L, "Line B"),
      )

    assertEquals("Line A\nLine B", DualSubtitleParser.findActiveCueText(cues, 3_500L))
    // With +1000ms offset, at playback 3000ms we read cue time 2000ms -> only Line A
    assertEquals("Line A", DualSubtitleParser.findActiveCueText(cues, 3_000L, offsetMs = 1_000L))
    assertNull(DualSubtitleParser.findActiveCueText(cues, 2_500L, offsetMs = 1_000L))
  }
}

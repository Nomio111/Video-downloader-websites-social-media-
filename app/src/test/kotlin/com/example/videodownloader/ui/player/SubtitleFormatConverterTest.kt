package com.example.videodownloader.ui.player

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleFormatConverterTest {

  @Test
  fun vttToSrt_convertsTimestampsAndStripsHeadersAndNotes() {
    val vtt =
      """
      WEBVTT
      Kind: captions
      Language: en

      NOTE ignore this comment block

      00:01.250 --> 00:04.500 align:start position:0%
      Hello world!

      01:02:03.000 --> 01:02:05.750
      Second line
      Continued line
      """.trimIndent()

    val srt = SubtitleFormatConverter.vttToSrt(vtt)
    assertTrue(srt.contains("1\n00:00:01,250 --> 00:00:04,500\nHello world!"))
    assertTrue(srt.contains("2\n01:02:03,000 --> 01:02:05,750\nSecond line\nContinued line"))
  }

  @Test
  fun pickBestSubtitleFile_prefersSrtOverVtt() {
    val tmpDir = kotlin.io.path.createTempDirectory("sub_pick_test").toFile()
    try {
      val vtt = File(tmpDir, "video.en.vtt").apply { writeText("WEBVTT\n\n00:00.000 --> 00:01.000\nHi") }
      val srt = File(tmpDir, "video.en.srt").apply { writeText("1\n00:00:00,000 --> 00:00:01,000\nHi") }
      val picked = SubtitleFormatConverter.pickBestSubtitleFile(listOf(vtt, srt))
      assertEquals(srt.name, picked?.name)
    } finally {
      tmpDir.deleteRecursively()
    }
  }
}

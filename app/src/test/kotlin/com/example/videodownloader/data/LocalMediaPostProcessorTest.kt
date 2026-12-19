package com.example.videodownloader.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMediaPostProcessorTest {

  @Test
  fun buildSpecProducesExpectedFfmpegArgsAndOutputNames() {
    val src = File("/tmp/clip.mp4")

    val mp3 =
      LocalMediaPostProcessor.buildSpec(
        src,
        "Lecture 1",
        MediaPostProcessRequest.ExtractAudio(AudioFormat.MP3),
      )
    assertEquals("Lecture 1_audio.mp3", mp3.outputFileName)
    assertEquals(VideoQuality.AUDIO, mp3.outputQuality)
    assertTrue(mp3.args.contains("libmp3lame"))

    val m4a =
      LocalMediaPostProcessor.buildSpec(
        src,
        "Lecture 1",
        MediaPostProcessRequest.ExtractAudio(AudioFormat.M4A),
      )
    assertEquals("Lecture 1_audio.m4a", m4a.outputFileName)
    assertTrue(m4a.args.contains("aac"))

    val compressed =
      LocalMediaPostProcessor.buildSpec(
        src,
        "Big Movie",
        MediaPostProcessRequest.CompressVideo(720),
      )
    assertEquals("Big Movie_720p.mp4", compressed.outputFileName)
    assertEquals(VideoQuality.P720, compressed.outputQuality)
    assertTrue(compressed.args.any { it.contains("min(720,ih)") })

    val trimmed =
      LocalMediaPostProcessor.buildSpec(
        src,
        "Show",
        MediaPostProcessRequest.TrimVideo(DownloadTimeRange(startSeconds = 10L, endSeconds = 45L)),
      )
    assertEquals("Show_00-10_to_00-45.mp4", trimmed.outputFileName)
    assertTrue(trimmed.args.contains("-ss"))
    assertTrue(trimmed.args.contains("35"))

    val gif =
      LocalMediaPostProcessor.buildSpec(
        src,
        "Cat",
        MediaPostProcessRequest.ConvertToGif(DownloadTimeRange(startSeconds = 2L, endSeconds = 7L), 480),
      )
    assertEquals("Cat_00-02_to_00-07.gif", gif.outputFileName)
    assertEquals(VideoQuality.GIF, gif.outputQuality)
    assertTrue(gif.args.contains("-an"))
    assertTrue(gif.args.any { it.contains("palettegen") })
  }
}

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
    assertTrue(gif.args.contains("-gifflags"))
    assertTrue(gif.args.contains("+transdiff"))
    val vf = gif.args[gif.args.indexOf("-vf") + 1]
    assertTrue(vf.contains("force_original_aspect_ratio=decrease"))
    assertTrue(vf.contains("palettegen=max_colors=128:stats_mode=diff"))
    assertTrue(vf.contains("paletteuse=dither=bayer:bayer_scale=3:diff_mode=rectangle"))
  }

  @Test
  fun resolveGifProfile_adaptsFpsResolutionAndColorsByDuration() {
    val shortClip = LocalMediaPostProcessor.resolveGifProfile(requestedMaxSide = 480, durationSeconds = 5L)
    assertEquals(12, shortClip.fps)
    assertEquals(384, shortClip.maxSide)
    assertEquals(128, shortClip.maxColors)

    val mediumClip = LocalMediaPostProcessor.resolveGifProfile(requestedMaxSide = 480, durationSeconds = 15L)
    assertEquals(10, mediumClip.fps)
    assertEquals(320, mediumClip.maxSide)
    assertEquals(96, mediumClip.maxColors)

    val longClip = LocalMediaPostProcessor.resolveGifProfile(requestedMaxSide = 480, durationSeconds = 40L)
    assertEquals(8, longClip.fps)
    assertEquals(280, longClip.maxSide)
    assertEquals(64, longClip.maxColors)
    assertEquals(2, longClip.bayerScale)

    val unknownClip = LocalMediaPostProcessor.resolveGifProfile(requestedMaxSide = 360, durationSeconds = null)
    assertEquals(10, unknownClip.fps)
    assertEquals(360, unknownClip.maxSide)
    assertEquals(112, unknownClip.maxColors)
  }

  @Test
  fun buildSpec_usesSourceDurationWhenNoTimeRangeGiven() {
    val src = File("/tmp/long.mp4")
    val gif =
      LocalMediaPostProcessor.buildSpec(
        inputFile = src,
        outputFileBase = "LongClip",
        request = MediaPostProcessRequest.ConvertToGif(timeRange = null, maxHeight = 360),
        sourceDurationSeconds = 35L,
      )
    val vf = gif.args[gif.args.indexOf("-vf") + 1]
    assertTrue(vf.startsWith("fps=8,"))
    assertTrue(vf.contains("min(280,iw)"))
    assertTrue(vf.contains("min(280,ih)"))
    assertTrue(vf.contains("max_colors=64"))
  }
}

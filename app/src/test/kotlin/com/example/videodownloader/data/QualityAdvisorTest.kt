package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityAdvisorTest {
  @Test
  fun adaptiveStreamReportsAvailableRangeWithoutWarning() {
    val adaptive =
      DetectedMedia(
        url = "https://cdn.example.com/master.m3u8",
        type = DetectedMediaType.HLS,
        fileName = "master.m3u8",
        host = "cdn.example.com",
        height = 1080,
        isAdaptive = true,
        availableHeights = listOf(360, 720, 1080),
      )

    val notice = QualityAdvisor.evaluate(adaptive, VideoQuality.P720)
    assertNotNull(notice)
    assertFalse(notice!!.isWarning)
    assertTrue(notice.message.contains("Adaptive (360p–1080p)"))
    assertTrue(notice.message.contains("720p"))
    assertFalse(QualityAdvisor.hasSingleStreamWarning(listOf(adaptive), VideoQuality.P720))
  }

  @Test
  fun fixedLowAndHighSingleStreamsWarnUserAboutWebPlayerControl() {
    val lowSingle =
      DetectedMedia(
        url = "https://cdn.example.com/video_360.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "video_360.mp4",
        host = "cdn.example.com",
        height = 360,
      )
    val highSingle = lowSingle.copy(url = "https://cdn.example.com/video_1080.mp4", height = 1080)
    val unknownSingle = lowSingle.copy(url = "https://cdn.example.com/video.mp4", height = null)

    val lowNotice = QualityAdvisor.evaluate(lowSingle, VideoQuality.P720)!!
    assertTrue(lowNotice.isWarning)
    assertTrue(lowNotice.message.contains("360p"))
    assertTrue(lowNotice.message.contains("web player"))

    val highNotice = QualityAdvisor.evaluate(highSingle, VideoQuality.P720)!!
    assertTrue(highNotice.isWarning)
    assertTrue(highNotice.message.contains("1080p"))

    val matchingNotice = QualityAdvisor.evaluate(lowSingle.copy(height = 720), VideoQuality.P720)!!
    assertFalse(matchingNotice.isWarning)

    val unknownNotice = QualityAdvisor.evaluate(unknownSingle, VideoQuality.P720)!!
    assertTrue(unknownNotice.isWarning)
    assertTrue(QualityAdvisor.hasSingleStreamWarning(listOf(lowSingle), VideoQuality.P720))
  }

  @Test
  fun audioOnlyReturnsNullNotice() {
    val single =
      DetectedMedia(
        url = "https://cdn.example.com/video_360.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "video_360.mp4",
        host = "cdn.example.com",
        height = 360,
      )
    assertNull(QualityAdvisor.evaluate(single, VideoQuality.AUDIO))
    assertEquals(false, QualityAdvisor.hasSingleStreamWarning(listOf(single), VideoQuality.AUDIO))
  }

  @Test
  fun documentAndAudioMediaReturnNullNoticeAndNoSingleStreamWarning() {
    val doc =
      DetectedMedia(
        url = "https://books.example.com/book.epub",
        type = DetectedMediaType.DOCUMENT,
        fileName = "book.epub",
        host = "books.example.com",
        extensionHint = "epub",
      )
    val audio =
      DetectedMedia(
        url = "https://books.example.com/chapter01.mp3",
        type = DetectedMediaType.AUDIO,
        fileName = "chapter01.mp3",
        host = "books.example.com",
        extensionHint = "mp3",
      )
    assertNull(QualityAdvisor.evaluate(doc, VideoQuality.P720))
    assertNull(QualityAdvisor.evaluate(audio, VideoQuality.P720))
    assertFalse(QualityAdvisor.hasSingleStreamWarning(listOf(doc, audio), VideoQuality.P720))

    val gif =
      DetectedMedia(
        url = "https://media.giphy.com/media/123/giphy.gif",
        type = DetectedMediaType.GIF,
        fileName = "giphy.gif",
        host = "media.giphy.com",
        extensionHint = "gif",
      )
    val singleVideo =
      DetectedMedia(
        url = "https://cdn.example.com/clip.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "clip.mp4",
        host = "cdn.example.com",
      )
    assertNull(QualityAdvisor.evaluate(gif, VideoQuality.P720))
    assertNull(QualityAdvisor.evaluate(singleVideo, VideoQuality.GIF))
    assertFalse(QualityAdvisor.hasSingleStreamWarning(listOf(gif), VideoQuality.P720))
    assertFalse(QualityAdvisor.hasSingleStreamWarning(listOf(singleVideo), VideoQuality.GIF))
  }
}

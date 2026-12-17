package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VideoPreviewJsonParserTest {
  @Test
  fun parsesDashFormatsEstimatesFixedQualitySizesAndSelectsThumbnail() {
    val json =
      """
      {
        "title": "Podcast Episode 42",
        "channel": "Dev Talk",
        "duration": 125.4,
        "thumbnails": [
          {"url": "https://img.example.com/small.jpg", "width": 168},
          {"url": "https://img.example.com/hq.jpg", "width": 480},
          {"url": "https://img.example.com/max.jpg", "width": 1920}
        ],
        "formats": [
          {"ext": "mhtml", "vcodec": "none", "acodec": "none", "filesize": 999999},
          {"ext": "m4a", "vcodec": "none", "acodec": "mp4a.40.2", "abr": 128, "filesize": 5000000},
          {"ext": "mp4", "height": 360, "vcodec": "avc1", "acodec": "mp4a.40.2", "filesize": 20000000},
          {"ext": "mp4", "height": 480, "vcodec": "avc1", "acodec": "none", "tbr": 800.0},
          {"ext": "mp4", "height": 720, "vcodec": "avc1", "acodec": "none", "filesize_approx": 50000000},
          {"ext": "mp4", "height": 1080, "vcodec": "avc1", "acodec": "none", "filesize": 100000000}
        ]
      }
      """.trimIndent()

    val info = VideoPreviewJsonParser.parse("https://youtube.com/watch?v=42", json)
    assertNotNull(info)
    info!!
    assertEquals("Podcast Episode 42", info.title)
    assertEquals("Dev Talk", info.uploader)
    assertEquals(125, info.durationSeconds)
    assertEquals("https://img.example.com/hq.jpg", info.thumbnailUrl)

    assertEquals(105_000_000L, info.estimatedSizesByQuality[VideoQuality.BEST])
    assertEquals(105_000_000L, info.estimatedSizesByQuality[VideoQuality.P1080])
    assertEquals(55_000_000L, info.estimatedSizesByQuality[VideoQuality.P720])
    // 480p video (800 kbps * 125.4s / 8 = 12_540_000 bytes) + 5_000_000 audio = 17_540_000
    assertEquals(17_540_000L, info.estimatedSizesByQuality[VideoQuality.P480])
    assertEquals(20_000_000L, info.estimatedSizesByQuality[VideoQuality.P360])
    assertEquals(5_000_000L, info.estimatedSizesByQuality[VideoQuality.AUDIO])
    assertNull(info.estimatedSizesByQuality[VideoQuality.GIF])
  }

  @Test
  fun handlesSimpleProgressiveHlsWithoutCodecsAndRejectsInvalidInput() {
    val json =
      """
      {
        "title": "Stream Clip",
        "duration": 60,
        "thumbnail": "https://cdn.example.com/thumb.webp",
        "formats": [
          {"ext": "mp4", "height": 720, "tbr": 2000}
        ]
      }
      """.trimIndent()

    val info = VideoPreviewJsonParser.parse("https://example.com/v/1", json)!!
    assertEquals("Stream Clip", info.title)
    assertEquals(60, info.durationSeconds)
    assertEquals("https://cdn.example.com/thumb.webp", info.thumbnailUrl)
    // 2000 kbps * 60s = 15_000_000 bytes
    assertEquals(15_000_000L, info.estimatedSizesByQuality[VideoQuality.BEST])
    assertEquals(15_000_000L, info.estimatedSizesByQuality[VideoQuality.P1080])
    assertEquals(15_000_000L, info.estimatedSizesByQuality[VideoQuality.P720])
    assertNull(info.estimatedSizesByQuality[VideoQuality.P360])

    assertNull(VideoPreviewJsonParser.parse("https://example.com", ""))
    assertNull(VideoPreviewJsonParser.parse("https://example.com", "{}"))
    assertNull(VideoPreviewJsonParser.parse("https://example.com", "not-json"))
  }
}

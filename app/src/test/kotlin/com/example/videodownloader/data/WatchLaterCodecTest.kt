package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLaterCodecTest {

  @Test
  fun encodeDecode_roundTripsItemsWithSpecialCharacters() {
    val items =
      listOf(
        WatchLaterItem(
          id = "wl-1",
          url = "https://example.com/watch?v=abc",
          title = "Видео \"тест\" — 1080p",
          uploader = "Channel",
          durationSeconds = 325,
          thumbnailUrl = "https://cdn.example.com/thumb.jpg",
          estimatedSizeBytes = 42_000_000L,
          addedAtMs = 1_700_000_000_000L,
          metadataLoaded = true,
          metadataFailed = false,
        ),
        WatchLaterItem(
          id = "wl-2",
          url = "https://media.example.com/clip.gif",
          addedAtMs = 1_700_000_010_000L,
          metadataFailed = true,
        ),
      )

    val encoded = WatchLaterCodec.encode(items)
    val decoded = WatchLaterCodec.decode(encoded)
    assertEquals(items, decoded)
  }

  @Test
  fun addItem_deduplicatesAndStripsTrackingParameters() {
    val (step1, added1) =
      WatchLaterHelper.addItem(
        existing = emptyList(),
        rawUrl = "Check this out https://youtube.com/watch?v=abc&utm_source=share",
        title = "First",
        stripTracking = true,
        nowMs = 100L,
        id = "id-1",
      )
    assertTrue(added1)
    assertEquals(1, step1.size)
    assertEquals("https://youtube.com/watch?v=abc", step1[0].url)

    val (step2, added2) =
      WatchLaterHelper.addItem(
        existing = step1,
        rawUrl = "https://youtube.com/watch?v=abc&si=xyz",
        stripTracking = true,
        nowMs = 200L,
        id = "id-2",
      )
    assertFalse(added2)
    assertEquals(1, step2.size)
  }

  @Test
  fun applyPreview_updatesMetadataAndPicksPreferredSize() {
    val initial = WatchLaterItem(id = "wl-1", url = "https://example.com/v")
    val preview =
      VideoPreviewInfo(
        sourceUrl = "https://example.com/v",
        title = "Cool Talk",
        uploader = "Speaker",
        durationSeconds = 600,
        thumbnailUrl = "https://example.com/t.jpg",
        estimatedSizesByQuality =
          mapOf(
            VideoQuality.P1080 to 90_000_000L,
            VideoQuality.P720 to 50_000_000L,
          ),
      )

    val updated = WatchLaterHelper.applyPreview(initial, preview, VideoQuality.P1080)
    assertEquals("Cool Talk", updated.title)
    assertEquals("Speaker", updated.uploader)
    assertEquals(600, updated.durationSeconds)
    assertEquals("https://example.com/t.jpg", updated.thumbnailUrl)
    assertEquals(90_000_000L, updated.estimatedSizeBytes)
    assertTrue(updated.metadataLoaded)
    assertFalse(updated.metadataFailed)

    assertEquals(
      50_000_000L,
      WatchLaterHelper.pickEstimatedSizeBytes(preview.estimatedSizesByQuality, VideoQuality.BEST),
    )
    assertEquals("example.com", WatchLaterHelper.extractHost("https://www.example.com/watch?v=1"))
  }
}

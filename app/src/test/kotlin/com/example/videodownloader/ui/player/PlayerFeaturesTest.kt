package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerFeaturesTest {

  @Test
  fun volumeBoostHelper_clampsAndComputesGainMb() {
    assertEquals(100, VolumeBoostHelper.sanitizePercent(50))
    assertEquals(200, VolumeBoostHelper.sanitizePercent(250))
    assertEquals(0, VolumeBoostHelper.percentToGainMb(100))
    assertEquals(600, VolumeBoostHelper.percentToGainMb(150))
    assertEquals(1200, VolumeBoostHelper.percentToGainMb(200))
    assertEquals("175%", VolumeBoostHelper.formatPercentLabel(175))
  }

  @Test
  fun doubleTapTracker_accumulatesSameSideAndResetsOnSwitchOrTimeout() {
    val tracker = PlayerDoubleTapTracker(windowMs = 900L, stepSeconds = 10)
    assertEquals(PlayerDoubleTapTracker.SeekTapResult(true, 10), tracker.registerTap(isLeft = true, nowMs = 1000L))
    assertEquals(PlayerDoubleTapTracker.SeekTapResult(true, 20), tracker.registerTap(isLeft = true, nowMs = 1500L))
    assertEquals(PlayerDoubleTapTracker.SeekTapResult(true, 30), tracker.registerTap(isLeft = true, nowMs = 2200L))
    assertEquals(PlayerDoubleTapTracker.SeekTapResult(false, 10), tracker.registerTap(isLeft = false, nowMs = 2500L))
    assertEquals(PlayerDoubleTapTracker.SeekTapResult(false, 10), tracker.registerTap(isLeft = false, nowMs = 4000L))
  }

  @Test
  fun subtitleOffsetRewriter_shiftsSrtAndVttAndClampsAtZero() {
    val srt = "1\n00:00:01,500 --> 00:00:03,000\nHello\n"
    assertEquals("1\n00:00:02,000 --> 00:00:03,500\nHello\n", SubtitleOffsetRewriter.shiftTimestamps(srt, 500L))
    assertEquals("1\n00:00:00,000 --> 00:00:01,000\nHello\n", SubtitleOffsetRewriter.shiftTimestamps(srt, -2000L))

    val vtt = "WEBVTT\n\n00:05.250 --> 00:08.750\nHi\n"
    assertEquals("WEBVTT\n\n00:00:06.250 --> 00:00:09.750\nHi\n", SubtitleOffsetRewriter.shiftTimestamps(vtt, 1000L))
    assertEquals("+0.5 s", SubtitleOffsetRewriter.formatOffsetLabel(500L))
    assertEquals("-1.0 s", SubtitleOffsetRewriter.formatOffsetLabel(-1000L))
    assertEquals("0.0 s", SubtitleOffsetRewriter.formatOffsetLabel(0L))
  }

  @Test
  fun videoBookmarkHelper_sortsTrimsAndRemoves() {
    val b1 = VideoBookmarkHelper.addBookmark(emptyList(), 60_000L, "  Boss fight  ", id = "b1", nowMs = 1L)
    val b2 = VideoBookmarkHelper.addBookmark(b1, 15_000L, "Intro", id = "b2", nowMs = 2L)
    assertEquals(listOf("b2", "b1"), b2.map { it.id })
    assertEquals("Boss fight", b2[1].label)
    val removed = VideoBookmarkHelper.removeBookmark(b2, "b1")
    assertEquals(listOf("b2"), removed.map { it.id })
  }

  @Test
  fun seriesGrouper_groupsEpisodesAndFiltersCorrectly() {
    assertEquals("Breaking Bad", SeriesGrouper.extractSeriesTitle("Breaking.Bad.S01E02.1080p.mp4"))
    assertEquals("My Show", SeriesGrouper.extractSeriesTitle("My Show - серия 3.mp4"))
    assertEquals("Anime", SeriesGrouper.extractSeriesTitle("Anime EP 04.mkv"))
    assertEquals("Classic", SeriesGrouper.extractSeriesTitle("Classic 2x05.mp4"))
    assertNull(SeriesGrouper.extractSeriesTitle("SingleMovie2026.mp4"))

    val now = 100L * 24L * 3600L * 1000L
    val day = 24L * 3600L * 1000L
    val ep1 = DeviceMediaItem("1", "Dark.S01E01.mp4", "content://1", "video/mp4", 100L, 120_000L, dateAddedMs = now - day, folderName = "F", folderKey = "f", isAudio = false)
    val ep2 = DeviceMediaItem("2", "Dark.S01E02.mp4", "content://2", "video/mp4", 100L, 300_000L, dateAddedMs = now - 20 * day, folderName = "F", folderKey = "f", isAudio = false)
    val solo = DeviceMediaItem("3", "Solo.S01E01.mp4", "content://3", "video/mp4", 100L, 60_000L, dateAddedMs = now - 2 * day, folderName = "F", folderKey = "f", isAudio = false)

    val groups = SeriesGrouper.groupSeries(listOf(ep1, ep2, solo), watchedUris = setOf("content://1"))
    assertEquals(1, groups.size)
    assertEquals("Dark", groups.single().displayTitle)
    assertEquals(1, groups.single().watchedCount)
    assertEquals(2, groups.single().totalCount)

    val newOnly = SeriesGrouper.applyFilter(listOf(ep1, ep2, solo), HubMediaFilter.NEW, emptySet(), now)
    assertEquals(listOf("1", "3"), newOnly.map { it.id })

    val unwatched = SeriesGrouper.applyFilter(listOf(ep1, ep2, solo), HubMediaFilter.UNWATCHED, setOf("content://1"), now)
    assertEquals(listOf("2", "3"), unwatched.map { it.id })

    val longest = SeriesGrouper.applyFilter(listOf(ep1, ep2, solo), HubMediaFilter.LONGEST, emptySet(), now)
    assertTrue(longest.first().id == "2")

    val shortest = SeriesGrouper.applyFilter(listOf(ep1, ep2, solo), HubMediaFilter.SHORTEST, emptySet(), now)
    assertTrue(shortest.first().id == "3")
  }
}

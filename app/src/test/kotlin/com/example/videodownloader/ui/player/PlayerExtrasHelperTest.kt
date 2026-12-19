package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerExtrasHelperTest {

  @Test
  fun subtitleFontSize_decodesAndFallsBackToNormal() {
    assertEquals(SubtitleFontSize.SMALL, SubtitleFontSize.fromCode(0))
    assertEquals(SubtitleFontSize.NORMAL, SubtitleFontSize.fromCode(1))
    assertEquals(SubtitleFontSize.LARGE, SubtitleFontSize.fromCode(2))
    assertEquals(SubtitleFontSize.EXTRA_LARGE, SubtitleFontSize.fromCode(3))
    assertEquals(SubtitleFontSize.NORMAL, SubtitleFontSize.fromCode(99))
    assertTrue(SubtitleFontSize.SMALL.fractionalSize < SubtitleFontSize.NORMAL.fractionalSize)
    assertTrue(SubtitleFontSize.NORMAL.fractionalSize < SubtitleFontSize.LARGE.fractionalSize)
    assertTrue(SubtitleFontSize.LARGE.fractionalSize < SubtitleFontSize.EXTRA_LARGE.fractionalSize)
  }

  @Test
  fun externalSubtitleHelper_resolvesMimeTypesAndExtensions() {
    assertEquals(ExternalSubtitleHelper.MIME_SUBRIP, ExternalSubtitleHelper.resolveMimeType("episode01.srt"))
    assertEquals(ExternalSubtitleHelper.MIME_VTT, ExternalSubtitleHelper.resolveMimeType("captions.VTT?dl=1"))
    assertEquals(ExternalSubtitleHelper.MIME_SSA, ExternalSubtitleHelper.resolveMimeType("anime.ass"))
    assertEquals(ExternalSubtitleHelper.MIME_SSA, ExternalSubtitleHelper.resolveMimeType("anime.ssa"))
    assertEquals(ExternalSubtitleHelper.MIME_TTML, ExternalSubtitleHelper.resolveMimeType("subs.ttml"))
    assertEquals(ExternalSubtitleHelper.MIME_SUBRIP, ExternalSubtitleHelper.resolveMimeType("unknown"))

    assertTrue(ExternalSubtitleHelper.isSubtitleFileName("movie.srt"))
    assertTrue(ExternalSubtitleHelper.isSubtitleFileName("movie.vtt"))
    assertTrue(ExternalSubtitleHelper.isSubtitleFileName("movie.ass"))
    assertFalse(ExternalSubtitleHelper.isSubtitleFileName("movie.mp4"))
  }

  @Test
  fun abRangeHelper_validatesSwapsAndFormatsMarks() {
    assertNull(AbRangeHelper.buildTimeRange(null, 10_000L, 60_000L))
    assertNull(AbRangeHelper.buildTimeRange(5_000L, 5_400L, 60_000L)) // < 1 sec apart
    val swapped = AbRangeHelper.buildTimeRange(25_000L, 10_000L, 60_000L)
    assertNotNull(swapped)
    assertEquals(10L, swapped!!.startSeconds)
    assertEquals(25L, swapped.endSeconds)

    val clamped = AbRangeHelper.buildTimeRange(5_000L, 120_000L, 60_000L)
    assertEquals(5L, clamped!!.startSeconds)
    assertEquals(60L, clamped.endSeconds)

    assertEquals("--:--", AbRangeHelper.formatMark(null))
    assertEquals("01:05", AbRangeHelper.formatMark(65_000L))
  }

  @Test
  fun recentExternalAndPlayCountPolicies_dedupeIncrementAndCap() {
    val first = RecentExternalMedia("content://a", "A.mp4", "video/mp4", 10L, 100L)
    val second = RecentExternalMedia("content://b", "B.mp4", "video/mp4", 20L, 200L)
    val updatedFirst = first.copy(lastOpenedMs = 300L)

    val list1 = PlayerResumePolicy.upsertRecentExternal(listOf(first, second), updatedFirst, maxEntries = 2)
    assertEquals(2, list1.size)
    assertEquals("content://a", list1[0].uri)
    assertEquals("content://b", list1[1].uri)

    val third = RecentExternalMedia("content://c", "C.mp4", "video/mp4", 30L, 400L)
    val list2 = PlayerResumePolicy.upsertRecentExternal(list1, third, maxEntries = 2)
    assertEquals(listOf("content://c", "content://a"), list2.map { it.uri })

    val counts1 = PlayerResumePolicy.incrementPlayCount(emptyMap(), "k1", maxEntries = 2)
    val counts2 = PlayerResumePolicy.incrementPlayCount(counts1, "k1", maxEntries = 2)
    val counts3 = PlayerResumePolicy.incrementPlayCount(counts2, "k2", maxEntries = 2)
    val counts4 = PlayerResumePolicy.incrementPlayCount(counts3, "k3", maxEntries = 2)
    assertEquals(2, counts3["k1"])
    assertEquals(2, counts4.size)
    assertFalse(counts4.containsKey("k1"))
    assertEquals(1, counts4["k2"])
    assertEquals(1, counts4["k3"])
  }
}

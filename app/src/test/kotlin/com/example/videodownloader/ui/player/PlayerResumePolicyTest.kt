package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerResumePolicyTest {

  @Test
  fun buildKey_prefersContentUriAndFallsBackToId() {
    assertEquals("content://media/external/video/42", PlayerResumePolicy.buildKey("id-1", " content://media/external/video/42 "))
    assertEquals("id-1", PlayerResumePolicy.buildKey("id-1", "   "))
  }

  @Test
  fun shouldSavePosition_respectsStartTailRatioAndShortDuration() {
    assertFalse(PlayerResumePolicy.shouldSavePosition(4_999L, 120_000L))
    assertFalse(PlayerResumePolicy.shouldSavePosition(10_000L, 15_000L)) // too short (< 20s)
    assertTrue(PlayerResumePolicy.shouldSavePosition(10_000L, 120_000L))
    assertTrue(PlayerResumePolicy.shouldSavePosition(10_000L, 0L)) // unknown duration
    assertFalse(PlayerResumePolicy.shouldSavePosition(116_000L, 120_000L)) // >= 95%
    assertFalse(PlayerResumePolicy.shouldSavePosition(96_000L, 100_000L)) // tail <= 5s
    assertTrue(PlayerResumePolicy.shouldSavePosition(94_000L, 100_000L))
  }

  @Test
  fun resolveResumePosition_clearsInvalidOrCompletedPositions() {
    assertEquals(42_000L, PlayerResumePolicy.resolveResumePosition(42_000L, 120_000L))
    assertEquals(0L, PlayerResumePolicy.resolveResumePosition(118_000L, 120_000L))
    assertEquals(0L, PlayerResumePolicy.resolveResumePosition(2_000L, 120_000L))
  }

  @Test
  fun sanitizeSpeedAndResizeMode_fallbackToSafeDefaults() {
    assertEquals(1.25f, PlayerResumePolicy.sanitizeSpeed(1.25f), 0.001f)
    assertEquals(3.0f, PlayerResumePolicy.sanitizeSpeed(9.0f), 0.001f)
    assertEquals(1.0f, PlayerResumePolicy.sanitizeSpeed(Float.NaN), 0.001f)
    assertEquals(SavedPlayerSettings.RESIZE_ZOOM, PlayerResumePolicy.sanitizeResizeMode(SavedPlayerSettings.RESIZE_ZOOM))
    assertEquals(SavedPlayerSettings.RESIZE_FILL, PlayerResumePolicy.sanitizeResizeMode(SavedPlayerSettings.RESIZE_FILL))
    assertEquals(SavedPlayerSettings.RESIZE_FIT, PlayerResumePolicy.sanitizeResizeMode(99))
  }

  @Test
  fun prunePositions_keepsMostRecentEntries() {
    val entries =
      mapOf(
        "old" to SavedPlayerPosition(positionMs = 10_000L, updatedAtMs = 100L),
        "mid" to SavedPlayerPosition(positionMs = 20_000L, updatedAtMs = 200L),
        "new" to SavedPlayerPosition(positionMs = 30_000L, updatedAtMs = 300L),
      )

    val pruned = PlayerResumePolicy.prunePositions(entries, maxEntries = 2)
    assertEquals(2, pruned.size)
    assertTrue(pruned.containsKey("new"))
    assertTrue(pruned.containsKey("mid"))
    assertFalse(pruned.containsKey("old"))
  }
}

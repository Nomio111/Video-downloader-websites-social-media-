package com.example.videodownloader.ui.player

import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControlsHelperTest {

  @Test
  fun repeatCycle_cyclesOffAllOneAndSafelyDecodesUnknownCode() {
    assertEquals(RepeatCycle.ALL, RepeatCycle.OFF.next())
    assertEquals(RepeatCycle.ONE, RepeatCycle.ALL.next())
    assertEquals(RepeatCycle.OFF, RepeatCycle.ONE.next())
    assertEquals(RepeatCycle.OFF, RepeatCycle.fromCode(0))
    assertEquals(RepeatCycle.ALL, RepeatCycle.fromCode(1))
    assertEquals(RepeatCycle.ONE, RepeatCycle.fromCode(2))
    assertEquals(RepeatCycle.OFF, RepeatCycle.fromCode(99))
  }

  @Test
  fun classifyGesture_distinguishesHorizontalLeftBrightnessAndRightVolume() {
    assertEquals(
      PlayerGestureMode.SEEK_HORIZONTAL,
      PlayerGestureHelper.classifyGesture(dragX = 40f, dragY = 10f, startX = 100f, surfaceWidthPx = 1000f, allowBrightness = true),
    )
    assertEquals(
      PlayerGestureMode.BRIGHTNESS_LEFT,
      PlayerGestureHelper.classifyGesture(dragX = 10f, dragY = -50f, startX = 200f, surfaceWidthPx = 1000f, allowBrightness = true),
    )
    assertEquals(
      PlayerGestureMode.VOLUME_RIGHT,
      PlayerGestureHelper.classifyGesture(dragX = 5f, dragY = -40f, startX = 750f, surfaceWidthPx = 1000f, allowBrightness = true),
    )
    // Audio-only disables left-side brightness and maps vertical drag to volume.
    assertEquals(
      PlayerGestureMode.VOLUME_RIGHT,
      PlayerGestureHelper.classifyGesture(dragX = 5f, dragY = -40f, startX = 100f, surfaceWidthPx = 1000f, allowBrightness = false),
    )
  }

  @Test
  fun seekAndLevelHelpers_computeExpectedPreviewsAndClampLevels() {
    val delta = PlayerGestureHelper.computeSeekDeltaMs(dragX = 500f, surfaceWidthPx = 1000f, durationMs = 600_000L)
    assertEquals(60_000L, delta) // half width * capped 120s window
    assertEquals(180_000L, PlayerGestureHelper.computeTargetSeekMs(120_000L, delta, 600_000L))
    assertEquals(0L, PlayerGestureHelper.computeTargetSeekMs(10_000L, -30_000L, 600_000L))
    assertEquals("+00:42 → 14:15", PlayerGestureHelper.formatSeekPreview(42_000L, 855_000L))
    assertEquals("-00:18 → 09:12", PlayerGestureHelper.formatSeekPreview(-18_000L, 552_000L))

    val louder = PlayerGestureHelper.computeAdjustedLevel(startLevel = 0.5f, totalDragY = -360f, surfaceHeightPx = 1000f)
    assertEquals(1.0f, louder, 0.001f)
    assertEquals(100, PlayerGestureHelper.toPercent(louder))
    val quieter = PlayerGestureHelper.computeAdjustedLevel(startLevel = 0.2f, totalDragY = 500f, surfaceHeightPx = 1000f)
    assertEquals(0.0f, quieter, 0.001f)
    assertEquals(0, PlayerGestureHelper.toPercent(quieter))
  }

  @Test
  fun playlistHelper_handlesOffAllAndShuffle() {
    assertNull(PlayerPlaylistHelper.nextIndex(currentIndex = 2, size = 3, repeatCycle = RepeatCycle.OFF, shuffleEnabled = false))
    assertEquals(0, PlayerPlaylistHelper.nextIndex(currentIndex = 2, size = 3, repeatCycle = RepeatCycle.ALL, shuffleEnabled = false))
    assertNull(PlayerPlaylistHelper.previousIndex(currentIndex = 0, size = 3, repeatCycle = RepeatCycle.OFF, shuffleEnabled = false))
    assertEquals(2, PlayerPlaylistHelper.previousIndex(currentIndex = 0, size = 3, repeatCycle = RepeatCycle.ALL, shuffleEnabled = false))
    assertEquals(0, PlayerPlaylistHelper.nextIndex(currentIndex = 0, size = 1, repeatCycle = RepeatCycle.ALL, shuffleEnabled = true))
    assertNull(PlayerPlaylistHelper.nextIndex(currentIndex = 0, size = 1, repeatCycle = RepeatCycle.OFF, shuffleEnabled = true))

    val random = Random(42)
    repeat(20) {
      val next = PlayerPlaylistHelper.nextIndex(currentIndex = 1, size = 4, repeatCycle = RepeatCycle.OFF, shuffleEnabled = true, random = random)
      assertNotEquals(1, next)
      assertTrue(next in 0..3)
    }
  }

  @Test
  fun timerAndTrackHelpers_formatReadableLabels() {
    assertEquals("00:00", PlayerTimerAndTrackHelper.formatSleepTimerRemaining(-5))
    assertEquals("14:32", PlayerTimerAndTrackHelper.formatSleepTimerRemaining(14 * 60 + 32))
    assertEquals("1:00:00", PlayerTimerAndTrackHelper.formatSleepTimerRemaining(3_600))

    assertEquals("Commentary (English)", PlayerTimerAndTrackHelper.formatTrackLabel("Commentary", "en", "Audio", 0, Locale.US))
    assertEquals("Japanese", PlayerTimerAndTrackHelper.formatTrackLabel(null, "ja", "Audio", 0, Locale.US))
    assertEquals("Subtitle 2", PlayerTimerAndTrackHelper.formatTrackLabel(null, "und", "Subtitle", 1, Locale.US))
  }

  @Test
  fun isInsideGestureZone_ignoresTopAndBottomBarsAndAllowsMiddle() {
    val h = 1000f
    assertTrue(!PlayerGestureHelper.isInsideGestureZone(startY = 50f, surfaceHeightPx = h))
    assertTrue(!PlayerGestureHelper.isInsideGestureZone(startY = 159f, surfaceHeightPx = h))
    assertTrue(PlayerGestureHelper.isInsideGestureZone(startY = 160f, surfaceHeightPx = h))
    assertTrue(PlayerGestureHelper.isInsideGestureZone(startY = 500f, surfaceHeightPx = h))
    assertTrue(PlayerGestureHelper.isInsideGestureZone(startY = 820f, surfaceHeightPx = h))
    assertTrue(!PlayerGestureHelper.isInsideGestureZone(startY = 821f, surfaceHeightPx = h))
    assertTrue(!PlayerGestureHelper.isInsideGestureZone(startY = 980f, surfaceHeightPx = h))
    assertTrue(PlayerGestureHelper.isInsideGestureZone(startY = 0f, surfaceHeightPx = 0f))
  }

  @Test
  fun pipAspectRatio_clampsOutOfRangeAndInvalidSizes() {
    assertEquals(16 to 9, PlayerPipActionsHelper.computeSafeAspectRatio(0, 1080))
    assertEquals(16 to 9, PlayerPipActionsHelper.computeSafeAspectRatio(1920, -1))
    assertEquals(1920 to 1080, PlayerPipActionsHelper.computeSafeAspectRatio(1920, 1080))
    assertEquals(1080 to 1920, PlayerPipActionsHelper.computeSafeAspectRatio(1080, 1920))
    assertEquals(16 to 9, PlayerPipActionsHelper.computeSafeAspectRatio(3000, 500))
    assertEquals(16 to 9, PlayerPipActionsHelper.computeSafeAspectRatio(300, 1200))
  }

  @Test
  fun pipResolveActionCommands_adaptsToMaxActionsAndPreset() {
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_PREV, PlayerPipActionsHelper.CMD_REWIND_10, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10, PlayerPipActionsHelper.CMD_NEXT),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 5, hasPlaylist = true, preferredMode = PipControlMode.SEEK),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_PREV, PlayerPipActionsHelper.CMD_TOGGLE_MUTE, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10, PlayerPipActionsHelper.CMD_NEXT),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 5, hasPlaylist = true, preferredMode = PipControlMode.MUTE_AND_SKIP),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_REWIND_10, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10, PlayerPipActionsHelper.CMD_TOGGLE_MUTE),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 4, hasPlaylist = true, preferredMode = PipControlMode.SEEK),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_PREV, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_NEXT, PlayerPipActionsHelper.CMD_TOGGLE_MUTE),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 4, hasPlaylist = true, preferredMode = PipControlMode.PLAYLIST),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_REWIND_10, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10, PlayerPipActionsHelper.CMD_TOGGLE_MUTE),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 4, hasPlaylist = false, preferredMode = PipControlMode.SEEK),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_PREV, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_NEXT),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 3, hasPlaylist = true, preferredMode = PipControlMode.PLAYLIST),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_TOGGLE_MUTE, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 3, hasPlaylist = true, preferredMode = PipControlMode.MUTE_AND_SKIP),
    )
    assertEquals(
      listOf(PlayerPipActionsHelper.CMD_REWIND_10, PlayerPipActionsHelper.CMD_TOGGLE_PLAY, PlayerPipActionsHelper.CMD_FORWARD_10),
      PlayerPipActionsHelper.resolveActionCommands(maxActions = 3, hasPlaylist = false, preferredMode = PipControlMode.PLAYLIST),
    )
  }

  @Test
  fun pipFittedRectBounds_computesLetterboxAndPillarboxCorrectly() {
    // 16:9 video inside 1000x2000 portrait container -> letterboxed vertically
    val portrait = PlayerPipActionsHelper.computeFittedRectBounds(0, 0, 1000, 2000, 1920, 1080)!!
    assertEquals(0, portrait[0])
    assertEquals(1000, portrait[2])
    assertEquals(562, portrait[3] - portrait[1])
    assertEquals(719, portrait[1])

    // 9:16 video inside 2000x1000 landscape container -> pillarboxed horizontally
    val landscape = PlayerPipActionsHelper.computeFittedRectBounds(0, 0, 2000, 1000, 1080, 1920)!!
    assertEquals(0, landscape[1])
    assertEquals(1000, landscape[3])
    assertEquals(562, landscape[2] - landscape[0])
    assertEquals(719, landscape[0])
  }
}

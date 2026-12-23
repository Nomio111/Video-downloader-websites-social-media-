package com.example.videodownloader.ui.player

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** Three-state repeat cycle for playlist/track playback. */
enum class RepeatCycle(val code: Int) {
  OFF(0),
  ALL(1),
  ONE(2);

  fun next(): RepeatCycle =
    when (this) {
      OFF -> ALL
      ALL -> ONE
      ONE -> OFF
    }

  companion object {
    fun fromCode(code: Int): RepeatCycle = entries.firstOrNull { it.code == code } ?: OFF
  }
}

/** Detected swipe gesture axis inside the player surface. */
enum class PlayerGestureMode {
  NONE,
  SEEK_HORIZONTAL,
  BRIGHTNESS_LEFT,
  VOLUME_RIGHT,
}

/** Pure Kotlin helper for brightness/volume/seek swipe calculations. */
object PlayerGestureHelper {
  const val TOP_DEAD_ZONE_RATIO = 0.16f
  const val BOTTOM_DEAD_ZONE_RATIO = 0.18f

  /**
   * Returns true when a gesture starting at [startY] is inside the interactive middle area
   * (excluding the top toolbar/status zone and the bottom seekbar/actions zone).
   */
  fun isInsideGestureZone(
    startY: Float,
    surfaceHeightPx: Float,
    topRatio: Float = TOP_DEAD_ZONE_RATIO,
    bottomRatio: Float = BOTTOM_DEAD_ZONE_RATIO,
  ): Boolean {
    if (surfaceHeightPx <= 0f) return true
    val minY = surfaceHeightPx * topRatio.coerceIn(0f, 0.4f)
    val maxY = surfaceHeightPx * (1f - bottomRatio.coerceIn(0f, 0.4f))
    return startY in minY..maxY
  }

  fun classifyGesture(
    dragX: Float,
    dragY: Float,
    startX: Float,
    surfaceWidthPx: Float,
    allowBrightness: Boolean,
  ): PlayerGestureMode {
    if (abs(dragX) >= abs(dragY)) {
      return PlayerGestureMode.SEEK_HORIZONTAL
    }
    val isLeftHalf = surfaceWidthPx > 0f && startX < surfaceWidthPx / 2f
    return when {
      isLeftHalf && allowBrightness -> PlayerGestureMode.BRIGHTNESS_LEFT
      else -> PlayerGestureMode.VOLUME_RIGHT
    }
  }

  /**
   * Computes a smooth seek offset from a horizontal drag distance.
   * Swiping across the full width seeks up to min(duration, 120s), or 60s if duration is unknown.
   */
  fun computeSeekDeltaMs(dragX: Float, surfaceWidthPx: Float, durationMs: Long): Long {
    if (surfaceWidthPx <= 0f) return 0L
    val maxWindowMs =
      if (durationMs > 0L) {
        durationMs.coerceIn(30_000L, 120_000L)
      } else {
        60_000L
      }
    return ((dragX / surfaceWidthPx) * maxWindowMs).toLong()
  }

  fun computeTargetSeekMs(startPositionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
    return (startPositionMs + deltaMs).coerceIn(0L, maxPos)
  }

  fun formatSeekPreview(deltaMs: Long, targetMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    val deltaText = PlayerFormatHelper.formatPlayerTimeMs(abs(deltaMs))
    val targetText = PlayerFormatHelper.formatPlayerTimeMs(targetMs)
    return "$sign$deltaText → $targetText"
  }

  /** Upward drag (negative dragY) increases normalized level [0f..1f]. */
  fun computeAdjustedLevel(startLevel: Float, totalDragY: Float, surfaceHeightPx: Float): Float {
    if (surfaceHeightPx <= 0f) return startLevel.coerceIn(0f, 1f)
    val sensitivity = 0.72f
    val delta = -totalDragY / (surfaceHeightPx * sensitivity)
    return (startLevel + delta).coerceIn(0f, 1f)
  }

  fun toPercent(level: Float): Int = (level.coerceIn(0f, 1f) * 100f).roundToInt()
}

/** Pure Kotlin helper for playlist next/previous with RepeatCycle and Shuffle support. */
object PlayerPlaylistHelper {
  fun nextIndex(
    currentIndex: Int,
    size: Int,
    repeatCycle: RepeatCycle,
    shuffleEnabled: Boolean,
    random: Random = Random.Default,
  ): Int? {
    if (size <= 0) return null
    if (size == 1) return if (repeatCycle == RepeatCycle.ALL) 0 else null
    if (shuffleEnabled) {
      val candidates = (0 until size).filter { it != currentIndex }
      return candidates[random.nextInt(candidates.size)]
    }
    return when {
      currentIndex in 0 until size - 1 -> currentIndex + 1
      repeatCycle == RepeatCycle.ALL -> 0
      else -> null
    }
  }

  fun previousIndex(
    currentIndex: Int,
    size: Int,
    repeatCycle: RepeatCycle,
    shuffleEnabled: Boolean,
    random: Random = Random.Default,
  ): Int? {
    if (size <= 0) return null
    if (size == 1) return if (repeatCycle == RepeatCycle.ALL) 0 else null
    if (shuffleEnabled) {
      val candidates = (0 until size).filter { it != currentIndex }
      return candidates[random.nextInt(candidates.size)]
    }
    return when {
      currentIndex > 0 -> currentIndex - 1
      repeatCycle == RepeatCycle.ALL -> size - 1
      else -> null
    }
  }
}

/** Represents a selectable embedded audio or subtitle track inside Media3. */
data class PlayerTrackItem(
  val groupIndex: Int,
  val trackIndex: Int,
  val label: String,
  val isSelected: Boolean,
)

object PlayerTimerAndTrackHelper {
  val SLEEP_TIMER_OPTIONS_MINUTES: List<Int> = listOf(15, 30, 60)

  fun formatSleepTimerRemaining(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatTrackLabel(
    rawLabel: String?,
    languageCode: String?,
    fallbackPrefix: String,
    index: Int,
    displayLocale: Locale = Locale.getDefault(),
  ): String {
    val cleanLabel = rawLabel?.trim()?.takeIf { it.isNotEmpty() }
    val cleanLang =
      languageCode
        ?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }
        ?.let { code ->
          val display = Locale.forLanguageTag(code).getDisplayLanguage(displayLocale)
          if (display.isNotBlank() && !display.equals(code, ignoreCase = true)) {
            display.replaceFirstChar { it.titlecase(displayLocale) }
          } else {
            code.uppercase(Locale.US)
          }
        }
    return when {
      cleanLabel != null && cleanLang != null && !cleanLabel.contains(cleanLang, ignoreCase = true) ->
        "$cleanLabel ($cleanLang)"
      cleanLabel != null -> cleanLabel
      cleanLang != null -> cleanLang
      else -> "$fallbackPrefix ${index + 1}"
    }
  }
}

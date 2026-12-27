package com.example.videodownloader.ui.player

import kotlin.math.roundToInt

enum class EqualizerPreset(val code: Int, val bassStrength: Int, val curve5Mb: List<Int>) {
  NORMAL(0, 0, listOf(0, 0, 0, 0, 0)),
  CINEMA(1, 350, listOf(300, 100, -100, 200, 350)),
  VOICE(2, 0, listOf(-250, -50, 450, 350, -100)),
  BASS(3, 650, listOf(650, 400, 0, -50, 100)),
  ROCK(4, 300, listOf(450, 150, -150, 300, 500)),
  CLASSICAL(5, 100, listOf(300, 100, 0, 250, 400)),
  CUSTOM(6, 0, listOf(0, 0, 0, 0, 0));

  companion object {
    val SELECTABLE_PRESETS: List<EqualizerPreset> =
      listOf(NORMAL, CINEMA, VOICE, BASS, ROCK, CLASSICAL)

    fun fromCode(code: Int): EqualizerPreset = entries.firstOrNull { it.code == code } ?: NORMAL
  }
}

data class EqualizerBandInfo(
  val index: Int,
  val centerFreqHz: Int,
  val minLevelMb: Int,
  val maxLevelMb: Int,
  val levelMb: Int,
)

data class EqualizerSettings(
  val enabled: Boolean = false,
  val preset: EqualizerPreset = EqualizerPreset.NORMAL,
  val customBandLevelsMb: List<Int> = emptyList(),
  val bassBoostStrength: Int = 0, // 0..1000 per Android BassBoost API
)

/** Pure Kotlin helpers for Android Equalizer / BassBoost math and preset interpolation. */
object EqualizerHelper {
  const val MIN_BASS_STRENGTH = 0
  const val MAX_BASS_STRENGTH = 1000

  fun sanitizeBassStrength(raw: Int): Int = raw.coerceIn(MIN_BASS_STRENGTH, MAX_BASS_STRENGTH)

  fun bassStrengthToPercent(strength: Int): Int =
    ((sanitizeBassStrength(strength) * 100f) / MAX_BASS_STRENGTH).roundToInt().coerceIn(0, 100)

  fun percentToBassStrength(percent: Int): Int =
    ((percent.coerceIn(0, 100) * MAX_BASS_STRENGTH) / 100f).roundToInt().coerceIn(MIN_BASS_STRENGTH, MAX_BASS_STRENGTH)

  /**
   * Maps a 5-band preset curve linearly onto any device band count (usually 5, sometimes 6–10)
   * and clamps each value to `[minLevelMb, maxLevelMb]`.
   */
  fun resolveBandLevelsMb(
    settings: EqualizerSettings,
    bandCount: Int,
    minLevelMb: Int,
    maxLevelMb: Int,
  ): List<Int> {
    if (bandCount <= 0) return emptyList()
    val lo = minOf(minLevelMb, maxLevelMb)
    val hi = maxOf(minLevelMb, maxLevelMb)
    if (settings.preset == EqualizerPreset.CUSTOM && settings.customBandLevelsMb.isNotEmpty()) {
      return List(bandCount) { idx ->
        (settings.customBandLevelsMb.getOrNull(idx) ?: 0).coerceIn(lo, hi)
      }
    }
    val curve = settings.preset.curve5Mb
    if (bandCount == curve.size) {
      return curve.map { it.coerceIn(lo, hi) }
    }
    if (bandCount == 1) {
      return listOf(curve[curve.size / 2].coerceIn(lo, hi))
    }
    return List(bandCount) { idx ->
      val pos = (idx.toFloat() / (bandCount - 1).toFloat()) * (curve.size - 1)
      val leftIdx = pos.toInt().coerceIn(0, curve.lastIndex)
      val rightIdx = (leftIdx + 1).coerceIn(0, curve.lastIndex)
      val frac = pos - leftIdx
      val interpolated = curve[leftIdx] + (curve[rightIdx] - curve[leftIdx]) * frac
      interpolated.roundToInt().coerceIn(lo, hi)
    }
  }

  fun formatBandFreq(freqHz: Int): String =
    when {
      freqHz >= 1000 && freqHz % 1000 == 0 -> "${freqHz / 1000} kHz"
      freqHz >= 1000 -> String.format(java.util.Locale.US, "%.1f kHz", freqHz / 1000f)
      else -> "$freqHz Hz"
    }
}

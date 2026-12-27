package com.example.videodownloader.ui.player

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat

enum class SubtitleTextColor(val code: Int, val rgb: Int) {
  WHITE(0, 0xFFFFFF),
  YELLOW(1, 0xFFE066),
  CYAN(2, 0x80DEEA),
  PINK(3, 0xFFB7D5),
  GREEN(4, 0xA5D6A7);

  fun toComposeColor(): Color = Color(0xFF000000L or rgb.toLong())

  companion object {
    fun fromCode(code: Int): SubtitleTextColor = entries.firstOrNull { it.code == code } ?: WHITE
  }
}

enum class SubtitleBgColor(val code: Int, val rgb: Int) {
  BLACK(0, 0x000000),
  DARK_GRAY(1, 0x2A2D34),
  NAVY(2, 0x152238);

  fun toComposeColor(opacityPercent: Int): Color =
    Color(SubtitleStyleHelper.combineArgb(rgb, opacityPercent))

  companion object {
    fun fromCode(code: Int): SubtitleBgColor = entries.firstOrNull { it.code == code } ?: BLACK
  }
}

enum class SubtitleEdgeStyle(val code: Int) {
  NONE(0),
  DROP_SHADOW(1),
  OUTLINE(2);

  companion object {
    fun fromCode(code: Int): SubtitleEdgeStyle = entries.firstOrNull { it.code == code } ?: DROP_SHADOW
  }
}

/** Persistent visual style for primary ExoPlayer SubtitleView and secondary DualSubtitleOverlay. */
data class SubtitleStyleSettings(
  val textColor: SubtitleTextColor = SubtitleTextColor.WHITE,
  val bgColor: SubtitleBgColor = SubtitleBgColor.BLACK,
  val bgOpacityPercent: Int = DEFAULT_BG_OPACITY_PERCENT,
  val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.DROP_SHADOW,
  val bottomPaddingPercent: Int = DEFAULT_BOTTOM_PADDING_PERCENT,
) {
  val isDefault: Boolean
    get() =
      textColor == SubtitleTextColor.WHITE &&
        bgColor == SubtitleBgColor.BLACK &&
        bgOpacityPercent == DEFAULT_BG_OPACITY_PERCENT &&
        edgeStyle == SubtitleEdgeStyle.DROP_SHADOW &&
        bottomPaddingPercent == DEFAULT_BOTTOM_PADDING_PERCENT

  companion object {
    const val MIN_BG_OPACITY_PERCENT = 0
    const val MAX_BG_OPACITY_PERCENT = 100
    const val DEFAULT_BG_OPACITY_PERCENT = 55

    const val MIN_BOTTOM_PADDING_PERCENT = 2
    const val MAX_BOTTOM_PADDING_PERCENT = 30
    const val DEFAULT_BOTTOM_PADDING_PERCENT = 8
  }
}

/** Pure Kotlin helpers for subtitle style math and Media3 CaptionStyleCompat mapping. */
object SubtitleStyleHelper {
  fun sanitizeOpacityPercent(raw: Int): Int =
    raw.coerceIn(
      SubtitleStyleSettings.MIN_BG_OPACITY_PERCENT,
      SubtitleStyleSettings.MAX_BG_OPACITY_PERCENT,
    )

  fun sanitizeBottomPaddingPercent(raw: Int): Int =
    raw.coerceIn(
      SubtitleStyleSettings.MIN_BOTTOM_PADDING_PERCENT,
      SubtitleStyleSettings.MAX_BOTTOM_PADDING_PERCENT,
    )

  fun combineArgb(rgb: Int, opacityPercent: Int): Int {
    val pct = sanitizeOpacityPercent(opacityPercent)
    val alpha = ((pct * 255) / 100).coerceIn(0, 255)
    return (alpha shl 24) or (rgb and 0x00FFFFFF)
  }

  fun toBottomPaddingFraction(style: SubtitleStyleSettings): Float =
    sanitizeBottomPaddingPercent(style.bottomPaddingPercent) / 100f

  @OptIn(UnstableApi::class)
  fun buildCaptionStyleCompat(style: SubtitleStyleSettings): CaptionStyleCompat {
    val fg = (0xFF shl 24) or (style.textColor.rgb and 0x00FFFFFF)
    val bg = combineArgb(style.bgColor.rgb, style.bgOpacityPercent)
    val edgeType =
      when (style.edgeStyle) {
        SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
        SubtitleEdgeStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
      }
    val edgeColor =
      if (style.edgeStyle == SubtitleEdgeStyle.NONE) AndroidColor.TRANSPARENT else AndroidColor.BLACK
    return CaptionStyleCompat(
      fg,
      bg,
      AndroidColor.TRANSPARENT,
      edgeType,
      edgeColor,
      Typeface.DEFAULT,
    )
  }
}

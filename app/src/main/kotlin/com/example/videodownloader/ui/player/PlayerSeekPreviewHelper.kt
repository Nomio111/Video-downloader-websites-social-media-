package com.example.videodownloader.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object SeekThumbnailCache {
  private val cache =
    object : LruCache<String, Bitmap>(24) {}

  fun get(key: String): Bitmap? = cache.get(key)
  fun put(key: String, bmp: Bitmap) {
    cache.put(key, bmp)
  }
}

internal fun formatSeekPreviewLabel(
  targetPositionMs: Long,
  currentPositionMs: Long,
): String {
  val targetText = PlayerFormatHelper.formatPlayerTimeMs(targetPositionMs.coerceAtLeast(0L))
  if (currentPositionMs < 0L) return targetText
  val deltaMs = targetPositionMs - currentPositionMs
  if (abs(deltaMs) < 1_000L) return targetText
  val sign = if (deltaMs > 0L) "+" else "-"
  val deltaText = PlayerFormatHelper.formatPlayerTimeMs(abs(deltaMs))
  return "$targetText [$sign$deltaText]"
}

@Composable
internal fun PlayerSeekThumbnailPopup(
  contentUri: String,
  positionMs: Long,
  currentPositionMs: Long = -1L,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isPreview = LocalInspectionMode.current
  val bucketSec = (positionMs.coerceAtLeast(0L) / 2_000L) * 2L
  val cacheKey = "${contentUri}_$bucketSec"
  var previewBitmap by remember(cacheKey) { mutableStateOf(if (isPreview) null else SeekThumbnailCache.get(cacheKey)) }
  val popupColor = Color(0xFF1A1A1A).copy(alpha = 0.92f)

  LaunchedEffect(cacheKey, isPreview) {
    if (isPreview || previewBitmap != null) return@LaunchedEffect
    val loaded = loadSeekPreviewFrame(context, contentUri, bucketSec * 1_000L)
    if (loaded != null) {
      SeekThumbnailCache.put(cacheKey, loaded)
      previewBitmap = loaded
    }
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Surface(
      color = popupColor,
      shape = RoundedCornerShape(10.dp),
      shadowElevation = 6.dp,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(5.dp),
      ) {
        val bmp = previewBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier
                .width(148.dp)
                .height(84.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF141414)),
          )
        } else if (isPreview) {
          Box(
            modifier =
              Modifier
                .width(148.dp)
                .height(84.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                  Brush.linearGradient(
                    colors = listOf(Color(0xFF6B4E71), Color(0xFFC297B8), Color(0xFF3E4A61)),
                  ),
                ),
          )
        }
        Text(
          text = formatSeekPreviewLabel(positionMs, currentPositionMs),
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(top = if (bmp != null || isPreview) 5.dp else 2.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        )
      }
    }
    Canvas(modifier = Modifier.width(14.dp).height(7.dp)) {
      val path =
        Path().apply {
          moveTo(0f, 0f)
          lineTo(size.width, 0f)
          lineTo(size.width / 2f, size.height)
          close()
        }
      drawPath(path, color = popupColor)
    }
  }
}

internal fun computeNormalizedMarkerFractions(
  positionsMs: List<Long>,
  durationMs: Long,
): List<Float> {
  if (durationMs <= 0L) return emptyList()
  val denom = durationMs.toFloat()
  return positionsMs.map { (it.toFloat() / denom).coerceIn(0f, 1f) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerCircularSeekBar(
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit,
  modifier: Modifier = Modifier,
  activeColor: Color = MaterialTheme.colorScheme.primary,
  inactiveColor: Color = Color.White.copy(alpha = 0.34f),
  thumbColor: Color = Color.White,
  markerFractions: List<Float> = emptyList(),
  highlightStartFraction: Float? = null,
  highlightEndFraction: Float? = null,
  highlightColor: Color = Color(0xFFFFD54F),
) {
  val interactionSource = remember { MutableInteractionSource() }
  val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
  val fraction = ((value - valueRange.start) / rangeSpan).coerceIn(0f, 1f)

  Slider(
    value = value.coerceIn(valueRange.start, valueRange.endInclusive),
    valueRange = valueRange,
    onValueChange = onValueChange,
    onValueChangeFinished = onValueChangeFinished,
    interactionSource = interactionSource,
    modifier = modifier.height(28.dp),
    thumb = {
      Box(
        modifier =
          Modifier
            .size(14.dp)
            .shadow(3.dp, CircleShape)
            .background(thumbColor, CircleShape)
            .border(1.dp, activeColor.copy(alpha = 0.35f), CircleShape),
      )
    },
    track = {
      Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
        val trackHeightPx = 3.5.dp.toPx()
        val trackTop = (size.height - trackHeightPx) / 2f
        val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

        // Inactive base track
        drawRoundRect(
          color = inactiveColor,
          topLeft = Offset(0f, trackTop),
          size = Size(size.width, trackHeightPx),
          cornerRadius = corner,
        )

        // Active elapsed track
        if (fraction > 0f) {
          drawRoundRect(
            color = activeColor,
            topLeft = Offset(0f, trackTop),
            size = Size(size.width * fraction, trackHeightPx),
            cornerRadius = corner,
          )
        }

        // A→B highlight range & boundary ticks
        val startFrac = highlightStartFraction?.coerceIn(0f, 1f)
        val endFrac = highlightEndFraction?.coerceIn(0f, 1f)
        if (startFrac != null && endFrac != null) {
          val lo = minOf(startFrac, endFrac) * size.width
          val hi = maxOf(startFrac, endFrac) * size.width
          drawRoundRect(
            color = highlightColor.copy(alpha = 0.72f),
            topLeft = Offset(lo, trackTop),
            size = Size((hi - lo).coerceAtLeast(trackHeightPx), trackHeightPx),
            cornerRadius = corner,
          )
        }
        val tickW = 2.dp.toPx()
        val tickH = 9.dp.toPx()
        val tickTop = (size.height - tickH) / 2f
        listOfNotNull(startFrac, endFrac).forEach { tf ->
          val x = (tf * size.width - tickW / 2f).coerceIn(0f, size.width - tickW)
          drawRoundRect(
            color = highlightColor,
            topLeft = Offset(x, tickTop),
            size = Size(tickW, tickH),
            cornerRadius = CornerRadius(tickW / 2f, tickW / 2f),
          )
        }

        // Bookmark dots
        val dotRadius = 2.6.dp.toPx()
        val cy = size.height / 2f
        markerFractions.forEach { mf ->
          val cx = (mf.coerceIn(0f, 1f) * size.width).coerceIn(dotRadius, size.width - dotRadius)
          drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = dotRadius + 1.dp.toPx(), center = Offset(cx, cy))
          drawCircle(color = Color.White.copy(alpha = 0.95f), radius = dotRadius, center = Offset(cx, cy))
        }
      }
    },
  )
}

private suspend fun loadSeekPreviewFrame(
  context: Context,
  contentUri: String,
  positionMs: Long,
): Bitmap? =
  withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, Uri.parse(contentUri))
      val raw =
        retriever.getFrameAtTime(
          positionMs.coerceAtLeast(0L) * 1_000L,
          MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        ) ?: return@withContext null
      val targetW = 192
      if (raw.width > targetW && raw.height > 0) {
        val targetH = ((raw.height.toFloat() * targetW) / raw.width.toFloat()).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(raw, targetW, targetH, true).also {
          if (it != raw) raw.recycle()
        }
      } else {
        raw
      }
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

package com.example.videodownloader.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@Composable
internal fun PlayerSeekThumbnailPopup(
  contentUri: String,
  positionMs: Long,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val bucketSec = (positionMs.coerceAtLeast(0L) / 2_000L) * 2L
  val cacheKey = "${contentUri}_$bucketSec"
  var previewBitmap by remember(cacheKey) { mutableStateOf(SeekThumbnailCache.get(cacheKey)) }

  LaunchedEffect(cacheKey) {
    if (previewBitmap != null) return@LaunchedEffect
    val loaded = loadSeekPreviewFrame(context, contentUri, bucketSec * 1_000L)
    if (loaded != null) {
      SeekThumbnailCache.put(cacheKey, loaded)
      previewBitmap = loaded
    }
  }

  Surface(
    color = Color.Black.copy(alpha = 0.84f),
    shape = RoundedCornerShape(10.dp),
    shadowElevation = 6.dp,
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(4.dp),
    ) {
      val bmp = previewBitmap
      if (bmp != null) {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .width(128.dp)
              .height(72.dp)
              .clip(RoundedCornerShape(7.dp))
              .background(Color(0xFF1E1E1E)),
        )
      }
      Text(
        text = PlayerFormatHelper.formatPlayerTimeMs(positionMs),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 3.dp, bottom = 1.dp),
      )
    }
  }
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

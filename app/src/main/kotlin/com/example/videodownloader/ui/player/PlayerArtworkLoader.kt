package com.example.videodownloader.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Extracts and compresses notification artwork (embedded audio covers or sampled video frames).
 */
internal object PlayerArtworkLoader {
  fun extractCompressedAudioArtwork(context: Context, contentUri: String): Pair<ByteArray, Bitmap?>? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(contentUri))
      val rawBytes = retriever.embeddedPicture?.takeIf { it.isNotEmpty() } ?: return null
      val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
      compressBitmapForNotification(decoded)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun extractCompressedVideoFrame(
    context: Context,
    contentUri: String,
    positionMs: Long,
  ): Pair<ByteArray, Bitmap?>? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(contentUri))
      val raw =
        retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: return null
      compressBitmapForNotification(raw)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun compressBitmapForNotification(raw: Bitmap): Pair<ByteArray, Bitmap?>? {
    val maxSide = 512
    val scaled =
      if (raw.width > maxSide || raw.height > maxSide) {
        val scale = maxSide.toFloat() / maxOf(raw.width, raw.height).toFloat()
        val w = (raw.width * scale).toInt().coerceAtLeast(1)
        val h = (raw.height * scale).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(raw, w, h, true).also {
          if (it != raw) raw.recycle()
        }
      } else {
        raw
      }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
    val bytes = out.toByteArray()
    return if (bytes.isEmpty()) {
      scaled.recycle()
      null
    } else {
      bytes to scaled
    }
  }
}

package com.example.videodownloader.data

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import java.util.Collections
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Reads video resolution, duration, and preview frame thumbnails for HTTP media using MediaMetadataRetriever. */
object AndroidVideoMetadataExtractor {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val thumbnailCache = LruCache<String, Bitmap>(24)
  private val failedThumbnails: MutableSet<String> = Collections.synchronizedSet(HashSet())

  fun getCachedThumbnail(url: String): Bitmap? = thumbnailCache.get(url)

  suspend fun extractThumbnail(candidate: DetectedMedia, cookie: String?): Bitmap? {
    thumbnailCache.get(candidate.url)?.let { return it }
    if (candidate.url in failedThumbnails) return null
    if (candidate.type == DetectedMediaType.DOCUMENT || candidate.type == DetectedMediaType.AUDIO) {
      return null
    }
    val bmp =
      withTimeoutOrNull(4_500L) {
        val result = CompletableDeferred<Bitmap?>()
        scope.launch {
          val retriever = MediaMetadataRetriever()
          val frame =
            try {
              retriever.setDataSource(candidate.url, buildHeaders(candidate, cookie))
              val raw =
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                  ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
              raw?.let(::scaleThumbnail)
            } catch (_: Exception) {
              null
            } finally {
              runCatching { retriever.release() }
            }
          result.complete(frame)
        }
        result.await()
      }
    if (bmp != null) {
      thumbnailCache.put(candidate.url, bmp)
    } else {
      if (failedThumbnails.size > 120) failedThumbnails.clear()
      failedThumbnails.add(candidate.url)
    }
    return bmp
  }

  private fun scaleThumbnail(source: Bitmap): Bitmap {
    val maxWidth = 320
    if (source.width <= maxWidth || source.width <= 0 || source.height <= 0) return source
    val targetHeight = (source.height * (maxWidth.toFloat() / source.width)).toInt().coerceAtLeast(1)
    return runCatching {
      Bitmap.createScaledBitmap(source, maxWidth, targetHeight, true).also { scaled ->
        if (scaled != source) source.recycle()
      }
    }.getOrDefault(source)
  }

  private fun buildHeaders(candidate: DetectedMedia, cookie: String?): Map<String, String> =
    buildMap {
      candidate.userAgent?.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
      (candidate.referer ?: candidate.pageUrl)
        ?.takeIf { it.isNotBlank() }
        ?.let { put("Referer", it) }
      candidate.origin?.takeIf { it.isNotBlank() }?.let { put("Origin", it) }
      cookie?.takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
    }

  suspend fun extract(candidate: DetectedMedia, cookie: String?): ProbedVideoMetadata? =
    withTimeoutOrNull(4_500L) {
      val result = CompletableDeferred<ProbedVideoMetadata?>()
      scope.launch {
        val retriever = MediaMetadataRetriever()
        val extracted =
          try {
            retriever.setDataSource(candidate.url, buildHeaders(candidate, cookie))
            val width =
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height =
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val durationMs =
              retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val durationSec = durationMs?.let { (it / 1000L).toInt() }
            if (width == null && height == null && durationSec == null) {
              null
            } else {
              ProbedVideoMetadata(
                width = width,
                height = height,
                durationSeconds = durationSec,
              )
            }
          } catch (_: Exception) {
            null
          } finally {
            runCatching { retriever.release() }
          }
        result.complete(extracted)
      }
      result.await()
    }
}

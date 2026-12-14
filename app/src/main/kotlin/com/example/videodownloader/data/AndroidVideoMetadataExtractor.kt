package com.example.videodownloader.data

import android.media.MediaMetadataRetriever
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Reads video resolution and duration for progressive HTTP media using MediaMetadataRetriever. */
object AndroidVideoMetadataExtractor {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  suspend fun extract(candidate: DetectedMedia, cookie: String?): ProbedVideoMetadata? =
    withTimeoutOrNull(4_500L) {
      val result = CompletableDeferred<ProbedVideoMetadata?>()
      scope.launch {
        val retriever = MediaMetadataRetriever()
        val extracted =
          try {
            val headers =
              buildMap {
                candidate.userAgent?.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
                (candidate.referer ?: candidate.pageUrl)
                  ?.takeIf { it.isNotBlank() }
                  ?.let { put("Referer", it) }
                candidate.origin?.takeIf { it.isNotBlank() }?.let { put("Origin", it) }
                cookie?.takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
              }
            retriever.setDataSource(candidate.url, headers)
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

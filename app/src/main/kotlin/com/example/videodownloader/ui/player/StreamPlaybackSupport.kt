package com.example.videodownloader.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import com.example.videodownloader.data.DownloadedItem
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class StreamPlaybackRequest(
  val item: DownloadedItem,
  val userAgent: String? = null,
  val headers: Map<String, String> = emptyMap(),
)

/** Pure Kotlin helpers for direct HLS/DASH/MP4/audio streaming in InAppMediaPlayerDialog. */
object StreamPlaybackHelper {
  const val STREAM_ID_PREFIX = "stream:"

  fun isStreamItemId(id: String): Boolean = id.startsWith(STREAM_ID_PREFIX)

  fun canStreamInPlayer(media: DetectedMedia): Boolean {
    if (media.isDrmProtected) return false
    return when (media.type) {
      DetectedMediaType.HLS,
      DetectedMediaType.DASH,
      DetectedMediaType.VIDEO,
      DetectedMediaType.AUDIO,
      -> true
      DetectedMediaType.GIF,
      DetectedMediaType.DOCUMENT,
      -> false
    }
  }

  @OptIn(UnstableApi::class)
  fun resolveStreamMimeType(media: DetectedMedia): String {
    val ext =
      (media.extensionHint ?: media.url.substringBefore('?').substringBefore('#').substringAfterLast('.', ""))
        .lowercase(Locale.US)
    return when (media.type) {
      DetectedMediaType.HLS -> MimeTypes.APPLICATION_M3U8
      DetectedMediaType.DASH -> MimeTypes.APPLICATION_MPD
      DetectedMediaType.AUDIO ->
        when (ext) {
          "m4a", "m4b", "mp4" -> "audio/mp4"
          "ogg", "oga" -> "audio/ogg"
          "opus" -> "audio/opus"
          "flac" -> "audio/flac"
          "aac" -> "audio/aac"
          "wav" -> "audio/wav"
          else -> "audio/mpeg"
        }
      DetectedMediaType.VIDEO ->
        when (ext) {
          "webm" -> "video/webm"
          "mkv" -> "video/x-matroska"
          "mov" -> "video/quicktime"
          "3gp" -> "video/3gpp"
          else -> "video/mp4"
        }
      else -> "video/mp4"
    }
  }

  fun buildStreamHeaders(
    media: DetectedMedia,
    cookie: String?,
  ): Map<String, String> =
    buildMap {
      val referer = media.referer?.takeIf { it.isNotBlank() } ?: media.pageUrl?.takeIf { it.isNotBlank() }
      if (referer != null) put("Referer", referer)
      val origin = media.origin?.takeIf { it.isNotBlank() }
      if (origin != null) put("Origin", origin)
      val cleanCookie = cookie?.takeIf { it.isNotBlank() }
      if (cleanCookie != null) put("Cookie", cleanCookie)
    }

  fun buildStreamRequest(
    media: DetectedMedia,
    fallbackTitle: String? = null,
    fallbackUserAgent: String? = null,
    cookie: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): StreamPlaybackRequest {
    val title =
      media.title?.takeIf { it.isNotBlank() }
        ?: fallbackTitle?.takeIf { it.isNotBlank() }
        ?: media.fileName.ifBlank { media.host }
    val item =
      DownloadedItem(
        id = STREAM_ID_PREFIX + media.url,
        fileName = title,
        contentUri = media.url,
        mimeType = resolveStreamMimeType(media),
        sizeBytes = media.fileSizeBytes ?: 0L,
        savedLocation = media.host,
        dateAddedMs = nowMs,
      )
    return StreamPlaybackRequest(
      item = item,
      userAgent = media.userAgent?.takeIf { it.isNotBlank() } ?: fallbackUserAgent?.takeIf { it.isNotBlank() },
      headers = buildStreamHeaders(media, cookie),
    )
  }
}

/** In-memory registry of HTTP headers / User-Agent for active browser streams. */
object StreamPlaybackBridge {
  private val activeRequests = ConcurrentHashMap<String, StreamPlaybackRequest>()

  fun put(request: StreamPlaybackRequest) {
    activeRequests[request.item.id] = request
  }

  fun get(itemId: String): StreamPlaybackRequest? = activeRequests[itemId]

  fun remove(itemId: String) {
    activeRequests.remove(itemId)
  }
}

package com.example.videodownloader.data

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ProbeOutcome {
  data class Verified(
    val media: DetectedMedia,
    val suppressedChildUrls: Set<String> = emptySet(),
  ) : ProbeOutcome

  data class Rejected(val reason: String) : ProbeOutcome
}

data class ProbedVideoMetadata(
  val width: Int? = null,
  val height: Int? = null,
  val durationSeconds: Int? = null,
)

interface MediaProbeClient {
  suspend fun probe(candidate: DetectedMedia): ProbeOutcome
}

/**
 * Verifies captured media candidates over HTTP(S) so tiny/empty blank stubs, HTML error pages,
 * subtitle/audio-only playlists, and redundant HLS child variants are filtered out before display.
 */
class HttpMediaProbeClient(
  private val cookieProvider: (String) -> String? = { null },
  private val metadataExtractor: suspend (DetectedMedia, String?) -> ProbedVideoMetadata? = { _, _ -> null },
) : MediaProbeClient {

  override suspend fun probe(candidate: DetectedMedia): ProbeOutcome =
    withContext(Dispatchers.IO) {
      runCatching {
        when (candidate.type) {
          DetectedMediaType.HLS -> probeHls(candidate)
          DetectedMediaType.DASH -> probeDash(candidate)
          DetectedMediaType.VIDEO -> probeProgressiveVideo(candidate)
          DetectedMediaType.GIF -> probeGif(candidate)
          DetectedMediaType.AUDIO -> probeAudio(candidate)
          DetectedMediaType.DOCUMENT -> probeDocument(candidate)
        }
      }.getOrElse { err ->
        ProbeOutcome.Rejected(err.message ?: "Probe failed")
      }
    }

  private fun probeHls(candidate: DetectedMedia): ProbeOutcome {
    val result = fetchTextManifest(candidate, maxBytes = 256 * 1024)
      ?: return ProbeOutcome.Rejected("Unreachable HLS manifest")

    if (result.statusCode !in 200..299) {
      return ProbeOutcome.Rejected("HTTP ${result.statusCode}")
    }
    if (isHtmlOrBinaryNonManifest(result.contentType)) {
      return ProbeOutcome.Rejected("Non-manifest response (${result.contentType})")
    }

    return when (val parsed = HlsManifestParser.parseHls(result.finalUrl, result.body)) {
      ManifestProbeResult.Invalid -> ProbeOutcome.Rejected("Empty or invalid HLS playlist")
      is ManifestProbeResult.MasterHls -> {
        var resolvedDuration = candidate.durationSeconds
        var isDrm = parsed.isDrmProtected
        val variantUrl = parsed.firstVideoVariantUrl
        if (variantUrl != null) {
          val variantOutcome = probeVariantForDuration(candidate.copy(url = variantUrl))
          if (variantOutcome is VariantDurationCheck.EmptyOrStub) {
            return ProbeOutcome.Rejected(variantOutcome.reason)
          }
          if (variantOutcome is VariantDurationCheck.Valid) {
            resolvedDuration = variantOutcome.durationSeconds ?: resolvedDuration
            isDrm = isDrm || variantOutcome.isDrmProtected
          }
        }
        val enriched =
          candidate.copy(
            height = parsed.maxHeight ?: candidate.height,
            durationSeconds = resolvedDuration,
            isAdaptive = parsed.isAdaptive,
            availableHeights = parsed.availableHeights,
            isDrmProtected = isDrm,
          )
        ProbeOutcome.Verified(
          media = enriched,
          suppressedChildUrls = parsed.childUrls,
        )
      }
      is ManifestProbeResult.MediaHls -> {
        when {
          parsed.isTrickPlayOnly -> ProbeOutcome.Rejected("I-frame trickplay playlist")
          parsed.isSubtitleOnly -> ProbeOutcome.Rejected("Subtitle-only HLS playlist")
          parsed.isAudioOnly && parsed.segmentCount > 0 ->
            ProbeOutcome.Verified(
              media =
                candidate.copy(
                  type = DetectedMediaType.AUDIO,
                  durationSeconds = parsed.durationSeconds ?: candidate.durationSeconds,
                  isDrmProtected = parsed.isDrmProtected,
                ),
            )
          parsed.segmentCount == 0 -> ProbeOutcome.Rejected("Empty HLS playlist (0 segments)")
          parsed.hasEndList && (parsed.durationSeconds ?: 0) < MIN_HLS_DURATION_SECONDS ->
            ProbeOutcome.Rejected("Short blank HLS stub (${parsed.durationSeconds ?: 0}s)")
          else ->
            ProbeOutcome.Verified(
              media =
                candidate.copy(
                  durationSeconds = parsed.durationSeconds ?: candidate.durationSeconds,
                  isDrmProtected = parsed.isDrmProtected,
                ),
            )
        }
      }
      is ManifestProbeResult.DashMpd -> ProbeOutcome.Rejected("Unexpected DASH manifest")
    }
  }

  private sealed interface VariantDurationCheck {
    data class Valid(val durationSeconds: Int?, val isDrmProtected: Boolean = false) : VariantDurationCheck
    data class EmptyOrStub(val reason: String) : VariantDurationCheck
    data object Unknown : VariantDurationCheck
  }

  private fun probeVariantForDuration(variantCandidate: DetectedMedia): VariantDurationCheck {
    val result = fetchTextManifest(variantCandidate, maxBytes = 256 * 1024) ?: return VariantDurationCheck.Unknown
    if (result.statusCode !in 200..299 || isHtmlOrBinaryNonManifest(result.contentType)) {
      return VariantDurationCheck.Unknown
    }
    return when (val parsed = HlsManifestParser.parseHls(result.finalUrl, result.body)) {
      is ManifestProbeResult.MediaHls -> {
        when {
          parsed.segmentCount == 0 -> VariantDurationCheck.EmptyOrStub("Empty HLS variant playlist")
          parsed.hasEndList && (parsed.durationSeconds ?: 0) < MIN_HLS_DURATION_SECONDS ->
            VariantDurationCheck.EmptyOrStub("Short blank HLS stub (${parsed.durationSeconds ?: 0}s)")
          else -> VariantDurationCheck.Valid(parsed.durationSeconds, parsed.isDrmProtected)
        }
      }
      else -> VariantDurationCheck.Unknown
    }
  }

  private fun probeDash(candidate: DetectedMedia): ProbeOutcome {
    val result = fetchTextManifest(candidate, maxBytes = 512 * 1024)
      ?: return ProbeOutcome.Rejected("Unreachable DASH manifest")

    if (result.statusCode !in 200..299) {
      return ProbeOutcome.Rejected("HTTP ${result.statusCode}")
    }
    return when (val parsed = HlsManifestParser.parseDash(result.body)) {
      is ManifestProbeResult.DashMpd -> {
        if (!parsed.hasVideo && parsed.hasAudio) {
          ProbeOutcome.Verified(
            media =
              candidate.copy(
                type = DetectedMediaType.AUDIO,
                durationSeconds = parsed.durationSeconds ?: candidate.durationSeconds,
                isDrmProtected = parsed.isDrmProtected,
              ),
          )
        } else if (!parsed.hasVideo) {
          ProbeOutcome.Rejected("DASH manifest has no video track")
        } else if (parsed.durationSeconds != null && parsed.durationSeconds < MIN_HLS_DURATION_SECONDS) {
          ProbeOutcome.Rejected("Short blank DASH stub (${parsed.durationSeconds}s)")
        } else {
          ProbeOutcome.Verified(
            media =
              candidate.copy(
                height = parsed.maxHeight ?: candidate.height,
                durationSeconds = parsed.durationSeconds ?: candidate.durationSeconds,
                isAdaptive = parsed.isAdaptive,
                availableHeights = parsed.availableHeights,
                isDrmProtected = parsed.isDrmProtected,
              ),
          )
        }
      }
      else -> ProbeOutcome.Rejected("Invalid DASH manifest")
    }
  }

  private suspend fun probeProgressiveVideo(candidate: DetectedMedia): ProbeOutcome {
    val ranged = openFollowedConnection(candidate, sendByteRange = true)
    val probe =
      if (ranged != null && ranged.statusCode in listOf(400, 403, 405, 501)) {
        ranged.disconnect()
        val head = openFollowedConnection(candidate, sendByteRange = false, method = "HEAD")
        if (head != null && head.statusCode in 200..299) {
          head
        } else {
          head?.disconnect()
          openFollowedConnection(candidate, sendByteRange = false, method = "GET")
        }
      } else {
        ranged
      }

    if (probe == null) {
      return ProbeOutcome.Rejected("Unreachable video URL")
    }

    val verifiedSizeBytes: Long?
    val finalUrl: String
    try {
      val code = probe.statusCode
      if (code == 416) {
        val totalFromRange = parseContentRangeTotal(probe.contentRange)
        if (totalFromRange == 0L) {
          return ProbeOutcome.Rejected("Empty 0-byte video file")
        }
        return ProbeOutcome.Rejected("HTTP 416")
      }
      if (code == 204 || code !in 200..299) {
        return ProbeOutcome.Rejected("HTTP $code")
      }

      val ct = probe.contentType.lowercase()
      if (isNonVideoMime(ct)) {
        return ProbeOutcome.Rejected("Non-video Content-Type ($ct)")
      }

      val totalBytes =
        parseContentRangeTotal(probe.contentRange)
          ?: probe.contentLength.takeIf { it >= 0L }

      if (totalBytes != null && totalBytes < MIN_VIDEO_SIZE_BYTES) {
        return ProbeOutcome.Rejected("File too small (${totalBytes} B)")
      }
      verifiedSizeBytes = totalBytes ?: candidate.fileSizeBytes
      finalUrl = probe.finalUrl
    } finally {
      probe.disconnect()
    }

    var enriched = candidate.copy(fileSizeBytes = verifiedSizeBytes)
    if (enriched.height == null || enriched.durationSeconds == null) {
      val cookie =
        cookieProvider(finalUrl)?.takeIf { it.isNotBlank() }
          ?: if (isSameOrSubdomain(finalUrl, candidate.url)) cookieProvider(candidate.url) else null
      val meta = runCatching { metadataExtractor(enriched, cookie) }.getOrNull()
      if (meta != null) {
        if ((meta.width != null && meta.width in 1..64) || (meta.height != null && meta.height in 1..64)) {
          return ProbeOutcome.Rejected("Tiny pixel video (${meta.width ?: 0}x${meta.height ?: 0})")
        }
        if (meta.durationSeconds != null && meta.durationSeconds in 1..2) {
          return ProbeOutcome.Rejected("Short blank video stub (${meta.durationSeconds}s)")
        }
        enriched =
          enriched.copy(
            width = enriched.width ?: meta.width?.takeIf { it > 0 },
            height = enriched.height ?: meta.height?.takeIf { it > 0 },
            durationSeconds = enriched.durationSeconds ?: meta.durationSeconds?.takeIf { it > 0 },
          )
      }
    }

    return ProbeOutcome.Verified(media = enriched)
  }

  private fun probeGif(candidate: DetectedMedia): ProbeOutcome {
    val ranged = openFollowedConnection(candidate, sendByteRange = true, byteRangeSpec = "bytes=0-31")
    val probe =
      if (ranged != null && ranged.statusCode in listOf(400, 403, 405, 501)) {
        ranged.disconnect()
        val head = openFollowedConnection(candidate, sendByteRange = false, method = "HEAD")
        if (head != null && head.statusCode in 200..299) {
          head
        } else {
          head?.disconnect()
          openFollowedConnection(candidate, sendByteRange = false, method = "GET")
        }
      } else {
        ranged
      }

    if (probe == null) {
      return ProbeOutcome.Rejected("Unreachable GIF URL")
    }

    try {
      val code = probe.statusCode
      if (code == 204 || code !in 200..299) {
        return ProbeOutcome.Rejected("HTTP $code")
      }
      val ct = probe.contentType.lowercase()
      if (isNonGifMime(ct)) {
        return ProbeOutcome.Rejected("Non-GIF Content-Type ($ct)")
      }
      val totalBytes =
        parseContentRangeTotal(probe.contentRange)
          ?: probe.contentLength.takeIf { it >= 0L }
      if (totalBytes != null && totalBytes < MIN_GIF_SIZE_BYTES) {
        return ProbeOutcome.Rejected("GIF too small (${totalBytes} B)")
      }

      var resolvedWidth = candidate.width
      var resolvedHeight = candidate.height
      if (!probe.connection.requestMethod.equals("HEAD", ignoreCase = true)) {
        val headerBytes = runCatching { readLimitedBytes(probe.connection, 32) }.getOrNull()
        if (headerBytes != null && headerBytes.size >= 6) {
          val magic = String(headerBytes, 0, 6, Charsets.US_ASCII)
          if (magic != "GIF87a" && magic != "GIF89a") {
            return ProbeOutcome.Rejected("Invalid GIF header")
          }
          if (headerBytes.size >= 10) {
            val w = (headerBytes[6].toInt() and 0xFF) or ((headerBytes[7].toInt() and 0xFF) shl 8)
            val h = (headerBytes[8].toInt() and 0xFF) or ((headerBytes[9].toInt() and 0xFF) shl 8)
            if ((w in 1..64) || (h in 1..64)) {
              return ProbeOutcome.Rejected("Tiny UI/tracker GIF (${w}x${h})")
            }
            if (w > 0 && h > 0) {
              resolvedWidth = resolvedWidth ?: w
              resolvedHeight = resolvedHeight ?: h
            }
          }
        }
      }

      val dispName = MediaSniffer.parseContentDispositionFileName(probe.contentDisposition)
      val dispExt = dispName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it == "gif" }
      return ProbeOutcome.Verified(
        media =
          candidate.copy(
            fileName = dispName ?: candidate.fileName,
            width = resolvedWidth,
            height = resolvedHeight,
            fileSizeBytes = totalBytes ?: candidate.fileSizeBytes,
            extensionHint = dispExt ?: candidate.extensionHint ?: "gif",
          ),
      )
    } finally {
      probe.disconnect()
    }
  }

  private fun probeDocument(candidate: DetectedMedia): ProbeOutcome {
    val isTorrent =
      candidate.extensionHint.equals("torrent", ignoreCase = true) ||
        candidate.url.substringBefore('?').substringBefore('#').endsWith(".torrent", ignoreCase = true)
    return probeBinaryCandidate(
      candidate = candidate,
      minBytes = if (isTorrent) MIN_TORRENT_SIZE_BYTES else MIN_DOCUMENT_SIZE_BYTES,
      rejectMime = ::isHtmlOrNonDocumentMime,
      allowedDispositionExts = setOf("pdf", "epub", "fb2", "cbz", "torrent"),
      label = if (isTorrent) "Torrent" else "Document",
    )
  }

  private fun probeAudio(candidate: DetectedMedia): ProbeOutcome {
    if (candidate.durationSeconds != null && candidate.durationSeconds in 1..2) {
      return ProbeOutcome.Rejected("Short UI audio clip (${candidate.durationSeconds}s)")
    }
    return probeBinaryCandidate(
      candidate = candidate,
      minBytes = MIN_AUDIO_SIZE_BYTES,
      rejectMime = ::isHtmlOrNonAudioMime,
      allowedDispositionExts = setOf("mp3", "m4b", "m4a", "ogg", "oga", "opus", "flac", "aac", "wav"),
      label = "Audio",
    )
  }

  private fun probeBinaryCandidate(
    candidate: DetectedMedia,
    minBytes: Long,
    rejectMime: (String) -> Boolean,
    allowedDispositionExts: Set<String>,
    label: String,
  ): ProbeOutcome {
    val head = openFollowedConnection(candidate, sendByteRange = false, method = "HEAD")
    val probe =
      if (head != null && head.statusCode in 200..299) {
        head
      } else {
        head?.disconnect()
        val ranged = openFollowedConnection(candidate, sendByteRange = true, method = "GET")
        if (ranged != null && ranged.statusCode in listOf(400, 405, 501)) {
          ranged.disconnect()
          openFollowedConnection(candidate, sendByteRange = false, method = "GET")
        } else {
          ranged
        }
      }

    if (probe == null) {
      return ProbeOutcome.Rejected("Unreachable $label URL")
    }

    try {
      val code = probe.statusCode
      if (code == 204 || code !in 200..299) {
        return ProbeOutcome.Rejected("HTTP $code")
      }
      val ct = probe.contentType.lowercase()
      if (rejectMime(ct)) {
        return ProbeOutcome.Rejected("Non-$label Content-Type ($ct)")
      }
      val totalBytes =
        parseContentRangeTotal(probe.contentRange)
          ?: probe.contentLength.takeIf { it >= 0L }
      if (totalBytes != null && totalBytes < minBytes) {
        return ProbeOutcome.Rejected("$label too small (${totalBytes} B)")
      }
      val dispName =
        MediaSniffer.parseContentDispositionFileName(probe.contentDisposition)
      val dispExt =
        dispName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in allowedDispositionExts }
      return ProbeOutcome.Verified(
        media =
          candidate.copy(
            fileName = dispName ?: candidate.fileName,
            fileSizeBytes = totalBytes ?: candidate.fileSizeBytes,
            extensionHint = dispExt ?: candidate.extensionHint,
          ),
      )
    } finally {
      probe.disconnect()
    }
  }

  private data class ManifestFetchResult(
    val statusCode: Int,
    val finalUrl: String,
    val contentType: String,
    val body: String,
  )

  private fun fetchTextManifest(candidate: DetectedMedia, maxBytes: Int): ManifestFetchResult? {
    val connHolder = openFollowedConnection(candidate, sendByteRange = false, method = "GET") ?: return null
    return try {
      val code = connHolder.statusCode
      val body =
        if (code in 200..299) {
          readLimitedText(connHolder.connection, maxBytes)
        } else {
          ""
        }
      ManifestFetchResult(
        statusCode = code,
        finalUrl = connHolder.finalUrl,
        contentType = connHolder.contentType,
        body = body,
      )
    } finally {
      connHolder.disconnect()
    }
  }

  private class OpenedConnection(
    val connection: HttpURLConnection,
    val statusCode: Int,
    val finalUrl: String,
    val contentType: String,
    val contentLength: Long,
    val contentRange: String?,
    val contentDisposition: String?,
  ) {
    fun disconnect() {
      runCatching { connection.disconnect() }
    }
  }

  private fun openFollowedConnection(
    candidate: DetectedMedia,
    sendByteRange: Boolean,
    method: String = "GET",
    byteRangeSpec: String = "bytes=0-0",
  ): OpenedConnection? {
    var currentUrl = candidate.url
    for (hop in 0..MAX_REDIRECTS) {
      val conn = runCatching { NetworkProxyHelper.openConnection(currentUrl) }.getOrNull() ?: return null
      conn.instanceFollowRedirects = false
      conn.connectTimeout = CONNECT_TIMEOUT_MS
      conn.readTimeout = READ_TIMEOUT_MS
      conn.requestMethod = method
      conn.setRequestProperty("Accept", "*/*")
      candidate.userAgent?.takeIf { it.isNotBlank() }?.let { conn.setRequestProperty("User-Agent", it) }
      (candidate.referer ?: candidate.pageUrl)?.takeIf { it.isNotBlank() }?.let {
        conn.setRequestProperty("Referer", it)
      }
      candidate.origin?.takeIf { it.isNotBlank() }?.let { conn.setRequestProperty("Origin", it) }
      if (sendByteRange) {
        conn.setRequestProperty("Range", byteRangeSpec)
      }
      val cookie =
        cookieProvider(currentUrl)?.takeIf { it.isNotBlank() }
          ?: if (isSameOrSubdomain(currentUrl, candidate.url)) cookieProvider(candidate.url) else null
      if (!cookie.isNullOrBlank()) {
        conn.setRequestProperty("Cookie", cookie)
      }

      val code =
        try {
          conn.connect()
          conn.responseCode
        } catch (e: Exception) {
          runCatching { conn.disconnect() }
          throw e
        }
      if (code in 300..399) {
        val loc = conn.getHeaderField("Location")
        conn.disconnect()
        if (loc.isNullOrBlank()) return null
        currentUrl = URL(URL(currentUrl), loc).toString()
        continue
      }

      val ct = conn.contentType?.substringBefore(';')?.trim().orEmpty()
      val length = conn.contentLengthLong
      val contentRange = conn.getHeaderField("Content-Range")
      val contentDisposition = conn.getHeaderField("Content-Disposition")
      return OpenedConnection(
        connection = conn,
        statusCode = code,
        finalUrl = currentUrl,
        contentType = ct,
        contentLength = length,
        contentRange = contentRange,
        contentDisposition = contentDisposition,
      )
    }
    return null
  }

  private fun readLimitedBytes(conn: HttpURLConnection, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    conn.inputStream.use { input ->
      val buf = ByteArray(minOf(8192, maxBytes))
      var total = 0
      while (total < maxBytes) {
        val toRead = minOf(buf.size, maxBytes - total)
        val n = input.read(buf, 0, toRead)
        if (n <= 0) break
        out.write(buf, 0, n)
        total += n
      }
    }
    return out.toByteArray()
  }

  private fun readLimitedText(conn: HttpURLConnection, maxBytes: Int): String =
    String(readLimitedBytes(conn, maxBytes), Charsets.UTF_8)

  private fun parseContentRangeTotal(contentRange: String?): Long? {
    val totalPart = contentRange?.substringAfterLast('/')?.trim() ?: return null
    if (totalPart == "*") return null
    return totalPart.toLongOrNull()
  }

  private fun isHtmlOrBinaryNonManifest(contentType: String): Boolean {
    val ct = contentType.lowercase()
    return ct.startsWith("text/html") ||
      ct.startsWith("image/") ||
      ct == "application/json" ||
      ct == "application/xhtml+xml"
  }

  private fun isNonVideoMime(contentType: String): Boolean {
    if (contentType.isBlank()) return false
    return contentType.startsWith("text/") ||
      contentType.startsWith("image/") ||
      contentType.startsWith("audio/") ||
      contentType == "application/json" ||
      contentType == "application/javascript" ||
      contentType == "application/xml" ||
      contentType == "application/xhtml+xml"
  }

  private fun isHtmlOrNonDocumentMime(contentType: String): Boolean {
    if (contentType.isBlank()) return false
    return contentType.startsWith("text/html") ||
      contentType.startsWith("image/") ||
      contentType == "application/json" ||
      contentType == "application/javascript" ||
      contentType == "application/xhtml+xml"
  }

  private fun isNonGifMime(contentType: String): Boolean {
    if (contentType.isBlank()) return false
    if (contentType == "image/gif") return false
    if (contentType == "application/octet-stream" || contentType == "binary/octet-stream") return false
    return true
  }

  private fun isHtmlOrNonAudioMime(contentType: String): Boolean {
    if (contentType.isBlank()) return false
    return contentType.startsWith("text/") ||
      contentType.startsWith("image/") ||
      contentType == "application/json" ||
      contentType == "application/javascript" ||
      contentType == "application/xml" ||
      contentType == "application/xhtml+xml"
  }

  private fun isSameOrSubdomain(urlA: String, urlB: String): Boolean {
    val hostA = runCatching { URL(urlA).host.lowercase() }.getOrNull() ?: return false
    val hostB = runCatching { URL(urlB).host.lowercase() }.getOrNull() ?: return false
    return hostA == hostB || hostA.endsWith(".$hostB") || hostB.endsWith(".$hostA")
  }

  companion object {
    const val MIN_VIDEO_SIZE_BYTES = 250 * 1024L
    const val MIN_GIF_SIZE_BYTES = 4 * 1024L
    const val MIN_AUDIO_SIZE_BYTES = 64 * 1024L
    const val MIN_DOCUMENT_SIZE_BYTES = 2 * 1024L
    const val MIN_TORRENT_SIZE_BYTES = 64L
    const val MIN_HLS_DURATION_SECONDS = 3
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
  }
}

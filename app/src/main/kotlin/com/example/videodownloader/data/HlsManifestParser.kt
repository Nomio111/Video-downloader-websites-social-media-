package com.example.videodownloader.data

import java.net.URI

sealed interface ManifestProbeResult {
  data class MasterHls(
    val maxHeight: Int?,
    val childUrls: Set<String>,
    val firstVideoVariantUrl: String? = null,
    val availableHeights: List<Int> = emptyList(),
    val isAdaptive: Boolean = true,
    val isDrmProtected: Boolean = false,
  ) : ManifestProbeResult

  data class MediaHls(
    val durationSeconds: Int?,
    val segmentCount: Int,
    val hasEndList: Boolean,
    val isSubtitleOnly: Boolean,
    val isAudioOnly: Boolean,
    val isTrickPlayOnly: Boolean,
    val isDrmProtected: Boolean = false,
  ) : ManifestProbeResult

  data class DashMpd(
    val durationSeconds: Int?,
    val maxHeight: Int?,
    val hasVideo: Boolean,
    val hasAudio: Boolean = false,
    val availableHeights: List<Int> = emptyList(),
    val isAdaptive: Boolean = false,
    val isDrmProtected: Boolean = false,
  ) : ManifestProbeResult

  data object Invalid : ManifestProbeResult
}

/** Parses HLS (.m3u8) and DASH (.mpd) manifests to distinguish real video from empty/audio/subtitle stubs. */
object HlsManifestParser {
  private val resolutionAttrRegex = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
  private val uriAttrRegex = Regex("""URI="([^"]+)"""")
  private val codecsAttrRegex = Regex("""CODECS="([^"]+)"""", RegexOption.IGNORE_CASE)
  private val extInfRegex = Regex("""^#EXTINF:([0-9]+(?:\.[0-9]+)?)""")
  private val dashDurationRegex =
    Regex("""mediaPresentationDuration="P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:([0-9.]+)S)?"""", RegexOption.IGNORE_CASE)
  private val dashHeightRegex = Regex("""height=["'](\d+)["']""", RegexOption.IGNORE_CASE)
  private val hlsKeyMethodRegex = Regex("""METHOD=([A-Z0-9-]+)""", RegexOption.IGNORE_CASE)
  private val hlsDrmMarkers =
    listOf("com.apple.streamingkeydelivery", "edef8ba9-79d6-4ace-a3c8-27dcd51d21ed", "com.microsoft.playready", "urn:uuid:")
  private val dashDrmRegex =
    Regex("""<ContentProtection\b|cenc:default_KID|edef8ba9-79d6-4ace-a3c8-27dcd51d21ed""", RegexOption.IGNORE_CASE)
  private val subtitleExts = setOf("vtt", "webvtt", "srt", "ttml", "dfxp")
  private val audioOnlyExts = setOf("aac", "mp3", "m4a", "ec3", "ac3", "opus", "ogg", "oga", "flac")

  fun parseHls(baseUrl: String, body: String): ManifestProbeResult {
    val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    if (lines.none { it.startsWith("#EXTM3U") }) {
      return ManifestProbeResult.Invalid
    }

    val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") || it.startsWith("#EXT-X-MEDIA") }
    if (isMaster && lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
      return parseMasterHls(baseUrl, lines)
    }

    val isDrm =
      lines.any { line ->
        (line.startsWith("#EXT-X-KEY:") || line.startsWith("#EXT-X-SESSION-KEY:")) &&
          isHlsDrmKeyLine(line)
      }
    val isTrickPlayOnly = lines.any { it.startsWith("#EXT-X-I-FRAMES-ONLY") }
    val hasEndList = lines.any { it.startsWith("#EXT-X-ENDLIST") }
    var totalDuration = 0.0
    var segmentCount = 0
    var subtitleSegments = 0
    var audioSegments = 0

    for (i in lines.indices) {
      val line = lines[i]
      val match = extInfRegex.find(line)
      if (match != null) {
        totalDuration += match.groupValues[1].toDoubleOrNull() ?: 0.0
        continue
      }
      if (!line.startsWith("#")) {
        segmentCount++
        val ext = extractExtension(line)
        if (ext in subtitleExts) subtitleSegments++
        if (ext in audioOnlyExts) audioSegments++
      }
    }

    val isSubtitleOnly = segmentCount > 0 && subtitleSegments == segmentCount
    val isAudioOnly = segmentCount > 0 && audioSegments == segmentCount

    return ManifestProbeResult.MediaHls(
      durationSeconds = totalDuration.toInt().takeIf { it > 0 },
      segmentCount = segmentCount,
      hasEndList = hasEndList,
      isSubtitleOnly = isSubtitleOnly,
      isAudioOnly = isAudioOnly,
      isTrickPlayOnly = isTrickPlayOnly,
      isDrmProtected = isDrm,
    )
  }

  private fun parseMasterHls(baseUrl: String, lines: List<String>): ManifestProbeResult {
    val childUrls = LinkedHashSet<String>()
    val foundHeights = LinkedHashSet<Int>()
    var maxHeight: Int? = null
    var videoVariantCount = 0
    var audioVariantCount = 0
    var totalStreamInfCount = 0
    var firstVideoVariantUrl: String? = null
    var isDrm = false

    for (i in lines.indices) {
      val line = lines[i]
      if ((line.startsWith("#EXT-X-KEY:") || line.startsWith("#EXT-X-SESSION-KEY:")) &&
        isHlsDrmKeyLine(line)
      ) {
        isDrm = true
      }
      if (line.startsWith("#EXT-X-MEDIA:") || line.startsWith("#EXT-X-I-FRAME-STREAM-INF:")) {
        if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO", ignoreCase = true)) {
          audioVariantCount++
        }
        uriAttrRegex.find(line)?.groupValues?.getOrNull(1)?.let { rel ->
          resolveRelativeUrl(baseUrl, rel)?.let { childUrls += it }
        }
      } else if (line.startsWith("#EXT-X-STREAM-INF:")) {
        totalStreamInfCount++
        val height = resolutionAttrRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val codecs = codecsAttrRegex.find(line)?.groupValues?.getOrNull(1)?.lowercase()
        val hasVideoCodec =
          codecs == null ||
            codecs.contains("avc") ||
            codecs.contains("hvc") ||
            codecs.contains("hev") ||
            codecs.contains("vp") ||
            codecs.contains("av01") ||
            codecs.contains("mp4v")
        if (height != null || hasVideoCodec) {
          videoVariantCount++
        }
        if (height != null && height > 0) {
          foundHeights += height
          maxHeight = maxOf(maxHeight ?: 0, height)
        }
        var nextIdx = i + 1
        var nextUriLine: String? = null
        while (nextIdx < lines.size) {
          val candidateLine = lines[nextIdx]
          if (!candidateLine.startsWith("#")) {
            nextUriLine = candidateLine
            break
          }
          nextIdx++
        }
        if (nextUriLine != null) {
          resolveRelativeUrl(baseUrl, nextUriLine)?.let { resolved ->
            childUrls += resolved
            if ((height != null || hasVideoCodec) && firstVideoVariantUrl == null) {
              firstVideoVariantUrl = resolved
            }
          }
        }
      }
    }

    if (totalStreamInfCount > 0 && videoVariantCount == 0 && audioVariantCount == 0) {
      return ManifestProbeResult.Invalid
    }

    val sortedHeights = foundHeights.sorted()
    return ManifestProbeResult.MasterHls(
      maxHeight = maxHeight,
      childUrls = childUrls,
      firstVideoVariantUrl = firstVideoVariantUrl,
      availableHeights = sortedHeights,
      isAdaptive = sortedHeights.size >= 2 || videoVariantCount >= 2,
      isDrmProtected = isDrm,
    )
  }

  fun parseDash(body: String): ManifestProbeResult {
    if (!body.contains("<MPD", ignoreCase = true)) {
      return ManifestProbeResult.Invalid
    }
    val durationMatch = dashDurationRegex.find(body)
    val durationSeconds =
      durationMatch?.let { m ->
        val days = m.groupValues[1].toIntOrNull() ?: 0
        val hours = m.groupValues[2].toIntOrNull() ?: 0
        val mins = m.groupValues[3].toIntOrNull() ?: 0
        val secs = m.groupValues[4].toDoubleOrNull()?.toInt() ?: 0
        days * 86400 + hours * 3600 + mins * 60 + secs
      }?.takeIf { it > 0 }

    val heights =
      dashHeightRegex.findAll(body)
        .mapNotNull { it.groupValues[1].toIntOrNull() }
        .filter { it in 144..4320 }
        .distinct()
        .sorted()
        .toList()
    val maxHeight = heights.maxOrNull()

    val hasVideo =
      body.contains("video/", ignoreCase = true) ||
        body.contains("contentType=\"video\"", ignoreCase = true) ||
        body.contains("contentType='video'", ignoreCase = true) ||
        maxHeight != null
    val hasAudio =
      body.contains("audio/", ignoreCase = true) ||
        body.contains("contentType=\"audio\"", ignoreCase = true) ||
        body.contains("contentType='audio'", ignoreCase = true)
    val isDrm = dashDrmRegex.containsMatchIn(body)

    return ManifestProbeResult.DashMpd(
      durationSeconds = durationSeconds,
      maxHeight = maxHeight,
      hasVideo = hasVideo,
      hasAudio = hasAudio,
      availableHeights = heights,
      isAdaptive = heights.size >= 2,
      isDrmProtected = isDrm,
    )
  }

  private fun isHlsDrmKeyLine(line: String): Boolean {
    val method = hlsKeyMethodRegex.find(line)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
    if (method == "SAMPLE-AES" || method == "SAMPLE-AES-CTR" || method == "SAMPLE-AES-CENC") {
      return true
    }
    val lower = line.lowercase()
    return hlsDrmMarkers.any { marker -> lower.contains(marker) }
  }

  private fun resolveRelativeUrl(baseUrl: String, relative: String): String? =
    runCatching { URI(baseUrl).resolve(relative.trim()).toString() }.getOrNull()

  private fun extractExtension(uriOrPath: String): String? {
    val clean = uriOrPath.substringBefore('?').substringBefore('#').substringBefore(';')
    val last = clean.substringAfterLast('/')
    val dot = last.lastIndexOf('.')
    if (dot < 0 || dot == last.lastIndex) return null
    return last.substring(dot + 1).lowercase()
  }
}

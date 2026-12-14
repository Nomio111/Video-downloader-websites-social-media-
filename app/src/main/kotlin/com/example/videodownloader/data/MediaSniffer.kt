package com.example.videodownloader.data

import java.net.URI

enum class DetectedMediaType(val badge: String) {
  HLS("HLS"),
  DASH("DASH"),
  VIDEO("VIDEO"),
}

data class DetectedMedia(
  val url: String,
  val type: DetectedMediaType,
  val fileName: String,
  val host: String,
  val title: String? = null,
  val pageUrl: String? = null,
  val referer: String? = null,
  val origin: String? = null,
  val userAgent: String? = null,
  val width: Int? = null,
  val height: Int? = null,
  val durationSeconds: Int? = null,
  val fileSizeBytes: Long? = null,
  val isDomAutoLoopMuted: Boolean = false,
  val hasDomAdHint: Boolean = false,
  val isAdaptive: Boolean = false,
  val availableHeights: List<Int> = emptyList(),
  val extensionHint: String? = null,
  val detectedAtMs: Long = 0L,
) {
  val isDirectVideoFile: Boolean
    get() = type == DetectedMediaType.VIDEO

  val qualityLabel: String?
    get() = height?.takeIf { it > 0 }?.let { "${it}p" }
}

/** Classifies and deduplicates video/stream URLs captured from WebView network requests and DOM. */
object MediaSniffer {
  private val videoExtensions = setOf("mp4", "m4v", "webm", "mov", "mkv", "flv", "3gp")
  private val hlsExtensions = setOf("m3u8", "m3u")
  private val dashExtensions = setOf("mpd")

  private val ignoredExtensions =
    setOf(
      "ts",
      "m4s",
      "cmfv",
      "cmfa",
      "aac",
      "vtt",
      "srt",
      "ass",
      "js",
      "mjs",
      "css",
      "json",
      "xml",
      "html",
      "htm",
      "xhtml",
      "png",
      "jpg",
      "jpeg",
      "gif",
      "webp",
      "svg",
      "ico",
      "woff",
      "woff2",
      "ttf",
      "otf",
      "map",
      "txt",
    )

  private val ignoredTrackerHosts =
    setOf(
      "doubleclick.net",
      "googlesyndication.com",
      "google-analytics.com",
      "googletagmanager.com",
      "adservice.google.com",
      "imasdk.googleapis.com",
      "mc.yandex.ru",
    )

  private val obviousJunkUrlRegex =
    Regex(
      """(?:^|[/_-])(?:1x1|vpaid|vast|imasdk|adserver|adsystem|trickplay|iframes?)(?:[._/?=-]|$)|/(?:ads?|preroll)/""",
      RegexOption.IGNORE_CASE,
    )

  private val segmentNameRegex =
    Regex("""(?:^|[/_-])(?:seg|segment|chunk|frag|fragment|part|slice)[_-]?\d+(?:\.|$)""", RegexOption.IGNORE_CASE)
  private val initSegmentRegex =
    Regex("""(?:^|/)init(?:[_.-].*)?\.(?:mp4|m4v|webm|m4s|cmfv)$""", RegexOption.IGNORE_CASE)
  private val rangeQueryRegex = Regex("""(?:^|&)(?:range|bytestart|byteend|sq)=""", RegexOption.IGNORE_CASE)
  private val mimeOrFormatQueryRegex =
    Regex(
      """(?:^|&)(?:mime|type|format|ext)=([^&]+)""",
      RegexOption.IGNORE_CASE,
    )

  fun inspectNetworkRequest(
    url: String,
    method: String?,
    headers: Map<String, String>,
    pageUrl: String?,
    pageTitle: String?,
    nowMs: Long = System.currentTimeMillis(),
  ): DetectedMedia? {
    if (method != null && !method.equals("GET", ignoreCase = true)) return null
    val uri = parseHttpUri(url) ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    if (isIgnoredHost(host)) return null

    val path = uri.path.orEmpty()
    val query = uri.rawQuery.orEmpty()
    val ext = extractExtension(path)

    if (ext in ignoredExtensions) return null
    if (isSegmentOrRangeUrl(path, query)) return null
    if (obviousJunkUrlRegex.containsMatchIn(url)) return null

    val type =
      when {
        ext in hlsExtensions -> DetectedMediaType.HLS
        ext in dashExtensions -> DetectedMediaType.DASH
        ext in videoExtensions -> DetectedMediaType.VIDEO
        else -> inferTypeFromQuery(query)
      } ?: return null

    val resolvedReferer = findHeaderIgnoreCase(headers, "Referer")?.takeIf { it.isNotBlank() } ?: pageUrl
    val resolvedOrigin = findHeaderIgnoreCase(headers, "Origin")?.takeIf { it.isNotBlank() }
    val resolvedUa = findHeaderIgnoreCase(headers, "User-Agent")?.takeIf { it.isNotBlank() }

    return DetectedMedia(
      url = url,
      type = type,
      fileName = deriveDisplayName(path, type, ext),
      host = host,
      title = pageTitle?.trim()?.takeIf { it.isNotEmpty() },
      pageUrl = pageUrl,
      referer = resolvedReferer,
      origin = resolvedOrigin,
      userAgent = resolvedUa,
      extensionHint = ext ?: defaultExtensionFor(type),
      detectedAtMs = nowMs,
    )
  }

  fun fromDomCandidate(
    url: String,
    mimeType: String?,
    pageUrl: String?,
    pageTitle: String?,
    width: Int? = null,
    height: Int? = null,
    durationSeconds: Int? = null,
    isAutoLoopMuted: Boolean = false,
    hasAdHint: Boolean = false,
    userAgent: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): DetectedMedia? {
    val uri = parseHttpUri(url) ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    if (isIgnoredHost(host)) return null

    val path = uri.path.orEmpty()
    val query = uri.rawQuery.orEmpty()
    val ext = extractExtension(path)
    if (ext in ignoredExtensions) return null
    if (isSegmentOrRangeUrl(path, query)) return null
    if (obviousJunkUrlRegex.containsMatchIn(url)) return null
    if ((width != null && width in 1..64) || (height != null && height in 1..64)) return null
    if (durationSeconds != null && durationSeconds in 1..2) return null

    val normalizedMime = mimeType?.trim()?.lowercase().orEmpty()
    if (normalizedMime.startsWith("audio/") || normalizedMime.startsWith("image/")) return null

    val type =
      when {
        normalizedMime.contains("mpegurl") || ext in hlsExtensions -> DetectedMediaType.HLS
        normalizedMime.contains("dash+xml") || ext in dashExtensions -> DetectedMediaType.DASH
        else -> DetectedMediaType.VIDEO
      }

    return DetectedMedia(
      url = url,
      type = type,
      fileName = deriveDisplayName(path, type, ext),
      host = host,
      title = pageTitle?.trim()?.takeIf { it.isNotEmpty() },
      pageUrl = pageUrl,
      referer = pageUrl,
      origin = pageUrl?.let(::extractOrigin),
      userAgent = userAgent?.takeIf { it.isNotBlank() },
      width = width?.takeIf { it > 0 },
      height = height?.takeIf { it > 0 },
      durationSeconds = durationSeconds?.takeIf { it > 0 },
      isDomAutoLoopMuted = isAutoLoopMuted,
      hasDomAdHint = hasAdHint,
      extensionHint = ext ?: defaultExtensionFor(type),
      detectedAtMs = nowMs,
    )
  }

  fun mergeCandidate(
    existing: List<DetectedMedia>,
    candidate: DetectedMedia,
  ): List<DetectedMedia> {
    val idx = existing.indexOfFirst { it.url == candidate.url }
    if (idx < 0) {
      return listOf(candidate) + existing
    }
    val current = existing[idx]
    val mergedReferer =
      when {
        current.referer == null -> candidate.referer
        candidate.referer != null &&
          current.referer == current.pageUrl &&
          candidate.referer != candidate.pageUrl -> candidate.referer
        else -> current.referer
      }
    val merged =
      current.copy(
        title = candidate.title ?: current.title,
        pageUrl = current.pageUrl ?: candidate.pageUrl,
        referer = mergedReferer,
        origin = current.origin ?: candidate.origin,
        userAgent = current.userAgent ?: candidate.userAgent,
        width = candidate.width ?: current.width,
        height = candidate.height ?: current.height,
        durationSeconds = candidate.durationSeconds ?: current.durationSeconds,
        fileSizeBytes = candidate.fileSizeBytes ?: current.fileSizeBytes,
        isDomAutoLoopMuted = current.isDomAutoLoopMuted || candidate.isDomAutoLoopMuted,
        hasDomAdHint = current.hasDomAdHint || candidate.hasDomAdHint,
        isAdaptive = current.isAdaptive || candidate.isAdaptive,
        availableHeights =
          (current.availableHeights + candidate.availableHeights).distinct().sorted(),
        extensionHint = current.extensionHint ?: candidate.extensionHint,
      )
    if (merged == current) return existing
    return existing.toMutableList().apply { set(idx, merged) }
  }

  fun rankDetectedMedia(items: List<DetectedMedia>): List<DetectedMedia> =
    items.sortedWith(
      compareByDescending<DetectedMedia> {
        when (it.type) {
          DetectedMediaType.HLS -> 2
          DetectedMediaType.DASH -> 2
          DetectedMediaType.VIDEO -> 1
        }
      }
        .thenByDescending { it.fileSizeBytes ?: 0L }
        .thenByDescending { it.height ?: 0 }
        .thenByDescending { it.durationSeconds ?: 0 }
        .thenByDescending { it.detectedAtMs },
    )

  fun sanitizeFileTitle(rawTitle: String?): String? {
    val cleaned =
      rawTitle
        ?.replace(Regex("""[\\/:*?"<>|%\r\n\t]+"""), " ")
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        ?.take(70)
        ?.trim()
    return cleaned?.takeIf { it.isNotEmpty() }
  }

  private fun parseHttpUri(url: String): URI? =
    runCatching {
      val uri = URI(url.trim())
      val scheme = uri.scheme?.lowercase()
      if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) uri else null
    }.getOrNull()

  private fun isIgnoredHost(host: String): Boolean =
    ignoredTrackerHosts.any { tracker -> host == tracker || host.endsWith(".$tracker") }

  private fun extractExtension(path: String): String? {
    val lastSegment = path.substringAfterLast('/').substringBefore(';')
    val dotIdx = lastSegment.lastIndexOf('.')
    if (dotIdx < 0 || dotIdx == lastSegment.lastIndex) return null
    val ext = lastSegment.substring(dotIdx + 1).lowercase()
    return ext.takeIf { it.length in 2..6 && it.all { ch -> ch.isLetterOrDigit() } }
  }

  private fun isSegmentOrRangeUrl(path: String, query: String): Boolean {
    if (rangeQueryRegex.containsMatchIn(query)) return true
    if (initSegmentRegex.containsMatchIn(path)) return true
    if (segmentNameRegex.containsMatchIn(path)) return true
    return false
  }

  private fun inferTypeFromQuery(query: String): DetectedMediaType? {
    if (query.isBlank()) return null
    for (match in mimeOrFormatQueryRegex.findAll(query)) {
      val value = match.groupValues[1].lowercase()
      when {
        value.contains("mpegurl") || value == "m3u8" -> return DetectedMediaType.HLS
        value.contains("dash") || value == "mpd" -> return DetectedMediaType.DASH
        value.contains("video%2f") ||
          value.contains("video/") ||
          value in videoExtensions -> return DetectedMediaType.VIDEO
      }
    }
    return null
  }

  private fun deriveDisplayName(path: String, type: DetectedMediaType, ext: String?): String {
    val segment = path.substringAfterLast('/').substringBefore(';').trim()
    if (segment.isNotEmpty() && segment != "/") {
      return segment
    }
    return when (type) {
      DetectedMediaType.HLS -> "stream.m3u8"
      DetectedMediaType.DASH -> "stream.mpd"
      DetectedMediaType.VIDEO -> "video.${ext ?: "mp4"}"
    }
  }

  private fun defaultExtensionFor(type: DetectedMediaType): String =
    when (type) {
      DetectedMediaType.HLS -> "m3u8"
      DetectedMediaType.DASH -> "mpd"
      DetectedMediaType.VIDEO -> "mp4"
    }

  private fun extractOrigin(url: String): String? =
    runCatching {
      val uri = URI(url)
      val portPart = if (uri.port > 0) ":${uri.port}" else ""
      "${uri.scheme}://${uri.host}$portPart"
    }.getOrNull()

  private fun findHeaderIgnoreCase(headers: Map<String, String>, target: String): String? =
    headers.entries.firstOrNull { it.key.equals(target, ignoreCase = true) }?.value
}

package com.example.videodownloader.data

import java.net.URI

enum class DetectedMediaType(val badge: String) {
  HLS("HLS"),
  DASH("DASH"),
  VIDEO("VIDEO"),
  GIF("GIF"),
  AUDIO("AUDIO"),
  DOCUMENT("DOC"),
  ;

  /** Returns whether this detected item belongs under the user's selected browser capture filter. */
  fun matchesCaptureFilter(filter: BrowserCaptureFilter): Boolean =
    when (filter) {
      BrowserCaptureFilter.ALL -> true
      BrowserCaptureFilter.VIDEO -> this == HLS || this == DASH || this == VIDEO
      BrowserCaptureFilter.GIFS -> this == GIF
      BrowserCaptureFilter.AUDIO -> this == AUDIO
      BrowserCaptureFilter.BOOKS -> this == DOCUMENT
    }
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
  val isDrmProtected: Boolean = false,
) {
  val isDirectVideoFile: Boolean
    get() = type == DetectedMediaType.VIDEO

  val isDirectAudioFile: Boolean
    get() = type == DetectedMediaType.AUDIO

  val isDirectGifFile: Boolean
    get() = type == DetectedMediaType.GIF

  val qualityLabel: String?
    get() =
      when {
        type == DetectedMediaType.GIF && width != null && height != null && width > 0 && height > 0 ->
          "${width}×${height}"
        else -> height?.takeIf { it > 0 }?.let { "${it}p" }
      }
}

/** Classifies and deduplicates video/stream URLs captured from WebView network requests and DOM. */
object MediaSniffer {
  private val videoExtensions = setOf("mp4", "m4v", "webm", "mov", "mkv", "flv", "3gp")
  private val gifExtensions = setOf("gif")
  private val audioExtensions = setOf("mp3", "m4b", "m4a", "ogg", "oga", "opus", "flac", "aac", "wav")
  private val hlsExtensions = setOf("m3u8", "m3u")
  private val dashExtensions = setOf("mpd")
  private val documentExtensions = setOf("pdf", "epub", "fb2", "cbz", "torrent")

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
      """(?:^|[/_-])(?:1x1|vpaid|vast|imasdk|adserver|adsystem|trickplay)(?:[._/?=-]|$)|/(?:ads?|preroll)/""",
      RegexOption.IGNORE_CASE,
    )

  private val junkGifNameRegex =
    Regex(
      """(?:^|/)(?:spacer|pixel|blank|clear|transparent|spinner|loading|loader|throbber|ajax-loader|dot)(?:[_-]?\d+)?\.gif$""",
      RegexOption.IGNORE_CASE,
    )

  private val segmentNameRegex =
    Regex(
      """(?:^|[/_-])(?:seg|segment|chunk|frag|fragment|slice)(?:[_-]?[a-z]+\d*)*[_-]?\d+(?:[_-][a-z0-9]+)*(?:\.|$)|/(?:segments?|chunks?)/[^/]*part[_-]?\d+""",
      RegexOption.IGNORE_CASE,
    )
  private val initSegmentRegex =
    Regex("""(?:^|/)init(?:[_.-].*)?\.(?:mp4|m4v|m4a|webm|m4s|cmfv|cmfa|aac)$""", RegexOption.IGNORE_CASE)
  private val midStreamByteRangeRegex =
    Regex("""bytes\s*=\s*([1-9]\d*)-""", RegexOption.IGNORE_CASE)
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
    if (ext in gifExtensions && junkGifNameRegex.containsMatchIn(path)) return null
    if (isSegmentOrRangeUrl(path, query)) return null
    if (isMidStreamRangeRequest(headers)) return null
    if (obviousJunkUrlRegex.containsMatchIn(url)) return null

    val type =
      when {
        ext in hlsExtensions -> DetectedMediaType.HLS
        ext in dashExtensions -> DetectedMediaType.DASH
        ext in videoExtensions -> DetectedMediaType.VIDEO
        ext in gifExtensions -> DetectedMediaType.GIF
        ext in audioExtensions -> DetectedMediaType.AUDIO
        ext in documentExtensions -> DetectedMediaType.DOCUMENT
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
    linkTitle: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): DetectedMedia? {
    val uri = parseHttpUri(url) ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    if (isIgnoredHost(host)) return null

    val path = uri.path.orEmpty()
    val query = uri.rawQuery.orEmpty()
    val ext = extractExtension(path)
    if (ext in ignoredExtensions && ext !in audioExtensions) return null
    if (ext in gifExtensions && junkGifNameRegex.containsMatchIn(path)) return null
    if (isSegmentOrRangeUrl(path, query)) return null
    if (obviousJunkUrlRegex.containsMatchIn(url)) return null
    if ((width != null && width in 1..64) || (height != null && height in 1..64)) return null
    if (durationSeconds != null && durationSeconds in 1..2) return null

    val normalizedMime = mimeType?.trim()?.lowercase().orEmpty()
    val isGifCandidate =
      ext in gifExtensions ||
        normalizedMime == "image/gif" ||
        inferTypeFromQuery(query) == DetectedMediaType.GIF
    if (normalizedMime.startsWith("image/") && !isGifCandidate) return null

    val type =
      when {
        normalizedMime.contains("mpegurl") || ext in hlsExtensions -> DetectedMediaType.HLS
        normalizedMime.contains("dash+xml") || ext in dashExtensions -> DetectedMediaType.DASH
        ext in documentExtensions || isDocumentMime(normalizedMime) -> DetectedMediaType.DOCUMENT
        isGifCandidate -> DetectedMediaType.GIF
        normalizedMime.startsWith("video/") || ext in videoExtensions -> DetectedMediaType.VIDEO
        ext in audioExtensions || isAudioMime(normalizedMime) -> DetectedMediaType.AUDIO
        else -> DetectedMediaType.VIDEO
      }

    val cleanLinkTitle = linkTitle?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedTitle =
      if (type == DetectedMediaType.DOCUMENT || type == DetectedMediaType.AUDIO || type == DetectedMediaType.GIF) {
        cleanLinkTitle ?: pageTitle?.trim()?.takeIf { it.isNotEmpty() }
      } else {
        pageTitle?.trim()?.takeIf { it.isNotEmpty() } ?: cleanLinkTitle
      }

    return DetectedMedia(
      url = url,
      type = type,
      fileName = deriveDisplayName(path, type, ext),
      host = host,
      title = resolvedTitle,
      pageUrl = pageUrl,
      referer = pageUrl,
      origin = pageUrl?.let(::extractOrigin),
      userAgent = userAgent?.takeIf { it.isNotBlank() },
      width = width?.takeIf { it > 0 },
      height = height?.takeIf { it > 0 },
      durationSeconds = durationSeconds?.takeIf { it > 0 },
      isDomAutoLoopMuted = isAutoLoopMuted,
      hasDomAdHint = hasAdHint,
      extensionHint = ext ?: defaultExtensionFor(type, normalizedMime),
      detectedAtMs = nowMs,
    )
  }

  fun fromDownloadTrigger(
    url: String,
    mimeType: String?,
    contentDisposition: String?,
    contentLengthBytes: Long,
    pageUrl: String?,
    pageTitle: String?,
    userAgent: String?,
    nowMs: Long = System.currentTimeMillis(),
  ): DetectedMedia? {
    val uri = parseHttpUri(url) ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    if (isIgnoredHost(host)) return null

    val dispositionName = parseContentDispositionFileName(contentDisposition)
    val path = uri.path.orEmpty()
    val pathExt = extractExtension(path)
    val dispExt = dispositionName?.let { extractExtension(it) }
    val normalizedMime = mimeType?.trim()?.lowercase().orEmpty()
    val effectiveExt = dispExt ?: pathExt ?: extensionFromMime(normalizedMime)

    val type =
      when {
        effectiveExt in documentExtensions || isDocumentMime(normalizedMime) ->
          DetectedMediaType.DOCUMENT
        effectiveExt in gifExtensions || normalizedMime == "image/gif" ->
          DetectedMediaType.GIF
        effectiveExt in audioExtensions || isAudioMime(normalizedMime) ->
          DetectedMediaType.AUDIO
        effectiveExt in videoExtensions || normalizedMime.startsWith("video/") ->
          DetectedMediaType.VIDEO
        effectiveExt in hlsExtensions || normalizedMime.contains("mpegurl") ->
          DetectedMediaType.HLS
        effectiveExt in dashExtensions || normalizedMime.contains("dash+xml") ->
          DetectedMediaType.DASH
        else -> return null
      }

    val resolvedFileName =
      dispositionName?.takeIf { it.isNotBlank() } ?: deriveDisplayName(path, type, effectiveExt)
    val resolvedTitle =
      dispositionName?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotEmpty() }
        ?: pageTitle?.trim()?.takeIf { it.isNotEmpty() }

    return DetectedMedia(
      url = url,
      type = type,
      fileName = resolvedFileName,
      host = host,
      title = resolvedTitle,
      pageUrl = pageUrl,
      referer = pageUrl,
      origin = pageUrl?.let(::extractOrigin),
      userAgent = userAgent?.takeIf { it.isNotBlank() },
      fileSizeBytes = contentLengthBytes.takeIf { it > 0L },
      extensionHint = effectiveExt ?: defaultExtensionFor(type, normalizedMime),
      detectedAtMs = nowMs,
    )
  }

  fun parseContentDispositionFileName(contentDisposition: String?): String? {
    val raw = contentDisposition?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val utf8Match =
      Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)""")
        .find(raw)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.trim('"')
    if (!utf8Match.isNullOrBlank()) {
      return runCatching { java.net.URLDecoder.decode(utf8Match, "UTF-8") }.getOrDefault(utf8Match)
    }
    val plainMatch =
      Regex("""filename\s*=\s*"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE)
        .find(raw)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
    return plainMatch?.takeIf { it.isNotEmpty() }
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
          DetectedMediaType.HLS -> 3
          DetectedMediaType.DASH -> 3
          DetectedMediaType.DOCUMENT -> 2
          DetectedMediaType.AUDIO -> 2
          DetectedMediaType.GIF -> 2
          DetectedMediaType.VIDEO -> 1
        }
      }
        .thenByDescending { it.fileSizeBytes ?: 0L }
        .thenByDescending { it.height ?: 0 }
        .thenByDescending { it.durationSeconds ?: 0 }
        .thenByDescending { it.detectedAtMs },
    )

  fun isDirectGifUrl(rawUrl: String?): Boolean {
    val uri = parseHttpUri(rawUrl ?: return false) ?: return false
    val path = uri.path.orEmpty()
    if (extractExtension(path) in gifExtensions) return true
    return inferTypeFromQuery(uri.rawQuery.orEmpty()) == DetectedMediaType.GIF
  }

  fun deriveDisplayNameFromUrl(rawUrl: String?): String? {
    val uri = parseHttpUri(rawUrl ?: return null) ?: return null
    val segment = uri.path.orEmpty().substringAfterLast('/').substringBefore(';').trim()
    return segment.takeIf { it.isNotEmpty() && it != "/" }
  }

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
    return ext.takeIf { it.length in 2..8 && it.all { ch -> ch.isLetterOrDigit() } }
  }

  private fun isSegmentOrRangeUrl(path: String, query: String): Boolean {
    if (rangeQueryRegex.containsMatchIn(query)) return true
    if (initSegmentRegex.containsMatchIn(path)) return true
    if (segmentNameRegex.containsMatchIn(path)) return true
    return false
  }

  private fun isMidStreamRangeRequest(headers: Map<String, String>): Boolean {
    val rangeHeader = findHeaderIgnoreCase(headers, "Range") ?: return false
    return midStreamByteRangeRegex.containsMatchIn(rangeHeader)
  }

  private fun inferTypeFromQuery(query: String): DetectedMediaType? {
    if (query.isBlank()) return null
    for (match in mimeOrFormatQueryRegex.findAll(query)) {
      val value = match.groupValues[1].lowercase()
      when {
        value.contains("mpegurl") || value == "m3u8" -> return DetectedMediaType.HLS
        value.contains("dash") || value == "mpd" -> return DetectedMediaType.DASH
        value == "gif" || value == "image/gif" || value == "image%2fgif" -> return DetectedMediaType.GIF
        value.contains("video%2f") ||
          value.contains("video/") ||
          value in videoExtensions -> return DetectedMediaType.VIDEO
        value.contains("audio%2f") ||
          value.contains("audio/") ||
          value in audioExtensions -> return DetectedMediaType.AUDIO
        value in documentExtensions ||
          value.contains("pdf") ||
          value.contains("epub") ||
          value.contains("fb2") ||
          value.contains("cbz") ||
          value.contains("torrent") -> return DetectedMediaType.DOCUMENT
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
      DetectedMediaType.GIF -> "animation.${ext ?: "gif"}"
      DetectedMediaType.AUDIO -> "audio.${ext ?: "mp3"}"
      DetectedMediaType.DOCUMENT -> "document.${ext ?: "pdf"}"
    }
  }

  private fun defaultExtensionFor(type: DetectedMediaType, mimeType: String = ""): String =
    when (type) {
      DetectedMediaType.HLS -> "m3u8"
      DetectedMediaType.DASH -> "mpd"
      DetectedMediaType.VIDEO -> "mp4"
      DetectedMediaType.GIF -> "gif"
      DetectedMediaType.AUDIO -> extensionFromMime(mimeType) ?: "mp3"
      DetectedMediaType.DOCUMENT -> extensionFromMime(mimeType) ?: "pdf"
    }

  private fun isAudioMime(mime: String): Boolean =
    mime.startsWith("audio/") || mime == "application/ogg"

  private fun isDocumentMime(mime: String): Boolean =
    mime.contains("application/pdf") ||
      mime.contains("epub") ||
      mime.contains("fictionbook") ||
      mime.contains("comicbook") ||
      mime.contains("application/x-cbz") ||
      mime.contains("bittorrent")

  private fun extensionFromMime(mime: String): String? =
    when {
      mime.contains("epub") -> "epub"
      mime.contains("pdf") -> "pdf"
      mime.contains("fictionbook") -> "fb2"
      mime.contains("comicbook") || mime.contains("cbz") -> "cbz"
      mime.contains("bittorrent") -> "torrent"
      mime.contains("gif") -> "gif"
      mime.contains("mpeg") -> "mp3"
      mime.contains("m4b") -> "m4b"
      mime.contains("mp4") || mime.contains("m4a") -> "m4a"
      mime.contains("opus") -> "opus"
      mime.contains("ogg") -> "ogg"
      mime.contains("flac") -> "flac"
      mime.contains("aac") -> "aac"
      mime.contains("wav") -> "wav"
      else -> null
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

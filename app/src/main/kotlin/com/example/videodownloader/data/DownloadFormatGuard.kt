package com.example.videodownloader.data

import java.net.URI
import java.util.Locale

data class FormatCheckResult(
  val options: DownloadRequestOptions,
  val autoCorrected: Boolean = false,
  val correctionReason: String? = null,
)

/**
 * Automatically verifies and corrects mismatched download formats/flags based on the target URL
 * and provides proper Referer/Origin headers for embedded iframe player downloads.
 */
object DownloadFormatGuard {
  private val documentExtensions = setOf("pdf", "epub", "fb2", "cbz", "torrent")
  private val audioExtensions = setOf("mp3", "m4a", "m4b", "ogg", "oga", "opus", "flac", "aac", "wav")
  private val gifExtensions = setOf("gif")
  private val directVideoExtensions = setOf("mp4", "m4v", "webm", "mov", "mkv", "flv", "3gp")
  private val manifestExtensions = setOf("m3u8", "m3u", "mpd")

  fun extractPathExtension(rawUrl: String): String? {
    val clean = rawUrl.trim().substringBefore('#').substringBefore('?')
    val lastSegment = clean.substringAfterLast('/', "")
    if ('.' !in lastSegment) return null
    val ext = lastSegment.substringAfterLast('.', "").lowercase(Locale.US)
    return ext.takeIf { it.isNotEmpty() && it.length <= 8 && it.all(Char::isLetterOrDigit) }
  }

  fun extractOriginFromUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
    val portPart = if (uri.port > 0) ":${uri.port}" else ""
    return "$scheme://$host$portPart"
  }

  fun isDirectVideoStreamUrl(rawUrl: String): Boolean {
    val ext = extractPathExtension(rawUrl) ?: return false
    return ext in directVideoExtensions || ext in manifestExtensions
  }

  fun resolveEmbedHeaders(
    embedUrl: String,
    parentPageUrl: String?,
    userAgent: String?,
    cookiesByUrl: Map<String, String>,
  ): DownloadHttpHeaders {
    val refTarget = parentPageUrl?.takeIf { it.isNotBlank() } ?: embedUrl
    return DownloadHttpHeaders(
      referer = refTarget,
      origin = extractOriginFromUrl(refTarget),
      userAgent = userAgent?.takeIf { it.isNotBlank() },
      cookiesByUrl = cookiesByUrl,
    )
  }

  val defaultNonGifVideoQuality: VideoQuality = VideoQuality.P720

  fun shouldAutoSwitchFromGif(
    url: String,
    quality: VideoQuality,
    hasTimeRange: Boolean = false,
  ): Boolean {
    if (quality != VideoQuality.GIF || hasTimeRange) return false
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val urlExt = extractPathExtension(trimmed)
    if (urlExt in documentExtensions || urlExt in audioExtensions || urlExt in gifExtensions) {
      return false
    }
    if (MediaSniffer.isDirectGifUrl(trimmed)) {
      return false
    }
    return true
  }

  fun normalizeAndVerify(
    options: DownloadRequestOptions,
    fallbackVideoQuality: VideoQuality = defaultNonGifVideoQuality,
  ): FormatCheckResult {
    val safeFallbackVideoQuality =
      fallbackVideoQuality.takeUnless { it.isAudioOnly || it.isGif } ?: defaultNonGifVideoQuality
    val urlExt = extractPathExtension(options.url)
    val isDirectVideo = urlExt in directVideoExtensions
    val isManifest = urlExt in manifestExtensions

    // 0. Direct video files / manifests: keep user's chosen quality (video/audio, or GIF when cutting a fragment),
    // clear stale doc/direct-audio flags, and auto-switch GIF -> fallback video quality for full-length videos.
    if (isDirectVideo || isManifest) {
      val switchFromGif = shouldAutoSwitchFromGif(options.url, options.quality, options.timeRange != null)
      val targetQuality = if (switchFromGif) safeFallbackVideoQuality else options.quality
      val needsFix =
        switchFromGif ||
          options.isDirectAudioFile ||
          options.isDirectGifFile ||
          options.documentExtension != null ||
          (isDirectVideo && !options.allowDirectFallback)
      val fixed =
        options.copy(
          quality = targetQuality,
          isDirectAudioFile = false,
          isDirectGifFile = false,
          documentExtension = null,
          allowDirectFallback = options.allowDirectFallback || isDirectVideo,
        )
      val reason =
        when {
          switchFromGif -> "Auto-switched from GIF to ${targetQuality.label}"
          needsFix -> "Adjusted video download flags"
          else -> null
        }
      return FormatCheckResult(
        options = fixed,
        autoCorrected = needsFix,
        correctionReason = reason,
      )
    }

    val docExt = options.documentExtension?.lowercase(Locale.US) ?: urlExt?.takeIf { it in documentExtensions }

    // 1. Documents (PDF / EPUB / FB2 / CBZ)
    if (docExt != null && docExt in documentExtensions) {
      val needsFix =
        options.quality != VideoQuality.BEST ||
          options.isDirectAudioFile ||
          options.isDirectGifFile ||
          options.documentExtension != docExt ||
          options.includeSubtitles ||
          options.removeSponsors ||
          !options.allowDirectFallback
      val fixed =
        options.copy(
          quality = VideoQuality.BEST,
          documentExtension = docExt,
          isDirectAudioFile = false,
          isDirectGifFile = false,
          includeSubtitles = false,
          removeSponsors = false,
          embedAudioMetadata = false,
          embedLyrics = false,
          timeRange = null,
          allowDirectFallback = true,
        )
      return FormatCheckResult(
        options = fixed,
        autoCorrected = needsFix,
        correctionReason = if (needsFix) "Document format detected (.${docExt.uppercase(Locale.US)})" else null,
      )
    }

    // 2. Direct GIF files (path .gif or query format=gif / mime=image/gif)
    if (options.isDirectGifFile || urlExt in gifExtensions || MediaSniffer.isDirectGifUrl(options.url)) {
      val needsFix =
        options.quality != VideoQuality.GIF ||
          !options.isDirectGifFile ||
          options.isDirectAudioFile ||
          options.documentExtension != null ||
          options.includeSubtitles ||
          options.removeSponsors ||
          options.timeRange != null ||
          !options.allowDirectFallback
      val fixed =
        options.copy(
          quality = VideoQuality.GIF,
          isDirectGifFile = true,
          isDirectAudioFile = false,
          documentExtension = null,
          includeSubtitles = false,
          removeSponsors = false,
          embedAudioMetadata = false,
          embedLyrics = false,
          timeRange = null,
          allowDirectFallback = true,
        )
      return FormatCheckResult(
        options = fixed,
        autoCorrected = needsFix,
        correctionReason = if (needsFix) "Switched format to GIF" else null,
      )
    }

    // 3. Direct Audio files (MP3 / M4A / M4B / OGG / OPUS / FLAC / AAC / WAV)
    if (options.isDirectAudioFile || urlExt in audioExtensions) {
      val targetAudioFormat =
        when (urlExt) {
          "mp3" -> AudioFormat.MP3
          "m4a", "m4b", "aac" -> AudioFormat.M4A
          "opus", "ogg", "oga" -> AudioFormat.OPUS
          "flac" -> AudioFormat.FLAC
          else -> options.audioFormat
        }
      val needsFix =
        options.quality != VideoQuality.AUDIO ||
          options.audioFormat != targetAudioFormat ||
          !options.isDirectAudioFile ||
          options.isDirectGifFile ||
          options.includeSubtitles ||
          options.removeSponsors ||
          !options.allowDirectFallback
      val fixed =
        options.copy(
          quality = VideoQuality.AUDIO,
          audioFormat = targetAudioFormat,
          isDirectAudioFile = true,
          isDirectGifFile = false,
          documentExtension = null,
          includeSubtitles = false,
          removeSponsors = false,
          allowDirectFallback = true,
        )
      return FormatCheckResult(
        options = fixed,
        autoCorrected = needsFix,
        correctionReason = if (needsFix) "Audio file detected — switched to ${targetAudioFormat.label}" else null,
      )
    }

    // 4. Regular video pages / unknown URLs: avoid converting full videos to GIF unless cutting a fragment.
    if (shouldAutoSwitchFromGif(options.url, options.quality, options.timeRange != null)) {
      val targetQuality = safeFallbackVideoQuality
      return FormatCheckResult(
        options = options.copy(quality = targetQuality, isDirectGifFile = false),
        autoCorrected = true,
        correctionReason = "Auto-switched from GIF to ${targetQuality.label}",
      )
    }

    return FormatCheckResult(options = options, autoCorrected = false)
  }
}

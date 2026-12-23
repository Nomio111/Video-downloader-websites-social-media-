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
  private val gifPageExtensions = setOf("gifv")
  private val directVideoExtensions = setOf("mp4", "m4v", "webm", "mov", "mkv", "flv", "3gp")
  private val manifestExtensions = setOf("m3u8", "m3u", "mpd")
  private val knownGifHostSuffixes =
    setOf(
      "tenor.com",
      "giphy.com",
      "gph.is",
      "gfycat.com",
      "redgifs.com",
      "gifer.com",
      "makeagif.com",
      "gifbin.com",
      "picmix.com",
      "animatedimages.org",
    )
  private val knownVideoWatchHostSuffixes =
    setOf(
      "youtube.com",
      "youtu.be",
      "youtube-nocookie.com",
      "vk.com",
      "vkvideo.ru",
      "rutube.ru",
      "vimeo.com",
      "dailymotion.com",
      "dai.ly",
      "twitch.tv",
      "tiktok.com",
      "instagram.com",
      "facebook.com",
      "fb.watch",
      "bilibili.com",
      "ok.ru",
      "dzen.ru",
      "rumble.com",
      "odysee.com",
      "kick.com",
    )

  /** True when the URL likely represents a GIF file, GIF page, or silent looping GIF-MP4. */
  fun isLikelyGifUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    if (MediaSniffer.isDirectGifUrl(trimmed)) return true
    val ext = extractPathExtension(trimmed)
    if (ext in gifExtensions || ext in gifPageExtensions) return true
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
    if (knownGifHostSuffixes.any { host == it || host.endsWith(".$it") }) return true
    val pathLow = uri.path.orEmpty().lowercase(Locale.US)
    if (
      pathLow.contains("/gifs/") ||
        pathLow.contains("/gif/") ||
        pathLow.contains("/tweet_video/") ||
        pathLow.contains("-gif-")
    ) {
      return true
    }
    return false
  }

  private fun isKnownVideoWatchUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
    if (host == "vk.com" || host.endsWith(".vk.com")) {
      val pathLow = uri.path.orEmpty().lowercase(Locale.US)
      val queryLow = uri.rawQuery.orEmpty().lowercase(Locale.US)
      return pathLow.startsWith("/video") ||
        pathLow.startsWith("/clip") ||
        queryLow.contains("z=video") ||
        queryLow.contains("z=clip")
    }
    return knownVideoWatchHostSuffixes.any { host == it || host.endsWith(".$it") }
  }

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
    formatOverride: DownloadFormatOverride = DownloadFormatOverride.AUTO,
  ): Boolean {
    if (formatOverride != DownloadFormatOverride.AUTO) return false
    if (quality != VideoQuality.GIF || hasTimeRange) return false
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val urlExt = extractPathExtension(trimmed)
    if (urlExt in documentExtensions || urlExt in audioExtensions || urlExt in gifExtensions || urlExt in gifPageExtensions) {
      return false
    }
    // Never auto-switch known GIF pages/CDNs, direct GIFs, or unknown extensionless URLs
    // (which may serve Content-Type: image/gif). Only switch clear full-video sources.
    if (isLikelyGifUrl(trimmed)) {
      return false
    }
    return isDirectVideoStreamUrl(trimmed) || isKnownVideoWatchUrl(trimmed)
  }

  /** Applies a manual user override, bypassing automatic format detection and switching. */
  fun applyManualOverride(
    options: DownloadRequestOptions,
    override: DownloadFormatOverride,
    fallbackVideoQuality: VideoQuality = defaultNonGifVideoQuality,
  ): DownloadRequestOptions {
    val safeFallbackVideoQuality =
      fallbackVideoQuality.takeUnless { it.isAudioOnly || it.isGif } ?: defaultNonGifVideoQuality
    val urlExt = extractPathExtension(options.url)
    return when (override) {
      DownloadFormatOverride.AUTO -> options.copy(formatOverride = DownloadFormatOverride.AUTO)
      DownloadFormatOverride.FORCE_GIF ->
        options.copy(
          quality = VideoQuality.GIF,
          formatOverride = DownloadFormatOverride.FORCE_GIF,
          isDirectGifFile = false,
          isDirectAudioFile = false,
          documentExtension = null,
          includeSubtitles = false,
          removeSponsors = false,
          embedAudioMetadata = false,
          embedLyrics = false,
          allowDirectFallback = true,
        )
      DownloadFormatOverride.FORCE_VIDEO ->
        options.copy(
          quality = options.quality.takeUnless { it.isAudioOnly || it.isGif } ?: safeFallbackVideoQuality,
          formatOverride = DownloadFormatOverride.FORCE_VIDEO,
          isDirectGifFile = false,
          isDirectAudioFile = false,
          documentExtension = null,
          allowDirectFallback = options.allowDirectFallback || urlExt in directVideoExtensions,
        )
      DownloadFormatOverride.FORCE_AUDIO ->
        options.copy(
          quality = VideoQuality.AUDIO,
          formatOverride = DownloadFormatOverride.FORCE_AUDIO,
          isDirectGifFile = false,
          isDirectAudioFile = options.isDirectAudioFile || urlExt in audioExtensions,
          documentExtension = null,
          includeSubtitles = false,
          removeSponsors = false,
          allowDirectFallback = options.allowDirectFallback || urlExt in audioExtensions,
        )
      DownloadFormatOverride.FORCE_RAW ->
        options.copy(
          formatOverride = DownloadFormatOverride.FORCE_RAW,
          documentExtension = null,
          allowDirectFallback = true,
        )
    }
  }

  fun normalizeAndVerify(
    options: DownloadRequestOptions,
    fallbackVideoQuality: VideoQuality = defaultNonGifVideoQuality,
  ): FormatCheckResult {
    if (options.formatOverride != DownloadFormatOverride.AUTO) {
      val overridden = applyManualOverride(options, options.formatOverride, fallbackVideoQuality)
      return FormatCheckResult(options = overridden, autoCorrected = false)
    }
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

package com.example.videodownloader.data

import java.net.URI

data class SuspectedAdMedia(
  val media: DetectedMedia,
  val reasons: List<String>,
)

data class ClassifiedMedia(
  val mainMedia: List<DetectedMedia>,
  val suspectedAds: List<SuspectedAdMedia>,
)

/**
 * Separates likely main videos from probable pre-roll/banner ads and tiny clips using indirect
 * signals (URL cues, DOM loop/ad markers, short duration, small file size, and relative ratio
 * compared to the longest/largest video on the same page).
 */
object AdClassifier {
  private const val SMALL_FILE_STRICT_BYTES = 1_500_000L
  private const val SMALL_FILE_SHORT_CLIP_BYTES = 3L * 1024L * 1024L
  private const val LARGE_MAIN_VIDEO_BYTES = 15L * 1024L * 1024L
  private const val RELATIVE_SMALL_VIDEO_BYTES = 6L * 1024L * 1024L

  private val adSignalRegex =
    Regex(
      """(?:^|[._/&-])(?:adv|advert|adserver|adsystem|adservice|preroll|midroll|postroll|commercial|reklama|adfox|rtb|creative|vast|vpaid|sponsor)(?:[._/=&-]|$)|/(?:ad|ads)/""",
      RegexOption.IGNORE_CASE,
    )

  fun classify(items: List<DetectedMedia>): ClassifiedMedia {
    if (items.isEmpty()) {
      return ClassifiedMedia(mainMedia = emptyList(), suspectedAds = emptyList())
    }

    val maxDuration = items.mapNotNull { it.durationSeconds }.maxOrNull()
    val maxSize = items.mapNotNull { it.fileSizeBytes }.maxOrNull()

    val main = mutableListOf<DetectedMedia>()
    val suspected = mutableListOf<SuspectedAdMedia>()

    items.forEach { item ->
      val reasons = evaluateItem(item, maxDuration, maxSize)
      if (reasons.isEmpty()) {
        main += item
      } else {
        suspected += SuspectedAdMedia(media = item, reasons = reasons)
      }
    }

    val rankedMain = MediaSniffer.rankDetectedMedia(main)
    val reasonMap = suspected.associate { it.media.url to it.reasons }
    val rankedAds =
      MediaSniffer.rankDetectedMedia(suspected.map { it.media }).map { media ->
        SuspectedAdMedia(media = media, reasons = reasonMap[media.url].orEmpty())
      }

    return ClassifiedMedia(mainMedia = rankedMain, suspectedAds = rankedAds)
  }

  private fun evaluateItem(
    item: DetectedMedia,
    maxDuration: Int?,
    maxSize: Long?,
  ): List<String> {
    if (item.type == DetectedMediaType.DOCUMENT || item.type == DetectedMediaType.AUDIO) {
      return emptyList()
    }
    if (item.type == DetectedMediaType.GIF) {
      val gifReasons = mutableListOf<String>()
      if (hasAdUrlSignal(item.url)) {
        gifReasons += "Ad-like URL"
      }
      if (item.hasDomAdHint) {
        gifReasons += "Ad player element"
      }
      return gifReasons
    }
    val reasons = mutableListOf<String>()

    if (hasAdUrlSignal(item.url)) {
      reasons += "Ad-like URL"
    }
    if (item.hasDomAdHint) {
      reasons += "Ad player element"
    }
    if (item.isDomAutoLoopMuted && (item.durationSeconds == null || item.durationSeconds <= 30)) {
      reasons += "Auto-looping muted clip"
    }

    val isShortFormPlatform = isShortFormSource(item.pageUrl ?: item.url)

    val duration = item.durationSeconds
    var hasShortDurationReason = false
    if (!isShortFormPlatform && duration != null && duration <= 35) {
      reasons += "Short clip (${duration}s)"
      hasShortDurationReason = true
    } else if (
      !isShortFormPlatform &&
      duration != null &&
      maxDuration != null &&
      maxDuration >= 120 &&
      duration <= 60 &&
      maxDuration >= duration * 3
    ) {
      reasons += "Much shorter than main video (${duration}s)"
      hasShortDurationReason = true
    }

    val size = item.fileSizeBytes
    if (!isShortFormPlatform && size != null) {
      val smallStandalone =
        (size < SMALL_FILE_STRICT_BYTES && (duration == null || duration < 90)) ||
          (size < SMALL_FILE_SHORT_CLIP_BYTES && (duration == null || duration <= 45))
      val smallRelative =
        maxSize != null &&
          maxSize >= LARGE_MAIN_VIDEO_BYTES &&
          size <= RELATIVE_SMALL_VIDEO_BYTES &&
          maxSize >= size * 5

      if (smallStandalone) {
        reasons += "Small file (${formatFileSize(size)})"
      } else if (smallRelative && !hasShortDurationReason) {
        reasons += "Small vs main video (${formatFileSize(size)})"
      }
    }

    return reasons
  }

  private fun isShortFormSource(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains("tiktok.com") ||
      lower.contains("youtube.com/shorts/") ||
      lower.contains("instagram.com/reel") ||
      lower.contains("vk.com/clip") ||
      lower.contains("vkvideo.ru/clip") ||
      lower.contains("t.me/")
  }

  private fun hasAdUrlSignal(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val combined = listOfNotNull(uri.host, uri.path, uri.rawQuery).joinToString(" ")
    return adSignalRegex.containsMatchIn(combined)
  }
}

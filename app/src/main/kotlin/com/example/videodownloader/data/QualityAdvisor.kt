package com.example.videodownloader.data

data class QualityNotice(
  val message: String,
  val isWarning: Boolean,
)

/** Explains how the selected app quality applies to adaptive vs single-resolution streams. */
object QualityAdvisor {
  fun evaluate(
    media: DetectedMedia,
    selectedQuality: VideoQuality,
  ): QualityNotice? {
    if (selectedQuality.isAudioOnly ||
      selectedQuality.isGif ||
      media.type == DetectedMediaType.DOCUMENT ||
      media.type == DetectedMediaType.AUDIO ||
      media.type == DetectedMediaType.GIF
    ) {
      return null
    }

    if (media.isAdaptive) {
      val heights = media.availableHeights.filter { it > 0 }.distinct().sorted()
      if (heights.size >= 2) {
        val minH = heights.first()
        val maxH = heights.last()
        val targetH = selectedQuality.maxHeight
        val text =
          when {
            targetH != null && minH > targetH ->
              "Adaptive (${minH}p–${maxH}p) • lowest is ${minH}p"
            targetH != null && maxH < targetH ->
              "Adaptive (${minH}p–${maxH}p) • max is ${maxH}p"
            else ->
              "Adaptive (${minH}p–${maxH}p) • uses ${selectedQuality.label}"
          }
        return QualityNotice(message = text, isWarning = false)
      }
      return QualityNotice(
        message = "Adaptive stream • uses ${selectedQuality.label}",
        isWarning = false,
      )
    }

    val actualH = media.height?.takeIf { it > 0 }
    val targetH = selectedQuality.maxHeight
    return when {
      actualH != null && targetH != null && actualH < targetH ->
        QualityNotice(
          message = "Fixed ${actualH}p — switch quality in web player if higher is available",
          isWarning = true,
        )
      actualH != null && targetH != null && actualH > targetH ->
        QualityNotice(
          message = "Fixed ${actualH}p — will download as ${actualH}p",
          isWarning = true,
        )
      actualH != null ->
        QualityNotice(
          message = "Fixed ${actualH}p stream",
          isWarning = false,
        )
      else ->
        QualityNotice(
          message = "Single stream — quality matches what is loaded in the web player",
          isWarning = true,
        )
    }
  }

  fun hasSingleStreamWarning(
    items: List<DetectedMedia>,
    selectedQuality: VideoQuality,
  ): Boolean {
    if (selectedQuality.isAudioOnly || selectedQuality.isGif) return false
    return items.any { item ->
      item.type != DetectedMediaType.DOCUMENT &&
        item.type != DetectedMediaType.AUDIO &&
        item.type != DetectedMediaType.GIF &&
        evaluate(item, selectedQuality)?.isWarning == true
    }
  }
}

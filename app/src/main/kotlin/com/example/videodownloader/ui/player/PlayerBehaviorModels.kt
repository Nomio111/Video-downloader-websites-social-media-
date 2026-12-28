package com.example.videodownloader.ui.player

import android.content.pm.ActivityInfo
import java.util.Locale

/** Per-gesture toggles and lock/rotation preferences for the in-app player. */
data class PlayerGestureSettings(
  val brightnessSwipeEnabled: Boolean = true,
  val volumeSwipeEnabled: Boolean = true,
  val seekSwipeEnabled: Boolean = true,
  val doubleTapSeekEnabled: Boolean = true,
  val longPressSpeedBoostEnabled: Boolean = true,
  val pinchZoomEnabled: Boolean = true,
  val lockHintAutoHideSeconds: Int = DEFAULT_LOCK_HINT_SECONDS,
  val smartRotationEnabled: Boolean = true,
) {
  companion object {
    const val DEFAULT_LOCK_HINT_SECONDS = 3
    val ALLOWED_LOCK_HINT_SECONDS = listOf(2, 3, 5)

    fun sanitizeLockHintSeconds(seconds: Int): Int =
      if (seconds in ALLOWED_LOCK_HINT_SECONDS) seconds else DEFAULT_LOCK_HINT_SECONDS
  }
}

/** Auto-pause and auto-resume behavior for leaving the app, calls, and audio route changes. */
data class PlayerAutoPauseSettings(
  val autoPauseOnExit: Boolean = false,
  val pauseOnAudioUnplug: Boolean = true,
  val autoResumeOnAudioReconnect: Boolean = false,
  val autoResumeAfterCall: Boolean = true,
)

/** Pure JVM-testable rules for auto-pause and auto-resume behavior. */
internal object PlayerAutoPausePolicy {
  fun effectiveKeepInBackground(
    isAudioOnly: Boolean,
    backgroundVideoAudioEnabled: Boolean,
    autoPauseOnExit: Boolean,
  ): Boolean {
    if (autoPauseOnExit) return false
    return isAudioOnly || backgroundVideoAudioEnabled
  }

  fun shouldResumeOnHeadsetReconnect(
    settings: PlayerAutoPauseSettings,
    pausedDueToBecomingNoisy: Boolean,
    hasActiveMedia: Boolean,
    hasError: Boolean,
  ): Boolean =
    settings.autoResumeOnAudioReconnect &&
      pausedDueToBecomingNoisy &&
      hasActiveMedia &&
      !hasError

  fun shouldResumeAfterTransientFocusLoss(
    settings: PlayerAutoPauseSettings,
    pausedDueToTransientFocusLoss: Boolean,
    hasActiveMedia: Boolean,
    hasError: Boolean,
  ): Boolean =
    settings.autoResumeAfterCall &&
      pausedDueToTransientFocusLoss &&
      hasActiveMedia &&
      !hasError

  fun shouldTrackPauseReason(reason: Int, audioFocusLossReason: Int, becomingNoisyReason: Int): PauseCause =
    when (reason) {
      becomingNoisyReason -> PauseCause.AUDIO_BECOMING_NOISY
      audioFocusLossReason -> PauseCause.AUDIO_FOCUS_LOSS
      else -> PauseCause.USER_OR_OTHER
    }

  enum class PauseCause {
    NONE,
    AUDIO_BECOMING_NOISY,
    AUDIO_FOCUS_LOSS,
    USER_OR_OTHER,
  }
}

/** Smart rotation logic: matches video orientation first, then toggles portrait/landscape. */
internal object SmartRotationHelper {
  fun nextRequestedOrientation(
    smartRotationEnabled: Boolean,
    isCurrentlyLandscape: Boolean,
    videoWidth: Int,
    videoHeight: Int,
  ): Int {
    if (!smartRotationEnabled || videoWidth <= 0 || videoHeight <= 0) {
      return if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    }
    val videoIsPortrait = videoHeight > videoWidth
    return if (isCurrentlyLandscape) {
      if (videoIsPortrait) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      }
    } else {
      if (videoIsPortrait) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    }
  }

  /**
   * Resolves the orientation to enter when tapping the rotate button while smart mode is enabled.
   * For portrait videos, tapping rotate while in portrait explicitly rotates to landscape so the
   * user is never stuck; tapping again returns to portrait. For landscape videos, matches video.
   */
  fun resolveToggleTarget(
    isCurrentlyLandscape: Boolean,
    videoWidth: Int,
    videoHeight: Int,
    smartRotationEnabled: Boolean,
    alreadyAutoAligned: Boolean,
  ): Int {
    if (!smartRotationEnabled || videoWidth <= 0 || videoHeight <= 0 || alreadyAutoAligned) {
      return if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    }
    val isLandscapeVideo = videoWidth >= videoHeight
    return if (isLandscapeVideo) {
      if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    } else {
      // Portrait video: keep portrait if user is accidentally tilted, else toggle freely.
      if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    }
  }
}

/** Live technical snapshot of the currently playing media ("Stats for nerds"). */
data class PlayerMediaStats(
  val fileName: String = "",
  val mimeType: String = "",
  val isAudioOnly: Boolean = false,
  val videoWidth: Int = 0,
  val videoHeight: Int = 0,
  val frameRate: Float = 0f,
  val videoBitrateBps: Int = 0,
  val videoCodec: String = "",
  val videoMime: String = "",
  val videoDecoderName: String = "",
  val audioCodec: String = "",
  val audioMime: String = "",
  val audioBitrateBps: Int = 0,
  val audioSampleRateHz: Int = 0,
  val audioChannels: Int = 0,
  val audioDecoderName: String = "",
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedPositionMs: Long = 0L,
  val bufferedPercent: Int = 0,
  val totalBufferedDurationMs: Long = 0L,
  val droppedVideoFrames: Long = 0L,
  val renderedVideoFrames: Long = 0L,
  val playbackSpeed: Float = 1f,
)

internal object PlayerMediaStatsHelper {
  fun isSoftwareDecoder(decoderName: String): Boolean {
    if (decoderName.isBlank()) return false
    return PlayerErrorHelper.isSoftwareCodecName(decoderName)
  }

  fun formatResolution(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return "—"
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    val label =
      when {
        maxDim >= 3840 || minDim >= 2160 -> " (4K)"
        maxDim >= 2560 && minDim >= 1400 -> " (2K)"
        maxDim >= 1920 || minDim >= 1080 -> " (1080p)"
        maxDim >= 1280 || minDim >= 720 -> " (720p)"
        minDim >= 480 -> " (480p)"
        else -> ""
      }
    return "${width}×${height}$label"
  }

  fun formatFps(fps: Float): String {
    if (fps <= 0f || !fps.isFinite()) return "—"
    return if (kotlin.math.abs(fps - kotlin.math.round(fps)) < 0.005f) {
      "${kotlin.math.round(fps).toInt()} fps"
    } else {
      String.format(Locale.US, "%.2f fps", fps)
    }
  }

  fun formatBitrate(bps: Int): String {
    if (bps <= 0) return "—"
    return when {
      bps >= 1_000_000 -> String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0)
      bps >= 1_000 -> "${bps / 1_000} kbps"
      else -> "$bps bps"
    }
  }

  fun formatCodec(codec: String, mime: String): String {
    val c = codec.trim()
    val m = mime.trim().substringAfter('/', mime.trim())
    return when {
      c.isNotEmpty() && m.isNotEmpty() -> "$m ($c)"
      m.isNotEmpty() -> m
      c.isNotEmpty() -> c
      else -> "—"
    }
  }

  fun formatAudioLayout(sampleRateHz: Int, channels: Int): String {
    val parts = mutableListOf<String>()
    if (sampleRateHz > 0) {
      val khz = sampleRateHz / 1000.0
      parts += if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000} kHz" else String.format(Locale.US, "%.1f kHz", khz)
    }
    if (channels > 0) {
      parts +=
        when (channels) {
          1 -> "Mono (1.0)"
          2 -> "Stereo (2.0)"
          6 -> "5.1"
          8 -> "7.1"
          else -> "${channels}ch"
        }
    }
    return if (parts.isEmpty()) "—" else parts.joinToString(" • ")
  }

  fun formatDecoderBadge(decoderName: String, hwLabel: String = "HW", swLabel: String = "SW"): String {
    if (decoderName.isBlank()) return "—"
    val mode = if (isSoftwareDecoder(decoderName)) swLabel else hwLabel
    return "$mode • $decoderName"
  }

  fun formatBuffer(totalBufferedMs: Long, bufferedPercent: Int): String {
    val sec = (totalBufferedMs.coerceAtLeast(0L) / 1000.0)
    val pct = bufferedPercent.coerceIn(0, 100)
    return String.format(Locale.US, "%.1f s (%d%%)", sec, pct)
  }

  fun formatDroppedFrames(dropped: Long, rendered: Long): String {
    val d = dropped.coerceAtLeast(0L)
    if (rendered <= 0L) return "$d"
    val ratio = (d.toDouble() / (d + rendered).toDouble()) * 100.0
    return String.format(Locale.US, "%d / %d (%.1f%%)", d, d + rendered, ratio)
  }
}

package com.example.videodownloader.data

sealed interface TimeRangeParseResult {
  data object Empty : TimeRangeParseResult

  data class Valid(val range: DownloadTimeRange) : TimeRangeParseResult

  data class Error(val message: String) : TimeRangeParseResult
}

/**
 * Parses and validates user-entered start/end timecodes (MM:SS, HH:MM:SS, or raw seconds)
 * into a normalized [DownloadTimeRange] for yt-dlp `--download-sections`.
 */
object TimeRangeParser {
  private const val MAX_SECONDS = 359_999L // ~100 hours

  fun parse(startInput: String, endInput: String): TimeRangeParseResult {
    val cleanStart = startInput.trim()
    val cleanEnd = endInput.trim()

    if (cleanStart.isEmpty() && cleanEnd.isEmpty()) {
      return TimeRangeParseResult.Empty
    }

    val startSeconds =
      if (cleanStart.isEmpty()) {
        null
      } else {
        parseTimecode(cleanStart)
          ?: return TimeRangeParseResult.Error("Invalid start time (use MM:SS, HH:MM:SS, or seconds)")
      }

    val endSeconds =
      if (cleanEnd.isEmpty()) {
        null
      } else {
        parseTimecode(cleanEnd)
          ?: return TimeRangeParseResult.Error("Invalid end time (use MM:SS, HH:MM:SS, or seconds)")
      }

    if ((startSeconds == null || startSeconds == 0L) && endSeconds == null) {
      return TimeRangeParseResult.Error("Enter an end time or a start time greater than 00:00")
    }

    val effectiveStart = startSeconds ?: 0L
    if (endSeconds != null && endSeconds <= effectiveStart) {
      return TimeRangeParseResult.Error("End time must be greater than start time")
    }

    return TimeRangeParseResult.Valid(
      DownloadTimeRange(
        startSeconds = startSeconds,
        endSeconds = endSeconds,
      ),
    )
  }

  fun parseTimecode(raw: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    val parts = trimmed.split(':')
    val totalSeconds =
      when (parts.size) {
        1 -> {
          if (!parts[0].all { it.isDigit() }) return null
          parts[0].toLongOrNull() ?: return null
        }
        2 -> {
          if (parts.any { it.isEmpty() || !it.all(Char::isDigit) }) return null
          val minutes = parts[0].toLongOrNull() ?: return null
          val seconds = parts[1].toLongOrNull() ?: return null
          if (seconds >= 60L) return null
          safeMultiplyAdd(minutes, 60L, seconds) ?: return null
        }
        3 -> {
          if (parts.any { it.isEmpty() || !it.all(Char::isDigit) }) return null
          val hours = parts[0].toLongOrNull() ?: return null
          val minutes = parts[1].toLongOrNull() ?: return null
          val seconds = parts[2].toLongOrNull() ?: return null
          if (minutes >= 60L || seconds >= 60L) return null
          val hSec = safeMultiplyAdd(hours, 3600L, 0L) ?: return null
          val mSec = safeMultiplyAdd(minutes, 60L, seconds) ?: return null
          if (hSec > MAX_SECONDS - mSec) return null
          hSec + mSec
        }
        else -> return null
      }

    return totalSeconds.takeIf { it in 0L..MAX_SECONDS }
  }

  private fun safeMultiplyAdd(value: Long, factor: Long, add: Long): Long? {
    if (value < 0L || add < 0L) return null
    if (value > (MAX_SECONDS - add) / factor) return null
    return value * factor + add
  }
}

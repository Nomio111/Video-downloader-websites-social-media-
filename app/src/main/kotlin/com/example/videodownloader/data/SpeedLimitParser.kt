package com.example.videodownloader.data

import java.util.Locale

data class ParsedSpeedLimit(
  val normalizedInput: String,
  val bytesPerSecond: Long,
  val ytDlpArg: String,
)

sealed interface SpeedLimitParseResult {
  data object Unlimited : SpeedLimitParseResult

  data class Valid(val limit: ParsedSpeedLimit) : SpeedLimitParseResult

  data object Invalid : SpeedLimitParseResult
}

/**
 * Parses a download speed limit entered in Settings into bytes/sec (for direct downloads) and a
 * normalized `--limit-rate` argument for yt-dlp. Bare numbers are interpreted as MB/s; optional
 * `K`/`M` (or Cyrillic `К`/`М`) suffixes are also supported. Blank or `0` means unlimited.
 */
object SpeedLimitParser {
  @Volatile var globalLimitBytesPerSecond: Long? = null

  private const val KB_BYTES = 1024L
  private const val MB_BYTES = 1024L * 1024L
  private val INPUT_REGEX = Regex("""^(\d+(?:\.\d+)?)\s*([km]|kb|mb|kb/s|mb/s)?$""")

  fun parse(rawInput: String?): SpeedLimitParseResult {
    val prepared =
      rawInput
        ?.trim()
        ?.replace(',', '.')
        ?.replace("КБ/С", "k", ignoreCase = true)
        ?.replace("МБ/С", "m", ignoreCase = true)
        ?.replace("КБ", "k", ignoreCase = true)
        ?.replace("МБ", "m", ignoreCase = true)
        ?.replace('К', 'k')
        ?.replace('к', 'k')
        ?.replace('М', 'm')
        ?.replace('м', 'm')
        ?.lowercase(Locale.US)
        .orEmpty()

    if (prepared.isEmpty()) return SpeedLimitParseResult.Unlimited

    val match = INPUT_REGEX.matchEntire(prepared) ?: return SpeedLimitParseResult.Invalid
    val amount = match.groupValues[1].toDoubleOrNull() ?: return SpeedLimitParseResult.Invalid
    if (!amount.isFinite()) return SpeedLimitParseResult.Invalid
    if (amount == 0.0) return SpeedLimitParseResult.Unlimited
    if (amount < 0.0) return SpeedLimitParseResult.Invalid

    val unitToken = match.groupValues[2]
    val multiplier =
      when {
        unitToken.startsWith("k") -> KB_BYTES
        else -> MB_BYTES
      }

    val bytesPerSecondDouble = amount * multiplier
    if (!bytesPerSecondDouble.isFinite() || bytesPerSecondDouble > Long.MAX_VALUE / 2) {
      return SpeedLimitParseResult.Invalid
    }
    val bytesPerSecond = bytesPerSecondDouble.toLong()
    if (bytesPerSecond < KB_BYTES) {
      return SpeedLimitParseResult.Invalid
    }

    val kilobytes = (bytesPerSecond / KB_BYTES).coerceAtLeast(1L)
    val ytDlpArg =
      if (bytesPerSecond % MB_BYTES == 0L) {
        "${bytesPerSecond / MB_BYTES}M"
      } else {
        "${kilobytes}K"
      }

    val normalizedNumber =
      if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
    val normalizedInput =
      if (unitToken.startsWith("k")) {
        "${normalizedNumber}K"
      } else {
        normalizedNumber
      }

    return SpeedLimitParseResult.Valid(
      ParsedSpeedLimit(
        normalizedInput = normalizedInput,
        bytesPerSecond = bytesPerSecond,
        ytDlpArg = ytDlpArg,
      ),
    )
  }

  fun ytDlpLimitRateArg(rawInput: String?): String? =
    when (val parsed = parse(rawInput)) {
      is SpeedLimitParseResult.Valid -> parsed.limit.ytDlpArg
      SpeedLimitParseResult.Unlimited, SpeedLimitParseResult.Invalid -> null
    }

  fun bytesPerSecond(rawInput: String?): Long? =
    when (val parsed = parse(rawInput)) {
      is SpeedLimitParseResult.Valid -> parsed.limit.bytesPerSecond
      SpeedLimitParseResult.Unlimited, SpeedLimitParseResult.Invalid -> null
    }
}

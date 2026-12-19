package com.example.videodownloader.data

import java.util.Locale

data class DownloadScheduleConfig(
  val enabled: Boolean = false,
  val startHour: Int = 1,
  val endHour: Int = 7,
  val chargingOnly: Boolean = false,
) {
  val normalizedStartHour: Int
    get() = startHour.coerceIn(0, 23)

  val normalizedEndHour: Int
    get() = endHour.coerceIn(0, 23)

  fun formatWindow(): String =
    String.format(Locale.US, "%02d:00–%02d:00", normalizedStartHour, normalizedEndHour)
}

enum class ScheduleBlockReason {
  WAITING_FOR_SCHEDULE,
  WAITING_FOR_CHARGER,
}

/** Pure-Kotlin policy evaluating whether downloads are allowed under time-window and charger rules. */
object DownloadSchedulePolicy {
  fun isHourInWindow(
    hourOfDay: Int,
    startHour: Int,
    endHour: Int,
  ): Boolean {
    val hour = ((hourOfDay % 24) + 24) % 24
    val start = ((startHour % 24) + 24) % 24
    val end = ((endHour % 24) + 24) % 24
    return when {
      start == end -> true
      start < end -> hour in start until end
      else -> hour >= start || hour < end
    }
  }

  fun evaluateBlockReason(
    config: DownloadScheduleConfig,
    currentHour: Int,
    isCharging: Boolean,
  ): ScheduleBlockReason? {
    if (config.enabled && !isHourInWindow(currentHour, config.normalizedStartHour, config.normalizedEndHour)) {
      return ScheduleBlockReason.WAITING_FOR_SCHEDULE
    }
    if (config.chargingOnly && !isCharging) {
      return ScheduleBlockReason.WAITING_FOR_CHARGER
    }
    return null
  }
}

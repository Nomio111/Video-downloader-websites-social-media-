package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadSchedulePolicyTest {

  @Test
  fun isHourInWindowHandlesSameDayAndOvernightWindows() {
    assertTrue(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 1, startHour = 1, endHour = 7))
    assertTrue(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 6, startHour = 1, endHour = 7))
    assertFalse(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 7, startHour = 1, endHour = 7))
    assertFalse(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 23, startHour = 1, endHour = 7))

    assertTrue(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 23, startHour = 23, endHour = 7))
    assertTrue(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 2, startHour = 23, endHour = 7))
    assertFalse(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 12, startHour = 23, endHour = 7))

    assertTrue(DownloadSchedulePolicy.isHourInWindow(hourOfDay = 15, startHour = 5, endHour = 5))
  }

  @Test
  fun evaluateBlockReasonChecksScheduleWindowAndChargingState() {
    val scheduleOnly = DownloadScheduleConfig(enabled = true, startHour = 1, endHour = 7)
    assertEquals("01:00–07:00", scheduleOnly.formatWindow())
    assertNull(DownloadSchedulePolicy.evaluateBlockReason(scheduleOnly, currentHour = 3, isCharging = false))
    assertEquals(
      ScheduleBlockReason.WAITING_FOR_SCHEDULE,
      DownloadSchedulePolicy.evaluateBlockReason(scheduleOnly, currentHour = 14, isCharging = true),
    )

    val chargingOnly = DownloadScheduleConfig(enabled = false, chargingOnly = true)
    assertEquals(
      ScheduleBlockReason.WAITING_FOR_CHARGER,
      DownloadSchedulePolicy.evaluateBlockReason(chargingOnly, currentHour = 14, isCharging = false),
    )
    assertNull(DownloadSchedulePolicy.evaluateBlockReason(chargingOnly, currentHour = 14, isCharging = true))
  }
}

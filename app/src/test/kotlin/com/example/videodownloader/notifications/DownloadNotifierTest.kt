package com.example.videodownloader.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadNotifierTest {

  @Test
  fun notificationIdForItem_isDeterministicAndInBounds() {
    val ids = listOf("item-1", "video_abc", "", "a-very-long-id-1234567890", "日本語")
    for (id in ids) {
      val notifId = DownloadNotifier.notificationIdForItem(id)
      assertEquals(notifId, DownloadNotifier.notificationIdForItem(id))
      assertTrue("Expected $notifId in [2000, 101999]", notifId in 2_000..101_999)
    }
  }

  @Test
  fun actionRequestCodes_areDistinctFromNotificationIdAndEachOther() {
    val notifId = DownloadNotifier.notificationIdForItem("sample-video-42")
    val openCode = DownloadNotifier.openActionRequestCode(notifId)
    val shareCode = DownloadNotifier.shareActionRequestCode(notifId)

    assertNotEquals(notifId, openCode)
    assertNotEquals(notifId, shareCode)
    assertNotEquals(openCode, shareCode)
    assertTrue(openCode >= 102_000)
    assertTrue(shareCode >= 202_000)
  }

  @Test
  fun resolveNotificationMimeType_fallsBackForBlank() {
    assertEquals("*/*", DownloadNotifier.resolveNotificationMimeType(""))
    assertEquals("*/*", DownloadNotifier.resolveNotificationMimeType("   "))
    assertEquals("video/mp4", DownloadNotifier.resolveNotificationMimeType(" video/mp4 "))
    assertEquals("application/pdf", DownloadNotifier.resolveNotificationMimeType("application/pdf"))
  }

  @Test
  fun formatCompletionDetail_includesFileNameSizeAndLocation() {
    val detail = DownloadNotifier.formatCompletionDetail("episode01.mp4", 2L * 1024L * 1024L, "Movies/Downloader")
    assertTrue(detail.startsWith("episode01.mp4 ("))
    assertTrue(detail.endsWith(") • Movies/Downloader"))
  }
}

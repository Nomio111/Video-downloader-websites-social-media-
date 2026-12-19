package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadResilienceAndArchiveTest {

  @Test
  fun normalizeArchiveUrl_stripsTrackingFragmentTrailingSlashAndLowercasesHost() {
    val a = DownloadArchiveHelper.normalizeArchiveUrl("https://YouTu.be/abc123/?si=xyz&utm_source=tg#t=10")
    val b = DownloadArchiveHelper.normalizeArchiveUrl("https://youtu.be/abc123")
    assertEquals(b, a)
    assertEquals("https://youtu.be/abc123", a)
  }

  @Test
  fun checkBatch_separatesNewArchivedAndQueuedUrls() {
    val archive = setOf("https://example.com/already-done?si=1")
    val inQueue = setOf("https://example.com/queued/")
    val result =
      DownloadArchiveHelper.checkBatch(
        candidates =
          listOf(
            "https://example.com/fresh",
            "https://example.com/already-done?utm_medium=chat",
            "https://example.com/queued",
          ),
        archive = archive,
        activeAndQueued = inQueue,
      )
    assertEquals(listOf("https://example.com/fresh"), result.newUrls)
    assertEquals(listOf("https://example.com/already-done?utm_medium=chat"), result.duplicateUrls)
    assertEquals(listOf("https://example.com/queued"), result.inQueueUrls)
    assertTrue(result.hasDuplicates)
    assertEquals(2, result.totalSkipped)
  }

  @Test
  fun addToArchive_deduplicatesAndCapsSize() {
    val seeded = (1..DownloadArchiveHelper.MAX_ARCHIVE_URLS).map { "https://example.com/v/$it" }.toSet()
    val updated = DownloadArchiveHelper.addToArchive(seeded, "https://example.com/v/new?si=abc")
    assertEquals(DownloadArchiveHelper.MAX_ARCHIVE_URLS, updated.size)
    assertFalse("https://example.com/v/1" in updated)
    assertTrue("https://example.com/v/new" in updated)
  }

  @Test
  fun normalizeConcurrentFragments_acceptsOnlySupportedCounts() {
    assertEquals(1, normalizeConcurrentFragments(1))
    assertEquals(2, normalizeConcurrentFragments(2))
    assertEquals(4, normalizeConcurrentFragments(4))
    assertEquals(8, normalizeConcurrentFragments(8))
    assertEquals(DEFAULT_CONCURRENT_FRAGMENTS, normalizeConcurrentFragments(3))
    assertEquals(DEFAULT_CONCURRENT_FRAGMENTS, normalizeConcurrentFragments(16))
  }

  @Test
  fun defaultRetryBackoffDelayMs_increasesExponentially() {
    assertEquals(3_000L, defaultRetryBackoffDelayMs(1))
    assertEquals(8_000L, defaultRetryBackoffDelayMs(2))
    assertEquals(18_000L, defaultRetryBackoffDelayMs(3))
    assertEquals(18_000L, defaultRetryBackoffDelayMs(5))
  }

  @Test
  fun isTransientDownloadError_handles5xxAndPermanentMarkers() {
    assertTrue(isTransientDownloadError(RuntimeException("HTTP Error 502: Bad Gateway")))
    assertTrue(isTransientDownloadError(RuntimeException("HTTP Error 503: Service Unavailable")))
    assertTrue(isTransientDownloadError(RuntimeException("HTTP Error 500: Internal Server Error")))
    assertFalse(isTransientDownloadError(RuntimeException("HTTP Error 404: Not Found")))
    assertFalse(isTransientDownloadError(RuntimeException("HTTP Error 403: Forbidden")))
  }

  @Test
  fun backupCodec_roundTripsConcurrentFragmentsAndSkipDuplicates() {
    val snapshot =
      AppBackupSnapshot(
        concurrentFragments = 8,
        skipDuplicatesEnabled = false,
      )
    val decoded = requireNotNull(AppBackupCodec.decode(AppBackupCodec.encode(snapshot)))
    assertEquals(8, decoded.concurrentFragments)
    assertFalse(decoded.skipDuplicatesEnabled)
  }
}

package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProgressFormatTest {

  @Test
  fun formatDownloadSpeed_formatsUnitsAndIgnoresInvalidValues() {
    assertEquals("", formatDownloadSpeed(0.0))
    assertEquals("", formatDownloadSpeed(-50.0))
    assertEquals("512 B/s", formatDownloadSpeed(512.0))
    assertEquals("800 KB/s", formatDownloadSpeed(800 * 1024.0))
    assertEquals("3.5 MB/s", formatDownloadSpeed(3.5 * 1024.0 * 1024.0))
    assertEquals("1.25 GB/s", formatDownloadSpeed(1.25 * 1024.0 * 1024.0 * 1024.0))
  }

  @Test
  fun parseSizeTokenToBytes_parsesBinaryAndDecimalUnits() {
    assertEquals(1024L, parseSizeTokenToBytes("1KiB"))
    assertEquals(1_048_576L, parseSizeTokenToBytes("~1MiB"))
    assertEquals(1_000_000L, parseSizeTokenToBytes("1MB"))
    assertNull(parseSizeTokenToBytes("Unknown"))
  }

  @Test
  fun formatYtDlpProgressLine_computesDownloadedOverTotalAndSpeed() {
    val line = formatYtDlpProgressLine("[download]  50.0% of ~100.00MiB at 4.00MiB/s ETA 00:12")
    assertEquals("50.0 MB / 100.0 MB • 4.0 MB/s", line)

    val noSpeed = formatYtDlpProgressLine("[download]  25.0% of 200.00MiB at Unknown ETA --:--")
    assertEquals("50.0 MB / 200.0 MB", noSpeed)

    assertEquals("[Merger] Merging formats into mp4", formatYtDlpProgressLine("[Merger] Merging formats into mp4"))
  }
}

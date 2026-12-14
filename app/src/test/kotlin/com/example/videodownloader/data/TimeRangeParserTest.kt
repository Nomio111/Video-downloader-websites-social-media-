package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeRangeParserTest {
  @Test
  fun parsesMmSsHhMmSsRawSecondsAndOpenIntervalsIntoYtDlpSpecs() {
    val standard = TimeRangeParser.parse(" 01:20 ", "03:45") as TimeRangeParseResult.Valid
    assertEquals(80L, standard.range.startSeconds)
    assertEquals(225L, standard.range.endSeconds)
    assertEquals("*01:20-03:45", standard.range.toYtDlpSectionSpec())
    assertEquals("01:20 – 03:45", standard.range.displayLabel())
    assertEquals("01-20_to_03-45", standard.range.toFileNameTag())

    val hours = TimeRangeParser.parse("1:05:30", "01:10:05") as TimeRangeParseResult.Valid
    assertEquals("*01:05:30-01:10:05", hours.range.toYtDlpSectionSpec())

    val rawSeconds = TimeRangeParser.parse("90", "150") as TimeRangeParseResult.Valid
    assertEquals("*01:30-02:30", rawSeconds.range.toYtDlpSectionSpec())

    val toEnd = TimeRangeParser.parse("1:20", "") as TimeRangeParseResult.Valid
    assertEquals("*01:20-inf", toEnd.range.toYtDlpSectionSpec())
    assertEquals("01:20 – End", toEnd.range.displayLabel())
    assertEquals("01-20_to_end", toEnd.range.toFileNameTag())

    val fromStart = TimeRangeParser.parse("", "3:45") as TimeRangeParseResult.Valid
    assertEquals("*00:00-03:45", fromStart.range.toYtDlpSectionSpec())
    assertEquals("00-00_to_03-45", fromStart.range.toFileNameTag())
  }

  @Test
  fun rejectsEmptyMalformedZeroAndReversedIntervals() {
    assertTrue(TimeRangeParser.parse(" ", "") is TimeRangeParseResult.Empty)
    assertTrue(TimeRangeParser.parse("03:45", "01:20") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("01:20", "01:20") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("", "00:00") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("0", "") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("01:75", "03:00") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("1:65:00", "2:00:00") is TimeRangeParseResult.Error)
    assertTrue(TimeRangeParser.parse("abc", "03:00") is TimeRangeParseResult.Error)
  }
}

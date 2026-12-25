package com.example.videodownloader.ui.player

import java.io.ByteArrayOutputStream
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesPlaybackHelperTest {

  @Test
  fun extractSeriesKey_supportsStandardAndAnimeFormatsWithoutFalseMatchingYears() {
    assertEquals("attack on titan", SeriesGrouper.extractSeriesKey("Attack.on.Titan.S01E02.mkv"))
    assertEquals("frieren", SeriesGrouper.extractSeriesKey("Frieren - 04 [1080p].mkv"))
    assertEquals("frieren", SeriesGrouper.extractSeriesKey("Frieren - 12v2.mkv"))
    assertEquals("наруто", SeriesGrouper.extractSeriesKey("Наруто серия 15.mp4"))
    assertNull(SeriesGrouper.extractSeriesKey("Blade Runner 2049.mp4"))
    assertNull(SeriesGrouper.extractSeriesKey("2001 - A Space Odyssey.mp4"))
  }

  @Test
  fun matchTrackIndex_followsExactThenLabelThenLanguagePriority() {
    val tracks =
      listOf(
        TrackCandidate(language = "ja", label = "Japanese Original"),
        TrackCandidate(language = "ru", label = "Studio Band"),
        TrackCandidate(language = "ru", label = "AniLibria"),
        TrackCandidate(language = "en", label = "English"),
      )

    assertEquals(2, SeriesPlaybackHelper.matchTrackIndex(tracks, targetLang = "ru", targetLabel = "anilibria"))
    assertEquals(2, SeriesPlaybackHelper.matchTrackIndex(tracks, targetLang = "und", targetLabel = "AniLibria"))
    assertEquals(1, SeriesPlaybackHelper.matchTrackIndex(tracks, targetLang = "ru", targetLabel = "Unknown Studio"))
    assertNull(SeriesPlaybackHelper.matchTrackIndex(tracks, targetLang = "fr", targetLabel = "French"))
    assertNull(SeriesPlaybackHelper.matchTrackIndex(tracks, targetLang = "und", targetLabel = "   "))
  }

  @Test
  fun resolveSkipAction_prefersExactChaptersAndFallsBackToApproxForSeries() {
    val chapters =
      SeriesPlaybackHelper.fillChapterEndTimes(
        listOf(
          MediaChapter(startMs = 0L, endMs = 0L, title = "Prologue"),
          MediaChapter(startMs = 60_000L, endMs = 150_000L, title = "Opening"),
          MediaChapter(startMs = 150_000L, endMs = 0L, title = "Part A"),
          MediaChapter(startMs = 1_260_000L, endMs = 1_350_000L, title = "ED"),
        ),
        durationMs = 1_440_000L,
      )

    // Exact Opening chapter
    val op =
      SeriesPlaybackHelper.resolveSkipAction(
        chapters = chapters,
        positionMs = 70_000L,
        durationMs = 1_440_000L,
        isSeries = true,
        isAudioOnly = false,
        isStream = false,
        skipOpeningSec = 85,
        dismissedForItem = false,
      )
    assertNotNull(op)
    assertTrue(op!!.isExactChapter)
    assertEquals(SkipKind.OPENING, op.kind)
    assertEquals(150_000L, op.targetMs)

    // Outside OP/ED when file has explicit chapters -> do NOT show guessing fallback
    assertNull(
      SeriesPlaybackHelper.resolveSkipAction(
        chapters = chapters,
        positionMs = 10_000L,
        durationMs = 1_440_000L,
        isSeries = true,
        isAudioOnly = false,
        isStream = false,
        skipOpeningSec = 85,
        dismissedForItem = false,
      ),
    )

    // Exact Ending chapter
    val ed =
      SeriesPlaybackHelper.resolveSkipAction(
        chapters = chapters,
        positionMs = 1_270_000L,
        durationMs = 1_440_000L,
        isSeries = true,
        isAudioOnly = false,
        isStream = false,
        skipOpeningSec = 85,
        dismissedForItem = false,
      )
    assertNotNull(ed)
    assertTrue(ed!!.isExactChapter)
    assertEquals(SkipKind.ENDING, ed.kind)
    assertEquals(1_350_000L, ed.targetMs)

    // No chapters, series >= 5m, within first 4m -> approximate +85 s
    val approx =
      SeriesPlaybackHelper.resolveSkipAction(
        chapters = emptyList(),
        positionMs = 30_000L,
        durationMs = 1_440_000L,
        isSeries = true,
        isAudioOnly = false,
        isStream = false,
        skipOpeningSec = 85,
        dismissedForItem = false,
      )
    assertNotNull(approx)
    assertTrue(!approx!!.isExactChapter)
    assertEquals(115_000L, approx.targetMs)
    assertEquals(85_000L, approx.jumpDeltaMs)

    // Hidden when non-series, short clip, past window, dismissed, audio, or stream
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 10_000L, 1_440_000L, false, false, false, 85, false))
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 10_000L, 180_000L, true, false, false, 85, false))
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 250_000L, 1_440_000L, true, false, false, 85, false))
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 10_000L, 1_440_000L, true, false, false, 85, true))
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 10_000L, 1_440_000L, true, true, false, 85, false))
    assertNull(SeriesPlaybackHelper.resolveSkipAction(emptyList(), 10_000L, 1_440_000L, true, false, true, 85, false))
  }

  @Test
  fun mkvChapterParser_readsTailChaptersViaSeekHead() {
    val chapPayload =
      ebmlElem(
        0x45B9, // EditionEntry
        ebmlElem(
          0xB6, // ChapterAtom
          ebmlUint(0x91, 0L) +
            ebmlUint(0x92, 90_000_000_000L) +
            ebmlElem(0x80, ebmlString(0x85, "OP")),
        ) +
          ebmlElem(
            0xB6,
            ebmlUint(0x91, 90_000_000_000L) +
              ebmlString(0x80, "") /* ignored empty display */ +
              ebmlElem(0x80, ebmlString(0x85, "Episode")),
          ),
      )
    val chaptersElem = ebmlElem(0x1043A770, chapPayload)
    val filler = ByteArray(1024) { 0x42 }
    val chaptersRelOffset = buildSeekHead(0L).size + filler.size
    val seekHead = buildSeekHead(chaptersRelOffset.toLong())
    assertEquals(buildSeekHead(0L).size, seekHead.size)

    val ebmlHeader = ebmlElem(0x1A45DFA3, byteArrayOf())
    val segmentPayload = seekHead + filler + chaptersElem
    val mkvBytes = ebmlHeader + ebmlElem(0x18538067, segmentPayload)

    val tmp = kotlin.io.path.createTempFile("mkv_chap_test", ".mkv").toFile()
    try {
      tmp.writeBytes(mkvBytes)
      val parsed = RandomAccessFile(tmp, "r").use { raf -> MkvChapterParser.parseFromChannel(raf.channel) }
      assertEquals(2, parsed.size)
      assertEquals(0L, parsed[0].startMs)
      assertEquals(90_000L, parsed[0].endMs)
      assertEquals("OP", parsed[0].title)
      assertEquals(90_000L, parsed[1].startMs)
      assertEquals("Episode", parsed[1].title)
    } finally {
      tmp.delete()
    }
  }

  private fun buildSeekHead(chaptersRelPos: Long): ByteArray {
    // Fixed 4-byte uint so SeekHead size stays constant when computing offset.
    val posBytes =
      byteArrayOf(
        ((chaptersRelPos shr 24) and 0xFF).toByte(),
        ((chaptersRelPos shr 16) and 0xFF).toByte(),
        ((chaptersRelPos shr 8) and 0xFF).toByte(),
        (chaptersRelPos and 0xFF).toByte(),
      )
    val seekEntry =
      ebmlElem(0x53AB, byteArrayOf(0x10, 0x43, 0xA7.toByte(), 0x70)) +
        ebmlElem(0x53AC, posBytes)
    return ebmlElem(0x114D9B74, ebmlElem(0x4DBB, seekEntry))
  }

  private fun ebmlElem(id: Long, payload: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    writeRawId(out, id)
    writeVintSize(out, payload.size)
    out.write(payload)
    return out.toByteArray()
  }

  private fun ebmlUint(id: Long, value: Long): ByteArray {
    val buf = ByteArray(8)
    for (i in 0..7) {
      buf[i] = ((value shr ((7 - i) * 8)) and 0xFF).toByte()
    }
    return ebmlElem(id, buf)
  }

  private fun ebmlString(id: Long, value: String): ByteArray = ebmlElem(id, value.toByteArray(Charsets.UTF_8))

  private fun writeRawId(out: ByteArrayOutputStream, id: Long) {
    val len =
      when {
        id <= 0xFFL -> 1
        id <= 0xFFFFL -> 2
        id <= 0xFFFFFFL -> 3
        else -> 4
      }
    for (i in len - 1 downTo 0) {
      out.write(((id shr (i * 8)) and 0xFFL).toInt())
    }
  }

  private fun writeVintSize(out: ByteArrayOutputStream, size: Int) {
    require(size < 0x4000)
    if (size < 0x7F) {
      out.write(0x80 or size)
    } else {
      out.write(0x40 or (size shr 8))
      out.write(size and 0xFF)
    }
  }
}

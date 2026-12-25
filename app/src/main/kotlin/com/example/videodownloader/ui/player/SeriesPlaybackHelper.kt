package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SeriesSubtitleMode(val code: Int) {
  DEFAULT(0),
  OFF(1),
  TRACK(2);

  companion object {
    fun fromCode(code: Int): SeriesSubtitleMode = entries.firstOrNull { it.code == code } ?: DEFAULT
  }
}

data class SeriesPlaybackPref(
  val audioLang: String? = null,
  val audioLabel: String? = null,
  val subtitleMode: SeriesSubtitleMode = SeriesSubtitleMode.DEFAULT,
  val subtitleLang: String? = null,
  val subtitleLabel: String? = null,
  val skipOpeningSec: Int = DEFAULT_SKIP_OPENING_SEC,
  val updatedAtMs: Long = 0L,
) {
  companion object {
    const val DEFAULT_SKIP_OPENING_SEC = 85
    val SKIP_OPTIONS_SEC: List<Int> = listOf(60, 85, 90, 120)

    fun sanitizeSkipSeconds(seconds: Int): Int = seconds.coerceIn(15, 300)
  }
}

data class MediaChapter(
  val startMs: Long,
  val endMs: Long,
  val title: String,
)

enum class SkipKind {
  OPENING,
  ENDING,
}

data class SkipOpeningAction(
  val kind: SkipKind,
  val targetMs: Long,
  val jumpDeltaMs: Long,
  val isExactChapter: Boolean,
)

data class TrackCandidate(
  val language: String?,
  val label: String?,
)

/**
 * Pure Kotlin helpers for series-wide audio/subtitle remembering and
 * exact (MKV chapter) vs approximate (~ +85 s) opening/ending skip buttons.
 */
object SeriesPlaybackHelper {
  private const val MIN_SERIES_VIDEO_DURATION_MS = 5L * 60L * 1_000L
  private const val APPROX_OPENING_WINDOW_MS = 4L * 60L * 1_000L
  private const val CHAPTER_END_MARGIN_MS = 2_000L

  private val OPENING_CHAPTER_REGEX =
    Regex("""(?i)\b(op\d*|opening|intro|заставка|опенинг)\b""")
  private val ENDING_CHAPTER_REGEX =
    Regex("""(?i)\b(ed\d*|ending|outro|credits|титры|эндинг)\b""")

  fun normalizeToken(value: String?): String? {
    val clean = value?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return clean.takeIf { it.isNotEmpty() && it != "und" }
  }

  /**
   * Matches a saved semantic track signature against available tracks in the new episode.
   * Priority: exact (language + label) -> label -> language -> null.
   */
  fun matchTrackIndex(
    candidates: List<TrackCandidate>,
    targetLang: String?,
    targetLabel: String?,
  ): Int? {
    if (candidates.isEmpty()) return null
    val wantLang = normalizeToken(targetLang)
    val wantLabel = normalizeToken(targetLabel)
    if (wantLang == null && wantLabel == null) return null

    if (wantLang != null && wantLabel != null) {
      val exact =
        candidates.indexOfFirst {
          normalizeToken(it.language) == wantLang && normalizeToken(it.label) == wantLabel
        }
      if (exact >= 0) return exact
    }
    if (wantLabel != null) {
      val byLabel = candidates.indexOfFirst { normalizeToken(it.label) == wantLabel }
      if (byLabel >= 0) return byLabel
    }
    if (wantLang != null) {
      val byLang = candidates.indexOfFirst { normalizeToken(it.language) == wantLang }
      if (byLang >= 0) return byLang
    }
    return null
  }

  fun classifyChapterTitle(title: String): SkipKind? {
    val trimmed = title.trim()
    if (trimmed.isEmpty()) return null
    return when {
      OPENING_CHAPTER_REGEX.containsMatchIn(trimmed) -> SkipKind.OPENING
      ENDING_CHAPTER_REGEX.containsMatchIn(trimmed) -> SkipKind.ENDING
      else -> null
    }
  }

  /**
   * Resolves the skip button action for the current playback position.
   * Prefers exact MKV chapter boundaries; falls back to an approximate `+skipOpeningSec` jump
   * during the first 4 minutes of a series/anime video when no chapters are present.
   */
  fun resolveSkipAction(
    chapters: List<MediaChapter>,
    positionMs: Long,
    durationMs: Long,
    isSeries: Boolean,
    isAudioOnly: Boolean,
    isStream: Boolean,
    skipOpeningSec: Int,
    dismissedForItem: Boolean,
  ): SkipOpeningAction? {
    if (isAudioOnly || isStream || durationMs <= 0L) return null

    if (chapters.isNotEmpty()) {
      val matchingChapter =
        chapters.firstOrNull { ch ->
          val kind = classifyChapterTitle(ch.title) ?: return@firstOrNull false
          val resolvedEnd = if (ch.endMs > ch.startMs) ch.endMs else return@firstOrNull false
          positionMs >= ch.startMs && positionMs < (resolvedEnd - CHAPTER_END_MARGIN_MS) &&
            (kind == SkipKind.OPENING || kind == SkipKind.ENDING)
        }
      if (matchingChapter != null) {
        val kind = classifyChapterTitle(matchingChapter.title) ?: SkipKind.OPENING
        val target = matchingChapter.endMs.coerceIn(positionMs, durationMs)
        return SkipOpeningAction(
          kind = kind,
          targetMs = target,
          jumpDeltaMs = (target - positionMs).coerceAtLeast(0L),
          isExactChapter = true,
        )
      }
      // If file has explicit Opening/Ending chapters, don't show a guessing fallback button outside them.
      val hasAnySkipChapter = chapters.any { classifyChapterTitle(it.title) != null }
      if (hasAnySkipChapter) return null
    }

    if (!isSeries || dismissedForItem || durationMs < MIN_SERIES_VIDEO_DURATION_MS) return null
    if (positionMs !in 0L..APPROX_OPENING_WINDOW_MS) return null
    val jumpMs = SeriesPlaybackPref.sanitizeSkipSeconds(skipOpeningSec) * 1_000L
    val target = (positionMs + jumpMs).coerceAtMost(durationMs)
    if (target <= positionMs + 5_000L) return null
    return SkipOpeningAction(
      kind = SkipKind.OPENING,
      targetMs = target,
      jumpDeltaMs = jumpMs,
      isExactChapter = false,
    )
  }

  /** Fills omitted chapter endMs values using the next chapter's startMs or [durationMs]. */
  fun fillChapterEndTimes(chapters: List<MediaChapter>, durationMs: Long): List<MediaChapter> {
    if (chapters.isEmpty()) return emptyList()
    val sorted = chapters.sortedBy { it.startMs }
    return sorted.mapIndexed { idx, ch ->
      if (ch.endMs > ch.startMs) {
        ch
      } else {
        val inferredEnd =
          sorted.getOrNull(idx + 1)?.startMs
            ?: durationMs.takeIf { it > ch.startMs }
            ?: ch.startMs
        ch.copy(endMs = inferredEnd)
      }
    }
  }
}

/**
 * Lightweight, strictly bounded pure-Kotlin EBML parser for MKV/WebM embedded chapters.
 * Follows top-level `SeekHead` pointers so both front- and tail-placed `Chapters` elements
 * are read in a few KB with zero full-file scan or third-party dependencies.
 */
object MkvChapterParser {
  private const val ID_EBML = 0x1A45DFA3L
  private const val ID_SEGMENT = 0x18538067L
  private const val ID_SEEK_HEAD = 0x114D9B74L
  private const val ID_SEEK = 0x4DBBL
  private const val ID_SEEK_ID = 0x53ABL
  private const val ID_SEEK_POSITION = 0x53ACL
  private const val ID_CHAPTERS = 0x1043A770L
  private const val ID_EDITION_ENTRY = 0x45B9L
  private const val ID_CHAPTER_ATOM = 0xB6L
  private const val ID_CHAPTER_TIME_START = 0x91L
  private const val ID_CHAPTER_TIME_END = 0x92L
  private const val ID_CHAPTER_DISPLAY = 0x80L
  private const val ID_CHAP_STRING = 0x85L

  private const val MAX_INITIAL_SCAN_BYTES = 256 * 1024L
  private const val MAX_CHAPTERS_BYTES = 512 * 1024

  suspend fun readChaptersFromUri(
    context: Context,
    contentUri: String,
    mimeType: String,
  ): List<MediaChapter> =
    withContext(Dispatchers.IO) {
      val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return@withContext emptyList()
      val scheme = uri.scheme?.lowercase(Locale.ROOT)
      if (scheme != "content" && scheme != "file") return@withContext emptyList()
      // Quick check: still inspect generic octet-stream/video since MKV can carry blank mime.
      if (mimeType.startsWith("audio/", ignoreCase = true)) return@withContext emptyList()
      runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
          FileInputStream(pfd.fileDescriptor).use { fis ->
            parseFromChannel(fis.channel)
          }
        }.orEmpty()
      }.getOrDefault(emptyList())
    }

  internal fun parseFromChannel(channel: FileChannel): List<MediaChapter> {
    val fileSize = channel.size()
    if (fileSize < 16L) return emptyList()
    val headBytes = readRange(channel, 0L, minOf(fileSize, MAX_INITIAL_SCAN_BYTES).toInt())
    if (headBytes.size < 8) return emptyList()

    // Confirm EBML signature quickly so MP4/AVI files exit in <1 ms.
    val firstId = readVint(headBytes, 0, maskLeadingBit = false) ?: return emptyList()
    if (firstId.value != ID_EBML) return emptyList()
    val firstSize = readVint(headBytes, firstId.nextPos, maskLeadingBit = true) ?: return emptyList()
    var pos = firstSize.nextPos + firstSize.value.toInt().coerceAtLeast(0)
    if (pos >= headBytes.size) return emptyList()

    val segId = readVint(headBytes, pos, maskLeadingBit = false) ?: return emptyList()
    if (segId.value != ID_SEGMENT) return emptyList()
    val segSize = readVint(headBytes, segId.nextPos, maskLeadingBit = true) ?: return emptyList()
    val segDataStart = segSize.nextPos.toLong()
    val segEnd =
      if (segSize.isUnknownSize) fileSize else minOf(fileSize, segDataStart + segSize.value)

    var scanOffset = segDataStart
    var chaptersOffsetFromSeek: Long? = null
    val visitedSeekHeads = mutableSetOf<Long>()
    val pendingSeekHeads = ArrayDeque<Long>()

    // Scan top-level elements inside the initial window.
    while (scanOffset < minOf(segEnd, headBytes.size.toLong())) {
      val id = readVint(headBytes, scanOffset.toInt(), maskLeadingBit = false) ?: break
      val size = readVint(headBytes, id.nextPos, maskLeadingBit = true) ?: break
      val dataStart = size.nextPos.toLong()
      val dataLen = if (size.isUnknownSize) -1L else size.value
      val elemEnd = if (dataLen >= 0L) dataStart + dataLen else segEnd

      when (id.value) {
        ID_CHAPTERS -> {
          if (dataLen in 1L..MAX_CHAPTERS_BYTES.toLong()) {
            val payload = readRange(channel, dataStart, dataLen.toInt())
            return parseChaptersPayload(payload)
          }
          return emptyList()
        }
        ID_SEEK_HEAD -> {
          if (dataLen in 1L..MAX_CHAPTERS_BYTES.toLong() && visitedSeekHeads.add(scanOffset)) {
            val payload = readRange(channel, dataStart, dataLen.toInt())
            val found = parseSeekHead(payload)
            found.chaptersRelPos?.let { chaptersOffsetFromSeek = segDataStart + it }
            found.nextSeekHeadRelPos.forEach { rel ->
              val abs = segDataStart + rel
              if (abs in segDataStart until segEnd && abs !in visitedSeekHeads) {
                pendingSeekHeads.addLast(abs)
              }
            }
          }
        }
      }
      if (dataLen < 0L || elemEnd <= scanOffset) break
      scanOffset = elemEnd
    }

    // Follow chained SeekHead entries if Chapters wasn't at the front of the file.
    var hops = 0
    while (chaptersOffsetFromSeek == null && pendingSeekHeads.isNotEmpty() && hops < 4) {
      hops++
      val absPos = pendingSeekHeads.removeFirst()
      if (!visitedSeekHeads.add(absPos)) continue
      val header = readRange(channel, absPos, 16)
      val id = readVint(header, 0, maskLeadingBit = false) ?: continue
      if (id.value != ID_SEEK_HEAD) continue
      val size = readVint(header, id.nextPos, maskLeadingBit = true) ?: continue
      if (size.isUnknownSize || size.value <= 0L || size.value > MAX_CHAPTERS_BYTES) continue
      val payload = readRange(channel, absPos + size.nextPos, size.value.toInt())
      val found = parseSeekHead(payload)
      found.chaptersRelPos?.let { chaptersOffsetFromSeek = segDataStart + it }
      found.nextSeekHeadRelPos.forEach { rel ->
        val nextAbs = segDataStart + rel
        if (nextAbs in segDataStart until segEnd && nextAbs !in visitedSeekHeads) {
          pendingSeekHeads.addLast(nextAbs)
        }
      }
    }

    val chapAbs = chaptersOffsetFromSeek ?: return emptyList()
    if (chapAbs !in segDataStart until segEnd) return emptyList()
    val header = readRange(channel, chapAbs, 16)
    val id = readVint(header, 0, maskLeadingBit = false) ?: return emptyList()
    if (id.value != ID_CHAPTERS) return emptyList()
    val size = readVint(header, id.nextPos, maskLeadingBit = true) ?: return emptyList()
    if (size.isUnknownSize || size.value <= 0L || size.value > MAX_CHAPTERS_BYTES) return emptyList()
    val payload = readRange(channel, chapAbs + size.nextPos, size.value.toInt())
    return parseChaptersPayload(payload)
  }

  private data class SeekHeadResult(
    val chaptersRelPos: Long? = null,
    val nextSeekHeadRelPos: List<Long> = emptyList(),
  )

  private fun parseSeekHead(bytes: ByteArray): SeekHeadResult {
    var chaptersPos: Long? = null
    val seekHeads = mutableListOf<Long>()
    var pos = 0
    while (pos < bytes.size) {
      val id = readVint(bytes, pos, maskLeadingBit = false) ?: break
      val size = readVint(bytes, id.nextPos, maskLeadingBit = true) ?: break
      if (size.isUnknownSize || size.value < 0L) break
      val end = (size.nextPos + size.value.toInt()).coerceAtMost(bytes.size)
      if (id.value == ID_SEEK) {
        var seekId: Long? = null
        var seekPos: Long? = null
        var sub = size.nextPos
        while (sub < end) {
          val sid = readVint(bytes, sub, maskLeadingBit = false) ?: break
          val ssz = readVint(bytes, sid.nextPos, maskLeadingBit = true) ?: break
          if (ssz.isUnknownSize || ssz.value < 0L) break
          val send = (ssz.nextPos + ssz.value.toInt()).coerceAtMost(end)
          when (sid.value) {
            ID_SEEK_ID -> seekId = readUnsignedBigEndian(bytes, ssz.nextPos, send - ssz.nextPos)
            ID_SEEK_POSITION -> seekPos = readUnsignedBigEndian(bytes, ssz.nextPos, send - ssz.nextPos)
          }
          sub = send
        }
        if (seekPos != null) {
          when (seekId) {
            ID_CHAPTERS -> chaptersPos = seekPos
            ID_SEEK_HEAD -> seekHeads += seekPos
          }
        }
      }
      if (end <= pos) break
      pos = end
    }
    return SeekHeadResult(chaptersPos, seekHeads)
  }

  /** Parses the raw payload bytes of an EBML `Chapters` element into [MediaChapter]s. */
  internal fun parseChaptersPayload(bytes: ByteArray): List<MediaChapter> {
    val result = mutableListOf<MediaChapter>()
    var pos = 0
    while (pos < bytes.size) {
      val id = readVint(bytes, pos, maskLeadingBit = false) ?: break
      val size = readVint(bytes, id.nextPos, maskLeadingBit = true) ?: break
      if (size.isUnknownSize || size.value < 0L) break
      val end = (size.nextPos + size.value.toInt()).coerceAtMost(bytes.size)
      if (id.value == ID_EDITION_ENTRY) {
        parseEditionEntry(bytes, size.nextPos, end, result)
      }
      if (end <= pos) break
      pos = end
    }
    return result
  }

  private fun parseEditionEntry(bytes: ByteArray, start: Int, end: Int, out: MutableList<MediaChapter>) {
    var pos = start
    while (pos < end) {
      val id = readVint(bytes, pos, maskLeadingBit = false) ?: break
      val size = readVint(bytes, id.nextPos, maskLeadingBit = true) ?: break
      if (size.isUnknownSize || size.value < 0L) break
      val elemEnd = (size.nextPos + size.value.toInt()).coerceAtMost(end)
      if (id.value == ID_CHAPTER_ATOM) {
        parseChapterAtom(bytes, size.nextPos, elemEnd)?.let { out += it }
      }
      if (elemEnd <= pos) break
      pos = elemEnd
    }
  }

  private fun parseChapterAtom(bytes: ByteArray, start: Int, end: Int): MediaChapter? {
    var startNs: Long? = null
    var endNs: Long? = null
    var title = ""
    var pos = start
    while (pos < end) {
      val id = readVint(bytes, pos, maskLeadingBit = false) ?: break
      val size = readVint(bytes, id.nextPos, maskLeadingBit = true) ?: break
      if (size.isUnknownSize || size.value < 0L) break
      val elemEnd = (size.nextPos + size.value.toInt()).coerceAtMost(end)
      when (id.value) {
        ID_CHAPTER_TIME_START -> startNs = readUnsignedBigEndian(bytes, size.nextPos, elemEnd - size.nextPos)
        ID_CHAPTER_TIME_END -> endNs = readUnsignedBigEndian(bytes, size.nextPos, elemEnd - size.nextPos)
        ID_CHAPTER_DISPLAY -> {
          val parsedTitle = parseChapterDisplayTitle(bytes, size.nextPos, elemEnd)
          if (title.isEmpty() && !parsedTitle.isNullOrBlank()) title = parsedTitle
        }
      }
      if (elemEnd <= pos) break
      pos = elemEnd
    }
    val sNs = startNs ?: return null
    val startMs = (sNs / 1_000_000L).coerceAtLeast(0L)
    val endMs = endNs?.let { (it / 1_000_000L).coerceAtLeast(0L) } ?: 0L
    return MediaChapter(startMs = startMs, endMs = endMs, title = title)
  }

  private fun parseChapterDisplayTitle(bytes: ByteArray, start: Int, end: Int): String? {
    var pos = start
    while (pos < end) {
      val id = readVint(bytes, pos, maskLeadingBit = false) ?: break
      val size = readVint(bytes, id.nextPos, maskLeadingBit = true) ?: break
      if (size.isUnknownSize || size.value < 0L) break
      val elemEnd = (size.nextPos + size.value.toInt()).coerceAtMost(end)
      if (id.value == ID_CHAP_STRING) {
        return String(bytes, size.nextPos, elemEnd - size.nextPos, Charsets.UTF_8).trim()
      }
      if (elemEnd <= pos) break
      pos = elemEnd
    }
    return null
  }

  private data class VintResult(
    val value: Long,
    val nextPos: Int,
    val isUnknownSize: Boolean,
  )

  private fun readVint(bytes: ByteArray, offset: Int, maskLeadingBit: Boolean): VintResult? {
    if (offset >= bytes.size) return null
    val first = bytes[offset].toInt() and 0xFF
    if (first == 0) return null
    var mask = 0x80
    var len = 1
    while (len <= 8 && (first and mask) == 0) {
      mask = mask shr 1
      len++
    }
    if (len > 8 || offset + len > bytes.size) return null
    var value = if (maskLeadingBit) (first and (mask - 1)).toLong() else first.toLong()
    for (i in 1 until len) {
      value = (value shl 8) or (bytes[offset + i].toLong() and 0xFFL)
    }
    val allOnes = if (maskLeadingBit) ((1L shl (7 * len)) - 1L) else -1L
    val unknown = maskLeadingBit && value == allOnes
    return VintResult(value = value, nextPos = offset + len, isUnknownSize = unknown)
  }

  private fun readUnsignedBigEndian(bytes: ByteArray, offset: Int, length: Int): Long {
    var result = 0L
    val end = (offset + length.coerceIn(0, 8)).coerceAtMost(bytes.size)
    for (i in offset until end) {
      result = (result shl 8) or (bytes[i].toLong() and 0xFFL)
    }
    return result
  }

  private fun readRange(channel: FileChannel, offset: Long, length: Int): ByteArray {
    if (length <= 0 || offset < 0L || offset >= channel.size()) return ByteArray(0)
    val toRead = minOf(length.toLong(), channel.size() - offset).toInt()
    val buf = ByteBuffer.allocate(toRead)
    var pos = offset
    while (buf.hasRemaining()) {
      val read = channel.read(buf, pos)
      if (read <= 0) break
      pos += read
    }
    return if (buf.position() == toRead) buf.array() else buf.array().copyOf(buf.position())
  }
}

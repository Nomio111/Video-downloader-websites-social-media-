package com.example.videodownloader.ui.books

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure SharedPreferences JSON store for the built-in book & manga reader:
 * remembers last page, reading status, favorites, collections, bookmarks/notes,
 * imported local files, and ReadEra-style display preferences.
 */
class BookReaderStore(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _revision = MutableStateFlow(0L)
  val revision: StateFlow<Long> = _revision.asStateFlow()

  private fun bumpRevision() {
    _revision.value = _revision.value + 1L
  }

  fun loadSettings(): BookReaderSettings =
    BookReaderSettings(
      theme = ReadingTheme.fromCode(prefs.getInt(KEY_THEME, ReadingTheme.DAY.code)),
      pageMode = ReaderPageMode.fromCode(prefs.getInt(KEY_PAGE_MODE, ReaderPageMode.PAGED_LTR.code)),
      mangaDefaultRtl = prefs.getBoolean(KEY_MANGA_DEFAULT_RTL, true),
      autoCropMargins = prefs.getBoolean(KEY_AUTO_CROP, false),
      fontSizeSp = prefs.getInt(KEY_FONT_SIZE_SP, 18).coerceIn(12, 32),
      lineHeightMultiplier = prefs.getFloat(KEY_LINE_HEIGHT, 1.45f).coerceIn(1.15f, 2.1f),
      horizontalMarginDp = prefs.getInt(KEY_MARGIN_DP, 18).coerceIn(6, 40),
      fontFamily = ReaderFontFamily.fromCode(prefs.getInt(KEY_FONT_FAMILY, ReaderFontFamily.SERIF.code)),
      boldText = prefs.getBoolean(KEY_BOLD_TEXT, false),
      keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
      volumeKeysFlip = prefs.getBoolean(KEY_VOLUME_KEYS_FLIP, true),
      orientationMode =
        ReaderOrientationMode.fromCode(prefs.getInt(KEY_ORIENTATION, ReaderOrientationMode.AUTO.code)),
      brightnessOverride = prefs.getFloat(KEY_BRIGHTNESS, -1f),
      ttsSpeed = prefs.getFloat(KEY_TTS_SPEED, 1.0f).coerceIn(0.6f, 2.2f),
    )

  fun saveSettings(settings: BookReaderSettings) {
    prefs.edit()
      .putInt(KEY_THEME, settings.theme.code)
      .putInt(KEY_PAGE_MODE, settings.pageMode.code)
      .putBoolean(KEY_MANGA_DEFAULT_RTL, settings.mangaDefaultRtl)
      .putBoolean(KEY_AUTO_CROP, settings.autoCropMargins)
      .putInt(KEY_FONT_SIZE_SP, settings.fontSizeSp.coerceIn(12, 32))
      .putFloat(KEY_LINE_HEIGHT, settings.lineHeightMultiplier.coerceIn(1.15f, 2.1f))
      .putInt(KEY_MARGIN_DP, settings.horizontalMarginDp.coerceIn(6, 40))
      .putInt(KEY_FONT_FAMILY, settings.fontFamily.code)
      .putBoolean(KEY_BOLD_TEXT, settings.boldText)
      .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
      .putBoolean(KEY_VOLUME_KEYS_FLIP, settings.volumeKeysFlip)
      .putInt(KEY_ORIENTATION, settings.orientationMode.code)
      .putFloat(KEY_BRIGHTNESS, settings.brightnessOverride)
      .putFloat(KEY_TTS_SPEED, settings.ttsSpeed.coerceIn(0.6f, 2.2f))
      .apply()
    bumpRevision()
  }

  fun loadAllProgress(): Map<String, BookReadingProgress> {
    val raw = prefs.getString(KEY_PROGRESS_JSON, null) ?: return emptyMap()
    return decodeProgressMap(raw)
  }

  fun loadProgress(key: String): BookReadingProgress? = loadAllProgress()[key]

  fun savePageProgress(
    key: String,
    fileName: String,
    contentUri: String,
    pageIndex: Int,
    totalPages: Int,
  ) {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key]
    val safeTotal = totalPages.coerceAtLeast(0)
    val safePage = if (safeTotal > 0) pageIndex.coerceIn(0, safeTotal - 1) else pageIndex.coerceAtLeast(0)
    val autoStatus =
      when {
        safeTotal > 0 && safePage >= safeTotal - 1 -> ReadingStatus.READ
        prev?.status == ReadingStatus.NONE || prev?.status == ReadingStatus.TO_READ || prev == null ->
          ReadingStatus.READING
        else -> prev.status
      }
    map[key] =
      (prev ?: BookReadingProgress(key = key)).copy(
        fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
        contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
        lastPage = safePage,
        totalPages = if (safeTotal > 0) safeTotal else prev?.totalPages ?: 0,
        lastReadAtMs = System.currentTimeMillis(),
        status = autoStatus,
      )
    persistProgressMap(map)
  }

  fun setStatus(
    key: String,
    fileName: String,
    contentUri: String,
    status: ReadingStatus,
  ) {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key]
    map[key] =
      (prev ?: BookReadingProgress(key = key)).copy(
        fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
        contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
        status = status,
      )
    persistProgressMap(map)
  }

  fun toggleFavorite(
    key: String,
    fileName: String,
    contentUri: String,
  ): Boolean {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key]
    val nextFav = !(prev?.isFavorite ?: false)
    map[key] =
      (prev ?: BookReadingProgress(key = key)).copy(
        fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
        contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
        isFavorite = nextFav,
      )
    persistProgressMap(map)
    return nextFav
  }

  fun setCollection(
    key: String,
    fileName: String,
    contentUri: String,
    collection: String,
  ) {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key]
    map[key] =
      (prev ?: BookReadingProgress(key = key)).copy(
        fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
        contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
        collection = collection.trim(),
      )
    persistProgressMap(map)
  }

  fun addBookmark(
    key: String,
    fileName: String,
    contentUri: String,
    pageIndex: Int,
    chapterTitle: String,
    note: String,
  ): BookBookmark {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key] ?: BookReadingProgress(key = key, fileName = fileName, contentUri = contentUri)
    val bm =
      BookBookmark(
        id = "${System.currentTimeMillis()}_$pageIndex",
        pageIndex = pageIndex.coerceAtLeast(0),
        chapterTitle = chapterTitle.trim(),
        note = note.trim(),
        createdAtMs = System.currentTimeMillis(),
      )
    val nextList = (prev.bookmarks + bm).sortedBy { it.pageIndex }
    map[key] =
      prev.copy(
        fileName = fileName.ifBlank { prev.fileName },
        contentUri = contentUri.ifBlank { prev.contentUri },
        bookmarks = nextList,
      )
    persistProgressMap(map)
    return bm
  }

  fun removeBookmark(key: String, bookmarkId: String) {
    val map = loadAllProgress().toMutableMap()
    val prev = map[key] ?: return
    map[key] = prev.copy(bookmarks = prev.bookmarks.filterNot { it.id == bookmarkId })
    persistProgressMap(map)
  }

  fun loadAllGlobalBookmarks(): List<GlobalBookBookmark> =
    loadAllProgress().values
      .flatMap { prog ->
        prog.bookmarks.map { bm ->
          GlobalBookBookmark(
            bookKey = prog.key,
            bookTitle = prog.fileName.ifBlank { prog.key },
            contentUri = prog.contentUri,
            bookmark = bm,
          )
        }
      }
      .sortedByDescending { it.bookmark.createdAtMs }

  fun loadImportedLocalBooks(): List<ImportedLocalBook> {
    val raw = prefs.getString(KEY_IMPORTED_LOCAL, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val uri = obj.optString("uri").trim()
          val name = obj.optString("name").trim()
          if (uri.isEmpty() || name.isEmpty()) continue
          add(
            ImportedLocalBook(
              uri = uri,
              fileName = name,
              mimeType = obj.optString("mime", ""),
              sizeBytes = obj.optLong("size", 0L).coerceAtLeast(0L),
              addedAtMs = obj.optLong("addedAt", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun addImportedLocalBook(book: ImportedLocalBook) {
    val existing = loadImportedLocalBooks().filterNot { it.uri == book.uri }
    val next = listOf(book) + existing
    val arr = JSONArray()
    next.take(200).forEach { entry ->
      arr.put(
        JSONObject()
          .put("uri", entry.uri)
          .put("name", entry.fileName)
          .put("mime", entry.mimeType)
          .put("size", entry.sizeBytes)
          .put("addedAt", entry.addedAtMs),
      )
    }
    prefs.edit().putString(KEY_IMPORTED_LOCAL, arr.toString()).apply()
    bumpRevision()
  }

  fun removeImportedLocalBook(uri: String) {
    val next = loadImportedLocalBooks().filterNot { it.uri == uri }
    val arr = JSONArray()
    next.forEach { entry ->
      arr.put(
        JSONObject()
          .put("uri", entry.uri)
          .put("name", entry.fileName)
          .put("mime", entry.mimeType)
          .put("size", entry.sizeBytes)
          .put("addedAt", entry.addedAtMs),
      )
    }
    prefs.edit().putString(KEY_IMPORTED_LOCAL, arr.toString()).apply()
    bumpRevision()
  }

  private fun persistProgressMap(map: Map<String, BookReadingProgress>) {
    prefs.edit().putString(KEY_PROGRESS_JSON, encodeProgressMap(map)).apply()
    bumpRevision()
  }

  companion object {
    private const val PREFS_NAME = "book_reader_prefs"
    private const val KEY_THEME = "theme"
    private const val KEY_PAGE_MODE = "page_mode"
    private const val KEY_MANGA_DEFAULT_RTL = "manga_default_rtl"
    private const val KEY_AUTO_CROP = "auto_crop"
    private const val KEY_FONT_SIZE_SP = "font_size_sp"
    private const val KEY_LINE_HEIGHT = "line_height"
    private const val KEY_MARGIN_DP = "margin_dp"
    private const val KEY_FONT_FAMILY = "font_family"
    private const val KEY_BOLD_TEXT = "bold_text"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_VOLUME_KEYS_FLIP = "volume_keys_flip"
    private const val KEY_ORIENTATION = "orientation_mode"
    private const val KEY_BRIGHTNESS = "brightness_override"
    private const val KEY_TTS_SPEED = "tts_speed"
    private const val KEY_PROGRESS_JSON = "progress_map_v2"
    private const val KEY_IMPORTED_LOCAL = "imported_local_books_json"

    private fun esc(s: String): String =
      buildString(s.length) {
        s.forEach { ch ->
          when (ch) {
            '\\' -> append("\\\\")
            '|' -> append("\\p")
            ';' -> append("\\s")
            ':' -> append("\\c")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
          }
        }
      }

    private fun unesc(s: String): String =
      buildString(s.length) {
        var i = 0
        while (i < s.length) {
          val ch = s[i]
          if (ch == '\\' && i + 1 < s.length) {
            when (s[i + 1]) {
              '\\' -> append('\\')
              'p' -> append('|')
              's' -> append(';')
              'c' -> append(':')
              'n' -> append('\n')
              'r' -> append('\r')
              else -> append(s[i + 1])
            }
            i += 2
          } else {
            append(ch)
            i++
          }
        }
      }

    internal fun encodeProgressMap(map: Map<String, BookReadingProgress>): String =
      map.entries.joinToString("\n") { (key, p) ->
        val bms =
          p.bookmarks.joinToString(";") { bm ->
            listOf(
              esc(bm.id),
              bm.pageIndex.toString(),
              esc(bm.chapterTitle),
              esc(bm.note),
              bm.createdAtMs.toString(),
            ).joinToString("::")
          }
        listOf(
          esc(key),
          esc(p.fileName),
          esc(p.contentUri),
          p.lastPage.toString(),
          p.totalPages.toString(),
          p.lastReadAtMs.toString(),
          p.status.code.toString(),
          if (p.isFavorite) "1" else "0",
          esc(p.collection),
          bms,
        ).joinToString("|")
      }

    internal fun decodeProgressMap(raw: String): Map<String, BookReadingProgress> {
      if (raw.isBlank()) return emptyMap()
      val result = LinkedHashMap<String, BookReadingProgress>()
      raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
        val parts = line.split('|')
        if (parts.size < 10) return@forEach
        val key = unesc(parts[0])
        if (key.isBlank()) return@forEach
        val bmsRaw = parts.subList(9, parts.size).joinToString("|")
        val bookmarks =
          if (bmsRaw.isBlank()) {
            emptyList()
          } else {
            bmsRaw.split(';').mapNotNull { entry ->
              val f = entry.split("::")
              if (f.size < 5) return@mapNotNull null
              BookBookmark(
                id = unesc(f[0]),
                pageIndex = f[1].toIntOrNull()?.coerceAtLeast(0) ?: 0,
                chapterTitle = unesc(f[2]),
                note = unesc(f[3]),
                createdAtMs = f[4].toLongOrNull() ?: 0L,
              )
            }
          }
        result[key] =
          BookReadingProgress(
            key = key,
            fileName = unesc(parts[1]),
            contentUri = unesc(parts[2]),
            lastPage = parts[3].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            totalPages = parts[4].toIntOrNull()?.coerceAtLeast(0) ?: 0,
            lastReadAtMs = parts[5].toLongOrNull() ?: 0L,
            status = ReadingStatus.fromCode(parts[6].toIntOrNull() ?: 0),
            isFavorite = parts[7] == "1",
            collection = unesc(parts[8]),
            bookmarks = bookmarks,
          )
      }
      return result
    }
  }
}

data class ImportedLocalBook(
  val uri: String,
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val addedAtMs: Long,
)

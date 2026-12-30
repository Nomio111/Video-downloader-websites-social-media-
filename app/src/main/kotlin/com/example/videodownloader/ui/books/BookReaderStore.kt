package com.example.videodownloader.ui.books

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thread-safe SharedPreferences store for the built-in book & manga reader.
 * Uses a process-wide lock and revision [StateFlow] so updates from [MainActivity] and
 * [com.example.videodownloader.StandaloneBookReaderActivity] stay in sync.
 */
class BookReaderStore(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  val revision: StateFlow<Long> = sharedRevision.asStateFlow()

  private fun bumpRevision() {
    sharedRevision.update { it + 1L }
  }

  fun loadSettings(): BookReaderSettings =
    synchronized(storeLock) {
      val rawBrightness = prefs.getFloat(KEY_BRIGHTNESS, -1f)
      val safeBrightness = if (rawBrightness < 0f) -1f else rawBrightness.coerceIn(0.05f, 1f)
      BookReaderSettings(
        theme = ReadingTheme.fromCode(prefs.getInt(KEY_THEME, ReadingTheme.DAY.code)),
        followAppTheme = prefs.getBoolean(KEY_FOLLOW_APP_THEME, true),
        invertPdfInNightMode = prefs.getBoolean(KEY_INVERT_PDF_NIGHT, false),
        pageMode = ReaderPageMode.fromCode(prefs.getInt(KEY_PAGE_MODE, ReaderPageMode.PAGED_LTR.code)),
        mangaDefaultRtl = prefs.getBoolean(KEY_MANGA_DEFAULT_RTL, true),
        autoCropMargins = prefs.getBoolean(KEY_AUTO_CROP, false),
        fitPageWidth = prefs.getBoolean(KEY_FIT_PAGE_WIDTH, false),
        lockZoomAcrossPages = prefs.getBoolean(KEY_LOCK_ZOOM, false),
        fontSizeSp = prefs.getInt(KEY_FONT_SIZE_SP, 18).coerceIn(12, 32),
        lineHeightMultiplier = prefs.getFloat(KEY_LINE_HEIGHT, 1.45f).coerceIn(1.15f, 2.1f),
        horizontalMarginDp = prefs.getInt(KEY_MARGIN_DP, 18).coerceIn(6, 40),
        fontFamily = ReaderFontFamily.fromCode(prefs.getInt(KEY_FONT_FAMILY, ReaderFontFamily.SERIF.code)),
        boldText = prefs.getBoolean(KEY_BOLD_TEXT, false),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        volumeKeysFlip = prefs.getBoolean(KEY_VOLUME_KEYS_FLIP, true),
        orientationMode =
          ReaderOrientationMode.fromCode(prefs.getInt(KEY_ORIENTATION, ReaderOrientationMode.AUTO.code)),
        brightnessOverride = safeBrightness,
        ttsSpeed = prefs.getFloat(KEY_TTS_SPEED, 1.0f).coerceIn(0.6f, 2.2f),
        ttsPitch = prefs.getFloat(KEY_TTS_PITCH, 1.0f).coerceIn(0.7f, 1.4f),
        ttsVoiceName = prefs.getString(KEY_TTS_VOICE_NAME, "").orEmpty(),
        ttsAutoAdvancePages = prefs.getBoolean(KEY_TTS_AUTO_ADVANCE, true),
        ttsBackgroundEnabled = prefs.getBoolean(KEY_TTS_BG_ENABLED, true),
        autoScrollSpeedDpPerSec =
          BookReaderSettings.sanitizeAutoScrollSpeed(
            prefs.getFloat(KEY_AUTO_SCROLL_SPEED, BookReaderSettings.DEFAULT_AUTO_SCROLL_SPEED_DP),
          ),
      )
    }

  fun saveSettings(settings: BookReaderSettings) {
    val safeBrightness = if (settings.brightnessOverride < 0f) -1f else settings.brightnessOverride.coerceIn(0.05f, 1f)
    synchronized(storeLock) {
      prefs.edit()
        .putInt(KEY_THEME, settings.theme.code)
        .putBoolean(KEY_FOLLOW_APP_THEME, settings.followAppTheme)
        .putBoolean(KEY_INVERT_PDF_NIGHT, settings.invertPdfInNightMode)
        .putInt(KEY_PAGE_MODE, settings.pageMode.code)
        .putBoolean(KEY_MANGA_DEFAULT_RTL, settings.mangaDefaultRtl)
        .putBoolean(KEY_AUTO_CROP, settings.autoCropMargins)
        .putBoolean(KEY_FIT_PAGE_WIDTH, settings.fitPageWidth)
        .putBoolean(KEY_LOCK_ZOOM, settings.lockZoomAcrossPages)
        .putInt(KEY_FONT_SIZE_SP, settings.fontSizeSp.coerceIn(12, 32))
        .putFloat(KEY_LINE_HEIGHT, settings.lineHeightMultiplier.coerceIn(1.15f, 2.1f))
        .putInt(KEY_MARGIN_DP, settings.horizontalMarginDp.coerceIn(6, 40))
        .putInt(KEY_FONT_FAMILY, settings.fontFamily.code)
        .putBoolean(KEY_BOLD_TEXT, settings.boldText)
        .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
        .putBoolean(KEY_VOLUME_KEYS_FLIP, settings.volumeKeysFlip)
        .putInt(KEY_ORIENTATION, settings.orientationMode.code)
        .putFloat(KEY_BRIGHTNESS, safeBrightness)
        .putFloat(KEY_TTS_SPEED, settings.ttsSpeed.coerceIn(0.6f, 2.2f))
        .putFloat(KEY_TTS_PITCH, settings.ttsPitch.coerceIn(0.7f, 1.4f))
        .putString(KEY_TTS_VOICE_NAME, settings.ttsVoiceName)
        .putBoolean(KEY_TTS_AUTO_ADVANCE, settings.ttsAutoAdvancePages)
        .putBoolean(KEY_TTS_BG_ENABLED, settings.ttsBackgroundEnabled)
        .putFloat(KEY_AUTO_SCROLL_SPEED, BookReaderSettings.sanitizeAutoScrollSpeed(settings.autoScrollSpeedDpPerSec))
        .apply()
    }
    bumpRevision()
  }

  fun hasSavedPageModeForBook(isFixedLayout: Boolean): Boolean =
    synchronized(storeLock) {
      val prefix = if (isFixedLayout) MANGA_PRESET_PREFIX else TEXT_PRESET_PREFIX
      prefs.contains("${prefix}page_mode")
    }

  fun loadSettingsForBook(isFixedLayout: Boolean): BookReaderSettings =
    synchronized(storeLock) {
      val base = loadSettings()
      val prefix = if (isFixedLayout) MANGA_PRESET_PREFIX else TEXT_PRESET_PREFIX
      val theme =
        if (prefs.contains("${prefix}theme")) {
          ReadingTheme.fromCode(prefs.getInt("${prefix}theme", base.theme.code))
        } else {
          base.theme
        }
      val followAppTheme =
        if (prefs.contains("${prefix}follow_app_theme")) {
          prefs.getBoolean("${prefix}follow_app_theme", base.followAppTheme)
        } else {
          base.followAppTheme
        }
      val brightness =
        if (prefs.contains("${prefix}brightness")) {
          val raw = prefs.getFloat("${prefix}brightness", base.brightnessOverride)
          if (raw < 0f) -1f else raw.coerceIn(0.05f, 1f)
        } else {
          base.brightnessOverride
        }
      val pageMode =
        if (prefs.contains("${prefix}page_mode")) {
          ReaderPageMode.fromCode(prefs.getInt("${prefix}page_mode", base.pageMode.code))
        } else {
          base.pageMode
        }
      base.copy(
        theme = theme,
        followAppTheme = followAppTheme,
        brightnessOverride = brightness,
        pageMode = pageMode,
      )
    }

  fun saveSettingsForBook(settings: BookReaderSettings, isFixedLayout: Boolean) {
    val safeBrightness = if (settings.brightnessOverride < 0f) -1f else settings.brightnessOverride.coerceIn(0.05f, 1f)
    val prefix = if (isFixedLayout) MANGA_PRESET_PREFIX else TEXT_PRESET_PREFIX
    saveSettings(settings)
    synchronized(storeLock) {
      prefs.edit()
        .putInt("${prefix}theme", settings.theme.code)
        .putBoolean("${prefix}follow_app_theme", settings.followAppTheme)
        .putFloat("${prefix}brightness", safeBrightness)
        .putInt("${prefix}page_mode", settings.pageMode.code)
        .apply()
    }
    bumpRevision()
  }

  fun exportBackupSettings(): com.example.videodownloader.data.BackupBookReaderSettings {
    val s = loadSettings()
    return com.example.videodownloader.data.BackupBookReaderSettings(
      fitPageWidth = s.fitPageWidth,
      lockZoomAcrossPages = s.lockZoomAcrossPages,
      autoScrollSpeedDpPerSec = s.autoScrollSpeedDpPerSec,
      ttsSpeed = s.ttsSpeed,
      ttsPitch = s.ttsPitch,
      ttsVoiceName = s.ttsVoiceName,
      ttsAutoAdvancePages = s.ttsAutoAdvancePages,
      ttsBackgroundEnabled = s.ttsBackgroundEnabled,
    )
  }

  fun restoreBackupSettings(backup: com.example.videodownloader.data.BackupBookReaderSettings) {
    val current = loadSettings()
    saveSettings(
      current.copy(
        fitPageWidth = backup.fitPageWidth,
        lockZoomAcrossPages = backup.lockZoomAcrossPages,
        autoScrollSpeedDpPerSec = BookReaderSettings.sanitizeAutoScrollSpeed(backup.autoScrollSpeedDpPerSec),
        ttsSpeed = backup.ttsSpeed.coerceIn(0.6f, 2.2f),
        ttsPitch = backup.ttsPitch.coerceIn(0.7f, 1.4f),
        ttsVoiceName = backup.ttsVoiceName,
        ttsAutoAdvancePages = backup.ttsAutoAdvancePages,
        ttsBackgroundEnabled = backup.ttsBackgroundEnabled,
      ),
    )
  }

  fun loadAllProgress(): Map<String, BookReadingProgress> =
    synchronized(storeLock) {
      val raw = prefs.getString(KEY_PROGRESS_DATA, null) ?: return@synchronized emptyMap()
      decodeProgressMap(raw)
    }

  fun loadProgress(key: String): BookReadingProgress? = loadAllProgress()[key]

  /**
   * Saves reading position. Avoids clobbering an explicit [ReadingStatus.TO_READ] or
   * [ReadingStatus.READ] status when a book is merely opened without advancing a page.
   */
  fun savePageProgress(
    key: String,
    fileName: String,
    contentUri: String,
    pageIndex: Int,
    totalPages: Int,
    userNavigated: Boolean = true,
  ) {
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key]
      val safeTotal = totalPages.coerceAtLeast(0)
      val safePage = if (safeTotal > 0) pageIndex.coerceIn(0, safeTotal - 1) else pageIndex.coerceAtLeast(0)
      val prevStatus = prev?.status ?: ReadingStatus.NONE
      val reachedEnd = safeTotal > 1 && safePage >= safeTotal - 1
      val nextStatus =
        when {
          !userNavigated -> prevStatus
          reachedEnd -> ReadingStatus.READ
          prevStatus == ReadingStatus.NONE -> ReadingStatus.READING
          prevStatus == ReadingStatus.TO_READ && safePage > 0 -> ReadingStatus.READING
          else -> prevStatus
        }
      map[key] =
        (prev ?: BookReadingProgress(key = key)).copy(
          fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
          contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
          lastPage = safePage,
          totalPages = if (safeTotal > 0) safeTotal else prev?.totalPages ?: 0,
          lastReadAtMs = System.currentTimeMillis(),
          status = nextStatus,
        )
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
  }

  fun removeProgress(key: String) {
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      if (map.remove(key) != null) {
        persistProgressMapUnlocked(map)
        bumpRevision()
      }
    }
  }

  fun setStatus(
    key: String,
    fileName: String,
    contentUri: String,
    status: ReadingStatus,
  ) {
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key]
      map[key] =
        (prev ?: BookReadingProgress(key = key)).copy(
          fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
          contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
          status = status,
        )
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
  }

  fun toggleFavorite(
    key: String,
    fileName: String,
    contentUri: String,
  ): Boolean {
    val nextFav: Boolean
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key]
      nextFav = !(prev?.isFavorite ?: false)
      map[key] =
        (prev ?: BookReadingProgress(key = key)).copy(
          fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
          contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
          isFavorite = nextFav,
        )
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
    return nextFav
  }

  fun setCollection(
    key: String,
    fileName: String,
    contentUri: String,
    collection: String,
  ) {
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key]
      map[key] =
        (prev ?: BookReadingProgress(key = key)).copy(
          fileName = fileName.ifBlank { prev?.fileName.orEmpty() },
          contentUri = contentUri.ifBlank { prev?.contentUri.orEmpty() },
          collection = collection.trim(),
        )
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
  }

  fun addBookmark(
    key: String,
    fileName: String,
    contentUri: String,
    pageIndex: Int,
    chapterTitle: String,
    note: String,
  ): BookBookmark {
    val bm =
      BookBookmark(
        id = UUID.randomUUID().toString(),
        pageIndex = pageIndex.coerceAtLeast(0),
        chapterTitle = chapterTitle.trim(),
        note = note.trim(),
        createdAtMs = System.currentTimeMillis(),
      )
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key] ?: BookReadingProgress(key = key, fileName = fileName, contentUri = contentUri)
      val nextList = (prev.bookmarks + bm).sortedBy { it.pageIndex }
      map[key] =
        prev.copy(
          fileName = fileName.ifBlank { prev.fileName },
          contentUri = contentUri.ifBlank { prev.contentUri },
          bookmarks = nextList,
        )
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
    return bm
  }

  fun removeBookmark(key: String, bookmarkId: String) {
    synchronized(storeLock) {
      val map = loadAllProgressUnlocked().toMutableMap()
      val prev = map[key] ?: return
      map[key] = prev.copy(bookmarks = prev.bookmarks.filterNot { it.id == bookmarkId })
      persistProgressMapUnlocked(map)
    }
    bumpRevision()
  }

  fun loadAllGlobalBookmarks(): List<GlobalBookBookmark> =
    loadAllProgress().values
      .flatMap { prog ->
        val friendlyTitle =
          prog.fileName.substringBeforeLast('.').ifBlank {
            prog.contentUri.substringAfterLast('/').substringBefore('?').ifBlank { "Book" }
          }
        prog.bookmarks.map { bm ->
          GlobalBookBookmark(
            bookKey = prog.key,
            bookTitle = friendlyTitle,
            contentUri = prog.contentUri,
            bookmark = bm,
          )
        }
      }
      .sortedByDescending { it.bookmark.createdAtMs }

  fun loadImportedLocalBooks(): List<ImportedLocalBook> =
    synchronized(storeLock) { loadImportedLocalBooksUnlocked() }

  fun addImportedLocalBook(book: ImportedLocalBook) {
    synchronized(storeLock) {
      val existing = loadImportedLocalBooksUnlocked().filterNot { it.uri == book.uri }
      val next = (listOf(book) + existing).take(MAX_IMPORTED_BOOKS)
      persistImportedLocalBooksUnlocked(next)
    }
    bumpRevision()
  }

  fun removeImportedLocalBook(uri: String, removeAssociatedProgress: Boolean = true) {
    synchronized(storeLock) {
      val next = loadImportedLocalBooksUnlocked().filterNot { it.uri == uri }
      persistImportedLocalBooksUnlocked(next)
      if (removeAssociatedProgress) {
        val map = loadAllProgressUnlocked().toMutableMap()
        if (map.remove("uri:${uri.trim()}") != null) {
          persistProgressMapUnlocked(map)
        }
      }
    }
    bumpRevision()
  }

  private fun loadAllProgressUnlocked(): Map<String, BookReadingProgress> {
    val raw = prefs.getString(KEY_PROGRESS_DATA, null) ?: return emptyMap()
    return decodeProgressMap(raw)
  }

  private fun persistProgressMapUnlocked(map: Map<String, BookReadingProgress>) {
    prefs.edit().putString(KEY_PROGRESS_DATA, encodeProgressMap(map)).apply()
  }

  private fun loadImportedLocalBooksUnlocked(): List<ImportedLocalBook> {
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

  private fun persistImportedLocalBooksUnlocked(list: List<ImportedLocalBook>) {
    val arr = JSONArray()
    list.forEach { entry ->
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
  }

  fun loadTranslatorSourceLang(): String =
    synchronized(storeLock) { prefs.getString(KEY_TRANSLATOR_SOURCE, "auto").orEmpty().ifBlank { "auto" } }

  fun loadTranslatorTargetLang(): String =
    synchronized(storeLock) { prefs.getString(KEY_TRANSLATOR_TARGET, "ru").orEmpty().ifBlank { "ru" } }

  fun saveTranslatorLanguages(source: String, target: String) {
    synchronized(storeLock) {
      prefs.edit()
        .putString(KEY_TRANSLATOR_SOURCE, source.trim().lowercase().ifBlank { "auto" })
        .putString(KEY_TRANSLATOR_TARGET, target.trim().lowercase().ifBlank { "ru" })
        .apply()
    }
  }

  fun loadTranslatorOfflineMode(): Boolean =
    synchronized(storeLock) { prefs.getBoolean(KEY_TRANSLATOR_OFFLINE, true) }

  fun saveTranslatorOfflineMode(offline: Boolean) {
    synchronized(storeLock) {
      prefs.edit().putBoolean(KEY_TRANSLATOR_OFFLINE, offline).apply()
    }
  }

  fun loadOcrScript(): OcrScript =
    synchronized(storeLock) { OcrScript.fromCode(prefs.getInt(KEY_OCR_SCRIPT, OcrScript.JAPANESE.code)) }

  fun saveOcrScript(script: OcrScript) {
    synchronized(storeLock) {
      prefs.edit().putInt(KEY_OCR_SCRIPT, script.code).apply()
    }
  }

  companion object {
    private val storeLock = Any()
    private val sharedRevision = MutableStateFlow(0L)
    private const val MAX_IMPORTED_BOOKS = 200
    private const val PREFS_NAME = "book_reader_prefs"
    private const val KEY_THEME = "theme"
    private const val KEY_FOLLOW_APP_THEME = "follow_app_theme"
    private const val KEY_INVERT_PDF_NIGHT = "invert_pdf_night_v2"
    private const val KEY_PAGE_MODE = "page_mode"
    private const val KEY_MANGA_DEFAULT_RTL = "manga_default_rtl"
    private const val KEY_AUTO_CROP = "auto_crop"
    private const val KEY_FIT_PAGE_WIDTH = "fit_page_width"
    private const val KEY_LOCK_ZOOM = "lock_zoom_across_pages"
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
    private const val KEY_TTS_PITCH = "tts_pitch"
    private const val KEY_TTS_VOICE_NAME = "tts_voice_name"
    private const val KEY_TTS_AUTO_ADVANCE = "tts_auto_advance_pages"
    private const val KEY_TTS_BG_ENABLED = "tts_background_enabled"
    private const val KEY_AUTO_SCROLL_SPEED = "auto_scroll_speed_dp"
    private const val KEY_TRANSLATOR_SOURCE = "translator_source_lang"
    private const val KEY_TRANSLATOR_TARGET = "translator_target_lang"
    private const val KEY_TRANSLATOR_OFFLINE = "translator_offline_mode"
    private const val KEY_OCR_SCRIPT = "translator_ocr_script_code"
    private const val KEY_PROGRESS_DATA = "progress_map_v2"
    private const val KEY_IMPORTED_LOCAL = "imported_local_books_json"
    private const val MANGA_PRESET_PREFIX = "preset_manga_"
    private const val TEXT_PRESET_PREFIX = "preset_text_"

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

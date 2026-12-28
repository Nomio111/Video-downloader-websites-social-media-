package com.example.videodownloader.ui.books

import com.example.videodownloader.data.DownloadedItem
import java.util.Locale

enum class BookReaderFormat(val badge: String) {
  PDF("PDF"),
  CBZ("CBZ"),
  EPUB("EPUB"),
  FB2("FB2"),
  TXT("TXT"),
  UNSUPPORTED("FILE");

  val isFixedLayout: Boolean
    get() = this == PDF || this == CBZ

  val isReflowableText: Boolean
    get() = this == EPUB || this == FB2 || this == TXT

  val isSupported: Boolean
    get() = this != UNSUPPORTED

  companion object {
    fun detect(fileName: String, mimeType: String): BookReaderFormat {
      val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
      val mime = mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
      return when {
        ext == "pdf" || mime == "application/pdf" -> PDF
        ext == "cbz" || mime.contains("comicbook+zip") || mime == "application/x-cbz" -> CBZ
        ext == "epub" || mime == "application/epub+zip" -> EPUB
        ext == "fb2" || mime.contains("fictionbook") -> FB2
        ext == "txt" || mime == "text/plain" -> TXT
        else -> UNSUPPORTED
      }
    }

    fun isReadableItem(item: DownloadedItem): Boolean =
      detect(item.fileName, item.mimeType).isSupported

    fun isBookLikeItem(item: DownloadedItem): Boolean {
      val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
      val mime = item.mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
      return detect(item.fileName, item.mimeType).isSupported ||
        ext in setOf("mobi", "azw", "azw3", "djvu", "cbr", "rtf", "doc", "docx") ||
        mime.contains("mobipocket") ||
        mime.contains("comicbook") ||
        mime.contains("djvu")
    }
  }
}

enum class ReadingStatus(val code: Int) {
  NONE(0),
  READING(1),
  TO_READ(2),
  READ(3);

  companion object {
    fun fromCode(code: Int): ReadingStatus = entries.firstOrNull { it.code == code } ?: NONE
  }
}

enum class ReadingTheme(val code: Int) {
  DAY(0),
  SEPIA(1),
  TWILIGHT(2),
  NIGHT(3);

  companion object {
    fun fromCode(code: Int): ReadingTheme = entries.firstOrNull { it.code == code } ?: DAY
  }
}

enum class ReaderPageMode(val code: Int) {
  PAGED_LTR(0),
  PAGED_RTL(1),
  VERTICAL_SCROLL(2);

  companion object {
    fun fromCode(code: Int): ReaderPageMode = entries.firstOrNull { it.code == code } ?: PAGED_LTR
  }
}

enum class ReaderFontFamily(val code: Int) {
  DEFAULT(0),
  SERIF(1),
  SANS(2),
  MONO(3);

  companion object {
    fun fromCode(code: Int): ReaderFontFamily = entries.firstOrNull { it.code == code } ?: DEFAULT
  }
}

enum class ReaderOrientationMode(val code: Int) {
  AUTO(0),
  PORTRAIT(1),
  LANDSCAPE(2);

  companion object {
    fun fromCode(code: Int): ReaderOrientationMode = entries.firstOrNull { it.code == code } ?: AUTO
  }
}

data class BookReaderSettings(
  val theme: ReadingTheme = ReadingTheme.DAY,
  val followAppTheme: Boolean = true,
  val invertPdfInNightMode: Boolean = false,
  val pageMode: ReaderPageMode = ReaderPageMode.PAGED_LTR,
  val mangaDefaultRtl: Boolean = true,
  val autoCropMargins: Boolean = false,
  val fitPageWidth: Boolean = false,
  val lockZoomAcrossPages: Boolean = false,
  val fontSizeSp: Int = 18,
  val lineHeightMultiplier: Float = 1.45f,
  val horizontalMarginDp: Int = 18,
  val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
  val boldText: Boolean = false,
  val keepScreenOn: Boolean = true,
  val volumeKeysFlip: Boolean = true,
  val orientationMode: ReaderOrientationMode = ReaderOrientationMode.AUTO,
  val brightnessOverride: Float = -1f,
  val ttsSpeed: Float = 1.0f,
  val ttsPitch: Float = 1.0f,
  val ttsVoiceName: String = "",
  val ttsAutoAdvancePages: Boolean = true,
  val ttsBackgroundEnabled: Boolean = true,
  val autoScrollSpeedDpPerSec: Float = DEFAULT_AUTO_SCROLL_SPEED_DP,
) {
  /** Resolves the active reader theme, following the main app's Light/Dark setting when enabled. */
  fun resolveEffectiveTheme(isAppDarkTheme: Boolean): ReadingTheme =
    if (followAppTheme) {
      if (isAppDarkTheme) ReadingTheme.NIGHT else ReadingTheme.DAY
    } else {
      theme
    }

  /**
   * True only when page bitmap colors should actually be inverted in Night mode.
   * Never inverts manga/comic artwork — whether stored as CBZ OR PDF — so colors stay faithful.
   */
  fun shouldInvertPageColors(
    effectiveTheme: ReadingTheme,
    format: BookReaderFormat,
    isManga: Boolean = false,
  ): Boolean =
    !isManga &&
      effectiveTheme == ReadingTheme.NIGHT &&
      format == BookReaderFormat.PDF &&
      invertPdfInNightMode

  fun shouldResetZoomOnPageChange(): Boolean = !lockZoomAcrossPages

  companion object {
    const val MIN_AUTO_SCROLL_SPEED_DP = 15f
    const val MAX_AUTO_SCROLL_SPEED_DP = 180f
    const val DEFAULT_AUTO_SCROLL_SPEED_DP = 48f

    fun sanitizeAutoScrollSpeed(raw: Float): Float =
      if (raw.isFinite()) raw.coerceIn(MIN_AUTO_SCROLL_SPEED_DP, MAX_AUTO_SCROLL_SPEED_DP) else DEFAULT_AUTO_SCROLL_SPEED_DP
  }
}

data class FloatRect(val left: Float, val top: Float, val width: Float, val height: Float)
data class IntRect(val left: Int, val top: Int, val width: Int, val height: Int)

/** Pure Kotlin coordinate math for fit-width scaling and the circular magnifying loupe. */
object BookZoomHelper {
  const val LOUPE_MAGNIFICATION = 2.4f

  fun computeImageDrawRect(
    containerW: Float,
    containerH: Float,
    bitmapW: Int,
    bitmapH: Int,
    fillWidth: Boolean,
  ): FloatRect {
    if (containerW <= 0f || containerH <= 0f || bitmapW <= 0 || bitmapH <= 0) {
      return FloatRect(0f, 0f, containerW.coerceAtLeast(0f), containerH.coerceAtLeast(0f))
    }
    val bmpAspect = bitmapW.toFloat() / bitmapH.toFloat()
    return if (fillWidth) {
      val drawW = containerW
      val drawH = drawW / bmpAspect
      val top = if (drawH < containerH) (containerH - drawH) / 2f else 0f
      FloatRect(0f, top, drawW, drawH)
    } else {
      val containerAspect = containerW / containerH
      if (containerAspect > bmpAspect) {
        val drawH = containerH
        val drawW = drawH * bmpAspect
        FloatRect((containerW - drawW) / 2f, 0f, drawW, drawH)
      } else {
        val drawW = containerW
        val drawH = drawW / bmpAspect
        FloatRect(0f, (containerH - drawH) / 2f, drawW, drawH)
      }
    }
  }

  /** Computes the pixel source rectangle inside [bitmapW]x[bitmapH] centered under `(touchX, touchY)`. */
  fun computeLoupeSourceRect(
    touchX: Float,
    touchY: Float,
    loupeDiameterPx: Float,
    drawRect: FloatRect,
    bitmapW: Int,
    bitmapH: Int,
    magnification: Float = LOUPE_MAGNIFICATION,
  ): IntRect? {
    if (drawRect.width <= 0f || drawRect.height <= 0f || bitmapW <= 0 || bitmapH <= 0) return null
    val scaleX = bitmapW.toFloat() / drawRect.width
    val scaleY = bitmapH.toFloat() / drawRect.height
    val centerBmpX = ((touchX - drawRect.left) * scaleX).coerceIn(0f, bitmapW.toFloat())
    val centerBmpY = ((touchY - drawRect.top) * scaleY).coerceIn(0f, bitmapH.toFloat())
    val safeMag = magnification.coerceAtLeast(1.1f)
    val srcW = ((loupeDiameterPx / safeMag) * scaleX).toInt().coerceIn(1, bitmapW)
    val srcH = ((loupeDiameterPx / safeMag) * scaleY).toInt().coerceIn(1, bitmapH)
    val left = (centerBmpX - srcW / 2f).toInt().coerceIn(0, (bitmapW - srcW).coerceAtLeast(0))
    val top = (centerBmpY - srcH / 2f).toInt().coerceIn(0, (bitmapH - srcH).coerceAtLeast(0))
    return IntRect(left, top, srcW, srcH)
  }
}

data class BookBookmark(
  val id: String,
  val pageIndex: Int,
  val chapterTitle: String = "",
  val note: String = "",
  val createdAtMs: Long = 0L,
)

data class BookReadingProgress(
  val key: String,
  val fileName: String = "",
  val contentUri: String = "",
  val lastPage: Int = 0,
  val totalPages: Int = 0,
  val lastReadAtMs: Long = 0L,
  val status: ReadingStatus = ReadingStatus.NONE,
  val isFavorite: Boolean = false,
  val collection: String = "",
  val bookmarks: List<BookBookmark> = emptyList(),
) {
  val progressFraction: Float
    get() =
      if (totalPages <= 0) {
        0f
      } else {
        ((lastPage + 1).toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
      }

  val progressPercent: Int
    get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class BookTocEntry(
  val title: String,
  val pageIndex: Int,
)

data class TextBookPage(
  val chapterTitle: String,
  val text: String,
)

data class ParsedTextBook(
  val title: String,
  val author: String = "",
  val pages: List<TextBookPage>,
  val toc: List<BookTocEntry>,
)

data class GlobalBookBookmark(
  val bookKey: String,
  val bookTitle: String,
  val contentUri: String,
  val bookmark: BookBookmark,
)

enum class BookShelfFilter {
  ALL,
  READING,
  TO_READ,
  READ,
  FAVORITES,
  MANGA,
}

enum class BookShelfSortOrder {
  RECENT,
  TITLE,
  FORMAT,
  PROGRESS,
}

/** Natural alphanumeric comparator so manga pages sort as 1, 2, 10 instead of 1, 10, 2. */
object NaturalOrderComparator : Comparator<String> {
  override fun compare(a: String, b: String): Int {
    var i = 0
    var j = 0
    val lenA = a.length
    val lenB = b.length
    while (i < lenA && j < lenB) {
      val ca = a[i]
      val cb = b[j]
      if (ca.isDigit() && cb.isDigit()) {
        val startA = i
        val startB = j
        while (i < lenA && a[i].isDigit()) i++
        while (j < lenB && b[j].isDigit()) j++
        val numA = a.substring(startA, i).trimStart('0').ifEmpty { "0" }
        val numB = b.substring(startB, j).trimStart('0').ifEmpty { "0" }
        if (numA.length != numB.length) return numA.length.compareTo(numB.length)
        val cmp = numA.compareTo(numB)
        if (cmp != 0) return cmp
        val rawCmp = (i - startA).compareTo(j - startB)
        if (rawCmp != 0) return rawCmp
      } else {
        val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
        if (cmp != 0) return cmp
        i++
        j++
      }
    }
    return lenA.compareTo(lenB)
  }
}

object BookShelfHelper {
  fun buildBookKey(id: String, contentUri: String, fileName: String): String {
    val cleanUri = contentUri.trim()
    if (cleanUri.isNotEmpty()) return "uri:$cleanUri"
    val cleanId = id.trim()
    if (cleanId.isNotEmpty()) return "id:$cleanId"
    return "name:${fileName.trim().lowercase(Locale.ROOT)}"
  }

  fun isMangaItem(item: DownloadedItem): Boolean {
    val fmt = BookReaderFormat.detect(item.fileName, item.mimeType)
    if (fmt == BookReaderFormat.CBZ) return true
    val hay = "${item.fileName} ${item.savedLocation}".lowercase(Locale.ROOT)
    return hay.contains("manga") || hay.contains("манга") || hay.contains("комикс") || hay.contains("comic")
  }

  fun effectiveInitialPageMode(
    settings: BookReaderSettings,
    item: DownloadedItem,
  ): ReaderPageMode =
    if (isMangaItem(item) && settings.mangaDefaultRtl && settings.pageMode == ReaderPageMode.PAGED_LTR) {
      ReaderPageMode.PAGED_RTL
    } else {
      settings.pageMode
    }

  fun filterAndSort(
    items: List<DownloadedItem>,
    progressMap: Map<String, BookReadingProgress>,
    filter: BookShelfFilter,
    collectionFilter: String?,
    searchQuery: String,
    sortOrder: BookShelfSortOrder,
  ): List<DownloadedItem> {
    val q = searchQuery.trim()
    val coll = collectionFilter?.trim()?.takeIf { it.isNotEmpty() }

    val filtered =
      items.filter { item ->
        val key = buildBookKey(item.id, item.contentUri, item.fileName)
        val prog = progressMap[key]
        if (coll != null && !prog?.collection.equals(coll, ignoreCase = true)) {
          return@filter false
        }
        if (
          q.isNotEmpty() &&
          !item.fileName.contains(q, ignoreCase = true) &&
          !(prog?.collection.orEmpty().contains(q, ignoreCase = true))
        ) {
          return@filter false
        }
        when (filter) {
          BookShelfFilter.ALL -> true
          BookShelfFilter.READING -> prog?.status == ReadingStatus.READING
          BookShelfFilter.TO_READ -> prog?.status == ReadingStatus.TO_READ
          BookShelfFilter.READ -> prog?.status == ReadingStatus.READ
          BookShelfFilter.FAVORITES -> prog?.isFavorite == true
          BookShelfFilter.MANGA -> isMangaItem(item)
        }
      }

    return when (sortOrder) {
      BookShelfSortOrder.RECENT ->
        filtered.sortedWith(
          compareByDescending<DownloadedItem> { item ->
            val key = buildBookKey(item.id, item.contentUri, item.fileName)
            maxOf(progressMap[key]?.lastReadAtMs ?: 0L, item.dateAddedMs)
          }.thenBy { it.fileName.lowercase(Locale.ROOT) },
        )
      BookShelfSortOrder.TITLE -> filtered.sortedBy { it.fileName.lowercase(Locale.ROOT) }
      BookShelfSortOrder.FORMAT ->
        filtered.sortedWith(
          compareBy<DownloadedItem> { BookReaderFormat.detect(it.fileName, it.mimeType).badge }
            .thenBy { it.fileName.lowercase(Locale.ROOT) },
        )
      BookShelfSortOrder.PROGRESS ->
        filtered.sortedWith(
          compareByDescending<DownloadedItem> { item ->
            val key = buildBookKey(item.id, item.contentUri, item.fileName)
            progressMap[key]?.progressFraction ?: 0f
          }.thenBy { it.fileName.lowercase(Locale.ROOT) },
        )
    }
  }

  fun availableCollections(progressMap: Map<String, BookReadingProgress>): List<String> =
    progressMap.values
      .map { it.collection.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .sortedWith(String.CASE_INSENSITIVE_ORDER)

  fun nextCropBounds(
    samplePixels: IntArray,
    width: Int,
    height: Int,
    whiteThreshold: Int = 242,
    paddingFraction: Float = 0.015f,
  ): IntArray? {
    if (width <= 8 || height <= 8 || samplePixels.size < width * height) return null
    var minX = width
    var minY = height
    var maxX = -1
    var maxY = -1
    for (y in 0 until height) {
      val rowOffset = y * width
      for (x in 0 until width) {
        val color = samplePixels[rowOffset + x]
        val a = (color ushr 24) and 0xFF
        if (a < 16) continue
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        if (r < whiteThreshold || g < whiteThreshold || b < whiteThreshold) {
          if (x < minX) minX = x
          if (x > maxX) maxX = x
          if (y < minY) minY = y
          if (y > maxY) maxY = y
        }
      }
    }
    if (maxX <= minX || maxY <= minY) return null
    val padX = (width * paddingFraction).toInt()
    val padY = (height * paddingFraction).toInt()
    val left = (minX - padX).coerceAtLeast(0)
    val top = (minY - padY).coerceAtLeast(0)
    val right = (maxX + padX).coerceAtMost(width - 1)
    val bottom = (maxY + padY).coerceAtMost(height - 1)
    // Skip cropping when margins are negligible (< 3% on both axes) or content would be overly tiny.
    val cropW = right - left + 1
    val cropH = bottom - top + 1
    if (cropW < width / 4 || cropH < height / 4) return null
    if (cropW >= (width * 0.96f).toInt() && cropH >= (height * 0.96f).toInt()) return null
    return intArrayOf(left, top, right + 1, bottom + 1)
  }
}

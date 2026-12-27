package com.example.videodownloader.ui.books

import com.example.videodownloader.data.DownloadedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookReaderTest {

  @Test
  fun formatDetection_recognizesSupportedAndUnsupportedFormats() {
    assertEquals(BookReaderFormat.PDF, BookReaderFormat.detect("book.pdf", ""))
    assertEquals(BookReaderFormat.PDF, BookReaderFormat.detect("doc", "application/pdf"))
    assertEquals(BookReaderFormat.CBZ, BookReaderFormat.detect("chapter_01.cbz", ""))
    assertEquals(BookReaderFormat.CBZ, BookReaderFormat.detect("vol1", "application/vnd.comicbook+zip"))
    assertEquals(BookReaderFormat.EPUB, BookReaderFormat.detect("novel.epub", ""))
    assertEquals(BookReaderFormat.FB2, BookReaderFormat.detect("story.fb2", ""))
    assertEquals(BookReaderFormat.TXT, BookReaderFormat.detect("notes.txt", "text/plain"))
    assertEquals(BookReaderFormat.UNSUPPORTED, BookReaderFormat.detect("archive.cbr", ""))
    assertTrue(BookReaderFormat.CBZ.isFixedLayout)
    assertTrue(BookReaderFormat.EPUB.isReflowableText)
    assertFalse(BookReaderFormat.UNSUPPORTED.isSupported)
  }

  @Test
  fun naturalOrderComparator_sortsMangaPagesNumerically() {
    val pages = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg", "page_003.jpg", "ch1/p20.png", "ch1/p3.png")
    val sorted = pages.sortedWith(NaturalOrderComparator)
    assertEquals(
      listOf("ch1/p3.png", "ch1/p20.png", "page_1.jpg", "page_2.jpg", "page_003.jpg", "page_10.jpg"),
      sorted,
    )
  }

  @Test
  fun shelfHelper_mangaDefaultsToRtlAndFiltersByStatusAndCollection() {
    val manga =
      DownloadedItem(id = "1", fileName = "Naruto Ch 1.cbz", contentUri = "content://1", mimeType = "application/vnd.comicbook+zip", sizeBytes = 1024L)
    val novel =
      DownloadedItem(id = "2", fileName = "Dune.epub", contentUri = "content://2", mimeType = "application/epub+zip", sizeBytes = 2048L)
    val pdf =
      DownloadedItem(id = "3", fileName = "Manual.pdf", contentUri = "content://3", mimeType = "application/pdf", sizeBytes = 4096L)

    val settings = BookReaderSettings(pageMode = ReaderPageMode.PAGED_LTR, mangaDefaultRtl = true)
    assertEquals(ReaderPageMode.PAGED_RTL, BookShelfHelper.effectiveInitialPageMode(settings, manga))
    assertEquals(ReaderPageMode.PAGED_LTR, BookShelfHelper.effectiveInitialPageMode(settings, novel))

    val progress =
      mapOf(
        BookShelfHelper.buildBookKey(manga.id, manga.contentUri, manga.fileName) to
          BookReadingProgress(
            key = "uri:content://1",
            lastPage = 10,
            totalPages = 20,
            status = ReadingStatus.READING,
            isFavorite = true,
            collection = "Manga",
          ),
        BookShelfHelper.buildBookKey(novel.id, novel.contentUri, novel.fileName) to
          BookReadingProgress(
            key = "uri:content://2",
            lastPage = 99,
            totalPages = 100,
            status = ReadingStatus.READ,
            collection = "Sci-Fi",
          ),
      )

    assertEquals(
      listOf("1"),
      BookShelfHelper.filterAndSort(listOf(manga, novel, pdf), progress, BookShelfFilter.MANGA, null, "", BookShelfSortOrder.TITLE).map { it.id },
    )
    assertEquals(
      listOf("1"),
      BookShelfHelper.filterAndSort(listOf(manga, novel, pdf), progress, BookShelfFilter.FAVORITES, null, "", BookShelfSortOrder.TITLE).map { it.id },
    )
    assertEquals(
      listOf("2"),
      BookShelfHelper.filterAndSort(listOf(manga, novel, pdf), progress, BookShelfFilter.READ, "Sci-Fi", "", BookShelfSortOrder.TITLE).map { it.id },
    )
    assertEquals(listOf("Manga", "Sci-Fi"), BookShelfHelper.availableCollections(progress))
    assertEquals(listOf("2", "1", "3"), BookShelfHelper.filterAndSort(listOf(manga, novel, pdf), progress, BookShelfFilter.ALL, null, "", BookShelfSortOrder.PROGRESS).map { it.id })
  }

  @Test
  fun textBookParser_parsesFb2AndTxtChaptersAndDecodesEntities() {
    val fb2 =
      """
      <?xml version="1.0" encoding="utf-8"?>
      <FictionBook>
        <description><title-info><book-title>Test Book</book-title><author><first-name>Ivan</first-name><last-name>Petrov</last-name></author></title-info></description>
        <body>
          <section><title><p>Chapter One</p></title><p>Hello &amp; welcome &laquo;world&raquo;!</p></section>
          <section><title><p>Chapter Two</p></title><p>Second paragraph content.</p></section>
        </body>
      </FictionBook>
      """.trimIndent()
    val parsedFb2 = TextBookParser.parseFb2Text(fb2, "fallback.fb2")
    assertNotNull(parsedFb2)
    assertEquals("Test Book", parsedFb2!!.title)
    assertEquals("Ivan Petrov", parsedFb2.author)
    assertEquals(2, parsedFb2.toc.size)
    assertTrue(parsedFb2.pages.first().text.contains("Hello & welcome «world»!"))

    val txt = "Пролог\nНачало истории.\n\nГлава 1\nОсновной текст главы."
    val parsedTxt = TextBookParser.parsePlainText(txt, "story.txt")
    assertNotNull(parsedTxt)
    assertEquals(listOf("Пролог", "Глава 1"), parsedTxt!!.toc.map { it.title })
  }

  @Test
  fun progressCodec_roundTripsProgressAndBookmarks() {
    val input =
      mapOf(
        "uri:content://book1" to
          BookReadingProgress(
            key = "uri:content://book1",
            fileName = "Book.pdf",
            contentUri = "content://book1",
            lastPage = 14,
            totalPages = 120,
            lastReadAtMs = 1_700_000_000_000L,
            status = ReadingStatus.READING,
            isFavorite = true,
            collection = "Favorites",
            bookmarks =
              listOf(
                BookBookmark(id = "b1", pageIndex = 7, chapterTitle = "Ch 2", note = "Great quote", createdAtMs = 123L),
              ),
          ),
      )
    val decoded = BookReaderStore.decodeProgressMap(BookReaderStore.encodeProgressMap(input))
    val item = decoded["uri:content://book1"]
    assertNotNull(item)
    assertEquals(14, item!!.lastPage)
    assertEquals(120, item.totalPages)
    assertEquals(ReadingStatus.READING, item.status)
    assertTrue(item.isFavorite)
    assertEquals("Favorites", item.collection)
    assertEquals(1, item.bookmarks.size)
    assertEquals("Great quote", item.bookmarks.single().note)
  }

  @Test
  fun autoCropBounds_trimsWideWhiteBordersAndIgnoresFullBleedPage() {
    val w = 40
    val h = 40
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    val bordered = IntArray(w * h) { white }
    for (y in 8..31) {
      for (x in 10..29) {
        bordered[y * w + x] = black
      }
    }
    val bounds = BookShelfHelper.nextCropBounds(bordered, w, h)
    assertNotNull(bounds)
    assertTrue(bounds!![0] in 8..10)
    assertTrue(bounds[1] in 6..8)
    assertTrue(bounds[2] in 30..32)
    assertTrue(bounds[3] in 32..34)

    val fullBleed = IntArray(w * h) { black }
    assertNull(BookShelfHelper.nextCropBounds(fullBleed, w, h))
  }

  @Test
  fun shortcutHelper_recognizesStandaloneReaderIntents() {
    assertTrue(BookReaderShortcutHelper.isReaderShortcutIntent(BookReaderShortcutHelper.ACTION_OPEN_BOOK_READER, null))
    assertTrue(BookReaderShortcutHelper.isReaderShortcutIntent(null, BookReaderShortcutHelper.READER_LAUNCHER_ALIAS_CLASS))
    assertTrue(BookReaderShortcutHelper.isReaderShortcutIntent(null, BookReaderShortcutHelper.READER_ACTIVITY_CLASS))
    assertFalse(BookReaderShortcutHelper.isReaderShortcutIntent("android.intent.action.MAIN", "com.example.videodownloader.MainActivity"))
  }

  @Test
  fun regression_auditFixesForParsersFiltersAndCrop() {
    // MIME parameters stripped
    assertEquals(BookReaderFormat.TXT, BookReaderFormat.detect("notes", "text/plain; charset=utf-8"))

    // Nested FB2 <section> preserves inner chapters cleanly
    val nestedFb2 =
      """
      <FictionBook><body>
        <section><title><p>Part 1</p></title>
          <section><title><p>Ch 1</p></title><p>First chapter body.</p></section>
          <section><title><p>Ch 2</p></title><p>Second chapter body.</p></section>
        </section>
      </body></FictionBook>
      """.trimIndent()
    val parsedNested = TextBookParser.parseFb2Text(nestedFb2, "nested.fb2")
    assertNotNull(parsedNested)
    assertEquals(listOf("Ch 1", "Ch 2"), parsedNested!!.toc.map { it.title })

    // stripHtmlAndDecode preserves <header>, handles self-closing <script/>, no double-decode of &amp;lt;
    val html = "<header><p>Keep me</p></header><script src=\"a.js\"/><p>&amp;lt;literal&amp;gt; &#x1F600;</p>"
    val stripped = TextBookParser.stripHtmlAndDecode(html)
    assertTrue(stripped.contains("Keep me"))
    assertTrue(stripped.contains("&lt;literal&gt;"))
    assertTrue(stripped.contains("😀"))

    // TXT parser does not split ordinary prose starting with "Том сказал" or "Part of"
    val prose = "Пролог\nТом сказал привет.\nPart of the team left.\n\nГлава 1\nНастоящая глава."
    val parsedProse = TextBookParser.parsePlainText(prose, "prose.txt")
    assertEquals(listOf("Пролог", "Глава 1"), parsedProse!!.toc.map { it.title })

    // Transparent margins are ignored (not treated as black content)
    val w = 40
    val h = 40
    val transparent = 0x00000000
    val black = 0xFF000000.toInt()
    val pixels = IntArray(w * h) { transparent }
    for (y in 10..29) for (x in 10..29) pixels[y * w + x] = black
    val crop = BookShelfHelper.nextCropBounds(pixels, w, h)
    assertNotNull(crop)
    assertTrue(crop!![0] in 8..10 && crop[2] in 30..32)

    // Reading filter respects explicit TO_READ even if lastPage > 0
    val item = DownloadedItem(id = "9", fileName = "Book.pdf", contentUri = "content://9", mimeType = "application/pdf", sizeBytes = 100L)
    val key = BookShelfHelper.buildBookKey(item.id, item.contentUri, item.fileName)
    val progress = mapOf(key to BookReadingProgress(key = key, lastPage = 5, totalPages = 50, status = ReadingStatus.TO_READ))
    assertTrue(BookShelfHelper.filterAndSort(listOf(item), progress, BookShelfFilter.READING, null, "", BookShelfSortOrder.TITLE).isEmpty())

    // Archive image filter rejects AppleDouble and __MACOSX entries
    assertFalse(CbzComicSource.isValidArchiveImagePath("__MACOSX/._page_01.jpg"))
    assertFalse(CbzComicSource.isValidArchiveImagePath("vol1\\._cover.jpg"))
    assertTrue(CbzComicSource.isValidArchiveImagePath("vol1\\page_01.webp"))
  }

  @Test
  fun readerTheme_followsAppThemeAndNeverInvertsMangaColors() {
    val defaultSettings = BookReaderSettings()
    assertTrue(defaultSettings.followAppTheme)
    assertFalse(defaultSettings.invertPdfInNightMode)
    assertEquals(ReadingTheme.NIGHT, defaultSettings.resolveEffectiveTheme(isAppDarkTheme = true))
    assertEquals(ReadingTheme.DAY, defaultSettings.resolveEffectiveTheme(isAppDarkTheme = false))

    val manualSepia = defaultSettings.copy(followAppTheme = false, theme = ReadingTheme.SEPIA)
    assertEquals(ReadingTheme.SEPIA, manualSepia.resolveEffectiveTheme(isAppDarkTheme = true))

    // Manga/comic artwork MUST NEVER be inverted in Night mode — whether CBZ or PDF.
    val invertEnabled = defaultSettings.copy(invertPdfInNightMode = true)
    assertFalse(invertEnabled.shouldInvertPageColors(ReadingTheme.NIGHT, BookReaderFormat.CBZ, isManga = true))
    assertFalse(invertEnabled.shouldInvertPageColors(ReadingTheme.NIGHT, BookReaderFormat.CBZ, isManga = false))
    assertFalse(invertEnabled.shouldInvertPageColors(ReadingTheme.NIGHT, BookReaderFormat.PDF, isManga = true))
    // Plain non-manga PDF only inverts when explicitly enabled.
    assertFalse(defaultSettings.shouldInvertPageColors(ReadingTheme.NIGHT, BookReaderFormat.PDF, isManga = false))
    assertTrue(invertEnabled.shouldInvertPageColors(ReadingTheme.NIGHT, BookReaderFormat.PDF, isManga = false))
    assertFalse(invertEnabled.shouldInvertPageColors(ReadingTheme.DAY, BookReaderFormat.PDF, isManga = false))
  }

  @Test
  fun zoomLockAndLoupeHelpers_computeAccurateBounds() {
    val defaultSettings = BookReaderSettings()
    assertFalse(defaultSettings.fitPageWidth)
    assertFalse(defaultSettings.lockZoomAcrossPages)
    assertTrue(defaultSettings.shouldResetZoomOnPageChange())
    assertFalse(defaultSettings.copy(lockZoomAcrossPages = true).shouldResetZoomOnPageChange())

    val fitRect =
      BookZoomHelper.computeImageDrawRect(
        containerW = 1000f,
        containerH = 2000f,
        bitmapW = 800,
        bitmapH = 1200,
        fillWidth = false,
      )
    assertEquals(0f, fitRect.left, 0.5f)
    assertEquals(1000f, fitRect.width, 0.5f)
    assertEquals(1500f, fitRect.height, 0.5f)
    assertEquals(250f, fitRect.top, 0.5f)

    val src =
      BookZoomHelper.computeLoupeSourceRect(
        touchX = 500f,
        touchY = 1000f,
        loupeDiameterPx = 240f,
        drawRect = fitRect,
        bitmapW = 800,
        bitmapH = 1200,
        magnification = 2.0f,
      )
    assertNotNull(src)
    assertTrue(src!!.width in 90..102)
    assertTrue(src.height in 90..102)
    assertTrue(src.left in 340..360)
    assertTrue(src.top in 540..560)

    assertEquals(BookReaderSettings.MIN_AUTO_SCROLL_SPEED_DP, BookReaderSettings.sanitizeAutoScrollSpeed(1f), 0.01f)
    assertEquals(BookReaderSettings.MAX_AUTO_SCROLL_SPEED_DP, BookReaderSettings.sanitizeAutoScrollSpeed(999f), 0.01f)
    assertEquals(BookReaderSettings.DEFAULT_AUTO_SCROLL_SPEED_DP, BookReaderSettings.sanitizeAutoScrollSpeed(Float.NaN), 0.01f)
  }
}

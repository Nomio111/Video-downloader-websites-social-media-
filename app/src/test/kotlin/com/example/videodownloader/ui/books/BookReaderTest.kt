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
}

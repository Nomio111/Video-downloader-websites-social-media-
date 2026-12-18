package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookMetadataClientTest {

  @Test
  fun parseArchiveOrgAndOpenLibraryBooksAndSelectUnencryptedFormats() {
    val archiveSearch =
      """
      {
        "response": {
          "docs": [
            {
              "identifier": "adventuresofsher00doylrich",
              "title": "Adventures of Sherlock Holmes",
              "creator": "Arthur Conan Doyle",
              "year": 1892,
              "format": ["EPUB", "Text PDF"]
            }
          ]
        }
      }
      """.trimIndent()
    val archiveBooks = BookJsonParser.parseArchiveOrgBooksJson(archiveSearch)
    assertEquals(1, archiveBooks.size)
    assertEquals("Adventures of Sherlock Holmes", archiveBooks[0].title)
    assertEquals("Arthur Conan Doyle", archiveBooks[0].author)
    assertEquals("1892", archiveBooks[0].year)
    assertEquals("archivebook://adventuresofsher00doylrich", archiveBooks[0].targetUrl)
    assertEquals("https://archive.org/services/img/adventuresofsher00doylrich", archiveBooks[0].thumbnailUrl)
    assertFalse(archiveBooks[0].hasDownloadableChapters)

    val metadataFilesJson =
      """
      {
        "result": [
          {"name": "book_lcp.epub", "format": "LCP Encrypted EPUB"},
          {"name": "book_djvu.txt", "format": "DjVuTXT"},
          {"name": "My Book.epub", "format": "EPUB"},
          {"name": "My Book.pdf", "format": "Text PDF"}
        ]
      }
      """.trimIndent()
    val epubChoice =
      BookJsonParser.selectBestArchiveBookFile(
        metadataFilesJson,
        "adventuresofsher00doylrich",
        BookFormat.EPUB,
      )
    assertNotNull(epubChoice)
    assertEquals("My Book.epub", epubChoice?.fileName)
    assertEquals("https://archive.org/download/adventuresofsher00doylrich/My%20Book.epub", epubChoice?.downloadUrl)

    val pdfChoice =
      BookJsonParser.selectBestArchiveBookFile(
        metadataFilesJson,
        "adventuresofsher00doylrich",
        BookFormat.PDF,
      )
    assertEquals("My Book.pdf", pdfChoice?.fileName)

    val openLibJson =
      """
      {
        "docs": [
          {"title": "Private Book", "ebook_access": "borrowable", "ia": ["private1"]},
          {
            "key": "/works/OL123W",
            "title": "War and Peace",
            "author_name": ["Leo Tolstoy"],
            "first_publish_year": 1869,
            "cover_i": 5778198,
            "ebook_access": "public",
            "ia": ["warpeace34tols_0"]
          }
        ]
      }
      """.trimIndent()
    val olBooks = BookJsonParser.parseOpenLibraryBooksJson(openLibJson)
    assertEquals(1, olBooks.size)
    assertEquals("War and Peace", olBooks[0].title)
    assertEquals("Leo Tolstoy", olBooks[0].author)
    assertEquals("archivebook://warpeace34tols_0", olBooks[0].targetUrl)
    assertEquals("https://covers.openlibrary.org/b/id/5778198-M.jpg", olBooks[0].thumbnailUrl)
  }

  @Test
  fun parseMangaDexSearchFeedAndAtHomePayloads() {
    val searchJson =
      """
      {
        "data": [
          {
            "id": "manga-uuid-1",
            "attributes": {
              "title": {"en": "Chainsaw Man"},
              "altTitles": [{"ru": "Человек-бензопила"}],
              "year": 2018,
              "originalLanguage": "ja"
            },
            "relationships": [
              {"type": "author", "attributes": {"name": "Tatsuki Fujimoto"}},
              {"type": "cover_art", "attributes": {"fileName": "cover123.jpg"}}
            ]
          }
        ]
      }
      """.trimIndent()

    val ruResults = BookJsonParser.parseMangaDexSearchJson(searchJson, queryHint = "Человек-бензопила")
    assertEquals(1, ruResults.size)
    assertEquals("Человек-бензопила", ruResults[0].title)
    assertEquals("Tatsuki Fujimoto", ruResults[0].author)
    assertEquals("https://uploads.mangadex.org/covers/manga-uuid-1/cover123.jpg.256.jpg", ruResults[0].thumbnailUrl)
    assertTrue(ruResults[0].hasDownloadableChapters)
    assertEquals("mangadex://manga-uuid-1", ruResults[0].targetUrl)

    val feedJson =
      """
      {
        "data": [
          {
            "id": "ext-ch",
            "attributes": {
              "chapter": "1",
              "translatedLanguage": "en",
              "pages": 0,
              "externalUrl": "https://mangaplus.shueisha.co.jp/viewer/1"
            }
          },
          {
            "id": "ch-2-en",
            "attributes": {
              "volume": "1",
              "chapter": "2",
              "title": "Arrival in Tokyo",
              "translatedLanguage": "en",
              "pages": 24,
              "externalUrl": null
            }
          },
          {
            "id": "ch-1-ru",
            "attributes": {
              "volume": "1",
              "chapter": "1",
              "title": "Собака и бензопила",
              "translatedLanguage": "ru",
              "pages": 53
            }
          }
        ]
      }
      """.trimIndent()

    val chapters = BookJsonParser.parseMangaDexFeedJson(feedJson)
    assertEquals(2, chapters.size)
    assertEquals("ch-1-ru", chapters[0].id)
    assertEquals("mangadexchapter://ch-1-ru", chapters[0].downloadSpec)
    assertEquals(53, chapters[0].pageCount)
    assertEquals("ch-2-en", chapters[1].id)

    val atHomeJson =
      """
      {
        "baseUrl": "https://uploads.example.org/",
        "chapter": {
          "hash": "abc123",
          "data": ["1-page.jpg", "2-page.png"],
          "dataSaver": ["1-saver.jpg", "2-saver.jpg"]
        }
      }
      """.trimIndent()

    val pageSet = BookJsonParser.parseMangaDexAtHomeJson(atHomeJson)
    assertEquals(
      listOf(
        "https://uploads.example.org/data/abc123/1-page.jpg",
        "https://uploads.example.org/data/abc123/2-page.png",
      ),
      pageSet.imageUrls,
    )
    assertTrue(BookJsonParser.isBookOrMangaTarget("mangadexchapter://ch-1-ru"))
    assertTrue(BookJsonParser.isBookOrMangaTarget("archivebook://sherlock"))
    assertFalse(BookJsonParser.isBookOrMangaTarget("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

    val bundleUrl = BookJsonParser.buildMangaBundleUrl("manga-uuid-1", listOf("ch1", "ch2", "ch1"))
    assertEquals("mangabundle://manga-uuid-1?chapters=ch1,ch2", bundleUrl)
    assertEquals("manga-uuid-1", BookJsonParser.extractMangaBundleMangaId(bundleUrl))
    assertEquals(listOf("ch1", "ch2"), BookJsonParser.extractMangaBundleChapterIds(bundleUrl))
    assertTrue(BookJsonParser.isBookOrMangaTarget(bundleUrl))
  }

  @Test
  fun parseLibriVoxAndArchiveOrgAudiobooksAndDeduplicatesChapterFiles() {
    val libriJson =
      """
      {
        "books": [
          {
            "id": "52",
            "title": "The Adventures of Sherlock Holmes",
            "copyright_year": "1892",
            "language": "English",
            "url_librivox": "https://librivox.org/the-adventures-of-sherlock-holmes/",
            "url_zip_file": "https://www.archive.org/download/adventures_holmes_librivox/adventures_holmes_64kb_mp3.zip",
            "authors": [{"first_name": "Arthur Conan", "last_name": "Doyle"}],
            "sections": [
              {
                "id": "102",
                "section_number": "2",
                "title": "The Red-Headed League",
                "listen_url": "https://www.archive.org/download/adventures_holmes_librivox/holmes_02.mp3",
                "playtime": "1420",
                "readers": [{"display_name": "David Clarke"}]
              },
              {
                "id": "101",
                "section_number": "1",
                "title": "A Scandal in Bohemia",
                "listen_url": "https://www.archive.org/download/adventures_holmes_librivox/holmes_01.mp3",
                "playtime": "1310"
              }
            ]
          }
        ]
      }
      """.trimIndent()

    val books = BookJsonParser.parseLibriVoxSearchJson(libriJson)
    assertEquals(1, books.size)
    assertEquals("Arthur Conan Doyle", books[0].author)
    assertTrue(books[0].isAudiobook)
    assertTrue(books[0].hasDownloadableChapters)
    assertEquals("librivox://52", books[0].targetUrl)
    assertEquals("https://archive.org/services/img/adventures_holmes_librivox", books[0].thumbnailUrl)

    val sections = BookJsonParser.parseLibriVoxSectionsJson(libriJson)
    assertEquals(2, sections.size)
    assertEquals(1, sections[0].sectionNumber)
    assertEquals("A Scandal in Bohemia", sections[0].title)
    assertEquals(1310, sections[0].durationSeconds)
    assertEquals(2, sections[1].sectionNumber)
    assertEquals("David Clarke", sections[1].reader)

    val archiveAudioFilesJson =
      """
      {
        "result": [
          {"name": "holmes_02_64kb.mp3", "format": "64Kbps MP3", "track": "2", "length": "14:20", "size": "6900000"},
          {"name": "holmes_02.mp3", "format": "VBR MP3", "track": "2", "title": "Chapter 2", "length": "14:20", "size": "13800000"},
          {"name": "holmes_01.mp3", "format": "VBR MP3", "track": "1", "title": "Chapter 1", "length": "850", "size": "11000000"},
          {"name": "holmes_01.ogg", "format": "Ogg Vorbis", "track": "1"}
        ]
      }
      """.trimIndent()

    val iaChapters = BookJsonParser.selectArchiveAudioChapters(archiveAudioFilesJson, "adventures_holmes_librivox")
    assertEquals(2, iaChapters.size)
    assertEquals(1, iaChapters[0].sectionNumber)
    assertEquals("Chapter 1", iaChapters[0].title)
    assertEquals("https://archive.org/download/adventures_holmes_librivox/holmes_01.mp3", iaChapters[0].downloadUrl)
    assertEquals(850, iaChapters[0].durationSeconds)
    assertEquals(2, iaChapters[1].sectionNumber)
    assertEquals("https://archive.org/download/adventures_holmes_librivox/holmes_02.mp3", iaChapters[1].downloadUrl)
    assertEquals(860, iaChapters[1].durationSeconds)
  }

  @Test
  fun mangaDexFeedPageTracksRawCountAcrossExternalOnlyPagesAndArchivePrefersFb2() {
    val externalOnlyPage =
      """
      {
        "total": 200,
        "data": [
          {
            "id": "ext-1",
            "attributes": {
              "chapter": "1",
              "externalUrl": "https://mangaplus.shueisha.co.jp/titles/1",
              "pages": 0,
              "translatedLanguage": "en"
            }
          },
          {
            "id": "hosted-2",
            "attributes": {
              "chapter": "2",
              "externalUrl": null,
              "pages": 18,
              "translatedLanguage": "en"
            }
          }
        ]
      }
      """.trimIndent()
    val page = BookJsonParser.parseMangaDexFeedPage(externalOnlyPage)
    assertEquals(2, page.rawCount)
    assertEquals(200, page.total)
    assertEquals(1, page.chapters.size)
    assertEquals("hosted-2", page.chapters[0].id)

    val metadataJson =
      """
      {
        "result": [
          {"name": "novel.epub", "format": "EPUB"},
          {"name": "novel.fb2", "format": "FictionBook"}
        ]
      }
      """.trimIndent()
    val fb2Choice = BookJsonParser.selectBestArchiveBookFile(metadataJson, "my_book", BookFormat.FB2)
    assertNotNull(fb2Choice)
    assertEquals("fb2", fb2Choice!!.extension)
    assertEquals("https://archive.org/download/my_book/novel.fb2", fb2Choice.downloadUrl)
  }
}

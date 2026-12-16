package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaBookmarkCodecTest {
  @Test
  fun codecRoundTripsMangaBookAndMovieBookmarksWithEscapes() {
    val manga =
      MediaBookmark(
        id = "book_mangadex://m1",
        kind = SavedMediaKind.MANGA,
        title = "Человек \"Бензопила\"",
        subtitle = "Tatsuki Fujimoto • MangaDex",
        thumbnailUrl = "https://uploads.mangadex.org/covers/m1/c.jpg",
        targetUrl = "mangadex://m1",
        webUrl = "https://mangadex.org/title/m1",
        sourceLabel = "MangaDex",
        author = "Tatsuki Fujimoto",
        lastKnownCount = 42,
        latestReleaseLabel = "Ch. 42 [RU]",
        newUpdatesCount = 2,
        latestUpdateLabel = "Ch. 44 [RU]",
        lastCheckedAtMs = 1_700_000_000L,
        addedAtMs = 1_699_000_000L,
      )
    val movie =
      MediaBookmark(
        id = "movie_https://rutube.ru/video/abc/",
        kind = SavedMediaKind.MOVIE,
        title = "Наруто",
        subtitle = "AnimeChannel • Аниме • Rutube",
        targetUrl = "https://rutube.ru/video/abc/",
        webUrl = "https://rutube.ru/video/abc/",
        sourceLabel = "Rutube",
        author = "AnimeChannel",
        authorId = "777",
        lastKnownCount = 10,
        latestReleaseLabel = "Наруто 10 серия",
        addedAtMs = 1_699_500_000L,
      )

    val encoded = MediaBookmarkCodec.encode(listOf(manga, movie))
    val decoded = MediaBookmarkCodec.decode(encoded)

    assertEquals(listOf(manga, movie), decoded)
    assertTrue(MediaBookmarkCodec.decode("invalid-json").isEmpty())
    assertTrue(MediaBookmarkCodec.decode(null).isEmpty())
  }

  @Test
  fun applyUpdatesDetectsNewChaptersAndEpisodesAndMarkSeenClearsBadge() {
    val mangaItem =
      BookSearchResult(
        id = "md_1",
        title = "Chainsaw Man",
        author = "Fujimoto",
        isManga = true,
        hasDownloadableChapters = true,
        targetUrl = "mangadex://m1",
        webUrl = "https://mangadex.org/title/m1",
        sourceLabel = "MangaDex",
      )
    val ch1 = MangaChapter("c1", "1", "1", null, "RU", 20, "mangadexchapter://c1")
    val ch2 = MangaChapter("c2", "2", "1", null, "RU", 22, "mangadexchapter://c2")
    val ch3 = MangaChapter("c3", "3", "1", null, "RU", 24, "mangadexchapter://c3")

    val initial = MediaBookmarkCodec.forBookOrManga(mangaItem, listOf(ch1, ch2), nowMs = 100L)
    assertEquals(2, initial.lastKnownCount)
    assertEquals(0, initial.newUpdatesCount)

    val unchanged = MediaBookmarkCodec.applyMangaFeedUpdate(initial, listOf(ch1, ch2), checkedAtMs = 200L)
    assertEquals(0, unchanged.newUpdatesCount)

    val updated = MediaBookmarkCodec.applyMangaFeedUpdate(initial, listOf(ch1, ch2, ch3), checkedAtMs = 300L)
    assertEquals(1, updated.newUpdatesCount)
    assertEquals("Ch. 3 [RU]", updated.latestUpdateLabel)

    val seen = MediaBookmarkCodec.markSeen(updated, seenAtMs = 400L)
    assertEquals(0, seen.newUpdatesCount)
    assertEquals(3, seen.lastKnownCount)
    assertEquals("Ch. 3 [RU]", seen.latestReleaseLabel)

    val animeEp1 =
      CinemaSearchResult(
        id = "e1",
        title = "Магическая битва 1 серия",
        author = "AniDub",
        authorId = "99",
        downloadUrl = "https://rutube.ru/video/e1/",
        sourceLabel = "Rutube",
      )
    val animeEp2 = animeEp1.copy(id = "e2", title = "Магическая битва 2 серия", downloadUrl = "https://rutube.ru/video/e2/")
    val animeBookmark = MediaBookmarkCodec.forCinemaItem(animeEp1, listOf(animeEp1), nowMs = 100L)
    val animeUpdated = MediaBookmarkCodec.applyCinemaSeriesUpdate(animeBookmark, listOf(animeEp1, animeEp2), checkedAtMs = 500L)
    assertEquals(1, animeUpdated.newUpdatesCount)
    assertEquals("Магическая битва 2 серия", animeUpdated.latestUpdateLabel)

    val audioBook =
      BookSearchResult(
        id = "lv_10",
        title = "Преступление и наказание",
        author = "Фёдор Достоевский",
        isAudiobook = true,
        hasDownloadableChapters = true,
        targetUrl = "librivox://10",
        webUrl = "https://librivox.org/10",
        sourceLabel = "LibriVox",
      )
    val a1 = AudiobookChapter("1", 1, "Part 1", "https://archive.org/1.mp3", 900, "MP3")
    val a2 = AudiobookChapter("2", 2, "Part 2", "https://archive.org/2.mp3", 920, "MP3")
    val abBookmark = MediaBookmarkCodec.forAudiobook(audioBook, listOf(a1), nowMs = 100L)
    assertEquals(SavedMediaKind.AUDIOBOOK, abBookmark.kind)
    val abRoundTrip = MediaBookmarkCodec.decode(MediaBookmarkCodec.encode(listOf(abBookmark)))
    assertEquals(listOf(abBookmark), abRoundTrip)
    val abUpdated = MediaBookmarkCodec.applyAudiobookFeedUpdate(abBookmark, listOf(a1, a2), checkedAtMs = 600L)
    assertEquals(1, abUpdated.newUpdatesCount)
    assertEquals("Ch. 2: Part 2", abUpdated.latestUpdateLabel)
  }
}

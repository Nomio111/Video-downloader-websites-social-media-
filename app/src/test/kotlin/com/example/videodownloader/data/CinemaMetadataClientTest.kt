package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CinemaMetadataClientTest {

  @Test
  fun parseRutubeJsonExtractsMovieAndAnimeMetadata() {
    val json =
      """
      {
        "results": [
          {
            "id": "1aa033c97e2f77359c63411497a9478f",
            "title": "Брат (фильм, 1997)",
            "duration": 5648,
            "thumbnail_url": "https://pic.rtbcdn.ru/video/thumb.jpg",
            "video_url": "https://rutube.ru/video/1aa033c97e2f77359c63411497a9478f/",
            "category": {"id": 4, "name": "Фильмы"},
            "author": {"id": 82562692, "name": "СТВ"}
          },
          {
            "id": "anime42",
            "title": "Наруто - 1 сезон 1 серия",
            "duration": 1280,
            "picture_url": "https://pic.rtbcdn.ru/video/naruto.jpg",
            "category": {"id": 8, "name": "Аниме"},
            "author": {"id": 7, "name": "AnimeChannel"}
          }
        ]
      }
      """.trimIndent()

    val parsed = CinemaJsonParser.parseRutubeJson(json)
    assertEquals(2, parsed.size)

    assertEquals("Брат (фильм, 1997)", parsed[0].title)
    assertEquals("СТВ", parsed[0].author)
    assertEquals("82562692", parsed[0].authorId)
    assertEquals("Фильмы", parsed[0].categoryLabel)
    assertEquals("1997", parsed[0].year)
    assertEquals(5648, parsed[0].durationSeconds)
    assertEquals("https://pic.rtbcdn.ru/video/thumb.jpg", parsed[0].thumbnailUrl)
    assertEquals("https://rutube.ru/video/1aa033c97e2f77359c63411497a9478f/", parsed[0].downloadUrl)
    assertEquals("Rutube", parsed[0].sourceLabel)

    assertEquals("https://rutube.ru/video/anime42/", parsed[1].downloadUrl)
    assertEquals("https://pic.rtbcdn.ru/video/naruto.jpg", parsed[1].thumbnailUrl)
    assertEquals("Аниме", parsed[1].categoryLabel)
  }

  @Test
  fun parseArchiveOrgAndYouTubeJsonExtractFieldsAndRuntimeCleanly() {
    val archiveJson =
      """
      {
        "response": {
          "docs": [
            {
              "identifier": "night_living_dead",
              "title": ["Night of the Living Dead"],
              "creator": ["George A. Romero"],
              "year": 1968,
              "runtime": "1:36:00"
            },
            {
              "identifier": "short_reel",
              "title": "Classic Reel",
              "runtime": "15 min"
            }
          ]
        }
      }
      """.trimIndent()

    val archiveItems = CinemaJsonParser.parseArchiveOrgJson(archiveJson)
    assertEquals(2, archiveItems.size)
    assertEquals("Night of the Living Dead", archiveItems[0].title)
    assertEquals("George A. Romero", archiveItems[0].author)
    assertEquals("1968", archiveItems[0].year)
    assertEquals(5760, archiveItems[0].durationSeconds)
    assertEquals("https://archive.org/services/img/night_living_dead", archiveItems[0].thumbnailUrl)
    assertEquals("https://archive.org/details/night_living_dead", archiveItems[0].downloadUrl)
    assertEquals("Archive.org", archiveItems[0].sourceLabel)
    assertEquals(900, archiveItems[1].durationSeconds)

    val ytJson =
      """
      {
        "entries": [
          {
            "id": "yt123",
            "title": "Demo Anime Episode 1",
            "channel": "AniTube",
            "duration": 1440,
            "thumbnail": "https://i.ytimg.com/vi/yt123/hqdefault.jpg"
          }
        ]
      }
      """.trimIndent()

    val ytItems = CinemaJsonParser.parseYouTubeJson(ytJson)
    assertEquals(1, ytItems.size)
    assertEquals("https://www.youtube.com/watch?v=yt123", ytItems[0].downloadUrl)
    assertEquals("YouTube", ytItems[0].sourceLabel)
  }

  @Test
  fun filterAndRankResultsAppliesFullLengthAndCategoryPriority() {
    val trailer =
      CinemaSearchResult(
        id = "1",
        title = "Attack on Titan Trailer",
        categoryLabel = "Фильмы",
        durationSeconds = 90,
        downloadUrl = "https://rutube.ru/video/1/",
        sourceLabel = "Rutube",
      )
    val amv =
      CinemaSearchResult(
        id = "2",
        title = "Attack on Titan AMV Edit",
        categoryLabel = "Развлечения",
        durationSeconds = 210,
        downloadUrl = "https://rutube.ru/video/2/",
        sourceLabel = "Rutube",
      )
    val episode =
      CinemaSearchResult(
        id = "3",
        title = "Attack on Titan Episode 1",
        categoryLabel = "Аниме",
        durationSeconds = 1440,
        downloadUrl = "https://rutube.ru/video/3/",
        sourceLabel = "Rutube",
      )

    val fullOnly =
      CinemaJsonParser.filterAndRankResults(
        items = listOf(trailer, amv, episode),
        category = CinemaCategory.ANIME,
        fullLengthOnly = true,
      )
    assertEquals(listOf(episode), fullOnly)

    val rankedAll =
      CinemaJsonParser.filterAndRankResults(
        items = listOf(trailer, amv, episode),
        category = CinemaCategory.ANIME,
        fullLengthOnly = false,
      )
    assertEquals(episode, rankedAll.first())
    assertEquals(trailer, rankedAll.last())
  }

  @Test
  fun browserSearchUrlIncludesCategoryIntent() {
    val animeUrl = CinemaMetadataClient.buildBrowserSearchUrl("Атака титанов", CinemaCategory.ANIME)
    val movieUrl = CinemaMetadataClient.buildBrowserSearchUrl("Интерстеллар", CinemaCategory.MOVIES)
    assertTrue(animeUrl.startsWith("https://duckduckgo.com/?q="))
    assertTrue(movieUrl.startsWith("https://duckduckgo.com/?q="))
  }

  @Test
  fun cinemaSeriesHelperExtractsBaseTitleEpisodeNumbersAndRanksSameAuthorFirst() {
    assertEquals(12, CinemaSeriesHelper.extractEpisodeNumber("Наруто - 1 сезон 12 серия [Озвучка]"))
    assertEquals(5, CinemaSeriesHelper.extractEpisodeNumber("Attack on Titan S02E05"))
    assertEquals(
      "Наруто",
      CinemaSeriesHelper.extractSeriesBaseTitle("Наруто 12 серия (Озвучка AniLibria) | 2002"),
    )

    val seed =
      CinemaSearchResult(
        id = "ep1",
        title = "Наруто 1 серия",
        author = "AnimeHub",
        authorId = "100",
        downloadUrl = "https://rutube.ru/video/ep1/",
        sourceLabel = "Rutube",
      )
    val ep10SameAuthor =
      seed.copy(id = "ep10", title = "Наруто 10 серия", downloadUrl = "https://rutube.ru/video/ep10/")
    val ep2SameAuthor =
      seed.copy(id = "ep2", title = "Наруто 2 серия", downloadUrl = "https://rutube.ru/video/ep2/")
    val ep2OtherAuthor =
      seed.copy(
        id = "ep2_other",
        title = "Наруто 2 серия (дубляж)",
        author = "OtherChannel",
        authorId = "200",
        downloadUrl = "https://rutube.ru/video/ep2o/",
      )
    val unrelated =
      CinemaSearchResult(
        id = "other",
        title = "Рецепт пиццы дома",
        author = "FoodTV",
        authorId = "999",
        downloadUrl = "https://rutube.ru/video/food/",
        sourceLabel = "Rutube",
      )

    val rankedAll =
      CinemaSeriesHelper.rankAndFilterSeriesEpisodes(
        seed = seed,
        candidates = listOf(unrelated, ep10SameAuthor, ep2OtherAuthor, ep2SameAuthor),
        sameAuthorOnly = false,
      )
    assertEquals(
      listOf(
        "https://rutube.ru/video/ep1/",
        "https://rutube.ru/video/ep2/",
        "https://rutube.ru/video/ep10/",
        "https://rutube.ru/video/ep2o/",
      ),
      rankedAll.map { it.downloadUrl },
    )

    val sameAuthorOnly =
      CinemaSeriesHelper.rankAndFilterSeriesEpisodes(
        seed = seed,
        candidates = listOf(unrelated, ep10SameAuthor, ep2OtherAuthor, ep2SameAuthor),
        sameAuthorOnly = true,
      )
    assertEquals(3, sameAuthorOnly.size)
    assertTrue(sameAuthorOnly.all { it.authorId == "100" })
  }

  @Test
  fun parseAniLibriaSearchAndEpisodesAndEscapeLucene() {
    val searchJson =
      """
      {
        "list": [
          {
            "id": 9100,
            "names": {"ru": "Стальной алхимик", "en": "Fullmetal Alchemist"},
            "season": {"year": 2009},
            "posters": {"medium": {"url": "/storage/releases/posters/9100/medium.jpg"}},
            "player": {"episodes": {"last": 64}}
          }
        ]
      }
      """.trimIndent()
    val parsed = CinemaJsonParser.parseAniLibriaSearchJson(searchJson)
    assertEquals(1, parsed.size)
    assertEquals("al_9100", parsed[0].id)
    assertEquals("Стальной алхимик", parsed[0].title)
    assertEquals("2009", parsed[0].year)
    assertEquals("anilibria://9100", parsed[0].downloadUrl)
    assertTrue(parsed[0].thumbnailUrl?.startsWith("https://") == true)

    val releaseJson =
      """
      {
        "id": 9100,
        "names": {"ru": "Стальной алхимик"},
        "season": {"year": 2009},
        "player": {
          "host": "cache.libria.fun",
          "list": {
            "2": {"episode": 2, "name": "День первый", "hls": {"hd": "/videos/ep2_hd.m3u8"}},
            "1": {"episode": 1, "name": "Бросить вызов солнцу", "hls": {"fhd": "/videos/ep1_fhd.m3u8"}}
          }
        }
      }
      """.trimIndent()
    val episodes = CinemaJsonParser.parseAniLibriaEpisodesJson(releaseJson)
    assertEquals(2, episodes.size)
    assertEquals("https://cache.libria.fun/videos/ep1_fhd.m3u8", episodes[0].downloadUrl)
    assertEquals("https://cache.libria.fun/videos/ep2_hd.m3u8", episodes[1].downloadUrl)

    // API v1 search array & episode list format (anilibria.top / aniliberty.top)
    val v1SearchJson =
      """
      [
        {
          "id": 413,
          "year": 2007,
          "name": { "main": "Наруто Ураганные хроники", "english": "Naruto: Shippuuden" },
          "episodes_total": 450,
          "poster": {
            "src": "/storage/releases/posters/413/poster.jpg",
            "optimized": { "preview": "/storage/releases/posters/413/preview.webp" }
          }
        }
      ]
      """.trimIndent()
    val v1Parsed = CinemaJsonParser.parseAniLibriaSearchJson(v1SearchJson)
    assertEquals(1, v1Parsed.size)
    assertEquals("al_413", v1Parsed[0].id)
    assertEquals("Наруто Ураганные хроники", v1Parsed[0].title)
    assertEquals("2007", v1Parsed[0].year)
    assertEquals("AniLibria • 450 ep.", v1Parsed[0].categoryLabel)
    assertEquals("https://anilibria.top/storage/releases/posters/413/preview.webp", v1Parsed[0].thumbnailUrl)
    assertEquals("anilibria://413", v1Parsed[0].downloadUrl)

    val v1ReleaseJson =
      """
      {
        "id": 413,
        "year": 2007,
        "name": { "main": "Наруто Ураганные хроники" },
        "episodes": [
          {
            "ordinal": 2,
            "name": "Возвращение",
            "duration": 1400,
            "hls_720": "https://cache.libria.fun/ep2_720.m3u8",
            "hls_480": "https://cache.libria.fun/ep2_480.m3u8"
          },
          {
            "ordinal": 1,
            "name": null,
            "duration": 1380,
            "hls_1080": "https://cache.libria.fun/ep1_1080.m3u8",
            "hls_720": "https://cache.libria.fun/ep1_720.m3u8"
          }
        ]
      }
      """.trimIndent()
    val v1Episodes = CinemaJsonParser.parseAniLibriaEpisodesJson(v1ReleaseJson)
    assertEquals(2, v1Episodes.size)
    assertEquals("https://cache.libria.fun/ep1_1080.m3u8", v1Episodes[0].downloadUrl)
    assertEquals(1380, v1Episodes[0].durationSeconds)
    assertEquals("https://cache.libria.fun/ep2_720.m3u8", v1Episodes[1].downloadUrl)
    assertEquals(1400, v1Episodes[1].durationSeconds)

    val escaped = CinemaMetadataClient.escapeLuceneQuery("A+B: (C-1) / Test!")
    assertTrue(escaped.contains("\\+"))
    assertTrue(escaped.contains("\\:"))
    assertTrue(escaped.contains("\\("))
    assertTrue(escaped.contains("\\)"))
    assertTrue(escaped.contains("\\-"))
    assertTrue(escaped.contains("\\/"))
    assertTrue(escaped.contains("\\!"))
  }

  @Test
  fun cinemaSeriesHelperSupportsSingleTokenShowTitles() {
    val seed =
      CinemaSearchResult(
        id = "1",
        title = "Naruto 1 серия",
        author = "StudioA",
        authorId = "100",
        categoryLabel = "Video",
        year = null,
        durationSeconds = 1400,
        thumbnailUrl = null,
        downloadUrl = "https://rutube.ru/video/naruto1/",
        sourceLabel = "Rutube",
      )
    val ep2 = seed.copy(id = "2", title = "Naruto 2 серия", author = "StudioB", authorId = "200", downloadUrl = "https://rutube.ru/video/naruto2/")
    val unrelated = seed.copy(id = "3", title = "Bleach 2 серия", author = "StudioC", authorId = "300", downloadUrl = "https://rutube.ru/video/bleach2/")

    val ranked =
      CinemaSeriesHelper.rankAndFilterSeriesEpisodes(
        seed = seed,
        candidates = listOf(unrelated, ep2),
        sameAuthorOnly = false,
      )
    assertEquals(
      listOf("https://rutube.ru/video/naruto1/", "https://rutube.ru/video/naruto2/"),
      ranked.map { it.downloadUrl },
    )
  }
}

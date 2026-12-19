package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSearchPriorityTest {

  @Test
  fun detectQueryScript_distinguishesCyrillicAndLatin() {
    assertEquals(QueryScript.CYRILLIC, AutoSearchPriority.detectQueryScript("Атака титанов"))
    assertEquals(QueryScript.CYRILLIC, AutoSearchPriority.detectQueryScript("Интерстеллар 2014"))
    assertEquals(QueryScript.LATIN, AutoSearchPriority.detectQueryScript("Attack on Titan"))
    assertEquals(QueryScript.LATIN, AutoSearchPriority.detectQueryScript("Solo Leveling season 2"))
  }

  @Test
  fun planCinemaAuto_routesCyrillicToRuSourcesIncludingVkVideo() {
    val animePlan = AutoSearchPriority.planCinemaAuto("Наруто", CinemaCategory.ANIME)
    assertEquals(QueryScript.CYRILLIC, animePlan.script)
    assertEquals(
      listOf(CinemaSource.ANILIBRIA, CinemaSource.RUTUBE, CinemaSource.VK_VIDEO),
      animePlan.primarySources,
    )
    assertEquals(
      listOf(CinemaSource.ARCHIVE, CinemaSource.YOUTUBE),
      animePlan.fallbackSources,
    )

    val moviesPlan = AutoSearchPriority.planCinemaAuto("Брат 2", CinemaCategory.MOVIES)
    assertEquals(
      listOf(CinemaSource.RUTUBE, CinemaSource.VK_VIDEO),
      moviesPlan.primarySources,
    )
  }

  @Test
  fun planCinemaAuto_routesLatinAnimeWithoutAniLibriaRutubeOrVk() {
    val enAnimePlan = AutoSearchPriority.planCinemaAuto("Frieren", CinemaCategory.ANIME)
    assertEquals(QueryScript.LATIN, enAnimePlan.script)
    assertFalse(CinemaSource.ANILIBRIA in enAnimePlan.primarySources)
    assertFalse(CinemaSource.RUTUBE in enAnimePlan.primarySources)
    assertFalse(CinemaSource.VK_VIDEO in enAnimePlan.primarySources)
    assertEquals(
      listOf(CinemaSource.DAILYMOTION, CinemaSource.YOUTUBE, CinemaSource.ARCHIVE),
      enAnimePlan.primarySources,
    )
  }

  @Test
  fun enrichYouTubeCinemaQuery_addsEnglishSubForLatinAnime() {
    assertEquals(
      "Frieren anime english sub",
      AutoSearchPriority.enrichYouTubeCinemaQuery("Frieren", CinemaCategory.ANIME),
    )
    assertEquals(
      "Frieren anime english sub",
      AutoSearchPriority.enrichYouTubeCinemaQuery("Frieren anime", CinemaCategory.ANIME),
    )
    assertEquals(
      "Наруто аниме",
      AutoSearchPriority.enrichYouTubeCinemaQuery("Наруто", CinemaCategory.ANIME),
    )
  }

  @Test
  fun parseDailymotionJson_extractsTitleDurationCoverAndOwner() {
    val json =
      """
      {
        "list": [
          {
            "id": "x8abc12",
            "title": "Demo Anime Episode 1 English Sub",
            "duration": 1420,
            "thumbnail_url": "https://s1.dmcdn.net/thumb.jpg",
            "url": "https://www.dailymotion.com/video/x8abc12",
            "owner.screenname": "AnimeChannel"
          }
        ]
      }
      """.trimIndent()
    val results = NewSearchClients.parseDailymotionJson(json)
    assertEquals(1, results.size)
    assertEquals("Demo Anime Episode 1 English Sub", results[0].title)
    assertEquals(1420, results[0].durationSeconds)
    assertEquals("AnimeChannel", results[0].author)
    assertEquals("Dailymotion", results[0].sourceLabel)
    assertTrue(results[0].downloadUrl.contains("x8abc12"))
  }
}

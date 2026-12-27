package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerOnlineSubtitleHelperTest {

  @Test
  fun parseFromFileName_extractsTvShowSeasonAndEpisode() {
    val parsed = OnlineSubtitleQueryParser.parseFromFileName("Attack.on.Titan.S01E05.1080p.WEB-DL.x264-GROUP.mkv")
    assertEquals("Attack on Titan", parsed.title)
    assertEquals(1, parsed.season)
    assertEquals(5, parsed.episode)
  }

  @Test
  fun parseFromFileName_extractsAnimeEpisodeAndStripsTags() {
    val parsed = OnlineSubtitleQueryParser.parseFromFileName("[SubsPlease] Frieren - 12 (1080p) [ABCD1234].mkv")
    assertEquals("Frieren", parsed.title)
    assertNull(parsed.season)
    assertEquals(12, parsed.episode)
  }

  @Test
  fun parseFromFileName_extractsMovieTitleAndYear() {
    val parsed = OnlineSubtitleQueryParser.parseFromFileName("Dune.Part.Two.2024.2160p.BluRay.x265.mp4")
    assertEquals("Dune Part Two", parsed.title)
    assertEquals(2024, parsed.year)
    assertNull(parsed.season)
    assertNull(parsed.episode)
  }

  @Test
  fun buildSearchUrl_encodesParamsAndSkipsAllLanguage() {
    val url =
      OpenSubtitlesClient.buildSearchUrl(
        query = "Attack on Titan",
        language = "ru",
        season = 1,
        episode = 5,
      )
    assertTrue(url.contains("query=Attack+on+Titan"))
    assertTrue(url.contains("languages=ru"))
    assertTrue(url.contains("season_number=1"))
    assertTrue(url.contains("episode_number=5"))
    assertTrue(url.contains("order_by=download_count"))

    val allUrl = OpenSubtitlesClient.buildSearchUrl(query = "Dune", language = "all")
    assertTrue(!allUrl.contains("languages="))
  }

  @Test
  fun parseSearchResponse_extractsValidEntries() {
    val json =
      """
      {
        "data": [
          {
            "id": "123",
            "attributes": {
              "language": "ru",
              "release": "Dune.2024.1080p.WEB-DL",
              "download_count": 4210,
              "hearing_impaired": true,
              "machine_translated": false,
              "fps": 23.976,
              "files": [
                { "file_id": 987654, "file_name": "dune_ru.srt" }
              ]
            }
          }
        ]
      }
      """.trimIndent()

    val results = OpenSubtitlesJsonParser.parseSearchResponse(json)
    assertEquals(1, results.size)
    assertEquals(987654L, results[0].fileId)
    assertEquals("dune_ru.srt", results[0].fileName)
    assertEquals("ru", results[0].language)
    assertEquals(4210, results[0].downloadCount)
    assertTrue(results[0].hearingImpaired)
    assertEquals(23.976, results[0].fps ?: 0.0, 0.001)
  }

  @Test
  fun parseDownloadLink_validatesHttpScheme() {
    val valid =
      OpenSubtitlesJsonParser.parseDownloadLink(
        """{"link":"https://www.opensubtitles.com/download/abc.srt","file_name":"abc.srt"}""",
      )
    assertNotNull(valid)
    assertEquals("https://www.opensubtitles.com/download/abc.srt", valid!!.first)
    assertEquals("abc.srt", valid.second)

    assertNull(OpenSubtitlesJsonParser.parseDownloadLink("""{"link":"javascript:alert(1)"}"""))
  }
}

package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewSearchClientsTest {

  @Test
  fun parseArchiveAudioJson_extractsTracksAndCovers() {
    val json =
      """
      {
        "response": {
          "docs": [
            {"identifier": "live-jazz-1962", "title": "Midnight Jazz", "creator": ["Miles Trio"]},
            {"identifier": "ambient-tape", "title": "Rainy Loop", "creator": "SynthLab"}
          ]
        }
      }
      """.trimIndent()
    val tracks = NewSearchClients.parseArchiveAudioJson(json)
    assertEquals(2, tracks.size)
    assertEquals("Midnight Jazz", tracks[0].title)
    assertEquals("Miles Trio", tracks[0].artist)
    assertEquals("https://archive.org/details/live-jazz-1962", tracks[0].downloadUrl)
    assertEquals("https://archive.org/services/img/live-jazz-1962", tracks[0].thumbnailUrl)
    assertEquals("Archive.org", tracks[0].sourceLabel)
    assertEquals("SynthLab", tracks[1].artist)
  }

  @Test
  fun parseItunesPodcastsJson_prefixesRssFeedAndMarksAudiobook() {
    val json =
      """
      {
        "results": [
          {
            "collectionId": 12345,
            "collectionName": "History Cast",
            "artistName": "Jane Doe",
            "feedUrl": "https://feeds.example.com/history.xml",
            "artworkUrl600": "https://img.example.com/cover.jpg",
            "trackCount": 42
          },
          {
            "collectionId": 999,
            "collectionName": "No Feed Entry"
          }
        ]
      }
      """.trimIndent()
    val results = NewSearchClients.parseItunesPodcastsJson(json)
    assertEquals(1, results.size)
    assertEquals("History Cast", results[0].title)
    assertEquals("Jane Doe", results[0].author)
    assertTrue(results[0].isAudiobook)
    assertTrue(results[0].hasDownloadableChapters)
    assertEquals("${OpdsCatalogClient.RSS_AUDIO_PREFIX}https://feeds.example.com/history.xml", results[0].targetUrl)
    assertEquals("Podcasts", results[0].sourceLabel)
  }

  @Test
  fun parseVkVideoSearchHtml_andShortcutFallback() {
    val html =
      """
      <a href="/video-12345_67890">Sample &amp; Video</a>
      <a href="/video-12345_67890">Duplicate Entry</a>
      <a href="/video98765_43210">Second Clip</a>
      """.trimIndent()
    val parsed = NewSearchClients.parseVkVideoSearchHtml(html)
    assertEquals(2, parsed.size)
    assertEquals("Sample & Video", parsed[0].title)
    assertEquals("https://vkvideo.ru/video-12345_67890", parsed[0].downloadUrl)
    assertEquals("VK Video", parsed[0].sourceLabel)

    val shortcut = NewSearchClients.buildVkVideoSearchShortcut("dune 2")
    assertEquals("https://vkvideo.ru/?q=dune+2", shortcut.downloadUrl)
    assertEquals("VK Video", shortcut.sourceLabel)
  }

  @Test
  fun opdsPresets_areValidHttpUrls() {
    assertTrue(OpdsCatalogCodec.PRESET_CATALOGS.size >= 3)
    OpdsCatalogCodec.PRESET_CATALOGS.forEach { preset ->
      assertEquals(preset.url, OpdsCatalogCodec.normalizeUrl(preset.url))
    }
  }
}

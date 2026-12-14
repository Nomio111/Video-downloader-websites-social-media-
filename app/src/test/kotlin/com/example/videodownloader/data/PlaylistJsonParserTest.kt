package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistJsonParserTest {
  @Test
  fun parsesYoutubeFlatPlaylistFiltersDeletedAndResolvesBareIds() {
    val json =
      """
      {
        "id": "PL12345",
        "title": "Coding \"Mix\" & Talks",
        "webpage_url": "https://www.youtube.com/playlist?list=PL12345",
        "_type": "playlist",
        "entries": [
          null,
          {
            "id": "vid1",
            "title": "First Video",
            "url": "https://www.youtube.com/watch?v=vid1",
            "duration": 215.4,
            "uploader": "Channel A",
            "is_live": false
          },
          {
            "id": "vid2",
            "title": "Bare ID Video",
            "url": "vid2",
            "ie_key": "Youtube",
            "duration": 95
          },
          {
            "id": "del1",
            "title": "[Deleted video]",
            "url": "https://www.youtube.com/watch?v=del1"
          },
          {
            "id": "priv1",
            "title": "[Private video]",
            "url": "priv1"
          }
        ]
      }
      """.trimIndent()

    val parsed = PlaylistJsonParser.parse("https://www.youtube.com/playlist?list=PL12345", json)

    assertEquals("Coding \"Mix\" & Talks", parsed.title)
    assertEquals(2, parsed.entries.size)
    assertEquals("https://www.youtube.com/watch?v=vid1", parsed.entries[0].url)
    assertEquals(215, parsed.entries[0].durationSeconds)
    assertEquals("Channel A", parsed.entries[0].uploader)
    assertEquals("https://www.youtube.com/watch?v=vid2", parsed.entries[1].url)
    assertEquals(95, parsed.entries[1].durationSeconds)
  }

  @Test
  fun resolvesRelativeUrlsAndNestedPlaylists() {
    val json =
      """
      {
        "title": "Course",
        "entries": [
          {
            "title": "Module 1",
            "entries": [
              {"id": "l1", "title": "Lesson 1", "url": "/watch/lesson-1"},
              {"id": "l2", "title": "Lesson 2", "webpage_url": "https://example.org/watch/lesson-2"}
            ]
          }
        ]
      }
      """.trimIndent()

    val parsed = PlaylistJsonParser.parse("https://example.org/playlist/course", json)
    assertEquals(2, parsed.entries.size)
    assertEquals("https://example.org/watch/lesson-1", parsed.entries[0].url)
    assertEquals("https://example.org/watch/lesson-2", parsed.entries[1].url)
  }

  @Test
  fun parsesSingleVideoJsonFallbackWhenEntriesEmpty() {
    val json =
      """
      {
        "id": "abc",
        "title": "Solo Video",
        "webpage_url": "https://vimeo.com/12345",
        "duration": 180,
        "entries": []
      }
      """.trimIndent()

    val parsed = PlaylistJsonParser.parse("https://vimeo.com/12345", json)
    assertEquals(1, parsed.entries.size)
    assertEquals("Solo Video", parsed.entries.single().title)
    assertEquals("https://vimeo.com/12345", parsed.entries.single().url)
    assertTrue(parsed.entries.single().durationSeconds == 180)
  }
}

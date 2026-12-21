package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSearchSourceTest {

  @Test
  fun codec_normalizesInfersAndRoundTripsCustomSources() {
    assertEquals(
      "https://example.org/rss?q={query}",
      CustomSearchSourceCodec.normalizeTemplateUrl("example.org/rss?q={query}"),
    )
    assertNull(CustomSearchSourceCodec.normalizeTemplateUrl("javascript:alert(1)"))
    assertNull(CustomSearchSourceCodec.normalizeTemplateUrl("not a url"))

    assertEquals(CustomSourceType.RSS_FEED, CustomSearchSourceCodec.inferType("https://example.org/feed.xml"))
    assertEquals(CustomSourceType.RSS_FEED, CustomSearchSourceCodec.inferType("https://example.org/api/torznab?q={query}"))
    assertEquals(CustomSourceType.WEB_SEARCH, CustomSearchSourceCodec.inferType("https://example.org/search?q={query}"))

    assertEquals(
      "https://example.org/rss?q=made+in+abyss",
      CustomSearchSourceCodec.buildSearchUrl("https://example.org/rss?q={query}", "made in abyss"),
    )
    assertTrue(CustomSearchSourceCodec.hasQueryPlaceholder("https://example.org/s?q={query}"))
    assertFalse(CustomSearchSourceCodec.hasQueryPlaceholder("https://example.org/latest.rss"))

    val items =
      listOf(
        CustomSearchSource(
          id = "s1",
          name = "My Feed",
          urlTemplate = "https://example.org/rss?q={query}",
          type = CustomSourceType.RSS_FEED,
          enabled = true,
        ),
        CustomSearchSource(
          id = "s2",
          name = "PeerTube",
          urlTemplate = "https://sepiasearch.org/search?search={query}",
          type = CustomSourceType.WEB_SEARCH,
          enabled = false,
        ),
      )
    val decoded = CustomSearchSourceCodec.decode(CustomSearchSourceCodec.encode(items))
    assertEquals(items, decoded)
  }

  @Test
  fun rssParser_extractsRssItemsEnclosuresAndFiltersStaticFeed() {
    val rss =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
        <channel>
          <title>Open Cinema</title>
          <item>
            <title><![CDATA[Big Buck Bunny (2008) 1080p]]></title>
            <link>https://example.org/watch/bbb</link>
            <enclosure url="https://cdn.example.org/bbb.torrent" length="20480" type="application/x-bittorrent" />
            <media:thumbnail url="https://cdn.example.org/bbb.jpg" />
            <pubDate>Tue, 10 Apr 2008 12:00:00 GMT</pubDate>
          </item>
          <item>
            <title>Sintel Short Film</title>
            <link>https://example.org/watch/sintel</link>
            <enclosure url="https://cdn.example.org/sintel.mp4" length="52428800" type="video/mp4" />
            <pubDate>Thu, 30 Sep 2010 12:00:00 GMT</pubDate>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    val all = CustomRssSearchClient.parseFeedXml(rss, sourceName = "Open Cinema", query = "bunny", hasQueryPlaceholder = true)
    assertEquals(2, all.size)
    assertEquals("Big Buck Bunny (2008) 1080p", all[0].title)
    assertEquals("https://cdn.example.org/bbb.torrent", all[0].downloadUrl)
    assertEquals("TORRENT", all[0].categoryLabel)
    assertEquals("2008", all[0].year)
    assertEquals("https://cdn.example.org/bbb.jpg", all[0].thumbnailUrl)

    val filtered = CustomRssSearchClient.parseFeedXml(rss, sourceName = "Open Cinema", query = "sintel", hasQueryPlaceholder = false)
    assertEquals(1, filtered.size)
    assertEquals("Sintel Short Film", filtered[0].title)
    assertEquals("https://cdn.example.org/sintel.mp4", filtered[0].downloadUrl)
    assertEquals("Video", filtered[0].categoryLabel)
  }

  @Test
  fun rssParser_handlesAtomEntriesAndWebSearchShortcut() {
    val atom =
      """
      <feed xmlns="http://www.w3.org/2005/Atom">
        <entry>
          <title>Public Domain Classic</title>
          <link rel="enclosure" href="https://cdn.example.org/classic.mp4" />
          <updated>2025-05-01T10:00:00Z</updated>
        </entry>
      </feed>
      """.trimIndent()
    val parsed = CustomRssSearchClient.parseFeedXml(atom, sourceName = "Atom Feed")
    assertEquals(1, parsed.size)
    assertEquals("https://cdn.example.org/classic.mp4", parsed[0].downloadUrl)
    assertEquals("2025", parsed[0].year)

    val webSource =
      CustomSearchSource(
        id = "w1",
        name = "PeerTube",
        urlTemplate = "https://sepiasearch.org/search?search={query}",
        type = CustomSourceType.WEB_SEARCH,
      )
    val webResults = CustomRssSearchClient.search(webSource, "open movie")
    assertEquals(1, webResults.size)
    assertEquals("Web", webResults[0].categoryLabel)
    assertEquals("https://sepiasearch.org/search?search=open+movie", webResults[0].downloadUrl)
  }
}

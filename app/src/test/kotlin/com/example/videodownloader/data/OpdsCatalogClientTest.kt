package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpdsCatalogClientTest {

  @Test
  fun parseOpdsAtomFeedResolvesRelativeLinksAndPreferredFormat() {
    val xml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <feed xmlns="http://www.w3.org/2005/Atom" xmlns:dcterms="http://purl.org/dc/terms/">
        <entry>
          <id>urn:book:42</id>
          <title>Solaris &amp; Beyond</title>
          <author><name>Stanislaw Lem</name></author>
          <dcterms:language>en</dcterms:language>
          <dcterms:issued>1961-01-01</dcterms:issued>
          <link rel="http://opds-spec.org/image/thumbnail" type="image/jpeg" href="/covers/42.jpg"/>
          <link rel="http://opds-spec.org/acquisition" type="application/epub+zip" href="/books/42.epub"/>
          <link rel="http://opds-spec.org/acquisition" type="application/x-fictionbook+xml" href="/books/42.fb2"/>
          <link rel="alternate" type="text/html" href="/books/42.html"/>
        </entry>
        <entry>
          <id>urn:nav:next</id>
          <title>No Acquisition Link</title>
          <link rel="subsection" type="application/atom+xml" href="/opds/next"/>
        </entry>
      </feed>
      """.trimIndent()

    val epubPreferred = OpdsCatalogClient.parseOpdsAtomFeed(xml, "https://opds.example.org/catalog", BookFormat.EPUB)
    assertEquals(1, epubPreferred.size)
    assertEquals("Solaris & Beyond", epubPreferred[0].title)
    assertEquals("Stanislaw Lem", epubPreferred[0].author)
    assertEquals("1961", epubPreferred[0].year)
    assertEquals("EN", epubPreferred[0].language)
    assertEquals("https://opds.example.org/covers/42.jpg", epubPreferred[0].thumbnailUrl)
    assertEquals("${BookJsonParser.DIRECT_BOOK_DOC_PREFIX}https://opds.example.org/books/42.epub", epubPreferred[0].targetUrl)
    assertEquals("https://opds.example.org/books/42.html", epubPreferred[0].webUrl)
    assertEquals("OPDS", epubPreferred[0].sourceLabel)

    val fb2Preferred = OpdsCatalogClient.parseOpdsAtomFeed(xml, "https://opds.example.org/catalog", BookFormat.FB2)
    assertEquals(1, fb2Preferred.size)
    assertEquals("${BookJsonParser.DIRECT_BOOK_DOC_PREFIX}https://opds.example.org/books/42.fb2", fb2Preferred[0].targetUrl)
  }

  @Test
  fun parseRssAudiobookFeedAndChaptersExtractsEnclosures() {
    val rss =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
        <channel>
          <title>Moby Dick Audiobook</title>
          <itunes:author>Herman Melville</itunes:author>
          <itunes:image href="https://audio.example.org/cover.jpg"/>
          <item>
            <title>Chapter 1 - Loomings</title>
            <enclosure url="/audio/ch1.mp3" length="1024000" type="audio/mpeg"/>
            <itunes:duration>12:34</itunes:duration>
          </item>
          <item>
            <title>Chapter 2 - Carpet-Bag</title>
            <enclosure url="https://cdn.example.org/ch2.m4b" length="2048000" type="audio/mp4"/>
            <itunes:duration>754</itunes:duration>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    assertTrue(OpdsCatalogClient.isRssAudioUrl("https://audio.example.org/book.rss"))
    assertFalse(OpdsCatalogClient.isRssAudioUrl("https://example.org/article.html"))

    val feed = OpdsCatalogClient.parseRssAudiobookFeed(rss, "https://audio.example.org/feed.xml")
    assertNotNull(feed)
    assertTrue(feed!!.isAudiobook)
    assertEquals("Moby Dick Audiobook", feed.title)
    assertEquals("Herman Melville", feed.author)
    assertEquals("https://audio.example.org/cover.jpg", feed.thumbnailUrl)
    assertEquals("${OpdsCatalogClient.RSS_AUDIO_PREFIX}https://audio.example.org/feed.xml", feed.targetUrl)

    val chapters = OpdsCatalogClient.parseRssAudioChapters(rss, "https://audio.example.org/feed.xml")
    assertEquals(2, chapters.size)
    assertEquals(1, chapters[0].sectionNumber)
    assertEquals("https://audio.example.org/audio/ch1.mp3", chapters[0].downloadUrl)
    assertEquals(754, chapters[0].durationSeconds)
    assertEquals("MP3", chapters[0].formatLabel)
    assertEquals(2, chapters[1].sectionNumber)
    assertEquals("https://cdn.example.org/ch2.m4b", chapters[1].downloadUrl)
    assertEquals("M4B", chapters[1].formatLabel)
  }
}

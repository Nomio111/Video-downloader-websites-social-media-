package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/**
 * Pure-Kotlin OPDS 1.2 (Atom XML) catalog & RSS 2.0 audiobook/podcast feed parser and client.
 * Unlocks Standard Ebooks, Project Gutenberg OPDS, Calibre/Kavita/Komga, user-configured OPDS
 * catalogs (e.g. Flibusta OPDS mirrors), and direct RSS audiobook feeds.
 */
object OpdsCatalogClient {
  const val DEFAULT_OPDS_CATALOG_URL = "https://standardebooks.org/feeds/opds/all"
  const val RSS_AUDIO_PREFIX = "rssaudio://"
  private const val CONNECT_TIMEOUT_MS = 6_000
  private const val READ_TIMEOUT_MS = 10_000
  private const val USER_AGENT = "VideoDownloaderAndroid/1.9 (opds-client)"
  private val activeConnections = java.util.Collections.synchronizedSet(HashSet<HttpURLConnection>())

  private val entryRegex = Regex("""<entry\b[^>]*>(.*?)</entry>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val rssItemRegex = Regex("""<item\b[^>]*>(.*?)</item>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val linkTagRegex = Regex("""<link\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
  private val attrRegex = Regex("""([a-zA-Z0-9:_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

  fun cancelActiveRequests() {
    val snapshot = synchronized(activeConnections) { activeConnections.toList() }
    snapshot.forEach { runCatching { it.disconnect() } }
  }

  fun isRssAudioUrl(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.startsWith(RSS_AUDIO_PREFIX, ignoreCase = true)) return true
    val cleanPath = trimmed.substringBefore('?').substringBefore('#').lowercase(Locale.US)
    return (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) &&
      (cleanPath.endsWith(".rss") || cleanPath.endsWith("/rss") || cleanPath.endsWith(".xml") || cleanPath.contains("/feed"))
  }

  fun extractRssUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.startsWith(RSS_AUDIO_PREFIX, ignoreCase = true)) {
      return trimmed.substring(RSS_AUDIO_PREFIX.length).trim().takeIf(::isHttpUrl)
    }
    return trimmed.takeIf(::isRssAudioUrl)
  }

  fun searchCatalog(
    query: String,
    catalogUrl: String? = null,
    preferredFormat: BookFormat = BookFormat.EPUB,
  ): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()

    // If user pasted an RSS/podcast feed URL directly into the Books search bar, parse it as an audiobook!
    if (isRssAudioUrl(clean)) {
      val xml = fetchXmlText(clean) ?: return emptyList()
      val rssFeed = parseRssAudiobookFeed(xml, clean)
      if (rssFeed != null) return listOf(rssFeed)
    }

    val baseUrl = catalogUrl?.trim()?.takeIf(::isHttpUrl) ?: DEFAULT_OPDS_CATALOG_URL
    val rootXml = fetchXmlText(baseUrl) ?: return emptyList()

    val searchTemplate = extractOpenSearchTemplate(rootXml, baseUrl)
    val results =
      if (searchTemplate != null) {
        val searchUrl = searchTemplate.replace("{searchTerms}", URLEncoder.encode(clean, "UTF-8"))
        val searchXml = fetchXmlText(searchUrl)
        if (!searchXml.isNullOrBlank()) {
          parseOpdsAtomFeed(searchXml, searchUrl, preferredFormat)
        } else {
          emptyList()
        }
      } else {
        emptyList()
      }

    if (results.isNotEmpty()) return results

    // Fallback: filter entries in the feed XML itself by query tokens.
    val allEntries = parseOpdsAtomFeed(rootXml, baseUrl, preferredFormat)
    val tokens = clean.lowercase(Locale.US).split(Regex("""\s+""")).filter { it.length >= 2 }
    if (tokens.isEmpty()) return allEntries.take(20)
    return allEntries.filter { entry ->
      val hay = "${entry.title} ${entry.author.orEmpty()}".lowercase(Locale.US)
      tokens.all { hay.contains(it) }
    }.take(20)
  }

  fun fetchRssAudioChapters(feedUrl: String): List<AudiobookChapter> {
    val cleanUrl = extractRssUrl(feedUrl) ?: return emptyList()
    val xml = fetchXmlText(cleanUrl) ?: return emptyList()
    return parseRssAudioChapters(xml, cleanUrl)
  }

  fun parseOpdsAtomFeed(
    xmlText: String,
    baseUrl: String,
    preferredFormat: BookFormat = BookFormat.EPUB,
  ): List<BookSearchResult> {
    val results = mutableListOf<BookSearchResult>()
    for (match in entryRegex.findAll(xmlText)) {
      val block = match.groupValues[1]
      val title = extractTagText(block, "title")?.let(::decodeXmlEntities)?.trim()
        ?.takeIf { it.isNotEmpty() } ?: continue
      val entryId = extractTagText(block, "id")?.trim().orEmpty().ifEmpty { title }
      val author = extractAuthorName(block)?.let(::decodeXmlEntities)?.trim()?.takeIf { it.isNotEmpty() }
      val lang = extractTagText(block, "dcterms:language")?.trim()
        ?: extractTagText(block, "language")?.trim()
      val issued = extractTagText(block, "dcterms:issued")?.trim()?.take(4)
        ?: extractTagText(block, "published")?.trim()?.take(4)

      val links = parseLinks(block, baseUrl)
      val acqLinks = links.filter { it.rel.contains("opds-spec.org/acquisition") || it.isKnownBookMime() }
      val chosenAcq = pickBestAcquisitionLink(acqLinks, preferredFormat) ?: continue
      val coverUrl =
        links.firstOrNull {
          it.rel == "http://opds-spec.org/image" ||
            it.rel == "http://opds-spec.org/image/thumbnail" ||
            it.type.startsWith("image/")
        }?.href
      val webUrl =
        links.firstOrNull { it.rel == "alternate" && it.type.contains("html") }?.href
          ?: chosenAcq.href

      results +=
        BookSearchResult(
          id = "opds_${entryId.hashCode()}",
          title = title,
          author = author,
          year = issued?.takeIf { it.all(Char::isDigit) },
          language = lang?.uppercase(Locale.US),
          isManga = false,
          hasDownloadableChapters = false,
          thumbnailUrl = coverUrl,
          targetUrl = "${BookJsonParser.DIRECT_BOOK_DOC_PREFIX}${chosenAcq.href}",
          webUrl = webUrl,
          sourceLabel = "OPDS",
        )
    }
    return results
  }

  fun parseRssAudiobookFeed(xmlText: String, feedUrl: String): BookSearchResult? {
    val channelHeader = xmlText.substringBefore("<item", missingDelimiterValue = xmlText)
    val title = extractTagText(channelHeader, "title")?.let(::decodeXmlEntities)?.trim()
      ?.takeIf { it.isNotEmpty() } ?: return null
    val author =
      (extractTagText(channelHeader, "itunes:author") ?: extractTagText(channelHeader, "managingEditor"))
        ?.let(::decodeXmlEntities)?.trim()?.takeIf { it.isNotEmpty() }
    val imageUrl =
      attrRegex.findAll(channelHeader)
        .firstOrNull { it.groupValues[1].equals("href", true) && isHttpUrl(it.groupValues[2].ifEmpty { it.groupValues[3] }) }
        ?.let { it.groupValues[2].ifEmpty { it.groupValues[3] } }
        ?: extractTagText(channelHeader.substringAfter("<image", ""), "url")?.trim()?.takeIf(::isHttpUrl)
    val chapters = parseRssAudioChapters(xmlText, feedUrl)
    if (chapters.isEmpty()) return null
    return BookSearchResult(
      id = "rss_${feedUrl.hashCode()}",
      title = title,
      author = author,
      isManga = false,
      isAudiobook = true,
      hasDownloadableChapters = true,
      thumbnailUrl = imageUrl,
      targetUrl = "$RSS_AUDIO_PREFIX$feedUrl",
      webUrl = feedUrl,
      sourceLabel = "Podcast/RSS",
    )
  }

  fun parseRssAudioChapters(xmlText: String, baseUrl: String): List<AudiobookChapter> {
    val chapters = mutableListOf<AudiobookChapter>()
    rssItemRegex.findAll(xmlText).forEachIndexed { idx, match ->
      val block = match.groupValues[1]
      val enclosureAttrs =
        Regex("""<enclosure\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
          .find(block)
          ?.groupValues
          ?.getOrNull(1)
          ?.let(::parseAttrs)
          ?: return@forEachIndexed
      val rawUrl = enclosureAttrs["url"]?.let { resolveRelative(baseUrl, it) } ?: return@forEachIndexed
      val mime = enclosureAttrs["type"]?.lowercase(Locale.US).orEmpty()
      if (mime.isNotEmpty() && !mime.startsWith("audio/") && !mime.contains("octet-stream")) {
        return@forEachIndexed
      }
      val title = extractTagText(block, "title")?.let(::decodeXmlEntities)?.trim()
        ?.takeIf { it.isNotEmpty() } ?: "Part ${idx + 1}"
      val sizeBytes = enclosureAttrs["length"]?.toLongOrNull()?.takeIf { it > 0L }
      val duration = parseItunesDuration(extractTagText(block, "itunes:duration"))
      val ext =
        rawUrl.substringBefore('?').substringAfterLast('.', "mp3")
          .lowercase(Locale.US)
          .takeIf { it in setOf("mp3", "m4b", "m4a", "ogg", "opus", "flac") }
          ?: "mp3"
      chapters +=
        AudiobookChapter(
          id = "rss_ch_${idx}_${rawUrl.hashCode()}",
          sectionNumber = idx + 1,
          title = title,
          downloadUrl = rawUrl,
          durationSeconds = duration,
          formatLabel = ext.uppercase(Locale.US),
          sizeBytes = sizeBytes,
        )
    }
    return chapters
  }

  private fun extractOpenSearchTemplate(xmlText: String, baseUrl: String): String? {
    val links = parseLinks(xmlText.substringBefore("<entry", missingDelimiterValue = xmlText), baseUrl)
    val searchLink =
      links.firstOrNull {
        it.rel == "search" && it.href.contains("{searchTerms}")
      } ?: return null
    return searchLink.href
  }

  private data class AtomLink(val rel: String, val href: String, val type: String) {
    fun isKnownBookMime(): Boolean =
      type.contains("epub") ||
        type.contains("fictionbook") ||
        type.contains("fb2") ||
        type.contains("pdf") ||
        type.contains("comicbook") ||
        type.contains("cbz")
  }

  private fun parseLinks(block: String, baseUrl: String): List<AtomLink> =
    linkTagRegex.findAll(block).mapNotNull { m ->
      val attrs = parseAttrs(m.groupValues[1])
      val rawHref = attrs["href"]?.let(::decodeXmlEntities)?.trim() ?: return@mapNotNull null
      val resolvedHref = resolveRelative(baseUrl, rawHref) ?: return@mapNotNull null
      val rel = attrs["rel"]?.lowercase(Locale.US).orEmpty()
      val type = attrs["type"]?.lowercase(Locale.US).orEmpty()
      AtomLink(rel = rel, href = resolvedHref, type = type)
    }.toList()

  private fun pickBestAcquisitionLink(
    links: List<AtomLink>,
    preferredFormat: BookFormat,
  ): AtomLink? {
    if (links.isEmpty()) return null
    val order =
      when (preferredFormat) {
        BookFormat.FB2 -> listOf("fb2", "fictionbook", "epub", "pdf", "cbz")
        BookFormat.EPUB -> listOf("epub", "fb2", "fictionbook", "pdf", "cbz")
        BookFormat.PDF -> listOf("pdf", "epub", "fb2", "fictionbook", "cbz")
        BookFormat.CBZ -> listOf("cbz", "comicbook", "pdf", "epub", "fb2")
      }
    for (token in order) {
      links.firstOrNull {
        it.type.contains(token) || it.href.lowercase(Locale.US).contains(".$token")
      }?.let { return it }
    }
    return links.firstOrNull()
  }

  private fun parseAttrs(raw: String): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    for (m in attrRegex.findAll(raw)) {
      val key = m.groupValues[1].lowercase(Locale.US)
      val value = m.groupValues[2].ifEmpty { m.groupValues[3] }
      map[key] = value
    }
    return map
  }

  private fun extractAuthorName(block: String): String? {
    val authorBlock =
      Regex("""<author\b[^>]*>(.*?)</author>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        .find(block)
        ?.groupValues
        ?.getOrNull(1)
        ?: return extractTagText(block, "dc:creator")
    return extractTagText(authorBlock, "name") ?: extractTagText(block, "dc:creator")
  }

  private fun extractTagText(block: String, tagName: String): String? {
    val regex =
      Regex(
        """<${Regex.escape(tagName)}\b[^>]*>(.*?)</${Regex.escape(tagName)}>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
      )
    val raw = regex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: return null
    return raw
      .removePrefix("<![CDATA[")
      .removeSuffix("]]>")
      .replace(Regex("""<[^>]+>"""), "")
      .trim()
      .takeIf { it.isNotEmpty() }
  }

  private fun decodeXmlEntities(text: String): String =
    text
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&apos;", "'")
      .replace("&#39;", "'")

  private fun parseItunesDuration(raw: String?): Int? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (text.contains(':')) {
      val parts = text.split(':').mapNotNull { it.trim().toIntOrNull() }
      return when (parts.size) {
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        2 -> parts[0] * 60 + parts[1]
        else -> null
      }?.takeIf { it > 0 }
    }
    return text.toIntOrNull()?.takeIf { it > 0 }
  }

  private fun resolveRelative(baseUrl: String, relative: String): String? =
    runCatching { URI(baseUrl).resolve(relative.trim()).toString() }
      .getOrNull()
      ?.takeIf(::isHttpUrl)

  private fun isHttpUrl(url: String?): Boolean =
    runCatching {
      val uri = URI(url ?: return false)
      (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

  private fun fetchXmlText(urlStr: String): String? =
    runCatching {
      val conn =
        NetworkProxyHelper.openConnection(urlStr).apply {
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = READ_TIMEOUT_MS
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", USER_AGENT)
          setRequestProperty("Accept", "application/atom+xml, application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
        }
      activeConnections.add(conn)
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        activeConnections.remove(conn)
        conn.disconnect()
      }
    }.getOrNull()
}

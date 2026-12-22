package com.example.videodownloader.data

import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

enum class CustomSourceType(val code: String) {
  RSS_FEED("rss"),
  WEB_SEARCH("web");

  companion object {
    fun fromCode(code: String?): CustomSourceType =
      entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RSS_FEED
  }
}

data class CustomSearchSource(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val urlTemplate: String,
  val type: CustomSourceType = CustomSourceType.RSS_FEED,
  val enabled: Boolean = true,
)

/** Encodes, decodes, normalizes, and resolves user-configured Custom Search / RSS sources. */
object CustomSearchSourceCodec {
  val PRESET_SOURCES: List<CustomSearchSource> =
    listOf(
      CustomSearchSource(
        id = "preset-archive-movies-rss",
        name = "Archive.org Movies (RSS)",
        urlTemplate = "https://archive.org/services/collection-rss.php?collection=feature_films",
        type = CustomSourceType.RSS_FEED,
        enabled = true,
      ),
      CustomSearchSource(
        id = "preset-archive-cartoons-rss",
        name = "Archive.org Cartoons (RSS)",
        urlTemplate = "https://archive.org/services/collection-rss.php?collection=classic_cartoons",
        type = CustomSourceType.RSS_FEED,
        enabled = true,
      ),
      CustomSearchSource(
        id = "preset-archive-opensource-movies-rss",
        name = "Archive.org Open Movies (RSS)",
        urlTemplate = "https://archive.org/services/collection-rss.php?collection=opensource_movies",
        type = CustomSourceType.RSS_FEED,
        enabled = true,
      ),
      CustomSearchSource(
        id = "preset-public-domain-torrents",
        name = "Public Domain Torrents",
        urlTemplate = "https://www.publicdomaintorrents.info/nshowcat.html?category=ALL",
        type = CustomSourceType.WEB_SEARCH,
        enabled = true,
      ),
      CustomSearchSource(
        id = "preset-public-domain-torrents-animation",
        name = "PD Torrents: Animation",
        urlTemplate = "https://www.publicdomaintorrents.info/nshowcat.html?category=Animation",
        type = CustomSourceType.WEB_SEARCH,
        enabled = true,
      ),
      CustomSearchSource(
        id = "preset-peertube-search",
        name = "PeerTube (SepiaSearch)",
        urlTemplate = "https://sepiasearch.org/search?search={query}",
        type = CustomSourceType.WEB_SEARCH,
        enabled = true,
      ),
    )

  fun normalizeTemplateUrl(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val withScheme =
      if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        trimmed
      } else {
        "https://$trimmed"
      }
    // Temporarily swap placeholders so URI validation accepts {query} / %s cleanly.
    val validationProbe = withScheme.replace("{query}", "test").replace("%s", "test")
    val uri = runCatching { URI(validationProbe) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase(Locale.US)
    val host = uri.host
    if ((scheme != "http" && scheme != "https") || host.isNullOrBlank() || '.' !in host) {
      return null
    }
    return withScheme
  }

  fun inferType(normalizedUrl: String): CustomSourceType {
    val lower = normalizedUrl.lowercase(Locale.US)
    val looksLikeFeed =
      lower.contains("rss") ||
        lower.contains("atom") ||
        lower.contains("torznab") ||
        lower.contains("/feed") ||
        lower.substringBefore('?').endsWith(".xml") ||
        lower.substringBefore('?').endsWith(".rss") ||
        lower.substringBefore('?').endsWith(".atom")
    return if (looksLikeFeed) CustomSourceType.RSS_FEED else CustomSourceType.WEB_SEARCH
  }

  fun hasQueryPlaceholder(template: String): Boolean =
    template.contains("{query}", ignoreCase = true) || template.contains("%s")

  fun buildSearchUrl(template: String, query: String): String {
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    return when {
      template.contains("{query}", ignoreCase = true) ->
        template.replace(Regex("\\{query\\}", RegexOption.IGNORE_CASE), encoded)
      template.contains("%s") -> template.replace("%s", encoded)
      else -> template
    }
  }

  fun deriveName(rawName: String?, normalizedUrl: String): String {
    val clean = rawName?.trim().orEmpty()
    if (clean.isNotEmpty()) return clean
    val probe = normalizedUrl.replace("{query}", "q").replace("%s", "q")
    return runCatching { URI(probe).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() }
      ?: "Custom"
  }

  fun encode(entries: List<CustomSearchSource>): String =
    entries.joinToString("\n") { entry ->
      val id = sanitize(entry.id)
      val name = sanitize(entry.name)
      val url = sanitize(entry.urlTemplate)
      "$id\t$name\t$url\t${entry.type.code}\t${entry.enabled}"
    }

  fun decode(raw: String?): List<CustomSearchSource> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw
      .lineSequence()
      .mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t', limit = 5)
        if (parts.size < 3) return@mapNotNull null
        val id = parts[0].trim().ifEmpty { UUID.randomUUID().toString() }
        val url = normalizeTemplateUrl(parts[2]) ?: return@mapNotNull null
        val name = deriveName(parts[1], url)
        val type = parts.getOrNull(3)?.let { CustomSourceType.fromCode(it) } ?: inferType(url)
        val enabled = parts.getOrNull(4)?.toBooleanStrictOrNull() ?: true
        CustomSearchSource(id = id, name = name, urlTemplate = url, type = type, enabled = enabled)
      }
      .distinctBy { it.urlTemplate.lowercase(Locale.US) }
      .toList()
  }

  private fun sanitize(value: String): String =
    value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}

/** Fetches and parses user-configured RSS / Atom / Torznab feeds or creates Web Search shortcuts. */
object CustomRssSearchClient {
  private const val CONNECT_TIMEOUT_MS = 10_000
  private const val READ_TIMEOUT_MS = 12_000
  private const val USER_AGENT = "VideoDownloaderAndroid/2.3"

  private val rssItemRegex = Regex("<item\\b[^>]*>(.*?)</item>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val atomEntryRegex = Regex("<entry\\b[^>]*>(.*?)</entry>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val enclosureRegex = Regex("<enclosure\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
  private val atomLinkRegex = Regex("<link\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
  private val mediaThumbRegex = Regex("<media:(?:thumbnail|content)\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
  private val yearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

  fun search(source: CustomSearchSource, query: String): List<CinemaSearchResult> {
    val trimmed = query.trim()
    val targetUrl = CustomSearchSourceCodec.buildSearchUrl(source.urlTemplate, trimmed)
    if (source.type == CustomSourceType.WEB_SEARCH) {
      return listOf(
        CinemaSearchResult(
          id = "custom_web_${source.id}_${trimmed.hashCode()}",
          title = if (trimmed.isNotEmpty()) "${source.name}: $trimmed" else source.name,
          author = source.name,
          categoryLabel = "Web",
          downloadUrl = targetUrl,
          sourceLabel = source.name,
        ),
      )
    }

    val xml = fetchFeedXml(targetUrl) ?: return emptyList()
    return parseFeedXml(
      xml = xml,
      sourceName = source.name,
      query = trimmed,
      hasQueryPlaceholder = CustomSearchSourceCodec.hasQueryPlaceholder(source.urlTemplate),
    )
  }

  fun parseFeedXml(
    xml: String,
    sourceName: String,
    query: String = "",
    hasQueryPlaceholder: Boolean = true,
    maxResults: Int = 25,
  ): List<CinemaSearchResult> {
    val rawBlocks =
      rssItemRegex.findAll(xml).map { it.groupValues[1] }.toList()
        .ifEmpty { atomEntryRegex.findAll(xml).map { it.groupValues[1] }.toList() }
    if (rawBlocks.isEmpty()) return emptyList()

    val tokens =
      if (!hasQueryPlaceholder && query.isNotBlank()) {
        query.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.length >= 2 }
      } else {
        emptyList()
      }

    val results = mutableListOf<CinemaSearchResult>()
    for ((idx, block) in rawBlocks.withIndex()) {
      val title = decodeXmlText(extractTag(block, "title")).ifBlank { continue }
      val description = decodeXmlText(extractTag(block, "description") ?: extractTag(block, "summary"))

      if (tokens.isNotEmpty()) {
        val haystack = "$title $description".lowercase(Locale.ROOT)
        if (tokens.none { haystack.contains(it) }) continue
      }

      val enclosureAttrs = enclosureRegex.find(block)?.groupValues?.getOrNull(1)
      val enclosureUrl = enclosureAttrs?.let { extractAttr(it, "url") }
      val enclosureType = enclosureAttrs?.let { extractAttr(it, "type") }
      val enclosureLen = enclosureAttrs?.let { extractAttr(it, "length")?.toLongOrNull() }

      val linkText =
        decodeXmlText(extractTag(block, "link"))
          .ifBlank { extractBestAtomLink(block).orEmpty() }
      val downloadUrl =
        enclosureUrl?.takeIf { it.startsWith("http", ignoreCase = true) || it.startsWith("magnet:", ignoreCase = true) }
          ?: linkText.takeIf { it.startsWith("http", ignoreCase = true) || it.startsWith("magnet:", ignoreCase = true) }
          ?: continue

      val thumbUrl =
        mediaThumbRegex.findAll(block)
          .mapNotNull { m -> extractAttr(m.groupValues[1], "url") }
          .firstOrNull { it.startsWith("http", ignoreCase = true) }

      val pubDate = decodeXmlText(extractTag(block, "pubDate") ?: extractTag(block, "updated"))
      val year = yearRegex.find(pubDate)?.groupValues?.getOrNull(1)
      val category =
        decodeXmlText(extractTag(block, "category")).ifBlank {
          when {
            downloadUrl.endsWith(".torrent", ignoreCase = true) || enclosureType?.contains("bittorrent", true) == true -> "TORRENT"
            enclosureType?.startsWith("audio/", ignoreCase = true) == true -> "Audio"
            enclosureType?.startsWith("video/", ignoreCase = true) == true -> "Video"
            else -> "RSS"
          }
        }
      val sizeLabel = enclosureLen?.takeIf { it > 0L }?.let { formatFileSize(it) }

      results +=
        CinemaSearchResult(
          id = "custom_rss_${sourceName.hashCode()}_${downloadUrl.hashCode()}_$idx",
          title = title,
          author = sizeLabel ?: sourceName,
          categoryLabel = category,
          year = year,
          thumbnailUrl = thumbUrl,
          downloadUrl = downloadUrl,
          sourceLabel = sourceName,
        )
      if (results.size >= maxResults) break
    }
    return results
  }

  private fun fetchFeedXml(url: String): String? {
    val conn = NetworkProxyHelper.openConnection(url)
    return try {
      conn.connectTimeout = CONNECT_TIMEOUT_MS
      conn.readTimeout = READ_TIMEOUT_MS
      conn.instanceFollowRedirects = true
      conn.setRequestProperty("User-Agent", USER_AGENT)
      conn.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
      val code = conn.responseCode
      if (code !in 200..299) return null
      conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
        val sb = StringBuilder()
        val buf = CharArray(8192)
        var total = 0
        while (total < 1_500_000) {
          val n = reader.read(buf)
          if (n <= 0) break
          sb.append(buf, 0, n)
          total += n
        }
        sb.toString()
      }
    } catch (_: Throwable) {
      null
    } finally {
      conn.disconnect()
    }
  }

  private fun extractTag(block: String, tagName: String): String? {
    val regex = Regex("<$tagName\\b[^>]*>(.*?)</$tagName>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    return regex.find(block)?.groupValues?.getOrNull(1)
  }

  private fun extractAttr(attrs: String, attrName: String): String? {
    val regex = Regex("""\b$attrName\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    val match = regex.find(attrs) ?: return null
    val raw = match.groupValues[1].ifEmpty { match.groupValues[2] }
    return decodeXmlText(raw).takeIf { it.isNotBlank() }
  }

  private fun extractBestAtomLink(block: String): String? {
    val links = atomLinkRegex.findAll(block).map { it.groupValues[1] }.toList()
    val enclosure =
      links.firstOrNull { extractAttr(it, "rel").equals("enclosure", ignoreCase = true) }
        ?.let { extractAttr(it, "href") }
    if (enclosure != null) return enclosure
    return links.firstNotNullOfOrNull { extractAttr(it, "href") }
  }

  private fun decodeXmlText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val noCdata = raw.replace("<![CDATA[", "").replace("]]>", "")
    val noTags = noCdata.replace(Regex("<[^>]+>"), " ")
    return noTags
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace(Regex("\\s+"), " ")
      .trim()
  }
}

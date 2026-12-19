package com.example.videodownloader.ui.browser

import java.net.URI
import java.util.Locale

/** JavaScript collector and pure-Kotlin detector for episode/series links on web pages. */
object EpisodeLinkExtractor {
  private const val MAX_RESULTS = 100

  val extractionScript: String =
    """
    (function() {
      var out = [];
      var seen = {};
      function scanDoc(doc, baseUri) {
        if (!doc) return;
        var anchors = doc.querySelectorAll('a[href]');
        for (var i = 0; i < anchors.length && out.length < 400; i++) {
          var a = anchors[i];
          var raw = a.getAttribute('href') || '';
          if (!raw || raw.charAt(0) === '#' || /^javascript:/i.test(raw)) continue;
          try {
            var resolved = new URL(raw, baseUri || window.location.href).href;
            if ((resolved.indexOf('http://') === 0 || resolved.indexOf('https://') === 0) && !seen[resolved]) {
              seen[resolved] = true;
              var text = (a.innerText || a.textContent || a.getAttribute('title') || '').trim().replace(/\s+/g, ' ').slice(0, 80);
              out.push({ href: resolved, text: text });
            }
          } catch (e) {}
        }
      }
      scanDoc(document, window.location.href);
      var frames = document.querySelectorAll('iframe');
      for (var f = 0; f < frames.length; f++) {
        try {
          var fdoc = frames[f].contentDocument;
          if (fdoc) scanDoc(fdoc, frames[f].src || window.location.href);
        } catch (e) {}
      }
      return JSON.stringify(out);
    })();
    """.trimIndent()

  private val episodeKeywordRegex =
    Regex(
      """(?i)(?:^|[\s/_.\-?&=])(?:episode|ep|seriya|seria|season|серия|серии|эпизод|выпуск|сезон)(?:$|[\s/_.\-?&=0-9])|s\d{1,2}e\d{1,3}|/\d+[-_]?seriya""",
    )

  private val ignoredPathRegex =
    Regex(
      """(?i)(?:/login|/signin|/signup|/register|/privacy|/terms|/cookie|/share|/comment|/profile|/account|/help|/about|/contact|/donate|/tag/|/category/|/genre/|\.(?:jpg|jpeg|png|webp|gif|svg|css|js|pdf|zip)$)""",
    )

  private val ignoredHosts =
    setOf(
      "t.me",
      "telegram.me",
      "facebook.com",
      "twitter.com",
      "x.com",
      "instagram.com",
      "play.google.com",
      "apps.apple.com",
    )

  private val trailingNumberTemplateRegex = Regex("""^(.*?)(\d+)(.*)$""")

  private data class RawLink(val url: String, val text: String, val uri: URI)

  fun extractEpisodeLinks(
    rawJsResult: String?,
    pageUrl: String?,
  ): List<String> {
    val json = unwrapJsString(rawJsResult) ?: return emptyList()
    val rawLinks = parseLinkArray(json)
    if (rawLinks.isEmpty()) return emptyList()

    val pageNormalized = pageUrl?.substringBefore('#')?.trimEnd('/')?.lowercase(Locale.US)
    val pageHost = pageUrl?.let { runCatching { URI(it).host?.lowercase(Locale.US)?.removePrefix("www.") }.getOrNull() }

    val candidates =
      rawLinks.mapNotNull { (href, text) ->
        val cleanUrl = href.substringBefore('#').trim()
        val uri = runCatching { URI(cleanUrl) }.getOrNull() ?: return@mapNotNull null
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return@mapNotNull null
        if (scheme != "http" && scheme != "https") return@mapNotNull null
        val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return@mapNotNull null
        if (ignoredHosts.any { host == it || host.endsWith(".$it") }) return@mapNotNull null
        if (cleanUrl.trimEnd('/').lowercase(Locale.US) == pageNormalized) return@mapNotNull null
        if (ignoredPathRegex.containsMatchIn(uri.rawPath.orEmpty())) return@mapNotNull null
        RawLink(url = cleanUrl, text = text, uri = uri)
      }

    if (candidates.isEmpty()) return emptyList()

    val result = LinkedHashSet<String>()

    // Strategy 1: explicit episode/series keywords in URL or anchor text (same host when known).
    candidates.forEach { item ->
      val itemHost = item.uri.host?.lowercase(Locale.US)?.removePrefix("www.")
      if (pageHost != null && itemHost != null && itemHost != pageHost && !itemHost.endsWith(".$pageHost")) {
        return@forEach
      }
      val haystack = "${item.uri.rawPath.orEmpty()}?${item.uri.rawQuery.orEmpty()} ${item.text}"
      if (episodeKeywordRegex.containsMatchIn(haystack)) {
        result.add(item.url)
      }
    }

    // Strategy 2: numbered sibling clusters (e.g. /watch/1, /watch/2, /watch/3 or ?ep=1, ?ep=2, ?ep=3).
    val grouped = LinkedHashMap<String, MutableList<Pair<Int, String>>>()
    candidates.forEach { item ->
      val pathAndQuery = "${item.uri.rawPath.orEmpty()}${item.uri.rawQuery?.let { "?$it" }.orEmpty()}"
      val match = trailingNumberTemplateRegex.matchEntire(pathAndQuery) ?: return@forEach
      val num = match.groupValues[2].toIntOrNull() ?: return@forEach
      val host = item.uri.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return@forEach
      if (pageHost != null && host != pageHost) return@forEach
      val key = "$host|${match.groupValues[1]}|${match.groupValues[3]}"
      grouped.getOrPut(key) { mutableListOf() }.add(num to item.url)
    }

    grouped.values
      .filter { list -> list.map { it.first }.distinct().size >= 3 }
      .maxByOrNull { it.size }
      ?.sortedBy { it.first }
      ?.forEach { (_, url) -> result.add(url) }

    return result.take(MAX_RESULTS)
  }

  private fun unwrapJsString(raw: String?): String? {
    val trimmed = raw?.trim() ?: return null
    if (trimmed.isEmpty() || trimmed == "null" || trimmed == "undefined") return null
    return if (trimmed.startsWith('"') && trimmed.endsWith('"') && trimmed.length >= 2) {
      buildString {
        var i = 1
        while (i < trimmed.length - 1) {
          val ch = trimmed[i]
          if (ch == '\\' && i + 1 < trimmed.length - 1) {
            val next = trimmed[i + 1]
            when (next) {
              '"' -> append('"')
              '\\' -> append('\\')
              '/' -> append('/')
              'n' -> append('\n')
              'r' -> append('\r')
              't' -> append('\t')
              'u' -> {
                if (i + 5 < trimmed.length - 1) {
                  val hex = trimmed.substring(i + 2, i + 6)
                  hex.toIntOrNull(16)?.let { append(it.toChar()) }
                  i += 4
                }
              }
              else -> append(next)
            }
            i += 2
          } else {
            append(ch)
            i++
          }
        }
      }
    } else {
      trimmed
    }
  }

  private val objectPairRegex =
    Regex("""\{\s*"href"\s*:\s*"((?:\\.|[^"\\])*)"\s*,\s*"text"\s*:\s*"((?:\\.|[^"\\])*)"\s*\}""")

  private fun parseLinkArray(json: String): List<Pair<String, String>> =
    objectPairRegex
      .findAll(json)
      .map { m ->
        unescapeJson(m.groupValues[1]) to unescapeJson(m.groupValues[2])
      }
      .toList()

  private fun unescapeJson(raw: String): String =
    buildString(raw.length) {
      var i = 0
      while (i < raw.length) {
        val ch = raw[i]
        if (ch == '\\' && i + 1 < raw.length) {
          val next = raw[i + 1]
          when (next) {
            '"' -> append('"')
            '\\' -> append('\\')
            '/' -> append('/')
            'n' -> append(' ')
            'r' -> append(' ')
            't' -> append(' ')
            'u' -> {
              if (i + 5 < raw.length) {
                raw.substring(i + 2, i + 6).toIntOrNull(16)?.let { append(it.toChar()) }
                i += 4
              }
            }
            else -> append(next)
          }
          i += 2
        } else {
          append(ch)
          i++
        }
      }
    }
}

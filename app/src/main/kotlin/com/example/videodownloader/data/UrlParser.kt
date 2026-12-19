package com.example.videodownloader.data

import java.net.URI
import java.net.URLEncoder

/** Extracts, normalizes, and validates HTTP/HTTPS URLs and browser address bar queries. */
object UrlParser {
  private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
  private val schemePrefixRegex = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:""")
  private val hostLikeRegex =
    Regex("""^(?:localhost|(?:[a-zA-Z0-9-]+\.)+[a-zA-Z0-9-]{2,})(?::\d{1,5})?(?:[/?#].*)?$""")
  private val ipv4LikeRegex =
    Regex("""^\d{1,3}(?:\.\d{1,3}){3}(?::\d{1,5})?(?:[/?#].*)?$""")

  fun extractUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = urlRegex.find(text) ?: return null
    val candidate = match.value.trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}', '>')
    return validateHttpUrl(candidate)
  }

  /**
   * Normalizes user-entered URLs, adding a default scheme for bare domain inputs like
   * `vimeo.com/123` while rejecting plain prose or non-HTTP schemes like `ftp://`.
   */
  fun normalizeUserUrl(text: String?): String? {
    val trimmed = text?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    Regex("""^spotify:(track|album|playlist):([A-Za-z0-9]{10,40})$""", RegexOption.IGNORE_CASE)
      .matchEntire(trimmed)
      ?.let { match ->
        val kind = match.groupValues[1].lowercase()
        val id = match.groupValues[2]
        return "https://open.spotify.com/$kind/$id"
      }
    extractUrl(trimmed)?.let { return it }

    if (trimmed.any { it.isWhitespace() }) return null
    if (!hostLikeRegex.matches(trimmed) && !ipv4LikeRegex.matches(trimmed)) {
      return null
    }

    val defaultScheme =
      if (isLocalOrPrivateHost(trimmed)) {
        "http://"
      } else {
        "https://"
      }
    return validateHttpUrl("$defaultScheme$trimmed")
  }

  private val trackingQueryKeys =
    setOf(
      "si",
      "fbclid",
      "gclid",
      "yclid",
      "igshid",
      "igsh",
      "ref_src",
      "mc_cid",
      "mc_eid",
      "mkt_tok",
      "_hsenc",
      "_hsmi",
      "spm",
      "feature",
    )

  /** Removes common tracking parameters (`utm_*`, `si`, `fbclid`, `yclid`, etc.) while keeping media params. */
  fun stripTrackingParameters(url: String): String {
    val trimmed = url.trim()
    val hashIdx = trimmed.indexOf('#')
    val beforeHash = if (hashIdx >= 0) trimmed.substring(0, hashIdx) else trimmed
    val fragment = if (hashIdx >= 0) trimmed.substring(hashIdx) else ""
    val qIdx = beforeHash.indexOf('?')
    if (qIdx < 0) return trimmed

    val base = beforeHash.substring(0, qIdx)
    val rawQuery = beforeHash.substring(qIdx + 1)
    if (rawQuery.isBlank()) return "$base$fragment"

    val kept =
      rawQuery
        .split('&')
        .filter { part ->
          if (part.isBlank()) return@filter false
          val key = part.substringBefore('=').lowercase()
          !key.startsWith("utm_") && key !in trackingQueryKeys
        }
    return if (kept.isEmpty()) {
      "$base$fragment"
    } else {
      "$base?${kept.joinToString("&")}$fragment"
    }
  }

  /** Extracts and deduplicates all HTTP(S) or domain-like URLs from multi-line text for batch queueing. */
  fun extractBatchUrls(
    rawText: String?,
    stripTracking: Boolean = true,
  ): List<String> {
    if (rawText.isNullOrBlank()) return emptyList()
    val result = LinkedHashSet<String>()
    rawText
      .lineSequence()
      .flatMap { line -> line.splitToSequence(Regex("""[\s,;]+""")) }
      .forEach { token ->
        val cleanToken = token.trim().trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}', '>')
        val normalized = normalizeUserUrl(cleanToken) ?: return@forEach
        val finalUrl = if (stripTracking) stripTrackingParameters(normalized) else normalized
        result.add(finalUrl)
      }
    return result.toList()
  }

  /** Converts browser omnibox input into either a valid HTTP/HTTPS URL or a web search URL. */
  fun resolveBrowserInput(
    input: String?,
    searchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  ): String? {
    val trimmed = input?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    normalizeUserUrl(trimmed)?.let { return it }
    if (schemePrefixRegex.containsMatchIn(trimmed) && !trimmed.contains(' ')) {
      return null
    }

    val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
    return "${searchEngine.queryUrlPrefix}$encodedQuery"
  }

  /** Returns true when the URL clearly points to a playlist/set/channel rather than one video. */
  fun isPurePlaylistUrl(url: String?): Boolean {
    val uri = runCatching { URI(url?.trim() ?: return false) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path?.lowercase().orEmpty()
    val query = uri.rawQuery?.lowercase().orEmpty()

    if ((host == "youtube.com" || host.endsWith(".youtube.com")) && path == "/playlist") {
      return query.contains("list=")
    }
    if (path.contains("/playlist/") || path.endsWith("/playlist")) return true
    if (path.contains("/plst/")) return true
    if (path.contains("/showcase/")) return true
    if (host.contains("soundcloud.com") && path.contains("/sets/")) return true
    if (host == "open.spotify.com" && (path.contains("/album/") || path.contains("/playlist/"))) {
      return true
    }
    if (host.contains("deezer.com") && (path.contains("/album/") || path.contains("/playlist/"))) {
      return true
    }
    if (host.endsWith(".bandcamp.com") && path.contains("/album/")) {
      return true
    }
    if (host.contains("music.yandex.") && (path.contains("/album/") || path.contains("/playlists/"))) {
      return true
    }
    if ((host == "youtube.com" || host.endsWith(".youtube.com")) &&
      (path.endsWith("/videos") || path.endsWith("/playlists") || path.endsWith("/streams"))
    ) {
      return true
    }
    return false
  }

  /** Returns true when a URL is either a playlist URL or a video link containing a playlist reference. */
  fun hasPlaylistHint(url: String?): Boolean {
    if (isPurePlaylistUrl(url)) return true
    val uri = runCatching { URI(url?.trim() ?: return false) }.getOrNull() ?: return false
    val path = uri.path?.lowercase().orEmpty()
    val query = uri.rawQuery?.lowercase().orEmpty()
    return Regex("""(?:^|&)list=[^&]+""").containsMatchIn(query) ||
      path.contains("playlist") ||
      path.contains("/sets/") ||
      path.contains("/album") ||
      path.contains("/playlists/")
  }

  private fun validateHttpUrl(candidate: String): String? =
    runCatching {
      val uri = URI(candidate)
      val scheme = uri.scheme?.lowercase()
      if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
        candidate
      } else {
        null
      }
    }.getOrNull()

  private fun isLocalOrPrivateHost(hostAndPath: String): Boolean {
    val host = hostAndPath.substringBefore('/').substringBefore('?').substringBefore(':').lowercase()
    return host == "localhost" ||
      host.startsWith("127.") ||
      host.startsWith("10.") ||
      host.startsWith("192.168.")
  }
}

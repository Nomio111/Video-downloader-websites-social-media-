package com.example.videodownloader.data

import java.net.URI

/** Builds Netscape-format cookies.txt content from captured WebView cookies and optional file cookies. */
object NetscapeCookieFormatter {
  private const val HEADER = "# Netscape HTTP Cookie File"
  private const val ONE_YEAR_SECONDS = 365L * 24L * 60L * 60L

  fun buildMergedCookiesTxt(
    cookiesByUrl: Map<String, String>,
    existingCookiesTxt: String? = null,
    nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
  ): String? {
    val lines = mutableListOf<String>()
    val existingLines =
      existingCookiesTxt
        ?.lineSequence()
        ?.map { it.trimEnd('\r') }
        ?.filter { it.isNotBlank() && !it.startsWith("# Netscape", ignoreCase = true) }
        ?.toList()
        .orEmpty()
    lines.addAll(existingLines)

    val expiry = (nowEpochSeconds + ONE_YEAR_SECONDS).coerceAtLeast(1L)
    val seenEntries = HashSet<String>()

    for ((url, rawCookieHeader) in cookiesByUrl) {
      if (rawCookieHeader.isBlank()) continue
      val host = runCatching { URI(url).host }.getOrNull()?.trim()?.lowercase() ?: continue
      if (host.isEmpty()) continue

      rawCookieHeader.split(';').forEach { pair ->
        val trimmedPair = pair.trim()
        val eqIdx = trimmedPair.indexOf('=')
        if (eqIdx <= 0) return@forEach

        val name = sanitizeField(trimmedPair.substring(0, eqIdx).trim())
        val value = sanitizeField(trimmedPair.substring(eqIdx + 1).trim())
        if (name.isEmpty()) return@forEach

        val isSecurePrefixed =
          name.startsWith("__Secure-", ignoreCase = true) ||
            name.startsWith("__Host-", ignoreCase = true)
        val secureFlag = if (isSecurePrefixed) "TRUE" else "FALSE"

        val key = "$host\t$name"
        if (seenEntries.add(key)) {
          lines += "$host\tFALSE\t/\t$secureFlag\t$expiry\t$name\t$value"
        }

        val wildcardDomain = parentWildcardDomain(host, name)
        if (wildcardDomain != null && seenEntries.add("$wildcardDomain\t$name")) {
          lines += "$wildcardDomain\tTRUE\t/\t$secureFlag\t$expiry\t$name\t$value"
        }
      }
    }

    if (lines.isEmpty()) return null
    return buildString {
      appendLine(HEADER)
      lines.forEach { appendLine(it) }
    }
  }

  /** Returns candidate URLs to query in Android CookieManager for a given media or video URL. */
  fun cookieLookupUrls(targetUrl: String): List<String> {
    val trimmed = targetUrl.trim()
    if (trimmed.isEmpty()) return emptyList()
    val result = linkedSetOf<String>()
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
      result += trimmed
    }
    val uri = runCatching { URI(trimmed) }.getOrNull()
    val host = uri?.host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    if (host != null) {
      result += "https://$host/"
      val stripped = stripSubdomainPrefix(host)
      if (stripped != host) {
        result += "https://$stripped/"
      }
    }
    if (isYouTubeTarget(trimmed)) {
      result += "https://www.youtube.com/"
      result += "https://m.youtube.com/"
      result += "https://youtube.com/"
      result += "https://music.youtube.com/"
      result += "https://accounts.google.com/"
    } else if (host != null && (host == "vk.com" || host.endsWith(".vk.com") || host == "vkvideo.ru" || host.endsWith(".vkvideo.ru"))) {
      result += "https://vk.com/"
      result += "https://vkvideo.ru/"
    } else if (host != null && (host == "rutube.ru" || host.endsWith(".rutube.ru"))) {
      result += "https://rutube.ru/"
    }
    return result.toList()
  }

  private fun parentWildcardDomain(host: String, cookieName: String): String? {
    if (cookieName.startsWith("__Host-", ignoreCase = true)) return null
    val base = stripSubdomainPrefix(host)
    if (base == host || !base.contains('.')) return null
    return ".$base"
  }

  private fun stripSubdomainPrefix(host: String): String =
    when {
      host.startsWith("www.") -> host.removePrefix("www.")
      host.startsWith("m.") -> host.removePrefix("m.")
      host.startsWith("music.") -> host.removePrefix("music.")
      else -> host
    }

  private fun sanitizeField(value: String): String =
    value.replace("\r", "").replace("\n", "").replace("\t", "")
}

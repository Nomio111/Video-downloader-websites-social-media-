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

        val key = "$host\t$name"
        if (seenEntries.add(key)) {
          lines += "$host\tFALSE\t/\tFALSE\t$expiry\t$name\t$value"
        }
      }
    }

    if (lines.isEmpty()) return null
    return buildString {
      appendLine(HEADER)
      lines.forEach { appendLine(it) }
    }
  }

  private fun sanitizeField(value: String): String =
    value.replace("\r", "").replace("\n", "").replace("\t", "")
}

package com.example.videodownloader.data

/**
 * Pure helper for managing visibility and display-name overrides of built-in search sources
 * across Movies (Cinema), Music, and Books tabs.
 */
object SourceVisibilityHelper {
  const val PREFIX_CINEMA = "cinema:"
  const val PREFIX_MUSIC = "music:"
  const val PREFIX_BOOK = "book:"

  fun key(prefix: String, enumName: String): String = "$prefix$enumName"

  fun encodeLabelOverrides(map: Map<String, String>): String =
    map.entries
      .filter { (k, v) -> k.isNotBlank() && v.isNotBlank() }
      .joinToString("\n") { (k, v) ->
        val safeKey = k.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
        val safeVal = v.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
        "$safeKey\t$safeVal"
      }

  fun decodeLabelOverrides(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    val result = LinkedHashMap<String, String>()
    raw.lineSequence().forEach { line ->
      if (line.isBlank()) return@forEach
      val parts = line.split('\t', limit = 2)
      if (parts.size == 2) {
        val k = parts[0].trim()
        val v = parts[1].trim()
        if (k.isNotEmpty() && v.isNotEmpty()) {
          result[k] = v
        }
      }
    }
    return result
  }

  fun resolveLabel(
    prefix: String,
    enumName: String,
    defaultLabel: String,
    overrides: Map<String, String>,
  ): String = overrides[key(prefix, enumName)]?.takeIf { it.isNotBlank() } ?: defaultLabel
}

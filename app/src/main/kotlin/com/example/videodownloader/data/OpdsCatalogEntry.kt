package com.example.videodownloader.data

import java.net.URI
import java.util.UUID

data class OpdsCatalogEntry(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val url: String,
  val enabled: Boolean = true,
)

/** Encodes, decodes, and migrates multiple user-configured OPDS catalogs for Settings & backups. */
object OpdsCatalogCodec {
  val PRESET_CATALOGS: List<OpdsCatalogEntry> =
    listOf(
      OpdsCatalogEntry(
        id = "preset-standard-ebooks",
        name = "Standard Ebooks",
        url = "https://standardebooks.org/feeds/opds",
        enabled = true,
      ),
      OpdsCatalogEntry(
        id = "preset-feedbooks-pd",
        name = "Feedbooks Public Domain",
        url = "https://catalog.feedbooks.com/publicdomain/browse/homepage_selection.atom",
        enabled = true,
      ),
      OpdsCatalogEntry(
        id = "preset-gutenberg-opds",
        name = "Project Gutenberg",
        url = "https://m.gutenberg.org/ebooks.opds/",
        enabled = true,
      ),
    )

  fun normalizeUrl(raw: String?): String? {
    val normalized = UrlParser.normalizeUserUrl(raw) ?: return null
    val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()
    return if (scheme == "http" || scheme == "https") normalized else null
  }

  fun deriveName(rawName: String?, normalizedUrl: String): String {
    val clean = rawName?.trim().orEmpty()
    if (clean.isNotEmpty()) return clean
    return runCatching { URI(normalizedUrl).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() }
      ?: "OPDS"
  }

  fun encode(entries: List<OpdsCatalogEntry>): String =
    entries.joinToString("\n") { entry ->
      val id = sanitize(entry.id)
      val name = sanitize(entry.name)
      val url = sanitize(entry.url)
      "$id\t$name\t$url\t${entry.enabled}"
    }

  fun decode(raw: String?): List<OpdsCatalogEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw
      .lineSequence()
      .mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t', limit = 4)
        if (parts.size < 3) return@mapNotNull null
        val id = parts[0].trim().ifEmpty { UUID.randomUUID().toString() }
        val url = normalizeUrl(parts[2]) ?: return@mapNotNull null
        val name = deriveName(parts[1], url)
        val enabled = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: true
        OpdsCatalogEntry(id = id, name = name, url = url, enabled = enabled)
      }
      .distinctBy { it.url.lowercase() }
      .toList()
  }

  fun migrateIfNeeded(
    existing: List<OpdsCatalogEntry>,
    legacyUrl: String?,
  ): List<OpdsCatalogEntry> {
    if (existing.isNotEmpty()) return existing
    val normalized = normalizeUrl(legacyUrl) ?: return emptyList()
    return listOf(
      OpdsCatalogEntry(
        id = "legacy-opds",
        name = deriveName(null, normalized),
        url = normalized,
        enabled = true,
      ),
    )
  }

  private fun sanitize(value: String): String =
    value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}

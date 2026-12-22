package com.example.videodownloader.data

import java.net.URI
import java.util.UUID

data class WatchLaterItem(
  val id: String = UUID.randomUUID().toString(),
  val url: String,
  val title: String? = null,
  val uploader: String? = null,
  val durationSeconds: Int? = null,
  val thumbnailUrl: String? = null,
  val estimatedSizeBytes: Long? = null,
  val addedAtMs: Long = System.currentTimeMillis(),
  val metadataLoaded: Boolean = false,
  val metadataFailed: Boolean = false,
)

/**
 * Pure-Kotlin JSON codec and helpers for the deferred "Watch Later" queue.
 * Reuses [PlaylistJsonParser.JsonScanner] so tests run on the standard JVM without `org.json`.
 */
object WatchLaterCodec {
  const val MAX_ITEMS = 100

  fun encode(items: List<WatchLaterItem>): String {
    val sb = StringBuilder(items.size * 180 + 8)
    sb.append('[')
    items.take(MAX_ITEMS).forEachIndexed { index, item ->
      if (index > 0) sb.append(',')
      sb.append('{')
      appendStringField(sb, "id", item.id, first = true)
      appendStringField(sb, "url", item.url)
      appendNullableStringField(sb, "title", item.title)
      appendNullableStringField(sb, "uploader", item.uploader)
      appendNullableLongField(sb, "durationSeconds", item.durationSeconds?.toLong())
      appendNullableStringField(sb, "thumbnailUrl", item.thumbnailUrl)
      appendNullableLongField(sb, "estimatedSizeBytes", item.estimatedSizeBytes)
      appendLongField(sb, "addedAtMs", item.addedAtMs)
      appendBooleanField(sb, "metadataLoaded", item.metadataLoaded)
      appendBooleanField(sb, "metadataFailed", item.metadataFailed)
      sb.append('}')
    }
    sb.append(']')
    return sb.toString()
  }

  fun decode(raw: String?): List<WatchLaterItem> {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return emptyList()
    val arr =
      runCatching {
        PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Arr
      }.getOrNull() ?: return emptyList()

    return arr.items
      .mapNotNull { node ->
        val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val id = obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val url = obj.string("url")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        WatchLaterItem(
          id = id,
          url = url,
          title = obj.string("title")?.takeIf { it.isNotBlank() },
          uploader = obj.string("uploader")?.takeIf { it.isNotBlank() },
          durationSeconds = obj.long("durationSeconds")?.toInt()?.takeIf { it > 0 },
          thumbnailUrl = obj.string("thumbnailUrl")?.takeIf { it.isNotBlank() },
          estimatedSizeBytes = obj.long("estimatedSizeBytes")?.takeIf { it > 0L },
          addedAtMs = (obj.long("addedAtMs") ?: 0L).coerceAtLeast(0L),
          metadataLoaded = obj.bool("metadataLoaded") ?: false,
          metadataFailed = obj.bool("metadataFailed") ?: false,
        )
      }
      .take(MAX_ITEMS)
  }

  private fun appendStringField(sb: StringBuilder, key: String, value: String, first: Boolean = false) {
    if (!first) sb.append(',')
    appendQuoted(sb, key)
    sb.append(':')
    appendQuoted(sb, value)
  }

  private fun appendNullableStringField(sb: StringBuilder, key: String, value: String?) {
    sb.append(',')
    appendQuoted(sb, key)
    sb.append(':')
    if (value == null) sb.append("null") else appendQuoted(sb, value)
  }

  private fun appendLongField(sb: StringBuilder, key: String, value: Long) {
    sb.append(',')
    appendQuoted(sb, key)
    sb.append(':')
    sb.append(value)
  }

  private fun appendNullableLongField(sb: StringBuilder, key: String, value: Long?) {
    sb.append(',')
    appendQuoted(sb, key)
    sb.append(':')
    sb.append(value?.toString() ?: "null")
  }

  private fun appendBooleanField(sb: StringBuilder, key: String, value: Boolean) {
    sb.append(',')
    appendQuoted(sb, key)
    sb.append(':')
    sb.append(value)
  }

  private fun appendQuoted(sb: StringBuilder, value: String) {
    sb.append('"')
    for (ch in value) {
      when (ch) {
        '\\' -> sb.append("\\\\")
        '"' -> sb.append("\\\"")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append(String.format("\\u%04x", ch.code))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    sb.append('"')
  }
}

object WatchLaterHelper {
  fun normalizeUrl(rawText: String?, stripTracking: Boolean): String? {
    val candidate = UrlParser.extractUrl(rawText) ?: UrlParser.normalizeUserUrl(rawText) ?: return null
    return if (stripTracking) UrlParser.stripTrackingParameters(candidate) else candidate
  }

  fun addItem(
    existing: List<WatchLaterItem>,
    rawUrl: String,
    title: String? = null,
    stripTracking: Boolean = true,
    nowMs: Long = System.currentTimeMillis(),
    id: String = UUID.randomUUID().toString(),
  ): Pair<List<WatchLaterItem>, Boolean> {
    val normalized = normalizeUrl(rawUrl, stripTracking) ?: return existing to false
    val key = DownloadArchiveHelper.normalizeArchiveUrl(normalized)
    if (existing.any { DownloadArchiveHelper.normalizeArchiveUrl(it.url) == key }) {
      return existing to false
    }
    val item =
      WatchLaterItem(
        id = id,
        url = normalized,
        title = title?.trim()?.takeIf { it.isNotEmpty() },
        addedAtMs = nowMs,
      )
    return (listOf(item) + existing).take(WatchLaterCodec.MAX_ITEMS) to true
  }

  fun applyPreview(
    item: WatchLaterItem,
    preview: VideoPreviewInfo,
    preferredQuality: VideoQuality,
  ): WatchLaterItem =
    item.copy(
      title = preview.title.takeIf { it.isNotBlank() } ?: item.title,
      uploader = preview.uploader?.takeIf { it.isNotBlank() } ?: item.uploader,
      durationSeconds = preview.durationSeconds?.takeIf { it > 0 } ?: item.durationSeconds,
      thumbnailUrl = preview.thumbnailUrl?.takeIf { it.isNotBlank() } ?: item.thumbnailUrl,
      estimatedSizeBytes = pickEstimatedSizeBytes(preview.estimatedSizesByQuality, preferredQuality),
      metadataLoaded = true,
      metadataFailed = false,
    )

  fun pickEstimatedSizeBytes(
    sizesByQuality: Map<VideoQuality, Long>,
    preferredQuality: VideoQuality,
  ): Long? {
    if (sizesByQuality.isEmpty()) return null
    sizesByQuality[preferredQuality]?.takeIf { it > 0L }?.let { return it }
    sizesByQuality[VideoQuality.P720]?.takeIf { it > 0L }?.let { return it }
    sizesByQuality[VideoQuality.BEST]?.takeIf { it > 0L }?.let { return it }
    return sizesByQuality.values.firstOrNull { it > 0L }
  }

  fun extractHost(url: String): String =
    runCatching { URI(url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: url
}

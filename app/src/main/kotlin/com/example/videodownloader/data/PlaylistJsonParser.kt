package com.example.videodownloader.data

import java.net.URI

/**
 * Parses `yt-dlp --flat-playlist --dump-single-json` output without relying on Android `org.json`
 * stubs so playlist parsing is 100% unit-testable on the JVM.
 */
object PlaylistJsonParser {
  fun parse(sourceUrl: String, jsonText: String): PlaylistInfo {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) {
      return PlaylistInfo(title = "", sourceUrl = sourceUrl, entries = emptyList())
    }

    val root = JsonScanner(trimmed).parseValue() as? JsonValue.Obj
      ?: return PlaylistInfo(title = "", sourceUrl = sourceUrl, entries = emptyList())

    val playlistTitle = root.string("title").orEmpty().trim()
    val resolvedSourceUrl = root.string("webpage_url")?.takeIf(::isHttpUrl) ?: sourceUrl
    val rawEntries = root.array("entries")

    if (rawEntries.isEmpty()) {
      val singleUrl = root.string("webpage_url")?.takeIf(::isHttpUrl)
        ?: root.string("url")?.takeIf(::isHttpUrl)
      val singleTitle = root.string("title")?.trim()
      val singleId = root.string("id")?.trim()
      return if (singleUrl != null && !singleTitle.isNullOrBlank()) {
        PlaylistInfo(
          title = playlistTitle,
          sourceUrl = resolvedSourceUrl,
          entries =
            listOf(
              PlaylistEntry(
                id = singleId ?: singleUrl,
                title = singleTitle,
                url = singleUrl,
                durationSeconds = root.int("duration"),
                uploader = root.string("uploader") ?: root.string("channel"),
              ),
            ),
        )
      } else {
        PlaylistInfo(title = playlistTitle, sourceUrl = resolvedSourceUrl, entries = emptyList())
      }
    }

    val parsedEntries = mutableListOf<PlaylistEntry>()
    val seenUrls = HashSet<String>()
    val rootIsYoutube = isYouTubeHost(resolvedSourceUrl) ||
      root.string("extractor")?.contains("youtube", ignoreCase = true) == true

    collectEntries(
      items = rawEntries,
      sourceUrl = resolvedSourceUrl,
      parentIsYoutube = rootIsYoutube,
      out = parsedEntries,
      seenUrls = seenUrls,
    )

    return PlaylistInfo(
      title = playlistTitle,
      sourceUrl = resolvedSourceUrl,
      entries = parsedEntries,
    )
  }

  private fun collectEntries(
    items: List<JsonValue>,
    sourceUrl: String,
    parentIsYoutube: Boolean,
    out: MutableList<PlaylistEntry>,
    seenUrls: MutableSet<String>,
  ) {
    for (item in items) {
      val obj = item as? JsonValue.Obj ?: continue
      val nestedEntries = obj.array("entries")
      val entryIsYoutube =
        parentIsYoutube ||
          obj.string("ie_key")?.contains("youtube", ignoreCase = true) == true ||
          obj.string("extractor")?.contains("youtube", ignoreCase = true) == true

      if (nestedEntries.isNotEmpty()) {
        collectEntries(nestedEntries, sourceUrl, entryIsYoutube, out, seenUrls)
        continue
      }

      val title = obj.string("title")?.trim().orEmpty()
      if (isUnavailablePlaceholderTitle(title)) continue

      val id = obj.string("id")?.trim().orEmpty()
      val resolvedUrl = resolveEntryUrl(obj, id, sourceUrl, entryIsYoutube) ?: continue
      if (!seenUrls.add(resolvedUrl)) continue

      val displayTitle = title.ifEmpty { id.ifEmpty { resolvedUrl } }
      val duration = obj.int("duration")?.takeIf { it > 0 }
      val uploader =
        (obj.string("uploader") ?: obj.string("channel"))?.trim()?.takeIf { it.isNotEmpty() }

      out +=
        PlaylistEntry(
          id = id.ifEmpty { resolvedUrl },
          title = displayTitle,
          url = resolvedUrl,
          durationSeconds = duration,
          uploader = uploader,
        )
    }
  }

  private fun resolveEntryUrl(
    obj: JsonValue.Obj,
    id: String,
    sourceUrl: String,
    isYoutube: Boolean,
  ): String? {
    obj.string("webpage_url")?.takeIf(::isHttpUrl)?.let { return it }
    val rawUrl = obj.string("url")?.trim().orEmpty()
    if (isHttpUrl(rawUrl)) return rawUrl
    if (rawUrl.startsWith("/")) {
      runCatching { URI(sourceUrl).resolve(rawUrl).toString() }
        .getOrNull()
        ?.takeIf(::isHttpUrl)
        ?.let { return it }
    }
    if (isYoutube) {
      val videoId = rawUrl.ifEmpty { id }
      if (videoId.isNotEmpty() && !videoId.contains(' ')) {
        return "https://www.youtube.com/watch?v=$videoId"
      }
    }
    return null
  }

  private fun isUnavailablePlaceholderTitle(title: String): Boolean {
    val lower = title.lowercase()
    return lower == "[deleted video]" ||
      lower == "[private video]" ||
      lower == "[unavailable video]"
  }

  private fun isHttpUrl(url: String): Boolean =
    runCatching {
      val uri = URI(url)
      val scheme = uri.scheme?.lowercase()
      (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

  private fun isYouTubeHost(url: String): Boolean {
    val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
    return host == "youtu.be" ||
      host.endsWith(".youtu.be") ||
      host == "youtube.com" ||
      host.endsWith(".youtube.com")
  }

  internal sealed interface JsonValue {
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue {
      fun string(key: String): String? = (fields[key] as? Str)?.value
      fun obj(key: String): Obj? = fields[key] as? Obj
      fun int(key: String): Int? = (fields[key] as? Num)?.value?.toInt()
      fun long(key: String): Long? = (fields[key] as? Num)?.value?.toLong()
      fun double(key: String): Double? = (fields[key] as? Num)?.value
      fun bool(key: String): Boolean? = (fields[key] as? Bool)?.value
      fun array(key: String): List<JsonValue> = (fields[key] as? Arr)?.items.orEmpty()
    }

    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
  }

  internal class JsonScanner(private val src: String) {
    private var pos = 0

    fun parseValue(): JsonValue? {
      skipWhitespace()
      if (pos >= src.length) return null
      return when (src[pos]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> JsonValue.Str(parseString())
        't', 'f', 'n' -> parseLiteral()
        '-', in '0'..'9' -> parseNumber()
        else -> null
      }
    }

    private fun parseObject(): JsonValue.Obj {
      pos++ // '{'
      val map = LinkedHashMap<String, JsonValue>()
      skipWhitespace()
      if (pos < src.length && src[pos] == '}') {
        pos++
        return JsonValue.Obj(map)
      }
      while (pos < src.length) {
        skipWhitespace()
        if (pos >= src.length || src[pos] != '"') break
        val key = parseString()
        skipWhitespace()
        if (pos < src.length && src[pos] == ':') pos++
        val value = parseValue() ?: break
        map[key] = value
        skipWhitespace()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          if (pos < src.length && src[pos] == '}') pos++
          break
        }
      }
      return JsonValue.Obj(map)
    }

    private fun parseArray(): JsonValue.Arr {
      pos++ // '['
      val items = mutableListOf<JsonValue>()
      skipWhitespace()
      if (pos < src.length && src[pos] == ']') {
        pos++
        return JsonValue.Arr(items)
      }
      while (pos < src.length) {
        val value = parseValue() ?: break
        items += value
        skipWhitespace()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          if (pos < src.length && src[pos] == ']') pos++
          break
        }
      }
      return JsonValue.Arr(items)
    }

    private fun parseString(): String {
      pos++ // '"'
      val sb = StringBuilder()
      while (pos < src.length) {
        val ch = src[pos++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (pos >= src.length) break
            val esc = src[pos++]
            when (esc) {
              '"', '\\', '/' -> sb.append(esc)
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (pos + 4 <= src.length) {
                  val code = src.substring(pos, pos + 4).toIntOrNull(16)
                  if (code != null) {
                    sb.append(code.toChar())
                    pos += 4
                  }
                }
              }
              else -> sb.append(esc)
            }
          }
          else -> sb.append(ch)
        }
      }
      return sb.toString()
    }

    private fun parseNumber(): JsonValue.Num {
      val start = pos
      while (pos < src.length && src[pos] in "-0123456789.eE+") {
        pos++
      }
      val num = src.substring(start, pos).toDoubleOrNull() ?: 0.0
      return JsonValue.Num(num)
    }

    private fun parseLiteral(): JsonValue {
      val start = pos
      while (pos < src.length && src[pos].isLetter()) {
        pos++
      }
      return when (src.substring(start, pos)) {
        "true" -> JsonValue.Bool(true)
        "false" -> JsonValue.Bool(false)
        else -> JsonValue.Null
      }
    }

    private fun skipWhitespace() {
      while (pos < src.length && src[pos].isWhitespace()) {
        pos++
      }
    }
  }
}

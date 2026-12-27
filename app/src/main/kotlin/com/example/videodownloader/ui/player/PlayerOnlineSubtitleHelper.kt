package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ParsedMediaSubtitleQuery(
  val title: String,
  val season: Int? = null,
  val episode: Int? = null,
  val year: Int? = null,
)

data class OnlineSubtitleResult(
  val fileId: Long,
  val fileName: String,
  val release: String,
  val language: String,
  val downloadCount: Int,
  val hearingImpaired: Boolean = false,
  val machineTranslated: Boolean = false,
  val fps: Double? = null,
)

sealed interface OnlineSubtitleSearchOutcome {
  data class Success(val results: List<OnlineSubtitleResult>) : OnlineSubtitleSearchOutcome
  data object MissingApiKey : OnlineSubtitleSearchOutcome
  data object Unauthorized : OnlineSubtitleSearchOutcome
  data object RateLimited : OnlineSubtitleSearchOutcome
  data class NetworkError(val message: String) : OnlineSubtitleSearchOutcome
}

sealed interface OnlineSubtitleDownloadOutcome {
  data class Success(val uri: Uri, val displayName: String) : OnlineSubtitleDownloadOutcome
  data object Unauthorized : OnlineSubtitleDownloadOutcome
  data object RateLimited : OnlineSubtitleDownloadOutcome
  data object QuotaExceeded : OnlineSubtitleDownloadOutcome
  data class NetworkError(val message: String) : OnlineSubtitleDownloadOutcome
}

/**
 * Pure Kotlin filename -> search query parser for movies, TV shows, and anime releases.
 */
object OnlineSubtitleQueryParser {
  private val SEASON_EP_REGEX = Regex("""(?i)\bS(\d{1,2})[ ._-]*E(\d{1,3})\b""")
  private val ALT_SE_REGEX = Regex("""(?i)\b(\d{1,2})x(\d{1,3})\b""")
  private val ANIME_DASH_EP_REGEX = Regex("""\s[-–]\s*(\d{1,3})(?:v\d)?(?:\b|$)""")
  private val EP_WORD_REGEX = Regex("""(?i)\b(?:ep|episode|серия)[ ._-]*(\d{1,3})\b""")
  private val YEAR_REGEX = Regex("""\b((?:19|20)\d{2})\b""")
  private val BRACKETS_REGEX = Regex("""\[[^\]]*]|\([^)]*\)""")
  private val NOISE_TOKEN_REGEX =
    Regex(
      """(?i)\b(2160p|1080p|720p|480p|360p|4k|uhd|hdr10\+?|hdr|dv|web-?dl|webrip|blu-?ray|bdrip|brrip|hdtv|dvdrip|remux|x264|x265|h\.?264|h\.?265|hevc|av1|aac|ac3|eac3|dts|flac|opus|mp3|10bit|8bit|hi10p|dual[ ._-]?audio|multi|sub|subs|dub|dubbed|rus|eng|jpn|ukr|proper|repack|internal|extended|directors?[ ._-]?cut|unrated|nf|amzn|hmax|dsnp|atvp)\b""",
    )
  private val SEPARATORS_REGEX = Regex("""[._]+""")
  private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")

  fun parseFromFileName(rawFileName: String): ParsedMediaSubtitleQuery {
    val noExt = rawFileName.substringBeforeLast('.', rawFileName)
    var working = BRACKETS_REGEX.replace(noExt, " ")
    var season: Int? = null
    var episode: Int? = null

    SEASON_EP_REGEX.find(working)?.let { m ->
      season = m.groupValues[1].toIntOrNull()
      episode = m.groupValues[2].toIntOrNull()
      working = working.substring(0, m.range.first)
    } ?: ALT_SE_REGEX.find(working)?.let { m ->
      season = m.groupValues[1].toIntOrNull()
      episode = m.groupValues[2].toIntOrNull()
      working = working.substring(0, m.range.first)
    } ?: EP_WORD_REGEX.find(working)?.let { m ->
      episode = m.groupValues[1].toIntOrNull()
      working = working.substring(0, m.range.first)
    } ?: ANIME_DASH_EP_REGEX.find(working)?.let { m ->
      episode = m.groupValues[1].toIntOrNull()
      working = working.substring(0, m.range.first)
    }

    var year: Int? = null
    val normalized = SEPARATORS_REGEX.replace(working, " ")
    YEAR_REGEX.findAll(normalized).lastOrNull()?.let { m ->
      if (m.range.first > 0) {
        year = m.groupValues[1].toIntOrNull()
      }
    }

    var cleaned =
      if (year != null && season == null && episode == null) {
        normalized.replace(Regex("""\b$year\b.*"""), " ")
      } else {
        normalized
      }
    cleaned = NOISE_TOKEN_REGEX.replace(cleaned, " ")
    cleaned = cleaned.replace(Regex("""[-–—]+$"""), " ")
    cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
    if (cleaned.isEmpty()) {
      cleaned = SEPARATORS_REGEX.replace(noExt, " ").trim()
    }
    return ParsedMediaSubtitleQuery(
      title = cleaned,
      season = season,
      episode = episode,
      year = year,
    )
  }
}

/**
 * Minimal pure-Kotlin JSON reader tailored to OpenSubtitles REST API v1 responses.
 * Avoids `org.json` Android stub crashes in local JVM unit tests.
 */
internal object OpenSubtitlesJsonParser {
  fun parseSearchResponse(json: String): List<OnlineSubtitleResult> {
    val root = MiniJson.parse(json) as? Map<*, *> ?: return emptyList()
    val data = root["data"] as? List<*> ?: return emptyList()
    val results = mutableListOf<OnlineSubtitleResult>()
    for (entry in data) {
      val item = entry as? Map<*, *> ?: continue
      val attrs = item["attributes"] as? Map<*, *> ?: continue
      val files = attrs["files"] as? List<*> ?: continue
      val firstFile = files.firstOrNull() as? Map<*, *> ?: continue
      val fileId = (firstFile["file_id"] as? Number)?.toLong() ?: continue
      if (fileId <= 0L) continue
      val fileName = (firstFile["file_name"] as? String).orEmpty().ifBlank { "subtitle_$fileId.srt" }
      val release = (attrs["release"] as? String).orEmpty().ifBlank { fileName }
      val language = (attrs["language"] as? String).orEmpty().lowercase(Locale.US)
      val downloadCount = (attrs["download_count"] as? Number)?.toInt() ?: 0
      val hearingImpaired = attrs["hearing_impaired"] as? Boolean ?: false
      val machineTranslated = attrs["machine_translated"] as? Boolean ?: false
      val fps = (attrs["fps"] as? Number)?.toDouble()?.takeIf { it > 0.0 }
      results +=
        OnlineSubtitleResult(
          fileId = fileId,
          fileName = fileName,
          release = release,
          language = language,
          downloadCount = downloadCount,
          hearingImpaired = hearingImpaired,
          machineTranslated = machineTranslated,
          fps = fps,
        )
    }
    return results
  }

  fun parseDownloadLink(json: String): Pair<String, String?>? {
    val root = MiniJson.parse(json) as? Map<*, *> ?: return null
    val link = (root["link"] as? String)?.trim().orEmpty()
    if (!link.startsWith("https://") && !link.startsWith("http://")) return null
    val fileName = (root["file_name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
    return link to fileName
  }

  private class MiniJson(private val src: String) {
    private var idx = 0

    private fun skipWs() {
      while (idx < src.length && src[idx] <= ' ') idx++
    }

    private fun parseValue(): Any? {
      skipWs()
      if (idx >= src.length) return null
      return when (src[idx]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        't' -> parseLiteral("true", true)
        'f' -> parseLiteral("false", false)
        'n' -> parseLiteral("null", null)
        else -> parseNumber()
      }
    }

    private fun parseObject(): Map<String, Any?> {
      idx++ // '{'
      val map = LinkedHashMap<String, Any?>()
      skipWs()
      if (idx < src.length && src[idx] == '}') {
        idx++
        return map
      }
      while (idx < src.length) {
        skipWs()
        if (idx >= src.length || src[idx] != '"') break
        val key = parseString()
        skipWs()
        if (idx < src.length && src[idx] == ':') idx++
        map[key] = parseValue()
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
        } else {
          if (idx < src.length && src[idx] == '}') idx++
          break
        }
      }
      return map
    }

    private fun parseArray(): List<Any?> {
      idx++ // '['
      val list = mutableListOf<Any?>()
      skipWs()
      if (idx < src.length && src[idx] == ']') {
        idx++
        return list
      }
      while (idx < src.length) {
        list += parseValue()
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
        } else {
          if (idx < src.length && src[idx] == ']') idx++
          break
        }
      }
      return list
    }

    private fun parseString(): String {
      idx++ // '"'
      val sb = StringBuilder()
      while (idx < src.length) {
        val ch = src[idx++]
        if (ch == '"') break
        if (ch == '\\' && idx < src.length) {
          when (val esc = src[idx++]) {
            '"', '\\', '/' -> sb.append(esc)
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (idx + 4 <= src.length) {
                val hex = src.substring(idx, idx + 4)
                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                idx += 4
              }
            }
            else -> sb.append(esc)
          }
        } else {
          sb.append(ch)
        }
      }
      return sb.toString()
    }

    private fun parseLiteral(literal: String, value: Any?): Any? =
      if (src.startsWith(literal, idx)) {
        idx += literal.length
        value
      } else {
        null
      }

    private fun parseNumber(): Number? {
      val start = idx
      if (idx < src.length && src[idx] == '-') idx++
      while (idx < src.length && src[idx] in '0'..'9') idx++
      var isFloat = false
      if (idx < src.length && src[idx] == '.') {
        isFloat = true
        idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
        isFloat = true
        idx++
        if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
      }
      val token = src.substring(start, idx)
      return if (isFloat) token.toDoubleOrNull() else token.toLongOrNull() ?: token.toDoubleOrNull()
    }

    companion object {
      fun parse(input: String): Any? = runCatching { MiniJson(input).parseValue() }.getOrNull()
    }
  }
}

/**
 * Lightweight client for the official OpenSubtitles REST API v1 (`https://api.opensubtitles.com/api/v1`).
 * Uses a user-provided free API key (no hardcoded credentials) and zero third-party libraries.
 */
object OpenSubtitlesClient {
  private const val BASE_URL = "https://api.opensubtitles.com/api/v1"
  private const val USER_AGENT = "VideoDownloaderApp v4.7"
  private const val TIMEOUT_MS = 12_000
  private const val ONLINE_SUBS_DIR = "online_subs"
  private const val MAX_CACHED_FILES = 20

  val SUPPORTED_LANGUAGES = listOf("ru", "en", "uk", "ja", "de", "fr", "es", "ko", "zh", "all")

  fun buildSearchUrl(
    query: String,
    language: String,
    season: Int? = null,
    episode: Int? = null,
    year: Int? = null,
  ): String {
    val params = mutableListOf<String>()
    val cleanQuery = query.trim()
    if (cleanQuery.isNotEmpty()) {
      params += "query=${URLEncoder.encode(cleanQuery, "UTF-8")}"
    }
    val cleanLang = language.trim().lowercase(Locale.US)
    if (cleanLang.isNotEmpty() && cleanLang != "all") {
      params += "languages=${URLEncoder.encode(cleanLang, "UTF-8")}"
    }
    if (season != null && season > 0) params += "season_number=$season"
    if (episode != null && episode > 0) params += "episode_number=$episode"
    if (year != null && year in 1900..2100) params += "year=$year"
    params += "order_by=download_count"
    params += "order_direction=desc"
    return "$BASE_URL/subtitles?${params.joinToString("&")}"
  }

  suspend fun search(
    apiKey: String,
    query: String,
    language: String,
    season: Int? = null,
    episode: Int? = null,
    year: Int? = null,
  ): OnlineSubtitleSearchOutcome =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isEmpty()) return@withContext OnlineSubtitleSearchOutcome.MissingApiKey
      val url = buildSearchUrl(query = query, language = language, season = season, episode = episode, year = year)
      var conn: HttpURLConnection? = null
      try {
        conn =
          (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Api-Key", cleanKey)
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
          }
        when (val code = conn.responseCode) {
          in 200..299 -> {
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            OnlineSubtitleSearchOutcome.Success(OpenSubtitlesJsonParser.parseSearchResponse(body))
          }
          401, 403 -> OnlineSubtitleSearchOutcome.Unauthorized
          429 -> OnlineSubtitleSearchOutcome.RateLimited
          else -> OnlineSubtitleSearchOutcome.NetworkError("HTTP $code")
        }
      } catch (t: Throwable) {
        OnlineSubtitleSearchOutcome.NetworkError(t.message ?: t.javaClass.simpleName)
      } finally {
        conn?.disconnect()
      }
    }

  suspend fun downloadSubtitle(
    context: Context,
    apiKey: String,
    result: OnlineSubtitleResult,
  ): OnlineSubtitleDownloadOutcome =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isEmpty()) return@withContext OnlineSubtitleDownloadOutcome.Unauthorized
      var postConn: HttpURLConnection? = null
      var fileConn: HttpURLConnection? = null
      try {
        postConn =
          (URL("$BASE_URL/download").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Api-Key", cleanKey)
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json")
          }
        val payload = """{"file_id":${result.fileId},"sub_format":"srt"}"""
        postConn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val postCode = postConn.responseCode
        val linkPair =
          when (postCode) {
            in 200..299 -> {
              val body = postConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
              OpenSubtitlesJsonParser.parseDownloadLink(body)
            }
            401, 403 -> return@withContext OnlineSubtitleDownloadOutcome.Unauthorized
            406 -> return@withContext OnlineSubtitleDownloadOutcome.QuotaExceeded
            429 -> return@withContext OnlineSubtitleDownloadOutcome.RateLimited
            else -> return@withContext OnlineSubtitleDownloadOutcome.NetworkError("HTTP $postCode")
          } ?: return@withContext OnlineSubtitleDownloadOutcome.NetworkError("Invalid download link")

        val (downloadUrl, remoteName) = linkPair
        fileConn =
          (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
          }
        val fileCode = fileConn.responseCode
        if (fileCode !in 200..299) {
          return@withContext OnlineSubtitleDownloadOutcome.NetworkError("HTTP $fileCode")
        }
        val safeBase =
          (remoteName ?: result.fileName)
            .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .take(80)
            .ifBlank { "sub_${result.fileId}.srt" }
        val finalName =
          if (ExternalSubtitleHelper.isSubtitleFileName(safeBase)) safeBase else "$safeBase.srt"
        val outDir = File(context.cacheDir, ONLINE_SUBS_DIR).apply { mkdirs() }
        val outFile = File(outDir, finalName)
        fileConn.inputStream.use { input ->
          outFile.outputStream().use { output ->
            input.copyTo(output)
          }
        }
        cleanupOnlineSubCache(outDir, keepName = finalName)
        OnlineSubtitleDownloadOutcome.Success(uri = Uri.fromFile(outFile), displayName = finalName)
      } catch (t: Throwable) {
        OnlineSubtitleDownloadOutcome.NetworkError(t.message ?: t.javaClass.simpleName)
      } finally {
        postConn?.disconnect()
        fileConn?.disconnect()
      }
    }

  private fun cleanupOnlineSubCache(dir: File, keepName: String) {
    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
    if (files.size <= MAX_CACHED_FILES) return
    files
      .filter { it.name != keepName }
      .sortedBy { it.lastModified() }
      .take(files.size - MAX_CACHED_FILES)
      .forEach { runCatching { it.delete() } }
  }
}

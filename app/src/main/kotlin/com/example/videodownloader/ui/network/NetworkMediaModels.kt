package com.example.videodownloader.ui.network

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

enum class NetworkProtocol(val label: String, val defaultPort: Int) {
  SMB("SMB", 445),
  WEBDAV("WebDAV", 443),
}

data class NetworkServerConfig(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val protocol: NetworkProtocol,
  val host: String,
  val port: Int = protocol.defaultPort,
  val shareOrPath: String = "",
  val username: String = "",
  val password: String = "",
  val useHttps: Boolean = protocol == NetworkProtocol.WEBDAV,
)

data class NetworkMediaEntry(
  val name: String,
  val fullPath: String,
  val isDirectory: Boolean,
  val sizeBytes: Long = 0L,
  val mimeType: String = "",
)

/** Pure JVM-testable URL, path, MIME, auth, and WebDAV XML helpers. */
internal object NetworkMediaHelper {
  private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts", "flv", "wmv")
  private val AUDIO_EXTS = setOf("mp3", "m4a", "flac", "ogg", "opus", "wav", "aac", "wma")

  fun resolveMimeType(fileName: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
      "mp4", "m4v" -> "video/mp4"
      "mkv" -> "video/x-matroska"
      "webm" -> "video/webm"
      "avi" -> "video/x-msvideo"
      "mov" -> "video/quicktime"
      "ts" -> "video/mp2t"
      "flv" -> "video/x-flv"
      "wmv" -> "video/x-ms-wmv"
      "mp3" -> "audio/mpeg"
      "m4a", "aac" -> "audio/mp4"
      "flac" -> "audio/flac"
      "ogg", "opus" -> "audio/ogg"
      "wav" -> "audio/wav"
      "wma" -> "audio/x-ms-wma"
      else -> "application/octet-stream"
    }
  }

  fun isPlayableMedia(fileName: String): Boolean {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return ext in VIDEO_EXTS || ext in AUDIO_EXTS
  }

  fun normalizePath(path: String): String {
    val unified = path.replace('\\', '/').trim()
    val collapsed = unified.replace(Regex("/+"), "/").trim('/')
    return collapsed
  }

  fun parentPath(path: String): String? {
    val norm = normalizePath(path)
    if (norm.isEmpty()) return null
    val idx = norm.lastIndexOf('/')
    return if (idx < 0) "" else norm.substring(0, idx)
  }

  fun buildWebDavUrl(config: NetworkServerConfig, relativePath: String): String {
    val scheme = if (config.useHttps) "https" else "http"
    val cleanHost = config.host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
    val portPart =
      if ((config.useHttps && config.port == 443) || (!config.useHttps && config.port == 80) || config.port <= 0) {
        ""
      } else {
        ":${config.port}"
      }
    val base = normalizePath(config.shareOrPath)
    val rel = normalizePath(relativePath)
    val combined = listOf(base, rel).filter { it.isNotEmpty() }.joinToString("/")
    val encoded =
      combined.split('/').filter { it.isNotEmpty() }.joinToString("/") { segment ->
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
      }
    return if (encoded.isEmpty()) "$scheme://$cleanHost$portPart/" else "$scheme://$cleanHost$portPart/$encoded"
  }

  fun buildBasicAuthHeader(username: String, password: String): String? {
    if (username.isBlank() && password.isBlank()) return null
    val token = "$username:$password".toByteArray(Charsets.UTF_8)
    return "Basic ${encodeBase64(token)}"
  }

  private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

  private fun encodeBase64(bytes: ByteArray): String {
    val sb = StringBuilder((bytes.size + 2) / 3 * 4)
    var i = 0
    while (i < bytes.size) {
      val b0 = bytes[i].toInt() and 0xFF
      val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
      val n = (b0 shl 16) or (b1 shl 8) or b2
      sb.append(B64_CHARS[(n ushr 18) and 0x3F])
      sb.append(B64_CHARS[(n ushr 12) and 0x3F])
      sb.append(if (i + 1 < bytes.size) B64_CHARS[(n ushr 6) and 0x3F] else '=')
      sb.append(if (i + 2 < bytes.size) B64_CHARS[n and 0x3F] else '=')
      i += 3
    }
    return sb.toString()
  }

  /** Lightweight parser for WebDAV PROPFIND 207 Multi-Status XML responses. */
  fun parseWebDavMultiStatus(
    xml: String,
    requestUrlPath: String,
    baseShareOrPath: String = "",
  ): List<NetworkMediaEntry> {
    val responseRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?response\b[^>]*>(.*?)</(?:[a-zA-Z0-9_-]+:)?response>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    val hrefRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?href\b[^>]*>(.*?)</(?:[a-zA-Z0-9_-]+:)?href>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    val displayNameRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?displayname\b[^>]*>(.*?)</(?:[a-zA-Z0-9_-]+:)?displayname>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    val contentLengthRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?getcontentlength\b[^>]*>(\d+)</(?:[a-zA-Z0-9_-]+:)?getcontentlength>""", RegexOption.IGNORE_CASE)
    val collectionRegex = Regex("""<(?:[a-zA-Z0-9_-]+:)?collection\b[^>]*/>|<(?:[a-zA-Z0-9_-]+:)?collection\b[^>]*>""", RegexOption.IGNORE_CASE)

    val normReqPath = normalizePath(safeDecodePath(decodeXmlEntities(requestUrlPath)))
    val normBase = normalizePath(baseShareOrPath)
    val entries = mutableListOf<NetworkMediaEntry>()

    for (match in responseRegex.findAll(xml)) {
      val block = match.groupValues[1]
      val rawHref = hrefRegex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: continue
      val unescapedHref = decodeXmlEntities(rawHref)
      val pathOnly =
        if ("://" in unescapedHref) {
          unescapedHref.substringAfter("://").substringAfter('/', "")
        } else {
          unescapedHref
        }
      val decodedPath = normalizePath(safeDecodePath(pathOnly.substringBefore('?').substringBefore('#')))
      // Skip the directory itself.
      if (decodedPath == normReqPath) continue

      val relativePath =
        when {
          normBase.isEmpty() -> decodedPath
          decodedPath == normBase -> ""
          decodedPath.startsWith("$normBase/") -> decodedPath.removePrefix("$normBase/")
          else -> decodedPath
        }

      val isDir = collectionRegex.containsMatchIn(block) || unescapedHref.endsWith("/")
      val rawName =
        displayNameRegex.find(block)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
          ?: relativePath.substringAfterLast('/', decodedPath.substringAfterLast('/', decodedPath))
      val name = decodeXmlEntities(rawName)
      if (name.isBlank() || name.startsWith('.')) continue
      if (!isDir && !isPlayableMedia(name)) continue

      val size = contentLengthRegex.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
      entries +=
        NetworkMediaEntry(
          name = name,
          fullPath = relativePath,
          isDirectory = isDir,
          sizeBytes = size,
          mimeType = if (isDir) "" else resolveMimeType(name),
        )
    }

    return entries.sortedWith(compareBy<NetworkMediaEntry>({ !it.isDirectory }, { it.name.lowercase() }))
  }

  private fun safeDecodePath(raw: String): String =
    runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)

  private fun decodeXmlEntities(raw: String): String =
    raw
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&apos;", "'")
}

package com.example.videodownloader.data

import java.net.URI

data class TelegramMediaInfo(
  val mediaUrl: String,
  val title: String?,
  val isVideo: Boolean,
  val isAudio: Boolean,
  val isDocument: Boolean,
  val documentExtension: String? = null,
)

/**
 * Lightweight parser for public Telegram channel posts (`https://t.me/<channel>/<postId>` or
 * `https://t.me/s/<channel>/<postId>`). Fetches the public web preview page via `t.me/s/...`
 * to extract direct video, audio, or document links when yt-dlp cannot process a Telegram post.
 */
object TelegramPublicParser {
  private val telegramPostRegex =
    Regex("""^https?://(?:t\.me|telegram\.me)/(?:s/)?([A-Za-z0-9_]{4,})/(\d+)(?:[/?#].*)?$""", RegexOption.IGNORE_CASE)
  private val videoSrcRegex =
    Regex("""<video\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val sourceSrcRegex =
    Regex("""<source\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val ogVideoRegex =
    Regex("""<meta\b[^>]*property=["']og:video(?::url|:secure_url)?["'][^>]*content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val audioSrcRegex =
    Regex("""<audio\b[^>]*\bsrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val docHrefRegex =
    Regex("""<a\b[^>]*class=["'][^"']*tgme_widget_message_document_wrap[^"']*["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
  private val msgTextRegex =
    Regex("""<div\b[^>]*class=["'][^"']*tgme_widget_message_text[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val ogTitleRegex =
    Regex("""<meta\b[^>]*property=["']og:title["'][^>]*content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

  fun isTelegramPostUrl(rawUrl: String?): Boolean {
    val trimmed = rawUrl?.trim().orEmpty()
    return telegramPostRegex.matches(trimmed)
  }

  fun toWebPreviewUrl(rawUrl: String): String? {
    val m = telegramPostRegex.matchEntire(rawUrl.trim()) ?: return null
    val channel = m.groupValues[1]
    val postId = m.groupValues[2]
    return "https://t.me/s/$channel/$postId"
  }

  fun parsePostHtml(html: String, postUrl: String): TelegramMediaInfo? {
    val postMatch = telegramPostRegex.matchEntire(postUrl.trim())
    val postId = postMatch?.groupValues?.getOrNull(2)
    val relevantBlock =
      if (postId != null) {
        val marker = "data-post=\"${postMatch.groupValues[1]}/$postId\""
        val idx = html.indexOf(marker, ignoreCase = true)
        if (idx >= 0) {
          html.substring(idx, minOf(html.length, idx + 12_000))
        } else {
          html
        }
      } else {
        html
      }

    val rawTitle =
      msgTextRegex.find(relevantBlock)?.groupValues?.getOrNull(1)
        ?.replace(Regex("""<[^>]+>"""), " ")
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        ?.take(80)
        ?.takeIf { it.isNotEmpty() }
        ?: ogTitleRegex.find(html)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

    val videoUrl =
      videoSrcRegex.find(relevantBlock)?.groupValues?.getOrNull(1)
        ?: sourceSrcRegex.find(relevantBlock)?.groupValues?.getOrNull(1)
        ?: ogVideoRegex.find(html)?.groupValues?.getOrNull(1)
    if (!videoUrl.isNullOrBlank() && isHttpUrl(videoUrl)) {
      return TelegramMediaInfo(
        mediaUrl = decodeHtmlEntities(videoUrl),
        title = rawTitle,
        isVideo = true,
        isAudio = false,
        isDocument = false,
      )
    }

    val audioUrl = audioSrcRegex.find(relevantBlock)?.groupValues?.getOrNull(1)
    if (!audioUrl.isNullOrBlank() && isHttpUrl(audioUrl)) {
      return TelegramMediaInfo(
        mediaUrl = decodeHtmlEntities(audioUrl),
        title = rawTitle,
        isVideo = false,
        isAudio = true,
        isDocument = false,
      )
    }

    val docUrl = docHrefRegex.find(relevantBlock)?.groupValues?.getOrNull(1)
    if (!docUrl.isNullOrBlank() && isHttpUrl(docUrl)) {
      val cleanUrl = decodeHtmlEntities(docUrl)
      val ext =
        cleanUrl.substringBefore('?').substringAfterLast('.', "")
          .lowercase()
          .takeIf { it in setOf("pdf", "epub", "fb2", "cbz") }
      return TelegramMediaInfo(
        mediaUrl = cleanUrl,
        title = rawTitle,
        isVideo = false,
        isAudio = false,
        isDocument = ext != null,
        documentExtension = ext,
      )
    }

    return null
  }

  fun resolveTelegramMedia(rawUrl: String): TelegramMediaInfo? {
    val previewUrl = toWebPreviewUrl(rawUrl) ?: return null
    val html =
      runCatching {
        val conn = NetworkProxyHelper.openConnection(previewUrl).apply {
          connectTimeout = 6_000
          readTimeout = 10_000
          instanceFollowRedirects = true
          setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36",
          )
        }
        try {
          if (conn.responseCode !in 200..299) return@runCatching null
          conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
          conn.disconnect()
        }
      }.getOrNull() ?: return null
    return parsePostHtml(html, rawUrl)
  }

  private fun decodeHtmlEntities(raw: String): String =
    raw.replace("&amp;", "&")

  private fun isHttpUrl(url: String): Boolean =
    runCatching {
      val u = URI(url)
      (u.scheme.equals("http", true) || u.scheme.equals("https", true)) && !u.host.isNullOrBlank()
    }.getOrDefault(false)
}

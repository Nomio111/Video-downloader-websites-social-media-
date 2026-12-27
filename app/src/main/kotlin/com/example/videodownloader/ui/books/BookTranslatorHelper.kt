package com.example.videodownloader.ui.books

import android.content.Context
import android.content.Intent
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface BookTranslationOutcome {
  data class Success(val translatedText: String) : BookTranslationOutcome
  data object EmptyInput : BookTranslationOutcome
  data object RateLimited : BookTranslationOutcome
  data class Error(val message: String) : BookTranslationOutcome
}

/**
 * Pure Kotlin helpers for lightweight keyless translation via MyMemory REST API
 * (`https://api.mymemory.translated.net/get`). Zero third-party libraries.
 */
object BookTranslatorHelper {
  const val BASE_URL = "https://api.mymemory.translated.net/get"
  const val MAX_CHUNK_CHARS = 450
  const val MAX_TOTAL_CHARS = 2_400

  val SOURCE_LANGUAGES: List<String> = listOf("auto", "en", "ja", "ko", "zh", "de", "fr", "es", "uk", "ru")
  val TARGET_LANGUAGES: List<String> = listOf("ru", "en", "uk", "de", "fr", "es")

  fun buildMyMemoryUrl(text: String, sourceLang: String, targetLang: String): String {
    val safeTarget = targetLang.trim().lowercase(Locale.US).ifBlank { "ru" }
    val cleanSource = sourceLang.trim().lowercase(Locale.US)
    val effectiveSource =
      if (cleanSource.isEmpty() || cleanSource == "auto") {
        guessSourceLanguage(text, safeTarget)
      } else {
        cleanSource
      }
    val encodedQ = URLEncoder.encode(text, "UTF-8")
    val encodedPair = URLEncoder.encode("$effectiveSource|$safeTarget", "UTF-8")
    return "$BASE_URL?q=$encodedQ&langpair=$encodedPair"
  }

  /** MyMemory requires an explicit source code; detect CJK/Cyrillic/Latin cleanly for `auto`. */
  fun guessSourceLanguage(text: String, targetLang: String): String {
    var hasHiraganaKatakana = false
    var hasHangul = false
    var hasHan = false
    var hasCyrillic = false
    for (ch in text) {
      when (ch.code) {
        in 0x3040..0x30FF -> hasHiraganaKatakana = true
        in 0xAC00..0xD7AF, in 0x1100..0x11FF -> hasHangul = true
        in 0x4E00..0x9FFF -> hasHan = true
        in 0x0400..0x04FF -> hasCyrillic = true
      }
    }
    return when {
      hasHiraganaKatakana -> "ja"
      hasHangul -> "ko"
      hasHan -> "zh"
      hasCyrillic && targetLang != "ru" -> "ru"
      else -> "en"
    }
  }

  /** Splits longer book text cleanly along paragraph/sentence boundaries for free API chunk limits. */
  fun splitIntoChunks(rawText: String, maxChunkChars: Int = MAX_CHUNK_CHARS): List<String> {
    val trimmed = rawText.trim().take(MAX_TOTAL_CHARS)
    if (trimmed.isEmpty()) return emptyList()
    if (trimmed.length <= maxChunkChars) return listOf(trimmed)

    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    val paragraphs = trimmed.split(Regex("""\r?\n+""")).map { it.trim() }.filter { it.isNotEmpty() }

    fun flushCurrent() {
      if (current.isNotEmpty()) {
        chunks += current.toString().trim()
        current.clear()
      }
    }

    for (para in paragraphs) {
      if (para.length > maxChunkChars) {
        flushCurrent()
        // Break oversized paragraph by sentences or hard limit
        val sentences = para.split(Regex("""(?<=[.!?。！？])\s+"""))
        for (sentence in sentences) {
          if (sentence.length > maxChunkChars) {
            flushCurrent()
            var start = 0
            while (start < sentence.length) {
              val end = (start + maxChunkChars).coerceAtMost(sentence.length)
              chunks += sentence.substring(start, end).trim()
              start = end
            }
          } else if (current.isNotEmpty() && current.length + 1 + sentence.length > maxChunkChars) {
            flushCurrent()
            current.append(sentence)
          } else {
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
          }
        }
        flushCurrent()
      } else if (current.isNotEmpty() && current.length + 1 + para.length > maxChunkChars) {
        flushCurrent()
        current.append(para)
      } else {
        if (current.isNotEmpty()) current.append('\n')
        current.append(para)
      }
    }
    flushCurrent()
    return chunks
  }

  /** Pure-Kotlin extraction of `responseData.translatedText` & `responseStatus` (no `org.json` stub issues). */
  fun parseMyMemoryResponse(json: String): Pair<Int, String>? {
    val statusMatch = Regex(""""responseStatus"\s*:\s*"?(\d{3})"?""").find(json)
    val status = statusMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 200
    val dataIdx = json.indexOf("\"responseData\"")
    val scope = if (dataIdx >= 0) json.substring(dataIdx) else json
    val keyIdx = scope.indexOf("\"translatedText\"")
    if (keyIdx < 0) return null
    val colonIdx = scope.indexOf(':', startIndex = keyIdx + 16)
    if (colonIdx < 0) return null
    val startQuote = scope.indexOf('"', startIndex = colonIdx + 1)
    if (startQuote < 0) return null
    val sb = StringBuilder()
    var i = startQuote + 1
    while (i < scope.length) {
      val ch = scope[i++]
      if (ch == '"') break
      if (ch == '\\' && i < scope.length) {
        when (val esc = scope[i++]) {
          '"', '\\', '/' -> sb.append(esc)
          'n' -> sb.append('\n')
          'r' -> sb.append('\r')
          't' -> sb.append('\t')
          'u' -> {
            if (i + 4 <= scope.length) {
              scope.substring(i, i + 4).toIntOrNull(16)?.let { sb.append(it.toChar()) }
              i += 4
            }
          }
          else -> sb.append(esc)
        }
      } else {
        sb.append(ch)
      }
    }
    return status to sb.toString()
  }
}

object BookTranslatorClient {
  private const val TIMEOUT_MS = 10_000

  suspend fun translate(
    text: String,
    sourceLang: String,
    targetLang: String,
  ): BookTranslationOutcome =
    withContext(Dispatchers.IO) {
      val chunks = BookTranslatorHelper.splitIntoChunks(text)
      if (chunks.isEmpty()) return@withContext BookTranslationOutcome.EmptyInput

      val translatedParts = mutableListOf<String>()
      for (chunk in chunks) {
        var conn: HttpURLConnection? = null
        try {
          val url = BookTranslatorHelper.buildMyMemoryUrl(chunk, sourceLang, targetLang)
          conn =
            (URL(url).openConnection() as HttpURLConnection).apply {
              requestMethod = "GET"
              connectTimeout = TIMEOUT_MS
              readTimeout = TIMEOUT_MS
              setRequestProperty("Accept", "application/json")
              setRequestProperty("User-Agent", "VideoDownloaderBookReader/4.8")
            }
          when (val code = conn.responseCode) {
            429 -> return@withContext BookTranslationOutcome.RateLimited
            in 200..299 -> {
              val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
              val parsed = BookTranslatorHelper.parseMyMemoryResponse(body)
              if (parsed == null) {
                return@withContext BookTranslationOutcome.Error("Unexpected response")
              }
              val (apiStatus, translated) = parsed
              if (apiStatus == 429) return@withContext BookTranslationOutcome.RateLimited
              if (apiStatus !in 200..299) {
                return@withContext BookTranslationOutcome.Error(translated.ifBlank { "HTTP $apiStatus" })
              }
              translatedParts += translated
            }
            else -> return@withContext BookTranslationOutcome.Error("HTTP $code")
          }
        } catch (t: Throwable) {
          return@withContext BookTranslationOutcome.Error(t.message ?: t.javaClass.simpleName)
        } finally {
          conn?.disconnect()
        }
      }
      BookTranslationOutcome.Success(translatedParts.joinToString("\n"))
    }

  /** Opens Android's installed translator app (Google/Yandex/DeepL) via PROCESS_TEXT or SEND fallback. */
  fun openSystemTranslator(context: Context, text: String): Boolean {
    val clean = text.trim()
    if (clean.isEmpty()) return false
    val processIntent =
      Intent(Intent.ACTION_PROCESS_TEXT).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_PROCESS_TEXT, clean)
        putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
      }
    val hasProcessHandler =
      runCatching { processIntent.resolveActivity(context.packageManager) != null }.getOrDefault(false)
    if (hasProcessHandler) {
      return runCatching {
        context.startActivity(Intent.createChooser(processIntent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
      }.getOrDefault(false)
    }
    return runCatching {
      val share =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, clean)
        }
      context.startActivity(Intent.createChooser(share, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true
    }.getOrDefault(false)
  }
}

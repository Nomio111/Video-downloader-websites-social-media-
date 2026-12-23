package com.example.videodownloader.data

import java.io.File
import java.util.Locale
import java.util.concurrent.ExecutorService

data class PersistedDownloadQueueState(
  val activeTask: QueuedDownloadTask? = null,
  val activeProgressPercent: Float = 0f,
  val pausedTask: PausedDownloadTask? = null,
  val queuedTasks: List<QueuedDownloadTask> = emptyList(),
) {
  val isEmpty: Boolean
    get() = activeTask == null && pausedTask == null && queuedTasks.isEmpty()
}

interface DownloadQueueStore {
  fun load(): PersistedDownloadQueueState?

  fun save(state: PersistedDownloadQueueState)

  fun clear()
}

/** Atomically persists queue and paused download state to a private JSON file. */
class FileDownloadQueueStore(
  private val file: File,
  private val asyncExecutor: ExecutorService? = null,
) : DownloadQueueStore {
  private val lock = Any()

  override fun load(): PersistedDownloadQueueState? =
    synchronized(lock) {
      if (!file.isFile || file.length() <= 0L) return null
      val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
      DownloadQueueCodec.decode(raw)
    }

  override fun save(state: PersistedDownloadQueueState) {
    if (asyncExecutor != null) {
      asyncExecutor.execute { saveSync(state) }
    } else {
      saveSync(state)
    }
  }

  private fun saveSync(state: PersistedDownloadQueueState) {
    synchronized(lock) {
      if (state.isEmpty) {
        deleteFiles()
        return
      }
      val encoded = DownloadQueueCodec.encode(state)
      val parent = file.parentFile
      if (parent != null && !parent.exists()) {
        parent.mkdirs()
      }
      val tmpFile = File(file.parentFile, "${file.name}.tmp")
      runCatching {
        tmpFile.writeText(encoded, Charsets.UTF_8)
        if (!tmpFile.renameTo(file)) {
          tmpFile.copyTo(file, overwrite = true)
          tmpFile.delete()
        }
      }.onFailure {
        runCatching { if (tmpFile.exists()) tmpFile.delete() }
      }
    }
  }

  override fun clear() {
    if (asyncExecutor != null) {
      asyncExecutor.execute { synchronized(lock) { deleteFiles() } }
    } else {
      synchronized(lock) { deleteFiles() }
    }
  }

  private fun deleteFiles() {
    runCatching {
      if (file.exists()) file.delete()
      val tmpFile = File(file.parentFile, "${file.name}.tmp")
      if (tmpFile.exists()) tmpFile.delete()
    }
  }
}

/**
 * Pure-Kotlin JSON serializer/deserializer for persisted download queue state so JVM unit tests
 * run without Android's mocked `org.json` dependency.
 */
object DownloadQueueCodec {
  private const val SCHEMA_VERSION = 1

  fun encode(state: PersistedDownloadQueueState): String =
    StringBuilder(512).apply { appendState(state) }.toString()

  fun decode(raw: String?): PersistedDownloadQueueState? {
    if (raw.isNullOrBlank()) return null
    val root = runCatching { MiniJsonParser(raw).parseRootObject() }.getOrNull() ?: return null

    val activeTask = (root["activeTask"] as? Map<*, *>)?.let(::decodeQueuedTask)
    val activeProgress = ((root["activeProgressPercent"] as? Number)?.toFloat() ?: 0f).coerceIn(0f, 100f)
    val pausedTask = (root["pausedTask"] as? Map<*, *>)?.let(::decodePausedTask)
    val queuedTasks =
      (root["queuedTasks"] as? List<*>)
        .orEmpty()
        .mapNotNull { entry -> (entry as? Map<*, *>)?.let(::decodeQueuedTask) }

    val decoded =
      PersistedDownloadQueueState(
        activeTask = activeTask,
        activeProgressPercent = activeProgress,
        pausedTask = pausedTask,
        queuedTasks = queuedTasks,
      )
    return decoded.takeUnless { it.isEmpty }
  }

  private fun decodeQueuedTask(map: Map<*, *>): QueuedDownloadTask? {
    val id = (map["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val optionsMap = map["options"] as? Map<*, *> ?: return null
    val options = decodeOptions(optionsMap) ?: return null
    return QueuedDownloadTask(id = id, options = options)
  }

  private fun decodePausedTask(map: Map<*, *>): PausedDownloadTask? {
    val taskMap = map["task"] as? Map<*, *> ?: return null
    val task = decodeQueuedTask(taskMap) ?: return null
    val progress = ((map["progressPercent"] as? Number)?.toFloat() ?: 0f).coerceIn(0f, 100f)
    val eta = (map["etaSeconds"] as? Number)?.toLong() ?: -1L
    val status = map["statusMessage"] as? String
    val waitingForWifi = (map["waitingForWifi"] as? Boolean) ?: false
    val waitingForNetwork = (map["waitingForNetwork"] as? Boolean) ?: false
    val waitingForSchedule = (map["waitingForSchedule"] as? Boolean) ?: false
    val waitingForCharging = (map["waitingForCharging"] as? Boolean) ?: false
    return PausedDownloadTask(
      task = task,
      progressPercent = progress,
      etaSeconds = eta,
      statusMessage = status,
      waitingForWifi = waitingForWifi,
      waitingForNetwork = waitingForNetwork,
      waitingForSchedule = waitingForSchedule,
      waitingForCharging = waitingForCharging,
    )
  }

  private fun decodeOptions(map: Map<*, *>): DownloadRequestOptions? {
    val url = (map["url"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val qualityName = map["quality"] as? String
    val quality = VideoQuality.entries.firstOrNull { it.name == qualityName } ?: VideoQuality.BEST
    val audioName = map["audioFormat"] as? String
    val audioFormat = AudioFormat.entries.firstOrNull { it.name == audioName } ?: AudioFormat.M4A
    val includeSubtitles = (map["includeSubtitles"] as? Boolean) ?: false
    val customTitle = map["customTitle"] as? String
    val pageUrl = map["pageUrl"] as? String
    val headers = (map["headers"] as? Map<*, *>)?.let(::decodeHeaders)
    val allowDirectFallback = (map["allowDirectFallback"] as? Boolean) ?: false
    val timeRange = (map["timeRange"] as? Map<*, *>)?.let(::decodeTimeRange)
    val removeSponsors = (map["removeSponsors"] as? Boolean) ?: false
    val embedAudioMetadata = (map["embedAudioMetadata"] as? Boolean) ?: true
    val bitrateName = map["audioBitrate"] as? String
    val audioBitrate = AudioBitrate.entries.firstOrNull { it.name == bitrateName } ?: AudioBitrate.AUTO
    val embedLyrics = (map["embedLyrics"] as? Boolean) ?: true
    val musicMetadata = (map["musicMetadata"] as? Map<*, *>)?.let(::decodeMusicMetadata)
    val musicSourceName = map["preferredMusicSource"] as? String
    val preferredMusicSource =
      MusicSource.entries.firstOrNull { it.name == musicSourceName } ?: MusicSource.AUTO
    val bookFormatName = map["preferredBookFormat"] as? String
    val preferredBookFormat =
      BookFormat.entries.firstOrNull { it.name == bookFormatName } ?: BookFormat.PDF
    val documentExtension = map["documentExtension"] as? String
    val isDirectAudioFile = (map["isDirectAudioFile"] as? Boolean) ?: false
    val isDirectGifFile = (map["isDirectGifFile"] as? Boolean) ?: false
    val formatOverrideName = map["formatOverride"] as? String
    val formatOverride =
      DownloadFormatOverride.entries.firstOrNull { it.name == formatOverrideName }
        ?: DownloadFormatOverride.AUTO
    val originName = map["origin"] as? String
    val origin = DownloadOrigin.entries.firstOrNull { it.name == originName } ?: DownloadOrigin.DOWNLOADER
    val audioLangName = map["audioLanguage"] as? String
    val audioLanguage =
      MediaLanguagePreference.entries.firstOrNull { it.name == audioLangName }
        ?: MediaLanguagePreference.AUTO
    val subLangName = map["subtitleLanguage"] as? String
    val subtitleLanguage =
      MediaLanguagePreference.entries.firstOrNull { it.name == subLangName }
        ?: MediaLanguagePreference.AUTO
    val customSubfolder = map["customSubfolder"] as? String

    return DownloadRequestOptions(
      url = url,
      quality = quality,
      audioFormat = audioFormat,
      includeSubtitles = includeSubtitles,
      customTitle = customTitle,
      pageUrl = pageUrl,
      headers = headers,
      allowDirectFallback = allowDirectFallback,
      timeRange = timeRange,
      removeSponsors = removeSponsors,
      embedAudioMetadata = embedAudioMetadata,
      audioBitrate = audioBitrate,
      embedLyrics = embedLyrics,
      musicMetadata = musicMetadata,
      preferredMusicSource = preferredMusicSource,
      preferredBookFormat = preferredBookFormat,
      documentExtension = documentExtension,
      isDirectAudioFile = isDirectAudioFile,
      isDirectGifFile = isDirectGifFile,
      formatOverride = formatOverride,
      origin = origin,
      audioLanguage = audioLanguage,
      subtitleLanguage = subtitleLanguage,
      customSubfolder = customSubfolder,
    )
  }

  private fun decodeMusicMetadata(map: Map<*, *>): MusicTrackMetadata? {
    val title = (map["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val artist = map["artist"] as? String
    val album = map["album"] as? String
    val durationSeconds = (map["durationSeconds"] as? Number)?.toInt()?.takeIf { it >= 0 }
    val thumbnailUrl = map["thumbnailUrl"] as? String
    val spotifyUrl = map["spotifyUrl"] as? String
    return MusicTrackMetadata(
      title = title,
      artist = artist,
      album = album,
      durationSeconds = durationSeconds,
      thumbnailUrl = thumbnailUrl,
      spotifyUrl = spotifyUrl,
    )
  }

  private fun decodeTimeRange(map: Map<*, *>): DownloadTimeRange? {
    val start = (map["startSeconds"] as? Number)?.toLong()?.takeIf { it >= 0L }
    val end = (map["endSeconds"] as? Number)?.toLong()?.takeIf { it >= 0L }
    if (start == null && end == null) return null
    return DownloadTimeRange(startSeconds = start, endSeconds = end)
  }

  private fun decodeHeaders(map: Map<*, *>): DownloadHttpHeaders {
    val referer = map["referer"] as? String
    val origin = map["origin"] as? String
    val userAgent = map["userAgent"] as? String
    val cookiesRaw = map["cookiesByUrl"] as? Map<*, *>
    val cookies =
      cookiesRaw
        ?.entries
        ?.mapNotNull { (k, v) ->
          val key = k as? String
          val value = v as? String
          if (!key.isNullOrEmpty() && value != null) key to value else null
        }
        ?.toMap()
        .orEmpty()
    return DownloadHttpHeaders(
      referer = referer,
      origin = origin,
      userAgent = userAgent,
      cookiesByUrl = cookies,
    )
  }

  private fun StringBuilder.appendState(state: PersistedDownloadQueueState) {
    append('{')
    appendField("version", SCHEMA_VERSION, first = true)
    appendNullableObjectField("activeTask", state.activeTask) { appendQueuedTask(it) }
    appendNumberField("activeProgressPercent", state.activeProgressPercent)
    appendNullableObjectField("pausedTask", state.pausedTask) { appendPausedTask(it) }
    appendKey("queuedTasks")
    append('[')
    state.queuedTasks.forEachIndexed { index, task ->
      if (index > 0) append(',')
      appendQueuedTask(task)
    }
    append(']')
    append('}')
  }

  private fun StringBuilder.appendPausedTask(paused: PausedDownloadTask) {
    append('{')
    appendKey("task", first = true)
    appendQueuedTask(paused.task)
    appendNumberField("progressPercent", paused.progressPercent)
    appendNumberField("etaSeconds", paused.etaSeconds)
    appendNullableStringField("statusMessage", paused.statusMessage)
    appendBooleanField("waitingForWifi", paused.waitingForWifi)
    appendBooleanField("waitingForNetwork", paused.waitingForNetwork)
    appendBooleanField("waitingForSchedule", paused.waitingForSchedule)
    appendBooleanField("waitingForCharging", paused.waitingForCharging)
    append('}')
  }

  private fun StringBuilder.appendQueuedTask(task: QueuedDownloadTask) {
    append('{')
    appendStringField("id", task.id, first = true)
    appendKey("options")
    appendOptions(task.options)
    append('}')
  }

  private fun StringBuilder.appendOptions(options: DownloadRequestOptions) {
    append('{')
    appendStringField("url", options.url, first = true)
    appendStringField("quality", options.quality.name)
    appendStringField("audioFormat", options.audioFormat.name)
    appendBooleanField("includeSubtitles", options.includeSubtitles)
    appendNullableStringField("customTitle", options.customTitle)
    appendNullableStringField("pageUrl", options.pageUrl)
    appendNullableObjectField("headers", options.headers) { appendHeaders(it) }
    appendBooleanField("allowDirectFallback", options.allowDirectFallback)
    appendNullableObjectField("timeRange", options.timeRange) { appendTimeRange(it) }
    appendBooleanField("removeSponsors", options.removeSponsors)
    appendBooleanField("embedAudioMetadata", options.embedAudioMetadata)
    appendStringField("audioBitrate", options.audioBitrate.name)
    appendBooleanField("embedLyrics", options.embedLyrics)
    appendNullableObjectField("musicMetadata", options.musicMetadata) { appendMusicMetadata(it) }
    appendStringField("preferredMusicSource", options.preferredMusicSource.name)
    appendStringField("preferredBookFormat", options.preferredBookFormat.name)
    appendNullableStringField("documentExtension", options.documentExtension)
    appendBooleanField("isDirectAudioFile", options.isDirectAudioFile)
    appendBooleanField("isDirectGifFile", options.isDirectGifFile)
    appendStringField("formatOverride", options.formatOverride.name)
    appendStringField("origin", options.origin.name)
    appendStringField("audioLanguage", options.audioLanguage.name)
    appendStringField("subtitleLanguage", options.subtitleLanguage.name)
    appendNullableStringField("customSubfolder", options.customSubfolder)
    append('}')
  }

  private fun StringBuilder.appendMusicMetadata(meta: MusicTrackMetadata) {
    append('{')
    appendStringField("title", meta.title, first = true)
    appendNullableStringField("artist", meta.artist)
    appendNullableStringField("album", meta.album)
    appendNullableNumberField("durationSeconds", meta.durationSeconds?.toLong())
    appendNullableStringField("thumbnailUrl", meta.thumbnailUrl)
    appendNullableStringField("spotifyUrl", meta.spotifyUrl)
    append('}')
  }

  private fun StringBuilder.appendTimeRange(range: DownloadTimeRange) {
    append('{')
    appendNullableNumberField("startSeconds", range.startSeconds, first = true)
    appendNullableNumberField("endSeconds", range.endSeconds)
    append('}')
  }

  private fun StringBuilder.appendHeaders(headers: DownloadHttpHeaders) {
    append('{')
    appendNullableStringField("referer", headers.referer, first = true)
    appendNullableStringField("origin", headers.origin)
    appendNullableStringField("userAgent", headers.userAgent)
    appendKey("cookiesByUrl")
    append('{')
    var firstCookie = true
    headers.cookiesByUrl.forEach { (url, cookie) ->
      if (!firstCookie) append(',')
      firstCookie = false
      appendJsonString(url)
      append(':')
      appendJsonString(cookie)
    }
    append('}')
    append('}')
  }

  private fun StringBuilder.appendField(name: String, value: Int, first: Boolean = false) {
    appendKey(name, first)
    append(value)
  }

  private fun StringBuilder.appendNumberField(name: String, value: Number, first: Boolean = false) {
    appendKey(name, first)
    val d = value.toDouble()
    append(if (d.isFinite()) value.toString() else "0")
  }

  private fun StringBuilder.appendNullableNumberField(
    name: String,
    value: Number?,
    first: Boolean = false,
  ) {
    appendKey(name, first)
    if (value == null) {
      append("null")
    } else {
      val d = value.toDouble()
      append(if (d.isFinite()) value.toString() else "0")
    }
  }

  private fun StringBuilder.appendBooleanField(name: String, value: Boolean, first: Boolean = false) {
    appendKey(name, first)
    append(value)
  }

  private fun StringBuilder.appendStringField(name: String, value: String, first: Boolean = false) {
    appendKey(name, first)
    appendJsonString(value)
  }

  private fun StringBuilder.appendNullableStringField(
    name: String,
    value: String?,
    first: Boolean = false,
  ) {
    appendKey(name, first)
    if (value == null) append("null") else appendJsonString(value)
  }

  private inline fun <T> StringBuilder.appendNullableObjectField(
    name: String,
    value: T?,
    first: Boolean = false,
    writer: StringBuilder.(T) -> Unit,
  ) {
    appendKey(name, first)
    if (value == null) append("null") else writer(value)
  }

  private fun StringBuilder.appendKey(name: String, first: Boolean = false) {
    if (!first) append(',')
    appendJsonString(name)
    append(':')
  }

  private fun StringBuilder.appendJsonString(value: String) {
    append('"')
    for (ch in value) {
      when (ch) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\b' -> append("\\b")
        '\u000C' -> append("\\f")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> {
          if (ch.code < 0x20) {
            append(String.format(Locale.US, "\\u%04x", ch.code))
          } else {
            append(ch)
          }
        }
      }
    }
    append('"')
  }

  internal class MiniJsonParser(private val src: String) {
    private var pos = 0

    fun parseRootObject(): Map<String, Any?> {
      skipWhitespace()
      val map = parseObject()
      skipWhitespace()
      return map
    }

    private fun parseValue(): Any? {
      skipWhitespace()
      if (pos >= src.length) error("Unexpected EOF")
      return when (val ch = src[pos]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        't' -> parseLiteral("true", true)
        'f' -> parseLiteral("false", false)
        'n' -> parseLiteral("null", null)
        '-', in '0'..'9' -> parseNumber()
        else -> error("Unexpected char '$ch' at $pos")
      }
    }

    private fun parseObject(): Map<String, Any?> {
      expect('{')
      val result = LinkedHashMap<String, Any?>()
      skipWhitespace()
      if (peek() == '}') {
        pos++
        return result
      }
      while (true) {
        skipWhitespace()
        val key = parseString()
        skipWhitespace()
        expect(':')
        val value = parseValue()
        result[key] = value
        skipWhitespace()
        when (peek()) {
          ',' -> pos++
          '}' -> {
            pos++
            return result
          }
          else -> error("Expected ',' or '}' at $pos")
        }
      }
    }

    private fun parseArray(): List<Any?> {
      expect('[')
      val result = ArrayList<Any?>()
      skipWhitespace()
      if (peek() == ']') {
        pos++
        return result
      }
      while (true) {
        result += parseValue()
        skipWhitespace()
        when (peek()) {
          ',' -> pos++
          ']' -> {
            pos++
            return result
          }
          else -> error("Expected ',' or ']' at $pos")
        }
      }
    }

    private fun parseString(): String {
      expect('"')
      val sb = StringBuilder()
      while (pos < src.length) {
        val ch = src[pos++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (pos >= src.length) error("Unterminated escape")
            when (val esc = src[pos++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (pos + 4 > src.length) error("Invalid unicode escape")
                val code = src.substring(pos, pos + 4).toInt(16)
                sb.append(code.toChar())
                pos += 4
              }
              else -> error("Invalid escape '\\$esc'")
            }
          }
          else -> sb.append(ch)
        }
      }
      error("Unterminated string")
    }

    private fun parseNumber(): Number {
      val start = pos
      if (src[pos] == '-') pos++
      while (pos < src.length && src[pos] in '0'..'9') pos++
      var isFloat = false
      if (pos < src.length && src[pos] == '.') {
        isFloat = true
        pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
      }
      if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
        isFloat = true
        pos++
        if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
      }
      val numStr = src.substring(start, pos)
      return if (isFloat) numStr.toDouble() else numStr.toLongOrNull() ?: numStr.toDouble()
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
      if (!src.startsWith(literal, pos)) error("Expected $literal at $pos")
      pos += literal.length
      return value
    }

    private fun expect(expected: Char) {
      if (pos >= src.length || src[pos] != expected) {
        error("Expected '$expected' at $pos")
      }
      pos++
    }

    private fun peek(): Char? = if (pos < src.length) src[pos] else null

    private fun skipWhitespace() {
      while (pos < src.length && src[pos] in " \t\n\r") pos++
    }
  }
}

package com.example.videodownloader.data

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException

/**
 * Fallback direct HTTP(S) media downloader for progressive video streams when yt-dlp cannot
 * process a URL. Supports pausing and resuming via HTTP Range requests on `.direct.part` files.
 */
object DirectMediaDownloader {
  private const val MAX_REDIRECTS = 6
  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 30_000
  private const val PART_SUFFIX = ".direct.part"
  private const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  fun download(
    options: DownloadRequestOptions,
    outputDir: File,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val existingPartFile =
      outputDir
        .listFiles()
        ?.firstOrNull { it.isFile && it.name.endsWith(PART_SUFFIX) && it.length() > 0L }
    var existingBytes = existingPartFile?.length() ?: 0L
    var currentUrl = options.url
    var connection: HttpURLConnection? = null

    try {
      for (hop in 0..MAX_REDIRECTS) {
        checkPauseOrCancel(isPaused, isCancelled)
        val rangeHeader = if (existingBytes > 0L) "bytes=$existingBytes-" else null
        val nextConn = openConnection(currentUrl, options.headers, rangeHeader)
        activeConnectionRef.set(nextConn)
        connection = nextConn

        val code = nextConn.responseCode
        if (code in 300..399) {
          val location = nextConn.getHeaderField("Location")
          nextConn.disconnect()
          if (location.isNullOrBlank()) {
            throw IllegalStateException("HTTP redirect ($code) without Location header")
          }
          currentUrl = URL(URL(currentUrl), location).toString()
          continue
        }

        if (code == 416 && existingPartFile != null && existingBytes > 0L) {
          val totalFromRange = parseContentRangeTotal(nextConn.getHeaderField("Content-Range"))
          nextConn.disconnect()
          if (totalFromRange != null && totalFromRange == existingBytes) {
            return finalizePartFile(existingPartFile)
          }
          // Existing partial size is invalid on server; restart cleanly from 0.
          existingBytes = 0L
          existingPartFile.delete()
          currentUrl = options.url
          continue
        }

        if (code !in 200..299) {
          val msg = nextConn.responseMessage?.takeIf { it.isNotBlank() } ?: "Error"
          throw IllegalStateException("HTTP Error $code: $msg")
        }

        val contentType = nextConn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (isNonMediaContentType(contentType)) {
          throw IllegalStateException("Server returned non-media response ($contentType)")
        }

        val canAppend = (code == 206 && existingPartFile != null && existingBytes > 0L)
        val totalBytes =
          if (canAppend) {
            parseContentRangeTotal(nextConn.getHeaderField("Content-Range"))
              ?: nextConn.contentLengthLong.takeIf { it > 0L }?.let { existingBytes + it }
              ?: -1L
          } else {
            nextConn.contentLengthLong
          }

        val startedAtMs = System.currentTimeMillis()
        var sessionDownloadedBytes = 0L
        var currentTotalDownloaded = existingBytes
        var lastEmitMs = 0L
        var throttleWindowStartMs = startedAtMs
        var throttleWindowBytes = 0L

        if (canAppend && totalBytes > 0L) {
          val initialPct = (currentTotalDownloaded * 100f / totalBytes).coerceIn(0f, 100f)
          onProgress(
            DownloadProgress(
              percent = initialPct,
              etaSeconds = -1L,
              statusLine = "Resuming direct download: ${formatFileSize(currentTotalDownloaded)} / ${formatFileSize(totalBytes)}",
            ),
          )
        }

        val partFile =
          try {
            BufferedInputStream(nextConn.inputStream, 64 * 1024).use { input ->
              val sniffedExt =
                if (!canAppend && shouldSniffMagicBytes(contentType)) {
                  peekExtensionFromStream(input)
                } else {
                  null
                }
              val resolvedPartFile =
                if (canAppend) {
                  existingPartFile
                } else {
                  existingBytes = 0L
                  val resolvedName =
                    resolveFileName(
                      finalUrl = currentUrl,
                      conn = nextConn,
                      customTitle = options.customTitle,
                      contentType = contentType,
                      isDirectAudioFile = options.isDirectAudioFile,
                      isDirectGifFile = options.isDirectGifFile,
                      sniffedExtension = sniffedExt,
                    )
                  val newPart = File(outputDir, "$resolvedName$PART_SUFFIX")
                  if (existingPartFile != null && existingPartFile != newPart) {
                    runCatching { existingPartFile.delete() }
                  }
                  newPart
                }
              FileOutputStream(resolvedPartFile, canAppend).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                  checkPauseOrCancel(isPaused, isCancelled)
                  val read = input.read(buffer)
                  if (read < 0) break
                  output.write(buffer, 0, read)
                  sessionDownloadedBytes += read
                  currentTotalDownloaded += read
                  throttleWindowBytes += read

                  val limitBytesPerSec = SpeedLimitParser.globalLimitBytesPerSecond
                  if (limitBytesPerSec != null && limitBytesPerSec > 0L) {
                    val expectedElapsedMs = (throttleWindowBytes * 1000L) / limitBytesPerSec
                    val actualElapsedMs = System.currentTimeMillis() - throttleWindowStartMs
                    var sleepMs = expectedElapsedMs - actualElapsedMs
                    while (sleepMs > 0L) {
                      checkPauseOrCancel(isPaused, isCancelled)
                      val chunk = sleepMs.coerceAtMost(100L)
                      Thread.sleep(chunk)
                      sleepMs -= chunk
                    }
                    if (System.currentTimeMillis() - throttleWindowStartMs >= 1_000L) {
                      throttleWindowStartMs = System.currentTimeMillis()
                      throttleWindowBytes = 0L
                    }
                  } else if (throttleWindowBytes > 0L) {
                    throttleWindowBytes = 0L
                    throttleWindowStartMs = System.currentTimeMillis()
                  }

                  val now = System.currentTimeMillis()
                  if (now - lastEmitMs >= 200L) {
                    lastEmitMs = now
                    val percent =
                      if (totalBytes > 0L) {
                        (currentTotalDownloaded * 100f / totalBytes).coerceIn(0f, 100f)
                      } else {
                        0f
                      }
                    val elapsedSec = ((now - startedAtMs) / 1000.0).coerceAtLeast(0.2)
                    val bytesPerSec = sessionDownloadedBytes / elapsedSec
                    val eta =
                      if (totalBytes > 0L && bytesPerSec > 1.0) {
                        ((totalBytes - currentTotalDownloaded) / bytesPerSec).toLong().coerceAtLeast(0L)
                      } else {
                        -1L
                      }
                    val speedLabel = formatDownloadSpeed(bytesPerSec)
                    val speedSuffix = if (speedLabel.isNotEmpty()) " • $speedLabel" else ""
                    val statusLine =
                      if (totalBytes > 0L) {
                        "${formatFileSize(currentTotalDownloaded)} / ${formatFileSize(totalBytes)}$speedSuffix"
                      } else {
                        "${formatFileSize(currentTotalDownloaded)}$speedSuffix"
                      }
                    onProgress(DownloadProgress(percent = percent, etaSeconds = eta, statusLine = statusLine))
                  }
                }
                output.flush()
              }
              resolvedPartFile
            }
          } catch (io: IOException) {
          checkPauseOrCancel(isPaused, isCancelled)
          throw io
        }

        checkPauseOrCancel(isPaused, isCancelled)
        if (totalBytes > 0L && currentTotalDownloaded < totalBytes) {
          throw IOException("Incomplete download: $currentTotalDownloaded of $totalBytes bytes")
        }
        if (partFile.length() <= 0L) {
          throw IllegalStateException("Downloaded file is empty")
        }
        return finalizePartFile(partFile)
      }
      throw IllegalStateException("Too many HTTP redirects")
    } finally {
      activeConnectionRef.set(null)
      runCatching { connection?.disconnect() }
    }
  }

  private fun checkPauseOrCancel(
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
  ) {
    if (isCancelled()) throw CancellationException("Download cancelled")
    if (isPaused()) throw DownloadPausedException()
  }

  private fun finalizePartFile(partFile: File): File {
    val finalName = partFile.name.removeSuffix(PART_SUFFIX)
    val finalFile = File(partFile.parentFile, finalName)
    if (finalFile.exists()) finalFile.delete()
    if (!partFile.renameTo(finalFile)) {
      partFile.copyTo(finalFile, overwrite = true)
      partFile.delete()
    }
    return finalFile
  }

  private fun parseContentRangeTotal(contentRange: String?): Long? {
    val totalPart = contentRange?.substringAfterLast('/')?.trim() ?: return null
    if (totalPart == "*") return null
    return totalPart.toLongOrNull()
  }

  private fun openConnection(
    url: String,
    headers: DownloadHttpHeaders?,
    rangeHeader: String?,
  ): HttpURLConnection {
    val conn =
      NetworkProxyHelper.openConnection(url).apply {
        instanceFollowRedirects = false
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        requestMethod = "GET"
        setRequestProperty("Accept", "*/*")
        val ua = headers?.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
        setRequestProperty("User-Agent", ua)
        headers?.referer?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Referer", it) }
        headers?.origin?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Origin", it) }
        if (!rangeHeader.isNullOrBlank()) {
          setRequestProperty("Range", rangeHeader)
        }
        pickCookieForUrl(url, headers?.cookiesByUrl)?.let { setRequestProperty("Cookie", it) }
      }
    conn.connect()
    return conn
  }

  private fun pickCookieForUrl(url: String, cookiesByUrl: Map<String, String>?): String? {
    if (cookiesByUrl.isNullOrEmpty()) return null
    cookiesByUrl[url]?.takeIf { it.isNotBlank() }?.let { return it }
    val targetHost = runCatching { URL(url).host.lowercase() }.getOrNull() ?: return null
    cookiesByUrl.entries
      .firstOrNull { (key, value) ->
        value.isNotBlank() &&
          runCatching { URL(key).host.lowercase() }.getOrNull() == targetHost
      }
      ?.value
      ?.let { return it }
    return cookiesByUrl.entries
      .firstOrNull { (key, value) ->
        if (value.isBlank()) return@firstOrNull false
        val keyHost = runCatching { URL(key).host.lowercase() }.getOrNull() ?: return@firstOrNull false
        targetHost.endsWith(".$keyHost") || keyHost.endsWith(".$targetHost")
      }
      ?.value
  }

  /** Probes whether [url] responds with `Content-Type: image/gif` (following redirects). */
  fun isGifContentType(url: String, headers: DownloadHttpHeaders?): Boolean =
    runCatching {
      var currentUrl = url
      repeat(MAX_REDIRECTS) {
        val conn = openConnection(currentUrl, headers, rangeHeader = null)
        try {
          val code = conn.responseCode
          if (code in 300..399) {
            val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() } ?: return false
            currentUrl = URL(URL(currentUrl), location).toString()
            return@repeat
          }
          if (code !in 200..299) return false
          val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
          if (contentType == "image/gif" || contentType.contains("image/gif")) return true
          if (
            contentType.isBlank() ||
              contentType == "application/octet-stream" ||
              contentType == "binary/octet-stream" ||
              contentType.startsWith("image/")
          ) {
            val magic = ByteArray(6)
            val read =
              runCatching {
                conn.inputStream.use { stream ->
                  var total = 0
                  while (total < magic.size) {
                    val n = stream.read(magic, total, magic.size - total)
                    if (n <= 0) break
                    total += n
                  }
                  total
                }
              }.getOrDefault(0)
            if (read >= 6) {
              val sig = String(magic, Charsets.US_ASCII)
              return sig == "GIF87a" || sig == "GIF89a"
            }
          }
          return false
        } finally {
          conn.disconnect()
        }
      }
      false
    }.getOrDefault(false)

  private fun isNonMediaContentType(contentType: String): Boolean {
    if (contentType.isBlank()) return false
    return contentType.startsWith("text/") ||
      contentType == "application/json" ||
      contentType == "application/xhtml+xml" ||
      contentType == "application/xml" ||
      contentType.contains("mpegurl") ||
      contentType.contains("dash+xml")
  }

  private fun shouldSniffMagicBytes(contentType: String): Boolean =
    contentType.isBlank() ||
      contentType == "application/octet-stream" ||
      contentType == "binary/octet-stream" ||
      contentType.startsWith("image/")

  private fun peekExtensionFromStream(input: BufferedInputStream): String? {
    input.mark(16)
    return try {
      val header = ByteArray(12)
      var total = 0
      while (total < header.size) {
        val n = input.read(header, total, header.size - total)
        if (n <= 0) break
        total += n
      }
      sniffExtensionFromBytes(header, total)
    } finally {
      runCatching { input.reset() }
    }
  }

  internal fun sniffExtensionFromBytes(bytes: ByteArray, length: Int = bytes.size): String? {
    if (length >= 6) {
      val sig6 = String(bytes, 0, 6, Charsets.US_ASCII)
      if (sig6 == "GIF87a" || sig6 == "GIF89a") return "gif"
    }
    if (length >= 8 && String(bytes, 4, 4, Charsets.US_ASCII) == "ftyp") return "mp4"
    if (
      length >= 4 &&
        (bytes[0].toInt() and 0xFF) == 0x1A &&
        (bytes[1].toInt() and 0xFF) == 0x45 &&
        (bytes[2].toInt() and 0xFF) == 0xDF &&
        (bytes[3].toInt() and 0xFF) == 0xA3
    ) {
      return "webm"
    }
    if (length >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "fLaC") return "flac"
    if (length >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "OggS") return "ogg"
    if (
      length >= 12 &&
        String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE"
    ) {
      return "wav"
    }
    if (length >= 3 && String(bytes, 0, 3, Charsets.US_ASCII) == "ID3") return "mp3"
    if (
      length >= 2 &&
        (bytes[0].toInt() and 0xFF) == 0xFF &&
        ((bytes[1].toInt() and 0xE0) == 0xE0)
    ) {
      return "mp3"
    }
    return null
  }

  private fun resolveFileName(
    finalUrl: String,
    conn: HttpURLConnection,
    customTitle: String?,
    contentType: String,
    isDirectAudioFile: Boolean = false,
    isDirectGifFile: Boolean = false,
    sniffedExtension: String? = null,
  ): String {
    val disposition = conn.getHeaderField("Content-Disposition").orEmpty()
    val dispName =
      Regex("""filename\*?=(?:UTF-8''|")?([^";]+)""", RegexOption.IGNORE_CASE)
        .find(disposition)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
    val urlSegment =
      runCatching { URL(finalUrl).path.substringAfterLast('/').substringBefore(';') }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }

    val supportedExts =
      setOf(
        "mp4", "m4v", "webm", "mov", "mkv", "3gp", "flv", "gif",
        "mp3", "m4b", "m4a", "ogg", "oga", "opus", "flac", "aac", "wav",
      )
    val extFromUrl =
      (dispName ?: urlSegment)?.substringAfterLast('.', "")?.lowercase()?.takeIf {
        it in supportedExts
      }
    val ext =
      extFromUrl
        ?: sniffedExtension?.takeIf { it != "mp4" || !isDirectAudioFile }
        ?: (if (sniffedExtension == "mp4" && isDirectAudioFile) "m4a" else null)
        ?: when {
          contentType.contains("gif") -> "gif"
          contentType.contains("mpeg") -> "mp3"
          contentType.contains("m4b") -> "m4b"
          contentType.contains("mp4") || contentType.contains("m4a") -> if (isDirectAudioFile) "m4a" else "mp4"
          contentType.contains("opus") -> "opus"
          contentType.contains("ogg") -> "ogg"
          contentType.contains("flac") -> "flac"
          contentType.contains("aac") -> "aac"
          contentType.contains("wav") -> "wav"
          contentType.contains("webm") -> "webm"
          contentType.contains("quicktime") -> "mov"
          contentType.contains("matroska") -> "mkv"
          isDirectGifFile -> "gif"
          isDirectAudioFile -> "mp3"
          else -> "mp4"
        }

    val baseTitle =
      MediaSniffer.sanitizeFileTitle(customTitle)
        ?: MediaSniffer.sanitizeFileTitle((dispName ?: urlSegment)?.substringBeforeLast('.'))
        ?: when {
          isDirectGifFile -> "gif_${System.currentTimeMillis()}"
          isDirectAudioFile -> "audio_${System.currentTimeMillis()}"
          else -> "video_${System.currentTimeMillis()}"
        }

    val safeBase = baseTitle.replace(' ', '_')
    return "$safeBase.$ext"
  }
}

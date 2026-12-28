package com.example.videodownloader.ui.network

import com.example.videodownloader.ui.player.TvCastProtocolHelper
import java.io.BufferedOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Localhost HTTP/1.1 Range proxy that streams SMB2/SMB3 and authenticated WebDAV files directly
 * to ExoPlayer over Wi-Fi with full seeking and zero full-file downloads.
 */
object NetworkMediaStreamProxy {
  @Volatile
  private var serverSocket: ServerSocket? = null

  private val running = AtomicBoolean(false)
  private val executor = Executors.newCachedThreadPool()

  @Volatile
  private var currentTarget: StreamTarget? = null

  private data class StreamTarget(
    val token: String,
    val config: NetworkServerConfig,
    val entry: NetworkMediaEntry,
  )

  suspend fun startStreamUrl(config: NetworkServerConfig, entry: NetworkMediaEntry): String =
    withContext(Dispatchers.IO) {
      val port = ensureServerStarted()
      val token = "net_${UUID.randomUUID()}"
      currentTarget = StreamTarget(token = token, config = config, entry = entry)
      val safeName = entry.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
      "http://127.0.0.1:$port/$token/$safeName"
    }

  @Synchronized
  fun stop() {
    running.set(false)
    currentTarget = null
    runCatching { serverSocket?.close() }
    serverSocket = null
  }

  @Synchronized
  private fun ensureServerStarted(): Int {
    val existing = serverSocket
    if (existing != null && !existing.isClosed && running.get()) {
      return existing.localPort
    }
    val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    serverSocket = socket
    running.set(true)
    executor.execute {
      while (running.get() && !socket.isClosed) {
        val client = runCatching { socket.accept() }.getOrNull() ?: break
        executor.execute { handleClient(client) }
      }
    }
    return socket.localPort
  }

  private fun handleClient(socket: Socket) {
    socket.use { s ->
      var headersSent = false
      var outStream: BufferedOutputStream? = null
      runCatching {
        s.soTimeout = 15_000
        val reader = s.getInputStream().bufferedReader(Charsets.US_ASCII)
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0].uppercase()
        val reqPath = parts[1]
        var rangeHeader: String? = null
        while (true) {
          val line = reader.readLine() ?: break
          if (line.isEmpty()) break
          if (line.startsWith("Range:", ignoreCase = true)) {
            rangeHeader = line.substringAfter(':').trim()
          }
        }
        val target = currentTarget
        val out = BufferedOutputStream(s.getOutputStream()).also { outStream = it }
        if (target == null || !reqPath.startsWith("/${target.token}/")) {
          writeSimpleResponse(out, "404 Not Found", "Not found")
          headersSent = true
          return
        }
        val mime = target.entry.mimeType.ifBlank { NetworkMediaHelper.resolveMimeType(target.entry.name) }
        when (target.config.protocol) {
          NetworkProtocol.WEBDAV -> proxyWebDav(out, target, method, rangeHeader, mime) { headersSent = true }
          NetworkProtocol.SMB -> proxySmb(out, target, method, rangeHeader, mime) { headersSent = true }
        }
      }.onFailure { err ->
        val out = outStream
        if (!headersSent && out != null) {
          runCatching { writeSimpleResponse(out, "502 Bad Gateway", err.message ?: "Upstream error") }
        }
      }
    }
  }

  private fun proxyWebDav(
    out: BufferedOutputStream,
    target: StreamTarget,
    method: String,
    rangeHeader: String?,
    mime: String,
    onHeadersSent: () -> Unit,
  ) {
    val url = NetworkMediaHelper.buildWebDavUrl(target.config, target.entry.fullPath)
    val conn =
      (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 30_000
        requestMethod = if (method == "HEAD") "HEAD" else "GET"
        NetworkMediaHelper.buildBasicAuthHeader(target.config.username, target.config.password)?.let { auth ->
          setRequestProperty("Authorization", auth)
        }
        if (!rangeHeader.isNullOrBlank()) {
          setRequestProperty("Range", rangeHeader)
        }
      }
    try {
      val code = conn.responseCode
      val statusText =
        conn.responseMessage?.takeIf { it.isNotBlank() }
          ?: if (code == 206) "Partial Content" else if (code in 200..299) "OK" else "Error"
      if (code !in 200..299) {
        writeSimpleResponse(out, "$code $statusText", statusText)
        onHeadersSent()
        return
      }
      val contentLen = conn.getHeaderFieldLong("Content-Length", -1L)
      val contentRange = conn.getHeaderField("Content-Range")
      val headers =
        buildString {
          append("HTTP/1.1 $code $statusText\r\n")
          append("Content-Type: $mime\r\n")
          append("Accept-Ranges: bytes\r\n")
          if (contentLen >= 0L) append("Content-Length: $contentLen\r\n")
          if (!contentRange.isNullOrBlank()) append("Content-Range: $contentRange\r\n")
          append("Connection: close\r\n\r\n")
        }
      out.write(headers.toByteArray(Charsets.US_ASCII))
      onHeadersSent()
      if (method != "HEAD") {
        copyStream(conn.inputStream, out)
      }
      out.flush()
    } finally {
      conn.disconnect()
    }
  }

  private fun proxySmb(
    out: BufferedOutputStream,
    target: StreamTarget,
    method: String,
    rangeHeader: String?,
    mime: String,
    onHeadersSent: () -> Unit,
  ) {
    val stream = SmbClient.openFileForRead(target.config, target.entry.fullPath)
    stream.use { open ->
      val total = open.sizeBytes.coerceAtLeast(target.entry.sizeBytes)
      val range =
        if (!rangeHeader.isNullOrBlank() && total > 0L) {
          TvCastProtocolHelper.parseByteRange(rangeHeader, total)
        } else {
          null
        }
      val start = range?.start ?: 0L
      val end = range?.end ?: (total - 1L).coerceAtLeast(0L)
      val length = if (total > 0L) (end - start + 1L) else -1L
      val statusLine = if (range != null) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
      val headers =
        buildString {
          append("$statusLine\r\n")
          append("Content-Type: $mime\r\n")
          append("Accept-Ranges: bytes\r\n")
          if (length >= 0L) append("Content-Length: $length\r\n")
          if (range != null && total > 0L) append("Content-Range: bytes $start-$end/$total\r\n")
          append("Connection: close\r\n\r\n")
        }
      out.write(headers.toByteArray(Charsets.US_ASCII))
      onHeadersSent()
      if (method != "HEAD" && (total == 0L || length > 0L)) {
        val buf = ByteArray(64 * 1024)
        var offset = start
        var remaining = if (total > 0L) length else Long.MAX_VALUE
        while (remaining > 0L) {
          val toRead = minOf(buf.size.toLong(), remaining).toInt()
          val read = open.file.read(buf, offset, 0, toRead)
          if (read <= 0) break
          out.write(buf, 0, read)
          offset += read
          remaining -= read
        }
      }
      out.flush()
    }
  }

  private fun copyStream(input: InputStream, out: BufferedOutputStream) {
    val buf = ByteArray(64 * 1024)
    while (true) {
      val n = input.read(buf)
      if (n <= 0) break
      out.write(buf, 0, n)
    }
  }

  private fun writeSimpleResponse(out: BufferedOutputStream, status: String, body: String) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    val header =
      "HTTP/1.1 $status\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
    out.write(header.toByteArray(Charsets.US_ASCII))
    out.write(bytes)
    out.flush()
  }
}

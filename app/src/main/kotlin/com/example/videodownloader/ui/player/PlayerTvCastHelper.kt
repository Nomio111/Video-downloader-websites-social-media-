package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

data class DlnaRendererDevice(
  val usn: String,
  val friendlyName: String,
  val modelName: String,
  val controlUrl: String,
  val serviceType: String,
  val hostAddress: String,
)

data class ByteRange(
  val start: Long,
  val end: Long,
) {
  val length: Long get() = (end - start + 1L).coerceAtLeast(0L)
}

/**
 * Pure Kotlin helpers for HTTP Range streaming, SSDP/DLNA XML parsing, and UPnP SOAP envelopes.
 */
object TvCastProtocolHelper {
  const val DEFAULT_AV_TRANSPORT_SERVICE = "urn:schemas-upnp-org:service:AVTransport:1"

  fun parseByteRange(rangeHeader: String?, totalLength: Long): ByteRange? {
    if (rangeHeader.isNullOrBlank() || totalLength <= 0L) return null
    val trimmed = rangeHeader.trim()
    if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
    val spec = trimmed.substring(6).substringBefore(',').trim()
    val dashIdx = spec.indexOf('-')
    if (dashIdx < 0) return null
    val startStr = spec.substring(0, dashIdx).trim()
    val endStr = spec.substring(dashIdx + 1).trim()
    return when {
      startStr.isEmpty() && endStr.isNotEmpty() -> {
        val suffixLen = endStr.toLongOrNull() ?: return null
        if (suffixLen <= 0L) return null
        val start = (totalLength - suffixLen).coerceAtLeast(0L)
        ByteRange(start, totalLength - 1L)
      }
      startStr.isNotEmpty() -> {
        val start = startStr.toLongOrNull() ?: return null
        if (start < 0L || start >= totalLength) return null
        val rawEnd = if (endStr.isEmpty()) totalLength - 1L else endStr.toLongOrNull() ?: return null
        val end = rawEnd.coerceIn(start, totalLength - 1L)
        ByteRange(start, end)
      }
      else -> null
    }
  }

  fun parseLocationFromSsdpResponse(response: String): String? =
    response.lineSequence()
      .firstOrNull { it.trimStart().startsWith("LOCATION:", ignoreCase = true) }
      ?.substringAfter(':')
      ?.trim()
      ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

  fun parseUsnFromSsdpResponse(response: String): String? =
    response.lineSequence()
      .firstOrNull { it.trimStart().startsWith("USN:", ignoreCase = true) }
      ?.substringAfter(':')
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

  fun parseDeviceDescription(
    xml: String,
    locationUrl: String,
    fallbackUsn: String,
  ): DlnaRendererDevice? {
    val serviceBlock =
      Regex("""<service\b[^>]*>([\s\S]*?)</service>""", RegexOption.IGNORE_CASE)
        .findAll(xml)
        .map { it.groupValues[1] }
        .firstOrNull { block ->
          val type = extractXmlTag(block, "serviceType").orEmpty()
          type.contains("AVTransport", ignoreCase = true)
        } ?: return null

    val serviceType = extractXmlTag(serviceBlock, "serviceType") ?: DEFAULT_AV_TRANSPORT_SERVICE
    val rawControlUrl = extractXmlTag(serviceBlock, "controlURL")?.trim().orEmpty()
    if (rawControlUrl.isEmpty()) return null
    val resolvedControlUrl = resolveUrl(locationUrl, rawControlUrl) ?: return null
    val friendlyName = extractXmlTag(xml, "friendlyName")?.trim().orEmpty().ifBlank { "Smart TV" }
    val modelName = extractXmlTag(xml, "modelName")?.trim().orEmpty()
    val host = runCatching { URL(locationUrl).host }.getOrDefault("")
    return DlnaRendererDevice(
      usn = fallbackUsn.ifBlank { resolvedControlUrl },
      friendlyName = friendlyName,
      modelName = modelName,
      controlUrl = resolvedControlUrl,
      serviceType = serviceType,
      hostAddress = host,
    )
  }

  private fun extractXmlTag(xml: String, tag: String): String? {
    val regex = Regex("""<$tag\b[^>]*>([\s\S]*?)</$tag>""", RegexOption.IGNORE_CASE)
    return regex.find(xml)?.groupValues?.getOrNull(1)?.let(::unescapeXml)?.trim()
  }

  fun resolveUrl(baseUrl: String, relativeOrAbsolute: String): String? =
    runCatching {
      URL(URL(baseUrl), relativeOrAbsolute).toString()
    }.getOrNull()

  fun escapeXml(input: String): String =
    buildString(input.length + 16) {
      for (ch in input) {
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          '"' -> append("&quot;")
          '\'' -> append("&apos;")
          else -> append(ch)
        }
      }
    }

  private fun unescapeXml(input: String): String =
    input
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&apos;", "'")
      .replace("&amp;", "&")

  fun formatDlnaTime(positionMs: Long): String {
    val safeSec = (positionMs.coerceAtLeast(0L) / 1000L)
    val h = safeSec / 3600L
    val m = (safeSec % 3600L) / 60L
    val s = safeSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
  }

  fun parseDlnaTimeToMs(raw: String?): Long? {
    val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("NOT_IMPLEMENTED", ignoreCase = true) } ?: return null
    val parts = cleaned.split(':')
    if (parts.size != 3) return null
    val h = parts[0].toLongOrNull()?.takeIf { it >= 0L } ?: return null
    val m = parts[1].toLongOrNull()?.takeIf { it in 0L..59L } ?: return null
    val secPart = parts[2].substringBefore('.')
    val s = secPart.toLongOrNull()?.takeIf { it in 0L..59L } ?: return null
    val fracMs =
      parts[2].substringAfter('.', "").take(3).padEnd(3, '0').toLongOrNull() ?: 0L
    return (h * 3_600L + m * 60L + s) * 1_000L + fracMs
  }

  fun parseGetPositionInfo(xml: String): Pair<Long?, Long?> {
    val relTime = parseDlnaTimeToMs(extractXmlTag(xml, "RelTime"))
    val duration = parseDlnaTimeToMs(extractXmlTag(xml, "TrackDuration"))
    return relTime to duration
  }

  fun parseTransportState(xml: String): String? =
    extractXmlTag(xml, "CurrentTransportState")?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }

  fun buildDidlLiteMetadata(
    title: String,
    mediaUrl: String,
    mimeType: String,
    isAudio: Boolean,
  ): String {
    val safeTitle = escapeXml(title.ifBlank { "Media" })
    val safeUrl = escapeXml(mediaUrl)
    val safeMime = escapeXml(mimeType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" })
    val upnpClass = if (isAudio) "object.item.audioItem.musicTrack" else "object.item.videoItem"
    return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"><item id="0" parentID="-1" restricted="1"><dc:title>$safeTitle</dc:title><upnp:class>$upnpClass</upnp:class><res protocolInfo="http-get:*:$safeMime:DLNA.ORG_OP=01;DLNA.ORG_CI=0">$safeUrl</res></item></DIDL-Lite>"""
  }

  fun buildSoapEnvelope(
    serviceType: String,
    action: String,
    innerParamsXml: String,
  ): String =
    """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$action xmlns:u="${escapeXml(serviceType)}">$innerParamsXml</u:$action></s:Body></s:Envelope>"""

  fun buildSetAvTransportUriSoap(
    serviceType: String,
    mediaUrl: String,
    title: String,
    mimeType: String,
    isAudio: Boolean,
  ): String {
    val didl = buildDidlLiteMetadata(title = title, mediaUrl = mediaUrl, mimeType = mimeType, isAudio = isAudio)
    val params =
      "<InstanceID>0</InstanceID>" +
        "<CurrentURI>${escapeXml(mediaUrl)}</CurrentURI>" +
        "<CurrentURIMetaData>${escapeXml(didl)}</CurrentURIMetaData>"
    return buildSoapEnvelope(serviceType, "SetAVTransportURI", params)
  }

  fun buildHtmlPlayerPage(
    title: String,
    mediaUrl: String,
    mimeType: String,
    subtitleUrl: String?,
    isAudio: Boolean,
  ): String {
    val safeTitle = escapeXml(title)
    val safeUrl = escapeXml(mediaUrl)
    val safeMime = escapeXml(mimeType)
    val trackTag =
      if (!subtitleUrl.isNullOrBlank()) {
        """<track kind="subtitles" src="${escapeXml(subtitleUrl)}" label="Subtitles" default>"""
      } else {
        ""
      }
    val tag = if (isAudio) "audio" else "video"
    return """<!doctype html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>$safeTitle</title>
<style>
  body{margin:0;background:#111318;color:#f5f5f7;font-family:system-ui,-apple-system,sans-serif;display:flex;flex-direction:column;align-items:center;justify-content:center;min-height:100vh;padding:16px;box-sizing:border-box}
  h1{font-size:18px;font-weight:600;margin:0 0 14px;text-align:center;max-width:92vw;word-break:break-word}
  video,audio{width:100%;max-width:1100px;max-height:78vh;border-radius:12px;background:#000;outline:none}
  a{margin-top:14px;color:#b8d4ff;text-decoration:none;font-size:14px}
</style>
</head>
<body>
  <h1>$safeTitle</h1>
  <$tag controls autoplay playsinline src="$safeUrl" type="$safeMime">$trackTag</$tag>
  <a href="$safeUrl" download>Direct link</a>
</body>
</html>"""
  }
}

/**
 * Single-session embedded HTTP/1.1 streaming server with Range support (206 Partial Content).
 * Only exposes the currently-cast media item (and optional subtitle) via a random session token.
 */
internal class LocalMediaHttpServer(
  private val context: Context,
  private val mediaUri: Uri,
  private val fileName: String,
  private val mimeType: String,
  private val isAudio: Boolean,
  private val subtitleUri: Uri? = null,
  private val subtitleName: String? = null,
) {
  private val token = UUID.randomUUID().toString().replace("-", "").take(16)
  private val safeFileName =
    fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").take(80).ifBlank { if (isAudio) "audio.mp3" else "video.mp4" }
  private val safeSubName =
    (subtitleName ?: "subtitles.srt").replace(Regex("""[^a-zA-Z0-9._-]"""), "_").take(80)
  private val running = AtomicBoolean(false)
  private val executor = Executors.newCachedThreadPool()
  private var serverSocket: ServerSocket? = null

  var port: Int = -1
    private set
  var localIp: String = "127.0.0.1"
    private set

  val pageUrl: String get() = "http://$localIp:$port/"
  val mediaUrl: String get() = "http://$localIp:$port/media/$token/$safeFileName"
  val subtitleUrl: String? get() = if (subtitleUri != null) "http://$localIp:$port/sub/$token/$safeSubName" else null

  fun start(): Boolean {
    if (running.get()) return true
    return runCatching {
      localIp = resolveLocalIpv4Address() ?: return false
      val ss = ServerSocket(0)
      ss.reuseAddress = true
      serverSocket = ss
      port = ss.localPort
      running.set(true)
      executor.execute {
        while (running.get()) {
          val client =
            try {
              ss.accept()
            } catch (_: Throwable) {
              break
            }
          executor.execute { handleClient(client) }
        }
      }
      true
    }.getOrDefault(false)
  }

  fun stop() {
    running.set(false)
    runCatching { serverSocket?.close() }
    serverSocket = null
    runCatching { executor.shutdownNow() }
  }

  private fun handleClient(socket: Socket) {
    socket.use { sock ->
      runCatching {
        sock.soTimeout = 15_000
        val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0].uppercase(Locale.US)
        val rawPath = parts[1].substringBefore('?')
        val headers = HashMap<String, String>()
        while (true) {
          val line = reader.readLine() ?: break
          if (line.isEmpty()) break
          val colon = line.indexOf(':')
          if (colon > 0) {
            headers[line.substring(0, colon).trim().lowercase(Locale.US)] = line.substring(colon + 1).trim()
          }
        }
        val out = BufferedOutputStream(sock.getOutputStream())
        when {
          rawPath == "/" || rawPath == "/index.html" -> serveHtml(out, headOnly = method == "HEAD")
          rawPath == "/media/$token/$safeFileName" -> serveUriStream(out, mediaUri, mimeType, headers["range"], method == "HEAD")
          subtitleUri != null && rawPath == "/sub/$token/$safeSubName" -> {
            val subMime = ExternalSubtitleHelper.resolveMimeType(safeSubName)
            serveUriStream(out, subtitleUri, subMime, headers["range"], method == "HEAD")
          }
          else -> {
            val body = "Not Found".toByteArray(Charsets.UTF_8)
            out.write(
              "HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII),
            )
            if (method != "HEAD") out.write(body)
            out.flush()
          }
        }
      }
    }
  }

  private fun serveHtml(out: BufferedOutputStream, headOnly: Boolean) {
    val html =
      TvCastProtocolHelper.buildHtmlPlayerPage(
        title = fileName,
        mediaUrl = "/media/$token/$safeFileName",
        mimeType = mimeType,
        subtitleUrl = if (subtitleUri != null) "/sub/$token/$safeSubName" else null,
        isAudio = isAudio,
      ).toByteArray(Charsets.UTF_8)
    val header =
      "HTTP/1.1 200 OK\r\n" +
        "Content-Type: text/html; charset=utf-8\r\n" +
        "Content-Length: ${html.size}\r\n" +
        "Connection: close\r\n\r\n"
    out.write(header.toByteArray(Charsets.US_ASCII))
    if (!headOnly) out.write(html)
    out.flush()
  }

  private fun serveUriStream(
    out: BufferedOutputStream,
    uri: Uri,
    contentMime: String,
    rangeHeader: String?,
    headOnly: Boolean,
  ) {
    val totalLength = queryUriLength(uri)
    val range = if (totalLength > 0L) TvCastProtocolHelper.parseByteRange(rangeHeader, totalLength) else null
    if (!rangeHeader.isNullOrBlank() && totalLength > 0L && range == null) {
      out.write(
        "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$totalLength\r\nConnection: close\r\n\r\n"
          .toByteArray(Charsets.US_ASCII),
      )
      out.flush()
      return
    }
    val rawStream = openInputStreamForUri(uri)
    if (rawStream == null) {
      val body = "Not Found".toByteArray(Charsets.UTF_8)
      out.write(
        "HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
          .toByteArray(Charsets.US_ASCII),
      )
      if (!headOnly) out.write(body)
      out.flush()
      return
    }
    rawStream.use { raw ->
      val header =
        buildString {
          if (range != null) {
            append("HTTP/1.1 206 Partial Content\r\n")
            append("Content-Range: bytes ${range.start}-${range.end}/$totalLength\r\n")
            append("Content-Length: ${range.length}\r\n")
          } else {
            append("HTTP/1.1 200 OK\r\n")
            if (totalLength > 0L) append("Content-Length: $totalLength\r\n")
          }
          append("Content-Type: $contentMime\r\n")
          append("Accept-Ranges: bytes\r\n")
          append("Access-Control-Allow-Origin: *\r\n")
          append("Connection: close\r\n\r\n")
        }
      out.write(header.toByteArray(Charsets.US_ASCII))
      out.flush()
      if (headOnly) return

      val input = BufferedInputStream(raw, 64 * 1024)
      var toSkip = range?.start ?: 0L
      while (toSkip > 0L) {
        val skipped = input.skip(toSkip)
        if (skipped <= 0L) {
          if (input.read() == -1) return
          toSkip--
        } else {
          toSkip -= skipped
        }
      }
      var remaining = range?.length ?: Long.MAX_VALUE
      val buf = ByteArray(64 * 1024)
      while (remaining > 0L) {
        val want = minOf(buf.size.toLong(), remaining).toInt()
        val read = input.read(buf, 0, want)
        if (read <= 0) break
        out.write(buf, 0, read)
        remaining -= read
      }
      out.flush()
    }
  }

  private fun queryUriLength(uri: Uri): Long {
    if (uri.scheme.equals("file", ignoreCase = true)) {
      return uri.path?.let { File(it).length() } ?: -1L
    }
    return runCatching {
      context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)
  }

  private fun openInputStreamForUri(uri: Uri): InputStream? =
    if (uri.scheme.equals("file", ignoreCase = true)) {
      runCatching { uri.path?.let { FileInputStream(File(it)) } }.getOrNull()
    } else {
      runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
    }

  private fun resolveLocalIpv4Address(): String? =
    runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
      val candidates = mutableListOf<String>()
      for (iface in interfaces) {
        if (!iface.isUp || iface.isLoopback) continue
        val addrs = iface.inetAddresses
        while (addrs.hasMoreElements()) {
          val addr = addrs.nextElement()
          if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
            candidates += addr.hostAddress.orEmpty()
          }
        }
      }
      candidates.firstOrNull { it.startsWith("192.168.") } ?: candidates.firstOrNull { it.isNotBlank() }
    }.getOrNull()
}

/**
 * Pure Kotlin SSDP discovery & UPnP AVTransport SOAP client for Smart TVs (LG, Samsung, Sony, etc.).
 */
object DlnaCastClient {
  private const val SSDP_ADDRESS = "239.255.255.250"
  private const val SSDP_PORT = 1900
  private const val DISCOVERY_TIMEOUT_MS = 2_800
  private const val SOAP_TIMEOUT_MS = 5_000

  suspend fun discoverRenderers(context: Context): List<DlnaRendererDevice> =
    withContext(Dispatchers.IO) {
      val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val multicastLock =
        runCatching {
          wifiManager?.createMulticastLock("vd_dlna_ssdp")?.apply {
            setReferenceCounted(false)
            acquire()
          }
        }.getOrNull()
      val locations = LinkedHashMap<String, String>() // location -> usn
      var socket: DatagramSocket? = null
      try {
        socket = DatagramSocket().apply { soTimeout = 600 }
        val group = InetAddress.getByName(SSDP_ADDRESS)
        val targets =
          listOf(
            "urn:schemas-upnp-org:device:MediaRenderer:1",
            "urn:schemas-upnp-org:service:AVTransport:1",
          )
        for (st in targets) {
          val msg =
            "M-SEARCH * HTTP/1.1\r\n" +
              "HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n" +
              "MAN: \"ssdp:discover\"\r\n" +
              "MX: 2\r\n" +
              "ST: $st\r\n\r\n"
          val bytes = msg.toByteArray(Charsets.US_ASCII)
          runCatching { socket.send(DatagramPacket(bytes, bytes.size, group, SSDP_PORT)) }
        }
        val deadline = System.currentTimeMillis() + DISCOVERY_TIMEOUT_MS
        val recvBuf = ByteArray(4096)
        while (currentCoroutineContext().isActive && System.currentTimeMillis() < deadline) {
          val packet = DatagramPacket(recvBuf, recvBuf.size)
          try {
            socket.receive(packet)
            val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
            val loc = TvCastProtocolHelper.parseLocationFromSsdpResponse(text) ?: continue
            val usn = TvCastProtocolHelper.parseUsnFromSsdpResponse(text) ?: loc
            locations.putIfAbsent(loc, usn)
          } catch (_: SocketTimeoutException) {
            // Keep waiting until deadline.
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Throwable) {
        // Return whatever was discovered.
      } finally {
        runCatching { socket?.close() }
        runCatching { multicastLock?.takeIf { it.isHeld }?.release() }
      }

      val devices = mutableListOf<DlnaRendererDevice>()
      val seenControlUrls = HashSet<String>()
      for ((loc, usn) in locations) {
        if (!currentCoroutineContext().isActive) break
        val xml = fetchText(loc) ?: continue
        val device = TvCastProtocolHelper.parseDeviceDescription(xml, loc, usn) ?: continue
        if (seenControlUrls.add(device.controlUrl)) {
          devices += device
        }
      }
      devices.sortedBy { it.friendlyName.lowercase(Locale.US) }
    }

  suspend fun castMedia(
    device: DlnaRendererDevice,
    mediaUrl: String,
    title: String,
    mimeType: String,
    isAudio: Boolean,
    startPositionMs: Long = 0L,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val setSoap =
        TvCastProtocolHelper.buildSetAvTransportUriSoap(
          serviceType = device.serviceType,
          mediaUrl = mediaUrl,
          title = title,
          mimeType = mimeType,
          isAudio = isAudio,
        )
      if (!sendSoap(device, "SetAVTransportURI", setSoap)) return@withContext false
      if (!play(device)) return@withContext false
      if (startPositionMs >= 1_000L) {
        seek(device, startPositionMs)
      }
      true
    }

  suspend fun getPositionInfo(device: DlnaRendererDevice): Pair<Long?, Long?>? =
    withContext(Dispatchers.IO) {
      val body = TvCastProtocolHelper.buildSoapEnvelope(device.serviceType, "GetPositionInfo", "<InstanceID>0</InstanceID>")
      val xml = sendSoapForResponse(device, "GetPositionInfo", body) ?: return@withContext null
      TvCastProtocolHelper.parseGetPositionInfo(xml)
    }

  suspend fun getTransportState(device: DlnaRendererDevice): String? =
    withContext(Dispatchers.IO) {
      val body = TvCastProtocolHelper.buildSoapEnvelope(device.serviceType, "GetTransportInfo", "<InstanceID>0</InstanceID>")
      val xml = sendSoapForResponse(device, "GetTransportInfo", body) ?: return@withContext null
      TvCastProtocolHelper.parseTransportState(xml)
    }

  suspend fun play(device: DlnaRendererDevice): Boolean =
    withContext(Dispatchers.IO) {
      val body = TvCastProtocolHelper.buildSoapEnvelope(device.serviceType, "Play", "<InstanceID>0</InstanceID><Speed>1</Speed>")
      sendSoap(device, "Play", body)
    }

  suspend fun pause(device: DlnaRendererDevice): Boolean =
    withContext(Dispatchers.IO) {
      val body = TvCastProtocolHelper.buildSoapEnvelope(device.serviceType, "Pause", "<InstanceID>0</InstanceID>")
      sendSoap(device, "Pause", body)
    }

  suspend fun stop(device: DlnaRendererDevice): Boolean =
    withContext(Dispatchers.IO) {
      val body = TvCastProtocolHelper.buildSoapEnvelope(device.serviceType, "Stop", "<InstanceID>0</InstanceID>")
      sendSoap(device, "Stop", body)
    }

  suspend fun seek(device: DlnaRendererDevice, positionMs: Long): Boolean =
    withContext(Dispatchers.IO) {
      val target = TvCastProtocolHelper.formatDlnaTime(positionMs)
      val body =
        TvCastProtocolHelper.buildSoapEnvelope(
          device.serviceType,
          "Seek",
          "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>$target</Target>",
        )
      sendSoap(device, "Seek", body)
    }

  private fun fetchText(url: String): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn =
        (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = SOAP_TIMEOUT_MS
          readTimeout = SOAP_TIMEOUT_MS
          instanceFollowRedirects = true
        }
      if (conn.responseCode in 200..299) {
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } else {
        null
      }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }

  private fun sendSoap(
    device: DlnaRendererDevice,
    action: String,
    envelopeXml: String,
  ): Boolean = sendSoapForResponse(device, action, envelopeXml) != null

  private fun sendSoapForResponse(
    device: DlnaRendererDevice,
    action: String,
    envelopeXml: String,
  ): String? {
    var conn: HttpURLConnection? = null
    return try {
      val bytes = envelopeXml.toByteArray(Charsets.UTF_8)
      conn =
        (URL(device.controlUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          doOutput = true
          connectTimeout = SOAP_TIMEOUT_MS
          readTimeout = SOAP_TIMEOUT_MS
          setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
          setRequestProperty("SOAPAction", "\"${device.serviceType}#$action\"")
          setFixedLengthStreamingMode(bytes.size)
        }
      conn.outputStream.use { it.write(bytes) }
      if (conn.responseCode in 200..299) {
        conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
      } else {
        null
      }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }
}

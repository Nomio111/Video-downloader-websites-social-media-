package com.example.videodownloader.ui.network

import java.net.HttpURLConnection
import java.net.ProtocolException
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Zero-dependency WebDAV directory listing client using HTTP PROPFIND (Depth: 1). */
object WebDavClient {
  private const val CONNECT_TIMEOUT_MS = 10_000
  private const val READ_TIMEOUT_MS = 15_000
  private const val PROPFIND_BODY =
    """<?xml version="1.0" encoding="utf-8" ?><D:propfind xmlns:D="DAV:"><D:prop><D:displayname/><D:getcontentlength/><D:resourcetype/></D:prop></D:propfind>"""

  suspend fun listDirectory(
    config: NetworkServerConfig,
    relativePath: String,
  ): Result<List<NetworkMediaEntry>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawUrl = NetworkMediaHelper.buildWebDavUrl(config, relativePath)
        val dirUrl = if (rawUrl.endsWith("/")) rawUrl else "$rawUrl/"
        val conn =
          (URL(dirUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setWebDavMethod(this, "PROPFIND")
            doOutput = true
            setRequestProperty("Depth", "1")
            setRequestProperty("Content-Type", "application/xml; charset=utf-8")
            NetworkMediaHelper.buildBasicAuthHeader(config.username, config.password)?.let { auth ->
              setRequestProperty("Authorization", auth)
            }
          }
        try {
          conn.outputStream.use { out ->
            out.write(PROPFIND_BODY.toByteArray(Charsets.UTF_8))
          }
          val code = conn.responseCode
          if (code !in 200..299) {
            error("WebDAV HTTP $code")
          }
          val xml = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          val reqPath = runCatching { URI(dirUrl).rawPath }.getOrDefault("/")
          NetworkMediaHelper.parseWebDavMultiStatus(xml, reqPath, config.shareOrPath)
        } finally {
          conn.disconnect()
        }
      }
    }

  /**
   * Android's HttpURLConnection rejects non-standard HTTP verbs like PROPFIND with
   * ProtocolException; update the underlying `method` field directly (including HTTPS delegate).
   */
  private fun setWebDavMethod(conn: HttpURLConnection, method: String) {
    try {
      conn.requestMethod = method
    } catch (_: ProtocolException) {
      var target: Any? = conn
      var applied = false
      while (target != null && !applied) {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
          val methodField = runCatching { cls.getDeclaredField("method") }.getOrNull()
          if (methodField != null) {
            methodField.isAccessible = true
            methodField.set(target, method)
            applied = true
            break
          }
          cls = cls.superclass
        }
        if (!applied) {
          val delegateField = runCatching { target.javaClass.getDeclaredField("delegate") }.getOrNull()
          if (delegateField != null) {
            delegateField.isAccessible = true
            target = delegateField.get(target)
          } else {
            break
          }
        }
      }
      if (!applied) throw ProtocolException("Cannot set WebDAV method $method on ${conn.javaClass.name}")
    }
  }
}

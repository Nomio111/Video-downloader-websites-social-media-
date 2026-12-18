package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import android.util.Base64

/**
 * Parses and applies an optional global HTTP / HTTPS / SOCKS5 proxy URL for all network clients.
 * Safe for both Android runtime and JVM unit tests (uses Base64 fallback if android.util.Base64
 * returns null under unit-test mocks).
 */
object NetworkProxyHelper {
  @Volatile var proxyUrl: String? = null

  data class ParsedProxy(
    val proxy: Proxy,
    val basicAuthHeader: String? = null,
    val normalizedUrl: String,
  )

  fun isValidProxyUrl(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return true
    return parseProxy(trimmed) != null
  }

  fun parseProxy(raw: String?): ParsedProxy? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    val withScheme =
      if (trimmed.contains("://")) trimmed else "http://$trimmed"
    val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val port = uri.port
    if (port !in 1..65535) return null

    val proxyType =
      when (scheme) {
        "http", "https" -> Proxy.Type.HTTP
        "socks", "socks5", "socks4" -> Proxy.Type.SOCKS
        else -> return null
      }

    val userInfo = uri.userInfo?.takeIf { it.isNotBlank() }
    val authHeader =
      userInfo?.let { info ->
        val encoded = encodeBase64(info.toByteArray(StandardCharsets.UTF_8))
        "Basic $encoded"
      }

    val proxy = Proxy(proxyType, InetSocketAddress.createUnresolved(host, port))
    return ParsedProxy(
      proxy = proxy,
      basicAuthHeader = authHeader,
      normalizedUrl = withScheme,
    )
  }

  fun openConnection(
    urlStr: String,
    overrideProxyUrl: String? = null,
  ): HttpURLConnection {
    val activeProxy = parseProxy(overrideProxyUrl ?: proxyUrl)
    val url = URL(urlStr)
    val conn =
      if (activeProxy != null) {
        url.openConnection(activeProxy.proxy) as HttpURLConnection
      } else {
        url.openConnection() as HttpURLConnection
      }
    if (activeProxy?.basicAuthHeader != null && activeProxy.proxy.type() == Proxy.Type.HTTP) {
      conn.setRequestProperty("Proxy-Authorization", activeProxy.basicAuthHeader)
    }
    return conn
  }

  private fun encodeBase64(bytes: ByteArray): String {
    val androidEncoded =
      runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }.getOrNull()
    if (!androidEncoded.isNullOrEmpty()) return androidEncoded
    return java.util.Base64.getEncoder().encodeToString(bytes)
  }
}

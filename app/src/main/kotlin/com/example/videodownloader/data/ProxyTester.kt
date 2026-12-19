package com.example.videodownloader.data

import java.io.IOException
import java.net.HttpURLConnection

sealed interface ProxyCheckResult {
  data class Success(val latencyMs: Long) : ProxyCheckResult

  data object EmptyOrInvalid : ProxyCheckResult

  data class Failure(val reason: String) : ProxyCheckResult
}

/** Tests connectivity and round-trip latency through a candidate proxy URL. */
object ProxyConnectionTester {
  private const val CHECK_TIMEOUT_MS = 6_000
  private val DEFAULT_PROBE_URLS =
    listOf(
      "https://www.google.com/generate_204",
      "https://connectivitycheck.gstatic.com/generate_204",
    )

  fun testConnection(
    rawProxyUrl: String?,
    probeUrls: List<String> = DEFAULT_PROBE_URLS,
    connectionOpener: (url: String, proxyUrl: String) -> HttpURLConnection = { target, proxy ->
      NetworkProxyHelper.openConnection(target, overrideProxyUrl = proxy)
    },
    clockNanos: () -> Long = { System.nanoTime() },
  ): ProxyCheckResult {
    val clean = rawProxyUrl?.trim().orEmpty()
    if (clean.isEmpty() || NetworkProxyHelper.parseProxy(clean) == null) {
      return ProxyCheckResult.EmptyOrInvalid
    }

    var lastFailure: String? = null
    for (probeUrl in probeUrls) {
      var conn: HttpURLConnection? = null
      try {
        val startedNs = clockNanos()
        conn =
          connectionOpener(probeUrl, clean).apply {
            requestMethod = "HEAD"
            connectTimeout = CHECK_TIMEOUT_MS
            readTimeout = CHECK_TIMEOUT_MS
            instanceFollowRedirects = false
          }
        val code = conn.responseCode
        val latencyMs = ((clockNanos() - startedNs) / 1_000_000L).coerceAtLeast(1L)
        if (code in 200..399) {
          return ProxyCheckResult.Success(latencyMs = latencyMs)
        }
        lastFailure = "HTTP $code"
      } catch (e: IOException) {
        lastFailure = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
      } catch (e: Exception) {
        lastFailure = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
      } finally {
        runCatching { conn?.disconnect() }
      }
    }

    return ProxyCheckResult.Failure(lastFailure ?: "Connection failed")
  }
}

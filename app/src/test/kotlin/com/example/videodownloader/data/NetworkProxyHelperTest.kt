package com.example.videodownloader.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkProxyHelperTest {

  @Test
  fun parseProxyHandlesHttpHttpsSocks5AndAuthHeaders() {
    assertNull(NetworkProxyHelper.parseProxy(null))
    assertNull(NetworkProxyHelper.parseProxy("   "))

    val http = NetworkProxyHelper.parseProxy("http://127.0.0.1:8080")
    assertNotNull(http)
    assertEquals(Proxy.Type.HTTP, http!!.proxy.type())
    assertNull(http.basicAuthHeader)

    val implicitScheme = NetworkProxyHelper.parseProxy("proxy.local:3128")
    assertNotNull(implicitScheme)
    assertEquals(Proxy.Type.HTTP, implicitScheme!!.proxy.type())
    assertEquals("http://proxy.local:3128", implicitScheme.normalizedUrl)

    val socks = NetworkProxyHelper.parseProxy("socks5://10.0.2.2:1080")
    assertNotNull(socks)
    assertEquals(Proxy.Type.SOCKS, socks!!.proxy.type())

    val withAuth = NetworkProxyHelper.parseProxy("https://user:secret@proxy.example.com:8443")
    assertNotNull(withAuth)
    assertEquals(Proxy.Type.HTTP, withAuth!!.proxy.type())
    assertTrue(withAuth.basicAuthHeader!!.startsWith("Basic "))
  }

  @Test
  fun parseProxyAndValidationRejectMalformedInputs() {
    assertTrue(NetworkProxyHelper.isValidProxyUrl(""))
    assertTrue(NetworkProxyHelper.isValidProxyUrl("   "))
    assertTrue(NetworkProxyHelper.isValidProxyUrl("socks5://127.0.0.1:9050"))

    assertFalse(NetworkProxyHelper.isValidProxyUrl("not a url without port"))
    assertFalse(NetworkProxyHelper.isValidProxyUrl("ftp://proxy.example.com:21"))
    assertFalse(NetworkProxyHelper.isValidProxyUrl("http://proxy.example.com"))
    assertFalse(NetworkProxyHelper.isValidProxyUrl("http://proxy.example.com:99999"))
  }

  @Test
  fun proxyConnectionTesterMeasuresLatencyAndReportsFailures() {
    assertEquals(
      ProxyCheckResult.EmptyOrInvalid,
      ProxyConnectionTester.testConnection(""),
    )
    assertEquals(
      ProxyCheckResult.EmptyOrInvalid,
      ProxyConnectionTester.testConnection("not-valid"),
    )

    var tick = 0L
    val success =
      ProxyConnectionTester.testConnection(
        rawProxyUrl = "http://127.0.0.1:8080",
        probeUrls = listOf("https://example.org/204"),
        connectionOpener = { target, _ -> FakeHttpUrlConnection(target, responseCodeValue = 204) },
        clockNanos = {
          tick += 125_000_000L
          tick
        },
      )
    assertEquals(ProxyCheckResult.Success(latencyMs = 125L), success)

    val httpError =
      ProxyConnectionTester.testConnection(
        rawProxyUrl = "socks5://127.0.0.1:1080",
        probeUrls = listOf("https://example.org/204"),
        connectionOpener = { target, _ -> FakeHttpUrlConnection(target, responseCodeValue = 502) },
      )
    assertEquals(ProxyCheckResult.Failure("HTTP 502"), httpError)

    val ioError =
      ProxyConnectionTester.testConnection(
        rawProxyUrl = "http://127.0.0.1:8080",
        probeUrls = listOf("https://example.org/204"),
        connectionOpener = { _, _ -> throw IOException("Connection refused") },
      )
    assertEquals(ProxyCheckResult.Failure("Connection refused"), ioError)
  }

  private class FakeHttpUrlConnection(
    url: String,
    private val responseCodeValue: Int,
  ) : HttpURLConnection(URL(url)) {
    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun usingProxy(): Boolean = true
    override fun getResponseCode(): Int = responseCodeValue
  }
}

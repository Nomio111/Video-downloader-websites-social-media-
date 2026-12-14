package com.example.videodownloader.data

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkReliabilityTest {

  @Test
  fun transientDownloadErrorMatchesTimeoutsDnsSslAndHttpServerErrors() {
    assertTrue(isTransientDownloadError(SocketTimeoutException("read timed out")))
    assertTrue(isTransientDownloadError(UnknownHostException("Unable to resolve host")))
    assertTrue(isTransientDownloadError(SSLException("Connection reset by peer")))
    assertTrue(
      isTransientDownloadError(RuntimeException("wrapper", ConnectException("Failed to connect")))
    )
    assertTrue(
      isTransientDownloadError(
        IllegalStateException("ERROR: unable to download video data: HTTP Error 503: Service Unavailable")
      )
    )
    assertTrue(isTransientDownloadError(IOException("The operation timed out")))
    assertTrue(isTransientDownloadError(IllegalStateException("Connection reset by peer")))
  }

  @Test
  fun transientDownloadErrorRejectsPauseCancelAndPermanentFailures() {
    assertFalse(isTransientDownloadError(DownloadPausedException()))
    assertFalse(isTransientDownloadError(CancellationException("User cancelled")))
    assertFalse(isTransientDownloadError(IllegalStateException("HTTP Error 404: Not Found")))
    assertFalse(isTransientDownloadError(IllegalStateException("HTTP Error 403: Forbidden")))
    assertFalse(isTransientDownloadError(IllegalStateException("Unsupported URL")))
    assertFalse(isTransientDownloadError(IllegalStateException("No space left on device")))
  }
}

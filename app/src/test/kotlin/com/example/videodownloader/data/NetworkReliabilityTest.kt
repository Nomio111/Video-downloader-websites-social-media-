package com.example.videodownloader.data

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.service.DownloadQueueManager
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun formatFileSizeAndFormatEtaUseLocaleUsUnits() {
    assertEquals("512 KB", formatFileSize(512L * 1024L))
    assertEquals("1.5 MB", formatFileSize(1572864L))
    assertEquals("1.00 GB", formatFileSize(1073741824L))

    assertEquals("", formatEta(-1L))
    assertEquals("", formatEta(0L))
    assertEquals("45s", formatEta(45L))
    assertEquals("2m 05s", formatEta(125L))
    assertEquals("1h 01m", formatEta(3665L))
  }

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  @Test
  fun queueManagerPausesWhenOfflineAndAutoResumesWhenOnline() = runTest {
    val scheduler = testScheduler
    val dispatcher = StandardTestDispatcher(scheduler)
    val queueScope = CoroutineScope(SupervisorJob() + dispatcher)
    val networkStatus = MutableStateFlow(NetworkTransportStatus.UNMETERED_WIFI)
    val monitor =
      object : NetworkConnectivityMonitor {
        override val status: StateFlow<NetworkTransportStatus> = networkStatus.asStateFlow()
      }
    val firstAttemptStarted = CompletableDeferred<Unit>()
    val firstAttemptHold = CompletableDeferred<Unit>()
    val completedItem =
      DownloadedItem(
        id = "done-1",
        fileName = "clip.mp4",
        contentUri = "content://media/external/video/media/1",
        mimeType = "video/mp4",
        sizeBytes = 2048L,
      )
    val repo =
      object : VideoRepository {
        var attempts = 0
        override fun download(options: DownloadRequestOptions, processId: String): Flow<DownloadEvent> =
          flow {
            attempts++
            if (attempts == 1) {
              emit(DownloadEvent.Progress(DownloadProgress(35f, 10L, "Downloading 35%")))
              firstAttemptStarted.complete(Unit)
              firstAttemptHold.await()
            }
            emit(DownloadEvent.Completed(completedItem))
          }
        override fun cancel(processId: String) = Unit
        override suspend fun updateEngine(channel: EngineUpdateChannel) = EngineUpdateStatus.DONE
      }

    val manager =
      DownloadQueueManager(
        repository = repo,
        engineInitState = MutableStateFlow(EngineInitState.Ready),
        scope = queueScope,
        networkMonitor = monitor,
        retryDelayMsProvider = { 0L },
      )

    manager.enqueue(DownloadRequestOptions(url = "https://example.com/clip.mp4", quality = VideoQuality.P720))
    advanceUntilIdle()
    assertTrue(firstAttemptStarted.isCompleted)
    assertTrue(manager.state.value.isDownloading)

    networkStatus.value = NetworkTransportStatus.OFFLINE
    advanceUntilIdle()

    val paused = manager.state.value.pausedTask
    assertNotNull(paused)
    assertTrue(paused!!.waitingForNetwork)
    assertNull(manager.state.value.activeTask)

    networkStatus.value = NetworkTransportStatus.UNMETERED_WIFI
    advanceUntilIdle()

    assertNull(manager.state.value.pausedTask)
    assertEquals("clip.mp4", manager.state.value.completedBannerItem?.fileName)
    queueScope.cancel()
  }
}

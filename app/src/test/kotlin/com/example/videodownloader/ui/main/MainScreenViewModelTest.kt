package com.example.videodownloader.ui.main

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AppReleaseInfo
import com.example.videodownloader.data.AppUpdateDownloadEvent
import com.example.videodownloader.data.AppUpdateRepository
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.CustomSearchSource
import com.example.videodownloader.data.CustomSourceType
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadHttpHeaders
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadProgress
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.FileDownloadQueueStore
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.NetworkConnectivityMonitor
import com.example.videodownloader.data.NetworkTransportStatus
import com.example.videodownloader.data.OpdsCatalogEntry
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.PlaylistEntry
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.ProxyCheckResult
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.SpeedLimitParser
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import com.example.videodownloader.queueSummaryFor
import com.example.videodownloader.service.DownloadQueueManager
import java.io.File
import java.net.SocketTimeoutException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModelTest {
  @get:Rule val tempFolder = TemporaryFolder()
  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createHarness(
    repo: FakeVideoRepository = FakeVideoRepository(),
    settings: FakeSettingsStore = FakeSettingsStore(),
  ): Pair<MainScreenViewModel, CoroutineScope> {
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueManager = DownloadQueueManager(repo, initState, queueScope)
    val viewModel = MainScreenViewModel(repo, queueManager, settings, initState)
    return viewModel to queueScope
  }

  @Test
  fun startDownloadWithInvalidUrlSetsError() = runTest {
    val (viewModel, queueScope) = createHarness()
    viewModel.onUrlChanged("not a link")

    viewModel.startDownload()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDownloading)
    assertNotNull(viewModel.uiState.value.errorMessage)
    queueScope.cancel()
  }

  @Test
  fun startDownloadEmitsProgressAndAddsCompletedItem() = runTest {
    val repo = FakeVideoRepository()
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://youtube.com/watch?v=abc")
    viewModel.startDownload()
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertFalse(state.isDownloading)
    assertNull(state.errorMessage)
    assertEquals(100f, state.progressPercent)
    assertEquals(1, state.downloadedItems.size)
    assertEquals("sample.mp4", state.downloadedItems.first().fileName)
    assertEquals("sample.mp4", state.completedBannerItem?.fileName)

    viewModel.dismissCompletedBanner()
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.completedBannerItem)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun quality360pAudioFormatAndSubtitlesPassToRepository() = runTest {
    val repo = FakeVideoRepository()
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onQualitySelected(VideoQuality.P360)
    viewModel.onIncludeSubtitlesChanged(true)
    viewModel.onUrlChanged("https://youtube.com/watch?v=abc")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals(VideoQuality.P360, repo.recordedRequests.last().quality)
    assertTrue(repo.recordedRequests.last().includeSubtitles)

    viewModel.onQualitySelected(VideoQuality.AUDIO)
    viewModel.onAudioFormatSelected(AudioFormat.MP3)
    viewModel.onUrlChanged("https://youtube.com/watch?v=audio1")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals(VideoQuality.AUDIO, repo.recordedRequests.last().quality)
    assertEquals(AudioFormat.MP3, repo.recordedRequests.last().audioFormat)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun queueRunsMultipleDownloadsSequentially() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://youtube.com/watch?v=first")
    viewModel.startDownload()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDownloading)
    viewModel.onUrlChanged("https://youtube.com/watch?v=second")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals(1, viewModel.uiState.value.queuedTasks.size)
    gate.complete(Unit)
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDownloading)
    assertEquals(0, viewModel.uiState.value.queuedTasks.size)
    assertEquals(2, repo.recordedRequests.size)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun clipboardSuggestionAndSharedAutoDownloadWork() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore().apply { setAutoDownloadShared(true) }
    val (viewModel, queueScope) = createHarness(repo, settings)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onClipboardTextChecked("Look https://x.com/user/status/99!")
    advanceUntilIdle()
    assertEquals("https://x.com/user/status/99", viewModel.uiState.value.clipboardSuggestionUrl)

    viewModel.acceptClipboardSuggestion(startImmediately = false)
    advanceUntilIdle()
    assertEquals("https://x.com/user/status/99", viewModel.uiState.value.urlInput)
    assertNull(viewModel.uiState.value.clipboardSuggestionUrl)

    viewModel.onSharedTextReceived("https://youtube.com/watch?v=shared1")
    advanceUntilIdle()
    assertEquals("https://youtube.com/watch?v=shared1", repo.recordedRequests.last().url)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun deleteSavedItemRemovesItFromHistory() = runTest {
    val repo = FakeVideoRepository()
    val existing =
      DownloadedItem(
        id = "saved-1",
        fileName = "old.mp4",
        contentUri = "content://media/external/video/media/10",
        mimeType = "video/mp4",
        sizeBytes = 2048L,
      )
    repo.savedItems.add(existing)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }
    advanceUntilIdle()

    assertEquals(1, viewModel.uiState.value.downloadedItems.size)
    viewModel.deleteSavedItem(existing)
    advanceUntilIdle()
    assertTrue(viewModel.uiState.value.downloadedItems.isEmpty())

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun updateEngineChannelClearCacheAndCookiesWork() = runTest {
    val repo = FakeVideoRepository()
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUpdateChannelSelected(EngineUpdateChannel.NIGHTLY)
    viewModel.updateEngine()
    advanceUntilIdle()

    assertEquals(EngineUpdateChannel.NIGHTLY, repo.lastUpdateChannel)
    assertFalse(viewModel.uiState.value.isUpdatingEngine)
    assertTrue(viewModel.uiState.value.statusMessage?.contains("yt-dlp") == true)

    viewModel.clearEngineCache()
    advanceUntilIdle()
    assertTrue(repo.cacheCleared)

    viewModel.onCookiesSelected("content://cookies/1")
    advanceUntilIdle()
    assertTrue(viewModel.uiState.value.hasCookies)
    viewModel.onClearCookies()
    advanceUntilIdle()
    assertFalse(viewModel.uiState.value.hasCookies)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun defaultQualityIs720pAndChangesArePersisted() = runTest {
    val settings = FakeSettingsStore()
    val (firstViewModel, scope1) = createHarness(settings = settings)
    assertEquals(VideoQuality.P720, firstViewModel.uiState.value.selectedQuality)

    firstViewModel.onQualitySelected(VideoQuality.P1080)
    advanceUntilIdle()
    assertEquals(VideoQuality.P1080, firstViewModel.uiState.value.selectedQuality)
    scope1.cancel()

    val (reopenedViewModel, scope2) = createHarness(settings = settings)
    assertEquals(VideoQuality.P1080, reopenedViewModel.uiState.value.selectedQuality)
    scope2.cancel()
  }

  @Test
  fun formatDownloadErrorTranslates403AndBotCheck() {
    val botRaw =
      "WARNING: Your yt-dlp version (2025.11.12) is older than 90 days!\n" +
        "ERROR: [youtube] KIN0EAILYwA: Sign in to confirm you're not a bot."
    val botFormatted = formatDownloadError(botRaw)
    assertTrue(botFormatted.contains("YouTube requested verification"))
    assertTrue(botFormatted.contains("cookies.txt"))

    val forbiddenRaw = "ERROR: unable to download video data: HTTP Error 403: Forbidden"
    val forbiddenFormatted = formatDownloadError(forbiddenRaw)
    assertTrue(forbiddenFormatted.contains("403 Forbidden"))
    assertTrue(forbiddenFormatted.contains("Nightly"))

    val unsupportedFormatted =
      formatDownloadError("ERROR: Unsupported URL: https://site.example.com/clip", "https://site.example.com/clip")
    assertTrue(unsupportedFormatted.contains("Browser"))

    val site403Formatted =
      formatDownloadError("ERROR: HTTP Error 403: Forbidden", "https://site.example.com/clip")
    assertTrue(site403Formatted.contains("Browser"))
  }

  @Test
  fun formatDownloadErrorTranslatesStorageRateLimitExpiredAndExhaustedRetries() {
    val enospc = formatDownloadError("java.io.IOException: write failed: ENOSPC (No space left on device)")
    assertTrue(enospc.contains("ENOSPC"))
    assertTrue(enospc.contains("Free up space"))

    val rateLimit = formatDownloadError("ERROR: unable to download video data: HTTP Error 429: Too Many Requests")
    assertTrue(rateLimit.contains("HTTP 429"))
    assertTrue(rateLimit.contains("Wait a few minutes"))

    val notFound = formatDownloadError("ERROR: HTTP Error 404: Not Found")
    assertTrue(notFound.contains("404 / 410 / Private"))
    assertTrue(notFound.contains("cookies.txt"))

    val gone = formatDownloadError("ERROR: HTTP Error 410: Gone")
    assertTrue(gone.contains("404 / 410 / Private"))

    val privateVideo = formatDownloadError("ERROR: [youtube] abc: Private video. Sign in if you've been granted access")
    assertTrue(privateVideo.contains("404 / 410 / Private"))

    val retriesExhausted =
      formatDownloadError(
        rawMessage = "SocketTimeoutException: read timed out",
        sourceUrl = "https://example.com/video",
        exhaustedNetworkRetries = 3,
      )
    assertTrue(retriesExhausted.contains("3 automatic network retries"))
    assertTrue(retriesExhausted.contains("read timed out"))

    // Numeric IDs containing 404/410/429 must not trigger HTTP error messages.
    val unrelated = formatDownloadError("ERROR: Something failed for video 123404999")
    assertFalse(unrelated.contains("404 / 410 / Private"))
    assertFalse(unrelated.contains("HTTP 429"))
  }

  @Test
  fun startDownloadNormalizesBareDomainUrl() = runTest {
    val repo = FakeVideoRepository()
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("vimeo.com/123456")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals("https://vimeo.com/123456", repo.recordedRequests.single().url)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun enqueueCustomDownloadPreservesHeadersAndSetsLastFailedUrlOnError() = runTest {
    val repo = FakeVideoRepository(shouldFail = true)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.enqueueCustomDownload(
      DownloadRequestOptions(
        url = "https://cdn.example.com/master.m3u8",
        quality = VideoQuality.P1080,
        customTitle = "Example Site Video",
        pageUrl = "https://example.com/watch/1",
        headers =
          DownloadHttpHeaders(
            referer = "https://example.com/watch/1",
            userAgent = "TestAgent/1.0",
          ),
      ),
    )
    advanceUntilIdle()

    val request = repo.recordedRequests.single()
    assertEquals("Example Site Video", request.customTitle)
    assertEquals("https://example.com/watch/1", request.headers?.referer)
    assertEquals("https://example.com/watch/1", viewModel.uiState.value.lastFailedUrl)
    assertNotNull(viewModel.uiState.value.errorMessage)

    viewModel.onUrlChanged("https://another.example.com")
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.lastFailedUrl)
    assertNull(viewModel.uiState.value.errorMessage)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun pauseAndResumePreservesProgressAndCompletesWithSameProcessId() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    var pausedClearedCount = 0
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueManager =
      DownloadQueueManager(
        repository = repo,
        engineInitState = initState,
        scope = queueScope,
        onPausedStateCleared = { pausedClearedCount++ },
      )
    val viewModel = MainScreenViewModel(repo, queueManager, FakeSettingsStore(), initState)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://example.com/video.mp4")
    viewModel.startDownload()
    testDispatcher.scheduler.runCurrent()

    assertTrue(viewModel.uiState.value.isDownloading)
    assertEquals(40f, viewModel.uiState.value.progressPercent)
    val firstProcessId = repo.recordedProcessIds.single()

    viewModel.pauseDownload()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isDownloading)
    assertTrue(viewModel.uiState.value.isPaused)
    assertEquals(40f, viewModel.uiState.value.progressPercent)
    assertNotNull(viewModel.uiState.value.pausedTask)
    assertEquals(firstProcessId, repo.pausedProcessIds.single())

    val resumeGate = CompletableDeferred<Unit>()
    repo.resumeMetadataGate = resumeGate
    gate.complete(Unit)
    viewModel.resumeDownload()
    testDispatcher.scheduler.runCurrent()

    // Even when yt-dlp initially emits -1f (metadata) or 0f, progress stays at 40f immediately.
    assertTrue(viewModel.uiState.value.isDownloading)
    assertEquals(40f, viewModel.uiState.value.progressPercent)

    resumeGate.complete(Unit)
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isPaused)
    assertFalse(viewModel.uiState.value.isDownloading)
    assertEquals(listOf(firstProcessId, firstProcessId), repo.recordedProcessIds)
    assertEquals(1, viewModel.uiState.value.downloadedItems.size)
    assertTrue(pausedClearedCount >= 1)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun cancelPausedDownloadDeletesPartialAndStartsQueuedItem() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://example.com/first.mp4")
    viewModel.startDownload()
    testDispatcher.scheduler.runCurrent()

    viewModel.onUrlChanged("https://example.com/second.mp4")
    viewModel.startDownload()
    testDispatcher.scheduler.runCurrent()

    viewModel.pauseDownload()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isPaused)
    assertEquals(1, viewModel.uiState.value.queuedTasks.size)
    assertEquals(1, repo.recordedRequests.size)

    val pausedId = viewModel.uiState.value.pausedTask!!.task.id
    gate.complete(Unit)
    viewModel.cancelPausedDownload()
    advanceUntilIdle()

    assertTrue(pausedId in repo.cancelledProcessIds)
    assertFalse(viewModel.uiState.value.isPaused)
    assertEquals(0, viewModel.uiState.value.queuedTasks.size)
    assertEquals(2, repo.recordedRequests.size)
    assertEquals("https://example.com/second.mp4", repo.recordedRequests.last().url)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun purePlaylistUrlLoadsEntriesAllowsSelectionAndEnqueuesBatch() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo =
      FakeVideoRepository(
        firstDownloadGate = gate,
        playlistToReturn =
          PlaylistInfo(
            title = "My Playlist",
            sourceUrl = "https://www.youtube.com/playlist?list=PL123",
            entries =
              listOf(
                PlaylistEntry("v1", "Track 1", "https://www.youtube.com/watch?v=v1", 120),
                PlaylistEntry("v2", "Track 2", "https://www.youtube.com/watch?v=v2", 180),
                PlaylistEntry("v3", "Track 3", "https://www.youtube.com/watch?v=v3", 200),
              ),
          ),
      )
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://www.youtube.com/playlist?list=PL123")
    viewModel.startDownload()
    advanceUntilIdle()

    val preview = viewModel.uiState.value.playlistPreview
    assertNotNull(preview)
    assertEquals(3, viewModel.uiState.value.selectedPlaylistEntryUrls.size)

    viewModel.togglePlaylistEntry("https://www.youtube.com/watch?v=v2")
    advanceUntilIdle()
    assertEquals(2, viewModel.uiState.value.selectedPlaylistEntryUrls.size)

    viewModel.downloadSelectedPlaylistEntries()
    testDispatcher.scheduler.runCurrent()

    assertNull(viewModel.uiState.value.playlistPreview)
    assertTrue(viewModel.uiState.value.isDownloading)
    assertEquals(1, viewModel.uiState.value.queuedTasks.size)
    assertEquals("Track 3", viewModel.uiState.value.queuedTasks.single().options.customTitle)

    gate.complete(Unit)
    advanceUntilIdle()

    assertEquals(
      listOf("https://www.youtube.com/watch?v=v1", "https://www.youtube.com/watch?v=v3"),
      repo.recordedRequests.map { it.url },
    )
    assertEquals(2, viewModel.uiState.value.downloadedItems.size)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun clearQueueRemovesRemainingQueuedItemsWithoutCancellingActive() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://example.com/1")
    viewModel.startDownload()
    testDispatcher.scheduler.runCurrent()
    viewModel.onUrlChanged("https://example.com/2")
    viewModel.startDownload()
    viewModel.onUrlChanged("https://example.com/3")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals(2, viewModel.uiState.value.queuedTasks.size)
    viewModel.clearQueue()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isDownloading)
    assertEquals(0, viewModel.uiState.value.queuedTasks.size)

    gate.complete(Unit)
    advanceUntilIdle()
    assertEquals(1, repo.recordedRequests.size)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun restoresPausedDownloadAndQueueAfterRestartAndResumesWithSameTaskId() = runTest {
    val storeFile = File(tempFolder.root, "queue_paused.json")
    val store1 = FileDownloadQueueStore(storeFile)
    val gate1 = CompletableDeferred<Unit>()
    val repo1 = FakeVideoRepository(firstDownloadGate = gate1)
    val queueScope1 = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState1 = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queue1 = DownloadQueueManager(repo1, initState1, queueScope1, queueStore = store1)
    val vm1 = MainScreenViewModel(repo1, queue1, FakeSettingsStore(), initState1)

    vm1.enqueueCustomDownload(
      DownloadRequestOptions(
        url = "https://example.com/movie.mp4",
        quality = VideoQuality.P1080,
        customTitle = "Movie 1",
        headers = DownloadHttpHeaders(referer = "https://example.com"),
        allowDirectFallback = true,
      ),
    )
    testDispatcher.scheduler.runCurrent()
    vm1.enqueueCustomDownload(
      DownloadRequestOptions(
        url = "https://example.com/trailer.mp4",
        quality = VideoQuality.P720,
        customTitle = "Trailer 2",
      ),
    )
    testDispatcher.scheduler.runCurrent()

    val originalTaskId = repo1.recordedProcessIds.single()
    vm1.pauseDownload()
    advanceUntilIdle()
    assertTrue(vm1.uiState.value.isPaused)
    assertEquals(40f, vm1.uiState.value.progressPercent)

    // Simulate closing the app cleanly (process dies).
    gate1.complete(Unit)
    queueScope1.cancel()

    // Cold restart with fresh repository, scope, queue manager, and ViewModel.
    val repo2 = FakeVideoRepository()
    val queueScope2 = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState2 = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val store2 = FileDownloadQueueStore(storeFile)
    val queue2 = DownloadQueueManager(repo2, initState2, queueScope2, queueStore = store2)
    val vm2 = MainScreenViewModel(repo2, queue2, FakeSettingsStore(), initState2)

    assertTrue(vm2.uiState.value.isPaused)
    assertFalse(vm2.uiState.value.isDownloading)
    assertEquals(40f, vm2.uiState.value.progressPercent)
    assertEquals(originalTaskId, vm2.uiState.value.pausedTask?.task?.id)
    assertEquals("Movie 1", vm2.uiState.value.pausedTask?.task?.options?.customTitle)
    assertEquals("https://example.com", vm2.uiState.value.pausedTask?.task?.options?.headers?.referer)
    assertEquals(1, vm2.uiState.value.queuedTasks.size)
    assertEquals("https://example.com/trailer.mp4", vm2.uiState.value.queuedTasks.single().options.url)
    assertTrue(repo2.recordedRequests.isEmpty())

    vm2.resumeDownload()
    advanceUntilIdle()

    assertFalse(vm2.uiState.value.isPaused)
    assertFalse(vm2.uiState.value.isDownloading)
    assertTrue(vm2.uiState.value.queuedTasks.isEmpty())
    assertEquals(listOf("https://example.com/movie.mp4", "https://example.com/trailer.mp4"), repo2.recordedRequests.map { it.url })
    assertEquals(originalTaskId, repo2.recordedProcessIds.first())
    assertNull(store2.load())

    queueScope2.cancel()
  }

  @Test
  fun restoresInterruptedActiveDownloadAsPausedAfterAppKillOrReboot() = runTest {
    val storeFile = File(tempFolder.root, "queue_interrupted.json")
    val store1 = FileDownloadQueueStore(storeFile)
    val gate1 = CompletableDeferred<Unit>()
    val repo1 = FakeVideoRepository(firstDownloadGate = gate1)
    val queueScope1 = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState1 = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queue1 = DownloadQueueManager(repo1, initState1, queueScope1, queueStore = store1)

    queue1.enqueue(DownloadRequestOptions("https://example.com/live_cut.mp4", VideoQuality.P720, customTitle = "Part 1"))
    testDispatcher.scheduler.runCurrent()
    queue1.enqueue(DownloadRequestOptions("https://example.com/next.mp4", VideoQuality.P720, customTitle = "Part 2"))
    testDispatcher.scheduler.runCurrent()

    assertTrue(queue1.state.value.isDownloading)
    assertEquals(40f, queue1.state.value.progressPercent)
    val interruptedTaskId = repo1.recordedProcessIds.single()

    // Snapshot persisted JSON as it stood at the moment of SIGKILL / power loss.
    val crashSnapshotFile = File(tempFolder.root, "queue_interrupted_after_reboot.json")
    storeFile.copyTo(crashSnapshotFile, overwrite = true)
    gate1.complete(Unit)
    queueScope1.cancel()

    val repo2 = FakeVideoRepository()
    val queueScope2 = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState2 = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val store2 = FileDownloadQueueStore(crashSnapshotFile)
    val queue2 = DownloadQueueManager(repo2, initState2, queueScope2, queueStore = store2)

    assertTrue(queue2.state.value.isPaused)
    assertFalse(queue2.state.value.isDownloading)
    assertEquals(40f, queue2.state.value.progressPercent)
    assertEquals(interruptedTaskId, queue2.state.value.pausedTask?.task?.id)
    assertEquals(1, queue2.state.value.queuedTasks.size)

    queue2.resumePaused()
    advanceUntilIdle()

    assertEquals(interruptedTaskId, repo2.recordedProcessIds.first())
    assertEquals(2, repo2.recordedRequests.size)
    assertNull(store2.load())

    queueScope2.cancel()
  }

  @Test
  fun cancellingRestoredQueueClearsPersistedStoreFile() = runTest {
    val storeFile = File(tempFolder.root, "queue_cancel.json")
    val store1 = FileDownloadQueueStore(storeFile)
    val gate1 = CompletableDeferred<Unit>()
    val queueScope1 = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState1 = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queue1 = DownloadQueueManager(FakeVideoRepository(firstDownloadGate = gate1), initState1, queueScope1, queueStore = store1)

    queue1.enqueue(DownloadRequestOptions("https://example.com/a.mp4", VideoQuality.P720))
    testDispatcher.scheduler.runCurrent()
    queue1.pauseActive()
    advanceUntilIdle()
    assertTrue(storeFile.exists())
    queueScope1.cancel()

    val repo2 = FakeVideoRepository()
    val queueScope2 = CoroutineScope(SupervisorJob() + testDispatcher)
    val queue2 = DownloadQueueManager(repo2, MutableStateFlow<EngineInitState>(EngineInitState.Ready), queueScope2, queueStore = FileDownloadQueueStore(storeFile))
    val pausedId = queue2.state.value.pausedTask!!.task.id

    queue2.cancelPaused()
    advanceUntilIdle()

    assertTrue(pausedId in repo2.cancelledProcessIds)
    assertFalse(storeFile.exists())
    queueScope2.cancel()
  }

  @Test
  fun startDownloadWithCutSectionPassesNormalizedTimeRangeAndRejectsInvalidInterval() = runTest {
    val repo = FakeVideoRepository()
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://youtube.com/watch?v=podcast1")
    viewModel.onCutSectionEnabledChanged(true)

    // Empty start & end rejected when Cut fragment is active.
    viewModel.startDownload()
    advanceUntilIdle()
    assertTrue(repo.recordedRequests.isEmpty())
    assertNotNull(viewModel.uiState.value.errorMessage)

    // Reversed interval rejected.
    viewModel.onCutStartChanged("03:45")
    viewModel.onCutEndChanged("01:20")
    viewModel.startDownload()
    advanceUntilIdle()
    assertTrue(repo.recordedRequests.isEmpty())
    assertNotNull(viewModel.uiState.value.errorMessage)

    // Pure playlist URL rejected while Cut fragment is active.
    viewModel.onUrlChanged("https://www.youtube.com/playlist?list=PL123")
    viewModel.onCutStartChanged("01:20")
    viewModel.onCutEndChanged("03:45")
    viewModel.startDownload()
    advanceUntilIdle()
    assertTrue(repo.recordedRequests.isEmpty())
    assertNotNull(viewModel.uiState.value.errorMessage)

    // Valid video + valid interval enqueues DownloadTimeRange(80, 225).
    viewModel.onUrlChanged("https://youtube.com/watch?v=podcast1")
    viewModel.startDownload()
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.errorMessage)
    assertEquals(1, repo.recordedRequests.size)
    assertEquals(DownloadTimeRange(80L, 225L), repo.recordedRequests.single().timeRange)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun autoFetchesVideoPreviewWithDebounceUsesCacheAndPassesTitleToDownload() = runTest {
    val preview =
      VideoPreviewInfo(
        sourceUrl = "https://youtube.com/watch?v=demo1",
        title = "Kotlin Coroutines Deep Dive",
        uploader = "Android Dev",
        durationSeconds = 900,
        thumbnailUrl = "https://img.example.com/demo1.jpg",
        estimatedSizesByQuality =
          mapOf(
            VideoQuality.P1080 to 150_000_000L,
            VideoQuality.P720 to 80_000_000L,
            VideoQuality.AUDIO to 6_000_000L,
          ),
      )
    val repo = FakeVideoRepository(previewToReturn = preview)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://youtube.com/watch?v=demo1")
    advanceUntilIdle()

    assertEquals(1, repo.previewFetchCount)
    assertEquals(preview, viewModel.uiState.value.videoPreview)
    assertFalse(viewModel.uiState.value.previewError)

    // Clearing and re-entering same URL reuses cached preview without extra fetch.
    viewModel.onUrlChanged("")
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.videoPreview)
    viewModel.onUrlChanged("https://youtube.com/watch?v=demo1")
    advanceUntilIdle()
    assertEquals(1, repo.previewFetchCount)
    assertEquals(preview, viewModel.uiState.value.videoPreview)

    // Explicit refresh bypasses cache.
    viewModel.refreshVideoPreview()
    advanceUntilIdle()
    assertEquals(2, repo.previewFetchCount)

    // Starting download reuses fetched preview title.
    viewModel.startDownload()
    advanceUntilIdle()
    assertEquals("Kotlin Coroutines Deep Dive", repo.recordedRequests.single().customTitle)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun previewFailureMarksPreviewErrorQuietlyWithoutBlockingDownload() = runTest {
    val repo = FakeVideoRepository(shouldFailPreview = true)
    val (viewModel, queueScope) = createHarness(repo)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://example.com/stream/page", immediatePreview = true)
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.videoPreview)
    assertTrue(viewModel.uiState.value.previewError)
    // Quiet preview failure must not show an error banner on the main form.
    assertNull(viewModel.uiState.value.errorMessage)

    viewModel.startDownload()
    advanceUntilIdle()
    assertEquals(1, repo.recordedRequests.size)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun autoCheckAppUpdatesRespectsSevenDayIntervalSkipAndDisableToggle() = runTest {
    val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
    var nowMs = 10_000_000_000L
    val releaseV11 =
      AppReleaseInfo(
        tagName = "v1.1",
        normalizedVersion = "1.1",
        title = "Release 1.1",
        releaseNotes = "- Fixed bug",
        apkDownloadUrl = "https://example.com/v1.1.apk",
        apkFileName = "app-v1.1.apk",
        apkSizeBytes = 74_000_000L,
        releasePageUrl = "https://github.com/example/releases/v1.1",
      )
    val updateRepo = FakeAppUpdateRepository(releaseToReturn = releaseV11, tempDir = tempFolder.root)
    val settings = FakeSettingsStore()
    val repo = FakeVideoRepository()
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val queue = DownloadQueueManager(repo, initState, queueScope)

    // 1. Initial launch checks automatically and shows dialog for newer release.
    val vm1 = MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { nowMs }
    advanceUntilIdle()
    assertEquals(1, updateRepo.fetchCount)
    assertTrue(vm1.uiState.value.showAppUpdateDialog)
    assertEquals("v1.1", vm1.uiState.value.availableAppUpdate?.tagName)
    assertEquals(nowMs, settings.getLastAppUpdateCheckMs())

    // Skip v1.1.
    vm1.dismissAppUpdateDialog(skipThisVersion = true)
    advanceUntilIdle()
    assertFalse(vm1.uiState.value.showAppUpdateDialog)

    // 2. Relaunch 3 days later (< 7 days): must not query GitHub.
    nowMs += 3L * 24L * 60L * 60L * 1000L
    MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { nowMs }
    advanceUntilIdle()
    assertEquals(1, updateRepo.fetchCount)

    // 3. Relaunch after 7 days: checks GitHub, sees skipped v1.1, stays hidden.
    nowMs += sevenDaysMs
    val vm3 = MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { nowMs }
    advanceUntilIdle()
    assertEquals(2, updateRepo.fetchCount)
    assertFalse(vm3.uiState.value.showAppUpdateDialog)

    // 4. Newer release v1.2 after another 7 days DOES show dialog.
    nowMs += sevenDaysMs
    updateRepo.releaseToReturn = releaseV11.copy(tagName = "v1.2", normalizedVersion = "1.2")
    val vm4 = MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { nowMs }
    advanceUntilIdle()
    assertEquals(3, updateRepo.fetchCount)
    assertTrue(vm4.uiState.value.showAppUpdateDialog)
    assertEquals("v1.2", vm4.uiState.value.availableAppUpdate?.tagName)

    // 5. Turning off auto-check hides dialog and skips automatic checks on future launches.
    vm4.onAutoCheckAppUpdatesChanged(false)
    advanceUntilIdle()
    assertFalse(vm4.uiState.value.autoCheckAppUpdates)
    assertFalse(vm4.uiState.value.showAppUpdateDialog)

    nowMs += sevenDaysMs
    MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { nowMs }
    advanceUntilIdle()
    assertEquals(3, updateRepo.fetchCount)

    queueScope.cancel()
  }

  @Test
  fun manualUpdateCheckAndApkDownloadEmitInstallEvent() = runTest {
    val releaseV11 =
      AppReleaseInfo(
        tagName = "v1.1",
        normalizedVersion = "1.1",
        title = "Update 1.1",
        releaseNotes = "Changelog notes",
        apkDownloadUrl = "https://example.com/v1.1.apk",
        apkFileName = "video-downloader-1.1.apk",
        apkSizeBytes = 1024L,
        releasePageUrl = "https://github.com/example/releases/v1.1",
      )
    val settings = FakeSettingsStore().apply { setAutoCheckAppUpdatesEnabled(false) }
    val updateRepo = FakeAppUpdateRepository(releaseToReturn = releaseV11, tempDir = tempFolder.root)
    val repo = FakeVideoRepository()
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val queue = DownloadQueueManager(repo, initState, queueScope)
    val vm = MainScreenViewModel(repo, queue, settings, initState, updateRepo, "1.0") { 1_000L }

    val emittedFiles = mutableListOf<File>()
    val installCollector = launch { vm.apkInstallEvents.collect { emittedFiles += it } }

    // Manual check still works even when auto-check toggle is disabled.
    vm.checkForAppUpdatesManually()
    advanceUntilIdle()
    assertEquals(1, updateRepo.fetchCount)
    assertTrue(vm.uiState.value.showAppUpdateDialog)

    // Download & trigger install event.
    vm.downloadAndInstallAppUpdate()
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isDownloadingAppUpdate)
    assertEquals(100f, vm.uiState.value.appUpdateDownloadProgress)
    assertNotNull(vm.uiState.value.appUpdateDownloadedApkPath)
    assertEquals(1, emittedFiles.size)
    assertTrue(emittedFiles.single().isFile)

    installCollector.cancel()
    queueScope.cancel()
  }

  @Test
  fun removeSponsorsTogglePersistsAndPassesFlagToDownloads() = runTest {
    val settings = FakeSettingsStore()
    val repo = FakeVideoRepository()
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queue = DownloadQueueManager(repo, initState, queueScope)
    val vm1 = MainScreenViewModel(repo, queue, settings, initState)
    val collectorJob = launch { vm1.uiState.collect {} }

    assertFalse(vm1.uiState.value.removeSponsors)
    vm1.onRemoveSponsorsChanged(true)
    advanceUntilIdle()
    assertTrue(vm1.uiState.value.removeSponsors)
    assertTrue(settings.getRemoveSponsors())

    vm1.onUrlChanged("https://www.youtube.com/watch?v=sponsor123")
    vm1.startDownload()
    advanceUntilIdle()

    assertEquals(1, repo.recordedRequests.size)
    assertTrue(repo.recordedRequests.single().removeSponsors)

    // Restores persisted toggle cleanly in a new ViewModel instance.
    val vm2 = MainScreenViewModel(repo, queue, settings, initState)
    assertTrue(vm2.uiState.value.removeSponsors)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun embedAudioMetadataDefaultsEnabledCanBeDisabledAndPersists() = runTest {
    val settings = FakeSettingsStore()
    val repo = FakeVideoRepository()
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queue = DownloadQueueManager(repo, initState, queueScope)
    val vm1 = MainScreenViewModel(repo, queue, settings, initState)
    val collectorJob = launch { vm1.uiState.collect {} }

    assertTrue(vm1.uiState.value.embedAudioMetadata)
    vm1.onQualitySelected(VideoQuality.AUDIO)
    vm1.onAudioFormatSelected(AudioFormat.MP3)
    vm1.onUrlChanged("https://youtube.com/watch?v=song1")
    vm1.startDownload()
    advanceUntilIdle()

    assertTrue(repo.recordedRequests.last().embedAudioMetadata)

    vm1.onEmbedAudioMetadataChanged(false)
    advanceUntilIdle()
    assertFalse(vm1.uiState.value.embedAudioMetadata)
    assertFalse(settings.getEmbedAudioMetadata())

    vm1.onUrlChanged("https://youtube.com/watch?v=song2")
    vm1.startDownload()
    advanceUntilIdle()
    assertFalse(repo.recordedRequests.last().embedAudioMetadata)

    val vm2 = MainScreenViewModel(repo, queue, settings, initState)
    assertFalse(vm2.uiState.value.embedAudioMetadata)

    collectorJob.cancel()
    queueScope.cancel()
  }
  @Test
  fun autoRetryRecoversFromTransientNetworkDropsPreservingProgress() = runTest {
    val repo =
      FakeVideoRepository(
        transientFailuresBeforeSuccess = 2,
        transientFailureProgressPercent = 40f,
      )
    val settings = FakeSettingsStore()
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueManager =
      DownloadQueueManager(
        repository = repo,
        engineInitState = initState,
        scope = queueScope,
        retryDelayMsProvider = { 1_000L },
      )
    val viewModel = MainScreenViewModel(repo, queueManager, settings, initState)
    val observedProgresses = mutableListOf<Float>()
    val collectorJob =
      launch {
        queueManager.state.collect { state ->
          if (state.isDownloading) {
            observedProgresses += state.progressPercent
          }
        }
      }

    viewModel.onUrlChanged("https://example.com/flaky-video")
    viewModel.startDownload()
    advanceTimeBy(5_000L)
    advanceUntilIdle()

    assertEquals(3, repo.recordedRequests.size)
    assertEquals(1, repo.recordedProcessIds.distinct().size)
    assertTrue(repo.cancelledProcessIds.isEmpty())
    assertNull(viewModel.uiState.value.errorMessage)
    assertEquals(1, viewModel.uiState.value.downloadedItems.size)
    val reachedForty = observedProgresses.indexOfFirst { it >= 40f }
    assertTrue(reachedForty >= 0)
    assertTrue(observedProgresses.drop(reachedForty).none { it < 40f })

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun autoRetryStopsAndCancelsAfterExceedingRetryLimit() = runTest {
    val repo = FakeVideoRepository(transientFailuresBeforeSuccess = 5)
    val settings = FakeSettingsStore()
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueManager =
      DownloadQueueManager(
        repository = repo,
        engineInitState = initState,
        scope = queueScope,
        retryDelayMsProvider = { 500L },
      )
    val viewModel = MainScreenViewModel(repo, queueManager, settings, initState)
    val collectorJob = launch { viewModel.uiState.collect {} }

    viewModel.onUrlChanged("https://example.com/always-offline")
    viewModel.startDownload()
    advanceUntilIdle()

    assertEquals(4, repo.recordedRequests.size)
    assertEquals(1, repo.cancelledProcessIds.size)
    assertTrue(viewModel.uiState.value.downloadedItems.isEmpty())
    assertNotNull(viewModel.uiState.value.errorMessage)

    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun wifiOnlyBlocksCellularAutoPausesOnSwitchAndAutoResumesOnWifiOrToggleOff() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    val settings = FakeSettingsStore()
    val networkMonitor = FakeNetworkConnectivityMonitor(NetworkTransportStatus.METERED_OR_MOBILE)
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val queueManager =
      DownloadQueueManager(
        repository = repo,
        engineInitState = initState,
        scope = queueScope,
        networkMonitor = networkMonitor,
        initialWifiOnly = settings.isWifiOnlyDownloadsEnabled(),
      )
    val viewModel = MainScreenViewModel(repo, queueManager, settings, initState)
    val collectorJob = launch { viewModel.uiState.collect {} }

    assertFalse(viewModel.uiState.value.wifiOnlyDownloads)
    viewModel.onWifiOnlyDownloadsChanged(true)
    advanceUntilIdle()
    assertTrue(settings.isWifiOnlyDownloadsEnabled())
    assertTrue(viewModel.uiState.value.wifiOnlyDownloads)

    // Starting on cellular queues into Waiting for Wi-Fi without launching repo.
    viewModel.onUrlChanged("https://example.com/wifi-only-video")
    viewModel.startDownload()
    advanceUntilIdle()
    assertTrue(repo.recordedRequests.isEmpty())
    assertTrue(viewModel.uiState.value.isPaused)
    assertEquals(true, queueManager.state.value.pausedTask?.waitingForWifi)

    // Switching to unmetered Wi-Fi automatically starts the download (reaches 40% gate).
    networkMonitor.setStatus(NetworkTransportStatus.UNMETERED_WIFI)
    advanceUntilIdle()
    assertEquals(1, repo.recordedRequests.size)
    assertTrue(viewModel.uiState.value.isDownloading)
    assertEquals(40f, viewModel.uiState.value.progressPercent, 0.1f)

    // Switching back to cellular mid-download pauses automatically and marks waitingForWifi.
    networkMonitor.setStatus(NetworkTransportStatus.METERED_OR_MOBILE)
    advanceUntilIdle()
    assertEquals(1, repo.pausedProcessIds.size)
    assertTrue(viewModel.uiState.value.isPaused)
    assertEquals(true, queueManager.state.value.pausedTask?.waitingForWifi)
    assertEquals(40f, viewModel.uiState.value.progressPercent, 0.1f)

    // Turning off Wi-Fi only allows immediate auto-resume even while still on cellular.
    viewModel.onWifiOnlyDownloadsChanged(false)
    advanceUntilIdle()
    assertFalse(settings.isWifiOnlyDownloadsEnabled())
    assertEquals(2, repo.recordedRequests.size)
    assertEquals(1, viewModel.uiState.value.downloadedItems.size)
    assertFalse(viewModel.uiState.value.isPaused)

    // Manual pause must stay paused when switching away from and back to Wi-Fi.
    val gate2 = CompletableDeferred<Unit>()
    val manualRepo = FakeVideoRepository(firstDownloadGate = gate2)
    val manualMonitor = FakeNetworkConnectivityMonitor(NetworkTransportStatus.UNMETERED_WIFI)
    val manualManager =
      DownloadQueueManager(
        repository = manualRepo,
        engineInitState = initState,
        scope = queueScope,
        networkMonitor = manualMonitor,
        initialWifiOnly = true,
      )
    val manualSettings = FakeSettingsStore().apply { setWifiOnlyDownloadsEnabled(true) }
    val manualViewModel = MainScreenViewModel(manualRepo, manualManager, manualSettings, initState)
    val manualCollector = launch { manualViewModel.uiState.collect {} }
    advanceUntilIdle()

    manualViewModel.onUrlChanged("https://example.com/manual-pause")
    manualViewModel.startDownload()
    advanceUntilIdle()
    manualViewModel.pauseDownload()
    advanceUntilIdle()
    assertTrue(manualViewModel.uiState.value.isPaused)
    assertEquals(false, manualManager.state.value.pausedTask?.waitingForWifi)

    manualMonitor.setStatus(NetworkTransportStatus.METERED_OR_MOBILE)
    advanceUntilIdle()
    manualMonitor.setStatus(NetworkTransportStatus.UNMETERED_WIFI)
    advanceUntilIdle()
    assertEquals(1, manualRepo.recordedRequests.size)
    assertTrue(manualViewModel.uiState.value.isPaused)

    manualCollector.cancel()
    collectorJob.cancel()
    queueScope.cancel()
  }

  @Test
  fun downloadFolderSelectionAndResetPersistAndRefreshSavedItems() = runTest {
    val saved =
      DownloadedItem(
        id = "saf-1",
        fileName = "custom_folder_video.mp4",
        contentUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FVideos/document/1",
        mimeType = "video/mp4",
        sizeBytes = 2048L,
        savedLocation = "Download/Videos",
      )
    val repo = FakeVideoRepository().apply { savedItems += saved }
    val settings = FakeSettingsStore()
    val (vm1, scope1) = createHarness(repo = repo, settings = settings)
    val job1 = launch { vm1.uiState.collect {} }
    advanceUntilIdle()

    assertNull(vm1.uiState.value.downloadFolderUri)
    assertNull(vm1.uiState.value.downloadFolderLabel)

    val treeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FVideos"
    vm1.onDownloadFolderSelected(treeUri, "Download/Videos")
    advanceUntilIdle()

    assertEquals(treeUri, vm1.uiState.value.downloadFolderUri)
    assertEquals("Download/Videos", vm1.uiState.value.downloadFolderLabel)
    assertEquals(treeUri, settings.getDownloadFolderUri())
    assertEquals("Download/Videos", settings.getDownloadFolderLabel())
    assertEquals(1, vm1.uiState.value.downloadedItems.size)

    // Re-creating ViewModel restores persisted folder selection.
    val (vm2, scope2) = createHarness(repo = repo, settings = settings)
    val job2 = launch { vm2.uiState.collect {} }
    advanceUntilIdle()
    assertEquals(treeUri, vm2.uiState.value.downloadFolderUri)
    assertEquals("Download/Videos", vm2.uiState.value.downloadFolderLabel)

    vm2.onResetDownloadFolder()
    advanceUntilIdle()
    assertNull(vm2.uiState.value.downloadFolderUri)
    assertNull(vm2.uiState.value.downloadFolderLabel)
    assertNull(settings.getDownloadFolderUri())
    assertNull(settings.getDownloadFolderLabel())

    job1.cancel()
    job2.cancel()
    scope1.cancel()
    scope2.cancel()
  }

  @Test
  fun audioBitrateAndLyricsSettingsPersistAndPassIntoAudioDownloads() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val (vm1, scope1) = createHarness(repo = repo, settings = settings)
    val job1 = launch { vm1.uiState.collect {} }
    advanceUntilIdle()

    assertEquals(AudioBitrate.AUTO, vm1.uiState.value.selectedAudioBitrate)
    assertTrue(vm1.uiState.value.embedLyrics)

    vm1.onQualitySelected(VideoQuality.AUDIO)
    vm1.onAudioFormatSelected(AudioFormat.OPUS)
    vm1.onAudioBitrateSelected(AudioBitrate.K320)
    vm1.onEmbedLyricsChanged(false)
    vm1.onUrlChanged("https://youtube.com/watch?v=music1")
    vm1.startDownload()
    advanceUntilIdle()

    val req = repo.recordedRequests.last()
    assertEquals(AudioFormat.OPUS, req.audioFormat)
    assertEquals(AudioBitrate.K320, req.audioBitrate)
    assertFalse(req.embedLyrics)

    val (vm2, scope2) = createHarness(repo = repo, settings = settings)
    val job2 = launch { vm2.uiState.collect {} }
    advanceUntilIdle()
    assertEquals(AudioFormat.OPUS, vm2.uiState.value.selectedAudioFormat)
    assertEquals(AudioBitrate.K320, vm2.uiState.value.selectedAudioBitrate)
    assertFalse(vm2.uiState.value.embedLyrics)

    job1.cancel()
    job2.cancel()
    scope1.cancel()
    scope2.cancel()
  }

  @Test
  fun enqueueCustomDownloadReturnsFalseWhenEngineInitializingAndTrueWhenReady() = runTest {
    val queueScope = CoroutineScope(SupervisorJob() + testDispatcher)
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val queueManager = DownloadQueueManager(repo, initState, queueScope)
    val viewModel = MainScreenViewModel(repo, queueManager, settings, initState)
    val job = launch { viewModel.uiState.collect {} }
    advanceUntilIdle()

    val options =
      DownloadRequestOptions(
        url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        quality = VideoQuality.AUDIO,
      )

    assertFalse(viewModel.enqueueCustomDownload(options))
    advanceUntilIdle()
    assertNotNull(viewModel.uiState.value.errorMessage)
    assertFalse(viewModel.enqueueCustomDownloads(listOf(options)))
    advanceUntilIdle()
    assertTrue(repo.recordedRequests.isEmpty())

    assertFalse(viewModel.enqueueCustomDownloads(emptyList()))

    initState.value = EngineInitState.Ready
    advanceUntilIdle()

    assertTrue(viewModel.enqueueCustomDownload(options))
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.errorMessage)
    assertEquals(1, repo.recordedRequests.size)

    job.cancel()
    queueScope.cancel()
  }

  @Test
  fun removeFromHistoryHidesItemPersistentlyWithoutDeletingFile() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val first =
      DownloadedItem(
        id = "saved-1",
        fileName = "clip_one.mp4",
        contentUri = "content://media/external/video/media/101",
        mimeType = "video/mp4",
        sizeBytes = 2048L,
      )
    val second =
      DownloadedItem(
        id = "saved-2",
        fileName = "clip_two.mp4",
        contentUri = "content://media/external/video/media/102",
        mimeType = "video/mp4",
        sizeBytes = 4096L,
      )
    repo.savedItems.addAll(listOf(first, second))

    val (vm1, scope1) = createHarness(repo = repo, settings = settings)
    val job1 = launch { vm1.uiState.collect {} }
    advanceUntilIdle()
    assertEquals(2, vm1.uiState.value.downloadedItems.size)

    vm1.removeFromHistory(first)
    advanceUntilIdle()

    // File stays intact in repository storage, but disappears from history even after refresh.
    assertEquals(2, repo.savedItems.size)
    assertEquals(listOf(second), vm1.uiState.value.downloadedItems)
    vm1.refreshSavedItems()
    advanceUntilIdle()
    assertEquals(listOf(second), vm1.uiState.value.downloadedItems)

    // Persists across ViewModel restart with the same SettingsStore.
    val (vm2, scope2) = createHarness(repo = repo, settings = settings)
    val job2 = launch { vm2.uiState.collect {} }
    advanceUntilIdle()
    assertEquals(listOf(second), vm2.uiState.value.downloadedItems)

    // Undo / restore brings it back.
    vm2.restoreToHistory(listOf(first))
    advanceUntilIdle()
    assertEquals(listOf(first, second), vm2.uiState.value.downloadedItems)

    job1.cancel()
    job2.cancel()
    scope1.cancel()
    scope2.cancel()
  }

  @Test
  fun clearDownloadHistoryAndRestoreWorkWithoutDeletingFiles() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val item =
      DownloadedItem(
        id = "saved-10",
        fileName = "track.mp3",
        contentUri = "content://media/external/audio/media/10",
        mimeType = "audio/mpeg",
        sizeBytes = 5_000_000L,
      )
    repo.savedItems.add(item)

    val (vm, scope) = createHarness(repo = repo, settings = settings)
    val job = launch { vm.uiState.collect {} }
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.downloadedItems.size)

    vm.clearDownloadHistory()
    advanceUntilIdle()
    assertTrue(vm.uiState.value.downloadedItems.isEmpty())
    assertEquals(1, repo.savedItems.size)

    vm.refreshSavedItems()
    advanceUntilIdle()
    assertTrue(vm.uiState.value.downloadedItems.isEmpty())

    vm.restoreToHistory(listOf(item))
    advanceUntilIdle()
    assertEquals(listOf(item), vm.uiState.value.downloadedItems)

    job.cancel()
    scope.cancel()
  }

  @Test
  fun onUseBrowserCookiesChangedPersistsPreference() = runTest {
    val settings = FakeSettingsStore()
    val (vm1, scope1) = createHarness(settings = settings)
    val job1 = launch { vm1.uiState.collect {} }
    advanceUntilIdle()
    assertTrue(vm1.uiState.value.useBrowserCookies)

    vm1.onUseBrowserCookiesChanged(false)
    advanceUntilIdle()
    assertFalse(vm1.uiState.value.useBrowserCookies)
    assertFalse(settings.isUseBrowserCookiesEnabled())

    val (vm2, scope2) = createHarness(settings = settings)
    val job2 = launch { vm2.uiState.collect {} }
    advanceUntilIdle()
    assertFalse(vm2.uiState.value.useBrowserCookies)

    job1.cancel()
    job2.cancel()
    scope1.cancel()
    scope2.cancel()
  }

  @Test
  fun queueSummaryForScopesActivePausedAndErrorStateToOriginTab() {
    val musicTask =
      QueuedDownloadTask(
        id = "m1",
        options =
          DownloadRequestOptions(
            url = "https://soundcloud.com/artist/track",
            quality = VideoQuality.AUDIO,
            customTitle = "Artist - Track",
            origin = DownloadOrigin.MUSIC,
          ),
      )

    val activeMusicState =
      MainUiState(
        isDownloading = true,
        activeTask = musicTask,
        progressPercent = 42f,
        statusMessage = "Downloading audio...",
      )
    val musicSummary = activeMusicState.queueSummaryFor(DownloadOrigin.MUSIC)
    assertTrue(musicSummary.isDownloading)
    assertFalse(musicSummary.isPaused)
    assertEquals("Artist - Track", musicSummary.activeTrackLabel)
    assertEquals(42f, musicSummary.progressPercent, 0.01f)
    assertEquals("Downloading audio...", musicSummary.statusMessage)

    val moviesSummary = activeMusicState.queueSummaryFor(DownloadOrigin.MOVIES)
    assertFalse(moviesSummary.isDownloading)
    assertFalse(moviesSummary.isPaused)
    assertNull(moviesSummary.activeTrackLabel)
    assertNull(moviesSummary.statusMessage)
    assertNull(moviesSummary.errorMessage)

    val booksSummary = activeMusicState.queueSummaryFor(DownloadOrigin.BOOKS)
    assertFalse(booksSummary.isDownloading)
    assertFalse(booksSummary.isPaused)
    assertNull(booksSummary.activeTrackLabel)
    assertNull(booksSummary.statusMessage)
    assertNull(booksSummary.errorMessage)

    val pausedMusicState =
      MainUiState(
        isPaused = true,
        pausedTask = PausedDownloadTask(task = musicTask, progressPercent = 55f, etaSeconds = 12L, statusMessage = "Paused"),
        progressPercent = 55f,
        statusMessage = "Paused",
      )
    assertTrue(pausedMusicState.queueSummaryFor(DownloadOrigin.MUSIC).isPaused)
    assertFalse(pausedMusicState.queueSummaryFor(DownloadOrigin.MOVIES).isPaused)
    assertFalse(pausedMusicState.queueSummaryFor(DownloadOrigin.BOOKS).isPaused)

    val failedMusicState =
      MainUiState(
        errorMessage = "HTTP 403",
        lastFailedOrigin = DownloadOrigin.MUSIC,
      )
    assertEquals("HTTP 403", failedMusicState.queueSummaryFor(DownloadOrigin.MUSIC).errorMessage)
    assertNull(failedMusicState.queueSummaryFor(DownloadOrigin.MOVIES).errorMessage)
    assertNull(failedMusicState.queueSummaryFor(DownloadOrigin.BOOKS).errorMessage)
  }

  @Test
  fun directGifUrlProducesInstantPreviewWithoutRunningYtDlpPreview() = runTest {
    val (vm, scope) = createHarness()
    val collectJob = launch { vm.uiState.collect {} }

    vm.onUrlChanged("https://media.giphy.com/media/abc/funny_cat.gif")
    advanceUntilIdle()

    val preview = vm.uiState.value.videoPreview
    assertNotNull(preview)
    assertEquals("funny cat", preview!!.title)
    assertEquals("media.giphy.com", preview.uploader)
    assertEquals("https://media.giphy.com/media/abc/funny_cat.gif", preview.thumbnailUrl)
    assertFalse(vm.uiState.value.previewError)

    collectJob.cancel()
    scope.cancel()
  }

  @Test
  fun moveQueuedTaskToTopPromotesTaskToFrontOfQueue() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repo = FakeVideoRepository(firstDownloadGate = gate)
    val (vm, scope) = createHarness(repo = repo)
    val job = launch { vm.uiState.collect {} }

    vm.onUrlChanged("https://example.com/1")
    vm.startDownload()
    testDispatcher.scheduler.runCurrent()

    vm.onUrlChanged("https://example.com/2")
    vm.startDownload()
    vm.onUrlChanged("https://example.com/3")
    vm.startDownload()
    advanceUntilIdle()

    val queuedBefore = vm.uiState.value.queuedTasks
    assertEquals(listOf("https://example.com/2", "https://example.com/3"), queuedBefore.map { it.options.url })

    vm.moveQueuedTaskToTop(queuedBefore[1].id)
    advanceUntilIdle()

    val queuedAfter = vm.uiState.value.queuedTasks
    assertEquals(listOf("https://example.com/3", "https://example.com/2"), queuedAfter.map { it.options.url })

    gate.complete(Unit)
    advanceUntilIdle()
    assertEquals(
      listOf("https://example.com/1", "https://example.com/3", "https://example.com/2"),
      repo.recordedRequests.map { it.url },
    )

    job.cancel()
    scope.cancel()
  }

  @Test
  fun retryLastFailedDownloadReEnqueuesExactFailedOptions() = runTest {
    val repo = FakeVideoRepository(shouldFail = true)
    val (vm, scope) = createHarness(repo = repo)
    val job = launch { vm.uiState.collect {} }

    vm.onQualitySelected(VideoQuality.P1080)
    vm.onAudioLanguageSelected(MediaLanguagePreference.ORIGINAL)
    vm.onIncludeSubtitlesChanged(true)
    vm.onSubtitleLanguageSelected(MediaLanguagePreference.RU)
    vm.onUrlChanged("https://example.com/fail-once.mp4")
    vm.startDownload()
    advanceUntilIdle()

    assertNotNull(vm.uiState.value.errorMessage)
    assertTrue(vm.uiState.value.canRetryLastFailed)

    repo.shouldFail = false
    vm.retryLastFailedDownload()
    advanceUntilIdle()

    assertNull(vm.uiState.value.errorMessage)
    assertFalse(vm.uiState.value.canRetryLastFailed)
    assertEquals(2, repo.recordedRequests.size)
    val retried = repo.recordedRequests.last()
    assertEquals("https://example.com/fail-once.mp4", retried.url)
    assertEquals(VideoQuality.P1080, retried.quality)
    assertEquals(MediaLanguagePreference.ORIGINAL, retried.audioLanguage)
    assertEquals(MediaLanguagePreference.RU, retried.subtitleLanguage)

    job.cancel()
    scope.cancel()
  }

  @Test
  fun proxyCheckSpeedLimitAndTrackLanguagePreferencesUpdateState() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val scope = CoroutineScope(SupervisorJob() + testDispatcher)
    val qm =
      DownloadQueueManager(
        repository = repo,
        engineInitState = MutableStateFlow(EngineInitState.Ready),
        scope = scope,
      )
    val vm =
      MainScreenViewModel(
        repository = repo,
        queueManager = qm,
        settings = settings,
        initialEngineState = MutableStateFlow(EngineInitState.Ready),
        proxyTester = { raw ->
          if (raw?.contains("ok") == true) {
            ProxyCheckResult.Success(88L)
          } else {
            ProxyCheckResult.Failure("timeout")
          }
        },
        ioDispatcher = testDispatcher,
      )
    val job = launch { vm.uiState.collect {} }

    vm.checkProxyConnection("invalid")
    advanceUntilIdle()
    assertEquals(ProxyCheckResult.EmptyOrInvalid, vm.uiState.value.proxyCheckResult)

    vm.checkProxyConnection("http://ok.proxy:8080")
    advanceUntilIdle()
    assertEquals(ProxyCheckResult.Success(88L), vm.uiState.value.proxyCheckResult)
    assertFalse(vm.uiState.value.isTestingProxy)

    vm.clearProxyCheckResult()
    advanceUntilIdle()
    assertNull(vm.uiState.value.proxyCheckResult)

    assertFalse(vm.onDownloadSpeedLimitSaved("not-a-speed"))
    assertTrue(vm.onDownloadSpeedLimitSaved("2.5"))
    assertEquals("2.5", settings.getDownloadSpeedLimit())
    assertEquals(2_621_440L, SpeedLimitParser.globalLimitBytesPerSecond)

    assertTrue(vm.onDownloadSpeedLimitSaved(""))
    assertNull(settings.getDownloadSpeedLimit())
    assertNull(SpeedLimitParser.globalLimitBytesPerSecond)

    vm.onAudioLanguageSelected(MediaLanguagePreference.RU)
    vm.onSubtitleLanguageSelected(MediaLanguagePreference.EN)
    advanceUntilIdle()
    assertEquals(MediaLanguagePreference.RU, vm.uiState.value.selectedAudioLanguage)
    assertEquals(MediaLanguagePreference.EN, vm.uiState.value.selectedSubtitleLanguage)

    job.cancel()
    scope.cancel()
  }

  @Test
  fun updateOpdsCatalogAndCustomSearchSourcePersistAndRejectDuplicates() = runTest {
    val settings = FakeSettingsStore()
    val (vm, scope) = createHarness(settings = settings)
    val job = launch { vm.uiState.collect {} }

    // OPDS catalogs: add two, edit first in-place, reject duplicate & invalid.
    assertTrue(vm.addOpdsCatalog("Standard Ebooks", "https://standardebooks.org/feeds/opds"))
    assertTrue(vm.addOpdsCatalog("Flibusta", "https://flibusta.example/opds"))
    advanceUntilIdle()
    val initialOpds = vm.uiState.value.opdsCatalogs
    assertEquals(2, initialOpds.size)
    val firstOpdsId = initialOpds.first().id

    assertFalse(vm.updateOpdsCatalog(firstOpdsId, "Invalid", "not a url"))
    assertFalse(vm.updateOpdsCatalog(firstOpdsId, "Duplicate", "https://flibusta.example/opds"))
    assertTrue(vm.updateOpdsCatalog(firstOpdsId, "Standard Ebooks Updated", "standardebooks.org/feeds/opds/all"))
    advanceUntilIdle()

    val updatedOpds = vm.uiState.value.opdsCatalogs
    assertEquals(2, updatedOpds.size)
    assertEquals(firstOpdsId, updatedOpds.first().id)
    assertEquals("Standard Ebooks Updated", updatedOpds.first().name)
    assertEquals("https://standardebooks.org/feeds/opds/all", updatedOpds.first().url)
    assertEquals(updatedOpds, settings.getOpdsCatalogs())

    // Custom Search Sources: add two, edit first (name, url, RSS -> WEB_SEARCH), reject duplicate & invalid.
    assertTrue(vm.addCustomSearchSource("Anime RSS", "https://feeds.example.org/?q={query}", CustomSourceType.RSS_FEED))
    assertTrue(vm.addCustomSearchSource("Web Catalog", "https://catalog.example.org/search?q={query}", CustomSourceType.WEB_SEARCH))
    advanceUntilIdle()
    val initialCustom = vm.uiState.value.customSearchSources
    assertEquals(2, initialCustom.size)
    val firstCustomId = initialCustom.first().id

    assertFalse(vm.updateCustomSearchSource(firstCustomId, "Invalid", "   ", CustomSourceType.RSS_FEED))
    assertFalse(
      vm.updateCustomSearchSource(
        firstCustomId,
        "Duplicate",
        "https://catalog.example.org/search?q={query}",
        CustomSourceType.WEB_SEARCH,
      )
    )
    assertTrue(
      vm.updateCustomSearchSource(
        firstCustomId,
        "Anime Web",
        "anime.example.org/find?s={query}",
        CustomSourceType.WEB_SEARCH,
      )
    )
    advanceUntilIdle()

    val updatedCustom = vm.uiState.value.customSearchSources
    assertEquals(2, updatedCustom.size)
    assertEquals(firstCustomId, updatedCustom.first().id)
    assertEquals("Anime Web", updatedCustom.first().name)
    assertEquals("https://anime.example.org/find?s={query}", updatedCustom.first().urlTemplate)
    assertEquals(CustomSourceType.WEB_SEARCH, updatedCustom.first().type)
    assertEquals(updatedCustom, settings.getCustomSearchSources())

    job.cancel()
    scope.cancel()
  }

  @Test
  fun gifQualityAutoSwitchesTo720pWithEventOnVideoUrlAndPreservesForGifOrCut() = runTest {
    val repo = FakeVideoRepository()
    val settings = FakeSettingsStore()
    val (vm, scope) = createHarness(repo = repo, settings = settings)
    val emitted = mutableListOf<VideoQuality>()
    val stateJob = launch { vm.uiState.collect {} }
    val eventJob = launch { vm.formatAutoSwitchEvents.collect { emitted += it } }
    advanceUntilIdle()

    // 1. Choosing 1080p in More, then switching to GIF keeps lastVideoQuality = 1080p.
    // Pasting a regular video URL auto-switches back to 1080p (not default 720p) and emits one event.
    vm.onQualitySelected(VideoQuality.P1080)
    vm.onQualitySelected(VideoQuality.GIF)
    advanceUntilIdle()
    assertEquals(VideoQuality.GIF, vm.uiState.value.selectedQuality)
    assertEquals(VideoQuality.P1080, vm.uiState.value.lastVideoQuality)
    assertEquals(VideoQuality.P1080, settings.getLastVideoQuality())

    vm.onUrlChanged("https://www.youtube.com/watch?v=abc123", immediatePreview = true)
    advanceUntilIdle()
    assertEquals(VideoQuality.P1080, vm.uiState.value.selectedQuality)
    assertEquals(VideoQuality.P1080, settings.getSelectedQuality())
    assertEquals(VideoQuality.P1080, vm.uiState.value.lastVideoQuality)
    assertEquals(listOf(VideoQuality.P1080), emitted)

    // 2. Starting download with GIF selected on a direct GIF URL preserves GIF with no event.
    vm.onQualitySelected(VideoQuality.GIF)
    vm.onUrlChanged("https://media.example.com/funny.gif", immediatePreview = true)
    vm.startDownload()
    advanceUntilIdle()
    assertEquals(VideoQuality.GIF, vm.uiState.value.selectedQuality)
    assertEquals(VideoQuality.P1080, vm.uiState.value.lastVideoQuality)
    assertEquals(VideoQuality.GIF, repo.recordedRequests.last().quality)
    assertEquals(1, emitted.size)

    // 3. Starting download on a video URL with Cut fragment enabled preserves GIF with no event.
    vm.onCutSectionEnabledChanged(true)
    vm.onCutStartChanged("00:05")
    vm.onCutEndChanged("00:10")
    vm.onUrlChanged("https://www.youtube.com/watch?v=clip999", immediatePreview = true)
    vm.startDownload()
    advanceUntilIdle()
    assertEquals(VideoQuality.GIF, vm.uiState.value.selectedQuality)
    assertEquals(VideoQuality.P1080, vm.uiState.value.lastVideoQuality)
    assertEquals(VideoQuality.GIF, repo.recordedRequests.last().quality)
    assertEquals(1, emitted.size)

    // 4. Sharing a video URL with auto-download disabled switches back to remembered 1080p and emits once.
    vm.onCutSectionEnabledChanged(false)
    vm.onAutoDownloadSharedChanged(false)
    vm.onQualitySelected(VideoQuality.GIF)
    vm.onSharedTextReceived("Watch this https://www.youtube.com/watch?v=shared1")
    advanceUntilIdle()
    assertEquals(VideoQuality.P1080, vm.uiState.value.selectedQuality)
    assertEquals(2, emitted.size)

    // 5. Switching to AUDIO also preserves lastVideoQuality.
    vm.onQualitySelected(VideoQuality.BEST)
    vm.onQualitySelected(VideoQuality.AUDIO)
    advanceUntilIdle()
    assertEquals(VideoQuality.AUDIO, vm.uiState.value.selectedQuality)
    assertEquals(VideoQuality.BEST, vm.uiState.value.lastVideoQuality)
    assertEquals(VideoQuality.BEST, settings.getLastVideoQuality())

    eventJob.cancel()
    stateJob.cancel()
    scope.cancel()
  }
}

private class FakeNetworkConnectivityMonitor(
  initialStatus: NetworkTransportStatus = NetworkTransportStatus.UNMETERED_WIFI,
) : NetworkConnectivityMonitor {
  private val _status = MutableStateFlow(initialStatus)
  override val status: StateFlow<NetworkTransportStatus> = _status.asStateFlow()

  fun setStatus(newStatus: NetworkTransportStatus) {
    _status.value = newStatus
  }
}

private class FakeSettingsStore : SettingsStore {
  private var selectedQuality = VideoQuality.P720
  private var lastVideoQuality = VideoQuality.P720
  private var audioFormat = AudioFormat.M4A
  private var audioBitrate = AudioBitrate.AUTO
  private var subtitles = false
  private var removeSponsors = false
  private var embedAudioMetadata = true
  private var embedLyrics = true
  private var wifiOnlyDownloads = false
  private var downloadFolderUri: String? = null
  private var downloadFolderLabel: String? = null
  private var autoShared = false
  private var channel = EngineUpdateChannel.STABLE
  private var lastCheck = 0L
  private var autoCheckAppUpdates = true
  private var lastAppUpdateCheckMs = 0L
  private var skippedAppUpdateTag: String? = null
  private var hiddenHistoryItemIds: Set<String> = emptySet()
  private var useBrowserCookies: Boolean = true
  private var preferredAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO
  private var preferredSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO
  private var downloadSpeedLimit: String? = null
  private var opdsCatalogs: List<OpdsCatalogEntry> = emptyList()
  private var customSearchSources: List<CustomSearchSource> = emptyList()

  override fun getSelectedQuality(): VideoQuality = selectedQuality
  override fun setSelectedQuality(quality: VideoQuality) {
    selectedQuality = quality
    if (!quality.isAudioOnly && !quality.isGif) {
      lastVideoQuality = quality
    }
  }
  override fun getLastVideoQuality(): VideoQuality = lastVideoQuality
  override fun setLastVideoQuality(quality: VideoQuality) {
    if (!quality.isAudioOnly && !quality.isGif) {
      lastVideoQuality = quality
    }
  }

  override fun getAudioFormat(): AudioFormat = audioFormat
  override fun setAudioFormat(format: AudioFormat) { audioFormat = format }
  override fun getIncludeSubtitles(): Boolean = subtitles
  override fun setIncludeSubtitles(enabled: Boolean) { subtitles = enabled }
  override fun getAutoDownloadShared(): Boolean = autoShared
  override fun setAutoDownloadShared(enabled: Boolean) { autoShared = enabled }
  override fun getUpdateChannel(): EngineUpdateChannel = channel
  override fun setUpdateChannel(channel: EngineUpdateChannel) { this.channel = channel }
  override fun getLastAutoUpdateCheckMs(): Long = lastCheck
  override fun setLastAutoUpdateCheckMs(timestampMs: Long) { lastCheck = timestampMs }
  override fun isAutoCheckAppUpdatesEnabled(): Boolean = autoCheckAppUpdates
  override fun setAutoCheckAppUpdatesEnabled(enabled: Boolean) { autoCheckAppUpdates = enabled }
  override fun getLastAppUpdateCheckMs(): Long = lastAppUpdateCheckMs
  override fun setLastAppUpdateCheckMs(timestampMs: Long) { lastAppUpdateCheckMs = timestampMs }
  override fun getSkippedAppUpdateTag(): String? = skippedAppUpdateTag
  override fun setSkippedAppUpdateTag(tag: String?) { skippedAppUpdateTag = tag }
  override fun getRemoveSponsors(): Boolean = removeSponsors
  override fun setRemoveSponsors(enabled: Boolean) { removeSponsors = enabled }
  override fun getEmbedAudioMetadata(): Boolean = embedAudioMetadata
  override fun setEmbedAudioMetadata(enabled: Boolean) { embedAudioMetadata = enabled }
  override fun isWifiOnlyDownloadsEnabled(): Boolean = wifiOnlyDownloads
  override fun setWifiOnlyDownloadsEnabled(enabled: Boolean) { wifiOnlyDownloads = enabled }
  override fun getDownloadFolderUri(): String? = downloadFolderUri
  override fun getDownloadFolderLabel(): String? = downloadFolderLabel
  override fun setDownloadFolder(treeUri: String?, displayLabel: String?) {
    downloadFolderUri = treeUri
    downloadFolderLabel = displayLabel
  }
  override fun getAudioBitrate(): AudioBitrate = audioBitrate
  override fun setAudioBitrate(bitrate: AudioBitrate) { audioBitrate = bitrate }
  override fun isEmbedLyricsEnabled(): Boolean = embedLyrics
  override fun setEmbedLyricsEnabled(enabled: Boolean) { embedLyrics = enabled }
  override fun getHiddenHistoryItemIds(): Set<String> = hiddenHistoryItemIds
  override fun setHiddenHistoryItemIds(ids: Set<String>) { hiddenHistoryItemIds = ids.toSet() }
  override fun isUseBrowserCookiesEnabled(): Boolean = useBrowserCookies
  override fun setUseBrowserCookiesEnabled(enabled: Boolean) { useBrowserCookies = enabled }
  override fun getPreferredAudioLanguage(): MediaLanguagePreference = preferredAudioLanguage
  override fun setPreferredAudioLanguage(language: MediaLanguagePreference) {
    preferredAudioLanguage = language
  }
  override fun getPreferredSubtitleLanguage(): MediaLanguagePreference = preferredSubtitleLanguage
  override fun setPreferredSubtitleLanguage(language: MediaLanguagePreference) {
    preferredSubtitleLanguage = language
  }
  override fun getDownloadSpeedLimit(): String? = downloadSpeedLimit
  override fun setDownloadSpeedLimit(limit: String?) { downloadSpeedLimit = limit }
  override fun getOpdsCatalogs(): List<OpdsCatalogEntry> = opdsCatalogs
  override fun setOpdsCatalogs(catalogs: List<OpdsCatalogEntry>) { opdsCatalogs = catalogs }
  override fun getCustomSearchSources(): List<CustomSearchSource> = customSearchSources
  override fun setCustomSearchSources(sources: List<CustomSearchSource>) { customSearchSources = sources }
}

private class FakeAppUpdateRepository(
  var releaseToReturn: AppReleaseInfo?,
  private val tempDir: File,
) : AppUpdateRepository {
  var fetchCount = 0

  override suspend fun fetchLatestRelease(): AppReleaseInfo? {
    fetchCount++
    return releaseToReturn
  }

  override fun downloadUpdateApk(release: AppReleaseInfo): Flow<AppUpdateDownloadEvent> = flow {
    emit(AppUpdateDownloadEvent.Progress(50f, 512L, 1024L))
    val outFile = File(tempDir, release.apkFileName).apply { writeText("fake-apk-bytes") }
    emit(AppUpdateDownloadEvent.Progress(100f, 1024L, 1024L))
    emit(AppUpdateDownloadEvent.Completed(outFile))
  }
}

private class FakeVideoRepository(
  private val firstDownloadGate: CompletableDeferred<Unit>? = null,
  var shouldFail: Boolean = false,
  private val playlistToReturn: PlaylistInfo? = null,
  private val previewToReturn: VideoPreviewInfo? = null,
  private val shouldFailPreview: Boolean = false,
  private val transientFailuresBeforeSuccess: Int = 0,
  private val transientFailureProgressPercent: Float = 40f,
) : VideoRepository {
  val recordedRequests = mutableListOf<DownloadRequestOptions>()
  val recordedProcessIds = mutableListOf<String>()
  val pausedProcessIds = mutableListOf<String>()
  val cancelledProcessIds = mutableListOf<String>()
  val savedItems = mutableListOf<DownloadedItem>()
  var previewFetchCount = 0
  var lastUpdateChannel: EngineUpdateChannel? = null
  var cacheCleared = false
  var resumeMetadataGate: CompletableDeferred<Unit>? = null
  private var cookiesPresent = false
  private var gatedOnce = false
  private var attemptCount = 0

  override fun download(
    options: DownloadRequestOptions,
    processId: String,
  ): Flow<DownloadEvent> = flow {
    val attempt = ++attemptCount
    recordedRequests += options
    recordedProcessIds += processId
    if (attempt <= transientFailuresBeforeSuccess) {
      if (attempt == 1) {
        emit(
          DownloadEvent.Progress(
            DownloadProgress(
              transientFailureProgressPercent,
              4L,
              "Downloading ${transientFailureProgressPercent.toInt()}%",
            )
          )
        )
      } else {
        emit(DownloadEvent.Progress(DownloadProgress(0f, -1L, "Resuming...")))
      }
      throw SocketTimeoutException("read timed out on attempt $attempt")
    }
    if (!gatedOnce && firstDownloadGate != null) {
      gatedOnce = true
      emit(DownloadEvent.Progress(DownloadProgress(40f, 5L, "Downloading 40%")))
      firstDownloadGate.await()
    }
    resumeMetadataGate?.let { gate ->
      emit(DownloadEvent.Progress(DownloadProgress(-1f, -1L, "[info] Extracting metadata")))
      emit(DownloadEvent.Progress(DownloadProgress(0f, -1L, "Connecting...")))
      gate.await()
    }
    if (shouldFail) {
      throw IllegalStateException("ERROR: Unsupported URL: ${options.url}")
    }
    emit(DownloadEvent.Progress(DownloadProgress(50f, 3L, "Downloading 50%")))
    val item =
      DownloadedItem(
        id = processId,
        fileName = "sample.mp4",
        contentUri = "content://media/external/video/media/${recordedRequests.size}",
        mimeType = "video/mp4",
        sizeBytes = 1024L,
      )
    savedItems.add(0, item)
    emit(DownloadEvent.Completed(item))
  }

  override fun pause(processId: String) {
    pausedProcessIds += processId
  }

  override fun cancel(processId: String) {
    cancelledProcessIds += processId
  }

  override suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus {
    lastUpdateChannel = channel
    return EngineUpdateStatus.DONE
  }

  override fun getEngineVersion(): String = "2026.12.06"

  override suspend fun clearEngineCache(): Boolean {
    cacheCleared = true
    return true
  }

  override suspend fun loadSavedItems(): List<DownloadedItem> = savedItems.toList()

  override suspend fun deleteSavedItem(item: DownloadedItem): Boolean =
    savedItems.removeAll { it.id == item.id }

  override fun hasCookies(): Boolean = cookiesPresent

  override suspend fun importCookies(sourceUri: String): Boolean {
    cookiesPresent = true
    return true
  }

  override fun clearCookies() {
    cookiesPresent = false
  }

  override suspend fun fetchPlaylist(url: String): PlaylistInfo =
    playlistToReturn ?: PlaylistInfo(title = "", sourceUrl = url, entries = emptyList())

  override suspend fun fetchVideoPreview(url: String): VideoPreviewInfo? {
    previewFetchCount++
    if (shouldFailPreview) {
      throw IllegalStateException("Unsupported preview URL")
    }
    return previewToReturn?.copy(sourceUrl = url)
  }
}

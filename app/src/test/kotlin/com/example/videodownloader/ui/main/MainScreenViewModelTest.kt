package com.example.videodownloader.ui.main

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadHttpHeaders
import com.example.videodownloader.data.DownloadProgress
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import com.example.videodownloader.data.formatDownloadError
import com.example.videodownloader.service.DownloadQueueManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModelTest {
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
}

private class FakeSettingsStore : SettingsStore {
  private var selectedQuality = VideoQuality.P720
  private var audioFormat = AudioFormat.M4A
  private var subtitles = false
  private var autoShared = false
  private var channel = EngineUpdateChannel.STABLE
  private var lastCheck = 0L

  override fun getSelectedQuality(): VideoQuality = selectedQuality
  override fun setSelectedQuality(quality: VideoQuality) { selectedQuality = quality }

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
}

private class FakeVideoRepository(
  private val firstDownloadGate: CompletableDeferred<Unit>? = null,
  private val shouldFail: Boolean = false,
) : VideoRepository {
  val recordedRequests = mutableListOf<DownloadRequestOptions>()
  val recordedProcessIds = mutableListOf<String>()
  val pausedProcessIds = mutableListOf<String>()
  val cancelledProcessIds = mutableListOf<String>()
  val savedItems = mutableListOf<DownloadedItem>()
  var lastUpdateChannel: EngineUpdateChannel? = null
  var cacheCleared = false
  var resumeMetadataGate: CompletableDeferred<Unit>? = null
  private var cookiesPresent = false
  private var gatedOnce = false

  override fun download(
    options: DownloadRequestOptions,
    processId: String,
  ): Flow<DownloadEvent> = flow {
    recordedRequests += options
    recordedProcessIds += processId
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
}

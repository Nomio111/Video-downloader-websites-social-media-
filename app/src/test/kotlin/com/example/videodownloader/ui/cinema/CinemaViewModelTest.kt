package com.example.videodownloader.ui.cinema

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.CinemaCategory
import com.example.videodownloader.data.CinemaSearchCollection
import com.example.videodownloader.data.CinemaSearchResult
import com.example.videodownloader.data.CinemaSource
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CinemaViewModelTest {
  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun searchFiltersPreferencesAndBuildsVideoDownloadOptions() = runTest {
    val item =
      CinemaSearchResult(
        id = "rutube-1",
        title = "Брат (фильм, 1997)",
        author = "СТВ",
        categoryLabel = "Фильмы",
        year = "1997",
        durationSeconds = 5648,
        thumbnailUrl = "https://pic.rtbcdn.ru/thumb.jpg",
        downloadUrl = "https://rutube.ru/video/1aa033c97e2f77359c63411497a9478f/",
        sourceLabel = "Rutube",
      )
    val repo = FakeCinemaRepo(CinemaSearchCollection(listOf(item)))
    val settings = FakeCinemaSettingsStore().apply { setSelectedQuality(VideoQuality.AUDIO) }
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val vm = CinemaViewModel(repo, settings, initState)

    // Audio-only selection on Downloader safely falls back to 720p on Movies tab.
    assertEquals(VideoQuality.P720, vm.uiState.value.selectedQuality)

    // GIF selection on Downloader also safely falls back to 720p on Movies tab.
    val gifSettings = FakeCinemaSettingsStore().apply { setSelectedQuality(VideoQuality.GIF) }
    val gifFallbackVm = CinemaViewModel(repo, gifSettings, initState)
    assertEquals(VideoQuality.P720, gifFallbackVm.uiState.value.selectedQuality)

    vm.onQualitySelected(VideoQuality.P1080)
    vm.onIncludeSubtitlesChanged(true)
    vm.onCategorySelected(CinemaCategory.MOVIES)
    vm.onSourceSelected(CinemaSource.RUTUBE)
    vm.onFullLengthOnlyChanged(true)

    assertEquals(VideoQuality.P1080, settings.getSelectedQuality())
    assertTrue(settings.getIncludeSubtitles())
    assertEquals(CinemaCategory.MOVIES, settings.getCinemaCategory())
    assertEquals(CinemaSource.RUTUBE, settings.getCinemaSource())
    assertTrue(settings.isCinemaFullLengthOnly())

    vm.search("Брат")
    advanceUntilIdle()

    val state = vm.uiState.value
    assertFalse(state.isSearching)
    assertEquals(listOf(item), state.results)
    assertEquals("Брат", repo.lastQuery)
    assertEquals(CinemaCategory.MOVIES, repo.lastCategory)
    assertEquals(CinemaSource.RUTUBE, repo.lastSource)
    assertEquals(true, repo.lastFullLengthOnly)

    val req = vm.buildDownloadOptions(item)
    assertEquals(item.downloadUrl, req.url)
    assertEquals(VideoQuality.P1080, req.quality)
    assertTrue(req.includeSubtitles)
    assertEquals("Брат (фильм, 1997)", req.customTitle)
    assertEquals(DownloadOrigin.MOVIES, req.origin)
  }

  @Test
  fun seriesEpisodesBatchPickerBookmarkAndUpdateCheckWork() = runTest {
    val ep1 =
      CinemaSearchResult(
        id = "e1",
        title = "Магическая битва 1 серия",
        author = "AnimeHub",
        authorId = "500",
        downloadUrl = "https://rutube.ru/video/e1/",
        sourceLabel = "Rutube",
      )
    val ep2SameAuthor =
      ep1.copy(id = "e2", title = "Магическая битва 2 серия", downloadUrl = "https://rutube.ru/video/e2/")
    val ep2OtherAuthor =
      ep1.copy(
        id = "e2o",
        title = "Магическая битва 2 серия [Sub]",
        author = "OtherDub",
        authorId = "900",
        downloadUrl = "https://rutube.ru/video/e2o/",
      )

    val repo =
      FakeCinemaRepo(
        collection = CinemaSearchCollection(listOf(ep1)),
        seriesEpisodesToReturn = listOf(ep1, ep2OtherAuthor, ep2SameAuthor),
      )
    val settings = FakeCinemaSettingsStore()
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val vm = CinemaViewModel(repo, settings, initState, timeProvider = { 2000L })

    vm.openSeriesEpisodes(ep1)
    advanceUntilIdle()

    // With >=2 matching same-author episodes, sameAuthorOnly defaults to true.
    assertTrue(vm.uiState.value.sameAuthorOnly)
    assertEquals(2, vm.uiState.value.sameAuthorEpisodeCount)
    assertEquals(listOf(ep1, ep2SameAuthor), vm.uiState.value.visibleSeriesEpisodes)

    vm.selectAllEpisodes()
    val batchReqs = vm.buildSelectedEpisodesDownloadOptions()
    assertEquals(2, batchReqs.size)
    assertEquals("https://rutube.ru/video/e1/", batchReqs[0].url)
    assertEquals("https://rutube.ru/video/e2/", batchReqs[1].url)

    vm.onSameAuthorOnlyChanged(false)
    assertEquals(3, vm.uiState.value.visibleSeriesEpisodes.size)

    // Bookmark while series sheet open seeds count=3; then simulate 4th episode released.
    vm.toggleBookmark(ep1)
    assertEquals(1, vm.uiState.value.bookmarks.size)
    assertEquals(3, vm.uiState.value.bookmarks.single().lastKnownCount)

    val ep3 = ep1.copy(id = "e3", title = "Магическая битва 3 серия", downloadUrl = "https://rutube.ru/video/e3/")
    repo.seriesEpisodesToReturn = listOf(ep1, ep2OtherAuthor, ep2SameAuthor, ep3)

    vm.checkBookmarksForUpdates()
    advanceUntilIdle()
    val updatedBookmark = vm.uiState.value.bookmarks.single()
    assertEquals(1, updatedBookmark.newUpdatesCount)
    assertEquals("Магическая битва 3 серия", updatedBookmark.latestUpdateLabel)
  }
}

private class FakeCinemaRepo(
  private val collection: CinemaSearchCollection,
  var seriesEpisodesToReturn: List<CinemaSearchResult> = emptyList(),
) : VideoRepository {
  var lastQuery: String? = null
  var lastCategory: CinemaCategory? = null
  var lastSource: CinemaSource? = null
  var lastFullLengthOnly: Boolean? = null

  override fun download(options: DownloadRequestOptions, processId: String): Flow<DownloadEvent> =
    emptyFlow()

  override fun cancel(processId: String) = Unit

  override suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus =
    EngineUpdateStatus.DONE

  override suspend fun searchCinema(
    query: String,
    category: CinemaCategory,
    source: CinemaSource,
    fullLengthOnly: Boolean,
  ): CinemaSearchCollection {
    lastQuery = query
    lastCategory = category
    lastSource = source
    lastFullLengthOnly = fullLengthOnly
    return collection
  }

  override suspend fun fetchCinemaSeriesEpisodes(seed: CinemaSearchResult): List<CinemaSearchResult> =
    seriesEpisodesToReturn
}

private class FakeCinemaSettingsStore : SettingsStore {
  private var quality = VideoQuality.P720
  private var audioFormat = AudioFormat.M4A
  private var bitrate = AudioBitrate.AUTO
  private var subtitles = false
  private var autoShared = false
  private var channel = EngineUpdateChannel.STABLE
  private var lastCheck = 0L
  private var cinemaCategory = CinemaCategory.ALL
  private var cinemaSource = CinemaSource.AUTO
  private var cinemaFullLength = false
  private var bookmarks: List<MediaBookmark> = emptyList()

  override fun getSelectedQuality(): VideoQuality = quality
  override fun setSelectedQuality(quality: VideoQuality) { this.quality = quality }
  override fun getAudioFormat(): AudioFormat = audioFormat
  override fun setAudioFormat(format: AudioFormat) { this.audioFormat = format }
  override fun getAudioBitrate(): AudioBitrate = bitrate
  override fun setAudioBitrate(bitrate: AudioBitrate) { this.bitrate = bitrate }
  override fun getIncludeSubtitles(): Boolean = subtitles
  override fun setIncludeSubtitles(enabled: Boolean) { this.subtitles = enabled }
  override fun getAutoDownloadShared(): Boolean = autoShared
  override fun setAutoDownloadShared(enabled: Boolean) { this.autoShared = enabled }
  override fun getUpdateChannel(): EngineUpdateChannel = channel
  override fun setUpdateChannel(channel: EngineUpdateChannel) { this.channel = channel }
  override fun getLastAutoUpdateCheckMs(): Long = lastCheck
  override fun setLastAutoUpdateCheckMs(timestampMs: Long) { this.lastCheck = timestampMs }
  override fun getCinemaCategory(): CinemaCategory = cinemaCategory
  override fun setCinemaCategory(category: CinemaCategory) { this.cinemaCategory = category }
  override fun getCinemaSource(): CinemaSource = cinemaSource
  override fun setCinemaSource(source: CinemaSource) { this.cinemaSource = source }
  override fun isCinemaFullLengthOnly(): Boolean = cinemaFullLength
  override fun setCinemaFullLengthOnly(enabled: Boolean) { this.cinemaFullLength = enabled }
  override fun getMediaBookmarks(): List<MediaBookmark> = bookmarks
  override fun setMediaBookmarks(bookmarks: List<MediaBookmark>) { this.bookmarks = bookmarks }
}

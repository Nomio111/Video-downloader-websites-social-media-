package com.example.videodownloader.ui.music

import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.MusicCollectionResult
import com.example.videodownloader.data.MusicSearchResult
import com.example.videodownloader.data.MusicSource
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
class MusicViewModelTest {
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
  fun searchTracksFormatsBitrateLyricsAndBuildsDownloadOptions() = runTest {
    val tracks =
      listOf(
        MusicSearchResult(
          id = "1",
          title = "Numb",
          artist = "Linkin Park",
          album = "Meteora",
          durationSeconds = 185,
          thumbnailUrl = "https://img.example.com/1.jpg",
          downloadUrl = "https://www.youtube.com/watch?v=kXYiU_JCYtU",
          isSpotifySource = true,
        ),
        MusicSearchResult(
          id = "2",
          title = "Faint",
          artist = "Linkin Park",
          durationSeconds = 162,
          downloadUrl = "https://www.youtube.com/watch?v=LYU-8IFcDPw",
          isSpotifySource = true,
        ),
      )
    val repo =
      FakeMusicRepo(
        MusicCollectionResult(
          collectionTitle = "Meteora",
          tracks = tracks,
          isSpotifyCollection = true,
        ),
      )
    val settings = FakeMusicSettingsStore()
    val initState = MutableStateFlow<EngineInitState>(EngineInitState.Ready)
    val vm = MusicViewModel(repo, settings, initState)

    vm.onAudioFormatSelected(AudioFormat.FLAC)
    vm.onAudioBitrateSelected(AudioBitrate.K320)
    vm.onEmbedLyricsChanged(false)
    vm.onMusicSourceSelected(MusicSource.SOUNDCLOUD)
    assertEquals(AudioFormat.FLAC, settings.getAudioFormat())
    assertEquals(AudioBitrate.K320, settings.getAudioBitrate())
    assertFalse(settings.isEmbedLyricsEnabled())
    assertEquals(MusicSource.SOUNDCLOUD, settings.getMusicSource())

    vm.search("https://open.spotify.com/album/abc1234567890")
    advanceUntilIdle()

    val state = vm.uiState.value
    assertFalse(state.isSearching)
    assertEquals("Meteora", state.collectionTitle)
    assertTrue(state.isSpotifyCollection)
    assertEquals(2, state.tracks.size)
    assertEquals(MusicSource.SOUNDCLOUD, repo.lastSource)

    val allOptions = vm.buildAllDownloadOptions()
    assertEquals(2, allOptions.size)
    assertEquals(VideoQuality.AUDIO, allOptions[0].quality)
    assertEquals(AudioFormat.FLAC, allOptions[0].audioFormat)
    assertEquals(AudioBitrate.K320, allOptions[0].audioBitrate)
    assertFalse(allOptions[0].embedLyrics)
    assertEquals("Linkin Park - Numb", allOptions[0].customTitle)
    assertEquals("Meteora", allOptions[0].musicMetadata?.album)
    assertEquals(MusicSource.SOUNDCLOUD, allOptions[0].preferredMusicSource)
    assertEquals(DownloadOrigin.MUSIC, allOptions[0].origin)
  }
}

private class FakeMusicRepo(
  private val resultToReturn: MusicCollectionResult,
) : VideoRepository {
  var lastSource: MusicSource? = null

  override fun download(options: DownloadRequestOptions, processId: String): Flow<DownloadEvent> =
    emptyFlow()

  override fun cancel(processId: String) = Unit

  override suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus =
    EngineUpdateStatus.DONE

  override suspend fun searchMusic(
    queryOrUrl: String,
    source: MusicSource,
  ): MusicCollectionResult {
    lastSource = source
    return resultToReturn
  }
}

private class FakeMusicSettingsStore : SettingsStore {
  private var quality = VideoQuality.P720
  private var audioFormat = AudioFormat.M4A
  private var bitrate = AudioBitrate.AUTO
  private var subtitles = false
  private var autoShared = false
  private var channel = EngineUpdateChannel.STABLE
  private var lastCheck = 0L
  private var embedLyrics = true
  private var musicSource = MusicSource.AUTO

  override fun getSelectedQuality(): VideoQuality = quality
  override fun setSelectedQuality(quality: VideoQuality) { this.quality = quality }
  override fun getAudioFormat(): AudioFormat = audioFormat
  override fun setAudioFormat(format: AudioFormat) { this.audioFormat = format }
  override fun getAudioBitrate(): AudioBitrate = bitrate
  override fun setAudioBitrate(bitrate: AudioBitrate) { this.bitrate = bitrate }
  override fun isEmbedLyricsEnabled(): Boolean = embedLyrics
  override fun setEmbedLyricsEnabled(enabled: Boolean) { this.embedLyrics = enabled }
  override fun getMusicSource(): MusicSource = musicSource
  override fun setMusicSource(source: MusicSource) { this.musicSource = source }
  override fun getIncludeSubtitles(): Boolean = subtitles
  override fun setIncludeSubtitles(enabled: Boolean) { this.subtitles = enabled }
  override fun getAutoDownloadShared(): Boolean = autoShared
  override fun setAutoDownloadShared(enabled: Boolean) { this.autoShared = enabled }
  override fun getUpdateChannel(): EngineUpdateChannel = channel
  override fun setUpdateChannel(channel: EngineUpdateChannel) { this.channel = channel }
  override fun getLastAutoUpdateCheckMs(): Long = lastCheck
  override fun setLastAutoUpdateCheckMs(timestampMs: Long) { this.lastCheck = timestampMs }
}

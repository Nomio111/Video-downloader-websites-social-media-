package com.example.videodownloader.ui.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DeezerLinkParser
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MultiSourceSearchHelper
import com.example.videodownloader.data.MusicSearchResult
import com.example.videodownloader.data.MusicSource
import com.example.videodownloader.data.MusicTrackMetadata
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.SpotifyLinkParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MusicUiState(
  val queryInput: String = "",
  val isSearching: Boolean = false,
  val errorMessage: String? = null,
  val collectionTitle: String? = null,
  val isSpotifyCollection: Boolean = false,
  val isTruncated: Boolean = false,
  val tracks: List<MusicSearchResult> = emptyList(),
  val selectedAudioFormat: AudioFormat = AudioFormat.M4A,
  val selectedBitrate: AudioBitrate = AudioBitrate.AUTO,
  val embedLyrics: Boolean = true,
  val embedAudioMetadata: Boolean = true,
  val removeSponsors: Boolean = false,
  val selectedSources: Set<MusicSource> = setOf(MusicSource.AUTO),
  val failedSourceLabels: List<String> = emptyList(),
  val engineReady: Boolean = true,
) {
  val selectedSource: MusicSource
    get() = selectedSources.firstOrNull() ?: MusicSource.AUTO
}

/** Manages Spowlo-style song search, Spotify link lookup, and audio download option building. */
class MusicViewModel(
  private val repository: VideoRepository,
  private val settings: SettingsStore,
  private val initialEngineState: StateFlow<EngineInitState>,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      MusicUiState(
        selectedAudioFormat = settings.getAudioFormat(),
        selectedBitrate = settings.getAudioBitrate(),
        embedLyrics = settings.isEmbedLyricsEnabled(),
        embedAudioMetadata = settings.getEmbedAudioMetadata(),
        removeSponsors = settings.getRemoveSponsors(),
        selectedSources = settings.getMusicSources(),
        engineReady = initialEngineState.value is EngineInitState.Ready,
      ),
    )
  val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

  private var searchJob: Job? = null

  init {
    viewModelScope.launch {
      initialEngineState.collect { initState ->
        _uiState.update { it.copy(engineReady = initState is EngineInitState.Ready) }
      }
    }
  }

  fun syncPreferences() {
    _uiState.update {
      it.copy(
        selectedAudioFormat = settings.getAudioFormat(),
        selectedBitrate = settings.getAudioBitrate(),
        embedLyrics = settings.isEmbedLyricsEnabled(),
        embedAudioMetadata = settings.getEmbedAudioMetadata(),
        removeSponsors = settings.getRemoveSponsors(),
        selectedSources = settings.getMusicSources(),
      )
    }
  }

  fun onQueryChanged(query: String) {
    _uiState.update { it.copy(queryInput = query, errorMessage = null) }
  }

  fun onAudioFormatSelected(format: AudioFormat) {
    settings.setAudioFormat(format)
    _uiState.update { it.copy(selectedAudioFormat = format) }
  }

  fun onAudioBitrateSelected(bitrate: AudioBitrate) {
    settings.setAudioBitrate(bitrate)
    _uiState.update { it.copy(selectedBitrate = bitrate) }
  }

  fun onEmbedLyricsChanged(enabled: Boolean) {
    settings.setEmbedLyricsEnabled(enabled)
    _uiState.update { it.copy(embedLyrics = enabled) }
  }

  fun onMusicSourceSelected(source: MusicSource) {
    val next =
      MultiSourceSearchHelper.toggleSelection(
        current = _uiState.value.selectedSources,
        toggled = source,
        autoValue = MusicSource.AUTO,
      )
    settings.setMusicSources(next)
    _uiState.update { it.copy(selectedSources = next) }
  }

  fun search(queryOverride: String? = null) {
    val query = (queryOverride ?: _uiState.value.queryInput).trim()
    if (query.isEmpty()) {
      _uiState.update {
        it.copy(errorMessage = "Enter a song/artist name or paste a Spotify link.")
      }
      return
    }
    if (queryOverride != null) {
      _uiState.update { it.copy(queryInput = query) }
    }

    val selectedSources = _uiState.value.selectedSources
    val isSpotifyOrDeezer =
      SpotifyLinkParser.isSpotifyUrl(query) ||
        DeezerLinkParser.isDeezerUrl(query) ||
        selectedSources.all { it == MusicSource.DEEZER || it == MusicSource.ARCHIVE_AUDIO }
    if (!isSpotifyOrDeezer && initialEngineState.value !is EngineInitState.Ready) {
      _uiState.update {
        it.copy(errorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return
    }

    searchJob?.cancel()
    repository.cancelMusicSearch()
    searchJob =
      viewModelScope.launch {
        _uiState.update {
          it.copy(
            isSearching = true,
            errorMessage = null,
            failedSourceLabels = emptyList(),
            collectionTitle = null,
            isSpotifyCollection = false,
            isTruncated = false,
          )
        }
        try {
          val activeSources = _uiState.value.selectedSources
          val isDirectUrl = SpotifyLinkParser.isSpotifyUrl(query) || DeezerLinkParser.isDeezerUrl(query)
          if (!isDirectUrl && activeSources.size > 1 && MusicSource.AUTO !in activeSources) {
            val multi =
              MultiSourceSearchHelper.searchInParallel(
                sources = activeSources.toList(),
                labelOf = { it.label },
                dedupeKey = { "${it.title} ${it.artist.orEmpty()}" },
                fetch = { src ->
                  if (src != MusicSource.DEEZER && src != MusicSource.ARCHIVE_AUDIO && initialEngineState.value !is EngineInitState.Ready) {
                    throw IllegalStateException("Engine starting")
                  }
                  repository.searchMusic(query, src).tracks
                },
              )
            if (multi.items.isEmpty()) {
              _uiState.update {
                it.copy(
                  isSearching = false,
                  tracks = emptyList(),
                  failedSourceLabels = multi.failedLabels,
                  isTruncated = false,
                  errorMessage = "No matching tracks found for \"$query\".",
                )
              }
            } else {
              _uiState.update {
                it.copy(
                  isSearching = false,
                  tracks = multi.items,
                  failedSourceLabels = multi.failedLabels,
                  errorMessage = null,
                )
              }
            }
          } else {
            val source = activeSources.firstOrNull() ?: MusicSource.AUTO
            val result = repository.searchMusic(query, source)
            if (result.tracks.isEmpty()) {
              _uiState.update {
                it.copy(
                  isSearching = false,
                  tracks = emptyList(),
                  failedSourceLabels = emptyList(),
                  isTruncated = false,
                  errorMessage = "No matching tracks found for \"$query\".",
                )
              }
            } else {
              _uiState.update {
                it.copy(
                  isSearching = false,
                  collectionTitle = result.collectionTitle,
                  isSpotifyCollection = result.isSpotifyCollection,
                  isTruncated = result.isTruncated,
                  tracks = result.tracks,
                  failedSourceLabels = emptyList(),
                  errorMessage = null,
                )
              }
            }
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isSearching = false) }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isSearching = false,
              errorMessage = e.message?.takeIf { m -> m.isNotBlank() } ?: "Music search failed",
            )
          }
        }
      }
  }

  fun cancelSearch() {
    repository.cancelMusicSearch()
    searchJob?.cancel()
    searchJob = null
    _uiState.update { it.copy(isSearching = false) }
  }

  fun clearResults() {
    cancelSearch()
    _uiState.update {
      it.copy(
        queryInput = "",
        tracks = emptyList(),
        collectionTitle = null,
        isSpotifyCollection = false,
        errorMessage = null,
      )
    }
  }

  fun buildDownloadOptions(track: MusicSearchResult): DownloadRequestOptions {
    val state = _uiState.value
    val displayTitle = listOfNotNull(track.artist, track.title).joinToString(" - ").ifEmpty { track.title }
    return DownloadRequestOptions(
      url = track.downloadUrl,
      quality = VideoQuality.AUDIO,
      audioFormat = state.selectedAudioFormat,
      includeSubtitles = false,
      customTitle = displayTitle,
      removeSponsors = state.removeSponsors,
      embedAudioMetadata = state.embedAudioMetadata,
      audioBitrate = state.selectedBitrate,
      embedLyrics = state.embedLyrics,
      musicMetadata =
        MusicTrackMetadata(
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationSeconds = track.durationSeconds,
          thumbnailUrl = track.thumbnailUrl,
        ),
      preferredMusicSource =
        if (state.selectedSources.size == 1) {
          state.selectedSources.first()
        } else {
          MusicSource.entries.firstOrNull { it.label.equals(track.sourceLabel, ignoreCase = true) }
            ?: MusicSource.AUTO
        },
      origin = DownloadOrigin.MUSIC,
    )
  }

  fun buildAllDownloadOptions(): List<DownloadRequestOptions> =
    _uiState.value.tracks.map(::buildDownloadOptions)
}

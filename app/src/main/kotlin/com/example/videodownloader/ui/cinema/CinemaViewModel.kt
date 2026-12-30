package com.example.videodownloader.ui.cinema

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.CinemaCategory
import com.example.videodownloader.data.CinemaSearchResult
import com.example.videodownloader.data.CinemaSeriesHelper
import com.example.videodownloader.data.CinemaSource
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.MediaBookmarkCodec
import com.example.videodownloader.data.MediaBookmarkStoreHelper
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.MultiSourceSearchHelper
import com.example.videodownloader.data.SavedMediaKind
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CinemaUiState(
  val queryInput: String = "",
  val isSearching: Boolean = false,
  val errorMessage: String? = null,
  val results: List<CinemaSearchResult> = emptyList(),
  val selectedQuality: VideoQuality = VideoQuality.P720,
  val includeSubtitles: Boolean = false,
  val selectedAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val selectedSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val removeSponsors: Boolean = false,
  val selectedCategory: CinemaCategory = CinemaCategory.ALL,
  val selectedSources: Set<CinemaSource> = setOf(CinemaSource.AUTO),
  val failedSourceLabels: List<String> = emptyList(),
  val fullLengthOnly: Boolean = false,
  val engineReady: Boolean = true,
  val bookmarks: List<MediaBookmark> = emptyList(),
  val isCheckingUpdates: Boolean = false,
  val updateStatusMessage: String? = null,
  val seriesSeed: CinemaSearchResult? = null,
  val isLoadingSeriesEpisodes: Boolean = false,
  val seriesEpisodesError: String? = null,
  val seriesEpisodes: List<CinemaSearchResult> = emptyList(),
  val selectedEpisodeUrls: Set<String> = emptySet(),
  val sameAuthorOnly: Boolean = false,
) {
  val visibleSeriesEpisodes: List<CinemaSearchResult>
    get() {
      val seed = seriesSeed ?: return seriesEpisodes
      if (!sameAuthorOnly) return seriesEpisodes
      return seriesEpisodes.filter {
        it.downloadUrl == seed.downloadUrl || CinemaSeriesHelper.isSameAuthor(seed, it)
      }
    }

  val sameAuthorEpisodeCount: Int
    get() {
      val seed = seriesSeed ?: return 0
      return seriesEpisodes.count {
        it.downloadUrl == seed.downloadUrl || CinemaSeriesHelper.isSameAuthor(seed, it)
      }
    }

  val selectedSource: CinemaSource
    get() = selectedSources.firstOrNull() ?: CinemaSource.AUTO
}

/** Manages movie & anime search across Rutube, Archive.org, and YouTube, plus series batch & bookmarks. */
class CinemaViewModel(
  private val repository: VideoRepository,
  private val settings: SettingsStore,
  private val initialEngineState: StateFlow<EngineInitState>,
  private val timeProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val movieBookmarkKinds = setOf(SavedMediaKind.MOVIE)

  private val _uiState =
    MutableStateFlow(
      CinemaUiState(
        selectedQuality = resolveVideoQuality(settings.getSelectedQuality()),
        includeSubtitles = settings.getIncludeSubtitles(),
        selectedAudioLanguage = settings.getPreferredAudioLanguage(),
        selectedSubtitleLanguage = settings.getPreferredSubtitleLanguage(),
        removeSponsors = settings.getRemoveSponsors(),
        selectedCategory = settings.getCinemaCategory(),
        selectedSources = settings.getCinemaSources(),
        fullLengthOnly = settings.isCinemaFullLengthOnly(),
        engineReady = initialEngineState.value is EngineInitState.Ready,
        bookmarks = MediaBookmarkStoreHelper.loadByKinds(settings, movieBookmarkKinds),
      ),
    )
  val uiState: StateFlow<CinemaUiState> = _uiState.asStateFlow()

  private var searchJob: Job? = null
  private var seriesJob: Job? = null
  private var updatesJob: Job? = null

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
        selectedQuality = resolveVideoQuality(settings.getSelectedQuality()),
        includeSubtitles = settings.getIncludeSubtitles(),
        selectedAudioLanguage = settings.getPreferredAudioLanguage(),
        selectedSubtitleLanguage = settings.getPreferredSubtitleLanguage(),
        removeSponsors = settings.getRemoveSponsors(),
        selectedCategory = settings.getCinemaCategory(),
        selectedSources = settings.getCinemaSources(),
        fullLengthOnly = settings.isCinemaFullLengthOnly(),
        bookmarks = MediaBookmarkStoreHelper.loadByKinds(settings, movieBookmarkKinds),
      )
    }
  }

  fun onQueryChanged(query: String) {
    _uiState.update { it.copy(queryInput = query, errorMessage = null) }
  }

  fun onQualitySelected(quality: VideoQuality) {
    val safeQuality = resolveVideoQuality(quality)
    settings.setSelectedQuality(safeQuality)
    _uiState.update { it.copy(selectedQuality = safeQuality) }
  }

  fun onIncludeSubtitlesChanged(enabled: Boolean) {
    settings.setIncludeSubtitles(enabled)
    _uiState.update { it.copy(includeSubtitles = enabled) }
  }

  fun onAudioLanguageSelected(language: MediaLanguagePreference) {
    settings.setPreferredAudioLanguage(language)
    _uiState.update { it.copy(selectedAudioLanguage = language) }
  }

  fun onSubtitleLanguageSelected(language: MediaLanguagePreference) {
    settings.setPreferredSubtitleLanguage(language)
    _uiState.update { it.copy(selectedSubtitleLanguage = language) }
  }

  fun onCategorySelected(category: CinemaCategory) {
    settings.setCinemaCategory(category)
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun onSourceSelected(source: CinemaSource) {
    val next =
      MultiSourceSearchHelper.toggleSelection(
        current = _uiState.value.selectedSources,
        toggled = source,
        autoValue = CinemaSource.AUTO,
      )
    settings.setCinemaSources(next)
    _uiState.update { it.copy(selectedSources = next) }
  }

  fun onFullLengthOnlyChanged(enabled: Boolean) {
    settings.setCinemaFullLengthOnly(enabled)
    _uiState.update { it.copy(fullLengthOnly = enabled) }
  }

  fun search(queryOverride: String? = null) {
    val query = (queryOverride ?: _uiState.value.queryInput).trim()
    if (query.isEmpty()) {
      _uiState.update {
        it.copy(errorMessage = "Enter a movie, series, or anime title.")
      }
      return
    }
    if (queryOverride != null) {
      _uiState.update { it.copy(queryInput = query) }
    }

    val currentSources = _uiState.value.selectedSources
    if (currentSources == setOf(CinemaSource.YOUTUBE) && initialEngineState.value !is EngineInitState.Ready) {
      _uiState.update {
        it.copy(errorMessage = "Downloader engine is still starting, please wait a moment.")
      }
      return
    }

    searchJob?.cancel()
    repository.cancelCinemaSearch()
    searchJob =
      viewModelScope.launch {
        val stateSnapshot = _uiState.value
        _uiState.update { it.copy(isSearching = true, errorMessage = null, failedSourceLabels = emptyList()) }
        try {
          val activeSources = stateSnapshot.selectedSources
          val (mergedResults, failedLabels) =
            if (activeSources.size > 1 && CinemaSource.AUTO !in activeSources) {
              val multi =
                MultiSourceSearchHelper.searchInParallel(
                  sources = activeSources.toList(),
                  labelOf = { it.label },
                  dedupeKey = { "${it.title} ${it.sourceLabel}" },
                  fetch = { src ->
                    if (src == CinemaSource.YOUTUBE && initialEngineState.value !is EngineInitState.Ready) {
                      throw IllegalStateException("Engine starting")
                    }
                    repository.searchCinema(
                      query = query,
                      category = stateSnapshot.selectedCategory,
                      source = src,
                      fullLengthOnly = stateSnapshot.fullLengthOnly,
                    ).results
                  },
                )
              multi.items to multi.failedLabels
            } else {
              val collection =
                repository.searchCinema(
                  query = query,
                  category = stateSnapshot.selectedCategory,
                  source = activeSources.firstOrNull() ?: CinemaSource.AUTO,
                  fullLengthOnly = stateSnapshot.fullLengthOnly,
                )
              collection.results to emptyList()
            }
          if (mergedResults.isEmpty()) {
            val hint =
              if (stateSnapshot.fullLengthOnly) {
                "No 10+ min videos found for \"$query\". Try turning off '10+ min' or opening DuckDuckGo search in Browser."
              } else {
                "No videos found for \"$query\". Try another source or search in Browser."
              }
            _uiState.update {
              it.copy(
                isSearching = false,
                results = emptyList(),
                failedSourceLabels = failedLabels,
                errorMessage = hint,
              )
            }
          } else {
            _uiState.update {
              it.copy(
                isSearching = false,
                results = mergedResults,
                failedSourceLabels = failedLabels,
                errorMessage = null,
              )
            }
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isSearching = false) }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isSearching = false,
              errorMessage = e.message?.takeIf { m -> m.isNotBlank() } ?: "Movie/anime search failed",
            )
          }
        }
      }
  }

  fun cancelSearch() {
    repository.cancelCinemaSearch()
    searchJob?.cancel()
    searchJob = null
    _uiState.update { it.copy(isSearching = false) }
  }

  fun clearResults() {
    cancelSearch()
    dismissSeriesSheet()
    _uiState.update {
      it.copy(
        queryInput = "",
        results = emptyList(),
        errorMessage = null,
      )
    }
  }

  fun openSeriesEpisodes(seed: CinemaSearchResult) {
    seriesJob?.cancel()
    repository.cancelCinemaSeriesFetch()
    _uiState.update {
      it.copy(
        seriesSeed = seed,
        isLoadingSeriesEpisodes = true,
        seriesEpisodesError = null,
        seriesEpisodes = emptyList(),
        selectedEpisodeUrls = emptySet(),
        sameAuthorOnly = false,
      )
    }
    seriesJob =
      viewModelScope.launch {
        try {
          val rawEpisodes = repository.fetchCinemaSeriesEpisodes(seed)
          val episodes =
            CinemaSeriesHelper.rankAndFilterSeriesEpisodes(
              seed = seed,
              candidates = rawEpisodes,
              sameAuthorOnly = false,
            )
          val sameAuthorMatches =
            episodes.count {
              it.downloadUrl == seed.downloadUrl || CinemaSeriesHelper.isSameAuthor(seed, it)
            }
          val defaultSameAuthorOnly =
            (!seed.author.isNullOrBlank() || !seed.authorId.isNullOrBlank()) && sameAuthorMatches >= 2

          val matchingBookmark =
            _uiState.value.bookmarks.firstOrNull {
              it.targetUrl == seed.downloadUrl || it.id == MediaBookmarkCodec.bookmarkIdForCinema(seed)
            }
          val updatedBookmarks =
            if (matchingBookmark != null) {
              val seen =
                MediaBookmarkCodec.markSeen(
                  bookmark = matchingBookmark,
                  updatedCount = episodes.size,
                  updatedLatestLabel = MediaBookmarkCodec.latestCinemaEpisodeLabel(episodes),
                  seenAtMs = timeProvider(),
                )
              MediaBookmarkStoreHelper.upsert(settings, seen, movieBookmarkKinds)
            } else {
              _uiState.value.bookmarks
            }

          _uiState.update {
            it.copy(
              isLoadingSeriesEpisodes = false,
              seriesEpisodes = episodes,
              selectedEpisodeUrls = setOf(seed.downloadUrl),
              sameAuthorOnly = defaultSameAuthorOnly,
              seriesEpisodesError = null,
              bookmarks = updatedBookmarks,
            )
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isLoadingSeriesEpisodes = false) }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isLoadingSeriesEpisodes = false,
              seriesEpisodesError =
                e.message?.takeIf { m -> m.isNotBlank() } ?: "Failed to load series episodes",
            )
          }
        }
      }
  }

  fun dismissSeriesSheet() {
    repository.cancelCinemaSeriesFetch()
    seriesJob?.cancel()
    seriesJob = null
    _uiState.update {
      it.copy(
        seriesSeed = null,
        isLoadingSeriesEpisodes = false,
        seriesEpisodesError = null,
        seriesEpisodes = emptyList(),
        selectedEpisodeUrls = emptySet(),
        sameAuthorOnly = false,
      )
    }
  }

  fun onSameAuthorOnlyChanged(enabled: Boolean) {
    _uiState.update { state ->
      val nextState = state.copy(sameAuthorOnly = enabled)
      val visible = nextState.visibleSeriesEpisodes
      val visibleUrls = visible.mapTo(HashSet()) { it.downloadUrl }
      val retained = state.selectedEpisodeUrls.intersect(visibleUrls)
      val fallbackSelection =
        retained.ifEmpty {
          state.seriesSeed?.downloadUrl?.takeIf { it in visibleUrls }?.let(::setOf)
            ?: visible.firstOrNull()?.downloadUrl?.let(::setOf)
            ?: emptySet()
        }
      nextState.copy(selectedEpisodeUrls = fallbackSelection)
    }
  }

  fun toggleEpisodeSelection(downloadUrl: String) {
    _uiState.update { state ->
      val next = state.selectedEpisodeUrls.toMutableSet()
      if (!next.add(downloadUrl)) {
        next.remove(downloadUrl)
      }
      state.copy(selectedEpisodeUrls = next)
    }
  }

  fun selectAllEpisodes() {
    _uiState.update { state ->
      state.copy(selectedEpisodeUrls = state.visibleSeriesEpisodes.map { it.downloadUrl }.toSet())
    }
  }

  fun clearEpisodeSelection() {
    _uiState.update { it.copy(selectedEpisodeUrls = emptySet()) }
  }

  fun buildSelectedEpisodesDownloadOptions(): List<DownloadRequestOptions> {
    val state = _uiState.value
    return state.visibleSeriesEpisodes
      .filter { it.downloadUrl in state.selectedEpisodeUrls }
      .map { ep -> buildDownloadOptions(ep) }
  }

  fun toggleBookmark(item: CinemaSearchResult) {
    val id = MediaBookmarkCodec.bookmarkIdForCinema(item)
    val existing = _uiState.value.bookmarks.firstOrNull { it.id == id }
    if (existing != null) {
      val updated = MediaBookmarkStoreHelper.removeById(settings, id, movieBookmarkKinds)
      _uiState.update { it.copy(bookmarks = updated, updateStatusMessage = null) }
      return
    }

    val loadedEpisodes =
      if (_uiState.value.seriesSeed?.downloadUrl == item.downloadUrl) {
        _uiState.value.seriesEpisodes
      } else {
        emptyList()
      }
    val bookmark =
      MediaBookmarkCodec.forCinemaItem(
        item = item,
        knownEpisodes = loadedEpisodes,
        nowMs = timeProvider(),
      )
    val updated = MediaBookmarkStoreHelper.upsert(settings, bookmark, movieBookmarkKinds)
    _uiState.update { it.copy(bookmarks = updated, updateStatusMessage = null) }

    if (loadedEpisodes.isEmpty()) {
      viewModelScope.launch {
        val fetched =
          try {
            repository.fetchCinemaSeriesEpisodes(item)
          } catch (e: CancellationException) {
            throw e
          } catch (_: Throwable) {
            emptyList()
          }
        if (fetched.isNotEmpty() && _uiState.value.bookmarks.any { it.id == id }) {
          val seeded = MediaBookmarkCodec.applyCinemaSeriesUpdate(bookmark, fetched, timeProvider())
          val refreshed =
            MediaBookmarkStoreHelper.replaceMatchingIds(
              settings = settings,
              updatesById = mapOf(id to seeded),
              visibleKinds = movieBookmarkKinds,
            )
          _uiState.update { it.copy(bookmarks = refreshed) }
        }
      }
    }
  }

  fun removeBookmark(bookmarkId: String) {
    val updated = MediaBookmarkStoreHelper.removeById(settings, bookmarkId, movieBookmarkKinds)
    _uiState.update { it.copy(bookmarks = updated) }
  }

  fun toCinemaSearchResult(bookmark: MediaBookmark): CinemaSearchResult =
    CinemaSearchResult(
      id = bookmark.id,
      title = bookmark.title,
      author = bookmark.author,
      authorId = bookmark.authorId,
      thumbnailUrl = bookmark.thumbnailUrl,
      downloadUrl = bookmark.targetUrl,
      sourceLabel = bookmark.sourceLabel,
    )

  fun checkBookmarksForUpdates() {
    val movieBookmarks = _uiState.value.bookmarks.filter { it.kind == SavedMediaKind.MOVIE }
    if (movieBookmarks.isEmpty()) {
      _uiState.update {
        it.copy(updateStatusMessage = "Bookmark an anime or series first to check for new episodes.")
      }
      return
    }
    if (_uiState.value.isCheckingUpdates) return

    updatesJob?.cancel()
    updatesJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isCheckingUpdates = true, updateStatusMessage = null) }
        try {
          val updatesMap = linkedMapOf<String, MediaBookmark>()
          var withNewCount = 0
          movieBookmarks.forEach { b ->
            val seed = toCinemaSearchResult(b)
            val episodes =
              try {
                repository.fetchCinemaSeriesEpisodes(seed)
              } catch (e: CancellationException) {
                throw e
              } catch (_: Throwable) {
                null
              } ?: return@forEach
            val next = MediaBookmarkCodec.applyCinemaSeriesUpdate(b, episodes, timeProvider())
            if (next.newUpdatesCount > 0) withNewCount++
            updatesMap[b.id] = next
          }
          val refreshed =
            MediaBookmarkStoreHelper.replaceMatchingIds(settings, updatesMap, movieBookmarkKinds)
          val msg =
            when {
              updatesMap.isEmpty() -> "Could not check episodes right now."
              withNewCount > 0 -> "New episodes found for $withNewCount saved item(s)!"
              else -> "Checked ${updatesMap.size} saved item(s) — no new episodes yet."
            }
          _uiState.update {
            it.copy(
              bookmarks = refreshed,
              isCheckingUpdates = false,
              updateStatusMessage = msg,
            )
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isCheckingUpdates = false) }
        }
      }
  }

  fun buildDownloadOptions(item: CinemaSearchResult): DownloadRequestOptions {
    val state = _uiState.value
    return DownloadRequestOptions(
      url = item.downloadUrl,
      quality = state.selectedQuality,
      includeSubtitles = state.includeSubtitles,
      customTitle = item.title,
      removeSponsors = state.removeSponsors,
      origin = DownloadOrigin.MOVIES,
      audioLanguage = state.selectedAudioLanguage,
      subtitleLanguage = state.selectedSubtitleLanguage,
    )
  }

  private fun resolveVideoQuality(candidate: VideoQuality): VideoQuality =
    if (candidate.isAudioOnly || candidate.isGif) VideoQuality.P720 else candidate
}

package com.example.videodownloader.ui.books

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.AudiobookChapter
import com.example.videodownloader.data.BookCategory
import com.example.videodownloader.data.BookFormat
import com.example.videodownloader.data.BookJsonParser
import com.example.videodownloader.data.BookSearchResult
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MangaChapter
import com.example.videodownloader.data.MangaChapterLanguageFilter
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.MediaBookmarkCodec
import com.example.videodownloader.data.MediaBookmarkStoreHelper
import com.example.videodownloader.data.MultiSourceSearchHelper
import com.example.videodownloader.data.SavedMediaKind
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BooksUiState(
  val queryInput: String = "",
  val isSearching: Boolean = false,
  val errorMessage: String? = null,
  val results: List<BookSearchResult> = emptyList(),
  val selectedCategory: BookCategory = BookCategory.ALL,
  val selectedFormat: BookFormat = BookFormat.PDF,
  val selectedSources: Set<BookSource> = setOf(BookSource.AUTO),
  val failedSourceLabels: List<String> = emptyList(),
  val selectedManga: BookSearchResult? = null,
  val isLoadingChapters: Boolean = false,
  val chaptersError: String? = null,
  val chapters: List<MangaChapter> = emptyList(),
  val selectedChapterSpecs: Set<String> = emptySet(),
  val chapterLanguageFilter: MangaChapterLanguageFilter = MangaChapterLanguageFilter.ALL,
  val mergeSelectedChapters: Boolean = false,
  val selectedAudiobook: BookSearchResult? = null,
  val isLoadingAudioChapters: Boolean = false,
  val audioChaptersError: String? = null,
  val audioChapters: List<AudiobookChapter> = emptyList(),
  val selectedAudioChapterUrls: Set<String> = emptySet(),
  val bookmarks: List<MediaBookmark> = emptyList(),
  val isCheckingUpdates: Boolean = false,
  val updateStatusMessage: String? = null,
) {
  val visibleChapters: List<MangaChapter>
    get() =
      when (val code = chapterLanguageFilter.code) {
        null -> chapters
        else -> chapters.filter { it.language.equals(code, ignoreCase = true) }
      }

  val selectedSource: BookSource
    get() = selectedSources.firstOrNull() ?: BookSource.AUTO
}

/** Manages search for public books (Archive.org, Open Library), MangaDex chapters/volumes, and bookmarks. */
class BooksViewModel(
  private val repository: VideoRepository,
  private val settings: SettingsStore,
  private val timeProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val bookBookmarkKinds = setOf(SavedMediaKind.MANGA, SavedMediaKind.BOOK, SavedMediaKind.AUDIOBOOK)

  private val _uiState =
    MutableStateFlow(
      BooksUiState(
        selectedCategory = settings.getBookCategory(),
        selectedFormat = settings.getBookFormat(),
        selectedSources = settings.getBookSources(),
        bookmarks = MediaBookmarkStoreHelper.loadByKinds(settings, bookBookmarkKinds),
      ),
    )
  val uiState: StateFlow<BooksUiState> = _uiState.asStateFlow()

  private var searchJob: Job? = null
  private var chaptersJob: Job? = null
  private var updatesJob: Job? = null

  fun syncBookmarks() {
    _uiState.update {
      it.copy(bookmarks = MediaBookmarkStoreHelper.loadByKinds(settings, bookBookmarkKinds))
    }
  }

  fun onQueryChanged(query: String) {
    _uiState.update { it.copy(queryInput = query, errorMessage = null) }
  }

  fun onCategorySelected(category: BookCategory) {
    settings.setBookCategory(category)
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun onFormatSelected(format: BookFormat) {
    settings.setBookFormat(format)
    _uiState.update { it.copy(selectedFormat = format) }
  }

  fun onSourceSelected(source: BookSource) {
    val next =
      MultiSourceSearchHelper.toggleSelection(
        current = _uiState.value.selectedSources,
        toggled = source,
        autoValue = BookSource.AUTO,
      )
    settings.setBookSources(next)
    _uiState.update { it.copy(selectedSources = next) }
  }

  fun search(queryOverride: String? = null) {
    val query = (queryOverride ?: _uiState.value.queryInput).trim()
    if (query.isEmpty()) {
      _uiState.update {
        it.copy(errorMessage = "Enter a book, author, or manga title.")
      }
      return
    }
    if (queryOverride != null) {
      _uiState.update { it.copy(queryInput = query) }
    }

    searchJob?.cancel()
    repository.cancelBookSearch()
    searchJob =
      viewModelScope.launch {
        val snap = _uiState.value
        _uiState.update { it.copy(isSearching = true, errorMessage = null, failedSourceLabels = emptyList()) }
        try {
          val activeSources = snap.selectedSources
          val (mergedResults, failedLabels) =
            if (activeSources.size > 1 && BookSource.AUTO !in activeSources) {
              val multi =
                MultiSourceSearchHelper.searchInParallel(
                  sources = activeSources.toList(),
                  labelOf = { it.label },
                  dedupeKey = { "${it.title} ${it.author.orEmpty()} ${it.sourceLabel}" },
                  fetch = { src ->
                    repository.searchBooksAndManga(
                      query = query,
                      category = snap.selectedCategory,
                      source = src,
                    ).results
                  },
                )
              multi.items to multi.failedLabels
            } else {
              val collection =
                repository.searchBooksAndManga(
                  query = query,
                  category = snap.selectedCategory,
                  source = activeSources.firstOrNull() ?: BookSource.AUTO,
                )
              collection.results to emptyList()
            }
          if (mergedResults.isEmpty()) {
            _uiState.update {
              it.copy(
                isSearching = false,
                results = emptyList(),
                failedSourceLabels = failedLabels,
                errorMessage = "No open books or manga chapters found for \"$query\". Try another source or search in Browser.",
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
              errorMessage = e.message?.takeIf { m -> m.isNotBlank() } ?: "Book & manga search failed",
            )
          }
        }
      }
  }

  fun cancelSearch() {
    repository.cancelBookSearch()
    searchJob?.cancel()
    searchJob = null
    _uiState.update { it.copy(isSearching = false) }
  }

  fun clearResults() {
    cancelSearch()
    dismissChaptersSheet()
    dismissAudioChaptersSheet()
    _uiState.update {
      it.copy(
        queryInput = "",
        results = emptyList(),
        errorMessage = null,
      )
    }
  }

  fun openMangaChapters(item: BookSearchResult) {
    val mangaId = BookJsonParser.extractMangaDexId(item.targetUrl) ?: return
    chaptersJob?.cancel()
    _uiState.update {
      it.copy(
        selectedManga = item,
        isLoadingChapters = true,
        chaptersError = null,
        chapters = emptyList(),
        selectedChapterSpecs = emptySet(),
        chapterLanguageFilter = MangaChapterLanguageFilter.ALL,
      )
    }
    chaptersJob =
      viewModelScope.launch {
        try {
          val chapters = repository.fetchMangaChapters(mangaId)
          if (chapters.isEmpty()) {
            _uiState.update {
              it.copy(
                isLoadingChapters = false,
                chapters = emptyList(),
                chaptersError = "No directly downloadable RU/EN chapters on MangaDex. Try opening the page in Browser.",
              )
            }
          } else {
            val bookmarkId = MediaBookmarkCodec.bookmarkIdForBook(item)
            val existingBookmark = _uiState.value.bookmarks.firstOrNull { it.id == bookmarkId }
            val updatedBookmarks =
              if (existingBookmark != null) {
                val seen =
                  MediaBookmarkCodec.markSeen(
                    bookmark = existingBookmark,
                    updatedCount = chapters.size,
                    updatedLatestLabel = MediaBookmarkCodec.latestMangaChapterLabel(chapters),
                    seenAtMs = timeProvider(),
                  )
                MediaBookmarkStoreHelper.upsert(settings, seen, bookBookmarkKinds)
              } else {
                _uiState.value.bookmarks
              }
            val defaultSelection = chapters.firstOrNull()?.let { setOf(it.downloadSpec) }.orEmpty()
            _uiState.update {
              it.copy(
                isLoadingChapters = false,
                chapters = chapters,
                selectedChapterSpecs = defaultSelection,
                chaptersError = null,
                bookmarks = updatedBookmarks,
              )
            }
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isLoadingChapters = false) }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isLoadingChapters = false,
              chaptersError = e.message?.takeIf { m -> m.isNotBlank() } ?: "Failed to load chapters",
            )
          }
        }
      }
  }

  fun dismissChaptersSheet() {
    chaptersJob?.cancel()
    chaptersJob = null
    _uiState.update {
      it.copy(
        selectedManga = null,
        isLoadingChapters = false,
        chaptersError = null,
        chapters = emptyList(),
        selectedChapterSpecs = emptySet(),
        chapterLanguageFilter = MangaChapterLanguageFilter.ALL,
      )
    }
  }

  fun onChapterLanguageFilterSelected(filter: MangaChapterLanguageFilter) {
    _uiState.update { state ->
      val updatedState = state.copy(chapterLanguageFilter = filter)
      val visible = updatedState.visibleChapters
      val visibleSpecs = visible.mapTo(HashSet()) { it.downloadSpec }
      val retained = state.selectedChapterSpecs.intersect(visibleSpecs)
      val nextSelection =
        retained.ifEmpty {
          visible.firstOrNull()?.let { setOf(it.downloadSpec) }.orEmpty()
        }
      updatedState.copy(selectedChapterSpecs = nextSelection)
    }
  }

  fun onMergeSelectedChaptersChanged(enabled: Boolean) {
    _uiState.update { it.copy(mergeSelectedChapters = enabled) }
  }

  fun toggleChapterSelection(downloadSpec: String) {
    _uiState.update { state ->
      val next = state.selectedChapterSpecs.toMutableSet()
      if (!next.add(downloadSpec)) {
        next.remove(downloadSpec)
      }
      state.copy(selectedChapterSpecs = next)
    }
  }

  fun selectAllChapters() {
    _uiState.update { state ->
      state.copy(selectedChapterSpecs = state.visibleChapters.map { it.downloadSpec }.toSet())
    }
  }

  fun clearChapterSelection() {
    _uiState.update { it.copy(selectedChapterSpecs = emptySet()) }
  }

  fun openAudiobookChapters(item: BookSearchResult) {
    if (!item.isAudiobook) return
    chaptersJob?.cancel()
    _uiState.update {
      it.copy(
        selectedAudiobook = item,
        isLoadingAudioChapters = true,
        audioChaptersError = null,
        audioChapters = emptyList(),
        selectedAudioChapterUrls = emptySet(),
      )
    }
    chaptersJob =
      viewModelScope.launch {
        try {
          val tracks = repository.fetchAudiobookChapters(item)
          if (tracks.isEmpty()) {
            _uiState.update {
              it.copy(
                isLoadingAudioChapters = false,
                audioChapters = emptyList(),
                audioChaptersError = "No downloadable audio chapters found. Try opening this book in Browser.",
              )
            }
          } else {
            val bookmarkId = MediaBookmarkCodec.bookmarkIdForBook(item)
            val existingBookmark = _uiState.value.bookmarks.firstOrNull { it.id == bookmarkId }
            val updatedBookmarks =
              if (existingBookmark != null) {
                val seen =
                  MediaBookmarkCodec.markSeen(
                    bookmark = existingBookmark,
                    updatedCount = tracks.size,
                    updatedLatestLabel = MediaBookmarkCodec.latestAudiobookChapterLabel(tracks),
                    seenAtMs = timeProvider(),
                  )
                MediaBookmarkStoreHelper.upsert(settings, seen, bookBookmarkKinds)
              } else {
                _uiState.value.bookmarks
              }
            val defaultSel = tracks.firstOrNull()?.downloadUrl?.let(::setOf).orEmpty()
            _uiState.update {
              it.copy(
                isLoadingAudioChapters = false,
                audioChapters = tracks,
                selectedAudioChapterUrls = defaultSel,
                audioChaptersError = null,
                bookmarks = updatedBookmarks,
              )
            }
          }
        } catch (_: CancellationException) {
          _uiState.update { it.copy(isLoadingAudioChapters = false) }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isLoadingAudioChapters = false,
              audioChaptersError = e.message?.takeIf { m -> m.isNotBlank() } ?: "Failed to load audiobook chapters",
            )
          }
        }
      }
  }

  fun dismissAudioChaptersSheet() {
    chaptersJob?.cancel()
    chaptersJob = null
    _uiState.update {
      it.copy(
        selectedAudiobook = null,
        isLoadingAudioChapters = false,
        audioChaptersError = null,
        audioChapters = emptyList(),
        selectedAudioChapterUrls = emptySet(),
      )
    }
  }

  fun toggleAudioChapterSelection(downloadUrl: String) {
    _uiState.update { state ->
      val next = state.selectedAudioChapterUrls.toMutableSet()
      if (!next.add(downloadUrl)) {
        next.remove(downloadUrl)
      }
      state.copy(selectedAudioChapterUrls = next)
    }
  }

  fun selectAllAudioChapters() {
    _uiState.update { state ->
      state.copy(selectedAudioChapterUrls = state.audioChapters.map { it.downloadUrl }.toSet())
    }
  }

  fun clearAudioChapterSelection() {
    _uiState.update { it.copy(selectedAudioChapterUrls = emptySet()) }
  }

  fun buildAudioChapterDownloadOptions(
    bookTitle: String,
    chapter: AudiobookChapter,
  ): DownloadRequestOptions {
    val numPrefix = String.format(Locale.US, "%02d", chapter.sectionNumber)
    val customTitle = "$bookTitle - $numPrefix ${chapter.title}".trim()
    val audioFmt =
      when (chapter.formatLabel?.uppercase(Locale.US)) {
        "OPUS" -> AudioFormat.OPUS
        "FLAC" -> AudioFormat.FLAC
        "M4A", "M4B" -> AudioFormat.M4A
        else -> AudioFormat.MP3
      }
    return DownloadRequestOptions(
      url = chapter.downloadUrl,
      quality = VideoQuality.AUDIO,
      audioFormat = audioFmt,
      customTitle = customTitle,
      allowDirectFallback = true,
      embedAudioMetadata = false,
      embedLyrics = false,
      isDirectAudioFile = true,
      origin = DownloadOrigin.BOOKS,
    )
  }

  fun buildSelectedAudioChaptersDownloadOptions(): List<DownloadRequestOptions> {
    val state = _uiState.value
    val bookTitle = state.selectedAudiobook?.title ?: return emptyList()
    return state.audioChapters
      .filter { it.downloadUrl in state.selectedAudioChapterUrls }
      .map { ch -> buildAudioChapterDownloadOptions(bookTitle, ch) }
  }

  fun toggleBookmark(item: BookSearchResult) {
    val id = MediaBookmarkCodec.bookmarkIdForBook(item)
    val existing = _uiState.value.bookmarks.firstOrNull { it.id == id }
    if (existing != null) {
      val updated = MediaBookmarkStoreHelper.removeById(settings, id, bookBookmarkKinds)
      _uiState.update { it.copy(bookmarks = updated, updateStatusMessage = null) }
      return
    }

    if (item.isAudiobook) {
      val loadedAudio =
        if (_uiState.value.selectedAudiobook?.targetUrl == item.targetUrl) {
          _uiState.value.audioChapters
        } else {
          emptyList()
        }
      val bookmark =
        MediaBookmarkCodec.forAudiobook(
          item = item,
          knownChapters = loadedAudio,
          nowMs = timeProvider(),
        )
      val updated = MediaBookmarkStoreHelper.upsert(settings, bookmark, bookBookmarkKinds)
      _uiState.update { it.copy(bookmarks = updated, updateStatusMessage = null) }

      if (loadedAudio.isEmpty()) {
        viewModelScope.launch {
          val fetched =
            try {
              repository.fetchAudiobookChapters(item)
            } catch (e: CancellationException) {
              throw e
            } catch (_: Throwable) {
              emptyList()
            }
          if (fetched.isNotEmpty() && _uiState.value.bookmarks.any { it.id == id }) {
            val seeded = MediaBookmarkCodec.applyAudiobookFeedUpdate(bookmark, fetched, timeProvider())
            val refreshed =
              MediaBookmarkStoreHelper.replaceMatchingIds(
                settings = settings,
                updatesById = mapOf(id to seeded),
                visibleKinds = bookBookmarkKinds,
              )
            _uiState.update { it.copy(bookmarks = refreshed) }
          }
        }
      }
      return
    }

    val loadedChapters =
      if (_uiState.value.selectedManga?.targetUrl == item.targetUrl) {
        _uiState.value.chapters
      } else {
        emptyList()
      }
    val bookmark =
      MediaBookmarkCodec.forBookOrManga(
        item = item,
        knownChapters = loadedChapters,
        nowMs = timeProvider(),
      )
    val updated = MediaBookmarkStoreHelper.upsert(settings, bookmark, bookBookmarkKinds)
    _uiState.update { it.copy(bookmarks = updated, updateStatusMessage = null) }

    val mangaId = BookJsonParser.extractMangaDexId(item.targetUrl)
    if (mangaId != null && loadedChapters.isEmpty()) {
      viewModelScope.launch {
        val fetched =
          try {
            repository.fetchMangaChapters(mangaId)
          } catch (e: CancellationException) {
            throw e
          } catch (_: Throwable) {
            emptyList()
          }
        if (fetched.isNotEmpty() && _uiState.value.bookmarks.any { it.id == id }) {
          val seeded = MediaBookmarkCodec.applyMangaFeedUpdate(bookmark, fetched, timeProvider())
          val refreshed =
            MediaBookmarkStoreHelper.replaceMatchingIds(
              settings = settings,
              updatesById = mapOf(id to seeded),
              visibleKinds = bookBookmarkKinds,
            )
          _uiState.update { it.copy(bookmarks = refreshed) }
        }
      }
    }
  }

  fun removeBookmark(bookmarkId: String) {
    val updated = MediaBookmarkStoreHelper.removeById(settings, bookmarkId, bookBookmarkKinds)
    _uiState.update { it.copy(bookmarks = updated) }
  }

  fun checkBookmarksForUpdates() {
    val updatable =
      _uiState.value.bookmarks.filter {
        it.kind == SavedMediaKind.MANGA || it.kind == SavedMediaKind.AUDIOBOOK
      }
    if (updatable.isEmpty()) {
      _uiState.update {
        it.copy(updateStatusMessage = "Bookmark a manga or audiobook first to check for new chapters.")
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
          updatable.forEach { b ->
            when (b.kind) {
              SavedMediaKind.MANGA -> {
                val mangaId = BookJsonParser.extractMangaDexId(b.targetUrl) ?: return@forEach
                val chapters =
                  try {
                    repository.fetchMangaChapters(mangaId)
                  } catch (e: CancellationException) {
                    throw e
                  } catch (_: Throwable) {
                    null
                  } ?: return@forEach
                val next = MediaBookmarkCodec.applyMangaFeedUpdate(b, chapters, timeProvider())
                if (next.newUpdatesCount > 0) withNewCount++
                updatesMap[b.id] = next
              }
              SavedMediaKind.AUDIOBOOK -> {
                val chapters =
                  try {
                    repository.fetchAudiobookChapters(toBookSearchResult(b))
                  } catch (e: CancellationException) {
                    throw e
                  } catch (_: Throwable) {
                    null
                  } ?: return@forEach
                val next = MediaBookmarkCodec.applyAudiobookFeedUpdate(b, chapters, timeProvider())
                if (next.newUpdatesCount > 0) withNewCount++
                updatesMap[b.id] = next
              }
              else -> Unit
            }
          }
          val refreshed = MediaBookmarkStoreHelper.replaceMatchingIds(settings, updatesMap, bookBookmarkKinds)
          val msg =
            when {
              updatesMap.isEmpty() -> "Could not reach source feeds to check updates."
              withNewCount > 0 -> "New chapters found in $withNewCount saved item(s)!"
              else -> "Checked ${updatesMap.size} saved item(s) — no new chapters yet."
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

  fun toBookSearchResult(bookmark: MediaBookmark): BookSearchResult =
    BookSearchResult(
      id = bookmark.id,
      title = bookmark.title,
      author = bookmark.author,
      isManga = bookmark.kind == SavedMediaKind.MANGA,
      isAudiobook = bookmark.kind == SavedMediaKind.AUDIOBOOK,
      hasDownloadableChapters =
        bookmark.kind == SavedMediaKind.MANGA || bookmark.kind == SavedMediaKind.AUDIOBOOK,
      thumbnailUrl = bookmark.thumbnailUrl,
      targetUrl = bookmark.targetUrl,
      webUrl = bookmark.webUrl,
      sourceLabel = bookmark.sourceLabel,
    )

  fun buildBookDownloadOptions(item: BookSearchResult): DownloadRequestOptions =
    DownloadRequestOptions(
      url = item.targetUrl,
      quality = VideoQuality.BEST,
      customTitle = item.title,
      preferredBookFormat = _uiState.value.selectedFormat,
      origin = DownloadOrigin.BOOKS,
    )

  fun buildChapterDownloadOptions(
    mangaTitle: String,
    chapter: MangaChapter,
  ): DownloadRequestOptions {
    val chNum = chapter.chapterNumber?.let { "Ch $it" } ?: "Chapter"
    val langTag = chapter.language?.let { " [$it]" }.orEmpty()
    val customTitle = "$mangaTitle - $chNum$langTag"
    return DownloadRequestOptions(
      url = chapter.downloadSpec,
      quality = VideoQuality.BEST,
      customTitle = customTitle,
      preferredBookFormat = _uiState.value.selectedFormat,
      origin = DownloadOrigin.BOOKS,
    )
  }

  fun buildSelectedChaptersDownloadOptions(): List<DownloadRequestOptions> {
    val state = _uiState.value
    val manga = state.selectedManga ?: return emptyList()
    val mangaTitle = manga.title
    val selected = state.visibleChapters.filter { it.downloadSpec in state.selectedChapterSpecs }
    if (selected.isEmpty()) return emptyList()

    if (state.mergeSelectedChapters && selected.size >= 2) {
      val mangaId = BookJsonParser.extractMangaDexId(manga.targetUrl)
      if (mangaId != null) {
        val firstNum = selected.first().chapterNumber
        val lastNum = selected.last().chapterNumber
        val rangeLabel =
          if (!firstNum.isNullOrBlank() && !lastNum.isNullOrBlank() && firstNum != lastNum) {
            "Ch $firstNum-$lastNum"
          } else {
            "${selected.size} ch."
          }
        val langTag = state.chapterLanguageFilter.code?.let { " [$it]" }.orEmpty()
        return listOf(
          DownloadRequestOptions(
            url = BookJsonParser.buildMangaBundleUrl(mangaId, selected.map { it.id }),
            quality = VideoQuality.BEST,
            customTitle = "$mangaTitle ($rangeLabel)$langTag",
            preferredBookFormat = state.selectedFormat,
            origin = DownloadOrigin.BOOKS,
          ),
        )
      }
    }

    return selected.map { chapter -> buildChapterDownloadOptions(mangaTitle, chapter) }
  }
}

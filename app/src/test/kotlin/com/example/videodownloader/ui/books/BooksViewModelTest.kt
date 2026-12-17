package com.example.videodownloader.ui.books

import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.AudiobookChapter
import com.example.videodownloader.data.BookCategory
import com.example.videodownloader.data.BookFormat
import com.example.videodownloader.data.BookSearchCollection
import com.example.videodownloader.data.BookSearchResult
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.DownloadEvent
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.EngineUpdateStatus
import com.example.videodownloader.data.MangaChapter
import com.example.videodownloader.data.MangaChapterLanguageFilter
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BooksViewModelTest {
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
  fun searchBooksMangaChaptersSelectionAndBuildOptionsWork() = runTest {
    val book =
      BookSearchResult(
        id = "archive_sherlock",
        title = "The Adventures of Sherlock Holmes",
        author = "Arthur Conan Doyle",
        isManga = false,
        hasDownloadableChapters = false,
        targetUrl = "archivebook://adventuresofsher00doylrich",
        webUrl = "https://archive.org/details/adventuresofsher00doylrich",
        sourceLabel = "Archive.org",
      )
    val manga =
      BookSearchResult(
        id = "md_1",
        title = "Chainsaw Man",
        author = "Tatsuki Fujimoto",
        isManga = true,
        hasDownloadableChapters = true,
        targetUrl = "mangadex://manga-uuid-1",
        webUrl = "https://mangadex.org/title/manga-uuid-1",
        sourceLabel = "MangaDex",
      )
    val ch1 = MangaChapter("ch1", "1", "1", "Dog & Chainsaw", "RU", 50, "mangadexchapter://ch1")
    val ch2 = MangaChapter("ch2", "2", "1", "Arrival in Tokyo", "EN", 24, "mangadexchapter://ch2")

    val repo =
      FakeBooksRepo(
        collection = BookSearchCollection(listOf(book, manga)),
        chaptersToReturn = listOf(ch1, ch2),
      )
    val settings = FakeBooksSettingsStore()
    val vm = BooksViewModel(repo, settings)

    vm.onCategorySelected(BookCategory.MANGA)
    vm.onFormatSelected(BookFormat.CBZ)
    vm.onSourceSelected(BookSource.MANGADEX)

    assertEquals(BookCategory.MANGA, settings.getBookCategory())
    assertEquals(BookFormat.CBZ, settings.getBookFormat())
    assertEquals(BookSource.MANGADEX, settings.getBookSource())

    vm.search("Chainsaw Man")
    advanceUntilIdle()

    assertFalse(vm.uiState.value.isSearching)
    assertEquals(2, vm.uiState.value.results.size)
    assertEquals(BookCategory.MANGA, repo.lastCategory)
    assertEquals(BookSource.MANGADEX, repo.lastSource)

    val bookReq = vm.buildBookDownloadOptions(book)
    assertEquals("archivebook://adventuresofsher00doylrich", bookReq.url)
    assertEquals(BookFormat.CBZ, bookReq.preferredBookFormat)

    vm.openMangaChapters(manga)
    advanceUntilIdle()
    assertEquals(2, vm.uiState.value.chapters.size)
    assertEquals(setOf("mangadexchapter://ch1"), vm.uiState.value.selectedChapterSpecs)

    vm.selectAllChapters()
    val selectedReqs = vm.buildSelectedChaptersDownloadOptions()
    assertEquals(2, selectedReqs.size)
    assertEquals("mangadexchapter://ch1", selectedReqs[0].url)
    assertEquals("Chainsaw Man - Ch 1 [RU]", selectedReqs[0].customTitle)
    assertEquals(BookFormat.CBZ, selectedReqs[0].preferredBookFormat)

    vm.dismissChaptersSheet()
    assertNull(vm.uiState.value.selectedManga)
    assertTrue(vm.uiState.value.chapters.isEmpty())
  }

  @Test
  fun languageFilterCombinedVolumeAndBookmarkUpdateCheckWork() = runTest {
    val manga =
      BookSearchResult(
        id = "md_1",
        title = "Berserk",
        author = "Kentaro Miura",
        isManga = true,
        hasDownloadableChapters = true,
        targetUrl = "mangadex://berserk-id",
        webUrl = "https://mangadex.org/title/berserk-id",
        sourceLabel = "MangaDex",
      )
    val ch1Ru = MangaChapter("r1", "1", "1", "Prologue", "RU", 20, "mangadexchapter://r1")
    val ch1En = MangaChapter("e1", "1", "1", "Prologue", "EN", 20, "mangadexchapter://e1")
    val ch2Ru = MangaChapter("r2", "2", "1", "Brand", "RU", 25, "mangadexchapter://r2")

    val repo =
      FakeBooksRepo(
        collection = BookSearchCollection(listOf(manga)),
        chaptersToReturn = listOf(ch1Ru, ch1En, ch2Ru),
      )
    val settings = FakeBooksSettingsStore()
    val vm = BooksViewModel(repo, settings, timeProvider = { 1000L })

    vm.onFormatSelected(BookFormat.CBZ)
    vm.openMangaChapters(manga)
    advanceUntilIdle()

    vm.onChapterLanguageFilterSelected(MangaChapterLanguageFilter.RU)
    assertEquals(listOf(ch1Ru, ch2Ru), vm.uiState.value.visibleChapters)

    vm.selectAllChapters()
    vm.onMergeSelectedChaptersChanged(true)
    val combinedReqs = vm.buildSelectedChaptersDownloadOptions()
    assertEquals(1, combinedReqs.size)
    assertEquals("mangabundle://berserk-id?chapters=r1,r2", combinedReqs[0].url)
    assertEquals("Berserk (Ch 1-2) [RU]", combinedReqs[0].customTitle)
    assertEquals(BookFormat.CBZ, combinedReqs[0].preferredBookFormat)

    // Bookmark while chapters open seeds count=3; then simulate 4th chapter arriving on MangaDex.
    vm.toggleBookmark(manga)
    assertEquals(1, vm.uiState.value.bookmarks.size)
    assertEquals(3, vm.uiState.value.bookmarks.single().lastKnownCount)

    val ch3Ru = MangaChapter("r3", "3", "1", "Griffith", "RU", 30, "mangadexchapter://r3")
    repo.chaptersToReturn = listOf(ch1Ru, ch1En, ch2Ru, ch3Ru)

    vm.checkBookmarksForUpdates()
    advanceUntilIdle()
    val updatedBookmark = vm.uiState.value.bookmarks.single()
    assertEquals(1, updatedBookmark.newUpdatesCount)
    assertEquals("Ch. 3 [RU]", updatedBookmark.latestUpdateLabel)

    // Opening chapters marks updates as seen.
    vm.openMangaChapters(manga)
    advanceUntilIdle()
    val seenBookmark = vm.uiState.value.bookmarks.single()
    assertEquals(0, seenBookmark.newUpdatesCount)
    assertEquals(4, seenBookmark.lastKnownCount)
  }

  @Test
  fun audiobookChaptersBatchSelectionAndBookmarksWork() = runTest {
    val audiobook =
      BookSearchResult(
        id = "lv_52",
        title = "Sherlock Holmes",
        author = "Arthur Conan Doyle",
        isManga = false,
        isAudiobook = true,
        hasDownloadableChapters = true,
        targetUrl = "librivox://52",
        webUrl = "https://librivox.org/52",
        sourceLabel = "LibriVox",
      )
    val ch1 = AudiobookChapter("a1", 1, "Scandal in Bohemia", "https://archive.org/ch1.mp3", 900, "MP3")
    val ch2 = AudiobookChapter("a2", 2, "Red-Headed League", "https://archive.org/ch2.mp3", 950, "MP3")

    val repo =
      FakeBooksRepo(
        collection = BookSearchCollection(listOf(audiobook)),
        chaptersToReturn = emptyList(),
        audiobookChaptersToReturn = listOf(ch1, ch2),
      )
    val settings = FakeBooksSettingsStore()
    val vm = BooksViewModel(repo, settings, timeProvider = { 5000L })

    vm.onCategorySelected(BookCategory.AUDIOBOOKS)
    vm.openAudiobookChapters(audiobook)
    advanceUntilIdle()

    assertEquals(2, vm.uiState.value.audioChapters.size)
    vm.selectAllAudioChapters()
    val batch = vm.buildSelectedAudioChaptersDownloadOptions()
    assertEquals(2, batch.size)
    assertEquals("https://archive.org/ch1.mp3", batch[0].url)
    assertEquals(VideoQuality.AUDIO, batch[0].quality)
    assertTrue(batch[0].isDirectAudioFile)
    assertEquals("Sherlock Holmes - 01 Scandal in Bohemia", batch[0].customTitle)

    vm.toggleBookmark(audiobook)
    assertEquals(1, vm.uiState.value.bookmarks.size)
    assertEquals(2, vm.uiState.value.bookmarks.single().lastKnownCount)

    val ch3 = AudiobookChapter("a3", 3, "Case of Identity", "https://archive.org/ch3.mp3", 800, "MP3")
    repo.audiobookChaptersToReturn = listOf(ch1, ch2, ch3)
    vm.checkBookmarksForUpdates()
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.bookmarks.single().newUpdatesCount)

    assertEquals(DownloadOrigin.BOOKS, vm.buildBookDownloadOptions(audiobook).origin)
    assertEquals(DownloadOrigin.BOOKS, vm.buildAudioChapterDownloadOptions(audiobook.title, ch1).origin)
  }
}

private class FakeBooksRepo(
  private val collection: BookSearchCollection,
  var chaptersToReturn: List<MangaChapter>,
  var audiobookChaptersToReturn: List<AudiobookChapter> = emptyList(),
) : VideoRepository {
  var lastCategory: BookCategory? = null
  var lastSource: BookSource? = null

  override fun download(options: DownloadRequestOptions, processId: String): Flow<DownloadEvent> =
    emptyFlow()

  override fun cancel(processId: String) = Unit

  override suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus =
    EngineUpdateStatus.DONE

  override suspend fun searchBooksAndManga(
    query: String,
    category: BookCategory,
    source: BookSource,
  ): BookSearchCollection {
    lastCategory = category
    lastSource = source
    return collection
  }

  override suspend fun fetchMangaChapters(mangaId: String): List<MangaChapter> = chaptersToReturn

  override suspend fun fetchAudiobookChapters(book: BookSearchResult): List<AudiobookChapter> =
    audiobookChaptersToReturn
}

private class FakeBooksSettingsStore : SettingsStore {
  private var quality = VideoQuality.P720
  private var audioFormat = AudioFormat.M4A
  private var bitrate = AudioBitrate.AUTO
  private var subtitles = false
  private var autoShared = false
  private var channel = EngineUpdateChannel.STABLE
  private var lastCheck = 0L
  private var bookCategory = BookCategory.ALL
  private var bookFormat = BookFormat.PDF
  private var bookSource = BookSource.AUTO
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
  override fun getBookCategory(): BookCategory = bookCategory
  override fun setBookCategory(category: BookCategory) { this.bookCategory = category }
  override fun getBookFormat(): BookFormat = bookFormat
  override fun setBookFormat(format: BookFormat) { this.bookFormat = format }
  override fun getBookSource(): BookSource = bookSource
  override fun setBookSource(source: BookSource) { this.bookSource = source }
  override fun getMediaBookmarks(): List<MediaBookmark> = bookmarks
  override fun setMediaBookmarks(bookmarks: List<MediaBookmark>) { this.bookmarks = bookmarks }
}

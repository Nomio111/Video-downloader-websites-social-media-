package com.example.videodownloader.ui.browser

import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.data.BrowserHistoryCodec
import com.example.videodownloader.data.BrowserHistoryItem
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.MediaProbeClient
import com.example.videodownloader.data.ProbeOutcome
import com.example.videodownloader.data.QuickSiteCodec
import com.example.videodownloader.data.QuickSiteShortcut
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class BrowserViewModelTest {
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
  fun submitAddressOrSearchNavigatesAndFiltersAndPrunesChildHls() = runTest {
    val masterGate = CompletableDeferred<Unit>()
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome {
          return when {
            candidate.url.contains("blank") -> ProbeOutcome.Rejected("Blank 2KB stub")
            candidate.url.endsWith("720p.m3u8") ->
              ProbeOutcome.Verified(candidate.copy(durationSeconds = 120))
            candidate.url.endsWith("master.m3u8") -> {
              masterGate.await()
              ProbeOutcome.Verified(
                media = candidate.copy(height = 1080),
                suppressedChildUrls = setOf("https://cdn.example.com/video/720p.m3u8"),
              )
            }
            else -> ProbeOutcome.Verified(candidate)
          }
        }
      }
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe)
    assertTrue(vm.uiState.value.isOnStartPage)

    vm.onAddressInputChanged("example.com/watch")
    vm.submitAddressOrSearch()

    assertEquals("https://example.com/watch", vm.uiState.value.currentUrl)
    assertEquals("https://example.com/watch", vm.uiState.value.pendingNavigationUrl)
    vm.consumePendingNavigation()
    assertNull(vm.uiState.value.pendingNavigationUrl)

    vm.onPageStarted("https://example.com/watch")
    vm.onPageTitleChanged("Example Video Page")

    // Capture a blank stub, a child 720p playlist, and the master playlist.
    vm.onNetworkRequestCaptured("https://cdn.example.com/video/blank.m3u8", "GET", emptyMap())
    vm.onNetworkRequestCaptured("https://cdn.example.com/video/720p.m3u8", "GET", emptyMap())
    vm.onNetworkRequestCaptured(
      "https://cdn.example.com/video/master.m3u8",
      "GET",
      mapOf("Referer" to "https://example.com/watch"),
    )

    // Let blank.m3u8 and 720p.m3u8 finish before master.m3u8 resolves.
    testDispatcher.scheduler.runCurrent()
    assertEquals(listOf("https://cdn.example.com/video/720p.m3u8"), vm.uiState.value.detectedMedia.map { it.url })
    assertTrue(vm.uiState.value.isProbingMedia)

    // Once master.m3u8 resolves, 720p.m3u8 is pruned automatically and only master remains.
    masterGate.complete(Unit)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isProbingMedia)
    assertEquals(1, vm.uiState.value.detectedMedia.size)
    assertEquals("https://cdn.example.com/video/master.m3u8", vm.uiState.value.detectedMedia.first().url)
    assertEquals(DetectedMediaType.HLS, vm.uiState.value.detectedMedia.first().type)
    assertEquals("1080p", vm.uiState.value.detectedMedia.first().qualityLabel)
    assertEquals("Example Video Page", vm.uiState.value.detectedMedia.first().title)

    // Navigating to a new page clears detected media.
    vm.onPageStarted("https://example.com/other")
    assertTrue(vm.uiState.value.detectedMedia.isEmpty())
  }

  @Test
  fun domScannerParsesEscapedJavascriptOutputAndEnrichesExisting() = runTest {
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome =
          ProbeOutcome.Verified(candidate.copy(fileSizeBytes = 10_000_000L))
      }
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe)
    vm.onPageStarted("https://news.example.org/story")
    vm.onPageTitleChanged("News Clip")

    val jsRaw =
      """"[{\"url\":\"https:\\/\\/video.example.org\\/clip.mp4\",\"mime\":\"video\\/mp4\",\"width\":1280,\"height\":720,\"duration\":45}]""""

    vm.onDomScanResult(
      rawJsResult = jsRaw,
      pageUrl = "https://news.example.org/story",
      pageTitle = "News Clip",
      userAgent = "MobileUA",
    )
    advanceUntilIdle()

    assertEquals(1, vm.uiState.value.detectedMedia.size)
    val item = vm.uiState.value.detectedMedia.first()
    assertEquals("https://video.example.org/clip.mp4", item.url)
    assertEquals("720p", item.qualityLabel)
    assertEquals(45, item.durationSeconds)
    assertEquals(10_000_000L, item.fileSizeBytes)
    assertEquals("MobileUA", item.userAgent)
  }

  @Test
  fun navigationIgnoresLateProbeResultsFromPreviousPage() = runTest {
    val gate = CompletableDeferred<Unit>()
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome {
          gate.await()
          return ProbeOutcome.Verified(candidate)
        }
      }
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe)
    vm.onPageStarted("https://site.com/page1")
    vm.onNetworkRequestCaptured("https://cdn.site.com/old.mp4", "GET", emptyMap())
    testDispatcher.scheduler.runCurrent()

    vm.onPageStarted("https://site.com/page2")
    gate.complete(Unit)
    advanceUntilIdle()

    assertTrue(vm.uiState.value.detectedMedia.isEmpty())
  }

  @Test
  fun popupBlockingAndDesktopToggleWork() {
    val vm = BrowserViewModel()
    assertFalse(vm.uiState.value.isDesktopMode)
    vm.toggleDesktopMode()
    assertTrue(vm.uiState.value.isDesktopMode)

    vm.onPopupBlocked("https://player.example.org/popup")
    assertEquals("https://player.example.org/popup", vm.uiState.value.blockedPopupUrl)

    vm.openBlockedPopup()
    assertNull(vm.uiState.value.blockedPopupUrl)
    assertEquals("https://player.example.org/popup", vm.uiState.value.currentUrl)
  }

  @Test
  fun quickSitesIncludesYandexAndPersistsCustomSites() {
    val store = FakeBrowserSettingsStore()
    val vm1 = BrowserViewModel(settingsStore = store)

    assertTrue(vm1.uiState.value.quickSites.any { it.name == "Yandex" && it.url == "https://ya.ru" })
    assertFalse(vm1.addCustomSite("Bad", "not a url"))

    assertTrue(vm1.addCustomSite("", "rutracker.org/forum"))
    assertTrue(vm1.addCustomSite("My Cinema", "https://cinema.example.com"))

    val customItems = vm1.uiState.value.quickSites.filter { it.isCustom }
    assertEquals(2, customItems.size)
    assertEquals("My Cinema", customItems[0].name)
    assertEquals("https://cinema.example.com", customItems[0].url)
    assertEquals("rutracker.org", customItems[1].name)
    assertEquals("https://rutracker.org/forum", customItems[1].url)

    // Reopening ViewModel restores saved custom sites from SettingsStore.
    val vm2 = BrowserViewModel(settingsStore = store)
    assertEquals(customItems, vm2.uiState.value.quickSites.filter { it.isCustom })

    vm2.removeCustomSite("https://cinema.example.com")
    assertEquals(1, vm2.uiState.value.quickSites.count { it.isCustom })
    assertEquals("https://rutracker.org/forum", vm2.uiState.value.quickSites.first { it.isCustom }.url)
  }

  @Test
  fun quickSiteCodecRoundTripsAndSanitizesFields() {
    val encoded =
      QuickSiteCodec.encode(
        listOf(
          QuickSiteShortcut("Site\tName\n1", "https://example.com/v", "example.com", isCustom = true),
        ),
      )
    val decoded = QuickSiteCodec.decode("$encoded\nbadline\n\n")
    assertEquals(1, decoded.size)
    assertEquals("Site Name 1", decoded.first().name)
    assertEquals("https://example.com/v", decoded.first().url)
    assertTrue(decoded.first().isCustom)
  }

  @Test
  fun classifiesShortAdIntoSuspectedAdsWhileKeepingMainVideoInDetectedMedia() = runTest {
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome {
          return if (candidate.url.contains("preroll")) {
            ProbeOutcome.Verified(candidate.copy(durationSeconds = 15, fileSizeBytes = 1_100_000L))
          } else {
            ProbeOutcome.Verified(candidate.copy(durationSeconds = 1800, fileSizeBytes = 90_000_000L))
          }
        }
      }
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe)
    vm.onPageStarted("https://movies.example.com/watch/42")
    vm.onNetworkRequestCaptured("https://cdn.ads.example.net/preroll.mp4", "GET", emptyMap())
    vm.onNetworkRequestCaptured("https://cdn.movies.example.com/film.mp4", "GET", emptyMap())
    advanceUntilIdle()

    assertEquals(1, vm.uiState.value.detectedMedia.size)
    assertEquals("https://cdn.movies.example.com/film.mp4", vm.uiState.value.detectedMedia.single().url)
    assertEquals(1, vm.uiState.value.suspectedAds.size)
    assertEquals("https://cdn.ads.example.net/preroll.mp4", vm.uiState.value.suspectedAds.single().media.url)
    assertTrue(vm.uiState.value.suspectedAds.single().reasons.isNotEmpty())
  }

  @Test
  fun browserHistoryCodecRoundTripsSanitizesAndCapsAtMaxItems() {
    val entries =
      (1..(BrowserHistoryCodec.MAX_ITEMS + 10)).map { idx ->
        BrowserHistoryItem(
          url = "https://site$idx.example.com/watch",
          title = "Video\tTitle\n$idx",
          visitedAtMs = 1_000L + idx,
        )
      }
    val encoded = BrowserHistoryCodec.encode(entries)
    val decoded = BrowserHistoryCodec.decode("$encoded\ninvalid_line\n\nbad_ts\tTitle\thttps://ok.com")

    assertEquals(BrowserHistoryCodec.MAX_ITEMS, decoded.size)
    assertEquals("Video Title 1", decoded.first().title)
    assertEquals("https://site1.example.com/watch", decoded.first().url)
    assertEquals(1_001L, decoded.first().visitedAtMs)
  }

  @Test
  fun historyRecordsDeduplicatesUpdatesTitlePersistsAndClears() {
    val store = FakeBrowserSettingsStore()
    val vm1 = BrowserViewModel(settingsStore = store)

    vm1.onPageStarted("https://rutube.ru/video/1/")
    vm1.onPageFinished("https://rutube.ru/video/1/", canGoBack = false, canGoForward = false)
    vm1.onPageTitleChanged("First Video - Rutube")

    vm1.onPageStarted("https://ya.ru/video")
    vm1.onPageFinished("https://ya.ru/video", canGoBack = true, canGoForward = false)
    vm1.onPageTitleChanged("Yandex Video")

    // Revisiting an older URL moves it to the top and keeps a single entry.
    vm1.onPageStarted("https://rutube.ru/video/1/")
    vm1.onPageFinished("https://rutube.ru/video/1/", canGoBack = true, canGoForward = false)

    val history = vm1.uiState.value.historyItems
    assertEquals(2, history.size)
    assertEquals("https://rutube.ru/video/1/", history[0].url)
    assertEquals("Yandex Video", history[1].title)

    // Reopening ViewModel restores saved history.
    val vm2 = BrowserViewModel(settingsStore = store)
    assertEquals(history, vm2.uiState.value.historyItems)

    vm2.removeHistoryItem("https://ya.ru/video")
    assertEquals(1, vm2.uiState.value.historyItems.size)
    assertEquals("https://rutube.ru/video/1/", vm2.uiState.value.historyItems.single().url)

    vm2.clearHistory()
    assertTrue(vm2.uiState.value.historyItems.isEmpty())
    assertTrue(store.getBrowserHistory().isEmpty())
  }

  @Test
  fun adBlockerCountsBlockedRequestsTogglesAndResetsOnNewPage() {
    val store = FakeBrowserSettingsStore()
    val vm1 = BrowserViewModel(settingsStore = store)
    assertTrue(vm1.uiState.value.isAdBlockEnabled)

    vm1.onPageStarted("https://vkvideo.ru/video1")
    assertTrue(vm1.shouldBlockSubresource("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
    assertTrue(vm1.shouldBlockNavigation("https://popads.net/click"))
    assertFalse(vm1.shouldBlockSubresource("https://cdn.vkvideo.ru/stream/video.mp4"))
    assertEquals(2, vm1.uiState.value.blockedAdsCount)

    // Navigating to a new page resets the per-page blocked counter.
    vm1.onPageStarted("https://vkvideo.ru/video2")
    assertEquals(0, vm1.uiState.value.blockedAdsCount)

    // Disabling ad block stops blocking and persists preference.
    vm1.shouldBlockSubresource("https://an.yandex.ru/system/context.js")
    assertEquals(1, vm1.uiState.value.blockedAdsCount)
    vm1.toggleAdBlock()
    assertFalse(vm1.uiState.value.isAdBlockEnabled)
    assertEquals(0, vm1.uiState.value.blockedAdsCount)
    assertFalse(vm1.shouldBlockSubresource("https://an.yandex.ru/system/context.js"))
    assertFalse(vm1.shouldBlockNavigation("https://popads.net/click"))

    val vm2 = BrowserViewModel(settingsStore = store)
    assertFalse(vm2.uiState.value.isAdBlockEnabled)
  }

  @Test
  fun domScanExtractsDeduplicatesEmbedPlayersAndClearsOnNavigation() {
    val vm = BrowserViewModel()
    vm.onPageStarted("https://blog.example.com/post/42")

    val rawJson =
      """"[{\"kind\":\"iframe\",\"url\":\"https://rutube.ru/play/embed/999\",\"width\":640,\"height\":360},{\"kind\":\"iframe\",\"url\":\"https://vkvideo.ru/video_ext.php?oid=-1&id=2\",\"width\":853,\"height\":480}]""""
    vm.onDomScanResult(
      rawJsResult = rawJson,
      pageUrl = "https://blog.example.com/post/42",
      pageTitle = "Blog Post",
      userAgent = null,
    )
    // Repeating scan should deduplicate existing iframe embeds.
    vm.onDomScanResult(
      rawJsResult = rawJson,
      pageUrl = "https://blog.example.com/post/42",
      pageTitle = "Blog Post",
      userAgent = null,
    )

    val embeds = vm.uiState.value.detectedEmbeds
    assertEquals(2, embeds.size)
    assertEquals("rutube.ru", embeds[0].hostLabel)
    assertEquals("640x360", embeds[0].dimensionsLabel)
    assertEquals("vkvideo.ru", embeds[1].hostLabel)

    vm.onPageStarted("https://blog.example.com/post/43")
    assertTrue(vm.uiState.value.detectedEmbeds.isEmpty())
  }

  @Test
  fun onDownloadTriggeredCapturesDocumentsBlocksAdRedirectsAndRejectsUnknownFiles() {
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(settingsStore = store)
    vm.onPageStarted("https://books.example.com/catalog")

    val docOutcome =
      vm.onDownloadTriggered(
        url = "https://books.example.com/download?id=7",
        userAgent = "BrowserUA/1.0",
        contentDisposition = "attachment; filename=\"Selected_Book.fb2\"",
        mimeType = "application/x-fictionbook+xml",
        contentLengthBytes = 250_000L,
      )
    assertTrue(docOutcome is DownloadTriggerOutcome.Captured)
    val captured = (docOutcome as DownloadTriggerOutcome.Captured).media
    assertEquals("Selected_Book.fb2", captured.fileName)
    assertEquals("fb2", captured.extensionHint)
    assertEquals(1, vm.uiState.value.detectedMedia.size)

    val blockedOutcome =
      vm.onDownloadTriggered(
        url = "https://popads.net/click?dl=1",
        userAgent = null,
        contentDisposition = null,
        mimeType = "application/pdf",
        contentLengthBytes = 1000L,
      )
    assertEquals(DownloadTriggerOutcome.BlockedAd, blockedOutcome)

    val unsupportedOutcome =
      vm.onDownloadTriggered(
        url = "https://books.example.com/readme.html",
        userAgent = null,
        contentDisposition = null,
        mimeType = "text/html",
        contentLengthBytes = 2000L,
      )
    assertEquals(DownloadTriggerOutcome.Unsupported, unsupportedOutcome)
  }

  @Test
  fun captureFilterBlocksUnwantedProbesAndReplaysDeferredVideoStreamsOnSwitch() = runTest {
    val probedUrls = mutableListOf<String>()
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome {
          probedUrls += candidate.url
          return ProbeOutcome.Verified(candidate.copy(fileSizeBytes = 12_000_000L, durationSeconds = 180))
        }
      }
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe, settingsStore = store)
    assertEquals(BrowserCaptureFilter.ALL, vm.uiState.value.captureFilter)

    // AUDIO / BOOKS filter applies for the session without locking future cold launches out of video capture.
    vm.setCaptureFilter(BrowserCaptureFilter.AUDIO)
    assertEquals(BrowserCaptureFilter.ALL, store.getBrowserCaptureFilter())
    assertEquals(BrowserCaptureFilter.AUDIO, vm.uiState.value.captureFilter)

    vm.onPageStarted("https://audiobooks.example.com/book")
    vm.onNetworkRequestCaptured("https://cdn.example.com/trailer.mp4", "GET", emptyMap())
    vm.onNetworkRequestCaptured("https://cdn.example.com/chapter1.mp3", "GET", emptyMap())

    val domJs =
      """[{"kind":"iframe","url":"https://player.example.com/e/1","width":640,"height":360},{"kind":"media","url":"https://cdn.example.com/teaser.m3u8","mime":"application/vnd.apple.mpegurl"},{"kind":"media","url":"https://cdn.example.com/book.epub","mime":"application/epub+zip"},{"kind":"media","url":"https://cdn.example.com/chapter2.m4b","mime":"audio/mp4"}]"""
    vm.onDomScanResult(
      rawJsResult = domJs,
      pageUrl = "https://audiobooks.example.com/book",
      pageTitle = "Audio Novel",
      userAgent = "UA",
    )
    advanceUntilIdle()

    assertEquals(
      listOf("https://cdn.example.com/chapter1.mp3", "https://cdn.example.com/chapter2.m4b"),
      probedUrls,
    )
    assertEquals(
      setOf("https://cdn.example.com/chapter1.mp3", "https://cdn.example.com/chapter2.m4b"),
      vm.uiState.value.detectedMedia.map { it.url }.toSet(),
    )
    assertTrue(vm.uiState.value.detectedEmbeds.isEmpty())

    val filteredDocOutcome =
      vm.onDownloadTriggered(
        url = "https://books.example.com/novel.epub",
        userAgent = null,
        contentDisposition = null,
        mimeType = "application/epub+zip",
        contentLengthBytes = 350_000L,
      )
    assertEquals(
      DownloadTriggerOutcome.FilteredOut(DetectedMediaType.DOCUMENT, BrowserCaptureFilter.AUDIO),
      filteredDocOutcome,
    )

    // Switching to VIDEO replays the deferred network video stream without requiring page reload.
    vm.setCaptureFilter(BrowserCaptureFilter.VIDEO)
    advanceUntilIdle()
    assertEquals(BrowserCaptureFilter.VIDEO, store.getBrowserCaptureFilter())
    assertEquals(listOf("https://cdn.example.com/trailer.mp4"), vm.uiState.value.detectedMedia.map { it.url })
    assertEquals(1, vm.uiState.value.detectedEmbeds.size)

    // A restarted ViewModel with stored AUDIO/BOOKS recovers cleanly to ALL; stored VIDEO stays VIDEO.
    store.setBrowserCaptureFilter(BrowserCaptureFilter.BOOKS)
    val restartedVm = BrowserViewModel(mediaProbeClient = fakeProbe, settingsStore = store)
    assertEquals(BrowserCaptureFilter.ALL, restartedVm.uiState.value.captureFilter)
  }

  @Test
  fun switchingCaptureFilterUpdatesVisibleMediaAndEmbedsWithoutLosingCapturedItems() = runTest {
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome =
          ProbeOutcome.Verified(candidate.copy(fileSizeBytes = 12_000_000L, durationSeconds = 600))
      }
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe)
    vm.onPageStarted("https://mixed.example.com/page")

    vm.onNetworkRequestCaptured("https://cdn.example.com/movie.m3u8", "GET", emptyMap())
    vm.onNetworkRequestCaptured("https://cdn.example.com/track.mp3", "GET", emptyMap())
    val domJs =
      """[{"kind":"iframe","url":"https://player.example.com/v/99","width":800,"height":450},{"kind":"media","url":"https://cdn.example.com/manual.pdf","mime":"application/pdf"}]"""
    vm.onDomScanResult(
      rawJsResult = domJs,
      pageUrl = "https://mixed.example.com/page",
      pageTitle = "Mixed Page",
      userAgent = null,
    )
    advanceUntilIdle()

    assertEquals(3, vm.uiState.value.detectedMedia.size)
    assertEquals(1, vm.uiState.value.detectedEmbeds.size)

    vm.setCaptureFilter(BrowserCaptureFilter.BOOKS)
    assertEquals(listOf("https://cdn.example.com/manual.pdf"), vm.uiState.value.detectedMedia.map { it.url })
    assertTrue(vm.uiState.value.detectedEmbeds.isEmpty())

    vm.setCaptureFilter(BrowserCaptureFilter.AUDIO)
    assertEquals(listOf("https://cdn.example.com/track.mp3"), vm.uiState.value.detectedMedia.map { it.url })
    assertTrue(vm.uiState.value.detectedEmbeds.isEmpty())

    vm.setCaptureFilter(BrowserCaptureFilter.VIDEO)
    assertEquals(listOf("https://cdn.example.com/movie.m3u8"), vm.uiState.value.detectedMedia.map { it.url })
    assertEquals(1, vm.uiState.value.detectedEmbeds.size)

    vm.setCaptureFilter(BrowserCaptureFilter.ALL)
    assertEquals(3, vm.uiState.value.detectedMedia.size)
    assertEquals(1, vm.uiState.value.detectedEmbeds.size)
  }

  @Test
  fun gifsCaptureFilterIsolatesAndReplaysDeferredGifStreamsWithoutPersistingOverRestart() = runTest {
    val fakeProbe =
      object : MediaProbeClient {
        override suspend fun probe(candidate: DetectedMedia): ProbeOutcome {
          val size = if (candidate.type == DetectedMediaType.GIF) 250_000L else 12_000_000L
          return ProbeOutcome.Verified(candidate.copy(fileSizeBytes = size, width = 480, height = 360))
        }
      }
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(mediaProbeClient = fakeProbe, settingsStore = store)

    vm.setCaptureFilter(BrowserCaptureFilter.VIDEO)
    vm.onPageStarted("https://gifs.example.com/feed")
    vm.onNetworkRequestCaptured("https://cdn.example.com/cat.gif", "GET", emptyMap())
    vm.onNetworkRequestCaptured("https://cdn.example.com/clip.mp4", "GET", emptyMap())
    advanceUntilIdle()

    assertEquals(listOf("https://cdn.example.com/clip.mp4"), vm.uiState.value.detectedMedia.map { it.url })

    vm.setCaptureFilter(BrowserCaptureFilter.GIFS)
    advanceUntilIdle()
    assertEquals(listOf("https://cdn.example.com/cat.gif"), vm.uiState.value.detectedMedia.map { it.url })
    assertEquals(BrowserCaptureFilter.ALL, store.getBrowserCaptureFilter())
  }

  @Test
  fun removeCustomAndBuiltInSitesPersistsAndCanBeRestored() = runTest {
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(settingsStore = store)

    assertTrue(vm.addCustomSite("My Media", "https://custom.example.org"))
    assertTrue(vm.uiState.value.quickSites.any { it.url == "https://custom.example.org" })
    assertTrue(vm.uiState.value.quickSites.any { it.url == "https://vimeo.com" })

    vm.removeCustomSite("https://custom.example.org")
    vm.removeCustomSite("https://vimeo.com")

    assertFalse(vm.uiState.value.quickSites.any { it.url == "https://custom.example.org" })
    assertFalse(vm.uiState.value.quickSites.any { it.url == "https://vimeo.com" })

    // Re-creating ViewModel preserves removed state.
    val reloaded = BrowserViewModel(settingsStore = store)
    assertFalse(reloaded.uiState.value.quickSites.any { it.url == "https://custom.example.org" })
    assertFalse(reloaded.uiState.value.quickSites.any { it.url == "https://vimeo.com" })

    // Re-adding a hidden built-in site unhides it without duplicating; restore restores all.
    assertTrue(reloaded.addCustomSite("Vimeo", "https://vimeo.com"))
    assertEquals(1, reloaded.uiState.value.quickSites.count { it.url == "https://vimeo.com" })

    reloaded.removeCustomSite("https://vimeo.com")
    reloaded.restoreDefaultQuickSites()
    assertTrue(reloaded.uiState.value.quickSites.any { it.url == "https://vimeo.com" })
  }

  @Test
  fun toggleDarkModePersistsAcrossViewModelReload() = runTest {
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(settingsStore = store)
    assertFalse(vm.uiState.value.isDarkModeEnabled)

    vm.toggleDarkMode()
    assertTrue(vm.uiState.value.isDarkModeEnabled)
    assertTrue(store.isBrowserDarkModeEnabled())

    val reloaded = BrowserViewModel(settingsStore = store)
    assertTrue(reloaded.uiState.value.isDarkModeEnabled)

    reloaded.toggleDarkMode()
    assertFalse(reloaded.uiState.value.isDarkModeEnabled)
    assertFalse(store.isBrowserDarkModeEnabled())
  }

  @Test
  fun temporaryTabsCreateSwitchAndCloseWhilePreservingUrlAndTitle() = runTest {
    val vm = BrowserViewModel()
    assertEquals(1, vm.uiState.value.openTabs.size)

    vm.openUrl("https://rutube.ru/video/movie-1")
    vm.onPageTitleChanged("Cool Movie")
    val firstTabId = vm.uiState.value.activeTabId

    vm.newTab()
    assertEquals(2, vm.uiState.value.openTabs.size)
    assertTrue(vm.uiState.value.isOnStartPage)
    val secondTabId = vm.uiState.value.activeTabId

    vm.openUrl("https://vimeo.com/999")
    vm.onPageTitleChanged("Second Clip")

    vm.switchToTab(firstTabId)
    assertEquals("https://rutube.ru/video/movie-1", vm.uiState.value.currentUrl)
    assertEquals("Cool Movie", vm.uiState.value.pageTitle)

    vm.closeTab(firstTabId)
    assertEquals(1, vm.uiState.value.openTabs.size)
    assertEquals(secondTabId, vm.uiState.value.activeTabId)
    assertEquals("https://vimeo.com/999", vm.uiState.value.currentUrl)

    // Closing the last remaining tab resets it to the start page instead of emptying tabs.
    vm.closeTab(secondTabId)
    assertEquals(1, vm.uiState.value.openTabs.size)
    assertTrue(vm.uiState.value.isOnStartPage)
  }

  @Test
  fun updateQuickSiteEditsCustomAndBuiltInSitesWithoutDuplicates() = runTest {
    val store = FakeBrowserSettingsStore()
    val vm = BrowserViewModel(settingsStore = store)

    assertTrue(vm.addCustomSite("My Media", "https://custom.example.org"))
    assertTrue(vm.addCustomSite("Second Site", "https://second.example.org"))

    // Reject blank or invalid URL input.
    assertFalse(vm.updateQuickSite("https://custom.example.org", "Bad", "   "))
    assertFalse(vm.updateQuickSite("https://custom.example.org", "Bad", "not a valid url"))

    // Edit custom site in-place (name + URL).
    assertTrue(vm.updateQuickSite("https://custom.example.org", "Updated Media", "updated.example.org/watch"))
    assertFalse(vm.uiState.value.quickSites.any { it.url == "https://custom.example.org" })
    val editedCustom = vm.uiState.value.quickSites.firstOrNull { it.url == "https://updated.example.org/watch" }
    assertEquals("Updated Media", editedCustom?.name)

    // Edit built-in site: hides original built-in shortcut and adds edited custom shortcut without duplicates.
    assertTrue(vm.uiState.value.quickSites.any { it.url == "https://vimeo.com" })
    assertTrue(vm.updateQuickSite("https://vimeo.com", "Vimeo Staff", "https://vimeo.com/channels/staffpicks"))
    assertFalse(vm.uiState.value.quickSites.any { it.url == "https://vimeo.com" })
    assertEquals(
      1,
      vm.uiState.value.quickSites.count { it.url == "https://vimeo.com/channels/staffpicks" && it.name == "Vimeo Staff" },
    )

    // Reloading ViewModel preserves both edits.
    val reloaded = BrowserViewModel(settingsStore = store)
    assertTrue(reloaded.uiState.value.quickSites.any { it.url == "https://updated.example.org/watch" && it.name == "Updated Media" })
    assertTrue(reloaded.uiState.value.quickSites.any { it.url == "https://vimeo.com/channels/staffpicks" && it.name == "Vimeo Staff" })
    assertFalse(reloaded.uiState.value.quickSites.any { it.url == "https://vimeo.com" })
  }
}

private class FakeBrowserSettingsStore : SettingsStore {
  private var customSites: List<QuickSiteShortcut> = emptyList()
  private var hiddenQuickSiteUrls: Set<String> = emptySet()
  private var browserHistory: List<BrowserHistoryItem> = emptyList()
  private var darkModeEnabled: Boolean = false
  private var adBlockEnabled: Boolean = true
  private var captureFilter: BrowserCaptureFilter = BrowserCaptureFilter.ALL

  override fun getSelectedQuality(): VideoQuality = VideoQuality.P720
  override fun setSelectedQuality(quality: VideoQuality) = Unit
  override fun getAudioFormat(): AudioFormat = AudioFormat.M4A
  override fun setAudioFormat(format: AudioFormat) = Unit
  override fun getIncludeSubtitles(): Boolean = false
  override fun setIncludeSubtitles(enabled: Boolean) = Unit
  override fun getAutoDownloadShared(): Boolean = false
  override fun setAutoDownloadShared(enabled: Boolean) = Unit
  override fun getUpdateChannel(): EngineUpdateChannel = EngineUpdateChannel.STABLE
  override fun setUpdateChannel(channel: EngineUpdateChannel) = Unit
  override fun getLastAutoUpdateCheckMs(): Long = 0L
  override fun setLastAutoUpdateCheckMs(timestampMs: Long) = Unit
  override fun getCustomSites(): List<QuickSiteShortcut> = customSites
  override fun setCustomSites(sites: List<QuickSiteShortcut>) { customSites = sites }
  override fun getHiddenQuickSiteUrls(): Set<String> = hiddenQuickSiteUrls
  override fun setHiddenQuickSiteUrls(urls: Set<String>) { hiddenQuickSiteUrls = urls }
  override fun getBrowserHistory(): List<BrowserHistoryItem> = browserHistory
  override fun setBrowserHistory(history: List<BrowserHistoryItem>) { browserHistory = history }
  override fun isBrowserDarkModeEnabled(): Boolean = darkModeEnabled
  override fun setBrowserDarkModeEnabled(enabled: Boolean) { darkModeEnabled = enabled }
  override fun isBrowserAdBlockEnabled(): Boolean = adBlockEnabled
  override fun setBrowserAdBlockEnabled(enabled: Boolean) { adBlockEnabled = enabled }
  override fun getBrowserCaptureFilter(): BrowserCaptureFilter = captureFilter
  override fun setBrowserCaptureFilter(filter: BrowserCaptureFilter) { captureFilter = filter }
}

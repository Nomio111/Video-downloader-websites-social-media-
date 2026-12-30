package com.example.videodownloader.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.videodownloader.data.AdClassifier
import com.example.videodownloader.data.BrowserAdBlocker
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.data.BrowserHistoryCodec
import com.example.videodownloader.data.BrowserHistoryItem
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import com.example.videodownloader.data.HttpMediaProbeClient
import com.example.videodownloader.data.MediaProbeClient
import com.example.videodownloader.data.MediaSniffer
import com.example.videodownloader.data.ProbeOutcome
import com.example.videodownloader.data.QuickSiteShortcut
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.SuspectedAdMedia
import com.example.videodownloader.data.UrlParser
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class DetectedEmbedFrame(
  val url: String,
  val hostLabel: String,
  val dimensionsLabel: String? = null,
)

data class BrowserTabEntry(
  val id: String,
  val url: String? = null,
  val title: String? = null,
  val isIncognito: Boolean = false,
)

sealed interface DownloadTriggerOutcome {
  data class Captured(val media: DetectedMedia) : DownloadTriggerOutcome

  data class FilteredOut(
    val type: DetectedMediaType,
    val activeFilter: BrowserCaptureFilter,
  ) : DownloadTriggerOutcome

  data object BlockedAd : DownloadTriggerOutcome

  data object Unsupported : DownloadTriggerOutcome
}

data class BrowserUiState(
  val addressBarInput: String = "",
  val currentUrl: String? = null,
  val pageTitle: String? = null,
  val isLoading: Boolean = false,
  val loadProgress: Int = 0,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isDesktopMode: Boolean = false,
  val isDarkModeEnabled: Boolean = false,
  val isAdBlockEnabled: Boolean = true,
  val blockedAdsCount: Int = 0,
  val customBlockedDomains: List<String> = emptyList(),
  val captureFilter: BrowserCaptureFilter = BrowserCaptureFilter.ALL,
  val isProbingMedia: Boolean = false,
  val allCapturedMedia: List<DetectedMedia> = emptyList(),
  val allDetectedEmbeds: List<DetectedEmbedFrame> = emptyList(),
  val detectedMedia: List<DetectedMedia> = emptyList(),
  val suspectedAds: List<SuspectedAdMedia> = emptyList(),
  val detectedEmbeds: List<DetectedEmbedFrame> = emptyList(),
  val quickSites: List<QuickSiteShortcut> = emptyList(),
  val historyItems: List<BrowserHistoryItem> = emptyList(),
  val openTabs: List<BrowserTabEntry> = listOf(BrowserTabEntry(id = "tab-1")),
  val activeTabId: String = "tab-1",
  val pendingNavigationUrl: String? = null,
  val pendingNavigationReferer: String? = null,
  val blockedPopupUrl: String? = null,
  val spaScanNonce: Long = 0L,
) {
  val isOnStartPage: Boolean
    get() = currentUrl == null && pendingNavigationUrl == null

  val isIncognito: Boolean
    get() = openTabs.firstOrNull { it.id == activeTabId }?.isIncognito == true
}

class BrowserViewModel(
  private val mediaProbeClient: MediaProbeClient = HttpMediaProbeClient(),
  private val settingsStore: SettingsStore? = null,
) : ViewModel() {
  private val builtInQuickSites: List<QuickSiteShortcut> =
    listOf(
      QuickSiteShortcut("DuckDuckGo", "https://duckduckgo.com", "Search any website"),
      QuickSiteShortcut("Yandex", "https://ya.ru", "Search & video"),
      QuickSiteShortcut("Vimeo", "https://vimeo.com", "Creative & HD videos"),
      QuickSiteShortcut("Dailymotion", "https://www.dailymotion.com", "News, sports & clips"),
      QuickSiteShortcut("Rutube", "https://rutube.ru", "Russian video platform"),
      QuickSiteShortcut("VK Video", "https://vkvideo.ru", "VK videos & streams"),
      QuickSiteShortcut("OK.ru", "https://ok.ru/video", "Odnoklassniki video"),
      QuickSiteShortcut("Dzen", "https://dzen.ru/video", "Dzen channels & shows"),
      QuickSiteShortcut("AniLibria", "https://anilibria.top", "Anime in Russian"),
      QuickSiteShortcut("Archive.org", "https://archive.org/details/movies", "Open public films"),
      QuickSiteShortcut("Public Domain Torrents", "https://www.publicdomaintorrents.info", "Public domain movies (.torrent)"),
      QuickSiteShortcut("Blender Open Movies", "https://studio.blender.org/films", "Open CC animated films"),
      QuickSiteShortcut("Twitch", "https://m.twitch.tv", "Streams & VODs"),
      QuickSiteShortcut("TikTok", "https://www.tiktok.com", "Short clips"),
      QuickSiteShortcut("Instagram", "https://www.instagram.com", "Reels & posts"),
      QuickSiteShortcut("YouTube", "https://m.youtube.com", "Mobile web player"),
    )

  private val customSites =
    (settingsStore?.getCustomSites().orEmpty()).map { it.copy(isCustom = true) }.toMutableList()

  private val hiddenQuickSiteUrls =
    settingsStore?.getHiddenQuickSiteUrls().orEmpty().mapTo(mutableSetOf()) { it.lowercase() }

  private val customBlockedDomainsSet =
    settingsStore?.getBrowserBlockedDomains().orEmpty()
      .mapNotNull { BrowserAdBlocker.extractNormalizedDomain(it) }
      .toCollection(LinkedHashSet())
      .also { BrowserAdBlocker.customBlockedDomains = it.toSet() }

  private val _uiState =
    MutableStateFlow(
      BrowserUiState(
        isDesktopMode = settingsStore?.getBrowserUserAgentProfile()?.isDesktopProfile == true,
        isDarkModeEnabled = settingsStore?.isBrowserDarkModeEnabled() ?: false,
        isAdBlockEnabled = settingsStore?.isBrowserAdBlockEnabled() ?: true,
        customBlockedDomains = customBlockedDomainsSet.toList(),
        captureFilter = initialCaptureFilter(settingsStore),
        quickSites = buildQuickSitesList(),
        historyItems = settingsStore?.getBrowserHistory().orEmpty(),
      ),
    )
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private fun buildQuickSitesList(): List<QuickSiteShortcut> =
    customSites.toList() + builtInQuickSites.filterNot { it.url.lowercase() in hiddenQuickSiteUrls }

  private val probeLock = Any()
  private val probeSemaphore = Semaphore(4)
  private var navigationEpoch = 0L
  private val seenCandidateUrls = HashSet<String>()
  private val deferredNetworkCandidates = LinkedHashMap<String, DetectedMedia>()
  private val suppressedChildUrls = HashSet<String>()
  private var activeProbesCount = 0
  private var lastStartedTabId: String? = null
  private var lastStartedWasIncognito: Boolean = false

  private fun initialCaptureFilter(store: SettingsStore?): BrowserCaptureFilter =
    when (store?.getBrowserCaptureFilter()) {
      BrowserCaptureFilter.VIDEO -> BrowserCaptureFilter.VIDEO
      else -> BrowserCaptureFilter.ALL
    }

  fun addCustomSite(
    nameInput: String,
    urlInput: String,
  ): Boolean {
    val normalizedUrl = UrlParser.normalizeUserUrl(urlInput) ?: return false
    val host =
      runCatching { URI(normalizedUrl).host?.removePrefix("www.") }.getOrNull().orEmpty()
    val resolvedName = nameInput.trim().ifEmpty { host.ifEmpty { normalizedUrl } }
    val subtitle = host.ifEmpty { normalizedUrl }

    val newEntry =
      QuickSiteShortcut(
        name = resolvedName,
        url = normalizedUrl,
        subtitle = subtitle,
        isCustom = true,
      )

    customSites.removeAll { it.url.equals(normalizedUrl, ignoreCase = true) }
    if (builtInQuickSites.any { it.url.equals(normalizedUrl, ignoreCase = true) }) {
      // Unhide built-in site if previously removed, without creating a duplicate.
      if (hiddenQuickSiteUrls.remove(normalizedUrl.lowercase())) {
        settingsStore?.setHiddenQuickSiteUrls(hiddenQuickSiteUrls.toSet())
      }
      settingsStore?.setCustomSites(customSites.toList())
      _uiState.update { it.copy(quickSites = buildQuickSitesList()) }
      return true
    }

    customSites.add(0, newEntry)
    settingsStore?.setCustomSites(customSites.toList())
    _uiState.update { it.copy(quickSites = buildQuickSitesList()) }
    return true
  }

  fun updateQuickSite(
    originalUrl: String,
    nameInput: String,
    urlInput: String,
  ): Boolean {
    val normalizedUrl = UrlParser.normalizeUserUrl(urlInput) ?: return false
    val host =
      runCatching { URI(normalizedUrl).host?.removePrefix("www.") }.getOrNull().orEmpty()
    val resolvedName = nameInput.trim().ifEmpty { host.ifEmpty { normalizedUrl } }
    val subtitle = host.ifEmpty { normalizedUrl }
    val updated =
      QuickSiteShortcut(
        name = resolvedName,
        url = normalizedUrl,
        subtitle = subtitle,
        isCustom = true,
      )

    val existingCustomIdx = customSites.indexOfFirst { it.url.equals(originalUrl, ignoreCase = true) }
    if (existingCustomIdx >= 0) {
      // Remove any other custom entry with the same target URL so there are no duplicates.
      val duplicateOtherIdx =
        customSites.indexOfFirst { idxEntry ->
          !idxEntry.url.equals(originalUrl, ignoreCase = true) &&
            idxEntry.url.equals(normalizedUrl, ignoreCase = true)
        }
      customSites[existingCustomIdx] = updated
      if (duplicateOtherIdx >= 0) {
        customSites.removeAt(duplicateOtherIdx)
      }
      if (builtInQuickSites.any { it.url.equals(normalizedUrl, ignoreCase = true) }) {
        hiddenQuickSiteUrls.add(normalizedUrl.lowercase())
        settingsStore?.setHiddenQuickSiteUrls(hiddenQuickSiteUrls.toSet())
      }
    } else {
      // Editing a built-in site: hide original built-in entry and save edited custom shortcut.
      if (builtInQuickSites.any { it.url.equals(originalUrl, ignoreCase = true) }) {
        hiddenQuickSiteUrls.add(originalUrl.lowercase())
        settingsStore?.setHiddenQuickSiteUrls(hiddenQuickSiteUrls.toSet())
      }
      if (builtInQuickSites.any { it.url.equals(normalizedUrl, ignoreCase = true) }) {
        hiddenQuickSiteUrls.add(normalizedUrl.lowercase())
        settingsStore?.setHiddenQuickSiteUrls(hiddenQuickSiteUrls.toSet())
      }
      customSites.removeAll { it.url.equals(normalizedUrl, ignoreCase = true) }
      customSites.add(0, updated)
    }

    settingsStore?.setCustomSites(customSites.toList())
    _uiState.update { it.copy(quickSites = buildQuickSitesList()) }
    return true
  }

  fun removeCustomSite(url: String) {
    val removedCustom = customSites.removeAll { it.url.equals(url, ignoreCase = true) }
    val matchesBuiltIn = builtInQuickSites.any { it.url.equals(url, ignoreCase = true) }
    val hidBuiltIn = matchesBuiltIn && hiddenQuickSiteUrls.add(url.lowercase())
    if (!removedCustom && !hidBuiltIn) return
    if (removedCustom) {
      settingsStore?.setCustomSites(customSites.toList())
    }
    if (hidBuiltIn) {
      settingsStore?.setHiddenQuickSiteUrls(hiddenQuickSiteUrls.toSet())
    }
    _uiState.update { it.copy(quickSites = buildQuickSitesList()) }
  }

  fun restoreDefaultQuickSites() {
    if (hiddenQuickSiteUrls.isEmpty()) return
    hiddenQuickSiteUrls.clear()
    settingsStore?.setHiddenQuickSiteUrls(emptySet())
    _uiState.update { it.copy(quickSites = buildQuickSitesList()) }
  }

  fun onAddressInputChanged(input: String) {
    _uiState.update { it.copy(addressBarInput = input) }
  }

  fun submitAddressOrSearch() {
    val engine = settingsStore?.getBrowserSearchEngine() ?: com.example.videodownloader.data.BrowserSearchEngine.DUCKDUCKGO
    val resolved = UrlParser.resolveBrowserInput(_uiState.value.addressBarInput, engine) ?: return
    openUrl(resolved)
  }

  private var nextTabCounter = 2

  private fun syncActiveTab(
    current: BrowserUiState,
    url: String?,
    title: String? = current.pageTitle,
  ): List<BrowserTabEntry> {
    val existing = current.openTabs
    if (existing.isEmpty()) {
      return listOf(BrowserTabEntry(id = current.activeTabId, url = url, title = title))
    }
    var updated = false
    val mapped =
      existing.map { tab ->
        if (tab.id == current.activeTabId) {
          updated = true
          tab.copy(url = url, title = title)
        } else {
          tab
        }
      }
    return if (updated) {
      mapped
    } else {
      mapped + BrowserTabEntry(id = current.activeTabId, url = url, title = title)
    }
  }

  fun newTab() = createTab(isIncognito = false)

  fun newIncognitoTab() = createTab(isIncognito = true)

  private fun createTab(isIncognito: Boolean) {
    val newId = "tab-${nextTabCounter++}"
    resetProbeSession()
    _uiState.update { current ->
      val savedTabs = syncActiveTab(current, url = current.currentUrl, title = current.pageTitle)
      current.copy(
        addressBarInput = "",
        currentUrl = null,
        pageTitle = null,
        isLoading = false,
        loadProgress = 0,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = savedTabs + BrowserTabEntry(id = newId, isIncognito = isIncognito),
        activeTabId = newId,
        pendingNavigationUrl = null,
        pendingNavigationReferer = null,
        blockedPopupUrl = null,
      )
    }
  }

  fun openUrlInNewTab(url: String) {
    val normalized = UrlParser.normalizeUserUrl(url) ?: return
    val newId = "tab-${nextTabCounter++}"
    resetProbeSession()
    _uiState.update { current ->
      val savedTabs = syncActiveTab(current, url = current.currentUrl, title = current.pageTitle)
      current.copy(
        addressBarInput = normalized,
        currentUrl = normalized,
        pageTitle = null,
        isLoading = true,
        loadProgress = 5,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = savedTabs + BrowserTabEntry(id = newId, url = normalized, title = null),
        activeTabId = newId,
        pendingNavigationUrl = normalized,
        pendingNavigationReferer = null,
        blockedPopupUrl = null,
      )
    }
  }

  fun switchToTab(tabId: String) {
    val current = _uiState.value
    if (tabId == current.activeTabId) return
    val target = current.openTabs.firstOrNull { it.id == tabId } ?: return
    resetProbeSession()
    _uiState.update { state ->
      val savedTabs = syncActiveTab(state, url = state.currentUrl, title = state.pageTitle)
      val targetUrl = target.url
      state.copy(
        addressBarInput = targetUrl.orEmpty(),
        currentUrl = targetUrl,
        pageTitle = target.title,
        isLoading = targetUrl != null,
        loadProgress = if (targetUrl != null) 5 else 0,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = savedTabs,
        activeTabId = target.id,
        pendingNavigationUrl = targetUrl,
        pendingNavigationReferer = null,
        blockedPopupUrl = null,
      )
    }
  }

  /** Closes [tabId] and returns `true` when it was the last open incognito tab. */
  fun closeTab(tabId: String): Boolean {
    val current = _uiState.value
    val idx = current.openTabs.indexOfFirst { it.id == tabId }
    if (idx < 0) return false
    val closingTab = current.openTabs[idx]
    val hadOtherIncognito = current.openTabs.any { it.id != tabId && it.isIncognito }
    val closedLastIncognito = closingTab.isIncognito && !hadOtherIncognito

    if (current.openTabs.size <= 1) {
      resetProbeSession()
      _uiState.update { state ->
        state.copy(
          addressBarInput = "",
          currentUrl = null,
          pageTitle = null,
          isLoading = false,
          loadProgress = 0,
          blockedAdsCount = 0,
          isProbingMedia = false,
          allCapturedMedia = emptyList(),
          allDetectedEmbeds = emptyList(),
          detectedMedia = emptyList(),
          suspectedAds = emptyList(),
          detectedEmbeds = emptyList(),
          openTabs = listOf(BrowserTabEntry(id = state.activeTabId)),
          pendingNavigationUrl = null,
          pendingNavigationReferer = null,
          blockedPopupUrl = null,
        )
      }
      return closedLastIncognito
    }

    val remaining = current.openTabs.filterNot { it.id == tabId }
    if (tabId != current.activeTabId) {
      _uiState.update { it.copy(openTabs = remaining) }
      return closedLastIncognito
    }

    val fallback = remaining[idx.coerceAtMost(remaining.lastIndex)]
    resetProbeSession()
    _uiState.update { state ->
      val targetUrl = fallback.url
      state.copy(
        addressBarInput = targetUrl.orEmpty(),
        currentUrl = targetUrl,
        pageTitle = fallback.title,
        isLoading = targetUrl != null,
        loadProgress = if (targetUrl != null) 5 else 0,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = remaining,
        activeTabId = fallback.id,
        pendingNavigationUrl = targetUrl,
        pendingNavigationReferer = null,
        blockedPopupUrl = null,
      )
    }
    return closedLastIncognito
  }

  fun openUrl(url: String, refererUrl: String? = null) {
    val normalized = UrlParser.normalizeUserUrl(url) ?: return
    resetProbeSession()
    _uiState.update {
      it.copy(
        addressBarInput = normalized,
        currentUrl = normalized,
        pageTitle = null,
        isLoading = true,
        loadProgress = 5,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = syncActiveTab(it, url = normalized, title = null),
        pendingNavigationUrl = normalized,
        pendingNavigationReferer = refererUrl,
        blockedPopupUrl = null,
      )
    }
  }

  fun consumePendingNavigation() {
    _uiState.update { it.copy(pendingNavigationUrl = null, pendingNavigationReferer = null) }
  }

  fun goHome() {
    resetProbeSession()
    _uiState.update {
      it.copy(
        addressBarInput = "",
        currentUrl = null,
        pageTitle = null,
        isLoading = false,
        loadProgress = 0,
        blockedAdsCount = 0,
        isProbingMedia = false,
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        openTabs = syncActiveTab(it, url = null, title = null),
        pendingNavigationUrl = null,
        blockedPopupUrl = null,
      )
    }
  }

  fun onPageStarted(url: String?) {
    if (url.isNullOrBlank() || url == "about:blank") return
    val currentSnapshot = _uiState.value
    lastStartedTabId = currentSnapshot.activeTabId
    lastStartedWasIncognito = currentSnapshot.isIncognito
    val urlChanged = currentSnapshot.currentUrl != url
    if (urlChanged) {
      resetProbeSession()
    }
    _uiState.update { current ->
      current.copy(
        addressBarInput = url,
        currentUrl = url,
        isLoading = true,
        loadProgress = 10,
        openTabs = syncActiveTab(current, url = url, title = if (urlChanged) null else current.pageTitle),
        blockedAdsCount = if (urlChanged) 0 else current.blockedAdsCount,
        isProbingMedia = if (urlChanged) false else current.isProbingMedia,
        allCapturedMedia = if (urlChanged) emptyList() else current.allCapturedMedia,
        allDetectedEmbeds = if (urlChanged) emptyList() else current.allDetectedEmbeds,
        detectedMedia = if (urlChanged) emptyList() else current.detectedMedia,
        suspectedAds = if (urlChanged) emptyList() else current.suspectedAds,
        detectedEmbeds = if (urlChanged) emptyList() else current.detectedEmbeds,
        blockedPopupUrl = if (urlChanged) null else current.blockedPopupUrl,
      )
    }
  }

  fun onPageFinished(
    url: String?,
    canGoBack: Boolean,
    canGoForward: Boolean,
  ) {
    val cleanUrl = url?.takeIf { it != "about:blank" }
    _uiState.update { current ->
      current.copy(
        addressBarInput = cleanUrl ?: current.addressBarInput,
        currentUrl = cleanUrl ?: current.currentUrl,
        isLoading = false,
        loadProgress = 100,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        openTabs = syncActiveTab(current, url = cleanUrl ?: current.currentUrl),
      )
    }
    val current = _uiState.value
    val sameTabAsStart = lastStartedTabId == null || lastStartedTabId == current.activeTabId
    val shouldRecordHistory = sameTabAsStart && !lastStartedWasIncognito && !current.isIncognito
    if (shouldRecordHistory) {
      recordHistoryVisit(cleanUrl ?: current.currentUrl, current.pageTitle)
    }
  }

  fun onNavigationHistoryChanged(
    url: String?,
    canGoBack: Boolean,
    canGoForward: Boolean,
  ) {
    val cleanUrl = url?.takeIf { it != "about:blank" }
    val prevBase = _uiState.value.currentUrl?.substringBefore('#')
    val nextBase = cleanUrl?.substringBefore('#')
    val spaChanged = nextBase != null && prevBase != null && nextBase != prevBase
    if (spaChanged) {
      resetProbeSession()
    }
    _uiState.update { current ->
      current.copy(
        addressBarInput = cleanUrl ?: current.addressBarInput,
        currentUrl = cleanUrl ?: current.currentUrl,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        blockedAdsCount = if (spaChanged) 0 else current.blockedAdsCount,
        isProbingMedia = if (spaChanged) false else current.isProbingMedia,
        allCapturedMedia = if (spaChanged) emptyList() else current.allCapturedMedia,
        allDetectedEmbeds = if (spaChanged) emptyList() else current.allDetectedEmbeds,
        detectedMedia = if (spaChanged) emptyList() else current.detectedMedia,
        suspectedAds = if (spaChanged) emptyList() else current.suspectedAds,
        detectedEmbeds = if (spaChanged) emptyList() else current.detectedEmbeds,
        spaScanNonce = if (spaChanged) current.spaScanNonce + 1 else current.spaScanNonce,
      )
    }
  }

  fun onPageTitleChanged(title: String?) {
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() && it != "about:blank" } ?: return
    _uiState.update { current ->
      val activeUrl = current.currentUrl
      val updatedHistory =
        if (activeUrl != null && !current.isIncognito) {
          val idx = current.historyItems.indexOfFirst { it.url == activeUrl }
          if (idx >= 0 && current.historyItems[idx].title != cleanTitle) {
            val copy = current.historyItems.toMutableList()
            copy[idx] = copy[idx].copy(title = cleanTitle)
            settingsStore?.setBrowserHistory(copy)
            copy
          } else {
            current.historyItems
          }
        } else {
          current.historyItems
        }
      current.copy(
        pageTitle = cleanTitle,
        historyItems = updatedHistory,
        openTabs = syncActiveTab(current, url = current.currentUrl, title = cleanTitle),
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update {
      it.copy(
        loadProgress = progress.coerceIn(0, 100),
        isLoading = progress in 1..99,
      )
    }
  }

  fun onNetworkRequestCaptured(
    url: String,
    method: String?,
    headers: Map<String, String>,
  ) {
    val snapshot = _uiState.value
    val candidate =
      MediaSniffer.inspectNetworkRequest(
        url = url,
        method = method,
        headers = headers,
        pageUrl = snapshot.currentUrl,
        pageTitle = snapshot.pageTitle,
      ) ?: return

    if (!candidate.type.matchesCaptureFilter(snapshot.captureFilter)) {
      synchronized(probeLock) {
        if (candidate.url !in suppressedChildUrls &&
          candidate.url !in seenCandidateUrls &&
          deferredNetworkCandidates.size < MAX_DEFERRED_CANDIDATES
        ) {
          deferredNetworkCandidates[candidate.url] = candidate
        }
      }
      return
    }

    submitCandidatesForVerification(listOf(candidate))
  }

  fun onDownloadTriggered(
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    contentLengthBytes: Long,
  ): DownloadTriggerOutcome {
    if (shouldBlockNavigation(url)) {
      return DownloadTriggerOutcome.BlockedAd
    }
    val snapshot = _uiState.value
    val candidate =
      MediaSniffer.fromDownloadTrigger(
        url = url,
        mimeType = mimeType,
        contentDisposition = contentDisposition,
        contentLengthBytes = contentLengthBytes,
        pageUrl = snapshot.currentUrl,
        pageTitle = snapshot.pageTitle,
        userAgent = userAgent,
      ) ?: return DownloadTriggerOutcome.Unsupported

    if (!candidate.type.matchesCaptureFilter(snapshot.captureFilter)) {
      return DownloadTriggerOutcome.FilteredOut(
        type = candidate.type,
        activeFilter = snapshot.captureFilter,
      )
    }

    synchronized(probeLock) {
      if (candidate.url in suppressedChildUrls) {
        return DownloadTriggerOutcome.Unsupported
      }
      seenCandidateUrls.add(candidate.url)
    }

    _uiState.update { current ->
      val merged = MediaSniffer.mergeCandidate(current.allCapturedMedia, candidate)
      current.withCapturedPools(allMedia = merged)
    }

    return DownloadTriggerOutcome.Captured(candidate)
  }

  fun onDomScanResult(
    rawJsResult: String?,
    pageUrl: String?,
    pageTitle: String?,
    userAgent: String?,
  ) {
    val activePageUrl = pageUrl ?: _uiState.value.currentUrl
    val scanOutput = BrowserDomScanner.parseScanOutput(rawJsResult, activePageUrl)
    val discoveredEmbeds =
      scanOutput.embeds.map { embed ->
        val host =
          runCatching { URI(embed.url).host?.removePrefix("www.") }
            .getOrNull()
            .orEmpty()
            .ifEmpty { embed.url }
        val dim =
          if (embed.width != null && embed.height != null && embed.width > 0 && embed.height > 0) {
            "${embed.width}x${embed.height}"
          } else {
            null
          }
        DetectedEmbedFrame(url = embed.url, hostLabel = host, dimensionsLabel = dim)
      }

    if (discoveredEmbeds.isNotEmpty()) {
      _uiState.update { current ->
        val existingUrls = current.allDetectedEmbeds.mapTo(HashSet()) { it.url }
        val appended = discoveredEmbeds.filter { it.url !in existingUrls }
        if (appended.isEmpty()) {
          current
        } else {
          current.withCapturedPools(allEmbeds = current.allDetectedEmbeds + appended)
        }
      }
    }

    val parsed = scanOutput.media
    if (parsed.isEmpty()) return
    val detected =
      BrowserDomScanner.toDetectedMedia(
        candidates = parsed,
        pageUrl = activePageUrl,
        pageTitle = pageTitle ?: _uiState.value.pageTitle,
        userAgent = userAgent,
      )
    val activeFilter = _uiState.value.captureFilter
    val matchingDetected = detected.filter { it.type.matchesCaptureFilter(activeFilter) }
    if (matchingDetected.isEmpty()) return

    // Enrich any already-verified stream immediately with DOM width/height/duration/ad cues,
    // and probe any newly seen DOM candidates before displaying them.
    _uiState.update { current ->
      var updated = current.allCapturedMedia
      var changed = false
      matchingDetected.forEach { candidate ->
        if (updated.any { it.url == candidate.url }) {
          updated = MediaSniffer.mergeCandidate(updated, candidate)
          changed = true
        }
      }
      if (changed) {
        current.withCapturedPools(allMedia = updated)
      } else {
        current
      }
    }

    submitCandidatesForVerification(matchingDetected)
  }

  fun setCaptureFilter(filter: BrowserCaptureFilter) {
    // Only persist ALL / VIDEO across app restarts so AUDIO / BOOKS never silently disable video capture later.
    val persistedFilter =
      if (filter == BrowserCaptureFilter.VIDEO) {
        BrowserCaptureFilter.VIDEO
      } else {
        BrowserCaptureFilter.ALL
      }
    settingsStore?.setBrowserCaptureFilter(persistedFilter)
    _uiState.update { current ->
      if (current.captureFilter == filter) {
        current
      } else {
        current.withCapturedPools(captureFilter = filter)
      }
    }

    val unlocked =
      synchronized(probeLock) {
        val matching =
          deferredNetworkCandidates.values.filter { it.type.matchesCaptureFilter(filter) }
        matching.forEach { deferredNetworkCandidates.remove(it.url) }
        matching
      }
    if (unlocked.isNotEmpty()) {
      submitCandidatesForVerification(unlocked)
    }
  }

  fun clearDetectedMedia() {
    resetProbeSession()
    _uiState.update {
      it.copy(
        allCapturedMedia = emptyList(),
        allDetectedEmbeds = emptyList(),
        detectedMedia = emptyList(),
        suspectedAds = emptyList(),
        detectedEmbeds = emptyList(),
        isProbingMedia = false,
      )
    }
  }

  private fun BrowserUiState.withCapturedPools(
    allMedia: List<DetectedMedia> = this.allCapturedMedia,
    allEmbeds: List<DetectedEmbedFrame> = this.allDetectedEmbeds,
    captureFilter: BrowserCaptureFilter = this.captureFilter,
    isProbingMedia: Boolean = this.isProbingMedia,
  ): BrowserUiState {
    val matchingMedia = allMedia.filter { it.type.matchesCaptureFilter(captureFilter) }
    val classified = AdClassifier.classify(matchingMedia)
    val visibleEmbeds =
      if (captureFilter == BrowserCaptureFilter.ALL || captureFilter == BrowserCaptureFilter.VIDEO) {
        allEmbeds
      } else {
        emptyList()
      }
    return copy(
      captureFilter = captureFilter,
      allCapturedMedia = allMedia,
      allDetectedEmbeds = allEmbeds,
      detectedMedia = classified.mainMedia,
      suspectedAds = classified.suspectedAds,
      detectedEmbeds = visibleEmbeds,
      isProbingMedia = isProbingMedia,
    )
  }

  fun toggleDesktopMode() {
    _uiState.update { it.copy(isDesktopMode = !it.isDesktopMode) }
  }

  fun setDesktopMode(enabled: Boolean) {
    _uiState.update { if (it.isDesktopMode == enabled) it else it.copy(isDesktopMode = enabled) }
  }

  fun toggleDarkMode() {
    val next = !_uiState.value.isDarkModeEnabled
    settingsStore?.setBrowserDarkModeEnabled(next)
    _uiState.update { it.copy(isDarkModeEnabled = next) }
  }

  fun toggleAdBlock() {
    val next = !_uiState.value.isAdBlockEnabled
    settingsStore?.setBrowserAdBlockEnabled(next)
    _uiState.update {
      it.copy(
        isAdBlockEnabled = next,
        blockedAdsCount = if (next) it.blockedAdsCount else 0,
      )
    }
  }

  fun shouldBlockSubresource(requestUrl: String): Boolean {
    val snapshot = _uiState.value
    if (!snapshot.isAdBlockEnabled) return false
    val blocked = BrowserAdBlocker.shouldBlockSubresource(requestUrl, snapshot.currentUrl)
    if (blocked) {
      _uiState.update { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
    }
    return blocked
  }

  fun shouldBlockNavigation(targetUrl: String): Boolean {
    val snapshot = _uiState.value
    if (!snapshot.isAdBlockEnabled) return false
    val blocked = BrowserAdBlocker.shouldBlockNavigationRedirect(targetUrl, snapshot.currentUrl)
    if (blocked) {
      _uiState.update { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
    }
    return blocked
  }

  fun removeHistoryItem(url: String) {
    _uiState.update { current ->
      val updated = current.historyItems.filterNot { it.url == url }
      settingsStore?.setBrowserHistory(updated)
      current.copy(historyItems = updated)
    }
  }

  fun clearHistory() {
    settingsStore?.setBrowserHistory(emptyList())
    _uiState.update { it.copy(historyItems = emptyList()) }
  }

  internal fun recordHistoryVisit(
    rawUrl: String?,
    rawTitle: String?,
    visitedAtMs: Long = System.currentTimeMillis(),
  ) {
    if (_uiState.value.isIncognito) return
    val validUrl = UrlParser.normalizeUserUrl(rawUrl) ?: return
    val fallbackHost =
      runCatching { URI(validUrl).host?.removePrefix("www.") }.getOrNull().orEmpty()
    val resolvedTitle =
      rawTitle
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "about:blank" }
        ?: fallbackHost.ifEmpty { validUrl }

    _uiState.update { current ->
      val updated =
        (listOf(BrowserHistoryItem(url = validUrl, title = resolvedTitle, visitedAtMs = visitedAtMs)) +
          current.historyItems.filterNot { it.url == validUrl })
          .take(BrowserHistoryCodec.MAX_ITEMS)
      settingsStore?.setBrowserHistory(updated)
      current.copy(historyItems = updated)
    }
  }

  fun onPopupBlocked(url: String?) {
    if (!_uiState.value.isAdBlockEnabled) return
    val validUrl = UrlParser.extractUrl(url)
    _uiState.update { current ->
      current.copy(
        blockedPopupUrl = validUrl,
        blockedAdsCount = current.blockedAdsCount + 1,
      )
    }
  }

  fun dismissBlockedPopup() {
    _uiState.update { it.copy(blockedPopupUrl = null) }
  }

  fun openBlockedPopup() {
    val target = _uiState.value.blockedPopupUrl ?: return
    openUrl(target)
  }

  fun addBlockedDomain(rawUrlOrDomain: String): Boolean {
    val domain = BrowserAdBlocker.extractNormalizedDomain(rawUrlOrDomain) ?: return false
    if (!customBlockedDomainsSet.add(domain)) return true
    syncCustomBlockedDomains()
    return true
  }

  fun removeBlockedDomain(domain: String) {
    if (customBlockedDomainsSet.remove(domain.lowercase())) {
      syncCustomBlockedDomains()
    }
  }

  fun blockCurrentPopupDomain(): String? {
    val popupUrl = _uiState.value.blockedPopupUrl ?: return null
    val domain = BrowserAdBlocker.extractNormalizedDomain(popupUrl) ?: return null
    customBlockedDomainsSet.add(domain)
    syncCustomBlockedDomains()
    _uiState.update {
      it.copy(
        blockedPopupUrl = null,
        blockedAdsCount = it.blockedAdsCount + 1,
      )
    }
    return domain
  }

  private fun syncCustomBlockedDomains() {
    val snapshot = customBlockedDomainsSet.toSet()
    BrowserAdBlocker.customBlockedDomains = snapshot
    settingsStore?.setBrowserBlockedDomains(snapshot)
    _uiState.update { it.copy(customBlockedDomains = snapshot.toList()) }
  }

  private fun resetProbeSession() {
    synchronized(probeLock) {
      navigationEpoch++
      seenCandidateUrls.clear()
      deferredNetworkCandidates.clear()
      suppressedChildUrls.clear()
      activeProbesCount = 0
    }
  }

  private companion object {
    const val MAX_DEFERRED_CANDIDATES = 100
  }

  private fun submitCandidatesForVerification(candidates: List<DetectedMedia>) {
    val epoch: Long
    val toProbe: List<DetectedMedia>
    synchronized(probeLock) {
      epoch = navigationEpoch
      toProbe =
        candidates.filter { candidate ->
          candidate.url !in suppressedChildUrls && seenCandidateUrls.add(candidate.url)
        }
      if (toProbe.isEmpty()) return
      activeProbesCount += toProbe.size
      _uiState.update { current ->
        if (epoch == navigationEpoch) current.copy(isProbingMedia = true) else current
      }
    }

    toProbe.forEach { candidate ->
      viewModelScope.launch {
        val outcome =
          probeSemaphore.withPermit {
            mediaProbeClient.probe(candidate)
          }

        val currentSuppressed: Set<String>
        val stillProbing: Boolean
        val acceptVerified: DetectedMedia?

        synchronized(probeLock) {
          if (epoch != navigationEpoch) {
            return@launch
          }
          activeProbesCount = (activeProbesCount - 1).coerceAtLeast(0)
          stillProbing = activeProbesCount > 0

          if (outcome is ProbeOutcome.Verified) {
            suppressedChildUrls.addAll(outcome.suppressedChildUrls)
            acceptVerified =
              if (outcome.media.url in suppressedChildUrls) {
                null
              } else {
                outcome.media
              }
          } else {
            acceptVerified = null
          }
          currentSuppressed = suppressedChildUrls.toSet()
        }

        _uiState.update { current ->
          val filteredExisting = current.allCapturedMedia.filterNot { it.url in currentSuppressed }
          val merged =
            if (acceptVerified != null) {
              val withFreshTitle =
                if (acceptVerified.title == null && current.pageTitle != null) {
                  acceptVerified.copy(title = current.pageTitle)
                } else {
                  acceptVerified
                }
              MediaSniffer.mergeCandidate(filteredExisting, withFreshTitle)
            } else {
              filteredExisting
            }
          current.withCapturedPools(
            allMedia = merged,
            isProbingMedia = stillProbing,
          )
        }
      }
    }
  }
}

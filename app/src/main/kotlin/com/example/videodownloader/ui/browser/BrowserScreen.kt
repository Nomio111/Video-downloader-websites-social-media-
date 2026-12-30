package com.example.videodownloader.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import com.example.videodownloader.data.BrowserAdBlocker
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.data.BrowserHistoryItem
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.TimeRangeParseResult
import com.example.videodownloader.data.TimeRangeParser
import java.io.ByteArrayInputStream
import java.net.URI
import java.text.DateFormat
import java.util.Date
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.videodownloader.R
import com.example.videodownloader.data.AndroidVideoMetadataExtractor
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.resolveBrowserUserAgent
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import com.example.videodownloader.data.DownloadFormatGuard
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.DownloadHttpHeaders
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.NetscapeCookieFormatter
import com.example.videodownloader.data.QualityAdvisor
import com.example.videodownloader.data.QuickSiteShortcut
import com.example.videodownloader.data.SuspectedAdMedia
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.ui.player.StreamPlaybackBridge
import com.example.videodownloader.ui.player.StreamPlaybackHelper
import com.example.videodownloader.ui.player.StreamPlaybackRequest
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.localizedDescription
import com.example.videodownloader.ui.common.localizedLabel
import kotlinx.coroutines.delay

/** Mutable callback holder updated on every composition so a reused WebView never calls disposed closures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
  viewModel: BrowserViewModel,
  webViewHolder: BrowserWebViewHolder,
  isTabVisible: Boolean,
  selectedQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  selectedAudioBitrate: AudioBitrate = AudioBitrate.AUTO,
  includeSubtitles: Boolean,
  selectedAudioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  selectedSubtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  removeSponsors: Boolean = false,
  embedAudioMetadata: Boolean = true,
  embedLyrics: Boolean = true,
  userAgentProfile: BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE,
  customUserAgent: String? = null,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onEnqueueDownloadAll: (List<DownloadRequestOptions>) -> Unit = {},
  onShowMessage: (String) -> Unit,
  onExitBrowserToDownloads: () -> Unit,
  onOpenSettings: () -> Unit = {},
  onPlayStream: (StreamPlaybackRequest) -> Unit = {},
  onSaveForLater: (url: String, title: String?) -> Boolean = { _, _ -> false },
  onSendEpisodeUrlsToBatch: (String) -> Unit = {},
  archivedUrls: Set<String> = emptySet(),
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  var showDetectedSheet by remember { mutableStateOf(false) }
  var showAddSiteDialog by remember { mutableStateOf(false) }
  var editingQuickSite by remember { mutableStateOf<QuickSiteShortcut?>(null) }
  var showHistorySheet by remember { mutableStateOf(false) }
  var showTabsSheet by remember { mutableStateOf(false) }
  var showBlockedDomainsDialog by remember { mutableStateOf(false) }
  var collectedSeasonEpisodes by remember { mutableStateOf<List<String>?>(null) }

  LaunchedEffect(state.isIncognito) {
    webViewHolder.webView?.settings?.cacheMode =
      if (state.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
  }
  var showClearDataDialog by remember { mutableStateOf(false) }
  var addSiteInitialName by remember { mutableStateOf("") }
  var addSiteInitialUrl by remember { mutableStateOf("") }
  var isInFullscreenVideo by remember { mutableStateOf(false) }

  webViewHolder.userAgentProfile = userAgentProfile
  webViewHolder.customUserAgent = customUserAgent

  var lastSyncedUaProfile by remember { mutableStateOf(userAgentProfile) }
  var lastSyncedCustomUa by remember { mutableStateOf(customUserAgent) }
  LaunchedEffect(userAgentProfile, customUserAgent) {
    val profileChanged = lastSyncedUaProfile != userAgentProfile
    val customChanged = lastSyncedCustomUa != customUserAgent
    if (profileChanged || customChanged) {
      lastSyncedUaProfile = userAgentProfile
      lastSyncedCustomUa = customUserAgent
      if (profileChanged) {
        viewModel.setDesktopMode(userAgentProfile.isDesktopProfile)
      }
      val wv = webViewHolder.webView
      if (wv != null) {
        val nextDesktop = if (profileChanged) userAgentProfile.isDesktopProfile else state.isDesktopMode
        val desiredUa = webViewHolder.effectiveUserAgent(nextDesktop)
        if (desiredUa.isNotBlank() && wv.settings.userAgentString != desiredUa) {
          wv.settings.userAgentString = desiredUa
          if (!state.isOnStartPage) {
            wv.reload()
          }
        }
      }
    }
  }

  DisposableEffect(lifecycleOwner, isTabVisible) {
    if (isTabVisible) {
      webViewHolder.resume()
    } else {
      webViewHolder.pause()
    }
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> webViewHolder.pause()
        Lifecycle.Event.ON_RESUME -> if (isTabVisible) webViewHolder.resume()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      webViewHolder.pause()
    }
  }

  BackHandler(enabled = isTabVisible) {
    val wv = webViewHolder.webView
    when {
      isInFullscreenVideo -> {
        webViewHolder.customViewCallback?.onCustomViewHidden()
      }
      !state.isOnStartPage && wv != null && wv.canGoBack() -> {
        wv.goBack()
      }
      !state.isOnStartPage -> {
        wv?.stopLoading()
        viewModel.goHome()
      }
      else -> {
        onExitBrowserToDownloads()
      }
    }
  }

  fun runDomScan() {
    val wv = webViewHolder.webView ?: return
    val ua = wv.settings.userAgentString
    val targetUrl = state.currentUrl
    val targetTitle = state.pageTitle
    wv.evaluateJavascript(BrowserDomScanner.extractionScript) { rawResult ->
      if (viewModel.uiState.value.currentUrl != targetUrl) return@evaluateJavascript
      viewModel.onDomScanResult(
        rawJsResult = rawResult,
        pageUrl = targetUrl,
        pageTitle = targetTitle,
        userAgent = ua,
      )
    }
  }

  // Run a delayed follow-up DOM scan to catch lazy-mounted iframes or players added after load.
  LaunchedEffect(state.currentUrl, state.isLoading, state.spaScanNonce) {
    if (!state.isOnStartPage && !state.isLoading && state.currentUrl != null) {
      delay(1400L)
      runDomScan()
    }
  }

  var previousCaptureFilter by remember { mutableStateOf(state.captureFilter) }
  LaunchedEffect(state.captureFilter) {
    if (previousCaptureFilter != state.captureFilter) {
      previousCaptureFilter = state.captureFilter
      if (!state.isOnStartPage && state.currentUrl != null) {
        runDomScan()
      }
    }
  }

  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  var containerSize by remember { mutableStateOf(IntSize.Zero) }
  var overlaySize by remember { mutableStateOf(IntSize.Zero) }
  var overlayOffsetX by rememberSaveable { mutableFloatStateOf(0f) }
  var overlayOffsetY by rememberSaveable { mutableFloatStateOf(0f) }
  var isDraggingOverlay by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize().onSizeChanged { containerSize = it }) {
    Column(modifier = Modifier.fillMaxSize()) {
      BrowserToolbar(
        addressInput = state.addressBarInput,
        isLoading = state.isLoading,
        isIncognito = state.isIncognito,
        isOnStartPage = state.isOnStartPage,
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
        isDesktopMode = state.isDesktopMode,
        isDarkModeEnabled = state.isDarkModeEnabled,
        isAdBlockEnabled = state.isAdBlockEnabled,
        blockedAdsCount = state.blockedAdsCount,
        hasDetectedMedia = state.detectedMedia.isNotEmpty() || state.suspectedAds.isNotEmpty(),
        onAddressChanged = viewModel::onAddressInputChanged,
        onSubmit = {
          focusManager.clearFocus()
          viewModel.submitAddressOrSearch()
        },
        onBack = { webViewHolder.webView?.goBack() },
        onForward = { webViewHolder.webView?.goForward() },
        onHome = {
          webViewHolder.webView?.stopLoading()
          viewModel.goHome()
        },
        onReloadOrStop = {
          val wv = webViewHolder.webView ?: return@BrowserToolbar
          if (state.isLoading) wv.stopLoading() else wv.reload()
        },
        onToggleDesktopMode = {
          val nextDesktop = !state.isDesktopMode
          viewModel.toggleDesktopMode()
          webViewHolder.webView?.let { wv ->
            val desiredUa = webViewHolder.effectiveUserAgent(nextDesktop)
            if (desiredUa.isNotBlank()) {
              wv.settings.userAgentString = desiredUa
            }
            if (!state.isOnStartPage) {
              wv.reload()
            }
          }
          onShowMessage(if (nextDesktop) "Desktop mode enabled" else "Mobile mode enabled")
        },
        onToggleDarkMode = {
          val nextDark = !state.isDarkModeEnabled
          viewModel.toggleDarkMode()
          onShowMessage(
            context.getString(
              if (nextDark) R.string.browser_dark_mode_on else R.string.browser_dark_mode_off,
            ),
          )
        },
        onToggleAdBlock = {
          val willEnable = !state.isAdBlockEnabled
          viewModel.toggleAdBlock()
          onShowMessage(
            if (willEnable) {
              "Ad & redirect blocker enabled"
            } else {
              "Ad & redirect blocker disabled"
            },
          )
        },
        onOpenHistory = {
          focusManager.clearFocus()
          showHistorySheet = true
        },
        openTabsCount = state.openTabs.size,
        onOpenTabs = {
          focusManager.clearFocus()
          showTabsSheet = true
        },
        onOpenInExternalBrowser = {
          val target = state.currentUrl ?: return@BrowserToolbar
          val launched =
            runCatching {
              context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
            }.isSuccess
          if (!launched) {
            onShowMessage(context.getString(R.string.browser_external_error))
          }
        },
        blockedDomainsCount = state.customBlockedDomains.size,
        onOpenBlockedDomains = { showBlockedDomainsDialog = true },
        onCollectEpisodes = {
          val wv = webViewHolder.webView ?: return@BrowserToolbar
          val targetUrl = state.currentUrl
          wv.evaluateJavascript(EpisodeLinkExtractor.extractionScript) { raw ->
            if (viewModel.uiState.value.currentUrl != targetUrl) return@evaluateJavascript
            val episodes = EpisodeLinkExtractor.extractEpisodeLinks(raw, targetUrl)
            if (episodes.isEmpty()) {
              onShowMessage(context.getString(R.string.browser_episodes_none))
            } else {
              collectedSeasonEpisodes = episodes
            }
          }
        },
        onClearBrowserData = { showClearDataDialog = true },
        onClearDetected = viewModel::clearDetectedMedia,
        onAddCurrentToQuickSites = {
          addSiteInitialName = state.pageTitle.orEmpty()
          addSiteInitialUrl = state.currentUrl.orEmpty()
          showAddSiteDialog = true
        },
        onSaveCurrentForLater = {
          val url = state.currentUrl?.takeIf { it.isNotBlank() } ?: return@BrowserToolbar
          val added = onSaveForLater(url, state.pageTitle)
          onShowMessage(
            context.getString(
              if (added) R.string.watch_later_added else R.string.watch_later_already_exists,
            ),
          )
        },
        onOpenSettings = onOpenSettings,
      )

      if (state.isLoading) {
        LinearProgressIndicator(
          progress = { (state.loadProgress.coerceIn(1, 100)) / 100f },
          modifier = Modifier.fillMaxWidth().height(3.dp),
        )
      }

      state.blockedPopupUrl?.let { popupUrl ->
        BlockedPopupBanner(
          url = popupUrl,
          onOpen = viewModel::openBlockedPopup,
          onBlockDomain = {
            val blocked = viewModel.blockCurrentPopupDomain()
            if (blocked != null) {
              onShowMessage(context.getString(R.string.browser_blocked_added, blocked))
            }
          },
          onDismiss = viewModel::dismissBlockedPopup,
        )
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (state.isOnStartPage) {
          BrowserStartPage(
            captureFilter = state.captureFilter,
            onCaptureFilterSelected = viewModel::setCaptureFilter,
            quickSites = state.quickSites,
            historyItems = state.historyItems,
            onSiteClick = { site ->
              focusManager.clearFocus()
              viewModel.openUrl(site.url)
            },
            onAddSiteClick = {
              addSiteInitialName = ""
              addSiteInitialUrl = ""
              showAddSiteDialog = true
            },
            onEditQuickSite = { site -> editingQuickSite = site },
            onRemoveCustomSite = { site ->
              viewModel.removeCustomSite(site.url)
              onShowMessage(context.getString(R.string.browser_site_removed, site.name))
            },
            onRestoreDefaultSites = viewModel::restoreDefaultQuickSites,
            onHistoryItemClick = { item ->
              focusManager.clearFocus()
              viewModel.openUrl(item.url)
            },
            onRemoveHistoryItem = { item -> viewModel.removeHistoryItem(item.url) },
            onOpenAllHistory = { showHistorySheet = true },
          )
        } else {
          EmbeddedWebView(
            webViewHolder = webViewHolder,
            pendingNavigationUrl = state.pendingNavigationUrl,
            pendingNavigationReferer = state.pendingNavigationReferer,
            isDesktopMode = state.isDesktopMode,
            isDarkModeEnabled = state.isDarkModeEnabled,
            isAdBlockEnabled = state.isAdBlockEnabled,
            onPendingNavigationConsumed = viewModel::consumePendingNavigation,
            onPageStarted = { url ->
              viewModel.onPageStarted(url)
              webViewHolder.webView?.evaluateJavascript(BrowserDomScanner.networkHookScript, null)
              if (state.isAdBlockEnabled) {
                webViewHolder.webView?.evaluateJavascript(BrowserAdBlocker.cosmeticAndAntiPopupScript, null)
              }
            },
            onPageFinished = { url, canBack, canFwd ->
              viewModel.onPageFinished(url, canBack, canFwd)
              webViewHolder.webView?.evaluateJavascript(BrowserDomScanner.networkHookScript, null)
              if (state.isAdBlockEnabled) {
                webViewHolder.webView?.evaluateJavascript(BrowserAdBlocker.cosmeticAndAntiPopupScript, null)
              }
              runDomScan()
            },
            onNavigationHistoryChanged = viewModel::onNavigationHistoryChanged,
            onTitleChanged = viewModel::onPageTitleChanged,
            onProgressChanged = viewModel::onProgressChanged,
            onNetworkRequest = viewModel::onNetworkRequestCaptured,
            shouldBlockSubresource = viewModel::shouldBlockSubresource,
            shouldBlockNavigation = viewModel::shouldBlockNavigation,
            onAdRedirectBlocked = { blockedUrl ->
              onShowMessage("Blocked ad redirect to ${formatHistoryHost(blockedUrl)}")
            },
            onPopupBlocked = viewModel::onPopupBlocked,
            onFullscreenChanged = { isInFullscreenVideo = it },
            onFileDownloadTriggered = { url, userAgent, contentDisposition, mimeType, contentLength ->
              when (
                val outcome =
                  viewModel.onDownloadTriggered(
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    contentLengthBytes = contentLength,
                  )
              ) {
                DownloadTriggerOutcome.BlockedAd ->
                  onShowMessage("Blocked ad redirect to ${formatHistoryHost(url)}")
                is DownloadTriggerOutcome.FilteredOut ->
                  onShowMessage(
                    "Skipped ${outcome.type.badge} (capture filter: ${outcome.activeFilter.label})",
                  )
                DownloadTriggerOutcome.Unsupported ->
                  onShowMessage("Unsupported download link (supported: video, GIF, audio/MP3/M4B, EPUB, PDF, FB2, CBZ, TORRENT)")
                is DownloadTriggerOutcome.Captured -> {
                  val captured = outcome.media
                  if (captured.type == DetectedMediaType.DOCUMENT ||
                    captured.type == DetectedMediaType.AUDIO ||
                    captured.type == DetectedMediaType.GIF
                  ) {
                    val options =
                      buildDetectedDownloadOptions(
                        media = captured,
                        fallbackTitle = state.pageTitle,
                        fallbackUserAgent =
                          userAgent?.takeIf { it.isNotBlank() }
                            ?: webViewHolder.effectiveUserAgent(state.isDesktopMode),
                        quality = selectedQuality,
                        audioFormat = selectedAudioFormat,
                        audioBitrate = selectedAudioBitrate,
                        includeSubtitles = includeSubtitles,
                        audioLanguage = selectedAudioLanguage,
                        subtitleLanguage = selectedSubtitleLanguage,
                        timeRange = null,
                        removeSponsors = removeSponsors,
                        embedAudioMetadata = embedAudioMetadata,
                        embedLyrics = embedLyrics,
                      )
                    onEnqueueDownload(options)
                    val prefixLabel =
                      when (captured.type) {
                        DetectedMediaType.AUDIO -> "Downloading audio"
                        DetectedMediaType.GIF -> "Downloading GIF"
                        else -> "Downloading document"
                      }
                    onShowMessage("$prefixLabel: ${captured.title ?: captured.fileName}")
                  } else {
                    showDetectedSheet = true
                  }
                }
              }
            },
          )
        }
      }
    }

    if (!state.isOnStartPage && !isInFullscreenVideo) {
      val count = state.detectedMedia.size
      val hasDocuments = state.detectedMedia.any { it.type == DetectedMediaType.DOCUMENT }
      val hasAudio = state.detectedMedia.any { it.type == DetectedMediaType.AUDIO }
      val hasGifs = state.detectedMedia.any { it.type == DetectedMediaType.GIF }
      val hasVideos =
        state.detectedMedia.any {
          it.type != DetectedMediaType.DOCUMENT &&
            it.type != DetectedMediaType.AUDIO &&
            it.type != DetectedMediaType.GIF
        }
      val adsCount = state.suspectedAds.size
      val embedsCount = state.detectedEmbeds.size
      var showCaptureMenu by remember { mutableStateOf(false) }
      val topToolbarReservePx = with(density) { 64.dp.toPx() }
      val minOffsetX =
        if (containerSize.width > 0 && overlaySize.width > 0) {
          -((containerSize.width - overlaySize.width).coerceAtLeast(0).toFloat())
        } else {
          Float.NEGATIVE_INFINITY
        }
      val minOffsetY =
        if (containerSize.height > 0 && overlaySize.height > 0) {
          -((containerSize.height - overlaySize.height - topToolbarReservePx).coerceAtLeast(0f))
        } else {
          Float.NEGATIVE_INFINITY
        }
      val clampedOffsetX =
        if (minOffsetX.isFinite()) overlayOffsetX.coerceIn(minOffsetX, 0f) else overlayOffsetX
      val clampedOffsetY =
        if (minOffsetY.isFinite()) overlayOffsetY.coerceIn(minOffsetY, 0f) else overlayOffsetY

      val currentOffsetXState by rememberUpdatedState(clampedOffsetX)
      val currentOffsetYState by rememberUpdatedState(clampedOffsetY)
      val currentMinXState by rememberUpdatedState(minOffsetX)
      val currentMinYState by rememberUpdatedState(minOffsetY)

      Row(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .offset { IntOffset(clampedOffsetX.roundToInt(), clampedOffsetY.roundToInt()) }
            .onSizeChanged { overlaySize = it }
            .graphicsLayer {
              if (isDraggingOverlay) {
                scaleX = 1.04f
                scaleY = 1.04f
                alpha = 0.9f
              }
            }
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dragStarted = false
                try {
                  val abortedBeforeLongPress =
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                      while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val tracked =
                          event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (tracked == null || !tracked.pressed) {
                          return@withTimeoutOrNull true
                        }
                        if ((tracked.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                          return@withTimeoutOrNull true
                        }
                      }
                      @Suppress("UNREACHABLE_CODE")
                      false
                    }

                  if (abortedBeforeLongPress == null) {
                    dragStarted = true
                    isDraggingOverlay = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                    var nextX = currentOffsetXState
                    var nextY = currentOffsetYState
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Initial)
                      val tracked = event.changes.firstOrNull { it.id == down.id }
                      if (tracked == null || !tracked.pressed) {
                        event.changes.forEach { it.consume() }
                        break
                      }
                      val delta = tracked.positionChange()
                      if (delta != Offset.Zero) {
                        val minX = currentMinXState
                        val minY = currentMinYState
                        nextX = (nextX + delta.x).let { if (minX.isFinite()) it.coerceIn(minX, 0f) else it.coerceAtMost(0f) }
                        nextY = (nextY + delta.y).let { if (minY.isFinite()) it.coerceIn(minY, 0f) else it.coerceAtMost(0f) }
                        overlayOffsetX = nextX
                        overlayOffsetY = nextY
                      }
                      event.changes.forEach { it.consume() }
                    }
                  }
                } finally {
                  if (dragStarted) {
                    isDraggingOverlay = false
                  }
                }
              }
            }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box {
          Surface(
            onClick = { showCaptureMenu = true },
            shape = RoundedCornerShape(16.dp),
            color =
              if (state.captureFilter != BrowserCaptureFilter.ALL) {
                MaterialTheme.colorScheme.tertiaryContainer
              } else {
                MaterialTheme.colorScheme.secondaryContainer
              },
            contentColor =
              if (state.captureFilter != BrowserCaptureFilter.ALL) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onSecondaryContainer
              },
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text =
                  if (state.captureFilter == BrowserCaptureFilter.ALL) {
                    state.captureFilter.localizedLabel()
                  } else {
                    stringResource(R.string.browser_only_filter, state.captureFilter.localizedLabel())
                  },
                style = MaterialTheme.typography.labelLarge,
              )
              Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = "Choose what to capture",
                modifier = Modifier.size(18.dp),
              )
            }
          }
          DropdownMenu(
            expanded = showCaptureMenu,
            onDismissRequest = { showCaptureMenu = false },
            shape = AppDropdownShape,
          ) {
            BrowserCaptureFilter.entries.forEach { filter ->
              DropdownMenuItem(
                text = {
                  Column {
                    Text(filter.localizedLabel())
                    Text(
                      text = filter.localizedDescription(),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                },
                trailingIcon = {
                  if (state.captureFilter == filter) {
                    Icon(Icons.Default.Check, contentDescription = "Selected")
                  }
                },
                onClick = {
                  showCaptureMenu = false
                  viewModel.setCaptureFilter(filter)
                },
              )
            }
          }
        }

        ExtendedFloatingActionButton(
          onClick = {
            runDomScan()
            showDetectedSheet = true
          },
          containerColor =
            if (count > 0) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.secondaryContainer
            },
          contentColor =
            if (count > 0) {
              MaterialTheme.colorScheme.onPrimary
            } else {
              MaterialTheme.colorScheme.onSecondaryContainer
            },
          icon = {
            if (count == 0 && adsCount == 0 && embedsCount == 0 && state.isProbingMedia) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              BadgedBox(
                badge = {
                  if (count > 0) {
                    Badge { Text(count.toString()) }
                  }
                },
              ) {
                Icon(Icons.Default.Download, contentDescription = null)
              }
            }
          },
          text = {
            Text(
              when {
                count > 0 && hasDocuments && !hasVideos && !hasAudio && !hasGifs ->
                  stringResource(R.string.browser_fab_books, count)
                count > 0 && hasAudio && !hasVideos && !hasDocuments && !hasGifs ->
                  stringResource(R.string.browser_fab_audio, count)
                count > 0 && hasGifs && !hasVideos && !hasDocuments && !hasAudio ->
                  stringResource(R.string.browser_fab_gifs, count)
                count > 0 && (hasDocuments || hasAudio || hasGifs) ->
                  stringResource(R.string.browser_fab_media, count)
                count > 0 -> stringResource(R.string.browser_fab_videos, count)
                embedsCount > 0 -> stringResource(R.string.browser_fab_players, embedsCount)
                adsCount > 0 -> stringResource(R.string.browser_fab_ads, adsCount)
                state.isProbingMedia -> stringResource(R.string.bookmarks_checking)
                state.captureFilter == BrowserCaptureFilter.AUDIO ->
                  BrowserCaptureFilter.AUDIO.localizedLabel()
                state.captureFilter == BrowserCaptureFilter.BOOKS ->
                  BrowserCaptureFilter.BOOKS.localizedLabel()
                state.captureFilter == BrowserCaptureFilter.GIFS ->
                  BrowserCaptureFilter.GIFS.localizedLabel()
                state.captureFilter == BrowserCaptureFilter.VIDEO ->
                  BrowserCaptureFilter.VIDEO.localizedLabel()
                else -> stringResource(R.string.action_download)
              },
            )
          },
        )
      }
    }
  }

  if (showDetectedSheet) {
    DetectedVideosSheet(
      currentUrl = state.currentUrl,
      pageTitle = state.pageTitle,
      isProbingMedia = state.isProbingMedia,
      detectedMedia = state.detectedMedia,
      suspectedAds = state.suspectedAds,
      detectedEmbeds = state.detectedEmbeds,
      captureFilter = state.captureFilter,
      onCaptureFilterSelected = viewModel::setCaptureFilter,
      selectedQuality = selectedQuality,
      selectedAudioFormat = selectedAudioFormat,
      onQualitySelected = onQualitySelected,
      onAudioFormatSelected = onAudioFormatSelected,
      onRescan = { runDomScan() },
      onClearDetected = viewModel::clearDetectedMedia,
      onOpenEmbedFrame = { embedUrl ->
        showDetectedSheet = false
        viewModel.openUrl(embedUrl, refererUrl = state.currentUrl)
      },
      onPlayDetected = { media ->
        val cookie =
          runCatching {
            val cm = CookieManager.getInstance()
            cm.getCookie(media.url)?.takeIf { it.isNotBlank() }
              ?: media.pageUrl?.let { cm.getCookie(it) }?.takeIf { it.isNotBlank() }
              ?: state.currentUrl?.let { cm.getCookie(it) }?.takeIf { it.isNotBlank() }
          }.getOrNull()
        val request =
          StreamPlaybackHelper.buildStreamRequest(
            media = media,
            fallbackTitle = state.pageTitle,
            fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            cookie = cookie,
          )
        StreamPlaybackBridge.put(request)
        showDetectedSheet = false
        onPlayStream(request)
      },
      onDownloadDetected = { media, timeRange ->
        val rawOptions =
          buildDetectedDownloadOptions(
            media = media,
            fallbackTitle = state.pageTitle,
            fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            quality = selectedQuality,
            audioFormat = selectedAudioFormat,
            audioBitrate = selectedAudioBitrate,
            includeSubtitles = includeSubtitles,
            audioLanguage = selectedAudioLanguage,
            subtitleLanguage = selectedSubtitleLanguage,
            timeRange = timeRange,
            removeSponsors = removeSponsors,
            embedAudioMetadata = embedAudioMetadata,
            embedLyrics = embedLyrics,
          )
        val checked = DownloadFormatGuard.normalizeAndVerify(rawOptions)
        checked.correctionReason?.let { onShowMessage(it) }
        onEnqueueDownload(checked.options)
        showDetectedSheet = false
      },
      onDownloadDetectedWithOverride = { media, timeRange, override ->
        val rawOptions =
          buildDetectedDownloadOptions(
            media = media,
            fallbackTitle = state.pageTitle,
            fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            quality = selectedQuality,
            audioFormat = selectedAudioFormat,
            audioBitrate = selectedAudioBitrate,
            includeSubtitles = includeSubtitles,
            audioLanguage = selectedAudioLanguage,
            subtitleLanguage = selectedSubtitleLanguage,
            timeRange = timeRange,
            removeSponsors = removeSponsors,
            embedAudioMetadata = embedAudioMetadata,
            embedLyrics = embedLyrics,
          )
        val overridden = DownloadFormatGuard.applyManualOverride(rawOptions, override)
        onEnqueueDownload(overridden)
        showDetectedSheet = false
      },
      onDownloadAllAudio = { audioItems ->
        val list =
          audioItems.map { media ->
            buildDetectedDownloadOptions(
              media = media,
              fallbackTitle = state.pageTitle,
              fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
              quality = VideoQuality.AUDIO,
              audioFormat = selectedAudioFormat,
              audioBitrate = selectedAudioBitrate,
              includeSubtitles = false,
              timeRange = null,
              removeSponsors = false,
              embedAudioMetadata = false,
              embedLyrics = false,
            )
          }
        if (list.isNotEmpty()) {
          onEnqueueDownloadAll(list)
        }
        showDetectedSheet = false
      },
      onDownloadAllGifs = { gifItems ->
        val list =
          gifItems.map { media ->
            buildDetectedDownloadOptions(
              media = media,
              fallbackTitle = state.pageTitle,
              fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
              quality = VideoQuality.GIF,
              audioFormat = selectedAudioFormat,
              audioBitrate = selectedAudioBitrate,
              includeSubtitles = false,
              timeRange = null,
              removeSponsors = false,
              embedAudioMetadata = false,
              embedLyrics = false,
            )
          }
        if (list.isNotEmpty()) {
          onEnqueueDownloadAll(list)
        }
        showDetectedSheet = false
      },
      onDownloadPageWithYtDlp = { pageUrl, timeRange ->
        val rawOptions =
          buildPageYtDlpOptions(
            pageUrl = pageUrl,
            parentPageUrl = state.currentUrl,
            fallbackTitle = state.pageTitle,
            userAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            quality = selectedQuality,
            audioFormat = selectedAudioFormat,
            audioBitrate = selectedAudioBitrate,
            includeSubtitles = includeSubtitles,
            audioLanguage = selectedAudioLanguage,
            subtitleLanguage = selectedSubtitleLanguage,
            timeRange = timeRange,
            removeSponsors = removeSponsors,
            embedAudioMetadata = embedAudioMetadata,
            embedLyrics = embedLyrics,
          )
        val checked = DownloadFormatGuard.normalizeAndVerify(rawOptions)
        checked.correctionReason?.let { onShowMessage(it) }
        onEnqueueDownload(checked.options)
        showDetectedSheet = false
      },
      onCopyUrl = { url ->
        copyToClipboard(context, url)
        onShowMessage("Video link copied")
      },
      onDismiss = { showDetectedSheet = false },
    )
  }

  if (showBlockedDomainsDialog) {
    BlockedDomainsDialog(
      domains = state.customBlockedDomains,
      onAddDomain = { raw ->
        val ok = viewModel.addBlockedDomain(raw)
        if (!ok) {
          onShowMessage(context.getString(R.string.browser_blocked_invalid))
        }
        ok
      },
      onRemoveDomain = viewModel::removeBlockedDomain,
      onDismiss = { showBlockedDomainsDialog = false },
    )
  }

  if (showAddSiteDialog) {
    val siteAddedMsg = stringResource(R.string.browser_site_added)
    AddQuickSiteDialog(
      initialName = addSiteInitialName,
      initialUrl = addSiteInitialUrl,
      onConfirm = { name, url ->
        val added = viewModel.addCustomSite(name, url)
        if (added) {
          showAddSiteDialog = false
          onShowMessage(siteAddedMsg)
        }
        added
      },
      onDismiss = { showAddSiteDialog = false },
    )
  }

  editingQuickSite?.let { site ->
    val siteUpdatedMsg = stringResource(R.string.browser_site_updated)
    AddQuickSiteDialog(
      initialName = site.name,
      initialUrl = site.url,
      isEditing = true,
      onConfirm = { name, url ->
        val updated = viewModel.updateQuickSite(site.url, name, url)
        if (updated) {
          editingQuickSite = null
          onShowMessage(siteUpdatedMsg)
        }
        updated
      },
      onDismiss = { editingQuickSite = null },
    )
  }

  if (showHistorySheet) {
    BrowserHistorySheet(
      historyItems = state.historyItems,
      onItemClick = { item ->
        focusManager.clearFocus()
        showHistorySheet = false
        viewModel.openUrl(item.url)
      },
      onRemoveItem = { item -> viewModel.removeHistoryItem(item.url) },
      onClearAll = {
        viewModel.clearHistory()
        webViewHolder.webView?.clearHistory()
        onShowMessage("Browsing history cleared")
      },
      onDismiss = { showHistorySheet = false },
    )
  }

  if (showTabsSheet) {
    BrowserTabsSheet(
      tabs = state.openTabs,
      activeTabId = state.activeTabId,
      onSelectTab = { tabId ->
        showTabsSheet = false
        webViewHolder.webView?.stopLoading()
        viewModel.switchToTab(tabId)
      },
      onCloseTab = { tabId ->
        webViewHolder.webView?.stopLoading()
        val closedLastIncognito = viewModel.closeTab(tabId)
        if (closedLastIncognito) {
          val hasNormalHistory = viewModel.uiState.value.openTabs.any { !it.isIncognito && !it.url.isNullOrBlank() }
          webViewHolder.webView?.apply {
            clearFormData()
            if (!hasNormalHistory) {
              clearCache(true)
              clearHistory()
            }
          }
          onShowMessage(context.getString(R.string.browser_incognito_cleared))
        }
      },
      onNewTab = {
        showTabsSheet = false
        webViewHolder.webView?.stopLoading()
        viewModel.newTab()
      },
      onNewIncognitoTab = {
        showTabsSheet = false
        webViewHolder.webView?.stopLoading()
        viewModel.newIncognitoTab()
      },
      onDismiss = { showTabsSheet = false },
    )
  }

  collectedSeasonEpisodes?.let { episodes ->
    EpisodeSeasonDownloadSheet(
      episodes = episodes,
      archivedUrls = archivedUrls,
      initialQuality = selectedQuality,
      onConfirmDownload = { urls, chosenQuality ->
        val optionsList =
          urls.map { epUrl ->
            val rawOptions =
              buildPageYtDlpOptions(
                pageUrl = epUrl,
                parentPageUrl = state.currentUrl,
                fallbackTitle = state.pageTitle,
                userAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
                quality = chosenQuality,
                audioFormat = selectedAudioFormat,
                audioBitrate = selectedAudioBitrate,
                includeSubtitles = includeSubtitles,
                audioLanguage = selectedAudioLanguage,
                subtitleLanguage = selectedSubtitleLanguage,
                timeRange = null,
                removeSponsors = removeSponsors,
                embedAudioMetadata = embedAudioMetadata,
                embedLyrics = embedLyrics,
                isEmbed = false,
              )
            DownloadFormatGuard.normalizeAndVerify(rawOptions).options
          }
        if (optionsList.isNotEmpty()) {
          onEnqueueDownloadAll(optionsList)
          onShowMessage(context.getString(R.string.browser_season_queued, optionsList.size))
        }
        collectedSeasonEpisodes = null
      },
      onSendToBatch = { urls ->
        collectedSeasonEpisodes = null
        onSendEpisodeUrlsToBatch(urls.joinToString("\n"))
      },
      onDismiss = { collectedSeasonEpisodes = null },
    )
  }

  if (showClearDataDialog) {
    ClearBrowserDataDialog(
      onConfirm = { alsoClearHistory ->
        clearWebViewCookiesAndCache(
          context = context,
          webViewHolder = webViewHolder,
          clearBackForwardHistory = alsoClearHistory,
        )
        if (alsoClearHistory) {
          viewModel.clearHistory()
        }
        showClearDataDialog = false
        onShowMessage(
          if (alsoClearHistory) {
            "Cookies, cache & history cleared"
          } else {
            "WebView cookies & cache cleared"
          },
        )
      },
      onDismiss = { showClearDataDialog = false },
    )
  }
}

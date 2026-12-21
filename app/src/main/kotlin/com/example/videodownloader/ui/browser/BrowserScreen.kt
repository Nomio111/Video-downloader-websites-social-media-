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
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.localizedDescription
import com.example.videodownloader.ui.common.localizedLabel
import kotlinx.coroutines.delay

/** Mutable callback holder updated on every composition so a reused WebView never calls disposed closures. */
internal class BrowserWebViewCallbacks {
  var onPageStarted: (String?) -> Unit = {}
  var onPageFinished: (String?, Boolean, Boolean) -> Unit = { _, _, _ -> }
  var onNavigationHistoryChanged: (String?, Boolean, Boolean) -> Unit = { _, _, _ -> }
  var onTitleChanged: (String?) -> Unit = {}
  var onProgressChanged: (Int) -> Unit = {}
  var onNetworkRequest: (String, String?, Map<String, String>) -> Unit = { _, _, _ -> }
  var shouldBlockSubresource: (String) -> Boolean = { false }
  var shouldBlockNavigation: (String) -> Boolean = { false }
  var onAdRedirectBlocked: (String) -> Unit = {}
  var onPopupBlocked: (String?) -> Unit = {}
  var onFullscreenChanged: (Boolean) -> Unit = {}
  var onFileDownloadTriggered: (String, String?, String?, String?, Long) -> Unit = { _, _, _, _, _ -> }
}

/** Holds a reusable WebView instance across tab switches so page playback and streams stay intact. */
@Stable
class BrowserWebViewHolder {
  var webView: WebView? = null
    internal set
  var mobileUserAgent: String = ""
    internal set
  var userAgentProfile: BrowserUserAgentProfile = BrowserUserAgentProfile.MOBILE
    internal set
  var customUserAgent: String? = null
    internal set
  var currentCustomView: View? = null
    internal set
  var customViewCallback: WebChromeClient.CustomViewCallback? = null
    internal set
  internal var currentRootContainer: FrameLayout? = null
  internal val callbacks = BrowserWebViewCallbacks()

  fun effectiveUserAgent(isDesktopMode: Boolean): String =
    resolveBrowserUserAgent(
      profile = userAgentProfile,
      isDesktopMode = isDesktopMode,
      mobileUserAgent = mobileUserAgent,
      customUserAgent = customUserAgent,
    )

  fun pause() {
    runCatching { webView?.onPause() }
  }

  fun resume() {
    runCatching { webView?.onResume() }
  }

  fun destroy() {
    runCatching {
      customViewCallback?.onCustomViewHidden()
      customViewCallback = null
      currentCustomView = null
      currentRootContainer = null
      webView?.let { view ->
        (view.parent as? ViewGroup)?.removeView(view)
        view.setDownloadListener(null)
        view.webChromeClient = null
        view.stopLoading()
        view.destroy()
      }
      webView = null
    }
  }
}

@Composable
fun rememberBrowserWebViewHolder(): BrowserWebViewHolder {
  val holder = remember { BrowserWebViewHolder() }
  DisposableEffect(Unit) {
    onDispose { holder.destroy() }
  }
  return holder
}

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
  onSendEpisodeUrlsToBatch: (String) -> Unit = {},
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
    wv.evaluateJavascript(BrowserDomScanner.extractionScript) { rawResult ->
      viewModel.onDomScanResult(
        rawJsResult = rawResult,
        pageUrl = state.currentUrl,
        pageTitle = state.pageTitle,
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
          wv.evaluateJavascript(EpisodeLinkExtractor.extractionScript) { raw ->
            val episodes = EpisodeLinkExtractor.extractEpisodeLinks(raw, state.currentUrl)
            if (episodes.isEmpty()) {
              onShowMessage(context.getString(R.string.browser_episodes_none))
            } else {
              onShowMessage(context.getString(R.string.browser_episodes_found, episodes.size))
              onSendEpisodeUrlsToBatch(episodes.joinToString("\n"))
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
            onPendingNavigationConsumed = viewModel::consumePendingNavigation,
            onPageStarted = { url ->
              viewModel.onPageStarted(url)
              webViewHolder.webView?.evaluateJavascript(BrowserDomScanner.networkHookScript, null)
            },
            onPageFinished = { url, canBack, canFwd ->
              viewModel.onPageFinished(url, canBack, canFwd)
              webViewHolder.webView?.evaluateJavascript(BrowserDomScanner.networkHookScript, null)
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
        viewModel.closeTab(tabId)
      },
      onNewTab = {
        showTabsSheet = false
        webViewHolder.webView?.stopLoading()
        viewModel.newTab()
      },
      onDismiss = { showTabsSheet = false },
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

@Composable
private fun BrowserToolbar(
  addressInput: String,
  isLoading: Boolean,
  isOnStartPage: Boolean,
  canGoBack: Boolean,
  canGoForward: Boolean,
  isDesktopMode: Boolean,
  isDarkModeEnabled: Boolean = false,
  isAdBlockEnabled: Boolean,
  blockedAdsCount: Int,
  hasDetectedMedia: Boolean,
  onAddressChanged: (String) -> Unit,
  onSubmit: () -> Unit,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onHome: () -> Unit,
  onReloadOrStop: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onToggleDarkMode: () -> Unit = {},
  onToggleAdBlock: () -> Unit,
  onOpenHistory: () -> Unit,
  openTabsCount: Int = 1,
  onOpenTabs: () -> Unit = {},
  onOpenInExternalBrowser: () -> Unit = {},
  blockedDomainsCount: Int = 0,
  onOpenBlockedDomains: () -> Unit = {},
  onCollectEpisodes: () -> Unit = {},
  onClearBrowserData: () -> Unit,
  onClearDetected: () -> Unit,
  onAddCurrentToQuickSites: () -> Unit,
  onOpenSettings: () -> Unit = {},
) {
  var showMenu by remember { mutableStateOf(false) }

  Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (!isOnStartPage) {
        if (canGoBack) {
          IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        } else {
          IconButton(onClick = onHome, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.Home, contentDescription = "Start page")
          }
        }
      }

      OutlinedTextField(
        value = addressInput,
        onValueChange = onAddressChanged,
        modifier = Modifier.weight(1f),
        singleLine = true,
        placeholder = {
          Text(
            text = stringResource(R.string.browser_address_placeholder),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon =
          if (isOnStartPage) {
            {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          } else {
            null
          },
        trailingIcon = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (addressInput.isNotEmpty()) {
              IconButton(onClick = { onAddressChanged("") }, modifier = Modifier.size(32.dp)) {
                Icon(
                  Icons.Default.Clear,
                  contentDescription = "Clear URL",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (!isOnStartPage) {
              IconButton(onClick = onReloadOrStop, modifier = Modifier.size(32.dp)) {
                Icon(
                  imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                  contentDescription = if (isLoading) "Stop" else "Reload",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        shape = RoundedCornerShape(14.dp),
      )

      Box {
        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(38.dp)) {
          Icon(Icons.Default.MoreVert, contentDescription = "Browser options")
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
          if (!isOnStartPage) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_start_page)) },
              leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
              onClick = {
                showMenu = false
                onHome()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_add_quick_site)) },
              leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
              onClick = {
                showMenu = false
                onAddCurrentToQuickSites()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_forward)) },
              enabled = canGoForward,
              leadingIcon = {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
              },
              onClick = {
                showMenu = false
                onForward()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_tabs, openTabsCount)) },
            leadingIcon = { Icon(Icons.Default.Tab, contentDescription = null) },
            onClick = {
              showMenu = false
              onOpenTabs()
            },
          )
          if (!isOnStartPage) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_collect_episodes)) },
              leadingIcon = { Icon(Icons.Default.ViewList, contentDescription = null) },
              onClick = {
                showMenu = false
                onCollectEpisodes()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_open_external)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
              onClick = {
                showMenu = false
                onOpenInExternalBrowser()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_blocked_domains, blockedDomainsCount)) },
            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
            onClick = {
              showMenu = false
              onOpenBlockedDomains()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_history)) },
            leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
            onClick = {
              showMenu = false
              onOpenHistory()
            },
          )
          DropdownMenuItem(
            text = {
              Column {
                Text(stringResource(R.string.browser_menu_ad_blocker))
                Text(
                  text =
                    when {
                      !isAdBlockEnabled -> stringResource(R.string.browser_ad_off)
                      !isOnStartPage && blockedAdsCount > 0 ->
                        stringResource(R.string.browser_ad_blocked_count, blockedAdsCount)
                      else -> stringResource(R.string.browser_ad_on)
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            },
            leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
            trailingIcon = {
              if (isAdBlockEnabled) {
                Icon(Icons.Default.Check, contentDescription = "Enabled")
              }
            },
            onClick = {
              showMenu = false
              onToggleAdBlock()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_desktop_site)) },
            leadingIcon = { Icon(Icons.Default.DesktopWindows, contentDescription = null) },
            trailingIcon = {
              if (isDesktopMode) {
                Icon(Icons.Default.Check, contentDescription = "Enabled")
              }
            },
            onClick = {
              showMenu = false
              onToggleDesktopMode()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_dark_mode)) },
            leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null) },
            trailingIcon = {
              if (isDarkModeEnabled) {
                Icon(Icons.Default.Check, contentDescription = "Enabled")
              }
            },
            onClick = {
              showMenu = false
              onToggleDarkMode()
            },
          )
          if (hasDetectedMedia) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_menu_clear_detected)) },
              leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
              onClick = {
                showMenu = false
                onClearDetected()
              },
            )
          }
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_settings)) },
            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
            onClick = {
              showMenu = false
              onOpenSettings()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.browser_menu_clear_cookies)) },
            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
            onClick = {
              showMenu = false
              onClearBrowserData()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun BlockedPopupBanner(
  url: String,
  onOpen: () -> Unit,
  onBlockDomain: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = stringResource(R.string.browser_blocked_popup, url),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      TextButton(
        onClick = onBlockDomain,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
      ) {
        Text(stringResource(R.string.browser_action_block_domain))
      }
      TextButton(
        onClick = onOpen,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
      ) {
        Text(stringResource(R.string.action_open))
      }
      IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
        Icon(Icons.Default.Close, contentDescription = "Dismiss")
      }
    }
  }
}

@Composable
private fun BrowserStartPage(
  captureFilter: BrowserCaptureFilter,
  onCaptureFilterSelected: (BrowserCaptureFilter) -> Unit,
  quickSites: List<QuickSiteShortcut>,
  historyItems: List<BrowserHistoryItem>,
  onSiteClick: (QuickSiteShortcut) -> Unit,
  onAddSiteClick: () -> Unit,
  onEditQuickSite: (QuickSiteShortcut) -> Unit = {},
  onRemoveCustomSite: (QuickSiteShortcut) -> Unit,
  onRestoreDefaultSites: () -> Unit = {},
  onHistoryItemClick: (BrowserHistoryItem) -> Unit,
  onRemoveHistoryItem: (BrowserHistoryItem) -> Unit,
  onOpenAllHistory: () -> Unit,
) {
  val quickSiteRows = remember(quickSites) { quickSites.chunked(2) }
  val recentHistory = remember(historyItems) { historyItems.take(5) }
  val context = LocalContext.current
  val copiedMsg = stringResource(R.string.snackbar_link_copied)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "capture_filter") {
      BrowserCaptureFilterSelector(
        selectedFilter = captureFilter,
        onFilterSelected = onCaptureFilterSelected,
      )
    }

    item(key = "quick_sites_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.browser_quick_sites_title),
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = stringResource(R.string.browser_quick_sites_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
          onClick = onAddSiteClick,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.browser_add_site),
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }

    if (quickSites.isEmpty()) {
      item(key = "quick_sites_empty") {
        TextButton(onClick = onRestoreDefaultSites) {
          Text(stringResource(R.string.browser_restore_sites))
        }
      }
    }

    items(quickSiteRows, key = { row -> "qs_${row.first().url}" }) { rowSites ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        for (site in rowSites) {
          var showSiteMenu by remember(site.url) { mutableStateOf(false) }
          Card(
            modifier = Modifier.weight(1f).clickable { onSiteClick(site) },
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = site.name,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Box {
                  IconButton(
                    onClick = { showSiteMenu = true },
                    modifier = Modifier.size(24.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.MoreVert,
                      contentDescription = stringResource(R.string.action_more_options),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  DropdownMenu(
                    expanded = showSiteMenu,
                    onDismissRequest = { showSiteMenu = false },
                  ) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_open)) },
                      onClick = {
                        showSiteMenu = false
                        onSiteClick(site)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_edit)) },
                      onClick = {
                        showSiteMenu = false
                        onEditQuickSite(site)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_copy_link)) },
                      onClick = {
                        showSiteMenu = false
                        copyToClipboard(context, site.url)
                        android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_remove)) },
                      onClick = {
                        showSiteMenu = false
                        onRemoveCustomSite(site)
                      },
                    )
                  }
                }
              }
              Text(
                text = site.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        if (rowSites.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }

    if (recentHistory.isNotEmpty()) {
      item(key = "recent_history_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.browser_recent_history),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = onOpenAllHistory,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
          ) {
            Text(stringResource(R.string.browser_view_all, historyItems.size))
          }
        }
      }

      items(recentHistory, key = { item -> "recent_${item.url}" }) { item ->
        HistoryItemRow(
          item = item,
          onClick = { onHistoryItemClick(item) },
          onRemove = { onRemoveHistoryItem(item) },
        )
      }
    }
  }
}


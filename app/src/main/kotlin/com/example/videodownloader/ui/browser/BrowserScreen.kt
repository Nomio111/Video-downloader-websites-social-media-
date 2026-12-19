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
                  onShowMessage("Unsupported download link (supported: video, GIF, audio/MP3/M4B, EPUB, PDF, FB2, CBZ)")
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

@Composable
private fun AddQuickSiteDialog(
  initialName: String,
  initialUrl: String,
  onConfirm: (name: String, url: String) -> Boolean,
  onDismiss: () -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var url by remember(initialUrl) { mutableStateOf(initialUrl) }
  var showUrlError by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.browser_add_quick_site_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = url,
          onValueChange = {
            url = it
            showUrlError = false
          },
          label = { Text(stringResource(R.string.browser_website_url_label)) },
          placeholder = { Text("https://example.com") },
          singleLine = true,
          isError = showUrlError,
          supportingText =
            if (showUrlError) {
              { Text(stringResource(R.string.browser_website_url_error)) }
            } else {
              null
            },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.browser_site_name_label)) },
          placeholder = { Text(stringResource(R.string.browser_site_name_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (!onConfirm(name, url)) {
            showUrlError = true
          }
        },
      ) {
        Text(stringResource(R.string.action_add))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedWebView(
  webViewHolder: BrowserWebViewHolder,
  pendingNavigationUrl: String?,
  pendingNavigationReferer: String?,
  isDesktopMode: Boolean,
  isDarkModeEnabled: Boolean,
  onPendingNavigationConsumed: () -> Unit,
  onPageStarted: (String?) -> Unit,
  onPageFinished: (String?, Boolean, Boolean) -> Unit,
  onNavigationHistoryChanged: (String?, Boolean, Boolean) -> Unit,
  onTitleChanged: (String?) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onNetworkRequest: (String, String?, Map<String, String>) -> Unit,
  shouldBlockSubresource: (String) -> Boolean,
  shouldBlockNavigation: (String) -> Boolean,
  onAdRedirectBlocked: (String) -> Unit,
  onPopupBlocked: (String?) -> Unit,
  onFullscreenChanged: (Boolean) -> Unit,
  onFileDownloadTriggered: (String, String?, String?, String?, Long) -> Unit,
) {
  webViewHolder.callbacks.apply {
    this.onPageStarted = onPageStarted
    this.onPageFinished = onPageFinished
    this.onNavigationHistoryChanged = onNavigationHistoryChanged
    this.onTitleChanged = onTitleChanged
    this.onProgressChanged = onProgressChanged
    this.onNetworkRequest = onNetworkRequest
    this.shouldBlockSubresource = shouldBlockSubresource
    this.shouldBlockNavigation = shouldBlockNavigation
    this.onAdRedirectBlocked = onAdRedirectBlocked
    this.onPopupBlocked = onPopupBlocked
    this.onFullscreenChanged = onFullscreenChanged
    this.onFileDownloadTriggered = onFileDownloadTriggered
  }

  AndroidView(
    modifier = Modifier.fillMaxSize(),
    factory = { context ->
      val rootContainer = FrameLayout(context)
      webViewHolder.currentRootContainer = rootContainer
      val existing = webViewHolder.webView
      val webView =
        if (existing != null) {
          (existing.parent as? ViewGroup)?.removeView(existing)
          existing.onResume()
          existing
        } else {
          createConfiguredWebView(
            context = context,
            holder = webViewHolder,
            isDesktopMode = isDesktopMode,
            isDarkModeEnabled = isDarkModeEnabled,
          ).also { created ->
            webViewHolder.webView = created
          }
        }

      applyWebViewDarkMode(webView, isDarkModeEnabled)
      rootContainer.addView(
        webView,
        FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.MATCH_PARENT,
          FrameLayout.LayoutParams.MATCH_PARENT,
        ),
      )
      rootContainer
    },
    update = {
      val webView = webViewHolder.webView ?: return@AndroidView
      val desiredUa = webViewHolder.effectiveUserAgent(isDesktopMode)
      if (desiredUa.isNotBlank() && webView.settings.userAgentString != desiredUa) {
        webView.settings.userAgentString = desiredUa
      }
      applyWebViewDarkMode(webView, isDarkModeEnabled)
      if (!pendingNavigationUrl.isNullOrBlank()) {
        val ref = pendingNavigationReferer?.takeIf { it.isNotBlank() }
        if (ref != null) {
          webView.loadUrl(pendingNavigationUrl, mapOf("Referer" to ref))
        } else {
          webView.loadUrl(pendingNavigationUrl)
        }
        onPendingNavigationConsumed()
      }
    },
    onRelease = { rootContainer ->
      webViewHolder.pause()
      if (webViewHolder.currentRootContainer === rootContainer) {
        webViewHolder.currentRootContainer = null
      }
      rootContainer.removeAllViews()
    },
  )
}

private fun applyWebViewDarkMode(webView: WebView, enabled: Boolean) {
  runCatching {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
      WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enabled)
    } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
      @Suppress("DEPRECATION")
      WebSettingsCompat.setForceDark(
        webView.settings,
        if (enabled) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF,
      )
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
  context: Context,
  holder: BrowserWebViewHolder,
  isDesktopMode: Boolean,
  isDarkModeEnabled: Boolean,
): WebView {
  val rawDefaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault("")
  val cleanMobileUa = rawDefaultUa.replace("; wv)", ")").replace("; wv;", ";")
  holder.mobileUserAgent = cleanMobileUa

  return WebView(context).apply {
    val webView = this
    settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      useWideViewPort = true
      loadWithOverviewMode = true
      builtInZoomControls = true
      displayZoomControls = false
      mediaPlaybackRequiresUserGesture = true
      mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
      setSupportMultipleWindows(true)
      javaScriptCanOpenWindowsAutomatically = false
      val targetUa = holder.effectiveUserAgent(isDesktopMode)
      if (targetUa.isNotBlank()) {
        userAgentString = targetUa
      }
    }
    applyWebViewDarkMode(webView, isDarkModeEnabled)

    CookieManager.getInstance().apply {
      setAcceptCookie(true)
      setAcceptThirdPartyCookies(webView, true)
    }

    webViewClient =
      object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
          view: WebView?,
          request: WebResourceRequest?,
        ): Boolean {
          val url = request?.url?.toString() ?: return false
          val scheme = request.url?.scheme?.lowercase()
          if (scheme == "http" || scheme == "https") {
            if (request.isForMainFrame && holder.callbacks.shouldBlockNavigation(url)) {
              holder.callbacks.onAdRedirectBlocked(url)
              return true
            }
            return false
          }
          if (url.startsWith("intent://", ignoreCase = true)) {
            val fallback =
              Regex("""S\.browser_fallback_url=([^;]+)""")
                .find(url)
                ?.groupValues
                ?.getOrNull(1)
                ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            val safeFallback = UrlParser.extractUrl(fallback)
            if (safeFallback != null && !holder.callbacks.shouldBlockNavigation(safeFallback)) {
              view?.loadUrl(safeFallback)
            }
          }
          return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
          super.onPageStarted(view, url, favicon)
          holder.callbacks.onPageStarted(url)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          holder.callbacks.onPageFinished(url, view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
          super.doUpdateVisitedHistory(view, url, isReload)
          holder.callbacks.onNavigationHistoryChanged(url, view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun shouldInterceptRequest(
          view: WebView?,
          request: WebResourceRequest?,
        ): WebResourceResponse? {
          if (request == null) return null
          val url = request.url.toString()
          if (!request.isForMainFrame && holder.callbacks.shouldBlockSubresource(url)) {
            return emptyAdBlockResponse()
          }
          holder.callbacks.onNetworkRequest(
            url,
            request.method,
            request.requestHeaders.orEmpty(),
          )
          return null
        }
      }

    webChromeClient =
      object : WebChromeClient() {
        override fun onReceivedTitle(view: WebView?, title: String?) {
          holder.callbacks.onTitleChanged(title)
        }

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          holder.callbacks.onProgressChanged(newProgress)
        }

        override fun onCreateWindow(
          view: WebView?,
          isDialog: Boolean,
          isUserGesture: Boolean,
          resultMsg: android.os.Message?,
        ): Boolean {
          if (isUserGesture) {
            val extraUrl = view?.hitTestResult?.extra
            if (!extraUrl.isNullOrBlank()) {
              holder.callbacks.onPopupBlocked(extraUrl)
            }
          }
          return false
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
          if (view == null) return
          if (holder.currentCustomView != null) {
            callback?.onCustomViewHidden()
            return
          }
          val container = holder.currentRootContainer ?: return
          holder.currentCustomView = view
          holder.customViewCallback = callback
          container.addView(
            view,
            FrameLayout.LayoutParams(
              FrameLayout.LayoutParams.MATCH_PARENT,
              FrameLayout.LayoutParams.MATCH_PARENT,
            ),
          )
          holder.callbacks.onFullscreenChanged(true)
        }

        override fun onHideCustomView() {
          val custom = holder.currentCustomView
          if (custom != null) {
            (custom.parent as? ViewGroup)?.removeView(custom)
            holder.currentCustomView = null
          }
          holder.customViewCallback?.onCustomViewHidden()
          holder.customViewCallback = null
          holder.callbacks.onFullscreenChanged(false)
        }
      }

    setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
      if (!url.isNullOrBlank()) {
        holder.callbacks.onFileDownloadTriggered(url, userAgent, contentDisposition, mimeType, contentLength)
      }
    }
  }
}

/**
 * Expandable chip control letting users choose which media categories the browser should capture.
 */
@Composable
internal fun BrowserCaptureFilterSelector(
  selectedFilter: BrowserCaptureFilter,
  onFilterSelected: (BrowserCaptureFilter) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by rememberSaveable { mutableStateOf(false) }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ExpandableToggleChip(
        label = stringResource(R.string.browser_capture_chip, selectedFilter.localizedLabel()),
        selected = true,
        expanded = expanded,
        onClick = { expanded = !expanded },
        contentDescription =
          if (expanded) "Hide capture filter options" else "Show capture filter options",
      )
      Text(
        text = selectedFilter.localizedDescription(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }

    ExpandableOptionsFlowRow(visible = expanded) {
      BrowserCaptureFilter.entries.forEach { filter ->
        FilterChip(
          selected = selectedFilter == filter,
          onClick = { onFilterSelected(filter) },
          label = { Text(filter.localizedLabel()) },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DetectedVideosSheet(
  currentUrl: String?,
  pageTitle: String?,
  isProbingMedia: Boolean,
  detectedMedia: List<DetectedMedia>,
  suspectedAds: List<SuspectedAdMedia>,
  detectedEmbeds: List<DetectedEmbedFrame>,
  captureFilter: BrowserCaptureFilter,
  onCaptureFilterSelected: (BrowserCaptureFilter) -> Unit,
  selectedQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onRescan: () -> Unit,
  onClearDetected: () -> Unit,
  onOpenEmbedFrame: (String) -> Unit,
  onDownloadDetected: (DetectedMedia, DownloadTimeRange?) -> Unit,
  onDownloadAllAudio: (List<DetectedMedia>) -> Unit,
  onDownloadAllGifs: (List<DetectedMedia>) -> Unit,
  onDownloadPageWithYtDlp: (String, DownloadTimeRange?) -> Unit,
  onCopyUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var adsExpanded by remember(detectedMedia.isEmpty()) {
    mutableStateOf(detectedMedia.isEmpty())
  }
  var cutEnabled by remember { mutableStateOf(false) }
  var cutStart by remember { mutableStateOf("") }
  var cutEnd by remember { mutableStateOf("") }
  var cutError by remember { mutableStateOf<String?>(null) }
  var moreQualitiesExpanded by rememberSaveable { mutableStateOf(false) }

  val cutEmptyErrorMsg = stringResource(R.string.browser_cut_empty_error)
  fun resolveTimeRange(): Pair<Boolean, DownloadTimeRange?> {
    if (!cutEnabled) return true to null
    return when (val parsed = TimeRangeParser.parse(cutStart, cutEnd)) {
      TimeRangeParseResult.Empty -> {
        cutError = cutEmptyErrorMsg
        false to null
      }
      is TimeRangeParseResult.Error -> {
        cutError = parsed.message
        false to null
      }
      is TimeRangeParseResult.Valid -> {
        cutError = null
        true to parsed.range
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val hasDocs = detectedMedia.any { it.type == DetectedMediaType.DOCUMENT }
        val hasAudio = detectedMedia.any { it.type == DetectedMediaType.AUDIO }
        val hasGifs = detectedMedia.any { it.type == DetectedMediaType.GIF }
        val hasVideos =
          detectedMedia.any {
            it.type != DetectedMediaType.DOCUMENT &&
              it.type != DetectedMediaType.AUDIO &&
              it.type != DetectedMediaType.GIF
          }
        val sheetTitle =
          when {
            detectedMedia.isNotEmpty() && hasDocs && !hasVideos && !hasAudio && !hasGifs ->
              stringResource(R.string.browser_sheet_books, detectedMedia.size)
            detectedMedia.isNotEmpty() && hasAudio && !hasVideos && !hasDocs && !hasGifs ->
              stringResource(R.string.browser_sheet_audio, detectedMedia.size)
            detectedMedia.isNotEmpty() && hasGifs && !hasVideos && !hasDocs && !hasAudio ->
              stringResource(R.string.browser_sheet_gifs, detectedMedia.size)
            detectedMedia.isNotEmpty() && (hasDocs || hasAudio || hasGifs) ->
              stringResource(R.string.browser_sheet_media, detectedMedia.size)
            else -> stringResource(R.string.browser_sheet_videos, detectedMedia.size)
          }
        Text(
          text = sheetTitle,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        if (isProbingMedia) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(6.dp))
        }
        TextButton(onClick = onRescan) { Text(stringResource(R.string.action_rescan)) }
        if (detectedMedia.isNotEmpty() || suspectedAds.isNotEmpty()) {
          TextButton(onClick = onClearDetected) { Text(stringResource(R.string.action_clear)) }
        }
      }

      BrowserCaptureFilterSelector(
        selectedFilter = captureFilter,
        onFilterSelected = onCaptureFilterSelected,
      )

      val moreQualityLabel =
        if (selectedQuality.isAudioOnly || selectedQuality.isGif) {
          stringResource(R.string.action_more)
        } else {
          stringResource(R.string.action_more_selected, selectedQuality.localizedLabel())
        }
      ScrollableChipRow {
        FilterChip(
          selected = selectedQuality == VideoQuality.AUDIO,
          onClick = { onQualitySelected(VideoQuality.AUDIO) },
          label = { Text(VideoQuality.AUDIO.localizedLabel(), maxLines = 1, softWrap = false) },
        )
        FilterChip(
          selected = selectedQuality == VideoQuality.GIF,
          onClick = { onQualitySelected(VideoQuality.GIF) },
          label = { Text(VideoQuality.GIF.localizedLabel(), maxLines = 1, softWrap = false) },
        )
        ExpandableToggleChip(
          label = moreQualityLabel,
          selected = !selectedQuality.isAudioOnly && !selectedQuality.isGif,
          expanded = moreQualitiesExpanded,
          onClick = { moreQualitiesExpanded = !moreQualitiesExpanded },
          contentDescription =
            if (moreQualitiesExpanded) "Hide video qualities" else "Show video qualities",
        )
        FilterChip(
          selected = cutEnabled,
          onClick = {
            cutEnabled = !cutEnabled
            cutError = null
          },
          leadingIcon = {
            Icon(
              Icons.Default.ContentCut,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text(stringResource(R.string.label_cut_fragment), maxLines = 1, softWrap = false) },
        )
      }

      ExpandableOptionsFlowRow(visible = moreQualitiesExpanded) {
        VideoQuality.entries
          .filterNot { it.isAudioOnly || it.isGif }
          .forEach { quality ->
            FilterChip(
              selected = selectedQuality == quality,
              onClick = {
                onQualitySelected(quality)
                moreQualitiesExpanded = false
              },
              label = { Text(quality.localizedLabel()) },
            )
          }
      }

      if (selectedQuality.isAudioOnly) {
        ScrollableChipRow {
          AudioFormat.entries.forEach { format ->
            FilterChip(
              selected = selectedAudioFormat == format,
              onClick = { onAudioFormatSelected(format) },
              label = { Text(stringResource(R.string.format_chip_label, format.label), maxLines = 1, softWrap = false) },
            )
          }
        }
      }

      if (cutEnabled) {
        val sheetFocusManager = LocalFocusManager.current
        val parseResult = remember(cutStart, cutEnd) { TimeRangeParser.parse(cutStart, cutEnd) }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = cutStart,
            onValueChange = {
              cutStart = it
              cutError = null
            },
            label = {
              Text(
                text = stringResource(R.string.time_from_label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            placeholder = {
              Text(
                text = "01:20",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            isError = cutError != null || parseResult is TimeRangeParseResult.Error,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = cutEnd,
            onValueChange = {
              cutEnd = it
              cutError = null
            },
            label = {
              Text(
                text = stringResource(R.string.time_to_label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            placeholder = {
              Text(
                text = "03:45",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { sheetFocusManager.clearFocus() }),
            isError = cutError != null || parseResult is TimeRangeParseResult.Error,
            modifier = Modifier.weight(1f),
          )
        }
        val statusText =
          cutError
            ?: when (parseResult) {
              TimeRangeParseResult.Empty -> stringResource(R.string.browser_time_hint)
              is TimeRangeParseResult.Error -> parseResult.message
              is TimeRangeParseResult.Valid ->
                stringResource(R.string.browser_clip_label, parseResult.range.displayLabel())
            }
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodySmall,
          color =
            if (cutError != null || parseResult is TimeRangeParseResult.Error) {
              MaterialTheme.colorScheme.error
            } else if (parseResult is TimeRangeParseResult.Valid) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
      } else if (!selectedQuality.isAudioOnly &&
        !selectedQuality.isGif &&
        QualityAdvisor.hasSingleStreamWarning(detectedMedia, selectedQuality)
      ) {
        Text(
          text = stringResource(R.string.browser_single_stream_warn),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      val audioItems = remember(detectedMedia) {
        detectedMedia.filter { it.type == DetectedMediaType.AUDIO }
      }
      if (audioItems.size >= 2) {
        FilledTonalButton(
          onClick = { onDownloadAllAudio(audioItems) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_download_all_audio, audioItems.size))
        }
      }
      val gifItems = remember(detectedMedia) {
        detectedMedia.filter { it.type == DetectedMediaType.GIF }
      }
      if (gifItems.size >= 2) {
        FilledTonalButton(
          onClick = { onDownloadAllGifs(gifItems) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_download_all_gifs, gifItems.size))
        }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = if (cutEnabled) 250.dp else 340.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (detectedMedia.isEmpty() && suspectedAds.isEmpty()) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              val emptyHint =
                when (captureFilter) {
                  BrowserCaptureFilter.VIDEO -> stringResource(R.string.browser_empty_video)
                  BrowserCaptureFilter.GIFS -> stringResource(R.string.browser_empty_gifs)
                  BrowserCaptureFilter.AUDIO -> stringResource(R.string.browser_empty_audio)
                  BrowserCaptureFilter.BOOKS -> stringResource(R.string.browser_empty_books)
                  BrowserCaptureFilter.ALL -> stringResource(R.string.browser_empty_all)
                }
              Text(
                text = emptyHint,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        } else {
          items(detectedMedia, key = { it.url }) { media ->
            DetectedMediaCard(
              media = media,
              selectedQuality = selectedQuality,
              warningReasons = emptyList(),
              onDownload = {
                val (valid, range) = resolveTimeRange()
                if (valid) onDownloadDetected(media, range)
              },
              onCopy = { onCopyUrl(media.url) },
            )
          }
        }

        if (suspectedAds.isNotEmpty()) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth().clickable { adsExpanded = !adsExpanded },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(R.string.browser_possible_ads, suspectedAds.size),
                  style = MaterialTheme.typography.titleSmall,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector =
                    if (adsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                  contentDescription = if (adsExpanded) "Collapse" else "Expand",
                )
              }
            }
          }

          if (adsExpanded) {
            items(suspectedAds, key = { "ad_${it.media.url}" }) { suspected ->
              DetectedMediaCard(
                media = suspected.media,
                selectedQuality = selectedQuality,
                warningReasons = suspected.reasons,
                onDownload = {
                  val (valid, range) = resolveTimeRange()
                  if (valid) onDownloadDetected(suspected.media, range)
                },
                onCopy = { onCopyUrl(suspected.media.url) },
              )
            }
          }
        }

        if (detectedEmbeds.isNotEmpty()) {
          items(detectedEmbeds, key = { "embed_${it.url}" }) { embed ->
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text =
                    listOfNotNull("Embedded player (iframe)", embed.hostLabel, embed.dimensionsLabel)
                      .joinToString(" • "),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = embed.url,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = {
                      val (valid, range) = resolveTimeRange()
                      if (valid) onDownloadPageWithYtDlp(embed.url, range)
                    },
                    modifier = Modifier.weight(1f),
                  ) {
                    Text(stringResource(R.string.browser_download_ytdlp))
                  }
                  OutlinedButton(
                    onClick = { onOpenEmbedFrame(embed.url) },
                  ) {
                    Text(stringResource(R.string.browser_open_frame))
                  }
                }
              }
            }
          }
        }

        if (!currentUrl.isNullOrBlank()) {
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.browser_extract_full_page),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = pageTitle?.takeIf { it.isNotBlank() } ?: currentUrl,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = stringResource(R.string.browser_ytdlp_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                  onClick = {
                    val (valid, range) = resolveTimeRange()
                    if (valid) onDownloadPageWithYtDlp(currentUrl, range)
                  },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.browser_download_page_ytdlp))
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun DetectedMediaCard(
  media: DetectedMedia,
  selectedQuality: VideoQuality,
  warningReasons: List<String>,
  onDownload: () -> Unit,
  onCopy: () -> Unit,
) {
  val qualityNotice = remember(media, selectedQuality) {
    QualityAdvisor.evaluate(media, selectedQuality)
  }
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors =
      if (warningReasons.isNotEmpty()) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
      } else {
        CardDefaults.cardColors()
      },
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (media.type == DetectedMediaType.VIDEO || media.type == DetectedMediaType.HLS || media.type == DetectedMediaType.DASH || media.type == DetectedMediaType.GIF) {
        DetectedMediaThumbnailRow(media = media)
      }
      if (warningReasons.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = warningReasons.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val isDocument = media.type == DetectedMediaType.DOCUMENT
        val isAudio = media.type == DetectedMediaType.AUDIO
        val isGif = media.type == DetectedMediaType.GIF
        val badgeText =
          if (isDocument || isAudio) {
            media.extensionHint?.uppercase()?.takeIf { it.isNotBlank() } ?: media.type.badge
          } else {
            media.type.badge
          }
        Surface(
          color =
            if (media.isDrmProtected) {
              MaterialTheme.colorScheme.errorContainer
            } else if (isDocument || isAudio || isGif) {
              MaterialTheme.colorScheme.secondaryContainer
            } else {
              MaterialTheme.colorScheme.primaryContainer
            },
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = if (media.isDrmProtected) "$badgeText • DRM" else badgeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              if (media.isDrmProtected) {
                MaterialTheme.colorScheme.onErrorContainer
              } else if (isDocument || isAudio || isGif) {
                MaterialTheme.colorScheme.onSecondaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        val metaParts =
          listOfNotNull(
            media.qualityLabel,
            media.fileSizeBytes?.let(::formatFileSize),
            media.durationSeconds?.let(::formatDurationSeconds),
            media.host,
          ).joinToString(" • ")
        Text(
          text = metaParts,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text = media.title ?: media.fileName,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = media.url,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      qualityNotice?.let { notice ->
        Surface(
          color =
            if (notice.isWarning) {
              MaterialTheme.colorScheme.tertiaryContainer
            } else {
              MaterialTheme.colorScheme.secondaryContainer
            },
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = notice.message,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (notice.isWarning) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onSecondaryContainer
              },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      media.isDrmProtected.takeIf { it }?.let {
        Text(
          text = stringResource(R.string.browser_drm_warning),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_download))
        }
        OutlinedButton(onClick = onCopy) {
          Icon(
            Icons.Default.ContentCopy,
            contentDescription = "Copy link",
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

private fun collectBrowserCookies(vararg urls: String?): Map<String, String> {
  val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return emptyMap()
  val cookiesMap = linkedMapOf<String, String>()
  urls
    .asSequence()
    .filterNotNull()
    .flatMap { NetscapeCookieFormatter.cookieLookupUrls(it).asSequence() }
    .distinct()
    .forEach { lookupUrl ->
      cookieManager.getCookie(lookupUrl)?.takeIf { it.isNotBlank() }?.let { raw ->
        cookiesMap[lookupUrl] = raw
      }
    }
  return cookiesMap
}

private fun buildDetectedDownloadOptions(
  media: DetectedMedia,
  fallbackTitle: String?,
  fallbackUserAgent: String,
  quality: VideoQuality,
  audioFormat: AudioFormat,
  audioBitrate: AudioBitrate = AudioBitrate.AUTO,
  includeSubtitles: Boolean,
  audioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  subtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  timeRange: DownloadTimeRange?,
  removeSponsors: Boolean = false,
  embedAudioMetadata: Boolean = true,
  embedLyrics: Boolean = true,
): DownloadRequestOptions {
  val isDocument = media.type == DetectedMediaType.DOCUMENT
  val isAudio = media.type == DetectedMediaType.AUDIO
  val isGif = media.type == DetectedMediaType.GIF
  val cookiesMap = collectBrowserCookies(media.url, media.pageUrl, media.referer)
  val resolvedTitle =
    if (isDocument || isAudio || isGif) {
      media.title?.takeIf { it.isNotBlank() }
        ?: media.fileName.substringBeforeLast('.').takeIf { it.isNotBlank() }
        ?: fallbackTitle
    } else {
      media.title ?: fallbackTitle
    }

  return DownloadRequestOptions(
    url = media.url,
    quality =
      when {
        isDocument -> VideoQuality.BEST
        isAudio -> VideoQuality.AUDIO
        isGif -> VideoQuality.GIF
        else -> quality
      },
    audioFormat = audioFormat,
    includeSubtitles = if (isDocument || isAudio || isGif) false else includeSubtitles,
    customTitle = resolvedTitle,
    pageUrl = media.pageUrl,
    headers =
      DownloadHttpHeaders(
        referer = media.referer ?: media.pageUrl,
        origin = media.origin,
        userAgent = media.userAgent ?: fallbackUserAgent.takeIf { it.isNotBlank() },
        cookiesByUrl = cookiesMap,
      ),
    allowDirectFallback = isDocument || isAudio || isGif || media.isDirectVideoFile,
    timeRange = if (isDocument || isAudio || isGif) null else timeRange,
    removeSponsors = if (isDocument || isAudio || isGif) false else removeSponsors,
    embedAudioMetadata = if (isAudio || isGif || isDocument) false else embedAudioMetadata,
    audioBitrate = audioBitrate,
    embedLyrics = if (isAudio || isGif || isDocument) false else embedLyrics,
    documentExtension = if (isDocument) media.extensionHint else null,
    isDirectAudioFile = isAudio,
    isDirectGifFile = isGif,
    origin = DownloadOrigin.BROWSER,
    audioLanguage = if (isDocument || isGif) MediaLanguagePreference.AUTO else audioLanguage,
    subtitleLanguage = if (isDocument || isAudio || isGif) MediaLanguagePreference.AUTO else subtitleLanguage,
  )
}

private fun buildPageYtDlpOptions(
  pageUrl: String,
  parentPageUrl: String? = null,
  fallbackTitle: String? = null,
  userAgent: String,
  quality: VideoQuality,
  audioFormat: AudioFormat,
  audioBitrate: AudioBitrate = AudioBitrate.AUTO,
  includeSubtitles: Boolean,
  audioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  subtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  timeRange: DownloadTimeRange?,
  removeSponsors: Boolean = false,
  embedAudioMetadata: Boolean = true,
  embedLyrics: Boolean = true,
): DownloadRequestOptions {
  val isEmbed = !parentPageUrl.isNullOrBlank() && parentPageUrl != pageUrl
  val cookiesMap =
    if (isEmbed) {
      collectBrowserCookies(pageUrl, parentPageUrl)
    } else {
      collectBrowserCookies(pageUrl)
    }
  val headers =
    DownloadFormatGuard.resolveEmbedHeaders(
      embedUrl = pageUrl,
      parentPageUrl = if (isEmbed) parentPageUrl else pageUrl,
      userAgent = userAgent,
      cookiesByUrl = cookiesMap,
    )
  return DownloadRequestOptions(
    url = pageUrl,
    quality = quality,
    audioFormat = audioFormat,
    includeSubtitles = includeSubtitles,
    customTitle = if (isEmbed) fallbackTitle?.takeIf { it.isNotBlank() } else null,
    pageUrl = pageUrl,
    headers = headers,
    allowDirectFallback = DownloadFormatGuard.isDirectVideoStreamUrl(pageUrl),
    timeRange = timeRange,
    removeSponsors = removeSponsors,
    embedAudioMetadata = embedAudioMetadata,
    audioBitrate = audioBitrate,
    embedLyrics = embedLyrics,
    origin = DownloadOrigin.BROWSER,
    audioLanguage = audioLanguage,
    subtitleLanguage = subtitleLanguage,
  )
}

private fun formatDurationSeconds(totalSeconds: Int): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  val seconds = totalSeconds % 60
  return if (hours > 0) {
    String.format("%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format("%02d:%02d", minutes, seconds)
  }
}

private fun copyToClipboard(context: Context, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText("Video link", text))
}

@Composable
private fun HistoryItemRow(
  item: BrowserHistoryItem,
  onClick: () -> Unit,
  onRemove: () -> Unit,
) {
  val host = remember(item.url) { formatHistoryHost(item.url) }
  val timestamp = remember(item.visitedAtMs) { formatHistoryTime(item.visitedAtMs) }
  val subtitle =
    if (timestamp.isNotEmpty() && host.isNotEmpty()) {
      "$host • $timestamp"
    } else {
      host.ifEmpty { item.url }
    }

  Card(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Default.History,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onRemove,
        modifier = Modifier.size(28.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Remove ${item.title}",
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserHistorySheet(
  historyItems: List<BrowserHistoryItem>,
  onItemClick: (BrowserHistoryItem) -> Unit,
  onRemoveItem: (BrowserHistoryItem) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val filteredItems =
    remember(historyItems, query) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) {
        historyItems
      } else {
        historyItems.filter {
          it.title.contains(trimmed, ignoreCase = true) ||
            it.url.contains(trimmed, ignoreCase = true)
        }
      }
    }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.browser_history_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              if (historyItems.isEmpty()) {
                stringResource(R.string.browser_history_empty_sub)
              } else {
                stringResource(R.string.browser_history_saved_count, historyItems.size)
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (historyItems.isNotEmpty()) {
          TextButton(onClick = onClearAll) { Text(stringResource(R.string.action_clear_all)) }
        }
      }

      if (historyItems.isNotEmpty()) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          placeholder = {
            Text(
              text = stringResource(R.string.browser_history_search_hint),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon =
            if (query.isNotEmpty()) {
              {
                IconButton(onClick = { query = "" }) {
                  Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                }
              }
            } else {
              null
            },
        )
      }

      if (filteredItems.isEmpty()) {
        Text(
          text =
            if (historyItems.isEmpty()) {
              stringResource(R.string.browser_history_empty)
            } else {
              stringResource(R.string.browser_history_no_match, query)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(filteredItems, key = { it.url }) { item ->
            HistoryItemRow(
              item = item,
              onClick = { onItemClick(item) },
              onRemove = { onRemoveItem(item) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ClearBrowserDataDialog(
  onConfirm: (alsoClearHistory: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var alsoClearHistory by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.browser_clear_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.browser_clear_dialog_body),
          style = MaterialTheme.typography.bodyMedium,
        )
        Row(
          modifier = Modifier.fillMaxWidth().clickable { alsoClearHistory = !alsoClearHistory },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Checkbox(
            checked = alsoClearHistory,
            onCheckedChange = { alsoClearHistory = it },
          )
          Text(
            text = stringResource(R.string.browser_clear_dialog_history),
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(alsoClearHistory) }) {
        Text(stringResource(R.string.action_clear))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

private fun emptyAdBlockResponse(): WebResourceResponse =
  WebResourceResponse(
    "text/plain",
    "utf-8",
    200,
    "OK",
    emptyMap(),
    ByteArrayInputStream(ByteArray(0)),
  )

private fun clearWebViewCookiesAndCache(
  context: Context,
  webViewHolder: BrowserWebViewHolder,
  clearBackForwardHistory: Boolean,
) {
  runCatching {
    CookieManager.getInstance().apply {
      removeAllCookies(null)
      removeSessionCookies(null)
      flush()
    }
  }
  runCatching { WebStorage.getInstance().deleteAllData() }

  val existing = webViewHolder.webView
  if (existing != null) {
    existing.clearCache(true)
    existing.clearFormData()
    if (clearBackForwardHistory) {
      existing.clearHistory()
    }
  } else {
    runCatching {
      WebView(context).apply {
        clearCache(true)
        clearFormData()
        if (clearBackForwardHistory) {
          clearHistory()
        }
        destroy()
      }
    }
  }
}

private fun formatHistoryHost(url: String): String =
  runCatching { URI(url).host?.removePrefix("www.") }.getOrNull().orEmpty()

private fun formatHistoryTime(visitedAtMs: Long): String {
  if (visitedAtMs <= 0L) return ""
  return runCatching {
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(visitedAtMs))
  }.getOrDefault("")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTabsSheet(
  tabs: List<BrowserTabEntry>,
  activeTabId: String,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onNewTab: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.browser_menu_tabs, tabs.size),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        FilledTonalButton(onClick = onNewTab) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_new_tab))
        }
      }
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(tabs, key = { it.id }) { tab ->
          val isActive = tab.id == activeTabId
          val displayTitle =
            tab.title?.takeIf { it.isNotBlank() }
              ?: tab.url?.let(::formatHistoryHost)?.takeIf { it.isNotBlank() }
              ?: stringResource(R.string.browser_new_tab)
          Card(
            modifier = Modifier.fillMaxWidth().clickable { onSelectTab(tab.id) },
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceVariant
                  },
              ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = displayTitle,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                tab.url?.let { u ->
                  Text(
                    text = u,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              IconButton(onClick = { onCloseTab(tab.id) }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun DetectedMediaThumbnailRow(media: DetectedMedia) {
  val thumbnail by
    produceState<Bitmap?>(
      initialValue = AndroidVideoMetadataExtractor.getCachedThumbnail(media.url),
      key1 = media.url,
    ) {
      if (value == null) {
        val cookie = runCatching { CookieManager.getInstance().getCookie(media.url) }.getOrNull()
        value = AndroidVideoMetadataExtractor.extractThumbnail(media, cookie)
      }
    }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(112.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = thumbnail
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = media.title ?: media.fileName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Default.PlayArrow,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.size(34.dp),
      )
    }
    media.qualityLabel?.let { quality ->
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomStart)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = quality,
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
    media.durationSeconds?.let { duration ->
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = formatDurationSeconds(duration),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
  }
}

@Composable
private fun BlockedDomainsDialog(
  domains: List<String>,
  onAddDomain: (String) -> Boolean,
  onRemoveDomain: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var input by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.browser_dialog_blocked_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.browser_dialog_blocked_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text(stringResource(R.string.browser_blocked_input_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          FilledTonalButton(
            onClick = {
              if (onAddDomain(input)) {
                input = ""
              }
            },
            enabled = input.isNotBlank(),
          ) {
            Text(stringResource(R.string.action_save))
          }
        }
        if (domains.isEmpty()) {
          Text(
            text = stringResource(R.string.browser_blocked_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            domains.forEach { domain ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = domain,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = { onRemoveDomain(domain) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}

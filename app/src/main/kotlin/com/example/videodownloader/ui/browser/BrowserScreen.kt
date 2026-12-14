package com.example.videodownloader.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DownloadHttpHeaders
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.QualityAdvisor
import com.example.videodownloader.data.QuickSiteShortcut
import com.example.videodownloader.data.SuspectedAdMedia
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatFileSize

private const val DESKTOP_USER_AGENT =
  "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/** Holds a reusable WebView instance across tab switches so page playback and streams stay intact. */
@Stable
class BrowserWebViewHolder {
  var webView: WebView? = null
    internal set
  var mobileUserAgent: String = ""
    internal set
  var currentCustomView: View? = null
    internal set
  var customViewCallback: WebChromeClient.CustomViewCallback? = null
    internal set

  fun effectiveUserAgent(isDesktopMode: Boolean): String =
    if (isDesktopMode) DESKTOP_USER_AGENT else mobileUserAgent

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
      webView?.let { view ->
        (view.parent as? ViewGroup)?.removeView(view)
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
  includeSubtitles: Boolean,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onShowMessage: (String) -> Unit,
  onExitBrowserToDownloads: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  var showDetectedSheet by remember { mutableStateOf(false) }
  var showAddSiteDialog by remember { mutableStateOf(false) }
  var addSiteInitialName by remember { mutableStateOf("") }
  var addSiteInitialUrl by remember { mutableStateOf("") }
  var isInFullscreenVideo by remember { mutableStateOf(false) }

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

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      BrowserToolbar(
        addressInput = state.addressBarInput,
        isLoading = state.isLoading,
        isOnStartPage = state.isOnStartPage,
        canGoBack = state.canGoBack,
        canGoForward = state.canGoForward,
        isDesktopMode = state.isDesktopMode,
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
        onClearDetected = viewModel::clearDetectedMedia,
        onAddCurrentToQuickSites = {
          addSiteInitialName = state.pageTitle.orEmpty()
          addSiteInitialUrl = state.currentUrl.orEmpty()
          showAddSiteDialog = true
        },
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
          onDismiss = viewModel::dismissBlockedPopup,
        )
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (state.isOnStartPage) {
          BrowserStartPage(
            quickSites = state.quickSites,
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
              onShowMessage("Removed ${site.name}")
            },
          )
        } else {
          EmbeddedWebView(
            webViewHolder = webViewHolder,
            pendingNavigationUrl = state.pendingNavigationUrl,
            isDesktopMode = state.isDesktopMode,
            onPendingNavigationConsumed = viewModel::consumePendingNavigation,
            onPageStarted = viewModel::onPageStarted,
            onPageFinished = { url, canBack, canFwd ->
              viewModel.onPageFinished(url, canBack, canFwd)
              runDomScan()
            },
            onNavigationHistoryChanged = viewModel::onNavigationHistoryChanged,
            onTitleChanged = viewModel::onPageTitleChanged,
            onProgressChanged = viewModel::onProgressChanged,
            onNetworkRequest = viewModel::onNetworkRequestCaptured,
            onPopupBlocked = viewModel::onPopupBlocked,
            onFullscreenChanged = { isInFullscreenVideo = it },
          )
        }
      }
    }

    if (!state.isOnStartPage && !isInFullscreenVideo) {
      val count = state.detectedMedia.size
      val adsCount = state.suspectedAds.size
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
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        icon = {
          if (count == 0 && adsCount == 0 && state.isProbingMedia) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          } else {
            val badgeCount = if (count > 0) count else adsCount
            BadgedBox(
              badge = {
                if (badgeCount > 0) {
                  Badge { Text(badgeCount.toString()) }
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
              count > 0 -> "Videos ($count)"
              adsCount > 0 -> "Short / Ads ($adsCount)"
              state.isProbingMedia -> "Checking..."
              else -> "Download"
            },
          )
        },
      )
    }
  }

  if (showDetectedSheet) {
    DetectedVideosSheet(
      currentUrl = state.currentUrl,
      pageTitle = state.pageTitle,
      isProbingMedia = state.isProbingMedia,
      detectedMedia = state.detectedMedia,
      suspectedAds = state.suspectedAds,
      selectedQuality = selectedQuality,
      selectedAudioFormat = selectedAudioFormat,
      onQualitySelected = onQualitySelected,
      onAudioFormatSelected = onAudioFormatSelected,
      onRescan = { runDomScan() },
      onClearDetected = viewModel::clearDetectedMedia,
      onDownloadDetected = { media ->
        val options =
          buildDetectedDownloadOptions(
            media = media,
            fallbackTitle = state.pageTitle,
            fallbackUserAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            quality = selectedQuality,
            audioFormat = selectedAudioFormat,
            includeSubtitles = includeSubtitles,
          )
        onEnqueueDownload(options)
        showDetectedSheet = false
      },
      onDownloadPageWithYtDlp = { pageUrl ->
        val options =
          buildPageYtDlpOptions(
            pageUrl = pageUrl,
            userAgent = webViewHolder.effectiveUserAgent(state.isDesktopMode),
            quality = selectedQuality,
            audioFormat = selectedAudioFormat,
            includeSubtitles = includeSubtitles,
          )
        onEnqueueDownload(options)
        showDetectedSheet = false
      },
      onCopyUrl = { url ->
        copyToClipboard(context, url)
        onShowMessage("Video link copied")
      },
      onDismiss = { showDetectedSheet = false },
    )
  }

  if (showAddSiteDialog) {
    AddQuickSiteDialog(
      initialName = addSiteInitialName,
      initialUrl = addSiteInitialUrl,
      onConfirm = { name, url ->
        val added = viewModel.addCustomSite(name, url)
        if (added) {
          showAddSiteDialog = false
          onShowMessage("Site added to Quick sites")
        }
        added
      },
      onDismiss = { showAddSiteDialog = false },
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
  hasDetectedMedia: Boolean,
  onAddressChanged: (String) -> Unit,
  onSubmit: () -> Unit,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onHome: () -> Unit,
  onReloadOrStop: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onClearDetected: () -> Unit,
  onAddCurrentToQuickSites: () -> Unit,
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
            text = "Enter website URL or search...",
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
              text = { Text("Start page") },
              leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
              onClick = {
                showMenu = false
                onHome()
              },
            )
            DropdownMenuItem(
              text = { Text("Add to Quick sites") },
              leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
              onClick = {
                showMenu = false
                onAddCurrentToQuickSites()
              },
            )
            DropdownMenuItem(
              text = { Text("Forward") },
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
            text = { Text("Desktop site") },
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
          if (hasDetectedMedia) {
            DropdownMenuItem(
              text = { Text("Clear detected videos") },
              leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
              onClick = {
                showMenu = false
                onClearDetected()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BlockedPopupBanner(
  url: String,
  onOpen: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "Blocked popup: $url",
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onOpen) { Text("Open") }
      IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
        Icon(Icons.Default.Close, contentDescription = "Dismiss")
      }
    }
  }
}

@Composable
private fun BrowserStartPage(
  quickSites: List<QuickSiteShortcut>,
  onSiteClick: (QuickSiteShortcut) -> Unit,
  onAddSiteClick: () -> Unit,
  onRemoveCustomSite: (QuickSiteShortcut) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Quick sites",
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = "Open a site, press Play in the player, then tap Download.",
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
        Text("Add site")
      }
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(bottom = 16.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(quickSites, key = { it.url }) { site ->
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onSiteClick(site) },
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
              if (site.isCustom) {
                IconButton(
                  onClick = { onRemoveCustomSite(site) },
                  modifier = Modifier.size(20.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove ${site.name}",
                    modifier = Modifier.size(14.dp),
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
    title = { Text("Add quick site") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = url,
          onValueChange = {
            url = it
            showUrlError = false
          },
          label = { Text("Website URL") },
          placeholder = { Text("https://example.com") },
          singleLine = true,
          isError = showUrlError,
          supportingText =
            if (showUrlError) {
              { Text("Enter a valid website address") }
            } else {
              null
            },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Name (optional)") },
          placeholder = { Text("e.g. My site") },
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
        Text("Add")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedWebView(
  webViewHolder: BrowserWebViewHolder,
  pendingNavigationUrl: String?,
  isDesktopMode: Boolean,
  onPendingNavigationConsumed: () -> Unit,
  onPageStarted: (String?) -> Unit,
  onPageFinished: (String?, Boolean, Boolean) -> Unit,
  onNavigationHistoryChanged: (String?, Boolean, Boolean) -> Unit,
  onTitleChanged: (String?) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onNetworkRequest: (String, String?, Map<String, String>) -> Unit,
  onPopupBlocked: (String?) -> Unit,
  onFullscreenChanged: (Boolean) -> Unit,
) {
  AndroidView(
    modifier = Modifier.fillMaxSize(),
    factory = { context ->
      val rootContainer = FrameLayout(context)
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
            rootContainer = rootContainer,
            isDesktopMode = isDesktopMode,
            onPageStarted = onPageStarted,
            onPageFinished = onPageFinished,
            onNavigationHistoryChanged = onNavigationHistoryChanged,
            onTitleChanged = onTitleChanged,
            onProgressChanged = onProgressChanged,
            onNetworkRequest = onNetworkRequest,
            onPopupBlocked = onPopupBlocked,
            onFullscreenChanged = onFullscreenChanged,
          ).also { created ->
            webViewHolder.webView = created
          }
        }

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
      if (!pendingNavigationUrl.isNullOrBlank()) {
        webView.loadUrl(pendingNavigationUrl)
        onPendingNavigationConsumed()
      }
    },
    onRelease = { rootContainer ->
      webViewHolder.pause()
      rootContainer.removeAllViews()
    },
  )
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
  context: Context,
  holder: BrowserWebViewHolder,
  rootContainer: FrameLayout,
  isDesktopMode: Boolean,
  onPageStarted: (String?) -> Unit,
  onPageFinished: (String?, Boolean, Boolean) -> Unit,
  onNavigationHistoryChanged: (String?, Boolean, Boolean) -> Unit,
  onTitleChanged: (String?) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onNetworkRequest: (String, String?, Map<String, String>) -> Unit,
  onPopupBlocked: (String?) -> Unit,
  onFullscreenChanged: (Boolean) -> Unit,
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
            if (safeFallback != null) {
              view?.loadUrl(safeFallback)
            }
          }
          return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
          super.onPageStarted(view, url, favicon)
          onPageStarted(url)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          onPageFinished(url, view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
          super.doUpdateVisitedHistory(view, url, isReload)
          onNavigationHistoryChanged(url, view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun shouldInterceptRequest(
          view: WebView?,
          request: WebResourceRequest?,
        ): WebResourceResponse? {
          if (request != null) {
            onNetworkRequest(
              request.url.toString(),
              request.method,
              request.requestHeaders.orEmpty(),
            )
          }
          return null
        }
      }

    webChromeClient =
      object : WebChromeClient() {
        override fun onReceivedTitle(view: WebView?, title: String?) {
          onTitleChanged(title)
        }

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          onProgressChanged(newProgress)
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
              onPopupBlocked(extraUrl)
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
          holder.currentCustomView = view
          holder.customViewCallback = callback
          rootContainer.addView(
            view,
            FrameLayout.LayoutParams(
              FrameLayout.LayoutParams.MATCH_PARENT,
              FrameLayout.LayoutParams.MATCH_PARENT,
            ),
          )
          onFullscreenChanged(true)
        }

        override fun onHideCustomView() {
          val custom = holder.currentCustomView
          if (custom != null) {
            rootContainer.removeView(custom)
            holder.currentCustomView = null
          }
          holder.customViewCallback?.onCustomViewHidden()
          holder.customViewCallback = null
          onFullscreenChanged(false)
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
  selectedQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onRescan: () -> Unit,
  onClearDetected: () -> Unit,
  onDownloadDetected: (DetectedMedia) -> Unit,
  onDownloadPageWithYtDlp: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var adsExpanded by remember(detectedMedia.isEmpty()) {
    mutableStateOf(detectedMedia.isEmpty())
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
        Text(
          text = "Videos on this page (${detectedMedia.size})",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        if (isProbingMedia) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(6.dp))
        }
        TextButton(onClick = onRescan) { Text("Rescan") }
        if (detectedMedia.isNotEmpty() || suspectedAds.isNotEmpty()) {
          TextButton(onClick = onClearDetected) { Text("Clear") }
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        VideoQuality.entries.forEach { quality ->
          FilterChip(
            selected = selectedQuality == quality,
            onClick = { onQualitySelected(quality) },
            label = { Text(quality.label) },
          )
        }
      }

      if (selectedQuality.isAudioOnly) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AudioFormat.entries.forEach { format ->
            FilterChip(
              selected = selectedAudioFormat == format,
              onClick = { onAudioFormatSelected(format) },
              label = { Text("Format: ${format.label}") },
            )
          }
        }
      } else if (QualityAdvisor.hasSingleStreamWarning(detectedMedia, selectedQuality)) {
        Text(
          text =
            "Some videos below are single-resolution streams: switch quality in the web player or try yt-dlp below.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().height(340.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (detectedMedia.isEmpty() && suspectedAds.isEmpty()) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "No playable video streams detected yet (empty stubs, tiny files, and subtitle playlists are filtered out).\n" +
                    "Tap Play on the video in the page, then tap Rescan — or extract the page directly with yt-dlp below.",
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
              onDownload = { onDownloadDetected(media) },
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
                  text = "Possible ads / short clips (${suspectedAds.size})",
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
                onDownload = { onDownloadDetected(suspected.media) },
                onCopy = { onCopyUrl(suspected.media.url) },
              )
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
                  text = "Extract full page via yt-dlp",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = pageTitle?.takeIf { it.isNotBlank() } ?: currentUrl,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    "Best for YouTube, Vimeo, VK, Rutube, TikTok, or pages that hide video streams in scripts.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                  onClick = { onDownloadPageWithYtDlp(currentUrl) },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Download page with yt-dlp")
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
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = media.type.badge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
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

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Download")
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

private fun buildDetectedDownloadOptions(
  media: DetectedMedia,
  fallbackTitle: String?,
  fallbackUserAgent: String,
  quality: VideoQuality,
  audioFormat: AudioFormat,
  includeSubtitles: Boolean,
): DownloadRequestOptions {
  val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull()
  val cookiesMap = linkedMapOf<String, String>()
  cookieManager?.getCookie(media.url)?.takeIf { it.isNotBlank() }?.let {
    cookiesMap[media.url] = it
  }
  media.pageUrl?.let { pUrl ->
    cookieManager?.getCookie(pUrl)?.takeIf { it.isNotBlank() }?.let {
      cookiesMap[pUrl] = it
    }
  }

  return DownloadRequestOptions(
    url = media.url,
    quality = quality,
    audioFormat = audioFormat,
    includeSubtitles = includeSubtitles,
    customTitle = media.title ?: fallbackTitle,
    pageUrl = media.pageUrl,
    headers =
      DownloadHttpHeaders(
        referer = media.referer ?: media.pageUrl,
        origin = media.origin,
        userAgent = media.userAgent ?: fallbackUserAgent.takeIf { it.isNotBlank() },
        cookiesByUrl = cookiesMap,
      ),
    allowDirectFallback = media.isDirectVideoFile,
  )
}

private fun buildPageYtDlpOptions(
  pageUrl: String,
  userAgent: String,
  quality: VideoQuality,
  audioFormat: AudioFormat,
  includeSubtitles: Boolean,
): DownloadRequestOptions {
  val cookie = runCatching { CookieManager.getInstance().getCookie(pageUrl) }.getOrNull()
  val cookiesMap =
    if (!cookie.isNullOrBlank()) {
      mapOf(pageUrl to cookie)
    } else {
      emptyMap()
    }
  return DownloadRequestOptions(
    url = pageUrl,
    quality = quality,
    audioFormat = audioFormat,
    includeSubtitles = includeSubtitles,
    pageUrl = pageUrl,
    headers =
      DownloadHttpHeaders(
        referer = pageUrl,
        userAgent = userAgent.takeIf { it.isNotBlank() },
        cookiesByUrl = cookiesMap,
      ),
    allowDirectFallback = false,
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

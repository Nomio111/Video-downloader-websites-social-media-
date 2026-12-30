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

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun EmbeddedWebView(
  webViewHolder: BrowserWebViewHolder,
  pendingNavigationUrl: String?,
  pendingNavigationReferer: String?,
  isDesktopMode: Boolean,
  isDarkModeEnabled: Boolean,
  isAdBlockEnabled: Boolean = true,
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
            isAdBlockEnabled = isAdBlockEnabled,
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

internal fun applyWebViewDarkMode(webView: WebView, enabled: Boolean) {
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
internal fun createConfiguredWebView(
  context: Context,
  holder: BrowserWebViewHolder,
  isDesktopMode: Boolean,
  isDarkModeEnabled: Boolean,
  isAdBlockEnabled: Boolean = true,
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
      allowFileAccess = false
      allowContentAccess = false
      if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false
      }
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
          if (scheme == "magnet") {
            runCatching {
              val intent =
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              view?.context?.startActivity(intent)
            }
            return true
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
            return emptyAdBlockResponse(url)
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
          val hit = if (isUserGesture) view?.hitTestResult else null
          val extraUrl =
            if (hit != null &&
              (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
            ) {
              hit.extra
            } else {
              null
            }
          holder.callbacks.onPopupBlocked(extraUrl)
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

internal fun emptyAdBlockResponse(requestUrl: String = ""): WebResourceResponse {
  val mime = BrowserAdBlocker.resolveStubMimeType(requestUrl)
  val body = if (mime == "application/json") "{}" else ""
  return WebResourceResponse(
    mime,
    "utf-8",
    200,
    "OK",
    emptyMap(),
    ByteArrayInputStream(body.toByteArray(Charsets.UTF_8)),
  )
}

internal fun clearWebViewCookiesAndCache(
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


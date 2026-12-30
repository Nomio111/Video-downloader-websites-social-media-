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
import androidx.compose.material.icons.filled.VisibilityOff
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

@Composable
internal fun AddQuickSiteDialog(
  initialName: String,
  initialUrl: String,
  isEditing: Boolean = false,
  onConfirm: (name: String, url: String) -> Boolean,
  onDismiss: () -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var url by remember(initialUrl) { mutableStateOf(initialUrl) }
  var showUrlError by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        stringResource(
          if (isEditing) R.string.browser_edit_quick_site_title else R.string.browser_add_quick_site_title,
        ),
      )
    },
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
        Text(stringResource(if (isEditing) R.string.action_save else R.string.action_add))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

internal fun collectBrowserCookies(vararg urls: String?): Map<String, String> {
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

internal fun buildDetectedDownloadOptions(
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

internal fun buildPageYtDlpOptions(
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
  isEmbed: Boolean = (!parentPageUrl.isNullOrBlank() && parentPageUrl != pageUrl),
): DownloadRequestOptions {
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

internal fun formatDurationSeconds(totalSeconds: Int): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  val seconds = totalSeconds % 60
  return if (hours > 0) {
    String.format("%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format("%02d:%02d", minutes, seconds)
  }
}

internal fun copyToClipboard(context: Context, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText("Video link", text))
}

@Composable
internal fun HistoryItemRow(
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
internal fun BrowserHistorySheet(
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
internal fun ClearBrowserDataDialog(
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

internal fun formatHistoryHost(url: String): String =
  runCatching { URI(url).host?.removePrefix("www.") }.getOrNull().orEmpty()

internal fun formatHistoryTime(visitedAtMs: Long): String {
  if (visitedAtMs <= 0L) return ""
  return runCatching {
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(visitedAtMs))
  }.getOrDefault("")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserTabsSheet(
  tabs: List<BrowserTabEntry>,
  activeTabId: String,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onNewTab: () -> Unit,
  onNewIncognitoTab: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val hasIncognito = tabs.any { it.isIncognito }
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = onNewIncognitoTab,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.browser_incognito), maxLines = 1)
          }
          FilledTonalButton(
            onClick = onNewTab,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.browser_new_tab), maxLines = 1)
          }
        }
      }
      if (hasIncognito) {
        Text(
          text = stringResource(R.string.browser_incognito_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
              ?: stringResource(if (tab.isIncognito) R.string.browser_incognito else R.string.browser_new_tab)
          Card(
            modifier = Modifier.fillMaxWidth().clickable { onSelectTab(tab.id) },
            colors =
              CardDefaults.cardColors(
                containerColor =
                  when {
                    isActive && tab.isIncognito -> MaterialTheme.colorScheme.tertiaryContainer
                    isActive -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                  },
              ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (tab.isIncognito) {
                Icon(
                  imageVector = Icons.Default.VisibilityOff,
                  contentDescription = stringResource(R.string.browser_incognito),
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
              }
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
internal fun BlockedDomainsDialog(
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

internal fun formatEpisodeDisplayLabel(url: String, index: Int): String {
  val uri = runCatching { URI(url) }.getOrNull()
  val lastSeg = uri?.path?.trimEnd('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
  val queryPart = uri?.query?.takeIf { it.isNotBlank() }?.let { "?$it" }.orEmpty()
  val label = if (lastSeg != null) "$lastSeg$queryPart" else url
  return "${index + 1}. $label"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EpisodeSeasonDownloadSheet(
  episodes: List<String>,
  archivedUrls: Set<String>,
  initialQuality: VideoQuality,
  onConfirmDownload: (selectedUrls: List<String>, quality: VideoQuality) -> Unit,
  onSendToBatch: (selectedUrls: List<String>) -> Unit,
  onDismiss: () -> Unit,
) {
  val normalizedArchive =
    remember(archivedUrls) {
      archivedUrls.mapTo(HashSet(archivedUrls.size)) {
        com.example.videodownloader.data.DownloadArchiveHelper.normalizeArchiveUrl(it)
      }
    }
  val downloadedFlags =
    remember(episodes, normalizedArchive) {
      episodes.map {
        com.example.videodownloader.data.DownloadArchiveHelper.normalizeArchiveUrl(it) in normalizedArchive
      }
    }
  var selectedUrls by remember(episodes, downloadedFlags) {
    mutableStateOf(
      episodes.filterIndexed { idx, _ -> !downloadedFlags[idx] }.toSet(),
    )
  }
  var chosenQuality by remember(initialQuality) {
    mutableStateOf(initialQuality)
  }
  val qualityOptions =
    remember {
      listOf(
        VideoQuality.BEST,
        VideoQuality.P1080,
        VideoQuality.P720,
        VideoQuality.P480,
        VideoQuality.P360,
        VideoQuality.AUDIO,
      )
    }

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
          text = stringResource(R.string.browser_season_title, episodes.size),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(
            onClick = {
              selectedUrls =
                if (selectedUrls.size == episodes.size) emptySet() else episodes.toSet()
            },
          ) {
            Text(
              stringResource(
                if (selectedUrls.size == episodes.size) R.string.action_clear else R.string.action_select_all,
              ),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        qualityOptions.forEach { q ->
          FilterChip(
            selected = chosenQuality == q,
            onClick = { chosenQuality = q },
            label = {
              Text(
                when (q) {
                  VideoQuality.BEST -> "Best"
                  VideoQuality.P1080 -> "1080p"
                  VideoQuality.P720 -> "720p"
                  VideoQuality.P480 -> "480p"
                  VideoQuality.P360 -> "360p"
                  VideoQuality.AUDIO -> "Audio"
                  else -> q.name
                },
              )
            },
          )
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(episodes.size, key = { episodes[it] }) { idx ->
          val url = episodes[idx]
          val isDownloaded = downloadedFlags[idx]
          val checked = url in selectedUrls
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                  selectedUrls = if (checked) selectedUrls - url else selectedUrls + url
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Checkbox(
              checked = checked,
              onCheckedChange = { next ->
                selectedUrls = if (next) selectedUrls + url else selectedUrls - url
              },
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = formatEpisodeDisplayLabel(url, idx),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (isDownloaded) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = stringResource(R.string.browser_season_downloaded_badge),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = {
            val picked = episodes.filter { it in selectedUrls }.ifEmpty { episodes }
            onSendToBatch(picked)
          },
        ) {
          Text(stringResource(R.string.browser_season_to_batch))
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(
          onClick = {
            val picked = episodes.filter { it in selectedUrls }
            if (picked.isNotEmpty()) {
              onConfirmDownload(picked, chosenQuality)
            }
          },
          enabled = selectedUrls.isNotEmpty(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_season_download_selected, selectedUrls.size))
        }
      }
    }
  }
}

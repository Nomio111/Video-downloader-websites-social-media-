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
import androidx.compose.material.icons.automirrored.filled.ViewList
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
import androidx.compose.material.icons.filled.WatchLater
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
import com.example.videodownloader.ui.common.AppDropdownShape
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
internal fun BrowserToolbar(
  addressInput: String,
  isLoading: Boolean,
  isIncognito: Boolean = false,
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
  onSaveCurrentForLater: () -> Unit = {},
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
          when {
            isIncognito -> {
              {
                Icon(
                  imageVector = Icons.Default.VisibilityOff,
                  contentDescription = stringResource(R.string.browser_incognito),
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            isOnStartPage -> {
              {
                Icon(
                  imageVector = Icons.Default.Search,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            else -> null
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
        DropdownMenu(
          expanded = showMenu,
          onDismissRequest = { showMenu = false },
          shape = AppDropdownShape,
        ) {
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
              text = { Text(stringResource(R.string.browser_menu_watch_later)) },
              leadingIcon = { Icon(Icons.Default.WatchLater, contentDescription = null) },
              onClick = {
                showMenu = false
                onSaveCurrentForLater()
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
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null) },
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
            text = { Text(stringResource(R.string.browser_menu_clear_cookies)) },
            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
            onClick = {
              showMenu = false
              onClearBrowserData()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_settings)) },
            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
            onClick = {
              showMenu = false
              onOpenSettings()
            },
          )
        }
      }
    }
  }
}

@Composable
internal fun BlockedPopupBanner(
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
internal fun BrowserStartPage(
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
                    shape = AppDropdownShape,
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

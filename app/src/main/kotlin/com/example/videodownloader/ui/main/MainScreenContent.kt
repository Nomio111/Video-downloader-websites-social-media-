package com.example.videodownloader.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.R
import com.example.videodownloader.notifications.NotificationPermissionHelper
import com.example.videodownloader.notifications.NotificationPermissionStatus
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.AppLanguage
import com.example.videodownloader.data.AppReleaseInfo
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserSearchEngine
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.CONCURRENT_FRAGMENT_OPTIONS
import com.example.videodownloader.data.DownloadFolderHelper
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.DownloadPathHelper
import com.example.videodownloader.data.DownloadScheduleConfig
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.HistoryDateFilter
import com.example.videodownloader.data.HistorySizeFilter
import com.example.videodownloader.data.HistorySortOrder
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.StorageCleanupHelper
import com.example.videodownloader.data.MediaPostProcessRequest
import com.example.videodownloader.data.CustomSourceType
import com.example.videodownloader.data.OpdsCatalogCodec
import com.example.videodownloader.data.PlaylistEntry
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.ProxyCheckResult
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.SpeedLimitParser
import com.example.videodownloader.data.TimeRangeParseResult
import com.example.videodownloader.data.TimeRangeParser
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.WatchLaterItem
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.RemoteImageCache
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.blockParentHorizontalPager
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.player.ExternalMediaHelper
import com.example.videodownloader.ui.player.ExternalMediaResolver
import com.example.videodownloader.ui.player.InAppImageViewerDialog
import com.example.videodownloader.ui.player.InAppImageViewerHelper
import com.example.videodownloader.ui.player.InAppMediaPlayerDialog
import com.example.videodownloader.ui.player.IncomingExternalMedia
import com.example.videodownloader.ui.player.PlaybackPreferencesStore
import com.example.videodownloader.ui.player.PlayerFormatHelper
import com.example.videodownloader.ui.player.PlayerLibraryHubDialog
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MainScreenContent(
  state: MainUiState,
  snackbarHostState: SnackbarHostState,
  onUrlChanged: (String) -> Unit,
  onPasteClicked: () -> Unit,
  onAcceptClipboardPaste: () -> Unit,
  onAcceptClipboardDownload: () -> Unit,
  onDismissClipboard: () -> Unit,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onIncludeSubtitlesChanged: (Boolean) -> Unit,
  onAudioLanguageSelected: (MediaLanguagePreference) -> Unit = {},
  onSubtitleLanguageSelected: (MediaLanguagePreference) -> Unit = {},
  onAutoDownloadSharedChanged: (Boolean) -> Unit,
  onUpdateChannelSelected: (EngineUpdateChannel) -> Unit,
  onDownloadClicked: () -> Unit,
  onCancelClicked: () -> Unit,
  onRemoveFromQueue: (String) -> Unit,
  onDismissCompletedBanner: () -> Unit,
  onAttachCookiesClicked: () -> Unit,
  onClearCookiesClicked: () -> Unit,
  onUpdateEngineClicked: () -> Unit,
  onClearCacheClicked: () -> Unit,
  onOpenItem: (DownloadedItem) -> Unit,
  onPlayNextItem: (DownloadedItem) -> Unit = onOpenItem,
  onOpenPlayerFromTopBar: () -> Unit = {},
  onOpenReaderFromTopBar: () -> Unit = {},
  onOpenItemExternal: (DownloadedItem) -> Unit = onOpenItem,
  onShareItem: (DownloadedItem) -> Unit,
  onDeleteItem: (DownloadedItem) -> Unit,
  modifier: Modifier = Modifier,
  onRemoveFromHistory: (DownloadedItem) -> Unit = {},
  onClearHistory: () -> Unit = {},
  onOpenUrlInBrowser: (String) -> Unit = {},
  bottomBar: @Composable () -> Unit = {},
  onPauseClicked: () -> Unit = {},
  onResumeClicked: () -> Unit = {},
  onCancelPausedClicked: () -> Unit = {},
  onLoadPlaylistClicked: () -> Unit = {},
  onCancelPlaylistLoad: () -> Unit = {},
  onTogglePlaylistEntry: (String) -> Unit = {},
  onSelectAllPlaylist: () -> Unit = {},
  onDeselectAllPlaylist: () -> Unit = {},
  onDismissPlaylistPreview: () -> Unit = {},
  onDownloadSelectedPlaylist: () -> Unit = {},
  onClearQueue: () -> Unit = {},
  onMoveQueuedTaskToTop: (String) -> Unit = {},
  onRetryLastFailed: () -> Unit = {},
  onFormatOverrideSelected: (DownloadFormatOverride) -> Unit = {},
  onRetryLastFailedWithOverride: (DownloadFormatOverride) -> Unit = {},
  onRemoveSponsorsChanged: (Boolean) -> Unit = {},
  onEmbedAudioMetadataChanged: (Boolean) -> Unit = {},
  onEmbedLyricsChanged: (Boolean) -> Unit = {},
  onAudioBitrateSelected: (AudioBitrate) -> Unit = {},
  onWifiOnlyDownloadsChanged: (Boolean) -> Unit = {},
  onCutSectionEnabledChanged: (Boolean) -> Unit = {},
  onCutStartChanged: (String) -> Unit = {},
  onCutEndChanged: (String) -> Unit = {},
  onRefreshPreviewClicked: () -> Unit = {},
  onCancelPreviewClicked: () -> Unit = {},
  onAutoCheckAppUpdatesChanged: (Boolean) -> Unit = {},
  onCheckAppUpdatesClicked: () -> Unit = {},
  onOpenAppUpdateDialog: () -> Unit = {},
  onDismissAppUpdateDialog: (skipThisVersion: Boolean) -> Unit = {},
  onDownloadAndInstallUpdate: () -> Unit = {},
  onCancelAppUpdateDownload: () -> Unit = {},
  onChooseDownloadFolderClicked: () -> Unit = {},
  onResetDownloadFolderClicked: () -> Unit = {},
  onUseBrowserCookiesChanged: (Boolean) -> Unit = {},
  showSnackbarHost: Boolean = true,
  onRetryEngineInit: () -> Unit = {},
  onHistoryFilterSelected: (HistoryMediaFilter) -> Unit = {},
  onHistorySearchQueryChanged: (String) -> Unit = {},
  onHistorySortOrderSelected: (HistorySortOrder) -> Unit = {},
  onHistorySizeFilterSelected: (HistorySizeFilter) -> Unit = {},
  onHistoryDateFilterSelected: (HistoryDateFilter) -> Unit = {},
  onHistoryFolderFilterSelected: (String?) -> Unit = {},
  onResetHistorySortAndFilters: () -> Unit = {},
  onDeleteItemsBulk: (List<DownloadedItem>) -> Unit = {},
  onProxyUrlSaved: (String) -> Boolean = { true },
  onCheckProxyClicked: (String) -> Unit = {},
  onProxyInputEditedOrCleared: () -> Unit = {},
  onDownloadSpeedLimitSaved: (String) -> Boolean = { true },
  onOpdsCatalogUrlSaved: (String) -> Unit = {},
  onAddOpdsCatalog: (String, String) -> Boolean = { _, _ -> false },
  onUpdateOpdsCatalog: (String, String, String) -> Boolean = { _, _, _ -> false },
  onToggleOpdsCatalog: (String) -> Unit = {},
  onRemoveOpdsCatalog: (String) -> Unit = {},
  onAddCustomSearchSource: (String, String, CustomSourceType?) -> Boolean = { _, _, _ -> false },
  onUpdateCustomSearchSource: (String, String, String, CustomSourceType) -> Boolean = { _, _, _, _ -> false },
  onToggleCustomSearchSource: (String) -> Unit = {},
  onRemoveCustomSearchSource: (String) -> Unit = {},
  onThemeModeSelected: (AppThemeMode) -> Unit = {},
  onDynamicColorChanged: (Boolean) -> Unit = {},
  onAppLanguageSelected: (AppLanguage) -> Unit = {},
  onRenameMoveItem: (DownloadedItem) -> Unit = {},
  onPostProcessItem: (DownloadedItem) -> Unit = {},
  onEnqueueBatchUrls: (String) -> Int = { 0 },
  onConsumePendingBatchUrlsDraft: () -> Unit = {},
  onStripTrackingParamsChanged: (Boolean) -> Unit = {},
  onBrowserSearchEngineSelected: (BrowserSearchEngine) -> Unit = {},
  onBrowserUserAgentProfileSelected: (BrowserUserAgentProfile) -> Unit = {},
  onBrowserCustomUserAgentSaved: (String) -> Unit = {},
  onConcurrentFragmentsSelected: (Int) -> Unit = {},
  onSkipDuplicatesChanged: (Boolean) -> Unit = {},
  onConfirmBeforeDeleteChanged: (Boolean) -> Unit = {},
  onClearArchiveClicked: () -> Unit = {},
  onExportBackupClicked: () -> Unit = {},
  onImportBackupClicked: () -> Unit = {},
  onBulkDeleteWithPolicy: (List<DownloadedItem>) -> Unit = {},
  onBulkShareItems: (List<DownloadedItem>) -> Unit = {},
  onBulkMoveItems: (List<DownloadedItem>, String?) -> Unit = { _, _ -> },
  onCustomDownloadTitleChanged: (String) -> Unit = {},
  onCustomDownloadSubfolderChanged: (String) -> Unit = {},
  onScheduleEnabledChanged: (Boolean) -> Unit = {},
  onScheduleWindowChanged: (Int, Int) -> Unit = { _, _ -> },
  onChargingOnlyDownloadsChanged: (Boolean) -> Unit = {},
  onRefreshWatchLaterMetadata: () -> Unit = {},
  onForceRefreshWatchLaterMetadata: () -> Unit = {},
  onDownloadWatchLaterItem: (WatchLaterItem) -> Unit = {},
  onDownloadAllWatchLater: () -> Unit = {},
  onRemoveWatchLaterItem: (String) -> Unit = {},
  onClearWatchLater: () -> Unit = {},
  onOpenBrowserTab: () -> Unit = {},
  onOpenMoviesTab: () -> Unit = {},
  onOpenBooksTab: () -> Unit = {},
) {
  val focusManager = LocalFocusManager.current
  val haptic = LocalHapticFeedback.current
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showBatchDialog by remember { mutableStateOf(false) }
  var showWatchLaterSheet by remember { mutableStateOf(false) }
  var selectedItemIds by remember { mutableStateOf(emptySet<String>()) }
  var showBulkMoveDialog by remember { mutableStateOf(false) }
  var showBulkDeleteConfirm by remember { mutableStateOf(false) }
  val isSelectionMode = selectedItemIds.isNotEmpty()
  LaunchedEffect(state.downloadedItems) {
    if (selectedItemIds.isNotEmpty()) {
      val existingIds = state.downloadedItems.mapTo(HashSet()) { it.id }
      val pruned = selectedItemIds.filterTo(HashSet()) { it in existingIds }
      if (pruned.size != selectedItemIds.size) {
        selectedItemIds = pruned
      }
    }
  }
  BackHandler(enabled = isSelectionMode) { selectedItemIds = emptySet() }
  var batchInitialText by remember { mutableStateOf("") }
  LaunchedEffect(state.pendingBatchUrlsDraft) {
    val draft = state.pendingBatchUrlsDraft
    if (!draft.isNullOrBlank()) {
      batchInitialText = draft
      showBatchDialog = true
      onConsumePendingBatchUrlsDraft()
    }
  }
  var showCookiesHelpDialog by remember { mutableStateOf(false) }
  var showDownloadModeSheet by remember { mutableStateOf(false) }
  var audioLangExpanded by rememberSaveable { mutableStateOf(false) }
  var subLangExpanded by rememberSaveable { mutableStateOf(false) }
  var historySearchExpanded by rememberSaveable { mutableStateOf(false) }
  var nameFolderExpanded by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { if (showSnackbarHost) SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      val context = LocalContext.current
      val currentIconStyle =
        remember(context, showSettingsSheet) {
          AppLauncherIconHelper.getCurrentStyle(context)
        }
      MainTopHeader(
        iconStyle = currentIconStyle,
        engineInitState = state.engineInitState,
        engineVersion = state.engineVersion,
        isDownloading = state.isDownloading,
        isPaused = state.isPaused,
        progressPercent = state.progressPercent,
        watchLaterCount = state.watchLaterItems.size,
        savedCount = state.downloadedItems.size,
        queuedCount = state.queuedTasks.size,
        onWatchLaterClicked = {
          showWatchLaterSheet = true
          onRefreshWatchLaterMetadata()
        },
        onBatchLinksClicked = { showBatchDialog = true },
        onOpenPlayerClicked = onOpenPlayerFromTopBar,
        onOpenReaderClicked = onOpenReaderFromTopBar,
        onSettingsClicked = { showSettingsSheet = true },
      )
    },
  ) { innerPadding ->
    val popupNormalizedUrl = remember(state.urlInput) { UrlParser.extractUrl(state.urlInput) }
    var lastReadyPopupUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var showReadyPopup by rememberSaveable { mutableStateOf(false) }
    val mainContext = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val mainLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var notifStatus by remember {
      mutableStateOf(
        if (isInspectionMode) {
          NotificationPermissionStatus.ENABLED
        } else {
          NotificationPermissionHelper.checkStatus(mainContext)
        },
      )
    }
    var showOneTimeNotifBanner by remember {
      mutableStateOf(
        !isInspectionMode &&
          notifStatus != NotificationPermissionStatus.ENABLED &&
          !NotificationPermissionHelper.hasShownOneTimeBanner(mainContext),
      )
    }
    androidx.compose.runtime.DisposableEffect(mainLifecycleOwner, isInspectionMode) {
      if (isInspectionMode) return@DisposableEffect onDispose {}
      val obs =
        androidx.lifecycle.LifecycleEventObserver { _, event ->
          if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            val latest = NotificationPermissionHelper.checkStatus(mainContext)
            notifStatus = latest
            if (latest == NotificationPermissionStatus.ENABLED) {
              showOneTimeNotifBanner = false
            }
          }
        }
      mainLifecycleOwner.lifecycle.addObserver(obs)
      onDispose { mainLifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(popupNormalizedUrl) {
      val valid = popupNormalizedUrl != null && !UrlParser.isPurePlaylistUrl(popupNormalizedUrl)
      if (!valid) {
        showReadyPopup = false
        if (popupNormalizedUrl == null) lastReadyPopupUrl = null
        return@LaunchedEffect
      }
      if (popupNormalizedUrl != lastReadyPopupUrl) {
        lastReadyPopupUrl = popupNormalizedUrl
        showReadyPopup = true
        kotlinx.coroutines.delay(6_000L)
        showReadyPopup = false
      }
    }

    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { Spacer(modifier = Modifier.height(4.dp)) }

      if (state.engineInitState is EngineInitState.Initializing) {
        item { EngineInitializingCard() }
      } else if (state.engineInitState is EngineInitState.Error) {
        item {
          EngineInitErrorCard(
            message = state.engineInitState.message,
            onRetry = onRetryEngineInit,
          )
        }
      }

      if (showOneTimeNotifBanner && notifStatus != NotificationPermissionStatus.ENABLED) {
        item(key = "one_time_notif_banner") {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text =
                    stringResource(
                      if (notifStatus == NotificationPermissionStatus.PROGRESS_CHANNEL_DISABLED) {
                        R.string.notif_banner_channel_title
                      } else {
                        R.string.notif_banner_title
                      },
                    ),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = stringResource(R.string.notif_banner_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
              }
              Button(
                onClick = {
                  NotificationPermissionHelper.markOneTimeBannerShown(mainContext)
                  showOneTimeNotifBanner = false
                  NotificationPermissionHelper.openNotificationSettings(mainContext, notifStatus)
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              ) {
                Text(stringResource(R.string.notif_banner_enable), maxLines = 1)
              }
              IconButton(
                onClick = {
                  NotificationPermissionHelper.markOneTimeBannerShown(mainContext)
                  showOneTimeNotifBanner = false
                },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = stringResource(R.string.action_close),
                  tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f),
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      state.clipboardSuggestionUrl?.let { clipUrl ->
        item {
          ClipboardBanner(
            url = clipUrl,
            preview = state.clipboardPreview,
            isLoadingPreview = state.isLoadingClipboardPreview,
            onPaste = onAcceptClipboardPaste,
            onDownload = onAcceptClipboardDownload,
            onDismiss = onDismissClipboard,
          )
        }
      }

      item {
        MainUrlInputField(
          urlInput = state.urlInput,
          canSubmit = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
          onUrlChanged = onUrlChanged,
          onPasteClicked = onPasteClicked,
          onSubmitGo = {
            focusManager.clearFocus()
            onDownloadClicked()
          },
        )
      }

      val normalizedInputUrl = UrlParser.normalizeUserUrl(state.urlInput)
      val activePreview =
        state.videoPreview?.takeIf { normalizedInputUrl != null && it.sourceUrl == normalizedInputUrl }
      if (normalizedInputUrl != null) {
        item {
          UrlContextActionsSection(
            normalizedInputUrl = normalizedInputUrl,
            showPlaylistButton = UrlParser.hasPlaylistHint(normalizedInputUrl),
            isLoadingPlaylist = state.isLoadingPlaylist,
            isEngineReady = state.engineInitState is EngineInitState.Ready,
            onOpenUrlInBrowser = onOpenUrlInBrowser,
            onLoadPlaylistClicked = onLoadPlaylistClicked,
          )
        }

        if (!UrlParser.isPurePlaylistUrl(normalizedInputUrl)) {
          when {
            state.isLoadingPreview -> {
              item(key = "preview_loading") {
                UrlPreviewLoadingCard(onCancel = onCancelPreviewClicked)
              }
            }
            activePreview != null -> {
              item(key = "preview_card") {
                VideoPreviewCard(
                  preview = activePreview,
                  onRefresh = onRefreshPreviewClicked,
                )
              }
            }
            state.previewError && state.engineInitState is EngineInitState.Ready -> {
              item(key = "preview_error") {
                UrlPreviewErrorRow(onRetry = onRefreshPreviewClicked)
              }
            }
          }
        }
        item(key = "name_folder_options") {
          CustomNameFolderSection(
            customTitleInput = state.customDownloadTitleInput,
            customSubfolderInput = state.customDownloadSubfolderInput,
            activePreviewTitle = activePreview?.title,
            expanded = nameFolderExpanded,
            onExpandedChange = { nameFolderExpanded = it },
            onCustomTitleChanged = onCustomDownloadTitleChanged,
            onCustomSubfolderChanged = onCustomDownloadSubfolderChanged,
          )
        }
      }

      item {
        QualityAndModeSelectorSection(
          selectedQuality = state.selectedQuality,
          lastVideoQuality = state.lastVideoQuality,
          selectedAudioFormat = state.selectedAudioFormat,
          formatOverride = state.formatOverride,
          activePreview = activePreview,
          onOpenModeSheet = {
            audioLangExpanded = false
            subLangExpanded = false
            showDownloadModeSheet = true
          },
          onQualitySelected = onQualitySelected,
          onAudioFormatSelected = onAudioFormatSelected,
        )
      }

      item {
        AudioVideoOptionsSection(
          selectedQuality = state.selectedQuality,
          selectedAudioLanguage = state.selectedAudioLanguage,
          selectedSubtitleLanguage = state.selectedSubtitleLanguage,
          includeSubtitles = state.includeSubtitles,
          isCutSectionEnabled = state.isCutSectionEnabled,
          audioLangExpanded = audioLangExpanded,
          subLangExpanded = subLangExpanded,
          onAudioLangExpandedChange = { audioLangExpanded = it },
          onSubLangExpandedChange = { subLangExpanded = it },
          onAudioLanguageSelected = onAudioLanguageSelected,
          onSubtitleLanguageSelected = onSubtitleLanguageSelected,
          onIncludeSubtitlesChanged = onIncludeSubtitlesChanged,
          onCutSectionEnabledChanged = onCutSectionEnabledChanged,
        )
      }

      if (state.isCutSectionEnabled) {
        item {
          TimeRangeSelectorCard(
            startInput = state.cutStartInput,
            endInput = state.cutEndInput,
            onStartChanged = onCutStartChanged,
            onEndChanged = onCutEndChanged,
          )
        }
      }

      if (activePreview?.estimatedSizesByQuality?.get(state.selectedQuality)?.let { it > 0L } == true) {
        item(key = "estimated_size_label") {
          EstimatedDownloadSizeLabel(
            selectedQuality = state.selectedQuality,
            activePreview = activePreview,
          )
        }
      }

      item {
        DownloadActionButtonsSection(
          isDownloading = state.isDownloading,
          isPaused = state.isPaused,
          urlInput = state.urlInput,
          isEngineReady = state.engineInitState is EngineInitState.Ready,
          onDownloadClicked = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            focusManager.clearFocus()
            onDownloadClicked()
          },
          onPauseClicked = onPauseClicked,
          onCancelClicked = onCancelClicked,
          onResumeClicked = onResumeClicked,
          onCancelPausedClicked = onCancelPausedClicked,
        )
      }

      val hasOngoingWork = state.isDownloading || state.isPaused || state.queuedTasks.isNotEmpty()
      if (!hasOngoingWork) {
        state.completedBannerItem?.let { completedItem ->
          item(key = "completed_banner") {
            CompletedDownloadBanner(
              item = completedItem,
              compact = false,
              onOpen = { onOpenItem(completedItem) },
              onShare = { onShareItem(completedItem) },
              onDismiss = onDismissCompletedBanner,
            )
          }
        }
      }

      if (state.isLoadingPlaylist) {
        item { PlaylistLoadingCard(onCancel = onCancelPlaylistLoad) }
      }

      if (state.isDownloading || state.isPaused || state.statusMessage != null) {
        item { DownloadProgressCard(state = state) }
      }

      if (state.queuedTasks.isNotEmpty()) {
        item {
          ActiveQueueSection(
            queuedTasks = state.queuedTasks,
            onMoveToTop = onMoveQueuedTaskToTop,
            onRemove = onRemoveFromQueue,
            onClearAll = onClearQueue,
          )
        }
      }

      if (hasOngoingWork) {
        state.completedBannerItem?.let { completedItem ->
          item(key = "completed_banner") {
            CompletedDownloadBanner(
              item = completedItem,
              compact = true,
              onOpen = { onOpenItem(completedItem) },
              onShare = { onShareItem(completedItem) },
              onDismiss = onDismissCompletedBanner,
            )
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item {
          DownloadErrorCard(
            errorMessage = state.errorMessage,
            canRetryLastFailed = state.canRetryLastFailed,
            lastFailedUrl = state.lastFailedUrl,
            onRetryLastFailed = onRetryLastFailed,
            onRetryWithOverride = onRetryLastFailedWithOverride,
            onOpenUrlInBrowser = onOpenUrlInBrowser,
          )
        }
      }

      if (
        state.downloadedItems.isEmpty() &&
        !state.isDownloading &&
        !state.isPaused &&
        state.queuedTasks.isEmpty() &&
        state.urlInput.isBlank() &&
        state.errorMessage == null
      ) {
        item(key = "empty_downloads_quick_start") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(R.string.empty_downloads_title),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = stringResource(R.string.empty_downloads_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                com.example.videodownloader.ui.common.CompactSelectorPill(
                  label = stringResource(R.string.action_paste),
                  selected = false,
                  onClick = onPasteClicked,
                )
                com.example.videodownloader.ui.common.CompactSelectorPill(
                  label = stringResource(R.string.tab_browser),
                  selected = false,
                  onClick = onOpenBrowserTab,
                )
                com.example.videodownloader.ui.common.CompactSelectorPill(
                  label = stringResource(R.string.tab_movies),
                  selected = false,
                  onClick = onOpenMoviesTab,
                )
                com.example.videodownloader.ui.common.CompactSelectorPill(
                  label = stringResource(R.string.tab_books),
                  selected = false,
                  onClick = onOpenBooksTab,
                )
              }
            }
          }
        }
      }

      if (state.downloadedItems.isNotEmpty()) {
        val showSearchBox = historySearchExpanded || state.historySearchQuery.isNotBlank()
        val availableFolders = state.availableHistoryFolders
        val visibleItemsSnapshot = state.filteredDownloadedItems
        val selectedItems = state.downloadedItems.filter { it.id in selectedItemIds }
        if (isSelectionMode) {
          item(key = "multiselect_bar") {
            HistoryMultiSelectBar(
              selectedCount = selectedItems.size,
              onClearSelection = { selectedItemIds = emptySet() },
              onToggleSelectAll = {
                val allVisibleIds = visibleItemsSnapshot.mapTo(HashSet()) { it.id }
                selectedItemIds =
                  if (allVisibleIds.isNotEmpty() && selectedItemIds.containsAll(allVisibleIds)) {
                    emptySet()
                  } else {
                    allVisibleIds
                  }
              },
              onShareSelected = {
                if (selectedItems.isNotEmpty()) {
                  onBulkShareItems(selectedItems)
                }
              },
              onMoveSelected = {
                if (selectedItems.isNotEmpty()) {
                  showBulkMoveDialog = true
                }
              },
              onDeleteSelected = {
                if (selectedItems.isNotEmpty()) {
                  if (state.confirmBeforeDelete) {
                    showBulkDeleteConfirm = true
                  } else {
                    val toDelete = selectedItems.toList()
                    selectedItemIds = emptySet()
                    onBulkDeleteWithPolicy(toDelete)
                  }
                }
              },
            )
          }
        } else {
          item {
            HistoryHeaderBar(
              totalCount = state.downloadedItems.size,
              showSearchBox = showSearchBox,
              hasActiveHistorySortOrFilter = state.hasActiveHistorySortOrFilter,
              historyFilter = state.historyFilter,
              historySortOrder = state.historySortOrder,
              historySizeFilter = state.historySizeFilter,
              historyDateFilter = state.historyDateFilter,
              historyFolderFilter = state.historyFolderFilter,
              availableFolders = availableFolders,
              onHistoryFilterSelected = onHistoryFilterSelected,
              onToggleSearch = {
                if (showSearchBox) {
                  historySearchExpanded = false
                  if (state.historySearchQuery.isNotEmpty()) {
                    onHistorySearchQueryChanged("")
                  }
                  focusManager.clearFocus()
                } else {
                  historySearchExpanded = true
                }
              },
              onHistorySortOrderSelected = onHistorySortOrderSelected,
              onHistorySizeFilterSelected = onHistorySizeFilterSelected,
              onHistoryDateFilterSelected = onHistoryDateFilterSelected,
              onHistoryFolderFilterSelected = onHistoryFolderFilterSelected,
              onResetHistorySortAndFilters = onResetHistorySortAndFilters,
              onClearHistory = onClearHistory,
            )
          }
        }

        if (state.isProcessingLocalMedia) {
          item(key = "local_processing_indicator") {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
        }

        if (showSearchBox) {
          item {
            HistoryFilterAndSearchSection(
              historySearchQuery = state.historySearchQuery,
              showSearchBox = true,
              onHistorySearchQueryChanged = onHistorySearchQueryChanged,
              onClearOrCollapseSearch = {
                if (state.historySearchQuery.isNotEmpty()) {
                  onHistorySearchQueryChanged("")
                } else {
                  historySearchExpanded = false
                  focusManager.clearFocus()
                }
              },
              onSearchImeDone = { focusManager.clearFocus() },
            )
          }
        }

        val visibleItems = state.filteredDownloadedItems
        if (visibleItems.isEmpty()) {
          item {
            com.example.videodownloader.ui.common.KawaiiEmptyState(
              message = stringResource(R.string.no_matching_files),
            )
          }
        } else {
          items(visibleItems, key = { it.id }) { item ->
            val selected = item.id in selectedItemIds
            val latestItem by rememberUpdatedState(item)
            val latestOnOpen by rememberUpdatedState(onOpenItem)
            val latestOnRemove by rememberUpdatedState(onRemoveFromHistory)
            val swipeState =
              rememberSwipeToDismissBoxState(
                positionalThreshold = { totalDistance -> totalDistance * 0.35f },
              )
            LaunchedEffect(swipeState.currentValue, isSelectionMode) {
              if (isSelectionMode) {
                if (swipeState.currentValue != SwipeToDismissBoxValue.Settled) {
                  swipeState.snapTo(SwipeToDismissBoxValue.Settled)
                }
                return@LaunchedEffect
              }
              when (swipeState.currentValue) {
                SwipeToDismissBoxValue.StartToEnd -> {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  latestOnOpen(latestItem)
                  swipeState.snapTo(SwipeToDismissBoxValue.Settled)
                }
                SwipeToDismissBoxValue.EndToStart -> {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  latestOnRemove(latestItem)
                  swipeState.snapTo(SwipeToDismissBoxValue.Settled)
                }
                SwipeToDismissBoxValue.Settled -> Unit
              }
            }
            val openIcon =
              when {
                com.example.videodownloader.ui.books.BookReaderFormat.isReadableItem(item) ->
                  Icons.AutoMirrored.Filled.MenuBook
                PlayerFormatHelper.supportsInAppPlayback(item.mimeType) ->
                  Icons.Default.PlayArrow
                else -> Icons.AutoMirrored.Filled.OpenInNew
              }
            SwipeToDismissBox(
              state = swipeState,
              enableDismissFromStartToEnd = !isSelectionMode,
              enableDismissFromEndToStart = !isSelectionMode,
              modifier = Modifier.fillMaxWidth().blockParentHorizontalPager().clip(RoundedCornerShape(12.dp)),
              backgroundContent = {
                val direction = swipeState.dismissDirection
                val bgColor =
                  when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                  }
                val contentAlignment =
                  when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                  }
                Box(
                  modifier =
                    Modifier
                      .fillMaxSize()
                      .background(bgColor)
                      .padding(horizontal = 20.dp),
                  contentAlignment = contentAlignment,
                ) {
                  when (direction) {
                    SwipeToDismissBoxValue.StartToEnd ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(
                          imageVector = openIcon,
                          contentDescription = stringResource(R.string.action_open),
                          tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                          text = stringResource(R.string.action_open),
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                      }
                    SwipeToDismissBoxValue.EndToStart ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Text(
                          text = stringResource(R.string.action_remove),
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Icon(
                          imageVector = Icons.Default.Delete,
                          contentDescription = stringResource(R.string.action_remove_from_history),
                          tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                      }
                    SwipeToDismissBoxValue.Settled -> Unit
                  }
                }
              },
            ) {
              DownloadedItemCard(
                item = item,
                selectionMode = isSelectionMode,
                selected = selected,
                onOpen = {
                  if (isSelectionMode) {
                    selectedItemIds = if (selected) selectedItemIds - item.id else selectedItemIds + item.id
                  } else {
                    onOpenItem(item)
                  }
                },
                onPlayNext = { onPlayNextItem(item) },
                onLongPress = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  selectedItemIds = if (selected) selectedItemIds - item.id else selectedItemIds + item.id
                },
                onShare = { onShareItem(item) },
                onOpenExternal = { onOpenItemExternal(item) },
                onRenameMove = { onRenameMoveItem(item) },
                onPostProcess = { onPostProcessItem(item) },
                onRemoveFromHistory = { onRemoveFromHistory(item) },
                onDelete = { onDeleteItem(item) },
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    AnimatedVisibility(
      visible = showReadyPopup && popupNormalizedUrl != null,
      enter =
        slideInVertically(
          initialOffsetY = { -it },
          animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        ) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
      KawaiiReadyToDownloadPopup(
        canStartDownload = state.engineInitState is EngineInitState.Ready,
        onDownloadNow = {
          showReadyPopup = false
          onDownloadClicked()
        },
        onDismiss = { showReadyPopup = false },
      )
    }
    }
  }

  if (showSettingsSheet) {
    EngineSettingsSheet(
      state = state,
      onDismiss = { showSettingsSheet = false },
      onAutoDownloadSharedChanged = onAutoDownloadSharedChanged,
      onRemoveSponsorsChanged = onRemoveSponsorsChanged,
      onEmbedAudioMetadataChanged = onEmbedAudioMetadataChanged,
      onEmbedLyricsChanged = onEmbedLyricsChanged,
      onAudioBitrateSelected = onAudioBitrateSelected,
      onWifiOnlyDownloadsChanged = onWifiOnlyDownloadsChanged,
      onAutoCheckAppUpdatesChanged = onAutoCheckAppUpdatesChanged,
      onCheckAppUpdatesClicked = onCheckAppUpdatesClicked,
      onOpenAppUpdateDialog = {
        showSettingsSheet = false
        onOpenAppUpdateDialog()
      },
      onUpdateChannelSelected = onUpdateChannelSelected,
      onUpdateEngineClicked = onUpdateEngineClicked,
      onClearCacheClicked = onClearCacheClicked,
      onAttachCookiesClicked = onAttachCookiesClicked,
      onClearCookiesClicked = onClearCookiesClicked,
      onUseBrowserCookiesChanged = onUseBrowserCookiesChanged,
      onOpenYouTubeSignIn = {
        showSettingsSheet = false
        onOpenUrlInBrowser("https://m.youtube.com/")
      },
      onChooseDownloadFolderClicked = onChooseDownloadFolderClicked,
      onResetDownloadFolderClicked = onResetDownloadFolderClicked,
      onShowCookiesHelp = { showCookiesHelpDialog = true },
      onProxyUrlSaved = onProxyUrlSaved,
      onCheckProxyClicked = onCheckProxyClicked,
      onProxyInputEditedOrCleared = onProxyInputEditedOrCleared,
      onDownloadSpeedLimitSaved = onDownloadSpeedLimitSaved,
      onOpdsCatalogUrlSaved = onOpdsCatalogUrlSaved,
      onAddOpdsCatalog = onAddOpdsCatalog,
      onUpdateOpdsCatalog = onUpdateOpdsCatalog,
      onToggleOpdsCatalog = onToggleOpdsCatalog,
      onRemoveOpdsCatalog = onRemoveOpdsCatalog,
      onAddCustomSearchSource = onAddCustomSearchSource,
      onUpdateCustomSearchSource = onUpdateCustomSearchSource,
      onToggleCustomSearchSource = onToggleCustomSearchSource,
      onRemoveCustomSearchSource = onRemoveCustomSearchSource,
      onThemeModeSelected = onThemeModeSelected,
      onDynamicColorChanged = onDynamicColorChanged,
      onAppLanguageSelected = onAppLanguageSelected,
      onScheduleEnabledChanged = onScheduleEnabledChanged,
      onScheduleWindowChanged = onScheduleWindowChanged,
      onChargingOnlyDownloadsChanged = onChargingOnlyDownloadsChanged,
      onStripTrackingParamsChanged = onStripTrackingParamsChanged,
      onBrowserSearchEngineSelected = onBrowserSearchEngineSelected,
      onBrowserUserAgentProfileSelected = onBrowserUserAgentProfileSelected,
      onBrowserCustomUserAgentSaved = onBrowserCustomUserAgentSaved,
      onConcurrentFragmentsSelected = onConcurrentFragmentsSelected,
      onSkipDuplicatesChanged = onSkipDuplicatesChanged,
      onConfirmBeforeDeleteChanged = onConfirmBeforeDeleteChanged,
      onClearArchiveClicked = onClearArchiveClicked,
      onExportBackupClicked = onExportBackupClicked,
      onImportBackupClicked = onImportBackupClicked,
      onDeleteItemsBulk = onDeleteItemsBulk,
    )
  }

  if (showBulkMoveDialog && selectedItemIds.isNotEmpty()) {
    val selectedList = state.downloadedItems.filter { it.id in selectedItemIds }
    BulkMoveFolderDialog(
      count = selectedList.size,
      onConfirm = { subfolder ->
        showBulkMoveDialog = false
        selectedItemIds = emptySet()
        onBulkMoveItems(selectedList, subfolder)
      },
      onDismiss = { showBulkMoveDialog = false },
    )
  }

  if (showBulkDeleteConfirm && selectedItemIds.isNotEmpty()) {
    val selectedList = state.downloadedItems.filter { it.id in selectedItemIds }
    val selectedBytes = selectedList.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    AlertDialog(
      onDismissRequest = { showBulkDeleteConfirm = false },
      title = { Text(stringResource(R.string.dialog_cleanup_confirm_title)) },
      text = {
        Text(
          stringResource(
            R.string.dialog_cleanup_confirm_body,
            selectedList.size,
            formatFileSize(selectedBytes),
          ),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showBulkDeleteConfirm = false
            selectedItemIds = emptySet()
            onBulkDeleteWithPolicy(selectedList)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.action_confirm_delete_forever))
        }
      },
      dismissButton = {
        TextButton(onClick = { showBulkDeleteConfirm = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  if (showWatchLaterSheet) {
    WatchLaterSheet(
      items = state.watchLaterItems,
      isRefreshing = state.isRefreshingWatchLater,
      onRefreshMetadata = onForceRefreshWatchLaterMetadata,
      onDownloadItem = { item -> onDownloadWatchLaterItem(item) },
      onDownloadAll = {
        onDownloadAllWatchLater()
        showWatchLaterSheet = false
      },
      onOpenInBrowser = { url ->
        showWatchLaterSheet = false
        onOpenUrlInBrowser(url)
      },
      onRemoveItem = onRemoveWatchLaterItem,
      onClearAll = onClearWatchLater,
      onDismiss = { showWatchLaterSheet = false },
    )
  }

  if (showBatchDialog) {
    LaunchedEffect(state.pendingDuplicatePrompt) {
      if (state.pendingDuplicatePrompt != null) {
        showBatchDialog = false
      }
    }
    BatchDownloadDialog(
      stripTracking = state.stripTrackingParams,
      initialText = batchInitialText,
      onEnqueueBatch = { raw ->
        val count = onEnqueueBatchUrls(raw)
        if (count > 0) {
          showBatchDialog = false
          batchInitialText = ""
        }
      },
      onDismiss = {
        showBatchDialog = false
        batchInitialText = ""
      },
    )
  }

  if (state.showAppUpdateDialog) {
    state.availableAppUpdate?.let { release ->
      AppUpdateDialog(
        release = release,
        currentVersion = state.currentAppVersion,
        isDownloading = state.isDownloadingAppUpdate,
        downloadProgressPercent = state.appUpdateDownloadProgress,
        isReadyToInstall = state.appUpdateDownloadedApkPath != null,
        downloadError = state.appUpdateDownloadError,
        onDownloadAndInstall = onDownloadAndInstallUpdate,
        onCancelDownload = onCancelAppUpdateDownload,
        onDismiss = onDismissAppUpdateDialog,
      )
    }
  }

  if (showDownloadModeSheet) {
    DownloadModeSheet(
      formatOverride = state.formatOverride,
      onFormatOverrideSelected = onFormatOverrideSelected,
      onDismiss = { showDownloadModeSheet = false },
    )
  }

  if (showCookiesHelpDialog) {
    CookiesHelpDialog(onDismiss = { showCookiesHelpDialog = false })
  }

  state.playlistPreview?.let { playlist ->
    PlaylistPickerSheet(
      playlist = playlist,
      selectedUrls = state.selectedPlaylistEntryUrls,
      qualityLabel =
        if (state.selectedQuality.isAudioOnly) {
          "Audio (${state.selectedAudioFormat.label})"
        } else {
          state.selectedQuality.label
        },
      onToggleEntry = onTogglePlaylistEntry,
      onSelectAll = onSelectAllPlaylist,
      onDeselectAll = onDeselectAllPlaylist,
      onDownloadSelected = onDownloadSelectedPlaylist,
      onDismiss = onDismissPlaylistPreview,
    )
  }
}

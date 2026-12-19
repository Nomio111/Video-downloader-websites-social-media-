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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.RemoteImageCache
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.player.InAppMediaPlayerDialog
import com.example.videodownloader.ui.player.PlayerFormatHelper
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
  modifier: Modifier = Modifier,
  providedViewModel: MainScreenViewModel? = null,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onRequestDownloadWithPermissions: (fromClipboardSuggestion: Boolean) -> Unit = {},
  onRequestPlaylistDownloadWithPermissions: () -> Unit = {},
  onOpenUrlInBrowser: (String) -> Unit = {},
  bottomBar: @Composable () -> Unit = {},
  useExternalPermissionHandler: Boolean = false,
  showSnackbarHost: Boolean = true,
) {
  val context = LocalContext.current
  val viewModel =
    providedViewModel
      ?: run {
        val app = context.applicationContext as VideoDownloaderApp
        viewModel {
          MainScreenViewModel(
            repository = app.repository,
            queueManager = app.queueManager,
            settings = app.preferences,
            initialEngineState = app.initState,
            appUpdateRepository = app.appUpdateRepository,
            currentAppVersion = app.currentVersionName,
          )
        }
      }
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onClipboardTextChecked(readClipboardText(context))
        viewModel.refreshSavedItems()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(Unit) {
    viewModel.syncAudioPreferences()
  }

  LaunchedEffect(sharedText) {
    if (!sharedText.isNullOrBlank()) {
      viewModel.onSharedTextReceived(sharedText)
      onSharedTextConsumed()
    }
  }

  var activePlayerItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var lastPlayedItemId by rememberSaveable { mutableStateOf<String?>(null) }

  if (!useExternalPermissionHandler) {
    LaunchedEffect(viewModel) {
      viewModel.completedEvents.collect { item ->
        val result =
          snackbarHostState.showSnackbar(
            message = "Download complete: ${item.fileName}",
            actionLabel = "Open",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
          )
        if (result == SnackbarResult.ActionPerformed) {
          if (PlayerFormatHelper.supportsInAppPlayback(item.mimeType)) {
            activePlayerItem = item
            lastPlayedItemId = item.id
          } else {
            openMediaItem(context, item)
          }
        }
      }
    }
  }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val coroutineScope = rememberCoroutineScope()
  var pendingClipboardStart by remember { mutableStateOf(false) }
  var pendingPlaylistStart by remember { mutableStateOf(false) }
  var pendingInstallApkFile by remember { mutableStateOf<File?>(null) }
  var pendingDeleteItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var pendingRenameItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var pendingPostProcessItem by remember { mutableStateOf<DownloadedItem?>(null) }

  val unknownSourcesLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      val apkFile = pendingInstallApkFile
      pendingInstallApkFile = null
      if (apkFile != null && apkFile.isFile) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
          context.packageManager.canRequestPackageInstalls()
        ) {
          launchApkInstaller(context, apkFile)
        }
      }
    }

  fun installApkOrRequestPermission(apkFile: File) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      !context.packageManager.canRequestPackageInstalls()
    ) {
      pendingInstallApkFile = apkFile
      val permissionIntent =
        Intent(
          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
          Uri.parse("package:${context.packageName}"),
        )
      runCatching { unknownSourcesLauncher.launch(permissionIntent) }
      return
    }
    launchApkInstaller(context, apkFile)
  }

  LaunchedEffect(viewModel) {
    viewModel.apkInstallEvents.collect { apkFile ->
      installApkOrRequestPermission(apkFile)
    }
  }

  val storagePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        when {
          pendingPlaylistStart -> {
            pendingPlaylistStart = false
            viewModel.downloadSelectedPlaylistEntries()
          }
          pendingClipboardStart -> {
            pendingClipboardStart = false
            viewModel.acceptClipboardSuggestion(startImmediately = true)
          }
          else -> viewModel.startDownload()
        }
      } else {
        pendingClipboardStart = false
        pendingPlaylistStart = false
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      when {
        pendingPlaylistStart -> {
          pendingPlaylistStart = false
          viewModel.downloadSelectedPlaylistEntries()
        }
        pendingClipboardStart -> {
          pendingClipboardStart = false
          viewModel.acceptClipboardSuggestion(startImmediately = true)
        }
        else -> viewModel.startDownload()
      }
    }

  val cookiesPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.onCookiesSelected(uri.toString())
      }
    }

  val folderPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        val flags =
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val label = DownloadFolderHelper.resolveTreeDisplayLabel(context, uri)
        viewModel.onDownloadFolderSelected(uri.toString(), label)
      }
    }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        runCatching {
          val payload = viewModel.exportBackupJson()
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(payload.toByteArray(Charsets.UTF_8))
          }
        }
      }
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          }.getOrNull()
        if (!raw.isNullOrBlank()) {
          viewModel.importBackupJson(raw)
        }
      }
    }

  fun launchDownloadWithPermissions(fromClipboardSuggestion: Boolean) {
    if (useExternalPermissionHandler) {
      onRequestDownloadWithPermissions(fromClipboardSuggestion)
      return
    }
    pendingClipboardStart = fromClipboardSuggestion
    pendingPlaylistStart = false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val notifGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!notifGranted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    pendingClipboardStart = false
    if (fromClipboardSuggestion) {
      viewModel.acceptClipboardSuggestion(startImmediately = true)
    } else {
      viewModel.startDownload()
    }
  }

  fun launchPlaylistDownloadWithPermissions() {
    if (useExternalPermissionHandler) {
      onRequestPlaylistDownloadWithPermissions()
      return
    }
    pendingPlaylistStart = true
    pendingClipboardStart = false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val notifGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!notifGranted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    pendingPlaylistStart = false
    viewModel.downloadSelectedPlaylistEntries()
  }

  MainScreenContent(
    state = uiState,
    snackbarHostState = snackbarHostState,
    onUrlChanged = viewModel::onUrlChanged,
    onPasteClicked = {
      val text = readClipboardText(context)
      if (!text.isNullOrBlank()) {
        viewModel.onUrlChanged(text, immediatePreview = true)
      }
    },
    onRefreshPreviewClicked = viewModel::refreshVideoPreview,
    onCancelPreviewClicked = viewModel::cancelVideoPreview,
    onAutoCheckAppUpdatesChanged = viewModel::onAutoCheckAppUpdatesChanged,
    onCheckAppUpdatesClicked = viewModel::checkForAppUpdatesManually,
    onOpenAppUpdateDialog = viewModel::openAppUpdateDialog,
    onDismissAppUpdateDialog = viewModel::dismissAppUpdateDialog,
    onDownloadAndInstallUpdate = viewModel::downloadAndInstallAppUpdate,
    onCancelAppUpdateDownload = viewModel::cancelAppUpdateDownload,
    onAcceptClipboardPaste = { viewModel.acceptClipboardSuggestion(startImmediately = false) },
    onAcceptClipboardDownload = { launchDownloadWithPermissions(fromClipboardSuggestion = true) },
    onDismissClipboard = viewModel::dismissClipboardSuggestion,
    onQualitySelected = viewModel::onQualitySelected,
    onAudioFormatSelected = viewModel::onAudioFormatSelected,
    onAudioBitrateSelected = viewModel::onAudioBitrateSelected,
    onIncludeSubtitlesChanged = viewModel::onIncludeSubtitlesChanged,
    onAudioLanguageSelected = viewModel::onAudioLanguageSelected,
    onSubtitleLanguageSelected = viewModel::onSubtitleLanguageSelected,
    onRemoveSponsorsChanged = viewModel::onRemoveSponsorsChanged,
    onEmbedAudioMetadataChanged = viewModel::onEmbedAudioMetadataChanged,
    onEmbedLyricsChanged = viewModel::onEmbedLyricsChanged,
    onWifiOnlyDownloadsChanged = viewModel::onWifiOnlyDownloadsChanged,
    onCutSectionEnabledChanged = viewModel::onCutSectionEnabledChanged,
    onCutStartChanged = viewModel::onCutStartChanged,
    onCutEndChanged = viewModel::onCutEndChanged,
    onAutoDownloadSharedChanged = viewModel::onAutoDownloadSharedChanged,
    onUpdateChannelSelected = viewModel::onUpdateChannelSelected,
    onDownloadClicked = { launchDownloadWithPermissions(fromClipboardSuggestion = false) },
    onPauseClicked = viewModel::pauseDownload,
    onResumeClicked = viewModel::resumeDownload,
    onCancelPausedClicked = viewModel::cancelPausedDownload,
    onCancelClicked = viewModel::cancelDownload,
    onLoadPlaylistClicked = { viewModel.loadPlaylist() },
    onCancelPlaylistLoad = viewModel::cancelPlaylistLoad,
    onTogglePlaylistEntry = viewModel::togglePlaylistEntry,
    onSelectAllPlaylist = viewModel::selectAllPlaylistEntries,
    onDeselectAllPlaylist = viewModel::deselectAllPlaylistEntries,
    onDismissPlaylistPreview = viewModel::dismissPlaylistPreview,
    onDownloadSelectedPlaylist = { launchPlaylistDownloadWithPermissions() },
    onClearQueue = viewModel::clearQueue,
    onRemoveFromQueue = viewModel::removeFromQueue,
    onMoveQueuedTaskToTop = viewModel::moveQueuedTaskToTop,
    onRetryLastFailed = viewModel::retryLastFailedDownload,
    onDismissCompletedBanner = viewModel::dismissCompletedBanner,
    onAttachCookiesClicked = { cookiesPickerLauncher.launch(arrayOf("text/plain", "*/*")) },
    onClearCookiesClicked = viewModel::onClearCookies,
    onUseBrowserCookiesChanged = viewModel::onUseBrowserCookiesChanged,
    onChooseDownloadFolderClicked = {
      val initialUri = uiState.downloadFolderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
      folderPickerLauncher.launch(initialUri)
    },
    onResetDownloadFolderClicked = viewModel::onResetDownloadFolder,
    onUpdateEngineClicked = viewModel::updateEngine,
    onClearCacheClicked = viewModel::clearEngineCache,
    onOpenItem = { item ->
      if (PlayerFormatHelper.supportsInAppPlayback(item.mimeType)) {
        activePlayerItem = item
        lastPlayedItemId = item.id
      } else {
        openMediaItem(context, item)
      }
    },
    onOpenPlayerFromTopBar = {
      val playable = uiState.filteredDownloadedItems.filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .ifEmpty { uiState.downloadedItems.filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) } }
      val target =
        playable.firstOrNull { it.id == lastPlayedItemId }
          ?: playable.firstOrNull()
      if (target != null) {
        activePlayerItem = target
        lastPlayedItemId = target.id
      } else {
        coroutineScope.launch {
          snackbarHostState.showSnackbar(
            message = context.getString(R.string.player_empty_library),
            duration = SnackbarDuration.Short,
          )
        }
      }
    },
    onOpenItemExternal = { item -> openMediaItem(context, item) },
    onShareItem = { item -> shareMediaItem(context, item) },
    onRemoveFromHistory = { item ->
      viewModel.removeFromHistory(item)
      coroutineScope.launch {
        snackbarHostState.currentSnackbarData?.dismiss()
        val res =
          snackbarHostState.showSnackbar(
            message = context.getString(R.string.snackbar_removed_history),
            actionLabel = context.getString(R.string.action_undo),
            withDismissAction = true,
            duration = SnackbarDuration.Short,
          )
        if (res == SnackbarResult.ActionPerformed) {
          viewModel.restoreToHistory(listOf(item))
        }
      }
    },
    onClearHistory = {
      val snapshot = uiState.downloadedItems
      viewModel.clearDownloadHistory()
      if (snapshot.isNotEmpty()) {
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          val res =
            snackbarHostState.showSnackbar(
              message = context.getString(R.string.snackbar_cleared_history),
              actionLabel = context.getString(R.string.action_undo),
              withDismissAction = true,
              duration = SnackbarDuration.Short,
            )
          if (res == SnackbarResult.ActionPerformed) {
            viewModel.restoreToHistory(snapshot)
          }
        }
      }
    },
    onDeleteItem = { item ->
      if (uiState.confirmBeforeDelete) {
        pendingDeleteItem = item
      } else {
        val singleBatch = listOf(item)
        viewModel.stageItemsForDeletion(singleBatch)
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          val res =
            snackbarHostState.showSnackbar(
              message = context.getString(R.string.snackbar_deleted_single, item.fileName),
              actionLabel = context.getString(R.string.action_undo),
              withDismissAction = true,
              duration = SnackbarDuration.Short,
            )
          if (res == SnackbarResult.ActionPerformed) {
            viewModel.cancelStagedDeletion(singleBatch)
          } else {
            viewModel.commitStagedDeletion(singleBatch)
          }
        }
      }
    },
    onBulkDeleteWithPolicy = { items ->
      if (items.isNotEmpty()) {
        if (uiState.confirmBeforeDelete) {
          viewModel.deleteSavedItemsBulk(items)
        } else {
          viewModel.stageItemsForDeletion(items)
          coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res =
              snackbarHostState.showSnackbar(
                message = context.getString(R.string.snackbar_deleted_count, items.size),
                actionLabel = context.getString(R.string.action_undo),
                withDismissAction = true,
                duration = SnackbarDuration.Short,
              )
            if (res == SnackbarResult.ActionPerformed) {
              viewModel.cancelStagedDeletion(items)
            } else {
              viewModel.commitStagedDeletion(items)
            }
          }
        }
      }
    },
    onBulkShareItems = { items -> shareMediaItems(context, items) },
    onBulkMoveItems = { items, subfolder -> viewModel.moveSavedItemsBulk(items, subfolder) },
    onConfirmBeforeDeleteChanged = viewModel::onConfirmBeforeDeleteChanged,
    onRenameMoveItem = { item -> pendingRenameItem = item },
    onPostProcessItem = { item -> pendingPostProcessItem = item },
    onEnqueueBatchUrls = { raw -> viewModel.enqueueBatchUrls(raw) },
    onConsumePendingBatchUrlsDraft = viewModel::consumePendingBatchUrlsDraft,
    onStripTrackingParamsChanged = viewModel::onStripTrackingParamsChanged,
    onBrowserSearchEngineSelected = viewModel::onBrowserSearchEngineSelected,
    onBrowserUserAgentProfileSelected = viewModel::onBrowserUserAgentProfileSelected,
    onBrowserCustomUserAgentSaved = viewModel::onBrowserCustomUserAgentSaved,
    onConcurrentFragmentsSelected = viewModel::onConcurrentFragmentsSelected,
    onSkipDuplicatesChanged = viewModel::onSkipDuplicatesChanged,
    onClearArchiveClicked = viewModel::clearDownloadedUrlArchive,
    onExportBackupClicked = { exportBackupLauncher.launch("videodownloader-backup.json") },
    onImportBackupClicked = { importBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
    onCustomDownloadTitleChanged = viewModel::onCustomDownloadTitleChanged,
    onCustomDownloadSubfolderChanged = viewModel::onCustomDownloadSubfolderChanged,
    onScheduleEnabledChanged = viewModel::onScheduleEnabledChanged,
    onScheduleWindowChanged = viewModel::onScheduleWindowChanged,
    onChargingOnlyDownloadsChanged = viewModel::onChargingOnlyDownloadsChanged,
    onOpenUrlInBrowser = onOpenUrlInBrowser,
    bottomBar = bottomBar,
    showSnackbarHost = showSnackbarHost,
    onRetryEngineInit = { (context.applicationContext as VideoDownloaderApp).retryEngineInit() },
    onHistoryFilterSelected = viewModel::onHistoryFilterSelected,
    onHistorySearchQueryChanged = viewModel::onHistorySearchQueryChanged,
    onHistorySortOrderSelected = viewModel::onHistorySortOrderSelected,
    onHistorySizeFilterSelected = viewModel::onHistorySizeFilterSelected,
    onHistoryDateFilterSelected = viewModel::onHistoryDateFilterSelected,
    onHistoryFolderFilterSelected = viewModel::onHistoryFolderFilterSelected,
    onResetHistorySortAndFilters = viewModel::resetHistorySortAndFilters,
    onDeleteItemsBulk = viewModel::deleteSavedItemsBulk,
    onProxyUrlSaved = viewModel::onProxyUrlSaved,
    onCheckProxyClicked = viewModel::checkProxyConnection,
    onProxyInputEditedOrCleared = viewModel::clearProxyCheckResult,
    onDownloadSpeedLimitSaved = viewModel::onDownloadSpeedLimitSaved,
    onOpdsCatalogUrlSaved = viewModel::onOpdsCatalogUrlSaved,
    onAddOpdsCatalog = viewModel::addOpdsCatalog,
    onToggleOpdsCatalog = viewModel::toggleOpdsCatalog,
    onRemoveOpdsCatalog = viewModel::removeOpdsCatalog,
    onThemeModeSelected = viewModel::onThemeModeSelected,
    onDynamicColorChanged = viewModel::onDynamicColorChanged,
    onAppLanguageSelected = viewModel::onAppLanguageSelected,
    modifier = modifier,
  )

  activePlayerItem?.let { item ->
    val playablePlaylist =
      uiState.filteredDownloadedItems
        .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .ifEmpty { uiState.downloadedItems.filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) } }
        .ifEmpty { listOf(item) }
    InAppMediaPlayerDialog(
      item = item,
      playlist = playablePlaylist,
      onSelectItem = { next ->
        activePlayerItem = next
        lastPlayedItemId = next.id
      },
      onOpenExternal = { openMediaItem(context, item) },
      onShare = { shareMediaItem(context, item) },
      onDismiss = { activePlayerItem = null },
    )
  }

  pendingDeleteItem?.let { item ->
    AlertDialog(
      onDismissRequest = { pendingDeleteItem = null },
      title = { Text(stringResource(R.string.delete_confirm_title)) },
      text = { Text(stringResource(R.string.delete_confirm_body, item.fileName)) },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteItem = null
            viewModel.deleteSavedItem(item)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteItem = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  pendingRenameItem?.let { item ->
    RenameMoveFileDialog(
      item = item,
      onConfirm = { newBaseName, newSubfolder ->
        pendingRenameItem = null
        viewModel.renameOrMoveSavedItem(item, newBaseName, newSubfolder)
      },
      onDismiss = { pendingRenameItem = null },
    )
  }

  pendingPostProcessItem?.let { item ->
    PostProcessVideoDialog(
      item = item,
      onRun = { request ->
        pendingPostProcessItem = null
        viewModel.postProcessSavedItem(item, request)
      },
      onDismiss = { pendingPostProcessItem = null },
    )
  }
}

@Composable
internal fun DuplicateDownloadDialogHost(
  viewModel: MainScreenViewModel,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val prompt = state.pendingDuplicatePrompt ?: return
  when (prompt) {
    is PendingDuplicatePrompt.Single -> {
      AlertDialog(
        onDismissRequest = viewModel::dismissDuplicatePrompt,
        title = {
          Text(
            stringResource(
              if (prompt.inQueue) {
                R.string.dialog_duplicate_in_queue_title
              } else {
                R.string.dialog_duplicate_single_title
              },
            ),
          )
        },
        text = {
          Text(
            stringResource(
              if (prompt.inQueue) {
                R.string.dialog_duplicate_in_queue_body
              } else {
                R.string.dialog_duplicate_single_body
              },
            ),
          )
        },
        confirmButton = {
          Button(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
            Text(stringResource(R.string.action_download_again))
          }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissDuplicatePrompt) {
            Text(stringResource(R.string.action_skip))
          }
        },
      )
    }
    is PendingDuplicatePrompt.Batch -> {
      val downloadedDupes = (prompt.duplicateOptions.size - prompt.inQueueCount).coerceAtLeast(0)
      val totalCount = prompt.newOptions.size + prompt.duplicateOptions.size
      AlertDialog(
        onDismissRequest = viewModel::dismissDuplicatePrompt,
        title = { Text(stringResource(R.string.dialog_duplicate_batch_title)) },
        text = {
          Text(
            stringResource(
              R.string.dialog_duplicate_batch_body,
              prompt.newOptions.size,
              downloadedDupes,
              prompt.inQueueCount,
            ),
          )
        },
        confirmButton = {
          if (prompt.newOptions.isNotEmpty()) {
            Button(onClick = viewModel::confirmDuplicatePromptSkip) {
              Text(stringResource(R.string.action_skip_duplicates, prompt.newOptions.size))
            }
          } else {
            Button(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
              Text(stringResource(R.string.action_download_all_count, totalCount))
            }
          }
        },
        dismissButton = {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (prompt.newOptions.isNotEmpty()) {
              TextButton(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
                Text(stringResource(R.string.action_download_all_count, totalCount))
              }
            }
            TextButton(onClick = viewModel::dismissDuplicatePrompt) {
              Text(stringResource(R.string.action_cancel))
            }
          }
        },
      )
    }
  }
}

@Composable
internal fun GlobalEngineSettingsSheetHost(
  visible: Boolean,
  onDismiss: () -> Unit,
  viewModel: MainScreenViewModel,
  onOpenUrlInBrowser: (String) -> Unit,
  onOpenAppUpdate: () -> Unit = {},
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var showCookiesHelpDialog by remember { mutableStateOf(false) }

  val cookiesPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.onCookiesSelected(uri.toString())
      }
    }

  val folderPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        val flags =
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val label = DownloadFolderHelper.resolveTreeDisplayLabel(context, uri)
        viewModel.onDownloadFolderSelected(uri.toString(), label)
      }
    }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        runCatching {
          val payload = viewModel.exportBackupJson()
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(payload.toByteArray(Charsets.UTF_8))
          }
        }
      }
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val raw =
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          }.getOrNull()
        if (!raw.isNullOrBlank()) {
          viewModel.importBackupJson(raw)
        }
      }
    }

  if (visible) {
    EngineSettingsSheet(
      state = uiState,
      onDismiss = onDismiss,
      onAutoDownloadSharedChanged = viewModel::onAutoDownloadSharedChanged,
      onRemoveSponsorsChanged = viewModel::onRemoveSponsorsChanged,
      onEmbedAudioMetadataChanged = viewModel::onEmbedAudioMetadataChanged,
      onEmbedLyricsChanged = viewModel::onEmbedLyricsChanged,
      onAudioBitrateSelected = viewModel::onAudioBitrateSelected,
      onWifiOnlyDownloadsChanged = viewModel::onWifiOnlyDownloadsChanged,
      onAutoCheckAppUpdatesChanged = viewModel::onAutoCheckAppUpdatesChanged,
      onCheckAppUpdatesClicked = viewModel::checkForAppUpdatesManually,
      onOpenAppUpdateDialog = {
        onDismiss()
        onOpenAppUpdate()
      },
      onUpdateChannelSelected = viewModel::onUpdateChannelSelected,
      onUpdateEngineClicked = viewModel::updateEngine,
      onClearCacheClicked = viewModel::clearEngineCache,
      onAttachCookiesClicked = { cookiesPickerLauncher.launch(arrayOf("text/plain", "*/*")) },
      onClearCookiesClicked = viewModel::onClearCookies,
      onUseBrowserCookiesChanged = viewModel::onUseBrowserCookiesChanged,
      onOpenYouTubeSignIn = {
        onDismiss()
        onOpenUrlInBrowser("https://m.youtube.com/")
      },
      onChooseDownloadFolderClicked = {
        val initialUri = uiState.downloadFolderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        folderPickerLauncher.launch(initialUri)
      },
      onResetDownloadFolderClicked = viewModel::onResetDownloadFolder,
      onShowCookiesHelp = { showCookiesHelpDialog = true },
      onProxyUrlSaved = viewModel::onProxyUrlSaved,
      onCheckProxyClicked = viewModel::checkProxyConnection,
      onProxyInputEditedOrCleared = viewModel::clearProxyCheckResult,
      onDownloadSpeedLimitSaved = viewModel::onDownloadSpeedLimitSaved,
      onOpdsCatalogUrlSaved = viewModel::onOpdsCatalogUrlSaved,
      onAddOpdsCatalog = viewModel::addOpdsCatalog,
      onToggleOpdsCatalog = viewModel::toggleOpdsCatalog,
      onRemoveOpdsCatalog = viewModel::removeOpdsCatalog,
      onThemeModeSelected = viewModel::onThemeModeSelected,
      onDynamicColorChanged = viewModel::onDynamicColorChanged,
      onAppLanguageSelected = viewModel::onAppLanguageSelected,
      onScheduleEnabledChanged = viewModel::onScheduleEnabledChanged,
      onScheduleWindowChanged = viewModel::onScheduleWindowChanged,
      onChargingOnlyDownloadsChanged = viewModel::onChargingOnlyDownloadsChanged,
      onStripTrackingParamsChanged = viewModel::onStripTrackingParamsChanged,
      onBrowserSearchEngineSelected = viewModel::onBrowserSearchEngineSelected,
      onBrowserUserAgentProfileSelected = viewModel::onBrowserUserAgentProfileSelected,
      onBrowserCustomUserAgentSaved = viewModel::onBrowserCustomUserAgentSaved,
      onConcurrentFragmentsSelected = viewModel::onConcurrentFragmentsSelected,
      onSkipDuplicatesChanged = viewModel::onSkipDuplicatesChanged,
      onConfirmBeforeDeleteChanged = viewModel::onConfirmBeforeDeleteChanged,
      onClearArchiveClicked = viewModel::clearDownloadedUrlArchive,
      onExportBackupClicked = { exportBackupLauncher.launch("videodownloader-backup.json") },
      onImportBackupClicked = { importBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
      onDeleteItemsBulk = viewModel::deleteSavedItemsBulk,
    )
  }

  if (showCookiesHelpDialog) {
    CookiesHelpDialog(onDismiss = { showCookiesHelpDialog = false })
  }
}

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
  onOpenPlayerFromTopBar: () -> Unit = {},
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
  onToggleOpdsCatalog: (String) -> Unit = {},
  onRemoveOpdsCatalog: (String) -> Unit = {},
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
) {
  val focusManager = LocalFocusManager.current
  val haptic = LocalHapticFeedback.current
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showBatchDialog by remember { mutableStateOf(false) }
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
  var moreQualitiesExpanded by rememberSaveable { mutableStateOf(false) }
  var audioLangExpanded by rememberSaveable { mutableStateOf(false) }
  var subLangExpanded by rememberSaveable { mutableStateOf(false) }
  var historySearchExpanded by rememberSaveable { mutableStateOf(false) }
  var nameFolderExpanded by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { if (showSnackbarHost) SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.padding(start = 8.dp),
          )
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        actions = {
          IconButton(onClick = { showBatchDialog = true }) {
            Icon(
              Icons.AutoMirrored.Filled.PlaylistAdd,
              contentDescription = stringResource(R.string.action_batch_links),
            )
          }
          IconButton(onClick = onOpenPlayerFromTopBar) {
            Icon(
              Icons.Default.PlayCircleOutline,
              contentDescription = stringResource(R.string.action_open_player),
            )
          }
          IconButton(onClick = { showSettingsSheet = true }) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { Spacer(modifier = Modifier.height(4.dp)) }

      if (state.engineInitState is EngineInitState.Initializing) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.initializing_engine),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      } else if (state.engineInitState is EngineInitState.Error) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.engine_init_failed),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = state.engineInitState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Button(onClick = onRetryEngineInit) {
                Text(stringResource(R.string.action_retry))
              }
            }
          }
        }
      }

      state.clipboardSuggestionUrl?.let { clipUrl ->
        item {
          ClipboardBanner(
            url = clipUrl,
            onPaste = onAcceptClipboardPaste,
            onDownload = onAcceptClipboardDownload,
            onDismiss = onDismissClipboard,
          )
        }
      }

      item {
        OutlinedTextField(
          value = state.urlInput,
          onValueChange = onUrlChanged,
          modifier = Modifier.fillMaxWidth(),
          label = {
            Text(
              text = stringResource(R.string.label_video_link),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = stringResource(R.string.placeholder_video_link),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
          keyboardActions =
            KeyboardActions(
              onGo = {
                focusManager.clearFocus()
                if (state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready) {
                  onDownloadClicked()
                }
              },
            ),
          trailingIcon = {
            Row {
              if (state.urlInput.isNotEmpty()) {
                IconButton(onClick = { onUrlChanged("") }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
              }
              IconButton(onClick = onPasteClicked) {
                Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
              }
            }
          },
        )
      }

      val normalizedInputUrl = UrlParser.normalizeUserUrl(state.urlInput)
      val activePreview =
        state.videoPreview?.takeIf { normalizedInputUrl != null && it.sourceUrl == normalizedInputUrl }
      if (normalizedInputUrl != null) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { onOpenUrlInBrowser(normalizedInputUrl) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(
                Icons.Default.Language,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.btn_open_in_browser))
            }
            if (UrlParser.hasPlaylistHint(normalizedInputUrl)) {
              FilledTonalButton(
                onClick = onLoadPlaylistClicked,
                enabled = !state.isLoadingPlaylist && state.engineInitState is EngineInitState.Ready,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.PlaylistPlay,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  if (state.isLoadingPlaylist) {
                    stringResource(R.string.btn_loading_playlist)
                  } else {
                    stringResource(R.string.btn_load_playlist)
                  },
                )
              }
            }
          }
        }

        if (!UrlParser.isPurePlaylistUrl(normalizedInputUrl)) {
          when {
            state.isLoadingPreview -> {
              item(key = "preview_loading") {
                Card(
                  colors =
                    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                      text = stringResource(R.string.loading_preview),
                      style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancelPreviewClicked) {
                      Text(stringResource(R.string.action_stop))
                    }
                  }
                }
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
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = stringResource(R.string.preview_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  TextButton(onClick = onRefreshPreviewClicked) {
                    Text(stringResource(R.string.btn_retry_preview))
                  }
                }
              }
            }
          }
        }
        item(key = "name_folder_options") {
          val hasCustomNameOrFolder =
            state.customDownloadTitleInput.isNotBlank() || state.customDownloadSubfolderInput.isNotBlank()
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = nameFolderExpanded || hasCustomNameOrFolder,
                onClick = { nameFolderExpanded = !nameFolderExpanded },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = {
                  val folderTag =
                    state.customDownloadSubfolderInput.trim().takeIf { it.isNotEmpty() }
                  val labelText =
                    if (folderTag != null) {
                      "${stringResource(R.string.btn_name_and_folder)}: $folderTag"
                    } else {
                      stringResource(R.string.btn_name_and_folder)
                    }
                  Text(
                    text = labelText,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
              )
            }
            AnimatedVisibility(visible = nameFolderExpanded) {
              Card(
                colors =
                  CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = state.customDownloadTitleInput,
                    onValueChange = onCustomDownloadTitleChanged,
                    label = { Text(stringResource(R.string.label_custom_filename)) },
                    placeholder = {
                      Text(
                        text = activePreview?.title ?: stringResource(R.string.hint_custom_filename),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = state.customDownloadSubfolderInput,
                    onValueChange = onCustomDownloadSubfolderChanged,
                    label = { Text(stringResource(R.string.label_custom_subfolder)) },
                    placeholder = {
                      Text(
                        text = stringResource(R.string.hint_custom_subfolder),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  val presets =
                    listOf(
                      stringResource(R.string.preset_folder_movies),
                      stringResource(R.string.preset_folder_music),
                      stringResource(R.string.preset_folder_courses),
                    )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    presets.forEach { preset ->
                      FilterChip(
                        selected = state.customDownloadSubfolderInput.equals(preset, ignoreCase = true),
                        onClick = {
                          onCustomDownloadSubfolderChanged(
                            if (state.customDownloadSubfolderInput.equals(preset, ignoreCase = true)) {
                              ""
                            } else {
                              preset
                            },
                          )
                        },
                        label = { Text(preset) },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      item {
        val labelFor: @Composable (VideoQuality) -> String = { quality ->
          val base = quality.localizedLabel()
          val approxBytes = activePreview?.estimatedSizesByQuality?.get(quality)
          if (approxBytes != null && approxBytes > 0L) {
            "$base • ~${formatFileSize(approxBytes)}"
          } else {
            base
          }
        }
        val moreLabel =
          if (state.selectedQuality.isAudioOnly || state.selectedQuality.isGif) {
            stringResource(R.string.action_more)
          } else {
            stringResource(R.string.action_more_selected, state.selectedQuality.localizedLabel())
          }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ScrollableChipRow {
            FilterChip(
              selected = state.selectedQuality == VideoQuality.AUDIO,
              onClick = { onQualitySelected(VideoQuality.AUDIO) },
              label = {
                Text(
                  text = VideoQuality.AUDIO.localizedLabel(),
                  maxLines = 1,
                  softWrap = false,
                )
              },
            )
            FilterChip(
              selected = state.selectedQuality == VideoQuality.GIF,
              onClick = { onQualitySelected(VideoQuality.GIF) },
              label = {
                Text(
                  text = VideoQuality.GIF.localizedLabel(),
                  maxLines = 1,
                  softWrap = false,
                )
              },
            )
            ExpandableToggleChip(
              label = moreLabel,
              selected = !state.selectedQuality.isAudioOnly && !state.selectedQuality.isGif,
              expanded = moreQualitiesExpanded,
              onClick = { moreQualitiesExpanded = !moreQualitiesExpanded },
              contentDescription =
                if (moreQualitiesExpanded) "Hide video qualities" else "Show video qualities",
            )
          }

          ExpandableOptionsFlowRow(visible = moreQualitiesExpanded) {
            VideoQuality.entries
              .filterNot { it.isAudioOnly || it.isGif }
              .forEach { quality ->
                FilterChip(
                  selected = state.selectedQuality == quality,
                  onClick = {
                    onQualitySelected(quality)
                    moreQualitiesExpanded = false
                  },
                  label = { Text(labelFor(quality)) },
                )
              }
          }
        }
      }

      item {
        if (state.selectedQuality.isAudioOnly) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
              itemVerticalAlignment = Alignment.CenterVertically,
            ) {
              AudioFormat.entries.forEach { format ->
                FilterChip(
                  selected = state.selectedAudioFormat == format,
                  onClick = { onAudioFormatSelected(format) },
                  label = { Text(stringResource(R.string.format_chip_label, format.label)) },
                )
              }
              ExpandableToggleChip(
                label = stringResource(R.string.audio_lang_chip_label, state.selectedAudioLanguage.localizedLabel()),
                selected = state.selectedAudioLanguage != MediaLanguagePreference.AUTO,
                expanded = audioLangExpanded,
                onClick = {
                  audioLangExpanded = !audioLangExpanded
                  subLangExpanded = false
                },
                contentDescription =
                  if (audioLangExpanded) "Hide audio track options" else "Show audio track options",
              )
              FilterChip(
                selected = state.isCutSectionEnabled,
                onClick = { onCutSectionEnabledChanged(!state.isCutSectionEnabled) },
                leadingIcon = {
                  Icon(
                    Icons.Default.ContentCut,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.label_cut_fragment)) },
              )
            }
            ExpandableOptionsFlowRow(visible = audioLangExpanded) {
              MediaLanguagePreference.entries.forEach { lang ->
                FilterChip(
                  selected = state.selectedAudioLanguage == lang,
                  onClick = {
                    onAudioLanguageSelected(lang)
                    audioLangExpanded = false
                  },
                  label = { Text(lang.localizedLabel()) },
                )
              }
            }
          }
        } else if (state.selectedQuality.isGif) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = state.isCutSectionEnabled,
              onClick = { onCutSectionEnabledChanged(!state.isCutSectionEnabled) },
              leadingIcon = {
                Icon(
                  Icons.Default.ContentCut,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(stringResource(R.string.label_cut_fragment), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ScrollableChipRow {
              FilterChip(
                selected = state.includeSubtitles,
                onClick = {
                  val next = !state.includeSubtitles
                  onIncludeSubtitlesChanged(next)
                  if (!next) subLangExpanded = false
                },
                label = { Text(stringResource(R.string.action_subtitles_full), maxLines = 1, softWrap = false) },
              )
              if (state.includeSubtitles) {
                ExpandableToggleChip(
                  label = stringResource(R.string.sub_lang_chip_label, state.selectedSubtitleLanguage.localizedLabel()),
                  selected = state.selectedSubtitleLanguage != MediaLanguagePreference.AUTO,
                  expanded = subLangExpanded,
                  onClick = {
                    val next = !subLangExpanded
                    subLangExpanded = next
                    if (next) audioLangExpanded = false
                  },
                  contentDescription =
                    if (subLangExpanded) "Hide subtitle language options" else "Show subtitle language options",
                )
              }
              ExpandableToggleChip(
                label = stringResource(R.string.audio_lang_chip_label, state.selectedAudioLanguage.localizedLabel()),
                selected = state.selectedAudioLanguage != MediaLanguagePreference.AUTO,
                expanded = audioLangExpanded,
                onClick = {
                  val next = !audioLangExpanded
                  audioLangExpanded = next
                  if (next) subLangExpanded = false
                },
                contentDescription =
                  if (audioLangExpanded) "Hide audio track options" else "Show audio track options",
              )
              FilterChip(
                selected = state.isCutSectionEnabled,
                onClick = { onCutSectionEnabledChanged(!state.isCutSectionEnabled) },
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
            ExpandableOptionsFlowRow(visible = audioLangExpanded) {
              MediaLanguagePreference.entries.forEach { lang ->
                FilterChip(
                  selected = state.selectedAudioLanguage == lang,
                  onClick = {
                    onAudioLanguageSelected(lang)
                    audioLangExpanded = false
                  },
                  label = { Text(lang.localizedLabel()) },
                )
              }
            }
            ExpandableOptionsFlowRow(visible = state.includeSubtitles && subLangExpanded) {
              MediaLanguagePreference.entries.forEach { lang ->
                FilterChip(
                  selected = state.selectedSubtitleLanguage == lang,
                  onClick = {
                    onSubtitleLanguageSelected(lang)
                    subLangExpanded = false
                  },
                  label = { Text(lang.localizedLabel()) },
                )
              }
            }
          }
        }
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

      item {
        when {
          state.isDownloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  focusManager.clearFocus()
                  onDownloadClicked()
                },
                enabled = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_to_queue))
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FilledTonalButton(
                  onClick = onPauseClicked,
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Pause, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_pause))
                }
                Button(
                  onClick = onCancelClicked,
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_cancel))
                }
              }
            }
          }
          state.isPaused -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (state.urlInput.isNotBlank()) {
                OutlinedButton(
                  onClick = {
                    focusManager.clearFocus()
                    onDownloadClicked()
                  },
                  enabled = state.engineInitState is EngineInitState.Ready,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(Icons.Default.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_add_to_queue))
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = onResumeClicked,
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.PlayArrow, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_resume))
                }
                Button(
                  onClick = onCancelPausedClicked,
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_cancel))
                }
              }
            }
          }
          else -> {
            Button(
              onClick = {
                focusManager.clearFocus()
                onDownloadClicked()
              },
              enabled = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.Download, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.action_download))
            }
          }
        }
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
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.loading_playlist_items),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onCancelPlaylistLoad) {
                Text(stringResource(R.string.action_cancel))
              }
            }
          }
        }
      }

      if (state.isDownloading || state.isPaused || state.statusMessage != null) {
        item {
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (state.isDownloading || state.isPaused) {
                val displayTask = state.activeTask ?: state.pausedTask?.task
                displayTask?.let { task ->
                  val rangeTag = task.options.timeRange?.let { " • ${it.displayLabel()}" }.orEmpty()
                  val sponsorTag = if (task.options.removeSponsors) " • SponsorBlock" else ""
                  Text(
                    text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag • ${task.options.customTitle ?: task.options.url}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                LinearProgressIndicator(
                  progress = { state.progressPercent / 100f },
                  modifier = Modifier.fillMaxWidth(),
                )
                if (state.isPaused) {
                  Text(
                    text = stringResource(R.string.progress_paused_percent, state.progressPercent.toInt()),
                    style = MaterialTheme.typography.labelLarge,
                  )
                } else {
                  val etaFormatted = formatEta(state.etaSeconds)
                  val etaText =
                    if (etaFormatted.isNotEmpty()) {
                      stringResource(R.string.eta_left_suffix, etaFormatted)
                    } else {
                      ""
                    }
                  Text(
                    text =
                      stringResource(
                        R.string.progress_percent_eta,
                        state.progressPercent.toInt(),
                        etaText,
                      ),
                    style = MaterialTheme.typography.labelLarge,
                  )
                }
              }
              if (!state.statusMessage.isNullOrBlank()) {
                Text(
                  text = state.statusMessage,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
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
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = state.errorMessage,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                  Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
              )
              if (state.canRetryLastFailed) {
                Button(
                  onClick = onRetryLastFailed,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.action_retry_download))
                }
              }
              state.lastFailedUrl?.let { failedUrl ->
                FilledTonalButton(
                  onClick = { onOpenUrlInBrowser(failedUrl) },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.btn_open_in_browser_detect_video))
                }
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
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                IconButton(
                  onClick = { selectedItemIds = emptySet() },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
                }
                Text(
                  text = stringResource(R.string.multiselect_count, selectedItems.size),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = {
                    val allVisibleIds = visibleItemsSnapshot.mapTo(HashSet()) { it.id }
                    selectedItemIds =
                      if (allVisibleIds.isNotEmpty() && selectedItemIds.containsAll(allVisibleIds)) {
                        emptySet()
                      } else {
                        allVisibleIds
                      }
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.multiselect_select_all))
                }
                IconButton(
                  onClick = {
                    if (selectedItems.isNotEmpty()) {
                      onBulkShareItems(selectedItems)
                    }
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
                }
                IconButton(
                  onClick = {
                    if (selectedItems.isNotEmpty()) {
                      showBulkMoveDialog = true
                    }
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(Icons.Default.Folder, contentDescription = stringResource(R.string.multiselect_move))
                }
                IconButton(
                  onClick = {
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
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        } else {
        item {
          var showSortMenu by remember { mutableStateOf(false) }
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = stringResource(R.string.downloaded_files_header, state.downloadedItems.size),
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = {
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
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.search_history_hint),
                tint =
                  if (showSearchBox) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                modifier = Modifier.size(20.dp),
              )
            }
            Box {
              IconButton(
                onClick = { showSortMenu = true },
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Sort,
                  contentDescription = stringResource(R.string.history_sort_filter),
                  tint =
                    if (state.hasActiveHistorySortOrFilter) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  modifier = Modifier.size(20.dp),
                )
              }
              DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false },
              ) {
                DropdownMenuItem(
                  text = {
                    Text(
                      stringResource(R.string.history_sort_section),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  },
                  onClick = {},
                  enabled = false,
                )
                listOf(
                  HistorySortOrder.NEWEST to R.string.history_sort_newest,
                  HistorySortOrder.OLDEST to R.string.history_sort_oldest,
                  HistorySortOrder.LARGEST to R.string.history_sort_largest,
                  HistorySortOrder.NAME to R.string.history_sort_name,
                ).forEach { (order, labelRes) ->
                  DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    trailingIcon = {
                      if (state.historySortOrder == order) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                    },
                    onClick = {
                      onHistorySortOrderSelected(order)
                      showSortMenu = false
                    },
                  )
                }
                HorizontalDivider()
                DropdownMenuItem(
                  text = {
                    Text(
                      stringResource(R.string.history_filter_size),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  },
                  onClick = {},
                  enabled = false,
                )
                listOf(
                  HistorySizeFilter.ANY to R.string.history_filter_size_any,
                  HistorySizeFilter.OVER_50_MB to R.string.history_filter_size_50,
                  HistorySizeFilter.OVER_200_MB to R.string.history_filter_size_200,
                ).forEach { (filter, labelRes) ->
                  DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    trailingIcon = {
                      if (state.historySizeFilter == filter) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                    },
                    onClick = {
                      onHistorySizeFilterSelected(filter)
                      showSortMenu = false
                    },
                  )
                }
                HorizontalDivider()
                DropdownMenuItem(
                  text = {
                    Text(
                      stringResource(R.string.history_filter_date),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  },
                  onClick = {},
                  enabled = false,
                )
                listOf(
                  HistoryDateFilter.ANY to R.string.history_filter_date_any,
                  HistoryDateFilter.LAST_7_DAYS to R.string.history_filter_date_7d,
                  HistoryDateFilter.OLDER_THAN_30_DAYS to R.string.history_filter_date_30d,
                ).forEach { (filter, labelRes) ->
                  DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    trailingIcon = {
                      if (state.historyDateFilter == filter) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                    },
                    onClick = {
                      onHistoryDateFilterSelected(filter)
                      showSortMenu = false
                    },
                  )
                }
                if (availableFolders.size > 1) {
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = {
                      Text(
                        stringResource(R.string.history_filter_folder),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    },
                    onClick = {},
                    enabled = false,
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.history_filter_folder_all)) },
                    trailingIcon = {
                      if (state.historyFolderFilter.isNullOrBlank()) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      }
                    },
                    onClick = {
                      onHistoryFolderFilterSelected(null)
                      showSortMenu = false
                    },
                  )
                  availableFolders.forEach { folder ->
                    DropdownMenuItem(
                      text = {
                        Text(
                          folder.substringAfterLast('/'),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      },
                      trailingIcon = {
                        if (state.historyFolderFilter.equals(folder, ignoreCase = true)) {
                          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                      },
                      onClick = {
                        onHistoryFolderFilterSelected(folder)
                        showSortMenu = false
                      },
                    )
                  }
                }
                if (state.hasActiveHistorySortOrFilter) {
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = {
                      Text(
                        stringResource(R.string.history_reset_filters),
                        color = MaterialTheme.colorScheme.primary,
                      )
                    },
                    onClick = {
                      onResetHistorySortAndFilters()
                      showSortMenu = false
                    },
                  )
                }
              }
            }
            IconButton(
              onClick = onClearHistory,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.DeleteSweep,
                contentDescription = stringResource(R.string.clear_history),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
        }

        if (state.isProcessingLocalMedia) {
          item(key = "local_processing_indicator") {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScrollableChipRow {
              HistoryMediaFilter.entries.forEach { filter ->
                FilterChip(
                  selected = state.historyFilter == filter,
                  onClick = { onHistoryFilterSelected(filter) },
                  label = {
                    Text(
                      text = filter.localizedLabel(),
                      maxLines = 1,
                      softWrap = false,
                    )
                  },
                )
              }
            }
            AnimatedVisibility(visible = showSearchBox) {
              OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onHistorySearchQueryChanged,
                placeholder = {
                  Text(
                    text = stringResource(R.string.search_history_hint),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                trailingIcon = {
                  IconButton(
                    onClick = {
                      if (state.historySearchQuery.isNotEmpty()) {
                        onHistorySearchQueryChanged("")
                      } else {
                        historySearchExpanded = false
                        focusManager.clearFocus()
                      }
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Default.Close,
                      contentDescription = stringResource(R.string.action_clear),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        val visibleItems = state.filteredDownloadedItems
        if (visibleItems.isEmpty()) {
          item {
            Text(
              text = stringResource(R.string.no_matching_files),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 8.dp),
            )
          }
        } else {
          items(visibleItems, key = { it.id }) { item ->
            val selected = item.id in selectedItemIds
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

      item { Spacer(modifier = Modifier.height(16.dp)) }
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
      onToggleOpdsCatalog = onToggleOpdsCatalog,
      onRemoveOpdsCatalog = onRemoveOpdsCatalog,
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

@Composable
private fun ClipboardBanner(
  url: String,
  onPaste: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(R.string.clipboard_link_found),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
          Icon(
            Icons.Default.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
      }
      Text(
        text = url,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPaste, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_paste))
        }
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_download))
        }
      }
    }
  }
}

@Composable
private fun VideoPreviewCard(
  preview: VideoPreviewInfo,
  onRefresh: () -> Unit,
) {
  val context = LocalContext.current
  val thumbnailBitmap by
    produceState<ImageBitmap?>(initialValue = null, key1 = preview.thumbnailUrl) {
      value = preview.thumbnailUrl?.let { RemoteImageCache.load(it, context) }
    }
  val durationLabel = preview.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) }
  val metaLine =
    listOfNotNull(
      durationLabel,
      preview.uploader?.takeIf { it.isNotBlank() },
    ).joinToString(" • ")

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .width(116.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = thumbnailBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp,
            contentDescription = preview.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(28.dp),
          )
        }
        if (durationLabel != null) {
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.74f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
          ) {
            Text(
              text = durationLabel,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = preview.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Medium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (metaLine.isNotEmpty()) {
          Text(
            text = metaLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onRefresh,
        modifier = Modifier.size(30.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Refresh,
          contentDescription = "Refresh preview",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun TimeRangeSelectorCard(
  startInput: String,
  endInput: String,
  onStartChanged: (String) -> Unit,
  onEndChanged: (String) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val parseResult = remember(startInput, endInput) { TimeRangeParser.parse(startInput, endInput) }
  val isError = parseResult is TimeRangeParseResult.Error

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.ContentCut,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.time_interval_title),
          style = MaterialTheme.typography.titleSmall,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = startInput,
          onValueChange = onStartChanged,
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
          isError = isError,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = endInput,
          onValueChange = onEndChanged,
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
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          isError = isError,
          modifier = Modifier.weight(1f),
        )
      }

      val helperText =
        when (parseResult) {
          TimeRangeParseResult.Empty ->
            stringResource(R.string.time_interval_hint)
          is TimeRangeParseResult.Error -> parseResult.message
          is TimeRangeParseResult.Valid ->
            parseResult.range.displayLabel()
        }
      Text(
        text = helperText,
        style = MaterialTheme.typography.bodySmall,
        color =
          when (parseResult) {
            is TimeRangeParseResult.Error -> MaterialTheme.colorScheme.error
            is TimeRangeParseResult.Valid -> MaterialTheme.colorScheme.primary
            TimeRangeParseResult.Empty -> MaterialTheme.colorScheme.onSurfaceVariant
          },
      )
    }
  }
}

@Composable
private fun ActiveQueueSection(
  queuedTasks: List<QueuedDownloadTask>,
  onMoveToTop: (String) -> Unit,
  onRemove: (String) -> Unit,
  onClearAll: () -> Unit,
) {
  var showAll by remember { mutableStateOf(false) }
  val visibleTasks = if (showAll || queuedTasks.size <= 8) queuedTasks else queuedTasks.take(8)

  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(R.string.queued_header, queuedTasks.size),
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClearAll) {
          Text(stringResource(R.string.action_clear))
        }
      }
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        visibleTasks.forEachIndexed { index, task ->
          var showTaskMenu by remember(task.id) { mutableStateOf(false) }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = task.options.customTitle ?: task.options.url,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val rangeTag = task.options.timeRange?.let { " • ${it.displayLabel()}" }.orEmpty()
              val sponsorTag = if (task.options.removeSponsors) " • SponsorBlock" else ""
              val folderTag = task.options.customSubfolder?.let { " • $it" }.orEmpty()
              Text(
                text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag$folderTag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Box {
              IconButton(onClick = { showTaskMenu = true }) {
                Icon(
                  Icons.Default.MoreVert,
                  contentDescription = stringResource(R.string.action_more_options),
                )
              }
              DropdownMenu(
                expanded = showTaskMenu,
                onDismissRequest = { showTaskMenu = false },
              ) {
                if (index > 0) {
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_to_top)) },
                    leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) },
                    onClick = {
                      showTaskMenu = false
                      onMoveToTop(task.id)
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.action_remove_from_queue)) },
                  leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                  onClick = {
                    showTaskMenu = false
                    onRemove(task.id)
                  },
                )
              }
            }
          }
        }
        if (queuedTasks.size > 8) {
          TextButton(onClick = { showAll = !showAll }) {
            Text(
              if (showAll) {
                stringResource(R.string.show_less)
              } else {
                stringResource(R.string.show_all_count, queuedTasks.size)
              },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPickerSheet(
  playlist: PlaylistInfo,
  selectedUrls: Set<String>,
  qualityLabel: String,
  onToggleEntry: (String) -> Unit,
  onSelectAll: () -> Unit,
  onDeselectAll: () -> Unit,
  onDownloadSelected: () -> Unit,
  onDismiss: () -> Unit,
) {
  val selectedCount = playlist.entries.count { it.url in selectedUrls }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = playlist.title.ifBlank { "Playlist" },
        style = MaterialTheme.typography.titleLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = stringResource(R.string.playlist_summary, playlist.entries.size, selectedCount, qualityLabel),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) }
        TextButton(onClick = onDeselectAll) { Text(stringResource(R.string.action_deselect_all)) }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(playlist.entries.size, key = { idx -> playlist.entries[idx].url }) { idx ->
          val entry = playlist.entries[idx]
          val checked = entry.url in selectedUrls
          PlaylistEntryRow(
            index = idx + 1,
            entry = entry,
            checked = checked,
            onToggle = { onToggleEntry(entry.url) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_cancel))
        }
        Button(
          onClick = onDownloadSelected,
          enabled = selectedCount > 0,
          modifier = Modifier.weight(1f),
        ) {
          Text(stringResource(R.string.action_download_count, selectedCount))
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
private fun PlaylistEntryRow(
  index: Int,
  entry: PlaylistEntry,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(checked = checked, onCheckedChange = { onToggle() })
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "$index. ${entry.title}",
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      val meta =
        listOfNotNull(
          entry.durationSeconds?.let(::formatPlaylistDuration),
          entry.uploader,
        ).joinToString(" • ")
      if (meta.isNotEmpty()) {
        Text(
          text = meta,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun formatPlaylistDuration(totalSeconds: Int): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  val seconds = totalSeconds % 60
  return if (hours > 0) {
    String.format("%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format("%02d:%02d", minutes, seconds)
  }
}

@Composable
private fun CompletedDownloadBanner(
  item: DownloadedItem,
  compact: Boolean,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    modifier =
      Modifier.fillMaxWidth()
        .animateContentSize()
        .then(if (compact) Modifier.clickable(onClick = onOpen) else Modifier),
  ) {
    if (compact) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.completed_prefix, item.fileName),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Hide notification",
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    } else {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.download_complete_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.action_cancel),
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Text(
          text = "${item.fileName} (${formatFileSize(item.sizeBytes)})",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.saved_to_location, item.savedLocation),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_open))
          }
          OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_share))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadedItemCard(
  item: DownloadedItem,
  selectionMode: Boolean = false,
  selected: Boolean = false,
  onOpen: () -> Unit,
  onLongPress: () -> Unit = {},
  onShare: () -> Unit,
  onOpenExternal: () -> Unit = onOpen,
  onRenameMove: () -> Unit,
  onPostProcess: () -> Unit,
  onRemoveFromHistory: () -> Unit,
  onDelete: () -> Unit,
) {
  var showItemMenu by remember(item.id) { mutableStateOf(false) }
  val isVideo = item.mimeType.startsWith("video/")

  Card(
    colors =
      if (selected) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
      } else {
        CardDefaults.cardColors()
      },
    modifier =
      Modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = onOpen,
          onLongClick = onLongPress,
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (selectionMode) {
        Checkbox(
          checked = selected,
          onCheckedChange = { onOpen() },
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = item.fileName,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${formatFileSize(item.sizeBytes)} • ${item.savedLocation}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!selectionMode) {
      Box {
        IconButton(onClick = { showItemMenu = true }) {
          Icon(
            Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.action_more_options),
          )
        }
        DropdownMenu(
          expanded = showItemMenu,
          onDismissRequest = { showItemMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_open)) },
            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onOpen()
            },
          )
          if (PlayerFormatHelper.supportsInAppPlayback(item.mimeType)) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
              onClick = {
                showItemMenu = false
                onOpenExternal()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_share)) },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onShare()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename_move)) },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onRenameMove()
            },
          )
          if (isVideo) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_post_process)) },
              leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null) },
              onClick = {
                showItemMenu = false
                onPostProcess()
              },
            )
          }
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_remove_from_history)) },
            leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onRemoveFromHistory()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.action_delete_file),
                color = MaterialTheme.colorScheme.error,
              )
            },
            leadingIcon = {
              Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
            },
            onClick = {
              showItemMenu = false
              onDelete()
            },
          )
        }
      }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RenameMoveFileDialog(
  item: DownloadedItem,
  onConfirm: (newBaseName: String?, newSubfolder: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialBase = remember(item.id) { item.fileName.substringBeforeLast('.') }
  val initialSub =
    remember(item.id) { DownloadPathHelper.extractSubfolderFromLocation(item.savedLocation) }
  var baseNameInput by remember(item.id) { mutableStateOf(initialBase) }
  var subfolderInput by remember(item.id) { mutableStateOf(initialSub) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_rename_move_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = baseNameInput,
          onValueChange = { baseNameInput = it },
          label = { Text(stringResource(R.string.label_custom_filename)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = subfolderInput,
          onValueChange = { subfolderInput = it },
          label = { Text(stringResource(R.string.label_custom_subfolder)) },
          placeholder = { Text(stringResource(R.string.hint_custom_subfolder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        val presets =
          listOf(
            stringResource(R.string.preset_folder_movies),
            stringResource(R.string.preset_folder_music),
            stringResource(R.string.preset_folder_courses),
          )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          presets.forEach { preset ->
            FilterChip(
              selected = subfolderInput.equals(preset, ignoreCase = true),
              onClick = {
                subfolderInput = if (subfolderInput.equals(preset, ignoreCase = true)) "" else preset
              },
              label = { Text(preset) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(baseNameInput, subfolderInput) }) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EngineSettingsSheet(
  state: MainUiState,
  onDismiss: () -> Unit,
  onAutoDownloadSharedChanged: (Boolean) -> Unit,
  onRemoveSponsorsChanged: (Boolean) -> Unit,
  onEmbedAudioMetadataChanged: (Boolean) -> Unit,
  onEmbedLyricsChanged: (Boolean) -> Unit,
  onAudioBitrateSelected: (AudioBitrate) -> Unit,
  onWifiOnlyDownloadsChanged: (Boolean) -> Unit,
  onAutoCheckAppUpdatesChanged: (Boolean) -> Unit,
  onCheckAppUpdatesClicked: () -> Unit,
  onOpenAppUpdateDialog: () -> Unit,
  onUpdateChannelSelected: (EngineUpdateChannel) -> Unit,
  onUpdateEngineClicked: () -> Unit,
  onClearCacheClicked: () -> Unit,
  onAttachCookiesClicked: () -> Unit,
  onClearCookiesClicked: () -> Unit,
  onUseBrowserCookiesChanged: (Boolean) -> Unit,
  onOpenYouTubeSignIn: () -> Unit,
  onChooseDownloadFolderClicked: () -> Unit,
  onResetDownloadFolderClicked: () -> Unit,
  onShowCookiesHelp: () -> Unit,
  onProxyUrlSaved: (String) -> Boolean = { true },
  onCheckProxyClicked: (String) -> Unit = {},
  onProxyInputEditedOrCleared: () -> Unit = {},
  onDownloadSpeedLimitSaved: (String) -> Boolean = { true },
  onOpdsCatalogUrlSaved: (String) -> Unit = {},
  onAddOpdsCatalog: (String, String) -> Boolean = { _, _ -> false },
  onToggleOpdsCatalog: (String) -> Unit = {},
  onRemoveOpdsCatalog: (String) -> Unit = {},
  onThemeModeSelected: (AppThemeMode) -> Unit = {},
  onDynamicColorChanged: (Boolean) -> Unit = {},
  onAppLanguageSelected: (AppLanguage) -> Unit = {},
  onScheduleEnabledChanged: (Boolean) -> Unit = {},
  onScheduleWindowChanged: (Int, Int) -> Unit = { _, _ -> },
  onChargingOnlyDownloadsChanged: (Boolean) -> Unit = {},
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
  onDeleteItemsBulk: (List<DownloadedItem>) -> Unit = {},
) {
  var showStorageCleanupDialog by remember { mutableStateOf(false) }
  var proxyInput by rememberSaveable(state.proxyUrl) { mutableStateOf(state.proxyUrl) }
  var proxyInvalid by remember { mutableStateOf(false) }
  var speedLimitInput by rememberSaveable(state.downloadSpeedLimit) { mutableStateOf(state.downloadSpeedLimit) }
  var speedLimitInvalid by remember { mutableStateOf(false) }
  var opdsInput by rememberSaveable(state.opdsCatalogUrl) { mutableStateOf(state.opdsCatalogUrl) }
  var opdsNameInput by rememberSaveable { mutableStateOf("") }
  var opdsInvalid by remember { mutableStateOf(false) }
  var customUaInput by rememberSaveable(state.browserCustomUserAgent) { mutableStateOf(state.browserCustomUserAgent) }

  var appearanceExpanded by rememberSaveable { mutableStateOf(true) }
  var downloadsExpanded by rememberSaveable { mutableStateOf(true) }
  var networkExpanded by rememberSaveable { mutableStateOf(false) }
  var browserExpanded by rememberSaveable { mutableStateOf(false) }
  var booksExpanded by rememberSaveable { mutableStateOf(false) }
  var dataExpanded by rememberSaveable { mutableStateOf(false) }
  var updatesExpanded by rememberSaveable { mutableStateOf(false) }
  var engineExpanded by rememberSaveable { mutableStateOf(false) }

  val defaultSummary = stringResource(R.string.settings_summary_default)
  val appearanceSummary =
    "${state.themeMode.localizedLabel()} • ${state.appLanguage.localizedLabel()}"
  val downloadsSummary =
    buildList {
      if (state.downloadFolderUri != null) {
        add(state.downloadFolderLabel ?: stringResource(R.string.settings_download_folder_custom_fallback))
      } else {
        add(defaultSummary)
      }
      if (state.removeSponsors) add("SponsorBlock")
    }.joinToString(" • ")
  val proxySummaryTag =
    when {
      state.proxyUrl.isBlank() -> null
      state.proxyCheckResult is ProxyCheckResult.Success ->
        stringResource(R.string.settings_summary_proxy_ping, state.proxyCheckResult.latencyMs)
      else -> stringResource(R.string.settings_summary_proxy_on)
    }
  val limitSummaryTag =
    SpeedLimitParser.ytDlpLimitRateArg(state.downloadSpeedLimit)?.let {
      stringResource(R.string.settings_summary_limit, it)
    }
  val scheduleSummaryTag =
    if (state.scheduleEnabled) {
      DownloadScheduleConfig(
        enabled = true,
        startHour = state.scheduleStartHour,
        endHour = state.scheduleEndHour,
      ).formatWindow()
    } else {
      null
    }
  val networkSummary =
    buildList {
      proxySummaryTag?.let(::add)
      limitSummaryTag?.let(::add)
      add("${state.concurrentFragments}x")
      if (state.wifiOnlyDownloads) add("Wi‑Fi")
      scheduleSummaryTag?.let(::add)
      if (state.chargingOnlyDownloads) add(stringResource(R.string.settings_summary_charging))
    }.joinToString(" • ").ifEmpty { defaultSummary }
  val booksSummary =
    when {
      state.opdsCatalogs.isEmpty() -> defaultSummary
      state.opdsCatalogs.size == 1 ->
        runCatching { Uri.parse(state.opdsCatalogs.first().url).host?.removePrefix("www.") }.getOrNull()
          ?: state.opdsCatalogs.first().name
      else -> "${state.opdsCatalogs.count { it.enabled }}/${state.opdsCatalogs.size}"
    }
  val updatesSummary =
    buildList {
      add("v${state.currentAppVersion}")
      state.availableAppUpdate?.let { add(it.tagName) }
    }.joinToString(" • ")
  val engineSummary =
    buildList {
      add(state.engineVersion ?: stringResource(R.string.settings_ytdlp_unknown))
      if (state.hasCookies) add(stringResource(R.string.settings_summary_cookies))
    }.joinToString(" • ")

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
      )

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_appearance),
        summary = appearanceSummary,
        expanded = appearanceExpanded,
        onToggle = { appearanceExpanded = !appearanceExpanded },
      ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_theme_label), style = MaterialTheme.typography.bodyLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AppThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = state.themeMode == mode,
              onClick = { onThemeModeSelected(mode) },
              label = { Text(mode.localizedLabel()) },
            )
          }
        }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyLarge)
            Text(
              stringResource(R.string.settings_dynamic_color_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = state.dynamicColorEnabled,
            onCheckedChange = onDynamicColorChanged,
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_language_label), style = MaterialTheme.typography.bodyLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AppLanguage.entries.forEach { language ->
            FilterChip(
              selected = state.appLanguage == language,
              onClick = { onAppLanguageSelected(language) },
              label = { Text(language.localizedLabel()) },
            )
          }
        }
      }

      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_network),
        summary = networkSummary,
        expanded = networkExpanded,
        onToggle = { networkExpanded = !networkExpanded },
      ) {
      OutlinedTextField(
        value = proxyInput,
        onValueChange = {
          proxyInput = it
          proxyInvalid = false
          onProxyInputEditedOrCleared()
        },
        label = {
          Text(
            text = stringResource(R.string.settings_proxy_label),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        placeholder = {
          Text(
            text = stringResource(R.string.settings_proxy_hint),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        isError = proxyInvalid,
        supportingText =
          if (proxyInvalid) {
            { Text(stringResource(R.string.settings_proxy_error)) }
          } else {
            null
          },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = {
            proxyInvalid = !onProxyUrlSaved(proxyInput)
          },
        ) {
          Text(stringResource(R.string.action_save))
        }
        OutlinedButton(
          onClick = { onCheckProxyClicked(proxyInput) },
          enabled = !state.isTestingProxy && proxyInput.isNotBlank(),
        ) {
          if (state.isTestingProxy) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.proxy_checking))
          } else {
            Text(stringResource(R.string.action_check_proxy))
          }
        }
        if (proxyInput.isNotBlank() || state.proxyUrl.isNotBlank()) {
          OutlinedButton(
            onClick = {
              proxyInput = ""
              proxyInvalid = false
              onProxyInputEditedOrCleared()
              onProxyUrlSaved("")
            },
          ) {
            Text(stringResource(R.string.action_clear))
          }
        }
      }
      state.proxyCheckResult?.let { checkResult ->
        val (message, isError) =
          when (checkResult) {
            is ProxyCheckResult.Success ->
              stringResource(R.string.proxy_check_ok, checkResult.latencyMs) to false
            ProxyCheckResult.EmptyOrInvalid ->
              stringResource(R.string.proxy_check_invalid) to true
            is ProxyCheckResult.Failure ->
              stringResource(R.string.proxy_check_failed, checkResult.reason) to true
          }
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_wifi_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_wifi_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.wifiOnlyDownloads,
          onCheckedChange = onWifiOnlyDownloadsChanged,
        )
      }
      OutlinedTextField(
        value = speedLimitInput,
        onValueChange = {
          speedLimitInput = it
          speedLimitInvalid = false
        },
        label = {
          Text(
            text = stringResource(R.string.settings_speed_limit_label),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        placeholder = {
          Text(
            text = stringResource(R.string.settings_speed_limit_hint),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        isError = speedLimitInvalid,
        supportingText =
          when {
            speedLimitInvalid -> {
              { Text(stringResource(R.string.settings_speed_limit_error)) }
            }
            state.downloadSpeedLimit.isNotBlank() -> {
              SpeedLimitParser.ytDlpLimitRateArg(state.downloadSpeedLimit)?.let { rateArg ->
                { Text(stringResource(R.string.settings_speed_limit_active, rateArg)) }
              }
            }
            else -> null
          },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions =
          KeyboardActions(
            onDone = { speedLimitInvalid = !onDownloadSpeedLimitSaved(speedLimitInput) },
          ),
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
          onClick = { speedLimitInvalid = !onDownloadSpeedLimitSaved(speedLimitInput) },
        ) {
          Text(stringResource(R.string.action_save))
        }
        if (speedLimitInput.isNotBlank() || state.downloadSpeedLimit.isNotBlank()) {
          OutlinedButton(
            onClick = {
              speedLimitInput = ""
              speedLimitInvalid = false
              onDownloadSpeedLimitSaved("")
            },
          ) {
            Text(stringResource(R.string.action_clear))
          }
        }
      }
      HorizontalDivider()
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_schedule_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_schedule_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.scheduleEnabled,
          onCheckedChange = onScheduleEnabledChanged,
        )
      }
      AnimatedVisibility(visible = state.scheduleEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(1 to 7, 0 to 6, 23 to 8).forEach { (start, end) ->
              val presetLabel =
                DownloadScheduleConfig(enabled = true, startHour = start, endHour = end).formatWindow()
              FilterChip(
                selected = state.scheduleStartHour == start && state.scheduleEndHour == end,
                onClick = { onScheduleWindowChanged(start, end) },
                label = { Text(presetLabel) },
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ScheduleHourStepper(
              label = stringResource(R.string.settings_schedule_start),
              hour = state.scheduleStartHour,
              onHourChange = { nextStart -> onScheduleWindowChanged(nextStart, state.scheduleEndHour) },
              modifier = Modifier.weight(1f),
            )
            ScheduleHourStepper(
              label = stringResource(R.string.settings_schedule_end),
              hour = state.scheduleEndHour,
              onHourChange = { nextEnd -> onScheduleWindowChanged(state.scheduleStartHour, nextEnd) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_charging_only_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_charging_only_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.chargingOnlyDownloads,
          onCheckedChange = onChargingOnlyDownloadsChanged,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_strip_tracking_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_strip_tracking_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.stripTrackingParams,
          onCheckedChange = onStripTrackingParamsChanged,
        )
      }
      HorizontalDivider()
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          stringResource(R.string.settings_concurrent_fragments_title),
          style = MaterialTheme.typography.bodyLarge,
        )
        Text(
          stringResource(R.string.settings_concurrent_fragments_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          CONCURRENT_FRAGMENT_OPTIONS.forEach { count ->
            FilterChip(
              selected = state.concurrentFragments == count,
              onClick = { onConcurrentFragmentsSelected(count) },
              label = { Text("${count}x") },
            )
          }
        }
      }
      HorizontalDivider()
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            stringResource(R.string.settings_skip_duplicates_title),
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            stringResource(R.string.settings_skip_duplicates_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.skipDuplicatesEnabled,
          onCheckedChange = onSkipDuplicatesChanged,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          stringResource(R.string.settings_archive_count, state.archiveCount),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.archiveCount > 0) {
          TextButton(onClick = onClearArchiveClicked) {
            Text(stringResource(R.string.action_clear))
          }
        }
      }
      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_browser),
        summary = "${state.browserSearchEngine.localizedLabel()} • ${state.browserUserAgentProfile.localizedLabel()}",
        expanded = browserExpanded,
        onToggle = { browserExpanded = !browserExpanded },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.settings_search_engine_label), style = MaterialTheme.typography.bodyLarge)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              BrowserSearchEngine.entries.forEach { engine ->
                FilterChip(
                  selected = state.browserSearchEngine == engine,
                  onClick = { onBrowserSearchEngineSelected(engine) },
                  label = { Text(engine.localizedLabel()) },
                )
              }
            }
          }
          HorizontalDivider()
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.settings_ua_profile_label), style = MaterialTheme.typography.bodyLarge)
            Text(
              stringResource(R.string.settings_ua_profile_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              BrowserUserAgentProfile.entries.forEach { profile ->
                FilterChip(
                  selected = state.browserUserAgentProfile == profile,
                  onClick = { onBrowserUserAgentProfileSelected(profile) },
                  label = { Text(profile.localizedLabel()) },
                )
              }
            }
            if (state.browserUserAgentProfile == BrowserUserAgentProfile.CUSTOM) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = customUaInput,
                  onValueChange = { customUaInput = it },
                  label = { Text(stringResource(R.string.settings_ua_custom_label)) },
                  placeholder = { Text(stringResource(R.string.settings_ua_custom_hint)) },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                  onClick = { onBrowserCustomUserAgentSaved(customUaInput) },
                ) {
                  Text(stringResource(R.string.action_save))
                }
              }
            }
          }
        }
      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_downloads),
        summary = downloadsSummary,
        expanded = downloadsExpanded,
        onToggle = { downloadsExpanded = !downloadsExpanded },
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_auto_share_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_auto_share_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.autoDownloadShared,
          onCheckedChange = onAutoDownloadSharedChanged,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_confirm_delete_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_confirm_delete_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.confirmBeforeDelete,
          onCheckedChange = onConfirmBeforeDeleteChanged,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_embed_artwork_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_embed_artwork_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.embedAudioMetadata,
          onCheckedChange = onEmbedAudioMetadataChanged,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_embed_lyrics_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_embed_lyrics_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.embedLyrics,
          onCheckedChange = onEmbedLyricsChanged,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_audio_bitrate_title), style = MaterialTheme.typography.bodyLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AudioBitrate.entries.forEach { bitrate ->
            FilterChip(
              selected = state.selectedAudioBitrate == bitrate,
              onClick = { onAudioBitrateSelected(bitrate) },
              label = { Text(bitrate.localizedLabel()) },
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_sponsorblock_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_sponsorblock_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.removeSponsors,
          onCheckedChange = onRemoveSponsorsChanged,
        )
      }

      Text(stringResource(R.string.settings_download_folder_title), style = MaterialTheme.typography.titleSmall)
      val customFolderFallback = stringResource(R.string.settings_download_folder_custom_fallback)
      Text(
        text =
          if (state.downloadFolderUri != null) {
            stringResource(
              R.string.settings_download_folder_custom,
              state.downloadFolderLabel ?: customFolderFallback,
            )
          } else {
            stringResource(R.string.settings_download_folder_default)
          },
        style = MaterialTheme.typography.bodySmall,
        color =
          if (state.downloadFolderUri != null) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onChooseDownloadFolderClicked,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            if (state.downloadFolderUri != null) {
              stringResource(R.string.settings_change_folder)
            } else {
              stringResource(R.string.settings_choose_folder)
            },
          )
        }
        if (state.downloadFolderUri != null) {
          OutlinedButton(onClick = onResetDownloadFolderClicked) {
            Text(stringResource(R.string.action_reset))
          }
        }
      }

      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_books),
        summary = booksSummary,
        expanded = booksExpanded,
        onToggle = { booksExpanded = !booksExpanded },
      ) {
        if (state.opdsCatalogs.isEmpty()) {
          Text(
            text = stringResource(R.string.settings_opds_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.opdsCatalogs.forEach { entry ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = entry.enabled,
                  onCheckedChange = { onToggleOpdsCatalog(entry.id) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onRemoveOpdsCatalog(entry.id) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
                }
              }
            }
          }
        }
        HorizontalDivider()
        OutlinedTextField(
          value = opdsNameInput,
          onValueChange = { opdsNameInput = it },
          label = { Text(stringResource(R.string.settings_opds_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = opdsInput,
          onValueChange = {
            opdsInput = it
            opdsInvalid = false
          },
          label = {
            Text(
              text = stringResource(R.string.settings_opds_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = stringResource(R.string.settings_opds_hint),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          isError = opdsInvalid,
          supportingText =
            if (opdsInvalid) {
              { Text(stringResource(R.string.settings_opds_invalid)) }
            } else {
              null
            },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
          onClick = {
            if (onAddOpdsCatalog(opdsNameInput, opdsInput)) {
              opdsNameInput = ""
              opdsInput = ""
              opdsInvalid = false
            } else {
              opdsInvalid = true
            }
          },
          enabled = opdsInput.isNotBlank(),
        ) {
          Text(stringResource(R.string.action_add))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.settings_opds_presets_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            OpdsCatalogCodec.PRESET_CATALOGS.forEach { preset ->
              val alreadyAdded = state.opdsCatalogs.any { it.url.equals(preset.url, ignoreCase = true) }
              FilterChip(
                selected = alreadyAdded,
                onClick = {
                  if (!alreadyAdded) {
                    onAddOpdsCatalog(preset.name, preset.url)
                  }
                },
                label = { Text(preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }
        }
      }

      val breakdown = state.storageBreakdown
      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_data),
        summary = formatFileSize(breakdown.grandTotalBytes),
        expanded = dataExpanded,
        onToggle = { dataExpanded = !dataExpanded },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.settings_storage_title),
            style = MaterialTheme.typography.bodyLarge,
          )
          StorageBreakdownRow(stringResource(R.string.settings_storage_video), breakdown.videoBytes)
          StorageBreakdownRow(stringResource(R.string.settings_storage_audio), breakdown.audioBytes)
          StorageBreakdownRow(stringResource(R.string.settings_storage_other), breakdown.otherBytes)
          StorageBreakdownRow(stringResource(R.string.settings_storage_cache), breakdown.cacheBytes)
          Text(
            text = stringResource(R.string.settings_storage_total, formatFileSize(breakdown.grandTotalBytes)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
              onClick = { showStorageCleanupDialog = true },
              enabled = state.downloadedItems.isNotEmpty() && !state.isDeletingBulk,
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.action_free_up_space), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = onClearCacheClicked,
              enabled = !state.isClearingCache && !state.isDownloading && !state.isPaused && breakdown.cacheBytes > 0L,
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.settings_clear_cache), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        HorizontalDivider()
        Text(
          text = stringResource(R.string.settings_backup_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.backupStatusMessage?.let { status ->
          Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = onExportBackupClicked,
            modifier = Modifier.weight(1f),
          ) {
            Text(stringResource(R.string.action_export_backup))
          }
          OutlinedButton(
            onClick = onImportBackupClicked,
            modifier = Modifier.weight(1f),
          ) {
            Text(stringResource(R.string.action_import_backup))
          }
        }
      }

      if (showStorageCleanupDialog) {
        StorageCleanupDialog(
          items = state.downloadedItems,
          onConfirmDelete = { toDelete ->
            showStorageCleanupDialog = false
            onDeleteItemsBulk(toDelete)
          },
          onDismiss = { showStorageCleanupDialog = false },
        )
      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_updates),
        summary = updatesSummary,
        expanded = updatesExpanded,
        onToggle = { updatesExpanded = !updatesExpanded },
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_auto_check_updates_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_auto_check_updates_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.autoCheckAppUpdates,
          onCheckedChange = onAutoCheckAppUpdatesChanged,
        )
      }
      state.appUpdateCheckStatus?.let { status ->
        Text(
          text = status,
          style = MaterialTheme.typography.bodySmall,
          color =
            if (status.contains("failed", ignoreCase = true)) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.primary
            },
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onCheckAppUpdatesClicked,
          enabled = !state.isCheckingAppUpdate && !state.isDownloadingAppUpdate,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            if (state.isCheckingAppUpdate) {
              stringResource(R.string.settings_checking_updates)
            } else {
              stringResource(R.string.settings_check_updates)
            },
          )
        }
        state.availableAppUpdate?.let { release ->
          FilledTonalButton(onClick = onOpenAppUpdateDialog) {
            Text(stringResource(R.string.settings_install_tag, release.tagName))
          }
        }
      }

      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_engine),
        summary = engineSummary,
        expanded = engineExpanded,
        onToggle = { engineExpanded = !engineExpanded },
      ) {
      Text(
        text =
          stringResource(
            R.string.settings_ytdlp_version,
            state.engineVersion ?: stringResource(R.string.settings_ytdlp_unknown),
          ),
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text = stringResource(R.string.settings_update_channel_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EngineUpdateChannel.entries.forEach { channel ->
          FilterChip(
            selected = state.updateChannel == channel,
            onClick = { onUpdateChannelSelected(channel) },
            label = { Text(channel.localizedLabel()) },
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onUpdateEngineClicked,
          enabled = !state.isUpdatingEngine && !state.isDownloading && !state.isPaused,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            if (state.isUpdatingEngine) {
              stringResource(R.string.settings_updating)
            } else {
              stringResource(R.string.action_update_engine)
            },
          )
        }
        OutlinedButton(
          onClick = onClearCacheClicked,
          enabled = !state.isClearingCache && !state.isDownloading && !state.isPaused,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            if (state.isClearingCache) {
              stringResource(R.string.settings_clearing)
            } else {
              stringResource(R.string.settings_clear_cache)
            },
          )
        }
      }

      HorizontalDivider()

      Text(stringResource(R.string.settings_site_cookies_title), style = MaterialTheme.typography.titleSmall)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_use_browser_cookies_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_use_browser_cookies_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.useBrowserCookies,
          onCheckedChange = onUseBrowserCookiesChanged,
        )
      }
      FilledTonalButton(
        onClick = onOpenYouTubeSignIn,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.settings_open_youtube_signin))
      }
      Text(
        text =
          if (state.hasCookies) {
            stringResource(R.string.settings_cookies_attached)
          } else {
            stringResource(R.string.settings_cookies_optional)
          },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onAttachCookiesClicked,
          enabled = !state.isDownloading && !state.isPaused,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            if (state.hasCookies) {
              stringResource(R.string.settings_replace_cookies)
            } else {
              stringResource(R.string.settings_attach_cookies)
            },
          )
        }
        if (state.hasCookies) {
          OutlinedButton(
            onClick = onClearCookiesClicked,
            enabled = !state.isDownloading && !state.isPaused,
          ) {
            Text(stringResource(R.string.action_remove))
          }
        }
      }
      TextButton(onClick = onShowCookiesHelp) {
        Text(stringResource(R.string.settings_export_cookies_help))
      }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun SettingsAccordionSection(
  title: String,
  summary: String,
  expanded: Boolean,
  onToggle: () -> Unit,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = summary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
          textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          content()
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchDownloadDialog(
  stripTracking: Boolean,
  initialText: String = "",
  onEnqueueBatch: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var textInput by remember(initialText) { mutableStateOf(initialText) }
  val detectedCount =
    remember(textInput, stripTracking) {
      UrlParser.extractBatchUrls(textInput, stripTracking = stripTracking).size
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_batch_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = textInput,
          onValueChange = { textInput = it },
          placeholder = { Text(stringResource(R.string.hint_batch_urls)) },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.batch_found_count, detectedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = {
              val clip = readClipboardText(context)?.trim().orEmpty()
              if (clip.isNotEmpty()) {
                textInput = if (textInput.isBlank()) clip else "$textInput\n$clip"
              }
            },
          ) {
            Text(stringResource(R.string.action_paste))
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onEnqueueBatch(textInput) },
        enabled = detectedCount > 0,
      ) {
        Text(stringResource(R.string.action_enqueue_all, detectedCount))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostProcessVideoDialog(
  item: DownloadedItem,
  onRun: (MediaPostProcessRequest) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedMode by remember(item.id) { mutableStateOf("mp3") }
  var startInput by remember(item.id) { mutableStateOf("") }
  var endInput by remember(item.id) { mutableStateOf("") }
  var rangeError by remember(item.id) { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_post_process_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = item.fileName,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val options =
          listOf(
            "mp3" to stringResource(R.string.pp_extract_mp3),
            "m4a" to stringResource(R.string.pp_extract_m4a),
            "720p" to stringResource(R.string.pp_compress_720),
            "480p" to stringResource(R.string.pp_compress_480),
            "trim" to stringResource(R.string.pp_trim_video),
            "gif" to stringResource(R.string.pp_make_gif),
          )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          options.forEach { (key, label) ->
            FilterChip(
              selected = selectedMode == key,
              onClick = {
                selectedMode = key
                rangeError = null
              },
              label = { Text(label) },
            )
          }
        }
        if (selectedMode == "trim" || selectedMode == "gif") {
          Text(
            text = stringResource(R.string.pp_optional_range),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = startInput,
              onValueChange = {
                startInput = it
                rangeError = null
              },
              label = { Text(stringResource(R.string.time_from_label)) },
              placeholder = { Text("00:10") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = endInput,
              onValueChange = {
                endInput = it
                rangeError = null
              },
              label = { Text(stringResource(R.string.time_to_label)) },
              placeholder = { Text("00:30") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          rangeError?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val request =
            when (selectedMode) {
              "mp3" -> MediaPostProcessRequest.ExtractAudio(AudioFormat.MP3)
              "m4a" -> MediaPostProcessRequest.ExtractAudio(AudioFormat.M4A)
              "720p" -> MediaPostProcessRequest.CompressVideo(720)
              "480p" -> MediaPostProcessRequest.CompressVideo(480)
              "trim" -> {
                when (val parsed = TimeRangeParser.parse(startInput, endInput)) {
                  TimeRangeParseResult.Empty -> {
                    rangeError = "Enter From / To timecode"
                    return@Button
                  }
                  is TimeRangeParseResult.Error -> {
                    rangeError = parsed.message
                    return@Button
                  }
                  is TimeRangeParseResult.Valid -> MediaPostProcessRequest.TrimVideo(parsed.range)
                }
              }
              "gif" -> {
                when (val parsed = TimeRangeParser.parse(startInput, endInput)) {
                  TimeRangeParseResult.Empty -> MediaPostProcessRequest.ConvertToGif(null, 480)
                  is TimeRangeParseResult.Error -> {
                    rangeError = parsed.message
                    return@Button
                  }
                  is TimeRangeParseResult.Valid -> MediaPostProcessRequest.ConvertToGif(parsed.range, 480)
                }
              }
              else -> return@Button
            }
          onRun(request)
        },
      ) {
        Text(stringResource(R.string.action_apply))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun ScheduleHourStepper(
  label: String,
  hour: Int,
  onHourChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val formatted = String.format(java.util.Locale.US, "%02d:00", ((hour % 24) + 24) % 24)
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onHourChange(hour - 1) }, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Default.Remove, contentDescription = "Decrease hour", modifier = Modifier.size(18.dp))
        }
        Text(
          text = formatted,
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        IconButton(onClick = { onHourChange(hour + 1) }, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Default.Add, contentDescription = "Increase hour", modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
private fun AppUpdateDialog(
  release: AppReleaseInfo,
  currentVersion: String,
  isDownloading: Boolean,
  downloadProgressPercent: Float,
  isReadyToInstall: Boolean,
  downloadError: String?,
  onDownloadAndInstall: () -> Unit,
  onCancelDownload: () -> Unit,
  onDismiss: (skipThisVersion: Boolean) -> Unit,
) {
  val sizeLabel = release.apkSizeBytes.takeIf { it > 0L }?.let { " • ${formatFileSize(it)}" }.orEmpty()

  AlertDialog(
    onDismissRequest = { if (!isDownloading) onDismiss(false) },
    title = { Text(stringResource(R.string.update_dialog_title, release.tagName)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            stringResource(
              R.string.update_dialog_installed,
              currentVersion,
              release.title,
              sizeLabel,
            ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = release.releaseNotes.ifBlank { stringResource(R.string.update_dialog_notes_empty) },
            style = MaterialTheme.typography.bodySmall,
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
          )
        }

        if (isDownloading) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
              progress = { (downloadProgressPercent / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text =
                stringResource(
                  R.string.update_dialog_downloading,
                  release.apkFileName,
                  downloadProgressPercent.toInt(),
                ),
              style = MaterialTheme.typography.bodySmall,
            )
          }
        } else if (isReadyToInstall) {
          Text(
            text = stringResource(R.string.update_dialog_ready),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        if (!downloadError.isNullOrBlank()) {
          Text(
            text = downloadError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDownloadAndInstall,
        enabled = !isDownloading,
      ) {
        Text(
          when {
            isDownloading -> stringResource(R.string.update_dialog_downloading_btn)
            isReadyToInstall -> stringResource(R.string.update_dialog_install_apk)
            else -> stringResource(R.string.update_dialog_download_install)
          },
        )
      }
    },
    dismissButton = {
      if (isDownloading) {
        TextButton(onClick = onCancelDownload) {
          Text(stringResource(R.string.action_cancel))
        }
      } else {
        Row {
          TextButton(onClick = { onDismiss(true) }) {
            Text(stringResource(R.string.action_skip))
          }
          TextButton(onClick = { onDismiss(false) }) {
            Text(stringResource(R.string.action_later))
          }
        }
      }
    },
  )
}

private fun launchApkInstaller(context: Context, apkFile: File) {
  runCatching {
    val contentUri =
      FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile,
      )
    val installIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(installIntent)
  }
}

@Composable
private fun CookiesHelpDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.cookies_help_title)) },
    text = {
      Text(stringResource(R.string.cookies_help_body))
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_got_it)) }
    },
  )
}

private fun readClipboardText(context: Context): String? {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  return clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
}

internal fun openMediaItem(context: Context, item: DownloadedItem) {
  val intent =
    Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(Uri.parse(item.contentUri), item.mimeType)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  runCatching { context.startActivity(Intent.createChooser(intent, item.fileName)) }
}

private fun shareMediaItem(context: Context, item: DownloadedItem) {
  val intent =
    Intent(Intent.ACTION_SEND).apply {
      type = item.mimeType
      putExtra(Intent.EXTRA_STREAM, Uri.parse(item.contentUri))
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  val title =
    when {
      item.mimeType.startsWith("image/") -> "Share GIF"
      item.mimeType.startsWith("audio/") -> "Share audio"
      else -> "Share file"
    }
  runCatching { context.startActivity(Intent.createChooser(intent, title)) }
}

private fun shareMediaItems(context: Context, items: List<DownloadedItem>) {
  if (items.isEmpty()) return
  if (items.size == 1) {
    shareMediaItem(context, items.first())
    return
  }
  val uris = ArrayList<Uri>(items.map { Uri.parse(it.contentUri) })
  val commonPrefix = items.map { it.mimeType.substringBefore('/') }.distinct().singleOrNull()
  val sharedMime = if (commonPrefix != null) "$commonPrefix/*" else "*/*"
  val intent =
    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = sharedMime
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  runCatching { context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share))) }
}

@Composable
private fun BulkMoveFolderDialog(
  count: Int,
  onConfirm: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var subfolderInput by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_bulk_move_title, count)) },
    text = {
      OutlinedTextField(
        value = subfolderInput,
        onValueChange = { subfolderInput = it },
        placeholder = { Text(stringResource(R.string.dialog_bulk_move_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(subfolderInput.trim().ifEmpty { null }) }) {
        Text(stringResource(R.string.action_move))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
  val sample =
    DownloadedItem(
      id = "1",
      fileName = "Sample_Video.mp4",
      contentUri = "",
      mimeType = "video/mp4",
      sizeBytes = 12_450_000L,
    )
  VideoDownloaderTheme {
    MainScreenContent(
      state =
        MainUiState(
          urlInput = "https://www.youtube.com/watch?v=example",
          engineVersion = "2026.12.06",
          engineInitState = EngineInitState.Ready,
          completedBannerItem = sample,
          downloadedItems = listOf(sample),
        ),
      snackbarHostState = remember { SnackbarHostState() },
      onUrlChanged = {},
      onPasteClicked = {},
      onAcceptClipboardPaste = {},
      onAcceptClipboardDownload = {},
      onDismissClipboard = {},
      onQualitySelected = {},
      onAudioFormatSelected = {},
      onIncludeSubtitlesChanged = {},
      onAutoDownloadSharedChanged = {},
      onUpdateChannelSelected = {},
      onDownloadClicked = {},
      onCancelClicked = {},
      onRemoveFromQueue = {},
      onDismissCompletedBanner = {},
      onAttachCookiesClicked = {},
      onClearCookiesClicked = {},
      onUpdateEngineClicked = {},
      onClearCacheClicked = {},
      onOpenItem = {},
      onShareItem = {},
      onDeleteItem = {},
    )
  }
}

@Composable
private fun StorageBreakdownRow(
  label: String,
  bytes: Long,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = formatFileSize(bytes),
      style = MaterialTheme.typography.bodySmall,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageCleanupDialog(
  items: List<DownloadedItem>,
  onConfirmDelete: (List<DownloadedItem>) -> Unit,
  onDismiss: () -> Unit,
) {
  val nowMs = remember { System.currentTimeMillis() }
  var olderMode by remember { mutableStateOf(true) }
  var selectedDays by remember { mutableStateOf(30) }
  var manualSelectedIds by remember { mutableStateOf(emptySet<String>()) }
  var awaitingFinalConfirm by remember { mutableStateOf(false) }

  val sortedItems = remember(items) { items.sortedByDescending { it.sizeBytes } }
  val targets =
    remember(olderMode, selectedDays, manualSelectedIds, sortedItems, nowMs) {
      if (olderMode) {
        StorageCleanupHelper.itemsOlderThanDays(sortedItems, selectedDays, nowMs)
      } else {
        sortedItems.filter { it.id in manualSelectedIds }
      }
    }
  val totalBytes = remember(targets) { targets.sumOf { it.sizeBytes.coerceAtLeast(0L) } }

  if (awaitingFinalConfirm && targets.isNotEmpty()) {
    AlertDialog(
      onDismissRequest = { awaitingFinalConfirm = false },
      title = { Text(stringResource(R.string.dialog_cleanup_confirm_title)) },
      text = {
        Text(
          stringResource(
            R.string.dialog_cleanup_confirm_body,
            targets.size,
            formatFileSize(totalBytes),
          ),
        )
      },
      confirmButton = {
        Button(
          onClick = { onConfirmDelete(targets) },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.action_confirm_delete_forever))
        }
      },
      dismissButton = {
        TextButton(onClick = { awaitingFinalConfirm = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
    return
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_cleanup_title)) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = olderMode,
            onClick = { olderMode = true },
            label = { Text(stringResource(R.string.cleanup_mode_older)) },
          )
          FilterChip(
            selected = !olderMode,
            onClick = { olderMode = false },
            label = { Text(stringResource(R.string.cleanup_mode_manual)) },
          )
        }
        if (olderMode) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            StorageCleanupHelper.OLDER_THAN_DAY_OPTIONS.forEach { days ->
              FilterChip(
                selected = selectedDays == days,
                onClick = { selectedDays = days },
                label = { Text(stringResource(R.string.cleanup_days_chip, days)) },
              )
            }
          }
        }
        Text(
          text =
            if (targets.isEmpty() && olderMode) {
              stringResource(R.string.cleanup_no_matches)
            } else {
              stringResource(R.string.cleanup_selected_summary, targets.size, formatFileSize(totalBytes))
            },
          style = MaterialTheme.typography.labelLarge,
          color = if (targets.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val previewList = if (olderMode) targets else sortedItems
        if (previewList.isNotEmpty()) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            previewList.forEach { item ->
              val checked = olderMode || item.id in manualSelectedIds
              val ageDays =
                if (item.dateAddedMs > 0L) {
                  ((nowMs - item.dateAddedMs) / StorageCleanupHelper.MILLIS_PER_DAY).coerceAtLeast(0L).toInt()
                } else {
                  null
                }
              val ageText =
                when (ageDays) {
                  null -> ""
                  0 -> " • ${stringResource(R.string.cleanup_age_today)}"
                  else -> " • ${stringResource(R.string.cleanup_age_days, ageDays)}"
                }
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !olderMode) {
                      manualSelectedIds =
                        if (item.id in manualSelectedIds) {
                          manualSelectedIds - item.id
                        } else {
                          manualSelectedIds + item.id
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange =
                    if (olderMode) {
                      null
                    } else {
                      { isChecked ->
                        manualSelectedIds =
                          if (isChecked) {
                            manualSelectedIds + item.id
                          } else {
                            manualSelectedIds - item.id
                          }
                      }
                    },
                  enabled = !olderMode,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${formatFileSize(item.sizeBytes)}$ageText",
                    style = MaterialTheme.typography.labelSmall,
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
    },
    confirmButton = {
      Button(
        onClick = { awaitingFinalConfirm = true },
        enabled = targets.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      ) {
        Text(stringResource(R.string.cleanup_delete_selected, targets.size))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

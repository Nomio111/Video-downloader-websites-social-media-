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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.RemoteImageCache
import com.example.videodownloader.ui.common.ScrollableChipRow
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

@Composable
fun MainScreen(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
  modifier: Modifier = Modifier,
  externalMedia: IncomingExternalMedia? = null,
  onExternalMediaConsumed: () -> Unit = {},
  pendingOpenItem: DownloadedItem? = null,
  onPendingOpenItemConsumed: () -> Unit = {},
  standalonePlayerMode: Boolean = false,
  playerShortcutTrigger: Int = 0,
  closeStandalonePlayerTrigger: Int = 0,
  onExitStandalonePlayer: () -> Unit = {},
  onSwitchFromStandaloneToDownloader: () -> Unit = {},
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

  var showPlayerHub by remember { mutableStateOf(standalonePlayerMode) }
  var playerHubRefreshTick by remember { mutableIntStateOf(0) }

  LaunchedEffect(playerShortcutTrigger) {
    if (playerShortcutTrigger > 0) {
      showPlayerHub = true
      playerHubRefreshTick++
    }
  }

  LaunchedEffect(closeStandalonePlayerTrigger) {
    if (closeStandalonePlayerTrigger > 0) {
      showPlayerHub = false
    }
  }
  var activePlayerItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var activePlayerCustomPlaylist by remember { mutableStateOf<List<DownloadedItem>?>(null) }
  var activeImageItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var lastPlayedItemId by rememberSaveable { mutableStateOf<String?>(null) }

  fun openInAppOrExternal(item: DownloadedItem) {
    when {
      PlayerFormatHelper.supportsInAppPlayback(item.mimeType) -> {
        activePlayerCustomPlaylist = null
        activePlayerItem = item
        if (!ExternalMediaHelper.isExternalItemId(item.id)) {
          lastPlayedItemId = item.id
        }
      }
      InAppImageViewerHelper.supportsInAppImageView(item.mimeType, item.fileName) -> {
        activeImageItem = item
      }
      else -> openMediaItem(context, item)
    }
  }

  LaunchedEffect(pendingOpenItem) {
    val item = pendingOpenItem ?: return@LaunchedEffect
    openInAppOrExternal(item)
    onPendingOpenItemConsumed()
  }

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
          openInAppOrExternal(item)
        }
      }
    }
  }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val coroutineScope = rememberCoroutineScope()
  val externalFallbackName = stringResource(R.string.player_external_default_name)
  val openDeviceMediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pickedUri ->
      if (pickedUri != null) {
        ExternalMediaResolver.takePersistableReadPermission(context, pickedUri)
        coroutineScope.launch {
          val resolved =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              ExternalMediaResolver.fromUri(
                context = context,
                uri = pickedUri,
                fallbackName = externalFallbackName,
              )
            }
          openInAppOrExternal(resolved)
        }
      }
    }

  LaunchedEffect(externalMedia) {
    val incoming = externalMedia ?: return@LaunchedEffect
    val resolved =
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        ExternalMediaResolver.fromUri(
          context = context,
          uri = incoming.uri,
          intentMimeType = incoming.mimeType,
          fallbackName = externalFallbackName,
        )
      }
    openInAppOrExternal(resolved)
    onExternalMediaConsumed()
  }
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
    onOpenItem = { item -> openInAppOrExternal(item) },
    onOpenPlayerFromTopBar = { showPlayerHub = true },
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
    onUpdateOpdsCatalog = viewModel::updateOpdsCatalog,
    onToggleOpdsCatalog = viewModel::toggleOpdsCatalog,
    onRemoveOpdsCatalog = viewModel::removeOpdsCatalog,
    onAddCustomSearchSource = viewModel::addCustomSearchSource,
    onUpdateCustomSearchSource = viewModel::updateCustomSearchSource,
    onToggleCustomSearchSource = viewModel::toggleCustomSearchSource,
    onRemoveCustomSearchSource = viewModel::removeCustomSearchSource,
    onThemeModeSelected = viewModel::onThemeModeSelected,
    onDynamicColorChanged = viewModel::onDynamicColorChanged,
    onAppLanguageSelected = viewModel::onAppLanguageSelected,
    modifier = modifier,
  )

  if (standalonePlayerMode && showPlayerHub) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(androidx.compose.ui.graphics.Color(0xFF141414)),
    )
  }

  if (showPlayerHub) {
    PlayerLibraryHubDialog(
      appDownloadedItems = uiState.downloadedItems,
      refreshTrigger = playerHubRefreshTick,
      onPlayItem = { chosen, playlist ->
        activePlayerCustomPlaylist = playlist.ifEmpty { listOf(chosen) }
        activePlayerItem = chosen
        if (!ExternalMediaHelper.isExternalItemId(chosen.id)) {
          lastPlayedItemId = chosen.id
        }
      },
      onOpenDeviceFile = { openDeviceMediaLauncher.launch(arrayOf("video/*", "audio/*", "image/*")) },
      onShareItem = { shareMediaItem(context, it) },
      onOpenExternalItem = { openMediaItem(context, it) },
      onOpenDownloader = {
        onSwitchFromStandaloneToDownloader()
        showPlayerHub = false
      },
      onDismiss = {
        if (standalonePlayerMode) {
          onExitStandalonePlayer()
        } else {
          showPlayerHub = false
        }
      },
    )
  }

  activePlayerItem?.let { item ->
    val playablePlaylist =
      activePlayerCustomPlaylist
        ?: if (ExternalMediaHelper.isExternalItemId(item.id)) {
          listOf(item)
        } else {
          uiState.filteredDownloadedItems
            .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
            .ifEmpty { uiState.downloadedItems.filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) } }
            .ifEmpty { listOf(item) }
        }
    InAppMediaPlayerDialog(
      item = item,
      playlist = playablePlaylist,
      onSelectItem = { next ->
        activePlayerItem = next
        if (!ExternalMediaHelper.isExternalItemId(next.id)) {
          lastPlayedItemId = next.id
        }
      },
      onOpenDeviceFile = { openDeviceMediaLauncher.launch(arrayOf("video/*", "audio/*", "image/*")) },
      onCutRange = { targetItem, range, asGif ->
        val req =
          if (asGif) {
            MediaPostProcessRequest.ConvertToGif(timeRange = range)
          } else {
            MediaPostProcessRequest.TrimVideo(timeRange = range)
          }
        viewModel.postProcessSavedItem(targetItem, req)
      },
      onOpenExternal = { openMediaItem(context, item) },
      onShare = { shareMediaItem(context, item) },
      onDismiss = {
        activePlayerItem = null
        activePlayerCustomPlaylist = null
        playerHubRefreshTick++
      },
    )
  }

  activeImageItem?.let { item ->
    val imageGallery =
      if (ExternalMediaHelper.isExternalItemId(item.id)) {
        listOf(item)
      } else {
        uiState.filteredDownloadedItems
          .filter { InAppImageViewerHelper.supportsInAppImageView(it.mimeType, it.fileName) }
          .ifEmpty { uiState.downloadedItems.filter { InAppImageViewerHelper.supportsInAppImageView(it.mimeType, it.fileName) } }
          .ifEmpty { listOf(item) }
      }
    InAppImageViewerDialog(
      item = item,
      gallery = imageGallery,
      onSelectItem = { next -> activeImageItem = next },
      onOpenDeviceImage = { openDeviceMediaLauncher.launch(arrayOf("image/*")) },
      onOpenExternal = { openMediaItem(context, item) },
      onShare = { shareMediaItem(context, item) },
      onDismiss = { activeImageItem = null },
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
            "$base вЂў ~${formatFileSize(approxBytes)}"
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
                  val rangeTag = task.options.timeRange?.let { " вЂў ${it.displayLabel()}" }.orEmpty()
                  val sponsorTag = if (task.options.removeSponsors) " вЂў SponsorBlock" else ""
                  Text(
                    text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag вЂў ${task.options.customTitle ?: task.options.url}",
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


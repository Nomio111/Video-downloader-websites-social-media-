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
import androidx.compose.runtime.saveable.Saver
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
import com.example.videodownloader.ui.player.EnqueueNextResult
import com.example.videodownloader.ui.player.ExternalMediaHelper
import com.example.videodownloader.ui.player.UnifiedPlayerEngine
import com.example.videodownloader.ui.player.ExternalMediaResolver
import com.example.videodownloader.ui.books.BookReaderDialog
import com.example.videodownloader.ui.books.BookReaderFormat
import com.example.videodownloader.ui.books.BookReaderShortcutHelper
import com.example.videodownloader.ui.books.BookReaderStore
import com.example.videodownloader.ui.books.BookShelfHelper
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
  pendingOpenPlayerHub: Boolean = false,
  onPlayerShortcutConsumed: () -> Unit = {},
  pendingCloseStandalonePlayer: Boolean = false,
  onCloseStandalonePlayerConsumed: () -> Unit = {},
  onExitStandalonePlayer: () -> Unit = {},
  onSwitchFromStandaloneToDownloader: () -> Unit = {},
  providedViewModel: MainScreenViewModel? = null,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onRequestDownloadWithPermissions: (fromClipboardSuggestion: Boolean) -> Unit = {},
  onRequestPlaylistDownloadWithPermissions: () -> Unit = {},
  onOpenUrlInBrowser: (String) -> Unit = {},
  onOpenBrowserTab: () -> Unit = {},
  onOpenMoviesTab: () -> Unit = {},
  onOpenBooksTab: () -> Unit = {},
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

  var showPlayerHub by rememberSaveable { mutableStateOf(standalonePlayerMode) }
  var playerHubRefreshTick by remember { mutableIntStateOf(0) }
  var activePlayerItem by rememberSaveable(stateSaver = NullableDownloadedItemSaver) {
    mutableStateOf<DownloadedItem?>(null)
  }
  var activePlayerCustomPlaylist by rememberSaveable(stateSaver = NullableDownloadedItemListSaver) {
    mutableStateOf<List<DownloadedItem>?>(null)
  }
  var activeImageItem by rememberSaveable(stateSaver = NullableDownloadedItemSaver) {
    mutableStateOf<DownloadedItem?>(null)
  }
  var activeBookItem by rememberSaveable(stateSaver = NullableDownloadedItemSaver) {
    mutableStateOf<DownloadedItem?>(null)
  }
  val bookReaderStore = remember(context) { BookReaderStore(context) }

  LaunchedEffect(pendingOpenPlayerHub) {
    if (pendingOpenPlayerHub) {
      if (showPlayerHub) {
        playerHubRefreshTick++
      } else {
        showPlayerHub = true
      }
      onPlayerShortcutConsumed()
    }
  }

  LaunchedEffect(pendingCloseStandalonePlayer) {
    if (pendingCloseStandalonePlayer) {
      showPlayerHub = false
      activePlayerItem = null
      activePlayerCustomPlaylist = null
      activeImageItem = null
      activeBookItem = null
      onCloseStandalonePlayerConsumed()
    }
  }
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
      BookReaderFormat.isReadableItem(item) -> {
        activeBookItem = item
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

  LaunchedEffect(viewModel) {
    viewModel.formatAutoSwitchEvents.collect { newQuality ->
      val qualityLabel =
        when (newQuality) {
          VideoQuality.BEST -> context.getString(R.string.quality_best_mp4)
          VideoQuality.AUDIO -> context.getString(R.string.quality_audio_only)
          else -> newQuality.label
        }
      snackbarHostState.currentSnackbarData?.dismiss()
      val result =
        snackbarHostState.showSnackbar(
          message = context.getString(R.string.snackbar_auto_switched_from_gif, qualityLabel),
          actionLabel = context.getString(R.string.action_keep_gif),
          withDismissAction = true,
          duration = SnackbarDuration.Long,
        )
      if (result == SnackbarResult.ActionPerformed) {
        viewModel.keepGifForceForCurrentUrl()
      }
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
        coroutineScope.launch {
          val ok =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              runCatching {
                val playerBackup = PlaybackPreferencesStore(context).exportBackup()
                val readerBackup = com.example.videodownloader.ui.books.BookReaderStore(context).exportBackupSettings()
                val payload = viewModel.exportBackupJson(playerBackup, readerBackup, markExported = false)
                val out = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                out.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                true
              }.getOrDefault(false)
            }
          viewModel.reportBackupExportResult(ok)
        }
      }
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        coroutineScope.launch {
          val raw =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
              }.getOrNull()
            }
          if (!raw.isNullOrBlank()) {
            val playerPrefs = PlaybackPreferencesStore(context)
            val readerStore = com.example.videodownloader.ui.books.BookReaderStore(context)
            viewModel.importBackupJson(
              raw,
              onRestorePlayerLibrary = { lib -> playerPrefs.restoreBackup(lib) },
              onRestoreBookReaderSettings = { br -> readerStore.restoreBackupSettings(br) },
            )
          }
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
    onFormatOverrideSelected = viewModel::onFormatOverrideSelected,
    onRetryLastFailedWithOverride = viewModel::retryLastFailedWithOverride,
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
    onPlayNextItem = { item ->
      when (UnifiedPlayerEngine.enqueuePlayNext(item)) {
        EnqueueNextResult.ADDED_NEXT ->
          coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
              message = context.getString(R.string.player_hub_added_play_next_toast, item.fileName),
              duration = SnackbarDuration.Short,
            )
          }
        EnqueueNextResult.ALREADY_PLAYING ->
          coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
              message = context.getString(R.string.player_hub_already_playing_toast),
              duration = SnackbarDuration.Short,
            )
          }
        EnqueueNextResult.EMPTY_QUEUE -> openInAppOrExternal(item)
      }
    },
    onOpenPlayerFromTopBar = { showPlayerHub = true },
    onOpenReaderFromTopBar = {
      context.startActivity(BookReaderShortcutHelper.createOpenReaderIntent(context, fromApp = true))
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
    onOpenBrowserTab = onOpenBrowserTab,
    onOpenMoviesTab = onOpenMoviesTab,
    onOpenBooksTab = onOpenBooksTab,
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
    onRefreshWatchLaterMetadata = { viewModel.refreshWatchLaterMetadata(force = false) },
    onForceRefreshWatchLaterMetadata = { viewModel.refreshWatchLaterMetadata(force = true) },
    onDownloadWatchLaterItem = { viewModel.downloadWatchLaterItem(it) },
    onDownloadAllWatchLater = { viewModel.downloadAllWatchLater() },
    onRemoveWatchLaterItem = viewModel::removeWatchLaterItem,
    onClearWatchLater = viewModel::clearWatchLater,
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
      onOpenExternal = {
        openMediaItem(context, com.example.videodownloader.ui.player.UnifiedPlayerEngine.state.value.currentItem ?: item)
      },
      onShare = {
        shareMediaItem(context, com.example.videodownloader.ui.player.UnifiedPlayerEngine.state.value.currentItem ?: item)
      },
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

  activeBookItem?.let { book ->
    androidx.compose.runtime.key(BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)) {
      BookReaderDialog(
        item = book,
        store = bookReaderStore,
        onOpenExternal = { openMediaItem(context, book) },
        onDismiss = { activeBookItem = null },
      )
    }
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

private const val MAX_SAVED_PLAYLIST_ITEMS = 100
private const val SAVER_FIELD_SEP = "\u001F"

private fun encodeDownloadedItem(item: DownloadedItem): String =
  listOf(
    item.id,
    item.fileName,
    item.contentUri,
    item.mimeType,
    item.sizeBytes.toString(),
    item.savedLocation,
    item.dateAddedMs.toString(),
  ).joinToString(SAVER_FIELD_SEP) { it.replace(SAVER_FIELD_SEP, " ") }

private fun decodeDownloadedItem(encoded: String): DownloadedItem? {
  val parts = encoded.split(SAVER_FIELD_SEP)
  if (parts.size < 7) return null
  return DownloadedItem(
    id = parts[0],
    fileName = parts[1],
    contentUri = parts[2],
    mimeType = parts[3],
    sizeBytes = parts[4].toLongOrNull() ?: 0L,
    savedLocation = parts[5],
    dateAddedMs = parts[6].toLongOrNull() ?: 0L,
  )
}

private val NullableDownloadedItemSaver: Saver<DownloadedItem?, Any> =
  Saver(
    save = { item -> item?.let(::encodeDownloadedItem) ?: "" },
    restore = { raw ->
      val str = raw as? String
      if (str.isNullOrEmpty()) null else decodeDownloadedItem(str)
    },
  )

private val NullableDownloadedItemListSaver: Saver<List<DownloadedItem>?, Any> =
  Saver(
    save = { list ->
      if (list.isNullOrEmpty() || list.size > MAX_SAVED_PLAYLIST_ITEMS) {
        ArrayList<String>()
      } else {
        ArrayList(list.map(::encodeDownloadedItem))
      }
    },
    restore = { raw ->
      @Suppress("UNCHECKED_CAST")
      val strings = raw as? ArrayList<String> ?: return@Saver null
      strings.mapNotNull(::decodeDownloadedItem).takeIf { it.isNotEmpty() }
    },
  )

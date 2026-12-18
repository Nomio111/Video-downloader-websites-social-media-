package com.example.videodownloader.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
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
import com.example.videodownloader.data.DownloadFolderHelper
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.PlaylistEntry
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.QueuedDownloadTask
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
import com.example.videodownloader.ui.common.localizedLabel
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
          openMediaItem(context, item)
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
    onOpenItem = { item -> openMediaItem(context, item) },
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
    onDeleteItem = { item -> pendingDeleteItem = item },
    onOpenUrlInBrowser = onOpenUrlInBrowser,
    bottomBar = bottomBar,
    showSnackbarHost = showSnackbarHost,
    onRetryEngineInit = { (context.applicationContext as VideoDownloaderApp).retryEngineInit() },
    onHistoryFilterSelected = viewModel::onHistoryFilterSelected,
    onHistorySearchQueryChanged = viewModel::onHistorySearchQueryChanged,
    onProxyUrlSaved = viewModel::onProxyUrlSaved,
    onOpdsCatalogUrlSaved = viewModel::onOpdsCatalogUrlSaved,
    onThemeModeSelected = viewModel::onThemeModeSelected,
    onDynamicColorChanged = viewModel::onDynamicColorChanged,
    onAppLanguageSelected = viewModel::onAppLanguageSelected,
    modifier = modifier,
  )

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
      onOpdsCatalogUrlSaved = viewModel::onOpdsCatalogUrlSaved,
      onThemeModeSelected = viewModel::onThemeModeSelected,
      onDynamicColorChanged = viewModel::onDynamicColorChanged,
      onAppLanguageSelected = viewModel::onAppLanguageSelected,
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
  onProxyUrlSaved: (String) -> Boolean = { true },
  onOpdsCatalogUrlSaved: (String) -> Unit = {},
  onThemeModeSelected: (AppThemeMode) -> Unit = {},
  onDynamicColorChanged: (Boolean) -> Unit = {},
  onAppLanguageSelected: (AppLanguage) -> Unit = {},
) {
  val focusManager = LocalFocusManager.current
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showCookiesHelpDialog by remember { mutableStateOf(false) }
  var moreQualitiesExpanded by rememberSaveable { mutableStateOf(false) }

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
          IconButton(
            onClick = onUpdateEngineClicked,
            enabled = !state.isUpdatingEngine && !state.isDownloading && !state.isPaused,
          ) {
            if (state.isUpdatingEngine) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Default.Refresh, contentDescription = "Update yt-dlp")
            }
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
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = state.includeSubtitles,
              onClick = { onIncludeSubtitlesChanged(!state.includeSubtitles) },
              label = { Text(stringResource(R.string.action_subtitles_full), maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
              label = { Text(stringResource(R.string.label_cut_fragment), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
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
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.downloaded_files_header, state.downloadedItems.size),
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClearHistory) {
              Text(stringResource(R.string.clear_history))
            }
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              HistoryMediaFilter.entries.forEach { filter ->
                FilterChip(
                  selected = state.historyFilter == filter,
                  onClick = { onHistoryFilterSelected(filter) },
                  label = { Text(filter.localizedLabel()) },
                )
              }
            }
            if (state.downloadedItems.size >= 3 || state.historySearchQuery.isNotBlank()) {
              OutlinedTextField(
                value = state.historySearchQuery,
                onValueChange = onHistorySearchQueryChanged,
                label = {
                  Text(
                    text = stringResource(R.string.search_history_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                  if (state.historySearchQuery.isNotBlank()) {
                    IconButton(onClick = { onHistorySearchQueryChanged("") }) {
                      Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                    }
                  }
                },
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
            DownloadedItemCard(
              item = item,
              onOpen = { onOpenItem(item) },
              onShare = { onShareItem(item) },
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
      onOpdsCatalogUrlSaved = onOpdsCatalogUrlSaved,
      onThemeModeSelected = onThemeModeSelected,
      onDynamicColorChanged = onDynamicColorChanged,
      onAppLanguageSelected = onAppLanguageSelected,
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
        visibleTasks.forEach { task ->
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
              Text(
                text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onRemove(task.id) }) {
              Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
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

@Composable
private fun DownloadedItemCard(
  item: DownloadedItem,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onRemoveFromHistory: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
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
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          IconButton(onClick = onRemoveFromHistory) {
            Icon(
              Icons.Default.Close,
              contentDescription = stringResource(R.string.action_remove_from_history),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Default.Delete,
              contentDescription = stringResource(R.string.action_delete_file),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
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
  onOpdsCatalogUrlSaved: (String) -> Unit = {},
  onThemeModeSelected: (AppThemeMode) -> Unit = {},
  onDynamicColorChanged: (Boolean) -> Unit = {},
  onAppLanguageSelected: (AppLanguage) -> Unit = {},
) {
  var proxyInput by rememberSaveable(state.proxyUrl) { mutableStateOf(state.proxyUrl) }
  var proxyInvalid by remember { mutableStateOf(false) }
  var opdsInput by rememberSaveable(state.opdsCatalogUrl) { mutableStateOf(state.opdsCatalogUrl) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

      Text(
        text = stringResource(R.string.settings_sec_appearance),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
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

      HorizontalDivider()

      Text(
        text = stringResource(R.string.settings_sec_network),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      OutlinedTextField(
        value = proxyInput,
        onValueChange = {
          proxyInput = it
          proxyInvalid = false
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
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
          onClick = {
            proxyInvalid = !onProxyUrlSaved(proxyInput)
          },
        ) {
          Text(stringResource(R.string.action_save))
        }
        if (proxyInput.isNotBlank() || state.proxyUrl.isNotBlank()) {
          OutlinedButton(
            onClick = {
              proxyInput = ""
              proxyInvalid = false
              onProxyUrlSaved("")
            },
          ) {
            Text(stringResource(R.string.action_clear))
          }
        }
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

      HorizontalDivider()

      Text(
        text = stringResource(R.string.settings_sec_downloads),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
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

      HorizontalDivider()

      Text(
        text = stringResource(R.string.settings_sec_books),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      OutlinedTextField(
        value = opdsInput,
        onValueChange = { opdsInput = it },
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
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { onOpdsCatalogUrlSaved(opdsInput) }) {
          Text(stringResource(R.string.action_save))
        }
        if (opdsInput.isNotBlank() || state.opdsCatalogUrl.isNotBlank()) {
          OutlinedButton(
            onClick = {
              opdsInput = ""
              onOpdsCatalogUrlSaved("")
            },
          ) {
            Text(stringResource(R.string.action_reset))
          }
        }
      }

      HorizontalDivider()

      Text(
        text = "${stringResource(R.string.settings_sec_updates)} (v${state.currentAppVersion})",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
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

      HorizontalDivider()

      Text(
        text = stringResource(R.string.settings_sec_engine),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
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

      Spacer(modifier = Modifier.height(16.dp))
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

package com.example.videodownloader.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

@Composable
fun MainScreen(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
  modifier: Modifier = Modifier,
  providedViewModel: MainScreenViewModel? = null,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onRequestDownloadWithPermissions: (fromClipboardSuggestion: Boolean) -> Unit = {},
  onOpenUrlInBrowser: (String) -> Unit = {},
  bottomBar: @Composable () -> Unit = {},
  useExternalPermissionHandler: Boolean = false,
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
  var pendingClipboardStart by remember { mutableStateOf(false) }

  val storagePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        if (pendingClipboardStart) {
          pendingClipboardStart = false
          viewModel.acceptClipboardSuggestion(startImmediately = true)
        } else {
          viewModel.startDownload()
        }
      } else {
        pendingClipboardStart = false
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      if (pendingClipboardStart) {
        pendingClipboardStart = false
        viewModel.acceptClipboardSuggestion(startImmediately = true)
      } else {
        viewModel.startDownload()
      }
    }

  val cookiesPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.onCookiesSelected(uri.toString())
      }
    }

  fun launchDownloadWithPermissions(fromClipboardSuggestion: Boolean) {
    if (useExternalPermissionHandler) {
      onRequestDownloadWithPermissions(fromClipboardSuggestion)
      return
    }
    pendingClipboardStart = fromClipboardSuggestion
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

  MainScreenContent(
    state = uiState,
    snackbarHostState = snackbarHostState,
    onUrlChanged = viewModel::onUrlChanged,
    onPasteClicked = {
      val text = readClipboardText(context)
      if (!text.isNullOrBlank()) {
        viewModel.onUrlChanged(text)
      }
    },
    onAcceptClipboardPaste = { viewModel.acceptClipboardSuggestion(startImmediately = false) },
    onAcceptClipboardDownload = { launchDownloadWithPermissions(fromClipboardSuggestion = true) },
    onDismissClipboard = viewModel::dismissClipboardSuggestion,
    onQualitySelected = viewModel::onQualitySelected,
    onAudioFormatSelected = viewModel::onAudioFormatSelected,
    onIncludeSubtitlesChanged = viewModel::onIncludeSubtitlesChanged,
    onAutoDownloadSharedChanged = viewModel::onAutoDownloadSharedChanged,
    onUpdateChannelSelected = viewModel::onUpdateChannelSelected,
    onDownloadClicked = { launchDownloadWithPermissions(fromClipboardSuggestion = false) },
    onPauseClicked = viewModel::pauseDownload,
    onResumeClicked = viewModel::resumeDownload,
    onCancelPausedClicked = viewModel::cancelPausedDownload,
    onCancelClicked = viewModel::cancelDownload,
    onRemoveFromQueue = viewModel::removeFromQueue,
    onDismissCompletedBanner = viewModel::dismissCompletedBanner,
    onAttachCookiesClicked = { cookiesPickerLauncher.launch(arrayOf("text/plain", "*/*")) },
    onClearCookiesClicked = viewModel::onClearCookies,
    onUpdateEngineClicked = viewModel::updateEngine,
    onClearCacheClicked = viewModel::clearEngineCache,
    onOpenItem = { item -> openMediaItem(context, item) },
    onShareItem = { item -> shareMediaItem(context, item) },
    onDeleteItem = viewModel::deleteSavedItem,
    onOpenUrlInBrowser = onOpenUrlInBrowser,
    bottomBar = bottomBar,
    modifier = modifier,
  )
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
  onOpenUrlInBrowser: (String) -> Unit = {},
  bottomBar: @Composable () -> Unit = {},
  onPauseClicked: () -> Unit = {},
  onResumeClicked: () -> Unit = {},
  onCancelPausedClicked: () -> Unit = {},
) {
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showCookiesHelpDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
            Icon(Icons.Default.Settings, contentDescription = "Settings")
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
              Text("Initializing yt-dlp and FFmpeg...", style = MaterialTheme.typography.bodyMedium)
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
          label = { Text("Video or website link") },
          placeholder = { Text("https://example.com/video or direct .mp4 / .m3u8") },
          singleLine = true,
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
      if (normalizedInputUrl != null) {
        item {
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
            Text("Open in Browser & detect streams")
          }
        }
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          VideoQuality.entries.forEach { quality ->
            FilterChip(
              selected = state.selectedQuality == quality,
              onClick = { onQualitySelected(quality) },
              label = { Text(quality.label) },
            )
          }
        }
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (state.selectedQuality.isAudioOnly) {
            AudioFormat.entries.forEach { format ->
              FilterChip(
                selected = state.selectedAudioFormat == format,
                onClick = { onAudioFormatSelected(format) },
                label = { Text("Format: ${format.label}") },
              )
            }
          } else {
            FilterChip(
              selected = state.includeSubtitles,
              onClick = { onIncludeSubtitlesChanged(!state.includeSubtitles) },
              label = { Text("Subtitles (EN/RU)") },
            )
          }
        }
      }

      item {
        when {
          state.isDownloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = onDownloadClicked,
                enabled = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add to queue")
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
                  Text("Pause")
                }
                Button(
                  onClick = onCancelClicked,
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Cancel")
                }
              }
            }
          }
          state.isPaused -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (state.urlInput.isNotBlank()) {
                OutlinedButton(
                  onClick = onDownloadClicked,
                  enabled = state.engineInitState is EngineInitState.Ready,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(Icons.Default.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Add to queue")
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
                  Text("Resume")
                }
                Button(
                  onClick = onCancelPausedClicked,
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Cancel")
                }
              }
            }
          }
          else -> {
            Button(
              onClick = onDownloadClicked,
              enabled = state.urlInput.isNotBlank() && state.engineInitState is EngineInitState.Ready,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.Download, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Download")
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
                  Text(
                    text = "${task.options.quality.label} • ${task.options.customTitle ?: task.options.url}",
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
                    text = "Paused • ${state.progressPercent.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                  )
                } else {
                  val etaText =
                    if (state.etaSeconds > 0) " • ~${state.etaSeconds}s left" else ""
                  Text(
                    text = "${state.progressPercent.toInt()}%$etaText",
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
                  Text("Open in Browser to detect video")
                }
              }
            }
          }
        }
      }

      if (state.downloadedItems.isNotEmpty()) {
        item {
          Text(
            text = "Downloaded files (${state.downloadedItems.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
          )
        }

        items(state.downloadedItems, key = { it.id }) { item ->
          DownloadedItemCard(
            item = item,
            onOpen = { onOpenItem(item) },
            onShare = { onShareItem(item) },
            onDelete = { onDeleteItem(item) },
          )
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
      onUpdateChannelSelected = onUpdateChannelSelected,
      onUpdateEngineClicked = onUpdateEngineClicked,
      onClearCacheClicked = onClearCacheClicked,
      onAttachCookiesClicked = onAttachCookiesClicked,
      onClearCookiesClicked = onClearCookiesClicked,
      onShowCookiesHelp = { showCookiesHelpDialog = true },
    )
  }

  if (showCookiesHelpDialog) {
    CookiesHelpDialog(onDismiss = { showCookiesHelpDialog = false })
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
          text = "Link found in clipboard",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
          Icon(
            Icons.Default.Close,
            contentDescription = "Dismiss",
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
          Text("Paste")
        }
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Text("Download")
        }
      }
    }
  }
}

@Composable
private fun ActiveQueueSection(
  queuedTasks: List<QueuedDownloadTask>,
  onRemove: (String) -> Unit,
) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "Queued (${queuedTasks.size})",
        style = MaterialTheme.typography.titleSmall,
      )
      queuedTasks.forEach { task ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = task.options.url,
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = task.options.quality.label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = { onRemove(task.id) }) {
            Icon(Icons.Default.Close, contentDescription = "Remove from queue")
          }
        }
      }
    }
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
          text = "Completed: ${item.fileName}",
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
            text = "Download complete!",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Hide notification",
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
          text = "Saved to ${item.savedLocation}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open")
          }
          OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share")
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
        IconButton(onClick = onDelete) {
          Icon(
            Icons.Default.Delete,
            contentDescription = "Delete file",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open")
        }
        OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EngineSettingsSheet(
  state: MainUiState,
  onDismiss: () -> Unit,
  onAutoDownloadSharedChanged: (Boolean) -> Unit,
  onUpdateChannelSelected: (EngineUpdateChannel) -> Unit,
  onUpdateEngineClicked: () -> Unit,
  onClearCacheClicked: () -> Unit,
  onAttachCookiesClicked: () -> Unit,
  onClearCookiesClicked: () -> Unit,
  onShowCookiesHelp: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Download & yt-dlp settings", style = MaterialTheme.typography.titleLarge)

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Auto-download from Share", style = MaterialTheme.typography.bodyLarge)
          Text(
            "Automatically start downloading when sharing links from other apps",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.autoDownloadShared,
          onCheckedChange = onAutoDownloadSharedChanged,
        )
      }

      HorizontalDivider()

      Text(
        text = "yt-dlp version: ${state.engineVersion ?: "unknown"}",
        style = MaterialTheme.typography.titleSmall,
      )
      Text(
        text = "Update channel (Nightly receives YouTube fixes faster):",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EngineUpdateChannel.entries.forEach { channel ->
          FilterChip(
            selected = state.updateChannel == channel,
            onClick = { onUpdateChannelSelected(channel) },
            label = { Text(channel.label) },
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onUpdateEngineClicked,
          enabled = !state.isUpdatingEngine && !state.isDownloading && !state.isPaused,
          modifier = Modifier.weight(1f),
        ) {
          Text(if (state.isUpdatingEngine) "Updating..." else "Update yt-dlp")
        }
        OutlinedButton(
          onClick = onClearCacheClicked,
          enabled = !state.isClearingCache && !state.isDownloading && !state.isPaused,
          modifier = Modifier.weight(1f),
        ) {
          Text(if (state.isClearingCache) "Clearing..." else "Clear cache")
        }
      }

      HorizontalDivider()

      Text("Site Cookies (optional)", style = MaterialTheme.typography.titleSmall)
      Text(
        text =
          if (state.hasCookies) {
            "cookies.txt is currently attached and merged with Browser cookies."
          } else {
            "Needed if YouTube or another site asks to sign in via direct link. The built-in Browser uses its own cookies automatically."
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
          Text(if (state.hasCookies) "Replace cookies.txt" else "Attach cookies.txt")
        }
        if (state.hasCookies) {
          OutlinedButton(
            onClick = onClearCookiesClicked,
            enabled = !state.isDownloading && !state.isPaused,
          ) {
            Text("Remove")
          }
        }
      }
      TextButton(onClick = onShowCookiesHelp) {
        Text("How to export cookies.txt?")
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun CookiesHelpDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("How to export cookies.txt") },
    text = {
      Text(
        "1. Sign in to your YouTube account in a browser (e.g. Firefox or Kiwi Browser on Android, or Chrome/Firefox on PC).\n" +
          "2. Install an extension such as \"Get cookies.txt LOCALLY\".\n" +
          "3. Open youtube.com and export your cookies.txt file.\n" +
          "4. Select that file in Settings via \"Attach cookies.txt\".",
      )
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Got it") }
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
  runCatching { context.startActivity(Intent.createChooser(intent, "Share video")) }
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

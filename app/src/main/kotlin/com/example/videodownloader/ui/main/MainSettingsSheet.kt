package com.example.videodownloader.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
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
import com.example.videodownloader.data.CustomSearchSource
import com.example.videodownloader.data.CustomSearchSourceCodec
import com.example.videodownloader.data.CustomSourceType
import com.example.videodownloader.data.OpdsCatalogCodec
import com.example.videodownloader.data.OpdsCatalogEntry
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
import com.example.videodownloader.ui.player.InAppMediaPlayerDialog
import com.example.videodownloader.ui.player.IncomingExternalMedia
import com.example.videodownloader.ui.player.PlaybackPreferencesStore
import com.example.videodownloader.ui.player.PlayerFormatHelper
import com.example.videodownloader.ui.books.BookReaderShortcutHelper
import com.example.videodownloader.ui.player.PlayerShortcutHelper
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import java.io.File
import kotlinx.coroutines.launch

@Composable
internal fun GlobalEngineSettingsSheetHost(
  visible: Boolean,
  onDismiss: () -> Unit,
  viewModel: MainScreenViewModel,
  onOpenUrlInBrowser: (String) -> Unit,
  onOpenAppUpdate: () -> Unit = {},
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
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
        coroutineScope.launch {
          val ok =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              runCatching {
                val playerBackup = com.example.videodownloader.ui.player.PlaybackPreferencesStore(context).exportBackup()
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
            val playerPrefs = com.example.videodownloader.ui.player.PlaybackPreferencesStore(context)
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
  val context = LocalContext.current
  var appIconStyle by remember(context) {
    mutableStateOf(AppLauncherIconHelper.getCurrentStyle(context))
  }
  var playerLauncherIconEnabled by remember(context) {
    mutableStateOf(PlayerShortcutHelper.isPlayerLauncherAliasEnabled(context))
  }
  var readerLauncherIconEnabled by remember(context) {
    mutableStateOf(BookReaderShortcutHelper.isReaderLauncherAliasEnabled(context))
  }
  var showStorageCleanupDialog by remember { mutableStateOf(false) }
  var editingOpdsCatalog by remember { mutableStateOf<OpdsCatalogEntry?>(null) }
  var editingCustomSource by remember { mutableStateOf<CustomSearchSource?>(null) }
  var proxyInput by rememberSaveable(state.proxyUrl) { mutableStateOf(state.proxyUrl) }
  var proxyInvalid by remember { mutableStateOf(false) }
  var speedLimitInput by rememberSaveable(state.downloadSpeedLimit) { mutableStateOf(state.downloadSpeedLimit) }
  var speedLimitInvalid by remember { mutableStateOf(false) }
  var opdsInput by rememberSaveable(state.opdsCatalogUrl) { mutableStateOf(state.opdsCatalogUrl) }
  var opdsNameInput by rememberSaveable { mutableStateOf("") }
  var opdsInvalid by remember { mutableStateOf(false) }
  var customSourceNameInput by rememberSaveable { mutableStateOf("") }
  var customSourceUrlInput by rememberSaveable { mutableStateOf("") }
  var customSourceType by remember { mutableStateOf(CustomSourceType.RSS_FEED) }
  var customSourceInvalid by remember { mutableStateOf(false) }
  var customUaInput by rememberSaveable(state.browserCustomUserAgent) { mutableStateOf(state.browserCustomUserAgent) }

  var appearanceExpanded by rememberSaveable { mutableStateOf(true) }
  var playerShortcutExpanded by rememberSaveable { mutableStateOf(false) }
  var readerShortcutExpanded by rememberSaveable { mutableStateOf(false) }
  var downloadsExpanded by rememberSaveable { mutableStateOf(true) }
  var networkExpanded by rememberSaveable { mutableStateOf(false) }
  var browserExpanded by rememberSaveable { mutableStateOf(false) }
  var booksExpanded by rememberSaveable { mutableStateOf(false) }
  var customSourcesExpanded by rememberSaveable { mutableStateOf(false) }
  var dataExpanded by rememberSaveable { mutableStateOf(false) }
  var updatesExpanded by rememberSaveable { mutableStateOf(false) }
  var engineExpanded by rememberSaveable { mutableStateOf(false) }

  val defaultSummary = stringResource(R.string.settings_summary_default)
  val appearanceSummary =
    "${state.themeMode.localizedLabel()} • ${state.appLanguage.localizedLabel()}"
  val playerShortcutSummary =
    if (playerLauncherIconEnabled) {
      stringResource(R.string.settings_player_shortcut_summary_on)
    } else {
      stringResource(R.string.settings_player_shortcut_summary_off)
    }
  val readerShortcutSummary =
    if (readerLauncherIconEnabled) {
      stringResource(R.string.settings_player_shortcut_summary_on)
    } else {
      stringResource(R.string.settings_player_shortcut_summary_off)
    }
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
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_app_icon_label), style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(R.string.settings_app_icon_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AppLauncherIconStyle.entries.forEach { iconStyle ->
            FilterChip(
              selected = appIconStyle == iconStyle,
              onClick = {
                if (appIconStyle != iconStyle) {
                  if (AppLauncherIconHelper.setStyle(context, iconStyle)) {
                    appIconStyle = iconStyle
                    Toast.makeText(
                      context,
                      context.getString(R.string.settings_app_icon_updated),
                      Toast.LENGTH_SHORT,
                    ).show()
                  } else {
                    Toast.makeText(
                      context,
                      context.getString(R.string.settings_app_icon_failed),
                      Toast.LENGTH_LONG,
                    ).show()
                  }
                }
              },
              label = { Text(stringResource(iconStyle.labelRes)) },
            )
          }
        }
      }
      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_player_shortcut_section),
        summary = playerShortcutSummary,
        expanded = playerShortcutExpanded,
        onToggle = { playerShortcutExpanded = !playerShortcutExpanded },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_player_launcher_icon_title),
              style = MaterialTheme.typography.bodyLarge,
            )
            Text(
              text = stringResource(R.string.settings_player_launcher_icon_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = playerLauncherIconEnabled,
            onCheckedChange = { enabled ->
              if (PlayerShortcutHelper.setPlayerLauncherAliasEnabled(context, enabled)) {
                playerLauncherIconEnabled = enabled
                val msgRes =
                  if (enabled) {
                    R.string.player_launcher_icon_enabled_no_badge
                  } else {
                    R.string.player_launcher_icon_disabled
                  }
                Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
              } else {
                Toast.makeText(
                  context,
                  context.getString(R.string.player_launcher_icon_failed),
                  Toast.LENGTH_LONG,
                ).show()
              }
            },
          )
        }
        FilledTonalButton(
          onClick = { PlayerShortcutHelper.requestPinPlayerShortcutWithToast(context) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.AddToHomeScreen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.settings_player_pin_shortcut_button))
        }
      }

      SettingsAccordionSection(
        title = stringResource(R.string.settings_reader_shortcut_section),
        summary = readerShortcutSummary,
        expanded = readerShortcutExpanded,
        onToggle = { readerShortcutExpanded = !readerShortcutExpanded },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_reader_launcher_icon_title),
              style = MaterialTheme.typography.bodyLarge,
            )
            Text(
              text = stringResource(R.string.settings_reader_launcher_icon_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = readerLauncherIconEnabled,
            onCheckedChange = { enabled ->
              if (BookReaderShortcutHelper.setReaderLauncherAliasEnabled(context, enabled)) {
                readerLauncherIconEnabled = enabled
                val msgRes =
                  if (enabled) {
                    R.string.reader_launcher_icon_enabled
                  } else {
                    R.string.reader_launcher_icon_disabled
                  }
                Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
              } else {
                Toast.makeText(
                  context,
                  context.getString(R.string.reader_launcher_icon_failed),
                  Toast.LENGTH_LONG,
                ).show()
              }
            },
          )
        }
        FilledTonalButton(
          onClick = { BookReaderShortcutHelper.requestPinReaderShortcutWithToast(context) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.AddToHomeScreen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.settings_reader_pin_shortcut_button))
        }
        OutlinedButton(
          onClick = {
            context.startActivity(BookReaderShortcutHelper.createOpenReaderIntent(context, fromApp = true))
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(stringResource(R.string.books_open_reader_action))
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
                  onClick = { editingOpdsCatalog = entry },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit), modifier = Modifier.size(18.dp))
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

      val customSourcesSummary =
        state.customSearchSources.count { it.enabled }.let { count ->
          if (count == 0) defaultSummary else stringResource(R.string.settings_custom_sources_count, count)
        }
      SettingsAccordionSection(
        title = stringResource(R.string.settings_sec_custom_sources),
        summary = customSourcesSummary,
        expanded = customSourcesExpanded,
        onToggle = { customSourcesExpanded = !customSourcesExpanded },
      ) {
        if (state.customSearchSources.isEmpty()) {
          Text(
            text = stringResource(R.string.settings_custom_sources_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.customSearchSources.forEach { entry ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = entry.enabled,
                  onCheckedChange = { onToggleCustomSearchSource(entry.id) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${entry.name} (${if (entry.type == CustomSourceType.RSS_FEED) "RSS" else "Web"})",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.urlTemplate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { editingCustomSource = entry },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit), modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = { onRemoveCustomSearchSource(entry.id) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
                }
              }
            }
          }
        }
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = customSourceType == CustomSourceType.RSS_FEED,
            onClick = { customSourceType = CustomSourceType.RSS_FEED },
            label = { Text(stringResource(R.string.settings_custom_source_type_rss)) },
          )
          FilterChip(
            selected = customSourceType == CustomSourceType.WEB_SEARCH,
            onClick = { customSourceType = CustomSourceType.WEB_SEARCH },
            label = { Text(stringResource(R.string.settings_custom_source_type_web)) },
          )
        }
        OutlinedTextField(
          value = customSourceNameInput,
          onValueChange = { customSourceNameInput = it },
          label = { Text(stringResource(R.string.settings_opds_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = customSourceUrlInput,
          onValueChange = {
            customSourceUrlInput = it
            customSourceInvalid = false
          },
          label = { Text(stringResource(R.string.settings_custom_source_url_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = {
            Text(
              text = stringResource(R.string.settings_custom_source_url_hint),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          isError = customSourceInvalid,
          supportingText = {
            Text(
              text =
                if (customSourceInvalid) {
                  stringResource(R.string.settings_opds_invalid)
                } else {
                  stringResource(R.string.settings_custom_source_placeholder_tip)
                },
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
          onClick = {
            if (onAddCustomSearchSource(customSourceNameInput, customSourceUrlInput, customSourceType)) {
              customSourceNameInput = ""
              customSourceUrlInput = ""
              customSourceInvalid = false
            } else {
              customSourceInvalid = true
            }
          },
          enabled = customSourceUrlInput.isNotBlank(),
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
            CustomSearchSourceCodec.PRESET_SOURCES.forEach { preset ->
              val alreadyAdded = state.customSearchSources.any { it.urlTemplate.equals(preset.urlTemplate, ignoreCase = true) }
              FilterChip(
                selected = alreadyAdded,
                onClick = {
                  if (!alreadyAdded) {
                    onAddCustomSearchSource(preset.name, preset.urlTemplate, preset.type)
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
        val settingsContext = LocalContext.current
        val settingsLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
        var notifStatus by remember { mutableStateOf(NotificationPermissionHelper.checkStatus(settingsContext)) }
        androidx.compose.runtime.DisposableEffect(settingsLifecycle) {
          val obs =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
              if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notifStatus = NotificationPermissionHelper.checkStatus(settingsContext)
              }
            }
          settingsLifecycle.lifecycle.addObserver(obs)
          onDispose { settingsLifecycle.lifecycle.removeObserver(obs) }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = stringResource(R.string.settings_notif_title),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text =
                stringResource(
                  when (notifStatus) {
                    NotificationPermissionStatus.ENABLED -> R.string.settings_notif_on
                    NotificationPermissionStatus.PROGRESS_CHANNEL_DISABLED -> R.string.settings_notif_channel_off
                    NotificationPermissionStatus.DISABLED -> R.string.settings_notif_off
                  },
                ),
              style = MaterialTheme.typography.bodySmall,
              color =
                if (notifStatus == NotificationPermissionStatus.ENABLED) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.error
                },
            )
          }
          FilledTonalButton(
            onClick = { NotificationPermissionHelper.openNotificationSettings(settingsContext, notifStatus) },
          ) {
            Text(
              stringResource(
                if (notifStatus == NotificationPermissionStatus.ENABLED) {
                  R.string.settings_notif_manage
                } else {
                  R.string.notif_banner_enable
                },
              ),
            )
          }
        }
        HorizontalDivider()
        StorageCleanupCard(
          breakdown = breakdown,
          isClearingCache = state.isClearingCache,
          isDownloadingOrPaused = state.isDownloading || state.isPaused,
          isDeletingBulk = state.isDeletingBulk,
          onClearCacheClicked = onClearCacheClicked,
          onClearSubtitlesClicked = {
            val subs = StorageCleanupHelper.subtitleItems(state.downloadedItems)
            if (subs.isNotEmpty()) {
              onDeleteItemsBulk(subs)
            }
          },
          onOpenCleanupDialog = { showStorageCleanupDialog = true },
        )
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

  editingOpdsCatalog?.let { target ->
    var editName by remember(target.id) { mutableStateOf(target.name) }
    var editUrl by remember(target.id) { mutableStateOf(target.url) }
    var editInvalid by remember(target.id) { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { editingOpdsCatalog = null },
      title = { Text(stringResource(R.string.settings_edit_opds_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = editName,
            onValueChange = { editName = it },
            label = { Text(stringResource(R.string.settings_opds_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = editUrl,
            onValueChange = {
              editUrl = it
              editInvalid = false
            },
            label = { Text(stringResource(R.string.settings_opds_label)) },
            isError = editInvalid,
            supportingText = if (editInvalid) { { Text(stringResource(R.string.settings_opds_invalid)) } } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (onUpdateOpdsCatalog(target.id, editName, editUrl)) {
              editingOpdsCatalog = null
            } else {
              editInvalid = true
            }
          },
          enabled = editUrl.isNotBlank(),
        ) {
          Text(stringResource(R.string.action_save))
        }
      },
      dismissButton = {
        TextButton(onClick = { editingOpdsCatalog = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  editingCustomSource?.let { target ->
    var editName by remember(target.id) { mutableStateOf(target.name) }
    var editUrl by remember(target.id) { mutableStateOf(target.urlTemplate) }
    var editType by remember(target.id) { mutableStateOf(target.type) }
    var editInvalid by remember(target.id) { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { editingCustomSource = null },
      title = { Text(stringResource(R.string.settings_edit_custom_source_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = editType == CustomSourceType.RSS_FEED,
              onClick = { editType = CustomSourceType.RSS_FEED },
              label = { Text(stringResource(R.string.settings_custom_source_type_rss)) },
            )
            FilterChip(
              selected = editType == CustomSourceType.WEB_SEARCH,
              onClick = { editType = CustomSourceType.WEB_SEARCH },
              label = { Text(stringResource(R.string.settings_custom_source_type_web)) },
            )
          }
          OutlinedTextField(
            value = editName,
            onValueChange = { editName = it },
            label = { Text(stringResource(R.string.settings_opds_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = editUrl,
            onValueChange = {
              editUrl = it
              editInvalid = false
            },
            label = { Text(stringResource(R.string.settings_custom_source_url_label)) },
            isError = editInvalid,
            supportingText = {
              Text(
                if (editInvalid) {
                  stringResource(R.string.settings_opds_invalid)
                } else {
                  stringResource(R.string.settings_custom_source_placeholder_tip)
                },
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (onUpdateCustomSearchSource(target.id, editName, editUrl, editType)) {
              editingCustomSource = null
            } else {
              editInvalid = true
            }
          },
          enabled = editUrl.isNotBlank(),
        ) {
          Text(stringResource(R.string.action_save))
        }
      },
      dismissButton = {
        TextButton(onClick = { editingCustomSource = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

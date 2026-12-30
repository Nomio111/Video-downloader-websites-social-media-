package com.example.videodownloader.ui.player

import android.app.Activity
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.R
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.blockParentHorizontalPager
import com.example.videodownloader.ui.common.smoothPagerPageTransition
import androidx.compose.ui.graphics.graphicsLayer
import com.example.videodownloader.ui.network.NetworkMediaBrowserDialog
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.KAWAII_HEADER_ROW_HEIGHT
import java.util.UUID

internal val HubBg: Color
  @Composable get() = MaterialTheme.colorScheme.background
internal val HubBarBg: Color
  @Composable get() = MaterialTheme.colorScheme.surfaceContainer
internal val HubChipBg: Color
  @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
internal val HubCardBg: Color
  @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
internal val HubGreen: Color
  @Composable get() = MaterialTheme.colorScheme.primary
internal val HubOnAccent: Color
  @Composable get() = MaterialTheme.colorScheme.onPrimary
internal val HubNewRed: Color
  @Composable get() = MaterialTheme.colorScheme.secondary
internal val HubOnNewBadge: Color
  @Composable get() = MaterialTheme.colorScheme.onSecondary
internal val HubDanger: Color
  @Composable get() = MaterialTheme.colorScheme.error
internal val HubFolderGray: Color
  @Composable get() = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
internal val HubMuted: Color
  @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val HubText: Color
  @Composable get() = MaterialTheme.colorScheme.onSurface
internal val HubDivider: Color
  @Composable get() = MaterialTheme.colorScheme.outlineVariant

private enum class PlayerHubTab {
  VIDEO,
  MUSIC,
  PLAYLISTS,
}

private sealed interface PlayerHubView {
  data object Root : PlayerHubView
  data class AllItems(val isAudio: Boolean) : PlayerHubView
  data class RecentItems(val isAudio: Boolean) : PlayerHubView
  data class FolderDetail(val folderKey: String, val folderName: String, val isAudio: Boolean) : PlayerHubView
  data class SeriesDetail(val seriesKey: String, val displayTitle: String) : PlayerHubView
  data class MusicGroupDetail(val title: String, val isAlbum: Boolean, val key: String) : PlayerHubView
  data class PlaylistDetail(val title: String, val playlistId: String?, val items: List<DeviceMediaItem>) : PlayerHubView
}

/**
 * Full-screen dark media library hub inspired by MX Player / XPlayer:
 * - Bottom tabs: Video / Music / Playlists
 * - Quick pill chips: All Videos / Downloader / Open File
 * - Continue-watching thumbnail with duration & green progress bar
 * - Device media folders with counts, red NEW badge, Recent row & sort toggle
 */
@Composable
fun PlayerLibraryHubDialog(
  appDownloadedItems: List<DownloadedItem>,
  refreshTrigger: Int = 0,
  onPlayItem: (item: DownloadedItem, playlist: List<DownloadedItem>) -> Unit,
  onOpenDeviceFile: () -> Unit,
  onShareItem: (DownloadedItem) -> Unit,
  onOpenExternalItem: (DownloadedItem) -> Unit,
  onDismiss: () -> Unit,
  onOpenDownloader: () -> Unit = onDismiss,
) {
  val context = LocalContext.current
  val prefsStore = remember(context) { PlaybackPreferencesStore(context) }
  val scope = rememberCoroutineScope()

  val hubTabs = PlayerHubTab.entries
  var selectedTab by rememberSaveable { mutableStateOf(PlayerHubTab.VIDEO) }
  val hubPagerState =
    rememberPagerState(
      initialPage = selectedTab.ordinal,
      pageCount = { hubTabs.size },
    )
  val isHubPagerDragged by hubPagerState.interactionSource.collectIsDraggedAsState()
  var pendingHubTapTab by remember { mutableStateOf<PlayerHubTab?>(null) }

  val hubJumpAlpha = remember { Animatable(1f) }

  LaunchedEffect(isHubPagerDragged) {
    if (isHubPagerDragged) pendingHubTapTab = null
  }

  LaunchedEffect(selectedTab) {
    val targetPage = selectedTab.ordinal
    if (hubPagerState.currentPage != targetPage && !isHubPagerDragged) {
      pendingHubTapTab = selectedTab
      try {
        val dist = kotlin.math.abs(hubPagerState.currentPage - targetPage)
        if (dist == 1) {
          hubPagerState.animateScrollToPage(
            page = targetPage,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
          )
        } else {
          hubJumpAlpha.animateTo(0.20f, tween(durationMillis = 85, easing = FastOutLinearInEasing))
          hubPagerState.scrollToPage(targetPage)
          hubJumpAlpha.animateTo(1f, tween(durationMillis = 190, easing = FastOutSlowInEasing))
        }
      } finally {
        if (hubJumpAlpha.value < 1f) {
          hubJumpAlpha.snapTo(1f)
        }
        if (pendingHubTapTab == selectedTab) {
          pendingHubTapTab = null
        }
      }
    }
  }

  LaunchedEffect(hubPagerState.currentPage) {
    val pageTab = hubTabs.getOrNull(hubPagerState.currentPage) ?: return@LaunchedEffect
    if (pendingHubTapTab == null && pageTab != selectedTab) {
      selectedTab = pageTab
    }
  }

  val highlightedHubTab = pendingHubTapTab ?: hubTabs.getOrNull(hubPagerState.currentPage) ?: selectedTab
  val selectHubTab: (PlayerHubTab) -> Unit = { target ->
    if (selectedTab != target) {
      pendingHubTapTab = target
      selectedTab = target
    }
  }
  var activeView by rememberSaveable(stateSaver = PlayerHubViewSaver) {
    mutableStateOf<PlayerHubView>(PlayerHubView.Root)
  }
  var sortOrder by rememberSaveable { mutableStateOf(PlayerFolderSortOrder.NAME_ASC) }
  var isSearchVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var refreshTick by remember { mutableIntStateOf(0) }
  var showTopMenu by remember { mutableStateOf(false) }
  var backgroundVideoAudioEnabled by remember {
    mutableStateOf(prefsStore.loadSettings().backgroundVideoAudioEnabled)
  }
  var autoPlayNextEnabled by remember {
    mutableStateOf(prefsStore.loadSettings().autoPlayNextEnabled)
  }
  var showBgAudioConfirmDialog by remember { mutableStateOf(false) }
  var watchedUris by remember { mutableStateOf(prefsStore.loadWatchedUris()) }
  var activeFilter by remember { mutableStateOf(HubMediaFilter.ALL) }
  var selectedMediaUris by remember { mutableStateOf(emptySet<String>()) }
  var showBulkDeleteConfirm by remember { mutableStateOf(false) }
  var folderAliases by remember { mutableStateOf(prefsStore.loadFolderAliases()) }
  var hiddenFolderKeys by remember { mutableStateOf(prefsStore.loadHiddenFolderKeys()) }
  var pinnedFolderKeys by remember { mutableStateOf(prefsStore.loadPinnedFolderKeys()) }
  var pendingRenameFolder by remember { mutableStateOf<MediaFolderSummary?>(null) }
  var pendingInfoFolder by remember { mutableStateOf<MediaFolderSummary?>(null) }
  var pendingDeleteFolder by remember { mutableStateOf<MediaFolderSummary?>(null) }
  var showHiddenFoldersDialog by remember { mutableStateOf(false) }

  var hasVideoPermission by remember { mutableStateOf(DeviceMediaLibraryScanner.hasVideoReadPermission(context)) }
  var hasAudioPermission by remember { mutableStateOf(DeviceMediaLibraryScanner.hasAudioReadPermission(context)) }
  var isScanning by remember { mutableStateOf(true) }
  var allVideos by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
  var allAudio by remember { mutableStateOf<List<DeviceMediaItem>>(emptyList()) }
  var savedPositions by remember { mutableStateOf(prefsStore.loadPositionMap()) }
  var savedPositionUpdatedAt by remember { mutableStateOf(prefsStore.loadPositionUpdatedAtMap()) }
  var recentWatchedUris by remember { mutableStateOf(prefsStore.loadRecentWatchedUris()) }
  var hiddenContinueUris by remember { mutableStateOf(prefsStore.loadHiddenContinueUris()) }
  var userPlaylists by remember { mutableStateOf(prefsStore.loadPlaylists()) }
  var recentExternals by remember { mutableStateOf(prefsStore.loadRecentExternals()) }

  // Playlist creation / add-to-playlist / rename dialogs
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var showNetworkBrowserDialog by remember { mutableStateOf(false) }
  var pendingAddUrisToPlaylist by remember { mutableStateOf<List<String>?>(null) }
  var pendingRenamePlaylist by remember { mutableStateOf<UserMediaPlaylist?>(null) }
  var pendingDeleteMedia by remember { mutableStateOf<DeviceMediaItem?>(null) }
  var pendingRenameMedia by remember { mutableStateOf<DeviceMediaItem?>(null) }
  var pendingInfoMedia by remember { mutableStateOf<DeviceMediaItem?>(null) }
  var consentDeleteItem by remember { mutableStateOf<DeviceMediaItem?>(null) }
  var consentRenamePair by remember { mutableStateOf<Pair<DeviceMediaItem, String>?>(null) }

  fun onMediaDeletedSuccess(item: DeviceMediaItem) {
    allVideos = allVideos.filterNot { it.contentUri == item.contentUri }
    allAudio = allAudio.filterNot { it.contentUri == item.contentUri }
    prefsStore.clearPosition(item.contentUri)
    prefsStore.hideFromContinueWatching(item.contentUri)
    savedPositions = savedPositions - item.contentUri
    savedPositionUpdatedAt = savedPositionUpdatedAt - item.contentUri
    recentWatchedUris = recentWatchedUris.filterNot { it == item.contentUri }
    hiddenContinueUris = hiddenContinueUris - item.contentUri
    val updatedPlaylists =
      userPlaylists.map { pl ->
        if (item.contentUri in pl.itemUris) pl.copy(itemUris = pl.itemUris.filterNot { it == item.contentUri }) else pl
      }
    if (updatedPlaylists != userPlaylists) {
      userPlaylists = updatedPlaylists
      prefsStore.savePlaylists(updatedPlaylists)
    }
    if (UnifiedPlayerEngine.state.value.currentItem?.contentUri == item.contentUri) {
      UnifiedPlayerEngine.stopFromMiniPlayer()
    }
    Toast.makeText(context, context.getString(R.string.player_hub_deleted_toast), Toast.LENGTH_SHORT).show()
    refreshTick++
  }

  fun onMediaRenamedSuccess(item: DeviceMediaItem, newName: String) {
    allVideos = allVideos.map { if (it.contentUri == item.contentUri) it.copy(title = newName) else it }
    allAudio = allAudio.map { if (it.contentUri == item.contentUri) it.copy(title = newName) else it }
    Toast.makeText(context, context.getString(R.string.player_hub_renamed_toast), Toast.LENGTH_SHORT).show()
    refreshTick++
  }

  val deleteConsentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
      val target = consentDeleteItem
      consentDeleteItem = null
      if (target != null && res.resultCode == Activity.RESULT_OK) {
        onMediaDeletedSuccess(target)
      }
    }

  val renameConsentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
      val pair = consentRenamePair
      consentRenamePair = null
      if (pair != null && res.resultCode == Activity.RESULT_OK) {
        scope.launch {
          when (DeviceMediaFileActions.renameMediaFile(context, pair.first, pair.second, skipConsentCheck = true)) {
            MediaFileOpResult.Success -> onMediaRenamedSuccess(pair.first, pair.second)
            else -> Toast.makeText(context, context.getString(R.string.player_hub_rename_failed_toast), Toast.LENGTH_SHORT).show()
          }
        }
      }
    }

  fun requestDeleteMedia(item: DeviceMediaItem) {
    scope.launch {
      when (val result = DeviceMediaFileActions.deleteMediaFile(context, item)) {
        MediaFileOpResult.Success -> onMediaDeletedSuccess(item)
        is MediaFileOpResult.NeedsConsent -> {
          consentDeleteItem = item
          runCatching { deleteConsentLauncher.launch(IntentSenderRequest.Builder(result.intentSender).build()) }
            .onFailure {
              consentDeleteItem = null
              Toast.makeText(context, context.getString(R.string.player_hub_delete_failed_toast), Toast.LENGTH_SHORT).show()
            }
        }
        MediaFileOpResult.Failed ->
          Toast.makeText(context, context.getString(R.string.player_hub_delete_failed_toast), Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun requestRenameMedia(item: DeviceMediaItem, newName: String) {
    scope.launch {
      when (val result = DeviceMediaFileActions.renameMediaFile(context, item, newName)) {
        MediaFileOpResult.Success -> onMediaRenamedSuccess(item, newName)
        is MediaFileOpResult.NeedsConsent -> {
          consentRenamePair = item to newName
          runCatching { renameConsentLauncher.launch(IntentSenderRequest.Builder(result.intentSender).build()) }
            .onFailure {
              consentRenamePair = null
              Toast.makeText(context, context.getString(R.string.player_hub_rename_failed_toast), Toast.LENGTH_SHORT).show()
            }
        }
        MediaFileOpResult.Failed ->
          Toast.makeText(context, context.getString(R.string.player_hub_rename_failed_toast), Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun resetMediaProgress(item: DeviceMediaItem) {
    prefsStore.clearPosition(item.contentUri)
    savedPositions = savedPositions - item.contentUri
    savedPositionUpdatedAt = savedPositionUpdatedAt - item.contentUri
  }
  var showShortcutPromptDialog by remember {
    mutableStateOf(
      !prefsStore.hasPromptedPlayerShortcut() &&
        !PlayerShortcutHelper.isPlayerLauncherAliasEnabled(context),
    )
  }

  val mediaPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      hasVideoPermission = DeviceMediaLibraryScanner.hasVideoReadPermission(context)
      hasAudioPermission = DeviceMediaLibraryScanner.hasAudioReadPermission(context)
      refreshTick++
    }

  val fallbackVideoFolder = stringResource(R.string.app_name)
  val fallbackMusicFolder = stringResource(R.string.player_hub_tab_music)

  LaunchedEffect(appDownloadedItems, hasVideoPermission, hasAudioPermission, refreshTick, refreshTrigger) {
    isScanning = true
    allVideos = DeviceMediaLibraryScanner.scanVideos(context, appDownloadedItems, fallbackVideoFolder)
    allAudio = DeviceMediaLibraryScanner.scanAudio(context, appDownloadedItems, fallbackMusicFolder)
    savedPositions = prefsStore.loadPositionMap()
    savedPositionUpdatedAt = prefsStore.loadPositionUpdatedAtMap()
    recentWatchedUris = prefsStore.loadRecentWatchedUris()
    hiddenContinueUris = prefsStore.loadHiddenContinueUris()
    recentExternals = prefsStore.loadRecentExternals()
    watchedUris = prefsStore.loadWatchedUris()
    folderAliases = prefsStore.loadFolderAliases()
    hiddenFolderKeys = prefsStore.loadHiddenFolderKeys()
    pinnedFolderKeys = prefsStore.loadPinnedFolderKeys()
    val refreshedSettings = prefsStore.loadSettings()
    backgroundVideoAudioEnabled = refreshedSettings.backgroundVideoAudioEnabled
    autoPlayNextEnabled = refreshedSettings.autoPlayNextEnabled
    isScanning = false
  }

  val nowMs = remember(refreshTick, allVideos.size, allAudio.size) { System.currentTimeMillis() }
  val rawVideoFolders = remember(allVideos, nowMs, sortOrder, searchQuery) {
    DeviceMediaLibraryHelper.groupByFolder(allVideos, nowMs, sortOrder, searchQuery)
  }
  val rawAudioFolders = remember(allAudio, nowMs, sortOrder, searchQuery) {
    DeviceMediaLibraryHelper.groupByFolder(allAudio, nowMs, sortOrder, searchQuery)
  }
  val originalFolderNames = remember(rawVideoFolders, rawAudioFolders) {
    (rawVideoFolders + rawAudioFolders).associate { it.folderKey to it.displayName }
  }
  val videoFolders = remember(rawVideoFolders, folderAliases, hiddenFolderKeys, pinnedFolderKeys) {
    FolderCustomizationHelper.applyCustomizations(rawVideoFolders, folderAliases, hiddenFolderKeys, pinnedFolderKeys)
  }
  val audioFolders = remember(rawAudioFolders, folderAliases, hiddenFolderKeys, pinnedFolderKeys) {
    FolderCustomizationHelper.applyCustomizations(rawAudioFolders, folderAliases, hiddenFolderKeys, pinnedFolderKeys)
  }
  val recentVideos = remember(allVideos, nowMs) {
    DeviceMediaLibraryHelper.recentItems(allVideos, nowMs)
  }
  val recentAudio = remember(allAudio, nowMs) {
    DeviceMediaLibraryHelper.recentItems(allAudio, nowMs)
  }
  val allMediaByUri = remember(allVideos, allAudio) {
    (allVideos + allAudio).associateBy { it.contentUri }
  }
  val seriesGroups = remember(allVideos, watchedUris) {
    SeriesGrouper.groupSeries(allVideos, watchedUris)
  }
  val isSelectionMode = selectedMediaUris.isNotEmpty()
  val toggleSelection: (DeviceMediaItem) -> Unit = { media ->
    selectedMediaUris =
      if (media.contentUri in selectedMediaUris) {
        selectedMediaUris - media.contentUri
      } else {
        selectedMediaUris + media.contentUri
      }
  }
  val toggleWatchedState: (DeviceMediaItem) -> Unit = { media ->
    val nowWatched = prefsStore.toggleWatched(media.contentUri)
    watchedUris = if (nowWatched) watchedUris + media.contentUri else watchedUris - media.contentUri
  }

  val continueWatchingVideos =
    remember(allVideos, recentWatchedUris, savedPositions, savedPositionUpdatedAt, hiddenContinueUris) {
      DeviceMediaLibraryHelper.continueWatchingVideos(
        allVideos = allVideos,
        recentWatchedUris = recentWatchedUris,
        savedPositions = savedPositions,
        positionUpdatedAtMs = savedPositionUpdatedAt,
        excludedUris = hiddenContinueUris,
      )
    }

  fun playDeviceMediaList(target: DeviceMediaItem, list: List<DeviceMediaItem>) {
    prefsStore.saveLastWatchedUri(target.contentUri)
    recentWatchedUris = listOf(target.contentUri) + recentWatchedUris.filterNot { it == target.contentUri }
    hiddenContinueUris = hiddenContinueUris - target.contentUri
    onPlayItem(target.toDownloadedItem(), list.map { it.toDownloadedItem() })
  }

  fun enqueuePlayNext(target: DeviceMediaItem) {
    when (UnifiedPlayerEngine.enqueuePlayNext(target.toDownloadedItem())) {
      EnqueueNextResult.ADDED_NEXT ->
        Toast.makeText(
          context,
          context.getString(R.string.player_hub_added_play_next_toast, target.title),
          Toast.LENGTH_SHORT,
        ).show()
      EnqueueNextResult.ALREADY_PLAYING ->
        Toast.makeText(
          context,
          context.getString(R.string.player_hub_already_playing_toast),
          Toast.LENGTH_SHORT,
        ).show()
      EnqueueNextResult.EMPTY_QUEUE ->
        playDeviceMediaList(target, listOf(target))
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnClickOutside = false,
      ),
  ) {
    BackHandler {
      if (isSelectionMode) {
        selectedMediaUris = emptySet()
      } else if (isSearchVisible) {
        isSearchVisible = false
        searchQuery = ""
      } else if (activeView !is PlayerHubView.Root) {
        activeView = PlayerHubView.Root
      } else {
        onDismiss()
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .background(HubBg)
          .navigationBarsPadding(),
    ) {
      // Top Bar (matches BookReaderShelfHeader kawaii gradient style)
      val headerColors = MaterialTheme.colorScheme
      val isDarkHeaderSurface = headerColors.surface.luminance() < 0.4f
      val headerShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
      val headerGradient =
        remember(
          headerColors.primaryContainer,
          headerColors.secondaryContainer,
          headerColors.tertiaryContainer,
          isDarkHeaderSurface,
        ) {
          Brush.linearGradient(
            colors =
              listOf(
                headerColors.primaryContainer,
                headerColors.secondaryContainer,
                headerColors.tertiaryContainer.copy(alpha = if (isDarkHeaderSurface) 0.55f else 0.72f),
              ),
            start = Offset(0f, 0f),
            end = Offset(900f, 260f),
          )
        }
      val headerContentColor = headerColors.onPrimaryContainer

      Surface(
        color = Color.Transparent,
        shape = headerShape,
        shadowElevation = if (isDarkHeaderSurface) 2.dp else 3.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(headerShape)
            .background(headerGradient)
            .border(
              width = 1.dp,
              brush =
                Brush.horizontalGradient(
                  listOf(
                    headerColors.outlineVariant.copy(alpha = 0.20f),
                    headerColors.primary.copy(alpha = 0.24f),
                    headerColors.outlineVariant.copy(alpha = 0.20f),
                  ),
                ),
              shape = headerShape,
            )
            .statusBarsPadding(),
      ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(KAWAII_HEADER_ROW_HEIGHT)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.36f else 0.62f),
          shape = CircleShape,
          border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.12f)),
          onClick = {
            if (isSelectionMode) {
              selectedMediaUris = emptySet()
            } else if (activeView !is PlayerHubView.Root) {
              activeView = PlayerHubView.Root
            } else {
              onDismiss()
            }
          },
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.action_close),
              tint = headerContentColor,
              modifier = Modifier.size(19.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isSelectionMode) {
          Text(
            text = stringResource(R.string.player_hub_selected_count, selectedMediaUris.size),
            color = headerContentColor,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Surface(
            color = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.40f else 0.56f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.10f)),
          ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
              Row(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  modifier = Modifier.size(34.dp),
                  onClick = {
                    val currentList =
                      when (val v = activeView) {
                        is PlayerHubView.AllItems -> if (v.isAudio) allAudio else allVideos
                        is PlayerHubView.RecentItems -> if (v.isAudio) recentAudio else recentVideos
                        is PlayerHubView.FolderDetail -> (if (v.isAudio) allAudio else allVideos).filter { it.folderKey == v.folderKey }
                        is PlayerHubView.SeriesDetail -> seriesGroups.firstOrNull { it.seriesKey == v.seriesKey }?.episodes.orEmpty()
                        is PlayerHubView.MusicGroupDetail -> {
                          val groups = if (v.isAlbum) MusicLibraryGrouper.groupByAlbum(allAudio) else MusicLibraryGrouper.groupByArtist(allAudio)
                          groups.firstOrNull { it.key == v.key }?.tracks.orEmpty()
                        }
                        is PlayerHubView.PlaylistDetail -> {
                          val pl = v.playlistId?.let { id -> userPlaylists.firstOrNull { it.id == id } }
                          pl?.itemUris?.mapNotNull { allMediaByUri[it] } ?: v.items
                        }
                        PlayerHubView.Root -> if (selectedTab == PlayerHubTab.MUSIC) filterItemsByQuery(allAudio, searchQuery) else emptyList()
                      }
                    selectedMediaUris = currentList.mapTo(LinkedHashSet()) { it.contentUri }
                  },
                ) {
                  Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.player_hub_select_all), tint = headerContentColor, modifier = Modifier.size(20.dp))
                }
                IconButton(
                  modifier = Modifier.size(34.dp),
                  onClick = {
                    val uris = selectedMediaUris.toList()
                    selectedMediaUris = emptySet()
                    if (uris.isNotEmpty()) pendingAddUrisToPlaylist = uris
                  },
                ) {
                  Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = stringResource(R.string.player_hub_add_to_playlist), tint = headerContentColor, modifier = Modifier.size(20.dp))
                }
                IconButton(
                  modifier = Modifier.size(34.dp),
                  onClick = {
                    val selected = selectedMediaUris.mapNotNull { allMediaByUri[it] }
                    selectedMediaUris = emptySet()
                    if (selected.size == 1) {
                      onShareItem(selected.first().toDownloadedItem())
                    } else if (selected.size > 1) {
                      val uris = ArrayList(selected.mapNotNull { runCatching { android.net.Uri.parse(it.contentUri) }.getOrNull() })
                      if (uris.isNotEmpty()) {
                        val shareIntent =
                          android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).apply {
                            type = "*/*"
                            putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                          }
                        runCatching {
                          context.startActivity(
                            android.content.Intent.createChooser(shareIntent, context.getString(R.string.action_share)),
                          )
                        }
                      }
                    }
                  },
                ) {
                  Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share), tint = headerContentColor, modifier = Modifier.size(20.dp))
                }
                IconButton(modifier = Modifier.size(34.dp), onClick = { showBulkDeleteConfirm = true }) {
                  Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete_file), tint = headerColors.error, modifier = Modifier.size(20.dp))
                }
              }
            }
          }
        } else if (isSearchVisible) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
              Text(stringResource(R.string.player_hub_search_hint), color = headerContentColor.copy(alpha = 0.65f), maxLines = 1)
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = headerContentColor,
                unfocusedTextColor = headerContentColor,
                focusedContainerColor = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.45f else 0.72f),
                unfocusedContainerColor = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.35f else 0.62f),
                focusedBorderColor = headerColors.primary,
                unfocusedBorderColor = headerContentColor.copy(alpha = 0.16f),
                cursorColor = headerColors.primary,
              ),
            modifier = Modifier.weight(1f).padding(end = 6.dp),
          )
          Surface(
            color = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.36f else 0.62f),
            shape = CircleShape,
            border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.12f)),
            onClick = {
              isSearchVisible = false
              searchQuery = ""
            },
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = headerContentColor, modifier = Modifier.size(20.dp))
            }
          }
        } else {
          if (activeView is PlayerHubView.Root) {
            Image(
              painter = painterResource(R.drawable.ic_player_shortcut_chibi_foreground),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, headerColors.primary.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          val headerTitle =
            when (val v = activeView) {
              PlayerHubView.Root ->
                when (highlightedHubTab) {
                  PlayerHubTab.VIDEO -> stringResource(R.string.player_shortcut_label)
                  PlayerHubTab.MUSIC -> stringResource(R.string.player_hub_tab_music)
                  PlayerHubTab.PLAYLISTS -> stringResource(R.string.player_hub_tab_playlists)
                }
              is PlayerHubView.AllItems ->
                if (v.isAudio) stringResource(R.string.player_hub_all_music) else stringResource(R.string.player_hub_all_videos)
              is PlayerHubView.RecentItems -> stringResource(R.string.player_hub_recent)
              is PlayerHubView.FolderDetail -> v.folderName
              is PlayerHubView.SeriesDetail -> v.displayTitle
              is PlayerHubView.MusicGroupDetail -> v.title
              is PlayerHubView.PlaylistDetail -> v.title
            }
          val headerSubtitle =
            when (val v = activeView) {
              PlayerHubView.Root ->
                when (highlightedHubTab) {
                  PlayerHubTab.VIDEO -> stringResource(R.string.player_hub_subtitle_videos, allVideos.size)
                  PlayerHubTab.MUSIC -> stringResource(R.string.player_hub_subtitle_music, allAudio.size)
                  PlayerHubTab.PLAYLISTS -> stringResource(R.string.player_hub_subtitle_playlists, userPlaylists.size)
                }
              is PlayerHubView.AllItems ->
                if (v.isAudio) {
                  stringResource(R.string.player_hub_subtitle_music, allAudio.size)
                } else {
                  stringResource(R.string.player_hub_subtitle_videos, allVideos.size)
                }
              is PlayerHubView.RecentItems ->
                stringResource(R.string.player_hub_subtitle_items, if (v.isAudio) recentAudio.size else recentVideos.size)
              is PlayerHubView.FolderDetail -> {
                val count = (if (v.isAudio) allAudio else allVideos).count { it.folderKey == v.folderKey }
                stringResource(R.string.player_hub_subtitle_items, count)
              }
              is PlayerHubView.SeriesDetail -> {
                val count = seriesGroups.firstOrNull { it.seriesKey == v.seriesKey }?.episodes?.size ?: 0
                stringResource(R.string.player_hub_subtitle_items, count)
              }
              is PlayerHubView.MusicGroupDetail -> {
                val groups = if (v.isAlbum) MusicLibraryGrouper.groupByAlbum(allAudio) else MusicLibraryGrouper.groupByArtist(allAudio)
                val count = groups.firstOrNull { it.key == v.key }?.tracks?.size ?: 0
                stringResource(R.string.player_hub_subtitle_music, count)
              }
              is PlayerHubView.PlaylistDetail -> {
                val pl = v.playlistId?.let { id -> userPlaylists.firstOrNull { it.id == id } }
                val count = pl?.itemUris?.count { it in allMediaByUri } ?: v.items.size
                stringResource(R.string.player_hub_subtitle_items, count)
              }
            }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = headerTitle,
              color = headerContentColor,
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = headerSubtitle,
              color = headerContentColor.copy(alpha = 0.72f),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Surface(
            color = headerColors.surface.copy(alpha = if (isDarkHeaderSurface) 0.40f else 0.56f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.10f)),
          ) {
          CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
          Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
          IconButton(onClick = { isSearchVisible = true }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.player_hub_search), tint = headerContentColor, modifier = Modifier.size(20.dp))
          }
          IconButton(onClick = onOpenDeviceFile, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.FolderOpen, contentDescription = stringResource(R.string.player_open_device_file), tint = headerContentColor, modifier = Modifier.size(20.dp))
          }
          Box {
            IconButton(onClick = { showTopMenu = true }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.Default.MoreVert, contentDescription = null, tint = headerContentColor, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(
              expanded = showTopMenu,
              onDismissRequest = { showTopMenu = false },
              shape = AppDropdownShape,
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.network_title)) },
                leadingIcon = { Icon(Icons.Default.Lan, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  showNetworkBrowserDialog = true
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_refresh)) },
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  refreshTick++
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_new_playlist)) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  showCreatePlaylistDialog = true
                },
              )
              if (hiddenFolderKeys.isNotEmpty()) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.player_hub_hidden_folders_menu, hiddenFolderKeys.size)) },
                  leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                  onClick = {
                    showTopMenu = false
                    showHiddenFoldersDialog = true
                  },
                )
              }
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (autoPlayNextEnabled) {
                        R.string.player_auto_next_on
                      } else {
                        R.string.player_auto_next_off
                      },
                    ),
                  )
                },
                leadingIcon = {
                  Icon(
                    Icons.Default.SkipNext,
                    contentDescription = null,
                    tint = if (autoPlayNextEnabled) HubGreen else MaterialTheme.colorScheme.onSurface,
                  )
                },
                onClick = {
                  showTopMenu = false
                  val next = !autoPlayNextEnabled
                  autoPlayNextEnabled = next
                  UnifiedPlayerEngine.setAutoPlayNextEnabled(next)
                  Toast.makeText(
                    context,
                    context.getString(if (next) R.string.player_auto_next_on else R.string.player_auto_next_off),
                    Toast.LENGTH_SHORT,
                  ).show()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (backgroundVideoAudioEnabled) {
                        R.string.player_background_audio_on
                      } else {
                        R.string.player_background_audio_off
                      },
                    ),
                  )
                },
                leadingIcon = {
                  Icon(
                    Icons.Default.Headphones,
                    contentDescription = null,
                    tint =
                      if (backgroundVideoAudioEnabled) {
                        MaterialTheme.colorScheme.primary
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                  )
                },
                onClick = {
                  showTopMenu = false
                  showBgAudioConfirmDialog = true
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_add_shortcut)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  val enabledAlias = PlayerShortcutHelper.setPlayerLauncherAliasEnabled(context, true)
                  val msgRes =
                    if (enabledAlias) {
                      R.string.player_launcher_icon_enabled_no_badge
                    } else {
                      R.string.player_launcher_icon_failed
                    }
                  Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_LONG).show()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_downloader_chip)) },
                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                onClick = {
                  showTopMenu = false
                  onOpenDownloader()
                },
              )
            }
          } // Box (menu)
          } // Row (capsule)
          } // CompositionLocalProvider
          } // Surface (capsule)
        } // else
      } // Row (header)
      } // Box (gradient)
      } // Surface (header)

      // Main Content Body
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (val view = activeView) {
          PlayerHubView.Root -> {
            HorizontalPager(
              state = hubPagerState,
              beyondViewportPageCount = 1,
              modifier =
                Modifier
                  .fillMaxSize()
                  .graphicsLayer { alpha = hubJumpAlpha.value },
            ) { page ->
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .smoothPagerPageTransition(pagerState = hubPagerState, page = page, minAlpha = 0.82f, minScale = 0.98f),
            ) {
            when (hubTabs[page]) {
              PlayerHubTab.MUSIC -> {
                val filteredAudio = remember(allAudio, searchQuery) { filterItemsByQuery(allAudio, searchQuery) }
                MusicHubRootTab(
                  allAudio = filteredAudio,
                  folders = audioFolders,
                  savedPositions = savedPositions,
                  watchedUris = watchedUris,
                  pinnedFolderKeys = pinnedFolderKeys,
                  selectedUris = selectedMediaUris,
                  hasPermission = hasAudioPermission,
                  isScanning = isScanning,
                  onRequestPermission = { mediaPermissionLauncher.launch(DeviceMediaLibraryScanner.requiredMediaPermissions()) },
                  onOpenDownloader = onOpenDownloader,
                  onCycleSortOrder = { sortOrder = sortOrder.next() },
                  onPlayTracks = { target, playlist -> playDeviceMediaList(target, playlist) },
                  onOpenFolder = { folder ->
                    activeView = PlayerHubView.FolderDetail(folder.folderKey, folder.displayName, isAudio = true)
                  },
                  onAddFolderToPlaylist = { folder ->
                    pendingAddUrisToPlaylist = folder.items.map { it.contentUri }
                  },
                  onToggleFolderPin = { folder ->
                    val nowPinned = prefsStore.toggleFolderPinned(folder.folderKey)
                    pinnedFolderKeys =
                      if (nowPinned) pinnedFolderKeys + folder.folderKey else pinnedFolderKeys - folder.folderKey
                  },
                  onRenameFolder = { folder -> pendingRenameFolder = folder },
                  onShowFolderInfo = { folder -> pendingInfoFolder = folder },
                  onResetFolderProgress = { folder ->
                    val uris = folder.items.map { it.contentUri }.toSet()
                    uris.forEach { prefsStore.clearPosition(it) }
                    savedPositions = savedPositions - uris
                    savedPositionUpdatedAt = savedPositionUpdatedAt - uris
                    Toast.makeText(
                      context,
                      context.getString(R.string.player_hub_folder_progress_reset_toast),
                      Toast.LENGTH_SHORT,
                    ).show()
                  },
                  onHideFolder = { folder ->
                    prefsStore.setFolderHidden(folder.folderKey, true)
                    hiddenFolderKeys = hiddenFolderKeys + folder.folderKey
                    Toast.makeText(
                      context,
                      context.getString(R.string.player_hub_folder_hidden_toast),
                      Toast.LENGTH_SHORT,
                    ).show()
                  },
                  onDeleteFolder = { folder -> pendingDeleteFolder = folder },
                  onOpenAlbum = { album ->
                    activeView = PlayerHubView.MusicGroupDetail(title = album.title, isAlbum = true, key = album.key)
                  },
                  onOpenArtist = { artist ->
                    activeView = PlayerHubView.MusicGroupDetail(title = artist.title, isAlbum = false, key = artist.key)
                  },
                  onToggleSelect = toggleSelection,
                  onToggleWatched = toggleWatchedState,
                  onPlayNext = { chosen -> enqueuePlayNext(chosen) },
                  onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
                  onRename = { chosen -> pendingRenameMedia = chosen },
                  onShowInfo = { chosen -> pendingInfoMedia = chosen },
                  onResetProgress = { chosen -> resetMediaProgress(chosen) },
                  onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
                  onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
                  onDelete = { chosen -> pendingDeleteMedia = chosen },
                )
              }

              PlayerHubTab.VIDEO -> {
                val isAudioTab = false
                val folders = if (isAudioTab) audioFolders else videoFolders
                val recentList = if (isAudioTab) recentAudio else recentVideos
                val hasPerm = if (isAudioTab) hasAudioPermission else hasVideoPermission

                LazyColumn(
                  modifier = Modifier.fillMaxSize(),
                  contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                  // Pill Chips Row (All Videos / Downloader / Open File)
                  item(key = "quick_pills") {
                    Row(
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .blockParentHorizontalPager()
                          .horizontalScroll(rememberScrollState())
                          .padding(horizontal = 14.dp, vertical = 6.dp),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      HubPillChip(
                        icon = if (isAudioTab) Icons.Default.MusicNote else Icons.Default.SmartDisplay,
                        label =
                          if (isAudioTab) {
                            stringResource(R.string.player_hub_all_music)
                          } else {
                            stringResource(R.string.player_hub_all_videos)
                          },
                        onClick = { activeView = PlayerHubView.AllItems(isAudio = isAudioTab) },
                      )
                      HubPillChip(
                        icon = Icons.Default.Download,
                        label = stringResource(R.string.player_hub_downloader_chip),
                        onClick = onOpenDownloader,
                      )
                      HubPillChip(
                        icon = Icons.Default.FolderOpen,
                        label = stringResource(R.string.player_open_device_file),
                        onClick = onOpenDeviceFile,
                      )
                    }
                  }

                  // Continue Watching / Recent Videos Thumbnail Strip (Video tab)
                  if (!isAudioTab && continueWatchingVideos.isNotEmpty()) {
                    item(key = "continue_strip") {
                      LazyRow(
                        modifier = Modifier.fillMaxWidth().blockParentHorizontalPager(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                      ) {
                        items(
                          items = continueWatchingVideos,
                          key = { it.contentUri },
                        ) { video ->
                          val savedPos = savedPositions[video.contentUri] ?: 0L
                          val progress = DeviceMediaLibraryHelper.computeResumeProgressFraction(savedPos, video.durationMs)
                          ContinueWatchingCard(
                            item = video,
                            savedPositionMs = savedPos,
                            progressFraction = progress,
                            onClick = { playDeviceMediaList(video, allVideos) },
                            onRemoveFromRecent = {
                              prefsStore.hideFromContinueWatching(video.contentUri)
                              recentWatchedUris = recentWatchedUris.filterNot { it == video.contentUri }
                              hiddenContinueUris = hiddenContinueUris + video.contentUri
                            },
                            onResetProgress = {
                              prefsStore.clearPosition(video.contentUri)
                              savedPositions = savedPositions - video.contentUri
                              savedPositionUpdatedAt = savedPositionUpdatedAt - video.contentUri
                            },
                            onPlayNext = { enqueuePlayNext(video) },
                            onAddToPlaylist = { pendingAddUrisToPlaylist = listOf(video.contentUri) },
                            onShare = { onShareItem(video.toDownloadedItem()) },
                            onRename = { pendingRenameMedia = video },
                            onShowInfo = { pendingInfoMedia = video },
                            onDelete = { pendingDeleteMedia = video },
                          )
                        }
                        if (recentList.isNotEmpty()) {
                          item(key = "continue_strip_more") {
                            Box(
                              modifier =
                                Modifier
                                  .width(40.dp)
                                  .height(94.dp)
                                  .clip(RoundedCornerShape(8.dp))
                                  .clickable { activeView = PlayerHubView.RecentItems(isAudio = false) },
                              contentAlignment = Alignment.Center,
                            ) {
                              Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.player_hub_recent),
                                tint = HubMuted,
                                modifier = Modifier.size(28.dp),
                              )
                            }
                          }
                        }
                      }
                    }
                  }

                  // Permission prompt card if device media access not granted yet
                  if (!hasPerm) {
                    item(key = "perm_card") {
                      Surface(
                        color = HubCardBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                      ) {
                        Row(
                          modifier = Modifier.padding(14.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          Text(
                            text = stringResource(R.string.player_hub_permission_hint),
                            color = HubText.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                          )
                          Button(
                            onClick = { mediaPermissionLauncher.launch(DeviceMediaLibraryScanner.requiredMediaPermissions()) },
                            colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = HubOnAccent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                          ) {
                            Text(stringResource(R.string.player_hub_grant_permission), fontWeight = FontWeight.SemiBold)
                          }
                        }
                      }
                    }
                  }

                  // Auto-grouped Series section (Video tab only)
                  if (!isAudioTab && seriesGroups.isNotEmpty() && searchQuery.isBlank()) {
                    item(key = "series_header") {
                      Text(
                        text = stringResource(R.string.player_hub_series_section, seriesGroups.size),
                        color = HubText.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                      )
                    }
                    items(seriesGroups, key = { "series_${it.seriesKey}" }) { series ->
                      Surface(
                        color = HubCardBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier =
                          Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clickable {
                              activeView = PlayerHubView.SeriesDetail(series.seriesKey, series.displayTitle)
                            },
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = HubGreen,
                            modifier = Modifier.size(28.dp),
                          )
                          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                              text = series.displayTitle,
                              color = HubText,
                              fontSize = 15.sp,
                              fontWeight = FontWeight.Medium,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                              text = stringResource(R.string.player_hub_series_progress, series.watchedCount, series.totalCount),
                              color = HubMuted,
                              fontSize = 12.sp,
                            )
                          }
                          Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = HubMuted,
                          )
                        }
                      }
                    }
                  }

                  // Folder Header ("10 ПАПКИ" + Sort icon)
                  item(key = "folders_header") {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = stringResource(R.string.player_hub_folders_count, folders.size),
                        color = HubText.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.weight(1f),
                      )
                      IconButton(
                        onClick = { sortOrder = sortOrder.next() },
                        modifier = Modifier.size(36.dp),
                      ) {
                        Icon(
                          Icons.Default.SwapVert,
                          contentDescription = stringResource(R.string.player_hub_sort),
                          tint = HubText,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }

                  if (isScanning && folders.isEmpty()) {
                    item(key = "loading") {
                      Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = HubGreen)
                      }
                    }
                  } else {
                    // Special "Недавние" row
                    if (recentList.isNotEmpty() && searchQuery.isBlank()) {
                      item(key = "recent_row") {
                        Row(
                          modifier =
                            Modifier
                              .fillMaxWidth()
                              .clickable { activeView = PlayerHubView.RecentItems(isAudio = isAudioTab) }
                              .padding(horizontal = 16.dp, vertical = 12.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                          Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(
                              imageVector = Icons.Default.Folder,
                              contentDescription = null,
                              tint = HubFolderGray,
                              modifier = Modifier.size(42.dp),
                            )
                            Icon(
                              imageVector = Icons.Default.History,
                              contentDescription = null,
                              tint = HubBg,
                              modifier = Modifier.size(16.dp).padding(top = 3.dp),
                            )
                          }
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                          ) {
                            Text(
                              text = stringResource(R.string.player_hub_recent),
                              color = HubText,
                              fontSize = 17.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                              text =
                                if (isAudioTab) {
                                  stringResource(R.string.player_hub_added_audio, recentList.size)
                                } else {
                                  stringResource(R.string.player_hub_added_videos, recentList.size)
                                },
                              color = HubGreen,
                              fontSize = 14.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }
                      }
                    }

                    // Device Media Folders
                    items(folders, key = { "${selectedTab}_${it.folderKey}" }) { folder ->
                      val hasProgress = folder.items.any { (savedPositions[it.contentUri] ?: 0L) > 0L }
                      FolderListRow(
                        folder = folder,
                        isPinned = folder.folderKey in pinnedFolderKeys,
                        hasSavedProgress = hasProgress,
                        onClick = {
                          activeView = PlayerHubView.FolderDetail(folder.folderKey, folder.displayName, isAudioTab)
                        },
                        onPlayAll = {
                          folder.items.firstOrNull()?.let { first -> playDeviceMediaList(first, folder.items) }
                        },
                        onAddToPlaylist = {
                          pendingAddUrisToPlaylist = folder.items.map { it.contentUri }
                        },
                        onTogglePin = {
                          val nowPinned = prefsStore.toggleFolderPinned(folder.folderKey)
                          pinnedFolderKeys =
                            if (nowPinned) pinnedFolderKeys + folder.folderKey else pinnedFolderKeys - folder.folderKey
                        },
                        onRename = { pendingRenameFolder = folder },
                        onShowInfo = { pendingInfoFolder = folder },
                        onResetProgress = {
                          val uris = folder.items.map { it.contentUri }.toSet()
                          uris.forEach { prefsStore.clearPosition(it) }
                          savedPositions = savedPositions - uris
                          savedPositionUpdatedAt = savedPositionUpdatedAt - uris
                          Toast.makeText(
                            context,
                            context.getString(R.string.player_hub_folder_progress_reset_toast),
                            Toast.LENGTH_SHORT,
                          ).show()
                        },
                        onHide = {
                          prefsStore.setFolderHidden(folder.folderKey, true)
                          hiddenFolderKeys = hiddenFolderKeys + folder.folderKey
                          Toast.makeText(
                            context,
                            context.getString(R.string.player_hub_folder_hidden_toast),
                            Toast.LENGTH_SHORT,
                          ).show()
                        },
                        onDeleteFolder = { pendingDeleteFolder = folder },
                      )
                    }

                    if (folders.isEmpty()) {
                      item(key = "empty_folders") {
                        KawaiiEmptyState(message = stringResource(R.string.player_empty_library))
                      }
                    }
                  }
                }
              }

              PlayerHubTab.PLAYLISTS -> {
                PlaylistsHubTab(
                  userPlaylists = userPlaylists,
                  appDownloadedItems = appDownloadedItems,
                  recentExternals = recentExternals,
                  allMediaByUri = allMediaByUri,
                  onCreatePlaylist = { showCreatePlaylistDialog = true },
                  onOpenPlaylist = { title, playlistId, items ->
                    activeView = PlayerHubView.PlaylistDetail(title, playlistId, items)
                  },
                  onPlayPlaylist = { items ->
                    items.firstOrNull()?.let { first -> playDeviceMediaList(first, items) }
                  },
                  onRenamePlaylist = { pl -> pendingRenamePlaylist = pl },
                  onDeletePlaylist = { pl ->
                    val updated = DeviceMediaLibraryHelper.deletePlaylist(userPlaylists, pl.id)
                    userPlaylists = updated
                    prefsStore.savePlaylists(updated)
                  },
                )
              }
            }
            }
            }
          }

          is PlayerHubView.AllItems -> {
            val source = if (view.isAudio) allAudio else allVideos
            val filtered = SeriesGrouper.applyFilter(filterItemsByQuery(source, searchQuery), activeFilter, watchedUris)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedFilter = activeFilter,
              onFilterSelected = { activeFilter = it },
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }

          is PlayerHubView.SeriesDetail -> {
            val episodes = seriesGroups.firstOrNull { it.seriesKey == view.seriesKey }?.episodes.orEmpty()
            val filtered = SeriesGrouper.applyFilter(filterItemsByQuery(episodes, searchQuery), activeFilter, watchedUris)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedFilter = activeFilter,
              onFilterSelected = { activeFilter = it },
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }

          is PlayerHubView.RecentItems -> {
            val source = if (view.isAudio) recentAudio else recentVideos
            val filtered = SeriesGrouper.applyFilter(filterItemsByQuery(source, searchQuery), activeFilter, watchedUris)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedFilter = activeFilter,
              onFilterSelected = { activeFilter = it },
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }

          is PlayerHubView.FolderDetail -> {
            val source =
              (if (view.isAudio) allAudio else allVideos)
                .filter { it.folderKey == view.folderKey }
            val filtered = SeriesGrouper.applyFilter(filterItemsByQuery(source, searchQuery), activeFilter, watchedUris)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedFilter = activeFilter,
              onFilterSelected = { activeFilter = it },
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }

          is PlayerHubView.MusicGroupDetail -> {
            val groups =
              remember(allAudio, view.isAlbum) {
                if (view.isAlbum) MusicLibraryGrouper.groupByAlbum(allAudio) else MusicLibraryGrouper.groupByArtist(allAudio)
              }
            val source = groups.firstOrNull { it.key == view.key }?.tracks.orEmpty()
            val filtered = SeriesGrouper.applyFilter(filterItemsByQuery(source, searchQuery), activeFilter, watchedUris)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedFilter = activeFilter,
              onFilterSelected = { activeFilter = it },
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }

          is PlayerHubView.PlaylistDetail -> {
            val liveItems =
              if (view.playlistId != null) {
                val pl = userPlaylists.firstOrNull { it.id == view.playlistId }
                pl?.itemUris?.mapNotNull { allMediaByUri[it] }.orEmpty()
              } else {
                view.items
              }
            val filtered = filterItemsByQuery(liveItems, searchQuery)
            MediaItemsListView(
              items = filtered,
              savedPositions = savedPositions,
              watchedUris = watchedUris,
              selectedUris = selectedMediaUris,
              onToggleSelect = toggleSelection,
              onToggleWatched = toggleWatchedState,
              onPlay = { chosen -> playDeviceMediaList(chosen, filtered) },
              onPlayNext = { chosen -> enqueuePlayNext(chosen) },
              onAddToPlaylist = { chosen -> pendingAddUrisToPlaylist = listOf(chosen.contentUri) },
              onRemoveFromPlaylist =
                if (view.playlistId != null) {
                  { chosen ->
                    val updated = DeviceMediaLibraryHelper.removeItemFromPlaylist(userPlaylists, view.playlistId, chosen.contentUri)
                    userPlaylists = updated
                    prefsStore.savePlaylists(updated)
                  }
                } else {
                  null
                },
              onShare = { chosen -> onShareItem(chosen.toDownloadedItem()) },
              onOpenExternal = { chosen -> onOpenExternalItem(chosen.toDownloadedItem()) },
              onRename = { chosen -> pendingRenameMedia = chosen },
              onShowInfo = { chosen -> pendingInfoMedia = chosen },
              onResetProgress = { chosen -> resetMediaProgress(chosen) },
              onDelete = { chosen -> pendingDeleteMedia = chosen },
            )
          }
        }
      }

      // Persistent in-app mini-player above Hub bottom navigation
      val liveEngineState by UnifiedPlayerEngine.state.collectAsStateWithLifecycle()
      val liveArtwork by UnifiedPlayerEngine.artworkBitmap.collectAsStateWithLifecycle()
      InAppMiniPlayerBar(
        state = liveEngineState,
        artworkBitmap = liveArtwork,
        onExpand = {
          val liveItem = liveEngineState.currentItem ?: return@InAppMiniPlayerBar
          onPlayItem(liveItem, liveEngineState.playlist.ifEmpty { listOf(liveItem) })
        },
        onTogglePlayPause = { UnifiedPlayerEngine.togglePlayPause() },
        onClose = { UnifiedPlayerEngine.stopFromMiniPlayer() },
        containerColor = HubCardBg,
        contentColor = HubText,
        secondaryColor = HubMuted,
        accentColor = HubGreen,
      )

      // Bottom Navigation Bar (rounded kawaii surface matching top header)
      val bottomColors = MaterialTheme.colorScheme
      val isDarkBottom = bottomColors.surface.luminance() < 0.4f
      val bottomBarShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
      Surface(
        color = HubBarBg,
        shape = bottomBarShape,
        shadowElevation = if (isDarkBottom) 4.dp else 8.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(bottomBarShape)
            .border(
              width = 1.dp,
              brush =
                Brush.horizontalGradient(
                  listOf(
                    bottomColors.outlineVariant.copy(alpha = 0.22f),
                    bottomColors.primary.copy(alpha = 0.26f),
                    bottomColors.outlineVariant.copy(alpha = 0.22f),
                  ),
                ),
              shape = bottomBarShape,
            )
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HubBottomNavItem(
          icon = Icons.Default.Movie,
          label = stringResource(R.string.player_hub_tab_video),
          selected = highlightedHubTab == PlayerHubTab.VIDEO,
          onClick = {
            selectHubTab(PlayerHubTab.VIDEO)
            activeView = PlayerHubView.Root
          },
        )
        HubBottomNavItem(
          icon = Icons.Default.MusicNote,
          label = stringResource(R.string.player_hub_tab_music),
          selected = highlightedHubTab == PlayerHubTab.MUSIC,
          onClick = {
            selectHubTab(PlayerHubTab.MUSIC)
            activeView = PlayerHubView.Root
          },
        )
        HubBottomNavItem(
          icon = Icons.AutoMirrored.Filled.PlaylistPlay,
          label = stringResource(R.string.player_hub_tab_playlists),
          selected = highlightedHubTab == PlayerHubTab.PLAYLISTS,
          onClick = {
            selectHubTab(PlayerHubTab.PLAYLISTS)
            activeView = PlayerHubView.Root
          },
        )
      }
      }
    }

    if (showNetworkBrowserDialog) {
      NetworkMediaBrowserDialog(
        onPlayItem = { netItem -> onPlayItem(netItem, listOf(netItem)) },
        onDismiss = { showNetworkBrowserDialog = false },
      )
    }

    if (showShortcutPromptDialog) {
      AlertDialog(
        onDismissRequest = {
          prefsStore.markPlayerShortcutPrompted()
          showShortcutPromptDialog = false
        },
        containerColor = HubBarBg,
        titleContentColor = HubText,
        textContentColor = HubMuted,
        icon = {
          Box(
            modifier =
              Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(R.drawable.ic_player_shortcut_chibi_foreground),
              contentDescription = stringResource(R.string.player_shortcut_label),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        },
        title = { Text(stringResource(R.string.player_shortcut_prompt_title)) },
        text = { Text(stringResource(R.string.player_shortcut_prompt_body)) },
        confirmButton = {
          Button(
            onClick = {
              prefsStore.markPlayerShortcutPrompted()
              showShortcutPromptDialog = false
              val enabledAlias = PlayerShortcutHelper.setPlayerLauncherAliasEnabled(context, true)
              val msgRes =
                if (enabledAlias) {
                  R.string.player_launcher_icon_enabled_no_badge
                } else {
                  R.string.player_launcher_icon_failed
                }
              android.widget.Toast.makeText(
                context,
                context.getString(msgRes),
                android.widget.Toast.LENGTH_LONG,
              ).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = HubOnAccent),
          ) {
            Text(stringResource(R.string.player_shortcut_prompt_add))
          }
        },
        dismissButton = {
          TextButton(
            onClick = {
              prefsStore.markPlayerShortcutPrompted()
              showShortcutPromptDialog = false
            },
          ) {
            Text(stringResource(R.string.action_later), color = HubMuted)
          }
        },
      )
    }

    if (showCreatePlaylistDialog) {
      PlaylistNameInputDialog(
        title = stringResource(R.string.player_hub_new_playlist),
        initialName = "",
        onConfirm = { name ->
          val updated =
            DeviceMediaLibraryHelper.createPlaylist(
              existing = userPlaylists,
              name = name,
              id = UUID.randomUUID().toString(),
              nowMs = System.currentTimeMillis(),
            )
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          showCreatePlaylistDialog = false
        },
        onDismiss = { showCreatePlaylistDialog = false },
      )
    }

    pendingRenamePlaylist?.let { targetPl ->
      PlaylistNameInputDialog(
        title = stringResource(R.string.player_hub_rename),
        initialName = targetPl.name,
        onConfirm = { newName ->
          val updated = DeviceMediaLibraryHelper.renamePlaylist(userPlaylists, targetPl.id, newName)
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingRenamePlaylist = null
        },
        onDismiss = { pendingRenamePlaylist = null },
      )
    }

    pendingDeleteMedia?.let { target ->
      MediaFileDeleteConfirmDialog(
        item = target,
        onConfirm = {
          pendingDeleteMedia = null
          requestDeleteMedia(target)
        },
        onDismiss = { pendingDeleteMedia = null },
      )
    }

    pendingRenameMedia?.let { target ->
      MediaFileRenameDialog(
        item = target,
        onConfirm = { newName ->
          pendingRenameMedia = null
          requestRenameMedia(target, newName)
        },
        onDismiss = { pendingRenameMedia = null },
      )
    }

    pendingInfoMedia?.let { target ->
      MediaFileInfoDialog(
        item = target,
        onDismiss = { pendingInfoMedia = null },
      )
    }

    if (showBulkDeleteConfirm) {
      val targets = selectedMediaUris.mapNotNull { allMediaByUri[it] }
      AlertDialog(
        onDismissRequest = { showBulkDeleteConfirm = false },
        containerColor = HubBarBg,
        titleContentColor = HubText,
        textContentColor = HubMuted,
        title = { Text(stringResource(R.string.player_hub_bulk_delete_title, targets.size)) },
        confirmButton = {
          TextButton(
            onClick = {
              showBulkDeleteConfirm = false
              selectedMediaUris = emptySet()
              scope.launch {
                var deletedCount = 0
                targets.forEach { target ->
                  if (DeviceMediaFileActions.deleteMediaFile(context, target) is MediaFileOpResult.Success) {
                    onMediaDeletedSuccess(target)
                    deletedCount++
                  }
                }
                if (deletedCount > 0) {
                  Toast.makeText(
                    context,
                    context.getString(R.string.player_hub_bulk_deleted_toast, deletedCount),
                    Toast.LENGTH_SHORT,
                  ).show()
                }
              }
            },
          ) {
            Text(stringResource(R.string.action_delete_file), color = HubDanger)
          }
        },
        dismissButton = {
          TextButton(onClick = { showBulkDeleteConfirm = false }) {
            Text(stringResource(R.string.action_cancel))
          }
        },
      )
    }

    if (showBgAudioConfirmDialog) {
      val disabling = backgroundVideoAudioEnabled
      AlertDialog(
        onDismissRequest = { showBgAudioConfirmDialog = false },
        title = {
          Text(
            stringResource(
              if (disabling) {
                R.string.player_bg_confirm_disable_title
              } else {
                R.string.player_bg_confirm_enable_title
              },
            ),
          )
        },
        text = {
          Text(
            stringResource(
              if (disabling) {
                R.string.player_bg_confirm_disable_message
              } else {
                R.string.player_bg_confirm_enable_message
              },
            ),
          )
        },
        confirmButton = {
          TextButton(
            onClick = {
              val next = !backgroundVideoAudioEnabled
              backgroundVideoAudioEnabled = next
              UnifiedPlayerEngine.setBackgroundVideoAudioEnabled(next)
              showBgAudioConfirmDialog = false
              Toast.makeText(
                context,
                context.getString(
                  if (next) R.string.player_background_audio_on else R.string.player_background_audio_off,
                ),
                Toast.LENGTH_SHORT,
              ).show()
            },
          ) {
            Text(
              stringResource(
                if (disabling) {
                  R.string.player_bg_confirm_disable_action
                } else {
                  R.string.player_bg_confirm_enable_action
                },
              ),
            )
          }
        },
        dismissButton = {
          TextButton(onClick = { showBgAudioConfirmDialog = false }) {
            Text(stringResource(R.string.action_cancel))
          }
        },
      )
    }

    pendingRenameFolder?.let { target ->
      val origName = originalFolderNames[target.folderKey] ?: target.displayName
      FolderRenameDialog(
        originalName = origName,
        currentDisplayName = target.displayName,
        hasCustomAlias = folderAliases.containsKey(target.folderKey),
        onConfirm = { newAlias ->
          val clean = if (newAlias == origName) null else newAlias
          prefsStore.saveFolderAlias(target.folderKey, clean)
          folderAliases =
            if (clean == null) folderAliases - target.folderKey else folderAliases + (target.folderKey to clean)
          pendingRenameFolder = null
        },
        onReset = {
          prefsStore.saveFolderAlias(target.folderKey, null)
          folderAliases = folderAliases - target.folderKey
          pendingRenameFolder = null
        },
        onDismiss = { pendingRenameFolder = null },
      )
    }

    pendingInfoFolder?.let { target ->
      val origName = originalFolderNames[target.folderKey] ?: target.displayName
      FolderInfoDialog(
        folder = target,
        originalName = origName,
        onDismiss = { pendingInfoFolder = null },
      )
    }

    pendingDeleteFolder?.let { target ->
      FolderDeleteConfirmDialog(
        folder = target,
        onConfirm = {
          pendingDeleteFolder = null
          scope.launch {
            var deletedCount = 0
            target.items.forEach { item ->
              if (DeviceMediaFileActions.deleteMediaFile(context, item) is MediaFileOpResult.Success) {
                onMediaDeletedSuccess(item)
                deletedCount++
              }
            }
            if (deletedCount > 0) {
              Toast.makeText(
                context,
                context.getString(R.string.player_hub_bulk_deleted_toast, deletedCount),
                Toast.LENGTH_SHORT,
              ).show()
            }
          }
        },
        onDismiss = { pendingDeleteFolder = null },
      )
    }

    if (showHiddenFoldersDialog) {
      val entries =
        hiddenFolderKeys.sorted().map { key ->
          val display = folderAliases[key] ?: originalFolderNames[key] ?: key
          key to display
        }
      HiddenFoldersDialog(
        hiddenFolders = entries,
        onUnhide = { key ->
          prefsStore.setFolderHidden(key, false)
          hiddenFolderKeys = hiddenFolderKeys - key
        },
        onUnhideAll = {
          prefsStore.unhideAllFolders()
          hiddenFolderKeys = emptySet()
          showHiddenFoldersDialog = false
        },
        onDismiss = { showHiddenFoldersDialog = false },
      )
    }

    pendingAddUrisToPlaylist?.let { urisToAdd ->
      AddToPlaylistDialog(
        playlists = userPlaylists,
        onSelectPlaylist = { pl ->
          val updated = DeviceMediaLibraryHelper.addItemsToPlaylist(userPlaylists, pl.id, urisToAdd)
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingAddUrisToPlaylist = null
        },
        onCreateNewAndAdd = { name ->
          val updated =
            DeviceMediaLibraryHelper.createPlaylist(
              existing = userPlaylists,
              name = name,
              initialUris = urisToAdd,
              id = UUID.randomUUID().toString(),
              nowMs = System.currentTimeMillis(),
            )
          userPlaylists = updated
          prefsStore.savePlaylists(updated)
          pendingAddUrisToPlaylist = null
        },
        onDismiss = { pendingAddUrisToPlaylist = null },
      )
    }
  }
}

private const val HUB_VIEW_SEP = "\u001F"

private val PlayerHubViewSaver: Saver<PlayerHubView, String> =
  Saver(
    save = { view ->
      when (view) {
        PlayerHubView.Root -> "ROOT"
        is PlayerHubView.AllItems -> "ALL${HUB_VIEW_SEP}${view.isAudio}"
        is PlayerHubView.RecentItems -> "RECENT${HUB_VIEW_SEP}${view.isAudio}"
        is PlayerHubView.FolderDetail ->
          listOf(
            "FOLDER",
            view.folderKey.replace(HUB_VIEW_SEP, " "),
            view.folderName.replace(HUB_VIEW_SEP, " "),
            view.isAudio.toString(),
          ).joinToString(HUB_VIEW_SEP)
        is PlayerHubView.SeriesDetail ->
          listOf(
            "SERIES",
            view.seriesKey.replace(HUB_VIEW_SEP, " "),
            view.displayTitle.replace(HUB_VIEW_SEP, " "),
          ).joinToString(HUB_VIEW_SEP)
        is PlayerHubView.MusicGroupDetail ->
          listOf(
            "MUSIC_GROUP",
            view.title.replace(HUB_VIEW_SEP, " "),
            view.isAlbum.toString(),
            view.key.replace(HUB_VIEW_SEP, " "),
          ).joinToString(HUB_VIEW_SEP)
        is PlayerHubView.PlaylistDetail -> "ROOT"
      }
    },
    restore = { raw ->
      val parts = raw.split(HUB_VIEW_SEP)
      when (parts.firstOrNull()) {
        "ALL" -> PlayerHubView.AllItems(isAudio = parts.getOrNull(1)?.toBooleanStrictOrNull() ?: false)
        "RECENT" -> PlayerHubView.RecentItems(isAudio = parts.getOrNull(1)?.toBooleanStrictOrNull() ?: false)
        "FOLDER" -> {
          val key = parts.getOrNull(1)
          val name = parts.getOrNull(2)
          val isAudio = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false
          if (key != null && name != null) PlayerHubView.FolderDetail(key, name, isAudio) else PlayerHubView.Root
        }
        "SERIES" -> {
          val key = parts.getOrNull(1)
          val title = parts.getOrNull(2)
          if (key != null && title != null) PlayerHubView.SeriesDetail(key, title) else PlayerHubView.Root
        }
        "MUSIC_GROUP" -> {
          val title = parts.getOrNull(1)
          val isAlbum = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: false
          val key = parts.getOrNull(3)
          if (title != null && key != null) PlayerHubView.MusicGroupDetail(title, isAlbum, key) else PlayerHubView.Root
        }
        else -> PlayerHubView.Root
      }
    },
  )

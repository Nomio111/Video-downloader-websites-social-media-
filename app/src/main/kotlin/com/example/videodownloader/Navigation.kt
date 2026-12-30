package com.example.videodownloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import com.example.videodownloader.ui.common.smoothPagerPageTransition
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.videodownloader.data.AndroidVideoMetadataExtractor
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.HttpMediaProbeClient
import com.example.videodownloader.ui.books.BookReaderFormat
import com.example.videodownloader.ui.books.BookReaderShortcutHelper
import com.example.videodownloader.ui.books.BooksScreen
import com.example.videodownloader.ui.books.BooksViewModel
import com.example.videodownloader.ui.browser.BrowserScreen
import com.example.videodownloader.ui.browser.BrowserViewModel
import com.example.videodownloader.ui.browser.rememberBrowserWebViewHolder
import com.example.videodownloader.ui.cinema.CinemaScreen
import com.example.videodownloader.ui.cinema.CinemaViewModel
import com.example.videodownloader.ui.main.DuplicateDownloadDialogHost
import com.example.videodownloader.ui.main.GlobalEngineSettingsSheetHost
import com.example.videodownloader.ui.main.MainScreen
import com.example.videodownloader.ui.main.MainScreenViewModel
import com.example.videodownloader.ui.main.MainUiState
import com.example.videodownloader.ui.main.openMediaItem
import com.example.videodownloader.ui.main.shareMediaItem
import com.example.videodownloader.ui.music.MusicScreen
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.ui.player.InAppImageViewerHelper
import com.example.videodownloader.ui.player.InAppMediaPlayerDialog
import com.example.videodownloader.ui.player.InAppMiniPlayerBar
import com.example.videodownloader.ui.player.IncomingExternalMedia
import com.example.videodownloader.ui.player.PlayerFormatHelper
import com.example.videodownloader.ui.player.PlayerShortcutHelper
import com.example.videodownloader.ui.player.StreamPlaybackBridge
import com.example.videodownloader.ui.player.StreamPlaybackHelper
import com.example.videodownloader.ui.player.StreamPlaybackRequest
import com.example.videodownloader.ui.player.UnifiedPlayerEngine
import com.example.videodownloader.ui.music.MusicViewModel
import kotlinx.coroutines.launch

private enum class AppTab(@param:StringRes val labelRes: Int) {
  DOWNLOADER(R.string.tab_downloader),
  MUSIC(R.string.tab_music),
  MOVIES(R.string.tab_movies),
  BOOKS(R.string.tab_books),
  BROWSER(R.string.tab_browser),
}

private sealed interface PendingDownloadAction {
  data object StartMain : PendingDownloadAction
  data object AcceptClipboard : PendingDownloadAction
  data object DownloadPlaylistSelection : PendingDownloadAction
  data class EnqueueCustom(val options: DownloadRequestOptions) : PendingDownloadAction
  data class EnqueueCustomList(val optionsList: List<DownloadRequestOptions>) : PendingDownloadAction
}

@Composable
fun MainNavigation(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
  externalMedia: IncomingExternalMedia? = null,
  onExternalMediaConsumed: () -> Unit = {},
  standalonePlayerMode: Boolean = false,
  pendingOpenPlayerHub: Boolean = false,
  onPlayerShortcutConsumed: () -> Unit = {},
  pendingCloseStandalonePlayer: Boolean = false,
  onCloseStandalonePlayerConsumed: () -> Unit = {},
  onExitStandalonePlayer: () -> Unit = {},
  onSwitchFromStandaloneToDownloader: () -> Unit = {},
) {
  val backStack = rememberNavBackStack(Main)

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider =
      entryProvider {
        entry<Main> {
          VideoDownloaderShell(
            sharedText = sharedText,
            onSharedTextConsumed = onSharedTextConsumed,
            externalMedia = externalMedia,
            onExternalMediaConsumed = onExternalMediaConsumed,
            standalonePlayerMode = standalonePlayerMode,
            pendingOpenPlayerHub = pendingOpenPlayerHub,
            onPlayerShortcutConsumed = onPlayerShortcutConsumed,
            pendingCloseStandalonePlayer = pendingCloseStandalonePlayer,
            onCloseStandalonePlayerConsumed = onCloseStandalonePlayerConsumed,
            onExitStandalonePlayer = onExitStandalonePlayer,
            onSwitchFromStandaloneToDownloader = onSwitchFromStandaloneToDownloader,
          )
        }
      },
  )
}

@Composable
private fun VideoDownloaderShell(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
  externalMedia: IncomingExternalMedia? = null,
  onExternalMediaConsumed: () -> Unit = {},
  standalonePlayerMode: Boolean = false,
  pendingOpenPlayerHub: Boolean = false,
  onPlayerShortcutConsumed: () -> Unit = {},
  pendingCloseStandalonePlayer: Boolean = false,
  onCloseStandalonePlayerConsumed: () -> Unit = {},
  onExitStandalonePlayer: () -> Unit = {},
  onSwitchFromStandaloneToDownloader: () -> Unit = {},
) {
  val context by rememberUpdatedState(LocalContext.current)
  val app = context.applicationContext as VideoDownloaderApp
  val mainViewModel: MainScreenViewModel = viewModel {
    MainScreenViewModel(
      repository = app.repository,
      queueManager = app.queueManager,
      settings = app.preferences,
      initialEngineState = app.initState,
      appUpdateRepository = app.appUpdateRepository,
      currentAppVersion = app.currentVersionName,
    )
  }
  val browserViewModel: BrowserViewModel = viewModel {
    BrowserViewModel(
      mediaProbeClient =
        HttpMediaProbeClient(
          cookieProvider = { url ->
            runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
          },
          metadataExtractor = AndroidVideoMetadataExtractor::extract,
        ),
      settingsStore = app.preferences,
    )
  }
  val musicViewModel: MusicViewModel = viewModel {
    MusicViewModel(
      repository = app.repository,
      settings = app.preferences,
      initialEngineState = app.initState,
    )
  }
  val cinemaViewModel: CinemaViewModel = viewModel {
    CinemaViewModel(
      repository = app.repository,
      settings = app.preferences,
      initialEngineState = app.initState,
    )
  }
  val booksViewModel: BooksViewModel = viewModel {
    BooksViewModel(
      repository = app.repository,
      settings = app.preferences,
    )
  }
  val webViewHolder = rememberBrowserWebViewHolder()
  val snackbarHostState = remember { SnackbarHostState() }
  val tabSnackbarStubState = remember { SnackbarHostState() }
  val saveableStateHolder = rememberSaveableStateHolder()
  val scope = rememberCoroutineScope()

  val appTabs = AppTab.entries
  var selectedTab by rememberSaveable { mutableStateOf(AppTab.DOWNLOADER) }
  val pagerState = rememberPagerState(initialPage = selectedTab.ordinal, pageCount = { appTabs.size })
  val isPagerDragged by pagerState.interactionSource.collectIsDraggedAsState()
  var pendingTapTab by remember { mutableStateOf<AppTab?>(null) }
  val tabJumpAlpha = remember { Animatable(1f) }

  LaunchedEffect(isPagerDragged) {
    if (isPagerDragged) pendingTapTab = null
  }

  // Sync pager when selectedTab changes via bottom bar, BackHandler, deep links, or browser handoff.
  LaunchedEffect(selectedTab) {
    val targetPage = selectedTab.ordinal
    if (pagerState.currentPage != targetPage && !isPagerDragged) {
      pendingTapTab = selectedTab
      try {
        val distance = kotlin.math.abs(pagerState.currentPage - targetPage)
        if (distance == 1) {
          pagerState.animateScrollToPage(
            page = targetPage,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
          )
        } else {
          // Cross-fade jump skips flashing through intermediate tabs while staying smooth.
          tabJumpAlpha.animateTo(0.20f, tween(durationMillis = 85, easing = FastOutLinearInEasing))
          pagerState.scrollToPage(targetPage)
          tabJumpAlpha.animateTo(1f, tween(durationMillis = 195, easing = FastOutSlowInEasing))
        }
      } finally {
        if (tabJumpAlpha.value < 1f) {
          tabJumpAlpha.snapTo(1f)
        }
        if (pendingTapTab == selectedTab) {
          pendingTapTab = null
        }
      }
    }
  }

  // Sync selectedTab immediately as swipe crosses midpoint (zero wait for settledPage spring).
  LaunchedEffect(pagerState.currentPage) {
    val pageTab = appTabs.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
    if (pendingTapTab == null && pageTab != selectedTab) {
      selectedTab = pageTab
    }
  }

  val appHaptic = LocalHapticFeedback.current
  val highlightedTab = pendingTapTab ?: appTabs.getOrNull(pagerState.currentPage) ?: selectedTab
  val selectAppTab: (AppTab) -> Unit = { target ->
    if (selectedTab != target) {
      appHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      pendingTapTab = target
      selectedTab = target
    }
  }
  var pendingAction by remember { mutableStateOf<PendingDownloadAction?>(null) }
  var showGlobalSettingsSheet by remember { mutableStateOf(false) }

  BackHandler(enabled = selectedTab != AppTab.DOWNLOADER && selectedTab != AppTab.BROWSER) {
    selectedTab = AppTab.DOWNLOADER
  }

  val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
  val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(sharedText) {
    if (!sharedText.isNullOrBlank()) {
      selectedTab = AppTab.DOWNLOADER
    }
  }

  LaunchedEffect(externalMedia) {
    if (externalMedia != null) {
      selectedTab = AppTab.DOWNLOADER
    }
  }

  LaunchedEffect(pendingOpenPlayerHub) {
    if (pendingOpenPlayerHub) {
      selectedTab = AppTab.DOWNLOADER
    }
  }

  var pendingInAppOpenItem by remember { mutableStateOf<DownloadedItem?>(null) }
  var activeStreamRequest by remember { mutableStateOf<StreamPlaybackRequest?>(null) }
  var expandedMiniPlayerRequest by remember { mutableStateOf<Pair<DownloadedItem, List<DownloadedItem>>?>(null) }

  // Restore the browser stream player dialog if MainActivity was recreated while a stream kept playing.
  val liveEngineState by UnifiedPlayerEngine.state.collectAsStateWithLifecycle()
  val liveEngineArtwork by UnifiedPlayerEngine.artworkBitmap.collectAsStateWithLifecycle()
  LaunchedEffect(liveEngineState.currentItem?.id, liveEngineState.isMinimizedToMiniPlayer, standalonePlayerMode) {
    val liveItem = liveEngineState.currentItem ?: return@LaunchedEffect
    if (
      !standalonePlayerMode &&
        !liveEngineState.isMinimizedToMiniPlayer &&
        activeStreamRequest == null &&
        StreamPlaybackHelper.isStreamItemId(liveItem.id)
    ) {
      activeStreamRequest =
        StreamPlaybackBridge.get(liveItem.id)
          ?: StreamPlaybackRequest(item = liveItem)
    }
  }

  LaunchedEffect(mainViewModel) {
    mainViewModel.completedEvents.collect { item ->
      val result =
        snackbarHostState.showSnackbar(
          message = context.getString(R.string.snackbar_download_complete, item.fileName),
          actionLabel = context.getString(R.string.action_open),
          withDismissAction = true,
          duration = SnackbarDuration.Long,
        )
      if (result == SnackbarResult.ActionPerformed) {
        if (
          PlayerFormatHelper.supportsInAppPlayback(item.mimeType) ||
            InAppImageViewerHelper.supportsInAppImageView(item.mimeType, item.fileName) ||
            BookReaderFormat.isReadableItem(item)
        ) {
          pendingInAppOpenItem = item
          selectedTab = AppTab.DOWNLOADER
        } else {
          openMediaItem(context, item)
        }
      }
    }
  }

  fun performAction(action: PendingDownloadAction) {
    when (action) {
      PendingDownloadAction.StartMain -> mainViewModel.startDownload()
      PendingDownloadAction.AcceptClipboard ->
        mainViewModel.acceptClipboardSuggestion(startImmediately = true)
      PendingDownloadAction.DownloadPlaylistSelection ->
        mainViewModel.downloadSelectedPlaylistEntries()
      is PendingDownloadAction.EnqueueCustom -> {
        val wasPaused = mainState.isPaused
        val queued = mainViewModel.enqueueCustomDownload(action.options)
        scope.launch {
          if (!queued) {
            snackbarHostState.showSnackbar(
              message =
                mainViewModel.uiState.value.errorMessage
                  ?: context.getString(R.string.snackbar_engine_starting),
              duration = SnackbarDuration.Short,
            )
            return@launch
          }
          val result =
            snackbarHostState.showSnackbar(
              message =
                context.getString(
                  if (wasPaused) R.string.snackbar_added_queue_paused
                  else R.string.snackbar_added_queue,
                ),
              actionLabel = context.getString(R.string.action_view),
              withDismissAction = true,
              duration = SnackbarDuration.Short,
            )
          if (result == SnackbarResult.ActionPerformed) {
            selectedTab = AppTab.DOWNLOADER
          }
        }
      }
      is PendingDownloadAction.EnqueueCustomList -> {
        val wasPaused = mainState.isPaused
        val queued = mainViewModel.enqueueCustomDownloads(action.optionsList)
        scope.launch {
          if (!queued) {
            snackbarHostState.showSnackbar(
              message =
                mainViewModel.uiState.value.errorMessage
                  ?: context.getString(R.string.snackbar_engine_starting),
              duration = SnackbarDuration.Short,
            )
            return@launch
          }
          val result =
            snackbarHostState.showSnackbar(
              message =
                if (wasPaused) {
                  if (action.optionsList.size == 1) {
                    context.getString(R.string.snackbar_added_queue_paused)
                  } else {
                    context.getString(R.string.snackbar_added_items_paused, action.optionsList.size)
                  }
                } else {
                  if (action.optionsList.size == 1) {
                    context.getString(R.string.snackbar_added_queue)
                  } else {
                    context.getString(R.string.snackbar_queued_items, action.optionsList.size)
                  }
                },
              actionLabel = context.getString(R.string.action_view),
              withDismissAction = true,
              duration = SnackbarDuration.Short,
            )
          if (result == SnackbarResult.ActionPerformed) {
            selectedTab = AppTab.DOWNLOADER
          }
        }
      }
    }
  }

  val storagePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      val action = pendingAction
      pendingAction = null
      if (granted && action != null) {
        performAction(action)
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      app.preferences.setPromptedNotificationPermission(true)
      val action = pendingAction
      pendingAction = null
      if (action != null) {
        performAction(action)
      }
    }

  fun launchWithPermissions(action: PendingDownloadAction) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        pendingAction = action
        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val notifGranted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!notifGranted && !app.preferences.hasPromptedNotificationPermission()) {
        app.preferences.setPromptedNotificationPermission(true)
        pendingAction = action
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    performAction(action)
  }

  val bottomBar: @Composable () -> Unit = {
    val activeQueueCount =
      (if (mainState.isDownloading || mainState.isPaused) 1 else 0) + mainState.queuedTasks.size
    val detectedCount = browserState.detectedMedia.size
    val downloaderLabel = stringResource(AppTab.DOWNLOADER.labelRes)
    val musicLabel = stringResource(AppTab.MUSIC.labelRes)
    val moviesLabel = stringResource(AppTab.MOVIES.labelRes)
    val booksLabel = stringResource(AppTab.BOOKS.labelRes)
    val browserLabel = stringResource(AppTab.BROWSER.labelRes)

    val navItemColors =
      NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )

    androidx.compose.foundation.layout.Column {
      InAppMiniPlayerBar(
        state = liveEngineState,
        artworkBitmap = liveEngineArtwork,
        onExpand = {
          val liveItem = liveEngineState.currentItem ?: return@InAppMiniPlayerBar
          if (StreamPlaybackHelper.isStreamItemId(liveItem.id)) {
            activeStreamRequest =
              StreamPlaybackBridge.get(liveItem.id)
                ?: StreamPlaybackRequest(item = liveItem)
          } else {
            expandedMiniPlayerRequest = liveItem to liveEngineState.playlist.ifEmpty { listOf(liveItem) }
          }
        },
        onTogglePlayPause = { UnifiedPlayerEngine.togglePlayPause() },
        onClose = { UnifiedPlayerEngine.stopFromMiniPlayer() },
      )
      val navColors = MaterialTheme.colorScheme
      val isDarkNav = navColors.surface.luminance() < 0.4f
      val bottomBarShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
      Surface(
        color = navColors.surfaceContainer,
        shape = bottomBarShape,
        shadowElevation = if (isDarkNav) 4.dp else 8.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(bottomBarShape)
            .border(
              width = 1.dp,
              brush =
                Brush.horizontalGradient(
                  listOf(
                    navColors.outlineVariant.copy(alpha = 0.22f),
                    navColors.primary.copy(alpha = 0.26f),
                    navColors.outlineVariant.copy(alpha = 0.22f),
                  ),
                ),
              shape = bottomBarShape,
            ),
      ) {
      NavigationBar(
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
      ) {
      NavigationBarItem(
        selected = highlightedTab == AppTab.DOWNLOADER,
        onClick = { selectAppTab(AppTab.DOWNLOADER) },
        colors = navItemColors,
        icon = {
          AnimatedNavTabIcon(selected = highlightedTab == AppTab.DOWNLOADER) {
            BadgedBox(
              badge = {
                if (activeQueueCount > 0) {
                  Badge { Text(activeQueueCount.toString()) }
                }
              },
            ) {
              Icon(Icons.Default.Download, contentDescription = downloaderLabel)
            }
          }
        },
        label = { Text(downloaderLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = highlightedTab == AppTab.MUSIC,
        onClick = { selectAppTab(AppTab.MUSIC) },
        colors = navItemColors,
        icon = {
          AnimatedNavTabIcon(selected = highlightedTab == AppTab.MUSIC) {
            Icon(Icons.Default.MusicNote, contentDescription = musicLabel)
          }
        },
        label = { Text(musicLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = highlightedTab == AppTab.MOVIES,
        onClick = { selectAppTab(AppTab.MOVIES) },
        colors = navItemColors,
        icon = {
          AnimatedNavTabIcon(selected = highlightedTab == AppTab.MOVIES) {
            Icon(Icons.Default.Movie, contentDescription = moviesLabel)
          }
        },
        label = { Text(moviesLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = highlightedTab == AppTab.BOOKS,
        onClick = { selectAppTab(AppTab.BOOKS) },
        colors = navItemColors,
        icon = {
          AnimatedNavTabIcon(selected = highlightedTab == AppTab.BOOKS) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = booksLabel)
          }
        },
        label = { Text(booksLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = highlightedTab == AppTab.BROWSER,
        onClick = { selectAppTab(AppTab.BROWSER) },
        colors = navItemColors,
        icon = {
          AnimatedNavTabIcon(selected = highlightedTab == AppTab.BROWSER) {
            BadgedBox(
              badge = {
                if (detectedCount > 0) {
                  Badge { Text(detectedCount.toString()) }
                }
              },
            ) {
              Icon(Icons.Default.Language, contentDescription = browserLabel)
            }
          }
        },
        label = { Text(browserLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
    }
    }
    }
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = if (standalonePlayerMode) ({}) else bottomBar,
  ) { outerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(outerPadding)
          .consumeWindowInsets(outerPadding),
    ) {
      // Disable swipe inside standalone player mode and on active Browser web pages (so WebView scroll/zoom never conflicts).
      // On the Browser start page and all other tabs, swipe switches tabs cleanly while inner lists keep scroll priority.
      val isBrowserWebPageActive =
        appTabs.getOrNull(pagerState.currentPage) == AppTab.BROWSER && !browserState.isOnStartPage
      HorizontalPager(
        state = pagerState,
        userScrollEnabled = !standalonePlayerMode && !isBrowserWebPageActive,
        beyondViewportPageCount = 1,
        modifier =
          Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = tabJumpAlpha.value },
      ) { page ->
        val tab = appTabs[page]
        saveableStateHolder.SaveableStateProvider(tab) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .smoothPagerPageTransition(pagerState = pagerState, page = page),
          ) {
          when (tab) {
          AppTab.DOWNLOADER -> {
            MainScreen(
              sharedText = sharedText,
              onSharedTextConsumed = onSharedTextConsumed,
              externalMedia = externalMedia,
              onExternalMediaConsumed = onExternalMediaConsumed,
              pendingOpenItem = pendingInAppOpenItem,
              onPendingOpenItemConsumed = { pendingInAppOpenItem = null },
              standalonePlayerMode = standalonePlayerMode,
              pendingOpenPlayerHub = pendingOpenPlayerHub,
              onPlayerShortcutConsumed = onPlayerShortcutConsumed,
              pendingCloseStandalonePlayer = pendingCloseStandalonePlayer,
              onCloseStandalonePlayerConsumed = onCloseStandalonePlayerConsumed,
              onExitStandalonePlayer = onExitStandalonePlayer,
              onSwitchFromStandaloneToDownloader = onSwitchFromStandaloneToDownloader,
              providedViewModel = mainViewModel,
              snackbarHostState = snackbarHostState,
              useExternalPermissionHandler = true,
              onRequestDownloadWithPermissions = { fromClipboard ->
                launchWithPermissions(
                  if (fromClipboard) {
                    PendingDownloadAction.AcceptClipboard
                  } else {
                    PendingDownloadAction.StartMain
                  },
                )
              },
              onRequestPlaylistDownloadWithPermissions = {
                launchWithPermissions(PendingDownloadAction.DownloadPlaylistSelection)
              },
              onOpenUrlInBrowser = { targetUrl ->
                browserViewModel.openUrl(targetUrl)
                selectedTab = AppTab.BROWSER
              },
              onOpenBrowserTab = { selectAppTab(AppTab.BROWSER) },
              onOpenMoviesTab = { selectAppTab(AppTab.MOVIES) },
              onOpenBooksTab = { selectAppTab(AppTab.BOOKS) },
              bottomBar = {},
              showSnackbarHost = false,
            )
          }

          AppTab.MUSIC -> {
            val queueSummary = mainState.queueSummaryFor(DownloadOrigin.MUSIC)
            MusicScreen(
              viewModel = musicViewModel,
              snackbarHostState = tabSnackbarStubState,
              bottomBar = {},
              onEnqueueDownload = { options ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustom(options))
              },
              onEnqueueDownloadAll = { optionsList ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustomList(optionsList))
              },
              isQueueDownloading = queueSummary.isDownloading,
              isQueuePaused = queueSummary.isPaused,
              activeTrackLabel = queueSummary.activeTrackLabel,
              queueProgressPercent = queueSummary.progressPercent,
              queueStatusMessage = queueSummary.statusMessage,
              queueErrorMessage = queueSummary.errorMessage,
              onOpenDownloaderTab = { selectedTab = AppTab.DOWNLOADER },
              onOpenSettings = { showGlobalSettingsSheet = true },
            )
          }

          AppTab.MOVIES -> {
            val queueSummary = mainState.queueSummaryFor(DownloadOrigin.MOVIES)
            CinemaScreen(
              viewModel = cinemaViewModel,
              snackbarHostState = tabSnackbarStubState,
              bottomBar = {},
              onEnqueueDownload = { options ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustom(options))
              },
              onEnqueueDownloadAll = { optionsList ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustomList(optionsList))
              },
              onOpenInBrowser = { targetUrl ->
                browserViewModel.openUrl(targetUrl)
                selectedTab = AppTab.BROWSER
              },
              isQueueDownloading = queueSummary.isDownloading,
              isQueuePaused = queueSummary.isPaused,
              activeTrackLabel = queueSummary.activeTrackLabel,
              queueProgressPercent = queueSummary.progressPercent,
              queueStatusMessage = queueSummary.statusMessage,
              queueErrorMessage = queueSummary.errorMessage,
              onOpenDownloaderTab = { selectedTab = AppTab.DOWNLOADER },
              onOpenSettings = { showGlobalSettingsSheet = true },
              onOpenVideoPlayer = {
                context.startActivity(PlayerShortcutHelper.createOpenPlayerIntent(context))
              },
            )
          }

          AppTab.BOOKS -> {
            val queueSummary = mainState.queueSummaryFor(DownloadOrigin.BOOKS)
            BooksScreen(
              viewModel = booksViewModel,
              snackbarHostState = tabSnackbarStubState,
              bottomBar = {},
              onEnqueueDownload = { options ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustom(options))
              },
              onEnqueueDownloadAll = { optionsList ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustomList(optionsList))
              },
              onOpenInBrowser = { targetUrl ->
                browserViewModel.openUrl(targetUrl)
                selectedTab = AppTab.BROWSER
              },
              isQueueDownloading = queueSummary.isDownloading,
              isQueuePaused = queueSummary.isPaused,
              activeTrackLabel = queueSummary.activeTrackLabel,
              queueProgressPercent = queueSummary.progressPercent,
              queueStatusMessage = queueSummary.statusMessage,
              queueErrorMessage = queueSummary.errorMessage,
              onOpenDownloaderTab = { selectedTab = AppTab.DOWNLOADER },
              onOpenSettings = { showGlobalSettingsSheet = true },
              onOpenBookReader = {
                context.startActivity(BookReaderShortcutHelper.createOpenReaderIntent(context, fromApp = true))
              },
            )
          }

          AppTab.BROWSER -> {
            BrowserScreen(
              viewModel = browserViewModel,
              webViewHolder = webViewHolder,
              isTabVisible = (tab == selectedTab),
              selectedQuality = mainState.selectedQuality,
              selectedAudioFormat = mainState.selectedAudioFormat,
              selectedAudioBitrate = mainState.selectedAudioBitrate,
              includeSubtitles = mainState.includeSubtitles,
              selectedAudioLanguage = mainState.selectedAudioLanguage,
              selectedSubtitleLanguage = mainState.selectedSubtitleLanguage,
              removeSponsors = mainState.removeSponsors,
              embedAudioMetadata = mainState.embedAudioMetadata,
              embedLyrics = mainState.embedLyrics,
              userAgentProfile = mainState.browserUserAgentProfile,
              customUserAgent = mainState.browserCustomUserAgent,
              onQualitySelected = mainViewModel::onQualitySelected,
              onAudioFormatSelected = mainViewModel::onAudioFormatSelected,
              onEnqueueDownload = { options ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustom(options))
              },
              onEnqueueDownloadAll = { optionsList ->
                launchWithPermissions(PendingDownloadAction.EnqueueCustomList(optionsList))
              },
              onShowMessage = { msg ->
                scope.launch {
                  snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
              },
              onExitBrowserToDownloads = { selectedTab = AppTab.DOWNLOADER },
              onOpenSettings = { showGlobalSettingsSheet = true },
              onPlayStream = { request -> activeStreamRequest = request },
              onSaveForLater = { url, title -> mainViewModel.addWatchLaterUrl(url, title) },
              onSendEpisodeUrlsToBatch = { rawUrls ->
                mainViewModel.openBatchDialogWithUrls(rawUrls)
                selectedTab = AppTab.DOWNLOADER
              },
              archivedUrls = remember(mainState.downloadedItems.size) { app.preferences.getDownloadedUrlArchive() },
              modifier =
                Modifier
                  .fillMaxSize()
                  .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                      WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                  ),
            )
          }
          }
          }
        }
      }
    }
  }

  GlobalEngineSettingsSheetHost(
    visible = showGlobalSettingsSheet,
    onDismiss = { showGlobalSettingsSheet = false },
    viewModel = mainViewModel,
    onOpenUrlInBrowser = { targetUrl ->
      browserViewModel.openUrl(targetUrl)
      selectedTab = AppTab.BROWSER
    },
    onOpenAppUpdate = {
      mainViewModel.openAppUpdateDialog()
      selectedTab = AppTab.DOWNLOADER
    },
  )

  DuplicateDownloadDialogHost(viewModel = mainViewModel)

  activeStreamRequest?.let { streamReq ->
    InAppMediaPlayerDialog(
      item = streamReq.item,
      playlist = listOf(streamReq.item),
      onSelectItem = {},
      onOpenExternal = {
        runCatching {
          val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(streamReq.item.contentUri))
          context.startActivity(viewIntent)
        }
      },
      onShare = {
        val shareIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, streamReq.item.contentUri)
          }
        runCatching {
          context.startActivity(
            Intent.createChooser(shareIntent, context.getString(R.string.action_share)),
          )
        }
      },
      onDismiss = {
        activeStreamRequest = null
      },
    )
  }

  expandedMiniPlayerRequest?.let { (miniItem, miniPlaylist) ->
    InAppMediaPlayerDialog(
      item = miniItem,
      playlist = miniPlaylist,
      isExpandedFromMiniPlayer = true,
      onSelectItem = { next ->
        expandedMiniPlayerRequest = next to miniPlaylist
      },
      onOpenExternal = {
        openMediaItem(context, UnifiedPlayerEngine.state.value.currentItem ?: miniItem)
      },
      onShare = {
        shareMediaItem(context, UnifiedPlayerEngine.state.value.currentItem ?: miniItem)
      },
      onDismiss = {
        expandedMiniPlayerRequest = null
      },
    )
  }
}

@Composable
private fun AnimatedNavTabIcon(
  selected: Boolean,
  content: @Composable () -> Unit,
) {
  val scale by
    animateFloatAsState(
      targetValue = if (selected) 1.09f else 1.0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
      label = "nav_tab_icon_scale",
    )
  Box(
    modifier =
      Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
  ) {
    content()
  }
}

internal data class TabQueueSummaryState(
  val isDownloading: Boolean,
  val isPaused: Boolean,
  val activeTrackLabel: String?,
  val progressPercent: Float,
  val statusMessage: String?,
  val errorMessage: String?,
)

internal fun MainUiState.queueSummaryFor(origin: DownloadOrigin): TabQueueSummaryState {
  val activeOrPaused = activeTask ?: pausedTask?.task
  val matchesActive = activeOrPaused?.options?.origin == origin
  val matchesError = lastFailedOrigin == origin
  return TabQueueSummaryState(
    isDownloading = matchesActive && isDownloading,
    isPaused = matchesActive && isPaused,
    activeTrackLabel = if (matchesActive) activeOrPaused.options.let { it.customTitle ?: it.url } else null,
    progressPercent = if (matchesActive) progressPercent else 0f,
    statusMessage = if (matchesActive) statusMessage else null,
    errorMessage = if (matchesError) errorMessage else null,
  )
}

package com.example.videodownloader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.CookieManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.videodownloader.ui.books.BooksScreen
import com.example.videodownloader.ui.books.BooksViewModel
import com.example.videodownloader.ui.browser.BrowserScreen
import com.example.videodownloader.ui.browser.BrowserViewModel
import com.example.videodownloader.ui.browser.rememberBrowserWebViewHolder
import com.example.videodownloader.ui.cinema.CinemaScreen
import com.example.videodownloader.ui.cinema.CinemaViewModel
import com.example.videodownloader.ui.main.MainScreen
import com.example.videodownloader.ui.main.MainScreenViewModel
import com.example.videodownloader.ui.main.MainUiState
import com.example.videodownloader.ui.main.openMediaItem
import com.example.videodownloader.ui.music.MusicScreen
import com.example.videodownloader.ui.music.MusicViewModel
import kotlinx.coroutines.launch

private enum class AppTab(val label: String) {
  DOWNLOADER("Downloader"),
  MUSIC("Music"),
  MOVIES("Movies"),
  BOOKS("Books"),
  BROWSER("Browser"),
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
          )
        }
      },
  )
}

@Composable
private fun VideoDownloaderShell(
  sharedText: String?,
  onSharedTextConsumed: () -> Unit,
) {
  val context = LocalContext.current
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
  val scope = rememberCoroutineScope()

  var selectedTab by rememberSaveable { mutableStateOf(AppTab.DOWNLOADER) }
  var pendingAction by remember { mutableStateOf<PendingDownloadAction?>(null) }

  val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
  val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(sharedText) {
    if (!sharedText.isNullOrBlank()) {
      selectedTab = AppTab.DOWNLOADER
    }
  }

  LaunchedEffect(mainViewModel) {
    mainViewModel.completedEvents.collect { item ->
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
                  ?: "Downloader engine is still starting, please wait a moment.",
              duration = SnackbarDuration.Short,
            )
            return@launch
          }
          val result =
            snackbarHostState.showSnackbar(
              message = if (wasPaused) "Added to queue (paused)" else "Added to download queue",
              actionLabel = "View",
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
                  ?: "Downloader engine is still starting, please wait a moment.",
              duration = SnackbarDuration.Short,
            )
            return@launch
          }
          val result =
            snackbarHostState.showSnackbar(
              message =
                if (wasPaused) {
                  if (action.optionsList.size == 1) {
                    "Added to queue (paused)"
                  } else {
                    "Added ${action.optionsList.size} items (paused)"
                  }
                } else {
                  if (action.optionsList.size == 1) {
                    "Added to download queue"
                  } else {
                    "Queued ${action.optionsList.size} items"
                  }
                },
              actionLabel = "View",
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
      if (!notifGranted) {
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

    NavigationBar {
      NavigationBarItem(
        selected = selectedTab == AppTab.DOWNLOADER,
        onClick = { selectedTab = AppTab.DOWNLOADER },
        icon = {
          BadgedBox(
            badge = {
              if (activeQueueCount > 0) {
                Badge { Text(activeQueueCount.toString()) }
              }
            },
          ) {
            Icon(Icons.Default.Download, contentDescription = AppTab.DOWNLOADER.label)
          }
        },
        label = { Text(AppTab.DOWNLOADER.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = selectedTab == AppTab.MUSIC,
        onClick = { selectedTab = AppTab.MUSIC },
        icon = {
          Icon(Icons.Default.MusicNote, contentDescription = AppTab.MUSIC.label)
        },
        label = { Text(AppTab.MUSIC.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = selectedTab == AppTab.MOVIES,
        onClick = { selectedTab = AppTab.MOVIES },
        icon = {
          Icon(Icons.Default.Movie, contentDescription = AppTab.MOVIES.label)
        },
        label = { Text(AppTab.MOVIES.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = selectedTab == AppTab.BOOKS,
        onClick = { selectedTab = AppTab.BOOKS },
        icon = {
          Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = AppTab.BOOKS.label)
        },
        label = { Text(AppTab.BOOKS.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
      NavigationBarItem(
        selected = selectedTab == AppTab.BROWSER,
        onClick = { selectedTab = AppTab.BROWSER },
        icon = {
          BadgedBox(
            badge = {
              if (detectedCount > 0) {
                Badge { Text(detectedCount.toString()) }
              }
            },
          ) {
            Icon(Icons.Default.Language, contentDescription = AppTab.BROWSER.label)
          }
        },
        label = { Text(AppTab.BROWSER.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
      )
    }
  }

  when (selectedTab) {
    AppTab.DOWNLOADER -> {
      MainScreen(
        sharedText = sharedText,
        onSharedTextConsumed = onSharedTextConsumed,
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
        bottomBar = bottomBar,
      )
    }

    AppTab.MUSIC -> {
      val queueSummary = mainState.queueSummaryFor(DownloadOrigin.MUSIC)
      MusicScreen(
        viewModel = musicViewModel,
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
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
      )
    }

    AppTab.MOVIES -> {
      val queueSummary = mainState.queueSummaryFor(DownloadOrigin.MOVIES)
      CinemaScreen(
        viewModel = cinemaViewModel,
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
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
      )
    }

    AppTab.BOOKS -> {
      val queueSummary = mainState.queueSummaryFor(DownloadOrigin.BOOKS)
      BooksScreen(
        viewModel = booksViewModel,
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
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
      )
    }

    AppTab.BROWSER -> {
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = bottomBar,
      ) { innerPadding ->
        BrowserScreen(
          viewModel = browserViewModel,
          webViewHolder = webViewHolder,
          isTabVisible = true,
          selectedQuality = mainState.selectedQuality,
          selectedAudioFormat = mainState.selectedAudioFormat,
          selectedAudioBitrate = mainState.selectedAudioBitrate,
          includeSubtitles = mainState.includeSubtitles,
          removeSponsors = mainState.removeSponsors,
          embedAudioMetadata = mainState.embedAudioMetadata,
          embedLyrics = mainState.embedLyrics,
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
          modifier = Modifier.padding(innerPadding),
        )
      }
    }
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

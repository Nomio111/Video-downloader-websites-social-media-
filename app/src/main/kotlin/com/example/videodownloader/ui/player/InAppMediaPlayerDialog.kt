package com.example.videodownloader.ui.player

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.StandalonePlayerActivity
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.DownloadedItem
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pure formatting & playback option helpers for the built-in Media3 player. */
internal object TwoFingerTapHelper {
  const val MAX_DURATION_MS = 320L
  const val MAX_MOVE_PX = 24f
  const val MAX_ZOOM_DELTA = 0.06f

  fun isValidTap(
    maxPointers: Int,
    durationMs: Long,
    totalMovePx: Float,
    maxZoomDelta: Float,
  ): Boolean =
    maxPointers == 2 &&
      durationMs in 0L..MAX_DURATION_MS &&
      totalMovePx <= MAX_MOVE_PX &&
      maxZoomDelta <= MAX_ZOOM_DELTA
}

@OptIn(UnstableApi::class, ExperimentalFoundationApi::class)
@Composable
fun InAppMediaPlayerDialog(
  item: DownloadedItem,
  playlist: List<DownloadedItem> = listOf(item),
  isExpandedFromMiniPlayer: Boolean = false,
  onSelectItem: (DownloadedItem) -> Unit = {},
  onOpenDeviceFile: (() -> Unit)? = null,
  onCutRange: ((DownloadedItem, DownloadTimeRange, Boolean) -> Unit)? = null,
  onOpenExternal: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  val prefsStore = remember(context) { PlaybackPreferencesStore(context) }
  val initialSettings = remember(prefsStore) { prefsStore.loadSettings() }
  val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
  val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

  val activity = remember(context) { context.findActivity() }
  val isStandaloneActivity = activity is StandalonePlayerActivity
  val clientToken = remember { UnifiedPlayerEngine.acquireClientToken() }
  val engineState by UnifiedPlayerEngine.state.collectAsState()
  val activeExoPlayer by UnifiedPlayerEngine.exoPlayerFlow.collectAsState()
  val audioArtworkBitmap by UnifiedPlayerEngine.artworkBitmap.collectAsState()

  // Keep live engine state as the single source of truth; fall back to parameters before first attach.
  val currentItem = engineState.currentItem ?: item
  val currentPlaylist = engineState.playlist.ifEmpty { playlist }
  val currentIndex =
    if (engineState.currentItem != null) {
      engineState.currentIndex.coerceIn(0, (currentPlaylist.size - 1).coerceAtLeast(0))
    } else {
      playlist.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    }
  val isAudioOnly = currentItem.mimeType.startsWith("audio/", ignoreCase = true)
  val itemKey = remember(currentItem.id, currentItem.contentUri) { PlayerResumePolicy.buildKey(currentItem.id, currentItem.contentUri) }

  val repeatCycle = engineState.repeatCycle
  val shuffleEnabled = engineState.shuffleEnabled
  val prevIdx =
    remember(currentIndex, currentPlaylist.size, repeatCycle, shuffleEnabled) {
      PlayerPlaylistHelper.previousIndex(currentIndex, currentPlaylist.size, repeatCycle, shuffleEnabled)
    }
  val nextIdx =
    remember(currentIndex, currentPlaylist.size, repeatCycle, shuffleEnabled) {
      PlayerPlaylistHelper.nextIndex(currentIndex, currentPlaylist.size, repeatCycle, shuffleEnabled)
    }
  val latestCurrentPlaylist by rememberUpdatedState(currentPlaylist)
  val latestOnSelectItem by rememberUpdatedState(onSelectItem)

  val preferSoftwareDecoder = engineState.preferSoftwareDecoder
  val backgroundVideoAudioEnabled = engineState.backgroundVideoAudioEnabled
  val volumeBoostPercent = engineState.volumeBoostPercent
  val equalizerSettings = engineState.equalizerSettings
  val equalizerBands = engineState.equalizerBands
  val equalizerSupported = engineState.equalizerSupported
  var seekStepSeconds by remember { mutableIntStateOf(prefsStore.loadSeekStepSeconds()) }
  var pipControlMode by remember { mutableStateOf(initialSettings.pipControlMode) }
  var isInPipMode by remember { mutableStateOf(false) }
  var closedFromPip by remember { mutableStateOf(false) }
  var videoContainerRect by remember { mutableStateOf<android.graphics.Rect?>(null) }
  val lastSurfaceRebindTickRef = remember { longArrayOf(engineState.surfaceRebindTick) }
  val pendingRebindRunnableRef = remember { arrayOfNulls<Runnable>(1) }
  var dualSubtitleSource by remember(currentItem.id) { mutableStateOf<DualSubtitleSource?>(null) }
  var dualSubtitlePosition by remember { mutableStateOf(DualSubtitlePosition.ABOVE_PRIMARY) }
  var dualSubtitleOffsetMs by remember(currentItem.id) { mutableLongStateOf(0L) }

  val isPlaying = engineState.isPlaying
  val isBuffering = engineState.isBuffering
  val hasError = engineState.hasError
  val errorCategory = engineState.errorCategory
  val errorCodeName = engineState.errorCodeName
  val lastErrorCode = engineState.lastErrorCode
  val lastErrorPositionMs = engineState.lastErrorPositionMs
  val currentPositionMs = engineState.currentPositionMs
  val durationMs = engineState.durationMs
  val playbackSpeed = engineState.playbackSpeed
  val isMuted = engineState.isMuted
  val currentTracks = engineState.currentTracks
  val subtitlesDisabled = engineState.subtitlesDisabled
  val externalSubtitle = engineState.externalSubtitle
  val subtitleOffsetMs = engineState.subtitleOffsetMs
  val markAMs = engineState.markAMs
  val markBMs = engineState.markBMs
  val abLoopEnabled = engineState.abLoopEnabled
  val resumedFromMs = engineState.resumedFromMs
  val sleepTimerDeadlineElapsedMs = engineState.sleepTimerDeadlineElapsedMs
  val playCounts = engineState.playCounts

  var isControlsLocked by remember { mutableStateOf(false) }
  var unlockHintVisible by remember { mutableStateOf(false) }
  var isSeeking by remember { mutableStateOf(false) }
  var seekSliderValue by remember { mutableFloatStateOf(0f) }
  var controlsVisible by remember { mutableStateOf(true) }
  var isSpeedBoostActive by remember { mutableStateOf(false) }
  var resizeMode by remember {
    mutableIntStateOf(PlaybackPreferencesStore.resizeCodeToFrameMode(initialSettings.resizeMode))
  }
  val computePipSourceRect: (Int, Int) -> android.graphics.Rect? = { vw, vh ->
    if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
      PlayerPipActionsHelper.computeFittedSourceRect(videoContainerRect, vw, vh)
    } else {
      videoContainerRect
    }
  }
  var seekHintText by remember { mutableStateOf<String?>(null) }
  var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }

  var showTracksDialog by remember { mutableStateOf(false) }
  var showOnlineSubtitleDialog by remember { mutableStateOf(false) }
  var showOfflineSubtitleDialog by remember { mutableStateOf(false) }
  var showSubtitleDownloadDialog by remember { mutableStateOf(false) }
  var showBehaviorDialog by remember { mutableStateOf(false) }
  var showMediaStatsDialog by remember { mutableStateOf(false) }
  var gestureSettings by remember { mutableStateOf(prefsStore.loadGestureSettings()) }
  var showTvCastDialog by remember { mutableStateOf(false) }
  val castState by TvCastSessionManager.state.collectAsState()
  val activeCastDevice = castState.activeDevice
  val autoPauseSettings = engineState.autoPauseSettings
  val castFailedMsg = stringResource(R.string.player_tv_cast_failed)
  val isLocalCastable =
    remember(currentItem.id, currentItem.contentUri) {
      val uri = currentItem.contentUri.lowercase()
      !uri.startsWith("http://") &&
        !uri.startsWith("https://") &&
        !StreamPlaybackHelper.isStreamItemId(currentItem.id)
    }

  DisposableEffect(Unit) {
    onDispose { TvCastSessionManager.releasePreviewServerIfIdle() }
  }

  LaunchedEffect(showTvCastDialog, currentItem.id, externalSubtitle?.uri) {
    if (!showTvCastDialog) {
      TvCastSessionManager.releasePreviewServerIfIdle()
      return@LaunchedEffect
    }
    if (!isLocalCastable) return@LaunchedEffect
    TvCastSessionManager.ensureServerForItem(
      context = context,
      item = currentItem,
      isAudio = isAudioOnly,
      subtitleUri = externalSubtitle?.uri,
      subtitleName = externalSubtitle?.displayName,
    )
  }
  var showPlaylistSheet by remember { mutableStateOf(false) }
  var showTopOverflowMenu by remember { mutableStateOf(false) }
  var quickChipsExpanded by remember { mutableStateOf(false) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showAbCutDialog by remember { mutableStateOf(false) }
  var showVolumeBoostDialog by remember { mutableStateOf(false) }
  var showBookmarksDialog by remember { mutableStateOf(false) }
  var dismissedSkipForKey by remember { mutableStateOf<String?>(null) }
  var undoSkipState by remember { mutableStateOf<Pair<Long, Int>?>(null) }
  var showSkipIntervalDialog by remember { mutableStateOf(false) }
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffsetX by remember { mutableFloatStateOf(0f) }
  var panOffsetY by remember { mutableFloatStateOf(0f) }
  var bookmarks by remember(itemKey) { mutableStateOf(prefsStore.loadBookmarks(itemKey)) }
  val doubleTapTracker = remember(seekStepSeconds) { PlayerDoubleTapTracker(stepSeconds = seekStepSeconds) }
  var doubleTapSideLeft by remember { mutableStateOf<Boolean?>(null) }
  var doubleTapTotalSec by remember { mutableIntStateOf(0) }
  var doubleTapTick by remember { mutableIntStateOf(0) }
  var playPauseFlashIsPlaying by remember { mutableStateOf<Boolean?>(null) }
  var playPauseFlashTick by remember { mutableIntStateOf(0) }
  var lastObservedIsPlaying by remember(itemKey) { mutableStateOf<Boolean?>(null) }
  var suppressNextPlayPauseFlash by remember { mutableStateOf(false) }
  var subtitleFontSize by remember { mutableStateOf(initialSettings.subtitleFontSize) }
  var subtitleStyle by remember { mutableStateOf(prefsStore.loadSubtitleStyle()) }
  var recentExternals by remember { mutableStateOf(prefsStore.loadRecentExternals()) }
  var isCapturingScreenshot by remember { mutableStateOf(false) }

  val screenshotSavedText = stringResource(R.string.player_screenshot_saved)
  val resizeFitText = stringResource(R.string.player_resize_fit)
  val resizeZoomText = stringResource(R.string.player_resize_zoom)
  val resizeFillText = stringResource(R.string.player_resize_fill)
  val screenshotFailedText = stringResource(R.string.player_screenshot_failed)
  val abStartedText = stringResource(R.string.player_ab_started)
  val externalSubLoadedFmt = stringResource(R.string.player_external_subtitle_loaded)
  val autoSubLoadedFmt = stringResource(R.string.player_auto_sub_loaded)
  val sleepTimerPausedMessage = stringResource(R.string.player_sleep_timer_paused)

  val stopAndDismissPlayer: () -> Unit = {
    UnifiedPlayerEngine.stopPlaybackAndClear(clientToken)
    onDismiss()
  }
  val dismissPlayer: () -> Unit = {
    val shouldMinimize =
      if (autoPauseSettings.autoPauseOnExit) {
        false
      } else {
        PlayerLifecyclePolicy.shouldMinimizeOnDismiss(
          hasError = hasError,
          isAudioOnly = isAudioOnly,
          backgroundVideoAudioEnabled = backgroundVideoAudioEnabled,
          isPlaying = isPlaying,
          playWhenReady = engineState.playWhenReady,
          isEnded = engineState.playbackState == Player.STATE_ENDED,
        )
      }
    if (shouldMinimize) {
      UnifiedPlayerEngine.collapseToMiniPlayer(clientToken)
    } else {
      UnifiedPlayerEngine.stopPlaybackAndClear(clientToken)
    }
    onDismiss()
  }
  val latestDismissPlayer by rememberUpdatedState(dismissPlayer)

  // Reset local zoom/pan and flash suppression when switching items.
  LaunchedEffect(itemKey) {
    zoomScale = 1f
    panOffsetX = 0f
    panOffsetY = 0f
    suppressNextPlayPauseFlash = false
    undoSkipState = null
    dismissedSkipForKey = null
    recentExternals = prefsStore.loadRecentExternals()
  }

  LaunchedEffect(undoSkipState) {
    if (undoSkipState != null) {
      delay(5_000L)
      undoSkipState = null
    }
  }

  // Open or seamlessly re-attach to the service-owned ExoPlayer whenever the requested item changes.
  LaunchedEffect(item.id, item.contentUri, clientToken, isStandaloneActivity, isExpandedFromMiniPlayer) {
    val startIdx = playlist.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    UnifiedPlayerEngine.openPlaylist(
      context = context,
      clientToken = clientToken,
      playlist = playlist,
      startIndex = startIdx,
      returnToStandalonePlayer = isStandaloneActivity,
      isExpandedFromMiniPlayer = isExpandedFromMiniPlayer,
    )
  }

  // Release client ownership on dispose without stopping playback during Activity switches/rotation.
  DisposableEffect(clientToken) {
    onDispose {
      UnifiedPlayerEngine.releaseClient(clientToken, stopIfUnowned = false)
    }
  }

  // Surface notices emitted by the engine (sleep timer, auto-loaded / manual subtitles).
  LaunchedEffect(engineState.toastEvent?.id) {
    val notice = engineState.toastEvent ?: return@LaunchedEffect
    seekHintText =
      when (notice.kind) {
        PlayerEngineNotice.Kind.SLEEP_TIMER_PAUSED -> sleepTimerPausedMessage
        PlayerEngineNotice.Kind.AUTO_SUB_LOADED -> String.format(autoSubLoadedFmt, notice.arg)
        PlayerEngineNotice.Kind.EXTERNAL_SUB_LOADED -> String.format(externalSubLoadedFmt, notice.arg)
      }
    UnifiedPlayerEngine.consumeToastNotice(notice.id)
  }

  val openSubtitleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subUri ->
      if (subUri != null) {
        ExternalMediaResolver.takePersistableReadPermission(context, subUri)
        val displayName = ExternalSubtitleHelper.queryDisplayName(context, subUri, "Subtitles")
        val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
        UnifiedPlayerEngine.loadExternalSubtitle(subUri, displayName, mime)
      }
    }

  val openDualSubtitleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subUri ->
      if (subUri != null) {
        ExternalMediaResolver.takePersistableReadPermission(context, subUri)
        val displayName = ExternalSubtitleHelper.queryDisplayName(context, subUri, "Subtitles")
        dualSubtitleSource = DualSubtitleSource.ExternalFile(subUri, displayName)
        dualSubtitleOffsetMs = 0L
      }
    }

  val secondarySubtitleText =
    rememberDualSubtitleText(
      contentUri = currentItem.contentUri,
      source = dualSubtitleSource,
      offsetMs = dualSubtitleOffsetMs,
      positionMs = currentPositionMs,
      isPlaying = isPlaying,
      playbackSpeed = playbackSpeed,
      enabled = !isAudioOnly && !isInPipMode && !hasError,
    )

  // Swipe gesture HUD state
  var gestureMode by remember { mutableStateOf(PlayerGestureMode.NONE) }
  var gestureLevelPercent by remember { mutableIntStateOf(0) }
  var gestureSeekPreview by remember { mutableStateOf("") }
  var gestureIgnored by remember { mutableStateOf(false) }
  var gestureSeekTargetMs by remember { mutableLongStateOf(0L) }
  var gestureStartPosMs by remember { mutableLongStateOf(0L) }
  var gestureStartLevel by remember { mutableFloatStateOf(0.5f) }
  var gestureStartX by remember { mutableFloatStateOf(0f) }
  var gestureTotalX by remember { mutableFloatStateOf(0f) }
  var gestureTotalY by remember { mutableFloatStateOf(0f) }

  val latestIsSeeking by rememberUpdatedState(isSeeking)
  val latestIsSpeedBoostActive by rememberUpdatedState(isSpeedBoostActive)
  val latestIsControlsLocked by rememberUpdatedState(isControlsLocked)
  val latestHasError by rememberUpdatedState(hasError)
  val latestCurrentPositionMs by rememberUpdatedState(currentPositionMs)
  val latestDurationMs by rememberUpdatedState(durationMs)
  val latestPrevIdx by rememberUpdatedState(prevIdx)
  val framePrevLabel = stringResource(R.string.player_frame_prev)
  val frameNextLabel = stringResource(R.string.player_frame_next)
  val latestSeekStepSeconds by rememberUpdatedState(seekStepSeconds)
  val latestNextIdx by rememberUpdatedState(nextIdx)
  val latestIsInPipMode by rememberUpdatedState(isInPipMode)
  val latestClosedFromPip by rememberUpdatedState(closedFromPip)

  val audioTrackFallbackPrefix = stringResource(R.string.player_audio_track_default)
  val subtitleTrackFallbackPrefix = stringResource(R.string.player_subtitle_track_default)

  val (audioTrackItems, subtitleTrackItems) =
    remember(currentTracks, audioTrackFallbackPrefix, subtitleTrackFallbackPrefix) {
      val audioList = mutableListOf<PlayerTrackItem>()
      val subList = mutableListOf<PlayerTrackItem>()
      currentTracks.groups.forEachIndexed { groupIdx, group ->
        when (group.type) {
          C.TRACK_TYPE_AUDIO -> {
            for (trackIdx in 0 until group.length) {
              val format = group.getTrackFormat(trackIdx)
              audioList +=
                PlayerTrackItem(
                  groupIndex = groupIdx,
                  trackIndex = trackIdx,
                  label = PlayerTimerAndTrackHelper.formatTrackLabel(format.label, format.language, audioTrackFallbackPrefix, audioList.size),
                  isSelected = group.isTrackSelected(trackIdx),
                )
            }
          }
          C.TRACK_TYPE_TEXT -> {
            for (trackIdx in 0 until group.length) {
              val format = group.getTrackFormat(trackIdx)
              subList +=
                PlayerTrackItem(
                  groupIndex = groupIdx,
                  trackIndex = trackIdx,
                  label = PlayerTimerAndTrackHelper.formatTrackLabel(format.label, format.language, subtitleTrackFallbackPrefix, subList.size),
                  isSelected = group.isTrackSelected(trackIdx),
                )
            }
          }
        }
      }
      audioList to subList
    }

  val initialOrientation = remember(activity) { activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }

  // Restore original screen orientation and clear auto-PiP only when this Activity is still current.
  DisposableEffect(activity) {
    onDispose {
      if (activity != null && !activity.isChangingConfigurations) {
        activity.requestedOrientation = initialOrientation
        (activity as? MainActivity)?.onUserLeaveHintHandler = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          runCatching {
            activity.setPictureInPictureParams(
              android.app.PictureInPictureParams.Builder().setAutoEnterEnabled(false).build(),
            )
          }
        }
      }
    }
  }

  // Observe Picture-in-Picture mode changes and route RemoteAction commands through UnifiedPlayerEngine.
  DisposableEffect(activity, clientToken) {
    val componentActivity = activity as? ComponentActivity
    if (componentActivity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      isInPipMode = componentActivity.isInPictureInPictureMode
      val pipListener =
        Consumer<PictureInPictureModeChangedInfo> { info ->
          val wasInPip = isInPipMode
          isInPipMode = info.isInPictureInPictureMode
          if (info.isInPictureInPictureMode) {
            controlsVisible = false
            isControlsLocked = false
            unlockHintVisible = false
            showTracksDialog = false
            showPlaylistSheet = false
            showSpeedDialog = false
            showSleepTimerDialog = false
            showAbCutDialog = false
            showTopOverflowMenu = false
            UnifiedPlayerEngine.dismissResumeBanner()
            seekHintText = null
            isSpeedBoostActive = false
            gestureMode = PlayerGestureMode.NONE
          } else if (wasInPip && componentActivity.lifecycle.currentState == Lifecycle.State.CREATED) {
            // System close X (API 26-32) or drag-to-dismiss (API 33+) closes PiP without CMD_CLOSE_PIP.
            closedFromPip = true
          }
        }
      val pipReceiver =
        object : BroadcastReceiver() {
          override fun onReceive(recvCtx: Context?, intent: Intent?) {
            when (intent?.getIntExtra(PlayerPipActionsHelper.EXTRA_PIP_COMMAND, 0)) {
              PlayerPipActionsHelper.CMD_REWIND_10 -> UnifiedPlayerEngine.seekBy(-latestSeekStepSeconds * 1_000L)
              PlayerPipActionsHelper.CMD_TOGGLE_PLAY -> UnifiedPlayerEngine.togglePlayPause()
              PlayerPipActionsHelper.CMD_FORWARD_10 -> UnifiedPlayerEngine.seekBy(latestSeekStepSeconds * 1_000L)
              PlayerPipActionsHelper.CMD_PREV -> {
                val targetIdx = latestPrevIdx
                if (targetIdx != null && targetIdx in latestCurrentPlaylist.indices) {
                  val target = latestCurrentPlaylist[targetIdx]
                  UnifiedPlayerEngine.selectItem(target)
                  latestOnSelectItem(target)
                }
              }
              PlayerPipActionsHelper.CMD_NEXT -> {
                val targetIdx = latestNextIdx
                if (targetIdx != null && targetIdx in latestCurrentPlaylist.indices) {
                  val target = latestCurrentPlaylist[targetIdx]
                  UnifiedPlayerEngine.selectItem(target)
                  latestOnSelectItem(target)
                }
              }
              PlayerPipActionsHelper.CMD_TOGGLE_MUTE -> UnifiedPlayerEngine.toggleMute()
              PlayerPipActionsHelper.CMD_CLOSE_PIP -> {
                closedFromPip = true
                latestDismissPlayer()
              }
            }
          }
        }
      componentActivity.addOnPictureInPictureModeChangedListener(pipListener)
      ContextCompat.registerReceiver(
        componentActivity,
        pipReceiver,
        IntentFilter(PlayerPipActionsHelper.ACTION_PIP_CONTROL),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      onDispose {
        componentActivity.removeOnPictureInPictureModeChangedListener(pipListener)
        runCatching { componentActivity.unregisterReceiver(pipReceiver) }
      }
    } else {
      onDispose {}
    }
  }

  // Keep PiP RemoteActions, auto-enter on Home, sourceRectHint, icons, title, and close action synchronized.
  // Deliberately omits isInPipMode from keys to avoid a redundant Binder IPC during the shrink animation.
  val shouldAutoEnterPip = !isAudioOnly && isPlaying && !hasError
  LaunchedEffect(
    activity,
    isAudioOnly,
    isPlaying,
    hasError,
    isMuted,
    currentItem.id,
    currentItem.fileName,
    prevIdx,
    nextIdx,
    currentPlaylist.size,
    pipControlMode,
    seekStepSeconds,
    videoContainerRect,
    engineState.videoWidth,
    engineState.videoHeight,
  ) {
    if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val vw = engineState.videoWidth
      val vh = engineState.videoHeight
      val params =
        PlayerPipActionsHelper.buildPipParams(
          context = context,
          activity = activity,
          title = currentItem.fileName,
          videoWidth = vw,
          videoHeight = vh,
          isPlaying = isPlaying,
          isMuted = isMuted,
          hasPlaylist = currentPlaylist.size > 1,
          canPrev = prevIdx != null,
          canNext = nextIdx != null,
          preferredMode = pipControlMode,
          autoEnterEnabled = shouldAutoEnterPip,
          sourceRectHint = computePipSourceRect(vw, vh),
          seekStepSeconds = seekStepSeconds,
        )
      runCatching { activity.setPictureInPictureParams(params) }
    }
  }

  // Android 8-11 fallback: pressing Home (circle) while video plays enters PiP.
  DisposableEffect(
    activity,
    shouldAutoEnterPip,
    isMuted,
    currentItem.id,
    currentItem.fileName,
    prevIdx,
    nextIdx,
    currentPlaylist.size,
    pipControlMode,
    seekStepSeconds,
    videoContainerRect,
    engineState.videoWidth,
    engineState.videoHeight,
  ) {
    val mainAct = activity as? MainActivity
    if (mainAct != null && Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
      mainAct.onUserLeaveHintHandler = {
        if (shouldAutoEnterPip && !mainAct.isInPictureInPictureMode) {
          val vw = engineState.videoWidth
          val vh = engineState.videoHeight
          val params =
            PlayerPipActionsHelper.buildPipParams(
              context = context,
              activity = mainAct,
              title = currentItem.fileName,
              videoWidth = vw,
              videoHeight = vh,
              isPlaying = true,
              isMuted = isMuted,
              hasPlaylist = currentPlaylist.size > 1,
              canPrev = prevIdx != null,
              canNext = nextIdx != null,
              preferredMode = pipControlMode,
              autoEnterEnabled = false,
              sourceRectHint = computePipSourceRect(vw, vh),
            )
          runCatching { mainAct.enterPictureInPictureMode(params) }
        }
      }
      onDispose {
        mainAct.onUserLeaveHintHandler = null
      }
    } else {
      onDispose {}
    }
  }

  // Play/Pause flash triggered strictly on genuine READY play/pause transitions (never seek buffering).
  LaunchedEffect(playPauseFlashTick) {
    if (playPauseFlashTick == 0) return@LaunchedEffect
    delay(420L)
    playPauseFlashIsPlaying = null
  }

  LaunchedEffect(isPlaying, itemKey, engineState.isPositionTrackingReady, hasError, isInPipMode) {
    val prev = lastObservedIsPlaying
    lastObservedIsPlaying = isPlaying
    if (suppressNextPlayPauseFlash) {
      if (prev != null && prev != isPlaying) suppressNextPlayPauseFlash = false
      return@LaunchedEffect
    }
    if (
      PlayerLifecyclePolicy.shouldTriggerPlayPauseFlash(
        prevIsPlaying = prev,
        nextIsPlaying = isPlaying,
        isPositionTrackingReady = engineState.isPositionTrackingReady,
        hasError = hasError,
        inPipMode = isInPipMode,
        isSeeking = isSeeking,
        isBuffering = isBuffering,
        isReadyState = engineState.playbackState == Player.STATE_READY,
      )
    ) {
      playPauseFlashIsPlaying = isPlaying
      playPauseFlashTick++
    }
  }

  // Single lifecycle observer: zero second ExoPlayer, zero handoff pause!
  DisposableEffect(lifecycleOwner, clientToken, isStandaloneActivity) {
    val observer =
      LifecycleEventObserver { _, event ->
        val inPip =
          latestIsInPipMode || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity?.isInPictureInPictureMode == true)
        when (event) {
          Lifecycle.Event.ON_START -> {
            closedFromPip = false
            UnifiedPlayerEngine.onUiStart(clientToken, isStandaloneActivity)
          }
          Lifecycle.Event.ON_PAUSE -> {
            isSpeedBoostActive = false
            gestureMode = PlayerGestureMode.NONE
            UnifiedPlayerEngine.onUiPause(
              clientToken = clientToken,
              inPipMode = inPip,
              isFinishing = activity?.isFinishing == true,
            )
          }
          Lifecycle.Event.ON_STOP -> {
            UnifiedPlayerEngine.onUiStop(
              clientToken = clientToken,
              inPipMode = inPip,
              closedFromPip = latestClosedFromPip || activity?.isFinishing == true,
              isChangingConfigurations = activity?.isChangingConfigurations == true,
            )
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Auto-hide serial double-tap seek indicator shortly after last tap.
  LaunchedEffect(doubleTapTick) {
    if (doubleTapTick > 0) {
      delay(750L)
      doubleTapSideLeft = null
      doubleTapTotalSec = 0
    }
  }

  // Auto-hide controls after 3.5 seconds of video playback when no overlay dialog is open.
  val anyModalOpen =
    showTopOverflowMenu ||
      showTracksDialog ||
      showPlaylistSheet ||
      showSpeedDialog ||
      showSleepTimerDialog ||
      showAbCutDialog ||
      showVolumeBoostDialog ||
      showBookmarksDialog ||
      showSkipIntervalDialog ||
      showBehaviorDialog ||
      showMediaStatsDialog ||
      showSubtitleDownloadDialog ||
      showOnlineSubtitleDialog ||
      showOfflineSubtitleDialog ||
      showTvCastDialog
  LaunchedEffect(controlsVisible, isPlaying, isAudioOnly, hasError, isSeeking, anyModalOpen) {
    if (controlsVisible && isPlaying && !isAudioOnly && !hasError && !isSeeking && !anyModalOpen) {
      delay(3_500L)
      controlsVisible = false
    }
  }

  // Auto-hide floating unlock pill shortly after tapping a locked screen.
  LaunchedEffect(unlockHintVisible, isControlsLocked, gestureSettings.lockHintAutoHideSeconds) {
    if (isControlsLocked && unlockHintVisible) {
      delay(gestureSettings.lockHintAutoHideSeconds * 1_000L)
      unlockHintVisible = false
    }
  }

  // Clear double-tap seek indicator shortly after displaying.
  LaunchedEffect(seekHintText) {
    if (seekHintText != null) {
      delay(700L)
      seekHintText = null
    }
  }

  // Auto-hide resume banner after 4.5 seconds.
  LaunchedEffect(resumedFromMs) {
    if (resumedFromMs != null) {
      delay(4_500L)
      UnifiedPlayerEngine.dismissResumeBanner()
    }
  }

  // Countdown tick driven solely by the service's monotonic elapsedRealtime deadline.
  LaunchedEffect(sleepTimerDeadlineElapsedMs) {
    val deadline = sleepTimerDeadlineElapsedMs
    if (deadline == null) {
      sleepTimerRemainingSec = null
      return@LaunchedEffect
    }
    while (true) {
      val remainingMs = deadline - SystemClock.elapsedRealtime()
      if (remainingMs <= 0L) {
        sleepTimerRemainingSec = null
        break
      }
      sleepTimerRemainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
      delay(minOf(1_000L, remainingMs))
    }
  }

  val rewindLabel = stringResource(R.string.player_rewind_10)
  val forwardLabel = stringResource(R.string.player_forward_10)

  Dialog(
    onDismissRequest = dismissPlayer,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnClickOutside = false,
      ),
  ) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    val window = dialogWindow ?: (LocalContext.current as? Activity)?.window ?: activity?.window
    val initialBrightness =
      remember(window) {
        window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
      }
    val initialCutoutMode =
      remember(window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          window?.attributes?.layoutInDisplayCutoutMode
            ?: WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        } else {
          0
        }
      }
    DisposableEffect(window, lifecycleOwner) {
      val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window?.let { win ->
          val lp = win.attributes
          lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
          win.attributes = lp
        }
      }
      controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller?.hide(WindowInsetsCompat.Type.systemBars())
      val resumeObserver =
        LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
          }
        }
      lifecycleOwner.lifecycle.addObserver(resumeObserver)
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(resumeObserver)
        controller?.show(WindowInsetsCompat.Type.systemBars())
        window?.let { win ->
          val lp = win.attributes
          lp.screenBrightness = initialBrightness
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode = initialCutoutMode
          }
          win.attributes = lp
        }
      }
    }

    // Keep screen awake while actively playing video.
    DisposableEffect(window, isPlaying, isAudioOnly, hasError) {
      val keepOn = isPlaying && !isAudioOnly && !hasError
      if (keepOn) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      } else {
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
      onDispose {
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }

    fun readCurrentBrightnessLevel(): Float {
      val winBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
      if (winBrightness in 0f..1f) return winBrightness
      val sys =
        runCatching {
          Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f)
      return sys.coerceIn(0.05f, 1f)
    }

    fun applyWindowBrightness(level: Float) {
      window?.let { win ->
        val lp = win.attributes
        lp.screenBrightness = level.coerceIn(0.02f, 1f)
        win.attributes = lp
      }
    }

    fun readCurrentVolumeLevel(): Float {
      val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: return 0.5f
      return (currentVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    }

    fun applyMediaVolume(level: Float) {
      val target = (level.coerceIn(0f, 1f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
      audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    val latestGestureSettings by rememberUpdatedState(gestureSettings)
    val latestSeekStepSeconds by rememberUpdatedState(seekStepSeconds)
    val latestDoubleTapTracker by rememberUpdatedState(doubleTapTracker)

    BackHandler {
      if (isControlsLocked) {
        unlockHintVisible = true
      } else {
        dismissPlayer()
      }
    }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .pointerInput(isAudioOnly) {
            detectTapGestures(
              onTap = {
                if (latestIsControlsLocked) {
                  unlockHintVisible = !unlockHintVisible
                } else {
                  controlsVisible = !controlsVisible
                }
              },
              onDoubleTap = { offset ->
                if (latestIsControlsLocked) {
                  unlockHintVisible = true
                  return@detectTapGestures
                }
                if (!latestGestureSettings.doubleTapSeekEnabled) return@detectTapGestures
                if (!PlayerGestureHelper.isInsideGestureZone(offset.y, size.height.toFloat())) return@detectTapGestures
                val isLeft = offset.x < size.width / 2f
                val tapRes = latestDoubleTapTracker.registerTap(isLeft = isLeft, nowMs = SystemClock.elapsedRealtime())
                val delta = if (isLeft) -latestSeekStepSeconds * 1_000L else latestSeekStepSeconds * 1_000L
                UnifiedPlayerEngine.seekBy(delta)
                doubleTapSideLeft = tapRes.isLeft
                doubleTapTotalSec = tapRes.totalSeconds
                doubleTapTick++
              },
              onLongPress = {
                if (!latestHasError && !latestIsControlsLocked && latestGestureSettings.longPressSpeedBoostEnabled) {
                  isSpeedBoostActive = true
                  UnifiedPlayerEngine.setTempSpeedBoost(true)
                }
              },
              onPress = {
                try {
                  tryAwaitRelease()
                } finally {
                  if (latestIsSpeedBoostActive) {
                    isSpeedBoostActive = false
                    UnifiedPlayerEngine.setTempSpeedBoost(false)
                  }
                }
              },
            )
          }
          .pointerInput(isAudioOnly, hasError) {
            if (hasError) return@pointerInput
            awaitEachGesture {
              var maxPointers = 0
              var firstTwoFingerMs = 0L
              var totalMovePx = 0f
              var maxZoomDelta = 0f
              val startScale = zoomScale
              val startPanX = panOffsetX
              val startPanY = panOffsetY
              while (true) {
                val event = awaitPointerEvent()
                if (latestIsControlsLocked) {
                  if (event.changes.none { it.pressed }) break
                  continue
                }
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount > maxPointers) {
                  maxPointers = pressedCount
                  if (pressedCount == 2 && firstTwoFingerMs == 0L) {
                    firstTwoFingerMs = SystemClock.elapsedRealtime()
                  }
                }
                if (pressedCount >= 2 || (!isAudioOnly && latestGestureSettings.pinchZoomEnabled && zoomScale > 1.02f && pressedCount == 1)) {
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  totalMovePx += panChange.getDistance()
                  maxZoomDelta = maxOf(maxZoomDelta, abs(zoomChange - 1f))
                  if (!isAudioOnly && latestGestureSettings.pinchZoomEnabled && (zoomChange != 1f || zoomScale > 1.02f)) {
                    val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                    zoomScale = nextScale
                    if (nextScale <= 1.02f) {
                      panOffsetX = 0f
                      panOffsetY = 0f
                    } else {
                      val maxPanX = (size.width * (nextScale - 1f)) / 2f
                      val maxPanY = (size.height * (nextScale - 1f)) / 2f
                      panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                      panOffsetY = (panOffsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
                    }
                    if (pressedCount >= 2) {
                      event.changes.forEach { it.consume() }
                    }
                  } else if (pressedCount >= 2) {
                    event.changes.forEach { it.consume() }
                  }
                }
                if (event.changes.none { it.pressed }) {
                  if (maxPointers == 2 && firstTwoFingerMs > 0L) {
                    val durMs = SystemClock.elapsedRealtime() - firstTwoFingerMs
                    if (TwoFingerTapHelper.isValidTap(maxPointers, durMs, totalMovePx, maxZoomDelta)) {
                      if (!isAudioOnly) {
                        zoomScale = startScale
                        panOffsetX = startPanX
                        panOffsetY = startPanY
                      }
                      UnifiedPlayerEngine.togglePlayPause()
                    }
                  }
                  break
                }
              }
            }
          }
          .pointerInput(isAudioOnly, hasError) {
            if (hasError) return@pointerInput
            detectDragGestures(
              onDragStart = { offset ->
                gestureIgnored =
                  latestIsControlsLocked ||
                    latestIsSpeedBoostActive ||
                    zoomScale > 1.02f ||
                    !PlayerGestureHelper.isInsideGestureZone(offset.y, size.height.toFloat())
                if (gestureIgnored) {
                  gestureMode = PlayerGestureMode.NONE
                  return@detectDragGestures
                }
                gestureStartX = offset.x
                gestureTotalX = 0f
                gestureTotalY = 0f
                gestureMode = PlayerGestureMode.NONE
                val livePosMs =
                  UnifiedPlayerEngine.exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L)
                    ?: latestCurrentPositionMs
                gestureStartPosMs = livePosMs
                gestureSeekTargetMs = livePosMs
              },
              onDrag = { change, dragAmount ->
                if (latestIsSpeedBoostActive || gestureIgnored) return@detectDragGestures
                gestureTotalX += dragAmount.x
                gestureTotalY += dragAmount.y
                if (gestureMode == PlayerGestureMode.NONE) {
                  val gs = latestGestureSettings
                  val candidate =
                    PlayerGestureHelper.classifyGesture(
                      dragX = gestureTotalX,
                      dragY = gestureTotalY,
                      startX = gestureStartX,
                      surfaceWidthPx = size.width.toFloat(),
                      allowBrightness = !isAudioOnly && gs.brightnessSwipeEnabled,
                    )
                  val allowed =
                    when (candidate) {
                      PlayerGestureMode.BRIGHTNESS_LEFT -> gs.brightnessSwipeEnabled
                      PlayerGestureMode.VOLUME_RIGHT -> gs.volumeSwipeEnabled
                      PlayerGestureMode.SEEK_HORIZONTAL -> gs.seekSwipeEnabled
                      PlayerGestureMode.NONE -> false
                    }
                  if (!allowed && candidate != PlayerGestureMode.NONE) {
                    gestureIgnored = true
                    return@detectDragGestures
                  }
                  gestureMode = candidate
                  when (gestureMode) {
                    PlayerGestureMode.BRIGHTNESS_LEFT -> gestureStartLevel = readCurrentBrightnessLevel()
                    PlayerGestureMode.VOLUME_RIGHT -> gestureStartLevel = readCurrentVolumeLevel()
                    PlayerGestureMode.SEEK_HORIZONTAL -> isSeeking = true
                    PlayerGestureMode.NONE -> Unit
                  }
                }
                change.consume()
                when (gestureMode) {
                  PlayerGestureMode.SEEK_HORIZONTAL -> {
                    val dur =
                      UnifiedPlayerEngine.exoPlayerFlow.value?.duration?.coerceAtLeast(0L)?.takeIf { it > 0L }
                        ?: latestDurationMs
                    val delta = PlayerGestureHelper.computeSeekDeltaMs(gestureTotalX, size.width.toFloat(), dur)
                    val target = PlayerGestureHelper.computeTargetSeekMs(gestureStartPosMs, delta, dur)
                    gestureSeekTargetMs = target
                    seekSliderValue = target.toFloat()
                    gestureSeekPreview = PlayerGestureHelper.formatSeekPreview(target - gestureStartPosMs, target)
                  }
                  PlayerGestureMode.BRIGHTNESS_LEFT -> {
                    val next = PlayerGestureHelper.computeAdjustedLevel(gestureStartLevel, gestureTotalY, size.height.toFloat())
                    applyWindowBrightness(next)
                    gestureLevelPercent = PlayerGestureHelper.toPercent(next)
                  }
                  PlayerGestureMode.VOLUME_RIGHT -> {
                    val next = PlayerGestureHelper.computeAdjustedLevel(gestureStartLevel, gestureTotalY, size.height.toFloat())
                    applyMediaVolume(next)
                    gestureLevelPercent = PlayerGestureHelper.toPercent(next)
                  }
                  PlayerGestureMode.NONE -> Unit
                }
              },
              onDragEnd = {
                if (gestureMode == PlayerGestureMode.SEEK_HORIZONTAL) {
                  UnifiedPlayerEngine.seekTo(gestureSeekTargetMs)
                  isSeeking = false
                }
                gestureIgnored = false
                gestureMode = PlayerGestureMode.NONE
              },
              onDragCancel = {
                if (gestureMode == PlayerGestureMode.SEEK_HORIZONTAL) {
                  isSeeking = false
                }
                gestureIgnored = false
                gestureMode = PlayerGestureMode.NONE
              },
            )
          },
    ) {
      if (isAudioOnly) {
        PlayerAudioOnlySurface(
          fileName = currentItem.fileName,
          artworkBitmap = audioArtworkBitmap,
          modifier = Modifier.align(Alignment.Center),
        )
      } else {
        val latestExoPlayer by rememberUpdatedState(activeExoPlayer)
        AndroidView(
          factory = { ctx ->
            (android.view.LayoutInflater.from(ctx)
              .inflate(R.layout.in_app_player_view, null, false) as PlayerView).apply {
              player = latestExoPlayer
              useController = false
              this.resizeMode = resizeMode
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
          },
          update = { view ->
            val needSurfaceRebind = lastSurfaceRebindTickRef[0] != engineState.surfaceRebindTick
            if (needSurfaceRebind) {
              lastSurfaceRebindTickRef[0] = engineState.surfaceRebindTick
              pendingRebindRunnableRef[0]?.let { view.removeCallbacks(it) }
              if (view.player === latestExoPlayer && view.isAttachedToWindow) {
                // Rebind an existing PlayerView whose TextureView surface was reclaimed across ON_STOP.
                view.player = null
                val r = Runnable {
                  if (view.isAttachedToWindow && view.player !== latestExoPlayer) {
                    view.player = latestExoPlayer
                    val target = latestExoPlayer
                    if (
                      target != null &&
                        !latestIsSeeking &&
                        !target.isPlaying &&
                        target.playbackState == Player.STATE_READY &&
                        UnifiedPlayerEngine.consumeNeedsPausedFrameRefresh()
                    ) {
                      target.seekTo(target.currentPosition)
                    }
                  }
                }
                pendingRebindRunnableRef[0] = r
                view.post(r)
              } else {
                // Brand-new PlayerView or swapped ExoPlayer: attach directly to avoid flashing black shutter.
                view.player = latestExoPlayer
              }
            } else if (view.player !== activeExoPlayer) {
              view.player = activeExoPlayer
            }
            val targetResize = if (isInPipMode) AspectRatioFrameLayout.RESIZE_MODE_FIT else resizeMode
            if (view.resizeMode != targetResize) view.resizeMode = targetResize
            view.keepScreenOn = isPlaying && !isAudioOnly && !hasError
            view.subtitleView?.let { sv ->
              sv.setFractionalTextSize(subtitleFontSize.fractionalSize)
              sv.setApplyEmbeddedStyles(false)
              sv.setStyle(SubtitleStyleHelper.buildCaptionStyleCompat(subtitleStyle))
              sv.setBottomPaddingFraction(SubtitleStyleHelper.toBottomPaddingFraction(subtitleStyle))
            }
          },
          onRelease = { view ->
            pendingRebindRunnableRef[0]?.let { view.removeCallbacks(it) }
            pendingRebindRunnableRef[0] = null
            view.player = null
          },
          modifier =
            Modifier
              .fillMaxSize()
              .onGloballyPositioned { coords ->
                if (!isInPipMode) {
                  val b = coords.boundsInWindow()
                  val next = android.graphics.Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                  if (!next.isEmpty && next != videoContainerRect) {
                    videoContainerRect = next
                  }
                }
              }
              .graphicsLayer {
                val activeScale = if (isInPipMode) 1f else zoomScale
                scaleX = activeScale
                scaleY = activeScale
                translationX = if (isInPipMode) 0f else panOffsetX
                translationY = if (isInPipMode) 0f else panOffsetY
              },
        )
      }

      if (isInPipMode && !isAudioOnly && !hasError && durationMs > 0L) {
        PlayerPipProgressBar(
          currentPositionMs = currentPositionMs,
          durationMs = durationMs,
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }

      if (!isInPipMode && !isAudioOnly && !hasError && secondarySubtitleText != null) {
        DualSubtitleOverlay(
          text = secondarySubtitleText,
          position = dualSubtitlePosition,
          fontSize = subtitleFontSize,
          controlsVisible = controlsVisible,
          subtitleStyle = subtitleStyle,
          modifier =
            Modifier.align(
              if (dualSubtitlePosition == DualSubtitlePosition.TOP) Alignment.TopCenter else Alignment.BottomCenter,
            ),
        )
      }

      if (!isInPipMode) {
        PlayerDoubleTapOverlay(
          isLeft = if (doubleTapSideLeft == true) true else null,
          totalSeconds = doubleTapTotalSec,
          modifier = Modifier.align(Alignment.CenterStart),
        )
        PlayerDoubleTapOverlay(
          isLeft = if (doubleTapSideLeft == false) false else null,
          totalSeconds = doubleTapTotalSec,
          modifier = Modifier.align(Alignment.CenterEnd),
        )
        PlayerPlayPauseFlash(
          playPauseFlashIsPlaying = playPauseFlashIsPlaying,
          visible = playPauseFlashIsPlaying != null && !hasError,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      if (!isAudioOnly && zoomScale > 1.05f && !isInPipMode && !isControlsLocked) {
        PlayerZoomResetPill(
          zoomScale = zoomScale,
          controlsVisible = controlsVisible,
          onReset = {
            zoomScale = 1f
            panOffsetX = 0f
            panOffsetY = 0f
          },
          modifier = Modifier.align(Alignment.TopCenter),
        )
      }

      if (hasError && !isInPipMode) {
        PlayerErrorOverlay(
          errorCategory = errorCategory,
          errorCodeName = errorCodeName,
          lastErrorCode = lastErrorCode,
          preferSoftwareDecoder = preferSoftwareDecoder,
          onRetry = {
            UnifiedPlayerEngine.retryCurrentItem(currentPositionMs.coerceAtLeast(lastErrorPositionMs))
          },
          onOpenExternal = {
            dismissPlayer()
            onOpenExternal()
          },
          onToggleDecoderMode = {
            UnifiedPlayerEngine.toggleDecoderMode(currentPositionMs.coerceAtLeast(lastErrorPositionMs))
          },
          modifier = Modifier.align(Alignment.Center),
        )
      }

      if (!isInPipMode) {
        seekHintText?.let { hint ->
          PlayerSeekHintBadge(
            text = hint,
            modifier = Modifier.align(Alignment.Center),
          )
        }
      }

      PlayerUnlockPill(
        visible = isControlsLocked && unlockHintVisible && !hasError && !isInPipMode,
        onUnlock = {
          isControlsLocked = false
          unlockHintVisible = false
          controlsVisible = true
        },
        modifier = Modifier.align(Alignment.CenterStart),
      )

      val isLandscapeOverlay = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
      AnimatedVisibility(
        visible = controlsVisible && !isControlsLocked && !hasError && !isInPipMode,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        PlayerControlsOverlay(
          state =
            PlayerControlsOverlayState(
              title = currentItem.fileName,
              contentUri = currentItem.contentUri,
              isAudioOnly = isAudioOnly,
              isStream = StreamPlaybackHelper.isStreamItemId(currentItem.id),
              isPlaying = isPlaying,
              isBuffering = isBuffering,
              isMuted = isMuted,
              playbackSpeed = playbackSpeed,
              repeatCycle = repeatCycle,
              shuffleEnabled = shuffleEnabled,
              backgroundVideoAudioEnabled = backgroundVideoAudioEnabled,
              pipControlMode = pipControlMode,
              currentPositionMs = currentPositionMs,
              durationMs = durationMs,
              isSeeking = isSeeking,
              seekSliderValue = seekSliderValue,
              playlistSize = currentPlaylist.size,
              currentIndex = currentIndex,
              playCount = playCounts[itemKey] ?: 0,
              canPrev = prevIdx != null,
              canNext = nextIdx != null,
              canOpenPlaylist = currentPlaylist.size > 1 || recentExternals.isNotEmpty(),
              canShowTracks = !isAudioOnly || audioTrackItems.size > 1 || subtitleTrackItems.isNotEmpty(),
              tracksHighlighted = subtitleTrackItems.isNotEmpty() || externalSubtitle != null || dualSubtitleSource != null || audioTrackItems.size > 1,
              canCast = isLocalCastable,
              isCasting = activeCastDevice != null,
              canRotate = !isAudioOnly && activity != null,
              canTogglePipMode = !isAudioOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
              canEnterPip = !isAudioOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null,
              canCutRange = !isAudioOnly && onCutRange != null,
              hasOpenDeviceFile = onOpenDeviceFile != null,
              quickChipsExpanded = quickChipsExpanded,
              showTopOverflowMenu = showTopOverflowMenu,
              sleepTimerRemainingSec = sleepTimerRemainingSec,
              volumeBoostPercent = volumeBoostPercent,
              equalizerEnabled = equalizerSettings.enabled,
              seekStepSeconds = seekStepSeconds,
              showGestureBrightnessHint = gestureSettings.brightnessSwipeEnabled,
              showGestureSeekHint = gestureSettings.seekSwipeEnabled,
              showGestureVolumeHint = gestureSettings.volumeSwipeEnabled,
              bookmarkPositionsMs = bookmarks.map { it.positionMs },
              markAMs = markAMs,
              markBMs = markBMs,
            ),
          callbacks =
            PlayerControlsOverlayCallbacks(
              onDismiss = dismissPlayer,
              onOpenPlaylist = { showPlaylistSheet = true },
              onOpenTracks = { showTracksDialog = true },
              onOpenTvCast = { showTvCastDialog = true },
              onCycleResizeMode = {
                val nextMode =
                  when (resizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                  }
                resizeMode = nextMode
                prefsStore.saveResizeModeCode(PlaybackPreferencesStore.frameModeToResizeCode(nextMode))
                seekHintText =
                  when (nextMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> resizeZoomText
                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> resizeFillText
                    else -> resizeFitText
                  }
              },
              onShowTopOverflowMenuChange = { showTopOverflowMenu = it },
              onOpenSleepTimer = { showSleepTimerDialog = true },
              onOpenVolumeBoost = { showVolumeBoostDialog = true },
              onOpenBookmarks = { showBookmarksDialog = true },
              onToggleBackgroundAudio = {
                val next = !backgroundVideoAudioEnabled
                UnifiedPlayerEngine.setBackgroundVideoAudioEnabled(next)
                Toast.makeText(
                  context,
                  context.getString(
                    if (next) R.string.player_background_audio_on else R.string.player_background_audio_off,
                  ),
                  Toast.LENGTH_SHORT,
                ).show()
              },
              onCyclePipControlMode = {
                val nextMode = pipControlMode.next()
                pipControlMode = nextMode
                prefsStore.savePipControlMode(nextMode)
              },
              onCycleSeekStep = {
                val nextStep = SeekStepHelper.nextStepSeconds(seekStepSeconds)
                seekStepSeconds = nextStep
                prefsStore.saveSeekStepSeconds(nextStep)
              },
              onStepFrameBackward = {
                UnifiedPlayerEngine.stepFrame(forward = false)
                seekHintText = framePrevLabel
              },
              onStepFrameForward = {
                UnifiedPlayerEngine.stepFrame(forward = true)
                seekHintText = frameNextLabel
              },
              onOpenDeviceFile = { onOpenDeviceFile?.invoke() },
              onOpenBehaviorSettings = { showBehaviorDialog = true },
              onOpenMediaStats = { showMediaStatsDialog = true },
              onOpenSubtitleDownload = { showSubtitleDownloadDialog = true },
              onShare = onShare,
              onOpenExternal = {
                stopAndDismissPlayer()
                onOpenExternal()
              },
              onToggleRotate = {
                if (activity != null) {
                  activity.requestedOrientation =
                    SmartRotationHelper.resolveToggleTarget(
                      isCurrentlyLandscape = isLandscapeOverlay,
                      videoWidth = engineState.videoWidth,
                      videoHeight = engineState.videoHeight,
                      smartRotationEnabled = gestureSettings.smartRotationEnabled,
                      alreadyAutoAligned = false,
                    )
                }
              },
              onLockControls = {
                isControlsLocked = true
                controlsVisible = false
                unlockHintVisible = true
                showTopOverflowMenu = false
              },
              onToggleMute = { UnifiedPlayerEngine.toggleMute() },
              onOpenSpeedDialog = { showSpeedDialog = true },
              onToggleQuickChips = { quickChipsExpanded = !quickChipsExpanded },
              onCycleRepeat = { UnifiedPlayerEngine.setRepeatCycle(repeatCycle.next()) },
              onToggleShuffle = { UnifiedPlayerEngine.setShuffleEnabled(!shuffleEnabled) },
              onOpenAbCut = { showAbCutDialog = true },
              onTogglePlayPause = {
                if (activeExoPlayer != null) suppressNextPlayPauseFlash = true
                UnifiedPlayerEngine.togglePlayPause()
              },
              onCaptureScreenshot = {
                if (!isCapturingScreenshot) {
                  isCapturingScreenshot = true
                  val pos = currentPositionMs
                  coroutineScope.launch {
                    val res =
                      PlayerScreenshotHelper.captureAndSaveFrame(
                        context = context,
                        contentUri = currentItem.contentUri,
                        positionMs = pos,
                        sourceFileName = currentItem.fileName,
                      )
                    isCapturingScreenshot = false
                    seekHintText = if (res.isSuccess) screenshotSavedText else screenshotFailedText
                  }
                }
              },
              onSeekChange = { next ->
                isSeeking = true
                seekSliderValue = next
              },
              onSeekFinished = {
                val target = seekSliderValue.toLong()
                UnifiedPlayerEngine.seekTo(target)
                isSeeking = false
              },
              onSelectPrevious = {
                prevIdx?.let {
                  val target = currentPlaylist[it]
                  UnifiedPlayerEngine.selectItem(target)
                  onSelectItem(target)
                }
              },
              onSelectNext = {
                nextIdx?.let {
                  val target = currentPlaylist[it]
                  UnifiedPlayerEngine.selectItem(target)
                  onSelectItem(target)
                }
              },
              onEnterPip = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                  val vw = engineState.videoWidth
                  val vh = engineState.videoHeight
                  val params =
                    PlayerPipActionsHelper.buildPipParams(
                      context = context,
                      activity = activity,
                      title = currentItem.fileName,
                      videoWidth = vw,
                      videoHeight = vh,
                      isPlaying = isPlaying,
                      isMuted = isMuted,
                      hasPlaylist = currentPlaylist.size > 1,
                      canPrev = prevIdx != null,
                      canNext = nextIdx != null,
                      preferredMode = pipControlMode,
                      autoEnterEnabled = shouldAutoEnterPip,
                      sourceRectHint = computePipSourceRect(vw, vh),
                    )
                  runCatching { activity.enterPictureInPictureMode(params) }
                }
              },
            ),
          isLandscapeOverlay = isLandscapeOverlay,
        )
      }

      PlayerSpeedBoostBadge(
        visible = isSpeedBoostActive && !hasError,
        controlsVisible = controlsVisible,
        isLandscapeOverlay = isLandscapeOverlay,
        modifier = Modifier.align(Alignment.TopCenter),
      )

      val skipAction =
        SeriesPlaybackHelper.resolveSkipAction(
          chapters = engineState.chapters,
          positionMs = currentPositionMs,
          durationMs = durationMs,
          isSeries = engineState.currentSeriesKey != null,
          isAudioOnly = isAudioOnly,
          isStream = StreamPlaybackHelper.isStreamItemId(currentItem.id),
          skipOpeningSec = engineState.skipOpeningSec,
          dismissedForItem = dismissedSkipForKey == itemKey,
        )

      PlayerSkipOpeningPill(
        visible = skipAction != null && !isControlsLocked && !hasError && !isInPipMode && undoSkipState == null,
        skipAction = skipAction,
        controlsVisible = controlsVisible,
        isLandscapeOverlay = isLandscapeOverlay,
        onSkip = { action: SkipOpeningAction ->
          val prevPos = currentPositionMs
          UnifiedPlayerEngine.seekTo(action.targetMs)
          if (!action.isExactChapter) {
            dismissedSkipForKey = itemKey
            undoSkipState = prevPos to (action.jumpDeltaMs / 1000L).toInt()
          }
        },
        onLongPress = {
          if (engineState.currentSeriesKey != null) {
            showSkipIntervalDialog = true
          }
        },
        modifier = Modifier.align(Alignment.BottomEnd),
      )

      PlayerUndoSkipPill(
        visible = undoSkipState != null && !hasError && !isInPipMode,
        undoSkipState = undoSkipState,
        controlsVisible = controlsVisible,
        isLandscapeOverlay = isLandscapeOverlay,
        onUndo = { prevPos ->
          UnifiedPlayerEngine.seekTo(prevPos)
          undoSkipState = null
        },
        modifier = Modifier.align(Alignment.BottomEnd),
      )

      if (showSkipIntervalDialog) {
        PlayerSkipIntervalDialog(
          currentSkipOpeningSec = engineState.skipOpeningSec,
          onSelectSeconds = { sec ->
            UnifiedPlayerEngine.setSkipOpeningSecondsForCurrentSeries(sec)
            showSkipIntervalDialog = false
          },
          onDismiss = { showSkipIntervalDialog = false },
        )
      }

      PlayerResumedBanner(
        visible = resumedFromMs != null && !hasError,
        resumedFromMs = resumedFromMs,
        controlsVisible = controlsVisible,
        isLandscapeOverlay = isLandscapeOverlay,
        onStartOver = { UnifiedPlayerEngine.startOverFromBeginning() },
        modifier = Modifier.align(Alignment.BottomCenter),
      )

      if (gestureMode != PlayerGestureMode.NONE) {
        PlayerGestureHud(
          mode = gestureMode,
          levelPercent = gestureLevelPercent,
          seekPreviewText = gestureSeekPreview,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      PlayerDialogModalsHost(
        showTracksDialog = showTracksDialog,
        showPlaylistSheet = showPlaylistSheet,
        showAbCutDialog = showAbCutDialog,
        showVolumeBoostDialog = showVolumeBoostDialog,
        showBookmarksDialog = showBookmarksDialog,
        showSleepTimerDialog = showSleepTimerDialog,
        showSpeedDialog = showSpeedDialog,
        currentItem = currentItem,
        currentPlaylist = currentPlaylist,
        playCounts = playCounts,
        recentExternals = recentExternals,
        audioTrackItems = audioTrackItems,
        subtitleTrackItems = subtitleTrackItems,
        subtitlesDisabled = subtitlesDisabled,
        subtitleFontSize = subtitleFontSize,
        subtitleStyle = subtitleStyle,
        externalSubtitleName = externalSubtitle?.displayName,
        subtitleOffsetMs = subtitleOffsetMs,
        dualSubtitleSource = dualSubtitleSource,
        dualSubtitlePosition = dualSubtitlePosition,
        dualSubtitleOffsetMs = dualSubtitleOffsetMs,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        markAMs = markAMs,
        markBMs = markBMs,
        abLoopEnabled = abLoopEnabled,
        volumeBoostPercent = volumeBoostPercent,
        equalizerSettings = equalizerSettings,
        equalizerBands = equalizerBands,
        equalizerSupported = equalizerSupported,
        bookmarks = bookmarks,
        sleepTimerRemainingSec = sleepTimerRemainingSec,
        playbackSpeed = playbackSpeed,
        onSelectItem = onSelectItem,
        onOpenDeviceFile = onOpenDeviceFile,
        onClearRecentExternals = {
          prefsStore.clearRecentExternals()
          recentExternals = emptyList()
        },
        onSubtitleFontSizeChange = { nextSize ->
          subtitleFontSize = nextSize
          prefsStore.saveSubtitleFontSize(nextSize)
        },
        onSubtitleStyleChange = { nextStyle ->
          subtitleStyle = nextStyle
          prefsStore.saveSubtitleStyle(nextStyle)
        },
        onLoadExternalSubtitle = {
          openSubtitleLauncher.launch(
            arrayOf(
              "application/x-subrip",
              "text/vtt",
              "text/x-ssa",
              "text/plain",
              "application/octet-stream",
              "*/*",
            ),
          )
        },
        onOpenOnlineSubtitleSearch = { showOnlineSubtitleDialog = true },
        onOpenOfflineSubtitleGenerator = { showOfflineSubtitleDialog = true },
        onSelectDualSubtitle = { nextSource ->
          dualSubtitleSource = nextSource
          dualSubtitleOffsetMs = 0L
        },
        onLoadExternalDualSubtitle = {
          openDualSubtitleLauncher.launch(
            arrayOf(
              "application/x-subrip",
              "text/vtt",
              "text/x-ssa",
              "text/plain",
              "application/octet-stream",
              "*/*",
            ),
          )
        },
        onDualSubtitlePositionChange = { nextPos -> dualSubtitlePosition = nextPos },
        onDualSubtitleOffsetChange = { nextOffset -> dualSubtitleOffsetMs = nextOffset },
        onCutRange = onCutRange,
        onCutStartedHint = { seekHintText = abStartedText },
        onAddBookmark = { posMs, label ->
          val updated = VideoBookmarkHelper.addBookmark(bookmarks, posMs, label)
          bookmarks = updated
          prefsStore.saveBookmarks(itemKey, updated)
        },
        onDeleteBookmark = { bm ->
          val updated = VideoBookmarkHelper.removeBookmark(bookmarks, bm.id)
          bookmarks = updated
          prefsStore.saveBookmarks(itemKey, updated)
        },
        onSelectSleepTimerMinutes = { minutes ->
          UnifiedPlayerEngine.setSleepTimerMinutes(minutes)
          sleepTimerRemainingSec = minutes?.let { it * 60 }
        },
        onDismissTracks = { showTracksDialog = false },
        onDismissPlaylist = { showPlaylistSheet = false },
        onDismissAbCut = { showAbCutDialog = false },
        onDismissVolumeBoost = { showVolumeBoostDialog = false },
        onDismissBookmarks = { showBookmarksDialog = false },
        onDismissSleepTimer = { showSleepTimerDialog = false },
        onDismissSpeed = { showSpeedDialog = false },
      )

      if (showOnlineSubtitleDialog) {
        PlayerOnlineSubtitleDialog(
          videoFileName = currentItem.fileName,
          initialApiKey = remember { prefsStore.loadOpenSubtitlesApiKey() },
          initialLanguage = remember { prefsStore.loadOnlineSubtitleLang() },
          onSaveApiKey = { key -> prefsStore.saveOpenSubtitlesApiKey(key) },
          onSaveLanguage = { lang -> prefsStore.saveOnlineSubtitleLang(lang) },
          onApplyPrimary = { uri, displayName ->
            val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
            UnifiedPlayerEngine.loadExternalSubtitle(uri, displayName, mime)
          },
          onApplyDual = { uri, displayName ->
            dualSubtitleSource = DualSubtitleSource.ExternalFile(uri, displayName)
            dualSubtitleOffsetMs = 0L
          },
          onDismiss = { showOnlineSubtitleDialog = false },
        )
      }

      if (showOfflineSubtitleDialog) {
        PlayerOfflineSubtitleDialog(
          contentUri = currentItem.contentUri,
          videoFileName = currentItem.fileName,
          onApplyPrimary = { uri, displayName ->
            val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
            UnifiedPlayerEngine.loadExternalSubtitle(uri, displayName, mime)
          },
          onApplyDual = { uri, displayName ->
            dualSubtitleSource = DualSubtitleSource.ExternalFile(uri, displayName)
            dualSubtitleOffsetMs = 0L
          },
          onDismiss = { showOfflineSubtitleDialog = false },
        )
      }

      if (showBehaviorDialog) {
        PlayerBehaviorDialog(
          gestureSettings = gestureSettings,
          autoPauseSettings = autoPauseSettings,
          onGestureSettingsChange = { next ->
            gestureSettings = next
            prefsStore.saveGestureSettings(next)
          },
          onAutoPauseSettingsChange = { next ->
            UnifiedPlayerEngine.setAutoPauseSettings(next)
          },
          onDismiss = { showBehaviorDialog = false },
        )
      }

      if (showMediaStatsDialog) {
        PlayerMediaStatsDialog(
          onReadStats = { UnifiedPlayerEngine.readMediaStatsSnapshot() },
          onDismiss = { showMediaStatsDialog = false },
        )
      }

      if (showSubtitleDownloadDialog) {
        val defaultUrl =
          if (currentItem.contentUri.startsWith("http", ignoreCase = true)) {
            currentItem.contentUri
          } else {
            ""
          }
        PlayerSubtitleDownloadDialog(
          initialUrl = defaultUrl,
          onApplyPrimary = { uri, displayName ->
            val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
            UnifiedPlayerEngine.loadExternalSubtitle(uri, displayName, mime)
          },
          onApplyDual = { uri, displayName ->
            dualSubtitleSource = DualSubtitleSource.ExternalFile(uri, displayName)
            dualSubtitleOffsetMs = 0L
          },
          onDismiss = { showSubtitleDownloadDialog = false },
        )
      }

      if (showTvCastDialog) {
        val castingSameItem = castState.isActive && castState.itemId == currentItem.id
        PlayerTvCastDialog(
          title = if (castState.isActive && !castingSameItem) castState.title else currentItem.fileName,
          browserUrl = castState.browserUrl,
          activeDevice = activeCastDevice,
          currentPositionMs = if (castState.isActive) castState.positionMs else currentPositionMs,
          serverStarting = castState.serverStarting,
          serverError = castState.serverError,
          onStartCasting = { device ->
            coroutineScope.launch {
              val ok =
                TvCastSessionManager.startCasting(
                  context = context,
                  device = device,
                  item = currentItem,
                  isAudio = isAudioOnly,
                  startPositionMs = currentPositionMs,
                  durationMs = durationMs,
                  subtitleUri = externalSubtitle?.uri,
                  subtitleName = externalSubtitle?.displayName,
                )
              if (ok) {
                UnifiedPlayerEngine.pause()
              } else {
                Toast.makeText(context, castFailedMsg, Toast.LENGTH_SHORT).show()
              }
            }
          },
          onStopCasting = {
            TvCastSessionManager.stopCasting()
          },
          onDismiss = { showTvCastDialog = false },
        )
      }
    }
  }
}

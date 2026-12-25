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

@OptIn(UnstableApi::class)
@Composable
fun InAppMediaPlayerDialog(
  item: DownloadedItem,
  playlist: List<DownloadedItem> = listOf(item),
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
  var pipControlMode by remember { mutableStateOf(initialSettings.pipControlMode) }
  var isInPipMode by remember { mutableStateOf(false) }
  var closedFromPip by remember { mutableStateOf(false) }
  var videoContainerRect by remember { mutableStateOf<android.graphics.Rect?>(null) }
  var lastSurfaceRebindTick by remember { mutableLongStateOf(engineState.surfaceRebindTick) }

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
  var showPlaylistSheet by remember { mutableStateOf(false) }
  var showTopOverflowMenu by remember { mutableStateOf(false) }
  var quickChipsExpanded by remember { mutableStateOf(false) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showAbCutDialog by remember { mutableStateOf(false) }
  var showVolumeBoostDialog by remember { mutableStateOf(false) }
  var showBookmarksDialog by remember { mutableStateOf(false) }
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffsetX by remember { mutableFloatStateOf(0f) }
  var panOffsetY by remember { mutableFloatStateOf(0f) }
  var bookmarks by remember(itemKey) { mutableStateOf(prefsStore.loadBookmarks(itemKey)) }
  val doubleTapTracker = remember { PlayerDoubleTapTracker() }
  var doubleTapSideLeft by remember { mutableStateOf<Boolean?>(null) }
  var doubleTapTotalSec by remember { mutableIntStateOf(0) }
  var doubleTapTick by remember { mutableIntStateOf(0) }
  var playPauseFlashIsPlaying by remember { mutableStateOf<Boolean?>(null) }
  var playPauseFlashTick by remember { mutableIntStateOf(0) }
  var lastObservedIsPlaying by remember(itemKey) { mutableStateOf<Boolean?>(null) }
  var suppressNextPlayPauseFlash by remember { mutableStateOf(false) }
  var subtitleFontSize by remember { mutableStateOf(initialSettings.subtitleFontSize) }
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

  val dismissPlayer: () -> Unit = {
    UnifiedPlayerEngine.stopPlaybackAndClear(clientToken)
    onDismiss()
  }
  val latestDismissPlayer by rememberUpdatedState(dismissPlayer)

  // Reset local zoom/pan and flash suppression when switching items.
  LaunchedEffect(itemKey) {
    zoomScale = 1f
    panOffsetX = 0f
    panOffsetY = 0f
    suppressNextPlayPauseFlash = false
    recentExternals = prefsStore.loadRecentExternals()
  }

  // Open or seamlessly re-attach to the service-owned ExoPlayer whenever the requested item changes.
  LaunchedEffect(item.id, item.contentUri, clientToken, isStandaloneActivity) {
    val startIdx = playlist.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    UnifiedPlayerEngine.openPlaylist(
      context = context,
      clientToken = clientToken,
      playlist = playlist,
      startIndex = startIdx,
      returnToStandalonePlayer = isStandaloneActivity,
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

  val latestIsSpeedBoostActive by rememberUpdatedState(isSpeedBoostActive)
  val latestIsControlsLocked by rememberUpdatedState(isControlsLocked)
  val latestHasError by rememberUpdatedState(hasError)
  val latestPrevIdx by rememberUpdatedState(prevIdx)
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
              PlayerPipActionsHelper.CMD_REWIND_10 -> UnifiedPlayerEngine.seekBy(-10_000L)
              PlayerPipActionsHelper.CMD_TOGGLE_PLAY -> UnifiedPlayerEngine.togglePlayPause()
              PlayerPipActionsHelper.CMD_FORWARD_10 -> UnifiedPlayerEngine.seekBy(10_000L)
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
      showBookmarksDialog
  LaunchedEffect(controlsVisible, isPlaying, isAudioOnly, hasError, isSeeking, anyModalOpen) {
    if (controlsVisible && isPlaying && !isAudioOnly && !hasError && !isSeeking && !anyModalOpen) {
      delay(3_500L)
      controlsVisible = false
    }
  }

  // Auto-hide floating unlock pill shortly after tapping a locked screen.
  LaunchedEffect(unlockHintVisible, isControlsLocked) {
    if (isControlsLocked && unlockHintVisible) {
      delay(3_000L)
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
                if (!PlayerGestureHelper.isInsideGestureZone(offset.y, size.height.toFloat())) return@detectTapGestures
                val isLeft = offset.x < size.width / 2f
                val tapRes = doubleTapTracker.registerTap(isLeft = isLeft, nowMs = SystemClock.elapsedRealtime())
                val delta = if (isLeft) -10_000L else 10_000L
                UnifiedPlayerEngine.seekBy(delta)
                doubleTapSideLeft = tapRes.isLeft
                doubleTapTotalSec = tapRes.totalSeconds
                doubleTapTick++
              },
              onLongPress = {
                if (!latestHasError && !latestIsControlsLocked) {
                  isSpeedBoostActive = true
                  UnifiedPlayerEngine.setTempSpeedBoost(true)
                }
              },
              onPress = {
                try {
                  tryAwaitRelease()
                } finally {
                  if (isSpeedBoostActive) {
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
                if (pressedCount >= 2 || (!isAudioOnly && zoomScale > 1.02f && pressedCount == 1)) {
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  totalMovePx += panChange.getDistance()
                  maxZoomDelta = maxOf(maxZoomDelta, abs(zoomChange - 1f))
                  if (!isAudioOnly && (zoomChange != 1f || zoomScale > 1.02f)) {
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
                gestureStartPosMs = currentPositionMs
                gestureSeekTargetMs = gestureStartPosMs
              },
              onDrag = { change, dragAmount ->
                if (latestIsSpeedBoostActive || gestureIgnored) return@detectDragGestures
                gestureTotalX += dragAmount.x
                gestureTotalY += dragAmount.y
                if (gestureMode == PlayerGestureMode.NONE) {
                  gestureMode =
                    PlayerGestureHelper.classifyGesture(
                      dragX = gestureTotalX,
                      dragY = gestureTotalY,
                      startX = gestureStartX,
                      surfaceWidthPx = size.width.toFloat(),
                      allowBrightness = !isAudioOnly,
                    )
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
                    val dur = durationMs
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
        Column(
          modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          val art = audioArtworkBitmap
          if (art != null) {
            Image(
              bitmap = art.asImageBitmap(),
              contentDescription = currentItem.fileName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(200.dp).clip(RoundedCornerShape(22.dp)),
            )
          } else {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
              shape = RoundedCornerShape(22.dp),
              modifier = Modifier.size(160.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.MusicNote,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(64.dp),
                )
              }
            }
          }
          Text(
            text = currentItem.fileName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      } else {
        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              player = activeExoPlayer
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
            val needSurfaceRebind = lastSurfaceRebindTick != engineState.surfaceRebindTick
            if (needSurfaceRebind) {
              lastSurfaceRebindTick = engineState.surfaceRebindTick
              view.player = null
            }
            if (view.player !== activeExoPlayer) view.player = activeExoPlayer
            val targetResize = if (isInPipMode) AspectRatioFrameLayout.RESIZE_MODE_FIT else resizeMode
            if (view.resizeMode != targetResize) view.resizeMode = targetResize
            view.keepScreenOn = isPlaying && !isAudioOnly && !hasError
            view.subtitleView?.setFractionalTextSize(subtitleFontSize.fractionalSize)
          },
          onRelease = { view ->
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
        val pipProgress = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .height(2.5.dp)
              .background(Color.White.copy(alpha = 0.28f)),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(pipProgress)
                .height(2.5.dp)
                .background(MaterialTheme.colorScheme.primary),
          )
        }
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
        AnimatedVisibility(
          visible = playPauseFlashIsPlaying != null && !hasError,
          enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.85f, animationSpec = tween(90)),
          exit = fadeOut(tween(180)) + scaleOut(targetScale = 1.08f, animationSpec = tween(180)),
          modifier = Modifier.align(Alignment.Center),
        ) {
          val flashPlaying = playPauseFlashIsPlaying == true
          Surface(
            color = Color.Black.copy(alpha = 0.48f),
            shape = CircleShape,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.size(64.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (flashPlaying) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(36.dp),
              )
            }
          }
        }
      }

      if (!isAudioOnly && zoomScale > 1.05f && !isInPipMode && !isControlsLocked) {
        Surface(
          color = Color.Black.copy(alpha = 0.72f),
          shape = RoundedCornerShape(16.dp),
          onClick = {
            zoomScale = 1f
            panOffsetX = 0f
            panOffsetY = 0f
          },
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .safeDrawingPadding()
              .padding(top = if (controlsVisible) 86.dp else 16.dp),
        ) {
          Text(
            text = stringResource(R.string.player_zoom_reset, String.format(java.util.Locale.US, "%.1fx", zoomScale)),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }

      if (hasError && !isInPipMode) {
        val errorMessage =
          when (errorCategory) {
            PlayerErrorCategory.CODEC_DECODER ->
              stringResource(R.string.player_error_codec, errorCodeName.ifBlank { "CODEC" })
            PlayerErrorCategory.FILE_OR_PERMISSION ->
              stringResource(R.string.player_error_file, errorCodeName.ifBlank { "IO" })
            PlayerErrorCategory.FORMAT_OR_CORRUPTED ->
              stringResource(R.string.player_error_format, errorCodeName.ifBlank { "FORMAT" })
            PlayerErrorCategory.AUDIO_OUTPUT ->
              stringResource(R.string.player_error_audio, errorCodeName.ifBlank { "AUDIO" })
            PlayerErrorCategory.UNKNOWN ->
              stringResource(R.string.player_error_open_external)
          }
        val showDecoderToggle = PlayerErrorHelper.shouldOfferDecoderToggle(errorCategory, lastErrorCode)
        Column(
          modifier =
            Modifier
              .align(Alignment.Center)
              .padding(horizontal = 24.dp)
              .background(Color.Black.copy(alpha = 0.84f), RoundedCornerShape(18.dp))
              .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = errorMessage,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
              UnifiedPlayerEngine.retryCurrentItem(currentPositionMs.coerceAtLeast(lastErrorPositionMs))
            }) {
              Text(stringResource(R.string.player_retry))
            }
            OutlinedButton(onClick = {
              dismissPlayer()
              onOpenExternal()
            }) {
              Text(stringResource(R.string.action_open_external_player), color = Color.White)
            }
          }
          if (showDecoderToggle) {
            OutlinedButton(onClick = {
              UnifiedPlayerEngine.toggleDecoderMode(currentPositionMs.coerceAtLeast(lastErrorPositionMs))
            }) {
              Text(
                text =
                  if (preferSoftwareDecoder) {
                    stringResource(R.string.player_decoder_switch_hardware)
                  } else {
                    stringResource(R.string.player_decoder_switch_software)
                  },
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (!isInPipMode) {
        seekHintText?.let { hint ->
          Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.Center),
          ) {
            Text(
              text = hint,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
          }
        }
      }

      AnimatedVisibility(
        visible = isControlsLocked && unlockHintVisible && !hasError && !isInPipMode,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
          Modifier
            .align(Alignment.CenterStart)
            .safeDrawingPadding()
            .padding(start = 18.dp),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.78f),
          shape = RoundedCornerShape(24.dp),
          onClick = {
            isControlsLocked = false
            unlockHintVisible = false
            controlsVisible = true
          },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.LockOpen,
              contentDescription = stringResource(R.string.player_unlock_controls),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.player_unlock_controls),
              color = Color.White,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      val isLandscapeOverlay = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
      val chipSize = if (isLandscapeOverlay) 32.dp else 38.dp
      val chipIconSize = if (isLandscapeOverlay) 18.dp else 20.dp
      val chipRotateIconSize = if (isLandscapeOverlay) 16.dp else 18.dp
      val chipCornerRadius = if (isLandscapeOverlay) 16.dp else 19.dp
      val chipGap = if (isLandscapeOverlay) 8.dp else 10.dp
      val chevronSize = if (isLandscapeOverlay) 28.dp else 32.dp
      val playCircleSize = if (isLandscapeOverlay) 46.dp else 58.dp
      val playIconSize = if (isLandscapeOverlay) 26.dp else 32.dp
      val navBtnSize = if (isLandscapeOverlay) 38.dp else 46.dp
      val navIconSize = if (isLandscapeOverlay) 26.dp else 32.dp
      val sideBtnSize = if (isLandscapeOverlay) 36.dp else 42.dp
      val sideIconSize = if (isLandscapeOverlay) 21.dp else 24.dp

      AnimatedVisibility(
        visible = controlsVisible && !isControlsLocked && !hasError && !isInPipMode,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Black.copy(alpha = 0.68f),
                      Color.Transparent,
                      Color.Transparent,
                      Color.Black.copy(alpha = 0.78f),
                    ),
                ),
              )
              .safeDrawingPadding(),
        ) {
          // Top bar (row 1): Back, Title, Clock/Battery (landscape), Subtitles, PiP, Playlist, More
          Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
          ) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 6.dp, vertical = if (isLandscapeOverlay) 2.dp else 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = dismissPlayer, modifier = Modifier.size(if (isLandscapeOverlay) 36.dp else 40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close), tint = Color.White)
              }
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .clickable(enabled = currentPlaylist.size > 1 || recentExternals.isNotEmpty()) { showPlaylistSheet = true },
              ) {
                Text(
                  text = currentItem.fileName,
                  color = Color.White,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val currentPlayCount = playCounts[itemKey] ?: 0
                val subtitleMeta =
                  listOfNotNull(
                    if (currentPlaylist.size > 1) "${currentIndex + 1} / ${currentPlaylist.size}" else null,
                    if (currentPlayCount > 1) stringResource(R.string.player_plays_count, currentPlayCount) else null,
                  ).joinToString(" • ")
                if (subtitleMeta.isNotEmpty()) {
                  Text(
                    text = subtitleMeta,
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              if (isLandscapeOverlay && !isAudioOnly) {
                PlayerClockBatteryBadge(modifier = Modifier.padding(end = 4.dp))
              }
              if (!isAudioOnly || audioTrackItems.size > 1 || subtitleTrackItems.isNotEmpty()) {
                IconButton(onClick = { showTracksDialog = true }, modifier = Modifier.size(38.dp)) {
                  Icon(
                    Icons.Default.Subtitles,
                    contentDescription = stringResource(R.string.player_tracks_title),
                    tint = if (subtitleTrackItems.isNotEmpty() || externalSubtitle != null || audioTrackItems.size > 1) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(23.dp),
                  )
                }
              }
              if (!isAudioOnly) {
                IconButton(
                  onClick = {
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
                  modifier = Modifier.size(38.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = stringResource(R.string.player_resize),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                  )
                }
              }
              if (currentPlaylist.size > 1 || recentExternals.isNotEmpty()) {
                IconButton(onClick = { showPlaylistSheet = true }, modifier = Modifier.size(38.dp)) {
                  Icon(
                    Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = stringResource(R.string.player_playlist_title, currentPlaylist.size),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                  )
                }
              }
              Box {
                IconButton(onClick = { showTopOverflowMenu = true }, modifier = Modifier.size(38.dp)) {
                  Icon(
                    Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.action_more),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                  )
                }
                DropdownMenu(
                  expanded = showTopOverflowMenu,
                  onDismissRequest = { showTopOverflowMenu = false },
                ) {
                  if (currentPlaylist.size > 1 || recentExternals.isNotEmpty()) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.player_playlist_title, currentPlaylist.size)) },
                      leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                      onClick = {
                        showTopOverflowMenu = false
                        showPlaylistSheet = true
                      },
                    )
                  }
                  DropdownMenuItem(
                    text = {
                      val left = sleepTimerRemainingSec
                      val label =
                        if (left != null) {
                          "${stringResource(R.string.player_sleep_timer)} (${PlayerTimerAndTrackHelper.formatSleepTimerRemaining(left)})"
                        } else {
                          stringResource(R.string.player_sleep_timer)
                        }
                      Text(label)
                    },
                    leadingIcon = {
                      Icon(
                        Icons.Default.Timer,
                        contentDescription = null,
                        tint = if (sleepTimerRemainingSec != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                      )
                    },
                    onClick = {
                      showTopOverflowMenu = false
                      showSleepTimerDialog = true
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      val label =
                        if (volumeBoostPercent > 100) {
                          "${stringResource(R.string.player_volume_boost)} (${VolumeBoostHelper.formatPercentLabel(volumeBoostPercent)})"
                        } else {
                          stringResource(R.string.player_volume_boost)
                        }
                      Text(label)
                    },
                    leadingIcon = {
                      Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (volumeBoostPercent > 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                      )
                    },
                    onClick = {
                      showTopOverflowMenu = false
                      showVolumeBoostDialog = true
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      val label =
                        if (bookmarks.isNotEmpty()) {
                          "${stringResource(R.string.player_bookmarks_title)} (${bookmarks.size})"
                        } else {
                          stringResource(R.string.player_bookmarks_title)
                        }
                      Text(label)
                    },
                    leadingIcon = {
                      Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = null,
                        tint = if (bookmarks.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                      )
                    },
                    onClick = {
                      showTopOverflowMenu = false
                      showBookmarksDialog = true
                    },
                  )
                  if (!isAudioOnly) {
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
                          tint = if (backgroundVideoAudioEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                      },
                      onClick = {
                        showTopOverflowMenu = false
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
                    )
                  }
                  if (!isAudioOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    DropdownMenuItem(
                      text = {
                        val modeText =
                          when (pipControlMode) {
                            PipControlMode.SEEK -> stringResource(R.string.player_pip_mode_seek)
                            PipControlMode.PLAYLIST -> stringResource(R.string.player_pip_mode_playlist)
                            PipControlMode.MUTE_AND_SKIP -> stringResource(R.string.player_pip_mode_mute)
                          }
                        Text(stringResource(R.string.player_pip_mode_label, modeText))
                      },
                      leadingIcon = {
                        Icon(Icons.Default.PictureInPictureAlt, contentDescription = null)
                      },
                      onClick = {
                        val nextMode = pipControlMode.next()
                        pipControlMode = nextMode
                        prefsStore.savePipControlMode(nextMode)
                      },
                    )
                  }
                  if (onOpenDeviceFile != null) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.player_open_device_file)) },
                      leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                      onClick = {
                        showTopOverflowMenu = false
                        onOpenDeviceFile()
                      },
                    )
                  }
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_share)) },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = {
                      showTopOverflowMenu = false
                      onShare()
                    },
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_open_external_player)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                    onClick = {
                      showTopOverflowMenu = false
                      dismissPlayer()
                      onOpenExternal()
                    },
                  )
                }
              }
            }

            // Row 2: circular quick-action chips (Rotate / Mute / Background / Speed / toggle chevron + animated extras)
            val chipBorderInactive = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
            val chipBorderActive = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = if (isLandscapeOverlay) 0.dp else 2.dp,
                    bottom = if (isLandscapeOverlay) 2.dp else 4.dp,
                  ),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(chipGap),
            ) {
              if (!isAudioOnly && activity != null) {
                Surface(
                  color = Color.White.copy(alpha = 0.14f),
                  shape = CircleShape,
                  border = chipBorderInactive,
                  modifier = Modifier.size(chipSize),
                  onClick = {
                    val isLandscape = activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    activity.requestedOrientation =
                      if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                      } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                      }
                  },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.ScreenRotation,
                      contentDescription = stringResource(R.string.player_rotate),
                      tint = Color.White,
                      modifier = Modifier.size(chipRotateIconSize),
                    )
                  }
                }
              }
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = chipBorderInactive,
                modifier = Modifier.size(chipSize),
                onClick = {
                  isControlsLocked = true
                  controlsVisible = false
                  unlockHintVisible = true
                  showTopOverflowMenu = false
                },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    Icons.Outlined.Lock,
                    contentDescription = stringResource(R.string.player_lock_controls),
                    tint = Color.White,
                    modifier = Modifier.size(chipRotateIconSize),
                  )
                }
              }
              Surface(
                color = if (isMuted) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = if (isMuted) chipBorderActive else chipBorderInactive,
                modifier = Modifier.size(chipSize),
                onClick = {
                  UnifiedPlayerEngine.toggleMute()
                },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.player_mute),
                    tint = Color.White,
                    modifier = Modifier.size(chipIconSize),
                  )
                }
              }
              if (!isAudioOnly) {
                Surface(
                  color = if (backgroundVideoAudioEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                  shape = CircleShape,
                  border = if (backgroundVideoAudioEnabled) chipBorderActive else chipBorderInactive,
                  modifier = Modifier.size(chipSize),
                  onClick = {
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
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Headphones,
                      contentDescription = stringResource(
                        if (backgroundVideoAudioEnabled) R.string.player_background_audio_on else R.string.player_background_audio_off,
                      ),
                      tint = Color.White,
                      modifier = Modifier.size(chipIconSize),
                    )
                  }
                }
              }
              Surface(
                color = if (playbackSpeed != 1f) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = if (playbackSpeed != 1f) chipBorderActive else chipBorderInactive,
                modifier = Modifier.size(chipSize),
                onClick = { showSpeedDialog = true },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = PlayerSpeedHelper.formatSpeedLabel(playbackSpeed).uppercase(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
              // Pinned right after 1X so collapsing stays one tap away without scrolling
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = chipBorderInactive,
                modifier = Modifier.size(chevronSize),
                onClick = { quickChipsExpanded = !quickChipsExpanded },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector =
                      if (quickChipsExpanded) {
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft
                      } else {
                        Icons.AutoMirrored.Filled.KeyboardArrowRight
                      },
                    contentDescription = stringResource(R.string.action_more),
                    tint = Color.White,
                    modifier = Modifier.size(if (isLandscapeOverlay) 16.dp else 18.dp),
                  )
                }
              }
              AnimatedVisibility(
                visible = quickChipsExpanded,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(chipGap),
                ) {
                  Surface(
                    color = if (repeatCycle != RepeatCycle.OFF) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                    shape = CircleShape,
                    border = if (repeatCycle != RepeatCycle.OFF) chipBorderActive else chipBorderInactive,
                    modifier = Modifier.size(chipSize),
                    onClick = {
                      val nextCycle = repeatCycle.next()
                      UnifiedPlayerEngine.setRepeatCycle(nextCycle)
                    },
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = if (repeatCycle == RepeatCycle.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription =
                          when (repeatCycle) {
                            RepeatCycle.OFF -> stringResource(R.string.player_repeat_off)
                            RepeatCycle.ALL -> stringResource(R.string.player_repeat_all)
                            RepeatCycle.ONE -> stringResource(R.string.player_repeat_one)
                          },
                        tint = Color.White,
                        modifier = Modifier.size(chipIconSize),
                      )
                    }
                  }
                  if (currentPlaylist.size > 1) {
                    Surface(
                      color = if (shuffleEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                      shape = CircleShape,
                      border = if (shuffleEnabled) chipBorderActive else chipBorderInactive,
                      modifier = Modifier.size(chipSize),
                      onClick = {
                        val nextShuffle = !shuffleEnabled
                        UnifiedPlayerEngine.setShuffleEnabled(nextShuffle)
                      },
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          Icons.Default.Shuffle,
                          contentDescription = stringResource(R.string.player_shuffle),
                          tint = Color.White,
                          modifier = Modifier.size(chipIconSize),
                        )
                      }
                    }
                  }
                  val sleepLeft = sleepTimerRemainingSec
                  Surface(
                    color = if (sleepLeft != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(chipCornerRadius),
                    border = if (sleepLeft != null) chipBorderActive else chipBorderInactive,
                    modifier = Modifier.height(chipSize),
                    onClick = { showSleepTimerDialog = true },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = if (sleepLeft != null) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        Icons.Default.Timer,
                        contentDescription = stringResource(R.string.player_sleep_timer),
                        tint = Color.White,
                        modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                      )
                      if (sleepLeft != null) {
                        Text(
                          text = PlayerTimerAndTrackHelper.formatSleepTimerRemaining(sleepLeft),
                          color = Color.White,
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                  if (!isAudioOnly && onCutRange != null) {
                    val abActive = markAMs != null || markBMs != null
                    Surface(
                      color = if (abActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                      shape = RoundedCornerShape(chipCornerRadius),
                      border = if (abActive) chipBorderActive else chipBorderInactive,
                      modifier = Modifier.height(chipSize),
                      onClick = { showAbCutDialog = true },
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = if (abActive) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        Icon(
                          Icons.Default.ContentCut,
                          contentDescription = stringResource(R.string.player_ab_cut),
                          tint = Color.White,
                          modifier = Modifier.size(if (isLandscapeOverlay) 16.dp else 18.dp),
                        )
                        if (abActive) {
                          Text(
                            text = if (markBMs != null) "A–B" else "A",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }
                  val boostActive = volumeBoostPercent > 100
                  Surface(
                    color = if (boostActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(chipCornerRadius),
                    border = if (boostActive) chipBorderActive else chipBorderInactive,
                    modifier = Modifier.height(chipSize),
                    onClick = { showVolumeBoostDialog = true },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = if (boostActive) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = stringResource(R.string.player_volume_boost),
                        tint = Color.White,
                        modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                      )
                      if (boostActive) {
                        Text(
                          text = VolumeBoostHelper.formatPercentLabel(volumeBoostPercent),
                          color = Color.White,
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                  val hasBookmarks = bookmarks.isNotEmpty()
                  Surface(
                    color = if (hasBookmarks) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(chipCornerRadius),
                    border = if (hasBookmarks) chipBorderActive else chipBorderInactive,
                    modifier = Modifier.height(chipSize),
                    onClick = { showBookmarksDialog = true },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = if (hasBookmarks) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = stringResource(R.string.player_bookmarks_title),
                        tint = Color.White,
                        modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                      )
                      if (hasBookmarks) {
                        Text(
                          text = "${bookmarks.size}",
                          color = Color.White,
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Subtle gesture zone hints shown while controls are visible
          PlayerGestureHintStrip(
            allowBrightness = !isAudioOnly,
            modifier =
              Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isLandscapeOverlay) 76.dp else 104.dp, start = 14.dp, end = 14.dp),
          )

          // Left-side floating Play/Pause button (mirrored across from Screenshot)
          Surface(
            color = Color.Black.copy(alpha = 0.36f),
            shape = CircleShape,
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
            modifier =
              Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .size(40.dp),
            onClick = {
              if (activeExoPlayer != null) suppressNextPlayPauseFlash = true
              UnifiedPlayerEngine.togglePlayPause()
            },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(22.dp),
              )
            }
          }

          // Right-side floating screenshot button (keeps video center unobstructed)
          if (!isAudioOnly) {
            Surface(
              color = Color.Black.copy(alpha = 0.36f),
              shape = CircleShape,
              border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
              modifier =
                Modifier
                  .align(Alignment.CenterEnd)
                  .padding(end = 12.dp)
                  .size(40.dp),
              onClick = {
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
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.PhotoCamera,
                  contentDescription = stringResource(R.string.player_screenshot),
                  tint = Color.White.copy(alpha = 0.92f),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }

          // Bottom seekbar & main controls (Lock / Prev / Play-Pause / Next / Resize)
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = if (isLandscapeOverlay) 4.dp else 10.dp),
          ) {
            // Optional active status badges (sleep timer / A→B range) above the seek row
            val activeAbLabel =
              if (!isAudioOnly && (markAMs != null || markBMs != null)) {
                when {
                  markAMs != null && markBMs != null ->
                    "${AbRangeHelper.formatMark(markAMs)}–${AbRangeHelper.formatMark(markBMs)}"
                  else -> "A: ${AbRangeHelper.formatMark(markAMs ?: 0L)}"
                }
              } else {
                null
              }
            if (sleepTimerRemainingSec != null || activeAbLabel != null) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                sleepTimerRemainingSec?.let { left ->
                  Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    onClick = { showSleepTimerDialog = true },
                  ) {
                    Text(
                      text = PlayerTimerAndTrackHelper.formatSleepTimerRemaining(left),
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
                if (activeAbLabel != null) {
                  Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    onClick = { showAbCutDialog = true },
                  ) {
                    Text(
                      text = activeAbLabel,
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }

            val sliderPosition = if (isSeeking) seekSliderValue else currentPositionMs.toFloat()
            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
            val scrubFraction = (sliderPosition / sliderMax).coerceIn(0f, 1f)
            if (isSeeking && !isAudioOnly && !StreamPlaybackHelper.isStreamItemId(currentItem.id)) {
              Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                PlayerSeekThumbnailPopup(
                  contentUri = currentItem.contentUri,
                  positionMs = seekSliderValue.toLong(),
                  currentPositionMs = currentPositionMs,
                  modifier =
                    Modifier.align(
                      androidx.compose.ui.BiasAlignment(
                        horizontalBias = (scrubFraction * 2f - 1f).coerceIn(-0.85f, 0.85f),
                        verticalBias = 0f,
                      ),
                    ),
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = PlayerFormatHelper.formatPlayerTimeMs(if (isSeeking) seekSliderValue.toLong() else currentPositionMs),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
              )
              val bookmarkFractions =
                remember(bookmarks, durationMs) {
                  computeNormalizedMarkerFractions(bookmarks.map { it.positionMs }, durationMs)
                }
              val markAFraction = markAMs?.takeIf { durationMs > 0L }?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
              val markBFraction = markBMs?.takeIf { durationMs > 0L }?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
              PlayerCircularSeekBar(
                value = sliderPosition.coerceIn(0f, sliderMax),
                valueRange = 0f..sliderMax,
                onValueChange = { next ->
                  isSeeking = true
                  seekSliderValue = next
                },
                onValueChangeFinished = {
                  val target = seekSliderValue.toLong()
                  UnifiedPlayerEngine.seekTo(target)
                  isSeeking = false
                },
                markerFractions = bookmarkFractions,
                highlightStartFraction = markAFraction,
                highlightEndFraction = markBFraction,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = PlayerFormatHelper.formatPlayerTimeMs(durationMs),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
              )
            }
            Spacer(modifier = Modifier.height(if (isLandscapeOverlay) 2.dp else 6.dp))
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = if (isLandscapeOverlay) 0.dp else 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              IconButton(
                onClick = dismissPlayer,
                modifier = Modifier.size(sideBtnSize),
              ) {
                Icon(
                  Icons.Default.VideoLibrary,
                  contentDescription = stringResource(R.string.player_exit_to_menu),
                  tint = Color.White,
                  modifier = Modifier.size(sideIconSize),
                )
              }
              IconButton(
                onClick = {
                  prevIdx?.let {
                    val target = currentPlaylist[it]
                    UnifiedPlayerEngine.selectItem(target)
                    onSelectItem(target)
                  }
                },
                enabled = prevIdx != null,
                modifier = Modifier.size(navBtnSize),
              ) {
                Icon(
                  Icons.Default.SkipPrevious,
                  contentDescription = stringResource(R.string.player_previous),
                  tint = if (prevIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(navIconSize),
                )
              }
              if (isBuffering) {
                Box(modifier = Modifier.size(playCircleSize), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = Color.White, modifier = Modifier.size(if (isLandscapeOverlay) 36.dp else 44.dp))
                }
              } else {
                Surface(
                  color = Color.Black.copy(alpha = 0.25f),
                  shape = CircleShape,
                  border = BorderStroke(2.dp, Color.White),
                  modifier = Modifier.size(playCircleSize),
                ) {
                  IconButton(
                    onClick = {
                      if (activeExoPlayer != null) suppressNextPlayPauseFlash = true
                      UnifiedPlayerEngine.togglePlayPause()
                    },
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Icon(
                      imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                      contentDescription = if (isPlaying) "Pause" else "Play",
                      tint = Color.White,
                      modifier = Modifier.size(playIconSize),
                    )
                  }
                }
              }
              IconButton(
                onClick = {
                  nextIdx?.let {
                    val target = currentPlaylist[it]
                    UnifiedPlayerEngine.selectItem(target)
                    onSelectItem(target)
                  }
                },
                enabled = nextIdx != null,
                modifier = Modifier.size(navBtnSize),
              ) {
                Icon(
                  Icons.Default.SkipNext,
                  contentDescription = stringResource(R.string.player_next),
                  tint = if (nextIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(navIconSize),
                )
              }
              if (!isAudioOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                IconButton(
                  onClick = {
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
                  },
                  modifier = Modifier.size(sideBtnSize),
                ) {
                  Icon(
                    Icons.Default.PictureInPictureAlt,
                    contentDescription = stringResource(R.string.player_pip),
                    tint = Color.White,
                    modifier = Modifier.size(sideIconSize),
                  )
                }
              } else {
                Spacer(modifier = Modifier.size(sideBtnSize))
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = isSpeedBoostActive && !hasError,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .safeDrawingPadding()
            .padding(top = if (controlsVisible) (if (isLandscapeOverlay) 78.dp else 106.dp) else 18.dp),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.72f),
          shape = RoundedCornerShape(16.dp),
        ) {
          Text(
            text = stringResource(R.string.player_speed_boost_2x),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }

      AnimatedVisibility(
        visible = resumedFromMs != null && !hasError,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .safeDrawingPadding()
            .padding(bottom = if (controlsVisible) (if (isLandscapeOverlay) 96.dp else 128.dp) else 28.dp),
      ) {
        val resumedAt = resumedFromMs ?: 0L
        Surface(
          color = Color.Black.copy(alpha = 0.78f),
          shape = RoundedCornerShape(20.dp),
        ) {
          Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = stringResource(R.string.player_resumed_at, PlayerFormatHelper.formatPlayerTimeMs(resumedAt)),
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
            )
            TextButton(
              onClick = {
                UnifiedPlayerEngine.startOverFromBeginning()
              },
            ) {
              Text(
                text = stringResource(R.string.player_start_over),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      if (gestureMode != PlayerGestureMode.NONE) {
        PlayerGestureHud(
          mode = gestureMode,
          levelPercent = gestureLevelPercent,
          seekPreviewText = gestureSeekPreview,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      if (showTracksDialog) {
        PlayerTracksDialog(
          audioTracks = audioTrackItems,
          subtitleTracks = subtitleTrackItems,
          subtitlesDisabled = subtitlesDisabled,
          subtitleFontSize = subtitleFontSize,
          externalSubtitleName = externalSubtitle?.displayName,
          subtitleOffsetMs = subtitleOffsetMs,
          onSubtitleOffsetChange = { nextOffset ->
            UnifiedPlayerEngine.setSubtitleOffset(nextOffset)
          },
          onSelectAudio = { selected ->
            UnifiedPlayerEngine.selectAudioTrack(selected)
          },
          onSelectSubtitle = { selected ->
            UnifiedPlayerEngine.selectSubtitleTrack(selected)
          },
          onDisableSubtitles = {
            UnifiedPlayerEngine.disableSubtitles()
          },
          onSubtitleFontSizeChange = { nextSize ->
            subtitleFontSize = nextSize
            prefsStore.saveSubtitleFontSize(nextSize)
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
          onDismiss = { showTracksDialog = false },
        )
      }

      if (showPlaylistSheet) {
        PlayerPlaylistSheet(
          playlist = currentPlaylist,
          currentItemId = currentItem.id,
          playCounts = playCounts,
          recentExternals = recentExternals,
          onSelect = { target ->
            if (target.id != currentItem.id) {
              UnifiedPlayerEngine.selectItem(target)
              onSelectItem(target)
            }
          },
          onOpenDeviceFile = onOpenDeviceFile,
          onClearRecentExternals = {
            prefsStore.clearRecentExternals()
            recentExternals = emptyList()
          },
          onDismiss = { showPlaylistSheet = false },
        )
      }

      if (showAbCutDialog && onCutRange != null) {
        PlayerAbCutDialog(
          currentPositionMs = currentPositionMs,
          durationMs = durationMs,
          markAMs = markAMs,
          markBMs = markBMs,
          abLoopEnabled = abLoopEnabled,
          onToggleAbLoop = { UnifiedPlayerEngine.toggleAbLoop() },
          onSetMarkA = { UnifiedPlayerEngine.setMarkA(it) },
          onSetMarkB = { UnifiedPlayerEngine.setMarkB(it) },
          onClearMarks = { UnifiedPlayerEngine.clearAbMarks() },
          onCutClip = { range ->
            onCutRange(currentItem, range, false)
            seekHintText = abStartedText
          },
          onCutGif = { range ->
            onCutRange(currentItem, range, true)
            seekHintText = abStartedText
          },
          onDismiss = { showAbCutDialog = false },
        )
      }

      if (showVolumeBoostDialog) {
        PlayerVolumeBoostDialog(
          currentPercent = volumeBoostPercent,
          onPercentChange = { nextPercent ->
            UnifiedPlayerEngine.setVolumeBoostPercent(nextPercent)
          },
          onDismiss = { showVolumeBoostDialog = false },
        )
      }

      if (showBookmarksDialog) {
        PlayerBookmarksDialog(
          bookmarks = bookmarks,
          currentPositionMs = currentPositionMs,
          onAddBookmark = { posMs, label ->
            val updated = VideoBookmarkHelper.addBookmark(bookmarks, posMs, label)
            bookmarks = updated
            prefsStore.saveBookmarks(itemKey, updated)
          },
          onJumpTo = { bm ->
            UnifiedPlayerEngine.seekTo(bm.positionMs)
          },
          onDelete = { bm ->
            val updated = VideoBookmarkHelper.removeBookmark(bookmarks, bm.id)
            bookmarks = updated
            prefsStore.saveBookmarks(itemKey, updated)
          },
          onDismiss = { showBookmarksDialog = false },
        )
      }

      if (showSleepTimerDialog) {
        PlayerSleepTimerDialog(
          remainingSeconds = sleepTimerRemainingSec,
          onSelectMinutes = { minutes ->
            UnifiedPlayerEngine.setSleepTimerMinutes(minutes)
            sleepTimerRemainingSec = minutes?.let { it * 60 }
          },
          onDismiss = { showSleepTimerDialog = false },
        )
      }

      if (showSpeedDialog) {
        PlayerSpeedDialog(
          currentSpeed = playbackSpeed,
          onSpeedChange = { nextSpeed ->
            UnifiedPlayerEngine.setPlaybackSpeed(nextSpeed)
          },
          onDismiss = { showSpeedDialog = false },
        )
      }
    }
  }
}

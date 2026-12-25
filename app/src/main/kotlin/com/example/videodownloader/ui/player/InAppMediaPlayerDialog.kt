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
  val isAudioOnly = item.mimeType.startsWith("audio/", ignoreCase = true)
  val prefsStore = remember(context) { PlaybackPreferencesStore(context) }
  val initialSettings = remember(prefsStore) { prefsStore.loadSettings() }
  val itemKey = remember(item.id, item.contentUri) { PlayerResumePolicy.buildKey(item.id, item.contentUri) }
  val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
  val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

  var repeatCycle by remember { mutableStateOf(initialSettings.repeatCycle) }
  var shuffleEnabled by remember { mutableStateOf(initialSettings.shuffleEnabled) }
  val currentIndex = remember(item.id, playlist) { playlist.indexOfFirst { it.id == item.id }.coerceAtLeast(0) }
  val prevIdx =
    remember(currentIndex, playlist.size, repeatCycle, shuffleEnabled) {
      PlayerPlaylistHelper.previousIndex(currentIndex, playlist.size, repeatCycle, shuffleEnabled)
    }
  val nextIdx =
    remember(currentIndex, playlist.size, repeatCycle, shuffleEnabled) {
      PlayerPlaylistHelper.nextIndex(currentIndex, playlist.size, repeatCycle, shuffleEnabled)
    }
  val latestCurrentIndex by rememberUpdatedState(currentIndex)
  val latestPlaylist by rememberUpdatedState(playlist)
  val latestRepeatCycle by rememberUpdatedState(repeatCycle)
  val latestShuffleEnabled by rememberUpdatedState(shuffleEnabled)
  val latestOnSelectItem by rememberUpdatedState(onSelectItem)

  var preferSoftwareDecoder by remember { mutableStateOf(initialSettings.preferSoftwareDecoder) }
  var backgroundVideoAudioEnabled by remember { mutableStateOf(initialSettings.backgroundVideoAudioEnabled) }
  val latestBackgroundVideoAudioEnabled by rememberUpdatedState(backgroundVideoAudioEnabled)
  var autoPlayNextEnabled by remember { mutableStateOf(initialSettings.autoPlayNextEnabled) }
  val latestAutoPlayNextEnabled by rememberUpdatedState(autoPlayNextEnabled)
  var volumeBoostPercent by remember { mutableIntStateOf(initialSettings.volumeBoostPercent) }
  var pipControlMode by remember { mutableStateOf(initialSettings.pipControlMode) }
  var currentAudioSessionId by remember { mutableIntStateOf(0) }
  var isInPipMode by remember { mutableStateOf(false) }
  var videoContainerRect by remember { mutableStateOf<android.graphics.Rect?>(null) }

  val isStreamItem = StreamPlaybackHelper.isStreamItemId(item.id)
  val streamRequest = remember(item.id) { if (isStreamItem) StreamPlaybackBridge.get(item.id) else null }

  val exoPlayer =
    remember(preferSoftwareDecoder, streamRequest?.userAgent, streamRequest?.headers) {
      buildExoPlayer(
        context = context,
        preferSoftwareDecoder = preferSoftwareDecoder,
        streamUserAgent = streamRequest?.userAgent,
        streamHeaders = streamRequest?.headers.orEmpty(),
      )
    }

  var isPlaying by remember { mutableStateOf(true) }
  var isBuffering by remember { mutableStateOf(true) }
  var hasError by remember { mutableStateOf(false) }
  var errorCategory by remember { mutableStateOf(PlayerErrorCategory.UNKNOWN) }
  var errorCodeName by remember { mutableStateOf("") }
  var lastErrorCode by remember { mutableIntStateOf(0) }
  var lastErrorPositionMs by remember { mutableLongStateOf(0L) }
  var pendingRetrySeekMs by remember { mutableLongStateOf(-1L) }
  var pendingRetryPlayWhenReady by remember { mutableStateOf<Boolean?>(null) }
  var isControlsLocked by remember { mutableStateOf(false) }
  var unlockHintVisible by remember { mutableStateOf(false) }
  var currentPositionMs by remember { mutableLongStateOf(0L) }
  var durationMs by remember { mutableLongStateOf(0L) }
  var isSeeking by remember { mutableStateOf(false) }
  var seekSliderValue by remember { mutableFloatStateOf(0f) }
  var controlsVisible by remember { mutableStateOf(true) }
  var playbackSpeed by remember { mutableFloatStateOf(initialSettings.playbackSpeed) }
  var isSpeedBoostActive by remember { mutableStateOf(false) }
  var isMuted by remember { mutableStateOf(false) }
  var resizeMode by remember {
    mutableIntStateOf(PlaybackPreferencesStore.resizeCodeToFrameMode(initialSettings.resizeMode))
  }
  var seekHintText by remember { mutableStateOf<String?>(null) }
  var resumedFromMs by remember { mutableStateOf<Long?>(null) }
  var pendingResumeCheckMs by remember { mutableLongStateOf(0L) }
  var isPositionTrackingReady by remember { mutableStateOf(false) }

  // Tracks, playlist sheet, speed dialog, sleep timer, and embedded audio artwork
  var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
  var subtitlesDisabled by remember { mutableStateOf(false) }
  var showTracksDialog by remember { mutableStateOf(false) }
  var showPlaylistSheet by remember { mutableStateOf(false) }
  var showTopOverflowMenu by remember { mutableStateOf(false) }
  var quickChipsExpanded by remember { mutableStateOf(false) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showAbCutDialog by remember { mutableStateOf(false) }
  var showVolumeBoostDialog by remember { mutableStateOf(false) }
  var showBookmarksDialog by remember { mutableStateOf(false) }
  var abLoopEnabled by remember { mutableStateOf(false) }
  var subtitleOffsetMs by remember { mutableLongStateOf(0L) }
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
  var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
  var sleepTimerDeadlineElapsedMs by remember { mutableStateOf<Long?>(null) }
  val latestSleepTimerDeadlineElapsedMs by rememberUpdatedState(sleepTimerDeadlineElapsedMs)
  var audioArtworkBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var audioArtworkBytes by remember { mutableStateOf<ByteArray?>(null) }
  var subtitleFontSize by remember { mutableStateOf(initialSettings.subtitleFontSize) }
  var externalSubtitle by remember { mutableStateOf<ExternalSubtitleTrack?>(null) }
  var markAMs by remember { mutableStateOf<Long?>(null) }
  var markBMs by remember { mutableStateOf<Long?>(null) }
  var playCounts by remember { mutableStateOf(prefsStore.loadPlayCounts()) }
  var recentExternals by remember { mutableStateOf(prefsStore.loadRecentExternals()) }
  var countedPlayForKey by remember { mutableStateOf<String?>(null) }
  var isCapturingScreenshot by remember { mutableStateOf(false) }

  val screenshotSavedText = stringResource(R.string.player_screenshot_saved)
  val resizeFitText = stringResource(R.string.player_resize_fit)
  val resizeZoomText = stringResource(R.string.player_resize_zoom)
  val resizeFillText = stringResource(R.string.player_resize_fill)
  val screenshotFailedText = stringResource(R.string.player_screenshot_failed)
  val abStartedText = stringResource(R.string.player_ab_started)
  val externalSubLoadedFmt = stringResource(R.string.player_external_subtitle_loaded)
  val autoSubLoadedFmt = stringResource(R.string.player_auto_sub_loaded)

  val openSubtitleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subUri ->
      if (subUri != null) {
        ExternalMediaResolver.takePersistableReadPermission(context, subUri)
        val displayName = ExternalSubtitleHelper.queryDisplayName(context, subUri, "Subtitles")
        val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
        val track = ExternalSubtitleTrack(uri = subUri, displayName = displayName, mimeType = mime)
        externalSubtitle = track
        subtitleOffsetMs = 0L
        subtitlesDisabled = false
        val keepPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = exoPlayer.playWhenReady
        val subConfig =
          MediaItem.SubtitleConfiguration.Builder(subUri)
            .setMimeType(mime)
            .setLabel(displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val rebuiltItem =
          MediaItem.Builder()
            .setUri(Uri.parse(item.contentUri))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.fileName).build())
            .apply {
              if (StreamPlaybackHelper.isStreamItemId(item.id) && item.mimeType.isNotBlank()) {
                setMimeType(item.mimeType)
              }
            }
            .setSubtitleConfigurations(listOf(subConfig))
            .build()
        exoPlayer.trackSelectionParameters =
          exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        exoPlayer.setMediaItem(rebuiltItem, keepPos)
        hasError = false
        isBuffering = true
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
        seekHintText = String.format(externalSubLoadedFmt, displayName)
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

  val latestItemKey by rememberUpdatedState(itemKey)
  val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
  val latestHasError by rememberUpdatedState(hasError)
  val latestIsTrackingReady by rememberUpdatedState(isPositionTrackingReady)
  val latestIsSpeedBoostActive by rememberUpdatedState(isSpeedBoostActive)
  val latestIsControlsLocked by rememberUpdatedState(isControlsLocked)
  val latestExternalSubtitle by rememberUpdatedState(externalSubtitle)
  val latestPrevIdx by rememberUpdatedState(prevIdx)
  val latestNextIdx by rememberUpdatedState(nextIdx)
  val latestIsMuted by rememberUpdatedState(isMuted)
  val latestItemKeyRef by rememberUpdatedState(itemKey)
  val latestOnDismiss by rememberUpdatedState(onDismiss)
  val latestIsTrackingReadyForPip by rememberUpdatedState(isPositionTrackingReady)
  val latestHasErrorForPip by rememberUpdatedState(hasError)

  val audioTrackFallbackPrefix = stringResource(R.string.player_audio_track_default)
  val subtitleTrackFallbackPrefix = stringResource(R.string.player_subtitle_track_default)
  val sleepTimerPausedMessage = stringResource(R.string.player_sleep_timer_paused)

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

  val activity = remember(context) { context.findActivity() }
  val initialOrientation = remember(activity) { activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }

  // Restore original screen orientation and clear auto-PiP only when leaving the player dialog.
  DisposableEffect(activity) {
    onDispose {
      activity?.requestedOrientation = initialOrientation
      (activity as? MainActivity)?.onUserLeaveHintHandler = null
      if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
          activity.setPictureInPictureParams(
            android.app.PictureInPictureParams.Builder().setAutoEnterEnabled(false).build(),
          )
        }
      }
    }
  }

  // Observe Picture-in-Picture mode changes and handle PiP RemoteAction controls.
  DisposableEffect(activity, exoPlayer) {
    val componentActivity = activity as? ComponentActivity
    if (componentActivity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      isInPipMode = componentActivity.isInPictureInPictureMode
      val pipListener =
        Consumer<PictureInPictureModeChangedInfo> { info ->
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
            resumedFromMs = null
            seekHintText = null
            isSpeedBoostActive = false
            gestureMode = PlayerGestureMode.NONE
          }
        }
      val pipReceiver =
        object : BroadcastReceiver() {
          override fun onReceive(recvCtx: Context?, intent: Intent?) {
            when (intent?.getIntExtra(PlayerPipActionsHelper.EXTRA_PIP_COMMAND, 0)) {
              PlayerPipActionsHelper.CMD_REWIND_10 -> {
                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                exoPlayer.seekTo(target)
                currentPositionMs = target
              }
              PlayerPipActionsHelper.CMD_TOGGLE_PLAY -> {
                if (exoPlayer.playbackState == Player.STATE_ENDED) {
                  exoPlayer.seekTo(0L)
                  exoPlayer.play()
                } else if (exoPlayer.isPlaying) {
                  exoPlayer.pause()
                } else {
                  exoPlayer.play()
                }
              }
              PlayerPipActionsHelper.CMD_FORWARD_10 -> {
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target =
                  (exoPlayer.currentPosition + 10_000L).coerceAtMost(
                    if (maxDur > 0L) maxDur else Long.MAX_VALUE,
                  )
                exoPlayer.seekTo(target)
                currentPositionMs = target
              }
              PlayerPipActionsHelper.CMD_PREV -> {
                val targetIdx = latestPrevIdx
                if (targetIdx != null && targetIdx in latestPlaylist.indices) {
                  latestOnSelectItem(latestPlaylist[targetIdx])
                }
              }
              PlayerPipActionsHelper.CMD_NEXT -> {
                val targetIdx = latestNextIdx
                if (targetIdx != null && targetIdx in latestPlaylist.indices) {
                  latestOnSelectItem(latestPlaylist[targetIdx])
                }
              }
              PlayerPipActionsHelper.CMD_TOGGLE_MUTE -> {
                val nextMuted = !latestIsMuted
                isMuted = nextMuted
                exoPlayer.volume = if (nextMuted) 0f else 1f
              }
              PlayerPipActionsHelper.CMD_CLOSE_PIP -> {
                if (latestIsTrackingReadyForPip && !latestHasErrorForPip && exoPlayer.playbackState != Player.STATE_ENDED) {
                  val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                  val dur = exoPlayer.duration.coerceAtLeast(0L)
                  if (pos > 0L || dur > 0L) {
                    prefsStore.savePosition(key = latestItemKeyRef, positionMs = pos, durationMs = dur)
                  }
                }
                exoPlayer.pause()
                latestOnDismiss()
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
    item.id,
    item.fileName,
    prevIdx,
    nextIdx,
    playlist.size,
    pipControlMode,
    videoContainerRect,
    exoPlayer,
  ) {
    if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val vs = exoPlayer.videoSize
      val params =
        PlayerPipActionsHelper.buildPipParams(
          context = context,
          activity = activity,
          title = item.fileName,
          videoWidth = vs.width,
          videoHeight = vs.height,
          isPlaying = isPlaying,
          isMuted = isMuted,
          hasPlaylist = playlist.size > 1,
          canPrev = prevIdx != null,
          canNext = nextIdx != null,
          preferredMode = pipControlMode,
          autoEnterEnabled = shouldAutoEnterPip,
          sourceRectHint = PlayerPipActionsHelper.computeFittedSourceRect(videoContainerRect, vs.width, vs.height),
        )
      runCatching { activity.setPictureInPictureParams(params) }
    }
  }

  // Android 8-11 fallback: pressing Home (circle) while video plays enters PiP.
  DisposableEffect(
    activity,
    shouldAutoEnterPip,
    isMuted,
    item.id,
    item.fileName,
    prevIdx,
    nextIdx,
    playlist.size,
    pipControlMode,
    exoPlayer,
  ) {
    val mainAct = activity as? MainActivity
    if (mainAct != null && Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
      mainAct.onUserLeaveHintHandler = {
        if (shouldAutoEnterPip && !mainAct.isInPictureInPictureMode) {
          val vs = exoPlayer.videoSize
          val params =
            PlayerPipActionsHelper.buildPipParams(
              context = context,
              activity = mainAct,
              title = item.fileName,
              videoWidth = vs.width,
              videoHeight = vs.height,
              isPlaying = true,
              isMuted = isMuted,
              hasPlaylist = playlist.size > 1,
              canPrev = prevIdx != null,
              canNext = nextIdx != null,
              preferredMode = pipControlMode,
              autoEnterEnabled = false,
              sourceRectHint = PlayerPipActionsHelper.computeFittedSourceRect(videoContainerRect, vs.width, vs.height),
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

  val saveCurrentPosition: (String) -> Unit = { key ->
    if (latestIsTrackingReady && !latestHasError && exoPlayer.playbackState != Player.STATE_ENDED) {
      val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
      val dur = exoPlayer.duration.coerceAtLeast(0L)
      if (pos > 0L || dur > 0L) {
        prefsStore.savePositionAsync(key = key, positionMs = pos, durationMs = dur)
      }
    }
  }

  // Extract embedded album art for audio files on IO thread.
  LaunchedEffect(item.contentUri, isAudioOnly) {
    if (!isAudioOnly) {
      audioArtworkBitmap = null
      audioArtworkBytes = null
      return@LaunchedEffect
    }
    val loaded =
      withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, Uri.parse(item.contentUri))
          val bytes = retriever.embeddedPicture ?: return@withContext null
          val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
          bytes to bmp
        } catch (_: Throwable) {
          null
        } finally {
          runCatching { retriever.release() }
        }
      }
    audioArtworkBytes = loaded?.first
    audioArtworkBitmap = loaded?.second
  }

  // Foreground MediaSession + pull-down shade notification (just like YouTube)
  var videoNotifArtwork by remember(item.id) { mutableStateOf<Pair<ByteArray, Bitmap>?>(null) }
  var isHandingOffToBg by remember { mutableStateOf(false) }
  var activeFgMediaSession by remember { mutableStateOf<MediaSession?>(null) }
  var activeFgSessionPlayer by remember { mutableStateOf<ForegroundSessionPlayer?>(null) }

  LaunchedEffect(item.id, item.contentUri, isAudioOnly) {
    if (isAudioOnly || StreamPlaybackHelper.isStreamItemId(item.id)) {
      videoNotifArtwork = null
      return@LaunchedEffect
    }
    videoNotifArtwork =
      ForegroundMediaNotificationHelper.loadThumbnailArtwork(
        context = context,
        contentUri = item.contentUri,
        positionMs = prefsStore.loadPosition(itemKey).coerceAtLeast(1_000L),
      )
  }

  DisposableEffect(context, exoPlayer, isHandingOffToBg) {
    if (isHandingOffToBg) {
      activeFgMediaSession = null
      activeFgSessionPlayer = null
      return@DisposableEffect onDispose {}
    }
    val sessionPlayer =
      ForegroundSessionPlayer(
        delegate = exoPlayer,
        onPrevious = {
          val idx = latestPrevIdx
          if (idx != null && idx in latestPlaylist.indices) latestOnSelectItem(latestPlaylist[idx])
        },
        onNext = {
          val idx = latestNextIdx
          if (idx != null && idx in latestPlaylist.indices) latestOnSelectItem(latestPlaylist[idx])
        },
      )
    val session =
      MediaSession.Builder(context, sessionPlayer)
        .setId(ForegroundMediaNotificationHelper.SESSION_ID)
        .setSessionActivity(
          ForegroundMediaNotificationHelper.buildContentIntent(
            context = context,
            returnToStandalonePlayer = activity is StandalonePlayerActivity,
          ),
        )
        .build()
    val receiver =
      ForegroundMediaNotificationHelper.registerControlReceiver(context) { cmd ->
        when (cmd) {
          ForegroundMediaNotificationHelper.CMD_PREV -> {
            val idx = latestPrevIdx
            if (idx != null && idx in latestPlaylist.indices) latestOnSelectItem(latestPlaylist[idx])
          }
          ForegroundMediaNotificationHelper.CMD_NEXT -> {
            val idx = latestNextIdx
            if (idx != null && idx in latestPlaylist.indices) latestOnSelectItem(latestPlaylist[idx])
          }
          ForegroundMediaNotificationHelper.CMD_PLAY_PAUSE -> {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
              exoPlayer.seekTo(0L)
              exoPlayer.play()
            } else if (exoPlayer.isPlaying) {
              exoPlayer.pause()
            } else {
              exoPlayer.play()
            }
          }
        }
      }
    activeFgSessionPlayer = sessionPlayer
    activeFgMediaSession = session
    onDispose {
      activeFgMediaSession = null
      activeFgSessionPlayer = null
      runCatching { context.unregisterReceiver(receiver) }
      runCatching { session.release() }
      if (!isHandingOffToBg && !BackgroundAudioBridge.hasActiveOrPendingSession()) {
        ForegroundMediaNotificationHelper.cancelNotification(context)
      }
    }
  }

  LaunchedEffect(
    activeFgMediaSession,
    activeFgSessionPlayer,
    item.id,
    item.fileName,
    isPlaying,
    hasError,
    prevIdx,
    nextIdx,
    currentIndex,
    playlist.size,
    audioArtworkBitmap,
    audioArtworkBytes,
    videoNotifArtwork,
    isHandingOffToBg,
  ) {
    val session = activeFgMediaSession ?: return@LaunchedEffect
    val sessionPlayer = activeFgSessionPlayer ?: return@LaunchedEffect
    if (isHandingOffToBg) return@LaunchedEffect
    if (hasError) {
      ForegroundMediaNotificationHelper.cancelNotification(context)
      return@LaunchedEffect
    }
    val artBytes = if (isAudioOnly) audioArtworkBytes else videoNotifArtwork?.first
    val artBmp = if (isAudioOnly) audioArtworkBitmap else videoNotifArtwork?.second
    val canPrev = prevIdx != null
    val canNext = nextIdx != null
    sessionPlayer.updateState(
      title = item.fileName,
      artworkBytes = artBytes,
      canPrev = canPrev,
      canNext = canNext,
    )
    val subtitle =
      if (playlist.size > 1) {
        "${currentIndex + 1} / ${playlist.size}"
      } else {
        context.getString(R.string.player_bg_notification_title)
      }
    val notification =
      ForegroundMediaNotificationHelper.buildNotification(
        context = context,
        session = session,
        title = item.fileName,
        subtitle = subtitle,
        isPlaying = isPlaying,
        canPrev = canPrev,
        canNext = canNext,
        largeIcon = artBmp,
        returnToStandalonePlayer = activity is StandalonePlayerActivity,
      )
    ForegroundMediaNotificationHelper.notify(context, notification)
  }

  LaunchedEffect(playPauseFlashTick) {
    if (playPauseFlashTick == 0) return@LaunchedEffect
    delay(420L)
    playPauseFlashIsPlaying = null
  }

  LaunchedEffect(isPlaying, itemKey, isPositionTrackingReady, hasError, isInPipMode) {
    val prev = lastObservedIsPlaying
    lastObservedIsPlaying = isPlaying
    if (prev == null || prev == isPlaying) return@LaunchedEffect
    if (suppressNextPlayPauseFlash) {
      suppressNextPlayPauseFlash = false
      return@LaunchedEffect
    }
    if (isPositionTrackingReady && !hasError && !isInPipMode && !isSeeking && !isBuffering && exoPlayer.playbackState == Player.STATE_READY) {
      playPauseFlashIsPlaying = isPlaying
      playPauseFlashTick++
    }
  }

  LaunchedEffect(exoPlayer, itemKey, item.contentUri) {
    val overridePos = pendingRetrySeekMs
    val overridePlayWhenReady = pendingRetryPlayWhenReady
    val preserveExternalSub = if (overridePos >= 0L) latestExternalSubtitle else null
    pendingRetrySeekMs = -1L
    pendingRetryPlayWhenReady = null
    val savedPos = if (overridePos >= 0L) overridePos else prefsStore.loadPosition(itemKey)
    hasError = false
    errorCategory = PlayerErrorCategory.UNKNOWN
    errorCodeName = ""
    lastErrorCode = 0
    isBuffering = true
    isPositionTrackingReady = false
    isSpeedBoostActive = false
    resumedFromMs = null
    pendingResumeCheckMs = if (overridePos >= 0L) 0L else savedPos
    currentPositionMs = savedPos
    durationMs = 0L
    currentTracks = Tracks.EMPTY
    if (preserveExternalSub == null) {
      subtitlesDisabled = false
      externalSubtitle = null
    } else {
      subtitlesDisabled = false
      externalSubtitle = preserveExternalSub
    }
    markAMs = null
    markBMs = null
    abLoopEnabled = false
    subtitleOffsetMs = 0L
    zoomScale = 1f
    panOffsetX = 0f
    panOffsetY = 0f
    countedPlayForKey = null
    if (!StreamPlaybackHelper.isStreamItemId(item.id)) {
      prefsStore.saveLastWatchedUri(item.contentUri)
      if (ExternalMediaHelper.isExternalItemId(item.id)) {
        prefsStore.recordRecentExternal(item)
        recentExternals = prefsStore.loadRecentExternals()
      }
    }
    // Clear track overrides from previous item so languages/subtitles don't leak across files.
    exoPlayer.trackSelectionParameters =
      exoPlayer.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        .build()
    val mediaItem =
      MediaItem.Builder()
        .setUri(Uri.parse(item.contentUri))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(item.fileName).build())
        .apply {
          if (StreamPlaybackHelper.isStreamItemId(item.id) && item.mimeType.isNotBlank()) {
            setMimeType(item.mimeType)
          }
          if (preserveExternalSub != null) {
            setSubtitleConfigurations(
              listOf(
                MediaItem.SubtitleConfiguration.Builder(preserveExternalSub.uri)
                  .setMimeType(preserveExternalSub.mimeType)
                  .setLabel(preserveExternalSub.displayName)
                  .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                  .build(),
              ),
            )
          }
        }
        .build()
    if (savedPos > 0L) {
      exoPlayer.setMediaItem(mediaItem, savedPos)
    } else {
      exoPlayer.setMediaItem(mediaItem)
    }
    exoPlayer.setPlaybackSpeed(latestPlaybackSpeed)
    exoPlayer.volume = if (isMuted) 0f else 1f
    exoPlayer.repeatMode = if (latestRepeatCycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    exoPlayer.prepare()
    exoPlayer.playWhenReady = overridePlayWhenReady ?: true

    // Auto-discover sibling .srt/.vtt/.ass/.ssa next to local video when no manual subtitle is active.
    if (!isAudioOnly && preserveExternalSub == null && !StreamPlaybackHelper.isStreamItemId(item.id)) {
      val autoSub = AdjacentSubtitleFinder.findAdjacentSubtitle(context, item.contentUri, item.fileName)
      if (autoSub != null && latestExternalSubtitle == null) {
        externalSubtitle = autoSub
        subtitlesDisabled = false
        val keepPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = exoPlayer.playWhenReady
        val subCfg =
          MediaItem.SubtitleConfiguration.Builder(autoSub.uri)
            .setMimeType(autoSub.mimeType)
            .setLabel(autoSub.displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val withSub =
          MediaItem.Builder()
            .setUri(Uri.parse(item.contentUri))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.fileName).build())
            .setSubtitleConfigurations(listOf(subCfg))
            .build()
        exoPlayer.setMediaItem(withSub, keepPos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
        seekHintText = String.format(autoSubLoadedFmt, autoSub.displayName)
      }
    }
  }

  // Attach Android LoudnessEnhancer to exoPlayer's audio session for 100%-200% Volume Boost.
  DisposableEffect(exoPlayer) {
    currentAudioSessionId = exoPlayer.audioSessionId
    onDispose {}
  }
  DisposableEffect(currentAudioSessionId, volumeBoostPercent) {
    val sessionId = currentAudioSessionId
    if (sessionId <= 0 || volumeBoostPercent <= 100) {
      return@DisposableEffect onDispose {}
    }
    val enhancer =
      runCatching {
        LoudnessEnhancer(sessionId).apply {
          setTargetGain(VolumeBoostHelper.percentToGainMb(volumeBoostPercent))
          enabled = true
        }
      }.getOrNull()
    onDispose {
      runCatching { enhancer?.release() }
    }
  }

  // Save position when switching away from the current item or closing the dialog.
  DisposableEffect(exoPlayer, itemKey) {
    onDispose {
      saveCurrentPosition(itemKey)
    }
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          currentAudioSessionId = audioSessionId
        }

        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
          if (!playing && latestIsTrackingReady && !latestHasError && exoPlayer.playbackState != Player.STATE_ENDED) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            if (pos > 0L || dur > 0L) {
              prefsStore.savePosition(latestItemKey, pos, dur)
            }
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          isBuffering = playbackState == Player.STATE_BUFFERING
          if (playbackState == Player.STATE_READY) {
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            durationMs = dur
            if (countedPlayForKey != latestItemKey) {
              countedPlayForKey = latestItemKey
              val nextCount = prefsStore.incrementPlayCount(latestItemKey)
              playCounts = playCounts + (latestItemKey to nextCount)
            }
            if (!isPositionTrackingReady) {
              isPositionTrackingReady = true
              val pending = pendingResumeCheckMs
              if (pending > 0L) {
                pendingResumeCheckMs = 0L
                val validResume = PlayerResumePolicy.resolveResumePosition(pending, dur)
                if (validResume > 0L) {
                  resumedFromMs = validResume
                } else {
                  prefsStore.clearPosition(latestItemKey)
                  exoPlayer.seekTo(0L)
                  currentPositionMs = 0L
                }
              }
            }
          } else if (playbackState == Player.STATE_ENDED) {
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            prefsStore.clearPosition(latestItemKey)
            if (!StreamPlaybackHelper.isStreamItemId(item.id)) {
              prefsStore.markWatched(item.contentUri)
            }
            resumedFromMs = null
            if (latestRepeatCycle != RepeatCycle.ONE && latestAutoPlayNextEnabled) {
              val targetIdx =
                PlayerPlaylistHelper.nextIndex(
                  currentIndex = latestCurrentIndex,
                  size = latestPlaylist.size,
                  repeatCycle = latestRepeatCycle,
                  shuffleEnabled = latestShuffleEnabled,
                )
              if (targetIdx != null) {
                if (latestPlaylist.size == 1 && latestRepeatCycle == RepeatCycle.ALL) {
                  exoPlayer.seekTo(0L)
                  exoPlayer.play()
                } else {
                  latestOnSelectItem(latestPlaylist[targetIdx])
                }
              }
            }
          }
        }

        override fun onTracksChanged(tracks: Tracks) {
          currentTracks = tracks
        }

        override fun onPlayerError(error: PlaybackException) {
          hasError = true
          lastErrorCode = error.errorCode
          errorCategory = PlayerErrorHelper.classifyErrorCode(error.errorCode)
          errorCodeName = error.errorCodeName
          lastErrorPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
          isBuffering = false
          controlsVisible = true
          isSpeedBoostActive = false
          exoPlayer.setPlaybackSpeed(latestPlaybackSpeed)
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  DisposableEffect(lifecycleOwner, exoPlayer, isAudioOnly) {
    val observer =
      LifecycleEventObserver { _, event ->
        val inPip =
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity?.isInPictureInPictureMode == true
        when (event) {
          Lifecycle.Event.ON_START -> {
            isHandingOffToBg = false
            if (BackgroundAudioBridge.hasActiveOrPendingSession()) {
              val snap = BackgroundAudioBridge.consumeSnapshotAndStop(context)
              if (snap != null) {
                val restoredDeadline = snap.sleepTimerDeadlineElapsedMs?.takeIf { it > SystemClock.elapsedRealtime() }
                sleepTimerDeadlineElapsedMs = restoredDeadline
                sleepTimerRemainingSec =
                  restoredDeadline?.let { ((it - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(1) }
                val matched = latestPlaylist.firstOrNull { it.id == snap.itemId }
                if (matched != null && matched.id != item.id) {
                  pendingRetrySeekMs = snap.positionMs
                  pendingRetryPlayWhenReady = snap.isPlaying
                  latestOnSelectItem(matched)
                } else if (exoPlayer.mediaItemCount == 0 || !latestIsTrackingReady) {
                  pendingRetrySeekMs = snap.positionMs
                  pendingRetryPlayWhenReady = snap.isPlaying
                } else {
                  exoPlayer.seekTo(snap.positionMs.coerceAtLeast(0L))
                  currentPositionMs = snap.positionMs.coerceAtLeast(0L)
                  exoPlayer.playWhenReady = snap.isPlaying
                }
              }
            }
          }
          Lifecycle.Event.ON_PAUSE -> {
            isSpeedBoostActive = false
            gestureMode = PlayerGestureMode.NONE
            exoPlayer.setPlaybackSpeed(latestPlaybackSpeed)
            val keepPlayingInBackground = isAudioOnly || latestBackgroundVideoAudioEnabled
            if (!inPip && !keepPlayingInBackground) {
              saveCurrentPosition(latestItemKey)
              exoPlayer.pause()
            }
          }
          Lifecycle.Event.ON_STOP -> {
            val shouldHandoff =
              BackgroundAudioBridge.shouldHandoffToBackground(
                isAudioOnly = isAudioOnly,
                backgroundVideoAudioEnabled = latestBackgroundVideoAudioEnabled,
                inPipMode = inPip,
                shouldKeepPlaying = exoPlayer.isPlaying || exoPlayer.playWhenReady,
                hasError = latestHasError,
              )
            if (shouldHandoff) {
              val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
              saveCurrentPosition(latestItemKey)
              isHandingOffToBg = true
              BackgroundAudioBridge.start(
                context = context,
                handoff =
                  BackgroundAudioHandoff(
                    playlist = latestPlaylist,
                    startIndex = latestCurrentIndex,
                    startPositionMs = pos,
                    playbackSpeed = latestPlaybackSpeed,
                    repeatCycle = latestRepeatCycle,
                    shuffleEnabled = latestShuffleEnabled,
                    artworkBytes = if (isAudioOnly) audioArtworkBytes else videoNotifArtwork?.first,
                    disableVideoTrack = !isAudioOnly,
                    returnToStandalonePlayer = activity is StandalonePlayerActivity,
                    sleepTimerDeadlineElapsedMs =
                      latestSleepTimerDeadlineElapsedMs?.takeIf { it > SystemClock.elapsedRealtime() },
                  ),
              )
              exoPlayer.pause()
            } else if (!inPip) {
              saveCurrentPosition(latestItemKey)
              exoPlayer.pause()
            }
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Periodically save playback progress while playing so unexpected exits keep the resume point.
  LaunchedEffect(exoPlayer, itemKey, isPlaying, hasError, isPositionTrackingReady) {
    if (!isPlaying || hasError || !isPositionTrackingReady) return@LaunchedEffect
    while (true) {
      delay(5_000L)
      saveCurrentPosition(itemKey)
    }
  }

  // Poll playback position smoothly while playing (and enforce A→B loop when active).
  LaunchedEffect(exoPlayer, isPlaying, isSeeking, abLoopEnabled, markAMs, markBMs) {
    while (true) {
      if (!isSeeking) {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        currentPositionMs = pos
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (dur > 0L) durationMs = dur
        val a = markAMs
        val b = markBMs
        if (abLoopEnabled && a != null && b != null && b > a && pos >= b) {
          exoPlayer.seekTo(a)
          currentPositionMs = a
        }
      }
      delay(if (isPlaying) 200L else 600L)
    }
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
      resumedFromMs = null
    }
  }

  // Sleep timer driven by monotonic elapsedRealtime deadline so it stays accurate across locks & background.
  LaunchedEffect(sleepTimerDeadlineElapsedMs) {
    val deadline = sleepTimerDeadlineElapsedMs
    if (deadline == null) {
      sleepTimerRemainingSec = null
      return@LaunchedEffect
    }
    while (true) {
      val remainingMs = deadline - SystemClock.elapsedRealtime()
      if (remainingMs <= 0L) {
        sleepTimerDeadlineElapsedMs = null
        sleepTimerRemainingSec = null
        saveCurrentPosition(latestItemKey)
        exoPlayer.pause()
        seekHintText = sleepTimerPausedMessage
        break
      }
      sleepTimerRemainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
      delay(minOf(1_000L, remainingMs))
    }
  }

  val rewindLabel = stringResource(R.string.player_rewind_10)
  val forwardLabel = stringResource(R.string.player_forward_10)

  Dialog(
    onDismissRequest = onDismiss,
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
        onDismiss()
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
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target = (exoPlayer.currentPosition + delta).coerceIn(0L, if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                exoPlayer.seekTo(target)
                currentPositionMs = target
                doubleTapSideLeft = tapRes.isLeft
                doubleTapTotalSec = tapRes.totalSeconds
                doubleTapTick++
              },
              onLongPress = {
                if (!latestHasError && !latestIsControlsLocked) {
                  isSpeedBoostActive = true
                  exoPlayer.setPlaybackSpeed(2.0f)
                }
              },
              onPress = {
                try {
                  tryAwaitRelease()
                } finally {
                  if (isSpeedBoostActive) {
                    isSpeedBoostActive = false
                    exoPlayer.setPlaybackSpeed(latestPlaybackSpeed)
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
                      if (exoPlayer.playbackState == Player.STATE_ENDED) {
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                      } else if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                      } else {
                        exoPlayer.play()
                      }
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
                gestureStartPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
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
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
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
                  exoPlayer.seekTo(gestureSeekTargetMs)
                  currentPositionMs = gestureSeekTargetMs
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
              contentDescription = item.fileName,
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
            text = item.fileName,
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
              player = exoPlayer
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
            if (view.player !== exoPlayer) view.player = exoPlayer
            val targetResize = if (isInPipMode) AspectRatioFrameLayout.RESIZE_MODE_FIT else resizeMode
            if (view.resizeMode != targetResize) view.resizeMode = targetResize
            view.keepScreenOn = isPlaying && !isAudioOnly && !hasError
            view.subtitleView?.setFractionalTextSize(subtitleFontSize.fractionalSize)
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
              val targetPos = exoPlayer.currentPosition.coerceAtLeast(lastErrorPositionMs)
              hasError = false
              isBuffering = true
              exoPlayer.seekTo(targetPos)
              exoPlayer.prepare()
              exoPlayer.playWhenReady = true
            }) {
              Text(stringResource(R.string.player_retry))
            }
            OutlinedButton(onClick = {
              onDismiss()
              onOpenExternal()
            }) {
              Text(stringResource(R.string.action_open_external_player), color = Color.White)
            }
          }
          if (showDecoderToggle) {
            OutlinedButton(onClick = {
              val nextSoftware = !preferSoftwareDecoder
              pendingRetrySeekMs = exoPlayer.currentPosition.coerceAtLeast(lastErrorPositionMs)
              preferSoftwareDecoder = nextSoftware
              prefsStore.savePreferSoftwareDecoder(nextSoftware)
              hasError = false
              isBuffering = true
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
              IconButton(onClick = onDismiss, modifier = Modifier.size(if (isLandscapeOverlay) 36.dp else 40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close), tint = Color.White)
              }
              Column(
                modifier =
                  Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .clickable(enabled = playlist.size > 1 || recentExternals.isNotEmpty()) { showPlaylistSheet = true },
              ) {
                Text(
                  text = item.fileName,
                  color = Color.White,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val currentPlayCount = playCounts[itemKey] ?: 0
                val subtitleMeta =
                  listOfNotNull(
                    if (playlist.size > 1) "${currentIndex + 1} / ${playlist.size}" else null,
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
              if (playlist.size > 1 || recentExternals.isNotEmpty()) {
                IconButton(onClick = { showPlaylistSheet = true }, modifier = Modifier.size(38.dp)) {
                  Icon(
                    Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = stringResource(R.string.player_playlist_title, playlist.size),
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
                  if (playlist.size > 1 || recentExternals.isNotEmpty()) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.player_playlist_title, playlist.size)) },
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
                        backgroundVideoAudioEnabled = next
                        prefsStore.saveBackgroundVideoAudioEnabled(next)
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
                      onDismiss()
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
                color = if (isMuted) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = if (isMuted) chipBorderActive else chipBorderInactive,
                modifier = Modifier.size(chipSize),
                onClick = {
                  isMuted = !isMuted
                  exoPlayer.volume = if (isMuted) 0f else 1f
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
                    backgroundVideoAudioEnabled = next
                    prefsStore.saveBackgroundVideoAudioEnabled(next)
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
                      repeatCycle = nextCycle
                      prefsStore.saveRepeatCycle(nextCycle)
                      exoPlayer.repeatMode = if (nextCycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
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
                  if (playlist.size > 1) {
                    Surface(
                      color = if (shuffleEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                      shape = CircleShape,
                      border = if (shuffleEnabled) chipBorderActive else chipBorderInactive,
                      modifier = Modifier.size(chipSize),
                      onClick = {
                        val nextShuffle = !shuffleEnabled
                        shuffleEnabled = nextShuffle
                        prefsStore.saveShuffleEnabled(nextShuffle)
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

          // Right-side floating screenshot button (keeps video center unobstructed)
          if (!isAudioOnly) {
            Surface(
              color = Color.Black.copy(alpha = 0.36f),
              shape = CircleShape,
              modifier =
                Modifier
                  .align(Alignment.CenterEnd)
                  .padding(end = 12.dp)
                  .size(40.dp),
              onClick = {
                if (!isCapturingScreenshot) {
                  isCapturingScreenshot = true
                  val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                  coroutineScope.launch {
                    val res =
                      PlayerScreenshotHelper.captureAndSaveFrame(
                        context = context,
                        contentUri = item.contentUri,
                        positionMs = pos,
                        sourceFileName = item.fileName,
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
            if (isSeeking && !isAudioOnly && !StreamPlaybackHelper.isStreamItemId(item.id)) {
              Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                PlayerSeekThumbnailPopup(
                  contentUri = item.contentUri,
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
                  exoPlayer.seekTo(target)
                  currentPositionMs = target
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
                onClick = {
                  isControlsLocked = true
                  controlsVisible = false
                  unlockHintVisible = true
                  showTopOverflowMenu = false
                },
                modifier = Modifier.size(sideBtnSize),
              ) {
                Icon(
                  Icons.Outlined.Lock,
                  contentDescription = stringResource(R.string.player_lock_controls),
                  tint = Color.White,
                  modifier = Modifier.size(sideIconSize),
                )
              }
              IconButton(
                onClick = { prevIdx?.let { onSelectItem(playlist[it]) } },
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
                      suppressNextPlayPauseFlash = true
                      if (exoPlayer.playbackState == Player.STATE_ENDED) {
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                      } else if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                      } else {
                        exoPlayer.play()
                      }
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
                onClick = { nextIdx?.let { onSelectItem(playlist[it]) } },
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
                    val vs = exoPlayer.videoSize
                    val params =
                      PlayerPipActionsHelper.buildPipParams(
                        context = context,
                        activity = activity,
                        title = item.fileName,
                        videoWidth = vs.width,
                        videoHeight = vs.height,
                        isPlaying = isPlaying,
                        isMuted = isMuted,
                        hasPlaylist = playlist.size > 1,
                        canPrev = prevIdx != null,
                        canNext = nextIdx != null,
                        preferredMode = pipControlMode,
                        autoEnterEnabled = shouldAutoEnterPip,
                        sourceRectHint = PlayerPipActionsHelper.computeFittedSourceRect(videoContainerRect, vs.width, vs.height),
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
                prefsStore.clearPosition(itemKey)
                exoPlayer.seekTo(0L)
                currentPositionMs = 0L
                resumedFromMs = null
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
            val activeSub = externalSubtitle ?: return@PlayerTracksDialog
            subtitleOffsetMs = nextOffset
            coroutineScope.launch {
              val shiftedUri = AdjacentSubtitleFinder.createShiftedSubtitleUri(context, activeSub, nextOffset) ?: return@launch
              val keepPos = exoPlayer.currentPosition.coerceAtLeast(0L)
              val wasPlaying = exoPlayer.playWhenReady
              val subConfig =
                MediaItem.SubtitleConfiguration.Builder(shiftedUri)
                  .setMimeType(activeSub.mimeType)
                  .setLabel(activeSub.displayName)
                  .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                  .build()
              val rebuilt =
                MediaItem.Builder()
                  .setUri(Uri.parse(item.contentUri))
                  .setMediaMetadata(MediaMetadata.Builder().setTitle(item.fileName).build())
                  .apply {
                    if (StreamPlaybackHelper.isStreamItemId(item.id) && item.mimeType.isNotBlank()) {
                      setMimeType(item.mimeType)
                    }
                  }
                  .setSubtitleConfigurations(listOf(subConfig))
                  .build()
              exoPlayer.setMediaItem(rebuilt, keepPos)
              hasError = false
              isBuffering = true
              exoPlayer.prepare()
              exoPlayer.playWhenReady = wasPlaying
            }
          },
          onSelectAudio = { selected ->
            val group = currentTracks.groups.getOrNull(selected.groupIndex) ?: return@PlayerTracksDialog
            exoPlayer.trackSelectionParameters =
              exoPlayer.trackSelectionParameters
                .buildUpon()
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, selected.trackIndex))
                .build()
          },
          onSelectSubtitle = { selected ->
            val group = currentTracks.groups.getOrNull(selected.groupIndex) ?: return@PlayerTracksDialog
            subtitlesDisabled = false
            exoPlayer.trackSelectionParameters =
              exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, selected.trackIndex))
                .build()
          },
          onDisableSubtitles = {
            subtitlesDisabled = true
            exoPlayer.trackSelectionParameters =
              exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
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
          playlist = playlist,
          currentItemId = item.id,
          playCounts = playCounts,
          recentExternals = recentExternals,
          onSelect = { target ->
            if (target.id != item.id) {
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
          onToggleAbLoop = { abLoopEnabled = !abLoopEnabled },
          onSetMarkA = { markAMs = it },
          onSetMarkB = { markBMs = it },
          onClearMarks = {
            markAMs = null
            markBMs = null
            abLoopEnabled = false
          },
          onCutClip = { range ->
            onCutRange(item, range, false)
            seekHintText = abStartedText
          },
          onCutGif = { range ->
            onCutRange(item, range, true)
            seekHintText = abStartedText
          },
          onDismiss = { showAbCutDialog = false },
        )
      }

      if (showVolumeBoostDialog) {
        PlayerVolumeBoostDialog(
          currentPercent = volumeBoostPercent,
          onPercentChange = { nextPercent ->
            volumeBoostPercent = nextPercent
            prefsStore.saveVolumeBoostPercent(nextPercent)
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
            exoPlayer.seekTo(bm.positionMs)
            currentPositionMs = bm.positionMs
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
            sleepTimerDeadlineElapsedMs =
              minutes?.let { SystemClock.elapsedRealtime() + it * 60_000L }
            sleepTimerRemainingSec = minutes?.let { it * 60 }
          },
          onDismiss = { showSleepTimerDialog = false },
        )
      }

      if (showSpeedDialog) {
        PlayerSpeedDialog(
          currentSpeed = playbackSpeed,
          onSpeedChange = { nextSpeed ->
            playbackSpeed = nextSpeed
            prefsStore.savePlaybackSpeed(nextSpeed)
            if (!isSpeedBoostActive) {
              exoPlayer.setPlaybackSpeed(nextSpeed)
            }
          },
          onDismiss = { showSpeedDialog = false },
        )
      }
    }
  }
}

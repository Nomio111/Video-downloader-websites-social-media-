package com.example.videodownloader.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
import androidx.core.util.Consumer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.DownloadedItem
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pure formatting & playback option helpers for the built-in Media3 player. */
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
  var isInPipMode by remember { mutableStateOf(false) }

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
  var lastErrorPositionMs by remember { mutableLongStateOf(0L) }
  var pendingRetrySeekMs by remember { mutableLongStateOf(-1L) }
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
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showAbCutDialog by remember { mutableStateOf(false) }
  var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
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
  val screenshotFailedText = stringResource(R.string.player_screenshot_failed)
  val abStartedText = stringResource(R.string.player_ab_started)
  val externalSubLoadedFmt = stringResource(R.string.player_external_subtitle_loaded)

  val openSubtitleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subUri ->
      if (subUri != null) {
        ExternalMediaResolver.takePersistableReadPermission(context, subUri)
        val displayName = ExternalSubtitleHelper.queryDisplayName(context, subUri, "Subtitles")
        val mime = ExternalSubtitleHelper.resolveMimeType(displayName)
        val track = ExternalSubtitleTrack(uri = subUri, displayName = displayName, mimeType = mime)
        externalSubtitle = track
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
            .setSubtitleConfigurations(listOf(subConfig))
            .build()
        exoPlayer.trackSelectionParameters =
          exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        exoPlayer.setMediaItem(rebuiltItem, keepPos)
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

  // Observe Picture-in-Picture mode changes on the host ComponentActivity.
  DisposableEffect(activity) {
    val componentActivity = activity as? ComponentActivity
    if (componentActivity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      isInPipMode = componentActivity.isInPictureInPictureMode
      val pipListener =
        Consumer<PictureInPictureModeChangedInfo> { info ->
          isInPipMode = info.isInPictureInPictureMode
          if (info.isInPictureInPictureMode) {
            controlsVisible = false
            showTracksDialog = false
            showPlaylistSheet = false
            showSpeedDialog = false
            showSleepTimerDialog = false
            resumedFromMs = null
            isSpeedBoostActive = false
            gestureMode = PlayerGestureMode.NONE
          }
        }
      componentActivity.addOnPictureInPictureModeChangedListener(pipListener)
      onDispose {
        componentActivity.removeOnPictureInPictureModeChangedListener(pipListener)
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
        prefsStore.savePosition(key = key, positionMs = pos, durationMs = dur)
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

  LaunchedEffect(exoPlayer, itemKey, item.contentUri) {
    val overridePos = pendingRetrySeekMs
    pendingRetrySeekMs = -1L
    val savedPos = if (overridePos >= 0L) overridePos else prefsStore.loadPosition(itemKey)
    hasError = false
    errorCategory = PlayerErrorCategory.UNKNOWN
    errorCodeName = ""
    isBuffering = true
    isPositionTrackingReady = false
    isSpeedBoostActive = false
    resumedFromMs = null
    pendingResumeCheckMs = if (overridePos >= 0L) 0L else savedPos
    currentPositionMs = savedPos
    durationMs = 0L
    currentTracks = Tracks.EMPTY
    subtitlesDisabled = false
    externalSubtitle = null
    markAMs = null
    markBMs = null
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
        .apply {
          if (StreamPlaybackHelper.isStreamItemId(item.id) && item.mimeType.isNotBlank()) {
            setMimeType(item.mimeType)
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
    exoPlayer.playWhenReady = true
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
            resumedFromMs = null
            if (latestRepeatCycle != RepeatCycle.ONE) {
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
      activity?.requestedOrientation = initialOrientation
    }
  }

  DisposableEffect(lifecycleOwner, exoPlayer, isAudioOnly) {
    val observer =
      LifecycleEventObserver { _, event ->
        val inPip =
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity?.isInPictureInPictureMode == true
        when (event) {
          Lifecycle.Event.ON_START -> {
            if (BackgroundAudioBridge.isServiceRunning) {
              val snap = BackgroundAudioBridge.consumeSnapshotAndStop(context)
              if (snap != null) {
                val matched = latestPlaylist.firstOrNull { it.id == snap.itemId }
                if (matched != null && matched.id != item.id) {
                  pendingRetrySeekMs = snap.positionMs
                  latestOnSelectItem(matched)
                } else {
                  exoPlayer.seekTo(snap.positionMs.coerceAtLeast(0L))
                  currentPositionMs = snap.positionMs.coerceAtLeast(0L)
                  exoPlayer.playWhenReady = snap.isPlaying
                }
              }
            }
          }
          Lifecycle.Event.ON_PAUSE -> {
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
                    artworkBytes = if (isAudioOnly) audioArtworkBytes else null,
                    disableVideoTrack = !isAudioOnly,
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

  // Poll playback position smoothly while playing.
  LaunchedEffect(exoPlayer, isPlaying, isSeeking) {
    while (true) {
      if (!isSeeking) {
        currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (dur > 0L) durationMs = dur
      }
      delay(if (isPlaying) 250L else 600L)
    }
  }

  // Auto-hide controls after 3.5 seconds of video playback.
  LaunchedEffect(controlsVisible, isPlaying, isAudioOnly, hasError, isSeeking, showTopOverflowMenu) {
    if (controlsVisible && isPlaying && !isAudioOnly && !hasError && !isSeeking && !showTopOverflowMenu) {
      delay(3_500L)
      controlsVisible = false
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

  // Sleep timer countdown.
  val isSleepTimerRunning = sleepTimerRemainingSec != null
  LaunchedEffect(isSleepTimerRunning) {
    if (!isSleepTimerRunning) return@LaunchedEffect
    while (true) {
      delay(1_000L)
      val left = (sleepTimerRemainingSec ?: break) - 1
      if (left <= 0) {
        sleepTimerRemainingSec = null
        saveCurrentPosition(latestItemKey)
        exoPlayer.pause()
        seekHintText = sleepTimerPausedMessage
        break
      } else {
        sleepTimerRemainingSec = left
      }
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
      ),
  ) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    val window = dialogWindow ?: (LocalContext.current as? Activity)?.window ?: activity?.window
    val initialBrightness =
      remember(window) {
        window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
      }
    DisposableEffect(window) {
      val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
      controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller?.hide(WindowInsetsCompat.Type.systemBars())
      onDispose {
        controller?.show(WindowInsetsCompat.Type.systemBars())
        window?.let { win ->
          val lp = win.attributes
          lp.screenBrightness = initialBrightness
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

    BackHandler(onBack = onDismiss)

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .pointerInput(isAudioOnly) {
            detectTapGestures(
              onTap = { controlsVisible = !controlsVisible },
              onDoubleTap = { offset ->
                if (!PlayerGestureHelper.isInsideGestureZone(offset.y, size.height.toFloat())) return@detectTapGestures
                val isLeft = offset.x < size.width / 2f
                val delta = if (isLeft) -10_000L else 10_000L
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target = (exoPlayer.currentPosition + delta).coerceIn(0L, if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                exoPlayer.seekTo(target)
                currentPositionMs = target
                seekHintText = if (isLeft) rewindLabel else forwardLabel
              },
              onLongPress = {
                if (!latestHasError) {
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
            detectDragGestures(
              onDragStart = { offset ->
                gestureIgnored =
                  latestIsSpeedBoostActive ||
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
            if (view.resizeMode != resizeMode) view.resizeMode = resizeMode
            view.keepScreenOn = isPlaying && !isAudioOnly && !hasError
            view.subtitleView?.setFractionalTextSize(subtitleFontSize.fractionalSize)
          },
          modifier = Modifier.fillMaxSize(),
        )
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
        val showDecoderToggle = PlayerErrorHelper.shouldOfferDecoderToggle(errorCategory)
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

      AnimatedVisibility(
        visible = controlsVisible && !hasError && !isInPipMode,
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
          // Top bar
          Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(38.dp)) {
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
            if (!isAudioOnly || audioTrackItems.size > 1 || subtitleTrackItems.isNotEmpty()) {
              IconButton(onClick = { showTracksDialog = true }, modifier = Modifier.size(38.dp)) {
                Icon(
                  Icons.Default.Subtitles,
                  contentDescription = stringResource(R.string.player_tracks_title),
                  tint = if (subtitleTrackItems.isNotEmpty() || externalSubtitle != null || audioTrackItems.size > 1) MaterialTheme.colorScheme.primary else Color.White,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            if (!isAudioOnly && activity != null) {
              IconButton(
                onClick = {
                  val isLandscape = activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                  activity.requestedOrientation =
                    if (isLandscape) {
                      ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                      ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                },
                modifier = Modifier.size(38.dp),
              ) {
                Icon(
                  Icons.Default.ScreenRotation,
                  contentDescription = stringResource(R.string.player_rotate),
                  tint = Color.White,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Box {
              IconButton(onClick = { showTopOverflowMenu = true }, modifier = Modifier.size(38.dp)) {
                Icon(
                  Icons.Default.MoreVert,
                  contentDescription = stringResource(R.string.action_more),
                  tint = Color.White,
                  modifier = Modifier.size(22.dp),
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
                if (!isAudioOnly) {
                  DropdownMenuItem(
                    text = {
                      val stateText =
                        if (backgroundVideoAudioEnabled) {
                          stringResource(R.string.player_background_audio_on)
                        } else {
                          stringResource(R.string.player_background_audio_off)
                        }
                      Text(stateText)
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
                      val msgRes =
                        if (next) {
                          R.string.player_background_audio_on
                        } else {
                          R.string.player_background_audio_off
                        }
                      Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                    },
                  )
                }
                if (!isAudioOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_pip)) },
                    leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, contentDescription = null) },
                    onClick = {
                      showTopOverflowMenu = false
                      val ratio =
                        exoPlayer.videoSize.let { vs ->
                          if (vs.width > 0 && vs.height > 0) {
                            val r = vs.width.toFloat() / vs.height.toFloat()
                            if (r in 0.42f..2.38f) Rational(vs.width, vs.height) else Rational(16, 9)
                          } else {
                            Rational(16, 9)
                          }
                        }
                      val params = PictureInPictureParams.Builder().setAspectRatio(ratio).build()
                      runCatching { activity.enterPictureInPictureMode(params) }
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

          // Subtle gesture zone hints shown while controls are visible
          PlayerGestureHintStrip(
            allowBrightness = !isAudioOnly,
            modifier =
              Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp, start = 14.dp, end = 14.dp),
          )

          // Center playback controls
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (playlist.size > 1) {
              IconButton(
                onClick = { prevIdx?.let { onSelectItem(playlist[it]) } },
                enabled = prevIdx != null,
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  Icons.Default.SkipPrevious,
                  contentDescription = stringResource(R.string.player_previous),
                  tint = if (prevIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(32.dp),
                )
              }
            }
            IconButton(
              onClick = {
                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                exoPlayer.seekTo(target)
                currentPositionMs = target
              },
              modifier = Modifier.size(44.dp),
            ) {
              Icon(Icons.Default.Replay10, contentDescription = rewindLabel, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            if (isBuffering) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
            } else {
              Surface(
                color = Color.White.copy(alpha = 0.22f),
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
              ) {
                IconButton(
                  onClick = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                  },
                  modifier = Modifier.fillMaxSize(),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                  )
                }
              }
            }
            IconButton(
              onClick = {
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                exoPlayer.seekTo(target)
                currentPositionMs = target
              },
              modifier = Modifier.size(44.dp),
            ) {
              Icon(Icons.Default.Forward10, contentDescription = forwardLabel, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            if (playlist.size > 1) {
              IconButton(
                onClick = { nextIdx?.let { onSelectItem(playlist[it]) } },
                enabled = nextIdx != null,
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  Icons.Default.SkipNext,
                  contentDescription = stringResource(R.string.player_next),
                  tint = if (nextIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(32.dp),
                )
              }
            }
          }

          // Bottom seekbar & quick controls
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            if (!isAudioOnly) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  color = Color.White.copy(alpha = 0.14f),
                  shape = RoundedCornerShape(14.dp),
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
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      Icons.Default.PhotoCamera,
                      contentDescription = stringResource(R.string.player_screenshot),
                      tint = Color.White,
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = stringResource(R.string.player_screenshot),
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                }
                if (onCutRange != null) {
                  Spacer(modifier = Modifier.size(6.dp))
                  val abLabel =
                    when {
                      markAMs != null && markBMs != null ->
                        "${AbRangeHelper.formatMark(markAMs)}–${AbRangeHelper.formatMark(markBMs)}"
                      markAMs != null -> "A: ${AbRangeHelper.formatMark(markAMs)}"
                      else -> stringResource(R.string.player_ab_cut)
                    }
                  Surface(
                    color =
                      if (markAMs != null || markBMs != null) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                      } else {
                        Color.White.copy(alpha = 0.14f)
                      },
                    shape = RoundedCornerShape(14.dp),
                    onClick = { showAbCutDialog = true },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        Icons.Default.ContentCut,
                        contentDescription = stringResource(R.string.player_ab_cut),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                      )
                      Text(
                        text = abLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                      )
                    }
                  }
                }
              }
            }
            val sliderPosition = if (isSeeking) seekSliderValue else currentPositionMs.toFloat()
            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
            Slider(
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
              colors =
                SliderDefaults.colors(
                  thumbColor = Color.White,
                  activeTrackColor = MaterialTheme.colorScheme.primary,
                  inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                ),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "${PlayerFormatHelper.formatPlayerTimeMs(if (isSeeking) seekSliderValue.toLong() else currentPositionMs)} / ${PlayerFormatHelper.formatPlayerTimeMs(durationMs)}",
                  color = Color.White,
                  style = MaterialTheme.typography.labelMedium,
                )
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
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
              ) {
                Surface(
                  color = Color.White.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(14.dp),
                  onClick = { showSpeedDialog = true },
                ) {
                  Text(
                    text = PlayerSpeedHelper.formatSpeedLabel(playbackSpeed),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                  )
                }
                if (playlist.size > 1) {
                  IconButton(
                    onClick = {
                      val nextShuffle = !shuffleEnabled
                      shuffleEnabled = nextShuffle
                      prefsStore.saveShuffleEnabled(nextShuffle)
                    },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Shuffle,
                      contentDescription = stringResource(R.string.player_shuffle),
                      tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                IconButton(
                  onClick = {
                    val nextCycle = repeatCycle.next()
                    repeatCycle = nextCycle
                    prefsStore.saveRepeatCycle(nextCycle)
                    exoPlayer.repeatMode = if (nextCycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                  },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = if (repeatCycle == RepeatCycle.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription =
                      when (repeatCycle) {
                        RepeatCycle.OFF -> stringResource(R.string.player_repeat_off)
                        RepeatCycle.ALL -> stringResource(R.string.player_repeat_all)
                        RepeatCycle.ONE -> stringResource(R.string.player_repeat_one)
                      },
                    tint = if (repeatCycle != RepeatCycle.OFF) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(20.dp),
                  )
                }
                IconButton(
                  onClick = { showSleepTimerDialog = true },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = stringResource(R.string.player_sleep_timer),
                    tint = if (sleepTimerRemainingSec != null) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(20.dp),
                  )
                }
                IconButton(
                  onClick = {
                    isMuted = !isMuted
                    exoPlayer.volume = if (isMuted) 0f else 1f
                  },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.player_mute),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                  )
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
                    },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.AspectRatio,
                      contentDescription = stringResource(R.string.player_resize),
                      tint = Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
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
            .padding(top = if (controlsVisible) 58.dp else 18.dp),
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
            .padding(bottom = if (controlsVisible) 104.dp else 28.dp),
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
          onSetMarkA = { markAMs = it },
          onSetMarkB = { markBMs = it },
          onClearMarks = {
            markAMs = null
            markBMs = null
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

      if (showSleepTimerDialog) {
        PlayerSleepTimerDialog(
          remainingSeconds = sleepTimerRemainingSec,
          onSelectMinutes = { minutes ->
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

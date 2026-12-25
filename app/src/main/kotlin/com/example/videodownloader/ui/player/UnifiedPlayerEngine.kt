package com.example.videodownloader.ui.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.videodownloader.MainActivity
import com.example.videodownloader.StandalonePlayerActivity
import com.example.videodownloader.data.DownloadedItem
import java.io.ByteArrayOutputStream
import java.util.IdentityHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Process-wide single-ExoPlayer engine hosted by [BackgroundAudioPlaybackService].
 *
 * Key invariants verified by audit:
 * - Only the active single [MediaItem] is loaded in [ExoPlayer]; [UnifiedPlayerEngine] owns the
 *   playlist so STATE_ENDED always enforces autoPlayNext, shuffle, repeat, clearPosition, and markWatched.
 * - `_state` is always updated BEFORE calling `exo.setMediaItem(...)` so synchronous
 *   `onIsPlayingChanged(false)` never corrupts the previous item's saved position.
 * - [ServiceSessionPlayer] wraps every registered listener so raw ExoPlayer metadata/commands
 *   never clobber custom artwork/title or playlist prev/next availability.
 * - [isServiceStopping] + `activeClientToken` guards eliminate close/reopen and Activity-switch races.
 */
@OptIn(UnstableApi::class)
object UnifiedPlayerEngine {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val artworkExecutor = Executors.newSingleThreadExecutor()
  private val clientTokenSeq = AtomicLong(1L)
  private val noticeIdSeq = AtomicLong(1L)
  private val subtitleTokenSeq = AtomicInteger(0)
  private val chaptersTokenSeq = AtomicInteger(0)

  private val _state = MutableStateFlow(PlayerEngineState())
  val state: StateFlow<PlayerEngineState> = _state.asStateFlow()

  private val _exoPlayerFlow = MutableStateFlow<ExoPlayer?>(null)
  val exoPlayerFlow: StateFlow<ExoPlayer?> = _exoPlayerFlow.asStateFlow()

  private val _artworkBitmap = MutableStateFlow<Bitmap?>(null)
  val artworkBitmap: StateFlow<Bitmap?> = _artworkBitmap.asStateFlow()

  @Volatile
  private var appContext: Context? = null

  @Volatile
  private var activeService: BackgroundAudioPlaybackService? = null

  @Volatile
  private var activeClientToken: Long? = null

  @Volatile
  private var lastReturnToStandalone: Boolean = false

  @Volatile
  private var isServiceStopping: Boolean = false

  private var exoPlayer: ExoPlayer? = null
  private var sessionPlayer: ServiceSessionPlayer? = null
  private var prefsStore: PlaybackPreferencesStore? = null
  private var screenOnReceiver: BroadcastReceiver? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var enhancerAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
  private var countedPlayForKey: String? = null
  private var pendingResumeCheckMs: Long = 0L
  private var pendingResumeTargetMs: Long = 0L
  private var lastPersistedAtMs: Long = 0L
  private var artworkRequestedId: String? = null
  private var currentArtworkBytes: ByteArray? = null
  private var currentSubtitleConfig: MediaItem.SubtitleConfiguration? = null
  private var activeStreamItemId: String? = null
  private var playNextIds: List<String> = emptyList()
  private var appliedSeriesPrefsForKey: String? = null
  private var activeSeriesPref: SeriesPlaybackPref? = null
  private var tempSpeedBoostActive: Boolean = false
  private var videoTrackDetachedForBg: Boolean = false
  private var pendingLoad: PendingLoad? = null
  private var onSessionPlayerSwapped: ((Player) -> Unit)? = null
  private var onSessionActivityChanged: ((Boolean) -> Unit)? = null

  private data class PendingLoad(
    val clientToken: Long,
    val playlist: List<DownloadedItem>,
    val startIndex: Int,
    val returnToStandalonePlayer: Boolean,
  )

  private val playerListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        _state.update { it.copy(isPlaying = isPlaying) }
        if (!isPlaying) {
          val exo = exoPlayer
          if (exo != null && exo.playbackState != Player.STATE_ENDED) {
            persistCurrentPosition(async = true)
          }
        }
        updatePollLoop()
      }

      override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        _state.update { it.copy(playWhenReady = playWhenReady) }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        val exo = exoPlayer ?: return
        _state.update {
          it.copy(
            playbackState = playbackState,
            isBuffering = playbackState == Player.STATE_BUFFERING,
            durationMs = exo.duration.coerceAtLeast(0L).takeIf { d -> d > 0L } ?: it.durationMs,
          )
        }
        when (playbackState) {
          Player.STATE_READY -> handleReadyState(exo)
          Player.STATE_ENDED -> handleEndedState(exo)
          else -> Unit
        }
        updatePollLoop()
      }

      override fun onTracksChanged(tracks: Tracks) {
        _state.update { it.copy(currentTracks = tracks) }
        exoPlayer?.let { applySeriesTrackPrefsIfReady(it, tracks) }
      }

      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          _state.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
        }
      }

      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        syncLoudnessEnhancer(audioSessionId, _state.value.volumeBoostPercent)
      }

      override fun onPlayerError(error: PlaybackException) {
        // Persist last known position BEFORE flipping hasError = true.
        persistCurrentPosition(async = true)
        val exo = exoPlayer
        tempSpeedBoostActive = false
        val restoreSpeed = _state.value.playbackSpeed
        exo?.setPlaybackSpeed(restoreSpeed)
        _state.update {
          it.copy(
            hasError = true,
            lastErrorCode = error.errorCode,
            errorCategory = PlayerErrorHelper.classifyErrorCode(error.errorCode),
            errorCodeName = error.errorCodeName,
            lastErrorPositionMs = (exo?.currentPosition ?: it.currentPositionMs).coerceAtLeast(0L),
            isBuffering = false,
          )
        }
        updatePollLoop()
      }
    }

  private val pollRunnable =
    object : Runnable {
      override fun run() {
        val exo = exoPlayer ?: return
        val st = _state.value
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val dur = exo.duration.coerceAtLeast(0L)

        // Enforce A->B loop inside the service so it survives screen lock & UI recomposition.
        val a = st.markAMs
        val b = st.markBMs
        val effectivePos =
          if (st.abLoopEnabled && a != null && b != null && b > a && pos >= b) {
            exo.seekTo(a)
            a
          } else {
            pos
          }

        _state.update {
          it.copy(
            currentPositionMs = effectivePos,
            durationMs = if (dur > 0L) dur else it.durationMs,
          )
        }

        // Check Doze-safe sleep timer deadline against monotonic elapsedRealtime.
        val deadline = st.sleepTimerDeadlineElapsedMs
        if (deadline != null && SystemClock.elapsedRealtime() >= deadline) {
          fireSleepTimer()
          return
        }

        if (st.isPlaying) {
          val now = System.currentTimeMillis()
          if (now - lastPersistedAtMs >= PERSIST_INTERVAL_MS) {
            lastPersistedAtMs = now
            persistCurrentPosition(async = true)
          }
          mainHandler.postDelayed(this, POLL_PLAYING_MS)
        } else if (deadline != null) {
          mainHandler.postDelayed(this, POLL_PAUSED_MS)
        }
      }
    }

  private val sleepTimerRunnable: Runnable =
    object : Runnable {
      override fun run() {
        val deadline = _state.value.sleepTimerDeadlineElapsedMs ?: return
        val remaining = deadline - SystemClock.elapsedRealtime()
        if (remaining <= 0L) {
          fireSleepTimer()
        } else {
          mainHandler.postDelayed(this, remaining)
        }
      }
    }

  fun acquireClientToken(): Long = clientTokenSeq.getAndIncrement()

  fun isLastReturnToStandalone(): Boolean = lastReturnToStandalone

  fun clearStoppingFlag() {
    isServiceStopping = false
  }

  /** Called by [BackgroundAudioPlaybackService.onCreate]. */
  fun attachService(
    service: BackgroundAudioPlaybackService,
    onPlayerSwapped: (Player) -> Unit,
    onSessionActivity: (Boolean) -> Unit,
  ): Player {
    val ctx = service.applicationContext
    appContext = ctx
    activeService = service
    isServiceStopping = false
    onSessionPlayerSwapped = onPlayerSwapped
    onSessionActivityChanged = onSessionActivity
    val store = PlaybackPreferencesStore(ctx).also { prefsStore = it }
    val settings = store.loadSettings()

    if (exoPlayer == null) {
      _state.update {
        it.copy(
          playbackSpeed = settings.playbackSpeed,
          repeatCycle = settings.repeatCycle,
          shuffleEnabled = settings.shuffleEnabled,
          autoPlayNextEnabled = settings.autoPlayNextEnabled,
          backgroundVideoAudioEnabled = settings.backgroundVideoAudioEnabled,
          preferSoftwareDecoder = settings.preferSoftwareDecoder,
          volumeBoostPercent = settings.volumeBoostPercent,
        )
      }
      val exo = createExoPlayer(ctx, settings.preferSoftwareDecoder)
      exo.addListener(playerListener)
      exoPlayer = exo
      _exoPlayerFlow.value = exo
    }

    val sp = sessionPlayer ?: createSessionPlayer(exoPlayer!!).also { sessionPlayer = it }
    registerScreenOnReceiver(ctx)

    pendingLoad?.let { load ->
      pendingLoad = null
      executeLoadPlaylist(load)
    }

    return sp
  }

  /** Called by [BackgroundAudioPlaybackService.onDestroy]. */
  fun detachService(service: BackgroundAudioPlaybackService) {
    if (activeService !== service) return
    mainHandler.removeCallbacks(pollRunnable)
    mainHandler.removeCallbacks(sleepTimerRunnable)
    subtitleTokenSeq.incrementAndGet()
    chaptersTokenSeq.incrementAndGet()
    persistCurrentPosition(async = false)
    releaseActiveStreamBridgeIfIdle()
    appContext?.cacheDir?.let { dir ->
      ioScope.launch { AdjacentSubtitleFinder.cleanupShiftedSubtitleCache(dir) }
    }
    unregisterScreenOnReceiver()
    releaseLoudnessEnhancer()
    exoPlayer?.let { exo ->
      exo.removeListener(playerListener)
      exo.release()
    }
    exoPlayer = null
    _exoPlayerFlow.value = null
    sessionPlayer = null
    activeService = null
    onSessionPlayerSwapped = null
    onSessionActivityChanged = null
    activeClientToken = null
    videoTrackDetachedForBg = false
    tempSpeedBoostActive = false
    pendingResumeCheckMs = 0L
    pendingResumeTargetMs = 0L
    lastPersistedAtMs = 0L
    lastReturnToStandalone = false
    isServiceStopping = false
    pendingLoad = null
    artworkRequestedId = null
    currentArtworkBytes = null
    _artworkBitmap.value = null
    currentSubtitleConfig = null
    countedPlayForKey = null
    playNextIds = emptyList()
    appliedSeriesPrefsForKey = null
    activeSeriesPref = null
    _state.value = PlayerEngineState()
  }

  /** Ensures [BackgroundAudioPlaybackService] is started and claims client ownership. */
  fun openPlaylist(
    context: Context,
    clientToken: Long,
    playlist: List<DownloadedItem>,
    startIndex: Int,
    returnToStandalonePlayer: Boolean,
  ) {
    if (playlist.isEmpty()) return
    val ctx = context.applicationContext
    appContext = ctx
    activeClientToken = clientToken
    lastReturnToStandalone = returnToStandalonePlayer
    onSessionActivityChanged?.invoke(returnToStandalonePlayer)

    val request =
      PendingLoad(
        clientToken = clientToken,
        playlist = playlist,
        startIndex = startIndex.coerceIn(0, playlist.lastIndex),
        returnToStandalonePlayer = returnToStandalonePlayer,
      )

    if (isServiceStopping || activeService == null || exoPlayer == null) {
      pendingLoad = request
      val intent =
        Intent(ctx, BackgroundAudioPlaybackService::class.java).apply {
          action = BackgroundAudioPlaybackService.ACTION_START_UNIFIED
        }
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          ctx.startForegroundService(intent)
        } else {
          ctx.startService(intent)
        }
      } catch (e: Exception) {
        pendingLoad = null
        _state.update {
          it.copy(
            currentItem = playlist[request.startIndex],
            currentItemKey = PlayerResumePolicy.buildKey(playlist[request.startIndex].id, playlist[request.startIndex].contentUri),
            playlist = playlist,
            currentIndex = request.startIndex,
            hasError = true,
            isBuffering = false,
            errorCategory = PlayerErrorCategory.UNKNOWN,
            errorCodeName = e.javaClass.simpleName,
          )
        }
      }
      return
    }
    executeLoadPlaylist(request)
  }

  /** Releases client ownership when the UI Composable is disposed. */
  fun releaseClient(
    clientToken: Long,
    stopIfUnowned: Boolean,
  ) {
    if (activeClientToken != clientToken) return
    activeClientToken = null
    persistCurrentPosition(async = true)
    if (stopIfUnowned) {
      val st = _state.value
      val keepInBg =
        !st.hasError &&
          st.playWhenReady &&
          (st.isAudioOnly || st.backgroundVideoAudioEnabled)
      if (!keepInBg) {
        exoPlayer?.pause()
      }
    }
  }

  fun onUiStart(clientToken: Long, returnToStandalonePlayer: Boolean) {
    // Do not steal ownership from another Activity that is actively running playback.
    if (activeClientToken != null && activeClientToken != clientToken) return
    val reclaimed = activeClientToken == null
    activeClientToken = clientToken
    lastReturnToStandalone = returnToStandalonePlayer
    onSessionActivityChanged?.invoke(returnToStandalonePlayer)
    val exo = exoPlayer ?: return
    val wasMinimized = _state.value.isMinimizedToMiniPlayer
    if (wasMinimized) {
      _state.update { it.copy(isMinimizedToMiniPlayer = false) }
    }
    if (videoTrackDetachedForBg && !_state.value.isAudioOnly) {
      videoTrackDetachedForBg = false
      exo.trackSelectionParameters =
        exo.trackSelectionParameters
          .buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
          .build()
    }
    if ((reclaimed || wasMinimized || !_state.value.isAudioOnly) && exo.mediaItemCount > 0) {
      _state.update { it.copy(surfaceRebindTick = it.surfaceRebindTick + 1L) }
    }
  }

  fun onUiPause(clientToken: Long, inPipMode: Boolean, isFinishing: Boolean) {
    if (activeClientToken != clientToken) return
    if (tempSpeedBoostActive) {
      tempSpeedBoostActive = false
      exoPlayer?.setPlaybackSpeed(_state.value.playbackSpeed)
    }
    val st = _state.value
    val keepInBg = st.isAudioOnly || st.backgroundVideoAudioEnabled
    if (!inPipMode && (!keepInBg || isFinishing)) {
      persistCurrentPosition(async = true)
      exoPlayer?.pause()
    }
  }

  fun onUiStop(
    clientToken: Long,
    inPipMode: Boolean,
    closedFromPip: Boolean,
    isChangingConfigurations: Boolean,
  ) {
    val st = _state.value
    val exo = exoPlayer ?: return
    val action =
      PlayerLifecyclePolicy.resolveOnStopAction(
        isOwner = activeClientToken == clientToken,
        isChangingConfigurations = isChangingConfigurations,
        inPipMode = inPipMode,
        closedFromPip = closedFromPip,
        isAudioOnly = st.isAudioOnly,
        backgroundVideoAudioEnabled = st.backgroundVideoAudioEnabled,
        shouldKeepPlaying = exo.isPlaying || exo.playWhenReady,
        hasError = st.hasError,
      )
    when (action) {
      PlayerLifecyclePolicy.StopAction.IGNORE_NON_OWNER,
      PlayerLifecyclePolicy.StopAction.KEEP_IN_PIP,
      -> Unit
      PlayerLifecyclePolicy.StopAction.DETACH_VIDEO_KEEP_AUDIO -> {
        persistCurrentPosition(async = true)
        if (!st.isAudioOnly && !videoTrackDetachedForBg) {
          // Detach ONLY the video track while keeping ExoPlayer & audio running with 0.00 ms gap.
          videoTrackDetachedForBg = true
          exo.trackSelectionParameters =
            exo.trackSelectionParameters
              .buildUpon()
              .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
              .build()
        }
      }
      PlayerLifecyclePolicy.StopAction.PAUSE_AND_SAVE -> {
        persistCurrentPosition(async = true)
        exo.pause()
      }
    }
  }

  fun onForegroundServiceStartBlocked() {
    persistCurrentPosition(async = true)
    exoPlayer?.pause()
  }

  fun onTaskRemoved(): Boolean {
    persistCurrentPosition(async = false)
    val exo = exoPlayer
    val st = _state.value
    return PlayerLifecyclePolicy.shouldStopOnTaskRemoved(
      hasActiveClient = activeClientToken != null,
      isPlayingOrReady = exo?.playWhenReady == true,
      hasMediaItems = (exo?.mediaItemCount ?: 0) > 0,
      isAudioOnly = st.isAudioOnly,
      backgroundVideoAudioEnabled = st.backgroundVideoAudioEnabled,
      hasError = st.hasError,
      isEnded = exo?.playbackState == Player.STATE_ENDED,
    )
  }

  /**
   * Collapses the fullscreen player into the persistent in-app mini-player bar.
   * For video items, disables ONLY [C.TRACK_TYPE_VIDEO] so audio keeps playing with 0 ms gap.
   */
  fun collapseToMiniPlayer(clientToken: Long) {
    if (activeClientToken != null && activeClientToken != clientToken) return
    val exo = exoPlayer ?: return
    val st = _state.value
    if (st.currentItem == null || st.hasError) return
    persistCurrentPosition(async = true)
    if (!st.isAudioOnly && !videoTrackDetachedForBg) {
      videoTrackDetachedForBg = true
      exo.trackSelectionParameters =
        exo.trackSelectionParameters
          .buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
          .build()
    }
    activeClientToken = null
    _state.update { it.copy(isMinimizedToMiniPlayer = true) }
  }

  /** Stops playback unconditionally from the mini-player close button. */
  fun stopFromMiniPlayer() {
    stopPlaybackAndClear(activeClientToken ?: -1L)
    _state.value = PlayerEngineState()
  }

  fun stopPlaybackAndClear(clientToken: Long) {
    // Only the active owner may stop playback; closing a stale Activity dialog must not kill the live one.
    if (activeClientToken != null && activeClientToken != clientToken) return
    activeClientToken = null
    isServiceStopping = true
    pendingLoad = null
    persistCurrentPosition(async = false)
    exoPlayer?.let { exo ->
      exo.stop()
      exo.clearMediaItems()
    }
    releaseActiveStreamBridgeIfIdle()
    artworkRequestedId = null
    currentArtworkBytes = null
    _artworkBitmap.value = null
    _state.value = PlayerEngineState()
    activeService?.stopSelf()
  }

  fun togglePlayPause() {
    val exo = exoPlayer ?: return
    if (exo.playbackState == Player.STATE_ENDED) {
      exo.seekTo(0L)
      exo.play()
    } else if (exo.isPlaying) {
      exo.pause()
    } else {
      exo.play()
    }
  }

  fun play() {
    val exo = exoPlayer ?: return
    if (exo.playbackState == Player.STATE_ENDED) {
      exo.seekTo(0L)
    }
    exo.play()
  }

  fun pause() {
    persistCurrentPosition(async = true)
    exoPlayer?.pause()
  }

  fun seekTo(positionMs: Long) {
    val exo = exoPlayer ?: return
    pendingResumeTargetMs = 0L
    val maxDur = exo.duration.coerceAtLeast(0L)
    val target = positionMs.coerceAtLeast(0L).let { if (maxDur > 0L) it.coerceAtMost(maxDur) else it }
    exo.seekTo(target)
    _state.update { it.copy(currentPositionMs = target) }
  }

  fun seekBy(deltaMs: Long) {
    val exo = exoPlayer ?: return
    seekTo(exo.currentPosition.coerceAtLeast(0L) + deltaMs)
  }

  fun selectItem(item: DownloadedItem) {
    val st = _state.value
    playNextIds = playNextIds.filterNot { it == item.id }
    val idx = st.playlist.indexOfFirst { it.id == item.id }
    val token = activeClientToken ?: acquireClientToken().also { activeClientToken = it }
    if (idx >= 0) {
      loadSingleItemIntoExo(
        playlist = st.playlist,
        targetIndex = idx,
        forceReload = true,
      )
    } else {
      playNextIds = emptyList()
      executeLoadPlaylist(PendingLoad(token, listOf(item), 0, lastReturnToStandalone))
    }
  }

  /**
   * Inserts or moves [item] immediately after the currently playing item without interrupting ExoPlayer.
   */
  fun enqueuePlayNext(item: DownloadedItem): EnqueueNextResult {
    val st = _state.value
    if (st.currentItem == null || st.playlist.isEmpty() || exoPlayer == null) {
      return EnqueueNextResult.EMPTY_QUEUE
    }
    val updated =
      PlayerPlaylistHelper.enqueuePlayNext(
        playlist = st.playlist,
        currentIndex = st.currentIndex,
        item = item,
        playNextIds = playNextIds,
        idSelector = { it.id },
      )
    if (updated.result == EnqueueNextResult.ADDED_NEXT) {
      playNextIds = updated.playNextIds
      _state.update {
        it.copy(
          playlist = updated.playlist,
          currentIndex = updated.currentIndex,
        )
      }
      updateSessionPlayerMetadata()
    }
    return updated.result
  }

  fun selectPrevious() {
    val st = _state.value
    val prevIdx = PlayerPlaylistHelper.previousIndex(st.currentIndex, st.playlist.size, st.repeatCycle, st.shuffleEnabled) ?: return
    st.playlist.getOrNull(prevIdx)?.let { selectItem(it) }
  }

  fun selectNext() {
    val st = _state.value
    val (queuedIdx, remaining) =
      PlayerPlaylistHelper.popPlayNextIndex(
        playlist = st.playlist,
        currentIndex = st.currentIndex,
        playNextIds = playNextIds,
        idSelector = { it.id },
      )
    if (queuedIdx != null) {
      playNextIds = remaining
      st.playlist.getOrNull(queuedIdx)?.let {
        loadSingleItemIntoExo(playlist = st.playlist, targetIndex = queuedIdx, forceReload = true)
      }
      return
    }
    playNextIds = emptyList()
    val nextIdx =
      PlayerPlaylistHelper.nextIndex(
        currentIndex = st.currentIndex,
        size = st.playlist.size,
        repeatCycle = st.repeatCycle,
        shuffleEnabled = st.shuffleEnabled,
      ) ?: return
    st.playlist.getOrNull(nextIdx)?.let { selectItem(it) }
  }

  fun setMuted(muted: Boolean) {
    exoPlayer?.volume = if (muted) 0f else 1f
    _state.update { it.copy(isMuted = muted) }
  }

  fun toggleMute() = setMuted(!_state.value.isMuted)

  fun setPlaybackSpeed(speed: Float) {
    val snapped = PlayerSpeedHelper.snapSpeed(speed)
    prefsStore?.savePlaybackSpeed(snapped)
    _state.update { it.copy(playbackSpeed = snapped) }
    if (!tempSpeedBoostActive) {
      exoPlayer?.setPlaybackSpeed(snapped)
    }
  }

  fun setTempSpeedBoost(active: Boolean) {
    if (tempSpeedBoostActive == active) return
    tempSpeedBoostActive = active
    exoPlayer?.setPlaybackSpeed(if (active) 2f else _state.value.playbackSpeed)
  }

  fun setRepeatCycle(cycle: RepeatCycle) {
    prefsStore?.saveRepeatCycle(cycle)
    _state.update { it.copy(repeatCycle = cycle) }
    exoPlayer?.repeatMode = if (cycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    updateSessionPlayerMetadata()
  }

  fun setShuffleEnabled(enabled: Boolean) {
    prefsStore?.saveShuffleEnabled(enabled)
    _state.update { it.copy(shuffleEnabled = enabled) }
    updateSessionPlayerMetadata()
  }

  fun setAutoPlayNextEnabled(enabled: Boolean) {
    prefsStore?.saveAutoPlayNextEnabled(enabled)
    _state.update { it.copy(autoPlayNextEnabled = enabled) }
  }

  fun setBackgroundVideoAudioEnabled(enabled: Boolean) {
    prefsStore?.saveBackgroundVideoAudioEnabled(enabled)
    _state.update { it.copy(backgroundVideoAudioEnabled = enabled) }
  }

  fun setVolumeBoostPercent(percent: Int) {
    val sanitized = VolumeBoostHelper.sanitizePercent(percent)
    prefsStore?.saveVolumeBoostPercent(sanitized)
    _state.update { it.copy(volumeBoostPercent = sanitized) }
    val sessionId = exoPlayer?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
    syncLoudnessEnhancer(sessionId, sanitized)
  }

  fun setSleepTimerMinutes(minutes: Int?) {
    mainHandler.removeCallbacks(sleepTimerRunnable)
    val deadline = minutes?.takeIf { it > 0 }?.let { SystemClock.elapsedRealtime() + it * 60_000L }
    _state.update { it.copy(sleepTimerDeadlineElapsedMs = deadline) }
    if (deadline != null) {
      mainHandler.postDelayed(sleepTimerRunnable, deadline - SystemClock.elapsedRealtime())
    }
    updatePollLoop()
  }

  fun setMarkA(posMs: Long?) {
    _state.update { it.copy(markAMs = posMs) }
  }

  fun setMarkB(posMs: Long?) {
    _state.update { it.copy(markBMs = posMs) }
  }

  fun toggleAbLoop() {
    _state.update { it.copy(abLoopEnabled = !it.abLoopEnabled) }
    updatePollLoop()
  }

  fun clearAbMarks() {
    _state.update { it.copy(markAMs = null, markBMs = null, abLoopEnabled = false) }
  }

  fun dismissResumeBanner() {
    _state.update { it.copy(resumedFromMs = null) }
  }

  fun startOverFromBeginning() {
    pendingResumeTargetMs = 0L
    val key = _state.value.currentItemKey
    if (key.isNotBlank()) {
      prefsStore?.clearPosition(key)
    }
    exoPlayer?.seekTo(0L)
    _state.update { it.copy(currentPositionMs = 0L, resumedFromMs = null) }
  }

  fun consumeToastNotice(id: Long) {
    _state.update { if (it.toastEvent?.id == id) it.copy(toastEvent = null) else it }
  }

  fun selectAudioTrack(selected: PlayerTrackItem) {
    val exo = exoPlayer ?: return
    val st = _state.value
    val group = st.currentTracks.groups.getOrNull(selected.groupIndex) ?: return
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, selected.trackIndex))
        .build()
    st.currentSeriesKey?.let { seriesKey ->
      val fmt = group.getTrackFormat(selected.trackIndex)
      prefsStore?.updateSeriesAudioPref(seriesKey, fmt.language, fmt.label)
      activeSeriesPref = prefsStore?.loadSeriesPref(seriesKey)
    }
  }

  fun selectSubtitleTrack(selected: PlayerTrackItem) {
    val exo = exoPlayer ?: return
    val st = _state.value
    val group = st.currentTracks.groups.getOrNull(selected.groupIndex) ?: return
    // Cancel any pending autoSub attachment so it cannot override manual embedded track choice.
    subtitleTokenSeq.incrementAndGet()
    _state.update { it.copy(subtitlesDisabled = false) }
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, selected.trackIndex))
        .build()
    st.currentSeriesKey?.let { seriesKey ->
      val fmt = group.getTrackFormat(selected.trackIndex)
      prefsStore?.updateSeriesSubtitlePref(seriesKey, SeriesSubtitleMode.TRACK, fmt.language, fmt.label)
      activeSeriesPref = prefsStore?.loadSeriesPref(seriesKey)
    }
  }

  fun disableSubtitles() {
    val exo = exoPlayer ?: return
    val st = _state.value
    subtitleTokenSeq.incrementAndGet()
    _state.update { it.copy(subtitlesDisabled = true) }
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        .build()
    st.currentSeriesKey?.let { seriesKey ->
      prefsStore?.updateSeriesSubtitlePref(seriesKey, SeriesSubtitleMode.OFF)
      activeSeriesPref = prefsStore?.loadSeriesPref(seriesKey)
    }
  }

  fun setSkipOpeningSecondsForCurrentSeries(seconds: Int) {
    val clean = SeriesPlaybackPref.sanitizeSkipSeconds(seconds)
    _state.update { it.copy(skipOpeningSec = clean) }
    _state.value.currentSeriesKey?.let { seriesKey ->
      prefsStore?.updateSeriesSkipOpeningSec(seriesKey, clean)
      activeSeriesPref = prefsStore?.loadSeriesPref(seriesKey)
    }
  }

  fun loadExternalSubtitle(uri: Uri, displayName: String, mimeType: String) {
    val exo = exoPlayer ?: return
    val st = _state.value
    val item = st.currentItem ?: return
    val reqToken = subtitleTokenSeq.incrementAndGet()
    val subTrack = ExternalSubtitleTrack(uri = uri, displayName = displayName, mimeType = mimeType)
    val subConfig =
      MediaItem.SubtitleConfiguration.Builder(uri)
        .setMimeType(mimeType)
        .setLabel(displayName)
        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        .build()
    currentSubtitleConfig = subConfig
    _state.update {
      it.copy(
        externalSubtitle = subTrack,
        subtitleOffsetMs = 0L,
        subtitlesDisabled = false,
        hasError = false,
        isBuffering = true,
        toastEvent = PlayerEngineNotice(noticeIdSeq.getAndIncrement(), PlayerEngineNotice.Kind.EXTERNAL_SUB_LOADED, displayName),
      )
    }
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        .build()
    replaceCurrentMediaItemWithSubtitle(exo, item, subConfig, expectedToken = reqToken)
  }

  fun setSubtitleOffset(nextOffsetMs: Long) {
    val ctx = appContext ?: return
    val st = _state.value
    val activeSub = st.externalSubtitle ?: return
    val item = st.currentItem ?: return
    val itemKey = st.currentItemKey
    val reqToken = subtitleTokenSeq.incrementAndGet()
    _state.update { it.copy(subtitleOffsetMs = nextOffsetMs) }
    ioScope.launch {
      val shiftedUri = AdjacentSubtitleFinder.createShiftedSubtitleUri(ctx, activeSub, nextOffsetMs) ?: return@launch
      withContext(Dispatchers.Main) {
        if (subtitleTokenSeq.get() != reqToken) return@withContext
        if (_state.value.currentItemKey != itemKey) return@withContext
        val exo = exoPlayer ?: return@withContext
        val subConfig =
          MediaItem.SubtitleConfiguration.Builder(shiftedUri)
            .setMimeType(activeSub.mimeType)
            .setLabel(activeSub.displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        currentSubtitleConfig = subConfig
        _state.update { it.copy(hasError = false, isBuffering = true) }
        replaceCurrentMediaItemWithSubtitle(exo, item, subConfig, expectedToken = reqToken)
      }
    }
  }

  fun retryCurrentItem(seekPositionMs: Long) {
    val exo = exoPlayer ?: return
    _state.update { it.copy(hasError = false, isBuffering = true) }
    exo.seekTo(seekPositionMs.coerceAtLeast(0L))
    exo.prepare()
    exo.playWhenReady = true
  }

  /**
   * Rebuilds the service-owned ExoPlayer in place to toggle HW/SW decoders while preserving
   * active item, position, playWhenReady, speed, mute, repeat, shuffle, subtitles, and LoudnessEnhancer.
   */
  fun toggleDecoderMode(seekPositionMs: Long) {
    val ctx = appContext ?: return
    val oldExo = exoPlayer ?: return
    val st = _state.value
    val activeItem = st.currentItem
    val nextSoftware = !st.preferSoftwareDecoder
    prefsStore?.savePreferSoftwareDecoder(nextSoftware)

    val wasPlayWhenReady = PlayerLifecyclePolicy.shouldKeepDecoderPlayWhenReady(oldExo.playWhenReady)
    val savedTrackParams = oldExo.trackSelectionParameters
    val keepPos = seekPositionMs.coerceAtLeast(0L)
    if (!st.isPositionTrackingReady) {
      pendingResumeCheckMs = 0L
      pendingResumeTargetMs = 0L
    }

    releaseLoudnessEnhancer()
    oldExo.removeListener(playerListener)

    val newExo = createExoPlayer(ctx, nextSoftware)
    newExo.addListener(playerListener)
    exoPlayer = newExo

    val newSessionPlayer = createSessionPlayer(newExo)
    sessionPlayer = newSessionPlayer

    _state.update {
      it.copy(
        preferSoftwareDecoder = nextSoftware,
        hasError = false,
        isBuffering = activeItem != null,
      )
    }

    if (activeItem != null) {
      val mediaItem = buildSingleMediaItem(activeItem, currentSubtitleConfig)
      newExo.trackSelectionParameters = savedTrackParams
      newExo.setMediaItem(mediaItem, keepPos)
      newExo.setPlaybackSpeed(if (tempSpeedBoostActive) 2f else st.playbackSpeed)
      newExo.volume = if (st.isMuted) 0f else 1f
      newExo.repeatMode = if (st.repeatCycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
      newExo.prepare()
      newExo.playWhenReady = wasPlayWhenReady
    }

    // Populate metadata BEFORE handing the new session player to MediaSession.
    updateSessionPlayerMetadata(newSessionPlayer)
    onSessionPlayerSwapped?.invoke(newSessionPlayer)
    _exoPlayerFlow.value = newExo

    // Release the old player ONLY AFTER MediaSession and PlayerView have swapped away from it.
    oldExo.release()
    syncLoudnessEnhancer(newExo.audioSessionId, st.volumeBoostPercent)
  }

  fun persistCurrentPosition(async: Boolean) {
    val store = prefsStore ?: return
    val exo = exoPlayer ?: return
    val st = _state.value
    if (!st.isPositionTrackingReady || st.hasError || exo.playbackState == Player.STATE_ENDED) return
    val key = st.currentItemKey
    if (key.isBlank()) return
    val pos = exo.currentPosition.coerceAtLeast(0L)
    val dur = exo.duration.coerceAtLeast(0L)
    if (pos > 0L || dur > 0L) {
      if (async) {
        store.savePositionAsync(key = key, positionMs = pos, durationMs = dur)
      } else {
        store.savePosition(key = key, positionMs = pos, durationMs = dur)
      }
    }
  }

  fun buildSessionActivityIntent(returnToStandalonePlayer: Boolean): PendingIntent {
    val ctx = appContext ?: error("UnifiedPlayerEngine not attached")
    val targetClass = if (returnToStandalonePlayer) StandalonePlayerActivity::class.java else MainActivity::class.java
    return PendingIntent.getActivity(
      ctx,
      if (returnToStandalonePlayer) 1 else 0,
      Intent(ctx, targetClass).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun executeLoadPlaylist(request: PendingLoad) {
    val exo = exoPlayer ?: return
    val items = request.playlist
    if (items.isEmpty()) return
    val safeIdx = request.startIndex.coerceIn(0, items.lastIndex)
    val startItem = items[safeIdx]
    val requestedKey = PlayerResumePolicy.buildKey(startItem.id, startItem.contentUri)
    val currentState = _state.value

    // If the exact same item is already live in the service, seamlessly re-attach with ZERO reload.
    val shouldReload =
      PlayerLifecyclePolicy.shouldReloadOnLoadRequest(
        currentItemKey = currentState.currentItemKey.takeIf { it.isNotBlank() },
        requestedItemKey = requestedKey,
        hasMediaItems = exo.mediaItemCount > 0,
        hasError = currentState.hasError,
      )
    if (!shouldReload) {
      // Safe because ExoPlayer only holds the single active item (no internal queue to desync!).
      val newIdx = items.indexOfFirst { it.id == startItem.id }.coerceAtLeast(0)
      val wasMinimized = currentState.isMinimizedToMiniPlayer
      if (currentState.playlist.map { it.id } != items.map { it.id } || currentState.currentIndex != newIdx) {
        playNextIds = emptyList()
        _state.update { it.copy(playlist = items, currentIndex = newIdx, isMinimizedToMiniPlayer = false) }
        updateSessionPlayerMetadata()
      } else if (wasMinimized) {
        _state.update { it.copy(isMinimizedToMiniPlayer = false) }
      }
      if (videoTrackDetachedForBg && !currentState.isAudioOnly) {
        videoTrackDetachedForBg = false
        exo.trackSelectionParameters =
          exo.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .build()
        _state.update { it.copy(surfaceRebindTick = it.surfaceRebindTick + 1L) }
      } else if (wasMinimized && !currentState.isAudioOnly) {
        _state.update { it.copy(surfaceRebindTick = it.surfaceRebindTick + 1L) }
      }
      return
    }

    playNextIds = emptyList()
    loadSingleItemIntoExo(playlist = items, targetIndex = safeIdx, forceReload = true)
  }

  private fun loadSingleItemIntoExo(
    playlist: List<DownloadedItem>,
    targetIndex: Int,
    forceReload: Boolean,
  ) {
    val exo = exoPlayer ?: return
    val store = prefsStore ?: return
    if (playlist.isEmpty()) return
    val safeIdx = targetIndex.coerceIn(0, playlist.lastIndex)
    val targetItem = playlist[safeIdx]
    val targetKey = PlayerResumePolicy.buildKey(targetItem.id, targetItem.contentUri)

    if (!forceReload && targetKey == _state.value.currentItemKey && exo.mediaItemCount > 0) return

    // 1. Persist the previous item's position BEFORE mutating state or calling exo.setMediaItem.
    persistCurrentPosition(async = true)

    // 2. Release old stream headers if switching to a different stream ID.
    val oldStreamId = activeStreamItemId
    val isStream = StreamPlaybackHelper.isStreamItemId(targetItem.id)
    if (oldStreamId != null && oldStreamId != targetItem.id) {
      StreamPlaybackBridge.remove(oldStreamId)
    }
    activeStreamItemId = if (isStream) targetItem.id else null

    // 3. Reset transient per-item flags & load resume position.
    subtitleTokenSeq.incrementAndGet()
    chaptersTokenSeq.incrementAndGet()
    currentSubtitleConfig = null
    artworkRequestedId = null
    currentArtworkBytes = null
    _artworkBitmap.value = null
    countedPlayForKey = null
    appliedSeriesPrefsForKey = null
    videoTrackDetachedForBg = false
    tempSpeedBoostActive = false

    val isAudioOnly = targetItem.mimeType.startsWith("audio/", ignoreCase = true)
    val seriesKey = if (isStream || isAudioOnly) null else SeriesGrouper.extractSeriesKey(targetItem.fileName)
    val seriesPref = seriesKey?.let { store.loadSeriesPref(it) }
    activeSeriesPref = seriesPref
    val disableTextForSeries = seriesPref?.subtitleMode == SeriesSubtitleMode.OFF
    val savedPos = loadSavedPositionFor(targetItem)
    pendingResumeCheckMs = savedPos
    pendingResumeTargetMs = savedPos

    if (!isStream) {
      store.saveLastWatchedUri(targetItem.contentUri)
      if (ExternalMediaHelper.isExternalItemId(targetItem.id)) {
        store.recordRecentExternal(targetItem)
      }
    }

    // 4. Update _state BEFORE exo.setMediaItem so synchronous onIsPlayingChanged(false)
    //    sees isPositionTrackingReady = false and the new item key (no cross-item corruption!).
    val currentState = _state.value
    _state.update {
      it.copy(
        currentItem = targetItem,
        currentItemKey = targetKey,
        playlist = playlist,
        currentIndex = safeIdx,
        isAudioOnly = isAudioOnly,
        isMinimizedToMiniPlayer = false,
        currentPositionMs = savedPos,
        durationMs = 0L,
        videoWidth = 0,
        videoHeight = 0,
        currentTracks = Tracks.EMPTY,
        isBuffering = true,
        hasError = false,
        lastErrorCode = 0,
        errorCategory = PlayerErrorCategory.UNKNOWN,
        errorCodeName = "",
        lastErrorPositionMs = 0L,
        subtitlesDisabled = disableTextForSeries,
        externalSubtitle = null,
        subtitleOffsetMs = 0L,
        markAMs = null,
        markBMs = null,
        abLoopEnabled = false,
        resumedFromMs = null,
        isPositionTrackingReady = false,
        playCounts = store.loadPlayCounts(),
        currentSeriesKey = seriesKey,
        chapters = emptyList(),
        skipOpeningSec = seriesPref?.skipOpeningSec ?: SeriesPlaybackPref.DEFAULT_SKIP_OPENING_SEC,
      )
    }

    // 5. Load ONLY the single target item into ExoPlayer.
    val mediaItem = buildSingleMediaItem(targetItem, subtitleConfig = null)
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disableTextForSeries)
        .build()
    exo.setMediaItem(mediaItem, savedPos)
    exo.setPlaybackSpeed(currentState.playbackSpeed)
    exo.volume = if (currentState.isMuted) 0f else 1f
    exo.repeatMode = if (currentState.repeatCycle == RepeatCycle.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    exo.prepare()
    exo.playWhenReady = true

    updateSessionPlayerMetadata()
    loadArtworkAsync(targetItem, positionMs = savedPos.coerceAtLeast(1_000L), isAudioOnly = isAudioOnly)
    loadChaptersAsync(targetItem, targetKey, isAudioOnly = isAudioOnly, isStream = isStream)
    if (!disableTextForSeries) {
      discoverAdjacentSubtitleAsync(targetItem, targetKey, isAudioOnly = isAudioOnly, isStream = isStream)
    }
  }

  private fun applySeriesTrackPrefsIfReady(exo: ExoPlayer, tracks: Tracks) {
    val st = _state.value
    val itemKey = st.currentItemKey
    val pref = activeSeriesPref ?: return
    if (st.currentSeriesKey == null || itemKey.isBlank() || appliedSeriesPrefsForKey == itemKey) return
    val audioSlots = mutableListOf<Triple<Int, Int, TrackCandidate>>()
    val textSlots = mutableListOf<Triple<Int, Int, TrackCandidate>>()
    tracks.groups.forEachIndexed { groupIdx, group ->
      when (group.type) {
        C.TRACK_TYPE_AUDIO ->
          for (t in 0 until group.length) {
            val f = group.getTrackFormat(t)
            audioSlots += Triple(groupIdx, t, TrackCandidate(f.language, f.label))
          }
        C.TRACK_TYPE_TEXT ->
          for (t in 0 until group.length) {
            val f = group.getTrackFormat(t)
            textSlots += Triple(groupIdx, t, TrackCandidate(f.language, f.label))
          }
      }
    }
    if (audioSlots.isEmpty() && textSlots.isEmpty()) return
    appliedSeriesPrefsForKey = itemKey

    val builder = exo.trackSelectionParameters.buildUpon()
    var changed = false

    val audioMatch =
      SeriesPlaybackHelper.matchTrackIndex(
        candidates = audioSlots.map { it.third },
        targetLang = pref.audioLang,
        targetLabel = pref.audioLabel,
      )
    if (audioMatch != null) {
      val (gIdx, tIdx, _) = audioSlots[audioMatch]
      builder.setOverrideForType(TrackSelectionOverride(tracks.groups[gIdx].mediaTrackGroup, tIdx))
      changed = true
    }

    when (pref.subtitleMode) {
      SeriesSubtitleMode.OFF -> {
        builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        changed = true
      }
      SeriesSubtitleMode.TRACK -> {
        val subMatch =
          SeriesPlaybackHelper.matchTrackIndex(
            candidates = textSlots.map { it.third },
            targetLang = pref.subtitleLang,
            targetLabel = pref.subtitleLabel,
          )
        if (subMatch != null) {
          val (gIdx, tIdx, _) = textSlots[subMatch]
          builder
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(tracks.groups[gIdx].mediaTrackGroup, tIdx))
          changed = true
        }
      }
      SeriesSubtitleMode.DEFAULT -> Unit
    }

    if (changed) {
      exo.trackSelectionParameters = builder.build()
    }
  }

  private fun loadChaptersAsync(
    item: DownloadedItem,
    itemKey: String,
    isAudioOnly: Boolean,
    isStream: Boolean,
  ) {
    if (isAudioOnly || isStream) return
    val ctx = appContext ?: return
    val token = chaptersTokenSeq.incrementAndGet()
    ioScope.launch {
      val raw = MkvChapterParser.readChaptersFromUri(ctx, item.contentUri, item.mimeType)
      if (raw.isEmpty()) return@launch
      withContext(Dispatchers.Main) {
        if (chaptersTokenSeq.get() != token || _state.value.currentItemKey != itemKey) return@withContext
        val filled = SeriesPlaybackHelper.fillChapterEndTimes(raw, _state.value.durationMs)
        _state.update { it.copy(chapters = filled) }
      }
    }
  }

  private fun handleReadyState(exo: ExoPlayer) {
    val st = _state.value
    val store = prefsStore ?: return
    val dur = exo.duration.coerceAtLeast(0L)
    val itemKey = st.currentItemKey

    if (itemKey.isNotBlank() && countedPlayForKey != itemKey) {
      countedPlayForKey = itemKey
      val nextCount = store.incrementPlayCount(itemKey)
      _state.update { it.copy(playCounts = it.playCounts + (itemKey to nextCount)) }
    }

    if (!st.isPositionTrackingReady) {
      val checkMs = pendingResumeCheckMs
      pendingResumeCheckMs = 0L
      val resolved = PlayerResumePolicy.resolveResumePosition(checkMs, dur)
      var resumedBanner: Long? = null
      if (checkMs > 0L && resolved == 0L) {
        store.clearPosition(itemKey)
        exo.seekTo(0L)
      } else if (resolved > 0L) {
        resumedBanner = resolved
      }
      pendingResumeTargetMs = 0L
      _state.update {
        it.copy(
          isPositionTrackingReady = true,
          resumedFromMs = resumedBanner,
          durationMs = if (dur > 0L) dur else it.durationMs,
          chapters =
            if (dur > 0L && it.chapters.isNotEmpty()) {
              SeriesPlaybackHelper.fillChapterEndTimes(it.chapters, dur)
            } else {
              it.chapters
            },
        )
      }
    }
    applySeriesTrackPrefsIfReady(exo, exo.currentTracks)
    syncLoudnessEnhancer(exo.audioSessionId, st.volumeBoostPercent)
  }

  private fun handleEndedState(exo: ExoPlayer) {
    val st = _state.value
    val store = prefsStore ?: return
    val finishedItem = st.currentItem ?: return
    val finishedKey = st.currentItemKey

    if (finishedKey.isNotBlank()) {
      store.clearPosition(finishedKey)
    }
    if (!StreamPlaybackHelper.isStreamItemId(finishedItem.id)) {
      store.markWatched(finishedItem.contentUri)
    }
    _state.update { it.copy(resumedFromMs = null) }

    if (st.repeatCycle == RepeatCycle.ONE) return
    val shouldAdvance = st.repeatCycle != RepeatCycle.OFF || st.autoPlayNextEnabled
    if (!shouldAdvance) return

    val (queuedIdx, remaining) =
      PlayerPlaylistHelper.popPlayNextIndex(
        playlist = st.playlist,
        currentIndex = st.currentIndex,
        playNextIds = playNextIds,
        idSelector = { it.id },
      )
    if (queuedIdx != null) {
      playNextIds = remaining
      loadSingleItemIntoExo(st.playlist, queuedIdx, forceReload = true)
      return
    }
    playNextIds = emptyList()

    val targetIdx =
      PlayerPlaylistHelper.nextIndex(
        currentIndex = st.currentIndex,
        size = st.playlist.size,
        repeatCycle = st.repeatCycle,
        shuffleEnabled = st.shuffleEnabled,
      ) ?: return

    if (st.playlist.size == 1 && st.repeatCycle == RepeatCycle.ALL) {
      exo.seekTo(0L)
      exo.play()
    } else {
      loadSingleItemIntoExo(st.playlist, targetIdx, forceReload = true)
    }
  }

  private fun replaceCurrentMediaItemWithSubtitle(
    exo: ExoPlayer,
    item: DownloadedItem,
    subConfig: MediaItem.SubtitleConfiguration,
    expectedToken: Int,
  ) {
    if (subtitleTokenSeq.get() != expectedToken) return
    val keepPos = maxOf(exo.currentPosition.coerceAtLeast(0L), pendingResumeTargetMs)
    val wasPlaying = exo.playWhenReady
    val rebuilt = buildSingleMediaItem(item, subConfig)
    exo.setMediaItem(rebuilt, keepPos)
    exo.prepare()
    exo.playWhenReady = wasPlaying
  }

  private fun discoverAdjacentSubtitleAsync(
    item: DownloadedItem,
    itemKey: String,
    isAudioOnly: Boolean,
    isStream: Boolean,
  ) {
    val ctx = appContext ?: return
    if (isAudioOnly || isStream) return
    val reqToken = subtitleTokenSeq.get()
    ioScope.launch {
      val autoSub = AdjacentSubtitleFinder.findAdjacentSubtitle(ctx, item.contentUri, item.fileName) ?: return@launch
      withContext(Dispatchers.Main) {
        if (subtitleTokenSeq.get() != reqToken) return@withContext
        val st = _state.value
        if (st.currentItemKey != itemKey || st.subtitlesDisabled || st.externalSubtitle != null) return@withContext
        val exo = exoPlayer ?: return@withContext
        val subCfg =
          MediaItem.SubtitleConfiguration.Builder(autoSub.uri)
            .setMimeType(autoSub.mimeType)
            .setLabel(autoSub.displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        currentSubtitleConfig = subCfg
        _state.update {
          it.copy(
            externalSubtitle = autoSub,
            subtitleOffsetMs = 0L,
            isBuffering = true,
            toastEvent = PlayerEngineNotice(noticeIdSeq.getAndIncrement(), PlayerEngineNotice.Kind.AUTO_SUB_LOADED, autoSub.displayName),
          )
        }
        replaceCurrentMediaItemWithSubtitle(exo, item, subCfg, expectedToken = reqToken)
      }
    }
  }

  private fun loadArtworkAsync(
    item: DownloadedItem,
    positionMs: Long,
    isAudioOnly: Boolean,
  ) {
    val ctx = appContext ?: return
    if (artworkRequestedId == item.id) return
    if (!isAudioOnly && StreamPlaybackHelper.isStreamItemId(item.id)) return
    artworkRequestedId = item.id
    val requestedId = item.id
    artworkExecutor.execute {
      if (_state.value.currentItem?.id != requestedId) return@execute
      val rawResult =
        if (isAudioOnly) {
          extractCompressedAudioArtwork(ctx, item.contentUri)
        } else {
          extractCompressedVideoFrame(ctx, item.contentUri, positionMs)
        } ?: return@execute
      mainHandler.post {
        if (_state.value.currentItem?.id != requestedId) {
          rawResult.second?.recycle()
          return@post
        }
        currentArtworkBytes = rawResult.first
        _artworkBitmap.value = if (isAudioOnly) rawResult.second else null
        if (!isAudioOnly) rawResult.second?.recycle()
        updateSessionPlayerMetadata()
      }
    }
  }

  private fun extractCompressedAudioArtwork(context: Context, contentUri: String): Pair<ByteArray, Bitmap?>? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(contentUri))
      val rawBytes = retriever.embeddedPicture?.takeIf { it.isNotEmpty() } ?: return null
      val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
      compressBitmapForNotification(decoded)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun extractCompressedVideoFrame(
    context: Context,
    contentUri: String,
    positionMs: Long,
  ): Pair<ByteArray, Bitmap?>? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, Uri.parse(contentUri))
      val raw =
        retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: return null
      compressBitmapForNotification(raw)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun compressBitmapForNotification(raw: Bitmap): Pair<ByteArray, Bitmap?>? {
    val maxSide = 512
    val scaled =
      if (raw.width > maxSide || raw.height > maxSide) {
        val scale = maxSide.toFloat() / maxOf(raw.width, raw.height).toFloat()
        val w = (raw.width * scale).toInt().coerceAtLeast(1)
        val h = (raw.height * scale).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(raw, w, h, true).also {
          if (it != raw) raw.recycle()
        }
      } else {
        raw
      }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
    val bytes = out.toByteArray()
    return if (bytes.isEmpty()) {
      scaled.recycle()
      null
    } else {
      bytes to scaled
    }
  }

  private fun releaseActiveStreamBridgeIfIdle() {
    activeStreamItemId?.let { id ->
      StreamPlaybackBridge.remove(id)
    }
    activeStreamItemId = null
  }

  private fun syncLoudnessEnhancer(audioSessionId: Int, boostPercent: Int) {
    if (audioSessionId <= 0 || audioSessionId == C.AUDIO_SESSION_ID_UNSET || boostPercent <= 100) {
      releaseLoudnessEnhancer()
      return
    }
    if (enhancerAudioSessionId != audioSessionId || loudnessEnhancer == null) {
      releaseLoudnessEnhancer()
      loudnessEnhancer =
        runCatching {
          LoudnessEnhancer(audioSessionId).apply {
            setTargetGain(VolumeBoostHelper.percentToGainMb(boostPercent))
            enabled = true
          }
        }.getOrNull()
      enhancerAudioSessionId = if (loudnessEnhancer != null) audioSessionId else C.AUDIO_SESSION_ID_UNSET
    } else {
      runCatching {
        loudnessEnhancer?.setTargetGain(VolumeBoostHelper.percentToGainMb(boostPercent))
        loudnessEnhancer?.enabled = true
      }
    }
  }

  private fun releaseLoudnessEnhancer() {
    runCatching { loudnessEnhancer?.release() }
    loudnessEnhancer = null
    enhancerAudioSessionId = C.AUDIO_SESSION_ID_UNSET
  }

  private fun fireSleepTimer() {
    mainHandler.removeCallbacks(sleepTimerRunnable)
    _state.update {
      it.copy(
        sleepTimerDeadlineElapsedMs = null,
        toastEvent = PlayerEngineNotice(noticeIdSeq.getAndIncrement(), PlayerEngineNotice.Kind.SLEEP_TIMER_PAUSED),
      )
    }
    persistCurrentPosition(async = true)
    exoPlayer?.pause()
  }

  private fun updatePollLoop() {
    mainHandler.removeCallbacks(pollRunnable)
    if (exoPlayer == null) return
    val st = _state.value
    if (st.isPlaying || st.sleepTimerDeadlineElapsedMs != null) {
      mainHandler.post(pollRunnable)
    }
  }

  private fun updateSessionPlayerMetadata(target: ServiceSessionPlayer? = sessionPlayer) {
    val st = _state.value
    val canPrev = PlayerPlaylistHelper.previousIndex(st.currentIndex, st.playlist.size, st.repeatCycle, st.shuffleEnabled) != null
    val hasQueuedNext =
      PlayerPlaylistHelper.hasValidPlayNext(
        playlist = st.playlist,
        currentIndex = st.currentIndex,
        playNextIds = playNextIds,
        idSelector = { (it as? DownloadedItem)?.id.orEmpty() },
      )
    val canNext =
      hasQueuedNext ||
        PlayerPlaylistHelper.nextIndex(
          currentIndex = st.currentIndex,
          size = st.playlist.size,
          repeatCycle = st.repeatCycle,
          shuffleEnabled = st.shuffleEnabled,
        ) != null
    val sp = target ?: return
    val title = st.currentItem?.fileName.orEmpty()
    val art = currentArtworkBytes
    if (Looper.myLooper() == Looper.getMainLooper()) {
      sp.updateState(title = title, artworkBytes = art, canPrev = canPrev, canNext = canNext)
    } else {
      mainHandler.post { sp.updateState(title = title, artworkBytes = art, canPrev = canPrev, canNext = canNext) }
    }
  }

  private fun createSessionPlayer(delegate: ExoPlayer): ServiceSessionPlayer =
    ServiceSessionPlayer(
      delegate = delegate,
      onPrevious = { selectPrevious() },
      onNext = { selectNext() },
      onSetRepeat = { mode ->
        val cycle =
          when (mode) {
            Player.REPEAT_MODE_ONE -> RepeatCycle.ONE
            Player.REPEAT_MODE_ALL -> RepeatCycle.ALL
            else -> RepeatCycle.OFF
          }
        setRepeatCycle(cycle)
      },
      onSetShuffle = { enabled -> setShuffleEnabled(enabled) },
      onSetSpeed = { speed -> setPlaybackSpeed(speed) },
    )

  private fun registerScreenOnReceiver(context: Context) {
    if (screenOnReceiver != null) return
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent?.action == Intent.ACTION_SCREEN_ON) {
            val deadline = _state.value.sleepTimerDeadlineElapsedMs ?: return
            if (SystemClock.elapsedRealtime() >= deadline) {
              fireSleepTimer()
            }
          }
        }
      }
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(Intent.ACTION_SCREEN_ON),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    screenOnReceiver = receiver
  }

  private fun unregisterScreenOnReceiver() {
    val ctx = appContext
    val rx = screenOnReceiver
    screenOnReceiver = null
    if (ctx != null && rx != null) {
      runCatching { ctx.unregisterReceiver(rx) }
    }
  }

  private fun loadSavedPositionFor(item: DownloadedItem): Long {
    val store = prefsStore ?: return 0L
    val key = PlayerResumePolicy.buildKey(item.id, item.contentUri)
    return store.loadPosition(key)
  }

  private fun buildSingleMediaItem(
    entry: DownloadedItem,
    subtitleConfig: MediaItem.SubtitleConfiguration?,
  ): MediaItem =
    MediaItem.Builder()
      .setMediaId(entry.id)
      .setUri(Uri.parse(entry.contentUri))
      .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.fileName).build())
      .apply {
        if (StreamPlaybackHelper.isStreamItemId(entry.id) && entry.mimeType.isNotBlank()) {
          setMimeType(entry.mimeType)
        }
        if (subtitleConfig != null) {
          setSubtitleConfigurations(listOf(subtitleConfig))
        }
      }
      .build()

  private fun createExoPlayer(
    context: Context,
    preferSoftwareDecoder: Boolean,
  ): ExoPlayer {
    val renderersFactory =
      DefaultRenderersFactory(context).apply {
        setEnableDecoderFallback(true)
        if (preferSoftwareDecoder) {
          setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            MediaCodecSelector.DEFAULT
              .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
              .sortedBy { info -> if (PlayerErrorHelper.isSoftwareCodecName(info.name)) 0 else 1 }
          }
        }
      }
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    return ExoPlayer.Builder(context, renderersFactory)
      .setMediaSourceFactory(DynamicStreamMediaSourceFactory(context))
      .setAudioAttributes(audioAttrs, true)
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_NETWORK)
      .build()
  }

  private const val POLL_PLAYING_MS = 200L
  private const val POLL_PAUSED_MS = 600L
  private const val PERSIST_INTERVAL_MS = 5_000L
}

/**
 * ForwardingPlayer that wraps EVERY registered [Player.Listener] so raw ExoPlayer metadata
 * or command emissions never overwrite custom artwork/title or playlist prev/next availability.
 */
@OptIn(UnstableApi::class)
internal class ServiceSessionPlayer(
  delegate: Player,
  private val onPrevious: () -> Unit,
  private val onNext: () -> Unit,
  private val onSetRepeat: (Int) -> Unit,
  private val onSetShuffle: (Boolean) -> Unit,
  private val onSetSpeed: (Float) -> Unit,
) : ForwardingPlayer(delegate) {
  private val wrappedListeners = IdentityHashMap<Player.Listener, Player.Listener>()

  @Volatile
  private var customMetadata: MediaMetadata = MediaMetadata.EMPTY

  @Volatile
  private var canPrevFlag: Boolean = false

  @Volatile
  private var canNextFlag: Boolean = false

  fun updateState(
    title: String,
    artworkBytes: ByteArray?,
    canPrev: Boolean,
    canNext: Boolean,
  ) {
    val prevChanged = canPrevFlag != canPrev
    val nextChanged = canNextFlag != canNext
    canPrevFlag = canPrev
    canNextFlag = canNext
    val nextMeta =
      MediaMetadata.Builder()
        .setTitle(title)
        .apply {
          if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
          }
        }
        .build()
    customMetadata = nextMeta
    val commands = availableCommands
    val snapshot = synchronized(wrappedListeners) { wrappedListeners.keys.toList() }
    snapshot.forEach { listener ->
      listener.onMediaMetadataChanged(nextMeta)
      if (prevChanged || nextChanged) {
        listener.onAvailableCommandsChanged(commands)
      }
    }
  }

  override fun addListener(listener: Player.Listener) {
    val proxy =
      object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
          listener.onEvents(this@ServiceSessionPlayer, events)
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
          // Never allow raw ExoPlayer metadata to clobber custom title/artwork.
          listener.onMediaMetadataChanged(customMetadata)
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
          listener.onAvailableCommandsChanged(this@ServiceSessionPlayer.availableCommands)
        }

        override fun onPlaybackStateChanged(playbackState: Int) = listener.onPlaybackStateChanged(playbackState)

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) =
          listener.onPlayWhenReadyChanged(playWhenReady, reason)

        override fun onIsPlayingChanged(isPlaying: Boolean) = listener.onIsPlayingChanged(isPlaying)

        override fun onIsLoadingChanged(isLoading: Boolean) = listener.onIsLoadingChanged(isLoading)

        override fun onPositionDiscontinuity(
          oldPosition: Player.PositionInfo,
          newPosition: Player.PositionInfo,
          reason: Int,
        ) = listener.onPositionDiscontinuity(oldPosition, newPosition, reason)

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) =
          listener.onMediaItemTransition(mediaItem, reason)

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) =
          listener.onTimelineChanged(timeline, reason)

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) =
          listener.onPlaybackParametersChanged(playbackParameters)

        override fun onRepeatModeChanged(repeatMode: Int) = listener.onRepeatModeChanged(repeatMode)

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) =
          listener.onShuffleModeEnabledChanged(shuffleModeEnabled)

        override fun onPlayerError(error: PlaybackException) = listener.onPlayerError(error)

        override fun onVolumeChanged(volume: Float) = listener.onVolumeChanged(volume)

        override fun onAudioAttributesChanged(audioAttributes: AudioAttributes) =
          listener.onAudioAttributesChanged(audioAttributes)

        override fun onTracksChanged(tracks: Tracks) = listener.onTracksChanged(tracks)

        override fun onVideoSizeChanged(videoSize: VideoSize) = listener.onVideoSizeChanged(videoSize)
      }
    synchronized(wrappedListeners) {
      wrappedListeners[listener] = proxy
    }
    super.addListener(proxy)
  }

  override fun removeListener(listener: Player.Listener) {
    val proxy = synchronized(wrappedListeners) { wrappedListeners.remove(listener) }
    if (proxy != null) {
      super.removeListener(proxy)
    }
  }

  override fun getMediaMetadata(): MediaMetadata = customMetadata

  override fun getAvailableCommands(): Player.Commands =
    super.getAvailableCommands()
      .buildUpon()
      .apply {
        if (canPrevFlag) {
          add(Player.COMMAND_SEEK_TO_PREVIOUS)
          add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        } else {
          remove(Player.COMMAND_SEEK_TO_PREVIOUS)
          remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        }
        if (canNextFlag) {
          add(Player.COMMAND_SEEK_TO_NEXT)
          add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        } else {
          remove(Player.COMMAND_SEEK_TO_NEXT)
          remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        }
      }
      .build()

  override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

  override fun hasPreviousMediaItem(): Boolean = canPrevFlag

  override fun hasNextMediaItem(): Boolean = canNextFlag

  override fun seekToPrevious() {
    if (canPrevFlag) onPrevious()
  }

  override fun seekToPreviousMediaItem() {
    if (canPrevFlag) onPrevious()
  }

  override fun seekToNext() {
    if (canNextFlag) onNext()
  }

  override fun seekToNextMediaItem() {
    if (canNextFlag) onNext()
  }

  override fun setRepeatMode(repeatMode: Int) = onSetRepeat(repeatMode)

  override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) = onSetShuffle(shuffleModeEnabled)

  override fun setPlaybackSpeed(speed: Float) = onSetSpeed(speed)

  override fun setPlaybackParameters(playbackParameters: PlaybackParameters) = onSetSpeed(playbackParameters.speed)
}

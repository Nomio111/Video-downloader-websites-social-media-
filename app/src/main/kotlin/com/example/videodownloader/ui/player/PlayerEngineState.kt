package com.example.videodownloader.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.example.videodownloader.data.DownloadedItem

/** Single source of truth for playback state owned by BackgroundAudioPlaybackService. */
data class PlayerEngineState(
  val currentItem: DownloadedItem? = null,
  val currentItemKey: String = "",
  val playlist: List<DownloadedItem> = emptyList(),
  val currentIndex: Int = 0,
  val isAudioOnly: Boolean = false,
  val isMinimizedToMiniPlayer: Boolean = false,
  val isPlaying: Boolean = false,
  val playWhenReady: Boolean = false,
  val isBuffering: Boolean = false,
  val playbackState: Int = C.INDEX_UNSET,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val videoWidth: Int = 0,
  val videoHeight: Int = 0,
  val isMuted: Boolean = false,
  val playbackSpeed: Float = 1f,
  val repeatCycle: RepeatCycle = RepeatCycle.OFF,
  val shuffleEnabled: Boolean = false,
  val autoPlayNextEnabled: Boolean = true,
  val backgroundVideoAudioEnabled: Boolean = true,
  val autoPauseSettings: PlayerAutoPauseSettings = PlayerAutoPauseSettings(),
  val preferSoftwareDecoder: Boolean = false,
  val volumeBoostPercent: Int = 100,
  val equalizerSettings: EqualizerSettings = EqualizerSettings(),
  val equalizerBands: List<EqualizerBandInfo> = emptyList(),
  val equalizerSupported: Boolean = true,
  val currentTracks: Tracks = Tracks.EMPTY,
  val subtitlesDisabled: Boolean = false,
  val externalSubtitle: ExternalSubtitleTrack? = null,
  val subtitleOffsetMs: Long = 0L,
  val markAMs: Long? = null,
  val markBMs: Long? = null,
  val abLoopEnabled: Boolean = false,
  val sleepTimerDeadlineElapsedMs: Long? = null,
  val hasError: Boolean = false,
  val lastErrorCode: Int = 0,
  val errorCategory: PlayerErrorCategory = PlayerErrorCategory.UNKNOWN,
  val errorCodeName: String = "",
  val lastErrorPositionMs: Long = 0L,
  val resumedFromMs: Long? = null,
  val isPositionTrackingReady: Boolean = false,
  val playCounts: Map<String, Int> = emptyMap(),
  val currentSeriesKey: String? = null,
  val chapters: List<MediaChapter> = emptyList(),
  val skipOpeningSec: Int = SeriesPlaybackPref.DEFAULT_SKIP_OPENING_SEC,
  val surfaceRebindTick: Long = 0L,
  val toastEvent: PlayerEngineNotice? = null,
)

data class PlayerEngineNotice(
  val id: Long,
  val kind: Kind,
  val arg: String = "",
) {
  enum class Kind {
    SLEEP_TIMER_PAUSED,
    AUTO_SUB_LOADED,
    EXTERNAL_SUB_LOADED,
  }
}

/** Pure JVM-testable lifecycle and ownership policies for the single-ExoPlayer service. */
internal object PlayerLifecyclePolicy {
  enum class StopAction {
    KEEP_IN_PIP,
    DETACH_VIDEO_KEEP_AUDIO,
    PAUSE_AND_SAVE,
    IGNORE_NON_OWNER,
  }

  fun resolveOnStopAction(
    isOwner: Boolean,
    isChangingConfigurations: Boolean,
    inPipMode: Boolean,
    closedFromPip: Boolean,
    isAudioOnly: Boolean,
    backgroundVideoAudioEnabled: Boolean,
    shouldKeepPlaying: Boolean,
    hasError: Boolean,
  ): StopAction {
    if (!isOwner || isChangingConfigurations) return StopAction.IGNORE_NON_OWNER
    if (inPipMode) return StopAction.KEEP_IN_PIP
    if (closedFromPip) return StopAction.PAUSE_AND_SAVE
    return if (
      BackgroundAudioBridge.shouldHandoffToBackground(
        isAudioOnly = isAudioOnly,
        backgroundVideoAudioEnabled = backgroundVideoAudioEnabled,
        inPipMode = false,
        shouldKeepPlaying = shouldKeepPlaying,
        hasError = hasError,
      )
    ) {
      StopAction.DETACH_VIDEO_KEEP_AUDIO
    } else {
      StopAction.PAUSE_AND_SAVE
    }
  }

  fun shouldStopOnTaskRemoved(
    hasActiveClient: Boolean,
    isPlayingOrReady: Boolean,
    hasMediaItems: Boolean,
    isAudioOnly: Boolean,
    backgroundVideoAudioEnabled: Boolean,
    hasError: Boolean = false,
    isEnded: Boolean = false,
  ): Boolean {
    if (hasActiveClient) return false
    if (!hasMediaItems || !isPlayingOrReady || hasError || isEnded) return true
    return !(isAudioOnly || backgroundVideoAudioEnabled)
  }

  fun shouldReloadOnLoadRequest(
    currentItemKey: String?,
    requestedItemKey: String,
    hasMediaItems: Boolean,
    hasError: Boolean,
    isIdle: Boolean = false,
  ): Boolean {
    if (!hasMediaItems || hasError || isIdle) return true
    return currentItemKey != requestedItemKey
  }

  fun shouldKeepDecoderPlayWhenReady(wasPlayWhenReady: Boolean): Boolean = wasPlayWhenReady

  fun shouldMinimizeOnDismiss(
    hasError: Boolean,
    isAudioOnly: Boolean,
    backgroundVideoAudioEnabled: Boolean,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    isEnded: Boolean = false,
  ): Boolean {
    if (hasError || isEnded) return false
    if (!(isPlaying || playWhenReady)) return false
    return isAudioOnly || backgroundVideoAudioEnabled
  }

  fun shouldShowMiniPlayer(
    hasCurrentItem: Boolean,
    hasError: Boolean,
    isMinimizedToMiniPlayer: Boolean,
  ): Boolean = hasCurrentItem && !hasError && isMinimizedToMiniPlayer

  fun shouldTriggerPlayPauseFlash(
    prevIsPlaying: Boolean?,
    nextIsPlaying: Boolean,
    isPositionTrackingReady: Boolean,
    hasError: Boolean,
    inPipMode: Boolean,
    isSeeking: Boolean,
    isBuffering: Boolean,
    isReadyState: Boolean,
  ): Boolean {
    if (prevIsPlaying == null || prevIsPlaying == nextIsPlaying) return false
    return isPositionTrackingReady && !hasError && !inPipMode && !isSeeking && !isBuffering && isReadyState
  }
}

/**
 * Custom MediaSource.Factory resolving per-item HTTP headers / User-Agent from
 * [StreamPlaybackBridge] so mixed local + stream playlists work seamlessly inside one ExoPlayer.
 */
@OptIn(UnstableApi::class)
internal class DynamicStreamMediaSourceFactory(
  private val context: Context,
) : MediaSource.Factory {
  private val defaultFactory =
    DefaultMediaSourceFactory(
      DefaultDataSource.Factory(
        context,
        DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
      ),
    )
  private var drmProvider: DrmSessionManagerProvider? = null
  private var loadErrorPolicy: LoadErrorHandlingPolicy? = null

  private fun factoryFor(mediaItem: MediaItem): DefaultMediaSourceFactory {
    val req = StreamPlaybackBridge.get(mediaItem.mediaId)
    val needsCustomHttp =
      req != null && (!req.userAgent.isNullOrBlank() || req.headers.isNotEmpty())
    if (!needsCustomHttp) return defaultFactory
    val httpFactory =
      DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .apply {
          if (!req.userAgent.isNullOrBlank()) setUserAgent(req.userAgent)
          if (req.headers.isNotEmpty()) setDefaultRequestProperties(req.headers)
        }
    return DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory)).apply {
      drmProvider?.let { setDrmSessionManagerProvider(it) }
      loadErrorPolicy?.let { setLoadErrorHandlingPolicy(it) }
    }
  }

  override fun setDrmSessionManagerProvider(drmSessionManagerProvider: DrmSessionManagerProvider): MediaSource.Factory {
    drmProvider = drmSessionManagerProvider
    defaultFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
    return this
  }

  override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory {
    this.loadErrorPolicy = loadErrorHandlingPolicy
    defaultFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
    return this
  }

  override fun getSupportedTypes(): IntArray = defaultFactory.supportedTypes

  override fun createMediaSource(mediaItem: MediaItem): MediaSource =
    factoryFor(mediaItem).createMediaSource(mediaItem)
}

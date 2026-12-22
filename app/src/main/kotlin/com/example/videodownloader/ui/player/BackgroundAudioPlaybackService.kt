package com.example.videodownloader.ui.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.videodownloader.MainActivity
import com.example.videodownloader.data.DownloadedItem

data class BackgroundAudioHandoff(
  val playlist: List<DownloadedItem>,
  val startIndex: Int,
  val startPositionMs: Long,
  val playbackSpeed: Float,
  val repeatCycle: RepeatCycle,
  val shuffleEnabled: Boolean,
  val artworkBytes: ByteArray?,
  val disableVideoTrack: Boolean = false,
)

data class BackgroundAudioSnapshot(
  val itemId: String,
  val positionMs: Long,
  val isPlaying: Boolean,
)

/** In-memory bridge for seamless foreground <-> MediaSessionService audio handoff. */
object BackgroundAudioBridge {
  @Volatile
  var pendingHandoff: BackgroundAudioHandoff? = null

  @Volatile
  var activeSnapshot: BackgroundAudioSnapshot? = null

  @Volatile
  var isServiceRunning: Boolean = false

  fun shouldHandoffToBackground(
    isAudioOnly: Boolean,
    backgroundVideoAudioEnabled: Boolean,
    inPipMode: Boolean,
    shouldKeepPlaying: Boolean,
    hasError: Boolean,
  ): Boolean {
    if (inPipMode || !shouldKeepPlaying || hasError) return false
    return isAudioOnly || backgroundVideoAudioEnabled
  }

  fun start(context: Context, handoff: BackgroundAudioHandoff) {
    pendingHandoff = handoff
    activeSnapshot =
      handoff.playlist.getOrNull(handoff.startIndex)?.let { item ->
        BackgroundAudioSnapshot(itemId = item.id, positionMs = handoff.startPositionMs, isPlaying = true)
      }
    val intent =
      Intent(context, BackgroundAudioPlaybackService::class.java).apply {
        action = BackgroundAudioPlaybackService.ACTION_START_HANDOFF
      }
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }
  }

  fun consumeSnapshotAndStop(context: Context): BackgroundAudioSnapshot? {
    val snap = activeSnapshot
    activeSnapshot = null
    pendingHandoff = null
    if (isServiceRunning) {
      runCatching {
        context.stopService(Intent(context, BackgroundAudioPlaybackService::class.java))
      }
    }
    return snap
  }
}

/**
 * Media3 MediaSessionService that keeps audio playing in the background with lock-screen
 * and notification media controls (play/pause, seek, previous/next).
 */
@OptIn(UnstableApi::class)
class BackgroundAudioPlaybackService : MediaSessionService() {
  private var player: ExoPlayer? = null
  private var mediaSession: MediaSession? = null
  private var playlistIds: List<String> = emptyList()

  override fun onCreate() {
    super.onCreate()
    BackgroundAudioBridge.isServiceRunning = true
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()
    val exo =
      ExoPlayer.Builder(this)
        .setAudioAttributes(audioAttrs, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
          addListener(
            object : Player.Listener {
              override fun onEvents(player: Player, events: Player.Events) {
                syncSnapshot(player)
              }
            },
          )
        }
    player = exo

    val sessionActivity =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    mediaSession =
      MediaSession.Builder(this, exo)
        .setSessionActivity(sessionActivity)
        .build()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_START_HANDOFF) {
      BackgroundAudioBridge.pendingHandoff?.let { handoff ->
        applyHandoff(handoff)
        BackgroundAudioBridge.pendingHandoff = null
      }
    }
    return super.onStartCommand(intent, flags, startId)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val currentPlayer = player
    if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
      stopSelf()
    }
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    player?.let { syncSnapshot(it) }
    BackgroundAudioBridge.isServiceRunning = false
    mediaSession?.release()
    mediaSession = null
    player?.release()
    player = null
    super.onDestroy()
  }

  private fun applyHandoff(handoff: BackgroundAudioHandoff) {
    val exo = player ?: return
    val items = handoff.playlist
    if (items.isEmpty()) return
    playlistIds = items.map { it.id }
    val safeStartIdx = handoff.startIndex.coerceIn(0, items.lastIndex)
    val mediaItems =
      items.mapIndexed { idx, entry ->
        val metadataBuilder = MediaMetadata.Builder().setTitle(entry.fileName)
        if (idx == safeStartIdx && handoff.artworkBytes != null) {
          metadataBuilder.setArtworkData(handoff.artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        MediaItem.Builder()
          .setMediaId(entry.id)
          .setUri(Uri.parse(entry.contentUri))
          .setMediaMetadata(metadataBuilder.build())
          .apply {
            if (StreamPlaybackHelper.isStreamItemId(entry.id) && entry.mimeType.isNotBlank()) {
              setMimeType(entry.mimeType)
            }
          }
          .build()
      }
    exo.trackSelectionParameters =
      exo.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, handoff.disableVideoTrack)
        .build()
    val streamReq = StreamPlaybackBridge.get(items[safeStartIdx].id)
    if (streamReq != null && (!streamReq.userAgent.isNullOrBlank() || streamReq.headers.isNotEmpty())) {
      val httpFactory =
        DefaultHttpDataSource.Factory()
          .setAllowCrossProtocolRedirects(true)
          .apply {
            if (!streamReq.userAgent.isNullOrBlank()) setUserAgent(streamReq.userAgent)
            if (streamReq.headers.isNotEmpty()) setDefaultRequestProperties(streamReq.headers)
          }
      val sourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(this, httpFactory))
      exo.setMediaSources(
        mediaItems.map { sourceFactory.createMediaSource(it) },
        safeStartIdx,
        handoff.startPositionMs.coerceAtLeast(0L),
      )
    } else {
      exo.setMediaItems(mediaItems, safeStartIdx, handoff.startPositionMs.coerceAtLeast(0L))
    }
    exo.setPlaybackSpeed(PlayerSpeedHelper.snapSpeed(handoff.playbackSpeed))
    exo.shuffleModeEnabled = handoff.shuffleEnabled
    exo.repeatMode =
      when (handoff.repeatCycle) {
        RepeatCycle.ONE -> Player.REPEAT_MODE_ONE
        RepeatCycle.ALL -> Player.REPEAT_MODE_ALL
        RepeatCycle.OFF -> Player.REPEAT_MODE_OFF
      }
    exo.prepare()
    exo.playWhenReady = true
    syncSnapshot(exo)
  }

  private fun syncSnapshot(exo: Player) {
    val id = exo.currentMediaItem?.mediaId ?: playlistIds.getOrNull(exo.currentMediaItemIndex) ?: return
    BackgroundAudioBridge.activeSnapshot =
      BackgroundAudioSnapshot(
        itemId = id,
        positionMs = exo.currentPosition.coerceAtLeast(0L),
        isPlaying = exo.isPlaying || exo.playWhenReady,
      )
  }

  companion object {
    const val ACTION_START_HANDOFF = "com.example.videodownloader.action.START_AUDIO_HANDOFF"
  }
}

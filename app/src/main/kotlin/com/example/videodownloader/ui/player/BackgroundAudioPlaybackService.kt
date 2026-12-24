package com.example.videodownloader.ui.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.StandalonePlayerActivity
import com.example.videodownloader.data.DownloadedItem
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

data class BackgroundAudioHandoff(
  val playlist: List<DownloadedItem>,
  val startIndex: Int,
  val startPositionMs: Long,
  val playbackSpeed: Float,
  val repeatCycle: RepeatCycle,
  val shuffleEnabled: Boolean,
  val artworkBytes: ByteArray?,
  val disableVideoTrack: Boolean = false,
  val returnToStandalonePlayer: Boolean = false,
  val sleepTimerDeadlineElapsedMs: Long? = null,
)

data class BackgroundAudioSnapshot(
  val itemId: String,
  val positionMs: Long,
  val isPlaying: Boolean,
  val sleepTimerDeadlineElapsedMs: Long? = null,
)

/** In-memory bridge for seamless foreground <-> MediaSessionService audio handoff. */
object BackgroundAudioBridge {
  @Volatile
  var pendingHandoff: BackgroundAudioHandoff? = null

  @Volatile
  var activeSnapshot: BackgroundAudioSnapshot? = null

  @Volatile
  var isServiceRunning: Boolean = false

  @Volatile
  var isStartRequested: Boolean = false

  @Volatile
  var stopActivePlayerCallback: (() -> Unit)? = null

  fun hasActiveOrPendingSession(): Boolean =
    isServiceRunning || isStartRequested || pendingHandoff != null || activeSnapshot != null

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
    val appContext = context.applicationContext
    pendingHandoff = handoff
    activeSnapshot =
      handoff.playlist.getOrNull(handoff.startIndex)?.let { item ->
        BackgroundAudioSnapshot(
          itemId = item.id,
          positionMs = handoff.startPositionMs,
          isPlaying = true,
          sleepTimerDeadlineElapsedMs = handoff.sleepTimerDeadlineElapsedMs,
        )
      }
    val intent =
      Intent(appContext, BackgroundAudioPlaybackService::class.java).apply {
        action = BackgroundAudioPlaybackService.ACTION_START_HANDOFF
      }
    isStartRequested = true
    val started =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          appContext.startForegroundService(intent)
        } else {
          appContext.startService(intent)
        }
      }.isSuccess
    if (!started) {
      isStartRequested = false
    }
  }

  fun consumeSnapshotAndStop(context: Context): BackgroundAudioSnapshot? {
    val appContext = context.applicationContext
    val snap = activeSnapshot
    val shouldStop = isServiceRunning || isStartRequested
    activeSnapshot = null
    pendingHandoff = null
    isStartRequested = false
    // Immediately silence/pause the background ExoPlayer before the foreground player resumes
    // to prevent brief overlapping audio or audio-focus stealing during async stopService().
    stopActivePlayerCallback?.invoke()
    stopActivePlayerCallback = null
    if (shouldStop) {
      runCatching {
        appContext.stopService(Intent(appContext, BackgroundAudioPlaybackService::class.java))
      }
    }
    return snap
  }
}

/**
 * Media3 MediaSessionService that keeps audio playing in the background with lock-screen
 * and notification media controls (play/pause, seek, previous/next), persistent resume
 * position saving, and asynchronous thumbnail artwork extraction for videos.
 */
@OptIn(UnstableApi::class)
class BackgroundAudioPlaybackService : MediaSessionService() {
  private var player: ExoPlayer? = null
  private var mediaSession: MediaSession? = null
  private var playlistIds: List<String> = emptyList()
  private var playlistItems: List<DownloadedItem> = emptyList()
  private lateinit var prefsStore: PlaybackPreferencesStore
  private val mainHandler = Handler(Looper.getMainLooper())
  private val artworkExecutor = Executors.newSingleThreadExecutor()
  private val artworkRequestedIds = mutableSetOf<String>()
  private var stoppedByForegroundHandoff: Boolean = false
  private var lastPersistedAtMs: Long = 0L
  private var activeSleepTimerDeadlineElapsedMs: Long? = null

  private val sleepTimerRunnable =
    Runnable {
      activeSleepTimerDeadlineElapsedMs = null
      player?.let { exo ->
        syncSnapshot(exo, forcePersist = true)
        exo.pause()
        syncSnapshot(exo, forcePersist = true)
      }
    }

  private val periodicPersistRunnable =
    object : Runnable {
      override fun run() {
        player?.let { exo ->
          syncSnapshot(exo, forcePersist = false)
          if (exo.isPlaying) {
            mainHandler.postDelayed(this, PERSIST_INTERVAL_MS)
          }
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    BackgroundAudioBridge.isServiceRunning = true
    prefsStore = PlaybackPreferencesStore(applicationContext)
    ensureNotificationChannel()
    setMediaNotificationProvider(
      DefaultMediaNotificationProvider.Builder(this)
        .setChannelId(CHANNEL_ID)
        .setNotificationId(NOTIFICATION_ID)
        .build()
        .apply {
          setSmallIcon(R.drawable.ic_player_shortcut_monochrome)
        },
    )

    val renderersFactory = DefaultRenderersFactory(this).setEnableDecoderFallback(true)
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()
    val exo =
      ExoPlayer.Builder(this, renderersFactory)
        .setAudioAttributes(audioAttrs, true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()
        .apply {
          addListener(
            object : Player.Listener {
              override fun onEvents(player: Player, events: Player.Events) {
                val important =
                  events.containsAny(
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                  )
                syncSnapshot(player, forcePersist = important)
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                  mainHandler.removeCallbacks(periodicPersistRunnable)
                  if (player.isPlaying) {
                    mainHandler.postDelayed(periodicPersistRunnable, PERSIST_INTERVAL_MS)
                  }
                }
              }

              override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return
                val idx = currentMediaItemIndex
                val entry = playlistItems.getOrNull(idx) ?: return
                if (
                  !entry.mimeType.startsWith("audio/", ignoreCase = true) &&
                    mediaItem != null &&
                    mediaItem.mediaMetadata.artworkData == null
                ) {
                  loadVideoArtworkAsync(idx, entry, positionMs = currentPosition.coerceAtLeast(0L))
                }
              }
            },
          )
        }
    player = exo
    BackgroundAudioBridge.stopActivePlayerCallback = {
      stoppedByForegroundHandoff = true
      mainHandler.removeCallbacks(periodicPersistRunnable)
      mainHandler.removeCallbacks(sleepTimerRunnable)
      exo.pause()
      persistPositionOnly(exo)
    }

    mediaSession =
      MediaSession.Builder(this, exo)
        .setSessionActivity(buildSessionActivityIntent(returnToStandalonePlayer = false))
        .build()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_START_HANDOFF) {
      stoppedByForegroundHandoff = false
      val handoff = BackgroundAudioBridge.pendingHandoff
      val initialTitle = handoff?.playlist?.getOrNull(handoff.startIndex)?.fileName
      // Promote immediately so Android 8-16 never hits the startForegroundService() timeout.
      promoteToForegroundImmediately(
        title = initialTitle,
        returnToStandalonePlayer = handoff?.returnToStandalonePlayer == true,
      )
      if (handoff != null) {
        mediaSession?.setSessionActivity(buildSessionActivityIntent(handoff.returnToStandalonePlayer))
        applyHandoff(handoff)
        BackgroundAudioBridge.pendingHandoff = null
      } else if ((player?.mediaItemCount ?: 0) == 0) {
        stopSelf()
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
    mainHandler.removeCallbacks(periodicPersistRunnable)
    mainHandler.removeCallbacks(sleepTimerRunnable)
    player?.let { exo ->
      if (stoppedByForegroundHandoff) {
        persistPositionOnly(exo)
      } else {
        syncSnapshot(exo, forcePersist = true)
      }
    }
    BackgroundAudioBridge.stopActivePlayerCallback = null
    BackgroundAudioBridge.isServiceRunning = false
    BackgroundAudioBridge.isStartRequested = false
    artworkExecutor.shutdownNow()
    mediaSession?.release()
    mediaSession = null
    player?.release()
    player = null
    super.onDestroy()
  }

  private fun buildSessionActivityIntent(returnToStandalonePlayer: Boolean): PendingIntent {
    val targetClass = if (returnToStandalonePlayer) StandalonePlayerActivity::class.java else MainActivity::class.java
    return PendingIntent.getActivity(
      this,
      if (returnToStandalonePlayer) 1 else 0,
      Intent(this, targetClass).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.player_bg_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        setShowBadge(false)
        enableLights(false)
        enableVibration(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
    manager.createNotificationChannel(channel)
  }

  private fun promoteToForegroundImmediately(
    title: String?,
    returnToStandalonePlayer: Boolean,
  ) {
    ensureNotificationChannel()
    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_player_shortcut_monochrome)
        .setContentTitle(title?.takeIf { it.isNotBlank() } ?: getString(R.string.player_bg_notification_title))
        .setContentText(getString(R.string.player_bg_notification_title))
        .setContentIntent(buildSessionActivityIntent(returnToStandalonePlayer))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
    mediaSession?.let { session ->
      builder.setStyle(MediaStyleNotificationHelper.MediaStyle(session))
    }
    val notification = builder.build()
    val serviceType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
      } else {
        0
      }
    runCatching {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }
  }

  private fun applyHandoff(handoff: BackgroundAudioHandoff) {
    val exo = player ?: return
    val items = handoff.playlist
    if (items.isEmpty()) return
    playlistItems = items
    playlistIds = items.map { it.id }
    artworkRequestedIds.clear()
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
    scheduleSleepTimer(handoff.sleepTimerDeadlineElapsedMs)
    syncSnapshot(exo, forcePersist = true)

    val startItem = items[safeStartIdx]
    if (handoff.artworkBytes == null && !startItem.mimeType.startsWith("audio/", ignoreCase = true)) {
      loadVideoArtworkAsync(safeStartIdx, startItem, handoff.startPositionMs)
    }
  }

  private fun loadVideoArtworkAsync(
    index: Int,
    entry: DownloadedItem,
    positionMs: Long,
  ) {
    if (StreamPlaybackHelper.isStreamItemId(entry.id)) return
    if (!artworkRequestedIds.add(entry.id)) return
    artworkExecutor.execute {
      val bytes = extractCompressedVideoFrame(entry.contentUri, positionMs) ?: return@execute
      mainHandler.post {
        val exo = player ?: return@post
        if (index !in 0 until exo.mediaItemCount) return@post
        val current = exo.getMediaItemAt(index)
        if (current.mediaId != entry.id) return@post
        val updatedMeta =
          current.mediaMetadata
            .buildUpon()
            .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        val updatedItem = current.buildUpon().setMediaMetadata(updatedMeta).build()
        exo.replaceMediaItem(index, updatedItem)
      }
    }
  }

  private fun extractCompressedVideoFrame(contentUri: String, positionMs: Long): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(applicationContext, Uri.parse(contentUri))
      val raw =
        retriever.getFrameAtTime(
          (positionMs.coerceAtLeast(0L)) * 1_000L,
          MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        ) ?: retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: return null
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
      scaled.recycle()
      out.toByteArray().takeIf { it.isNotEmpty() }
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun scheduleSleepTimer(deadlineElapsedMs: Long?) {
    mainHandler.removeCallbacks(sleepTimerRunnable)
    activeSleepTimerDeadlineElapsedMs = null
    if (deadlineElapsedMs == null) return
    val remainingMs = deadlineElapsedMs - SystemClock.elapsedRealtime()
    if (remainingMs <= 0L) {
      sleepTimerRunnable.run()
    } else {
      activeSleepTimerDeadlineElapsedMs = deadlineElapsedMs
      mainHandler.postDelayed(sleepTimerRunnable, remainingMs)
    }
  }

  private fun persistPositionOnly(exo: Player) {
    val idx = exo.currentMediaItemIndex
    val entry = playlistItems.getOrNull(idx) ?: return
    if (exo.playbackState == Player.STATE_ENDED) return
    val pos = exo.currentPosition.coerceAtLeast(0L)
    val dur = exo.duration.coerceAtLeast(0L)
    if (pos > 0L || dur > 0L) {
      val key = PlayerResumePolicy.buildKey(entry.id, entry.contentUri)
      prefsStore.savePosition(key = key, positionMs = pos, durationMs = dur)
    }
  }

  private fun syncSnapshot(exo: Player, forcePersist: Boolean) {
    if (stoppedByForegroundHandoff) {
      if (forcePersist) persistPositionOnly(exo)
      return
    }
    val idx = exo.currentMediaItemIndex
    val id = exo.currentMediaItem?.mediaId ?: playlistIds.getOrNull(idx) ?: return
    val pos = exo.currentPosition.coerceAtLeast(0L)
    val dur = exo.duration.coerceAtLeast(0L)
    val activeDeadline = activeSleepTimerDeadlineElapsedMs?.takeIf { it > SystemClock.elapsedRealtime() }
    BackgroundAudioBridge.activeSnapshot =
      BackgroundAudioSnapshot(
        itemId = id,
        positionMs = pos,
        isPlaying = exo.isPlaying || exo.playWhenReady,
        sleepTimerDeadlineElapsedMs = activeDeadline,
      )
    if (forcePersist) {
      lastPersistedAtMs = System.currentTimeMillis()
      persistPositionOnly(exo)
    } else {
      val now = System.currentTimeMillis()
      if (now - lastPersistedAtMs >= PERSIST_INTERVAL_MS) {
        lastPersistedAtMs = now
        persistPositionOnly(exo)
      }
    }
  }

  companion object {
    const val ACTION_START_HANDOFF = "com.example.videodownloader.action.START_AUDIO_HANDOFF"
    const val CHANNEL_ID = "bg_media_playback"
    const val NOTIFICATION_ID = 2001
    private const val PERSIST_INTERVAL_MS = 5_000L
  }
}

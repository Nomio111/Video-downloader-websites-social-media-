package com.example.videodownloader.ui.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.videodownloader.R

/** Pure policy bridge retained for unit test compatibility and lifecycle decisions. */
object BackgroundAudioBridge {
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
}

/**
 * Single Media3 MediaSessionService hosting the app's only [ExoPlayer] via [UnifiedPlayerEngine].
 *
 * Serves foreground video, PiP, background audio, lock-screen controls, and notification
 * scrubbing from one engine — eliminating the dual-player background handoff pause completely.
 */
@OptIn(UnstableApi::class)
class BackgroundAudioPlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null

  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannel()
    setMediaNotificationProvider(
      DefaultMediaNotificationProvider.Builder(this)
        .setChannelId(CHANNEL_ID)
        .setNotificationId(NOTIFICATION_ID)
        .build()
        .apply {
          setSmallIcon(R.drawable.ic_player_notification)
        },
    )
    setListener(
      object : MediaSessionService.Listener {
        override fun onForegroundServiceStartNotAllowedException() {
          // Gracefully handle API 31+ FGS start restrictions by saving position & pausing safely.
          UnifiedPlayerEngine.onForegroundServiceStartBlocked()
        }
      },
    )

    val initialPlayer: Player =
      UnifiedPlayerEngine.attachService(
        service = this,
        onPlayerSwapped = { newPlayer ->
          mediaSession?.player = newPlayer
        },
        onSessionActivity = { returnToStandalone ->
          mediaSession?.setSessionActivity(
            UnifiedPlayerEngine.buildSessionActivityIntent(returnToStandalone),
          )
        },
      )

    mediaSession =
      MediaSession.Builder(this, initialPlayer)
        .setId(SESSION_ID)
        .setSessionActivity(
          UnifiedPlayerEngine.buildSessionActivityIntent(returnToStandalonePlayer = false),
        )
        .build()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_START_UNIFIED) {
      val returnStandalone = UnifiedPlayerEngine.isLastReturnToStandalone()
      mediaSession?.setSessionActivity(
        UnifiedPlayerEngine.buildSessionActivityIntent(returnStandalone),
      )
      promoteToForegroundImmediately(
        title = UnifiedPlayerEngine.state.value.currentItem?.fileName,
        returnToStandalonePlayer = returnStandalone,
      )
      UnifiedPlayerEngine.clearStoppingFlag()
    }
    return super.onStartCommand(intent, flags, startId)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (UnifiedPlayerEngine.onTaskRemoved()) {
      stopSelf()
      super.onTaskRemoved(rootIntent)
    }
  }

  override fun onDestroy() {
    mediaSession?.release()
    mediaSession = null
    UnifiedPlayerEngine.detachService(this)
    super.onDestroy()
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
        .setSmallIcon(R.drawable.ic_player_notification)
        .setContentTitle(title?.takeIf { it.isNotBlank() } ?: getString(R.string.player_bg_notification_title))
        .setContentText(getString(R.string.player_bg_notification_title))
        .setContentIntent(UnifiedPlayerEngine.buildSessionActivityIntent(returnToStandalonePlayer))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
    mediaSession?.let { session ->
      builder.setStyle(MediaStyleNotificationHelper.MediaStyle(session))
    }
    val serviceType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
      } else {
        0
      }
    runCatching {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, builder.build(), serviceType)
    }
  }

  companion object {
    const val ACTION_START_UNIFIED = "com.example.videodownloader.action.START_UNIFIED_PLAYBACK"
    const val EXTRA_RETURN_STANDALONE = "return_to_standalone_player"
    const val SESSION_ID = "unified_player_session"
    const val CHANNEL_ID = "bg_media_playback"
    const val NOTIFICATION_ID = 2001
  }
}

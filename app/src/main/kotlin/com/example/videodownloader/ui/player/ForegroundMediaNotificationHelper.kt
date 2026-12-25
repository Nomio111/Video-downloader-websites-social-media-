package com.example.videodownloader.ui.player

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.StandalonePlayerActivity
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object ForegroundMediaNotificationHelper {
  const val ACTION_FG_MEDIA_CONTROL = "com.example.videodownloader.action.FG_MEDIA_CONTROL"
  const val EXTRA_COMMAND = "cmd"
  const val CMD_PREV = "prev"
  const val CMD_PLAY_PAUSE = "play_pause"
  const val CMD_NEXT = "next"
  const val SESSION_ID = "fg_player_session"

  fun canPostNotifications(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(BackgroundAudioPlaybackService.CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        BackgroundAudioPlaybackService.CHANNEL_ID,
        context.getString(R.string.player_bg_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        setShowBadge(false)
        enableLights(false)
        enableVibration(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
    manager.createNotificationChannel(channel)
  }

  fun buildContentIntent(
    context: Context,
    returnToStandalonePlayer: Boolean,
  ): PendingIntent {
    val targetClass = if (returnToStandalonePlayer) StandalonePlayerActivity::class.java else MainActivity::class.java
    return PendingIntent.getActivity(
      context,
      if (returnToStandalonePlayer) 201 else 200,
      Intent(context, targetClass).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildControlPendingIntent(
    context: Context,
    command: String,
    requestCode: Int,
  ): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      requestCode,
      Intent(ACTION_FG_MEDIA_CONTROL).apply {
        setPackage(context.packageName)
        putExtra(EXTRA_COMMAND, command)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  @OptIn(UnstableApi::class)
  fun buildNotification(
    context: Context,
    session: MediaSession,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    largeIcon: Bitmap?,
    returnToStandalonePlayer: Boolean,
  ): Notification {
    ensureChannel(context)
    val builder =
      NotificationCompat.Builder(context, BackgroundAudioPlaybackService.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_player_shortcut_monochrome)
        .setContentTitle(title.ifBlank { context.getString(R.string.player_bg_notification_title) })
        .setContentText(subtitle)
        .setContentIntent(buildContentIntent(context, returnToStandalonePlayer))
        .setOngoing(isPlaying)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setSilent(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
    if (largeIcon != null) {
      builder.setLargeIcon(largeIcon)
    }

    val compactIndices = mutableListOf<Int>()
    if (canPrev) {
      builder.addAction(
        NotificationCompat.Action.Builder(
          android.R.drawable.ic_media_previous,
          context.getString(R.string.player_previous),
          buildControlPendingIntent(context, CMD_PREV, 301),
        ).build(),
      )
      compactIndices += 0
    }
    val playPauseIdx = compactIndices.size
    builder.addAction(
      NotificationCompat.Action.Builder(
        if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
        if (isPlaying) "Pause" else "Play",
        buildControlPendingIntent(context, CMD_PLAY_PAUSE, 302),
      ).build(),
    )
    compactIndices += playPauseIdx
    if (canNext) {
      val nextIdx = compactIndices.size
      builder.addAction(
        NotificationCompat.Action.Builder(
          android.R.drawable.ic_media_next,
          context.getString(R.string.player_next),
          buildControlPendingIntent(context, CMD_NEXT, 303),
        ).build(),
      )
      compactIndices += nextIdx
    }

    builder.setStyle(
      MediaStyleNotificationHelper.MediaStyle(session)
        .setShowActionsInCompactView(*compactIndices.toIntArray()),
    )
    return builder.build()
  }

  fun cancelNotification(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    runCatching { manager.cancel(BackgroundAudioPlaybackService.NOTIFICATION_ID) }
  }

  fun notify(context: Context, notification: Notification) {
    if (!canPostNotifications(context)) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    runCatching { manager.notify(BackgroundAudioPlaybackService.NOTIFICATION_ID, notification) }
  }

  suspend fun loadThumbnailArtwork(
    context: Context,
    contentUri: String,
    positionMs: Long,
  ): Pair<ByteArray, Bitmap>? =
    withContext(Dispatchers.IO) {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context.applicationContext, Uri.parse(contentUri))
        val raw =
          retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: return@withContext null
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
        if (bytes.isEmpty()) {
          scaled.recycle()
          null
        } else {
          bytes to (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled)
        }
      } catch (_: Throwable) {
        null
      } finally {
        runCatching { retriever.release() }
      }
    }

  fun registerControlReceiver(
    context: Context,
    onCommand: (String) -> Unit,
  ): BroadcastReceiver {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent?.action != ACTION_FG_MEDIA_CONTROL) return
          val cmd = intent.getStringExtra(EXTRA_COMMAND) ?: return
          onCommand(cmd)
        }
      }
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(ACTION_FG_MEDIA_CONTROL),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    return receiver
  }
}

/**
 * Lightweight ForwardingPlayer exposing live metadata (title + artwork) and playlist
 * prev/next commands to MediaSession without mutating or interrupting the active ExoPlayer.
 */
@OptIn(UnstableApi::class)
internal class ForegroundSessionPlayer(
  delegate: Player,
  private val onPrevious: () -> Unit,
  private val onNext: () -> Unit,
) : ForwardingPlayer(delegate) {
  private val metaListeners = CopyOnWriteArraySet<Player.Listener>()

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
    metaListeners.forEach { listener ->
      listener.onMediaMetadataChanged(nextMeta)
      if (prevChanged || nextChanged) {
        listener.onAvailableCommandsChanged(commands)
      }
    }
  }

  override fun addListener(listener: Player.Listener) {
    metaListeners.add(listener)
    super.addListener(listener)
  }

  override fun removeListener(listener: Player.Listener) {
    metaListeners.remove(listener)
    super.removeListener(listener)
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
}

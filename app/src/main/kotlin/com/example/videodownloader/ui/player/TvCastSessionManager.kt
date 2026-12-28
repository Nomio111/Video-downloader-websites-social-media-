package com.example.videodownloader.ui.player

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.createLocalizedContext
import com.example.videodownloader.data.DownloadedItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class TvCastSessionState(
  val activeDevice: DlnaRendererDevice? = null,
  val itemId: String = "",
  val title: String = "",
  val isAudio: Boolean = false,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val browserUrl: String? = null,
) {
  val isActive: Boolean get() = activeDevice != null
}

/**
 * Process-wide owner of the active DLNA TV cast session and local HTTP Range server so casting
 * survives closing/minimizing the in-app player and can be controlled from the notification shade
 * and mini-player bar.
 */
object TvCastSessionManager {
  const val SEEK_STEP_MS = 15_000L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val serverMutex = Mutex()
  private val _state = MutableStateFlow(TvCastSessionState())
  val state: StateFlow<TvCastSessionState> = _state.asStateFlow()

  @Volatile
  private var appContext: Context? = null

  @Volatile
  private var httpServer: LocalMediaHttpServer? = null

  @Volatile
  private var serverKey: String? = null

  private var tickJob: Job? = null

  fun initContext(context: Context) {
    if (appContext == null) {
      appContext = context.applicationContext
    }
  }

  suspend fun ensureServerForItem(
    context: Context,
    item: DownloadedItem,
    isAudio: Boolean,
    subtitleUri: Uri? = null,
    subtitleName: String? = null,
  ): String? {
    initContext(context)
    return serverMutex.withLock {
      val key = "${item.id}|${item.contentUri}|${subtitleUri?.toString().orEmpty()}"
      val current = httpServer
      if (current != null && serverKey == key) {
        return@withLock current.pageUrl
      }
      if (_state.value.isActive) {
        // Keep the active cast server alive until user explicitly stops casting.
        return@withLock current?.pageUrl
      }
      current?.stop()
      val server =
        LocalMediaHttpServer(
          context = context.applicationContext,
          mediaUri = Uri.parse(item.contentUri),
          fileName = item.fileName,
          mimeType = item.mimeType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" },
          isAudio = isAudio,
          subtitleUri = subtitleUri,
          subtitleName = subtitleName,
        )
      val started = withContext(Dispatchers.IO) { server.start() }
      if (!started) return@withLock null
      httpServer = server
      serverKey = key
      _state.update { it.copy(browserUrl = server.pageUrl) }
      server.pageUrl
    }
  }

  fun releasePreviewServerIfIdle() {
    scope.launch {
      serverMutex.withLock {
        if (_state.value.isActive) return@withLock
        httpServer?.stop()
        httpServer = null
        serverKey = null
        _state.update { it.copy(browserUrl = null) }
      }
    }
  }

  suspend fun startCasting(
    context: Context,
    device: DlnaRendererDevice,
    item: DownloadedItem,
    isAudio: Boolean,
    startPositionMs: Long,
    durationMs: Long,
    subtitleUri: Uri? = null,
    subtitleName: String? = null,
  ): Boolean {
    initContext(context)
    val (server, createdForThisAttempt) =
      serverMutex.withLock {
        val key = "${item.id}|${item.contentUri}|${subtitleUri?.toString().orEmpty()}"
        val existing = httpServer
        if (existing != null && serverKey == key) {
          existing to false
        } else {
          existing?.stop()
          val created =
            LocalMediaHttpServer(
              context = context.applicationContext,
              mediaUri = Uri.parse(item.contentUri),
              fileName = item.fileName,
              mimeType = item.mimeType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" },
              isAudio = isAudio,
              subtitleUri = subtitleUri,
              subtitleName = subtitleName,
            )
          val started = withContext(Dispatchers.IO) { created.start() }
          if (!started) {
            return false
          }
          httpServer = created
          serverKey = key
          created to true
        }
      }
    val ok =
      DlnaCastClient.castMedia(
        device = device,
        mediaUrl = server.mediaUrl,
        title = item.fileName,
        mimeType = item.mimeType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" },
        isAudio = isAudio,
        startPositionMs = startPositionMs,
      )
    if (ok) {
      _state.value =
        TvCastSessionState(
          activeDevice = device,
          itemId = item.id,
          title = item.fileName,
          isAudio = isAudio,
          isPlaying = true,
          positionMs = startPositionMs.coerceAtLeast(0L),
          durationMs = durationMs.coerceAtLeast(0L),
          browserUrl = server.pageUrl,
        )
      startTickLoop()
      appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
    } else if (createdForThisAttempt && !_state.value.isActive) {
      serverMutex.withLock {
        if (!_state.value.isActive && httpServer === server) {
          server.stop()
          httpServer = null
          serverKey = null
        }
      }
    }
    return ok
  }

  fun togglePlayPause() {
    val st = _state.value
    val device = st.activeDevice ?: return
    val nextPlaying = !st.isPlaying
    scope.launch {
      val ok = if (nextPlaying) DlnaCastClient.play(device) else DlnaCastClient.pause(device)
      if (ok) {
        _state.update { it.copy(isPlaying = nextPlaying) }
        appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
      }
    }
  }

  fun seekBy(deltaMs: Long) {
    val st = _state.value
    val device = st.activeDevice ?: return
    val target = computeClampedSeekTarget(st.positionMs, deltaMs, st.durationMs)
    scope.launch {
      val ok = DlnaCastClient.seek(device, target)
      if (ok) {
        _state.update { it.copy(positionMs = target) }
        appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
      }
    }
  }

  fun stopCasting() {
    val device = _state.value.activeDevice
    tickJob?.cancel()
    tickJob = null
    httpServer?.stop()
    httpServer = null
    serverKey = null
    _state.value = TvCastSessionState()
    appContext?.let { TvCastNotificationController.cancel(it) }
    if (device != null) {
      scope.launch { DlnaCastClient.stop(device) }
    }
  }

  internal fun computeClampedSeekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val raw = (positionMs + deltaMs).coerceAtLeast(0L)
    return if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
  }

  private fun startTickLoop() {
    tickJob?.cancel()
    tickJob =
      scope.launch {
        while (isActive) {
          delay(1_000L)
          val st = _state.value
          if (!st.isActive) break
          if (st.isPlaying) {
            val nextPos =
              if (st.durationMs > 0L) {
                (st.positionMs + 1_000L).coerceAtMost(st.durationMs)
              } else {
                st.positionMs + 1_000L
              }
            _state.update { it.copy(positionMs = nextPos) }
          }
        }
      }
  }
}

internal object TvCastNotificationController {
  const val CHANNEL_ID = "tv_cast_remote"
  const val NOTIFICATION_ID = 2005

  const val ACTION_TOGGLE_PLAY = "com.example.videodownloader.action.CAST_TOGGLE_PLAY"
  const val ACTION_SEEK_BACK = "com.example.videodownloader.action.CAST_SEEK_BACK"
  const val ACTION_SEEK_FWD = "com.example.videodownloader.action.CAST_SEEK_FWD"
  const val ACTION_STOP = "com.example.videodownloader.action.CAST_STOP"

  private fun localizedContext(context: Context): Context {
    val app = context.applicationContext as? VideoDownloaderApp ?: return context
    return createLocalizedContext(context, app.preferences.getAppLanguage())
  }

  fun showOrUpdate(context: Context, state: TvCastSessionState) {
    val device = state.activeDevice
    if (device == null) {
      cancel(context)
      return
    }
    if (!hasNotificationPermission(context)) return
    val lctx = localizedContext(context)
    ensureChannel(lctx)

    val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val openAppIntent =
      PendingIntent.getActivity(
        context,
        500,
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        piFlags,
      )

    fun receiverIntent(action: String, reqCode: Int): PendingIntent =
      PendingIntent.getBroadcast(
        context,
        reqCode,
        Intent(context, TvCastActionReceiver::class.java).apply { this.action = action },
        piFlags,
      )

    val playPauseLabel =
      lctx.getString(if (state.isPlaying) R.string.notif_action_pause else R.string.notif_action_resume)
    val subText = lctx.getString(R.string.player_tv_cast_notif_sub, device.friendlyName)

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_player_notification)
        .setContentTitle(state.title.ifBlank { lctx.getString(R.string.player_tv_cast_title) })
        .setContentText(subText)
        .setOngoing(state.isPlaying)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(openAppIntent)
        .addAction(0, "-15s", receiverIntent(ACTION_SEEK_BACK, 501))
        .addAction(0, playPauseLabel, receiverIntent(ACTION_TOGGLE_PLAY, 502))
        .addAction(0, "+15s", receiverIntent(ACTION_SEEK_FWD, 503))
        .addAction(0, lctx.getString(R.string.player_tv_cast_stop), receiverIntent(ACTION_STOP, 504))
        .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
  }

  fun cancel(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
  }

  private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED
  }

  private fun ensureChannel(lctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = lctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        lctx.getString(R.string.player_tv_cast_notif_channel),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = lctx.getString(R.string.player_tv_cast_notif_channel_desc)
        setSound(null, null)
        setShowBadge(false)
      }
    manager.createNotificationChannel(channel)
  }
}

class TvCastActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    TvCastSessionManager.initContext(context)
    val action = intent?.action ?: return
    when (action) {
      TvCastNotificationController.ACTION_TOGGLE_PLAY -> TvCastSessionManager.togglePlayPause()
      TvCastNotificationController.ACTION_SEEK_BACK -> TvCastSessionManager.seekBy(-TvCastSessionManager.SEEK_STEP_MS)
      TvCastNotificationController.ACTION_SEEK_FWD -> TvCastSessionManager.seekBy(TvCastSessionManager.SEEK_STEP_MS)
      TvCastNotificationController.ACTION_STOP -> TvCastSessionManager.stopCasting()
    }
  }
}

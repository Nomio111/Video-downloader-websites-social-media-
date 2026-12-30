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
import kotlinx.coroutines.async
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
import java.util.concurrent.atomic.AtomicLong

data class TvCastSessionState(
  val activeDevice: DlnaRendererDevice? = null,
  val itemId: String = "",
  val title: String = "",
  val isAudio: Boolean = false,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val browserUrl: String? = null,
  val serverStarting: Boolean = false,
  val serverError: Boolean = false,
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
  private val commandMutex = Mutex()
  private val sessionGeneration = AtomicLong(0L)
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
        _state.update { it.copy(browserUrl = current.pageUrl, serverStarting = false, serverError = false) }
        return@withLock current.pageUrl
      }
      if (_state.value.isActive) {
        // Keep the active cast server alive until user explicitly stops casting.
        return@withLock current?.pageUrl
      }
      _state.update { it.copy(serverStarting = true, serverError = false) }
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
      if (!started) {
        _state.update { it.copy(serverStarting = false, serverError = true) }
        return@withLock null
      }
      val previous = httpServer
      httpServer = server
      serverKey = key
      if (previous != null) {
        withContext(Dispatchers.IO) { previous.stop() }
      }
      _state.update { it.copy(browserUrl = server.pageUrl, serverStarting = false, serverError = false) }
      server.pageUrl
    }
  }

  fun releasePreviewServerIfIdle() {
    scope.launch {
      serverMutex.withLock {
        if (_state.value.isActive) return@withLock
        val toStop = httpServer
        httpServer = null
        serverKey = null
        if (toStop != null) {
          toStop.stop()
        }
        _state.update { it.copy(browserUrl = null, serverStarting = false, serverError = false) }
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
    val appCtx = context.applicationContext
    // Execute on manager scope so cancelling a dialog coroutine cannot leak the server or state.
    return scope.async {
      val gen = sessionGeneration.incrementAndGet()
      val key = "${item.id}|${item.contentUri}|${subtitleUri?.toString().orEmpty()}"
      val mime = item.mimeType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" }

      val (targetServer, createdForAttempt) =
        serverMutex.withLock {
          if (sessionGeneration.get() != gen) return@async false
          val existing = httpServer
          if (existing != null && serverKey == key) {
            existing to false
          } else {
            val created =
              LocalMediaHttpServer(
                context = appCtx,
                mediaUri = Uri.parse(item.contentUri),
                fileName = item.fileName,
                mimeType = mime,
                isAudio = isAudio,
                subtitleUri = subtitleUri,
                subtitleName = subtitleName,
              )
            val started = created.start()
            if (!started) {
              _state.update { it.copy(serverStarting = false, serverError = true) }
              return@async false
            }
            created to true
          }
        }

      val ok =
        DlnaCastClient.castMedia(
          device = device,
          mediaUrl = targetServer.mediaUrl,
          title = item.fileName,
          mimeType = mime,
          isAudio = isAudio,
          startPositionMs = startPositionMs,
        )

      if (ok && sessionGeneration.get() == gen) {
        val previousToStop =
          serverMutex.withLock {
            if (sessionGeneration.get() != gen) return@withLock targetServer.takeIf { createdForAttempt }
            val prev = if (httpServer !== targetServer) httpServer else null
            httpServer = targetServer
            serverKey = key
            prev
          }
        if (sessionGeneration.get() != gen) {
          if (createdForAttempt && previousToStop === targetServer) {
            targetServer.stop()
          }
          DlnaCastClient.stop(device)
          return@async false
        }
        previousToStop?.stop()
        val initialPos = startPositionMs.coerceAtLeast(0L)
        val newState =
          TvCastSessionState(
            activeDevice = device,
            itemId = item.id,
            title = item.fileName,
            isAudio = isAudio,
            isPlaying = true,
            positionMs = initialPos,
            durationMs = durationMs.coerceAtLeast(0L),
            browserUrl = targetServer.pageUrl,
            serverStarting = false,
            serverError = false,
          )
        _state.value = newState
        startTickLoop(gen)
        appContext?.let { TvCastNotificationController.showOrUpdate(it, newState) }
        true
      } else {
        if (createdForAttempt) {
          targetServer.stop()
        }
        if (ok && sessionGeneration.get() != gen) {
          // Stop was requested while castMedia() was in flight.
          DlnaCastClient.stop(device)
        }
        false
      }
    }.await()
  }

  fun togglePlayPause() {
    scope.launch {
      commandMutex.withLock {
        val gen = sessionGeneration.get()
        val st = _state.value
        val device = st.activeDevice ?: return@withLock
        val nextPlaying = !st.isPlaying
        val ok = if (nextPlaying) DlnaCastClient.play(device) else DlnaCastClient.pause(device)
        if (ok && sessionGeneration.get() == gen && _state.value.activeDevice?.controlUrl == device.controlUrl) {
          _state.update { it.copy(isPlaying = nextPlaying) }
          appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
        }
      }
    }
  }

  fun seekBy(deltaMs: Long) {
    scope.launch {
      commandMutex.withLock {
        val gen = sessionGeneration.get()
        val st = _state.value
        val device = st.activeDevice ?: return@withLock
        val target = computeClampedSeekTarget(st.positionMs, deltaMs, st.durationMs)
        val ok = DlnaCastClient.seek(device, target)
        if (ok && sessionGeneration.get() == gen && _state.value.activeDevice?.controlUrl == device.controlUrl) {
          _state.update { it.copy(positionMs = target) }
          appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
        }
      }
    }
  }

  fun stopCasting() {
    sessionGeneration.incrementAndGet()
    val device = _state.value.activeDevice
    tickJob?.cancel()
    tickJob = null
    _state.value = TvCastSessionState()
    appContext?.let { TvCastNotificationController.cancel(it) }
    scope.launch {
      val serverToStop =
        serverMutex.withLock {
          val s = httpServer
          httpServer = null
          serverKey = null
          s
        }
      serverToStop?.stop()
      if (device != null) {
        DlnaCastClient.stop(device)
      }
    }
  }

  internal fun computeClampedSeekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val raw = (positionMs + deltaMs).coerceAtLeast(0L)
    return if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
  }

  private fun startTickLoop(gen: Long) {
    tickJob?.cancel()
    tickJob =
      scope.launch {
        var tickCount = 0
        while (isActive && sessionGeneration.get() == gen) {
          delay(1_000L)
          if (sessionGeneration.get() != gen) break
          val st = _state.value
          val device = st.activeDevice ?: break
          tickCount++
          if (st.isPlaying) {
            val nextPos =
              if (st.durationMs > 0L) {
                (st.positionMs + 1_000L).coerceAtMost(st.durationMs)
              } else {
                st.positionMs + 1_000L
              }
            _state.update {
              if (sessionGeneration.get() == gen && it.activeDevice?.controlUrl == device.controlUrl) {
                it.copy(positionMs = nextPos)
              } else {
                it
              }
            }
          }
          if (tickCount % 5 == 0) {
            val posInfo = DlnaCastClient.getPositionInfo(device)
            val transport = DlnaCastClient.getTransportState(device)
            if (sessionGeneration.get() != gen) break
            var notify = false
            _state.update { cur ->
              if (cur.activeDevice?.controlUrl != device.controlUrl) return@update cur
              val syncedPos = posInfo?.first ?: cur.positionMs
              val syncedDur = posInfo?.second?.takeIf { it > 0L } ?: cur.durationMs
              val syncedPlaying =
                when (transport) {
                  "PLAYING" -> true
                  "PAUSED_PLAYBACK" -> false
                  else -> cur.isPlaying
                }
              if (syncedPlaying != cur.isPlaying) notify = true
              cur.copy(positionMs = syncedPos, durationMs = syncedDur, isPlaying = syncedPlaying)
            }
            if (notify) {
              appContext?.let { TvCastNotificationController.showOrUpdate(it, _state.value) }
            }
            if (tickCount >= 10 && transport == "STOPPED") {
              stopCasting()
              break
            }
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

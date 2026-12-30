package com.example.videodownloader.ui.books

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.videodownloader.MainActivity
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.createLocalizedContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BookTtsState(
  val bookKey: String = "",
  val bookTitle: String = "",
  val currentPage: Int = 0,
  val totalPages: Int = 0,
  val chapterTitle: String = "",
  val isSpeaking: Boolean = false,
  val isEngineReady: Boolean = false,
  val sleepTimerOption: TtsSleepTimerOption = TtsSleepTimerOption.OFF,
  val sleepTimerDeadlineElapsedMs: Long? = null,
  val sleepTimerRemainingSec: Int? = null,
  val availableVoices: List<TtsVoiceOption> = emptyList(),
  val activeVoiceName: String = "",
  val speed: Float = 1.0f,
  val pitch: Float = 1.0f,
  val autoAdvancePages: Boolean = true,
  val backgroundEnabled: Boolean = true,
)

/**
 * Process-wide owner of the Book Reader system TextToSpeech engine so reading aloud continues
 * across page turns, screen lock, and backgrounding with a notification remote & sleep timer.
 */
object BookTtsManager {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val sessionSeq = AtomicInteger(0)

  private val _state = MutableStateFlow(BookTtsState())
  val state: StateFlow<BookTtsState> = _state.asStateFlow()

  @Volatile
  private var appContext: Context? = null

  @Volatile
  private var activeService: BookTtsService? = null

  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var serviceStartPending = false
  private var stopRequestedBeforeAttach = false
  private var pendingSpeakAction: (() -> Unit)? = null
  private var activePages: List<TextBookPage> = emptyList()
  private var activeSessionToken: Int = 0
  private var sleepTickerRunning = false

  private val sleepTickRunnable =
    object : Runnable {
      override fun run() {
        val st = _state.value
        val deadline = st.sleepTimerDeadlineElapsedMs
        if (deadline == null || !st.isSpeaking) {
          sleepTickerRunning = false
          return
        }
        val rem = BookTtsHelper.computeRemainingSleepSec(deadline, SystemClock.elapsedRealtime())
        if (rem == null || rem <= 0) {
          clearSleepTimer()
          stopReading()
          sleepTickerRunning = false
          return
        }
        _state.update { it.copy(sleepTimerRemainingSec = rem) }
        appContext?.let { ctx -> BookTtsNotificationHelper.updateIfServiceActive(ctx, activeService, _state.value) }
        mainHandler.postDelayed(this, 1_000L)
      }
    }

  fun attachService(service: BookTtsService) {
    appContext = service.applicationContext
    activeService = service
    serviceStartPending = false
    val notif = BookTtsNotificationHelper.buildNotification(service, _state.value)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      service.startForeground(
        BookTtsNotificationHelper.NOTIFICATION_ID,
        notif,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
      )
    } else {
      service.startForeground(BookTtsNotificationHelper.NOTIFICATION_ID, notif)
    }
    if (stopRequestedBeforeAttach || !_state.value.isSpeaking) {
      stopRequestedBeforeAttach = false
      stopServiceForeground(service)
      return
    }
    ensureEngine(service.applicationContext)
  }

  private fun stopServiceForeground(svc: BookTtsService) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        svc.stopForeground(Service.STOP_FOREGROUND_REMOVE)
      } else {
        @Suppress("DEPRECATION")
        svc.stopForeground(true)
      }
      svc.stopSelf()
    }
  }

  fun detachService(service: BookTtsService) {
    if (activeService === service) {
      activeService = null
    }
  }

  fun prepareVoices(context: Context, settings: BookReaderSettings) {
    appContext = context.applicationContext
    _state.update {
      it.copy(
        speed = settings.ttsSpeed,
        pitch = settings.ttsPitch,
        activeVoiceName = settings.ttsVoiceName,
        autoAdvancePages = settings.ttsAutoAdvancePages,
        backgroundEnabled = settings.ttsBackgroundEnabled,
      )
    }
    ensureEngine(context.applicationContext)
  }

  fun startReading(
    context: Context,
    bookKey: String,
    bookTitle: String,
    pages: List<TextBookPage>,
    startPage: Int,
    settings: BookReaderSettings,
  ) {
    val ctx = context.applicationContext
    appContext = ctx
    val switchingBooks = _state.value.bookKey.isNotEmpty() && _state.value.bookKey != bookKey
    if (switchingBooks) {
      clearSleepTimer()
    }
    activePages = pages
    stopRequestedBeforeAttach = false
    val safePage = startPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val chTitle = pages.getOrNull(safePage)?.chapterTitle.orEmpty()
    val token = sessionSeq.incrementAndGet()
    activeSessionToken = token

    _state.update {
      it.copy(
        bookKey = bookKey,
        bookTitle = bookTitle,
        currentPage = safePage,
        totalPages = pages.size,
        chapterTitle = chTitle,
        isSpeaking = true,
        speed = settings.ttsSpeed,
        pitch = settings.ttsPitch,
        activeVoiceName = settings.ttsVoiceName,
        autoAdvancePages = settings.ttsAutoAdvancePages,
        backgroundEnabled = settings.ttsBackgroundEnabled,
      )
    }

    if (settings.ttsBackgroundEnabled) {
      startForegroundService(ctx)
    }
    startSleepTickerIfNeeded()

    val speakTask = {
      if (activeSessionToken == token) {
        speakPageInternal(safePage, token)
      }
    }
    if (ttsReady && tts != null) {
      speakTask()
    } else {
      pendingSpeakAction = speakTask
      ensureEngine(ctx)
    }
  }

  fun togglePlayPause(
    context: Context,
    bookKey: String,
    bookTitle: String,
    pages: List<TextBookPage>,
    currentPage: Int,
    settings: BookReaderSettings,
  ) {
    val st = _state.value
    if (st.isSpeaking && st.bookKey == bookKey) {
      stopReading()
    } else {
      startReading(context, bookKey, bookTitle, pages, currentPage, settings)
    }
  }

  fun togglePlayPauseFromNotification() {
    val st = _state.value
    val ctx = appContext ?: return
    if (st.isSpeaking) {
      stopReading()
    } else if (activePages.isNotEmpty()) {
      val settings =
        BookReaderSettings(
          ttsSpeed = st.speed,
          ttsPitch = st.pitch,
          ttsVoiceName = st.activeVoiceName,
          ttsAutoAdvancePages = st.autoAdvancePages,
          ttsBackgroundEnabled = st.backgroundEnabled,
        )
      startReading(ctx, st.bookKey, st.bookTitle, activePages, st.currentPage, settings)
    }
  }

  fun previousPage() {
    val st = _state.value
    if (activePages.isEmpty()) return
    val prev = (st.currentPage - 1).coerceAtLeast(0)
    jumpToPage(prev)
  }

  fun nextPage() {
    val st = _state.value
    if (activePages.isEmpty()) return
    val next = (st.currentPage + 1).coerceAtMost(activePages.lastIndex)
    jumpToPage(next)
  }

  private fun jumpToPage(pageIndex: Int) {
    val ctx = appContext ?: return
    val st = _state.value
    val token = sessionSeq.incrementAndGet()
    activeSessionToken = token
    val chTitle = activePages.getOrNull(pageIndex)?.chapterTitle.orEmpty()
    _state.update { it.copy(currentPage = pageIndex, chapterTitle = chTitle, isSpeaking = true) }
    if (st.backgroundEnabled) {
      startForegroundService(ctx)
    }
    startSleepTickerIfNeeded()
    speakPageInternal(pageIndex, token)
  }

  fun stopReading() {
    sessionSeq.incrementAndGet()
    pendingSpeakAction = null
    activePages = emptyList()
    mainHandler.removeCallbacks(sleepTickRunnable)
    sleepTickerRunning = false
    runCatching { tts?.stop() }
    _state.update { it.copy(isSpeaking = false, sleepTimerRemainingSec = null) }
    val svc = activeService
    if (svc != null) {
      stopRequestedBeforeAttach = false
      serviceStartPending = false
      stopServiceForeground(svc)
    } else if (serviceStartPending) {
      stopRequestedBeforeAttach = true
    }
  }

  fun onReaderClosed(bookKey: String) {
    val st = _state.value
    if (st.bookKey == bookKey && st.isSpeaking && !st.backgroundEnabled) {
      stopReading()
    }
  }

  fun updateSettings(settings: BookReaderSettings) {
    val prev = _state.value
    _state.update {
      it.copy(
        speed = settings.ttsSpeed,
        pitch = settings.ttsPitch,
        activeVoiceName = settings.ttsVoiceName,
        autoAdvancePages = settings.ttsAutoAdvancePages,
        backgroundEnabled = settings.ttsBackgroundEnabled,
      )
    }
    tts?.let { engine ->
      runCatching { engine.setSpeechRate(settings.ttsSpeed.coerceIn(0.6f, 2.2f)) }
      runCatching { engine.setPitch(settings.ttsPitch.coerceIn(0.7f, 1.4f)) }
      if (prev.activeVoiceName != settings.ttsVoiceName) {
        applyVoice(engine, settings.ttsVoiceName)
      }
    }
  }

  fun previewVoice(
    context: Context,
    voiceName: String,
    speed: Float,
    pitch: Float,
    sampleText: String,
  ) {
    val ctx = context.applicationContext
    appContext = ctx
    val runPreview = {
      val engine = tts
      if (engine != null) {
        runCatching {
          engine.setSpeechRate(speed.coerceIn(0.6f, 2.2f))
          engine.setPitch(pitch.coerceIn(0.7f, 1.4f))
          applyVoice(engine, voiceName)
          engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, null, "preview_sample")
        }
      }
    }
    if (ttsReady && tts != null) {
      runPreview()
    } else {
      pendingSpeakAction = runPreview
      ensureEngine(ctx)
    }
  }

  fun setSleepTimer(option: TtsSleepTimerOption) {
    mainHandler.removeCallbacks(sleepTickRunnable)
    sleepTickerRunning = false
    val minutes = option.minutes
    val deadline =
      if (minutes != null && minutes > 0) {
        SystemClock.elapsedRealtime() + minutes * 60_000L
      } else {
        null
      }
    val remSec = deadline?.let { BookTtsHelper.computeRemainingSleepSec(it, SystemClock.elapsedRealtime()) }
    _state.update {
      it.copy(
        sleepTimerOption = option,
        sleepTimerDeadlineElapsedMs = deadline,
        sleepTimerRemainingSec = remSec,
      )
    }
    startSleepTickerIfNeeded()
    appContext?.let { ctx -> BookTtsNotificationHelper.updateIfServiceActive(ctx, activeService, _state.value) }
  }

  private fun clearSleepTimer() {
    mainHandler.removeCallbacks(sleepTickRunnable)
    sleepTickerRunning = false
    _state.update {
      it.copy(
        sleepTimerOption = TtsSleepTimerOption.OFF,
        sleepTimerDeadlineElapsedMs = null,
        sleepTimerRemainingSec = null,
      )
    }
  }

  private fun startSleepTickerIfNeeded() {
    val st = _state.value
    if (st.sleepTimerDeadlineElapsedMs != null && st.isSpeaking && !sleepTickerRunning) {
      sleepTickerRunning = true
      mainHandler.postDelayed(sleepTickRunnable, 1_000L)
    }
  }

  private fun ensureEngine(ctx: Context) {
    if (tts != null) return
    var instance: TextToSpeech? = null
    instance =
      TextToSpeech(ctx) { status ->
        mainHandler.post {
          val engine = instance ?: return@post
          if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            runCatching { engine.shutdown() }
            if (tts === engine) tts = null
            pendingSpeakAction = null
            _state.update { it.copy(isEngineReady = false, isSpeaking = false) }
            activeService?.let(::stopServiceForeground)
            return@post
          }
          val res = engine.setLanguage(Locale.getDefault())
          if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.forLanguageTag("ru-RU"))
          }
          val voiceOptions =
            runCatching {
              engine.voices.orEmpty().map { v -> v.toOption() }
            }.getOrDefault(emptyList())
          val st = _state.value
          applyVoice(engine, st.activeVoiceName)
          engine.setSpeechRate(st.speed.coerceIn(0.6f, 2.2f))
          engine.setPitch(st.pitch.coerceIn(0.7f, 1.4f))
          engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) = Unit

              override fun onDone(utteranceId: String?) {
                if (utteranceId == "preview_sample") return
                if (utteranceId?.startsWith("final_") == true) {
                  val uttToken = utteranceId.split('_').getOrNull(1)?.toIntOrNull() ?: return
                  mainHandler.post { handlePageFinished(uttToken) }
                }
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                if (utteranceId == "preview_sample") return
                val uttToken = utteranceId?.split('_')?.getOrNull(1)?.toIntOrNull()
                if (uttToken != null && uttToken != activeSessionToken) return
                mainHandler.post {
                  if (uttToken == null || uttToken == activeSessionToken) stopReading()
                }
              }

              override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == "preview_sample") return
                val uttToken = utteranceId?.split('_')?.getOrNull(1)?.toIntOrNull()
                if (uttToken != null && uttToken != activeSessionToken) return
                mainHandler.post {
                  if (uttToken == null || uttToken == activeSessionToken) stopReading()
                }
              }

              override fun onStop(utteranceId: String?, interrupted: Boolean) = Unit
            },
          )
          ttsReady = true
          _state.update { it.copy(isEngineReady = true, availableVoices = voiceOptions) }
          val pending = pendingSpeakAction
          pendingSpeakAction = null
          pending?.invoke()
        }
      }
    tts = instance
  }

  private fun handlePageFinished(token: Int) {
    if (token != activeSessionToken) return
    val st = _state.value
    if (!st.isSpeaking) return
    val stopAtChapter = st.sleepTimerOption == TtsSleepTimerOption.END_OF_CHAPTER
    val nextPage =
      BookTtsHelper.resolveNextPageToSpeak(
        currentPage = st.currentPage,
        pages = activePages,
        autoAdvance = st.autoAdvancePages,
        stopAtEndOfChapter = stopAtChapter,
      )
    if (nextPage != null) {
      val chTitle = activePages.getOrNull(nextPage)?.chapterTitle.orEmpty()
      _state.update { it.copy(currentPage = nextPage, chapterTitle = chTitle) }
      speakPageInternal(nextPage, token)
    } else {
      if (stopAtChapter) clearSleepTimer()
      stopReading()
    }
  }

  private fun speakPageInternal(startPageIndex: Int, token: Int) {
    val engine = tts ?: return
    val stopAtChapter = _state.value.sleepTimerOption == TtsSleepTimerOption.END_OF_CHAPTER
    var pageIndex = startPageIndex
    var pageText = ""
    while (true) {
      if (token != activeSessionToken) return
      pageText = activePages.getOrNull(pageIndex)?.text.orEmpty()
      if (pageText.isNotBlank()) break
      val nextPage =
        BookTtsHelper.resolveNextPageToSpeak(
          currentPage = pageIndex,
          pages = activePages,
          autoAdvance = _state.value.autoAdvancePages,
          stopAtEndOfChapter = stopAtChapter,
        )
      if (nextPage == null) {
        if (stopAtChapter) clearSleepTimer()
        stopReading()
        return
      }
      pageIndex = nextPage
    }
    if (pageIndex != _state.value.currentPage) {
      val chTitle = activePages.getOrNull(pageIndex)?.chapterTitle.orEmpty()
      _state.update { it.copy(currentPage = pageIndex, chapterTitle = chTitle) }
    }
    val st = _state.value
    runCatching { engine.setSpeechRate(st.speed.coerceIn(0.6f, 2.2f)) }
    runCatching { engine.setPitch(st.pitch.coerceIn(0.7f, 1.4f)) }
    applyVoice(engine, st.activeVoiceName)

    val chunks = BookTtsHelper.splitForTts(pageText)
    var ok = false
    chunks.forEachIndexed { idx, chunk ->
      val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
      val uttId = if (idx == chunks.lastIndex) "final_${token}_${pageIndex}_$idx" else "part_${token}_${pageIndex}_$idx"
      val res = runCatching { engine.speak(chunk, mode, null, uttId) }.getOrDefault(TextToSpeech.ERROR)
      if (res == TextToSpeech.SUCCESS) ok = true
    }
    if (!ok) {
      stopReading()
    } else {
      appContext?.let { ctx -> BookTtsNotificationHelper.updateIfServiceActive(ctx, activeService, _state.value) }
    }
  }

  private fun applyVoice(engine: TextToSpeech, voiceName: String) {
    if (voiceName.isBlank()) {
      val res = runCatching { engine.setLanguage(Locale.getDefault()) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
      if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
        runCatching { engine.setLanguage(Locale.forLanguageTag("ru-RU")) }
      }
      return
    }
    val match = runCatching { engine.voices?.firstOrNull { it.name == voiceName } }.getOrNull() ?: return
    runCatching { engine.voice = match }
  }

  private fun startForegroundService(ctx: Context) {
    serviceStartPending = true
    stopRequestedBeforeAttach = false
    runCatching {
      val intent = Intent(ctx, BookTtsService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ctx.startForegroundService(intent)
      } else {
        ctx.startService(intent)
      }
    }.onFailure {
      serviceStartPending = false
    }
  }

  private fun Voice.toOption(): TtsVoiceOption {
    val langTag = locale?.toLanguageTag().orEmpty()
    val langCode = locale?.language?.lowercase(Locale.US).orEmpty()
    val cleanName =
      name
        .substringAfterLast('#')
        .substringAfterLast('-')
        .replaceFirstChar { it.uppercaseChar() }
    val localeLabel = locale?.displayName?.takeIf { it.isNotBlank() } ?: langTag
    return TtsVoiceOption(
      name = name,
      displayLabel = "$localeLabel • $cleanName",
      languageTag = langTag,
      languageCode = langCode,
      isNetworkRequired = isNetworkConnectionRequired,
      quality = quality,
    )
  }
}

class BookTtsService : Service() {
  override fun onCreate() {
    super.onCreate()
    BookTtsManager.attachService(this)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    BookTtsNotificationHelper.updateIfServiceActive(this, this, BookTtsManager.state.value)
    return START_NOT_STICKY
  }

  override fun onDestroy() {
    BookTtsManager.detachService(this)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}

internal object BookTtsNotificationHelper {
  const val CHANNEL_ID = "book_tts_playback"
  const val NOTIFICATION_ID = 2006

  const val ACTION_PREV = "com.example.videodownloader.action.BOOK_TTS_PREV"
  const val ACTION_TOGGLE = "com.example.videodownloader.action.BOOK_TTS_TOGGLE"
  const val ACTION_NEXT = "com.example.videodownloader.action.BOOK_TTS_NEXT"
  const val ACTION_STOP = "com.example.videodownloader.action.BOOK_TTS_STOP"

  private fun localizedContext(context: Context): Context {
    val app = context.applicationContext as? VideoDownloaderApp ?: return context
    return createLocalizedContext(context, app.preferences.getAppLanguage())
  }

  fun updateIfServiceActive(context: Context, service: BookTtsService?, state: BookTtsState) {
    if (service == null) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }
    runCatching {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, buildNotification(context, state))
    }
  }

  fun buildNotification(context: Context, state: BookTtsState): Notification {
    val lctx = localizedContext(context)
    ensureChannel(lctx)
    val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    val openIntent =
      PendingIntent.getActivity(
        context,
        600,
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        piFlags,
      )

    fun receiverPi(action: String, code: Int): PendingIntent =
      PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, BookTtsActionReceiver::class.java).apply { this.action = action },
        piFlags,
      )

    val pagePart =
      if (state.totalPages > 0) "${state.currentPage + 1} / ${state.totalPages}" else "${state.currentPage + 1}"
    val chPart = state.chapterTitle.trim().takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()
    val timerPart =
      when {
        state.sleepTimerRemainingSec != null -> " • ⏱ ${BookTtsHelper.formatSleepCountdown(state.sleepTimerRemainingSec)}"
        state.sleepTimerOption == TtsSleepTimerOption.END_OF_CHAPTER -> " • ⏱ ${lctx.getString(R.string.reader_tts_sleep_chapter)}"
        else -> ""
      }
    val body = "${lctx.getString(R.string.reader_tts_notif_page, pagePart)}$chPart$timerPart"

    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_player_notification)
      .setContentTitle(state.bookTitle.ifBlank { lctx.getString(R.string.reader_tts_sheet_title) })
      .setContentText(body)
      .setOngoing(state.isSpeaking)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setShowWhen(false)
      .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setContentIntent(openIntent)
      .addAction(0, "◀", receiverPi(ACTION_PREV, 601))
      .addAction(0, lctx.getString(if (state.isSpeaking) R.string.notif_action_pause else R.string.notif_action_resume), receiverPi(ACTION_TOGGLE, 602))
      .addAction(0, "▶", receiverPi(ACTION_NEXT, 603))
      .addAction(0, lctx.getString(R.string.notif_action_cancel), receiverPi(ACTION_STOP, 604))
      .build()
  }

  private fun ensureChannel(lctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = lctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        lctx.getString(R.string.reader_tts_notif_channel),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = lctx.getString(R.string.reader_tts_notif_channel_desc)
        setSound(null, null)
        setShowBadge(false)
      }
    manager.createNotificationChannel(channel)
  }
}

class BookTtsActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    when (intent?.action) {
      BookTtsNotificationHelper.ACTION_PREV -> BookTtsManager.previousPage()
      BookTtsNotificationHelper.ACTION_TOGGLE -> BookTtsManager.togglePlayPauseFromNotification()
      BookTtsNotificationHelper.ACTION_NEXT -> BookTtsManager.nextPage()
      BookTtsNotificationHelper.ACTION_STOP -> BookTtsManager.stopReading()
    }
  }
}

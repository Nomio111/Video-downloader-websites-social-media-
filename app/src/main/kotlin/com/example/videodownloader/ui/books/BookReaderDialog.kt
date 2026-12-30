package com.example.videodownloader.ui.books

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.LruCache
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.videodownloader.ui.common.blockParentHorizontalPager
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import java.io.Closeable
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NIGHT_INVERT_MATRIX =
  ColorMatrix(
    floatArrayOf(
      -0.92f, 0f, 0f, 0f, 235f,
      0f, -0.92f, 0f, 0f, 235f,
      0f, 0f, -0.92f, 0f, 235f,
      0f, 0f, 0f, 1f, 0f,
    ),
  )

private val SEPIA_MATRIX =
  ColorMatrix(
    floatArrayOf(
      0.95f, 0f, 0f, 0f, 0f,
      0f, 0.88f, 0f, 0f, 0f,
      0f, 0f, 0.72f, 0f, 0f,
      0f, 0f, 0f, 1f, 0f,
    ),
  )

private val TWILIGHT_MATRIX =
  ColorMatrix(
    floatArrayOf(
      0.78f, 0f, 0f, 0f, 0f,
      0f, 0.76f, 0f, 0f, 0f,
      0f, 0f, 0.82f, 0f, 0f,
      0f, 0f, 0f, 1f, 0f,
    ),
  )

private fun themeBackgroundColor(theme: ReadingTheme): Color =
  when (theme) {
    ReadingTheme.DAY -> Color(0xFFFFFFFF)
    ReadingTheme.SEPIA -> Color(0xFFF4ECD8)
    ReadingTheme.TWILIGHT -> Color(0xFF231F2B)
    ReadingTheme.NIGHT -> Color(0xFF101014)
  }

private fun themeTextColor(theme: ReadingTheme): Color =
  when (theme) {
    ReadingTheme.DAY -> Color(0xFF1F1A24)
    ReadingTheme.SEPIA -> Color(0xFF3E3020)
    ReadingTheme.TWILIGHT -> Color(0xFFD9D2E2)
    ReadingTheme.NIGHT -> Color(0xFFCBC6D2)
  }

private fun fixedLayoutColorFilter(
  theme: ReadingTheme,
  format: BookReaderFormat,
  isManga: Boolean,
  settings: BookReaderSettings,
): ColorFilter? {
  // Never invert, tint, or distort manga/comic artwork — neither CBZ nor manga PDFs.
  if (isManga || format == BookReaderFormat.CBZ) {
    return null
  }
  return when (theme) {
    ReadingTheme.DAY -> null
    ReadingTheme.SEPIA -> ColorFilter.colorMatrix(SEPIA_MATRIX)
    ReadingTheme.TWILIGHT -> ColorFilter.colorMatrix(TWILIGHT_MATRIX)
    ReadingTheme.NIGHT ->
      if (settings.shouldInvertPageColors(theme, format, isManga)) {
        ColorFilter.colorMatrix(NIGHT_INVERT_MATRIX)
      } else {
        null
      }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

private fun closeQuietlyAsync(source: Closeable?) {
  if (source == null) return
  CoroutineScope(Dispatchers.IO).launch {
    runCatching { source.close() }
  }
}

private fun splitForTts(text: String, maxChunkLen: Int = 3400): List<String> {
  if (text.length <= maxChunkLen) return listOf(text)
  val chunks = mutableListOf<String>()
  var pos = 0
  while (pos < text.length) {
    val hardEnd = (pos + maxChunkLen).coerceAtMost(text.length)
    val cut =
      if (hardEnd < text.length) {
        text.lastIndexOf('.', hardEnd).takeIf { it > pos + 600 }
          ?.plus(1)
          ?: text.lastIndexOf(' ', hardEnd).takeIf { it > pos + 600 }
          ?: hardEnd
      } else {
        hardEnd
      }
    val piece = text.substring(pos, cut).trim()
    if (piece.isNotEmpty()) chunks += piece
    pos = cut
  }
  return chunks
}

@Composable
fun BookReaderDialog(
  item: DownloadedItem,
  store: BookReaderStore,
  initialPageOverride: Int? = null,
  onOpenExternal: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val config = LocalConfiguration.current
  val mainHandler = remember { Handler(Looper.getMainLooper()) }
  val bookKey = remember(item) { BookShelfHelper.buildBookKey(item.id, item.contentUri, item.fileName) }
  val format = remember(item) { BookReaderFormat.detect(item.fileName, item.mimeType) }

  var settings by remember(bookKey) {
    mutableStateOf(store.loadSettingsForBook(format.isFixedLayout))
  }
  var pageMode by remember(bookKey) {
    mutableStateOf(
      if (store.hasSavedPageModeForBook(format.isFixedLayout)) {
        settings.pageMode
      } else {
        BookShelfHelper.effectiveInitialPageMode(settings, item)
      },
    )
  }

  val initialProgress = remember(bookKey) { store.loadProgress(bookKey) }
  var currentPage by remember(bookKey) {
    mutableIntStateOf((initialPageOverride ?: initialProgress?.lastPage ?: 0).coerceAtLeast(0))
  }
  var sliderDragPage by remember(bookKey) { mutableStateOf<Float?>(null) }
  var totalPages by remember(bookKey) { mutableIntStateOf(0) }
  var userHasNavigated by remember(bookKey) { mutableStateOf(false) }
  var isFavorite by remember(bookKey) { mutableStateOf(initialProgress?.isFavorite ?: false) }
  var bookmarks by remember(bookKey) { mutableStateOf(initialProgress?.bookmarks.orEmpty()) }

  var isLoading by remember(bookKey) { mutableStateOf(true) }
  var loadError by remember(bookKey) { mutableStateOf<String?>(null) }

  var pdfSource by remember(bookKey) { mutableStateOf<PdfDocumentSource?>(null) }
  var cbzSource by remember(bookKey) { mutableStateOf<CbzComicSource?>(null) }
  var textBook by remember(bookKey) { mutableStateOf<ParsedTextBook?>(null) }

  val targetWidthPx =
    remember(config.screenWidthDp, density.density) {
      (config.screenWidthDp * density.density * 1.25f).roundToInt().coerceIn(720, 1800)
    }

  val bitmapCache =
    remember(bookKey, settings.autoCropMargins, targetWidthPx) {
      val maxCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 10L).toInt().coerceIn(12 * 1024, 32 * 1024)
      object : LruCache<Int, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
      }
    }

  val thumbCache =
    remember(bookKey) {
      object : LruCache<Int, Bitmap>(4 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
      }
    }

  var overlayVisible by remember(bookKey) { mutableStateOf(true) }
  var showSettingsSheet by remember(bookKey) { mutableStateOf(false) }
  var showTocSheet by remember(bookKey) { mutableStateOf(false) }
  var showAddBookmarkDialog by remember(bookKey) { mutableStateOf(false) }
  var showJumpPageDialog by remember(bookKey) { mutableStateOf(false) }
  var showTranslatorDialog by remember(bookKey) { mutableStateOf(false) }

  // Pinch-zoom, pan & magnifying loupe for fixed-layout (PDF / CBZ manga)
  var zoomScale by remember(bookKey) { mutableFloatStateOf(1f) }
  var panX by remember(bookKey) { mutableFloatStateOf(0f) }
  var panY by remember(bookKey) { mutableFloatStateOf(0f) }
  var loupeEnabled by remember(bookKey) { mutableStateOf(false) }
  var loupeTouchPos by remember(bookKey) { mutableStateOf<Offset?>(null) }
  var autoScrollActive by remember(bookKey) { mutableStateOf(false) }
  var autoScrollPaused by remember(bookKey) { mutableStateOf(false) }
  var currentPageBitmap by remember(bookKey) { mutableStateOf<Bitmap?>(null) }
  var readerViewportSize by remember(bookKey) { mutableStateOf(IntSize.Zero) }

  // Process-wide audiobook Text-To-Speech state (supports background reading, sleep timer, voice picker)
  val ttsState by BookTtsManager.state.collectAsState()
  val isTtsSpeaking = ttsState.isSpeaking && ttsState.bookKey == bookKey
  var showTtsDialog by remember(bookKey) { mutableStateOf(false) }

  LaunchedEffect(bookKey, format) {
    if (format.isReflowableText) {
      BookTtsManager.prepareVoices(context, settings)
    }
  }

  LaunchedEffect(ttsState.bookKey, ttsState.currentPage, ttsState.isSpeaking) {
    if (ttsState.isSpeaking && ttsState.bookKey == bookKey && ttsState.currentPage != currentPage) {
      if (ttsState.currentPage in 0 until totalPages) {
        userHasNavigated = true
        currentPage = ttsState.currentPage
      }
    }
  }

  DisposableEffect(bookKey) {
    onDispose {
      BookTtsManager.onReaderClosed(bookKey)
    }
  }

  val stopTts: () -> Unit = {
    BookTtsManager.stopReading()
  }

  val speakCurrentPage: () -> Unit = {
    val pages = textBook?.pages.orEmpty()
    val resolvedTitle = textBook?.title?.takeIf { it.isNotBlank() } ?: item.fileName
    if (pages.isNotEmpty()) {
      BookTtsManager.startReading(
        context = context,
        bookKey = bookKey,
        bookTitle = resolvedTitle,
        pages = pages,
        startPage = currentPage,
        settings = settings,
      )
    }
  }

  // Open document source cleanly (resets previous sources on book switch and closes on cancellation)
  LaunchedEffect(bookKey, format) {
    isLoading = true
    loadError = null
    totalPages = 0
    userHasNavigated = false
    closeQuietlyAsync(pdfSource)
    closeQuietlyAsync(cbzSource)
    pdfSource = null
    cbzSource = null
    textBook = null

    val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull()
    if (uri == null || !format.isSupported) {
      loadError = context.getString(R.string.reader_unsupported_format)
      isLoading = false
      return@LaunchedEffect
    }
    try {
      when (format) {
        BookReaderFormat.PDF -> {
          val src = withContext(Dispatchers.IO) { PdfDocumentSource.open(context, uri) }
          if (src == null || src.pageCount <= 0) {
            closeQuietlyAsync(src)
            loadError = context.getString(R.string.reader_open_failed)
          } else {
            pdfSource = src
            totalPages = src.pageCount
            currentPage = currentPage.coerceIn(0, src.pageCount - 1)
          }
        }
        BookReaderFormat.CBZ -> {
          val src = withContext(Dispatchers.IO) { CbzComicSource.open(context, uri) }
          if (src == null || src.pageCount <= 0) {
            closeQuietlyAsync(src)
            loadError = context.getString(R.string.reader_open_failed)
          } else {
            cbzSource = src
            totalPages = src.pageCount
            currentPage = currentPage.coerceIn(0, src.pageCount - 1)
          }
        }
        BookReaderFormat.EPUB, BookReaderFormat.FB2, BookReaderFormat.TXT -> {
          val parsed = TextBookParser.parseBook(context, uri, item.fileName, item.mimeType)
          if (parsed == null || parsed.pages.isEmpty()) {
            loadError = context.getString(R.string.reader_open_failed)
          } else {
            textBook = parsed
            totalPages = parsed.pages.size
            currentPage = currentPage.coerceIn(0, parsed.pages.size - 1)
          }
        }
        BookReaderFormat.UNSUPPORTED -> {
          loadError = context.getString(R.string.reader_unsupported_format)
        }
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Throwable) {
      loadError = context.getString(R.string.reader_open_failed)
    } finally {
      isLoading = false
    }
  }

  DisposableEffect(pdfSource, cbzSource) {
    val p = pdfSource
    val c = cbzSource
    onDispose {
      closeQuietlyAsync(p)
      closeQuietlyAsync(c)
    }
  }

  // Persist reading position safely (never overwrites TO_READ/READ on mere open)
  LaunchedEffect(currentPage, totalPages, userHasNavigated) {
    if (totalPages > 0) {
      store.savePageProgress(
        key = bookKey,
        fileName = item.fileName,
        contentUri = item.contentUri,
        pageIndex = currentPage,
        totalPages = totalPages,
        userNavigated = userHasNavigated,
      )
    }
  }

  // Separate orientation save/restore from mode switching to prevent rotation flicker
  val activity = remember(context) { context.findActivity() }
  DisposableEffect(activity) {
    val prevOrientation = activity?.requestedOrientation
    onDispose {
      if (activity != null && prevOrientation != null) {
        activity.requestedOrientation = prevOrientation
      }
    }
  }
  LaunchedEffect(activity, settings.orientationMode) {
    if (activity != null) {
      activity.requestedOrientation =
        when (settings.orientationMode) {
          ReaderOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
          ReaderOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
          ReaderOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
  }

  val navigateToPage: (Int) -> Unit = { target ->
    if (totalPages > 0) {
      val clamped = target.coerceIn(0, totalPages - 1)
      if (clamped != currentPage) {
        userHasNavigated = true
        currentPage = clamped
        if (isTtsSpeaking && ttsState.currentPage != clamped) stopTts()
      }
    }
  }

  val stepPage: (Int) -> Unit = { delta -> navigateToPage(currentPage + delta) }

  val isMangaItem = remember(item) { BookShelfHelper.isMangaItem(item) }
  val isAppDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val effectiveTheme = settings.resolveEffectiveTheme(isAppDarkTheme)
  val bgColor = themeBackgroundColor(effectiveTheme)
  val fgColor = themeTextColor(effectiveTheme)
  val colorFilter = fixedLayoutColorFilter(effectiveTheme, format, isMangaItem, settings)

  val loadFixedPage: suspend (Int) -> Bitmap? =
    remember(pdfSource, cbzSource, bitmapCache, targetWidthPx, settings.autoCropMargins) {
      { idx ->
        bitmapCache.get(idx)
          ?: withContext(Dispatchers.IO) {
            val rendered =
              pdfSource?.renderPage(idx, targetWidthPx, settings.autoCropMargins)
                ?: cbzSource?.decodePage(idx, targetWidthPx, settings.autoCropMargins)
            if (rendered != null) {
              bitmapCache.put(idx, rendered)
            }
            rendered
          }
      }
    }

  val currentChapterTitle =
    remember(textBook, currentPage) {
      textBook?.pages?.getOrNull(currentPage)?.chapterTitle.orEmpty()
    }

  val handleUpdateSettings: (BookReaderSettings) -> Unit = { next ->
    settings = next
    store.saveSettingsForBook(next, format.isFixedLayout)
    BookTtsManager.updateSettings(next)
  }

  val latestZoomScale by rememberUpdatedState(zoomScale)
  val latestLockZoom by rememberUpdatedState(settings.lockZoomAcrossPages)
  val latestPageMode by rememberUpdatedState(pageMode)

  Dialog(
    onDismissRequest = {
      stopTts()
      onDismiss()
    },
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    LaunchedEffect(dialogWindow, settings.keepScreenOn, settings.brightnessOverride, overlayVisible) {
      val win = dialogWindow ?: return@LaunchedEffect
      if (settings.keepScreenOn) {
        win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      } else {
        win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
      val attrs = win.attributes
      attrs.screenBrightness =
        if (settings.brightnessOverride < 0f) {
          WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
          settings.brightnessOverride.coerceIn(0.05f, 1f)
        }
      win.attributes = attrs
      val ctrl = WindowCompat.getInsetsController(win, win.decorView)
      ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      if (overlayVisible) {
        ctrl.show(WindowInsetsCompat.Type.systemBars())
      } else {
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
      }
    }
    DisposableEffect(dialogWindow) {
      onDispose {
        val win = dialogWindow ?: return@onDispose
        WindowCompat.getInsetsController(win, win.decorView).show(WindowInsetsCompat.Type.systemBars())
      }
    }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(bgColor)
          .onPreviewKeyEvent { keyEvent ->
            if (!settings.volumeKeysFlip || totalPages <= 0) return@onPreviewKeyEvent false
            val code = keyEvent.nativeKeyEvent.keyCode
            if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
              return@onPreviewKeyEvent false
            }
            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
              stepPage(if (code == KeyEvent.KEYCODE_VOLUME_DOWN) +1 else -1)
            }
            // Consume both ACTION_DOWN and ACTION_UP so system volume HUD does not appear.
            true
          },
    ) {
      when {
        isLoading -> {
          Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
              text = stringResource(R.string.reader_loading),
              color = fgColor,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        loadError != null -> {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = loadError.orEmpty(),
              color = fgColor,
              style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = {
              stopTts()
              onDismiss()
              onOpenExternal()
            }) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(6.dp))
              Text(stringResource(R.string.action_open_external_player))
            }
          }
        }
        totalPages > 0 -> {
          // Initialize pager/list ONLY once totalPages > 0 so initialPage is never clamped to 0!
          val pagerState =
            rememberPagerState(initialPage = currentPage.coerceIn(0, totalPages - 1)) { totalPages }
          val verticalListState =
            rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceIn(0, totalPages - 1))

          LaunchedEffect(currentPage, pageMode) {
            val target = currentPage.coerceIn(0, totalPages - 1)
            if (pageMode == ReaderPageMode.VERTICAL_SCROLL) {
              if (verticalListState.firstVisibleItemIndex != target) {
                verticalListState.scrollToItem(target)
              }
            } else {
              if (settings.shouldResetZoomOnPageChange()) {
                zoomScale = 1f
              }
              panX = 0f
              panY = 0f
              if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
              }
            }
          }

          val scrollDensity = LocalDensity.current
          val latestScrollSpeedDp by rememberUpdatedState(settings.autoScrollSpeedDpPerSec)
          LaunchedEffect(autoScrollActive, autoScrollPaused, pageMode, verticalListState) {
            if (!autoScrollActive || autoScrollPaused || pageMode != ReaderPageMode.VERTICAL_SCROLL) {
              return@LaunchedEffect
            }
            var lastFrameNs = 0L
            while (autoScrollActive && !autoScrollPaused && pageMode == ReaderPageMode.VERTICAL_SCROLL) {
              val shouldStop =
                withFrameNanos { nowNs ->
                  val prevNs = lastFrameNs
                  lastFrameNs = nowNs
                  if (prevNs == 0L) return@withFrameNanos false
                  val dtSec = ((nowNs - prevNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                  val pxPerSec = with(scrollDensity) { BookReaderSettings.sanitizeAutoScrollSpeed(latestScrollSpeedDp).dp.toPx() }
                  val deltaPx = pxPerSec * dtSec
                  if (!verticalListState.canScrollForward) {
                    true
                  } else {
                    verticalListState.dispatchRawDelta(deltaPx)
                    false
                  }
                }
              if (shouldStop) {
                autoScrollActive = false
                autoScrollPaused = false
                break
              }
            }
          }

          LaunchedEffect(pagerState, pageMode) {
            if (pageMode != ReaderPageMode.VERTICAL_SCROLL) {
              snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { idx ->
                if (idx != currentPage && idx in 0 until totalPages) {
                  userHasNavigated = true
                  currentPage = idx
                  if (isTtsSpeaking && ttsState.currentPage != idx) stopTts()
                }
              }
            }
          }

          LaunchedEffect(verticalListState, pageMode) {
            if (pageMode == ReaderPageMode.VERTICAL_SCROLL) {
              snapshotFlow { verticalListState.firstVisibleItemIndex }.distinctUntilChanged().collect { idx ->
                if (idx != currentPage && idx in 0 until totalPages) {
                  userHasNavigated = true
                  currentPage = idx
                  if (isTtsSpeaking && ttsState.currentPage != idx) stopTts()
                }
              }
            }
          }

          val pageTapModifier =
            Modifier.pointerInput(bookKey, format.isFixedLayout) {
              detectTapGestures(
                onDoubleTap = {
                  if (format.isFixedLayout) {
                    if (latestZoomScale > 1.1f) {
                      zoomScale = 1f
                      panX = 0f
                      panY = 0f
                    } else {
                      zoomScale = 2.2f
                    }
                  } else {
                    overlayVisible = !overlayVisible
                  }
                },
                onTap = { offset ->
                  val mode = latestPageMode
                  val zoomed = latestZoomScale > 1.05f
                  if (mode == ReaderPageMode.VERTICAL_SCROLL || (zoomed && !latestLockZoom)) {
                    overlayVisible = !overlayVisible
                    return@detectTapGestures
                  }
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val ratio = offset.x / w
                  when {
                    ratio < 0.25f -> if (mode == ReaderPageMode.PAGED_RTL) stepPage(+1) else stepPage(-1)
                    ratio > 0.75f -> if (mode == ReaderPageMode.PAGED_RTL) stepPage(-1) else stepPage(+1)
                    else -> overlayVisible = !overlayVisible
                  }
                },
              )
            }

          val pinchZoomModifier =
            if (format.isFixedLayout) {
              Modifier.pointerInput(bookKey) {
                awaitEachGesture {
                  var hadMultiTouch = false
                  while (true) {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                      hadMultiTouch = true
                      val zoom = event.calculateZoom()
                      val pan = event.calculatePan()
                      val next = (zoomScale * zoom).coerceIn(1f, 4f)
                      zoomScale = next
                      if (next > 1.02f) {
                        val maxX = size.width * (next - 1f) * 0.5f
                        val maxY = size.height * (next - 1f) * 0.5f
                        panX = (panX + pan.x).coerceIn(-maxX, maxX)
                        panY = (panY + pan.y).coerceIn(-maxY, maxY)
                      } else {
                        panX = 0f
                        panY = 0f
                      }
                      event.changes.forEach { it.consume() }
                    } else if (!hadMultiTouch && pressedCount == 1 && zoomScale > 1.05f) {
                      val pan = event.calculatePan()
                      val maxX = size.width * (zoomScale - 1f) * 0.5f
                      val maxY = size.height * (zoomScale - 1f) * 0.5f
                      panX = (panX + pan.x).coerceIn(-maxX, maxX)
                      panY = (panY + pan.y).coerceIn(-maxY, maxY)
                      event.changes.forEach { it.consume() }
                    }
                    if (pressedCount == 0) break
                  }
                }
              }
            } else {
              Modifier
            }

          if (pageMode == ReaderPageMode.VERTICAL_SCROLL) {
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .onSizeChanged { readerViewportSize = it }
                  .then(pinchZoomModifier)
                  .then(pageTapModifier)
                  .graphicsLayer {
                    if (format.isFixedLayout) {
                      scaleX = zoomScale
                      scaleY = zoomScale
                      translationX = panX
                      translationY = panY
                    }
                  },
            ) {
              LazyColumn(
                state = verticalListState,
                userScrollEnabled = !format.isFixedLayout || zoomScale <= 1.05f,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (format == BookReaderFormat.CBZ) 0.dp else 8.dp),
              ) {
                item(key = "top_inset") {
                  Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.safeDrawing))
                }
                items(count = totalPages, key = { it }) { idx ->
                  if (format.isFixedLayout) {
                    FixedLayoutPageView(
                      pageIndex = idx,
                      loadPage = loadFixedPage,
                      colorFilter = colorFilter,
                      isManga = format == BookReaderFormat.CBZ,
                      autoHeight = true,
                      fitWidth = false,
                      zoomScale = 1f,
                      panX = 0f,
                      panY = 0f,
                      onBitmapLoaded = { loadedIdx, bmp ->
                        if (loadedIdx == currentPage) currentPageBitmap = bmp
                      },
                    )
                  } else {
                    val page = textBook?.pages?.getOrNull(idx)
                    if (page != null) {
                      TextBookPageView(
                        page = page,
                        pageIndex = idx,
                        settings = settings,
                        textColor = fgColor,
                        scrollable = false,
                      )
                    }
                  }
                }
                item(key = "bottom_inset") {
                  Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
                }
              }
            }
          } else {
            val dir =
              if (pageMode == ReaderPageMode.PAGED_RTL) {
                LayoutDirection.Rtl
              } else {
                LayoutDirection.Ltr
              }
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
              HorizontalPager(
                state = pagerState,
                userScrollEnabled = zoomScale <= 1.05f && !loupeEnabled,
                key = { it },
                modifier =
                  Modifier
                    .fillMaxSize()
                    .onSizeChanged { readerViewportSize = it }
                    .then(pinchZoomModifier)
                    .then(pageTapModifier),
              ) { pageIdx ->
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                  if (format.isFixedLayout) {
                    FixedLayoutPageView(
                      pageIndex = pageIdx,
                      loadPage = loadFixedPage,
                      colorFilter = colorFilter,
                      isManga = format == BookReaderFormat.CBZ,
                      autoHeight = false,
                      fitWidth = settings.fitPageWidth,
                      zoomScale = zoomScale,
                      panX = panX,
                      panY = panY,
                      onBitmapLoaded = { loadedIdx, bmp ->
                        if (loadedIdx == currentPage) currentPageBitmap = bmp
                      },
                    )
                  } else {
                    val page = textBook?.pages?.getOrNull(pageIdx)
                    if (page != null) {
                      TextBookPageView(
                        page = page,
                        pageIndex = pageIdx,
                        settings = settings,
                        textColor = fgColor,
                        scrollable = true,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Slim persistent page indicator when overlay is hidden
      if (!overlayVisible && totalPages > 0) {
        val pct = (((currentPage + 1).toFloat() / totalPages.toFloat()) * 100f).toInt().coerceIn(0, 100)
        Surface(
          color = Color.Black.copy(alpha = 0.42f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = 10.dp, bottom = 6.dp),
        ) {
          Text(
            text = "${currentPage + 1}/$totalPages • $pct%",
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }

      // Interactive circular magnifying loupe for manga/PDF fine-text inspection
      if (format.isFixedLayout && loupeEnabled) {
        val density = LocalDensity.current
        val loupeDiameterDp = 168.dp
        val loupeDiameterPx = with(density) { loupeDiameterDp.toPx() }
        val liftOffsetPx = with(density) { 104.dp.toPx() }
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .pointerInput(bookKey, loupeEnabled) {
                awaitEachGesture {
                  val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
                  loupeTouchPos = down.position
                  down.consume()
                  while (true) {
                    val event = awaitPointerEvent()
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active == null) {
                      loupeTouchPos = null
                      break
                    }
                    loupeTouchPos = active.position
                    active.consume()
                  }
                }
              },
        ) {
          val touch = loupeTouchPos
          val bmp = currentPageBitmap
          if (touch == null) {
            Surface(
              color = Color.Black.copy(alpha = 0.68f),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 86.dp),
            ) {
              Text(
                text = stringResource(R.string.reader_loupe_hint),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              )
            }
          } else if (bmp != null && !bmp.isRecycled && readerViewportSize.width > 0 && readerViewportSize.height > 0) {
            val safeZoom = zoomScale.coerceAtLeast(1f)
            val cw = readerViewportSize.width.toFloat()
            val ch = readerViewportSize.height.toFloat()
            val unzoomedTouchX = (touch.x - cw / 2f - panX) / safeZoom + cw / 2f
            val unzoomedTouchY = (touch.y - ch / 2f - panY) / safeZoom + ch / 2f
            val drawRect =
              BookZoomHelper.computeImageDrawRect(
                containerW = cw,
                containerH = ch,
                bitmapW = bmp.width,
                bitmapH = bmp.height,
                fillWidth = settings.fitPageWidth || pageMode == ReaderPageMode.VERTICAL_SCROLL,
              )
            val srcRect =
              BookZoomHelper.computeLoupeSourceRect(
                touchX = unzoomedTouchX,
                touchY = unzoomedTouchY,
                loupeDiameterPx = loupeDiameterPx / safeZoom,
                drawRect = drawRect,
                bitmapW = bmp.width,
                bitmapH = bmp.height,
              )
            if (srcRect != null) {
              val preferredY = touch.y - liftOffsetPx - loupeDiameterPx / 2f
              val loupeTop =
                if (preferredY < 24f) {
                  (touch.y + 44f).coerceAtMost((readerViewportSize.height - loupeDiameterPx - 12f).coerceAtLeast(0f))
                } else {
                  preferredY
                }
              val loupeLeft =
                (touch.x - loupeDiameterPx / 2f)
                  .coerceIn(8f, (readerViewportSize.width - loupeDiameterPx - 8f).coerceAtLeast(8f))
              Canvas(
                modifier =
                  Modifier
                    .offset { IntOffset(loupeLeft.roundToInt(), loupeTop.roundToInt()) }
                    .size(loupeDiameterDp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(2.5.dp, Color(0xFFFFB4CC), CircleShape),
              ) {
                drawImage(
                  image = bmp.asImageBitmap(),
                  srcOffset = IntOffset(srcRect.left, srcRect.top),
                  srcSize = IntSize(srcRect.width, srcRect.height),
                  dstOffset = IntOffset.Zero,
                  dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                  colorFilter = colorFilter,
                )
              }
            }
          }
        }
      }

      // Compact floating auto-scroll control pill (stays accessible while reading webtoons/manga)
      if (autoScrollActive && !overlayVisible && pageMode == ReaderPageMode.VERTICAL_SCROLL) {
        Surface(
          color = Color(0xCC211B2B),
          shape = RoundedCornerShape(22.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          shadowElevation = 6.dp,
          modifier =
            Modifier
              .align(Alignment.BottomCenter)
              .safeDrawingPadding()
              .padding(bottom = 14.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            IconButton(
              onClick = {
                val next = BookReaderSettings.sanitizeAutoScrollSpeed(settings.autoScrollSpeedDpPerSec - 12f)
                handleUpdateSettings(settings.copy(autoScrollSpeedDpPerSec = next))
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Default.Remove, contentDescription = "-", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
              text = stringResource(R.string.reader_auto_scroll_speed_short, settings.autoScrollSpeedDpPerSec.roundToInt()),
              color = Color(0xFFFFD8E8),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(
              onClick = {
                val next = BookReaderSettings.sanitizeAutoScrollSpeed(settings.autoScrollSpeedDpPerSec + 12f)
                handleUpdateSettings(settings.copy(autoScrollSpeedDpPerSec = next))
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Default.Add, contentDescription = "+", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(
              onClick = { autoScrollPaused = !autoScrollPaused },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                if (autoScrollPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = stringResource(R.string.reader_auto_scroll_toggle),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
            IconButton(
              onClick = {
                autoScrollActive = false
                autoScrollPaused = false
              },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            }
          }
        }
      }

      // Top floating plum-tinted overlay bar
      AnimatedVisibility(
        visible = overlayVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color(0xEB1B1526), Color(0xC21B1526), Color.Transparent),
                ),
              )
              .safeDrawingPadding()
              .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color = Color(0xFF2E253D).copy(alpha = 0.88f),
              shape = CircleShape,
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
              onClick = {
                stopTts()
                onDismiss()
              },
              modifier = Modifier.size(34.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = stringResource(R.string.action_close),
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = textBook?.title?.takeIf { it.isNotBlank() } ?: item.fileName.substringBeforeLast('.'),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                  shape = RoundedCornerShape(6.dp),
                ) {
                  Text(
                    text = format.badge,
                    color = Color(0xFFF3E5F5),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                  )
                }
                if (currentChapterTitle.isNotBlank()) {
                  Text(
                    text = currentChapterTitle,
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            Surface(
              color = Color(0xFF2E253D).copy(alpha = 0.84f),
              shape = RoundedCornerShape(22.dp),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = {
                    val nextTheme =
                      if (effectiveTheme == ReadingTheme.NIGHT) ReadingTheme.DAY else ReadingTheme.NIGHT
                    handleUpdateSettings(settings.copy(followAppTheme = false, theme = nextTheme))
                  },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = if (effectiveTheme == ReadingTheme.NIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = stringResource(R.string.reader_theme_label),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
                IconButton(
                  onClick = { showTocSheet = true },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = stringResource(R.string.reader_tab_toc_short),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
                IconButton(
                  onClick = { showSettingsSheet = true },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = stringResource(R.string.reader_settings_title),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Compact floating sleep-timer indicator rendered above top overlay bar in z-order
      val ttsSleepBadgeText =
        if (isTtsSpeaking) {
          val remSec = ttsState.sleepTimerRemainingSec
          when {
            remSec != null -> "⏱ ${BookTtsHelper.formatSleepCountdown(remSec)}"
            ttsState.sleepTimerOption == TtsSleepTimerOption.END_OF_CHAPTER ->
              "⏱ ${stringResource(R.string.reader_tts_sleep_chapter)}"
            else -> null
          }
        } else {
          null
        }
      if (ttsSleepBadgeText != null) {
        Surface(
          color = Color(0xCC211B2B),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, Color(0xFFFFB4CC).copy(alpha = 0.35f)),
          shadowElevation = 4.dp,
          onClick = { showTtsDialog = true },
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .safeDrawingPadding()
              .padding(top = if (overlayVisible) 66.dp else 10.dp, end = 12.dp),
        ) {
          Text(
            text = ttsSleepBadgeText,
            color = Color(0xFFFFD8E8),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      // Bottom floating rounded control card with deferred slider commit
      AnimatedVisibility(
        visible = overlayVisible && totalPages > 0,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
      ) {
        Surface(
          color = Color(0xEB221B2E),
          shape = RoundedCornerShape(22.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          shadowElevation = 6.dp,
          modifier =
            Modifier
              .fillMaxWidth()
              .safeDrawingPadding()
              .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          val displayedPageIdx =
            (sliderDragPage?.roundToInt() ?: currentPage).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (format.isFixedLayout && totalPages > 1) {
              AnimatedVisibility(
                visible = sliderDragPage != null,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
              ) {
                PageThumbnailScrubStrip(
                  centerPage = displayedPageIdx,
                  totalPages = totalPages,
                  pdfSource = pdfSource,
                  cbzSource = cbzSource,
                  thumbCache = thumbCache,
                  onSelectPage = { target ->
                    sliderDragPage = null
                    navigateToPage(target)
                  },
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                onClick = { showJumpPageDialog = true },
              ) {
                Text(
                  text = "${displayedPageIdx + 1} / $totalPages",
                  color = Color.White,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              Slider(
                value = sliderDragPage ?: currentPage.toFloat(),
                onValueChange = { sliderDragPage = it },
                onValueChangeFinished = {
                  val target = sliderDragPage?.roundToInt()
                  sliderDragPage = null
                  if (target != null) navigateToPage(target)
                },
                valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                enabled = totalPages > 1,
                colors =
                  SliderDefaults.colors(
                    thumbColor = Color(0xFFE6C8D8),
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                  ),
                modifier = Modifier.weight(1f),
              )
              val pct = (((displayedPageIdx + 1).toFloat() / totalPages.toFloat()) * 100f).toInt().coerceIn(0, 100)
              Text(
                text = "$pct%",
                color = Color(0xFFE6C8D8),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Box(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                modifier = Modifier.blockParentHorizontalPager().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val modeLabelRes =
                  when (pageMode) {
                    ReaderPageMode.PAGED_LTR -> R.string.reader_mode_ltr
                    ReaderPageMode.PAGED_RTL -> R.string.reader_mode_rtl
                    ReaderPageMode.VERTICAL_SCROLL -> R.string.reader_mode_vertical
                  }
                Surface(
                  color = Color.White.copy(alpha = 0.14f),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                  onClick = {
                    val next =
                      when (pageMode) {
                        ReaderPageMode.PAGED_LTR -> ReaderPageMode.PAGED_RTL
                        ReaderPageMode.PAGED_RTL -> ReaderPageMode.VERTICAL_SCROLL
                        ReaderPageMode.VERTICAL_SCROLL -> ReaderPageMode.PAGED_LTR
                      }
                    if (next != ReaderPageMode.VERTICAL_SCROLL) {
                      autoScrollActive = false
                      autoScrollPaused = false
                    }
                    pageMode = next
                    handleUpdateSettings(settings.copy(pageMode = next))
                  },
                ) {
                  Text(
                    text = stringResource(modeLabelRes),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }

              IconButton(
                onClick = {
                  if (autoScrollActive) {
                    autoScrollActive = false
                    autoScrollPaused = false
                  } else {
                    if (pageMode != ReaderPageMode.VERTICAL_SCROLL) {
                      pageMode = ReaderPageMode.VERTICAL_SCROLL
                      handleUpdateSettings(settings.copy(pageMode = ReaderPageMode.VERTICAL_SCROLL))
                    }
                    autoScrollActive = true
                    autoScrollPaused = false
                    overlayVisible = false
                  }
                },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.KeyboardDoubleArrowDown,
                  contentDescription = stringResource(R.string.reader_auto_scroll_toggle),
                  tint = if (autoScrollActive) Color(0xFFFFB4CC) else Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }

              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  isFavorite = store.toggleFavorite(bookKey, item.fileName, item.contentUri)
                },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                  contentDescription = null,
                  tint = if (isFavorite) Color(0xFFFF8DB3) else Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }

              IconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  showAddBookmarkDialog = true
                },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.BookmarkAdd,
                  contentDescription = stringResource(R.string.reader_add_bookmark),
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }

              IconButton(
                onClick = { showTranslatorDialog = true },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Translate,
                  contentDescription = stringResource(R.string.reader_translate_title),
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }

              if (format.isReflowableText) {
                IconButton(
                  onClick = { showTtsDialog = true },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = if (isTtsSpeaking) Icons.Default.Stop else Icons.Default.RecordVoiceOver,
                    contentDescription = stringResource(R.string.reader_tts_sheet_title),
                    tint = if (isTtsSpeaking) Color(0xFFFFB4CC) else Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }

              if (format.isFixedLayout) {
                IconButton(
                  onClick = {
                    val next = settings.copy(fitPageWidth = !settings.fitPageWidth)
                    handleUpdateSettings(next)
                  },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.FitScreen,
                    contentDescription = stringResource(R.string.reader_fit_width_title),
                    tint = if (settings.fitPageWidth) Color(0xFFFFB4CC) else Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
                IconButton(
                  onClick = {
                    loupeEnabled = !loupeEnabled
                    if (!loupeEnabled) loupeTouchPos = null
                  },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = stringResource(R.string.reader_loupe_toggle),
                    tint = if (loupeEnabled) Color(0xFFFFB4CC) else Color.White,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }

              if (zoomScale > 1.05f) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Surface(
                    color =
                      if (settings.lockZoomAcrossPages) {
                        MaterialTheme.colorScheme.primary
                      } else {
                        Color.White.copy(alpha = 0.2f)
                      },
                    shape = CircleShape,
                    onClick = {
                      handleUpdateSettings(settings.copy(lockZoomAcrossPages = !settings.lockZoomAcrossPages))
                    },
                    modifier = Modifier.size(28.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = if (settings.lockZoomAcrossPages) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.reader_lock_zoom_title),
                        tint = if (settings.lockZoomAcrossPages) MaterialTheme.colorScheme.onPrimary else Color.White,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                  Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                      zoomScale = 1f
                      panX = 0f
                      panY = 0f
                    },
                  ) {
                    Text(
                      text = String.format(Locale.US, "%.1fx • ×", zoomScale),
                      color = MaterialTheme.colorScheme.onPrimary,
                      style = MaterialTheme.typography.labelMedium,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                }
              }

              IconButton(
                onClick = {
                  stopTts()
                  onDismiss()
                  onOpenExternal()
                },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                  contentDescription = stringResource(R.string.action_open_external_player),
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }
              }
            }
          }
        }
      }
    }
  }

  if (showTranslatorDialog) {
    val currentTextPage = if (format.isReflowableText) textBook?.pages?.getOrNull(currentPage)?.text.orEmpty() else ""
    BookTranslatorDialog(
      initialText = currentTextPage,
      pageBitmap = if (format.isFixedLayout) currentPageBitmap else null,
      initialSourceLang = remember { store.loadTranslatorSourceLang() },
      initialTargetLang = remember { store.loadTranslatorTargetLang() },
      initialOfflineMode = remember { store.loadTranslatorOfflineMode() },
      initialOcrScript = remember { store.loadOcrScript() },
      onSaveLanguages = { src, tgt -> store.saveTranslatorLanguages(src, tgt) },
      onSaveOfflineMode = { offline -> store.saveTranslatorOfflineMode(offline) },
      onSaveOcrScript = { script -> store.saveOcrScript(script) },
      onDismiss = { showTranslatorDialog = false },
    )
  }

  if (showTtsDialog && format.isReflowableText) {
    val resolvedTitle = textBook?.title?.takeIf { it.isNotBlank() } ?: item.fileName
    val sampleText =
      textBook?.pages?.getOrNull(currentPage)?.text
        ?.trim()
        ?.take(120)
        ?.ifBlank { stringResource(R.string.reader_tts_preview_sample) }
        ?: stringResource(R.string.reader_tts_preview_sample)
    BookTtsControlDialog(
      ttsState = ttsState,
      settings = settings,
      bookTitle = resolvedTitle,
      currentPage = currentPage,
      totalPages = totalPages,
      onTogglePlay = {
        val pages = textBook?.pages.orEmpty()
        if (pages.isNotEmpty()) {
          BookTtsManager.togglePlayPause(context, bookKey, resolvedTitle, pages, currentPage, settings)
        }
      },
      onPrevPage = { BookTtsManager.previousPage() },
      onNextPage = { BookTtsManager.nextPage() },
      onSettingsChange = handleUpdateSettings,
      onSelectSleepTimer = { opt -> BookTtsManager.setSleepTimer(opt) },
      onPreviewVoice = { voiceName ->
        BookTtsManager.previewVoice(context, voiceName, settings.ttsSpeed, settings.ttsPitch, sampleText)
      },
      onDismiss = { showTtsDialog = false },
    )
  }

  if (showSettingsSheet) {
    BookReaderSettingsSheet(
      settings = settings,
      effectivePageMode = pageMode,
      isReflowableText = format.isReflowableText,
      isFixedLayout = format.isFixedLayout,
      isTtsSpeaking = isTtsSpeaking,
      onSettingsChange = handleUpdateSettings,
      onPageModeChange = { next ->
        pageMode = next
        handleUpdateSettings(settings.copy(pageMode = next))
      },
      onToggleTts = { showTtsDialog = true },
      onDismiss = { showSettingsSheet = false },
    )
  }

  if (showTocSheet) {
    BookTocAndBookmarksSheet(
      toc = textBook?.toc.orEmpty(),
      bookmarks = bookmarks,
      currentPage = currentPage,
      onJumpToPage = { idx -> navigateToPage(idx) },
      onAddBookmark = {
        showTocSheet = false
        showAddBookmarkDialog = true
      },
      onDeleteBookmark = { bm ->
        store.removeBookmark(bookKey, bm.id)
        bookmarks = bookmarks.filterNot { it.id == bm.id }
      },
      onDismiss = { showTocSheet = false },
    )
  }

  if (showAddBookmarkDialog) {
    AddBookBookmarkDialog(
      pageNumber = currentPage + 1,
      onSave = { note ->
        val created =
          store.addBookmark(
            key = bookKey,
            fileName = item.fileName,
            contentUri = item.contentUri,
            pageIndex = currentPage,
            chapterTitle = currentChapterTitle,
            note = note,
          )
        bookmarks = (bookmarks + created).sortedBy { it.pageIndex }
        showAddBookmarkDialog = false
      },
      onDismiss = { showAddBookmarkDialog = false },
    )
  }

  if (showJumpPageDialog && totalPages > 0) {
    JumpToPageDialog(
      currentPage = currentPage,
      totalPages = totalPages,
      onJump = { idx ->
        navigateToPage(idx)
        showJumpPageDialog = false
      },
      onDismiss = { showJumpPageDialog = false },
    )
  }
}

@Composable
private fun FixedLayoutPageView(
  pageIndex: Int,
  loadPage: suspend (Int) -> Bitmap?,
  colorFilter: ColorFilter?,
  isManga: Boolean,
  autoHeight: Boolean,
  fitWidth: Boolean = false,
  zoomScale: Float,
  panX: Float,
  panY: Float,
  onBitmapLoaded: (Int, Bitmap?) -> Unit = { _, _ -> },
) {
  var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
  var failed by remember(pageIndex) { mutableStateOf(false) }

  LaunchedEffect(pageIndex, loadPage) {
    failed = false
    val loaded = loadPage(pageIndex)
    bitmap = loaded
    failed = loaded == null
    onBitmapLoaded(pageIndex, loaded)
  }

  val useFillWidth = autoHeight || fitWidth
  val boxModifier =
    if (autoHeight) {
      Modifier.fillMaxWidth().padding(vertical = if (isManga) 0.dp else 4.dp)
    } else if (fitWidth && zoomScale <= 1.05f) {
      Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    } else {
      Modifier.fillMaxSize()
    }

  Box(
    modifier = boxModifier,
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    when {
      bmp != null && !bmp.isRecycled -> {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "Page ${pageIndex + 1}",
          contentScale = if (useFillWidth) ContentScale.FillWidth else ContentScale.Fit,
          colorFilter = colorFilter,
          modifier =
            (if (useFillWidth) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
              .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = panX
                translationY = panY
              },
        )
      }
      failed -> {
        Text(
          text = "—",
          color = Color.Gray,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(vertical = 48.dp),
        )
      }
      else -> {
        Box(
          modifier = if (autoHeight) Modifier.fillMaxWidth().height(320.dp) else Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
      }
    }
  }
}

@Composable
private fun TextBookPageView(
  page: TextBookPage,
  pageIndex: Int,
  settings: BookReaderSettings,
  textColor: Color,
  scrollable: Boolean,
) {
  val family =
    when (settings.fontFamily) {
      ReaderFontFamily.DEFAULT -> FontFamily.Default
      ReaderFontFamily.SERIF -> FontFamily.Serif
      ReaderFontFamily.SANS -> FontFamily.SansSerif
      ReaderFontFamily.MONO -> FontFamily.Monospace
    }
  val colModifier =
    if (scrollable) {
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .safeDrawingPadding()
        .padding(horizontal = settings.horizontalMarginDp.dp, vertical = 56.dp)
    } else {
      Modifier
        .fillMaxWidth()
        .padding(horizontal = settings.horizontalMarginDp.dp, vertical = 14.dp)
    }
  Column(
    modifier = colModifier,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (page.chapterTitle.isNotBlank()) {
      Text(
        text = page.chapterTitle,
        color = textColor.copy(alpha = 0.6f),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    SelectionContainer {
      Text(
        text = page.text,
        color = textColor,
        fontSize = settings.fontSizeSp.sp,
        lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
        fontFamily = family,
        fontWeight = if (settings.boldText) FontWeight.Medium else FontWeight.Normal,
      )
    }
    if (!scrollable) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "• ${pageIndex + 1} •",
        color = textColor.copy(alpha = 0.4f),
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      )
    }
  }
}

@Composable
private fun PageThumbnailScrubStrip(
  centerPage: Int,
  totalPages: Int,
  pdfSource: PdfDocumentSource?,
  cbzSource: CbzComicSource?,
  thumbCache: LruCache<Int, Bitmap>,
  onSelectPage: (Int) -> Unit,
) {
  val windowStart = (centerPage - 3).coerceAtLeast(0)
  val windowEnd = (centerPage + 3).coerceAtMost(totalPages - 1)
  val visiblePages = remember(windowStart, windowEnd) { (windowStart..windowEnd).toList() }

  Row(
    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    visiblePages.forEach { pageIdx ->
      val isCurrent = pageIdx == centerPage
      val thumb by
        produceState<Bitmap?>(
          initialValue = thumbCache.get(pageIdx)?.takeUnless { it.isRecycled },
          key1 = pageIdx,
          key2 = pdfSource,
          key3 = cbzSource,
        ) {
          val cached = thumbCache.get(pageIdx)?.takeUnless { it.isRecycled }
          if (cached != null) {
            value = cached
            return@produceState
          }
          val rendered =
            withContext(Dispatchers.IO) {
              pdfSource?.renderPage(pageIdx, targetWidthPx = 140, autoCrop = false)
                ?: cbzSource?.decodePage(pageIdx, targetWidthPx = 140, autoCrop = false)
            }
          if (rendered != null && !rendered.isRecycled) {
            thumbCache.put(pageIdx, rendered)
            value = rendered
          }
        }
      val thumbW = if (isCurrent) 48.dp else 38.dp
      val thumbH = if (isCurrent) 68.dp else 54.dp
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.08f),
        border =
          if (isCurrent) {
            BorderStroke(2.dp, Color(0xFFFFB4CC))
          } else {
            BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f))
          },
        onClick = { onSelectPage(pageIdx) },
        modifier = Modifier.size(width = thumbW, height = thumbH),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
          val bmp = thumb
          if (bmp != null && !bmp.isRecycled) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "${pageIdx + 1}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(if (isCurrent) Color(0xCC2A1A2D) else Color(0x99000000))
                .padding(vertical = 1.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "${pageIdx + 1}",
              color = if (isCurrent) Color(0xFFFFD8E8) else Color.White.copy(alpha = 0.9f),
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

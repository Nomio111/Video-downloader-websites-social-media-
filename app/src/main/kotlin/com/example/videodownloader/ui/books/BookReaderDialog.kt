package com.example.videodownloader.ui.books

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.LruCache
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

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

private fun fixedLayoutColorFilter(theme: ReadingTheme): ColorFilter? =
  when (theme) {
    ReadingTheme.DAY -> null
    ReadingTheme.SEPIA -> ColorFilter.colorMatrix(SEPIA_MATRIX)
    ReadingTheme.TWILIGHT -> ColorFilter.colorMatrix(TWILIGHT_MATRIX)
    ReadingTheme.NIGHT -> ColorFilter.colorMatrix(NIGHT_INVERT_MATRIX)
  }

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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
  val density = LocalDensity.current
  val config = LocalConfiguration.current
  val coroutineScope = rememberCoroutineScope()
  val bookKey = remember(item) { BookShelfHelper.buildBookKey(item.id, item.contentUri, item.fileName) }
  val format = remember(item) { BookReaderFormat.detect(item.fileName, item.mimeType) }

  var settings by remember { mutableStateOf(store.loadSettings()) }
  var pageMode by remember(item.contentUri) {
    mutableStateOf(BookShelfHelper.effectiveInitialPageMode(settings, item))
  }

  val initialProgress = remember(bookKey) { store.loadProgress(bookKey) }
  var currentPage by remember(bookKey) {
    mutableIntStateOf((initialPageOverride ?: initialProgress?.lastPage ?: 0).coerceAtLeast(0))
  }
  var totalPages by remember(bookKey) { mutableIntStateOf(0) }
  var isFavorite by remember(bookKey) { mutableStateOf(initialProgress?.isFavorite ?: false) }
  var bookmarks by remember(bookKey) { mutableStateOf(initialProgress?.bookmarks.orEmpty()) }

  var isLoading by remember(bookKey) { mutableStateOf(true) }
  var loadError by remember(bookKey) { mutableStateOf<String?>(null) }

  var pdfSource by remember(bookKey) { mutableStateOf<PdfDocumentSource?>(null) }
  var cbzSource by remember(bookKey) { mutableStateOf<CbzComicSource?>(null) }
  var textBook by remember(bookKey) { mutableStateOf<ParsedTextBook?>(null) }

  val targetWidthPx =
    remember(config.screenWidthDp, density.density) {
      (config.screenWidthDp * density.density * 1.35f).roundToInt().coerceIn(720, 2200)
    }

  val bitmapCache = remember(bookKey, settings.autoCropMargins) {
    object : LruCache<Int, Bitmap>(10 * 1024) {
      override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
  }

  var overlayVisible by remember { mutableStateOf(true) }
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showTocSheet by remember { mutableStateOf(false) }
  var showAddBookmarkDialog by remember { mutableStateOf(false) }
  var showJumpPageDialog by remember { mutableStateOf(false) }

  // Pinch-zoom & pan for fixed-layout (PDF / CBZ manga)
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panX by remember { mutableFloatStateOf(0f) }
  var panY by remember { mutableFloatStateOf(0f) }

  // System Text-To-Speech (ReadEra-style Read Aloud for text books)
  var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
  var isTtsSpeaking by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    var instance: TextToSpeech? = null
    instance =
      TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
          val ruLocale = Locale.forLanguageTag("ru-RU")
          val targetLocale = Locale.getDefault()
          val res = instance?.setLanguage(targetLocale)
          if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            instance?.setLanguage(ruLocale)
          }
          ttsEngine = instance
        }
      }
    onDispose {
      runCatching {
        instance.stop()
        instance.shutdown()
      }
    }
  }

  val stopTts = {
    runCatching { ttsEngine?.stop() }
    isTtsSpeaking = false
  }

  val speakCurrentPage: () -> Unit = {
    val pageText = textBook?.pages?.getOrNull(currentPage)?.text.orEmpty()
    val tts = ttsEngine
    if (tts != null && pageText.isNotBlank()) {
      tts.setSpeechRate(settings.ttsSpeed)
      tts.speak(pageText.take(3800), TextToSpeech.QUEUE_FLUSH, null, "page_$currentPage")
      isTtsSpeaking = true
    }
  }

  // Open document source
  LaunchedEffect(bookKey, format) {
    isLoading = true
    loadError = null
    val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull()
    if (uri == null || !format.isSupported) {
      loadError = context.getString(R.string.reader_unsupported_format)
      isLoading = false
      return@LaunchedEffect
    }
    when (format) {
      BookReaderFormat.PDF -> {
        val src = withContext(Dispatchers.IO) { PdfDocumentSource.open(context, uri) }
        if (src == null || src.pageCount <= 0) {
          src?.close()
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
          src?.close()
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
    isLoading = false
  }

  DisposableEffect(pdfSource, cbzSource) {
    onDispose {
      pdfSource?.close()
      cbzSource?.close()
    }
  }

  // Persist reading position automatically on every page turn
  LaunchedEffect(currentPage, totalPages) {
    if (totalPages > 0) {
      store.savePageProgress(
        key = bookKey,
        fileName = item.fileName,
        contentUri = item.contentUri,
        pageIndex = currentPage,
        totalPages = totalPages,
      )
    }
  }

  // Orientation lock
  val activity = remember(context) { context.findActivity() }
  DisposableEffect(activity, settings.orientationMode) {
    val prevOrientation = activity?.requestedOrientation
    if (activity != null) {
      activity.requestedOrientation =
        when (settings.orientationMode) {
          ReaderOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
          ReaderOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
          ReaderOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
    onDispose {
      if (activity != null && prevOrientation != null) {
        activity.requestedOrientation = prevOrientation
      }
    }
  }

  val pagerState = rememberPagerState(initialPage = currentPage.coerceAtLeast(0)) { totalPages.coerceAtLeast(1) }
  val verticalListState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceAtLeast(0))

  // Keep pager / vertical list synced when jumping externally (slider / TOC / volume keys)
  LaunchedEffect(currentPage, totalPages, pageMode) {
    if (totalPages <= 0) return@LaunchedEffect
    val target = currentPage.coerceIn(0, totalPages - 1)
    zoomScale = 1f
    panX = 0f
    panY = 0f
    if (pageMode == ReaderPageMode.VERTICAL_SCROLL) {
      if (verticalListState.firstVisibleItemIndex != target) {
        verticalListState.scrollToItem(target)
      }
    } else if (pagerState.currentPage != target) {
      pagerState.scrollToPage(target)
    }
  }

  LaunchedEffect(pagerState, pageMode, totalPages) {
    if (pageMode != ReaderPageMode.VERTICAL_SCROLL && totalPages > 0) {
      snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { idx ->
        if (idx != currentPage) {
          currentPage = idx
          if (isTtsSpeaking) stopTts()
        }
      }
    }
  }

  LaunchedEffect(verticalListState, pageMode, totalPages) {
    if (pageMode == ReaderPageMode.VERTICAL_SCROLL && totalPages > 0) {
      snapshotFlow { verticalListState.firstVisibleItemIndex }.distinctUntilChanged().collect { idx ->
        if (idx != currentPage && idx in 0 until totalPages) {
          currentPage = idx
        }
      }
    }
  }

  val stepPage: (Int) -> Unit = { delta ->
    if (totalPages > 0) {
      val next = (currentPage + delta).coerceIn(0, totalPages - 1)
      if (next != currentPage) {
        currentPage = next
        if (isTtsSpeaking) stopTts()
      }
    }
  }

  val bgColor = themeBackgroundColor(settings.theme)
  val fgColor = themeTextColor(settings.theme)
  val colorFilter = fixedLayoutColorFilter(settings.theme)

  val loadFixedPage: suspend (Int) -> Bitmap? = { idx ->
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

  val currentChapterTitle =
    remember(textBook, currentPage) {
      textBook?.pages?.getOrNull(currentPage)?.chapterTitle.orEmpty()
    }

  val handleUpdateSettings: (BookReaderSettings) -> Unit = { next ->
    settings = next
    store.saveSettings(next)
  }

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

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(bgColor)
          .onPreviewKeyEvent { keyEvent ->
            if (!settings.volumeKeysFlip || totalPages <= 0) return@onPreviewKeyEvent false
            if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
            when (keyEvent.nativeKeyEvent.keyCode) {
              KeyEvent.KEYCODE_VOLUME_DOWN -> {
                stepPage(+1)
                true
              }
              KeyEvent.KEYCODE_VOLUME_UP -> {
                stepPage(-1)
                true
              }
              else -> false
            }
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        }
        totalPages > 0 -> {
          val pageTapModifier =
            Modifier.pointerInput(pageMode, zoomScale) {
              detectTapGestures(
                onDoubleTap = {
                  if (format.isFixedLayout) {
                    if (zoomScale > 1.1f) {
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
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val ratio = offset.x / w
                  when {
                    ratio < 0.25f -> {
                      if (pageMode == ReaderPageMode.PAGED_RTL) stepPage(+1) else stepPage(-1)
                    }
                    ratio > 0.75f -> {
                      if (pageMode == ReaderPageMode.PAGED_RTL) stepPage(-1) else stepPage(+1)
                    }
                    else -> overlayVisible = !overlayVisible
                  }
                },
              )
            }

          val pinchZoomModifier =
            if (format.isFixedLayout) {
              Modifier.pointerInput(Unit) {
                awaitEachGesture {
                  var prevZoom = zoomScale
                  while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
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
                      prevZoom = next
                      event.changes.forEach { it.consume() }
                    } else if (prevZoom > 1.02f && event.changes.any { it.pressed }) {
                      val pan = event.calculatePan()
                      val maxX = size.width * (zoomScale - 1f) * 0.5f
                      val maxY = size.height * (zoomScale - 1f) * 0.5f
                      panX = (panX + pan.x).coerceIn(-maxX, maxX)
                      panY = (panY + pan.y).coerceIn(-maxY, maxY)
                    }
                    if (event.changes.none { it.pressed }) break
                  }
                }
              }
            } else {
              Modifier
            }

          if (pageMode == ReaderPageMode.VERTICAL_SCROLL) {
            LazyColumn(
              state = verticalListState,
              modifier = Modifier.fillMaxSize().then(pinchZoomModifier).then(pageTapModifier),
              verticalArrangement = Arrangement.spacedBy(if (format == BookReaderFormat.CBZ) 0.dp else 8.dp),
            ) {
              itemsIndexed(List(totalPages) { it }) { idx, _ ->
                if (format.isFixedLayout) {
                  FixedLayoutPageView(
                    pageIndex = idx,
                    loadPage = loadFixedPage,
                    colorFilter = colorFilter,
                    isManga = format == BookReaderFormat.CBZ,
                    autoHeight = true,
                    zoomScale = zoomScale,
                    panX = panX,
                    panY = panY,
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
                userScrollEnabled = zoomScale <= 1.05f,
                modifier = Modifier.fillMaxSize().then(pinchZoomModifier).then(pageTapModifier),
              ) { pageIdx ->
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                  if (format.isFixedLayout) {
                    FixedLayoutPageView(
                      pageIndex = pageIdx,
                      loadPage = loadFixedPage,
                      colorFilter = colorFilter,
                      isManga = format == BookReaderFormat.CBZ,
                      autoHeight = false,
                      zoomScale = zoomScale,
                      panX = panX,
                      panY = panY,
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

      // Slim persistent page indicator at bottom when overlay is hidden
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

      // Top overlay bar
      AnimatedVisibility(
        visible = overlayVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.78f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = {
              stopTts()
              onDismiss()
            }) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_close),
                tint = Color.White,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = textBook?.title?.takeIf { it.isNotBlank() } ?: item.fileName.substringBeforeLast('.'),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val sub =
                if (currentChapterTitle.isNotBlank()) {
                  "$currentChapterTitle • ${format.badge}"
                } else {
                  format.badge
                }
              Text(
                text = sub,
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = {
              isFavorite = store.toggleFavorite(bookKey, item.fileName, item.contentUri)
            }) {
              Icon(
                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) Color(0xFFFF85A2) else Color.White,
              )
            }
            IconButton(onClick = {
              val nextTheme =
                if (settings.theme == ReadingTheme.NIGHT) ReadingTheme.DAY else ReadingTheme.NIGHT
              handleUpdateSettings(settings.copy(theme = nextTheme))
            }) {
              Icon(
                imageVector = if (settings.theme == ReadingTheme.NIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = stringResource(R.string.reader_theme_label),
                tint = Color.White,
              )
            }
            IconButton(onClick = { showAddBookmarkDialog = true }) {
              Icon(
                imageVector = Icons.Default.BookmarkAdd,
                contentDescription = stringResource(R.string.reader_add_bookmark),
                tint = Color.White,
              )
            }
            IconButton(onClick = { showTocSheet = true }) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = stringResource(R.string.reader_tab_toc_short),
                tint = Color.White,
              )
            }
            IconButton(onClick = { showSettingsSheet = true }) {
              Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = stringResource(R.string.reader_settings_title),
                tint = Color.White,
              )
            }
          }
        }
      }

      // Bottom overlay bar with page slider & quick manga mode toggle
      AnimatedVisibility(
        visible = overlayVisible && totalPages > 0,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.78f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "${currentPage + 1} / $totalPages",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier =
                  Modifier
                    .clickable { showJumpPageDialog = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
              )
              Slider(
                value = currentPage.toFloat(),
                onValueChange = { val target = it.roundToInt().coerceIn(0, (totalPages - 1).coerceAtLeast(0)); currentPage = target },
                valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                enabled = totalPages > 1,
                colors =
                  SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                  ),
                modifier = Modifier.weight(1f),
              )
              val pct = (((currentPage + 1).toFloat() / totalPages.toFloat()) * 100f).toInt().coerceIn(0, 100)
              Text(
                text = "$pct%",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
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
                shape = RoundedCornerShape(12.dp),
                onClick = {
                  val next =
                    when (pageMode) {
                      ReaderPageMode.PAGED_LTR -> ReaderPageMode.PAGED_RTL
                      ReaderPageMode.PAGED_RTL -> ReaderPageMode.VERTICAL_SCROLL
                      ReaderPageMode.VERTICAL_SCROLL -> ReaderPageMode.PAGED_LTR
                    }
                  pageMode = next
                  handleUpdateSettings(settings.copy(pageMode = next))
                },
              ) {
                Text(
                  text = stringResource(modeLabelRes),
                  color = Color.White,
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }

              if (format.isReflowableText) {
                IconButton(
                  onClick = { if (isTtsSpeaking) stopTts() else speakCurrentPage() },
                  modifier = Modifier.size(34.dp),
                ) {
                  Icon(
                    imageVector = if (isTtsSpeaking) Icons.Default.Stop else Icons.Default.RecordVoiceOver,
                    contentDescription = stringResource(R.string.reader_tts_start),
                    tint = if (isTtsSpeaking) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              if (zoomScale > 1.05f) {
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
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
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
      onToggleTts = { if (isTtsSpeaking) stopTts() else speakCurrentPage() },
      onDismiss = { showSettingsSheet = false },
    )
  }

  if (showTocSheet) {
    BookTocAndBookmarksSheet(
      toc = textBook?.toc.orEmpty(),
      bookmarks = bookmarks,
      currentPage = currentPage,
      onJumpToPage = { idx -> currentPage = idx.coerceIn(0, (totalPages - 1).coerceAtLeast(0)) },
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
        currentPage = idx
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
  zoomScale: Float,
  panX: Float,
  panY: Float,
) {
  var bitmap by remember(pageIndex, loadPage) { mutableStateOf<Bitmap?>(null) }
  var failed by remember(pageIndex, loadPage) { mutableStateOf(false) }

  LaunchedEffect(pageIndex, loadPage) {
    val loaded = loadPage(pageIndex)
    bitmap = loaded
    failed = loaded == null
  }

  val boxModifier =
    if (autoHeight) {
      Modifier.fillMaxWidth().padding(vertical = if (isManga) 0.dp else 4.dp)
    } else {
      Modifier.fillMaxSize()
    }

  Box(
    modifier = boxModifier,
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    when {
      bmp != null -> {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "Page ${pageIndex + 1}",
          contentScale = if (autoHeight) ContentScale.FillWidth else ContentScale.Fit,
          colorFilter = colorFilter,
          modifier =
            (if (autoHeight) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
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
    Modifier
      .fillMaxWidth()
      .then(if (scrollable) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier)
      .padding(
        horizontal = settings.horizontalMarginDp.dp,
        vertical = if (scrollable) 56.dp else 18.dp,
      )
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
    Text(
      text = page.text,
      color = textColor,
      fontSize = settings.fontSizeSp.sp,
      lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
      fontFamily = family,
      fontWeight = if (settings.boldText) FontWeight.Medium else FontWeight.Normal,
    )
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

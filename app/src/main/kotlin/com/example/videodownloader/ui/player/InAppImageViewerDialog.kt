package com.example.videodownloader.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pure Kotlin helpers for the built-in GIF and image viewer. */
object InAppImageViewerHelper {
  const val MIN_ZOOM = 1f
  const val MAX_ZOOM = 4f
  const val DOUBLE_TAP_ZOOM = 2.5f

  private val supportedExtensions = setOf("gif", "png", "jpg", "jpeg", "webp", "bmp", "heic", "heif")

  fun supportsInAppImageView(mimeType: String, fileName: String = ""): Boolean {
    val cleanMime = mimeType.trim().lowercase(Locale.US)
    if (cleanMime.startsWith("image/")) return true
    val ext = ExternalMediaHelper.extractExtension(fileName)
    return ext != null && ext in supportedExtensions
  }

  fun isAnimatedImage(mimeType: String, fileName: String = ""): Boolean {
    val cleanMime = mimeType.trim().lowercase(Locale.US)
    if (cleanMime == "image/gif") return true
    return ExternalMediaHelper.extractExtension(fileName) == "gif"
  }

  fun clampZoom(scale: Float): Float =
    if (scale.isNaN() || scale.isInfinite()) MIN_ZOOM else scale.coerceIn(MIN_ZOOM, MAX_ZOOM)

  fun toggleDoubleTapZoom(currentScale: Float): Float =
    if (currentScale > 1.15f) MIN_ZOOM else DOUBLE_TAP_ZOOM

  fun previousIndex(currentIndex: Int, size: Int): Int? =
    if (size > 1 && currentIndex > 0) currentIndex - 1 else null

  fun nextIndex(currentIndex: Int, size: Int): Int? =
    if (size > 1 && currentIndex in 0 until size - 1) currentIndex + 1 else null
}

private sealed interface LoadedImageContent {
  data object Loading : LoadedImageContent
  data class DrawableContent(val drawable: Drawable, val isAnimated: Boolean) : LoadedImageContent
  @Suppress("DEPRECATION")
  data class LegacyGifMovie(val movie: Movie) : LoadedImageContent
  data object Error : LoadedImageContent
}

/** Full-screen built-in viewer for animated GIFs and static images with pinch-zoom and gallery navigation. */
@Composable
fun InAppImageViewerDialog(
  item: DownloadedItem,
  gallery: List<DownloadedItem> = listOf(item),
  onSelectItem: (DownloadedItem) -> Unit = {},
  onOpenDeviceImage: (() -> Unit)? = null,
  onOpenExternal: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val currentIndex = remember(item.id, gallery) { gallery.indexOfFirst { it.id == item.id }.coerceAtLeast(0) }
  val prevIdx = InAppImageViewerHelper.previousIndex(currentIndex, gallery.size)
  val nextIdx = InAppImageViewerHelper.nextIndex(currentIndex, gallery.size)

  var content by remember(item.contentUri) { mutableStateOf<LoadedImageContent>(LoadedImageContent.Loading) }
  var controlsVisible by remember { mutableStateOf(true) }
  var isAnimationPlaying by remember(item.contentUri) { mutableStateOf(true) }
  var scale by remember(item.contentUri) { mutableFloatStateOf(InAppImageViewerHelper.MIN_ZOOM) }
  var offset by remember(item.contentUri) { mutableStateOf(Offset.Zero) }

  LaunchedEffect(item.contentUri) {
    content = LoadedImageContent.Loading
    scale = InAppImageViewerHelper.MIN_ZOOM
    offset = Offset.Zero
    isAnimationPlaying = true
    content = loadImageContent(context, item.contentUri, item.mimeType, item.fileName)
  }

  DisposableEffect(content) {
    val loaded = content
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && loaded is LoadedImageContent.DrawableContent) {
      val anim = loaded.drawable as? AnimatedImageDrawable
      if (isAnimationPlaying) anim?.start() else anim?.stop()
    }
    onDispose {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && loaded is LoadedImageContent.DrawableContent) {
        (loaded.drawable as? AnimatedImageDrawable)?.stop()
      }
    }
  }

  val isAnimated =
    when (val c = content) {
      is LoadedImageContent.DrawableContent -> c.isAnimated
      is LoadedImageContent.LegacyGifMovie -> true
      else -> false
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnClickOutside = false,
      ),
  ) {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    val activity = remember(context) { context.findViewerActivity() }
    val window = dialogWindow ?: (LocalContext.current as? Activity)?.window ?: activity?.window

    DisposableEffect(window) {
      val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
      controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller?.hide(WindowInsetsCompat.Type.systemBars())
      onDispose {
        controller?.show(WindowInsetsCompat.Type.systemBars())
      }
    }

    BackHandler(onBack = onDismiss)

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .pointerInput(item.contentUri) {
            detectTapGestures(
              onTap = { controlsVisible = !controlsVisible },
              onDoubleTap = {
                val nextScale = InAppImageViewerHelper.toggleDoubleTapZoom(scale)
                scale = nextScale
                if (nextScale <= 1.05f) offset = Offset.Zero
              },
            )
          }
          .pointerInput(item.contentUri) {
            detectTransformGestures { _, pan, zoom, _ ->
              val nextScale = InAppImageViewerHelper.clampZoom(scale * zoom)
              scale = nextScale
              offset =
                if (nextScale <= 1.05f) {
                  Offset.Zero
                } else {
                  val maxX = (size.width * (nextScale - 1f)) / 2f
                  val maxY = (size.height * (nextScale - 1f)) / 2f
                  Offset(
                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                  )
                }
            }
          },
    ) {
      when (val loaded = content) {
        LoadedImageContent.Loading -> {
          CircularProgressIndicator(
            color = Color.White,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        LoadedImageContent.Error -> {
          Column(
            modifier =
              Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.viewer_image_error),
              color = Color.White,
              style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = {
              onDismiss()
              onOpenExternal()
            }) {
              Text(stringResource(R.string.action_open_external_player))
            }
          }
        }
        is LoadedImageContent.DrawableContent -> {
          AndroidView(
            factory = { ctx ->
              ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams =
                  ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  )
              }
            },
            update = { view ->
              if (view.drawable !== loaded.drawable) {
                view.setImageDrawable(loaded.drawable)
              }
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val anim = loaded.drawable as? AnimatedImageDrawable
                if (anim != null) {
                  if (isAnimationPlaying && !anim.isRunning) anim.start()
                  if (!isAnimationPlaying && anim.isRunning) anim.stop()
                }
              }
            },
            modifier =
              Modifier
                .fillMaxSize()
                .graphicsLayer(
                  scaleX = scale,
                  scaleY = scale,
                  translationX = offset.x,
                  translationY = offset.y,
                ),
          )
        }
        is LoadedImageContent.LegacyGifMovie -> {
          AndroidView(
            factory = { ctx ->
              LegacyGifMovieView(ctx).apply {
                layoutParams =
                  ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  )
              }
            },
            update = { view ->
              view.setMovie(loaded.movie)
              view.setPlaying(isAnimationPlaying)
            },
            modifier =
              Modifier
                .fillMaxSize()
                .graphicsLayer(
                  scaleX = scale,
                  scaleY = scale,
                  translationX = offset.x,
                  translationY = offset.y,
                ),
          )
        }
      }

      AnimatedVisibility(
        visible = controlsVisible && content !is LoadedImageContent.Error,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Black.copy(alpha = 0.68f),
                      Color.Transparent,
                      Color.Transparent,
                      Color.Black.copy(alpha = 0.72f),
                    ),
                ),
              )
              .safeDrawingPadding(),
        ) {
          // Top bar
          Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(38.dp)) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close), tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
              Text(
                text = item.fileName,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val meta =
                listOfNotNull(
                  if (gallery.size > 1) "${currentIndex + 1} / ${gallery.size}" else null,
                  if (item.sizeBytes > 0L) formatFileSize(item.sizeBytes) else null,
                  if (scale > 1.05f) String.format(Locale.US, "%.1fx", scale) else null,
                ).joinToString(" • ")
              if (meta.isNotEmpty()) {
                Text(
                  text = meta,
                  color = Color.White.copy(alpha = 0.72f),
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
            if (scale > 1.05f) {
              IconButton(
                onClick = {
                  scale = InAppImageViewerHelper.MIN_ZOOM
                  offset = Offset.Zero
                },
                modifier = Modifier.size(36.dp),
              ) {
                Icon(Icons.Default.ZoomOutMap, contentDescription = stringResource(R.string.viewer_reset_zoom), tint = Color.White)
              }
            }
            if (onOpenDeviceImage != null) {
              IconButton(onClick = onOpenDeviceImage, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.FolderOpen, contentDescription = stringResource(R.string.player_open_device_file), tint = Color.White)
              }
            }
            IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White)
            }
            IconButton(
              onClick = {
                onDismiss()
                onOpenExternal()
              },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.action_open_external_player),
                tint = Color.White,
              )
            }
          }

          // Bottom controls for GIF playback and gallery navigation
          if (gallery.size > 1 || isAnimated) {
            Row(
              modifier =
                Modifier
                  .align(Alignment.BottomCenter)
                  .padding(bottom = 18.dp),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (gallery.size > 1) {
                Surface(
                  color = Color.Black.copy(alpha = 0.5f),
                  shape = CircleShape,
                ) {
                  IconButton(
                    onClick = { prevIdx?.let { onSelectItem(gallery[it]) } },
                    enabled = prevIdx != null,
                  ) {
                    Icon(
                      Icons.Default.SkipPrevious,
                      contentDescription = stringResource(R.string.player_previous),
                      tint = if (prevIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                    )
                  }
                }
              }
              if (isAnimated) {
                Surface(
                  color = Color.White.copy(alpha = 0.22f),
                  shape = CircleShape,
                  modifier = Modifier.size(52.dp),
                ) {
                  IconButton(
                    onClick = { isAnimationPlaying = !isAnimationPlaying },
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Icon(
                      imageVector = if (isAnimationPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                      contentDescription = if (isAnimationPlaying) "Pause" else "Play",
                      tint = Color.White,
                      modifier = Modifier.size(30.dp),
                    )
                  }
                }
              }
              if (gallery.size > 1) {
                Surface(
                  color = Color.Black.copy(alpha = 0.5f),
                  shape = CircleShape,
                ) {
                  IconButton(
                    onClick = { nextIdx?.let { onSelectItem(gallery[it]) } },
                    enabled = nextIdx != null,
                  ) {
                    Icon(
                      Icons.Default.SkipNext,
                      contentDescription = stringResource(R.string.player_next),
                      tint = if (nextIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

private suspend fun loadImageContent(
  context: Context,
  contentUri: String,
  mimeType: String,
  fileName: String,
): LoadedImageContent =
  withContext(Dispatchers.IO) {
    runCatching {
      val uri = Uri.parse(contentUri)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val drawable =
          ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            val maxDim = 2048
            val w = info.size.width
            val h = info.size.height
            if (w > maxDim || h > maxDim) {
              val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
              decoder.setTargetSize((w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1))
            }
          }
        LoadedImageContent.DrawableContent(
          drawable = drawable,
          isAnimated = drawable is AnimatedImageDrawable,
        )
      } else {
        val maxDim = 2048
        if (InAppImageViewerHelper.isAnimatedImage(mimeType, fileName)) {
          val sizeBytes =
            runCatching {
              context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
          if (sizeBytes in 0L..(16L * 1024L * 1024L)) {
            @Suppress("DEPRECATION")
            run {
              val movie = context.contentResolver.openInputStream(uri)?.use { Movie.decodeStream(it) }
              if (movie != null && movie.width() > 0 && movie.height() > 0 && movie.width() <= maxDim && movie.height() <= maxDim) {
                return@runCatching LoadedImageContent.LegacyGifMovie(movie)
              }
            }
          }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching LoadedImageContent.Error
        var sampleSize = 1
        while ((rawW / sampleSize) > maxDim || (rawH / sampleSize) > maxDim) {
          sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap =
          context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching LoadedImageContent.Error
        val exifOrientation =
          runCatching {
            context.contentResolver.openInputStream(uri)?.use {
              ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
          }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix =
          Matrix().apply {
            when (exifOrientation) {
              ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
              ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
              ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
              ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
              ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
              ExifInterface.ORIENTATION_TRANSPOSE -> {
                postRotate(90f)
                postScale(-1f, 1f)
              }
              ExifInterface.ORIENTATION_TRANSVERSE -> {
                postRotate(270f)
                postScale(-1f, 1f)
              }
            }
          }
        val bitmap =
          if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            if (rotated !== rawBitmap) rawBitmap.recycle()
            rotated
          } else {
            rawBitmap
          }
        LoadedImageContent.DrawableContent(
          drawable = BitmapDrawable(context.resources, bitmap),
          isAnimated = false,
        )
      }
    }.getOrDefault(LoadedImageContent.Error)
  }

@Suppress("DEPRECATION")
private class LegacyGifMovieView(context: Context) : View(context) {
  private var movie: Movie? = null
  private var playing: Boolean = true
  private var movieStartMs: Long = 0L
  private var pausedElapsedMs: Int = 0

  init {
    setLayerType(LAYER_TYPE_SOFTWARE, null)
  }

  fun setMovie(newMovie: Movie) {
    if (movie !== newMovie) {
      movie = newMovie
      movieStartMs = 0L
      pausedElapsedMs = 0
      invalidate()
    }
  }

  fun setPlaying(shouldPlay: Boolean) {
    if (playing != shouldPlay) {
      playing = shouldPlay
      if (shouldPlay) {
        movieStartMs = SystemClock.uptimeMillis() - pausedElapsedMs
        postInvalidateOnAnimation()
      }
    }
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val m = movie ?: return
    val mw = m.width().coerceAtLeast(1)
    val mh = m.height().coerceAtLeast(1)
    val duration = m.duration().let { if (it <= 0) 1000 else it }
    val now = SystemClock.uptimeMillis()
    if (movieStartMs == 0L) movieStartMs = now
    val relTime =
      if (playing) {
        ((now - movieStartMs) % duration).toInt().also { pausedElapsedMs = it }
      } else {
        pausedElapsedMs
      }
    m.setTime(relTime)
    val scale = minOf(width.toFloat() / mw.toFloat(), height.toFloat() / mh.toFloat())
    val dx = (width - mw * scale) / 2f
    val dy = (height - mh * scale) / 2f
    canvas.save()
    canvas.translate(dx, dy)
    canvas.scale(scale, scale)
    m.draw(canvas, 0f, 0f)
    canvas.restore()
    if (playing) {
      postInvalidateOnAnimation()
    }
  }
}

private tailrec fun Context.findViewerActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findViewerActivity()
    else -> null
  }

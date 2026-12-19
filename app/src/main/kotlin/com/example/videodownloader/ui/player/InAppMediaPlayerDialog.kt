package com.example.videodownloader.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import kotlinx.coroutines.delay

/** Pure formatting & playback option helpers for the built-in Media3 player. */
object PlayerFormatHelper {
  val SPEED_OPTIONS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

  fun supportsInAppPlayback(mimeType: String): Boolean {
    val normalized = mimeType.lowercase()
    return normalized.startsWith("video/") || normalized.startsWith("audio/")
  }

  fun nextPlaybackSpeed(current: Float): Float {
    val idx = SPEED_OPTIONS.indexOfFirst { kotlin.math.abs(it - current) < 0.01f }
    return if (idx < 0 || idx == SPEED_OPTIONS.lastIndex) {
      SPEED_OPTIONS.first()
    } else {
      SPEED_OPTIONS[idx + 1]
    }
  }

  fun formatSpeedLabel(speed: Float): String =
    when {
      kotlin.math.abs(speed - 1.0f) < 0.01f -> "1x"
      kotlin.math.abs(speed - 2.0f) < 0.01f -> "2x"
      else -> "${speed}x"
    }

  fun formatPlayerTimeMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun previousIndex(currentIndex: Int, size: Int): Int? =
    if (size > 1 && currentIndex > 0) currentIndex - 1 else null

  fun nextIndex(currentIndex: Int, size: Int): Int? =
    if (size > 1 && currentIndex in 0 until size - 1) currentIndex + 1 else null
}

/** Full-screen built-in video/audio player powered by Media3 ExoPlayer. */
@OptIn(UnstableApi::class)
@Composable
fun InAppMediaPlayerDialog(
  item: DownloadedItem,
  playlist: List<DownloadedItem> = listOf(item),
  onSelectItem: (DownloadedItem) -> Unit = {},
  onOpenExternal: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val isAudioOnly = item.mimeType.startsWith("audio/", ignoreCase = true)
  val currentIndex = remember(item.id, playlist) { playlist.indexOfFirst { it.id == item.id }.coerceAtLeast(0) }
  val prevIdx = PlayerFormatHelper.previousIndex(currentIndex, playlist.size)
  val nextIdx = PlayerFormatHelper.nextIndex(currentIndex, playlist.size)
  val latestNextItem by rememberUpdatedState(nextIdx?.let { playlist[it] })
  val latestOnSelectItem by rememberUpdatedState(onSelectItem)

  val exoPlayer =
    remember {
      ExoPlayer.Builder(context).build()
    }

  var isPlaying by remember { mutableStateOf(true) }
  var isBuffering by remember { mutableStateOf(true) }
  var hasError by remember { mutableStateOf(false) }
  var currentPositionMs by remember { mutableLongStateOf(0L) }
  var durationMs by remember { mutableLongStateOf(0L) }
  var isSeeking by remember { mutableStateOf(false) }
  var seekSliderValue by remember { mutableFloatStateOf(0f) }
  var controlsVisible by remember { mutableStateOf(true) }
  var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
  var isMuted by remember { mutableStateOf(false) }
  var isLooping by remember { mutableStateOf(false) }
  var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
  var seekHintText by remember { mutableStateOf<String?>(null) }

  val activity = remember(context) { context.findActivity() }
  val initialOrientation = remember(activity) { activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }

  LaunchedEffect(exoPlayer, item.contentUri) {
    hasError = false
    isBuffering = true
    currentPositionMs = 0L
    durationMs = 0L
    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(item.contentUri)))
    exoPlayer.setPlaybackSpeed(playbackSpeed)
    exoPlayer.volume = if (isMuted) 0f else 1f
    exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    exoPlayer.prepare()
    exoPlayer.playWhenReady = true
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          isBuffering = playbackState == Player.STATE_BUFFERING
          if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
          }
          if (playbackState == Player.STATE_ENDED && exoPlayer.repeatMode == Player.REPEAT_MODE_OFF) {
            latestNextItem?.let { next -> latestOnSelectItem(next) }
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          hasError = true
          isBuffering = false
          controlsVisible = true
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
      activity?.requestedOrientation = initialOrientation
    }
  }

  DisposableEffect(lifecycleOwner, exoPlayer) {
    val observer =
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
          exoPlayer.pause()
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Poll playback position smoothly while playing.
  LaunchedEffect(exoPlayer, isPlaying, isSeeking) {
    while (true) {
      if (!isSeeking) {
        currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        if (dur > 0L) durationMs = dur
      }
      delay(if (isPlaying) 250L else 600L)
    }
  }

  // Auto-hide controls after 3.5 seconds of video playback.
  LaunchedEffect(controlsVisible, isPlaying, isAudioOnly, hasError, isSeeking) {
    if (controlsVisible && isPlaying && !isAudioOnly && !hasError && !isSeeking) {
      delay(3_500L)
      controlsVisible = false
    }
  }

  // Clear double-tap seek indicator shortly after displaying.
  LaunchedEffect(seekHintText) {
    if (seekHintText != null) {
      delay(700L)
      seekHintText = null
    }
  }

  val rewindLabel = stringResource(R.string.player_rewind_10)
  val forwardLabel = stringResource(R.string.player_forward_10)

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    val window = (LocalContext.current as? Activity)?.window ?: activity?.window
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
          .pointerInput(isAudioOnly) {
            detectTapGestures(
              onTap = { controlsVisible = !controlsVisible },
              onDoubleTap = { offset ->
                val isLeft = offset.x < size.width / 2f
                val delta = if (isLeft) -10_000L else 10_000L
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target = (exoPlayer.currentPosition + delta).coerceIn(0L, if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                exoPlayer.seekTo(target)
                currentPositionMs = target
                seekHintText = if (isLeft) rewindLabel else forwardLabel
              },
            )
          },
    ) {
      if (isAudioOnly) {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            shape = CircleShape,
            modifier = Modifier.size(96.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(48.dp),
              )
            }
          }
          Text(
            text = item.fileName,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      } else {
        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              player = exoPlayer
              useController = false
              this.resizeMode = resizeMode
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
          },
          update = { view ->
            if (view.player !== exoPlayer) view.player = exoPlayer
            if (view.resizeMode != resizeMode) view.resizeMode = resizeMode
          },
          modifier = Modifier.fillMaxSize(),
        )
      }

      if (hasError) {
        Column(
          modifier =
            Modifier
              .align(Alignment.Center)
              .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
              .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.player_error_open_external),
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

      seekHintText?.let { hint ->
        Surface(
          color = Color.Black.copy(alpha = 0.65f),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.align(Alignment.Center),
        ) {
          Text(
            text = hint,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
          )
        }
      }

      AnimatedVisibility(
        visible = controlsVisible && !hasError,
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
                      Color.Black.copy(alpha = 0.78f),
                    ),
                ),
              )
              .safeDrawingPadding(),
        ) {
          // Top bar
          Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onDismiss) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close), tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.fileName,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (playlist.size > 1) {
                Text(
                  text = "${currentIndex + 1} / ${playlist.size}",
                  color = Color.White.copy(alpha = 0.72f),
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
            if (!isAudioOnly && activity != null) {
              IconButton(
                onClick = {
                  val isLandscape = activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                  activity.requestedOrientation =
                    if (isLandscape) {
                      ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                      ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                },
              ) {
                Icon(Icons.Default.ScreenRotation, contentDescription = stringResource(R.string.player_rotate), tint = Color.White)
              }
            }
            IconButton(onClick = onShare) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White)
            }
            IconButton(
              onClick = {
                onDismiss()
                onOpenExternal()
              },
            ) {
              Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.action_open_external_player),
                tint = Color.White,
              )
            }
          }

          // Center playback controls
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (playlist.size > 1) {
              IconButton(
                onClick = { prevIdx?.let { onSelectItem(playlist[it]) } },
                enabled = prevIdx != null,
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  Icons.Default.SkipPrevious,
                  contentDescription = stringResource(R.string.player_previous),
                  tint = if (prevIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(32.dp),
                )
              }
            }
            IconButton(
              onClick = {
                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                exoPlayer.seekTo(target)
                currentPositionMs = target
              },
              modifier = Modifier.size(44.dp),
            ) {
              Icon(Icons.Default.Replay10, contentDescription = rewindLabel, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            if (isBuffering) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
            } else {
              Surface(
                color = Color.White.copy(alpha = 0.22f),
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
              ) {
                IconButton(
                  onClick = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                  },
                  modifier = Modifier.fillMaxSize(),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                  )
                }
              }
            }
            IconButton(
              onClick = {
                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(if (maxDur > 0L) maxDur else Long.MAX_VALUE)
                exoPlayer.seekTo(target)
                currentPositionMs = target
              },
              modifier = Modifier.size(44.dp),
            ) {
              Icon(Icons.Default.Forward10, contentDescription = forwardLabel, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            if (playlist.size > 1) {
              IconButton(
                onClick = { nextIdx?.let { onSelectItem(playlist[it]) } },
                enabled = nextIdx != null,
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  Icons.Default.SkipNext,
                  contentDescription = stringResource(R.string.player_next),
                  tint = if (nextIdx != null) Color.White else Color.White.copy(alpha = 0.3f),
                  modifier = Modifier.size(32.dp),
                )
              }
            }
          }

          // Bottom seekbar & quick controls
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            val sliderPosition = if (isSeeking) seekSliderValue else currentPositionMs.toFloat()
            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
            Slider(
              value = sliderPosition.coerceIn(0f, sliderMax),
              valueRange = 0f..sliderMax,
              onValueChange = { next ->
                isSeeking = true
                seekSliderValue = next
              },
              onValueChangeFinished = {
                val target = seekSliderValue.toLong()
                exoPlayer.seekTo(target)
                currentPositionMs = target
                isSeeking = false
              },
              colors =
                SliderDefaults.colors(
                  thumbColor = Color.White,
                  activeTrackColor = MaterialTheme.colorScheme.primary,
                  inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                ),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "${PlayerFormatHelper.formatPlayerTimeMs(if (isSeeking) seekSliderValue.toLong() else currentPositionMs)} / ${PlayerFormatHelper.formatPlayerTimeMs(durationMs)}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Surface(
                  color = Color.White.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(14.dp),
                  onClick = {
                    val nextSpeed = PlayerFormatHelper.nextPlaybackSpeed(playbackSpeed)
                    playbackSpeed = nextSpeed
                    exoPlayer.setPlaybackSpeed(nextSpeed)
                  },
                ) {
                  Text(
                    text = PlayerFormatHelper.formatSpeedLabel(playbackSpeed),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                IconButton(
                  onClick = {
                    isLooping = !isLooping
                    exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(
                    imageVector = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = stringResource(R.string.player_loop),
                    tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White,
                  )
                }
                IconButton(
                  onClick = {
                    isMuted = !isMuted
                    exoPlayer.volume = if (isMuted) 0f else 1f
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = stringResource(R.string.player_mute),
                    tint = Color.White,
                  )
                }
                if (!isAudioOnly) {
                  IconButton(
                    onClick = {
                      resizeMode =
                        when (resizeMode) {
                          AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                          AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                          else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    modifier = Modifier.size(36.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.AspectRatio,
                      contentDescription = stringResource(R.string.player_resize),
                      tint = Color.White,
                    )
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
          }
        }
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

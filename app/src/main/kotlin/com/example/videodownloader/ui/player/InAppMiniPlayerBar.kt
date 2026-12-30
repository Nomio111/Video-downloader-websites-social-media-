package com.example.videodownloader.ui.player

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.videodownloader.R

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/** Guarantees at most one mini-player bar (topmost visible overlay) binds to the shared ExoPlayer. */
private object MiniPlayerSurfaceArbiter {
  private val seq = AtomicLong(1L)
  private val _stack = MutableStateFlow<List<Long>>(emptyList())
  val stack = _stack.asStateFlow()

  fun nextToken(): Long = seq.getAndIncrement()

  fun register(token: Long) {
    _stack.update { list -> if (token in list) list else list + token }
  }

  fun unregister(token: Long) {
    _stack.update { list -> list.filterNot { it == token } }
  }
}

/**
 * Compact persistent mini-player bar rendered above bottom navigation bars
 * (Downloader / Music / Movies / Books / Browser and inside the Player Library Hub).
 */
@OptIn(UnstableApi::class)
@Composable
internal fun InAppMiniPlayerBar(
  state: PlayerEngineState,
  artworkBitmap: Bitmap?,
  onExpand: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  secondaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  accentColor: Color = MaterialTheme.colorScheme.primary,
) {
  val item = state.currentItem
  val castState by TvCastSessionManager.state.collectAsState()
  val activeExoPlayer by UnifiedPlayerEngine.exoPlayerFlow.collectAsState()
  val lifecycleOwner = LocalLifecycleOwner.current
  var isScreenStarted by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  DisposableEffect(lifecycleOwner) {
    val obs =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_START -> isScreenStarted = true
          Lifecycle.Event.ON_STOP -> isScreenStarted = false
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }
  val showCastRemote = castState.isActive
  val localMiniVisible =
    !showCastRemote &&
      PlayerLifecyclePolicy.shouldShowMiniPlayer(
        hasCurrentItem = item != null,
        hasError = state.hasError,
        isMinimizedToMiniPlayer = state.isMinimizedToMiniPlayer,
      )
  val surfaceToken = remember { MiniPlayerSurfaceArbiter.nextToken() }
  val wantsLiveVideo = localMiniVisible && !state.isAudioOnly && isScreenStarted && activeExoPlayer != null
  DisposableEffect(wantsLiveVideo, surfaceToken) {
    if (wantsLiveVideo) MiniPlayerSurfaceArbiter.register(surfaceToken)
    onDispose { MiniPlayerSurfaceArbiter.unregister(surfaceToken) }
  }
  val ownerStack by MiniPlayerSurfaceArbiter.stack.collectAsState()
  val isTopMiniOwner = ownerStack.lastOrNull() == surfaceToken
  val showLiveVideo = wantsLiveVideo && isTopMiniOwner
  DisposableEffect(showLiveVideo, surfaceToken) {
    if (showLiveVideo) {
      UnifiedPlayerEngine.setMiniPlayerVideoSurfaceAttached(surfaceToken, true)
    }
    onDispose {
      if (showLiveVideo) {
        UnifiedPlayerEngine.setMiniPlayerVideoSurfaceAttached(surfaceToken, false)
      }
    }
  }
  val visible =
    showCastRemote ||
      PlayerLifecyclePolicy.shouldShowMiniPlayer(
        hasCurrentItem = item != null,
        hasError = state.hasError,
        isMinimizedToMiniPlayer = state.isMinimizedToMiniPlayer,
      )

  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
    modifier = modifier.fillMaxWidth(),
  ) {
    if (showCastRemote) {
      val castDevice = castState.activeDevice ?: return@AnimatedVisibility
      val castProgress =
        if (castState.durationMs > 0L) {
          (castState.positionMs.toFloat() / castState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
          0f
        }
      val miniBarShape = RoundedCornerShape(18.dp)
      Surface(
        color = containerColor,
        shape = miniBarShape,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth().clip(miniBarShape)) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(contentColor.copy(alpha = 0.12f)),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxWidth(castProgress)
                  .height(2.5.dp)
                  .background(accentColor),
            )
          }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clickable(enabled = item != null, onClick = onExpand)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(accentColor.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Default.CastConnected,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp),
              )
            }
            Column(
              modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = castState.title.ifBlank { castDevice.friendlyName },
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = stringResource(R.string.player_tv_cast_notif_sub, castDevice.friendlyName),
                color = secondaryColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { TvCastSessionManager.seekBy(-TvCastSessionManager.SEEK_STEP_MS) },
              modifier = Modifier.size(36.dp),
            ) {
              Text(
                text = "-15",
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
            IconButton(
              onClick = { TvCastSessionManager.togglePlayPause() },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = if (castState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (castState.isPlaying) "Pause" else "Play",
                tint = accentColor,
                modifier = Modifier.size(24.dp),
              )
            }
            IconButton(
              onClick = { TvCastSessionManager.seekBy(TvCastSessionManager.SEEK_STEP_MS) },
              modifier = Modifier.size(36.dp),
            ) {
              Text(
                text = "+15",
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
            IconButton(
              onClick = { TvCastSessionManager.stopCasting() },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.player_tv_cast_stop),
                tint = secondaryColor,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
      return@AnimatedVisibility
    }
    val activeItem = item ?: return@AnimatedVisibility
    val context = LocalContext.current
    val isStream = StreamPlaybackHelper.isStreamItemId(activeItem.id)
    var videoThumb by remember(activeItem.contentUri, artworkBitmap, state.isAudioOnly) {
      mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(activeItem.contentUri, artworkBitmap, state.isAudioOnly, isStream) {
      if (artworkBitmap == null && !state.isAudioOnly && !isStream) {
        videoThumb = DeviceMediaLibraryScanner.loadVideoThumbnail(context, activeItem.contentUri)
      }
    }

    val displayThumb = artworkBitmap ?: videoThumb
    val progress =
      if (state.durationMs > 0L) {
        (state.currentPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
      } else {
        0f
      }
    val subtitleText =
      remember(state.playlist.size, state.currentIndex, state.currentPositionMs, state.durationMs) {
        val posText = PlayerFormatHelper.formatPlayerTimeMs(state.currentPositionMs)
        val durText = if (state.durationMs > 0L) PlayerFormatHelper.formatPlayerTimeMs(state.durationMs) else null
        val timeLabel = if (durText != null) "$posText / $durText" else posText
        if (state.playlist.size > 1) {
          "${state.currentIndex + 1}/${state.playlist.size} • $timeLabel"
        } else {
          timeLabel
        }
      }

    val miniBarShape = RoundedCornerShape(18.dp)
    Surface(
      color = containerColor,
      shape = miniBarShape,
      tonalElevation = 4.dp,
      shadowElevation = 6.dp,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Column(modifier = Modifier.fillMaxWidth().clip(miniBarShape)) {
        // Hairline top progress bar
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(2.5.dp)
              .background(contentColor.copy(alpha = 0.12f)),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(progress)
                .height(2.5.dp)
                .background(accentColor),
          )
        }

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(60.dp)
              .clickable(onClick = onExpand)
              .padding(start = 10.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Artwork / live video mini-preview
          val thumbSizeModifier =
            if (!state.isAudioOnly) {
              Modifier.width(72.dp).height(42.dp)
            } else {
              Modifier.size(44.dp)
            }
          Box(
            modifier =
              thumbSizeModifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (!state.isAudioOnly) Color.Black else accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            if (displayThumb != null) {
              Image(
                bitmap = displayThumb.asImageBitmap(),
                contentDescription = activeItem.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else if (state.isAudioOnly) {
              Image(
                painter = painterResource(R.drawable.ic_player_shortcut_chibi_foreground),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp),
              )
            }
            if (showLiveVideo) {
              AndroidView(
                factory = { ctx ->
                  (LayoutInflater.from(ctx).inflate(R.layout.in_app_player_view, null, false) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                    layoutParams =
                      ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                      )
                    player = activeExoPlayer
                  }
                },
                update = { view ->
                  if (view.player !== activeExoPlayer) {
                    view.player = activeExoPlayer
                  }
                },
                onRelease = { view ->
                  view.player = null
                },
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          // Title & compact time/queue subtitle
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = activeItem.fileName,
              color = contentColor,
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitleText,
              color = secondaryColor,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // Play / Pause (or buffering spinner)
          IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(40.dp),
          ) {
            if (state.isBuffering && !state.isPlaying) {
              CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
              )
            } else {
              Icon(
                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                tint = contentColor,
                modifier = Modifier.size(26.dp),
              )
            }
          }

          // Dismiss / Stop button (×)
          IconButton(
            onClick = onClose,
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.action_close),
              tint = secondaryColor,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

package com.example.videodownloader.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import java.util.Locale

@Composable
internal fun PlayerAudioOnlySurface(
  fileName: String,
  artworkBitmap: Bitmap?,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (artworkBitmap != null) {
      Image(
        bitmap = artworkBitmap.asImageBitmap(),
        contentDescription = fileName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(200.dp).clip(RoundedCornerShape(22.dp)),
      )
    } else {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.size(188.dp),
      ) {
        Image(
          painter = painterResource(R.drawable.ic_player_shortcut_chibi_foreground),
          contentDescription = fileName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
    Text(
      text = fileName,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Medium,
      color = Color.White,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun PlayerPipProgressBar(
  currentPositionMs: Long,
  durationMs: Long,
  modifier: Modifier = Modifier,
) {
  val pipProgress = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(2.5.dp)
        .background(Color.White.copy(alpha = 0.28f)),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth(pipProgress)
          .height(2.5.dp)
          .background(MaterialTheme.colorScheme.primary),
    )
  }
}

@Composable
internal fun PlayerPlayPauseFlash(
  playPauseFlashIsPlaying: Boolean?,
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.85f, animationSpec = tween(90)),
    exit = fadeOut(tween(180)) + scaleOut(targetScale = 1.08f, animationSpec = tween(180)),
    modifier = modifier,
  ) {
    val flashPlaying = playPauseFlashIsPlaying == true
    Surface(
      color = Color.Black.copy(alpha = 0.48f),
      shape = CircleShape,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (flashPlaying) Icons.Default.PlayArrow else Icons.Default.Pause,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(36.dp),
        )
      }
    }
  }
}

@Composable
internal fun PlayerZoomResetPill(
  zoomScale: Float,
  controlsVisible: Boolean,
  onReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color.Black.copy(alpha = 0.72f),
    shape = RoundedCornerShape(16.dp),
    onClick = onReset,
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(top = if (controlsVisible) 86.dp else 16.dp),
  ) {
    Text(
      text = stringResource(R.string.player_zoom_reset, String.format(Locale.US, "%.1fx", zoomScale)),
      color = Color.White,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
    )
  }
}

@Composable
internal fun PlayerErrorOverlay(
  errorCategory: PlayerErrorCategory,
  errorCodeName: String,
  lastErrorCode: Int,
  preferSoftwareDecoder: Boolean,
  onRetry: () -> Unit,
  onOpenExternal: () -> Unit,
  onToggleDecoderMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val errorMessage =
    when (errorCategory) {
      PlayerErrorCategory.CODEC_DECODER ->
        stringResource(R.string.player_error_codec, errorCodeName.ifBlank { "CODEC" })
      PlayerErrorCategory.FILE_OR_PERMISSION ->
        stringResource(R.string.player_error_file, errorCodeName.ifBlank { "IO" })
      PlayerErrorCategory.FORMAT_OR_CORRUPTED ->
        stringResource(R.string.player_error_format, errorCodeName.ifBlank { "FORMAT" })
      PlayerErrorCategory.AUDIO_OUTPUT ->
        stringResource(R.string.player_error_audio, errorCodeName.ifBlank { "AUDIO" })
      PlayerErrorCategory.UNKNOWN ->
        stringResource(R.string.player_error_open_external)
    }
  val showDecoderToggle = PlayerErrorHelper.shouldOfferDecoderToggle(errorCategory, lastErrorCode)
  Column(
    modifier =
      modifier
        .padding(horizontal = 24.dp)
        .background(Color.Black.copy(alpha = 0.84f), RoundedCornerShape(18.dp))
        .padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = errorMessage,
      color = Color.White,
      style = MaterialTheme.typography.bodyMedium,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = onRetry) {
        Text(stringResource(R.string.player_retry))
      }
      OutlinedButton(onClick = onOpenExternal) {
        Text(stringResource(R.string.action_open_external_player), color = Color.White)
      }
    }
    if (showDecoderToggle) {
      OutlinedButton(onClick = onToggleDecoderMode) {
        Text(
          text =
            if (preferSoftwareDecoder) {
              stringResource(R.string.player_decoder_switch_hardware)
            } else {
              stringResource(R.string.player_decoder_switch_software)
            },
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
internal fun PlayerSeekHintBadge(
  text: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color.Black.copy(alpha = 0.65f),
    shape = RoundedCornerShape(20.dp),
    modifier = modifier,
  ) {
    Text(
      text = text,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.titleMedium,
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
    )
  }
}

@Composable
internal fun PlayerUnlockPill(
  visible: Boolean,
  onUnlock: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(start = 18.dp),
  ) {
    Surface(
      color = Color.Black.copy(alpha = 0.78f),
      shape = RoundedCornerShape(24.dp),
      onClick = onUnlock,
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.LockOpen,
          contentDescription = stringResource(R.string.player_unlock_controls),
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.player_unlock_controls),
          color = Color.White,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
internal fun PlayerSpeedBoostBadge(
  visible: Boolean,
  controlsVisible: Boolean,
  isLandscapeOverlay: Boolean,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(top = if (controlsVisible) (if (isLandscapeOverlay) 78.dp else 106.dp) else 18.dp),
  ) {
    Surface(
      color = Color.Black.copy(alpha = 0.72f),
      shape = RoundedCornerShape(16.dp),
    ) {
      Text(
        text = stringResource(R.string.player_speed_boost_2x),
        color = Color.White,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayerSkipOpeningPill(
  visible: Boolean,
  skipAction: SkipOpeningAction?,
  controlsVisible: Boolean,
  isLandscapeOverlay: Boolean,
  onSkip: (SkipOpeningAction) -> Unit,
  onLongPress: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(
          end = 16.dp,
          bottom = if (controlsVisible) (if (isLandscapeOverlay) 96.dp else 128.dp) else 28.dp,
        ),
  ) {
    val action = skipAction ?: return@AnimatedVisibility
    val labelText =
      if (action.isExactChapter) {
        stringResource(
          if (action.kind == SkipKind.ENDING) R.string.player_skip_ending_exact else R.string.player_skip_opening_exact,
        )
      } else {
        stringResource(R.string.player_skip_opening_approx, (action.jumpDeltaMs / 1000L).toInt())
      }
    Surface(
      color = Color.Black.copy(alpha = 0.78f),
      shape = RoundedCornerShape(20.dp),
      border =
        BorderStroke(
          1.dp,
          if (action.isExactChapter) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.28f),
        ),
      modifier =
        Modifier.combinedClickable(
          onClick = { onSkip(action) },
          onLongClick = onLongPress,
        ),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = if (action.isExactChapter) Icons.Default.SkipNext else Icons.Default.FastForward,
          contentDescription = null,
          tint = if (action.isExactChapter) MaterialTheme.colorScheme.primary else Color.White,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = labelText,
          color = Color.White,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
internal fun PlayerUndoSkipPill(
  visible: Boolean,
  undoSkipState: Pair<Long, Int>?,
  controlsVisible: Boolean,
  isLandscapeOverlay: Boolean,
  onUndo: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(
          end = 16.dp,
          bottom = if (controlsVisible) (if (isLandscapeOverlay) 96.dp else 128.dp) else 28.dp,
        ),
  ) {
    val (prevPos, skippedSec) = undoSkipState ?: return@AnimatedVisibility
    Surface(
      color = Color.Black.copy(alpha = 0.82f),
      shape = RoundedCornerShape(20.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
    ) {
      Row(
        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.player_skipped_approx_undo, skippedSec),
          color = Color.White,
          style = MaterialTheme.typography.labelMedium,
        )
        TextButton(onClick = { onUndo(prevPos) }) {
          Text(
            text = stringResource(R.string.action_undo),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
internal fun PlayerSkipIntervalDialog(
  currentSkipOpeningSec: Int,
  onSelectSeconds: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.player_skip_interval_title)) },
    text = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SeriesPlaybackPref.SKIP_OPTIONS_SEC.forEach { sec ->
          val selected = currentSkipOpeningSec == sec
          Surface(
            color =
              if (selected) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
              },
            shape = RoundedCornerShape(14.dp),
            onClick = { onSelectSeconds(sec) },
          ) {
            Text(
              text = stringResource(R.string.player_skip_interval_option, sec),
              color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              style = MaterialTheme.typography.labelLarge,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}

@Composable
internal fun PlayerResumedBanner(
  visible: Boolean,
  resumedFromMs: Long?,
  controlsVisible: Boolean,
  isLandscapeOverlay: Boolean,
  onStartOver: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      modifier
        .safeDrawingPadding()
        .padding(bottom = if (controlsVisible) (if (isLandscapeOverlay) 96.dp else 128.dp) else 28.dp),
  ) {
    val resumedAt = resumedFromMs ?: 0L
    Surface(
      color = Color.Black.copy(alpha = 0.78f),
      shape = RoundedCornerShape(20.dp),
    ) {
      Row(
        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.player_resumed_at, PlayerFormatHelper.formatPlayerTimeMs(resumedAt)),
          color = Color.White,
          style = MaterialTheme.typography.labelMedium,
        )
        TextButton(onClick = onStartOver) {
          Text(
            text = stringResource(R.string.player_start_over),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

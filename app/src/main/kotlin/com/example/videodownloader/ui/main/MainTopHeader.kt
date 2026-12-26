package com.example.videodownloader.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.R
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import com.example.videodownloader.ui.theme.statusReadyDark
import com.example.videodownloader.ui.theme.statusReadyLight
import com.example.videodownloader.ui.theme.statusWarningDark
import com.example.videodownloader.ui.theme.statusWarningLight

/**
 * Soft rounded header with gradient backdrop, delicate sparkle accents,
 * live-status squircle app logo (with status popover), frosted action capsule,
 * and integrated thin download progress bar along the bottom edge.
 */
@Composable
internal fun MainTopHeader(
  iconStyle: AppLauncherIconStyle,
  engineInitState: EngineInitState,
  engineVersion: String?,
  isDownloading: Boolean,
  isPaused: Boolean,
  progressPercent: Float,
  watchLaterCount: Int,
  savedCount: Int,
  queuedCount: Int,
  onWatchLaterClicked: () -> Unit,
  onBatchLinksClicked: () -> Unit,
  onOpenPlayerClicked: () -> Unit,
  onOpenReaderClicked: () -> Unit = {},
  onSettingsClicked: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val isDarkSurface = colors.surface.luminance() < 0.4f

  val headerShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val headerGradient =
    remember(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer, isDarkSurface) {
      Brush.linearGradient(
        colors =
          listOf(
            colors.primaryContainer,
            colors.secondaryContainer,
            colors.tertiaryContainer.copy(alpha = if (isDarkSurface) 0.55f else 0.72f),
          ),
        start = Offset(0f, 0f),
        end = Offset(900f, 260f),
      )
    }

  val statusColor =
    when {
      isDownloading -> colors.primary
      isPaused -> if (isDarkSurface) statusWarningDark else statusWarningLight
      engineInitState is EngineInitState.Ready -> if (isDarkSurface) statusReadyDark else statusReadyLight
      engineInitState is EngineInitState.Initializing -> if (isDarkSurface) statusWarningDark else statusWarningLight
      else -> colors.error
    }

  val logoRes =
    if (iconStyle == AppLauncherIconStyle.CLASSIC) {
      R.drawable.ic_topbar_classic_logo
    } else {
      R.drawable.ic_topbar_chibi_logo
    }

  var showStatusMenu by remember { mutableStateOf(false) }

  val pulseTransition = rememberInfiniteTransition(label = "header_pulse")
  val pulseAlpha by
    pulseTransition.animateFloat(
      initialValue = 0.20f,
      targetValue = 0.55f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = headerShape,
    color = Color.Transparent,
    tonalElevation = 0.dp,
    shadowElevation = if (isDarkSurface) 2.dp else 3.dp,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(headerShape)
          .background(headerGradient)
          .border(
            width = 1.dp,
            brush =
              Brush.horizontalGradient(
                listOf(
                  colors.outlineVariant.copy(alpha = 0.20f),
                  colors.primary.copy(alpha = 0.24f),
                  colors.outlineVariant.copy(alpha = 0.20f),
                ),
              ),
            shape = headerShape,
          ),
    ) {
      // Subtle sparkle accents echoing the chibi icon background.
      val sparkleColor =
        if (isDarkSurface) colors.onPrimaryContainer.copy(alpha = 0.14f)
        else colors.primary.copy(alpha = 0.16f)
      Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        drawSparkle(Offset(w * 0.20f, h * 0.34f), radius = 5.5.dp.toPx(), color = sparkleColor)
        drawSparkle(Offset(w * 0.27f, h * 0.72f), radius = 3.5.dp.toPx(), color = sparkleColor)
        drawSparkle(Offset(w * 0.42f, h * 0.44f), radius = 4.5.dp.toPx(), color = sparkleColor)
        drawSparkle(Offset(w * 0.52f, h * 0.78f), radius = 3.dp.toPx(), color = sparkleColor)
      }

      Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(com.example.videodownloader.ui.common.KAWAII_HEADER_ROW_HEIGHT)
              .padding(horizontal = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          // Left: squircle app icon with live status dot & tappable info popover.
          Box {
            val ringColor =
              if (isDownloading) {
                colors.primary.copy(alpha = pulseAlpha)
              } else {
                colors.primary.copy(alpha = 0.30f)
              }
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clickable { showStatusMenu = true },
              contentAlignment = Alignment.Center,
            ) {
              Image(
                painter = painterResource(id = logoRes),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                      width = 1.5.dp,
                      color = ringColor,
                      shape = RoundedCornerShape(14.dp),
                    ),
              )
              Box(
                modifier =
                  Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(statusColor),
              )
            }

            DropdownMenu(
              expanded = showStatusMenu,
              onDismissRequest = { showStatusMenu = false },
              shape = RoundedCornerShape(16.dp),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.app_name),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                val statusLabel =
                  when {
                    isDownloading ->
                      stringResource(R.string.header_status_downloading, progressPercent.toInt().coerceIn(0, 100))
                    isPaused ->
                      stringResource(R.string.header_status_paused, progressPercent.toInt().coerceIn(0, 100))
                    engineInitState is EngineInitState.Ready ->
                      stringResource(R.string.header_status_ready)
                    engineInitState is EngineInitState.Initializing ->
                      stringResource(R.string.initializing_engine)
                    else -> stringResource(R.string.engine_init_failed)
                  }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                  )
                  Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                  )
                }
                if (!engineVersion.isNullOrBlank()) {
                  Text(
                    text = stringResource(R.string.settings_ytdlp_version, engineVersion),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                  )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                  text = stringResource(R.string.header_status_saved_count, savedCount),
                  style = MaterialTheme.typography.bodySmall,
                )
                if (queuedCount > 0) {
                  Text(
                    text = stringResource(R.string.header_status_queued_count, queuedCount),
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          // Right: frosted translucent capsule grouping action icons.
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surface.copy(alpha = if (isDarkSurface) 0.40f else 0.56f),
            border =
              BorderStroke(
                width = 1.dp,
                color = colors.onPrimaryContainer.copy(alpha = 0.10f),
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = onWatchLaterClicked,
                modifier = Modifier.size(40.dp),
              ) {
                BadgedBox(
                  badge = {
                    if (watchLaterCount > 0) {
                      Badge { Text(watchLaterCount.toString()) }
                    }
                  },
                ) {
                  Icon(
                    Icons.Default.WatchLater,
                    contentDescription = stringResource(R.string.watch_later_title),
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              IconButton(
                onClick = onBatchLinksClicked,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.PlaylistAdd,
                  contentDescription = stringResource(R.string.action_batch_links),
                  tint = colors.onPrimaryContainer,
                  modifier = Modifier.size(22.dp),
                )
              }
              IconButton(
                onClick = onOpenPlayerClicked,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  Icons.Default.PlayCircleOutline,
                  contentDescription = stringResource(R.string.action_open_player),
                  tint = colors.onPrimaryContainer,
                  modifier = Modifier.size(22.dp),
                )
              }
              IconButton(
                onClick = onOpenReaderClicked,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.MenuBook,
                  contentDescription = stringResource(R.string.books_open_reader_action),
                  tint = colors.onPrimaryContainer,
                  modifier = Modifier.size(22.dp),
                )
              }
              IconButton(
                onClick = onSettingsClicked,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  Icons.Default.Settings,
                  contentDescription = stringResource(R.string.action_settings),
                  tint = colors.onPrimaryContainer,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }

        // Thin animated progress bar along the bottom edge when downloading / paused.
        AnimatedVisibility(
          visible = isDownloading || isPaused,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          val animatedProgress by
            animateFloatAsState(
              targetValue = (progressPercent / 100f).coerceIn(0f, 1f),
              animationSpec = tween(durationMillis = 280),
              label = "header_progress",
            )
          LinearProgressIndicator(
            progress = { animatedProgress },
            color = if (isPaused) colors.outline else colors.primary,
            trackColor = colors.surface.copy(alpha = 0.22f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 6.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
          )
        }
      }
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkle(
  center: Offset,
  radius: Float,
  color: Color,
) {
  val inner = radius * 0.28f
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      quadraticTo(center.x + inner * 0.5f, center.y - inner * 0.5f, center.x + radius, center.y)
      quadraticTo(center.x + inner * 0.5f, center.y + inner * 0.5f, center.x, center.y + radius)
      quadraticTo(center.x - inner * 0.5f, center.y + inner * 0.5f, center.x - radius, center.y)
      quadraticTo(center.x - inner * 0.5f, center.y - inner * 0.5f, center.x, center.y - radius)
      close()
    }
  drawPath(path = path, color = color)
}

@Preview(name = "Header Light", showBackground = true, widthDp = 412)
@Composable
private fun MainTopHeaderLightPreview() {
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    MainTopHeader(
      iconStyle = AppLauncherIconStyle.CHIBI,
      engineInitState = EngineInitState.Ready,
      engineVersion = "2026.12.23",
      isDownloading = false,
      isPaused = false,
      progressPercent = 0f,
      watchLaterCount = 3,
      savedCount = 12,
      queuedCount = 0,
      onWatchLaterClicked = {},
      onBatchLinksClicked = {},
      onOpenPlayerClicked = {},
      onSettingsClicked = {},
    )
  }
}

@Preview(name = "Header Dark (Downloading)", showBackground = true, backgroundColor = 0xFF1E1B24, widthDp = 412)
@Composable
private fun MainTopHeaderDarkDownloadingPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    MainTopHeader(
      iconStyle = AppLauncherIconStyle.CHIBI,
      engineInitState = EngineInitState.Ready,
      engineVersion = "2026.12.23",
      isDownloading = true,
      isPaused = false,
      progressPercent = 64f,
      watchLaterCount = 2,
      savedCount = 18,
      queuedCount = 3,
      onWatchLaterClicked = {},
      onBatchLinksClicked = {},
      onOpenPlayerClicked = {},
      onSettingsClicked = {},
    )
  }
}

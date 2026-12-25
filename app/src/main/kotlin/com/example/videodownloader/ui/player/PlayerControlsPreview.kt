package com.example.videodownloader.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

@Composable
private fun PlayerOverlayPreviewScaffold(
  quickChipsExpanded: Boolean,
  showSeekPreview: Boolean,
  isLandscape: Boolean = false,
) {
  val currentMs = 62_000L
  val durationMs = 104_000L
  val previewTargetMs = 55_000L
  val scrubFraction = (previewTargetMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  val activeTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
  val inactiveTint = Color.White.copy(alpha = 0.14f)
  val activeBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
  val inactiveBorder = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
  val chipSize = if (isLandscape) 32.dp else 38.dp
  val chipIconSize = if (isLandscape) 18.dp else 20.dp
  val chipRotateIconSize = if (isLandscape) 16.dp else 18.dp
  val chipCornerRadius = if (isLandscape) 16.dp else 19.dp
  val chipGap = if (isLandscape) 8.dp else 10.dp
  val chevronSize = if (isLandscape) 28.dp else 32.dp
  val playCircleSize = if (isLandscape) 46.dp else 58.dp
  val playIconSize = if (isLandscape) 26.dp else 32.dp
  val navBtnSize = if (isLandscape) 38.dp else 46.dp
  val navIconSize = if (isLandscape) 26.dp else 32.dp
  val sideBtnSize = if (isLandscape) 36.dp else 42.dp
  val sideIconSize = if (isLandscape) 21.dp else 24.dp

  Box(
    modifier = Modifier.fillMaxSize().background(Color.Black),
  ) {
    // Placeholder 16:9 video frame so contrast & spacing are easy to evaluate
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .align(Alignment.Center)
          .background(
            Brush.linearGradient(
              colors = listOf(Color(0xFF4F5D75), Color(0xFF907F9F), Color(0xFF3E4A61)),
            ),
          ),
    )

    // Overlay gradient matching InAppMediaPlayerDialog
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
          .padding(top = if (isLandscape) 6.dp else 18.dp, bottom = if (isLandscape) 4.dp else 14.dp),
    ) {
      // Top bar + Row 2 quick chips
      Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = if (isLandscape) 2.dp else 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = {}, modifier = Modifier.size(if (isLandscape) 36.dp else 40.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
          }
          Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
              text = "328_134_sample_clip.mp4",
              color = Color.White,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "1 / 25",
              color = Color.White.copy(alpha = 0.72f),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
            )
          }
          IconButton(onClick = {}, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
          }
          IconButton(onClick = {}, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
          }
          IconButton(onClick = {}, modifier = Modifier.size(38.dp)) {
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
          }
          IconButton(onClick = {}, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
          }
        }

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(
                start = 12.dp,
                end = 12.dp,
                top = if (isLandscape) 0.dp else 2.dp,
                bottom = if (isLandscape) 2.dp else 4.dp,
              ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(chipGap),
        ) {
          PreviewCircleChip(bg = inactiveTint, border = inactiveBorder, size = chipSize) {
            Icon(Icons.Default.ScreenRotation, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipRotateIconSize))
          }
          PreviewCircleChip(bg = inactiveTint, border = inactiveBorder, size = chipSize) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipRotateIconSize))
          }
          PreviewCircleChip(bg = inactiveTint, border = inactiveBorder, size = chipSize) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipIconSize))
          }
          PreviewCircleChip(bg = activeTint, border = activeBorder, size = chipSize) {
            Icon(Icons.Default.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipIconSize))
          }
          PreviewCircleChip(bg = inactiveTint, border = inactiveBorder, size = chipSize) {
            Text(
              text = "1X",
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Surface(color = inactiveTint, border = inactiveBorder, shape = CircleShape, modifier = Modifier.size(chevronSize)) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector =
                  if (quickChipsExpanded) {
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft
                  } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                  },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp),
              )
            }
          }
          if (quickChipsExpanded) {
            PreviewCircleChip(bg = inactiveTint, border = inactiveBorder, size = chipSize) {
              Icon(Icons.Default.Repeat, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipIconSize))
            }
            PreviewCircleChip(bg = activeTint, border = activeBorder, size = chipSize) {
              Icon(Icons.Default.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(chipIconSize))
            }
            PreviewPillChip(bg = activeTint, border = activeBorder, label = "4:30", height = chipSize, corner = chipCornerRadius) {
              Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isLandscape) 17.dp else 19.dp))
            }
            PreviewPillChip(bg = activeTint, border = activeBorder, label = "A–B", height = chipSize, corner = chipCornerRadius) {
              Icon(Icons.Default.ContentCut, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp))
            }
            PreviewPillChip(bg = activeTint, border = activeBorder, label = "150%", height = chipSize, corner = chipCornerRadius) {
              Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isLandscape) 17.dp else 19.dp))
            }
            PreviewPillChip(bg = activeTint, border = activeBorder, label = "2", height = chipSize, corner = chipCornerRadius) {
              Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isLandscape) 17.dp else 19.dp))
            }
          }
        }
      }

      // Gesture hint strip
      PlayerGestureHintStrip(
        allowBrightness = true,
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .padding(top = if (isLandscape) 76.dp else 104.dp, start = 14.dp, end = 14.dp),
      )

      // Left-edge floating pause button (mirrored across from screenshot)
      Surface(
        color = Color.Black.copy(alpha = 0.36f),
        shape = CircleShape,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.Default.Pause,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      // Right-edge floating screenshot button
      Surface(
        color = Color.Black.copy(alpha = 0.36f),
        shape = CircleShape,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.Default.PhotoCamera,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Bottom seekbar & 5-button main row
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp, vertical = if (isLandscape) 4.dp else 10.dp),
      ) {
        if (showSeekPreview) {
          val popupColor = Color(0xFF1A1A1A).copy(alpha = 0.92f)
          Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.align(BiasAlignment((scrubFraction * 2f - 1f).coerceIn(-0.85f, 0.85f), 0f)),
            ) {
              Surface(color = popupColor, shape = RoundedCornerShape(10.dp), shadowElevation = 6.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(5.dp)) {
                  Box(
                    modifier =
                      Modifier
                        .width(148.dp)
                        .height(84.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                          Brush.linearGradient(
                            colors = listOf(Color(0xFF6B4E71), Color(0xFFC297B8), Color(0xFF3E4A61)),
                          ),
                        ),
                  )
                  Text(
                    text = formatSeekPreviewLabel(previewTargetMs, currentMs),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 5.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                  )
                }
              }
              Canvas(modifier = Modifier.width(14.dp).height(7.dp)) {
                val path =
                  Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                  }
                drawPath(path, color = popupColor)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = PlayerFormatHelper.formatPlayerTimeMs(currentMs),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
          )
          PlayerCircularSeekBar(
            value = currentMs.toFloat(),
            valueRange = 0f..durationMs.toFloat(),
            onValueChange = {},
            onValueChangeFinished = {},
            markerFractions = listOf(0.22f, 0.76f),
            highlightStartFraction = 0.35f,
            highlightEndFraction = 0.56f,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = PlayerFormatHelper.formatPlayerTimeMs(durationMs),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
          )
        }
        Spacer(modifier = Modifier.height(if (isLandscape) 2.dp else 6.dp))
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = if (isLandscape) 0.dp else 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          IconButton(onClick = {}, modifier = Modifier.size(sideBtnSize)) {
            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(sideIconSize))
          }
          IconButton(onClick = {}, modifier = Modifier.size(navBtnSize)) {
            Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(navIconSize))
          }
          Surface(
            color = Color.Black.copy(alpha = 0.25f),
            shape = CircleShape,
            border = BorderStroke(2.dp, Color.White),
            modifier = Modifier.size(playCircleSize),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(playIconSize))
            }
          }
          IconButton(onClick = {}, modifier = Modifier.size(navBtnSize)) {
            Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(navIconSize))
          }
          IconButton(onClick = {}, modifier = Modifier.size(sideBtnSize)) {
            Icon(Icons.Default.PictureInPictureAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(sideIconSize))
          }
        }
      }
    }
  }
}

@Composable
private fun PreviewCircleChip(
  bg: Color,
  border: BorderStroke,
  size: androidx.compose.ui.unit.Dp = 38.dp,
  content: @Composable () -> Unit,
) {
  Surface(color = bg, border = border, shape = CircleShape, modifier = Modifier.size(size)) {
    Box(contentAlignment = Alignment.Center) { content() }
  }
}

@Composable
private fun PreviewPillChip(
  bg: Color,
  border: BorderStroke,
  label: String,
  height: androidx.compose.ui.unit.Dp = 38.dp,
  corner: androidx.compose.ui.unit.Dp = 19.dp,
  icon: @Composable () -> Unit,
) {
  Surface(color = bg, border = border, shape = RoundedCornerShape(corner), modifier = Modifier.height(height)) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      icon()
      Text(text = label, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Preview(name = "Player Overlay (Scrubbing)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun PlayerOverlayScrubbingPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = false, showSeekPreview = true)
  }
}

@Preview(name = "Player Overlay (Expanded Chips)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun PlayerOverlayExpandedPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = true, showSeekPreview = false)
  }
}

@Preview(name = "Player Overlay (Landscape)", widthDp = 844, heightDp = 390, showBackground = true)
@Composable
fun PlayerOverlayLandscapePreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = true, showSeekPreview = false, isLandscape = true)
  }
}

package com.example.videodownloader.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem

@Composable
internal fun PlayerGestureHintStrip(
  allowBrightness: Boolean,
  allowSeek: Boolean = true,
  allowVolume: Boolean = true,
  modifier: Modifier = Modifier,
) {
  if (!allowBrightness && !allowSeek && !allowVolume) return
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (allowBrightness) {
      GestureHintPill(
        icon = Icons.Default.BrightnessMedium,
        label = stringResource(R.string.player_gesture_hint_brightness),
      )
    } else {
      Spacer(modifier = Modifier.width(1.dp))
    }
    if (allowSeek) {
      Text(
        text = stringResource(R.string.player_gesture_hint_seek),
        color = Color.White.copy(alpha = 0.56f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier
            .background(Color.Black.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
      )
    } else {
      Spacer(modifier = Modifier.width(1.dp))
    }
    if (allowVolume) {
      GestureHintPill(
        icon = Icons.AutoMirrored.Filled.VolumeUp,
        label = stringResource(R.string.player_gesture_hint_volume),
      )
    } else {
      Spacer(modifier = Modifier.width(1.dp))
    }
  }
}

@Composable
private fun GestureHintPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier
        .background(Color.Black.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
        .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = Color.White.copy(alpha = 0.62f),
      modifier = Modifier.size(12.dp),
    )
    Text(
      text = label,
      color = Color.White.copy(alpha = 0.62f),
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
    )
  }
}

@Composable
internal fun PlayerGestureHud(
  mode: PlayerGestureMode,
  levelPercent: Int,
  seekPreviewText: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color.Black.copy(alpha = 0.78f),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier,
  ) {
    when (mode) {
      PlayerGestureMode.SEEK_HORIZONTAL -> {
        Text(
          text = seekPreviewText,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
      }
      PlayerGestureMode.BRIGHTNESS_LEFT,
      PlayerGestureMode.VOLUME_RIGHT,
      -> {
        val icon =
          when {
            mode == PlayerGestureMode.BRIGHTNESS_LEFT -> Icons.Default.BrightnessMedium
            levelPercent <= 0 -> Icons.AutoMirrored.Filled.VolumeOff
            else -> Icons.AutoMirrored.Filled.VolumeUp
          }
        val label =
          if (mode == PlayerGestureMode.BRIGHTNESS_LEFT) {
            stringResource(R.string.player_brightness)
          } else {
            stringResource(R.string.player_volume)
          }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp).width(140.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(28.dp),
          )
          Text(
            text = "$levelPercent%",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall,
          )
          LinearProgressIndicator(
            progress = { (levelPercent / 100f).coerceIn(0f, 1f) },
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
          )
        }
      }
      PlayerGestureMode.NONE -> Unit
    }
  }
}

@Composable
internal fun PlayerTracksDialog(
  audioTracks: List<PlayerTrackItem>,
  subtitleTracks: List<PlayerTrackItem>,
  subtitlesDisabled: Boolean,
  subtitleFontSize: SubtitleFontSize,
  subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
  externalSubtitleName: String?,
  subtitleOffsetMs: Long = 0L,
  dualSubtitleSource: DualSubtitleSource? = null,
  dualSubtitlePosition: DualSubtitlePosition = DualSubtitlePosition.ABOVE_PRIMARY,
  dualSubtitleOffsetMs: Long = 0L,
  onSubtitleOffsetChange: (Long) -> Unit = {},
  onSubtitleStyleChange: (SubtitleStyleSettings) -> Unit = {},
  onSelectDualSubtitle: (DualSubtitleSource?) -> Unit = {},
  onLoadExternalDualSubtitle: () -> Unit = {},
  onDualSubtitlePositionChange: (DualSubtitlePosition) -> Unit = {},
  onDualSubtitleOffsetChange: (Long) -> Unit = {},
  onSelectAudio: (PlayerTrackItem) -> Unit,
  onSelectSubtitle: (PlayerTrackItem) -> Unit,
  onDisableSubtitles: () -> Unit,
  onSubtitleFontSizeChange: (SubtitleFontSize) -> Unit,
  onLoadExternalSubtitle: () -> Unit,
  onOpenOnlineSubtitleSearch: () -> Unit = {},
  onOpenOfflineSubtitleGenerator: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val safeMarginDp = 4
  var showDetailedStyle by remember { mutableStateOf(false) }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(0.9f).heightIn(max = 460.dp),
    ) {
      Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.player_tracks_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
          item(key = "header_audio") {
            Text(
              text = stringResource(R.string.player_audio_tracks),
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
          }
          if (audioTracks.isEmpty()) {
            item(key = "audio_empty") {
              Text(
                text = stringResource(R.string.player_no_tracks),
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
            }
          } else {
            itemsIndexed(audioTracks, key = { idx, t -> "a_${t.groupIndex}_${t.trackIndex}_$idx" }) { _, track ->
              TrackRow(
                label = track.label,
                selected = track.isSelected,
                onClick = {
                  onSelectAudio(track)
                  onDismiss()
                },
              )
            }
          }

          item(key = "divider_sub") {
            val hasActiveSubtitle =
              !subtitlesDisabled && (subtitleTracks.any { it.isSelected } || !externalSubtitleName.isNullOrBlank())
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.player_subtitles),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Switch(
                checked = hasActiveSubtitle,
                enabled = hasActiveSubtitle || subtitleTracks.isNotEmpty() || !externalSubtitleName.isNullOrBlank(),
                onCheckedChange = { enable ->
                  if (enable) {
                    val target = subtitleTracks.firstOrNull { it.isSelected } ?: subtitleTracks.firstOrNull()
                    if (target != null) onSelectSubtitle(target)
                  } else {
                    onDisableSubtitles()
                  }
                },
              )
            }
          }
          item(key = "sub_off") {
            TrackRow(
              label = stringResource(R.string.player_subtitles_off),
              selected = subtitlesDisabled || subtitleTracks.none { it.isSelected },
              onClick = {
                onDisableSubtitles()
                onDismiss()
              },
            )
          }
          if (subtitleTracks.isEmpty()) {
            item(key = "sub_empty") {
              Text(
                text = stringResource(R.string.player_no_tracks),
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
            }
          } else {
            itemsIndexed(subtitleTracks, key = { idx, t -> "s_${t.groupIndex}_${t.trackIndex}_$idx" }) { _, track ->
              TrackRow(
                label = track.label,
                selected = !subtitlesDisabled && track.isSelected,
                onClick = {
                  onSelectSubtitle(track)
                  onDismiss()
                },
              )
            }
          }

          item(key = "external_sub_controls") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  onDismiss()
                  onOpenOnlineSubtitleSearch()
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  Icons.Default.CloudDownload,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.player_online_sub_button),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  onDismiss()
                  onOpenOfflineSubtitleGenerator()
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  Icons.Default.GraphicEq,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.player_offline_sub_button),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  onDismiss()
                  onLoadExternalSubtitle()
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  Icons.Default.FolderOpen,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.player_load_external_subtitles),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (!externalSubtitleName.isNullOrBlank()) {
                Text(
                  text = stringResource(R.string.player_external_subtitle_loaded, externalSubtitleName),
                  color = MaterialTheme.colorScheme.primary,
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = stringResource(R.string.player_sub_sync_label, SubtitleOffsetRewriter.formatOffsetLabel(subtitleOffsetMs)),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedButton(
                    onClick = { onSubtitleOffsetChange((subtitleOffsetMs - 500L).coerceIn(-5_000L, 5_000L)) },
                  ) {
                    Text("-0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { onSubtitleOffsetChange(0L) },
                  ) {
                    Text("0", color = Color.White, style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { onSubtitleOffsetChange((subtitleOffsetMs + 500L).coerceIn(-5_000L, 5_000L)) },
                  ) {
                    Text("+0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
              Text(
                text = stringResource(R.string.player_subtitle_size),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SubtitleFontSize.entries.forEach { sizeOption ->
                  val sizeLabel =
                    when (sizeOption) {
                      SubtitleFontSize.SMALL -> stringResource(R.string.player_subtitle_size_small)
                      SubtitleFontSize.NORMAL -> stringResource(R.string.player_subtitle_size_normal)
                      SubtitleFontSize.LARGE -> stringResource(R.string.player_subtitle_size_large)
                      SubtitleFontSize.EXTRA_LARGE -> stringResource(R.string.player_subtitle_size_xl)
                    }
                  FilterChip(
                    selected = subtitleFontSize == sizeOption,
                    onClick = { onSubtitleFontSizeChange(sizeOption) },
                    label = { Text(sizeLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        selectedLabelColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                      ),
                  )
                }
              }

              // Subtitle appearance customization (presets + collapsible fine controls)
              Spacer(modifier = Modifier.height(4.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.player_subtitle_style_title),
                  color = MaterialTheme.colorScheme.primary,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                )
                if (!subtitleStyle.isDefault) {
                  TextButton(
                    onClick = { onSubtitleStyleChange(SubtitleStyleSettings()) },
                  ) {
                    Text(stringResource(R.string.player_subtitle_style_reset), style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  SubtitleStylePreset.CINEMA to R.string.player_sub_preset_cinema,
                  SubtitleStylePreset.SOFT to R.string.player_sub_preset_soft,
                  SubtitleStylePreset.ANIME to R.string.player_sub_preset_anime,
                  SubtitleStylePreset.BOXED to R.string.player_sub_preset_boxed,
                ).forEach { (preset, labelRes) ->
                  val matchesPreset =
                    subtitleStyle.textColor == preset.settings.textColor &&
                      subtitleStyle.bgColor == preset.settings.bgColor &&
                      subtitleStyle.bgOpacityPercent == preset.settings.bgOpacityPercent &&
                      subtitleStyle.edgeStyle == preset.settings.edgeStyle
                  FilterChip(
                    selected = matchesPreset,
                    onClick = {
                      onSubtitleStyleChange(
                        preset.settings.copy(bottomPaddingPercent = subtitleStyle.bottomPaddingPercent),
                      )
                    },
                    label = { Text(stringResource(labelRes), maxLines = 1) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        selectedLabelColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                      ),
                  )
                }
              }
              // Live preview box
              val previewSp =
                when (subtitleFontSize) {
                  SubtitleFontSize.SMALL -> 13.sp
                  SubtitleFontSize.NORMAL -> 15.5.sp
                  SubtitleFontSize.LARGE -> 18.sp
                  SubtitleFontSize.EXTRA_LARGE -> 21.sp
                }
              val previewShadow =
                when (subtitleStyle.edgeStyle) {
                  SubtitleEdgeStyle.NONE -> null
                  SubtitleEdgeStyle.DROP_SHADOW -> Shadow(Color.Black.copy(alpha = 0.92f), Offset(0f, 1.5f), 4f)
                  SubtitleEdgeStyle.OUTLINE -> Shadow(Color.Black, Offset(0f, 0f), 6f)
                }
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF39424E))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
              ) {
                val previewBgMod =
                  if (subtitleStyle.bgOpacityPercent > 0) {
                    Modifier
                      .background(
                        subtitleStyle.bgColor.toComposeColor(subtitleStyle.bgOpacityPercent),
                        RoundedCornerShape(6.dp),
                      )
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  } else {
                    Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                  }
                Text(
                  text = stringResource(R.string.player_subtitle_style_preview),
                  color = subtitleStyle.textColor.toComposeColor(),
                  style =
                    TextStyle(
                      fontSize = previewSp,
                      fontWeight = FontWeight.Bold,
                      textAlign = TextAlign.Center,
                      shadow = previewShadow,
                    ),
                  modifier = previewBgMod,
                )
              }
              TextButton(
                onClick = { showDetailedStyle = !showDetailedStyle },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text =
                    stringResource(
                      if (showDetailedStyle) R.string.player_sub_style_hide else R.string.player_sub_style_customize,
                    ),
                  style = MaterialTheme.typography.labelMedium,
                )
              }
              if (showDetailedStyle) {
              Text(
                text = stringResource(R.string.player_subtitle_text_color),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SubtitleTextColor.entries.forEach { option ->
                  val selected = subtitleStyle.textColor == option
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(option.toComposeColor())
                        .border(
                          width = if (selected) 2.5.dp else 1.dp,
                          color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                          shape = CircleShape,
                        )
                        .clickable { onSubtitleStyleChange(subtitleStyle.copy(textColor = option)) },
                  ) {
                    if (selected) {
                      Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
              Text(
                text = stringResource(R.string.player_subtitle_bg_color),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SubtitleBgColor.entries.forEach { option ->
                  val selected = subtitleStyle.bgColor == option
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(option.toComposeColor(100))
                        .border(
                          width = if (selected) 2.5.dp else 1.dp,
                          color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f),
                          shape = CircleShape,
                        )
                        .clickable { onSubtitleStyleChange(subtitleStyle.copy(bgColor = option)) },
                  ) {
                    if (selected) {
                      Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
              Text(
                text = stringResource(R.string.player_subtitle_bg_opacity, subtitleStyle.bgOpacityPercent),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Slider(
                value = subtitleStyle.bgOpacityPercent.toFloat(),
                valueRange =
                  SubtitleStyleSettings.MIN_BG_OPACITY_PERCENT.toFloat()..
                    SubtitleStyleSettings.MAX_BG_OPACITY_PERCENT.toFloat(),
                onValueChange = { raw ->
                  onSubtitleStyleChange(
                    subtitleStyle.copy(
                      bgOpacityPercent = SubtitleStyleHelper.sanitizeOpacityPercent(raw.toInt()),
                    ),
                  )
                },
              )
              Text(
                text = stringResource(R.string.player_subtitle_edge),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SubtitleEdgeStyle.entries.forEach { edgeOption ->
                  val edgeLabel =
                    when (edgeOption) {
                      SubtitleEdgeStyle.NONE -> stringResource(R.string.player_subtitle_edge_none)
                      SubtitleEdgeStyle.DROP_SHADOW -> stringResource(R.string.player_subtitle_edge_shadow)
                      SubtitleEdgeStyle.OUTLINE -> stringResource(R.string.player_subtitle_edge_outline)
                    }
                  FilterChip(
                    selected = subtitleStyle.edgeStyle == edgeOption,
                    onClick = { onSubtitleStyleChange(subtitleStyle.copy(edgeStyle = edgeOption)) },
                    label = { Text(edgeLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        selectedLabelColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                      ),
                  )
                }
              }
              Text(
                text = stringResource(R.string.player_subtitle_bottom_margin, subtitleStyle.bottomPaddingPercent),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelMedium,
              )
              Slider(
                value = subtitleStyle.bottomPaddingPercent.toFloat(),
                valueRange =
                  SubtitleStyleSettings.MIN_BOTTOM_PADDING_PERCENT.toFloat()..
                    SubtitleStyleSettings.MAX_BOTTOM_PADDING_PERCENT.toFloat(),
                onValueChange = { raw ->
                  onSubtitleStyleChange(
                    subtitleStyle.copy(
                      bottomPaddingPercent = SubtitleStyleHelper.sanitizeBottomPaddingPercent(raw.toInt()),
                    ),
                  )
                },
              )
              }
            }
          }

          item(key = "divider_dual_sub") {
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Text(
              text = stringResource(R.string.player_dual_subtitles),
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
          }
          item(key = "dual_sub_off") {
            TrackRow(
              label = stringResource(R.string.player_subtitles_off),
              selected = dualSubtitleSource == null,
              onClick = { onSelectDualSubtitle(null) },
            )
          }
          if (subtitleTracks.isNotEmpty()) {
            itemsIndexed(subtitleTracks, key = { idx, t -> "ds_${t.groupIndex}_${t.trackIndex}_$idx" }) { _, track ->
              val isSelected =
                dualSubtitleSource is DualSubtitleSource.EmbeddedTrack &&
                  dualSubtitleSource.groupIndex == track.groupIndex &&
                  dualSubtitleSource.trackIndex == track.trackIndex
              TrackRow(
                label = track.label,
                selected = isSelected,
                onClick = {
                  onSelectDualSubtitle(
                    DualSubtitleSource.EmbeddedTrack(
                      groupIndex = track.groupIndex,
                      trackIndex = track.trackIndex,
                      label = track.label,
                    ),
                  )
                },
              )
            }
          }
          item(key = "dual_sub_controls") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  onDismiss()
                  onLoadExternalDualSubtitle()
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  Icons.Default.FolderOpen,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.player_dual_sub_load_file),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (dualSubtitleSource != null) {
                Text(
                  text = stringResource(R.string.player_dual_sub_loaded, dualSubtitleSource.label),
                  color = Color(0xFFFFF4C4),
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = stringResource(R.string.player_dual_sub_position),
                  color = Color.White.copy(alpha = 0.8f),
                  style = MaterialTheme.typography.labelMedium,
                )
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = dualSubtitlePosition == DualSubtitlePosition.ABOVE_PRIMARY,
                    onClick = { onDualSubtitlePositionChange(DualSubtitlePosition.ABOVE_PRIMARY) },
                    label = { Text(stringResource(R.string.player_dual_sub_pos_above)) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        selectedLabelColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                      ),
                  )
                  FilterChip(
                    selected = dualSubtitlePosition == DualSubtitlePosition.TOP,
                    onClick = { onDualSubtitlePositionChange(DualSubtitlePosition.TOP) },
                    label = { Text(stringResource(R.string.player_dual_sub_pos_top)) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        selectedLabelColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                      ),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = stringResource(R.string.player_dual_sub_sync_label, SubtitleOffsetRewriter.formatOffsetLabel(dualSubtitleOffsetMs)),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedButton(
                    onClick = { onDualSubtitleOffsetChange((dualSubtitleOffsetMs - 500L).coerceIn(-10_000L, 10_000L)) },
                  ) {
                    Text("-0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(onClick = { onDualSubtitleOffsetChange(0L) }) {
                    Text("0", color = Color.White, style = MaterialTheme.typography.labelSmall)
                  }
                  OutlinedButton(
                    onClick = { onDualSubtitleOffsetChange((dualSubtitleOffsetMs + 500L).coerceIn(-10_000L, 10_000L)) },
                  ) {
                    Text("+0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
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

@Composable
private fun TrackRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      color = Color.White,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (selected) {
      Icon(
        imageVector = Icons.Default.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
internal fun PlayerPlaylistSheet(
  playlist: List<DownloadedItem>,
  currentItemId: String,
  playCounts: Map<String, Int> = emptyMap(),
  recentExternals: List<DownloadedItem> = emptyList(),
  onSelect: (DownloadedItem) -> Unit,
  onOpenDeviceFile: (() -> Unit)? = null,
  onClearRecentExternals: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val listState = rememberLazyListState()
  val currentIndex = playlist.indexOfFirst { it.id == currentItemId }.coerceAtLeast(0)
  LaunchedEffect(currentIndex) {
    if (playlist.isNotEmpty()) {
      listState.scrollToItem(currentIndex)
    }
  }

  val safeMarginDp = 4
  var showDetailedStyle by remember { mutableStateOf(false) }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(top = 80.dp)
          .clickable(onClick = onDismiss),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Surface(
        color = Color(0xFF1A1C20),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .clickable(enabled = false) {},
      ) {
        Column {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.player_playlist_title, playlist.size),
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
            )
            if (onOpenDeviceFile != null) {
              IconButton(
                onClick = {
                  onDismiss()
                  onOpenDeviceFile()
                },
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  Icons.Default.FolderOpen,
                  contentDescription = stringResource(R.string.player_open_device_file),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
            }
          }
          HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
          LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(playlist, key = { _, it -> it.id }) { index, entry ->
              val isActive = entry.id == currentItemId
              val isAudio = entry.mimeType.startsWith("audio/", ignoreCase = true)
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable {
                      onSelect(entry)
                      onDismiss()
                    }
                    .background(if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                  if (isActive) {
                    Icon(
                      imageVector = Icons.Default.PlayArrow,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  } else {
                    Text(
                      text = "${index + 1}",
                      color = Color.White.copy(alpha = 0.55f),
                      style = MaterialTheme.typography.labelMedium,
                    )
                  }
                }
                Icon(
                  imageVector = if (isAudio) Icons.Default.MusicNote else Icons.Default.VideoFile,
                  contentDescription = null,
                  tint = if (isActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = entry.fileName,
                  color = if (isActive) Color.White else Color.White.copy(alpha = 0.88f),
                  fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                val count = playCounts[PlayerResumePolicy.buildKey(entry.id, entry.contentUri)] ?: 0
                if (count > 1) {
                  Text(
                    text = stringResource(R.string.player_plays_count, count),
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
                if (isAudio) {
                  Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
            if (recentExternals.isNotEmpty()) {
              item(key = "recent_header") {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = stringResource(R.string.player_recent_external_title),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                  )
                  if (onClearRecentExternals != null) {
                    TextButton(onClick = onClearRecentExternals) {
                      Text(
                        text = stringResource(R.string.player_recent_clear),
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                      )
                    }
                  }
                }
              }
              itemsIndexed(recentExternals, key = { idx, it -> "recent_${it.id}_$idx" }) { _, recent ->
                val isActive = recent.id == currentItemId
                val isAudio = recent.mimeType.startsWith("audio/", ignoreCase = true)
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable {
                        onSelect(recent)
                        onDismiss()
                      }
                      .background(if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                      .padding(horizontal = 16.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = if (isAudio) Icons.Default.MusicNote else Icons.Default.VideoFile,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = recent.fileName,
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.88f),
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  val count = playCounts[PlayerResumePolicy.buildKey(recent.id, recent.contentUri)] ?: 0
                  if (count > 1) {
                    Text(
                      text = stringResource(R.string.player_plays_count, count),
                      color = Color.White.copy(alpha = 0.55f),
                      style = MaterialTheme.typography.labelSmall,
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

@Composable
internal fun PlayerSleepTimerDialog(
  remainingSeconds: Int?,
  onSelectMinutes: (Int?) -> Unit,
  onDismiss: () -> Unit,
) {
  val safeMarginDp = 4
  var showDetailedStyle by remember { mutableStateOf(false) }
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = stringResource(R.string.player_sleep_timer),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
        if (remainingSeconds != null) {
          Text(
            text = stringResource(
              R.string.player_sleep_timer_remaining,
              PlayerTimerAndTrackHelper.formatSleepTimerRemaining(remainingSeconds),
            ),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        PlayerTimerAndTrackHelper.SLEEP_TIMER_OPTIONS_MINUTES.forEach { minutes ->
          Surface(
            color = Color.White.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            onClick = {
              onSelectMinutes(minutes)
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.player_sleep_timer_minutes, minutes),
              color = Color.White,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          if (remainingSeconds != null) {
            TextButton(onClick = {
              onSelectMinutes(null)
              onDismiss()
            }) {
              Text(stringResource(R.string.player_sleep_timer_off), color = MaterialTheme.colorScheme.error)
            }
          }
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = Color.White.copy(alpha = 0.8f))
          }
        }
      }
    }
  }
}

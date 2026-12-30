package com.example.videodownloader.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.example.videodownloader.ui.common.ScrollableChipRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.R
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.HistoryDateFilter
import com.example.videodownloader.data.HistorySizeFilter
import com.example.videodownloader.data.HistorySortOrder
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.CompactSelectorPill
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.StyledDropdownMenuItem
import com.example.videodownloader.ui.common.localizedLabel

@Composable
internal fun EngineInitializingCard() {
  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = stringResource(R.string.initializing_engine),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
internal fun EngineInitErrorCard(
  message: String,
  onRetry: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.engine_init_failed),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
      Button(onClick = onRetry) {
        Text(stringResource(R.string.action_retry))
      }
    }
  }
}

@Composable
internal fun MainUrlInputField(
  urlInput: String,
  canSubmit: Boolean,
  onUrlChanged: (String) -> Unit,
  onPasteClicked: () -> Unit,
  onSubmitGo: () -> Unit,
) {
  OutlinedTextField(
    value = urlInput,
    onValueChange = onUrlChanged,
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    label = {
      Text(
        text = stringResource(R.string.label_video_link),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    placeholder = {
      Text(
        text = stringResource(R.string.placeholder_video_link),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    singleLine = true,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
    keyboardActions =
      KeyboardActions(
        onGo = {
          if (canSubmit) {
            onSubmitGo()
          }
        },
      ),
    trailingIcon = {
      Row {
        if (urlInput.isNotEmpty()) {
          IconButton(onClick = { onUrlChanged("") }) {
            Icon(Icons.Default.Clear, contentDescription = "Clear")
          }
        }
        IconButton(onClick = onPasteClicked) {
          Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
        }
      }
    },
  )
}

@Composable
internal fun UrlContextActionsSection(
  normalizedInputUrl: String,
  showPlaylistButton: Boolean,
  isLoadingPlaylist: Boolean,
  isEngineReady: Boolean,
  onOpenUrlInBrowser: (String) -> Unit,
  onLoadPlaylistClicked: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(
      onClick = { onOpenUrlInBrowser(normalizedInputUrl) },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(
        Icons.Default.Language,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.btn_open_in_browser),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (showPlaylistButton) {
      FilledTonalButton(
        onClick = onLoadPlaylistClicked,
        enabled = !isLoadingPlaylist && isEngineReady,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.PlaylistPlay,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          if (isLoadingPlaylist) {
            stringResource(R.string.btn_loading_playlist)
          } else {
            stringResource(R.string.btn_load_playlist)
          },
        )
      }
    }
  }
}

@Composable
internal fun UrlPreviewLoadingCard(
  onCancel: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Card(
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        strokeWidth = 2.dp,
        color = colors.primary,
      )
      Text(
        text = stringResource(R.string.loading_preview),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onCancel) {
        Text(stringResource(R.string.action_stop))
      }
    }
  }
}

/** Floating kawaii popup notifying the user that a pasted link is ready to download right away. */
@Composable
internal fun KawaiiReadyToDownloadPopup(
  canStartDownload: Boolean,
  onDownloadNow: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val popupShape = RoundedCornerShape(26.dp)
  Surface(
    shape = popupShape,
    shadowElevation = 12.dp,
    tonalElevation = 6.dp,
    color = colors.surface,
    border =
      BorderStroke(
        width = 1.5.dp,
        brush =
          Brush.linearGradient(
            listOf(
              colors.primary.copy(alpha = 0.65f),
              colors.tertiary.copy(alpha = 0.65f),
              colors.secondary.copy(alpha = 0.55f),
            ),
          ),
      ),
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.horizontalGradient(
              listOf(
                colors.primaryContainer.copy(alpha = 0.85f),
                colors.tertiaryContainer.copy(alpha = 0.68f),
                colors.secondaryContainer.copy(alpha = 0.55f),
              ),
            ),
          )
          .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(modifier = Modifier.size(66.dp)) {
          Image(
            painter = painterResource(R.drawable.ic_chibi_ready_tip),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .border(
                  width = 2.dp,
                  color = Color.White.copy(alpha = 0.82f),
                  shape = RoundedCornerShape(20.dp),
                ),
          )
          Text(
            text = "✨",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 0.dp, end = 0.dp),
          )
        }
        Column(
          modifier = Modifier.weight(1f).padding(end = 20.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.ready_to_download_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = stringResource(R.string.ready_to_download_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onPrimaryContainer.copy(alpha = 0.86f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (canStartDownload) {
            Spacer(modifier = Modifier.height(2.dp))
            Button(
              onClick = onDownloadNow,
              shape = RoundedCornerShape(50),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = colors.primary,
                  contentColor = colors.onPrimary,
                ),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
              modifier = Modifier.height(34.dp),
            ) {
              Text(
                text = "♡ ${stringResource(R.string.action_download)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            }
          }
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.align(Alignment.TopEnd).size(28.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = stringResource(R.string.action_close),
          tint = colors.onPrimaryContainer.copy(alpha = 0.72f),
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
internal fun UrlPreviewErrorRow(
  onRetry: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = stringResource(R.string.preview_unavailable),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onRetry) {
      Text(stringResource(R.string.btn_retry_preview))
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomNameFolderSection(
  customTitleInput: String,
  customSubfolderInput: String,
  activePreviewTitle: String?,
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  onCustomTitleChanged: (String) -> Unit,
  onCustomSubfolderChanged: (String) -> Unit,
) {
  val hasCustomNameOrFolder =
    customTitleInput.isNotBlank() || customSubfolderInput.isNotBlank()
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilterChip(
        selected = expanded || hasCustomNameOrFolder,
        onClick = { onExpandedChange(!expanded) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          val folderTag = customSubfolderInput.trim().takeIf { it.isNotEmpty() }
          val labelText =
            if (folderTag != null) {
              "${stringResource(R.string.btn_name_and_folder)}: $folderTag"
            } else {
              stringResource(R.string.btn_name_and_folder)
            }
          Text(
            text = labelText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        },
      )
    }
    AnimatedVisibility(visible = expanded) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = customTitleInput,
            onValueChange = onCustomTitleChanged,
            label = { Text(stringResource(R.string.label_custom_filename)) },
            placeholder = {
              Text(
                text = activePreviewTitle ?: stringResource(R.string.hint_custom_filename),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = customSubfolderInput,
            onValueChange = onCustomSubfolderChanged,
            label = { Text(stringResource(R.string.label_custom_subfolder)) },
            placeholder = {
              Text(
                text = stringResource(R.string.hint_custom_subfolder),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          val presets =
            listOf(
              stringResource(R.string.preset_folder_movies),
              stringResource(R.string.preset_folder_music),
              stringResource(R.string.preset_folder_courses),
            )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            presets.forEach { preset ->
              FilterChip(
                selected = customSubfolderInput.equals(preset, ignoreCase = true),
                onClick = {
                  onCustomSubfolderChanged(
                    if (customSubfolderInput.equals(preset, ignoreCase = true)) "" else preset,
                  )
                },
                label = { Text(preset) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun QualityAndModeSelectorSection(
  selectedQuality: VideoQuality,
  lastVideoQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  formatOverride: DownloadFormatOverride,
  activePreview: VideoPreviewInfo?,
  onOpenModeSheet: () -> Unit,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
) {
  var videoMenuExpanded by remember { mutableStateOf(false) }
  var audioMenuExpanded by remember { mutableStateOf(false) }

  val rememberedVideoQuality =
    lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif } ?: VideoQuality.P720
  val displayedVideoQuality =
    if (selectedQuality.isAudioOnly || selectedQuality.isGif) {
      rememberedVideoQuality
    } else {
      selectedQuality
    }
  val isVideoSelected = !selectedQuality.isAudioOnly && !selectedQuality.isGif
  val isAudioSelected = selectedQuality.isAudioOnly
  val isGifSelected = selectedQuality.isGif

  val videoShortLabel =
    if (displayedVideoQuality == VideoQuality.BEST) {
      stringResource(R.string.quality_best_short)
    } else {
      displayedVideoQuality.label
    }
  val audioApproxBytes =
    activePreview?.estimatedSizesByQuality?.get(VideoQuality.AUDIO)?.takeIf { it > 0L }

  val formatModeLabel =
    when (formatOverride) {
      DownloadFormatOverride.AUTO -> stringResource(R.string.format_mode_auto)
      DownloadFormatOverride.FORCE_GIF -> stringResource(R.string.format_mode_force_gif)
      DownloadFormatOverride.FORCE_VIDEO -> stringResource(R.string.format_mode_force_video)
      DownloadFormatOverride.FORCE_AUDIO -> stringResource(R.string.format_mode_force_audio)
      DownloadFormatOverride.FORCE_RAW -> stringResource(R.string.format_mode_force_raw)
    }

  // All 4 separated selectors on a single compact horizontal row
  ScrollableChipRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      // 1. Video quality dropdown (strictly video qualities in a vertical list)
      Box {
        CompactSelectorPill(
          leadingIcon = Icons.Default.Videocam,
          label = videoShortLabel,
          showChevron = true,
          expanded = videoMenuExpanded,
          selected = isVideoSelected,
          horizontalPadding = 8.dp,
          onClick = { videoMenuExpanded = true },
        )
        DropdownMenu(
          expanded = videoMenuExpanded,
          onDismissRequest = { videoMenuExpanded = false },
          shape = AppDropdownShape,
        ) {
          VideoQuality.entries
            .filterNot { it.isAudioOnly || it.isGif }
            .forEach { quality ->
              val isCurrent = isVideoSelected && quality == displayedVideoQuality
              val approx = activePreview?.estimatedSizesByQuality?.get(quality)?.takeIf { it > 0L }
              DropdownMenuItem(
                text = {
                  Row(
                    modifier = Modifier.widthIn(min = 196.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = quality.localizedLabel(),
                      fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                      color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    if (approx != null) {
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "~${formatFileSize(approx)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                  }
                },
                leadingIcon = {
                  if (isCurrent) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  } else {
                    Spacer(modifier = Modifier.size(18.dp))
                  }
                },
                onClick = {
                  videoMenuExpanded = false
                  onQualitySelected(quality)
                },
              )
            }
        }
      }

      // 2. Audio format dropdown (strictly audio formats in a vertical list)
      Box {
        CompactSelectorPill(
          leadingIcon = Icons.Default.AudioFile,
          label = selectedAudioFormat.label,
          showChevron = true,
          expanded = audioMenuExpanded,
          selected = isAudioSelected,
          horizontalPadding = 8.dp,
          onClick = { audioMenuExpanded = true },
        )
        DropdownMenu(
          expanded = audioMenuExpanded,
          onDismissRequest = { audioMenuExpanded = false },
          shape = AppDropdownShape,
        ) {
          AudioFormat.entries.forEach { format ->
            val isCurrent = isAudioSelected && selectedAudioFormat == format
            DropdownMenuItem(
              text = {
                Row(
                  modifier = Modifier.widthIn(min = 216.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = format.label,
                      fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                      color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = stringResource(audioFormatHintRes(format)),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (audioApproxBytes != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "~${formatFileSize(audioApproxBytes)}",
                      style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                      color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              },
              leadingIcon = {
                if (isCurrent) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                } else {
                  Spacer(modifier = Modifier.size(18.dp))
                }
              },
              onClick = {
                audioMenuExpanded = false
                onQualitySelected(VideoQuality.AUDIO)
                onAudioFormatSelected(format)
              },
            )
          }
        }
      }

      // 3. GIF quick toggle
      CompactSelectorPill(
        leadingIcon = Icons.Default.GifBox,
        label = stringResource(R.string.format_sheet_tab_gif),
        showChevron = false,
        selected = isGifSelected,
        horizontalPadding = 8.dp,
        onClick = {
          if (!isGifSelected) onQualitySelected(VideoQuality.GIF)
        },
      )

      // 4. Download mode selector inline in the same row
      CompactSelectorPill(
        label = stringResource(R.string.format_mode_chip, formatModeLabel),
        showChevron = true,
        selected = formatOverride != DownloadFormatOverride.AUTO,
        horizontalPadding = 8.dp,
        onClick = onOpenModeSheet,
      )
  }
}

@Composable
internal fun EstimatedDownloadSizeLabel(
  selectedQuality: VideoQuality,
  activePreview: VideoPreviewInfo?,
  modifier: Modifier = Modifier,
) {
  val selectedApproxBytes =
    activePreview?.estimatedSizesByQuality?.get(selectedQuality)?.takeIf { it > 0L }
      ?: return
  Text(
    text =
      stringResource(
        R.string.estimated_download_size,
        selectedQuality.localizedLabel(),
        formatFileSize(selectedApproxBytes),
      ),
    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier.padding(start = 2.dp),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioVideoOptionsSection(
  selectedQuality: VideoQuality,
  selectedAudioLanguage: MediaLanguagePreference,
  selectedSubtitleLanguage: MediaLanguagePreference,
  includeSubtitles: Boolean,
  isCutSectionEnabled: Boolean,
  audioLangExpanded: Boolean,
  subLangExpanded: Boolean,
  onAudioLangExpandedChange: (Boolean) -> Unit,
  onSubLangExpandedChange: (Boolean) -> Unit,
  onAudioLanguageSelected: (MediaLanguagePreference) -> Unit,
  onSubtitleLanguageSelected: (MediaLanguagePreference) -> Unit,
  onIncludeSubtitlesChanged: (Boolean) -> Unit,
  onCutSectionEnabledChanged: (Boolean) -> Unit,
) {
  if (selectedQuality.isAudioOnly) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      Box {
        ExpandableToggleChip(
          label = stringResource(R.string.audio_lang_chip_label, selectedAudioLanguage.localizedLabel()),
          selected = selectedAudioLanguage != MediaLanguagePreference.AUTO,
          expanded = audioLangExpanded,
          onClick = {
            onSubLangExpandedChange(false)
            onAudioLangExpandedChange(true)
          },
          contentDescription =
            if (audioLangExpanded) "Hide audio track options" else "Show audio track options",
        )
        DropdownMenu(
          expanded = audioLangExpanded,
          onDismissRequest = { onAudioLangExpandedChange(false) },
          shape = AppDropdownShape,
        ) {
          MediaLanguagePreference.entries.forEach { lang ->
            StyledDropdownMenuItem(
              label = lang.localizedLabel(),
              selected = selectedAudioLanguage == lang,
              minContentWidth = 148.dp,
              onClick = {
                onAudioLangExpandedChange(false)
                onAudioLanguageSelected(lang)
              },
            )
          }
        }
      }
      CompactSelectorPill(
        leadingIcon = Icons.Default.ContentCut,
        label = stringResource(R.string.label_cut_fragment),
        selected = isCutSectionEnabled,
        onClick = { onCutSectionEnabledChanged(!isCutSectionEnabled) },
      )
    }
  } else if (selectedQuality.isGif) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CompactSelectorPill(
        leadingIcon = Icons.Default.ContentCut,
        label = stringResource(R.string.label_cut_fragment),
        selected = isCutSectionEnabled,
        onClick = { onCutSectionEnabledChanged(!isCutSectionEnabled) },
      )
    }
  } else {
    val subChipLabel =
      if (includeSubtitles) {
        stringResource(R.string.sub_lang_chip_label, selectedSubtitleLanguage.localizedLabel())
      } else {
        stringResource(R.string.sub_lang_chip_label, stringResource(R.string.sub_off_label))
      }
    ScrollableChipRow {
      Box {
        CompactSelectorPill(
          label = subChipLabel,
          selected = includeSubtitles,
          showChevron = true,
          expanded = subLangExpanded,
          onClick = {
            onAudioLangExpandedChange(false)
            onSubLangExpandedChange(true)
          },
        )
        DropdownMenu(
          expanded = subLangExpanded,
          onDismissRequest = { onSubLangExpandedChange(false) },
          shape = AppDropdownShape,
        ) {
          StyledDropdownMenuItem(
            label = stringResource(R.string.sub_off_label),
            selected = !includeSubtitles,
            minContentWidth = 148.dp,
            onClick = {
              onIncludeSubtitlesChanged(false)
              onSubLangExpandedChange(false)
            },
          )
          HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
          MediaLanguagePreference.entries.forEach { lang ->
            StyledDropdownMenuItem(
              label = lang.localizedLabel(),
              selected = includeSubtitles && selectedSubtitleLanguage == lang,
              minContentWidth = 148.dp,
              onClick = {
                onIncludeSubtitlesChanged(true)
                onSubtitleLanguageSelected(lang)
                onSubLangExpandedChange(false)
              },
            )
          }
        }
      }
      Box {
        ExpandableToggleChip(
          label = stringResource(R.string.audio_lang_chip_label, selectedAudioLanguage.localizedLabel()),
          selected = selectedAudioLanguage != MediaLanguagePreference.AUTO,
          expanded = audioLangExpanded,
          onClick = {
            onSubLangExpandedChange(false)
            onAudioLangExpandedChange(true)
          },
          contentDescription =
            if (audioLangExpanded) "Hide audio track options" else "Show audio track options",
        )
        DropdownMenu(
          expanded = audioLangExpanded,
          onDismissRequest = { onAudioLangExpandedChange(false) },
          shape = AppDropdownShape,
        ) {
          MediaLanguagePreference.entries.forEach { lang ->
            StyledDropdownMenuItem(
              label = lang.localizedLabel(),
              selected = selectedAudioLanguage == lang,
              minContentWidth = 148.dp,
              onClick = {
                onAudioLangExpandedChange(false)
                onAudioLanguageSelected(lang)
              },
            )
          }
        }
      }
      CompactSelectorPill(
        leadingIcon = Icons.Default.ContentCut,
        label = stringResource(R.string.label_cut_fragment),
        selected = isCutSectionEnabled,
        onClick = { onCutSectionEnabledChanged(!isCutSectionEnabled) },
      )
    }
  }
}

@Composable
internal fun DownloadActionButtonsSection(
  isDownloading: Boolean,
  isPaused: Boolean,
  urlInput: String,
  isEngineReady: Boolean,
  onDownloadClicked: () -> Unit,
  onPauseClicked: () -> Unit,
  onCancelClicked: () -> Unit,
  onResumeClicked: () -> Unit,
  onCancelPausedClicked: () -> Unit,
) {
  when {
    isDownloading -> {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onDownloadClicked,
          enabled = urlInput.isNotBlank() && isEngineReady,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_add_to_queue))
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = onPauseClicked,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Pause, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_pause))
          }
          Button(
            onClick = onCancelClicked,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Stop, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_cancel))
          }
        }
      }
    }
    isPaused -> {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (urlInput.isNotBlank()) {
          OutlinedButton(
            onClick = onDownloadClicked,
            enabled = isEngineReady,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_add_to_queue))
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onResumeClicked,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_resume))
          }
          Button(
            onClick = onCancelPausedClicked,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Stop, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_cancel))
          }
        }
      }
    }
    else -> {
      Button(
        onClick = onDownloadClicked,
        enabled = urlInput.isNotBlank() && isEngineReady,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Default.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_download))
      }
    }
  }
}

@Composable
internal fun PlaylistLoadingCard(
  onCancel: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = stringResource(R.string.loading_playlist_items),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onCancel) {
        Text(stringResource(R.string.action_cancel))
      }
    }
  }
}

@Composable
internal fun DownloadProgressCard(
  state: MainUiState,
) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (state.isDownloading || state.isPaused) {
        val displayTask = state.activeTask ?: state.pausedTask?.task
        displayTask?.let { task ->
          val rangeTag = task.options.timeRange?.let { " • ${it.displayLabel()}" }.orEmpty()
          val sponsorTag = if (task.options.removeSponsors) " • SponsorBlock" else ""
          Text(
            text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag • ${task.options.customTitle ?: task.options.url}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        LinearProgressIndicator(
          progress = { state.progressPercent / 100f },
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.isPaused) {
          Text(
            text = stringResource(R.string.progress_paused_percent, state.progressPercent.toInt()),
            style = MaterialTheme.typography.labelLarge,
          )
        } else {
          val etaFormatted = formatEta(state.etaSeconds)
          val etaText =
            if (etaFormatted.isNotEmpty()) {
              stringResource(R.string.eta_left_suffix, etaFormatted)
            } else {
              ""
            }
          Text(
            text =
              stringResource(
                R.string.progress_percent_eta,
                state.progressPercent.toInt(),
                etaText,
              ),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
      if (!state.statusMessage.isNullOrBlank()) {
        Text(
          text = state.statusMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownloadErrorCard(
  errorMessage: String,
  canRetryLastFailed: Boolean,
  lastFailedUrl: String?,
  onRetryLastFailed: () -> Unit,
  onRetryWithOverride: (DownloadFormatOverride) -> Unit,
  onOpenUrlInBrowser: (String) -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = errorMessage,
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
      )
      if (canRetryLastFailed) {
        Button(
          onClick = onRetryLastFailed,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_retry_download))
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(onClick = { onRetryWithOverride(DownloadFormatOverride.FORCE_GIF) }) {
            Text(stringResource(R.string.retry_as_gif), maxLines = 1, softWrap = false)
          }
          OutlinedButton(onClick = { onRetryWithOverride(DownloadFormatOverride.FORCE_VIDEO) }) {
            Text(stringResource(R.string.retry_as_video), maxLines = 1, softWrap = false)
          }
          OutlinedButton(onClick = { onRetryWithOverride(DownloadFormatOverride.FORCE_RAW) }) {
            Text(stringResource(R.string.retry_direct_raw), maxLines = 1, softWrap = false)
          }
        }
      }
      lastFailedUrl?.let { failedUrl ->
        FilledTonalButton(
          onClick = { onOpenUrlInBrowser(failedUrl) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            Icons.Default.Language,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.btn_open_in_browser_detect_video),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun HistoryMultiSelectBar(
  selectedCount: Int,
  onClearSelection: () -> Unit,
  onToggleSelectAll: () -> Unit,
  onShareSelected: () -> Unit,
  onMoveSelected: () -> Unit,
  onDeleteSelected: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      IconButton(
        onClick = onClearSelection,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
      }
      Text(
        text = stringResource(R.string.multiselect_count, selectedCount),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onToggleSelectAll,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.multiselect_select_all))
      }
      IconButton(
        onClick = onShareSelected,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
      }
      IconButton(
        onClick = onMoveSelected,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(Icons.Default.Folder, contentDescription = stringResource(R.string.multiselect_move))
      }
      IconButton(
        onClick = onDeleteSelected,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          Icons.Default.Delete,
          contentDescription = stringResource(R.string.action_delete),
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
internal fun HistoryHeaderBar(
  totalCount: Int,
  showSearchBox: Boolean,
  hasActiveHistorySortOrFilter: Boolean,
  historyFilter: HistoryMediaFilter,
  historySortOrder: HistorySortOrder,
  historySizeFilter: HistorySizeFilter,
  historyDateFilter: HistoryDateFilter,
  historyFolderFilter: String?,
  availableFolders: List<String>,
  onHistoryFilterSelected: (HistoryMediaFilter) -> Unit,
  onToggleSearch: () -> Unit,
  onHistorySortOrderSelected: (HistorySortOrder) -> Unit,
  onHistorySizeFilterSelected: (HistorySizeFilter) -> Unit,
  onHistoryDateFilterSelected: (HistoryDateFilter) -> Unit,
  onHistoryFolderFilterSelected: (String?) -> Unit,
  onResetHistorySortAndFilters: () -> Unit,
  onClearHistory: () -> Unit,
) {
  var showSortMenu by remember { mutableStateOf(false) }
  val hasAnyActiveFilter = hasActiveHistorySortOrFilter || historyFilter != HistoryMediaFilter.ALL
  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = stringResource(R.string.downloaded_files_header, totalCount),
      style = MaterialTheme.typography.titleMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    IconButton(
      onClick = onToggleSearch,
      modifier = Modifier.size(36.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Search,
        contentDescription = stringResource(R.string.search_history_hint),
        tint =
          if (showSearchBox) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        modifier = Modifier.size(20.dp),
      )
    }
    Box {
      IconButton(
        onClick = { showSortMenu = true },
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Sort,
          contentDescription = stringResource(R.string.history_sort_filter),
          tint =
            if (hasAnyActiveFilter) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          modifier = Modifier.size(20.dp),
        )
      }
      DropdownMenu(
        expanded = showSortMenu,
        onDismissRequest = { showSortMenu = false },
        shape = AppDropdownShape,
      ) {
        DropdownMenuItem(
          text = {
            Text(
              stringResource(R.string.history_filter_type),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          },
          onClick = {},
          enabled = false,
        )
        HistoryMediaFilter.entries.forEach { filter ->
          DropdownMenuItem(
            text = { Text(filter.localizedLabel()) },
            trailingIcon = {
              if (historyFilter == filter) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            },
            onClick = {
              onHistoryFilterSelected(filter)
              showSortMenu = false
            },
          )
        }
        HorizontalDivider()
        DropdownMenuItem(
          text = {
            Text(
              stringResource(R.string.history_sort_section),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          },
          onClick = {},
          enabled = false,
        )
        listOf(
          HistorySortOrder.NEWEST to R.string.history_sort_newest,
          HistorySortOrder.OLDEST to R.string.history_sort_oldest,
          HistorySortOrder.LARGEST to R.string.history_sort_largest,
          HistorySortOrder.NAME to R.string.history_sort_name,
        ).forEach { (order, labelRes) ->
          DropdownMenuItem(
            text = { Text(stringResource(labelRes)) },
            trailingIcon = {
              if (historySortOrder == order) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            },
            onClick = {
              onHistorySortOrderSelected(order)
              showSortMenu = false
            },
          )
        }
        HorizontalDivider()
        DropdownMenuItem(
          text = {
            Text(
              stringResource(R.string.history_filter_size),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          },
          onClick = {},
          enabled = false,
        )
        listOf(
          HistorySizeFilter.ANY to R.string.history_filter_size_any,
          HistorySizeFilter.OVER_50_MB to R.string.history_filter_size_50,
          HistorySizeFilter.OVER_200_MB to R.string.history_filter_size_200,
        ).forEach { (filter, labelRes) ->
          DropdownMenuItem(
            text = { Text(stringResource(labelRes)) },
            trailingIcon = {
              if (historySizeFilter == filter) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            },
            onClick = {
              onHistorySizeFilterSelected(filter)
              showSortMenu = false
            },
          )
        }
        HorizontalDivider()
        DropdownMenuItem(
          text = {
            Text(
              stringResource(R.string.history_filter_date),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          },
          onClick = {},
          enabled = false,
        )
        listOf(
          HistoryDateFilter.ANY to R.string.history_filter_date_any,
          HistoryDateFilter.LAST_7_DAYS to R.string.history_filter_date_7d,
          HistoryDateFilter.OLDER_THAN_30_DAYS to R.string.history_filter_date_30d,
        ).forEach { (filter, labelRes) ->
          DropdownMenuItem(
            text = { Text(stringResource(labelRes)) },
            trailingIcon = {
              if (historyDateFilter == filter) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            },
            onClick = {
              onHistoryDateFilterSelected(filter)
              showSortMenu = false
            },
          )
        }
        if (availableFolders.size > 1) {
          HorizontalDivider()
          DropdownMenuItem(
            text = {
              Text(
                stringResource(R.string.history_filter_folder),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            },
            onClick = {},
            enabled = false,
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.history_filter_folder_all)) },
            trailingIcon = {
              if (historyFolderFilter.isNullOrBlank()) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            },
            onClick = {
              onHistoryFolderFilterSelected(null)
              showSortMenu = false
            },
          )
          availableFolders.forEach { folder ->
            DropdownMenuItem(
              text = {
                Text(
                  folder.trimEnd('/').substringAfterLast('/'),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              trailingIcon = {
                if (historyFolderFilter.equals(folder, ignoreCase = true)) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                }
              },
              onClick = {
                onHistoryFolderFilterSelected(folder)
                showSortMenu = false
              },
            )
          }
        }
        if (hasAnyActiveFilter) {
          HorizontalDivider()
          DropdownMenuItem(
            text = {
              Text(
                stringResource(R.string.history_reset_filters),
                color = MaterialTheme.colorScheme.primary,
              )
            },
            onClick = {
              onHistoryFilterSelected(HistoryMediaFilter.ALL)
              onResetHistorySortAndFilters()
              showSortMenu = false
            },
          )
        }
      }
    }
    IconButton(
      onClick = onClearHistory,
      modifier = Modifier.size(36.dp),
    ) {
      Icon(
        imageVector = Icons.Default.DeleteSweep,
        contentDescription = stringResource(R.string.clear_history),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
internal fun HistoryFilterAndSearchSection(
  historySearchQuery: String,
  showSearchBox: Boolean,
  onHistorySearchQueryChanged: (String) -> Unit,
  onClearOrCollapseSearch: () -> Unit,
  onSearchImeDone: () -> Unit,
) {
  AnimatedVisibility(visible = showSearchBox) {
      OutlinedTextField(
        value = historySearchQuery,
        onValueChange = onHistorySearchQueryChanged,
        placeholder = {
          Text(
            text = stringResource(R.string.search_history_hint),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
        trailingIcon = {
          IconButton(onClick = onClearOrCollapseSearch) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.action_clear),
              modifier = Modifier.size(18.dp),
            )
          }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchImeDone() }),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
  }
}

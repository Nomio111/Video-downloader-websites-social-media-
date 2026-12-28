package com.example.videodownloader.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

internal enum class FormatSheetTab {
  VIDEO,
  AUDIO,
  GIF,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FormatQualitySheet(
  selectedQuality: VideoQuality,
  lastVideoQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  formatOverride: DownloadFormatOverride,
  activePreview: VideoPreviewInfo?,
  closeOnModeSelect: Boolean,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onFormatOverrideSelected: (DownloadFormatOverride) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    FormatQualitySheetContent(
      selectedQuality = selectedQuality,
      lastVideoQuality = lastVideoQuality,
      selectedAudioFormat = selectedAudioFormat,
      formatOverride = formatOverride,
      activePreview = activePreview,
      closeOnModeSelect = closeOnModeSelect,
      onQualitySelected = onQualitySelected,
      onAudioFormatSelected = onAudioFormatSelected,
      onFormatOverrideSelected = onFormatOverrideSelected,
      onDismiss = onDismiss,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FormatQualitySheetContent(
  selectedQuality: VideoQuality,
  lastVideoQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  formatOverride: DownloadFormatOverride,
  activePreview: VideoPreviewInfo?,
  closeOnModeSelect: Boolean,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onFormatOverrideSelected: (DownloadFormatOverride) -> Unit,
  onDismiss: () -> Unit,
  initialTab: FormatSheetTab? = null,
) {
  var activeTab by remember(initialTab) {
    mutableStateOf(
      initialTab
        ?: when {
          selectedQuality.isAudioOnly -> FormatSheetTab.AUDIO
          selectedQuality.isGif -> FormatSheetTab.GIF
          else -> FormatSheetTab.VIDEO
        },
    )
  }
  val activeVideoQuality =
    if (selectedQuality.isAudioOnly || selectedQuality.isGif) {
      lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif } ?: VideoQuality.P720
    } else {
      selectedQuality
    }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = stringResource(R.string.format_sheet_title),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    // Segmented 3-tab switcher: Video / Audio / GIF
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FormatSheetSegmentTab(
          label = stringResource(R.string.format_sheet_tab_video),
          icon = Icons.Default.Videocam,
          selected = activeTab == FormatSheetTab.VIDEO,
          onClick = { activeTab = FormatSheetTab.VIDEO },
          modifier = Modifier.weight(1f),
        )
        FormatSheetSegmentTab(
          label = stringResource(R.string.format_sheet_tab_audio),
          icon = Icons.Default.AudioFile,
          selected = activeTab == FormatSheetTab.AUDIO,
          onClick = { activeTab = FormatSheetTab.AUDIO },
          modifier = Modifier.weight(1f),
        )
        FormatSheetSegmentTab(
          label = stringResource(R.string.format_sheet_tab_gif),
          icon = Icons.Default.GifBox,
          selected = activeTab == FormatSheetTab.GIF,
          onClick = { activeTab = FormatSheetTab.GIF },
          modifier = Modifier.weight(1f),
        )
      }
    }

    when (activeTab) {
      FormatSheetTab.VIDEO -> {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          VideoQuality.entries
            .filterNot { it.isAudioOnly || it.isGif }
            .forEach { quality ->
              val approxBytes = activePreview?.estimatedSizesByQuality?.get(quality)
              FormatSheetOptionRow(
                title = quality.localizedLabel(),
                subtitle = null,
                trailingSize = approxBytes?.takeIf { it > 0L }?.let { "~${formatFileSize(it)}" },
                selected = !selectedQuality.isAudioOnly && !selectedQuality.isGif && quality == activeVideoQuality,
                onClick = {
                  onQualitySelected(quality)
                  onDismiss()
                },
              )
            }
        }
      }

      FormatSheetTab.AUDIO -> {
        val audioApproxBytes =
          activePreview?.estimatedSizesByQuality?.get(VideoQuality.AUDIO)?.takeIf { it > 0L }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          AudioFormat.entries.forEach { format ->
            val hintRes =
              when (format) {
                AudioFormat.M4A -> R.string.format_sheet_audio_hint_m4a
                AudioFormat.MP3 -> R.string.format_sheet_audio_hint_mp3
                AudioFormat.OPUS -> R.string.format_sheet_audio_hint_opus
                AudioFormat.FLAC -> R.string.format_sheet_audio_hint_flac
              }
            FormatSheetOptionRow(
              title = format.label,
              subtitle = stringResource(hintRes),
              trailingSize = audioApproxBytes?.let { "~${formatFileSize(it)}" },
              selected = selectedQuality.isAudioOnly && selectedAudioFormat == format,
              onClick = {
                onQualitySelected(VideoQuality.AUDIO)
                onAudioFormatSelected(format)
                onDismiss()
              },
            )
          }
        }
      }

      FormatSheetTab.GIF -> {
        val gifApproxBytes =
          activePreview?.estimatedSizesByQuality?.get(VideoQuality.GIF)?.takeIf { it > 0L }
        FormatSheetOptionRow(
          title = VideoQuality.GIF.localizedLabel(),
          subtitle = stringResource(R.string.format_sheet_gif_hint),
          trailingSize = gifApproxBytes?.let { "~${formatFileSize(it)}" },
          selected = selectedQuality.isGif,
          onClick = {
            onQualitySelected(VideoQuality.GIF)
            onDismiss()
          },
        )
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = stringResource(R.string.format_sheet_mode_section),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          DownloadFormatOverride.AUTO to R.string.format_mode_auto,
          DownloadFormatOverride.FORCE_VIDEO to R.string.format_mode_force_video,
          DownloadFormatOverride.FORCE_AUDIO to R.string.format_mode_force_audio,
          DownloadFormatOverride.FORCE_GIF to R.string.format_mode_force_gif,
          DownloadFormatOverride.FORCE_RAW to R.string.format_mode_force_raw,
        ).forEach { (override, labelRes) ->
          FilterChip(
            selected = formatOverride == override,
            onClick = {
              onFormatOverrideSelected(override)
              if (closeOnModeSelect) onDismiss()
            },
            label = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(2.dp))
  }
}

@Composable
private fun FormatSheetSegmentTab(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    shape = RoundedCornerShape(12.dp),
    shadowElevation = if (selected) 1.dp else 0.dp,
    onClick = onClick,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun FormatSheetOptionRow(
  title: String,
  subtitle: String?,
  trailingSize: String?,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val bgColor =
    if (selected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    }
  val borderColor =
    if (selected) {
      MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
      MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }
  Surface(
    color = bgColor,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (!trailingSize.isNullOrBlank()) {
        Text(
          text = trailingSize,
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

private val previewSampleInfo =
  VideoPreviewInfo(
    sourceUrl = "https://example.com/video",
    title = "Sample Video",
    estimatedSizesByQuality =
      mapOf(
        VideoQuality.BEST to 358_000_000L,
        VideoQuality.P1080 to 155_000_000L,
        VideoQuality.P720 to 79_000_000L,
        VideoQuality.P480 to 40_000_000L,
        VideoQuality.P360 to 22_000_000L,
        VideoQuality.AUDIO to 6_400_000L,
        VideoQuality.GIF to 9_200_000L,
      ),
  )

@Preview(name = "Format Sheet Video (Light)", showBackground = true, widthDp = 390)
@Composable
fun FormatQualitySheetVideoLightPreview() {
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(modifier = Modifier.padding(top = 18.dp)) {
        FormatQualitySheetContent(
          selectedQuality = VideoQuality.P720,
          lastVideoQuality = VideoQuality.P720,
          selectedAudioFormat = AudioFormat.M4A,
          formatOverride = DownloadFormatOverride.AUTO,
          activePreview = previewSampleInfo,
          closeOnModeSelect = false,
          onQualitySelected = {},
          onAudioFormatSelected = {},
          onFormatOverrideSelected = {},
          onDismiss = {},
          initialTab = FormatSheetTab.VIDEO,
        )
      }
    }
  }
}

@Preview(name = "Format Sheet Audio (Dark)", showBackground = true, widthDp = 390, backgroundColor = 0xFF141218)
@Composable
fun FormatQualitySheetAudioDarkPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(modifier = Modifier.padding(top = 18.dp)) {
        FormatQualitySheetContent(
          selectedQuality = VideoQuality.AUDIO,
          lastVideoQuality = VideoQuality.P1080,
          selectedAudioFormat = AudioFormat.OPUS,
          formatOverride = DownloadFormatOverride.AUTO,
          activePreview = previewSampleInfo,
          closeOnModeSelect = false,
          onQualitySelected = {},
          onAudioFormatSelected = {},
          onFormatOverrideSelected = {},
          onDismiss = {},
          initialTab = FormatSheetTab.AUDIO,
        )
      }
    }
  }
}

package com.example.videodownloader.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/** Video-only bottom sheet: strictly video qualities with estimated sizes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoQualitySheet(
  selectedQuality: VideoQuality,
  lastVideoQuality: VideoQuality,
  activePreview: VideoPreviewInfo?,
  onQualitySelected: (VideoQuality) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    VideoQualitySheetContent(
      selectedQuality = selectedQuality,
      lastVideoQuality = lastVideoQuality,
      activePreview = activePreview,
      onQualitySelected = onQualitySelected,
      onDismiss = onDismiss,
    )
  }
}

/** Audio-only bottom sheet: strictly audio formats with hints and estimated size. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioFormatSheet(
  selectedAudioFormat: AudioFormat,
  isAudioSelected: Boolean,
  activePreview: VideoPreviewInfo?,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    AudioFormatSheetContent(
      selectedAudioFormat = selectedAudioFormat,
      isAudioSelected = isAudioSelected,
      activePreview = activePreview,
      onAudioFormatSelected = onAudioFormatSelected,
      onDismiss = onDismiss,
    )
  }
}

/** Separate bottom sheet strictly for manual download mode override (Auto / Force / Direct). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadModeSheet(
  formatOverride: DownloadFormatOverride,
  onFormatOverrideSelected: (DownloadFormatOverride) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    DownloadModeSheetContent(
      formatOverride = formatOverride,
      onFormatOverrideSelected = onFormatOverrideSelected,
      onDismiss = onDismiss,
    )
  }
}

@Composable
internal fun VideoQualitySheetContent(
  selectedQuality: VideoQuality,
  lastVideoQuality: VideoQuality,
  activePreview: VideoPreviewInfo?,
  onQualitySelected: (VideoQuality) -> Unit,
  onDismiss: () -> Unit,
) {
  val activeVideoQuality =
    if (selectedQuality.isAudioOnly || selectedQuality.isGif) {
      lastVideoQuality.takeUnless { it.isAudioOnly || it.isGif } ?: VideoQuality.P720
    } else {
      selectedQuality
    }
  val isVideoActive = !selectedQuality.isAudioOnly && !selectedQuality.isGif

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 4.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Videocam,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = stringResource(R.string.quality_section_label),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      VideoQuality.entries
        .filterNot { it.isAudioOnly || it.isGif }
        .forEach { quality ->
          val approxBytes = activePreview?.estimatedSizesByQuality?.get(quality)
          FormatSheetOptionRow(
            title = quality.localizedLabel(),
            subtitle = null,
            trailingSize = approxBytes?.takeIf { it > 0L }?.let { "~${formatFileSize(it)}" },
            selected = isVideoActive && quality == activeVideoQuality,
            onClick = {
              onQualitySelected(quality)
              onDismiss()
            },
          )
        }
    }
    Spacer(modifier = Modifier.height(2.dp))
  }
}

@Composable
internal fun AudioFormatSheetContent(
  selectedAudioFormat: AudioFormat,
  isAudioSelected: Boolean,
  activePreview: VideoPreviewInfo?,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onDismiss: () -> Unit,
) {
  val audioApproxBytes =
    activePreview?.estimatedSizesByQuality?.get(VideoQuality.AUDIO)?.takeIf { it > 0L }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 4.dp),
    ) {
      Icon(
        imageVector = Icons.Default.AudioFile,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = stringResource(R.string.audio_format_section_label),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      AudioFormat.entries.forEach { format ->
        FormatSheetOptionRow(
          title = format.label,
          subtitle = stringResource(audioFormatHintRes(format)),
          trailingSize = audioApproxBytes?.let { "~${formatFileSize(it)}" },
          selected = isAudioSelected && selectedAudioFormat == format,
          onClick = {
            onAudioFormatSelected(format)
            onDismiss()
          },
        )
      }
    }
    Spacer(modifier = Modifier.height(2.dp))
  }
}

@Composable
internal fun DownloadModeSheetContent(
  formatOverride: DownloadFormatOverride,
  onFormatOverrideSelected: (DownloadFormatOverride) -> Unit,
  onDismiss: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = stringResource(R.string.format_sheet_mode_section),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      listOf(
        Triple(DownloadFormatOverride.AUTO, R.string.format_mode_auto, R.string.format_mode_desc_auto),
        Triple(DownloadFormatOverride.FORCE_VIDEO, R.string.format_mode_force_video, R.string.format_mode_desc_video),
        Triple(DownloadFormatOverride.FORCE_AUDIO, R.string.format_mode_force_audio, R.string.format_mode_desc_audio),
        Triple(DownloadFormatOverride.FORCE_GIF, R.string.format_mode_force_gif, R.string.format_mode_desc_gif),
        Triple(DownloadFormatOverride.FORCE_RAW, R.string.format_mode_force_raw, R.string.format_mode_desc_raw),
      ).forEach { (override, labelRes, descRes) ->
        FormatSheetOptionRow(
          title = stringResource(labelRes),
          subtitle = stringResource(descRes),
          trailingSize = null,
          selected = formatOverride == override,
          onClick = {
            onFormatOverrideSelected(override)
            onDismiss()
          },
        )
      }
    }
    Spacer(modifier = Modifier.height(2.dp))
  }
}

internal fun audioFormatHintRes(format: AudioFormat): Int =
  when (format) {
    AudioFormat.M4A -> R.string.format_sheet_audio_hint_m4a
    AudioFormat.MP3 -> R.string.format_sheet_audio_hint_mp3
    AudioFormat.OPUS -> R.string.format_sheet_audio_hint_opus
    AudioFormat.FLAC -> R.string.format_sheet_audio_hint_flac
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

@Preview(name = "Separated Cards — Video Active (Light)", showBackground = true, widthDp = 390)
@Composable
fun SeparatedVideoActiveLightPreview() {
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
      Column(modifier = Modifier.padding(16.dp)) {
        QualityAndModeSelectorSection(
          selectedQuality = VideoQuality.P720,
          lastVideoQuality = VideoQuality.P720,
          selectedAudioFormat = AudioFormat.M4A,
          formatOverride = DownloadFormatOverride.AUTO,
          activePreview = previewSampleInfo,
          onOpenModeSheet = {},
          onQualitySelected = {},
          onAudioFormatSelected = {},
        )
      }
    }
  }
}

@Preview(name = "Separated Cards — Audio Active (Dark)", showBackground = true, widthDp = 390, backgroundColor = 0xFF141218)
@Composable
fun SeparatedAudioActiveDarkPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
      Column(modifier = Modifier.padding(16.dp)) {
        QualityAndModeSelectorSection(
          selectedQuality = VideoQuality.AUDIO,
          lastVideoQuality = VideoQuality.P1080,
          selectedAudioFormat = AudioFormat.OPUS,
          formatOverride = DownloadFormatOverride.AUTO,
          activePreview = previewSampleInfo,
          onOpenModeSheet = {},
          onQualitySelected = {},
          onAudioFormatSelected = {},
        )
      }
    }
  }
}

@Preview(name = "Video Quality Sheet Only (Light)", showBackground = true, widthDp = 390)
@Composable
fun VideoQualitySheetOnlyLightPreview() {
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(modifier = Modifier.padding(top = 18.dp)) {
        VideoQualitySheetContent(
          selectedQuality = VideoQuality.P720,
          lastVideoQuality = VideoQuality.P720,
          activePreview = previewSampleInfo,
          onQualitySelected = {},
          onDismiss = {},
        )
      }
    }
  }
}

@Preview(name = "Audio Format Sheet Only (Dark)", showBackground = true, widthDp = 390, backgroundColor = 0xFF141218)
@Composable
fun AudioFormatSheetOnlyDarkPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(modifier = Modifier.padding(top = 18.dp)) {
        AudioFormatSheetContent(
          selectedAudioFormat = AudioFormat.OPUS,
          isAudioSelected = true,
          activePreview = previewSampleInfo,
          onAudioFormatSelected = {},
          onDismiss = {},
        )
      }
    }
  }
}

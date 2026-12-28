package com.example.videodownloader.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import kotlinx.coroutines.delay

/** Live "Stats for nerds" dialog displaying format, codec, HW/SW decoder, buffer, and dropped frames. */
@Composable
internal fun PlayerMediaStatsDialog(
  onReadStats: () -> PlayerMediaStats,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var stats by remember { mutableStateOf(onReadStats()) }

  LaunchedEffect(Unit) {
    while (true) {
      delay(1_000L)
      stats = onReadStats()
    }
  }

  val hwLabel = stringResource(R.string.player_stats_hw)
  val swLabel = stringResource(R.string.player_stats_sw)

  val reportText =
    buildString {
      appendLine("File: ${stats.fileName}")
      if (!stats.isAudioOnly) {
        appendLine("Resolution: ${PlayerMediaStatsHelper.formatResolution(stats.videoWidth, stats.videoHeight)}")
        appendLine("FPS: ${PlayerMediaStatsHelper.formatFps(stats.frameRate)}")
        appendLine("Video bitrate: ${PlayerMediaStatsHelper.formatBitrate(stats.videoBitrateBps)}")
        appendLine("Video codec: ${PlayerMediaStatsHelper.formatCodec(stats.videoCodec, stats.videoMime)}")
        appendLine("Video decoder: ${PlayerMediaStatsHelper.formatDecoderBadge(stats.videoDecoderName, hwLabel, swLabel)}")
        appendLine("Dropped frames: ${PlayerMediaStatsHelper.formatDroppedFrames(stats.droppedVideoFrames, stats.renderedVideoFrames)}")
      }
      appendLine("Audio codec: ${PlayerMediaStatsHelper.formatCodec(stats.audioCodec, stats.audioMime)}")
      appendLine("Audio format: ${PlayerMediaStatsHelper.formatAudioLayout(stats.audioSampleRateHz, stats.audioChannels)}")
      appendLine("Audio bitrate: ${PlayerMediaStatsHelper.formatBitrate(stats.audioBitrateBps)}")
      appendLine("Audio decoder: ${PlayerMediaStatsHelper.formatDecoderBadge(stats.audioDecoderName, hwLabel, swLabel)}")
      appendLine("Buffer: ${PlayerMediaStatsHelper.formatBuffer(stats.totalBufferedDurationMs, stats.bufferedPercent)}")
    }.trim()

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = stringResource(R.string.player_stats_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StatsRow(stringResource(R.string.player_stats_file), stats.fileName.ifBlank { "—" })
        if (!stats.isAudioOnly) {
          HorizontalDivider()
          Text(
            text = stringResource(R.string.player_stats_section_video),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          StatsRow(
            stringResource(R.string.player_stats_resolution),
            PlayerMediaStatsHelper.formatResolution(stats.videoWidth, stats.videoHeight),
          )
          StatsRow(
            stringResource(R.string.player_stats_fps),
            PlayerMediaStatsHelper.formatFps(stats.frameRate),
          )
          StatsRow(
            stringResource(R.string.player_stats_bitrate),
            PlayerMediaStatsHelper.formatBitrate(stats.videoBitrateBps),
          )
          StatsRow(
            stringResource(R.string.player_stats_codec),
            PlayerMediaStatsHelper.formatCodec(stats.videoCodec, stats.videoMime),
          )
          StatsRow(
            stringResource(R.string.player_stats_decoder),
            PlayerMediaStatsHelper.formatDecoderBadge(stats.videoDecoderName, hwLabel, swLabel),
          )
          StatsRow(
            stringResource(R.string.player_stats_dropped_frames),
            PlayerMediaStatsHelper.formatDroppedFrames(stats.droppedVideoFrames, stats.renderedVideoFrames),
          )
        }
        HorizontalDivider()
        Text(
          text = stringResource(R.string.player_stats_section_audio),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        StatsRow(
          stringResource(R.string.player_stats_codec),
          PlayerMediaStatsHelper.formatCodec(stats.audioCodec, stats.audioMime),
        )
        StatsRow(
          stringResource(R.string.player_stats_audio_layout),
          PlayerMediaStatsHelper.formatAudioLayout(stats.audioSampleRateHz, stats.audioChannels),
        )
        StatsRow(
          stringResource(R.string.player_stats_bitrate),
          PlayerMediaStatsHelper.formatBitrate(stats.audioBitrateBps),
        )
        StatsRow(
          stringResource(R.string.player_stats_decoder),
          PlayerMediaStatsHelper.formatDecoderBadge(stats.audioDecoderName, hwLabel, swLabel),
        )
        HorizontalDivider()
        Text(
          text = stringResource(R.string.player_stats_section_playback),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        StatsRow(
          stringResource(R.string.player_stats_buffer),
          PlayerMediaStatsHelper.formatBuffer(stats.totalBufferedDurationMs, stats.bufferedPercent),
        )
        StatsRow(
          stringResource(R.string.player_stats_speed),
          "${stats.playbackSpeed}×",
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
          cm?.setPrimaryClip(ClipData.newPlainText("Media Stats", reportText))
        },
      ) {
        Text(stringResource(R.string.action_copy))
      }
    },
  )
}

@Composable
private fun StatsRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
      fontWeight = FontWeight.Medium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.58f),
    )
  }
}

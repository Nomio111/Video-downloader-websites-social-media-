package com.example.videodownloader.ui.books

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import java.util.Locale

/** Audiobook TTS control dialog: play/pause, auto-advance, sleep timer, voice picker, speed/pitch. */
@Composable
internal fun BookTtsControlDialog(
  ttsState: BookTtsState,
  settings: BookReaderSettings,
  bookTitle: String,
  currentPage: Int,
  totalPages: Int,
  onTogglePlay: () -> Unit,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onSettingsChange: (BookReaderSettings) -> Unit,
  onSelectSleepTimer: (TtsSleepTimerOption) -> Unit,
  onPreviewVoice: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val defaultFilter =
    remember {
      val sysLang = Locale.getDefault().language.lowercase(Locale.US)
      if (sysLang in setOf("ru", "en", "ja", "ko", "zh")) sysLang else "all"
    }
  var langFilter by remember { mutableStateOf(defaultFilter) }
  val filteredVoices =
    remember(ttsState.availableVoices, langFilter) {
      BookTtsHelper.sortAndFilterVoices(ttsState.availableVoices, langFilter)
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(22.dp),
    title = {
      Column {
        Text(
          text = stringResource(R.string.reader_tts_sheet_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "$bookTitle • ${currentPage + 1}/${totalPages.coerceAtLeast(1)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 440.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Transport controls
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onPrevPage, enabled = currentPage > 0) {
            Icon(Icons.Default.SkipPrevious, contentDescription = null)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(onClick = onTogglePlay) {
            Icon(
              imageVector = if (ttsState.isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(if (ttsState.isSpeaking) R.string.reader_tts_stop else R.string.reader_tts_start))
          }
          Spacer(modifier = Modifier.width(8.dp))
          IconButton(onClick = onNextPage, enabled = currentPage + 1 < totalPages) {
            Icon(Icons.Default.SkipNext, contentDescription = null)
          }
        }

        // Sleep timer chips
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.reader_tts_sleep_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          val remSec = ttsState.sleepTimerRemainingSec
          if (remSec != null) {
            Text(
              text = BookTtsHelper.formatSleepCountdown(remSec),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          } else if (ttsState.sleepTimerOption == TtsSleepTimerOption.END_OF_CHAPTER) {
            Text(
              text = stringResource(R.string.reader_tts_sleep_chapter),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(
            TtsSleepTimerOption.OFF to stringResource(R.string.reader_tts_sleep_off),
            TtsSleepTimerOption.END_OF_CHAPTER to stringResource(R.string.reader_tts_sleep_chapter),
            TtsSleepTimerOption.MIN_5 to "5m",
            TtsSleepTimerOption.MIN_15 to "15m",
            TtsSleepTimerOption.MIN_30 to "30m",
            TtsSleepTimerOption.MIN_45 to "45m",
            TtsSleepTimerOption.MIN_60 to "60m",
          ).forEach { (opt, label) ->
            FilterChip(
              selected = ttsState.sleepTimerOption == opt,
              onClick = { onSelectSleepTimer(opt) },
              label = { Text(label, maxLines = 1) },
            )
          }
        }

        HorizontalDivider()
        // Speed & Pitch sliders
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.reader_tts_speed, String.format(Locale.US, "%.1fx", settings.ttsSpeed)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(108.dp),
          )
          Slider(
            value = settings.ttsSpeed,
            onValueChange = { onSettingsChange(settings.copy(ttsSpeed = it.coerceIn(0.6f, 2.2f))) },
            valueRange = 0.6f..2.2f,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.reader_tts_pitch, String.format(Locale.US, "%.1fx", settings.ttsPitch)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(108.dp),
          )
          Slider(
            value = settings.ttsPitch,
            onValueChange = { onSettingsChange(settings.copy(ttsPitch = it.coerceIn(0.7f, 1.4f))) },
            valueRange = 0.7f..1.4f,
            modifier = Modifier.weight(1f),
          )
        }

        // Auto-advance & background reading toggles
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(R.string.reader_tts_auto_advance), style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = settings.ttsAutoAdvancePages,
            onCheckedChange = { onSettingsChange(settings.copy(ttsAutoAdvancePages = it)) },
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(R.string.reader_tts_background), style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = settings.ttsBackgroundEnabled,
            onCheckedChange = { onSettingsChange(settings.copy(ttsBackgroundEnabled = it)) },
          )
        }

        HorizontalDivider()
        // Voice picker (including Google network voices)
        Text(
          text = stringResource(R.string.reader_tts_voice_title),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("ru" to "RU", "en" to "EN", "ja" to "JA", "ko" to "KO", "zh" to "ZH", "all" to stringResource(R.string.reader_tts_voice_all)).forEach { (code, label) ->
            FilterChip(
              selected = langFilter == code,
              onClick = { langFilter = code },
              label = { Text(label) },
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .clickable { onSettingsChange(settings.copy(ttsVoiceName = "")) },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(stringResource(R.string.reader_tts_voice_default), style = MaterialTheme.typography.bodyMedium)
            if (settings.ttsVoiceName.isBlank()) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            }
          }
        }
        if (filteredVoices.isEmpty()) {
          Text(
            text = stringResource(R.string.reader_tts_voice_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            filteredVoices.take(25).forEach { voice ->
              val selected = settings.ttsVoiceName == voice.name
              Surface(
                color =
                  if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                  } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                  },
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { onSettingsChange(settings.copy(ttsVoiceName = voice.name)) },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = voice.displayLabel,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        stringResource(
                          if (voice.isNetworkRequired) R.string.reader_tts_voice_online else R.string.reader_tts_voice_offline,
                        ),
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (voice.isNetworkRequired) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                  }
                  IconButton(
                    onClick = { onPreviewVoice(voice.name) },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(
                      Icons.AutoMirrored.Filled.VolumeUp,
                      contentDescription = stringResource(R.string.reader_tts_voice_preview),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  if (selected) {
                    Icon(
                      Icons.Default.Check,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp).padding(end = 4.dp),
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
    dismissButton = {
      if (ttsState.isSpeaking) {
        TextButton(onClick = { onTogglePlay() }) {
          Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.reader_tts_stop))
        }
      }
    },
  )
}

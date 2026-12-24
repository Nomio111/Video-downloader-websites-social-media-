package com.example.videodownloader.ui.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.videodownloader.R
import kotlin.math.roundToInt

/** Pure Kotlin helper for Android LoudnessEnhancer gain calculation (100%–200%). */
object VolumeBoostHelper {
  const val MIN_PERCENT = 100
  const val MAX_PERCENT = 200
  const val MAX_GAIN_MB = 1200 // +12 dB at 200%
  val PRESETS: List<Int> = listOf(100, 125, 150, 175, 200)

  fun sanitizePercent(raw: Int): Int = raw.coerceIn(MIN_PERCENT, MAX_PERCENT)

  fun percentToGainMb(percent: Int): Int {
    val clamped = sanitizePercent(percent)
    if (clamped <= MIN_PERCENT) return 0
    return ((clamped - MIN_PERCENT) * MAX_GAIN_MB) / (MAX_PERCENT - MIN_PERCENT)
  }

  fun formatPercentLabel(percent: Int): String = "${sanitizePercent(percent)}%"
}

@Composable
internal fun PlayerVolumeBoostDialog(
  currentPercent: Int,
  onPercentChange: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val safePercent = VolumeBoostHelper.sanitizePercent(currentPercent)
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.player_volume_boost),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = VolumeBoostHelper.formatPercentLabel(safePercent),
            color = if (safePercent > 100) MaterialTheme.colorScheme.primary else Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Text(
          text = stringResource(R.string.player_volume_boost_hint),
          color = Color.White.copy(alpha = 0.65f),
          style = MaterialTheme.typography.bodySmall,
        )
        Slider(
          value = safePercent.toFloat(),
          valueRange = VolumeBoostHelper.MIN_PERCENT.toFloat()..VolumeBoostHelper.MAX_PERCENT.toFloat(),
          onValueChange = { raw ->
            val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(VolumeBoostHelper.MIN_PERCENT, VolumeBoostHelper.MAX_PERCENT)
            onPercentChange(stepped)
          },
          colors =
            SliderDefaults.colors(
              thumbColor = Color.White,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VolumeBoostHelper.PRESETS.forEach { preset ->
            FilterChip(
              selected = safePercent == preset,
              onClick = { onPercentChange(preset) },
              label = { Text(VolumeBoostHelper.formatPercentLabel(preset)) },
              colors =
                FilterChipDefaults.filterChipColors(
                  labelColor = Color.White,
                  selectedLabelColor = Color.White,
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                ),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = { onPercentChange(100) }) {
            Text(stringResource(R.string.player_volume_boost_reset), color = Color.White.copy(alpha = 0.85f))
          }
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

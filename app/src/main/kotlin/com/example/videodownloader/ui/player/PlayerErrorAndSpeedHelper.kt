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
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pure Kotlin helpers for precise playback speed (0.5x–3.0x), decoder preference, and error classification. */
object PlayerSpeedHelper {
  const val MIN_SPEED = 0.5f
  const val MAX_SPEED = 3.0f
  const val STEP = 0.05f
  val SPEED_PRESETS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)

  fun snapSpeed(raw: Float): Float {
    if (raw.isNaN() || raw.isInfinite()) return 1.0f
    val clamped = raw.coerceIn(MIN_SPEED, MAX_SPEED)
    return ((clamped / STEP).roundToInt() * STEP).coerceIn(MIN_SPEED, MAX_SPEED)
  }

  fun formatSpeedLabel(speed: Float): String {
    val snapped = snapSpeed(speed)
    val intVal = snapped.roundToInt()
    if (abs(snapped - intVal) < 0.01f) return "${intVal}x"
    val tenths = (snapped * 10f).roundToInt() / 10f
    return if (abs(snapped - tenths) < 0.005f) {
      String.format(Locale.US, "%.1fx", tenths)
    } else {
      String.format(Locale.US, "%.2fx", snapped)
    }
  }
}

enum class PlayerErrorCategory {
  CODEC_DECODER,
  FILE_OR_PERMISSION,
  FORMAT_OR_CORRUPTED,
  AUDIO_OUTPUT,
  UNKNOWN,
}

object PlayerErrorHelper {
  // Exact Media3 PlaybackException integer error codes (kept pure for JVM unit tests).
  private const val IO_UNSPECIFIED = 2000
  private const val IO_FILE_NOT_FOUND = 2005
  private const val IO_NO_PERMISSION = 2006
  private const val IO_CLEARTEXT_NOT_PERMITTED = 2007
  private const val IO_READ_OUT_OF_RANGE = 2008

  private const val PARSING_CONTAINER_MALFORMED = 3001
  private const val PARSING_MANIFEST_MALFORMED = 3002
  private const val PARSING_CONTAINER_UNSUPPORTED = 3003
  private const val PARSING_MANIFEST_UNSUPPORTED = 3004

  private const val DECODER_INIT_FAILED = 4001
  private const val DECODER_QUERY_FAILED = 4002
  private const val DECODING_FAILED = 4003
  private const val DECODING_FORMAT_EXCEEDS_CAPABILITIES = 4004
  private const val DECODING_FORMAT_UNSUPPORTED = 4005
  private const val DECODING_RESOURCES_RECLAIMED = 4006

  private const val AUDIO_TRACK_INIT_FAILED = 5001
  private const val AUDIO_TRACK_WRITE_FAILED = 5002
  private const val AUDIO_TRACK_OFFLOAD_WRITE_FAILED = 5003
  private const val AUDIO_TRACK_OFFLOAD_INIT_FAILED = 5004

  fun classifyErrorCode(errorCode: Int): PlayerErrorCategory =
    when (errorCode) {
      in DECODER_INIT_FAILED..DECODING_RESOURCES_RECLAIMED -> PlayerErrorCategory.CODEC_DECODER
      in PARSING_CONTAINER_MALFORMED..PARSING_MANIFEST_UNSUPPORTED -> PlayerErrorCategory.FORMAT_OR_CORRUPTED
      IO_FILE_NOT_FOUND, IO_NO_PERMISSION, IO_READ_OUT_OF_RANGE, IO_CLEARTEXT_NOT_PERMITTED, IO_UNSPECIFIED ->
        PlayerErrorCategory.FILE_OR_PERMISSION
      in AUDIO_TRACK_INIT_FAILED..AUDIO_TRACK_OFFLOAD_INIT_FAILED -> PlayerErrorCategory.AUDIO_OUTPUT
      else -> PlayerErrorCategory.UNKNOWN
    }

  fun shouldOfferDecoderToggle(
    category: PlayerErrorCategory,
    errorCode: Int = 0,
  ): Boolean {
    if (errorCode == PARSING_MANIFEST_MALFORMED || errorCode == PARSING_MANIFEST_UNSUPPORTED) {
      return false
    }
    return category == PlayerErrorCategory.CODEC_DECODER || category == PlayerErrorCategory.FORMAT_OR_CORRUPTED
  }

  fun isSoftwareCodecName(name: String): Boolean {
    val lower = name.lowercase(Locale.US)
    return lower.startsWith("c2.android.") ||
      lower.startsWith("omx.google.") ||
      lower.contains(".sw.") ||
      lower.contains("software") ||
      lower.contains("ffmpeg")
  }
}

@Composable
internal fun PlayerSpeedDialog(
  currentSpeed: Float,
  onSpeedChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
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
            text = stringResource(R.string.player_speed),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = PlayerSpeedHelper.formatSpeedLabel(currentSpeed),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Slider(
          value = currentSpeed.coerceIn(PlayerSpeedHelper.MIN_SPEED, PlayerSpeedHelper.MAX_SPEED),
          valueRange = PlayerSpeedHelper.MIN_SPEED..PlayerSpeedHelper.MAX_SPEED,
          onValueChange = { raw -> onSpeedChange(PlayerSpeedHelper.snapSpeed(raw)) },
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
          PlayerSpeedHelper.SPEED_PRESETS.forEach { preset ->
            val selected = abs(currentSpeed - preset) < 0.01f
            FilterChip(
              selected = selected,
              onClick = { onSpeedChange(preset) },
              label = { Text(PlayerSpeedHelper.formatSpeedLabel(preset)) },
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
          TextButton(onClick = { onSpeedChange(1.0f) }) {
            Text(stringResource(R.string.player_speed_reset), color = Color.White.copy(alpha = 0.85f))
          }
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

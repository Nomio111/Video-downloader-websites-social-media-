package com.example.videodownloader.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R

/** Combined dialog for player gesture toggles, smart rotation, lock auto-hide, and auto-pause rules. */
@Composable
internal fun PlayerBehaviorDialog(
  gestureSettings: PlayerGestureSettings,
  autoPauseSettings: PlayerAutoPauseSettings,
  onGestureSettingsChange: (PlayerGestureSettings) -> Unit,
  onAutoPauseSettingsChange: (PlayerAutoPauseSettings) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = stringResource(R.string.player_behavior_title),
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.player_autopause_section),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_autopause_exit_label),
          description = stringResource(R.string.player_autopause_exit_desc),
          checked = autoPauseSettings.autoPauseOnExit,
          onCheckedChange = { onAutoPauseSettingsChange(autoPauseSettings.copy(autoPauseOnExit = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_autopause_unplug_label),
          description = stringResource(R.string.player_autopause_unplug_desc),
          checked = autoPauseSettings.pauseOnAudioUnplug,
          onCheckedChange = { onAutoPauseSettingsChange(autoPauseSettings.copy(pauseOnAudioUnplug = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_autoresume_reconnect_label),
          description = stringResource(R.string.player_autoresume_reconnect_desc),
          checked = autoPauseSettings.autoResumeOnAudioReconnect,
          onCheckedChange = { onAutoPauseSettingsChange(autoPauseSettings.copy(autoResumeOnAudioReconnect = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_autoresume_call_label),
          description = stringResource(R.string.player_autoresume_call_desc),
          checked = autoPauseSettings.autoResumeAfterCall,
          onCheckedChange = { onAutoPauseSettingsChange(autoPauseSettings.copy(autoResumeAfterCall = it)) },
        )

        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = stringResource(R.string.player_gestures_section),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_brightness_label),
          checked = gestureSettings.brightnessSwipeEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(brightnessSwipeEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_volume_label),
          checked = gestureSettings.volumeSwipeEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(volumeSwipeEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_seek_label),
          checked = gestureSettings.seekSwipeEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(seekSwipeEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_double_tap_label),
          checked = gestureSettings.doubleTapSeekEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(doubleTapSeekEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_long_press_label),
          checked = gestureSettings.longPressSpeedBoostEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(longPressSpeedBoostEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_gesture_pinch_zoom_label),
          checked = gestureSettings.pinchZoomEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(pinchZoomEnabled = it)) },
        )
        BehaviorToggleRow(
          label = stringResource(R.string.player_smart_rotation_label),
          description = stringResource(R.string.player_smart_rotation_desc),
          checked = gestureSettings.smartRotationEnabled,
          onCheckedChange = { onGestureSettingsChange(gestureSettings.copy(smartRotationEnabled = it)) },
        )

        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = stringResource(R.string.player_lock_autohide_label),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PlayerGestureSettings.ALLOWED_LOCK_HINT_SECONDS.forEach { sec ->
            FilterChip(
              selected = gestureSettings.lockHintAutoHideSeconds == sec,
              onClick = { onGestureSettingsChange(gestureSettings.copy(lockHintAutoHideSeconds = sec)) },
              label = { Text(stringResource(R.string.player_seconds_short, sec)) },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_done))
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          onGestureSettingsChange(PlayerGestureSettings())
          onAutoPauseSettingsChange(PlayerAutoPauseSettings())
        },
      ) {
        Text(stringResource(R.string.action_reset))
      }
    },
  )
}

@Composable
private fun BehaviorToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  description: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Text(text = label, style = MaterialTheme.typography.bodyMedium)
      if (!description.isNullOrBlank()) {
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

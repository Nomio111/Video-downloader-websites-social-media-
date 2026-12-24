package com.example.videodownloader.ui.player

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlinx.coroutines.delay

/** Pure Kotlin accumulator for consecutive double-tap seek gestures (-10 / -20 / -30 s). */
class PlayerDoubleTapTracker(
  private val windowMs: Long = 900L,
  private val stepSeconds: Int = 10,
) {
  private var lastSideLeft: Boolean? = null
  private var lastTapMs: Long = 0L
  private var accumulatedSeconds: Int = 0

  data class SeekTapResult(
    val isLeft: Boolean,
    val totalSeconds: Int,
  )

  fun registerTap(isLeft: Boolean, nowMs: Long): SeekTapResult {
    val withinWindow = lastSideLeft == isLeft && (nowMs - lastTapMs) in 0L..windowMs
    accumulatedSeconds = if (withinWindow) accumulatedSeconds + stepSeconds else stepSeconds
    lastSideLeft = isLeft
    lastTapMs = nowMs
    return SeekTapResult(isLeft = isLeft, totalSeconds = accumulatedSeconds)
  }
}

@Composable
internal fun PlayerDoubleTapOverlay(
  isLeft: Boolean?,
  totalSeconds: Int,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = isLeft != null && totalSeconds > 0,
    enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f, animationSpec = tween(140)),
    exit = fadeOut(tween(220)),
    modifier = modifier,
  ) {
    val leftSide = isLeft == true
    val shape =
      if (leftSide) {
        RoundedCornerShape(topEnd = 140.dp, bottomEnd = 140.dp)
      } else {
        RoundedCornerShape(topStart = 140.dp, bottomStart = 140.dp)
      }
    Box(
      modifier =
        Modifier
          .fillMaxHeight()
          .background(Color.White.copy(alpha = 0.16f), shape)
          .padding(horizontal = 34.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = if (leftSide) Icons.Default.FastRewind else Icons.Default.FastForward,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(34.dp),
        )
        Text(
          text = if (leftSide) "-${totalSeconds}s" else "+${totalSeconds}s",
          color = Color.White,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
  }
}

@Composable
internal fun PlayerClockBatteryBadge(
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var timeText by remember { mutableStateOf("") }
  var batteryPercent by remember { mutableIntStateOf(-1) }
  var isCharging by remember { mutableStateOf(false) }

  LaunchedEffect(context) {
    val timeFormat = DateFormat.getTimeFormat(context)
    while (true) {
      timeText = timeFormat.format(Date())
      val status =
        runCatching {
          context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
      if (status != null) {
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val bStatus = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        isCharging =
          bStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            bStatus == BatteryManager.BATTERY_STATUS_FULL
      }
      delay(30_000L)
    }
  }

  if (timeText.isEmpty() && batteryPercent < 0) return

  Surface(
    color = Color.Black.copy(alpha = 0.42f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (timeText.isNotEmpty()) {
        Text(
          text = timeText,
          color = Color.White.copy(alpha = 0.9f),
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
        )
      }
      if (batteryPercent >= 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Icon(
            imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
            contentDescription = null,
            tint = if (isCharging) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(12.dp),
          )
          Text(
            text = "$batteryPercent%",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
          )
        }
      }
    }
  }
}

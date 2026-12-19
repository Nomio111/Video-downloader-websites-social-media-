package com.example.videodownloader.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface ChargingStatusMonitor {
  val isCharging: StateFlow<Boolean>
}

/** Observes Android battery broadcasts to detect whether the device is plugged in or charging. */
class AndroidChargingStatusMonitor(
  private val context: Context,
) : ChargingStatusMonitor {
  private val _isCharging = MutableStateFlow(readCurrentChargingState())
  override val isCharging: StateFlow<Boolean> = _isCharging.asStateFlow()

  private val receiver =
    object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        _isCharging.value = evaluateChargingIntent(intent)
      }
    }

  init {
    runCatching {
      context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }
  }

  fun unregister() {
    runCatching { context.unregisterReceiver(receiver) }
  }

  private fun readCurrentChargingState(): Boolean {
    val intent =
      runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      }.getOrNull()
    return evaluateChargingIntent(intent)
  }

  private fun evaluateChargingIntent(intent: Intent?): Boolean {
    if (intent == null) return false
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    return plugged != 0 ||
      status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL
  }
}

package com.example.videodownloader

import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat

/**
 * Dedicated top-level Activity for the standalone Video Player shortcut & launcher icon.
 * Gives the player its own Recents card (name + icon + dark color), separate taskAffinity,
 * and its own dark splash/starting window so it is not identified as "Video Downloader".
 */
class StandalonePlayerActivity : MainActivity() {
  override val forceStandalonePlayerMode: Boolean = true

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    applyPlayerTaskDescription(this)
  }

  override fun onSwitchToDownloaderFromStandalone() {
    val intent =
      Intent(this, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addCategory(Intent.CATEGORY_LAUNCHER)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    startActivity(intent)
    finish()
  }

  override fun applyLocalizedTaskDescription(label: String) {
    applyPlayerTaskDescription(this, labelOverride = label)
  }

  companion object {
    private const val PLAYER_TASK_COLOR = 0xFF141414.toInt()

    @Suppress("DEPRECATION")
    private fun applyPlayerTaskDescription(
      activity: MainActivity,
      labelOverride: String? = null,
    ) {
      val label = labelOverride ?: activity.getString(R.string.player_shortcut_label)
      val desc =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          ActivityManager.TaskDescription.Builder()
            .setLabel(label)
            .setIcon(R.drawable.ic_player_shortcut)
            .setPrimaryColor(PLAYER_TASK_COLOR)
            .build()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ActivityManager.TaskDescription(label, R.drawable.ic_player_shortcut, PLAYER_TASK_COLOR)
        } else {
          val bmp =
            runCatching {
              val drawable = ContextCompat.getDrawable(activity, R.drawable.ic_player_shortcut) ?: return@runCatching null
              val size = 96
              val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
              val c = Canvas(b)
              drawable.setBounds(0, 0, size, size)
              drawable.draw(c)
              b
            }.getOrNull()
          ActivityManager.TaskDescription(label, bmp, PLAYER_TASK_COLOR)
        }
      runCatching { activity.setTaskDescription(desc) }
    }
  }
}

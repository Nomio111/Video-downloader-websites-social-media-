package com.example.videodownloader.service

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.WatchLaterHelper

/**
 * Tiny translucent ACTION_SEND target ("Save for later") that appends a shared link directly into
 * the deferred Watch Later queue without starting an immediate download or interrupting the user.
 */
class WatchLaterShareActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleSendIntent(intent)
    finishSilently()
  }

  private fun handleSendIntent(intent: Intent?) {
    val app = application as? VideoDownloaderApp ?: return
    val rawText =
      if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
        intent.getStringExtra(Intent.EXTRA_TEXT)
      } else {
        null
      }
    val prefs = app.preferences
    val normalized =
      WatchLaterHelper.normalizeUrl(
        rawText = rawText,
        stripTracking = prefs.isStripTrackingEnabled(),
      )
    if (normalized == null) {
      Toast.makeText(this, getString(R.string.watch_later_no_link), Toast.LENGTH_SHORT).show()
      return
    }
    val added = prefs.addWatchLaterUrl(normalized, title = intent?.getStringExtra(Intent.EXTRA_SUBJECT))
    val msgRes = if (added) R.string.watch_later_added else R.string.watch_later_already_exists
    Toast.makeText(this, getString(msgRes), Toast.LENGTH_SHORT).show()
  }

  @Suppress("DEPRECATION")
  private fun finishSilently() {
    finish()
    overridePendingTransition(0, 0)
  }
}

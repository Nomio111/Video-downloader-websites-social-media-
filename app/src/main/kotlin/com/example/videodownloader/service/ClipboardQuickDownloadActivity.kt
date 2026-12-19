package com.example.videodownloader.service

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.UrlParser
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tiny translucent activity launched by the Quick Settings tile and home-screen widget so the app
 * briefly acquires window focus (required on Android 10+ to read the clipboard), enqueues any
 * copied link using the user's current preferences, and exits immediately.
 */
class ClipboardQuickDownloadActivity : Activity() {
  private val handled = AtomicBoolean(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus && handled.compareAndSet(false, true)) {
      enqueueFromClipboardAndFinish()
    }
  }

  private fun enqueueFromClipboardAndFinish() {
    val app = application as? VideoDownloaderApp
    if (app == null) {
      finishSilently()
      return
    }
    val prefs = app.preferences
    val rawText = readClipboardText()
    val extractedUrl = resolveClipboardDownloadUrl(rawText, stripTracking = prefs.isStripTrackingEnabled())
    if (extractedUrl == null) {
      Toast.makeText(this, getString(R.string.quick_download_no_link), Toast.LENGTH_SHORT).show()
      finishSilently()
      return
    }

    val options = buildQuickDownloadOptions(extractedUrl, prefs)
    app.queueManager.enqueue(options)
    Toast.makeText(this, getString(R.string.quick_download_added), Toast.LENGTH_SHORT).show()
    finishSilently()
  }

  private fun readClipboardText(): String? {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.coerceToText(this)?.toString()
  }

  @Suppress("DEPRECATION")
  private fun finishSilently() {
    finish()
    overridePendingTransition(0, 0)
  }

  companion object {
    internal fun resolveClipboardDownloadUrl(
      rawText: String?,
      stripTracking: Boolean,
    ): String? {
      val candidate = UrlParser.extractUrl(rawText) ?: UrlParser.normalizeUserUrl(rawText) ?: return null
      return if (stripTracking) UrlParser.stripTrackingParameters(candidate) else candidate
    }

    internal fun buildQuickDownloadOptions(
      url: String,
      prefs: SettingsStore,
    ): DownloadRequestOptions =
      DownloadRequestOptions(
        url = url,
        quality = prefs.getSelectedQuality(),
        audioFormat = prefs.getAudioFormat(),
        includeSubtitles = prefs.getIncludeSubtitles(),
        removeSponsors = prefs.getRemoveSponsors(),
        embedAudioMetadata = prefs.getEmbedAudioMetadata(),
        audioBitrate = prefs.getAudioBitrate(),
        embedLyrics = prefs.isEmbedLyricsEnabled(),
        audioLanguage = prefs.getPreferredAudioLanguage(),
        subtitleLanguage = prefs.getPreferredSubtitleLanguage(),
        origin = DownloadOrigin.DOWNLOADER,
      )
  }
}

package com.example.videodownloader.data

import android.content.Context

interface SettingsStore {
  fun getSelectedQuality(): VideoQuality
  fun setSelectedQuality(quality: VideoQuality)

  fun getAudioFormat(): AudioFormat
  fun setAudioFormat(format: AudioFormat)

  fun getIncludeSubtitles(): Boolean
  fun setIncludeSubtitles(enabled: Boolean)

  fun getAutoDownloadShared(): Boolean
  fun setAutoDownloadShared(enabled: Boolean)

  fun getUpdateChannel(): EngineUpdateChannel
  fun setUpdateChannel(channel: EngineUpdateChannel)

  fun getLastAutoUpdateCheckMs(): Long
  fun setLastAutoUpdateCheckMs(timestampMs: Long)

  fun getCustomSites(): List<QuickSiteShortcut> = emptyList()
  fun setCustomSites(sites: List<QuickSiteShortcut>) = Unit
}

/** Encodes/decodes custom quick sites as tab-separated lines for SharedPreferences storage. */
object QuickSiteCodec {
  fun encode(sites: List<QuickSiteShortcut>): String =
    sites.joinToString("\n") { site ->
      val cleanName = sanitizeField(site.name)
      val cleanUrl = sanitizeField(site.url)
      val cleanSubtitle = sanitizeField(site.subtitle)
      "$cleanName\t$cleanUrl\t$cleanSubtitle"
    }

  fun decode(raw: String?): List<QuickSiteShortcut> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw
      .lineSequence()
      .mapNotNull { line ->
        if (line.isBlank()) return@mapNotNull null
        val parts = line.split('\t', limit = 3)
        if (parts.size < 2) return@mapNotNull null
        val name = parts[0].trim()
        val url = UrlParser.normalizeUserUrl(parts[1]) ?: return@mapNotNull null
        val subtitle = parts.getOrNull(2)?.trim().orEmpty().ifEmpty { url }
        if (name.isEmpty()) return@mapNotNull null
        QuickSiteShortcut(
          name = name,
          url = url,
          subtitle = subtitle,
          isCustom = true,
        )
      }
      .toList()
  }

  private fun sanitizeField(value: String): String =
    value.replace(Regex("[\r\n\t]+"), " ").trim()
}

/** Persists lightweight user preferences in SharedPreferences. */
class AppPreferences(context: Context) : SettingsStore {
  private val prefs = context.getSharedPreferences("video_downloader_prefs", Context.MODE_PRIVATE)

  override fun getSelectedQuality(): VideoQuality {
    val name = prefs.getString(KEY_SELECTED_QUALITY, VideoQuality.P720.name)
    return VideoQuality.entries.firstOrNull { it.name == name } ?: VideoQuality.P720
  }

  override fun setSelectedQuality(quality: VideoQuality) {
    prefs.edit().putString(KEY_SELECTED_QUALITY, quality.name).apply()
  }

  override fun getAudioFormat(): AudioFormat {
    val name = prefs.getString(KEY_AUDIO_FORMAT, AudioFormat.M4A.name)
    return AudioFormat.entries.firstOrNull { it.name == name } ?: AudioFormat.M4A
  }

  override fun setAudioFormat(format: AudioFormat) {
    prefs.edit().putString(KEY_AUDIO_FORMAT, format.name).apply()
  }

  override fun getIncludeSubtitles(): Boolean = prefs.getBoolean(KEY_SUBTITLES, false)

  override fun setIncludeSubtitles(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SUBTITLES, enabled).apply()
  }

  override fun getAutoDownloadShared(): Boolean = prefs.getBoolean(KEY_AUTO_DOWNLOAD_SHARED, false)

  override fun setAutoDownloadShared(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_SHARED, enabled).apply()
  }

  override fun getUpdateChannel(): EngineUpdateChannel {
    val name = prefs.getString(KEY_UPDATE_CHANNEL, EngineUpdateChannel.STABLE.name)
    return EngineUpdateChannel.entries.firstOrNull { it.name == name } ?: EngineUpdateChannel.STABLE
  }

  override fun setUpdateChannel(channel: EngineUpdateChannel) {
    prefs.edit().putString(KEY_UPDATE_CHANNEL, channel.name).apply()
  }

  override fun getLastAutoUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_AUTO_UPDATE_MS, 0L)

  override fun setLastAutoUpdateCheckMs(timestampMs: Long) {
    prefs.edit().putLong(KEY_LAST_AUTO_UPDATE_MS, timestampMs).apply()
  }

  override fun getCustomSites(): List<QuickSiteShortcut> =
    QuickSiteCodec.decode(prefs.getString(KEY_CUSTOM_SITES, null))

  override fun setCustomSites(sites: List<QuickSiteShortcut>) {
    prefs.edit().putString(KEY_CUSTOM_SITES, QuickSiteCodec.encode(sites)).apply()
  }

  private companion object {
    const val KEY_SELECTED_QUALITY = "selected_quality"
    const val KEY_AUDIO_FORMAT = "audio_format"
    const val KEY_SUBTITLES = "include_subtitles"
    const val KEY_AUTO_DOWNLOAD_SHARED = "auto_download_shared"
    const val KEY_UPDATE_CHANNEL = "update_channel"
    const val KEY_LAST_AUTO_UPDATE_MS = "last_auto_update_ms"
    const val KEY_CUSTOM_SITES = "custom_quick_sites"
  }
}

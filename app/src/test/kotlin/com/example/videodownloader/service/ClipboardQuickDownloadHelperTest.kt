package com.example.videodownloader.service

import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.SettingsStore
import com.example.videodownloader.data.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipboardQuickDownloadHelperTest {

  @Test
  fun resolveClipboardDownloadUrl_extractsAndStripsTrackingWhenEnabled() {
    val raw = "Смотри видео: https://youtu.be/dQw4w9WgXcQ?si=abc123&utm_source=tg&t=42"
    val resolved = ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl(raw, stripTracking = true)
    assertEquals("https://youtu.be/dQw4w9WgXcQ?t=42", resolved)
  }

  @Test
  fun resolveClipboardDownloadUrl_keepsTrackingWhenDisabled() {
    val raw = "https://youtu.be/dQw4w9WgXcQ?si=abc123&t=42"
    val resolved = ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl(raw, stripTracking = false)
    assertEquals("https://youtu.be/dQw4w9WgXcQ?si=abc123&t=42", resolved)
  }

  @Test
  fun resolveClipboardDownloadUrl_normalizesBareDomainAndRejectsPlainText() {
    assertEquals(
      "https://vimeo.com/123456",
      ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl("  vimeo.com/123456  ", stripTracking = true),
    )
    assertNull(ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl("просто заметка без ссылки", stripTracking = true))
    assertNull(ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl("   ", stripTracking = true))
    assertNull(ClipboardQuickDownloadActivity.resolveClipboardDownloadUrl(null, stripTracking = true))
  }

  @Test
  fun buildQuickDownloadOptions_copiesCurrentPreferences() {
    val prefs =
      object : SettingsStore {
        override fun getSelectedQuality(): VideoQuality = VideoQuality.P720
        override fun setSelectedQuality(quality: VideoQuality) = Unit
        override fun getAudioFormat(): AudioFormat = AudioFormat.MP3
        override fun setAudioFormat(format: AudioFormat) = Unit
        override fun getIncludeSubtitles(): Boolean = true
        override fun setIncludeSubtitles(enabled: Boolean) = Unit
        override fun getAutoDownloadShared(): Boolean = false
        override fun setAutoDownloadShared(enabled: Boolean) = Unit
        override fun getUpdateChannel(): EngineUpdateChannel = EngineUpdateChannel.STABLE
        override fun setUpdateChannel(channel: EngineUpdateChannel) = Unit
        override fun getLastAutoUpdateCheckMs(): Long = 0L
        override fun setLastAutoUpdateCheckMs(timestampMs: Long) = Unit
        override fun getRemoveSponsors(): Boolean = true
        override fun setRemoveSponsors(enabled: Boolean) = Unit
        override fun getEmbedAudioMetadata(): Boolean = false
        override fun setEmbedAudioMetadata(enabled: Boolean) = Unit
        override fun getAudioBitrate(): AudioBitrate = AudioBitrate.K320
        override fun setAudioBitrate(bitrate: AudioBitrate) = Unit
        override fun isEmbedLyricsEnabled(): Boolean = false
        override fun setEmbedLyricsEnabled(enabled: Boolean) = Unit
        override fun getPreferredAudioLanguage(): MediaLanguagePreference = MediaLanguagePreference.RU
        override fun setPreferredAudioLanguage(language: MediaLanguagePreference) = Unit
        override fun getPreferredSubtitleLanguage(): MediaLanguagePreference = MediaLanguagePreference.EN
        override fun setPreferredSubtitleLanguage(language: MediaLanguagePreference) = Unit
      }

    val options =
      ClipboardQuickDownloadActivity.buildQuickDownloadOptions(
        url = "https://example.com/video",
        prefs = prefs,
      )

    assertEquals("https://example.com/video", options.url)
    assertEquals(VideoQuality.P720, options.quality)
    assertEquals(AudioFormat.MP3, options.audioFormat)
    assertEquals(true, options.includeSubtitles)
    assertEquals(true, options.removeSponsors)
    assertEquals(false, options.embedAudioMetadata)
    assertEquals(AudioBitrate.K320, options.audioBitrate)
    assertEquals(false, options.embedLyrics)
    assertEquals(MediaLanguagePreference.RU, options.audioLanguage)
    assertEquals(MediaLanguagePreference.EN, options.subtitleLanguage)
    assertEquals(DownloadOrigin.DOWNLOADER, options.origin)
  }
}

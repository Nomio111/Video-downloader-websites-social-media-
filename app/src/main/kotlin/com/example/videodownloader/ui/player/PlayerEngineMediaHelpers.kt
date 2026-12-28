package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.videodownloader.data.DownloadedItem

/**
 * Stateless construction and track-preference helpers extracted from [UnifiedPlayerEngine].
 */
@OptIn(UnstableApi::class)
internal object PlayerEngineMediaHelpers {
  fun buildSingleMediaItem(
    entry: DownloadedItem,
    subtitleConfig: MediaItem.SubtitleConfiguration?,
  ): MediaItem =
    MediaItem.Builder()
      .setMediaId(entry.id)
      .setUri(Uri.parse(entry.contentUri))
      .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.fileName).build())
      .apply {
        if (StreamPlaybackHelper.isStreamItemId(entry.id) && entry.mimeType.isNotBlank()) {
          setMimeType(entry.mimeType)
        }
        if (subtitleConfig != null) {
          setSubtitleConfigurations(listOf(subtitleConfig))
        }
      }
      .build()

  fun createExoPlayer(
    context: Context,
    preferSoftwareDecoder: Boolean,
    pauseOnAudioUnplug: Boolean = true,
  ): ExoPlayer {
    val renderersFactory =
      DefaultRenderersFactory(context).apply {
        setEnableDecoderFallback(true)
        if (preferSoftwareDecoder) {
          setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            MediaCodecSelector.DEFAULT
              .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
              .sortedBy { info -> if (PlayerErrorHelper.isSoftwareCodecName(info.name)) 0 else 1 }
          }
        }
      }
    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    return ExoPlayer.Builder(context, renderersFactory)
      .setMediaSourceFactory(DynamicStreamMediaSourceFactory(context))
      .setAudioAttributes(audioAttrs, true)
      .setHandleAudioBecomingNoisy(pauseOnAudioUnplug)
      .setWakeMode(C.WAKE_MODE_NETWORK)
      .build()
  }

  /**
   * Attempts to apply saved series audio/subtitle preferences against [tracks].
   * Returns `true` if tracks were populated and preferences were processed (caller should record
   * the item key so this runs only once per item).
   */
  fun applySeriesTrackPrefsIfReady(
    exo: ExoPlayer,
    tracks: Tracks,
    pref: SeriesPlaybackPref,
  ): Boolean {
    val audioSlots = mutableListOf<Triple<Int, Int, TrackCandidate>>()
    val textSlots = mutableListOf<Triple<Int, Int, TrackCandidate>>()
    tracks.groups.forEachIndexed { groupIdx, group ->
      when (group.type) {
        C.TRACK_TYPE_AUDIO ->
          for (t in 0 until group.length) {
            val f = group.getTrackFormat(t)
            audioSlots += Triple(groupIdx, t, TrackCandidate(f.language, f.label))
          }
        C.TRACK_TYPE_TEXT ->
          for (t in 0 until group.length) {
            val f = group.getTrackFormat(t)
            textSlots += Triple(groupIdx, t, TrackCandidate(f.language, f.label))
          }
      }
    }
    if (audioSlots.isEmpty() && textSlots.isEmpty()) return false

    val builder = exo.trackSelectionParameters.buildUpon()
    var changed = false

    val audioMatch =
      SeriesPlaybackHelper.matchTrackIndex(
        candidates = audioSlots.map { it.third },
        targetLang = pref.audioLang,
        targetLabel = pref.audioLabel,
      )
    if (audioMatch != null) {
      val (gIdx, tIdx, _) = audioSlots[audioMatch]
      builder.setOverrideForType(TrackSelectionOverride(tracks.groups[gIdx].mediaTrackGroup, tIdx))
      changed = true
    }

    when (pref.subtitleMode) {
      SeriesSubtitleMode.OFF -> {
        builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        changed = true
      }
      SeriesSubtitleMode.TRACK -> {
        val subMatch =
          SeriesPlaybackHelper.matchTrackIndex(
            candidates = textSlots.map { it.third },
            targetLang = pref.subtitleLang,
            targetLabel = pref.subtitleLabel,
          )
        if (subMatch != null) {
          val (gIdx, tIdx, _) = textSlots[subMatch]
          builder
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(tracks.groups[gIdx].mediaTrackGroup, tIdx))
          changed = true
        }
      }
      SeriesSubtitleMode.DEFAULT -> Unit
    }

    if (changed) {
      exo.trackSelectionParameters = builder.build()
    }
    return true
  }
}

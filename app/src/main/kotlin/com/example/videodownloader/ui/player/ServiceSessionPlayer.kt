package com.example.videodownloader.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import java.util.IdentityHashMap

/**
 * ForwardingPlayer that wraps EVERY registered [Player.Listener] so raw ExoPlayer metadata
 * or command emissions never overwrite custom artwork/title or playlist prev/next availability.
 */
@OptIn(UnstableApi::class)
internal class ServiceSessionPlayer(
  delegate: Player,
  private val onPrevious: () -> Unit,
  private val onNext: () -> Unit,
  private val onSetRepeat: (Int) -> Unit,
  private val onSetShuffle: (Boolean) -> Unit,
  private val onSetSpeed: (Float) -> Unit,
) : ForwardingPlayer(delegate) {
  private val wrappedListeners = IdentityHashMap<Player.Listener, Player.Listener>()

  @Volatile
  private var customMetadata: MediaMetadata = MediaMetadata.EMPTY

  @Volatile
  private var canPrevFlag: Boolean = false

  @Volatile
  private var canNextFlag: Boolean = false

  fun updateState(
    title: String,
    artworkBytes: ByteArray?,
    canPrev: Boolean,
    canNext: Boolean,
  ) {
    val prevChanged = canPrevFlag != canPrev
    val nextChanged = canNextFlag != canNext
    canPrevFlag = canPrev
    canNextFlag = canNext
    val nextMeta =
      MediaMetadata.Builder()
        .setTitle(title)
        .apply {
          if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
          }
        }
        .build()
    customMetadata = nextMeta
    val commands = availableCommands
    val snapshot = synchronized(wrappedListeners) { wrappedListeners.keys.toList() }
    snapshot.forEach { listener ->
      listener.onMediaMetadataChanged(nextMeta)
      if (prevChanged || nextChanged) {
        listener.onAvailableCommandsChanged(commands)
      }
    }
  }

  override fun addListener(listener: Player.Listener) {
    val proxy =
      object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
          listener.onEvents(this@ServiceSessionPlayer, events)
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
          // Never allow raw ExoPlayer metadata to clobber custom title/artwork.
          listener.onMediaMetadataChanged(customMetadata)
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
          listener.onAvailableCommandsChanged(this@ServiceSessionPlayer.availableCommands)
        }

        override fun onPlaybackStateChanged(playbackState: Int) = listener.onPlaybackStateChanged(playbackState)

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) =
          listener.onPlayWhenReadyChanged(playWhenReady, reason)

        override fun onIsPlayingChanged(isPlaying: Boolean) = listener.onIsPlayingChanged(isPlaying)

        override fun onIsLoadingChanged(isLoading: Boolean) = listener.onIsLoadingChanged(isLoading)

        override fun onPositionDiscontinuity(
          oldPosition: Player.PositionInfo,
          newPosition: Player.PositionInfo,
          reason: Int,
        ) = listener.onPositionDiscontinuity(oldPosition, newPosition, reason)

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) =
          listener.onMediaItemTransition(mediaItem, reason)

        override fun onTimelineChanged(timeline: Timeline, reason: Int) =
          listener.onTimelineChanged(timeline, reason)

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) =
          listener.onPlaybackParametersChanged(playbackParameters)

        override fun onRepeatModeChanged(repeatMode: Int) = listener.onRepeatModeChanged(repeatMode)

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) =
          listener.onShuffleModeEnabledChanged(shuffleModeEnabled)

        override fun onPlayerError(error: PlaybackException) = listener.onPlayerError(error)

        override fun onVolumeChanged(volume: Float) = listener.onVolumeChanged(volume)

        override fun onAudioAttributesChanged(audioAttributes: AudioAttributes) =
          listener.onAudioAttributesChanged(audioAttributes)

        override fun onTracksChanged(tracks: Tracks) = listener.onTracksChanged(tracks)

        override fun onVideoSizeChanged(videoSize: VideoSize) = listener.onVideoSizeChanged(videoSize)
      }
    val prevProxy = synchronized(wrappedListeners) { wrappedListeners.put(listener, proxy) }
    if (prevProxy != null) {
      super.removeListener(prevProxy)
    }
    super.addListener(proxy)
  }

  override fun removeListener(listener: Player.Listener) {
    val proxy = synchronized(wrappedListeners) { wrappedListeners.remove(listener) }
    if (proxy != null) {
      super.removeListener(proxy)
    }
  }

  override fun getMediaMetadata(): MediaMetadata = customMetadata

  override fun getAvailableCommands(): Player.Commands =
    super.getAvailableCommands()
      .buildUpon()
      .apply {
        if (canPrevFlag) {
          add(Player.COMMAND_SEEK_TO_PREVIOUS)
          add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        } else {
          remove(Player.COMMAND_SEEK_TO_PREVIOUS)
          remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        }
        if (canNextFlag) {
          add(Player.COMMAND_SEEK_TO_NEXT)
          add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        } else {
          remove(Player.COMMAND_SEEK_TO_NEXT)
          remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        }
      }
      .build()

  override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

  override fun hasPreviousMediaItem(): Boolean = canPrevFlag

  override fun hasNextMediaItem(): Boolean = canNextFlag

  override fun seekToPrevious() {
    if (canPrevFlag) onPrevious()
  }

  override fun seekToPreviousMediaItem() {
    if (canPrevFlag) onPrevious()
  }

  override fun seekToNext() {
    if (canNextFlag) onNext()
  }

  override fun seekToNextMediaItem() {
    if (canNextFlag) onNext()
  }

  override fun setRepeatMode(repeatMode: Int) = onSetRepeat(repeatMode)

  override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) = onSetShuffle(shuffleModeEnabled)

  override fun setPlaybackSpeed(speed: Float) = onSetSpeed(speed)

  override fun setPlaybackParameters(playbackParameters: PlaybackParameters) = onSetSpeed(playbackParameters.speed)
}

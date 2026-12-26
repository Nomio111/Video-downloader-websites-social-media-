package com.example.videodownloader.ui.player

import androidx.compose.runtime.Composable
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.DownloadedItem

/**
 * Hosts all modal dialogs and bottom sheets triggered from [InAppMediaPlayerDialog].
 */
@Composable
internal fun PlayerDialogModalsHost(
  showTracksDialog: Boolean,
  showPlaylistSheet: Boolean,
  showAbCutDialog: Boolean,
  showVolumeBoostDialog: Boolean,
  showBookmarksDialog: Boolean,
  showSleepTimerDialog: Boolean,
  showSpeedDialog: Boolean,
  currentItem: DownloadedItem,
  currentPlaylist: List<DownloadedItem>,
  playCounts: Map<String, Int>,
  recentExternals: List<DownloadedItem>,
  audioTrackItems: List<PlayerTrackItem>,
  subtitleTrackItems: List<PlayerTrackItem>,
  subtitlesDisabled: Boolean,
  subtitleFontSize: SubtitleFontSize,
  externalSubtitleName: String?,
  subtitleOffsetMs: Long,
  currentPositionMs: Long,
  durationMs: Long,
  markAMs: Long?,
  markBMs: Long?,
  abLoopEnabled: Boolean,
  volumeBoostPercent: Int,
  bookmarks: List<VideoBookmark>,
  sleepTimerRemainingSec: Int?,
  playbackSpeed: Float,
  onSelectItem: (DownloadedItem) -> Unit,
  onOpenDeviceFile: (() -> Unit)?,
  onClearRecentExternals: () -> Unit,
  onSubtitleFontSizeChange: (SubtitleFontSize) -> Unit,
  onLoadExternalSubtitle: () -> Unit,
  onCutRange: ((DownloadedItem, DownloadTimeRange, Boolean) -> Unit)?,
  onCutStartedHint: () -> Unit,
  onAddBookmark: (Long, String) -> Unit,
  onDeleteBookmark: (VideoBookmark) -> Unit,
  onSelectSleepTimerMinutes: (Int?) -> Unit,
  onDismissTracks: () -> Unit,
  onDismissPlaylist: () -> Unit,
  onDismissAbCut: () -> Unit,
  onDismissVolumeBoost: () -> Unit,
  onDismissBookmarks: () -> Unit,
  onDismissSleepTimer: () -> Unit,
  onDismissSpeed: () -> Unit,
) {
  if (showTracksDialog) {
    PlayerTracksDialog(
      audioTracks = audioTrackItems,
      subtitleTracks = subtitleTrackItems,
      subtitlesDisabled = subtitlesDisabled,
      subtitleFontSize = subtitleFontSize,
      externalSubtitleName = externalSubtitleName,
      subtitleOffsetMs = subtitleOffsetMs,
      onSubtitleOffsetChange = { nextOffset ->
        UnifiedPlayerEngine.setSubtitleOffset(nextOffset)
      },
      onSelectAudio = { selected ->
        UnifiedPlayerEngine.selectAudioTrack(selected)
      },
      onSelectSubtitle = { selected ->
        UnifiedPlayerEngine.selectSubtitleTrack(selected)
      },
      onDisableSubtitles = {
        UnifiedPlayerEngine.disableSubtitles()
      },
      onSubtitleFontSizeChange = onSubtitleFontSizeChange,
      onLoadExternalSubtitle = onLoadExternalSubtitle,
      onDismiss = onDismissTracks,
    )
  }

  if (showPlaylistSheet) {
    PlayerPlaylistSheet(
      playlist = currentPlaylist,
      currentItemId = currentItem.id,
      playCounts = playCounts,
      recentExternals = recentExternals,
      onSelect = { target ->
        if (target.id != currentItem.id) {
          UnifiedPlayerEngine.selectItem(target)
          onSelectItem(target)
        }
      },
      onOpenDeviceFile = onOpenDeviceFile,
      onClearRecentExternals = onClearRecentExternals,
      onDismiss = onDismissPlaylist,
    )
  }

  if (showAbCutDialog && onCutRange != null) {
    PlayerAbCutDialog(
      currentPositionMs = currentPositionMs,
      durationMs = durationMs,
      markAMs = markAMs,
      markBMs = markBMs,
      abLoopEnabled = abLoopEnabled,
      onToggleAbLoop = { UnifiedPlayerEngine.toggleAbLoop() },
      onSetMarkA = { UnifiedPlayerEngine.setMarkA(it) },
      onSetMarkB = { UnifiedPlayerEngine.setMarkB(it) },
      onClearMarks = { UnifiedPlayerEngine.clearAbMarks() },
      onCutClip = { range ->
        onCutRange(currentItem, range, false)
        onCutStartedHint()
      },
      onCutGif = { range ->
        onCutRange(currentItem, range, true)
        onCutStartedHint()
      },
      onDismiss = onDismissAbCut,
    )
  }

  if (showVolumeBoostDialog) {
    PlayerVolumeBoostDialog(
      currentPercent = volumeBoostPercent,
      onPercentChange = { nextPercent ->
        UnifiedPlayerEngine.setVolumeBoostPercent(nextPercent)
      },
      onDismiss = onDismissVolumeBoost,
    )
  }

  if (showBookmarksDialog) {
    PlayerBookmarksDialog(
      bookmarks = bookmarks,
      currentPositionMs = currentPositionMs,
      onAddBookmark = onAddBookmark,
      onJumpTo = { bm ->
        UnifiedPlayerEngine.seekTo(bm.positionMs)
      },
      onDelete = onDeleteBookmark,
      onDismiss = onDismissBookmarks,
    )
  }

  if (showSleepTimerDialog) {
    PlayerSleepTimerDialog(
      remainingSeconds = sleepTimerRemainingSec,
      onSelectMinutes = onSelectSleepTimerMinutes,
      onDismiss = onDismissSleepTimer,
    )
  }

  if (showSpeedDialog) {
    PlayerSpeedDialog(
      currentSpeed = playbackSpeed,
      onSpeedChange = { nextSpeed ->
        UnifiedPlayerEngine.setPlaybackSpeed(nextSpeed)
      },
      onDismiss = onDismissSpeed,
    )
  }
}

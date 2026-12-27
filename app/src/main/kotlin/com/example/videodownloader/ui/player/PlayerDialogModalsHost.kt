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
  subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
  externalSubtitleName: String?,
  subtitleOffsetMs: Long,
  dualSubtitleSource: DualSubtitleSource? = null,
  dualSubtitlePosition: DualSubtitlePosition = DualSubtitlePosition.ABOVE_PRIMARY,
  dualSubtitleOffsetMs: Long = 0L,
  currentPositionMs: Long,
  durationMs: Long,
  markAMs: Long?,
  markBMs: Long?,
  abLoopEnabled: Boolean,
  volumeBoostPercent: Int,
  equalizerSettings: EqualizerSettings = EqualizerSettings(),
  equalizerBands: List<EqualizerBandInfo> = emptyList(),
  equalizerSupported: Boolean = true,
  bookmarks: List<VideoBookmark>,
  sleepTimerRemainingSec: Int?,
  playbackSpeed: Float,
  onSelectItem: (DownloadedItem) -> Unit,
  onOpenDeviceFile: (() -> Unit)?,
  onClearRecentExternals: () -> Unit,
  onSubtitleFontSizeChange: (SubtitleFontSize) -> Unit,
  onSubtitleStyleChange: (SubtitleStyleSettings) -> Unit = {},
  onLoadExternalSubtitle: () -> Unit,
  onOpenOnlineSubtitleSearch: () -> Unit = {},
  onOpenOfflineSubtitleGenerator: () -> Unit = {},
  onSelectDualSubtitle: (DualSubtitleSource?) -> Unit = {},
  onLoadExternalDualSubtitle: () -> Unit = {},
  onDualSubtitlePositionChange: (DualSubtitlePosition) -> Unit = {},
  onDualSubtitleOffsetChange: (Long) -> Unit = {},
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
      subtitleStyle = subtitleStyle,
      externalSubtitleName = externalSubtitleName,
      subtitleOffsetMs = subtitleOffsetMs,
      dualSubtitleSource = dualSubtitleSource,
      dualSubtitlePosition = dualSubtitlePosition,
      dualSubtitleOffsetMs = dualSubtitleOffsetMs,
      onSubtitleOffsetChange = { nextOffset ->
        UnifiedPlayerEngine.setSubtitleOffset(nextOffset)
      },
      onSubtitleStyleChange = onSubtitleStyleChange,
      onSelectDualSubtitle = onSelectDualSubtitle,
      onLoadExternalDualSubtitle = onLoadExternalDualSubtitle,
      onDualSubtitlePositionChange = onDualSubtitlePositionChange,
      onDualSubtitleOffsetChange = onDualSubtitleOffsetChange,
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
      onOpenOnlineSubtitleSearch = onOpenOnlineSubtitleSearch,
      onOpenOfflineSubtitleGenerator = onOpenOfflineSubtitleGenerator,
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
      equalizerSettings = equalizerSettings,
      equalizerBands = equalizerBands,
      equalizerSupported = equalizerSupported,
      onPercentChange = { nextPercent ->
        UnifiedPlayerEngine.setVolumeBoostPercent(nextPercent)
      },
      onEqualizerChange = { nextEq ->
        UnifiedPlayerEngine.setEqualizerSettings(nextEq)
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

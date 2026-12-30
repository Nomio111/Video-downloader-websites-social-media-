package com.example.videodownloader.ui.player

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.blockParentHorizontalPager

/** Immutable UI state consumed by [PlayerControlsOverlay] in both production and @Preview. */
internal data class PlayerControlsOverlayState(
  val title: String,
  val contentUri: String,
  val isAudioOnly: Boolean,
  val isStream: Boolean,
  val isPlaying: Boolean,
  val isBuffering: Boolean,
  val isMuted: Boolean,
  val playbackSpeed: Float,
  val repeatCycle: RepeatCycle,
  val shuffleEnabled: Boolean,
  val backgroundVideoAudioEnabled: Boolean,
  val pipControlMode: PipControlMode,
  val currentPositionMs: Long,
  val durationMs: Long,
  val isSeeking: Boolean,
  val seekSliderValue: Float,
  val playlistSize: Int,
  val currentIndex: Int,
  val playCount: Int,
  val canPrev: Boolean,
  val canNext: Boolean,
  val canOpenPlaylist: Boolean,
  val canShowTracks: Boolean,
  val tracksHighlighted: Boolean,
  val canCast: Boolean = false,
  val isCasting: Boolean = false,
  val canRotate: Boolean,
  val canTogglePipMode: Boolean,
  val canEnterPip: Boolean,
  val canCutRange: Boolean,
  val hasOpenDeviceFile: Boolean,
  val quickChipsExpanded: Boolean,
  val showTopOverflowMenu: Boolean,
  val sleepTimerRemainingSec: Int?,
  val volumeBoostPercent: Int,
  val equalizerEnabled: Boolean = false,
  val seekStepSeconds: Int = SeekStepHelper.DEFAULT_STEP_SECONDS,
  val showGestureBrightnessHint: Boolean = true,
  val showGestureSeekHint: Boolean = true,
  val showGestureVolumeHint: Boolean = true,
  val bookmarkPositionsMs: List<Long>,
  val markAMs: Long?,
  val markBMs: Long?,
)

/** Action callbacks invoked by [PlayerControlsOverlay]. */
internal data class PlayerControlsOverlayCallbacks(
  val onDismiss: () -> Unit = {},
  val onOpenPlaylist: () -> Unit = {},
  val onOpenTracks: () -> Unit = {},
  val onOpenTvCast: () -> Unit = {},
  val onCycleResizeMode: () -> Unit = {},
  val onShowTopOverflowMenuChange: (Boolean) -> Unit = {},
  val onOpenSleepTimer: () -> Unit = {},
  val onOpenVolumeBoost: () -> Unit = {},
  val onOpenBookmarks: () -> Unit = {},
  val onToggleBackgroundAudio: () -> Unit = {},
  val onCyclePipControlMode: () -> Unit = {},
  val onCycleSeekStep: () -> Unit = {},
  val onStepFrameBackward: () -> Unit = {},
  val onStepFrameForward: () -> Unit = {},
  val onOpenDeviceFile: () -> Unit = {},
  val onOpenBehaviorSettings: () -> Unit = {},
  val onOpenMediaStats: () -> Unit = {},
  val onOpenSubtitleDownload: () -> Unit = {},
  val onShare: () -> Unit = {},
  val onOpenExternal: () -> Unit = {},
  val onToggleRotate: () -> Unit = {},
  val onLockControls: () -> Unit = {},
  val onToggleMute: () -> Unit = {},
  val onOpenSpeedDialog: () -> Unit = {},
  val onToggleQuickChips: () -> Unit = {},
  val onCycleRepeat: () -> Unit = {},
  val onToggleShuffle: () -> Unit = {},
  val onOpenAbCut: () -> Unit = {},
  val onTogglePlayPause: () -> Unit = {},
  val onCaptureScreenshot: () -> Unit = {},
  val onSeekChange: (Float) -> Unit = {},
  val onSeekFinished: () -> Unit = {},
  val onSelectPrevious: () -> Unit = {},
  val onSelectNext: () -> Unit = {},
  val onEnterPip: () -> Unit = {},
)

/**
 * Single source of truth for the in-app player controls overlay.
 * Rendered directly by [InAppMediaPlayerDialog] and by Compose `@Preview`s in `PlayerControlsPreview.kt`.
 */
@Composable
internal fun PlayerControlsOverlay(
  state: PlayerControlsOverlayState,
  callbacks: PlayerControlsOverlayCallbacks,
  modifier: Modifier = Modifier,
  isLandscapeOverlay: Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE,
) {
  val chipSize = if (isLandscapeOverlay) 32.dp else 38.dp
  val chipIconSize = if (isLandscapeOverlay) 18.dp else 20.dp
  val chipRotateIconSize = if (isLandscapeOverlay) 16.dp else 18.dp
  val chipCornerRadius = if (isLandscapeOverlay) 16.dp else 19.dp
  val chipGap = if (isLandscapeOverlay) 8.dp else 10.dp
  val chevronSize = if (isLandscapeOverlay) 28.dp else 32.dp
  val playCircleSize = if (isLandscapeOverlay) 46.dp else 58.dp
  val playIconSize = if (isLandscapeOverlay) 26.dp else 32.dp
  val navBtnSize = if (isLandscapeOverlay) 38.dp else 46.dp
  val navIconSize = if (isLandscapeOverlay) 26.dp else 32.dp
  val sideBtnSize = if (isLandscapeOverlay) 36.dp else 42.dp
  val sideIconSize = if (isLandscapeOverlay) 21.dp else 24.dp

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                Color(0xFF1E1B24).copy(alpha = 0.74f),
                Color.Transparent,
                Color.Transparent,
                Color(0xFF1E1B24).copy(alpha = 0.84f),
              ),
          ),
        )
        .safeDrawingPadding(),
  ) {
    // Top bar (row 1): Back, Title, Clock/Battery (landscape), Subtitles, Resize, Playlist, More
    Column(
      modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = if (isLandscapeOverlay) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = callbacks.onDismiss, modifier = Modifier.size(if (isLandscapeOverlay) 36.dp else 40.dp)) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close), tint = Color.White)
        }
        Column(
          modifier =
            Modifier
              .weight(1f)
              .padding(horizontal = 4.dp)
              .clickable(enabled = state.canOpenPlaylist) { callbacks.onOpenPlaylist() },
        ) {
          Text(
            text = state.title,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val subtitleMeta =
            listOfNotNull(
              if (state.playlistSize > 1) "${state.currentIndex + 1} / ${state.playlistSize}" else null,
              if (state.playCount > 1) stringResource(R.string.player_plays_count, state.playCount) else null,
            ).joinToString(" • ")
          if (subtitleMeta.isNotEmpty()) {
            Text(
              text = subtitleMeta,
              color = Color.White.copy(alpha = 0.72f),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (isLandscapeOverlay && !state.isAudioOnly) {
          PlayerClockBatteryBadge(modifier = Modifier.padding(end = 4.dp))
        }
        if (state.canCast) {
          IconButton(onClick = callbacks.onOpenTvCast, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = if (state.isCasting) Icons.Default.CastConnected else Icons.Default.Cast,
              contentDescription = stringResource(R.string.player_tv_cast_title),
              tint = if (state.isCasting) MaterialTheme.colorScheme.primary else Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        if (state.canShowTracks) {
          IconButton(onClick = callbacks.onOpenTracks, modifier = Modifier.size(38.dp)) {
            Icon(
              Icons.Default.Subtitles,
              contentDescription = stringResource(R.string.player_tracks_title),
              tint = if (state.tracksHighlighted) MaterialTheme.colorScheme.primary else Color.White,
              modifier = Modifier.size(23.dp),
            )
          }
        }
        if (!state.isAudioOnly) {
          IconButton(onClick = callbacks.onCycleResizeMode, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = Icons.Default.AspectRatio,
              contentDescription = stringResource(R.string.player_resize),
              tint = Color.White,
              modifier = Modifier.size(23.dp),
            )
          }
        }
        if (state.canOpenPlaylist) {
          IconButton(onClick = callbacks.onOpenPlaylist, modifier = Modifier.size(38.dp)) {
            Icon(
              Icons.AutoMirrored.Filled.QueueMusic,
              contentDescription = stringResource(R.string.player_playlist_title, state.playlistSize),
              tint = Color.White,
              modifier = Modifier.size(23.dp),
            )
          }
        }
        Box {
          IconButton(onClick = { callbacks.onShowTopOverflowMenuChange(true) }, modifier = Modifier.size(38.dp)) {
            Icon(
              Icons.Default.MoreVert,
              contentDescription = stringResource(R.string.action_more),
              tint = Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
          DropdownMenu(
            expanded = state.showTopOverflowMenu,
            onDismissRequest = { callbacks.onShowTopOverflowMenuChange(false) },
            shape = AppDropdownShape,
          ) {
            if (state.canOpenPlaylist) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_playlist_title, state.playlistSize)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                onClick = {
                  callbacks.onShowTopOverflowMenuChange(false)
                  callbacks.onOpenPlaylist()
                },
              )
            }
            DropdownMenuItem(
              text = {
                val left = state.sleepTimerRemainingSec
                val label =
                  if (left != null) {
                    "${stringResource(R.string.player_sleep_timer)} (${PlayerTimerAndTrackHelper.formatSleepTimerRemaining(left)})"
                  } else {
                    stringResource(R.string.player_sleep_timer)
                  }
                Text(label)
              },
              leadingIcon = {
                Icon(
                  Icons.Default.Timer,
                  contentDescription = null,
                  tint = if (state.sleepTimerRemainingSec != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenSleepTimer()
              },
            )
            DropdownMenuItem(
              text = {
                val label =
                  if (state.volumeBoostPercent > 100) {
                    "${stringResource(R.string.player_volume_boost)} (${VolumeBoostHelper.formatPercentLabel(state.volumeBoostPercent)})"
                  } else {
                    stringResource(R.string.player_volume_boost)
                  }
                Text(label)
              },
              leadingIcon = {
                Icon(
                  Icons.Default.GraphicEq,
                  contentDescription = null,
                  tint = if (state.volumeBoostPercent > 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenVolumeBoost()
              },
            )
            DropdownMenuItem(
              text = {
                val label =
                  if (state.bookmarkPositionsMs.isNotEmpty()) {
                    "${stringResource(R.string.player_bookmarks_title)} (${state.bookmarkPositionsMs.size})"
                  } else {
                    stringResource(R.string.player_bookmarks_title)
                  }
                Text(label)
              },
              leadingIcon = {
                Icon(
                  Icons.Default.BookmarkAdd,
                  contentDescription = null,
                  tint = if (state.bookmarkPositionsMs.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenBookmarks()
              },
            )
            if (!state.isAudioOnly) {
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (state.backgroundVideoAudioEnabled) {
                        R.string.player_background_audio_on
                      } else {
                        R.string.player_background_audio_off
                      },
                    ),
                  )
                },
                leadingIcon = {
                  Icon(
                    Icons.Default.Headphones,
                    contentDescription = null,
                    tint = if (state.backgroundVideoAudioEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  )
                },
                onClick = {
                  callbacks.onShowTopOverflowMenuChange(false)
                  callbacks.onToggleBackgroundAudio()
                },
              )
            }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_seek_step_label, state.seekStepSeconds)) },
                leadingIcon = { Icon(Icons.Default.FastForward, contentDescription = null) },
                onClick = callbacks.onCycleSeekStep,
              )
            if (state.canTogglePipMode) {
              DropdownMenuItem(
                text = {
                  val modeText =
                    when (state.pipControlMode) {
                      PipControlMode.SEEK -> stringResource(R.string.player_pip_mode_seek)
                      PipControlMode.PLAYLIST -> stringResource(R.string.player_pip_mode_playlist)
                      PipControlMode.MUTE_AND_SKIP -> stringResource(R.string.player_pip_mode_mute)
                    }
                  Text(stringResource(R.string.player_pip_mode_label, modeText))
                },
                leadingIcon = {
                  Icon(Icons.Default.PictureInPictureAlt, contentDescription = null)
                },
                onClick = callbacks.onCyclePipControlMode,
              )
            }
            if (state.hasOpenDeviceFile) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_open_device_file)) },
                leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                onClick = {
                  callbacks.onShowTopOverflowMenuChange(false)
                  callbacks.onOpenDeviceFile()
                },
              )
            }
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_behavior_title)) },
              leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenBehaviorSettings()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_sub_dl_title)) },
              leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null) },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenSubtitleDownload()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_stats_title)) },
              leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenMediaStats()
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_share)) },
              leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onShare()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
              onClick = {
                callbacks.onShowTopOverflowMenuChange(false)
                callbacks.onOpenExternal()
              },
            )
          }
        }
      }

      // Row 2: circular quick-action chips (Rotate / Lock / Mute / Background / Speed / toggle chevron + animated extras)
      val chipBorderInactive = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
      val chipBorderActive = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .blockParentHorizontalPager()
            .horizontalScroll(rememberScrollState())
            .padding(
              start = 12.dp,
              end = 12.dp,
              top = if (isLandscapeOverlay) 0.dp else 2.dp,
              bottom = if (isLandscapeOverlay) 2.dp else 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(chipGap),
      ) {
        if (state.canRotate) {
          Surface(
            color = Color.White.copy(alpha = 0.14f),
            shape = CircleShape,
            border = chipBorderInactive,
            modifier = Modifier.size(chipSize),
            onClick = callbacks.onToggleRotate,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Default.ScreenRotation,
                contentDescription = stringResource(R.string.player_rotate),
                tint = Color.White,
                modifier = Modifier.size(chipRotateIconSize),
              )
            }
          }
        }
        Surface(
          color = Color.White.copy(alpha = 0.14f),
          shape = CircleShape,
          border = chipBorderInactive,
          modifier = Modifier.size(chipSize),
          onClick = callbacks.onLockControls,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Outlined.Lock,
              contentDescription = stringResource(R.string.player_lock_controls),
              tint = Color.White,
              modifier = Modifier.size(chipRotateIconSize),
            )
          }
        }
        Surface(
          color = if (state.isMuted) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
          shape = CircleShape,
          border = if (state.isMuted) chipBorderActive else chipBorderInactive,
          modifier = Modifier.size(chipSize),
          onClick = callbacks.onToggleMute,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (state.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
              contentDescription = stringResource(R.string.player_mute),
              tint = Color.White,
              modifier = Modifier.size(chipIconSize),
            )
          }
        }
        if (!state.isAudioOnly) {
          Surface(
            color = if (state.backgroundVideoAudioEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
            shape = CircleShape,
            border = if (state.backgroundVideoAudioEnabled) chipBorderActive else chipBorderInactive,
            modifier = Modifier.size(chipSize),
            onClick = callbacks.onToggleBackgroundAudio,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Default.Headphones,
                contentDescription = stringResource(
                  if (state.backgroundVideoAudioEnabled) R.string.player_background_audio_on else R.string.player_background_audio_off,
                ),
                tint = Color.White,
                modifier = Modifier.size(chipIconSize),
              )
            }
          }
        }
        Surface(
          color = if (state.playbackSpeed != 1f) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
          shape = CircleShape,
          border = if (state.playbackSpeed != 1f) chipBorderActive else chipBorderInactive,
          modifier = Modifier.size(chipSize),
          onClick = callbacks.onOpenSpeedDialog,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = PlayerSpeedHelper.formatSpeedLabel(state.playbackSpeed).uppercase(),
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }
        // Pinned right after 1X so collapsing stays one tap away without scrolling
        Surface(
          color = Color.White.copy(alpha = 0.14f),
          shape = CircleShape,
          border = chipBorderInactive,
          modifier = Modifier.size(chevronSize),
          onClick = callbacks.onToggleQuickChips,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector =
                if (state.quickChipsExpanded) {
                  Icons.AutoMirrored.Filled.KeyboardArrowLeft
                } else {
                  Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
              contentDescription = stringResource(R.string.action_more),
              tint = Color.White,
              modifier = Modifier.size(if (isLandscapeOverlay) 16.dp else 18.dp),
            )
          }
        }
        AnimatedVisibility(
          visible = state.quickChipsExpanded,
          enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
          exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(chipGap),
          ) {
            Surface(
              color = if (state.repeatCycle != RepeatCycle.OFF) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
              shape = CircleShape,
              border = if (state.repeatCycle != RepeatCycle.OFF) chipBorderActive else chipBorderInactive,
              modifier = Modifier.size(chipSize),
              onClick = callbacks.onCycleRepeat,
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (state.repeatCycle == RepeatCycle.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                  contentDescription =
                    when (state.repeatCycle) {
                      RepeatCycle.OFF -> stringResource(R.string.player_repeat_off)
                      RepeatCycle.ALL -> stringResource(R.string.player_repeat_all)
                      RepeatCycle.ONE -> stringResource(R.string.player_repeat_one)
                    },
                  tint = Color.White,
                  modifier = Modifier.size(chipIconSize),
                )
              }
            }
            if (state.playlistSize > 1) {
              Surface(
                color = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                border = if (state.shuffleEnabled) chipBorderActive else chipBorderInactive,
                modifier = Modifier.size(chipSize),
                onClick = callbacks.onToggleShuffle,
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    Icons.Default.Shuffle,
                    contentDescription = stringResource(R.string.player_shuffle),
                    tint = Color.White,
                    modifier = Modifier.size(chipIconSize),
                  )
                }
              }
            }
            val sleepLeft = state.sleepTimerRemainingSec
            Surface(
              color = if (sleepLeft != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(chipCornerRadius),
              border = if (sleepLeft != null) chipBorderActive else chipBorderInactive,
              modifier = Modifier.height(chipSize),
              onClick = callbacks.onOpenSleepTimer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = if (sleepLeft != null) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  Icons.Default.Timer,
                  contentDescription = stringResource(R.string.player_sleep_timer),
                  tint = Color.White,
                  modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                )
                if (sleepLeft != null) {
                  Text(
                    text = PlayerTimerAndTrackHelper.formatSleepTimerRemaining(sleepLeft),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
            if (state.canCutRange) {
              val abActive = state.markAMs != null || state.markBMs != null
              Surface(
                color = if (abActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(chipCornerRadius),
                border = if (abActive) chipBorderActive else chipBorderInactive,
                modifier = Modifier.height(chipSize),
                onClick = callbacks.onOpenAbCut,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = if (abActive) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    Icons.Default.ContentCut,
                    contentDescription = stringResource(R.string.player_ab_cut),
                    tint = Color.White,
                    modifier = Modifier.size(if (isLandscapeOverlay) 16.dp else 18.dp),
                  )
                  if (abActive) {
                    Text(
                      text = if (state.markBMs != null) "A–B" else "A",
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
            val boostActive = state.volumeBoostPercent > 100
            Surface(
              color = if (boostActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(chipCornerRadius),
              border = if (boostActive) chipBorderActive else chipBorderInactive,
              modifier = Modifier.height(chipSize),
              onClick = callbacks.onOpenVolumeBoost,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = if (boostActive) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  Icons.Default.GraphicEq,
                  contentDescription = stringResource(R.string.player_volume_boost),
                  tint = Color.White,
                  modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                )
                if (boostActive) {
                  Text(
                    text = VolumeBoostHelper.formatPercentLabel(state.volumeBoostPercent),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
            val hasBookmarks = state.bookmarkPositionsMs.isNotEmpty()
            Surface(
              color = if (hasBookmarks) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(chipCornerRadius),
              border = if (hasBookmarks) chipBorderActive else chipBorderInactive,
              modifier = Modifier.height(chipSize),
              onClick = callbacks.onOpenBookmarks,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = if (hasBookmarks) 10.dp else if (isLandscapeOverlay) 7.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  Icons.Default.BookmarkAdd,
                  contentDescription = stringResource(R.string.player_bookmarks_title),
                  tint = Color.White,
                  modifier = Modifier.size(if (isLandscapeOverlay) 17.dp else 19.dp),
                )
                if (hasBookmarks) {
                  Text(
                    text = "${state.bookmarkPositionsMs.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Subtle gesture zone hints shown while controls are visible
    PlayerGestureHintStrip(
      allowBrightness = !state.isAudioOnly && state.showGestureBrightnessHint,
      allowSeek = state.showGestureSeekHint,
      allowVolume = state.showGestureVolumeHint,
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = if (isLandscapeOverlay) 76.dp else 104.dp, start = 14.dp, end = 14.dp),
    )

    // Left-side floating Play/Pause button (mirrored across from Screenshot)
    val leftPlayHaptic = LocalHapticFeedback.current
    Surface(
      color = Color.Black.copy(alpha = 0.36f),
      shape = CircleShape,
      border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
      modifier =
        Modifier
          .align(Alignment.CenterStart)
          .padding(start = 12.dp)
          .size(40.dp),
      onClick = {
        leftPlayHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        callbacks.onTogglePlayPause()
      },
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (state.isPlaying) "Pause" else "Play",
          tint = Color.White.copy(alpha = 0.92f),
          modifier = Modifier.size(22.dp),
        )
      }
    }

    // Right-side floating frame-step (±1 frame) & screenshot column (keeps video center unobstructed)
    if (!state.isAudioOnly) {
      Column(
        modifier =
          Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.36f),
          shape = CircleShape,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.size(34.dp),
          onClick = callbacks.onStepFrameBackward,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Default.FastRewind,
              contentDescription = stringResource(R.string.player_frame_prev),
              tint = Color.White.copy(alpha = 0.88f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Surface(
          color = Color.Black.copy(alpha = 0.36f),
          shape = CircleShape,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.size(40.dp),
          onClick = callbacks.onCaptureScreenshot,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Default.PhotoCamera,
              contentDescription = stringResource(R.string.player_screenshot),
              tint = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Surface(
          color = Color.Black.copy(alpha = 0.36f),
          shape = CircleShape,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.size(34.dp),
          onClick = callbacks.onStepFrameForward,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Default.FastForward,
              contentDescription = stringResource(R.string.player_frame_next),
              tint = Color.White.copy(alpha = 0.88f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // Bottom seekbar & main controls (Exit to Menu / Prev / Play-Pause / Next / PiP)
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .padding(horizontal = 14.dp, vertical = if (isLandscapeOverlay) 4.dp else 10.dp),
    ) {
      // Optional active status badges (sleep timer / A→B range) above the seek row
      val activeAbLabel =
        if (!state.isAudioOnly && (state.markAMs != null || state.markBMs != null)) {
          when {
            state.markAMs != null && state.markBMs != null ->
              "${AbRangeHelper.formatMark(state.markAMs)}–${AbRangeHelper.formatMark(state.markBMs)}"
            else -> "A: ${AbRangeHelper.formatMark(state.markAMs ?: 0L)}"
          }
        } else {
          null
        }
      if (state.sleepTimerRemainingSec != null || activeAbLabel != null) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          state.sleepTimerRemainingSec?.let { left ->
            Surface(
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
              shape = RoundedCornerShape(10.dp),
              onClick = callbacks.onOpenSleepTimer,
            ) {
              Text(
                text = PlayerTimerAndTrackHelper.formatSleepTimerRemaining(left),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          if (activeAbLabel != null) {
            Surface(
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
              shape = RoundedCornerShape(10.dp),
              onClick = callbacks.onOpenAbCut,
            ) {
              Text(
                text = activeAbLabel,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      val sliderPosition = if (state.isSeeking) state.seekSliderValue else state.currentPositionMs.toFloat()
      val sliderMax = state.durationMs.coerceAtLeast(1L).toFloat()
      val scrubFraction = (sliderPosition / sliderMax).coerceIn(0f, 1f)
      if (state.isSeeking && !state.isAudioOnly && !state.isStream) {
        Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
          PlayerSeekThumbnailPopup(
            contentUri = state.contentUri,
            positionMs = state.seekSliderValue.toLong(),
            currentPositionMs = state.currentPositionMs,
            modifier =
              Modifier.align(
                BiasAlignment(
                  horizontalBias = (scrubFraction * 2f - 1f).coerceIn(-0.85f, 0.85f),
                  verticalBias = 0f,
                ),
              ),
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = PlayerFormatHelper.formatPlayerTimeMs(if (state.isSeeking) state.seekSliderValue.toLong() else state.currentPositionMs),
          color = Color.White,
          style = MaterialTheme.typography.labelMedium,
        )
        val bookmarkFractions =
          remember(state.bookmarkPositionsMs, state.durationMs) {
            computeNormalizedMarkerFractions(state.bookmarkPositionsMs, state.durationMs)
          }
        val markAFraction =
          state.markAMs?.takeIf { state.durationMs > 0L }?.let { (it.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) }
        val markBFraction =
          state.markBMs?.takeIf { state.durationMs > 0L }?.let { (it.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f) }
        PlayerCircularSeekBar(
          value = sliderPosition.coerceIn(0f, sliderMax),
          valueRange = 0f..sliderMax,
          onValueChange = callbacks.onSeekChange,
          onValueChangeFinished = callbacks.onSeekFinished,
          markerFractions = bookmarkFractions,
          highlightStartFraction = markAFraction,
          highlightEndFraction = markBFraction,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = PlayerFormatHelper.formatPlayerTimeMs(state.durationMs),
          color = Color.White,
          style = MaterialTheme.typography.labelMedium,
        )
      }
      Spacer(modifier = Modifier.height(if (isLandscapeOverlay) 2.dp else 6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = if (isLandscapeOverlay) 0.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        IconButton(
          onClick = callbacks.onDismiss,
          modifier = Modifier.size(sideBtnSize),
        ) {
          Icon(
            Icons.Default.VideoLibrary,
            contentDescription = stringResource(R.string.player_exit_to_menu),
            tint = Color.White,
            modifier = Modifier.size(sideIconSize),
          )
        }
        IconButton(
          onClick = callbacks.onSelectPrevious,
          enabled = state.canPrev,
          modifier = Modifier.size(navBtnSize),
        ) {
          Icon(
            Icons.Default.SkipPrevious,
            contentDescription = stringResource(R.string.player_previous),
            tint = if (state.canPrev) Color.White else Color.White.copy(alpha = 0.3f),
            modifier = Modifier.size(navIconSize),
          )
        }
        if (state.isBuffering) {
          Box(modifier = Modifier.size(playCircleSize), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(if (isLandscapeOverlay) 36.dp else 44.dp))
          }
        } else {
          Surface(
            color = Color.Black.copy(alpha = 0.25f),
            shape = CircleShape,
            border = BorderStroke(2.dp, Color.White),
            modifier = Modifier.size(playCircleSize),
          ) {
            val centerPlayHaptic = LocalHapticFeedback.current
            IconButton(
              onClick = {
                centerPlayHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                callbacks.onTogglePlayPause()
              },
              modifier = Modifier.fillMaxSize(),
            ) {
              Icon(
                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(playIconSize),
              )
            }
          }
        }
        IconButton(
          onClick = callbacks.onSelectNext,
          enabled = state.canNext,
          modifier = Modifier.size(navBtnSize),
        ) {
          Icon(
            Icons.Default.SkipNext,
            contentDescription = stringResource(R.string.player_next),
            tint = if (state.canNext) Color.White else Color.White.copy(alpha = 0.3f),
            modifier = Modifier.size(navIconSize),
          )
        }
        if (state.canEnterPip) {
          IconButton(
            onClick = callbacks.onEnterPip,
            modifier = Modifier.size(sideBtnSize),
          ) {
            Icon(
              Icons.Default.PictureInPictureAlt,
              contentDescription = stringResource(R.string.player_pip),
              tint = Color.White,
              modifier = Modifier.size(sideIconSize),
            )
          }
        } else {
          Spacer(modifier = Modifier.size(sideBtnSize))
        }
      }
    }
  }
}

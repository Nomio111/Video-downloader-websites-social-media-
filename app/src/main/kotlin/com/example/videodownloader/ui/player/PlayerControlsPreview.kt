package com.example.videodownloader.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

@Composable
private fun PlayerOverlayPreviewScaffold(
  quickChipsExpanded: Boolean,
  showSeekPreview: Boolean,
  isLandscape: Boolean = false,
) {
  Box(
    modifier = Modifier.fillMaxSize().background(Color.Black),
  ) {
    // Placeholder 16:9 video frame so contrast & spacing are easy to evaluate
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .align(Alignment.Center)
          .background(
            Brush.linearGradient(
              colors = listOf(Color(0xFF4F5D75), Color(0xFF907F9F), Color(0xFF3E4A61)),
            ),
          ),
    )

    PlayerControlsOverlay(
      state =
        PlayerControlsOverlayState(
          title = "328_134_sample_clip.mp4",
          contentUri = "content://preview/sample.mp4",
          isAudioOnly = false,
          isStream = false,
          isPlaying = true,
          isBuffering = false,
          isMuted = false,
          playbackSpeed = 1f,
          repeatCycle = RepeatCycle.OFF,
          shuffleEnabled = true,
          backgroundVideoAudioEnabled = true,
          pipControlMode = PipControlMode.SEEK,
          currentPositionMs = 62_000L,
          durationMs = 104_000L,
          isSeeking = showSeekPreview,
          seekSliderValue = 55_000f,
          playlistSize = 25,
          currentIndex = 0,
          playCount = 1,
          canPrev = true,
          canNext = true,
          canOpenPlaylist = true,
          canShowTracks = true,
          tracksHighlighted = false,
          canRotate = true,
          canTogglePipMode = true,
          canEnterPip = true,
          canCutRange = true,
          hasOpenDeviceFile = true,
          quickChipsExpanded = quickChipsExpanded,
          showTopOverflowMenu = false,
          sleepTimerRemainingSec = 270,
          volumeBoostPercent = 150,
          bookmarkPositionsMs = listOf(22_880L, 79_040L),
          markAMs = 36_400L,
          markBMs = 58_240L,
        ),
      callbacks = PlayerControlsOverlayCallbacks(),
      isLandscapeOverlay = isLandscape,
    )
  }
}

@Preview(name = "Player Overlay (Scrubbing)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun PlayerOverlayScrubbingPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = false, showSeekPreview = true)
  }
}

@Preview(name = "Player Overlay (Expanded Chips)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun PlayerOverlayExpandedPreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = true, showSeekPreview = false)
  }
}

@Preview(name = "Player Overlay (Landscape)", widthDp = 844, heightDp = 390, showBackground = true)
@Composable
fun PlayerOverlayLandscapePreview() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    PlayerOverlayPreviewScaffold(quickChipsExpanded = true, showSeekPreview = false, isLandscape = true)
  }
}

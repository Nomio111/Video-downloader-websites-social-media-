package com.example.videodownloader.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

@Preview(name = "Main Full Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun MainScreenFullPreviewLight() {
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    MainScreenFullMockBody(
      selectedQuality = VideoQuality.P720,
      selectedAudioFormat = AudioFormat.M4A,
    )
  }
}

@Preview(name = "Main Full Dark (Audio)", showBackground = true, widthDp = 390, heightDp = 844, backgroundColor = 0xFF141218)
@Composable
fun MainScreenFullPreviewDark() {
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    MainScreenFullMockBody(
      selectedQuality = VideoQuality.AUDIO,
      selectedAudioFormat = AudioFormat.OPUS,
    )
  }
}

@Composable
private fun MainScreenFullMockBody(
  selectedQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
) {
  val samplePreview =
    VideoPreviewInfo(
      sourceUrl = "https://www.youtube.com/watch?v=example",
      title = "Relaxing Rain & Lo-Fi Beats for Late Night Coding",
      uploader = "Chibi Beats Channel",
      durationSeconds = 2530,
      estimatedSizesByQuality =
        mapOf(
          VideoQuality.BEST to 358_000_000L,
          VideoQuality.P1080 to 155_000_000L,
          VideoQuality.P720 to 79_000_000L,
          VideoQuality.P480 to 40_000_000L,
          VideoQuality.P360 to 22_000_000L,
          VideoQuality.AUDIO to 6_400_000L,
          VideoQuality.GIF to 9_200_000L,
        ),
    )
  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      MainTopHeader(
        iconStyle = AppLauncherIconStyle.CHIBI,
        engineInitState = EngineInitState.Ready,
        engineVersion = "2026.12.23",
        isDownloading = false,
        isPaused = false,
        progressPercent = 0f,
        watchLaterCount = 2,
        savedCount = 12,
        queuedCount = 0,
        onWatchLaterClicked = {},
        onBatchLinksClicked = {},
        onOpenPlayerClicked = {},
        onOpenReaderClicked = {},
        onSettingsClicked = {},
      )
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Spacer(modifier = Modifier.height(4.dp))
        MainUrlInputField(
          urlInput = "https://www.youtube.com/watch?v=example",
          canSubmit = true,
          onUrlChanged = {},
          onPasteClicked = {},
          onSubmitGo = {},
        )
        VideoPreviewCard(
          preview = samplePreview,
          onRefresh = {},
        )
        QualityAndModeSelectorSection(
          selectedQuality = selectedQuality,
          lastVideoQuality = VideoQuality.P720,
          selectedAudioFormat = selectedAudioFormat,
          formatOverride = DownloadFormatOverride.AUTO,
          activePreview = samplePreview,
          onOpenModeSheet = {},
          onQualitySelected = {},
          onAudioFormatSelected = {},
        )
        AudioVideoOptionsSection(
          selectedQuality = selectedQuality,
          selectedAudioLanguage = MediaLanguagePreference.AUTO,
          selectedSubtitleLanguage = MediaLanguagePreference.AUTO,
          includeSubtitles = false,
          isCutSectionEnabled = false,
          audioLangExpanded = false,
          subLangExpanded = false,
          onAudioLangExpandedChange = {},
          onSubLangExpandedChange = {},
          onAudioLanguageSelected = {},
          onSubtitleLanguageSelected = {},
          onIncludeSubtitlesChanged = {},
          onCutSectionEnabledChanged = {},
        )
        EstimatedDownloadSizeLabel(
          selectedQuality = selectedQuality,
          activePreview = samplePreview,
        )
        DownloadActionButtonsSection(
          isDownloading = false,
          isPaused = false,
          urlInput = "https://www.youtube.com/watch?v=example",
          isEngineReady = true,
          onDownloadClicked = {},
          onPauseClicked = {},
          onCancelClicked = {},
          onResumeClicked = {},
          onCancelPausedClicked = {},
        )
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
  val sample =
    DownloadedItem(
      id = "1",
      fileName = "Sample_Video.mp4",
      contentUri = "",
      mimeType = "video/mp4",
      sizeBytes = 12_450_000L,
    )
  VideoDownloaderTheme(darkTheme = false, dynamicColor = false) {
    MainScreenContent(
      state =
        MainUiState(
          urlInput = "https://www.youtube.com/watch?v=example",
          engineVersion = "2026.12.06",
          engineInitState = EngineInitState.Ready,
          completedBannerItem = sample,
          downloadedItems = listOf(sample),
        ),
      snackbarHostState = remember { SnackbarHostState() },
      onUrlChanged = {},
      onPasteClicked = {},
      onAcceptClipboardPaste = {},
      onAcceptClipboardDownload = {},
      onDismissClipboard = {},
      onQualitySelected = {},
      onAudioFormatSelected = {},
      onIncludeSubtitlesChanged = {},
      onAutoDownloadSharedChanged = {},
      onUpdateChannelSelected = {},
      onDownloadClicked = {},
      onCancelClicked = {},
      onRemoveFromQueue = {},
      onDismissCompletedBanner = {},
      onAttachCookiesClicked = {},
      onClearCookiesClicked = {},
      onUpdateEngineClicked = {},
      onClearCacheClicked = {},
      onOpenItem = {},
      onShareItem = {},
      onDeleteItem = {},
    )
  }
}

@Preview(name = "Main Screen Dark", showBackground = true, showSystemUi = true)
@Composable
fun MainScreenDarkPreview() {
  val sample =
    DownloadedItem(
      id = "1",
      fileName = "Sample_Video.mp4",
      contentUri = "",
      mimeType = "video/mp4",
      sizeBytes = 12_450_000L,
    )
  VideoDownloaderTheme(darkTheme = true, dynamicColor = false) {
    MainScreenContent(
      state =
        MainUiState(
          urlInput = "https://www.youtube.com/watch?v=example",
          engineVersion = "2026.12.23",
          engineInitState = EngineInitState.Ready,
          isDownloading = true,
          progressPercent = 64f,
          watchLaterItems = emptyList(),
          completedBannerItem = sample,
          downloadedItems = listOf(sample),
        ),
      snackbarHostState = remember { SnackbarHostState() },
      onUrlChanged = {},
      onPasteClicked = {},
      onAcceptClipboardPaste = {},
      onAcceptClipboardDownload = {},
      onDismissClipboard = {},
      onQualitySelected = {},
      onAudioFormatSelected = {},
      onIncludeSubtitlesChanged = {},
      onAutoDownloadSharedChanged = {},
      onUpdateChannelSelected = {},
      onDownloadClicked = {},
      onCancelClicked = {},
      onRemoveFromQueue = {},
      onDismissCompletedBanner = {},
      onAttachCookiesClicked = {},
      onClearCookiesClicked = {},
      onUpdateEngineClicked = {},
      onClearCacheClicked = {},
      onOpenItem = {},
      onShareItem = {},
      onDeleteItem = {},
    )
  }
}

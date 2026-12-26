package com.example.videodownloader.ui.main

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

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

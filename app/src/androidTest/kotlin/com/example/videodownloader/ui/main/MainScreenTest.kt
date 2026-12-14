package com.example.videodownloader.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.VideoQuality
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private fun setScreenContent(state: MainUiState) {
    composeTestRule.setContent {
      MainScreenContent(
        state = state,
        snackbarHostState = SnackbarHostState(),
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

  @Test
  fun downloadButton_isDisplayed() {
    setScreenContent(MainUiState(engineInitState = EngineInitState.Ready))
    composeTestRule.onNodeWithText("Download").assertExists()
    composeTestRule.onNodeWithText("720p").assertExists()
    composeTestRule.onNodeWithText("Subtitles (EN/RU)").assertExists()
  }

  @Test
  fun failedUrlShowsOpenInBrowserAction() {
    setScreenContent(
      MainUiState(
        engineInitState = EngineInitState.Ready,
        urlInput = "https://example.com/watch",
        errorMessage = "Direct extraction failed",
        lastFailedUrl = "https://example.com/watch",
      ),
    )
    composeTestRule.onNodeWithText("Open in Browser to detect video").assertExists()
    composeTestRule.onNodeWithText("Open in Browser & detect streams").assertExists()
  }

  @Test
  fun pausedStateShowsResumeAndCancelButtons() {
    val task =
      QueuedDownloadTask(
        id = "t1",
        options = DownloadRequestOptions(url = "https://example.com/vid.mp4", quality = VideoQuality.P720),
      )
    setScreenContent(
      MainUiState(
        engineInitState = EngineInitState.Ready,
        isPaused = true,
        pausedTask = PausedDownloadTask(task, 45f, -1L, "Paused"),
        progressPercent = 45f,
        statusMessage = "Paused",
      ),
    )
    composeTestRule.onNodeWithText("Resume").assertExists()
    composeTestRule.onNodeWithText("Cancel").assertExists()
    composeTestRule.onNodeWithText("Paused • 45%").assertExists()
  }

  @Test
  fun completedBannerShrinksWhenNewDownloadIsActive() {
    val activeTask =
      QueuedDownloadTask(
        id = "t2",
        options = DownloadRequestOptions(url = "https://example.com/new.mp4", quality = VideoQuality.P720),
      )
    val completed =
      DownloadedItem(
        id = "done-1",
        fileName = "first_video.mp4",
        contentUri = "content://media/1",
        mimeType = "video/mp4",
        sizeBytes = 5_000_000L,
      )
    setScreenContent(
      MainUiState(
        engineInitState = EngineInitState.Ready,
        isDownloading = true,
        activeTask = activeTask,
        progressPercent = 25f,
        completedBannerItem = completed,
      ),
    )
    composeTestRule.onNodeWithText("Completed: first_video.mp4").assertExists()
    composeTestRule.onNodeWithContentDescription("Hide notification").assertExists()
    composeTestRule.onNodeWithText("Download complete!").assertDoesNotExist()
  }
}

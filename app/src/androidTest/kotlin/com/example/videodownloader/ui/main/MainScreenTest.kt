package com.example.videodownloader.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PausedDownloadTask
import com.example.videodownloader.data.PlaylistEntry
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private fun setScreenContent(
    state: MainUiState,
    onRemoveFromHistory: (DownloadedItem) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onDeleteItem: (DownloadedItem) -> Unit = {},
  ) {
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
        onRemoveFromHistory = onRemoveFromHistory,
        onClearHistory = onClearHistory,
        onDeleteItem = onDeleteItem,
      )
    }
  }

  @Test
  fun downloadButton_isDisplayed() {
    setScreenContent(MainUiState(engineInitState = EngineInitState.Ready))
    composeTestRule.onNodeWithText("Download").assertExists()
    composeTestRule.onNodeWithText("Audio only").assertExists()
    composeTestRule.onNodeWithText("GIF").assertExists()
    composeTestRule.onNodeWithText("More (720p)").assertExists()
    composeTestRule.onNodeWithText("720p").assertDoesNotExist()
    composeTestRule.onNodeWithText("Subtitles (EN/RU)").assertExists()
    composeTestRule.onNodeWithText("Skip YT sponsors").assertDoesNotExist()

    composeTestRule.onNodeWithText("More (720p)").performClick()
    composeTestRule.onNodeWithText("720p").assertExists()
    composeTestRule.onNodeWithText("1080p").assertExists()
  }

  @Test
  fun audioOnlySelectionShowsPlainMoreToggleUntilExpanded() {
    setScreenContent(
      MainUiState(
        engineInitState = EngineInitState.Ready,
        selectedQuality = VideoQuality.AUDIO,
      ),
    )
    composeTestRule.onNodeWithText("Audio only").assertExists()
    composeTestRule.onNodeWithText("More").assertExists()
    composeTestRule.onNodeWithText("720p").assertDoesNotExist()

    composeTestRule.onNodeWithText("More").performClick()
    composeTestRule.onNodeWithText("Best MP4").assertExists()
    composeTestRule.onNodeWithText("720p").assertExists()
  }

  @Test
  fun sponsorBlockToggleLivesInsideSettingsSheetWithDescription() {
    setScreenContent(MainUiState(engineInitState = EngineInitState.Ready))
    composeTestRule.onNodeWithContentDescription("Settings").performClick()
    composeTestRule.onNodeWithText("Skip YouTube sponsors").assertExists()
    composeTestRule.onNodeWithText("Download folder").assertExists()
    composeTestRule.onNodeWithText("Choose folder").assertExists()
    composeTestRule.onNodeWithText("Use browser cookies for yt-dlp").assertExists()
    composeTestRule.onNodeWithText("Open YouTube in Browser to sign in").assertExists()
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

  @Test
  fun playlistHintAndPickerSheetRenderSelectedCount() {
    val playlist =
      PlaylistInfo(
        title = "My Playlist",
        sourceUrl = "https://www.youtube.com/playlist?list=PL1",
        entries =
          listOf(
            PlaylistEntry("1", "First Video", "https://www.youtube.com/watch?v=1", 90),
            PlaylistEntry("2", "Second Video", "https://www.youtube.com/watch?v=2", 120),
          ),
      )
    setScreenContent(
      MainUiState(
        engineInitState = EngineInitState.Ready,
        urlInput = "https://www.youtube.com/watch?v=1&list=PL1",
        playlistPreview = playlist,
        selectedPlaylistEntryUrls = setOf("https://www.youtube.com/watch?v=1"),
      ),
    )
    composeTestRule.onNodeWithText("Load playlist").assertExists()
    composeTestRule.onNodeWithText("My Playlist").assertExists()
    composeTestRule.onNodeWithText("1. First Video").assertExists()
    composeTestRule.onNodeWithText("Download (1)").assertExists()
  }

  @Test
  fun downloadedItemCardSupportsRemoveFromHistoryClearHistoryAndDelete() {
    val item =
      DownloadedItem(
        id = "item-1",
        fileName = "concert_clip.mp4",
        contentUri = "content://media/1",
        mimeType = "video/mp4",
        sizeBytes = 4_200_000L,
      )
    var removedItem: DownloadedItem? = null
    var clearedCount = 0
    var deletedItem: DownloadedItem? = null

    setScreenContent(
      state =
        MainUiState(
          engineInitState = EngineInitState.Ready,
          downloadedItems = listOf(item),
        ),
      onRemoveFromHistory = { removedItem = it },
      onClearHistory = { clearedCount++ },
      onDeleteItem = { deletedItem = it },
    )

    composeTestRule.onNodeWithText("Downloaded files (1)").assertExists()
    composeTestRule.onNodeWithContentDescription("Remove from history").performClick()
    assertEquals(item, removedItem)

    composeTestRule.onNodeWithText("Clear history").performClick()
    assertEquals(1, clearedCount)

    composeTestRule.onNodeWithContentDescription("Delete file").performClick()
    assertEquals(item, deletedItem)
  }
}

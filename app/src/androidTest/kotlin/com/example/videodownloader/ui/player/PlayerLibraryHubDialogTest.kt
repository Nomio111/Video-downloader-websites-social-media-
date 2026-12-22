package com.example.videodownloader.ui.player

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.videodownloader.data.DownloadedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlayerLibraryHubDialogTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private fun sampleVideo(
    uri: String = "content://media/external/video/1",
    title: String = "Sample Episode",
    durationMs: Long = 120_000L,
  ): DeviceMediaItem =
    DeviceMediaItem(
      id = uri,
      title = title,
      contentUri = uri,
      mimeType = "video/mp4",
      sizeBytes = 50_000_000L,
      durationMs = durationMs,
      dateAddedMs = 1_700_000_000_000L,
      folderName = "Movies",
      folderKey = "movies",
      isAudio = false,
    )

  @Test
  fun continueWatchingCard_displaysTitleProgressAndContextMenuActions() {
    var removedCount = 0
    var resetCount = 0
    var addToPlaylistCount = 0
    var sharedCount = 0

    composeTestRule.setContent {
      ContinueWatchingCard(
        item = sampleVideo(title = "Big Buck Bunny", durationMs = 600_000L),
        savedPositionMs = 150_000L,
        progressFraction = 0.25f,
        onClick = {},
        onRemoveFromRecent = { removedCount++ },
        onResetProgress = { resetCount++ },
        onAddToPlaylist = { addToPlaylistCount++ },
        onShare = { sharedCount++ },
      )
    }

    composeTestRule.onNodeWithText("Big Buck Bunny").assertExists()
    composeTestRule.onNodeWithText("02:30 / 10:00").assertExists()

    composeTestRule.onNodeWithText("Big Buck Bunny").performTouchInput { longClick() }
    composeTestRule.onNodeWithText("Remove from recent").performClick()
    assertEquals(1, removedCount)

    composeTestRule.onNodeWithText("Big Buck Bunny").performTouchInput { longClick() }
    composeTestRule.onNodeWithText("Reset progress").performClick()
    assertEquals(1, resetCount)

    composeTestRule.onNodeWithText("Big Buck Bunny").performTouchInput { longClick() }
    composeTestRule.onNodeWithText("Add to playlist").performClick()
    assertEquals(1, addToPlaylistCount)

    composeTestRule.onNodeWithText("Big Buck Bunny").performTouchInput { longClick() }
    composeTestRule.onNodeWithText("Share").performClick()
    assertEquals(1, sharedCount)
  }

  @Test
  fun continueWatchingCard_hidesResetProgressWhenUnwatched() {
    composeTestRule.setContent {
      ContinueWatchingCard(
        item = sampleVideo(title = "New Video", durationMs = 180_000L),
        savedPositionMs = 0L,
        progressFraction = 0f,
        onClick = {},
        onRemoveFromRecent = {},
        onResetProgress = {},
        onAddToPlaylist = {},
        onShare = {},
      )
    }

    composeTestRule.onNodeWithText("New Video").assertExists()
    composeTestRule.onNodeWithText("03:00").assertExists()
    composeTestRule.onNodeWithText("New Video").performTouchInput { longClick() }
    composeTestRule.onNodeWithText("Reset progress").assertDoesNotExist()
  }

  @Test
  fun playerLibraryHubDialog_switchesTabsAndShowsAddShortcutMenu() {
    PlaybackPreferencesStore(composeTestRule.activity).markPlayerShortcutPrompted()
    val item =
      DownloadedItem(
        id = "d1",
        fileName = "clip.mp4",
        mimeType = "video/mp4",
        sizeBytes = 10_000L,
        savedLocation = "Movies",
        contentUri = "content://media/external/video/99",
      )
    composeTestRule.setContent {
      PlayerLibraryHubDialog(
        appDownloadedItems = listOf(item),
        onPlayItem = { _, _ -> },
        onOpenDeviceFile = {},
        onShareItem = {},
        onOpenExternalItem = {},
        onDismiss = {},
      )
    }

    composeTestRule.onNodeWithText("Video").assertExists()
    composeTestRule.onNodeWithText("Music").performClick()
    composeTestRule.onNodeWithText("Playlists").performClick()
    composeTestRule.onNodeWithText("Video").performClick()
  }

  @Test
  fun playerLibraryHubDialog_showsShortcutPromptOnceOnFirstVisit() {
    val prefs =
      composeTestRule.activity.getSharedPreferences(
        "in_app_player_prefs",
        android.content.Context.MODE_PRIVATE,
      )
    prefs.edit().remove("player_shortcut_prompted").commit()

    composeTestRule.setContent {
      PlayerLibraryHubDialog(
        appDownloadedItems = emptyList(),
        onPlayItem = { _, _ -> },
        onOpenDeviceFile = {},
        onShareItem = {},
        onOpenExternalItem = {},
        onDismiss = {},
      )
    }

    composeTestRule.onNodeWithText("Add Video Player shortcut?").assertExists()
    composeTestRule.onNodeWithText("Add shortcut").assertExists()
    composeTestRule.onNodeWithText("Later").performClick()
    assertTrue(PlaybackPreferencesStore(composeTestRule.activity).hasPromptedPlayerShortcut())
    composeTestRule.onNodeWithText("Add Video Player shortcut?").assertDoesNotExist()
  }
}

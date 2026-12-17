package com.example.videodownloader.ui.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.BookFormat
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.ui.browser.BrowserCaptureFilterSelector
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ExpandableSourceSelectorTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun expandsAllSourcesIncludingAutoFromSingleSourceChip() {
    var selected by mutableStateOf(BookSource.AUTO)

    composeTestRule.setContent {
      ExpandableSourceSelector(
        autoSource = BookSource.AUTO,
        additionalSources = BookSource.entries.filter { it != BookSource.AUTO },
        selectedSource = selected,
        labelOf = { it.label },
        onSourceSelected = { selected = it },
      )
    }

    composeTestRule.onNodeWithText("Source: Auto").assertExists()
    composeTestRule.onNodeWithText("Auto").assertDoesNotExist()
    composeTestRule.onNodeWithText("LibriVox").assertDoesNotExist()

    composeTestRule.onNodeWithText("Source: Auto").performClick()
    composeTestRule.onNodeWithText("Auto").assertExists()
    composeTestRule.onNodeWithText("MangaDex").assertExists()
    composeTestRule.onNodeWithText("LibriVox").performClick()

    assertEquals(BookSource.LIBRIVOX, selected)
    composeTestRule.onNodeWithText("Source: LibriVox").assertExists()

    composeTestRule.onNodeWithText("Auto").performClick()
    assertEquals(BookSource.AUTO, selected)
    composeTestRule.onNodeWithText("Source: Auto").assertExists()
  }

  @Test
  fun expandableToggleChipRevealsBitrateAndFormatOptionsOnClick() {
    var selectedBitrate by mutableStateOf(AudioBitrate.AUTO)
    var bitrateExpanded by mutableStateOf(false)
    var selectedFormat by mutableStateOf(BookFormat.PDF)
    var formatExpanded by mutableStateOf(false)

    composeTestRule.setContent {
      Column {
        ExpandableToggleChip(
          label = "Bitrate: ${selectedBitrate.label}",
          selected = true,
          expanded = bitrateExpanded,
          onClick = { bitrateExpanded = !bitrateExpanded },
        )
        ExpandableOptionsFlowRow(visible = bitrateExpanded) {
          AudioBitrate.entries.forEach { bitrate ->
            FilterChip(
              selected = selectedBitrate == bitrate,
              onClick = { selectedBitrate = bitrate },
              label = { Text(bitrate.label) },
            )
          }
        }

        ExpandableToggleChip(
          label = "Format: ${selectedFormat.label}",
          selected = true,
          expanded = formatExpanded,
          onClick = { formatExpanded = !formatExpanded },
        )
        ExpandableOptionsFlowRow(visible = formatExpanded) {
          BookFormat.entries.forEach { format ->
            FilterChip(
              selected = selectedFormat == format,
              onClick = { selectedFormat = format },
              label = { Text(format.label) },
            )
          }
        }
      }
    }

    composeTestRule.onNodeWithText("Bitrate: Best").assertExists()
    composeTestRule.onNodeWithText("320 kbps").assertDoesNotExist()
    composeTestRule.onNodeWithText("Format: PDF").assertExists()
    composeTestRule.onNodeWithText("EPUB").assertDoesNotExist()

    composeTestRule.onNodeWithText("Bitrate: Best").performClick()
    composeTestRule.onNodeWithText("320 kbps").performClick()
    assertEquals(AudioBitrate.K320, selectedBitrate)
    composeTestRule.onNodeWithText("Bitrate: 320 kbps").assertExists()

    composeTestRule.onNodeWithText("Format: PDF").performClick()
    composeTestRule.onNodeWithText("EPUB").performClick()
    assertEquals(BookFormat.EPUB, selectedFormat)
    composeTestRule.onNodeWithText("Format: EPUB").assertExists()
  }

  @Test
  fun browserCaptureFilterSelectorExpandsAndSelectsFilter() {
    var selectedFilter by mutableStateOf(BrowserCaptureFilter.ALL)

    composeTestRule.setContent {
      BrowserCaptureFilterSelector(
        selectedFilter = selectedFilter,
        onFilterSelected = { selectedFilter = it },
      )
    }

    composeTestRule.onNodeWithText("Capture: All").assertExists()
    composeTestRule.onNodeWithText("Videos, GIFs, audio & books").assertExists()
    composeTestRule.onNodeWithText("Books").assertDoesNotExist()

    composeTestRule.onNodeWithText("Capture: All").performClick()
    composeTestRule.onNodeWithText("Video").assertExists()
    composeTestRule.onNodeWithText("GIFs").assertExists()
    composeTestRule.onNodeWithText("Audio").assertExists()
    composeTestRule.onNodeWithText("Books").performClick()

    assertEquals(BrowserCaptureFilter.BOOKS, selectedFilter)
    composeTestRule.onNodeWithText("Capture: Books").assertExists()
    composeTestRule.onNodeWithText("PDF, EPUB, FB2, CBZ").assertExists()
  }
}

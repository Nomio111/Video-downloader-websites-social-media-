package com.example.videodownloader.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MultiSourceSearchHelperTest {

  @Test
  fun toggleSelection_handlesAutoMultiSelectAndEmptyFallback() {
    val start = setOf(MusicSource.AUTO)
    val one = MultiSourceSearchHelper.toggleSelection(start, MusicSource.DEEZER, MusicSource.AUTO)
    assertEquals(setOf(MusicSource.DEEZER), one)

    val two = MultiSourceSearchHelper.toggleSelection(one, MusicSource.SOUNDCLOUD, MusicSource.AUTO)
    assertEquals(setOf(MusicSource.DEEZER, MusicSource.SOUNDCLOUD), two)

    val backToOne = MultiSourceSearchHelper.toggleSelection(two, MusicSource.DEEZER, MusicSource.AUTO)
    assertEquals(setOf(MusicSource.SOUNDCLOUD), backToOne)

    val backToAuto = MultiSourceSearchHelper.toggleSelection(backToOne, MusicSource.SOUNDCLOUD, MusicSource.AUTO)
    assertEquals(setOf(MusicSource.AUTO), backToAuto)

    val forcedAuto = MultiSourceSearchHelper.toggleSelection(two, MusicSource.AUTO, MusicSource.AUTO)
    assertEquals(setOf(MusicSource.AUTO), forcedAuto)
  }

  @Test
  fun formatSelectionSummary_formatsAutoOneTwoAndMany() {
    assertEquals(
      "Auto",
      MultiSourceSearchHelper.formatSelectionSummary(setOf(CinemaSource.AUTO), CinemaSource.AUTO) { it.label },
    )
    assertEquals(
      "Rutube",
      MultiSourceSearchHelper.formatSelectionSummary(setOf(CinemaSource.RUTUBE), CinemaSource.AUTO) { it.label },
    )
    assertEquals(
      "Rutube, AniLibria",
      MultiSourceSearchHelper.formatSelectionSummary(
        setOf(CinemaSource.RUTUBE, CinemaSource.ANILIBRIA),
        CinemaSource.AUTO,
      ) { it.label },
    )
    assertEquals(
      "Rutube +2",
      MultiSourceSearchHelper.formatSelectionSummary(
        setOf(CinemaSource.RUTUBE, CinemaSource.ANILIBRIA, CinemaSource.ARCHIVE),
        CinemaSource.AUTO,
      ) { it.label },
    )
  }

  @Test
  fun mergeRoundRobin_interleavesAndDeduplicates() {
    val buckets =
      listOf(
        listOf("Track A", "Track B"),
        listOf("track-a!", "Track C"),
      )
    val merged = MultiSourceSearchHelper.mergeRoundRobin(buckets) { it }
    assertEquals(listOf("Track A", "Track B", "Track C"), merged)
  }

  @Test
  fun searchInParallel_returnsPartialResultsAndReportsFailuresAndTimeouts() = runTest {
    val result =
      MultiSourceSearchHelper.searchInParallel(
        sources = listOf("fast", "broken", "slow"),
        timeoutMs = 100L,
        labelOf = { it },
        dedupeKey = { it },
        fetch = { src ->
          when (src) {
            "fast" -> listOf("Item 1", "Item 2")
            "broken" -> throw IllegalStateException("Network error")
            else -> {
              delay(500L)
              listOf("Too late")
            }
          }
        },
      )
    assertEquals(listOf("Item 1", "Item 2"), result.items)
    assertEquals(listOf("broken", "slow"), result.failedLabels)
  }
}

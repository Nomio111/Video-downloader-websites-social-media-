package com.example.videodownloader.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadQueuePersistenceTest {
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun codecRoundTripsActivePausedQueuedHeadersAndEscapedStrings() {
    val task1 =
      QueuedDownloadTask(
        id = "task-1",
        options =
          DownloadRequestOptions(
            url = "https://cdn.example.com/watch?v=1&token=\"abc\"",
            quality = VideoQuality.P1080,
            audioFormat = AudioFormat.M4A,
            includeSubtitles = true,
            customTitle = "Обзор \"Видео\"\t№1\nЧасть 2",
            pageUrl = "https://example.com/page/1",
            headers =
              DownloadHttpHeaders(
                referer = "https://example.com/embed",
                origin = "https://example.com",
                userAgent = "Mozilla/5.0 (Android)",
                cookiesByUrl =
                  mapOf(
                    "https://example.com" to "sid=123; prefs=\"dark\"",
                    "https://cdn.example.com" to "token=xyz",
                  ),
              ),
            allowDirectFallback = true,
            timeRange = DownloadTimeRange(startSeconds = 80L, endSeconds = 225L),
            removeSponsors = true,
            audioLanguage = MediaLanguagePreference.ORIGINAL,
            subtitleLanguage = MediaLanguagePreference.RU,
            customSubfolder = "Courses",
          ),
      )
    val task2 =
      QueuedDownloadTask(
        id = "task-2",
        options =
          DownloadRequestOptions(
            url = "https://example.com/audio.flac",
            quality = VideoQuality.AUDIO,
            audioFormat = AudioFormat.FLAC,
            customTitle = "Track \\ 02",
            timeRange = DownloadTimeRange(startSeconds = 90L, endSeconds = null),
            embedAudioMetadata = false,
            audioBitrate = AudioBitrate.K320,
            embedLyrics = false,
            musicMetadata =
              MusicTrackMetadata(
                title = "Track 02",
                artist = "Band \"Test\"",
                album = "Live Album",
                durationSeconds = 205,
                thumbnailUrl = "https://img.example.com/cover.jpg",
                spotifyUrl = "https://open.spotify.com/track/3n3Ppam7vgaVa1iaRUc9Lp",
              ),
            preferredMusicSource = MusicSource.SOUNDCLOUD,
            preferredBookFormat = BookFormat.CBZ,
            documentExtension = "fb2",
            isDirectAudioFile = true,
            isDirectGifFile = true,
            origin = DownloadOrigin.MUSIC,
          ),
      )
    val input =
      PersistedDownloadQueueState(
        activeTask = task1,
        activeProgressPercent = 63.5f,
        pausedTask =
          PausedDownloadTask(
            task = task1,
            progressPercent = 41.25f,
            etaSeconds = -1L,
            statusMessage = "Waiting for Wi-Fi",
            waitingForWifi = true,
            waitingForSchedule = true,
            waitingForCharging = true,
          ),
        queuedTasks = listOf(task2),
      )

    val encoded = DownloadQueueCodec.encode(input)
    val decoded = DownloadQueueCodec.decode(encoded)

    assertNotNull(decoded)
    assertEquals(input.activeTask, decoded?.activeTask)
    assertEquals(63.5f, decoded?.activeProgressPercent ?: 0f, 0.01f)
    assertEquals(input.pausedTask, decoded?.pausedTask)
    assertEquals(input.queuedTasks, decoded?.queuedTasks)
    assertNull(DownloadQueueCodec.decode(null))
    assertNull(DownloadQueueCodec.decode("{not-json"))
    assertNull(DownloadQueueCodec.decode(DownloadQueueCodec.encode(PersistedDownloadQueueState())))
  }

  @Test
  fun fileStoreSavesLoadsHandlesCorruptionAndClears() {
    val file = File(tempFolder.root, "sub/download_queue_state.json")
    val store = FileDownloadQueueStore(file)
    assertNull(store.load())

    val state =
      PersistedDownloadQueueState(
        pausedTask =
          PausedDownloadTask(
            task =
              QueuedDownloadTask(
                id = "paused-42",
                options = DownloadRequestOptions("https://example.com/v.mp4", VideoQuality.P720),
              ),
            progressPercent = 27f,
            etaSeconds = -1L,
            statusMessage = "Paused",
          ),
      )
    store.save(state)
    assertTrue(file.isFile)
    assertEquals(state, store.load())

    // Corrupt JSON does not crash startup.
    file.writeText("{corrupted")
    assertNull(store.load())

    // Saving empty state cleans the file from disk.
    store.save(PersistedDownloadQueueState())
    assertFalse(file.exists())
  }

  @Test
  fun codecRoundTripsManualFormatOverride() {
    val state =
      PersistedDownloadQueueState(
        queuedTasks =
          listOf(
            QueuedDownloadTask(
              id = "override-1",
              options =
                DownloadRequestOptions(
                  url = "https://cdn.example.com/blob/42",
                  quality = VideoQuality.GIF,
                  formatOverride = DownloadFormatOverride.FORCE_RAW,
                ),
            ),
          ),
      )
    val encoded = DownloadQueueCodec.encode(state)
    val decoded = DownloadQueueCodec.decode(encoded)
    assertEquals(DownloadFormatOverride.FORCE_RAW, decoded?.queuedTasks?.single()?.options?.formatOverride)
  }
}

package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdClassifierTest {
  @Test
  fun separatesPrerollAdsAndShortClipsFromMainMovie() {
    val mainMovie =
      DetectedMedia(
        url = "https://cdn.example.com/movies/full_film.m3u8",
        type = DetectedMediaType.HLS,
        fileName = "full_film.m3u8",
        host = "cdn.example.com",
        durationSeconds = 5400,
        height = 1080,
      )
    val shortAd =
      DetectedMedia(
        url = "https://ad-cdn.example.net/promo_15s.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "promo_15s.mp4",
        host = "ad-cdn.example.net",
        durationSeconds = 15,
        fileSizeBytes = 1_200_000L,
      )
    val borderlineRelativeAd =
      DetectedMedia(
        url = "https://cdn2.example.net/intro.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "intro.mp4",
        host = "cdn2.example.net",
        durationSeconds = 50,
        fileSizeBytes = 4_000_000L,
      )

    val result = AdClassifier.classify(listOf(shortAd, borderlineRelativeAd, mainMovie))

    assertEquals(listOf(mainMovie), result.mainMedia)
    assertEquals(2, result.suspectedAds.size)
    assertTrue(result.suspectedAds.any { it.media == shortAd && it.reasons.any { r -> r.contains("Short clip") } })
    assertTrue(result.suspectedAds.any { it.media == borderlineRelativeAd && it.reasons.any { r -> r.contains("Much shorter") } })
  }

  @Test
  fun doesNotFalselyFlagLongLowBitrateVideoOrDownloadsPath() {
    val lecture =
      DetectedMedia(
        url = "https://example.edu/downloads/lecture_01.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "lecture_01.mp4",
        host = "example.edu",
        durationSeconds = 240,
        fileSizeBytes = 1_800_000L,
      )

    val result = AdClassifier.classify(listOf(lecture))
    assertEquals(listOf(lecture), result.mainMedia)
    assertTrue(result.suspectedAds.isEmpty())
  }

  @Test
  fun flagsDomAutoLoopMutedAndRelativeSmallMp4WithoutDuration() {
    val largeMovie =
      DetectedMedia(
        url = "https://cdn.example.com/movie.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "movie.mp4",
        host = "cdn.example.com",
        fileSizeBytes = 120L * 1024L * 1024L,
      )
    val smallClip =
      DetectedMedia(
        url = "https://cdn.example.com/clip.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "clip.mp4",
        host = "cdn.example.com",
        fileSizeBytes = 4L * 1024L * 1024L,
      )
    val bannerLoop =
      DetectedMedia(
        url = "https://cdn.example.com/hero.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "hero.mp4",
        host = "cdn.example.com",
        isDomAutoLoopMuted = true,
        durationSeconds = 12,
      )

    val result = AdClassifier.classify(listOf(largeMovie, smallClip, bannerLoop))
    assertEquals(listOf(largeMovie), result.mainMedia)
    assertEquals(2, result.suspectedAds.size)
  }

  @Test
  fun documentsAreNeverClassifiedAsSuspectedAds() {
    val smallEpub =
      DetectedMedia(
        url = "https://books.example.com/novel.epub",
        type = DetectedMediaType.DOCUMENT,
        fileName = "novel.epub",
        host = "books.example.com",
        fileSizeBytes = 12_000L,
        extensionHint = "epub",
      )
    val largeVideo =
      DetectedMedia(
        url = "https://cdn.example.com/trailer.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "trailer.mp4",
        host = "cdn.example.com",
        fileSizeBytes = 80L * 1024L * 1024L,
      )

    val result = AdClassifier.classify(listOf(smallEpub, largeVideo))
    assertTrue(result.suspectedAds.isEmpty())
    assertTrue(smallEpub in result.mainMedia)
  }

  @Test
  fun audioAndAudiobookChaptersAreNeverClassifiedAsSuspectedAds() {
    val shortIntroAudio =
      DetectedMedia(
        url = "https://audiobooks.example.com/ch01.mp3",
        type = DetectedMediaType.AUDIO,
        fileName = "ch01.mp3",
        host = "audiobooks.example.com",
        durationSeconds = 25,
        fileSizeBytes = 120_000L,
        extensionHint = "mp3",
      )
    val hugeVideo =
      DetectedMedia(
        url = "https://cdn.example.com/movie.mp4",
        type = DetectedMediaType.VIDEO,
        fileName = "movie.mp4",
        host = "cdn.example.com",
        fileSizeBytes = 150L * 1024L * 1024L,
      )

    val result = AdClassifier.classify(listOf(shortIntroAudio, hugeVideo))
    assertTrue(result.suspectedAds.isEmpty())
    assertTrue(shortIntroAudio in result.mainMedia)
  }

  @Test
  fun normalGifsStayInMainMediaWhileAdMarkedGifsAreFlagged() {
    val normalGif =
      DetectedMedia(
        url = "https://media.giphy.com/media/123/giphy.gif",
        type = DetectedMediaType.GIF,
        fileName = "giphy.gif",
        host = "media.giphy.com",
        fileSizeBytes = 350_000L,
        isDomAutoLoopMuted = true,
      )
    val adBannerGif =
      DetectedMedia(
        url = "https://cdn.example.com/ads/promo.gif",
        type = DetectedMediaType.GIF,
        fileName = "promo.gif",
        host = "cdn.example.com",
        fileSizeBytes = 250_000L,
      )

    val result = AdClassifier.classify(listOf(normalGif, adBannerGif))
    assertEquals(listOf(normalGif), result.mainMedia)
    assertEquals(1, result.suspectedAds.size)
    assertEquals(adBannerGif, result.suspectedAds.single().media)
  }
}

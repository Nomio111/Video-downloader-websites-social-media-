package com.example.videodownloader.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.videodownloader.R
import com.example.videodownloader.data.AppLanguage
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.BookCategory
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.data.BrowserSearchEngine
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.CinemaCategory
import com.example.videodownloader.data.CinemaSource
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.MangaChapterLanguageFilter
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.MultiSourceSearchHelper
import com.example.videodownloader.data.MusicSource
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.ui.main.HistoryMediaFilter

@Composable
fun VideoQuality.localizedLabel(): String =
  when (this) {
    VideoQuality.BEST -> stringResource(R.string.quality_best_mp4)
    VideoQuality.AUDIO -> stringResource(R.string.quality_audio_only)
    else -> label
  }

@Composable
fun AudioBitrate.localizedLabel(): String =
  when (this) {
    AudioBitrate.AUTO -> stringResource(R.string.bitrate_best)
    else -> label
  }

@Composable
fun HistoryMediaFilter.localizedLabel(): String =
  when (this) {
    HistoryMediaFilter.ALL -> stringResource(R.string.filter_all)
    HistoryMediaFilter.VIDEO -> stringResource(R.string.filter_video)
    HistoryMediaFilter.AUDIO -> stringResource(R.string.filter_audio)
    HistoryMediaFilter.BOOKS -> stringResource(R.string.filter_books)
    HistoryMediaFilter.GIF -> stringResource(R.string.filter_gif)
  }

@Composable
fun MusicSource.localizedLabel(): String =
  when (this) {
    MusicSource.AUTO -> stringResource(R.string.label_auto)
    else -> label
  }

@Composable
fun CinemaCategory.localizedLabel(): String =
  when (this) {
    CinemaCategory.ALL -> stringResource(R.string.filter_all)
    CinemaCategory.MOVIES -> stringResource(R.string.filter_movies)
    CinemaCategory.ANIME -> stringResource(R.string.filter_anime)
  }

@Composable
fun CinemaSource.localizedLabel(): String =
  when (this) {
    CinemaSource.AUTO -> stringResource(R.string.label_auto)
    CinemaSource.CUSTOM -> stringResource(R.string.cinema_source_custom)
    else -> label
  }

@Composable
fun BookCategory.localizedLabel(): String =
  when (this) {
    BookCategory.ALL -> stringResource(R.string.filter_all)
    BookCategory.BOOKS -> stringResource(R.string.filter_books)
    BookCategory.MANGA -> stringResource(R.string.filter_manga)
    BookCategory.AUDIOBOOKS -> stringResource(R.string.filter_audiobooks)
  }

@Composable
fun BookSource.localizedLabel(): String =
  when (this) {
    BookSource.AUTO -> stringResource(R.string.label_auto)
    BookSource.PODCASTS -> stringResource(R.string.source_podcasts)
    else -> label
  }

@Composable
fun MangaChapterLanguageFilter.localizedLabel(): String =
  when (this) {
    MangaChapterLanguageFilter.ALL -> stringResource(R.string.filter_all)
    else -> label
  }

@Composable
fun BrowserCaptureFilter.localizedLabel(): String =
  when (this) {
    BrowserCaptureFilter.ALL -> stringResource(R.string.filter_all)
    BrowserCaptureFilter.VIDEO -> stringResource(R.string.filter_video)
    BrowserCaptureFilter.GIFS -> stringResource(R.string.filter_gifs)
    BrowserCaptureFilter.AUDIO -> stringResource(R.string.filter_audio)
    BrowserCaptureFilter.BOOKS -> stringResource(R.string.filter_books)
  }

@Composable
fun BrowserCaptureFilter.localizedDescription(): String =
  when (this) {
    BrowserCaptureFilter.ALL -> stringResource(R.string.capture_desc_all)
    BrowserCaptureFilter.VIDEO -> stringResource(R.string.capture_desc_video)
    BrowserCaptureFilter.GIFS -> stringResource(R.string.capture_desc_gifs)
    BrowserCaptureFilter.AUDIO -> stringResource(R.string.capture_desc_audio)
    BrowserCaptureFilter.BOOKS -> stringResource(R.string.capture_desc_books)
  }

@Composable
fun AppThemeMode.localizedLabel(): String =
  when (this) {
    AppThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    AppThemeMode.LIGHT -> stringResource(R.string.theme_light)
    AppThemeMode.DARK -> stringResource(R.string.theme_dark)
  }

@Composable
fun AppLanguage.localizedLabel(): String =
  when (this) {
    AppLanguage.SYSTEM -> stringResource(R.string.lang_system)
    AppLanguage.EN, AppLanguage.RU -> label
  }

@Composable
fun EngineUpdateChannel.localizedLabel(): String =
  when (this) {
    EngineUpdateChannel.STABLE -> stringResource(R.string.channel_stable)
    EngineUpdateChannel.NIGHTLY -> stringResource(R.string.channel_nightly)
  }

@Composable
fun MediaLanguagePreference.localizedLabel(): String =
  when (this) {
    MediaLanguagePreference.AUTO -> stringResource(R.string.lang_pref_auto)
    MediaLanguagePreference.ORIGINAL -> stringResource(R.string.lang_pref_original)
    MediaLanguagePreference.RU,
    MediaLanguagePreference.EN,
    MediaLanguagePreference.UK,
    MediaLanguagePreference.JA,
    MediaLanguagePreference.DE,
    MediaLanguagePreference.FR,
    MediaLanguagePreference.ES,
    MediaLanguagePreference.KO,
    MediaLanguagePreference.ZH,
    -> label
  }

@Composable
fun BrowserSearchEngine.localizedLabel(): String =
  when (this) {
    BrowserSearchEngine.YANDEX -> stringResource(R.string.search_engine_yandex)
    BrowserSearchEngine.DUCKDUCKGO, BrowserSearchEngine.GOOGLE -> label
  }

@Composable
fun BrowserUserAgentProfile.localizedLabel(): String =
  when (this) {
    BrowserUserAgentProfile.MOBILE -> stringResource(R.string.ua_profile_mobile)
    BrowserUserAgentProfile.DESKTOP -> stringResource(R.string.ua_profile_desktop)
    BrowserUserAgentProfile.TABLET -> stringResource(R.string.ua_profile_tablet)
    BrowserUserAgentProfile.FIREFOX_DESKTOP -> stringResource(R.string.ua_profile_firefox)
    BrowserUserAgentProfile.SAFARI_IOS -> stringResource(R.string.ua_profile_safari_ios)
    BrowserUserAgentProfile.CUSTOM -> stringResource(R.string.ua_profile_custom)
  }

@Composable
fun formatMusicSourcesLabel(sources: Set<MusicSource>): String {
  val labels = sources.associateWith { it.localizedLabel() }
  return MultiSourceSearchHelper.formatSelectionSummary(
    selected = sources,
    autoValue = MusicSource.AUTO,
    labelOf = { labels[it] ?: it.label },
  )
}

@Composable
fun formatCinemaSourcesLabel(sources: Set<CinemaSource>): String {
  val labels = sources.associateWith { it.localizedLabel() }
  return MultiSourceSearchHelper.formatSelectionSummary(
    selected = sources,
    autoValue = CinemaSource.AUTO,
    labelOf = { labels[it] ?: it.label },
  )
}

@Composable
fun formatBookSourcesLabel(sources: Set<BookSource>): String {
  val labels = sources.associateWith { it.localizedLabel() }
  return MultiSourceSearchHelper.formatSelectionSummary(
    selected = sources,
    autoValue = BookSource.AUTO,
    labelOf = { labels[it] ?: it.label },
  )
}

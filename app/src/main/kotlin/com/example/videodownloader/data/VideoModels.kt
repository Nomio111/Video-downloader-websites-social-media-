package com.example.videodownloader.data

import java.net.URI
import java.util.Locale
import kotlinx.coroutines.flow.Flow

enum class VideoQuality(
  val label: String,
  val maxHeight: Int? = null,
  val isAudioOnly: Boolean = false,
  val isGif: Boolean = false,
) {
  BEST("Best MP4"),
  P1080("1080p", maxHeight = 1080),
  P720("720p", maxHeight = 720),
  P480("480p", maxHeight = 480),
  P360("360p", maxHeight = 360),
  AUDIO("Audio only", isAudioOnly = true),
  GIF("GIF", maxHeight = 360, isGif = true),
}

enum class AudioFormat(val label: String, val ytDlpValue: String) {
  M4A("M4A", "m4a"),
  MP3("MP3", "mp3"),
  OPUS("OPUS", "opus"),
  FLAC("FLAC", "flac"),
}

enum class AudioBitrate(val label: String, val ytDlpQualityArg: String) {
  AUTO("Best", "0"),
  K320("320 kbps", "320K"),
  K192("192 kbps", "192K"),
  K128("128 kbps", "128K"),
  ;

  fun ytDlpQualityArgFor(format: AudioFormat): String =
    when {
      format == AudioFormat.OPUS && this == K320 -> "256K"
      else -> ytDlpQualityArg
    }
}

enum class MusicSource(val label: String) {
  AUTO("Auto"),
  SOUNDCLOUD("SoundCloud"),
  DEEZER("Deezer"),
  ARCHIVE_AUDIO("Archive.org"),
  YOUTUBE("YouTube"),
}

enum class CinemaCategory(val label: String) {
  ALL("All"),
  MOVIES("Movies"),
  ANIME("Anime"),
}

enum class CinemaSource(val label: String) {
  AUTO("Auto"),
  RUTUBE("Rutube"),
  ANILIBRIA("AniLibria"),
  VK_VIDEO("VK Video"),
  DAILYMOTION("Dailymotion"),
  ARCHIVE("Archive.org"),
  YOUTUBE("YouTube"),
  CUSTOM("Custom"),
}

enum class BookCategory(val label: String) {
  ALL("All"),
  BOOKS("Books"),
  MANGA("Manga"),
  AUDIOBOOKS("Audiobooks"),
}

enum class BookFormat(val label: String, val extension: String) {
  PDF("PDF", "pdf"),
  EPUB("EPUB", "epub"),
  FB2("FB2", "fb2"),
  CBZ("CBZ", "cbz"),
}

enum class BookSource(val label: String) {
  AUTO("Auto"),
  MANGADEX("MangaDex"),
  LIBRIVOX("LibriVox"),
  PODCASTS("Podcasts"),
  ARCHIVE("Archive.org"),
  OPEN_LIBRARY("Open Library"),
  GUTENDEX("Gutenberg"),
  OPDS("OPDS"),
}

enum class AppThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class AppLanguage(val label: String, val languageTag: String?) {
  SYSTEM("System", null),
  EN("English", "en"),
  RU("Русский", "ru"),
}

enum class BrowserSearchEngine(val label: String, val queryUrlPrefix: String) {
  DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
  YANDEX("Yandex", "https://ya.ru/search/?text="),
  GOOGLE("Google", "https://www.google.com/search?q="),
}

enum class BrowserUserAgentProfile(
  val label: String,
  val fixedUserAgent: String?,
  val isDesktopProfile: Boolean = false,
) {
  MOBILE("Mobile", null, isDesktopProfile = false),
  DESKTOP(
    "Desktop",
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    isDesktopProfile = true,
  ),
  TABLET(
    "Tablet",
    "Mozilla/5.0 (Linux; Android 14; Pixel Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    isDesktopProfile = false,
  ),
  FIREFOX_DESKTOP(
    "Firefox",
    "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0",
    isDesktopProfile = true,
  ),
  SAFARI_IOS(
    "Safari iOS",
    "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1",
    isDesktopProfile = false,
  ),
  CUSTOM("Custom", null, isDesktopProfile = false),
}

/** Resolves the effective WebView/download User-Agent for the chosen profile and toolbar desktop toggle. */
fun resolveBrowserUserAgent(
  profile: BrowserUserAgentProfile,
  isDesktopMode: Boolean,
  mobileUserAgent: String,
  customUserAgent: String?,
): String {
  if (isDesktopMode && !profile.isDesktopProfile) {
    return BrowserUserAgentProfile.DESKTOP.fixedUserAgent!!
  }
  if (!isDesktopMode && profile.isDesktopProfile) {
    return mobileUserAgent
  }
  return when (profile) {
    BrowserUserAgentProfile.MOBILE -> mobileUserAgent
    BrowserUserAgentProfile.CUSTOM -> customUserAgent?.trim()?.takeIf { it.isNotEmpty() } ?: mobileUserAgent
    else -> profile.fixedUserAgent ?: mobileUserAgent
  }
}

sealed interface MediaPostProcessRequest {
  data class ExtractAudio(val format: AudioFormat) : MediaPostProcessRequest

  data class CompressVideo(val maxHeight: Int) : MediaPostProcessRequest

  data class TrimVideo(val timeRange: DownloadTimeRange) : MediaPostProcessRequest

  data class ConvertToGif(
    val timeRange: DownloadTimeRange? = null,
    val maxHeight: Int = 360,
  ) : MediaPostProcessRequest
}

enum class BrowserCaptureFilter(val label: String, val description: String) {
  ALL("All", "Videos, GIFs, audio & books"),
  VIDEO("Video", "HLS, DASH & video files"),
  GIFS("GIFs", "Animated GIF files"),
  AUDIO("Audio", "MP3, M4B, OGG, FLAC..."),
  BOOKS("Books", "PDF, EPUB, FB2, CBZ, TORRENT"),
}

enum class EngineUpdateChannel(val label: String) {
  STABLE("Stable"),
  NIGHTLY("Nightly"),
}

val CONCURRENT_FRAGMENT_OPTIONS: List<Int> = listOf(1, 2, 4, 8)
const val DEFAULT_CONCURRENT_FRAGMENTS: Int = 4

fun normalizeConcurrentFragments(value: Int): Int =
  if (value in CONCURRENT_FRAGMENT_OPTIONS) value else DEFAULT_CONCURRENT_FRAGMENTS

data class DownloadHttpHeaders(
  val referer: String? = null,
  val origin: String? = null,
  val userAgent: String? = null,
  val cookiesByUrl: Map<String, String> = emptyMap(),
)

data class DownloadTimeRange(
  val startSeconds: Long? = null,
  val endSeconds: Long? = null,
) {
  fun formattedStart(): String = formatTimecode(startSeconds ?: 0L)

  fun formattedEnd(): String = endSeconds?.let(::formatTimecode) ?: "End"

  fun displayLabel(): String = "${formattedStart()} – ${formattedEnd()}"

  fun toYtDlpSectionSpec(): String {
    val startSpec = formatTimecode(startSeconds ?: 0L)
    val endSpec = endSeconds?.let(::formatTimecode) ?: "inf"
    return "*$startSpec-$endSpec"
  }

  fun toFileNameTag(): String {
    val startTag = formatTimecode(startSeconds ?: 0L).replace(':', '-')
    val endTag = (endSeconds?.let(::formatTimecode) ?: "end").replace(':', '-')
    return "${startTag}_to_${endTag}"
  }
}

fun formatTimecode(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  val hours = safe / 3600L
  val minutes = (safe % 3600L) / 60L
  val seconds = safe % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}

data class MusicTrackMetadata(
  val title: String,
  val artist: String? = null,
  val album: String? = null,
  val durationSeconds: Int? = null,
  val thumbnailUrl: String? = null,
  val spotifyUrl: String? = null,
)

data class MusicSearchResult(
  val id: String,
  val title: String,
  val artist: String? = null,
  val album: String? = null,
  val durationSeconds: Int? = null,
  val thumbnailUrl: String? = null,
  val downloadUrl: String,
  val isSpotifySource: Boolean = false,
  val sourceLabel: String? = null,
)

data class LyricsData(
  val syncedLrc: String? = null,
  val plainText: String? = null,
)

data class MusicCollectionResult(
  val collectionTitle: String? = null,
  val tracks: List<MusicSearchResult> = emptyList(),
  val isSpotifyCollection: Boolean = false,
  val isTruncated: Boolean = false,
)

data class CinemaSearchResult(
  val id: String,
  val title: String,
  val author: String? = null,
  val authorId: String? = null,
  val categoryLabel: String? = null,
  val year: String? = null,
  val durationSeconds: Int? = null,
  val thumbnailUrl: String? = null,
  val downloadUrl: String,
  val sourceLabel: String,
)

data class CinemaSearchCollection(
  val results: List<CinemaSearchResult> = emptyList(),
)

data class BookSearchResult(
  val id: String,
  val title: String,
  val author: String? = null,
  val year: String? = null,
  val language: String? = null,
  val isManga: Boolean = false,
  val isAudiobook: Boolean = false,
  val hasDownloadableChapters: Boolean = false,
  val thumbnailUrl: String? = null,
  val targetUrl: String,
  val webUrl: String,
  val sourceLabel: String,
)

data class BookSearchCollection(
  val results: List<BookSearchResult> = emptyList(),
)

data class MangaChapter(
  val id: String,
  val chapterNumber: String? = null,
  val volume: String? = null,
  val title: String? = null,
  val language: String? = null,
  val pageCount: Int = 0,
  val downloadSpec: String,
)

data class AudiobookChapter(
  val id: String,
  val sectionNumber: Int,
  val title: String,
  val downloadUrl: String,
  val durationSeconds: Int? = null,
  val formatLabel: String? = null,
  val sizeBytes: Long? = null,
  val reader: String? = null,
)

enum class MangaChapterLanguageFilter(val label: String, val code: String?) {
  ALL("All", null),
  RU("RU", "RU"),
  EN("EN", "EN"),
}

enum class MediaLanguagePreference(
  val label: String,
  val isoCode: String? = null,
) {
  AUTO("Auto"),
  RU("RU", "ru"),
  EN("EN", "en"),
  ORIGINAL("Original"),
  UK("UK", "uk"),
  JA("JA", "ja"),
  DE("DE", "de"),
  FR("FR", "fr"),
  ES("ES", "es"),
  KO("KO", "ko"),
  ZH("ZH", "zh"),
}

enum class SavedMediaKind {
  MANGA,
  BOOK,
  AUDIOBOOK,
  MOVIE,
}

data class MediaBookmark(
  val id: String,
  val kind: SavedMediaKind,
  val title: String,
  val subtitle: String? = null,
  val thumbnailUrl: String? = null,
  val targetUrl: String,
  val webUrl: String,
  val sourceLabel: String,
  val author: String? = null,
  val authorId: String? = null,
  val lastKnownCount: Int = 0,
  val latestReleaseLabel: String? = null,
  val newUpdatesCount: Int = 0,
  val latestUpdateLabel: String? = null,
  val lastCheckedAtMs: Long = 0L,
  val addedAtMs: Long = 0L,
)

enum class DownloadOrigin {
  DOWNLOADER,
  MUSIC,
  MOVIES,
  BOOKS,
  BROWSER,
}

enum class DownloadFormatOverride {
  AUTO,
  FORCE_GIF,
  FORCE_VIDEO,
  FORCE_AUDIO,
  FORCE_RAW,
}

data class DownloadRequestOptions(
  val url: String,
  val quality: VideoQuality,
  val audioFormat: AudioFormat = AudioFormat.M4A,
  val includeSubtitles: Boolean = false,
  val customTitle: String? = null,
  val pageUrl: String? = null,
  val headers: DownloadHttpHeaders? = null,
  val allowDirectFallback: Boolean = false,
  val timeRange: DownloadTimeRange? = null,
  val removeSponsors: Boolean = false,
  val embedAudioMetadata: Boolean = true,
  val audioBitrate: AudioBitrate = AudioBitrate.AUTO,
  val embedLyrics: Boolean = true,
  val musicMetadata: MusicTrackMetadata? = null,
  val preferredMusicSource: MusicSource = MusicSource.AUTO,
  val preferredBookFormat: BookFormat = BookFormat.PDF,
  val documentExtension: String? = null,
  val isDirectAudioFile: Boolean = false,
  val isDirectGifFile: Boolean = false,
  val formatOverride: DownloadFormatOverride = DownloadFormatOverride.AUTO,
  val origin: DownloadOrigin = DownloadOrigin.DOWNLOADER,
  val audioLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val subtitleLanguage: MediaLanguagePreference = MediaLanguagePreference.AUTO,
  val customSubfolder: String? = null,
)

data class QueuedDownloadTask(
  val id: String,
  val options: DownloadRequestOptions,
)

data class PausedDownloadTask(
  val task: QueuedDownloadTask,
  val progressPercent: Float,
  val etaSeconds: Long,
  val statusMessage: String?,
  val waitingForWifi: Boolean = false,
  val waitingForNetwork: Boolean = false,
  val waitingForSchedule: Boolean = false,
  val waitingForCharging: Boolean = false,
)

class DownloadPausedException : Exception("Download paused")

data class DownloadProgress(
  val percent: Float,
  val etaSeconds: Long,
  val statusLine: String,
)

data class DownloadedItem(
  val id: String,
  val fileName: String,
  val contentUri: String,
  val mimeType: String,
  val sizeBytes: Long,
  val savedLocation: String = "Movies/VideoDownloader",
  val dateAddedMs: Long = 0L,
)

data class QuickSiteShortcut(
  val name: String,
  val url: String,
  val subtitle: String,
  val isCustom: Boolean = false,
)

data class BrowserHistoryItem(
  val url: String,
  val title: String,
  val visitedAtMs: Long,
)

data class PlaylistEntry(
  val id: String,
  val title: String,
  val url: String,
  val durationSeconds: Int? = null,
  val uploader: String? = null,
)

data class PlaylistInfo(
  val title: String,
  val sourceUrl: String,
  val entries: List<PlaylistEntry>,
)

data class VideoPreviewInfo(
  val sourceUrl: String,
  val title: String,
  val uploader: String? = null,
  val durationSeconds: Int? = null,
  val thumbnailUrl: String? = null,
  val estimatedSizesByQuality: Map<VideoQuality, Long> = emptyMap(),
)

enum class EngineUpdateStatus {
  DONE,
  ALREADY_UP_TO_DATE,
}

sealed interface DownloadEvent {
  data class Progress(val progress: DownloadProgress) : DownloadEvent

  data class Completed(val item: DownloadedItem) : DownloadEvent
}

interface VideoRepository {
  fun download(
    options: DownloadRequestOptions,
    processId: String,
  ): Flow<DownloadEvent>

  fun cancel(processId: String)

  fun pause(processId: String) = Unit

  suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus

  fun getEngineVersion(): String? = null

  suspend fun clearEngineCache(): Boolean = true

  suspend fun getCacheSizeBytes(): Long = 0L

  suspend fun loadSavedItems(): List<DownloadedItem> = emptyList()

  suspend fun deleteSavedItem(item: DownloadedItem): Boolean = false

  suspend fun renameOrMoveSavedItem(
    item: DownloadedItem,
    newBaseName: String?,
    newSubfolder: String?,
  ): DownloadedItem? = null

  suspend fun postProcessSavedItem(
    item: DownloadedItem,
    request: MediaPostProcessRequest,
  ): DownloadedItem = throw UnsupportedOperationException("Post-processing is not supported")

  fun hasCookies(): Boolean = false

  suspend fun importCookies(sourceUri: String): Boolean = false

  fun clearCookies() = Unit

  suspend fun fetchPlaylist(url: String): PlaylistInfo =
    PlaylistInfo(title = "", sourceUrl = url, entries = emptyList())

  fun cancelPlaylistFetch() = Unit

  suspend fun fetchVideoPreview(url: String): VideoPreviewInfo? = null

  fun cancelPreviewFetch() = Unit

  suspend fun searchMusic(
    queryOrUrl: String,
    source: MusicSource = MusicSource.AUTO,
  ): MusicCollectionResult = MusicCollectionResult()

  fun cancelMusicSearch() = Unit

  suspend fun searchCinema(
    query: String,
    category: CinemaCategory = CinemaCategory.ALL,
    source: CinemaSource = CinemaSource.AUTO,
    fullLengthOnly: Boolean = false,
  ): CinemaSearchCollection = CinemaSearchCollection()

  fun cancelCinemaSearch() = Unit

  suspend fun searchBooksAndManga(
    query: String,
    category: BookCategory = BookCategory.ALL,
    source: BookSource = BookSource.AUTO,
  ): BookSearchCollection = BookSearchCollection()

  suspend fun fetchMangaChapters(mangaId: String): List<MangaChapter> = emptyList()

  suspend fun fetchAudiobookChapters(book: BookSearchResult): List<AudiobookChapter> = emptyList()

  fun cancelBookSearch() = Unit

  suspend fun fetchCinemaSeriesEpisodes(seed: CinemaSearchResult): List<CinemaSearchResult> = emptyList()

  fun cancelCinemaSeriesFetch() = Unit

  suspend fun pruneOrphanedPartialJobs(retainedProcessIds: Set<String>) = Unit
}

/** Formats raw yt-dlp or direct-download error output into a concise, actionable message. */
fun formatDownloadError(
  rawMessage: String?,
  sourceUrl: String? = null,
  exhaustedNetworkRetries: Int = 0,
): String {
  val text = rawMessage?.trim().orEmpty()
  if (text.isBlank()) {
    return if (exhaustedNetworkRetries > 0) {
      "Download failed after $exhaustedNetworkRetries automatic network retries.\n\n" +
        "What you can try:\n" +
        "1. Check your internet connection or switch/disable your VPN.\n" +
        "2. Tap Retry to resume the download from where it stopped.\n" +
        "3. Open the link in the built-in Browser tab if the server keeps dropping requests."
    } else {
      "Failed to download video"
    }
  }

  val isYoutubeSource =
    (sourceUrl == null &&
      !text.contains("Unsupported URL", ignoreCase = true) &&
      !text.contains("Unable to extract", ignoreCase = true)) ||
      isYouTubeUrl(sourceUrl) ||
      text.contains("[youtube", ignoreCase = true)

  if (
    text.contains("DRM protected", ignoreCase = true) ||
      text.contains("drm-protected", ignoreCase = true)
  ) {
    return "This track is DRM-protected (for example SoundCloud Go+) and cannot be downloaded directly.\n\n" +
      "Try another search result for the same song, or switch the Music source to Auto or YouTube."
  }

  if (
    text.contains("ENOSPC", ignoreCase = true) ||
      text.contains("No space left on device", ignoreCase = true) ||
      text.contains("not enough space", ignoreCase = true) ||
      text.contains("disk full", ignoreCase = true)
  ) {
    return "Not enough storage space on your device (ENOSPC).\n\n" +
      "What you can try:\n" +
      "1. Free up space on your phone and tap Retry.\n" +
      "2. Clear temporary files/cache in Settings (gear icon).\n" +
      "3. Choose a smaller quality (for example 480p or Audio) or another download folder."
  }

  if (
    HTTP_429_REGEX.containsMatchIn(text) ||
      text.contains("too many requests", ignoreCase = true) ||
      text.contains("rate limit", ignoreCase = true) ||
      text.contains("rate-limit", ignoreCase = true)
  ) {
    return "Too many requests — the server temporarily rate-limited downloads (HTTP 429).\n\n" +
      "What you can try:\n" +
      "1. Wait a few minutes before tapping Retry.\n" +
      "2. Switch or disable your VPN (shared VPN IPs hit limits quickly).\n" +
      "3. Lower concurrent fragments or set a speed limit in Settings."
  }

  if (
    HTTP_404_OR_410_REGEX.containsMatchIn(text) ||
      text.contains("private video", ignoreCase = true) ||
      text.contains("this video is private", ignoreCase = true) ||
      text.contains("video unavailable", ignoreCase = true) ||
      text.contains("this video has been removed", ignoreCase = true) ||
      text.contains("has been deleted", ignoreCase = true) ||
      text.contains("account associated with this video has been terminated", ignoreCase = true)
  ) {
    return "The link is expired, removed, or private (404 / 410 / Private).\n\n" +
      "What you can try:\n" +
      "1. Check that the link still opens in your browser.\n" +
      "2. If it is a private or members-only video, attach cookies.txt in Settings or open it in the built-in Browser tab.\n" +
      "3. For a direct stream link from the browser, refresh the page and press Play again."
  }

  if (
    text.contains("HTTP Error 403", ignoreCase = true) ||
      text.contains("403: Forbidden", ignoreCase = true)
  ) {
    return if (isYoutubeSource) {
      "YouTube rejected the request (403 Forbidden).\n\n" +
        "What you can try:\n" +
        "1. Update yt-dlp (tap Refresh or Nightly in Settings) and clear cache.\n" +
        "2. Switch or disable your VPN (many VPN IPs are blocked).\n" +
        "3. For songs, search via SoundCloud or Auto in the Music tab."
    } else {
      "The website rejected direct access (403 Forbidden).\n\n" +
        "What you can try:\n" +
        "1. Open this page in the built-in Browser tab and press Play — the app will capture the video stream with the site's headers and cookies.\n" +
        "2. Update yt-dlp in Settings if it is a supported platform."
    }
  }

  if (
    text.contains("Sign in to confirm", ignoreCase = true) ||
      text.contains("not a bot", ignoreCase = true)
  ) {
    return "YouTube requested verification (\"Sign in to confirm you're not a bot\").\n\n" +
      "What you can try:\n" +
      "1. Tap the refresh button at the top to update yt-dlp.\n" +
      "2. Disable your VPN or switch servers (YouTube often flags VPN IPs).\n" +
      "3. Attach your cookies.txt in Settings (gear icon)."
  }

  if (
    text.contains("Unsupported URL", ignoreCase = true) ||
      text.contains("Unable to extract", ignoreCase = true) ||
      text.contains("No video formats found", ignoreCase = true)
  ) {
    return "Direct extraction could not find a video on this page.\n\n" +
      "Open the link in the built-in Browser tab and start playing the video — the video detector will capture the stream (.mp4 / .m3u8 / .mpd) for download."
  }

  val errorLines =
    text
      .lineSequence()
      .map { it.trim() }
      .filter { it.isNotBlank() && !it.startsWith("WARNING:", ignoreCase = true) }
      .filter { line ->
        !line.startsWith("It is strongly recommended", ignoreCase = true) &&
          !line.startsWith("Run \"yt-dlp", ignoreCase = true) &&
          !line.startsWith("to update.", ignoreCase = true) &&
          !line.startsWith("To suppress this warning", ignoreCase = true) &&
          !line.startsWith("--no-update", ignoreCase = true)
      }
      .toList()

  val conciseRaw = (errorLines.ifEmpty { listOf(text) }).takeLast(4).joinToString("\n")
  val concise = if (conciseRaw.length > 350) conciseRaw.take(347) + "..." else conciseRaw
  if (exhaustedNetworkRetries > 0) {
    return "Connection failed after $exhaustedNetworkRetries automatic network retries.\n\n" +
      "What you can try:\n" +
      "1. Check your internet connection or switch/disable your VPN.\n" +
      "2. Tap Retry to resume the download from where it stopped.\n" +
      "3. Open the link in the built-in Browser tab if the server keeps dropping requests.\n\n" +
      "Details: $concise"
  }
  return concise
}

private val HTTP_429_REGEX = Regex("""(?i)\b(?:http(?:\s+error)?\s*429|429\s*:\s*too\s+many\s+requests|status(?:\s+code)?\s*[:=]?\s*429)\b""")
private val HTTP_404_OR_410_REGEX = Regex("""(?i)\b(?:http(?:\s+error)?\s*(?:404|410)|404\s*:\s*not\s+found|410\s*:\s*gone|status(?:\s+code)?\s*[:=]?\s*(?:404|410))\b""")

internal fun isYouTubeUrl(url: String?): Boolean {
  val host = runCatching { URI(url ?: return false).host?.lowercase() }.getOrNull() ?: return false
  return host == "youtu.be" || host.endsWith(".youtu.be") || host == "youtube.com" || host.endsWith(".youtube.com")
}

internal fun isYouTubeTarget(url: String?): Boolean {
  val trimmed = url?.trim().orEmpty()
  if (trimmed.isEmpty()) return false
  return isYouTubeUrl(trimmed) ||
    trimmed.startsWith("ytsearch", ignoreCase = true) ||
    trimmed.startsWith("ytmsearch", ignoreCase = true)
}

internal fun isSoundCloudUrl(url: String?): Boolean {
  val trimmed = url?.trim().orEmpty()
  if (trimmed.startsWith("scsearch", ignoreCase = true)) return true
  val host = runCatching { URI(trimmed).host?.lowercase() }.getOrNull() ?: return false
  return host == "soundcloud.com" ||
    host.endsWith(".soundcloud.com") ||
    host == "api.soundcloud.com" ||
    host == "on.soundcloud.com"
}

/** Formats a byte count in human-readable KB, MB, or GB units. */
fun formatFileSize(bytes: Long): String {
  val safe = bytes.coerceAtLeast(0L)
  val kb = safe / 1024.0
  val mb = kb / 1024.0
  val gb = mb / 1024.0
  return when {
    gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
    mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
    else -> String.format(Locale.US, "%.0f KB", kb)
  }
}

/** Formats remaining seconds into compact human-readable duration (e.g. `45s`, `7m 05s`, `1h 05m`). */
fun formatEta(etaSeconds: Long): String {
  if (etaSeconds <= 0L) return ""
  val hours = etaSeconds / 3600L
  val minutes = (etaSeconds % 3600L) / 60L
  val seconds = etaSeconds % 60L
  return when {
    hours > 0L -> String.format(Locale.US, "%dh %02dm", hours, minutes)
    minutes > 0L -> String.format(Locale.US, "%dm %02ds", minutes, seconds)
    else -> String.format(Locale.US, "%ds", seconds)
  }
}

/** Formats bytes/second into human-readable speed (`3.4 MB/s`, `820 KB/s`). Returns empty string if <= 0. */
fun formatDownloadSpeed(bytesPerSec: Double): String {
  if (!bytesPerSec.isFinite() || bytesPerSec <= 0.0) return ""
  val kb = bytesPerSec / 1024.0
  val mb = kb / 1024.0
  val gb = mb / 1024.0
  return when {
    gb >= 1.0 -> String.format(Locale.US, "%.2f GB/s", gb)
    mb >= 1.0 -> String.format(Locale.US, "%.1f MB/s", mb)
    kb >= 1.0 -> String.format(Locale.US, "%.0f KB/s", kb)
    else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
  }
}

/** Parses yt-dlp size tokens like `142.30MiB`, `850KiB`, `1.2GB`, `512B` into approximate byte counts. */
internal fun parseSizeTokenToBytes(token: String): Long? {
  val clean = token.trim().removePrefix("~").trim()
  val m = Regex("""^([0-9]+(?:\.[0-9]+)?)\s*([KMG]?i?B)$""", RegexOption.IGNORE_CASE).find(clean) ?: return null
  val value = m.groupValues[1].toDoubleOrNull() ?: return null
  val multiplier =
    when (m.groupValues[2].lowercase(Locale.US)) {
      "b" -> 1.0
      "kb" -> 1_000.0
      "kib" -> 1_024.0
      "mb" -> 1_000_000.0
      "mib" -> 1_048_576.0
      "gb" -> 1_000_000_000.0
      "gib" -> 1_073_741_824.0
      else -> return null
    }
  return (value * multiplier).toLong().coerceAtLeast(0L)
}

/** Formats raw yt-dlp `[download]` progress lines into clean `downloaded / total • speed` metrics. */
internal fun formatYtDlpProgressLine(rawLine: String): String {
  val trimmed = rawLine.trim()
  if (trimmed.isEmpty()) return ""
  val m =
    Regex("""\[download]\s+([0-9.]+)%\s+of\s+~?\s*([^\s]+)(?:\s+at\s+([^\s]+))?""")
      .find(trimmed)
      ?: return trimmed
  val pct = m.groupValues[1].toDoubleOrNull()
  val totalToken = m.groupValues[2]
  val speedToken = m.groupValues.getOrNull(3).orEmpty()
  val totalBytes = parseSizeTokenToBytes(totalToken)
  val sizeText =
    if (totalBytes != null && totalBytes > 0L && pct != null) {
      val downloadedBytes = ((totalBytes * pct) / 100.0).toLong().coerceIn(0L, totalBytes)
      "${formatFileSize(downloadedBytes)} / ${formatFileSize(totalBytes)}"
    } else {
      totalToken
    }
  val speedClean =
    if (speedToken.isNotBlank() && !speedToken.equals("Unknown", ignoreCase = true) && !speedToken.contains("N/A", ignoreCase = true)) {
      val speedBps = parseSizeTokenToBytes(speedToken.removeSuffix("/s"))
      if (speedBps != null) formatDownloadSpeed(speedBps.toDouble()) else speedToken
    } else {
      ""
    }
  return if (speedClean.isNotEmpty()) "$sizeText • $speedClean" else sizeText
}

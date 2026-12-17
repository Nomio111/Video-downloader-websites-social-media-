package com.example.videodownloader.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.net.HttpURLConnection
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class YoutubeDlVideoRepository(
  private val appContext: Context,
  private val settingsStore: SettingsStore? = null,
  private val browserCookieProvider: (String) -> Map<String, String> = { emptyMap() },
) : VideoRepository {
  private val cookiesFile: File
    get() = File(appContext.filesDir, "cookies.txt")
  private val ytdlCacheDir: File
    get() = File(appContext.cacheDir, "ytdl_cache").apply { mkdirs() }

  private class ActiveJobControl(
    val pausedFlag: AtomicBoolean = AtomicBoolean(false),
    val cancelledFlag: AtomicBoolean = AtomicBoolean(false),
    val directConnRef: AtomicReference<HttpURLConnection?> = AtomicReference(null),
    val auxProcessIdRef: AtomicReference<String?> = AtomicReference(null),
    val auxFfmpegProcessRef: AtomicReference<Process?> = AtomicReference(null),
  )

  private val activeJobs = ConcurrentHashMap<String, ActiveJobControl>()
  @Volatile private var activePlaylistProcessId: String? = null
  @Volatile private var activePreviewProcessId: String? = null
  @Volatile private var activeMusicSearchProcessId: String? = null
  @Volatile private var activeCinemaSearchProcessId: String? = null
  @Volatile private var activeCinemaSeriesProcessId: String? = null

  override fun download(
    options: DownloadRequestOptions,
    processId: String,
  ): Flow<DownloadEvent> =
    channelFlow {
      val safeJobId = sanitizeJobId(processId)
      val jobDir = resolveJobDir(safeJobId)
      val jobCookiesFile = File(appContext.cacheDir, "ytdl_cookies/$safeJobId.txt")
      val control = ActiveJobControl()
      activeJobs[processId] = control

      var keepJobDirOnPause = false
      var keepJobDirOnRetry = false
      try {
        val effectiveOptions =
          if (SpotifyLinkParser.isSpotifyUrl(options.url)) {
            trySend(
              DownloadEvent.Progress(
                DownloadProgress(-1f, -1L, "Resolving Spotify track metadata..."),
              ),
            )
            resolveSpotifyDownloadOptions(options)
          } else {
            options
          }

        val fetchedLyrics =
          if (effectiveOptions.quality.isAudioOnly && effectiveOptions.embedLyrics) {
            fetchLyricsBestEffort(effectiveOptions)
          } else {
            null
          }

        val isBookDownload =
          BookJsonParser.isBookOrMangaTarget(effectiveOptions.url, effectiveOptions.documentExtension)
        val isDirectAudioDownload =
          !isBookDownload &&
            effectiveOptions.isDirectAudioFile &&
            effectiveOptions.timeRange == null
        val isDirectGifDownload =
          !isBookDownload &&
            !isDirectAudioDownload &&
            (effectiveOptions.isDirectGifFile || MediaSniffer.isDirectGifUrl(effectiveOptions.url)) &&
            effectiveOptions.timeRange == null
        val baseDirectOptions =
          if (isDirectGifDownload && !effectiveOptions.isDirectGifFile) {
            effectiveOptions.copy(isDirectGifFile = true)
          } else {
            effectiveOptions
          }
        val enrichedDirectOptions =
          if ((isBookDownload || isDirectAudioDownload || isDirectGifDownload) &&
            baseDirectOptions.headers?.cookiesByUrl.isNullOrEmpty() &&
            settingsStore?.isUseBrowserCookiesEnabled() != false
          ) {
            val autoCookies = runCatching { browserCookieProvider(baseDirectOptions.url) }.getOrDefault(emptyMap())
            if (autoCookies.isNotEmpty()) {
              val mergedHeaders =
                (baseDirectOptions.headers ?: DownloadHttpHeaders()).copy(cookiesByUrl = autoCookies)
              baseDirectOptions.copy(headers = mergedHeaders)
            } else {
              baseDirectOptions
            }
          } else {
            baseDirectOptions
          }
        val mergedCookiesFile =
          prepareCookiesFileForTarget(
            targetUrl = effectiveOptions.url,
            headers = effectiveOptions.headers,
            jobCookiesFile = jobCookiesFile,
          )
        val rawOutputFile =
          if (isBookDownload || isDirectAudioDownload || isDirectGifDownload) {
            try {
              if (isBookDownload) {
                BookDocumentDownloader.download(
                  options = enrichedDirectOptions,
                  outputDir = jobDir,
                  isPaused = { control.pausedFlag.get() },
                  isCancelled = { control.cancelledFlag.get() },
                  activeConnectionRef = control.directConnRef,
                  onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
                )
              } else {
                DirectMediaDownloader.download(
                  options = enrichedDirectOptions,
                  outputDir = jobDir,
                  isPaused = { control.pausedFlag.get() },
                  isCancelled = { control.cancelledFlag.get() },
                  activeConnectionRef = control.directConnRef,
                  onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
                )
              }
            } catch (paused: DownloadPausedException) {
              keepJobDirOnPause = true
              throw paused
            } catch (canceled: CancellationException) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              throw canceled
            } catch (e: Exception) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              if (control.cancelledFlag.get() || e is InterruptedException) {
                throw CancellationException("Download cancelled", e)
              }
              if (isTransientDownloadError(e)) {
                keepJobDirOnRetry = true
              }
              throw e
            }
          } else {
            try {
              executeSmartDownload(
                options = effectiveOptions,
                jobDir = jobDir,
                mergedCookiesFile = mergedCookiesFile,
                fetchedLyrics = fetchedLyrics,
                processId = processId,
                control = control,
                onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
              )
            } catch (paused: DownloadPausedException) {
              keepJobDirOnPause = true
              throw paused
            } catch (canceled: YoutubeDL.CanceledException) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              throw CancellationException("Download cancelled", canceled)
            } catch (canceled: CancellationException) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              throw canceled
            } catch (e: Exception) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              if (control.cancelledFlag.get() || e is InterruptedException) {
                throw CancellationException("Download cancelled", e)
              }
              if (!shouldAttemptDirectFallback(effectiveOptions)) {
                if (isTransientDownloadError(e)) {
                  keepJobDirOnRetry = true
                }
                throw e
              }
              trySend(
                DownloadEvent.Progress(
                  DownloadProgress(-1f, -1L, "Trying direct stream download..."),
                ),
              )
              try {
                DirectMediaDownloader.download(
                  options = effectiveOptions,
                  outputDir = jobDir,
                  isPaused = { control.pausedFlag.get() },
                  isCancelled = { control.cancelledFlag.get() },
                  activeConnectionRef = control.directConnRef,
                  onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
                )
              } catch (paused: DownloadPausedException) {
                keepJobDirOnPause = true
                throw paused
              } catch (directError: Exception) {
                if (isTransientDownloadError(directError)) {
                  keepJobDirOnRetry = true
                }
                throw directError
              }
            }
          }

        val outputFile =
          if (effectiveOptions.quality.isGif &&
            !isBookDownload &&
            !isDirectAudioDownload &&
            !isDirectGifDownload &&
            !rawOutputFile.extension.equals("gif", ignoreCase = true)
          ) {
            try {
              convertVideoToGifWithFfmpeg(
                inputFile = rawOutputFile,
                outputDir = jobDir,
                control = control,
                onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
              )
            } catch (paused: DownloadPausedException) {
              keepJobDirOnPause = true
              throw paused
            }
          } else {
            rawOutputFile
          }

        val item =
          saveToPublicStorage(
            source = outputFile,
            quality = effectiveOptions.quality,
            syncedLrc = fetchedLyrics?.syncedLrc,
          )
        send(DownloadEvent.Completed(item))
      } finally {
        activeJobs.remove(processId)
        runCatching { jobCookiesFile.delete() }
        if ((!keepJobDirOnPause && !keepJobDirOnRetry) || control.cancelledFlag.get()) {
          jobDir.deleteRecursively()
        }
      }
    }.flowOn(Dispatchers.IO)

  override fun pause(processId: String) {
    val control = activeJobs[processId] ?: return
    control.pausedFlag.set(true)
    runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    control.auxProcessIdRef.get()?.let { runCatching { YoutubeDL.getInstance().destroyProcessById(it) } }
    runCatching { control.auxFfmpegProcessRef.get()?.destroyForcibly() }
    runCatching { control.directConnRef.get()?.disconnect() }
  }

  override fun cancel(processId: String) {
    val control = activeJobs[processId]
    if (control != null) {
      control.cancelledFlag.set(true)
      control.pausedFlag.set(false)
      runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
      control.auxProcessIdRef.get()?.let { runCatching { YoutubeDL.getInstance().destroyProcessById(it) } }
      runCatching { control.auxFfmpegProcessRef.get()?.destroyForcibly() }
      runCatching { control.directConnRef.get()?.disconnect() }
    } else {
      val safeJobId = sanitizeJobId(processId)
      File(appContext.filesDir, "ytdl_jobs/$safeJobId").deleteRecursively()
      File(appContext.cacheDir, "ytdl_jobs/$safeJobId").deleteRecursively()
      runCatching { File(appContext.cacheDir, "ytdl_cookies/$safeJobId.txt").delete() }
    }
  }

  override suspend fun updateEngine(channel: EngineUpdateChannel): EngineUpdateStatus =
    withContext(Dispatchers.IO) {
      val ytdlpChannel =
        when (channel) {
          EngineUpdateChannel.STABLE -> YoutubeDL.UpdateChannel._STABLE
          EngineUpdateChannel.NIGHTLY -> YoutubeDL.UpdateChannel._NIGHTLY
        }
      val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, ytdlpChannel)
      if (status == YoutubeDL.UpdateStatus.DONE) {
        EngineUpdateStatus.DONE
      } else {
        EngineUpdateStatus.ALREADY_UP_TO_DATE
      }
    }

  override fun getEngineVersion(): String? =
    runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()

  override suspend fun clearEngineCache(): Boolean =
    withContext(Dispatchers.IO) {
      val executed =
        runCatching {
          val request = YoutubeDLRequest(emptyList()).apply { addOption("--rm-cache-dir") }
          YoutubeDL.getInstance().execute(request)
          true
        }.getOrDefault(false)
      val persistentJobsDir = File(appContext.filesDir, "ytdl_jobs")
      if (persistentJobsDir.exists()) {
        persistentJobsDir.deleteRecursively()
      }
      val cacheDir = File(appContext.cacheDir, "ytdl_jobs")
      if (cacheDir.exists()) {
        cacheDir.deleteRecursively()
      }
      val cookiesCacheDir = File(appContext.cacheDir, "ytdl_cookies")
      if (cookiesCacheDir.exists()) {
        cookiesCacheDir.deleteRecursively()
      }
      if (ytdlCacheDir.exists()) {
        ytdlCacheDir.deleteRecursively()
      }
      executed
    }

  override suspend fun pruneOrphanedPartialJobs(retainedProcessIds: Set<String>) {
    withContext(Dispatchers.IO) {
      val retainedSafeIds = (retainedProcessIds + activeJobs.keys).map(::sanitizeJobId).toSet()
      listOf(
        File(appContext.filesDir, "ytdl_jobs"),
        File(appContext.cacheDir, "ytdl_jobs"),
      ).forEach { root ->
        if (!root.isDirectory) return@forEach
        root.listFiles()?.forEach { child ->
          if (child.name !in retainedSafeIds) {
            runCatching { child.deleteRecursively() }
          }
        }
      }
    }
  }

  private fun sanitizeJobId(processId: String): String =
    processId.replace(Regex("[^a-zA-Z0-9_-]"), "_")

  private fun resolveJobDir(safeJobId: String): File {
    val primary = File(appContext.filesDir, "ytdl_jobs/$safeJobId")
    if (!primary.exists()) {
      val legacy = File(appContext.cacheDir, "ytdl_jobs/$safeJobId")
      if (legacy.exists()) {
        primary.parentFile?.mkdirs()
        if (!legacy.renameTo(primary)) {
          runCatching {
            legacy.copyRecursively(primary, overwrite = true)
            legacy.deleteRecursively()
          }
        }
      }
    }
    return primary.apply { mkdirs() }
  }

  override suspend fun loadSavedItems(): List<DownloadedItem> =
    withContext(Dispatchers.IO) {
      val defaultDated =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val videos =
            queryMediaStoreCollection(
              collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
              defaultMime = "video/mp4",
              defaultFolder = "Movies/VideoDownloader",
            )
          val audios =
            queryMediaStoreCollection(
              collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
              defaultMime = "audio/mp4",
              defaultFolder = "Music/VideoDownloader",
            )
          val documents =
            queryMediaStoreCollection(
              collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
              defaultMime = "application/pdf",
              defaultFolder = "Download/VideoDownloader",
            )
          val images =
            queryMediaStoreCollection(
              collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
              defaultMime = "image/gif",
              defaultFolder = "Pictures/VideoDownloader",
            )
          videos + audios + documents + images
        } else {
          loadLegacyDirectoryItems()
        }
      val customTreeUri = settingsStore?.getDownloadFolderUri()
      val customDated =
        if (!customTreeUri.isNullOrBlank()) {
          loadSafTreeItems(customTreeUri, settingsStore.getDownloadFolderLabel())
        } else {
          emptyList()
        }
      (customDated + defaultDated)
        .sortedByDescending { it.first }
        .map { it.second }
        .distinctBy { it.contentUri }
    }

  override suspend fun deleteSavedItem(item: DownloadedItem): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        val uri = Uri.parse(item.contentUri)
        if (uri.scheme == "file") {
          uri.path?.let { File(it).delete() } ?: false
        } else if (DocumentsContract.isDocumentUri(appContext, uri)) {
          DocumentsContract.deleteDocument(appContext.contentResolver, uri)
        } else {
          appContext.contentResolver.delete(uri, null, null) > 0
        }
      }.getOrDefault(false)
    }

  override fun hasCookies(): Boolean = cookiesFile.isFile && cookiesFile.length() > 0L

  override suspend fun importCookies(sourceUri: String): Boolean =
    withContext(Dispatchers.IO) {
      val uri = Uri.parse(sourceUri)
      val tempFile = File(appContext.filesDir, "cookies.tmp")
      appContext.contentResolver.openInputStream(uri)?.use { input ->
        tempFile.outputStream().use { output -> input.copyTo(output) }
      } ?: return@withContext false

      if (tempFile.length() <= 0L) {
        tempFile.delete()
        return@withContext false
      }
      tempFile.copyTo(cookiesFile, overwrite = true)
      tempFile.delete()
      true
    }

  override fun clearCookies() {
    runCatching { cookiesFile.delete() }
  }

  override suspend fun fetchPlaylist(url: String): PlaylistInfo =
    withContext(Dispatchers.IO) {
      if (SpotifyLinkParser.isSpotifyUrl(url)) {
        val collection =
          MusicMetadataClient.resolveSpotifyCollection(url)
            ?: throw IllegalStateException(
              "Could not load public Spotify track or playlist info. Try searching by title in the Music tab.",
            )
        return@withContext PlaylistInfo(
          title = collection.collectionTitle ?: "Spotify",
          sourceUrl = url,
          entries =
            collection.tracks.map { track ->
              PlaylistEntry(
                id = track.id,
                title =
                  listOfNotNull(track.artist, track.title).joinToString(" - ").ifEmpty { track.title },
                url = track.downloadUrl,
                durationSeconds = track.durationSeconds,
                uploader = track.artist,
              )
            },
        )
      }

      val processId = "playlist_${UUID.randomUUID()}"
      val tempCookies = File(appContext.cacheDir, "ytdl_cookies/$processId.txt")
      activePlaylistProcessId = processId
      try {
        val effectiveCookies = prepareCookiesFileForTarget(url, headers = null, tempCookies)
        val request =
          YoutubeDLRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-update")
            addOption("--no-warnings")
            addOption("--ignore-errors")
            applyEngineEnvironmentOptions(this, url)
            if (effectiveCookies != null && effectiveCookies.isFile) {
              addOption("--cookies", effectiveCookies.absolutePath)
            }
          }
        val response = YoutubeDL.getInstance().execute(request, processId)
        PlaylistJsonParser.parse(url, response.out)
      } catch (canceled: YoutubeDL.CanceledException) {
        throw CancellationException("Playlist fetch cancelled", canceled)
      } finally {
        runCatching { tempCookies.delete() }
        if (activePlaylistProcessId == processId) {
          activePlaylistProcessId = null
        }
      }
    }

  override fun cancelPlaylistFetch() {
    val pid = activePlaylistProcessId ?: return
    activePlaylistProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun fetchVideoPreview(url: String): VideoPreviewInfo? =
    withContext(Dispatchers.IO) {
      if (SpotifyLinkParser.isSpotifyUrl(url)) {
        val collection = MusicMetadataClient.resolveSpotifyCollection(url) ?: return@withContext null
        val track = collection.tracks.firstOrNull() ?: return@withContext null
        val displayTitle = listOfNotNull(track.artist, track.title).joinToString(" - ").ifEmpty { track.title }
        return@withContext VideoPreviewInfo(
          sourceUrl = url,
          title = displayTitle,
          uploader = track.artist ?: track.album,
          durationSeconds = track.durationSeconds,
          thumbnailUrl = track.thumbnailUrl,
          estimatedSizesByQuality = emptyMap(),
        )
      }

      val processId = "preview_${UUID.randomUUID()}"
      val tempCookies = File(appContext.cacheDir, "ytdl_cookies/$processId.txt")
      activePreviewProcessId = processId
      try {
        val effectiveCookies = prepareCookiesFileForTarget(url, headers = null, tempCookies)
        val request =
          YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--dump-single-json")
            addOption("--no-update")
            addOption("--no-warnings")
            applyEngineEnvironmentOptions(this, url)
            if (effectiveCookies != null && effectiveCookies.isFile) {
              addOption("--cookies", effectiveCookies.absolutePath)
            }
          }
        val response = YoutubeDL.getInstance().execute(request, processId)
        VideoPreviewJsonParser.parse(url, response.out)
      } catch (canceled: YoutubeDL.CanceledException) {
        throw CancellationException("Preview fetch cancelled", canceled)
      } finally {
        runCatching { tempCookies.delete() }
        if (activePreviewProcessId == processId) {
          activePreviewProcessId = null
        }
      }
    }

  override fun cancelPreviewFetch() {
    val pid = activePreviewProcessId ?: return
    activePreviewProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun searchMusic(
    queryOrUrl: String,
    source: MusicSource,
  ): MusicCollectionResult =
    withContext(Dispatchers.IO) {
      val trimmed = queryOrUrl.trim()
      if (trimmed.isEmpty()) return@withContext MusicCollectionResult()

      if (SpotifyLinkParser.isSpotifyUrl(trimmed)) {
        return@withContext MusicMetadataClient.resolveSpotifyCollection(trimmed)
          ?: throw IllegalStateException(
            "Could not load public Spotify track or playlist info. Note: private playlists cannot be read without sign-in.",
          )
      }

      val processId = "music_search_${UUID.randomUUID()}"
      activeMusicSearchProcessId = processId
      try {
        val tracks =
          when (source) {
            MusicSource.SOUNDCLOUD -> executeSearchQuery("scsearch12:$trimmed", processId)
            MusicSource.YOUTUBE -> executeSearchQuery("ytsearch10:$trimmed", processId)
            MusicSource.AUTO -> {
              val scTracks =
                runCatching { executeSearchQuery("scsearch12:$trimmed", processId) }
                  .onFailure { err ->
                    if (err is CancellationException || err is YoutubeDL.CanceledException) throw err
                  }
                  .getOrDefault(emptyList())
              scTracks.ifEmpty { executeSearchQuery("ytsearch10:$trimmed", processId) }
            }
          }
        MusicCollectionResult(
          collectionTitle = null,
          tracks = tracks,
          isSpotifyCollection = false,
        )
      } catch (canceled: YoutubeDL.CanceledException) {
        throw CancellationException("Music search cancelled", canceled)
      } finally {
        if (activeMusicSearchProcessId == processId) {
          activeMusicSearchProcessId = null
        }
      }
    }

  private fun executeSearchQuery(searchSpec: String, processId: String): List<MusicSearchResult> =
    MusicSearchJsonParser.parseSearchResults(executeRawSearchJson(searchSpec, processId))

  private fun executeRawSearchJson(searchSpec: String, processId: String): String {
    val tempCookies = File(appContext.cacheDir, "ytdl_cookies/$processId.txt")
    return try {
      val effectiveCookies = prepareCookiesFileForTarget(searchSpec, headers = null, tempCookies)
      val request =
        YoutubeDLRequest(searchSpec).apply {
          addOption("--flat-playlist")
          addOption("--dump-single-json")
          addOption("--no-update")
          addOption("--no-warnings")
          addOption("--ignore-errors")
          applyEngineEnvironmentOptions(this, searchSpec)
          if (effectiveCookies != null && effectiveCookies.isFile) {
            addOption("--cookies", effectiveCookies.absolutePath)
          }
        }
      YoutubeDL.getInstance().execute(request, processId).out
    } finally {
      runCatching { tempCookies.delete() }
    }
  }

  override fun cancelMusicSearch() {
    val pid = activeMusicSearchProcessId ?: return
    activeMusicSearchProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun searchCinema(
    query: String,
    category: CinemaCategory,
    source: CinemaSource,
    fullLengthOnly: Boolean,
  ): CinemaSearchCollection =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext CinemaSearchCollection()

      val rawResults =
        when (source) {
          CinemaSource.RUTUBE -> CinemaMetadataClient.searchRutube(trimmed)
          CinemaSource.ARCHIVE -> CinemaMetadataClient.searchArchiveOrg(trimmed)
          CinemaSource.YOUTUBE -> searchCinemaOnYouTube(trimmed, category)
          CinemaSource.AUTO -> {
            val rutubeItems = CinemaMetadataClient.searchRutube(trimmed)
            val filteredRutube =
              CinemaJsonParser.filterAndRankResults(rutubeItems, category, fullLengthOnly)
            if (filteredRutube.size >= 3) {
              rutubeItems
            } else {
              val archiveItems = CinemaMetadataClient.searchArchiveOrg(trimmed)
              val combined = rutubeItems + archiveItems
              val filteredCombined =
                CinemaJsonParser.filterAndRankResults(combined, category, fullLengthOnly)
              if (filteredCombined.isNotEmpty()) {
                combined
              } else {
                searchCinemaOnYouTube(trimmed, category)
              }
            }
          }
        }

      CinemaSearchCollection(
        results = CinemaJsonParser.filterAndRankResults(rawResults, category, fullLengthOnly),
      )
    }

  private fun searchCinemaOnYouTube(
    query: String,
    category: CinemaCategory,
    limit: Int = 10,
  ): List<CinemaSearchResult> {
    val lower = query.lowercase()
    val enriched =
      when (category) {
        CinemaCategory.ANIME ->
          if (lower.contains("anime") || lower.contains("аниме")) query else "$query anime"
        CinemaCategory.MOVIES ->
          if (lower.contains("movie") || lower.contains("film") || lower.contains("фильм")) query else "$query movie"
        CinemaCategory.ALL -> query
      }
    val processId = "cinema_search_${UUID.randomUUID()}"
    activeCinemaSearchProcessId = processId
    return try {
      val jsonOut = executeRawSearchJson("ytsearch$limit:$enriched", processId)
      CinemaJsonParser.parseYouTubeJson(jsonOut)
    } catch (canceled: YoutubeDL.CanceledException) {
      throw CancellationException("Cinema search cancelled", canceled)
    } finally {
      if (activeCinemaSearchProcessId == processId) {
        activeCinemaSearchProcessId = null
      }
    }
  }

  override fun cancelCinemaSearch() {
    val pid = activeCinemaSearchProcessId ?: return
    activeCinemaSearchProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun fetchCinemaSeriesEpisodes(seed: CinemaSearchResult): List<CinemaSearchResult> =
    withContext(Dispatchers.IO) {
      val baseTitle = CinemaSeriesHelper.extractSeriesBaseTitle(seed.title).ifBlank { seed.title }
      val candidates =
        when (seed.sourceLabel) {
          "Rutube" ->
            coroutineScope {
              val authorDeferred =
                seed.authorId?.takeIf { it.isNotBlank() }?.let { aid ->
                  async { CinemaMetadataClient.searchRutubePerson(aid, perPage = 50) }
                }
              val searchDeferred =
                async { CinemaMetadataClient.searchRutube(baseTitle, perPage = 35) }
              authorDeferred?.await().orEmpty() + searchDeferred.await()
            }
          "Archive.org" ->
            CinemaMetadataClient.searchArchiveOrg(
              listOfNotNull(baseTitle, seed.author?.takeIf { it.isNotBlank() }).joinToString(" "),
            )
          "YouTube" -> {
            val processId = "cinema_series_${UUID.randomUUID()}"
            activeCinemaSeriesProcessId = processId
            try {
              val searchQuery =
                listOfNotNull(baseTitle, seed.author?.takeIf { it.isNotBlank() }).joinToString(" ")
              val jsonOut = executeRawSearchJson("ytsearch25:$searchQuery", processId)
              CinemaJsonParser.parseYouTubeJson(jsonOut)
            } catch (canceled: YoutubeDL.CanceledException) {
              throw CancellationException("Series search cancelled", canceled)
            } finally {
              if (activeCinemaSeriesProcessId == processId) {
                activeCinemaSeriesProcessId = null
              }
            }
          }
          else -> CinemaMetadataClient.searchRutube(baseTitle, perPage = 30)
        }

      CinemaSeriesHelper.rankAndFilterSeriesEpisodes(
        seed = seed,
        candidates = candidates,
        sameAuthorOnly = false,
      )
    }

  override fun cancelCinemaSeriesFetch() {
    val pid = activeCinemaSeriesProcessId ?: return
    activeCinemaSeriesProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun searchBooksAndManga(
    query: String,
    category: BookCategory,
    source: BookSource,
  ): BookSearchCollection =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext BookSearchCollection()

      val combined =
        when (source) {
          BookSource.MANGADEX -> BookMetadataClient.searchMangaDex(trimmed)
          BookSource.LIBRIVOX -> BookMetadataClient.searchLibriVox(trimmed)
          BookSource.ARCHIVE ->
            when (category) {
              BookCategory.AUDIOBOOKS -> BookMetadataClient.searchArchiveOrgAudiobooks(trimmed)
              BookCategory.BOOKS, BookCategory.MANGA -> BookMetadataClient.searchArchiveOrgBooks(trimmed)
              BookCategory.ALL ->
                coroutineScope {
                  val booksDef = async { BookMetadataClient.searchArchiveOrgBooks(trimmed) }
                  val audioDef = async { BookMetadataClient.searchArchiveOrgAudiobooks(trimmed) }
                  booksDef.await() + audioDef.await()
                }
            }
          BookSource.OPEN_LIBRARY -> BookMetadataClient.searchOpenLibrary(trimmed)
          BookSource.AUTO ->
            coroutineScope {
              when (category) {
                BookCategory.MANGA -> {
                  val mangaDexDeferred = async { BookMetadataClient.searchMangaDex(trimmed) }
                  val archiveComicsDeferred =
                    async { BookMetadataClient.searchArchiveOrgBooks("$trimmed comic") }
                  mangaDexDeferred.await() + archiveComicsDeferred.await()
                }
                BookCategory.BOOKS -> {
                  val archiveDeferred = async { BookMetadataClient.searchArchiveOrgBooks(trimmed) }
                  val openLibDeferred = async { BookMetadataClient.searchOpenLibrary(trimmed) }
                  val base = archiveDeferred.await() + openLibDeferred.await()
                  if (base.size >= 3) base else base + BookMetadataClient.searchGutendex(trimmed)
                }
                BookCategory.AUDIOBOOKS -> {
                  val libriDeferred = async { BookMetadataClient.searchLibriVox(trimmed) }
                  val iaAudioDeferred = async { BookMetadataClient.searchArchiveOrgAudiobooks(trimmed) }
                  libriDeferred.await() + iaAudioDeferred.await()
                }
                BookCategory.ALL -> {
                  val mangaDeferred = async { BookMetadataClient.searchMangaDex(trimmed) }
                  val archiveDeferred = async { BookMetadataClient.searchArchiveOrgBooks(trimmed) }
                  val openLibDeferred = async { BookMetadataClient.searchOpenLibrary(trimmed) }
                  val libriDeferred = async { BookMetadataClient.searchLibriVox(trimmed) }
                  mangaDeferred.await() + archiveDeferred.await() + openLibDeferred.await() + libriDeferred.await()
                }
              }
            }
        }

      val filtered =
        when (category) {
          BookCategory.MANGA -> combined.filter { it.isManga || it.sourceLabel == "MangaDex" }
          BookCategory.BOOKS -> combined.filter { !it.isManga && !it.isAudiobook && it.sourceLabel != "MangaDex" }
          BookCategory.AUDIOBOOKS -> combined.filter { it.isAudiobook }
          BookCategory.ALL -> combined
        }.distinctBy { it.targetUrl }

      BookSearchCollection(results = filtered)
    }

  override suspend fun fetchMangaChapters(mangaId: String): List<MangaChapter> =
    withContext(Dispatchers.IO) {
      BookMetadataClient.fetchMangaDexChapters(mangaId)
    }

  override suspend fun fetchAudiobookChapters(book: BookSearchResult): List<AudiobookChapter> =
    withContext(Dispatchers.IO) {
      val lvId = BookJsonParser.extractLibriVoxId(book.targetUrl)
      if (lvId != null) {
        return@withContext BookMetadataClient.fetchLibriVoxChapters(lvId)
      }
      val iaId = BookJsonParser.extractArchiveAudiobookId(book.targetUrl)
      if (iaId != null) {
        return@withContext BookMetadataClient.fetchArchiveOrgAudioChapters(iaId)
      }
      emptyList()
    }

  private fun prepareCookiesFileForTarget(
    targetUrl: String,
    headers: DownloadHttpHeaders?,
    jobCookiesFile: File,
  ): File? {
    val existingCookies = if (hasCookies()) runCatching { cookiesFile.readText() }.getOrNull() else null
    val explicitCookies = headers?.cookiesByUrl.orEmpty()
    val useBrowserCookies = settingsStore?.isUseBrowserCookiesEnabled() != false
    val autoBrowserCookies =
      if (useBrowserCookies) {
        runCatching { browserCookieProvider(targetUrl) }.getOrDefault(emptyMap())
      } else {
        emptyMap()
      }
    val mergedWebCookies =
      linkedMapOf<String, String>().apply {
        putAll(autoBrowserCookies)
        putAll(explicitCookies)
      }
    if (mergedWebCookies.isEmpty()) {
      return if (hasCookies()) cookiesFile else null
    }
    val mergedText =
      NetscapeCookieFormatter.buildMergedCookiesTxt(
        cookiesByUrl = mergedWebCookies,
        existingCookiesTxt = existingCookies,
      ) ?: return if (hasCookies()) cookiesFile else null

    jobCookiesFile.parentFile?.mkdirs()
    jobCookiesFile.writeText(mergedText)
    return jobCookiesFile
  }

  private fun shouldAttemptDirectFallback(options: DownloadRequestOptions): Boolean {
    if (options.quality.isAudioOnly || options.timeRange != null) return false
    if (options.removeSponsors && isYouTubeUrl(options.url)) return false
    if (options.allowDirectFallback) return true
    val lowerPath = options.url.substringBefore('?').substringBefore('#').lowercase()
    return lowerPath.endsWith(".mp4") ||
      lowerPath.endsWith(".m4v") ||
      lowerPath.endsWith(".webm") ||
      lowerPath.endsWith(".mov") ||
      lowerPath.endsWith(".mkv") ||
      lowerPath.endsWith(".gif")
  }

  private fun executeSmartDownload(
    options: DownloadRequestOptions,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val musicSearchQuery = SpotifyLinkParser.extractMusicSearchQuery(options.url)
    if (musicSearchQuery != null) {
      return executeMultiSourceMusicQuery(
        options = options,
        query = musicSearchQuery,
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        control = control,
        onProgress = onProgress,
      )
    }

    return try {
      executeAttempt(
        options = options,
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        onProgress = onProgress,
      )
    } catch (e: Exception) {
      if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
        throw e
      }
      when {
        isYouTubeTarget(options.url) && isYouTube403OrChallengeError(e) ->
          recoverYouTubeFailure(
            options = options,
            initialError = e,
            jobDir = jobDir,
            mergedCookiesFile = mergedCookiesFile,
            fetchedLyrics = fetchedLyrics,
            processId = processId,
            control = control,
            onProgress = onProgress,
          )
        options.quality.isAudioOnly &&
          isSoundCloudUrl(options.url) &&
          isSoundCloudDrmOrAccessError(e) ->
          recoverSoundCloudFailure(
            options = options,
            initialError = e,
            jobDir = jobDir,
            mergedCookiesFile = mergedCookiesFile,
            fetchedLyrics = fetchedLyrics,
            processId = processId,
            control = control,
            onProgress = onProgress,
          )
        else -> throw e
      }
    }
  }

  private fun executeMultiSourceMusicQuery(
    options: DownloadRequestOptions,
    query: String,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    var lastError: Exception? = null
    if (options.preferredMusicSource != MusicSource.YOUTUBE) {
      onProgress(DownloadProgress(-1f, -1L, "Searching SoundCloud for \"$query\"..."))
      val scCandidates =
        try {
          resolveSoundCloudCandidates(
            query = query,
            targetDurationSeconds = options.musicMetadata?.durationSeconds,
            excludedUrls = emptySet(),
            processId = processId,
            control = control,
          ).take(3)
        } catch (e: Exception) {
          if (control.pausedFlag.get() || control.cancelledFlag.get() || e is YoutubeDL.CanceledException || e is CancellationException) {
            throw e
          }
          lastError = e
          emptyList()
        }

      for (candidate in scCandidates) {
        checkNotPausedOrCancelled(control)
        clearJobDirFiles(jobDir)
        onProgress(DownloadProgress(-1f, -1L, "Downloading from SoundCloud..."))
        try {
          return executeAttempt(
            options = options.copy(url = candidate.downloadUrl),
            jobDir = jobDir,
            mergedCookiesFile = mergedCookiesFile,
            fetchedLyrics = fetchedLyrics,
            processId = processId,
            onProgress = onProgress,
          )
        } catch (e: Exception) {
          if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
            throw e
          }
          lastError = e
        }
      }

      if (options.preferredMusicSource == MusicSource.SOUNDCLOUD) {
        throw (lastError ?: IllegalStateException("No downloadable track found on SoundCloud for \"$query\"."))
      }
    }

    checkNotPausedOrCancelled(control)
    clearJobDirFiles(jobDir)
    val ytSpec =
      SpotifyLinkParser.buildYouTubeAudioSearchSpec(
        title = options.musicMetadata?.title ?: query,
        artist = options.musicMetadata?.artist,
      )
    val ytOptions = options.copy(url = ytSpec)
    onProgress(DownloadProgress(-1f, -1L, "Trying YouTube audio search..."))
    return executeYouTubeWithClientFallback(
      options = ytOptions,
      jobDir = jobDir,
      mergedCookiesFile = mergedCookiesFile,
      fetchedLyrics = fetchedLyrics,
      processId = processId,
      control = control,
      onProgress = onProgress,
      alreadyTriedPlayerClient = false,
      priorError = lastError,
    )
  }

  private fun recoverYouTubeFailure(
    options: DownloadRequestOptions,
    initialError: Exception,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val retryError =
      try {
        return executeYouTubeWithClientFallback(
          options = options,
          jobDir = jobDir,
          mergedCookiesFile = mergedCookiesFile,
          fetchedLyrics = fetchedLyrics,
          processId = processId,
          control = control,
          onProgress = onProgress,
          alreadyTriedPlayerClient = true,
          priorError = initialError,
        )
      } catch (e: Exception) {
        if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
          throw e
        }
        e
      }

    if (options.quality.isAudioOnly && options.preferredMusicSource == MusicSource.AUTO) {
      val fallbackQuery = trackQueryFromOptions(options)
      if (!fallbackQuery.isNullOrBlank()) {
        onProgress(DownloadProgress(-1f, -1L, "YouTube blocked (403) — trying SoundCloud..."))
        val candidates =
          try {
            resolveSoundCloudCandidates(
              query = fallbackQuery,
              targetDurationSeconds = options.musicMetadata?.durationSeconds,
              excludedUrls = emptySet(),
              processId = processId,
              control = control,
            ).take(3)
          } catch (e: Exception) {
            if (control.pausedFlag.get() || control.cancelledFlag.get() || e is YoutubeDL.CanceledException || e is CancellationException) {
              throw e
            }
            emptyList()
          }
        for (candidate in candidates) {
          checkNotPausedOrCancelled(control)
          clearJobDirFiles(jobDir)
          try {
            return executeAttempt(
              options = options.copy(url = candidate.downloadUrl),
              jobDir = jobDir,
              mergedCookiesFile = mergedCookiesFile,
              fetchedLyrics = fetchedLyrics,
              processId = processId,
              onProgress = onProgress,
            )
          } catch (e: Exception) {
            if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
              throw e
            }
          }
        }
      }
    }
    throw retryError
  }

  private fun recoverSoundCloudFailure(
    options: DownloadRequestOptions,
    initialError: Exception,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val fallbackQuery = trackQueryFromOptions(options) ?: throw initialError
    onProgress(DownloadProgress(-1f, -1L, "SoundCloud track protected — finding another upload..."))
    val alternatives =
      try {
        resolveSoundCloudCandidates(
          query = fallbackQuery,
          targetDurationSeconds = options.musicMetadata?.durationSeconds,
          excludedUrls = setOf(options.url),
          processId = processId,
          control = control,
        ).take(2)
      } catch (e: Exception) {
        if (control.pausedFlag.get() || control.cancelledFlag.get() || e is YoutubeDL.CanceledException || e is CancellationException) {
          throw e
        }
        emptyList()
      }

    var lastError: Exception = initialError
    for (candidate in alternatives) {
      checkNotPausedOrCancelled(control)
      clearJobDirFiles(jobDir)
      try {
        return executeAttempt(
          options = options.copy(url = candidate.downloadUrl),
          jobDir = jobDir,
          mergedCookiesFile = mergedCookiesFile,
          fetchedLyrics = fetchedLyrics,
          processId = processId,
          onProgress = onProgress,
        )
      } catch (e: Exception) {
        if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
          throw e
        }
        lastError = e
      }
    }

    if (options.preferredMusicSource == MusicSource.AUTO) {
      checkNotPausedOrCancelled(control)
      clearJobDirFiles(jobDir)
      onProgress(DownloadProgress(-1f, -1L, "Trying YouTube fallback..."))
      val ytSpec =
        SpotifyLinkParser.buildYouTubeAudioSearchSpec(
          title = options.musicMetadata?.title ?: fallbackQuery,
          artist = options.musicMetadata?.artist,
        )
      return executeYouTubeWithClientFallback(
        options = options.copy(url = ytSpec),
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        control = control,
        onProgress = onProgress,
        alreadyTriedPlayerClient = false,
        priorError = lastError,
      )
    }
    throw lastError
  }

  private fun executeYouTubeWithClientFallback(
    options: DownloadRequestOptions,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
    alreadyTriedPlayerClient: Boolean,
    priorError: Exception?,
  ): File {
    if (!alreadyTriedPlayerClient) {
      try {
        return executeAttempt(
          options = options,
          jobDir = jobDir,
          mergedCookiesFile = mergedCookiesFile,
          fetchedLyrics = fetchedLyrics,
          processId = processId,
          onProgress = onProgress,
        )
      } catch (e: Exception) {
        if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
          throw e
        }
        if (!isYouTube403OrChallengeError(e)) {
          throw e
        }
      }
    }

    checkNotPausedOrCancelled(control)
    clearJobDirFiles(jobDir)
    onProgress(DownloadProgress(-1f, -1L, "YouTube returned 403 — retrying alternative client..."))
    return try {
      executeAttempt(
        options = options,
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        youtubeExtractorArgs = YOUTUBE_FALLBACK_EXTRACTOR_ARGS,
        onProgress = onProgress,
      )
    } catch (e: Exception) {
      if (control.pausedFlag.get() || control.cancelledFlag.get() || e is InterruptedException || e is CancellationException || e is YoutubeDL.CanceledException) {
        throw e
      }
      throw (e.takeIf { !it.message.isNullOrBlank() } ?: priorError ?: e)
    }
  }

  private fun executeAttempt(
    options: DownloadRequestOptions,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    youtubeExtractorArgs: String? = null,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val request = buildRequest(options, jobDir, mergedCookiesFile, fetchedLyrics, youtubeExtractorArgs)
    var lastEmittedTime = 0L
    val response =
      YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
        val now = System.currentTimeMillis()
        if (now - lastEmittedTime >= 200L) {
          lastEmittedTime = now
          onProgress(DownloadProgress(progress, etaInSeconds, line))
        }
      }
    return findOutputFile(jobDir, preferGif = options.quality.isGif)
      ?: throw IllegalStateException(
        response.err.ifBlank { "Downloaded file was not found" },
      )
  }

  private fun resolveSoundCloudCandidates(
    query: String,
    targetDurationSeconds: Int?,
    excludedUrls: Set<String>,
    processId: String,
    control: ActiveJobControl,
  ): List<MusicSearchResult> {
    val auxPid = "${processId}_sc_${UUID.randomUUID()}"
    control.auxProcessIdRef.set(auxPid)
    return try {
      val searchResults = executeSearchQuery("scsearch8:$query", auxPid)
      MusicTrackMatcher.rankCandidates(
        candidates = searchResults,
        query = query,
        targetDurationSeconds = targetDurationSeconds,
        excludedUrls = excludedUrls,
      )
    } finally {
      control.auxProcessIdRef.compareAndSet(auxPid, null)
    }
  }

  private fun trackQueryFromOptions(options: DownloadRequestOptions): String? {
    val meta = options.musicMetadata
    if (meta != null && meta.title.isNotBlank()) {
      return listOfNotNull(meta.artist?.takeIf { it.isNotBlank() }, meta.title)
        .joinToString(" - ")
        .trim()
    }
    return options.customTitle?.trim()?.takeIf { it.isNotEmpty() }
  }

  private fun clearJobDirFiles(jobDir: File) {
    jobDir.listFiles()?.forEach { child ->
      runCatching { child.deleteRecursively() }
    }
  }

  private fun checkNotPausedOrCancelled(control: ActiveJobControl) {
    if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
      throw DownloadPausedException()
    }
    if (control.cancelledFlag.get()) {
      throw CancellationException("Download cancelled")
    }
  }

  private fun applyEngineEnvironmentOptions(
    request: YoutubeDLRequest,
    targetUrl: String,
    extraYoutubeExtractorArgs: String? = null,
  ) {
    request.addOption("--cache-dir", ytdlCacheDir.absolutePath)
    if (isYouTubeTarget(targetUrl)) {
      request.addOption("--remote-components", "ejs:github")
      extraYoutubeExtractorArgs?.let { request.addOption("--extractor-args", it) }
    }
  }

  private fun isYouTube403OrChallengeError(error: Throwable): Boolean {
    val msg = error.message?.lowercase().orEmpty()
    return msg.contains("http error 403") ||
      msg.contains("403: forbidden") ||
      msg.contains("n challenge") ||
      msg.contains("signature extraction") ||
      msg.contains("requested format is not available")
  }

  private fun isSoundCloudDrmOrAccessError(error: Throwable): Boolean {
    val msg = error.message?.lowercase().orEmpty()
    return msg.contains("drm protected") ||
      msg.contains("drm-protected") ||
      msg.contains("http error 403") ||
      msg.contains("403: forbidden")
  }

  private fun buildRequest(
    options: DownloadRequestOptions,
    outputDir: File,
    effectiveCookiesFile: File?,
    lyrics: LyricsData? = null,
    youtubeExtractorArgs: String? = null,
  ): YoutubeDLRequest =
    YoutubeDLRequest(options.url).apply {
      addOption("--no-playlist")
      addOption("--no-update")
      addOption("--continue")
      addOption("--restrict-filenames")
      applyEngineEnvironmentOptions(this, options.url, youtubeExtractorArgs)

      val sectionSuffix = options.timeRange?.let { "_${it.toFileNameTag()}" }.orEmpty()
      val safeCustomTitle = MediaSniffer.sanitizeFileTitle(options.customTitle)?.replace(' ', '_')
      val outputTemplate =
        if (!safeCustomTitle.isNullOrBlank()) {
          "${safeCustomTitle}${sectionSuffix}_%(id).20s.%(ext)s"
        } else {
          "%(title).70s${sectionSuffix}_%(id)s.%(ext)s"
        }
      addOption("-o", File(outputDir, outputTemplate).absolutePath)

      options.timeRange?.let { range ->
        addOption("--download-sections", range.toYtDlpSectionSpec())
      }
      if (options.removeSponsors && isYouTubeUrl(options.url)) {
        addOption("--sponsorblock-remove", "sponsor")
      }

      if (effectiveCookiesFile != null && effectiveCookiesFile.isFile) {
        addOption("--cookies", effectiveCookiesFile.absolutePath)
      }

      options.headers?.userAgent?.takeIf { it.isNotBlank() }?.let { ua ->
        addOption("--user-agent", ua)
      }
      options.headers?.referer?.takeIf { it.isNotBlank() }?.let { referer ->
        addOption("--referer", referer)
      }
      options.headers?.origin?.takeIf { it.isNotBlank() }?.let { origin ->
        addOption("--add-header", "Origin:$origin")
      }

      if (options.quality.isAudioOnly) {
        addOption("-x")
        addOption("--audio-format", options.audioFormat.ytDlpValue)
        if (options.audioFormat != AudioFormat.FLAC) {
          addOption("--audio-quality", options.audioBitrate.ytDlpQualityArgFor(options.audioFormat))
        }
        val ppa =
          if (options.embedAudioMetadata || options.embedLyrics) {
            AudioTagBuilder.buildMetadataPostprocessorArg(
              metadata = if (options.embedAudioMetadata) options.musicMetadata else null,
              lyrics = if (options.embedLyrics) lyrics else null,
            )
          } else {
            null
          }
        if (options.embedAudioMetadata) {
          addOption("--convert-thumbnails", "jpg")
          addOption("--embed-thumbnail")
          addOption("--add-metadata")
        } else if (ppa != null) {
          addOption("--add-metadata")
        }
        ppa?.let { addOption("--ppa", it) }
      } else if (options.quality.isGif) {
        val heightLimit = options.quality.maxHeight ?: 480
        addOption(
          "-f",
          "bestvideo[height<=$heightLimit][ext=mp4]/best[height<=$heightLimit]/" +
            "bestvideo[height<=720]/best[height<=720]/best",
        )
        addOption("--recode-video", "gif")
        addOption(
          "--ppa",
          "VideoConvertor:-an -vf fps=15,scale='min($heightLimit,iw)':-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse -loop 0",
        )
      } else {
        val heightFilter = options.quality.maxHeight?.let { "[height<=$it]" } ?: ""
        addOption(
          "-f",
          "bestvideo$heightFilter[ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo$heightFilter+bestaudio/" +
            "best$heightFilter[ext=mp4]/best$heightFilter/best",
        )
        addOption("--merge-output-format", "mp4")
        if (options.includeSubtitles) {
          addOption("--write-subs")
          addOption("--write-auto-subs")
          addOption("--sub-langs", "ru.*,en.*,ru,en")
          addOption("--embed-subs")
        }
      }
    }

  private fun findOutputFile(dir: File, preferGif: Boolean = false): File? {
    val ignoredExts =
      setOf("part", "ytdl", "tmp", "txt", "jpg", "jpeg", "webp", "png", "vtt", "srt", "ass", "lrc", "log")
    val candidates =
      dir
        .listFiles()
        ?.filter { it.isFile && it.length() > 0L && it.extension.lowercase() !in ignoredExts }
        .orEmpty()
    if (preferGif) {
      candidates.firstOrNull { it.extension.equals("gif", ignoreCase = true) }?.let { return it }
    }
    return candidates.maxByOrNull { it.length() }
  }

  private fun convertVideoToGifWithFfmpeg(
    inputFile: File,
    outputDir: File,
    control: ActiveJobControl,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    checkNotPausedOrCancelled(control)
    val ffmpegBin = File(appContext.applicationInfo.nativeLibraryDir, "libffmpeg.so")
    if (!ffmpegBin.isFile) {
      throw IllegalStateException("FFmpeg binary is not initialized for GIF conversion")
    }
    val packagesDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
    val ldLibraryPath =
      packagesDir
        .listFiles()
        ?.mapNotNull { pkg -> File(pkg, "usr/lib").takeIf { it.isDirectory }?.absolutePath }
        ?.joinToString(":")
        .orEmpty()

    val baseName = inputFile.nameWithoutExtension.ifBlank { "animation_${System.currentTimeMillis()}" }
    val gifFile = File(outputDir, "$baseName.gif")
    val logFile = File(outputDir, "ffmpeg_gif.log")
    if (gifFile.exists()) gifFile.delete()

    onProgress(DownloadProgress(-1f, -1L, "Converting video to GIF..."))

    val pb =
      ProcessBuilder(
        ffmpegBin.absolutePath,
        "-y",
        "-i",
        inputFile.absolutePath,
        "-an",
        "-vf",
        "fps=15,scale='min(480,iw)':-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
        "-loop",
        "0",
        gifFile.absolutePath,
      ).apply {
        redirectErrorStream(true)
        redirectOutput(logFile)
        if (ldLibraryPath.isNotBlank()) {
          val existingLd = environment()["LD_LIBRARY_PATH"]
          environment()["LD_LIBRARY_PATH"] =
            if (existingLd.isNullOrBlank()) ldLibraryPath else "$ldLibraryPath:$existingLd"
        }
      }

    val process = pb.start()
    control.auxFfmpegProcessRef.set(process)
    try {
      while (!process.waitFor(150L, TimeUnit.MILLISECONDS)) {
        if (control.cancelledFlag.get() || control.pausedFlag.get()) {
          process.destroyForcibly()
          checkNotPausedOrCancelled(control)
        }
      }
      checkNotPausedOrCancelled(control)
      val exitCode = process.exitValue()
      if (exitCode != 0 || !gifFile.isFile || gifFile.length() <= 0L) {
        val logTail =
          runCatching { logFile.takeIf { it.isFile }?.readText()?.takeLast(300) }.getOrNull()
        throw IllegalStateException(
          "GIF conversion failed (exit $exitCode)${if (!logTail.isNullOrBlank()) ": $logTail" else ""}",
        )
      }
      runCatching { inputFile.delete() }
      return gifFile
    } finally {
      control.auxFfmpegProcessRef.compareAndSet(process, null)
      runCatching { process.destroyForcibly() }
      runCatching { logFile.delete() }
    }
  }

  private fun resolveSpotifyDownloadOptions(options: DownloadRequestOptions): DownloadRequestOptions {
    val collection =
      MusicMetadataClient.resolveSpotifyCollection(options.url)
        ?: throw IllegalStateException(
          "Could not load public Spotify track info. Try searching by song name in the Music tab.",
        )
    if (collection.tracks.size > 1) {
      throw IllegalStateException("This Spotify link is a playlist or album. Tap 'Load playlist' or open it in the Music tab.")
    }
    val track =
      collection.tracks.firstOrNull()
        ?: throw IllegalStateException("No track found at this Spotify link.")
    val cleanTitle = listOfNotNull(track.artist, track.title).joinToString(" - ").ifEmpty { track.title }
    return options.copy(
      url = track.downloadUrl,
      quality = VideoQuality.AUDIO,
      customTitle = cleanTitle,
      musicMetadata =
        MusicTrackMetadata(
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationSeconds = track.durationSeconds,
          thumbnailUrl = track.thumbnailUrl,
          spotifyUrl = options.url,
        ),
    )
  }

  private fun fetchLyricsBestEffort(options: DownloadRequestOptions): LyricsData? {
    val meta = options.musicMetadata
    val (artist, title) =
      if (meta != null) {
        meta.artist to meta.title
      } else {
        val fallback = options.customTitle?.trim().orEmpty()
        if (fallback.isEmpty()) return null
        MusicSearchJsonParser.splitArtistAndTitle(fallback, fallbackArtist = null)
      }
    return runCatching {
      MusicMetadataClient.fetchLyrics(
        title = title,
        artist = artist,
        album = meta?.album,
        durationSeconds = meta?.durationSeconds,
      )
    }.getOrNull()
  }

  private fun queryMediaStoreCollection(
    collection: Uri,
    defaultMime: String,
    defaultFolder: String,
  ): List<Pair<Long, DownloadedItem>> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
    val results = mutableListOf<Pair<Long, DownloadedItem>>()
    val projection =
      arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.MIME_TYPE,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.DATE_ADDED,
        MediaStore.MediaColumns.RELATIVE_PATH,
      )
    val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
    val selectionArgs = arrayOf("%VideoDownloader%")
    val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

    runCatching {
      appContext.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
        ?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
          val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
          val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
          val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
          val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
          val pathCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)

          while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val name = cursor.getString(nameCol) ?: continue
            val mime = cursor.getString(mimeCol) ?: defaultMime
            val size = cursor.getLong(sizeCol)
            val dateAdded = cursor.getLong(dateCol)
            val relPath = cursor.getString(pathCol)?.trimEnd('/') ?: defaultFolder
            val contentUri = ContentUris.withAppendedId(collection, id)
            results +=
              (dateAdded * 1000L) to
                DownloadedItem(
                  id = contentUri.toString(),
                  fileName = name,
                  contentUri = contentUri.toString(),
                  mimeType = mime,
                  sizeBytes = size,
                  savedLocation = relPath,
                )
          }
        }
    }
    return results
  }

  @Suppress("DEPRECATION")
  private fun loadLegacyDirectoryItems(): List<Pair<Long, DownloadedItem>> {
    val items = mutableListOf<Pair<Long, DownloadedItem>>()
    val dirs =
      listOf(
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoDownloader") to
          "Movies/VideoDownloader",
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "VideoDownloader") to
          "Music/VideoDownloader",
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "VideoDownloader") to
          "Download/VideoDownloader",
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "VideoDownloader") to
          "Pictures/VideoDownloader",
      )
    dirs.forEach { (dir, label) ->
      dir.listFiles()?.filter { it.isFile && it.length() > 0L }?.forEach { file ->
        items +=
          file.lastModified() to
            DownloadedItem(
              id = file.absolutePath,
              fileName = file.name,
              contentUri = Uri.fromFile(file).toString(),
              mimeType = guessMimeType(file.extension),
              sizeBytes = file.length(),
              savedLocation = label,
            )
      }
    }
    return items
  }

  private fun loadSafTreeItems(
    treeUriString: String,
    configuredLabel: String?,
  ): List<Pair<Long, DownloadedItem>> {
    val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return emptyList()
    val treeDocId =
      runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
    val label =
      configuredLabel ?: DownloadFolderHelper.resolveTreeDisplayLabel(appContext, treeUri)
    val projection =
      arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
      )
    val items = mutableListOf<Pair<Long, DownloadedItem>>()
    runCatching {
      appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
        if (idCol < 0 || nameCol < 0) return@use

        while (cursor.moveToNext()) {
          val docId = cursor.getString(idCol) ?: continue
          val name = cursor.getString(nameCol) ?: continue
          val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
          val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
          val modified = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
          if (!DownloadFolderHelper.isVisibleMediaDocument(name, mime, size)) continue
          val resolvedMime =
            mime?.takeIf { it.isNotBlank() } ?: guessMimeType(name.substringAfterLast('.', ""))
          val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
          items +=
            modified to
              DownloadedItem(
                id = docUri.toString(),
                fileName = name,
                contentUri = docUri.toString(),
                mimeType = resolvedMime,
                sizeBytes = size,
                savedLocation = label,
              )
        }
      }
    }
    return items
  }

  private fun guessMimeType(ext: String): String =
    when (ext.lowercase()) {
      "m4a" -> "audio/mp4"
      "m4b" -> "audio/mp4"
      "mp3" -> "audio/mpeg"
      "opus" -> "audio/ogg"
      "ogg", "oga" -> "audio/ogg"
      "flac" -> "audio/flac"
      "aac" -> "audio/aac"
      "wav" -> "audio/wav"
      "pdf" -> "application/pdf"
      "epub" -> "application/epub+zip"
      "cbz" -> "application/vnd.comicbook+zip"
      "fb2" -> "application/x-fictionbook+xml"
      "txt" -> "text/plain"
      "gif" -> "image/gif"
      "webm" -> "video/webm"
      "mkv" -> "video/x-matroska"
      "mov" -> "video/quicktime"
      else -> "video/mp4"
    }

  private fun isDocumentExtension(ext: String): Boolean =
    ext.lowercase() in setOf("pdf", "epub", "cbz", "txt", "fb2")

  private suspend fun saveToPublicStorage(
    source: File,
    quality: VideoQuality,
    syncedLrc: String? = null,
  ): DownloadedItem {
    val mimeType =
      if (quality.isAudioOnly && source.extension.equals("webm", ignoreCase = true)) {
        "audio/webm"
      } else {
        guessMimeType(source.extension)
      }
    val fileSize = source.length()
    val displayName = source.name
    val customTreeUri = settingsStore?.getDownloadFolderUri()
    if (!customTreeUri.isNullOrBlank()) {
      return saveToCustomTree(source, mimeType, fileSize, displayName, customTreeUri, syncedLrc)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val isDocument = isDocumentExtension(source.extension)
      val isGif = source.extension.equals("gif", ignoreCase = true)
      val collection =
        when {
          isDocument -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
          isGif -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
          quality.isAudioOnly -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
          else -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
      val relativePath =
        when {
          isDocument -> "${Environment.DIRECTORY_DOWNLOADS}/VideoDownloader"
          isGif -> "${Environment.DIRECTORY_PICTURES}/VideoDownloader"
          quality.isAudioOnly -> "${Environment.DIRECTORY_MUSIC}/VideoDownloader"
          else -> "${Environment.DIRECTORY_MOVIES}/VideoDownloader"
        }
      val values =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
          put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
          put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
      val resolver = appContext.contentResolver
      val uri =
        resolver.insert(collection, values)
          ?: throw IllegalStateException("Failed to create MediaStore entry")
      try {
        resolver.openOutputStream(uri)?.use { out ->
          source.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Failed to write file to device storage")

        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return DownloadedItem(
          id = uri.toString(),
          fileName = displayName,
          contentUri = uri.toString(),
          mimeType = mimeType,
          sizeBytes = fileSize,
          savedLocation = relativePath,
        )
      } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
      }
    }

    val isDocument = isDocumentExtension(source.extension)
    val isGif = source.extension.equals("gif", ignoreCase = true)
    @Suppress("DEPRECATION")
    val baseDir =
      Environment.getExternalStoragePublicDirectory(
        when {
          isDocument -> Environment.DIRECTORY_DOWNLOADS
          isGif -> Environment.DIRECTORY_PICTURES
          quality.isAudioOnly -> Environment.DIRECTORY_MUSIC
          else -> Environment.DIRECTORY_MOVIES
        },
      )
    val targetDir = File(baseDir, "VideoDownloader").apply { mkdirs() }
    val destFile = File(targetDir, displayName)
    source.copyTo(destFile, overwrite = true)
    if (!isDocument && !isGif && quality.isAudioOnly && !syncedLrc.isNullOrBlank()) {
      runCatching {
        File(targetDir, "${destFile.nameWithoutExtension}.lrc").writeText(syncedLrc, Charsets.UTF_8)
      }
    }
    val scannedUri = scanMediaFile(destFile, mimeType) ?: Uri.fromFile(destFile)
    val folderName =
      when {
        isDocument -> "Download/VideoDownloader"
        isGif -> "Pictures/VideoDownloader"
        quality.isAudioOnly -> "Music/VideoDownloader"
        else -> "Movies/VideoDownloader"
      }
    return DownloadedItem(
      id = scannedUri.toString(),
      fileName = displayName,
      contentUri = scannedUri.toString(),
      mimeType = mimeType,
      sizeBytes = fileSize,
      savedLocation = folderName,
    )
  }

  private fun saveToCustomTree(
    source: File,
    mimeType: String,
    fileSize: Long,
    displayName: String,
    treeUriString: String,
    syncedLrc: String? = null,
  ): DownloadedItem {
    val treeUri = Uri.parse(treeUriString)
    val resolver = appContext.contentResolver
    val folderLabel =
      settingsStore?.getDownloadFolderLabel()
        ?: DownloadFolderHelper.resolveTreeDisplayLabel(appContext, treeUri)
    val treeDocId =
      try {
        DocumentsContract.getTreeDocumentId(treeUri)
      } catch (e: Exception) {
        throw IllegalStateException("Cannot access selected folder '$folderLabel'", e)
      }
    val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
    val docUri =
      try {
        DocumentsContract.createDocument(resolver, parentDocUri, mimeType, displayName)
          ?: throw IllegalStateException("Could not create file in selected folder")
      } catch (sec: SecurityException) {
        throw IllegalStateException(
          "Permission to write to '$folderLabel' expired. Please re-select the folder in Settings.",
          sec,
        )
      } catch (e: Exception) {
        if (e is IllegalStateException) throw e
        throw IllegalStateException(
          "Cannot save to selected folder '$folderLabel': ${e.message ?: "storage error"}",
          e,
        )
      }

    try {
      resolver.openOutputStream(docUri)?.use { out ->
        source.inputStream().use { input -> input.copyTo(out) }
      } ?: throw IllegalStateException("Failed to open output file in '$folderLabel'")
    } catch (e: Exception) {
      runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
      throw e
    }

    val actualName =
      runCatching {
        resolver
          .query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
          }
      }.getOrNull() ?: displayName

    if (!syncedLrc.isNullOrBlank()) {
      runCatching {
        val lrcName = "${actualName.substringBeforeLast('.')}.lrc"
        val lrcUri =
          DocumentsContract.createDocument(resolver, parentDocUri, "application/octet-stream", lrcName)
        if (lrcUri != null) {
          resolver.openOutputStream(lrcUri)?.use { out ->
            out.write(syncedLrc.toByteArray(Charsets.UTF_8))
          }
        }
      }
    }

    return DownloadedItem(
      id = docUri.toString(),
      fileName = actualName,
      contentUri = docUri.toString(),
      mimeType = mimeType,
      sizeBytes = fileSize,
      savedLocation = folderLabel,
    )
  }

  private suspend fun scanMediaFile(file: File, mimeType: String): Uri? =
    suspendCancellableCoroutine { cont ->
      MediaScannerConnection.scanFile(
        appContext,
        arrayOf(file.absolutePath),
        arrayOf(mimeType),
      ) { _, uri ->
        if (cont.isActive) cont.resume(uri)
      }
    }

  private companion object {
    const val YOUTUBE_FALLBACK_EXTRACTOR_ARGS =
      "youtube:player_client=android_vr,web_safari,tv_simply,mweb"
  }
}

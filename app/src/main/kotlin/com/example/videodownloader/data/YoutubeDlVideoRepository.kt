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
import androidx.core.content.FileProvider
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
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
import kotlinx.coroutines.withTimeoutOrNull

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
        val resolvedOptions =
          when {
            SpotifyLinkParser.isSpotifyUrl(options.url) -> {
              trySend(
                DownloadEvent.Progress(
                  DownloadProgress(-1f, -1L, "Resolving Spotify track metadata..."),
                ),
              )
              resolveSpotifyDownloadOptions(options)
            }
            TelegramPublicParser.isTelegramPostUrl(options.url) -> {
              trySend(
                DownloadEvent.Progress(
                  DownloadProgress(-1f, -1L, "Resolving Telegram post media..."),
                ),
              )
              resolveTelegramDownloadOptions(options)
            }
            else -> options
          }
        val effectiveOptions = DownloadFormatGuard.normalizeAndVerify(resolvedOptions).options

        val fetchedLyrics =
          if (effectiveOptions.quality.isAudioOnly && effectiveOptions.embedLyrics) {
            fetchLyricsBestEffort(effectiveOptions)
          } else {
            null
          }

        val manualOverride = effectiveOptions.formatOverride
        val isForceRaw = manualOverride == DownloadFormatOverride.FORCE_RAW
        val isForceVideo = manualOverride == DownloadFormatOverride.FORCE_VIDEO
        val isForceGif = manualOverride == DownloadFormatOverride.FORCE_GIF
        val isBookDownload =
          manualOverride == DownloadFormatOverride.AUTO &&
            BookJsonParser.isBookOrMangaTarget(effectiveOptions.url, effectiveOptions.documentExtension)
        val isForcedRealGif =
          isForceGif &&
            (MediaSniffer.isDirectGifUrl(effectiveOptions.url) ||
              DirectMediaDownloader.isGifContentType(effectiveOptions.url, effectiveOptions.headers))
        val isDirectGifDownload =
          !isBookDownload &&
            !isForceVideo &&
            !isForceRaw &&
            (isForcedRealGif ||
              (manualOverride == DownloadFormatOverride.AUTO &&
                (effectiveOptions.isDirectGifFile || MediaSniffer.isDirectGifUrl(effectiveOptions.url))))
        val isDirectAudioDownload =
          !isBookDownload &&
            !isDirectGifDownload &&
            !isForceVideo &&
            !isForceRaw &&
            effectiveOptions.isDirectAudioFile &&
            effectiveOptions.timeRange == null
        val baseDirectOptions =
          if (isDirectGifDownload) {
            effectiveOptions.copy(
              quality = VideoQuality.GIF,
              isDirectGifFile = true,
              isDirectAudioFile = false,
              timeRange = null,
              allowDirectFallback = true,
            )
          } else {
            effectiveOptions
          }
        val enrichedDirectOptions =
          if ((isBookDownload || isDirectAudioDownload || isDirectGifDownload || isForceRaw) &&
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
          if (isBookDownload || isDirectAudioDownload || isDirectGifDownload || isForceRaw) {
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
              val fallbackBaseOpts =
                if (enrichedDirectOptions.headers?.cookiesByUrl.isNullOrEmpty() &&
                  settingsStore?.isUseBrowserCookiesEnabled() != false
                ) {
                  val autoCookies =
                    runCatching { browserCookieProvider(effectiveOptions.url) }.getOrDefault(emptyMap())
                  if (autoCookies.isNotEmpty()) {
                    val mergedHeaders =
                      (effectiveOptions.headers ?: DownloadHttpHeaders()).copy(cookiesByUrl = autoCookies)
                    effectiveOptions.copy(headers = mergedHeaders)
                  } else {
                    effectiveOptions
                  }
                } else {
                  effectiveOptions
                }
              val detectedExtensionlessGif =
                !shouldAttemptDirectFallback(effectiveOptions) &&
                  DirectMediaDownloader.isGifContentType(fallbackBaseOpts.url, fallbackBaseOpts.headers)
              if (!shouldAttemptDirectFallback(effectiveOptions) && !detectedExtensionlessGif) {
                if (isTransientDownloadError(e)) {
                  keepJobDirOnRetry = true
                }
                val isEmbedFromBrowser =
                  effectiveOptions.origin == DownloadOrigin.BROWSER &&
                    !effectiveOptions.headers?.referer.isNullOrBlank() &&
                    effectiveOptions.headers.referer != effectiveOptions.url
                val rawError = e.message.orEmpty()
                if (
                  isEmbedFromBrowser &&
                    (rawError.contains("Unsupported URL", ignoreCase = true) ||
                      rawError.contains("Unable to extract", ignoreCase = true) ||
                      rawError.contains("No video formats found", ignoreCase = true))
                ) {
                  throw IllegalStateException(
                    "This embedded player cannot be extracted directly. Tap \"Open frame\" in Browser and press Play to capture the .m3u8/.mp4 stream.",
                    e,
                  )
                }
                throw e
              }
              trySend(
                DownloadEvent.Progress(
                  DownloadProgress(
                    -1f,
                    -1L,
                    if (detectedExtensionlessGif) "Downloading GIF animation..." else "Trying direct stream download...",
                  ),
                ),
              )
              try {
                val fallbackOpts =
                  if (detectedExtensionlessGif) {
                    fallbackBaseOpts.copy(
                      quality = VideoQuality.GIF,
                      isDirectGifFile = true,
                      isDirectAudioFile = false,
                      timeRange = null,
                      allowDirectFallback = true,
                    )
                  } else {
                    fallbackBaseOpts
                  }
                DirectMediaDownloader.download(
                  options = fallbackOpts,
                  outputDir = jobDir,
                  isPaused = { control.pausedFlag.get() },
                  isCancelled = { control.cancelledFlag.get() },
                  activeConnectionRef = control.directConnRef,
                  onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
                )
              } catch (paused: DownloadPausedException) {
                keepJobDirOnPause = true
                throw paused
              } catch (canceled: CancellationException) {
                if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                  keepJobDirOnPause = true
                  throw DownloadPausedException()
                }
                throw canceled
              } catch (directError: Exception) {
                if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                  keepJobDirOnPause = true
                  throw DownloadPausedException()
                }
                if (control.cancelledFlag.get() || directError is InterruptedException) {
                  throw CancellationException("Download cancelled", directError)
                }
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
            !isForceRaw &&
            !rawOutputFile.extension.equals("gif", ignoreCase = true)
          ) {
            try {
              convertVideoToGifWithFfmpeg(
                inputFile = rawOutputFile,
                outputDir = jobDir,
                maxHeight = effectiveOptions.quality.maxHeight ?: 480,
                control = control,
                onProgress = { progress -> trySend(DownloadEvent.Progress(progress)) },
              )
            } catch (paused: DownloadPausedException) {
              keepJobDirOnPause = true
              throw paused
            } catch (e: InterruptedException) {
              if (control.pausedFlag.get() && !control.cancelledFlag.get()) {
                keepJobDirOnPause = true
                throw DownloadPausedException()
              }
              throw CancellationException("GIF conversion cancelled", e)
            }
          } else {
            rawOutputFile
          }

        val item =
          saveToPublicStorage(
            source = outputFile,
            quality = effectiveOptions.quality,
            syncedLrc = fetchedLyrics?.syncedLrc,
            customSubfolder = effectiveOptions.customSubfolder,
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
    runCatching { control.auxFfmpegProcessRef.get()?.let(::destroyProcessSafely) }
    runCatching { control.directConnRef.get()?.disconnect() }
  }

  override fun cancel(processId: String) {
    val control = activeJobs[processId]
    if (control != null) {
      control.cancelledFlag.set(true)
      control.pausedFlag.set(false)
      runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
      control.auxProcessIdRef.get()?.let { runCatching { YoutubeDL.getInstance().destroyProcessById(it) } }
      runCatching { control.auxFfmpegProcessRef.get()?.let(::destroyProcessSafely) }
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
          executeYtDlp(request)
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

  override suspend fun getCacheSizeBytes(): Long =
    withContext(Dispatchers.IO) {
      runCatching {
        appContext.cacheDir
          ?.walkTopDown()
          ?.filter { it.isFile }
          ?.sumOf { it.length().coerceAtLeast(0L) }
          ?: 0L
      }.getOrDefault(0L)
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
      val cookiesCache = File(appContext.cacheDir, "ytdl_cookies")
      if (cookiesCache.isDirectory) {
        cookiesCache.listFiles()?.forEach { file ->
          val baseId = file.name.removeSuffix(".txt")
          if (baseId !in retainedSafeIds) {
            runCatching { file.delete() }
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

  override suspend fun renameOrMoveSavedItem(
    item: DownloadedItem,
    newBaseName: String?,
    newSubfolder: String?,
  ): DownloadedItem? =
    withContext(Dispatchers.IO) {
      val targetName = DownloadPathHelper.resolveTargetFileName(newBaseName, item.fileName)
      val cleanSubfolder = DownloadPathHelper.sanitizeSubfolderName(newSubfolder)
      val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull() ?: return@withContext null

      if (uri.scheme == "file") {
        return@withContext renameOrMoveLegacyFile(item, uri, targetName, cleanSubfolder)
      }
      if (DocumentsContract.isDocumentUri(appContext, uri)) {
        return@withContext renameOrMoveSafDocument(item, uri, targetName, cleanSubfolder)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        return@withContext renameOrMoveMediaStoreItem(item, uri, targetName, cleanSubfolder)
      }
      null
    }

  private fun renameOrMoveMediaStoreItem(
    item: DownloadedItem,
    uri: Uri,
    targetName: String,
    cleanSubfolder: String?,
  ): DownloadedItem? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val baseLocation =
      item.savedLocation
        .replace('\\', '/')
        .substringBefore("VideoDownloader")
        .trimEnd('/')
        .let { prefix -> if (prefix.isEmpty()) "Movies/VideoDownloader" else "$prefix/VideoDownloader" }
    val newRelativePath = DownloadPathHelper.appendSubfolder(baseLocation, cleanSubfolder)
    val values =
      ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, targetName)
        put(MediaStore.MediaColumns.RELATIVE_PATH, newRelativePath)
      }
    return runCatching {
      val updated = appContext.contentResolver.update(uri, values, null, null)
      if (updated <= 0) return@runCatching null
      val actualName =
        appContext.contentResolver
          .query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
          ?.takeIf { it.isNotBlank() } ?: targetName
      item.copy(fileName = actualName, savedLocation = newRelativePath)
    }.getOrNull()
  }

  private fun renameOrMoveSafDocument(
    item: DownloadedItem,
    docUri: Uri,
    targetName: String,
    cleanSubfolder: String?,
  ): DownloadedItem? {
    val resolver = appContext.contentResolver
    val treeUriString = settingsStore?.getDownloadFolderUri()
    val folderLabel =
      settingsStore?.getDownloadFolderLabel()
        ?: treeUriString?.let { DownloadFolderHelper.formatSafTreeFolderLabel(it) }
        ?: item.savedLocation.substringBefore("VideoDownloader").ifBlank { "Custom folder" }

    return runCatching {
      var activeUri = docUri
      var activeName = item.fileName
      if (targetName != item.fileName) {
        val renamedUri = DocumentsContract.renameDocument(resolver, activeUri, targetName) ?: activeUri
        activeUri = renamedUri
        activeName = targetName
      }
      val desiredLocation =
        if (cleanSubfolder != null) "$folderLabel/$cleanSubfolder" else folderLabel
      if (!treeUriString.isNullOrBlank() && desiredLocation != item.savedLocation) {
        val treeUri = Uri.parse(treeUriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val targetParentUri = findOrCreateSafDirectory(resolver, treeUri, rootDocUri, cleanSubfolder)
        val copiedUri = DocumentsContract.createDocument(resolver, targetParentUri, item.mimeType, activeName)
        if (copiedUri != null) {
          resolver.openInputStream(activeUri)?.use { input ->
            resolver.openOutputStream(copiedUri)?.use { output -> input.copyTo(output) }
          } ?: throw IllegalStateException("Could not copy SAF document")
          runCatching { DocumentsContract.deleteDocument(resolver, activeUri) }
          activeUri = copiedUri
        }
      }
      item.copy(
        id = activeUri.toString(),
        fileName = activeName,
        contentUri = activeUri.toString(),
        savedLocation = desiredLocation,
      )
    }.getOrNull()
  }

  private fun renameOrMoveLegacyFile(
    item: DownloadedItem,
    uri: Uri,
    targetName: String,
    cleanSubfolder: String?,
  ): DownloadedItem? {
    val oldFile = uri.path?.let(::File) ?: return null
    if (!oldFile.isFile) return null
    val vdDir =
      generateSequence(oldFile.parentFile) { it.parentFile }
        .firstOrNull { it.name.equals("VideoDownloader", ignoreCase = true) }
        ?: oldFile.parentFile
        ?: return null
    val targetDir =
      if (cleanSubfolder != null) File(vdDir, cleanSubfolder).apply { mkdirs() } else vdDir
    val destFile = File(targetDir, targetName)
    return runCatching {
      if (destFile.canonicalPath != oldFile.canonicalPath) {
        if (!oldFile.renameTo(destFile)) {
          oldFile.copyTo(destFile, overwrite = true)
          oldFile.delete()
        }
      }
      val newUri =
        runCatching {
          FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            destFile,
          )
        }.getOrElse { Uri.fromFile(destFile) }
      val baseLocation =
        item.savedLocation.substringBefore("VideoDownloader").trimEnd('/') + "/VideoDownloader"
      item.copy(
        id = destFile.absolutePath,
        fileName = destFile.name,
        contentUri = newUri.toString(),
        savedLocation = DownloadPathHelper.appendSubfolder(baseLocation, cleanSubfolder),
      )
    }.getOrNull()
  }

  override suspend fun postProcessSavedItem(
    item: DownloadedItem,
    request: MediaPostProcessRequest,
  ): DownloadedItem =
    withContext(Dispatchers.IO) {
      val ffmpegBin = File(appContext.applicationInfo.nativeLibraryDir, "libffmpeg.so")
      if (!ffmpegBin.isFile) {
        throw IllegalStateException("FFmpeg binary is not available on this device.")
      }
      val workDir = File(appContext.cacheDir, "post_process_${System.currentTimeMillis()}").apply { mkdirs() }
      val logFile = File(workDir, "ffmpeg.log")
      try {
        val ext = item.fileName.substringAfterLast('.', "mp4").ifBlank { "mp4" }
        val inputFile = File(workDir, "source.$ext")
        val uri = Uri.parse(item.contentUri)
        if (uri.scheme == "file") {
          val local = uri.path?.let(::File) ?: throw IllegalStateException("Source file not found")
          local.copyTo(inputFile, overwrite = true)
        } else {
          appContext.contentResolver.openInputStream(uri)?.use { input ->
            inputFile.outputStream().use { output -> input.copyTo(output) }
          } ?: throw IllegalStateException("Could not open source file")
        }

        val sourceDurationSec =
          if (request is MediaPostProcessRequest.ConvertToGif && request.timeRange == null) {
            probeLocalDurationSeconds(inputFile)
          } else {
            null
          }
        val spec =
          LocalMediaPostProcessor.buildSpec(
            inputFile = inputFile,
            outputFileBase = item.fileName.substringBeforeLast('.'),
            request = request,
            sourceDurationSeconds = sourceDurationSec,
          )
        val outputFile = File(workDir, spec.outputFileName)
        val cmd = buildList {
          add(ffmpegBin.absolutePath)
          addAll(spec.args)
          add(outputFile.absolutePath)
        }
        val packagesDir = File(appContext.noBackupFilesDir, "youtubedl-android/packages")
        val ldLibraryPath =
          packagesDir
            .listFiles()
            ?.mapNotNull { pkg -> File(pkg, "usr/lib").takeIf { it.isDirectory }?.absolutePath }
            ?.joinToString(":")
            .orEmpty()

        val pb =
          ProcessBuilder(cmd).apply {
            redirectErrorStream(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              redirectOutput(logFile)
            }
            if (ldLibraryPath.isNotBlank()) {
              val existingLd = environment()["LD_LIBRARY_PATH"]
              environment()["LD_LIBRARY_PATH"] =
                if (existingLd.isNullOrBlank()) ldLibraryPath else "$ldLibraryPath:$existingLd"
            }
          }
        val process = pb.start()
        val logPump = startLegacyLogPumpIfNeeded(process, logFile)

        val deadlineMs = System.currentTimeMillis() + 10 * 60_000L
        while (!waitForProcessSlice(process, 200L)) {
          if (System.currentTimeMillis() > deadlineMs) {
            destroyProcessSafely(process)
            throw IllegalStateException("FFmpeg processing timed out.")
          }
        }
        runCatching { logPump?.join(2_000L) }
        val exitCode = process.exitValue()
        if (exitCode != 0 || !outputFile.isFile || outputFile.length() <= 0L) {
          val tail = runCatching { logFile.takeIf { it.isFile }?.readText()?.takeLast(300) }.getOrNull()
          throw IllegalStateException(
            "FFmpeg failed (exit $exitCode)${if (!tail.isNullOrBlank()) ": $tail" else ""}",
          )
        }

        val existingSubfolder = DownloadPathHelper.extractSubfolderFromLocation(item.savedLocation)
        saveToPublicStorage(
          source = outputFile,
          quality = spec.outputQuality,
          customSubfolder = existingSubfolder.takeIf { it.isNotBlank() },
        )
      } finally {
        runCatching { workDir.deleteRecursively() }
      }
    }

  override fun hasCookies(): Boolean = cookiesFile.isFile && cookiesFile.length() > 0L

  override suspend fun importCookies(sourceUri: String): Boolean =
    withContext(Dispatchers.IO) {
      val uri = Uri.parse(sourceUri)
      val tempFile = File(appContext.filesDir, "cookies.tmp")
      try {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
          tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext false

        if (tempFile.length() <= 0L) {
          return@withContext false
        }
        tempFile.copyTo(cookiesFile, overwrite = true)
        true
      } finally {
        runCatching { tempFile.delete() }
      }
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
        val response = executeYtDlp(request, processId)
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
        val response = executeYtDlp(request, processId)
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

      if (DeezerLinkParser.isDeezerUrl(trimmed)) {
        return@withContext MusicMetadataClient.resolveDeezerUrl(trimmed)
          ?: throw IllegalStateException("Could not load Deezer track, album, or playlist info.")
      }

      if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        val urlProcessId = "music_url_${UUID.randomUUID()}"
        activeMusicSearchProcessId = urlProcessId
        try {
          return@withContext resolveDirectMusicUrl(trimmed, urlProcessId)
        } catch (canceled: YoutubeDL.CanceledException) {
          throw CancellationException("Music search cancelled", canceled)
        } finally {
          if (activeMusicSearchProcessId == urlProcessId) {
            activeMusicSearchProcessId = null
          }
        }
      }

      val processId = "music_search_${UUID.randomUUID()}"
      activeMusicSearchProcessId = processId
      try {
        val tracks =
          when (source) {
            MusicSource.SOUNDCLOUD -> executeSearchQuery("scsearch12:$trimmed", processId)
            MusicSource.DEEZER -> MusicMetadataClient.searchDeezer(trimmed)
            MusicSource.ARCHIVE_AUDIO -> NewSearchClients.searchArchiveAudio(trimmed)
            MusicSource.YOUTUBE -> {
              runCatching { executeSearchQuery("ytmsearch10:$trimmed", processId) }
                .onFailure { err ->
                  if (err is CancellationException || err is YoutubeDL.CanceledException) throw err
                }
                .getOrDefault(emptyList())
                .ifEmpty { executeSearchQuery("ytsearch10:$trimmed", processId) }
            }
            MusicSource.AUTO -> {
              val hiddenMusic = settingsStore?.getHiddenMusicSources().orEmpty()
              val scTracks =
                if (MusicSource.SOUNDCLOUD.name !in hiddenMusic) {
                  runCatching { executeSearchQuery("scsearch12:$trimmed", processId) }
                    .onFailure { err ->
                      if (err is CancellationException || err is YoutubeDL.CanceledException) throw err
                    }
                    .getOrDefault(emptyList())
                } else {
                  emptyList()
                }
              if (scTracks.isNotEmpty()) {
                scTracks
              } else {
                val deezerTracks =
                  if (MusicSource.DEEZER.name !in hiddenMusic) {
                    runCatching { MusicMetadataClient.searchDeezer(trimmed) }
                      .getOrDefault(emptyList())
                  } else {
                    emptyList()
                  }
                deezerTracks.ifEmpty {
                  val ytTracks =
                    if (MusicSource.YOUTUBE.name !in hiddenMusic) {
                      runCatching { executeSearchQuery("ytmsearch10:$trimmed", processId) }
                        .onFailure { err ->
                          if (err is CancellationException || err is YoutubeDL.CanceledException) throw err
                        }
                        .getOrDefault(emptyList())
                        .ifEmpty { executeSearchQuery("ytsearch10:$trimmed", processId) }
                    } else {
                      emptyList()
                    }
                  ytTracks.ifEmpty {
                    if (MusicSource.ARCHIVE_AUDIO.name !in hiddenMusic) {
                      runCatching { NewSearchClients.searchArchiveAudio(trimmed) }
                        .getOrDefault(emptyList())
                    } else {
                      emptyList()
                    }
                  }
                }
              }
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

  private fun resolveDirectMusicUrl(url: String, processId: String): MusicCollectionResult {
    val json = executeRawSearchJson(url, processId)
    val parsedList = MusicSearchJsonParser.parseSearchResults(json)
    if (parsedList.isNotEmpty()) {
      val rootTitle =
        runCatching {
          (PlaylistJsonParser.JsonScanner(json.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Obj)
            ?.string("title")
        }.getOrNull()
      return MusicCollectionResult(
        collectionTitle = rootTitle,
        tracks = parsedList,
        isSpotifyCollection = parsedList.size > 1,
      )
    }
    val preview = VideoPreviewJsonParser.parse(url, json)
    if (preview != null) {
      val (artist, title) =
        MusicSearchJsonParser.splitArtistAndTitle(preview.title, fallbackArtist = preview.uploader)
      return MusicCollectionResult(
        collectionTitle = title,
        tracks =
          listOf(
            MusicSearchResult(
              id = url,
              title = title,
              artist = artist,
              durationSeconds = preview.durationSeconds,
              thumbnailUrl = preview.thumbnailUrl,
              downloadUrl = url,
              sourceLabel = runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull(),
            ),
          ),
        isSpotifyCollection = false,
      )
    }
    return MusicCollectionResult()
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
      executeYtDlp(request, processId).out
    } finally {
      runCatching { tempCookies.delete() }
    }
  }

  override fun cancelMusicSearch() {
    MusicMetadataClient.cancelActiveRequests()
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

      var autoCustomResults: List<CinemaSearchResult> = emptyList()
      val rawResults =
        when (source) {
          CinemaSource.RUTUBE -> CinemaMetadataClient.searchRutube(trimmed)
          CinemaSource.ANILIBRIA -> CinemaMetadataClient.searchAniLibria(trimmed)
          CinemaSource.VK_VIDEO -> NewSearchClients.searchVkVideo(trimmed)
          CinemaSource.DAILYMOTION -> NewSearchClients.searchDailymotion(trimmed, category)
          CinemaSource.ARCHIVE -> CinemaMetadataClient.searchArchiveOrg(trimmed)
          CinemaSource.YOUTUBE -> searchCinemaOnYouTube(trimmed, category)
          CinemaSource.CUSTOM -> searchCustomCinemaSources(trimmed)
          CinemaSource.AUTO -> {
            val hiddenCinema = settingsStore?.getHiddenCinemaSources().orEmpty()
            val plan = AutoSearchPriority.planCinemaAuto(trimmed, category)
            val activePrimary = plan.primarySources.filterNot { it.name in hiddenCinema }
            val activeFallback = plan.fallbackSources.filterNot { it.name in hiddenCinema }
            val includeCustom =
              CinemaSource.CUSTOM.name !in hiddenCinema &&
                settingsStore?.getCustomSearchSources().orEmpty().any { it.enabled }

            val fetchOne: suspend (CinemaSource) -> List<CinemaSearchResult> = { src ->
              when (src) {
                CinemaSource.RUTUBE -> CinemaMetadataClient.searchRutube(trimmed)
                CinemaSource.ANILIBRIA -> CinemaMetadataClient.searchAniLibria(trimmed)
                CinemaSource.VK_VIDEO -> NewSearchClients.searchVkVideo(trimmed)
                CinemaSource.DAILYMOTION -> NewSearchClients.searchDailymotion(trimmed, category)
                CinemaSource.ARCHIVE -> CinemaMetadataClient.searchArchiveOrg(trimmed)
                CinemaSource.YOUTUBE -> searchCinemaOnYouTube(trimmed, category)
                CinemaSource.CUSTOM -> searchCustomCinemaSources(trimmed)
                CinemaSource.AUTO -> emptyList()
              }
            }
            val primarySourcesToRun =
              if (includeCustom) activePrimary + CinemaSource.CUSTOM else activePrimary
            val primaryResults =
              if (primarySourcesToRun.isNotEmpty()) {
                MultiSourceSearchHelper.searchInParallel(
                  sources = primarySourcesToRun,
                  labelOf = { it.label },
                  dedupeKey = { "${it.title} ${it.sourceLabel}" },
                  fetch = fetchOne,
                ).items
              } else {
                emptyList()
              }
            val customSourceNames =
              settingsStore?.getCustomSearchSources().orEmpty().map { it.name }.toSet()
            val (customItems, builtInPrimary) =
              primaryResults.partition { it.sourceLabel in customSourceNames }
            autoCustomResults = customItems

            val filteredPrimary =
              CinemaJsonParser.filterAndRankResults(builtInPrimary, category, fullLengthOnly)
            if (filteredPrimary.size >= 3 || activeFallback.isEmpty()) {
              builtInPrimary
            } else {
              val fallback =
                MultiSourceSearchHelper.searchInParallel(
                  sources = activeFallback,
                  labelOf = { it.label },
                  dedupeKey = { "${it.title} ${it.sourceLabel}" },
                  fetch = fetchOne,
                ).items
              MultiSourceSearchHelper.mergeRoundRobin(
                perSourceResults = listOf(builtInPrimary, fallback),
                dedupeKey = { "${it.title} ${it.sourceLabel}" },
              )
            }
          }
        }

      CinemaSearchCollection(
        results =
          when (source) {
            CinemaSource.CUSTOM -> rawResults
            CinemaSource.AUTO ->
              CinemaJsonParser.filterAndRankResults(rawResults, category, fullLengthOnly) + autoCustomResults
            else -> CinemaJsonParser.filterAndRankResults(rawResults, category, fullLengthOnly)
          },
      )
    }

  private suspend fun searchCustomCinemaSources(query: String): List<CinemaSearchResult> {
    val sources = settingsStore?.getCustomSearchSources().orEmpty().filter { it.enabled }
    if (sources.isEmpty()) return emptyList()
    val multi =
      MultiSourceSearchHelper.searchInParallel(
        sources = sources,
        labelOf = { it.name },
        dedupeKey = { "${it.title} ${it.downloadUrl}" },
        fetch = { src -> CustomRssSearchClient.search(src, query) },
      )
    return multi.items
  }

  private fun searchCinemaOnYouTube(
    query: String,
    category: CinemaCategory,
    limit: Int = 10,
  ): List<CinemaSearchResult> {
    val enriched = AutoSearchPriority.enrichYouTubeCinemaQuery(query, category)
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
    CinemaMetadataClient.cancelActiveRequests()
    val pid = activeCinemaSearchProcessId ?: return
    activeCinemaSearchProcessId = null
    runCatching { YoutubeDL.getInstance().destroyProcessById(pid) }
  }

  override suspend fun fetchCinemaSeriesEpisodes(seed: CinemaSearchResult): List<CinemaSearchResult> =
    withContext(Dispatchers.IO) {
      val aniLibriaId =
        CinemaJsonParser.extractAniLibriaTitleId(seed.downloadUrl)
          ?: CinemaJsonParser.extractAniLibriaTitleId(seed.authorId)
      if (aniLibriaId != null) {
        val episodes = CinemaMetadataClient.fetchAniLibriaEpisodes(aniLibriaId)
        if (episodes.isNotEmpty()) return@withContext episodes
      }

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
    CinemaMetadataClient.cancelActiveRequests()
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

      BookJsonParser.extractMangaDexId(trimmed)?.let { directMangaId ->
        return@withContext BookSearchCollection(
          results =
            listOf(
              BookSearchResult(
                id = "md_$directMangaId",
                title = "MangaDex ($directMangaId)",
                isManga = true,
                hasDownloadableChapters = true,
                targetUrl = "${BookJsonParser.MANGADEX_PREFIX}$directMangaId",
                webUrl = "https://mangadex.org/title/$directMangaId",
                sourceLabel = "MangaDex",
              ),
            ),
        )
      }

      if (OpdsCatalogClient.isRssAudioUrl(trimmed)) {
        val rssResults = OpdsCatalogClient.searchCatalog(trimmed)
        return@withContext BookSearchCollection(results = rssResults)
      }

      val enabledOpds = SearchProviderRegistry.enabledOpdsCatalogs(settingsStore)
      val preferredFormat = settingsStore?.getBookFormat() ?: BookFormat.PDF
      val combined =
        when (source) {
          BookSource.MANGADEX -> BookMetadataClient.searchMangaDex(trimmed)
          BookSource.LIBRIVOX -> BookMetadataClient.searchLibriVox(trimmed)
          BookSource.PODCASTS -> NewSearchClients.searchItunesPodcasts(trimmed)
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
          BookSource.GUTENDEX -> BookMetadataClient.searchGutendex(trimmed)
          BookSource.OPDS ->
            SearchProviderRegistry.searchEnabledOpdsCatalogs(
              query = trimmed,
              preferredFormat = preferredFormat,
              settingsStore = settingsStore,
            )
          BookSource.AUTO ->
            coroutineScope {
              val hiddenBooks = settingsStore?.getHiddenBookSources().orEmpty()
              val allowOpds = BookSource.OPDS.name !in hiddenBooks && enabledOpds.isNotEmpty()
              when (category) {
                BookCategory.MANGA -> {
                  val mangaDexDeferred =
                    if (BookSource.MANGADEX.name !in hiddenBooks) async { BookMetadataClient.searchMangaDex(trimmed) } else null
                  val archiveComicsDeferred =
                    if (BookSource.ARCHIVE.name !in hiddenBooks) async { BookMetadataClient.searchArchiveOrgBooks("$trimmed comic") } else null
                  mangaDexDeferred?.await().orEmpty() + archiveComicsDeferred?.await().orEmpty()
                }
                BookCategory.BOOKS -> {
                  val archiveDeferred =
                    if (BookSource.ARCHIVE.name !in hiddenBooks) async { BookMetadataClient.searchArchiveOrgBooks(trimmed) } else null
                  val openLibDeferred =
                    if (BookSource.OPEN_LIBRARY.name !in hiddenBooks) async { BookMetadataClient.searchOpenLibrary(trimmed) } else null
                  val opdsDeferred =
                    if (allowOpds) {
                      async { SearchProviderRegistry.searchEnabledOpdsCatalogs(trimmed, preferredFormat, settingsStore) }
                    } else {
                      null
                    }
                  val base = opdsDeferred?.await().orEmpty() + archiveDeferred?.await().orEmpty() + openLibDeferred?.await().orEmpty()
                  if (base.size >= 3 || BookSource.GUTENDEX.name in hiddenBooks) base else base + BookMetadataClient.searchGutendex(trimmed)
                }
                BookCategory.AUDIOBOOKS -> {
                  val libriDeferred =
                    if (BookSource.LIBRIVOX.name !in hiddenBooks) async { BookMetadataClient.searchLibriVox(trimmed) } else null
                  val iaAudioDeferred =
                    if (BookSource.ARCHIVE.name !in hiddenBooks) async { BookMetadataClient.searchArchiveOrgAudiobooks(trimmed) } else null
                  val podDeferred =
                    if (BookSource.PODCASTS.name !in hiddenBooks) async { NewSearchClients.searchItunesPodcasts(trimmed, limit = 8) } else null
                  libriDeferred?.await().orEmpty() + iaAudioDeferred?.await().orEmpty() + podDeferred?.await().orEmpty()
                }
                BookCategory.ALL -> {
                  val mangaDeferred =
                    if (BookSource.MANGADEX.name !in hiddenBooks) async { BookMetadataClient.searchMangaDex(trimmed) } else null
                  val archiveDeferred =
                    if (BookSource.ARCHIVE.name !in hiddenBooks) async { BookMetadataClient.searchArchiveOrgBooks(trimmed) } else null
                  val openLibDeferred =
                    if (BookSource.OPEN_LIBRARY.name !in hiddenBooks) async { BookMetadataClient.searchOpenLibrary(trimmed) } else null
                  val libriDeferred =
                    if (BookSource.LIBRIVOX.name !in hiddenBooks) async { BookMetadataClient.searchLibriVox(trimmed) } else null
                  val opdsDeferred =
                    if (allowOpds) {
                      async { SearchProviderRegistry.searchEnabledOpdsCatalogs(trimmed, preferredFormat, settingsStore) }
                    } else {
                      null
                    }
                  opdsDeferred?.await().orEmpty() +
                    mangaDeferred?.await().orEmpty() +
                    archiveDeferred?.await().orEmpty() +
                    openLibDeferred?.await().orEmpty() +
                    libriDeferred?.await().orEmpty()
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

  override fun cancelBookSearch() {
    BookMetadataClient.cancelActiveRequests()
    OpdsCatalogClient.cancelActiveRequests()
  }

  override suspend fun fetchMangaChapters(mangaId: String): List<MangaChapter> =
    withContext(Dispatchers.IO) {
      BookMetadataClient.fetchMangaDexChapters(mangaId)
    }

  override suspend fun fetchAudiobookChapters(book: BookSearchResult): List<AudiobookChapter> =
    withContext(Dispatchers.IO) {
      if (OpdsCatalogClient.isRssAudioUrl(book.targetUrl)) {
        return@withContext OpdsCatalogClient.fetchRssAudioChapters(book.targetUrl)
      }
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
      resolveBestYouTubeAudioCandidate(
        query = query,
        title = options.musicMetadata?.title ?: query,
        artist = options.musicMetadata?.artist,
        targetDurationSeconds = options.musicMetadata?.durationSeconds,
        processId = processId,
        control = control,
      )
    val ytOptions = options.copy(url = ytSpec)
    onProgress(DownloadProgress(-1f, -1L, "Trying YouTube Music audio..."))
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

  private fun resolveBestYouTubeAudioCandidate(
    query: String,
    title: String,
    artist: String?,
    targetDurationSeconds: Int?,
    processId: String,
    control: ActiveJobControl,
  ): String {
    val fallbackSpec = SpotifyLinkParser.buildYouTubeAudioSearchSpec(title = title, artist = artist)
    val auxPid = "${processId}_ytm_${UUID.randomUUID()}"
    control.auxProcessIdRef.set(auxPid)
    return try {
      val ytmSpec = SpotifyLinkParser.buildYouTubeMusicSearchSpec(title = title, artist = artist, limit = 5)
      val ytmCandidates =
        runCatching { executeSearchQuery(ytmSpec, auxPid) }
          .onFailure { err ->
            if (err is YoutubeDL.CanceledException || err is CancellationException) throw err
          }
          .getOrDefault(emptyList())
      val pool =
        ytmCandidates.ifEmpty {
          runCatching { executeSearchQuery("ytsearch3:$query audio", auxPid) }
            .onFailure { err ->
              if (err is YoutubeDL.CanceledException || err is CancellationException) throw err
            }
            .getOrDefault(emptyList())
        }
      MusicTrackMatcher.rankCandidates(
        candidates = pool,
        query = query,
        targetDurationSeconds = targetDurationSeconds,
      ).firstOrNull()?.downloadUrl ?: fallbackSpec
    } finally {
      control.auxProcessIdRef.compareAndSet(auxPid, null)
    }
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
    val fallbackArgs =
      if (mergedCookiesFile != null && mergedCookiesFile.isFile) {
        YOUTUBE_COOKIE_FALLBACK_EXTRACTOR_ARGS
      } else {
        YOUTUBE_FALLBACK_EXTRACTOR_ARGS
      }
    return try {
      executeAttempt(
        options = options,
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        youtubeExtractorArgs = fallbackArgs,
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
    return try {
      executeSingleRequest(
        options = options,
        jobDir = jobDir,
        mergedCookiesFile = mergedCookiesFile,
        fetchedLyrics = fetchedLyrics,
        processId = processId,
        youtubeExtractorArgs = youtubeExtractorArgs,
        enableEjsRemote = true,
        onProgress = onProgress,
      )
    } catch (e: Exception) {
      val msg = e.message?.lowercase().orEmpty()
      when {
        isRemoteComponentsUnsupportedError(msg) -> {
          clearJobDirFiles(jobDir)
          executeSingleRequest(
            options = options,
            jobDir = jobDir,
            mergedCookiesFile = mergedCookiesFile,
            fetchedLyrics = fetchedLyrics,
            processId = processId,
            youtubeExtractorArgs = youtubeExtractorArgs,
            enableEjsRemote = false,
            onProgress = onProgress,
          )
        }
        options.includeSubtitles && !options.quality.isAudioOnly && !options.quality.isGif &&
          (msg.contains("timedtext") || msg.contains("subtitle") || msg.contains("http error 429")) -> {
          clearJobDirFiles(jobDir)
          executeSingleRequest(
            options = options.copy(includeSubtitles = false),
            jobDir = jobDir,
            mergedCookiesFile = mergedCookiesFile,
            fetchedLyrics = fetchedLyrics,
            processId = processId,
            youtubeExtractorArgs = youtubeExtractorArgs,
            enableEjsRemote = true,
            onProgress = onProgress,
          )
        }
        else -> throw e
      }
    }
  }

  private fun executeSingleRequest(
    options: DownloadRequestOptions,
    jobDir: File,
    mergedCookiesFile: File?,
    fetchedLyrics: LyricsData?,
    processId: String,
    youtubeExtractorArgs: String?,
    enableEjsRemote: Boolean,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val request =
      buildRequest(
        options = options,
        outputDir = jobDir,
        effectiveCookiesFile = mergedCookiesFile,
        lyrics = fetchedLyrics,
        youtubeExtractorArgs = youtubeExtractorArgs,
        enableEjsRemote = enableEjsRemote,
      )
    var lastEmittedTime = 0L
    val response =
      executeYtDlp(request, processId) { progress, etaInSeconds, line ->
        val now = System.currentTimeMillis()
        if (now - lastEmittedTime >= 200L) {
          lastEmittedTime = now
          onProgress(DownloadProgress(progress, etaInSeconds, formatYtDlpStatusLine(line)))
        }
      }
    val output = findOutputFile(jobDir, preferGif = options.quality.isGif)
    if (output != null) return output
    val combinedOut = "${response.out}\n${response.err}"
    if (options.timeRange == null &&
      (combinedOut.contains("does not pass filter", ignoreCase = true) ||
        combinedOut.contains("is_live", ignoreCase = true))
    ) {
      throw IllegalStateException(
        "This looks like an active live stream. Set a time range (Cut fragment) or wait until the stream finishes.",
      )
    }
    throw IllegalStateException(response.err.ifBlank { "Downloaded file was not found" })
  }

  private fun formatYtDlpStatusLine(rawLine: String): String {
    val trimmed = rawLine.trim()
    if (trimmed.isEmpty()) return ""
    val downloadMatch =
      Regex("""\[download]\s+[0-9.]+%\s+of\s+~?\s*([^\s]+)\s+at\s+([^\s]+)(?:\s+ETA\s+([^\s]+))?""")
        .find(trimmed)
    if (downloadMatch != null) {
      val size = downloadMatch.groupValues[1]
      val speed = downloadMatch.groupValues[2]
      return "$size • $speed"
    }
    return trimmed
  }

  private fun isRemoteComponentsUnsupportedError(lowerMsg: String): Boolean =
    lowerMsg.contains("no such option: --remote-components") ||
      lowerMsg.contains("unrecognized arguments: --remote-components")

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

  private fun executeYtDlp(
    request: YoutubeDLRequest,
    processId: String? = null,
    callback: ((Float, Long, String) -> Unit)? = null,
  ): YoutubeDLResponse {
    NativeRuntimeRepair.ensurePythonRuntimeBeforeExecute(appContext)
    return try {
      YoutubeDL.getInstance().execute(request, processId, callback)
    } catch (err: Exception) {
      if (NativeRuntimeRepair.isNativeLinkError(err)) {
        NativeRuntimeRepair.forceReinstallPythonRuntime(appContext)
        YoutubeDL.getInstance().execute(request, processId, callback)
      } else {
        throw err
      }
    }
  }

  private fun applyEngineEnvironmentOptions(
    request: YoutubeDLRequest,
    targetUrl: String,
    extraYoutubeExtractorArgs: String? = null,
    enableEjsRemote: Boolean = true,
  ) {
    request.addOption("--cache-dir", ytdlCacheDir.absolutePath)
    NetworkProxyHelper.parseProxy(NetworkProxyHelper.proxyUrl)?.let { parsed ->
      request.addOption("--proxy", parsed.normalizedUrl)
    }
    SpeedLimitParser.ytDlpLimitRateArg(settingsStore?.getDownloadSpeedLimit())?.let { rateArg ->
      request.addOption("--limit-rate", rateArg)
    }
    if (enableEjsRemote && isYouTubeTarget(targetUrl)) {
      request.addOption("--remote-components", "ejs:github")
    }
    if (isYouTubeTarget(targetUrl)) {
      extraYoutubeExtractorArgs?.let { request.addOption("--extractor-args", it) }
    }
  }

  private fun isYouTube403OrChallengeError(error: Throwable): Boolean {
    val msg = error.message?.lowercase().orEmpty()
    return msg.contains("http error 403") ||
      msg.contains("403: forbidden") ||
      msg.contains("http error 429") ||
      msg.contains("n challenge") ||
      msg.contains("signature extraction") ||
      msg.contains("requested format is not available") ||
      msg.contains("sign in to confirm") ||
      msg.contains("not a bot") ||
      msg.contains("po token") ||
      msg.contains("confirm your age") ||
      msg.contains("login required")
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
    enableEjsRemote: Boolean = true,
  ): YoutubeDLRequest =
    YoutubeDLRequest(options.url).apply {
      addOption("--no-playlist")
      addOption("--no-update")
      addOption("--continue")
      addOption("--restrict-filenames")
      val concurrentFragments =
        normalizeConcurrentFragments(settingsStore?.getConcurrentFragments() ?: DEFAULT_CONCURRENT_FRAGMENTS)
      addOption("--concurrent-fragments", concurrentFragments.toString())
      addOption("--retries", "5")
      addOption("--fragment-retries", "5")
      addOption("--socket-timeout", "15")
      if (options.timeRange == null) {
        addOption("--match-filter", "!is_live")
      }
      applyEngineEnvironmentOptions(this, options.url, youtubeExtractorArgs, enableEjsRemote)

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
        buildAudioOnlyFormatSelector(options.audioLanguage)?.let { audioSelector ->
          addOption("-f", audioSelector)
        }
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
        val heightLimit = options.quality.maxHeight ?: LocalMediaPostProcessor.DEFAULT_GIF_MAX_SIDE
        val rangeDurationSec =
          options.timeRange?.let { r ->
            val end = r.endSeconds ?: return@let null
            val start = r.startSeconds ?: 0L
            (end - start).takeIf { it > 0L }
          }
        val gifProfile = LocalMediaPostProcessor.resolveGifProfile(heightLimit, rangeDurationSec)
        val gifFilter = LocalMediaPostProcessor.buildGifFilterGraph(gifProfile)
        addOption(
          "-f",
          "bestvideo[height<=480][ext=mp4]/best[height<=480]/" +
            "bestvideo[height<=720]/best[height<=720]/best",
        )
        addOption("--recode-video", "gif")
        addOption(
          "--ppa",
          "VideoConvertor:-an -vf $gifFilter -gifflags +transdiff -loop 0",
        )
      } else {
        addOption(
          "-f",
          buildVideoFormatSelector(
            quality = options.quality,
            audioLanguage = options.audioLanguage,
          ),
        )
        addOption("--merge-output-format", "mp4")
        if (options.includeSubtitles) {
          addOption("--write-subs")
          addOption("--write-auto-subs")
          addOption("--sub-langs", resolveSubtitleLangsArg(options.subtitleLanguage))
          addOption("--embed-subs")
        }
      }
    }

  private fun probeLocalDurationSeconds(file: File): Long? {
    val retriever = android.media.MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      val ms = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
      ms?.let { (it / 1000L).takeIf { sec -> sec > 0L } }
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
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
    maxHeight: Int,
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

    val probedDurationSec = probeLocalDurationSeconds(inputFile)
    val gifProfile = LocalMediaPostProcessor.resolveGifProfile(maxHeight, probedDurationSec)
    val pb =
      ProcessBuilder(
        listOf(
          ffmpegBin.absolutePath,
          "-y",
          "-i",
          inputFile.absolutePath,
          "-an",
          "-vf",
          LocalMediaPostProcessor.buildGifFilterGraph(gifProfile),
        ) + LocalMediaPostProcessor.buildGifMuxerArgs() + gifFile.absolutePath,
      ).apply {
        redirectErrorStream(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          redirectOutput(logFile)
        }
        if (ldLibraryPath.isNotBlank()) {
          val existingLd = environment()["LD_LIBRARY_PATH"]
          environment()["LD_LIBRARY_PATH"] =
            if (existingLd.isNullOrBlank()) ldLibraryPath else "$ldLibraryPath:$existingLd"
        }
      }

    val process = pb.start()
    val logPump = startLegacyLogPumpIfNeeded(process, logFile)
    control.auxFfmpegProcessRef.set(process)
    val deadlineMs = System.currentTimeMillis() + GIF_CONVERSION_TIMEOUT_MS
    try {
      while (!waitForProcessSlice(process, 150L)) {
        if (control.cancelledFlag.get() || control.pausedFlag.get()) {
          destroyProcessSafely(process)
          checkNotPausedOrCancelled(control)
        }
        if (System.currentTimeMillis() > deadlineMs) {
          destroyProcessSafely(process)
          throw IllegalStateException("GIF conversion timed out after 5 minutes. Try cutting a shorter fragment.")
        }
      }
      runCatching { logPump?.join(2_000L) }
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
      runCatching { destroyProcessSafely(process) }
      runCatching { logPump?.join(1_000L) }
      runCatching { logFile.delete() }
    }
  }

  private fun resolveTelegramDownloadOptions(options: DownloadRequestOptions): DownloadRequestOptions {
    val info = TelegramPublicParser.resolveTelegramMedia(options.url) ?: return options
    return options.copy(
      url = info.mediaUrl,
      customTitle = options.customTitle?.takeIf { it.isNotBlank() } ?: info.title,
      allowDirectFallback = true,
      isDirectAudioFile = info.isAudio,
      documentExtension = info.documentExtension,
    )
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
    val selection =
      "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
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
                  dateAddedMs = dateAdded * 1000L,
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
      if (!dir.isDirectory) return@forEach
      dir.walkTopDown().maxDepth(3).filter { it.isFile && it.length() > 0L }.forEach { file ->
        val relSub =
          runCatching { file.parentFile?.relativeTo(dir)?.path?.replace('\\', '/') }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "." }
        val resolvedLabel = if (relSub != null) "$label/$relSub" else label
        val contentUri =
          runCatching {
            FileProvider.getUriForFile(
              appContext,
              "${appContext.packageName}.fileprovider",
              file,
            )
          }.getOrElse { Uri.fromFile(file) }
        items +=
          file.lastModified() to
            DownloadedItem(
              id = file.absolutePath,
              fileName = file.name,
              contentUri = contentUri.toString(),
              mimeType = guessMimeType(file.extension),
              sizeBytes = file.length(),
              savedLocation = resolvedLabel,
              dateAddedMs = file.lastModified(),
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
    collectSafDirectoryItems(treeUri, treeDocId, label, projection, depth = 0, items = items)
    return items
  }

  private fun collectSafDirectoryItems(
    treeUri: Uri,
    parentDocId: String,
    folderLabel: String,
    projection: Array<String>,
    depth: Int,
    items: MutableList<Pair<Long, DownloadedItem>>,
  ) {
    if (depth > 2) return
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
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
          if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
            collectSafDirectoryItems(
              treeUri = treeUri,
              parentDocId = docId,
              folderLabel = "$folderLabel/$name",
              projection = projection,
              depth = depth + 1,
              items = items,
            )
            continue
          }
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
                savedLocation = folderLabel,
                dateAddedMs = modified,
              )
        }
      }
    }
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
      "torrent" -> "application/x-bittorrent"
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
    customSubfolder: String? = null,
  ): DownloadedItem {
    val cleanSubfolder = DownloadPathHelper.sanitizeSubfolderName(customSubfolder)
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
      return saveToCustomTree(
        source = source,
        mimeType = mimeType,
        fileSize = fileSize,
        displayName = displayName,
        treeUriString = customTreeUri,
        syncedLrc = syncedLrc,
        customSubfolder = cleanSubfolder,
      )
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
      val baseRelativePath =
        when {
          isDocument -> "${Environment.DIRECTORY_DOWNLOADS}/VideoDownloader"
          isGif -> "${Environment.DIRECTORY_PICTURES}/VideoDownloader"
          quality.isAudioOnly -> "${Environment.DIRECTORY_MUSIC}/VideoDownloader"
          else -> "${Environment.DIRECTORY_MOVIES}/VideoDownloader"
        }
      val relativePath = DownloadPathHelper.appendSubfolder(baseRelativePath, cleanSubfolder)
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

        val actualDisplayName =
          runCatching {
            resolver
              .query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
              ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
              }
          }.getOrNull() ?: displayName

        if (!isDocument && !isGif && quality.isAudioOnly && !syncedLrc.isNullOrBlank()) {
          saveLrcSidecarMediaStore(
            resolver = resolver,
            baseFileName = actualDisplayName,
            syncedLrc = syncedLrc,
          )
        }

        return DownloadedItem(
          id = uri.toString(),
          fileName = actualDisplayName,
          contentUri = uri.toString(),
          mimeType = mimeType,
          sizeBytes = fileSize,
          savedLocation = relativePath,
          dateAddedMs = System.currentTimeMillis(),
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
    val targetDir =
      File(baseDir, DownloadPathHelper.appendSubfolder("VideoDownloader", cleanSubfolder)).apply {
        mkdirs()
      }
    val destFile = File(targetDir, displayName)
    source.copyTo(destFile, overwrite = true)
    if (!isDocument && !isGif && quality.isAudioOnly && !syncedLrc.isNullOrBlank()) {
      runCatching {
        File(targetDir, "${destFile.nameWithoutExtension}.lrc").writeText(syncedLrc, Charsets.UTF_8)
      }
    }
    val scannedUri =
      withTimeoutOrNull(5_000L) { scanMediaFile(destFile, mimeType) }
        ?: runCatching {
          FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            destFile,
          )
        }.getOrElse { Uri.fromFile(destFile) }
    val baseFolderName =
      when {
        isDocument -> "Download/VideoDownloader"
        isGif -> "Pictures/VideoDownloader"
        quality.isAudioOnly -> "Music/VideoDownloader"
        else -> "Movies/VideoDownloader"
      }
    val folderName = DownloadPathHelper.appendSubfolder(baseFolderName, cleanSubfolder)
    return DownloadedItem(
      id = scannedUri.toString(),
      fileName = displayName,
      contentUri = scannedUri.toString(),
      mimeType = mimeType,
      sizeBytes = fileSize,
      savedLocation = folderName,
      dateAddedMs = System.currentTimeMillis(),
    )
  }

  private fun saveToCustomTree(
    source: File,
    mimeType: String,
    fileSize: Long,
    displayName: String,
    treeUriString: String,
    syncedLrc: String? = null,
    customSubfolder: String? = null,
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
    val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
    val cleanSubfolder = DownloadPathHelper.sanitizeSubfolderName(customSubfolder)
    val parentDocUri =
      findOrCreateSafDirectory(resolver, treeUri, rootDocUri, cleanSubfolder)
    val savedLocationLabel =
      if (cleanSubfolder != null) "$folderLabel/$cleanSubfolder" else folderLabel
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
      savedLocation = savedLocationLabel,
      dateAddedMs = System.currentTimeMillis(),
    )
  }

  private fun findOrCreateSafDirectory(
    resolver: android.content.ContentResolver,
    treeUri: Uri,
    rootDocUri: Uri,
    subfolderPath: String?,
  ): Uri {
    val clean = DownloadPathHelper.sanitizeSubfolderName(subfolderPath) ?: return rootDocUri
    var currentParentUri = rootDocUri
    var currentParentDocId = DocumentsContract.getTreeDocumentId(treeUri)
    for (segment in clean.split('/')) {
      val existingChildId =
        runCatching {
          val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentParentDocId)
          resolver.query(
            childrenUri,
            arrayOf(
              DocumentsContract.Document.COLUMN_DOCUMENT_ID,
              DocumentsContract.Document.COLUMN_DISPLAY_NAME,
              DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null,
            null,
            null,
          )?.use { cursor ->
            while (cursor.moveToNext()) {
              val name = cursor.getString(1)
              val mime = cursor.getString(2)
              if (name.equals(segment, ignoreCase = true) && mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                return@use cursor.getString(0)
              }
            }
            null
          }
        }.getOrNull()

      if (existingChildId != null) {
        currentParentDocId = existingChildId
        currentParentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingChildId)
      } else {
        val createdUri =
          runCatching {
            DocumentsContract.createDocument(
              resolver,
              currentParentUri,
              DocumentsContract.Document.MIME_TYPE_DIR,
              segment,
            )
          }.getOrNull() ?: return currentParentUri
        currentParentUri = createdUri
        currentParentDocId = runCatching { DocumentsContract.getDocumentId(createdUri) }.getOrDefault(currentParentDocId)
      }
    }
    return currentParentUri
  }

  private fun saveLrcSidecarMediaStore(
    resolver: android.content.ContentResolver,
    baseFileName: String,
    syncedLrc: String,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
      val lrcName = "${baseFileName.substringBeforeLast('.')}.lrc"
      val lrcValues =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, lrcName)
          put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
          put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/VideoDownloader")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
      val lrcUri =
        resolver.insert(
          MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
          lrcValues,
        ) ?: return
      try {
        resolver.openOutputStream(lrcUri)?.use { out ->
          out.write(syncedLrc.toByteArray(Charsets.UTF_8))
        }
        lrcValues.clear()
        lrcValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(lrcUri, lrcValues, null, null)
      } catch (e: Exception) {
        resolver.delete(lrcUri, null, null)
      }
    }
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

  private fun destroyProcessSafely(process: Process) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      process.destroyForcibly()
    } else {
      process.destroy()
    }
  }

  private fun waitForProcessSlice(process: Process, sliceMs: Long): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      return process.waitFor(sliceMs, TimeUnit.MILLISECONDS)
    }
    return try {
      process.exitValue()
      true
    } catch (_: IllegalThreadStateException) {
      try {
        Thread.sleep(sliceMs)
      } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
      }
      false
    }
  }

  private fun startLegacyLogPumpIfNeeded(process: Process, logFile: File): Thread? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return null
    return Thread {
      runCatching {
        process.inputStream.use { input ->
          logFile.outputStream().use { out ->
            input.copyTo(out)
          }
        }
      }
    }.apply {
      isDaemon = true
      start()
    }
  }

  private companion object {
    const val YOUTUBE_FALLBACK_EXTRACTOR_ARGS =
      "youtube:player_client=android_vr,web_safari,tv_simply,mweb"
    const val YOUTUBE_COOKIE_FALLBACK_EXTRACTOR_ARGS =
      "youtube:player_client=web_safari,tv_simply,mweb"
    const val GIF_CONVERSION_TIMEOUT_MS = 5 * 60_000L
  }
}

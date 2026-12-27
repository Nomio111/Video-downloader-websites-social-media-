package com.example.videodownloader.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException

/** Compiles downloaded manga page images into a multi-page PDF document using Android PdfDocument. */
object AndroidPdfPageCompiler {
  private const val MAX_PAGE_WIDTH = 1800
  private const val MAX_PAGE_HEIGHT = 2400
  private const val MAX_PAGE_PIXELS = 4_000_000L

  fun compilePagesToPdf(pageFiles: List<File>, outputPdf: File) {
    compilePagesToPdf(pageFiles, outputPdf, isPaused = { false }, isCancelled = { false })
  }

  fun compilePagesToPdf(
    pageFiles: List<File>,
    outputPdf: File,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
  ) {
    require(pageFiles.isNotEmpty()) { "No manga pages downloaded" }
    val document = PdfDocument()
    try {
      pageFiles.forEachIndexed { index, file ->
        if (isCancelled()) throw CancellationException("Download cancelled")
        if (isPaused()) throw DownloadPausedException()
        val bitmap = decodeBoundedBitmap(file) ?: return@forEachIndexed
        try {
          val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
          val page = document.startPage(pageInfo)
          page.canvas.drawBitmap(bitmap, 0f, 0f, null)
          document.finishPage(page)
        } finally {
          bitmap.recycle()
        }
      }
      if (document.pages.isEmpty()) {
        throw IllegalStateException("Failed to decode manga pages for PDF")
      }
      FileOutputStream(outputPdf).use { out ->
        document.writeTo(out)
      }
    } catch (e: Exception) {
      outputPdf.delete()
      throw e
    } finally {
      document.close()
    }
  }

  private fun decodeBoundedBitmap(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > MAX_PAGE_WIDTH ||
      bounds.outHeight / sampleSize > MAX_PAGE_HEIGHT ||
      ((bounds.outWidth.toLong() / sampleSize) * (bounds.outHeight.toLong() / sampleSize)) > MAX_PAGE_PIXELS
    ) {
      sampleSize *= 2
    }
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
    return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
  }
}

/**
 * Downloads books (Archive.org / Open Library / direct EPUB & PDF) and MangaDex chapter pages
 * (compiled to PDF or CBZ) with progress updates, pause/resume, and cancellation support.
 */
object BookDocumentDownloader {
  private const val CONNECT_TIMEOUT_MS = 12_000
  private const val READ_TIMEOUT_MS = 20_000
  private const val USER_AGENT = "VideoDownloaderAndroid/1.5"

  fun download(
    options: DownloadRequestOptions,
    outputDir: File,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onProgress: (DownloadProgress) -> Unit,
    pdfAssembler: (List<File>, File) -> Unit = AndroidPdfPageCompiler::compilePagesToPdf,
    mangaPageLoader: (String) -> MangaPageSet? = BookMetadataClient::fetchMangaDexPageUrls,
  ): File {
    outputDir.mkdirs()

    val bundleChapterIds = BookJsonParser.extractMangaBundleChapterIds(options.url)
    if (bundleChapterIds.isNotEmpty()) {
      val bundleId = BookJsonParser.extractMangaBundleMangaId(options.url) ?: "volume"
      return downloadMangaChaptersBundle(
        baseNameFallback = "manga_$bundleId",
        chapterIds = bundleChapterIds,
        options = options,
        outputDir = outputDir,
        isPaused = isPaused,
        isCancelled = isCancelled,
        activeConnectionRef = activeConnectionRef,
        onProgress = onProgress,
        pdfAssembler = pdfAssembler,
        mangaPageLoader = mangaPageLoader,
      )
    }

    val mangaChapterId = BookJsonParser.extractMangaDexChapterId(options.url)
    if (mangaChapterId != null) {
      return downloadMangaChaptersBundle(
        baseNameFallback = "manga_$mangaChapterId",
        chapterIds = listOf(mangaChapterId),
        options = options,
        outputDir = outputDir,
        isPaused = isPaused,
        isCancelled = isCancelled,
        activeConnectionRef = activeConnectionRef,
        onProgress = onProgress,
        pdfAssembler = pdfAssembler,
        mangaPageLoader = mangaPageLoader,
      )
    }

    val isDirectTorrentUrl =
      options.documentExtension.equals("torrent", ignoreCase = true) ||
        options.url.substringBefore('?').substringBefore('#').endsWith(".torrent", ignoreCase = true)

    val archiveBookId = if (isDirectTorrentUrl) null else BookJsonParser.extractArchiveBookId(options.url)
    if (archiveBookId != null) {
      onProgress(DownloadProgress(-1f, -1L, "Resolving book format on Archive.org..."))
      val fileChoice =
        BookMetadataClient.fetchArchiveBookFile(archiveBookId, options.preferredBookFormat)
          ?: throw IllegalStateException(
            "No unencrypted EPUB/PDF file available for this book on Archive.org.",
          )
      return downloadDirectDocument(
        downloadUrl = fileChoice.downloadUrl,
        baseTitle = options.customTitle,
        fallbackName = fileChoice.fileName,
        fallbackExt = fileChoice.extension,
        headers = options.headers,
        outputDir = outputDir,
        isPaused = isPaused,
        isCancelled = isCancelled,
        activeConnectionRef = activeConnectionRef,
        onProgress = onProgress,
      )
    }

    val directUrl =
      BookJsonParser.extractDirectBookDocUrl(options.url) ?: options.url
    val urlPathExt =
      directUrl.substringBefore('?').substringBefore('#')
        .substringAfterLast('.', "")
        .lowercase(Locale.US)
        .takeIf { it in setOf("epub", "pdf", "cbz", "txt", "fb2", "torrent") }
        ?: options.documentExtension?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
        ?: options.preferredBookFormat.extension
    val derivedName =
      MediaSniffer.deriveDisplayNameFromUrl(directUrl)
        ?: if (urlPathExt == "torrent") "download.torrent" else "book.$urlPathExt"
    return downloadDirectDocument(
      downloadUrl = directUrl,
      baseTitle = options.customTitle,
      fallbackName = derivedName,
      fallbackExt = urlPathExt,
      headers = options.headers,
      outputDir = outputDir,
      isPaused = isPaused,
      isCancelled = isCancelled,
      activeConnectionRef = activeConnectionRef,
      onProgress = onProgress,
    )
  }

  private fun downloadMangaChaptersBundle(
    baseNameFallback: String,
    chapterIds: List<String>,
    options: DownloadRequestOptions,
    outputDir: File,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onProgress: (DownloadProgress) -> Unit,
    pdfAssembler: (List<File>, File) -> Unit,
    mangaPageLoader: (String) -> MangaPageSet?,
  ): File {
    checkPauseOrCancel(isPaused, isCancelled)
    val totalChapters = chapterIds.size.coerceAtLeast(1)
    val pagesDir = File(outputDir, "pages").apply { mkdirs() }
    val allPageFiles = mutableListOf<File>()

    chapterIds.forEachIndexed { chIndex, chapterId ->
      checkPauseOrCancel(isPaused, isCancelled)
      val manifestFile = File(pagesDir, String.format(Locale.US, "ch%03d.urls", chIndex + 1))
      var loadedFromCache = manifestFile.isFile && manifestFile.length() > 0L
      var imageUrls =
        if (loadedFromCache) {
          manifestFile.readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }
        } else {
          emptyList()
        }
      if (imageUrls.isEmpty()) {
        loadedFromCache = false
        val statusMsg =
          if (totalChapters == 1) {
            "Loading manga chapter pages..."
          } else {
            "Loading chapter ${chIndex + 1}/$totalChapters..."
          }
        onProgress(DownloadProgress(-1f, -1L, statusMsg))
        imageUrls =
          mangaPageLoader(chapterId)?.imageUrls.orEmpty().ifEmpty {
            throw IllegalStateException("No downloadable pages found for chapter ${chIndex + 1}.")
          }
        runCatching { manifestFile.writeText(imageUrls.joinToString("\n"), Charsets.UTF_8) }
      }

      var refreshedChapterUrls = false
      val totalPages = imageUrls.size.coerceAtLeast(1)
      var pageIndex = 0
      while (pageIndex < imageUrls.size) {
        val pageUrl = imageUrls[pageIndex]
        checkPauseOrCancel(isPaused, isCancelled)
        val ext =
          pageUrl.substringBefore('?').substringAfterLast('.', "jpg")
            .lowercase(Locale.US)
            .takeIf { it in setOf("jpg", "jpeg", "png", "webp") }
            ?: "jpg"
        val fileName =
          if (totalChapters == 1) {
            String.format(Locale.US, "%03d.%s", pageIndex + 1, ext)
          } else {
            String.format(Locale.US, "ch%03d_%03d.%s", chIndex + 1, pageIndex + 1, ext)
          }
        val pageFile = File(pagesDir, fileName)
        if (!pageFile.isFile || pageFile.length() == 0L) {
          val pagePartFile = File(pagesDir, "$fileName.part")
          try {
            downloadBinaryWithResume(
              urlStr = pageUrl,
              targetFile = pagePartFile,
              supportRangeResume = false,
              headers = options.headers,
              fallbackPageUrl = options.pageUrl,
              rejectHtmlResponse = true,
              isPaused = isPaused,
              isCancelled = isCancelled,
              activeConnectionRef = activeConnectionRef,
              onBytesProgress = null,
            )
            if (pageFile.exists()) pageFile.delete()
            if (!pagePartFile.renameTo(pageFile)) {
              pagePartFile.copyTo(pageFile, overwrite = true)
              pagePartFile.delete()
            }
          } catch (e: Exception) {
            runCatching { pagePartFile.delete() }
            val msg = e.message.orEmpty()
            val isExpiredUrl =
              msg.contains("HTTP Error 403") || msg.contains("HTTP Error 404") || msg.contains("HTTP Error 410")
            if (loadedFromCache && !refreshedChapterUrls && isExpiredUrl) {
              refreshedChapterUrls = true
              loadedFromCache = false
              runCatching { manifestFile.delete() }
              val freshUrls = mangaPageLoader(chapterId)?.imageUrls.orEmpty()
              if (freshUrls.isNotEmpty()) {
                runCatching { manifestFile.writeText(freshUrls.joinToString("\n"), Charsets.UTF_8) }
                imageUrls = freshUrls
                continue
              }
            }
            throw e
          }
        }
        allPageFiles += pageFile
        val fraction =
          if (totalChapters == 1) {
            (pageIndex + 1f) / totalPages
          } else {
            (chIndex + (pageIndex + 1f) / totalPages) / totalChapters
          }
        val pct = (fraction * 95f).coerceIn(0f, 95f)
        val label =
          if (totalChapters == 1) {
            "Downloading page ${pageIndex + 1}/$totalPages..."
          } else {
            "Ch. ${chIndex + 1}/$totalChapters • page ${pageIndex + 1}/$totalPages"
          }
        onProgress(DownloadProgress(pct, -1L, label))
        pageIndex++
      }
    }

    if (allPageFiles.isEmpty()) {
      throw IllegalStateException("No manga pages downloaded.")
    }

    checkPauseOrCancel(isPaused, isCancelled)
    val baseName =
      MediaSniffer.sanitizeFileTitle(options.customTitle)?.replace(' ', '_')
        ?: baseNameFallback
    return if (options.preferredBookFormat == BookFormat.CBZ) {
      onProgress(DownloadProgress(98f, -1L, "Packing CBZ archive..."))
      val cbzOut = File(outputDir, "$baseName.cbz")
      packPagesAsCbz(allPageFiles, cbzOut, isPaused = isPaused, isCancelled = isCancelled)
      onProgress(DownloadProgress(100f, 0L, "Completed"))
      cbzOut
    } else {
      onProgress(DownloadProgress(98f, -1L, "Building PDF document..."))
      val pdfOut = File(outputDir, "$baseName.pdf")
      pdfAssembler(allPageFiles, pdfOut)
      onProgress(DownloadProgress(100f, 0L, "Completed"))
      pdfOut
    }
  }

  internal fun packPagesAsCbz(
    pageFiles: List<File>,
    outputCbz: File,
    isPaused: () -> Boolean = { false },
    isCancelled: () -> Boolean = { false },
  ) {
    require(pageFiles.isNotEmpty()) { "No pages to pack into CBZ" }
    ZipOutputStream(FileOutputStream(outputCbz)).use { zos ->
      pageFiles.forEach { pageFile ->
        checkPauseOrCancel(isPaused, isCancelled)
        zos.putNextEntry(ZipEntry(pageFile.name))
        pageFile.inputStream().use { input -> input.copyTo(zos) }
        zos.closeEntry()
      }
    }
  }

  private fun downloadDirectDocument(
    downloadUrl: String,
    baseTitle: String?,
    fallbackName: String,
    fallbackExt: String,
    headers: DownloadHttpHeaders?,
    outputDir: File,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onProgress: (DownloadProgress) -> Unit,
  ): File {
    val cleanFallbackName =
      fallbackName.substringAfterLast('/').substringAfterLast('\\')
        .substringBeforeLast('.')
        .let { MediaSniffer.sanitizeFileTitle(it)?.replace(' ', '_') }
        ?: "book"
    val cleanTitle =
      MediaSniffer.sanitizeFileTitle(baseTitle)?.replace(' ', '_')
        ?: cleanFallbackName
    val targetFile = File(outputDir, "$cleanTitle.$fallbackExt")
    val partFile = File(outputDir, "$cleanTitle.$fallbackExt.part")
    val startTimeMs = System.currentTimeMillis()
    downloadBinaryWithResume(
      urlStr = downloadUrl,
      targetFile = partFile,
      supportRangeResume = true,
      headers = headers,
      fallbackPageUrl = headers?.referer,
      rejectHtmlResponse = fallbackExt != "html" && fallbackExt != "htm",
      isPaused = isPaused,
      isCancelled = isCancelled,
      activeConnectionRef = activeConnectionRef,
    ) { downloaded, total ->
      val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000.0).coerceAtLeast(0.5)
      val pct = if (total > 0L) (downloaded * 100f / total).coerceIn(0f, 100f) else -1f
      val speedBps = downloaded / elapsedSec
      val eta =
        if (total > 0L && speedBps > 1.0) ((total - downloaded) / speedBps).toLong() else -1L
      val speedLabel = formatDownloadSpeed(speedBps)
      val speedSuffix = if (speedLabel.isNotEmpty()) " • $speedLabel" else ""
      val line =
        if (total > 0L) {
          "${formatFileSize(downloaded)} / ${formatFileSize(total)}$speedSuffix"
        } else {
          "${formatFileSize(downloaded)}$speedSuffix"
        }
      onProgress(DownloadProgress(pct, eta, line))
    }
    if (targetFile.exists()) targetFile.delete()
    if (!partFile.renameTo(targetFile)) {
      partFile.copyTo(targetFile, overwrite = true)
      partFile.delete()
    }
    return targetFile
  }

  private fun downloadBinaryWithResume(
    urlStr: String,
    targetFile: File,
    supportRangeResume: Boolean,
    headers: DownloadHttpHeaders? = null,
    fallbackPageUrl: String? = null,
    rejectHtmlResponse: Boolean = false,
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onBytesProgress: ((downloaded: Long, total: Long) -> Unit)?,
  ) {
    checkPauseOrCancel(isPaused, isCancelled)
    var existingBytes = if (supportRangeResume && targetFile.isFile) targetFile.length() else 0L
    var currentUrl = urlStr
    var conn: HttpURLConnection? = null
    try {
      for (hop in 0..5) {
        checkPauseOrCancel(isPaused, isCancelled)
        val nextConn =
          NetworkProxyHelper.openConnection(currentUrl).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", headers?.userAgent?.takeIf { it.isNotBlank() } ?: USER_AGENT)
            headers?.referer?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Referer", it) }
            headers?.origin?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Origin", it) }
            resolveCookieHeader(headers, currentUrl, urlStr, fallbackPageUrl)?.let { cookie ->
              setRequestProperty("Cookie", cookie)
            }
            if (existingBytes > 0L) {
              setRequestProperty("Range", "bytes=$existingBytes-")
            }
          }
        activeConnectionRef.set(nextConn)
        conn = nextConn

        val code = nextConn.responseCode
        if (code in 300..399) {
          val location = nextConn.getHeaderField("Location")
          nextConn.disconnect()
          if (location.isNullOrBlank()) {
            throw IllegalStateException("HTTP redirect ($code) without Location header")
          }
          currentUrl = URL(URL(currentUrl), location).toString()
          continue
        }
        if (code == 416 && existingBytes > 0L) {
          val totalFromRange =
            nextConn.getHeaderField("Content-Range")
              ?.substringAfterLast('/')
              ?.trim()
              ?.takeIf { it != "*" }
              ?.toLongOrNull()
          nextConn.disconnect()
          if (totalFromRange != null && totalFromRange == existingBytes) {
            return
          }
          existingBytes = 0L
          runCatching { targetFile.delete() }
          currentUrl = urlStr
          continue
        }
        if (code !in 200..299) {
          throw IllegalStateException("HTTP Error $code while downloading file")
        }
        val responseMime = nextConn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (rejectHtmlResponse &&
          (responseMime.startsWith("text/html") || responseMime == "application/xhtml+xml")
        ) {
          throw IllegalStateException("Server returned HTML page instead of downloadable file ($responseMime)")
        }

        val append = supportRangeResume && code == 206 && existingBytes > 0L
        val baseOffset = if (append) existingBytes else 0L
        val contentLen = nextConn.contentLengthLong.takeIf { it > 0L } ?: -1L
        val totalBytes = if (contentLen > 0L) baseOffset + contentLen else -1L

        var downloaded = baseOffset
        var lastEmitMs = 0L
        nextConn.inputStream.use { input ->
          FileOutputStream(targetFile, append).use { output ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
              checkPauseOrCancel(isPaused, isCancelled)
              val read = input.read(buffer)
              if (read < 0) break
              output.write(buffer, 0, read)
              downloaded += read
              if (onBytesProgress != null) {
                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= 200L || (totalBytes > 0L && downloaded >= totalBytes)) {
                  lastEmitMs = now
                  onBytesProgress(downloaded, totalBytes)
                }
              }
            }
          }
        }
        if (totalBytes > 0L && downloaded < totalBytes) {
          throw IOException("Incomplete document download: $downloaded of $totalBytes bytes")
        }
        if (targetFile.length() <= 0L) {
          throw IllegalStateException("Downloaded document was empty")
        }
        return
      }
      throw IllegalStateException("Too many redirects while downloading document")
    } finally {
      conn?.let {
        activeConnectionRef.compareAndSet(it, null)
        runCatching { it.disconnect() }
      }
    }
  }

  private fun resolveCookieHeader(
    headers: DownloadHttpHeaders?,
    currentUrl: String,
    initialUrl: String,
    fallbackPageUrl: String?,
  ): String? {
    val map = headers?.cookiesByUrl.orEmpty()
    if (map.isEmpty()) return null
    map[currentUrl]?.takeIf { it.isNotBlank() }?.let { return it }
    val targetHost = runCatching { URL(currentUrl).host?.lowercase() }.getOrNull() ?: return null
    map.entries.firstOrNull { (k, v) ->
      v.isNotBlank() &&
        runCatching {
          val kh = URL(k).host?.lowercase() ?: return@runCatching false
          kh == targetHost || targetHost.endsWith(".$kh") || kh.endsWith(".$targetHost")
        }.getOrDefault(false)
    }?.value?.let { return it }
    val initialHost = runCatching { URL(initialUrl).host?.lowercase() }.getOrNull()
    if (initialHost != null && (initialHost == targetHost || targetHost.endsWith(".$initialHost"))) {
      map[initialUrl]?.takeIf { it.isNotBlank() }?.let { return it }
    }
    val fallbackHost = fallbackPageUrl?.let { runCatching { URL(it).host?.lowercase() }.getOrNull() }
    if (fallbackHost != null && (fallbackHost == targetHost || targetHost.endsWith(".$fallbackHost"))) {
      fallbackPageUrl.let { map[it] }?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return null
  }

  private fun checkPauseOrCancel(
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
  ) {
    if (isPaused() && !isCancelled()) {
      throw DownloadPausedException()
    }
    if (isCancelled()) {
      throw CancellationException("Download cancelled")
    }
  }
}

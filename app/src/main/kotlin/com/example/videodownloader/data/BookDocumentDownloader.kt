package com.example.videodownloader.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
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

  fun compilePagesToPdf(pageFiles: List<File>, outputPdf: File) {
    require(pageFiles.isNotEmpty()) { "No manga pages downloaded" }
    val document = PdfDocument()
    try {
      pageFiles.forEachIndexed { index, file ->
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
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > MAX_PAGE_WIDTH) {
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

    val archiveBookId = BookJsonParser.extractArchiveBookId(options.url)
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
        .takeIf { it in setOf("epub", "pdf", "cbz", "txt", "fb2") }
        ?: options.documentExtension?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
        ?: options.preferredBookFormat.extension
    return downloadDirectDocument(
      downloadUrl = directUrl,
      baseTitle = options.customTitle,
      fallbackName = "book.$urlPathExt",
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
      val imageUrls =
        if (manifestFile.isFile && manifestFile.length() > 0L) {
          manifestFile.readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }
        } else {
          val statusMsg =
            if (totalChapters == 1) {
              "Loading manga chapter pages..."
            } else {
              "Loading chapter ${chIndex + 1}/$totalChapters..."
            }
          onProgress(DownloadProgress(-1f, -1L, statusMsg))
          val loaded =
            mangaPageLoader(chapterId)?.imageUrls.orEmpty().ifEmpty {
              throw IllegalStateException("No downloadable pages found for chapter ${chIndex + 1}.")
            }
          runCatching { manifestFile.writeText(loaded.joinToString("\n"), Charsets.UTF_8) }
          loaded
        }

      val totalPages = imageUrls.size.coerceAtLeast(1)
      imageUrls.forEachIndexed { pageIndex, pageUrl ->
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
          downloadBinaryWithResume(
            urlStr = pageUrl,
            targetFile = pageFile,
            supportRangeResume = false,
            headers = options.headers,
            fallbackPageUrl = options.pageUrl,
            isPaused = isPaused,
            isCancelled = isCancelled,
            activeConnectionRef = activeConnectionRef,
            onBytesProgress = null,
          )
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
      packPagesAsCbz(allPageFiles, cbzOut)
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

  internal fun packPagesAsCbz(pageFiles: List<File>, outputCbz: File) {
    require(pageFiles.isNotEmpty()) { "No pages to pack into CBZ" }
    ZipOutputStream(FileOutputStream(outputCbz)).use { zos ->
      pageFiles.forEach { pageFile ->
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
    val cleanTitle =
      MediaSniffer.sanitizeFileTitle(baseTitle)?.replace(' ', '_')
        ?: fallbackName.substringBeforeLast('.').ifBlank { "book" }
    val targetFile = File(outputDir, "$cleanTitle.$fallbackExt")
    val partFile = File(outputDir, "$cleanTitle.$fallbackExt.part")
    val startTimeMs = System.currentTimeMillis()
    downloadBinaryWithResume(
      urlStr = downloadUrl,
      targetFile = partFile,
      supportRangeResume = true,
      headers = headers,
      fallbackPageUrl = headers?.referer,
      isPaused = isPaused,
      isCancelled = isCancelled,
      activeConnectionRef = activeConnectionRef,
    ) { downloaded, total ->
      val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000.0).coerceAtLeast(0.5)
      val pct = if (total > 0L) (downloaded * 100f / total).coerceIn(0f, 100f) else -1f
      val speedBps = downloaded / elapsedSec
      val eta =
        if (total > 0L && speedBps > 1.0) ((total - downloaded) / speedBps).toLong() else -1L
      val line =
        if (total > 0L) {
          "${formatFileSize(downloaded)} / ${formatFileSize(total)}"
        } else {
          "Downloaded ${formatFileSize(downloaded)}"
        }
      onProgress(DownloadProgress(pct, eta, line))
    }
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
    isPaused: () -> Boolean,
    isCancelled: () -> Boolean,
    activeConnectionRef: AtomicReference<HttpURLConnection?>,
    onBytesProgress: ((downloaded: Long, total: Long) -> Unit)?,
  ) {
    checkPauseOrCancel(isPaused, isCancelled)
    val existingBytes = if (supportRangeResume && targetFile.isFile) targetFile.length() else 0L
    var currentUrl = urlStr
    var conn: HttpURLConnection? = null
    try {
      for (hop in 0..5) {
        checkPauseOrCancel(isPaused, isCancelled)
        val nextConn =
          (URL(currentUrl).openConnection() as HttpURLConnection).apply {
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
          return
        }
        if (code !in 200..299) {
          throw IllegalStateException("HTTP Error $code while downloading file")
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
    map[initialUrl]?.takeIf { it.isNotBlank() }?.let { return it }
    fallbackPageUrl?.let { map[it] }?.takeIf { it.isNotBlank() }?.let { return it }
    val targetHost = runCatching { URL(currentUrl).host?.lowercase() }.getOrNull()
    if (targetHost != null) {
      map.entries.firstOrNull { (k, v) ->
        v.isNotBlank() && runCatching { URL(k).host?.lowercase() == targetHost }.getOrDefault(false)
      }?.value?.let { return it }
    }
    return map.values.firstOrNull { it.isNotBlank() }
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

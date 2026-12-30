package com.example.videodownloader.ui.books

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.LruCache
import android.util.Xml
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

/**
 * Zero-dependency document backends using only Android platform & JDK APIs:
 * - PDF via [PdfRenderer]
 * - Manga/comics (CBZ) via [ZipFile] + [BitmapFactory]
 * - Reflowable books (EPUB, FB2, TXT) via streaming XML/ZIP/HTML parsing
 */
internal class PdfDocumentSource private constructor(
  private val pfd: ParcelFileDescriptor,
  private val renderer: PdfRenderer,
  private val tempCopy: File?,
) : Closeable {
  private val lock = Any()

  @Volatile
  private var closed = false

  val pageCount: Int
    get() =
      synchronized(lock) {
        if (closed) 0 else runCatching { renderer.pageCount }.getOrDefault(0)
      }

  fun renderPage(
    pageIndex: Int,
    targetWidthPx: Int,
    autoCrop: Boolean,
  ): Bitmap? =
    synchronized(lock) {
      if (closed) return null
      val count = runCatching { renderer.pageCount }.getOrDefault(0)
      if (pageIndex < 0 || pageIndex >= count) return null
      try {
        renderer.openPage(pageIndex).use { page ->
          val pageW = max(1, page.width).toFloat()
          val pageH = max(1, page.height).toFloat()
          val maxW = targetWidthPx.coerceIn(360, 1800).toFloat()
          val maxH = 2600f
          // Scale both dimensions proportionally to avoid distorting wide or tall pages or OOM.
          val scale = min(maxW / pageW, maxH / pageH)
          val width = (pageW * scale).toInt().coerceAtLeast(1)
          val height = (pageH * scale).toInt().coerceAtLeast(1)
          val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
          bitmap.eraseColor(Color.WHITE)
          page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
          if (autoCrop) cropWhiteMargins(bitmap) else bitmap
        }
      } catch (_: OutOfMemoryError) {
        null
      } catch (_: Throwable) {
        null
      }
    }

  override fun close() {
    synchronized(lock) {
      if (closed) return
      closed = true
      runCatching { renderer.close() }
      runCatching { pfd.close() }
      runCatching { tempCopy?.delete() }
    }
  }

  companion object {
    fun open(context: Context, uri: Uri): PdfDocumentSource? {
      runCatching {
        val directPfd = context.contentResolver.openFileDescriptor(uri, "r")
        if (directPfd != null) {
          try {
            val renderer = PdfRenderer(directPfd)
            return PdfDocumentSource(directPfd, renderer, null)
          } catch (_: Throwable) {
            runCatching { directPfd.close() }
          }
        }
      }
      val tmp = copyUriToTempFile(context, uri, "pdf") ?: return null
      var tmpPfd: ParcelFileDescriptor? = null
      return try {
        tmpPfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(tmpPfd)
        PdfDocumentSource(tmpPfd, renderer, tmp)
      } catch (_: Throwable) {
        runCatching { tmpPfd?.close() }
        runCatching { tmp.delete() }
        null
      }
    }
  }
}

internal class CbzComicSource private constructor(
  private val zipFile: ZipFile,
  private val tempCopy: File?,
  val pageEntryNames: List<String>,
) : Closeable {
  private val lock = Any()

  @Volatile
  private var closed = false

  val pageCount: Int
    get() = if (closed) 0 else pageEntryNames.size

  fun decodePage(
    pageIndex: Int,
    targetWidthPx: Int,
    autoCrop: Boolean,
  ): Bitmap? =
    synchronized(lock) {
      if (closed) return null
      val name = pageEntryNames.getOrNull(pageIndex) ?: return null
      val entry = runCatching { zipFile.getEntry(name) }.getOrNull() ?: return null
      val bytes =
        runCatching {
          zipFile.getInputStream(entry).use { readBytesCapped(it, MAX_IMAGE_ENTRY_BYTES) }
        }.getOrNull() ?: return null
      val bitmap = decodeSampledBitmap(bytes, targetWidthPx.coerceIn(360, 2000)) ?: return null
      if (autoCrop) cropWhiteMargins(bitmap) else bitmap
    }

  override fun close() {
    synchronized(lock) {
      if (closed) return
      closed = true
      runCatching { zipFile.close() }
      runCatching { tempCopy?.delete() }
    }
  }

  companion object {
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
    internal const val MAX_IMAGE_ENTRY_BYTES = 24 * 1024 * 1024

    fun open(context: Context, uri: Uri): CbzComicSource? {
      val tmp = copyUriToTempFile(context, uri, "cbz") ?: return null
      var zip: ZipFile? = null
      return try {
        zip = ZipFile(tmp)
        val entries =
          zip.entries().asSequence()
            .filter { !it.isDirectory }
            .map { it.name }
            .filter { name -> isValidArchiveImagePath(name) }
            .sortedWith(NaturalOrderComparator)
            .toList()
        if (entries.isEmpty()) {
          runCatching { zip.close() }
          runCatching { tmp.delete() }
          null
        } else {
          CbzComicSource(zip, tmp, entries)
        }
      } catch (_: Throwable) {
        runCatching { zip?.close() }
        runCatching { tmp.delete() }
        null
      }
    }

    internal fun isValidArchiveImagePath(name: String): Boolean {
      val normalized = name.replace('\\', '/').lowercase(Locale.ROOT)
      val base = normalized.substringAfterLast('/')
      return !normalized.startsWith("__macosx/") &&
        !base.startsWith(".") &&
        base.substringAfterLast('.', "") in IMAGE_EXTS
    }
  }
}

internal object BookCoverExtractor {
  private val coverSemaphore = Semaphore(2)
  private val coverCache =
    object : LruCache<String, Bitmap>(8 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

  fun cleanupTempFiles(context: Context, maxAgeMs: Long = 3_600_000L) {
    runCatching {
      val dir = File(context.cacheDir, "reader_tmp")
      if (!dir.isDirectory) return
      val cutoff = System.currentTimeMillis() - maxAgeMs
      dir.listFiles()?.forEach { file ->
        if (file.isFile && file.lastModified() < cutoff) {
          file.delete()
        }
      }
    }
  }

  suspend fun extractThumbnail(
    context: Context,
    uriString: String,
    fileName: String,
    mimeType: String,
    targetWidthPx: Int = 220,
  ): Bitmap? {
    val safeW = targetWidthPx.coerceIn(96, 480)
    val cacheKey = "$uriString@$safeW"
    coverCache.get(cacheKey)?.let { return it }
    return withContext(Dispatchers.IO) {
      coverSemaphore.withPermit {
        coverCache.get(cacheKey)?.let { return@withPermit it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withPermit null
        val bmp =
          when (BookReaderFormat.detect(fileName, mimeType)) {
            BookReaderFormat.PDF ->
              PdfDocumentSource.open(context, uri)?.use { it.renderPage(0, safeW, autoCrop = false) }
            BookReaderFormat.CBZ ->
              CbzComicSource.open(context, uri)?.use { it.decodePage(0, safeW, autoCrop = false) }
            BookReaderFormat.EPUB -> extractEpubCover(context, uri, safeW)
            BookReaderFormat.FB2 -> extractFb2Cover(context, uri, safeW)
            else -> null
          }
        if (bmp != null) {
          coverCache.put(cacheKey, bmp)
        }
        bmp
      }
    }
  }

  private fun extractEpubCover(context: Context, uri: Uri, targetWidthPx: Int): Bitmap? =
    runCatching {
      val tmp = copyUriToTempFile(context, uri, "epub_cov") ?: return@runCatching null
      try {
        ZipFile(tmp).use { zip ->
          val imageEntries =
            zip.entries().asSequence()
              .filter { !it.isDirectory }
              .filter { CbzComicSource.isValidArchiveImagePath(it.name) }
              .toList()
          val coverEntry =
            imageEntries.firstOrNull { it.name.lowercase(Locale.ROOT).contains("cover") }
              ?: imageEntries.firstOrNull()
              ?: return@use null
          val bytes =
            zip.getInputStream(coverEntry).use { readBytesCapped(it, CbzComicSource.MAX_IMAGE_ENTRY_BYTES) }
              ?: return@use null
          decodeSampledBitmap(bytes, targetWidthPx)
        }
      } finally {
        tmp.delete()
      }
    }.getOrNull()

  private fun extractFb2Cover(context: Context, uri: Uri, targetWidthPx: Int): Bitmap? =
    runCatching {
      val coverBase64 =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val parser = Xml.newPullParser()
          parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
          parser.setInput(stream, null)
          var targetCoverId: String? = null
          var fallbackBinary: String? = null
          var inCoverPage = false
          var event = parser.eventType
          while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
              XmlPullParser.START_TAG -> {
                val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                when (tag) {
                  "coverpage" -> inCoverPage = true
                  "image" ->
                    if (inCoverPage && targetCoverId == null) {
                      for (i in 0 until parser.attributeCount) {
                        val attrName = parser.getAttributeName(i).orEmpty().lowercase(Locale.ROOT)
                        if (attrName.endsWith("href")) {
                          targetCoverId = parser.getAttributeValue(i).orEmpty().removePrefix("#").takeIf { it.isNotBlank() }
                        }
                      }
                    }
                  "binary" -> {
                    val id = parser.getAttributeValue(null, "id").orEmpty()
                    val ctype = parser.getAttributeValue(null, "content-type").orEmpty().lowercase(Locale.ROOT)
                    if (targetCoverId != null && id.equals(targetCoverId, ignoreCase = true)) {
                      return@use readBoundedElementText(parser, maxChars = 8_000_000)
                    }
                    if (fallbackBinary == null && ctype.startsWith("image/") && id.contains("cover", ignoreCase = true)) {
                      fallbackBinary = readBoundedElementText(parser, maxChars = 8_000_000)
                    } else if (fallbackBinary == null && ctype.startsWith("image/")) {
                      fallbackBinary = readBoundedElementText(parser, maxChars = 8_000_000)
                    }
                  }
                }
              }
              XmlPullParser.END_TAG -> {
                if (parser.name.orEmpty().equals("coverpage", ignoreCase = true)) {
                  inCoverPage = false
                }
              }
            }
            event = parser.next()
          }
          fallbackBinary
        } ?: return@runCatching null
      val cleaned = coverBase64.replace("\\s+".toRegex(), "")
      if (cleaned.length > 8_000_000) return@runCatching null
      val bytes = Base64.decode(cleaned, Base64.DEFAULT)
      decodeSampledBitmap(bytes, targetWidthPx)
    }.getOrNull()

  private fun readBoundedElementText(parser: XmlPullParser, maxChars: Int): String? {
    val sb = StringBuilder()
    var exceeded = false
    var event = parser.next()
    while (event != XmlPullParser.END_TAG && event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
        if (!exceeded) {
          val chunk = parser.text.orEmpty()
          if (sb.length + chunk.length > maxChars) {
            exceeded = true
            sb.setLength(0)
          } else {
            sb.append(chunk)
          }
        }
      }
      event = parser.next()
    }
    return if (exceeded) null else sb.toString()
  }
}

internal object TextBookParser {
  private const val DEFAULT_CHARS_PER_PAGE = 1_450
  private const val MAX_CHAPTER_BYTES = 4 * 1024 * 1024
  private const val MAX_TXT_BYTES = 16 * 1024 * 1024

  suspend fun parseBook(
    context: Context,
    uri: Uri,
    fileName: String,
    mimeType: String,
  ): ParsedTextBook? =
    withContext(Dispatchers.IO) {
      when (BookReaderFormat.detect(fileName, mimeType)) {
        BookReaderFormat.EPUB -> parseEpub(context, uri, fileName)
        BookReaderFormat.FB2 -> parseFb2(context, uri, fileName)
        BookReaderFormat.TXT -> parseTxt(context, uri, fileName)
        else -> null
      }
    }

  private fun parseEpub(context: Context, uri: Uri, fallbackTitle: String): ParsedTextBook? =
    runCatching {
      val tmp = copyUriToTempFile(context, uri, "epub") ?: return@runCatching null
      try {
        ZipFile(tmp).use { zip ->
          val containerXml =
            zip.getEntry("META-INF/container.xml")?.let {
              zip.getInputStream(it).use { s -> readBytesCapped(s, 512 * 1024)?.let(::decodeTextWithDeclaredCharset) }
            }
          val opfPath =
            containerXml?.let {
              Regex("""full-path\s*=\s*"([^"]+)"|full-path\s*=\s*'([^']+)'""", RegexOption.IGNORE_CASE)
                .find(it)?.let { m -> m.groupValues[1].ifEmpty { m.groupValues[2] } }
            }
              ?: zip.entries().asSequence().map { it.name }.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
          val opfDir = opfPath?.substringBeforeLast('/', "")?.let { if (it.isEmpty()) "" else "$it/" }.orEmpty()
          val opfText =
            opfPath?.let { path ->
              zip.getEntry(path)?.let {
                zip.getInputStream(it).use { s -> readBytesCapped(s, 2 * 1024 * 1024)?.let(::decodeTextWithDeclaredCharset) }
              }
            }.orEmpty()

          val title =
            Regex("""<dc:title\b[^>]*>([\s\S]*?)</dc:title>""", RegexOption.IGNORE_CASE)
              .find(opfText)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.takeIf { it.isNotBlank() }
              ?: fallbackTitle.substringBeforeLast('.')
          val author =
            Regex("""<dc:creator\b[^>]*>([\s\S]*?)</dc:creator>""", RegexOption.IGNORE_CASE)
              .find(opfText)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()

          val manifest = LinkedHashMap<String, String>()
          Regex("""<item\b([^>]+)/?>""", RegexOption.IGNORE_CASE).findAll(opfText).forEach { match ->
            val attrs = match.groupValues[1]
            val id = extractXmlAttr(attrs, "id")
            val href = extractXmlAttr(attrs, "href")
            if (id != null && href != null) {
              val rawPath = href.substringBefore('#')
              manifest[id] = safeUriDecode(rawPath)
            }
          }

          val spinePaths =
            Regex("""<itemref\b([^>]+)/?>""", RegexOption.IGNORE_CASE)
              .findAll(opfText)
              .mapNotNull { extractXmlAttr(it.groupValues[1], "idref") }
              .mapNotNull { manifest[it]?.let { href -> resolveZipPath(opfDir, href) } }
              .filter { zip.getEntry(it) != null }
              .toList()
              .ifEmpty {
                zip.entries().asSequence()
                  .filter { !it.isDirectory }
                  .map { it.name }
                  .filter {
                    val lower = it.lowercase(Locale.ROOT)
                    !lower.startsWith("__macosx/") &&
                      (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm"))
                  }
                  .sortedWith(NaturalOrderComparator)
                  .toList()
              }

          val chapters =
            spinePaths.mapIndexedNotNull { idx, path ->
              val html =
                zip.getEntry(path)?.let {
                  zip.getInputStream(it).use { s -> readBytesCapped(s, MAX_CHAPTER_BYTES)?.let(::decodeTextWithDeclaredCharset) }
                } ?: return@mapIndexedNotNull null
              val bodyMatch =
                Regex("""<body\b[^>]*>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) ?: html
              val heading =
                Regex("""<(h[1-3])\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
                  .find(bodyMatch)?.groupValues?.get(2)?.let(::stripHtmlAndDecode)?.take(80)?.takeIf { it.isNotBlank() }
                  ?: "Chapter ${idx + 1}"
              val cleanText = stripHtmlAndDecode(bodyMatch)
              if (cleanText.isBlank()) null else (heading to cleanText)
            }

          if (chapters.isEmpty()) return@use null
          paginateChapters(title, author, chapters)
        }
      } finally {
        tmp.delete()
      }
    }.getOrNull()

  private fun parseFb2(context: Context, uri: Uri, fallbackTitle: String): ParsedTextBook? =
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        parseFb2Stream(stream, fallbackTitle)
      }
    }.getOrNull()

  /**
   * Streaming FB2 parser via [XmlPullParser] — skips `<binary>` base64 payloads completely
   * (zero OOM even on 100+ MB illustrated FB2 files) and handles nested `<section>` tags properly.
   */
  private fun parseFb2Stream(stream: InputStream, fallbackTitle: String): ParsedTextBook? {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(stream, null)

    var title = ""
    var firstName = ""
    var lastName = ""
    var inTitleInfo = false
    var inBody = false
    var inBinary = false
    var inSectionTitle = false
    var inTag = ""

    val sectionDepth = ArrayDeque<StringBuilder>()
    val sectionTitles = ArrayDeque<StringBuilder>()
    val chapters = mutableListOf<Pair<String, String>>()
    val orphanBody = StringBuilder()

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
          when (tag) {
            "binary" -> inBinary = true
            "title-info" -> inTitleInfo = true
            "body" -> if (!inBody) inBody = true
            "section" -> {
              if (inBody) {
                sectionDepth.addLast(StringBuilder())
                sectionTitles.addLast(StringBuilder())
              }
            }
            "title" -> if (inBody && sectionDepth.isNotEmpty()) inSectionTitle = true
            "p", "v", "subtitle", "text-author", "epigraph" -> inTag = tag
            "book-title", "first-name", "last-name" -> if (inTitleInfo) inTag = tag
            "empty-line" -> if (inBody && !inSectionTitle) {
              (sectionDepth.lastOrNull() ?: orphanBody).append("\n\n")
            }
          }
        }
        XmlPullParser.TEXT -> {
          if (!inBinary) {
            val txt = parser.text.orEmpty()
            if (inTitleInfo) {
              when (inTag) {
                "book-title" -> title += txt
                "first-name" -> firstName += txt
                "last-name" -> lastName += txt
              }
            } else if (inBody) {
              if (inSectionTitle) {
                sectionTitles.lastOrNull()?.append(txt)
              } else {
                (sectionDepth.lastOrNull() ?: orphanBody).append(txt)
              }
            }
          }
        }
        XmlPullParser.END_TAG -> {
          val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
          when (tag) {
            "binary" -> inBinary = false
            "title-info" -> inTitleInfo = false
            "title" -> inSectionTitle = false
            "p", "v", "subtitle", "text-author", "epigraph" -> {
              if (inBody && !inSectionTitle) {
                (sectionDepth.lastOrNull() ?: orphanBody).append("\n\n")
              } else if (inSectionTitle) {
                sectionTitles.lastOrNull()?.append(' ')
              }
              inTag = ""
            }
            "book-title", "first-name", "last-name" -> inTag = ""
            "section" -> {
              if (inBody && sectionDepth.isNotEmpty()) {
                val secBody = sectionDepth.removeLast().toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
                val secTitle =
                  sectionTitles.removeLast().toString().replace(Regex("""\s+"""), " ").trim()
                    .take(80)
                    .ifBlank { "Section ${chapters.size + 1}" }
                if (secBody.isNotBlank()) {
                  chapters += secTitle to secBody
                }
              }
            }
            "body" -> if (inBody) inBody = false
          }
        }
      }
      event = parser.next()
    }

    val cleanTitle = title.trim().ifBlank { fallbackTitle.substringBeforeLast('.') }
    val author = listOf(firstName.trim(), lastName.trim()).filter { it.isNotBlank() }.joinToString(" ")
    if (chapters.isEmpty()) {
      val fallbackText = orphanBody.toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
      if (fallbackText.isBlank()) return null
      chapters += cleanTitle to fallbackText
    }
    return paginateChapters(cleanTitle, author, chapters)
  }

  /**
   * Pure-Kotlin fallback parser used by JVM unit tests where Android's `Xml.newPullParser()`
   * is unavailable. Handles nested `<section>` tags via depth tracking.
   */
  internal fun parseFb2Text(xml: String, fallbackTitle: String): ParsedTextBook? {
    val title =
      Regex("""<book-title\b[^>]*>([\s\S]*?)</book-title>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.takeIf { it.isNotBlank() }
        ?: fallbackTitle.substringBeforeLast('.')
    val firstName =
      Regex("""<first-name\b[^>]*>([\s\S]*?)</first-name>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()
    val lastName =
      Regex("""<last-name\b[^>]*>([\s\S]*?)</last-name>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()
    val author = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    val body =
      Regex("""<body(?:\s[^>]*)?>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1) ?: xml

    val sections = extractLeafSections(body)
    val chapters =
      if (sections.isNotEmpty()) {
        sections.mapIndexedNotNull { idx, sec ->
          val secTitle =
            Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
              .find(sec)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.replace('\n', ' ')?.trim()
              ?.take(80)?.takeIf { it.isNotBlank() }
              ?: "Section ${idx + 1}"
          val secBody =
            sec
              .replace(Regex("""<title\b[^>]*>[\s\S]*?</title>""", RegexOption.IGNORE_CASE), "")
              .let(::stripHtmlAndDecode)
          if (secBody.isBlank()) null else (secTitle to secBody)
        }
      } else {
        val text = stripHtmlAndDecode(body)
        if (text.isBlank()) emptyList() else listOf(title to text)
      }

    if (chapters.isEmpty()) return null
    return paginateChapters(title, author, chapters)
  }

  private fun extractLeafSections(body: String): List<String> {
    val result = mutableListOf<String>()
    val tokenRegex = Regex("""<(/?)section\b[^>]*>""", RegexOption.IGNORE_CASE)
    val stack = ArrayDeque<Int>()
    val hasChild = ArrayDeque<Boolean>()
    tokenRegex.findAll(body).forEach { match ->
      val isClose = match.groupValues[1] == "/"
      if (!isClose) {
        if (hasChild.isNotEmpty()) {
          hasChild.removeLast()
          hasChild.addLast(true)
        }
        stack.addLast(match.range.last + 1)
        hasChild.addLast(false)
      } else if (stack.isNotEmpty()) {
        val contentStart = stack.removeLast()
        val hadChild = hasChild.removeLast()
        if (!hadChild) {
          result += body.substring(contentStart, match.range.first)
        }
      }
    }
    return result
  }

  private fun parseTxt(context: Context, uri: Uri, fallbackTitle: String): ParsedTextBook? =
    runCatching {
      val raw = context.contentResolver.openInputStream(uri)?.use { readBytesCapped(it, MAX_TXT_BYTES) } ?: return@runCatching null
      val text = decodeTextWithDeclaredCharset(raw)
      parsePlainText(text, fallbackTitle)
    }.getOrNull()

  internal fun parsePlainText(rawText: String, fallbackTitle: String): ParsedTextBook? {
    val clean = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
    if (clean.isEmpty()) return null
    // Require explicit heading markers (number/Roman numeral or standalone prologue/epilogue)
    // so ordinary sentences like "Part of..." or "Том сказал..." are not split into chapters.
    val chapterHeadingRegex =
      Regex(
        """^(?:(?:chapter|part|глава|часть|том|act)\s+(?:\d+|[ivxlcdm]+)\b.{0,60}|(?:prologue|epilogue|пролог|эпилог)\s*[:.—\-]?\s*.{0,40})$""",
        RegexOption.IGNORE_CASE,
      )
    val chapters = mutableListOf<Pair<String, String>>()
    var currentTitle = fallbackTitle.substringBeforeLast('.')
    val currentBuf = StringBuilder()

    clean.lineSequence().forEach { line ->
      val trimmed = line.trim()
      if (trimmed.isNotEmpty() && trimmed.length <= 72 && chapterHeadingRegex.matches(trimmed)) {
        if (currentBuf.isNotBlank()) {
          chapters += currentTitle to currentBuf.toString().trim()
          currentBuf.setLength(0)
        }
        currentTitle = trimmed
      } else {
        currentBuf.append(line).append('\n')
      }
    }
    if (currentBuf.isNotBlank()) {
      chapters += currentTitle to currentBuf.toString().trim()
    }
    return paginateChapters(
      fallbackTitle.substringBeforeLast('.'),
      "",
      chapters.ifEmpty { listOf(currentTitle to clean) },
    )
  }

  internal fun paginateChapters(
    title: String,
    author: String,
    chapters: List<Pair<String, String>>,
    charsPerPage: Int = DEFAULT_CHARS_PER_PAGE,
  ): ParsedTextBook {
    val pages = mutableListOf<TextBookPage>()
    val toc = mutableListOf<BookTocEntry>()
    chapters.forEach { (chTitle, chText) ->
      val startIdx = pages.size
      toc += BookTocEntry(title = chTitle, pageIndex = startIdx)
      val paragraphs = chText.split(Regex("""\n{2,}""")).map { it.trim() }.filter { it.isNotEmpty() }
      val buf = StringBuilder()
      paragraphs.forEach { p ->
        if (buf.isNotEmpty() && buf.length + p.length + 2 > charsPerPage) {
          pages += TextBookPage(chapterTitle = chTitle, text = buf.toString().trim())
          buf.setLength(0)
        }
        if (p.length > charsPerPage * 2) {
          var pos = 0
          while (pos < p.length) {
            var end = (pos + charsPerPage).coerceAtMost(p.length)
            if (end < p.length) {
              val spaceCut = p.lastIndexOf(' ', end).takeIf { it > pos + 200 }
              end = spaceCut ?: end
              // Avoid splitting UTF-16 surrogate pairs.
              if (end in (pos + 1) until p.length && Character.isHighSurrogate(p[end - 1])) {
                end--
              }
            }
            pages += TextBookPage(chapterTitle = chTitle, text = p.substring(pos, end).trim())
            pos = end
          }
        } else {
          if (buf.isNotEmpty()) buf.append("\n\n")
          buf.append(p)
        }
      }
      if (buf.isNotEmpty()) {
        pages += TextBookPage(chapterTitle = chTitle, text = buf.toString().trim())
      }
    }
    if (pages.isEmpty()) {
      pages += TextBookPage(chapterTitle = title, text = "")
    }
    return ParsedTextBook(title = title, author = author, pages = pages, toc = toc)
  }

  internal fun stripHtmlAndDecode(html: String): String {
    var s = html
    s = s.replace(Regex("""<!--[\s\S]*?-->"""), "")
    s = s.replace(Regex("""<(script|style|head)\b[^>]*/>""", RegexOption.IGNORE_CASE), "")
    s = s.replace(Regex("""<(script|style|head)\b[^>]*>[\s\S]*?</\1\s*>""", RegexOption.IGNORE_CASE), "")
    s = s.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
    s = s.replace(Regex("""</(p|div|h[1-6]|li|section|v|subtitle|epigraph|cite|blockquote|tr)>""", RegexOption.IGNORE_CASE), "\n\n")
    s = s.replace(Regex("""<[^>]+>"""), "")
    s = decodeEntitiesSinglePass(s)
    return s
      .replace("\r\n", "\n")
      .replace("\r", "\n")
      .replace(Regex("""[ \t]+\n"""), "\n")
      .replace(Regex("""\n{3,}"""), "\n\n")
      .trim()
  }

  private val ENTITY_REGEX = Regex("""&(?:#(\d+)|#x([0-9a-fA-F]+)|(nbsp|amp|lt|gt|quot|apos|laquo|raquo|mdash|ndash|hellip));""")

  private fun decodeEntitiesSinglePass(input: String): String =
    ENTITY_REGEX.replace(input) { m ->
      val dec = m.groupValues[1]
      val hex = m.groupValues[2]
      val named = m.groupValues[3]
      when {
        dec.isNotEmpty() -> {
          val cp = dec.toIntOrNull()
          if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }
        hex.isNotEmpty() -> {
          val cp = hex.toIntOrNull(16)
          if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }
        else ->
          when (named) {
            "nbsp" -> " "
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "laquo" -> "«"
            "raquo" -> "»"
            "mdash" -> "—"
            "ndash" -> "–"
            "hellip" -> "…"
            else -> m.value
          }
      }
    }

  internal fun decodeTextWithDeclaredCharset(bytes: ByteArray): String {
    if (bytes.size >= 4) {
      if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() && bytes[2] == 0x00.toByte() && bytes[3] == 0x00.toByte()) {
        return runCatching { String(bytes, 4, bytes.size - 4, Charset.forName("UTF-32LE")) }.getOrDefault("")
      }
      if (bytes[0] == 0x00.toByte() && bytes[1] == 0x00.toByte() && bytes[2] == 0xFE.toByte() && bytes[3] == 0xFF.toByte()) {
        return runCatching { String(bytes, 4, bytes.size - 4, Charset.forName("UTF-32BE")) }.getOrDefault("")
      }
    }
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
      return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2) {
      if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
      }
      if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
      }
    }
    val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.ISO_8859_1)
    val xmlEnc =
      Regex("""<\?xml[^>]*encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
    val metaEnc =
      Regex("""<meta[^>]*charset\s*=\s*["']?([a-zA-Z0-9_\-]+)""", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
    val declared = xmlEnc ?: metaEnc
    if (!declared.isNullOrBlank()) {
      runCatching { return String(bytes, Charset.forName(declared)) }
    }
    val utf8 = String(bytes, Charsets.UTF_8)
    val replacementCount = utf8.count { it == '\uFFFD' }
    return if (replacementCount > 2 && bytes.isNotEmpty()) {
      runCatching { String(bytes, Charset.forName("windows-1251")) }.getOrDefault(utf8)
    } else {
      utf8
    }
  }

  private fun extractXmlAttr(attrs: String, name: String): String? {
    val m = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE).find(attrs) ?: return null
    return m.groupValues[1].ifEmpty { m.groupValues[2] }.replace("&amp;", "&")
  }

  private fun safeUriDecode(value: String): String =
    runCatching { Uri.decode(value) }.getOrDefault(value)

  private fun resolveZipPath(baseDir: String, href: String): String {
    val isRootAbsolute = href.startsWith("/")
    val combined = if (isRootAbsolute) href.trimStart('/') else baseDir + href
    val parts = combined.split('/')
    val out = ArrayDeque<String>()
    parts.forEach { part ->
      when {
        part.isEmpty() || part == "." -> Unit
        part == ".." -> if (out.isNotEmpty()) out.removeLast()
        else -> out.addLast(part)
      }
    }
    return out.joinToString("/")
  }
}

private fun readBytesCapped(input: InputStream, maxBytes: Int): ByteArray? {
  val buf = ByteArrayOutputStream()
  val chunk = ByteArray(16 * 1024)
  var total = 0
  while (true) {
    val read = input.read(chunk)
    if (read <= 0) break
    total += read
    if (total > maxBytes) return null
    buf.write(chunk, 0, read)
  }
  return buf.toByteArray()
}

private fun copyUriToTempFile(context: Context, uri: Uri, ext: String): File? {
  val dir = File(context.cacheDir, "reader_tmp").apply { mkdirs() }
  val outFile = File(dir, "doc_${System.nanoTime()}.$ext")
  return try {
    val copied =
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output -> input.copyTo(output) }
        true
      } ?: false
    if (!copied) {
      outFile.delete()
      null
    } else {
      outFile
    }
  } catch (_: Throwable) {
    outFile.delete()
    null
  }
}

private fun decodeSampledBitmap(bytes: ByteArray, targetWidthPx: Int): Bitmap? {
  val safeW = targetWidthPx.coerceIn(96, 2000)
  val maxH = 3600
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
  if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
  var sample = 1
  while ((bounds.outWidth / (sample * 2) >= safeW) || (bounds.outHeight / sample > maxH)) {
    sample *= 2
    if (sample >= 64) break
  }
  return try {
    val opts =
      BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = if (bounds.outMimeType == "image/png") Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
      }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
  } catch (_: OutOfMemoryError) {
    null
  }
}

private fun cropWhiteMargins(source: Bitmap): Bitmap {
  if (source.width <= 8 || source.height <= 8) return source
  val sw = 120
  val sh = ((source.height.toFloat() / max(1, source.width)) * sw).toInt().coerceIn(40, 220)
  val thumb = Bitmap.createScaledBitmap(source, sw, sh, false)
  val pixels = IntArray(sw * sh)
  thumb.getPixels(pixels, 0, sw, 0, 0, sw, sh)
  if (thumb !== source) thumb.recycle()
  val bounds = BookShelfHelper.nextCropBounds(pixels, sw, sh) ?: return source
  val left = (bounds[0] * source.width / sw).coerceIn(0, source.width - 1)
  val top = (bounds[1] * source.height / sh).coerceIn(0, source.height - 1)
  val right = (bounds[2] * source.width / sw).coerceIn(left + 1, source.width)
  val bottom = (bounds[3] * source.height / sh).coerceIn(top + 1, source.height)
  val cropped = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
  if (cropped !== source) source.recycle()
  return cropped
}

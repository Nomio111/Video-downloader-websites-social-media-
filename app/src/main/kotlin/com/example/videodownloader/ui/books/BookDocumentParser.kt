package com.example.videodownloader.ui.books

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-dependency document backends using only Android platform & JDK APIs:
 * - PDF via [PdfRenderer]
 * - Manga/comics (CBZ) via [ZipFile] + [BitmapFactory]
 * - Reflowable books (EPUB, FB2, TXT) via pure-Kotlin ZIP/XML/HTML parsing
 */
internal class PdfDocumentSource private constructor(
  private val pfd: ParcelFileDescriptor,
  private val renderer: PdfRenderer,
  private val tempCopy: File?,
) : Closeable {
  private val lock = Any()
  val pageCount: Int get() = renderer.pageCount

  fun renderPage(
    pageIndex: Int,
    targetWidthPx: Int,
    autoCrop: Boolean,
  ): Bitmap? =
    synchronized(lock) {
      if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
      renderer.openPage(pageIndex).use { page ->
        val safeTargetW = targetWidthPx.coerceIn(360, 2400)
        val scale = safeTargetW.toFloat() / max(1, page.width).toFloat()
        val width = safeTargetW
        val height = (page.height * scale).toInt().coerceIn(200, 3600)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        if (autoCrop) cropWhiteMargins(bitmap) else bitmap
      }
    }

  override fun close() {
    synchronized(lock) {
      runCatching { renderer.close() }
      runCatching { pfd.close() }
      runCatching { tempCopy?.delete() }
    }
  }

  companion object {
    fun open(context: Context, uri: Uri): PdfDocumentSource? =
      runCatching {
        val directPfd = context.contentResolver.openFileDescriptor(uri, "r")
        if (directPfd != null) {
          try {
            val renderer = PdfRenderer(directPfd)
            return@runCatching PdfDocumentSource(directPfd, renderer, null)
          } catch (_: Throwable) {
            runCatching { directPfd.close() }
          }
        }
        val tmp = copyUriToTempFile(context, uri, "pdf") ?: return@runCatching null
        val tmpPfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(tmpPfd)
        PdfDocumentSource(tmpPfd, renderer, tmp)
      }.getOrNull()
  }
}

internal class CbzComicSource private constructor(
  private val zipFile: ZipFile,
  private val tempCopy: File?,
  val pageEntryNames: List<String>,
) : Closeable {
  private val lock = Any()
  val pageCount: Int get() = pageEntryNames.size

  fun decodePage(
    pageIndex: Int,
    targetWidthPx: Int,
    autoCrop: Boolean,
  ): Bitmap? =
    synchronized(lock) {
      val name = pageEntryNames.getOrNull(pageIndex) ?: return null
      val entry = zipFile.getEntry(name) ?: return null
      val bytes = zipFile.getInputStream(entry).use { it.readBytes() }
      val bitmap = decodeSampledBitmap(bytes, targetWidthPx.coerceIn(360, 2400)) ?: return null
      if (autoCrop) cropWhiteMargins(bitmap) else bitmap
    }

  override fun close() {
    synchronized(lock) {
      runCatching { zipFile.close() }
      runCatching { tempCopy?.delete() }
    }
  }

  companion object {
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")

    fun open(context: Context, uri: Uri): CbzComicSource? =
      runCatching {
        val tmp = copyUriToTempFile(context, uri, "cbz") ?: return@runCatching null
        val zip = ZipFile(tmp)
        val entries =
          zip.entries().asSequence()
            .filter { !it.isDirectory }
            .map { it.name }
            .filter { name ->
              val lower = name.lowercase(Locale.ROOT)
              val base = lower.substringAfterLast('/')
              !lower.startsWith("__macosx/") &&
                !base.startsWith(".") &&
                base.substringAfterLast('.', "") in IMAGE_EXTS
            }
            .sortedWith(NaturalOrderComparator)
            .toList()
        if (entries.isEmpty()) {
          zip.close()
          tmp.delete()
          return@runCatching null
        }
        CbzComicSource(zip, tmp, entries)
      }.getOrNull()
  }
}

internal object BookCoverExtractor {
  suspend fun extractThumbnail(
    context: Context,
    uriString: String,
    fileName: String,
    mimeType: String,
    targetWidthPx: Int = 220,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
      when (BookReaderFormat.detect(fileName, mimeType)) {
        BookReaderFormat.PDF ->
          PdfDocumentSource.open(context, uri)?.use { it.renderPage(0, targetWidthPx, autoCrop = false) }
        BookReaderFormat.CBZ ->
          CbzComicSource.open(context, uri)?.use { it.decodePage(0, targetWidthPx, autoCrop = false) }
        BookReaderFormat.EPUB -> extractEpubCover(context, uri, targetWidthPx)
        BookReaderFormat.FB2 -> extractFb2Cover(context, uri, targetWidthPx)
        else -> null
      }
    }

  private fun extractEpubCover(context: Context, uri: Uri, targetWidthPx: Int): Bitmap? =
    runCatching {
      val tmp = copyUriToTempFile(context, uri, "epub_cov") ?: return@runCatching null
      try {
        ZipFile(tmp).use { zip ->
          val coverEntry =
            zip.entries().asSequence()
              .filter { !it.isDirectory }
              .firstOrNull { entry ->
                val lower = entry.name.lowercase(Locale.ROOT)
                (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) &&
                  lower.contains("cover")
              }
              ?: zip.entries().asSequence()
                .filter { !it.isDirectory }
                .firstOrNull { entry ->
                  val lower = entry.name.lowercase(Locale.ROOT)
                  lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
                }
              ?: return@use null
          val bytes = zip.getInputStream(coverEntry).use { it.readBytes() }
          decodeSampledBitmap(bytes, targetWidthPx)
        }
      } finally {
        tmp.delete()
      }
    }.getOrNull()

  private fun extractFb2Cover(context: Context, uri: Uri, targetWidthPx: Int): Bitmap? =
    runCatching {
      val raw =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val buf = ByteArrayOutputStream()
          val chunk = ByteArray(16 * 1024)
          var total = 0
          while (total < 1_500_000) {
            val read = stream.read(chunk)
            if (read <= 0) break
            buf.write(chunk, 0, read)
            total += read
          }
          buf.toByteArray()
        } ?: return@runCatching null
      val text = TextBookParser.decodeTextWithDeclaredCharset(raw)
      val binMatch =
        Regex("""<binary[^>]*id\s*=\s*["'][^"']*cover[^"']*["'][^>]*>([\s\S]*?)</binary>""", RegexOption.IGNORE_CASE)
          .find(text)
          ?: Regex("""<binary[^>]*content-type\s*=\s*["']image/[^"']+["'][^>]*>([\s\S]*?)</binary>""", RegexOption.IGNORE_CASE)
            .find(text)
          ?: return@runCatching null
      val b64 = binMatch.groupValues[1].replace("\\s+".toRegex(), "")
      val bytes = Base64.decode(b64, Base64.DEFAULT)
      decodeSampledBitmap(bytes, targetWidthPx)
    }.getOrNull()
}

internal object TextBookParser {
  private const val DEFAULT_CHARS_PER_PAGE = 1_450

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
              zip.getInputStream(it).use { s -> s.readBytes().toString(Charsets.UTF_8) }
            }
          val opfPath =
            containerXml?.let {
              Regex("""full-path\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)
            }
              ?: zip.entries().asSequence().map { it.name }.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
          val opfDir = opfPath?.substringBeforeLast('/', "")?.let { if (it.isEmpty()) "" else "$it/" }.orEmpty()
          val opfText =
            opfPath?.let { path ->
              zip.getEntry(path)?.let { zip.getInputStream(it).use { s -> s.readBytes().toString(Charsets.UTF_8) } }
            }.orEmpty()

          val title =
            Regex("""<dc:title[^>]*>([\s\S]*?)</dc:title>""", RegexOption.IGNORE_CASE)
              .find(opfText)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.takeIf { it.isNotBlank() }
              ?: fallbackTitle.substringBeforeLast('.')
          val author =
            Regex("""<dc:creator[^>]*>([\s\S]*?)</dc:creator>""", RegexOption.IGNORE_CASE)
              .find(opfText)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()

          val manifest = LinkedHashMap<String, String>()
          Regex("""<item\b([^>]+)/?>""", RegexOption.IGNORE_CASE).findAll(opfText).forEach { match ->
            val attrs = match.groupValues[1]
            val id = Regex("""\bid\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
            val href = Regex("""\bhref\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
            if (id != null && href != null) {
              manifest[id] = Uri.decode(href).substringBefore('#')
            }
          }

          val spinePaths =
            Regex("""<itemref\b[^>]*\bidref\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
              .findAll(opfText)
              .mapNotNull { manifest[it.groupValues[1]]?.let { href -> resolveZipPath(opfDir, href) } }
              .filter { zip.getEntry(it) != null }
              .toList()
              .ifEmpty {
                zip.entries().asSequence()
                  .filter { !it.isDirectory }
                  .map { it.name }
                  .filter {
                    val lower = it.lowercase(Locale.ROOT)
                    lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")
                  }
                  .sortedWith(NaturalOrderComparator)
                  .toList()
              }

          val chapters =
            spinePaths.mapIndexedNotNull { idx, path ->
              val html =
                zip.getEntry(path)?.let {
                  decodeTextWithDeclaredCharset(zip.getInputStream(it).use { s -> s.readBytes() })
                } ?: return@mapIndexedNotNull null
              val bodyMatch =
                Regex("""<body[^>]*>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) ?: html
              val heading =
                Regex("""<h[1-3][^>]*>([\s\S]*?)</h[1-3]>""", RegexOption.IGNORE_CASE)
                  .find(bodyMatch)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.take(80)?.takeIf { it.isNotBlank() }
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
      val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
      val xml = decodeTextWithDeclaredCharset(raw)
      parseFb2Text(xml, fallbackTitle)
    }.getOrNull()

  internal fun parseFb2Text(xml: String, fallbackTitle: String): ParsedTextBook? {
    val title =
      Regex("""<book-title[^>]*>([\s\S]*?)</book-title>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.takeIf { it.isNotBlank() }
        ?: fallbackTitle.substringBeforeLast('.')
    val firstName =
      Regex("""<first-name[^>]*>([\s\S]*?)</first-name>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()
    val lastName =
      Regex("""<last-name[^>]*>([\s\S]*?)</last-name>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1)?.let(::stripHtmlAndDecode).orEmpty()
    val author = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    val body =
      Regex("""<body(?:\s[^>]*)?>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE)
        .find(xml)?.groupValues?.get(1) ?: xml

    val sections =
      Regex("""<section[^>]*>([\s\S]*?)</section>""", RegexOption.IGNORE_CASE)
        .findAll(body)
        .toList()

    val chapters =
      if (sections.isNotEmpty()) {
        sections.mapIndexedNotNull { idx, match ->
          val sec = match.groupValues[1]
          val secTitle =
            Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
              .find(sec)?.groupValues?.get(1)?.let(::stripHtmlAndDecode)?.replace('\n', ' ')?.trim()
              ?.take(80)?.takeIf { it.isNotBlank() }
              ?: "Section ${idx + 1}"
          val secBody =
            sec
              .replace(Regex("""<title[^>]*>[\s\S]*?</title>""", RegexOption.IGNORE_CASE), "")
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

  private fun parseTxt(context: Context, uri: Uri, fallbackTitle: String): ParsedTextBook? =
    runCatching {
      val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
      val text = TextBookParser.decodeTextWithDeclaredCharset(raw)
      parsePlainText(text, fallbackTitle)
    }.getOrNull()

  internal fun parsePlainText(rawText: String, fallbackTitle: String): ParsedTextBook? {
    val clean = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
    if (clean.isEmpty()) return null
    val chapterHeadingRegex =
      Regex("""^(?:chapter|part|глава|часть|пролог|эпилог|том|act)\b.{0,70}$""", RegexOption.IGNORE_CASE)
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
    return paginateChapters(fallbackTitle.substringBeforeLast('.'), "", chapters.ifEmpty { listOf(currentTitle to clean) })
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
            val end = (pos + charsPerPage).coerceAtMost(p.length)
            val cut = if (end < p.length) p.lastIndexOf(' ', end).takeIf { it > pos + 200 } ?: end else end
            pages += TextBookPage(chapterTitle = chTitle, text = p.substring(pos, cut).trim())
            pos = cut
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
    s = s.replace(Regex("""<(script|style|head)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), "")
    s = s.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
    s = s.replace(Regex("""</(p|div|h[1-6]|li|section|v|subtitle|epigraph|cite|blockquote|tr)>""", RegexOption.IGNORE_CASE), "\n\n")
    s = s.replace(Regex("""<[^>]+>"""), "")
    s = decodeEntities(s)
    return s
      .replace("\r\n", "\n")
      .replace("\r", "\n")
      .replace(Regex("""[ \t]+\n"""), "\n")
      .replace(Regex("""\n{3,}"""), "\n\n")
      .trim()
  }

  private fun decodeEntities(input: String): String =
    input
      .replace("&nbsp;", " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&apos;", "'")
      .replace("&laquo;", "«")
      .replace("&raquo;", "»")
      .replace("&mdash;", "—")
      .replace("&ndash;", "–")
      .replace("&hellip;", "…")
      .replace(Regex("""&#(\d+);""")) { m ->
        m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
      }
      .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
        m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
      }

  internal fun decodeTextWithDeclaredCharset(bytes: ByteArray): String {
    if (bytes.size >= 3 &&
      bytes[0] == 0xEF.toByte() &&
      bytes[1] == 0xBB.toByte() &&
      bytes[2] == 0xBF.toByte()
    ) {
      return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.ISO_8859_1)
    val encMatch =
      Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
    if (!encMatch.isNullOrBlank()) {
      runCatching { return String(bytes, Charset.forName(encMatch)) }
    }
    val utf8 = String(bytes, Charsets.UTF_8)
    val replacementCount = utf8.count { it == '\uFFFD' }
    return if (replacementCount > 4 && bytes.isNotEmpty()) {
      runCatching { String(bytes, Charset.forName("windows-1251")) }.getOrDefault(utf8)
    } else {
      utf8
    }
  }

  private fun resolveZipPath(baseDir: String, href: String): String {
    val cleanHref = href.trimStart('/')
    val parts = (baseDir + cleanHref).split('/')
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

private fun copyUriToTempFile(context: Context, uri: Uri, ext: String): File? =
  runCatching {
    val dir = File(context.cacheDir, "reader_tmp").apply { mkdirs() }
    val outFile = File(dir, "doc_${System.nanoTime()}.$ext")
    context.contentResolver.openInputStream(uri)?.use { input ->
      FileOutputStream(outFile).use { output -> input.copyTo(output) }
    } ?: return null
    outFile
  }.getOrNull()

private fun decodeSampledBitmap(bytes: ByteArray, targetWidthPx: Int): Bitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
  if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
  var sample = 1
  while (bounds.outWidth / (sample * 2) >= targetWidthPx) {
    sample *= 2
  }
  val opts =
    BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.RGB_565
    }
  return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun cropWhiteMargins(source: Bitmap): Bitmap {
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

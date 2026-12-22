package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class ArchiveBookFileChoice(
  val fileName: String,
  val downloadUrl: String,
  val extension: String,
)

data class MangaPageSet(
  val imageUrls: List<String>,
)

/**
 * Pure-Kotlin JSON parsers for Archive.org Texts, Open Library, Gutendex, and MangaDex public APIs
 * so all book and manga parsing is 100% unit-testable on the JVM.
 */
object BookJsonParser {
  const val ARCHIVE_BOOK_PREFIX = "archivebook://"
  const val ARCHIVE_AUDIOBOOK_PREFIX = "archiveaudio://"
  const val LIBRIVOX_PREFIX = "librivox://"
  const val MANGADEX_PREFIX = "mangadex://"
  const val MANGADEX_CHAPTER_PREFIX = "mangadexchapter://"
  const val MANGADEX_BUNDLE_PREFIX = "mangabundle://"
  const val DIRECT_BOOK_DOC_PREFIX = "bookdoc://"

  fun parseArchiveOrgBooksJson(jsonText: String): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val docs = root.obj("response")?.array("docs").orEmpty()
    return docs.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("identifier")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val title = firstTextField(obj, "title") ?: id
      val creator = allTextField(obj, "creator")
      val year =
        obj.string("year")?.trim()?.takeIf { it.isNotEmpty() }
          ?: obj.int("year")?.toString()
      val formats = obj.array("format").mapNotNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.lowercase() }
      val isComic = formats.any { it.contains("comic") || it.contains("cbz") }
      BookSearchResult(
        id = "archive_$id",
        title = title,
        author = creator,
        year = year,
        language = firstTextField(obj, "language"),
        isManga = isComic,
        hasDownloadableChapters = false,
        thumbnailUrl = "https://archive.org/services/img/$id",
        targetUrl = "$ARCHIVE_BOOK_PREFIX$id",
        webUrl = "https://archive.org/details/$id",
        sourceLabel = "Archive.org",
      )
    }
  }

  fun selectBestArchiveBookFile(
    metadataFilesJson: String,
    identifier: String,
    preferredFormat: BookFormat,
  ): ArchiveBookFileChoice? {
    val root = parseObj(metadataFilesJson) ?: return null
    val files = root.array("result")
    val candidates =
      files.mapNotNull { node ->
        val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val name = obj.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val isPrivate = obj.string("private")?.equals("true", ignoreCase = true) == true ||
          obj.bool("private") == true
        if (isPrivate) return@mapNotNull null

        val format = obj.string("format").orEmpty()
        if (
          format.contains("LCP", ignoreCase = true) ||
          format.contains("Encrypted", ignoreCase = true) ||
          name.endsWith("_lcp.epub", ignoreCase = true) ||
          name.endsWith("_meta.txt", ignoreCase = true) ||
          name.endsWith("_djvu.txt", ignoreCase = true)
        ) {
          return@mapNotNull null
        }

        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext !in setOf("epub", "pdf", "cbz", "txt", "fb2")) return@mapNotNull null
        name to ext
      }
    if (candidates.isEmpty()) return null

    val priorityOrder =
      when (preferredFormat) {
        BookFormat.EPUB -> listOf("epub", "fb2", "pdf", "cbz", "txt")
        BookFormat.FB2 -> listOf("fb2", "epub", "pdf", "cbz", "txt")
        BookFormat.PDF -> listOf("pdf", "epub", "fb2", "cbz", "txt")
        BookFormat.CBZ -> listOf("cbz", "pdf", "epub", "fb2", "txt")
      }
    val chosen =
      priorityOrder.firstNotNullOfOrNull { targetExt ->
        candidates.firstOrNull { (_, ext) -> ext == targetExt }
      } ?: candidates.first()

    val encodedPath = encodeArchiveFilePath(chosen.first)
    return ArchiveBookFileChoice(
      fileName = chosen.first,
      downloadUrl = "https://archive.org/download/$identifier/$encodedPath",
      extension = chosen.second,
    )
  }

  fun parseOpenLibraryBooksJson(jsonText: String): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val docs = root.array("docs")
    return docs.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val access = obj.string("ebook_access")?.trim().orEmpty()
      if (!access.equals("public", ignoreCase = true)) return@mapNotNull null

      val iaId =
        obj.array("ia")
          .firstNotNullOfOrNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
          ?: return@mapNotNull null
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: iaId
      val author = allTextField(obj, "author_name")
      val year = obj.int("first_publish_year")?.takeIf { it > 0 }?.toString()
      val coverId = obj.long("cover_i")?.takeIf { it > 0L }
      val key = obj.string("key")?.trim().orEmpty()
      val webUrl =
        if (key.startsWith("/")) "https://openlibrary.org$key" else "https://archive.org/details/$iaId"
      val thumbUrl =
        coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }
          ?: "https://archive.org/services/img/$iaId"

      BookSearchResult(
        id = "ol_$iaId",
        title = title,
        author = author,
        year = year,
        language = firstTextField(obj, "language"),
        isManga = false,
        hasDownloadableChapters = false,
        thumbnailUrl = thumbUrl,
        targetUrl = "$ARCHIVE_BOOK_PREFIX$iaId",
        webUrl = webUrl,
        sourceLabel = "Open Library",
      )
    }
  }

  fun parseGutendexBooksJson(jsonText: String): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val results = root.array("results")
    return results.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.long("id")?.toString() ?: return@mapNotNull null
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val authors =
        obj.array("authors").mapNotNull { aNode ->
          (aNode as? PlaylistJsonParser.JsonValue.Obj)?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
        }
      val formats = obj.obj("formats") ?: return@mapNotNull null
      val docUrl =
        findFormatUrl(formats, "application/epub+zip")
          ?: findFormatUrl(formats, "application/pdf")
          ?: findFormatUrl(formats, "text/plain")
          ?: return@mapNotNull null
      val cover = findFormatUrl(formats, "image/jpeg")
      val langs =
        obj.array("languages")
          .mapNotNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
          .joinToString(", ")
          .takeIf { it.isNotEmpty() }

      BookSearchResult(
        id = "gutenberg_$id",
        title = title,
        author = authors.joinToString(", ").takeIf { it.isNotEmpty() },
        year = null,
        language = langs,
        isManga = false,
        hasDownloadableChapters = false,
        thumbnailUrl = cover,
        targetUrl = "$DIRECT_BOOK_DOC_PREFIX$docUrl",
        webUrl = "https://www.gutenberg.org/ebooks/$id",
        sourceLabel = "Gutenberg",
      )
    }
  }

  fun parseMangaDexSearchJson(jsonText: String, queryHint: String = ""): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val data = root.array("data")
    val preferRussian = queryHint.any { it in '\u0400'..'\u04FF' }
    return data.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val attr = obj.obj("attributes") ?: return@mapNotNull null
      val titleObj = attr.obj("title")
      val altTitleMaps =
        attr.array("altTitles").mapNotNull { it as? PlaylistJsonParser.JsonValue.Obj }

      val title =
        pickLocalizedMangaTitle(titleObj, altTitleMaps, preferRussian)
          ?: return@mapNotNull null
      val year = attr.int("year")?.takeIf { it > 0 }?.toString()
      val origLang = attr.string("originalLanguage")?.trim()?.takeIf { it.isNotEmpty() }

      val relationships = obj.array("relationships")
      var authorName: String? = null
      var coverFileName: String? = null
      for (relNode in relationships) {
        val rel = relNode as? PlaylistJsonParser.JsonValue.Obj ?: continue
        val relType = rel.string("type").orEmpty()
        val relAttr = rel.obj("attributes") ?: continue
        when (relType) {
          "author", "artist" ->
            if (authorName == null) {
              authorName = relAttr.string("name")?.trim()?.takeIf { it.isNotEmpty() }
            }
          "cover_art" ->
            if (coverFileName == null) {
              coverFileName = relAttr.string("fileName")?.trim()?.takeIf { it.isNotEmpty() }
            }
        }
      }

      val coverUrl = coverFileName?.let { "https://uploads.mangadex.org/covers/$id/$it.256.jpg" }
      BookSearchResult(
        id = "md_$id",
        title = title,
        author = authorName,
        year = year,
        language = origLang?.uppercase(Locale.US),
        isManga = true,
        hasDownloadableChapters = true,
        thumbnailUrl = coverUrl,
        targetUrl = "$MANGADEX_PREFIX$id",
        webUrl = "https://mangadex.org/title/$id",
        sourceLabel = "MangaDex",
      )
    }
  }

  data class MangaDexFeedPage(
    val chapters: List<MangaChapter>,
    val rawCount: Int,
    val total: Int,
  )

  fun parseMangaDexFeedJson(jsonText: String): List<MangaChapter> =
    sortMangaChapters(parseMangaDexFeedEntries(jsonText))

  internal fun parseMangaDexFeedPage(jsonText: String): MangaDexFeedPage {
    val root = parseObj(jsonText) ?: return MangaDexFeedPage(emptyList(), 0, 0)
    val data = root.array("data")
    val total = root.int("total") ?: data.size
    return MangaDexFeedPage(
      chapters = parseMangaDexFeedEntriesFromArray(data),
      rawCount = data.size,
      total = total,
    )
  }

  internal fun parseMangaDexFeedEntries(jsonText: String): List<MangaChapter> {
    val root = parseObj(jsonText) ?: return emptyList()
    return parseMangaDexFeedEntriesFromArray(root.array("data"))
  }

  private fun parseMangaDexFeedEntriesFromArray(
    data: List<PlaylistJsonParser.JsonValue>,
  ): List<MangaChapter> =
    data.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val attr = obj.obj("attributes") ?: return@mapNotNull null
      val externalUrl = attr.string("externalUrl")?.trim()
      if (!externalUrl.isNullOrEmpty()) return@mapNotNull null
      val pages = attr.int("pages") ?: 0
      if (pages <= 0) return@mapNotNull null

      val chapterNum = attr.string("chapter")?.trim()?.takeIf { it.isNotEmpty() }
      val volume = attr.string("volume")?.trim()?.takeIf { it.isNotEmpty() }
      val title = attr.string("title")?.trim()?.takeIf { it.isNotEmpty() }
      val lang = attr.string("translatedLanguage")?.trim()?.uppercase(Locale.US)
      MangaChapter(
        id = id,
        chapterNumber = chapterNum,
        volume = volume,
        title = title,
        language = lang,
        pageCount = pages,
        downloadSpec = "$MANGADEX_CHAPTER_PREFIX$id",
      )
    }

  internal fun sortMangaChapters(chapters: List<MangaChapter>): List<MangaChapter> =
    chapters.sortedWith(
      compareBy<MangaChapter>(
        { it.chapterNumber?.toDoubleOrNull() ?: Double.MAX_VALUE },
        { if (it.language == "RU") 0 else 1 },
        { it.chapterNumber ?: "" },
      ),
    )

  fun parseMangaDexAtHomeJson(jsonText: String, preferDataSaver: Boolean = false): MangaPageSet {
    val root = parseObj(jsonText) ?: return MangaPageSet(emptyList())
    val baseUrl = root.string("baseUrl")?.trim()?.trimEnd('/') ?: return MangaPageSet(emptyList())
    val chapter = root.obj("chapter") ?: return MangaPageSet(emptyList())
    val hash = chapter.string("hash")?.trim()?.takeIf { it.isNotEmpty() } ?: return MangaPageSet(emptyList())

    val fullPages =
      chapter.array("data")
        .mapNotNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
    val saverPages =
      chapter.array("dataSaver")
        .mapNotNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }

    val (folder, names) =
      when {
        preferDataSaver && saverPages.isNotEmpty() -> "data-saver" to saverPages
        fullPages.isNotEmpty() -> "data" to fullPages
        saverPages.isNotEmpty() -> "data-saver" to saverPages
        else -> return MangaPageSet(emptyList())
      }
    val urls = names.map { name -> "$baseUrl/$folder/$hash/$name" }
    return MangaPageSet(imageUrls = urls)
  }

  fun extractArchiveBookId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.startsWith(ARCHIVE_BOOK_PREFIX, ignoreCase = true)) {
      return trimmed.substring(ARCHIVE_BOOK_PREFIX.length).trim().takeIf { it.isNotEmpty() }
    }
    return extractArchiveIdentifierFromUrl(trimmed)
      ?.takeIf { !trimmed.substringBefore('?').lowercase(Locale.US).endsWith(".mp3") }
  }

  fun extractMangaDexId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.startsWith(MANGADEX_PREFIX, ignoreCase = true)) {
      return trimmed.substring(MANGADEX_PREFIX.length).trim().takeIf { it.isNotEmpty() }
    }
    val match = Regex("""https?://(?:www\.)?mangadex\.org/title/([0-9a-fA-F-]{10,48})""", RegexOption.IGNORE_CASE)
      .find(trimmed)
    return match?.groupValues?.getOrNull(1)
  }

  fun extractMangaDexChapterId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(MANGADEX_CHAPTER_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(MANGADEX_CHAPTER_PREFIX.length).trim().takeIf { it.isNotEmpty() }
  }

  fun buildMangaBundleUrl(mangaId: String, chapterIds: List<String>): String {
    val cleanManga = mangaId.trim().ifEmpty { "volume" }
    val cleanChapters = chapterIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return "$MANGADEX_BUNDLE_PREFIX$cleanManga?chapters=${cleanChapters.joinToString(",")}"
  }

  fun extractMangaBundleMangaId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(MANGADEX_BUNDLE_PREFIX, ignoreCase = true)) return null
    return trimmed
      .substring(MANGADEX_BUNDLE_PREFIX.length)
      .substringBefore('?')
      .substringBefore('#')
      .trim()
      .takeIf { it.isNotEmpty() }
  }

  fun extractMangaBundleChapterIds(rawUrl: String?): List<String> {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(MANGADEX_BUNDLE_PREFIX, ignoreCase = true)) return emptyList()
    val rawList = trimmed.substringAfter("chapters=", "").substringBefore('&').substringBefore('#')
    if (rawList.isBlank()) return emptyList()
    return rawList.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
  }

  fun extractDirectBookDocUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(DIRECT_BOOK_DOC_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(DIRECT_BOOK_DOC_PREFIX.length).trim().takeIf(::isHttpUrl)
  }

  fun extractLibriVoxId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(LIBRIVOX_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(LIBRIVOX_PREFIX.length).trim().takeIf { it.isNotEmpty() }
  }

  fun extractArchiveAudiobookId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(ARCHIVE_AUDIOBOOK_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(ARCHIVE_AUDIOBOOK_PREFIX.length).trim().takeIf { it.isNotEmpty() }
  }

  fun parseLibriVoxSearchJson(jsonText: String): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val books = root.array("books")
    return books.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id =
        obj.string("id")?.trim()?.takeIf { it.isNotEmpty() }
          ?: obj.long("id")?.toString()
          ?: return@mapNotNull null
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val authorNames =
        obj.array("authors").mapNotNull { aNode ->
          val a = aNode as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
          val first = a.string("first_name")?.trim().orEmpty()
          val last = a.string("last_name")?.trim().orEmpty()
          listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ").takeIf { it.isNotEmpty() }
        }.joinToString(", ").takeIf { it.isNotEmpty() }
      val year =
        obj.string("copyright_year")?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
          ?: obj.int("copyright_year")?.takeIf { it > 0 }?.toString()
      val language = obj.string("language")?.trim()?.takeIf { it.isNotEmpty() }
      val webUrl = obj.string("url_librivox")?.trim()?.takeIf(::isHttpUrl) ?: "https://librivox.org/"
      val archiveIaId =
        listOfNotNull(obj.string("url_zip_file"), obj.string("url_iarchive"))
          .firstNotNullOfOrNull(::extractArchiveIdentifierFromUrl)
      val coverUrl = archiveIaId?.let { "https://archive.org/services/img/$it" }

      BookSearchResult(
        id = "lv_$id",
        title = title,
        author = authorNames,
        year = year,
        language = language,
        isManga = false,
        isAudiobook = true,
        hasDownloadableChapters = true,
        thumbnailUrl = coverUrl,
        targetUrl = "$LIBRIVOX_PREFIX$id",
        webUrl = webUrl,
        sourceLabel = "LibriVox",
      )
    }
  }

  fun parseLibriVoxSectionsJson(jsonText: String): List<AudiobookChapter> {
    val root = parseObj(jsonText) ?: return emptyList()
    val bookObj =
      root.array("books").firstOrNull() as? PlaylistJsonParser.JsonValue.Obj
        ?: return emptyList()
    val sectionNodes =
      bookObj.array("sections").ifEmpty {
        bookObj.obj("sections")?.fields?.values?.toList().orEmpty()
      }
    val parsed =
      sectionNodes.mapIndexedNotNull { idx, node ->
        val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapIndexedNotNull null
        val url = obj.string("listen_url")?.trim()?.takeIf(::isHttpUrl) ?: return@mapIndexedNotNull null
        val secNum =
          obj.string("section_number")?.trim()?.toIntOrNull()
            ?: obj.int("section_number")
            ?: (idx + 1)
        val id =
          obj.string("id")?.trim()?.takeIf { it.isNotEmpty() }
            ?: obj.long("id")?.toString()
            ?: "sec_$secNum"
        val title =
          obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: "Chapter $secNum"
        val playtime =
          obj.string("playtime")?.trim()?.toIntOrNull()
            ?: obj.int("playtime")?.takeIf { it > 0 }
        val reader =
          obj.array("readers")
            .firstOrNull()
            ?.let { it as? PlaylistJsonParser.JsonValue.Obj }
            ?.string("display_name")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val ext =
          url.substringBefore('?').substringAfterLast('.', "mp3")
            .lowercase(Locale.US)
            .takeIf { it in setOf("mp3", "m4b", "m4a", "ogg") }
            ?: "mp3"
        AudiobookChapter(
          id = id,
          sectionNumber = secNum,
          title = title,
          downloadUrl = url,
          durationSeconds = playtime,
          formatLabel = ext.uppercase(Locale.US),
          reader = reader,
        )
      }
    return parsed.sortedBy { it.sectionNumber }
  }

  fun parseArchiveOrgAudiobooksJson(jsonText: String): List<BookSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val docs = root.obj("response")?.array("docs").orEmpty()
    return docs.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("identifier")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val title = firstTextField(obj, "title") ?: id
      val creator = allTextField(obj, "creator")
      val year =
        obj.string("year")?.trim()?.takeIf { it.isNotEmpty() }
          ?: obj.int("year")?.toString()
      BookSearchResult(
        id = "archive_audio_$id",
        title = title,
        author = creator,
        year = year,
        language = firstTextField(obj, "language"),
        isManga = false,
        isAudiobook = true,
        hasDownloadableChapters = true,
        thumbnailUrl = "https://archive.org/services/img/$id",
        targetUrl = "$ARCHIVE_AUDIOBOOK_PREFIX$id",
        webUrl = "https://archive.org/details/$id",
        sourceLabel = "Archive Audio",
      )
    }
  }

  fun selectArchiveAudioChapters(
    metadataFilesJson: String,
    identifier: String,
  ): List<AudiobookChapter> {
    val root = parseObj(metadataFilesJson) ?: return emptyList()
    val files = root.array("result")
    data class Candidate(
      val stemKey: String,
      val trackNum: Int?,
      val name: String,
      val title: String,
      val ext: String,
      val durationSec: Int?,
      val sizeBytes: Long?,
      val priority: Int,
    )

    val audioExts = setOf("m4b", "mp3", "m4a", "flac", "ogg", "oga", "opus")
    val candidates =
      files.mapNotNull { node ->
        val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val name = obj.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val isPrivate = obj.string("private")?.equals("true", ignoreCase = true) == true ||
          obj.bool("private") == true
        if (isPrivate) return@mapNotNull null
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext !in audioExts) return@mapNotNull null

        val format = obj.string("format").orEmpty().lowercase(Locale.US)
        val rawStem = name.substringBeforeLast('.')
        val stemKey =
          rawStem
            .replace(Regex("""_(?:64|128|192|320)kb$""", RegexOption.IGNORE_CASE), "")
            .replace("_vbr", "", ignoreCase = true)
            .lowercase(Locale.US)

        val priority =
          when {
            ext == "m4b" -> 6
            ext == "mp3" && (format.contains("vbr") || !rawStem.endsWith("_64kb", ignoreCase = true)) -> 5
            ext == "mp3" -> 4
            ext == "m4a" -> 3
            ext == "flac" -> 2
            else -> 1
          }
        val trackNum =
          obj.string("track")?.substringBefore('/')?.trim()?.toIntOrNull()
            ?: obj.int("track")
        val durationSec =
          parseDurationField(obj.string("length"))
            ?: obj.double("length")?.toInt()?.takeIf { it > 0 }
        val sizeBytes =
          obj.string("size")?.trim()?.toLongOrNull()
            ?: obj.long("size")?.takeIf { it > 0L }
        val cleanTitle =
          obj.string("title")?.trim()?.takeIf { it.isNotEmpty() }
            ?: rawStem.substringAfterLast('/').replace('_', ' ')
        Candidate(
          stemKey = stemKey,
          trackNum = trackNum,
          name = name,
          title = cleanTitle,
          ext = ext,
          durationSec = durationSec,
          sizeBytes = sizeBytes,
          priority = priority,
        )
      }

    val deduplicated =
      candidates
        .groupBy { it.stemKey }
        .values
        .map { group -> group.maxBy { it.priority } }
        .sortedWith(compareBy<Candidate>({ it.trackNum ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.US) }))

    return deduplicated.mapIndexed { idx, c ->
      val encodedPath = encodeArchiveFilePath(c.name)
      AudiobookChapter(
        id = "ia_ch_${idx}_${c.name}",
        sectionNumber = c.trackNum ?: (idx + 1),
        title = c.title,
        downloadUrl = "https://archive.org/download/$identifier/$encodedPath",
        durationSeconds = c.durationSec,
        formatLabel = c.ext.uppercase(Locale.US),
        sizeBytes = c.sizeBytes,
      )
    }
  }

  private fun parseDurationField(raw: String?): Int? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (text.contains(':')) {
      val parts = text.split(':').mapNotNull { it.trim().toIntOrNull() }
      return when (parts.size) {
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).takeIf { it > 0 }
        2 -> (parts[0] * 60 + parts[1]).takeIf { it > 0 }
        else -> null
      }
    }
    return text.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }
  }

  private fun extractArchiveIdentifierFromUrl(url: String): String? {
    val lower = url.lowercase(Locale.US)
    val idx = lower.indexOf("archive.org/")
    if (idx < 0) return null
    val after = url.substring(idx + "archive.org/".length).trimStart('/')
    val parts = after.split('/').filter { it.isNotBlank() }
    if (parts.size >= 2 && (parts[0] == "download" || parts[0] == "details")) {
      return parts[1]
    }
    return null
  }

  fun isBookOrMangaTarget(rawUrl: String?, documentExtension: String? = null): Boolean {
    if (!documentExtension.isNullOrBlank()) return true
    if (extractArchiveBookId(rawUrl) != null) return true
    if (extractMangaDexChapterId(rawUrl) != null) return true
    if (extractMangaBundleChapterIds(rawUrl).isNotEmpty()) return true
    if (extractDirectBookDocUrl(rawUrl) != null) return true
    val cleanPath = rawUrl?.substringBefore('?')?.substringBefore('#')?.lowercase(Locale.US).orEmpty()
    return cleanPath.endsWith(".epub") ||
      cleanPath.endsWith(".pdf") ||
      cleanPath.endsWith(".cbz") ||
      cleanPath.endsWith(".fb2") ||
      cleanPath.endsWith(".torrent")
  }

  private fun pickLocalizedMangaTitle(
    titleObj: PlaylistJsonParser.JsonValue.Obj?,
    altTitleMaps: List<PlaylistJsonParser.JsonValue.Obj>,
    preferRussian: Boolean,
  ): String? {
    if (preferRussian) {
      titleObj?.string("ru")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
      altTitleMaps.firstNotNullOfOrNull { it.string("ru")?.trim()?.takeIf(String::isNotEmpty) }?.let { return it }
    }
    titleObj?.string("en")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    titleObj?.string("ja-ro")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    titleObj?.string("ko-ro")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    altTitleMaps.firstNotNullOfOrNull { it.string("en")?.trim()?.takeIf(String::isNotEmpty) }?.let { return it }
    return titleObj?.fields?.values
      ?.firstNotNullOfOrNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
  }

  private fun findFormatUrl(formats: PlaylistJsonParser.JsonValue.Obj, prefix: String): String? =
    formats.fields.entries
      .firstOrNull { (k, v) -> k.startsWith(prefix, ignoreCase = true) && v is PlaylistJsonParser.JsonValue.Str }
      ?.let { (it.value as PlaylistJsonParser.JsonValue.Str).value.trim() }
      ?.takeIf(::isHttpUrl)

  private fun encodeArchiveFilePath(fileName: String): String =
    fileName.split('/').joinToString("/") { seg ->
      URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
    }

  private fun parseObj(jsonText: String): PlaylistJsonParser.JsonValue.Obj? {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return null
    return PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Obj
  }

  private fun firstTextField(obj: PlaylistJsonParser.JsonValue.Obj, key: String): String? {
    obj.string(key)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    return obj.array(key)
      .firstNotNullOfOrNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
  }

  private fun allTextField(obj: PlaylistJsonParser.JsonValue.Obj, key: String): String? {
    obj.string(key)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    val joined =
      obj.array(key)
        .mapNotNull { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
        .joinToString(", ")
    return joined.takeIf { it.isNotEmpty() }
  }

  private fun isHttpUrl(url: String?): Boolean =
    runCatching {
      val u = URI(url ?: return false)
      (u.scheme.equals("http", true) || u.scheme.equals("https", true)) && !u.host.isNullOrBlank()
    }.getOrDefault(false)
}

/** Network client for Archive.org Books, Open Library, Gutendex, and MangaDex public APIs. */
object BookMetadataClient {
  private const val CONNECT_TIMEOUT_MS = 6_000
  private const val READ_TIMEOUT_MS = 10_000
  private const val USER_AGENT = "VideoDownloaderAndroid/1.9 (open-catalog)"
  private val activeConnections = java.util.Collections.synchronizedSet(HashSet<HttpURLConnection>())

  fun cancelActiveRequests() {
    val snapshot = synchronized(activeConnections) { activeConnections.toList() }
    snapshot.forEach { runCatching { it.disconnect() } }
  }

  fun searchArchiveOrgBooks(query: String): List<BookSearchResult> {
    val clean = CinemaMetadataClient.escapeLuceneQuery(query.trim())
    if (clean.isEmpty()) return emptyList()
    val lucene =
      "($clean) AND mediatype:(texts) AND NOT collection:(inlibrary) AND " +
        "(format:(EPUB) OR format:(\"Text PDF\") OR format:(Comic Book ZIP) OR format:(FictionBook) OR format:(FB2))"
    val url =
      "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(lucene, "UTF-8")}" +
        "&fl[]=identifier,title,creator,year,language,format&sort[]=downloads+desc&rows=15&page=1&output=json"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseArchiveOrgBooksJson(json)
  }

  fun searchArchiveOrgAudiobooks(query: String): List<BookSearchResult> {
    val clean = CinemaMetadataClient.escapeLuceneQuery(query.trim())
    if (clean.isEmpty()) return emptyList()
    val lucene =
      "($clean) AND mediatype:(audio) AND NOT collection:(etree) AND " +
        "(format:(\"VBR MP3\") OR format:(MP3) OR format:(M4B) OR format:(\"64Kbps MP3\"))"
    val url =
      "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(lucene, "UTF-8")}" +
        "&fl[]=identifier,title,creator,year,language,format&sort[]=downloads+desc&rows=15&page=1&output=json"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseArchiveOrgAudiobooksJson(json)
  }

  fun searchLibriVox(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val encPrefix = URLEncoder.encode("^$clean", "UTF-8")
    val byTitleUrl = "https://librivox.org/api/feed/audiobooks/?title=$encPrefix&extended=1&format=json&limit=20"
    val byTitle =
      fetchJsonText(byTitleUrl)?.let(BookJsonParser::parseLibriVoxSearchJson).orEmpty()
    if (byTitle.isNotEmpty()) return byTitle

    val authorTerm = clean.substringAfterLast(' ').trim()
    if (authorTerm.length < 3) return emptyList()
    val byAuthorUrl =
      "https://librivox.org/api/feed/audiobooks/?author=${URLEncoder.encode(authorTerm, "UTF-8")}&extended=1&format=json&limit=20"
    return fetchJsonText(byAuthorUrl)?.let(BookJsonParser::parseLibriVoxSearchJson).orEmpty()
  }

  fun fetchLibriVoxChapters(bookId: String): List<AudiobookChapter> {
    val cleanId = bookId.trim()
    if (cleanId.isEmpty()) return emptyList()
    val url =
      "https://librivox.org/api/feed/audiobooks/?id=${URLEncoder.encode(cleanId, "UTF-8")}&extended=1&format=json"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseLibriVoxSectionsJson(json)
  }

  fun fetchArchiveOrgAudioChapters(identifier: String): List<AudiobookChapter> {
    val cleanId = identifier.trim()
    if (cleanId.isEmpty()) return emptyList()
    val url = "https://archive.org/metadata/$cleanId/files"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.selectArchiveAudioChapters(json, cleanId)
  }

  fun searchOpenLibrary(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url =
      "https://openlibrary.org/search.json?q=${URLEncoder.encode("$clean ebook_access:public", "UTF-8")}" +
        "&has_fulltext=true&limit=20&fields=key,title,author_name,first_publish_year,cover_i,ia,ebook_access,language"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseOpenLibraryBooksJson(json)
  }

  fun searchGutendex(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url = "https://gutendex.com/books/?search=${URLEncoder.encode(clean, "UTF-8")}"
    val json = fetchJsonText(url, readTimeoutMs = 7_500) ?: return emptyList()
    return BookJsonParser.parseGutendexBooksJson(json)
  }

  fun searchMangaDex(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url =
      "https://api.mangadex.org/manga?title=${URLEncoder.encode(clean, "UTF-8")}" +
        "&limit=15&hasAvailableChapters=true&includes[]=cover_art&includes[]=author" +
        "&contentRating[]=safe&contentRating[]=suggestive"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseMangaDexSearchJson(json, queryHint = clean)
  }

  fun fetchMangaDexChapters(mangaId: String): List<MangaChapter> {
    val cleanId = mangaId.trim()
    if (cleanId.isEmpty()) return emptyList()
    val collected = mutableListOf<MangaChapter>()
    var offset = 0
    while (offset < 960) {
      val url =
        "https://api.mangadex.org/manga/$cleanId/feed?limit=96&offset=$offset" +
          "&order[volume]=asc&order[chapter]=asc" +
          "&translatedLanguage[]=ru&translatedLanguage[]=en" +
          "&contentRating[]=safe&contentRating[]=suggestive"
      val json = fetchJsonText(url) ?: break
      val page = BookJsonParser.parseMangaDexFeedPage(json)
      if (page.rawCount <= 0) break
      collected.addAll(page.chapters)
      offset += page.rawCount
      if (offset >= page.total) break
    }
    return BookJsonParser.sortMangaChapters(collected.distinctBy { it.id })
  }

  fun fetchArchiveBookFile(
    identifier: String,
    preferredFormat: BookFormat,
  ): ArchiveBookFileChoice? {
    val cleanId = identifier.trim()
    if (cleanId.isEmpty()) return null
    val url = "https://archive.org/metadata/$cleanId/files"
    val json = fetchJsonText(url) ?: return null
    return BookJsonParser.selectBestArchiveBookFile(json, cleanId, preferredFormat)
  }

  fun fetchMangaDexPageUrls(chapterId: String): MangaPageSet? {
    val cleanId = chapterId.trim()
    if (cleanId.isEmpty()) return null
    val url = "https://api.mangadex.org/at-home/server/$cleanId"
    val json = fetchJsonText(url) ?: return null
    val pages = BookJsonParser.parseMangaDexAtHomeJson(json)
    return pages.takeIf { it.imageUrls.isNotEmpty() }
  }

  fun buildBrowserSearchUrl(
    query: String,
    category: BookCategory,
    searchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  ): String {
    val clean = query.trim()
    val suffix =
      when (category) {
        BookCategory.MANGA -> " читать мангу скачать"
        BookCategory.BOOKS -> " читать книгу скачать epub pdf fb2"
        BookCategory.AUDIOBOOKS -> " аудиокнига слушать скачать mp3"
        BookCategory.ALL -> " читать книгу мангу"
      }
    val fullQuery =
      if (clean.isEmpty()) "читать книги мангу онлайн" else "$clean$suffix"
    return "${searchEngine.queryUrlPrefix}${URLEncoder.encode(fullQuery, "UTF-8")}"
  }

  private fun fetchJsonText(
    urlStr: String,
    readTimeoutMs: Int = READ_TIMEOUT_MS,
  ): String? =
    runCatching {
      val conn =
        NetworkProxyHelper.openConnection(urlStr).apply {
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = readTimeoutMs
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", USER_AGENT)
          setRequestProperty("Accept", "application/json, */*;q=0.8")
        }
      activeConnections.add(conn)
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        activeConnections.remove(conn)
        conn.disconnect()
      }
    }.getOrNull()
}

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
        BookFormat.EPUB -> listOf("epub", "pdf", "cbz", "fb2", "txt")
        BookFormat.PDF -> listOf("pdf", "epub", "cbz", "fb2", "txt")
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

  fun parseMangaDexFeedJson(jsonText: String): List<MangaChapter> =
    sortMangaChapters(parseMangaDexFeedEntries(jsonText))

  internal fun parseMangaDexFeedEntries(jsonText: String): List<MangaChapter> {
    val root = parseObj(jsonText) ?: return emptyList()
    val data = root.array("data")
    return data.mapNotNull { node ->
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
    if (!trimmed.startsWith(ARCHIVE_BOOK_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(ARCHIVE_BOOK_PREFIX.length).trim().takeIf { it.isNotEmpty() }
  }

  fun extractMangaDexId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(MANGADEX_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(MANGADEX_PREFIX.length).trim().takeIf { it.isNotEmpty() }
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

  fun isBookOrMangaTarget(rawUrl: String?, documentExtension: String? = null): Boolean {
    if (!documentExtension.isNullOrBlank()) return true
    if (extractArchiveBookId(rawUrl) != null) return true
    if (extractMangaDexChapterId(rawUrl) != null) return true
    if (extractMangaBundleChapterIds(rawUrl).isNotEmpty()) return true
    if (extractDirectBookDocUrl(rawUrl) != null) return true
    val cleanPath = rawUrl?.substringBefore('?')?.substringBefore('#')?.lowercase(Locale.US).orEmpty()
    return cleanPath.endsWith(".epub") || cleanPath.endsWith(".pdf") || cleanPath.endsWith(".cbz") || cleanPath.endsWith(".fb2")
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
  private const val USER_AGENT = "VideoDownloaderAndroid/1.5 (open-catalog)"

  fun searchArchiveOrgBooks(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val lucene =
      "($clean) AND mediatype:(texts) AND NOT collection:(inlibrary) AND " +
        "(format:(EPUB) OR format:(\"Text PDF\") OR format:(Comic Book ZIP))"
    val url =
      "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(lucene, "UTF-8")}" +
        "&fl[]=identifier,title,creator,year,language,format&sort[]=downloads+desc&rows=15&page=1&output=json"
    val json = fetchJsonText(url) ?: return emptyList()
    return BookJsonParser.parseArchiveOrgBooksJson(json)
  }

  fun searchOpenLibrary(query: String): List<BookSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url =
      "https://openlibrary.org/search.json?q=${URLEncoder.encode(clean, "UTF-8")}" +
        "&limit=15&fields=key,title,author_name,first_publish_year,cover_i,ia,ebook_access,language"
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
    while (offset < 288) {
      val url =
        "https://api.mangadex.org/manga/$cleanId/feed?limit=96&offset=$offset" +
          "&order[volume]=asc&order[chapter]=asc" +
          "&translatedLanguage[]=ru&translatedLanguage[]=en" +
          "&contentRating[]=safe&contentRating[]=suggestive"
      val json = fetchJsonText(url) ?: break
      val page = BookJsonParser.parseMangaDexFeedEntries(json)
      if (page.isEmpty()) break
      collected.addAll(page)
      if (page.size < 96) break
      offset += 96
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

  fun buildBrowserSearchUrl(query: String, category: BookCategory): String {
    val clean = query.trim()
    val suffix =
      when (category) {
        BookCategory.MANGA -> " читать мангу скачать"
        BookCategory.BOOKS -> " читать книгу скачать epub pdf fb2"
        BookCategory.ALL -> " читать книгу мангу"
      }
    val fullQuery =
      if (clean.isEmpty()) "читать книги мангу онлайн" else "$clean$suffix"
    return "https://ya.ru/search/?text=${URLEncoder.encode(fullQuery, "UTF-8")}"
  }

  private fun fetchJsonText(
    urlStr: String,
    readTimeoutMs: Int = READ_TIMEOUT_MS,
  ): String? =
    runCatching {
      val conn =
        (URL(urlStr).openConnection() as HttpURLConnection).apply {
          connectTimeout = CONNECT_TIMEOUT_MS
          readTimeout = readTimeoutMs
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", USER_AGENT)
          setRequestProperty("Accept", "application/json, */*;q=0.8")
        }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
}

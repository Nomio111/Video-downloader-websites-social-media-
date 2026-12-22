package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Parses Rutube, Archive.org, and yt-dlp JSON responses into unified Movies & Anime search cards,
 * without relying on Android `org.json` stubs so parsing is 100% JVM unit-testable.
 */
object CinemaJsonParser {
  private val yearRegex = Regex("""\b(19\d{2}|20[0-3]\d)\b""")
  private val numericTokenRegex = Regex("""(\d+)""")

  fun parseRutubeJson(jsonText: String): List<CinemaSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val results = root.array("results")
    return results.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("id")?.trim().orEmpty()
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val rawUrl = obj.string("video_url")?.trim().orEmpty()
      val downloadUrl =
        when {
          rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
          id.isNotEmpty() -> "https://rutube.ru/video/$id/"
          else -> return@mapNotNull null
        }
      val duration = obj.int("duration")?.takeIf { it > 0 }
      val thumb =
        obj.string("thumbnail_url")?.trim()?.takeIf(::isHttpUrl)
          ?: obj.string("picture_url")?.trim()?.takeIf(::isHttpUrl)
      val authorObj = obj.obj("author")
      val author = authorObj?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
      val authorId =
        authorObj?.let { a ->
          a.string("id")?.trim()?.takeIf { it.isNotEmpty() }
            ?: a.long("id")?.toString()
        }
      val categoryName = obj.obj("category")?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
      CinemaSearchResult(
        id = id.ifEmpty { downloadUrl },
        title = title,
        author = author,
        authorId = authorId,
        categoryLabel = categoryName,
        year = extractYear(title),
        durationSeconds = duration,
        thumbnailUrl = thumb,
        downloadUrl = downloadUrl,
        sourceLabel = "Rutube",
      )
    }
  }

  fun parseArchiveOrgJson(jsonText: String): List<CinemaSearchResult> {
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
          ?: extractYear(title)
      val runtimeSec = parseRuntimeSeconds(firstTextField(obj, "runtime"))
      CinemaSearchResult(
        id = id,
        title = title,
        author = creator,
        categoryLabel = "Public Cinema",
        year = year,
        durationSeconds = runtimeSec,
        thumbnailUrl = "https://archive.org/services/img/$id",
        downloadUrl = "https://archive.org/details/$id",
        sourceLabel = "Archive.org",
      )
    }
  }

  fun parseYouTubeJson(jsonText: String): List<CinemaSearchResult> {
    val root = parseObj(jsonText) ?: return emptyList()
    val entries = root.array("entries")
    return entries.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("id")?.trim().orEmpty()
      val rawUrl = obj.string("webpage_url")?.trim() ?: obj.string("url")?.trim().orEmpty()
      val resolvedUrl =
        when {
          isHttpUrl(rawUrl) -> rawUrl
          id.isNotEmpty() -> "https://www.youtube.com/watch?v=$id"
          else -> return@mapNotNull null
        }
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val author =
        (obj.string("uploader") ?: obj.string("channel"))?.trim()?.takeIf { it.isNotEmpty() }
      val duration = obj.int("duration")?.takeIf { it > 0 }
      val thumb =
        obj.string("thumbnail")?.takeIf(::isHttpUrl)
          ?: obj.array("thumbnails")
            .lastOrNull()
            ?.let { (it as? PlaylistJsonParser.JsonValue.Obj)?.string("url") }
            ?.takeIf(::isHttpUrl)
      CinemaSearchResult(
        id = id.ifEmpty { resolvedUrl },
        title = title,
        author = author,
        categoryLabel = "YouTube",
        year = extractYear(title),
        durationSeconds = duration,
        thumbnailUrl = thumb,
        downloadUrl = resolvedUrl,
        sourceLabel = "YouTube",
      )
    }
  }

  fun filterAndRankResults(
    items: List<CinemaSearchResult>,
    category: CinemaCategory,
    fullLengthOnly: Boolean,
  ): List<CinemaSearchResult> {
    val filtered =
      if (fullLengthOnly) {
        items.filter { it.durationSeconds == null || it.durationSeconds >= FULL_LENGTH_MIN_SECONDS }
      } else {
        items
      }

    return filtered
      .distinctBy { it.downloadUrl }
      .sortedWith(
        compareBy<CinemaSearchResult>(
          { item -> categoryPriority(item, category) },
          { item ->
            val dur = item.durationSeconds
            if (dur != null && dur in 1 until SHORT_CLIP_MAX_SECONDS) 1 else 0
          },
        ),
      )
  }

  internal fun parseRuntimeSeconds(raw: String?): Int? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (text.contains(':')) {
      val parts = text.split(':').mapNotNull { it.trim().toIntOrNull() }
      return when (parts.size) {
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).takeIf { it > 0 }
        2 -> (parts[0] * 60 + parts[1]).takeIf { it > 0 }
        else -> null
      }
    }
    val num = numericTokenRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
    val lower = text.lowercase()
    return when {
      lower.contains("sec") || num > 600 -> num.takeIf { it > 0 }
      lower.contains("hour") || lower.endsWith("h") -> num * 3600
      else -> (num * 60).takeIf { it > 0 }
    }
  }

  private fun categoryPriority(item: CinemaSearchResult, category: CinemaCategory): Int {
    if (category == CinemaCategory.ALL) return 0
    val text = "${item.categoryLabel.orEmpty()} ${item.title}".lowercase()
    val isAnime =
      text.contains("аниме") ||
        text.contains("anime") ||
        text.contains("серия") ||
        text.contains("эпизод") ||
        text.contains("episode") ||
        text.contains("ova")
    val isMovie =
      text.contains("фильм") ||
        text.contains("кино") ||
        text.contains("сериал") ||
        text.contains("movie") ||
        text.contains("film") ||
        text.contains("public cinema") ||
        (item.durationSeconds != null && item.durationSeconds >= 2400)
    return when (category) {
      CinemaCategory.ANIME -> if (isAnime) 0 else 1
      CinemaCategory.MOVIES -> if (isMovie) 0 else 1
      CinemaCategory.ALL -> 0
    }
  }

  fun parseAniLibriaSearchJson(jsonText: String): List<CinemaSearchResult> {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return emptyList()
    val parsedValue = PlaylistJsonParser.JsonScanner(trimmed).parseValue()
    // API v1 returns a top-level JSON array; legacy API v3 wraps items in {"list": [...]} / {"data": [...]}.
    val list =
      when (parsedValue) {
        is PlaylistJsonParser.JsonValue.Arr -> parsedValue.items
        is PlaylistJsonParser.JsonValue.Obj -> parsedValue.array("list").ifEmpty { parsedValue.array("data") }
        else -> return emptyList()
      }
    return list.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.long("id")?.toString() ?: obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      // v1 uses name.main / name.english; v3 uses names.ru / names.en
      val nameObj = obj.obj("name")
      val namesObj = obj.obj("names")
      val mainName = nameObj?.string("main")?.trim()?.takeIf { it.isNotEmpty() }
        ?: namesObj?.string("ru")?.trim()?.takeIf { it.isNotEmpty() }
      val enName = nameObj?.string("english")?.trim()?.takeIf { it.isNotEmpty() }
        ?: namesObj?.string("en")?.trim()?.takeIf { it.isNotEmpty() }
      val title = mainName ?: enName ?: obj.string("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val year = obj.int("year")?.takeIf { it > 0 }?.toString()
        ?: obj.obj("season")?.int("year")?.takeIf { it > 0 }?.toString()
      val posterPath =
        obj.obj("poster")?.obj("optimized")?.string("preview")
          ?: obj.obj("poster")?.obj("optimized")?.string("src")
          ?: obj.obj("poster")?.string("preview")
          ?: obj.obj("poster")?.string("src")
          ?: obj.obj("posters")?.obj("medium")?.string("url")
          ?: obj.obj("posters")?.obj("small")?.string("url")
      val thumb = resolveAniLibriaUrl(posterPath)
      val episodesCount =
        obj.int("episodes_total")?.takeIf { it > 0 }
          ?: obj.obj("player")?.obj("episodes")?.int("last")?.takeIf { it > 0 }
      val categoryLabel =
        if (episodesCount != null) "AniLibria • $episodesCount ep." else "AniLibria"

      CinemaSearchResult(
        id = "al_$id",
        title = title,
        author = "AniLibria",
        authorId = "anilibria:$id",
        categoryLabel = categoryLabel,
        year = year,
        durationSeconds = null,
        thumbnailUrl = thumb,
        downloadUrl = "anilibria://$id",
        sourceLabel = "AniLibria",
      )
    }
  }

  fun parseAniLibriaEpisodesJson(jsonText: String): List<CinemaSearchResult> {
    val obj = parseObj(jsonText) ?: return emptyList()
    val titleId = obj.long("id")?.toString() ?: obj.string("id")?.trim().orEmpty()
    val nameObj = obj.obj("name")
    val namesObj = obj.obj("names")
    val seriesName =
      nameObj?.string("main")?.trim()?.takeIf { it.isNotEmpty() }
        ?: namesObj?.string("ru")?.trim()?.takeIf { it.isNotEmpty() }
        ?: nameObj?.string("english")?.trim()?.takeIf { it.isNotEmpty() }
        ?: namesObj?.string("en")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "AniLibria"
    val posterPath =
      obj.obj("poster")?.obj("optimized")?.string("preview")
        ?: obj.obj("poster")?.string("src")
        ?: obj.obj("posters")?.obj("medium")?.string("url")
        ?: obj.obj("posters")?.obj("small")?.string("url")
    val thumb = resolveAniLibriaUrl(posterPath)
    val year = obj.int("year")?.takeIf { it > 0 }?.toString()
      ?: obj.obj("season")?.int("year")?.takeIf { it > 0 }?.toString()

    // API v1: top-level `episodes` array with direct `hls_1080` / `hls_720` / `hls_480` URLs.
    val v1Episodes = obj.array("episodes")
    if (v1Episodes.isNotEmpty()) {
      return v1Episodes.mapIndexedNotNull { idx, node ->
        val epObj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapIndexedNotNull null
        val epNum = epObj.int("ordinal") ?: epObj.int("sort_order") ?: (idx + 1)
        val epName = epObj.string("name")?.trim()?.takeIf { it.isNotEmpty() }
        val hlsUrl =
          epObj.string("hls_1080")?.trim()?.takeIf { it.isNotEmpty() }
            ?: epObj.string("hls_720")?.trim()?.takeIf { it.isNotEmpty() }
            ?: epObj.string("hls_480")?.trim()?.takeIf { it.isNotEmpty() }
            ?: return@mapIndexedNotNull null
        val durationSec = epObj.int("duration")?.takeIf { it > 0 }
        val epPreviewObj = epObj.obj("preview")
        val previewUrl =
          resolveAniLibriaUrl(
            epPreviewObj?.obj("optimized")?.string("preview")
              ?: epPreviewObj?.string("preview")
              ?: epPreviewObj?.string("src"),
          ) ?: thumb
        val fullTitle =
          if (epName != null) {
            "$seriesName — $epNum серия ($epName)"
          } else {
            "$seriesName — $epNum серия"
          }
        CinemaSearchResult(
          id = "al_${titleId}_$epNum",
          title = fullTitle,
          author = "AniLibria",
          authorId = if (titleId.isNotEmpty()) "anilibria:$titleId" else null,
          categoryLabel = "AniLibria • Аниме",
          year = year,
          durationSeconds = durationSec,
          thumbnailUrl = previewUrl,
          downloadUrl = hlsUrl,
          sourceLabel = "AniLibria",
        )
      }.sortedBy { CinemaSeriesHelper.extractEpisodeNumber(it.title) ?: Int.MAX_VALUE }
    }

    // Legacy API v3 fallback shape: `player.list` with relative `hls.fhd/hd/sd` paths.
    val player = obj.obj("player") ?: return emptyList()
    val hostPrefix =
      player.string("host")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { h -> if (h.startsWith("http")) h.trimEnd('/') else "https://${h.trimEnd('/')}" }
        ?: "https://cache.libria.fun"

    val listObj = player.obj("list")
    val listArr = player.array("list")
    val episodeNodes =
      if (listArr.isNotEmpty()) {
        listArr
      } else {
        listObj?.fields?.values?.toList().orEmpty()
      }

    return episodeNodes.mapIndexedNotNull { idx, node ->
      val epObj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapIndexedNotNull null
      val epNum = epObj.int("episode") ?: epObj.string("episode")?.toIntOrNull() ?: (idx + 1)
      val epName = epObj.string("name")?.trim()?.takeIf { it.isNotEmpty() }
      val hls = epObj.obj("hls") ?: return@mapIndexedNotNull null
      val rawHls =
        hls.string("fhd")?.trim()?.takeIf { it.isNotEmpty() }
          ?: hls.string("hd")?.trim()?.takeIf { it.isNotEmpty() }
          ?: hls.string("sd")?.trim()?.takeIf { it.isNotEmpty() }
          ?: return@mapIndexedNotNull null
      val hlsUrl =
        if (rawHls.startsWith("http://") || rawHls.startsWith("https://")) {
          rawHls
        } else {
          "$hostPrefix/${rawHls.trimStart('/')}"
        }
      val fullTitle =
        if (epName != null) {
          "$seriesName — $epNum серия ($epName)"
        } else {
          "$seriesName — $epNum серия"
        }
      val previewUrl = resolveAniLibriaUrl(epObj.string("preview")) ?: thumb
      CinemaSearchResult(
        id = "al_${titleId}_$epNum",
        title = fullTitle,
        author = "AniLibria",
        authorId = if (titleId.isNotEmpty()) "anilibria:$titleId" else null,
        categoryLabel = "AniLibria • Аниме",
        year = year,
        durationSeconds = null,
        thumbnailUrl = previewUrl,
        downloadUrl = hlsUrl,
        sourceLabel = "AniLibria",
      )
    }.sortedBy { CinemaSeriesHelper.extractEpisodeNumber(it.title) ?: Int.MAX_VALUE }
  }

  private fun resolveAniLibriaUrl(rawPath: String?): String? {
    val clean = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
    return "https://anilibria.top/${clean.trimStart('/')}"
  }

  fun extractAniLibriaTitleId(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    return when {
      trimmed.startsWith("anilibria://", ignoreCase = true) ->
        trimmed.substring("anilibria://".length).trim().takeIf { it.isNotEmpty() }
      trimmed.startsWith("anilibria:", ignoreCase = true) ->
        trimmed.substring("anilibria:".length).trim().takeIf { it.isNotEmpty() }
      else -> null
    }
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

  private fun extractYear(text: String): String? =
    yearRegex.find(text)?.groupValues?.getOrNull(1)

  private fun isHttpUrl(url: String?): Boolean =
    !url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))

  const val FULL_LENGTH_MIN_SECONDS = 600
  private const val SHORT_CLIP_MAX_SECONDS = 180
}

/** Helpers to extract clean series titles, detect episode numbers, and rank related episodes. */
object CinemaSeriesHelper {
  private val stopTokens =
    setOf(
      "серия", "серии", "эпизод", "выпуск", "сезон", "часть", "фильм", "аниме",
      "смотреть", "онлайн", "озвучка", "субтитры", "hd", "full", "1080p", "720p",
      "episode", "ep", "season", "part", "series", "anime", "movie", "sub", "dub",
    )

  private val namedEpBeforeRegex =
    Regex("""(?:серия|эпизод|выпуск|series|episode|ep\.?)\s*[#№:]?\s*(\d{1,4})\b""", RegexOption.IGNORE_CASE)
  private val numBeforeNamedEpRegex =
    Regex("""\b(\d{1,4})\s*(?:-|–)?\s*(?:серия|эпизод|выпуск|сер\.?|ep\.?)\b""", RegexOption.IGNORE_CASE)
  private val seasonEpRegex =
    Regex("""\bs\d{1,2}\s*e(\d{1,4})\b""", RegexOption.IGNORE_CASE)
  private val hashNumRegex =
    Regex("""(?:^|\s)[#№](\d{1,4})(?:\s|$)""")

  private val stripSuffixRegex =
    Regex(
      """(\||—|\b\d{1,4}\s*(?:-|–)?\s*(?:серия|эпизод|выпуск|сер\.?)\b|\b(?:серия|эпизод|выпуск|episode|ep\.?)\s*[#№:]?\s*\d{1,4}\b|\bs\d{1,2}\s*e\d{1,4}\b|\b(?:сезон|season)\s*\d+\b).*$""",
      RegexOption.IGNORE_CASE,
    )
  private val bracketYearOrRangeRegex =
    Regex("""[\(\[](?:19\d{2}|20[0-3]\d|\d{1,3}(?:\s*-\s*\d{1,3})?|(?:озвучка|sub|dub|rus|eng|hd)[^\)\]]*)[\)\]]""", RegexOption.IGNORE_CASE)

  fun extractEpisodeNumber(title: String): Int? {
    val clean = title.trim()
    if (clean.isEmpty()) return null
    namedEpBeforeRegex.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    numBeforeNamedEpRegex.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    seasonEpRegex.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    hashNumRegex.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return null
  }

  fun extractSeriesBaseTitle(rawTitle: String): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isEmpty()) return ""
    var base = stripSuffixRegex.replace(trimmed, "")
    base = bracketYearOrRangeRegex.replace(base, "")
    base = base.replace(Regex("""\s+"""), " ").trim(' ', '-', '–', ':', '/', ',', '.')
    return base.ifEmpty { trimmed }
  }

  fun isSameAuthor(seed: CinemaSearchResult, candidate: CinemaSearchResult): Boolean {
    if (!seed.authorId.isNullOrBlank() && !candidate.authorId.isNullOrBlank()) {
      if (seed.authorId == candidate.authorId) return true
    }
    if (!seed.author.isNullOrBlank() && !candidate.author.isNullOrBlank()) {
      return seed.author.trim().equals(candidate.author.trim(), ignoreCase = true)
    }
    return false
  }

  fun rankAndFilterSeriesEpisodes(
    seed: CinemaSearchResult,
    candidates: List<CinemaSearchResult>,
    sameAuthorOnly: Boolean = false,
  ): List<CinemaSearchResult> {
    val baseTitle = extractSeriesBaseTitle(seed.title)
    val baseTokens = tokenizeTitle(baseTitle)
    val combined = (listOf(seed) + candidates).distinctBy { it.downloadUrl }

    val scored =
      combined.mapNotNull { item ->
        val isSeed = item.downloadUrl == seed.downloadUrl
        val sameAuthor = isSameAuthor(seed, item)
        if (sameAuthorOnly && !sameAuthor && !isSeed) return@mapNotNull null

        val itemBase = extractSeriesBaseTitle(item.title)
        val itemTokens = tokenizeTitle(itemBase)
        val overlap = baseTokens.count { it in itemTokens }
        val minRequiredOverlap =
          when {
            baseTokens.size <= 1 -> 1
            else -> minOf(2, baseTokens.size)
          }
        val titleMatches =
          isSeed ||
            (overlap >= minRequiredOverlap) ||
            (baseTitle.length >= 3 && item.title.contains(baseTitle, ignoreCase = true))

        if (!titleMatches && !sameAuthor) return@mapNotNull null

        val tier =
          when {
            sameAuthor && titleMatches -> 0
            titleMatches -> 1
            else -> 2
          }
        Triple(item, tier, extractEpisodeNumber(item.title) ?: Int.MAX_VALUE)
      }

    return scored
      .sortedWith(
        compareBy<Triple<CinemaSearchResult, Int, Int>>(
          { it.second },
          { it.third },
          { it.first.title.lowercase() },
        ),
      )
      .map { it.first }
  }

  private fun tokenizeTitle(title: String): Set<String> =
    Regex("""[\p{L}\p{N}]+""")
      .findAll(title.lowercase())
      .map { it.value }
      .filter { it.length >= 2 && it !in stopTokens }
      .toSet()
}

/** Network client for Rutube, Archive.org, and Browser search URL construction. */
object CinemaMetadataClient {
  private const val CONNECT_TIMEOUT_MS = 6_000
  private const val READ_TIMEOUT_MS = 10_000
  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36"
  private val activeConnections = java.util.Collections.synchronizedSet(HashSet<HttpURLConnection>())

  fun cancelActiveRequests() {
    val snapshot = synchronized(activeConnections) { activeConnections.toList() }
    snapshot.forEach { runCatching { it.disconnect() } }
  }

  fun searchRutube(query: String, perPage: Int = 20): List<CinemaSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url =
      "https://rutube.ru/api/search/video/?query=${URLEncoder.encode(clean, "UTF-8")}&page=1&per_page=$perPage"
    val json = fetchJsonText(url) ?: return emptyList()
    return CinemaJsonParser.parseRutubeJson(json)
  }

  fun searchRutubePerson(authorId: String, perPage: Int = 50): List<CinemaSearchResult> {
    val clean = authorId.trim()
    if (clean.isEmpty()) return emptyList()
    val url =
      "https://rutube.ru/api/video/person/${URLEncoder.encode(clean, "UTF-8")}/?page=1&per_page=$perPage"
    val json = fetchJsonText(url) ?: return emptyList()
    return CinemaJsonParser.parseRutubeJson(json)
  }

  private val aniLibriaApiHosts = listOf("https://anilibria.top", "https://aniliberty.top")

  fun searchAniLibria(query: String): List<CinemaSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val encoded = URLEncoder.encode(clean, "UTF-8")
    for (host in aniLibriaApiHosts) {
      val json = fetchJsonText("$host/api/v1/app/search/releases?query=$encoded") ?: continue
      val parsed = CinemaJsonParser.parseAniLibriaSearchJson(json)
      if (parsed.isNotEmpty()) return parsed
    }
    return emptyList()
  }

  fun fetchAniLibriaEpisodes(titleId: String): List<CinemaSearchResult> {
    val cleanId = titleId.trim()
    if (cleanId.isEmpty()) return emptyList()
    val encodedId = URLEncoder.encode(cleanId, "UTF-8")
    for (host in aniLibriaApiHosts) {
      val json = fetchJsonText("$host/api/v1/anime/releases/$encodedId") ?: continue
      val parsed = CinemaJsonParser.parseAniLibriaEpisodesJson(json)
      if (parsed.isNotEmpty()) return parsed
    }
    return emptyList()
  }

  fun searchArchiveOrg(query: String): List<CinemaSearchResult> {
    val clean = escapeLuceneQuery(query.trim())
    if (clean.isEmpty()) return emptyList()
    val lucene = "($clean) AND mediatype:(movies)"
    val url =
      "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(lucene, "UTF-8")}" +
        "&fl[]=identifier,title,year,creator,runtime,downloads&sort[]=downloads+desc&rows=15&page=1&output=json"
    val json = fetchJsonText(url) ?: return emptyList()
    return CinemaJsonParser.parseArchiveOrgJson(json)
  }

  internal fun escapeLuceneQuery(raw: String): String =
    raw.replace(Regex("""([+\-&|!(){}\[\]^"~*?:\\/])"""), """\\$1""")

  fun buildBrowserSearchUrl(
    query: String,
    category: CinemaCategory,
    searchEngine: BrowserSearchEngine = BrowserSearchEngine.DUCKDUCKGO,
  ): String {
    val clean = query.trim()
    val suffix =
      when (category) {
        CinemaCategory.ANIME -> " смотреть аниме онлайн"
        CinemaCategory.MOVIES -> " смотреть фильм онлайн"
        CinemaCategory.ALL -> " смотреть онлайн"
      }
    val fullQuery =
      if (clean.isEmpty()) "смотреть фильмы аниме онлайн" else "$clean$suffix"
    return "${searchEngine.queryUrlPrefix}${URLEncoder.encode(fullQuery, "UTF-8")}"
  }

  private fun fetchJsonText(urlStr: String): String? =
    runCatching {
      val conn = NetworkProxyHelper.openConnection(urlStr).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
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

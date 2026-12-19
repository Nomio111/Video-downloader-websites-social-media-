package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.URLEncoder
import java.util.Locale

/**
 * Pure-Kotlin HTTP clients & JSON/HTML parsers for additional open search providers:
 * Archive.org Audio (Music), iTunes Podcast Search API (Books/Audiobooks RSS), and VK Video.
 */
object NewSearchClients {
  private const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private const val CONNECT_TIMEOUT_MS = 7_000
  private const val READ_TIMEOUT_MS = 9_000

  fun parseArchiveAudioJson(jsonText: String): List<MusicSearchResult> {
    val root =
      runCatching { PlaylistJsonParser.JsonScanner(jsonText).parseValue() as? PlaylistJsonParser.JsonValue.Obj }
        .getOrNull()
        ?: return emptyList()
    val docs = root.obj("response")?.array("docs").orEmpty()
    return docs.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("identifier")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val title = firstText(obj, "title") ?: id
      val artist = firstText(obj, "creator")
      MusicSearchResult(
        id = "ia_audio_$id",
        title = title,
        artist = artist,
        thumbnailUrl = "https://archive.org/services/img/$id",
        downloadUrl = "https://archive.org/details/$id",
        sourceLabel = "Archive.org",
      )
    }
  }

  fun searchArchiveAudio(query: String, limit: Int = 15): List<MusicSearchResult> {
    val encoded = URLEncoder.encode("($query) AND mediatype:audio", "UTF-8")
    val url =
      "https://archive.org/advancedsearch.php?q=$encoded" +
        "&fl[]=identifier&fl[]=title&fl[]=creator&rows=$limit&output=json"
    val json = httpGetText(url) ?: return emptyList()
    return parseArchiveAudioJson(json)
  }

  fun parseItunesPodcastsJson(jsonText: String): List<BookSearchResult> {
    val root =
      runCatching { PlaylistJsonParser.JsonScanner(jsonText).parseValue() as? PlaylistJsonParser.JsonValue.Obj }
        .getOrNull()
        ?: return emptyList()
    val results = root.array("results")
    return results.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val feedUrl = obj.string("feedUrl")?.trim()?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        ?: return@mapNotNull null
      val title =
        obj.string("collectionName")?.trim()?.takeIf { it.isNotEmpty() }
          ?: obj.string("trackName")?.trim()?.takeIf { it.isNotEmpty() }
          ?: return@mapNotNull null
      val author = obj.string("artistName")?.trim()?.takeIf { it.isNotEmpty() }
      val thumb =
        obj.string("artworkUrl600")?.trim()?.takeIf { it.startsWith("http", true) }
          ?: obj.string("artworkUrl100")?.trim()?.takeIf { it.startsWith("http", true) }
      val webUrl = obj.string("collectionViewUrl")?.trim()?.takeIf { it.startsWith("http", true) } ?: feedUrl
      val id = obj.long("collectionId")?.toString() ?: feedUrl.hashCode().toString()
      BookSearchResult(
        id = "podcast_$id",
        title = title,
        author = author,
        isAudiobook = true,
        hasDownloadableChapters = true,
        thumbnailUrl = thumb,
        targetUrl = "${OpdsCatalogClient.RSS_AUDIO_PREFIX}$feedUrl",
        webUrl = webUrl,
        sourceLabel = "Podcasts",
      )
    }
  }

  fun searchItunesPodcasts(query: String, limit: Int = 15): List<BookSearchResult> {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=$limit&term=$encoded"
    val json = httpGetText(url) ?: return emptyList()
    return parseItunesPodcastsJson(json)
  }

  private val vkVideoHrefRegex =
    Regex("""href=["'](/?video(-?\d+_\d+))["'][^>]*>([^<]{2,120})<""", RegexOption.IGNORE_CASE)

  fun parseVkVideoSearchHtml(html: String): List<CinemaSearchResult> {
    val seen = HashSet<String>()
    return vkVideoHrefRegex
      .findAll(html)
      .mapNotNull { match ->
        val rawId = match.groupValues[2]
        if (!seen.add(rawId)) return@mapNotNull null
        val title =
          match.groupValues[3]
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .trim()
        if (title.length < 2) return@mapNotNull null
        CinemaSearchResult(
          id = "vk_$rawId",
          title = title,
          categoryLabel = "VK Video",
          downloadUrl = "https://vkvideo.ru/video$rawId",
          sourceLabel = "VK Video",
        )
      }
      .take(15)
      .toList()
  }

  fun buildVkVideoSearchShortcut(query: String): CinemaSearchResult {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val searchUrl = "https://vkvideo.ru/?q=$encoded"
    return CinemaSearchResult(
      id = "vk_search_${query.lowercase(Locale.US).hashCode()}",
      title = "VK Video: $query",
      author = "vkvideo.ru",
      categoryLabel = "Open in Browser",
      downloadUrl = searchUrl,
      sourceLabel = "VK Video",
    )
  }

  fun searchVkVideo(query: String): List<CinemaSearchResult> {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val html = httpGetText("https://vkvideo.ru/?q=$encoded")
    val parsed = if (!html.isNullOrBlank()) parseVkVideoSearchHtml(html) else emptyList()
    return parsed.ifEmpty { listOf(buildVkVideoSearchShortcut(query)) }
  }

  fun parseDailymotionJson(jsonText: String): List<CinemaSearchResult> {
    val root =
      runCatching { PlaylistJsonParser.JsonScanner(jsonText).parseValue() as? PlaylistJsonParser.JsonValue.Obj }
        .getOrNull()
        ?: return emptyList()
    val items = root.array("list")
    return items.mapNotNull { node ->
      val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      val id = obj.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
      val url =
        obj.string("url")?.trim()?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
          ?: "https://www.dailymotion.com/video/$id"
      val duration = obj.int("duration")?.takeIf { it > 0 }
      val thumb = obj.string("thumbnail_url")?.trim()?.takeIf { it.startsWith("http", true) }
      val owner = obj.string("owner.screenname")?.trim()?.takeIf { it.isNotEmpty() }
      CinemaSearchResult(
        id = "dm_$id",
        title = title,
        author = owner,
        categoryLabel = "Dailymotion",
        durationSeconds = duration,
        thumbnailUrl = thumb,
        downloadUrl = url,
        sourceLabel = "Dailymotion",
      )
    }
  }

  fun searchDailymotion(
    query: String,
    category: CinemaCategory = CinemaCategory.ALL,
    limit: Int = 12,
  ): List<CinemaSearchResult> {
    val lower = query.lowercase(Locale.US)
    val effectiveQuery =
      if (category == CinemaCategory.ANIME && !lower.contains("anime") && !lower.contains("аниме")) {
        "$query anime"
      } else {
        query
      }
    val encoded = URLEncoder.encode(effectiveQuery, "UTF-8")
    val url =
      "https://api.dailymotion.com/videos?search=$encoded" +
        "&fields=id,title,duration,thumbnail_url,url,owner.screenname&limit=$limit"
    val json = httpGetText(url) ?: return emptyList()
    return parseDailymotionJson(json)
  }

  private fun firstText(obj: PlaylistJsonParser.JsonValue.Obj, key: String): String? =
    when (val value = obj.fields[key]) {
      is PlaylistJsonParser.JsonValue.Str -> value.value.trim().takeIf { it.isNotEmpty() }
      is PlaylistJsonParser.JsonValue.Arr ->
        value.items.firstOrNull()?.let { (it as? PlaylistJsonParser.JsonValue.Str)?.value?.trim()?.takeIf(String::isNotEmpty) }
      else -> null
    }

  private fun httpGetText(url: String): String? =
    runCatching {
      val conn = NetworkProxyHelper.openConnection(url)
      conn.connectTimeout = CONNECT_TIMEOUT_MS
      conn.readTimeout = READ_TIMEOUT_MS
      conn.instanceFollowRedirects = true
      conn.setRequestProperty("User-Agent", USER_AGENT)
      conn.setRequestProperty("Accept", "application/json,text/html;q=0.9,*/*;q=0.8")
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
}

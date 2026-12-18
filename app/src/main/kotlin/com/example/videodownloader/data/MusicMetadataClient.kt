package com.example.videodownloader.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

enum class SpotifyEntityKind(val pathSegment: String) {
  TRACK("track"),
  ALBUM("album"),
  PLAYLIST("playlist"),
}

data class SpotifyResource(
  val kind: SpotifyEntityKind,
  val id: String,
  val canonicalUrl: String,
  val embedUrl: String,
  val oembedUrl: String,
)

/** Parses Spotify track/album/playlist links and extracts public embed/oEmbed metadata. */
object SpotifyLinkParser {
  private val nextDataRegex =
    Regex(
      """<script[^>]*id=["']__NEXT_DATA__["'][^>]*>(.*?)</script>""",
      setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

  private val spotifyUriRegex =
    Regex("""^spotify:(track|album|playlist):([A-Za-z0-9]{10,40})$""", RegexOption.IGNORE_CASE)

  fun isSpotifyUrl(rawInput: String?): Boolean {
    val trimmed = rawInput?.trim().orEmpty()
    if (trimmed.isEmpty()) return false
    if (spotifyUriRegex.matches(trimmed)) return true
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    return host == "open.spotify.com" ||
      host == "play.spotify.com" ||
      host == "spotify.link" ||
      host.endsWith(".spotify.com")
  }

  fun parseResource(rawInput: String?): SpotifyResource? {
    val trimmed = rawInput?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    spotifyUriRegex.matchEntire(trimmed)?.let { match ->
      val kind = kindFromSegment(match.groupValues[1]) ?: return null
      val id = match.groupValues[2]
      return buildResource(kind, id)
    }

    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (host != "open.spotify.com" && host != "play.spotify.com" && host != "spotify.com" && host != "m.spotify.com") {
      return null
    }

    val segments =
      uri.path.orEmpty()
        .split('/')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    // Handle optional locale/embed prefixes such as /intl-ru/track/<id> or /embed/playlist/<id>.
    val cleanSegments =
      segments.dropWhile { seg ->
        seg.equals("embed", ignoreCase = true) || seg.startsWith("intl-", ignoreCase = true)
      }
    if (cleanSegments.size < 2) return null

    val kind = kindFromSegment(cleanSegments[0]) ?: return null
    val id = cleanSegments[1].substringBefore('?').trim()
    if (!id.matches(Regex("[A-Za-z0-9]{10,40}"))) return null
    return buildResource(kind, id)
  }

  fun parseEmbedHtml(html: String, sourceUrl: String): MusicCollectionResult? {
    val match = nextDataRegex.find(html) ?: return null
    val jsonText = match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val root = PlaylistJsonParser.JsonScanner(jsonText).parseValue() as? PlaylistJsonParser.JsonValue.Obj
      ?: return null

    val entity =
      root.obj("props")
        ?.obj("pageProps")
        ?.obj("state")
        ?.obj("data")
        ?.obj("entity")
        ?: return null

    val entityType = entity.string("type")?.lowercase().orEmpty()
    val entityName = entity.string("name")?.trim().orEmpty()
    val coverUrl = extractEmbedCoverUrl(entity)

    val rawTrackList = entity.array("trackList")
    if (rawTrackList.isNotEmpty()) {
      val tracks =
        rawTrackList.mapNotNull { node ->
          val obj = node as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
          val trackTitle = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val artist = obj.string("subtitle")?.trim()?.takeIf { it.isNotEmpty() }
          val durationSec = obj.long("duration")?.let { (it / 1000L).toInt().takeIf { d -> d > 0 } }
          val trackUri = obj.string("uri")?.trim()
          val trackId = trackUri?.substringAfterLast(':')?.takeIf { it.isNotEmpty() } ?: "$artist-$trackTitle"
          val trackWebUrl =
            if (trackUri != null && trackUri.startsWith("spotify:track:")) {
              "https://open.spotify.com/track/${trackUri.substringAfterLast(':')}"
            } else {
              sourceUrl
            }
          MusicSearchResult(
            id = trackId,
            title = trackTitle,
            artist = artist,
            album = if (entityType == "album") entityName.ifEmpty { null } else null,
            durationSeconds = durationSec,
            thumbnailUrl = coverUrl,
            downloadUrl = buildMusicSearchSpec(title = trackTitle, artist = artist),
            isSpotifySource = true,
            sourceLabel = "Spotify",
          )
        }
      if (tracks.isEmpty()) return null
      return MusicCollectionResult(
        collectionTitle = entityName.ifEmpty { "Spotify" },
        tracks = tracks,
        isSpotifyCollection = tracks.size > 1 || entityType == "album" || entityType == "playlist",
        isTruncated = rawTrackList.size >= 100,
      )
    }

    // Single track entity shape.
    val trackTitle =
      (entity.string("name") ?: entity.string("title"))?.trim()?.takeIf { it.isNotEmpty() }
        ?: return null
    val artists =
      entity.array("artists").mapNotNull { item ->
        (item as? PlaylistJsonParser.JsonValue.Obj)?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
      }
    val artistStr =
      artists.joinToString(", ").ifEmpty { entity.string("subtitle")?.trim().orEmpty() }.ifEmpty { null }
    val durationSec = entity.long("duration")?.let { (it / 1000L).toInt().takeIf { d -> d > 0 } }
    val albumName = entity.obj("albumOfTrack")?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
    val trackId = entity.string("id")?.trim()?.takeIf { it.isNotEmpty() } ?: sourceUrl

    return MusicCollectionResult(
      collectionTitle = trackTitle,
      tracks =
        listOf(
          MusicSearchResult(
            id = trackId,
            title = trackTitle,
            artist = artistStr,
            album = albumName,
            durationSeconds = durationSec,
            thumbnailUrl = coverUrl,
            downloadUrl = buildMusicSearchSpec(title = trackTitle, artist = artistStr),
            isSpotifySource = true,
            sourceLabel = "Spotify",
          ),
        ),
      isSpotifyCollection = false,
    )
  }

  fun parseOEmbedJson(jsonText: String, sourceUrl: String): MusicSearchResult? {
    val root = PlaylistJsonParser.JsonScanner(jsonText.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Obj
      ?: return null
    val rawTitle = root.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val thumb = root.string("thumbnail_url")?.trim()?.takeIf { it.startsWith("http") }
    val (artist, title) = MusicSearchJsonParser.splitArtistAndTitle(rawTitle, fallbackArtist = null)
    return MusicSearchResult(
      id = sourceUrl,
      title = title,
      artist = artist,
      thumbnailUrl = thumb,
      downloadUrl = buildMusicSearchSpec(title = title, artist = artist),
      isSpotifySource = true,
      sourceLabel = "Spotify",
    )
  }

  const val MUSIC_SEARCH_PREFIX = "musicsearch:"

  fun buildMusicSearchSpec(title: String, artist: String?): String {
    val query =
      listOfNotNull(artist?.trim()?.takeIf { it.isNotEmpty() }, title.trim())
        .joinToString(" - ")
        .trim()
    return "$MUSIC_SEARCH_PREFIX$query"
  }

  fun extractMusicSearchQuery(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (!trimmed.startsWith(MUSIC_SEARCH_PREFIX, ignoreCase = true)) return null
    return trimmed.substring(MUSIC_SEARCH_PREFIX.length).trim().takeIf { it.isNotEmpty() }
  }

  fun buildYouTubeAudioSearchSpec(title: String, artist: String?): String {
    val query =
      listOfNotNull(artist?.trim()?.takeIf { it.isNotEmpty() }, title.trim())
        .joinToString(" - ")
        .trim()
    return "ytsearch1:$query audio"
  }

  fun buildYouTubeMusicSearchSpec(title: String, artist: String?, limit: Int = 5): String {
    val query =
      listOfNotNull(artist?.trim()?.takeIf { it.isNotEmpty() }, title.trim())
        .joinToString(" - ")
        .trim()
    return "ytmsearch$limit:$query"
  }

  private fun extractEmbedCoverUrl(entity: PlaylistJsonParser.JsonValue.Obj): String? {
    val images = entity.obj("visualIdentity")?.array("image").orEmpty()
    for (item in images.reversed()) {
      val url = (item as? PlaylistJsonParser.JsonValue.Obj)?.string("url")?.trim()
      if (!url.isNullOrBlank() && url.startsWith("http")) return url
    }
    return entity.obj("coverArt")
      ?.array("sources")
      ?.lastOrNull()
      ?.let { (it as? PlaylistJsonParser.JsonValue.Obj)?.string("url") }
      ?.takeIf { it.startsWith("http") }
  }

  private fun kindFromSegment(seg: String): SpotifyEntityKind? =
    when (seg.lowercase()) {
      "track" -> SpotifyEntityKind.TRACK
      "album" -> SpotifyEntityKind.ALBUM
      "playlist" -> SpotifyEntityKind.PLAYLIST
      else -> null
    }

  private fun buildResource(kind: SpotifyEntityKind, id: String): SpotifyResource {
    val canonical = "https://open.spotify.com/${kind.pathSegment}/$id"
    val encodedCanonical = URLEncoder.encode(canonical, "UTF-8")
    return SpotifyResource(
      kind = kind,
      id = id,
      canonicalUrl = canonical,
      embedUrl = "https://open.spotify.com/embed/${kind.pathSegment}/$id",
      oembedUrl = "https://open.spotify.com/oembed?url=$encodedCanonical",
    )
  }
}

/** Parses yt-dlp search JSON (scsearchN / ytsearchN) into clean MusicSearchResult cards. */
object MusicSearchJsonParser {
  private val noisySuffixRegex =
    Regex(
      """\s*[\[(](?:official\s+(?:music\s+)?(?:video|audio|lyric\s*video|visualizer)|lyrics?|audio|hd|4k(?:\s+upgrade|\s+remaster(?:ed)?)?|hq|explicit|remastered(?:\s+\d{4})?)[\])]""",
      RegexOption.IGNORE_CASE,
    )

  private val dashSeparators = listOf(" - ", " – ", " — ")

  fun parseSearchResults(jsonText: String): List<MusicSearchResult> {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return emptyList()
    val root = PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Obj
      ?: return emptyList()
    val rootExtractor = root.string("extractor")?.trim().orEmpty()
    val entries = root.array("entries")
    val parsed =
      entries.mapNotNull { item ->
        val obj = item as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val id = obj.string("id")?.trim().orEmpty()
        val rawUrl = obj.string("webpage_url")?.trim() ?: obj.string("url")?.trim().orEmpty()
        val entryExtractor = (obj.string("ie_key") ?: obj.string("extractor") ?: rootExtractor).trim()
        val isSoundCloud =
          isSoundCloudUrl(rawUrl) || entryExtractor.contains("soundcloud", ignoreCase = true)
        val isYouTube =
          isYouTubeUrl(rawUrl) || entryExtractor.contains("youtube", ignoreCase = true)

        val resolvedUrl =
          when {
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            !isSoundCloud && id.isNotEmpty() -> "https://www.youtube.com/watch?v=$id"
            else -> return@mapNotNull null
          }
        val rawTitle = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val explicitTrack = obj.string("track")?.trim()?.takeIf { it.isNotEmpty() }
        val explicitArtist =
          (obj.string("artist") ?: obj.string("creator"))?.trim()?.takeIf { it.isNotEmpty() }
        val uploader =
          (obj.string("uploader") ?: obj.string("channel"))
            ?.trim()
            ?.removeSuffix(" - Topic")
            ?.takeIf { it.isNotEmpty() }
        val (artist, title) =
          when {
            explicitTrack != null &&
              explicitArtist == null &&
              dashSeparators.any { explicitTrack.contains(it) } ->
              splitArtistAndTitle(explicitTrack, fallbackArtist = uploader)
            explicitTrack != null ->
              (explicitArtist ?: uploader) to cleanTitle(explicitTrack)
            else ->
              splitArtistAndTitle(rawTitle, fallbackArtist = explicitArtist ?: uploader)
          }

        val duration = obj.int("duration")?.takeIf { it > 0 }
        val thumb =
          obj.string("thumbnail")?.takeIf { it.startsWith("http") }
            ?: obj.array("thumbnails")
              .lastOrNull()
              ?.let { (it as? PlaylistJsonParser.JsonValue.Obj)?.string("url") }
              ?.takeIf { it.startsWith("http") }

        val sourceLabel =
          when {
            isSoundCloud -> "SoundCloud"
            isYouTube -> "YouTube"
            else -> null
          }

        MusicSearchResult(
          id = id.ifEmpty { resolvedUrl },
          title = title,
          artist = artist,
          album = obj.string("album")?.trim()?.takeIf { it.isNotEmpty() },
          durationSeconds = duration,
          thumbnailUrl = thumb,
          downloadUrl = resolvedUrl,
          isSpotifySource = false,
          sourceLabel = sourceLabel,
        )
      }

    // Filter out SoundCloud Go+ 30-second preview snippets whenever longer full tracks exist.
    val hasFullLengthTrack = parsed.any { !isLikelyPreviewClip(it) }
    return if (hasFullLengthTrack) {
      parsed.filterNot { isLikelyPreviewClip(it) && it.sourceLabel == "SoundCloud" }
    } else {
      parsed
    }
  }

  internal fun isLikelyPreviewClip(track: MusicSearchResult): Boolean {
    val dur = track.durationSeconds ?: return false
    return dur in 1..32
  }

  fun splitArtistAndTitle(rawTitle: String, fallbackArtist: String?): Pair<String?, String> {
    val cleaned = cleanTitle(rawTitle)
    val dashSep = listOf(" - ", " – ", " — ").firstOrNull { cleaned.contains(it) }
    if (dashSep != null) {
      val sepIdx = cleaned.indexOf(dashSep)
      val left = cleaned.substring(0, sepIdx).trim()
      val right = cleaned.substring(sepIdx + dashSep.length).trim()
      if (left.isNotEmpty() && right.isNotEmpty()) {
        // When title ends with " – Channel" and matches uploader, keep left as track title.
        if (fallbackArtist != null && right.equals(fallbackArtist.trim(), ignoreCase = true)) {
          return fallbackArtist to left
        }
        return left to right
      }
    }
    return fallbackArtist to cleaned
  }

  private fun cleanTitle(raw: String): String =
    raw.replace(noisySuffixRegex, "").replace(Regex("""\s{2,}"""), " ").trim()
}

/** Parses LRCLIB JSON responses into synced/plain lyrics. */
object LyricsJsonParser {
  fun parseGetResponse(jsonText: String): LyricsData? {
    val obj =
      PlaylistJsonParser.JsonScanner(jsonText.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Obj
        ?: return null
    val synced = obj.string("syncedLyrics")?.trim()?.takeIf { it.isNotEmpty() }
    val plain = obj.string("plainLyrics")?.trim()?.takeIf { it.isNotEmpty() }
    if (synced == null && plain == null) return null
    return LyricsData(syncedLrc = synced, plainText = plain)
  }

  fun parseSearchResponse(jsonText: String, targetDurationSeconds: Int?): LyricsData? {
    val arr =
      PlaylistJsonParser.JsonScanner(jsonText.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Arr
        ?: return null
    val candidates =
      arr.items.mapNotNull { item ->
        val obj = item as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val synced = obj.string("syncedLyrics")?.trim()?.takeIf { it.isNotEmpty() }
        val plain = obj.string("plainLyrics")?.trim()?.takeIf { it.isNotEmpty() }
        if (synced == null && plain == null) return@mapNotNull null
        val duration = obj.int("duration")
        Triple(LyricsData(syncedLrc = synced, plainText = plain), duration, synced != null)
      }
    if (candidates.isEmpty()) return null
    return candidates
      .minWithOrNull(
        compareBy<Triple<LyricsData, Int?, Boolean>>(
          { (_, dur, _) ->
            if (targetDurationSeconds != null && dur != null) abs(dur - targetDurationSeconds) else 1_000
          },
          { (_, _, hasSynced) -> if (hasSynced) 0 else 1 },
        ),
      )
      ?.first
  }
}

/** Parses Deezer public REST API responses and deezer.com URLs. */
object DeezerLinkParser {
  private val deezerUrlRegex =
    Regex("""https?://(?:www\.)?deezer\.com/(?:[a-z]{2}(?:-[a-z]{2})?/)?(track|album|playlist)/(\d+)""", RegexOption.IGNORE_CASE)

  fun isDeezerUrl(rawInput: String?): Boolean {
    val trimmed = rawInput?.trim().orEmpty()
    if (trimmed.isEmpty()) return false
    return deezerUrlRegex.containsMatchIn(trimmed)
  }

  fun parseUrl(rawInput: String?): Pair<String, String>? {
    val match = deezerUrlRegex.find(rawInput?.trim().orEmpty()) ?: return null
    val kind = match.groupValues[1].lowercase()
    val id = match.groupValues[2]
    return kind to id
  }

  fun parseSearchTracksJson(jsonText: String): List<MusicSearchResult> {
    val root =
      PlaylistJsonParser.JsonScanner(jsonText.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Obj
        ?: return emptyList()
    return parseTrackArray(root.array("data"), collectionAlbum = null, collectionCover = null)
  }

  fun parseCollectionJson(jsonText: String, kind: String): MusicCollectionResult? {
    val root =
      PlaylistJsonParser.JsonScanner(jsonText.trim()).parseValue() as? PlaylistJsonParser.JsonValue.Obj
        ?: return null
    return when (kind) {
      "track" -> {
        val track = parseTrackObj(root, fallbackAlbum = null, fallbackCover = null) ?: return null
        MusicCollectionResult(
          collectionTitle = track.title,
          tracks = listOf(track),
          isSpotifyCollection = false,
        )
      }
      "album" -> {
        val albumTitle = root.string("title")?.trim()?.takeIf { it.isNotEmpty() }
        val cover =
          root.string("cover_xl")?.takeIf { it.startsWith("http") }
            ?: root.string("cover_big")?.takeIf { it.startsWith("http") }
            ?: root.string("cover_medium")?.takeIf { it.startsWith("http") }
        val trackArr = root.obj("tracks")?.array("data").orEmpty()
        val tracks = parseTrackArray(trackArr, collectionAlbum = albumTitle, collectionCover = cover)
        if (tracks.isEmpty()) return null
        MusicCollectionResult(
          collectionTitle = albumTitle ?: "Deezer Album",
          tracks = tracks,
          isSpotifyCollection = tracks.size > 1,
        )
      }
      "playlist" -> {
        val title = root.string("title")?.trim()?.takeIf { it.isNotEmpty() }
        val cover =
          root.string("picture_xl")?.takeIf { it.startsWith("http") }
            ?: root.string("picture_big")?.takeIf { it.startsWith("http") }
            ?: root.string("picture_medium")?.takeIf { it.startsWith("http") }
        val trackArr = root.obj("tracks")?.array("data").orEmpty()
        val tracks = parseTrackArray(trackArr, collectionAlbum = null, collectionCover = cover)
        if (tracks.isEmpty()) return null
        MusicCollectionResult(
          collectionTitle = title ?: "Deezer Playlist",
          tracks = tracks,
          isSpotifyCollection = tracks.size > 1,
        )
      }
      else -> null
    }
  }

  private fun parseTrackArray(
    arr: List<PlaylistJsonParser.JsonValue>,
    collectionAlbum: String?,
    collectionCover: String?,
  ): List<MusicSearchResult> =
    arr.mapNotNull { item ->
      val obj = item as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
      parseTrackObj(obj, fallbackAlbum = collectionAlbum, fallbackCover = collectionCover)
    }

  private fun parseTrackObj(
    obj: PlaylistJsonParser.JsonValue.Obj,
    fallbackAlbum: String?,
    fallbackCover: String?,
  ): MusicSearchResult? {
    val title = obj.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val id = obj.long("id")?.toString() ?: obj.string("id")?.trim() ?: title
    val artist = obj.obj("artist")?.string("name")?.trim()?.takeIf { it.isNotEmpty() }
    val albumObj = obj.obj("album")
    val album = albumObj?.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackAlbum
    val duration = obj.int("duration")?.takeIf { it > 0 }
    val cover =
      albumObj?.string("cover_xl")?.takeIf { it.startsWith("http") }
        ?: albumObj?.string("cover_big")?.takeIf { it.startsWith("http") }
        ?: albumObj?.string("cover_medium")?.takeIf { it.startsWith("http") }
        ?: fallbackCover
    return MusicSearchResult(
      id = "dz_$id",
      title = title,
      artist = artist,
      album = album,
      durationSeconds = duration,
      thumbnailUrl = cover,
      downloadUrl = SpotifyLinkParser.buildMusicSearchSpec(title = title, artist = artist),
      isSpotifySource = false,
      sourceLabel = "Deezer",
    )
  }
}

/** Network helpers for Spotify, Deezer metadata resolution and LRCLIB lyrics fetching. */
object MusicMetadataClient {
  private const val CONNECT_TIMEOUT_MS = 6_000
  private const val READ_TIMEOUT_MS = 8_000
  private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36"
  private const val LRCLIB_UA = "VideoDownloaderAndroid/1.9 (https://github.com/Nomio111/Video-downloader-websites-social-media-)"
  private val activeConnections = java.util.Collections.synchronizedSet(HashSet<HttpURLConnection>())

  fun cancelActiveRequests() {
    val snapshot = synchronized(activeConnections) { activeConnections.toList() }
    snapshot.forEach { runCatching { it.disconnect() } }
  }

  fun searchDeezer(query: String): List<MusicSearchResult> {
    val clean = query.trim()
    if (clean.isEmpty()) return emptyList()
    val url = "https://api.deezer.com/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=15"
    val json = fetchUrlText(url) ?: return emptyList()
    return DeezerLinkParser.parseSearchTracksJson(json)
  }

  fun resolveDeezerUrl(rawUrl: String): MusicCollectionResult? {
    val (kind, id) = DeezerLinkParser.parseUrl(rawUrl) ?: return null
    val url = "https://api.deezer.com/$kind/$id"
    val json = fetchUrlText(url) ?: return null
    return DeezerLinkParser.parseCollectionJson(json, kind)
  }

  fun resolveSpotifyCollection(rawInput: String): MusicCollectionResult? {
    val resolvedUrl = resolveRedirectIfShortSpotifyUrl(rawInput.trim())
    val resource = SpotifyLinkParser.parseResource(resolvedUrl) ?: return null

    // 1. Fetch public embed page HTML containing track or album/playlist trackList JSON.
    val embedHtml = fetchUrlText(resource.embedUrl)
    if (!embedHtml.isNullOrBlank()) {
      SpotifyLinkParser.parseEmbedHtml(embedHtml, resource.canonicalUrl)?.let { return it }
    }

    // 2. Fallback to Spotify oEmbed for single-track title + cover artwork.
    val oembedJson = fetchUrlText(resource.oembedUrl)
    if (!oembedJson.isNullOrBlank()) {
      SpotifyLinkParser.parseOEmbedJson(oembedJson, resource.canonicalUrl)?.let { single ->
        return MusicCollectionResult(
          collectionTitle = single.title,
          tracks = listOf(single),
          isSpotifyCollection = false,
        )
      }
    }
    return null
  }

  fun fetchLyrics(
    title: String,
    artist: String?,
    album: String?,
    durationSeconds: Int?,
  ): LyricsData? {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) return null
    val cleanArtist = artist?.trim()?.takeIf { it.isNotEmpty() }

    if (cleanArtist != null) {
      val getUrl =
        buildString {
          append("https://lrclib.net/api/get?artist_name=")
          append(URLEncoder.encode(cleanArtist, "UTF-8"))
          append("&track_name=")
          append(URLEncoder.encode(cleanTitle, "UTF-8"))
          if (!album.isNullOrBlank()) {
            append("&album_name=")
            append(URLEncoder.encode(album.trim(), "UTF-8"))
          }
          if (durationSeconds != null && durationSeconds > 0) {
            append("&duration=")
            append(durationSeconds)
          }
        }
      fetchUrlText(getUrl, userAgent = LRCLIB_UA)?.let { json ->
        LyricsJsonParser.parseGetResponse(json)?.let { return it }
      }
    }

    val query = listOfNotNull(cleanArtist, cleanTitle).joinToString(" ")
    val searchUrl = "https://lrclib.net/api/search?q=${URLEncoder.encode(query, "UTF-8")}"
    val searchJson = fetchUrlText(searchUrl, userAgent = LRCLIB_UA) ?: return null
    return LyricsJsonParser.parseSearchResponse(searchJson, targetDurationSeconds = durationSeconds)
  }

  private fun resolveRedirectIfShortSpotifyUrl(rawUrl: String): String {
    val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull().orEmpty()
    if (host != "spotify.link" && !host.endsWith(".app.goo.gl")) return rawUrl
    return runCatching {
      val conn = NetworkProxyHelper.openConnection(rawUrl).apply {
        instanceFollowRedirects = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", DESKTOP_UA)
      }
      activeConnections.add(conn)
      try {
        conn.responseCode
        conn.url.toString()
      } finally {
        activeConnections.remove(conn)
        conn.disconnect()
      }
    }.getOrDefault(rawUrl)
  }

  private fun fetchUrlText(
    urlStr: String,
    userAgent: String = DESKTOP_UA,
  ): String? =
    runCatching {
      val conn = NetworkProxyHelper.openConnection(urlStr).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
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

/** Builds shlex-safe FFmpeg Metadata postprocessor arguments for yt-dlp. */
object AudioTagBuilder {
  fun sanitizeFfmpegTagValue(raw: String, maxLength: Int = 6_000): String =
    raw
      .replace("\r", "")
      .replace('\\', '/')
      .replace('"', '\'')
      .trim()
      .let { if (it.length > maxLength) it.take(maxLength) else it }

  fun buildMetadataPostprocessorArg(
    metadata: MusicTrackMetadata?,
    lyrics: LyricsData?,
  ): String? {
    val args = mutableListOf<String>()
    metadata?.title?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }?.let {
      args += "-metadata"
      args += "title=\"${sanitizeFfmpegTagValue(it, 240)}\""
    }
    metadata?.artist?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }?.let {
      args += "-metadata"
      args += "artist=\"${sanitizeFfmpegTagValue(it, 240)}\""
    }
    metadata?.album?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }?.let {
      args += "-metadata"
      args += "album=\"${sanitizeFfmpegTagValue(it, 240)}\""
    }
    val lyricsBody = lyrics?.plainText?.takeIf { it.isNotBlank() } ?: lyrics?.syncedLrc
    if (!lyricsBody.isNullOrBlank()) {
      args += "-metadata"
      args += "lyrics=\"${sanitizeFfmpegTagValue(lyricsBody, 6_000)}\""
    }
    if (args.isEmpty()) return null
    return "Metadata:${args.joinToString(" ")}"
  }
}

/** Ranks SoundCloud/music candidates to avoid 30s Go+ previews and unwanted remixes. */
object MusicTrackMatcher {
  private val derivativeKeywords =
    listOf(
      "remix",
      "slowed",
      "reverb",
      "nightcore",
      "8d",
      "karaoke",
      "instrumental",
      "sped up",
      "cover",
      "live",
    )

  fun rankCandidates(
    candidates: List<MusicSearchResult>,
    query: String,
    targetDurationSeconds: Int? = null,
    excludedUrls: Set<String> = emptySet(),
  ): List<MusicSearchResult> {
    val available = candidates.filter { it.downloadUrl.isNotBlank() && it.downloadUrl !in excludedUrls }
    if (available.isEmpty()) return emptyList()

    val hasFullLength = available.any { !MusicSearchJsonParser.isLikelyPreviewClip(it) }
    val pool =
      if (hasFullLength) {
        available.filterNot(MusicSearchJsonParser::isLikelyPreviewClip)
      } else {
        available
      }

    val lowerQuery = query.lowercase()
    val queryTokens =
      lowerQuery
        .split(Regex("""[^\p{L}\p{N}]+"""))
        .filter { it.length >= 2 }

    return pool.sortedWith(
      compareBy<MusicSearchResult>(
        { candidate ->
          val haystack = "${candidate.artist.orEmpty()} ${candidate.title}".lowercase()
          val unwantedDerivative =
            derivativeKeywords.any { kw -> haystack.contains(kw) && !lowerQuery.contains(kw) }
          if (unwantedDerivative) 1 else 0
        },
        { candidate ->
          val dur = candidate.durationSeconds
          if (targetDurationSeconds != null && targetDurationSeconds > 0 && dur != null && dur > 0) {
            abs(dur - targetDurationSeconds)
          } else {
            45
          }
        },
        { candidate ->
          val haystack = "${candidate.artist.orEmpty()} ${candidate.title}".lowercase()
          val unmatched = queryTokens.count { token -> !haystack.contains(token) }
          unmatched
        },
      ),
    )
  }
}

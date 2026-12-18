package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicMetadataClientTest {

  @Test
  fun spotifyLinkParserHandlesTrackAlbumPlaylistLocaleAndUriFormats() {
    assertTrue(SpotifyLinkParser.isSpotifyUrl("https://open.spotify.com/track/3n3Ppam7vgaVa1iaRUc9Lp"))
    assertTrue(SpotifyLinkParser.isSpotifyUrl("https://spotify.link/abc123XYZ"))
    assertTrue(SpotifyLinkParser.isSpotifyUrl("spotify:track:3n3Ppam7vgaVa1iaRUc9Lp"))
    assertFalse(SpotifyLinkParser.isSpotifyUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

    val track =
      SpotifyLinkParser.parseResource(
        "https://open.spotify.com/intl-ru/track/3n3Ppam7vgaVa1iaRUc9Lp?si=deadbeef",
      )
    assertNotNull(track)
    assertEquals(SpotifyEntityKind.TRACK, track?.kind)
    assertEquals("3n3Ppam7vgaVa1iaRUc9Lp", track?.id)
    assertEquals(
      "https://open.spotify.com/embed/track/3n3Ppam7vgaVa1iaRUc9Lp",
      track?.embedUrl,
    )

    val playlist = SpotifyLinkParser.parseResource("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M")
    assertEquals(SpotifyEntityKind.PLAYLIST, playlist?.kind)

    val uriRes = SpotifyLinkParser.parseResource("spotify:album:4aawyAB9vmqN3uQ7FjRGTy")
    assertEquals(SpotifyEntityKind.ALBUM, uriRes?.kind)
    assertEquals("4aawyAB9vmqN3uQ7FjRGTy", uriRes?.id)
  }

  @Test
  fun spotifyEmbedParserExtractsSingleTrackAndAlbumTrackList() {
    val trackHtml =
      """
      <html><head></head><body>
      <script id="__NEXT_DATA__" type="application/json">{
        "props": { "pageProps": { "state": { "data": { "entity": {
          "type": "track",
          "id": "track123",
          "name": "Mr. Brightside",
          "duration": 222973,
          "artists": [{"name": "The Killers"}],
          "albumOfTrack": {"name": "Hot Fuss"},
          "visualIdentity": {"image": [{"url": "https://i.scdn.co/image/cover.jpg"}]}
        }}}}}
      }</script>
      </body></html>
      """.trimIndent()

    val singleResult = SpotifyLinkParser.parseEmbedHtml(trackHtml, "https://open.spotify.com/track/track123")
    assertNotNull(singleResult)
    assertFalse(singleResult!!.isSpotifyCollection)
    assertEquals(1, singleResult.tracks.size)
    val track = singleResult.tracks.first()
    assertEquals("Mr. Brightside", track.title)
    assertEquals("The Killers", track.artist)
    assertEquals("Hot Fuss", track.album)
    assertEquals(222, track.durationSeconds)
    assertEquals("https://i.scdn.co/image/cover.jpg", track.thumbnailUrl)
    assertEquals("musicsearch:The Killers - Mr. Brightside", track.downloadUrl)
    assertEquals("The Killers - Mr. Brightside", SpotifyLinkParser.extractMusicSearchQuery(track.downloadUrl))
    assertEquals("Spotify", track.sourceLabel)
    assertTrue(track.isSpotifySource)

    val playlistHtml =
      """
      <script id="__NEXT_DATA__" type="application/json">{
        "props": { "pageProps": { "state": { "data": { "entity": {
          "type": "playlist",
          "name": "Coding Beats",
          "visualIdentity": {"image": [{"url": "https://i.scdn.co/image/pl.jpg"}]},
          "trackList": [
            {"title": "Numb", "subtitle": "Linkin Park", "duration": 185000, "uri": "spotify:track:t1"},
            {"title": "In The End", "subtitle": "Linkin Park", "duration": 216000, "uri": "spotify:track:t2"}
          ]
        }}}}}
      }</script>
      """.trimIndent()

    val playlistResult =
      SpotifyLinkParser.parseEmbedHtml(playlistHtml, "https://open.spotify.com/playlist/pl1")
    assertNotNull(playlistResult)
    assertTrue(playlistResult!!.isSpotifyCollection)
    assertEquals("Coding Beats", playlistResult.collectionTitle)
    assertEquals(2, playlistResult.tracks.size)
    assertEquals("Linkin Park", playlistResult.tracks[0].artist)
    assertEquals("In The End", playlistResult.tracks[1].title)

    val oembed =
      SpotifyLinkParser.parseOEmbedJson(
        """{"title": "Daft Punk - Get Lucky", "thumbnail_url": "https://i.scdn.co/image/dl.jpg"}""",
        "https://open.spotify.com/track/abc",
      )
    assertEquals("Daft Punk", oembed?.artist)
    assertEquals("Get Lucky", oembed?.title)
  }

  @Test
  fun musicSearchJsonParserCleansArtistAndTitle() {
    val searchJson =
      """
      {
        "entries": [
          {
            "id": "kXYiU_JCYtU",
            "title": "Numb (Official Music Video) [4K UPGRADE] – Linkin Park",
            "uploader": "Linkin Park",
            "duration": 188,
            "thumbnails": [{"url": "https://i.ytimg.com/vi/kXYiU_JCYtU/hqdefault.jpg"}]
          },
          {
            "id": "abc123",
            "webpage_url": "https://www.youtube.com/watch?v=abc123",
            "title": "Daft Punk - Harder Better Faster Stronger (Official Audio)",
            "channel": "Daft Punk - Topic",
            "duration": 225,
            "thumbnail": "https://i.ytimg.com/vi/abc123/hqdefault.jpg"
          }
        ]
      }
      """.trimIndent()

    val results = MusicSearchJsonParser.parseSearchResults(searchJson)
    assertEquals(2, results.size)
    assertEquals("Linkin Park", results[0].artist)
    assertEquals("Numb", results[0].title)
    assertEquals("https://www.youtube.com/watch?v=kXYiU_JCYtU", results[0].downloadUrl)
    assertEquals("Daft Punk", results[1].artist)
    assertEquals("Harder Better Faster Stronger", results[1].title)
    assertEquals("YouTube", results[1].sourceLabel)
  }

  @Test
  fun musicSearchJsonParserHandlesSoundCloudSplitsCombinedTrackAndFilters30sPreviews() {
    val scJson =
      """
      {
        "extractor": "soundcloud:search",
        "entries": [
          {
            "id": "43113293",
            "title": "Король и Шут - Кукла Колдуна",
            "track": "Король и Шут - Кукла Колдуна",
            "uploader": "ZuZuShKa",
            "duration": 204.086,
            "webpage_url": "https://soundcloud.com/user7001700/d0filyv88len",
            "url": "https://api.soundcloud.com/tracks/soundcloud%3Atracks%3A43113293"
          },
          {
            "id": "305338425",
            "title": "Кукла колдуна (Preview)",
            "uploader": "Official",
            "duration": 30.0,
            "webpage_url": "https://soundcloud.com/official/snip"
          }
        ]
      }
      """.trimIndent()

    val results = MusicSearchJsonParser.parseSearchResults(scJson)
    assertEquals(1, results.size)
    assertEquals("Король и Шут", results[0].artist)
    assertEquals("Кукла Колдуна", results[0].title)
    assertEquals(204, results[0].durationSeconds)
    assertEquals("SoundCloud", results[0].sourceLabel)
    assertEquals("https://soundcloud.com/user7001700/d0filyv88len", results[0].downloadUrl)
  }

  @Test
  fun musicTrackMatcherPrefersMatchingDurationAndPenalizesRemixes() {
    val remix =
      MusicSearchResult(
        id = "1",
        title = "Believer (Slowed + Reverb Remix)",
        artist = "Imagine Dragons",
        durationSeconds = 204,
        downloadUrl = "https://soundcloud.com/a/remix",
        sourceLabel = "SoundCloud",
      )
    val preview =
      MusicSearchResult(
        id = "2",
        title = "Believer",
        artist = "Imagine Dragons",
        durationSeconds = 30,
        downloadUrl = "https://soundcloud.com/a/preview",
        sourceLabel = "SoundCloud",
      )
    val studio =
      MusicSearchResult(
        id = "3",
        title = "Believer",
        artist = "Imagine Dragons",
        durationSeconds = 202,
        downloadUrl = "https://soundcloud.com/a/studio",
        sourceLabel = "SoundCloud",
      )
    val drmExcluded =
      MusicSearchResult(
        id = "4",
        title = "Believer",
        artist = "Imagine Dragons",
        durationSeconds = 203,
        downloadUrl = "https://soundcloud.com/a/drm",
        sourceLabel = "SoundCloud",
      )

    val ranked =
      MusicTrackMatcher.rankCandidates(
        candidates = listOf(remix, preview, drmExcluded, studio),
        query = "Imagine Dragons - Believer",
        targetDurationSeconds = 204,
        excludedUrls = setOf("https://soundcloud.com/a/drm"),
      )

    assertEquals(listOf(studio, remix), ranked)
  }

  @Test
  fun urlAndErrorHelpersClassifySourcesAndDrmMessages() {
    assertTrue(isYouTubeTarget("ytsearch1:Numb"))
    assertTrue(isYouTubeTarget("https://music.youtube.com/watch?v=kXYiU_JCYtU"))
    assertFalse(isYouTubeTarget("https://soundcloud.com/user/track"))
    assertTrue(isSoundCloudUrl("scsearch8:Numb"))
    assertTrue(isSoundCloudUrl("https://soundcloud.com/artist/song"))

    val drmMsg = formatDownloadError("ERROR: [soundcloud] 1418: This video is DRM protected")
    assertTrue(drmMsg.contains("DRM-protected"))
    assertTrue(drmMsg.contains("SoundCloud Go+"))
  }

  @Test
  fun lyricsParserSelectsSyncedAndClosestDurationAndBuildsSafeFfmpegTags() {
    val getJson =
      """{"syncedLyrics": "[00:12.00] Hello\n[00:16.50] World", "plainLyrics": "Hello\nWorld"}"""
    val direct = LyricsJsonParser.parseGetResponse(getJson)
    assertNotNull(direct?.syncedLrc)
    assertEquals("Hello\nWorld", direct?.plainText)

    val searchJson =
      """
      [
        {"duration": 120, "plainLyrics": "Wrong song"},
        {"duration": 186, "syncedLyrics": "[00:05.00] Exact match", "plainLyrics": "Exact match"}
      ]
      """.trimIndent()
    val picked = LyricsJsonParser.parseSearchResponse(searchJson, targetDurationSeconds = 188)
    assertEquals("[00:05.00] Exact match", picked?.syncedLrc)

    val ppa =
      AudioTagBuilder.buildMetadataPostprocessorArg(
        metadata =
          MusicTrackMetadata(
            title = "Song \"One\"\nLive",
            artist = "Artist\\Band\r\nFeat",
            album = "Greatest\nHits",
          ),
        lyrics = picked,
      )
    assertNotNull(ppa)
    assertTrue(ppa!!.startsWith("Metadata:"))
    assertTrue(ppa.contains("title=\"Song 'One' Live\""))
    assertTrue(ppa.contains("artist=\"Artist/Band Feat\""))
    assertTrue(ppa.contains("album=\"Greatest Hits\""))
    assertTrue(ppa.contains("lyrics=\"Exact match\""))
    assertNull(AudioTagBuilder.buildMetadataPostprocessorArg(null, null))
  }

  @Test
  fun audioBitrateCapsOpus320ToSafe256ForFfmpeg() {
    assertEquals("256K", AudioBitrate.K320.ytDlpQualityArgFor(AudioFormat.OPUS))
    assertEquals("192K", AudioBitrate.K192.ytDlpQualityArgFor(AudioFormat.OPUS))
    assertEquals("320K", AudioBitrate.K320.ytDlpQualityArgFor(AudioFormat.MP3))
    assertEquals("320K", AudioBitrate.K320.ytDlpQualityArgFor(AudioFormat.M4A))
    assertEquals("0", AudioBitrate.AUTO.ytDlpQualityArgFor(AudioFormat.OPUS))
    assertEquals("320K", AudioBitrate.K320.ytDlpQualityArgFor(AudioFormat.FLAC))
  }

  @Test
  fun deezerLinkParserAndJsonParsingWork() {
    assertTrue(DeezerLinkParser.isDeezerUrl("https://www.deezer.com/us/album/302127"))
    assertFalse(DeezerLinkParser.isDeezerUrl("https://open.spotify.com/track/3n3Ppam7vgaVa1iaRUc9Lp"))

    assertEquals("album" to "302127", DeezerLinkParser.parseUrl("https://www.deezer.com/fr/album/302127?utm=1"))
    assertEquals("track" to "1109731", DeezerLinkParser.parseUrl("https://deezer.com/track/1109731"))

    val searchJson =
      """
      {
        "data": [
          {
            "id": 1109731,
            "title": "One More Time",
            "duration": 320,
            "artist": {"name": "Daft Punk"},
            "album": {"title": "Discovery", "cover_xl": "https://e-cdns-images.dzcdn.net/images/cover/abc/1000x1000.jpg"}
          }
        ]
      }
      """.trimIndent()
    val searchTracks = DeezerLinkParser.parseSearchTracksJson(searchJson)
    assertEquals(1, searchTracks.size)
    assertEquals("One More Time", searchTracks[0].title)
    assertEquals("Daft Punk", searchTracks[0].artist)
    assertEquals("Discovery", searchTracks[0].album)
    assertEquals("Deezer", searchTracks[0].sourceLabel)

    val albumJson =
      """
      {
        "title": "Discovery",
        "cover_big": "https://e-cdns-images.dzcdn.net/images/cover/abc/500x500.jpg",
        "tracks": {
          "data": [
            {"id": 1, "title": "One More Time", "duration": 320, "artist": {"name": "Daft Punk"}},
            {"id": 2, "title": "Aerodynamic", "duration": 212, "artist": {"name": "Daft Punk"}}
          ]
        }
      }
      """.trimIndent()
    val album = DeezerLinkParser.parseCollectionJson(albumJson, "album")
    assertNotNull(album)
    assertEquals("Discovery", album!!.collectionTitle)
    assertEquals(2, album.tracks.size)
    assertTrue(album.isSpotifyCollection)

    assertEquals(
      "ytmsearch5:Linkin Park - Numb",
      SpotifyLinkParser.buildYouTubeMusicSearchSpec(title = "Numb", artist = "Linkin Park"),
    )
  }

  @Test
  fun spotifyEmbedFlagsTruncatedLargePlaylists() {
    val hundredTracks =
      (1..100).joinToString(",") { i ->
        """{"title":"Track $i","subtitle":"Artist","duration":180000,"uri":"spotify:track:id$i"}"""
      }
    val html =
      """
      <html><body>
      <script id="__NEXT_DATA__" type="application/json">
      {"props":{"pageProps":{"state":{"data":{"entity":{"type":"playlist","name":"Big Mix","trackList":[$hundredTracks]}}}}}}
      </script>
      </body></html>
      """.trimIndent()
    val result = SpotifyLinkParser.parseEmbedHtml(html, "https://open.spotify.com/playlist/1234567890")
    assertNotNull(result)
    assertEquals(100, result!!.tracks.size)
    assertTrue(result.isTruncated)
  }
}

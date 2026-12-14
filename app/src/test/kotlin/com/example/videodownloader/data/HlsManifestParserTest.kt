package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsManifestParserTest {
  @Test
  fun parsesMasterHlsPlaylistWithMaxHeightAndResolvedChildren() {
    val body =
      """
      #EXTM3U
      #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="Russian",URI="audio/ru.m3u8"
      #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="English",URI="subs/en.m3u8"
      #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720,AUDIO="aac"
      720p/index.m3u8
      #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080,AUDIO="aac"
      https://cdn2.example.com/1080p/index.m3u8
      """.trimIndent()

    val result =
      HlsManifestParser.parseHls(
        baseUrl = "https://cdn.example.com/video/master.m3u8",
        body = body,
      ) as ManifestProbeResult.MasterHls

    assertEquals(1080, result.maxHeight)
    assertEquals(listOf(720, 1080), result.availableHeights)
    assertTrue(result.isAdaptive)
    assertTrue("https://cdn.example.com/video/audio/ru.m3u8" in result.childUrls)
    assertTrue("https://cdn.example.com/video/subs/en.m3u8" in result.childUrls)
    assertTrue("https://cdn.example.com/video/720p/index.m3u8" in result.childUrls)
    assertTrue("https://cdn2.example.com/1080p/index.m3u8" in result.childUrls)
  }

  @Test
  fun identifiesSubtitleAudioTrickplayAndEmptyMediaPlaylists() {
    val subtitleBody =
      """
      #EXTM3U
      #EXT-X-TARGETDURATION:10
      #EXTINF:10.0,
      seg0.vtt
      #EXTINF:10.0,
      seg1.vtt
      #EXT-X-ENDLIST
      """.trimIndent()
    val subResult =
      HlsManifestParser.parseHls("https://cdn.example.com/sub.m3u8", subtitleBody)
        as ManifestProbeResult.MediaHls
    assertTrue(subResult.isSubtitleOnly)

    val audioBody =
      """
      #EXTM3U
      #EXTINF:6.0,
      seg0.aac
      #EXTINF:6.0,
      seg1.aac
      #EXT-X-ENDLIST
      """.trimIndent()
    val audioResult =
      HlsManifestParser.parseHls("https://cdn.example.com/audio.m3u8", audioBody)
        as ManifestProbeResult.MediaHls
    assertTrue(audioResult.isAudioOnly)

    val iframeBody =
      """
      #EXTM3U
      #EXT-X-I-FRAMES-ONLY
      #EXTINF:4.0,
      seg0.ts
      #EXT-X-ENDLIST
      """.trimIndent()
    val iframeResult =
      HlsManifestParser.parseHls("https://cdn.example.com/iframes.m3u8", iframeBody)
        as ManifestProbeResult.MediaHls
    assertTrue(iframeResult.isTrickPlayOnly)

    val validVideoBody =
      """
      #EXTM3U
      #EXT-X-TARGETDURATION:10
      #EXTINF:10.0,
      seg0.ts
      #EXTINF:10.5,
      seg1.ts
      #EXT-X-ENDLIST
      """.trimIndent()
    val videoResult =
      HlsManifestParser.parseHls("https://cdn.example.com/video.m3u8", validVideoBody)
        as ManifestProbeResult.MediaHls
    assertFalse(videoResult.isSubtitleOnly)
    assertFalse(videoResult.isAudioOnly)
    assertFalse(videoResult.isTrickPlayOnly)
    assertEquals(2, videoResult.segmentCount)
    assertEquals(20, videoResult.durationSeconds)
  }

  @Test
  fun rejectsNonM3u8AndAudioOnlyMasterPlaylists() {
    assertEquals(
      ManifestProbeResult.Invalid,
      HlsManifestParser.parseHls("https://example.com/a.m3u8", "<html>404</html>"),
    )

    val audioOnlyMaster =
      """
      #EXTM3U
      #EXT-X-STREAM-INF:BANDWIDTH=128000,CODECS="mp4a.40.2"
      audio.m3u8
      """.trimIndent()
    assertEquals(
      ManifestProbeResult.Invalid,
      HlsManifestParser.parseHls("https://example.com/master.m3u8", audioOnlyMaster),
    )
  }

  @Test
  fun parsesDashManifestDurationAndResolution() {
    val mpd =
      """
      <MPD mediaPresentationDuration="PT12M34.5S">
        <Period>
          <AdaptationSet mimeType="video/mp4">
            <Representation height="720" />
            <Representation height="1080" />
          </AdaptationSet>
        </Period>
      </MPD>
      """.trimIndent()
    val parsed = HlsManifestParser.parseDash(mpd) as ManifestProbeResult.DashMpd
    assertTrue(parsed.hasVideo)
    assertTrue(parsed.isAdaptive)
    assertEquals(listOf(720, 1080), parsed.availableHeights)
    assertEquals(754, parsed.durationSeconds)
    assertEquals(1080, parsed.maxHeight)

    assertEquals(ManifestProbeResult.Invalid, HlsManifestParser.parseDash("<html>not mpd</html>"))
  }
}

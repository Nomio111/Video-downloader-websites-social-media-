package com.example.videodownloader.ui.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkMediaHelperTest {

  @Test
  fun pathAndMimeHelpers_workAsExpected() {
    assertEquals("Movies/Anime", NetworkMediaHelper.normalizePath("/Movies\\Anime//"))
    assertEquals("Movies", NetworkMediaHelper.parentPath("Movies/Anime"))
    assertEquals("", NetworkMediaHelper.parentPath("Movies"))
    assertNull(NetworkMediaHelper.parentPath(""))

    assertTrue(NetworkMediaHelper.isPlayableMedia("episode01.mkv"))
    assertTrue(NetworkMediaHelper.isPlayableMedia("track.FLAC"))
    assertFalse(NetworkMediaHelper.isPlayableMedia("readme.txt"))
    assertEquals("video/x-matroska", NetworkMediaHelper.resolveMimeType("episode01.mkv"))
    assertEquals("audio/flac", NetworkMediaHelper.resolveMimeType("track.flac"))
  }

  @Test
  fun buildWebDavUrlAndAuthHeader_encodeCorrectly() {
    val cfg =
      NetworkServerConfig(
        name = "NAS",
        protocol = NetworkProtocol.WEBDAV,
        host = "192.168.1.50",
        port = 5006,
        shareOrPath = "remote.php/webdav",
        username = "user",
        password = "secret",
        useHttps = true,
      )
    val url = NetworkMediaHelper.buildWebDavUrl(cfg, "My Movies/Ep 01.mp4")
    assertEquals("https://192.168.1.50:5006/remote.php/webdav/My%20Movies/Ep%2001.mp4", url)
    assertEquals("Basic dXNlcjpzZWNyZXQ=", NetworkMediaHelper.buildBasicAuthHeader("user", "secret"))
    assertNull(NetworkMediaHelper.buildBasicAuthHeader("", ""))
  }

  @Test
  fun parseWebDavMultiStatus_filtersSelfAndNonMediaFiles() {
    val xml =
      """
      <?xml version="1.0"?>
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/webdav/Movies/</D:href>
          <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
        </D:response>
        <D:response>
          <D:href>/webdav/Movies/Sci-Fi/</D:href>
          <D:propstat><D:prop><D:displayname>Sci-Fi</D:displayname><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
        </D:response>
        <D:response>
          <D:href>/webdav/Movies/Dune.mkv</D:href>
          <D:propstat><D:prop><D:getcontentlength>102400</D:getcontentlength><D:resourcetype/></D:prop></D:propstat>
        </D:response>
        <D:response>
          <D:href>/webdav/Movies/notes.txt</D:href>
          <D:propstat><D:prop><D:getcontentlength>12</D:getcontentlength><D:resourcetype/></D:prop></D:propstat>
        </D:response>
      </D:multistatus>
      """.trimIndent()

    val entries = NetworkMediaHelper.parseWebDavMultiStatus(xml, "/webdav/Movies/", baseShareOrPath = "webdav")
    assertEquals(2, entries.size)
    assertTrue(entries[0].isDirectory)
    assertEquals("Sci-Fi", entries[0].name)
    assertEquals("Movies/Sci-Fi", entries[0].fullPath)
    assertFalse(entries[1].isDirectory)
    assertEquals("Dune.mkv", entries[1].name)
    assertEquals("Movies/Dune.mkv", entries[1].fullPath)
    assertEquals(102400L, entries[1].sizeBytes)
  }

  @Test
  fun parseWebDavMultiStatus_unescapesXmlEntitiesInHref() {
    val xml =
      """
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/dav/Tom%20&amp;%20Jerry.mp4</D:href>
          <D:propstat><D:prop><D:getcontentlength>500</D:getcontentlength><D:resourcetype/></D:prop></D:propstat>
        </D:response>
      </D:multistatus>
      """.trimIndent()
    val entries = NetworkMediaHelper.parseWebDavMultiStatus(xml, "/dav/", baseShareOrPath = "dav")
    assertEquals(1, entries.size)
    assertEquals("Tom & Jerry.mp4", entries[0].fullPath)
  }
}

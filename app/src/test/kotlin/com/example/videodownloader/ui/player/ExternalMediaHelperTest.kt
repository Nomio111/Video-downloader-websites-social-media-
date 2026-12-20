package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalMediaHelperTest {

  @Test
  fun externalId_buildsAndDetectsPrefix() {
    val id = ExternalMediaHelper.buildExternalId("content://com.android.providers.media.documents/document/video%3A12")
    assertTrue(ExternalMediaHelper.isExternalItemId(id))
    assertFalse(ExternalMediaHelper.isExternalItemId("42"))
  }

  @Test
  fun inferMimeType_prefersExactMimeThenFileExtension() {
    assertEquals("video/x-matroska", ExternalMediaHelper.inferMimeType("movie.mkv", "video/x-matroska"))
    assertEquals("video/x-matroska", ExternalMediaHelper.inferMimeType("movie.mkv", "video/*"))
    assertEquals("audio/flac", ExternalMediaHelper.inferMimeType("album_track.FLAC?dl=1", "*/*"))
    assertEquals("audio/mpeg", ExternalMediaHelper.inferMimeType("song.mp3", null))
    assertEquals("audio/*", ExternalMediaHelper.inferMimeType("stream", "audio/*"))
    assertEquals("video/*", ExternalMediaHelper.inferMimeType("clip", null))
  }

  @Test
  fun isSupportedExternalMedia_acceptsVideoAudioAndKnownExtensions() {
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia("video/mp4", "content://media/1"))
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia("audio/ogg", "content://media/2"))
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia(null, "file:///storage/emulated/0/Download/ep01.mkv"))
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia("application/octet-stream", "content://docs/song.mp3"))
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia("image/png", "content://media/pic.png"))
    assertTrue(ExternalMediaHelper.isSupportedExternalMedia("image/gif", "content://media/anim.gif"))
    assertFalse(ExternalMediaHelper.isSupportedExternalMedia("application/pdf", "content://docs/book.pdf"))
    assertFalse(ExternalMediaHelper.isSupportedExternalMedia("text/plain", "content://docs/notes.txt"))
  }

  @Test
  fun buildDisplayName_fallsBackCleanly() {
    assertEquals("Episode 1.mkv", ExternalMediaHelper.buildDisplayName(" Episode 1.mkv ", "doc/123", "Media file"))
    assertEquals("clip.mp4", ExternalMediaHelper.buildDisplayName("  ", "primary:Movies/clip.mp4", "Media file"))
    assertEquals("Media file", ExternalMediaHelper.buildDisplayName(null, "", "Media file"))
  }
}

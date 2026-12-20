package com.example.videodownloader.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppImageViewerHelperTest {

  @Test
  fun supportsInAppImageView_acceptsImagesAndGifExtensions() {
    assertTrue(InAppImageViewerHelper.supportsInAppImageView("image/gif"))
    assertTrue(InAppImageViewerHelper.supportsInAppImageView("IMAGE/PNG"))
    assertTrue(InAppImageViewerHelper.supportsInAppImageView("application/octet-stream", "funny.gif"))
    assertTrue(InAppImageViewerHelper.supportsInAppImageView("", "photo.webp"))
    assertFalse(InAppImageViewerHelper.supportsInAppImageView("video/mp4", "clip.mp4"))
    assertFalse(InAppImageViewerHelper.supportsInAppImageView("application/pdf", "book.pdf"))
  }

  @Test
  fun isAnimatedImage_detectsGifMimeAndExtension() {
    assertTrue(InAppImageViewerHelper.isAnimatedImage("image/gif", "a.bin"))
    assertTrue(InAppImageViewerHelper.isAnimatedImage("image/*", "loop.GIF"))
    assertFalse(InAppImageViewerHelper.isAnimatedImage("image/png", "frame.png"))
  }

  @Test
  fun zoomHelpers_clampAndToggleCleanly() {
    assertEquals(1f, InAppImageViewerHelper.clampZoom(0.2f), 0.001f)
    assertEquals(4f, InAppImageViewerHelper.clampZoom(9.0f), 0.001f)
    assertEquals(1f, InAppImageViewerHelper.clampZoom(Float.NaN), 0.001f)
    assertEquals(2.5f, InAppImageViewerHelper.toggleDoubleTapZoom(1.0f), 0.001f)
    assertEquals(1.0f, InAppImageViewerHelper.toggleDoubleTapZoom(2.5f), 0.001f)
  }

  @Test
  fun galleryNavigation_respectsBounds() {
    assertNull(InAppImageViewerHelper.previousIndex(0, 1))
    assertNull(InAppImageViewerHelper.nextIndex(0, 1))
    assertNull(InAppImageViewerHelper.previousIndex(0, 3))
    assertEquals(1, InAppImageViewerHelper.nextIndex(0, 3))
    assertEquals(1, InAppImageViewerHelper.previousIndex(2, 3))
    assertNull(InAppImageViewerHelper.nextIndex(2, 3))
  }
}

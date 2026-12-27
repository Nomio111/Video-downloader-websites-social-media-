package com.example.videodownloader.ui.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MlKitReaderHelperTest {

  @Test
  fun sortAndJoinBlocks_ordersJapaneseMangaRightToLeftAndLatinLeftToRight() {
    val blocks =
      listOf(
        RecognizedOcrBlock("Left", left = 10, top = 50, right = 100, bottom = 120),
        RecognizedOcrBlock("Right", left = 300, top = 60, right = 450, bottom = 130),
        RecognizedOcrBlock("Bottom", left = 150, top = 400, right = 260, bottom = 460),
      )

    assertEquals("Right\n\nLeft\n\nBottom", MlKitReaderLogic.sortAndJoinBlocks(blocks, OcrScript.JAPANESE))
    assertEquals("Left\n\nRight\n\nBottom", MlKitReaderLogic.sortAndJoinBlocks(blocks, OcrScript.LATIN))
  }

  @Test
  fun mapToMlKitLangTag_mapsSupportedCodesAndRejectsUnknown() {
    assertEquals("ja", MlKitReaderLogic.mapToMlKitLangTag("JA"))
    assertEquals("ru", MlKitReaderLogic.mapToMlKitLangTag("ru"))
    assertNull(MlKitReaderLogic.mapToMlKitLangTag("auto"))
    assertNull(MlKitReaderLogic.mapToMlKitLangTag("xx"))
  }
}

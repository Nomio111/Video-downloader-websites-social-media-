package com.example.videodownloader.ui.books

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.ui.theme.VideoDownloaderTheme

private val previewBooks =
  listOf(
    DownloadedItem(
      id = "b1",
      fileName = "Frieren Beyond Journey's End Vol 1.cbz",
      contentUri = "",
      mimeType = "application/vnd.comicbook+zip",
      sizeBytes = 48_500_000L,
    ),
    DownloadedItem(
      id = "b2",
      fileName = "Dune.epub",
      contentUri = "",
      mimeType = "application/epub+zip",
      sizeBytes = 3_200_000L,
    ),
    DownloadedItem(
      id = "b3",
      fileName = "Clean Architecture.pdf",
      contentUri = "",
      mimeType = "application/pdf",
      sizeBytes = 14_800_000L,
    ),
  )

private val previewProgress =
  mapOf(
    "id:b1" to
      BookReadingProgress(
        key = "id:b1",
        fileName = "Frieren Beyond Journey's End Vol 1.cbz",
        lastPage = 41,
        totalPages = 192,
        lastReadAtMs = 1_760_000_000_000L,
        status = ReadingStatus.READING,
        isFavorite = true,
        collection = "Манга",
      ),
    "id:b2" to
      BookReadingProgress(
        key = "id:b2",
        fileName = "Dune.epub",
        lastPage = 12,
        totalPages = 320,
        lastReadAtMs = 1_759_000_000_000L,
        status = ReadingStatus.TO_READ,
        collection = "Фантастика",
      ),
  )

@Composable
private fun BookReaderShelfPreviewHost(
  darkTheme: Boolean,
  items: List<DownloadedItem>,
  progressMap: Map<String, BookReadingProgress>,
) {
  VideoDownloaderTheme(darkTheme = darkTheme, dynamicColor = false) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      topBar = {
        BookReaderShelfHeader(
          totalBooks = items.size,
          launcherIconEnabled = true,
          onBack = {},
          onPinShortcut = {},
          onToggleLauncherIcon = {},
        )
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      ) {
        MyBooksShelfSection(
          items = items,
          progressMap = progressMap,
          globalBookmarks = emptyList(),
          onOpenBook = { _, _ -> },
          onOpenExternal = {},
          onShareBook = {},
          onDeleteBook = {},
          onToggleFavorite = {},
          onSetStatus = { _, _ -> },
          onSetCollection = { _, _ -> },
          onRemoveGlobalBookmark = {},
          onPickLocalBook = {},
          onSwitchToSearch = {},
        )
      }
    }
  }
}

@Preview(name = "Book Reader Shelf Light", showBackground = true, widthDp = 390, heightDp = 820)
@Composable
fun BookReaderShelfLightPreview() {
  BookReaderShelfPreviewHost(darkTheme = false, items = previewBooks, progressMap = previewProgress)
}

@Preview(name = "Book Reader Shelf Dark", showBackground = true, widthDp = 390, heightDp = 820)
@Composable
fun BookReaderShelfDarkPreview() {
  BookReaderShelfPreviewHost(darkTheme = true, items = previewBooks, progressMap = previewProgress)
}

@Preview(name = "Book Reader Empty Dark", showBackground = true, widthDp = 390, heightDp = 820)
@Composable
fun BookReaderEmptyDarkPreview() {
  BookReaderShelfPreviewHost(darkTheme = true, items = emptyList(), progressMap = emptyMap())
}

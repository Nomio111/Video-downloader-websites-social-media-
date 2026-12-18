package com.example.videodownloader.ui.books

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.R
import com.example.videodownloader.data.AudiobookChapter
import com.example.videodownloader.data.BookCategory
import com.example.videodownloader.data.BookFormat
import com.example.videodownloader.data.BookMetadataClient
import com.example.videodownloader.data.BookSearchResult
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MangaChapter
import com.example.videodownloader.data.MangaChapterLanguageFilter
import com.example.videodownloader.data.MediaBookmarkCodec
import com.example.videodownloader.data.SavedMediaKind
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.BookmarksSectionCard
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableSourceSelector
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.QueueStatusSummaryCard
import com.example.videodownloader.ui.common.loadRemoteImageBitmap
import com.example.videodownloader.ui.common.readClipboardTextOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BooksScreen(
  viewModel: BooksViewModel,
  snackbarHostState: SnackbarHostState,
  bottomBar: @Composable () -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onEnqueueDownloadAll: (List<DownloadRequestOptions>) -> Unit,
  onOpenInBrowser: (String) -> Unit,
  isQueueDownloading: Boolean = false,
  isQueuePaused: Boolean = false,
  activeTrackLabel: String? = null,
  queueProgressPercent: Float = 0f,
  queueStatusMessage: String? = null,
  queueErrorMessage: String? = null,
  onOpenDownloaderTab: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  var bookmarksExpanded by remember { mutableStateOf(false) }
  var formatExpanded by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    viewModel.syncBookmarks()
  }

  val bookmarkedIds = remember(state.bookmarks) { state.bookmarks.mapTo(HashSet()) { it.id } }
  val totalBookmarkUpdates = remember(state.bookmarks) { state.bookmarks.sumOf { it.newUpdatesCount } }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.title_books),
            modifier = Modifier.padding(start = 8.dp),
          )
        },
        actions = {
          IconButton(onClick = { bookmarksExpanded = !bookmarksExpanded }) {
            BadgedBox(
              badge = {
                val badgeNum = if (totalBookmarkUpdates > 0) totalBookmarkUpdates else state.bookmarks.size
                if (badgeNum > 0) {
                  Badge { Text(badgeNum.toString()) }
                }
              },
            ) {
              Icon(Icons.Default.Bookmarks, contentDescription = "Read later bookmarks")
            }
          }
          IconButton(onClick = onOpenSettings) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { Spacer(modifier = Modifier.height(4.dp)) }

      item {
        OutlinedTextField(
          value = state.queryInput,
          onValueChange = viewModel::onQueryChanged,
          modifier = Modifier.fillMaxWidth(),
          label = { Text(stringResource(R.string.books_search_label)) },
          placeholder = { Text("e.g. Sherlock Holmes, Chainsaw Man, Dostoevsky") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions =
            KeyboardActions(
              onSearch = {
                focusManager.clearFocus()
                viewModel.search()
              },
            ),
          trailingIcon = {
            Row {
              if (state.queryInput.isNotEmpty()) {
                IconButton(onClick = { viewModel.clearResults() }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
              }
              IconButton(
                onClick = {
                  val clip = readClipboardTextOrNull(context)
                  if (!clip.isNullOrBlank()) {
                    focusManager.clearFocus()
                    viewModel.search(clip)
                  }
                },
              ) {
                Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
              }
            }
          },
        )
      }

      item {
        val showFormatPicker =
          state.selectedCategory != BookCategory.AUDIOBOOKS && state.selectedSource != BookSource.LIBRIVOX
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            BookCategory.entries.forEach { category ->
              FilterChip(
                selected = state.selectedCategory == category,
                onClick = { viewModel.onCategorySelected(category) },
                label = { Text(category.label) },
              )
            }
            if (showFormatPicker) {
              ExpandableToggleChip(
                label = "Format: ${state.selectedFormat.label}",
                selected = true,
                expanded = formatExpanded,
                onClick = { formatExpanded = !formatExpanded },
                contentDescription =
                  if (formatExpanded) "Hide format options" else "Show format options",
              )
            }
          }

          ExpandableOptionsFlowRow(visible = formatExpanded && showFormatPicker) {
            BookFormat.entries.forEach { format ->
              FilterChip(
                selected = state.selectedFormat == format,
                onClick = { viewModel.onFormatSelected(format) },
                label = { Text(format.label) },
              )
            }
          }
        }
      }

      item {
        ExpandableSourceSelector(
          autoSource = BookSource.AUTO,
          additionalSources = remember { BookSource.entries.filter { it != BookSource.AUTO } },
          selectedSource = state.selectedSource,
          labelOf = { it.label },
          onSourceSelected = viewModel::onSourceSelected,
        )
      }

      item {
        Button(
          onClick = {
            focusManager.clearFocus()
            if (state.isSearching) {
              viewModel.cancelSearch()
            } else {
              viewModel.search()
            }
          },
          enabled = state.queryInput.isNotBlank() || state.isSearching,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (state.isSearching) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Searching... (Tap to stop)")
          } else {
            Icon(Icons.Default.Search, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.books_find_btn))
          }
        }
      }

      if (isQueueDownloading || isQueuePaused || !queueErrorMessage.isNullOrBlank()) {
        item {
          QueueStatusSummaryCard(
            isQueueDownloading = isQueueDownloading,
            isQueuePaused = isQueuePaused,
            activeTrackLabel = activeTrackLabel,
            queueProgressPercent = queueProgressPercent,
            queueStatusMessage = queueStatusMessage,
            queueErrorMessage = queueErrorMessage,
            onOpenDownloaderTab = onOpenDownloaderTab,
          )
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = state.errorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
              )
              if (state.queryInput.isNotBlank()) {
                OutlinedButton(
                  onClick = {
                    onOpenInBrowser(
                      BookMetadataClient.buildBrowserSearchUrl(
                        state.queryInput,
                        state.selectedCategory,
                      ),
                    )
                  },
                ) {
                  Icon(
                    Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Search in Browser (Yandex)")
                }
              }
            }
          }
        }
      }

      if (state.bookmarks.isNotEmpty() || !state.updateStatusMessage.isNullOrBlank()) {
        item {
          BookmarksSectionCard(
            title = "Read & listen later",
            bookmarks = state.bookmarks,
            expanded = bookmarksExpanded || state.results.isEmpty() || totalBookmarkUpdates > 0,
            onToggleExpanded = { bookmarksExpanded = !bookmarksExpanded },
            isCheckingUpdates = state.isCheckingUpdates,
            updateStatusMessage = state.updateStatusMessage,
            canCheckUpdates =
              state.bookmarks.any {
                it.kind == SavedMediaKind.MANGA || it.kind == SavedMediaKind.AUDIOBOOK
              },
            onCheckUpdates = viewModel::checkBookmarksForUpdates,
            onOpenBookmark = { bookmark ->
              val searchItem = viewModel.toBookSearchResult(bookmark)
              when (bookmark.kind) {
                SavedMediaKind.AUDIOBOOK -> viewModel.openAudiobookChapters(searchItem)
                SavedMediaKind.MANGA -> viewModel.openMangaChapters(searchItem)
                else -> onEnqueueDownload(viewModel.buildBookDownloadOptions(searchItem))
              }
            },
            onOpenInBrowser = { bookmark -> onOpenInBrowser(bookmark.webUrl) },
            onRemoveBookmark = viewModel::removeBookmark,
          )
        }
      }

      if (state.results.isEmpty() && !state.isSearching) {
        item {
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Download books, manga & audiobooks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Search Archive.org and Open Library for PDF/EPUB books, MangaDex for manga chapters/volumes, and LibriVox / Archive Audio for MP3/M4B audiobooks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                TextButton(onClick = { viewModel.search("Sherlock Holmes") }) {
                  Text("Try: Sherlock Holmes")
                }
                TextButton(onClick = { viewModel.search("Chainsaw Man") }) {
                  Text("Try: Chainsaw Man")
                }
                TextButton(
                  onClick = {
                    onOpenInBrowser(
                      BookMetadataClient.buildBrowserSearchUrl(
                        state.queryInput,
                        state.selectedCategory,
                      ),
                    )
                  },
                ) {
                  Text("Open web search")
                }
              }
            }
          }
        }
      }

      if (state.results.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Results (${state.results.size})",
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = {
                onOpenInBrowser(
                  BookMetadataClient.buildBrowserSearchUrl(
                    state.queryInput,
                    state.selectedCategory,
                  ),
                )
              },
            ) {
              Icon(
                Icons.Default.Language,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Web search")
            }
          }
        }

        items(state.results, key = { "${it.sourceLabel}_${it.id}_${it.targetUrl}" }) { item ->
          val isSaved = MediaBookmarkCodec.bookmarkIdForBook(item) in bookmarkedIds
          BookResultCard(
            item = item,
            isBookmarked = isSaved,
            onToggleBookmark = { viewModel.toggleBookmark(item) },
            onPrimaryAction = {
              when {
                item.isAudiobook -> viewModel.openAudiobookChapters(item)
                item.hasDownloadableChapters -> viewModel.openMangaChapters(item)
                else -> onEnqueueDownload(viewModel.buildBookDownloadOptions(item))
              }
            },
            onOpenInBrowser = { onOpenInBrowser(item.webUrl) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }

  state.selectedManga?.let { manga ->
    MangaChaptersSheet(
      manga = manga,
      format = state.selectedFormat,
      isLoading = state.isLoadingChapters,
      error = state.chaptersError,
      allChapters = state.chapters,
      visibleChapters = state.visibleChapters,
      languageFilter = state.chapterLanguageFilter,
      selectedSpecs = state.selectedChapterSpecs,
      mergeSelectedChapters = state.mergeSelectedChapters,
      onLanguageFilterSelected = viewModel::onChapterLanguageFilterSelected,
      onMergeSelectedChaptersChanged = viewModel::onMergeSelectedChaptersChanged,
      onDismiss = viewModel::dismissChaptersSheet,
      onToggleChapter = viewModel::toggleChapterSelection,
      onSelectAll = viewModel::selectAllChapters,
      onClearAll = viewModel::clearChapterSelection,
      onDownloadSingle = { chapter ->
        onEnqueueDownload(viewModel.buildChapterDownloadOptions(manga.title, chapter))
      },
      onDownloadSelected = {
        val list = viewModel.buildSelectedChaptersDownloadOptions()
        viewModel.dismissChaptersSheet()
        if (list.isNotEmpty()) {
          onEnqueueDownloadAll(list)
        }
      },
      onOpenInBrowser = {
        viewModel.dismissChaptersSheet()
        onOpenInBrowser(manga.webUrl)
      },
    )
  }

  state.selectedAudiobook?.let { audiobook ->
    AudiobookChaptersSheet(
      book = audiobook,
      isLoading = state.isLoadingAudioChapters,
      error = state.audioChaptersError,
      chapters = state.audioChapters,
      selectedUrls = state.selectedAudioChapterUrls,
      onDismiss = viewModel::dismissAudioChaptersSheet,
      onToggleChapter = viewModel::toggleAudioChapterSelection,
      onSelectAll = viewModel::selectAllAudioChapters,
      onClearAll = viewModel::clearAudioChapterSelection,
      onDownloadSingle = { chapter ->
        onEnqueueDownload(viewModel.buildAudioChapterDownloadOptions(audiobook.title, chapter))
      },
      onDownloadSelected = {
        val list = viewModel.buildSelectedAudioChaptersDownloadOptions()
        viewModel.dismissAudioChaptersSheet()
        if (list.isNotEmpty()) {
          onEnqueueDownloadAll(list)
        }
      },
      onOpenInBrowser = {
        viewModel.dismissAudioChaptersSheet()
        onOpenInBrowser(audiobook.webUrl)
      },
    )
  }
}

@Composable
private fun BookResultCard(
  item: BookSearchResult,
  isBookmarked: Boolean,
  onToggleBookmark: () -> Unit,
  onPrimaryAction: () -> Unit,
  onOpenInBrowser: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onPrimaryAction),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      BookCoverThumbnail(url = item.thumbnailUrl)

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val details =
          buildList {
            item.author?.takeIf { it.isNotBlank() }?.let(::add)
            item.year?.takeIf { it.isNotBlank() }?.let(::add)
            item.language?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
            if (item.isAudiobook) {
              add("Audiobook")
            } else if (item.hasDownloadableChapters) {
              add("Chapters")
            }
            add(item.sourceLabel)
          }
        Text(
          text = details.joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleBookmark) {
          Icon(
            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            contentDescription = if (isBookmarked) "Remove bookmark" else "Save to bookmarks",
            tint =
              if (isBookmarked) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }
        IconButton(onClick = onOpenInBrowser) {
          Icon(
            Icons.Default.Language,
            contentDescription = "Open ${item.title} in Browser",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        FilledTonalIconButton(onClick = onPrimaryAction) {
          Icon(
            imageVector = if (item.hasDownloadableChapters) Icons.AutoMirrored.Filled.List else Icons.Default.Download,
            contentDescription =
              if (item.hasDownloadableChapters) "Choose chapters for ${item.title}" else "Download ${item.title}",
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MangaChaptersSheet(
  manga: BookSearchResult,
  format: BookFormat,
  isLoading: Boolean,
  error: String?,
  allChapters: List<MangaChapter>,
  visibleChapters: List<MangaChapter>,
  languageFilter: MangaChapterLanguageFilter,
  selectedSpecs: Set<String>,
  mergeSelectedChapters: Boolean,
  onLanguageFilterSelected: (MangaChapterLanguageFilter) -> Unit,
  onMergeSelectedChaptersChanged: (Boolean) -> Unit,
  onDismiss: () -> Unit,
  onToggleChapter: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onDownloadSingle: (MangaChapter) -> Unit,
  onDownloadSelected: () -> Unit,
  onOpenInBrowser: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = manga.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "Format: ${if (format == BookFormat.CBZ) "CBZ archive" else "PDF"} • MangaDex",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      when {
        isLoading -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Loading chapters...")
          }
        }
        !error.isNullOrBlank() -> {
          Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedButton(onClick = onOpenInBrowser) {
            Text("Open in Browser")
          }
        }
        else -> {
          val ruCount = allChapters.count { it.language.equals("RU", ignoreCase = true) }
          val enCount = allChapters.count { it.language.equals("EN", ignoreCase = true) }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            MangaChapterLanguageFilter.entries.forEach { filter ->
              val countSuffix =
                when (filter) {
                  MangaChapterLanguageFilter.ALL -> " (${allChapters.size})"
                  MangaChapterLanguageFilter.RU -> " ($ruCount)"
                  MangaChapterLanguageFilter.EN -> " ($enCount)"
                }
              FilterChip(
                selected = languageFilter == filter,
                onClick = { onLanguageFilterSelected(filter) },
                label = { Text("${filter.label}$countSuffix") },
              )
            }
          }

          val visibleSpecsSet = visibleChapters.mapTo(HashSet()) { it.downloadSpec }
          val selectedVisibleCount = selectedSpecs.count { it in visibleSpecsSet }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${visibleChapters.size} chapters ($selectedVisibleCount selected)",
              style = MaterialTheme.typography.labelLarge,
            )
            Row {
              TextButton(onClick = onSelectAll) { Text("All") }
              TextButton(onClick = onClearAll) { Text("Clear") }
            }
          }
          HorizontalDivider()
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (visibleChapters.isEmpty()) {
              item {
                Text(
                  text = "No ${languageFilter.label} chapters in this feed.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(vertical = 12.dp),
                )
              }
            } else {
              items(visibleChapters, key = { it.id }) { chapter ->
                val chLabel =
                  buildString {
                    chapter.volume?.let { append("Vol. $it ") }
                    append(chapter.chapterNumber?.let { "Ch. $it" } ?: "Chapter")
                    chapter.title?.let { append(" • $it") }
                  }
                val meta =
                  listOfNotNull(
                    chapter.language,
                    "${chapter.pageCount} pages",
                  ).joinToString(" • ")

                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable { onToggleChapter(chapter.downloadSpec) }
                      .padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = chapter.downloadSpec in selectedSpecs,
                    onCheckedChange = { onToggleChapter(chapter.downloadSpec) },
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = chLabel,
                      style = MaterialTheme.typography.bodyMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = meta,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = { onDownloadSingle(chapter) }) {
                    Icon(
                      Icons.Default.Download,
                      contentDescription = "Download $chLabel",
                    )
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Combine selected into one file",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                text = "Merge selected chapters into 1 ${format.name} volume",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = mergeSelectedChapters,
              onCheckedChange = onMergeSelectedChaptersChanged,
            )
          }

          Button(
            onClick = onDownloadSelected,
            enabled = selectedVisibleCount > 0,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              if (mergeSelectedChapters && selectedVisibleCount >= 2) {
                "Download volume ($selectedVisibleCount ch. • ${format.name})"
              } else {
                "Download ($selectedVisibleCount)"
              },
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudiobookChaptersSheet(
  book: BookSearchResult,
  isLoading: Boolean,
  error: String?,
  chapters: List<AudiobookChapter>,
  selectedUrls: Set<String>,
  onDismiss: () -> Unit,
  onToggleChapter: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onDownloadSingle: (AudiobookChapter) -> Unit,
  onDownloadSelected: () -> Unit,
  onOpenInBrowser: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = book.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = listOfNotNull(book.author, book.sourceLabel, "Audio chapters").joinToString(" • "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      when {
        isLoading -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Loading audiobook chapters...")
          }
        }
        !error.isNullOrBlank() -> {
          Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedButton(onClick = onOpenInBrowser) {
            Text("Open in Browser")
          }
        }
        else -> {
          val selectedCount = chapters.count { it.downloadUrl in selectedUrls }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${chapters.size} chapters ($selectedCount selected)",
              style = MaterialTheme.typography.labelLarge,
            )
            Row {
              TextButton(onClick = onSelectAll) { Text("All") }
              TextButton(onClick = onClearAll) { Text("Clear") }
            }
          }
          HorizontalDivider()
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(chapters, key = { "${it.id}_${it.downloadUrl}" }) { chapter ->
              val meta =
                listOfNotNull(
                  chapter.formatLabel,
                  chapter.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) },
                  chapter.sizeBytes?.takeIf { it > 0L }?.let(::formatFileSize),
                  chapter.reader,
                ).joinToString(" • ")

              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { onToggleChapter(chapter.downloadUrl) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = chapter.downloadUrl in selectedUrls,
                  onCheckedChange = { onToggleChapter(chapter.downloadUrl) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${chapter.sectionNumber}. ${chapter.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (meta.isNotBlank()) {
                    Text(
                      text = meta,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(onClick = { onDownloadSingle(chapter) }) {
                  Icon(
                    Icons.Default.Download,
                    contentDescription = "Download ${chapter.title}",
                  )
                }
              }
            }
          }
          Button(
            onClick = onDownloadSelected,
            enabled = selectedCount > 0,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Download ($selectedCount)")
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun BookCoverThumbnail(url: String?) {
  val context = LocalContext.current
  var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(url) {
    bitmap =
      if (!url.isNullOrBlank()) {
        loadRemoteImageBitmap(url, context)
      } else {
        null
      }
  }

  val shape = RoundedCornerShape(6.dp)
  if (bitmap != null) {
    Image(
      bitmap = bitmap!!,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.width(50.dp).height(70.dp).clip(shape),
    )
  } else {
    Box(
      modifier =
        Modifier
          .width(50.dp)
          .height(70.dp)
          .clip(shape)
          .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.AutoMirrored.Filled.MenuBook,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}

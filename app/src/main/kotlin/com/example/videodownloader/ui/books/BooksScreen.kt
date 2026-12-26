package com.example.videodownloader.ui.books

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.AudiobookChapter
import com.example.videodownloader.data.BookCategory
import com.example.videodownloader.data.BookFormat
import com.example.videodownloader.data.BookMetadataClient
import com.example.videodownloader.data.BookSearchResult
import com.example.videodownloader.data.BookSource
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MangaChapter
import com.example.videodownloader.data.MangaChapterLanguageFilter
import com.example.videodownloader.data.MediaBookmarkCodec
import com.example.videodownloader.data.SavedMediaKind
import com.example.videodownloader.data.SourceVisibilityHelper
import com.example.videodownloader.ui.common.EditableBuiltInSource
import com.example.videodownloader.ui.common.ManageBuiltInSourcesDialog
import com.example.videodownloader.ui.common.SourcesMenuActionButton
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.BookmarksBottomSheet
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.formatBookSourcesLabel
import com.example.videodownloader.ui.common.QueueStatusSummaryCard
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.loadRemoteImageBitmap
import com.example.videodownloader.ui.common.localizedLabel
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
  downloadedBooks: List<DownloadedItem> = emptyList(),
  onOpenExternalBook: (DownloadedItem) -> Unit = {},
  onShareBook: (DownloadedItem) -> Unit = {},
  onDeleteBook: (DownloadedItem) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  var showBookmarksSheet by remember { mutableStateOf(false) }
  var showManageSourcesDialog by remember { mutableStateOf(false) }
  var formatExpanded by rememberSaveable { mutableStateOf(false) }
  var sourceExpanded by rememberSaveable { mutableStateOf(false) }
  var showMyShelf by rememberSaveable { mutableStateOf(true) }

  val readerStore = remember(context) { BookReaderStore(context) }
  val readerRevision by readerStore.revision.collectAsStateWithLifecycle()
  val progressMap = remember(readerStore, readerRevision) { readerStore.loadAllProgress() }
  val globalBookmarks = remember(readerStore, readerRevision) { readerStore.loadAllGlobalBookmarks() }
  val importedLocalBooks = remember(readerStore, readerRevision) { readerStore.loadImportedLocalBooks() }
  val allShelfBooks =
    remember(downloadedBooks, importedLocalBooks) {
      val downloadedUris = downloadedBooks.mapTo(HashSet()) { it.contentUri }
      val importedItems =
        importedLocalBooks
          .filterNot { it.uri in downloadedUris }
          .map { local ->
            DownloadedItem(
              id = "local_book:${local.uri}",
              fileName = local.fileName,
              contentUri = local.uri,
              mimeType = local.mimeType,
              sizeBytes = local.sizeBytes,
              dateAddedMs = local.addedAtMs,
            )
          }
      importedItems + downloadedBooks
    }
  var activeReaderBook by remember { mutableStateOf<Pair<DownloadedItem, Int?>?>(null) }

  val pickLocalBookLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        var displayName = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "book" }
        var sizeBytes = 0L
        runCatching {
          context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
              c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
              if (!c.isNull(1)) sizeBytes = c.getLong(1)
            }
          }
        }
        val mime = context.contentResolver.getType(uri).orEmpty()
        val imported =
          ImportedLocalBook(
            uri = uri.toString(),
            fileName = displayName,
            mimeType = mime,
            sizeBytes = sizeBytes,
            addedAtMs = System.currentTimeMillis(),
          )
        readerStore.addImportedLocalBook(imported)
        activeReaderBook =
          DownloadedItem(
            id = "local_book:${imported.uri}",
            fileName = imported.fileName,
            contentUri = imported.uri,
            mimeType = imported.mimeType,
            sizeBytes = imported.sizeBytes,
            dateAddedMs = imported.addedAtMs,
          ) to null
      }
    }

  val appPrefs = remember(context) { (context.applicationContext as? VideoDownloaderApp)?.preferences }
  val sourcesRevision by (appPrefs?.sourcesRevisionFlow ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0L) }).collectAsStateWithLifecycle()
  val hiddenBookNames = remember(appPrefs, sourcesRevision) { appPrefs?.getHiddenBookSources().orEmpty() }
  val sourceLabelOverrides = remember(appPrefs, sourcesRevision) { appPrefs?.getSourceLabelOverrides().orEmpty() }
  val editableBookSources =
    remember {
      BookSource.entries
        .filter { it != BookSource.AUTO }
        .map { EditableBuiltInSource(it.name, it.label) }
    }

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
      com.example.videodownloader.ui.common.KawaiiSectionHeader(
        title = stringResource(R.string.title_books),
        icon = androidx.compose.material.icons.Icons.AutoMirrored.Filled.MenuBook,
        actions = {
          IconButton(onClick = { showBookmarksSheet = true }) {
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
          SourcesMenuActionButton(
            allSources = editableBookSources,
            hiddenNames = hiddenBookNames,
            labelOverrides = sourceLabelOverrides,
            prefix = SourceVisibilityHelper.PREFIX_BOOK,
            onOpenManageDialog = { showManageSourcesDialog = true },
            onRestoreOne = { name -> appPrefs?.setHiddenBookSources(hiddenBookNames - name) },
            onRestoreAll = {
              appPrefs?.setHiddenBookSources(emptySet())
              appPrefs?.setSourceLabelOverrides(
                sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_BOOK) },
              )
            },
          )
          IconButton(onClick = onOpenSettings) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.action_settings))
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Spacer(modifier = Modifier.height(2.dp))
      BooksModePillTabs(
        showingShelf = showMyShelf,
        shelfCount = allShelfBooks.size,
        onSelectShelf = { showMyShelf = true },
        onSelectSearch = { showMyShelf = false },
      )
      if (showMyShelf) {
        MyBooksShelfSection(
          items = allShelfBooks,
          progressMap = progressMap,
          globalBookmarks = globalBookmarks,
          onOpenBook = { book, pageOverride ->
            if (BookReaderFormat.isReadableItem(book)) {
              activeReaderBook = book to pageOverride
            } else {
              onOpenExternalBook(book)
            }
          },
          onOpenExternal = onOpenExternalBook,
          onShareBook = onShareBook,
          onDeleteBook = { book ->
            if (book.id.startsWith("local_book:")) {
              readerStore.removeImportedLocalBook(book.contentUri)
            } else {
              onDeleteBook(book)
            }
          },
          onToggleFavorite = { book ->
            val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
            readerStore.toggleFavorite(key, book.fileName, book.contentUri)
          },
          onSetStatus = { book, status ->
            val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
            readerStore.setStatus(key, book.fileName, book.contentUri, status)
          },
          onSetCollection = { book, collection ->
            val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
            readerStore.setCollection(key, book.fileName, book.contentUri, collection)
          },
          onRemoveGlobalBookmark = { gb ->
            readerStore.removeBookmark(gb.bookKey, gb.bookmark.id)
          },
          onPickLocalBook = {
            pickLocalBookLauncher.launch(
              arrayOf(
                "application/pdf",
                "application/epub+zip",
                "application/vnd.comicbook+zip",
                "application/x-cbz",
                "application/x-fictionbook+xml",
                "application/zip",
                "text/plain",
                "application/octet-stream",
              ),
            )
          },
          onSwitchToSearch = { showMyShelf = false },
          modifier = Modifier.weight(1f),
        )
      } else {
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
      item { Spacer(modifier = Modifier.height(4.dp)) }

      item {
        OutlinedTextField(
          value = state.queryInput,
          onValueChange = viewModel::onQueryChanged,
          modifier = Modifier.fillMaxWidth(),
          label = {
            Text(
              text = stringResource(R.string.books_search_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = stringResource(R.string.books_search_placeholder),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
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
        ScrollableChipRow {
          BookCategory.entries.forEach { category ->
            FilterChip(
              selected = state.selectedCategory == category,
              onClick = { viewModel.onCategorySelected(category) },
              label = { Text(category.localizedLabel(), maxLines = 1, softWrap = false) },
            )
          }
        }
      }

      item {
        val showFormatPicker =
          state.selectedCategory != BookCategory.AUDIOBOOKS && state.selectedSource != BookSource.LIBRIVOX
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ScrollableChipRow {
            if (showFormatPicker) {
              ExpandableToggleChip(
                label = stringResource(R.string.format_chip_label, state.selectedFormat.label),
                selected = true,
                expanded = formatExpanded,
                onClick = {
                  val next = !formatExpanded
                  formatExpanded = next
                  if (next) sourceExpanded = false
                },
                contentDescription =
                  if (formatExpanded) "Hide format options" else "Show format options",
              )
            }
            ExpandableToggleChip(
              label = stringResource(R.string.source_chip_label, formatBookSourcesLabel(state.selectedSources)),
              selected = true,
              expanded = sourceExpanded,
              onClick = {
                val next = !sourceExpanded
                sourceExpanded = next
                if (next) formatExpanded = false
              },
              contentDescription =
                if (sourceExpanded) "Hide source options" else "Show source options",
            )
          }

          ExpandableOptionsFlowRow(visible = formatExpanded && showFormatPicker) {
            BookFormat.entries.forEach { format ->
              FilterChip(
                selected = state.selectedFormat == format,
                onClick = {
                  viewModel.onFormatSelected(format)
                  formatExpanded = false
                },
                label = { Text(format.label) },
              )
            }
          }

          ExpandableOptionsFlowRow(visible = sourceExpanded) {
            BookSource.entries
              .filter { it == BookSource.AUTO || it.name !in hiddenBookNames }
              .forEach { source ->
                val isSelected = source in state.selectedSources
                val label =
                  if (source == BookSource.AUTO) {
                    source.localizedLabel()
                  } else {
                    SourceVisibilityHelper.resolveLabel(
                      SourceVisibilityHelper.PREFIX_BOOK,
                      source.name,
                      source.localizedLabel(),
                      sourceLabelOverrides,
                    )
                  }
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    viewModel.onSourceSelected(source)
                    if (source == BookSource.AUTO) {
                      sourceExpanded = false
                    }
                  },
                  label = { Text(label) },
                )
              }
          }
          if (state.failedSourceLabels.isNotEmpty()) {
            Text(
              text = stringResource(R.string.search_partial_failed, state.failedSourceLabels.joinToString(", ")),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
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
            Text(stringResource(R.string.searching_tap_stop))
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
                  Text(stringResource(R.string.action_search_yandex))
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
              text = stringResource(R.string.results_header, state.results.size),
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
              Text(stringResource(R.string.action_web_search))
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
    }
  }

  activeReaderBook?.let { (book, pageOverride) ->
    BookReaderDialog(
      item = book,
      store = readerStore,
      initialPageOverride = pageOverride,
      onOpenExternal = { onOpenExternalBook(book) },
      onDismiss = { activeReaderBook = null },
    )
  }

  if (showManageSourcesDialog && appPrefs != null) {
    ManageBuiltInSourcesDialog(
      allSources = editableBookSources,
      hiddenNames = hiddenBookNames,
      labelOverrides = sourceLabelOverrides,
      prefix = SourceVisibilityHelper.PREFIX_BOOK,
      onHideSource = { name -> appPrefs.setHiddenBookSources(hiddenBookNames + name) },
      onRestoreSource = { name -> appPrefs.setHiddenBookSources(hiddenBookNames - name) },
      onRestoreAll = {
        appPrefs.setHiddenBookSources(emptySet())
        appPrefs.setSourceLabelOverrides(
          sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_BOOK) },
        )
      },
      onRenameSource = { enumName, newName ->
        val next = sourceLabelOverrides.toMutableMap()
        val k = SourceVisibilityHelper.key(SourceVisibilityHelper.PREFIX_BOOK, enumName)
        if (newName == null) next.remove(k) else next[k] = newName
        appPrefs.setSourceLabelOverrides(next)
      },
      onDismiss = { showManageSourcesDialog = false },
    )
  }

  if (showBookmarksSheet) {
    BookmarksBottomSheet(
      title = stringResource(R.string.bookmarks_read_later),
      bookmarks = state.bookmarks,
      isCheckingUpdates = state.isCheckingUpdates,
      updateStatusMessage = state.updateStatusMessage,
      canCheckUpdates =
        state.bookmarks.any {
          it.kind == SavedMediaKind.MANGA || it.kind == SavedMediaKind.AUDIOBOOK
        },
      onDismiss = { showBookmarksSheet = false },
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
              add(stringResource(R.string.books_meta_audiobook))
            } else if (item.hasDownloadableChapters) {
              add(stringResource(R.string.books_meta_chapters))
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
        text =
          stringResource(
            R.string.books_mangadex_format,
            if (format == BookFormat.CBZ) stringResource(R.string.books_cbz_archive) else "PDF",
          ),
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
            Text(stringResource(R.string.books_loading_chapters))
          }
        }
        !error.isNullOrBlank() -> {
          Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedButton(onClick = onOpenInBrowser) {
            Text(stringResource(R.string.action_open_in_browser))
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
                label = { Text("${filter.localizedLabel()}$countSuffix") },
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
              text = stringResource(R.string.books_chapters_selected, visibleChapters.size, selectedVisibleCount),
              style = MaterialTheme.typography.labelLarge,
            )
            Row {
              TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_all)) }
              TextButton(onClick = onClearAll) { Text(stringResource(R.string.action_clear)) }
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
                  text = stringResource(R.string.books_no_lang_chapters, languageFilter.localizedLabel()),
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
                    stringResource(R.string.books_pages_suffix, chapter.pageCount),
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
                text = stringResource(R.string.books_merge_title),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                text = stringResource(R.string.books_merge_desc, format.name),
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
                stringResource(R.string.books_download_volume, selectedVisibleCount, format.name)
              } else {
                stringResource(R.string.action_download_count, selectedVisibleCount)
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
            Text(stringResource(R.string.books_loading_audio_chapters))
          }
        }
        !error.isNullOrBlank() -> {
          Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedButton(onClick = onOpenInBrowser) {
            Text(stringResource(R.string.action_open_in_browser))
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
              text = stringResource(R.string.books_chapters_selected, chapters.size, selectedCount),
              style = MaterialTheme.typography.labelLarge,
            )
            Row {
              TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_all)) }
              TextButton(onClick = onClearAll) { Text(stringResource(R.string.action_clear)) }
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
            Text(stringResource(R.string.action_download_count, selectedCount))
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

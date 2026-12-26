package com.example.videodownloader.ui.books

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.KawaiiEmptyState
import com.example.videodownloader.ui.common.ScrollableChipRow

@Composable
internal fun BooksModePillTabs(
  showingShelf: Boolean,
  shelfCount: Int,
  onSelectShelf: () -> Unit,
  onSelectSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    val shelfBg by animateColorAsState(
      if (showingShelf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
      label = "booksShelfBg",
    )
    val shelfFg by animateColorAsState(
      if (showingShelf) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      label = "booksShelfFg",
    )
    val searchBg by animateColorAsState(
      if (!showingShelf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
      label = "booksSearchBg",
    )
    val searchFg by animateColorAsState(
      if (!showingShelf) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      label = "booksSearchFg",
    )
    Surface(
      color = shelfBg,
      shape = RoundedCornerShape(18.dp),
      onClick = onSelectShelf,
      modifier = Modifier.weight(1f),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.MenuBook,
          contentDescription = null,
          tint = shelfFg,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            if (shelfCount > 0) {
              stringResource(R.string.books_tab_my_shelf_count, shelfCount)
            } else {
              stringResource(R.string.books_tab_my_shelf)
            },
          color = shelfFg,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Surface(
      color = searchBg,
      shape = RoundedCornerShape(18.dp),
      onClick = onSelectSearch,
      modifier = Modifier.weight(1f),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.Search,
          contentDescription = null,
          tint = searchFg,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.books_tab_search),
          color = searchFg,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun MyBooksShelfSection(
  items: List<DownloadedItem>,
  progressMap: Map<String, BookReadingProgress>,
  globalBookmarks: List<GlobalBookBookmark>,
  onOpenBook: (DownloadedItem, Int?) -> Unit,
  onOpenExternal: (DownloadedItem) -> Unit,
  onShareBook: (DownloadedItem) -> Unit,
  onDeleteBook: (DownloadedItem) -> Unit,
  onToggleFavorite: (DownloadedItem) -> Unit,
  onSetStatus: (DownloadedItem, ReadingStatus) -> Unit,
  onSetCollection: (DownloadedItem, String) -> Unit,
  onRemoveGlobalBookmark: (GlobalBookBookmark) -> Unit,
  onPickLocalBook: () -> Unit,
  onSwitchToSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(BookShelfFilter.ALL) }
  var sortOrder by remember { mutableStateOf(BookShelfSortOrder.RECENT) }
  var collectionFilter by remember { mutableStateOf<String?>(null) }
  var showSortMenu by remember { mutableStateOf(false) }
  var showGlobalBookmarks by remember { mutableStateOf(false) }
  var editingCollectionItem by remember { mutableStateOf<DownloadedItem?>(null) }

  val collections = remember(progressMap) { BookShelfHelper.availableCollections(progressMap) }
  val visibleBooks =
    remember(items, progressMap, filter, collectionFilter, searchQuery, sortOrder) {
      BookShelfHelper.filterAndSort(items, progressMap, filter, collectionFilter, searchQuery, sortOrder)
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item { Spacer(modifier = Modifier.height(2.dp)) }

    // Top actions: Pick local file + Global bookmarks/quotes + Sort
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onPickLocalBook,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.books_add_local_file),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedButton(
          onClick = { showGlobalBookmarks = true },
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(globalBookmarks.size.toString())
        }
        Box {
          IconButton(onClick = { showSortMenu = true }) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Sort,
              contentDescription = stringResource(R.string.history_sort_filter),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          DropdownMenu(
            expanded = showSortMenu,
            onDismissRequest = { showSortMenu = false },
          ) {
            listOf(
              BookShelfSortOrder.RECENT to R.string.books_sort_recent,
              BookShelfSortOrder.TITLE to R.string.books_sort_title,
              BookShelfSortOrder.FORMAT to R.string.books_sort_format,
              BookShelfSortOrder.PROGRESS to R.string.books_sort_progress,
            ).forEach { (ord, labelRes) ->
              DropdownMenuItem(
                text = { Text(stringResource(labelRes)) },
                trailingIcon = {
                  if (sortOrder == ord) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
                },
                onClick = {
                  sortOrder = ord
                  showSortMenu = false
                },
              )
            }
          }
        }
      }
    }

    if (items.isNotEmpty()) {
      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = {
            Text(
              text = stringResource(R.string.books_shelf_search_hint),
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      item {
        ScrollableChipRow {
          listOf(
            BookShelfFilter.ALL to R.string.books_filter_all,
            BookShelfFilter.READING to R.string.books_filter_reading,
            BookShelfFilter.TO_READ to R.string.books_filter_to_read,
            BookShelfFilter.READ to R.string.books_filter_read,
            BookShelfFilter.FAVORITES to R.string.books_filter_favorites,
            BookShelfFilter.MANGA to R.string.books_filter_manga,
          ).forEach { (f, labelRes) ->
            FilterChip(
              selected = filter == f,
              onClick = { filter = f },
              label = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
            )
          }
        }
      }

      if (collections.isNotEmpty()) {
        item {
          ScrollableChipRow {
            FilterChip(
              selected = collectionFilter == null,
              onClick = { collectionFilter = null },
              leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(15.dp)) },
              label = { Text(stringResource(R.string.history_filter_folder_all), maxLines = 1, softWrap = false) },
            )
            collections.forEach { coll ->
              FilterChip(
                selected = collectionFilter.equals(coll, ignoreCase = true),
                onClick = {
                  collectionFilter = if (collectionFilter.equals(coll, ignoreCase = true)) null else coll
                },
                label = { Text(coll, maxLines = 1, softWrap = false) },
              )
            }
          }
        }
      }
    }

    if (items.isEmpty()) {
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          KawaiiEmptyState(message = stringResource(R.string.books_shelf_empty))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onPickLocalBook, shape = RoundedCornerShape(14.dp)) {
              Text(stringResource(R.string.books_add_local_file))
            }
            OutlinedButton(onClick = onSwitchToSearch, shape = RoundedCornerShape(14.dp)) {
              Text(stringResource(R.string.books_tab_search))
            }
          }
        }
      }
    } else if (visibleBooks.isEmpty()) {
      item {
        KawaiiEmptyState(message = stringResource(R.string.no_matching_files))
      }
    } else {
      items(visibleBooks, key = { BookShelfHelper.buildBookKey(it.id, it.contentUri, it.fileName) }) { book ->
        val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
        val prog = progressMap[key]
        MyBookShelfCard(
          item = book,
          progress = prog,
          onOpen = { onOpenBook(book, null) },
          onOpenExternal = { onOpenExternal(book) },
          onShare = { onShareBook(book) },
          onDelete = { onDeleteBook(book) },
          onToggleFavorite = { onToggleFavorite(book) },
          onSetStatus = { st -> onSetStatus(book, st) },
          onEditCollection = { editingCollectionItem = book },
        )
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }

  if (showGlobalBookmarks) {
    GlobalBookBookmarksSheet(
      bookmarks = globalBookmarks,
      onOpenBookmark = { gb ->
        val target =
          items.firstOrNull { BookShelfHelper.buildBookKey(it.id, it.contentUri, it.fileName) == gb.bookKey }
        if (target != null) {
          onOpenBook(target, gb.bookmark.pageIndex)
        }
      },
      onDeleteBookmark = onRemoveGlobalBookmark,
      onDismiss = { showGlobalBookmarks = false },
    )
  }

  editingCollectionItem?.let { book ->
    val key = BookShelfHelper.buildBookKey(book.id, book.contentUri, book.fileName)
    val currentColl = progressMap[key]?.collection.orEmpty()
    EditBookCollectionDialog(
      currentCollection = currentColl,
      existingCollections = collections,
      onSave = { nextColl ->
        onSetCollection(book, nextColl)
        editingCollectionItem = null
      },
      onDismiss = { editingCollectionItem = null },
    )
  }
}

@Composable
private fun MyBookShelfCard(
  item: DownloadedItem,
  progress: BookReadingProgress?,
  onOpen: () -> Unit,
  onOpenExternal: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSetStatus: (ReadingStatus) -> Unit,
  onEditCollection: () -> Unit,
) {
  val context = LocalContext.current
  val format = remember(item) { BookReaderFormat.detect(item.fileName, item.mimeType) }
  var coverBitmap by remember(item.contentUri) { mutableStateOf<Bitmap?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }

  LaunchedEffect(item.contentUri) {
    coverBitmap = BookCoverExtractor.extractThumbnail(context, item.contentUri, item.fileName, item.mimeType)
  }

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Book cover thumbnail + format badge
      Box(
        modifier =
          Modifier
            .width(56.dp)
            .height(78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = coverBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = item.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(26.dp),
          )
        }
        Surface(
          color = Color.Black.copy(alpha = 0.72f),
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
        ) {
          Text(
            text = format.badge,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = item.fileName.substringBeforeLast('.'),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val metaParts = mutableListOf<String>()
        if (item.sizeBytes > 0L) metaParts += formatFileSize(item.sizeBytes)
        if (progress != null && progress.totalPages > 0) {
          metaParts += stringResource(R.string.books_page_progress, progress.lastPage + 1, progress.totalPages)
        }
        if (progress?.collection?.isNotBlank() == true) {
          metaParts += progress.collection
        }
        Text(
          text = metaParts.joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (progress != null && progress.totalPages > 0) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LinearProgressIndicator(
              progress = { progress.progressFraction },
              modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(4.dp)),
            )
            Text(
              text = "${progress.progressPercent}%",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
          }
        }
        val statusLabelRes =
          when (progress?.status) {
            ReadingStatus.READING -> R.string.books_filter_reading
            ReadingStatus.TO_READ -> R.string.books_filter_to_read
            ReadingStatus.READ -> R.string.books_filter_read
            else -> null
          }
        if (statusLabelRes != null || BookShelfHelper.isMangaItem(item)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (statusLabelRes != null) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = stringResource(statusLabelRes),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            if (BookShelfHelper.isMangaItem(item)) {
              Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.books_filter_manga),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
          Icon(
            imageVector = if (progress?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = null,
            tint =
              if (progress?.isFavorite == true) {
                MaterialTheme.colorScheme.secondary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            modifier = Modifier.size(18.dp),
          )
        }
        Box {
          IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.books_action_read)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                menuExpanded = false
                onOpen()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.books_action_collection)) },
              leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                menuExpanded = false
                onEditCollection()
              },
            )
            HorizontalDivider()
            listOf(
              ReadingStatus.READING to R.string.books_filter_reading,
              ReadingStatus.TO_READ to R.string.books_filter_to_read,
              ReadingStatus.READ to R.string.books_filter_read,
            ).forEach { (st, labelRes) ->
              DropdownMenuItem(
                text = { Text(stringResource(labelRes)) },
                trailingIcon = {
                  if (progress?.status == st) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                },
                onClick = {
                  menuExpanded = false
                  onSetStatus(st)
                },
              )
            }
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                menuExpanded = false
                onOpenExternal()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_share)) },
              leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                menuExpanded = false
                onShare()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
              leadingIcon = {
                Icon(
                  Icons.Default.Delete,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
              },
              onClick = {
                menuExpanded = false
                onDelete()
              },
            )
          }
        }
      }
    }
  }
}

package com.example.videodownloader.ui.cinema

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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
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
import com.example.videodownloader.data.CinemaCategory
import com.example.videodownloader.data.CinemaMetadataClient
import com.example.videodownloader.data.CinemaSearchResult
import com.example.videodownloader.data.CinemaSeriesHelper
import com.example.videodownloader.data.CinemaSource
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MediaBookmarkCodec
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.SourceVisibilityHelper
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.EditableBuiltInSource
import com.example.videodownloader.ui.common.ManageBuiltInSourcesDialog
import com.example.videodownloader.ui.common.SourcesMenuActionButton
import com.example.videodownloader.ui.common.BookmarksBottomSheet
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.CompactSelectorPill
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.StyledDropdownMenuItem
import com.example.videodownloader.ui.common.formatCinemaSourcesLabel
import com.example.videodownloader.ui.common.QueueStatusSummaryCard
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.loadRemoteImageBitmap
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.common.readClipboardTextOrNull

private val cinemaVideoQualities = VideoQuality.entries.filterNot { it.isAudioOnly || it.isGif }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CinemaScreen(
  viewModel: CinemaViewModel,
  snackbarHostState: SnackbarHostState,
  bottomBar: @Composable () -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onEnqueueDownloadAll: (List<DownloadRequestOptions>) -> Unit = {},
  onOpenInBrowser: (String) -> Unit,
  isQueueDownloading: Boolean = false,
  isQueuePaused: Boolean = false,
  activeTrackLabel: String? = null,
  queueProgressPercent: Float = 0f,
  queueStatusMessage: String? = null,
  queueErrorMessage: String? = null,
  onOpenDownloaderTab: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  onOpenVideoPlayer: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  var showBookmarksSheet by remember { mutableStateOf(false) }
  var showManageSourcesDialog by remember { mutableStateOf(false) }
  var qualityOptionsExpanded by remember { mutableStateOf(false) }
  var sourceExpanded by remember { mutableStateOf(false) }
  var audioLangExpanded by remember { mutableStateOf(false) }
  var subLangExpanded by remember { mutableStateOf(false) }

  val appPrefs = remember(context) { (context.applicationContext as? VideoDownloaderApp)?.preferences }
  val sourcesRevision by (appPrefs?.sourcesRevisionFlow ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0L) }).collectAsStateWithLifecycle()
  val hiddenCinemaNames = remember(appPrefs, sourcesRevision) { appPrefs?.getHiddenCinemaSources().orEmpty() }
  val sourceLabelOverrides = remember(appPrefs, sourcesRevision) { appPrefs?.getSourceLabelOverrides().orEmpty() }
  val editableCinemaSources =
    remember {
      CinemaSource.entries
        .filter { it != CinemaSource.AUTO }
        .map { EditableBuiltInSource(it.name, it.label) }
    }

  val bookmarkedIds = remember(state.bookmarks) { state.bookmarks.mapTo(HashSet()) { it.id } }
  val totalBookmarkUpdates = remember(state.bookmarks) { state.bookmarks.sumOf { it.newUpdatesCount } }

  LaunchedEffect(Unit) {
    viewModel.syncPreferences()
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      com.example.videodownloader.ui.common.KawaiiSectionHeader(
        title = stringResource(R.string.title_movies),
        icon = Icons.Default.Movie,
        actions = {
          IconButton(onClick = onOpenVideoPlayer, modifier = Modifier.size(40.dp)) {
            Icon(
              imageVector = Icons.Default.PlayCircleOutline,
              contentDescription = stringResource(R.string.action_open_player),
              modifier = Modifier.size(22.dp),
            )
          }
          IconButton(onClick = { showBookmarksSheet = true }, modifier = Modifier.size(40.dp)) {
            BadgedBox(
              badge = {
                val badgeNum = if (totalBookmarkUpdates > 0) totalBookmarkUpdates else state.bookmarks.size
                if (badgeNum > 0) {
                  Badge { Text(badgeNum.toString()) }
                }
              },
            ) {
              Icon(
                Icons.Default.Bookmarks,
                contentDescription = "Watch later bookmarks",
                modifier = Modifier.size(22.dp),
              )
            }
          }
          SourcesMenuActionButton(
            allSources = editableCinemaSources,
            hiddenNames = hiddenCinemaNames,
            labelOverrides = sourceLabelOverrides,
            prefix = SourceVisibilityHelper.PREFIX_CINEMA,
            onOpenManageDialog = { showManageSourcesDialog = true },
            onRestoreOne = { name ->
              appPrefs?.setHiddenCinemaSources(hiddenCinemaNames - name)
            },
            onRestoreAll = {
              appPrefs?.setHiddenCinemaSources(emptySet())
              appPrefs?.setSourceLabelOverrides(
                sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_CINEMA) },
              )
            },
          )
          IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
            Icon(
              Icons.Default.Settings,
              contentDescription = stringResource(R.string.action_settings),
              modifier = Modifier.size(22.dp),
            )
          }
        },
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
          label = {
            Text(
              text = stringResource(R.string.cinema_search_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = stringResource(R.string.cinema_search_placeholder),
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
          CinemaCategory.entries.forEach { category ->
            CompactSelectorPill(
              label = category.localizedLabel(),
              selected = state.selectedCategory == category,
              onClick = { viewModel.onCategorySelected(category) },
            )
          }
          CompactSelectorPill(
            leadingIcon = Icons.Default.Timer,
            label = stringResource(R.string.cinema_10_min),
            selected = state.fullLengthOnly,
            onClick = { viewModel.onFullLengthOnlyChanged(!state.fullLengthOnly) },
          )
        }
      }

      item {
        val subtitlesLabel = stringResource(R.string.action_subtitles)
        val activeSummary =
          buildList {
            add(state.selectedQuality.localizedLabel())
            if (state.includeSubtitles) add(subtitlesLabel)
          }
        val toggleLabel =
          stringResource(R.string.action_more_selected, activeSummary.joinToString(", "))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ScrollableChipRow {
            Box {
              ExpandableToggleChip(
                label = toggleLabel,
                selected = true,
                expanded = qualityOptionsExpanded,
                onClick = {
                  sourceExpanded = false
                  audioLangExpanded = false
                  subLangExpanded = false
                  qualityOptionsExpanded = true
                },
                contentDescription =
                  if (qualityOptionsExpanded) {
                    "Hide quality and subtitle options"
                  } else {
                    "Show quality and subtitle options"
                  },
              )
              DropdownMenu(
                expanded = qualityOptionsExpanded,
                onDismissRequest = { qualityOptionsExpanded = false },
                shape = AppDropdownShape,
              ) {
                cinemaVideoQualities.forEach { quality ->
                  StyledDropdownMenuItem(
                    label = quality.localizedLabel(),
                    selected = state.selectedQuality == quality,
                    minContentWidth = 156.dp,
                    onClick = {
                      qualityOptionsExpanded = false
                      viewModel.onQualitySelected(quality)
                    },
                  )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                StyledDropdownMenuItem(
                  label = subtitlesLabel,
                  selected = state.includeSubtitles,
                  leadingIcon = Icons.Default.Subtitles,
                  minContentWidth = 156.dp,
                  onClick = { viewModel.onIncludeSubtitlesChanged(!state.includeSubtitles) },
                )
              }
            }
            Box {
              ExpandableToggleChip(
                label = stringResource(R.string.audio_lang_chip_label, state.selectedAudioLanguage.localizedLabel()),
                selected = state.selectedAudioLanguage != MediaLanguagePreference.AUTO,
                expanded = audioLangExpanded,
                onClick = {
                  qualityOptionsExpanded = false
                  sourceExpanded = false
                  subLangExpanded = false
                  audioLangExpanded = true
                },
                contentDescription =
                  if (audioLangExpanded) "Hide audio track options" else "Show audio track options",
              )
              DropdownMenu(
                expanded = audioLangExpanded,
                onDismissRequest = { audioLangExpanded = false },
                shape = AppDropdownShape,
              ) {
                MediaLanguagePreference.entries.forEach { lang ->
                  StyledDropdownMenuItem(
                    label = lang.localizedLabel(),
                    selected = state.selectedAudioLanguage == lang,
                    minContentWidth = 148.dp,
                    onClick = {
                      audioLangExpanded = false
                      viewModel.onAudioLanguageSelected(lang)
                    },
                  )
                }
              }
            }
            if (state.includeSubtitles) {
              Box {
                ExpandableToggleChip(
                  label = stringResource(R.string.sub_lang_chip_label, state.selectedSubtitleLanguage.localizedLabel()),
                  selected = state.selectedSubtitleLanguage != MediaLanguagePreference.AUTO,
                  expanded = subLangExpanded,
                  onClick = {
                    qualityOptionsExpanded = false
                    sourceExpanded = false
                    audioLangExpanded = false
                    subLangExpanded = true
                  },
                  contentDescription =
                    if (subLangExpanded) "Hide subtitle language options" else "Show subtitle language options",
                )
                DropdownMenu(
                  expanded = subLangExpanded,
                  onDismissRequest = { subLangExpanded = false },
                  shape = AppDropdownShape,
                ) {
                  MediaLanguagePreference.entries.forEach { lang ->
                    StyledDropdownMenuItem(
                      label = lang.localizedLabel(),
                      selected = state.selectedSubtitleLanguage == lang,
                      minContentWidth = 148.dp,
                      onClick = {
                        subLangExpanded = false
                        viewModel.onSubtitleLanguageSelected(lang)
                      },
                    )
                  }
                }
              }
            }
            Box {
              ExpandableToggleChip(
                label = stringResource(R.string.source_chip_label, formatCinemaSourcesLabel(state.selectedSources)),
                selected = true,
                expanded = sourceExpanded,
                onClick = {
                  qualityOptionsExpanded = false
                  audioLangExpanded = false
                  subLangExpanded = false
                  sourceExpanded = true
                },
                contentDescription =
                  if (sourceExpanded) "Hide source options" else "Show source options",
              )
              DropdownMenu(
                expanded = sourceExpanded,
                onDismissRequest = { sourceExpanded = false },
                shape = AppDropdownShape,
              ) {
                CinemaSource.entries
                  .filter { it == CinemaSource.AUTO || it.name !in hiddenCinemaNames }
                  .forEach { source ->
                    val isSelected = source in state.selectedSources
                    val label =
                      if (source == CinemaSource.AUTO) {
                        source.localizedLabel()
                      } else {
                        SourceVisibilityHelper.resolveLabel(
                          SourceVisibilityHelper.PREFIX_CINEMA,
                          source.name,
                          source.localizedLabel(),
                          sourceLabelOverrides,
                        )
                      }
                    StyledDropdownMenuItem(
                      label = label,
                      selected = isSelected,
                      minContentWidth = 180.dp,
                      onClick = {
                        viewModel.onSourceSelected(source)
                        if (source == CinemaSource.AUTO) {
                          sourceExpanded = false
                        }
                      },
                    )
                  }
              }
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
            Text(stringResource(R.string.cinema_find_btn))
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
                      CinemaMetadataClient.buildBrowserSearchUrl(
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
                  CinemaMetadataClient.buildBrowserSearchUrl(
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

        items(state.results, key = { "${it.sourceLabel}_${it.id}_${it.downloadUrl}" }) { item ->
          val isSaved = MediaBookmarkCodec.bookmarkIdForCinema(item) in bookmarkedIds
          CinemaResultCard(
            item = item,
            isBookmarked = isSaved,
            onToggleBookmark = { viewModel.toggleBookmark(item) },
            onOpenSeriesEpisodes = {
              if (item.categoryLabel == "Web") {
                onOpenInBrowser(item.downloadUrl)
              } else {
                viewModel.openSeriesEpisodes(item)
              }
            },
            onOpenInBrowser = { onOpenInBrowser(item.downloadUrl) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }

  if (showManageSourcesDialog && appPrefs != null) {
    ManageBuiltInSourcesDialog(
      allSources = editableCinemaSources,
      hiddenNames = hiddenCinemaNames,
      labelOverrides = sourceLabelOverrides,
      prefix = SourceVisibilityHelper.PREFIX_CINEMA,
      onHideSource = { name -> appPrefs.setHiddenCinemaSources(hiddenCinemaNames + name) },
      onRestoreSource = { name -> appPrefs.setHiddenCinemaSources(hiddenCinemaNames - name) },
      onRestoreAll = {
        appPrefs.setHiddenCinemaSources(emptySet())
        appPrefs.setSourceLabelOverrides(
          sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_CINEMA) },
        )
      },
      onRenameSource = { enumName, newName ->
        val next = sourceLabelOverrides.toMutableMap()
        val k = SourceVisibilityHelper.key(SourceVisibilityHelper.PREFIX_CINEMA, enumName)
        if (newName == null) next.remove(k) else next[k] = newName
        appPrefs.setSourceLabelOverrides(next)
      },
      onDismiss = { showManageSourcesDialog = false },
    )
  }

  if (showBookmarksSheet) {
    BookmarksBottomSheet(
      title = stringResource(R.string.bookmarks_watch_later),
      bookmarks = state.bookmarks,
      isCheckingUpdates = state.isCheckingUpdates,
      updateStatusMessage = state.updateStatusMessage,
      canCheckUpdates = state.bookmarks.isNotEmpty(),
      onDismiss = { showBookmarksSheet = false },
      onCheckUpdates = viewModel::checkBookmarksForUpdates,
      onOpenBookmark = { bookmark ->
        viewModel.openSeriesEpisodes(viewModel.toCinemaSearchResult(bookmark))
      },
      onOpenInBrowser = { bookmark -> onOpenInBrowser(bookmark.webUrl) },
      onRemoveBookmark = viewModel::removeBookmark,
    )
  }

  state.seriesSeed?.let { seed ->
    CinemaEpisodesSheet(
      seed = seed,
      isLoading = state.isLoadingSeriesEpisodes,
      error = state.seriesEpisodesError,
      allEpisodes = state.seriesEpisodes,
      visibleEpisodes = state.visibleSeriesEpisodes,
      sameAuthorCount = state.sameAuthorEpisodeCount,
      sameAuthorOnly = state.sameAuthorOnly,
      selectedUrls = state.selectedEpisodeUrls,
      selectedQuality = state.selectedQuality,
      onSameAuthorOnlyChanged = viewModel::onSameAuthorOnlyChanged,
      onDismiss = viewModel::dismissSeriesSheet,
      onToggleEpisode = viewModel::toggleEpisodeSelection,
      onSelectAll = viewModel::selectAllEpisodes,
      onClearAll = viewModel::clearEpisodeSelection,
      onDownloadSingle = { episode ->
        onEnqueueDownload(viewModel.buildDownloadOptions(episode))
      },
      onDownloadSelected = {
        val list = viewModel.buildSelectedEpisodesDownloadOptions()
        viewModel.dismissSeriesSheet()
        if (list.isNotEmpty()) {
          onEnqueueDownloadAll(list)
        }
      },
      onOpenInBrowser = {
        viewModel.dismissSeriesSheet()
        onOpenInBrowser(seed.downloadUrl)
      },
    )
  }
}

@Composable
private fun CinemaResultCard(
  item: CinemaSearchResult,
  isBookmarked: Boolean,
  onToggleBookmark: () -> Unit,
  onOpenSeriesEpisodes: () -> Unit,
  onOpenInBrowser: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onOpenSeriesEpisodes),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CinemaPosterThumbnail(url = item.thumbnailUrl)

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
            item.categoryLabel?.takeIf { it.isNotBlank() }?.let(::add)
            item.durationSeconds?.takeIf { it > 0 }?.let { add(formatTimecode(it.toLong())) }
            item.year?.takeIf { it.isNotBlank() }?.let(::add)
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
            contentDescription = if (isBookmarked) "Remove bookmark" else "Save to watch later",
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
        FilledTonalIconButton(onClick = onOpenSeriesEpisodes) {
          Icon(
            Icons.AutoMirrored.Filled.List,
            contentDescription = "Open ${item.title}",
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CinemaEpisodesSheet(
  seed: CinemaSearchResult,
  isLoading: Boolean,
  error: String?,
  allEpisodes: List<CinemaSearchResult>,
  visibleEpisodes: List<CinemaSearchResult>,
  sameAuthorCount: Int,
  sameAuthorOnly: Boolean,
  selectedUrls: Set<String>,
  selectedQuality: VideoQuality,
  onSameAuthorOnlyChanged: (Boolean) -> Unit,
  onDismiss: () -> Unit,
  onToggleEpisode: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onDownloadSingle: (CinemaSearchResult) -> Unit,
  onDownloadSelected: () -> Unit,
  onOpenInBrowser: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = CinemaSeriesHelper.extractSeriesBaseTitle(seed.title).ifBlank { seed.title },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text =
          listOfNotNull(
            seed.author,
            seed.sourceLabel,
            stringResource(R.string.cinema_quality_meta, selectedQuality.localizedLabel()),
          ).joinToString(" • "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Button(
        onClick = { onDownloadSingle(seed) },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          Icons.Default.Download,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.action_download))
      }

      when {
        isLoading -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(stringResource(R.string.cinema_loading_episodes))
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
          if (!seed.author.isNullOrBlank() || !seed.authorId.isNullOrBlank()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              FilterChip(
                selected = sameAuthorOnly,
                onClick = { onSameAuthorOnlyChanged(true) },
                label = { Text(stringResource(R.string.cinema_same_author, sameAuthorCount)) },
              )
              FilterChip(
                selected = !sameAuthorOnly,
                onClick = { onSameAuthorOnlyChanged(false) },
                label = { Text(stringResource(R.string.cinema_all_related, allEpisodes.size)) },
              )
            }
          }

          val visibleUrlSet = visibleEpisodes.mapTo(HashSet()) { it.downloadUrl }
          val selectedVisibleCount = selectedUrls.count { it in visibleUrlSet }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.cinema_episodes_selected, visibleEpisodes.size, selectedVisibleCount),
              style = MaterialTheme.typography.labelLarge,
            )
            Row {
              TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_all)) }
              TextButton(onClick = onClearAll) { Text(stringResource(R.string.action_clear)) }
            }
          }
          HorizontalDivider()
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(visibleEpisodes, key = { it.downloadUrl }) { ep ->
              val epMeta =
                listOfNotNull(
                  ep.author,
                  ep.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) },
                  ep.sourceLabel,
                ).joinToString(" • ")

              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { onToggleEpisode(ep.downloadUrl) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = ep.downloadUrl in selectedUrls,
                  onCheckedChange = { onToggleEpisode(ep.downloadUrl) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = ep.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (epMeta.isNotBlank()) {
                    Text(
                      text = epMeta,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(onClick = { onDownloadSingle(ep) }) {
                  Icon(
                    Icons.Default.Download,
                    contentDescription = "Download ${ep.title}",
                  )
                }
              }
            }
          }
          Button(
            onClick = onDownloadSelected,
            enabled = selectedVisibleCount > 0,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(R.string.action_download_count, selectedVisibleCount))
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun CinemaPosterThumbnail(url: String?) {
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

  val shape = RoundedCornerShape(8.dp)
  if (bitmap != null) {
    Image(
      bitmap = bitmap!!,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.width(80.dp).height(54.dp).clip(shape),
    )
  } else {
    Box(
      modifier =
        Modifier
          .width(80.dp)
          .height(54.dp)
          .clip(shape)
          .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Default.Movie,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}

package com.example.videodownloader.ui.music

import android.content.Context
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MusicSearchResult
import com.example.videodownloader.data.MusicSource
import com.example.videodownloader.data.SourceVisibilityHelper
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.EditableBuiltInSource
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.CompactSelectorPill
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.StyledDropdownMenuItem
import com.example.videodownloader.ui.common.ManageBuiltInSourcesDialog
import com.example.videodownloader.ui.common.SourcesMenuActionButton
import com.example.videodownloader.ui.common.formatMusicSourcesLabel
import com.example.videodownloader.ui.common.QueueStatusSummaryCard
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.loadRemoteImageBitmap
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.common.readClipboardTextOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicScreen(
  viewModel: MusicViewModel,
  snackbarHostState: SnackbarHostState,
  bottomBar: @Composable () -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onEnqueueDownloadAll: (List<DownloadRequestOptions>) -> Unit,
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
  var showManageSourcesDialog by remember { mutableStateOf(false) }
  var formatExpanded by remember { mutableStateOf(false) }
  var bitrateExpanded by remember { mutableStateOf(false) }
  var sourceExpanded by remember { mutableStateOf(false) }

  val appPrefs = remember(context) { (context.applicationContext as? VideoDownloaderApp)?.preferences }
  val sourcesRevision by (appPrefs?.sourcesRevisionFlow ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0L) }).collectAsStateWithLifecycle()
  val hiddenMusicNames = remember(appPrefs, sourcesRevision) { appPrefs?.getHiddenMusicSources().orEmpty() }
  val sourceLabelOverrides = remember(appPrefs, sourcesRevision) { appPrefs?.getSourceLabelOverrides().orEmpty() }
  val editableMusicSources =
    remember {
      MusicSource.entries
        .filter { it != MusicSource.AUTO }
        .map { EditableBuiltInSource(it.name, it.label) }
    }

  LaunchedEffect(Unit) {
    viewModel.syncPreferences()
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      com.example.videodownloader.ui.common.KawaiiSectionHeader(
        title = stringResource(R.string.title_music),
        icon = Icons.Default.MusicNote,
        actions = {
          SourcesMenuActionButton(
            allSources = editableMusicSources,
            hiddenNames = hiddenMusicNames,
            labelOverrides = sourceLabelOverrides,
            prefix = SourceVisibilityHelper.PREFIX_MUSIC,
            onOpenManageDialog = { showManageSourcesDialog = true },
            onRestoreOne = { name -> appPrefs?.setHiddenMusicSources(hiddenMusicNames - name) },
            onRestoreAll = {
              appPrefs?.setHiddenMusicSources(emptySet())
              appPrefs?.setSourceLabelOverrides(
                sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_MUSIC) },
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
              text = stringResource(R.string.music_search_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = stringResource(R.string.music_search_placeholder),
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
        val showBitratePicker = state.selectedAudioFormat != AudioFormat.FLAC
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ScrollableChipRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box {
              CompactSelectorPill(
                leadingIcon = Icons.Default.AudioFile,
                label = state.selectedAudioFormat.label,
                showChevron = true,
                expanded = formatExpanded,
                selected = true,
                horizontalPadding = 8.dp,
                onClick = {
                  bitrateExpanded = false
                  sourceExpanded = false
                  formatExpanded = true
                },
              )
              DropdownMenu(
                expanded = formatExpanded,
                onDismissRequest = { formatExpanded = false },
                shape = AppDropdownShape,
              ) {
                AudioFormat.entries.forEach { format ->
                  StyledDropdownMenuItem(
                    label = format.label,
                    selected = state.selectedAudioFormat == format,
                    minContentWidth = 148.dp,
                    onClick = {
                      formatExpanded = false
                      viewModel.onAudioFormatSelected(format)
                    },
                  )
                }
              }
            }
            if (showBitratePicker) {
              Box {
                ExpandableToggleChip(
                  label = stringResource(R.string.bitrate_chip_label, state.selectedBitrate.localizedLabel()),
                  selected = true,
                  expanded = bitrateExpanded,
                  onClick = {
                    formatExpanded = false
                    sourceExpanded = false
                    bitrateExpanded = true
                  },
                  contentDescription =
                    if (bitrateExpanded) "Hide bitrate options" else "Show bitrate options",
                )
                DropdownMenu(
                  expanded = bitrateExpanded,
                  onDismissRequest = { bitrateExpanded = false },
                  shape = AppDropdownShape,
                ) {
                  AudioBitrate.entries.forEach { bitrate ->
                    StyledDropdownMenuItem(
                      label = bitrate.localizedLabel(),
                      selected = state.selectedBitrate == bitrate,
                      minContentWidth = 156.dp,
                      onClick = {
                        bitrateExpanded = false
                        viewModel.onAudioBitrateSelected(bitrate)
                      },
                    )
                  }
                }
              }
            }
            CompactSelectorPill(
              leadingIcon = Icons.Default.Lyrics,
              label = stringResource(R.string.music_lyrics_chip),
              selected = state.embedLyrics,
              onClick = { viewModel.onEmbedLyricsChanged(!state.embedLyrics) },
            )
            Box {
              ExpandableToggleChip(
                label = stringResource(R.string.source_chip_label, formatMusicSourcesLabel(state.selectedSources)),
                selected = true,
                expanded = sourceExpanded,
                onClick = {
                  formatExpanded = false
                  bitrateExpanded = false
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
                MusicSource.entries
                  .filter { it == MusicSource.AUTO || it.name !in hiddenMusicNames }
                  .forEach { source ->
                    val isSelected = source in state.selectedSources
                    val label =
                      if (source == MusicSource.AUTO) {
                        source.localizedLabel()
                      } else {
                        SourceVisibilityHelper.resolveLabel(
                          SourceVisibilityHelper.PREFIX_MUSIC,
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
                        viewModel.onMusicSourceSelected(source)
                        if (source == MusicSource.AUTO) {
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
            Text(stringResource(R.string.music_find_btn))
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
            Text(
              text = state.errorMessage.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      if (state.isTruncated) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.music_spotify_truncated),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      if (state.tracks.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            val headerTitle =
              state.collectionTitle?.takeIf { it.isNotBlank() }?.let { "$it (${state.tracks.size})" }
                ?: stringResource(R.string.results_header, state.tracks.size)
            Text(
              text = headerTitle,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (state.tracks.size > 1) {
              Spacer(modifier = Modifier.width(8.dp))
              FilledTonalButton(
                onClick = { onEnqueueDownloadAll(viewModel.buildAllDownloadOptions()) },
              ) {
                Icon(
                  Icons.Default.Download,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_download_all))
              }
            }
          }
        }

        items(state.tracks, key = { "${it.id}_${it.downloadUrl}" }) { track ->
          MusicTrackCard(
            track = track,
            onDownload = { onEnqueueDownload(viewModel.buildDownloadOptions(track)) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }

  if (showManageSourcesDialog && appPrefs != null) {
    ManageBuiltInSourcesDialog(
      allSources = editableMusicSources,
      hiddenNames = hiddenMusicNames,
      labelOverrides = sourceLabelOverrides,
      prefix = SourceVisibilityHelper.PREFIX_MUSIC,
      onHideSource = { name -> appPrefs.setHiddenMusicSources(hiddenMusicNames + name) },
      onRestoreSource = { name -> appPrefs.setHiddenMusicSources(hiddenMusicNames - name) },
      onRestoreAll = {
        appPrefs.setHiddenMusicSources(emptySet())
        appPrefs.setSourceLabelOverrides(
          sourceLabelOverrides.filterKeys { !it.startsWith(SourceVisibilityHelper.PREFIX_MUSIC) },
        )
      },
      onRenameSource = { enumName, newName ->
        val next = sourceLabelOverrides.toMutableMap()
        val k = SourceVisibilityHelper.key(SourceVisibilityHelper.PREFIX_MUSIC, enumName)
        if (newName == null) next.remove(k) else next[k] = newName
        appPrefs.setSourceLabelOverrides(next)
      },
      onDismiss = { showManageSourcesDialog = false },
    )
  }
}

@Composable
private fun MusicTrackCard(
  track: MusicSearchResult,
  onDownload: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onDownload),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      MusicArtworkThumbnail(url = track.thumbnailUrl)

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val subParts =
          buildList {
            track.artist?.takeIf { it.isNotBlank() }?.let(::add)
            track.album?.takeIf { it.isNotBlank() }?.let(::add)
            track.durationSeconds?.takeIf { it > 0 }?.let { add(formatTimecode(it.toLong())) }
            val resolvedSourceLabel =
              track.sourceLabel?.takeIf { it.isNotBlank() }
                ?: if (track.isSpotifySource) "Spotify" else null
            resolvedSourceLabel?.let(::add)
          }
        if (subParts.isNotEmpty()) {
          Text(
            text = subParts.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      FilledTonalIconButton(onClick = onDownload) {
        Icon(
          Icons.Default.Download,
          contentDescription = "Download ${track.title}",
        )
      }
    }
  }
}

@Composable
private fun MusicArtworkThumbnail(url: String?) {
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
      modifier = Modifier.size(56.dp).clip(shape),
    )
  } else {
    Box(
      modifier =
        Modifier
          .size(56.dp)
          .clip(shape)
          .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Default.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}

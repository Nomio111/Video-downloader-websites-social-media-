package com.example.videodownloader.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.videodownloader.R
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.blockParentHorizontalPager
import com.example.videodownloader.ui.common.smoothPagerPageTransition
import java.util.Locale
import kotlinx.coroutines.launch

enum class MusicSubTab {
  SONGS,
  FOLDERS,
  ALBUMS,
  ARTISTS,
}

data class MusicGroupSummary(
  val key: String,
  val title: String,
  val subtitle: String,
  val tracks: List<DeviceMediaItem>,
)

object MusicLibraryGrouper {
  const val UNKNOWN_LABEL = "<unknown>"

  fun normalizeLabel(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.isEmpty() || trimmed.equals("unknown", ignoreCase = true) || trimmed == "<unknown>") {
      UNKNOWN_LABEL
    } else {
      trimmed
    }
  }

  fun groupByAlbum(items: List<DeviceMediaItem>): List<MusicGroupSummary> {
    val buckets = linkedMapOf<String, Pair<String, MutableList<DeviceMediaItem>>>()
    for (item in items) {
      val label = normalizeLabel(item.album)
      val key = label.lowercase(Locale.ROOT)
      val existing = buckets[key]
      if (existing != null) existing.second += item else buckets[key] = label to mutableListOf(item)
    }
    return buckets.entries
      .map { (key, pair) ->
        val tracks = pair.second.sortedBy { it.title.lowercase(Locale.ROOT) }
        val artistSubtitle = normalizeLabel(tracks.firstOrNull()?.artist)
        MusicGroupSummary(key = key, title = pair.first, subtitle = artistSubtitle, tracks = tracks)
      }
      .sortedWith(compareBy<MusicGroupSummary> { it.title == UNKNOWN_LABEL }.thenBy { it.title.lowercase(Locale.ROOT) })
  }

  fun groupByArtist(items: List<DeviceMediaItem>): List<MusicGroupSummary> {
    val buckets = linkedMapOf<String, Pair<String, MutableList<DeviceMediaItem>>>()
    for (item in items) {
      val label = normalizeLabel(item.artist)
      val key = label.lowercase(Locale.ROOT)
      val existing = buckets[key]
      if (existing != null) existing.second += item else buckets[key] = label to mutableListOf(item)
    }
    return buckets.entries
      .map { (key, pair) ->
        val tracks = pair.second.sortedBy { it.title.lowercase(Locale.ROOT) }
        MusicGroupSummary(key = key, title = pair.first, subtitle = "", tracks = tracks)
      }
      .sortedWith(compareBy<MusicGroupSummary> { it.title == UNKNOWN_LABEL }.thenBy { it.title.lowercase(Locale.ROOT) })
  }
}

@Composable
internal fun MusicHubRootTab(
  allAudio: List<DeviceMediaItem>,
  folders: List<MediaFolderSummary>,
  savedPositions: Map<String, Long>,
  watchedUris: Set<String>,
  pinnedFolderKeys: Set<String>,
  selectedUris: Set<String>,
  hasPermission: Boolean,
  isScanning: Boolean,
  onRequestPermission: () -> Unit,
  onOpenDownloader: () -> Unit,
  onCycleSortOrder: () -> Unit,
  onPlayTracks: (target: DeviceMediaItem, playlist: List<DeviceMediaItem>) -> Unit,
  onOpenFolder: (MediaFolderSummary) -> Unit,
  onAddFolderToPlaylist: (MediaFolderSummary) -> Unit,
  onToggleFolderPin: (MediaFolderSummary) -> Unit,
  onRenameFolder: (MediaFolderSummary) -> Unit,
  onShowFolderInfo: (MediaFolderSummary) -> Unit,
  onResetFolderProgress: (MediaFolderSummary) -> Unit,
  onHideFolder: (MediaFolderSummary) -> Unit,
  onDeleteFolder: (MediaFolderSummary) -> Unit,
  onOpenAlbum: (MusicGroupSummary) -> Unit,
  onOpenArtist: (MusicGroupSummary) -> Unit,
  onToggleSelect: (DeviceMediaItem) -> Unit,
  onToggleWatched: (DeviceMediaItem) -> Unit,
  onPlayNext: (DeviceMediaItem) -> Unit,
  onAddToPlaylist: (DeviceMediaItem) -> Unit,
  onRename: (DeviceMediaItem) -> Unit,
  onShowInfo: (DeviceMediaItem) -> Unit,
  onResetProgress: (DeviceMediaItem) -> Unit,
  onShare: (DeviceMediaItem) -> Unit,
  onOpenExternal: (DeviceMediaItem) -> Unit,
  onDelete: (DeviceMediaItem) -> Unit,
) {
  val tabs = MusicSubTab.entries
  val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
  val coroutineScope = rememberCoroutineScope()
  val albums = remember(allAudio) { MusicLibraryGrouper.groupByAlbum(allAudio) }
  val artists = remember(allAudio) { MusicLibraryGrouper.groupByArtist(allAudio) }
  val sortedSongs = remember(allAudio) { allAudio.sortedBy { it.title.lowercase(Locale.ROOT) } }

  Column(modifier = Modifier.fillMaxSize()) {
    // Soft rounded pill-chip subsection bar with instant animated selection feedback
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(HubBarBg)
          .blockParentHorizontalPager()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      tabs.forEachIndexed { index, subTab ->
        val selected = pagerState.currentPage == index
        val labelRes =
          when (subTab) {
            MusicSubTab.SONGS -> R.string.music_tab_songs
            MusicSubTab.FOLDERS -> R.string.music_tab_folders
            MusicSubTab.ALBUMS -> R.string.music_tab_albums
            MusicSubTab.ARTISTS -> R.string.music_tab_artists
          }
        val chipBg by
          androidx.compose.animation.animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else HubChipBg,
            label = "music_subtab_bg",
          )
        val chipText by
          androidx.compose.animation.animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else HubMuted,
            label = "music_subtab_text",
          )
        Surface(
          color = chipBg,
          shape = RoundedCornerShape(18.dp),
          onClick = {
            coroutineScope.launch {
              pagerState.animateScrollToPage(
                page = index,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
              )
            }
          },
        ) {
          Text(
            text = stringResource(labelRes),
            color = chipText,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }
    }

    HorizontalPager(
      state = pagerState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
    ) { page ->
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .smoothPagerPageTransition(pagerState = pagerState, page = page, minAlpha = 0.82f, minScale = 0.98f),
      ) {
      when (tabs[page]) {
        MusicSubTab.SONGS -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 16.dp),
          ) {
            item(key = "downloader_pill") {
              Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Surface(
                  color = HubChipBg,
                  shape = RoundedCornerShape(20.dp),
                  onClick = onOpenDownloader,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.Download,
                      contentDescription = null,
                      tint = HubText.copy(alpha = 0.85f),
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = stringResource(R.string.player_hub_downloader_chip),
                      color = HubText.copy(alpha = 0.9f),
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
              }
            }

            if (!hasPermission) {
              item(key = "music_perm_card") {
                Surface(
                  color = HubCardBg,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Text(
                      text = stringResource(R.string.player_hub_permission_hint),
                      color = HubText.copy(alpha = 0.88f),
                      style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.weight(1f),
                    )
                    Button(
                      onClick = onRequestPermission,
                      colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = HubOnAccent),
                      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                      Text(stringResource(R.string.player_hub_grant_permission), fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }

            // Big green Play All button + "Воспроизвести 24"
            if (sortedSongs.isNotEmpty()) {
              item(key = "play_all_row") {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable { onPlayTracks(sortedSongs.first(), sortedSongs) }
                      .padding(horizontal = 16.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(HubGreen),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Default.PlayArrow,
                      contentDescription = null,
                      tint = HubOnAccent,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Text(
                    text = stringResource(R.string.music_play_all),
                    color = HubText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                  )
                  Text(
                    text = "${sortedSongs.size}",
                    color = HubMuted,
                    fontSize = 16.sp,
                  )
                }
              }
            }

            if (isScanning && sortedSongs.isEmpty()) {
              item(key = "loading_songs") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = HubGreen)
                }
              }
            } else if (sortedSongs.isEmpty()) {
              item(key = "empty_songs") {
                KawaiiEmptyState(message = stringResource(R.string.player_empty_library))
              }
            } else {
              items(sortedSongs, key = { "song_${it.contentUri}" }) { track ->
                MusicSongRow(
                  track = track,
                  isSelectionMode = selectedUris.isNotEmpty(),
                  isSelected = track.contentUri in selectedUris,
                  isWatched = track.contentUri in watchedUris,
                  hasSavedProgress = (savedPositions[track.contentUri] ?: 0L) > 0L,
                  onClick = {
                    if (selectedUris.isNotEmpty()) onToggleSelect(track) else onPlayTracks(track, sortedSongs)
                  },
                  onLongClick = { onToggleSelect(track) },
                  onPlayNext = { onPlayNext(track) },
                  onAddToPlaylist = { onAddToPlaylist(track) },
                  onToggleWatched = { onToggleWatched(track) },
                  onRename = { onRename(track) },
                  onShowInfo = { onShowInfo(track) },
                  onResetProgress = { onResetProgress(track) },
                  onShare = { onShare(track) },
                  onOpenExternal = { onOpenExternal(track) },
                  onDelete = { onDelete(track) },
                )
              }
            }
          }
        }

        MusicSubTab.FOLDERS -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
          ) {
            item(key = "music_folders_header") {
              Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.player_hub_folders_count, folders.size),
                  color = HubText.copy(alpha = 0.85f),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                  letterSpacing = 0.6.sp,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onCycleSortOrder, modifier = Modifier.size(36.dp)) {
                  Icon(
                    Icons.Default.SwapVert,
                    contentDescription = stringResource(R.string.player_hub_sort),
                    tint = HubText,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
            if (folders.isEmpty()) {
              item(key = "empty_music_folders") {
                KawaiiEmptyState(message = stringResource(R.string.player_empty_library))
              }
            } else {
              items(folders, key = { "music_folder_${it.folderKey}" }) { folder ->
                val hasProgress = folder.items.any { (savedPositions[it.contentUri] ?: 0L) > 0L }
                FolderListRow(
                  folder = folder,
                  isPinned = folder.folderKey in pinnedFolderKeys,
                  hasSavedProgress = hasProgress,
                  onClick = { onOpenFolder(folder) },
                  onPlayAll = { folder.items.firstOrNull()?.let { first -> onPlayTracks(first, folder.items) } },
                  onAddToPlaylist = { onAddFolderToPlaylist(folder) },
                  onTogglePin = { onToggleFolderPin(folder) },
                  onRename = { onRenameFolder(folder) },
                  onShowInfo = { onShowFolderInfo(folder) },
                  onResetProgress = { onResetFolderProgress(folder) },
                  onHide = { onHideFolder(folder) },
                  onDeleteFolder = { onDeleteFolder(folder) },
                )
              }
            }
          }
        }

        MusicSubTab.ALBUMS -> {
          MusicGroupListView(
            groups = albums,
            isAlbum = true,
            onGroupClick = onOpenAlbum,
          )
        }

        MusicSubTab.ARTISTS -> {
          MusicGroupListView(
            groups = artists,
            isAlbum = false,
            onGroupClick = onOpenArtist,
          )
        }
      }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicSongRow(
  track: DeviceMediaItem,
  isSelectionMode: Boolean,
  isSelected: Boolean,
  isWatched: Boolean,
  hasSavedProgress: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onPlayNext: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onToggleWatched: () -> Unit,
  onRename: () -> Unit,
  onShowInfo: () -> Unit,
  onResetProgress: () -> Unit,
  onShare: () -> Unit,
  onOpenExternal: () -> Unit,
  onDelete: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val artistLabel = remember(track.artist) { MusicLibraryGrouper.normalizeLabel(track.artist) }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(if (isSelected) HubGreen.copy(alpha = 0.14f) else Color.Transparent)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 16.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isSelectionMode) {
      Checkbox(
        checked = isSelected,
        onCheckedChange = { onLongClick() },
        colors = CheckboxDefaults.colors(checkedColor = HubGreen, uncheckedColor = HubMuted, checkmarkColor = HubOnAccent),
      )
      Spacer(modifier = Modifier.width(6.dp))
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = track.title,
        color = HubText,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = artistLabel,
        color = HubMuted,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box {
      IconButton(onClick = { showMenu = true }, modifier = Modifier.size(38.dp)) {
        Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(20.dp))
      }
      DropdownMenu(
        expanded = showMenu,
        onDismissRequest = { showMenu = false },
        shape = AppDropdownShape,
      ) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_play_next)) },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
          onClick = {
            showMenu = false
            onPlayNext()
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
          onClick = {
            showMenu = false
            onAddToPlaylist()
          },
        )
        DropdownMenuItem(
          text = {
            Text(
              stringResource(
                if (isWatched) R.string.player_hub_mark_unwatched else R.string.player_hub_mark_watched,
              ),
            )
          },
          leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
          onClick = {
            showMenu = false
            onToggleWatched()
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_rename)) },
          leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
          onClick = {
            showMenu = false
            onRename()
          },
        )
        if (hasSavedProgress) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.player_hub_reset_progress)) },
            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
            onClick = {
              showMenu = false
              onResetProgress()
            },
          )
        }
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_info)) },
          leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
          onClick = {
            showMenu = false
            onShowInfo()
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.action_share)) },
          leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
          onClick = {
            showMenu = false
            onShare()
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.action_open_external_player)) },
          leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
          onClick = {
            showMenu = false
            onOpenExternal()
          },
        )
        HorizontalDivider()
        DropdownMenuItem(
          text = { Text(stringResource(R.string.action_delete_file), color = HubDanger) },
          leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = HubDanger) },
          onClick = {
            showMenu = false
            onDelete()
          },
        )
      }
    }
  }
}

@Composable
private fun MusicGroupListView(
  groups: List<MusicGroupSummary>,
  isAlbum: Boolean,
  onGroupClick: (MusicGroupSummary) -> Unit,
) {
  if (groups.isEmpty()) {
    KawaiiEmptyState(
      message = stringResource(R.string.player_empty_library),
      modifier = Modifier.fillMaxSize(),
    )
    return
  }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = 8.dp),
  ) {
    items(groups, key = { "${isAlbum}_${it.key}" }) { group ->
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { onGroupClick(group) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          color = HubCardBg,
          shape = if (isAlbum) RoundedCornerShape(10.dp) else CircleShape,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isAlbum) Icons.Default.Album else Icons.Default.Person,
              contentDescription = null,
              tint = HubGreen,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = group.title,
            color = HubText,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val sub =
            if (isAlbum && group.subtitle.isNotBlank()) {
              "${group.subtitle} • ${stringResource(R.string.music_tracks_count, group.tracks.size)}"
            } else {
              stringResource(R.string.music_tracks_count, group.tracks.size)
            }
          Text(
            text = sub,
            color = HubMuted,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = HubMuted,
        )
      }
    }
  }
}

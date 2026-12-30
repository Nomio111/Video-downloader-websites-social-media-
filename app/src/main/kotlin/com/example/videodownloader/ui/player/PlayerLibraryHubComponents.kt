package com.example.videodownloader.ui.player

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.blockParentHorizontalPager
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import java.util.UUID

internal fun filterItemsByQuery(items: List<DeviceMediaItem>, query: String): List<DeviceMediaItem> {
  val q = query.trim().lowercase()
  if (q.isEmpty()) return items
  return items.filter { it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q) }
}

@Composable
internal fun HubPillChip(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  Surface(
    color = HubChipBg,
    shape = RoundedCornerShape(22.dp),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Icon(icon, contentDescription = null, tint = HubText.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
      Text(label, color = HubText.copy(alpha = 0.92f), fontSize = 14.sp, maxLines = 1)
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContinueWatchingCard(
  item: DeviceMediaItem,
  savedPositionMs: Long,
  progressFraction: Float,
  onClick: () -> Unit,
  onRemoveFromRecent: () -> Unit,
  onResetProgress: () -> Unit,
  onPlayNext: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onShowInfo: () -> Unit,
  onDelete: () -> Unit,
) {
  val context = LocalContext.current
  var thumb by remember(item.contentUri) { mutableStateOf<Bitmap?>(null) }
  var showMenu by remember { mutableStateOf(false) }
  LaunchedEffect(item.contentUri) {
    thumb = DeviceMediaLibraryScanner.loadVideoThumbnail(context, item.contentUri)
  }

  Box(modifier = Modifier.width(164.dp)) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .combinedClickable(
            onClick = onClick,
            onLongClick = { showMenu = true },
          ),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(94.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(HubCardBg),
      ) {
        val bmp = thumb
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            Icons.Default.Movie,
            contentDescription = null,
            tint = HubMuted,
            modifier = Modifier.align(Alignment.Center).size(34.dp),
          )
        }

        if (item.durationMs > 0L) {
          val badgeText =
            if (savedPositionMs > 0L) {
              "${PlayerFormatHelper.formatPlayerTimeMs(savedPositionMs.coerceAtMost(item.durationMs))} / ${PlayerFormatHelper.formatPlayerTimeMs(item.durationMs)}"
            } else {
              PlayerFormatHelper.formatPlayerTimeMs(item.durationMs)
            }
          Surface(
            color = Color.Black.copy(alpha = 0.72f),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 7.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
              Text(
                text = badgeText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
              )
            }
          }
        }

        if (progressFraction > 0f) {
          val displayFrac = progressFraction.coerceIn(0.06f, 1f)
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(3.dp)
                .align(Alignment.BottomStart)
                .background(Color.White.copy(alpha = 0.22f)),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxWidth(displayFrac)
                  .height(3.dp)
                  .background(HubGreen),
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = item.title,
        color = HubText.copy(alpha = 0.92f),
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 2.dp),
      )
    }

    DropdownMenu(
      expanded = showMenu,
      onDismissRequest = { showMenu = false },
      shape = AppDropdownShape,
    ) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.player_hub_remove_from_recent)) },
        leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
        onClick = {
          showMenu = false
          onRemoveFromRecent()
        },
      )
      if (savedPositionMs > 0L) {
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
        text = { Text(stringResource(R.string.action_share)) },
        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
        onClick = {
          showMenu = false
          onShare()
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
      DropdownMenuItem(
        text = { Text(stringResource(R.string.player_hub_info)) },
        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
        onClick = {
          showMenu = false
          onShowInfo()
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

@Composable
internal fun FolderListRow(
  folder: MediaFolderSummary,
  isPinned: Boolean = false,
  hasSavedProgress: Boolean = false,
  onClick: () -> Unit,
  onPlayAll: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onTogglePin: () -> Unit = {},
  onRename: () -> Unit = {},
  onShowInfo: () -> Unit = {},
  onResetProgress: () -> Unit = {},
  onHide: () -> Unit = {},
  onDeleteFolder: () -> Unit = {},
) {
  var showMenu by remember { mutableStateOf(false) }
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
      Icon(
        imageVector = Icons.Default.Folder,
        contentDescription = null,
        tint = if (isPinned) HubGreen.copy(alpha = 0.85f) else HubFolderGray,
        modifier = Modifier.size(42.dp),
      )
      if (isPinned) {
        Icon(
          imageVector = Icons.Default.PushPin,
          contentDescription = null,
          tint = HubBg,
          modifier = Modifier.size(16.dp).padding(top = 3.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(14.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = folder.displayName,
        color = HubText,
        fontSize = 17.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      Text(
        text = "${folder.items.size}",
        color = HubMuted,
        fontSize = 15.sp,
      )
      if (folder.hasNewItems) {
        Surface(
          color = HubNewRed,
          shape = RoundedCornerShape(4.dp),
        ) {
          Text(
            text = stringResource(R.string.player_hub_new_badge),
            color = HubOnNewBadge,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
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
          text = { Text(stringResource(R.string.player_hub_play_folder)) },
          leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
          onClick = {
            showMenu = false
            onPlayAll()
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
                if (isPinned) R.string.player_hub_folder_unpin else R.string.player_hub_folder_pin,
              ),
            )
          },
          leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
          onClick = {
            showMenu = false
            onTogglePin()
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
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_info)) },
          leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
          onClick = {
            showMenu = false
            onShowInfo()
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
          text = { Text(stringResource(R.string.player_hub_folder_hide)) },
          leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
          onClick = {
            showMenu = false
            onHide()
          },
        )
        HorizontalDivider()
        DropdownMenuItem(
          text = { Text(stringResource(R.string.player_hub_folder_delete_all), color = HubDanger) },
          leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = HubDanger) },
          onClick = {
            showMenu = false
            onDeleteFolder()
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaItemsListView(
  items: List<DeviceMediaItem>,
  savedPositions: Map<String, Long>,
  watchedUris: Set<String> = emptySet(),
  selectedFilter: HubMediaFilter = HubMediaFilter.ALL,
  onFilterSelected: ((HubMediaFilter) -> Unit)? = null,
  selectedUris: Set<String> = emptySet(),
  onToggleSelect: ((DeviceMediaItem) -> Unit)? = null,
  onToggleWatched: ((DeviceMediaItem) -> Unit)? = null,
  onPlay: (DeviceMediaItem) -> Unit,
  onPlayNext: (DeviceMediaItem) -> Unit,
  onAddToPlaylist: (DeviceMediaItem) -> Unit,
  onRemoveFromPlaylist: ((DeviceMediaItem) -> Unit)? = null,
  onShare: (DeviceMediaItem) -> Unit,
  onOpenExternal: (DeviceMediaItem) -> Unit,
  onRename: (DeviceMediaItem) -> Unit,
  onShowInfo: (DeviceMediaItem) -> Unit,
  onResetProgress: (DeviceMediaItem) -> Unit,
  onDelete: (DeviceMediaItem) -> Unit,
) {
  val isSelectionMode = selectedUris.isNotEmpty()
  Column(modifier = Modifier.fillMaxSize()) {
    if (onFilterSelected != null) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .blockParentHorizontalPager()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        HubMediaFilter.entries.forEach { filter ->
          val labelRes =
            when (filter) {
              HubMediaFilter.ALL -> R.string.player_hub_filter_all
              HubMediaFilter.NEW -> R.string.player_hub_filter_new
              HubMediaFilter.UNWATCHED -> R.string.player_hub_filter_unwatched
              HubMediaFilter.LONGEST -> R.string.player_hub_filter_longest
              HubMediaFilter.SHORTEST -> R.string.player_hub_filter_shortest
            }
          FilterChip(
            selected = selectedFilter == filter,
            onClick = { onFilterSelected(filter) },
            label = { Text(stringResource(labelRes), fontSize = 12.sp) },
            colors =
              FilterChipDefaults.filterChipColors(
                containerColor = HubChipBg,
                labelColor = HubText.copy(alpha = 0.85f),
                selectedContainerColor = HubGreen.copy(alpha = 0.25f),
                selectedLabelColor = HubGreen,
              ),
          )
        }
      }
    }
    if (items.isEmpty()) {
      KawaiiEmptyState(
        message = stringResource(R.string.player_empty_library),
        modifier = Modifier.fillMaxSize(),
      )
      return
    }
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(vertical = 6.dp),
    ) {
      items(items, key = { it.contentUri }) { media ->
        var showMenu by remember { mutableStateOf(false) }
        val savedPos = savedPositions[media.contentUri] ?: 0L
        val progress = DeviceMediaLibraryHelper.computeResumeProgressFraction(savedPos, media.durationMs)
        val isWatched = media.contentUri in watchedUris
        val isSelected = media.contentUri in selectedUris
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(if (isSelected) HubGreen.copy(alpha = 0.14f) else Color.Transparent)
              .combinedClickable(
                onClick = {
                  if (isSelectionMode && onToggleSelect != null) {
                    onToggleSelect(media)
                  } else {
                    onPlay(media)
                  }
                },
                onLongClick = {
                  onToggleSelect?.invoke(media)
                },
              )
              .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isSelectionMode) {
            Checkbox(
              checked = isSelected,
              onCheckedChange = { onToggleSelect?.invoke(media) },
              colors =
                CheckboxDefaults.colors(
                  checkedColor = HubGreen,
                  uncheckedColor = HubMuted,
                  checkmarkColor = HubOnAccent,
                ),
            )
            Spacer(modifier = Modifier.width(4.dp))
          }
        if (media.isAudio) {
          Surface(
            color = HubCardBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(50.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.MusicNote, contentDescription = null, tint = HubGreen, modifier = Modifier.size(26.dp))
            }
          }
        } else {
          val context = LocalContext.current
          var thumb by remember(media.contentUri) { mutableStateOf<Bitmap?>(null) }
          LaunchedEffect(media.contentUri) {
            thumb = DeviceMediaLibraryScanner.loadVideoThumbnail(context, media.contentUri)
          }
          Box(
            modifier =
              Modifier
                .width(116.dp)
                .height(66.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(HubCardBg),
          ) {
            val bmp = thumb
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(Icons.Default.Movie, contentDescription = null, tint = HubMuted, modifier = Modifier.align(Alignment.Center))
            }
            if (media.durationMs > 0L) {
              Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
              ) {
                Text(
                  text = PlayerFormatHelper.formatPlayerTimeMs(media.durationMs),
                  color = Color.White,
                  fontSize = 11.sp,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
            }
            if (progress > 0f) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.BottomStart)
                    .background(Color.White.copy(alpha = 0.2f)),
              ) {
                Box(modifier = Modifier.fillMaxWidth(progress).height(2.5.dp).background(HubGreen))
              }
            }
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = media.title,
            color = HubText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val meta =
            listOfNotNull(
              if (media.isAudio && media.durationMs > 0L) PlayerFormatHelper.formatPlayerTimeMs(media.durationMs) else null,
              if (media.sizeBytes > 0L) formatFileSize(media.sizeBytes) else null,
              media.folderName.takeIf { it.isNotBlank() },
            ).joinToString(" • ")
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (meta.isNotEmpty()) {
              Text(
                text = meta,
                color = HubMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
            if (isWatched) {
              Surface(
                color = HubGreen.copy(alpha = 0.2f),
                shape = RoundedCornerShape(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.player_hub_watched_badge),
                  color = HubGreen,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
            }
          }
        }
        Box {
          IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(18.dp))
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
                onPlayNext(media)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
              onClick = {
                showMenu = false
                onAddToPlaylist(media)
              },
            )
            if (onRemoveFromPlaylist != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_remove)) },
                onClick = {
                  showMenu = false
                  onRemoveFromPlaylist(media)
                },
              )
            }
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_hub_rename)) },
              leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
              onClick = {
                showMenu = false
                onRename(media)
              },
            )
            if (onToggleWatched != null) {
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
                  onToggleWatched(media)
                },
              )
            }
            if (savedPos > 0L) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_reset_progress)) },
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                onClick = {
                  showMenu = false
                  onResetProgress(media)
                },
              )
            }
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_hub_info)) },
              leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
              onClick = {
                showMenu = false
                onShowInfo(media)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_share)) },
              leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
              onClick = {
                showMenu = false
                onShare(media)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
              onClick = {
                showMenu = false
                onOpenExternal(media)
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_delete_file), color = HubDanger) },
              leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = HubDanger) },
              onClick = {
                showMenu = false
                onDelete(media)
              },
            )
          }
        }
      }
    }
  }
  }
}


@Composable
internal fun KawaiiEmptyState(
  message: String,
  modifier: Modifier = Modifier,
) {
  com.example.videodownloader.ui.common.KawaiiEmptyState(
    message = message,
    modifier = modifier,
    artSize = 96.dp,
  )
}

@Composable
internal fun HubBottomNavItem(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val tint = if (selected) HubGreen else HubMuted
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 4.dp),
  ) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    Spacer(modifier = Modifier.height(2.dp))
    Text(label, color = tint, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
  }
}

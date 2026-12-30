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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.formatFileSize
import java.util.UUID

@Composable
internal fun PlaylistsHubTab(
  userPlaylists: List<UserMediaPlaylist>,
  appDownloadedItems: List<DownloadedItem>,
  recentExternals: List<DownloadedItem>,
  allMediaByUri: Map<String, DeviceMediaItem>,
  onCreatePlaylist: () -> Unit,
  onOpenPlaylist: (title: String, playlistId: String?, items: List<DeviceMediaItem>) -> Unit,
  onPlayPlaylist: (List<DeviceMediaItem>) -> Unit,
  onRenamePlaylist: (UserMediaPlaylist) -> Unit,
  onDeletePlaylist: (UserMediaPlaylist) -> Unit,
) {
  val downloadedMedia =
    remember(appDownloadedItems, allMediaByUri) {
      appDownloadedItems
        .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .map { item ->
          allMediaByUri[item.contentUri]
            ?: DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = item.savedLocation,
              folderKey = item.savedLocation.lowercase(),
              isAudio = item.mimeType.startsWith("audio/", ignoreCase = true),
            )
        }
    }
  val recentExternalMedia =
    remember(recentExternals, allMediaByUri) {
      recentExternals
        .filter { PlayerFormatHelper.supportsInAppPlayback(it.mimeType) }
        .map { item ->
          allMediaByUri[item.contentUri]
            ?: DeviceMediaItem(
              id = item.id,
              title = item.fileName,
              contentUri = item.contentUri,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              durationMs = 0L,
              dateAddedMs = item.dateAddedMs,
              folderName = "",
              folderKey = "",
              isAudio = item.mimeType.startsWith("audio/", ignoreCase = true),
            )
        }
    }

  val downloadedTitle = stringResource(R.string.player_hub_downloaded)
  val recentExtTitle = stringResource(R.string.player_recent_external_title)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "create_pl") {
      Surface(
        color = HubChipBg,
        shape = RoundedCornerShape(18.dp),
        onClick = onCreatePlaylist,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(color = HubGreen.copy(alpha = 0.2f), shape = CircleShape, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Add, contentDescription = null, tint = HubGreen)
            }
          }
          Text(stringResource(R.string.player_hub_new_playlist), color = HubText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
      }
    }

    item(key = "smart_downloaded") {
      PlaylistCardRow(
        title = downloadedTitle,
        count = downloadedMedia.size,
        onClick = { onOpenPlaylist(downloadedTitle, null, downloadedMedia) },
        onPlay = { onPlayPlaylist(downloadedMedia) },
      )
    }

    if (recentExternalMedia.isNotEmpty()) {
      item(key = "smart_recent_ext") {
        PlaylistCardRow(
          title = recentExtTitle,
          count = recentExternalMedia.size,
          onClick = { onOpenPlaylist(recentExtTitle, null, recentExternalMedia) },
          onPlay = { onPlayPlaylist(recentExternalMedia) },
        )
      }
    }

    items(userPlaylists, key = { it.id }) { pl ->
      val resolvedItems = pl.itemUris.mapNotNull { allMediaByUri[it] }
      PlaylistCardRow(
        title = pl.name,
        count = resolvedItems.size,
        onClick = { onOpenPlaylist(pl.name, pl.id, resolvedItems) },
        onPlay = { onPlayPlaylist(resolvedItems) },
        onRename = { onRenamePlaylist(pl) },
        onDelete = { onDeletePlaylist(pl) },
      )
    }
  }
}

@Composable
internal fun PlaylistCardRow(
  title: String,
  count: Int,
  onClick: () -> Unit,
  onPlay: () -> Unit,
  onRename: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
) {
  var showMenu by remember { mutableStateOf(false) }
  Surface(
    color = HubCardBg,
    shape = RoundedCornerShape(18.dp),
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = HubGreen, modifier = Modifier.size(30.dp))
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, color = HubText, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$count", color = HubMuted, fontSize = 12.sp)
      }
      if (count > 0) {
        IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, tint = HubText)
        }
      }
      if (onRename != null || onDelete != null) {
        Box {
          IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = HubMuted, modifier = Modifier.size(18.dp))
          }
          DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = AppDropdownShape,
          ) {
            if (onRename != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.player_hub_rename)) },
                onClick = {
                  showMenu = false
                  onRename()
                },
              )
            }
            if (onDelete != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                  showMenu = false
                  onDelete()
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
internal fun PlaylistNameInputDialog(
  title: String,
  initialName: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(initialName) { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        placeholder = { Text(stringResource(R.string.player_hub_playlist_name_hint)) },
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(
        enabled = text.trim().isNotEmpty(),
        onClick = { onConfirm(text.trim()) },
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
internal fun AddToPlaylistDialog(
  playlists: List<UserMediaPlaylist>,
  onSelectPlaylist: (UserMediaPlaylist) -> Unit,
  onCreateNewAndAdd: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var newName by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.player_hub_add_to_playlist)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        playlists.forEach { pl ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            onClick = { onSelectPlaylist(pl) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(pl.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text("${pl.itemUris.size}", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          singleLine = true,
          placeholder = { Text(stringResource(R.string.player_hub_new_playlist)) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = newName.trim().isNotEmpty(),
        onClick = { onCreateNewAndAdd(newName.trim()) },
      ) {
        Text(stringResource(R.string.player_hub_create_and_add))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

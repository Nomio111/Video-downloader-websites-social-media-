package com.example.videodownloader.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.videodownloader.R
import com.example.videodownloader.data.formatFileSize
import java.text.DateFormat
import java.util.Date

/** Pure Kotlin helper for applying virtual folder aliases, pinning, and hiding in the Player Hub. */
object FolderCustomizationHelper {
  fun applyCustomizations(
    folders: List<MediaFolderSummary>,
    aliases: Map<String, String>,
    hiddenKeys: Set<String>,
    pinnedKeys: Set<String>,
  ): List<MediaFolderSummary> {
    val visible =
      folders
        .filterNot { it.folderKey in hiddenKeys }
        .map { folder ->
          val alias = aliases[folder.folderKey]?.trim()?.takeIf { it.isNotEmpty() }
          if (alias != null) folder.copy(displayName = alias) else folder
        }
    val (pinned, regular) = visible.partition { it.folderKey in pinnedKeys }
    return pinned + regular
  }
}

@Composable
internal fun FolderRenameDialog(
  originalName: String,
  currentDisplayName: String,
  hasCustomAlias: Boolean,
  onConfirm: (newAlias: String) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  var nameInput by remember(currentDisplayName) { mutableStateOf(currentDisplayName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_folder_rename_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it.take(60) },
          singleLine = true,
          placeholder = { Text(originalName, color = HubMuted) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = HubGreen,
              unfocusedBorderColor = HubChipBg,
              cursorColor = HubGreen,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = stringResource(R.string.player_hub_folder_rename_hint, originalName),
          color = HubMuted,
          fontSize = 12.sp,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(nameInput.trim()) },
        enabled = nameInput.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = Color.Black),
      ) {
        Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      Row {
        if (hasCustomAlias) {
          TextButton(onClick = onReset) {
            Text(stringResource(R.string.player_hub_folder_reset_name), color = HubGreen)
          }
        }
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.action_cancel), color = HubMuted)
        }
      }
    },
  )
}

@Composable
internal fun FolderInfoDialog(
  folder: MediaFolderSummary,
  originalName: String,
  onDismiss: () -> Unit,
) {
  val totalSizeBytes = remember(folder) { folder.items.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
  val totalDurationMs = remember(folder) { folder.items.sumOf { it.durationMs.coerceAtLeast(0L) } }
  val dateText =
    remember(folder.latestAddedMs) {
      if (folder.latestAddedMs > 0L) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(folder.latestAddedMs))
      } else {
        "—"
      }
    }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_folder_info_title)) },
    text = {
      SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(folder.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
          if (originalName != folder.displayName) {
            Text(
              stringResource(R.string.player_hub_folder_original_name, originalName),
              color = HubMuted,
              fontSize = 12.sp,
            )
          }
          Text(stringResource(R.string.player_hub_folder_files_count, folder.items.size), fontSize = 13.sp)
          Text(stringResource(R.string.player_hub_info_size) + ": ${formatFileSize(totalSizeBytes)}", fontSize = 13.sp)
          if (totalDurationMs > 0L) {
            Text(
              stringResource(R.string.player_hub_info_duration) + ": ${PlayerFormatHelper.formatPlayerTimeMs(totalDurationMs)}",
              fontSize = 13.sp,
            )
          }
          Text(stringResource(R.string.player_hub_info_date) + ": $dateText", fontSize = 13.sp)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close), color = HubGreen)
      }
    },
  )
}

@Composable
internal fun HiddenFoldersDialog(
  hiddenFolders: List<Pair<String, String>>,
  onUnhide: (folderKey: String) -> Unit,
  onUnhideAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_hidden_folders_title)) },
    text = {
      if (hiddenFolders.isEmpty()) {
        Text(stringResource(R.string.player_hub_hidden_folders_empty), color = HubMuted)
      } else {
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
          items(hiddenFolders, key = { it.first }) { (key, name) ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = name,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { onUnhide(key) }) {
                Text(stringResource(R.string.player_hub_folder_unhide), color = HubGreen)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (hiddenFolders.isNotEmpty()) {
        TextButton(onClick = onUnhideAll) {
          Text(stringResource(R.string.player_hub_folder_unhide_all), color = HubGreen)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close), color = HubMuted)
      }
    },
  )
}

@Composable
internal fun FolderDeleteConfirmDialog(
  folder: MediaFolderSummary,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val totalBytes = remember(folder) { folder.items.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_folder_delete_title, folder.displayName)) },
    text = {
      Text(
        stringResource(
          R.string.player_hub_folder_delete_body,
          folder.items.size,
          formatFileSize(totalBytes),
        ),
      )
    },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(stringResource(R.string.action_delete_file), color = HubNewRed, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = HubMuted)
      }
    },
  )
}

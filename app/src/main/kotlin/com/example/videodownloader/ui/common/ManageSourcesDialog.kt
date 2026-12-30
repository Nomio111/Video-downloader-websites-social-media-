package com.example.videodownloader.ui.common

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.SourceVisibilityHelper

data class EditableBuiltInSource(
  val enumName: String,
  val defaultLabel: String,
)

/**
 * Reusable TopAppBar menu button offering full editing of built-in search sources
 * and one-tap restoration of any hidden original sources.
 */
@Composable
fun SourcesMenuActionButton(
  allSources: List<EditableBuiltInSource>,
  hiddenNames: Set<String>,
  labelOverrides: Map<String, String>,
  prefix: String,
  onOpenManageDialog: () -> Unit,
  onRestoreOne: (String) -> Unit,
  onRestoreAll: () -> Unit,
) {
  val context = LocalContext.current
  var expanded by remember { mutableStateOf(false) }
  val hiddenItems = allSources.filter { it.enumName in hiddenNames }

  Box {
    IconButton(
      onClick = { expanded = true },
      modifier = Modifier.size(40.dp),
    ) {
      Icon(
        Icons.Default.MoreVert,
        contentDescription = stringResource(R.string.sources_manage_title),
        modifier = Modifier.size(22.dp),
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      shape = AppDropdownShape,
    ) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.sources_manage_menu)) },
        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
        onClick = {
          expanded = false
          onOpenManageDialog()
        },
      )
      if (hiddenItems.isNotEmpty()) {
        HorizontalDivider()
        hiddenItems.forEach { src ->
          val display = SourceVisibilityHelper.resolveLabel(prefix, src.enumName, src.defaultLabel, labelOverrides)
          DropdownMenuItem(
            text = { Text(stringResource(R.string.sources_restore_one, display)) },
            leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) },
            onClick = {
              expanded = false
              onRestoreOne(src.enumName)
              Toast.makeText(context, context.getString(R.string.sources_restored_toast), Toast.LENGTH_SHORT).show()
            },
          )
        }
        DropdownMenuItem(
          text = { Text(stringResource(R.string.sources_restore_all)) },
          leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) },
          onClick = {
            expanded = false
            onRestoreAll()
            Toast.makeText(context, context.getString(R.string.sources_restored_toast), Toast.LENGTH_SHORT).show()
          },
        )
      }
    }
  }
}

/**
 * Dialog allowing users to rename, hide/remove, or restore built-in original sources.
 */
@Composable
fun ManageBuiltInSourcesDialog(
  allSources: List<EditableBuiltInSource>,
  hiddenNames: Set<String>,
  labelOverrides: Map<String, String>,
  prefix: String,
  onHideSource: (String) -> Unit,
  onRestoreSource: (String) -> Unit,
  onRestoreAll: () -> Unit,
  onRenameSource: (enumName: String, newName: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var renamingTarget by remember { mutableStateOf<EditableBuiltInSource?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }

  val visibleSources = allSources.filterNot { it.enumName in hiddenNames }
  val hiddenSources = allSources.filter { it.enumName in hiddenNames }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.sources_manage_title),
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box {
          IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = null)
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = AppDropdownShape,
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.sources_restore_all)) },
              leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onRestoreAll()
                Toast.makeText(context, context.getString(R.string.sources_restored_toast), Toast.LENGTH_SHORT).show()
              },
            )
          }
        }
      }
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 380.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.sources_built_in_header),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        visibleSources.forEach { src ->
          val display = SourceVisibilityHelper.resolveLabel(prefix, src.enumName, src.defaultLabel, labelOverrides)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = display,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (display != src.defaultLabel) {
                Text(
                  text = src.defaultLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            IconButton(
              onClick = { renamingTarget = src },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                Icons.Default.Edit,
                contentDescription = stringResource(R.string.action_edit),
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = {
                onHideSource(src.enumName)
                Toast.makeText(
                  context,
                  context.getString(R.string.sources_hidden_toast, display),
                  Toast.LENGTH_SHORT,
                ).show()
              },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.action_remove),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        if (hiddenSources.isNotEmpty()) {
          HorizontalDivider()
          Text(
            text = stringResource(R.string.sources_hidden_header),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          hiddenSources.forEach { src ->
            val display = SourceVisibilityHelper.resolveLabel(prefix, src.enumName, src.defaultLabel, labelOverrides)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = display,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              TextButton(onClick = { onRestoreSource(src.enumName) }) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.action_reset))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )

  renamingTarget?.let { target ->
    val currentDisplay =
      SourceVisibilityHelper.resolveLabel(prefix, target.enumName, target.defaultLabel, labelOverrides)
    var nameInput by remember(target.enumName) { mutableStateOf(currentDisplay) }
    AlertDialog(
      onDismissRequest = { renamingTarget = null },
      title = { Text(stringResource(R.string.sources_edit_name_title)) },
      text = {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text(stringResource(R.string.sources_edit_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val clean = nameInput.trim()
            onRenameSource(target.enumName, clean.takeIf { it.isNotEmpty() && it != target.defaultLabel })
            renamingTarget = null
          },
        ) {
          Text(stringResource(R.string.action_save))
        }
      },
      dismissButton = {
        Row {
          if (currentDisplay != target.defaultLabel) {
            TextButton(
              onClick = {
                onRenameSource(target.enumName, null)
                renamingTarget = null
              },
            ) {
              Text(stringResource(R.string.sources_reset_name))
            }
          }
          TextButton(onClick = { renamingTarget = null }) {
            Text(stringResource(R.string.action_cancel))
          }
        }
      },
    )
  }
}

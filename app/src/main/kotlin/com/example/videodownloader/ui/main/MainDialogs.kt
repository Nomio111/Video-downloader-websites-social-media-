package com.example.videodownloader.ui.main

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.videodownloader.EngineInitState
import com.example.videodownloader.R
import com.example.videodownloader.VideoDownloaderApp
import com.example.videodownloader.data.AppLanguage
import com.example.videodownloader.data.AppReleaseInfo
import com.example.videodownloader.data.AppThemeMode
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserSearchEngine
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.CONCURRENT_FRAGMENT_OPTIONS
import com.example.videodownloader.data.DownloadFolderHelper
import com.example.videodownloader.data.DownloadPathHelper
import com.example.videodownloader.data.DownloadScheduleConfig
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.EngineUpdateChannel
import com.example.videodownloader.data.HistoryDateFilter
import com.example.videodownloader.data.HistorySizeFilter
import com.example.videodownloader.data.HistorySortOrder
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.StorageCleanupHelper
import com.example.videodownloader.data.MediaPostProcessRequest
import com.example.videodownloader.data.OpdsCatalogCodec
import com.example.videodownloader.data.PlaylistEntry
import com.example.videodownloader.data.PlaylistInfo
import com.example.videodownloader.data.ProxyCheckResult
import com.example.videodownloader.data.QueuedDownloadTask
import com.example.videodownloader.data.SpeedLimitParser
import com.example.videodownloader.data.TimeRangeParseResult
import com.example.videodownloader.data.TimeRangeParser
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoPreviewInfo
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.data.formatEta
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.RemoteImageCache
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.localizedLabel
import com.example.videodownloader.ui.player.ExternalMediaHelper
import com.example.videodownloader.ui.player.ExternalMediaResolver
import com.example.videodownloader.ui.player.InAppMediaPlayerDialog
import com.example.videodownloader.ui.player.IncomingExternalMedia
import com.example.videodownloader.ui.player.PlaybackPreferencesStore
import com.example.videodownloader.ui.player.PlayerFormatHelper
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import java.io.File
import kotlinx.coroutines.launch

@Composable
internal fun DuplicateDownloadDialogHost(
  viewModel: MainScreenViewModel,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val prompt = state.pendingDuplicatePrompt ?: return
  when (prompt) {
    is PendingDuplicatePrompt.Single -> {
      AlertDialog(
        onDismissRequest = viewModel::dismissDuplicatePrompt,
        title = {
          Text(
            stringResource(
              if (prompt.inQueue) {
                R.string.dialog_duplicate_in_queue_title
              } else {
                R.string.dialog_duplicate_single_title
              },
            ),
          )
        },
        text = {
          Text(
            stringResource(
              if (prompt.inQueue) {
                R.string.dialog_duplicate_in_queue_body
              } else {
                R.string.dialog_duplicate_single_body
              },
            ),
          )
        },
        confirmButton = {
          Button(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
            Text(stringResource(R.string.action_download_again))
          }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissDuplicatePrompt) {
            Text(stringResource(R.string.action_skip))
          }
        },
      )
    }
    is PendingDuplicatePrompt.Batch -> {
      val downloadedDupes = (prompt.duplicateOptions.size - prompt.inQueueCount).coerceAtLeast(0)
      val totalCount = prompt.newOptions.size + prompt.duplicateOptions.size
      AlertDialog(
        onDismissRequest = viewModel::dismissDuplicatePrompt,
        title = { Text(stringResource(R.string.dialog_duplicate_batch_title)) },
        text = {
          Text(
            stringResource(
              R.string.dialog_duplicate_batch_body,
              prompt.newOptions.size,
              downloadedDupes,
              prompt.inQueueCount,
            ),
          )
        },
        confirmButton = {
          if (prompt.newOptions.isNotEmpty()) {
            Button(onClick = viewModel::confirmDuplicatePromptSkip) {
              Text(stringResource(R.string.action_skip_duplicates, prompt.newOptions.size))
            }
          } else {
            Button(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
              Text(stringResource(R.string.action_download_all_count, totalCount))
            }
          }
        },
        dismissButton = {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (prompt.newOptions.isNotEmpty()) {
              TextButton(onClick = viewModel::confirmDuplicatePromptDownloadAgain) {
                Text(stringResource(R.string.action_download_all_count, totalCount))
              }
            }
            TextButton(onClick = viewModel::dismissDuplicatePrompt) {
              Text(stringResource(R.string.action_cancel))
            }
          }
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistPickerSheet(
  playlist: PlaylistInfo,
  selectedUrls: Set<String>,
  qualityLabel: String,
  onToggleEntry: (String) -> Unit,
  onSelectAll: () -> Unit,
  onDeselectAll: () -> Unit,
  onDownloadSelected: () -> Unit,
  onDismiss: () -> Unit,
) {
  val selectedCount = playlist.entries.count { it.url in selectedUrls }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = playlist.title.ifBlank { "Playlist" },
        style = MaterialTheme.typography.titleLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = stringResource(R.string.playlist_summary, playlist.entries.size, selectedCount, qualityLabel),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) }
        TextButton(onClick = onDeselectAll) { Text(stringResource(R.string.action_deselect_all)) }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(playlist.entries.size, key = { idx -> playlist.entries[idx].url }) { idx ->
          val entry = playlist.entries[idx]
          val checked = entry.url in selectedUrls
          PlaylistEntryRow(
            index = idx + 1,
            entry = entry,
            checked = checked,
            onToggle = { onToggleEntry(entry.url) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_cancel))
        }
        Button(
          onClick = onDownloadSelected,
          enabled = selectedCount > 0,
          modifier = Modifier.weight(1f),
        ) {
          Text(stringResource(R.string.action_download_count, selectedCount))
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
internal fun PlaylistEntryRow(
  index: Int,
  entry: PlaylistEntry,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(checked = checked, onCheckedChange = { onToggle() })
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "$index. ${entry.title}",
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      val meta =
        listOfNotNull(
          entry.durationSeconds?.let(::formatPlaylistDuration),
          entry.uploader,
        ).joinToString(" вЂў ")
      if (meta.isNotEmpty()) {
        Text(
          text = meta,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

internal fun formatPlaylistDuration(totalSeconds: Int): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  val seconds = totalSeconds % 60
  return if (hours > 0) {
    String.format("%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format("%02d:%02d", minutes, seconds)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RenameMoveFileDialog(
  item: DownloadedItem,
  onConfirm: (newBaseName: String?, newSubfolder: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialBase = remember(item.id) { item.fileName.substringBeforeLast('.') }
  val initialSub =
    remember(item.id) { DownloadPathHelper.extractSubfolderFromLocation(item.savedLocation) }
  var baseNameInput by remember(item.id) { mutableStateOf(initialBase) }
  var subfolderInput by remember(item.id) { mutableStateOf(initialSub) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_rename_move_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = baseNameInput,
          onValueChange = { baseNameInput = it },
          label = { Text(stringResource(R.string.label_custom_filename)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = subfolderInput,
          onValueChange = { subfolderInput = it },
          label = { Text(stringResource(R.string.label_custom_subfolder)) },
          placeholder = { Text(stringResource(R.string.hint_custom_subfolder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        val presets =
          listOf(
            stringResource(R.string.preset_folder_movies),
            stringResource(R.string.preset_folder_music),
            stringResource(R.string.preset_folder_courses),
          )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          presets.forEach { preset ->
            FilterChip(
              selected = subfolderInput.equals(preset, ignoreCase = true),
              onClick = {
                subfolderInput = if (subfolderInput.equals(preset, ignoreCase = true)) "" else preset
              },
              label = { Text(preset) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(baseNameInput, subfolderInput) }) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BatchDownloadDialog(
  stripTracking: Boolean,
  initialText: String = "",
  onEnqueueBatch: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var textInput by remember(initialText) { mutableStateOf(initialText) }
  val detectedCount =
    remember(textInput, stripTracking) {
      UrlParser.extractBatchUrls(textInput, stripTracking = stripTracking).size
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_batch_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = textInput,
          onValueChange = { textInput = it },
          placeholder = { Text(stringResource(R.string.hint_batch_urls)) },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.batch_found_count, detectedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = {
              val clip = readClipboardText(context)?.trim().orEmpty()
              if (clip.isNotEmpty()) {
                textInput = if (textInput.isBlank()) clip else "$textInput\n$clip"
              }
            },
          ) {
            Text(stringResource(R.string.action_paste))
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onEnqueueBatch(textInput) },
        enabled = detectedCount > 0,
      ) {
        Text(stringResource(R.string.action_enqueue_all, detectedCount))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostProcessVideoDialog(
  item: DownloadedItem,
  onRun: (MediaPostProcessRequest) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedMode by remember(item.id) { mutableStateOf("mp3") }
  var startInput by remember(item.id) { mutableStateOf("") }
  var endInput by remember(item.id) { mutableStateOf("") }
  var rangeError by remember(item.id) { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_post_process_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = item.fileName,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val options =
          listOf(
            "mp3" to stringResource(R.string.pp_extract_mp3),
            "m4a" to stringResource(R.string.pp_extract_m4a),
            "720p" to stringResource(R.string.pp_compress_720),
            "480p" to stringResource(R.string.pp_compress_480),
            "trim" to stringResource(R.string.pp_trim_video),
            "gif" to stringResource(R.string.pp_make_gif),
          )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          options.forEach { (key, label) ->
            FilterChip(
              selected = selectedMode == key,
              onClick = {
                selectedMode = key
                rangeError = null
              },
              label = { Text(label) },
            )
          }
        }
        if (selectedMode == "trim" || selectedMode == "gif") {
          Text(
            text = stringResource(R.string.pp_optional_range),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = startInput,
              onValueChange = {
                startInput = it
                rangeError = null
              },
              label = { Text(stringResource(R.string.time_from_label)) },
              placeholder = { Text("00:10") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = endInput,
              onValueChange = {
                endInput = it
                rangeError = null
              },
              label = { Text(stringResource(R.string.time_to_label)) },
              placeholder = { Text("00:30") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          rangeError?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val request =
            when (selectedMode) {
              "mp3" -> MediaPostProcessRequest.ExtractAudio(AudioFormat.MP3)
              "m4a" -> MediaPostProcessRequest.ExtractAudio(AudioFormat.M4A)
              "720p" -> MediaPostProcessRequest.CompressVideo(720)
              "480p" -> MediaPostProcessRequest.CompressVideo(480)
              "trim" -> {
                when (val parsed = TimeRangeParser.parse(startInput, endInput)) {
                  TimeRangeParseResult.Empty -> {
                    rangeError = "Enter From / To timecode"
                    return@Button
                  }
                  is TimeRangeParseResult.Error -> {
                    rangeError = parsed.message
                    return@Button
                  }
                  is TimeRangeParseResult.Valid -> MediaPostProcessRequest.TrimVideo(parsed.range)
                }
              }
              "gif" -> {
                when (val parsed = TimeRangeParser.parse(startInput, endInput)) {
                  TimeRangeParseResult.Empty -> MediaPostProcessRequest.ConvertToGif(null, 480)
                  is TimeRangeParseResult.Error -> {
                    rangeError = parsed.message
                    return@Button
                  }
                  is TimeRangeParseResult.Valid -> MediaPostProcessRequest.ConvertToGif(parsed.range, 480)
                }
              }
              else -> return@Button
            }
          onRun(request)
        },
      ) {
        Text(stringResource(R.string.action_apply))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
internal fun AppUpdateDialog(
  release: AppReleaseInfo,
  currentVersion: String,
  isDownloading: Boolean,
  downloadProgressPercent: Float,
  isReadyToInstall: Boolean,
  downloadError: String?,
  onDownloadAndInstall: () -> Unit,
  onCancelDownload: () -> Unit,
  onDismiss: (skipThisVersion: Boolean) -> Unit,
) {
  val sizeLabel = release.apkSizeBytes.takeIf { it > 0L }?.let { " вЂў ${formatFileSize(it)}" }.orEmpty()

  AlertDialog(
    onDismissRequest = { if (!isDownloading) onDismiss(false) },
    title = { Text(stringResource(R.string.update_dialog_title, release.tagName)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            stringResource(
              R.string.update_dialog_installed,
              currentVersion,
              release.title,
              sizeLabel,
            ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = release.releaseNotes.ifBlank { stringResource(R.string.update_dialog_notes_empty) },
            style = MaterialTheme.typography.bodySmall,
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
          )
        }

        if (isDownloading) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
              progress = { (downloadProgressPercent / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text =
                stringResource(
                  R.string.update_dialog_downloading,
                  release.apkFileName,
                  downloadProgressPercent.toInt(),
                ),
              style = MaterialTheme.typography.bodySmall,
            )
          }
        } else if (isReadyToInstall) {
          Text(
            text = stringResource(R.string.update_dialog_ready),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        if (!downloadError.isNullOrBlank()) {
          Text(
            text = downloadError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDownloadAndInstall,
        enabled = !isDownloading,
      ) {
        Text(
          when {
            isDownloading -> stringResource(R.string.update_dialog_downloading_btn)
            isReadyToInstall -> stringResource(R.string.update_dialog_install_apk)
            else -> stringResource(R.string.update_dialog_download_install)
          },
        )
      }
    },
    dismissButton = {
      if (isDownloading) {
        TextButton(onClick = onCancelDownload) {
          Text(stringResource(R.string.action_cancel))
        }
      } else {
        Row {
          TextButton(onClick = { onDismiss(true) }) {
            Text(stringResource(R.string.action_skip))
          }
          TextButton(onClick = { onDismiss(false) }) {
            Text(stringResource(R.string.action_later))
          }
        }
      }
    },
  )
}

@Composable
internal fun BulkMoveFolderDialog(
  count: Int,
  onConfirm: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var subfolderInput by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_bulk_move_title, count)) },
    text = {
      OutlinedTextField(
        value = subfolderInput,
        onValueChange = { subfolderInput = it },
        placeholder = { Text(stringResource(R.string.dialog_bulk_move_hint)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(subfolderInput.trim().ifEmpty { null }) }) {
        Text(stringResource(R.string.action_move))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
internal fun StorageBreakdownRow(
  label: String,
  bytes: Long,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = formatFileSize(bytes),
      style = MaterialTheme.typography.bodySmall,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageCleanupDialog(
  items: List<DownloadedItem>,
  onConfirmDelete: (List<DownloadedItem>) -> Unit,
  onDismiss: () -> Unit,
) {
  val nowMs = remember { System.currentTimeMillis() }
  var olderMode by remember { mutableStateOf(true) }
  var selectedDays by remember { mutableStateOf(30) }
  var manualSelectedIds by remember { mutableStateOf(emptySet<String>()) }
  var awaitingFinalConfirm by remember { mutableStateOf(false) }

  val sortedItems = remember(items) { items.sortedByDescending { it.sizeBytes } }
  val targets =
    remember(olderMode, selectedDays, manualSelectedIds, sortedItems, nowMs) {
      if (olderMode) {
        StorageCleanupHelper.itemsOlderThanDays(sortedItems, selectedDays, nowMs)
      } else {
        sortedItems.filter { it.id in manualSelectedIds }
      }
    }
  val totalBytes = remember(targets) { targets.sumOf { it.sizeBytes.coerceAtLeast(0L) } }

  if (awaitingFinalConfirm && targets.isNotEmpty()) {
    AlertDialog(
      onDismissRequest = { awaitingFinalConfirm = false },
      title = { Text(stringResource(R.string.dialog_cleanup_confirm_title)) },
      text = {
        Text(
          stringResource(
            R.string.dialog_cleanup_confirm_body,
            targets.size,
            formatFileSize(totalBytes),
          ),
        )
      },
      confirmButton = {
        Button(
          onClick = { onConfirmDelete(targets) },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.action_confirm_delete_forever))
        }
      },
      dismissButton = {
        TextButton(onClick = { awaitingFinalConfirm = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
    return
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_cleanup_title)) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = olderMode,
            onClick = { olderMode = true },
            label = { Text(stringResource(R.string.cleanup_mode_older)) },
          )
          FilterChip(
            selected = !olderMode,
            onClick = { olderMode = false },
            label = { Text(stringResource(R.string.cleanup_mode_manual)) },
          )
        }
        if (olderMode) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            StorageCleanupHelper.OLDER_THAN_DAY_OPTIONS.forEach { days ->
              FilterChip(
                selected = selectedDays == days,
                onClick = { selectedDays = days },
                label = { Text(stringResource(R.string.cleanup_days_chip, days)) },
              )
            }
          }
        }
        Text(
          text =
            if (targets.isEmpty() && olderMode) {
              stringResource(R.string.cleanup_no_matches)
            } else {
              stringResource(R.string.cleanup_selected_summary, targets.size, formatFileSize(totalBytes))
            },
          style = MaterialTheme.typography.labelLarge,
          color = if (targets.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val previewList = if (olderMode) targets else sortedItems
        if (previewList.isNotEmpty()) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            previewList.forEach { item ->
              val checked = olderMode || item.id in manualSelectedIds
              val ageDays =
                if (item.dateAddedMs > 0L) {
                  ((nowMs - item.dateAddedMs) / StorageCleanupHelper.MILLIS_PER_DAY).coerceAtLeast(0L).toInt()
                } else {
                  null
                }
              val ageText =
                when (ageDays) {
                  null -> ""
                  0 -> " вЂў ${stringResource(R.string.cleanup_age_today)}"
                  else -> " вЂў ${stringResource(R.string.cleanup_age_days, ageDays)}"
                }
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !olderMode) {
                      manualSelectedIds =
                        if (item.id in manualSelectedIds) {
                          manualSelectedIds - item.id
                        } else {
                          manualSelectedIds + item.id
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange =
                    if (olderMode) {
                      null
                    } else {
                      { isChecked ->
                        manualSelectedIds =
                          if (isChecked) {
                            manualSelectedIds + item.id
                          } else {
                            manualSelectedIds - item.id
                          }
                      }
                    },
                  enabled = !olderMode,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${formatFileSize(item.sizeBytes)}$ageText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { awaitingFinalConfirm = true },
        enabled = targets.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      ) {
        Text(stringResource(R.string.cleanup_delete_selected, targets.size))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

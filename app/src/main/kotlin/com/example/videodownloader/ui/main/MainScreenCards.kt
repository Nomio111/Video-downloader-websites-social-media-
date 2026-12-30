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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.videodownloader.ui.common.AppDropdownShape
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
internal fun ClipboardBanner(
  url: String,
  preview: VideoPreviewInfo? = null,
  isLoadingPreview: Boolean = false,
  onPaste: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val thumbBitmap by
    produceState<ImageBitmap?>(initialValue = null, key1 = preview?.thumbnailUrl) {
      value = null
      value = preview?.thumbnailUrl?.let { RemoteImageCache.load(it, context) }
    }
  val durationLabel = preview?.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) }
  val metaLine =
    listOfNotNull(
      durationLabel,
      preview?.uploader?.takeIf { it.isNotBlank() },
    ).joinToString(" • ")

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(R.string.clipboard_link_found),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.weight(1f),
        )
        if (isLoadingPreview && preview == null) {
          CircularProgressIndicator(
            modifier = Modifier.padding(end = 4.dp).size(14.dp),
            strokeWidth = 1.8.dp,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
          Icon(
            Icons.Default.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
      }
      if (preview != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .width(72.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
          ) {
            if (thumbBitmap != null) {
              Image(
                bitmap = thumbBitmap!!,
                contentDescription = preview.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = preview.title.ifBlank { url },
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            if (metaLine.isNotEmpty()) {
              Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      } else {
        Text(
          text = url,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPaste, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_paste))
        }
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.action_download))
        }
      }
    }
  }
}

@Composable
internal fun VideoPreviewCard(
  preview: VideoPreviewInfo,
  onRefresh: () -> Unit,
) {
  val context = LocalContext.current
  val thumbnailBitmap by
    produceState<ImageBitmap?>(initialValue = null, key1 = preview.thumbnailUrl) {
      value = null
      value = preview.thumbnailUrl?.let { RemoteImageCache.load(it, context) }
    }
  val durationLabel = preview.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) }
  val metaLine =
    listOfNotNull(
      durationLabel,
      preview.uploader?.takeIf { it.isNotBlank() },
    ).joinToString(" • ")

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .width(116.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = thumbnailBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp,
            contentDescription = preview.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(28.dp),
          )
        }
        if (durationLabel != null) {
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.74f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
          ) {
            Text(
              text = durationLabel,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = preview.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Medium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (metaLine.isNotEmpty()) {
          Text(
            text = metaLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onRefresh,
        modifier = Modifier.size(30.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Refresh,
          contentDescription = "Refresh preview",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
internal fun TimeRangeSelectorCard(
  startInput: String,
  endInput: String,
  onStartChanged: (String) -> Unit,
  onEndChanged: (String) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val parseResult = remember(startInput, endInput) { TimeRangeParser.parse(startInput, endInput) }
  val isError = parseResult is TimeRangeParseResult.Error

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.ContentCut,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.time_interval_title),
          style = MaterialTheme.typography.titleSmall,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = startInput,
          onValueChange = onStartChanged,
          label = {
            Text(
              text = stringResource(R.string.time_from_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = "01:20",
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          isError = isError,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = endInput,
          onValueChange = onEndChanged,
          label = {
            Text(
              text = stringResource(R.string.time_to_label),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          placeholder = {
            Text(
              text = "03:45",
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          isError = isError,
          modifier = Modifier.weight(1f),
        )
      }

      val helperText =
        when (parseResult) {
          TimeRangeParseResult.Empty ->
            stringResource(R.string.time_interval_hint)
          is TimeRangeParseResult.Error -> parseResult.message
          is TimeRangeParseResult.Valid ->
            parseResult.range.displayLabel()
        }
      Text(
        text = helperText,
        style = MaterialTheme.typography.bodySmall,
        color =
          when (parseResult) {
            is TimeRangeParseResult.Error -> MaterialTheme.colorScheme.error
            is TimeRangeParseResult.Valid -> MaterialTheme.colorScheme.primary
            TimeRangeParseResult.Empty -> MaterialTheme.colorScheme.onSurfaceVariant
          },
      )
    }
  }
}

@Composable
internal fun ActiveQueueSection(
  queuedTasks: List<QueuedDownloadTask>,
  onMoveToTop: (String) -> Unit,
  onRemove: (String) -> Unit,
  onClearAll: () -> Unit,
) {
  var showAll by remember { mutableStateOf(false) }
  val visibleTasks = if (showAll || queuedTasks.size <= 8) queuedTasks else queuedTasks.take(8)

  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(R.string.queued_header, queuedTasks.size),
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClearAll) {
          Text(stringResource(R.string.action_clear))
        }
      }
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        visibleTasks.forEachIndexed { index, task ->
          var showTaskMenu by remember(task.id) { mutableStateOf(false) }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = task.options.customTitle ?: task.options.url,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val rangeTag = task.options.timeRange?.let { " • ${it.displayLabel()}" }.orEmpty()
              val sponsorTag = if (task.options.removeSponsors) " • SponsorBlock" else ""
              val folderTag = task.options.customSubfolder?.let { " • $it" }.orEmpty()
              Text(
                text = "${task.options.quality.localizedLabel()}$rangeTag$sponsorTag$folderTag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Box {
              IconButton(onClick = { showTaskMenu = true }) {
                Icon(
                  Icons.Default.MoreVert,
                  contentDescription = stringResource(R.string.action_more_options),
                )
              }
              DropdownMenu(
                expanded = showTaskMenu,
                onDismissRequest = { showTaskMenu = false },
                shape = AppDropdownShape,
              ) {
                if (index > 0) {
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_to_top)) },
                    leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) },
                    onClick = {
                      showTaskMenu = false
                      onMoveToTop(task.id)
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.action_remove_from_queue)) },
                  leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                  onClick = {
                    showTaskMenu = false
                    onRemove(task.id)
                  },
                )
              }
            }
          }
        }
        if (queuedTasks.size > 8) {
          TextButton(onClick = { showAll = !showAll }) {
            Text(
              if (showAll) {
                stringResource(R.string.show_less)
              } else {
                stringResource(R.string.show_all_count, queuedTasks.size)
              },
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun CompletedDownloadBanner(
  item: DownloadedItem,
  compact: Boolean,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    modifier =
      Modifier.fillMaxWidth()
        .animateContentSize()
        .then(if (compact) Modifier.clickable(onClick = onOpen) else Modifier),
  ) {
    if (compact) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.completed_prefix, item.fileName),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Hide notification",
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    } else {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.download_complete_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.action_cancel),
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Text(
          text = "${item.fileName} (${formatFileSize(item.sizeBytes)})",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.saved_to_location, item.savedLocation),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_open))
          }
          OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_share))
          }
        }
      }
    }
  }
}

@Composable
private fun DownloadedItemThumbnail(
  item: DownloadedItem,
  isVideo: Boolean,
) {
  val context = LocalContext.current
  val isAudio = item.mimeType.startsWith("audio/", ignoreCase = true)
  val isImage = item.mimeType.startsWith("image/", ignoreCase = true) || item.fileName.endsWith(".gif", ignoreCase = true)
  var videoThumb by remember(item.contentUri, isVideo) { mutableStateOf<android.graphics.Bitmap?>(null) }

  LaunchedEffect(item.contentUri, isVideo) {
    if (isVideo) {
      videoThumb = com.example.videodownloader.ui.player.DeviceMediaLibraryScanner.loadVideoThumbnail(context, item.contentUri)
    }
  }

  val badge =
    remember(item.fileName, item.mimeType) {
      item.fileName.substringAfterLast('.', "").uppercase().take(4).takeIf { it.isNotBlank() && it != item.fileName.uppercase() }
    }

  Box(
    modifier =
      Modifier
        .size(52.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(
          if (isAudio) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = videoThumb
    when {
      bmp != null -> {
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = item.fileName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      isAudio -> {
        Image(
          painter = painterResource(R.drawable.ic_player_shortcut_chibi_foreground),
          contentDescription = item.fileName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      else -> {
        Icon(
          imageVector =
            when {
              isVideo -> Icons.Default.Movie
              isImage -> Icons.Default.Image
              else -> Icons.Default.Description
            },
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
          modifier = Modifier.size(24.dp),
        )
      }
    }
    if (badge != null) {
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .padding(2.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
      ) {
        Text(
          text = badge,
          color = Color.White,
          fontSize = 8.sp,
          lineHeight = 9.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadedItemCard(
  item: DownloadedItem,
  selectionMode: Boolean = false,
  selected: Boolean = false,
  onOpen: () -> Unit,
  onPlayNext: () -> Unit = {},
  onLongPress: () -> Unit = {},
  onShare: () -> Unit,
  onOpenExternal: () -> Unit = onOpen,
  onRenameMove: () -> Unit,
  onPostProcess: () -> Unit,
  onRemoveFromHistory: () -> Unit,
  onDelete: () -> Unit,
) {
  var showItemMenu by remember(item.id) { mutableStateOf(false) }
  val isVideo = item.mimeType.startsWith("video/")

  Card(
    colors =
      if (selected) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
      } else {
        CardDefaults.cardColors()
      },
    modifier =
      Modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = onOpen,
          onLongClick = onLongPress,
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (selectionMode) {
        Checkbox(
          checked = selected,
          onCheckedChange = { onOpen() },
        )
      }
      DownloadedItemThumbnail(
        item = item,
        isVideo = isVideo,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = item.fileName,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${formatFileSize(item.sizeBytes)} • ${item.savedLocation}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!selectionMode) {
      Box {
        IconButton(onClick = { showItemMenu = true }) {
          Icon(
            Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.action_more_options),
          )
        }
        DropdownMenu(
          expanded = showItemMenu,
          onDismissRequest = { showItemMenu = false },
          shape = AppDropdownShape,
        ) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_open)) },
            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onOpen()
            },
          )
          if (PlayerFormatHelper.supportsInAppPlayback(item.mimeType)) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.player_hub_play_next)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
              onClick = {
                showItemMenu = false
                onPlayNext()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external_player)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
              onClick = {
                showItemMenu = false
                onOpenExternal()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_share)) },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onShare()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename_move)) },
            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onRenameMove()
            },
          )
          if (isVideo) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_post_process)) },
              leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null) },
              onClick = {
                showItemMenu = false
                onPostProcess()
              },
            )
          }
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_remove_from_history)) },
            leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
            onClick = {
              showItemMenu = false
              onRemoveFromHistory()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.action_delete_file),
                color = MaterialTheme.colorScheme.error,
              )
            },
            leadingIcon = {
              Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
            },
            onClick = {
              showItemMenu = false
              onDelete()
            },
          )
        }
      }
      }
    }
  }
}


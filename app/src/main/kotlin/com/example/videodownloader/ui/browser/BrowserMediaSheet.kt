package com.example.videodownloader.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import com.example.videodownloader.data.BrowserHistoryItem
import com.example.videodownloader.data.DownloadTimeRange
import com.example.videodownloader.data.TimeRangeParseResult
import com.example.videodownloader.data.TimeRangeParser
import java.io.ByteArrayInputStream
import java.net.URI
import java.text.DateFormat
import java.util.Date
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.videodownloader.R
import com.example.videodownloader.data.AndroidVideoMetadataExtractor
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.BrowserCaptureFilter
import com.example.videodownloader.data.BrowserUserAgentProfile
import com.example.videodownloader.data.resolveBrowserUserAgent
import com.example.videodownloader.data.DetectedMedia
import com.example.videodownloader.data.DetectedMediaType
import com.example.videodownloader.data.DownloadFormatGuard
import com.example.videodownloader.data.DownloadFormatOverride
import com.example.videodownloader.data.DownloadHttpHeaders
import com.example.videodownloader.data.DownloadOrigin
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.NetscapeCookieFormatter
import com.example.videodownloader.data.QualityAdvisor
import com.example.videodownloader.data.QuickSiteShortcut
import com.example.videodownloader.data.SuspectedAdMedia
import com.example.videodownloader.data.UrlParser
import com.example.videodownloader.data.VideoQuality
import com.example.videodownloader.ui.player.StreamPlaybackHelper
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.common.ExpandableOptionsFlowRow
import com.example.videodownloader.ui.common.AppDropdownShape
import com.example.videodownloader.ui.common.StyledDropdownMenuItem
import com.example.videodownloader.ui.common.CompactSelectorPill
import com.example.videodownloader.ui.common.ExpandableToggleChip
import com.example.videodownloader.ui.common.ScrollableChipRow
import com.example.videodownloader.ui.common.localizedDescription
import com.example.videodownloader.ui.common.localizedLabel
import kotlinx.coroutines.delay

/**
 * Expandable chip control letting users choose which media categories the browser should capture.
 */
@Composable
internal fun BrowserCaptureFilterSelector(
  selectedFilter: BrowserCaptureFilter,
  onFilterSelected: (BrowserCaptureFilter) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box {
      ExpandableToggleChip(
        label = stringResource(R.string.browser_capture_chip, selectedFilter.localizedLabel()),
        selected = true,
        expanded = expanded,
        onClick = { expanded = true },
        contentDescription =
          if (expanded) "Hide capture filter options" else "Show capture filter options",
      )
      DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false },
        shape = AppDropdownShape,
      ) {
        BrowserCaptureFilter.entries.forEach { filter ->
          StyledDropdownMenuItem(
            label = filter.localizedLabel(),
            selected = selectedFilter == filter,
            minContentWidth = 156.dp,
            onClick = {
              expanded = false
              onFilterSelected(filter)
            },
          )
        }
      }
    }
    Text(
      text = selectedFilter.localizedDescription(),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DetectedVideosSheet(
  currentUrl: String?,
  pageTitle: String?,
  isProbingMedia: Boolean,
  detectedMedia: List<DetectedMedia>,
  suspectedAds: List<SuspectedAdMedia>,
  detectedEmbeds: List<DetectedEmbedFrame>,
  captureFilter: BrowserCaptureFilter,
  onCaptureFilterSelected: (BrowserCaptureFilter) -> Unit,
  selectedQuality: VideoQuality,
  selectedAudioFormat: AudioFormat,
  onQualitySelected: (VideoQuality) -> Unit,
  onAudioFormatSelected: (AudioFormat) -> Unit,
  onRescan: () -> Unit,
  onClearDetected: () -> Unit,
  onOpenEmbedFrame: (String) -> Unit,
  onPlayDetected: (DetectedMedia) -> Unit = {},
  onDownloadDetected: (DetectedMedia, DownloadTimeRange?) -> Unit,
  onDownloadDetectedWithOverride: (DetectedMedia, DownloadTimeRange?, DownloadFormatOverride) -> Unit = { media, range, _ -> onDownloadDetected(media, range) },
  onDownloadAllAudio: (List<DetectedMedia>) -> Unit,
  onDownloadAllGifs: (List<DetectedMedia>) -> Unit,
  onDownloadPageWithYtDlp: (String, DownloadTimeRange?) -> Unit,
  onCopyUrl: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var adsExpanded by remember(detectedMedia.isEmpty()) {
    mutableStateOf(detectedMedia.isEmpty())
  }
  var cutEnabled by remember { mutableStateOf(false) }
  var cutStart by remember { mutableStateOf("") }
  var cutEnd by remember { mutableStateOf("") }
  var cutError by remember { mutableStateOf<String?>(null) }
  var videoMenuExpanded by remember { mutableStateOf(false) }
  var audioMenuExpanded by remember { mutableStateOf(false) }
  var lastNonAudioGifQuality by remember {
    mutableStateOf(selectedQuality.takeUnless { it.isAudioOnly || it.isGif } ?: VideoQuality.P720)
  }
  if (!selectedQuality.isAudioOnly && !selectedQuality.isGif) {
    lastNonAudioGifQuality = selectedQuality
  }

  val cutEmptyErrorMsg = stringResource(R.string.browser_cut_empty_error)
  fun resolveTimeRange(): Pair<Boolean, DownloadTimeRange?> {
    if (!cutEnabled) return true to null
    return when (val parsed = TimeRangeParser.parse(cutStart, cutEnd)) {
      TimeRangeParseResult.Empty -> {
        cutError = cutEmptyErrorMsg
        false to null
      }
      is TimeRangeParseResult.Error -> {
        cutError = parsed.message
        false to null
      }
      is TimeRangeParseResult.Valid -> {
        cutError = null
        true to parsed.range
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val hasDocs = detectedMedia.any { it.type == DetectedMediaType.DOCUMENT }
        val hasAudio = detectedMedia.any { it.type == DetectedMediaType.AUDIO }
        val hasGifs = detectedMedia.any { it.type == DetectedMediaType.GIF }
        val hasVideos =
          detectedMedia.any {
            it.type != DetectedMediaType.DOCUMENT &&
              it.type != DetectedMediaType.AUDIO &&
              it.type != DetectedMediaType.GIF
          }
        val sheetTitle =
          when {
            detectedMedia.isNotEmpty() && hasDocs && !hasVideos && !hasAudio && !hasGifs ->
              stringResource(R.string.browser_sheet_books, detectedMedia.size)
            detectedMedia.isNotEmpty() && hasAudio && !hasVideos && !hasDocs && !hasGifs ->
              stringResource(R.string.browser_sheet_audio, detectedMedia.size)
            detectedMedia.isNotEmpty() && hasGifs && !hasVideos && !hasDocs && !hasAudio ->
              stringResource(R.string.browser_sheet_gifs, detectedMedia.size)
            detectedMedia.isNotEmpty() && (hasDocs || hasAudio || hasGifs) ->
              stringResource(R.string.browser_sheet_media, detectedMedia.size)
            else -> stringResource(R.string.browser_sheet_videos, detectedMedia.size)
          }
        Text(
          text = sheetTitle,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        if (isProbingMedia) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(6.dp))
        }
        TextButton(onClick = onRescan) { Text(stringResource(R.string.action_rescan)) }
        if (detectedMedia.isNotEmpty() || suspectedAds.isNotEmpty()) {
          TextButton(onClick = onClearDetected) { Text(stringResource(R.string.action_clear)) }
        }
      }

      BrowserCaptureFilterSelector(
        selectedFilter = captureFilter,
        onFilterSelected = onCaptureFilterSelected,
      )

      val isVideoSelected = !selectedQuality.isAudioOnly && !selectedQuality.isGif
      val isAudioSelected = selectedQuality.isAudioOnly
      val isGifSelected = selectedQuality.isGif
      val displayedVideoQuality =
        if (isVideoSelected) selectedQuality else lastNonAudioGifQuality
      val videoShortLabel =
        if (displayedVideoQuality == VideoQuality.BEST) {
          stringResource(R.string.quality_best_short)
        } else {
          displayedVideoQuality.label
        }

      ScrollableChipRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        // 1. Video quality dropdown (matching main screen)
        Box {
          CompactSelectorPill(
            leadingIcon = Icons.Default.Videocam,
            label = videoShortLabel,
            showChevron = true,
            expanded = videoMenuExpanded,
            selected = isVideoSelected,
            horizontalPadding = 8.dp,
            onClick = {
              audioMenuExpanded = false
              videoMenuExpanded = true
            },
          )
          DropdownMenu(
            expanded = videoMenuExpanded,
            onDismissRequest = { videoMenuExpanded = false },
            shape = AppDropdownShape,
          ) {
            VideoQuality.entries
              .filterNot { it.isAudioOnly || it.isGif }
              .forEach { quality ->
                StyledDropdownMenuItem(
                  label = quality.localizedLabel(),
                  selected = isVideoSelected && quality == displayedVideoQuality,
                  minContentWidth = 156.dp,
                  onClick = {
                    videoMenuExpanded = false
                    onQualitySelected(quality)
                  },
                )
              }
          }
        }
        // 2. Audio format dropdown (matching main screen)
        Box {
          CompactSelectorPill(
            leadingIcon = Icons.Default.AudioFile,
            label = selectedAudioFormat.label,
            showChevron = true,
            expanded = audioMenuExpanded,
            selected = isAudioSelected,
            horizontalPadding = 8.dp,
            onClick = {
              videoMenuExpanded = false
              audioMenuExpanded = true
            },
          )
          DropdownMenu(
            expanded = audioMenuExpanded,
            onDismissRequest = { audioMenuExpanded = false },
            shape = AppDropdownShape,
          ) {
            AudioFormat.entries.forEach { format ->
              StyledDropdownMenuItem(
                label = format.label,
                selected = isAudioSelected && selectedAudioFormat == format,
                minContentWidth = 148.dp,
                onClick = {
                  audioMenuExpanded = false
                  onQualitySelected(VideoQuality.AUDIO)
                  onAudioFormatSelected(format)
                },
              )
            }
          }
        }
        // 3. GIF pill
        CompactSelectorPill(
          leadingIcon = Icons.Default.GifBox,
          label = VideoQuality.GIF.localizedLabel(),
          selected = isGifSelected,
          onClick = {
            videoMenuExpanded = false
            audioMenuExpanded = false
            onQualitySelected(VideoQuality.GIF)
          },
        )
        // 4. Cut fragment toggle
        CompactSelectorPill(
          leadingIcon = Icons.Default.ContentCut,
          label = stringResource(R.string.label_cut_fragment),
          selected = cutEnabled,
          onClick = {
            cutEnabled = !cutEnabled
            cutError = null
          },
        )
      }

      if (cutEnabled) {
        val sheetFocusManager = LocalFocusManager.current
        val parseResult = remember(cutStart, cutEnd) { TimeRangeParser.parse(cutStart, cutEnd) }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = cutStart,
            onValueChange = {
              cutStart = it
              cutError = null
            },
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
            isError = cutError != null || parseResult is TimeRangeParseResult.Error,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = cutEnd,
            onValueChange = {
              cutEnd = it
              cutError = null
            },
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
            keyboardActions = KeyboardActions(onDone = { sheetFocusManager.clearFocus() }),
            isError = cutError != null || parseResult is TimeRangeParseResult.Error,
            modifier = Modifier.weight(1f),
          )
        }
        val statusText =
          cutError
            ?: when (parseResult) {
              TimeRangeParseResult.Empty -> stringResource(R.string.browser_time_hint)
              is TimeRangeParseResult.Error -> parseResult.message
              is TimeRangeParseResult.Valid ->
                stringResource(R.string.browser_clip_label, parseResult.range.displayLabel())
            }
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodySmall,
          color =
            if (cutError != null || parseResult is TimeRangeParseResult.Error) {
              MaterialTheme.colorScheme.error
            } else if (parseResult is TimeRangeParseResult.Valid) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
      } else if (!selectedQuality.isAudioOnly &&
        !selectedQuality.isGif &&
        QualityAdvisor.hasSingleStreamWarning(detectedMedia, selectedQuality)
      ) {
        Text(
          text = stringResource(R.string.browser_single_stream_warn),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      val audioItems = remember(detectedMedia) {
        detectedMedia.filter { it.type == DetectedMediaType.AUDIO }
      }
      if (audioItems.size >= 2) {
        FilledTonalButton(
          onClick = { onDownloadAllAudio(audioItems) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_download_all_audio, audioItems.size))
        }
      }
      val gifItems = remember(detectedMedia) {
        detectedMedia.filter { it.type == DetectedMediaType.GIF }
      }
      if (gifItems.size >= 2) {
        FilledTonalButton(
          onClick = { onDownloadAllGifs(gifItems) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_download_all_gifs, gifItems.size))
        }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = if (cutEnabled) 250.dp else 340.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (detectedMedia.isEmpty() && suspectedAds.isEmpty()) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              val emptyHint =
                when (captureFilter) {
                  BrowserCaptureFilter.VIDEO -> stringResource(R.string.browser_empty_video)
                  BrowserCaptureFilter.GIFS -> stringResource(R.string.browser_empty_gifs)
                  BrowserCaptureFilter.AUDIO -> stringResource(R.string.browser_empty_audio)
                  BrowserCaptureFilter.BOOKS -> stringResource(R.string.browser_empty_books)
                  BrowserCaptureFilter.ALL -> stringResource(R.string.browser_empty_all)
                }
              Text(
                text = emptyHint,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        } else {
          items(detectedMedia, key = { it.url }) { media ->
            DetectedMediaCard(
              media = media,
              selectedQuality = selectedQuality,
              warningReasons = emptyList(),
              onPlay =
                if (StreamPlaybackHelper.canStreamInPlayer(media)) {
                  { onPlayDetected(media) }
                } else {
                  null
                },
              onDownload = {
                val (valid, range) = resolveTimeRange()
                if (valid) onDownloadDetected(media, range)
              },
              onDownloadWithOverride = { override ->
                val (valid, range) = resolveTimeRange()
                if (valid) onDownloadDetectedWithOverride(media, range, override)
              },
              onCopy = { onCopyUrl(media.url) },
            )
          }
        }

        if (suspectedAds.isNotEmpty()) {
          item {
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
              modifier = Modifier.fillMaxWidth().clickable { adsExpanded = !adsExpanded },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(R.string.browser_possible_ads, suspectedAds.size),
                  style = MaterialTheme.typography.titleSmall,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector =
                    if (adsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                  contentDescription = if (adsExpanded) "Collapse" else "Expand",
                )
              }
            }
          }

          if (adsExpanded) {
            items(suspectedAds, key = { "ad_${it.media.url}" }) { suspected ->
              DetectedMediaCard(
                media = suspected.media,
                selectedQuality = selectedQuality,
                warningReasons = suspected.reasons,
                onPlay =
                  if (StreamPlaybackHelper.canStreamInPlayer(suspected.media)) {
                    { onPlayDetected(suspected.media) }
                  } else {
                    null
                  },
                onDownload = {
                  val (valid, range) = resolveTimeRange()
                  if (valid) onDownloadDetected(suspected.media, range)
                },
                onDownloadWithOverride = { override ->
                  val (valid, range) = resolveTimeRange()
                  if (valid) onDownloadDetectedWithOverride(suspected.media, range, override)
                },
                onCopy = { onCopyUrl(suspected.media.url) },
              )
            }
          }
        }

        if (detectedEmbeds.isNotEmpty()) {
          items(detectedEmbeds, key = { "embed_${it.url}" }) { embed ->
            Card(
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text =
                    listOfNotNull("Embedded player (iframe)", embed.hostLabel, embed.dimensionsLabel)
                      .joinToString(" • "),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = embed.url,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = {
                      val (valid, range) = resolveTimeRange()
                      if (valid) onDownloadPageWithYtDlp(embed.url, range)
                    },
                    modifier = Modifier.weight(1f),
                  ) {
                    Text(stringResource(R.string.browser_download_ytdlp))
                  }
                  OutlinedButton(
                    onClick = { onOpenEmbedFrame(embed.url) },
                  ) {
                    Text(stringResource(R.string.browser_open_frame))
                  }
                }
              }
            }
          }
        }

        if (!currentUrl.isNullOrBlank()) {
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.browser_extract_full_page),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = pageTitle?.takeIf { it.isNotBlank() } ?: currentUrl,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = stringResource(R.string.browser_ytdlp_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                  onClick = {
                    val (valid, range) = resolveTimeRange()
                    if (valid) onDownloadPageWithYtDlp(currentUrl, range)
                  },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.browser_download_page_ytdlp))
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
internal fun DetectedMediaCard(
  media: DetectedMedia,
  selectedQuality: VideoQuality,
  warningReasons: List<String>,
  onPlay: (() -> Unit)? = null,
  onDownload: () -> Unit,
  onDownloadWithOverride: (DownloadFormatOverride) -> Unit = {},
  onCopy: () -> Unit,
) {
  var overrideMenuExpanded by remember { mutableStateOf(false) }
  val qualityNotice = remember(media, selectedQuality) {
    QualityAdvisor.evaluate(media, selectedQuality)
  }
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors =
      if (warningReasons.isNotEmpty()) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
      } else {
        CardDefaults.cardColors()
      },
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (media.type == DetectedMediaType.VIDEO || media.type == DetectedMediaType.HLS || media.type == DetectedMediaType.DASH || media.type == DetectedMediaType.GIF) {
        DetectedMediaThumbnailRow(media = media)
      }
      if (warningReasons.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = warningReasons.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val isDocument = media.type == DetectedMediaType.DOCUMENT
        val isAudio = media.type == DetectedMediaType.AUDIO
        val isGif = media.type == DetectedMediaType.GIF
        val badgeText =
          if (isDocument || isAudio) {
            media.extensionHint?.uppercase()?.takeIf { it.isNotBlank() } ?: media.type.badge
          } else {
            media.type.badge
          }
        Surface(
          color =
            if (media.isDrmProtected) {
              MaterialTheme.colorScheme.errorContainer
            } else if (isDocument || isAudio || isGif) {
              MaterialTheme.colorScheme.secondaryContainer
            } else {
              MaterialTheme.colorScheme.primaryContainer
            },
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = if (media.isDrmProtected) "$badgeText • DRM" else badgeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              if (media.isDrmProtected) {
                MaterialTheme.colorScheme.onErrorContainer
              } else if (isDocument || isAudio || isGif) {
                MaterialTheme.colorScheme.onSecondaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        val metaParts =
          listOfNotNull(
            media.qualityLabel,
            media.fileSizeBytes?.let(::formatFileSize),
            media.durationSeconds?.let(::formatDurationSeconds),
            media.host,
          ).joinToString(" • ")
        Text(
          text = metaParts,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      Text(
        text = media.title ?: media.fileName,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = media.url,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      qualityNotice?.let { notice ->
        Surface(
          color =
            if (notice.isWarning) {
              MaterialTheme.colorScheme.tertiaryContainer
            } else {
              MaterialTheme.colorScheme.secondaryContainer
            },
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = notice.message,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (notice.isWarning) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onSecondaryContainer
              },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      media.isDrmProtected.takeIf { it }?.let {
        Text(
          text = stringResource(R.string.browser_drm_warning),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      if (onPlay != null) {
        FilledTonalButton(
          onClick = onPlay,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.browser_play_in_player))
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_download))
        }
        OutlinedButton(onClick = onCopy) {
          Icon(
            Icons.Default.ContentCopy,
            contentDescription = "Copy link",
            modifier = Modifier.size(18.dp),
          )
        }
        Box {
          IconButton(onClick = { overrideMenuExpanded = true }) {
            Icon(
              Icons.Default.MoreVert,
              contentDescription = "More download modes",
            )
          }
          DropdownMenu(
            expanded = overrideMenuExpanded,
            onDismissRequest = { overrideMenuExpanded = false },
            shape = AppDropdownShape,
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_download_as_gif)) },
              onClick = {
                overrideMenuExpanded = false
                onDownloadWithOverride(DownloadFormatOverride.FORCE_GIF)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_download_as_video)) },
              onClick = {
                overrideMenuExpanded = false
                onDownloadWithOverride(DownloadFormatOverride.FORCE_VIDEO)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_download_as_audio)) },
              onClick = {
                overrideMenuExpanded = false
                onDownloadWithOverride(DownloadFormatOverride.FORCE_AUDIO)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.browser_download_direct_raw)) },
              onClick = {
                overrideMenuExpanded = false
                onDownloadWithOverride(DownloadFormatOverride.FORCE_RAW)
              },
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun DetectedMediaThumbnailRow(media: DetectedMedia) {
  val thumbnail by
    produceState<Bitmap?>(
      initialValue = AndroidVideoMetadataExtractor.getCachedThumbnail(media.url),
      key1 = media.url,
    ) {
      if (value == null) {
        val cookie = runCatching { CookieManager.getInstance().getCookie(media.url) }.getOrNull()
        value = AndroidVideoMetadataExtractor.extractThumbnail(media, cookie)
      }
    }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(112.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = thumbnail
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = media.title ?: media.fileName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Default.PlayArrow,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.size(34.dp),
      )
    }
    media.qualityLabel?.let { quality ->
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomStart)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = quality,
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
    media.durationSeconds?.let { duration ->
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Text(
          text = formatDurationSeconds(duration),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
  }
}


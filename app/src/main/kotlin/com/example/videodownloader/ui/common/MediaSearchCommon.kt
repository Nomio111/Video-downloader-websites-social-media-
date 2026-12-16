package com.example.videodownloader.ui.common

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.data.MediaBookmark
import com.example.videodownloader.data.SavedMediaKind
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders active download progress, paused state, or queue error in secondary search tabs. */
@Composable
fun QueueStatusSummaryCard(
  isQueueDownloading: Boolean,
  isQueuePaused: Boolean,
  activeTrackLabel: String?,
  queueProgressPercent: Float,
  queueStatusMessage: String?,
  queueErrorMessage: String?,
  onOpenDownloaderTab: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (isQueueDownloading || isQueuePaused) {
    Card(modifier = modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text =
              if (isQueuePaused) {
                "Paused • ${queueProgressPercent.toInt()}%"
              } else {
                "Downloading • ${queueProgressPercent.toInt()}%"
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          TextButton(onClick = onOpenDownloaderTab) {
            Text("View queue")
          }
        }
        activeTrackLabel?.takeIf { it.isNotBlank() }?.let { label ->
          Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        LinearProgressIndicator(
          progress = { (queueProgressPercent / 100f).coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth(),
        )
        queueStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
          Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  } else if (!queueErrorMessage.isNullOrBlank()) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
      modifier = modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = queueErrorMessage,
          color = MaterialTheme.colorScheme.onErrorContainer,
          style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onOpenDownloaderTab) {
          Text("Open Downloader details")
        }
      }
    }
  }
}

/** Downloads and decodes a bounded thumbnail bitmap on [Dispatchers.IO]. */
suspend fun loadRemoteImageBitmap(imageUrl: String): ImageBitmap? =
  withContext(Dispatchers.IO) {
    runCatching {
      val conn =
        (URL(imageUrl).openConnection() as HttpURLConnection).apply {
          connectTimeout = 5_000
          readTimeout = 6_000
          instanceFollowRedirects = true
        }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val bytes =
          conn.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (true) {
              val read = input.read(buf)
              if (read < 0) break
              total += read
              if (total > 1_500_000) break
              out.write(buf, 0, read)
            }
            out.toByteArray()
          }
        val opts =
          BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
          }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }

fun readClipboardTextOrNull(context: Context): String? {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  return clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
}

/** Collapsible saved bookmarks section ("Read / Watch Later") with update-check support. */
@Composable
fun BookmarksSectionCard(
  title: String,
  bookmarks: List<MediaBookmark>,
  expanded: Boolean,
  onToggleExpanded: () -> Unit,
  isCheckingUpdates: Boolean,
  updateStatusMessage: String?,
  canCheckUpdates: Boolean,
  onCheckUpdates: () -> Unit,
  onOpenBookmark: (MediaBookmark) -> Unit,
  onOpenInBrowser: (MediaBookmark) -> Unit,
  onRemoveBookmark: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (bookmarks.isEmpty() && updateStatusMessage.isNullOrBlank()) return
  val totalNew = bookmarks.sumOf { it.newUpdatesCount }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpanded),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Bookmarks,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "$title (${bookmarks.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        if (totalNew > 0) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = "NEW +$totalNew",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = if (expanded) "Collapse" else "Expand",
        )
      }

      if (expanded) {
        if (canCheckUpdates) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TextButton(
              onClick = onCheckUpdates,
              enabled = !isCheckingUpdates && bookmarks.isNotEmpty(),
            ) {
              if (isCheckingUpdates) {
                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Checking...")
              } else {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Check new chapters / episodes")
              }
            }
          }
        }

        updateStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
          Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        bookmarks.forEachIndexed { idx, b ->
          if (idx > 0) HorizontalDivider()
          val countText =
            when {
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MANGA -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.AUDIOBOOK -> "${b.lastKnownCount} ch."
              b.lastKnownCount > 0 && b.kind == SavedMediaKind.MOVIE -> "${b.lastKnownCount} ep."
              else -> null
            }
          val metaParts =
            listOfNotNull(
              b.subtitle,
              countText,
              b.latestUpdateLabel?.let { "New: $it" } ?: b.latestReleaseLabel,
            )
          Row(
            modifier = Modifier.fillMaxWidth().clickable { onOpenBookmark(b) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = b.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (b.newUpdatesCount > 0) {
                  Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp),
                  ) {
                    Text(
                      text = "+${b.newUpdatesCount}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                }
              }
              if (metaParts.isNotEmpty()) {
                Text(
                  text = metaParts.joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(onClick = { onOpenBookmark(b) }) {
              Icon(
                imageVector =
                  if (b.kind == SavedMediaKind.BOOK) {
                    Icons.Default.Download
                  } else {
                    Icons.AutoMirrored.Filled.List
                  },
                contentDescription = "Open ${b.title}",
              )
            }
            IconButton(onClick = { onOpenInBrowser(b) }) {
              Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Open in Browser",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onRemoveBookmark(b.id) }) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove bookmark",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Renders a filter chip with an expand/collapse chevron for compact collapsible option pickers.
 */
@Composable
fun ExpandableToggleChip(
  label: String,
  selected: Boolean,
  expanded: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
) {
  FilterChip(
    modifier = modifier,
    selected = selected,
    onClick = onClick,
    trailingIcon = {
      Icon(
        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
        contentDescription = contentDescription ?: if (expanded) "Hide options" else "Show options",
        modifier = Modifier.size(18.dp),
      )
    },
    label = { Text(label) },
  )
}

/**
 * Animates a wrapped grid of secondary option chips beneath a collapsible toggle row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableOptionsFlowRow(
  visible: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  AnimatedVisibility(visible = visible, modifier = modifier) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      content()
    }
  }
}

/**
 * Keeps the default `Source: Auto` chip pinned in place while collapsing additional source chips
 * into an expandable panel right underneath so search screens stay compact.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ExpandableSourceSelector(
  autoSource: T,
  additionalSources: List<T>,
  selectedSource: T,
  labelOf: (T) -> String,
  onSourceSelected: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  val isAdditionalSelected = selectedSource != autoSource

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      FilterChip(
        selected = selectedSource == autoSource,
        onClick = { onSourceSelected(autoSource) },
        label = { Text("Source: ${labelOf(autoSource)}") },
      )
      if (additionalSources.isNotEmpty()) {
        ExpandableToggleChip(
          label =
            if (isAdditionalSelected) {
              "More sources: ${labelOf(selectedSource)}"
            } else {
              "More sources (${additionalSources.size})"
            },
          selected = isAdditionalSelected,
          expanded = expanded,
          onClick = { expanded = !expanded },
          contentDescription = if (expanded) "Hide additional sources" else "Show additional sources",
        )
      }
    }

    ExpandableOptionsFlowRow(visible = expanded && additionalSources.isNotEmpty()) {
      additionalSources.forEach { source ->
        FilterChip(
          selected = selectedSource == source,
          onClick = { onSourceSelected(source) },
          label = { Text(labelOf(source)) },
        )
      }
    }
  }
}

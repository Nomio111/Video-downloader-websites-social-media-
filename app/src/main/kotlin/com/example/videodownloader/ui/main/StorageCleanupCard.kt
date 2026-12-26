package com.example.videodownloader.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.StorageBreakdown
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.ui.theme.statusReadyDark
import com.example.videodownloader.ui.theme.statusReadyLight
import com.example.videodownloader.ui.theme.statusWarningDark
import com.example.videodownloader.ui.theme.statusWarningLight

private data class StorageSegment(
  val label: String,
  val bytes: Long,
  val color: Color,
  val icon: ImageVector,
)

@Composable
private fun rememberStorageSegments(breakdown: StorageBreakdown): List<StorageSegment> {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val subtitleColor = if (isDark) statusWarningDark else statusWarningLight
  val booksColor = if (isDark) statusReadyDark else statusReadyLight
  val base =
    listOf(
      StorageSegment(
        label = stringResource(R.string.settings_storage_video),
        bytes = breakdown.videoBytes,
        color = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Videocam,
      ),
      StorageSegment(
        label = stringResource(R.string.settings_storage_audio),
        bytes = breakdown.audioBytes,
        color = MaterialTheme.colorScheme.secondary,
        icon = Icons.Default.MusicNote,
      ),
      StorageSegment(
        label = stringResource(R.string.settings_storage_books),
        bytes = breakdown.booksBytes,
        color = booksColor,
        icon = Icons.AutoMirrored.Filled.MenuBook,
      ),
      StorageSegment(
        label = stringResource(R.string.settings_storage_subtitles),
        bytes = breakdown.subtitlesBytes,
        color = subtitleColor,
        icon = Icons.Default.Subtitles,
      ),
      StorageSegment(
        label = stringResource(R.string.settings_storage_cache),
        bytes = breakdown.cacheBytes,
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.78f),
        icon = Icons.Default.CleaningServices,
      ),
    )
  return if (breakdown.otherBytes > 0L) {
    base +
      StorageSegment(
        label = stringResource(R.string.settings_storage_other_only),
        bytes = breakdown.otherBytes,
        color = MaterialTheme.colorScheme.outline,
        icon = Icons.Default.FolderOpen,
      )
  } else {
    base
  }
}

@Composable
private fun StorageStackedBar(
  segments: List<StorageSegment>,
  totalBytes: Long,
  modifier: Modifier = Modifier,
) {
  val nonZero = segments.filter { it.bytes > 0L }
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(10.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    if (totalBytes <= 0L || nonZero.isEmpty()) {
      return@Row
    }
    nonZero.forEach { seg ->
      val weight = (seg.bytes.toFloat() / totalBytes.toFloat()).coerceAtLeast(0.03f)
      Box(
        modifier =
          Modifier
            .weight(weight)
            .fillMaxHeight()
            .background(seg.color),
      )
    }
  }
}

/**
 * Full breakdown card ("Storage & cleanup") with stacked distribution bar, per-category rows,
 * and 1-tap cleanup actions for cache, subtitles, and older files.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageCleanupCard(
  breakdown: StorageBreakdown,
  isClearingCache: Boolean,
  isDownloadingOrPaused: Boolean,
  isDeletingBulk: Boolean,
  onClearCacheClicked: () -> Unit,
  onClearSubtitlesClicked: () -> Unit,
  onOpenCleanupDialog: () -> Unit,
  modifier: Modifier = Modifier,
  showHeader: Boolean = true,
) {
  val segments = rememberStorageSegments(breakdown)
  val total = breakdown.grandTotalBytes
  val canClearCache = !isClearingCache && !isDownloadingOrPaused && breakdown.cacheBytes > 0L
  val canClearSubtitles = !isDeletingBulk && breakdown.subtitleCount > 0

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (showHeader) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.PieChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.storage_cleanup_card_title),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.settings_storage_total, formatFileSize(total)),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      StorageStackedBar(segments = segments, totalBytes = total)

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segments.forEach { seg ->
          val pct =
            if (total > 0L && seg.bytes > 0L) {
              ((seg.bytes * 100.0) / total).toInt().coerceIn(1, 100)
            } else {
              0
            }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(seg.color),
            )
            Icon(
              imageVector = seg.icon,
              contentDescription = null,
              tint = seg.color,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = seg.label,
              style = MaterialTheme.typography.bodyMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (pct > 0) {
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = formatFileSize(seg.bytes),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = if (seg.bytes > 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilledTonalButton(
          onClick = onClearCacheClicked,
          enabled = canClearCache,
          shape = RoundedCornerShape(14.dp),
          contentPadding = ButtonDefaults.ContentPadding,
        ) {
          Icon(
            imageVector = Icons.Default.CleaningServices,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              when {
                isClearingCache -> stringResource(R.string.settings_clearing)
                breakdown.cacheBytes > 0L ->
                  stringResource(R.string.storage_clear_cache_sized, formatFileSize(breakdown.cacheBytes))
                else -> stringResource(R.string.storage_cache_empty)
              },
            maxLines = 1,
            softWrap = false,
          )
        }

        if (breakdown.subtitleCount > 0) {
          OutlinedButton(
            onClick = onClearSubtitlesClicked,
            enabled = canClearSubtitles,
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Subtitles,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.storage_clear_subtitles_sized, formatFileSize(breakdown.subtitlesBytes)),
              maxLines = 1,
              softWrap = false,
            )
          }
        }

        OutlinedButton(
          onClick = onOpenCleanupDialog,
          enabled = breakdown.totalItems > 0 && !isDeletingBulk,
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Default.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.action_free_up_space),
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
}

/**
 * Compact expandable summary bar for the main screen: shows total size + mini stacked bar +
 * 1-tap cache cleanup icon button; tapping expands the full [StorageCleanupCard] inline.
 */
@Composable
internal fun MainStorageCleanupSection(
  breakdown: StorageBreakdown,
  expanded: Boolean,
  isClearingCache: Boolean,
  isDownloadingOrPaused: Boolean,
  isDeletingBulk: Boolean,
  onToggleExpanded: () -> Unit,
  onClearCacheClicked: () -> Unit,
  onClearSubtitlesClicked: () -> Unit,
  onOpenCleanupDialog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val segments = rememberStorageSegments(breakdown)
  val total = breakdown.grandTotalBytes
  val canQuickClearCache = !isClearingCache && !isDownloadingOrPaused && breakdown.cacheBytes > 0L

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      tonalElevation = 1.dp,
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .clickable(onClick = onToggleExpanded),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.PieChart,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.storage_cleanup_card_title),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = formatFileSize(total),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
          }
          StorageStackedBar(
            segments = segments,
            totalBytes = total,
            modifier = Modifier.height(6.dp),
          )
        }
        if (canQuickClearCache) {
          IconButton(
            onClick = onClearCacheClicked,
            modifier = Modifier.size(34.dp),
          ) {
            Icon(
              imageVector = Icons.Default.CleaningServices,
              contentDescription = stringResource(R.string.settings_clear_cache),
              tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    AnimatedVisibility(
      visible = expanded,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      StorageCleanupCard(
        breakdown = breakdown,
        isClearingCache = isClearingCache,
        isDownloadingOrPaused = isDownloadingOrPaused,
        isDeletingBulk = isDeletingBulk,
        onClearCacheClicked = onClearCacheClicked,
        onClearSubtitlesClicked = onClearSubtitlesClicked,
        onOpenCleanupDialog = onOpenCleanupDialog,
        showHeader = false,
      )
    }
  }
}

package com.example.videodownloader.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.WatchLaterHelper
import com.example.videodownloader.data.WatchLaterItem
import com.example.videodownloader.data.formatFileSize
import com.example.videodownloader.data.formatTimecode
import com.example.videodownloader.ui.common.RemoteImageCache

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchLaterSheet(
  items: List<WatchLaterItem>,
  isRefreshing: Boolean,
  onRefreshMetadata: () -> Unit,
  onDownloadItem: (WatchLaterItem) -> Unit,
  onDownloadAll: () -> Unit,
  onOpenInBrowser: (String) -> Unit,
  onRemoveItem: (String) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.watch_later_title),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        if (items.isNotEmpty()) {
          IconButton(
            onClick = onRefreshMetadata,
            enabled = !isRefreshing,
          ) {
            if (isRefreshing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(
                Icons.Default.Refresh,
                contentDescription = stringResource(R.string.watch_later_refresh),
              )
            }
          }
          TextButton(onClick = onClearAll) {
            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.watch_later_clear_all))
          }
        }
      }

      if (items.isEmpty()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.watch_later_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        HorizontalDivider()
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items, key = { it.id }) { item ->
            WatchLaterRowCard(
              item = item,
              onDownload = { onDownloadItem(item) },
              onOpenInBrowser = { onOpenInBrowser(item.url) },
              onRemove = { onRemoveItem(item.id) },
            )
          }
        }
        Button(
          onClick = onDownloadAll,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.watch_later_download_all, items.size))
        }
      }
    }
  }
}

@Composable
private fun WatchLaterRowCard(
  item: WatchLaterItem,
  onDownload: () -> Unit,
  onOpenInBrowser: () -> Unit,
  onRemove: () -> Unit,
) {
  val context = LocalContext.current
  val thumb by
    produceState<ImageBitmap?>(initialValue = null, key1 = item.thumbnailUrl) {
      value = item.thumbnailUrl?.let { RemoteImageCache.load(it, context) }
    }
  val host = WatchLaterHelper.extractHost(item.url)
  val durationText = item.durationSeconds?.takeIf { it > 0 }?.let { formatTimecode(it.toLong()) }
  val sizeText = item.estimatedSizeBytes?.takeIf { it > 0L }?.let { "~${formatFileSize(it)}" }
  val metaLine =
    listOfNotNull(
      host,
      durationText,
      sizeText,
      when {
        !item.metadataLoaded && !item.metadataFailed -> stringResource(R.string.watch_later_loading_meta)
        item.metadataFailed -> stringResource(R.string.watch_later_meta_failed)
        else -> null
      },
    ).joinToString(" • ")

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .width(84.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = thumb
        if (bmp != null) {
          Image(
            bitmap = bmp,
            contentDescription = item.title ?: host,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(24.dp),
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = item.title ?: host,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Medium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = metaLine,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onOpenInBrowser, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Language, contentDescription = stringResource(R.string.tab_browser), modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDownload, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Download, contentDescription = stringResource(R.string.action_download), modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

package com.example.videodownloader.ui.music

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.videodownloader.data.AudioBitrate
import com.example.videodownloader.data.AudioFormat
import com.example.videodownloader.data.DownloadRequestOptions
import com.example.videodownloader.data.MusicSearchResult
import com.example.videodownloader.data.MusicSource
import com.example.videodownloader.data.formatTimecode
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicScreen(
  viewModel: MusicViewModel,
  snackbarHostState: SnackbarHostState,
  bottomBar: @Composable () -> Unit,
  onEnqueueDownload: (DownloadRequestOptions) -> Unit,
  onEnqueueDownloadAll: (List<DownloadRequestOptions>) -> Unit,
  isQueueDownloading: Boolean = false,
  isQueuePaused: Boolean = false,
  activeTrackLabel: String? = null,
  queueProgressPercent: Float = 0f,
  queueStatusMessage: String? = null,
  queueErrorMessage: String? = null,
  onOpenDownloaderTab: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current

  LaunchedEffect(Unit) {
    viewModel.syncPreferences()
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = bottomBar,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Music",
            modifier = Modifier.padding(start = 8.dp),
          )
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item { Spacer(modifier = Modifier.height(4.dp)) }

      item {
        OutlinedTextField(
          value = state.queryInput,
          onValueChange = viewModel::onQueryChanged,
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Song, artist, or Spotify link") },
          placeholder = { Text("e.g. Linkin Park Numb or open.spotify.com/...") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions =
            KeyboardActions(
              onSearch = {
                focusManager.clearFocus()
                viewModel.search()
              },
            ),
          trailingIcon = {
            Row {
              if (state.queryInput.isNotEmpty()) {
                IconButton(onClick = { viewModel.clearResults() }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
              }
              IconButton(
                onClick = {
                  val clip = readMusicClipboardText(context)
                  if (!clip.isNullOrBlank()) {
                    focusManager.clearFocus()
                    viewModel.search(clip)
                  }
                },
              ) {
                Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
              }
            }
          },
        )
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AudioFormat.entries.forEach { format ->
            FilterChip(
              selected = state.selectedAudioFormat == format,
              onClick = { viewModel.onAudioFormatSelected(format) },
              label = { Text(format.label) },
            )
          }
          FilterChip(
            selected = state.embedLyrics,
            onClick = { viewModel.onEmbedLyricsChanged(!state.embedLyrics) },
            leadingIcon = {
              Icon(
                Icons.Default.Lyrics,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("Lyrics") },
          )
        }
      }

      if (state.selectedAudioFormat != AudioFormat.FLAC) {
        item {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            AudioBitrate.entries.forEach { bitrate ->
              FilterChip(
                selected = state.selectedBitrate == bitrate,
                onClick = { viewModel.onAudioBitrateSelected(bitrate) },
                label = { Text(bitrate.label) },
              )
            }
          }
        }
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          MusicSource.entries.forEach { source ->
            FilterChip(
              selected = state.selectedSource == source,
              onClick = { viewModel.onMusicSourceSelected(source) },
              label = { Text("Source: ${source.label}") },
            )
          }
        }
      }

      item {
        Button(
          onClick = {
            focusManager.clearFocus()
            if (state.isSearching) {
              viewModel.cancelSearch()
            } else {
              viewModel.search()
            }
          },
          enabled = state.queryInput.isNotBlank() || state.isSearching,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (state.isSearching) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Searching... (Tap to stop)")
          } else {
            Icon(Icons.Default.Search, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Find music")
          }
        }
      }

      if (isQueueDownloading || isQueuePaused) {
        item {
          Card(modifier = Modifier.fillMaxWidth()) {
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
        }
      } else if (!queueErrorMessage.isNullOrBlank()) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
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

      if (!state.errorMessage.isNullOrBlank()) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = state.errorMessage.orEmpty(),
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      if (state.tracks.isEmpty() && !state.isSearching && state.errorMessage == null) {
        item {
          Card(
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Download music by name or Spotify link",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "Search any song or artist directly via SoundCloud (with YouTube fallback), or paste an open.spotify.com track, album, or public playlist link. Cover artwork, track tags, and synced lyrics are added automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                  onClick = { viewModel.search("Linkin Park Numb") },
                ) {
                  Text("Try: Linkin Park Numb")
                }
                TextButton(
                  onClick = { viewModel.search("Lofi chill beats") },
                ) {
                  Text("Try: Lofi beats")
                }
              }
            }
          }
        }
      }

      if (state.tracks.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            val headerTitle =
              state.collectionTitle?.takeIf { it.isNotBlank() }?.let { "$it (${state.tracks.size})" }
                ?: "Results (${state.tracks.size})"
            Text(
              text = headerTitle,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (state.tracks.size > 1) {
              Spacer(modifier = Modifier.width(8.dp))
              FilledTonalButton(
                onClick = { onEnqueueDownloadAll(viewModel.buildAllDownloadOptions()) },
              ) {
                Icon(
                  Icons.Default.Download,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download all")
              }
            }
          }
        }

        items(state.tracks, key = { "${it.id}_${it.downloadUrl}" }) { track ->
          MusicTrackCard(
            track = track,
            onDownload = { onEnqueueDownload(viewModel.buildDownloadOptions(track)) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun MusicTrackCard(
  track: MusicSearchResult,
  onDownload: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onDownload),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      MusicArtworkThumbnail(url = track.thumbnailUrl)

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val subParts =
          buildList {
            track.artist?.takeIf { it.isNotBlank() }?.let(::add)
            track.album?.takeIf { it.isNotBlank() }?.let(::add)
            track.durationSeconds?.takeIf { it > 0 }?.let { add(formatTimecode(it.toLong())) }
            val resolvedSourceLabel =
              track.sourceLabel?.takeIf { it.isNotBlank() }
                ?: if (track.isSpotifySource) "Spotify" else null
            resolvedSourceLabel?.let(::add)
          }
        if (subParts.isNotEmpty()) {
          Text(
            text = subParts.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      FilledTonalIconButton(onClick = onDownload) {
        Icon(
          Icons.Default.Download,
          contentDescription = "Download ${track.title}",
        )
      }
    }
  }
}

@Composable
private fun MusicArtworkThumbnail(url: String?) {
  var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }

  LaunchedEffect(url) {
    bitmap =
      if (!url.isNullOrBlank()) {
        loadArtworkBitmap(url)
      } else {
        null
      }
  }

  val shape = RoundedCornerShape(8.dp)
  if (bitmap != null) {
    Image(
      bitmap = bitmap!!,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(56.dp).clip(shape),
    )
  } else {
    Box(
      modifier =
        Modifier
          .size(56.dp)
          .clip(shape)
          .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Default.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}

private suspend fun loadArtworkBitmap(imageUrl: String): ImageBitmap? =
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

private fun readMusicClipboardText(context: Context): String? {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  return clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
}

package com.example.videodownloader.ui.player

import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.videodownloader.R
import com.example.videodownloader.data.MediaLanguagePreference
import kotlinx.coroutines.launch

/** Dialog to download ONLY subtitles (.srt) from a URL via yt-dlp and attach to the active player. */
@Composable
internal fun PlayerSubtitleDownloadDialog(
  initialUrl: String,
  onApplyPrimary: (uri: Uri, displayName: String) -> Unit,
  onApplyDual: (uri: Uri, displayName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var urlText by remember(initialUrl) { mutableStateOf(initialUrl) }
  var selectedLang by remember { mutableStateOf(MediaLanguagePreference.AUTO) }
  var isLoading by remember { mutableStateOf(false) }
  var activeProcessId by remember { mutableStateOf<String?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var downloaded by remember { mutableStateOf<DownloadedSubtitleResult?>(null) }

  val languages = remember { MediaLanguagePreference.entries }

  AlertDialog(
    onDismissRequest = {
      activeProcessId?.let { SubtitleOnlyDownloader.cancelDownload(it) }
      onDismiss()
    },
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = stringResource(R.string.player_sub_dl_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.player_sub_dl_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = urlText,
          onValueChange = {
            urlText = it
            errorText = null
          },
          label = { Text(stringResource(R.string.player_sub_dl_url_hint)) },
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          languages.forEach { lang ->
            FilterChip(
              selected = selectedLang == lang,
              onClick = { if (!isLoading) selectedLang = lang },
              label = { Text(lang.label) },
            )
          }
        }
        Button(
          onClick = {
            errorText = null
            downloaded = null
            isLoading = true
            val procId = "sub_dl_${System.currentTimeMillis()}"
            activeProcessId = procId
            scope.launch {
              val res = SubtitleOnlyDownloader.downloadSubtitles(context, urlText, selectedLang, procId)
              activeProcessId = null
              isLoading = false
              res
                .onSuccess { downloaded = it }
                .onFailure { e -> errorText = e.message ?: context.getString(R.string.player_sub_dl_error) }
            }
          },
          enabled = !isLoading && urlText.isNotBlank(),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (isLoading) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Text(stringResource(R.string.player_sub_dl_loading))
            }
          } else {
            Text(stringResource(R.string.player_sub_dl_action))
          }
        }

        if (!errorText.isNullOrBlank()) {
          Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        downloaded?.let { result ->
          Text(
            text = stringResource(R.string.player_sub_dl_ready, result.displayName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                onApplyPrimary(result.uri, result.displayName)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.player_sub_attach_primary), maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                onApplyDual(result.uri, result.displayName)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.player_sub_attach_secondary), maxLines = 1)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          activeProcessId?.let { SubtitleOnlyDownloader.cancelDownload(it) }
          onDismiss()
        },
      ) {
        Text(stringResource(if (isLoading) R.string.action_cancel else R.string.action_close))
      }
    },
  )
}

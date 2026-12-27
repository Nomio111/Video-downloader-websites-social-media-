package com.example.videodownloader.ui.player

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun PlayerOnlineSubtitleDialog(
  videoFileName: String,
  initialApiKey: String,
  initialLanguage: String,
  onSaveApiKey: (String) -> Unit,
  onSaveLanguage: (String) -> Unit,
  onApplyPrimary: (Uri, String) -> Unit,
  onApplyDual: (Uri, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val parsed = remember(videoFileName) { OnlineSubtitleQueryParser.parseFromFileName(videoFileName) }

  var apiKey by remember { mutableStateOf(initialApiKey) }
  var showKeySection by remember { mutableStateOf(initialApiKey.isBlank()) }
  var maskKey by remember { mutableStateOf(true) }
  var query by remember { mutableStateOf(parsed.title) }
  var seasonText by remember { mutableStateOf(parsed.season?.toString().orEmpty()) }
  var episodeText by remember { mutableStateOf(parsed.episode?.toString().orEmpty()) }
  var selectedLang by remember { mutableStateOf(initialLanguage.ifBlank { "ru" }) }

  var isSearching by remember { mutableStateOf(false) }
  var downloadingFileId by remember { mutableStateOf<Long?>(null) }
  var hasSearched by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var results by remember { mutableStateOf<List<OnlineSubtitleResult>>(emptyList()) }

  val noKeyErr = stringResource(R.string.player_online_sub_err_no_key)
  val authErr = stringResource(R.string.player_online_sub_err_auth)
  val rateErr = stringResource(R.string.player_online_sub_err_rate)
  val quotaErr = stringResource(R.string.player_online_sub_err_quota)
  val networkErrFmt = stringResource(R.string.player_online_sub_err_network)
  val loadedDualFmt = stringResource(R.string.player_online_sub_loaded_dual)
  val allLangLabel = stringResource(R.string.player_online_sub_lang_all)

  val textFieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = Color.White,
      unfocusedTextColor = Color.White,
      focusedBorderColor = MaterialTheme.colorScheme.primary,
      unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
      focusedLabelColor = MaterialTheme.colorScheme.primary,
      unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
      cursorColor = MaterialTheme.colorScheme.primary,
    )

  fun runSearch() {
    val cleanKey = apiKey.trim()
    onSaveApiKey(cleanKey)
    onSaveLanguage(selectedLang)
    if (cleanKey.isEmpty()) {
      showKeySection = true
      errorText = noKeyErr
      return
    }
    scope.launch {
      isSearching = true
      errorText = null
      val outcome =
        OpenSubtitlesClient.search(
          apiKey = cleanKey,
          query = query,
          language = selectedLang,
          season = seasonText.trim().toIntOrNull(),
          episode = episodeText.trim().toIntOrNull(),
          year = if (seasonText.isBlank() && episodeText.isBlank()) parsed.year else null,
        )
      isSearching = false
      hasSearched = true
      when (outcome) {
        is OnlineSubtitleSearchOutcome.Success -> results = outcome.results
        OnlineSubtitleSearchOutcome.MissingApiKey -> {
          showKeySection = true
          errorText = noKeyErr
        }
        OnlineSubtitleSearchOutcome.Unauthorized -> {
          showKeySection = true
          errorText = authErr
        }
        OnlineSubtitleSearchOutcome.RateLimited -> errorText = rateErr
        is OnlineSubtitleSearchOutcome.NetworkError -> errorText = String.format(networkErrFmt, outcome.message)
      }
    }
  }

  fun downloadAndApply(item: OnlineSubtitleResult, asDual: Boolean) {
    if (downloadingFileId != null) return
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      showKeySection = true
      errorText = noKeyErr
      return
    }
    scope.launch {
      downloadingFileId = item.fileId
      errorText = null
      val outcome = OpenSubtitlesClient.downloadSubtitle(context, cleanKey, item)
      downloadingFileId = null
      when (outcome) {
        is OnlineSubtitleDownloadOutcome.Success -> {
          if (asDual) {
            onApplyDual(outcome.uri, outcome.displayName)
            Toast.makeText(context, String.format(loadedDualFmt, outcome.displayName), Toast.LENGTH_SHORT).show()
          } else {
            onApplyPrimary(outcome.uri, outcome.displayName)
          }
          onDismiss()
        }
        OnlineSubtitleDownloadOutcome.Unauthorized -> {
          showKeySection = true
          errorText = authErr
        }
        OnlineSubtitleDownloadOutcome.RateLimited -> errorText = rateErr
        OnlineSubtitleDownloadOutcome.QuotaExceeded -> errorText = quotaErr
        is OnlineSubtitleDownloadOutcome.NetworkError -> errorText = String.format(networkErrFmt, outcome.message)
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 580.dp),
    ) {
      Column(modifier = Modifier.padding(vertical = 12.dp)) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.player_online_sub_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { showKeySection = !showKeySection }, modifier = Modifier.size(32.dp)) {
            Icon(
              Icons.Default.Key,
              contentDescription = stringResource(R.string.player_online_sub_api_key_label),
              tint = if (apiKey.isBlank()) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.8f),
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (showKeySection) {
            OutlinedTextField(
              value = apiKey,
              onValueChange = { apiKey = it },
              label = { Text(stringResource(R.string.player_online_sub_api_key_label)) },
              singleLine = true,
              visualTransformation = if (maskKey) PasswordVisualTransformation() else VisualTransformation.None,
              trailingIcon = {
                IconButton(onClick = { maskKey = !maskKey }) {
                  Icon(
                    if (maskKey) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                  )
                }
              },
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = stringResource(R.string.player_online_sub_api_key_hint),
              color = Color.White.copy(alpha = 0.65f),
              style = MaterialTheme.typography.labelSmall,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = query,
              onValueChange = { query = it },
              label = { Text(stringResource(R.string.player_online_sub_query_label)) },
              singleLine = true,
              colors = textFieldColors,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = seasonText,
              onValueChange = { v -> seasonText = v.filter(Char::isDigit).take(2) },
              label = { Text(stringResource(R.string.player_online_sub_season)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              colors = textFieldColors,
              modifier = Modifier.width(52.dp),
            )
            OutlinedTextField(
              value = episodeText,
              onValueChange = { v -> episodeText = v.filter(Char::isDigit).take(3) },
              label = { Text(stringResource(R.string.player_online_sub_episode)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              colors = textFieldColors,
              modifier = Modifier.width(56.dp),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OpenSubtitlesClient.SUPPORTED_LANGUAGES.forEach { code ->
              val label = if (code == "all") allLangLabel else code.uppercase(Locale.US)
              FilterChip(
                selected = selectedLang == code,
                onClick = {
                  selectedLang = code
                  onSaveLanguage(code)
                },
                label = { Text(label) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    labelColor = Color.White,
                    selectedLabelColor = Color.White,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                  ),
              )
            }
          }

          Button(
            onClick = { runSearch() },
            enabled = !isSearching && query.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (isSearching) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              Spacer(modifier = Modifier.width(8.dp))
            } else {
              Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text(stringResource(R.string.player_online_sub_search_action))
          }

          errorText?.let { err ->
            Text(
              text = err,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }

        if (results.isNotEmpty()) {
          HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
          LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(results, key = { it.fileId }) { item ->
              val isDownloading = downloadingFileId == item.fileId
              val metaParts =
                buildList {
                  add(item.language.uppercase(Locale.US))
                  add("↓ ${item.downloadCount}")
                  item.fps?.let { add(String.format(Locale.US, "%.2f fps", it)) }
                  if (item.hearingImpaired) add("HI")
                  if (item.machineTranslated) add("MT")
                }
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = item.release,
                  color = Color.White,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = metaParts.joinToString(" • "),
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  if (isDownloading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  } else {
                    OutlinedButton(
                      onClick = { downloadAndApply(item, asDual = false) },
                      enabled = downloadingFileId == null,
                    ) {
                      Text(stringResource(R.string.player_online_sub_use_primary), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                      onClick = { downloadAndApply(item, asDual = true) },
                      enabled = downloadingFileId == null,
                    ) {
                      Text(stringResource(R.string.player_online_sub_use_dual), color = Color(0xFFFFF4C4), style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
              HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            }
          }
        } else if (hasSearched && !isSearching && errorText == null) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.player_online_sub_empty),
            color = Color.White.copy(alpha = 0.68f),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
      }
    }
  }
}

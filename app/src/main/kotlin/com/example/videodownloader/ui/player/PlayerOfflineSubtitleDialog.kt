package com.example.videodownloader.ui.player

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun PlayerOfflineSubtitleDialog(
  contentUri: String,
  videoFileName: String,
  onApplyPrimary: (Uri, String) -> Unit,
  onApplyDual: (Uri, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var selectedPreset by remember { mutableStateOf(WhisperModelPreset.BASE_Q5) }
  var modelRefreshTick by remember { mutableIntStateOf(0) }
  var downloadingPreset by remember { mutableStateOf<WhisperModelPreset?>(null) }
  var downloadPercent by remember { mutableFloatStateOf(0f) }
  var downloadBytesLabel by remember { mutableStateOf("") }

  var selectedLanguage by remember { mutableStateOf("auto") }
  var translateToEnglish by remember { mutableStateOf(false) }
  var attachAsDual by remember { mutableStateOf(false) }

  var isGenerating by remember { mutableStateOf(false) }
  var stage by remember { mutableStateOf<OfflineSubStage?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val autoLabel = stringResource(R.string.lang_pref_auto)
  val doneFmt = stringResource(R.string.player_offline_sub_done)
  val missingModelMsg = stringResource(R.string.player_offline_sub_model_missing)
  val errFmt = stringResource(R.string.player_offline_sub_err)

  val modelReady = remember(selectedPreset, modelRefreshTick) {
    WhisperModelManager.isDownloaded(context, selectedPreset)
  }

  fun startModelDownload(preset: WhisperModelPreset) {
    if (downloadingPreset != null || isGenerating) return
    scope.launch {
      downloadingPreset = preset
      downloadPercent = 0f
      downloadBytesLabel = ""
      errorText = null
      val res =
        WhisperModelManager.downloadModel(context, preset) { pct, label ->
          downloadPercent = pct
          downloadBytesLabel = label
        }
      downloadingPreset = null
      modelRefreshTick++
      res.onFailure { err ->
        errorText = String.format(errFmt, err.message ?: err.javaClass.simpleName)
      }
    }
  }

  fun startGeneration() {
    if (isGenerating || downloadingPreset != null) return
    if (!WhisperModelManager.isDownloaded(context, selectedPreset)) {
      errorText = missingModelMsg
      return
    }
    scope.launch {
      isGenerating = true
      errorText = null
      val result =
        OfflineSubtitleGenerator.generateSrtForVideo(
          context = context,
          contentUri = contentUri,
          videoFileName = videoFileName,
          preset = selectedPreset,
          language = selectedLanguage,
          translateToEnglish = translateToEnglish,
          onStage = { nextStage -> stage = nextStage },
        )
      isGenerating = false
      stage = null
      when (result) {
        is OfflineSubResult.Success -> {
          if (attachAsDual) {
            onApplyDual(result.uri, result.displayName)
          } else {
            onApplyPrimary(result.uri, result.displayName)
          }
          val sec = (result.elapsedMs / 1000L).coerceAtLeast(1L)
          Toast.makeText(context, String.format(doneFmt, result.segmentCount, sec), Toast.LENGTH_LONG).show()
          onDismiss()
        }
        OfflineSubResult.ModelMissing -> errorText = missingModelMsg
        is OfflineSubResult.Error -> errorText = String.format(errFmt, result.message)
      }
    }
  }

  Dialog(
    onDismissRequest = { if (!isGenerating) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 600.dp),
    ) {
      Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.player_offline_sub_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, enabled = !isGenerating, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
          }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.player_offline_sub_hint),
            color = Color.White.copy(alpha = 0.68f),
            style = MaterialTheme.typography.bodySmall,
          )

          // Optional Whisper model cards
          WhisperModelPreset.entries.forEach { preset ->
            val isSelected = selectedPreset == preset
            val isReady = remember(preset, modelRefreshTick) { WhisperModelManager.isDownloaded(context, preset) }
            val isDl = downloadingPreset == preset
            val labelRes =
              when (preset) {
                WhisperModelPreset.TINY_Q5 -> R.string.player_offline_sub_model_tiny
                WhisperModelPreset.BASE_Q5 -> R.string.player_offline_sub_model_base
                WhisperModelPreset.SMALL_Q5 -> R.string.player_offline_sub_model_small
              }
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                  )
                  .clickable(enabled = !isGenerating) { selectedPreset = preset }
                  .padding(horizontal = 12.dp, vertical = 9.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                  contentDescription = null,
                  tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.5f),
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(labelRes),
                  color = Color.White,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                  modifier = Modifier.weight(1f),
                )
                when {
                  isDl -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  isReady -> {
                    IconButton(
                      onClick = {
                        WhisperModelManager.deleteModel(context, preset)
                        modelRefreshTick++
                      },
                      enabled = !isGenerating,
                      modifier = Modifier.size(28.dp),
                    ) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.player_offline_sub_delete_model),
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(17.dp),
                      )
                    }
                  }
                  else -> {
                    OutlinedButton(
                      onClick = { startModelDownload(preset) },
                      enabled = downloadingPreset == null && !isGenerating,
                    ) {
                      Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(stringResource(R.string.player_offline_sub_download_model), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
              if (isDl) {
                if (downloadPercent >= 0f) {
                  LinearProgressIndicator(progress = { (downloadPercent / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                } else {
                  LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (downloadBytesLabel.isNotBlank()) {
                  Text(
                    text = downloadBytesLabel,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelSmall,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            WhisperSrtFormatter.SUPPORTED_SPEECH_LANGUAGES.forEach { code ->
              val label = if (code == "auto") autoLabel else code.uppercase(Locale.US)
              FilterChip(
                selected = selectedLanguage == code,
                enabled = !isGenerating,
                onClick = { selectedLanguage = code },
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

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.player_offline_sub_translate_en),
              color = Color.White.copy(alpha = 0.9f),
              style = MaterialTheme.typography.bodySmall,
            )
            Switch(
              checked = translateToEnglish,
              enabled = !isGenerating,
              onCheckedChange = { translateToEnglish = it },
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = !attachAsDual,
              enabled = !isGenerating,
              onClick = { attachAsDual = false },
              label = { Text(stringResource(R.string.player_offline_sub_target_primary)) },
              colors =
                FilterChipDefaults.filterChipColors(
                  labelColor = Color.White,
                  selectedLabelColor = Color.White,
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                ),
            )
            FilterChip(
              selected = attachAsDual,
              enabled = !isGenerating,
              onClick = { attachAsDual = true },
              label = { Text(stringResource(R.string.player_offline_sub_target_dual)) },
              colors =
                FilterChipDefaults.filterChipColors(
                  labelColor = Color.White,
                  selectedLabelColor = Color.White,
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                ),
            )
          }

          if (isGenerating && stage != null) {
            val stageRes =
              when (stage!!) {
                OfflineSubStage.EXTRACTING_AUDIO -> R.string.player_offline_sub_stage_extract
                OfflineSubStage.LOADING_MODEL -> R.string.player_offline_sub_stage_load
                OfflineSubStage.TRANSCRIBING -> R.string.player_offline_sub_stage_transcribe
              }
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
              text = stringResource(stageRes),
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.labelMedium,
            )
          }

          errorText?.let { err ->
            Text(
              text = err,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }

          Button(
            onClick = { startGeneration() },
            enabled = modelReady && !isGenerating && downloadingPreset == null,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (isGenerating) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.player_offline_sub_generate))
          }
        }
      }
    }
  }
}

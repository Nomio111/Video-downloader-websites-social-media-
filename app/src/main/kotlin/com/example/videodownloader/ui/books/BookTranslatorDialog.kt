package com.example.videodownloader.ui.books

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.videodownloader.R
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun BookTranslatorDialog(
  initialText: String,
  pageBitmap: Bitmap? = null,
  initialSourceLang: String,
  initialTargetLang: String,
  initialOfflineMode: Boolean = true,
  initialOcrScript: OcrScript = OcrScript.JAPANESE,
  onSaveLanguages: (String, String) -> Unit,
  onSaveOfflineMode: (Boolean) -> Unit = {},
  onSaveOcrScript: (OcrScript) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var sourceText by remember(initialText) { mutableStateOf(initialText.trim().take(BookTranslatorHelper.MAX_TOTAL_CHARS)) }
  var sourceLang by remember { mutableStateOf(initialSourceLang.ifBlank { "auto" }) }
  var targetLang by remember { mutableStateOf(initialTargetLang.ifBlank { "ru" }) }
  var offlineMode by remember { mutableStateOf(initialOfflineMode) }
  var ocrScript by remember { mutableStateOf(initialOcrScript) }
  var translatedText by remember { mutableStateOf<String?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isTranslating by remember { mutableStateOf(false) }
  var isScanningOcr by remember { mutableStateOf(false) }

  val autoLabel = stringResource(R.string.lang_pref_auto)
  val copiedMsg = stringResource(R.string.reader_translate_copied)
  val rateErrMsg = stringResource(R.string.reader_translate_rate_limit)
  val errFmt = stringResource(R.string.reader_translate_error)
  val ocrEmptyMsg = stringResource(R.string.reader_ocr_empty)
  val ocrErrFmt = stringResource(R.string.reader_ocr_error)

  fun runOcr() {
    val bmp = pageBitmap ?: return
    if (isScanningOcr) return
    if (bmp.isRecycled) {
      errorText = String.format(ocrErrFmt, "Page image unavailable")
      return
    }
    onSaveOcrScript(ocrScript)
    scope.launch {
      isScanningOcr = true
      errorText = null
      try {
        val res = MlKitReaderHelper.recognizeText(bmp, ocrScript)
        res.fold(
          onSuccess = { text ->
            if (text.isBlank()) {
              errorText = ocrEmptyMsg
            } else {
              sourceText = text.take(BookTranslatorHelper.MAX_TOTAL_CHARS)
              translatedText = null
            }
          },
          onFailure = { err ->
            errorText = String.format(ocrErrFmt, err.message ?: err.javaClass.simpleName)
          },
        )
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (t: Throwable) {
        errorText = String.format(ocrErrFmt, t.message ?: t.javaClass.simpleName)
      } finally {
        isScanningOcr = false
      }
    }
  }

  fun runTranslate() {
    if (isTranslating || sourceText.isBlank()) return
    onSaveLanguages(sourceLang, targetLang)
    onSaveOfflineMode(offlineMode)
    scope.launch {
      isTranslating = true
      errorText = null
      val outcome =
        if (offlineMode) {
          MlKitReaderHelper.translateOffline(sourceText, sourceLang, targetLang)
        } else {
          BookTranslatorClient.translate(sourceText, sourceLang, targetLang)
        }
      isTranslating = false
      when (outcome) {
        is BookTranslationOutcome.Success -> translatedText = outcome.translatedText
        BookTranslationOutcome.EmptyInput -> Unit
        BookTranslationOutcome.RateLimited -> errorText = rateErrMsg
        is BookTranslationOutcome.Error -> errorText = String.format(errFmt, outcome.message)
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color(0xFF211B2B),
      shape = RoundedCornerShape(22.dp),
      modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 600.dp),
    ) {
      Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.Translate, contentDescription = null, tint = Color(0xFFFFB4CC), modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.reader_translate_title),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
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
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Offline ML Kit vs Online toggle
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = offlineMode,
              onClick = {
                offlineMode = true
                onSaveOfflineMode(true)
              },
              label = { Text(stringResource(R.string.reader_translate_mode_offline)) },
              colors =
                FilterChipDefaults.filterChipColors(
                  labelColor = Color.White,
                  selectedLabelColor = Color.White,
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                ),
            )
            FilterChip(
              selected = !offlineMode,
              onClick = {
                offlineMode = false
                onSaveOfflineMode(false)
              },
              label = { Text(stringResource(R.string.reader_translate_mode_online)) },
              colors =
                FilterChipDefaults.filterChipColors(
                  labelColor = Color.White,
                  selectedLabelColor = Color.White,
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                ),
            )
          }
          if (offlineMode) {
            Text(
              text = stringResource(R.string.reader_translate_offline_hint),
              color = Color.White.copy(alpha = 0.6f),
              style = MaterialTheme.typography.labelSmall,
            )
          }

          // Manga / PDF OCR controls when viewing a fixed-layout page bitmap
          if (pageBitmap != null && !pageBitmap.isRecycled) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(
                OcrScript.LATIN to R.string.reader_ocr_script_latin,
                OcrScript.JAPANESE to R.string.reader_ocr_script_ja,
                OcrScript.KOREAN to R.string.reader_ocr_script_ko,
                OcrScript.CHINESE to R.string.reader_ocr_script_zh,
              ).forEach { (script, labelRes) ->
                FilterChip(
                  selected = ocrScript == script,
                  onClick = {
                    ocrScript = script
                    onSaveOcrScript(script)
                  },
                  label = { Text(stringResource(labelRes)) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      labelColor = Color.White,
                      selectedLabelColor = Color.White,
                      selectedContainerColor = Color(0x88FFB4CC),
                    ),
                )
              }
            }
            OutlinedButton(
              onClick = { runOcr() },
              enabled = !isScanningOcr,
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (isScanningOcr) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
              } else {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color(0xFFFFB4CC), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(stringResource(R.string.reader_ocr_button), color = Color.White)
            }
          }

          Text(
            text = stringResource(R.string.reader_translate_from),
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelSmall,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            BookTranslatorHelper.SOURCE_LANGUAGES.forEach { code ->
              val label = if (code == "auto") autoLabel else code.uppercase(Locale.US)
              FilterChip(
                selected = sourceLang == code,
                onClick = {
                  sourceLang = code
                  onSaveLanguages(sourceLang, targetLang)
                },
                label = { Text(label) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    labelColor = Color.White,
                    selectedLabelColor = Color.White,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                  ),
              )
            }
          }

          Text(
            text = stringResource(R.string.reader_translate_to),
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelSmall,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            BookTranslatorHelper.TARGET_LANGUAGES.forEach { code ->
              FilterChip(
                selected = targetLang == code,
                onClick = {
                  targetLang = code
                  onSaveLanguages(sourceLang, targetLang)
                },
                label = { Text(code.uppercase(Locale.US)) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    labelColor = Color.White,
                    selectedLabelColor = Color.White,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                  ),
              )
            }
          }

          OutlinedTextField(
            value = sourceText,
            onValueChange = { sourceText = it.take(BookTranslatorHelper.MAX_TOTAL_CHARS) },
            label = { Text(stringResource(R.string.reader_translate_input_hint)) },
            minLines = 3,
            maxLines = 6,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFFFFB4CC),
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                focusedLabelColor = Color(0xFFFFB4CC),
                unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                cursorColor = Color(0xFFFFB4CC),
              ),
            modifier = Modifier.fillMaxWidth(),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = { runTranslate() },
              enabled = !isTranslating && sourceText.isNotBlank(),
              modifier = Modifier.weight(1f),
            ) {
              if (isTranslating) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
              } else {
                Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
              }
              Text(stringResource(R.string.reader_translate_action))
            }
            OutlinedButton(
              onClick = { BookTranslatorClient.openSystemTranslator(context, sourceText) },
              enabled = sourceText.isNotBlank(),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
          }

          errorText?.let { err ->
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }

          translatedText?.let { result ->
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color.White.copy(alpha = 0.08f))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = result,
                color = Color(0xFFFFF4FA),
                style = MaterialTheme.typography.bodyMedium,
              )
              OutlinedButton(
                onClick = {
                  val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cb?.setPrimaryClip(ClipData.newPlainText("Translation", result))
                  Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.align(Alignment.End),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.player_tv_cast_copy_link), color = Color.White)
              }
            }
          }
        }
      }
    }
  }
}

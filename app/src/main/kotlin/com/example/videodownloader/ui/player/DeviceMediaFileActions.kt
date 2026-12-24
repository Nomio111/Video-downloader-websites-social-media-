package com.example.videodownloader.ui.player

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.videodownloader.R
import com.example.videodownloader.data.formatFileSize
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface MediaFileOpResult {
  data object Success : MediaFileOpResult
  data class NeedsConsent(val intentSender: IntentSender) : MediaFileOpResult
  data object Failed : MediaFileOpResult
}

object DeviceMediaFileHelper {
  private val ILLEGAL_NAME_CHARS = Regex("""[/\\:*?"<>|\u0000-\u001F]""")
  private val KNOWN_MEDIA_EXTENSIONS =
    setOf(
      "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "flv", "ts",
      "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav",
      "gif", "webp", "png", "jpg", "jpeg",
    )

  /**
   * Sanitizes a user-entered filename while preserving the original extension if omitted.
   * Dots inside movie/show titles (e.g. "Spider-Man.2") do NOT suppress appending the extension.
   * Returns null when the result is empty or identical to [currentName].
   */
  fun sanitizeRenamedFileName(currentName: String, rawNewName: String): String? {
    val cleanedInput =
      rawNewName
        .replace(ILLEGAL_NAME_CHARS, "")
        .trim()
        .trim('.')
        .trim()
    if (cleanedInput.isEmpty()) return null
    val curTrim = currentName.trim()
    val curExt =
      curTrim.substringAfterLast('.', missingDelimiterValue = "")
        .takeIf { it.isNotEmpty() && it.length <= 10 && !it.contains(' ') }
    val enteredExt =
      cleanedInput.substringAfterLast('.', missingDelimiterValue = "")
        .lowercase()
        .takeIf { cleanedInput.contains('.') && it.isNotEmpty() && it.length <= 10 && !it.contains(' ') }
    val hasKnownMediaExt =
      enteredExt != null &&
        (enteredExt in KNOWN_MEDIA_EXTENSIONS || (curExt != null && enteredExt.equals(curExt, ignoreCase = true)))
    val finalName =
      if (curExt != null && !hasKnownMediaExt) {
        "$cleanedInput.$curExt"
      } else {
        cleanedInput
      }
    if (finalName.equals(curTrim, ignoreCase = false)) return null
    return finalName
  }

  fun baseNameWithoutExtension(fileName: String): String {
    val idx = fileName.lastIndexOf('.')
    return if (idx > 0 && fileName.length - idx <= 11) fileName.substring(0, idx) else fileName
  }
}

object DeviceMediaFileActions {
  suspend fun deleteMediaFile(context: Context, item: DeviceMediaItem): MediaFileOpResult =
    withContext(Dispatchers.IO) {
      val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull() ?: return@withContext MediaFileOpResult.Failed
      if (uri.scheme.equals("file", ignoreCase = true)) {
        val path = uri.path ?: return@withContext MediaFileOpResult.Failed
        val deleted = runCatching { File(path).delete() }.getOrDefault(false)
        return@withContext if (deleted) MediaFileOpResult.Success else MediaFileOpResult.Failed
      }
      val isMediaStore = uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)
      try {
        val rows = context.contentResolver.delete(uri, null, null)
        if (rows > 0) return@withContext MediaFileOpResult.Success
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
          return@withContext MediaFileOpResult.NeedsConsent(pi.intentSender)
        }
        MediaFileOpResult.Failed
      } catch (rse: RecoverableSecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
          MediaFileOpResult.NeedsConsent(pi.intentSender)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          MediaFileOpResult.NeedsConsent(rse.userAction.actionIntent.intentSender)
        } else {
          MediaFileOpResult.Failed
        }
      } catch (_: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
          MediaFileOpResult.NeedsConsent(pi.intentSender)
        } else {
          MediaFileOpResult.Failed
        }
      } catch (_: Throwable) {
        MediaFileOpResult.Failed
      }
    }

  suspend fun renameMediaFile(
    context: Context,
    item: DeviceMediaItem,
    newFileName: String,
    skipConsentCheck: Boolean = false,
  ): MediaFileOpResult =
    withContext(Dispatchers.IO) {
      val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull() ?: return@withContext MediaFileOpResult.Failed
      if (uri.scheme.equals("file", ignoreCase = true)) {
        val path = uri.path ?: return@withContext MediaFileOpResult.Failed
        val src = File(path)
        val dst = File(src.parentFile ?: return@withContext MediaFileOpResult.Failed, newFileName)
        val isCaseOnlyRename = src.name.equals(newFileName, ignoreCase = true) && src.name != newFileName
        if (dst.exists() && !isCaseOnlyRename) return@withContext MediaFileOpResult.Failed
        val ok = runCatching { src.renameTo(dst) }.getOrDefault(false)
        return@withContext if (ok) MediaFileOpResult.Success else MediaFileOpResult.Failed
      }
      val isMediaStore = uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)
      val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newFileName) }
      try {
        val rows = context.contentResolver.update(uri, values, null, null)
        if (rows > 0) return@withContext MediaFileOpResult.Success
        if (!skipConsentCheck && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
          return@withContext MediaFileOpResult.NeedsConsent(pi.intentSender)
        }
        MediaFileOpResult.Failed
      } catch (rse: RecoverableSecurityException) {
        if (!skipConsentCheck && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
          MediaFileOpResult.NeedsConsent(pi.intentSender)
        } else if (!skipConsentCheck && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          MediaFileOpResult.NeedsConsent(rse.userAction.actionIntent.intentSender)
        } else {
          MediaFileOpResult.Failed
        }
      } catch (_: SecurityException) {
        if (!skipConsentCheck && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isMediaStore) {
          val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
          MediaFileOpResult.NeedsConsent(pi.intentSender)
        } else {
          MediaFileOpResult.Failed
        }
      } catch (_: Throwable) {
        MediaFileOpResult.Failed
      }
    }

  suspend fun probeVideoResolution(context: Context, contentUri: String): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, Uri.parse(contentUri))
          val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
          val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
          if (w > 0 && h > 0) "${w} × ${h}" else null
        } finally {
          runCatching { retriever.release() }
        }
      }.getOrNull()
    }
}

@Composable
internal fun MediaFileDeleteConfirmDialog(
  item: DeviceMediaItem,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_delete_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.player_hub_delete_body, item.title),
          maxLines = 4,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.sizeBytes > 0L) {
          Text(
            text = formatFileSize(item.sizeBytes),
            color = HubMuted,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(containerColor = HubNewRed, contentColor = Color.White),
      ) {
        Text(stringResource(R.string.action_delete))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = HubMuted)
      }
    },
  )
}

@Composable
internal fun MediaFileRenameDialog(
  item: DeviceMediaItem,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(item.contentUri) { mutableStateOf(DeviceMediaFileHelper.baseNameWithoutExtension(item.title)) }
  val resolved = DeviceMediaFileHelper.sanitizeRenamedFileName(item.title, text)
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_rename)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          singleLine = true,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedBorderColor = HubGreen,
              unfocusedBorderColor = HubChipBg,
              cursorColor = HubGreen,
            ),
          placeholder = { Text(stringResource(R.string.player_hub_rename_hint), color = HubMuted) },
          modifier = Modifier.fillMaxWidth(),
        )
        if (resolved != null) {
          Text(
            text = resolved,
            color = HubMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = resolved != null,
        onClick = { if (resolved != null) onConfirm(resolved) },
        colors = ButtonDefaults.buttonColors(containerColor = HubGreen, contentColor = Color.Black),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = HubMuted)
      }
    },
  )
}

@Composable
internal fun MediaFileInfoDialog(
  item: DeviceMediaItem,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var resolution by remember(item.contentUri) { mutableStateOf<String?>(null) }
  LaunchedEffect(item.contentUri, item.isAudio) {
    if (!item.isAudio) {
      resolution = DeviceMediaFileActions.probeVideoResolution(context, item.contentUri)
    }
  }
  val dateStr =
    remember(item.dateAddedMs) {
      if (item.dateAddedMs > 0L) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.dateAddedMs))
      } else {
        null
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = HubBarBg,
    titleContentColor = Color.White,
    textContentColor = Color(0xFFD1D5DB),
    title = { Text(stringResource(R.string.player_hub_info_title)) },
    text = {
      SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          InfoRow(stringResource(R.string.player_hub_info_name), item.title)
          if (item.folderName.isNotBlank()) {
            InfoRow(stringResource(R.string.player_hub_info_folder), item.folderName)
          }
          if (item.sizeBytes > 0L) {
            InfoRow(stringResource(R.string.player_hub_info_size), formatFileSize(item.sizeBytes))
          }
          if (item.durationMs > 0L) {
            InfoRow(stringResource(R.string.player_hub_info_duration), PlayerFormatHelper.formatPlayerTimeMs(item.durationMs))
          }
          if (!resolution.isNullOrBlank()) {
            InfoRow(stringResource(R.string.player_hub_info_resolution), resolution!!)
          }
          InfoRow(stringResource(R.string.player_hub_info_format), item.mimeType)
          if (dateStr != null) {
            InfoRow(stringResource(R.string.player_hub_info_date), dateStr)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close), color = HubGreen)
      }
    },
  )
}

@Composable
private fun InfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(text = label, color = HubMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.38f))
    Text(text = value, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(0.62f))
  }
}

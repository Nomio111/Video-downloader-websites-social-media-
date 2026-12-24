package com.example.videodownloader.ui.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.videodownloader.R
import com.example.videodownloader.data.DownloadPathHelper
import com.example.videodownloader.data.DownloadTimeRange
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Preset fractional subtitle font sizes for Media3 SubtitleView. */
enum class SubtitleFontSize(val code: Int, val fractionalSize: Float) {
  SMALL(0, 0.042f),
  NORMAL(1, 0.0533f),
  LARGE(2, 0.068f),
  EXTRA_LARGE(3, 0.085f);

  companion object {
    fun fromCode(code: Int): SubtitleFontSize = entries.firstOrNull { it.code == code } ?: NORMAL
  }
}

data class ExternalSubtitleTrack(
  val uri: Uri,
  val displayName: String,
  val mimeType: String,
)

/** Pure Kotlin helpers for external subtitle files (.srt / .vtt / .ass / .ssa). */
object ExternalSubtitleHelper {
  const val MIME_SUBRIP = "application/x-subrip"
  const val MIME_VTT = "text/vtt"
  const val MIME_SSA = "text/x-ssa"
  const val MIME_TTML = "application/ttml+xml"

  fun resolveMimeType(fileNameOrUri: String?): String {
    val ext = ExternalMediaHelper.extractExtension(fileNameOrUri)
    return when (ext) {
      "vtt" -> MIME_VTT
      "ass", "ssa" -> MIME_SSA
      "ttml", "dfxp", "xml" -> MIME_TTML
      else -> MIME_SUBRIP
    }
  }

  fun isSubtitleFileName(fileNameOrUri: String?): Boolean {
    val ext = ExternalMediaHelper.extractExtension(fileNameOrUri) ?: return false
    return ext in setOf("srt", "vtt", "ass", "ssa", "ttml", "sub")
  }

  fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
    var queried: String? = null
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0 && !cursor.isNull(idx)) queried = cursor.getString(idx)
        }
      }
    }
    return ExternalMediaHelper.buildDisplayName(queried, uri.lastPathSegment, fallback)
  }
}

/** Pure Kotlin helper for validating A→B player cut intervals. */
object AbRangeHelper {
  fun buildTimeRange(startMs: Long?, endMs: Long?, durationMs: Long): DownloadTimeRange? {
    val a = startMs?.coerceAtLeast(0L) ?: return null
    val b = endMs?.coerceAtLeast(0L) ?: return null
    val maxMs = if (durationMs > 0L) durationMs else Long.MAX_VALUE
    val lowMs = minOf(a, b).coerceIn(0L, maxMs)
    val highMs = maxOf(a, b).coerceIn(0L, maxMs)
    if (highMs - lowMs < 1_000L) return null
    val startSec = lowMs / 1000L
    val endSec = (highMs / 1000L).coerceAtLeast(startSec + 1L)
    if (endSec <= startSec) return null
    return DownloadTimeRange(startSeconds = startSec, endSeconds = endSec)
  }

  fun formatMark(ms: Long?): String =
    if (ms == null) "--:--" else PlayerFormatHelper.formatPlayerTimeMs(ms)
}

/** Saves a single video frame at [positionMs] into Pictures/VideoDownloader as PNG. */
object PlayerScreenshotHelper {
  suspend fun captureAndSaveFrame(
    context: Context,
    contentUri: String,
    positionMs: Long,
    sourceFileName: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val retriever = MediaMetadataRetriever()
        val bitmap: Bitmap =
          try {
            retriever.setDataSource(context, Uri.parse(contentUri))
            val timeUs = positionMs.coerceAtLeast(0L) * 1000L
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
              ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
              ?: throw IllegalStateException("Could not decode video frame")
          } finally {
            runCatching { retriever.release() }
          }

        try {
          val rawBase = sourceFileName.substringBeforeLast('.', sourceFileName)
          val safeBase = DownloadPathHelper.sanitizeFileNameBase(rawBase) ?: "frame"
          val sec = (positionMs.coerceAtLeast(0L) / 1000L)
          val timeTag = String.format(Locale.US, "%02dm%02ds", sec / 60L, sec % 60L)
          val outName = "${safeBase}_${timeTag}_${System.currentTimeMillis() % 10000}.png"

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values =
              ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, outName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VideoDownloader")
                put(MediaStore.Images.Media.IS_PENDING, 1)
              }
            val uri =
              context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            try {
              context.contentResolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                  throw IllegalStateException("PNG compression failed")
                }
              } ?: throw IllegalStateException("Could not open output stream")
              values.clear()
              values.put(MediaStore.Images.Media.IS_PENDING, 0)
              context.contentResolver.update(uri, values, null, null)
            } catch (t: Throwable) {
              runCatching { context.contentResolver.delete(uri, null, null) }
              throw t
            }
          } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "VideoDownloader")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, outName)
            FileOutputStream(outFile).use { out ->
              if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IllegalStateException("PNG compression failed")
              }
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/png"), null)
          }
          outName
        } finally {
          if (!bitmap.isRecycled) bitmap.recycle()
        }
      }
    }
}

@Composable
internal fun PlayerAbCutDialog(
  currentPositionMs: Long,
  durationMs: Long,
  markAMs: Long?,
  markBMs: Long?,
  abLoopEnabled: Boolean = false,
  onToggleAbLoop: () -> Unit = {},
  onSetMarkA: (Long) -> Unit,
  onSetMarkB: (Long) -> Unit,
  onClearMarks: () -> Unit,
  onCutClip: (DownloadTimeRange) -> Unit,
  onCutGif: (DownloadTimeRange) -> Unit,
  onDismiss: () -> Unit,
) {
  val validRange = AbRangeHelper.buildTimeRange(markAMs, markBMs, durationMs)
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = Color(0xFF1A1C20),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.player_ab_cut_title),
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = stringResource(
            R.string.player_ab_current_pos,
            PlayerFormatHelper.formatPlayerTimeMs(currentPositionMs),
          ),
          color = Color.White.copy(alpha = 0.72f),
          style = MaterialTheme.typography.bodySmall,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { onSetMarkA(currentPositionMs) },
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = "A: ${AbRangeHelper.formatMark(markAMs)}",
              color = if (markAMs != null) MaterialTheme.colorScheme.primary else Color.White,
              maxLines = 1,
            )
          }
          OutlinedButton(
            onClick = { onSetMarkB(currentPositionMs) },
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = "B: ${AbRangeHelper.formatMark(markBMs)}",
              color = if (markBMs != null) MaterialTheme.colorScheme.primary else Color.White,
              maxLines = 1,
            )
          }
        }
        if (validRange == null) {
          Text(
            text = stringResource(R.string.player_ab_hint),
            color = Color.White.copy(alpha = 0.65f),
            style = MaterialTheme.typography.bodySmall,
          )
        } else {
          OutlinedButton(
            onClick = onToggleAbLoop,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                stringResource(
                  if (abLoopEnabled) R.string.player_ab_loop_on else R.string.player_ab_loop_off,
                ),
              color = if (abLoopEnabled) MaterialTheme.colorScheme.primary else Color.White,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                onCutClip(validRange)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.player_ab_export_mp4), maxLines = 1)
            }
            OutlinedButton(
              onClick = {
                onCutGif(validRange)
                onDismiss()
              },
              modifier = Modifier.weight(1f),
            ) {
              Text(stringResource(R.string.player_ab_export_gif), color = Color.White, maxLines = 1)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
        ) {
          if (markAMs != null || markBMs != null) {
            TextButton(onClick = onClearMarks) {
              Text(stringResource(R.string.player_ab_clear), color = Color.White.copy(alpha = 0.75f))
            }
          }
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

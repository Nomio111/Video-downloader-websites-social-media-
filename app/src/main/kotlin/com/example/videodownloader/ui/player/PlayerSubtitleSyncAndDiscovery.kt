package com.example.videodownloader.ui.player

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure Kotlin helper that shifts SRT/VTT cue timestamps by [offsetMs] so external subtitle
 * sync works natively in ExoPlayer without custom renderers.
 */
object SubtitleOffsetRewriter {
  private val TIMESTAMP_REGEX =
    Regex("""(\d{1,2}):(\d{2}):(\d{2})([,.])(\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})([,.])(\d{3})""")
  private val SHORT_VTT_REGEX =
    Regex("""(?<!\d:)(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(\d{2}):(\d{2})\.(\d{3})""")

  fun shiftTimestamps(content: String, offsetMs: Long): String {
    if (offsetMs == 0L) return content
    var out =
      TIMESTAMP_REGEX.replace(content) { m ->
        val startMs = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[5])
        val endMs = toMs(m.groupValues[6], m.groupValues[7], m.groupValues[8], m.groupValues[10])
        val sepStart = m.groupValues[4]
        val sepEnd = m.groupValues[9]
        "${formatMs(startMs + offsetMs, sepStart)} --> ${formatMs(endMs + offsetMs, sepEnd)}"
      }
    out =
      SHORT_VTT_REGEX.replace(out) { m ->
        val startMs = toMs("00", m.groupValues[1], m.groupValues[2], m.groupValues[3])
        val endMs = toMs("00", m.groupValues[4], m.groupValues[5], m.groupValues[6])
        "${formatMs(startMs + offsetMs, ".")} --> ${formatMs(endMs + offsetMs, ".")}"
      }
    return out
  }

  private fun toMs(h: String, m: String, s: String, ms: String): Long =
    (h.toLongOrNull() ?: 0L) * 3_600_000L +
      (m.toLongOrNull() ?: 0L) * 60_000L +
      (s.toLongOrNull() ?: 0L) * 1_000L +
      (ms.toLongOrNull() ?: 0L)

  private fun formatMs(rawMs: Long, sep: String): String {
    val safe = rawMs.coerceAtLeast(0L)
    val h = safe / 3_600_000L
    val m = (safe % 3_600_000L) / 60_000L
    val s = (safe % 60_000L) / 1_000L
    val ms = safe % 1_000L
    return String.format(Locale.US, "%02d:%02d:%02d%s%03d", h, m, s, sep, ms)
  }

  fun formatOffsetLabel(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    return when {
      offsetMs == 0L -> "0.0 s"
      offsetMs > 0L -> String.format(Locale.US, "+%.1f s", sec)
      else -> String.format(Locale.US, "%.1f s", sec)
    }
  }
}

object AdjacentSubtitleFinder {
  private val CANDIDATE_EXTS = listOf("srt", "vtt", "ass", "ssa")

  private const val SUB_SYNC_DIR = "sub_sync"
  private const val MAX_CACHED_SUB_FILES = 12
  private const val MAX_CACHED_SUB_AGE_MS = 24L * 60L * 60L * 1000L

  internal fun buildShiftedSubtitleFileName(uriString: String, displayName: String, offsetMs: Long): String {
    val keyHash = "$uriString|$displayName".hashCode().toUInt().toString(16)
    val ext = ExternalMediaHelper.extractExtension(displayName) ?: "srt"
    return "sub_sync_${keyHash}_$offsetMs.$ext"
  }

  /** Removes expired or excess cached shifted subtitle files, always keeping [keepFileName] if set. */
  internal fun cleanupShiftedSubtitleCache(
    cacheDir: File,
    keepFileName: String? = null,
    nowMs: Long = System.currentTimeMillis(),
    maxFiles: Int = MAX_CACHED_SUB_FILES,
    maxAgeMs: Long = MAX_CACHED_SUB_AGE_MS,
  ) {
    val syncDir = File(cacheDir, SUB_SYNC_DIR)
    if (!syncDir.isDirectory) return
    val files = syncDir.listFiles()?.filter { it.isFile }.orEmpty()
    val remaining = mutableListOf<File>()
    for (file in files) {
      if (file.name == keepFileName) {
        remaining += file
      } else if (nowMs - file.lastModified() > maxAgeMs) {
        runCatching { file.delete() }
      } else {
        remaining += file
      }
    }
    if (remaining.size > maxFiles) {
      remaining
        .filter { it.name != keepFileName }
        .sortedBy { it.lastModified() }
        .take(remaining.size - maxFiles)
        .forEach { old -> runCatching { old.delete() } }
    }
  }

  /** Writes a shifted copy of [sourceUri] into cacheDir/sub_sync and returns its `file://` Uri. */
  suspend fun createShiftedSubtitleUri(
    context: Context,
    track: ExternalSubtitleTrack,
    offsetMs: Long,
  ): Uri? =
    withContext(Dispatchers.IO) {
      if (offsetMs == 0L) return@withContext track.uri
      runCatching {
        val text =
          context.contentResolver.openInputStream(track.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: return@withContext null
        val shifted = SubtitleOffsetRewriter.shiftTimestamps(text, offsetMs)
        val syncDir = File(context.cacheDir, SUB_SYNC_DIR).apply { mkdirs() }
        val fileName = buildShiftedSubtitleFileName(track.uri.toString(), track.displayName, offsetMs)
        val outFile = File(syncDir, fileName)
        outFile.writeText(shifted, Charsets.UTF_8)
        cleanupShiftedSubtitleCache(context.cacheDir, keepFileName = fileName)
        Uri.fromFile(outFile)
      }.getOrNull()
    }

  /** Finds a sibling `.srt`/`.vtt`/`.ass`/`.ssa` file with the same base name next to a local video. */
  suspend fun findAdjacentSubtitle(
    context: Context,
    contentUri: String,
    videoFileName: String,
  ): ExternalSubtitleTrack? =
    withContext(Dispatchers.IO) {
      val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return@withContext null
      val baseName = DeviceMediaFileHelper.baseNameWithoutExtension(videoFileName).trim()
      if (baseName.isEmpty()) return@withContext null

      // 1. Direct file:// sibling check
      if (uri.scheme.equals("file", ignoreCase = true)) {
        val file = uri.path?.let(::File) ?: return@withContext null
        val parent = file.parentFile ?: return@withContext null
        val videoBase = file.nameWithoutExtension
        for (ext in CANDIDATE_EXTS) {
          val candidate = File(parent, "$videoBase.$ext")
          if (candidate.isFile && candidate.canRead()) {
            return@withContext ExternalSubtitleTrack(
              uri = Uri.fromFile(candidate),
              displayName = candidate.name,
              mimeType = ExternalSubtitleHelper.resolveMimeType(candidate.name),
            )
          }
        }
        return@withContext null
      }

      // 2. MediaStore.Files lookup in the same relative folder (Android 10+)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)) {
        return@withContext runCatching {
          val relPath =
            context.contentResolver.query(
              uri,
              arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
              null,
              null,
              null,
            )?.use { cursor ->
              if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: return@runCatching null

          val filesUri = MediaStore.Files.getContentUri("external")
          val targetNames = CANDIDATE_EXTS.map { "$baseName.$it".lowercase(Locale.US) }.toSet()
          val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
          val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
          context.contentResolver.query(filesUri, projection, selection, arrayOf(relPath), null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
            val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) {
              val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
              if (name != null && name.lowercase(Locale.US) in targetNames && idIdx >= 0) {
                val subId = cursor.getLong(idIdx)
                val subUri = ContentUris.withAppendedId(filesUri, subId)
                return@use ExternalSubtitleTrack(
                  uri = subUri,
                  displayName = name,
                  mimeType = ExternalSubtitleHelper.resolveMimeType(name),
                )
              }
            }
            null
          }
        }.getOrNull()
      }
      null
    }
}

package com.example.videodownloader.ui.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.videodownloader.data.DownloadedItem
import java.util.Locale

data class IncomingExternalMedia(
  val uri: Uri,
  val mimeType: String? = null,
)

/** Pure Kotlin helpers for resolving external video/audio URIs without Android deps. */
object ExternalMediaHelper {
  const val EXTERNAL_ID_PREFIX = "external:"

  private val videoExtensions =
    mapOf(
      "mp4" to "video/mp4",
      "m4v" to "video/mp4",
      "mkv" to "video/x-matroska",
      "webm" to "video/webm",
      "mov" to "video/quicktime",
      "avi" to "video/x-msvideo",
      "3gp" to "video/3gpp",
      "flv" to "video/x-flv",
      "ts" to "video/mp2t",
      "wmv" to "video/x-ms-wmv",
    )

  private val audioExtensions =
    mapOf(
      "mp3" to "audio/mpeg",
      "m4a" to "audio/mp4",
      "m4b" to "audio/mp4",
      "aac" to "audio/aac",
      "ogg" to "audio/ogg",
      "oga" to "audio/ogg",
      "opus" to "audio/opus",
      "flac" to "audio/flac",
      "wav" to "audio/wav",
      "wma" to "audio/x-ms-wma",
    )

  private val imageExtensions =
    mapOf(
      "gif" to "image/gif",
      "png" to "image/png",
      "jpg" to "image/jpeg",
      "jpeg" to "image/jpeg",
      "webp" to "image/webp",
      "bmp" to "image/bmp",
      "heic" to "image/heic",
      "heif" to "image/heif",
    )

  fun buildExternalId(uriString: String): String = "$EXTERNAL_ID_PREFIX$uriString"

  fun isExternalItemId(id: String): Boolean = id.startsWith(EXTERNAL_ID_PREFIX)

  fun extractExtension(nameOrPath: String?): String? {
    val clean = nameOrPath?.trim()?.substringBefore('#')?.substringBefore('?') ?: return null
    val last = clean.substringAfterLast('/').substringAfterLast('\\')
    if ('.' !in last) return null
    val ext = last.substringAfterLast('.').lowercase(Locale.US)
    return ext.takeIf { it.isNotEmpty() && it.length <= 6 && it.all(Char::isLetterOrDigit) }
  }

  fun inferMimeType(fileName: String?, rawMimeType: String?): String {
    val cleanRaw = rawMimeType?.trim()?.lowercase(Locale.US)?.substringBefore(';')
    if (cleanRaw != null &&
      (cleanRaw.startsWith("video/") || cleanRaw.startsWith("audio/") || cleanRaw.startsWith("image/")) &&
      !cleanRaw.endsWith("/*")
    ) {
      return cleanRaw
    }
    val ext = extractExtension(fileName)
    if (ext != null) {
      videoExtensions[ext]?.let { return it }
      audioExtensions[ext]?.let { return it }
      imageExtensions[ext]?.let { return it }
    }
    if (cleanRaw != null && (cleanRaw.startsWith("video/") || cleanRaw.startsWith("audio/") || cleanRaw.startsWith("image/"))) {
      return cleanRaw
    }
    return "video/*"
  }

  fun isSupportedExternalMedia(mimeType: String?, uriString: String?): Boolean {
    val cleanMime = mimeType?.trim()?.lowercase(Locale.US)?.substringBefore(';')
    if (cleanMime != null && (cleanMime.startsWith("video/") || cleanMime.startsWith("audio/") || cleanMime.startsWith("image/"))) {
      return true
    }
    val ext = extractExtension(uriString)
    return ext != null && (ext in videoExtensions || ext in audioExtensions || ext in imageExtensions)
  }

  fun buildDisplayName(queriedName: String?, lastPathSegment: String?, fallbackName: String): String {
    val primary = queriedName?.trim()?.takeIf { it.isNotEmpty() }
    if (primary != null) return primary
    val segment = lastPathSegment?.substringAfterLast('/')?.trim()?.takeIf { it.isNotEmpty() }
    if (segment != null) return segment
    return fallbackName
  }
}

object ExternalMediaResolver {
  fun takePersistableReadPermission(context: Context, uri: Uri) {
    runCatching {
      context.contentResolver.takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
  }

  fun fromUri(
    context: Context,
    uri: Uri,
    intentMimeType: String? = null,
    fallbackName: String = "Media file",
  ): DownloadedItem {
    val resolver = context.contentResolver
    var queriedName: String? = null
    var queriedSize = 0L

    runCatching {
      resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
            queriedName = cursor.getString(nameIdx)
          }
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
            queriedSize = cursor.getLong(sizeIdx).coerceAtLeast(0L)
          }
        }
      }
    }

    val resolvedDisplayName =
      ExternalMediaHelper.buildDisplayName(
        queriedName = queriedName,
        lastPathSegment = uri.lastPathSegment,
        fallbackName = fallbackName,
      )
    val resolverType = runCatching { resolver.getType(uri) }.getOrNull()
    val mimeType =
      ExternalMediaHelper.inferMimeType(
        fileName = resolvedDisplayName,
        rawMimeType = resolverType ?: intentMimeType,
      )
    val uriStr = uri.toString()

    return DownloadedItem(
      id = ExternalMediaHelper.buildExternalId(uriStr),
      fileName = resolvedDisplayName,
      contentUri = uriStr,
      mimeType = mimeType,
      sizeBytes = queriedSize,
      savedLocation = "",
      dateAddedMs = System.currentTimeMillis(),
    )
  }
}

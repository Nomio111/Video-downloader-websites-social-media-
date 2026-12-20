package com.example.videodownloader.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Helper functions for formatting and inspecting Storage Access Framework (SAF) tree folders. */
object DownloadFolderHelper {

  /**
   * Produces a clean human-readable folder label from a SAF tree URI string without requiring
   * Android runtime APIs, making it safe to use across both app code and JVM unit tests.
   */
  fun formatSafTreeFolderLabel(treeUriString: String): String {
    val trimmed = treeUriString.trim()
    if (trimmed.isEmpty()) return "Custom folder"

    val rawPath =
      runCatching { URI(trimmed).rawPath }.getOrNull()
        ?: trimmed.substringAfter("://", "").substringAfter('/', "")
    val treeMarker = "/tree/"
    val encodedDocId =
      rawPath.indexOf(treeMarker).takeIf { it >= 0 }?.let { idx ->
        rawPath.substring(idx + treeMarker.length).substringBefore("/document/")
      } ?: return "Custom folder"

    val decodedDocId =
      runCatching { URLDecoder.decode(encodedDocId, StandardCharsets.UTF_8.name()) }
        .getOrDefault(encodedDocId)
        .trim()
    if (decodedDocId.isEmpty()) return "Custom folder"

    val colonIdx = decodedDocId.indexOf(':')
    if (colonIdx < 0) {
      return decodedDocId.trim('/').ifEmpty { "Custom folder" }
    }

    val volumeId = decodedDocId.substring(0, colonIdx).trim()
    val relativePath = decodedDocId.substring(colonIdx + 1).trim('/').trim()
    return when {
      volumeId.equals("primary", ignoreCase = true) ->
        if (relativePath.isEmpty()) "Internal storage" else relativePath
      volumeId.isNotEmpty() ->
        if (relativePath.isEmpty()) "Storage ($volumeId)" else "Storage ($volumeId)/$relativePath"
      else -> relativePath.ifEmpty { "Custom folder" }
    }
  }

  /** Checks whether a SAF child document represents a completed user-visible video or audio file. */
  fun isVisibleMediaDocument(
    displayName: String?,
    mimeType: String?,
    sizeBytes: Long,
  ): Boolean {
    val name = displayName?.trim().orEmpty()
    if (name.isEmpty() || sizeBytes <= 0L) return false
    if (name.startsWith(".") || name.endsWith(".part", ignoreCase = true) || name.endsWith(".ytdl", ignoreCase = true)) {
      return false
    }
    val mime = mimeType?.lowercase().orEmpty()
    if (mime == "vnd.android.document/directory") return false
    if (mime.startsWith("video/") ||
      mime.startsWith("audio/") ||
      mime == "image/gif" ||
      mime in SUPPORTED_DOCUMENT_MIMES
    ) {
      return true
    }
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in SUPPORTED_MEDIA_EXTENSIONS
  }

  /** Resolves the nicest available folder label on Android, querying the provider if opaque. */
  fun resolveTreeDisplayLabel(context: Context, treeUri: Uri): String {
    val formatted = formatSafTreeFolderLabel(treeUri.toString())
    val authority = treeUri.authority.orEmpty()
    if (authority == "com.android.externalstorage.documents" && formatted != "Custom folder") {
      return formatted
    }
    val providerName =
      runCatching {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        context.contentResolver
          .query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() } else null
          }
      }.getOrNull()
    return providerName ?: formatted
  }

  private val SUPPORTED_DOCUMENT_MIMES =
    setOf(
      "application/pdf",
      "application/epub+zip",
      "application/vnd.comicbook+zip",
      "application/x-cbz",
      "application/x-fictionbook+xml",
      "application/x-bittorrent",
    )

  private val SUPPORTED_MEDIA_EXTENSIONS =
    setOf(
      "mp4", "m4v", "webm", "mkv", "mov", "3gp", "flv", "gif",
      "m4a", "m4b", "mp3", "aac", "opus", "ogg", "oga", "wav", "flac",
      "pdf", "epub", "cbz", "fb2", "torrent",
    )
}

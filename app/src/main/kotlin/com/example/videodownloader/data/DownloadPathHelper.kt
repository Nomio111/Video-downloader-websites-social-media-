package com.example.videodownloader.data

/**
 * Pure-Kotlin helpers for sanitizing user-specified file names and subfolder names before writing
 * downloads or renaming/moving already saved items.
 */
object DownloadPathHelper {
  private val INVALID_FILE_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
  private val MULTI_WHITESPACE = Regex("""\s+""")
  private const val MAX_FILE_BASE_LENGTH = 120
  private const val MAX_SUBFOLDER_LENGTH = 48

  fun sanitizeFileNameBase(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val cleaned =
      raw
        .trim()
        .replace(INVALID_FILE_CHARS, "_")
        .replace(MULTI_WHITESPACE, " ")
        .trim('.', ' ', '_')
        .take(MAX_FILE_BASE_LENGTH)
        .trim('.', ' ', '_')
    return cleaned.takeIf { it.isNotEmpty() }
  }

  fun sanitizeSubfolderName(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val segments =
      raw
        .replace('\\', '/')
        .split('/')
        .mapNotNull { seg ->
          val cleaned =
            seg
              .trim()
              .replace(INVALID_FILE_CHARS, "_")
              .replace(MULTI_WHITESPACE, " ")
              .trim('.', ' ', '_')
              .take(MAX_SUBFOLDER_LENGTH)
              .trim('.', ' ', '_')
          cleaned.takeIf { it.isNotEmpty() && it != "." && it != ".." }
        }
    return segments.joinToString("/").takeIf { it.isNotEmpty() }
  }

  fun resolveTargetFileName(
    requestedBaseName: String?,
    fallbackFileName: String,
  ): String {
    val ext = fallbackFileName.substringAfterLast('.', "").takeIf { fallbackFileName.contains('.') && it.isNotBlank() }
    val rawClean = sanitizeFileNameBase(requestedBaseName) ?: return fallbackFileName
    val stripped =
      if (ext != null && rawClean.endsWith(".$ext", ignoreCase = true)) {
        sanitizeFileNameBase(rawClean.dropLast(ext.length + 1)) ?: rawClean
      } else {
        rawClean
      }
    return if (ext != null) "$stripped.$ext" else stripped
  }

  fun appendSubfolder(baseRelativePath: String, subfolder: String?): String {
    val base = baseRelativePath.trim().trimEnd('/')
    val cleanSub = sanitizeSubfolderName(subfolder) ?: return base
    return if (base.isEmpty()) cleanSub else "$base/$cleanSub"
  }

  fun extractSubfolderFromLocation(savedLocation: String?): String {
    val raw = savedLocation?.replace('\\', '/')?.trim()?.trimEnd('/').orEmpty()
    val marker = "VideoDownloader/"
    val idx = raw.indexOf(marker, ignoreCase = true)
    if (idx < 0) return ""
    return raw.substring(idx + marker.length).trim('/')
  }
}

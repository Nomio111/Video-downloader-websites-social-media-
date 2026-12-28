package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.example.videodownloader.data.MediaLanguagePreference
import com.example.videodownloader.data.resolveSubtitleLangsArg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pure Kotlin subtitle format conversion and file selection helpers. */
internal object SubtitleFormatConverter {
  private val VTT_TIMING_REGEX =
    Regex("""^((?:\d{2}:)?\d{2}:\d{2}\.\d{3})\s*-->\s*((?:\d{2}:)?\d{2}:\d{2}\.\d{3})(?:.*)?$""")

  fun vttToSrt(rawVtt: String): String {
    val lines = rawVtt.replace("\r\n", "\n").replace("\r", "\n").removePrefix("\uFEFF").split('\n')
    val cues = mutableListOf<Pair<String, String>>()
    var i = 0
    while (i < lines.size) {
      val trimmed = lines[i].trim()
      if (trimmed.isEmpty() || trimmed.startsWith("WEBVTT") || trimmed.startsWith("KIND:") || trimmed.startsWith("LANGUAGE:")) {
        i++
        continue
      }
      if (trimmed.startsWith("NOTE") || trimmed.startsWith("STYLE") || trimmed.startsWith("REGION")) {
        i++
        while (i < lines.size && lines[i].isNotBlank()) i++
        continue
      }
      val match = VTT_TIMING_REGEX.matchEntire(trimmed)
      if (match != null) {
        val start = normalizeVttTimestamp(match.groupValues[1])
        val end = normalizeVttTimestamp(match.groupValues[2])
        val bodyLines = mutableListOf<String>()
        i++
        while (i < lines.size && lines[i].isNotBlank()) {
          bodyLines += lines[i].trimEnd()
          i++
        }
        val body = bodyLines.joinToString("\n").trim()
        if (body.isNotEmpty()) {
          cues += "$start --> $end" to body
        }
        continue
      }
      i++
    }
    return buildString {
      cues.forEachIndexed { idx, (timing, body) ->
        if (idx > 0) append("\n\n")
        append(idx + 1)
        append('\n')
        append(timing)
        append('\n')
        append(body)
      }
    }
  }

  private fun normalizeVttTimestamp(ts: String): String {
    val withComma = ts.replace('.', ',')
    return if (withComma.count { it == ':' } == 1) "00:$withComma" else withComma
  }

  fun pickBestSubtitleFile(files: List<File>): File? {
    val candidates = files.filter { it.isFile && it.length() > 0L }
    if (candidates.isEmpty()) return null
    val order = listOf("srt", "vtt", "ass", "ssa")
    return candidates.minWithOrNull(
      compareBy<File>(
        { file ->
          val idx = order.indexOf(file.extension.lowercase())
          if (idx >= 0) idx else order.size
        },
        { file -> -file.length() },
      ),
    )
  }
}

data class DownloadedSubtitleResult(
  val file: File,
  val uri: Uri,
  val displayName: String,
)

/** Downloads ONLY subtitle tracks (.srt/.vtt) via yt-dlp without downloading the video. */
object SubtitleOnlyDownloader {
  private const val MAX_CACHE_DIRS = 12

  fun cancelDownload(processId: String) {
    runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
  }

  private fun pruneOldDirs(rootDir: File) {
    val dirs = rootDir.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() }.orEmpty()
    dirs.drop(MAX_CACHE_DIRS).forEach { runCatching { it.deleteRecursively() } }
  }

  suspend fun downloadSubtitles(
    context: Context,
    url: String,
    language: MediaLanguagePreference,
    processId: String = "sub_dl_${System.currentTimeMillis()}",
  ): Result<DownloadedSubtitleResult> =
    withContext(Dispatchers.IO) {
      val rootDir = File(context.cacheDir, "downloaded_subs").apply { mkdirs() }
      pruneOldDirs(rootDir)
      val runDir = File(rootDir, "sub_${System.currentTimeMillis()}").apply { mkdirs() }
      val result =
        runCatching {
          val cleanUrl = url.trim()
          require(cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
            "Invalid URL"
          }

          val request =
            YoutubeDLRequest(cleanUrl).apply {
              addOption("--skip-download")
              addOption("--no-playlist")
              addOption("--write-subs")
              addOption("--write-auto-subs")
              addOption("--sub-langs", resolveSubtitleLangsArg(language))
              addOption("--sub-format", "srt/vtt/best")
              addOption("--convert-subs", "srt")
              addOption("-o", File(runDir, "%(title).60s.%(ext)s").absolutePath)
            }

          try {
            YoutubeDL.getInstance().execute(request, processId = processId)
          } catch (cancel: CancellationException) {
            throw cancel
          } catch (err: Throwable) {
            // Retry once without --convert-subs in case ffmpeg postprocessing rejected the format.
            val fallbackFiles = runDir.listFiles()?.toList().orEmpty()
            if (SubtitleFormatConverter.pickBestSubtitleFile(fallbackFiles) == null) {
              val retryReq =
                YoutubeDLRequest(cleanUrl).apply {
                  addOption("--skip-download")
                  addOption("--no-playlist")
                  addOption("--write-subs")
                  addOption("--write-auto-subs")
                  addOption("--sub-langs", resolveSubtitleLangsArg(language))
                  addOption("--sub-format", "srt/vtt/best")
                  addOption("-o", File(runDir, "%(title).60s.%(ext)s").absolutePath)
                }
              val retryResult = runCatching { YoutubeDL.getInstance().execute(retryReq, processId = processId) }
              val retryErr = retryResult.exceptionOrNull()
              if (retryErr is CancellationException) throw retryErr
              if (retryResult.isFailure && SubtitleFormatConverter.pickBestSubtitleFile(runDir.listFiles()?.toList().orEmpty()) == null) {
                throw retryErr ?: err
              }
            }
          }

          val picked =
            SubtitleFormatConverter.pickBestSubtitleFile(runDir.listFiles()?.toList().orEmpty())
              ?: error("No subtitles found for this URL and language")

          val finalFile =
            if (picked.extension.equals("vtt", ignoreCase = true)) {
              val converted = SubtitleFormatConverter.vttToSrt(picked.readText(Charsets.UTF_8))
              if (converted.isNotBlank()) {
                val srtFile = File(runDir, "${picked.nameWithoutExtension}.srt")
                srtFile.writeText(converted, Charsets.UTF_8)
                srtFile
              } else {
                picked
              }
            } else {
              picked
            }

          DownloadedSubtitleResult(
            file = finalFile,
            uri = finalFile.toUri(),
            displayName = finalFile.name,
          )
        }
      if (result.isFailure) {
        runCatching { runDir.deleteRecursively() }
      }
      result
    }
}

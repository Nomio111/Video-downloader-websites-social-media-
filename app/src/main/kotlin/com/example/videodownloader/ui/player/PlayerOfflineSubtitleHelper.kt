package com.example.videodownloader.ui.player

import android.content.Context
import android.net.Uri
import android.os.Build
import com.example.videodownloader.data.formatFileSize
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import dev.ffmpegkit.whisper.WhisperSegment
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WhisperModelPreset(
  val id: String,
  val fileName: String,
  val approxSizeMb: Int,
) {
  TINY_Q5("tiny", "ggml-tiny-q5_1.bin", 32),
  BASE_Q5("base", "ggml-base-q5_1.bin", 60),
  SMALL_Q5("small", "ggml-small-q5_1.bin", 190);

  val downloadUrl: String
    get() = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$fileName"
}

enum class OfflineSubStage {
  EXTRACTING_AUDIO,
  LOADING_MODEL,
  TRANSCRIBING,
}

sealed interface OfflineSubResult {
  data class Success(val uri: Uri, val displayName: String, val segmentCount: Int, val elapsedMs: Long) : OfflineSubResult
  data object ModelMissing : OfflineSubResult
  data class Error(val message: String) : OfflineSubResult
}

/** Pure Kotlin SRT formatting & helper math for offline Whisper transcription. */
object WhisperSrtFormatter {
  fun formatTimestamp(rawMs: Long): String {
    val safe = rawMs.coerceAtLeast(0L)
    val h = safe / 3_600_000L
    val m = (safe % 3_600_000L) / 60_000L
    val s = (safe % 60_000L) / 1_000L
    val ms = safe % 1_000L
    return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms)
  }

  fun segmentsToSrt(segments: List<WhisperSegment>): String {
    val sb = StringBuilder()
    var cueNumber = 1
    for (seg in segments) {
      val text = seg.text.trim()
      if (text.isEmpty()) continue
      val startMs = seg.startMs.coerceAtLeast(0L)
      val endMs = seg.endMs.coerceAtLeast(startMs + 200L)
      sb.append(cueNumber++).append('\n')
      sb.append(formatTimestamp(startMs)).append(" --> ").append(formatTimestamp(endMs)).append('\n')
      sb.append(text).append("\n\n")
    }
    return sb.toString().trimEnd() + if (sb.isNotEmpty()) "\n" else ""
  }

  fun recommendedThreads(availableProcessors: Int): Int =
    (availableProcessors / 2).coerceIn(2, 4)

  val SUPPORTED_SPEECH_LANGUAGES: List<String> =
    listOf("auto", "ru", "en", "ja", "uk", "de", "fr", "es", "ko", "zh")
}

/** Manages optional on-demand Whisper GGML models stored outside the APK. */
object WhisperModelManager {
  private const val MODELS_DIR_NAME = "whisper_models"
  private const val MIN_VALID_MODEL_BYTES = 10L * 1024L * 1024L

  fun modelsDir(context: Context): File =
    (context.getExternalFilesDir(MODELS_DIR_NAME) ?: File(context.filesDir, MODELS_DIR_NAME)).apply {
      mkdirs()
    }

  fun modelFile(context: Context, preset: WhisperModelPreset): File =
    File(modelsDir(context), preset.fileName)

  fun isDownloaded(context: Context, preset: WhisperModelPreset): Boolean {
    val f = modelFile(context, preset)
    return f.isFile && f.length() >= MIN_VALID_MODEL_BYTES
  }

  fun deleteModel(context: Context, preset: WhisperModelPreset): Boolean {
    val f = modelFile(context, preset)
    val part = File(modelsDir(context), "${preset.fileName}.part")
    runCatching { part.delete() }
    return runCatching { !f.exists() || f.delete() }.getOrDefault(false)
  }

  suspend fun downloadModel(
    context: Context,
    preset: WhisperModelPreset,
    onProgress: (percent: Float, downloadedLabel: String) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      val dir = modelsDir(context)
      val target = File(dir, preset.fileName)
      val part = File(dir, "${preset.fileName}.part")
      var conn: HttpURLConnection? = null
      try {
        conn =
          (URL(preset.downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "VideoDownloaderApp/4.8")
          }
        val code = conn.responseCode
        if (code !in 200..299) {
          return@withContext Result.failure(IllegalStateException("HTTP $code"))
        }
        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastEmit = 0L
        conn.inputStream.use { input ->
          FileOutputStream(part).use { out ->
            val buf = ByteArray(64 * 1024)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              out.write(buf, 0, read)
              downloaded += read
              val now = System.currentTimeMillis()
              if (now - lastEmit >= 180L) {
                lastEmit = now
                val pct = if (total > 0L) (downloaded * 100f / total).coerceIn(0f, 100f) else -1f
                val label =
                  if (total > 0L) {
                    "${formatFileSize(downloaded)} / ${formatFileSize(total)}"
                  } else {
                    formatFileSize(downloaded)
                  }
                onProgress(pct, label)
              }
            }
          }
        }
        if (part.length() < MIN_VALID_MODEL_BYTES) {
          runCatching { part.delete() }
          return@withContext Result.failure(IllegalStateException("Downloaded model is incomplete"))
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
          part.copyTo(target, overwrite = true)
          part.delete()
        }
        onProgress(100f, formatFileSize(target.length()))
        Result.success(target)
      } catch (t: Throwable) {
        runCatching { part.delete() }
        Result.failure(t)
      } finally {
        conn?.disconnect()
      }
    }
}

/** Extracts 16 kHz mono WAV via bundled FFmpeg and generates `.srt` via Whisper on-device. */
object OfflineSubtitleGenerator {
  private const val OFFLINE_SUBS_DIR = "offline_subs"
  private const val MAX_CACHED_SRT_FILES = 24

  suspend fun generateSrtForVideo(
    context: Context,
    contentUri: String,
    videoFileName: String,
    preset: WhisperModelPreset,
    language: String,
    translateToEnglish: Boolean,
    onStage: (OfflineSubStage) -> Unit,
  ): OfflineSubResult =
    withContext(Dispatchers.IO) {
      val modelFile = WhisperModelManager.modelFile(context, preset)
      if (!WhisperModelManager.isDownloaded(context, preset)) {
        return@withContext OfflineSubResult.ModelMissing
      }
      val tempDir = File(context.cacheDir, "whisper_tmp_${System.currentTimeMillis()}").apply { mkdirs() }
      var tempInput: File? = null
      val wavFile = File(tempDir, "audio_16k.wav")
      var loadedModel: dev.ffmpegkit.whisper.WhisperModel? = null
      try {
        onStage(OfflineSubStage.EXTRACTING_AUDIO)
        val uri = Uri.parse(contentUri)
        val inputPath =
          if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
            uri.path!!
          } else {
            val ext = videoFileName.substringAfterLast('.', "mp4").take(8)
            val copied = File(tempDir, "input.$ext")
            tempInput = copied
            context.contentResolver.openInputStream(uri)?.use { input ->
              copied.outputStream().use { out -> input.copyTo(out) }
            } ?: return@withContext OfflineSubResult.Error("Cannot open media file")
            copied.absolutePath
          }

        extractMono16kWav(context, inputPath, wavFile)
        if (!wavFile.isFile || wavFile.length() < 1024L) {
          return@withContext OfflineSubResult.Error("Failed to extract audio track")
        }

        onStage(OfflineSubStage.LOADING_MODEL)
        loadedModel = Whisper.loadModel(context, modelFile.absolutePath)

        onStage(OfflineSubStage.TRANSCRIBING)
        val cfg =
          WhisperConfig(
            language = language.ifBlank { "auto" },
            translate = translateToEnglish,
            threads = WhisperSrtFormatter.recommendedThreads(Runtime.getRuntime().availableProcessors()),
            maxSegmentLength = 0,
            printTimestamps = true,
          )
        val result = Whisper.transcribe(loadedModel, wavFile.absolutePath, cfg)
        val srtContent = WhisperSrtFormatter.segmentsToSrt(result.segments)
        if (srtContent.isBlank()) {
          return@withContext OfflineSubResult.Error("No speech detected in audio track")
        }

        val outDir = File(context.cacheDir, OFFLINE_SUBS_DIR).apply { mkdirs() }
        val safeBase =
          videoFileName.substringBeforeLast('.', videoFileName)
            .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .take(64)
            .ifBlank { "video" }
        val langTag = if (translateToEnglish) "en" else language.ifBlank { "auto" }
        val outFile = File(outDir, "${safeBase}_whisper_$langTag.srt")
        outFile.writeText(srtContent, Charsets.UTF_8)
        cleanupCachedSrt(outDir, keepName = outFile.name)

        OfflineSubResult.Success(
          uri = Uri.fromFile(outFile),
          displayName = outFile.name,
          segmentCount = result.segments.count { it.text.isNotBlank() },
          elapsedMs = result.processingTimeMs,
        )
      } catch (t: Throwable) {
        OfflineSubResult.Error(t.message ?: t.javaClass.simpleName)
      } finally {
        loadedModel?.let { runCatching { Whisper.releaseModel(it) } }
        runCatching { tempInput?.delete() }
        runCatching { tempDir.deleteRecursively() }
      }
    }

  private fun extractMono16kWav(context: Context, inputPath: String, outputWav: File) {
    val ffmpegBin = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
    if (!ffmpegBin.isFile) {
      throw IllegalStateException("FFmpeg binary is not initialized")
    }
    val packagesDir = File(context.noBackupFilesDir, "youtubedl-android/packages")
    val ldLibraryPath =
      packagesDir
        .listFiles()
        ?.mapNotNull { pkg -> File(pkg, "usr/lib").takeIf { it.isDirectory }?.absolutePath }
        ?.joinToString(":")
        .orEmpty()
    val logFile = File(outputWav.parentFile, "ffmpeg_wav.log")
    val pb =
      ProcessBuilder(
        listOf(
          ffmpegBin.absolutePath,
          "-y",
          "-i",
          inputPath,
          "-vn",
          "-ac",
          "1",
          "-ar",
          "16000",
          "-c:a",
          "pcm_s16le",
          outputWav.absolutePath,
        ),
      ).apply {
        redirectErrorStream(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          redirectOutput(logFile)
        }
        if (ldLibraryPath.isNotBlank()) {
          val existing = environment()["LD_LIBRARY_PATH"]
          environment()["LD_LIBRARY_PATH"] =
            if (existing.isNullOrBlank()) ldLibraryPath else "$ldLibraryPath:$existing"
        }
      }
    val process = pb.start()
    val exitCode = process.waitFor()
    if (exitCode != 0 || !outputWav.isFile) {
      val tail = runCatching { logFile.takeIf { it.isFile }?.readText()?.takeLast(240) }.getOrNull()
      throw IllegalStateException("FFmpeg audio extract failed ($exitCode)${if (!tail.isNullOrBlank()) ": $tail" else ""}")
    }
  }

  private fun cleanupCachedSrt(dir: File, keepName: String) {
    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
    if (files.size <= MAX_CACHED_SRT_FILES) return
    files
      .filter { it.name != keepName }
      .sortedBy { it.lastModified() }
      .take(files.size - MAX_CACHED_SRT_FILES)
      .forEach { runCatching { it.delete() } }
  }
}

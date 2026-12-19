package com.example.videodownloader.data

import java.io.File

data class PostProcessCommandSpec(
  val args: List<String>,
  val outputFileName: String,
  val outputQuality: VideoQuality,
)

/** Builds pure FFmpeg command arguments for post-processing an already-downloaded local video. */
object LocalMediaPostProcessor {
  fun buildSpec(
    inputFile: File,
    outputFileBase: String,
    request: MediaPostProcessRequest,
  ): PostProcessCommandSpec {
    val safeBase = DownloadPathHelper.sanitizeFileNameBase(outputFileBase) ?: "processed"
    return when (request) {
      is MediaPostProcessRequest.ExtractAudio -> {
        val ext = if (request.format == AudioFormat.MP3) "mp3" else "m4a"
        val codec = if (request.format == AudioFormat.MP3) "libmp3lame" else "aac"
        val outName = "${safeBase}_audio.$ext"
        PostProcessCommandSpec(
          args =
            listOf(
              "-y",
              "-i",
              inputFile.absolutePath,
              "-vn",
              "-c:a",
              codec,
              "-b:a",
              "192k",
            ),
          outputFileName = outName,
          outputQuality = VideoQuality.AUDIO,
        )
      }
      is MediaPostProcessRequest.CompressVideo -> {
        val height = request.maxHeight.coerceIn(240, 1080)
        val outName = "${safeBase}_${height}p.mp4"
        PostProcessCommandSpec(
          args =
            listOf(
              "-y",
              "-i",
              inputFile.absolutePath,
              "-vf",
              "scale=-2:'min($height,ih)'",
              "-c:v",
              "libx264",
              "-preset",
              "veryfast",
              "-crf",
              "28",
              "-c:a",
              "aac",
              "-b:a",
              "128k",
              "-movflags",
              "+faststart",
            ),
          outputFileName = outName,
          outputQuality = if (height <= 480) VideoQuality.P480 else VideoQuality.P720,
        )
      }
      is MediaPostProcessRequest.TrimVideo -> {
        val range = request.timeRange
        val outName = "${safeBase}_${range.toFileNameTag()}.mp4"
        val args =
          buildList {
            add("-y")
            range.startSeconds?.takeIf { it > 0L }?.let { start ->
              add("-ss")
              add(formatTimecode(start))
            }
            add("-i")
            add(inputFile.absolutePath)
            val durationSec = computeDurationSeconds(range)
            if (durationSec != null && durationSec > 0L) {
              add("-t")
              add(durationSec.toString())
            }
            add("-c:v")
            add("libx264")
            add("-preset")
            add("veryfast")
            add("-crf")
            add("23")
            add("-c:a")
            add("aac")
            add("-b:a")
            add("128k")
            add("-movflags")
            add("+faststart")
          }
        PostProcessCommandSpec(
          args = args,
          outputFileName = outName,
          outputQuality = VideoQuality.BEST,
        )
      }
      is MediaPostProcessRequest.ConvertToGif -> {
        val range = request.timeRange
        val height = request.maxHeight.coerceIn(240, 720)
        val tag = range?.let { "_${it.toFileNameTag()}" }.orEmpty()
        val outName = "${safeBase}${tag}.gif"
        val args =
          buildList {
            add("-y")
            range?.startSeconds?.takeIf { it > 0L }?.let { start ->
              add("-ss")
              add(formatTimecode(start))
            }
            add("-i")
            add(inputFile.absolutePath)
            val durationSec = range?.let(::computeDurationSeconds)
            if (durationSec != null && durationSec > 0L) {
              add("-t")
              add(durationSec.toString())
            }
            add("-an")
            add("-vf")
            add("fps=15,scale='min($height,iw)':-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse")
            add("-loop")
            add("0")
          }
        PostProcessCommandSpec(
          args = args,
          outputFileName = outName,
          outputQuality = VideoQuality.GIF,
        )
      }
    }
  }

  private fun computeDurationSeconds(range: DownloadTimeRange): Long? {
    val end = range.endSeconds ?: return null
    val start = range.startSeconds ?: 0L
    return (end - start).takeIf { it > 0L }
  }
}

package com.example.videodownloader.data

import java.io.File

data class PostProcessCommandSpec(
  val args: List<String>,
  val outputFileName: String,
  val outputQuality: VideoQuality,
)

data class GifEncodingProfile(
  val fps: Int,
  val maxSide: Int,
  val maxColors: Int,
  val bayerScale: Int,
)

/** Builds pure FFmpeg command arguments for post-processing an already-downloaded local video. */
object LocalMediaPostProcessor {
  const val DEFAULT_GIF_MAX_SIDE = 360

  fun resolveGifProfile(
    requestedMaxSide: Int = DEFAULT_GIF_MAX_SIDE,
    durationSeconds: Long? = null,
  ): GifEncodingProfile {
    val clampedReq = requestedMaxSide.coerceIn(200, 480)
    return when {
      durationSeconds == null || durationSeconds <= 0L ->
        GifEncodingProfile(
          fps = 10,
          maxSide = clampedReq.coerceAtMost(360),
          maxColors = 112,
          bayerScale = 3,
        )
      durationSeconds <= 8L ->
        GifEncodingProfile(
          fps = 12,
          maxSide = clampedReq.coerceAtMost(384),
          maxColors = 128,
          bayerScale = 3,
        )
      durationSeconds <= 20L ->
        GifEncodingProfile(
          fps = 10,
          maxSide = clampedReq.coerceAtMost(320),
          maxColors = 96,
          bayerScale = 3,
        )
      else ->
        GifEncodingProfile(
          fps = 8,
          maxSide = clampedReq.coerceAtMost(280),
          maxColors = 64,
          bayerScale = 2,
        )
    }
  }

  /**
   * Builds a size-optimized FFmpeg GIF filtergraph:
   * - bounding-box scaling prevents vertical videos (9:16) from blowing up in height,
   * - reduced palette with `stats_mode=diff` prioritizes motion over static backgrounds,
   * - ordered Bayer dithering + `diff_mode=rectangle` preserves LZW compression (4x-8x smaller).
   */
  fun buildGifFilterGraph(profile: GifEncodingProfile): String =
    "fps=${profile.fps}," +
      "scale='min(${profile.maxSide},iw)':'min(${profile.maxSide},ih)':force_original_aspect_ratio=decrease:flags=lanczos," +
      "split[s0][s1];" +
      "[s0]palettegen=max_colors=${profile.maxColors}:stats_mode=diff[p];" +
      "[s1][p]paletteuse=dither=bayer:bayer_scale=${profile.bayerScale}:diff_mode=rectangle"

  fun buildGifMuxerArgs(): List<String> = listOf("-gifflags", "+transdiff", "-loop", "0")

  fun buildSpec(
    inputFile: File,
    outputFileBase: String,
    request: MediaPostProcessRequest,
    sourceDurationSeconds: Long? = null,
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
        val tag = range?.let { "_${it.toFileNameTag()}" }.orEmpty()
        val outName = "${safeBase}${tag}.gif"
        val durationSec = range?.let(::computeDurationSeconds)
        val effectiveDurationSec = durationSec ?: sourceDurationSeconds
        val profile = resolveGifProfile(request.maxHeight, effectiveDurationSec)
        val args =
          buildList {
            add("-y")
            range?.startSeconds?.takeIf { it > 0L }?.let { start ->
              add("-ss")
              add(formatTimecode(start))
            }
            add("-i")
            add(inputFile.absolutePath)
            if (durationSec != null && durationSec > 0L) {
              add("-t")
              add(durationSec.toString())
            }
            add("-an")
            add("-vf")
            add(buildGifFilterGraph(profile))
            addAll(buildGifMuxerArgs())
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

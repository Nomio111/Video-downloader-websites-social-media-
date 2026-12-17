package com.example.videodownloader.data

import java.net.URI

/**
 * Parses `yt-dlp --no-playlist --dump-single-json` output to extract video preview metadata
 * and estimate download file sizes for each fixed [VideoQuality] option.
 */
object VideoPreviewJsonParser {
  private val AUDIO_EXTS = setOf("m4a", "mp3", "opus", "ogg", "aac", "webm", "flac", "wav")
  private val VIDEO_CONTAINER_EXTS = setOf("mp4", "webm", "mkv", "mov", "m4v", "ts", "flv", "3gp")

  private data class FormatEntry(
    val ext: String,
    val height: Int?,
    val vcodec: String?,
    val acodec: String?,
    val filesize: Long?,
    val filesizeApprox: Long?,
    val tbrKbps: Double?,
    val vbrKbps: Double?,
    val abrKbps: Double?,
  ) {
    val isStoryboard: Boolean
      get() = ext.equals("mhtml", ignoreCase = true) || (vcodec == "none" && acodec == "none")

    val hasVideo: Boolean
      get() =
        !isStoryboard &&
          vcodec != "none" &&
          (vcodec != null || height != null || vbrKbps != null || (acodec == null && ext in VIDEO_CONTAINER_EXTS))

    val isAudioOnly: Boolean
      get() =
        !isStoryboard &&
          !hasVideo &&
          acodec != "none" &&
          (acodec != null || abrKbps != null || ext in AUDIO_EXTS)

    val isVideoOnly: Boolean
      get() = !isStoryboard && hasVideo && acodec == "none"

    val isMuxed: Boolean
      get() = !isStoryboard && hasVideo && acodec != "none" && (acodec != null || vcodec == null)
  }

  fun parse(sourceUrl: String, jsonText: String): VideoPreviewInfo? {
    val trimmed = jsonText.trim()
    if (trimmed.isEmpty()) return null

    val root = PlaylistJsonParser.JsonScanner(trimmed).parseValue() as? PlaylistJsonParser.JsonValue.Obj
      ?: return null

    val targetObj = resolveVideoObject(root) ?: return null
    val title =
      (targetObj.string("title") ?: targetObj.string("fulltitle"))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: return null

    val uploader =
      (targetObj.string("uploader") ?: targetObj.string("channel") ?: targetObj.string("creator"))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    val durationExact = targetObj.double("duration")?.takeIf { it > 0.0 }
    val durationSeconds = durationExact?.toInt()?.takeIf { it > 0 }
    val thumbnailUrl = extractThumbnailUrl(targetObj)

    val formats =
      targetObj
        .array("formats")
        .mapNotNull { item ->
          (item as? PlaylistJsonParser.JsonValue.Obj)?.let(::parseFormat)
        }
        .filterNot { it.isStoryboard }

    val directFallbackSize =
      targetObj.long("filesize")?.takeIf { it > 0L }
        ?: targetObj.long("filesize_approx")?.takeIf { it > 0L }

    val estimatedSizes = estimateSizesByQuality(formats, durationExact, directFallbackSize)

    return VideoPreviewInfo(
      sourceUrl = sourceUrl,
      title = title,
      uploader = uploader,
      durationSeconds = durationSeconds,
      thumbnailUrl = thumbnailUrl,
      estimatedSizesByQuality = estimatedSizes,
    )
  }

  private fun resolveVideoObject(
    root: PlaylistJsonParser.JsonValue.Obj,
  ): PlaylistJsonParser.JsonValue.Obj? {
    if (root.array("formats").isNotEmpty() || root.string("_type") != "playlist") {
      return root
    }
    return root.array("entries").firstOrNull() as? PlaylistJsonParser.JsonValue.Obj
  }

  private fun extractThumbnailUrl(obj: PlaylistJsonParser.JsonValue.Obj): String? {
    obj.string("thumbnail")?.trim()?.takeIf(::isHttpUrl)?.let { return it }

    val candidates =
      obj.array("thumbnails").mapNotNull { item ->
        val tObj = item as? PlaylistJsonParser.JsonValue.Obj ?: return@mapNotNull null
        val url = tObj.string("url")?.trim()?.takeIf(::isHttpUrl) ?: return@mapNotNull null
        val width = tObj.int("width") ?: 0
        url to width
      }
    if (candidates.isEmpty()) return null

    return candidates
      .filter { (_, width) -> width in 1..1280 }
      .maxByOrNull { (_, width) -> width }
      ?.first
      ?: candidates.last().first
  }

  private fun parseFormat(obj: PlaylistJsonParser.JsonValue.Obj): FormatEntry {
    val ext = obj.string("ext")?.trim()?.lowercase().orEmpty()
    val height = obj.int("height")?.takeIf { it > 0 }
    val vcodec = obj.string("vcodec")?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()
    val acodec = obj.string("acodec")?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()
    val filesize = obj.long("filesize")?.takeIf { it > 0L }
    val filesizeApprox = obj.long("filesize_approx")?.takeIf { it > 0L }
    val tbr = obj.double("tbr")?.takeIf { it > 0.0 }
    val vbr = obj.double("vbr")?.takeIf { it > 0.0 }
    val abr = obj.double("abr")?.takeIf { it > 0.0 }

    return FormatEntry(
      ext = ext,
      height = height,
      vcodec = vcodec,
      acodec = acodec,
      filesize = filesize,
      filesizeApprox = filesizeApprox,
      tbrKbps = tbr,
      vbrKbps = vbr,
      abrKbps = abr,
    )
  }

  private fun estimateSizesByQuality(
    formats: List<FormatEntry>,
    durationExactSec: Double?,
    directFallbackSize: Long?,
  ): Map<VideoQuality, Long> {
    if (formats.isEmpty()) {
      return if (directFallbackSize != null) {
        mapOf(VideoQuality.BEST to directFallbackSize)
      } else {
        emptyMap()
      }
    }

    val audioOnly = formats.filter { it.isAudioOnly }
    val bestAudio = selectBestAudio(audioOnly, durationExactSec)
    val bestAudioBytes = bestAudio?.let { estimateFormatBytes(it, durationExactSec) }

    val result = LinkedHashMap<VideoQuality, Long>()
    for (quality in VideoQuality.entries) {
      if (quality.isGif) continue
      if (quality.isAudioOnly) {
        val audioEstimate =
          bestAudioBytes ?: selectAudioBitrateFallbackFromMuxed(formats, durationExactSec)
        if (audioEstimate != null && audioEstimate > 0L) {
          result[quality] = audioEstimate
        }
        continue
      }

      val maxH = quality.maxHeight
      val matchingVideoOnly =
        formats.filter { it.isVideoOnly && (maxH == null || (it.height != null && it.height <= maxH)) }
      val matchingMuxed =
        formats.filter { it.isMuxed && (maxH == null || (it.height != null && it.height <= maxH)) }

      val bestVo = selectBestVideo(matchingVideoOnly, durationExactSec)
      val bestMuxed = selectBestVideo(matchingMuxed, durationExactSec)

      val estimated =
        when {
          bestVo != null && bestAudio != null -> {
            val voHeight = bestVo.height ?: 0
            val muxHeight = bestMuxed?.height ?: 0
            if (bestMuxed == null || voHeight >= muxHeight) {
              val voBytes = estimateFormatBytes(bestVo, durationExactSec)
              if (voBytes != null && bestAudioBytes != null) {
                voBytes + bestAudioBytes
              } else {
                voBytes ?: bestMuxed?.let { estimateFormatBytes(it, durationExactSec) }
              }
            } else {
              estimateFormatBytes(bestMuxed, durationExactSec)
            }
          }
          bestMuxed != null -> estimateFormatBytes(bestMuxed, durationExactSec)
          bestVo != null -> estimateFormatBytes(bestVo, durationExactSec)
          else -> null
        }

      if (estimated != null && estimated > 0L) {
        result[quality] = estimated
      }
    }
    return result
  }

  private fun selectBestVideo(
    candidates: List<FormatEntry>,
    durationExactSec: Double?,
  ): FormatEntry? =
    candidates.maxWithOrNull(
      compareBy<FormatEntry> { it.height ?: 0 }
        .thenBy { if (it.ext == "mp4") 1 else 0 }
        .thenBy { it.tbrKbps ?: it.vbrKbps ?: 0.0 }
        .thenBy { estimateFormatBytes(it, durationExactSec) ?: 0L },
    )

  private fun selectBestAudio(
    candidates: List<FormatEntry>,
    durationExactSec: Double?,
  ): FormatEntry? =
    candidates.maxWithOrNull(
      compareBy<FormatEntry> { if (it.ext == "m4a") 1 else 0 }
        .thenBy { it.abrKbps ?: it.tbrKbps ?: 0.0 }
        .thenBy { estimateFormatBytes(it, durationExactSec) ?: 0L },
    )

  private fun selectAudioBitrateFallbackFromMuxed(
    formats: List<FormatEntry>,
    durationExactSec: Double?,
  ): Long? {
    if (durationExactSec == null || durationExactSec <= 0.0) return null
    val bestAbr = formats.mapNotNull { it.abrKbps }.maxOrNull() ?: return null
    return ((bestAbr * 1000.0 / 8.0) * durationExactSec).toLong().takeIf { it > 0L }
  }

  private fun estimateFormatBytes(
    format: FormatEntry,
    durationExactSec: Double?,
  ): Long? {
    format.filesize?.let { return it }
    format.filesizeApprox?.let { return it }
    val kbps = format.tbrKbps ?: ((format.vbrKbps ?: 0.0) + (format.abrKbps ?: 0.0)).takeIf { it > 0.0 }
    if (kbps != null && kbps > 0.0 && durationExactSec != null && durationExactSec > 0.0) {
      return ((kbps * 1000.0 / 8.0) * durationExactSec).toLong().takeIf { it > 0L }
    }
    return null
  }

  private fun isHttpUrl(url: String): Boolean =
    runCatching {
      val uri = URI(url)
      val scheme = uri.scheme?.lowercase()
      (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}

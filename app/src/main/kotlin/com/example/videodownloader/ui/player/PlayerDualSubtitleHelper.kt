package com.example.videodownloader.ui.player

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.video.VideoRendererEventListener
import java.util.ArrayList
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class DualSubtitlePosition(val code: Int) {
  ABOVE_PRIMARY(0),
  TOP(1),
}

internal sealed interface DualSubtitleSource {
  val label: String

  data class EmbeddedTrack(
    val groupIndex: Int,
    val trackIndex: Int,
    override val label: String,
  ) : DualSubtitleSource

  data class ExternalFile(
    val uri: Uri,
    override val label: String,
  ) : DualSubtitleSource
}

internal data class SubtitleCue(
  val startMs: Long,
  val endMs: Long,
  val text: String,
)

/**
 * Pure Kotlin subtitle parser & cue lookup for SRT, WebVTT, and ASS/SSA files.
 * Zero Android dependencies so it is fully unit-testable on the JVM.
 */
internal object DualSubtitleParser {
  private val FULL_TIMESTAMP_LINE =
    Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")
  private val SHORT_VTT_LINE =
    Regex("""(?<!\d:)(\d{2}):(\d{2})\.(\d{1,3})\s*-->\s*(\d{2}):(\d{2})\.(\d{1,3})""")
  private val ASS_TAG_REGEX = Regex("""\{[^}]*\}""")
  private val HTML_TAG_REGEX = Regex("""</?[a-zA-Z][^>]*>""")
  private val ASS_BREAK_REGEX = Regex("""\\[Nn]""")
  private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
  private val BLANK_LINE_SPLIT = Regex("""\r?\n\s*\r?\n""")

  fun parse(rawContent: String): List<SubtitleCue> {
    val content = rawContent.removePrefix("\uFEFF").trim()
    if (content.isEmpty()) return emptyList()
    val cues =
      if (content.contains("[Events]", ignoreCase = true) || content.contains("\nDialogue:", ignoreCase = true) || content.startsWith("Dialogue:", ignoreCase = true)) {
        parseAss(content)
      } else {
        parseSrtOrVtt(content)
      }
    return cues.sortedWith(compareBy<SubtitleCue>({ it.startMs }, { it.endMs }))
  }

  private fun parseSrtOrVtt(content: String): List<SubtitleCue> {
    val result = mutableListOf<SubtitleCue>()
    val blocks = BLANK_LINE_SPLIT.split(content)
    for (block in blocks) {
      val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
      if (lines.isEmpty()) continue
      val firstTrim = lines.first().trim()
      if (firstTrim.startsWith("WEBVTT", ignoreCase = true) ||
        firstTrim.startsWith("NOTE", ignoreCase = true) ||
        firstTrim.startsWith("STYLE", ignoreCase = true) ||
        firstTrim.startsWith("REGION", ignoreCase = true)
      ) {
        continue
      }
      val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
      if (timeLineIdx < 0 || timeLineIdx >= lines.lastIndex) continue
      val timeRange = parseTimingLine(lines[timeLineIdx]) ?: continue
      val rawText = lines.subList(timeLineIdx + 1, lines.size).joinToString("\n")
      val cleaned = cleanCueText(rawText)
      if (cleaned.isNotEmpty() && timeRange.second > timeRange.first) {
        result += SubtitleCue(timeRange.first, timeRange.second, cleaned)
      }
    }
    return result
  }

  private fun parseAss(content: String): List<SubtitleCue> {
    val result = mutableListOf<SubtitleCue>()
    var inEvents = false
    var startCol = 1
    var endCol = 2
    var textCol = 9
    var fieldCount = 10

    for (rawLine in content.lineSequence()) {
      val line = rawLine.trim()
      if (line.startsWith("[") && line.endsWith("]")) {
        inEvents = line.equals("[Events]", ignoreCase = true)
        continue
      }
      if (!inEvents && !line.startsWith("Dialogue:", ignoreCase = true)) continue
      if (line.startsWith("Format:", ignoreCase = true)) {
        val cols = line.substringAfter(':').split(',').map { it.trim().lowercase() }
        val sIdx = cols.indexOf("start")
        val eIdx = cols.indexOf("end")
        val tIdx = cols.indexOf("text")
        if (sIdx >= 0 && eIdx >= 0 && tIdx >= 0) {
          startCol = sIdx
          endCol = eIdx
          textCol = tIdx
          fieldCount = cols.size
        }
        continue
      }
      if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
      val payload = line.substringAfter(':').trimStart()
      val parts = payload.split(',', limit = fieldCount.coerceAtLeast(maxOf(startCol, endCol, textCol) + 1))
      if (parts.size <= maxOf(startCol, endCol, textCol)) continue
      val startMs = parseAssTimestamp(parts[startCol].trim()) ?: continue
      val endMs = parseAssTimestamp(parts[endCol].trim()) ?: continue
      val cleaned = cleanCueText(parts[textCol])
      if (cleaned.isNotEmpty() && endMs > startMs) {
        result += SubtitleCue(startMs, endMs, cleaned)
      }
    }
    return result
  }

  private fun parseTimingLine(line: String): Pair<Long, Long>? {
    FULL_TIMESTAMP_LINE.find(line)?.let { m ->
      val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
      val end = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
      return start to end
    }
    SHORT_VTT_LINE.find(line)?.let { m ->
      val start = toMs("0", m.groupValues[1], m.groupValues[2], m.groupValues[3])
      val end = toMs("0", m.groupValues[4], m.groupValues[5], m.groupValues[6])
      return start to end
    }
    return null
  }

  private fun parseAssTimestamp(raw: String): Long? {
    val parts = raw.split(':')
    if (parts.size != 3) return null
    val h = parts[0].trim().toLongOrNull() ?: return null
    val m = parts[1].trim().toLongOrNull() ?: return null
    val secAndFrac = parts[2].trim().split('.', ',')
    val s = secAndFrac[0].toLongOrNull() ?: return null
    val fracRaw = secAndFrac.getOrNull(1).orEmpty()
    val ms =
      when (fracRaw.length) {
        0 -> 0L
        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
        else -> fracRaw.take(3).toLongOrNull() ?: 0L
      }
    return h * 3_600_000L + m * 60_000L + s * 1_000L + ms
  }

  private fun toMs(h: String, m: String, s: String, frac: String): Long {
    val hh = h.toLongOrNull() ?: 0L
    val mm = m.toLongOrNull() ?: 0L
    val ss = s.toLongOrNull() ?: 0L
    val ms =
      when (frac.length) {
        1 -> (frac.toLongOrNull() ?: 0L) * 100L
        2 -> (frac.toLongOrNull() ?: 0L) * 10L
        else -> frac.take(3).toLongOrNull() ?: 0L
      }
    return hh * 3_600_000L + mm * 60_000L + ss * 1_000L + ms
  }

  internal fun cleanCueText(raw: String): String {
    val normalized =
      raw
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .replace(ASS_BREAK_REGEX, "\n")
        .replace("\\h", " ")
        .replace(ASS_TAG_REGEX, "")
        .replace(HTML_TAG_REGEX, "")
    return normalized
      .lines()
      .map { it.replace(MULTI_SPACE_REGEX, " ").trim() }
      .filter { it.isNotEmpty() }
      .joinToString("\n")
  }

  /** Finds all active cues at [positionMs] shifted by [offsetMs] and joins distinct lines cleanly. */
  fun findActiveCueText(
    cues: List<SubtitleCue>,
    positionMs: Long,
    offsetMs: Long = 0L,
  ): String? {
    if (cues.isEmpty()) return null
    val targetMs = positionMs - offsetMs
    if (targetMs < 0L) return null
    val active = mutableListOf<String>()
    for (cue in cues) {
      if (cue.startMs > targetMs) break
      if (targetMs in cue.startMs until cue.endMs && cue.text !in active) {
        active += cue.text
      }
    }
    return if (active.isEmpty()) null else active.joinToString("\n")
  }
}

/**
 * Loads and emits text for the secondary subtitle track:
 * - External `.srt`/`.vtt`/`.ass`/`.ssa` files use [DualSubtitleParser] (zero extra decoders).
 * - Embedded tracks use a text-only Media3 [ExoPlayer] (zero video/audio decoders, zero AudioFocus).
 */
@OptIn(UnstableApi::class)
@Composable
internal fun rememberDualSubtitleText(
  contentUri: String,
  source: DualSubtitleSource?,
  offsetMs: Long,
  positionMs: Long,
  isPlaying: Boolean,
  playbackSpeed: Float,
  enabled: Boolean,
): String? {
  val context = LocalContext.current
  var parsedCues by remember(source) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
  var embeddedCueText by remember(source, contentUri) { mutableStateOf<String?>(null) }

  // Load & parse external secondary subtitle file off the main thread.
  LaunchedEffect(source, enabled) {
    if (!enabled || source !is DualSubtitleSource.ExternalFile) {
      parsedCues = emptyList()
      return@LaunchedEffect
    }
    parsedCues =
      withContext(Dispatchers.IO) {
        runCatching {
          context.contentResolver.openInputStream(source.uri)?.bufferedReader(Charsets.UTF_8)?.use {
            DualSubtitleParser.parse(it.readText())
          }.orEmpty()
        }.getOrDefault(emptyList())
      }
  }

  // Secondary text-only ExoPlayer for embedded tracks inside the same MKV/MP4/WebM/stream.
  var secondaryPlayer by remember(source, contentUri, enabled) { mutableStateOf<ExoPlayer?>(null) }
  DisposableEffect(source, contentUri, enabled) {
    if (!enabled || source !is DualSubtitleSource.EmbeddedTrack || contentUri.isBlank()) {
      secondaryPlayer = null
      embeddedCueText = null
      return@DisposableEffect onDispose {}
    }

    val textOnlyFactory =
      object : DefaultRenderersFactory(context) {
        override fun buildVideoRenderers(
          context: Context,
          extensionRendererMode: Int,
          mediaCodecSelector: MediaCodecSelector,
          enableDecoderFallback: Boolean,
          eventHandler: Handler,
          eventListener: VideoRendererEventListener,
          allowedVideoJoiningTimeMs: Long,
          out: ArrayList<Renderer>,
        ) = Unit

        override fun buildAudioRenderers(
          context: Context,
          extensionRendererMode: Int,
          mediaCodecSelector: MediaCodecSelector,
          enableDecoderFallback: Boolean,
          audioSink: AudioSink,
          eventHandler: Handler,
          eventListener: AudioRendererEventListener,
          out: ArrayList<Renderer>,
        ) = Unit

        override fun buildMetadataRenderers(
          context: Context,
          output: MetadataOutput,
          outputLooper: Looper,
          extensionRendererMode: Int,
          out: ArrayList<Renderer>,
        ) = Unit

        override fun buildCameraMotionRenderers(
          context: Context,
          extensionRendererMode: Int,
          out: ArrayList<Renderer>,
        ) = Unit
      }

    val player =
      ExoPlayer.Builder(context, textOnlyFactory)
        .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
        .build()

    var trackApplied = false
    val listener =
      object : Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
          if (trackApplied) return
          val textGroups =
            tracks.groups.mapIndexedNotNull { idx, g ->
              if (g.type == C.TRACK_TYPE_TEXT) idx to g else null
            }
          if (textGroups.isEmpty()) return
          val exactGroup =
            tracks.groups.getOrNull(source.groupIndex)
              ?.takeIf { it.type == C.TRACK_TYPE_TEXT && source.trackIndex < it.length }
          val targetPair =
            if (exactGroup != null) {
              exactGroup to source.trackIndex
            } else {
              // Fallback: match by label/language prefix when main player merged an external track
              val fallback =
                textGroups.firstNotNullOfOrNull { (_, grp) ->
                  (0 until grp.length).firstOrNull { ti ->
                    val fmt = grp.getTrackFormat(ti)
                    val candidate = "${fmt.label.orEmpty()} ${fmt.language.orEmpty()}".trim()
                    candidate.isNotEmpty() && source.label.contains(candidate, ignoreCase = true)
                  }?.let { grp to it }
                }
              fallback
            } ?: return
          val (targetGroup, targetTrackIdx) = targetPair
          player.trackSelectionParameters =
            player.trackSelectionParameters
              .buildUpon()
              .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
              .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
              .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
              .clearOverridesOfType(C.TRACK_TYPE_TEXT)
              .setOverrideForType(TrackSelectionOverride(targetGroup.mediaTrackGroup, targetTrackIdx))
              .build()
          trackApplied = true
        }

        override fun onCues(cueGroup: CueGroup) {
          val text =
            cueGroup.cues
              .mapNotNull { it.text?.toString()?.let(DualSubtitleParser::cleanCueText)?.takeIf(String::isNotBlank) }
              .distinct()
              .joinToString("\n")
              .takeIf { it.isNotEmpty() }
          embeddedCueText = text
        }
      }

    player.addListener(listener)
    player.setMediaItem(MediaItem.fromUri(Uri.parse(contentUri)))
    player.playWhenReady = isPlaying
    player.setPlaybackSpeed(playbackSpeed.coerceIn(0.25f, 4f))
    player.seekTo((positionMs - offsetMs).coerceAtLeast(0L))
    player.prepare()
    secondaryPlayer = player

    onDispose {
      player.removeListener(listener)
      player.release()
      secondaryPlayer = null
      embeddedCueText = null
    }
  }

  // Keep secondary text-only player synchronized with main playback position, speed & pause state.
  LaunchedEffect(secondaryPlayer, positionMs, offsetMs, isPlaying, playbackSpeed) {
    val player = secondaryPlayer ?: return@LaunchedEffect
    if (player.playWhenReady != isPlaying) {
      player.playWhenReady = isPlaying
    }
    val safeSpeed = playbackSpeed.coerceIn(0.25f, 4f)
    if (abs(player.playbackParameters.speed - safeSpeed) > 0.01f) {
      player.setPlaybackSpeed(safeSpeed)
    }
    val targetPos = (positionMs - offsetMs).coerceAtLeast(0L)
    if (!isPlaying || abs(player.currentPosition - targetPos) > 350L) {
      player.seekTo(targetPos)
    }
  }

  // Periodic drift correction while playing so seek jumps never leave subtitles behind.
  val latestOffsetMs by rememberUpdatedState(offsetMs)
  LaunchedEffect(secondaryPlayer, isPlaying) {
    val player = secondaryPlayer ?: return@LaunchedEffect
    while (isPlaying) {
      delay(300L)
      val target = (UnifiedPlayerEngine.state.value.currentPositionMs - latestOffsetMs).coerceAtLeast(0L)
      if (abs(player.currentPosition - target) > 400L) {
        player.seekTo(target)
      }
    }
  }

  if (!enabled || source == null) return null
  return when (source) {
    is DualSubtitleSource.ExternalFile -> DualSubtitleParser.findActiveCueText(parsedCues, positionMs, offsetMs)
    is DualSubtitleSource.EmbeddedTrack -> embeddedCueText
  }
}

@Composable
internal fun DualSubtitleOverlay(
  text: String?,
  position: DualSubtitlePosition,
  fontSize: SubtitleFontSize,
  controlsVisible: Boolean,
  subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
  modifier: Modifier = Modifier,
) {
  if (text.isNullOrBlank()) return
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val spSize =
    when (fontSize) {
      SubtitleFontSize.SMALL -> 13.sp
      SubtitleFontSize.NORMAL -> 15.5.sp
      SubtitleFontSize.LARGE -> 18.sp
      SubtitleFontSize.EXTRA_LARGE -> 21.sp
    }
  val alignment =
    when (position) {
      DualSubtitlePosition.TOP -> Alignment.TopCenter
      DualSubtitlePosition.ABOVE_PRIMARY -> Alignment.BottomCenter
    }
  val extraMarginDp = ((subtitleStyle.bottomPaddingPercent - SubtitleStyleSettings.DEFAULT_BOTTOM_PADDING_PERCENT) * 2.5f).dp
  val outerPadding =
    when (position) {
      DualSubtitlePosition.TOP ->
        if (controlsVisible) {
          if (isLandscape) 94.dp else 118.dp
        } else {
          if (isLandscape) 18.dp else 34.dp
        }
      DualSubtitlePosition.ABOVE_PRIMARY ->
        (if (controlsVisible) {
          if (isLandscape) 132.dp else 156.dp
        } else {
          if (isLandscape) 64.dp else 78.dp
        } + extraMarginDp).coerceAtLeast(48.dp)
    }
  val textShadow =
    when (subtitleStyle.edgeStyle) {
      SubtitleEdgeStyle.NONE -> null
      SubtitleEdgeStyle.DROP_SHADOW -> Shadow(color = Color.Black.copy(alpha = 0.9f), offset = Offset(0f, 1.5f), blurRadius = 4f)
      SubtitleEdgeStyle.OUTLINE -> Shadow(color = Color.Black, offset = Offset(0f, 0f), blurRadius = 6f)
    }
  val secondaryColor =
    if (subtitleStyle.textColor == SubtitleTextColor.YELLOW) {
      Color.White.copy(alpha = 0.94f)
    } else {
      Color(0xFFFFF4C4)
    }

  Box(
    contentAlignment = alignment,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = 24.dp,
          vertical = 0.dp,
        )
        .let { m ->
          if (position == DualSubtitlePosition.TOP) m.padding(top = outerPadding) else m.padding(bottom = outerPadding)
        },
  ) {
    val bgMod =
      if (subtitleStyle.bgOpacityPercent > 0) {
        Modifier
          .background(subtitleStyle.bgColor.toComposeColor(subtitleStyle.bgOpacityPercent), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 4.dp)
      } else {
        Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
      }
    Text(
      text = text,
      color = secondaryColor,
      style =
        TextStyle(
          fontSize = spSize,
          lineHeight = spSize * 1.24f,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          shadow = textShadow,
        ),
      modifier = bgMod,
    )
  }
}

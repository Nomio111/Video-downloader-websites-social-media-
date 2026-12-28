package com.example.videodownloader.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.videodownloader.data.BackupMediaPlaylist
import com.example.videodownloader.data.BackupPlayerPosition
import com.example.videodownloader.data.BackupPlayerSettings
import com.example.videodownloader.data.BackupSeriesPlaybackPref
import com.example.videodownloader.data.BackupVideoBookmark
import com.example.videodownloader.data.DownloadedItem
import com.example.videodownloader.data.PlayerLibraryBackup
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

data class SavedPlayerPosition(
  val positionMs: Long,
  val updatedAtMs: Long,
)

data class RecentExternalMedia(
  val uri: String,
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val lastOpenedMs: Long,
) {
  fun toDownloadedItem(): DownloadedItem =
    DownloadedItem(
      id = ExternalMediaHelper.buildExternalId(uri),
      fileName = fileName,
      contentUri = uri,
      mimeType = mimeType,
      sizeBytes = sizeBytes,
      savedLocation = "",
      dateAddedMs = lastOpenedMs,
    )
}

data class SavedPlayerSettings(
  val playbackSpeed: Float = 1.0f,
  val repeatCycle: RepeatCycle = RepeatCycle.OFF,
  val shuffleEnabled: Boolean = false,
  val resizeMode: Int = RESIZE_FIT,
  val preferSoftwareDecoder: Boolean = false,
  val subtitleFontSize: SubtitleFontSize = SubtitleFontSize.NORMAL,
  val backgroundVideoAudioEnabled: Boolean = true,
  val autoPlayNextEnabled: Boolean = true,
  val volumeBoostPercent: Int = 100,
  val pipControlMode: PipControlMode = PipControlMode.SEEK,
) {
  companion object {
    const val RESIZE_FIT = 0
    const val RESIZE_ZOOM = 1
    const val RESIZE_FILL = 2
  }
}

/** Pure Kotlin rules for saving, restoring, and pruning resume playback positions and settings. */
object PlayerResumePolicy {
  const val MIN_RESUME_POSITION_MS = 5_000L
  const val MIN_DURATION_FOR_RESUME_MS = 20_000L
  const val COMPLETED_RATIO = 0.95
  const val COMPLETED_TAIL_MS = 5_000L
  const val MAX_SAVED_POSITIONS = 100
  const val MAX_RECENT_EXTERNALS = 15
  const val MAX_PLAY_COUNT_ENTRIES = 200

  fun buildKey(itemId: String, contentUri: String): String =
    contentUri.trim().ifEmpty { itemId.trim() }

  fun shouldSavePosition(positionMs: Long, durationMs: Long): Boolean {
    if (positionMs < MIN_RESUME_POSITION_MS) return false
    if (durationMs <= 0L) return true
    if (durationMs < MIN_DURATION_FOR_RESUME_MS) return false
    val withinTail = (durationMs - positionMs) <= COMPLETED_TAIL_MS
    val reachedEndRatio = positionMs >= (durationMs * COMPLETED_RATIO).toLong()
    return !withinTail && !reachedEndRatio
  }

  fun resolveResumePosition(savedPositionMs: Long, durationMs: Long): Long =
    if (shouldSavePosition(savedPositionMs, durationMs)) savedPositionMs else 0L

  fun sanitizeSpeed(speed: Float): Float = PlayerSpeedHelper.snapSpeed(speed)

  fun sanitizeResizeMode(code: Int): Int =
    when (code) {
      SavedPlayerSettings.RESIZE_ZOOM -> SavedPlayerSettings.RESIZE_ZOOM
      SavedPlayerSettings.RESIZE_FILL -> SavedPlayerSettings.RESIZE_FILL
      else -> SavedPlayerSettings.RESIZE_FIT
    }

  fun prunePositions(
    entries: Map<String, SavedPlayerPosition>,
    maxEntries: Int = MAX_SAVED_POSITIONS,
  ): Map<String, SavedPlayerPosition> {
    if (entries.size <= maxEntries) return entries
    return entries.entries
      .sortedByDescending { it.value.updatedAtMs }
      .take(maxEntries)
      .associate { it.key to it.value }
  }

  fun upsertRecentExternal(
    existing: List<RecentExternalMedia>,
    entry: RecentExternalMedia,
    maxEntries: Int = MAX_RECENT_EXTERNALS,
  ): List<RecentExternalMedia> {
    if (entry.uri.isBlank()) return existing
    return (listOf(entry) + existing.filterNot { it.uri == entry.uri })
      .sortedByDescending { it.lastOpenedMs }
      .take(maxEntries)
  }

  fun incrementPlayCount(
    existing: Map<String, Int>,
    key: String,
    maxEntries: Int = MAX_PLAY_COUNT_ENTRIES,
  ): Map<String, Int> {
    if (key.isBlank()) return existing
    val next = LinkedHashMap<String, Int>(existing.size + 1)
    existing.forEach { (k, v) -> if (k != key && v > 0) next[k] = v }
    val updated = (existing[key] ?: 0).coerceAtLeast(0) + 1
    next[key] = updated
    if (next.size <= maxEntries) return next
    val toDrop = next.size - maxEntries
    val trimmed = LinkedHashMap<String, Int>(maxEntries)
    next.entries.drop(toDrop).forEach { trimmed[it.key] = it.value }
    return trimmed
  }
}

/** SharedPreferences-backed storage for player preferences and per-item resume positions. */
class PlaybackPreferencesStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadSettings(): SavedPlayerSettings {
    val repeatCycle =
      if (prefs.contains(KEY_REPEAT_MODE)) {
        RepeatCycle.fromCode(prefs.getInt(KEY_REPEAT_MODE, RepeatCycle.OFF.code))
      } else if (prefs.getBoolean(KEY_LOOPING, false)) {
        RepeatCycle.ONE
      } else {
        RepeatCycle.OFF
      }
    return SavedPlayerSettings(
      playbackSpeed = PlayerResumePolicy.sanitizeSpeed(prefs.getFloat(KEY_SPEED, 1.0f)),
      repeatCycle = repeatCycle,
      shuffleEnabled = prefs.getBoolean(KEY_SHUFFLE, false),
      resizeMode = PlayerResumePolicy.sanitizeResizeMode(prefs.getInt(KEY_RESIZE_CODE, SavedPlayerSettings.RESIZE_FIT)),
      preferSoftwareDecoder = prefs.getBoolean(KEY_SOFTWARE_DECODER, false),
      subtitleFontSize = SubtitleFontSize.fromCode(prefs.getInt(KEY_SUBTITLE_SIZE, SubtitleFontSize.NORMAL.code)),
      backgroundVideoAudioEnabled = prefs.getBoolean(KEY_BACKGROUND_VIDEO_AUDIO, true),
      autoPlayNextEnabled = prefs.getBoolean(KEY_AUTO_PLAY_NEXT, true),
      volumeBoostPercent = VolumeBoostHelper.sanitizePercent(prefs.getInt(KEY_VOLUME_BOOST_PERCENT, 100)),
      pipControlMode = PipControlMode.fromCode(prefs.getInt(KEY_PIP_CONTROL_MODE, PipControlMode.SEEK.code)),
    )
  }

  fun exportBackup(): PlayerLibraryBackup {
    synchronized(PREFS_LOCK) {
      val s = loadSettings()
      val subStyle = loadSubtitleStyle()
      val eq = loadEqualizerSettings()
      val g = loadGestureSettings()
      val ap = loadAutoPauseSettings()
      val seekStep = loadSeekStepSeconds()
      val bookmarksByKey =
        buildMap<String, List<BackupVideoBookmark>> {
          val raw = prefs.getString(KEY_BOOKMARKS_JSON, null)
          if (!raw.isNullOrBlank()) {
            runCatching {
              val root = JSONObject(raw)
              val keys = root.keys()
              while (keys.hasNext()) {
                val key = keys.next()
                val arr = root.optJSONArray(key) ?: continue
                val items =
                  buildList {
                    for (i in 0 until arr.length()) {
                      val obj = arr.optJSONObject(i) ?: continue
                      val id = obj.optString("id", "").trim()
                      if (id.isEmpty()) continue
                      add(
                        BackupVideoBookmark(
                          id = id,
                          positionMs = obj.optLong("pos", 0L).coerceAtLeast(0L),
                          label = obj.optString("label", ""),
                          createdAtMs = obj.optLong("ts", 0L),
                        ),
                      )
                    }
                  }
                if (items.isNotEmpty()) put(key, items)
              }
            }
          }
        }
      val seriesPrefsByKey =
        loadAllSeriesPrefs().mapValues { (_, p) ->
          BackupSeriesPlaybackPref(
            audioLang = p.audioLang,
            audioLabel = p.audioLabel,
            subtitleModeCode = p.subtitleMode.code,
            subtitleLang = p.subtitleLang,
            subtitleLabel = p.subtitleLabel,
            skipOpeningSec = p.skipOpeningSec,
            updatedAtMs = p.updatedAtMs,
          )
        }
      val positionsByKey =
        loadAllPositions().mapValues { (_, p) ->
          BackupPlayerPosition(positionMs = p.positionMs, updatedAtMs = p.updatedAtMs)
        }
      return PlayerLibraryBackup(
        settings =
          BackupPlayerSettings(
            playbackSpeed = s.playbackSpeed,
            repeatCycleCode = s.repeatCycle.code,
            shuffleEnabled = s.shuffleEnabled,
            resizeMode = s.resizeMode,
            preferSoftwareDecoder = s.preferSoftwareDecoder,
            subtitleFontSizeCode = s.subtitleFontSize.code,
            backgroundVideoAudioEnabled = s.backgroundVideoAudioEnabled,
            autoPlayNextEnabled = s.autoPlayNextEnabled,
            volumeBoostPercent = s.volumeBoostPercent,
            pipControlModeCode = s.pipControlMode.code,
            seekStepSeconds = seekStep,
            subtitleTextColorCode = subStyle.textColor.code,
            subtitleBgColorCode = subStyle.bgColor.code,
            subtitleBgOpacityPercent = subStyle.bgOpacityPercent,
            subtitleEdgeStyleCode = subStyle.edgeStyle.code,
            subtitleBottomPaddingPercent = subStyle.bottomPaddingPercent,
            eqEnabled = eq.enabled,
            eqPresetCode = eq.preset.code,
            eqBassBoostStrength = eq.bassBoostStrength,
            eqCustomBandLevelsMb = eq.customBandLevelsMb,
            gestureBrightnessEnabled = g.brightnessSwipeEnabled,
            gestureVolumeEnabled = g.volumeSwipeEnabled,
            gestureSeekEnabled = g.seekSwipeEnabled,
            gestureDoubleTapEnabled = g.doubleTapSeekEnabled,
            gestureLongPress2xEnabled = g.longPressSpeedBoostEnabled,
            gesturePinchZoomEnabled = g.pinchZoomEnabled,
            lockHintAutoHideSeconds = g.lockHintAutoHideSeconds,
            smartRotationEnabled = g.smartRotationEnabled,
            autoPauseOnExit = ap.autoPauseOnExit,
            pauseOnAudioUnplug = ap.pauseOnAudioUnplug,
            autoResumeOnAudioReconnect = ap.autoResumeOnAudioReconnect,
            autoResumeAfterCall = ap.autoResumeAfterCall,
          ),
        playlists =
          loadPlaylists().map { pl ->
            BackupMediaPlaylist(
              id = pl.id,
              name = pl.name,
              itemUris = pl.itemUris,
              createdAtMs = pl.createdAtMs,
            )
          },
        bookmarksByKey = bookmarksByKey,
        seriesPrefsByKey = seriesPrefsByKey,
        watchedUris = loadWatchedUris(),
        positionsByKey = positionsByKey,
        playCountsByKey = loadPlayCounts(),
        folderAliases = loadFolderAliases(),
        hiddenFolderKeys = loadHiddenFolderKeys(),
        pinnedFolderKeys = loadPinnedFolderKeys(),
        recentWatchedUris = loadRecentWatchedUris(),
        hiddenContinueUris = loadHiddenContinueUris(),
        lastWatchedUri = loadLastWatchedUri(),
      )
    }
  }

  fun restoreBackup(backup: PlayerLibraryBackup) {
    synchronized(PREFS_LOCK) {
      val s = backup.settings
      val editor = prefs.edit()
      val repeatCycle = RepeatCycle.fromCode(s.repeatCycleCode)
      editor.putFloat(KEY_SPEED, PlayerResumePolicy.sanitizeSpeed(s.playbackSpeed))
      editor.putInt(KEY_REPEAT_MODE, repeatCycle.code)
      editor.putBoolean(KEY_LOOPING, repeatCycle == RepeatCycle.ONE)
      editor.putBoolean(KEY_SHUFFLE, s.shuffleEnabled)
      editor.putInt(KEY_RESIZE_CODE, PlayerResumePolicy.sanitizeResizeMode(s.resizeMode))
      editor.putBoolean(KEY_SOFTWARE_DECODER, s.preferSoftwareDecoder)
      editor.putInt(KEY_SUBTITLE_SIZE, SubtitleFontSize.fromCode(s.subtitleFontSizeCode).code)
      editor.putBoolean(KEY_BACKGROUND_VIDEO_AUDIO, s.backgroundVideoAudioEnabled)
      editor.putBoolean(KEY_AUTO_PLAY_NEXT, s.autoPlayNextEnabled)
      editor.putInt(KEY_VOLUME_BOOST_PERCENT, VolumeBoostHelper.sanitizePercent(s.volumeBoostPercent))
      editor.putInt(KEY_PIP_CONTROL_MODE, PipControlMode.fromCode(s.pipControlModeCode).code)
      editor.putInt(KEY_SEEK_STEP_SEC, SeekStepHelper.sanitizeStepSeconds(s.seekStepSeconds))
      editor.putInt(KEY_SUBTITLE_TEXT_COLOR, SubtitleTextColor.fromCode(s.subtitleTextColorCode).code)
      editor.putInt(KEY_SUBTITLE_BG_COLOR, SubtitleBgColor.fromCode(s.subtitleBgColorCode).code)
      editor.putInt(KEY_SUBTITLE_BG_OPACITY, SubtitleStyleHelper.sanitizeOpacityPercent(s.subtitleBgOpacityPercent))
      editor.putInt(KEY_SUBTITLE_EDGE_STYLE, SubtitleEdgeStyle.fromCode(s.subtitleEdgeStyleCode).code)
      editor.putInt(KEY_SUBTITLE_BOTTOM_PADDING, SubtitleStyleHelper.sanitizeBottomPaddingPercent(s.subtitleBottomPaddingPercent))
      editor.putBoolean(KEY_EQ_ENABLED, s.eqEnabled)
      editor.putInt(KEY_EQ_PRESET, EqualizerPreset.fromCode(s.eqPresetCode).code)
      editor.putInt(KEY_EQ_BASS_BOOST, EqualizerHelper.sanitizeBassStrength(s.eqBassBoostStrength))
      editor.putString(KEY_EQ_CUSTOM_BANDS, s.eqCustomBandLevelsMb.joinToString(","))
      editor.putBoolean(KEY_GESTURE_BRIGHTNESS, s.gestureBrightnessEnabled)
      editor.putBoolean(KEY_GESTURE_VOLUME, s.gestureVolumeEnabled)
      editor.putBoolean(KEY_GESTURE_SEEK, s.gestureSeekEnabled)
      editor.putBoolean(KEY_GESTURE_DOUBLE_TAP, s.gestureDoubleTapEnabled)
      editor.putBoolean(KEY_GESTURE_LONG_PRESS_2X, s.gestureLongPress2xEnabled)
      editor.putBoolean(KEY_GESTURE_PINCH_ZOOM, s.gesturePinchZoomEnabled)
      editor.putInt(KEY_LOCK_HINT_AUTO_HIDE_SEC, PlayerGestureSettings.sanitizeLockHintSeconds(s.lockHintAutoHideSeconds))
      editor.putBoolean(KEY_SMART_ROTATION, s.smartRotationEnabled)
      editor.putBoolean(KEY_AUTOPAUSE_EXIT, s.autoPauseOnExit)
      editor.putBoolean(KEY_AUTOPAUSE_UNPLUG, s.pauseOnAudioUnplug)
      editor.putBoolean(KEY_AUTORESUME_RECONNECT, s.autoResumeOnAudioReconnect)
      editor.putBoolean(KEY_AUTORESUME_CALL, s.autoResumeAfterCall)

      val playlistsArr = JSONArray()
      backup.playlists.forEach { pl ->
        val urisArr = JSONArray()
        pl.itemUris.forEach { urisArr.put(it) }
        playlistsArr.put(
          JSONObject()
            .put("id", pl.id)
            .put("name", pl.name)
            .put("uris", urisArr)
            .put("ts", pl.createdAtMs),
        )
      }
      editor.putString(KEY_USER_PLAYLISTS_JSON, playlistsArr.toString())

      val bookmarksRoot = JSONObject()
      backup.bookmarksByKey.forEach { (key, list) ->
        val arr = JSONArray()
        list.forEach { bm ->
          arr.put(
            JSONObject()
              .put("id", bm.id)
              .put("pos", bm.positionMs.coerceAtLeast(0L))
              .put("label", bm.label)
              .put("ts", bm.createdAtMs),
          )
        }
        bookmarksRoot.put(key, arr)
      }
      editor.putString(KEY_BOOKMARKS_JSON, bookmarksRoot.toString())

      val seriesRoot = JSONObject()
      backup.seriesPrefsByKey.entries
        .sortedByDescending { it.value.updatedAtMs }
        .take(MAX_SERIES_PREFS)
        .forEach { (key, pref) ->
          seriesRoot.put(
            key,
            JSONObject().apply {
              pref.audioLang?.let { put("audioLang", it) }
              pref.audioLabel?.let { put("audioLabel", it) }
              put("subMode", SeriesSubtitleMode.fromCode(pref.subtitleModeCode).code)
              pref.subtitleLang?.let { put("subLang", it) }
              pref.subtitleLabel?.let { put("subLabel", it) }
              put("skipSec", SeriesPlaybackPref.sanitizeSkipSeconds(pref.skipOpeningSec))
              put("updatedAt", pref.updatedAtMs)
            },
          )
        }
      editor.putString(KEY_SERIES_TRACK_PREFS_JSON, seriesRoot.toString())

      val watchedArr = JSONArray()
      backup.watchedUris.take(MAX_WATCHED_URIS).forEach { watchedArr.put(it) }
      editor.putString(KEY_WATCHED_URIS_JSON, watchedArr.toString())

      val positionsRoot = JSONObject()
      backup.positionsByKey.entries
        .sortedByDescending { it.value.updatedAtMs }
        .take(PlayerResumePolicy.MAX_SAVED_POSITIONS)
        .forEach { (key, pos) ->
          positionsRoot.put(
            key,
            JSONObject()
              .put("pos", pos.positionMs.coerceAtLeast(0L))
              .put("ts", pos.updatedAtMs),
          )
        }
      editor.putString(KEY_POSITIONS_JSON, positionsRoot.toString())

      val countsRoot = JSONObject()
      backup.playCountsByKey.entries
        .take(PlayerResumePolicy.MAX_PLAY_COUNT_ENTRIES)
        .forEach { (key, count) ->
          if (count > 0) countsRoot.put(key, count)
        }
      editor.putString(KEY_PLAY_COUNTS_JSON, countsRoot.toString())

      val aliasesRoot = JSONObject()
      backup.folderAliases.forEach { (k, v) -> aliasesRoot.put(k, v.take(60)) }
      editor.putString(KEY_FOLDER_ALIASES_JSON, aliasesRoot.toString())

      val hiddenFoldersArr = JSONArray()
      backup.hiddenFolderKeys.forEach { hiddenFoldersArr.put(it) }
      editor.putString(KEY_HIDDEN_FOLDER_KEYS_JSON, hiddenFoldersArr.toString())

      val pinnedFoldersArr = JSONArray()
      backup.pinnedFolderKeys.forEach { pinnedFoldersArr.put(it) }
      editor.putString(KEY_PINNED_FOLDER_KEYS_JSON, pinnedFoldersArr.toString())

      val recentArr = JSONArray()
      backup.recentWatchedUris.take(MAX_RECENT_WATCHED_URIS).forEach { recentArr.put(it) }
      editor.putString(KEY_RECENT_WATCHED_URIS_JSON, recentArr.toString())

      val hiddenContinueArr = JSONArray()
      backup.hiddenContinueUris.take(MAX_HIDDEN_CONTINUE_URIS).forEach { hiddenContinueArr.put(it) }
      editor.putString(KEY_HIDDEN_CONTINUE_URIS_JSON, hiddenContinueArr.toString())

      if (backup.lastWatchedUri.isNullOrBlank()) {
        editor.remove(KEY_LAST_WATCHED_URI)
      } else {
        editor.putString(KEY_LAST_WATCHED_URI, backup.lastWatchedUri)
      }

      editor.apply()
    }
  }

  fun savePipControlMode(mode: PipControlMode) {
    prefs.edit().putInt(KEY_PIP_CONTROL_MODE, mode.code).apply()
  }

  fun saveBackgroundVideoAudioEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_BACKGROUND_VIDEO_AUDIO, enabled).apply()
  }

  fun saveAutoPlayNextEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_PLAY_NEXT, enabled).apply()
  }

  fun saveVolumeBoostPercent(percent: Int) {
    prefs.edit().putInt(KEY_VOLUME_BOOST_PERCENT, VolumeBoostHelper.sanitizePercent(percent)).apply()
  }

  fun loadBookmarks(key: String): List<VideoBookmark> {
    if (key.isBlank()) return emptyList()
    val raw = prefs.getString(KEY_BOOKMARKS_JSON, null) ?: return emptyList()
    return runCatching {
      val root = JSONObject(raw)
      val arr = root.optJSONArray(key) ?: return@runCatching emptyList()
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id", "").trim()
          if (id.isEmpty()) continue
          add(
            VideoBookmark(
              id = id,
              positionMs = obj.optLong("pos", 0L).coerceAtLeast(0L),
              label = obj.optString("label", ""),
              createdAtMs = obj.optLong("ts", 0L),
            ),
          )
        }
      }.sortedBy { it.positionMs }
    }.getOrDefault(emptyList())
  }

  fun saveBookmarks(key: String, bookmarks: List<VideoBookmark>) {
    if (key.isBlank()) return
    synchronized(PREFS_LOCK) {
      val raw = prefs.getString(KEY_BOOKMARKS_JSON, null)
      val root = if (raw.isNullOrBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
      if (bookmarks.isEmpty()) {
        root.remove(key)
      } else {
        val arr = JSONArray()
        bookmarks.forEach { bm ->
          arr.put(
            JSONObject()
              .put("id", bm.id)
              .put("pos", bm.positionMs)
              .put("label", bm.label)
              .put("ts", bm.createdAtMs),
          )
        }
        root.put(key, arr)
      }
      prefs.edit().putString(KEY_BOOKMARKS_JSON, root.toString()).apply()
    }
  }

  fun loadWatchedUris(): Set<String> {
    val raw = prefs.getString(KEY_WATCHED_URIS_JSON, null) ?: return emptySet()
    return runCatching {
      val arr = JSONArray(raw)
      buildSet {
        for (i in 0 until arr.length()) {
          val uri = arr.optString(i, "").trim()
          if (uri.isNotEmpty()) add(uri)
        }
      }
    }.getOrDefault(emptySet())
  }

  fun markWatched(uri: String) {
    if (uri.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadWatchedUris()
      if (uri in current) return
      val updated = (listOf(uri) + current).take(MAX_WATCHED_URIS)
      val arr = JSONArray()
      updated.forEach { arr.put(it) }
      prefs.edit().putString(KEY_WATCHED_URIS_JSON, arr.toString()).apply()
    }
  }

  fun toggleWatched(uri: String): Boolean {
    if (uri.isBlank()) return false
    synchronized(PREFS_LOCK) {
      val current = loadWatchedUris().toMutableList()
      val nowWatched =
        if (uri in current) {
          current.removeAll { it == uri }
          false
        } else {
          current.add(0, uri)
          true
        }
      val arr = JSONArray()
      current.take(MAX_WATCHED_URIS).forEach { arr.put(it) }
      prefs.edit().putString(KEY_WATCHED_URIS_JSON, arr.toString()).apply()
      return nowWatched
    }
  }

  fun loadSeriesPref(seriesKey: String): SeriesPlaybackPref? {
    if (seriesKey.isBlank()) return null
    return loadAllSeriesPrefs()[seriesKey]
  }

  fun saveSeriesPref(seriesKey: String, pref: SeriesPlaybackPref) {
    if (seriesKey.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadAllSeriesPrefs().toMutableMap()
      current[seriesKey] = pref.copy(
        skipOpeningSec = SeriesPlaybackPref.sanitizeSkipSeconds(pref.skipOpeningSec),
        updatedAtMs = System.currentTimeMillis(),
      )
      val trimmed =
        if (current.size > MAX_SERIES_PREFS) {
          current.entries
            .sortedByDescending { it.value.updatedAtMs }
            .take(MAX_SERIES_PREFS)
            .associate { it.key to it.value }
        } else {
          current
        }
      val root = JSONObject()
      trimmed.forEach { (key, value) ->
        root.put(
          key,
          JSONObject().apply {
            value.audioLang?.let { put("audioLang", it) }
            value.audioLabel?.let { put("audioLabel", it) }
            put("subMode", value.subtitleMode.code)
            value.subtitleLang?.let { put("subLang", it) }
            value.subtitleLabel?.let { put("subLabel", it) }
            put("skipSec", value.skipOpeningSec)
            put("updatedAt", value.updatedAtMs)
          },
        )
      }
      prefs.edit().putString(KEY_SERIES_TRACK_PREFS_JSON, root.toString()).apply()
    }
  }

  fun updateSeriesAudioPref(seriesKey: String, lang: String?, label: String?) {
    if (seriesKey.isBlank()) return
    val base = loadSeriesPref(seriesKey) ?: SeriesPlaybackPref()
    saveSeriesPref(
      seriesKey,
      base.copy(
        audioLang = SeriesPlaybackHelper.normalizeToken(lang),
        audioLabel = label?.trim()?.takeIf { it.isNotEmpty() },
      ),
    )
  }

  fun updateSeriesSubtitlePref(
    seriesKey: String,
    mode: SeriesSubtitleMode,
    lang: String? = null,
    label: String? = null,
  ) {
    if (seriesKey.isBlank()) return
    val base = loadSeriesPref(seriesKey) ?: SeriesPlaybackPref()
    saveSeriesPref(
      seriesKey,
      base.copy(
        subtitleMode = mode,
        subtitleLang = if (mode == SeriesSubtitleMode.TRACK) SeriesPlaybackHelper.normalizeToken(lang) else null,
        subtitleLabel = if (mode == SeriesSubtitleMode.TRACK) label?.trim()?.takeIf { it.isNotEmpty() } else null,
      ),
    )
  }

  fun updateSeriesSkipOpeningSec(seriesKey: String, seconds: Int) {
    if (seriesKey.isBlank()) return
    val base = loadSeriesPref(seriesKey) ?: SeriesPlaybackPref()
    saveSeriesPref(seriesKey, base.copy(skipOpeningSec = SeriesPlaybackPref.sanitizeSkipSeconds(seconds)))
  }

  private fun loadAllSeriesPrefs(): Map<String, SeriesPlaybackPref> {
    val raw = prefs.getString(KEY_SERIES_TRACK_PREFS_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        val keys = root.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val obj = root.optJSONObject(k) ?: continue
          put(
            k,
            SeriesPlaybackPref(
              audioLang = obj.optString("audioLang", "").takeIf { it.isNotBlank() },
              audioLabel = obj.optString("audioLabel", "").takeIf { it.isNotBlank() },
              subtitleMode = SeriesSubtitleMode.fromCode(obj.optInt("subMode", SeriesSubtitleMode.DEFAULT.code)),
              subtitleLang = obj.optString("subLang", "").takeIf { it.isNotBlank() },
              subtitleLabel = obj.optString("subLabel", "").takeIf { it.isNotBlank() },
              skipOpeningSec =
                SeriesPlaybackPref.sanitizeSkipSeconds(
                  obj.optInt("skipSec", SeriesPlaybackPref.DEFAULT_SKIP_OPENING_SEC),
                ),
              updatedAtMs = obj.optLong("updatedAt", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyMap())
  }

  fun loadFolderAliases(): Map<String, String> {
    val raw = prefs.getString(KEY_FOLDER_ALIASES_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        val keys = root.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = root.optString(k, "").trim()
          if (k.isNotBlank() && v.isNotEmpty()) put(k, v)
        }
      }
    }.getOrDefault(emptyMap())
  }

  fun saveFolderAlias(folderKey: String, alias: String?) {
    if (folderKey.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadFolderAliases().toMutableMap()
      val clean = alias?.trim().orEmpty()
      if (clean.isEmpty()) current.remove(folderKey) else current[folderKey] = clean.take(60)
      val root = JSONObject()
      current.forEach { (k, v) -> root.put(k, v) }
      prefs.edit().putString(KEY_FOLDER_ALIASES_JSON, root.toString()).apply()
    }
  }

  fun loadHiddenFolderKeys(): Set<String> = loadStringSetJson(KEY_HIDDEN_FOLDER_KEYS_JSON)

  fun setFolderHidden(folderKey: String, hidden: Boolean) {
    if (folderKey.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadHiddenFolderKeys().toMutableSet()
      if (hidden) current.add(folderKey) else current.remove(folderKey)
      saveStringSetJson(KEY_HIDDEN_FOLDER_KEYS_JSON, current)
    }
  }

  fun unhideAllFolders() {
    synchronized(PREFS_LOCK) {
      prefs.edit().remove(KEY_HIDDEN_FOLDER_KEYS_JSON).apply()
    }
  }

  fun loadPinnedFolderKeys(): Set<String> = loadStringSetJson(KEY_PINNED_FOLDER_KEYS_JSON)

  fun toggleFolderPinned(folderKey: String): Boolean {
    if (folderKey.isBlank()) return false
    synchronized(PREFS_LOCK) {
      val current = loadPinnedFolderKeys().toMutableSet()
      val nowPinned =
        if (folderKey in current) {
          current.remove(folderKey)
          false
        } else {
          current.add(folderKey)
          true
        }
      saveStringSetJson(KEY_PINNED_FOLDER_KEYS_JSON, current)
      return nowPinned
    }
  }

  private fun loadStringSetJson(key: String): Set<String> {
    val raw = prefs.getString(key, null) ?: return emptySet()
    return runCatching {
      val arr = JSONArray(raw)
      buildSet {
        for (i in 0 until arr.length()) {
          val v = arr.optString(i, "").trim()
          if (v.isNotEmpty()) add(v)
        }
      }
    }.getOrDefault(emptySet())
  }

  private fun saveStringSetJson(key: String, values: Set<String>) {
    val arr = JSONArray()
    values.forEach { arr.put(it) }
    prefs.edit().putString(key, arr.toString()).apply()
  }

  fun hasPromptedPlayerShortcut(): Boolean =
    prefs.getBoolean(KEY_PLAYER_SHORTCUT_PROMPTED, false)

  fun markPlayerShortcutPrompted() {
    prefs.edit().putBoolean(KEY_PLAYER_SHORTCUT_PROMPTED, true).apply()
  }

  fun savePreferSoftwareDecoder(prefer: Boolean) {
    prefs.edit().putBoolean(KEY_SOFTWARE_DECODER, prefer).apply()
  }

  fun saveSubtitleFontSize(size: SubtitleFontSize) {
    prefs.edit().putInt(KEY_SUBTITLE_SIZE, size.code).apply()
  }

  fun loadSubtitleStyle(): SubtitleStyleSettings =
    SubtitleStyleSettings(
      textColor =
        SubtitleTextColor.fromCode(
          prefs.getInt(KEY_SUBTITLE_TEXT_COLOR, SubtitleTextColor.WHITE.code),
        ),
      bgColor =
        SubtitleBgColor.fromCode(
          prefs.getInt(KEY_SUBTITLE_BG_COLOR, SubtitleBgColor.BLACK.code),
        ),
      bgOpacityPercent =
        SubtitleStyleHelper.sanitizeOpacityPercent(
          prefs.getInt(KEY_SUBTITLE_BG_OPACITY, SubtitleStyleSettings.DEFAULT_BG_OPACITY_PERCENT),
        ),
      edgeStyle =
        SubtitleEdgeStyle.fromCode(
          prefs.getInt(KEY_SUBTITLE_EDGE_STYLE, SubtitleEdgeStyle.OUTLINE.code),
        ),
      bottomPaddingPercent =
        SubtitleStyleHelper.sanitizeBottomPaddingPercent(
          prefs.getInt(KEY_SUBTITLE_BOTTOM_PADDING, SubtitleStyleSettings.DEFAULT_BOTTOM_PADDING_PERCENT),
        ),
    )

  fun saveSubtitleStyle(style: SubtitleStyleSettings) {
    prefs.edit()
      .putInt(KEY_SUBTITLE_TEXT_COLOR, style.textColor.code)
      .putInt(KEY_SUBTITLE_BG_COLOR, style.bgColor.code)
      .putInt(KEY_SUBTITLE_BG_OPACITY, SubtitleStyleHelper.sanitizeOpacityPercent(style.bgOpacityPercent))
      .putInt(KEY_SUBTITLE_EDGE_STYLE, style.edgeStyle.code)
      .putInt(KEY_SUBTITLE_BOTTOM_PADDING, SubtitleStyleHelper.sanitizeBottomPaddingPercent(style.bottomPaddingPercent))
      .apply()
  }

  fun loadOpenSubtitlesApiKey(): String = prefs.getString(KEY_OPENSUBTITLES_API_KEY, "").orEmpty()

  fun saveOpenSubtitlesApiKey(apiKey: String) {
    prefs.edit().putString(KEY_OPENSUBTITLES_API_KEY, apiKey.trim()).apply()
  }

  fun loadOnlineSubtitleLang(): String = prefs.getString(KEY_ONLINE_SUBTITLE_LANG, "ru").orEmpty().ifBlank { "ru" }

  fun saveOnlineSubtitleLang(lang: String) {
    prefs.edit().putString(KEY_ONLINE_SUBTITLE_LANG, lang.trim().lowercase()).apply()
  }

  fun loadEqualizerSettings(): EqualizerSettings {
    val enabled = prefs.getBoolean(KEY_EQ_ENABLED, false)
    val preset = EqualizerPreset.fromCode(prefs.getInt(KEY_EQ_PRESET, EqualizerPreset.NORMAL.code))
    val bass = EqualizerHelper.sanitizeBassStrength(prefs.getInt(KEY_EQ_BASS_BOOST, 0))
    val rawBands = prefs.getString(KEY_EQ_CUSTOM_BANDS, "").orEmpty()
    val bands =
      if (rawBands.isBlank()) {
        emptyList()
      } else {
        rawBands.split(',').mapNotNull { it.trim().toIntOrNull() }
      }
    return EqualizerSettings(
      enabled = enabled,
      preset = preset,
      customBandLevelsMb = bands,
      bassBoostStrength = bass,
    )
  }

  fun saveEqualizerSettings(settings: EqualizerSettings) {
    prefs.edit()
      .putBoolean(KEY_EQ_ENABLED, settings.enabled)
      .putInt(KEY_EQ_PRESET, settings.preset.code)
      .putInt(KEY_EQ_BASS_BOOST, EqualizerHelper.sanitizeBassStrength(settings.bassBoostStrength))
      .putString(KEY_EQ_CUSTOM_BANDS, settings.customBandLevelsMb.joinToString(","))
      .apply()
  }

  fun loadSeekStepSeconds(): Int =
    SeekStepHelper.sanitizeStepSeconds(prefs.getInt(KEY_SEEK_STEP_SEC, SeekStepHelper.DEFAULT_STEP_SECONDS))

  fun saveSeekStepSeconds(seconds: Int) {
    prefs.edit().putInt(KEY_SEEK_STEP_SEC, SeekStepHelper.sanitizeStepSeconds(seconds)).apply()
  }

  fun loadGestureSettings(): PlayerGestureSettings =
    PlayerGestureSettings(
      brightnessSwipeEnabled = prefs.getBoolean(KEY_GESTURE_BRIGHTNESS, true),
      volumeSwipeEnabled = prefs.getBoolean(KEY_GESTURE_VOLUME, true),
      seekSwipeEnabled = prefs.getBoolean(KEY_GESTURE_SEEK, true),
      doubleTapSeekEnabled = prefs.getBoolean(KEY_GESTURE_DOUBLE_TAP, true),
      longPressSpeedBoostEnabled = prefs.getBoolean(KEY_GESTURE_LONG_PRESS_2X, true),
      pinchZoomEnabled = prefs.getBoolean(KEY_GESTURE_PINCH_ZOOM, true),
      lockHintAutoHideSeconds =
        PlayerGestureSettings.sanitizeLockHintSeconds(
          prefs.getInt(KEY_LOCK_HINT_AUTO_HIDE_SEC, PlayerGestureSettings.DEFAULT_LOCK_HINT_SECONDS),
        ),
      smartRotationEnabled = prefs.getBoolean(KEY_SMART_ROTATION, true),
    )

  fun saveGestureSettings(settings: PlayerGestureSettings) {
    prefs.edit()
      .putBoolean(KEY_GESTURE_BRIGHTNESS, settings.brightnessSwipeEnabled)
      .putBoolean(KEY_GESTURE_VOLUME, settings.volumeSwipeEnabled)
      .putBoolean(KEY_GESTURE_SEEK, settings.seekSwipeEnabled)
      .putBoolean(KEY_GESTURE_DOUBLE_TAP, settings.doubleTapSeekEnabled)
      .putBoolean(KEY_GESTURE_LONG_PRESS_2X, settings.longPressSpeedBoostEnabled)
      .putBoolean(KEY_GESTURE_PINCH_ZOOM, settings.pinchZoomEnabled)
      .putInt(
        KEY_LOCK_HINT_AUTO_HIDE_SEC,
        PlayerGestureSettings.sanitizeLockHintSeconds(settings.lockHintAutoHideSeconds),
      )
      .putBoolean(KEY_SMART_ROTATION, settings.smartRotationEnabled)
      .apply()
  }

  fun loadAutoPauseSettings(): PlayerAutoPauseSettings =
    PlayerAutoPauseSettings(
      autoPauseOnExit = prefs.getBoolean(KEY_AUTOPAUSE_EXIT, false),
      pauseOnAudioUnplug = prefs.getBoolean(KEY_AUTOPAUSE_UNPLUG, true),
      autoResumeOnAudioReconnect = prefs.getBoolean(KEY_AUTORESUME_RECONNECT, false),
      autoResumeAfterCall = prefs.getBoolean(KEY_AUTORESUME_CALL, true),
    )

  fun saveAutoPauseSettings(settings: PlayerAutoPauseSettings) {
    prefs.edit()
      .putBoolean(KEY_AUTOPAUSE_EXIT, settings.autoPauseOnExit)
      .putBoolean(KEY_AUTOPAUSE_UNPLUG, settings.pauseOnAudioUnplug)
      .putBoolean(KEY_AUTORESUME_RECONNECT, settings.autoResumeOnAudioReconnect)
      .putBoolean(KEY_AUTORESUME_CALL, settings.autoResumeAfterCall)
      .apply()
  }

  fun loadPlayCounts(): Map<String, Int> {
    val raw = prefs.getString(KEY_PLAY_COUNTS_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      val out = linkedMapOf<String, Int>()
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val count = root.optInt(k, 0)
        if (count > 0) out[k] = count
      }
      out
    }.getOrDefault(emptyMap())
  }

  fun incrementPlayCount(key: String): Int {
    if (key.isBlank()) return 0
    synchronized(PREFS_LOCK) {
      val updated = PlayerResumePolicy.incrementPlayCount(loadPlayCounts(), key)
      val root = JSONObject()
      updated.forEach { (k, v) -> root.put(k, v) }
      prefs.edit().putString(KEY_PLAY_COUNTS_JSON, root.toString()).apply()
      return updated[key] ?: 1
    }
  }

  fun loadRecentExternals(): List<DownloadedItem> =
    loadRecentExternalRecords().map { it.toDownloadedItem() }

  fun recordRecentExternal(item: DownloadedItem, nowMs: Long = System.currentTimeMillis()) {
    if (item.contentUri.isBlank()) return
    synchronized(PREFS_LOCK) {
      val entry =
        RecentExternalMedia(
          uri = item.contentUri,
          fileName = item.fileName,
          mimeType = item.mimeType,
          sizeBytes = item.sizeBytes,
          lastOpenedMs = nowMs,
        )
      val updated = PlayerResumePolicy.upsertRecentExternal(loadRecentExternalRecords(), entry)
      persistRecentExternalRecords(updated)
    }
  }

  fun clearRecentExternals() {
    prefs.edit().remove(KEY_RECENT_EXTERNALS_JSON).apply()
  }

  private fun loadRecentExternalRecords(): List<RecentExternalMedia> {
    val raw = prefs.getString(KEY_RECENT_EXTERNALS_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val uri = obj.optString("uri", "").trim()
          if (uri.isEmpty()) continue
          add(
            RecentExternalMedia(
              uri = uri,
              fileName = obj.optString("name", "Media file"),
              mimeType = obj.optString("mime", "video/*"),
              sizeBytes = obj.optLong("size", 0L).coerceAtLeast(0L),
              lastOpenedMs = obj.optLong("ts", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun persistRecentExternalRecords(list: List<RecentExternalMedia>) {
    val arr = JSONArray()
    list.forEach { entry ->
      arr.put(
        JSONObject()
          .put("uri", entry.uri)
          .put("name", entry.fileName)
          .put("mime", entry.mimeType)
          .put("size", entry.sizeBytes)
          .put("ts", entry.lastOpenedMs),
      )
    }
    prefs.edit().putString(KEY_RECENT_EXTERNALS_JSON, arr.toString()).apply()
  }

  fun savePlaybackSpeed(speed: Float) {
    prefs.edit().putFloat(KEY_SPEED, PlayerResumePolicy.sanitizeSpeed(speed)).apply()
  }

  fun saveRepeatCycle(cycle: RepeatCycle) {
    prefs.edit()
      .putInt(KEY_REPEAT_MODE, cycle.code)
      .putBoolean(KEY_LOOPING, cycle == RepeatCycle.ONE)
      .apply()
  }

  fun saveShuffleEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SHUFFLE, enabled).apply()
  }

  fun saveResizeModeCode(code: Int) {
    prefs.edit().putInt(KEY_RESIZE_CODE, PlayerResumePolicy.sanitizeResizeMode(code)).apply()
  }

  fun loadPosition(key: String): Long {
    if (key.isBlank()) return 0L
    val saved = loadAllPositions()[key]?.positionMs ?: return 0L
    return if (saved >= PlayerResumePolicy.MIN_RESUME_POSITION_MS) saved else 0L
  }

  fun loadPositionMap(): Map<String, Long> =
    loadAllPositions().mapValues { it.value.positionMs }

  fun loadPositionUpdatedAtMap(): Map<String, Long> =
    loadAllPositions().mapValues { it.value.updatedAtMs }

  fun loadLastWatchedUri(): String? =
    prefs.getString(KEY_LAST_WATCHED_URI, null)?.takeIf { it.isNotBlank() }

  fun loadRecentWatchedUris(): List<String> {
    val raw = prefs.getString(KEY_RECENT_WATCHED_URIS_JSON, null)
    val parsed =
      if (raw.isNullOrBlank()) {
        emptyList()
      } else {
        runCatching {
          val arr = JSONArray(raw)
          buildList {
            for (i in 0 until arr.length()) {
              val uri = arr.optString(i, "").trim()
              if (uri.isNotEmpty() && uri !in this) add(uri)
            }
          }
        }.getOrDefault(emptyList())
      }
    return parsed.ifEmpty { listOfNotNull(loadLastWatchedUri()) }
  }

  fun loadHiddenContinueUris(): Set<String> {
    val raw = prefs.getString(KEY_HIDDEN_CONTINUE_URIS_JSON, null) ?: return emptySet()
    return runCatching {
      val arr = JSONArray(raw)
      buildSet {
        for (i in 0 until arr.length()) {
          val uri = arr.optString(i, "").trim()
          if (uri.isNotEmpty()) add(uri)
        }
      }
    }.getOrDefault(emptySet())
  }

  fun hideFromContinueWatching(uri: String) {
    if (uri.isBlank()) return
    synchronized(PREFS_LOCK) {
      val updatedRecent = loadRecentWatchedUris().filterNot { it == uri }
      val recentArr = JSONArray()
      updatedRecent.forEach { recentArr.put(it) }
      val updatedHidden =
        (listOf(uri) + loadHiddenContinueUris().filterNot { it == uri })
          .take(MAX_HIDDEN_CONTINUE_URIS)
      val hiddenArr = JSONArray()
      updatedHidden.forEach { hiddenArr.put(it) }
      val editor =
        prefs.edit()
          .putString(KEY_RECENT_WATCHED_URIS_JSON, recentArr.toString())
          .putString(KEY_HIDDEN_CONTINUE_URIS_JSON, hiddenArr.toString())
      if (loadLastWatchedUri() == uri) {
        editor.remove(KEY_LAST_WATCHED_URI)
      }
      editor.apply()
    }
  }

  fun saveLastWatchedUri(uri: String) {
    if (uri.isBlank()) return
    synchronized(PREFS_LOCK) {
      val updated =
        (listOf(uri) + loadRecentWatchedUris().filterNot { it == uri })
          .take(MAX_RECENT_WATCHED_URIS)
      val arr = JSONArray()
      updated.forEach { arr.put(it) }
      val editor =
        prefs.edit()
          .putString(KEY_LAST_WATCHED_URI, uri)
          .putString(KEY_RECENT_WATCHED_URIS_JSON, arr.toString())
      val hidden = loadHiddenContinueUris()
      if (uri in hidden) {
        val hiddenArr = JSONArray()
        hidden.filterNot { it == uri }.forEach { hiddenArr.put(it) }
        editor.putString(KEY_HIDDEN_CONTINUE_URIS_JSON, hiddenArr.toString())
      }
      editor.apply()
    }
  }

  fun loadPlaylists(): List<UserMediaPlaylist> {
    val raw = prefs.getString(KEY_USER_PLAYLISTS_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id", "").trim()
          val name = obj.optString("name", "").trim()
          if (id.isEmpty() || name.isEmpty()) continue
          val urisArr = obj.optJSONArray("uris")
          val uris =
            buildList {
              if (urisArr != null) {
                for (j in 0 until urisArr.length()) {
                  val u = urisArr.optString(j, "").trim()
                  if (u.isNotEmpty()) add(u)
                }
              }
            }
          add(
            UserMediaPlaylist(
              id = id,
              name = name,
              itemUris = uris,
              createdAtMs = obj.optLong("ts", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun savePlaylists(playlists: List<UserMediaPlaylist>) {
    val arr = JSONArray()
    playlists.forEach { pl ->
      val urisArr = JSONArray()
      pl.itemUris.forEach { urisArr.put(it) }
      arr.put(
        JSONObject()
          .put("id", pl.id)
          .put("name", pl.name)
          .put("uris", urisArr)
          .put("ts", pl.createdAtMs),
      )
    }
    prefs.edit().putString(KEY_USER_PLAYLISTS_JSON, arr.toString()).apply()
  }

  fun savePositionAsync(key: String, positionMs: Long, durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
    if (key.isBlank()) return
    SAVE_EXECUTOR.execute {
      savePosition(key = key, positionMs = positionMs, durationMs = durationMs, nowMs = nowMs)
    }
  }

  fun savePosition(key: String, positionMs: Long, durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
    if (key.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadAllPositions().toMutableMap()
      if (PlayerResumePolicy.shouldSavePosition(positionMs, durationMs)) {
        current[key] = SavedPlayerPosition(positionMs = positionMs, updatedAtMs = nowMs)
        persistAllPositions(PlayerResumePolicy.prunePositions(current))
      } else if (current.remove(key) != null) {
        persistAllPositions(current)
      }
    }
  }

  fun clearPosition(key: String) {
    if (key.isBlank()) return
    synchronized(PREFS_LOCK) {
      val current = loadAllPositions().toMutableMap()
      if (current.remove(key) != null) {
        persistAllPositions(current)
      }
    }
  }

  private fun loadAllPositions(): Map<String, SavedPlayerPosition> {
    val raw = prefs.getString(KEY_POSITIONS_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      val result = linkedMapOf<String, SavedPlayerPosition>()
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val obj = root.optJSONObject(k) ?: continue
        val pos = obj.optLong("pos", 0L)
        val ts = obj.optLong("ts", 0L)
        if (pos >= PlayerResumePolicy.MIN_RESUME_POSITION_MS) {
          result[k] = SavedPlayerPosition(positionMs = pos, updatedAtMs = ts)
        }
      }
      result
    }.getOrDefault(emptyMap())
  }

  private fun persistAllPositions(map: Map<String, SavedPlayerPosition>) {
    val root = JSONObject()
    map.forEach { (k, v) ->
      root.put(
        k,
        JSONObject()
          .put("pos", v.positionMs)
          .put("ts", v.updatedAtMs),
      )
    }
    prefs.edit().putString(KEY_POSITIONS_JSON, root.toString()).apply()
  }

  companion object {
    private val SAVE_EXECUTOR = Executors.newSingleThreadExecutor()
    private const val PREFS_NAME = "in_app_player_prefs"
    private const val KEY_SPEED = "playback_speed"
    private const val KEY_LOOPING = "is_looping"
    private const val KEY_REPEAT_MODE = "repeat_mode_code"
    private const val KEY_SHUFFLE = "shuffle_enabled"
    private const val KEY_RESIZE_CODE = "resize_mode_code"
    private const val KEY_SOFTWARE_DECODER = "prefer_software_decoder"
    private const val KEY_SUBTITLE_SIZE = "subtitle_font_size_code"
    private const val KEY_SUBTITLE_TEXT_COLOR = "subtitle_text_color_code"
    private const val KEY_SUBTITLE_BG_COLOR = "subtitle_bg_color_code"
    private const val KEY_SUBTITLE_BG_OPACITY = "subtitle_bg_opacity_v2_pct"
    private const val KEY_SUBTITLE_EDGE_STYLE = "subtitle_edge_style_v2_code"
    private const val KEY_SUBTITLE_BOTTOM_PADDING = "subtitle_bottom_padding_pct"
    private const val KEY_OPENSUBTITLES_API_KEY = "opensubtitles_api_key"
    private const val KEY_ONLINE_SUBTITLE_LANG = "online_subtitle_lang"
    private const val KEY_EQ_ENABLED = "audio_eq_enabled"
    private const val KEY_EQ_PRESET = "audio_eq_preset_code"
    private const val KEY_EQ_BASS_BOOST = "audio_eq_bass_boost"
    private const val KEY_EQ_CUSTOM_BANDS = "audio_eq_custom_bands"
    private const val KEY_SEEK_STEP_SEC = "player_seek_step_seconds"
    private const val KEY_GESTURE_BRIGHTNESS = "player_gesture_brightness"
    private const val KEY_GESTURE_VOLUME = "player_gesture_volume"
    private const val KEY_GESTURE_SEEK = "player_gesture_seek"
    private const val KEY_GESTURE_DOUBLE_TAP = "player_gesture_double_tap"
    private const val KEY_GESTURE_LONG_PRESS_2X = "player_gesture_long_press_2x"
    private const val KEY_GESTURE_PINCH_ZOOM = "player_gesture_pinch_zoom"
    private const val KEY_LOCK_HINT_AUTO_HIDE_SEC = "player_lock_hint_auto_hide_sec"
    private const val KEY_SMART_ROTATION = "player_smart_rotation"
    private const val KEY_AUTOPAUSE_EXIT = "player_autopause_on_exit"
    private const val KEY_AUTOPAUSE_UNPLUG = "player_autopause_on_unplug"
    private const val KEY_AUTORESUME_RECONNECT = "player_autoresume_on_reconnect"
    private const val KEY_AUTORESUME_CALL = "player_autoresume_after_call"
    private const val KEY_BACKGROUND_VIDEO_AUDIO = "background_video_audio_enabled"
    private const val KEY_AUTO_PLAY_NEXT = "auto_play_next_enabled"
    private const val KEY_VOLUME_BOOST_PERCENT = "volume_boost_percent"
    private const val KEY_PIP_CONTROL_MODE = "pip_control_mode"
    private const val KEY_BOOKMARKS_JSON = "video_bookmarks_json"
    private const val KEY_WATCHED_URIS_JSON = "watched_media_uris_json"
    private const val MAX_WATCHED_URIS = 300
    private const val KEY_FOLDER_ALIASES_JSON = "folder_aliases_json"
    private const val KEY_HIDDEN_FOLDER_KEYS_JSON = "hidden_folder_keys_json"
    private const val KEY_PINNED_FOLDER_KEYS_JSON = "pinned_folder_keys_json"
    private const val KEY_PLAYER_SHORTCUT_PROMPTED = "player_shortcut_prompted"
    private const val KEY_PLAY_COUNTS_JSON = "play_counts_json"
    private const val KEY_RECENT_EXTERNALS_JSON = "recent_externals_json"
    private const val KEY_POSITIONS_JSON = "resume_positions_json"
    private const val KEY_LAST_WATCHED_URI = "last_watched_uri"
    private const val KEY_RECENT_WATCHED_URIS_JSON = "recent_watched_uris_json"
    private const val MAX_RECENT_WATCHED_URIS = 20
    private const val KEY_HIDDEN_CONTINUE_URIS_JSON = "hidden_continue_uris_json"
    private const val MAX_HIDDEN_CONTINUE_URIS = 50
    private const val KEY_USER_PLAYLISTS_JSON = "user_media_playlists_json"
    private const val KEY_SERIES_TRACK_PREFS_JSON = "series_track_prefs_json"
    private const val MAX_SERIES_PREFS = 100
    private val PREFS_LOCK = Any()

    @OptIn(UnstableApi::class)
    fun resizeCodeToFrameMode(code: Int): Int =
      when (code) {
        SavedPlayerSettings.RESIZE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        SavedPlayerSettings.RESIZE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
      }

    @OptIn(UnstableApi::class)
    fun frameModeToResizeCode(frameMode: Int): Int =
      when (frameMode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> SavedPlayerSettings.RESIZE_ZOOM
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> SavedPlayerSettings.RESIZE_FILL
        else -> SavedPlayerSettings.RESIZE_FIT
      }
  }
}

package com.example.videodownloader.ui.player

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import com.example.videodownloader.R

enum class PipControlMode(val code: Int) {
  SEEK(0),
  PLAYLIST(1),
  MUTE_AND_SKIP(2);

  fun next(): PipControlMode =
    when (this) {
      SEEK -> PLAYLIST
      PLAYLIST -> MUTE_AND_SKIP
      MUTE_AND_SKIP -> SEEK
    }

  companion object {
    fun fromCode(code: Int): PipControlMode = entries.firstOrNull { it.code == code } ?: SEEK
  }
}

internal object PlayerPipActionsHelper {
  const val ACTION_PIP_CONTROL = "com.example.videodownloader.action.PIP_CONTROL"
  const val EXTRA_PIP_COMMAND = "pip_command"

  const val CMD_REWIND_10 = 1
  const val CMD_TOGGLE_PLAY = 2
  const val CMD_FORWARD_10 = 3
  const val CMD_PREV = 4
  const val CMD_NEXT = 5
  const val CMD_TOGGLE_MUTE = 6
  const val CMD_CLOSE_PIP = 7

  private const val MIN_ASPECT = 0.42f
  private const val MAX_ASPECT = 2.38f

  fun computeSafeAspectRatio(width: Int, height: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 16 to 9
    val ratio = width.toFloat() / height.toFloat()
    return if (ratio in MIN_ASPECT..MAX_ASPECT) width to height else 16 to 9
  }

  /**
   * Computes the letterboxed/pillarboxed video rectangle inside a container rect so Android's
   * PiP transition morphs smoothly from the visible video frame instead of the black bars.
   */
  fun computeFittedRectBounds(
    left: Int,
    top: Int,
    right: Int,
    bottom: Int,
    videoWidth: Int,
    videoHeight: Int,
  ): IntArray? {
    val cw = right - left
    val ch = bottom - top
    if (cw <= 0 || ch <= 0) return null
    val (safeW, safeH) = computeSafeAspectRatio(videoWidth, videoHeight)
    val videoAspect = safeW.toFloat() / safeH.toFloat()
    val containerAspect = cw.toFloat() / ch.toFloat()
    return if (containerAspect > videoAspect) {
      // Pillarbox (black bars on left/right)
      val fittedW = (ch * videoAspect).toInt().coerceIn(1, cw)
      val l = left + (cw - fittedW) / 2
      intArrayOf(l, top, l + fittedW, bottom)
    } else {
      // Letterbox (black bars on top/bottom)
      val fittedH = (cw / videoAspect).toInt().coerceIn(1, ch)
      val t = top + (ch - fittedH) / 2
      intArrayOf(left, t, right, t + fittedH)
    }
  }

  fun computeFittedSourceRect(
    containerRect: Rect?,
    videoWidth: Int,
    videoHeight: Int,
  ): Rect? {
    containerRect ?: return null
    val b =
      computeFittedRectBounds(
        containerRect.left,
        containerRect.top,
        containerRect.right,
        containerRect.bottom,
        videoWidth,
        videoHeight,
      ) ?: return null
    return Rect(b[0], b[1], b[2], b[3])
  }

  /**
   * Pure Kotlin planner choosing which PiP RemoteAction commands to display based on the
   * device's max action count (3 on most phones, 4-5 on tablets/foldables) and user preset.
   */
  fun resolveActionCommands(
    maxActions: Int,
    hasPlaylist: Boolean,
    preferredMode: PipControlMode,
  ): List<Int> {
    val cap = maxActions.coerceAtLeast(1)
    if (cap == 1) return listOf(CMD_TOGGLE_PLAY)
    if (cap == 2) return listOf(CMD_TOGGLE_PLAY, CMD_FORWARD_10)
    if (cap >= 5 && hasPlaylist) {
      return if (preferredMode == PipControlMode.MUTE_AND_SKIP) {
        listOf(CMD_PREV, CMD_TOGGLE_MUTE, CMD_TOGGLE_PLAY, CMD_FORWARD_10, CMD_NEXT)
      } else {
        listOf(CMD_PREV, CMD_REWIND_10, CMD_TOGGLE_PLAY, CMD_FORWARD_10, CMD_NEXT)
      }
    }
    if (cap >= 4) {
      return if (hasPlaylist && preferredMode == PipControlMode.PLAYLIST) {
        listOf(CMD_PREV, CMD_TOGGLE_PLAY, CMD_NEXT, CMD_TOGGLE_MUTE)
      } else {
        listOf(CMD_REWIND_10, CMD_TOGGLE_PLAY, CMD_FORWARD_10, CMD_TOGGLE_MUTE)
      }
    }
    return when (preferredMode) {
      PipControlMode.PLAYLIST ->
        if (hasPlaylist) {
          listOf(CMD_PREV, CMD_TOGGLE_PLAY, CMD_NEXT)
        } else {
          listOf(CMD_REWIND_10, CMD_TOGGLE_PLAY, CMD_FORWARD_10)
        }
      PipControlMode.MUTE_AND_SKIP -> listOf(CMD_TOGGLE_MUTE, CMD_TOGGLE_PLAY, CMD_FORWARD_10)
      PipControlMode.SEEK -> listOf(CMD_REWIND_10, CMD_TOGGLE_PLAY, CMD_FORWARD_10)
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  fun buildPipParams(
    context: Context,
    activity: Activity?,
    title: String?,
    videoWidth: Int,
    videoHeight: Int,
    isPlaying: Boolean,
    isMuted: Boolean,
    hasPlaylist: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    preferredMode: PipControlMode,
    autoEnterEnabled: Boolean = false,
    sourceRectHint: Rect? = null,
    seekStepSeconds: Int = SeekStepHelper.DEFAULT_STEP_SECONDS,
  ): PictureInPictureParams {
    val (w, h) = computeSafeAspectRatio(videoWidth, videoHeight)
    val maxActions = runCatching { activity?.maxNumPictureInPictureActions ?: 3 }.getOrDefault(3)
    val commands =
      resolveActionCommands(
        maxActions = maxActions,
        hasPlaylist = hasPlaylist,
        preferredMode = preferredMode,
      )
    val actions =
      commands.map { cmd ->
        when (cmd) {
          CMD_PREV ->
            createAction(
              context = context,
              command = CMD_PREV,
              iconRes = R.drawable.ic_pip_skip_previous,
              title = context.getString(R.string.player_previous),
              enabled = canPrev,
            )
          CMD_REWIND_10 ->
            createAction(
              context = context,
              command = CMD_REWIND_10,
              iconRes = R.drawable.ic_pip_replay_10,
              title = context.getString(R.string.player_pip_rewind_sec, seekStepSeconds),
            )
          CMD_TOGGLE_PLAY ->
            createAction(
              context = context,
              command = CMD_TOGGLE_PLAY,
              iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
              title =
                context.getString(
                  if (isPlaying) R.string.player_pip_pause else R.string.player_pip_play,
                ),
            )
          CMD_FORWARD_10 ->
            createAction(
              context = context,
              command = CMD_FORWARD_10,
              iconRes = R.drawable.ic_pip_forward_10,
              title = context.getString(R.string.player_pip_forward_sec, seekStepSeconds),
            )
          CMD_NEXT ->
            createAction(
              context = context,
              command = CMD_NEXT,
              iconRes = R.drawable.ic_pip_skip_next,
              title = context.getString(R.string.player_next),
              enabled = canNext,
            )
          CMD_TOGGLE_MUTE ->
            createAction(
              context = context,
              command = CMD_TOGGLE_MUTE,
              iconRes = if (isMuted) android.R.drawable.ic_lock_silent_mode else android.R.drawable.ic_lock_silent_mode_off,
              title = context.getString(if (isMuted) R.string.player_pip_unmute else R.string.player_mute),
            )
          else ->
            createAction(
              context = context,
              command = CMD_TOGGLE_PLAY,
              iconRes = R.drawable.ic_pip_play,
              title = context.getString(R.string.player_pip_play),
            )
        }
      }
    val builder =
      PictureInPictureParams.Builder()
        .setAspectRatio(Rational(w, h))
        .setActions(actions)
    if (sourceRectHint != null && !sourceRectHint.isEmpty) {
      builder.setSourceRectHint(sourceRectHint)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      builder.setSeamlessResizeEnabled(true)
      builder.setAutoEnterEnabled(autoEnterEnabled)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (!title.isNullOrBlank()) {
        builder.setTitle(title)
      }
      builder.setCloseAction(
        createAction(
          context = context,
          command = CMD_CLOSE_PIP,
          iconRes = android.R.drawable.ic_menu_close_clear_cancel,
          title = context.getString(R.string.action_close),
        ),
      )
    }
    return builder.build()
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun createAction(
    context: Context,
    command: Int,
    iconRes: Int,
    title: String,
    enabled: Boolean = true,
  ): RemoteAction {
    val intent =
      Intent(ACTION_PIP_CONTROL).apply {
        setPackage(context.packageName)
        putExtra(EXTRA_PIP_COMMAND, command)
      }
    val flags =
      PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
    val pendingIntent = PendingIntent.getBroadcast(context, command, intent, flags)
    return RemoteAction(Icon.createWithResource(context, iconRes), title, title, pendingIntent).apply {
      isEnabled = enabled
    }
  }
}

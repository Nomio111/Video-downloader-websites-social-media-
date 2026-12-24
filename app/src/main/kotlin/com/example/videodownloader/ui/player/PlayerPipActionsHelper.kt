package com.example.videodownloader.ui.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import com.example.videodownloader.R

internal object PlayerPipActionsHelper {
  const val ACTION_PIP_CONTROL = "com.example.videodownloader.action.PIP_CONTROL"
  const val EXTRA_PIP_COMMAND = "pip_command"
  const val CMD_REWIND_10 = 1
  const val CMD_TOGGLE_PLAY = 2
  const val CMD_FORWARD_10 = 3

  private const val MIN_ASPECT = 0.42f
  private const val MAX_ASPECT = 2.38f

  fun computeSafeAspectRatio(width: Int, height: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 16 to 9
    val ratio = width.toFloat() / height.toFloat()
    return if (ratio in MIN_ASPECT..MAX_ASPECT) width to height else 16 to 9
  }

  @RequiresApi(Build.VERSION_CODES.O)
  fun buildPipParams(
    context: Context,
    videoWidth: Int,
    videoHeight: Int,
    isPlaying: Boolean,
  ): PictureInPictureParams {
    val (w, h) = computeSafeAspectRatio(videoWidth, videoHeight)
    val actions =
      listOf(
        createAction(
          context = context,
          command = CMD_REWIND_10,
          iconRes = android.R.drawable.ic_media_rew,
          title = context.getString(R.string.player_rewind_10),
        ),
        createAction(
          context = context,
          command = CMD_TOGGLE_PLAY,
          iconRes = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
          title =
            context.getString(
              if (isPlaying) R.string.player_pip_pause else R.string.player_pip_play,
            ),
        ),
        createAction(
          context = context,
          command = CMD_FORWARD_10,
          iconRes = android.R.drawable.ic_media_ff,
          title = context.getString(R.string.player_forward_10),
        ),
      )
    return PictureInPictureParams.Builder()
      .setAspectRatio(Rational(w, h))
      .setActions(actions)
      .build()
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun createAction(
    context: Context,
    command: Int,
    iconRes: Int,
    title: String,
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
    return RemoteAction(Icon.createWithResource(context, iconRes), title, title, pendingIntent)
  }
}

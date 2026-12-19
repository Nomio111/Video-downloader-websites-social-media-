package com.example.videodownloader.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.videodownloader.R

/** Compact home-screen widget that enqueues the current clipboard URL with a single tap. */
class ClipboardQuickDownloadWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val intent =
      Intent(context, ClipboardQuickDownloadActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        REQUEST_CODE_WIDGET,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    appWidgetIds.forEach { appWidgetId ->
      val views = RemoteViews(context.packageName, R.layout.widget_quick_download)
      views.setOnClickPendingIntent(R.id.widget_quick_download_root, pendingIntent)
      views.setTextViewText(R.id.widget_quick_download_label, context.getString(R.string.quick_widget_label))
      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }

  private companion object {
    const val REQUEST_CODE_WIDGET = 702
  }
}

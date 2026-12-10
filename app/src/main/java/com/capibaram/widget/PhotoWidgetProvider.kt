package com.capibaram.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class PhotoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingleWidget(context, appWidgetManager, id)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PhotoWidgetProvider::class.java))
            for (id in ids) updateSingleWidget(context, manager, id)
        }

        fun updateSingleWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val b64 = WidgetData.loadLastPhoto(context)
            val views = RemoteViews(context.packageName, R.layout.photo_widget_layout)

            val raw = WidgetData.decodeBitmap(b64, maxDim = 500)
            if (raw != null) {
                val rounded = WidgetData.makeRoundedSquareBitmap(raw, sizePx = 440, cornerPx = 64f)
                views.setImageViewBitmap(R.id.photo_widget_img, rounded)
                views.setViewVisibility(R.id.photo_widget_img, View.VISIBLE)
                views.setViewVisibility(R.id.photo_widget_empty, View.GONE)
            } else {
                views.setViewVisibility(R.id.photo_widget_img, View.GONE)
                views.setViewVisibility(R.id.photo_widget_empty, View.VISIBLE)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", 1)
                putExtra("from_widget", true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 3000 + appWidgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.photo_widget_root, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
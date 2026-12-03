package com.capibaram.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

class CapibaraWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CapibaraWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val data = WidgetData.load(context)
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            val bgInt = try { Color.parseColor(data.bgColor) } catch (e: Exception) { Color.parseColor("#1e222d") }
            val fgInt = try { Color.parseColor(data.fgColor) } catch (e: Exception) { Color.WHITE }

            views.setInt(R.id.widget_bg_img, "setColorFilter", bgInt)
            views.setTextColor(R.id.widget_title, fgInt)
            views.setTextColor(R.id.widget_message, fgInt)
            views.setTextViewText(R.id.widget_title, data.title.ifBlank { "SANA NOT" })
            views.setTextViewText(R.id.widget_message, data.message)

            val badgeEmoji = when (data.animation) {
                "hearts" -> "💖"
                "capybara" -> "🦫"
                "sparkles" -> "✨"
                "envelope" -> "💌"
                else -> ""
            }
            if (badgeEmoji.isNotEmpty()) {
                views.setTextViewText(R.id.widget_badge, badgeEmoji)
                views.setViewVisibility(R.id.widget_badge, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_badge, View.GONE)
            }

            val bmp = WidgetData.decodeBitmap(data.imageBase64)
            val msgLen = data.message.trim().length
            if (bmp != null) {
                views.setImageViewBitmap(R.id.widget_image, bmp)
                views.setViewVisibility(R.id.widget_image, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_top, View.GONE)
                views.setViewVisibility(R.id.spacer_bottom, View.GONE)
                val sizeSp = if (msgLen <= 30) 17f else 14f
                views.setTextViewTextSize(R.id.widget_message, TypedValue.COMPLEX_UNIT_SP, sizeSp)
            } else {
                views.setViewVisibility(R.id.widget_image, View.GONE)
                views.setViewVisibility(R.id.spacer_top, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_bottom, View.VISIBLE)
                val sizeSp = when {
                    msgLen <= 20 -> 25f
                    msgLen <= 55 -> 20f
                    else -> 16f
                }
                views.setTextViewTextSize(R.id.widget_message, TypedValue.COMPLEX_UNIT_SP, sizeSp)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("from_widget", true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

package com.capibaram.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class StatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingleWidget(context, appWidgetManager, id)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StatusWidgetProvider::class.java))
            for (id in ids) updateSingleWidget(context, manager, id)
        }

        fun updateSingleWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val st = WidgetData.loadPartnerStatus(context)
            val capy = WidgetData.getCapybaraMood(context).first
            val views = RemoteViews(context.packageName, R.layout.status_widget_layout)

            views.setInt(R.id.status_widget_bg, "setColorFilter", Color.parseColor("#181B22"))
            views.setTextViewText(R.id.status_text, st.status.ifBlank { "🦫 Çevrimiçi" })

            val batTxt = when {
                st.battery < 0 -> "🔋 --%"
                st.charging -> "⚡ %${st.battery}"
                st.battery <= 15 -> "🪫 %${st.battery}"
                else -> "🔋 %${st.battery}"
            }
            views.setTextViewText(R.id.battery_text, batTxt)
            views.setTextColor(
                R.id.battery_text,
                if (st.battery in 0..15 && !st.charging) Color.parseColor("#F87171") else Color.parseColor("#94A3B8")
            )

            val bottomLine = if (st.music.isNotBlank()) "🎵 ${st.music}" else capy
            views.setTextViewText(R.id.music_or_capy_text, bottomLine)
            views.setTextColor(
                R.id.music_or_capy_text,
                if (st.music.isNotBlank()) Color.parseColor("#4ADE80") else Color.parseColor("#FBBF24")
            )

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", 2)
            }
            val pendingIntent = PendingIntent.getActivity(
                context, 2000 + appWidgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.status_widget_root, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
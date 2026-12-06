package com.capibaram.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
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

        private fun renderTextBitmap(
            context: Context,
            text: String,
            colorInt: Int,
            textSizeSp: Float,
            fontKey: String
        ): Bitmap? {
            if (text.isBlank()) return null
            val density = context.resources.displayMetrics.density
            val widthPx = (260 * density).toInt().coerceIn(480, 720)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                textSize = textSizeSp * density
                typeface = WidgetData.getTypeface(fontKey)
            }
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, widthPx)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.15f)
                .setIncludePad(false)
                .build()

            val heightPx = (layout.height + (12 * density).toInt()).coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.translate(0f, 6 * density)
            layout.draw(canvas)
            return bitmap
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
            views.setTextViewText(R.id.widget_title, data.title.ifBlank { "SANA NOT" })

            if (data.status.isNotBlank()) {
                views.setTextViewText(R.id.widget_status, data.status)
                views.setViewVisibility(R.id.widget_status, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_status, View.GONE)
            }

            if (data.animation != "none" && data.animation.isNotBlank()) {
                views.setTextViewText(R.id.widget_badge, "✨ Dokun")
                views.setViewVisibility(R.id.widget_badge, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_badge, View.GONE)
            }

            val countdown = WidgetData.getCountdownText(context)
            if (countdown.isNotBlank()) {
                views.setTextColor(R.id.widget_countdown, fgInt)
                views.setTextViewText(R.id.widget_countdown, countdown)
                views.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_countdown, View.GONE)
            }

            val bmp = WidgetData.decodeBitmap(data.imageBase64)
            val msgLen = data.message.trim().length
            val sizeSp: Float
            if (bmp != null) {
                views.setImageViewBitmap(R.id.widget_image, bmp)
                views.setViewVisibility(R.id.widget_image, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_top, View.GONE)
                views.setViewVisibility(R.id.spacer_bottom, View.GONE)
                sizeSp = if (msgLen <= 30) 17f else 14f
            } else {
                views.setViewVisibility(R.id.widget_image, View.GONE)
                views.setViewVisibility(R.id.spacer_top, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_bottom, View.VISIBLE)
                sizeSp = when {
                    msgLen <= 20 -> 25f
                    msgLen <= 55 -> 20f
                    else -> 16f
                }
            }

            val msgBmp = renderTextBitmap(context, data.message, fgInt, sizeSp, data.font)
            if (msgBmp != null) {
                views.setImageViewBitmap(R.id.widget_message_img, msgBmp)
                views.setViewVisibility(R.id.widget_message_img, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_message_img, View.GONE)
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
package com.capibaram.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import java.util.Calendar

data class WidgetData(
    val title: String = "BAŞLIK",
    val message: String = "Henüz mesaj yok 🦫",
    val imageBase64: String = "",
    val voiceBase64: String = "",
    val voiceSec: Int = 0,
    val animation: String = "none",
    val bgColor: String = "#1e222d",
    val fgColor: String = "#ffffff",
    val font: String = "default",
    val updatedAt: Long = 0L
) {
    companion object {
        fun save(context: Context, data: WidgetData) {
            val prefs = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val editor = prefs.edit()
                .putString("title", data.title)
                .putString("message", data.message)
                .putString("imageBase64", data.imageBase64)
                .putString("voiceBase64", data.voiceBase64)
                .putInt("voiceSec", data.voiceSec)
                .putString("animation", data.animation)
                .putString("bgColor", data.bgColor)
                .putString("fgColor", data.fgColor)
                .putString("font", data.font)
                .putLong("updatedAt", data.updatedAt)
            if (data.imageBase64.isNotBlank()) {
                editor.putString("lastPhotoBase64", data.imageBase64)
            }
            editor.apply()
        }

        fun load(context: Context): WidgetData {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return WidgetData(
                title = p.getString("title", "BAŞLIK") ?: "BAŞLIK",
                message = p.getString("message", "Henüz mesaj yok 🦫") ?: "",
                imageBase64 = p.getString("imageBase64", "") ?: "",
                voiceBase64 = p.getString("voiceBase64", "") ?: "",
                voiceSec = p.getInt("voiceSec", 0),
                animation = p.getString("animation", "none") ?: "none",
                bgColor = p.getString("bgColor", "#1e222d") ?: "#1e222d",
                fgColor = p.getString("fgColor", "#ffffff") ?: "#ffffff",
                font = p.getString("font", "default") ?: "default",
                updatedAt = p.getLong("updatedAt", 0L)
            )
        }

        fun loadLastPhoto(context: Context): String {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return p.getString("lastPhotoBase64", "") ?: ""
        }

        fun savePartnerStatus(context: Context, status: String, battery: Int, charging: Boolean, music: String) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putString("partnerStatus", status)
                .putInt("partnerBattery", battery)
                .putBoolean("partnerCharging", charging)
                .putString("partnerMusic", music)
                .apply()
        }

        fun loadPartnerStatus(context: Context): QuadStatus {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            return QuadStatus(
                status = p.getString("partnerStatus", "") ?: "",
                battery = p.getInt("partnerBattery", -1),
                charging = p.getBoolean("partnerCharging", false),
                music = p.getString("partnerMusic", "") ?: ""
            )
        }

        fun saveCapybara(context: Context, lastFedAt: Long, fedCount: Int, lastFedBy: String) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putLong("capyLastFedAt", lastFedAt)
                .putInt("capyFedCount", fedCount)
                .putString("capyLastFedBy", lastFedBy)
                .apply()
        }

        fun getCapybaraMood(context: Context): Pair<String, Int> {
            val p = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
            val lastFed = p.getLong("capyLastFedAt", 0L)
            val count = p.getInt("capyFedCount", 0)
            if (lastFed == 0L) return "🦫 Kapibara seni bekliyor 🍊" to count
            val hrs = (System.currentTimeMillis() - lastFed) / (1000L * 60 * 60)
            val text = when {
                hrs < 8 -> "🦫 Kapibara Tok & Mutlu 🍊"
                hrs < 20 -> "🦫 Kapibara Acıktı 🥺"
                else -> "🦫 Kapibara Somurtuyor 😤"
            }
            return text to count
        }

        fun saveMeetupDate(context: Context, millis: Long) {
            context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE).edit()
                .putLong("meetupMillis", millis).apply()
        }

        fun getCountdownText(context: Context): String {
            val targetMillis = context.getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                .getLong("meetupMillis", 0L)
            if (targetMillis <= 0L) return ""
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val target = Calendar.getInstance().apply {
                timeInMillis = targetMillis
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val diffDays = ((target.timeInMillis - today.timeInMillis) / (1000L * 60 * 60 * 24)).toInt()
            return when {
                diffDays > 0 -> "⏳ Buluşmaya $diffDays gün kaldı"
                diffDays == 0 -> "🎉 Bugün buluşuyoruz!"
                else -> ""
            }
        }

        fun getTypeface(fontKey: String): Typeface {
            return when (fontKey) {
                "cursive" -> Typeface.create("cursive", Typeface.BOLD)
                "serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                "mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> Typeface.DEFAULT_BOLD
            }
        }

        fun decodeBitmap(base64Str: String, maxDim: Int = 460): Bitmap? {
            if (base64Str.isBlank()) return null
            return try {
                val clean = base64Str.substringAfter(",")
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                if (raw.width > maxDim || raw.height > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).toInt().coerceAtLeast(1),
                        (raw.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    raw
                }
            } catch (_: Exception) {
                null
            }
        }

        fun makeRoundedSquareBitmap(src: Bitmap, sizePx: Int = 420, cornerPx: Float = 56f): Bitmap {
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val path = Path().apply {
                addRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
            }
            canvas.clipPath(path)

            val minSide = minOf(src.width, src.height)
            val left = (src.width - minSide) / 2
            val top = (src.height - minSide) / 2
            val srcRect = Rect(left, top, left + minSide, top + minSide)
            val dstRect = Rect(0, 0, sizePx, sizePx)
            canvas.drawBitmap(src, srcRect, dstRect, null)
            return out
        }

        fun updateAllAppWidgets(context: Context) {
            CapibaraWidgetProvider.updateAllWidgets(context)
            StatusWidgetProvider.updateAllWidgets(context)
            PhotoWidgetProvider.updateAllWidgets(context)
        }
    }
}

data class QuadStatus(
    val status: String,
    val battery: Int,
    val charging: Boolean,
    val music: String
)
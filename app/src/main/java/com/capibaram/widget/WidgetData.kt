package com.capibaram.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.util.Base64

data class WidgetData(
    val title: String = "SANA NOT",
    val message: String = "Henüz mesaj yok 🦫",
    val imageBase64: String = "",
    val animation: String = "none",
    val bgColor: String = "#1e222d",
    val fgColor: String = "#ffffff",
    val font: String = "default",
    val updatedAt: Long = 0L
) {
    companion object {
        private const val PREFS = "capibara_prefs"

        fun save(context: Context, data: WidgetData) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("title", data.title)
                .putString("message", data.message)
                .putString("imageBase64", data.imageBase64)
                .putString("animation", data.animation)
                .putString("bgColor", data.bgColor)
                .putString("fgColor", data.fgColor)
                .putString("font", data.font)
                .putLong("updatedAt", data.updatedAt)
                .apply()
        }

        fun load(context: Context): WidgetData {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return WidgetData(
                title = p.getString("title", "SANA NOT") ?: "SANA NOT",
                message = p.getString("message", "Henüz mesaj yok 🦫") ?: "",
                imageBase64 = p.getString("imageBase64", "") ?: "",
                animation = p.getString("animation", "none") ?: "none",
                bgColor = p.getString("bgColor", "#1e222d") ?: "#1e222d",
                fgColor = p.getString("fgColor", "#ffffff") ?: "#ffffff",
                font = p.getString("font", "default") ?: "default",
                updatedAt = p.getLong("updatedAt", 0L)
            )
        }

        fun getTypeface(fontKey: String): Typeface {
            return when (fontKey) {
                "cursive" -> Typeface.create("cursive", Typeface.BOLD)
                "serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                "mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                else -> Typeface.DEFAULT_BOLD
            }
        }

        fun decodeBitmap(base64Str: String): Bitmap? {
            if (base64Str.isBlank()) return null
            return try {
                val clean = base64Str.substringAfter(",")
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                if (raw.width > 420 || raw.height > 420) {
                    val ratio = minOf(420f / raw.width, 420f / raw.height)
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).toInt(),
                        (raw.height * ratio).toInt(),
                        true
                    )
                } else {
                    raw
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
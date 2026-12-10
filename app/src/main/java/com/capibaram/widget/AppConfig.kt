package com.capibaram.widget

import android.content.Context
import com.google.firebase.FirebaseApp
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.FirebaseDatabase

object AppConfig {
    val IS_HIM = false
    val SEND_WIDGET_NODE = if (IS_HIM) "live_widget" else "live_widget_him"
    val RECV_WIDGET_NODE = if (IS_HIM) "live_widget_him" else "live_widget"
    val MY_STATUS_NODE = if (IS_HIM) "live_status_him" else "live_status_her"
    val PARTNER_STATUS_NODE = if (IS_HIM) "live_status_her" else "live_status_him"
    val SEND_EVENT_NODE = if (IS_HIM) "events_to_her" else "events_to_him"
    val RECV_EVENT_NODE = if (IS_HIM) "events_to_him" else "events_to_her"
    val MY_ROLE = if (IS_HIM) "him" else "her"
    val PARTNER_ROLE = if (IS_HIM) "her" else "him"
    val PREFS_PIN = if (IS_HIM) "panel_prefs" else "her_panel_prefs"
    val PREFS_DATA = if (IS_HIM) "capibara_him_prefs" else "capibara_prefs"
    val SYNC_TEXT = if (IS_HIM) "Canlı bağlantı aktif" else "Bağlantı aktif bacaksız ;)"
    val NOTIF_ID_FG = if (IS_HIM) 102 else 101
    val DEFAULT_TAB = if (IS_HIM) 0 else 1
    val ICON_RES = R.drawable.ic_capy

    val STATUS_OPTIONS = if (IS_HIM) {
        listOf("", "💭 Seni düşünüyor", "🎮 Kayrayla Mc Oynuyor", "📚 Derste", "🏋️ Sporda", "💻 Kodluyor", "😴 Uyuyor", "🛣️ Yolda")
    } else {
        listOf("", "💭 Seni düşünüyor", "🏫 Okulda", "🤼 Güreşte", "📚 Derste", "🏋️ Sporda", "😴 Uyuyor", "🛣️ Yolda")
    }

    fun ensureFirebase(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApiKey("AIzaSyC0v5GzJLZ1E0FsmU4TJfztBnxjCsVgxe0")
                .setApplicationId("1:1015974172861:web:d30546189b1003bcbfbfd4")
                .setDatabaseUrl("https://capibara-e1188-default-rtdb.europe-west1.firebasedatabase.app")
                .setProjectId("capibara-e1188")
                .build()
            FirebaseApp.initializeApp(context, options)
        }
    }

    fun getSavedPin(context: Context): String {
        return context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
            .getString("saved_pin", "") ?: ""
    }

    fun savePin(context: Context, pin: String) {
        context.getSharedPreferences(PREFS_PIN, Context.MODE_PRIVATE)
            .edit().putString("saved_pin", pin).apply()
        pushBatteryNow(context)
    }

    fun readBattery(context: Context): Pair<Int, Boolean> {
        try {
            val intent = context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                if (level >= 0 && scale > 0) {
                    return ((level * 100) / scale) to charging
                }
            }
        } catch (_: Exception) {}
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val chg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) bm?.isCharging ?: false else false
            cap to chg
        } catch (_: Exception) {
            -1 to false
        }
    }

    fun pushBatteryNow(context: Context) {
        val pin = getSavedPin(context)
        if (pin.isBlank()) return
        val (pct, charging) = readBattery(context)
        if (pct < 0) return
        ensureFirebase(context)
        FirebaseDatabase.getInstance().getReference(MY_STATUS_NODE)
            .updateChildren(
                mapOf(
                    "battery" to pct,
                    "charging" to charging,
                    "pin" to pin,
                    "updatedAt" to System.currentTimeMillis()
                )
            )
    }
}
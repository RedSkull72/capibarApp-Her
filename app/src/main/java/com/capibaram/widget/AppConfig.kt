package com.capibaram.widget

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

object AppConfig {
    const val IS_HIM = false
    const val SEND_WIDGET_NODE = if (IS_HIM) "live_widget" else "live_widget_him"
    const val RECV_WIDGET_NODE = if (IS_HIM) "live_widget_him" else "live_widget"
    const val MY_STATUS_NODE = if (IS_HIM) "live_status_him" else "live_status_her"
    const val PARTNER_STATUS_NODE = if (IS_HIM) "live_status_her" else "live_status_him"
    const val SEND_EVENT_NODE = if (IS_HIM) "events_to_her" else "events_to_him"
    const val RECV_EVENT_NODE = if (IS_HIM) "events_to_him" else "events_to_her"
    const val MY_ROLE = if (IS_HIM) "him" else "her"
    const val PARTNER_ROLE = if (IS_HIM) "her" else "him"
    const val PREFS_PIN = if (IS_HIM) "panel_prefs" else "her_panel_prefs"
    const val PREFS_DATA = if (IS_HIM) "capibara_him_prefs" else "capibara_prefs"
    const val SYNC_TEXT = if (IS_HIM) "Canlı bağlantı aktif" else "Bağlantı aktif bacaksız ;)"
    const val NOTIF_ID_FG = if (IS_HIM) 102 else 101
    const val DEFAULT_TAB = if (IS_HIM) 0 else 1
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
    }
}
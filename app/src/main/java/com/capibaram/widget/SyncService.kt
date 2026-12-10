package com.capibaram.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class SyncService : Service() {

    private var inboxListener: ValueEventListener? = null
    private var partnerStatusListener: ValueEventListener? = null
    private var eventListener: ValueEventListener? = null
    private var meetupListener: ValueEventListener? = null
    private var capyListener: ValueEventListener? = null

    private var lastPushedBat = -1
    private var lastPushedCharging = false
    private var receiversRegistered = false

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    if (level >= 0 && scale > 0) {
                        val pct = (level * 100) / scale
                        if (kotlin.math.abs(pct - lastPushedBat) >= 2 || charging != lastPushedCharging) {
                            pushBattery(pct, charging)
                        }
                    }
                }
                "com.spotify.music.metadatachanged" -> {
                    val track = intent.getStringExtra("track").orEmpty()
                    val artist = intent.getStringExtra("artist").orEmpty()
                    if (track.isNotBlank()) {
                        pushMusic(if (artist.isNotBlank()) "$track - $artist" else track)
                    }
                }
                "com.spotify.music.playbackstatechanged" -> {
                    val playing = intent.getBooleanExtra("playing", false)
                    if (!playing) pushMusic("")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppConfig.ensureFirebase(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        registerDeviceReceivers()
        attachListeners()
        return START_STICKY
    }

    private fun registerDeviceReceivers() {
        if (receiversRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction("com.spotify.music.metadatachanged")
            addAction("com.spotify.music.playbackstatechanged")
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiversRegistered = true
    }

    private fun pushBattery(pct: Int, charging: Boolean) {
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        lastPushedBat = pct
        lastPushedCharging = charging
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("battery" to pct, "charging" to charging, "pin" to pin))
    }

    private fun pushMusic(track: String) {
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("music" to track, "pin" to pin))
    }

    private fun startForegroundNotification() {
        val channelId = "capibaram_sync_ch"
        val alertChannelId = "capibaram_alerts_ch"
        val alarmChannelId = "capibaram_alarm_ch"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Canlı Widget Bağlantısı", NotificationManager.IMPORTANCE_MIN).apply {
                    setShowBadge(false)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(alertChannelId, "Anlık Bildirimler", NotificationManager.IMPORTANCE_HIGH)
            )
            manager.createNotificationChannel(
                NotificationChannel(alarmChannelId, "Uzaktan Uyandırma Alarmı", NotificationManager.IMPORTANCE_HIGH).apply {
                    setBypassDnd(true)
                    enableVibration(true)
                }
            )
        }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply { putExtra("open_tab", 1) },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("CapibarApp 🦫")
            .setContentText(AppConfig.SYNC_TEXT)
            .setSmallIcon(AppConfig.ICON_RES)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(AppConfig.NOTIF_ID_FG, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(AppConfig.NOTIF_ID_FG, notification)
        }
    }

    private fun showAlertNotification(text: String, targetTab: Int = 1) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            this, targetTab + 10,
            Intent(this, MainActivity::class.java).apply { putExtra("open_tab", targetTab) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, "capibaram_alerts_ch")
            .setContentTitle("CapibarApp 🦫")
            .setContentText(text)
            .setSmallIcon(AppConfig.ICON_RES)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify((System.currentTimeMillis() % 10000).toInt() + 300, notif)
    }

    private fun launchRemoteAlarm(msg: String) {
        val alarmIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_msg", msg)
        }
        val fullScreenPending = PendingIntent.getActivity(
            this, 999, alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmNotif = NotificationCompat.Builder(this, "capibaram_alarm_ch")
            .setContentTitle("⏰ CapibarApp Uyandırma")
            .setContentText(msg.ifBlank { "Uyanma vakti! Dokun 🥱" })
            .setSmallIcon(AppConfig.ICON_RES)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .setOngoing(true)
            .build()
        manager.notify(999, alarmNotif)

        try {
            startActivity(alarmIntent)
        } catch (_: Exception) {}
    }

    private fun triggerHeartbeatVibration() {
        val pattern = longArrayOf(0, 140, 110, 260, 350, 140, 110, 260)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {}
    }

    private fun attachListeners() {
        val db = FirebaseDatabase.getInstance()

        if (inboxListener == null) {
            inboxListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val data = WidgetData(
                        title = snapshot.child("title").getValue(String::class.java) ?: "BAŞLIK",
                        message = snapshot.child("message").getValue(String::class.java) ?: "",
                        imageBase64 = snapshot.child("imageBase64").getValue(String::class.java) ?: "",
                        voiceBase64 = snapshot.child("voiceBase64").getValue(String::class.java) ?: "",
                        voiceSec = (snapshot.child("voiceSec").getValue(Long::class.java) ?: 0L).toInt(),
                        animation = snapshot.child("animation").getValue(String::class.java) ?: "none",
                        bgColor = snapshot.child("bgColor").getValue(String::class.java) ?: "#1e222d",
                        fgColor = snapshot.child("fgColor").getValue(String::class.java) ?: "#ffffff",
                        font = snapshot.child("font").getValue(String::class.java) ?: "default",
                        updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                    )
                    WidgetData.save(this@SyncService, data)
                    WidgetData.updateAllAppWidgets(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_WIDGET_NODE).addValueEventListener(inboxListener!!)
        }

        if (partnerStatusListener == null) {
            partnerStatusListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val st = snapshot.child("status").getValue(String::class.java) ?: ""
                    val bat = (snapshot.child("battery").getValue(Long::class.java) ?: -1L).toInt()
                    val chg = snapshot.child("charging").getValue(Boolean::class.java) ?: false
                    val mus = snapshot.child("music").getValue(String::class.java) ?: ""
                    WidgetData.savePartnerStatus(this@SyncService, st, bat, chg, mus)
                    StatusWidgetProvider.updateAllWidgets(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.PARTNER_STATUS_NODE).addValueEventListener(partnerStatusListener!!)
        }

        if (meetupListener == null) {
            meetupListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val millis = snapshot.child("dateMillis").getValue(Long::class.java) ?: 0L
                    WidgetData.saveMeetupDate(this@SyncService, millis)
                    CapibaraWidgetProvider.updateAllWidgets(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference("meetup").addValueEventListener(meetupListener!!)
        }

        if (capyListener == null) {
            capyListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val lastFed = snapshot.child("lastFedAt").getValue(Long::class.java) ?: 0L
                    val count = (snapshot.child("fedCount").getValue(Long::class.java) ?: 0L).toInt()
                    val by = snapshot.child("lastFedBy").getValue(String::class.java) ?: ""
                    WidgetData.saveCapybara(this@SyncService, lastFed, count, by)
                    StatusWidgetProvider.updateAllWidgets(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference("capybara").addValueEventListener(capyListener!!)
        }

        if (eventListener == null) {
            eventListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val ts = snapshot.child("ts").getValue(Long::class.java) ?: return
                    val type = snapshot.child("type").getValue(String::class.java) ?: return
                    val extraMsg = snapshot.child("msg").getValue(String::class.java) ?: ""
                    val prefs = getSharedPreferences(AppConfig.PREFS_DATA, Context.MODE_PRIVATE)
                    val lastTs = prefs.getLong("last_event_ts", 0L)
                    if (ts <= lastTs) return
                    prefs.edit().putLong("last_event_ts", ts).apply()

                    // Çok eski (3 dakikadan eski) alarmı tekrar çaldırma
                    val isFresh = (System.currentTimeMillis() - ts) < 180_000L

                    when (type) {
                        "viewed" -> showAlertNotification("Notuna bakıp duruyorum 🫠", 1)
                        "heartbeat" -> {
                            triggerHeartbeatVibration()
                            showAlertNotification("ÖZLEDİİİMM", 1)
                        }
                        "thumb_ping" -> if (isFresh) showAlertNotification("Parmak izine basıyor, yetiş! 👆💖", 2)
                        "fed_capy" -> showAlertNotification("Kapibaramıza mandalina verdi! 🍊🦫", 2)
                        "woke_up" -> showAlertNotification("Uyandı! 🥱☀️", 2)
                        "alarm" -> if (isFresh) launchRemoteAlarm(extraMsg)
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference(AppConfig.RECV_EVENT_NODE).addValueEventListener(eventListener!!)
        }
    }

    override fun onDestroy() {
        if (receiversRegistered) {
            try { unregisterReceiver(systemReceiver) } catch (_: Exception) {}
            receiversRegistered = false
        }
        val db = FirebaseDatabase.getInstance()
        inboxListener?.let { db.getReference(AppConfig.RECV_WIDGET_NODE).removeEventListener(it) }
        partnerStatusListener?.let { db.getReference(AppConfig.PARTNER_STATUS_NODE).removeEventListener(it) }
        meetupListener?.let { db.getReference("meetup").removeEventListener(it) }
        capyListener?.let { db.getReference("capybara").removeEventListener(it) }
        eventListener?.let { db.getReference(AppConfig.RECV_EVENT_NODE).removeEventListener(it) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
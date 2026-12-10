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
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.lang.ref.WeakReference

class SyncService : Service() {

    companion object {
        const val ACTION_STOP_ALARM = "capibarapp.ACTION_STOP_ALARM"
        var activeAlarmActivity: WeakReference<AlarmActivity>? = null
        private var instance: SyncService? = null

        fun stopActiveAlarm(context: Context, sendReply: Boolean) {
            val svc = instance
            if (svc != null) {
                svc.stopAlarmInternal(sendReply)
            } else {
                try {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(999)
                } catch (_: Exception) {}
                activeAlarmActivity?.get()?.finish()
                if (sendReply) {
                    val pin = AppConfig.getSavedPin(context)
                    if (pin.isNotBlank()) {
                        AppConfig.ensureFirebase(context)
                        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                            .setValue(mapOf("type" to "woke_up", "ts" to System.currentTimeMillis(), "pin" to pin))
                    }
                }
            }
        }
    }

    private var inboxListener: ValueEventListener? = null
    private var partnerStatusListener: ValueEventListener? = null
    private var eventListener: ValueEventListener? = null
    private var meetupListener: ValueEventListener? = null
    private var capyListener: ValueEventListener? = null

    private var lastPushedBat = -1
    private var lastPushedCharging = false
    private var receiversRegistered = false

    private var alarmPlayer: MediaPlayer? = null
    private val alarmHandler = Handler(Looper.getMainLooper())
    private var alarmVol = 0.12f
    private var prevAlarmStreamVol = -1
    private var alarmRunning = false

    private val alarmFadeRunnable = object : Runnable {
        override fun run() {
            if (!alarmRunning) return
            alarmVol = (alarmVol + 0.14f).coerceAtMost(1.0f)
            try { alarmPlayer?.setVolume(alarmVol, alarmVol) } catch (_: Exception) {}
            triggerPulseVibration()
            if (alarmVol < 1.0f) {
                alarmHandler.postDelayed(this, 1000L)
            } else {
                alarmHandler.postDelayed({ if (alarmRunning) triggerPulseVibration() }, 1800L)
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            if (level >= 0 && scale > 0) {
                val pct = (level * 100) / scale
                if (lastPushedBat < 0 || kotlin.math.abs(pct - lastPushedBat) >= 1 || charging != lastPushedCharging) {
                    pushBattery(pct, charging)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppConfig.ensureFirebase(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        if (intent?.action == ACTION_STOP_ALARM) {
            stopAlarmInternal(sendReply = intent.getBooleanExtra("send_reply", true))
            return START_STICKY
        }
        registerBatteryReceiver()
        val (initPct, initChg) = AppConfig.readBattery(this); if (initPct >= 0) pushBattery(initPct, initChg)
        attachListeners()
        return START_STICKY
    }

    private fun registerBatteryReceiver() {
        if (receiversRegistered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(this, batteryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiversRegistered = true
    }

    private fun pushBattery(pct: Int, charging: Boolean) {
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("battery" to pct, "charging" to charging, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
            .addOnSuccessListener {
                lastPushedBat = pct
                lastPushedCharging = charging
            }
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

    private fun startSoftAlarmSound() {
        stopAlarmInternal(sendReply = false)
        alarmRunning = true
        alarmVol = 0.12f

        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (cur == 0 && max > 0) {
                prevAlarmStreamVol = cur
                am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.65f).toInt().coerceAtLeast(1), 0)
            }
        } catch (_: Exception) {}

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            alarmPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@SyncService, uri)
                isLooping = true
                prepare()
                setVolume(alarmVol, alarmVol)
                start()
            }
            alarmHandler.postDelayed(alarmFadeRunnable, 1000L)
        } catch (_: Exception) {
            triggerPulseVibration()
        }

        alarmHandler.postDelayed({ if (alarmRunning) stopAlarmInternal(sendReply = false) }, 60_000L)
    }

    private fun stopAlarmInternal(sendReply: Boolean) {
        val wasRunning = alarmRunning
        alarmRunning = false
        alarmHandler.removeCallbacksAndMessages(null)
        try {
            alarmPlayer?.stop()
            alarmPlayer?.release()
        } catch (_: Exception) {}
        alarmPlayer = null

        if (prevAlarmStreamVol >= 0) {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_ALARM, prevAlarmStreamVol, 0)
            } catch (_: Exception) {}
            prevAlarmStreamVol = -1
        }

        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(999)
        } catch (_: Exception) {}

        activeAlarmActivity?.get()?.finish()

        if (sendReply && wasRunning) {
            val pin = AppConfig.getSavedPin(this)
            if (pin.isNotBlank()) {
                FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                    .setValue(mapOf("type" to "woke_up", "ts" to System.currentTimeMillis(), "pin" to pin))
            }
        }
    }

    private fun launchRemoteAlarm(msg: String) {
        startSoftAlarmSound()

        val alarmIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_msg", msg)
        }
        val fullScreenPending = PendingIntent.getActivity(
            this, 999, alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SyncService::class.java).apply {
            action = ACTION_STOP_ALARM
            putExtra("send_reply", true)
        }
        val stopPending = PendingIntent.getService(
            this, 998, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmNotif = NotificationCompat.Builder(this, "capibaram_alarm_ch")
            .setContentTitle("⏰ CapibarApp Uyandırma")
            .setContentText(msg.ifBlank { "Uyanma vakti! 🥱" })
            .setSmallIcon(AppConfig.ICON_RES)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .addAction(0, "Uyandım 🥱", stopPending)
            .setOngoing(true)
            .build()
        manager.notify(999, alarmNotif)

        try {
            startActivity(alarmIntent)
        } catch (_: Exception) {}
    }

    private fun triggerPulseVibration() {
        vibratePattern(longArrayOf(0, 220, 180, 220))
    }

    private fun triggerHeartbeatVibration() {
        vibratePattern(longArrayOf(0, 140, 110, 260, 350, 140, 110, 260))
    }

    private fun vibratePattern(pattern: LongArray) {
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
                    val photoB64 = if (snapshot.hasChild("photoBase64")) {
                        snapshot.child("photoBase64").getValue(String::class.java) ?: ""
                    } else {
                        snapshot.child("imageBase64").getValue(String::class.java) ?: ""
                    }
                    val data = WidgetData(
                        title = snapshot.child("title").getValue(String::class.java) ?: "BAŞLIK",
                        message = snapshot.child("message").getValue(String::class.java) ?: "",
                        photoBase64 = photoB64,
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
                    WidgetData.savePartnerStatus(this@SyncService, st, bat, chg)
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

                    val isFresh = (System.currentTimeMillis() - ts) < 180_000L

                    when (type) {
                        "viewed" -> showAlertNotification("Notuna bakıp duruyorum 🫠", 1)
                        "heartbeat" -> {
                            triggerHeartbeatVibration()
                            showAlertNotification("ÖZLEDİİİMM", 1)
                        }
                        "thumb_ping" -> if (isFresh) showAlertNotification("Parmak izine basıyorum, yetiş! 👆💖", 2)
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
        stopAlarmInternal(sendReply = false)
        instance = null
        if (receiversRegistered) {
            try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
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
package com.capibaram.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class SyncService : Service() {

    private var inboxListener: ValueEventListener? = null
    private var eventListener: ValueEventListener? = null
    private var meetupListener: ValueEventListener? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        attachListeners()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "capibaram_sync"
        val alertChannelId = "capibaram_her_alerts"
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
        }

        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Capibaram 🦫")
            .setContentText("Bağlantı aktif bacaksız ;)")
            .setSmallIcon(R.drawable.ic_capy)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(101, notification)
        }
    }

    private fun showAlertNotification(text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, "capibaram_her_alerts")
            .setContentTitle("Capibaram 🦫")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_capy)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify((System.currentTimeMillis() % 10000).toInt() + 300, notif)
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
                        title = snapshot.child("title").getValue(String::class.java) ?: "SANA NOT",
                        message = snapshot.child("message").getValue(String::class.java) ?: "",
                        imageBase64 = snapshot.child("imageBase64").getValue(String::class.java) ?: "",
                        animation = snapshot.child("animation").getValue(String::class.java) ?: "none",
                        bgColor = snapshot.child("bgColor").getValue(String::class.java) ?: "#1e222d",
                        fgColor = snapshot.child("fgColor").getValue(String::class.java) ?: "#ffffff",
                        font = snapshot.child("font").getValue(String::class.java) ?: "default",
                        status = snapshot.child("status").getValue(String::class.java) ?: "",
                        updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                    )
                    WidgetData.save(this@SyncService, data)
                    CapibaraWidgetProvider.updateAllWidgets(this@SyncService)
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference("live_widget").addValueEventListener(inboxListener!!)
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

        if (eventListener == null) {
            eventListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) return
                    val ts = snapshot.child("ts").getValue(Long::class.java) ?: return
                    val type = snapshot.child("type").getValue(String::class.java) ?: return
                    val prefs = getSharedPreferences("capibara_prefs", Context.MODE_PRIVATE)
                    val lastTs = prefs.getLong("last_event_ts", 0L)
                    if (ts <= lastTs) return
                    prefs.edit().putLong("last_event_ts", ts).apply()

                    if (type == "viewed") {
                        showAlertNotification("Notuna bakıp duruyorum 🫠")
                    } else if (type == "heartbeat") {
                        triggerHeartbeatVibration()
                        showAlertNotification("Kalp atışı gönderdi 💓")
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            }
            db.getReference("events_to_her").addValueEventListener(eventListener!!)
        }
    }

    override fun onDestroy() {
        val db = FirebaseDatabase.getInstance()
        inboxListener?.let { db.getReference("live_widget").removeEventListener(it) }
        meetupListener?.let { db.getReference("meetup").removeEventListener(it) }
        eventListener?.let { db.getReference("events_to_her").removeEventListener(it) }
        inboxListener = null
        meetupListener = null
        eventListener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
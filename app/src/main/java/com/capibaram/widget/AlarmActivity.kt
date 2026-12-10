package com.capibaram.widget

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase

class AlarmActivity : AppCompatActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var currentVol = 0.12f
    private var prevStreamVol = -1
    private var stopped = false

    private val fadeRunnable = object : Runnable {
        override fun run() {
            if (stopped) return
            currentVol = (currentVol + 0.14f).coerceAtMost(1.0f)
            try { mediaPlayer?.setVolume(currentVol, currentVol) } catch (_: Exception) {}
            triggerPulseVibration()
            if (currentVol < 1.0f) {
                handler.postDelayed(this, 1000L)
            } else {
                handler.postDelayed({ if (!stopped) triggerPulseVibration() }, 1800L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppConfig.ensureFirebase(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                km.requestDismissKeyguard(this, null)
            } catch (_: Exception) {}
        }

        val customMsg = intent.getStringExtra("alarm_msg").orEmpty().ifBlank { "Uyanma vakti! 🦫☀️" }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F1115"))
            setPadding(64, 80, 64, 80)
        }

        root.addView(TextView(this).apply {
            text = "⏰🦫"
            textSize = 68f
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = "CapibarApp Uyandırma"
            textSize = 15f
            setTextColor(Color.parseColor("#F59E0B"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        })

        root.addView(TextView(this).apply {
            text = customMsg
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 72)
        })

        val stopBtn = Button(this).apply {
            text = "Uyandım 🥱"
            textSize = 22f
            setTextColor(Color.BLACK)
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            setPadding(64, 48, 64, 48)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#4ADE80"))
                cornerRadius = 56f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { dismissAlarm(sendReply = true) }
        }
        root.addView(stopBtn)
        setContentView(root)

        startSoftAlarm()
        handler.postDelayed({ if (!stopped) dismissAlarm(sendReply = false) }, 60_000L)
    }

    private fun startSoftAlarm() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (cur == 0 && max > 0) {
                prevStreamVol = cur
                am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.65f).toInt().coerceAtLeast(1), 0)
            }
        } catch (_: Exception) {}

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                setVolume(currentVol, currentVol)
                start()
            }
            handler.postDelayed(fadeRunnable, 1000L)
        } catch (_: Exception) {
            triggerPulseVibration()
        }
    }

    private fun triggerPulseVibration() {
        val pattern = longArrayOf(0, 220, 180, 220)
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

    private fun dismissAlarm(sendReply: Boolean) {
        if (stopped) return
        stopped = true
        handler.removeCallbacksAndMessages(null)
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null

        if (prevStreamVol >= 0) {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_ALARM, prevStreamVol, 0)
            } catch (_: Exception) {}
        }

        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(999)
        } catch (_: Exception) {}

        if (sendReply) {
            val pin = AppConfig.getSavedPin(this)
            if (pin.isNotBlank()) {
                FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                    .setValue(mapOf("type" to "woke_up", "ts" to System.currentTimeMillis(), "pin" to pin))
            }
        }
        finish()
    }

    override fun onDestroy() {
        dismissAlarm(sendReply = false)
        super.onDestroy()
    }
}
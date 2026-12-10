package com.capibaram.widget

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.lang.ref.WeakReference

class AlarmActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SyncService.activeAlarmActivity = WeakReference(this)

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
            setOnClickListener {
                SyncService.stopActiveAlarm(this@AlarmActivity, sendReply = true)
                finish()
            }
        }
        root.addView(stopBtn)
        setContentView(root)
    }

    override fun onDestroy() {
        if (SyncService.activeAlarmActivity?.get() === this) {
            SyncService.activeAlarmActivity = null
        }
        super.onDestroy()
    }
}
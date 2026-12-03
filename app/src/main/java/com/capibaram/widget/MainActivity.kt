package com.capibaram.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MainActivity : AppCompatActivity() {

    private lateinit var cardLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var badgeView: TextView
    private lateinit var msgView: TextView
    private lateinit var imageView: ImageView
    private lateinit var animOverlay: AnimationOverlayView
    private var currentAnim = "none"
    private var lastPlayedTimestamp = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        startSyncServiceSafely()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0F1115"))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 80, 48, 60)
        }

        val header = TextView(this).apply {
            text = "🦫 Capibaram"
            textSize = 24f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 36)
        }
        container.addView(header)

        cardLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 44, 44, 44)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val topRow = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        titleView = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            gravity = Gravity.CENTER
            setPadding(150, 0, 150, 0)
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.CENTER_IN_PARENT)
            }
        }
        topRow.addView(titleView)

        badgeView = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 11f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(22, 6, 22, 6)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33000000"))
                cornerRadius = 24f
            }
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_END)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        topRow.addView(badgeView)

        cardLayout.addView(topRow)

        imageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 28
                bottomMargin = 16
            }
        }
        cardLayout.addView(imageView)

        msgView = TextView(this).apply {
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 0)
        }
        cardLayout.addView(msgView)

        container.addView(cardLayout)

        val replayBtn = makeButton("✨ Animasyonu Tekrar Oynat", "#F59E0B", "#000000") {
            if (currentAnim == "none") {
                animOverlay.trigger("hearts")
            } else {
                animOverlay.trigger(currentAnim)
            }
        }
        container.addView(replayBtn)

        val pinWidgetBtn = makeButton("📲 Ana Ekrana Widget Ekle", "#252A36", "#FFFFFF") {
            requestPinWidget()
        }
        container.addView(pinWidgetBtn)

        scroll.addView(container)
        root.addView(scroll)

        animOverlay = AnimationOverlayView(this)
        root.addView(
            animOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)

        applyDataToUi(WidgetData.load(this), autoPlay = true)
        listenLiveFirebase()
    }

    private fun makeButton(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.parseColor(fgHex))
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 32f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
            }
            setOnClickListener { onClick() }
        }
    }

    private fun applyDataToUi(data: WidgetData, autoPlay: Boolean) {
        val bgInt = try { Color.parseColor(data.bgColor) } catch (e: Exception) { Color.parseColor("#1e222d") }
        val fgInt = try { Color.parseColor(data.fgColor) } catch (e: Exception) { Color.WHITE }

        cardLayout.background = GradientDrawable().apply {
            setColor(bgInt)
            cornerRadius = 52f
        }
        titleView.setTextColor(fgInt)
        msgView.setTextColor(fgInt)
        titleView.typeface = WidgetData.getTypeface(data.font)
        msgView.typeface = WidgetData.getTypeface(data.font)
        titleView.text = data.title
        msgView.text = data.message

        badgeView.visibility = if (data.animation != "none" && data.animation.isNotBlank()) {
            View.VISIBLE
        } else {
            View.GONE
        }

        val bmp = WidgetData.decodeBitmap(data.imageBase64)
        if (bmp != null) {
            imageView.setImageBitmap(bmp)
            imageView.visibility = View.VISIBLE
        } else {
            imageView.visibility = View.GONE
        }

        currentAnim = data.animation
        if (autoPlay && data.animation != "none" && data.updatedAt != lastPlayedTimestamp) {
            lastPlayedTimestamp = data.updatedAt
            animOverlay.post { animOverlay.trigger(data.animation) }
        }
    }

    private fun listenLiveFirebase() {
        FirebaseDatabase.getInstance().getReference("live_widget")
            .addValueEventListener(object : ValueEventListener {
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
                        updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                    )
                    WidgetData.save(this@MainActivity, data)
                    CapibaraWidgetProvider.updateAllWidgets(this@MainActivity)
                    applyDataToUi(data, autoPlay = true)
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun requestPinWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(this, CapibaraWidgetProvider::class.java)
            if (manager.isRequestPinAppWidgetSupported) {
                val callback = PendingIntent.getBroadcast(
                    this, 0, Intent(this, CapibaraWidgetProvider::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                manager.requestPinAppWidget(provider, null, callback)
                return
            }
        }
        Toast.makeText(this, "Ana ekrana basılı tutup Widget'lar menüsünden Capibaram'ı seç", Toast.LENGTH_LONG).show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
            }
        }
    }

    private fun startSyncServiceSafely() {
        try {
            val serviceIntent = Intent(this, SyncService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } catch (e: Exception) {
        }
    }
}
import os

files = {
    ".github/workflows/build.yml": r'''name: Build Android APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.7'

      - name: Build Debug APK
        run: gradle assembleDebug

      - name: Upload APK
        uses: actions/upload-artifact@v4
        with:
          name: Capibaram-Widget-APK
          path: app/build/outputs/apk/debug/app-debug.apk
''',

    "settings.gradle.kts": r'''pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "CapibaramWidget"
include(":app")
''',

    "build.gradle.kts": r'''plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
}
''',

    "gradle.properties": r'''org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
''',

    "app/build.gradle.kts": r'''plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.capibaram.widget"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.capibaram.widget"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-database-ktx")
}
''',

    "app/src/main/AndroidManifest.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <application
        android:allowBackup="true"
        android:icon="@drawable/ic_capy"
        android:label="Capibaram"
        android:supportsRtl="true"
        android:theme="@style/Theme.AppCompat.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <receiver
            android:name=".CapibaraWidgetProvider"
            android:exported="true"
            android:label="Capibaram Widget">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/widget_info" />
        </receiver>

        <service
            android:name=".SyncService"
            android:enabled="true"
            android:exported="false"
            android:foregroundServiceType="dataSync" />

    </application>
</manifest>
''',

    "app/src/main/res/xml/widget_info.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="180dp"
    android:minHeight="110dp"
    android:targetCellWidth="3"
    android:targetCellHeight="2"
    android:updatePeriodMillis="1800000"
    android:initialLayout="@layout/widget_layout"
    android:resizeMode="horizontal|vertical"
    android:widgetCategory="home_screen" />
''',

    "app/src/main/res/drawable/widget_bg.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android"
    android:shape="rectangle">
    <solid android:color="#FFFFFF" />
    <corners android:radius="22dp" />
</shape>
''',

    "app/src/main/res/drawable/ic_capy.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="48"
    android:viewportHeight="48">
    <path
        android:fillColor="#F59E0B"
        android:pathData="M24,4C12.95,4 4,12.95 4,24s8.95,20 20,20 20,-8.95 20,-20S35.05,4 24,4z" />
    <path
        android:fillColor="#1E222D"
        android:pathData="M24,35c-0.5,0 -1,-0.2 -1.4,-0.5C17.2,29.8 14,26.8 14,22.5c0,-3.1 2.4,-5.5 5.5,-5.5 1.8,0 3.5,0.8 4.5,2.2 1,-1.4 2.7,-2.2 4.5,-2.2 3.1,0 5.5,2.4 5.5,5.5 0,4.3 -3.2,7.3 -8.6,12 -0.4,0.3 -0.9,0.5 -1.4,0.5z" />
</vector>
''',

    "app/src/main/res/layout/widget_layout.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:padding="2dp">

    <ImageView
        android:id="@+id/widget_bg_img"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:scaleType="fitXY"
        android:src="@drawable/widget_bg" />

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:padding="14dp">

        <RelativeLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content">

            <TextView
                android:id="@+id/widget_title"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_centerInParent="true"
                android:ellipsize="end"
                android:gravity="center"
                android:maxLines="1"
                android:paddingLeft="28dp"
                android:paddingRight="28dp"
                android:text="CAPİBARAM 🦫"
                android:textAllCaps="true"
                android:textColor="#FFFFFF"
                android:textSize="11sp"
                android:textStyle="bold" />

            <TextView
                android:id="@+id/widget_badge"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_alignParentEnd="true"
                android:layout_centerVertical="true"
                android:background="#33000000"
                android:paddingLeft="6dp"
                android:paddingTop="2dp"
                android:paddingRight="6dp"
                android:paddingBottom="2dp"
                android:text="💖"
                android:textColor="#FFFFFF"
                android:textSize="12sp"
                android:visibility="gone" />
        </RelativeLayout>

        <ImageView
            android:id="@+id/widget_image"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_marginTop="8dp"
            android:layout_weight="1"
            android:scaleType="centerCrop"
            android:visibility="gone" />

        <TextView
            android:id="@+id/spacer_top"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:visibility="visible" />

        <TextView
            android:id="@+id/widget_message"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="6dp"
            android:ellipsize="end"
            android:gravity="center"
            android:maxLines="6"
            android:text="Mesaj bekleniyor..."
            android:textColor="#FFFFFF"
            android:textSize="22sp"
            android:textStyle="bold" />

        <TextView
            android:id="@+id/spacer_bottom"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:visibility="visible" />
    </LinearLayout>
</FrameLayout>
''',

    "app/src/main/java/com/capibaram/widget/WidgetData.kt": r'''package com.capibaram.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64

data class WidgetData(
    val title: String = "SANA NOT",
    val message: String = "Henüz mesaj yok 🦫",
    val imageBase64: String = "",
    val animation: String = "none",
    val bgColor: String = "#1e222d",
    val fgColor: String = "#ffffff",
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
                updatedAt = p.getLong("updatedAt", 0L)
            )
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
''',

    "app/src/main/java/com/capibaram/widget/CapibaraWidgetProvider.kt": r'''package com.capibaram.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

class CapibaraWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CapibaraWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val data = WidgetData.load(context)
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            val bgInt = try { Color.parseColor(data.bgColor) } catch (e: Exception) { Color.parseColor("#1e222d") }
            val fgInt = try { Color.parseColor(data.fgColor) } catch (e: Exception) { Color.WHITE }

            views.setInt(R.id.widget_bg_img, "setColorFilter", bgInt)
            views.setTextColor(R.id.widget_title, fgInt)
            views.setTextColor(R.id.widget_message, fgInt)
            views.setTextViewText(R.id.widget_title, data.title.ifBlank { "SANA NOT" })
            views.setTextViewText(R.id.widget_message, data.message)

            val badgeEmoji = when (data.animation) {
                "hearts" -> "💖"
                "capybara" -> "🦫"
                "sparkles" -> "✨"
                "envelope" -> "💌"
                else -> ""
            }
            if (badgeEmoji.isNotEmpty()) {
                views.setTextViewText(R.id.widget_badge, badgeEmoji)
                views.setViewVisibility(R.id.widget_badge, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_badge, View.GONE)
            }

            val bmp = WidgetData.decodeBitmap(data.imageBase64)
            val msgLen = data.message.trim().length
            if (bmp != null) {
                views.setImageViewBitmap(R.id.widget_image, bmp)
                views.setViewVisibility(R.id.widget_image, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_top, View.GONE)
                views.setViewVisibility(R.id.spacer_bottom, View.GONE)
                val sizeSp = if (msgLen <= 30) 17f else 14f
                views.setTextViewTextSize(R.id.widget_message, TypedValue.COMPLEX_UNIT_SP, sizeSp)
            } else {
                views.setViewVisibility(R.id.widget_image, View.GONE)
                views.setViewVisibility(R.id.spacer_top, View.VISIBLE)
                views.setViewVisibility(R.id.spacer_bottom, View.VISIBLE)
                val sizeSp = when {
                    msgLen <= 20 -> 25f
                    msgLen <= 55 -> 20f
                    else -> 16f
                }
                views.setTextViewTextSize(R.id.widget_message, TypedValue.COMPLEX_UNIT_SP, sizeSp)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("from_widget", true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
''',

    "app/src/main/java/com/capibaram/widget/SyncService.kt": r'''package com.capibaram.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class SyncService : Service() {

    private var listener: ValueEventListener? = null
    private val dbRef = FirebaseDatabase.getInstance().getReference("live_widget")

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        attachFirebaseListener()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "capibaram_sync"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Canlı Widget Bağlantısı",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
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

    private fun attachFirebaseListener() {
        if (listener != null) return
        listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val data = WidgetData(
                    title = snapshot.child("title").getValue(String::class.java) ?: "SANA NOT",
                    message = snapshot.child("message").getValue(String::class.java) ?: "",
                    imageBase64 = snapshot.child("imageBase64").getValue(String::class.java) ?: "",
                    animation = snapshot.child("animation").getValue(String::class.java) ?: "none",
                    bgColor = snapshot.child("bgColor").getValue(String::class.java) ?: "#1e222d",
                    fgColor = snapshot.child("fgColor").getValue(String::class.java) ?: "#ffffff",
                    updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
                )
                WidgetData.save(this@SyncService, data)
                CapibaraWidgetProvider.updateAllWidgets(this@SyncService)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        dbRef.addValueEventListener(listener!!)
    }

    override fun onDestroy() {
        listener?.let { dbRef.removeEventListener(it) }
        listener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
''',

    "app/src/main/java/com/capibaram/widget/AnimationOverlayView.kt": r'''package com.capibaram.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

class AnimationOverlayView(context: Context) : View(context) {

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var alpha: Int,
        val glyph: String
    )

    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private var activeType = "none"
    private var framesLeft = 0

    fun trigger(type: String) {
        if (type == "none" || type.isBlank()) return
        activeType = type
        particles.clear()
        framesLeft = 180

        val w = if (width > 0) width.toFloat() else 1080f
        val h = if (height > 0) height.toFloat() else 2200f

        val glyphs = when (type) {
            "hearts" -> listOf("💖", "❤️", "💕", "💗")
            "capybara" -> listOf("🦫", "🍊", "🌿", "✨")
            "sparkles" -> listOf("✨", "⭐", "💫", "🌟")
            "envelope" -> listOf("💌", "💖", "✨")
            else -> listOf("💖")
        }

        repeat(42) {
            val isRising = (type == "hearts" || type == "envelope")
            particles.add(
                Particle(
                    x = Random.nextFloat() * w,
                    y = if (isRising) h + Random.nextFloat() * 400f else -Random.nextFloat() * 500f,
                    vx = (Random.nextFloat() - 0.5f) * 6f,
                    vy = if (isRising) -(6f + Random.nextFloat() * 9f) else (6f + Random.nextFloat() * 10f),
                    size = 48f + Random.nextFloat() * 54f,
                    alpha = 255,
                    glyph = glyphs.random()
                )
            )
        }
        visibility = VISIBLE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (framesLeft <= 0) {
            visibility = GONE
            return
        }

        for (p in particles) {
            p.x += p.vx
            p.y += p.vy
            if (framesLeft < 40) {
                p.alpha = (p.alpha - 6).coerceAtLeast(0)
            }
            paint.textSize = p.size
            paint.alpha = p.alpha
            canvas.drawText(p.glyph, p.x, p.y, paint)
        }

        framesLeft--
        postInvalidateOnAnimation()
    }
}
''',

    "app/src/main/java/com/capibaram/widget/MainActivity.kt": r'''package com.capibaram.widget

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

        titleView = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            gravity = Gravity.CENTER
        }
        cardLayout.addView(titleView)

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
        titleView.text = data.title
        msgView.text = data.message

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
'''
}

for path, content in files.items():
    dir_name = os.path.dirname(path)
    if dir_name:
        os.makedirs(dir_name, exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)

print("✅ Proje v1.1 olarak güncellendi!")
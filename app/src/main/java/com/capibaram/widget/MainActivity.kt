package com.capibaram.widget

import android.Manifest
import android.app.AlertDialog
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
import androidx.core.content.FileProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    private lateinit var cardLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var msgView: TextView
    private lateinit var imageView: ImageView
    private lateinit var animOverlay: AnimationOverlayView
    private lateinit var updateStatusText: TextView
    private var currentAnim = "none"
    private var lastPlayedTimestamp = 0L

    private val repoOwner = "RedSkull72"
    private val repoName = "capibaram-widget"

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

        updateStatusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }
        container.addView(updateStatusText)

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
        checkForOtaUpdate()
    }

    private fun getInstalledVersionCode(): Long {
        return try {
            val info = packageManager.getPackageInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        } catch (e: Exception) {
            1L
        }
    }

    private fun checkForOtaUpdate() {
        Thread {
            try {
                val apiUrl = URL("https://api.github.com/repos/$repoOwner/$repoName/releases/tags/latest")
                val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode != 200) return@Thread

                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val body = json.optString("body", "")
                val match = Regex("VERSION_CODE=(\\d+)").find(body) ?: return@Thread
                val remoteCode = match.groupValues[1].toLongOrNull() ?: return@Thread
                val localCode = getInstalledVersionCode()

                if (remoteCode > localCode) {
                    val apkUrl = "https://github.com/$repoOwner/$repoName/releases/download/latest/Capibaram.apk"
                    runOnUiThread {
                        if (!isFinishing) {
                            AlertDialog.Builder(this)
                                .setTitle("✨ Yeni Güncelleme Var!")
                                .setMessage("Uygulamaya yeni özellikler eklendi. Eski verilerin silinmeden tek tuşla güncellemek ister misin?")
                                .setPositiveButton("Güncelle") { _, _ ->
                                    downloadAndInstallApk(apkUrl)
                                }
                                .setNegativeButton("Sonra", null)
                                .show()
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun downloadAndInstallApk(apkUrl: String) {
        updateStatusText.setTextColor(Color.parseColor("#F59E0B"))
        updateStatusText.text = "Güncelleme indiriliyor... %0"

        Thread {
            try {
                val url = URL(apkUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                val totalSize = conn.contentLength
                val outFile = File(externalCacheDir, "CapibaramUpdate.apk")
                if (outFile.exists()) outFile.delete()

                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalSize > 0) {
                                val pct = ((downloaded * 100) / totalSize).toInt()
                                runOnUiThread {
                                    updateStatusText.text = "Güncelleme indiriliyor... %$pct"
                                }
                            }
                        }
                    }
                }

                runOnUiThread {
                    updateStatusText.setTextColor(Color.parseColor("#4ADE80"))
                    updateStatusText.text = "İndirme tamamlandı, kurulum açılıyor..."
                    val uri = FileProvider.getUriForFile(
                        this,
                        "$packageName.fileprovider",
                        outFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(installIntent)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateStatusText.setTextColor(Color.parseColor("#F87171"))
                    updateStatusText.text = "Güncelleme indirilemedi: ${e.message}"
                }
            }
        }.start()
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
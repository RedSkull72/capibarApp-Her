package com.capibaram.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var tabInboxBtn: TextView
    private lateinit var tabSendBtn: TextView
    private lateinit var inboxContainer: LinearLayout
    private lateinit var sendContainer: LinearLayout

    // Gelen Kutusu Bileşenleri
    private lateinit var cardLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var badgeView: TextView
    private lateinit var msgView: TextView
    private lateinit var imageView: ImageView
    private lateinit var animOverlay: AnimationOverlayView
    private var currentAnim = "none"
    private var lastPlayedTimestamp = 0L

    // Gönderici Bileşenleri
    private lateinit var previewCard: LinearLayout
    private lateinit var previewTitle: TextView
    private lateinit var previewBadge: TextView
    private lateinit var previewImg: ImageView
    private lateinit var previewMsg: TextView
    private lateinit var pinInput: EditText
    private lateinit var titleInput: EditText
    private lateinit var animSpinner: Spinner
    private lateinit var msgInput: EditText
    private lateinit var statusText: TextView

    private var compressedBase64 = ""
    private var selectedBg = "#1e222d"
    private var selectedFg = "#ffffff"
    private var selectedAnim = "none"
    private var selectedFont = "default"

    private val animValues = listOf("none", "hearts", "capybara", "sparkles", "envelope")
    private val animEmojis = listOf("❌", "💖", "🦫", "✨", "💌")

    private val fonts = listOf(
        "default" to "Modern",
        "cursive" to "El Yazısı",
        "serif" to "Klasik",
        "mono" to "Daktilo"
    )
    private val fontButtons = mutableListOf<TextView>()

    private val themes = listOf(
        "#1e222d" to "#ffffff",
        "#3b1d2a" to "#ffe4e6",
        "#2d231a" to "#fef3c7",
        "#142b24" to "#d1fae5",
        "#261b36" to "#ede9fe",
        "#16263b" to "#e0f2fe",
        "#09090b" to "#fafafa",
        "#fce7f3" to "#831843",
        "#fef3c7" to "#78350f",
        "#f8fafc" to "#0f172a"
    )
    private val themeButtons = mutableListOf<View>()

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) processSelectedImage(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        startSyncServiceSafely()

        val prefs = getSharedPreferences("her_panel_prefs", Context.MODE_PRIVATE)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0F1115"))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 60, 44, 60)
        }

        val header = TextView(this).apply {
            text = "🦫 Capibaram"
            textSize = 23f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 24)
        }
        container.addView(header)

        // Sekme Geçiş Çubuğu
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 8, 8, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181B22"))
                cornerRadius = 28f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 32 }
        }

        tabInboxBtn = TextView(this).apply {
            text = "📥 Gelen"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 22)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchTab(showSend = false) }
        }

        tabSendBtn = TextView(this).apply {
            text = "📤 Gönder"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 22)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchTab(showSend = true) }
        }
        tabBar.addView(tabInboxBtn)
        tabBar.addView(tabSendBtn)
        container.addView(tabBar)

        // --- SEKME 1: GELEN ---
        inboxContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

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
            ).apply { addRule(RelativeLayout.CENTER_IN_PARENT) }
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
        inboxContainer.addView(cardLayout)

        val replayBtn = makeButton("✨ Animasyonu Tekrar Oynat", "#F59E0B", "#000000") {
            animOverlay.trigger(if (currentAnim == "none") "hearts" else currentAnim)
        }
        inboxContainer.addView(replayBtn)

        val pinWidgetBtn = makeButton("📲 Ana Ekrana Widget Ekle", "#252A36", "#FFFFFF") {
            requestPinWidget()
        }
        inboxContainer.addView(pinWidgetBtn)
        container.addView(inboxContainer)

        // --- SEKME 2: GÖNDER (ONDAN SANA) ---
        sendContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 36, 40, 36)
            minimumHeight = 340
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 32 }
        }

        val pTopRow = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        previewTitle = TextView(this).apply {
            text = "ONDAN NOT"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            gravity = Gravity.CENTER
            setPadding(140, 0, 140, 0)
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply { addRule(RelativeLayout.CENTER_IN_PARENT) }
        }
        pTopRow.addView(previewTitle)

        previewBadge = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(20, 6, 20, 6)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#44000000"))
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
        pTopRow.addView(previewBadge)
        previewCard.addView(pTopRow)

        previewImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                400
            ).apply {
                topMargin = 24
                bottomMargin = 16
            }
        }
        previewCard.addView(previewImg)

        previewMsg = TextView(this).apply {
            text = "Buraya yazdığın not onun ana ekranına düşecek..."
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 24
                bottomMargin = 12
            }
        }
        previewCard.addView(previewMsg)
        sendContainer.addView(previewCard)

        val formCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181B22"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 40f
            }
        }

        formCard.addView(makeLabel("Şifre (PIN)"))
        pinInput = makeInput("Şifreyi gir").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("saved_pin", ""))
        }
        formCard.addView(pinInput)

        val rowTitleAnim = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 }
        }

        val colTitle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f).apply {
                rightMargin = 20
            }
        }
        colTitle.addView(makeLabel("Üst Başlık"))
        titleInput = makeInput("ONDAN NOT").apply {
            setText("ONDAN NOT")
            filters = arrayOf(InputFilter.LengthFilter(25))
        }
        colTitle.addView(titleInput)
        rowTitleAnim.addView(colTitle)

        val colAnim = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        colAnim.addView(makeLabel("Animasyon"))
        animSpinner = Spinner(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101318"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 24f
            }
            minimumHeight = 115
            adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_item, animEmojis) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return (super.getView(position, convertView, parent) as TextView).apply {
                        gravity = Gravity.CENTER
                        textSize = 20f
                        setTextColor(Color.WHITE)
                    }
                }
                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                        gravity = Gravity.CENTER
                        textSize = 22f
                        setPadding(20, 24, 20, 24)
                        setBackgroundColor(Color.parseColor("#181B22"))
                        setTextColor(Color.WHITE)
                    }
                }
            }
        }
        colAnim.addView(animSpinner)
        rowTitleAnim.addView(colAnim)
        formCard.addView(rowTitleAnim)

        formCard.addView(makeLabel("Yazı Tipi", topMargin = 24))
        val fontRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        fonts.forEachIndexed { idx, pair ->
            val fBtn = TextView(this).apply {
                text = pair.second
                textSize = 13f
                typeface = WidgetData.getTypeface(pair.first)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(12, 22, 12, 22)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < fonts.lastIndex) rightMargin = 14
                }
                setOnClickListener {
                    selectedFont = pair.first
                    refreshFontSelection(idx)
                    updatePreviewStyle()
                }
            }
            fontButtons.add(fBtn)
            fontRow.addView(fBtn)
        }
        formCard.addView(fontRow)

        formCard.addView(makeLabel("Mesajın", topMargin = 24))
        msgInput = makeInput("Mesajını yaz...").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
        }
        formCard.addView(msgInput)

        formCard.addView(makeLabel("Fotoğraf", topMargin = 24))
        val photoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val pickPhotoBtn = Button(this).apply {
            text = "🖼️ Galeriden Seç"
            setTextColor(Color.WHITE)
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#252A36"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f).apply {
                rightMargin = 16
            }
            setOnClickListener { pickImageLauncher.launch("image/*") }
        }
        val clearPhotoBtn = Button(this).apply {
            text = "Kaldır"
            setTextColor(Color.parseColor("#F87171"))
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#252A36"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                compressedBase64 = ""
                previewImg.visibility = View.GONE
                updatePreviewStyle()
            }
        }
        photoRow.addView(pickPhotoBtn)
        photoRow.addView(clearPhotoBtn)
        formCard.addView(photoRow)

        formCard.addView(makeLabel("Widget Rengi", topMargin = 24))
        val paletteRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val paletteRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 18 }
        }

        themes.forEachIndexed { index, pair ->
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(86, 86).apply { rightMargin = 22 }
                setOnClickListener {
                    selectedBg = pair.first
                    selectedFg = pair.second
                    refreshThemeSelection(index)
                    updatePreviewStyle()
                }
            }
            themeButtons.add(swatch)
            if (index < 5) paletteRow1.addView(swatch) else paletteRow2.addView(swatch)
        }
        formCard.addView(paletteRow1)
        formCard.addView(paletteRow2)

        val sendBtn = Button(this).apply {
            text = "Ekranına Gönder 🚀"
            setTextColor(Color.BLACK)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F59E0B"))
                cornerRadius = 28f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 36 }
            setOnClickListener { sendToFirebase() }
        }
        formCard.addView(sendBtn)

        statusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        formCard.addView(statusText)
        sendContainer.addView(formCard)
        container.addView(sendContainer)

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

        setupSendListeners()
        refreshFontSelection(0)
        refreshThemeSelection(0)
        updatePreviewStyle()

        switchTab(showSend = false)
        applyDataToUi(WidgetData.load(this), autoPlay = true)
        listenLiveFirebase()
    }

    private fun switchTab(showSend: Boolean) {
        sendContainer.visibility = if (showSend) View.VISIBLE else View.GONE
        inboxContainer.visibility = if (showSend) View.GONE else View.VISIBLE

        tabInboxBtn.background = if (!showSend) GradientDrawable().apply {
            setColor(Color.parseColor("#F59E0B"))
            cornerRadius = 22f
        } else null
        tabInboxBtn.setTextColor(if (!showSend) Color.BLACK else Color.parseColor("#94A3B8"))

        tabSendBtn.background = if (showSend) GradientDrawable().apply {
            setColor(Color.parseColor("#F59E0B"))
            cornerRadius = 22f
        } else null
        tabSendBtn.setTextColor(if (showSend) Color.BLACK else Color.parseColor("#94A3B8"))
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
            ).apply { topMargin = 28 }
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

        badgeView.visibility = if (data.animation != "none" && data.animation.isNotBlank()) View.VISIBLE else View.GONE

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
                    applyDataToUi(data, autoPlay = inboxContainer.visibility == View.VISIBLE)
                }

                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun setupSendListeners() {
        titleInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                previewTitle.text = s?.toString()?.ifBlank { " " } ?: " "
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        msgInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                previewMsg.text = s?.toString()?.ifBlank { " " } ?: " "
                updatePreviewStyle()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        animSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedAnim = animValues[position]
                previewBadge.visibility = if (selectedAnim == "none") View.GONE else View.VISIBLE
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun refreshFontSelection(activeIndex: Int) {
        fontButtons.forEachIndexed { i, btn ->
            btn.background = GradientDrawable().apply {
                cornerRadius = 22f
                if (i == activeIndex) {
                    setColor(Color.parseColor("#252A36"))
                    setStroke(4, Color.parseColor("#F59E0B"))
                } else {
                    setColor(Color.parseColor("#101318"))
                    setStroke(2, Color.parseColor("#2A2F3D"))
                }
            }
        }
    }

    private fun refreshThemeSelection(activeIndex: Int) {
        themeButtons.forEachIndexed { i, btn ->
            val bgHex = themes[i].first
            btn.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
                if (i == activeIndex) {
                    setStroke(6, Color.parseColor("#F59E0B"))
                } else {
                    setStroke(3, Color.parseColor("#44FFFFFF"))
                }
            }
        }
    }

    private fun updatePreviewStyle() {
        val bgInt = Color.parseColor(selectedBg)
        val fgInt = Color.parseColor(selectedFg)
        previewCard.background = GradientDrawable().apply {
            setColor(bgInt)
            cornerRadius = 52f
        }
        previewTitle.setTextColor(fgInt)
        previewMsg.setTextColor(fgInt)
        previewTitle.typeface = WidgetData.getTypeface(selectedFont)
        previewMsg.typeface = WidgetData.getTypeface(selectedFont)

        val len = msgInput.text.toString().trim().length
        val hasImg = previewImg.visibility == View.VISIBLE
        val sizeSp = if (hasImg) {
            if (len <= 30) 17f else 14f
        } else {
            when {
                len <= 20 -> 24f
                len <= 55 -> 19f
                else -> 16f
            }
        }
        previewMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    }

    private fun processSelectedImage(uri: Uri) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val maxDim = maxOf(w, h)
                    if (maxDim > 500) {
                        val ratio = 500f / maxDim
                        decoder.setTargetSize((w * ratio).toInt(), (h * ratio).toInt())
                    }
                }
            } else {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream) ?: return
                    val maxDim = maxOf(raw.width, raw.height)
                    if (maxDim > 500) {
                        val ratio = 500f / maxDim
                        Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
                    } else {
                        raw
                    }
                }
            }

            if (bitmap != null) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 75, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                compressedBase64 = "data:image/jpeg;base64,$b64"
                previewImg.setImageBitmap(bitmap)
                previewImg.visibility = View.VISIBLE
                updatePreviewStyle()
            }
        } catch (e: Exception) {
            statusText.setTextColor(Color.parseColor("#F87171"))
            statusText.text = "Fotoğraf işlenemedi: ${e.message}"
        }
    }

    private fun sendToFirebase() {
        val pin = pinInput.text.toString().trim()
        if (pin.isEmpty()) {
            statusText.setTextColor(Color.parseColor("#F87171"))
            statusText.text = "Önce şifreyi gir."
            return
        }

        getSharedPreferences("her_panel_prefs", Context.MODE_PRIVATE).edit()
            .putString("saved_pin", pin)
            .apply()

        statusText.setTextColor(Color.parseColor("#FBBF24"))
        statusText.text = "Gönderiliyor..."

        val payload = mapOf(
            "pin" to pin,
            "title" to titleInput.text.toString().trim(),
            "message" to msgInput.text.toString().trim(),
            "imageBase64" to compressedBase64,
            "animation" to selectedAnim,
            "bgColor" to selectedBg,
            "fgColor" to selectedFg,
            "font" to selectedFont,
            "updatedAt" to System.currentTimeMillis()
        )

        FirebaseDatabase.getInstance().getReference("live_widget_him")
            .setValue(payload)
            .addOnSuccessListener {
                statusText.setTextColor(Color.parseColor("#4ADE80"))
                statusText.text = "✅ Gönderildi! Ekranı güncellendi."
            }
            .addOnFailureListener { err ->
                statusText.setTextColor(Color.parseColor("#F87171"))
                statusText.text = "Hata: ${err.message}"
            }
    }

    private fun makeLabel(textStr: String, topMargin: Int = 0): TextView {
        return TextView(this).apply {
            text = textStr
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                this.topMargin = topMargin
                bottomMargin = 10
            }
        }
    }

    private fun makeInput(hintStr: String): EditText {
        return EditText(this).apply {
            hint = hintStr
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101318"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 24f
            }
        }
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
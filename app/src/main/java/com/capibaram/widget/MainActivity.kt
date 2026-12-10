package com.capibaram.widget

import android.Manifest
import android.app.DatePickerDialog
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
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
import androidx.core.content.FileProvider
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tabSendBtn: TextView
    private lateinit var tabInboxBtn: TextView
    private lateinit var tabSharedBtn: TextView
    private lateinit var tabMemoriesBtn: TextView

    private lateinit var sendContainer: LinearLayout
    private lateinit var inboxContainer: LinearLayout
    private lateinit var sharedContainer: LinearLayout
    private lateinit var memoriesContainer: LinearLayout

    // Ortak PIN
    private lateinit var pinInput: EditText

    // 1. Kutu: Ana Not Widget'i Bilesenleri (Fotografsiz)
    private lateinit var previewCard: LinearLayout
    private lateinit var previewVoiceBadge: TextView
    private lateinit var previewTitle: TextView
    private lateinit var previewBadge: TextView
    private lateinit var previewMsg: TextView
    private lateinit var previewCountdown: TextView
    private lateinit var titleInput: EditText
    private lateinit var animSpinner: Spinner
    private lateinit var msgInput: EditText
    private lateinit var recordVoiceBtn: Button
    private lateinit var noteStatusText: TextView

    // 2. Kutu: 2x2 Fotograf Widget'i Bilesenleri
    private lateinit var photoPreviewImg: ImageView
    private lateinit var photoPreviewPlaceholder: TextView
    private lateinit var photoStatusText: TextView

    // 3. Kutu: 1x2 Durum Widget'i Bilesenleri
    private lateinit var durumStatusText: TextView

    // Gelen Kutusu Bilesenleri
    private lateinit var inboxCard: LinearLayout
    private lateinit var inboxVoiceBadge: TextView
    private lateinit var inboxTitle: TextView
    private lateinit var inboxBadge: TextView
    private lateinit var inboxMsg: TextView
    private lateinit var inboxCountdown: TextView
    private lateinit var playVoiceBtn: Button
    private lateinit var inboxPhotoCard: LinearLayout
    private lateinit var inboxPhotoImg: ImageView
    private lateinit var animOverlay: AnimationOverlayView

    // Ortak Sekme Bilesenleri
    private lateinit var thumbPad: TextView
    private lateinit var thumbStatusTxt: TextView
    private lateinit var capyMoodTxt: TextView
    private lateinit var capyStatsTxt: TextView
    private lateinit var partnerLiveBox: TextView
    private lateinit var alarmMsgInput: EditText
    private lateinit var sharedFeedbackTxt: TextView

    private var currentInboxAnim = "none"
    private var currentInboxVoiceB64 = ""
    private var lastPlayedTimestamp = 0L
    private var lastViewedSentTs = 0L
    private var lastThumbPingTs = 0L
    private var lastKissVibrateTs = 0L

    private var compressedBase64 = ""
    private var recordedVoiceBase64 = ""
    private var recordedVoiceSec = 0
    private var selectedBg = "#1e222d"
    private var selectedFg = "#ffffff"
    private var selectedAnim = "none"
    private var selectedFont = "default"
    private var selectedStatus = ""

    private var mediaRecorder: MediaRecorder? = null
    private var voicePlayer: MediaPlayer? = null
    private var isRecording = false
    private var recordStartMs = 0L
    private val uiHandler = Handler(Looper.getMainLooper())

    private var currentCapyCount = 0

    private val animValues = listOf("none", "hearts", "capybara", "sparkles", "envelope")
    private val animEmojis = listOf("❌", "💖", "🦫", "✨", "💌")
    private val statusChipViews = mutableListOf<TextView>()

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
        "#3f1d1d" to "#fee2e2",
        "#1e293b" to "#f8fafc",
        "#2e1065" to "#f3e8ff",
        "#fce7f3" to "#831843",
        "#fef3c7" to "#78350f",
        "#dcfce7" to "#14532d",
        "#e0f2fe" to "#0c4a6e",
        "#f8fafc" to "#0f172a"
    )
    private val themeButtons = mutableListOf<View>()

    private var pendingCameraUri: Uri? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) processSelectedImage(uri)
    }

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success: Boolean ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processSelectedImage(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppConfig.ensureFirebase(this)
        requestNotificationPermissionIfNeeded()
        startSyncServiceSafely()

        val rootFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0F1115"))
        }

        val scroll = ScrollView(this).apply { isFillViewport = true }

        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(42, 56, 42, 64)
        }

        val header = TextView(this).apply {
            text = "🦫 CapibarApp"
            textSize = 23f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 22)
        }
        mainCol.addView(header)

        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(6, 6, 6, 6)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181B22"))
                cornerRadius = 26f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 28 }
        }

        tabSendBtn = makeTabButton("📤 Gönder") { switchTab(0) }
        tabInboxBtn = makeTabButton("📥 Gelen") { switchTab(1) }
        tabSharedBtn = makeTabButton("✨ Ortak") { switchTab(2) }
        tabMemoriesBtn = makeTabButton("🕰️ Anılar") { switchTab(3) }
        tabBar.addView(tabSendBtn)
        tabBar.addView(tabInboxBtn)
        tabBar.addView(tabSharedBtn)
        tabBar.addView(tabMemoriesBtn)
        mainCol.addView(tabBar)

        buildSendTab(mainCol)
        buildInboxTab(mainCol)
        buildSharedTab(mainCol)

        memoriesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        mainCol.addView(memoriesContainer)

        scroll.addView(mainCol)
        rootFrame.addView(scroll)

        animOverlay = AnimationOverlayView(this)
        rootFrame.addView(
            animOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(rootFrame)

        setupSendListeners()
        refreshStatusChips(0)
        refreshFontSelection(0)
        refreshThemeSelection(0)
        updatePreviewStyle()

        val requestedTab = intent.getIntExtra("open_tab", -1)
        val fromWidget = intent.getBooleanExtra("from_widget", false)
        val initialTab = if (requestedTab in 0..3) requestedTab else AppConfig.DEFAULT_TAB
        switchTab(initialTab)
        applyInboxData(WidgetData.load(this), autoPlay = (initialTab == 1))
        if (fromWidget) sendViewedEvent()

        listenLiveInbox()
        listenPartnerStatus()
        listenMeetup()
        listenCapybara()
        listenThumbKiss()
        listenMemories()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tab = intent.getIntExtra("open_tab", -1)
        if (tab in 0..3) {
            switchTab(tab)
            if (tab == 1) applyInboxData(WidgetData.load(this), autoPlay = true)
        }
        if (intent.getBooleanExtra("from_widget", false)) {
            sendViewedEvent()
        }
    }

    override fun onResume() {
        super.onResume()
        AppConfig.pushBatteryNow(this)
    }

    override fun onPause() {
        super.onPause()
        setThumbKissState(false)
        if (isRecording) stopVoiceRecording()
        stopVoicePlayback()
    }

    private fun buildSendTab(parent: LinearLayout) {
        sendContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // 0. Ortak PIN Kutusu
        val pinCard = makeCardBox(bottomMargin = 24)
        pinCard.addView(makeLabel("🔐 Güvenlik PIN'i"))
        pinInput = makeInput("Örn: 2709").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(AppConfig.getSavedPin(this@MainActivity))
        }
        pinCard.addView(pinInput)
        sendContainer.addView(pinCard)

        // ======================================================
        // 1. KUTU: ANA NOT WIDGET'I (Fotografsiz)
        // ======================================================
        val noteCard = makeCardBox(bottomMargin = 28)
        noteCard.addView(makeSectionHeader("📝 Ana Not Widget'ı"))

        previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 32)
            minimumHeight = 280
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 26 }
        }

        val topRow = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        previewVoiceBadge = TextView(this).apply {
            text = "🔊 Ses"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(16, 6, 16, 6)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#44000000"))
                cornerRadius = 24f
            }
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        topRow.addView(previewVoiceBadge)

        previewTitle = TextView(this).apply {
            text = "BAŞLIK"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            isAllCaps = true
            gravity = Gravity.CENTER
            setPadding(135, 0, 135, 0)
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply { addRule(RelativeLayout.CENTER_IN_PARENT) }
        }
        topRow.addView(previewTitle)

        previewBadge = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(16, 6, 16, 6)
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
        topRow.addView(previewBadge)
        previewCard.addView(topRow)

        previewMsg = TextView(this).apply {
            text = "Buraya yazdığın not anında ekranına düşecek..."
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 22; bottomMargin = 10 }
        }
        previewCard.addView(previewMsg)

        previewCountdown = TextView(this).apply {
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, 10, 0, 0)
        }
        previewCard.addView(previewCountdown)
        noteCard.addView(previewCard)

        val rowTitleAnim = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val colTitle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f).apply { rightMargin = 18 }
        }
        colTitle.addView(makeLabel("Üst Başlık"))
        titleInput = makeInput("BAŞLIK").apply {
            setText("BAŞLIK")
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
                        gravity = Gravity.CENTER; textSize = 20f; setTextColor(Color.WHITE)
                    }
                }
                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                        gravity = Gravity.CENTER; textSize = 22f; setPadding(20, 24, 20, 24)
                        setBackgroundColor(Color.parseColor("#181B22")); setTextColor(Color.WHITE)
                    }
                }
            }
        }
        colAnim.addView(animSpinner)
        rowTitleAnim.addView(colAnim)
        noteCard.addView(rowTitleAnim)

        noteCard.addView(makeLabel("Yazı Tipi", topMargin = 22))
        val fontRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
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
        noteCard.addView(fontRow)

        noteCard.addView(makeLabel("Mesajın", topMargin = 22))
        msgInput = makeInput("Mesajını yaz...").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
        }
        noteCard.addView(msgInput)

        noteCard.addView(makeLabel("Sesli Not (Max 10 sn)", topMargin = 22))
        val voiceRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recordVoiceBtn = makeSmallBtn("🎙️ Ses Kaydet", "#252A36", "#FFFFFF", 2f, 14) {
            toggleVoiceRecording()
        }
        voiceRow.addView(recordVoiceBtn)
        voiceRow.addView(makeSmallBtn("Sil", "#252A36", "#F87171", 1f, 0) {
            if (isRecording) stopVoiceRecording()
            recordedVoiceBase64 = ""
            recordedVoiceSec = 0
            recordVoiceBtn.text = "🎙️ Ses Kaydet"
            updatePreviewStyle()
        })
        noteCard.addView(voiceRow)

        noteCard.addView(makeLabel("Widget Rengi", topMargin = 22))
        val paletteRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val paletteRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        }
        val paletteRow3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        }

        themes.forEachIndexed { index, pair ->
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(82, 82).apply { rightMargin = 20 }
                setOnClickListener {
                    selectedBg = pair.first
                    selectedFg = pair.second
                    refreshThemeSelection(index)
                    updatePreviewStyle()
                }
            }
            themeButtons.add(swatch)
            when {
                index < 5 -> paletteRow1.addView(swatch)
                index < 10 -> paletteRow2.addView(swatch)
                else -> paletteRow3.addView(swatch)
            }
        }
        noteCard.addView(paletteRow1)
        noteCard.addView(paletteRow2)
        noteCard.addView(paletteRow3)

        noteCard.addView(makeFullBtn("Gönder", "#F59E0B", "#000000", 30) { sendNoteToFirebase() })

        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        }
        quickRow.addView(makeSmallBtn("💓 Özledim", "#3B1D2A", "#FFFFFF", 1f, 14) { sendHeartbeat() })
        quickRow.addView(makeSmallBtn("📅 Buluşma Günü", "#252A36", "#FFFFFF", 1f, 0) { openMeetupPicker() })
        noteCard.addView(quickRow)

        noteStatusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        noteCard.addView(noteStatusText)
        sendContainer.addView(noteCard)

        // ======================================================
        // 2. KUTU: 2x2 FOTOGRAF WIDGET'I (Kendi guncelle butonu)
        // ======================================================
        val photoCard = makeCardBox(bottomMargin = 28)
        photoCard.addView(makeSectionHeader("🖼️ Fotoğraf Widget'ı (2x2)"))

        val photoPreviewHolder = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(420, 420).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = 22
            }
        }

        photoPreviewPlaceholder = TextView(this).apply {
            text = "🖼️\nFotoğraf Seçilmedi"
            textSize = 13f
            setTextColor(Color.parseColor("#64748B"))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101318"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 48f
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        photoPreviewHolder.addView(photoPreviewPlaceholder)

        photoPreviewImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        photoPreviewHolder.addView(photoPreviewImg)
        photoCard.addView(photoPreviewHolder)

        val photoPickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        photoPickRow.addView(makeSmallBtn("📸 Kamera", "#252A36", "#FFFFFF", 1.25f, 12) {
            launchCamera()
        })
        photoPickRow.addView(makeSmallBtn("🖼️ Galeri", "#252A36", "#FFFFFF", 1.25f, 12) {
            pickImageLauncher.launch("image/*")
        })
        photoPickRow.addView(makeSmallBtn("Kaldır", "#252A36", "#F87171", 0.9f, 0) {
            compressedBase64 = ""
            photoPreviewImg.visibility = View.GONE
            photoPreviewPlaceholder.visibility = View.VISIBLE
            photoStatusText.setTextColor(Color.parseColor("#94A3B8"))
            photoStatusText.text = "Widget'tan silmek için 'Fotoğrafı Güncelle'ye bas."
        })
        photoCard.addView(photoPickRow)

        photoCard.addView(makeFullBtn("Fotoğrafı Güncelle", "#F59E0B", "#000000", 20) {
            sendPhotoToFirebase()
        })

        photoStatusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        photoCard.addView(photoStatusText)
        sendContainer.addView(photoCard)

        // ======================================================
        // 3. KUTU: 1x2 DURUM WIDGET'I
        // ======================================================
        val statusCard = makeCardBox(bottomMargin = 12)
        statusCard.addView(makeSectionHeader("🔋 Durum Widget'ı (1x2)"))
        statusCard.addView(TextView(this).apply {
            text = "Seçtiğin durum 1x2 widget'ta anında güncellenir, pil otomatik senkronize olur."
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, 18)
        })

        val statusScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        AppConfig.STATUS_OPTIONS.forEachIndexed { idx, st ->
            val chip = TextView(this).apply {
                text = if (st.isEmpty()) "❌ Yok" else st
                textSize = 12f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                setPadding(24, 16, 24, 16)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = 14 }
                setOnClickListener {
                    selectedStatus = st
                    refreshStatusChips(idx)
                    pushQuickStatus(st)
                }
            }
            statusChipViews.add(chip)
            statusRow.addView(chip)
        }
        statusScroll.addView(statusRow)
        statusCard.addView(statusScroll)

        durumStatusText = TextView(this).apply {
            text = ""
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        statusCard.addView(durumStatusText)
        sendContainer.addView(statusCard)

        parent.addView(sendContainer)
    }

    private fun buildInboxTab(parent: LinearLayout) {
        inboxContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        // Ana Not Karti (Fotografsiz)
        inboxCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 44, 44, 44)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val inboxTopRow = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        inboxVoiceBadge = TextView(this).apply {
            text = "🔊 Ses"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(16, 6, 16, 6)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#44000000"))
                cornerRadius = 24f
            }
            layoutParams = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                addRule(RelativeLayout.CENTER_VERTICAL)
            }
        }
        inboxTopRow.addView(inboxVoiceBadge)

        inboxTitle = TextView(this).apply {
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
        inboxTopRow.addView(inboxTitle)

        inboxBadge = TextView(this).apply {
            text = "✨ Dokun"
            textSize = 10f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(16, 6, 16, 6)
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
        inboxTopRow.addView(inboxBadge)
        inboxCard.addView(inboxTopRow)

        inboxMsg = TextView(this).apply {
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 22, 0, 0)
        }
        inboxCard.addView(inboxMsg)

        inboxCountdown = TextView(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, 18, 0, 0)
        }
        inboxCard.addView(inboxCountdown)
        inboxContainer.addView(inboxCard)

        playVoiceBtn = makeFullBtn("🔊 Sesli Notu Dinle", "#14532D", "#FFFFFF", 22) {
            playInboxVoice()
        }.apply { visibility = View.GONE }
        inboxContainer.addView(playVoiceBtn)

        inboxContainer.addView(makeFullBtn("✨ Animasyonu Tekrar Oynat", "#F59E0B", "#000000", 22) {
            animOverlay.trigger(if (currentInboxAnim == "none") "hearts" else currentInboxAnim)
            sendViewedEvent()
        })

        // Ayri 2x2 Gelen Fotograf Karti
        inboxPhotoCard = makeCardBox(bottomMargin = 0).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 26 }
        }
        inboxPhotoCard.addView(makeLabel("🖼️ Gelen Fotoğraf (2x2)"))
        inboxPhotoImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8 }
        }
        inboxPhotoCard.addView(inboxPhotoImg)
        inboxContainer.addView(inboxPhotoCard)

        inboxContainer.addView(makeLabel("Ana Ekrana Widget Ekle", topMargin = 32))
        inboxContainer.addView(makeFullBtn("📲 Ana Not Widget'ı Ekle", "#252A36", "#FFFFFF", 8) {
            requestPinWidget(CapibaraWidgetProvider::class.java, "CapibarApp Not")
        })
        val subWidgetsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        }
        subWidgetsRow.addView(makeSmallBtn("🔋 1x2 Durum", "#252A36", "#FFFFFF", 1f, 14) {
            requestPinWidget(StatusWidgetProvider::class.java, "CapibarApp Durum (1x2)")
        })
        subWidgetsRow.addView(makeSmallBtn("🖼️ 2x2 Fotoğraf", "#252A36", "#FFFFFF", 1f, 0) {
            requestPinWidget(PhotoWidgetProvider::class.java, "CapibarApp Fotoğraf (2x2)")
        })
        inboxContainer.addView(subWidgetsRow)

        parent.addView(inboxContainer)
    }

    private fun buildSharedTab(parent: LinearLayout) {
        sharedContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val liveCard = makeCardBox(bottomMargin = 24)
        liveCard.addView(makeLabel("Canlı Durum & Pil"))
        partnerLiveBox = TextView(this).apply {
            text = "Henüz veri yok 🦫"
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(8f, 1.1f)
        }
        liveCard.addView(partnerLiveBox)
        sharedContainer.addView(liveCard)

        val kissCard = makeCardBox(bottomMargin = 24).apply { gravity = Gravity.CENTER_HORIZONTAL }
        kissCard.addView(makeLabel("👆 Parmak Öpücüğü (Aynı Anda Basılı Tut)"))

        thumbPad = TextView(this).apply {
            text = "👆"
            textSize = 48f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#252A36"))
                setStroke(6, Color.parseColor("#F59E0B"))
            }
            layoutParams = LinearLayout.LayoutParams(240, 240).apply { topMargin = 16; bottomMargin = 16 }
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        setThumbKissState(true)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        setThumbKissState(false)
                        true
                    }
                    else -> false
                }
            }
        }
        kissCard.addView(thumbPad)

        thumbStatusTxt = TextView(this).apply {
            text = "Basılı tutunca haber gider, o da basınca titrer 💓"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }
        kissCard.addView(thumbStatusTxt)
        sharedContainer.addView(kissCard)

        val capyCard = makeCardBox(bottomMargin = 24).apply { gravity = Gravity.CENTER_HORIZONTAL }
        capyCard.addView(makeLabel("🦫 Ortak Kapibaramız"))

        capyMoodTxt = TextView(this).apply {
            text = "🦫 Capibaran acıktı 🍊"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 8)
        }
        capyCard.addView(capyMoodTxt)

        capyStatsTxt = TextView(this).apply {
            text = "Toplam 0 mandalina yedi"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }
        capyCard.addView(capyStatsTxt)

        capyCard.addView(makeFullBtn("🍊 Mandalina Ver", "#F59E0B", "#000000", 22) {
            feedCapybara()
        })
        sharedContainer.addView(capyCard)

        val alarmCard = makeCardBox(bottomMargin = 24)
        alarmCard.addView(makeLabel("⏰ Uzaktan Uyandırma Alarmı"))
        alarmCard.addView(TextView(this).apply {
            text = "Telefon sessizde olsa bile kısık başlayıp yavaşça yükselen alarm çalar."
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, 16)
        })
        alarmMsgInput = makeInput("Alarm notu (Örn: Uyan aşkım geç kaldın!)")
        alarmCard.addView(alarmMsgInput)
        alarmCard.addView(makeFullBtn("🚨 Alarm Çaldır", "#DC2626", "#FFFFFF", 20) {
            triggerRemoteAlarm()
        })

        sharedFeedbackTxt = TextView(this).apply {
            text = ""
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        alarmCard.addView(sharedFeedbackTxt)
        sharedContainer.addView(alarmCard)

        parent.addView(sharedContainer)
    }

    private fun switchTab(tabIndex: Int) {
        sendContainer.visibility = if (tabIndex == 0) View.VISIBLE else View.GONE
        inboxContainer.visibility = if (tabIndex == 1) View.VISIBLE else View.GONE
        sharedContainer.visibility = if (tabIndex == 2) View.VISIBLE else View.GONE
        memoriesContainer.visibility = if (tabIndex == 3) View.VISIBLE else View.GONE

        val tabs = listOf(tabSendBtn, tabInboxBtn, tabSharedBtn, tabMemoriesBtn)
        tabs.forEachIndexed { idx, btn ->
            btn.background = if (idx == tabIndex) GradientDrawable().apply {
                setColor(Color.parseColor("#F59E0B"))
                cornerRadius = 20f
            } else null
            btn.setTextColor(if (idx == tabIndex) Color.BLACK else Color.parseColor("#94A3B8"))
        }
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            MediaRecorder()
        }
    }

    private fun toggleVoiceRecording() {
        if (isRecording) {
            stopVoiceRecording()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 20)
            Toast.makeText(this, "Mikrofon iznini verip tekrar bas", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val outFile = File(cacheDir, "voice_rec.m4a")
            mediaRecorder = createMediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24000)
                setAudioSamplingRate(16000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            recordStartMs = System.currentTimeMillis()
            recordVoiceBtn.text = "⏹️ Kayıt: 0/10 sn"
            updateRecordTimer()
        } catch (e: Exception) {
            noteStatusText.setTextColor(Color.parseColor("#F87171"))
            noteStatusText.text = "Kayıt başlatılamadı: ${e.message}"
        }
    }

    private fun updateRecordTimer() {
        if (!isRecording) return
        val sec = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt()
        if (sec >= 10) {
            stopVoiceRecording()
            return
        }
        recordVoiceBtn.text = "⏹️ Durdur ($sec/10 sn)"
        uiHandler.postDelayed({ updateRecordTimer() }, 500L)
    }

    private fun stopVoiceRecording() {
        if (!isRecording) return
        isRecording = false
        val dur = (((System.currentTimeMillis() - recordStartMs) / 1000L).toInt()).coerceIn(1, 10)
        try { mediaRecorder?.stop() } catch (_: Exception) {}
        try { mediaRecorder?.release() } catch (_: Exception) {}
        mediaRecorder = null

        val file = File(cacheDir, "voice_rec.m4a")
        if (file.exists() && file.length() > 100) {
            recordedVoiceBase64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            recordedVoiceSec = dur
            recordVoiceBtn.text = "✅ Ses Hazır (${dur} sn)"
            updatePreviewStyle()
        } else {
            recordVoiceBtn.text = "🎙️ Ses Kaydet"
        }
    }

    private fun playInboxVoice() {
        if (voicePlayer != null) {
            stopVoicePlayback()
            return
        }
        if (currentInboxVoiceB64.isBlank()) return
        try {
            val bytes = Base64.decode(currentInboxVoiceB64, Base64.DEFAULT)
            val tmp = File(cacheDir, "voice_play.m4a")
            FileOutputStream(tmp).use { it.write(bytes) }
            voicePlayer = MediaPlayer().apply {
                setDataSource(tmp.absolutePath)
                prepare()
                setOnCompletionListener { stopVoicePlayback() }
                start()
            }
            playVoiceBtn.text = "⏹️ Sesi Durdur"
            sendViewedEvent()
        } catch (_: Exception) {
            Toast.makeText(this, "Ses oynatılamadı", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopVoicePlayback() {
        try {
            voicePlayer?.stop()
            voicePlayer?.release()
        } catch (_: Exception) {}
        voicePlayer = null
        val d = WidgetData.load(this)
        playVoiceBtn.text = if (d.voiceSec > 0) "🔊 Sesli Notu Dinle (${d.voiceSec} sn)" else "🔊 Sesli Notu Dinle"
    }

    private fun setThumbKissState(active: Boolean) {
        val pin = resolvePin() ?: return
        val now = System.currentTimeMillis()
        FirebaseDatabase.getInstance().getReference("thumb_kiss").child(AppConfig.MY_ROLE)
            .setValue(mapOf("active" to active, "ts" to now, "pin" to pin))

        thumbPad.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (active) "#F59E0B" else "#252A36"))
            setStroke(6, Color.parseColor(if (active) "#FFFFFF" else "#F59E0B"))
        }

        if (active && now - lastThumbPingTs > 15_000L) {
            lastThumbPingTs = now
            FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
                .setValue(mapOf("type" to "thumb_ping", "ts" to now, "pin" to pin))
        }
    }

    private fun listenThumbKiss() {
        FirebaseDatabase.getInstance().getReference("thumb_kiss")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val now = System.currentTimeMillis()
                    val myAct = snapshot.child(AppConfig.MY_ROLE).child("active").getValue(Boolean::class.java) ?: false
                    val myTs = snapshot.child(AppConfig.MY_ROLE).child("ts").getValue(Long::class.java) ?: 0L
                    val pAct = snapshot.child(AppConfig.PARTNER_ROLE).child("active").getValue(Boolean::class.java) ?: false
                    val pTs = snapshot.child(AppConfig.PARTNER_ROLE).child("ts").getValue(Long::class.java) ?: 0L

                    val myFresh = myAct && (now - myTs < 30_000L)
                    val pFresh = pAct && (now - pTs < 30_000L)

                    when {
                        myFresh && pFresh -> {
                            thumbStatusTxt.setTextColor(Color.parseColor("#F472B6"))
                            thumbStatusTxt.text = "💖 PARMAK ÖPÜCÜĞÜ EŞLEŞTİ! 💖"
                            if (now - lastKissVibrateTs > 1200L) {
                                lastKissVibrateTs = now
                                vibrateShort()
                                animOverlay.trigger("hearts")
                            }
                        }
                        pFresh -> {
                            thumbStatusTxt.setTextColor(Color.parseColor("#4ADE80"))
                            thumbStatusTxt.text = "Şu an basıyor! Hemen basılı tut 👆"
                        }
                        myFresh -> {
                            thumbStatusTxt.setTextColor(Color.parseColor("#FBBF24"))
                            thumbStatusTxt.text = "Haber gitti, dokunması bekleniyor..."
                        }
                        else -> {
                            thumbStatusTxt.setTextColor(Color.parseColor("#94A3B8"))
                            thumbStatusTxt.text = "Basılı tutunca haber gider, o da basınca titrer 💓"
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun feedCapybara() {
        val pin = resolvePin()
        if (pin == null) {
            sharedFeedbackTxt.setTextColor(Color.parseColor("#F87171"))
            sharedFeedbackTxt.text = "Önce Gönder sekmesinde PIN gir."
            return
        }
        val now = System.currentTimeMillis()
        val newCount = currentCapyCount + 1
        val db = FirebaseDatabase.getInstance()
        db.getReference("capybara").setValue(
            mapOf("lastFedAt" to now, "fedCount" to newCount, "lastFedBy" to AppConfig.MY_ROLE, "pin" to pin)
        ).addOnSuccessListener {
            db.getReference(AppConfig.SEND_EVENT_NODE)
                .setValue(mapOf("type" to "fed_capy", "ts" to now, "pin" to pin))
            animOverlay.trigger("capybara")
            sharedFeedbackTxt.setTextColor(Color.parseColor("#4ADE80"))
            sharedFeedbackTxt.text = "🍊 Kapibaramız doydu!"
        }
    }

    private fun listenCapybara() {
        FirebaseDatabase.getInstance().getReference("capybara")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val lastFed = snapshot.child("lastFedAt").getValue(Long::class.java) ?: 0L
                    val count = (snapshot.child("fedCount").getValue(Long::class.java) ?: 0L).toInt()
                    val by = snapshot.child("lastFedBy").getValue(String::class.java) ?: ""
                    currentCapyCount = count
                    WidgetData.saveCapybara(this@MainActivity, lastFed, count, by)
                    StatusWidgetProvider.updateAllWidgets(this@MainActivity)

                    val mood = WidgetData.getCapybaraMood(this@MainActivity).first
                    capyMoodTxt.text = mood
                    val otherName = if (AppConfig.IS_HIM) "Partnerin" else "Bacaksızın"
                    val who = when {
                        by.isBlank() -> ""
                        by == AppConfig.MY_ROLE -> " • Son besleyen: Sen"
                        else -> " • Son besleyen: $otherName"
                    }
                    capyStatsTxt.text = "Toplam $count mandalina yedi$who"
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun triggerRemoteAlarm() {
        val pin = resolvePin()
        if (pin == null) {
            sharedFeedbackTxt.setTextColor(Color.parseColor("#F87171"))
            sharedFeedbackTxt.text = "Önce Gönder sekmesinde PIN gir."
            return
        }
        val msg = alarmMsgInput.text.toString().trim().ifBlank { "Uyanma vakti! 🦫☀️" }
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "alarm", "msg" to msg, "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener {
                sharedFeedbackTxt.setTextColor(Color.parseColor("#FBBF24"))
                sharedFeedbackTxt.text = "⏰ Alarm sinyali gönderildi! Uyandığında bildirim gelecek."
            }
    }

    private fun listenPartnerStatus() {
        FirebaseDatabase.getInstance().getReference(AppConfig.PARTNER_STATUS_NODE)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val st = snapshot.child("status").getValue(String::class.java) ?: ""
                    val bat = (snapshot.child("battery").getValue(Long::class.java) ?: -1L).toInt()
                    val chg = snapshot.child("charging").getValue(Boolean::class.java) ?: false
                    WidgetData.savePartnerStatus(this@MainActivity, st, bat, chg)
                    StatusWidgetProvider.updateAllWidgets(this@MainActivity)

                    val batStr = if (bat < 0) "Bilinmiyor" else if (chg) "⚡ %$bat (Şarjda)" else if (bat <= 15) "🪫 %$bat (Düşük!)" else "🔋 %$bat"
                    partnerLiveBox.text = "Durum: ${st.ifBlank { "Belirtilmedi" }}\nPil: $batStr"
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun resolvePin(): String? {
        val fromInput = pinInput.text.toString().trim()
        val pin = if (fromInput.isNotBlank()) fromInput else AppConfig.getSavedPin(this)
        if (pin.isBlank()) return null
        AppConfig.savePin(this, pin)
        return pin
    }

    private fun sendViewedEvent() {
        val now = System.currentTimeMillis()
        if (now - lastViewedSentTs < 10_000L) return
        val pin = AppConfig.getSavedPin(this)
        if (pin.isBlank()) return
        lastViewedSentTs = now
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "viewed", "ts" to now, "pin" to pin))
    }

    private fun sendHeartbeat() {
        val pin = resolvePin()
        if (pin == null) {
            noteStatusText.setTextColor(Color.parseColor("#F87171"))
            noteStatusText.text = "Önce PIN gir."
            return
        }
        FirebaseDatabase.getInstance().getReference(AppConfig.SEND_EVENT_NODE)
            .setValue(mapOf("type" to "heartbeat", "ts" to System.currentTimeMillis(), "pin" to pin))
            .addOnSuccessListener {
                noteStatusText.setTextColor(Color.parseColor("#F472B6"))
                noteStatusText.text = "💓 ÖZLEDİİİMM gönderildi!"
            }
    }

    private fun pushQuickStatus(statusStr: String) {
        val pin = resolvePin()
        if (pin == null) {
            durumStatusText.setTextColor(Color.parseColor("#F87171"))
            durumStatusText.text = "Önce yukarıdan PIN gir."
            return
        }
        FirebaseDatabase.getInstance().getReference(AppConfig.MY_STATUS_NODE)
            .updateChildren(mapOf("status" to statusStr, "pin" to pin, "updatedAt" to System.currentTimeMillis()))
            .addOnSuccessListener {
                durumStatusText.setTextColor(Color.parseColor("#4ADE80"))
                durumStatusText.text = if (statusStr.isEmpty()) "✅ 1x2 Durum temizlendi." else "✅ Güncellendi: $statusStr"
            }
            .addOnFailureListener { err ->
                durumStatusText.setTextColor(Color.parseColor("#F87171"))
                durumStatusText.text = "Hata: ${err.message}"
            }
    }

    private fun openMeetupPicker() {
        val pin = resolvePin()
        if (pin == null) {
            noteStatusText.setTextColor(Color.parseColor("#F87171"))
            noteStatusText.text = "Önce PIN gir."
            return
        }
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            val millis = Calendar.getInstance().apply { set(year, month, day, 12, 0, 0) }.timeInMillis
            FirebaseDatabase.getInstance().getReference("meetup")
                .setValue(mapOf("dateMillis" to millis, "pin" to pin))
                .addOnSuccessListener {
                    WidgetData.saveMeetupDate(this, millis)
                    CapibaraWidgetProvider.updateAllWidgets(this)
                    updatePreviewStyle()
                    noteStatusText.setTextColor(Color.parseColor("#4ADE80"))
                    noteStatusText.text = "📅 Buluşma tarihi ayarlandı!"
                }
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun listenMeetup() {
        FirebaseDatabase.getInstance().getReference("meetup")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val millis = snapshot.child("dateMillis").getValue(Long::class.java) ?: 0L
                    WidgetData.saveMeetupDate(this@MainActivity, millis)
                    CapibaraWidgetProvider.updateAllWidgets(this@MainActivity)
                    updatePreviewStyle()
                    applyInboxData(WidgetData.load(this@MainActivity), autoPlay = false)
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun listenMemories() {
        FirebaseDatabase.getInstance().getReference("memories")
            .limitToLast(20)
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    memoriesContainer.removeAllViews()
                    val items = snapshot.children.reversed().toList()
                    if (items.isEmpty()) {
                        memoriesContainer.addView(TextView(this@MainActivity).apply {
                            text = "Henüz birikmiş anı yok 🦫"
                            setTextColor(Color.parseColor("#94A3B8"))
                            gravity = Gravity.CENTER
                            setPadding(0, 80, 0, 0)
                        })
                        return
                    }
                    val fmt = SimpleDateFormat("dd MMM HH:mm", Locale("tr"))
                    for (child in items) {
                        val sender = child.child("sender").getValue(String::class.java) ?: ""
                        val title = child.child("title").getValue(String::class.java) ?: ""
                        val msg = child.child("message").getValue(String::class.java) ?: ""
                        val imgB64 = child.child("imageBase64").getValue(String::class.java) ?: ""
                        val bgHex = child.child("bgColor").getValue(String::class.java) ?: "#1e222d"
                        val fgHex = child.child("fgColor").getValue(String::class.java) ?: "#ffffff"
                        val fontKey = child.child("font").getValue(String::class.java) ?: "default"
                        val ts = child.child("ts").getValue(Long::class.java) ?: 0L

                        val bgInt = try { Color.parseColor(bgHex) } catch (_: Exception) { Color.parseColor("#1e222d") }
                        val fgInt = try { Color.parseColor(fgHex) } catch (_: Exception) { Color.WHITE }

                        val card = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(36, 32, 36, 32)
                            background = GradientDrawable().apply { setColor(bgInt); cornerRadius = 40f }
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = 22 }
                        }

                        val otherName = if (AppConfig.IS_HIM) "Partnerin" else "Bacaksızın"
                        val senderLabel = if (sender == AppConfig.MY_ROLE) "Sen" else otherName
                        card.addView(TextView(this@MainActivity).apply {
                            text = "$senderLabel • ${if (ts > 0) fmt.format(Date(ts)) else ""}"
                            textSize = 11f; setTextColor(fgInt); alpha = 0.75f; setTypeface(null, Typeface.BOLD)
                        })

                        if (title.isNotBlank()) {
                            card.addView(TextView(this@MainActivity).apply {
                                text = title; textSize = 12f; setTextColor(fgInt)
                                setTypeface(null, Typeface.BOLD); isAllCaps = true; setPadding(0, 8, 0, 4)
                            })
                        }

                        val bmp = WidgetData.decodeBitmap(imgB64)
                        if (bmp != null) {
                            card.addView(ImageView(this@MainActivity).apply {
                                setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { topMargin = 14; bottomMargin = 12 }
                            })
                        }

                        if (msg.isNotBlank()) {
                            card.addView(TextView(this@MainActivity).apply {
                                text = msg; textSize = 17f; setTextColor(fgInt)
                                typeface = WidgetData.getTypeface(fontKey); setPadding(0, 8, 0, 0)
                            })
                        }
                        memoriesContainer.addView(card)
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun applyInboxData(data: WidgetData, autoPlay: Boolean) {
        val bgInt = try { Color.parseColor(data.bgColor) } catch (_: Exception) { Color.parseColor("#1e222d") }
        val fgInt = try { Color.parseColor(data.fgColor) } catch (_: Exception) { Color.WHITE }

        inboxCard.background = GradientDrawable().apply { setColor(bgInt); cornerRadius = 52f }
        inboxTitle.setTextColor(fgInt)
        inboxMsg.setTextColor(fgInt)
        inboxCountdown.setTextColor(fgInt)
        inboxTitle.typeface = WidgetData.getTypeface(data.font)
        inboxMsg.typeface = WidgetData.getTypeface(data.font)
        inboxTitle.text = data.title
        inboxMsg.text = data.message

        currentInboxVoiceB64 = data.voiceBase64
        if (data.voiceBase64.isNotBlank()) {
            inboxVoiceBadge.text = if (data.voiceSec > 0) "🔊 ${data.voiceSec}s" else "🔊 Ses"
            inboxVoiceBadge.visibility = View.VISIBLE
            playVoiceBtn.text = if (data.voiceSec > 0) "🔊 Sesli Notu Dinle (${data.voiceSec} sn)" else "🔊 Sesli Notu Dinle"
            playVoiceBtn.visibility = View.VISIBLE
        } else {
            inboxVoiceBadge.visibility = View.GONE
            playVoiceBtn.visibility = View.GONE
        }

        inboxBadge.visibility = if (data.animation != "none" && data.animation.isNotBlank()) View.VISIBLE else View.GONE

        val cd = WidgetData.getCountdownText(this)
        if (cd.isNotBlank()) {
            inboxCountdown.text = cd; inboxCountdown.visibility = View.VISIBLE
        } else {
            inboxCountdown.visibility = View.GONE
        }

        val bmp = WidgetData.decodeBitmap(data.photoBase64)
        if (bmp != null) {
            inboxPhotoImg.setImageBitmap(bmp)
            inboxPhotoCard.visibility = View.VISIBLE
        } else {
            inboxPhotoCard.visibility = View.GONE
        }

        currentInboxAnim = data.animation
        if (autoPlay && data.animation != "none" && data.updatedAt != lastPlayedTimestamp) {
            lastPlayedTimestamp = data.updatedAt
            animOverlay.post { animOverlay.trigger(data.animation) }
        }
    }

    private fun listenLiveInbox() {
        FirebaseDatabase.getInstance().getReference(AppConfig.RECV_WIDGET_NODE)
            .addValueEventListener(object : ValueEventListener {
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
                    WidgetData.save(this@MainActivity, data)
                    WidgetData.updateAllAppWidgets(this@MainActivity)
                    applyInboxData(data, autoPlay = (inboxContainer.visibility == View.VISIBLE))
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

    private fun refreshStatusChips(activeIndex: Int) {
        statusChipViews.forEachIndexed { i, chip ->
            chip.background = GradientDrawable().apply {
                cornerRadius = 24f
                if (i == activeIndex) {
                    setColor(Color.parseColor("#252A36")); setStroke(4, Color.parseColor("#F59E0B"))
                } else {
                    setColor(Color.parseColor("#101318")); setStroke(2, Color.parseColor("#2A2F3D"))
                }
            }
        }
    }

    private fun refreshFontSelection(activeIndex: Int) {
        fontButtons.forEachIndexed { i, btn ->
            btn.background = GradientDrawable().apply {
                cornerRadius = 22f
                if (i == activeIndex) {
                    setColor(Color.parseColor("#252A36")); setStroke(4, Color.parseColor("#F59E0B"))
                } else {
                    setColor(Color.parseColor("#101318")); setStroke(2, Color.parseColor("#2A2F3D"))
                }
            }
        }
    }

    private fun refreshThemeSelection(activeIndex: Int) {
        themeButtons.forEachIndexed { i, btn ->
            btn.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(themes[i].first))
                setStroke(if (i == activeIndex) 6 else 3, Color.parseColor(if (i == activeIndex) "#F59E0B" else "#44FFFFFF"))
            }
        }
    }

    private fun updatePreviewStyle() {
        val bgInt = Color.parseColor(selectedBg)
        val fgInt = Color.parseColor(selectedFg)
        previewCard.background = GradientDrawable().apply { setColor(bgInt); cornerRadius = 48f }
        previewTitle.setTextColor(fgInt)
        previewMsg.setTextColor(fgInt)
        previewCountdown.setTextColor(fgInt)
        previewTitle.typeface = WidgetData.getTypeface(selectedFont)
        previewMsg.typeface = WidgetData.getTypeface(selectedFont)

        previewVoiceBadge.visibility = if (recordedVoiceBase64.isNotBlank()) View.VISIBLE else View.GONE
        if (recordedVoiceSec > 0) previewVoiceBadge.text = "🔊 ${recordedVoiceSec}s"

        val cd = WidgetData.getCountdownText(this)
        if (cd.isNotBlank()) {
            previewCountdown.text = cd; previewCountdown.visibility = View.VISIBLE
        } else {
            previewCountdown.visibility = View.GONE
        }

        val len = msgInput.text.toString().trim().length
        val sizeSp = when {
            len <= 20 -> 24f
            len <= 55 -> 19f
            else -> 16f
        }
        previewMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    }

    private fun launchCamera() {
        try {
            cacheDir.listFiles { f -> f.name.startsWith("cam_") && f.name.endsWith(".jpg") }
                ?.forEach { it.delete() }
            val photoFile = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            photoStatusText.setTextColor(Color.parseColor("#F87171"))
            photoStatusText.text = "Kamera açılamadı: ${e.message}"
        }
    }

    private fun processSelectedImage(uri: Uri) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width; val h = info.size.height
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
                    } else raw
                }
            }
            if (bitmap != null) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 75, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                compressedBase64 = "data:image/jpeg;base64,$b64"
                val rounded = WidgetData.makeRoundedSquareBitmap(bitmap, sizePx = 420, cornerPx = 54f)
                photoPreviewImg.setImageBitmap(rounded)
                photoPreviewImg.visibility = View.VISIBLE
                photoPreviewPlaceholder.visibility = View.GONE
                photoStatusText.setTextColor(Color.parseColor("#94A3B8"))
                photoStatusText.text = "Hazır! Göndermek için 'Fotoğrafı Güncelle'ye bas."
            }
        } catch (e: Exception) {
            photoStatusText.setTextColor(Color.parseColor("#F87171"))
            photoStatusText.text = "Fotoğraf işlenemedi: ${e.message}"
        }
    }

    // Sadece Ana Not Widget'ini gunceller (2x2 fotografa dokunmaz)
    private fun sendNoteToFirebase() {
        val pin = resolvePin()
        if (pin == null) {
            noteStatusText.setTextColor(Color.parseColor("#F87171"))
            noteStatusText.text = "Önce yukarıdan PIN gir."
            return
        }
        if (isRecording) stopVoiceRecording()

        noteStatusText.setTextColor(Color.parseColor("#FBBF24"))
        noteStatusText.text = "Not gönderiliyor..."

        val now = System.currentTimeMillis()
        val titleVal = titleInput.text.toString().trim()
        val msgVal = msgInput.text.toString().trim()

        val payload = mapOf(
            "pin" to pin,
            "title" to titleVal,
            "message" to msgVal,
            "voiceBase64" to recordedVoiceBase64,
            "voiceSec" to recordedVoiceSec,
            "animation" to selectedAnim,
            "bgColor" to selectedBg,
            "fgColor" to selectedFg,
            "font" to selectedFont,
            "updatedAt" to now
        )

        val db = FirebaseDatabase.getInstance()
        db.getReference(AppConfig.SEND_WIDGET_NODE)
            .updateChildren(payload)
            .addOnSuccessListener {
                val memPayload = mapOf(
                    "pin" to pin,
                    "sender" to AppConfig.MY_ROLE,
                    "title" to titleVal,
                    "message" to msgVal,
                    "imageBase64" to "",
                    "bgColor" to selectedBg,
                    "fgColor" to selectedFg,
                    "font" to selectedFont,
                    "ts" to now
                )
                db.getReference("memories").push().setValue(memPayload)
                recordedVoiceBase64 = ""
                recordedVoiceSec = 0
                recordVoiceBtn.text = "🎙️ Ses Kaydet"
                updatePreviewStyle()
                noteStatusText.setTextColor(Color.parseColor("#4ADE80"))
                noteStatusText.text = "✅ Ana not güncellendi!"
            }
            .addOnFailureListener { err ->
                noteStatusText.setTextColor(Color.parseColor("#F87171"))
                noteStatusText.text = "Hata: ${err.message}"
            }
    }

    // Sadece 2x2 Fotograf Widget'ini gunceller (Ana nota dokunmaz)
    private fun sendPhotoToFirebase() {
        val pin = resolvePin()
        if (pin == null) {
            photoStatusText.setTextColor(Color.parseColor("#F87171"))
            photoStatusText.text = "Önce yukarıdan PIN gir."
            return
        }

        photoStatusText.setTextColor(Color.parseColor("#FBBF24"))
        photoStatusText.text = "Fotoğraf güncelleniyor..."

        val now = System.currentTimeMillis()
        val payload = mapOf(
            "pin" to pin,
            "photoBase64" to compressedBase64,
            "imageBase64" to "",
            "photoUpdatedAt" to now
        )

        val db = FirebaseDatabase.getInstance()
        db.getReference(AppConfig.SEND_WIDGET_NODE)
            .updateChildren(payload)
            .addOnSuccessListener {
                if (compressedBase64.isNotBlank()) {
                    val memPayload = mapOf(
                        "pin" to pin,
                        "sender" to AppConfig.MY_ROLE,
                        "title" to "FOTOĞRAF",
                        "message" to "",
                        "imageBase64" to compressedBase64,
                        "bgColor" to "#181B22",
                        "fgColor" to "#ffffff",
                        "font" to "default",
                        "ts" to now
                    )
                    db.getReference("memories").push().setValue(memPayload)
                    photoStatusText.setTextColor(Color.parseColor("#4ADE80"))
                    photoStatusText.text = "✅ 2x2 Fotoğraf widget'ı güncellendi!"
                } else {
                    photoStatusText.setTextColor(Color.parseColor("#4ADE80"))
                    photoStatusText.text = "✅ 2x2 Fotoğraf widget'ı temizlendi!"
                }
            }
            .addOnFailureListener { err ->
                photoStatusText.setTextColor(Color.parseColor("#F87171"))
                photoStatusText.text = "Hata: ${err.message}"
            }
    }

    private fun vibrateShort() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(180)
                }
            }
        } catch (_: Exception) {}
    }

    private fun requestPinWidget(providerClass: Class<*>, widgetLabel: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(this, providerClass)
            if (manager.isRequestPinAppWidgetSupported) {
                val callback = PendingIntent.getBroadcast(
                    this, widgetLabel.hashCode(), Intent(this, providerClass),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                manager.requestPinAppWidget(provider, null, callback)
                return
            }
        }
        Toast.makeText(this, "Ana ekrana basılı tutup Widget'lar menüsünden '$widgetLabel' seç", Toast.LENGTH_LONG).show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
            }
        }
    }

    private fun startSyncServiceSafely() {
        try {
            val serviceIntent = Intent(this, SyncService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
            else startService(serviceIntent)
        } catch (_: Exception) {}
    }

    private fun makeTabButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label; textSize = 12f; setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, 20, 0, 20)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun makeSectionHeader(textStr: String): TextView {
        return TextView(this).apply {
            text = textStr
            textSize = 15f
            setTextColor(Color.parseColor("#F59E0B"))
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 20)
        }
    }

    private fun makeCardBox(bottomMargin: Int = 0): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181B22"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 38f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { this.bottomMargin = bottomMargin }
        }
    }

    private fun makeFullBtn(label: String, bgHex: String, fgHex: String, topMargin: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label; setTextColor(Color.parseColor(fgHex)); textSize = 15f
            setTypeface(null, Typeface.BOLD); isAllCaps = false
            background = GradientDrawable().apply { setColor(Color.parseColor(bgHex)); cornerRadius = 28f }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { this.topMargin = topMargin }
            setOnClickListener { onClick() }
        }
    }

    private fun makeSmallBtn(label: String, bgHex: String, fgHex: String, weight: Float, rightMargin: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label; setTextColor(Color.parseColor(fgHex)); textSize = 13f
            setTypeface(null, Typeface.BOLD); isAllCaps = false
            background = GradientDrawable().apply { setColor(Color.parseColor(bgHex)); cornerRadius = 24f }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
                this.rightMargin = rightMargin
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeLabel(textStr: String, topMargin: Int = 0): TextView {
        return TextView(this).apply {
            text = textStr; textSize = 12f; setTextColor(Color.parseColor("#94A3B8")); setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { this.topMargin = topMargin; bottomMargin = 10 }
        }
    }

    private fun makeInput(hintStr: String): EditText {
        return EditText(this).apply {
            hint = hintStr; setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE); textSize = 15f; setPadding(26, 22, 26, 22)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101318"))
                setStroke(2, Color.parseColor("#2A2F3D"))
                cornerRadius = 24f
            }
        }
    }
}
package com.darkeio.studypulse

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var weatherManager: WeatherManager
    private val mainHandler = Handler(Looper.getMainLooper())

    // Top bar & 5 Tabs
    private lateinit var tvTopTitle: TextView
    private lateinit var tvTopModeBadge: TextView
    private lateinit var tvTopStatusBadge: TextView
    private lateinit var tabHome: View
    private lateinit var tabWidgets: View
    private lateinit var tabStudy: View
    private lateinit var tabMusic: View
    private lateinit var tabSettings: View

    private lateinit var ivNavHome: ImageView
    private lateinit var ivNavWidgets: ImageView
    private lateinit var ivNavStudy: ImageView
    private lateinit var ivNavMusic: ImageView
    private lateinit var ivNavSettings: ImageView
    private lateinit var tvNavHome: TextView
    private lateinit var tvNavWidgets: TextView
    private lateinit var tvNavStudy: TextView
    private lateinit var tvNavMusic: TextView
    private lateinit var tvNavSettings: TextView

    // Sidebar
    private lateinit var sidebarBackdrop: FrameLayout
    private lateinit var sidebarPanel: LinearLayout
    private lateinit var ivSideDevPhoto: ImageView
    private lateinit var tvSideDevName: TextView
    private lateinit var tvSideDevHandle: TextView
    private lateinit var tvSideDevBio: TextView
    private lateinit var tvSideModeBadge: TextView
    private lateinit var btnSideSwitchMode: TextView

    // Home Tab
    private lateinit var btnStartStop: Button
    private lateinit var tvHomeStatus: TextView
    private lateinit var tvHomeLastPdf: TextView
    private lateinit var tvHomeStudyTime: TextView
    private lateinit var tvHomeStudyBreakdown: TextView
    private lateinit var pbHomeStudy: ProgressBar
    private lateinit var homeWeatherIcon: WeatherIconView
    private lateinit var tvHomeTemp: TextView
    private lateinit var tvHomeCity: TextView
    private lateinit var tvHomeWeatherSub: TextView
    private lateinit var tvHomeExamTitle: TextView
    private lateinit var tvHomeDaysLeft: TextView
    private lateinit var tvHomeExamDate: TextView
    private lateinit var pbHomeCountdown: ProgressBar

    // Widgets & Style Tab
    private lateinit var btnThemeBlueGold: TextView
    private lateinit var btnThemeEmerald: TextView
    private lateinit var btnThemeRose: TextView
    private lateinit var widgetGalleryContainer: LinearLayout
    private lateinit var etSigName: EditText
    private lateinit var etSigTagline: EditText
    private lateinit var etQuickNote: EditText
    private lateinit var etSocialChatLabel: EditText
    private lateinit var etSocialReelsLabel: EditText
    private lateinit var switchSmartGlow: SwitchCompat
    private lateinit var switchAutoShrink: SwitchCompat
    private lateinit var btnShrink5: TextView
    private lateinit var btnShrink10: TextView
    private lateinit var btnShrink20: TextView
    private lateinit var switchGhostMode: SwitchCompat
    private lateinit var switchNightShield: SwitchCompat
    private lateinit var switchShowAnime: SwitchCompat
    private lateinit var switchShowTime: SwitchCompat
    private lateinit var switchKeepAwake: SwitchCompat

    // Study Tab
    private lateinit var btnModeBoard: TextView
    private lateinit var btnModeMedical: TextView
    private lateinit var tvTrackedAppsSummary: TextView
    private lateinit var etExamTitle: EditText
    private lateinit var btnPickExamDate: Button
    private lateinit var btnGoal2h: TextView
    private lateinit var btnGoal4h: TextView
    private lateinit var btnGoal6h: TextView
    private lateinit var examSheetContainer: LinearLayout
    private lateinit var tvRefBankTitle: TextView
    private lateinit var btnMedicalCalc: Button
    private lateinit var btnSubAll: TextView
    private lateinit var btnSub1: TextView
    private lateinit var btnSub2: TextView
    private lateinit var btnSub3: TextView
    private lateinit var etHubFormulaSearch: EditText
    private lateinit var tvHubFormulaResult: TextView
    private lateinit var etHubScratchpad: EditText

    // Music Tab
    private lateinit var ivPlayerArt: ImageView
    private lateinit var tvPlayerTitle: TextView
    private lateinit var tvPlayerArtist: TextView
    private lateinit var seekMusic: SeekBar
    private lateinit var tvMusicElapsed: TextView
    private lateinit var tvMusicTotal: TextView
    private lateinit var btnPlayerPlayPause: ImageView
    private lateinit var btnMusicTabOnline: TextView
    private lateinit var btnMusicTabLocal: TextView
    private lateinit var etMusicSearch: EditText
    private lateinit var tvMusicStatus: TextView
    private lateinit var musicListContainer: LinearLayout

    // Settings Tab
    private lateinit var tvPermStatus: TextView
    private lateinit var btnOverlayPerm: Button
    private lateinit var btnAccessibilityPerm: Button
    private lateinit var btnUsagePerm: Button
    private lateinit var btnLocationPerm: Button
    private lateinit var btnMusicPerm: Button
    private lateinit var btnAudioStoragePerm: Button
    private lateinit var btnBatteryPerm: Button
    private lateinit var switchAutoBoot: SwitchCompat
    private lateinit var etManualCity: EditText
    private lateinit var ivSettingsDevPhoto: ImageView
    private lateinit var etDevName: EditText
    private lateinit var etDevHandle: EditText
    private lateinit var etDevBio: EditText
    private lateinit var tvFooterWatermark: TextView

    private var currentTab = 0
    private var selectedSubject = "ALL"
    private var pickingMode = "study_gif"
    private var pendingExamMillis: Long = 0L
    private var musicOnlineMode = true
    private var currentTrackList: List<NovaTrack> = emptyList()
    private var localSongsCache: List<NovaTrack> = emptyList()
    private var userSeekingMusic = false

    private val musicSeekTicker = object : Runnable {
        override fun run() {
            if (currentTab == 3 && NovaMusicEngine.isPlaying && !userSeekingMusic) {
                val pos = NovaMusicEngine.getCurrentPositionMs()
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                seekMusic.max = dur
                seekMusic.progress = pos.coerceIn(0, dur)
                tvMusicElapsed.text = formatMs(pos)
                tvMusicTotal.text = formatMs(dur)
            }
            if (currentTab == 3) {
                mainHandler.postDelayed(this, 800L)
            }
        }
    }

    private val novaMusicListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        runOnUiThread {
            updatePlayerCardUi(track, playing)
        }
    }

    private val mediaPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            when (pickingMode) {
                "study_gif" -> {
                    prefs.studyGifUri = uri.toString()
                    Toast.makeText(this, "Study Anime GIF updated", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "music_gif" -> {
                    prefs.musicGifUri = uri.toString()
                    Toast.makeText(this, "Music Anime GIF updated", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "dev_photo" -> {
                    prefs.devPhotoUri = uri.toString()
                    renderDeveloperProfile()
                    Toast.makeText(this, "Profile photo updated", Toast.LENGTH_SHORT).show()
                }
                "widget_photo" -> {
                    prefs.photoWidgetUri = uri.toString()
                    WidgetRefreshHelper.refreshAllWidgets(this)
                    Toast.makeText(this, "Photo Frame widget updated", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val locationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            Toast.makeText(this, "GPS Weather enabled", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
        } else {
            Toast.makeText(this, "Auto-IP weather layer remains active", Toast.LENGTH_SHORT).show()
        }
        syncUiState()
    }

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(this, "Phone Music access granted", Toast.LENGTH_SHORT).show()
            if (!musicOnlineMode) loadPhoneMusicList()
        } else {
            Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show()
        }
        syncUiState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)
        weatherManager = WeatherManager(this)
        pendingExamMillis = prefs.boardExamDateMillis

        bindViews()
        buildWidgetGallery()
        setupNavigationAndSidebar()
        setupHomeAndWidgetsListeners()
        setupStudyAndMusicListeners()
        setupSettingsListeners()
        setupBackNavigation()
        switchTab(0)

        requestNotificationPermissionIfNeeded()
        schedulePeriodicWidgetRefresh()
        ExamReminderManager.rescheduleAll(this)
        NovaMusicEngine.addListener(novaMusicListener)

        if (!prefs.termsAccepted) {
            showTermsDialog(mandatory = true)
        }

        handleWidgetLaunchIntent(intent)
        fetchAndDisplayWeather()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        syncUiState()
        WidgetRefreshHelper.refreshAllWidgets(this)
        if (currentTab == 3) {
            mainHandler.removeCallbacks(musicSeekTicker)
            mainHandler.post(musicSeekTicker)
        }
    }

    override fun onPause() {
        mainHandler.removeCallbacks(musicSeekTicker)
        super.onPause()
    }

    override fun onDestroy() {
        NovaMusicEngine.removeListener(novaMusicListener)
        mainHandler.removeCallbacksAndMessages(null)
        weatherManager.shutdown()
        super.onDestroy()
    }

    private fun bindViews() {
        tvTopTitle = findViewById(R.id.tvTopTitle)
        tvTopModeBadge = findViewById(R.id.tvTopModeBadge)
        tvTopStatusBadge = findViewById(R.id.tvTopStatusBadge)
        tabHome = findViewById(R.id.tabHome)
        tabWidgets = findViewById(R.id.tabWidgets)
        tabStudy = findViewById(R.id.tabStudy)
        tabMusic = findViewById(R.id.tabMusic)
        tabSettings = findViewById(R.id.tabSettings)

        ivNavHome = findViewById(R.id.ivNavHome)
        ivNavWidgets = findViewById(R.id.ivNavWidgets)
        ivNavStudy = findViewById(R.id.ivNavStudy)
        ivNavMusic = findViewById(R.id.ivNavMusic)
        ivNavSettings = findViewById(R.id.ivNavSettings)
        tvNavHome = findViewById(R.id.tvNavHome)
        tvNavWidgets = findViewById(R.id.tvNavWidgets)
        tvNavStudy = findViewById(R.id.tvNavStudy)
        tvNavMusic = findViewById(R.id.tvNavMusic)
        tvNavSettings = findViewById(R.id.tvNavSettings)

        sidebarBackdrop = findViewById(R.id.sidebarBackdrop)
        sidebarPanel = findViewById(R.id.sidebarPanel)
        ivSideDevPhoto = findViewById(R.id.ivSideDevPhoto)
        tvSideDevName = findViewById(R.id.tvSideDevName)
        tvSideDevHandle = findViewById(R.id.tvSideDevHandle)
        tvSideDevBio = findViewById(R.id.tvSideDevBio)
        tvSideModeBadge = findViewById(R.id.tvSideModeBadge)
        btnSideSwitchMode = findViewById(R.id.btnSideSwitchMode)

        btnStartStop = findViewById(R.id.btnStartStop)
        tvHomeStatus = findViewById(R.id.tvHomeStatus)
        tvHomeLastPdf = findViewById(R.id.tvHomeLastPdf)
        tvHomeStudyTime = findViewById(R.id.tvHomeStudyTime)
        tvHomeStudyBreakdown = findViewById(R.id.tvHomeStudyBreakdown)
        pbHomeStudy = findViewById(R.id.pbHomeStudy)
        homeWeatherIcon = findViewById(R.id.homeWeatherIcon)
        tvHomeTemp = findViewById(R.id.tvHomeTemp)
        tvHomeCity = findViewById(R.id.tvHomeCity)
        tvHomeWeatherSub = findViewById(R.id.tvHomeWeatherSub)
        tvHomeExamTitle = findViewById(R.id.tvHomeExamTitle)
        tvHomeDaysLeft = findViewById(R.id.tvHomeDaysLeft)
        tvHomeExamDate = findViewById(R.id.tvHomeExamDate)
        pbHomeCountdown = findViewById(R.id.pbHomeCountdown)

        btnThemeBlueGold = findViewById(R.id.btnThemeBlueGold)
        btnThemeEmerald = findViewById(R.id.btnThemeEmerald)
        btnThemeRose = findViewById(R.id.btnThemeRose)
        widgetGalleryContainer = findViewById(R.id.widgetGalleryContainer)
        etSigName = findViewById(R.id.etSigName)
        etSigTagline = findViewById(R.id.etSigTagline)
        etQuickNote = findViewById(R.id.etQuickNote)
        etSocialChatLabel = findViewById(R.id.etSocialChatLabel)
        etSocialReelsLabel = findViewById(R.id.etSocialReelsLabel)
        switchSmartGlow = findViewById(R.id.switchSmartGlow)
        switchAutoShrink = findViewById(R.id.switchAutoShrink)
        btnShrink5 = findViewById(R.id.btnShrink5)
        btnShrink10 = findViewById(R.id.btnShrink10)
        btnShrink20 = findViewById(R.id.btnShrink20)
        switchGhostMode = findViewById(R.id.switchGhostMode)
        switchNightShield = findViewById(R.id.switchNightShield)
        switchShowAnime = findViewById(R.id.switchShowAnime)
        switchShowTime = findViewById(R.id.switchShowTime)
        switchKeepAwake = findViewById(R.id.switchKeepAwake)

        btnModeBoard = findViewById(R.id.btnModeBoard)
        btnModeMedical = findViewById(R.id.btnModeMedical)
        tvTrackedAppsSummary = findViewById(R.id.tvTrackedAppsSummary)
        etExamTitle = findViewById(R.id.etExamTitle)
        btnPickExamDate = findViewById(R.id.btnPickExamDate)
        btnGoal2h = findViewById(R.id.btnGoal2h)
        btnGoal4h = findViewById(R.id.btnGoal4h)
        btnGoal6h = findViewById(R.id.btnGoal6h)
        examSheetContainer = findViewById(R.id.examSheetContainer)
        tvRefBankTitle = findViewById(R.id.tvRefBankTitle)
        btnMedicalCalc = findViewById(R.id.btnMedicalCalc)
        btnSubAll = findViewById(R.id.btnSubAll)
        btnSub1 = findViewById(R.id.btnSub1)
        btnSub2 = findViewById(R.id.btnSub2)
        btnSub3 = findViewById(R.id.btnSub3)
        etHubFormulaSearch = findViewById(R.id.etHubFormulaSearch)
        tvHubFormulaResult = findViewById(R.id.tvHubFormulaResult)
        etHubScratchpad = findViewById(R.id.etHubScratchpad)

        ivPlayerArt = findViewById(R.id.ivPlayerArt)
        tvPlayerTitle = findViewById(R.id.tvPlayerTitle)
        tvPlayerArtist = findViewById(R.id.tvPlayerArtist)
        seekMusic = findViewById(R.id.seekMusic)
        tvMusicElapsed = findViewById(R.id.tvMusicElapsed)
        tvMusicTotal = findViewById(R.id.tvMusicTotal)
        btnPlayerPlayPause = findViewById(R.id.btnPlayerPlayPause)
        btnMusicTabOnline = findViewById(R.id.btnMusicTabOnline)
        btnMusicTabLocal = findViewById(R.id.btnMusicTabLocal)
        etMusicSearch = findViewById(R.id.etMusicSearch)
        tvMusicStatus = findViewById(R.id.tvMusicStatus)
        musicListContainer = findViewById(R.id.musicListContainer)

        tvPermStatus = findViewById(R.id.tvPermStatus)
        btnOverlayPerm = findViewById(R.id.btnOverlayPerm)
        btnAccessibilityPerm = findViewById(R.id.btnAccessibilityPerm)
        btnUsagePerm = findViewById(R.id.btnUsagePerm)
        btnLocationPerm = findViewById(R.id.btnLocationPerm)
        btnMusicPerm = findViewById(R.id.btnMusicPerm)
        btnAudioStoragePerm = findViewById(R.id.btnAudioStoragePerm)
        btnBatteryPerm = findViewById(R.id.btnBatteryPerm)
        switchAutoBoot = findViewById(R.id.switchAutoBoot)
        etManualCity = findViewById(R.id.etManualCity)
        ivSettingsDevPhoto = findViewById(R.id.ivSettingsDevPhoto)
        etDevName = findViewById(R.id.etDevName)
        etDevHandle = findViewById(R.id.etDevHandle)
        etDevBio = findViewById(R.id.etDevBio)
        tvFooterWatermark = findViewById(R.id.tvFooterWatermark)
    }

    // ================= 1-TAP IN-APP WIDGET GALLERY =================

    private data class WidgetEntry(
        val title: String,
        val sizeTag: String,
        val desc: String,
        val providerClass: Class<*>
    )

    private fun buildWidgetGallery() {
        widgetGalleryContainer.removeAllViews()
        val entries = listOf(
            WidgetEntry("Cyber Ring Clock & Weather", "4×2", "Glowing dual-ring clock, chamfered weather & star pill", ClockWeatherWidgetProvider::class.java),
            WidgetEntry("Royal Signature Name Banner", "4×1", "Crown banner with custom name & tagline", SignatureNameWidgetProvider::class.java),
            WidgetEntry("Neon Analog Watch", "2×2", "Zero-lag live analog dial with glowing hands", AnalogWatchWidgetProvider::class.java),
            WidgetEntry("Cyber Music Bar", "4×2", "Playback controls + neon waveform design", MusicBarWidgetProvider::class.java),
            WidgetEntry("Exam Countdown Card", "4×1", "Board or Medical exam countdown + progress", BoardCountdownWidgetProvider::class.java),
            WidgetEntry("Study Focus Tracker", "4×1", "Tracked study apps + PDF time + Pill toggle", StudyFocusWidgetProvider::class.java),
            WidgetEntry("Our Vibes Social Card", "2×2", "Cute editable chat & reels tracker", SocialVibesWidgetProvider::class.java),
            WidgetEntry("My Quick Notes", "2×2", "Sticky neon glass note card", QuickNotesWidgetProvider::class.java),
            WidgetEntry("Neon Photo Frame", "2×2", "Sharp-cut chamfered personal photo widget", PhotoFrameWidgetProvider::class.java),
            WidgetEntry("Google Glass Search Bar", "4×1", "Direct Search, Voice & Google Lens bar", GoogleSearchWidgetProvider::class.java)
        )

        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#0B1628"))
                setPadding(dp(12), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(7) }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val titleTv = TextView(this).apply {
                text = "${entry.title}  [${entry.sizeTag}]"
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
            }
            val descTv = TextView(this).apply {
                text = entry.desc
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10.5f
                setPadding(0, dp(2), 0, 0)
            }
            textCol.addView(titleTv)
            textCol.addView(descTv)

            val btnAdd = TextView(this).apply {
                text = "Add"
                setTextColor(Color.parseColor("#FDE047"))
                setBackgroundColor(Color.parseColor("#1E3A5F"))
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { pinWidgetToHomeScreen(entry.providerClass, entry.title) }
            }

            row.addView(textCol)
            row.addView(btnAdd)
            widgetGalleryContainer.addView(row)
        }
    }

    private fun pinWidgetToHomeScreen(providerClass: Class<*>, widgetName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = AppWidgetManager.getInstance(this)
            if (mgr.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(this, providerClass)
                val success = mgr.requestPinAppWidget(provider, null, null)
                if (success) {
                    Toast.makeText(this, "Adding $widgetName to Home Screen...", Toast.LENGTH_SHORT).show()
                    return
                }
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Add Widget Manually")
            .setMessage(
                "Your launcher blocked direct pinning.\n\n" +
                    "1. Long-press an empty space on your Home Screen.\n" +
                    "2. Tap Widgets -> NovaPulse.\n" +
                    "3. Drag \"$widgetName\" onto your Home Screen."
            )
            .setPositiveButton("Got It", null)
            .show()
    }

    // ================= NAVIGATION & SIDEBAR =================

    private fun setupNavigationAndSidebar() {
        findViewById<View>(R.id.navHome).setOnClickListener { switchTab(0) }
        findViewById<View>(R.id.navWidgets).setOnClickListener { switchTab(1) }
        findViewById<View>(R.id.navStudy).setOnClickListener { switchTab(2) }
        findViewById<View>(R.id.navMusic).setOnClickListener { switchTab(3) }
        findViewById<View>(R.id.navSettings).setOnClickListener { switchTab(4) }

        findViewById<View>(R.id.btnOpenSidebar).setOnClickListener { openSidebar() }
        sidebarBackdrop.setOnClickListener { closeSidebar() }
        sidebarPanel.setOnClickListener { }

        btnSideSwitchMode.setOnClickListener {
            val nextMode = if (prefs.appMode == PrefsManager.MODE_MEDICAL) PrefsManager.MODE_BOARD else PrefsManager.MODE_MEDICAL
            applyAppMode(nextMode)
            closeSidebar()
        }

        findViewById<View>(R.id.btnSideOpenPdf).setOnClickListener {
            closeSidebar()
            launchPdfReader(resumeLast = false)
        }

        findViewById<View>(R.id.btnModeExam).setOnClickListener {
            prefs.showAnime = false
            prefs.keepScreenAwake = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Exam Focus preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeNight).setOnClickListener {
            prefs.nightShieldEnabled = true
            prefs.ghostModeEnabled = true
            prefs.keepScreenAwake = true
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Night Reading preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeMusic).setOnClickListener {
            prefs.showAnime = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Music Chill preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSideWeather).setOnClickListener {
            closeSidebar()
            showDetailedWeatherDialog()
        }
        findViewById<View>(R.id.btnSideTerms).setOnClickListener {
            closeSidebar()
            showTermsDialog(mandatory = false)
        }
        findViewById<View>(R.id.btnSideAbout).setOnClickListener {
            closeSidebar()
            showAboutDeveloperDialog()
        }
    }

    private fun switchTab(index: Int) {
        currentTab = index
        tabHome.visibility = if (index == 0) View.VISIBLE else View.GONE
        tabWidgets.visibility = if (index == 1) View.VISIBLE else View.GONE
        tabStudy.visibility = if (index == 2) View.VISIBLE else View.GONE
        tabMusic.visibility = if (index == 3) View.VISIBLE else View.GONE
        tabSettings.visibility = if (index == 4) View.VISIBLE else View.GONE

        val activeColor = Color.parseColor("#38BDF8")
        val idleColor = Color.parseColor("#94A3B8")

        val navTextViews = listOf(tvNavHome, tvNavWidgets, tvNavStudy, tvNavMusic, tvNavSettings)
        val navIcons = listOf(ivNavHome, ivNavWidgets, ivNavStudy, ivNavMusic, ivNavSettings)
        for (i in navTextViews.indices) {
            val c = if (i == index) activeColor else idleColor
            navTextViews[i].setTextColor(c)
            navIcons[i].setColorFilter(c)
        }

        tvTopTitle.text = when (index) {
            0 -> "NovaPulse"
            1 -> "Widgets & Style"
            2 -> "Study Hub"
            3 -> "NovaMusic"
            else -> "Settings"
        }

        if (index == 3) {
            mainHandler.removeCallbacks(musicSeekTicker)
            mainHandler.post(musicSeekTicker)
            updatePlayerCardUi(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
        } else {
            mainHandler.removeCallbacks(musicSeekTicker)
        }
    }

    private fun openSidebar() {
        if (sidebarBackdrop.visibility == View.VISIBLE) return
        renderDeveloperProfile()
        sidebarBackdrop.visibility = View.VISIBLE
        sidebarPanel.translationX = -resources.displayMetrics.density * 300f
        sidebarPanel.animate().translationX(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeSidebar() {
        if (sidebarBackdrop.visibility != View.VISIBLE) return
        sidebarPanel.animate()
            .translationX(-resources.displayMetrics.density * 300f)
            .setDuration(170L)
            .withEndAction { sidebarBackdrop.visibility = View.GONE }
            .start()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    sidebarBackdrop.visibility == View.VISIBLE -> closeSidebar()
                    currentTab != 0 -> switchTab(0)
                    else -> finish()
                }
            }
        })
    }

    // ================= HOME & WIDGETS TAB LISTENERS =================

    private fun setupHomeAndWidgetsListeners() {
        findViewById<View>(R.id.cardHomePdf).setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.btnHomeOpenPdf).setOnClickListener { launchPdfReader(resumeLast = false) }
        findViewById<View>(R.id.cardHomeWeather).setOnClickListener { showDetailedWeatherDialog() }
        findViewById<View>(R.id.btnRefreshWeather).setOnClickListener {
            Toast.makeText(this, "Syncing live weather...", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
        }
        findViewById<View>(R.id.cardHomeCountdown).setOnClickListener { switchTab(2) }

        btnStartStop.setOnClickListener {
            if (!prefs.termsAccepted) {
                showTermsDialog(mandatory = true)
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Enable 'Display Over Apps' first", Toast.LENGTH_SHORT).show()
                switchTab(4)
                btnOverlayPerm.performClick()
                return@setOnClickListener
            }
            if (OverlayService.isRunning) {
                prefs.overlayWasRunning = false
                stopService(Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse overlay stopped", Toast.LENGTH_SHORT).show()
            } else {
                prefs.overlayWasRunning = true
                ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse v4 overlay active", Toast.LENGTH_SHORT).show()
            }
            btnStartStop.postDelayed({
                syncUiState()
                WidgetRefreshHelper.refreshAllWidgets(this)
            }, 250L)
        }

        // Theme Accent Pickers
        btnThemeBlueGold.setOnClickListener { setWidgetTheme(PrefsManager.THEME_BLUE_GOLD) }
        btnThemeEmerald.setOnClickListener { setWidgetTheme(PrefsManager.THEME_EMERALD_CYAN) }
        btnThemeRose.setOnClickListener { setWidgetTheme(PrefsManager.THEME_ROSE_VIOLET) }

        // Signature Banner Editor
        findViewById<View>(R.id.btnSaveSignature).setOnClickListener {
            prefs.signatureName = etSigName.text.toString()
            prefs.signatureTagline = etSigTagline.text.toString()
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Royal Signature Banner updated", Toast.LENGTH_SHORT).show()
        }

        // Quick Note Widget Editor
        findViewById<View>(R.id.btnSaveQuickNote).setOnClickListener {
            prefs.quickNoteText = etQuickNote.text.toString()
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Quick Note widget updated", Toast.LENGTH_SHORT).show()
        }

        // Photo Frame Widget
        findViewById<View>(R.id.btnPickWidgetPhoto).setOnClickListener {
            pickingMode = "widget_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnClearWidgetPhoto).setOnClickListener {
            prefs.photoWidgetUri = null
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Photo Frame reset", Toast.LENGTH_SHORT).show()
        }

        // Our Vibes Cute Labels
        findViewById<View>(R.id.btnSaveSocialLabels).setOnClickListener {
            prefs.socialChatLabel = etSocialChatLabel.text.toString().trim().ifEmpty { "Our Chats" }
            prefs.socialReelsLabel = etSocialReelsLabel.text.toString().trim().ifEmpty { "Reels Vibes" }
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Our Vibes widget labels saved", Toast.LENGTH_SHORT).show()
        }

        // Floating Pill Toggles
        switchSmartGlow.setOnCheckedChangeListener { _, isChecked ->
            prefs.smartGlowEnabled = isChecked
            notifyOverlayRefresh()
        }
        switchAutoShrink.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoShrinkEnabled = isChecked
            notifyOverlayRefresh()
        }
        btnShrink5.setOnClickListener { setShrinkDelay(5) }
        btnShrink10.setOnClickListener { setShrinkDelay(10) }
        btnShrink20.setOnClickListener { setShrinkDelay(20) }

        switchGhostMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.ghostModeEnabled = isChecked
            notifyOverlayRefresh()
        }
        switchNightShield.setOnCheckedChangeListener { _, isChecked ->
            prefs.nightShieldEnabled = isChecked
            notifyOverlayRefresh()
        }
        switchShowAnime.setOnCheckedChangeListener { _, isChecked ->
            prefs.showAnime = isChecked
            notifyOverlayRefresh()
        }
        switchShowTime.setOnCheckedChangeListener { _, isChecked ->
            prefs.showTime = isChecked
            notifyOverlayRefresh()
        }
        switchKeepAwake.setOnCheckedChangeListener { _, isChecked ->
            prefs.keepScreenAwake = isChecked
            notifyOverlayRefresh()
        }

        findViewById<View>(R.id.btnPickStudyGif).setOnClickListener {
            pickingMode = "study_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnPickMusicGif).setOnClickListener {
            pickingMode = "music_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnResetGif).setOnClickListener {
            prefs.studyGifUri = null
            prefs.musicGifUri = null
            notifyOverlayRefresh()
            Toast.makeText(this, "Built-in Anime companion restored", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= STUDY & MUSIC TAB LISTENERS =================

    private fun setupStudyAndMusicListeners() {
        btnModeBoard.setOnClickListener { applyAppMode(PrefsManager.MODE_BOARD) }
        btnModeMedical.setOnClickListener { applyAppMode(PrefsManager.MODE_MEDICAL) }

        findViewById<View>(R.id.btnStudyOpenPdf).setOnClickListener { launchPdfReader(resumeLast = false) }
        findViewById<View>(R.id.btnStudyResumePdf).setOnClickListener { launchPdfReader(resumeLast = true) }

        findViewById<View>(R.id.btnPickStudyApps).setOnClickListener { showStudyAppsPickerDialog() }
        findViewById<View>(R.id.btnGrantUsageStudy).setOnClickListener { openUsageAccessSettings() }

        btnPickExamDate.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = pendingExamMillis }
            DatePickerDialog(
                this,
                { _, y, m, d ->
                    val picked = Calendar.getInstance().apply {
                        set(y, m, d, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    pendingExamMillis = picked.timeInMillis
                    val fmt = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(pendingExamMillis))
                    btnPickExamDate.text = "Date: $fmt"
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        findViewById<View>(R.id.btnSaveExam).setOnClickListener {
            prefs.boardExamTitle = etExamTitle.text.toString()
            prefs.boardExamDateMillis = pendingExamMillis
            syncUiState()
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Exam countdown saved", Toast.LENGTH_SHORT).show()
        }

        btnGoal2h.setOnClickListener { setDailyGoal(120) }
        btnGoal4h.setOnClickListener { setDailyGoal(240) }
        btnGoal6h.setOnClickListener { setDailyGoal(360) }

        findViewById<View>(R.id.btnAddExamAlert).setOnClickListener { showAddExamSheetDialog() }
        btnMedicalCalc.setOnClickListener { showMedicalCalculatorDialog() }

        btnSubAll.setOnClickListener { selectSubject("ALL") }
        btnSub1.setOnClickListener { selectSubject(if (isMedicalMode()) "LAB" else "PHY") }
        btnSub2.setOnClickListener { selectSubject(if (isMedicalMode()) "RX" else "CHEM") }
        btnSub3.setOnClickListener { selectSubject(if (isMedicalMode()) "CALC" else "MATH") }

        etHubFormulaSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                tvHubFormulaResult.text = PrefsManager.searchFormulas(s?.toString() ?: "", selectedSubject, isMedicalMode())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etHubScratchpad.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                prefs.scratchpadText = s?.toString() ?: ""
            }
        })

        // Music Controls
        findViewById<View>(R.id.btnPlayerPrev).setOnClickListener { NovaMusicEngine.playPrevious(this) }
        btnPlayerPlayPause.setOnClickListener { NovaMusicEngine.togglePlayPause(this) }
        findViewById<View>(R.id.btnPlayerNext).setOnClickListener { NovaMusicEngine.playNext(this) }

        seekMusic.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) tvMusicElapsed.text = formatMs(progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = true
            }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = false
                sb?.let { NovaMusicEngine.seekTo(it.progress) }
            }
        })

        btnMusicTabOnline.setOnClickListener {
            musicOnlineMode = true
            styleChip(btnMusicTabOnline, true)
            styleChip(btnMusicTabLocal, false)
            etMusicSearch.hint = "Search songs on JioSaavn..."
            tvMusicStatus.text = "Type a song or artist name and tap Search."
            renderTrackList(emptyList())
        }

        btnMusicTabLocal.setOnClickListener {
            musicOnlineMode = false
            styleChip(btnMusicTabOnline, false)
            styleChip(btnMusicTabLocal, true)
            etMusicSearch.hint = "Filter local phone songs..."
            loadPhoneMusicList()
        }

        findViewById<View>(R.id.btnMusicSearchGo).setOnClickListener {
            val q = etMusicSearch.text.toString().trim()
            if (musicOnlineMode) {
                if (q.isEmpty()) {
                    Toast.makeText(this, "Enter a song or artist name", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                tvMusicStatus.text = "Searching \"$q\"..."
                NovaMusicEngine.searchOnlineJioSaavn(q) { tracks ->
                    if (tracks.isEmpty()) {
                        tvMusicStatus.text = "No online results found. Try another keyword or switch to Phone Music."
                    } else {
                        tvMusicStatus.text = "Found ${tracks.size} online tracks. Tap any song to play."
                    }
                    renderTrackList(tracks)
                }
            } else {
                val filtered = if (q.isEmpty()) localSongsCache else localSongsCache.filter {
                    it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
                }
                tvMusicStatus.text = "Showing ${filtered.size} local songs."
                renderTrackList(filtered)
            }
        }
    }

    private fun loadPhoneMusicList() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            tvMusicStatus.text = "Grant audio permission to load songs from your phone."
            audioPermLauncher.launch(perm)
            return
        }
        tvMusicStatus.text = "Scanning phone music library..."
        NovaMusicEngine.loadLocalSongs(this) { songs ->
            localSongsCache = songs
            tvMusicStatus.text = if (songs.isEmpty()) {
                "No MP3/audio tracks found on this device."
            } else {
                "Loaded ${songs.size} songs from device storage."
            }
            renderTrackList(songs)
        }
    }

    private fun renderTrackList(tracks: List<NovaTrack>) {
        currentTrackList = tracks
        musicListContainer.removeAllViews()

        tracks.forEachIndexed { index, track ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#0B1628"))
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
                setOnClickListener {
                    NovaMusicEngine.playFromQueue(this@MainActivity, currentTrackList, index)
                    Toast.makeText(this@MainActivity, "Playing: ${track.title}", Toast.LENGTH_SHORT).show()
                }
            }

            val art = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageResource(R.drawable.ic_app_logo)
            }
            if (!track.artworkUrl.isNullOrBlank()) {
                try {
                    Glide.with(this).load(track.artworkUrl).placeholder(R.drawable.ic_app_logo).into(art)
                } catch (_: Exception) {
                }
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(10)
                    marginEnd = dp(8)
                }
            }
            val tvT = TextView(this).apply {
                text = track.title
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val tvA = TextView(this).apply {
                text = "${track.artist} • ${if (track.isLocal) "Local" else "Online"}"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            col.addView(tvT)
            col.addView(tvA)

            val playTag = TextView(this).apply {
                text = "▶"
                setTextColor(Color.parseColor("#FBBF24"))
                textSize = 14f
                setPadding(dp(6), 0, dp(4), 0)
            }

            row.addView(art)
            row.addView(col)
            row.addView(playTag)
            musicListContainer.addView(row)
        }
    }

    private fun updatePlayerCardUi(track: NovaTrack?, playing: Boolean) {
        tvPlayerTitle.text = track?.title ?: "Nothing Playing"
        tvPlayerArtist.text = track?.artist ?: "Search online or play local songs"
        btnPlayerPlayPause.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        if (!track?.artworkUrl.isNullOrBlank()) {
            try {
                Glide.with(this).load(track?.artworkUrl).placeholder(R.drawable.ic_app_logo).into(ivPlayerArt)
            } catch (_: Exception) {
                ivPlayerArt.setImageResource(R.drawable.ic_app_logo)
            }
        } else {
            ivPlayerArt.setImageResource(R.drawable.ic_app_logo)
        }
    }

    // ================= SETTINGS TAB LISTENERS =================

    private fun setupSettingsListeners() {
        btnOverlayPerm.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btnAccessibilityPerm.setOnClickListener {
            Toast.makeText(this, "Enable 'NovaPulse Instant Circle Search' in Installed Apps", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (_: Exception) {
            }
        }
        btnUsagePerm.setOnClickListener { openUsageAccessSettings() }
        btnLocationPerm.setOnClickListener {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
        btnMusicPerm.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
            }
        }
        btnAudioStoragePerm.setOnClickListener {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            audioPermLauncher.launch(perm)
        }
        btnBatteryPerm.setOnClickListener { requestIgnoreBatteryOptimization() }

        switchAutoBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoStartOnBoot = isChecked
        }

        findViewById<View>(R.id.btnSaveCity).setOnClickListener {
            val city = etManualCity.text.toString().trim()
            prefs.manualCity = city
            if (city.isNotEmpty()) tvHomeCity.text = "Syncing $city..."
            fetchAndDisplayWeather(showErrorToast = city.isNotEmpty())
            notifyOverlayRefresh()
            Toast.makeText(
                this,
                if (city.isEmpty()) "Auto GPS/IP Weather enabled" else "Searching $city...",
                Toast.LENGTH_SHORT
            ).show()
        }

        findViewById<View>(R.id.btnClearCity).setOnClickListener {
            etManualCity.setText("")
            prefs.manualCity = ""
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            Toast.makeText(this, "Switched to Auto GPS/IP Weather", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnPickDevPhoto).setOnClickListener {
            pickingMode = "dev_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }

        findViewById<View>(R.id.btnSaveDevProfile).setOnClickListener {
            prefs.devName = etDevName.text.toString()
            prefs.devHandle = etDevHandle.text.toString()
            prefs.devBio = etDevBio.text.toString()
            renderDeveloperProfile()
            WidgetRefreshHelper.refreshAllWidgets(this)
            Toast.makeText(this, "Profile saved", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= STUDY APPS PICKER, EXAM DATE-SHEET & MEDICAL CALC =================

    private fun showStudyAppsPickerDialog() {
        val options = listOf(
            "Google Gemini" to "com.google.android.apps.bard",
            "Google App" to "com.google.android.googlequicksearchbox",
            "Arivihan" to "com.arivihan.app",
            "Arivihan Student" to "com.arivihan.student",
            "YouTube" to "com.google.android.youtube",
            "Chrome Browser" to "com.android.chrome",
            "Physics Wallah" to "xyz.penpencil.physicswala",
            "ChatGPT" to "com.openai.chatgpt",
            "Telegram" to "org.telegram.messenger"
        )
        val saved = prefs.trackedStudyPackages.toMutableSet()
        val labels = options.map { it.first }.toTypedArray()
        val checked = options.map { saved.contains(it.second) }.toBooleanArray()

        AlertDialog.Builder(this)
            .setTitle("Select Study Apps to Auto-Track")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = options[which].second
                if (isChecked) saved.add(pkg) else saved.remove(pkg)
            }
            .setPositiveButton("Save") { _, _ ->
                prefs.trackedStudyPackages = saved
                syncUiState()
                WidgetRefreshHelper.refreshAllWidgets(this)
                Toast.makeText(this, "Study app tracker updated", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddExamSheetDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val etSub = EditText(this).apply {
            hint = "Subject / Paper Name (e.g. Physics Paper 1)"
        }
        val etNote = EditText(this).apply {
            hint = "Optional Note (e.g. Room 12, Bring Admit Card)"
        }
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }
        val btnDateTime = Button(this).apply {
            text = "Pick Date & Time: ${SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(cal.time)}"
            isAllCaps = false
            setOnClickListener {
                DatePickerDialog(
                    this@MainActivity,
                    { _, y, m, d ->
                        cal.set(Calendar.YEAR, y)
                        cal.set(Calendar.MONTH, m)
                        cal.set(Calendar.DAY_OF_MONTH, d)
                        TimePickerDialog(
                            this@MainActivity,
                            { _, hr, min ->
                                cal.set(Calendar.HOUR_OF_DAY, hr)
                                cal.set(Calendar.MINUTE, min)
                                text = "Date & Time: ${SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(cal.time)}"
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            false
                        ).show()
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }
        layout.addView(etSub)
        layout.addView(etNote)
        layout.addView(btnDateTime)

        AlertDialog.Builder(this)
            .setTitle("Add Exam Date-Sheet Notification")
            .setView(layout)
            .setPositiveButton("Schedule Alert") { _, _ ->
                val sub = etSub.text.toString().trim()
                if (sub.isEmpty()) {
                    Toast.makeText(this, "Enter subject name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val newItem = ExamSheetItem(
                    id = (System.currentTimeMillis() % 100000).toInt() + 800,
                    subject = sub,
                    dateMillis = cal.timeInMillis,
                    timeText = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(cal.time),
                    note = etNote.text.toString().trim(),
                    remindBeforeMinutes = 60
                )
                val list = prefs.getExamSheetList().toMutableList()
                list.add(newItem)
                prefs.saveExamSheetList(list)
                ExamReminderManager.scheduleExamReminder(this, newItem)
                renderExamSheetList()
                Toast.makeText(this, "Alert scheduled 1 hour before $sub", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderExamSheetList() {
        examSheetContainer.removeAllViews()
        val items = prefs.getExamSheetList()
        if (items.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No exam alerts scheduled yet. Tap '+ Add Exam' to get automatic reminders."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11.5f
            }
            examSheetContainer.addView(emptyTv)
            return
        }

        val dateFmt = SimpleDateFormat("EEE, d MMM yyyy • h:mm a", Locale.ENGLISH)
        for (item in items) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#0B1628"))
                setPadding(dp(12), dp(9), dp(10), dp(9))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvTitle = TextView(this).apply {
                text = item.subject
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
            }
            val tvWhen = TextView(this).apply {
                text = dateFmt.format(Date(item.dateMillis)) + if (item.note.isNotBlank()) "\n${item.note}" else ""
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
            }
            col.addView(tvTitle)
            col.addView(tvWhen)

            val btnDel = TextView(this).apply {
                text = "Delete"
                setTextColor(Color.parseColor("#F87171"))
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(10), dp(6), dp(6), dp(6))
                setOnClickListener {
                    ExamReminderManager.cancelExamReminder(this@MainActivity, item.id)
                    val updated = prefs.getExamSheetList().filterNot { it.id == item.id }
                    prefs.saveExamSheetList(updated)
                    renderExamSheetList()
                    Toast.makeText(this@MainActivity, "Removed ${item.subject}", Toast.LENGTH_SHORT).show()
                }
            }

            row.addView(col)
            row.addView(btnDel)
            examSheetContainer.addView(row)
        }
    }

    private fun showMedicalCalculatorDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val etWeight = EditText(this).apply {
            hint = "Weight in kg (for BMI)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etHeight = EditText(this).apply {
            hint = "Height in cm (for BMI)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etVol = EditText(this).apply {
            hint = "IV Volume in mL (optional for Drip Rate)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etHrs = EditText(this).apply {
            hint = "Infusion Time in hours (Drop Factor = 20 gtt/mL)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val tvOut = TextView(this).apply {
            text = "Enter values and tap Calculate"
            textSize = 13f
            setPadding(0, dp(10), 0, 0)
        }
        layout.addView(etWeight)
        layout.addView(etHeight)
        layout.addView(etVol)
        layout.addView(etHrs)
        layout.addView(tvOut)

        val dlg = AlertDialog.Builder(this)
            .setTitle("Medical Quick Calculator")
            .setView(layout)
            .setPositiveButton("Calculate", null)
            .setNegativeButton("Close", null)
            .create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val sb = StringBuilder()
                val w = etWeight.text.toString().toDoubleOrNull()
                val hCm = etHeight.text.toString().toDoubleOrNull()
                if (w != null && hCm != null && hCm > 0.0) {
                    val hM = hCm / 100.0
                    val bmi = w / (hM * hM)
                    val cat = when {
                        bmi < 18.5 -> "Underweight"
                        bmi < 25.0 -> "Normal"
                        bmi < 30.0 -> "Overweight"
                        else -> "Obese"
                    }
                    sb.append(String.format(Locale.ENGLISH, "BMI: %.1f (%s)\n", bmi, cat))
                }
                val vol = etVol.text.toString().toDoubleOrNull()
                val hrs = etHrs.text.toString().toDoubleOrNull()
                if (vol != null && hrs != null && hrs > 0.0) {
                    val gttMin = (vol * 20.0) / (hrs * 60.0)
                    sb.append(String.format(Locale.ENGLISH, "IV Drip Rate (20 gtt/mL): %.1f drops/min", gttMin))
                }
                tvOut.text = if (sb.isEmpty()) "Please enter valid numbers." else sb.toString()
            }
        }
        dlg.show()
    }

    // ================= WIDGET LAUNCH HANDLERS =================

    private fun handleWidgetLaunchIntent(intent: Intent?) {
        val actionTag = intent?.getStringExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION) ?: return
        intent.removeExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION)

        when (actionTag) {
            WidgetRefreshHelper.ACTION_OPEN_CLOCK -> openSystemClockApp()
            WidgetRefreshHelper.ACTION_OPEN_WEATHER -> {
                switchTab(0)
                fetchAndDisplayWeather()
                showDetailedWeatherDialog()
            }
            WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB -> switchTab(2)
            WidgetRefreshHelper.ACTION_OPEN_HOME -> switchTab(0)
            WidgetRefreshHelper.ACTION_OPEN_MUSIC -> switchTab(3)
            WidgetRefreshHelper.ACTION_OPEN_NOTES -> {
                switchTab(1)
                etQuickNote.requestFocus()
            }
            WidgetRefreshHelper.ACTION_OPEN_SIGNATURE -> {
                switchTab(1)
                etSigName.requestFocus()
            }
            WidgetRefreshHelper.ACTION_OPEN_PHOTO -> {
                switchTab(1)
                pickingMode = "widget_photo"
                mediaPicker.launch(arrayOf("image/*"))
            }
            WidgetRefreshHelper.ACTION_OPEN_SOCIAL -> {
                if (!UsageTrackerManager.hasUsageAccessPermission(this)) {
                    openUsageAccessSettings()
                } else {
                    switchTab(1)
                    etSocialChatLabel.requestFocus()
                }
            }
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH -> {
                openGoogleAction("search")
            }
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE -> {
                openGoogleAction("voice")
            }
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS -> {
                openGoogleAction("lens")
            }
        }
    }

    private fun openGoogleAction(mode: String) {
        try {
            when (mode) {
                "voice" -> {
                    val i = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(i)
                }
                "lens" -> {
                    val lensLaunch = packageManager.getLaunchIntentForPackage("com.google.ar.lens")
                        ?: packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    if (lensLaunch != null) {
                        startActivity(lensLaunch)
                    } else {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")))
                    }
                }
                else -> {
                    val gApp = packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    if (gApp != null) {
                        startActivity(gApp)
                    } else {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
                    }
                }
            }
            finish()
        } catch (_: Exception) {
            Toast.makeText(this, "Could not launch Google", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSystemClockApp() {
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            finish()
            return
        } catch (_: Exception) {
        }
        val clockPkgs = listOf("com.google.android.deskclock", "com.android.deskclock", "com.transsion.deskclock")
        for (pkg in clockPkgs) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                startActivity(launch)
                finish()
                return
            }
        }
        Toast.makeText(this, "Could not open Clock app", Toast.LENGTH_SHORT).show()
    }

    private fun launchPdfReader(resumeLast: Boolean) {
        val i = Intent(this, PdfReaderActivity::class.java)
        if (resumeLast && !prefs.lastPdfUri.isNullOrBlank()) {
            i.putExtra(PdfReaderActivity.EXTRA_PDF_URI, prefs.lastPdfUri)
        } else if (!resumeLast) {
            prefs.lastPdfUri = null
        }
        startActivity(i)
    }

    // ================= STATE SYNC & HELPERS =================

    private fun isMedicalMode(): Boolean = prefs.appMode == PrefsManager.MODE_MEDICAL

    private fun applyAppMode(mode: String) {
        prefs.appMode = mode
        selectedSubject = "ALL"
        if (mode == PrefsManager.MODE_MEDICAL && prefs.boardExamTitle == "UP Board Class 12 Exam") {
            prefs.boardExamTitle = "B.Sc. Semester / Viva Exam"
            etExamTitle.setText(prefs.boardExamTitle)
        } else if (mode == PrefsManager.MODE_BOARD && prefs.boardExamTitle == "B.Sc. Semester / Viva Exam") {
            prefs.boardExamTitle = "UP Board Class 12 Exam"
            etExamTitle.setText(prefs.boardExamTitle)
        }
        syncUiState()
        WidgetRefreshHelper.refreshAllWidgets(this)
        Toast.makeText(
            this,
            if (mode == PrefsManager.MODE_MEDICAL) "Switched to Medical / B.Sc. Mode" else "Switched to Board Mode",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun setWidgetTheme(style: String) {
        prefs.themeStyle = style
        updateThemeChips()
        WidgetRefreshHelper.refreshAllWidgets(this)
        Toast.makeText(this, "Widget neon theme updated", Toast.LENGTH_SHORT).show()
    }

    private fun updateThemeChips() {
        val t = prefs.themeStyle
        styleChip(btnThemeBlueGold, t == PrefsManager.THEME_BLUE_GOLD)
        styleChip(btnThemeEmerald, t == PrefsManager.THEME_EMERALD_CYAN)
        styleChip(btnThemeRose, t == PrefsManager.THEME_ROSE_VIOLET)
    }

    private fun setShrinkDelay(sec: Int) {
        prefs.autoShrinkSeconds = sec
        updateShrinkChips()
        notifyOverlayRefresh()
    }

    private fun updateShrinkChips() {
        val sec = prefs.autoShrinkSeconds
        styleChip(btnShrink5, sec == 5)
        styleChip(btnShrink10, sec == 10)
        styleChip(btnShrink20, sec == 20)
    }

    private fun setDailyGoal(minutes: Int) {
        prefs.dailyGoalMinutes = minutes
        syncUiState()
        WidgetRefreshHelper.refreshAllWidgets(this)
    }

    private fun selectSubject(sub: String) {
        selectedSubject = sub
        val med = isMedicalMode()
        styleChip(btnSubAll, sub == "ALL")
        styleChip(btnSub1, sub == (if (med) "LAB" else "PHY"))
        styleChip(btnSub2, sub == (if (med) "RX" else "CHEM"))
        styleChip(btnSub3, sub == (if (med) "CALC" else "MATH"))
        tvHubFormulaResult.text = PrefsManager.searchFormulas(etHubFormulaSearch.text.toString(), selectedSubject, med)
    }

    private fun styleChip(view: TextView, active: Boolean) {
        view.setBackgroundColor(Color.parseColor(if (active) "#1E3A5F" else "#0F172A"))
        view.setTextColor(Color.parseColor(if (active) "#38BDF8" else "#F8FAFC"))
    }

    private fun fetchAndDisplayWeather(showErrorToast: Boolean = false) {
        if (!showErrorToast) prefs.getCachedWeather()?.let { bindWeatherUi(it) }
        weatherManager.fetchRealTimeWeather { fresh ->
            if (fresh != null) {
                bindWeatherUi(fresh)
                WidgetRefreshHelper.refreshAllWidgets(this)
                if (showErrorToast) {
                    Toast.makeText(this, "Weather updated: ${fresh.cityName}", Toast.LENGTH_SHORT).show()
                }
            } else if (showErrorToast) {
                Toast.makeText(this, "City not found. Check spelling (e.g. Lakhimpur Kheri)", Toast.LENGTH_LONG).show()
                prefs.getCachedWeather()?.let { bindWeatherUi(it) }
            }
        }
    }

    private fun bindWeatherUi(w: WeatherData) {
        homeWeatherIcon.updateWeather(w.weatherCode, w.isDay)
        tvHomeTemp.text = "${w.tempC}°C"
        tvHomeCity.text = w.cityName
        val desc = WeatherManager.describeCode(w.weatherCode)
        tvHomeWeatherSub.text = "$desc • Feels ${w.feelsLikeC}°C • Tap for details"
    }

    private fun showDetailedWeatherDialog() {
        val w = prefs.getCachedWeather()
        val msg = if (w != null) {
            val updated = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(w.updatedAt))
            """
            Location: ${w.cityName}
            Condition: ${WeatherManager.describeCode(w.weatherCode)} (${if (w.isDay) "Day" else "Night"})

            • Temperature: ${w.tempC}°C
            • Feels Like: ${w.feelsLikeC}°C
            • Today Min / Max: ${w.minTempC}°C / ${w.maxTempC}°C
            • Humidity: ${w.humidity}%
            • Wind Speed: ${w.windKmh} km/h
            • Rain Chance: ${w.rainChance}%

            Last Synced: $updated
            """.trimIndent()
        } else {
            "Weather data is syncing. Make sure internet is enabled and tap Refresh."
        }

        AlertDialog.Builder(this)
            .setTitle("Live Weather Report")
            .setMessage(msg)
            .setPositiveButton("Refresh Now") { _, _ -> fetchAndDisplayWeather() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showAboutDeveloperDialog() {
        val msg = """
            App: NovaPulse v4.0 Mega Pro
            Created by: Mohammad Arshad (@Dark_eio)

            Highlights:
            • 10 Sharp-Cut Cyber Glass Home Screen Widgets
            • Zero-Border Full-Screen PDF Reader with Auto Study Timer
            • Study Apps & Our Vibes Time Tracker
            • Dual Board & Medical / B.Sc. Modes
            • NovaMusic Player (JioSaavn Online + Local Phone Library)
            • Exam Date-Sheet Notifications & Instant Circle Search
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("About NovaPulse")
            .setMessage(msg)
            .setPositiveButton("Edit Profile") { _, _ -> switchTab(4) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showTermsDialog(mandatory: Boolean) {
        val message = """
            Welcome to NovaPulse v4!
            Crafted by Mohammad Arshad (@Dark_eio)

            1. Purpose
            Personal floating companion, full-screen PDF reader, cyber glass widget suite, music player, and study tracker.

            2. Privacy & Permissions
            • Overlay: Renders floating pill, night shield, and control center.
            • Accessibility: Used strictly on-demand to capture circled areas without repeated popups. No keystrokes or private messages are read.
            • Usage Access: Computes daily screen-time locally for selected study apps and Our Vibes widget. Zero data is uploaded.
            • Location & Audio: Used locally for live weather and offline phone songs.

            © 2026 @Dark_eio (Mohammad Arshad).
        """.trimIndent()

        val builder = AlertDialog.Builder(this)
            .setTitle("Terms & Privacy • NovaPulse")
            .setMessage(message)
            .setCancelable(!mandatory)

        if (mandatory) {
            builder.setPositiveButton("Accept & Continue") { dialog, _ ->
                prefs.termsAccepted = true
                dialog.dismiss()
            }
            builder.setNegativeButton("Exit") { _, _ -> finishAffinity() }
        } else {
            builder.setPositiveButton("Close", null)
        }
        builder.show()
    }

    private fun renderDeveloperProfile() {
        tvSideDevName.text = prefs.devName
        tvSideDevHandle.text = prefs.devHandle
        tvSideDevBio.text = prefs.devBio
        tvSideModeBadge.text = if (isMedicalMode()) "Medical / B.Sc. Mode" else "Board Mode (Class 12)"
        btnSideSwitchMode.text = if (isMedicalMode()) "Switch to Board (Class 12) Mode" else "Switch to Medical / B.Sc. Mode"
        tvFooterWatermark.text = "NovaPulse v4.0 • Crafted by @Dark_eio (Mohammad Arshad)"

        val photoStr = prefs.devPhotoUri
        if (!photoStr.isNullOrBlank()) {
            try {
                val uri = Uri.parse(photoStr)
                Glide.with(this).load(uri).circleCrop().placeholder(R.drawable.ic_app_logo).into(ivSideDevPhoto)
                Glide.with(this).load(uri).circleCrop().placeholder(R.drawable.ic_app_logo).into(ivSettingsDevPhoto)
                return
            } catch (_: Exception) {
            }
        }
        ivSideDevPhoto.setImageResource(R.drawable.ic_app_logo)
        ivSettingsDevPhoto.setImageResource(R.drawable.ic_app_logo)
    }

    private fun syncUiState() {
        val running = OverlayService.isRunning
        val med = isMedicalMode()

        tvTopModeBadge.text = if (med) "Medical Mode • NovaPulse v4" else "Board Mode • NovaPulse v4"
        tvTopStatusBadge.text = if (running) "● ACTIVE" else "● OFF"
        tvTopStatusBadge.setTextColor(Color.parseColor(if (running) "#22C55E" else "#94A3B8"))
        tvHomeStatus.text = if (running) "Floating Pill is LIVE over your screen" else "Tap Start to launch floating overlay"
        btnStartStop.text = if (running) "Stop Floating NovaPulse" else "Start Floating NovaPulse"
        tvHomeLastPdf.text = prefs.lastPdfTitle

        // Study & Social Stats
        val stats = UsageTrackerManager.getTodayStats(this)
        val studiedMin = (stats.totalStudySeconds / 60L).toInt()
        val hrs = studiedMin / 60
        val mins = studiedMin % 60
        val goalMin = prefs.dailyGoalMinutes
        val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
        tvHomeStudyTime.text = "${hrs}h ${String.format(Locale.ENGLISH, "%02d", mins)}m / ${goalMin / 60}h goal ($pct%)"
        tvHomeStudyBreakdown.text = if (stats.hasUsagePermission) {
            "Study Apps: ${UsageTrackerManager.formatDurationShort(stats.appStudySeconds)}  •  PDF Reader: ${UsageTrackerManager.formatDurationShort(stats.pdfStudySeconds)}"
        } else {
            "PDF Reader: ${UsageTrackerManager.formatDurationShort(stats.pdfStudySeconds)} • Grant Usage Access to track study apps"
        }
        pbHomeStudy.progress = pct
        styleChip(btnGoal2h, goalMin == 120)
        styleChip(btnGoal4h, goalMin == 240)
        styleChip(btnGoal6h, goalMin == 360)

        // Exam Countdown
        val daysLeft = prefs.getDaysUntilExam()
        tvHomeExamTitle.text = prefs.boardExamTitle
        tvHomeDaysLeft.text = "$daysLeft ${if (daysLeft == 1) "Day" else "Days"}"
        tvHomeExamDate.text = "Target: ${prefs.getFormattedExamDate()} • Tap to edit"
        pbHomeCountdown.progress = prefs.getCountdownProgress()

        if (etExamTitle.text.isNullOrEmpty()) etExamTitle.setText(prefs.boardExamTitle)
        btnPickExamDate.text = "Date: ${prefs.getFormattedExamDate()}"

        // Study Hub Mode UI
        styleChip(btnModeBoard, !med)
        styleChip(btnModeMedical, med)
        tvTrackedAppsSummary.text = "Tracking ${prefs.trackedStudyPackages.size} study apps + Built-in PDF Reader"
        tvRefBankTitle.text = if (med) "Medical Quick Hub (Lab Values & Rx)" else "Class 12 Formula Bank"
        btnMedicalCalc.visibility = if (med) View.VISIBLE else View.GONE
        btnSub1.text = if (med) "LAB" else "PHY"
        btnSub2.text = if (med) "RX" else "CHEM"
        btnSub3.text = if (med) "CALC" else "MATH"
        selectSubject(selectedSubject)
        renderExamSheetList()

        if (etHubScratchpad.text.toString() != prefs.scratchpadText) {
            etHubScratchpad.setText(prefs.scratchpadText)
        }

        // Widgets & Style Fields
        updateThemeChips()
        if (etSigName.text.isNullOrEmpty()) etSigName.setText(prefs.signatureName)
        if (etSigTagline.text.isNullOrEmpty()) etSigTagline.setText(prefs.signatureTagline)
        if (etQuickNote.text.isNullOrEmpty()) etQuickNote.setText(prefs.quickNoteText)
        if (etSocialChatLabel.text.isNullOrEmpty()) {
            val cleanChat = if (prefs.socialChatLabel == "Humari Baatein") "Our Chats" else prefs.socialChatLabel
            etSocialChatLabel.setText(cleanChat)
        }
        if (etSocialReelsLabel.text.isNullOrEmpty()) etSocialReelsLabel.setText(prefs.socialReelsLabel)

        switchSmartGlow.isChecked = prefs.smartGlowEnabled
        switchAutoShrink.isChecked = prefs.autoShrinkEnabled
        updateShrinkChips()
        switchGhostMode.isChecked = prefs.ghostModeEnabled
        switchNightShield.isChecked = prefs.nightShieldEnabled
        switchShowAnime.isChecked = prefs.showAnime
        switchShowTime.isChecked = prefs.showTime
        switchKeepAwake.isChecked = prefs.keepScreenAwake

        // Permissions Summary
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()
        val hasUsage = UsageTrackerManager.hasUsageAccessPermission(this)
        val hasLoc = hasLocationPermission()
        val hasMusic = isNotificationServiceEnabled()
        val hasAudio = hasAudioPermission()
        val hasBattery = isIgnoringBatteryOptimizations()

        tvPermStatus.text = buildString {
            append(if (hasOverlay) "✓ Overlay" else "✗ Overlay")
            append("  •  ")
            append(if (hasAcc) "✓ Circle" else "✗ Circle")
            append("  •  ")
            append(if (hasUsage) "✓ Tracker" else "✗ Tracker")
            append("\n")
            append(if (hasLoc) "✓ GPS" else "○ Auto-IP")
            append("  •  ")
            append(if (hasMusic) "✓ Media" else "✗ Media")
            append("  •  ")
            append(if (hasBattery) "✓ Anti-Kill" else "✗ Battery")
        }

        btnOverlayPerm.text = if (hasOverlay) "Display Over Apps (Allowed ✓)" else "Allow Display Over Apps"
        btnAccessibilityPerm.text = if (hasAcc) "Instant Circle Search (Allowed ✓)" else "Allow Instant Circle Search (No Popup)"
        btnUsagePerm.text = if (hasUsage) "Usage Access Tracker (Allowed ✓)" else "Allow Usage Access (Study & Vibes Tracker)"
        btnLocationPerm.text = if (hasLoc) "GPS Weather Location (Allowed ✓)" else "Allow Real-Time Weather (Location)"
        btnMusicPerm.text = if (hasMusic) "Music Detection (Allowed ✓)" else "Allow Music Detection & Controls"
        btnAudioStoragePerm.text = if (hasAudio) "Phone Music Library (Allowed ✓)" else "Allow Phone Music Library Access"
        btnBatteryPerm.text = if (hasBattery) "Battery Unrestricted (Allowed ✓)" else "Bypass Battery Kill (Unrestricted)"
        switchAutoBoot.isChecked = prefs.autoStartOnBoot

        if (etManualCity.text.isNullOrEmpty() && prefs.manualCity.isNotEmpty()) etManualCity.setText(prefs.manualCity)
        if (etDevName.text.isNullOrEmpty()) etDevName.setText(prefs.devName)
        if (etDevHandle.text.isNullOrEmpty()) etDevHandle.setText(prefs.devHandle)
        if (etDevBio.text.isNullOrEmpty()) etDevBio.setText(prefs.devBio)

        renderDeveloperProfile()
    }

    private fun openUsageAccessSettings() {
        try {
            Toast.makeText(this, "Find 'NovaPulse' and enable Usage Access", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Open Settings -> Usage Access -> NovaPulse", Toast.LENGTH_LONG).show()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimization() {
        try {
            if (!isIgnoringBatteryOptimizations()) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                })
            } else {
                Toast.makeText(this, "Battery is already Unrestricted", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun schedulePeriodicWidgetRefresh() {
        try {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                this,
                501,
                Intent(this, BootReceiver::class.java).apply { action = BootReceiver.ACTION_REFRESH_WIDGETS },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_HOUR,
                AlarmManager.INTERVAL_HALF_HOUR,
                pi
            )
        } catch (_: Exception) {
        }
    }

    private fun notifyOverlayRefresh() {
        if (OverlayService.isRunning) {
            startService(Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_REFRESH_UI
            })
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun isAccessibilityEnabled(): Boolean {
        if (StudyAccessibilityService.isReady()) return true
        val cn = ComponentName(this, StudyAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString())
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val cn = ComponentName(this, MediaListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(cn.flattenToString()) || flat.contains(packageName)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    private fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format(Locale.ENGLISH, "%d:%02d", m, s)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}

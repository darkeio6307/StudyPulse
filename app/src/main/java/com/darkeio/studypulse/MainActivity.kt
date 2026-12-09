package com.darkeio.studypulse

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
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
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var weatherManager: WeatherManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var uiInitialized = false
    private val startupErrors = mutableListOf<String>()

    // Global Art & Top Bar
    private lateinit var ivAppCosmicBg: ImageView
    private lateinit var topBarNormal: View
    private lateinit var tvTopTitle: TextView
    private lateinit var tvTopModeBadge: TextView
    private lateinit var tvTopStatusBadge: TextView

    // 5 Tabs
    private lateinit var tabHome: View
    private lateinit var tabWidgets: View
    private lateinit var tabMusic: View
    private lateinit var tabStudy: View
    private lateinit var tabSettings: View

    private lateinit var ivNavHome: ImageView
    private lateinit var ivNavWidgets: ImageView
    private lateinit var ivNavMusic: ImageView
    private lateinit var ivNavStudy: ImageView
    private lateinit var ivNavSettings: ImageView
    private lateinit var tvNavHome: TextView
    private lateinit var tvNavWidgets: TextView
    private lateinit var tvNavStudy: TextView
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
    private lateinit var ivHomeHeroBanner: ImageView
    private lateinit var tvHomeWelcomeName: TextView
    private lateinit var tvHomeQuote: TextView
    private lateinit var btnStartStop: TextView
    private lateinit var tvHomeStatus: TextView
    private lateinit var tvTileLikedCount: TextView
    private lateinit var tvTileLocalCount: TextView
    private lateinit var ivHomeWeatherBg: ImageView
    private lateinit var homeWeatherIcon: WeatherIconView
    private lateinit var tvHomeTemp: TextView
    private lateinit var tvHomeCity: TextView
    private lateinit var tvHomeWeatherSub: TextView
    private lateinit var tvHomeExamTitle: TextView
    private lateinit var tvHomeExamDate: TextView
    private lateinit var ivHomeCountdownRing: ImageView
    private lateinit var tvHomeDaysLeft: TextView
    private lateinit var tvHomeStudyTime: TextView
    private lateinit var tvHomeStudyBreakdown: TextView
    private lateinit var pbHomeStudy: ProgressBar
    private lateinit var homeRecentCarousel: LinearLayout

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

    // New Mockup NovaMusic Tab (built dynamically inside tabMusic)
    private lateinit var musicRootLinear: LinearLayout
    private lateinit var ivMusicHeroBanner: ImageView
    private lateinit var etMusicSearch: EditText
    private lateinit var btnMusicSearchClear: TextView
    private lateinit var tvMusicListHeading: TextView
    private lateinit var tvMusicStatus: TextView
    private lateinit var musicListContainer: LinearLayout
    private lateinit var musicRecentCarousel: LinearLayout
    private lateinit var tvPhoneMusicBanner: TextView
    private val musicFilterChips = mutableMapOf<String, TextView>()

    // Mini-Player & Full Player Overlay
    private lateinit var miniPlayerBar: LinearLayout
    private lateinit var ivMiniArt: ImageView
    private lateinit var tvMiniTitle: TextView
    private lateinit var tvMiniArtist: TextView
    private lateinit var btnMiniPlayPause: ImageView

    private lateinit var fullPlayerOverlay: FrameLayout
    private lateinit var fullPlayerCard: View
    private lateinit var tvFullPlayerBadge: TextView
    private lateinit var btnFullPlayerLike: TextView
    private lateinit var ivFullPlayerArt: ImageView
    private lateinit var tvFullPlayerTitle: TextView
    private lateinit var tvFullPlayerArtist: TextView
    private lateinit var seekFullMusic: SeekBar
    private lateinit var tvFullElapsed: TextView
    private lateinit var tvFullTotal: TextView
    private lateinit var btnFullShuffle: TextView
    private lateinit var btnFullPlayPause: ImageView
    private lateinit var btnFullRepeat: TextView
    private lateinit var btnFullAutoNext: TextView

    // Study Tab
    private lateinit var tvStudyLastPdfTitle: TextView
    private lateinit var btnModeBoard: TextView
    private lateinit var btnModeMedical: TextView
    private lateinit var tvTrackedAppsSummary: TextView
    private lateinit var etExamTitle: EditText
    private lateinit var btnPickExamDate: TextView
    private lateinit var btnGoal2h: TextView
    private lateinit var btnGoal4h: TextView
    private lateinit var btnGoal6h: TextView
    private lateinit var examSheetContainer: LinearLayout
    private lateinit var tvRefBankTitle: TextView
    private lateinit var btnMedicalCalc: TextView
    private lateinit var btnSubAll: TextView
    private lateinit var btnSub1: TextView
    private lateinit var btnSub2: TextView
    private lateinit var btnSub3: TextView
    private lateinit var etHubFormulaSearch: EditText
    private lateinit var tvHubFormulaResult: TextView
    private lateinit var etHubScratchpad: EditText

    // Settings Tab
    private lateinit var tvPermStatus: TextView
    private lateinit var switchAutoBoot: SwitchCompat
    private lateinit var etManualCity: EditText
    private lateinit var ivSettingsDevPhoto: ImageView
    private lateinit var etDevName: EditText
    private lateinit var etDevHandle: EditText
    private lateinit var etDevBio: EditText
    private lateinit var tvFooterWatermark: TextView

    private val permStatusBadges = mutableMapOf<String, TextView>()

    // 0=Home, 1=Widgets, 2=Music(Center), 3=Study, 4=Settings
    private var currentTab = 0
    private var selectedSubject = "ALL"
    private var pickingMode = "study_gif"
    private var pendingExamMillis: Long = 0L
    private var currentTrackList: List<NovaTrack> = emptyList()
    private var localSongsCache: List<NovaTrack> = emptyList()
    private var userSeekingMusic = false
    private var activeMusicFilter = "ALL"

    // Performance caches to keep 90Hz scrolling butter-smooth
    private var lastCountdownCacheKey = ""
    private var cachedCountdownRing: Bitmap? = null
    private var lastCarouselSignature = ""
    private var lastPlayingRowKey = ""

    private val musicSeekTicker = object : Runnable {
        override fun run() {
            if (!uiInitialized) return
            if (NovaMusicEngine.isPlaying && !userSeekingMusic && fullPlayerOverlay.visibility == View.VISIBLE) {
                val pos = NovaMusicEngine.getCurrentPositionMs()
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                seekFullMusic.max = dur
                seekFullMusic.progress = pos.coerceIn(0, dur)
                tvFullElapsed.text = formatMs(pos)
                tvFullTotal.text = formatMs(dur)
            }
            if (NovaMusicEngine.isPlaying && fullPlayerOverlay.visibility == View.VISIBLE) {
                mainHandler.postDelayed(this, 750L)
            }
        }
    }

    private val novaMusicListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        runOnUiThread {
            if (!uiInitialized || isFinishing || isDestroyed) return@runOnUiThread
            safeRun("musicListener") {
                updateAllPlayerViews(track, playing)
                refreshMusicStatsAndCarousels(force = false)
                val rowKey = "${track?.id}_$playing"
                if (rowKey != lastPlayingRowKey && currentTrackList.isNotEmpty()) {
                    lastPlayingRowKey = rowKey
                    renderUnifiedTrackList(currentTrackList)
                }
                if (playing && fullPlayerOverlay.visibility == View.VISIBLE) {
                    mainHandler.removeCallbacks(musicSeekTicker)
                    mainHandler.post(musicSeekTicker)
                }
            }
        }
    }

    private val mediaPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && uiInitialized) {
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
                    refreshWidgetsAsync()
                    Toast.makeText(this, "Photo Frame widget updated", Toast.LENGTH_SHORT).show()
                }
                "app_bg" -> {
                    prefs.bgAppPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "App wallpaper updated", Toast.LENGTH_SHORT).show()
                }
                "hero_bg" -> {
                    prefs.heroBannerPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "Home Hero Banner updated", Toast.LENGTH_SHORT).show()
                }
                "weather_bg" -> {
                    prefs.weatherCardPhotoUri = uri.toString()
                    loadAppArtwork()
                    Toast.makeText(this, "Weather card photo updated", Toast.LENGTH_SHORT).show()
                }
                "music_cover_bg" -> {
                    prefs.defaultMusicCoverUri = uri.toString()
                    loadAppArtwork()
                    updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
                    Toast.makeText(this, "Default music cover updated", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val locationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (!uiInitialized) return@registerForActivityResult
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            Toast.makeText(this, "GPS Weather enabled", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
        } else {
            Toast.makeText(this, "Auto-IP weather layer remains active", Toast.LENGTH_SHORT).show()
        }
        safeRun("syncAfterLoc") { syncUiState() }
    }

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!uiInitialized) return@registerForActivityResult
        if (granted) {
            Toast.makeText(this, "Phone Music library loaded", Toast.LENGTH_SHORT).show()
            loadLocalSongsIntoUnifiedList(forceShow = true)
        } else {
            Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show()
        }
        safeRun("syncAfterAudio") { syncUiState() }
    }

    private fun safeRun(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            startupErrors.add("[$tag] ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun showFatalCrashScreen(stage: String, t: Throwable) {
        uiInitialized = false
        val report = buildString {
            append("NovaPulse Startup Error [$stage]\n\n")
            append("${t.javaClass.name}: ${t.message}\n\n")
            val cause = t.cause
            if (cause != null) {
                append("Cause: ${cause.javaClass.name}: ${cause.message}\n\n")
            }
            append(t.stackTrace.take(12).joinToString("\n") { "at $it" })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#040B18"))
            setPadding(dp(18), dp(48), dp(18), dp(24))
        }
        val title = TextView(this).apply {
            text = "NovaPulse Crash Inspector"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        }
        val btnCopy = Button(this).apply {
            text = "Copy Error Text"
            isAllCaps = false
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NovaPulse Crash", report))
                Toast.makeText(this@MainActivity, "Error copied!", Toast.LENGTH_SHORT).show()
            }
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) }
        }
        val tvLog = TextView(this).apply {
            text = report
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTextIsSelectable(true)
        }
        scroll.addView(tvLog)
        root.addView(title)
        root.addView(btnCopy)
        root.addView(scroll)
        setContentView(root)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            setContentView(R.layout.activity_main)
        } catch (t: Throwable) {
            showFatalCrashScreen("setContentView", t)
            return
        }

        prefs = PrefsManager(this)
        weatherManager = WeatherManager(this)
        pendingExamMillis = prefs.boardExamDateMillis

        try {
            bindViews()
            uiInitialized = true
        } catch (t: Throwable) {
            showFatalCrashScreen("bindViews", t)
            return
        }

        safeRun("smoothScroll") { optimizeScrollPerformance() }
        safeRun("mockupMusic") { buildMockupNovaMusicUi() }
        safeRun("enhanceMini") { enhanceMiniPlayerBar() }
        safeRun("flushCards") { applyFlushHomeCards() }
        safeRun("topSpacing") { applyTopSafeSpacing() }
        safeRun("switchTints") { fixNeonSwitchTints() }
        safeRun("permRows") { setupModernPermissionRows() }
        safeRun("fonts") { applyStylishFonts() }
        safeRun("artwork") { loadAppArtwork() }
        safeRun("widgetGallery") { buildWidgetGallery() }
        safeRun("navSidebar") { setupNavigationAndSidebar() }
        safeRun("homeListeners") { setupHomeAndWidgetsListeners() }
        safeRun("musicListeners") { setupMusicAndPlayerListeners() }
        safeRun("studyListeners") { setupStudyListeners() }
        safeRun("settingsListeners") { setupSettingsListeners() }
        safeRun("backNav") { setupBackNavigation() }
        safeRun("switchTab") { switchTab(0) }

        safeRun("notifPerm") { requestNotificationPermissionIfNeeded() }
        safeRun("widgetSchedule") { schedulePeriodicWidgetRefresh() }
        safeRun("examAlerts") { ExamReminderManager.rescheduleAll(this) }
        safeRun("musicEngine") { NovaMusicEngine.addListener(novaMusicListener) }

        safeRun("localAudio") {
            if (hasAudioPermission()) {
                loadLocalSongsIntoUnifiedList(forceShow = false)
            }
            applyMusicFilter("ALL")
        }

        if (!prefs.termsAccepted) {
            safeRun("terms") { showTermsDialog(mandatory = true) }
        }

        safeRun("widgetIntent") { handleWidgetLaunchIntent(intent) }
        safeRun("weather") { fetchAndDisplayWeather() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (uiInitialized) {
            safeRun("newIntent") { handleWidgetLaunchIntent(intent) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!uiInitialized) return
        safeRun("syncUiState") { syncUiState() }
        refreshWidgetsAsync()
        if (NovaMusicEngine.isPlaying && fullPlayerOverlay.visibility == View.VISIBLE) {
            mainHandler.removeCallbacks(musicSeekTicker)
            mainHandler.post(musicSeekTicker)
        }
    }

    override fun onPause() {
        mainHandler.removeCallbacks(musicSeekTicker)
        super.onPause()
    }

    override fun onDestroy() {
        if (uiInitialized) {
            NovaMusicEngine.removeListener(novaMusicListener)
        }
        mainHandler.removeCallbacksAndMessages(null)
        if (::weatherManager.isInitialized) {
            weatherManager.shutdown()
        }
        super.onDestroy()
    }

    private fun refreshWidgetsAsync() {
        val appCtx = applicationContext
        Thread {
            try {
                WidgetRefreshHelper.refreshAllWidgets(appCtx)
            } catch (_: Throwable) {
            }
        }.start()
    }

    private fun bindViews() {
        ivAppCosmicBg = findViewById(R.id.ivAppCosmicBg)
        topBarNormal = findViewById(R.id.topBarNormal)
        tvTopTitle = findViewById(R.id.tvTopTitle)
        tvTopModeBadge = findViewById(R.id.tvTopModeBadge)
        tvTopStatusBadge = findViewById(R.id.tvTopStatusBadge)

        tabHome = findViewById(R.id.tabHome)
        tabWidgets = findViewById(R.id.tabWidgets)
        tabMusic = findViewById(R.id.tabMusic)
        tabStudy = findViewById(R.id.tabStudy)
        tabSettings = findViewById(R.id.tabSettings)

        ivNavHome = findViewById(R.id.ivNavHome)
        ivNavWidgets = findViewById(R.id.ivNavWidgets)
        ivNavMusic = findViewById(R.id.ivNavMusic)
        ivNavStudy = findViewById(R.id.ivNavStudy)
        ivNavSettings = findViewById(R.id.ivNavSettings)
        tvNavHome = findViewById(R.id.tvNavHome)
        tvNavWidgets = findViewById(R.id.tvNavWidgets)
        tvNavStudy = findViewById(R.id.tvNavStudy)
        tvNavSettings = findViewById(R.id.tvNavSettings)

        sidebarBackdrop = findViewById(R.id.sidebarBackdrop)
        sidebarPanel = findViewById(R.id.sidebarPanel)
        ivSideDevPhoto = findViewById(R.id.ivSideDevPhoto)
        tvSideDevName = findViewById(R.id.tvSideDevName)
        tvSideDevHandle = findViewById(R.id.tvSideDevHandle)
        tvSideDevBio = findViewById(R.id.tvSideDevBio)
        tvSideModeBadge = findViewById(R.id.tvSideModeBadge)
        btnSideSwitchMode = findViewById(R.id.btnSideSwitchMode)

        ivHomeHeroBanner = findViewById(R.id.ivHomeHeroBanner)
        tvHomeWelcomeName = findViewById(R.id.tvHomeWelcomeName)
        tvHomeQuote = findViewById(R.id.tvHomeQuote)
        btnStartStop = findViewById(R.id.btnStartStop)
        tvHomeStatus = findViewById(R.id.tvHomeStatus)
        tvTileLikedCount = findViewById(R.id.tvTileLikedCount)
        tvTileLocalCount = findViewById(R.id.tvTileLocalCount)
        ivHomeWeatherBg = findViewById(R.id.ivHomeWeatherBg)
        homeWeatherIcon = findViewById(R.id.homeWeatherIcon)
        tvHomeTemp = findViewById(R.id.tvHomeTemp)
        tvHomeCity = findViewById(R.id.tvHomeCity)
        tvHomeWeatherSub = findViewById(R.id.tvHomeWeatherSub)
        tvHomeExamTitle = findViewById(R.id.tvHomeExamTitle)
        tvHomeExamDate = findViewById(R.id.tvHomeExamDate)
        ivHomeCountdownRing = findViewById(R.id.ivHomeCountdownRing)
        tvHomeDaysLeft = findViewById(R.id.tvHomeDaysLeft)
        tvHomeStudyTime = findViewById(R.id.tvHomeStudyTime)
        tvHomeStudyBreakdown = findViewById(R.id.tvHomeStudyBreakdown)
        pbHomeStudy = findViewById(R.id.pbHomeStudy)
        homeRecentCarousel = findViewById(R.id.homeRecentCarousel)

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

        miniPlayerBar = findViewById(R.id.miniPlayerBar)
        ivMiniArt = findViewById(R.id.ivMiniArt)
        tvMiniTitle = findViewById(R.id.tvMiniTitle)
        tvMiniArtist = findViewById(R.id.tvMiniArtist)
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause)

        fullPlayerOverlay = findViewById(R.id.fullPlayerOverlay)
        fullPlayerCard = findViewById(R.id.fullPlayerCard)
        tvFullPlayerBadge = findViewById(R.id.tvFullPlayerBadge)
        btnFullPlayerLike = findViewById(R.id.btnFullPlayerLike)
        ivFullPlayerArt = findViewById(R.id.ivFullPlayerArt)
        tvFullPlayerTitle = findViewById(R.id.tvFullPlayerTitle)
        tvFullPlayerArtist = findViewById(R.id.tvFullPlayerArtist)
        seekFullMusic = findViewById(R.id.seekFullMusic)
        tvFullElapsed = findViewById(R.id.tvFullElapsed)
        tvFullTotal = findViewById(R.id.tvFullTotal)
        btnFullShuffle = findViewById(R.id.btnFullShuffle)
        btnFullPlayPause = findViewById(R.id.btnFullPlayPause)
        btnFullRepeat = findViewById(R.id.btnFullRepeat)
        btnFullAutoNext = findViewById(R.id.btnFullAutoNext)

        tvStudyLastPdfTitle = findViewById(R.id.tvStudyLastPdfTitle)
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

        tvPermStatus = findViewById(R.id.tvPermStatus)
        switchAutoBoot = findViewById(R.id.switchAutoBoot)
        etManualCity = findViewById(R.id.etManualCity)
        ivSettingsDevPhoto = findViewById(R.id.ivSettingsDevPhoto)
        etDevName = findViewById(R.id.etDevName)
        etDevHandle = findViewById(R.id.etDevHandle)
        etDevBio = findViewById(R.id.etDevBio)
        tvFooterWatermark = findViewById(R.id.tvFooterWatermark)
    }

    // ================= 90HZ SMOOTH SCROLL & FLUSH ROUNDED CORNERS =================

    private class NeonBorderDrawable(
        private val radiusPx: Float,
        private val strokePx: Float,
        private val startColor: Int,
        private val endColor: Int
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val half = strokePx / 2f
            paint.shader = LinearGradient(
                b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                startColor, endColor, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(
                RectF(b.left + half, b.top + half, b.right - half, b.bottom - half),
                radiusPx, radiusPx, paint
            )
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            paint.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Clips any card (photo + scrim + content) to exact smooth circular corners with ZERO border gap
     */
    private fun applyFlushRoundedCard(
        view: View,
        cornerDp: Int = 16,
        startColor: Int = Color.parseColor("#AA38BDF8"),
        endColor: Int = Color.parseColor("#BBFBBF24"),
        strokeDp: Float = 1.5f,
        zeroPadding: Boolean = true
    ) {
        val radiusPx = dp(cornerDp).toFloat()
        if (zeroPadding) view.setPadding(0, 0, 0, 0)
        view.background = GradientDrawable().apply {
            cornerRadius = radiusPx
            setColor(Color.parseColor("#CC061124"))
        }
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
            }
        }
        view.clipToOutline = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.foreground = NeonBorderDrawable(
                radiusPx = radiusPx,
                strokePx = (strokeDp * resources.displayMetrics.density).coerceAtLeast(2f),
                startColor = startColor,
                endColor = endColor
            )
        }
    }

    private fun clipViewRounded(view: View, cornerDp: Int) {
        val r = dp(cornerDp).toFloat()
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, r)
            }
        }
        view.clipToOutline = true
    }

    private fun optimizeScrollPerformance() {
        ivAppCosmicBg.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        val scrolls = listOf(tabHome, tabWidgets, tabMusic, tabStudy, tabSettings)
        for (v in scrolls) {
            if (v is ScrollView) {
                v.isSmoothScrollingEnabled = true
                v.overScrollMode = View.OVER_SCROLL_NEVER
            }
        }
    }

    private fun applyFlushHomeCards() {
        (ivHomeHeroBanner.parent as? View)?.let { applyFlushRoundedCard(it, cornerDp = 16) }
        (ivHomeWeatherBg.parent as? View)?.let { applyFlushRoundedCard(it, cornerDp = 16) }
        (ivFullPlayerArt.parent as? View)?.let { applyFlushRoundedCard(it, cornerDp = 20) }
    }

    // ================= MOCKUP-EXACT NOVAMUSIC UI (RED BOX REMOVED) =================

    private fun buildMockupNovaMusicUi() {
        val scrollParent = tabMusic as? ViewGroup ?: return
        scrollParent.removeAllViews()

        musicRootLinear = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(14), dp(14), dp(22))
        }

        // 1. Sleek Top Header (Hamburger + NovaMusic Logo + Search + API)
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52))
        }

        val btnMenu = makeCircleGlassBtn("☰", Color.WHITE, 17f) { openSidebar() }

        val logoBox = TextView(this).apply {
            text = "♫"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(10) }
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        val brandSpan = SpannableString("NovaMusic").apply {
            setSpan(ForegroundColorSpan(Color.WHITE), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(Color.parseColor("#38BDF8")), 4, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val tvBrand = TextView(this).apply {
            text = brandSpan
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        val tvSub = TextView(this).apply {
            text = "Listen • Explore • Feel The Vibe"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
        }
        titleCol.addView(tvBrand)
        titleCol.addView(tvSub)

        val btnSearchCircle = makeCircleGlassBtn("⌕", Color.WHITE, 20f) {
            etMusicSearch.requestFocus()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        }

        val btnApiCircle = makeCircleGlassBtn("API", Color.parseColor("#FDE047"), 11f) {
            showCustomMusicApiDialog()
        }

        headerRow.addView(btnMenu)
        headerRow.addView(logoBox)
        headerRow.addView(titleCol)
        headerRow.addView(btnSearchCircle)
        headerRow.addView(btnApiCircle)
        musicRootLinear.addView(headerRow)

        // 2. Hero Banner ("Music Makes Life Better" — Flush Rounded Artwork, ZERO Gap)
        val heroCard = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(148)).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                if (NovaMusicEngine.currentTrack != null) {
                    openFullPlayerOverlay()
                } else {
                    applyMusicFilter("VIBE")
                }
            }
        }
        applyFlushRoundedCard(heroCard, cornerDp = 18)

        ivMusicHeroBanner = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        val heroScrim = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E6040C1E"), Color.parseColor("#99040C1E"), Color.parseColor("#18040C1E"))
            )
        }

        val heroTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(20), dp(14), dp(120), dp(18))
        }

        val tvQuote = TextView(this).apply {
            text = "Music\nMakes Life\nBetter"
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            setLineSpacing(dp(2).toFloat(), 1.0f)
            setShadowLayer(10f, 0f, 3f, Color.parseColor("#CC000000"))
        }
        val quoteLine = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(2)).apply { topMargin = dp(6) }
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"), Color.TRANSPARENT)
            )
        }
        heroTextCol.addView(tvQuote)
        heroTextCol.addView(quoteLine)

        // Subtle 4 dots indicator at bottom center matching mockup
        val dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(10) }
        }
        for (i in 0..3) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(if (i == 0) dp(14) else dp(5), dp(5)).apply {
                    marginEnd = dp(4)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(4).toFloat()
                    setColor(Color.parseColor(if (i == 0) "#38BDF8" else "#77CBD5E1"))
                }
            }
            dotsRow.addView(dot)
        }

        heroCard.addView(ivMusicHeroBanner)
        heroCard.addView(heroScrim)
        heroCard.addView(heroTextCol)
        heroCard.addView(dotsRow)
        musicRootLinear.addView(heroCard)

        // 3. Pill Search Bar (Full Rounded + Glowing Cyan Circle Arrow Button)
        val searchPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#CC071428"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(dp(14), dp(4), dp(5), dp(4))
        }

        val searchIcon = TextView(this).apply {
            text = "⌕"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 20f
        }
        etMusicSearch = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(8)
            }
            background = null
            hint = "Search songs, artists or playlists..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        btnMusicSearchClear = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 19f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            visibility = View.GONE
        }
        val btnSearchGo = TextView(this).apply {
            text = "›"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(1), Color.parseColor("#BAE6FD"))
            }
            setOnClickListener { executeOnlineMusicSearch(etMusicSearch.text.toString()) }
        }

        searchPill.addView(searchIcon)
        searchPill.addView(etMusicSearch)
        searchPill.addView(btnMusicSearchClear)
        searchPill.addView(btnSearchGo)
        musicRootLinear.addView(searchPill)

        // 4. Filter Chips Row (All • Liked • Offline • Local • Vibe Mix)
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val chips = listOf(
            "ALL" to "❖ All",
            "LIKED" to "♥ Liked",
            "OFFLINE" to "↓ Offline",
            "LOCAL" to "♪ Local",
            "VIBE" to "✦ Vibe Mix"
        )
        musicFilterChips.clear()
        for ((key, label) in chips) {
            val chip = TextView(this).apply {
                text = label
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener { applyMusicFilter(key) }
            }
            musicFilterChips[key] = chip
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        musicRootLinear.addView(chipScroll)

        // 5. "Your Songs" Section (Red 4-icon stat box completely removed!)
        val songsHeader = makeSectionHeader("Your Songs", "See All →") {
            applyMusicFilter("ALL")
        }
        tvMusicListHeading = songsHeader.first
        tvMusicStatus = songsHeader.second
        musicRootLinear.addView(songsHeader.third)

        musicListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        musicRootLinear.addView(musicListContainer)

        // 6. "Quick Mixes & Offline" Horizontal Flush Cards
        val mixesHeader = makeSectionHeader("Quick Mixes & Offline", "See All →") {
            applyMusicFilter("OFFLINE")
        }
        musicRootLinear.addView(mixesHeader.third)

        val mixScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        musicRecentCarousel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        mixScroll.addView(musicRecentCarousel)
        musicRootLinear.addView(mixScroll)

        // 7. "Your Phone Music" Compact Glass Footer Card
        val phoneHeader = makeSectionHeader("♪  Your Phone Music", "Rescan →") {
            loadLocalSongsIntoUnifiedList(forceShow = true)
        }
        musicRootLinear.addView(phoneHeader.third)

        val phoneCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#BA071326"))
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener { loadLocalSongsIntoUnifiedList(forceShow = true) }
        }
        val phoneIc = TextView(this).apply {
            text = "♫"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 18f
            setPadding(0, 0, dp(10), 0)
        }
        tvPhoneMusicBanner = TextView(this).apply {
            text = "No local audio files found. Tap to scan or search online."
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        phoneCard.addView(phoneIc)
        phoneCard.addView(tvPhoneMusicBanner)
        musicRootLinear.addView(phoneCard)

        scrollParent.addView(musicRootLinear)
        updateMusicFilterChipStyles()
    }

    private fun makeCircleGlassBtn(label: String, textColor: Int, sizeSp: Float, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = sizeSp
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC08152C"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeSectionHeader(
        titleText: String,
        actionText: String,
        onAction: () -> Unit
    ): Triple<TextView, TextView, LinearLayout> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val bar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(4), dp(18)).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#38BDF8"))
            }
        }
        val tvTitle = TextView(this).apply {
            text = titleText
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvAction = TextView(this).apply {
            text = actionText
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(4), dp(2), dp(4))
            setOnClickListener { onAction() }
        }
        row.addView(bar)
        row.addView(tvTitle)
        row.addView(tvAction)
        return Triple(tvTitle, tvAction, row)
    }

    /**
     * Upgrades the floating Mini-Player to match the mockup (flush art + expand + prev + play + next)
     */
    private fun enhanceMiniPlayerBar() {
        clipViewRounded(ivMiniArt, 10)
        miniPlayerBar.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#E6071326"))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            miniPlayerBar.foreground = NeonBorderDrawable(
                radiusPx = dp(18).toFloat(),
                strokePx = (1.5f * resources.displayMetrics.density).coerceAtLeast(2f),
                startColor = Color.parseColor("#AA38BDF8"),
                endColor = Color.parseColor("#CCFBBF24")
            )
        }

        val playIdx = miniPlayerBar.indexOfChild(btnMiniPlayPause)
        if (playIdx > 0 && miniPlayerBar.findViewWithTag<View>("mini_expand_btn") == null) {
            val btnExpand = TextView(this).apply {
                tag = "mini_expand_btn"
                text = "⌃"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 17f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#331E3A5F"))
                }
                setOnClickListener { openFullPlayerOverlay() }
            }
            val btnPrev = ImageView(this).apply {
                tag = "mini_prev_btn"
                setImageResource(android.R.drawable.ic_media_previous)
                setColorFilter(Color.WHITE)
                setPadding(dp(5), dp(5), dp(5), dp(5))
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }
                setOnClickListener { NovaMusicEngine.playPrevious(this@MainActivity) }
            }
            miniPlayerBar.addView(btnExpand, playIdx)
            miniPlayerBar.addView(btnPrev, playIdx + 1)
        }
    }

    private fun applyTopSafeSpacing() {
        val topBarBaseH = dp(64)
        val musicBaseTop = musicRootLinear.paddingTop
        val sideBaseTop = sidebarPanel.paddingTop
        val fullBaseTop = fullPlayerCard.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(topBarNormal) { _, insets ->
            val st = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            if (st > 0) {
                topBarNormal.layoutParams = topBarNormal.layoutParams.apply { height = topBarBaseH + st }
                topBarNormal.setPadding(topBarNormal.paddingLeft, dp(4) + st, topBarNormal.paddingRight, topBarNormal.paddingBottom)
                musicRootLinear.setPadding(musicRootLinear.paddingLeft, musicBaseTop + st, musicRootLinear.paddingRight, musicRootLinear.paddingBottom)
                sidebarPanel.setPadding(sidebarPanel.paddingLeft, sideBaseTop + st, sidebarPanel.paddingRight, sidebarPanel.paddingBottom)
                fullPlayerCard.setPadding(fullPlayerCard.paddingLeft, fullBaseTop + st, fullPlayerCard.paddingRight, fullPlayerCard.paddingBottom)
            }
            insets
        }
    }

    private fun fixNeonSwitchTints() {
        val switches = listOf(
            switchSmartGlow, switchAutoShrink, switchGhostMode,
            switchNightShield, switchShowAnime, switchShowTime,
            switchKeepAwake, switchAutoBoot
        )
        for (sw in switches) {
            sw.trackTintList = null
            sw.thumbTintList = null
        }
    }

    // ================= FIXED SETTINGS PERMISSIONS UI (VERTICAL FULL-WIDTH) =================

    private fun openOverlayPermission() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
        }
    }

    private fun openAccessibilityPermission() {
        Toast.makeText(this, "Enable 'NovaPulse Instant Circle Search' in Installed Apps", Toast.LENGTH_LONG).show()
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun requestLocationPermission() {
        locationLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun openNotificationListenerPermission() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun requestAudioPermission() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermLauncher.launch(perm)
    }

    private fun setupModernPermissionRows() {
        val parent = tvPermStatus.parent as? LinearLayout ?: return
        if (parent.findViewWithTag<View>("modern_perm_rows") != null) return

        // CRITICAL FIX: Force parent card to VERTICAL so rows never stack horizontally off-screen!
        parent.orientation = LinearLayout.VERTICAL
        parent.gravity = Gravity.START

        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child is Button) {
                child.visibility = View.GONE
            }
        }

        tvPermStatus.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        }
        tvPermStatus.gravity = Gravity.START

        val insertIndex = (parent.indexOfChild(tvPermStatus) + 1).coerceIn(1, parent.childCount)

        // Ensure a crisp card heading exists above tvPermStatus
        if (parent.indexOfChild(tvPermStatus) == 0) {
            val heading = TextView(this).apply {
                text = "Permissions & Anti-Kill Engine"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
            }
            parent.addView(heading, 0)
        }

        val rowsContainer = LinearLayout(this).apply {
            tag = "modern_perm_rows"
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        }

        val specs: List<Pair<Triple<String, String, String>, () -> Unit>> = listOf(
            Triple("overlay", "Display Over Apps", "Floating pill, night shield & control drawer") to { openOverlayPermission() },
            Triple("circle", "Instant Circle Search", "Zero-popup scan outside PDF reader") to { openAccessibilityPermission() },
            Triple("usage", "Usage Access Tracker", "Auto-track study apps & Our Vibes widget") to { openUsageAccessSettings() },
            Triple("location", "GPS Weather Location", "Live local weather sync (Auto-IP fallback)") to { requestLocationPermission() },
            Triple("media", "Music Controls Sync", "Control external players from floating pill") to { openNotificationListenerPermission() },
            Triple("audio", "Phone Music Library", "Load local MP3 & audio files in NovaMusic") to { requestAudioPermission() },
            Triple("battery", "Anti-Kill Battery Mode", "Unrestricted background for pill & widgets") to { requestIgnoreBatteryOptimization() }
        )

        for ((meta, onClickAction) in specs) {
            val (key, title, subtitle) = meta
            val rowBg = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#99071429"))
                setStroke(dp(1), Color.parseColor("#3B38BDF8"))
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rowBg
                setPadding(dp(12), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(7) }
                setOnClickListener { onClickAction() }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
            }
            val tvT = TextView(this).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 12.8f
                setTypeface(null, Typeface.BOLD)
            }
            val tvS = TextView(this).apply {
                text = subtitle
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10.5f
                setPadding(0, dp(1), 0, 0)
            }
            textCol.addView(tvT)
            textCol.addView(tvS)

            val pillBadge = TextView(this).apply {
                text = "ENABLE"
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(5), dp(10), dp(5))
            }
            permStatusBadges[key] = pillBadge

            row.addView(textCol)
            row.addView(pillBadge)
            rowsContainer.addView(row)
        }

        val finalIdx = (parent.indexOfChild(tvPermStatus) + 1).coerceIn(1, parent.childCount)
        parent.addView(rowsContainer, finalIdx)
    }

    private fun updatePermissionBadge(key: String, granted: Boolean, softOptionalLabel: String? = null) {
        val badge = permStatusBadges[key] ?: return
        val bg = GradientDrawable().apply { cornerRadius = dp(20).toFloat() }
        if (granted) {
            bg.setColor(Color.parseColor("#143B2E"))
            bg.setStroke(dp(1), Color.parseColor("#22C55E"))
            badge.setTextColor(Color.parseColor("#4ADE80"))
            badge.text = "ACTIVE ✓"
        } else if (softOptionalLabel != null) {
            bg.setColor(Color.parseColor("#112945"))
            bg.setStroke(dp(1), Color.parseColor("#38BDF8"))
            badge.setTextColor(Color.parseColor("#7DD3FC"))
            badge.text = softOptionalLabel
        } else {
            bg.setColor(Color.parseColor("#3B2408"))
            bg.setStroke(dp(1), Color.parseColor("#F59E0B"))
            badge.setTextColor(Color.parseColor("#FDE047"))
            badge.text = "ENABLE"
        }
        badge.background = bg
    }

    private fun applyStylishFonts() {
        val displayTf = CyberWidgetRenderer.loadSafeFont(this, "font_display", Typeface.create("sans-serif-condensed", Typeface.BOLD))
        tvTopTitle.typeface = displayTf
        tvHomeWelcomeName.typeface = displayTf
        tvHomeTemp.typeface = displayTf
        tvHomeDaysLeft.typeface = displayTf
        tvFullPlayerTitle.typeface = displayTf
    }

    private fun loadAppArtwork() {
        // Optimized RGB_565 background texture for butter-smooth 90Hz scrolling
        loadArtSafe(ivAppCosmicBg, prefs.bgAppPhotoUri, R.drawable.bg_app_cosmic, 540, 1080, rgb565 = true)
        loadArtSafe(ivHomeHeroBanner, prefs.heroBannerPhotoUri, R.drawable.img_hero_banner, 800, 450)
        loadArtSafe(ivHomeWeatherBg, prefs.weatherCardPhotoUri, R.drawable.img_weather_card_bg, 520, 520)
        loadArtSafe(ivMusicHeroBanner, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 760, 420)
        loadArtSafe(ivFullPlayerArt, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 600, 600)
        loadArtSafe(ivMiniArt, prefs.defaultMusicCoverUri, R.drawable.img_music_cover_default, 140, 140)
    }

    private fun resolveTrackArtSource(track: NovaTrack?): Any? {
        if (track != null) {
            val cachedPath = NovaMusicEngine.getCachedArtPath(this, track)
            if (!cachedPath.isNullOrBlank()) return File(cachedPath)
            if (!track.artworkUrl.isNullOrBlank()) return track.artworkUrl
        }
        val custom = prefs.defaultMusicCoverUri
        return if (!custom.isNullOrBlank()) Uri.parse(custom) else null
    }

    private fun loadArtSafe(
        target: ImageView,
        sourceObj: Any?,
        fallbackDrawableRes: Int,
        reqW: Int,
        reqH: Int,
        rgb565: Boolean = false
    ) {
        try {
            val actualSource: Any = when (sourceObj) {
                is String -> if (sourceObj.isNotBlank()) Uri.parse(sourceObj) else fallbackDrawableRes
                is File -> if (sourceObj.exists()) sourceObj else fallbackDrawableRes
                is Uri -> sourceObj
                else -> fallbackDrawableRes
            }
            var req = Glide.with(this)
                .load(actualSource)
                .override(reqW, reqH)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .centerCrop()
                .error(fallbackDrawableRes)

            if (rgb565) {
                req = req.format(DecodeFormat.PREFER_RGB_565)
            }
            req.into(target)
        } catch (_: Throwable) {
            try {
                target.setImageResource(fallbackDrawableRes)
            } catch (_: Throwable) {
            }
        }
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
            WidgetEntry("3D Cyber HUD Clock & Weather", "4×2", "60-tick luxury ring clock, textured weather & star pill", ClockWeatherWidgetProvider::class.java),
            WidgetEntry("Royal Signature Name Banner", "4×1", "Golden crown + stylish cursive name banner", SignatureNameWidgetProvider::class.java),
            WidgetEntry("Neon Analog Watch", "2×2", "Zero-lag live analog dial with glowing hands", AnalogWatchWidgetProvider::class.java),
            WidgetEntry("3D Cyber Music Bar", "4×2", "Playback controls + vinyl ring & waveform", MusicBarWidgetProvider::class.java),
            WidgetEntry("Exam Countdown Card", "4×1", "3D metallic circular days ring + progress bar", BoardCountdownWidgetProvider::class.java),
            WidgetEntry("Study Focus Tracker", "4×1", "Tracked study apps + PDF time + Pill toggle", StudyFocusWidgetProvider::class.java),
            WidgetEntry("Our Vibes Social Card", "2×2", "Cute editable chat & reels tracker", SocialVibesWidgetProvider::class.java),
            WidgetEntry("My Quick Notes", "2×2", "Sticky 3D neon glass note card", QuickNotesWidgetProvider::class.java),
            WidgetEntry("Neon Photo Frame", "2×2", "Flush rounded glowing personal photo widget", PhotoFrameWidgetProvider::class.java),
            WidgetEntry("Google Glass Search Bar", "4×1", "Direct Search, Voice & Google Lens bar", GoogleSearchWidgetProvider::class.java)
        )

        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_glass_card)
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
        findViewById<View>(R.id.navHome)?.setOnClickListener { switchTab(0) }
        findViewById<View>(R.id.navWidgets)?.setOnClickListener { switchTab(1) }
        findViewById<View>(R.id.navMusic)?.setOnClickListener { switchTab(2) }
        findViewById<View>(R.id.navStudy)?.setOnClickListener { switchTab(3) }
        findViewById<View>(R.id.navSettings)?.setOnClickListener { switchTab(4) }

        findViewById<View>(R.id.btnOpenSidebar)?.setOnClickListener { openSidebar() }
        sidebarBackdrop.setOnClickListener { closeSidebar() }
        sidebarPanel.setOnClickListener { }

        btnSideSwitchMode.setOnClickListener {
            val nextMode = if (prefs.appMode == PrefsManager.MODE_MEDICAL) PrefsManager.MODE_BOARD else PrefsManager.MODE_MEDICAL
            applyAppMode(nextMode)
            closeSidebar()
        }

        findViewById<View>(R.id.btnSideOpenPdf)?.setOnClickListener {
            closeSidebar()
            launchPdfReader(resumeLast = false)
        }

        findViewById<View>(R.id.btnModeExam)?.setOnClickListener {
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

        findViewById<View>(R.id.btnModeNight)?.setOnClickListener {
            prefs.nightShieldEnabled = true
            prefs.ghostModeEnabled = true
            prefs.keepScreenAwake = true
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Night Reading preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeMusic)?.setOnClickListener {
            prefs.showAnime = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Music Chill preset applied", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSideWeather)?.setOnClickListener {
            closeSidebar()
            showDetailedWeatherDialog()
        }
        findViewById<View>(R.id.btnSideTerms)?.setOnClickListener {
            closeSidebar()
            showTermsDialog(mandatory = false)
        }
        findViewById<View>(R.id.btnSideAbout)?.setOnClickListener {
            closeSidebar()
            showAboutDeveloperDialog()
        }
    }

    private fun switchTab(index: Int) {
        currentTab = index
        topBarNormal.visibility = if (index == 2) View.GONE else View.VISIBLE

        tabHome.visibility = if (index == 0) View.VISIBLE else View.GONE
        tabWidgets.visibility = if (index == 1) View.VISIBLE else View.GONE
        tabMusic.visibility = if (index == 2) View.VISIBLE else View.GONE
        tabStudy.visibility = if (index == 3) View.VISIBLE else View.GONE
        tabSettings.visibility = if (index == 4) View.VISIBLE else View.GONE

        val activeColor = Color.parseColor("#38BDF8")
        val goldColor = Color.parseColor("#FDE047")
        val idleColor = Color.parseColor("#94A3B8")

        ivNavHome.setColorFilter(if (index == 0) activeColor else idleColor)
        tvNavHome.setTextColor(if (index == 0) activeColor else idleColor)
        ivNavWidgets.setColorFilter(if (index == 1) activeColor else idleColor)
        tvNavWidgets.setTextColor(if (index == 1) activeColor else idleColor)
        ivNavMusic.setColorFilter(if (index == 2) goldColor else activeColor)
        ivNavStudy.setColorFilter(if (index == 3) activeColor else idleColor)
        tvNavStudy.setTextColor(if (index == 3) activeColor else idleColor)
        ivNavSettings.setColorFilter(if (index == 4) activeColor else idleColor)
        tvNavSettings.setTextColor(if (index == 4) activeColor else idleColor)

        tvTopTitle.text = when (index) {
            0 -> "NovaPulse"
            1 -> "Widgets & Style"
            3 -> "Study Hub"
            4 -> "Settings"
            else -> "NovaMusic"
        }

        if (index == 2) {
            if (localSongsCache.isEmpty() && hasAudioPermission()) {
                loadLocalSongsIntoUnifiedList(forceShow = false)
            }
            refreshMusicStatsAndCarousels(force = false)
        }
        updateMiniPlayerVisibility()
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
                    fullPlayerOverlay.visibility == View.VISIBLE -> closeFullPlayerOverlay()
                    sidebarBackdrop.visibility == View.VISIBLE -> closeSidebar()
                    currentTab != 0 -> switchTab(0)
                    else -> finish()
                }
            }
        })
    }

    // ================= HOME & WIDGETS LISTENERS =================

    private fun setupHomeAndWidgetsListeners() {
        findViewById<View>(R.id.tileQuickNotes)?.setOnClickListener {
            switchTab(1)
            etQuickNote.requestFocus()
        }
        findViewById<View>(R.id.tileQuickPdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.tileQuickLiked)?.setOnClickListener {
            switchTab(2)
            applyMusicFilter("LIKED")
        }
        findViewById<View>(R.id.tileQuickLibrary)?.setOnClickListener {
            switchTab(2)
            applyMusicFilter("ALL")
        }
        findViewById<View>(R.id.btnHomeSeeAllMusic)?.setOnClickListener { switchTab(2) }

        findViewById<View>(R.id.cardHomePdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }
        findViewById<View>(R.id.btnHomeOpenPdf)?.setOnClickListener { launchPdfReader(resumeLast = false) }
        findViewById<View>(R.id.cardHomeWeather)?.setOnClickListener { showDetailedWeatherDialog() }
        findViewById<View>(R.id.cardHomeCountdown)?.setOnClickListener { switchTab(3) }

        btnStartStop.setOnClickListener {
            if (!prefs.termsAccepted) {
                showTermsDialog(mandatory = true)
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Enable 'Display Over Apps' first", Toast.LENGTH_SHORT).show()
                switchTab(4)
                openOverlayPermission()
                return@setOnClickListener
            }
            if (OverlayService.isRunning) {
                prefs.overlayWasRunning = false
                stopService(Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse overlay stopped", Toast.LENGTH_SHORT).show()
            } else {
                prefs.overlayWasRunning = true
                ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
                Toast.makeText(this, "NovaPulse overlay active", Toast.LENGTH_SHORT).show()
            }
            btnStartStop.postDelayed({
                if (uiInitialized) {
                    syncUiState()
                    refreshWidgetsAsync()
                }
            }, 250L)
        }

        btnThemeBlueGold.setOnClickListener { setWidgetTheme(PrefsManager.THEME_BLUE_GOLD) }
        btnThemeEmerald.setOnClickListener { setWidgetTheme(PrefsManager.THEME_EMERALD_CYAN) }
        btnThemeRose.setOnClickListener { setWidgetTheme(PrefsManager.THEME_ROSE_VIOLET) }

        findViewById<View>(R.id.btnSaveSignature)?.setOnClickListener {
            prefs.signatureName = etSigName.text.toString()
            prefs.signatureTagline = etSigTagline.text.toString()
            refreshWidgetsAsync()
            Toast.makeText(this, "Royal Signature Banner updated", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSaveQuickNote)?.setOnClickListener {
            prefs.quickNoteText = etQuickNote.text.toString()
            refreshWidgetsAsync()
            Toast.makeText(this, "Quick Note widget updated", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnPickWidgetPhoto)?.setOnClickListener {
            pickingMode = "widget_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnClearWidgetPhoto)?.setOnClickListener {
            prefs.photoWidgetUri = null
            refreshWidgetsAsync()
            Toast.makeText(this, "Photo Frame reset", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSaveSocialLabels)?.setOnClickListener {
            prefs.socialChatLabel = etSocialChatLabel.text.toString().trim().ifEmpty { "Our Chats" }
            prefs.socialReelsLabel = etSocialReelsLabel.text.toString().trim().ifEmpty { "Reels Vibes" }
            refreshWidgetsAsync()
            Toast.makeText(this, "Our Vibes widget labels saved", Toast.LENGTH_SHORT).show()
        }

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

        findViewById<View>(R.id.btnPickStudyGif)?.setOnClickListener {
            pickingMode = "study_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnPickMusicGif)?.setOnClickListener {
            pickingMode = "music_gif"
            mediaPicker.launch(arrayOf("image/gif", "image/webp", "image/png"))
        }
        findViewById<View>(R.id.btnResetGif)?.setOnClickListener {
            prefs.studyGifUri = null
            prefs.musicGifUri = null
            notifyOverlayRefresh()
            Toast.makeText(this, "Built-in Anime companion restored", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= MOCKUP NOVAMUSIC, MINI-PLAYER & FULL PLAYER =================

    private fun setupMusicAndPlayerListeners() {
        etMusicSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val empty = s.isNullOrBlank()
                btnMusicSearchClear.visibility = if (empty) View.GONE else View.VISIBLE
                if (empty && activeMusicFilter == "ONLINE") {
                    applyMusicFilter("ALL")
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etMusicSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                executeOnlineMusicSearch(etMusicSearch.text.toString())
                true
            } else false
        }

        btnMusicSearchClear.setOnClickListener {
            etMusicSearch.setText("")
            applyMusicFilter("ALL")
        }

        miniPlayerBar.setOnClickListener { openFullPlayerOverlay() }
        btnMiniPlayPause.setOnClickListener { NovaMusicEngine.togglePlayPause(this) }
        findViewById<View>(R.id.btnMiniNext)?.setOnClickListener { NovaMusicEngine.playNext(this) }

        findViewById<View>(R.id.btnFullPlayerClose)?.setOnClickListener { closeFullPlayerOverlay() }
        btnFullPlayerLike.setOnClickListener {
            val t = NovaMusicEngine.currentTrack ?: return@setOnClickListener
            val liked = prefs.toggleLikedTrack(t)
            btnFullPlayerLike.text = if (liked) "♥" else "♡"
            refreshMusicStatsAndCarousels(force = true)
            Toast.makeText(this, if (liked) "Added to Liked Songs" else "Removed from Liked", Toast.LENGTH_SHORT).show()
        }
        seekFullMusic.setOnSeekBarChangeListener(createMusicSeekListener())
        btnFullShuffle.setOnClickListener {
            NovaMusicEngine.shuffleEnabled = !NovaMusicEngine.shuffleEnabled
            syncShuffleRepeatUi()
        }
        findViewById<View>(R.id.btnFullPrev)?.setOnClickListener { NovaMusicEngine.playPrevious(this) }
        btnFullPlayPause.setOnClickListener { NovaMusicEngine.togglePlayPause(this) }
        findViewById<View>(R.id.btnFullNext)?.setOnClickListener { NovaMusicEngine.playNext(this) }
        btnFullRepeat.setOnClickListener {
            NovaMusicEngine.repeatOneEnabled = !NovaMusicEngine.repeatOneEnabled
            syncShuffleRepeatUi()
        }
        btnFullAutoNext.setOnClickListener { toggleAutoNextSimilar() }
        findViewById<View>(R.id.btnFullStopKill)?.setOnClickListener {
            NovaMusicEngine.stopAndRelease(this)
            closeFullPlayerOverlay()
            Toast.makeText(this, "Music stopped & background cleared", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateMusicFilterChipStyles() {
        for ((key, chip) in musicFilterChips) {
            val selected = activeMusicFilter == key
            val isVibe = key == "VIBE"
            val bg = GradientDrawable()
            bg.cornerRadius = dp(18).toFloat()
            when {
                selected -> {
                    bg.colors = intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
                    bg.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                    bg.setStroke(dp(1), Color.parseColor("#BAE6FD"))
                    chip.setTextColor(Color.WHITE)
                }
                isVibe -> {
                    bg.setColor(Color.parseColor("#CC1B160B"))
                    bg.setStroke(dp(1), Color.parseColor("#BBFBBF24"))
                    chip.setTextColor(Color.parseColor("#FDE047"))
                }
                else -> {
                    bg.setColor(Color.parseColor("#CC08152C"))
                    bg.setStroke(dp(1), Color.parseColor("#5538BDF8"))
                    chip.setTextColor(Color.parseColor("#CBD5E1"))
                }
            }
            chip.background = bg
        }
    }

    private fun applyMusicFilter(filterKey: String) {
        activeMusicFilter = filterKey
        updateMusicFilterChipStyles()
        when (filterKey) {
            "ALL" -> {
                val combined = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks().forEach { combined[it.id] = it }
                localSongsCache.forEach { combined[it.id] = it }
                val list = combined.values.toList()
                tvMusicListHeading.text = "Your Songs"
                tvMusicStatus.text = "${list.size} Tracks"
                renderUnifiedTrackList(list)
            }
            "LIKED" -> {
                val liked = prefs.getLikedTracks()
                tvMusicListHeading.text = "Liked Songs"
                tvMusicStatus.text = "${liked.size} Saved"
                renderUnifiedTrackList(liked)
            }
            "OFFLINE" -> {
                val offline = LinkedHashMap<String, NovaTrack>()
                prefs.getRecentTracks()
                    .filter { NovaMusicEngine.isTrackCachedOffline(this, it) }
                    .forEach { offline[it.id] = it }
                localSongsCache.forEach { offline[it.id] = it }
                val list = offline.values.toList()
                tvMusicListHeading.text = "Offline Ready Songs"
                tvMusicStatus.text = "${list.size} Ready"
                renderUnifiedTrackList(list)
            }
            "LOCAL" -> {
                loadLocalSongsIntoUnifiedList(forceShow = true)
            }
            "VIBE" -> {
                val seed = prefs.recentMusicSeed.ifBlank { "lofi chill hindi" }
                etMusicSearch.setText(seed)
                executeOnlineMusicSearch(seed)
            }
        }
    }

    private fun createMusicSeekListener(): SeekBar.OnSeekBarChangeListener {
        return object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    tvFullElapsed.text = formatMs(progress)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = true
            }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                userSeekingMusic = false
                sb?.let { NovaMusicEngine.seekTo(it.progress) }
            }
        }
    }

    private fun toggleAutoNextSimilar() {
        prefs.musicAutoNextSimilar = !prefs.musicAutoNextSimilar
        syncShuffleRepeatUi()
        val msg = if (prefs.musicAutoNextSimilar) {
            "Smart Auto-Next ON: plays similar songs matching your taste"
        } else {
            "Smart Auto-Next OFF: stops & kills background after current track"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun syncShuffleRepeatUi() {
        val cyan = Color.parseColor("#38BDF8")
        val gold = Color.parseColor("#FDE047")
        val idle = Color.parseColor("#94A3B8")

        btnFullShuffle.setTextColor(if (NovaMusicEngine.shuffleEnabled) cyan else idle)
        btnFullRepeat.setTextColor(if (NovaMusicEngine.repeatOneEnabled) gold else idle)

        val autoOn = prefs.musicAutoNextSimilar
        btnFullAutoNext.text = if (autoOn) "Smart Auto-Next: ON" else "Smart Auto-Next: OFF"
        btnFullAutoNext.setTextColor(if (autoOn) cyan else idle)
    }

    private fun executeOnlineMusicSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            applyMusicFilter("ALL")
            return
        }
        activeMusicFilter = "ONLINE"
        updateMusicFilterChipStyles()
        tvMusicListHeading.text = "Results: \"$q\""
        tvMusicStatus.text = "Searching..."

        NovaMusicEngine.searchOnlineJioSaavn(this, q) { tracks ->
            if (isFinishing || isDestroyed) return@searchOnlineJioSaavn
            if (tracks.isEmpty()) {
                tvMusicStatus.text = "No results"
                Toast.makeText(this, "No online results. Try another query or tap API.", Toast.LENGTH_LONG).show()
            } else {
                tvMusicStatus.text = "${tracks.size} Online"
            }
            renderUnifiedTrackList(tracks)
        }
    }

    private fun loadLocalSongsIntoUnifiedList(forceShow: Boolean) {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            if (forceShow && currentTab == 2) {
                audioPermLauncher.launch(perm)
            }
            return
        }

        NovaMusicEngine.loadLocalSongs(this) { songs ->
            if (isFinishing || isDestroyed) return@loadLocalSongs
            localSongsCache = songs
            tvTileLocalCount.text = "${songs.size} Songs"
            tvPhoneMusicBanner.text = if (songs.isEmpty()) {
                "No local audio files found. Tap to scan or search online."
            } else {
                "${songs.size} local songs ready on your phone • Tap to open"
            }
            if (forceShow || activeMusicFilter == "LOCAL") {
                activeMusicFilter = "LOCAL"
                updateMusicFilterChipStyles()
                tvMusicListHeading.text = "Phone Music"
                tvMusicStatus.text = "${songs.size} Local"
                renderUnifiedTrackList(songs)
            } else if (activeMusicFilter == "ALL") {
                applyMusicFilter("ALL")
            }
            refreshMusicStatsAndCarousels(force = true)
        }
    }

    private fun renderUnifiedTrackList(tracks: List<NovaTrack>) {
        currentTrackList = tracks
        musicListContainer.removeAllViews()

        if (tracks.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Search any song above to play & auto-save offline!"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(dp(8), dp(12), dp(8), dp(12))
            }
            musicListContainer.addView(emptyTv)
            return
        }

        val likedIds = prefs.getLikedTracks().map { it.id }.toSet()
        val activeTrackId = NovaMusicEngine.currentTrack?.id
        val isNowPlaying = NovaMusicEngine.isPlaying

        tracks.take(25).forEachIndexed { index, track ->
            val isThisActive = track.id == activeTrackId
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor(if (isThisActive) "#CC0B2240" else "#B8071326"))
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#BB38BDF8" else "#3838BDF8"))
                }
                setPadding(dp(9), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    if (isThisActive) {
                        NovaMusicEngine.togglePlayPause(this@MainActivity)
                    } else {
                        NovaMusicEngine.playFromQueue(this@MainActivity, currentTrackList, index)
                    }
                }
            }

            // Flush rounded square album cover (zero gap)
            val art = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipViewRounded(art, 10)
            loadArtSafe(art, resolveTrackArtSource(track), R.drawable.img_music_cover_default, 140, 140)

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(11)
                    marginEnd = dp(8)
                }
            }

            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val tvT = TextView(this).apply {
                text = track.title
                setTextColor(if (isThisActive) Color.parseColor("#7DD3FC") else Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val isOfflineCached = !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)
            val badgeBg = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                when {
                    track.isLocal -> {
                        setColor(Color.parseColor("#1E3A5F"))
                        setStroke(dp(1), Color.parseColor("#38BDF8"))
                    }
                    isOfflineCached -> {
                        setColor(Color.parseColor("#0D3B2E"))
                        setStroke(dp(1), Color.parseColor("#22C55E"))
                    }
                    else -> {
                        setColor(Color.parseColor("#3B2809"))
                        setStroke(dp(1), Color.parseColor("#FBBF24"))
                    }
                }
            }
            val badge = TextView(this).apply {
                text = when {
                    track.isLocal -> "LOCAL"
                    isOfflineCached -> "OFFLINE"
                    else -> "ONLINE"
                }
                setTextColor(
                    Color.parseColor(
                        when {
                            track.isLocal -> "#7DD3FC"
                            isOfflineCached -> "#4ADE80"
                            else -> "#FDE047"
                        }
                    )
                )
                textSize = 8f
                setTypeface(null, Typeface.BOLD)
                background = badgeBg
                setPadding(dp(5), dp(2), dp(5), dp(2))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
            }

            titleRow.addView(tvT)
            titleRow.addView(badge)

            val tvA = TextView(this).apply {
                text = track.artist
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            }
            col.addView(titleRow)
            col.addView(tvA)

            row.addView(art)
            row.addView(col)

            // Equalizer indicator on active playing track (matching mockup)
            if (isThisActive && isNowPlaying) {
                val eq = TextView(this).apply {
                    text = "ılı"
                    setTextColor(Color.parseColor("#38BDF8"))
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, dp(8), 0)
                }
                row.addView(eq)
            }

            // Circular Play/Pause button matching mockup
            val btnPlayCircle = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) }
                setPadding(dp(9), dp(9), dp(9), dp(9))
                setImageResource(if (isThisActive && isNowPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                setColorFilter(if (isThisActive) Color.parseColor("#38BDF8") else Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (isThisActive) "#3338BDF8" else "#26FFFFFF"))
                    setStroke(dp(1), Color.parseColor(if (isThisActive) "#AA38BDF8" else "#44FFFFFF"))
                }
                setOnClickListener {
                    if (isThisActive) NovaMusicEngine.togglePlayPause(this@MainActivity)
                    else NovaMusicEngine.playFromQueue(this@MainActivity, currentTrackList, index)
                }
            }

            val isLiked = likedIds.contains(track.id)
            val btnHeart = TextView(this).apply {
                text = if (isLiked) "♥" else "♡"
                setTextColor(Color.parseColor(if (isLiked) "#F472B6" else "#94A3B8"))
                textSize = 17f
                setPadding(dp(6), dp(4), dp(4), dp(4))
                setOnClickListener {
                    val nowLiked = prefs.toggleLikedTrack(track)
                    text = if (nowLiked) "♥" else "♡"
                    setTextColor(Color.parseColor(if (nowLiked) "#F472B6" else "#94A3B8"))
                    refreshMusicStatsAndCarousels(force = true)
                }
            }

            row.addView(btnPlayCircle)
            row.addView(btnHeart)
            musicListContainer.addView(row)
        }
    }

    private fun refreshMusicStatsAndCarousels(force: Boolean = false) {
        val liked = prefs.getLikedTracks()
        val recent = prefs.getRecentTracks()
        val offlineCount = recent.count { NovaMusicEngine.isTrackCachedOffline(this, it) } + localSongsCache.size

        tvTileLikedCount.text = "${liked.size} Songs"
        tvTileLocalCount.text = if (localSongsCache.isEmpty()) "All Media" else "${localSongsCache.size} Songs"
        tvPhoneMusicBanner.text = if (localSongsCache.isEmpty()) {
            "No local audio files found. Tap to scan or search online."
        } else {
            "${localSongsCache.size} local songs ready on your phone • Tap to open"
        }

        val sig = "${liked.size}|${localSongsCache.size}|$offlineCount|${recent.take(5).joinToString(",") { it.id }}"
        if (!force && sig == lastCarouselSignature) return
        lastCarouselSignature = sig

        populateHomeCarousel(homeRecentCarousel, recent)
        populateMusicMixCarousel(musicRecentCarousel, liked, recent, offlineCount)
    }

    private data class MixCardSpec(
        val title: String,
        val subtitle: String,
        val topBadge: String?,
        val topBadgeColor: Int,
        val artSource: Any?,
        val fallbackRes: Int,
        val borderStart: Int,
        val borderEnd: Int,
        val onClick: () -> Unit
    )

    private fun populateHomeCarousel(container: LinearLayout, recent: List<NovaTrack>) {
        val specs = mutableListOf<MixCardSpec>()
        recent.take(5).forEachIndexed { idx, track ->
            val isOff = !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)
            specs.add(
                MixCardSpec(
                    title = track.title,
                    subtitle = track.artist,
                    topBadge = when {
                        track.isLocal -> "LOCAL"
                        isOff -> "OFFLINE"
                        else -> null
                    },
                    topBadgeColor = Color.parseColor(if (isOff) "#4ADE80" else "#7DD3FC"),
                    artSource = resolveTrackArtSource(track),
                    fallbackRes = if (idx % 2 == 0) R.drawable.img_music_cover_default else R.drawable.img_mix_card_bg,
                    borderStart = Color.parseColor("#AA38BDF8"),
                    borderEnd = Color.parseColor("#BBFBBF24")
                ) {
                    NovaMusicEngine.playFromQueue(this, recent, idx)
                }
            )
        }
        specs.add(
            MixCardSpec(
                title = "Favourite Mix",
                subtitle = "Liked & Vibe",
                topBadge = "★",
                topBadgeColor = Color.parseColor("#FDE047"),
                artSource = null,
                fallbackRes = R.drawable.img_mix_card_bg,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#CCFBBF24")
            ) {
                switchTab(2)
                applyMusicFilter("VIBE")
            }
        )
        renderFlushMixCards(container, specs, cardW = 122, cardH = 144)
    }

    private fun populateMusicMixCarousel(
        container: LinearLayout,
        liked: List<NovaTrack>,
        recent: List<NovaTrack>,
        offlineCount: Int
    ) {
        val specs = mutableListOf(
            MixCardSpec(
                title = "Liked",
                subtitle = "${liked.size} Songs",
                topBadge = "♥",
                topBadgeColor = Color.parseColor("#F472B6"),
                artSource = liked.firstOrNull()?.let { resolveTrackArtSource(it) },
                fallbackRes = R.drawable.img_music_cover_default,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#BBF472B6")
            ) {
                applyMusicFilter("LIKED")
            },
            MixCardSpec(
                title = "Favourites",
                subtitle = "${recent.size} Tracks",
                topBadge = "★",
                topBadgeColor = Color.parseColor("#FDE047"),
                artSource = recent.firstOrNull()?.let { resolveTrackArtSource(it) },
                fallbackRes = R.drawable.img_mix_card_bg,
                borderStart = Color.parseColor("#AAFBBF24"),
                borderEnd = Color.parseColor("#BB38BDF8")
            ) {
                if (recent.isNotEmpty()) NovaMusicEngine.playFromQueue(this, recent, 0)
                else applyMusicFilter("VIBE")
            },
            MixCardSpec(
                title = "Offline",
                subtitle = "$offlineCount Songs",
                topBadge = "↓",
                topBadgeColor = Color.parseColor("#4ADE80"),
                artSource = recent.firstOrNull { NovaMusicEngine.isTrackCachedOffline(this, it) }?.let { resolveTrackArtSource(it) },
                fallbackRes = R.drawable.img_weather_card_bg,
                borderStart = Color.parseColor("#AA38BDF8"),
                borderEnd = Color.parseColor("#BB22C55E")
            ) {
                applyMusicFilter("OFFLINE")
            }
        )

        recent.take(4).forEachIndexed { idx, track ->
            val isOff = NovaMusicEngine.isTrackCachedOffline(this, track)
            specs.add(
                MixCardSpec(
                    title = track.title,
                    subtitle = track.artist,
                    topBadge = if (isOff) "OFFLINE" else null,
                    topBadgeColor = Color.parseColor("#4ADE80"),
                    artSource = resolveTrackArtSource(track),
                    fallbackRes = R.drawable.img_music_cover_default,
                    borderStart = Color.parseColor("#AA38BDF8"),
                    borderEnd = Color.parseColor("#BBFBBF24")
                ) {
                    NovaMusicEngine.playFromQueue(this, recent, idx)
                }
            )
        }
        renderFlushMixCards(container, specs, cardW = 126, cardH = 138)
    }

    /**
     * Renders 100% flush rounded-corner glowing cards with ZERO gap between photo and border
     */
    private fun renderFlushMixCards(container: LinearLayout, specs: List<MixCardSpec>, cardW: Int, cardH: Int) {
        container.removeAllViews()
        for (item in specs) {
            val card = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(cardW), dp(cardH)).apply {
                    marginEnd = dp(10)
                }
                setOnClickListener { item.onClick() }
            }
            applyFlushRoundedCard(
                view = card,
                cornerDp = 16,
                startColor = item.borderStart,
                endColor = item.borderEnd,
                strokeDp = 1.4f,
                zeroPadding = true
            )

            val img = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadArtSafe(img, item.artSource, item.fallbackRes, 280, 320)

            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(62),
                    Gravity.BOTTOM
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#D9030A18"))
                )
            }

            val bottomRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
                setPadding(dp(9), dp(4), dp(8), dp(8))
            }

            val labelBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvTitle = TextView(this).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val tvSub = TextView(this).apply {
                text = item.subtitle
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 9.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            labelBox.addView(tvTitle)
            labelBox.addView(tvSub)

            val arrowBtn = TextView(this).apply {
                text = "›"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginStart = dp(4) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#88040C1C"))
                    setStroke(dp(1), Color.parseColor("#88FFFFFF"))
                }
            }

            bottomRow.addView(labelBox)
            bottomRow.addView(arrowBtn)

            card.addView(img)
            card.addView(scrim)
            card.addView(bottomRow)

            if (!item.topBadge.isNullOrBlank()) {
                val isShortIcon = item.topBadge.length <= 2
                val bTv = TextView(this).apply {
                    text = item.topBadge
                    setTextColor(item.topBadgeColor)
                    textSize = if (isShortIcon) 12f else 8f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor("#B8040C1C"))
                        setStroke(dp(1), item.topBadgeColor)
                    }
                    setPadding(dp(if (isShortIcon) 6 else 5), dp(2), dp(if (isShortIcon) 6 else 5), dp(2))
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.END
                    ).apply {
                        topMargin = dp(7)
                        marginEnd = dp(7)
                    }
                }
                card.addView(bTv)
            }

            container.addView(card)
        }
    }

    private fun updateAllPlayerViews(track: NovaTrack?, playing: Boolean) {
        val title = track?.title ?: "Nothing Playing"
        val artist = track?.artist ?: "Tap any song below to play"
        val playIcon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        val isCachedOffline = track != null && !track.isLocal && NovaMusicEngine.isTrackCachedOffline(this, track)

        tvMiniTitle.text = title
        tvMiniArtist.text = artist
        btnMiniPlayPause.setImageResource(playIcon)

        tvFullPlayerTitle.text = title
        tvFullPlayerArtist.text = artist
        btnFullPlayPause.setImageResource(playIcon)
        tvFullPlayerBadge.text = when {
            track == null -> "NOVAMUSIC"
            track.isLocal -> "PLAYING • LOCAL LIBRARY"
            isCachedOffline -> "PLAYING • OFFLINE CACHED"
            else -> "PLAYING • ONLINE STREAM"
        }
        btnFullPlayerLike.text = if (track != null && prefs.isTrackLiked(track.id)) "♥" else "♡"

        val artSource = resolveTrackArtSource(track)
        loadArtSafe(ivMiniArt, artSource, R.drawable.img_music_cover_default, 140, 140)
        loadArtSafe(ivFullPlayerArt, artSource, R.drawable.img_music_cover_default, 600, 600)

        syncShuffleRepeatUi()
        updateMiniPlayerVisibility()
    }

    private fun updateMiniPlayerVisibility() {
        val hasTrack = NovaMusicEngine.currentTrack != null
        miniPlayerBar.visibility = if (hasTrack && fullPlayerOverlay.visibility != View.VISIBLE) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun openFullPlayerOverlay() {
        if (fullPlayerOverlay.visibility == View.VISIBLE) return
        updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
        fullPlayerOverlay.visibility = View.VISIBLE
        miniPlayerBar.visibility = View.GONE
        fullPlayerCard.translationY = resources.displayMetrics.heightPixels * 0.25f
        fullPlayerCard.alpha = 0f
        fullPlayerCard.animate().translationY(0f).alpha(1f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        mainHandler.removeCallbacks(musicSeekTicker)
        mainHandler.post(musicSeekTicker)
    }

    private fun closeFullPlayerOverlay() {
        if (fullPlayerOverlay.visibility != View.VISIBLE) return
        fullPlayerCard.animate()
            .translationY(resources.displayMetrics.heightPixels * 0.25f)
            .alpha(0f)
            .setDuration(170L)
            .withEndAction {
                fullPlayerOverlay.visibility = View.GONE
                updateMiniPlayerVisibility()
            }
            .start()
    }

    private fun showCustomMusicApiDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val info = TextView(this).apply {
            text = "If default JioSaavn servers go down, paste any working JioSaavn API base URL below and tap Test & Save."
            textSize = 12f
        }
        val etUrl = EditText(this).apply {
            hint = "https://saavn.dev"
            setText(prefs.customMusicApiUrl)
            setSingleLine(true)
        }
        val tvTestStatus = TextView(this).apply {
            text = if (prefs.customMusicApiUrl.isBlank()) "Active: Built-in Fallback Mirrors" else "Custom API: ${prefs.customMusicApiUrl}"
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        }
        layout.addView(info)
        layout.addView(etUrl)
        layout.addView(tvTestStatus)

        val dlg = AlertDialog.Builder(this)
            .setTitle("NovaMusic API Server")
            .setView(layout)
            .setPositiveButton("Test & Save", null)
            .setNeutralButton("Reset Default") { _, _ ->
                prefs.customMusicApiUrl = ""
                Toast.makeText(this, "Default API mirrors restored", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = etUrl.text.toString().trim()
                if (url.isEmpty()) {
                    prefs.customMusicApiUrl = ""
                    tvTestStatus.text = "Saved: Using default mirrors"
                    return@setOnClickListener
                }
                tvTestStatus.text = "Testing API connection..."
                NovaMusicEngine.testApiMirror(url) { ok, msg ->
                    tvTestStatus.text = msg
                    if (ok) {
                        prefs.customMusicApiUrl = url
                        Toast.makeText(this, "Custom API saved!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        dlg.show()
    }

    // ================= STUDY TAB LISTENERS =================

    private fun setupStudyListeners() {
        btnModeBoard.setOnClickListener { applyAppMode(PrefsManager.MODE_BOARD) }
        btnModeMedical.setOnClickListener { applyAppMode(PrefsManager.MODE_MEDICAL) }

        findViewById<View>(R.id.btnStudyOpenPdf)?.setOnClickListener { launchPdfReader(resumeLast = false) }
        findViewById<View>(R.id.btnStudyResumePdf)?.setOnClickListener { launchPdfReader(resumeLast = true) }

        findViewById<View>(R.id.btnPickStudyApps)?.setOnClickListener { showStudyAppsPickerDialog() }
        findViewById<View>(R.id.btnGrantUsageStudy)?.setOnClickListener { openUsageAccessSettings() }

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

        findViewById<View>(R.id.btnSaveExam)?.setOnClickListener {
            prefs.boardExamTitle = etExamTitle.text.toString()
            prefs.boardExamDateMillis = pendingExamMillis
            lastCountdownCacheKey = ""
            syncUiState()
            refreshWidgetsAsync()
            Toast.makeText(this, "Exam countdown saved", Toast.LENGTH_SHORT).show()
        }

        btnGoal2h.setOnClickListener { setDailyGoal(120) }
        btnGoal4h.setOnClickListener { setDailyGoal(240) }
        btnGoal6h.setOnClickListener { setDailyGoal(360) }

        findViewById<View>(R.id.btnAddExamAlert)?.setOnClickListener { showAddExamSheetDialog() }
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
    }

    // ================= SETTINGS TAB LISTENERS =================

    private fun setupSettingsListeners() {
        findViewById<View>(R.id.btnChangeAppBg)?.setOnClickListener {
            pickingMode = "app_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeHeroBg)?.setOnClickListener {
            pickingMode = "hero_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeWeatherBg)?.setOnClickListener {
            pickingMode = "weather_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnChangeMusicBg)?.setOnClickListener {
            pickingMode = "music_cover_bg"
            mediaPicker.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnResetAppPhotos)?.setOnClickListener {
            prefs.bgAppPhotoUri = null
            prefs.heroBannerPhotoUri = null
            prefs.weatherCardPhotoUri = null
            prefs.defaultMusicCoverUri = null
            loadAppArtwork()
            Toast.makeText(this, "Default high-res artwork restored", Toast.LENGTH_SHORT).show()
        }

        switchAutoBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoStartOnBoot = isChecked
        }

        findViewById<View>(R.id.btnSaveCity)?.setOnClickListener {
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

        findViewById<View>(R.id.btnClearCity)?.setOnClickListener {
            etManualCity.setText("")
            prefs.manualCity = ""
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            Toast.makeText(this, "Switched to Auto GPS/IP Weather", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnPickDevPhoto)?.setOnClickListener {
            pickingMode = "dev_photo"
            mediaPicker.launch(arrayOf("image/*"))
        }

        findViewById<View>(R.id.btnSaveDevProfile)?.setOnClickListener {
            prefs.devName = etDevName.text.toString()
            prefs.devHandle = etDevHandle.text.toString()
            prefs.devBio = etDevBio.text.toString()
            renderDeveloperProfile()
            refreshWidgetsAsync()
            Toast.makeText(this, "Profile saved", Toast.LENGTH_SHORT).show()
        }
    }

    // ================= DIALOGS & HELPERS =================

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
                refreshWidgetsAsync()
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
            hint = "Optional Note (e.g. Room 12, Admit Card)"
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
            .setTitle("Add Exam Date-Sheet Alert")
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
                text = "No exam alerts scheduled yet. Tap '+ Add Exam' for automatic notifications."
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
                setBackgroundResource(R.drawable.bg_glass_card)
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
            hint = "IV Volume in mL (for Drip Rate)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etHrs = EditText(this).apply {
            hint = "Infusion Time in hours (20 gtt/mL)"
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
            WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB -> switchTab(3)
            WidgetRefreshHelper.ACTION_OPEN_HOME -> switchTab(0)
            WidgetRefreshHelper.ACTION_OPEN_MUSIC -> switchTab(2)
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
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH -> openGoogleAction("search")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE -> openGoogleAction("voice")
            WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS -> openGoogleAction("lens")
        }
    }

    private fun openGoogleAction(mode: String) {
        try {
            when (mode) {
                "voice" -> startActivity(Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                "lens" -> {
                    val lensLaunch = packageManager.getLaunchIntentForPackage("com.google.ar.lens")
                        ?: packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    if (lensLaunch != null) startActivity(lensLaunch)
                    else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")))
                }
                else -> {
                    val gApp = packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    if (gApp != null) startActivity(gApp)
                    else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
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
        refreshWidgetsAsync()
        Toast.makeText(
            this,
            if (mode == PrefsManager.MODE_MEDICAL) "Switched to Medical / B.Sc. Mode" else "Switched to Board Mode",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun setWidgetTheme(style: String) {
        prefs.themeStyle = style
        lastCountdownCacheKey = ""
        updateThemeChips()
        syncUiState()
        refreshWidgetsAsync()
        Toast.makeText(this, "Neon theme updated", Toast.LENGTH_SHORT).show()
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
        refreshWidgetsAsync()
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
        view.setBackgroundResource(if (active) R.drawable.bg_neon_card_glow else R.drawable.bg_glass_card)
        view.setTextColor(Color.parseColor(if (active) "#38BDF8" else "#E2E8F0"))
    }

    private fun fetchAndDisplayWeather(showErrorToast: Boolean = false) {
        if (!showErrorToast) prefs.getCachedWeather()?.let { bindWeatherUi(it) }
        weatherManager.fetchRealTimeWeather { fresh ->
            if (!uiInitialized || isFinishing || isDestroyed) return@fetchRealTimeWeather
            if (fresh != null) {
                bindWeatherUi(fresh)
                refreshWidgetsAsync()
                if (showErrorToast) Toast.makeText(this, "Weather updated: ${fresh.cityName}", Toast.LENGTH_SHORT).show()
            } else if (showErrorToast) {
                Toast.makeText(this, "City not found. Check spelling (e.g. Lakhimpur Kheri)", Toast.LENGTH_LONG).show()
                prefs.getCachedWeather()?.let { bindWeatherUi(it) }
            }
        }
    }

    private fun bindWeatherUi(w: WeatherData) {
        homeWeatherIcon.updateWeather(w.weatherCode, w.isDay)
        tvHomeTemp.text = "${w.tempC}°C"
        tvHomeCity.text = "${w.cityName} ›"
        tvHomeWeatherSub.text = WeatherManager.describeCode(w.weatherCode)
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
            App: NovaPulse v4.3 Mega Pro
            Created by: Mohammad Arshad (@Dark_eio)

            Highlights:
            • 10 3D Textured Cyber-HUD Home Widgets
            • Zero-Flicker Drive-Style Smooth Scroll PDF Reader
            • Redesigned NovaMusic (Offline Auto-Cache, Local & Online Badges)
            • Dual Board & Medical / B.Sc. Modes + Exam Alerts
            • Customizable High-Res App & Card Artwork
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
            Welcome to NovaPulse v4.3!
            Crafted by Mohammad Arshad (@Dark_eio)

            1. Purpose
            Personal floating companion, Drive-style full-screen PDF reader, 3D glass widgets, offline-capable music player, and study tracker.

            2. Privacy & Permissions
            • Overlay: Renders floating pill, night shield, and control center.
            • Accessibility: Used strictly on-demand to capture circled areas outside the app.
            • Usage Access: Computes daily study & social time locally. Zero data is uploaded.
            • Location & Audio: Used locally for weather and offline phone songs.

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
        tvHomeWelcomeName.text = prefs.devName
        tvHomeQuote.text = prefs.quickNoteText.ifBlank { "Dream Bigger... Achieve Greater" }
        tvSideDevName.text = prefs.devName
        tvSideDevHandle.text = prefs.devHandle
        tvSideDevBio.text = prefs.devBio
        tvSideModeBadge.text = if (isMedicalMode()) "Medical / B.Sc. Mode" else "Board Mode (Class 12)"
        btnSideSwitchMode.text = if (isMedicalMode()) "Switch to Board (Class 12) Mode" else "Switch to Medical / B.Sc. Mode"
        tvFooterWatermark.text = "NovaPulse v4.3 • Crafted by @Dark_eio (Mohammad Arshad)"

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

        tvTopModeBadge.text = if (med) "Medical Mode • NovaPulse v4.3" else "Board Mode • NovaPulse v4.3"
        tvTopStatusBadge.text = if (running) "● LIVE" else "● OFF"
        tvTopStatusBadge.setTextColor(Color.parseColor(if (running) "#22C55E" else "#FBBF24"))
        tvHomeStatus.text = if (running) "Floating Pill is LIVE over screen" else "Tap Start to launch floating overlay"
        btnStartStop.text = if (running) "Stop Overlay" else "Start Overlay →"
        tvStudyLastPdfTitle.text = prefs.lastPdfTitle

        val stats = UsageTrackerManager.getTodayStats(this)
        val studiedMin = (stats.totalStudySeconds / 60L).toInt()
        val hrs = studiedMin / 60
        val mins = studiedMin % 60
        val goalMin = prefs.dailyGoalMinutes
        val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
        tvHomeStudyTime.text = "${hrs}h ${String.format(Locale.ENGLISH, "%02d", mins)}m / ${goalMin / 60}h ($pct%)"
        tvHomeStudyBreakdown.text = "Last PDF: ${prefs.lastPdfTitle}  •  Apps ${UsageTrackerManager.formatDurationShort(stats.appStudySeconds)}"
        pbHomeStudy.progress = pct
        styleChip(btnGoal2h, goalMin == 120)
        styleChip(btnGoal4h, goalMin == 240)
        styleChip(btnGoal6h, goalMin == 360)

        val daysLeft = prefs.getDaysUntilExam()
        val countdownPct = prefs.getCountdownProgress()
        tvHomeExamTitle.text = prefs.boardExamTitle
        tvHomeExamDate.text = "Target: ${prefs.getFormattedExamDate()}"
        tvHomeDaysLeft.text = "$daysLeft ${if (daysLeft == 1) "Day" else "Days"}"
        val ringKey = "${daysLeft}_${countdownPct}_${prefs.themeStyle}"
        if (ringKey != lastCountdownCacheKey || cachedCountdownRing == null) {
            try {
                cachedCountdownRing = CyberWidgetRenderer.renderCountdownRingBadge(this, daysLeft, countdownPct, prefs.themeStyle)
                lastCountdownCacheKey = ringKey
            } catch (_: Throwable) {
            }
        }
        cachedCountdownRing?.let { ivHomeCountdownRing.setImageBitmap(it) }

        if (etExamTitle.text.isNullOrEmpty()) etExamTitle.setText(prefs.boardExamTitle)
        btnPickExamDate.text = "Date: ${prefs.getFormattedExamDate()}"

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

        updateThemeChips()
        if (etSigName.text.isNullOrEmpty()) etSigName.setText(prefs.signatureName)
        if (etSigTagline.text.isNullOrEmpty()) etSigTagline.setText(prefs.signatureTagline)
        if (etQuickNote.text.isNullOrEmpty()) etQuickNote.setText(prefs.quickNoteText)
        if (etSocialChatLabel.text.isNullOrEmpty()) {
            etSocialChatLabel.setText(if (prefs.socialChatLabel == "Humari Baatein") "Our Chats" else prefs.socialChatLabel)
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

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()
        val hasUsage = UsageTrackerManager.hasUsageAccessPermission(this)
        val hasLoc = hasLocationPermission()
        val hasMusic = isNotificationServiceEnabled()
        val hasAudio = hasAudioPermission()
        val hasBattery = isIgnoringBatteryOptimizations()

        val activeCount = listOf(hasOverlay, hasAcc, hasUsage, hasLoc, hasMusic, hasAudio, hasBattery).count { it }
        tvPermStatus.text = "$activeCount / 7 Permissions Active • Tap any row to configure"
        tvPermStatus.setTextColor(Color.parseColor(if (activeCount >= 6) "#4ADE80" else "#FBBF24"))

        updatePermissionBadge("overlay", hasOverlay)
        updatePermissionBadge("circle", hasAcc)
        updatePermissionBadge("usage", hasUsage)
        updatePermissionBadge("location", hasLoc, softOptionalLabel = "AUTO-IP")
        updatePermissionBadge("media", hasMusic)
        updatePermissionBadge("audio", hasAudio)
        updatePermissionBadge("battery", hasBattery)
        switchAutoBoot.isChecked = prefs.autoStartOnBoot

        if (etManualCity.text.isNullOrEmpty() && prefs.manualCity.isNotEmpty()) etManualCity.setText(prefs.manualCity)
        if (etDevName.text.isNullOrEmpty()) etDevName.setText(prefs.devName)
        if (etDevHandle.text.isNullOrEmpty()) etDevHandle.setText(prefs.devHandle)
        if (etDevBio.text.isNullOrEmpty()) etDevBio.setText(prefs.devBio)

        renderDeveloperProfile()
        refreshMusicStatsAndCarousels(force = false)
        updateAllPlayerViews(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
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

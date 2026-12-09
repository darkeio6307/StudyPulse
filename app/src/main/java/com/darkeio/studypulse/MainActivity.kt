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
import android.graphics.Outline
import android.graphics.Typeface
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
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var weatherManager: WeatherManager
    private val mainHandler = Handler(Looper.getMainLooper())

    // Global Art, Insets & Top Bar
    private lateinit var rootLayout: View
    private lateinit var ivAppCosmicBg: ImageView
    private lateinit var topBarNormal: View
    private lateinit var musicHeaderBar: View
    private lateinit var bottomDockContainer: View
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
    private lateinit var heroBannerClipBox: View
    private lateinit var ivHomeHeroBanner: ImageView
    private lateinit var tvHomeWelcomeName: TextView
    private lateinit var tvHomeQuote: TextView
    private lateinit var btnStartStop: TextView
    private lateinit var tvHomeStatus: TextView
    private lateinit var tvTileLikedCount: TextView
    private lateinit var tvTileLocalCount: TextView
    private lateinit var weatherCardClipBox: View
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

    // NovaMusic Tab + Mini-Player + Full Player Overlay
    private lateinit var etMusicSearch: EditText
    private lateinit var btnMusicSearchClear: TextView
    private lateinit var ivPlayerArt: ImageView
    private lateinit var tvHeroSourcePill: TextView
    private lateinit var btnAutoNextToggle: TextView
    private lateinit var tvPlayerTitle: TextView
    private lateinit var tvPlayerArtist: TextView
    private lateinit var seekMusic: SeekBar
    private lateinit var tvMusicElapsed: TextView
    private lateinit var tvMusicTotal: TextView
    private lateinit var btnPlayerShuffle: TextView
    private lateinit var btnPlayerPlayPause: ImageView
    private lateinit var btnPlayerRepeat: TextView
    private lateinit var tvStatLiked: TextView
    private lateinit var tvStatLocal: TextView
    private lateinit var tvStatRecent: TextView
    private lateinit var musicRecentCarousel: LinearLayout
    private lateinit var tvMusicListHeading: TextView
    private lateinit var tvMusicStatus: TextView
    private lateinit var musicListContainer: LinearLayout

    private lateinit var miniPlayerBar: View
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

    // Sleek Settings Tab
    private lateinit var tvPermStatus: TextView
    private lateinit var rowOverlayPerm: View
    private lateinit var rowAccessibilityPerm: View
    private lateinit var rowUsagePerm: View
    private lateinit var rowLocationPerm: View
    private lateinit var rowMusicPerm: View
    private lateinit var rowAudioStoragePerm: View
    private lateinit var rowBatteryPerm: View
    private lateinit var tvBadgeOverlay: TextView
    private lateinit var tvBadgeAccessibility: TextView
    private lateinit var tvBadgeUsage: TextView
    private lateinit var tvBadgeLocation: TextView
    private lateinit var tvBadgeMusic: TextView
    private lateinit var tvBadgeAudio: TextView
    private lateinit var tvBadgeBattery: TextView
    private lateinit var switchAutoBoot: SwitchCompat
    private lateinit var etManualCity: EditText
    private lateinit var ivSettingsDevPhoto: ImageView
    private lateinit var etDevName: EditText
    private lateinit var etDevHandle: EditText
    private lateinit var etDevBio: EditText
    private lateinit var tvFooterWatermark: TextView

    // 0=Home, 1=Widgets, 2=Music(Center), 3=Study, 4=Settings
    private var currentTab = 0
    private var selectedSubject = "ALL"
    private var pickingMode = "study_gif"
    private var pendingExamMillis: Long = 0L
    private var currentTrackList: List<NovaTrack> = emptyList()
    private var localSongsCache: List<NovaTrack> = emptyList()
    private var userSeekingMusic = false
    private var activeMusicFilter = "LOCAL"

    private val musicSeekTicker = object : Runnable {
        override fun run() {
            if (NovaMusicEngine.isPlaying && !userSeekingMusic) {
                val pos = NovaMusicEngine.getCurrentPositionMs()
                val dur = NovaMusicEngine.getDurationMs().coerceAtLeast(1)
                seekMusic.max = dur
                seekMusic.progress = pos.coerceIn(0, dur)
                tvMusicElapsed.text = formatMs(pos)
                tvMusicTotal.text = formatMs(dur)

                if (fullPlayerOverlay.visibility == View.VISIBLE) {
                    seekFullMusic.max = dur
                    seekFullMusic.progress = pos.coerceIn(0, dur)
                    tvFullElapsed.text = formatMs(pos)
                    tvFullTotal.text = formatMs(dur)
                }
            }
            if (NovaMusicEngine.isPlaying || currentTab == 2 || fullPlayerOverlay.visibility == View.VISIBLE) {
                mainHandler.postDelayed(this, 750L)
            }
        }
    }

    private val novaMusicListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        runOnUiThread {
            updateAllPlayerViews(track, playing)
            refreshMusicStatsAndCarousels()
            if (playing) {
                mainHandler.removeCallbacks(musicSeekTicker)
                mainHandler.post(musicSeekTicker)
            }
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
            Toast.makeText(this, "Scanning phone music library...", Toast.LENGTH_SHORT).show()
            loadLocalSongsIntoUnifiedList(forceShow = true)
        } else {
            Toast.makeText(this, "Audio permission denied", Toast.LENGTH_SHORT).show()
        }
        syncUiState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)
        weatherManager = WeatherManager(this)
        pendingExamMillis = prefs.boardExamDateMillis

        bindViews()
        applyEdgeToEdgeInsets()
        applyRoundedClipAllCards()
        fixNeonSwitchTints()
        applyStylishFonts()
        loadAppArtwork()
        buildWidgetGallery()
        setupNavigationAndSidebar()
        setupHomeAndWidgetsListeners()
        setupMusicAndPlayerListeners()
        setupStudyListeners()
        setupSettingsListeners()
        setupBackNavigation()
        switchTab(0)

        requestNotificationPermissionIfNeeded()
        schedulePeriodicWidgetRefresh()
        ExamReminderManager.rescheduleAll(this)
        NovaMusicEngine.addListener(novaMusicListener)

        if (hasAudioPermission()) {
            loadLocalSongsIntoUnifiedList(forceShow = true)
        }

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
        if (NovaMusicEngine.isPlaying || currentTab == 2) {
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
        rootLayout = findViewById(R.id.rootLayout)
        ivAppCosmicBg = findViewById(R.id.ivAppCosmicBg)
        topBarNormal = findViewById(R.id.topBarNormal)
        musicHeaderBar = findViewById(R.id.musicHeaderBar)
        bottomDockContainer = findViewById(R.id.bottomDockContainer)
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

        heroBannerClipBox = findViewById(R.id.heroBannerClipBox)
        ivHomeHeroBanner = findViewById(R.id.ivHomeHeroBanner)
        tvHomeWelcomeName = findViewById(R.id.tvHomeWelcomeName)
        tvHomeQuote = findViewById(R.id.tvHomeQuote)
        btnStartStop = findViewById(R.id.btnStartStop)
        tvHomeStatus = findViewById(R.id.tvHomeStatus)
        tvTileLikedCount = findViewById(R.id.tvTileLikedCount)
        tvTileLocalCount = findViewById(R.id.tvTileLocalCount)
        weatherCardClipBox = findViewById(R.id.weatherCardClipBox)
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

        etMusicSearch = findViewById(R.id.etMusicSearch)
        btnMusicSearchClear = findViewById(R.id.btnMusicSearchClear)
        ivPlayerArt = findViewById(R.id.ivPlayerArt)
        tvHeroSourcePill = findViewById(R.id.tvHeroSourcePill)
        btnAutoNextToggle = findViewById(R.id.btnAutoNextToggle)
        tvPlayerTitle = findViewById(R.id.tvPlayerTitle)
        tvPlayerArtist = findViewById(R.id.tvPlayerArtist)
        seekMusic = findViewById(R.id.seekMusic)
        tvMusicElapsed = findViewById(R.id.tvMusicElapsed)
        tvMusicTotal = findViewById(R.id.tvMusicTotal)
        btnPlayerShuffle = findViewById(R.id.btnPlayerShuffle)
        btnPlayerPlayPause = findViewById(R.id.btnPlayerPlayPause)
        btnPlayerRepeat = findViewById(R.id.btnPlayerRepeat)
        tvStatLiked = findViewById(R.id.tvStatLiked)
        tvStatLocal = findViewById(R.id.tvStatLocal)
        tvStatRecent = findViewById(R.id.tvStatRecent)
        musicRecentCarousel = findViewById(R.id.musicRecentCarousel)
        tvMusicListHeading = findViewById(R.id.tvMusicListHeading)
        tvMusicStatus = findViewById(R.id.tvMusicStatus)
        musicListContainer = findViewById(R.id.musicListContainer)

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
        rowOverlayPerm = findViewById(R.id.rowOverlayPerm)
        rowAccessibilityPerm = findViewById(R.id.rowAccessibilityPerm)
        rowUsagePerm = findViewById(R.id.rowUsagePerm)
        rowLocationPerm = findViewById(R.id.rowLocationPerm)
        rowMusicPerm = findViewById(R.id.rowMusicPerm)
        rowAudioStoragePerm = findViewById(R.id.rowAudioStoragePerm)
        rowBatteryPerm = findViewById(R.id.rowBatteryPerm)
        tvBadgeOverlay = findViewById(R.id.tvBadgeOverlay)
        tvBadgeAccessibility = findViewById(R.id.tvBadgeAccessibility)
        tvBadgeUsage = findViewById(R.id.tvBadgeUsage)
        tvBadgeLocation = findViewById(R.id.tvBadgeLocation)
        tvBadgeMusic = findViewById(R.id.tvBadgeMusic)
        tvBadgeAudio = findViewById(R.id.tvBadgeAudio)
        tvBadgeBattery = findViewById(R.id.tvBadgeBattery)
        switchAutoBoot = findViewById(R.id.switchAutoBoot)
        etManualCity = findViewById(R.id.etManualCity)
        ivSettingsDevPhoto = findViewById(R.id.ivSettingsDevPhoto)
        etDevName = findViewById(R.id.etDevName)
        etDevHandle = findViewById(R.id.etDevHandle)
        etDevBio = findViewById(R.id.etDevBio)
        tvFooterWatermark = findViewById(R.id.tvFooterWatermark)
    }

    /**
     * Prevents headers/buttons from ever colliding with phone Status Bar or Bottom Gesture Bar
     */
    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val topPad = bars.top + dp(10)
            val botPad = bars.bottom + dp(8)

            topBarNormal.setPadding(dp(14), topPad, dp(14), dp(8))
            musicHeaderBar.setPadding(0, topPad, 0, dp(8))
            sidebarPanel.setPadding(dp(18), bars.top + dp(16), dp(18), botPad)
            fullPlayerCard.setPadding(dp(22), bars.top + dp(18), dp(22), botPad)
            bottomDockContainer.setPadding(dp(10), 0, dp(10), botPad)
            insets
        }
    }

    /**
     * Clips all photos cleanly inside rounded neon borders (zero sharp corners poking out!)
     */
    private fun applyRoundedClipAllCards() {
        applyRoundedClip(heroBannerClipBox, 14f)
        applyRoundedClip(weatherCardClipBox, 14f)
        applyRoundedClip(ivPlayerArt, 12f)
        applyRoundedClip(ivMiniArt, 10f)
        applyRoundedClip(ivFullPlayerArt, 14f)
        applyRoundedClip(btnStartStop, 10f)
        applyRoundedClip(findViewById(R.id.btnMusicSearchGo), 10f)
        applyRoundedClip(findViewById(R.id.btnStudyOpenPdf), 10f)
        applyRoundedClip(findViewById(R.id.btnSaveExam), 10f)
        applyRoundedClip(findViewById(R.id.btnAddExamAlert), 10f)
        applyRoundedClip(findViewById(R.id.btnSaveSignature), 10f)
        applyRoundedClip(findViewById(R.id.btnSaveCity), 10f)
        applyRoundedClip(findViewById(R.id.btnSaveDevProfile), 10f)
    }

    private fun applyRoundedClip(view: View, radiusDp: Float) {
        val radiusPx = radiusDp * resources.displayMetrics.density
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
            }
        }
        view.clipToOutline = true
    }

    /**
     * Removes default Material purple tint so custom Cyan-Gold neon switches shine properly
     */
    private fun fixNeonSwitchTints() {
        listOf(
            switchSmartGlow,
            switchAutoShrink,
            switchGhostMode,
            switchNightShield,
            switchShowAnime,
            switchShowTime,
            switchKeepAwake,
            switchAutoBoot
        ).forEach { sw ->
            sw.thumbTintList = null
            sw.trackTintList = null
        }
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
        loadArtSafe(ivAppCosmicBg, prefs.bgAppPhotoUri, R.drawable.bg_app_cosmic, 900, 1800)
        loadArtSafe(ivHomeHeroBanner, prefs.heroBannerPhoto

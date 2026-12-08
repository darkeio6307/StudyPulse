package com.darkeio.studypulse

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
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

    // Top bar & Tabs
    private lateinit var tvTopTitle: TextView
    private lateinit var tvTopStatusBadge: TextView
    private lateinit var tabHome: View
    private lateinit var tabStyle: View
    private lateinit var tabStudy: View
    private lateinit var tabSettings: View
    private lateinit var tvNavHome: TextView
    private lateinit var tvNavStyle: TextView
    private lateinit var tvNavStudy: TextView
    private lateinit var tvNavSettings: TextView

    // Sidebar
    private lateinit var sidebarBackdrop: FrameLayout
    private lateinit var sidebarPanel: LinearLayout
    private lateinit var ivSideDevPhoto: ImageView
    private lateinit var tvSideDevName: TextView
    private lateinit var tvSideDevHandle: TextView
    private lateinit var tvSideDevBio: TextView

    // Home Tab
    private lateinit var btnStartStop: Button
    private lateinit var tvHomeStatus: TextView
    private lateinit var tvHomeStudyTime: TextView
    private lateinit var pbHomeStudy: ProgressBar
    private lateinit var homeWeatherIcon: WeatherIconView
    private lateinit var tvHomeTemp: TextView
    private lateinit var tvHomeCity: TextView
    private lateinit var tvHomeWeatherSub: TextView
    private lateinit var tvHomeExamTitle: TextView
    private lateinit var tvHomeDaysLeft: TextView
    private lateinit var tvHomeExamDate: TextView
    private lateinit var pbHomeCountdown: ProgressBar

    // Style Tab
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
    private lateinit var etExamTitle: EditText
    private lateinit var btnPickExamDate: Button
    private lateinit var btnGoal2h: TextView
    private lateinit var btnGoal4h: TextView
    private lateinit var btnGoal6h: TextView
    private lateinit var btnSubAll: TextView
    private lateinit var btnSubPhy: TextView
    private lateinit var btnSubChem: TextView
    private lateinit var btnSubMath: TextView
    private lateinit var etHubFormulaSearch: EditText
    private lateinit var tvHubFormulaResult: TextView
    private lateinit var etHubScratchpad: EditText

    // Settings Tab
    private lateinit var tvPermStatus: TextView
    private lateinit var btnOverlayPerm: Button
    private lateinit var btnAccessibilityPerm: Button
    private lateinit var btnLocationPerm: Button
    private lateinit var btnMusicPerm: Button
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

    private val mediaPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            when (pickingMode) {
                "study_gif" -> {
                    prefs.studyGifUri = uri.toString()
                    Toast.makeText(this, "Study Anime GIF set!", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "music_gif" -> {
                    prefs.musicGifUri = uri.toString()
                    Toast.makeText(this, "Music Anime GIF set!", Toast.LENGTH_SHORT).show()
                    notifyOverlayRefresh()
                }
                "dev_photo" -> {
                    prefs.devPhotoUri = uri.toString()
                    renderDeveloperProfile()
                    Toast.makeText(this, "Developer photo updated!", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(this, "GPS Weather active!", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
        } else {
            Toast.makeText(this, "Auto-IP weather layer active rahega", Toast.LENGTH_SHORT).show()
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
        setupNavigationAndSidebar()
        setupHomeAndStyleListeners()
        setupStudyAndSettingsListeners()
        setupBackNavigation()
        requestNotificationPermissionIfNeeded()
        schedulePeriodicWidgetRefresh()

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
    }

    override fun onDestroy() {
        weatherManager.shutdown()
        super.onDestroy()
    }

    private fun bindViews() {
        tvTopTitle = findViewById(R.id.tvTopTitle)
        tvTopStatusBadge = findViewById(R.id.tvTopStatusBadge)
        tabHome = findViewById(R.id.tabHome)
        tabStyle = findViewById(R.id.tabStyle)
        tabStudy = findViewById(R.id.tabStudy)
        tabSettings = findViewById(R.id.tabSettings)
        tvNavHome = findViewById(R.id.tvNavHome)
        tvNavStyle = findViewById(R.id.tvNavStyle)
        tvNavStudy = findViewById(R.id.tvNavStudy)
        tvNavSettings = findViewById(R.id.tvNavSettings)

        sidebarBackdrop = findViewById(R.id.sidebarBackdrop)
        sidebarPanel = findViewById(R.id.sidebarPanel)
        ivSideDevPhoto = findViewById(R.id.ivSideDevPhoto)
        tvSideDevName = findViewById(R.id.tvSideDevName)
        tvSideDevHandle = findViewById(R.id.tvSideDevHandle)
        tvSideDevBio = findViewById(R.id.tvSideDevBio)

        btnStartStop = findViewById(R.id.btnStartStop)
        tvHomeStatus = findViewById(R.id.tvHomeStatus)
        tvHomeStudyTime = findViewById(R.id.tvHomeStudyTime)
        pbHomeStudy = findViewById(R.id.pbHomeStudy)
        homeWeatherIcon = findViewById(R.id.homeWeatherIcon)
        tvHomeTemp = findViewById(R.id.tvHomeTemp)
        tvHomeCity = findViewById(R.id.tvHomeCity)
        tvHomeWeatherSub = findViewById(R.id.tvHomeWeatherSub)
        tvHomeExamTitle = findViewById(R.id.tvHomeExamTitle)
        tvHomeDaysLeft = findViewById(R.id.tvHomeDaysLeft)
        tvHomeExamDate = findViewById(R.id.tvHomeExamDate)
        pbHomeCountdown = findViewById(R.id.pbHomeCountdown)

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

        etExamTitle = findViewById(R.id.etExamTitle)
        btnPickExamDate = findViewById(R.id.btnPickExamDate)
        btnGoal2h = findViewById(R.id.btnGoal2h)
        btnGoal4h = findViewById(R.id.btnGoal4h)
        btnGoal6h = findViewById(R.id.btnGoal6h)
        btnSubAll = findViewById(R.id.btnSubAll)
        btnSubPhy = findViewById(R.id.btnSubPhy)
        btnSubChem = findViewById(R.id.btnSubChem)
        btnSubMath = findViewById(R.id.btnSubMath)
        etHubFormulaSearch = findViewById(R.id.etHubFormulaSearch)
        tvHubFormulaResult = findViewById(R.id.tvHubFormulaResult)
        etHubScratchpad = findViewById(R.id.etHubScratchpad)

        tvPermStatus = findViewById(R.id.tvPermStatus)
        btnOverlayPerm = findViewById(R.id.btnOverlayPerm)
        btnAccessibilityPerm = findViewById(R.id.btnAccessibilityPerm)
        btnLocationPerm = findViewById(R.id.btnLocationPerm)
        btnMusicPerm = findViewById(R.id.btnMusicPerm)
        btnBatteryPerm = findViewById(R.id.btnBatteryPerm)
        switchAutoBoot = findViewById(R.id.switchAutoBoot)
        etManualCity = findViewById(R.id.etManualCity)
        ivSettingsDevPhoto = findViewById(R.id.ivSettingsDevPhoto)
        etDevName = findViewById(R.id.etDevName)
        etDevHandle = findViewById(R.id.etDevHandle)
        etDevBio = findViewById(R.id.etDevBio)
        tvFooterWatermark = findViewById(R.id.tvFooterWatermark)
    }

    private fun setupNavigationAndSidebar() {
        findViewById<View>(R.id.navHome).setOnClickListener { switchTab(0) }
        findViewById<View>(R.id.navStyle).setOnClickListener { switchTab(1) }
        findViewById<View>(R.id.navStudy).setOnClickListener { switchTab(2) }
        findViewById<View>(R.id.navSettings).setOnClickListener { switchTab(3) }

        findViewById<View>(R.id.btnOpenSidebar).setOnClickListener { openSidebar() }
        sidebarBackdrop.setOnClickListener { closeSidebar() }
        sidebarPanel.setOnClickListener { }

        findViewById<View>(R.id.btnModeExam).setOnClickListener {
            prefs.showAnime = false
            prefs.keepScreenAwake = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Exam Focus Mode activated!", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeNight).setOnClickListener {
            prefs.nightShieldEnabled = true
            prefs.ghostModeEnabled = true
            prefs.keepScreenAwake = true
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Night Reading Mode activated!", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnModeMusic).setOnClickListener {
            prefs.showAnime = true
            prefs.smartGlowEnabled = true
            prefs.nightShieldEnabled = false
            prefs.ghostModeEnabled = false
            notifyOverlayRefresh()
            syncUiState()
            closeSidebar()
            Toast.makeText(this, "Music Chill Mode activated!", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnSideWeather).setOnClickListener {
            closeSidebar()
            showDetailedWeatherDialog()
        }

        findViewById<View>(R.id.btnSideWidgetsInfo).setOnClickListener {
            closeSidebar()
            showWidgetsGuideDialog()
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
        tabStyle.visibility = if (index == 1) View.VISIBLE else View.GONE
        tabStudy.visibility = if (index == 2) View.VISIBLE else View.GONE
        tabSettings.visibility = if (index == 3) View.VISIBLE else View.GONE

        val activeColor = Color.parseColor("#38BDF8")
        val idleColor = Color.parseColor("#94A3B8")
        tvNavHome.setTextColor(if (index == 0) activeColor else idleColor)
        tvNavStyle.setTextColor(if (index == 1) activeColor else idleColor)
        tvNavStudy.setTextColor(if (index == 2) activeColor else idleColor)
        tvNavSettings.setTextColor(if (index == 3) activeColor else idleColor)

        tvTopTitle.text = when (index) {
            0 -> "StudyPulse v3"
            1 -> "Style & Effects"
            2 -> "Study Hub"
            else -> "Settings & Profile"
        }
    }

    private fun openSidebar() {
        if (sidebarBackdrop.visibility == View.VISIBLE) return
        renderDeveloperProfile()
        sidebarBackdrop.visibility = View.VISIBLE
        sidebarPanel.translationX = -resources.displayMetrics.density * 300f
        sidebarPanel.animate()
            .translationX(0f)
            .setDuration(230L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun closeSidebar() {
        if (sidebarBackdrop.visibility != View.VISIBLE) return
        sidebarPanel.animate()
            .translationX(-resources.displayMetrics.density * 300f)
            .setDuration(180L)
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

    private fun setupHomeAndStyleListeners() {
        findViewById<View>(R.id.cardHomeWeather).setOnClickListener {
            showDetailedWeatherDialog()
        }
        findViewById<View>(R.id.btnRefreshWeather).setOnClickListener {
            Toast.makeText(this, "Refreshing weather...", Toast.LENGTH_SHORT).show()
            fetchAndDisplayWeather()
        }
        findViewById<View>(R.id.cardHomeCountdown).setOnClickListener {
            switchTab(2)
        }

        btnStartStop.setOnClickListener {
            if (!prefs.termsAccepted) {
                showTermsDialog(mandatory = true)
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Pehle 'Display Over Apps' allow karein!", Toast.LENGTH_SHORT).show()
                switchTab(3)
                btnOverlayPerm.performClick()
                return@setOnClickListener
            }
            if (OverlayService.isRunning) {
                prefs.overlayWasRunning = false
                stopService(Intent(this, OverlayService::class.java))
                Toast.makeText(this, "StudyPulse stopped", Toast.LENGTH_SHORT).show()
            } else {
                prefs.overlayWasRunning = true
                ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
                Toast.makeText(this, "StudyPulse v3 active!", Toast.LENGTH_SHORT).show()
            }
            btnStartStop.postDelayed({
                syncUiState()
                WidgetRefreshHelper.refreshAllWidgets(this)
            }, 250L)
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
            Toast.makeText(this, "Built-in Anime Chibi restored!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupStudyAndSettingsListeners() {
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
            Toast.makeText(this, "Board Countdown updated!", Toast.LENGTH_SHORT).show()
        }

        btnGoal2h.setOnClickListener { setDailyGoal(120) }
        btnGoal4h.setOnClickListener { setDailyGoal(240) }
        btnGoal6h.setOnClickListener { setDailyGoal(360) }

        btnSubAll.setOnClickListener { selectSubject("ALL") }
        btnSubPhy.setOnClickListener { selectSubject("PHY") }
        btnSubChem.setOnClickListener { selectSubject("CHEM") }
        btnSubMath.setOnClickListener { selectSubject("MATH") }

        etHubFormulaSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                tvHubFormulaResult.text = PrefsManager.searchFormulas(s?.toString() ?: "", selectedSubject)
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

        btnOverlayPerm.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btnAccessibilityPerm.setOnClickListener {
            Toast.makeText(this, "Installed Apps me 'StudyPulse Instant Circle Search' ON karein", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (_: Exception) {
            }
        }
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
        btnBatteryPerm.setOnClickListener { requestIgnoreBatteryOptimization() }

        switchAutoBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoStartOnBoot = isChecked
        }

        findViewById<View>(R.id.btnSaveCity).setOnClickListener {
            val city = etManualCity.text.toString().trim()
            prefs.manualCity = city
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            Toast.makeText(
                this,
                if (city.isEmpty()) "Auto GPS/IP Weather enabled" else "Weather set to $city",
                Toast.LENGTH_SHORT
            ).show()
        }

        findViewById<View>(R.id.btnClearCity).setOnClickListener {
            etManualCity.setText("")
            prefs.manualCity = ""
            fetchAndDisplayWeather()
            notifyOverlayRefresh()
            Toast.makeText(this, "Switched to Auto GPS + IP Weather", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(this, "Developer profile saved!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleWidgetLaunchIntent(intent: Intent?) {
        val actionTag = intent?.getStringExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION) ?: return
        intent.removeExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION)

        when (actionTag) {
            WidgetRefreshHelper.ACTION_OPEN_CLOCK -> {
                openSystemClockApp()
            }
            WidgetRefreshHelper.ACTION_OPEN_WEATHER -> {
                switchTab(0)
                fetchAndDisplayWeather()
                showDetailedWeatherDialog()
            }
            WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB -> {
                switchTab(2)
            }
            WidgetRefreshHelper.ACTION_OPEN_HOME -> {
                switchTab(0)
            }
        }
    }

    private fun openSystemClockApp() {
        try {
            val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(showAlarms)
            finish()
            return
        } catch (_: Exception) {
        }

        val clockPkgs = listOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.transsion.deskclock"
        )
        for (pkg in clockPkgs) {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                startActivity(launch)
                finish()
                return
            }
        }
        Toast.makeText(this, "Phone Clock app open nahi ho saka", Toast.LENGTH_SHORT).show()
    }

    private fun fetchAndDisplayWeather() {
        prefs.getCachedWeather()?.let { bindWeatherUi(it) }
        weatherManager.fetchRealTimeWeather { fresh ->
            if (fresh != null) {
                bindWeatherUi(fresh)
                WidgetRefreshHelper.refreshAllWidgets(this)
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

            Last Synced: $updated (3-Layer Smart Weather)
            """.trimIndent()
        } else {
            "Weather data abhi sync ho raha hai. Internet ON rakhein aur Refresh dabayein."
        }

        AlertDialog.Builder(this)
            .setTitle("Live Weather Details")
            .setMessage(msg)
            .setPositiveButton("Refresh Now") { _, _ ->
                fetchAndDisplayWeather()
                Toast.makeText(this, "Syncing latest weather...", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showWidgetsGuideDialog() {
        val msg = """
            StudyPulse v3 me 3 Pro Home Screen Widgets hain:

            1. StudyPulse Neon Clock & Weather
               • Clock side tap -> Phone Clock / Alarm khulega
               • Weather side tap -> Full Weather Report khulega

            2. StudyPulse Board Countdown
               • Live UP Board Exam Days Left + Progress bar

            3. StudyPulse Study Focus
               • Today's Study Time + 1-Tap Pill Start/Stop

            Kaise lagayein:
            Home Screen par khaali jagah Long-Press karein -> Widgets -> StudyPulse -> drag karke home screen par rakh dein!
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("3 Home Screen Widgets Guide")
            .setMessage(msg)
            .setPositiveButton("Got it", null)
            .show()
    }

    private fun showAboutDeveloperDialog() {
        val msg = """
            App: StudyPulse v3.0 Pro
            Developer: ${prefs.devName} (${prefs.devHandle})

            Bio:
            ${prefs.devBio}

            Highlights:
            • Native Kotlin Zero-Lag Engine
            • Dual-Tone Neon Pill + 10s Auto-Shrink
            • Smart Glow (Only on Music / Timer / Charging)
            • Instant No-Popup Circle to Search
            • 3-Layer Real-Time Weather & 3 Home Widgets
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("About Developer")
            .setMessage(msg)
            .setPositiveButton("Edit Profile") { _, _ -> switchTab(3) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showTermsDialog(mandatory: Boolean) {
        val message = """
            Welcome to StudyPulse v3!
            Developer: ${prefs.devName} (${prefs.devHandle})

            1. Purpose
            Personal educational floating companion for PDF reading, live clock, 3-layer weather, board countdown widgets, music controls, and instant Circle to Search.

            2. Privacy & Permissions
            • Overlay: Renders floating pill, night shield, and study panel.
            • Accessibility: Used strictly on-demand when you circle an area to capture it without repeated popups. No keystrokes or private messages are collected.
            • Location: Fetches local temperature via Open-Meteo.
            • Notification Access: Detects active songs for beat animation & media buttons.

            3. Intellectual Property
            © 2026 ${prefs.devHandle} (${prefs.devName}). All rights reserved.
        """.trimIndent()

        val builder = AlertDialog.Builder(this)
            .setTitle("Terms & Conditions • StudyPulse")
            .setMessage(message)
            .setCancelable(!mandatory)

        if (mandatory) {
            builder.setPositiveButton("I Agree & Continue") { dialog, _ ->
                prefs.termsAccepted = true
                dialog.dismiss()
            }
            builder.setNegativeButton("Decline & Exit") { _, _ -> finishAffinity() }
        } else {
            builder.setPositiveButton("Close", null)
        }
        builder.show()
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
        styleChip(btnSubAll, sub == "ALL")
        styleChip(btnSubPhy, sub == "PHY")
        styleChip(btnSubChem, sub == "CHEM")
        styleChip(btnSubMath, sub == "MATH")
        tvHubFormulaResult.text = PrefsManager.searchFormulas(etHubFormulaSearch.text.toString(), selectedSubject)
    }

    private fun styleChip(view: TextView, active: Boolean) {
        view.setBackgroundColor(Color.parseColor(if (active) "#1E3A5F" else "#0F172A"))
        view.setTextColor(Color.parseColor(if (active) "#38BDF8" else "#F8FAFC"))
    }

    private fun renderDeveloperProfile() {
        tvSideDevName.text = prefs.devName
        tvSideDevHandle.text = prefs.devHandle
        tvSideDevBio.text = prefs.devBio
        tvFooterWatermark.text = "StudyPulse v3.0 • Crafted by ${prefs.devHandle} (${prefs.devName})"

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
        tvTopStatusBadge.text = if (running) "● ACTIVE" else "● OFF"
        tvTopStatusBadge.setTextColor(Color.parseColor(if (running) "#22C55E" else "#94A3B8"))
        tvHomeStatus.text = if (running) "Floating Pill is LIVE over your screen" else "Tap Start to launch over PDFs"
        btnStartStop.text = if (running) "Stop Floating StudyPulse" else "Start Floating StudyPulse"

        // Study progress
        val studiedMin = (prefs.getTodayStudySeconds() / 60L).toInt()
        val hrs = studiedMin / 60
        val mins = studiedMin % 60
        val goalMin = prefs.dailyGoalMinutes
        val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
        tvHomeStudyTime.text = "${hrs}h ${String.format(Locale.ENGLISH, "%02d", mins)}m / ${goalMin / 60}h goal ($pct%)"
        pbHomeStudy.progress = pct
        styleChip(btnGoal2h, goalMin == 120)
        styleChip(btnGoal4h, goalMin == 240)
        styleChip(btnGoal6h, goalMin == 360)

        // Countdown
        val daysLeft = prefs.getDaysUntilExam()
        tvHomeExamTitle.text = prefs.boardExamTitle
        tvHomeDaysLeft.text = "$daysLeft ${if (daysLeft == 1) "Day" else "Days"}"
        tvHomeExamDate.text = "Target: ${prefs.getFormattedExamDate()} • Tap to edit"
        pbHomeCountdown.progress = prefs.getCountdownProgress()

        if (etExamTitle.text.isNullOrEmpty()) etExamTitle.setText(prefs.boardExamTitle)
        btnPickExamDate.text = "Date: ${prefs.getFormattedExamDate()}"

        // Style switches
        switchSmartGlow.isChecked = prefs.smartGlowEnabled
        switchAutoShrink.isChecked = prefs.autoShrinkEnabled
        updateShrinkChips()
        switchGhostMode.isChecked = prefs.ghostModeEnabled
        switchNightShield.isChecked = prefs.nightShieldEnabled
        switchShowAnime.isChecked = prefs.showAnime
        switchShowTime.isChecked = prefs.showTime
        switchKeepAwake.isChecked = prefs.keepScreenAwake

        // Formulas & Scratchpad
        selectSubject(selectedSubject)
        if (etHubScratchpad.text.toString() != prefs.scratchpadText) {
            etHubScratchpad.setText(prefs.scratchpadText)
        }

        // Permissions
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAcc = isAccessibilityEnabled()
        val hasLoc = hasLocationPermission()
        val hasMusic = isNotificationServiceEnabled()
        val hasBattery = isIgnoringBatteryOptimizations()

        tvPermStatus.text = buildString {
            append(if (hasOverlay) "✓ Overlay" else "✗ Overlay")
            append("  •  ")
            append(if (hasAcc) "✓ Instant Circle" else "✗ Circle")
            append("\n")
            append(if (hasLoc) "✓ GPS Weather" else "○ Auto-IP Weather")
            append("  •  ")
            append(if (hasMusic) "✓ Music" else "✗ Music")
            append("  •  ")
            append(if (hasBattery) "✓ Anti-Kill" else "✗ Battery")
        }

        btnOverlayPerm.text = if (hasOverlay) "Display Over Apps (Allowed ✓)" else "Allow Display Over Apps"
        btnAccessibilityPerm.text = if (hasAcc) "Instant Circle Search (Allowed ✓)" else "Allow Instant Circle Search (No Popup)"
        btnLocationPerm.text = if (hasLoc) "GPS Location Weather (Allowed ✓)" else "Allow Real-Time Weather (Location)"
        btnMusicPerm.text = if (hasMusic) "Music Detection (Allowed ✓)" else "Allow Music Detection & Control"
        btnBatteryPerm.text = if (hasBattery) "Battery Unrestricted (Allowed ✓)" else "Bypass Battery Kill (Unrestricted)"
        switchAutoBoot.isChecked = prefs.autoStartOnBoot

        if (etManualCity.text.isNullOrEmpty() && prefs.manualCity.isNotEmpty()) {
            etManualCity.setText(prefs.manualCity)
        }
        if (etDevName.text.isNullOrEmpty()) etDevName.setText(prefs.devName)
        if (etDevHandle.text.isNullOrEmpty()) etDevHandle.setText(prefs.devHandle)
        if (etDevBio.text.isNullOrEmpty()) etDevBio.setText(prefs.devBio)

        renderDeveloperProfile()
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimization() {
        try {
            if (!isIgnoringBatteryOptimizations()) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Battery already Unrestricted hai! Ab Recent Apps me lock laga dein.", Toast.LENGTH_LONG).show()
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
            val intent = Intent(this, BootReceiver::class.java).apply {
                action = BootReceiver.ACTION_REFRESH_WIDGETS
            }
            val pi = PendingIntent.getBroadcast(
                this,
                501,
                intent,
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
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }
}

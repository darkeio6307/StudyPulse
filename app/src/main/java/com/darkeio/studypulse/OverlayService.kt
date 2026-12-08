package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PrefsManager
    private lateinit var weatherManager: WeatherManager
    private lateinit var themedInflater: LayoutInflater
    private val mainHandler = Handler(Looper.getMainLooper())

    // 1. Pill Views
    private var pillView: View? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var expandedPillGroup: View? = null
    private var neonPillFrame: NeonPillFrameLayout? = null
    private var miniPillGroup: NeonPillFrameLayout? = null
    private var edgeHandle: View? = null
    private var animeContainer: View? = null
    private var animeChibiView: AnimeChibiView? = null
    private var animeGifView: ImageView? = null
    private var timeRow: View? = null
    private var tvTime: TextView? = null
    private var tvAmPm: TextView? = null
    private var tvDate: TextView? = null
    private var musicBeatView: MusicBeatView? = null
    private var weatherIconView: WeatherIconView? = null
    private var tvWeatherTemp: TextView? = null
    private var tvMiniTime: TextView? = null
    private var tvMiniTemp: TextView? = null

    private var isCollapsed = false
    private var isMiniMode = false
    private var isCharging = false

    // 2. Bottom Drag-to-Close × Zone & Night Reading Shield
    private var closeZoneView: CloseZoneView? = null
    private var isHoveringClose = false
    private var nightShieldView: View? = null

    // 3. Study Drawer Views
    private var drawerView: View? = null
    private var tvTrackTitle: TextView? = null
    private var btnPlayPause: ImageView? = null
    private var tvStopwatch: TextView? = null
    private var btnTimerStartPause: TextView? = null
    private var btnToggleAnime: TextView? = null
    private var btnToggleAwake: TextView? = null
    private var btnToggleGhost: TextView? = null
    private var btnToggleNight: TextView? = null

    // 4. Circle Selection View
    private var circleView: CircleOverlayView? = null

    // 5. Timers
    private val autoShrinkRunnable = Runnable {
        if (prefs.autoShrinkEnabled && !isCollapsed && !isMiniMode && drawerView == null && circleView == null) {
            setMiniMode(true)
        }
    }

    private val weatherRefreshRunnable = object : Runnable {
        override fun run() {
            refreshWeatherNow()
            mainHandler.postDelayed(this, 20 * 60 * 1000L)
        }
    }

    private var stopwatchRunning = false
    private var stopwatchSeconds = 0L
    private val stopwatchTicker = object : Runnable {
        override fun run() {
            if (stopwatchRunning) {
                stopwatchSeconds++
                updateStopwatchLabel()
                if (stopwatchSeconds % 60L == 0L) {
                    prefs.addStudySeconds(60L)
                    WidgetRefreshHelper.refreshAllWidgets(this@OverlayService)
                }
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private val mediaStateListener: (Boolean, String) -> Unit = { playing, track ->
        mainHandler.post {
            applyMusicUi(playing, track)
            updateSmartGlowState()
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> updateClockText()
                Intent.ACTION_POWER_CONNECTED -> {
                    isCharging = true
                    updateSmartGlowState()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    isCharging = false
                    updateSmartGlowState()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        prefs = PrefsManager(this)
        prefs.overlayWasRunning = true
        weatherManager = WeatherManager(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        themedInflater = LayoutInflater.from(ContextThemeWrapper(this, R.style.Theme_StudyPulse))

        isCharging = checkInitialChargingState()

        startOverlayForeground()
        createFloatingPill()
        registerSystemReceiver()
        MediaListenerService.addListener(mediaStateListener)
        prefs.getCachedWeather()?.let { applyWeatherToPill(it) }
        mainHandler.post(weatherRefreshRunnable)
        WidgetRefreshHelper.refreshAllWidgets(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH_UI -> {
                applyPreferencesToPill()
                refreshWeatherNow()
                if (!prefs.autoShrinkEnabled && isMiniMode) {
                    setMiniMode(false)
                } else {
                    scheduleAutoShrink()
                }
            }
            ACTION_CAPTURE_READY -> {
                val path = intent.getStringExtra(EXTRA_IMAGE_PATH)
                pillView?.visibility = View.VISIBLE
                if (path != null) {
                    val file = File(path)
                    if (file.exists()) launchGoogleLensDirect(file)
                }
                scheduleAutoShrink()
            }
            ACTION_CAPTURE_CANCELLED -> {
                pillView?.visibility = View.VISIBLE
                scheduleAutoShrink()
            }
            ACTION_STOP_SERVICE -> {
                prefs.overlayWasRunning = false
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun checkInitialChargingState(): Boolean {
        return try {
            val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (_: Exception) {
            false
        }
    }

    private fun updateSmartGlowState() {
        val shouldGlow = prefs.smartGlowEnabled &&
            (MediaListenerService.isPlaying || stopwatchRunning || isCharging)
        neonPillFrame?.setGlowActive(shouldGlow)
        miniPillGroup?.setGlowActive(shouldGlow)
    }

    private fun scheduleAutoShrink() {
        mainHandler.removeCallbacks(autoShrinkRunnable)
        if (prefs.autoShrinkEnabled && !isCollapsed && !isMiniMode && drawerView == null && circleView == null) {
            mainHandler.postDelayed(autoShrinkRunnable, prefs.autoShrinkSeconds * 1000L)
        }
    }

    private fun cancelAutoShrink() {
        mainHandler.removeCallbacks(autoShrinkRunnable)
    }

    private fun refreshWeatherNow() {
        weatherManager.fetchRealTimeWeather { data ->
            if (data != null) {
                applyWeatherToPill(data)
                WidgetRefreshHelper.refreshAllWidgets(this)
            }
        }
    }

    private fun applyWeatherToPill(data: WeatherData) {
        tvWeatherTemp?.text = "${data.tempC}°C"
        tvMiniTemp?.text = "${data.tempC}°"
        weatherIconView?.updateWeather(data.weatherCode, data.isDay)
    }

    private fun startOverlayForeground() {
        val channelId = "studypulse_overlay"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "StudyPulse Active Overlay",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("StudyPulse v3 Active")
            .setContentText("Long-press for Circle Search • Drag to × to close")
            .setSmallIcon(R.drawable.ic_clock)
            .setContentIntent(openAppIntent)
            .addAction(R.drawable.ic_close, "Stop", stopIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun registerSystemReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingPill() {
        val view = themedInflater.inflate(R.layout.layout_overlay_pill, null)
        pillView = view

        expandedPillGroup = view.findViewById(R.id.expandedPillGroup)
        neonPillFrame = view.findViewById(R.id.neonPillFrame)
        miniPillGroup = view.findViewById(R.id.miniPillGroup)
        miniPillGroup?.setShowTopHandle(false)
        edgeHandle = view.findViewById(R.id.edgeHandle)
        animeContainer = view.findViewById(R.id.animeContainer)
        animeChibiView = view.findViewById(R.id.animeChibiView)
        animeGifView = view.findViewById(R.id.animeGifView)
        timeRow = view.findViewById(R.id.timeRow)
        tvTime = view.findViewById(R.id.tvTime)
        tvAmPm = view.findViewById(R.id.tvAmPm)
        tvDate = view.findViewById(R.id.tvDate)
        musicBeatView = view.findViewById(R.id.musicBeatView)
        weatherIconView = view.findViewById(R.id.weatherIconView)
        tvWeatherTemp = view.findViewById(R.id.tvWeatherTemp)
        tvMiniTime = view.findViewById(R.id.tvMiniTime)
        tvMiniTemp = view.findViewById(R.id.tvMiniTemp)

        val screenW = resources.displayMetrics.widthPixels
        var baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (prefs.keepScreenAwake) {
            baseFlags = baseFlags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - dp(290)) / 2).coerceAtLeast(dp(8))
            y = dp(90)
        }
        pillParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var lastX = 0f
        var moved = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!moved) {
                longPressTriggered = true
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                startCircleSelectionOverlay()
            }
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    lastX = event.rawX
                    moved = false
                    longPressTriggered = false
                    isHoveringClose = false
                    view.alpha = 1f
                    cancelAutoShrink()
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, 450L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (!moved && (abs(dx) > 12 || abs(dy) > 12)) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                        showCloseZone()
                    }
                    if (moved && !longPressTriggered) {
                        val vx = event.rawX - lastX
                        lastX = event.rawX
                        animeChibiView?.setDragTilt(vx * 0.9f)
                        animeGifView?.rotation = (vx * 0.6f).coerceIn(-16f, 16f)

                        val metrics = resources.displayMetrics
                        params.x = (startX + dx).coerceIn(-dp(12), metrics.widthPixels - dp(40))
                        params.y = (startY + dy).coerceIn(dp(20), metrics.heightPixels - dp(60))
                        safeUpdateView(view, params)

                        // Check proximity to bottom center × close zone
                        val zoneCenterX = metrics.widthPixels / 2f
                        val zoneCenterY = metrics.heightPixels - dp(72).toFloat()
                        val dist = hypot(
                            (event.rawX - zoneCenterX).toDouble(),
                            (event.rawY - zoneCenterY).toDouble()
                        )
                        val nowHovering = dist < dp(78)
                        if (nowHovering != isHoveringClose) {
                            isHoveringClose = nowHovering
                            closeZoneView?.setHovered(nowHovering)
                            if (nowHovering) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    animeGifView?.animate()?.rotation(0f)?.setDuration(220)?.start()
                    hideCloseZone()

                    if (moved && isHoveringClose && !longPressTriggered) {
                        prefs.overlayWasRunning = false
                        Toast.makeText(this, "StudyPulse closed", Toast.LENGTH_SHORT).show()
                        stopSelf()
                        return@setOnTouchListener true
                    }

                    applyGhostAlpha()

                    if (!longPressTriggered) {
                        if (!moved) {
                            // Floating Pill taps NEVER launch external apps (only widgets do)
                            when {
                                isCollapsed -> {
                                    setCollapsedState(false)
                                    scheduleAutoShrink()
                                }
                                isMiniMode -> {
                                    setMiniMode(false)
                                }
                                else -> {
                                    openStudyDrawer()
                                }
                            }
                        } else {
                            if (isCollapsed) {
                                snapHandleToNearestEdge()
                            } else if (isMiniMode) {
                                snapMiniPillToNearestEdge()
                            } else {
                                scheduleAutoShrink()
                            }
                        }
                    }
                    true
                }

                else -> false
            }
        }

        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
        }

        updateClockText()
        applyPreferencesToPill()
        applyMusicUi(MediaListenerService.isPlaying, MediaListenerService.currentTrack)
        scheduleAutoShrink()
    }

    // ===================== BOTTOM × CLOSE ZONE =====================

    private fun showCloseZone() {
        if (closeZoneView != null) return
        val zone = CloseZoneView(this)
        closeZoneView = zone

        val size = dp(74)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(36)
        }

        try {
            windowManager.addView(zone, params)
            zone.translationY = dp(80).toFloat()
            zone.alpha = 0f
            zone.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(180L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } catch (_: Exception) {
            closeZoneView = null
        }
    }

    private fun hideCloseZone() {
        val zone = closeZoneView ?: return
        closeZoneView = null
        safeRemoveView(zone)
    }

    // ===================== NIGHT READING SHIELD =====================

    private fun syncNightShield() {
        if (prefs.nightShieldEnabled) {
            if (nightShieldView != null) return
            val shield = View(this).apply {
                setBackgroundColor(Color.parseColor("#24FF9E2C"))
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            try {
                windowManager.addView(shield, params)
                nightShieldView = shield
            } catch (_: Exception) {
            }
        } else {
            val shield = nightShieldView ?: return
            nightShieldView = null
            safeRemoveView(shield)
        }
    }

    private fun applyGhostAlpha() {
        pillView?.alpha = if (prefs.ghostModeEnabled && drawerView == null) 0.42f else 1f
    }

    private fun setMiniMode(mini: Boolean) {
        if (isMiniMode == mini || isCollapsed) return
        isMiniMode = mini
        val view = pillView ?: return
        val params = pillParams ?: return

        if (mini) {
            cancelAutoShrink()
            expandedPillGroup?.visibility = View.GONE
            miniPillGroup?.visibility = View.VISIBLE
            snapMiniPillToNearestEdge()
            miniPillGroup?.apply {
                scaleX = 0.85f
                scaleY = 0.85f
                alpha = 0.4f
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200L).start()
            }
        } else {
            miniPillGroup?.visibility = View.GONE
            expandedPillGroup?.visibility = View.VISIBLE
            val screenW = resources.displayMetrics.widthPixels
            val maxSafeX = (screenW - dp(296)).coerceAtLeast(dp(6))
            params.x = params.x.coerceIn(dp(6), maxSafeX)
            safeUpdateView(view, params)
            expandedPillGroup?.apply {
                scaleX = 0.9f
                scaleY = 0.9f
                alpha = 0.5f
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200L).start()
            }
            scheduleAutoShrink()
        }
        updateSmartGlowState()
    }

    private fun snapMiniPillToNearestEdge() {
        val params = pillParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        params.x = if (params.x + dp(55) < screenW / 2) dp(6) else (screenW - dp(104)).coerceAtLeast(dp(6))
        pillView?.let { safeUpdateView(it, params) }
    }

    private fun updateClockText() {
        val now = Date()
        val formattedTime = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
        tvTime?.text = formattedTime
        tvMiniTime?.text = formattedTime
        tvAmPm?.text = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        tvDate?.text = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now)
    }

    private fun applyPreferencesToPill() {
        animeContainer?.visibility = if (prefs.showAnime) View.VISIBLE else View.GONE
        timeRow?.visibility = if (prefs.showTime) View.VISIBLE else View.GONE

        val params = pillParams
        val view = pillView
        if (params != null && view != null) {
            if (prefs.keepScreenAwake) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            } else {
                params.flags = params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
            }
            safeUpdateView(view, params)
        }

        applyGhostAlpha()
        syncNightShield()
        updateSmartGlowState()
        loadAnimeVisual(MediaListenerService.isPlaying)
        updateDrawerToggleLabels()
    }

    private fun applyMusicUi(playing: Boolean, track: String) {
        tvTrackTitle?.text = track
        btnPlayPause?.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)

        if (playing) {
            tvDate?.visibility = View.GONE
            musicBeatView?.visibility = View.VISIBLE
            musicBeatView?.setActive(true)
        } else {
            musicBeatView?.setActive(false)
            musicBeatView?.visibility = View.GONE
            tvDate?.visibility = View.VISIBLE
        }

        animeChibiView?.setMusicMode(playing)
        loadAnimeVisual(playing)
    }

    private fun loadAnimeVisual(playing: Boolean) {
        if (!prefs.showAnime) return
        val gifUriStr = if (playing) prefs.musicGifUri ?: prefs.studyGifUri else prefs.studyGifUri
        val gifImg = animeGifView ?: return
        val chibi = animeChibiView ?: return

        if (gifUriStr.isNullOrBlank()) {
            gifImg.visibility = View.GONE
            chibi.visibility = View.VISIBLE
        } else {
            chibi.visibility = View.GONE
            gifImg.visibility = View.VISIBLE
            try {
                Glide.with(applicationContext).load(Uri.parse(gifUriStr)).into(gifImg)
            } catch (_: Exception) {
                gifImg.visibility = View.GONE
                chibi.visibility = View.VISIBLE
            }
        }
    }

    private fun setCollapsedState(collapse: Boolean) {
        isCollapsed = collapse
        if (collapse) {
            cancelAutoShrink()
            isMiniMode = false
            expandedPillGroup?.visibility = View.GONE
            miniPillGroup?.visibility = View.GONE
            edgeHandle?.visibility = View.VISIBLE
            snapHandleToNearestEdge()
        } else {
            edgeHandle?.visibility = View.GONE
            miniPillGroup?.visibility = View.GONE
            expandedPillGroup?.visibility = View.VISIBLE
            val params = pillParams ?: return
            val screenW = resources.displayMetrics.widthPixels
            params.x = ((screenW - dp(290)) / 2).coerceAtLeast(dp(8))
            pillView?.let { safeUpdateView(it, params) }
        }
    }

    private fun snapHandleToNearestEdge() {
        val params = pillParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        params.x = if (params.x + dp(30) < screenW / 2) 0 else screenW - dp(12)
        pillView?.let { safeUpdateView(it, params) }
    }

    // ===================== SIDE-ANIMATED STUDY DRAWER =====================

    private fun openStudyDrawer() {
        if (drawerView != null) {
            closeStudyDrawer()
            return
        }
        cancelAutoShrink()
        pillView?.alpha = 1f

        val view = themedInflater.inflate(R.layout.layout_study_drawer, null)
        drawerView = view

        val backdrop = view.findViewById<FrameLayout>(R.id.drawerBackdrop)
        val panel = view.findViewById<LinearLayout>(R.id.drawerPanel)
        val btnClose = view.findViewById<ImageView>(R.id.btnCloseDrawer)
        val btnCircle = view.findViewById<View>(R.id.btnCircleSearch)
        btnToggleAnime = view.findViewById(R.id.btnToggleAnime)
        btnToggleAwake = view.findViewById(R.id.btnToggleAwake)
        tvTrackTitle = view.findViewById(R.id.tvTrackTitle)
        val btnPrev = view.findViewById<View>(R.id.btnPrev)
        btnPlayPause = view.findViewById(R.id.btnPlayPause)
        val btnNext = view.findViewById<View>(R.id.btnNext)
        tvStopwatch = view.findViewById(R.id.tvStopwatch)
        btnTimerStartPause = view.findViewById(R.id.btnTimerStartPause)
        val btnTimerReset = view.findViewById<View>(R.id.btnTimerReset)
        val etFormula = view.findViewById<EditText>(R.id.etFormulaSearch)
        val tvFormula = view.findViewById<TextView>(R.id.tvFormulaResult)
        val etScratch = view.findViewById<EditText>(R.id.etScratchpad)
        val btnCollapse = view.findViewById<View>(R.id.btnCollapseEdge)

        // Add Ghost Mode + Night Shield quick toggles directly into drawer
        val themedCtx = ContextThemeWrapper(this, R.style.Theme_StudyPulse)
        val scrollInner = (panel.getChildAt(1) as? ScrollView)?.getChildAt(0) as? LinearLayout
        if (scrollInner != null) {
            val extraRow = LinearLayout(themedCtx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            btnToggleGhost = TextView(themedCtx).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) }
                setBackgroundResource(R.drawable.bg_glass_card)
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 11.5f
                setOnClickListener {
                    prefs.ghostModeEnabled = !prefs.ghostModeEnabled
                    applyPreferencesToPill()
                }
            }
            btnToggleNight = TextView(themedCtx).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) }
                setBackgroundResource(R.drawable.bg_glass_card)
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 11.5f
                setOnClickListener {
                    prefs.nightShieldEnabled = !prefs.nightShieldEnabled
                    applyPreferencesToPill()
                }
            }
            extraRow.addView(btnToggleGhost)
            extraRow.addView(btnToggleNight)
            scrollInner.addView(extraRow, 2)
        }

        val drawerWatermark = TextView(themedCtx).apply {
            text = "StudyPulse v3 • by ${prefs.devHandle} (${prefs.devName})"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        panel.addView(drawerWatermark)

        updateDrawerToggleLabels()
        tvTrackTitle?.text = MediaListenerService.currentTrack
        btnPlayPause?.setImageResource(if (MediaListenerService.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        updateStopwatchLabel()
        btnTimerStartPause?.text = if (stopwatchRunning) "Pause" else "Start"
        etScratch.setText(prefs.scratchpadText)

        backdrop.setOnClickListener { closeStudyDrawer() }
        panel.setOnClickListener { }
        btnClose.setOnClickListener { closeStudyDrawer() }

        btnCircle.setOnClickListener {
            closeStudyDrawer()
            startCircleSelectionOverlay()
        }

        btnToggleAnime?.setOnClickListener {
            prefs.showAnime = !prefs.showAnime
            applyPreferencesToPill()
        }

        btnToggleAwake?.setOnClickListener {
            prefs.keepScreenAwake = !prefs.keepScreenAwake
            applyPreferencesToPill()
        }

        btnPrev.setOnClickListener { MediaListenerService.skipPrevious(this) }
        btnPlayPause?.setOnClickListener { MediaListenerService.togglePlayPause(this) }
        btnNext.setOnClickListener { MediaListenerService.skipNext(this) }

        btnTimerStartPause?.setOnClickListener {
            stopwatchRunning = !stopwatchRunning
            if (stopwatchRunning) {
                btnTimerStartPause?.text = "Pause"
                mainHandler.removeCallbacks(stopwatchTicker)
                mainHandler.postDelayed(stopwatchTicker, 1000L)
            } else {
                btnTimerStartPause?.text = "Start"
                mainHandler.removeCallbacks(stopwatchTicker)
            }
            updateSmartGlowState()
        }

        btnTimerReset.setOnClickListener {
            stopwatchRunning = false
            stopwatchSeconds = 0L
            mainHandler.removeCallbacks(stopwatchTicker)
            btnTimerStartPause?.text = "Start"
            updateStopwatchLabel()
            updateSmartGlowState()
        }

        etFormula.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                tvFormula.text = PrefsManager.searchFormulas(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etScratch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                prefs.scratchpadText = s?.toString() ?: ""
            }
        })

        btnCollapse.setOnClickListener {
            closeStudyDrawer()
            setCollapsedState(true)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        try {
            windowManager.addView(view, params)
            panel.translationX = dp(330).toFloat()
            panel.alpha = 0f
            panel.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(250L)
                .setInterpolator(OvershootInterpolator(0.75f))
                .start()
        } catch (_: Exception) {
            drawerView = null
        }
    }

    private fun closeStudyDrawer() {
        val view = drawerView ?: return
        drawerView = null
        val panel = view.findViewById<View>(R.id.drawerPanel)
        panel.animate()
            .translationX(dp(330).toFloat())
            .alpha(0f)
            .setDuration(180L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                safeRemoveView(view)
                applyGhostAlpha()
                scheduleAutoShrink()
            }
            .start()
    }

    private fun updateDrawerToggleLabels() {
        btnToggleAnime?.text = if (prefs.showAnime) "Hide Anime" else "Show Anime"
        btnToggleAwake?.text = if (prefs.keepScreenAwake) "Screen ON: ON" else "Screen ON: OFF"
        btnToggleGhost?.text = if (prefs.ghostModeEnabled) "Ghost: ON" else "Ghost: OFF"
        btnToggleNight?.text = if (prefs.nightShieldEnabled) "Night Shield: ON" else "Night Shield: OFF"
    }

    private fun updateStopwatchLabel() {
        val hrs = stopwatchSeconds / 3600
        val mins = (stopwatchSeconds % 3600) / 60
        val secs = stopwatchSeconds % 60
        tvStopwatch?.text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", hrs, mins, secs)
    }

    // ===================== INSTANT CIRCLE TO SEARCH =====================

    private fun startCircleSelectionOverlay() {
        if (circleView != null) return
        cancelAutoShrink()
        pillView?.visibility = View.INVISIBLE

        val selector = CircleOverlayView(
            context = this,
            onRegionSelected = { rect ->
                removeCircleSelectionOverlay()
                mainHandler.postDelayed({ performInstantOrFallbackCapture(rect) }, 160L)
            },
            onCancelled = {
                removeCircleSelectionOverlay()
                pillView?.visibility = View.VISIBLE
                scheduleAutoShrink()
            }
        )
        circleView = selector

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        try {
            windowManager.addView(selector, params)
        } catch (_: Exception) {
            circleView = null
            pillView?.visibility = View.VISIBLE
            scheduleAutoShrink()
        }
    }

    private fun removeCircleSelectionOverlay() {
        val view = circleView ?: return
        circleView = null
        safeRemoveView(view)
    }

    private fun performInstantOrFallbackCapture(rect: Rect) {
        if (StudyAccessibilityService.isReady()) {
            val started = StudyAccessibilityService.captureInstant(rect) { file ->
                pillView?.visibility = View.VISIBLE
                if (file != null && file.exists()) {
                    launchGoogleLensDirect(file)
                } else {
                    launchScreenCaptureFallback(rect)
                }
                scheduleAutoShrink()
            }
            if (started) return
        }
        launchScreenCaptureFallback(rect)
    }

    private fun launchScreenCaptureFallback(rect: Rect) {
        val intent = Intent(this, ScreenCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(CaptureService.EXTRA_LEFT, rect.left)
            putExtra(CaptureService.EXTRA_TOP, rect.top)
            putExtra(CaptureService.EXTRA_RIGHT, rect.right)
            putExtra(CaptureService.EXTRA_BOTTOM, rect.bottom)
        }
        startActivity(intent)
    }

    private fun launchGoogleLensDirect(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(contentResolver, "StudyPulse Circle", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val candidates = packageManager.queryIntentActivities(shareIntent, 0)
            val exactLens = candidates.firstOrNull { info ->
                val pkg = info.activityInfo.packageName
                val name = info.activityInfo.name.lowercase(Locale.ENGLISH)
                val label = info.loadLabel(packageManager).toString().lowercase(Locale.ENGLISH)
                (pkg == "com.google.ar.lens" || pkg == "com.google.android.googlequicksearchbox") &&
                    (name.contains("lens") || label.contains("lens"))
            } ?: candidates.firstOrNull { info ->
                info.activityInfo.packageName == "com.google.ar.lens" ||
                    info.activityInfo.packageName == "com.google.android.googlequicksearchbox"
            }

            val launchBundle = try {
                val screenW = resources.displayMetrics.widthPixels
                val screenH = resources.displayMetrics.heightPixels
                ActivityOptions.makeBasic().apply {
                    launchBounds = Rect(dp(14), (screenH * 0.34f).toInt(), screenW - dp(14), screenH - dp(24))
                }.toBundle()
            } catch (_: Exception) {
                null
            }

            if (exactLens != null) {
                shareIntent.component = ComponentName(
                    exactLens.activityInfo.packageName,
                    exactLens.activityInfo.name
                )
                try {
                    if (launchBundle != null) startActivity(shareIntent, launchBundle) else startActivity(shareIntent)
                } catch (_: Exception) {
                    startActivity(shareIntent)
                }
            } else {
                val chooser = Intent.createChooser(shareIntent, "Search with Google Lens")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(chooser)
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Google Lens open nahi ho saka", Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeUpdateView(view: View, params: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun safeRemoveView(view: View) {
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        weatherManager.shutdown()
        MediaListenerService.removeListener(mediaStateListener)
        try {
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        hideCloseZone()
        nightShieldView?.let { safeRemoveView(it) }
        nightShieldView = null
        closeStudyDrawer()
        removeCircleSelectionOverlay()
        pillView?.let { safeRemoveView(it) }
        pillView = null
        WidgetRefreshHelper.refreshAllWidgets(this)
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 201
        const val ACTION_REFRESH_UI = "com.darkeio.studypulse.REFRESH_UI"
        const val ACTION_CAPTURE_READY = "com.darkeio.studypulse.CAPTURE_READY"
        const val ACTION_CAPTURE_CANCELLED = "com.darkeio.studypulse.CAPTURE_CANCELLED"
        const val ACTION_STOP_SERVICE = "com.darkeio.studypulse.STOP_SERVICE"
        const val EXTRA_IMAGE_PATH = "image_path"

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}

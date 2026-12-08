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
    private var lastTempC: Int? = null

    // 2. Study Drawer Views
    private var drawerView: View? = null
    private var tvTrackTitle: TextView? = null
    private var btnPlayPause: ImageView? = null
    private var tvStopwatch: TextView? = null
    private var btnTimerStartPause: TextView? = null
    private var btnToggleAnime: TextView? = null
    private var btnToggleAwake: TextView? = null

    // 3. Circle Selection View
    private var circleView: CircleOverlayView? = null

    // 4. Timers (10s Auto-Shrink + 20m Weather Refresh + Stopwatch)
    private val autoShrinkRunnable = Runnable {
        if (isAutoShrinkEnabled() && !isCollapsed && !isMiniMode && drawerView == null && circleView == null) {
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
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    // Music listener
    private val mediaStateListener: (Boolean, String) -> Unit = { playing, track ->
        mainHandler.post {
            applyMusicUi(playing, track)
        }
    }

    // Minute-only clock tick
    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateClockText()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        prefs = PrefsManager(this)
        weatherManager = WeatherManager(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        themedInflater = LayoutInflater.from(ContextThemeWrapper(this, R.style.Theme_StudyPulse))

        startOverlayForeground()
        createFloatingPill()
        registerClockReceiver()
        MediaListenerService.addListener(mediaStateListener)
        mainHandler.post(weatherRefreshRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH_UI -> {
                applyPreferencesToPill()
                refreshWeatherNow()
                if (!isAutoShrinkEnabled() && isMiniMode) {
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
                    if (file.exists()) {
                        launchGoogleLensDirect(file)
                    }
                }
                scheduleAutoShrink()
            }
            ACTION_CAPTURE_CANCELLED -> {
                pillView?.visibility = View.VISIBLE
                scheduleAutoShrink()
            }
            ACTION_STOP_SERVICE -> {
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun isAutoShrinkEnabled(): Boolean {
        return getSharedPreferences("studypulse_prefs", Context.MODE_PRIVATE)
            .getBoolean("auto_shrink", true)
    }

    private fun scheduleAutoShrink() {
        mainHandler.removeCallbacks(autoShrinkRunnable)
        if (isAutoShrinkEnabled() && !isCollapsed && !isMiniMode && drawerView == null && circleView == null) {
            mainHandler.postDelayed(autoShrinkRunnable, 10_000L)
        }
    }

    private fun cancelAutoShrink() {
        mainHandler.removeCallbacks(autoShrinkRunnable)
    }

    private fun refreshWeatherNow() {
        weatherManager.fetchRealTimeWeather { data ->
            if (data != null) {
                lastTempC = data.tempC
                tvWeatherTemp?.text = "${data.tempC}°C"
                tvMiniTemp?.text = "${data.tempC}°"
                weatherIconView?.updateWeather(data.weatherCode, data.isDay)
            }
        }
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
            .setContentTitle("StudyPulse v2 Active")
            .setContentText("Long-press pill for Instant Circle Search • by Dark_eio")
            .setSmallIcon(R.drawable.ic_clock)
            .setContentIntent(openAppIntent)
            .addAction(R.drawable.ic_close, "Stop", stopIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun registerClockReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            timeTickReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingPill() {
        val view = themedInflater.inflate(R.layout.layout_overlay_pill, null)
        pillView = view

        expandedPillGroup = view.findViewById(R.id.expandedPillGroup)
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
                    cancelAutoShrink()
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, 450L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (moved && !longPressTriggered) {
                        val vx = event.rawX - lastX
                        lastX = event.rawX
                        animeChibiView?.setDragTilt(vx * 0.9f)
                        animeGifView?.rotation = (vx * 0.6f).coerceIn(-16f, 16f)

                        params.x = (startX + dx).coerceIn(-dp(12), resources.displayMetrics.widthPixels - dp(40))
                        params.y = (startY + dy).coerceIn(dp(20), resources.displayMetrics.heightPixels - dp(80))
                        safeUpdateView(view, params)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    animeGifView?.animate()?.rotation(0f)?.setDuration(220)?.start()

                    if (!longPressTriggered) {
                        if (!moved) {
                            when {
                                isCollapsed -> {
                                    setCollapsedState(false)
                                    scheduleAutoShrink()
                                }
                                isMiniMode -> {
                                    setMiniMode(false)
                                    if (lastTempC == null) refreshWeatherNow()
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
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220L).start()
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
                animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220L).start()
            }
            scheduleAutoShrink()
        }
    }

    private fun snapMiniPillToNearestEdge() {
        val params = pillParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        params.x = if (params.x + dp(55) < screenW / 2) {
            dp(6)
        } else {
            (screenW - dp(104)).coerceAtLeast(dp(6))
        }
        pillView?.let { safeUpdateView(it, params) }
    }

    private fun updateClockText() {
        val now = Date()
        val timeFmt = SimpleDateFormat("h:mm", Locale.ENGLISH)
        val amPmFmt = SimpleDateFormat("a", Locale.ENGLISH)
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH)

        val formattedTime = timeFmt.format(now)
        tvTime?.text = formattedTime
        tvMiniTime?.text = formattedTime
        tvAmPm?.text = amPmFmt.format(now).uppercase(Locale.ENGLISH)
        tvDate?.text = dateFmt.format(now)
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
        val gifUriStr = if (playing) {
            prefs.musicGifUri ?: prefs.studyGifUri
        } else {
            prefs.studyGifUri
        }

        val gifImg = animeGifView ?: return
        val chibi = animeChibiView ?: return

        if (gifUriStr.isNullOrBlank()) {
            gifImg.visibility = View.GONE
            chibi.visibility = View.VISIBLE
        } else {
            chibi.visibility = View.GONE
            gifImg.visibility = View.VISIBLE
            try {
                Glide.with(applicationContext)
                    .load(Uri.parse(gifUriStr))
                    .into(gifImg)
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

        val drawerWatermark = TextView(ContextThemeWrapper(this, R.style.Theme_StudyPulse)).apply {
            text = "StudyPulse v2 • by Dark_eio (Mohammad Arshad)"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        panel.addView(drawerWatermark)

        updateDrawerToggleLabels()
        tvTrackTitle?.text = MediaListenerService.currentTrack
        btnPlayPause?.setImageResource(
            if (MediaListenerService.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )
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
            Toast.makeText(
                this,
                if (prefs.keepScreenAwake) "Screen Always ON enabled" else "Screen Always ON disabled",
                Toast.LENGTH_SHORT
            ).show()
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
        }

        btnTimerReset.setOnClickListener {
            stopwatchRunning = false
            stopwatchSeconds = 0L
            mainHandler.removeCallbacks(stopwatchTicker)
            btnTimerStartPause?.text = "Start"
            updateStopwatchLabel()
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
                .setDuration(260L)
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
            .setDuration(190L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                safeRemoveView(view)
                scheduleAutoShrink()
            }
            .start()
    }

    private fun updateDrawerToggleLabels() {
        btnToggleAnime?.text = if (prefs.showAnime) "Hide Anime" else "Show Anime"
        btnToggleAwake?.text = if (prefs.keepScreenAwake) "Screen ON: ON" else "Screen ON: OFF"
    }

    private fun updateStopwatchLabel() {
        val hrs = stopwatchSeconds / 3600
        val mins = (stopwatchSeconds % 3600) / 60
        val secs = stopwatchSeconds % 60
        tvStopwatch?.text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", hrs, mins, secs)
    }

    // ===================== INSTANT CIRCLE TO SEARCH (NO POPUP) =====================

    private fun startCircleSelectionOverlay() {
        if (circleView != null) return
        cancelAutoShrink()
        pillView?.visibility = View.INVISIBLE

        val selector = CircleOverlayView(
            context = this,
            onRegionSelected = { rect ->
                removeCircleSelectionOverlay()
                // Small delay so overlay vanishes cleanly before instant screenshot
                mainHandler.postDelayed({
                    performInstantOrFallbackCapture(rect)
                }, 160L)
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
                    Toast.makeText(this, "Instant capture failed, trying fallback...", Toast.LENGTH_SHORT).show()
                    launchScreenCaptureFallback(rect)
                }
                scheduleAutoShrink()
            }
            if (started) return
        }

        // Fallback if user hasn't enabled Accessibility permission yet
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

            // Find exact Google Lens activity inside Google App or Lens App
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
                    if (launchBundle != null) {
                        startActivity(shareIntent, launchBundle)
                    } else {
                        startActivity(shareIntent)
                    }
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
            unregisterReceiver(timeTickReceiver)
        } catch (_: Exception) {
        }
        closeStudyDrawer()
        removeCircleSelectionOverlay()
        pillView?.let { safeRemoveView(it) }
        pillView = null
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

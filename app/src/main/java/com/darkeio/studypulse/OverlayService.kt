package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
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
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PrefsManager
    private lateinit var themedInflater: LayoutInflater
    private val mainHandler = Handler(Looper.getMainLooper())

    // 1. Pill Views
    private var pillView: View? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var expandedPillGroup: View? = null
    private var edgeHandle: View? = null
    private var animeContainer: View? = null
    private var animeChibiView: AnimeChibiView? = null
    private var animeGifView: ImageView? = null
    private var timeRow: View? = null
    private var tvTime: TextView? = null
    private var tvAmPm: TextView? = null
    private var tvDate: TextView? = null
    private var musicBeatView: MusicBeatView? = null
    private var isCollapsed = false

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

    // 4. Folding Google Window Views
    private var browserView: View? = null
    private var foldingWebView: WebView? = null
    private var isBrowserExpanded = false
    private var lastCapturedFile: File? = null

    // Stopwatch state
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

    // Minute-only clock tick (0% CPU waste)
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
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        themedInflater = LayoutInflater.from(ContextThemeWrapper(this, R.style.Theme_StudyPulse))

        startOverlayForeground()
        createFloatingPill()
        registerClockReceiver()
        MediaListenerService.addListener(mediaStateListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH_UI -> applyPreferencesToPill()
            ACTION_CAPTURE_READY -> {
                val path = intent.getStringExtra(EXTRA_IMAGE_PATH)
                pillView?.visibility = View.VISIBLE
                if (path != null) {
                    val file = File(path)
                    if (file.exists()) {
                        lastCapturedFile = file
                        openFoldingBrowser(capturedFile = file)
                    } else {
                        openFoldingBrowser(capturedFile = null)
                    }
                }
            }
            ACTION_CAPTURE_CANCELLED -> {
                pillView?.visibility = View.VISIBLE
            }
            ACTION_STOP_SERVICE -> {
                stopSelf()
            }
        }
        return START_STICKY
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
            .setContentTitle("StudyPulse Active")
            .setContentText("Floating study clock & helper running • by Dark_eio")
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
        edgeHandle = view.findViewById(R.id.edgeHandle)
        animeContainer = view.findViewById(R.id.animeContainer)
        animeChibiView = view.findViewById(R.id.animeChibiView)
        animeGifView = view.findViewById(R.id.animeGifView)
        timeRow = view.findViewById(R.id.timeRow)
        tvTime = view.findViewById(R.id.tvTime)
        tvAmPm = view.findViewById(R.id.tvAmPm)
        tvDate = view.findViewById(R.id.tvDate)
        musicBeatView = view.findViewById(R.id.musicBeatView)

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
            x = screenW - dp(168)
            y = dp(180)
        }
        pillParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var lastX = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    lastX = event.rawX
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    if (moved) {
                        val vx = event.rawX - lastX
                        lastX = event.rawX
                        animeChibiView?.setDragTilt(vx * 0.9f)
                        animeGifView?.rotation = (vx * 0.6f).coerceIn(-16f, 16f)

                        params.x = (startX + dx).coerceIn(-dp(10), resources.displayMetrics.widthPixels - dp(40))
                        params.y = (startY + dy).coerceIn(dp(24), resources.displayMetrics.heightPixels - dp(90))
                        safeUpdateView(view, params)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    animeGifView?.animate()?.rotation(0f)?.setDuration(220)?.start()
                    if (!moved) {
                        if (isCollapsed) {
                            setCollapsedState(false)
                        } else {
                            openStudyDrawer()
                        }
                    } else if (isCollapsed) {
                        snapHandleToNearestEdge()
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
    }

    private fun updateClockText() {
        val now = Date()
        val timeFmt = SimpleDateFormat("h:mm", Locale.ENGLISH)
        val amPmFmt = SimpleDateFormat("a", Locale.ENGLISH)
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH)

        tvTime?.text = timeFmt.format(now)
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
        expandedPillGroup?.visibility = if (collapse) View.GONE else View.VISIBLE
        edgeHandle?.visibility = if (collapse) View.VISIBLE else View.GONE
        if (collapse) {
            snapHandleToNearestEdge()
        } else {
            val params = pillParams ?: return
            val screenW = resources.displayMetrics.widthPixels
            if (params.x > screenW / 2) {
                params.x = (screenW - dp(168)).coerceAtLeast(0)
            } else {
                params.x = dp(10)
            }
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

        // Subtle professional watermark at bottom of drawer
        val drawerWatermark = TextView(ContextThemeWrapper(this, R.style.Theme_StudyPulse)).apply {
            text = "StudyPulse • by Dark_eio (Mohammad Arshad)"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        panel.addView(drawerWatermark)

        // Sync initial states
        updateDrawerToggleLabels()
        tvTrackTitle?.text = MediaListenerService.currentTrack
        btnPlayPause?.setImageResource(
            if (MediaListenerService.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )
        updateStopwatchLabel()
        btnTimerStartPause?.text = if (stopwatchRunning) "Pause" else "Start"
        etScratch.setText(prefs.scratchpadText)

        backdrop.setOnClickListener { closeStudyDrawer() }
        panel.setOnClickListener { /* consume click */ }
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

    // ===================== CIRCLE TO SEARCH OVERLAY =====================

    private fun startCircleSelectionOverlay() {
        if (circleView != null) return
        pillView?.visibility = View.INVISIBLE

        val selector = CircleOverlayView(
            context = this,
            onRegionSelected = { rect ->
                removeCircleSelectionOverlay()
                launchScreenCapture(rect)
            },
            onCancelled = {
                removeCircleSelectionOverlay()
                pillView?.visibility = View.VISIBLE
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
        }
    }

    private fun removeCircleSelectionOverlay() {
        val view = circleView ?: return
        circleView = null
        safeRemoveView(view)
    }

    private fun launchScreenCapture(rect: Rect) {
        val intent = Intent(this, ScreenCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(CaptureService.EXTRA_LEFT, rect.left)
            putExtra(CaptureService.EXTRA_TOP, rect.top)
            putExtra(CaptureService.EXTRA_RIGHT, rect.right)
            putExtra(CaptureService.EXTRA_BOTTOM, rect.bottom)
        }
        startActivity(intent)
    }

    // ===================== FOLDING GOOGLE SEARCH WINDOW =====================

    @SuppressLint("SetJavaScriptEnabled")
    private fun openFoldingBrowser(capturedFile: File?) {
        closeFoldingBrowser()

        val view = themedInflater.inflate(R.layout.layout_folding_browser, null)
        browserView = view

        val backdrop = view.findViewById<FrameLayout>(R.id.browserBackdrop)
        val sheet = view.findViewById<LinearLayout>(R.id.foldingSheet)
        val tvTitle = view.findViewById<TextView>(R.id.tvBrowserTitle)
        val btnOpenLens = view.findViewById<TextView>(R.id.btnOpenLens)
        val btnExpand = view.findViewById<TextView>(R.id.btnExpandBrowser)
        val btnClose = view.findViewById<ImageView>(R.id.btnCloseBrowser)
        val etQuery = view.findViewById<EditText>(R.id.etQuickQuery)
        val btnGo = view.findViewById<TextView>(R.id.btnQuickGo)
        val webView = view.findViewById<WebView>(R.id.foldingWebView)
        foldingWebView = webView

        isBrowserExpanded = false
        tvTitle.text = if (capturedFile != null) {
            "Circle Search Ready • Tap Lens or Upload"
        } else {
            "Google Folding Search"
        }

        backdrop.setOnClickListener { closeFoldingBrowser() }
        sheet.setOnClickListener { /* consume click */ }
        btnClose.setOnClickListener { closeFoldingBrowser() }

        btnExpand.setOnClickListener {
            isBrowserExpanded = !isBrowserExpanded
            val lp = sheet.layoutParams
            lp.height = if (isBrowserExpanded) {
                (resources.displayMetrics.heightPixels * 0.78).toInt()
            } else {
                dp(460)
            }
            sheet.layoutParams = lp
        }

        btnOpenLens.setOnClickListener {
            val file = lastCapturedFile
            if (file != null && file.exists()) {
                launchGoogleLensWithFallback(file)
            } else {
                Toast.makeText(this, "Pehle screen par circle banayein", Toast.LENGTH_SHORT).show()
            }
        }

        val performTextSearch = {
            val q = etQuery.text.toString().trim()
            if (q.isNotEmpty()) {
                val encoded = URLEncoder.encode(q, "UTF-8")
                webView.loadUrl("https://www.google.com/search?q=$encoded")
            }
        }

        btnGo.setOnClickListener { performTextSearch() }
        etQuery.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                performTextSearch()
                true
            } else {
                false
            }
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return false
            }
        }

        // Auto-supply the cropped circle image whenever Google Lens web asks for a file
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                val file = lastCapturedFile
                if (file != null && file.exists() && filePathCallback != null) {
                    val uri = FileProvider.getUriForFile(
                        this@OverlayService,
                        "$packageName.fileprovider",
                        file
                    )
                    filePathCallback.onReceiveValue(arrayOf(uri))
                    return true
                }
                return super.onShowFileChooser(webView, filePathCallback, fileChooserParams)
            }
        }

        if (capturedFile != null) {
            webView.loadUrl("https://lens.google.com/")
        } else {
            webView.loadUrl("https://www.google.com/")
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
            sheet.translationY = dp(520).toFloat()
            sheet.animate()
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } catch (_: Exception) {
            browserView = null
        }
    }

    private fun launchGoogleLensWithFallback(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // Try popup/freeform bounds if device supports it, else open default Google Lens/Google App
            val options = try {
                val screenW = resources.displayMetrics.widthPixels
                val screenH = resources.displayMetrics.heightPixels
                ActivityOptions.makeBasic().apply {
                    launchBounds = Rect(dp(16), screenH / 3, screenW - dp(16), screenH - dp(24))
                }.toBundle()
            } catch (_: Exception) {
                null
            }

            val lensIntent = Intent(baseIntent).setPackage("com.google.ar.lens")
            val googleAppIntent = Intent(baseIntent).setPackage("com.google.android.googlequicksearchbox")

            closeFoldingBrowser()

            when {
                lensIntent.resolveActivity(packageManager) != null -> {
                    startActivity(lensIntent, options)
                }
                googleAppIntent.resolveActivity(packageManager) != null -> {
                    startActivity(googleAppIntent, options)
                }
                else -> {
                    val chooser = Intent.createChooser(baseIntent, "Search image with Google Lens")
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(chooser)
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Google Lens open nahi ho saka", Toast.LENGTH_SHORT).show()
        }
    }

    private fun closeFoldingBrowser() {
        val view = browserView ?: return
        browserView = null
        val wv = foldingWebView
        foldingWebView = null

        val sheet = view.findViewById<View>(R.id.foldingSheet)
        sheet.animate()
            .translationY(dp(520).toFloat())
            .setDuration(190L)
            .withEndAction {
                try {
                    wv?.stopLoading()
                    wv?.loadUrl("about:blank")
                    wv?.clearHistory()
                    wv?.removeAllViews()
                    wv?.destroy()
                } catch (_: Exception) {
                }
                safeRemoveView(view)
            }
            .start()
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
        MediaListenerService.removeListener(mediaStateListener)
        try {
            unregisterReceiver(timeTickReceiver)
        } catch (_: Exception) {
        }
        closeFoldingBrowser()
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

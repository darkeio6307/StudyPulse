package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.TextUtils
import android.util.LruCache
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.OverScroller
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class PdfReaderActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var readerPrefs: android.content.SharedPreferences
    private lateinit var rootStage: FrameLayout
    private lateinit var pdfView: ContinuousPdfView

    // Movable In-Built Floating Clock Pill
    private lateinit var floatingClockPill: LinearLayout
    private lateinit var tvFloatingClockTime: TextView
    private lateinit var tvFloatingClockTimer: TextView
    private var clockVisible = true
    private var clockRatioX = 0.04f
    private var clockRatioY = 0.03f
    private var isClockDimmed = false

    // Smart Auto-Dim: after 4.5s of reading, fade floating timer subtly so text stays distraction-free
    private val clockAutoDimRunnable = Runnable {
        if (!clockVisible || drawerOpen || isFinishing || isDestroyed) return@Runnable
        isClockDimmed = true
        floatingClockPill.animate()
            .alpha(0.36f)
            .setDuration(420L)
            .start()
    }

    // Responsive Side Drawer (Works in Portrait & Landscape)
    private lateinit var drawerBackdrop: FrameLayout
    private lateinit var drawerContainer: FrameLayout
    private lateinit var tvDocTitle: TextView
    private lateinit var tvSessionTimer: TextView
    private lateinit var tvPageInfo: TextView
    private lateinit var seekPage: SeekBar
    private lateinit var badgeDarkMode: TextView
    private lateinit var badgeClockMode: TextView
    private lateinit var badgeOrientation: TextView
    private lateinit var badgeKeepAwake: TextView

    private var localCircleView: CircleOverlayView? = null

    private val renderExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val clockFmt = SimpleDateFormat("h:mm a", Locale.ENGLISH)

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var currentPdfStorageKey: String = ""
    private var currentPageIndex = 0
    private var totalPages = 0
    private var darkInvertOn = false // Default OFF!
    private var orientationMode = 0  // 0=Auto, 1=Portrait, 2=Landscape
    private var drawerOpen = false

    private var sessionSeconds = 0L
    private var pendingFlushSeconds = 0L
    private var timerActive = false

    private val sessionTicker = object : Runnable {
        override fun run() {
            if (!timerActive) return
            sessionSeconds++
            pendingFlushSeconds++
            updateTimerLabels()

            if (sessionSeconds % 5L == 0L) {
                savePerPdfProgress()
            }
            if (pendingFlushSeconds >= 15L) {
                prefs.addStudySeconds(pendingFlushSeconds)
                pendingFlushSeconds = 0L
                WidgetRefreshHelper.refreshAllWidgets(this@PdfReaderActivity)
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private val pdfPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            closeDrawer()
            openPdfUri(uri)
        } else if (pdfRenderer == null) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)
        readerPrefs = getSharedPreferences("novapulse_pdf_v44", Context.MODE_PRIVATE)

        darkInvertOn = readerPrefs.getBoolean("dark_mode_v2", false)
        clockVisible = readerPrefs.getBoolean("clock_visible", true)
        orientationMode = readerPrefs.getInt("orientation_mode", 0)
        clockRatioX = readerPrefs.getFloat("clock_rx", 0.04f)
        clockRatioY = readerPrefs.getFloat("clock_ry", 0.03f)

        applyOrientationMode()
        applyImmersiveFullScreen()
        syncKeepScreenOnFlag()
        buildFullScreenUi()
        setupBackHandler()
        handleIncomingIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyImmersiveFullScreen()
        updateResponsiveDrawerWidth()
        rootStage.post { positionClockFromRatios() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullScreen()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullScreen()
        updateTimerLabels()
        if (pdfRenderer != null) {
            timerActive = true
            mainHandler.removeCallbacks(sessionTicker)
            mainHandler.postDelayed(sessionTicker, 1000L)
            wakeAndScheduleClockDim(4500L)
        }
    }

    override fun onPause() {
        timerActive = false
        mainHandler.removeCallbacks(sessionTicker)
        mainHandler.removeCallbacks(clockAutoDimRunnable)
        savePerPdfProgress()
        if (pendingFlushSeconds > 0L) {
            prefs.addStudySeconds(pendingFlushSeconds)
            pendingFlushSeconds = 0L
            WidgetRefreshHelper.refreshAllWidgets(this)
        }
        super.onPause()
    }

    override fun onStop() {
        savePerPdfProgress()
        super.onStop()
    }

    override fun onDestroy() {
        savePerPdfProgress()
        pdfView.releaseResources()
        closePdfSafely()
        renderExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun makePdfStorageKey(uriStr: String): String {
        return uriStr.hashCode().toUInt().toString(16)
    }

    private fun savePerPdfProgress() {
        if (currentPdfStorageKey.isBlank()) return
        readerPrefs.edit()
            .putLong("pdf_timer_$currentPdfStorageKey", sessionSeconds)
            .putInt("pdf_page_$currentPdfStorageKey", currentPageIndex)
            .apply()
    }

    private fun formatTimer(sec: Long): String {
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return if (h > 0L) {
            String.format(Locale.ENGLISH, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.ENGLISH, "%02d:%02d", m, s)
        }
    }

    private fun wakeAndScheduleClockDim(delayMs: Long = 4500L) {
        mainHandler.removeCallbacks(clockAutoDimRunnable)
        if (!clockVisible) return
        if (isClockDimmed || floatingClockPill.alpha < 0.95f) {
            isClockDimmed = false
            floatingClockPill.animate()
                .alpha(1.0f)
                .setDuration(180L)
                .start()
        }
        if (!drawerOpen) {
            mainHandler.postDelayed(clockAutoDimRunnable, delayMs)
        }
    }

    private fun updateTimerLabels() {
        val timerStr = formatTimer(sessionSeconds)
        tvSessionTimer.text = "PDF Study Time • $timerStr"
        tvFloatingClockTime.text = clockFmt.format(Date())
        tvFloatingClockTimer.text = timerStr
    }

    private fun applyOrientationMode() {
        requestedOrientation = when (orientationMode) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    private fun applyImmersiveFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun syncKeepScreenOnFlag() {
        if (prefs.keepScreenAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    localCircleView != null -> removeLocalCircleOverlay()
                    drawerOpen -> closeDrawer()
                    else -> finish()
                }
            }
        })
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildFullScreenUi() {
        rootStage = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(if (darkInvertOn) Color.parseColor("#0B0E14") else Color.parseColor("#DDE3EC"))
        }

        pdfView = ContinuousPdfView(
            context = this,
            renderExecutor = renderExecutor,
            onSingleTap = { toggleDrawer() },
            onVisiblePageChanged = { pageIdx ->
                if (pageIdx != currentPageIndex) {
                    currentPageIndex = pageIdx
                    prefs.lastPdfPage = pageIdx
                    savePerPdfProgress()
                    tvPageInfo.text = "Page ${pageIdx + 1} of $totalPages"
                    if (seekPage.progress != pageIdx) seekPage.progress = pageIdx
                }
            }
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setDarkInvertMode(darkInvertOn)
        }
        rootStage.addView(pdfView)

        // Movable In-Built Floating Clock Pill
        floatingClockPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#DD061224"))
                setStroke(dp(1), Color.parseColor("#AA38BDF8"))
            }
            setPadding(dp(11), dp(6), dp(11), dp(6))
            elevation = dp(8).toFloat()
            visibility = if (clockVisible) View.VISIBLE else View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val liveDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#38BDF8"))
            }
        }
        tvFloatingClockTime = TextView(this).apply {
            text = clockFmt.format(Date())
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        val sep = TextView(this).apply {
            text = " • "
            setTextColor(Color.parseColor("#64748B"))
            textSize = 11f
        }
        tvFloatingClockTimer = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
        }
        floatingClockPill.addView(liveDot)
        floatingClockPill.addView(tvFloatingClockTime)
        floatingClockPill.addView(sep)
        floatingClockPill.addView(tvFloatingClockTimer)

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0f
        var startY = 0f
        var moved = false

        floatingClockPill.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    mainHandler.removeCallbacks(clockAutoDimRunnable)
                    isClockDimmed = false
                    v.animate().alpha(1.0f).setDuration(120L).start()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = v.x
                    startY = v.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) moved = true
                    val maxX = (rootStage.width - v.width - dp(8)).coerceAtLeast(dp(8)).toFloat()
                    val maxY = (rootStage.height - v.height - dp(8)).coerceAtLeast(dp(8)).toFloat()
                    v.x = (startX + dx).coerceIn(dp(8).toFloat(), maxX)
                    v.y = (startY + dy).coerceIn(dp(8).toFloat(), maxY)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        val availW = (rootStage.width - v.width).coerceAtLeast(1).toFloat()
                        val availH = (rootStage.height - v.height).coerceAtLeast(1).toFloat()
                        clockRatioX = (v.x / availW).coerceIn(0f, 1f)
                        clockRatioY = (v.y / availH).coerceIn(0f, 1f)
                        readerPrefs.edit()
                            .putFloat("clock_rx", clockRatioX)
                            .putFloat("clock_ry", clockRatioY)
                            .apply()
                        wakeAndScheduleClockDim(4500L)
                    } else {
                        toggleDrawer()
                    }
                    true
                }
                else -> false
            }
        }
        rootStage.addView(floatingClockPill)
        rootStage.post { positionClockFromRatios() }

        // Responsive Scrollable Side Drawer
        drawerBackdrop = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#80020617"))
            visibility = View.GONE
            setOnClickListener { closeDrawer() }
        }

        drawerContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                computeDrawerWidthPx(),
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.END
            )
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(dp(22).toFloat(), dp(22).toFloat(), 0f, 0f, 0f, 0f, dp(22).toFloat(), dp(22).toFloat())
                setColor(Color.parseColor("#F5051022"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setOnClickListener { }
        }

        val drawerScroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val drawerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(26), dp(16), dp(26))
        }

        val lblHeader = TextView(this).apply {
            text = "NOVAPULSE READER PRO"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        tvDocTitle = TextView(this).apply {
            text = "PDF Document"
            setTextColor(Color.WHITE)
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        }
        val timerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(14))
        }
        tvSessionTimer = TextView(this).apply {
            text = "PDF Study Time • 00:00"
            setTextColor(Color.parseColor("#FBBF24"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnResetTimer = TextView(this).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
            setOnClickListener {
                sessionSeconds = 0L
                savePerPdfProgress()
                updateTimerLabels()
                Toast.makeText(this@PdfReaderActivity, "This PDF timer reset to 00:00", Toast.LENGTH_SHORT).show()
            }
        }
        timerRow.addView(tvSessionTimer)
        timerRow.addView(btnResetTimer)

        drawerPanel.addView(lblHeader)
        drawerPanel.addView(tvDocTitle)
        drawerPanel.addView(timerRow)

        val pageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#B80A1933"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        tvPageInfo = TextView(this).apply {
            text = "Page 0 of 0"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        seekPage = SeekBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser && totalPages > 0) {
                        tvPageInfo.text = "Page ${progress + 1} of $totalPages"
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val idx = sb?.progress ?: return
                    if (idx in 0 until totalPages) pdfView.scrollToPage(idx)
                }
            })
        }

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val btnPrev = makeRowBtn("‹ Previous") {
            if (currentPageIndex > 0) pdfView.scrollToPage(currentPageIndex - 1)
        }
        val btnNext = makeRowBtn("Next ›") {
            if (currentPageIndex + 1 < totalPages) pdfView.scrollToPage(currentPageIndex + 1)
        }
        (btnPrev.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        (btnNext.layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
        navRow.addView(btnPrev)
        navRow.addView(btnNext)

        pageCard.addView(tvPageInfo)
        pageCard.addView(seekPage)
        pageCard.addView(navRow)
        drawerPanel.addView(pageCard)

        val btnCircle = TextView(this).apply {
            text = "✦  Circle to Search (Instant)"
            setTextColor(Color.parseColor("#040B18"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(14).toFloat() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(12) }
            setOnClickListener {
                closeDrawer()
                mainHandler.postDelayed({ startZeroPopupCircleSearch() }, 180L)
            }
        }
        drawerPanel.addView(btnCircle)

        val darkRow = makeToggleRow("Dark Reading Mode", "Invert white PDF pages") {
            darkInvertOn = !darkInvertOn
            readerPrefs.edit().putBoolean("dark_mode_v2", darkInvertOn).apply()
            prefs.pdfDarkMode = darkInvertOn
            pdfView.setDarkInvertMode(darkInvertOn)
            rootStage.setBackgroundColor(if (darkInvertOn) Color.parseColor("#0B0E14") else Color.parseColor("#DDE3EC"))
            refreshToggleBadges()
        }
        badgeDarkMode = darkRow.second
        drawerPanel.addView(darkRow.first)

        val clockRow = makeToggleRow("Floating Clock", "Saved timer resumes per PDF") {
            clockVisible = !clockVisible
            readerPrefs.edit().putBoolean("clock_visible", clockVisible).apply()
            floatingClockPill.visibility = if (clockVisible) View.VISIBLE else View.GONE
            if (clockVisible) {
                rootStage.post { positionClockFromRatios() }
                wakeAndScheduleClockDim(4500L)
            } else {
                mainHandler.removeCallbacks(clockAutoDimRunnable)
            }
            refreshToggleBadges()
        }
        badgeClockMode = clockRow.second
        drawerPanel.addView(clockRow.first)

        val rotRow = makeToggleRow("Screen Orientation", "Auto / Portrait / Landscape") {
            orientationMode = (orientationMode + 1) % 3
            readerPrefs.edit().putInt("orientation_mode", orientationMode).apply()
            applyOrientationMode()
            refreshToggleBadges()
        }
        badgeOrientation = rotRow.second
        drawerPanel.addView(rotRow.first)

        val awakeRow = makeToggleRow("Keep Screen Awake", "Prevent sleep while reading") {
            prefs.keepScreenAwake = !prefs.keepScreenAwake
            syncKeepScreenOnFlag()
            refreshToggleBadges()
        }
        badgeKeepAwake = awakeRow.second
        drawerPanel.addView(awakeRow.first)

        val utilRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val btnOpenPdf = TextView(this).apply {
            text = "Open PDF"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#1E3A5F"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) }
            setOnClickListener { pdfPicker.launch(arrayOf("application/pdf")) }
        }
        val btnExit = TextView(this).apply {
            text = "Close"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#3B1219"))
                setStroke(dp(1), Color.parseColor("#88F87171"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(6) }
            setOnClickListener { finish() }
        }
        utilRow.addView(btnOpenPdf)
        utilRow.addView(btnExit)
        drawerPanel.addView(utilRow)

        val tipText = TextView(this).apply {
            text = "Each PDF saves its own timer & page automatically • Pinch up to 5x for sharp HD text"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10.5f
            setPadding(dp(2), dp(12), dp(2), 0)
        }
        drawerPanel.addView(tipText)

        drawerScroll.addView(drawerPanel)
        drawerContainer.addView(drawerScroll)
        drawerBackdrop.addView(drawerContainer)
        rootStage.addView(drawerBackdrop)

        refreshToggleBadges()
        setContentView(rootStage)
    }

    private fun computeDrawerWidthPx(): Int {
        val screenW = resources.displayMetrics.widthPixels
        return minOf(dp(310), (screenW * 0.80f).toInt())
    }

    private fun updateResponsiveDrawerWidth() {
        val lp = drawerContainer.layoutParams as FrameLayout.LayoutParams
        lp.width = computeDrawerWidthPx()
        drawerContainer.layoutParams = lp
    }

    private fun positionClockFromRatios() {
        if (rootStage.width <= 0 || rootStage.height <= 0) return
        val cw = floatingClockPill.width.coerceAtLeast(dp(118))
        val ch = floatingClockPill.height.coerceAtLeast(dp(32))
        val maxX = (rootStage.width - cw - dp(8)).coerceAtLeast(dp(8)).toFloat()
        val maxY = (rootStage.height - ch - dp(8)).coerceAtLeast(dp(8)).toFloat()
        floatingClockPill.x = (clockRatioX * (rootStage.width - cw)).coerceIn(dp(8).toFloat(), maxX)
        floatingClockPill.y = (clockRatioY * (rootStage.height - ch)).coerceIn(dp(8).toFloat(), maxY)
    }

    private fun makeToggleRow(title: String, sub: String, onClick: () -> Unit): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#A609172E"))
                setStroke(dp(1), Color.parseColor("#3338BDF8"))
            }
            setPadding(dp(12), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        }
        col.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = sub
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
        })

        val pill = TextView(this).apply {
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        row.addView(col)
        row.addView(pill)
        return Pair(row, pill)
    }

    private fun stylePill(pill: TextView, text: String, active: Boolean, accentColor: String = "#38BDF8") {
        pill.text = text
        pill.background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor(if (active) "#143B2E" else "#1A2333"))
            setStroke(dp(1), Color.parseColor(if (active) accentColor else "#475569"))
        }
        pill.setTextColor(Color.parseColor(if (active) accentColor else "#94A3B8"))
    }

    private fun refreshToggleBadges() {
        stylePill(badgeDarkMode, if (darkInvertOn) "ON" else "OFF", darkInvertOn, "#4ADE80")
        stylePill(badgeClockMode, if (clockVisible) "ON" else "OFF", clockVisible, "#38BDF8")
        val rotLabel = when (orientationMode) {
            1 -> "PORTRAIT"
            2 -> "LANDSCAPE"
            else -> "AUTO"
        }
        stylePill(badgeOrientation, rotLabel, true, "#FDE047")
        stylePill(badgeKeepAwake, if (prefs.keepScreenAwake) "ON" else "OFF", prefs.keepScreenAwake, "#4ADE80")
    }

    private fun toggleDrawer() {
        if (drawerOpen) closeDrawer() else openDrawer()
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        mainHandler.removeCallbacks(clockAutoDimRunnable)
        if (clockVisible) {
            isClockDimmed = false
            floatingClockPill.animate().alpha(1.0f).setDuration(160L).start()
        }
        updateResponsiveDrawerWidth()
        drawerBackdrop.visibility = View.VISIBLE
        drawerContainer.translationX = computeDrawerWidthPx().toFloat()
        drawerContainer.animate().translationX(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun closeDrawer() {
        if (!drawerOpen) return
        drawerOpen = false
        drawerContainer.animate()
            .translationX(computeDrawerWidthPx().toFloat())
            .setDuration(170L)
            .withEndAction {
                drawerBackdrop.visibility = View.GONE
                applyImmersiveFullScreen()
                wakeAndScheduleClockDim(4500L)
            }
            .start()
    }

    private fun startZeroPopupCircleSearch() {
        if (localCircleView != null) return
        val selector = CircleOverlayView(
            context = this,
            onRegionSelected = { rect ->
                removeLocalCircleOverlay()
                val cropped = pdfView.captureRegionForLens(rect)
                if (cropped != null) {
                    sendBitmapToGoogleLens(cropped)
                } else {
                    Toast.makeText(this, "Could not capture selected area", Toast.LENGTH_SHORT).show()
                }
            },
            onCancelled = { removeLocalCircleOverlay() }
        )
        localCircleView = selector
        rootStage.addView(
            selector,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun removeLocalCircleOverlay() {
        val v = localCircleView ?: return
        localCircleView = null
        rootStage.removeView(v)
        applyImmersiveFullScreen()
    }

    private fun sendBitmapToGoogleLens(bmp: Bitmap) {
        try {
            val outFile = File(cacheDir, "novapulse_pdf_crop.png")
            FileOutputStream(outFile).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 95, fos) }
            bmp.recycle()

            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(contentResolver, "NovaPulse PDF Circle", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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
                shareIntent.component = ComponentName(exactLens.activityInfo.packageName, exactLens.activityInfo.name)
                try {
                    if (launchBundle != null) startActivity(shareIntent, launchBundle) else startActivity(shareIntent)
                } catch (_: Exception) {
                    startActivity(shareIntent)
                }
            } else {
                startActivity(Intent.createChooser(shareIntent, "Search with Google Lens"))
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Could not launch Google Lens", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val externalUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null
        val extraUriStr = intent?.getStringExtra(EXTRA_PDF_URI)
        val uriToOpen = externalUri
            ?: extraUriStr?.let { parsePdfSourceUri(it) }
            ?: prefs.lastPdfUri?.let { parsePdfSourceUri(it) }

        if (uriToOpen != null) {
            openPdfUri(uriToOpen)
        } else {
            pdfPicker.launch(arrayOf("application/pdf"))
        }
    }

    private fun parsePdfSourceUri(raw: String): Uri {
        return if (raw.startsWith("/")) Uri.fromFile(File(raw)) else Uri.parse(raw)
    }

    private fun openPdfUri(uri: Uri) {
        savePerPdfProgress()
        pdfView.releaseResources()
        closePdfSafely()
        try {
            val pfd = if (uri.scheme == "file" || uri.scheme == null) {
                val path = uri.path ?: ""
                val f = File(path)
                if (!f.exists()) null else ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                contentResolver.openFileDescriptor(uri, "r")
            }

            if (pfd == null) {
                Toast.makeText(this, "Unable to open this PDF file", Toast.LENGTH_SHORT).show()
                return
            }
            val renderer = PdfRenderer(pfd)
            fileDescriptor = pfd
            pdfRenderer = renderer
            totalPages = renderer.pageCount

            val uriStr = uri.toString()
            currentPdfStorageKey = makePdfStorageKey(uriStr)

            // Restore THIS PDF's exact saved timer & exact saved page!
            sessionSeconds = readerPrefs.getLong("pdf_timer_$currentPdfStorageKey", 0L)
            val savedPerPdfPage = readerPrefs.getInt("pdf_page_$currentPdfStorageKey", -1)
            val startPage = when {
                savedPerPdfPage >= 0 -> savedPerPdfPage
                uriStr == prefs.lastPdfUri -> prefs.lastPdfPage
                else -> 0
            }

            val name = queryFileName(uri) ?: "PDF Document"
            tvDocTitle.text = name
            prefs.lastPdfUri = uriStr
            prefs.lastPdfTitle = name

            val safeStart = startPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            currentPageIndex = safeStart
            seekPage.max = (totalPages - 1).coerceAtLeast(0)
            seekPage.progress = safeStart
            tvPageInfo.text = "Page ${safeStart + 1} of $totalPages"
            updateTimerLabels()

            pdfView.setDocument(renderer, safeStart)

            timerActive = true
            mainHandler.removeCallbacks(sessionTicker)
            mainHandler.postDelayed(sessionTicker, 1000L)
            wakeAndScheduleClockDim(4500L)
        } catch (_: Exception) {
            Toast.makeText(this, "Could not read PDF. Try selecting it again.", Toast.LENGTH_LONG).show()
        }
    }

    private fun queryFileName(uri: Uri): String? {
        if (uri.scheme == "file" || uri.scheme == null) {
            return uri.path?.let { File(it).name }
        }
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0)
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun closePdfSafely() {
        try {
            pdfRenderer?.close()
        } catch (_: Exception) {
        }
        try {
            fileDescriptor?.close()
        } catch (_: Exception) {
        }
        pdfRenderer = null
        fileDescriptor = null
    }

    private fun makeRowBtn(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1E3A5F"))
            }
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ================= VECTOR-SHARP ZOOM CONTINUOUS PDF VIEW =================

    private data class HiResTile(
        val pageIndex: Int,
        val docRect: RectF,
        val zoomLevel: Float,
        val bitmap: Bitmap
    )

    private class ContinuousPdfView(
        context: Context,
        private val renderExecutor: java.util.concurrent.ExecutorService,
        private val onSingleTap: () -> Unit,
        private val onVisiblePageChanged: (Int) -> Unit
    ) : View(context) {

        private var renderer: PdfRenderer? = null
        private var pageCount = 0
        private var pendingStartPage = 0

        private var pageHeights = FloatArray(0)
        private var pageTops = FloatArray(0)
        private var totalDocHeight = 0f
        private val pageGapPx = 12f * resources.displayMetrics.density

        private var zoom = 1f
        private var scrollXPos = 0f
        private var scrollYPos = 0f

        private var darkInvert = false
        private val scroller = OverScroller(context)
        private val inFlightPages = ConcurrentHashMap.newKeySet<Int>()
        private val hiResTiles = ConcurrentHashMap<Int, HiResTile>()
        private val tileHandler = Handler(Looper.getMainLooper())
        @Volatile
        private var tileGeneration = 0

        private val hiResRefreshRunnable = Runnable {
            renderVisibleHiResTiles()
        }

        private val invertFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 238f,
                    0f, -1f, 0f, 0f, 238f,
                    0f, 0f, -1f, 0f, 238f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        private val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 13f * resources.displayMetrics.density
            textAlign = Paint.Align.CENTER
        }

        private val cacheKb = minOf(64 * 1024, (Runtime.getRuntime().maxMemory() / 1024 / 4).toInt().coerceAtLeast(32 * 1024))
        private val bitmapCache = object : LruCache<Int, Bitmap>(cacheKb) {
            override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }

        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldZoom = zoom
                val newZoom = (zoom * detector.scaleFactor).coerceIn(1f, 5.0f)
                if (newZoom != oldZoom) {
                    val ratio = newZoom / oldZoom
                    scrollXPos = (scrollXPos + detector.focusX) * ratio - detector.focusX
                    scrollYPos = (scrollYPos + detector.focusY) * ratio - detector.focusY
                    zoom = newZoom
                    clampScroll()
                    if (zoom <= 1.15f) clearHiResTiles()
                    invalidate()
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                scheduleHiResRefresh()
            }
        })

        private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                if (!scroller.isFinished) scroller.forceFinished(true)
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onSingleTap()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val oldZoom = zoom
                val targetZoom = if (zoom > 1.35f) 1f else 2.5f
                val ratio = targetZoom / oldZoom
                scrollXPos = if (targetZoom == 1f) 0f else (scrollXPos + e.x) * ratio - e.x
                scrollYPos = (scrollYPos + e.y) * ratio - e.y
                zoom = targetZoom
                clampScroll()
                if (zoom <= 1.15f) clearHiResTiles() else scheduleHiResRefresh()
                invalidate()
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                scrollXPos += distanceX
                scrollYPos += distanceY
                clampScroll()
                notifyCenterPage()
                if (zoom > 1.2f) scheduleHiResRefresh()
                invalidate()
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                scroller.fling(
                    scrollXPos.roundToInt(),
                    scrollYPos.roundToInt(),
                    (-velocityX).roundToInt(),
                    (-velocityY).roundToInt(),
                    0, maxScrollX().roundToInt(),
                    0, maxScrollY().roundToInt()
                )
                postInvalidateOnAnimation()
                return true
            }
        })

        fun setDarkInvertMode(invert: Boolean) {
            darkInvert = invert
            invalidate()
        }

        fun setDocument(pdfRenderer: PdfRenderer, startPage: Int) {
            releaseResources()
            renderer = pdfRenderer
            pageCount = pdfRenderer.pageCount
            pendingStartPage = startPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            zoom = 1f
            scrollXPos = 0f
            scrollYPos = 0f
            if (width > 0) initPageGeometry()
            invalidate()
        }

        fun scrollToPage(index: Int) {
            if (index !in 0 until pageCount || pageTops.size <= index) return
            if (!scroller.isFinished) scroller.forceFinished(true)
            scrollYPos = pageTops[index] * zoom
            clampScroll()
            onVisiblePageChanged(index)
            if (zoom > 1.2f) scheduleHiResRefresh()
            invalidate()
        }

        fun captureRegionForLens(region: Rect): Bitmap? {
            if (width <= 0 || height <= 0) return null
            val safeLeft = region.left.coerceIn(0, width - 20)
            val safeTop = region.top.coerceIn(0, height - 20)
            val safeRight = region.right.coerceIn(safeLeft + 20, width)
            val safeBottom = region.bottom.coerceIn(safeTop + 20, height)
            val cw = safeRight - safeLeft
            val ch = safeBottom - safeTop
            return try {
                val out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                c.drawColor(Color.WHITE)
                c.translate(-safeLeft.toFloat(), -safeTop.toFloat())
                drawVisiblePages(c, forceLightOriginal = true)
                out
            } catch (_: Exception) {
                null
            }
        }

        fun releaseResources() {
            tileHandler.removeCallbacks(hiResRefreshRunnable)
            clearHiResTiles()
            inFlightPages.clear()
            bitmapCache.evictAll()
            renderer = null
            pageCount = 0
            pageHeights = FloatArray(0)
            pageTops = FloatArray(0)
            totalDocHeight = 0f
        }

        private fun clearHiResTiles() {
            tileGeneration++
            hiResTiles.clear()
        }

        private fun scheduleHiResRefresh() {
            tileHandler.removeCallbacks(hiResRefreshRunnable)
            if (zoom > 1.18f) {
                tileHandler.postDelayed(hiResRefreshRunnable, 140L)
            }
        }

        private fun renderVisibleHiResTiles() {
            val docRenderer = renderer ?: return
            if (pageCount <= 0 || pageTops.isEmpty() || width <= 0 || height <= 0 || zoom <= 1.18f) return

            val gen = ++tileGeneration
            val snapZoom = zoom
            val snapScrollX = scrollXPos
            val snapScrollY = scrollYPos
            val viewW = width.toFloat()
            val viewH = height.toFloat()
            val pageScreenW = viewW * snapZoom

            val viewTopDoc = (snapScrollY / snapZoom).coerceAtLeast(0f)
            val viewBotDoc = ((snapScrollY + viewH) / snapZoom).coerceAtMost(totalDocHeight)
            val firstIdx = findPageAtDocY(viewTopDoc)
            val lastIdx = findPageAtDocY(viewBotDoc)

            val jobs = mutableListOf<Triple<Int, RectF, RectF>>()
            for (i in firstIdx..lastIdx) {
                val pageLeft = -snapScrollX
                val pageTop = pageTops[i] * snapZoom - snapScrollY
                val pageScreenH = pageHeights[i] * snapZoom
                val dst = RectF(pageLeft, pageTop, pageLeft + pageScreenW, pageTop + pageScreenH)

                val vis = RectF(
                    maxOf(0f, dst.left),
                    maxOf(0f, dst.top),
                    minOf(viewW, dst.right),
                    minOf(viewH, dst.bottom)
                )
                if (vis.width() > 24f && vis.height() > 24f) {
                    val docRect = RectF(
                        (vis.left - dst.left) / snapZoom,
                        (vis.top - dst.top) / snapZoom,
                        (vis.right - dst.left) / snapZoom,
                        (vis.bottom - dst.top) / snapZoom
                    )
                    jobs.add(Triple(i, vis, docRect))
                }
            }

            renderExecutor.execute {
                for ((idx, vis, docRect) in jobs) {
                    if (gen != tileGeneration || renderer !== docRenderer) return@execute
                    try {
                        val maxSide = maxOf(vis.width(), vis.height())
                        val tileScale = if (maxSide > 1440f) 1440f / maxSide else 1.0f
                        val bmpW = (vis.width() * tileScale).roundToInt().coerceAtLeast(32)
                        val bmpH = (vis.height() * tileScale).roundToInt().coerceAtLeast(32)

                        var compactTile: Bitmap? = null
                        synchronized(docRenderer) {
                            val page = docRenderer.openPage(idx)
                            val pageLeft = -snapScrollX
                            val pageTop = pageTops[idx] * snapZoom - snapScrollY
                            val pageScreenH = pageHeights[idx] * snapZoom

                            val sx = (pageScreenW / page.width.coerceAtLeast(1).toFloat()) * tileScale
                            val sy = (pageScreenH / page.height.coerceAtLeast(1).toFloat()) * tileScale

                            val matrix = Matrix()
                            matrix.setScale(sx, sy)
                            matrix.postTranslate((pageLeft - vis.left) * tileScale, (pageTop - vis.top) * tileScale)

                            val argb = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            argb.eraseColor(Color.WHITE)
                            page.render(argb, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()

                            compactTile = argb.copy(Bitmap.Config.RGB_565, false)
                            argb.recycle()
                        }

                        val ready = compactTile
                        if (ready != null && gen == tileGeneration && renderer === docRenderer) {
                            hiResTiles[idx] = HiResTile(idx, docRect, snapZoom, ready)
                            postInvalidateOnAnimation()
                        } else {
                            ready?.recycle()
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && renderer != null && pageCount > 0) {
                if (oldw > 0 && pageTops.isNotEmpty()) {
                    pendingStartPage = findPageAtDocY(((scrollYPos + oldh * 0.25f) / zoom).coerceAtLeast(0f))
                    zoom = 1f
                    scrollXPos = 0f
                    clearHiResTiles()
                    inFlightPages.clear()
                    bitmapCache.evictAll()
                }
                initPageGeometry()
            }
        }

        private fun initPageGeometry() {
            val r = renderer ?: return
            if (width <= 0 || pageCount <= 0) return

            var defaultRatio = 1.414f
            try {
                synchronized(r) {
                    val p0 = r.openPage(0)
                    defaultRatio = p0.height.toFloat() / p0.width.coerceAtLeast(1)
                    p0.close()
                }
            } catch (_: Exception) {
            }

            val defaultH = width * defaultRatio
            pageHeights = FloatArray(pageCount) { defaultH }
            rebuildPageTops()

            if (pendingStartPage in 0 until pageCount) {
                scrollYPos = pageTops[pendingStartPage] * zoom
                clampScroll()
                pendingStartPage = -1
            }

            val docRenderer = r
            val viewW = width.toFloat()
            renderExecutor.execute {
                val measured = FloatArray(pageCount)
                var changed = false
                try {
                    for (i in 0 until pageCount) {
                        if (renderer !== docRenderer) return@execute
                        synchronized(docRenderer) {
                            val page = docRenderer.openPage(i)
                            val h = viewW * (page.height.toFloat() / page.width.coerceAtLeast(1))
                            page.close()
                            measured[i] = h
                            if (abs(h - defaultH) > 4f) changed = true
                        }
                    }
                } catch (_: Exception) {
                    return@execute
                }
                if (changed && renderer === docRenderer) {
                    post {
                        if (renderer === docRenderer && measured.size == pageCount) {
                            pageHeights = measured
                            rebuildPageTops()
                            clampScroll()
                            invalidate()
                        }
                    }
                }
            }
        }

        private fun rebuildPageTops() {
            pageTops = FloatArray(pageCount)
            var y = 0f
            for (i in 0 until pageCount) {
                pageTops[i] = y
                y += pageHeights[i] + pageGapPx
            }
            totalDocHeight = (y - pageGapPx).coerceAtLeast(0f)
        }

        private fun maxScrollX(): Float = (width * zoom - width).coerceAtLeast(0f)

        private fun maxScrollY(): Float = (totalDocHeight * zoom - height).coerceAtLeast(0f)

        private fun clampScroll() {
            scrollXPos = scrollXPos.coerceIn(0f, maxScrollX())
            scrollYPos = scrollYPos.coerceIn(0f, maxScrollY())
        }

        private fun notifyCenterPage() {
            if (pageCount <= 0 || pageTops.isEmpty()) return
            val centerDocY = (scrollYPos + height * 0.4f) / zoom
            onVisiblePageChanged(findPageAtDocY(centerDocY))
        }

        private fun findPageAtDocY(docY: Float): Int {
            var lo = 0
            var hi = pageCount - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val top = pageTops[mid]
                val bot = top + pageHeights[mid] + pageGapPx
                when {
                    docY < top -> hi = mid - 1
                    docY > bot -> lo = mid + 1
                    else -> return mid
                }
            }
            return lo.coerceIn(0, pageCount - 1)
        }

        override fun computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollXPos = scroller.currX.toFloat()
                scrollYPos = scroller.currY.toFloat()
                clampScroll()
                notifyCenterPage()
                postInvalidateOnAnimation()
                if (scroller.isFinished && zoom > 1.2f) scheduleHiResRefresh()
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP && zoom > 1.2f && scroller.isFinished) {
                scheduleHiResRefresh()
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            drawVisiblePages(canvas, forceLightOriginal = false)
        }

        private fun drawVisiblePages(canvas: Canvas, forceLightOriginal: Boolean) {
            if (pageCount <= 0 || pageTops.isEmpty() || width <= 0) return

            val viewTopDoc = (scrollYPos / zoom) - 100f
            val viewBotDoc = ((scrollYPos + height) / zoom) + 100f
            val firstIdx = findPageAtDocY(viewTopDoc.coerceAtLeast(0f))
            val lastIdx = findPageAtDocY(viewBotDoc.coerceAtMost(totalDocHeight))

            pagePaint.colorFilter = if (darkInvert && !forceLightOriginal) invertFilter else null
            placeholderPaint.color = if (darkInvert && !forceLightOriginal) Color.parseColor("#161B26") else Color.WHITE

            val pageScreenW = width * zoom
            for (i in firstIdx..lastIdx) {
                val left = -scrollXPos
                val top = pageTops[i] * zoom - scrollYPos
                val dst = RectF(left, top, left + pageScreenW, top + pageHeights[i] * zoom)

                val bmp = bitmapCache.get(i)
                if (bmp != null && !bmp.isRecycled) {
                    canvas.drawBitmap(bmp, null, dst, pagePaint)
                } else {
                    canvas.drawRect(dst, placeholderPaint)
                    canvas.drawText("Page ${i + 1}", dst.centerX(), dst.centerY(), badgePaint)
                    if (!forceLightOriginal) requestPageRender(i)
                }

                val hiRes = hiResTiles[i]
                if (hiRes != null && !hiRes.bitmap.isRecycled && zoom > 1.15f) {
                    val tileDst = RectF(
                        left + hiRes.docRect.left * zoom,
                        top + hiRes.docRect.top * zoom,
                        left + hiRes.docRect.right * zoom,
                        top + hiRes.docRect.bottom * zoom
                    )
                    canvas.drawBitmap(hiRes.bitmap, null, tileDst, pagePaint)
                }
            }

            if (!forceLightOriginal && lastIdx + 1 < pageCount && bitmapCache.get(lastIdx + 1) == null) {
                requestPageRender(lastIdx + 1)
            }
        }

        private fun requestPageRender(index: Int) {
            val docRenderer = renderer ?: return
            if (index !in 0 until pageCount) return
            if (bitmapCache.get(index) != null || !inFlightPages.add(index)) return

            val targetW = (width * 1.25f).roundToInt().coerceIn(800, 1440)
            renderExecutor.execute {
                try {
                    if (renderer !== docRenderer) return@execute
                    var compactBmp: Bitmap? = null
                    synchronized(docRenderer) {
                        val page = docRenderer.openPage(index)
                        val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                        val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val argb = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        argb.eraseColor(Color.WHITE)
                        page.render(argb, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        compactBmp = argb.copy(Bitmap.Config.RGB_565, false)
                        argb.recycle()
                    }
                    val ready = compactBmp
                    if (ready != null && renderer === docRenderer) {
                        bitmapCache.put(index, ready)
                        postInvalidateOnAnimation()
                    }
                } catch (_: Exception) {
                } finally {
                    inFlightPages.remove(index)
                }
            }
        }
    }

    companion object {
        const val EXTRA_PDF_URI = "extra_pdf_uri"
    }
}

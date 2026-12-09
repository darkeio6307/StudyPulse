package com.darkeio.studypulse

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.TextUtils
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
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class PdfReaderActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var rootStage: FrameLayout
    private lateinit var pdfImageView: ZoomablePdfView

    // Hidden Slide-Out Drawer Views
    private lateinit var drawerBackdrop: FrameLayout
    private lateinit var drawerPanel: LinearLayout
    private lateinit var tvDocTitle: TextView
    private lateinit var tvSessionTimer: TextView
    private lateinit var tvPageInfo: TextView
    private lateinit var seekPage: SeekBar
    private lateinit var btnDarkInvert: TextView
    private lateinit var btnKeepAwake: TextView

    private val renderExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var currentPageIndex = 0
    private var totalPages = 0
    private var darkInvertOn = true
    private var drawerOpen = false

    // Auto study timer while PDF is open
    private var sessionSeconds = 0L
    private var pendingFlushSeconds = 0L
    private var timerActive = false

    private val sessionTicker = object : Runnable {
        override fun run() {
            if (!timerActive) return
            sessionSeconds++
            pendingFlushSeconds++
            val m = sessionSeconds / 60
            val s = sessionSeconds % 60
            tvSessionTimer.text = String.format(Locale.ENGLISH, "Study Session: %02d:%02d", m, s)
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
            openPdfUri(uri, 0)
        } else if (pdfRenderer == null) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)
        darkInvertOn = prefs.pdfDarkMode

        applyImmersiveFullScreen()
        syncKeepScreenOnFlag()
        buildFullScreenUi()
        setupBackHandler()
        handleIncomingIntent(intent)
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
        if (pdfRenderer != null) {
            timerActive = true
            mainHandler.removeCallbacks(sessionTicker)
            mainHandler.postDelayed(sessionTicker, 1000L)
        }
    }

    override fun onPause() {
        timerActive = false
        mainHandler.removeCallbacks(sessionTicker)
        if (pendingFlushSeconds > 0L) {
            prefs.addStudySeconds(pendingFlushSeconds)
            pendingFlushSeconds = 0L
            WidgetRefreshHelper.refreshAllWidgets(this)
        }
        super.onPause()
    }

    override fun onDestroy() {
        closePdfSafely()
        renderExecutor.shutdownNow()
        super.onDestroy()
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
                if (drawerOpen) closeDrawer() else finish()
            }
        })
    }

    private fun buildFullScreenUi() {
        rootStage = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(0, 0, 0, 0)
        }

        // 1. Edge-to-edge zero-border PDF canvas
        pdfImageView = ZoomablePdfView(
            context = this,
            onSingleTap = { toggleDrawer() },
            onSwipeNext = { if (currentPageIndex + 1 < totalPages) renderPage(currentPageIndex + 1) },
            onSwipePrev = { if (currentPageIndex > 0) renderPage(currentPageIndex - 1) }
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootStage.addView(pdfImageView)

        // 2. Hidden Slide-Out Control Drawer (opened on single tap)
        drawerBackdrop = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#75020617"))
            visibility = View.GONE
            setOnClickListener { closeDrawer() }
        }

        drawerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                dp(292),
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.END
            )
            setBackgroundColor(Color.parseColor("#F4061226"))
            setPadding(dp(18), dp(42), dp(18), dp(28))
            setOnClickListener { }
        }

        // Document Info Header
        val lblHeader = TextView(this).apply {
            text = "NOVAPULSE READER"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        tvDocTitle = TextView(this).apply {
            text = "PDF Document"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        }
        tvSessionTimer = TextView(this).apply {
            text = "Study Session: 00:00"
            setTextColor(Color.parseColor("#FBBF24"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(6), 0, dp(16))
        }

        drawerPanel.addView(lblHeader)
        drawerPanel.addView(tvDocTitle)
        drawerPanel.addView(tvSessionTimer)

        // Page Jump Card
        val pageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_glass_card)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        tvPageInfo = TextView(this).apply {
            text = "Page 0 / 0"
            setTextColor(Color.parseColor("#F8FAFC"))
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
                        tvPageInfo.text = "Page ${progress + 1} / $totalPages"
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val idx = sb?.progress ?: return
                    if (idx in 0 until totalPages && idx != currentPageIndex) {
                        renderPage(idx)
                    }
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
        val btnPrev = makeRowBtn("Previous") {
            if (currentPageIndex > 0) renderPage(currentPageIndex - 1)
        }
        val btnNext = makeRowBtn("Next") {
            if (currentPageIndex + 1 < totalPages) renderPage(currentPageIndex + 1)
        }
        (btnPrev.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
        (btnNext.layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
        navRow.addView(btnPrev)
        navRow.addView(btnNext)

        pageCard.addView(tvPageInfo)
        pageCard.addView(seekPage)
        pageCard.addView(navRow)
        drawerPanel.addView(pageCard)

        // Action Controls
        val btnCircle = makeDrawerActionBtn("Circle to Search", true) {
            closeDrawer()
            mainHandler.postDelayed({ triggerCircleSearch() }, 200L)
        }

        btnDarkInvert = makeDrawerActionBtn(
            if (darkInvertOn) "Dark Reading Mode: ON" else "Dark Reading Mode: OFF",
            false
        ) {
            darkInvertOn = !darkInvertOn
            prefs.pdfDarkMode = darkInvertOn
            applyInvertFilter()
            btnDarkInvert.text = if (darkInvertOn) "Dark Reading Mode: ON" else "Dark Reading Mode: OFF"
        }

        btnKeepAwake = makeDrawerActionBtn(
            if (prefs.keepScreenAwake) "Keep Screen ON: ON" else "Keep Screen ON: OFF",
            false
        ) {
            prefs.keepScreenAwake = !prefs.keepScreenAwake
            syncKeepScreenOnFlag()
            btnKeepAwake.text = if (prefs.keepScreenAwake) "Keep Screen ON: ON" else "Keep Screen ON: OFF"
        }

        val btnOpenPdf = makeDrawerActionBtn("Open Another PDF", false) {
            pdfPicker.launch(arrayOf("application/pdf"))
        }

        val btnExit = makeDrawerActionBtn("Close Reader", false) {
            finish()
        }.apply {
            setTextColor(Color.parseColor("#F87171"))
        }

        val tipText = TextView(this).apply {
            text = "Swipe left/right to flip pages • Pinch or double-tap to zoom • Tap center to hide controls"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10.5f
            setPadding(dp(4), dp(16), dp(4), 0)
        }

        drawerPanel.addView(btnCircle)
        drawerPanel.addView(btnDarkInvert)
        drawerPanel.addView(btnKeepAwake)
        drawerPanel.addView(btnOpenPdf)
        drawerPanel.addView(btnExit)
        drawerPanel.addView(tipText)

        drawerBackdrop.addView(drawerPanel)
        rootStage.addView(drawerBackdrop)

        setContentView(rootStage)
        applyInvertFilter()
    }

    private fun toggleDrawer() {
        if (drawerOpen) closeDrawer() else openDrawer()
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        drawerBackdrop.visibility = View.VISIBLE
        drawerPanel.translationX = dp(300).toFloat()
        drawerPanel.animate()
            .translationX(0f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun closeDrawer() {
        if (!drawerOpen) return
        drawerOpen = false
        drawerPanel.animate()
            .translationX(dp(300).toFloat())
            .setDuration(170L)
            .withEndAction {
                drawerBackdrop.visibility = View.GONE
                applyImmersiveFullScreen()
            }
            .start()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val externalUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null
        val extraUriStr = intent?.getStringExtra(EXTRA_PDF_URI)
        val uriToOpen = externalUri
            ?: extraUriStr?.let { Uri.parse(it) }
            ?: prefs.lastPdfUri?.let { Uri.parse(it) }

        if (uriToOpen != null) {
            val resumePage = if (uriToOpen.toString() == prefs.lastPdfUri) prefs.lastPdfPage else 0
            openPdfUri(uriToOpen, resumePage)
        } else {
            pdfPicker.launch(arrayOf("application/pdf"))
        }
    }

    private fun openPdfUri(uri: Uri, startPage: Int) {
        closePdfSafely()
        try {
            val pfd = contentResolver.openFileDescriptor(uri, "r")
            if (pfd == null) {
                Toast.makeText(this, "Unable to open this PDF file", Toast.LENGTH_SHORT).show()
                return
            }
            val renderer = PdfRenderer(pfd)
            fileDescriptor = pfd
            pdfRenderer = renderer
            totalPages = renderer.pageCount

            val name = queryFileName(uri) ?: "PDF Document"
            tvDocTitle.text = name
            prefs.lastPdfUri = uri.toString()
            prefs.lastPdfTitle = name

            seekPage.max = (totalPages - 1).coerceAtLeast(0)
            val safePage = startPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            renderPage(safePage)

            timerActive = true
            mainHandler.removeCallbacks(sessionTicker)
            mainHandler.postDelayed(sessionTicker, 1000L)
        } catch (_: Exception) {
            Toast.makeText(this, "Could not read PDF. Try selecting it again.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderPage(index: Int) {
        val renderer = pdfRenderer ?: return
        if (index !in 0 until renderer.pageCount) return
        currentPageIndex = index
        prefs.lastPdfPage = index
        tvPageInfo.text = "Page ${index + 1} / $totalPages"
        seekPage.progress = index

        renderExecutor.execute {
            try {
                synchronized(renderer) {
                    val page = renderer.openPage(index)
                    val targetW = (resources.displayMetrics.widthPixels * 1.55f).toInt().coerceAtMost(2000)
                    val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                    val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    mainHandler.post {
                        pdfImageView.setPdfBitmap(bmp)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun applyInvertFilter() {
        if (darkInvertOn) {
            val invert = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 240f,
                    0f, -1f, 0f, 0f, 240f,
                    0f, 0f, -1f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            pdfImageView.colorFilter = ColorMatrixColorFilter(invert)
            rootStage.setBackgroundColor(Color.parseColor("#0F0F0F"))
        } else {
            pdfImageView.colorFilter = null
            rootStage.setBackgroundColor(Color.WHITE)
        }
    }

    private fun triggerCircleSearch() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Enable 'Display Over Apps' in Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        val svcIntent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_TRIGGER_CIRCLE
        }
        ContextCompat.startForegroundService(this, svcIntent)
    }

    private fun queryFileName(uri: Uri): String? {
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
            setTextColor(Color.parseColor("#E2E8F0"))
            setBackgroundColor(Color.parseColor("#1E3A5F"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun makeDrawerActionBtn(label: String, highlight: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(if (highlight) "#FDE047" else "#F8FAFC"))
            setBackgroundResource(if (highlight) R.drawable.bg_widget_chamfered else R.drawable.bg_glass_card)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { topMargin = dp(10) }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private class ZoomablePdfView(
        context: Context,
        private val onSingleTap: () -> Unit,
        private val onSwipeNext: () -> Unit,
        private val onSwipePrev: () -> Unit
    ) : AppCompatImageView(context) {

        private val matrixState = Matrix()
        private var currentScale = 1f
        private var baseScale = 1f
        private var lastX = 0f
        private var lastY = 0f
        private var dragging = false
        private var currentBmp: Bitmap? = null

        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val next = (currentScale * detector.scaleFactor).coerceIn(baseScale, baseScale * 4.5f)
                val applied = next / currentScale
                currentScale = next
                matrixState.postScale(applied, applied, detector.focusX, detector.focusY)
                imageMatrix = matrixState
                return true
            }
        })

        private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                onSingleTap()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (currentScale > baseScale * 1.25f) {
                    fitBitmap()
                } else {
                    val target = baseScale * 2.3f
                    val applied = target / currentScale
                    currentScale = target
                    matrixState.postScale(applied, applied, e.x, e.y)
                    imageMatrix = matrixState
                }
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null || currentScale > baseScale * 1.08f) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > abs(dy) && abs(dx) > 90f && abs(velocityX) > 250f) {
                    if (dx < 0) onSwipeNext() else onSwipePrev()
                    return true
                }
                return false
            }
        })

        init {
            scaleType = ScaleType.MATRIX
        }

        fun setPdfBitmap(bmp: Bitmap) {
            val old = currentBmp
            currentBmp = bmp
            setImageBitmap(bmp)
            post { fitBitmap() }
            if (old != null && old != bmp && !old.isRecycled) {
                postDelayed({ old.recycle() }, 150L)
            }
        }

        private fun fitBitmap() {
            val bmp = currentBmp ?: return
            if (width <= 0 || height <= 0) return
            matrixState.reset()
            val sx = width.toFloat() / bmp.width
            val sy = height.toFloat() / bmp.height
            baseScale = minOf(sx, sy)
            currentScale = baseScale
            val dx = (width - bmp.width * baseScale) / 2f
            val dy = (height - bmp.height * baseScale) / 2f
            matrixState.postScale(baseScale, baseScale)
            matrixState.postTranslate(dx, dy)
            imageMatrix = matrixState
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    dragging = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging && !scaleDetector.isInProgress && currentScale > baseScale * 1.03f) {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        matrixState.postTranslate(dx, dy)
                        imageMatrix = matrixState
                        lastX = event.x
                        lastY = event.y
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
            }
            return true
        }
    }

    companion object {
        const val EXTRA_PDF_URI = "extra_pdf_uri"
    }
}

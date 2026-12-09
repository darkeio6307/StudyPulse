package com.darkeio.studypulse

import android.app.ActivityOptions
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class PdfReaderActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var rootStage: FrameLayout
    private lateinit var pdfView: ContinuousPdfView

    // Hidden Slide-Out Drawer Views
    private lateinit var drawerBackdrop: FrameLayout
    private lateinit var drawerPanel: LinearLayout
    private lateinit var tvDocTitle: TextView
    private lateinit var tvSessionTimer: TextView
    private lateinit var tvPageInfo: TextView
    private lateinit var seekPage: SeekBar
    private lateinit var btnDarkInvert: TextView
    private lateinit var btnKeepAwake: TextView

    // Direct 0%-Popup In-App Circle Overlay
    private var localCircleView: CircleOverlayView? = null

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
        pdfView.releaseResources()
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
                when {
                    localCircleView != null -> removeLocalCircleOverlay()
                    drawerOpen -> closeDrawer()
                    else -> finish()
                }
            }
        })
    }

    private fun buildFullScreenUi() {
        rootStage = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(if (darkInvertOn) Color.parseColor("#0B0E14") else Color.parseColor("#E2E8F0"))
        }

        // 1. Google Drive-style Continuous Vertical Scroll + Pinch-Zoom PDF View
        pdfView = ContinuousPdfView(
            context = this,
            renderExecutor = renderExecutor,
            onSingleTap = { toggleDrawer() },
            onVisiblePageChanged = { pageIdx ->
                if (pageIdx != currentPageIndex) {
                    currentPageIndex = pageIdx
                    prefs.lastPdfPage = pageIdx
                    tvPageInfo.text = "Page ${pageIdx + 1} / $totalPages"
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

        // 2. Hidden Slide-Out Control Drawer (Single tap anywhere to open/close)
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
                dp(294),
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.END
            )
            setBackgroundColor(Color.parseColor("#F5061226"))
            setPadding(dp(18), dp(42), dp(18), dp(26))
            setOnClickListener { }
        }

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
                    if (idx in 0 until totalPages) {
                        pdfView.scrollToPage(idx)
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
            if (currentPageIndex > 0) pdfView.scrollToPage(currentPageIndex - 1)
        }
        val btnNext = makeRowBtn("Next") {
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

        // Action Controls
        val btnCircle = makeDrawerActionBtn("Circle to Search (Instant)", true) {
            closeDrawer()
            mainHandler.postDelayed({ startZeroPopupCircleSearch() }, 180L)
        }

        btnDarkInvert = makeDrawerActionBtn(
            if (darkInvertOn) "Dark Reading Mode: ON" else "Dark Reading Mode: OFF",
            false
        ) {
            darkInvertOn = !darkInvertOn
            prefs.pdfDarkMode = darkInvertOn
            pdfView.setDarkInvertMode(darkInvertOn)
            rootStage.setBackgroundColor(if (darkInvertOn) Color.parseColor("#0B0E14") else Color.parseColor("#E2E8F0"))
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
            text = "Scroll smoothly up/down like Drive • Pinch or double-tap to zoom • Tap once for controls"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10.5f
            setPadding(dp(4), dp(14), dp(4), 0)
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
    }

    private fun toggleDrawer() {
        if (drawerOpen) closeDrawer() else openDrawer()
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        drawerBackdrop.visibility = View.VISIBLE
        drawerPanel.translationX = dp(300).toFloat()
        drawerPanel.animate().translationX(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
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

    // ================= 0% POPUP DIRECT CIRCLE TO SEARCH =================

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
            onCancelled = {
                removeLocalCircleOverlay()
            }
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
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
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

    // ================= PDF DOCUMENT LOADING =================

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
        pdfView.releaseResources()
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

            val safeStart = startPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            currentPageIndex = safeStart
            seekPage.max = (totalPages - 1).coerceAtLeast(0)
            seekPage.progress = safeStart
            tvPageInfo.text = "Page ${safeStart + 1} / $totalPages"

            pdfView.setDocument(renderer, safeStart)

            timerActive = true
            mainHandler.removeCallbacks(sessionTicker)
            mainHandler.postDelayed(sessionTicker, 1000L)
        } catch (_: Exception) {
            Toast.makeText(this, "Could not read PDF. Try selecting it again.", Toast.LENGTH_LONG).show()
        }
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

    // ================= GOOGLE DRIVE-STYLE CONTINUOUS VERTICAL PDF VIEW =================

    private class ContinuousPdfView(
        context: Context,
        private val renderExecutor: java.util.concurrent.ExecutorService,
        private val onSingleTap: () -> Unit,
        private val onVisiblePageChanged: (Int) -> Unit
    ) : View(context) {

        private var renderer: PdfRenderer? = null
        private var pageCount = 0
        private var pendingStartPage = 0

        // Unscaled (1.0x) virtual document coordinates
        private var pageHeights = FloatArray(0)
        private var pageTops = FloatArray(0)
        private var totalDocHeight = 0f
        private val pageGapPx = 14f * resources.displayMetrics.density

        private var zoom = 1f
        private var scrollXPos = 0f
        private var scrollYPos = 0f

        private var darkInvert = true
        private val scroller = OverScroller(context)
        private val inFlightPages = ConcurrentHashMap.newKeySet<Int>()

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
        private val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 13f * resources.displayMetrics.density
            textAlign = Paint.Align.CENTER
        }

        // Memory-safe ~26 MB LRU Cache (keeps 4-5 sharp pages in RAM)
        private val bitmapCache = object : LruCache<Int, Bitmap>(26 * 1024) {
            override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }

        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldZoom = zoom
                val newZoom = (zoom * detector.scaleFactor).coerceIn(1f, 4.0f)
                if (newZoom != oldZoom) {
                    val ratio = newZoom / oldZoom
                    scrollXPos = (scrollXPos + detector.focusX) * ratio - detector.focusX
                    scrollYPos = (scrollYPos + detector.focusY) * ratio - detector.focusY
                    zoom = newZoom
                    clampScroll()
                    invalidate()
                }
                return true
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
                val targetZoom = if (zoom > 1.35f) 1f else 2.25f
                val ratio = targetZoom / oldZoom
                scrollXPos = if (targetZoom == 1f) 0f else (scrollXPos + e.x) * ratio - e.x
                scrollYPos = (scrollYPos + e.y) * ratio - e.y
                zoom = targetZoom
                clampScroll()
                invalidate()
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                scrollXPos += distanceX
                scrollYPos += distanceY
                clampScroll()
                notifyCenterPage()
                invalidate()
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                val maxX = maxScrollX().roundToInt()
                val maxY = maxScrollY().roundToInt()
                scroller.fling(
                    scrollXPos.roundToInt(),
                    scrollYPos.roundToInt(),
                    (-velocityX).roundToInt(),
                    (-velocityY).roundToInt(),
                    0, maxX,
                    0, maxY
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
            if (width > 0) {
                initPageGeometry()
            }
            invalidate()
        }

        fun scrollToPage(index: Int) {
            if (index !in 0 until pageCount || pageTops.size <= index) return
            if (!scroller.isFinished) scroller.forceFinished(true)
            scrollYPos = pageTops[index] * zoom
            clampScroll()
            onVisiblePageChanged(index)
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
            inFlightPages.clear()
            bitmapCache.evictAll()
            renderer = null
            pageCount = 0
            pageHeights = FloatArray(0)
            pageTops = FloatArray(0)
            totalDocHeight = 0f
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && renderer != null && pageCount > 0) {
                initPageGeometry()
            }
        }

        private fun initPageGeometry() {
            val r = renderer ?: return
            if (width <= 0 || pageCount <= 0) return

            // Measure Page 0 aspect ratio immediately for instant zero-lag launch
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

            // Refine exact heights for mixed-size PDFs in background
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
                            if (kotlin.math.abs(h - defaultH) > 4f) changed = true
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
            val idx = findPageAtDocY(centerDocY)
            onVisiblePageChanged(idx)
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
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            drawVisiblePages(canvas, forceLightOriginal = false)
        }

        private fun drawVisiblePages(canvas: Canvas, forceLightOriginal: Boolean) {
            if (pageCount <= 0 || pageTops.isEmpty() || width <= 0) return

            val viewTopDoc = (scrollYPos / zoom) - 180f
            val viewBotDoc = ((scrollYPos + height) / zoom) + 180f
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
            }

            // Pre-render 1 page ahead for butter-smooth scrolling
            if (!forceLightOriginal && lastIdx + 1 < pageCount && bitmapCache.get(lastIdx + 1) == null) {
                requestPageRender(lastIdx + 1)
            }
        }

        private fun requestPageRender(index: Int) {
            val docRenderer = renderer ?: return
            if (index !in 0 until pageCount) return
            if (bitmapCache.get(index) != null || !inFlightPages.add(index)) return

            val targetW = (width * 1.45f).roundToInt().coerceIn(720, 1750)
            renderExecutor.execute {
                try {
                    if (renderer !== docRenderer) return@execute
                    var renderedBmp: Bitmap? = null
                    synchronized(docRenderer) {
                        val page = docRenderer.openPage(index)
                        val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                        val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        renderedBmp = bmp
                    }
                    val ready = renderedBmp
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

package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.LruCache
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors

/**
 * PdfReaderActivity v8.5 — Flagship NovaPulse HD PDF Studio:
 * - Crisp Native PdfRenderer with Smooth 1x-5x Pinch-Zoom, Double-Tap Zoom, Night Mode & Landscape Support
 * - Floating Rounded Smart Glass Panel (NOT old full-height edge-to-edge drawer) with real GPU Blur on Android 12+
 * - Built-in Music Studio: Floating Mini-Player + Song Controls + Instant Online Search + Liked/Recent/Vibe/Local Song List
 * - 1-Tap "Ask Gemini" Button (shares current PDF directly to Gemini app via FileProvider so you can ask doubts immediately)
 * - Tap-to-Active Auto-Dimming Per-PDF Study Timer + Clean PYQ Title Resolution
 */
class PdfReaderActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PDF_URI = "extra_pdf_uri"
        const val EXTRA_PDF_TITLE = "extra_pdf_title"
    }

    private lateinit var prefs: PrefsManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val renderExecutor = Executors.newSingleThreadExecutor()
    private val renderLock = Any()

    private var pdfUri: Uri? = null
    private var pdfUriStr: String = ""
    private var pdfDisplayTitle: String = "Document.pdf"
    private var pfd: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var totalPages: Int = 0
    private var currentPageIndex: Int = 0

    private var nightInvertMode: Boolean = false
    private var keepAwakeMode: Boolean = true
    private var chromeVisible: Boolean = true
    private var miniMusicCollapsed: Boolean = false

    // Per-PDF Reading Timer (synced with novapulse_pdf_v44 so Study & PYQ cards show exact time!)
    private var timerSeconds: Long = 0L
    private var timerRunning: Boolean = false
    private var timerTickRunnable: Runnable? = null
    private var timerDimRunnable: Runnable? = null

    // Smart Floating Panel state
    private var smartPanelOpen: Boolean = false
    private var activePanelTab: Int = 0 // 0 = Tools, 1 = Music
    private var activePanelMusicFilter: String = "RECENT"
    private var panelTracksList: List<NovaTrack> = emptyList()

    // Core UI Views
    private lateinit var rootFrame: FrameLayout
    private lateinit var pdfViewportBlurContainer: FrameLayout
    private lateinit var zoomPdfView: ZoomablePdfPageView
    private lateinit var topBar: LinearLayout
    private lateinit var tvTopTitle: TextView
    private lateinit var tvTopPageChip: TextView
    private lateinit var edgeHandleTab: FrameLayout

    // Bottom-Left Ghost Study Timer Pill
    private lateinit var timerPill: LinearLayout
    private lateinit var timerDot: View
    private lateinit var tvTimerText: TextView
    private lateinit var timerActionsRow: LinearLayout
    private lateinit var btnTimerToggle: TextView

    // Bottom-Right Floating Mini-Player Pill
    private lateinit var miniMusicPill: LinearLayout
    private lateinit var ivMiniArt: ImageView
    private lateinit var tvMiniTitle: TextView
    private lateinit var tvMiniSub: TextView
    private lateinit var btnMiniPlayPause: ImageView
    private lateinit var miniMusicDetailsRow: LinearLayout

    // Floating Smart Glass Panel (HiOS-Inspired Floating Rounded Glass Card + Real Blur Backdrop!)
    private lateinit var panelScrim: FrameLayout
    private lateinit var floatingPanelCard: LinearLayout
    private lateinit var btnPanelTabTools: TextView
    private lateinit var btnPanelTabMusic: TextView
    private lateinit var panelToolsContainer: LinearLayout
    private lateinit var panelMusicContainer: LinearLayout
    private lateinit var tvPanelPageInfo: TextView
    private lateinit var seekPanelPage: SeekBar
    private lateinit var tvTileNightSub: TextView
    private lateinit var tvTileTimerSub: TextView
    private lateinit var tvTileAwakeBadge: TextView

    // Music Studio Views inside Floating Panel
    private lateinit var ivPanelNowArt: ImageView
    private lateinit var tvPanelNowTitle: TextView
    private lateinit var tvPanelNowArtist: TextView
    private lateinit var btnPanelPlayPause: ImageView
    private lateinit var btnPanelFx: TextView
    private lateinit var btnPanelSleep: TextView
    private lateinit var etPanelSongSearch: EditText
    private lateinit var panelSongsListContainer: LinearLayout
    private lateinit var tvPanelSongsStatus: TextView
    private val panelMusicChips = mutableMapOf<String, TextView>()

    // Page Bitmap LRU Cache (24 MB cap for silky-smooth multi-page flipping & zero OOM)
    private val pageCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val musicListener: (NovaTrack?, Boolean) -> Unit = { track, playing ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                syncMusicUi(track, playing)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)
        keepAwakeMode = prefs.keepScreenAwake
        nightInvertMode = pdfReaderPrefs().getBoolean("pdf_night_mode", false)
        applyKeepAwakeFlag()

        buildPremiumReaderUi()
        setupBackNavigation()

        NovaMusicEngine.addListener(musicListener)
        syncMusicUi(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)

        val incomingUri = resolveIncomingUri(intent)
        if (incomingUri == null) {
            Toast.makeText(this, "No PDF file selected", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        openPdfDocument(incomingUri, intent?.getStringExtra(EXTRA_PDF_TITLE))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = resolveIncomingUri(intent) ?: return
        openPdfDocument(uri, intent.getStringExtra(EXTRA_PDF_TITLE))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        adjustLayoutForOrientation()
        if (totalPages > 0) {
            renderPageAt(currentPageIndex, resetZoom = false)
        }
    }

    override fun onPause() {
        persistTimerAndPage()
        super.onPause()
    }

    override fun onDestroy() {
        stopTimer()
        NovaMusicEngine.removeListener(musicListener)
        mainHandler.removeCallbacksAndMessages(null)
        closePdfResources()
        try {
            renderExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    private fun pdfReaderPrefs() = getSharedPreferences("novapulse_pdf_v44", Context.MODE_PRIVATE)

    private fun uriTimerKey(): String = pdfUriStr.hashCode().toUInt().toString(16)

    private fun resolveIncomingUri(intent: Intent?): Uri? {
        val extraStr = intent?.getStringExtra(EXTRA_PDF_URI)
        if (!extraStr.isNullOrBlank()) {
            return if (extraStr.startsWith("/")) Uri.fromFile(File(extraStr)) else Uri.parse(extraStr)
        }
        return intent?.data
    }

    private fun applyKeepAwakeFlag() {
        if (keepAwakeMode) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ================= VECTOR ICONS (CRISP ZERO-EMOJI DESIGN) =================

    private class ReaderGlyph(
        private val kind: String,
        private val tint: Int,
        private val strokeW: Float = 2.0f
    ) : Drawable() {
        private val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeW
        }
        private val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.FILL
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val sc = side / 24f
            canvas.save()
            canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
            canvas.scale(sc, sc)
            when (kind) {
                "back" -> {
                    val p = Path().apply { moveTo(14.8f, 6.2f); lineTo(8.8f, 12f); lineTo(14.8f, 17.8f) }
                    canvas.drawPath(p, sp)
                }
                "chevron_right" -> {
                    val p = Path().apply { moveTo(9.2f, 6.2f); lineTo(15.2f, 12f); lineTo(9.2f, 17.8f) }
                    canvas.drawPath(p, sp)
                }
                "gemini" -> {
                    val p = Path().apply {
                        moveTo(12f, 2.2f)
                        quadraticTo(12.8f, 10.6f, 21.8f, 12f)
                        quadraticTo(12.8f, 13.4f, 12f, 21.8f)
                        quadraticTo(11.2f, 13.4f, 2.2f, 12f)
                        quadraticTo(11.2f, 10.6f, 12f, 2.2f)
                        close()
                    }
                    canvas.drawPath(p, fp)
                }
                "music" -> {
                    val stem = Path().apply { moveTo(9f, 17.4f); lineTo(9f, 6.2f); lineTo(19f, 4.2f); lineTo(19f, 15.4f) }
                    canvas.drawPath(stem, sp)
                    canvas.drawCircle(6.8f, 17.4f, 2.4f, fp)
                    canvas.drawCircle(16.8f, 15.4f, 2.4f, fp)
                }
                "panel" -> {
                    canvas.drawRoundRect(RectF(3.5f, 4.5f, 20.5f, 19.5f), 3f, 3f, sp)
                    canvas.drawLine(14f, 4.5f, 14f, 19.5f, sp)
                }
                "timer" -> {
                    canvas.drawCircle(12f, 13f, 7.5f, sp)
                    canvas.drawLine(9.5f, 3f, 14.5f, 3f, sp)
                    canvas.drawLine(12f, 13f, 12f, 9f, sp)
                    canvas.drawLine(12f, 13f, 15f, 14.8f, sp)
                }
                "moon" -> {
                    val p = Path().apply {
                        moveTo(19.2f, 14.6f)
                        cubicTo(17.8f, 17.6f, 14.7f, 19.5f, 11.4f, 19.3f)
                        cubicTo(7.4f, 19.1f, 4.3f, 15.7f, 4.5f, 11.7f)
                        cubicTo(4.7f, 8.2f, 7.1f, 5.4f, 10.4f, 4.7f)
                        cubicTo(8.9f, 7.4f, 9.3f, 10.9f, 11.6f, 13.1f)
                        cubicTo(13.7f, 15.1f, 16.7f, 15.6f, 19.2f, 14.6f)
                        close()
                    }
                    canvas.drawPath(p, sp)
                }
                "rotate" -> {
                    canvas.drawArc(RectF(4.8f, 4.8f, 19.2f, 19.2f), -45f, 265f, false, sp)
                    val a = Path().apply { moveTo(15.2f, 4.2f); lineTo(19.2f, 5.2f); lineTo(18.2f, 9.2f) }
                    canvas.drawPath(a, sp)
                }
                "page" -> {
                    val d = Path().apply {
                        moveTo(6f, 3.5f); lineTo(14.5f, 3.5f); lineTo(18.5f, 7.5f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                    }
                    canvas.drawPath(d, sp)
                    canvas.drawLine(9f, 12f, 15.2f, 12f, sp)
                    canvas.drawLine(9f, 15.6f, 13.5f, 15.6f, sp)
                }
                "share" -> {
                    canvas.drawCircle(17.5f, 5.5f, 2.3f, sp)
                    canvas.drawCircle(6.5f, 12f, 2.3f, sp)
                    canvas.drawCircle(17.5f, 18.5f, 2.3f, sp)
                    canvas.drawLine(8.6f, 10.8f, 15.4f, 6.8f, sp)
                    canvas.drawLine(8.6f, 13.2f, 15.4f, 17.2f, sp)
                }
                "search" -> {
                    canvas.drawCircle(10.5f, 10.5f, 6f, sp)
                    canvas.drawLine(15f, 15f, 19.8f, 19.8f, sp)
                }
                "close" -> {
                    canvas.drawLine(6.5f, 6.5f, 17.5f, 17.5f, sp)
                    canvas.drawLine(17.5f, 6.5f, 6.5f, 17.5f, sp)
                }
                "prev" -> {
                    canvas.drawLine(6f, 6.5f, 6f, 17.5f, sp)
                    val t = Path().apply { moveTo(18f, 6.5f); lineTo(9.5f, 12f); lineTo(18f, 17.5f); close() }
                    canvas.drawPath(t, fp)
                }
                "next" -> {
                    canvas.drawLine(18f, 6.5f, 18f, 17.5f, sp)
                    val t = Path().apply { moveTo(6f, 6.5f); lineTo(14.5f, 12f); lineTo(6f, 17.5f); close() }
                    canvas.drawPath(t, fp)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            sp.alpha = alpha
            fp.alpha = alpha
        }

        override fun setColorFilter(cf: ColorFilter?) {
            sp.colorFilter = cf
            fp.colorFilter = cf
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= ZOOMABLE + SWIPEABLE HD PDF PAGE VIEW =================

    private inner class ZoomablePdfPageView(context: Context) : View(context) {
        private var pageBitmap: Bitmap? = null
        private val drawMatrix = Matrix()
        private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val bgPaint = Paint().apply { color = Color.parseColor("#FF0B111E") }

        private var scaleFactor = 1f
        private var transX = 0f
        private var transY = 0f
        private var lastTouchX = 0f
        private var lastTouchY = 0f
        private var isDragging = false

        private val invertFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -0.92f, 0f, 0f, 0f, 238f,
                    0f, -0.92f, 0f, 0f, 238f,
                    0f, 0f, -0.92f, 0f, 242f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val prev = scaleFactor
                scaleFactor = (scaleFactor * detector.scaleFactor).coerceIn(1f, 5f)
                val factor = scaleFactor / prev
                val fx = detector.focusX - width / 2f
                val fy = detector.focusY - height / 2f
                transX = fx - (fx - transX) * factor
                transY = fy - (fy - transY) * factor
                clampTranslation()
                invalidate()
                return true
            }
        })

        private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                toggleChromeVisibility()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (scaleFactor > 1.35f) {
                    scaleFactor = 1f
                    transX = 0f
                    transY = 0f
                } else {
                    scaleFactor = 2.4f
                    transX = (width / 2f - e.x) * (scaleFactor - 1f)
                    transY = (height / 2f - e.y) * (scaleFactor - 1f)
                }
                clampTranslation()
                invalidate()
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (scaleFactor <= 1.08f && e1 != null) {
                    val dx = e2.x - e1.x
                    val dy = e2.y - e1.y
                    if (kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.15f && kotlin.math.abs(dy) > dp(42)) {
                        if (dy < 0) goToPage(currentPageIndex + 1) else goToPage(currentPageIndex - 1)
                        return true
                    } else if (kotlin.math.abs(dx) > dp(65) && kotlin.math.abs(velocityX) > 450f) {
                        if (dx < 0) goToPage(currentPageIndex + 1) else goToPage(currentPageIndex - 1)
                        return true
                    }
                }
                return false
            }
        })

        fun setPageBitmap(bmp: Bitmap?, resetZoom: Boolean) {
            pageBitmap = bmp
            if (resetZoom) {
                scaleFactor = 1f
                transX = 0f
                transY = 0f
            }
            clampTranslation()
            invalidate()
        }

        fun setNightInvert(enabled: Boolean) {
            bmpPaint.colorFilter = if (enabled) invertFilter else null
            bgPaint.color = Color.parseColor(if (enabled) "#FF060A12" else "#FF0E1525")
            invalidate()
        }

        private fun getFitScale(): Float {
            val bmp = pageBitmap ?: return 1f
            if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) return 1f
            val padW = (width - dp(12)).coerceAtLeast(100).toFloat()
            val padH = (height - dp(12)).coerceAtLeast(100).toFloat()
            return minOf(padW / bmp.width.toFloat(), padH / bmp.height.toFloat())
        }

        private fun clampTranslation() {
            val bmp = pageBitmap ?: return
            val totalScale = getFitScale() * scaleFactor
            val contentW = bmp.width * totalScale
            val contentH = bmp.height * totalScale
            val maxDx = ((contentW - width) / 2f).coerceAtLeast(0f)
            val maxDy = ((contentH - height) / 2f).coerceAtLeast(0f)
            transX = transX.coerceIn(-maxDx, maxDx)
            transY = transY.coerceIn(-maxDy, maxDy)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    isDragging = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDragging && !scaleDetector.isInProgress && scaleFactor > 1.02f) {
                        val dx = event.x - lastTouchX
                        val dy = event.y - lastTouchY
                        transX += dx
                        transY += dy
                        clampTranslation()
                        lastTouchX = event.x
                        lastTouchY = event.y
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                }
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
            val bmp = pageBitmap ?: return
            if (bmp.isRecycled) return
            val totalScale = getFitScale() * scaleFactor
            val left = (width - bmp.width * totalScale) / 2f + transX
            val top = (height - bmp.height * totalScale) / 2f + transY
            drawMatrix.reset()
            drawMatrix.postScale(totalScale, totalScale)
            drawMatrix.postTranslate(left, top)
            canvas.drawBitmap(bmp, drawMatrix, bmpPaint)
        }
    }

    // ================= BUILD PREMIUM PDF READER + FLOATING SMART GLASS PANEL UI =================

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPremiumReaderUi() {
        rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF0B111E"))
        }

        // 1. Blur-capable Viewport Layer (GPU blurs cleanly behind Floating Smart Panel on Android 12+!)
        pdfViewportBlurContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        zoomPdfView = ZoomablePdfPageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setNightInvert(nightInvertMode)
        }
        pdfViewportBlurContainer.addView(zoomPdfView)

        // Sleek Prev / Next Subtle Edge Page Tap Buttons (Bottom Center)
        val pageNavPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#B80A1222"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(4), dp(3), dp(4), dp(3))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(74) }
        }
        val btnPrevPage = makeIconCircle("back", 30, 15, Color.parseColor("#CBD5E1")) { goToPage(currentPageIndex - 1) }
        tvTopPageChip = TextView(this).apply {
            text = "1 / 1"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(11), dp(4), dp(11), dp(4))
            setOnClickListener { showJumpToPageDialog() }
        }
        val btnNextPage = makeIconCircle("chevron_right", 30, 15, Color.parseColor("#CBD5E1")) { goToPage(currentPageIndex + 1) }
        pageNavPill.addView(btnPrevPage)
        pageNavPill.addView(tvTopPageChip)
        pageNavPill.addView(btnNextPage)
        pdfViewportBlurContainer.addView(pageNavPill)

        // 2. Clean Translucent Top Bar (Back • Clean PYQ Title • Ask Gemini • Music • Smart Panel)
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#EE070E1C"), Color.parseColor("#C2070E1C"), Color.TRANSPARENT)
            )
            setPadding(dp(12), dp(34), dp(12), dp(14))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }
        val btnBack = makeIconCircle("back", 36, 18, Color.WHITE) { finish() }
        tvTopTitle = TextView(this).apply {
            text = "Document.pdf"
            setTextColor(Color.WHITE)
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10); marginEnd = dp(8)
            }
        }

        // 1-Tap Ask Gemini Pill in Top Bar
        val btnTopGemini = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#CC3B82F6"), Color.parseColor("#CC8B5CF6"))
            ).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.parseColor("#88E9D5FF"))
            }
            setPadding(dp(10), dp(7), dp(11), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(7) }
            addView(ImageView(this@PdfReaderActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
                setImageDrawable(ReaderGlyph("gemini", Color.WHITE))
            })
            addView(TextView(this@PdfReaderActivity).apply {
                text = "Gemini"
                setTextColor(Color.WHITE)
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener { shareCurrentPdfToGemini() }
        }
        applySpring(btnTopGemini)

        val btnTopMusic = makeIconCircle("music", 36, 17, Color.parseColor("#7DD3FC")) {
            openSmartFloatingPanel(tabIndex = 1)
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        }

        val btnTopPanel = makeIconCircle("panel", 36, 17, Color.WHITE) {
            openSmartFloatingPanel(tabIndex = 0)
        }

        topBar.addView(btnBack)
        topBar.addView(tvTopTitle)
        topBar.addView(btnTopGemini)
        topBar.addView(btnTopMusic)
        topBar.addView(btnTopPanel)
        pdfViewportBlurContainer.addView(topBar)

        // 3. Sleek Translucent Smart Panel Edge Handle (Right Side — just like HiOS Smart Panel!)
        edgeHandleTab = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(68), Gravity.END or Gravity.CENTER_VERTICAL)
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(dp(10).toFloat(), dp(10).toFloat(), 0f, 0f, 0f, 0f, dp(10).toFloat(), dp(10).toFloat())
                setColor(Color.parseColor("#660E1B33"))
                setStroke(dp(1), Color.parseColor("#667DD3FC"))
            }
            addView(View(this@PdfReaderActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(3), dp(30), Gravity.CENTER)
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(Color.parseColor("#B8E2E8F0"))
                }
            })
            setOnClickListener { openSmartFloatingPanel(tabIndex = activePanelTab) }
        }
        pdfViewportBlurContainer.addView(edgeHandleTab)

        // 4. Bottom-Left Tap-to-Active Ghost Study Timer Pill
        timerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#DC0C1629"))
                setStroke(dp(1), Color.parseColor("#4494A3B8"))
            }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply {
                marginStart = dp(14)
                bottomMargin = dp(20)
            }
        }
        timerDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#34D399")) }
        }
        tvTimerText = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        timerActionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        }
        btnTimerToggle = TextView(this).apply {
            text = "Pause"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(6), dp(2), dp(6), dp(2))
            setOnClickListener {
                if (timerRunning) pauseTimer() else startTimer()
                wakeTimerAndAutoDim()
            }
        }
        val btnTimerReset = TextView(this).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#FB7185"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(5), dp(2), dp(4), dp(2))
            setOnClickListener {
                timerSeconds = 0L
                persistTimerAndPage()
                updateTimerViews()
                wakeTimerAndAutoDim()
            }
        }
        timerActionsRow.addView(btnTimerToggle)
        timerActionsRow.addView(btnTimerReset)
        timerPill.addView(timerDot)
        timerPill.addView(tvTimerText)
        timerPill.addView(timerActionsRow)
        timerPill.setOnClickListener {
            if (timerActionsRow.visibility != View.VISIBLE) wakeTimerAndAutoDim()
            else dimTimerGhost()
        }
        pdfViewportBlurContainer.addView(timerPill)

        // 5. Bottom-Right Floating Compact Mini-Player Pill (Song Controls + 1-Tap Search/List!)
        miniMusicPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#EB0D1A33"), Color.parseColor("#EB091224"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(6), dp(5), dp(8), dp(5))
            elevation = dp(6).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                marginEnd = dp(14)
                bottomMargin = dp(18)
            }
        }

        ivMiniArt = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.img_music_cover_default)
            setOnClickListener {
                miniMusicCollapsed = !miniMusicCollapsed
                miniMusicDetailsRow.visibility = if (miniMusicCollapsed) View.GONE else View.VISIBLE
            }
        }
        clipRounded(ivMiniArt, 16)

        miniMusicDetailsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            }
        }

        val miniTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
            setOnClickListener { openSmartFloatingPanel(tabIndex = 1) }
        }
        tvMiniTitle = TextView(this).apply {
            text = "Play Music"
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvMiniSub = TextView(this).apply {
            text = "Tap to browse"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        miniTextCol.addView(tvMiniTitle)
        miniTextCol.addView(tvMiniSub)

        val btnMiniPrev = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageDrawable(ReaderGlyph("prev", Color.parseColor("#CBD5E1")))
            setOnClickListener { NovaMusicEngine.playPrevious(this@PdfReaderActivity) }
        }
        btnMiniPlayPause = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(2); marginEnd = dp(2) }
            setPadding(dp(7), dp(7), dp(7), dp(7))
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#38BDF8"))
            }
            setOnClickListener {
                if (NovaMusicEngine.currentTrack == null) {
                    openSmartFloatingPanel(tabIndex = 1)
                } else {
                    NovaMusicEngine.togglePlayPause(this@PdfReaderActivity)
                }
            }
        }
        val btnMiniNext = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageDrawable(ReaderGlyph("next", Color.parseColor("#CBD5E1")))
            setOnClickListener { NovaMusicEngine.playNext(this@PdfReaderActivity) }
        }
        val btnMiniSearch = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(2) }
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageDrawable(ReaderGlyph("search", Color.parseColor("#7DD3FC")))
            setOnClickListener { openSmartFloatingPanel(tabIndex = 1, focusSearch = true) }
        }

        miniMusicDetailsRow.addView(miniTextCol)
        miniMusicDetailsRow.addView(btnMiniPrev)
        miniMusicDetailsRow.addView(btnMiniPlayPause)
        miniMusicDetailsRow.addView(btnMiniNext)
        miniMusicDetailsRow.addView(btnMiniSearch)

        miniMusicPill.addView(ivMiniArt)
        miniMusicPill.addView(miniMusicDetailsRow)
        pdfViewportBlurContainer.addView(miniMusicPill)

        rootFrame.addView(pdfViewportBlurContainer)

        // 6. BRAND-NEW FLOATING ROUNDED SMART GLASS PANEL (HiOS Smart Panel Style + Real Blur!)
        buildFloatingSmartGlassPanel()
        rootFrame.addView(panelScrim)

        ViewCompat.setOnApplyWindowInsetsListener(topBar) { _, insets ->
            val st = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            if (st > 0) {
                topBar.setPadding(dp(12), dp(8) + st, dp(12), dp(14))
            }
            insets
        }

        setContentView(rootFrame)
        adjustLayoutForOrientation()
    }

    private fun buildFloatingSmartGlassPanel() {
        panelScrim = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#66040812"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener { closeSmartFloatingPanel() }
        }

        // Floating Centered Rounded Frosted Glass Card (NOT full-screen / NOT old edge-to-edge drawer!)
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val cardW = (screenW * 0.86f).toInt().coerceIn(dp(290), dp(370))
        val cardH = (screenH * 0.74f).toInt().coerceIn(dp(420), dp(620))

        floatingPanelCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#DE121A2B"),
                    Color.parseColor("#E30B101D"),
                    Color.parseColor("#E60D1526")
                )
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.parseColor("#4DFFFFFF"))
            }
            elevation = dp(18).toFloat()
            setPadding(dp(15), dp(15), dp(15), dp(15))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER)
        }

        // Top Row inside Floating Panel: Segmented [ Tools | Music ] + Close Pill
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val segWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#88050A14"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }
        btnPanelTabTools = TextView(this).apply {
            text = "PDF Tools"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchSmartPanelTab(0) }
        }
        btnPanelTabMusic = TextView(this).apply {
            text = "Music Studio"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { switchSmartPanelTab(1) }
        }
        segWrap.addView(btnPanelTabTools)
        segWrap.addView(btnPanelTabMusic)

        val btnClosePanel = makeIconCircle("close", 34, 15, Color.parseColor("#CBD5E1")) {
            closeSmartFloatingPanel()
        }
        headerRow.addView(segWrap)
        headerRow.addView(btnClosePanel)
        floatingPanelCard.addView(headerRow)

        val bodyScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val bodyHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // -------- PANEL TAB 0: TOOLS (Squircle Icon Grid modeled on Smart Panel Screenshot!) --------
        panelToolsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        panelToolsContainer.addView(TextView(this).apply {
            text = "Tools"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(4), dp(2), 0, dp(10))
        })

        // Row 1 of Squircle Tool Tiles: Ask Gemini • Study Timer • Night Mode
        val toolsRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val (tileGemini, _) = makeSquircleToolTile("Ask Gemini", "Send PDF", "gemini", "#6366F1", "#A855F7") {
            closeSmartFloatingPanel()
            shareCurrentPdfToGemini()
        }
        val (tileTimer, tvTimerSub) = makeSquircleToolTile("Study Timer", "00:00", "timer", "#10B981", "#059669") {
            if (timerRunning) pauseTimer() else startTimer()
            wakeTimerAndAutoDim()
        }
        tvTileTimerSub = tvTimerSub
        val (tileNight, tvNightSub) = makeSquircleToolTile("Night Mode", if (nightInvertMode) "ON" else "OFF", "moon", "#3B82F6", "#1D4ED8") {
            nightInvertMode = !nightInvertMode
            pdfReaderPrefs().edit().putBoolean("pdf_night_mode", nightInvertMode).apply()
            zoomPdfView.setNightInvert(nightInvertMode)
            tvTileNightSub.text = if (nightInvertMode) "ON" else "OFF"
        }
        tvTileNightSub = tvNightSub

        toolsRow1.addView(tileGemini)
        toolsRow1.addView(tileTimer)
        toolsRow1.addView(tileNight)
        panelToolsContainer.addView(toolsRow1)

        // Row 2 of Squircle Tool Tiles: Landscape Rotate • Go to Page • Share PDF
        val toolsRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        val (tileRotate, _) = makeSquircleToolTile("Landscape", "Rotate", "rotate", "#0EA5E9", "#0284C7") {
            closeSmartFloatingPanel()
            val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            requestedOrientation = if (isLand) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val (tilePage, _) = makeSquircleToolTile("Jump Page", "Go to #", "page", "#F59E0B", "#D97706") {
            closeSmartFloatingPanel()
            showJumpToPageDialog()
        }
        val (tileShare, _) = makeSquircleToolTile("Share PDF", "Send", "share", "#14B8A6", "#0D9488") {
            closeSmartFloatingPanel()
            shareCurrentPdfGeneric()
        }
        toolsRow2.addView(tileRotate)
        toolsRow2.addView(tilePage)
        toolsRow2.addView(tileShare)
        panelToolsContainer.addView(toolsRow2)

        // Page Scrubber Glass Card
        val pageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#66050A14"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        tvPanelPageInfo = TextView(this).apply {
            text = "Page 1 of 1"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        seekPanelPage = SeekBar(this).apply {
            max = 0
            progress = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser && totalPages > 0) {
                        tvPanelPageInfo.text = "Page ${progress + 1} of $totalPages"
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    sb?.let { goToPage(it.progress) }
                }
            })
        }
        pageCard.addView(tvPanelPageInfo)
        pageCard.addView(seekPanelPage)
        panelToolsContainer.addView(pageCard)

        // Keep Screen Awake Toggle Row
        val awakeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#66050A14"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                keepAwakeMode = !keepAwakeMode
                applyKeepAwakeFlag()
                tvTileAwakeBadge.text = if (keepAwakeMode) "ON" else "OFF"
                tvTileAwakeBadge.setTextColor(Color.parseColor(if (keepAwakeMode) "#34D399" else "#94A3B8"))
            }
        }
        awakeRow.addView(TextView(this).apply {
            text = "Keep Screen Awake While Studying"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        tvTileAwakeBadge = TextView(this).apply {
            text = if (keepAwakeMode) "ON" else "OFF"
            setTextColor(Color.parseColor(if (keepAwakeMode) "#34D399" else "#94A3B8"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
        }
        awakeRow.addView(tvTileAwakeBadge)
        panelToolsContainer.addView(awakeRow)

        // -------- PANEL TAB 1: IN-PDF MUSIC STUDIO (Controls + Search + Song List!) --------
        panelMusicContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Now Playing Glass Card
        val nowCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#80152B4D"), Color.parseColor("#80071122"))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#5538BDF8"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val nowTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ivPanelNowArt = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(10) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.img_music_cover_default)
        }
        clipRounded(ivPanelNowArt, 11)
        val nowMeta = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvPanelNowTitle = TextView(this).apply {
            text = "Nothing Playing"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvPanelNowArtist = TextView(this).apply {
            text = "Search or tap any song below"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        nowMeta.addView(tvPanelNowTitle)
        nowMeta.addView(tvPanelNowArtist)
        nowTop.addView(ivPanelNowArt)
        nowTop.addView(nowMeta)
        nowCard.addView(nowTop)

        // Controls Row: [FX]  [Prev] [Play/Pause] [Next]  [Sleep]
        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        btnPanelFx = TextView(this).apply {
            text = "FX: Normal"
            setTextColor(Color.parseColor("#C084FC"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#29A855F7"))
                setStroke(dp(1), Color.parseColor("#55C084FC"))
            }
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setOnClickListener {
                val msg = NovaMusicEngine.cycleSoundPreset(this@PdfReaderActivity)
                syncMusicUi(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
                Toast.makeText(this@PdfReaderActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
        val btnPanelPrev = makeIconCircle("prev", 34, 16, Color.WHITE) {
            NovaMusicEngine.playPrevious(this)
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginStart = dp(8)
        }
        btnPanelPlayPause = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(8); marginEnd = dp(8) }
            setPadding(dp(11), dp(11), dp(11), dp(11))
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply { shape = GradientDrawable.OVAL }
            setOnClickListener {
                if (NovaMusicEngine.currentTrack == null && panelTracksList.isNotEmpty()) {
                    NovaMusicEngine.playFromQueue(this@PdfReaderActivity, panelTracksList, 0)
                } else {
                    NovaMusicEngine.togglePlayPause(this@PdfReaderActivity)
                }
            }
        }
        val btnPanelNext = makeIconCircle("next", 34, 16, Color.WHITE) {
            NovaMusicEngine.playNext(this)
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
        }
        btnPanelSleep = TextView(this).apply {
            text = "Sleep"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#24FBBF24"))
                setStroke(dp(1), Color.parseColor("#55FBBF24"))
            }
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setOnClickListener {
                val remMin = ((NovaMusicEngine.getSleepTimerRemainingMs() + 59_000L) / 60_000L).toInt()
                val nextMin = when {
                    remMin <= 0 -> 15
                    remMin <= 15 -> 30
                    remMin <= 30 -> 45
                    else -> 0
                }
                NovaMusicEngine.setSleepTimerMinutes(this@PdfReaderActivity, nextMin)
                syncMusicUi(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)
                Toast.makeText(
                    this@PdfReaderActivity,
                    if (nextMin == 0) "Sleep Timer OFF" else "Music pauses in $nextMin min",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        val spL = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }
        val spR = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f) }
        ctrlRow.addView(btnPanelFx)
        ctrlRow.addView(spL)
        ctrlRow.addView(btnPanelPrev)
        ctrlRow.addView(btnPanelPlayPause)
        ctrlRow.addView(btnPanelNext)
        ctrlRow.addView(spR)
        ctrlRow.addView(btnPanelSleep)
        nowCard.addView(ctrlRow)
        panelMusicContainer.addView(nowCard)

        // Search Songs Bar right inside PDF Floating Panel (HiOS Pill Search Look!)
        val searchPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#99050A14"))
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            setPadding(dp(12), dp(2), dp(6), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                topMargin = dp(10)
            }
        }
        searchPill.addView(ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
            setImageDrawable(ReaderGlyph("search", Color.parseColor("#94A3B8")))
        })
        etPanelSongSearch = EditText(this).apply {
            hint = "Search songs online..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 12.5f
            background = null
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    searchSongsInsidePanel(text.toString())
                    true
                } else false
            }
        }
        val btnGoSearch = TextView(this).apply {
            text = "Go"
            setTextColor(Color.parseColor("#030917"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#38BDF8"))
            }
            setPadding(dp(11), dp(6), dp(11), dp(6))
            setOnClickListener { searchSongsInsidePanel(etPanelSongSearch.text.toString()) }
        }
        searchPill.addView(etPanelSongSearch)
        searchPill.addView(btnGoSearch)
        panelMusicContainer.addView(searchPill)

        // Quick Filter Chips: Recent • Liked • Vibe Mix • Local
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(9)
            }
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val musicFilters = listOf("RECENT" to "Recent", "LIKED" to "Liked", "VIBE" to "Vibe Mix", "LOCAL" to "Local")
        for ((k, lbl) in musicFilters) {
            val chip = TextView(this).apply {
                text = lbl
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener { loadPanelSongsFilter(k) }
            }
            panelMusicChips[k] = chip
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        panelMusicContainer.addView(chipScroll)

        tvPanelSongsStatus = TextView(this).apply {
            text = "Tap any song to play while studying"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
            setPadding(dp(2), dp(8), 0, dp(2))
        }
        panelMusicContainer.addView(tvPanelSongsStatus)

        panelSongsListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        panelMusicContainer.addView(panelSongsListContainer)

        bodyHost.addView(panelToolsContainer)
        bodyHost.addView(panelMusicContainer)
        bodyScroll.addView(bodyHost)
        floatingPanelCard.addView(bodyScroll)
        panelScrim.addView(floatingPanelCard)

        switchSmartPanelTab(0)
    }

    private fun makeSquircleToolTile(
        title: String,
        subtitle: String,
        iconKind: String,
        colorStart: String,
        colorEnd: String,
        onClick: () -> Unit
    ): Pair<LinearLayout, TextView> {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(6), dp(4), dp(6))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
        val squircle = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(colorStart), Color.parseColor(colorEnd))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            addView(ImageView(this@PdfReaderActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                setImageDrawable(ReaderGlyph(iconKind, Color.WHITE, 2.1f))
            })
        }
        val tvTitle = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, dp(6), 0, dp(1))
        }
        val tvSub = TextView(this).apply {
            text = subtitle
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            gravity = Gravity.CENTER
            maxLines = 1
        }
        tile.addView(squircle)
        tile.addView(tvTitle)
        tile.addView(tvSub)
        applySpring(tile)
        return tile to tvSub
    }

    private fun makeIconCircle(kind: String, sizeDp: Int, iconDp: Int, tint: Int, onClick: () -> Unit): FrameLayout {
        return FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#880D182C"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            addView(ImageView(this@PdfReaderActivity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER)
                setImageDrawable(ReaderGlyph(kind, tint, 2.0f))
            })
            setOnClickListener { onClick() }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun applySpring(v: View) {
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    view.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.88f).setDuration(75L).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(150L)
                        .setInterpolator(OvershootInterpolator(1.8f)).start()
                }
            }
            false
        }
    }

    private fun clipRounded(v: View, cornerDp: Int) {
        val r = dp(cornerDp).toFloat()
        v.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        v.clipToOutline = true
    }

    // ================= FLOATING SMART GLASS PANEL OPEN / CLOSE + REAL GPU BLUR =================

    private fun openSmartFloatingPanel(tabIndex: Int, focusSearch: Boolean = false) {
        smartPanelOpen = true
        switchSmartPanelTab(tabIndex)
        if (tabIndex == 1 && panelTracksList.isEmpty()) {
            loadPanelSongsFilter(activePanelMusicFilter)
        }

        // REAL GPU Blur behind the floating glass card on Android 12+ (API 31+)!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                pdfViewportBlurContainer.setRenderEffect(
                    RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP)
                )
            } catch (_: Throwable) {
            }
        }

        panelScrim.visibility = View.VISIBLE
        panelScrim.alpha = 0f
        panelScrim.animate().alpha(1f).setDuration(175L).start()

        floatingPanelCard.scaleX = 0.92f
        floatingPanelCard.scaleY = 0.92f
        floatingPanelCard.translationX = dp(24).toFloat()
        floatingPanelCard.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationX(0f)
            .setDuration(210L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        if (focusSearch && tabIndex == 1) {
            etPanelSongSearch.requestFocus()
            try {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(etPanelSongSearch, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Throwable) {
            }
        }
    }

    private fun closeSmartFloatingPanel() {
        if (!smartPanelOpen) return
        smartPanelOpen = false
        hideKeyboard()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                pdfViewportBlurContainer.setRenderEffect(null)
            } catch (_: Throwable) {
            }
        }
        floatingPanelCard.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .translationX(dp(18).toFloat())
            .setDuration(140L)
            .start()
        panelScrim.animate()
            .alpha(0f)
            .setDuration(150L)
            .withEndAction {
                panelScrim.visibility = View.GONE
                panelScrim.alpha = 1f
            }
            .start()
    }

    private fun switchSmartPanelTab(idx: Int) {
        activePanelTab = idx
        val isTools = idx == 0
        panelToolsContainer.visibility = if (isTools) View.VISIBLE else View.GONE
        panelMusicContainer.visibility = if (isTools) View.GONE else View.VISIBLE

        btnPanelTabTools.background = if (isTools) {
            GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#38BDF8")) }
        } else null
        btnPanelTabTools.setTextColor(if (isTools) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))

        btnPanelTabMusic.background = if (!isTools) {
            GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(Color.parseColor("#38BDF8")) }
        } else null
        btnPanelTabMusic.setTextColor(if (!isTools) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))

        if (!isTools && panelTracksList.isEmpty()) {
            loadPanelSongsFilter(activePanelMusicFilter)
        }
    }

    private fun adjustLayoutForOrientation() {
        val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val cardW = if (isLand) dp(360).coerceAtMost((screenW * 0.62f).toInt()) else (screenW * 0.86f).toInt().coerceIn(dp(290), dp(370))
        val cardH = if (isLand) (screenH * 0.86f).toInt().coerceAtLeast(dp(280)) else (screenH * 0.74f).toInt().coerceIn(dp(420), dp(620))
        floatingPanelCard.layoutParams = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER)
    }

    private fun toggleChromeVisibility() {
        chromeVisible = !chromeVisible
        val targetAlpha = if (chromeVisible) 1f else 0f
        topBar.animate().alpha(targetAlpha).setDuration(150L).withEndAction {
            topBar.visibility = if (chromeVisible) View.VISIBLE else View.GONE
        }.start()
        if (chromeVisible) topBar.visibility = View.VISIBLE
    }

    // ================= IN-PDF MUSIC STUDIO (SEARCH + SONG LIST + LIVE SYNC) =================

    private fun updatePanelMusicChipStyles() {
        for ((k, tv) in panelMusicChips) {
            val sel = k == activePanelMusicFilter
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                if (sel) setColor(Color.parseColor("#38BDF8"))
                else {
                    setColor(Color.parseColor("#77060D1A"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
            }
            tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
        }
    }

    private fun loadPanelSongsFilter(filterKey: String) {
        activePanelMusicFilter = filterKey
        updatePanelMusicChipStyles()
        when (filterKey) {
            "LIKED" -> {
                val list = prefs.getLikedTracks()
                panelTracksList = list
                tvPanelSongsStatus.text = "Liked Songs (${list.size})"
                renderPanelSongRows(list)
            }
            "LOCAL" -> {
                val cached = NovaMusicEngine.getCachedLocalSongs()
                if (cached.isNotEmpty()) {
                    panelTracksList = cached
                    tvPanelSongsStatus.text = "Phone Songs (${cached.size})"
                    renderPanelSongRows(cached)
                } else {
                    tvPanelSongsStatus.text = "Loading local songs..."
                    NovaMusicEngine.loadLocalSongs(this) { songs ->
                        if (isFinishing || isDestroyed || activePanelMusicFilter != "LOCAL") return@loadLocalSongs
                        panelTracksList = songs
                        tvPanelSongsStatus.text = "Phone Songs (${songs.size})"
                        renderPanelSongRows(songs)
                    }
                }
            }
            "VIBE" -> {
                tvPanelSongsStatus.text = "Mixing fresh study vibes..."
                panelSongsListContainer.removeAllViews()
                NovaMusicEngine.fetchPersonalizedVibeMix(this, emptySet()) { tracks, title ->
                    if (isFinishing || isDestroyed || activePanelMusicFilter != "VIBE") return@fetchPersonalizedVibeMix
                    panelTracksList = tracks
                    tvPanelSongsStatus.text = "$title (${tracks.size})"
                    renderPanelSongRows(tracks)
                }
            }
            else -> {
                val rec = prefs.getRecentTracks()
                if (rec.isNotEmpty()) {
                    panelTracksList = rec
                    tvPanelSongsStatus.text = "Recently Played (${rec.size})"
                    renderPanelSongRows(rec)
                } else {
                    tvPanelSongsStatus.text = "Loading study chill tracks..."
                    NovaMusicEngine.fetchPersonalizedVibeMix(this, emptySet()) { tracks, _ ->
                        if (isFinishing || isDestroyed) return@fetchPersonalizedVibeMix
                        panelTracksList = tracks
                        tvPanelSongsStatus.text = "Recommended (${tracks.size})"
                        renderPanelSongRows(tracks)
                    }
                }
            }
        }
    }

    private fun searchSongsInsidePanel(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            loadPanelSongsFilter("RECENT")
            return
        }
        hideKeyboard()
        activePanelMusicFilter = "SEARCH"
        updatePanelMusicChipStyles()
        tvPanelSongsStatus.text = "Searching \"$q\"..."
        panelSongsListContainer.removeAllViews()
        NovaMusicEngine.searchOnlineJioSaavnPaged(this, q, 1) { tracks ->
            if (isFinishing || isDestroyed) return@searchOnlineJioSaavnPaged
            panelTracksList = tracks
            tvPanelSongsStatus.text = if (tracks.isEmpty()) "No songs found for \"$q\"" else "${tracks.size} results for \"$q\""
            renderPanelSongRows(tracks)
        }
    }

    private fun renderPanelSongRows(tracks: List<NovaTrack>) {
        panelSongsListContainer.removeAllViews()
        if (tracks.isEmpty()) {
            panelSongsListContainer.addView(TextView(this).apply {
                text = "Search any song above or tap Vibe Mix!"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11.5f
                setPadding(dp(4), dp(12), dp(4), dp(12))
            })
            return
        }
        val activeId = NovaMusicEngine.currentTrack?.id
        tracks.take(25).forEachIndexed { idx, track ->
            val isCur = track.id == activeId
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(13).toFloat()
                    setColor(Color.parseColor(if (isCur) "#4438BDF8" else "#55050A14"))
                    setStroke(dp(1), Color.parseColor(if (isCur) "#8838BDF8" else "#1FFFFFFF"))
                }
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(6)
                }
                setOnClickListener {
                    if (NovaMusicEngine.currentTrack?.id == track.id) {
                        NovaMusicEngine.togglePlayPause(this@PdfReaderActivity)
                    } else {
                        NovaMusicEngine.playFromQueue(this@PdfReaderActivity, tracks, idx)
                    }
                }
            }
            val art = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            clipRounded(art, 9)
            loadTrackArt(art, track, 100)

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            }
            col.addView(TextView(this).apply {
                text = track.title
                setTextColor(if (isCur) Color.parseColor("#7DD3FC") else Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            col.addView(TextView(this).apply {
                text = track.artist
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val pIcon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setImageResource(if (isCur && NovaMusicEngine.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                setColorFilter(if (isCur) Color.parseColor("#38BDF8") else Color.WHITE)
            }
            row.addView(art)
            row.addView(col)
            row.addView(pIcon)
            panelSongsListContainer.addView(row)
        }
    }

    private fun syncMusicUi(track: NovaTrack?, playing: Boolean) {
        val playIcon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        val title = track?.title ?: "Play Music"
        val artist = if (NovaMusicEngine.isLoading) "Buffering..." else (track?.artist ?: "Tap to browse songs")

        tvMiniTitle.text = title
        tvMiniSub.text = artist
        btnMiniPlayPause.setImageResource(playIcon)

        tvPanelNowTitle.text = track?.title ?: "Nothing Playing"
        tvPanelNowArtist.text = artist
        btnPanelPlayPause.setImageResource(playIcon)

        btnPanelFx.text = "FX: ${NovaMusicEngine.getSoundPresetLabel()}"
        val remMs = NovaMusicEngine.getSleepTimerRemainingMs()
        btnPanelSleep.text = if (remMs > 0L) "Sleep ${((remMs + 59_000L) / 60_000L)}m" else "Sleep"

        loadTrackArt(ivMiniArt, track, 100)
        loadTrackArt(ivPanelNowArt, track, 140)

        if (smartPanelOpen && activePanelTab == 1 && panelTracksList.isNotEmpty()) {
            renderPanelSongRows(panelTracksList)
        }
    }

    private fun loadTrackArt(target: ImageView, track: NovaTrack?, sizePx: Int) {
        val src: Any = when {
            track != null && !NovaMusicEngine.getCachedArtPath(this, track).isNullOrBlank() ->
                File(NovaMusicEngine.getCachedArtPath(this, track)!!)
            track != null && !track.artworkUrl.isNullOrBlank() -> track.artworkUrl
            else -> R.drawable.img_music_cover_default
        }
        try {
            Glide.with(this)
                .load(src)
                .override(sizePx, sizePx)
                .format(DecodeFormat.PREFER_RGB_565)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                .centerCrop()
                .error(R.drawable.img_music_cover_default)
                .into(target)
        } catch (_: Throwable) {
            target.setImageResource(R.drawable.img_music_cover_default)
        }
    }

    // ================= 1-TAP "ASK GEMINI" DIRECT PDF SEND =================

    private fun prepareShareablePdfFile(): File? {
        val uri = pdfUri ?: return null
        val safeName = pdfDisplayTitle
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("""[^A-Za-z0-9\u0900-\u097F _().-]"""), "")
            .trim()
            .ifBlank { "NovaPulse_Study_PDF" } + ".pdf"

        val shareDir = File(cacheDir, "gemini_share").apply { mkdirs() }
        val outFile = File(shareDir, safeName)
        return try {
            if (uri.scheme == "file" || uri.scheme == null) {
                val src = uri.path?.let { File(it) } ?: return null
                if (!src.exists()) return null
                src.copyTo(outFile, overwrite = true)
            } else {
                contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                } ?: return null
            }
            if (outFile.exists() && outFile.length() > 64L) outFile else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun shareCurrentPdfToGemini() {
        Toast.makeText(this, "Sending PDF to Gemini...", Toast.LENGTH_SHORT).show()
        renderExecutor.execute {
            val file = prepareShareablePdfFile()
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                if (file == null) {
                    Toast.makeText(this, "Could not prepare PDF for Gemini", Toast.LENGTH_SHORT).show()
                    return@post
                }
                try {
                    val contentUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    val baseIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, pdfDisplayTitle)
                        putExtra(Intent.EXTRA_TEXT, "Is PDF ($pdfDisplayTitle) ke bare me mera sawal:")
                        clipData = ClipData.newRawUri(pdfDisplayTitle, contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    // Try official Gemini app directly first
                    val geminiDirect = Intent(baseIntent).apply { setPackage("com.google.android.apps.bard") }
                    if (geminiDirect.resolveActivity(packageManager) != null) {
                        grantUriPermission("com.google.android.apps.bard", contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        startActivity(geminiDirect)
                        return@post
                    }

                    // Graceful chooser fallback (lets user tap Gemini / Google / ChatGPT cleanly)
                    startActivity(Intent.createChooser(baseIntent, "Ask Gemini / AI with this PDF"))
                } catch (t: Throwable) {
                    Toast.makeText(this, "Share failed: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun shareCurrentPdfGeneric() {
        renderExecutor.execute {
            val file = prepareShareablePdfFile()
            mainHandler.post {
                if (isFinishing || isDestroyed || file == null) return@post
                try {
                    val contentUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        clipData = ClipData.newRawUri(pdfDisplayTitle, contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(send, "Share $pdfDisplayTitle"))
                } catch (t: Throwable) {
                    Toast.makeText(this, "Share failed: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ================= PDF OPENING, RENDERING & PER-PDF TIMER =================

    private fun openPdfDocument(uri: Uri, explicitTitle: String?) {
        persistTimerAndPage()
        closePdfResources()

        pdfUri = uri
        pdfUriStr = uri.toString()

        var rawName = explicitTitle?.trim().orEmpty()
        if (rawName.isEmpty()) {
            if (uri.scheme == "file" || uri.scheme == null) {
                rawName = uri.path?.let { File(it).name } ?: "Document.pdf"
            } else {
                try {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) rawName = c.getString(0) ?: ""
                    }
                } catch (_: Throwable) {
                }
            }
        }
        pdfDisplayTitle = NovaPyqHub.resolveDisplayTitleForUri(this, pdfUriStr, rawName.ifBlank { "Document.pdf" })
        tvTopTitle.text = pdfDisplayTitle

        prefs.lastPdfUri = pdfUriStr
        prefs.lastPdfTitle = pdfDisplayTitle

        val key = uriTimerKey()
        timerSeconds = pdfReaderPrefs().getLong("pdf_timer_$key", 0L)
        currentPageIndex = pdfReaderPrefs().getInt("pdf_page_$key", 0).coerceAtLeast(0)
        updateTimerViews()
        startTimer()
        wakeTimerAndAutoDim()

        renderExecutor.execute {
            try {
                val desc = if (uri.scheme == "file" || uri.scheme == null) {
                    val f = uri.path?.let { File(it) } ?: throw IllegalStateException("File missing")
                    ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    contentResolver.openFileDescriptor(uri, "r") ?: throw IllegalStateException("Cannot open PDF")
                }
                val renderer = PdfRenderer(desc)
                synchronized(renderLock) {
                    pfd = desc
                    pdfRenderer = renderer
                    totalPages = renderer.pageCount
                    if (currentPageIndex >= totalPages) currentPageIndex = 0
                }
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    seekPanelPage.max = (totalPages - 1).coerceAtLeast(0)
                    renderPageAt(currentPageIndex, resetZoom = true)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    Toast.makeText(this, "Could not open PDF: ${t.message}", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    private fun goToPage(targetIdx: Int) {
        if (totalPages <= 0) return
        val clamped = targetIdx.coerceIn(0, totalPages - 1)
        if (clamped == currentPageIndex && zoomPdfView.tag == "rendered_$clamped") return
        currentPageIndex = clamped
        renderPageAt(clamped, resetZoom = true)
    }

    private fun renderPageAt(pageIdx: Int, resetZoom: Boolean) {
        if (totalPages <= 0) return
        val clamped = pageIdx.coerceIn(0, totalPages - 1)
        tvTopPageChip.text = "${clamped + 1} / $totalPages"
        tvPanelPageInfo.text = "Page ${clamped + 1} of $totalPages"
        seekPanelPage.progress = clamped

        val dm = resources.displayMetrics
        val targetW = (maxOf(dm.widthPixels, 1080) * 1.45f).toInt().coerceIn(1080, 2100)
        val cacheKey = "${pdfUriStr}_${clamped}_$targetW"
        val cached = pageCache.get(cacheKey)
        if (cached != null && !cached.isRecycled) {
            zoomPdfView.tag = "rendered_$clamped"
            zoomPdfView.setPageBitmap(cached, resetZoom)
            return
        }

        renderExecutor.execute {
            val bmp = synchronized(renderLock) {
                val r = pdfRenderer ?: return@synchronized null
                if (clamped < 0 || clamped >= r.pageCount) return@synchronized null
                try {
                    r.openPage(clamped).use { page ->
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetW
                        val h = (w * aspect).toInt().coerceIn(400, 3200)
                        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        out.eraseColor(Color.WHITE)
                        page.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        out
                    }
                } catch (_: Throwable) {
                    null
                }
            }
            if (bmp != null) {
                pageCache.put(cacheKey, bmp)
                mainHandler.post {
                    if (!isFinishing && !isDestroyed && currentPageIndex == clamped) {
                        zoomPdfView.tag = "rendered_$clamped"
                        zoomPdfView.setPageBitmap(bmp, resetZoom)
                    }
                }
            }
        }
    }

    private fun showJumpToPageDialog() {
        if (totalPages <= 1) return
        val et = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Enter page (1 - $totalPages)"
            setText("${currentPageIndex + 1}")
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        AlertDialog.Builder(this)
            .setTitle("Jump to Page")
            .setView(et)
            .setPositiveButton("Go") { _, _ ->
                val p = et.text.toString().toIntOrNull()
                if (p != null && p in 1..totalPages) goToPage(p - 1)
                else Toast.makeText(this, "Enter a page between 1 and $totalPages", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun closePdfResources() {
        synchronized(renderLock) {
            try { pdfRenderer?.close() } catch (_: Throwable) {}
            try { pfd?.close() } catch (_: Throwable) {}
            pdfRenderer = null
            pfd = null
            totalPages = 0
        }
        pageCache.evictAll()
    }

    private fun formatHms(sec: Long): String {
        val s = sec.coerceAtLeast(0L)
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val r = s % 60L
        return if (h > 0L) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, r)
        else String.format(Locale.ENGLISH, "%02d:%02d", m, r)
    }

    private fun updateTimerViews() {
        val txt = formatHms(timerSeconds)
        tvTimerText.text = txt
        tvTileTimerSub.text = txt
        btnTimerToggle.text = if (timerRunning) "Pause" else "Start"
        timerDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (timerRunning) "#34D399" else "#94A3B8"))
        }
    }

    private fun startTimer() {
        timerTickRunnable?.let { mainHandler.removeCallbacks(it) }
        timerRunning = true
        updateTimerViews()
        val task = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                if (timerRunning) {
                    timerSeconds++
                    updateTimerViews()
                    if (timerSeconds % 5L == 0L) persistTimerAndPage()
                    mainHandler.postDelayed(this, 1000L)
                }
            }
        }
        timerTickRunnable = task
        mainHandler.postDelayed(task, 1000L)
    }

    private fun pauseTimer() {
        timerRunning = false
        timerTickRunnable?.let { mainHandler.removeCallbacks(it) }
        persistTimerAndPage()
        updateTimerViews()
    }

    private fun stopTimer() {
        timerRunning = false
        timerTickRunnable?.let { mainHandler.removeCallbacks(it) }
        timerDimRunnable?.let { mainHandler.removeCallbacks(it) }
        persistTimerAndPage()
    }

    private fun dimTimerGhost() {
        timerActionsRow.visibility = View.GONE
        timerPill.animate().alpha(0.28f).scaleX(0.92f).scaleY(0.92f).setDuration(220L).start()
    }

    private fun wakeTimerAndAutoDim() {
        timerDimRunnable?.let { mainHandler.removeCallbacks(it) }
        timerActionsRow.visibility = View.VISIBLE
        timerPill.animate().alpha(0.95f).scaleX(1f).scaleY(1f).setDuration(150L).start()
        val dimTask = Runnable { if (!isFinishing && !isDestroyed) dimTimerGhost() }
        timerDimRunnable = dimTask
        mainHandler.postDelayed(dimTask, 3200L)
    }

    private fun persistTimerAndPage() {
        if (pdfUriStr.isBlank()) return
        val key = uriTimerKey()
        pdfReaderPrefs().edit()
            .putLong("pdf_timer_$key", timerSeconds)
            .putInt("pdf_page_$key", currentPageIndex)
            .apply()
    }

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(rootFrame.windowToken, 0)
        } catch (_: Throwable) {
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (smartPanelOpen) closeSmartFloatingPanel()
                else finish()
            }
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}

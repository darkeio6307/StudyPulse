package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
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
import android.animation.ValueAnimator
import android.os.ParcelFileDescriptor
import android.os.Process
import android.provider.OpenableColumns
import android.text.InputType
import android.text.TextUtils
import android.util.LruCache
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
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
import android.widget.OverScroller
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * PdfReaderActivity v8.6 — Pure Distraction-Free Google-Drive-Style Continuous PDF Reader:
 * - ZERO buttons, ZERO top bar, ZERO borders on the PDF canvas — ONLY the transparent auto-dimming Study Timer Pill!
 * - Continuous upwards vertical scrolling like Google Drive + smooth 1x-5x pinch-zoom + double-tap zoom + 90Hz/120Hz OverScroller fling!
 * - Tap ANYWHERE on the PDF screen to pop open the Floating Rounded Frosted Glass Smart Panel (real GPU blur on Android 12+):
 *     • Tab 1 (PDF Tools): Ask Gemini (1-tap sends PDF to Gemini app), Study Timer, Night Mode, Landscape Rotate, Jump Page, Share PDF, Page Scrubber, Keep Awake + Quick Song Control Strip!
 *     • Tab 2 (Music Studio): Full Mini-Player controls, Sound FX, Sleep Timer, Online Song Search & Recent/Liked/Vibe/Local Song List!
 */
class PdfReaderActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PDF_URI = "extra_pdf_uri"
        const val EXTRA_PDF_TITLE = "extra_pdf_title"
    }

    private lateinit var prefs: PrefsManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val renderExecutor = Executors.newSingleThreadExecutor { r ->
        Thread({
            try { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}
            r.run()
        }, "NovaPdfWorker").apply { isDaemon = true }
    }
    private data class RenderJob(val pageIdx: Int, val targetW: Int, val isHiRes: Boolean, val isPrefetch: Boolean, val docSnap: String)
    private val pendingRenderDeque = LinkedBlockingDeque<RenderJob>()
    private val renderPumpRunning = AtomicBoolean(false)
    private var reusableScratchArgb: Bitmap? = null
    private val renderLock = Any()

    private var pdfUri: Uri? = null
    private var pdfUriStr: String = ""
    private var pdfDisplayTitle: String = "Document.pdf"
    private var pfd: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var totalPages: Int = 0
    private var currentPageIndex: Int = 0
    private var pageAspects: FloatArray = FloatArray(0)

    private var nightInvertMode: Boolean = false
    private var keepAwakeMode: Boolean = true

    // Per-PDF Reading Timer (synced with novapulse_pdf_v44)
    private var timerSeconds: Long = 0L
    private var timerRunning: Boolean = false
    private var timerTickRunnable: Runnable? = null
    private var timerDimRunnable: Runnable? = null

    // Floating Smart Panel state
    private var smartPanelOpen: Boolean = false
    private var activePanelTab: Int = 0 // 0 = PDF Tools, 1 = Music Studio
    private var activePanelMusicFilter: String = "RECENT"
    private var panelTracksList: List<NovaTrack> = emptyList()

    // Core Canvas & Only Overlay (Transparent Timer Pill)
    private lateinit var rootFrame: FrameLayout
    private lateinit var pdfViewportBlurContainer: FrameLayout
    private lateinit var drivePdfView: ContinuousDrivePdfView

    private lateinit var timerPill: LinearLayout
    private lateinit var timerDot: View
    private lateinit var tvTimerText: TextView
    private lateinit var timerActionsRow: LinearLayout
    private lateinit var btnTimerToggle: TextView

    // Floating Rounded Glass Smart Panel (NOT full-height drawer!)
    private lateinit var panelScrim: FrameLayout
    private lateinit var floatingPanelCard: LinearLayout
    private lateinit var tvPanelDocTitle: TextView
    private lateinit var tvPanelDocPageBadge: TextView
    private lateinit var btnPanelTabTools: TextView
    private lateinit var btnPanelTabMusic: TextView
    private lateinit var panelToolsContainer: LinearLayout
    private lateinit var panelMusicContainer: LinearLayout
    private lateinit var tvPanelPageInfo: TextView
    private lateinit var seekPanelPage: SeekBar
    private lateinit var tvTileNightSub: TextView
    private lateinit var tvTileTimerSub: TextView
    private lateinit var tvTileAwakeBadge: TextView

    // Quick Mini-Player Strip inside PDF Tools tab
    private lateinit var ivToolsMiniArt: ImageView
    private lateinit var tvToolsMiniTitle: TextView
    private lateinit var tvToolsMiniArtist: TextView
    private lateinit var btnToolsMiniPlay: ImageView

    // Music Studio Views inside Smart Panel Tab 2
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

    // Smart 20-36 MB Int-Keyed Base Page Cache (8-12 crisp RGB_565 pages -> zero RAM starvation after PDF exit!)
    private val baseCacheBudgetKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt().coerceIn(20 * 1024, 36 * 1024)
    private val timerDotDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#34D399"))
    }
    private var lastPanelSyncedTrackId: String? = null
    private var lastPanelSyncedPlaying: Boolean = false
    private val pageCache = object : LruCache<Int, Bitmap>(baseCacheBudgetKb) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    // Dedicated 2-page Hi-Res Zoom Cache so pinch-zooming NEVER evicts base pages!
    private val hiResZoomCache = object : LruCache<Int, Bitmap>(2) {
        override fun sizeOf(key: Int, value: Bitmap): Int = 1
    }
    private val renderingBasePages = ConcurrentHashMap.newKeySet<Int>()
    private val renderingHiResPages = ConcurrentHashMap.newKeySet<Int>()
    @Volatile
    private var cachedBaseTierW: Int = 0
    @Volatile
    private var visibleFirstPage: Int = 0
    @Volatile
    private var visibleLastPage: Int = 0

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
        unlockHighRefreshRate()

        buildPurePdfReaderUi()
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
        adjustPanelSizeForOrientation()
        drivePdfView.recomputeLayoutPreservingPage(currentPageIndex)
    }

    override fun onPause() {
        persistTimerAndPage()
        super.onPause()
    }

    override fun onStop() {
        // Release heavy zoom & scratch bitmaps immediately when leaving PDF so NovaMusic gets fresh RAM!
        hiResZoomCache.evictAll()
        pageCache.trimToSize(8 * 1024)
        synchronized(renderLock) {
            try { reusableScratchArgb?.recycle() } catch (_: Throwable) {}
            reusableScratchArgb = null
        }
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) {
            hiResZoomCache.evictAll()
            pageCache.trimToSize(if (level >= TRIM_MEMORY_RUNNING_CRITICAL) 0 else 6 * 1024)
            synchronized(renderLock) {
                try { reusableScratchArgb?.recycle() } catch (_: Throwable) {}
                reusableScratchArgb = null
            }
        }
    }

    override fun onDestroy() {
        stopTimer()
        NovaMusicEngine.removeListener(musicListener)
        mainHandler.removeCallbacksAndMessages(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ::pdfViewportBlurContainer.isInitialized) {
            try { pdfViewportBlurContainer.setRenderEffect(null) } catch (_: Throwable) {}
        }
        closePdfResources()
        try {
            renderExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
        // Trim Glide memory cache on PDF exit so NovaMusic resumes with 0 lingering heap pressure!
        try {
            Glide.get(applicationContext).trimMemory(TRIM_MEMORY_MODERATE)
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

    private fun unlockHighRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val activeDisplay = display ?: return
                val cur = activeDisplay.mode
                val best = activeDisplay.supportedModes
                    .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                    .maxByOrNull { it.refreshRate }
                if (best != null && best.refreshRate > cur.refreshRate) {
                    window.attributes = window.attributes.apply {
                        preferredDisplayModeId = best.modeId
                    }
                }
            } catch (_: Throwable) {
            }
        }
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
        private val rotateArcRect = RectF(4.8f, 4.8f, 19.2f, 19.2f)
        private val cachedPath = Path().apply {
            when (kind) {
                "back" -> { moveTo(14.8f, 6.2f); lineTo(8.8f, 12f); lineTo(14.8f, 17.8f) }
                "gemini" -> {
                    moveTo(12f, 2.2f)
                    quadTo(12.8f, 10.6f, 21.8f, 12f)
                    quadTo(12.8f, 13.4f, 12f, 21.8f)
                    quadTo(11.2f, 13.4f, 2.2f, 12f)
                    quadTo(11.2f, 10.6f, 12f, 2.2f)
                    close()
                }
                "music" -> { moveTo(9f, 17.4f); lineTo(9f, 6.2f); lineTo(19f, 4.2f); lineTo(19f, 15.4f) }
                "moon" -> {
                    moveTo(19.2f, 14.6f)
                    cubicTo(17.8f, 17.6f, 14.7f, 19.5f, 11.4f, 19.3f)
                    cubicTo(7.4f, 19.1f, 4.3f, 15.7f, 4.5f, 11.7f)
                    cubicTo(4.7f, 8.2f, 7.1f, 5.4f, 10.4f, 4.7f)
                    cubicTo(8.9f, 7.4f, 9.3f, 10.9f, 11.6f, 13.1f)
                    cubicTo(13.7f, 15.1f, 16.7f, 15.6f, 19.2f, 14.6f)
                    close()
                }
                "rotate" -> { moveTo(15.2f, 4.2f); lineTo(19.2f, 5.2f); lineTo(18.2f, 9.2f) }
                "page" -> { moveTo(6f, 3.5f); lineTo(14.5f, 3.5f); lineTo(18.5f, 7.5f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close() }
                "prev" -> { moveTo(18f, 6.5f); lineTo(9.5f, 12f); lineTo(18f, 17.5f); close() }
                "next" -> { moveTo(6f, 6.5f); lineTo(14.5f, 12f); lineTo(6f, 17.5f); close() }
            }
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
                "back", "moon" -> canvas.drawPath(cachedPath, sp)
                "gemini" -> canvas.drawPath(cachedPath, fp)
                "music" -> {
                    canvas.drawPath(cachedPath, sp)
                    canvas.drawCircle(6.8f, 17.4f, 2.4f, fp)
                    canvas.drawCircle(16.8f, 15.4f, 2.4f, fp)
                }
                "timer" -> {
                    canvas.drawCircle(12f, 13f, 7.5f, sp)
                    canvas.drawLine(9.5f, 3f, 14.5f, 3f, sp)
                    canvas.drawLine(12f, 13f, 12f, 9f, sp)
                    canvas.drawLine(12f, 13f, 15f, 14.8f, sp)
                }
                "rotate" -> {
                    canvas.drawArc(rotateArcRect, -45f, 265f, false, sp)
                    canvas.drawPath(cachedPath, sp)
                }
                "page" -> {
                    canvas.drawPath(cachedPath, sp)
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
                    canvas.drawPath(cachedPath, fp)
                }
                "next" -> {
                    canvas.drawLine(18f, 6.5f, 18f, 17.5f, sp)
                    canvas.drawPath(cachedPath, fp)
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

    // ================= GOOGLE-DRIVE STYLE CONTINUOUS VERTICAL SCROLL + PINCH ZOOM PDF VIEW =================

    private inner class ContinuousDrivePdfView(context: Context) : View(context) {
        private val scroller = OverScroller(context).apply {
            setFriction(ViewConfiguration.getScrollFriction() * 0.78f)
        }
        private val bgPaint = Paint().apply { color = Color.parseColor("#FF0B111E") }
        private val pagePlaceholderPaint = Paint().apply { color = Color.parseColor("#FFF8FAFC") }
        private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 13f * resources.displayMetrics.density
            textAlign = Paint.Align.CENTER
        }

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

        private var scale = 1f
        private var scrollXPos = 0f
        private var scrollYPos = 0f
        private var zoomAnim: ValueAnimator? = null
        private var isActivelyDragging = false

        private var pageTops = FloatArray(0)
        private var pageHeights = FloatArray(0)
        private var totalContentHeightUnscaled = 0f
        private val pageGapPx = dp(8).toFloat()
        private var pendingJumpPage = -1

        private var baseTierW = 1080
        private var hiResTierW = 1800

        private val dstRect = RectF()
        private val srcRect = Rect()

        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                zoomAnim?.cancel()
                if (!scroller.isFinished) scroller.forceFinished(true)
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val prev = scale
                val next = (scale * detector.scaleFactor).coerceIn(1f, 5f)
                if (next == prev) return true
                val ratio = next / prev
                scrollXPos = (scrollXPos + detector.focusX) * ratio - detector.focusX
                scrollYPos = (scrollYPos + detector.focusY) * ratio - detector.focusY
                scale = next
                clampScroll()
                postInvalidateOnAnimation()
                return true
            }
        })

        private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                zoomAnim?.cancel()
                if (!scroller.isFinished) scroller.forceFinished(true)
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (smartPanelOpen) closeSmartFloatingPanel()
                else openSmartFloatingPanel(tabIndex = activePanelTab)
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                zoomAnim?.cancel()
                if (!scroller.isFinished) scroller.forceFinished(true)
                val startScale = scale
                val targetScale = if (scale > 1.35f) 1f else 2.35f
                val startX = scrollXPos
                val startY = scrollYPos
                val ratio = targetScale / startScale
                val endX = if (targetScale <= 1.01f) 0f else ((startX + e.x) * ratio - e.x)
                val endY = ((startY + e.y) * ratio - e.y)

                zoomAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 210L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { anim ->
                        val f = anim.animatedValue as Float
                        scale = startScale + (targetScale - startScale) * f
                        scrollXPos = startX + (endX - startX) * f
                        scrollYPos = startY + (endY - startY) * f
                        clampScroll()
                        postInvalidateOnAnimation()
                    }
                    start()
                }
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                isActivelyDragging = true
                scrollXPos += distanceX
                scrollYPos += distanceY
                clampScroll()
                updateCurrentVisiblePageIndex()
                postInvalidateOnAnimation()
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (scaleDetector.isInProgress) return false
                isActivelyDragging = false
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

        fun setNightInvert(enabled: Boolean) {
            bmpPaint.colorFilter = if (enabled) invertFilter else null
            bgPaint.color = Color.parseColor(if (enabled) "#FF05080F" else "#FF0E1422")
            pagePlaceholderPaint.color = Color.parseColor(if (enabled) "#FF111827" else "#FFF8FAFC")
            pageNumPaint.color = Color.parseColor(if (enabled) "#64748B" else "#94A3B8")
            postInvalidateOnAnimation()
        }

        fun onDocumentLoaded(startPage: Int) {
            zoomAnim?.cancel()
            scale = 1f
            scrollXPos = 0f
            scrollYPos = 0f
            pendingJumpPage = startPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            rebuildPageGeometry()
            if (width > 0 && pendingJumpPage >= 0) {
                jumpToPageImmediate(pendingJumpPage)
                pendingJumpPage = -1
            }
            postInvalidateOnAnimation()
        }

        fun recomputeLayoutPreservingPage(targetPage: Int) {
            zoomAnim?.cancel()
            scale = 1f
            scrollXPos = 0f
            pendingJumpPage = targetPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            rebuildPageGeometry()
            if (width > 0 && pendingJumpPage >= 0) {
                jumpToPageImmediate(pendingJumpPage)
                pendingJumpPage = -1
            }
            postInvalidateOnAnimation()
        }

        fun jumpToPageImmediate(pageIndex: Int) {
            if (totalPages <= 0 || pageIndex !in pageTops.indices) return
            zoomAnim?.cancel()
            if (!scroller.isFinished) scroller.forceFinished(true)
            currentPageIndex = pageIndex
            scrollYPos = pageTops[pageIndex] * scale
            clampScroll()
            if (smartPanelOpen) syncPageIndicators()
            postInvalidateOnAnimation()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0) {
                val nextBaseW = (w * 1.10f).toInt().coerceIn(880, 1220)
                hiResTierW = (w * 1.90f).toInt().coerceIn(1440, 1980)
                if (cachedBaseTierW != nextBaseW) {
                    cachedBaseTierW = nextBaseW
                    baseTierW = nextBaseW
                    pageCache.evictAll()
                    hiResZoomCache.evictAll()
                    renderingBasePages.clear()
                    renderingHiResPages.clear()
                    pendingRenderDeque.clear()
                }
                if (totalPages > 0) {
                    rebuildPageGeometry()
                    if (pendingJumpPage >= 0) {
                        jumpToPageImmediate(pendingJumpPage)
                        pendingJumpPage = -1
                    } else {
                        clampScroll()
                    }
                }
            }
        }

        private fun rebuildPageGeometry() {
            if (totalPages <= 0 || width <= 0) return
            val w = width.toFloat()
            pageTops = FloatArray(totalPages)
            pageHeights = FloatArray(totalPages)
            var y = 0f
            for (i in 0 until totalPages) {
                val aspect = if (i < pageAspects.size && pageAspects[i] > 0.2f) pageAspects[i] else 1.414f
                val h = w * aspect
                pageTops[i] = y
                pageHeights[i] = h
                y += h + pageGapPx
            }
            totalContentHeightUnscaled = (y - pageGapPx).coerceAtLeast(0f)
        }

        fun updatePageAspectIfChanged(pageIndex: Int, newAspect: Float) {
            if (pageIndex !in pageAspects.indices || width <= 0) return
            if (kotlin.math.abs(pageAspects[pageIndex] - newAspect) < 0.015f) return
            val oldTop = if (pageIndex < pageTops.size) pageTops[pageIndex] else 0f
            val oldH = if (pageIndex < pageHeights.size) pageHeights[pageIndex] else 0f
            pageAspects[pageIndex] = newAspect
            rebuildPageGeometry()
            val newH = if (pageIndex < pageHeights.size) pageHeights[pageIndex] else oldH
            val delta = (newH - oldH) * scale
            if (oldTop * scale < scrollYPos) {
                scrollYPos = (scrollYPos + delta).coerceAtLeast(0f)
            }
            clampScroll()
            postInvalidateOnAnimation()
        }

        private fun maxScrollX(): Float = (width * scale - width).coerceAtLeast(0f)

        private fun maxScrollY(): Float = (totalContentHeightUnscaled * scale - height).coerceAtLeast(0f)

        private fun clampScroll() {
            scrollXPos = scrollXPos.coerceIn(0f, maxScrollX())
            scrollYPos = scrollYPos.coerceIn(0f, maxScrollY())
        }

        private fun updateCurrentVisiblePageIndex() {
            if (totalPages <= 0 || pageTops.isEmpty()) return
            val centerDocY = (scrollYPos + height * 0.45f) / scale
            var lo = 0
            var hi = totalPages - 1
            var found = 0
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val top = pageTops[mid]
                val bot = top + pageHeights[mid] + pageGapPx
                if (centerDocY < top) {
                    hi = mid - 1
                } else if (centerDocY > bot) {
                    lo = mid + 1
                    found = mid
                } else {
                    found = mid
                    break
                }
            }
            val clamped = found.coerceIn(0, totalPages - 1)
            if (clamped != currentPageIndex) {
                currentPageIndex = clamped
                // ZERO layout passes during active scrolling — sync seekbar/labels ONLY if panel is actually open!
                if (smartPanelOpen) syncPageIndicators()
            }
        }

        override fun computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollXPos = scroller.currX.toFloat()
                scrollYPos = scroller.currY.toFloat()
                clampScroll()
                updateCurrentVisiblePageIndex()
                postInvalidateOnAnimation()
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                if (isActivelyDragging) {
                    isActivelyDragging = false
                    // Trigger quiet prefetch once finger lifts without a fast fling
                    if (scroller.isFinished) postInvalidateOnAnimation()
                }
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
            if (totalPages <= 0 || pageTops.isEmpty() || width <= 0) return

            val viewTopDoc = scrollYPos / scale
            val viewBotDoc = (scrollYPos + height) / scale

            // O(log N) binary search for first visible page
            var firstVis = 0
            var lo = 0
            var hi = totalPages - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (pageTops[mid] + pageHeights[mid] < viewTopDoc) {
                    lo = mid + 1
                } else {
                    firstVis = mid
                    hi = mid - 1
                }
            }

            val isZoomedHd = scale > 1.75f
            val pageW = width * scale
            val leftScreen = -scrollXPos
            var lastVis = firstVis

            for (i in firstVis until totalPages) {
                if (pageTops[i] > viewBotDoc + 20f) break
                lastVis = i
            }
            visibleFirstPage = firstVis
            visibleLastPage = lastVis

            // Zero-allocation Int-keyed cache lookup inside 120Hz draw loop!
            for (i in firstVis..lastVis) {
                val topDoc = pageTops[i]
                val topScreen = topDoc * scale - scrollYPos
                val hScreen = pageHeights[i] * scale
                dstRect.set(leftScreen, topScreen, leftScreen + pageW, topScreen + hScreen)

                val hiBmp = if (isZoomedHd) hiResZoomCache.get(i) else null
                val baseBmp = pageCache.get(i)
                val drawBmp = when {
                    hiBmp != null && !hiBmp.isRecycled -> hiBmp
                    baseBmp != null && !baseBmp.isRecycled -> baseBmp
                    else -> null
                }

                if (drawBmp != null) {
                    srcRect.set(0, 0, drawBmp.width, drawBmp.height)
                    canvas.drawBitmap(drawBmp, srcRect, dstRect, bmpPaint)
                    if (isZoomedHd && hiBmp == null && !isActivelyDragging && scroller.isFinished) {
                        requestRenderPageAsync(i, hiResTierW, isHiRes = true, isPrefetch = false)
                    }
                } else {
                    canvas.drawRect(dstRect, pagePlaceholderPaint)
                    canvas.drawText("Page ${i + 1}", dstRect.centerX(), dstRect.centerY(), pageNumPaint)
                    requestRenderPageAsync(i, baseTierW, isHiRes = false, isPrefetch = false)
                }
            }

            // Quietly pre-render 2 pages ahead + 1 page behind ONLY when not in a high-speed fling (zero frame drops!)
            val isFastFlinging = !scroller.isFinished && kotlin.math.abs(scroller.currVelocity) > 2200f
            if (!isZoomedHd && !isFastFlinging) {
                if (lastVis + 1 < totalPages) requestRenderPageAsync(lastVis + 1, baseTierW, isHiRes = false, isPrefetch = true)
                if (lastVis + 2 < totalPages) requestRenderPageAsync(lastVis + 2, baseTierW, isHiRes = false, isPrefetch = true)
                if (firstVis > 0) requestRenderPageAsync(firstVis - 1, baseTierW, isHiRes = false, isPrefetch = true)
            }
        }
    }

    // ================= BUILD PURE FULL-SCREEN PDF CANVAS + FLOATING SMART GLASS PANEL =================

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPurePdfReaderUi() {
        rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#FF0B111E"))
        }

        // 1. Clean Edge-to-Edge PDF Viewport (ZERO buttons, ZERO top bar, ZERO borders!)
        pdfViewportBlurContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        drivePdfView = ContinuousDrivePdfView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setNightInvert(nightInvertMode)
        }
        pdfViewportBlurContainer.addView(drivePdfView)

        // 2. ONLY overlay on the PDF page: Transparent Auto-Dimming Study Timer Pill (Bottom-Left)
        timerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#990A1324"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply {
                marginStart = dp(14)
                bottomMargin = dp(18)
            }
        }
        timerDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(6) }
            background = timerDotDrawable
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

        rootFrame.addView(pdfViewportBlurContainer)

        // 3. FLOATING ROUNDED SMART GLASS PANEL (Opens on Tapping ANYWHERE on the PDF Screen!)
        buildFloatingSmartGlassPanel()
        rootFrame.addView(panelScrim)

        setContentView(rootFrame)
        adjustPanelSizeForOrientation()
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

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val cardW = (screenW * 0.88f).toInt().coerceIn(dp(295), dp(376))
        val cardH = (screenH * 0.76f).toInt().coerceIn(dp(430), dp(640))

        floatingPanelCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#DF121A2B"),
                    Color.parseColor("#E40B101D"),
                    Color.parseColor("#E80D1526")
                )
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.parseColor("#4DFFFFFF"))
            }
            elevation = dp(18).toFloat()
            setPadding(dp(15), dp(14), dp(15), dp(14))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER)
        }

        // Row 1 inside Panel: [Back/Exit PDF] • Clean Title + Page Badge • [Close Panel]
        val docHeadRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(11)
            }
        }
        val btnExitPdf = makeIconCircle("back", 34, 17, Color.WHITE) { finish() }
        val docMetaCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10); marginEnd = dp(8)
            }
        }
        tvPanelDocTitle = TextView(this).apply {
            text = "Document.pdf"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvPanelDocPageBadge = TextView(this).apply {
            text = "Page 1 of 1"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
        }
        docMetaCol.addView(tvPanelDocTitle)
        docMetaCol.addView(tvPanelDocPageBadge)

        val btnClosePanel = makeIconCircle("close", 34, 15, Color.parseColor("#CBD5E1")) {
            closeSmartFloatingPanel()
        }
        docHeadRow.addView(btnExitPdf)
        docHeadRow.addView(docMetaCol)
        docHeadRow.addView(btnClosePanel)
        floatingPanelCard.addView(docHeadRow)

        // Row 2 inside Panel: Segmented [ PDF Tools | Music Studio ]
        val segWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#88050A14"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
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
        floatingPanelCard.addView(segWrap)

        val bodyScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val bodyHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // -------- TAB 0: PDF TOOLS (Squircle Tool Grid + Page Scrubber + Quick Song Bar) --------
        panelToolsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Row 1: Ask Gemini • Study Timer • Night Mode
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
            drivePdfView.setNightInvert(nightInvertMode)
            tvTileNightSub.text = if (nightInvertMode) "ON" else "OFF"
        }
        tvTileNightSub = tvNightSub
        toolsRow1.addView(tileGemini)
        toolsRow1.addView(tileTimer)
        toolsRow1.addView(tileNight)
        panelToolsContainer.addView(toolsRow1)

        // Row 2: Landscape Rotate • Jump Page • Share PDF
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

        // Quick Mini-Player Bar inside Tools Tab (1-tap song control without even switching tab!)
        val quickMusicCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#88142748"), Color.parseColor("#88071122"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(9), dp(8), dp(9), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(13)
            }
            setOnClickListener { switchSmartPanelTab(1) }
        }
        ivToolsMiniArt = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.img_music_cover_default)
        }
        clipRounded(ivToolsMiniArt, 9)
        val qmCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        tvToolsMiniTitle = TextView(this).apply {
            text = "Play Music"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tvToolsMiniArtist = TextView(this).apply {
            text = "Tap to open Music Studio"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        qmCol.addView(tvToolsMiniTitle)
        qmCol.addView(tvToolsMiniArtist)

        val btnQmPrev = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageDrawable(ReaderGlyph("prev", Color.parseColor("#CBD5E1")))
            setOnClickListener { NovaMusicEngine.playPrevious(this@PdfReaderActivity) }
        }
        btnToolsMiniPlay = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginStart = dp(4); marginEnd = dp(4) }
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#38BDF8")) }
            setOnClickListener {
                if (NovaMusicEngine.currentTrack == null) switchSmartPanelTab(1)
                else NovaMusicEngine.togglePlayPause(this@PdfReaderActivity)
            }
        }
        val btnQmNext = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setPadding(dp(5), dp(5), dp(5), dp(5))
            setImageDrawable(ReaderGlyph("next", Color.parseColor("#CBD5E1")))
            setOnClickListener { NovaMusicEngine.playNext(this@PdfReaderActivity) }
        }
        quickMusicCard.addView(ivToolsMiniArt)
        quickMusicCard.addView(qmCol)
        quickMusicCard.addView(btnQmPrev)
        quickMusicCard.addView(btnToolsMiniPlay)
        quickMusicCard.addView(btnQmNext)
        panelToolsContainer.addView(quickMusicCard)

        // Page Scrubber Card
        val pageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#66050A14"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(12), dp(11), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(11)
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
                    sb?.let { drivePdfView.jumpToPageImmediate(it.progress) }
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

        // -------- TAB 1: MUSIC STUDIO (Full Controls + Online Song Search + Song List) --------
        panelMusicContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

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

        // Pill Search Bar inside Floating Panel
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

        // Filter Chips: Recent • Liked • Vibe Mix • Local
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
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        v.clipToOutline = true
    }

    // ================= FLOATING SMART GLASS PANEL OPEN / CLOSE + REAL GPU BLUR =================

    private fun openSmartFloatingPanel(tabIndex: Int) {
        smartPanelOpen = true
        syncPageIndicators()
        switchSmartPanelTab(tabIndex)
        syncMusicUi(NovaMusicEngine.currentTrack, NovaMusicEngine.isPlaying)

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
        panelScrim.animate().alpha(1f).setDuration(170L).start()

        floatingPanelCard.scaleX = 0.92f
        floatingPanelCard.scaleY = 0.92f
        floatingPanelCard.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .start()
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
        floatingPanelCard.animate().scaleX(0.94f).scaleY(0.94f).setDuration(135L).start()
        panelScrim.animate()
            .alpha(0f)
            .setDuration(145L)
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

    private fun adjustPanelSizeForOrientation() {
        val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val cardW = if (isLand) dp(370).coerceAtMost((screenW * 0.62f).toInt()) else (screenW * 0.88f).toInt().coerceIn(dp(295), dp(376))
        val cardH = if (isLand) (screenH * 0.88f).toInt().coerceAtLeast(dp(280)) else (screenH * 0.76f).toInt().coerceIn(dp(430), dp(640))
        floatingPanelCard.layoutParams = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER)
    }

    private fun syncPageIndicators() {
        val cur = (currentPageIndex + 1).coerceAtLeast(1)
        val tot = totalPages.coerceAtLeast(1)
        val label = "Page $cur of $tot"
        tvPanelDocPageBadge.text = label
        tvPanelPageInfo.text = label
        seekPanelPage.max = (tot - 1).coerceAtLeast(0)
        seekPanelPage.progress = currentPageIndex.coerceIn(0, (tot - 1).coerceAtLeast(0))
    }

    // ================= IN-PDF MUSIC STUDIO =================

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
                    } else if (activePanelMusicFilter == "SEARCH") {
                        NovaMusicEngine.playSearchTrackWithSmartRadio(this@PdfReaderActivity, track)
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
        if (!smartPanelOpen) return
        val playIcon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        val title = track?.title ?: "Play Music"
        val artist = if (NovaMusicEngine.isLoading) "Loading..." else (track?.artist ?: "Tap to open Music Studio")

        tvToolsMiniTitle.text = title
        tvToolsMiniArtist.text = artist
        btnToolsMiniPlay.setImageResource(playIcon)

        tvPanelNowTitle.text = track?.title ?: "Nothing Playing"
        tvPanelNowArtist.text = artist
        btnPanelPlayPause.setImageResource(playIcon)

        btnPanelFx.text = "FX: ${NovaMusicEngine.getSoundPresetLabel()}"
        val remMs = NovaMusicEngine.getSleepTimerRemainingMs()
        btnPanelSleep.text = if (remMs > 0L) "Sleep ${((remMs + 59_000L) / 60_000L)}m" else "Sleep"

        val tid = track?.id
        if (tid != lastPanelSyncedTrackId) {
            loadTrackArt(ivToolsMiniArt, track, 100)
            loadTrackArt(ivPanelNowArt, track, 140)
        }
        val stateChanged = (tid != lastPanelSyncedTrackId) || (playing != lastPanelSyncedPlaying)
        lastPanelSyncedTrackId = tid
        lastPanelSyncedPlaying = playing

        if (stateChanged && activePanelTab == 1 && panelTracksList.isNotEmpty()) {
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
                    val geminiDirect = Intent(baseIntent).apply { setPackage("com.google.android.apps.bard") }
                    if (geminiDirect.resolveActivity(packageManager) != null) {
                        grantUriPermission("com.google.android.apps.bard", contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        startActivity(geminiDirect)
                        return@post
                    }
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

    // ================= PDF OPENING, ASYNC PAGE RENDERING & PER-PDF TIMER =================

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
        tvPanelDocTitle.text = pdfDisplayTitle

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
                val count = renderer.pageCount
                val aspects = FloatArray(count) { 1.414f }
                // Measure first page aspect quickly so initial scroll geometry is spot-on
                if (count > 0) {
                    try {
                        renderer.openPage(0).use { p0 ->
                            val a = p0.height.toFloat() / p0.width.coerceAtLeast(1).toFloat()
                            for (i in 0 until count) aspects[i] = a
                        }
                    } catch (_: Throwable) {
                    }
                }
                synchronized(renderLock) {
                    pfd = desc
                    pdfRenderer = renderer
                    totalPages = count
                    pageAspects = aspects
                    if (currentPageIndex >= totalPages) currentPageIndex = 0
                }
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    syncPageIndicators()
                    drivePdfView.onDocumentLoaded(currentPageIndex)
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    Toast.makeText(this, "Could not open PDF: ${t.message}", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    private fun requestRenderPageAsync(
        pageIdx: Int,
        targetW: Int,
        isHiRes: Boolean = false,
        isPrefetch: Boolean = false
    ) {
        if (pageIdx < 0 || pageIdx >= totalPages) return
        val already = if (isHiRes) hiResZoomCache.get(pageIdx) else pageCache.get(pageIdx)
        if (already != null && !already.isRecycled) return
        val inFlightSet = if (isHiRes) renderingHiResPages else renderingBasePages
        if (!inFlightSet.add(pageIdx)) return

        val job = RenderJob(pageIdx, targetW, isHiRes, isPrefetch, pdfUriStr)
        // Visible pages jump to the FRONT of the queue immediately; prefetch pages wait at the BACK!
        if (isPrefetch) pendingRenderDeque.offerLast(job) else pendingRenderDeque.offerFirst(job)
        pumpRenderQueue()
    }

    private fun pumpRenderQueue() {
        if (!renderPumpRunning.compareAndSet(false, true)) return
        renderExecutor.execute {
            try {
                while (!isFinishing && !isDestroyed) {
                    val job = pendingRenderDeque.pollFirst() ?: break
                    processSingleRenderJob(job)
                }
            } finally {
                renderPumpRunning.set(false)
                if (pendingRenderDeque.isNotEmpty() && !isFinishing && !isDestroyed) {
                    pumpRenderQueue()
                }
            }
        }
    }

    private fun processSingleRenderJob(job: RenderJob) {
        val inFlightSet = if (job.isHiRes) renderingHiResPages else renderingBasePages
        var aspectOut = 1.414f
        val bmp = try {
            val loBound = (visibleFirstPage - 1).coerceAtLeast(0)
            val hiBound = (visibleLastPage + 2).coerceAtMost((totalPages - 1).coerceAtLeast(0))
            if (job.docSnap != pdfUriStr || job.pageIdx !in loBound..hiBound) {
                null
            } else {
                synchronized(renderLock) {
                    val r = pdfRenderer ?: return@synchronized null
                    if (job.pageIdx < 0 || job.pageIdx >= r.pageCount) return@synchronized null
                    r.openPage(job.pageIdx).use { page ->
                        aspectOut = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = job.targetW.coerceIn(720, 2048)
                        val h = (w * aspectOut).toInt().coerceIn(360, 3200)

                        // Reuse a single scratch ARGB_8888 bitmap -> ZERO 10MB GC freezes during scrolling!
                        var scratch = reusableScratchArgb
                        if (scratch == null || scratch.isRecycled || scratch.width != w || scratch.height != h) {
                            try { scratch?.recycle() } catch (_: Throwable) {}
                            scratch = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            reusableScratchArgb = scratch
                        }
                        scratch.eraseColor(Color.WHITE)
                        page.render(scratch, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        // Compact to RGB_565 (50% less RAM) & pre-warm GPU texture off the UI thread!
                        val compact = try {
                            scratch.copy(Bitmap.Config.RGB_565, false)
                        } catch (_: Throwable) {
                            scratch.copy(Bitmap.Config.ARGB_8888, false)
                        }
                        try { compact?.prepareToDraw() } catch (_: Throwable) {}
                        compact
                    }
                }
            }
        } catch (_: Throwable) {
            null
        } finally {
            inFlightSet.remove(job.pageIdx)
        }

        if (bmp != null && job.docSnap == pdfUriStr) {
            if (job.isHiRes) hiResZoomCache.put(job.pageIdx, bmp) else pageCache.put(job.pageIdx, bmp)
            val finalAspect = aspectOut
            mainHandler.post {
                if (!isFinishing && !isDestroyed && job.docSnap == pdfUriStr) {
                    drivePdfView.updatePageAspectIfChanged(job.pageIdx, finalAspect)
                    if (job.pageIdx in visibleFirstPage..visibleLastPage) {
                        drivePdfView.postInvalidateOnAnimation()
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
                if (p != null && p in 1..totalPages) drivePdfView.jumpToPageImmediate(p - 1)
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
        pendingRenderDeque.clear()
        renderingBasePages.clear()
        renderingHiResPages.clear()
        pageCache.evictAll()
        hiResZoomCache.evictAll()
        synchronized(renderLock) {
            try { reusableScratchArgb?.recycle() } catch (_: Throwable) {}
            reusableScratchArgb = null
        }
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
        timerDotDrawable.setColor(Color.parseColor(if (timerRunning) "#34D399" else "#94A3B8"))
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
        timerPill.animate().alpha(0.26f).scaleX(0.92f).scaleY(0.92f).setDuration(220L).start()
    }

    private fun wakeTimerAndAutoDim() {
        timerDimRunnable?.let { mainHandler.removeCallbacks(it) }
        timerActionsRow.visibility = View.VISIBLE
        timerPill.animate().alpha(0.94f).scaleX(1f).scaleY(1f).setDuration(150L).start()
        val dimTask = Runnable { if (!isFinishing && !isDestroyed) dimTimerGhost() }
        timerDimRunnable = dimTask
        mainHandler.postDelayed(dimTask, 3000L)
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

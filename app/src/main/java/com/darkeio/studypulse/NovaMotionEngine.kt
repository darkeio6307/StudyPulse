package com.darkeio.studypulse

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * NovaMotionEngine — Zero-Lag 144Hz Telegram-Grade GPU Animation Toolkit
 * Single centralized file: Thanos Snap Particle Delete, Floating Glass Undo Pill,
 * Heart/Star Spark Burst, Fly-to-Mini-Player Dot, Rolling Odometer Counter,
 * Smooth Height Accordion, Liquid Sliding Nav Pill, Live 3-Bar EQ & Elastic Swipe-to-Queue.
 */
object NovaMotionEngine {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeToastRef: WeakReference<View>? = null
    private val lastMorphResMap = WeakHashMap<ImageView, Int>()
    private val activeAccordionAnimMap = WeakHashMap<View, ValueAnimator>()
    private var activeToastDismissRunnable: Runnable? = null

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun dpf(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    private fun findOverlayHost(anchor: View, fallbackActivity: Activity? = null): ViewGroup? {
        val rv = anchor.rootView
        if (rv is ViewGroup) return rv
        return fallbackActivity?.window?.decorView as? ViewGroup
    }

    // ==================== 1. TELEGRAM "THANOS SNAP" PARTICLE DELETE ====================

    fun snapDelete(
        activity: Activity,
        targetView: View,
        accentColor: Int = Color.parseColor("#38BDF8"),
        onComplete: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }
        val host = findOverlayHost(targetView, activity)
        val w = targetView.width
        val h = targetView.height
        if (host == null || w <= 4 || h <= 4) {
            onComplete()
            return
        }

        targetView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

        val loc = IntArray(2)
        val hostLoc = IntArray(2)
        targetView.getLocationInWindow(loc)
        host.getLocationInWindow(hostLoc)
        val relX = (loc[0] - hostLoc[0]).toFloat()
        val relY = (loc[1] - hostLoc[1]).toFloat()

        // Capture tiny downscaled snapshot (max 140px wide -> <0.1MB RAM, instant capture)
        val scale = min(1f, 140f / w.toFloat())
        val bw = (w * scale).toInt().coerceIn(16, 140)
        val bh = (h * scale).toInt().coerceIn(8, 96)
        val particles = ArrayList<SnapParticle>(52)
        var snapBmp: Bitmap? = null
        try {
            snapBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(snapBmp)
            c.scale(scale, scale)
            targetView.draw(c)

            val cols = 13
            val rows = 4
            val cellW = bw.toFloat() / cols
            val cellH = bh.toFloat() / rows
            val rnd = Random(System.nanoTime())
            for (r in 0 until rows) {
                for (col in 0 until cols) {
                    val px = ((col + 0.5f) * cellW).toInt().coerceIn(0, bw - 1)
                    val py = ((r + 0.5f) * cellH).toInt().coerceIn(0, bh - 1)
                    var colInt = snapBmp.getPixel(px, py)
                    if (Color.alpha(colInt) < 40) {
                        colInt = if (rnd.nextBoolean()) accentColor else Color.parseColor("#CBD5E1")
                    }
                    val startX = relX + (col + 0.5f) * (w.toFloat() / cols)
                    val startY = relY + (r + 0.5f) * (h.toFloat() / rows)
                    val delayFrac = (col.toFloat() / cols) * 0.32f + rnd.nextFloat() * 0.14f
                    val vx = dpf(activity, 14f + rnd.nextFloat() * 34f)
                    val vy = -dpf(activity, 8f + rnd.nextFloat() * 26f)
                    val radius = dpf(activity, 2.0f + rnd.nextFloat() * 2.4f)
                    particles.add(SnapParticle(startX, startY, vx, vy, radius, colInt, delayFrac))
                }
            }
        } catch (_: Throwable) {
            val rnd = Random(System.nanoTime())
            for (i in 0 until 40) {
                particles.add(
                    SnapParticle(
                        relX + rnd.nextFloat() * w,
                        relY + rnd.nextFloat() * h,
                        dpf(activity, 16f + rnd.nextFloat() * 32f),
                        -dpf(activity, 10f + rnd.nextFloat() * 24f),
                        dpf(activity, 2.2f + rnd.nextFloat() * 2.2f),
                        accentColor,
                        rnd.nextFloat() * 0.35f
                    )
                )
            }
        } finally {
            try { snapBmp?.recycle() } catch (_: Throwable) {}
        }

        // Attach temporary GPU particle canvas overlay on top of Window/Dialog
        val overlayView = ParticleDissolveView(activity, particles).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        host.addView(overlayView)

        // Immediately hide target content & smoothly collapse its height so siblings glide up
        targetView.isEnabled = false
        targetView.isClickable = false
        targetView.animate().alpha(0f).setDuration(90L).start()

        val lp = targetView.layoutParams
        val startH = targetView.height
        val collapseAnim = ValueAnimator.ofInt(startH, 0).apply {
            duration = 240L
            startDelay = 55L
            interpolator = DecelerateInterpolator()
            addUpdateListener { a ->
                lp.height = a.animatedValue as Int
                targetView.layoutParams = lp
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    targetView.visibility = View.GONE
                    onComplete()
                }
            })
        }
        collapseAnim.start()

        overlayView.startDissolve {
            try { host.removeView(overlayView) } catch (_: Throwable) {}
        }
    }

    private data class SnapParticle(
        val x0: Float,
        val y0: Float,
        val vx: Float,
        val vy: Float,
        val r: Float,
        val color: Int,
        val delay: Float
    )

    private class ParticleDissolveView(
        ctx: Context,
        private val particles: List<SnapParticle>
    ) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private var progress = 0f
        private var anim: ValueAnimator? = null

        init {
            isClickable = false
            isFocusable = false
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun startDissolve(onDone: () -> Unit) {
            anim?.cancel()
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 390L
                interpolator = LinearInterpolator()
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) { onDone() }
                    override fun onAnimationCancel(animation: Animator) { onDone() }
                })
                start()
            }
        }

        override fun onDetachedFromWindow() {
            anim?.cancel()
            anim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            for (i in particles.indices) {
                val p = particles[i]
                val localT = ((progress - p.delay) / (1f - p.delay).coerceAtLeast(0.15f)).coerceIn(0f, 1f)
                if (localT <= 0f || localT >= 1f) continue
                val ease = 1f - (1f - localT) * (1f - localT)
                val cx = p.x0 + p.vx * ease
                val cy = p.y0 + p.vy * ease + (localT * localT * 18f)
                val alpha = ((1f - localT) * 245f).toInt().coerceIn(0, 245)
                paint.color = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                val rad = p.r * (1f - localT * 0.55f)
                canvas.drawCircle(cx, cy, rad, paint)
            }
        }
    }

    // ==================== 2. TELEGRAM FLOATING GLASS UNDO / TOAST PILL ====================

    fun showGlassToast(
        activity: Activity,
        message: String,
        accentColor: Int = Color.parseColor("#38BDF8"),
        bottomClearanceDp: Int = 96,
        undoLabel: String? = null,
        onUndo: (() -> Unit)? = null
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val decor = activity.window?.decorView as? FrameLayout ?: return

        // Dismiss previous pill cleanly
        activeToastDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        activeToastRef?.get()?.let { old ->
            try { decor.removeView(old) } catch (_: Throwable) {}
        }

        val hasUndo = !undoLabel.isNullOrBlank() && onUndo != null
        val durationMs = if (hasUndo) 3200L else 1900L

        val pill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#F0181F2E"), Color.parseColor("#F4111622"))
            ).apply {
                cornerRadius = dp(activity, 24).toFloat()
                setStroke(dp(activity, 1), Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
            }
            elevation = dp(activity, 12).toFloat()
            setPadding(dp(activity, 13), dp(activity, 10), dp(activity, 13), dp(activity, 10))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = dp(activity, bottomClearanceDp)
                marginStart = dp(activity, 18)
                marginEnd = dp(activity, 18)
            }
        }

        var ringView: CountdownRingView? = null
        if (hasUndo) {
            ringView = CountdownRingView(activity, accentColor).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 20), dp(activity, 20)).apply {
                    marginEnd = dp(activity, 9)
                }
            }
            pill.addView(ringView)
        } else {
            pill.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 8), dp(activity, 8)).apply {
                    marginEnd = dp(activity, 9)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentColor)
                }
            })
        }

        pill.addView(TextView(activity).apply {
            text = message
            setTextColor(Color.WHITE)
            textSize = 12.2f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(activity, 225)
        })

        fun dismissPillNow() {
            activeToastDismissRunnable?.let { mainHandler.removeCallbacks(it) }
            ringView?.stop()
            pill.animate()
                .translationY(dp(activity, 26).toFloat())
                .alpha(0f)
                .setDuration(170L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    try { decor.removeView(pill) } catch (_: Throwable) {}
                }
                .start()
        }

        if (hasUndo) {
            val btnUndo = TextView(activity).apply {
                text = undoLabel!!.uppercase()
                setTextColor(accentColor)
                textSize = 11.2f
                setTypeface(null, Typeface.BOLD)
                letterSpacing = 0.06f
                background = GradientDrawable().apply {
                    cornerRadius = dp(activity, 12).toFloat()
                    setColor(Color.argb(38, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                }
                setPadding(dp(activity, 10), dp(activity, 5), dp(activity, 10), dp(activity, 5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(activity, 10)
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    dismissPillNow()
                    onUndo?.invoke()
                }
            }
            pill.addView(btnUndo)
        }

        decor.addView(pill)
        activeToastRef = WeakReference(pill)

        pill.alpha = 0f
        pill.translationY = dp(activity, 30).toFloat()
        pill.scaleX = 0.92f
        pill.scaleY = 0.92f
        pill.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .start()

        ringView?.start(durationMs)

        val autoDismiss = Runnable { dismissPillNow() }
        activeToastDismissRunnable = autoDismiss
        mainHandler.postDelayed(autoDismiss, durationMs)
    }

    private class CountdownRingView(ctx: Context, private val ringColor: Int) : View(ctx) {
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(ctx, 2.2f)
            color = Color.argb(60, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor))
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(ctx, 2.2f)
            strokeCap = Paint.Cap.ROUND
            color = ringColor
        }
        private val oval = RectF()
        private var sweep = 360f
        private var anim: ValueAnimator? = null

        fun start(durationMs: Long) {
            anim?.cancel()
            anim = ValueAnimator.ofFloat(360f, 0f).apply {
                duration = durationMs
                interpolator = LinearInterpolator()
                addUpdateListener {
                    sweep = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stop() {
            anim?.cancel()
            anim = null
        }

        override fun onDetachedFromWindow() {
            stop()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val pad = trackPaint.strokeWidth
            oval.set(pad, pad, width - pad, height - pad)
            canvas.drawOval(oval, trackPaint)
            canvas.drawArc(oval, -90f, sweep, false, arcPaint)
        }
    }

    // ==================== 3. HEART / STAR REACTION SPARK BURST ====================

    fun burstSparks(anchorView: View, color: Int, count: Int = 10) {
        val ctx = anchorView.context
        anchorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        anchorView.animate().cancel()
        anchorView.scaleX = 0.72f
        anchorView.scaleY = 0.72f
        anchorView.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(2.6f))
            .start()

        val host = findOverlayHost(anchorView) ?: return
        val loc = IntArray(2)
        val hostLoc = IntArray(2)
        anchorView.getLocationInWindow(loc)
        host.getLocationInWindow(hostLoc)
        val cx = (loc[0] - hostLoc[0]) + anchorView.width / 2f
        val cy = (loc[1] - hostLoc[1]) + anchorView.height / 2f

        val sizePx = dp(ctx, 96)
        val sparkView = SparkBurstView(ctx, color, count).apply {
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
            x = cx - sizePx / 2f
            y = cy - sizePx / 2f
        }
        host.addView(sparkView)
        sparkView.play {
            try { host.removeView(sparkView) } catch (_: Throwable) {}
        }
    }

    private class SparkBurstView(ctx: Context, private val color: Int, count: Int) : View(ctx) {
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf(ctx, 2f)
        }
        private val angles = FloatArray(count) { i -> (i.toFloat() / count) * (Math.PI.toFloat() * 2f) }
        private val distMul = FloatArray(count) { i -> if (i % 2 == 0) 1f else 0.72f }
        private var t = 0f
        private var anim: ValueAnimator? = null

        init {
            isClickable = false
            isFocusable = false
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        fun play(onDone: () -> Unit) {
            anim?.cancel()
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 360L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    t = it.animatedValue as Float
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) { onDone() }
                    override fun onAnimationCancel(animation: Animator) { onDone() }
                })
                start()
            }
        }

        override fun onDetachedFromWindow() {
            anim?.cancel()
            anim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val maxR = min(cx, cy) * 0.84f
            val alpha = ((1f - t) * 240f).toInt().coerceIn(0, 240)

            // Soft expanding halo ring
            if (t < 0.72f) {
                val rAlpha = ((1f - t / 0.72f) * 165f).toInt().coerceIn(0, 165)
                ringPaint.color = Color.argb(rAlpha, Color.red(color), Color.green(color), Color.blue(color))
                canvas.drawCircle(cx, cy, maxR * 0.62f * t, ringPaint)
            }

            dotPaint.color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
            val baseRad = dpf(context, 3.2f) * (1f - t * 0.65f)
            for (i in angles.indices) {
                val r = maxR * distMul[i] * t
                val x = cx + cos(angles[i].toDouble()).toFloat() * r
                val y = cy + sin(angles[i].toDouble()).toFloat() * r
                canvas.drawCircle(x, y, baseRad, dotPaint)
            }
        }
    }

    // ==================== 4. "+Q" FLY-TO-MINI-PLAYER GLOWING ORB ====================

    fun flyDotToTarget(
        sourceView: View,
        targetView: View?,
        color: Int = Color.parseColor("#1DB954")
    ) {
        val ctx = sourceView.context
        val host = findOverlayHost(sourceView) ?: return
        val sLoc = IntArray(2)
        val hLoc = IntArray(2)
        sourceView.getLocationInWindow(sLoc)
        host.getLocationInWindow(hLoc)
        val sx = (sLoc[0] - hLoc[0]) + sourceView.width / 2f
        val sy = (sLoc[1] - hLoc[1]) + sourceView.height / 2f

        val ex: Float
        val ey: Float
        if (targetView != null && targetView.visibility == View.VISIBLE && targetView.width > 0) {
            val tLoc = IntArray(2)
            targetView.getLocationInWindow(tLoc)
            ex = (tLoc[0] - hLoc[0]) + targetView.width / 2f
            ey = (tLoc[1] - hLoc[1]) + targetView.height / 2f
        } else {
            ex = host.width / 2f
            ey = host.height - dp(ctx, 88).toFloat()
        }

        val dotSize = dp(ctx, 11)
        val orb = View(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(dotSize, dotSize)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(dp(ctx, 1), Color.WHITE)
            }
            x = sx - dotSize / 2f
            y = sy - dotSize / 2f
        }
        host.addView(orb)

        // Quadratic Bezier control point slightly arched upward
        val ctrlX = (sx + ex) * 0.5f - dp(ctx, 26)
        val ctrlY = min(sy, ey) - dp(ctx, 56)

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340L
            interpolator = DecelerateInterpolator()
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                val inv = 1f - t
                val bx = inv * inv * sx + 2f * inv * t * ctrlX + t * t * ex
                val by = inv * inv * sy + 2f * inv * t * ctrlY + t * t * ey
                orb.x = bx - dotSize / 2f
                orb.y = by - dotSize / 2f
                val sc = 1.15f - t * 0.45f
                orb.scaleX = sc
                orb.scaleY = sc
                orb.alpha = if (t > 0.82f) (1f - (t - 0.82f) / 0.18f) else 1f
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    try { host.removeView(orb) } catch (_: Throwable) {}
                    targetView?.let { tgt ->
                        if (tgt.visibility == View.VISIBLE) {
                            tgt.animate().cancel()
                            tgt.animate().scaleX(1.035f).scaleY(1.035f).setDuration(90L).withEndAction {
                                tgt.animate().scaleX(1f).scaleY(1f).setDuration(140L).setInterpolator(OvershootInterpolator(1.6f)).start()
                            }.start()
                        }
                    }
                }
            })
            start()
        }
    }

    // ==================== 5. LIVE 3-BAR EQUALIZER (0% ALLOC, AUTO-STOP!) ====================

    class LiveEqBarsView(ctx: Context, barColor: Int) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = barColor
        }
        private val rect = RectF()
        private var phase = 0f
        private var anim: ValueAnimator? = null
        var isPlayingLive: Boolean = true
            set(value) {
                if (field == value) return
                field = value
                syncState()
            }

        private fun syncState() {
            val run = isAttachedToWindow && visibility == VISIBLE && isPlayingLive
            if (run) {
                if (anim == null) {
                    anim = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
                        duration = 760L
                        repeatCount = ValueAnimator.INFINITE
                        interpolator = LinearInterpolator()
                        addUpdateListener {
                            phase = it.animatedValue as Float
                            invalidate()
                        }
                        start()
                    }
                } else if (anim?.isRunning == false) {
                    anim?.start()
                }
            } else {
                anim?.cancel()
                anim = null
                invalidate()
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            syncState()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            syncState()
        }

        override fun onDetachedFromWindow() {
            anim?.cancel()
            anim = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 2f || h <= 2f) return
            val barW = w * 0.24f
            val gap = (w - barW * 3f) / 2f
            val rad = barW * 0.5f

            val h1 = if (isPlayingLive) (0.34f + 0.58f * abs(sin(phase.toDouble())).toFloat()) else 0.35f
            val h2 = if (isPlayingLive) (0.38f + 0.60f * abs(sin((phase + 1.15f).toDouble())).toFloat()) else 0.72f
            val h3 = if (isPlayingLive) (0.30f + 0.62f * abs(sin((phase + 2.30f).toDouble())).toFloat()) else 0.48f

            rect.set(0f, h * (1f - h1), barW, h)
            canvas.drawRoundRect(rect, rad, rad, paint)
            rect.set(barW + gap, h * (1f - h2), barW * 2f + gap, h)
            canvas.drawRoundRect(rect, rad, rad, paint)
            rect.set((barW + gap) * 2f, h * (1f - h3), w, h)
            canvas.drawRoundRect(rect, rad, rad, paint)
        }
    }

    // ==================== 6. PLAY / PAUSE SMOOTH MORPH ====================

    fun morphPlayPause(iv: ImageView, targetResId: Int) {
        val last = lastMorphResMap[iv]
        if (last == targetResId) return
        lastMorphResMap[iv] = targetResId
        if (last == null) {
            iv.setImageResource(targetResId)
            return
        }
        iv.animate().cancel()
        iv.animate()
            .scaleX(0.62f)
            .scaleY(0.62f)
            .rotationBy(28f)
            .alpha(0.35f)
            .setDuration(75L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                iv.setImageResource(targetResId)
                iv.rotation = -22f
                iv.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .rotation(0f)
                    .alpha(1f)
                    .setDuration(145L)
                    .setInterpolator(OvershootInterpolator(1.6f))
                    .start()
            }
            .start()
    }

    // ==================== 7. ROLLING ODOMETER COUNTER (EXAM TIMER) ====================

    fun updateRollingText(tv: TextView, newText: String) {
        val old = tv.text?.toString() ?: ""
        if (old == newText) return
        if (old.isEmpty() || !tv.isAttachedToWindow) {
            tv.text = newText
            return
        }
        val shift = dpf(tv.context, 9f)
        tv.animate().cancel()
        tv.animate()
            .translationY(-shift)
            .alpha(0f)
            .setDuration(85L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                tv.text = newText
                tv.translationY = shift
                tv.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(135L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    // ==================== 8. SMOOTH HEIGHT ACCORDION (SETTINGS) ====================

    fun toggleSmoothAccordion(body: View, chevron: View?, expand: Boolean) {
        chevron?.animate()?.cancel()
        chevron?.animate()
            ?.rotation(if (expand) 180f else 0f)
            ?.setDuration(210L)
            ?.setInterpolator(DecelerateInterpolator())
            ?.start()

        activeAccordionAnimMap[body]?.cancel()

        if (expand) {
            val parentW = (body.parent as? View)?.width?.takeIf { it > 0 }
                ?: (body.resources.displayMetrics.widthPixels - dp(body.context, 48))
            body.measure(
                View.MeasureSpec.makeMeasureSpec(parentW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val targetH = body.measuredHeight.coerceAtLeast(1)
            body.layoutParams.height = 0
            body.alpha = 0f
            body.visibility = View.VISIBLE
            val anim = ValueAnimator.ofInt(0, targetH).apply {
                duration = 230L
                interpolator = DecelerateInterpolator()
                addUpdateListener { a ->
                    body.layoutParams.height = a.animatedValue as Int
                    body.alpha = a.animatedFraction
                    body.requestLayout()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        body.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        body.alpha = 1f
                        body.requestLayout()
                    }
                })
            }
            activeAccordionAnimMap[body] = anim
            anim.start()
        } else {
            val startH = body.height.takeIf { it > 0 } ?: run {
                body.visibility = View.GONE
                return
            }
            val anim = ValueAnimator.ofInt(startH, 0).apply {
                duration = 190L
                interpolator = DecelerateInterpolator()
                addUpdateListener { a ->
                    body.layoutParams.height = a.animatedValue as Int
                    body.alpha = 1f - a.animatedFraction
                    body.requestLayout()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        body.visibility = View.GONE
                        body.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                        body.alpha = 1f
                    }
                })
            }
            activeAccordionAnimMap[body] = anim
            anim.start()
        }
    }

    // ==================== 9. LIQUID SLIDING BOTTOM NAV INDICATOR ====================

    fun ensureLiquidNavPill(
        capsuleLinear: LinearLayout,
        pillColor: Int,
        pillWidthDp: Int = 26,
        pillHeightDp: Int = 3,
        topMarginDp: Int = 2
    ): View? {
        val parent = capsuleLinear.parent as? ViewGroup ?: return null
        val existing = parent.findViewWithTag<View>("nova_liquid_nav_pill")
        if (existing != null) return existing

        val ctx = capsuleLinear.context
        val idx = parent.indexOfChild(capsuleLinear)
        val origLp = capsuleLinear.layoutParams
        parent.removeViewAt(idx)

        val wrap = FrameLayout(ctx).apply {
            layoutParams = origLp
            clipChildren = false
            clipToPadding = false
        }
        capsuleLinear.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            origLp.height
        )
        val pill = View(ctx).apply {
            tag = "nova_liquid_nav_pill"
            layoutParams = FrameLayout.LayoutParams(dp(ctx, pillWidthDp), dp(ctx, pillHeightDp), Gravity.TOP or Gravity.START).apply {
                topMargin = dp(ctx, topMarginDp)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 3).toFloat()
                setColor(pillColor)
            }
            alpha = 0f
            elevation = dp(ctx, 16).toFloat()
        }
        wrap.addView(capsuleLinear)
        wrap.addView(pill)
        parent.addView(wrap, idx)
        return pill
    }

    fun slideLiquidPill(
        pillView: View,
        targetSlot: View,
        barParent: View
    ) {
        val runSlide = {
            if (targetSlot.width > 0 && pillView.width > 0) {
                val targetX = targetSlot.left + (targetSlot.width - pillView.width) / 2f
                if (pillView.alpha < 0.1f) {
                    pillView.translationX = targetX
                    pillView.alpha = 1f
                } else {
                    pillView.animate().cancel()
                    pillView.animate()
                        .translationX(targetX)
                        .scaleX(1.38f)
                        .setDuration(140L)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction {
                            pillView.animate()
                                .scaleX(1f)
                                .setDuration(130L)
                                .setInterpolator(OvershootInterpolator(1.4f))
                                .start()
                        }
                        .start()
                }
            }
        }
        if (targetSlot.width > 0 && pillView.width > 0) {
            runSlide()
        } else {
            barParent.post { runSlide() }
        }
    }

    // ==================== 10. ELASTIC TELEGRAM SWIPE-RIGHT-TO-QUEUE ====================

    @SuppressLint("ClickableViewAccessibility")
    fun attachSwipeToQueue(row: View, onSwipeQueue: () -> Unit) {
        val ctx = row.context
        val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        val triggerPx = dpf(ctx, 42f)
        val maxPullPx = dpf(ctx, 62f)

        var downX = 0f
        var downY = 0f
        var swiping = false
        var crossed = false

        row.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    swiping = false
                    crossed = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!swiping && dx > slop && dx > abs(dy) * 1.45f) {
                        swiping = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (swiping) {
                        val pull = (dx * 0.48f).coerceIn(0f, maxPullPx)
                        v.translationX = pull
                        if (!crossed && pull >= triggerPx) {
                            crossed = true
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (swiping) {
                        val shouldFire = crossed && ev.actionMasked == MotionEvent.ACTION_UP
                        swiping = false
                        crossed = false
                        v.animate().cancel()
                        v.animate()
                            .translationX(0f)
                            .setDuration(210L)
                            .setInterpolator(OvershootInterpolator(1.35f))
                            .start()
                        if (shouldFire) onSwipeQueue()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    // ==================== 11. LIGHTWEIGHT STAGGERED ENTRANCE ====================

    fun staggerReveal(container: ViewGroup, maxItems: Int = 7) {
        val limit = min(container.childCount, maxItems)
        for (i in 0 until limit) {
            val child = container.getChildAt(i)
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = dpf(container.context, 12f)
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i * 22L)
                .setDuration(175L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }
}

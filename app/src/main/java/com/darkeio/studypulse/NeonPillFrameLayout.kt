package com.darkeio.studypulse

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout

class NeonPillFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var showTopHandle = true
    private var glowActive = false
    private var glowAngle = 0f
    private var lastFrameMs = 0L
    private var glowAnimator: ValueAnimator? = null

    private val bgRect = RectF()
    private val handleRect = RectF()
    private val sweepMatrix = Matrix()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val midGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val crispBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val handleBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E60B1829")
        style = Paint.Style.FILL
    }
    private val handleBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.FILL
    }

    init {
        setWillNotDraw(false)
    }

    fun setShowTopHandle(show: Boolean) {
        if (showTopHandle != show) {
            showTopHandle = show
            invalidate()
        }
    }

    fun setGlowActive(active: Boolean) {
        if (glowActive == active) return
        glowActive = active
        if (active && visibility == VISIBLE) {
            startGlowAnim()
        } else {
            stopGlowAnim()
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (glowActive && visibility == VISIBLE) startGlowAnim()
    }

    override fun onDetachedFromWindow() {
        stopGlowAnim()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && glowActive) {
            startGlowAnim()
        } else {
            stopGlowAnim()
        }
    }

    private fun startGlowAnim() {
        if (glowAnimator?.isRunning == true) return
        glowAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val now = System.currentTimeMillis()
                // Throttled to ~24 FPS so phone never lags or heats up
                if (now - lastFrameMs >= 42L) {
                    lastFrameMs = now
                    glowAngle = anim.animatedValue as Float
                    invalidate()
                }
            }
            start()
        }
    }

    private fun stopGlowAnim() {
        glowAnimator?.cancel()
        glowAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val d = resources.displayMetrics.density
        val inset = 5f * d
        bgRect.set(inset, inset, w - inset, h - inset)
        val radius = bgRect.height() / 2f

        // Deep glass dark interior
        fillPaint.shader = LinearGradient(
            bgRect.left, 0f, bgRect.right, 0f,
            intArrayOf(
                Color.parseColor("#EE071933"),
                Color.parseColor("#F0081426"),
                Color.parseColor("#EE121926"),
                Color.parseColor("#EE211A14")
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(bgRect, radius, radius, fillPaint)

        // Subtle glass highlight
        sheenPaint.shader = LinearGradient(
            0f, bgRect.top, 0f, bgRect.top + bgRect.height() * 0.55f,
            Color.parseColor("#2E93C5FD"),
            Color.parseColor("#00000000"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(bgRect, radius, radius, sheenPaint)

        val borderShader: Shader = if (glowActive) {
            // Live rotating neon pulse border when music/timer/charging is active
            SweepGradient(
                w / 2f, h / 2f,
                intArrayOf(
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#60A5FA"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#FDE047"),
                    Color.parseColor("#0EA5E9"),
                    Color.parseColor("#38BDF8")
                ),
                null
            ).also { sg ->
                sweepMatrix.reset()
                sweepMatrix.setRotate(glowAngle, w / 2f, h / 2f)
                sg.setLocalMatrix(sweepMatrix)
            }
        } else {
            // Calm static blue-gold neon border when idle (0% CPU)
            LinearGradient(
                bgRect.left, 0f, bgRect.right, 0f,
                intArrayOf(
                    Color.parseColor("#0EA5E9"),
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#60A5FA"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#FDE047")
                ),
                floatArrayOf(0f, 0.28f, 0.58f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        outerGlowPaint.shader = borderShader
        outerGlowPaint.strokeWidth = if (glowActive) 9.0f * d else 7.0f * d
        outerGlowPaint.alpha = if (glowActive) 95 else 52
        canvas.drawRoundRect(bgRect, radius, radius, outerGlowPaint)

        midGlowPaint.shader = borderShader
        midGlowPaint.strokeWidth = if (glowActive) 4.6f * d else 3.8f * d
        midGlowPaint.alpha = if (glowActive) 155 else 110
        canvas.drawRoundRect(bgRect, radius, radius, midGlowPaint)

        crispBorderPaint.shader = borderShader
        crispBorderPaint.strokeWidth = 1.9f * d
        crispBorderPaint.alpha = 255
        canvas.drawRoundRect(bgRect, radius, radius, crispBorderPaint)

        // Top drag handle bar
        if (showTopHandle && w > 120f * d) {
            val cx = w / 2f
            val boxW = 36f * d
            val boxH = 10f * d
            val boxTop = bgRect.top - 2f * d
            handleRect.set(cx - boxW / 2f, boxTop, cx + boxW / 2f, boxTop + boxH)
            canvas.drawRoundRect(handleRect, boxH / 2f, boxH / 2f, handleBoxPaint)

            val barW = 20f * d
            val barH = 3.2f * d
            val barTop = boxTop + (boxH - barH) / 2f
            handleRect.set(cx - barW / 2f, barTop, cx + barW / 2f, barTop + barH)
            canvas.drawRoundRect(handleRect, barH / 2f, barH / 2f, handleBarPaint)
        }

        super.onDraw(canvas)
    }
}

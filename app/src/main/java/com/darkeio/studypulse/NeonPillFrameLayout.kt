package com.darkeio.studypulse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.widget.FrameLayout

class NeonPillFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var showTopHandle = true

    private val bgRect = RectF()
    private val handleRect = RectF()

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

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val d = resources.displayMetrics.density
        val inset = 5f * d
        bgRect.set(inset, inset, w - inset, h - inset)
        val radius = bgRect.height() / 2f

        // Deep glass dark interior with subtle left blue & right amber tint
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

        // Soft glossy glass reflection on upper half
        sheenPaint.shader = LinearGradient(
            0f, bgRect.top, 0f, bgRect.top + bgRect.height() * 0.55f,
            Color.parseColor("#2E93C5FD"),
            Color.parseColor("#00000000"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(bgRect, radius, radius, sheenPaint)

        // Dual-tone neon border shader: Electric Blue (left) -> Cyan -> Warm Amber/Gold (right)
        val borderColors = intArrayOf(
            Color.parseColor("#0EA5E9"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#60A5FA"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#FDE047")
        )
        val borderStops = floatArrayOf(0f, 0.28f, 0.58f, 0.84f, 1f)

        val glowShader = LinearGradient(
            bgRect.left, 0f, bgRect.right, 0f,
            borderColors, borderStops, Shader.TileMode.CLAMP
        )

        outerGlowPaint.shader = glowShader
        outerGlowPaint.strokeWidth = 7.5f * d
        outerGlowPaint.alpha = 55
        canvas.drawRoundRect(bgRect, radius, radius, outerGlowPaint)

        midGlowPaint.shader = glowShader
        midGlowPaint.strokeWidth = 4.0f * d
        midGlowPaint.alpha = 115
        canvas.drawRoundRect(bgRect, radius, radius, midGlowPaint)

        crispBorderPaint.shader = glowShader
        crispBorderPaint.strokeWidth = 1.8f * d
        crispBorderPaint.alpha = 255
        canvas.drawRoundRect(bgRect, radius, radius, crispBorderPaint)

        // Top center mini drag handle pill (like reference UI)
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

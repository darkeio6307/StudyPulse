package com.darkeio.studypulse

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

class MusicBeatView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val barCount = 7
    private var phase = 0f
    private var isActive = false
    private var animator: ValueAnimator? = null

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun setActive(active: Boolean) {
        if (isActive == active) return
        isActive = active
        if (active) startAnim() else stopAnim()
        invalidate()
    }

    private fun startAnim() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnim() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stopAnim()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        barPaint.shader = LinearGradient(
            0f, h, 0f, 0f,
            Color.parseColor("#2563EB"),
            Color.parseColor("#38BDF8"),
            Shader.TileMode.CLAMP
        )

        val gap = w * 0.055f
        val barWidth = (w - gap * (barCount - 1)) / barCount
        val radius = barWidth / 2f

        for (i in 0 until barCount) {
            val wave = if (isActive) {
                (sin(phase + i * 0.95f) + 1f) * 0.5f * 0.72f + 0.25f
            } else {
                0.22f
            }
            val barH = (h * wave).coerceAtLeast(barWidth)
            val left = i * (barWidth + gap)
            val top = (h - barH) / 2f
            canvas.drawRoundRect(left, top, left + barWidth, top + barH, radius, radius, barPaint)
        }
    }
}

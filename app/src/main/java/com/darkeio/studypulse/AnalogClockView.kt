package com.darkeio.studypulse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class AnalogClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6061121")
        style = Paint.Style.FILL
    }
    private val ringGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val secondHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FBBF24")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        style = Paint.Style.FILL
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startClock()
    }

    override fun onDetachedFromWindow() {
        stopClock()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) startClock() else stopClock()
    }

    private fun startClock() {
        if (running) return
        running = true
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun stopClock() {
        running = false
        handler.removeCallbacks(ticker)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) / 2f - 4f

        // Dark clock face
        canvas.drawCircle(cx, cy, r, dialPaint)

        // Cyan-to-Gold dual glowing ring
        val ringShader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            intArrayOf(
                Color.parseColor("#38BDF8"),
                Color.parseColor("#60A5FA"),
                Color.parseColor("#FBBF24")
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        ringGlowPaint.shader = ringShader
        ringGlowPaint.strokeWidth = r * 0.16f
        ringGlowPaint.alpha = 85
        canvas.drawCircle(cx, cy, r - 1f, ringGlowPaint)

        ringPaint.shader = ringShader
        ringPaint.strokeWidth = r * 0.075f
        ringPaint.alpha = 255
        canvas.drawCircle(cx, cy, r - 1f, ringPaint)

        // 12 hour markers
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val isMajor = i % 3 == 0
            val outer = r * 0.84f
            val inner = if (isMajor) r * 0.67f else r * 0.74f
            tickPaint.strokeWidth = if (isMajor) r * 0.06f else r * 0.035f
            tickPaint.alpha = if (isMajor) 230 else 135
            canvas.drawLine(
                cx + cos(angle).toFloat() * inner,
                cy + sin(angle).toFloat() * inner,
                cx + cos(angle).toFloat() * outer,
                cy + sin(angle).toFloat() * outer,
                tickPaint
            )
        }

        // Live time angles
        val cal = Calendar.getInstance()
        val sec = cal.get(Calendar.SECOND)
        val minVal = cal.get(Calendar.MINUTE) + sec / 60f
        val hrVal = (cal.get(Calendar.HOUR) % 12) + minVal / 60f

        val hrAngle = Math.toRadians((hrVal * 30f - 90f).toDouble())
        val minAngle = Math.toRadians((minVal * 6f - 90f).toDouble())
        val secAngle = Math.toRadians((sec * 6f - 90f).toDouble())

        // Hour hand
        handPaint.strokeWidth = r * 0.095f
        canvas.drawLine(
            cx, cy,
            cx + cos(hrAngle).toFloat() * (r * 0.46f),
            cy + sin(hrAngle).toFloat() * (r * 0.46f),
            handPaint
        )

        // Minute hand
        handPaint.strokeWidth = r * 0.07f
        canvas.drawLine(
            cx, cy,
            cx + cos(minAngle).toFloat() * (r * 0.68f),
            cy + sin(minAngle).toFloat() * (r * 0.68f),
            handPaint
        )

        // Golden second hand
        secondHandPaint.strokeWidth = r * 0.045f
        canvas.drawLine(
            cx, cy,
            cx + cos(secAngle).toFloat() * (r * 0.74f),
            cy + sin(secAngle).toFloat() * (r * 0.74f),
            secondHandPaint
        )

        // Center pin
        canvas.drawCircle(cx, cy, r * 0.085f, centerDotPaint)
    }
}

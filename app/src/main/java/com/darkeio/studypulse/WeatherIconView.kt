package com.darkeio.studypulse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class WeatherIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var weatherCode = 2
    private var isDay = false

    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FACC15")
        style = Paint.Style.FILL
    }
    private val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B1626")
        style = Paint.Style.FILL
    }
    private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        style = Paint.Style.FILL
    }
    private val cloudShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.FILL
    }
    private val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val cloudBaseRect = RectF()

    fun updateWeather(code: Int, day: Boolean) {
        weatherCode = code
        isDay = day
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val u = minOf(w, h) / 100f
        val isClear = weatherCode == 0
        val isRain = weatherCode in 51..99

        // Sun or Crescent Moon
        if (isDay) {
            val sx = if (isClear) w * 0.50f else w * 0.60f
            val sy = if (isClear) h * 0.50f else h * 0.34f
            val sr = if (isClear) 28f * u else 20f * u
            canvas.drawCircle(sx, sy, sr, sunPaint)
        } else {
            val mx = if (isClear) w * 0.50f else w * 0.60f
            val my = if (isClear) h * 0.50f else h * 0.34f
            val mr = if (isClear) 26f * u else 20f * u
            canvas.drawCircle(mx, my, mr, sunPaint)
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.28f, mr * 0.78f, moonCutPaint)
        }

        if (!isClear) {
            // Crisp white layered cloud (matches reference UI)
            val cy = if (isRain) h * 0.56f else h * 0.64f
            canvas.drawCircle(w * 0.36f, cy - 8f * u, 18f * u, cloudShadowPaint)
            canvas.drawCircle(w * 0.54f, cy - 13f * u, 21f * u, cloudPaint)
            canvas.drawCircle(w * 0.36f, cy - 10f * u, 17f * u, cloudPaint)
            canvas.drawCircle(w * 0.68f, cy - 4f * u, 14f * u, cloudPaint)
            cloudBaseRect.set(w * 0.20f, cy - 4f * u, w * 0.80f, cy + 16f * u)
            canvas.drawRoundRect(cloudBaseRect, 12f * u, 12f * u, cloudPaint)
        }

        if (isRain) {
            rainPaint.strokeWidth = 4.5f * u
            val topY = h * 0.76f
            val botY = h * 0.92f
            canvas.drawLine(w * 0.34f, topY, w * 0.29f, botY, rainPaint)
            canvas.drawLine(w * 0.50f, topY, w * 0.45f, botY, rainPaint)
            canvas.drawLine(w * 0.66f, topY, w * 0.61f, botY, rainPaint)
        }
    }
}

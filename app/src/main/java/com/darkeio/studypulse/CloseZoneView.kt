package com.darkeio.studypulse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class CloseZoneView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hoveredState = false

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#55EF4444")
        style = Paint.Style.FILL
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E61C0A10")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EF4444")
        style = Paint.Style.STROKE
    }
    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun setHovered(hovered: Boolean) {
        super.setHovered(hovered)
        if (hoveredState == hovered) return
        hoveredState = hovered
        animate()
            .scaleX(if (hovered) 1.22f else 1f)
            .scaleY(if (hovered) 1.22f else 1f)
            .setDuration(140L)
            .start()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val baseR = minOf(width, height) * 0.36f
        val d = resources.displayMetrics.density

        glowPaint.alpha = if (hoveredState) 150 else 75
        canvas.drawCircle(cx, cy, baseR + 7f * d, glowPaint)

        bgPaint.color = if (hoveredState) Color.parseColor("#F0DC2626") else Color.parseColor("#E6190B12")
        canvas.drawCircle(cx, cy, baseR, bgPaint)

        borderPaint.strokeWidth = 2.2f * d
        canvas.drawCircle(cx, cy, baseR, borderPaint)

        val arm = baseR * 0.38f
        crossPaint.strokeWidth = 2.8f * d
        canvas.drawLine(cx - arm, cy - arm, cx + arm, cy + arm, crossPaint)
        canvas.drawLine(cx + arm, cy - arm, cx - arm, cy + arm, crossPaint)
    }
}

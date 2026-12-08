package com.darkeio.studypulse

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class CircleOverlayView(
    context: Context,
    private val onRegionSelected: (Rect) -> Unit,
    private val onCancelled: () -> Unit
) : View(context) {

    private val drawPath = Path()
    private var minX = Float.MAX_VALUE
    private var minY = Float.MAX_VALUE
    private var maxX = Float.MIN_VALUE
    private var maxY = Float.MIN_VALUE
    private var hasDrawn = false

    private val glowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6638BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 22f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val mainStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val hintBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6071426")
        style = Paint.Style.FILL
    }

    private val hintBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val hintTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        textAlign = Paint.Align.CENTER
    }

    private val hintRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#38040B16"))

        val barWidth = min(width * 0.84f, 820f)
        val left = (width - barWidth) / 2f
        hintRect.set(left, 90f, left + barWidth, 180f)
        canvas.drawRoundRect(hintRect, 45f, 45f, hintBgPaint)
        canvas.drawRoundRect(hintRect, 45f, 45f, hintBorderPaint)
        canvas.drawText(
            "Circle anything to search  •  Tap here to cancel",
            width / 2f,
            148f,
            hintTextPaint
        )

        if (hasDrawn) {
            canvas.drawPath(drawPath, glowStroke)
            canvas.drawPath(drawPath, mainStroke)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.y < 200f) {
                    onCancelled()
                    return true
                }
                drawPath.reset()
                drawPath.moveTo(event.x, event.y)
                minX = event.x
                maxX = event.x
                minY = event.y
                maxY = event.y
                hasDrawn = true
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!hasDrawn) return true
                drawPath.lineTo(event.x, event.y)
                minX = min(minX, event.x)
                maxX = max(maxX, event.x)
                minY = min(minY, event.y)
                maxY = max(maxY, event.y)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!hasDrawn) {
                    onCancelled()
                    return true
                }
                val boxW = maxX - minX
                val boxH = maxY - minY
                if (boxW < 45f || boxH < 45f) {
                    onCancelled()
                    return true
                }

                val loc = IntArray(2)
                getLocationOnScreen(loc)
                val pad = 18
                val rect = Rect(
                    (minX + loc[0] - pad).toInt().coerceAtLeast(0),
                    (minY + loc[1] - pad).toInt().coerceAtLeast(0),
                    (maxX + loc[0] + pad).toInt(),
                    (maxY + loc[1] + pad).toInt()
                )
                onRegionSelected(rect)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

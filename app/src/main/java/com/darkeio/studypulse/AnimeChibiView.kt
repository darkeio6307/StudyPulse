package com.darkeio.studypulse

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.sin

class AnimeChibiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var phase = 0f
    private var musicMode = false
    private var dragTilt = 0f
    private var animator: ValueAnimator? = null

    private val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE4D6")
        style = Paint.Style.FILL
    }
    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#88FB7185")
        style = Paint.Style.FILL
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.FILL
    }
    private val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.FILL
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#BE123C")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val outfitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E3A8A")
        style = Paint.Style.FILL
    }
    private val headphonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0EA5E9")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val earCupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0284C7")
        style = Paint.Style.FILL
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3338BDF8")
        style = Paint.Style.FILL
    }

    private val bangsPath = Path()
    private val smileRect = RectF()
    private val headphoneArc = RectF()

    fun setMusicMode(playing: Boolean) {
        if (musicMode != playing) {
            musicMode = playing
            invalidate()
        }
    }

    fun setDragTilt(degrees: Float) {
        dragTilt = degrees.coerceIn(-18f, 18f)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnim()
    }

    override fun onDetachedFromWindow() {
        stopAnim()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) startAnim() else stopAnim()
    }

    private fun startAnim() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (Math.PI * 4).toFloat()).apply {
            duration = 3600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                if (abs(dragTilt) > 0.2f) {
                    dragTilt *= 0.88f
                } else {
                    dragTilt = 0f
                }
                invalidate()
            }
            start()
        }
    }

    private fun stopAnim() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val unit = minOf(w, h) / 100f

        val speed = if (musicMode) 2.6f else 1f
        val bounceY = sin(phase * speed) * (if (musicMode) 3.4f else 1.8f) * unit
        val beatTilt = if (musicMode) sin(phase * 1.8f) * 7f else sin(phase * 0.5f) * 2.2f

        hairPaint.shader = LinearGradient(
            0f, 0f, w, h,
            Color.parseColor("#0F172A"),
            Color.parseColor("#1D4ED8"),
            Shader.TileMode.CLAMP
        )

        canvas.save()
        canvas.translate(0f, bounceY)
        canvas.rotate(beatTilt + dragTilt, cx, cy + 16f * unit)

        // Soft neon aura behind character
        canvas.drawCircle(cx, cy + 2f * unit, 38f * unit, glowPaint)

        // Back hair
        canvas.drawCircle(cx, cy + 4f * unit, 33f * unit, hairPaint)
        canvas.drawRoundRect(
            cx - 32f * unit, cy + 4f * unit,
            cx + 32f * unit, cy + 42f * unit,
            16f * unit, 16f * unit, hairPaint
        )

        // Cute hoodie shoulders
        canvas.drawRoundRect(
            cx - 22f * unit, cy + 29f * unit,
            cx + 22f * unit, cy + 48f * unit,
            14f * unit, 14f * unit, outfitPaint
        )
        strokePaint.strokeWidth = 1.6f * unit
        canvas.drawRoundRect(
            cx - 22f * unit, cy + 29f * unit,
            cx + 22f * unit, cy + 48f * unit,
            14f * unit, 14f * unit, strokePaint
        )

        // Face
        canvas.drawCircle(cx, cy + 4f * unit, 25f * unit, skinPaint)

        // Blush cheeks
        canvas.drawOval(
            cx - 19f * unit, cy + 10f * unit,
            cx - 10f * unit, cy + 15f * unit, blushPaint
        )
        canvas.drawOval(
            cx + 10f * unit, cy + 10f * unit,
            cx + 19f * unit, cy + 15f * unit, blushPaint
        )

        // Blinking anime eyes
        val blinkCycle = phase % (Math.PI * 2).toFloat()
        val isBlinking = blinkCycle > 5.85f && blinkCycle < 6.08f
        val leftEyeX = cx - 9.5f * unit
        val rightEyeX = cx + 9.5f * unit
        val eyeY = cy + 5f * unit

        if (isBlinking) {
            eyePaint.strokeWidth = 2.4f * unit
            eyePaint.style = Paint.Style.STROKE
            canvas.drawLine(leftEyeX - 5f * unit, eyeY, leftEyeX + 5f * unit, eyeY, eyePaint)
            canvas.drawLine(rightEyeX - 5f * unit, eyeY, rightEyeX + 5f * unit, eyeY, eyePaint)
            eyePaint.style = Paint.Style.FILL
        } else {
            // Left eye
            canvas.drawOval(leftEyeX - 5.5f * unit, eyeY - 6.8f * unit, leftEyeX + 5.5f * unit, eyeY + 6.8f * unit, eyePaint)
            canvas.drawCircle(leftEyeX, eyeY + 1.4f * unit, 3.6f * unit, irisPaint)
            canvas.drawCircle(leftEyeX - 1.8f * unit, eyeY - 2.6f * unit, 1.9f * unit, highlightPaint)
            canvas.drawCircle(leftEyeX + 1.8f * unit, eyeY + 2.4f * unit, 1.0f * unit, highlightPaint)

            // Right eye
            canvas.drawOval(rightEyeX - 5.5f * unit, eyeY - 6.8f * unit, rightEyeX + 5.5f * unit, eyeY + 6.8f * unit, eyePaint)
            canvas.drawCircle(rightEyeX, eyeY + 1.4f * unit, 3.6f * unit, irisPaint)
            canvas.drawCircle(rightEyeX - 1.8f * unit, eyeY - 2.6f * unit, 1.9f * unit, highlightPaint)
            canvas.drawCircle(rightEyeX + 1.8f * unit, eyeY + 2.4f * unit, 1.0f * unit, highlightPaint)
        }

        // Cute smile
        mouthPaint.strokeWidth = 2.0f * unit
        smileRect.set(cx - 4.5f * unit, cy + 12f * unit, cx + 4.5f * unit, cy + 19f * unit)
        canvas.drawArc(smileRect, 15f, 150f, false, mouthPaint)

        // Front anime bangs
        bangsPath.reset()
        bangsPath.moveTo(cx - 28f * unit, cy - 2f * unit)
        bangsPath.quadTo(cx - 20f * unit, cy - 28f * unit, cx, cy - 26f * unit)
        bangsPath.quadTo(cx + 22f * unit, cy - 28f * unit, cx + 28f * unit, cy - 2f * unit)
        bangsPath.lineTo(cx + 20f * unit, cy - 6f * unit)
        bangsPath.lineTo(cx + 12f * unit, cy - 14f * unit)
        bangsPath.lineTo(cx + 4f * unit, cy - 3f * unit)
        bangsPath.lineTo(cx - 3f * unit, cy - 14f * unit)
        bangsPath.lineTo(cx - 12f * unit, cy - 4f * unit)
        bangsPath.lineTo(cx - 20f * unit, cy - 12f * unit)
        bangsPath.close()
        canvas.drawPath(bangsPath, hairPaint)

        // Glowing cyan hairband or Headphones in Music Mode
        if (musicMode) {
            headphonePaint.strokeWidth = 4.2f * unit
            headphoneArc.set(cx - 31f * unit, cy - 29f * unit, cx + 31f * unit, cy + 28f * unit)
            canvas.drawArc(headphoneArc, 185f, 170f, false, headphonePaint)

            canvas.drawRoundRect(
                cx - 34f * unit, cy - 4f * unit,
                cx - 24f * unit, cy + 14f * unit,
                5f * unit, 5f * unit, earCupPaint
            )
            canvas.drawRoundRect(
                cx + 24f * unit, cy - 4f * unit,
                cx + 34f * unit, cy + 14f * unit,
                5f * unit, 5f * unit, earCupPaint
            )

            // Floating music spark dot
            val noteOffset = ((phase * 14f) % 16f) * unit
            canvas.drawCircle(cx + 34f * unit, cy - 14f * unit - noteOffset * 0.5f, 2.6f * unit, irisPaint)
        } else {
            // Subtle cyan hairpin
            strokePaint.strokeWidth = 2.6f * unit
            canvas.drawLine(cx + 12f * unit, cy - 15f * unit, cx + 22f * unit, cy - 11f * unit, strokePaint)
        }

        canvas.restore()
    }
}

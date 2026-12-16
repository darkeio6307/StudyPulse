package com.darkeio.studypulse

import android.annotation.SuppressLint
import android.app.Activity
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * NovaSystemUi v2.0 — Solo Leveling Hologram Interface
 * - 5 Sub-Tabs: [STATUS], [QUESTS], [LIMITS], [SHOP], [BADGES] (Achievements & Titles)
 * - 100% Custom Solo Leveling Hologram Dialogs (ZERO default grey/black AlertDialogs!)
 * - Glowing Rarity Underline Bars: Common (Grey), Rare (Blue), Epic (Yellow), Legendary (Red), Mythic (Yellow+Red Mix)
 * - Active Buffs Strip (24h Limited Buff + Permanent Low Buffs) + Extra Snowy & Snow White Controls
 * - Daily Quiz Gate (launches getnovapulse.vercel.app/quiz.html + Firebase/Deep-link live sync)
 */
object NovaSystemUi {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingEffectPhotoCallback: ((Uri) -> Unit)? = null

    fun registerEffectPhotoPicker(caller: ActivityResultCaller) =
        caller.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    caller.let {
                        if (it is Context) {
                            it.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                } catch (_: Throwable) {
                }
                pendingEffectPhotoCallback?.invoke(uri)
            }
            pendingEffectPhotoCallback = null
        }

    // ================= SOLO LEVELING HOLOGRAM DRAWABLES =================

    private class HologramBoxDrawable(
        private val accentColor: Int,
        private val secondaryColor: Int,
        private val bgTop: Int,
        private val bgBot: Int,
        private val cornerPx: Float,
        private val density: Float,
        private val frostSheen: Boolean = true
    ) : Drawable() {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.65f * density
        }
        private val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.85f * density
            color = Color.argb(65, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val accentEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#E0F2FE")
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outerPath = Path()
        private val innerPath = Path()
        private var lastW = -1
        private var lastH = -1
        private var cutPx = 12f

        private fun buildChamfer(l: Float, t: Float, r: Float, bot: Float, cut: Float, target: Path) {
            target.reset()
            target.moveTo(l + cut, t)
            target.lineTo(r - cut, t)
            target.lineTo(r, t + cut)
            target.lineTo(r, bot - cut)
            target.lineTo(r - cut, bot)
            target.lineTo(l + cut, bot)
            target.lineTo(l, bot - cut)
            target.lineTo(l, t + cut)
            target.close()
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width()
            val h = bounds.height()
            if (w <= 0 || h <= 0) return
            if (w != lastW || h != lastH) {
                lastW = w
                lastH = h
                val pad = 1.6f * density
                val l = bounds.left + pad
                val t = bounds.top + pad
                val r = bounds.right - pad
                val bot = bounds.bottom - pad
                cutPx = (cornerPx * 0.65f).coerceIn(8f * density, 14f * density)
                buildChamfer(l, t, r, bot, cutPx, outerPath)
                val inPad = 5.2f * density
                buildChamfer(
                    bounds.left + inPad,
                    bounds.top + inPad,
                    bounds.right - inPad,
                    bounds.bottom - inPad,
                    (cutPx - 3f * density).coerceAtLeast(5f * density),
                    innerPath
                )
                bgPaint.shader = LinearGradient(l, t, r, bot, bgTop, bgBot, Shader.TileMode.CLAMP)
                borderPaint.shader = LinearGradient(l, t, r, bot, accentColor, secondaryColor, Shader.TileMode.CLAMP)
                sheenPaint.shader = LinearGradient(
                    0f, t, 0f, t + 30f * density,
                    Color.argb(42, 224, 242, 254), Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            }
        }

        override fun draw(canvas: Canvas) {
            if (lastW <= 0 || lastH <= 0) {
                onBoundsChange(bounds)
                if (lastW <= 0 || lastH <= 0) return
            }
            canvas.drawPath(outerPath, bgPaint)

            if (frostSheen) {
                canvas.save()
                canvas.clipPath(outerPath)
                canvas.drawRect(
                    bounds.left.toFloat(),
                    bounds.top.toFloat(),
                    bounds.right.toFloat(),
                    bounds.top + 30f * density,
                    sheenPaint
                )
                canvas.restore()
            }

            canvas.drawPath(outerPath, borderPaint)
            canvas.drawPath(innerPath, innerBorderPaint)

            // Crisp neon corner bevels hugging the exact 45-deg chamfers (ZERO overhang!)
            val pad = 1.6f * density
            val l = bounds.left + pad
            val t = bounds.top + pad
            val r = bounds.right - pad
            val bot = bounds.bottom - pad
            val c = cutPx
            val wing = 11f * density

            // Top-left bevel highlight
            canvas.drawLine(l, t + c + wing * 0.5f, l, t + c, accentEdgePaint)
            canvas.drawLine(l, t + c, l + c, t, accentEdgePaint)
            canvas.drawLine(l + c, t, l + c + wing, t, accentEdgePaint)

            // Top-right bevel highlight
            canvas.drawLine(r - c - wing, t, r - c, t, accentEdgePaint)
            canvas.drawLine(r - c, t, r, t + c, accentEdgePaint)
            canvas.drawLine(r, t + c, r, t + c + wing * 0.5f, accentEdgePaint)

            // Bottom-left bevel highlight
            canvas.drawLine(l, bot - c - wing * 0.5f, l, bot - c, accentEdgePaint)
            canvas.drawLine(l, bot - c, l + c, bot, accentEdgePaint)
            canvas.drawLine(l + c, bot, l + c + wing, bot, accentEdgePaint)

            // Bottom-right bevel highlight
            canvas.drawLine(r - c - wing, bot, r - c, bot, accentEdgePaint)
            canvas.drawLine(r - c, bot, r, bot - c, accentEdgePaint)
            canvas.drawLine(r, bot - c, r, bot - c - wing * 0.5f, accentEdgePaint)
        }

        override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha; borderPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { bgPaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class RankHexDrawable(
        private val rankCode: String,
        private val accentColor: Int,
        private val density: Float
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(56, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
            color = accentColor
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE047")
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val rad = minOf(b.width(), b.height()) * 0.45f
            val hex = Path()
            for (i in 0..5) {
                val ang = (PI / 3.0) * i - (PI / 2.0)
                val px = cx + (rad * cos(ang)).toFloat()
                val py = cy + (rad * sin(ang)).toFloat()
                if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            canvas.drawPath(hex, fillPaint)
            canvas.drawPath(hex, strokePaint)

            textPaint.textSize = rad * 0.92f
            val fmL = textPaint.fontMetrics
            canvas.drawText(rankCode, cx, (cy - rad * 0.12f) - (fmL.ascent + fmL.descent) / 2f, textPaint)

            subPaint.textSize = rad * 0.25f
            val fmS = subPaint.fontMetrics
            canvas.drawText("RANK", cx, (cy + rad * 0.48f) - (fmS.ascent + fmS.descent) / 2f, subPaint)
        }

        override fun setAlpha(alpha: Int) { fillPaint.alpha = alpha; strokePaint.alpha = alpha; textPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { strokePaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class HoloButtonDrawable(
        private val cStart: Int,
        private val cEnd: Int,
        private val strokeColor: Int,
        private val density: Float,
        private val cutDp: Float = 10f
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
            color = strokeColor
        }
        private val path = Path()
        private var lastW = -1
        private var lastH = -1

        private fun rebuild(b: Rect) {
            lastW = b.width(); lastH = b.height()
            if (lastW <= 0 || lastH <= 0) return
            val pad = 1.2f * density
            val l = b.left + pad; val t = b.top + pad; val r = b.right - pad; val bot = b.bottom - pad
            val cut = (cutDp * density).coerceAtMost(minOf(r - l, bot - t) * 0.36f)
            path.reset()
            path.moveTo(l + cut, t); path.lineTo(r - cut, t); path.lineTo(r, t + cut)
            path.lineTo(r, bot - cut); path.lineTo(r - cut, bot); path.lineTo(l + cut, bot)
            path.lineTo(l, bot - cut); path.lineTo(l, t + cut); path.close()

            fillPaint.shader = LinearGradient(l, t, r, bot, cStart, cEnd, Shader.TileMode.CLAMP)
            glossPaint.shader = LinearGradient(
                0f, t, 0f, t + (bot - t) * 0.52f,
                Color.argb(54, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }

        override fun onBoundsChange(bounds: Rect) { super.onBoundsChange(bounds); rebuild(bounds) }

        override fun draw(canvas: Canvas) {
            if (bounds.width() != lastW || bounds.height() != lastH) rebuild(bounds)
            if (lastW <= 0 || lastH <= 0) return
            canvas.drawPath(path, fillPaint)
            canvas.save(); canvas.clipPath(path)
            canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.top + lastH * 0.52f, glossPaint)
            canvas.restore()
            canvas.drawPath(path, borderPaint)
        }

        override fun setAlpha(alpha: Int) { fillPaint.alpha = alpha; borderPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { fillPaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class ShopCardFrameDrawable(
        private val accentColor: Int,
        private val glowColor: Int,
        private val rarityStart: Int,
        private val rarityEnd: Int,
        private val density: Float,
        private val dimmed: Boolean = false
    ) : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * density
        }
        private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * density
            color = Color.argb(66, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val rarityLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val outerPath = Path()
        private val innerPath = Path()
        private var lastW = -1
        private var lastH = -1

        private fun buildCut(l: Float, t: Float, r: Float, bot: Float, cut: Float, target: Path) {
            target.reset()
            target.moveTo(l + cut, t); target.lineTo(r - cut, t); target.lineTo(r, t + cut)
            target.lineTo(r, bot - cut); target.lineTo(r - cut, bot); target.lineTo(l + cut, bot)
            target.lineTo(l, bot - cut); target.lineTo(l, t + cut); target.close()
        }

        private fun rebuild(b: Rect) {
            lastW = b.width(); lastH = b.height()
            if (lastW <= 0 || lastH <= 0) return
            val pad = 1.6f * density
            val l = b.left + pad; val t = b.top + pad; val r = b.right - pad; val bot = b.bottom - pad
            val cut = 14f * density
            buildCut(l, t, r, bot, cut, outerPath)
            buildCut(l + 4.5f * density, t + 4.5f * density, r - 4.5f * density, bot - 4.5f * density, 10f * density, innerPath)

            bgPaint.shader = LinearGradient(
                l, t, r, bot,
                if (dimmed) intArrayOf(Color.parseColor("#E0060F20"), Color.parseColor("#E8030814"), Color.parseColor("#E0050C1B"))
                else intArrayOf(Color.parseColor("#F0091B3A"), Color.parseColor("#F5040D1E"), Color.parseColor("#F006152D")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            borderPaint.shader = LinearGradient(l, t, r, bot, if (dimmed) Color.parseColor("#475569") else accentColor, if (dimmed) Color.parseColor("#334155") else glowColor, Shader.TileMode.CLAMP)
            auraPaint.shader = RadialGradient(
                b.exactCenterX(), t + lastH * 0.36f, lastW * 0.62f,
                Color.argb(if (dimmed) 28 else 68, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            rarityLinePaint.shader = LinearGradient(l + cut, bot, r - cut, bot, rarityStart, rarityEnd, Shader.TileMode.CLAMP)
        }

        override fun onBoundsChange(bounds: Rect) { super.onBoundsChange(bounds); rebuild(bounds) }

        override fun draw(canvas: Canvas) {
            if (bounds.width() != lastW || bounds.height() != lastH) rebuild(bounds)
            if (lastW <= 0 || lastH <= 0) return
            canvas.drawPath(outerPath, bgPaint)
            canvas.save(); canvas.clipPath(outerPath)
            canvas.drawRect(bounds, auraPaint)
            // Game-style glowing bottom Rarity Tier bar!
            val barH = 4.2f * density
            canvas.drawRect(
                bounds.left.toFloat(),
                bounds.bottom - barH - 1.5f * density,
                bounds.right.toFloat(),
                bounds.bottom.toFloat(),
                rarityLinePaint
            )
            canvas.restore()
            canvas.drawPath(outerPath, borderPaint)
            canvas.drawPath(innerPath, innerPaint)
        }

        override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha; borderPaint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { bgPaint.colorFilter = cf }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class EmblemArtDrawable(
        private val kind: String,
        private val locked: Boolean = false
    ) : Drawable() {

        private fun drawSparkle(c: Canvas, x: Float, y: Float, r: Float, col: Int) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            val path = Path().apply {
                moveTo(x, y - r); lineTo(x + r * 0.28f, y - r * 0.28f)
                lineTo(x + r, y); lineTo(x + r * 0.28f, y + r * 0.28f)
                lineTo(x, y + r); lineTo(x - r * 0.28f, y + r * 0.28f)
                lineTo(x - r, y); lineTo(x - r * 0.28f, y - r * 0.28f)
                close()
            }
            c.drawPath(path, p)
        }

        private fun drawSnowflake6(c: Canvas, cx: Float, cy: Float, r: Float, mainCol: Int, subCol: Int) {
            val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.0f; strokeCap = Paint.Cap.ROUND; color = mainCol
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND; color = subCol
            }
            for (i in 0 until 6) {
                val ang = (PI / 3.0) * i - PI / 2.0
                c.drawLine(cx, cy, cx + (r * cos(ang)).toFloat(), cy + (r * sin(ang)).toFloat(), mainP)
                for (frac in floatArrayOf(0.46f, 0.72f)) {
                    val mx = cx + (r * frac * cos(ang)).toFloat()
                    val my = cy + (r * frac * sin(ang)).toFloat()
                    val br = r * (if (frac < 0.6f) 0.29f else 0.22f)
                    for (sd in intArrayOf(-1, 1)) {
                        val ba = ang + sd * (PI / 3.8)
                        c.drawLine(mx, my, mx + (br * cos(ba)).toFloat(), my + (br * sin(ba)).toFloat(), subP)
                    }
                }
            }
            c.drawCircle(cx, cy, 5.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val side = minOf(b.width(), b.height()).toFloat()
            val scale = side / 100f
            val dx = b.left + (b.width() - side) / 2f
            val dy = b.top + (b.height() - side) / 2f

            canvas.save()
            canvas.translate(dx, dy)
            canvas.scale(scale, scale)

            when (kind) {
                "extra_snowy_pack", "skin_ice", "snowflake" -> {
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, Color.argb(135, 186, 230, 253), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    drawSnowflake6(canvas, 50f, 50f, 36f, Color.parseColor("#F0F9FF"), Color.parseColor("#38BDF8"))
                    drawSparkle(canvas, 20f, 22f, 7f, Color.WHITE)
                    drawSparkle(canvas, 82f, 76f, 6f, Color.parseColor("#7DD3FC"))
                }
                "offline_boost" -> {
                    canvas.drawCircle(50f, 52f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 52f, 44f, Color.argb(115, 250, 204, 21), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    fun drawCoinStack(cx: Float, baseY: Float, count: Int, rx: Float) {
                        val sideP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(cx - rx, 0f, cx + rx, 0f, Color.parseColor("#B45309"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
                        }
                        val topP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(cx - rx, baseY - 30f, cx + rx, baseY, Color.parseColor("#FEF08A"), Color.parseColor("#D97706"), Shader.TileMode.CLAMP)
                        }
                        val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.parseColor("#FEF9C3") }
                        for (i in 0 until count) {
                            val cy = baseY - i * 10.5f
                            canvas.drawOval(RectF(cx - rx, cy - 6f, cx + rx, cy + 9f), sideP)
                            canvas.drawOval(RectF(cx - rx, cy - 10f, cx + rx, cy + 5f), topP)
                            canvas.drawOval(RectF(cx - rx, cy - 10f, cx + rx, cy + 5f), rimP)
                        }
                    }
                    drawCoinStack(36f, 74f, 4, 21f); drawCoinStack(63f, 78f, 3, 20f); drawCoinStack(52f, 44f, 1, 22f)
                    drawSparkle(canvas, 22f, 26f, 8f, Color.parseColor("#FEF08A"))
                }
                "game_pass" -> {
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, Color.argb(120, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.save(); canvas.rotate(-12f, 50f, 50f)
                    val cardR = RectF(14f, 26f, 86f, 74f)
                    canvas.drawRoundRect(cardR, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(14f, 26f, 86f, 74f, Color.parseColor("#38BDF8"), Color.parseColor("#1D4ED8"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(cardR, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#BAE6FD") })
                    canvas.drawCircle(50f, 50f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f; color = Color.parseColor("#E0F2FE") })
                    canvas.drawCircle(50f, 45f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") })
                    canvas.drawArc(RectF(39f, 52f, 61f, 67f), 180f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") })
                    canvas.restore()
                }
                "streak_shield", "lotus_shield" -> {
                    val isCrimson = kind == "lotus_shield"
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, if (isCrimson) Color.argb(125, 239, 68, 68) else Color.argb(125, 0, 229, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val shield = Path().apply {
                        moveTo(50f, 12f); lineTo(82f, 24f); lineTo(78f, 56f)
                        cubicTo(76f, 72f, 63f, 82f, 50f, 89f); cubicTo(37f, 82f, 24f, 72f, 22f, 56f); lineTo(18f, 24f); close()
                    }
                    canvas.drawPath(shield, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(20f, 12f, 80f, 89f, Color.parseColor(if (isCrimson) "#EF4444" else "#0EA5E9"), Color.parseColor(if (isCrimson) "#7F1D1D" else "#1E3A8A"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(shield, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 3.8f; color = Color.parseColor(if (isCrimson) "#FECACA" else "#BAE6FD")
                    })
                    val bolt = Path().apply { moveTo(54f, 26f); lineTo(37f, 53f); lineTo(50f, 53f); lineTo(44f, 75f); lineTo(64f, 46f); lineTo(51f, 46f); close() }
                    canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(40f, 26f, 60f, 75f, Color.WHITE, Color.parseColor(if (isCrimson) "#FDE047" else "#7DD3FC"), Shader.TileMode.CLAMP)
                    })
                }
                "skin_shadow", "shadow_eye", "title_shadow_strategist" -> {
                    canvas.drawCircle(50f, 52f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 52f, 46f, Color.argb(135, 139, 92, 246), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val hood = Path().apply {
                        moveTo(50f, 11f); cubicTo(74f, 16f, 84f, 42f, 86f, 86f); lineTo(14f, 86f); cubicTo(16f, 42f, 26f, 16f, 50f, 11f); close()
                    }
                    canvas.drawPath(hood, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(50f, 12f, 50f, 86f, Color.parseColor("#4C1D95"), Color.parseColor("#0F0720"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(hood, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.8f; color = Color.parseColor("#C084FC") })
                    val face = Path().apply { moveTo(50f, 24f); cubicTo(64f, 30f, 67f, 52f, 50f, 68f); cubicTo(33f, 52f, 36f, 30f, 50f, 24f); close() }
                    canvas.drawPath(face, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#05030D") })
                    val eyeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF") }
                    canvas.drawPath(Path().apply { moveTo(38f, 45f); lineTo(47f, 48f); lineTo(40f, 51f); close() }, eyeP)
                    canvas.drawPath(Path().apply { moveTo(62f, 45f); lineTo(53f, 48f); lineTo(60f, 51f); close() }, eyeP)
                }
                "sunrise" -> {
                    canvas.drawCircle(50f, 54f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 54f, 44f, Color.argb(115, 253, 224, 71), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.drawArc(RectF(24f, 36f, 76f, 88f), 180f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(24f, 36f, 76f, 70f, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
                    })
                    val rayP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047"); strokeWidth = 4.2f; strokeCap = Paint.Cap.ROUND }
                    canvas.drawLine(14f, 66f, 86f, 66f, rayP)
                    canvas.drawLine(50f, 14f, 50f, 28f, rayP)
                    canvas.drawLine(24f, 26f, 33f, 35f, rayP)
                    canvas.drawLine(76f, 26f, 67f, 35f, rayP)
                }
                "bolt_book", "wid_cyber_flip", "wid_orbital_sky", "wid_weekly_calendar", "wid_exam_hourglass", "wid_device_monitor", "wid_battery_pulse", "wid_photo_folder", "wid_quote_photo", "wid_royal_greeting", "wid_profile_rank" -> {
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, Color.argb(120, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val book = RectF(20f, 20f, 80f, 82f)
                    canvas.drawRoundRect(book, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(20f, 20f, 80f, 82f, Color.parseColor("#0284C7"), Color.parseColor("#1E3A8A"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(book, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#BAE6FD") })
                    val bolt = Path().apply { moveTo(54f, 28f); lineTo(38f, 53f); lineTo(50f, 53f); lineTo(44f, 74f); lineTo(63f, 46f); lineTo(51f, 46f); close() }
                    canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") })
                }
                "ice_crown", "title_frost_sovereign" -> {
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(130, 125, 211, 252), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val crown = Path().apply {
                        moveTo(18f, 72f); lineTo(14f, 34f); lineTo(36f, 50f); lineTo(50f, 18f)
                        lineTo(64f, 50f); lineTo(86f, 34f); lineTo(82f, 72f); close()
                    }
                    canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(18f, 18f, 82f, 72f, Color.parseColor("#F0F9FF"), Color.parseColor("#0284C7"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.8f; color = Color.WHITE })
                    drawSparkle(canvas, 50f, 56f, 9f, Color.parseColor("#FDE047"))
                }
                "title_monarch", "dragon" -> {
                    canvas.drawCircle(50f, 52f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 52f, 45f, Color.argb(115, 244, 63, 94), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val wings = Path().apply {
                        moveTo(50f, 78f); lineTo(14f, 44f); lineTo(24f, 24f); lineTo(42f, 42f)
                        lineTo(50f, 18f); lineTo(58f, 42f); lineTo(76f, 24f); lineTo(86f, 44f); close()
                    }
                    canvas.drawPath(wings, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(14f, 18f, 86f, 78f, Color.parseColor("#FB7185"), Color.parseColor("#881337"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(wings, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f; color = Color.parseColor("#FECDD3") })
                    val core = Path().apply { moveTo(50f, 34f); lineTo(60f, 54f); lineTo(50f, 70f); lineTo(40f, 54f); close() }
                    canvas.drawPath(core, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") })
                }
                "gate_sword" -> {
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, Color.argb(125, 239, 68, 68), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val blade = Path().apply { moveTo(50f, 12f); lineTo(58f, 64f); lineTo(42f, 64f); close() }
                    canvas.drawPath(blade, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(42f, 12f, 58f, 64f, Color.WHITE, Color.parseColor("#94A3B8"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(RectF(28f, 62f, 72f, 71f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") })
                    canvas.drawRoundRect(RectF(45f, 70f, 55f, 88f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") })
                    drawSparkle(canvas, 76f, 28f, 7f, Color.parseColor("#FCA5A5"))
                }
                "skin_redgate", "mythic_crown" -> {
                    val isMythic = kind == "mythic_crown"
                    canvas.drawCircle(50f, 50f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 48f, if (isMythic) Color.argb(150, 253, 224, 71) else Color.argb(120, 239, 68, 68), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val crest = Path().apply {
                        moveTo(16f, 52f); lineTo(38f, 64f); lineTo(50f, 48f); lineTo(62f, 64f); lineTo(84f, 52f)
                        lineTo(75f, 80f); lineTo(50f, 90f); lineTo(25f, 80f); close()
                    }
                    canvas.drawPath(crest, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(20f, 48f, 80f, 90f, Color.parseColor("#EF4444"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(crest, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.parseColor("#FEF08A") })
                    val crown = Path().apply {
                        moveTo(24f, 46f); lineTo(20f, 20f); lineTo(38f, 34f); lineTo(50f, 12f)
                        lineTo(62f, 34f); lineTo(80f, 20f); lineTo(76f, 46f); close()
                    }
                    canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(20f, 12f, 80f, 46f, Color.parseColor("#FEF08A"), Color.parseColor("#EF4444"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawPath(crown, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.WHITE })
                    drawSparkle(canvas, 50f, 68f, 8f, Color.parseColor("#FEF08A"))
                }
                "eff_sakura" -> {
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(140, 244, 114, 182), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    for (i in 0 until 5) {
                        canvas.save(); canvas.rotate(i * 72f, 50f, 50f)
                        val pet = Path().apply {
                            moveTo(50f, 16f)
                            cubicTo(64f, 24f, 64f, 42f, 50f, 49f)
                            cubicTo(36f, 42f, 36f, 24f, 50f, 16f)
                            close()
                        }
                        canvas.drawPath(pet, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(50f, 16f, 50f, 49f, Color.parseColor("#FCE7F3"), Color.parseColor("#F472B6"), Shader.TileMode.CLAMP)
                        })
                        canvas.drawPath(pet, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = Color.WHITE })
                        canvas.restore()
                    }
                    canvas.drawCircle(50f, 50f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") })
                    drawSparkle(canvas, 82f, 22f, 6.5f, Color.parseColor("#FBCFE8"))
                }
                "eff_galaxy" -> {
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(150, 99, 102, 241), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.drawLine(18f, 24f, 68f, 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        strokeWidth = 4.2f; strokeCap = Paint.Cap.ROUND
                        shader = LinearGradient(18f, 24f, 68f, 54f, Color.TRANSPARENT, Color.WHITE, Shader.TileMode.CLAMP)
                    })
                    drawSparkle(canvas, 68f, 54f, 15f, Color.WHITE)
                    drawSparkle(canvas, 34f, 68f, 11f, Color.parseColor("#7DD3FC"))
                    drawSparkle(canvas, 72f, 24f, 9f, Color.parseColor("#FDE047"))
                    canvas.drawCircle(24f, 46f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    canvas.drawCircle(56f, 80f, 2.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#BAE6FD") })
                }
                "eff_fireflies" -> {
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(135, 253, 224, 71), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    for ((fx, fy, fr, fc) in listOf(
                        floatArrayOf(34f, 38f, 18f, 1f),
                        floatArrayOf(66f, 46f, 15f, 0f),
                        floatArrayOf(48f, 70f, 17f, 1f),
                        floatArrayOf(72f, 24f, 11f, 0f)
                    )) {
                        val col = if (fc > 0.5f) Color.parseColor("#FDE047") else Color.parseColor("#34D399")
                        canvas.drawCircle(fx, fy, fr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = RadialGradient(fx, fy, fr, Color.argb(190, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                        })
                        canvas.drawCircle(fx, fy, fr * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    }
                }
                "eff_magical_glow" -> {
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(145, 0, 229, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val wf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(16f, 20f, 84f, 80f, Color.parseColor("#00E5FF"), Color.parseColor("#E879F9"), Shader.TileMode.CLAMP)
                    }
                    val ws = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.WHITE }
                    val lu = Path().apply { moveTo(50f, 48f); cubicTo(36f, 18f, 10f, 24f, 18f, 50f); cubicTo(26f, 58f, 42f, 54f, 50f, 50f); close() }
                    val ru = Path().apply { moveTo(50f, 48f); cubicTo(64f, 18f, 90f, 24f, 82f, 50f); cubicTo(74f, 58f, 58f, 54f, 50f, 50f); close() }
                    val ld = Path().apply { moveTo(50f, 52f); cubicTo(28f, 56f, 22f, 78f, 38f, 80f); cubicTo(46f, 78f, 48f, 64f, 50f, 56f); close() }
                    val rd = Path().apply { moveTo(50f, 52f); cubicTo(72f, 56f, 78f, 78f, 62f, 80f); cubicTo(54f, 78f, 52f, 64f, 50f, 56f); close() }
                    for (wp in arrayOf(lu, ru, ld, rd)) { canvas.drawPath(wp, wf); canvas.drawPath(wp, ws) }
                    canvas.drawLine(50f, 36f, 50f, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 3.2f; strokeCap = Paint.Cap.ROUND })
                    drawSparkle(canvas, 22f, 22f, 7f, Color.parseColor("#FDE047"))
                    drawSparkle(canvas, 80f, 76f, 7f, Color.parseColor("#7DD3FC"))
                }
                "glow_cyan", "glow_violet", "glow_crimson", "glow_top1_gold" -> {
                    val cMain = when (kind) {
                        "glow_violet" -> Color.parseColor("#C084FC")
                        "glow_crimson" -> Color.parseColor("#FB7185")
                        "glow_top1_gold" -> Color.parseColor("#FDE047")
                        else -> Color.parseColor("#00E5FF")
                    }
                    canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 46f, Color.argb(150, Color.red(cMain), Color.green(cMain), Color.blue(cMain)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 32f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        setShadowLayer(12f, 0f, 0f, cMain)
                    }
                    canvas.drawText(if (kind == "glow_top1_gold") "#1" else "Aa", 50f, 61f, txtP)
                    drawSparkle(canvas, 22f, 26f, 8f, cMain)
                    drawSparkle(canvas, 78f, 74f, 7f, Color.WHITE)
                }
                "pfp_halo_cyan", "pfp_halo_frost", "pfp_halo_monarch" -> {
                    val c1 = when (kind) {
                        "pfp_halo_frost" -> Color.parseColor("#BAE6FD")
                        "pfp_halo_monarch" -> Color.parseColor("#FDE047")
                        else -> Color.parseColor("#00E5FF")
                    }
                    val c2 = when (kind) {
                        "pfp_halo_frost" -> Color.parseColor("#0284C7")
                        "pfp_halo_monarch" -> Color.parseColor("#EF4444")
                        else -> Color.parseColor("#6366F1")
                    }
                    canvas.drawCircle(50f, 50f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 50f, 45f, Color.argb(120, Color.red(c1), Color.green(c1), Color.blue(c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.drawCircle(50f, 50f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 5.5f
                        shader = LinearGradient(16f, 16f, 84f, 84f, c1, c2, Shader.TileMode.CLAMP)
                    })
                    canvas.drawCircle(50f, 43f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") })
                    canvas.drawArc(RectF(31f, 55f, 69f, 79f), 180f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") })
                    drawSparkle(canvas, 78f, 24f, 7f, c1)
                }
                else -> {
                    canvas.drawCircle(50f, 52f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(50f, 52f, 45f, Color.argb(115, 251, 191, 36), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(RectF(22f, 24f, 68f, 78f), 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(22f, 24f, 68f, 78f, Color.parseColor("#FEF3C7"), Color.parseColor("#B45309"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(RectF(17f, 18f, 73f, 28f), 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") })
                    canvas.drawRoundRect(RectF(17f, 74f, 73f, 84f), 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#92400E") })
                    val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#78350F"); strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND }
                    canvas.drawLine(31f, 40f, 57f, 40f, lineP); canvas.drawLine(31f, 51f, 54f, 51f, lineP); canvas.drawLine(31f, 62f, 49f, 62f, lineP)
                    val quill = Path().apply { moveTo(86f, 16f); cubicTo(84f, 42f, 72f, 60f, 54f, 74f); cubicTo(60f, 52f, 68f, 32f, 86f, 16f); close() }
                    canvas.drawPath(quill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(54f, 74f, 86f, 16f, Color.parseColor("#38BDF8"), Color.parseColor("#1E3A8A"), Shader.TileMode.CLAMP)
                    })
                    canvas.drawLine(82f, 20f, 51f, 78f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE"); strokeWidth = 2.2f })
                }
            }

            if (locked) {
                canvas.drawCircle(50f, 50f, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 4, 10, 22) })
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ================= CUSTOM SOLO LEVELING HOLOGRAM MODAL DIALOG (ZERO FLAT BLACK BOXES!) =================

    private fun showHoloModalDialog(
        activity: Activity,
        headerTag: String,
        title: String,
        accentColor: Int,
        secondaryColor: Int,
        positiveText: String,
        buildBody: (LinearLayout, Float) -> Unit,
        onConfirm: (Dialog) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = HologramBoxDrawable(
                accentColor,
                secondaryColor,
                Color.parseColor("#F5081B38"),
                Color.parseColor("#F8030A18"),
                dp(20).toFloat(),
                d,
                frostSheen = true
            )
            setPadding(dp(20), dp(18), dp(20), dp(18))
            elevation = dp(16).toFloat()
        }

        root.addView(TextView(activity).apply {
            text = headerTag
            setTextColor(accentColor)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        })
        root.addView(TextView(activity).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, dp(3), 0, 0)
        })
        root.addView(View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                topMargin = dp(10); bottomMargin = dp(12)
            }
            setBackgroundColor(Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
        })

        val bodyBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        buildBody(bodyBox, d)
        root.addView(bodyBox)

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val btnCancel = TextView(activity).apply {
            text = "CANCEL"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = HoloButtonDrawable(Color.parseColor("#12233E"), Color.parseColor("#0A1529"), Color.parseColor("#4494A3B8"), d, 9f)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f).apply { marginEnd = dp(8) }
            setOnClickListener { dlg.dismiss() }
        }
        val btnOk = TextView(activity).apply {
            text = positiveText
            setTextColor(Color.parseColor("#030917"))
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = HoloButtonDrawable(accentColor, secondaryColor, Color.parseColor("#E0F2FE"), d, 9f)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f)
            setOnClickListener { onConfirm(dlg) }
        }
        btnRow.addView(btnCancel)
        btnRow.addView(btnOk)
        root.addView(btnRow)

        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.62f)
            val widthPx = (activity.resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(280))
            setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.OPEN)
        dlg.show()
    }

    private fun makeHoloInput(activity: Activity, hintText: String, defaultText: String = "", inputTypeFlag: Int = InputType.TYPE_CLASS_TEXT, d: Float): EditText {
        fun dp(v: Int): Int = (v * d).toInt()
        return EditText(activity).apply {
            hint = hintText
            if (defaultText.isNotEmpty()) setText(defaultText)
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 13.5f
            inputType = inputTypeFlag
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#CC040D1E"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
    }

    // ================= FLOATING SOLO LEVELING [NOTIFICATION] OVERLAY CARD =================

    // Live Name Glow & PFP Animation Preview Card (NO photo needed!)
    private fun showNameAndPfpPreviewDialog(
        activity: Activity,
        playerName: String,
        rankLabel: String,
        weeklyXp: Int,
        defaultAccent: Int,
        glowId: String,
        pfpId: String,
        titleStr: String,
        accentHexStr: String,
        costCoins: Int,
        onApply: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val cAcc = Color.parseColor(accentHexStr)
        showHoloModalDialog(
            activity = activity,
            headerTag = "[ LIVE NAME & PFP PREVIEW ]",
            title = titleStr.uppercase(Locale.ENGLISH),
            accentColor = cAcc,
            secondaryColor = defaultAccent,
            positiveText = if (costCoins > 0) "UNLOCK / EQUIP (${costCoins}C)" else "EQUIP PREVIEW",
            buildBody = { box, _ ->
                val stage = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(104)).apply { bottomMargin = dp(10) }
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#0B2040"), Color.parseColor("#040B1A"))
                    ).apply {
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(2), cAcc)
                    }
                    setPadding(dp(16), dp(12), dp(16), dp(12))
                }

                val pfpBox = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(14) }
                }
                if (pfpId.isNotBlank()) {
                    val haloView = View(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(cAcc, Color.parseColor("#FDE047"))
                        ).apply {
                            shape = GradientDrawable.OVAL
                            setStroke(dp(3), Color.WHITE)
                        }
                    }
                    pfpBox.addView(haloView)
                    ObjectAnimator.ofFloat(haloView, "rotation", 0f, 360f).apply {
                        duration = 2400L
                        repeatCount = ValueAnimator.INFINITE
                        interpolator = LinearInterpolator()
                        start()
                    }
                }
                pfpBox.addView(TextView(activity).apply {
                    text = playerName.take(1).uppercase(Locale.ENGLISH)
                    setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#07152B")) }
                    layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER)
                })
                stage.addView(pfpBox)

                val nCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                val sampleName = TextView(activity).apply {
                    text = "#1 $playerName"
                    textSize = 18f; setTypeface(null, Typeface.BOLD)
                }
                when (glowId.ifBlank { "glow_top1_gold" }) {
                    "glow_top1_gold" -> {
                        sampleName.setTextColor(Color.parseColor("#FEF08A"))
                        sampleName.setShadowLayer(14f, 0f, 0f, Color.parseColor("#F59E0B"))
                    }
                    "glow_cyan" -> {
                        sampleName.setTextColor(Color.parseColor("#E0F2FE"))
                        sampleName.setShadowLayer(14f, 0f, 0f, Color.parseColor("#00E5FF"))
                    }
                    "glow_violet" -> {
                        sampleName.setTextColor(Color.parseColor("#F3E8FF"))
                        sampleName.setShadowLayer(14f, 0f, 0f, Color.parseColor("#A855F7"))
                    }
                    "glow_crimson" -> {
                        sampleName.setTextColor(Color.parseColor("#FFE4E6"))
                        sampleName.setShadowLayer(14f, 0f, 0f, Color.parseColor("#EF4444"))
                    }
                    else -> {
                        sampleName.setTextColor(Color.parseColor("#FEF08A"))
                        sampleName.setShadowLayer(12f, 0f, 0f, Color.parseColor("#F59E0B"))
                    }
                }
                nCol.addView(sampleName)
                nCol.addView(TextView(activity).apply {
                    text = "$rankLabel • $weeklyXp Weekly XP"
                    setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setPadding(0, dp(3), 0, 0)
                })
                stage.addView(nCol)
                box.addView(stage)

                box.addView(TextView(activity).apply {
                    text = "Live preview without any photo — shows how your Name Glow & PFP Ring look on Leaderboard & Status."
                    setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.5f
                })
            },
            onConfirm = { dlg ->
                dlg.dismiss()
                onApply()
            }
        )
    }

    // Live 60fps Animated Widget Effect Preview Dialog (Snowfall, Sakura, Galaxy, Fireflies, Magical Glow!)
    fun showWidgetEffectLivePreviewDialog(
        activity: Activity,
        eff: NovaSystemEngine.WidgetEffectDef,
        playerName: String,
        rankCode: String,
        secondaryAccent: Int,
        onApplied: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val effAccent = Color.parseColor(eff.accentHex)
        val ownedEffs = NovaSystemEngine.getOwnedEffectIds(activity)
        val isOwned = eff.isFreeForAll || eff.coinCost <= 0 || ownedEffs.contains(eff.id)
        val btnLabel = if (isOwned) "EQUIP EFFECT" else "BUY (${eff.coinCost} COINS)"

        showHoloModalDialog(
            activity = activity,
            headerTag = "[ LIVE WIDGET EFFECT • ${eff.tag} ]",
            title = eff.name.uppercase(Locale.ENGLISH),
            accentColor = effAccent,
            secondaryColor = secondaryAccent,
            positiveText = btnLabel,
            buildBody = { box, _ ->
                val liveStage = NovaWidgetEffectsEngine.WidgetEffectPreviewView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(156)).apply { bottomMargin = dp(10) }
                    previewEffectId = eff.id
                    previewColorConfig = NovaWidgetEffectsEngine.getWidgetColorConfig(activity)
                    previewPlayerName = playerName
                    previewRankCode = rankCode
                }
                box.addView(liveStage)

                box.addView(TextView(activity).apply {
                    text = eff.desc
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 11.8f; setLineSpacing(dp(2).toFloat(), 1.15f)
                })
                box.addView(TextView(activity).apply {
                    text = if (isOwned) "Status: Unlocked • Applies cleanly across your widgets!" else "Price: ${eff.coinCost} Coins • Pure visual particle effect (keeps your widget colour!)"
                    setTextColor(effAccent)
                    textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    setPadding(0, dp(7), 0, 0)
                })
            },
            onConfirm = { dlg ->
                dlg.dismiss()
                val (ok, msg) = NovaSystemEngine.selectOrBuyWidgetEffect(activity, eff.id)
                if (ok) showFloatingSystemAlert(activity, "WIDGET EFFECT", msg, isWarning = false)
                else Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                onApplied()
            }
        )
    }

    fun showPremiumWidgetShopPreviewDialog(
        activity: Activity,
        item: NovaSystemEngine.ShopItem,
        secondaryAccent: Int,
        alreadyOwned: Boolean,
        onChanged: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val rCol = Color.parseColor(item.rarity.primaryHex)
        val isFreeDev = NovaSystemEngine.isFreeForDevItem(item)
        val btnLbl = if (alreadyOwned || isFreeDev) "UNLOCKED (CLOSE)" else "BUY WIDGET (${item.cost} C)"

        showHoloModalDialog(
            activity = activity,
            headerTag = "[ PREMIUM WIDGET PREVIEW • ${item.rarity.label} ]",
            title = item.name.uppercase(Locale.ENGLISH),
            accentColor = rCol,
            secondaryColor = secondaryAccent,
            positiveText = btnLbl,
            buildBody = { box, _ ->
                val previewBmp = NovaPremiumWidgetsHub.renderPreviewOrWidgetBitmap(activity, item.id)
                box.addView(ImageView(activity).apply {
                    setImageBitmap(previewBmp)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(164)).apply { bottomMargin = dp(10) }
                })
                box.addView(TextView(activity).apply {
                    text = item.desc
                    setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f
                })
                box.addView(TextView(activity).apply {
                    text = if (isFreeDev) "DEV ACCOUNT: Unlocked FREE! Pin anytime from Widgets & Style Studio."
                    else if (alreadyOwned) "OWNED! Open Widgets & Style Studio to customize photo & pin to Home Screen."
                    else "Cost: ${item.cost} Coins • Supports your Custom Colour/Gradient & Particle Effects!"
                    setTextColor(rCol); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    setPadding(0, dp(7), 0, 0)
                })
            },
            onConfirm = { dlg ->
                dlg.dismiss()
                if (!alreadyOwned && !isFreeDev) {
                    val (ok, msg) = NovaSystemEngine.buyOrEquipShopItem(activity, item.id)
                    if (ok) showFloatingSystemAlert(activity, "WIDGET UNLOCKED!", msg, isWarning = false)
                    else Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    onChanged()
                }
            }
        )
    }

    // ================= ADMIN COIN MANAGER DIALOG (SELF + ANY USER) =================

    fun showAdminCoinManagerDialog(activity: Activity, onCoinsChanged: (() -> Unit)? = null) {
        if (!NovaSystemEngine.isDeveloperAccount()) {
            Toast.makeText(activity, "Admin access restricted!", Toast.LENGTH_SHORT).show()
            return
        }
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val gold = Color.parseColor("#FDE047")
        val cyan = Color.parseColor("#00E5FF")

        val dlg = Dialog(activity)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = HologramBoxDrawable(
                gold, cyan,
                Color.parseColor("#F6071936"), Color.parseColor("#FA030916"),
                dp(20).toFloat(), d, frostSheen = true
            )
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }

        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val headCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        headCol.addView(TextView(activity).apply {
            text = "[ ADMIN • COIN VAULT MANAGER ]"
            setTextColor(gold); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.12f
        })
        val tvOwnBal = TextView(activity).apply {
            text = "Your Balance: ${NovaSystemEngine.getSnapshot(activity).coins} Coins"
            setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD)
        }
        headCol.addView(tvOwnBal)
        val btnClose = TextView(activity).apply {
            text = "CLOSE"; setTextColor(Color.parseColor("#94A3B8")); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#241E293B")); setStroke(dp(1), Color.parseColor("#4494A3B8")) }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { dlg.dismiss() }
        }
        topRow.addView(headCol); topRow.addView(btnClose)
        root.addView(topRow)

        // Quick Self Coin Buttons
        root.addView(TextView(activity).apply {
            text = "QUICK ADD / REMOVE (YOUR ACCOUNT)"
            setTextColor(cyan); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(6))
        })
        val selfRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        for (amt in listOf(50, 100, 500, -50)) {
            val isNeg = amt < 0
            val b = TextView(activity).apply {
                text = if (isNeg) "$amt C" else "+$amt C"
                setTextColor(Color.parseColor(if (isNeg) "#FCA5A5" else "#030917"))
                textSize = 11f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(if (isNeg) "#38EF4444" else "#FDE047"))
                    if (isNeg) setStroke(dp(1), Color.parseColor("#88F87171"))
                }
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val (ok, msg) = NovaSystemEngine.adminAdjustOwnCoins(activity, amt, "Quick Admin Vault")
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) {
                        tvOwnBal.text = "Your Balance: ${NovaSystemEngine.getSnapshot(activity).coins} Coins"
                        onCoinsChanged?.invoke()
                    }
                }
            }
            selfRow.addView(b)
        }
        root.addView(selfRow)

        // Target User Section (Tap from Registered Users list OR paste UID)
        root.addView(TextView(activity).apply {
            text = "SEND COINS TO ANY USER (OR SELF)"
            setTextColor(cyan); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(6))
        })

        val etTargetUid = makeHoloInput(activity, "Target User UID (tap user below to auto-fill)", NovaSystemEngine.resolveTrackedUserId(activity), InputType.TYPE_CLASS_TEXT, d)
        val etAmount = makeHoloInput(activity, "Coins Amount (e.g. 100 or -20)", "100", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED, d)
        val etNote = makeHoloInput(activity, "Message / Reason (e.g. Topper Reward)", "Reward from Admin", InputType.TYPE_CLASS_TEXT, d)
        root.addView(etTargetUid)
        root.addView(etAmount)
        root.addView(etNote)

        val btnSend = TextView(activity).apply {
            text = "SEND COINS NOW"
            setTextColor(Color.parseColor("#030917"))
            textSize = 12f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            background = HoloButtonDrawable(gold, cyan, Color.parseColor("#E0F2FE"), d, 10f)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            setOnClickListener {
                val uidVal = etTargetUid.text.toString().trim()
                val amtVal = etAmount.text.toString().trim().toIntOrNull() ?: 0
                val noteVal = etNote.text.toString().trim()
                NovaSystemEngine.adminSendCoinsToUser(activity, uidVal, amtVal, noteVal) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    if (ok) {
                        tvOwnBal.text = "Your Balance: ${NovaSystemEngine.getSnapshot(activity).coins} Coins"
                        onCoinsChanged?.invoke()
                    }
                }
            }
        }
        root.addView(btnSend)

        root.addView(TextView(activity).apply {
            text = "REGISTERED USERS (TAP TO SELECT)"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(6))
        })

        val userScroll = ScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190))
            isVerticalScrollBarEnabled = false
        }
        val userListBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        userListBox.addView(TextView(activity).apply {
            text = "Loading users from Firebase..."
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 11.5f; setPadding(dp(4), dp(14), dp(4), dp(14))
        })
        userScroll.addView(userListBox)
        root.addView(userScroll)

        NovaSystemEngine.adminFetchRegisteredUsers(activity) { users ->
            userListBox.removeAllViews()
            if (users.isEmpty()) {
                userListBox.addView(TextView(activity).apply {
                    text = "No cloud profiles synced yet. Paste any UID above."
                    setTextColor(Color.parseColor("#94A3B8")); textSize = 11.5f; setPadding(dp(4), dp(10), dp(4), dp(10))
                })
                return@adminFetchRegisteredUsers
            }
            for (u in users) {
                val uRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#B5071429"))
                        setStroke(dp(1), Color.parseColor("#4438BDF8"))
                    }
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        etTargetUid.setText(u.uid)
                        Toast.makeText(activity, "Selected ${u.name}", Toast.LENGTH_SHORT).show()
                    }
                }
                val uCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                uCol.addView(TextView(activity).apply {
                    text = "${u.name} (${u.rankCode}-RANK)"
                    setTextColor(Color.WHITE); textSize = 12.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                uCol.addView(TextView(activity).apply {
                    text = "UID: ${u.uid.take(14)}... • ${u.totalXp} XP"
                    setTextColor(Color.parseColor("#94A3B8")); textSize = 9.5f
                })
                uRow.addView(uCol)
                uRow.addView(TextView(activity).apply {
                    text = "${u.coins} C"
                    setTextColor(gold); textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                userListBox.addView(uRow)
            }
        }

        dlg.setContentView(root)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.66f)
            val widthPx = (activity.resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(290))
            setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.OPEN)
        dlg.show()
    }

    fun showFloatingSystemAlert(
        context: Context,
        title: String,
        message: String,
        isWarning: Boolean = false,
        autoDismissMs: Long = 4600L
    ) {
        val appCtx = context.applicationContext
        NovaSystemEngine.playSystemSound(
            appCtx,
            if (isWarning) NovaSystemEngine.SoundKind.WARNING else NovaSystemEngine.SoundKind.NOTIFY
        )
        mainHandler.post {
            val d = appCtx.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * d).toInt()

            val snap = NovaSystemEngine.getSnapshot(appCtx)
            val accent = Color.parseColor(if (isWarning) "#EF4444" else snap.equippedSkin.primaryHex)
            val sec = Color.parseColor(if (isWarning) "#FB7185" else snap.equippedSkin.secondaryHex)
            val bgTop = Color.parseColor(if (isWarning) "#F22A0812" else "#F2081B38")
            val bgBot = Color.parseColor(if (isWarning) "#F5100308" else "#F5030A18")

            val card = LinearLayout(appCtx).apply {
                orientation = LinearLayout.VERTICAL
                background = HologramBoxDrawable(accent, sec, bgTop, bgBot, dp(18).toFloat(), d, frostSheen = true)
                setPadding(dp(20), dp(16), dp(20), dp(16))
                elevation = dp(14).toFloat()
            }

            val topRow = LinearLayout(appCtx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(appCtx).apply {
                text = if (isWarning) "[ ! WARNING ]" else "[ NOTIFICATION ]"
                setTextColor(accent)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.14f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            topRow.addView(TextView(appCtx).apply {
                text = "TAP TO CLOSE"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 9f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            card.addView(topRow)

            card.addView(View(appCtx).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    topMargin = dp(8); bottomMargin = dp(8)
                }
                setBackgroundColor(Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
            })

            card.addView(TextView(appCtx).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 15.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            card.addView(TextView(appCtx).apply {
                text = message
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 12.5f
                setLineSpacing(dp(2).toFloat(), 1.12f)
                setPadding(0, dp(5), 0, 0)
            })

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Settings.canDrawOverlays(appCtx)) {
                try {
                    val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    val lp = WindowManager.LayoutParams(
                        (appCtx.resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(260)),
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y = dp(56)
                    }
                    var removed = false
                    val removeSafely = {
                        if (!removed) {
                            removed = true
                            try { wm.removeView(card) } catch (_: Throwable) {}
                        }
                    }
                    card.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    val dismissAnimated = {
                        if (!removed) {
                            card.animate().cancel()
                            card.animate()
                                .alpha(0f)
                                .translationY(-dp(28).toFloat())
                                .scaleX(0.95f)
                                .scaleY(0.95f)
                                .setDuration(240L)
                                .setInterpolator(DecelerateInterpolator(1.6f))
                                .withEndAction { removeSafely() }
                                .start()
                        }
                    }
                    card.setOnClickListener { dismissAnimated() }
                    card.alpha = 0f
                    card.translationY = -dp(34).toFloat()
                    card.scaleX = 0.94f
                    card.scaleY = 0.94f
                    wm.addView(card, lp)
                    card.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(300L)
                        .setInterpolator(DecelerateInterpolator(2.0f))
                        .start()
                    mainHandler.postDelayed({ dismissAnimated() }, autoDismissMs)
                    return@post
                } catch (_: Throwable) {
                }
            }

            if (context is Activity && !context.isFinishing && !context.isDestroyed) {
                try {
                    val dlg = Dialog(context)
                    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
                    card.setOnClickListener { dlg.dismiss() }
                    dlg.setContentView(card)
                    dlg.window?.apply {
                        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                        setDimAmount(0.45f)
                        val widthPx = (context.resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(260))
                        setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    card.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    card.alpha = 0f
                    card.translationY = -dp(26).toFloat()
                    card.scaleX = 0.94f
                    card.scaleY = 0.94f
                    dlg.show()
                    card.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(280L)
                        .setInterpolator(DecelerateInterpolator(2.0f))
                        .start()
                    mainHandler.postDelayed({
                        try {
                            if (dlg.isShowing) {
                                card.animate()
                                    .alpha(0f)
                                    .translationY(-dp(20).toFloat())
                                    .setDuration(200L)
                                    .withEndAction { try { if (dlg.isShowing) dlg.dismiss() } catch (_: Throwable) {} }
                                    .start()
                            }
                        } catch (_: Throwable) {}
                    }, autoDismissMs)
                } catch (_: Throwable) {
                    Toast.makeText(appCtx, "$title — $message", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(appCtx, "$title — $message", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ================= FULL DEDICATED SOLO LEVELING SYSTEM TAB =================

    @SuppressLint("ClickableViewAccessibility")
    fun buildSystemTab(
        activity: Activity,
        onPinSystemWidget: () -> Unit,
        onOpenUsageSettings: () -> Unit
    ): Triple<ScrollView, () -> Unit, (Int) -> Unit> {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        fun applySpring(target: View) {
            target.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        v.animate().scaleX(0.96f).scaleY(0.96f).alpha(0.90f).setDuration(75L).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(145L).setInterpolator(OvershootInterpolator(1.8f)).start()
                    }
                }
                false
            }
        }

        val scroll = ScrollView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            isVerticalScrollBarEnabled = false
            isSmoothScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            visibility = View.GONE
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(dp(14), dp(10), dp(14), dp(96))
        }

        var activeSubTab = 0 // 0=STATUS, 1=QUESTS, 2=LIMITS, 3=SHOP, 4=BADGES
        var activeShopSection = "ITEM" // "BUFF" | "TITLE" | "ITEM" 
        var liveDungeonClockTv: TextView? = null
        var liveDungeonTicker: Runnable? = null

        // --- TOP SYSTEM CONTROL BAR ---
        val topControlRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val tvSysTag = TextView(activity).apply {
            text = "[ THE SYSTEM ]"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnHolidayToggle = TextView(activity).apply {
            text = "SCHOOL 4H"; textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(8), dp(5), dp(8), dp(5))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) }
        }
        val btnSoundToggle = TextView(activity).apply {
            text = "SFX: ON"; textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(8), dp(5), dp(8), dp(5))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(5) }
        }
        val btnReport = TextView(activity).apply {
            text = "REPORT"; setTextColor(Color.parseColor("#FDE047")); textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#28FBBF24"))
                setStroke(dp(1), Color.parseColor("#88FBBF24"))
            }
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        val btnRanks = TextView(activity).apply {
            text = "RANKS"; setTextColor(Color.parseColor("#030917")); textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(10).toFloat() }
            setPadding(dp(9), dp(5), dp(9), dp(5))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(5) }
        }
        applySpring(btnHolidayToggle); applySpring(btnSoundToggle); applySpring(btnReport); applySpring(btnRanks)
        topControlRow.addView(tvSysTag); topControlRow.addView(btnHolidayToggle); topControlRow.addView(btnSoundToggle); topControlRow.addView(btnReport); topControlRow.addView(btnRanks)
        inner.addView(topControlRow)

        // --- 5 SOLO LEVELING SUB-TABS (STATUS • QUESTS • LIMITS • SHOP • BADGES) ---
        val subTabRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC061328"))
                setStroke(dp(1), Color.parseColor("#5500E5FF"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
        }
        val subTabNames = listOf("STATUS", "QUESTS", "LIMITS", "SHOP", "BADGES")
        val subTabBtns = mutableListOf<TextView>()

        val bodyContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        lateinit var renderSystemUi: () -> Unit

        fun styleSubTabs(accentColor: Int) {
            subTabBtns.forEachIndexed { idx, tv ->
                val sel = idx == activeSubTab
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) {
                    GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(accentColor) }
                } else null
            }
        }

        subTabNames.forEachIndexed { idx, lbl ->
            val tv = TextView(activity).apply {
                text = lbl
                textSize = 10f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(9), dp(3), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (activeSubTab != idx) {
                        activeSubTab = idx
                        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.NOTIFY)
                        renderSystemUi()
                    }
                }
            }
            subTabBtns.add(tv)
            subTabRow.addView(tv)
        }
        inner.addView(subTabRow)
        inner.addView(bodyContainer)
        scroll.addView(inner)

        // --- HELPERS & CUSTOM HOLOGRAM DIALOGS ---
        fun makeHoloProgressBar(pct: Int, fillStart: Int): FrameLayout {
            val track = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { topMargin = dp(6) }
                background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(Color.parseColor("#3894A3B8")) }
            }
            track.addView(ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = pct.coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(fillStart)
                progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            })
            return track
        }

        fun makeHoloActionBtn(label: String, c1: String, c2: String, txtColor: Int = Color.WHITE, onClick: () -> Unit): TextView {
            val tv = TextView(activity).apply {
                text = label
                setTextColor(txtColor)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.04f
                gravity = Gravity.CENTER
                elevation = dp(4).toFloat()
                background = RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#66FFFFFF")),
                    HoloButtonDrawable(Color.parseColor(c1), Color.parseColor(c2), Color.parseColor("#BBE0F2FE"), d, cutDp = 10f),
                    null
                )
                setPadding(dp(12), dp(11), dp(12), dp(11))
                setOnClickListener { onClick() }
            }
            applySpring(tv)
            return tv
        }

        fun showWakeUpChallengeDialog(accent: Int, sec: Int) {
            if (!NovaSystemEngine.isWakeWindowOpenNow()) {
                showFloatingSystemAlert(
                    activity,
                    "WAKE WINDOW LOCKED",
                    "Wake-Up Quest strictly works ONLY between 3:50 AM and 7:00 AM! Come back tomorrow morning.",
                    isWarning = true
                )
                return
            }
            val (q1Text, q1Ans, q1Hint) = NovaSystemEngine.generateWakeChallenge()
            var etAns: EditText? = null
            showHoloModalDialog(
                activity = activity,
                headerTag = "[ WAKE-UP VERIFICATION ]",
                title = "PROVE YOU ARE AWAKE",
                accentColor = accent,
                secondaryColor = sec,
                positiveText = "VERIFY & CLAIM",
                buildBody = { box, den ->
                    box.addView(TextView(activity).apply {
                        text = "Window: 3:50 AM – 7:00 AM ($q1Hint)"
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 11.5f
                    })
                    box.addView(TextView(activity).apply {
                        text = q1Text
                        setTextColor(Color.parseColor("#FDE047"))
                        textSize = 21f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, dp(10), 0, dp(12))
                    })
                    etAns = makeHoloInput(activity, "Enter numeric answer", "", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED, den)
                    box.addView(etAns)
                },
                onConfirm = { dlg ->
                    val entered = etAns?.text?.toString()?.trim()?.toIntOrNull()
                    if (entered == q1Ans) {
                        dlg.dismiss()
                        val (ok, msg) = NovaSystemEngine.completeWakeUpCheckIn(activity)
                        showFloatingSystemAlert(activity, if (ok) "QUEST CLEARED" else "SYSTEM INFO", msg, isWarning = !ok)
                        renderSystemUi()
                    } else {
                        NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.WARNING)
                        Toast.makeText(activity, "Wrong answer! Focus & try again.", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        fun showClaimOfflineStudyDialog(remainingQuotaMin: Int, accent: Int, sec: Int) {
            if (remainingQuotaMin <= 0) {
                showFloatingSystemAlert(activity, "QUOTA LOCKED", "Weekly 30% Offline Quota exhausted! Resets Monday (or buy +1h Boost in Shop).", isWarning = true)
                return
            }
            var etMins: EditText? = null
            var etTopic: EditText? = null
            showHoloModalDialog(
                activity = activity,
                headerTag = "[ WEEKLY 30% OFFLINE QUOTA ]",
                title = "LOG OFFLINE STUDY",
                accentColor = accent,
                secondaryColor = sec,
                positiveText = "LOG STUDY",
                buildBody = { box, den ->
                    box.addView(TextView(activity).apply {
                        text = "Remaining Weekly Quota: ${NovaSystemEngine.formatMinShort(remainingQuotaMin)}"
                        setTextColor(Color.parseColor("#7DD3FC"))
                        textSize = 12f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        setPadding(0, 0, 0, dp(10))
                    })
                    etMins = makeHoloInput(activity, "Minutes studied without phone (e.g. 45)", "45", InputType.TYPE_CLASS_NUMBER, den)
                    etTopic = makeHoloInput(activity, "Topic studied (required, e.g. Physics Ray Optics)", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, den).apply {
                        minLines = 2
                    }
                    box.addView(etMins)
                    box.addView(etTopic)
                },
                onConfirm = { dlg ->
                    val m = etMins?.text?.toString()?.trim()?.toIntOrNull() ?: 0
                    val topic = etTopic?.text?.toString()?.trim() ?: ""
                    val (ok, msg) = NovaSystemEngine.claimOfflineStudyMinutes(activity, m, topic)
                    if (ok) {
                        dlg.dismiss()
                        showFloatingSystemAlert(activity, "OFFLINE STUDY LOGGED", msg, isWarning = false)
                        renderSystemUi()
                    } else {
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        fun showBossRaidDialog(accent: Int, sec: Int) {
            var etMission: EditText? = null
            showHoloModalDialog(
                activity = activity,
                headerTag = "[ WEEKLY BOSS RAID ]",
                title = "CONQUER BOSS MISSION",
                accentColor = Color.parseColor("#FDE047"),
                secondaryColor = Color.parseColor("#F59E0B"),
                positiveText = "CLAIM REWARD",
                buildBody = { box, den ->
                    box.addView(TextView(activity).apply {
                        text = "Confirm ONLY after completing a full 3-hour UP Board PYQ paper or major chapter revision (Max 1/week -> +40 XP & +10 Coins)."
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 12f
                        setPadding(0, 0, 0, dp(10))
                    })
                    etMission = makeHoloInput(activity, "e.g. Solved Full 3h Maths PYQ Paper", "Solved 1 Full 3-Hour Board PYQ Paper", InputType.TYPE_CLASS_TEXT, den)
                    box.addView(etMission)
                },
                onConfirm = { dlg ->
                    val (ok, msg) = NovaSystemEngine.completeWeeklyBossRaid(activity, etMission?.text?.toString() ?: "")
                    if (ok) {
                        dlg.dismiss()
                        showFloatingSystemAlert(activity, "BOSS RAID CONQUERED!", msg, isWarning = false)
                        renderSystemUi()
                    } else {
                        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        fun showIgnoredGamesPickerDialog(accent: Int, sec: Int) {
            if (!NovaSystemEngine.canEditIgnoredGamesNow(activity)) {
                showFloatingSystemAlert(activity, "ANTI-CHEAT LOCK", "Ignored Games list can only be modified on Mondays (or within first 24h of setup).", isWarning = true)
                return
            }
            val games = NovaSystemEngine.getInstalledGamesList(activity)
            if (games.isEmpty()) {
                Toast.makeText(activity, "No installed games detected on device.", Toast.LENGTH_SHORT).show()
                return
            }
            val selectedSet = NovaSystemEngine.getIgnoredGamePackages(activity).toMutableSet()
            showHoloModalDialog(
                activity = activity,
                headerTag = "[ SHARED PHONE FILTER ]",
                title = "IGNORED GAMES LIST",
                accentColor = accent,
                secondaryColor = sec,
                positiveText = "SAVE FILTER",
                buildBody = { box, _ ->
                    box.addView(TextView(activity).apply {
                        text = "Checked games are excluded from your weekly 9h tracker:"
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 11.5f
                        setPadding(0, 0, 0, dp(8))
                    })
                    val listScroll = ScrollView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220))
                    }
                    val listInner = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                    for ((pkg, lbl) in games) {
                        val cb = CheckBox(activity).apply {
                            text = lbl
                            setTextColor(Color.WHITE)
                            textSize = 13f
                            isChecked = selectedSet.contains(pkg)
                            buttonTintList = ColorStateList.valueOf(accent)
                            setOnCheckedChangeListener { _, checked ->
                                if (checked) selectedSet.add(pkg) else selectedSet.remove(pkg)
                            }
                        }
                        listInner.addView(cb)
                    }
                    listScroll.addView(listInner)
                    box.addView(listScroll)
                },
                onConfirm = { dlg ->
                    dlg.dismiss()
                    val (_, msg) = NovaSystemEngine.saveIgnoredGamePackages(activity, selectedSet)
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                    NovaSystemEngine.syncRealTimeMetrics(activity)
                    renderSystemUi()
                }
            )
        }

        fun showSundayBossReportDialog() {
            val rep = NovaSystemEngine.getWeeklyReport(activity)
            val snap = NovaSystemEngine.getSnapshot(activity)
            val studyPct = ((rep.totalStudyMin * 100) / rep.targetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
            val summary = buildString {
                append("WEEK: ").append(rep.weekKey).append("\n\n")
                append("• Study Done: ").append(NovaSystemEngine.formatMinShort(rep.totalStudyMin))
                    .append(" / ").append(NovaSystemEngine.formatMinShort(rep.targetStudyMin))
                    .append(" (").append(studyPct).append("%)\n")
                append("• Offline Quota: ").append(NovaSystemEngine.formatMinShort(rep.offlineUsedMin))
                    .append(" / ").append(NovaSystemEngine.formatMinShort(rep.offlineQuotaMin)).append("\n")
                append("• Weekly Games: ").append(NovaSystemEngine.formatMinShort(rep.gameUsedMin))
                    .append(" / ").append(rep.gameLimitMin / 60).append("h\n")
                append("• Weekly XP: ").append(rep.weeklyXp).append(" / ${NovaSystemEngine.WEEKLY_XP_CAP} XP cap\n")
                append("• Clean Week Bonus: ").append(if (rep.cleanWeekEligible) "ELIGIBLE (+100 XP, +25 Coins)" else "NOT ELIGIBLE").append("\n\n")
                append("BOARD PROJECTION (").append(snap.daysToBoard).append("d left):\n")
                append("Projected Rank by 5 Feb: ").append(rep.projectedRankByBoard)
            }
            showFloatingSystemAlert(activity, "SUNDAY BOSS REPORT", summary, isWarning = false, autoDismissMs = 8000L)
        }

        btnHolidayToggle.setOnClickListener {
            val (_, msg) = NovaSystemEngine.toggleTodayHoliday(activity)
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
            renderSystemUi()
        }
        btnSoundToggle.setOnClickListener {
            val on = NovaSystemEngine.toggleSoundEnabled(activity)
            Toast.makeText(activity, if (on) "System SFX Enabled" else "System SFX Muted", Toast.LENGTH_SHORT).show()
            renderSystemUi()
        }
        fun applyNameGlow(tv: TextView, glowId: String, isTop1: Boolean) {
            when (glowId) {
                "glow_top1_gold" -> {
                    tv.setTextColor(Color.parseColor("#FEF08A"))
                    tv.setShadowLayer(14f, 0f, 0f, Color.parseColor("#F59E0B"))
                }
                "glow_cyan" -> {
                    tv.setTextColor(Color.parseColor("#E0F2FE"))
                    tv.setShadowLayer(14f, 0f, 0f, Color.parseColor("#00E5FF"))
                }
                "glow_violet" -> {
                    tv.setTextColor(Color.parseColor("#F3E8FF"))
                    tv.setShadowLayer(14f, 0f, 0f, Color.parseColor("#A855F7"))
                }
                "glow_crimson" -> {
                    tv.setTextColor(Color.parseColor("#FFE4E6"))
                    tv.setShadowLayer(14f, 0f, 0f, Color.parseColor("#EF4444"))
                }
                else -> {
                    if (isTop1) {
                        tv.setTextColor(Color.parseColor("#FEF08A"))
                        tv.setShadowLayer(12f, 0f, 0f, Color.parseColor("#F59E0B"))
                    } else {
                        tv.setTextColor(Color.WHITE)
                        tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                    }
                }
            }
        }

        fun showAddBotDialog(onAdded: () -> Unit) {
            var etName: EditText? = null
            var etXp: EditText? = null
            showHoloModalDialog(
                activity = activity,
                headerTag = "[ ADMIN • BOT MANAGER ]",
                title = "ADD LEADERBOARD BOT",
                accentColor = Color.parseColor("#00E5FF"),
                secondaryColor = Color.parseColor("#FDE047"),
                positiveText = "ADD BOT",
                buildBody = { box, den ->
                    etName = makeHoloInput(activity, "Bot Name (e.g. Rohan Gupta)", "", InputType.TYPE_CLASS_TEXT, den)
                    etXp = makeHoloInput(activity, "Weekly XP (10 - ${NovaSystemEngine.WEEKLY_XP_CAP})", "180", InputType.TYPE_CLASS_NUMBER, den)
                    box.addView(etName)
                    box.addView(etXp)
                },
                onConfirm = { dlg ->
                    val nm = etName?.text?.toString()?.trim() ?: ""
                    val xp = etXp?.text?.toString()?.trim()?.toIntOrNull() ?: 150
                    NovaSystemEngine.addOrUpdateLeaderboardBot(activity, nm, xp) { ok, msg ->
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                        if (ok) { dlg.dismiss(); onAdded() }
                    }
                }
            )
        }

        fun showLeaderboardDialog() {
            val snap = NovaSystemEngine.getSnapshot(activity)
            val accent = Color.parseColor(snap.equippedSkin.primaryHex)
            val sec = Color.parseColor(snap.equippedSkin.secondaryHex)
            val dlg = Dialog(activity)
            dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

            val root = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = HologramBoxDrawable(
                    accent, sec,
                    Color.parseColor("#F6071936"), Color.parseColor("#FA030916"),
                    dp(18).toFloat(), d, frostSheen = true
                )
                setPadding(dp(16), dp(16), dp(16), dp(16))
            }

            val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            hCol.addView(TextView(activity).apply {
                text = "[ WEEKLY HUNTER RANKINGS ]"; setTextColor(accent); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.12f
            })
            hCol.addView(TextView(activity).apply {
                text = "Active Participants Only"; setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
            })
            val btnClose = TextView(activity).apply {
                text = "CLOSE"; setTextColor(Color.parseColor("#94A3B8")); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#241E293B")); setStroke(dp(1), Color.parseColor("#4494A3B8")) }
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener { dlg.dismiss() }
            }
            topRow.addView(hCol); topRow.addView(btnClose)
            root.addView(topRow)

            // Weekly #1 Free Reward Strip
            val top1Banner = TextView(activity).apply {
                text = "#1 WEEKLY REWARD: FREE #1 Gold Name Glow (7d) + 10% XP Buff + 20 Coins"
                setTextColor(Color.parseColor("#FDE047")); textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#33F59E0B"), Color.parseColor("#22EF4444"))).apply {
                    cornerRadius = dp(10).toFloat(); setStroke(dp(1), Color.parseColor("#88FDE047"))
                }
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            }
            root.addView(top1Banner)

            val adminBar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                visibility = if (snap.isDeveloperMode) View.VISIBLE else View.GONE
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            val btnToggleBots = TextView(activity).apply {
                text = "BOTS: ..."; textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
            }
            val btnAddBot = TextView(activity).apply {
                text = "+ ADD BOT"; setTextColor(Color.parseColor("#030917")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(Color.parseColor("#38BDF8")) }
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }
            }
            val btnSeedBots = TextView(activity).apply {
                text = "SEED 5"; setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                background = GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(Color.parseColor("#2A1F0A")); setStroke(dp(1), Color.parseColor("#88FDE047")) }
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f)
            }
            adminBar.addView(btnToggleBots); adminBar.addView(btnAddBot); adminBar.addView(btnSeedBots)
            root.addView(adminBar)

            val listScroll = ScrollView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(390)).apply { topMargin = dp(10) }
                isVerticalScrollBarEnabled = false
            }
            val listCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            listScroll.addView(listCol)
            root.addView(listScroll)

            lateinit var loadLb: () -> Unit
            var currentBotsEnabled = true

            loadLb = {
                listCol.removeAllViews()
                listCol.addView(TextView(activity).apply {
                    text = "Scanning active hunters..."; setTextColor(Color.parseColor("#7DD3FC")); textSize = 12f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, dp(30), 0, dp(30))
                })
                NovaSystemEngine.fetchWeeklyLeaderboard(activity) { entries, botsOn ->
                    currentBotsEnabled = botsOn
                    btnToggleBots.text = if (botsOn) "BOTS: ON" else "BOTS: OFF"
                    btnToggleBots.setTextColor(Color.parseColor(if (botsOn) "#34D399" else "#FCA5A5"))
                    btnToggleBots.background = GradientDrawable().apply {
                        cornerRadius = dp(9).toFloat()
                        setColor(Color.parseColor(if (botsOn) "#2410B981" else "#28EF4444"))
                        setStroke(dp(1), Color.parseColor(if (botsOn) "#6634D399" else "#66F87171"))
                    }

                    listCol.removeAllViews()
                    if (entries.isEmpty()) {
                        listCol.addView(TextView(activity).apply {
                            text = "No active participants yet this week! Complete a Daily Quiz or Study Quest to claim #1!"
                            setTextColor(Color.parseColor("#94A3B8")); textSize = 12f; gravity = Gravity.CENTER; setPadding(dp(12), dp(26), dp(12), dp(26))
                        })
                        return@fetchWeeklyLeaderboard
                    }

                    var visibleRank = 0
                    for (entry in entries) {
                        if (!entry.isHidden) visibleRank++
                        val isTop1 = !entry.isHidden && visibleRank == 1
                        val rankColor = when {
                            entry.isHidden -> "#64748B"
                            visibleRank == 1 -> "#FDE047"
                            visibleRank == 2 -> "#E2E8F0"
                            visibleRank == 3 -> "#FB923C"
                            else -> "#38BDF8"
                        }

                        val row = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                if (entry.isCurrentUser) intArrayOf(Color.parseColor("#CC0D2B54"), Color.parseColor("#CC071832"))
                                else if (isTop1) intArrayOf(Color.parseColor("#CC2A1F09"), Color.parseColor("#CC0A182E"))
                                else intArrayOf(Color.parseColor("#B5071429"), Color.parseColor("#B5040C1C"))
                            ).apply {
                                cornerRadius = dp(13).toFloat()
                                setStroke(dp(1), Color.parseColor(if (isTop1) "#CCFDE047" else if (entry.isCurrentUser) "#AA00E5FF" else "#3338BDF8"))
                            }
                            setPadding(dp(10), dp(9), dp(10), dp(9))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) }
                            alpha = if (entry.isHidden) 0.55f else 1f
                        }

                        // Rank Number
                        row.addView(TextView(activity).apply {
                            text = if (entry.isHidden) "HID" else "#$visibleRank"
                            setTextColor(Color.parseColor(rankColor)); textSize = 13f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT)
                        })

                        // Avatar with optional Animated PFP Ring!
                        val pfpFrame = FrameLayout(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(9) }
                        }
                        if (entry.pfpAnimId.isNotBlank()) {
                            val ringColor1 = when (entry.pfpAnimId) {
                                "pfp_halo_frost" -> Color.parseColor("#BAE6FD")
                                "pfp_halo_monarch" -> Color.parseColor("#FDE047")
                                else -> Color.parseColor("#00E5FF")
                            }
                            val ringColor2 = when (entry.pfpAnimId) {
                                "pfp_halo_frost" -> Color.parseColor("#0284C7")
                                "pfp_halo_monarch" -> Color.parseColor("#EF4444")
                                else -> Color.parseColor("#6366F1")
                            }
                            val animRing = View(activity).apply {
                                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ringColor1, ringColor2)).apply {
                                    shape = GradientDrawable.OVAL
                                    setStroke(dp(2), Color.WHITE)
                                }
                            }
                            pfpFrame.addView(animRing)
                            ObjectAnimator.ofFloat(animRing, "rotation", 0f, 360f).apply {
                                duration = if (entry.pfpAnimId == "pfp_halo_monarch") 2400L else 3600L
                                repeatCount = ValueAnimator.INFINITE
                                interpolator = LinearInterpolator()
                                start()
                            }
                        }
                        val avatarCircle = TextView(activity).apply {
                            text = entry.name.take(1).uppercase(Locale.ENGLISH)
                            setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor("#0B2040"))
                                setStroke(dp(1), Color.parseColor(rankColor))
                            }
                            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
                        }
                        pfpFrame.addView(avatarCircle)
                        row.addView(pfpFrame)

                        // Name (with Glow!) + Rank & Streak
                        val infoCol = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                        }
                        val namePrefix = if (isTop1) "#1 " else ""
                        val tvName = TextView(activity).apply {
                            text = "$namePrefix${entry.name}" + if (entry.isCurrentUser) " (You)" else ""
                            textSize = 13.2f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        }
                        applyNameGlow(tvName, entry.nameGlowId, isTop1)
                        infoCol.addView(tvName)
                        val botTag = if (entry.isBot && snap.isDeveloperMode) " • BOT" else ""
                        infoCol.addView(TextView(activity).apply {
                            text = "${entry.rankCode}-RANK • ${entry.streakDays}d streak$botTag"
                            setTextColor(Color.parseColor("#94A3B8")); textSize = 10f
                        })
                        row.addView(infoCol)

                        // Weekly XP
                        row.addView(TextView(activity).apply {
                            text = "${entry.weeklyXp} XP"
                            setTextColor(Color.parseColor(if (isTop1) "#FDE047" else "#7DD3FC"))
                            textSize = 12f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        })

                        // Admin-only Hide/Unhide or Delete Bot button!
                        if (snap.isDeveloperMode) {
                            val btnAdm = TextView(activity).apply {
                                text = when {
                                    entry.isBot -> "DEL"
                                    entry.isHidden -> "SHOW"
                                    else -> "HIDE"
                                }
                                setTextColor(Color.parseColor(if (entry.isHidden) "#34D399" else "#FCA5A5"))
                                textSize = 8.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(7).toFloat()
                                    setColor(Color.parseColor(if (entry.isHidden) "#2410B981" else "#28EF4444"))
                                    setStroke(dp(1), Color.parseColor(if (entry.isHidden) "#6634D399" else "#66F87171"))
                                }
                                setPadding(dp(7), dp(5), dp(7), dp(5))
                                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) }
                                setOnClickListener {
                                    if (entry.isBot) {
                                        NovaSystemEngine.deleteLeaderboardBot(activity, entry.uid) { ok, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) loadLb()
                                        }
                                    } else {
                                        NovaSystemEngine.setLeaderboardUserHidden(activity, entry.uid, !entry.isHidden) { ok, msg ->
                                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) loadLb()
                                        }
                                    }
                                }
                            }
                            row.addView(btnAdm)
                        }
                        listCol.addView(row)
                    }
                }
            }

            btnToggleBots.setOnClickListener {
                NovaSystemEngine.setLeaderboardBotsEnabled(activity, !currentBotsEnabled) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) loadLb()
                }
            }
            btnAddBot.setOnClickListener { showAddBotDialog { loadLb() } }
            btnSeedBots.setOnClickListener {
                NovaSystemEngine.seedDefaultLeaderboardBots(activity) { ok, msg ->
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                    if (ok) loadLb()
                }
            }

            dlg.setContentView(root)
            dlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.66f)
                val widthPx = (activity.resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(290))
                setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.OPEN)
            dlg.show()
            loadLb()
        }

        btnReport.setOnClickListener { showSundayBossReportDialog() }
        btnRanks.setOnClickListener { showLeaderboardDialog() }

        fun stopDungeonTicker() {
            liveDungeonTicker?.let { mainHandler.removeCallbacks(it) }
            liveDungeonTicker = null
        }

        fun ensureDungeonTickerRunning() {
            stopDungeonTicker()
            val run = object : Runnable {
                override fun run() {
                    if (activity.isFinishing || activity.isDestroyed || scroll.visibility != View.VISIBLE) return
                    val dState = NovaSystemEngine.getDungeonState(activity)
                    if (!dState.active) return
                    val totalSec = dState.elapsedMs / 1000L
                    liveDungeonClockTv?.text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", totalSec / 3600L, (totalSec % 3600L) / 60L, totalSec % 60L)
                    val alertMsg = NovaSystemEngine.tickDungeonWatchdog(activity)
                    if (alertMsg != null) {
                        showFloatingSystemAlert(activity, if (alertMsg.contains("FAILED")) "DUNGEON FAILED" else "DUNGEON CHECK", alertMsg, isWarning = alertMsg.contains("FAILED"))
                        renderSystemUi()
                        return
                    }
                    mainHandler.postDelayed(this, 1000L)
                }
            }
            liveDungeonTicker = run
            mainHandler.postDelayed(run, 1000L)
        }




        // --- MAIN RENDER FUNCTION ---
        renderSystemUi = {
            stopDungeonTicker()
            liveDungeonClockTv = null
            val snap = NovaSystemEngine.getSnapshot(activity)
            val accentHex = if (snap.penaltyActive) "#EF4444" else snap.equippedSkin.primaryHex
            val secHex = if (snap.penaltyActive) "#FB7185" else snap.equippedSkin.secondaryHex
            val bgTopHex = if (snap.penaltyActive) "#EE240812" else "#EE${snap.equippedSkin.bgTopHex.removePrefix("#")}"
            val bgBotHex = if (snap.penaltyActive) "#F20E0308" else "#F2${snap.equippedSkin.bgBotHex.removePrefix("#")}"

            val accent = Color.parseColor(accentHex)
            val sec = Color.parseColor(secHex)
            val bgTop = Color.parseColor(bgTopHex)
            val bgBot = Color.parseColor(bgBotHex)

            fun holoBg(cornerDp: Int = 18): Drawable =
                HologramBoxDrawable(accent, sec, bgTop, bgBot, dp(cornerDp).toFloat(), d, frostSheen = true)

            tvSysTag.setTextColor(accent)
            tvSysTag.text = if (snap.penaltyActive) "[ ! PENALTY ]" else "[ SYSTEM • ${snap.daysToBoard}D ]"

            btnHolidayToggle.text = if (snap.isHolidayToday) (if (snap.isSundayAuto) "SUN 6H" else "HOL 6H") else "SCH 4H"
            btnHolidayToggle.setTextColor(Color.parseColor(if (snap.isHolidayToday) "#FDE047" else "#7DD3FC"))
            btnHolidayToggle.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (snap.isHolidayToday) "#2AFBBF24" else "#2438BDF8"))
                setStroke(dp(1), Color.parseColor(if (snap.isHolidayToday) "#88FBBF24" else "#6638BDF8"))
            }

            btnSoundToggle.text = if (snap.soundEnabled) "SFX:ON" else "SFX:OFF"
            btnSoundToggle.setTextColor(Color.parseColor(if (snap.soundEnabled) "#34D399" else "#94A3B8"))
            btnSoundToggle.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (snap.soundEnabled) "#2410B981" else "#2264748B"))
                setStroke(dp(1), Color.parseColor(if (snap.soundEnabled) "#6634D399" else "#4494A3B8"))
            }

            styleSubTabs(accent)
            bodyContainer.removeAllViews()

            if (snap.penaltyActive) {
                val penCard = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    background = HologramBoxDrawable(Color.parseColor("#EF4444"), Color.parseColor("#FB7185"), Color.parseColor("#EE360914"), Color.parseColor("#F514040A"), dp(16).toFloat(), d, false)
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                }
                penCard.addView(TextView(activity).apply {
                    text = "[ ! PENALTY ZONE ACTIVE ]"; setTextColor(Color.parseColor("#FCA5A5")); textSize = 13f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                })
                penCard.addView(TextView(activity).apply {
                    text = "Complete ${snap.penaltyRemainingMin} min of study (or use Mercy Scroll in Shop) to unlock XP gain again."
                    setTextColor(Color.parseColor("#FECACA")); textSize = 11.5f; setPadding(0, dp(4), 0, 0)
                })
                bodyContainer.addView(penCard)
            }

            when (activeSubTab) {
                // ==================== SUB-TAB 0: [STATUS] ====================
                0 -> {
                    val heroCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(22)
                        setPadding(dp(18), dp(16), dp(18), dp(16))
                    }
                    val heroTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    heroTop.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { marginEnd = dp(14) }
                        setImageDrawable(RankHexDrawable(snap.rank.code, accent, d))
                    })
                    val heroCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    heroCol.addView(TextView(activity).apply {
                        text = "[ PLAYER STATUS ]"; setTextColor(accent); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.14f
                    })
                    heroCol.addView(TextView(activity).apply {
                        text = (if (snap.weeklyTop1Active) "#1 " else "") + snap.playerName
                        textSize = 19f; setTypeface(null, Typeface.BOLD); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        applyNameGlow(this, snap.equippedNameGlowId, snap.weeklyTop1Active)
                    })

                    // Equipped Title Badge with Custom Emblem Icon & Rarity Underline!
                    val titleRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(4), 0, 0)
                    }
                    titleRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(6) }
                        setImageDrawable(EmblemArtDrawable(snap.equippedTitleIcon, locked = false))
                    })
                    titleRow.addView(TextView(activity).apply {
                        text = "${snap.rank.label} • [${snap.equippedTitle}]"
                        setTextColor(Color.parseColor(snap.equippedTitleRarity.primaryHex))
                        textSize = 11.8f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    heroCol.addView(titleRow)
                    heroTop.addView(heroCol)
                    heroCard.addView(heroTop)

                    // Active Buffs Indicator Strip (Permanent + Limited-Time 24h)
                    val totalBuff = snap.permXpBuffPct + snap.tempBuffPct
                    val buffPill = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#2A0EA5E9"), Color.parseColor("#2AF59E0B"))
                        ).apply {
                            cornerRadius = dp(10).toFloat()
                            setStroke(dp(1), Color.parseColor(if (totalBuff > 0) "#88FDE047" else "#3338BDF8"))
                        }
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                    }
                    val buffText = buildString {
                        append("ACTIVE BUFFS: PERM +${snap.permXpBuffPct}% XP")
                        if (snap.tempBuffPct > 0 && snap.tempBuffRemainingMs > 0L) {
                            append("  |  +${snap.tempBuffPct}% (${NovaSystemEngine.formatHoursRemaining(snap.tempBuffRemainingMs)})")
                        } else {
                            append("  |  Unlock Titles for 24h Boost!")
                        }
                    }
                    buffPill.addView(TextView(activity).apply {
                        text = buffText
                        setTextColor(Color.parseColor(if (totalBuff > 0) "#FDE047" else "#94A3B8"))
                        textSize = 10f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    heroCard.addView(buffPill)

                    val xpSpan = (snap.rank.nextXp - snap.rank.minXp).coerceAtLeast(1)
                    val xpPct = (((snap.totalXp - snap.rank.minXp) * 100) / xpSpan).coerceIn(0, 100)
                    heroCard.addView(TextView(activity).apply {
                        text = "TOTAL XP: ${snap.totalXp} / ${snap.rank.nextXp}  (Week Cap: ${snap.weeklyXpEarned}/${NovaSystemEngine.WEEKLY_XP_CAP})"
                        setTextColor(Color.parseColor("#CBD5E1")); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(10), 0, 0)
                    })
                    heroCard.addView(makeHoloProgressBar(xpPct, accent))

                    val pillRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    fun makeMiniStatBox(lbl: String, valStr: String, colHex: String): LinearLayout {
                        return LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
                            setPadding(dp(6), dp(8), dp(6), dp(8))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            addView(TextView(activity).apply { text = valStr; setTextColor(Color.parseColor(colHex)); textSize = 14.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                            addView(TextView(activity).apply { text = lbl; setTextColor(Color.parseColor("#94A3B8")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                        }
                    }
                    pillRow.addView(makeMiniStatBox("COINS", "${snap.coins}", "#FDE047").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) })
                    pillRow.addView(makeMiniStatBox("STREAK", "${snap.streakDays}d", "#34D399").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6) })
                    pillRow.addView(makeMiniStatBox("BADGES", "${snap.ownedTitlesCount}/${snap.totalTitlesCount}", "#C084FC"))
                    heroCard.addView(pillRow)
                    bodyContainer.addView(heroCard)

                    // Widget Effects Studio Card (Snow FREE for all + BGMI/FF-style Live Preview!)
                    val curEffId = NovaSystemEngine.getActiveWidgetEffectId(activity)
                    val curEffDef = NovaSystemEngine.WIDGET_EFFECTS.firstOrNull { it.id == curEffId } ?: NovaSystemEngine.WIDGET_EFFECTS.first()

                    val effCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(18)
                        setPadding(dp(16), dp(13), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val effTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    effTop.addView(TextView(activity).apply {
                        text = "[ EFFECTS SECTION • SNOW FREE ]"
                        setTextColor(Color.parseColor("#BAE6FD")); textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    effTop.addView(TextView(activity).apply {
                        text = curEffDef.tag
                        setTextColor(Color.parseColor("#030917")); textSize = 8.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        background = GradientDrawable().apply { cornerRadius = dp(7).toFloat(); setColor(Color.parseColor(curEffDef.accentHex)) }
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                    })
                    effCard.addView(effTop)

                    effCard.addView(TextView(activity).apply {
                        text = "Active: ${curEffDef.name} • Tap for live animated preview (Snow Free, Sakura/Galaxy/Magic 45–65 C)"
                        setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setPadding(0, dp(5), 0, dp(8))
                    })

                    val ownedEffSet = NovaSystemEngine.getOwnedEffectIds(activity)
                    val allEffs = NovaSystemEngine.WIDGET_EFFECTS
                    var eIdx = 0
                    while (eIdx < allEffs.size) {
                        val rEff = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
                        }
                        for (cSlot in 0 until 2) {
                            val idxE = eIdx + cSlot
                            if (idxE >= allEffs.size) {
                                rEff.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(10), 1f) })
                                continue
                            }
                            val ef = allEffs[idxE]
                            val isSel = ef.id == curEffId
                            val isUnlocked = ef.isFreeForAll || ef.coinCost <= 0 || ownedEffSet.contains(ef.id)
                            val cHex = Color.parseColor(ef.accentHex)
                            val suffixPrice = if (!isUnlocked && ef.coinCost > 0) " (${ef.coinCost}C)" else ""
                            val chipBtn = TextView(activity).apply {
                                text = (if (isSel) "✓ " else "") + ef.name + suffixPrice
                                setTextColor(if (isSel) Color.parseColor("#030917") else Color.WHITE)
                                textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                                background = GradientDrawable().apply {
                                    cornerRadius = dp(10).toFloat()
                                    if (isSel) setColor(cHex)
                                    else {
                                        setColor(Color.parseColor("#A8051226"))
                                        setStroke(dp(1), Color.argb(120, Color.red(cHex), Color.green(cHex), Color.blue(cHex)))
                                    }
                                }
                                setPadding(dp(8), dp(8), dp(8), dp(8))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    if (cSlot == 0) marginEnd = dp(6) else marginStart = dp(6)
                                }
                                setOnClickListener { showWidgetEffectLivePreviewDialog(activity, ef, snap.playerName, snap.rank.code, accent) { renderSystemUi() } }
                            }
                            applySpring(chipBtn)
                            rEff.addView(chipBtn)
                        }
                        effCard.addView(rEff)
                        eIdx += 2
                    }
                    bodyContainer.addView(effCard)

                    // 4 Pure Study Attributes Grid
                    val statsCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    statsCard.addView(TextView(activity).apply {
                        text = "[ ATTRIBUTES — STUDY & DISCIPLINE ]"; setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, 0, 0, dp(10))
                    })
                    val attrRow1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    val attrRow2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) } }
                    fun makeAttrBox(code: String, desc: String, v: Int, cHex: String): LinearLayout {
                        return LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#99040C1C")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
                            setPadding(dp(11), dp(10), dp(11), dp(10))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            val cCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                            cCol.addView(TextView(activity).apply { text = code; setTextColor(Color.parseColor(cHex)); textSize = 13f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                            cCol.addView(TextView(activity).apply { text = desc; setTextColor(Color.parseColor("#94A3B8")); textSize = 9.5f })
                            addView(cCol)
                            addView(TextView(activity).apply { text = "$v"; setTextColor(Color.WHITE); textSize = 19f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                        }
                    }
                    attrRow1.addView(makeAttrBox("INT", "Study & Quiz", snap.statInt, "#38BDF8").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
                    attrRow1.addView(makeAttrBox("FOC", "Dungeon Focus", snap.statFoc, "#C084FC"))
                    attrRow2.addView(makeAttrBox("DIS", "Wake & Limits", snap.statDis, "#FDE047").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8) })
                    attrRow2.addView(makeAttrBox("CON", "Daily Streak", snap.statCon, "#34D399"))
                    statsCard.addView(attrRow1); statsCard.addView(attrRow2)
                    bodyContainer.addView(statsCard)

                    // Today Study Card + Widget Pin
                    val todayCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val studyPct = ((snap.todayTotalStudyMin * 100) / snap.todayTargetStudyMin.coerceAtLeast(1)).coerceIn(0, 100)
                    todayCard.addView(TextView(activity).apply { text = "[ TODAY'S STUDY PROGRESS — $studyPct% ]"; setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                    todayCard.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.todayTotalStudyMin)} / ${NovaSystemEngine.formatMinShort(snap.todayTargetStudyMin)}"
                        setTextColor(Color.WHITE); textSize = 20f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(4), 0, dp(2))
                    })
                    todayCard.addView(TextView(activity).apply {
                        text = "Pass: ${snap.todayPassPctReq}% (${NovaSystemEngine.formatMinShort(snap.todayPassStudyMin)}) • 50%: +3C • 100%: +${if (snap.isHolidayToday) 15 else 10} Coins"
                        setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f
                    })
                    todayCard.addView(makeHoloProgressBar(studyPct, Color.parseColor("#38BDF8")))
                    todayCard.addView(TextView(activity).apply {
                        text = "Apps/PDF: ${NovaSystemEngine.formatMinShort(snap.todayAppStudyMin)} • Dungeon: ${NovaSystemEngine.formatMinShort(snap.todayDungeonMin)} • Offline: ${NovaSystemEngine.formatMinShort(snap.todayOfflineMin)}"
                        setTextColor(Color.parseColor("#94A3B8")); textSize = 10.5f; setPadding(0, dp(8), 0, 0)
                    })
                    bodyContainer.addView(todayCard)

                    val quickRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    quickRow.addView(makeHoloActionBtn("PIN 4x2 WIDGET", "#0284C7", "#1D4ED8") { onPinSystemWidget() }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                    })
                    quickRow.addView(makeHoloActionBtn("TEST OVERLAY", "#0F294A", "#08172E", accent) {
                        showFloatingSystemAlert(activity, "PLAYER AWAKENED (${snap.rank.label})", "Equipped [${snap.equippedTitle}] • Active Buff: +${snap.permXpBuffPct + snap.tempBuffPct}% XP!", isWarning = false)
                    }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    bodyContainer.addView(quickRow)
                }

                // ==================== SUB-TAB 1: [QUESTS & DAILY QUIZ & DUNGEON] ====================
                1 -> {
                    fun makeMiniTag(txt: String, textColorHex: String, bgColorHex: String, strokeHex: String): TextView {
                        return TextView(activity).apply {
                            text = txt
                            setTextColor(Color.parseColor(textColorHex))
                            textSize = 9.2f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            background = GradientDrawable().apply {
                                cornerRadius = dp(7).toFloat()
                                setColor(Color.parseColor(bgColorHex))
                                setStroke(dp(1), Color.parseColor(strokeHex))
                            }
                            setPadding(dp(8), dp(4), dp(8), dp(4))
                        }
                    }

                    // Informative Quest Overview Banner (XP + 25:2 Coin Rules clearly visible!)
                    val qGuideCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = holoBg(16)
                        setPadding(dp(15), dp(12), dp(15), dp(12))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                    }
                    qGuideCard.addView(TextView(activity).apply {
                        text = "[ QUEST REWARD SYSTEM ]"
                        setTextColor(Color.parseColor("#FDE047")); textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    qGuideCard.addView(TextView(activity).apply {
                        text = "• Live Study: +15 XP every 30 min • 50% (+3C) & 100% (+10C / +15C) bonuses\n• Quiz: Daily Quest (40–65 XP) + Practice (+1 XP/right, 30/day) • 25:2 Coins (10/day, 60/wk)\n• Dungeon: +15 XP & +3C/hr • Wake-Up: +25–35 XP & +2C • Rank-Up: +25 to +150C"
                        setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.2f; setLineSpacing(dp(2).toFloat(), 1.15f)
                        setPadding(0, dp(5), 0, 0)
                    })
                    bodyContainer.addView(qGuideCard)

                    // 1. WAKE-UP QUEST CARD (Clean header + status pill)
                    val wakeCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(16); setPadding(dp(16), dp(14), dp(16), dp(14))
                    }
                    val wakeTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    wakeTop.addView(TextView(activity).apply {
                        text = "[ WAKE-UP QUEST ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    wakeTop.addView(
                        when {
                            snap.wakeDoneToday -> makeMiniTag("CLEARED", "#34D399", "#2410B981", "#6634D399")
                            snap.wakeWindowOpenNow -> makeMiniTag("OPEN NOW", "#030917", "#FDE047", "#FEF08A")
                            else -> makeMiniTag("3:50 - 7:00 AM", "#94A3B8", "#241E293B", "#4464748B")
                        }
                    )
                    wakeCard.addView(wakeTop)

                    wakeCard.addView(TextView(activity).apply {
                        text = if (snap.wakeDoneToday) "Morning Awakening Complete" else "Morning Discipline Check-In"
                        setTextColor(Color.WHITE); textSize = 15f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(6), 0, dp(3))
                    })
                    wakeCard.addView(TextView(activity).apply {
                        text = when {
                            snap.wakeDoneToday -> "Morning alarm auto-cancelled • +DIS & Wake XP awarded for today."
                            snap.wakeWindowOpenNow -> "Early Bird active! Solve a quick 5-sec warm-up to claim +15 to +20 XP."
                            else -> "Strictly active between 3:50 AM and 7:00 AM. Opens again tomorrow morning."
                        }
                        setTextColor(Color.parseColor(if (snap.wakeDoneToday) "#6EE7B7" else if (snap.wakeWindowOpenNow) "#FDE047" else "#94A3B8"))
                        textSize = 11.8f; setLineSpacing(dp(2).toFloat(), 1.12f)
                    })
                    if (!snap.wakeDoneToday) {
                        val canCheckIn = snap.wakeWindowOpenNow
                        wakeCard.addView(makeHoloActionBtn(
                            if (canCheckIn) "VERIFY AWAKE NOW" else "LOCKED UNTIL 3:50 AM",
                            if (canCheckIn) "#00E5FF" else "#1E293B",
                            if (canCheckIn) "#0284C7" else "#0F172A",
                            if (canCheckIn) Color.parseColor("#030917") else Color.parseColor("#64748B")
                        ) {
                            showWakeUpChallengeDialog(accent, sec)
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(11) }
                        })
                    }
                    bodyContainer.addView(wakeCard)

                    // 2. DAILY QUIZ QUEST CARD (Sleek chips + Live Auto-Sync — ZERO Practice clutter in Quest mode!)
                    val dq = snap.dailyQuizQuest
                    val quizCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(15), dp(16), dp(15))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val qTopRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    qTopRow.addView(TextView(activity).apply {
                        text = "[ DAILY QUIZ QUEST ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    qTopRow.addView(TextView(activity).apply {
                        text = dq.badgeLabel
                        setTextColor(Color.parseColor("#030917")); textSize = 8.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#FDE047"))
                        ).apply { cornerRadius = dp(7).toFloat() }
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                    })
                    quizCard.addView(qTopRow)

                    quizCard.addView(TextView(activity).apply {
                        text = dq.title
                        setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(6), 0, dp(8))
                    })

                    // Clean 3-Chip Metadata Strip (replaces cramped text!)
                    val qChipsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    qChipsRow.addView(makeMiniTag("${dq.questionCount} MCQs • ${dq.secsPerQ}s", "#7DD3FC", "#240EA5E9", "#5538BDF8").apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    })
                    qChipsRow.addView(makeMiniTag("PASS ${dq.minPassPct}%+", "#BAE6FD", "#2438BDF8", "#557DD3FC").apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                    })
                    qChipsRow.addView(makeMiniTag("+${dq.xpReward} XP • +${dq.coinBonus80}C", "#FDE047", "#24F59E0B", "#66FDE047"))
                    quizCard.addView(qChipsRow)

                    if (snap.todayQuizDone) {
                        val qPct = (snap.todayQuizScore * 100) / snap.todayQuizTotal.coerceAtLeast(1)
                        val clearedBox = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                            background = GradientDrawable().apply {
                                cornerRadius = dp(11).toFloat()
                                setColor(Color.parseColor("#2410B981"))
                                setStroke(dp(1), Color.parseColor("#6634D399"))
                            }
                            setPadding(dp(11), dp(9), dp(11), dp(9))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        val cLeft = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                        cLeft.addView(TextView(activity).apply {
                            text = "CLEARED • ${snap.todayQuizScore}/${snap.todayQuizTotal} ($qPct%)"
                            setTextColor(Color.parseColor("#34D399")); textSize = 12.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        })
                        cLeft.addView(TextView(activity).apply {
                            text = "${snap.todayQuizSubject} • Auto-Synced (#${snap.linkedUidShort})"
                            setTextColor(Color.parseColor("#A7F3D0")); textSize = 10.5f; setPadding(0, dp(2), 0, 0)
                        })
                        clearedBox.addView(cLeft)
                        clearedBox.addView(makeMiniTag("80%+: ${snap.totalQuiz80Passes}/10", "#FDE047", "#26F59E0B", "#55FDE047"))
                        quizCard.addView(clearedBox)
                    } else {
                        quizCard.addView(TextView(activity).apply {
                            text = "Auto-Sync ON (#${snap.linkedUidShort}) • Score & XP sync instantly the moment you finish."
                            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.5f; setLineSpacing(dp(2).toFloat(), 1.12f); setPadding(0, dp(9), 0, 0)
                        })
                    }

                    val qBtnRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    qBtnRow.addView(makeHoloActionBtn(
                        if (snap.todayQuizDone) "PRACTICE MODE" else "ENTER QUEST GATE",
                        "#00E5FF", "#2563EB", Color.parseColor("#030917")
                    ) {
                        NovaSystemEngine.startListeningForTodayQuizSync(activity.applicationContext)
                        try {
                            val url = NovaSystemEngine.buildQuizLaunchUrl(activity, asQuest = !snap.todayQuizDone)
                            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: Throwable) {
                            Toast.makeText(activity, "Open getnovapulse.vercel.app/quiz.html in browser", Toast.LENGTH_LONG).show()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, if (snap.todayQuizDone) 1.55f else 1f)
                            .apply { if (snap.todayQuizDone) marginEnd = dp(8) }
                    })

                    if (snap.todayQuizDone) {
                        qBtnRow.addView(makeHoloActionBtn("SYNC", "#102A4C", "#07162E", Color.parseColor("#7DD3FC")) {
                            NovaSystemEngine.syncQuizResultFromFirebase(activity, forceManual = true) { ok, msg ->
                                showFloatingSystemAlert(activity, if (ok) "QUEST SYNCED!" else "SYNC STATUS", msg, isWarning = !ok)
                                renderSystemUi()
                            }
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f) })
                    }
                    quizCard.addView(qBtnRow)
                    bodyContainer.addView(quizCard)

                    // 3. STUDY DUNGEON CARD (Clean chips + crisp copy)
                    val dun = snap.dungeon
                    val dunCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(15), dp(16), dp(15))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val dunTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    dunTop.addView(TextView(activity).apply {
                        text = if (dun.active) "[ STUDY DUNGEON • LIVE ]" else "[ STUDY DUNGEON ]"
                        setTextColor(if (dun.active) Color.parseColor("#34D399") else accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    dunTop.addView(makeMiniTag("TODAY: ${dun.dungeonXpToday}/${dun.dungeonMaxXpToday} XP", "#FDE047", "#26F59E0B", "#66FDE047"))
                    dunCard.addView(dunTop)

                    if (!dun.active) {
                        dunCard.addView(TextView(activity).apply {
                            text = "Deep Focus Book Session"
                            setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(6), 0, dp(8))
                        })
                        val dChips = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                        dChips.addView(makeMiniTag("+15 XP • +3C / HR", "#34D399", "#2410B981", "#5534D399").apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        })
                        dChips.addView(makeMiniTag("40M CHECK", "#7DD3FC", "#240EA5E9", "#5538BDF8").apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                        })
                        dChips.addView(makeMiniTag("PARENT PAUSE", "#C084FC", "#248B5CF6", "#55C084FC"))
                        dunCard.addView(dChips)

                        dunCard.addView(TextView(activity).apply {
                            text = "Lock your phone & study with books. Parent Pause safely freezes both timer and awake check."
                            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.8f; setLineSpacing(dp(2).toFloat(), 1.14f); setPadding(0, dp(9), 0, dp(12))
                        })
                        dunCard.addView(makeHoloActionBtn("ENTER DUNGEON", "#00E5FF", "#2563EB", Color.parseColor("#030917")) {
                            val (ok, msg) = NovaSystemEngine.startDungeon(activity)
                            if (ok) showFloatingSystemAlert(activity, "DUNGEON GATE OPENED", msg, isWarning = false)
                            renderSystemUi()
                        }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
                    } else {
                        val totalSec = dun.elapsedMs / 1000L
                        val clockTv = TextView(activity).apply {
                            text = String.format(Locale.ENGLISH, "%02d:%02d:%02d", totalSec / 3600L, (totalSec % 3600L) / 60L, totalSec % 60L)
                            setTextColor(if (dun.paused) Color.parseColor("#FDE047") else Color.WHITE)
                            textSize = 34f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4))
                        }
                        liveDungeonClockTv = clockTv
                        dunCard.addView(clockTv)
                        dunCard.addView(TextView(activity).apply {
                            text = if (dun.paused) "PAUSED (${dun.pauseReason.ifBlank { "Parent Pause" }}) • Awake Check Frozen" else "SESSION RUNNING • Stay locked in with books!"
                            setTextColor(Color.parseColor(if (dun.paused) "#FDE047" else "#34D399")); textSize = 11.2f; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12))
                        })
                        if (dun.awakeCheckPending) {
                            dunCard.addView(makeHoloActionBtn("CONFIRM I AM AWAKE", "#FDE047", "#F59E0B", Color.parseColor("#030917")) {
                                val (_, msg) = NovaSystemEngine.confirmDungeonAwakeCheck(activity)
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                renderSystemUi()
                            }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) } })
                        }
                        val dBtnRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                        val pauseOrResume = if (dun.paused) {
                            makeHoloActionBtn("RESUME", "#34D399", "#059669", Color.parseColor("#030917")) {
                                Toast.makeText(activity, NovaSystemEngine.resumeDungeon(activity).second, Toast.LENGTH_SHORT).show(); renderSystemUi()
                            }
                        } else {
                            makeHoloActionBtn("PARENT PAUSE", "#3B2809", "#241806", Color.parseColor("#FDE047")) {
                                Toast.makeText(activity, NovaSystemEngine.pauseDungeon(activity, "Parent Pause").second, Toast.LENGTH_SHORT).show(); renderSystemUi()
                            }
                        }
                        dBtnRow.addView(pauseOrResume.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) } })
                        dBtnRow.addView(makeHoloActionBtn("EXIT & CLAIM", "#38BDF8", "#0284C7") {
                            val (ok, msg) = NovaSystemEngine.finishDungeon(activity)
                            showFloatingSystemAlert(activity, if (ok) "DUNGEON CLEARED" else "DUNGEON ENDED", msg, isWarning = !ok)
                            renderSystemUi()
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                        dunCard.addView(dBtnRow)
                        ensureDungeonTickerRunning()
                    }
                    bodyContainer.addView(dunCard)

                    // 4. OFFLINE BOOK STUDY QUOTA CARD
                    val offCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(15), dp(16), dp(15))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val remOff = (snap.weeklyOfflineQuotaMin - snap.weeklyOfflineUsedMin).coerceAtLeast(0)
                    val offPct = ((snap.weeklyOfflineUsedMin * 100) / snap.weeklyOfflineQuotaMin.coerceAtLeast(1)).coerceIn(0, 100)
                    val offTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    offTop.addView(TextView(activity).apply {
                        text = "[ OFFLINE BOOK STUDY ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    offTop.addView(makeMiniTag("30% WEEKLY", "#C084FC", "#248B5CF6", "#66C084FC"))
                    offCard.addView(offTop)

                    val offStatRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(7); bottomMargin = dp(2) }
                    }
                    offStatRow.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.weeklyOfflineUsedMin)} / ${NovaSystemEngine.formatMinShort(snap.weeklyOfflineQuotaMin)}"
                        setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    offStatRow.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(remOff)} LEFT"
                        setTextColor(Color.parseColor("#A78BFA")); textSize = 11f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    offCard.addView(offStatRow)
                    offCard.addView(makeHoloProgressBar(offPct, Color.parseColor("#A78BFA")))
                    offCard.addView(makeHoloActionBtn(
                        if (remOff > 0) "+ LOG OFFLINE STUDY" else "QUOTA LOCKED UNTIL MONDAY",
                        if (remOff > 0) "#2563EB" else "#1E293B",
                        if (remOff > 0) "#4F46E5" else "#0F172A"
                    ) { showClaimOfflineStudyDialog(remOff, accent, sec) }.apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    })
                    val recentLogs = NovaSystemEngine.getOfflineLogs(activity).take(3)
                    if (recentLogs.isNotEmpty()) {
                        val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH)
                        for (log in recentLogs) {
                            offCard.addView(TextView(activity).apply {
                                text = "• ${log.minutes}m — ${log.topic} (${fmt.format(Date(log.timestampMs))})"
                                setTextColor(Color.parseColor("#94A3B8")); textSize = 10.8f; setPadding(dp(2), dp(6), dp(2), 0)
                            })
                        }
                    }
                    bodyContainer.addView(offCard)

                    // 5. WEEKLY BOSS RAID CARD
                    val bossCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(15), dp(16), dp(15))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val bossTop = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    bossTop.addView(TextView(activity).apply {
                        text = "[ WEEKLY BOSS RAID ]"
                        setTextColor(Color.parseColor("#FDE047")); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    bossTop.addView(
                        if (snap.bossRaidDoneThisWeek) makeMiniTag("CONQUERED", "#34D399", "#2410B981", "#6634D399")
                        else makeMiniTag("+100 XP • +20C", "#030917", "#FDE047", "#FEF08A")
                    )
                    bossCard.addView(bossTop)

                    bossCard.addView(TextView(activity).apply {
                        text = if (snap.bossRaidDoneThisWeek) "Weekly Boss Conquered" else "3-Hour Full Board PYQ Paper"
                        setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD); setPadding(0, dp(6), 0, dp(3))
                    })
                    bossCard.addView(TextView(activity).apply {
                        text = if (snap.bossRaidDoneThisWeek) "Reward claimed! Next Boss Raid unlocks Monday at 5:00 AM." else "Complete 1 full 3-hour UP Board PYQ paper or major chapter mock to defeat the Boss."
                        setTextColor(Color.parseColor(if (snap.bossRaidDoneThisWeek) "#6EE7B7" else "#CBD5E1"))
                        textSize = 11.8f; setLineSpacing(dp(2).toFloat(), 1.12f)
                    })
                    if (!snap.bossRaidDoneThisWeek) {
                        bossCard.addView(makeHoloActionBtn("CLAIM BOSS RAID", "#F59E0B", "#D97706", Color.parseColor("#030917")) { showBossRaidDialog(accent, sec) }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(11) }
                        })
                    }
                    bodyContainer.addView(bossCard)
                }

                // ==================== SUB-TAB 2: [LIMITS] ====================
                2 -> {
                    if (!UsageTrackerManager.hasUsageAccessPermission(activity)) {
                        val warnCard = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; background = holoBg(16); setPadding(dp(15), dp(14), dp(15), dp(14))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) }
                        }
                        warnCard.addView(TextView(activity).apply { text = "ENABLE USAGE ACCESS FOR REAL-TIME TRACKING"; setTextColor(Color.parseColor("#FDE047")); textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                        warnCard.addView(TextView(activity).apply { text = "Grant Usage Access once so the System auto-tracks games & social apps."; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.5f; setPadding(0, dp(4), 0, dp(10)) })
                        warnCard.addView(makeHoloActionBtn("OPEN USAGE ACCESS", "#FDE047", "#F59E0B", Color.parseColor("#030917")) { onOpenUsageSettings() }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        })
                        bodyContainer.addView(warnCard)
                    }

                    val socCard = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(14), dp(16), dp(14)) }
                    val socPct = ((snap.todaySocialMin * 100) / snap.todaySocialLimitMin.coerceAtLeast(1)).coerceIn(0, 150)
                    val socStatus = when {
                        snap.todaySocialMin > snap.todaySocialLimitMin -> "OVER LIMIT (-10 XP / 15m)"
                        socPct <= 10 -> "MONK MODE (<=10%): +10 XP + 2 COINS"
                        socPct <= 20 -> "ELITE CONTROL (<=20%): +5 XP"
                        else -> "WITHIN LIMIT (+15 XP BASE)"
                    }
                    val socCol = when {
                        snap.todaySocialMin > snap.todaySocialLimitMin -> "#EF4444"
                        socPct <= 10 -> "#FDE047"
                        socPct <= 20 -> "#34D399"
                        else -> "#38BDF8"
                    }
                    socCard.addView(TextView(activity).apply {
                        text = if (snap.isDeveloperMode) "[ DAILY SOCIAL SHIELD — IG, SNAPCHAT, X ]" else "[ DAILY SOCIAL SHIELD — IG, SNAPCHAT, FB, X ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    socCard.addView(TextView(activity).apply {
                        val exNote = if (snap.isDeveloperMode) "(YouTube, WhatsApp & Facebook Excluded)" else "(YouTube & WhatsApp Excluded)"
                        text = "${NovaSystemEngine.formatMinShort(snap.todaySocialMin)} / ${NovaSystemEngine.formatMinShort(snap.todaySocialLimitMin)}  $exNote"
                        setTextColor(Color.WHITE); textSize = 13.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(5), 0, dp(2))
                    })
                    socCard.addView(TextView(activity).apply { text = socStatus; setTextColor(Color.parseColor(socCol)); textSize = 11f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                    socCard.addView(makeHoloProgressBar(socPct.coerceAtMost(100), Color.parseColor(socCol)))
                    val socApps = NovaSystemEngine.queryTodaySocialBreakdown(activity)
                    if (socApps.isEmpty()) {
                        socCard.addView(TextView(activity).apply { text = "• 0m used today — Monk Mode bonus active!"; setTextColor(Color.parseColor("#34D399")); textSize = 11f; setPadding(0, dp(8), 0, 0) })
                    } else {
                        for (a in socApps.take(5)) {
                            socCard.addView(TextView(activity).apply { text = "• ${a.label}: ${NovaSystemEngine.formatMinShort(a.minutes)}"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.5f; setPadding(0, dp(5), 0, 0) })
                        }
                    }
                    bodyContainer.addView(socCard)

                    val gameCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(18); setPadding(dp(16), dp(14), dp(16), dp(14))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                    }
                    val gamePct = ((snap.weeklyGameMin * 100) / snap.weeklyGameLimitMin.coerceAtLeast(1)).coerceIn(0, 150)
                    val gameLeft = (snap.weeklyGameLimitMin - snap.weeklyGameMin).coerceAtLeast(0)
                    val gameCol = when {
                        snap.weeklyGameMin > snap.weeklyGameLimitMin -> "#EF4444"
                        gameLeft <= 120 -> "#FDE047"
                        else -> "#34D399"
                    }
                    gameCard.addView(TextView(activity).apply {
                        text = if (snap.isDeveloperMode) "[ WEEKLY GAMES TANK — BGMI ONLY • ${snap.weeklyGameLimitMin / 60}H ]" else "[ WEEKLY GAMES TANK — ${snap.weeklyGameLimitMin / 60}H LIMIT ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    gameCard.addView(TextView(activity).apply {
                        text = "${NovaSystemEngine.formatMinShort(snap.weeklyGameMin)} / ${NovaSystemEngine.formatMinShort(snap.weeklyGameLimitMin)}  (Left: ${NovaSystemEngine.formatMinShort(gameLeft)})"
                        setTextColor(Color.WHITE); textSize = 14.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(5), 0, dp(2))
                    })
                    gameCard.addView(TextView(activity).apply {
                        text = if (snap.weeklyGameMin > snap.weeklyGameLimitMin) "LIMIT BREACHED! -20 XP per extra 15 min" else if (gameLeft <= 120) "CAUTION: Less than 2 hours left this week!" else "Under control • Stay within ${snap.weeklyGameLimitMin / 60}h for Sunday +100 XP & +25 Coins"
                        setTextColor(Color.parseColor(gameCol)); textSize = 11f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    gameCard.addView(makeHoloProgressBar(gamePct.coerceAtMost(100), Color.parseColor(gameCol)))
                    val gameApps = NovaSystemEngine.queryWeeklyGameBreakdown(activity)
                    if (gameApps.isEmpty()) {
                        gameCard.addView(TextView(activity).apply { text = "• 0m tracked gaming this week."; setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setPadding(0, dp(8), 0, 0) })
                    } else {
                        for (g in gameApps.take(6)) {
                            gameCard.addView(TextView(activity).apply { text = "• ${g.label}: ${NovaSystemEngine.formatMinShort(g.minutes)}"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11.5f; setPadding(0, dp(5), 0, 0) })
                        }
                    }

                    if (snap.isDeveloperMode) {
                        gameCard.addView(TextView(activity).apply {
                            text = "DEV FILTER ACTIVE: Only BGMI is tracked for your account (Free Fire & other games auto-excluded; normal users track all games)."
                            setTextColor(Color.parseColor("#7DD3FC")); textSize = 10.5f
                            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#2238BDF8")); setStroke(dp(1), Color.parseColor("#5538BDF8")) }
                            setPadding(dp(11), dp(9), dp(11), dp(9))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        })
                    } else {
                        val lockLabel = if (snap.canEditIgnoredGamesNow) "IGNORED GAMES (${snap.ignoredGamesCount}) — EDITABLE NOW" else "IGNORED GAMES (${snap.ignoredGamesCount}) — LOCKED UNTIL MONDAY"
                        gameCard.addView(makeHoloActionBtn(lockLabel, "#0D2442", "#07152B", Color.parseColor("#7DD3FC")) { showIgnoredGamesPickerDialog(accent, sec) }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
                        })
                    }
                    bodyContainer.addView(gameCard)
                }

                // ==================== SUB-TAB 3: [2-COL SOLO LEVELING SHOP] ====================
                3 -> {
                    val ownedCosmCount = NovaSystemEngine.getOwnedCosmeticCount(activity)
                    val totalCosmCount = NovaSystemEngine.SHOP_ITEMS.count { it.isCosmetic }
                    val offOwned = NovaSystemEngine.getShopItemOwnedCount(activity, "offline_boost")
                    val gpOwned = NovaSystemEngine.getShopItemOwnedCount(activity, "game_pass")

                    val vaultCard = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; background = holoBg(20); setPadding(dp(16), dp(14), dp(16), dp(14)) }
                    val vaultRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    val vCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    vCol.addView(TextView(activity).apply { text = "[ SYSTEM COIN VAULT ]"; setTextColor(accent); textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); letterSpacing = 0.12f })
                    vCol.addView(TextView(activity).apply { text = "${snap.coins} COINS"; setTextColor(Color.parseColor("#FDE047")); textSize = 24f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
                    vaultRow.addView(vCol)
                    vaultRow.addView(makeHoloActionBtn("DEFAULT BLUE", "#0E2A47", "#07152B", Color.parseColor("#7DD3FC")) {
                        NovaSystemEngine.resetToDefaultSkin(activity); renderSystemUi()
                    })
                    vaultCard.addView(vaultRow)

                    val invRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } }
                    fun makeInvPill(txt: String, colHex: String): TextView = TextView(activity).apply {
                        text = txt; setTextColor(Color.parseColor(colHex)); textSize = 9.3f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#AA040C1C")); setStroke(dp(1), Color.parseColor("#4438BDF8")) }
                        setPadding(dp(5), dp(6), dp(5), dp(6)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    invRow.addView(makeInvPill("OWNED $ownedCosmCount/$totalCosmCount", "#C084FC").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5) })
                    invRow.addView(makeInvPill("SHIELD x${snap.streakShields}", "#38BDF8").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5) })
                    invRow.addView(makeInvPill("SCROLL x${snap.mercyScrolls}", "#FDE047").apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(5) })
                    invRow.addView(makeInvPill("PASS ${offOwned + gpOwned}/2", "#34D399"))
                    vaultCard.addView(invRow)
                    bodyContainer.addView(vaultCard)

                    // 3 Clean Shop Section Tabs: BUFF • TITLE • ITEM
                    val shopSecRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(13).toFloat()
                            setColor(Color.parseColor("#CC061328"))
                            setStroke(dp(1), Color.parseColor("#4438BDF8"))
                        }
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                    }
                    val shopSections = listOf("BUFF" to "BUFF", "TITLE" to "TITLE", "ITEM" to "ITEM")
                    for ((sKey, sLbl) in shopSections) {
                        val sel = activeShopSection == sKey
                        shopSecRow.addView(TextView(activity).apply {
                            text = sLbl
                            setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                            textSize = 10.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                            background = if (sel) GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(accent) } else null
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            setOnClickListener {
                                if (activeShopSection != sKey) {
                                    activeShopSection = sKey
                                    NovaSystemEngine.playSystemSound(activity, NovaSystemEngine.SoundKind.NOTIFY)
                                    renderSystemUi()
                                }
                            }
                        })
                    }
                    bodyContainer.addView(shopSecRow)

                    val ownedSet = NovaSystemEngine.getOwnedItems(activity)
                    val items = NovaSystemEngine.SHOP_ITEMS.filter { it ->
                        when (activeShopSection) {
                            "BUFF" -> it.tag in setOf("WEEKLY", "DEFENSE", "RARE")
                            "TITLE" -> it.tag == "TITLE"
                            else -> it.tag in setOf("NAME_GLOW", "PFP_ANIM", "SKIN", "WINTER", "ITEM", "WIDGET")
                        }
                    }
                    var idxItem = 0
                    while (idxItem < items.size) {
                        val gridRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        for (colSlot in 0 until 2) {
                            val itemIdx = idxItem + colSlot
                            if (itemIdx >= items.size) {
                                gridRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(10), 1f) })
                                continue
                            }
                            val item = items[itemIdx]
                            val ownedQty = NovaSystemEngine.getShopItemOwnedCount(activity, item.id)
                            val isSnowDevFree = item.id == "extra_snowy_pack" && snap.snowPackOwned
                            val isOwnedCosmetic = isSnowDevFree || (item.isCosmetic && ownedSet.contains(item.id))
                            val isEquipped = when {
                                item.id == "extra_snowy_pack" -> snap.snowWhiteThemeActive
                                item.id.startsWith("eff_") -> snap.activeWidgetEffectId == item.id
                                item.tag == "SKIN" -> snap.equippedSkin.id == item.id
                                item.tag == "TITLE" -> snap.equippedTitleId == item.id
                                item.tag == "NAME_GLOW" -> snap.equippedNameGlowId == item.id
                                item.tag == "PFP_ANIM" -> snap.equippedPfpAnimId == item.id
                                else -> false
                            }

                            val rStart = Color.parseColor(item.rarity.primaryHex)
                            val rEnd = Color.parseColor(item.rarity.secondaryHex)

                            val card = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                                background = ShopCardFrameDrawable(accent, rStart, rStart, rEnd, d)
                                setPadding(dp(10), dp(10), dp(10), dp(14))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    if (colSlot == 0) marginEnd = dp(5) else marginStart = dp(5)
                                }
                                setOnClickListener {
                                    if (item.tag == "NAME_GLOW" || item.tag == "PFP_ANIM") {
                                        showNameAndPfpPreviewDialog(
                                            activity = activity,
                                            playerName = snap.playerName,
                                            rankLabel = snap.rank.label,
                                            weeklyXp = snap.weeklyXpEarned,
                                            defaultAccent = accent,
                                            glowId = if (item.tag == "NAME_GLOW") item.id else "",
                                            pfpId = if (item.tag == "PFP_ANIM") item.id else "",
                                            titleStr = item.name,
                                            accentHexStr = item.rarity.primaryHex,
                                            costCoins = if (isOwnedCosmetic) 0 else item.cost
                                        ) {
                                            val (ok, msg) = NovaSystemEngine.buyOrEquipShopItem(activity, item.id)
                                            if (ok) showFloatingSystemAlert(activity, "SYSTEM SHOP", msg, isWarning = false)
                                            else Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                            renderSystemUi()
                                        }
                                    } else if (item.id.startsWith("eff_")) {
                                        val efDef = NovaSystemEngine.WIDGET_EFFECTS.firstOrNull { it.id == item.id }
                                        if (efDef != null) {
                                            showWidgetEffectLivePreviewDialog(activity, efDef, snap.playerName, snap.rank.code, accent) { renderSystemUi() }
                                        }
                                    } else if (item.tag == "WIDGET") {
                                        showPremiumWidgetShopPreviewDialog(activity, item, accent, isOwnedCosmetic) { renderSystemUi() }
                                    } else {
                                        showFloatingSystemAlert(
                                            activity,
                                            "[${item.rarity.label}] ${item.name}",
                                            "${item.desc}\n\nOwned: $ownedQty  •  Price: ${if (item.id == "extra_snowy_pack" || (isSnowDevFree && snap.isDeveloperMode)) "FREE FOR ALL" else "${item.cost} Coins"}",
                                            isWarning = false,
                                            autoDismissMs = 5200L
                                        )
                                    }
                                }
                            }
                            applySpring(card)

                            val badgeRow = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            }
                            val itemKindTag = when {
                                item.id.startsWith("eff_") -> "WIDGET EFFECT"
                                item.tag == "WIDGET" -> "PAID WIDGET"
                                item.tag == "SKIN" -> "WIDGET SKIN"
                                item.tag == "NAME_GLOW" -> "NAME GLOW"
                                item.tag == "PFP_ANIM" -> "PFP ANIM"
                                item.tag == "WINTER" -> "FROST PACK"
                                else -> item.rarity.label
                            }
                            badgeRow.addView(TextView(activity).apply {
                                text = "$itemKindTag • ${item.rarity.label}"
                                setTextColor(rStart); textSize = 7.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            val ownedText = when {
                                isEquipped -> "ACTIVE"
                                isSnowDevFree && snap.isDeveloperMode -> "DEV FREE"
                                ownedQty > 0 -> "OWNED: $ownedQty"
                                else -> "OWNED: 0"
                            }
                            val ownedCol = when {
                                isEquipped -> "#4ADE80"
                                ownedQty > 0 || isSnowDevFree -> "#FDE047"
                                else -> "#94A3B8"
                            }
                            badgeRow.addView(TextView(activity).apply {
                                text = ownedText; setTextColor(Color.parseColor(ownedCol)); textSize = 8.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor(if (ownedQty > 0 || isEquipped) "#33143B2E" else "#66040C1C")); setStroke(dp(1), Color.parseColor(ownedCol)) }
                                setPadding(dp(5), dp(2), dp(5), dp(2))
                            })
                            card.addView(badgeRow)

                            card.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { topMargin = dp(6); bottomMargin = dp(4) }
                                setImageDrawable(EmblemArtDrawable(item.id, locked = false))
                            })
                            card.addView(TextView(activity).apply {
                                text = item.name; setTextColor(Color.WHITE); textSize = 12f; setTypeface(null, Typeface.BOLD)
                                gravity = Gravity.CENTER; minLines = 2; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(2), dp(2), dp(2), dp(8))
                            })

                            val canUseMercyNow = item.id == "mercy_scroll" && ownedQty > 0 && snap.penaltyActive
                            val btnPill = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34))
                                background = RippleDrawable(
                                    ColorStateList.valueOf(Color.parseColor("#55FFFFFF")),
                                    GradientDrawable(
                                        GradientDrawable.Orientation.LEFT_RIGHT,
                                        when {
                                            isEquipped -> intArrayOf(Color.parseColor("#143B2E"), Color.parseColor("#0D2820"))
                                            canUseMercyNow -> intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#B91C1C"))
                                            isOwnedCosmetic -> intArrayOf(Color.parseColor("#0284C7"), Color.parseColor("#2563EB"))
                                            else -> intArrayOf(Color.parseColor("#2B1E08"), Color.parseColor("#181004"))
                                        }
                                    ).apply {
                                        cornerRadius = dp(17).toFloat()
                                        setStroke(dp(1), Color.parseColor(when { isEquipped -> "#4ADE80"; canUseMercyNow -> "#FCA5A5"; isOwnedCosmetic -> "#7DD3FC"; else -> "#F59E0B" }))
                                    },
                                    null
                                )
                                setOnClickListener {
                                    if (isEquipped && item.id != "extra_snowy_pack" && item.tag != "NAME_GLOW" && item.tag != "PFP_ANIM") return@setOnClickListener
                                    val (ok, msg) = NovaSystemEngine.buyOrEquipShopItem(activity, item.id)
                                    if (ok) showFloatingSystemAlert(activity, "SYSTEM SHOP", msg, isWarning = false)
                                    else Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                                    renderSystemUi()
                                }
                            }
                            applySpring(btnPill)

                            if (!isEquipped && !isOwnedCosmetic && !canUseMercyNow) {
                                btnPill.addView(TextView(activity).apply {
                                    text = "C"; setTextColor(Color.parseColor("#78350F")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#D97706"))).apply { shape = GradientDrawable.OVAL }
                                    layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(5) }
                                })
                            }
                            val isDevFreeNow = NovaSystemEngine.isFreeForDevItem(item)
                            val pillLbl = when {
                                item.id == "extra_snowy_pack" && isOwnedCosmetic -> if (snap.snowWhiteThemeActive) "WHITE ON" else "TOGGLE WHITE"
                                isEquipped -> "ACTIVE"
                                canUseMercyNow -> "USE SCROLL"
                                isDevFreeNow && !isEquipped -> "FREE (EQUIP)"
                                item.tag == "WIDGET" && isOwnedCosmetic -> "UNLOCKED"
                                isOwnedCosmetic -> "EQUIP"
                                else -> "${item.cost} C"
                            }
                            btnPill.addView(TextView(activity).apply {
                                text = pillLbl
                                setTextColor(Color.parseColor(when { isEquipped -> "#4ADE80"; isOwnedCosmetic || canUseMercyNow -> "#FFFFFF"; else -> "#FDE047" }))
                                textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                            card.addView(btnPill)
                            gridRow.addView(card)
                        }
                        bodyContainer.addView(gridRow)
                        idxItem += 2
                    }
                }

                // ==================== SUB-TAB 4: [BADGES — ACHIEVEMENTS, TITLES & RARITY LINES] ====================
                4 -> {
                    val allTitles = NovaSystemEngine.getAllTitleProgressList(activity)
                    val sortedTitles = allTitles.sortedByDescending { if (it.owned) 1 else 0 }

                    // Top Hall of Achievements Summary + Rarity Legend
                    val hallCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL; background = holoBg(20); setPadding(dp(16), dp(14), dp(16), dp(14))
                    }
                    hallCard.addView(TextView(activity).apply {
                        text = "[ HALL OF TITLES & ACHIEVEMENTS (${snap.ownedTitlesCount}/${snap.totalTitlesCount}) ]"
                        setTextColor(accent); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    hallCard.addView(TextView(activity).apply {
                        text = "Permanent Buff: +${snap.permXpBuffPct}% XP (Cap +15%)  •  Every unlock triggers a 24h Boost!"
                        setTextColor(Color.parseColor("#FDE047")); textSize = 11f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(5), 0, dp(8))
                    })

                    // Rarity Legend Strip (Grey, Blue, Yellow, Red, Yellow+Red Mythic!)
                    val legendRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                    for (tier in NovaSystemEngine.RarityTier.values()) {
                        val chip = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(3) }
                        }
                        chip.addView(TextView(activity).apply {
                            text = tier.label; setTextColor(Color.parseColor(tier.primaryHex)); textSize = 7.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                        })
                        chip.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply { topMargin = dp(3) }
                            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor(tier.primaryHex), Color.parseColor(tier.secondaryHex))).apply { cornerRadius = dp(2).toFloat() }
                        })
                        legendRow.addView(chip)
                    }
                    hallCard.addView(legendRow)
                    bodyContainer.addView(hallCard)

                    // Grand MYTHIC Showcase Banner (Reach S-Rank 10000 XP = Board 85%+ Guaranteed!)
                    val mythicEntry = allTitles.first { it.def.rarity == NovaSystemEngine.RarityTier.MYTHIC }
                    val mythicPct = ((snap.totalXp * 100) / 10000).coerceIn(0, 100)
                    val mythicCard = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        background = ShopCardFrameDrawable(
                            Color.parseColor("#FDE047"),
                            Color.parseColor("#EF4444"),
                            Color.parseColor("#FDE047"),
                            Color.parseColor("#EF4444"),
                            d,
                            dimmed = false
                        )
                        setPadding(dp(14), dp(14), dp(14), dp(16))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                    }
                    val mRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    mRow.addView(ImageView(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { marginEnd = dp(12) }
                        setImageDrawable(EmblemArtDrawable("mythic_crown", locked = !mythicEntry.owned))
                    })
                    val mCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    mCol.addView(TextView(activity).apply {
                        text = "[ MYTHIC GRAND REWARD • S-RANK = BOARD 85%+ ]"
                        setTextColor(Color.parseColor("#FDE047")); textSize = 9.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    })
                    mCol.addView(TextView(activity).apply {
                        text = mythicEntry.def.name; setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
                    })
                    mCol.addView(TextView(activity).apply {
                        text = "Auto-unlocks the moment you hit S-Rank (10,000 XP) — Board 85%+ Guaranteed! PERM +6% XP + Fire-Gold Widget Aura."
                        setTextColor(Color.parseColor("#FECACA")); textSize = 10.5f; setPadding(0, dp(3), 0, 0)
                    })
                    mRow.addView(mCol)
                    mythicCard.addView(mRow)
                    mythicCard.addView(makeHoloProgressBar(mythicPct, Color.parseColor("#FDE047")))
                    mythicCard.addView(makeHoloActionBtn(
                        when {
                            mythicEntry.equipped -> "EQUIPPED — MYTHIC MONARCH (BOARD 85%+)"
                            mythicEntry.owned -> "EQUIP ASCENDED MONARCH"
                            else -> "S-RANK PROGRESS: ${snap.totalXp} / 10000 XP ($mythicPct%)"
                        },
                        if (mythicEntry.owned) "#F59E0B" else "#3B1219",
                        if (mythicEntry.owned) "#DC2626" else "#1F090E",
                        if (mythicEntry.owned) Color.WHITE else Color.parseColor("#FDE047")
                    ) {
                        if (mythicEntry.owned) {
                            val (_, msg) = NovaSystemEngine.equipTitle(activity, mythicEntry.def.id)
                            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                            renderSystemUi()
                        } else {
                            showFloatingSystemAlert(
                                activity,
                                "ASCENDED MONARCH (MYTHIC)",
                                "Grind to S-Rank (10,000 XP) before 5 Feb 2027! Auto-unlocks immediately on reaching S-Rank — Board 85%+ Guaranteed!",
                                isWarning = false
                            )
                        }
                    }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } })
                    bodyContainer.addView(mythicCard)

                    // 2-Column Owned & Unowned Titles/Achievements Grid!
                    val nonMythic = sortedTitles.filter { it.def.rarity != NovaSystemEngine.RarityTier.MYTHIC }
                    var tIdx = 0
                    while (tIdx < nonMythic.size) {
                        val gRow = LinearLayout(activity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                        }
                        for (colSlot in 0 until 2) {
                            val i = tIdx + colSlot
                            if (i >= nonMythic.size) {
                                gRow.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, dp(10), 1f) })
                                continue
                            }
                            val entry = nonMythic[i]
                            val def = entry.def
                            val rStart = Color.parseColor(def.rarity.primaryHex)
                            val rEnd = Color.parseColor(def.rarity.secondaryHex)

                            val card = LinearLayout(activity).apply {
                                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                                background = ShopCardFrameDrawable(rStart, rEnd, rStart, rEnd, d, dimmed = !entry.owned)
                                setPadding(dp(10), dp(10), dp(10), dp(14))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    if (colSlot == 0) marginEnd = dp(5) else marginStart = dp(5)
                                }
                                setOnClickListener {
                                    showFloatingSystemAlert(
                                        activity,
                                        "[${def.rarity.label}] ${def.name}",
                                        "Unlock: ${def.unlockHint}\n\nBuff: ${def.permExtraNote}",
                                        isWarning = false,
                                        autoDismissMs = 5200L
                                    )
                                }
                            }
                            applySpring(card)

                            val topB = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            }
                            topB.addView(TextView(activity).apply {
                                text = def.rarity.label; setTextColor(rStart); textSize = 8.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            topB.addView(TextView(activity).apply {
                                text = if (entry.equipped) "EQUIPPED" else if (entry.owned) "OWNED" else "LOCKED"
                                setTextColor(Color.parseColor(if (entry.equipped) "#4ADE80" else if (entry.owned) "#FDE047" else "#64748B"))
                                textSize = 8.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            })
                            card.addView(topB)

                            card.addView(ImageView(activity).apply {
                                layoutParams = LinearLayout.LayoutParams(dp(68), dp(68)).apply { topMargin = dp(6); bottomMargin = dp(4) }
                                setImageDrawable(EmblemArtDrawable(def.iconKind, locked = !entry.owned))
                            })

                            card.addView(TextView(activity).apply {
                                text = def.name
                                setTextColor(if (entry.owned) Color.WHITE else Color.parseColor("#94A3B8"))
                                textSize = 12.2f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                            })
                            card.addView(TextView(activity).apply {
                                text = if (def.permXpBonusPct > 0) "PERM +${def.permXpBonusPct}% XP" else "24h +${def.tempBuffPct}% XP"
                                setTextColor(rStart); textSize = 9.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(6))
                            })

                            if (!entry.owned && !def.isPaid && entry.targetVal > 1) {
                                val pPct = (entry.currentVal * 100) / entry.targetVal.coerceAtLeast(1)
                                card.addView(makeHoloProgressBar(pPct, rStart))
                                card.addView(TextView(activity).apply {
                                    text = "${entry.currentVal} / ${entry.targetVal}"
                                    setTextColor(Color.parseColor("#94A3B8")); textSize = 9f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); setPadding(0, dp(3), 0, dp(4))
                                })
                            } else {
                                card.addView(TextView(activity).apply {
                                    text = if (def.isPaid) "Shop: ${def.costCoins} C" else if (entry.owned) "Unlocked" else "Tap for hint"
                                    setTextColor(Color.parseColor("#94A3B8")); textSize = 9.5f; gravity = Gravity.CENTER; setPadding(0, dp(2), 0, dp(6))
                                })
                            }

                            val actionLbl = when {
                                entry.equipped -> "ACTIVE"
                                entry.owned -> "EQUIP"
                                def.isPaid -> "GET (${def.costCoins}C)"
                                else -> "LOCKED"
                            }
                            card.addView(makeHoloActionBtn(
                                actionLbl,
                                when { entry.equipped -> "#143B2E"; entry.owned -> "#0284C7"; def.isPaid -> "#B45309"; else -> "#1E293B" },
                                when { entry.equipped -> "#0D2820"; entry.owned -> "#1D4ED8"; def.isPaid -> "#92400E"; else -> "#0F172A" },
                                if (entry.equipped) Color.parseColor("#4ADE80") else if (entry.owned || def.isPaid) Color.WHITE else Color.parseColor("#64748B")
                            ) {
                                when {
                                    entry.equipped -> Unit
                                    entry.owned -> {
                                        val (_, msg) = NovaSystemEngine.equipTitle(activity, def.id)
                                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                                        renderSystemUi()
                                    }
                                    def.isPaid -> {
                                        activeSubTab = 3
                                        renderSystemUi()
                                    }
                                    else -> {
                                        showFloatingSystemAlert(activity, "[LOCKED] ${def.name}", def.unlockHint, isWarning = false)
                                    }
                                }
                            }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })

                            gRow.addView(card)
                        }
                        bodyContainer.addView(gRow)
                        tIdx += 2
                    }
                }
            }
        }

        val selectSubTab: (Int) -> Unit = { idx ->
            activeSubTab = idx.coerceIn(0, 4)
            renderSystemUi()
        }

        NovaSystemEngine.setOnStateChangedListener {
            if (!activity.isFinishing && !activity.isDestroyed && scroll.visibility == View.VISIBLE) {
                renderSystemUi()
            }
        }

        renderSystemUi()
        return Triple(scroll, renderSystemUi, selectSubTab)
    }
}

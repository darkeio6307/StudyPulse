package com.darkeio.studypulse

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * NovaWidgetEffectsEngine — Phase 2 Universal Widget Effects + Custom Colour & Gradient Studio
 *
 * - Real Visual Particle Effects (NOT simple colour filters):
 *   1) none               -> 100% Clean Glass (ZERO forced snow!)
 *   2) snow_free          -> Snowfall (crystal snowflakes + frosted mist)
 *   3) extra_snow_drifts  -> Heavy Snowdrifts (top snowdrift cap + icicles + flakes)
 *   4) snow_white_frost   -> White Frost Glass (translucent frosted white surface)
 *   5) eff_sakura         -> Sakura (drifting pink cherry-blossom flowers & petals)
 *   6) eff_fireflies      -> Mystic Fireflies (glowing golden-mint orbs & light trails)
 *   7) eff_galaxy         -> Galaxy Cosmos (twinkling 4-pt stars, comets & cosmic dust)
 *   8) eff_magical_glow   -> Magical Glow (glowing butterflies, soft light & neon trails)
 *
 * - Custom Widget Colour Studio:
 *   User picks Normal (1 solid colour) OR Gradient (2 colours), Glass Opacity, and Glow Intensity.
 *   Works seamlessly across the System Widget, Live Previews, and any old/new widget renderer!
 */
object NovaWidgetEffectsEngine {

    private const val PREFS_NAME = "novapulse_widget_style_v2"

    data class WidgetColorConfig(
        val useCustom: Boolean,
        val isGradient: Boolean,
        val primaryHex: String,
        val secondaryHex: String,
        val glassOpacityPct: Int, // 30..96
        val glowPct: Int          // 0..100
    )

    val COLOR_SWATCHES = listOf(
        "#00E5FF" to "Cyber Cyan",
        "#38BDF8" to "Sky Neon",
        "#FDE047" to "Royal Gold",
        "#F472B6" to "Sakura Pink",
        "#C084FC" to "Shadow Violet",
        "#34D399" to "Emerald",
        "#FB7185" to "Crimson",
        "#FB923C" to "Sunset",
        "#818CF8" to "Indigo",
        "#F8FAFC" to "Ice White"
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun parseColorSafe(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            val clean = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
            Color.parseColor(clean)
        } catch (_: Throwable) {
            fallback
        }
    }

    fun getWidgetColorConfig(ctx: Context): WidgetColorConfig {
        val p = prefs(ctx)
        return WidgetColorConfig(
            useCustom = p.getBoolean("use_custom_color", false),
            isGradient = p.getBoolean("is_gradient", true),
            primaryHex = p.getString("primary_hex", "#00E5FF") ?: "#00E5FF",
            secondaryHex = p.getString("secondary_hex", "#FDE047") ?: "#FDE047",
            glassOpacityPct = p.getInt("glass_opacity_pct", 88).coerceIn(30, 96),
            glowPct = p.getInt("glow_pct", 75).coerceIn(0, 100)
        )
    }

    fun saveWidgetColorConfig(ctx: Context, cfg: WidgetColorConfig) {
        prefs(ctx).edit()
            .putBoolean("use_custom_color", cfg.useCustom)
            .putBoolean("is_gradient", cfg.isGradient)
            .putString("primary_hex", cfg.primaryHex)
            .putString("secondary_hex", cfg.secondaryHex)
            .putInt("glass_opacity_pct", cfg.glassOpacityPct.coerceIn(30, 96))
            .putInt("glow_pct", cfg.glowPct.coerceIn(0, 100))
            .apply()
    }

    fun resolveAccentPair(ctx: Context, fallbackStart: Int, fallbackEnd: Int): Pair<Int, Int> {
        val cfg = getWidgetColorConfig(ctx)
        if (!cfg.useCustom) return fallbackStart to fallbackEnd
        val c1 = parseColorSafe(cfg.primaryHex, fallbackStart)
        val c2 = if (cfg.isGradient) parseColorSafe(cfg.secondaryHex, fallbackEnd) else c1
        return c1 to c2
    }

    fun applyGlassAlpha(color: Int, opacityPct: Int): Int {
        val a = ((opacityPct.coerceIn(30, 96) * 255) / 100).coerceIn(76, 248)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    // ================= REAL VISUAL PARTICLE EFFECT RENDERERS (FOR ANY WIDGET CANVAS) =================

    fun drawWidgetEffectOverlay(
        c: Canvas,
        w: Float,
        h: Float,
        effectId: String,
        isWhiteBg: Boolean = false,
        animPhase: Float = 0f
    ) {
        when (effectId) {
            "none", "" -> return
            "snow_free" -> drawSnowfallEffect(c, w, h, isWhiteBg, heavy = false, animPhase = animPhase)
            "extra_snow_drifts" -> drawSnowfallEffect(c, w, h, isWhiteBg, heavy = true, animPhase = animPhase)
            "snow_white_frost" -> drawWhiteFrostSparkles(c, w, h, animPhase)
            "eff_sakura" -> drawSakuraEffect(c, w, h, animPhase)
            "eff_fireflies" -> drawFirefliesEffect(c, w, h, animPhase)
            "eff_galaxy" -> drawGalaxyEffect(c, w, h, animPhase)
            "eff_magical_glow" -> drawMagicalGlowEffect(c, w, h, animPhase)
        }
    }

    private fun drawCrystalSnowflake(c: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        for (i in 0 until 6) {
            val ang = (PI / 3.0) * i - PI / 2.0
            val ex = cx + (radius * cos(ang)).toFloat()
            val ey = cy + (radius * sin(ang)).toFloat()
            c.drawLine(cx, cy, ex, ey, paint)
            val midX = cx + (radius * 0.58f * cos(ang)).toFloat()
            val midY = cy + (radius * 0.58f * sin(ang)).toFloat()
            val brLen = radius * 0.34f
            for (side in intArrayOf(-1, 1)) {
                val bAng = ang + side * (PI / 4.2)
                c.drawLine(
                    midX, midY,
                    midX + (brLen * cos(bAng)).toFloat(),
                    midY + (brLen * sin(bAng)).toFloat(),
                    paint
                )
            }
        }
    }

    private fun drawSnowfallEffect(c: Canvas, w: Float, h: Float, isWhite: Boolean, heavy: Boolean, animPhase: Float) {
        // Subtle top frosted glass sheen
        c.drawRect(RectF(0f, 0f, w, h * (if (heavy) 0.17f else 0.12f)), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * (if (heavy) 0.17f else 0.12f),
                Color.argb(if (heavy) 95 else 52, 224, 242, 254),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        if (heavy) {
            // Fluffy snowdrift top cap + delicate icicles
            val snowCap = Path().apply {
                moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.055f)
                cubicTo(w * 0.78f, h * 0.082f, w * 0.60f, h * 0.036f, w * 0.42f, h * 0.072f)
                cubicTo(w * 0.24f, h * 0.090f, w * 0.12f, h * 0.042f, 0f, h * 0.068f)
                close()
            }
            c.drawPath(snowCap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h * 0.09f, Color.argb(228, 255, 255, 255), Color.argb(85, 186, 230, 253), Shader.TileMode.CLAMP)
            })
            val icP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 224, 242, 254) }
            for (frac in floatArrayOf(0.08f, 0.24f, 0.51f, 0.75f, 0.93f)) {
                val ix = w * frac
                val topY = h * 0.048f
                val ic = Path().apply {
                    moveTo(ix - w * 0.007f, topY)
                    lineTo(ix + w * 0.007f, topY)
                    lineTo(ix, topY + h * 0.044f)
                    close()
                }
                c.drawPath(ic, icP)
            }
        }

        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)
        val flakeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * scale
            strokeCap = Paint.Cap.ROUND
            color = if (isWhite) Color.argb(125, 2, 132, 199) else Color.argb(if (heavy) 165 else 135, 224, 242, 254)
        }
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.argb(120, 56, 189, 248) else Color.argb(150, 240, 249, 255)
        }

        val flakes = listOf(
            Triple(0.52f, 0.14f, 11f),
            Triple(0.92f, 0.31f, 14f),
            Triple(0.07f, 0.49f, 11f),
            Triple(0.84f, 0.42f, 10f),
            Triple(0.64f, 0.78f, 11f),
            Triple(0.15f, 0.85f, 9f)
        )
        val count = if (heavy) flakes.size else 4
        for (i in 0 until count) {
            val (fx, fy, fr) = flakes[i]
            val dy = ((fy + animPhase * (0.45f + (i % 3) * 0.15f)) % 1.0f)
            val dx = fx + sin((animPhase * 2.0 * PI + i).toDouble()).toFloat() * 0.015f
            drawCrystalSnowflake(c, w * dx, h * dy, fr * scale, flakeP)
        }

        val snowDots = floatArrayOf(
            0.12f, 0.18f, 0.33f, 0.09f, 0.72f, 0.16f, 0.88f, 0.14f,
            0.95f, 0.62f, 0.44f, 0.88f, 0.26f, 0.74f, 0.78f, 0.86f
        )
        var j = 0
        while (j < snowDots.size) {
            val sx = snowDots[j]
            val sy = (snowDots[j + 1] + animPhase * 0.55f) % 1.0f
            c.drawCircle(w * sx, h * sy, (2.6f + (j % 3) * 1.1f) * scale, dotP)
            j += 2
        }
    }

    private fun drawWhiteFrostSparkles(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 56, 189, 248) }
        val pts = listOf(0.48f to 0.12f, 0.91f to 0.25f, 0.08f to 0.82f, 0.79f to 0.76f)
        pts.forEachIndexed { idx, (px, py) ->
            val pulse = 0.78f + 0.28f * sin((animPhase * 2.0 * PI + idx * 1.3).toDouble()).toFloat()
            drawFourPointStar(c, w * px, h * py, 9f * scale * pulse, p)
        }
    }

    // 🌸 SAKURA: Curved 5-Petal Cherry Blossoms + Drifting Pink Petals
    private fun drawSakuraPetal(c: Canvas, cx: Float, cy: Float, size: Float, rotDeg: Float, alpha: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotDeg)
        val path = Path().apply {
            moveTo(0f, -size)
            cubicTo(size * 0.78f, -size * 0.62f, size * 0.75f, size * 0.45f, 0f, size * 0.92f)
            cubicTo(-size * 0.75f, size * 0.45f, -size * 0.78f, -size * 0.62f, 0f, -size)
            close()
        }
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, -size, 0f, size,
                Color.argb(alpha, 255, 228, 242),
                Color.argb(alpha, 244, 114, 182),
                Shader.TileMode.CLAMP
            )
        }
        val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.09f).coerceAtLeast(1f)
            color = Color.argb((alpha * 0.75f).toInt(), 255, 241, 248)
        }
        c.drawPath(path, fillP)
        c.drawPath(path, rimP)
        c.restore()
    }

    private fun drawSakuraBlossom(c: Canvas, cx: Float, cy: Float, radius: Float, rotOffset: Float, alpha: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotOffset)
        c.drawCircle(0f, 0f, radius * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, radius * 1.45f, Color.argb(alpha / 3, 244, 114, 182), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        for (i in 0 until 5) {
            c.save()
            c.rotate(i * 72f)
            drawSakuraPetal(c, 0f, -radius * 0.56f, radius * 0.50f, 0f, alpha)
            c.restore()
        }
        c.drawCircle(0f, 0f, radius * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 253, 224, 71)
        })
        c.restore()
    }

    private fun drawSakuraEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)
        // Soft sakura corner blush glow
        c.drawCircle(w * 0.92f, h * 0.14f, w * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.92f, h * 0.14f, w * 0.22f, Color.argb(56, 244, 114, 182), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.08f, h * 0.88f, w * 0.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.08f, h * 0.88f, w * 0.18f, Color.argb(46, 249, 168, 212), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Corner cherry blossoms (gentle rotation)
        val spin = animPhase * 36f
        drawSakuraBlossom(c, w * 0.92f, h * 0.24f, 18f * scale, 15f + spin, 220)
        drawSakuraBlossom(c, w * 0.07f, h * 0.84f, 15f * scale, -22f - spin, 200)
        drawSakuraBlossom(c, w * 0.52f, h * 0.11f, 12f * scale, 35f + spin * 0.7f, 185)

        // Drifting pink petals across the widget edges
        val petals = listOf(
            floatArrayOf(0.22f, 0.12f, 8.5f, 35f),
            floatArrayOf(0.41f, 0.20f, 7.2f, -28f),
            floatArrayOf(0.68f, 0.15f, 9.2f, 52f),
            floatArrayOf(0.82f, 0.44f, 8.0f, -45f),
            floatArrayOf(0.95f, 0.62f, 7.6f, 22f),
            floatArrayOf(0.61f, 0.82f, 9.0f, -35f),
            floatArrayOf(0.32f, 0.88f, 7.8f, 44f),
            floatArrayOf(0.14f, 0.44f, 8.2f, -60f),
            floatArrayOf(0.75f, 0.72f, 6.8f, 18f)
        )
        petals.forEachIndexed { idx, p ->
            val driftY = (p[1] + animPhase * (0.55f + (idx % 3) * 0.15f)) % 1.0f
            val driftX = (p[0] + sin((animPhase * 2.0 * PI + idx * 0.9).toDouble()).toFloat() * 0.032f + animPhase * 0.12f) % 1.0f
            val rot = p[3] + animPhase * (if (idx % 2 == 0) 90f else -80f)
            drawSakuraPetal(c, w * driftX, h * driftY, p[2] * scale, rot, 215)
        }
    }

    // ✨ GALAXY: Twinkling 4-Point Stars, Shooting Star Comets & Cosmic Dust
    private fun drawFourPointStar(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + r * 0.15f, cy - r * 0.15f, cx + r, cy)
            quadTo(cx + r * 0.15f, cy + r * 0.15f, cx, cy + r)
            quadTo(cx - r * 0.15f, cy + r * 0.15f, cx - r, cy)
            quadTo(cx - r * 0.15f, cy - r * 0.15f, cx, cy - r)
            close()
        }
        c.drawPath(path, paint)
    }

    private fun drawGalaxyEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)

        // Subtle cosmic nebula clouds in corners
        c.drawCircle(w * 0.86f, h * 0.22f, w * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.86f, h * 0.22f, w * 0.24f, Color.argb(66, 99, 102, 241), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.14f, h * 0.84f, w * 0.20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.14f, h * 0.84f, w * 0.20f, Color.argb(56, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Diagonal Shooting Star Comets!
        val comets = listOf(
            Triple(0.76f, 0.16f, 74f * scale),
            Triple(0.48f, 0.78f, 56f * scale)
        )
        comets.forEachIndexed { idx, (cxF, cyF, len) ->
            val shift = (animPhase * 0.26f) % 1.0f
            val hx = w * ((cxF + shift) % 1.0f)
            val hy = h * ((cyF + shift * 0.45f) % 1.0f)
            val tx = hx - len
            val ty = hy - len * 0.44f
            c.drawLine(tx, ty, hx, hy, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 2.6f * scale
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(tx, ty, hx, hy, Color.TRANSPARENT, Color.argb(235, 224, 242, 254), Shader.TileMode.CLAMP)
            })
            drawFourPointStar(c, hx, hy, 7.5f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        // Twinkling 4-Point Cosmic Stars
        val stars = listOf(
            Triple(0.08f, 0.18f, 9.5f),
            Triple(0.51f, 0.13f, 11.5f),
            Triple(0.91f, 0.34f, 12.5f),
            Triple(0.83f, 0.12f, 7.5f),
            Triple(0.06f, 0.76f, 10.0f),
            Triple(0.65f, 0.84f, 10.5f),
            Triple(0.94f, 0.68f, 8.5f),
            Triple(0.28f, 0.10f, 6.8f)
        )
        stars.forEachIndexed { idx, (sx, sy, sr) ->
            val twinkle = 0.68f + 0.38f * sin((animPhase * 2.0 * PI * 2.0 + idx * 1.1).toDouble()).toFloat()
            val col = when (idx % 3) {
                0 -> Color.parseColor("#FFFFFF")
                1 -> Color.parseColor("#7DD3FC")
                else -> Color.parseColor("#FDE047")
            }
            val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * sx, h * sy, sr * 1.9f * scale, Color.argb(115, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            c.drawCircle(w * sx, h * sy, sr * 1.9f * scale * twinkle, glowP)
            drawFourPointStar(c, w * sx, h * sy, sr * scale * twinkle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }

        // Fine Cosmic Stardust Pinpoints
        val dustP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 224, 242, 254) }
        val dustCoords = floatArrayOf(
            0.16f, 0.11f, 0.38f, 0.17f, 0.62f, 0.09f, 0.78f, 0.28f, 0.96f, 0.48f,
            0.88f, 0.84f, 0.56f, 0.90f, 0.22f, 0.88f, 0.11f, 0.52f, 0.72f, 0.66f
        )
        var k = 0
        while (k < dustCoords.size) {
            c.drawCircle(w * dustCoords[k], h * dustCoords[k + 1], (1.8f + (k % 3) * 0.8f) * scale, dustP)
            k += 2
        }
    }

    // ✨ MYSTIC FIREFLIES: Glowing Warm Golden-Emerald Orbs + Light Wisps
    private fun drawFirefliesEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)
        val flies = listOf(
            Triple(0.10f, 0.24f, true),
            Triple(0.50f, 0.14f, false),
            Triple(0.89f, 0.28f, true),
            Triple(0.80f, 0.52f, false),
            Triple(0.62f, 0.82f, true),
            Triple(0.14f, 0.82f, false),
            Triple(0.93f, 0.70f, true),
            Triple(0.32f, 0.88f, true)
        )
        flies.forEachIndexed { idx, (fx, fy, isGold) ->
            val bobX = fx + sin((animPhase * 2.0 * PI + idx * 1.4).toDouble()).toFloat() * 0.025f
            val bobY = fy + cos((animPhase * 2.0 * PI + idx * 1.1).toDouble()).toFloat() * 0.032f
            val pulse = 0.76f + 0.30f * sin((animPhase * 2.0 * PI * 2.0 + idx).toDouble()).toFloat()
            val cx = w * bobX
            val cy = h * bobY
            val baseCol = if (isGold) Color.parseColor("#FDE047") else Color.parseColor("#34D399")
            val rGlow = (17f + (idx % 3) * 5f) * scale * pulse
            c.drawCircle(cx, cy, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, rGlow, Color.argb(145, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.drawCircle(cx, cy, 3.6f * scale * pulse, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }
    }

    // 🦋 MAGICAL GLOW: Glowing Vector Butterflies + Curved Neon Trails + Fairy Dust!
    private fun drawGlowingButterfly(
        c: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        rotDeg: Float,
        c1: Int,
        c2: Int,
        wingFlap: Float
    ) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotDeg)

        // Soft magical halo behind butterfly
        c.drawCircle(0f, 0f, size * 1.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, size * 1.65f, Color.argb(120, Color.red(c1), Color.green(c1), Color.blue(c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        val flapScaleX = (0.72f + 0.28f * wingFlap).coerceIn(0.65f, 1.0f)
        c.save()
        c.scale(flapScaleX, 1f)

        val wingFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(-size, -size, size, size, c1, c2, Shader.TileMode.CLAMP)
        }
        val wingStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.085f).coerceAtLeast(1.2f)
            color = Color.argb(235, 255, 255, 255)
        }

        // Left Upper + Lower Wings
        val leftUp = Path().apply {
            moveTo(0f, -size * 0.10f)
            cubicTo(-size * 0.45f, -size * 0.98f, -size * 1.25f, -size * 0.72f, -size * 0.92f, -size * 0.02f)
            cubicTo(-size * 0.65f, size * 0.14f, -size * 0.22f, size * 0.08f, 0f, 0f)
            close()
        }
        val leftDown = Path().apply {
            moveTo(0f, size * 0.04f)
            cubicTo(-size * 0.68f, size * 0.12f, -size * 0.85f, size * 0.78f, -size * 0.32f, size * 0.84f)
            cubicTo(-size * 0.10f, size * 0.80f, -size * 0.04f, size * 0.36f, 0f, size * 0.18f)
            close()
        }
        // Right Upper + Lower Wings
        val rightUp = Path().apply {
            moveTo(0f, -size * 0.10f)
            cubicTo(size * 0.45f, -size * 0.98f, size * 1.25f, -size * 0.72f, size * 0.92f, -size * 0.02f)
            cubicTo(size * 0.65f, size * 0.14f, size * 0.22f, size * 0.08f, 0f, 0f)
            close()
        }
        val rightDown = Path().apply {
            moveTo(0f, size * 0.04f)
            cubicTo(size * 0.68f, size * 0.12f, size * 0.85f, size * 0.78f, size * 0.32f, size * 0.84f)
            cubicTo(size * 0.10f, size * 0.80f, size * 0.04f, size * 0.36f, 0f, size * 0.18f)
            close()
        }

        for (wp in arrayOf(leftUp, leftDown, rightUp, rightDown)) {
            c.drawPath(wp, wingFill)
            c.drawPath(wp, wingStroke)
        }
        c.restore()

        // Glowing body + tiny antennae
        val bodyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = (size * 0.12f).coerceAtLeast(1.6f)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(0f, -size * 0.35f, 0f, size * 0.42f, bodyP)
        val antP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 224, 242, 254)
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.06f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(0f, -size * 0.32f, -size * 0.24f, -size * 0.68f, antP)
        c.drawLine(0f, -size * 0.32f, size * 0.24f, -size * 0.68f, antP)
        c.restore()
    }

    private fun drawMagicalGlowEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)

        // Sweeping Neon Light Trails (flowing behind butterflies!)
        val trail1 = Path().apply {
            moveTo(w * 0.52f, h * 0.08f)
            cubicTo(w * 0.68f, h * 0.26f, w * 0.80f, h * 0.08f, w * 0.91f, h * 0.26f)
        }
        c.drawPath(trail1, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * scale
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                w * 0.52f, h * 0.08f, w * 0.91f, h * 0.26f,
                intArrayOf(Color.TRANSPARENT, Color.argb(165, 56, 189, 248), Color.argb(215, 192, 132, 252)),
                null,
                Shader.TileMode.CLAMP
            )
        })

        val trail2 = Path().apply {
            moveTo(w * 0.03f, h * 0.62f)
            cubicTo(w * 0.14f, h * 0.78f, w * 0.26f, h * 0.94f, w * 0.44f, h * 0.88f)
        }
        c.drawPath(trail2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * scale
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                w * 0.03f, h * 0.62f, w * 0.44f, h * 0.88f,
                intArrayOf(Color.TRANSPARENT, Color.argb(150, 244, 114, 182), Color.argb(200, 253, 224, 71)),
                null,
                Shader.TileMode.CLAMP
            )
        })

        // Glowing Butterflies with gentle animated wing flutter & hover
        val flap = 0.5f + 0.5f * sin((animPhase * 2.0 * PI * 3.0).toDouble()).toFloat()
        val hoverY = sin((animPhase * 2.0 * PI).toDouble()).toFloat() * 0.025f

        drawGlowingButterfly(
            c,
            w * 0.90f,
            h * (0.26f + hoverY),
            21f * scale,
            -22f,
            Color.parseColor("#00E5FF"),
            Color.parseColor("#C084FC"),
            flap
        )
        drawGlowingButterfly(
            c,
            w * 0.09f,
            h * (0.80f - hoverY),
            16f * scale,
            24f,
            Color.parseColor("#FDE047"),
            Color.parseColor("#F472B6"),
            1f - flap * 0.5f
        )
        drawGlowingButterfly(
            c,
            w * 0.52f,
            h * (0.14f + hoverY * 0.7f),
            13f * scale,
            14f,
            Color.parseColor("#7DD3FC"),
            Color.parseColor("#FDE047"),
            flap
        )

        // Magical Fairy Dust Sparkles along trails
        val sparklePts = listOf(
            Triple(0.64f, 0.16f, "#7DD3FC"),
            Triple(0.77f, 0.14f, "#E879F9"),
            Triple(0.84f, 0.38f, "#FDE047"),
            Triple(0.22f, 0.86f, "#F472B6"),
            Triple(0.36f, 0.89f, "#FDE047"),
            Triple(0.60f, 0.84f, "#38BDF8")
        )
        sparklePts.forEachIndexed { idx, (sx, sy, hex) ->
            val pulse = 0.7f + 0.35f * sin((animPhase * 2.0 * PI * 2.0 + idx).toDouble()).toFloat()
            val col = Color.parseColor(hex)
            drawFourPointStar(c, w * sx, h * sy, (6.5f + (idx % 2) * 2.5f) * scale * pulse, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }
    }

    // ================= LIVE ANIMATED MINI-WIDGET PREVIEW VIEW (ZERO PHOTO NEEDED!) =================

    class WidgetEffectPreviewView(context: Context) : View(context) {
        var previewEffectId: String = "none"
            set(value) { field = value; invalidate() }
        var previewColorConfig: WidgetColorConfig = getWidgetColorConfig(context)
            set(value) { field = value; invalidate() }
        var previewPlayerName: String = "Player"
        var previewRankCode: String = "E"

        private var animPhase: Float = 0f
        private var animator: ValueAnimator? = null

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 5200L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    animPhase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            animator = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val d = resources.displayMetrics.density

            val isWhite = previewEffectId == "snow_white_frost"
            val c1 = if (previewColorConfig.useCustom) parseColorSafe(previewColorConfig.primaryHex, Color.parseColor("#00E5FF"))
            else Color.parseColor("#00E5FF")
            val c2 = if (previewColorConfig.useCustom) {
                if (previewColorConfig.isGradient) parseColorSafe(previewColorConfig.secondaryHex, Color.parseColor("#FDE047")) else c1
            } else Color.parseColor("#FDE047")

            val pad = 4f * d
            val rect = RectF(pad, pad, w - pad, h - pad)
            val corner = 18f * d
            val clipPath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }

            // 1. Glass Backdrop with user opacity
            val bgTop = if (isWhite) applyGlassAlpha(Color.parseColor("#F4FAFF"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(Color.parseColor("#0A1D3D"), previewColorConfig.glassOpacityPct)
            val bgBot = if (isWhite) applyGlassAlpha(Color.parseColor("#DCEEFF"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(Color.parseColor("#030917"), previewColorConfig.glassOpacityPct)

            canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgTop, bgBot, Shader.TileMode.CLAMP)
            })

            canvas.save()
            canvas.clipPath(clipPath)

            // Subtle accent ambient glow based on Glow slider
            val glowAlpha = ((previewColorConfig.glowPct * 95) / 100).coerceIn(0, 95)
            if (glowAlpha > 4) {
                canvas.drawCircle(rect.left + w * 0.22f, rect.centerY(), h * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + w * 0.22f, rect.centerY(), h * 0.72f,
                        Color.argb(glowAlpha, Color.red(c1), Color.green(c1), Color.blue(c1)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
            }

            // 2. Realistic Mini Clock/System Widget Content
            val fgMain = if (isWhite) Color.parseColor("#0B1E3D") else Color.WHITE
            val fgSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")

            // Left Circular Ring Clock / Rank Ring
            val cx = rect.left + h * 0.48f
            val cy = rect.centerY()
            val rad = h * 0.30f
            val ringRect = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
            canvas.drawArc(ringRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.2f * d
                color = if (isWhite) Color.argb(40, 15, 23, 42) else Color.argb(55, 148, 163, 184)
            })
            canvas.drawArc(ringRect, -90f, 255f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.6f * d; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringRect.left, ringRect.top, ringRect.right, ringRect.bottom, c1, c2, Shader.TileMode.CLAMP)
            })
            val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 20f * d; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fmR = rankP.fontMetrics
            canvas.drawText(previewRankCode, cx, cy - (fmR.ascent + fmR.descent) / 2f, rankP)

            // Right Live Time + Name + Progress Bar
            val textX = cx + rad + 16f * d
            val timeStr = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date())
            canvas.drawText(timeStr, textX, rect.top + h * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 18.5f * d; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            })
            canvas.drawText(previewPlayerName, textX, rect.top + h * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = c1; textSize = 11.5f * d; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("18°C • Clear Sky", textX, rect.top + h * 0.70f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 10f * d
            })
            val barRect = RectF(textX, rect.top + h * 0.77f, rect.right - 16f * d, rect.top + h * 0.77f + 5.5f * d)
            canvas.drawRoundRect(barRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(55, 148, 163, 184)
            })
            val fillRect = RectF(barRect.left, barRect.top, barRect.left + barRect.width() * 0.72f, barRect.bottom)
            canvas.drawRoundRect(fillRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(fillRect.left, fillRect.top, fillRect.right, fillRect.top, c1, c2, Shader.TileMode.CLAMP)
            })

            // 3. REAL LIVE ANIMATED PARTICLE EFFECT LAYER ON TOP!
            drawWidgetEffectOverlay(canvas, w, h, previewEffectId, isWhiteBg = isWhite, animPhase = animPhase)
            canvas.restore()

            // 4. Outer Neon Gradient Border
            canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f * d
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, c1, c2, Shader.TileMode.CLAMP)
            })
        }
    }

    // ================= IN-APP WIDGET COLOUR & GRADIENT STUDIO CARD =================

    fun buildColorStudioCard(
        activity: Activity,
        onOpenEffectsSection: () -> Unit,
        onConfigApplied: () -> Unit
    ): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        var cfg = getWidgetColorConfig(activity)
        val snap = NovaSystemEngine.getSnapshot(activity)

        val card = LinearLayout(activity).apply {
            tag = "widget_color_studio_card"
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#E60B2144"), Color.parseColor("#EE040D1E"))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        // Header Row
        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply {
            text = "Widget Colour & Effect Studio"
            setTextColor(Color.WHITE); textSize = 15.5f; setTypeface(null, Typeface.BOLD)
        })
        hCol.addView(TextView(activity).apply {
            text = "Pick Normal or 2-Colour Gradient + Glass Opacity"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 10.5f
        })
        val btnResetDef = TextView(activity).apply {
            text = if (cfg.useCustom) "RESET" else "DEFAULT"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2438BDF8"))
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        headRow.addView(hCol); headRow.addView(btnResetDef)
        card.addView(headRow)

        // Live Animated Preview Widget
        val livePreview = WidgetEffectPreviewView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(126)).apply {
                topMargin = dp(10); bottomMargin = dp(10)
            }
            previewEffectId = NovaSystemEngine.getActiveWidgetEffectId(activity)
            previewColorConfig = cfg
            previewPlayerName = snap.playerName
            previewRankCode = snap.rank.code
        }
        card.addView(livePreview)

        // Mode Toggle: NORMAL (1 Colour) vs GRADIENT (2 Colours)
        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#CC050E22"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val btnNormal = TextView(activity).apply {
            text = "NORMAL (1 COLOUR)"; textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnGradient = TextView(activity).apply {
            text = "GRADIENT (2 COLOURS)"; textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeRow.addView(btnNormal); modeRow.addView(btnGradient)
        card.addView(modeRow)

        val lblC1 = TextView(activity).apply {
            text = "PRIMARY COLOUR (${cfg.primaryHex})"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        card.addView(lblC1)

        val rowC1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollC1 = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(rowC1)
        }
        card.addView(scrollC1)

        val lblC2 = TextView(activity).apply {
            text = "SECOND GRADIENT COLOUR (${cfg.secondaryHex})"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        card.addView(lblC2)

        val rowC2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollC2 = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(rowC2)
        }
        card.addView(scrollC2)

        // Glass Opacity & Glow Sliders
        val lblOpacity = TextView(activity).apply {
            text = "Glass Opacity: ${cfg.glassOpacityPct}%"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(dp(2), dp(10), 0, dp(2))
        }
        val seekOpacity = SeekBar(activity).apply {
            max = 66 // 30..96
            progress = (cfg.glassOpacityPct - 30).coerceIn(0, 66)
        }
        val lblGlow = TextView(activity).apply {
            text = "Neon Glow: ${cfg.glowPct}%"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(dp(2), dp(6), 0, dp(2))
        }
        val seekGlow = SeekBar(activity).apply {
            max = 100
            progress = cfg.glowPct.coerceIn(0, 100)
        }
        card.addView(lblOpacity); card.addView(seekOpacity)
        card.addView(lblGlow); card.addView(seekGlow)

        lateinit var refreshStudioUi: () -> Unit

        fun showHexPickerDialog(isSecond: Boolean) {
            val et = EditText(activity).apply {
                hint = "#00E5FF"
                setText(if (isSecond) cfg.secondaryHex else cfg.primaryHex)
                inputType = InputType.TYPE_CLASS_TEXT
            }
            AlertDialog.Builder(activity)
                .setTitle(if (isSecond) "Custom Gradient Colour 2 (Hex)" else "Custom Primary Colour (Hex)")
                .setView(et)
                .setPositiveButton("Set") { _, _ ->
                    val raw = et.text.toString().trim().let { if (it.startsWith("#")) it else "#$it" }
                    try {
                        Color.parseColor(raw)
                        cfg = if (isSecond) cfg.copy(useCustom = true, secondaryHex = raw.uppercase(Locale.ENGLISH))
                        else cfg.copy(useCustom = true, primaryHex = raw.uppercase(Locale.ENGLISH))
                        refreshStudioUi()
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Invalid Hex colour! Use format #00E5FF", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        fun populateSwatches(container: LinearLayout, selectedHex: String, isSecond: Boolean) {
            container.removeAllViews()
            for ((hex, _) in COLOR_SWATCHES) {
                val sel = hex.equals(selectedHex, ignoreCase = true) && cfg.useCustom
                val swatch = View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(hex))
                        setStroke(dp(if (sel) 3 else 1), if (sel) Color.WHITE else Color.parseColor("#66FFFFFF"))
                    }
                    setOnClickListener {
                        cfg = if (isSecond) cfg.copy(useCustom = true, secondaryHex = hex)
                        else cfg.copy(useCustom = true, primaryHex = hex)
                        refreshStudioUi()
                    }
                }
                container.addView(swatch)
            }
            // Custom Hex Button
            container.addView(TextView(activity).apply {
                text = "#HEX"
                setTextColor(Color.WHITE); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(34))
                background = GradientDrawable().apply {
                    cornerRadius = dp(17).toFloat()
                    setColor(Color.parseColor("#CC0D2345"))
                    setStroke(dp(1), Color.parseColor("#8838BDF8"))
                }
                setOnClickListener { showHexPickerDialog(isSecond) }
            })
        }

        refreshStudioUi = {
            btnResetDef.text = if (cfg.useCustom) "RESET" else "DEFAULT"
            btnNormal.setTextColor(if (!cfg.isGradient) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
            btnNormal.background = if (!cfg.isGradient) GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#38BDF8")) } else null

            btnGradient.setTextColor(if (cfg.isGradient) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
            btnGradient.background = if (cfg.isGradient) GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"))
            ).apply { cornerRadius = dp(10).toFloat() } else null

            lblC1.text = if (cfg.isGradient) "COLOUR 1 (${cfg.primaryHex})" else "SOLID COLOUR (${cfg.primaryHex})"
            lblC2.text = "COLOUR 2 (${cfg.secondaryHex})"
            lblC2.visibility = if (cfg.isGradient) View.VISIBLE else View.GONE
            scrollC2.visibility = if (cfg.isGradient) View.VISIBLE else View.GONE

            populateSwatches(rowC1, cfg.primaryHex, isSecond = false)
            if (cfg.isGradient) populateSwatches(rowC2, cfg.secondaryHex, isSecond = true)

            lblOpacity.text = "Glass Opacity: ${cfg.glassOpacityPct}%"
            lblGlow.text = "Neon Glow: ${cfg.glowPct}%"
            livePreview.previewColorConfig = cfg
            livePreview.previewEffectId = NovaSystemEngine.getActiveWidgetEffectId(activity)
        }

        btnNormal.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = false); refreshStudioUi() }
        btnGradient.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = true); refreshStudioUi() }
        btnResetDef.setOnClickListener {
            cfg = WidgetColorConfig(false, true, "#00E5FF", "#FDE047", 88, 75)
            seekOpacity.progress = 58
            seekGlow.progress = 75
            saveWidgetColorConfig(activity, cfg)
            refreshStudioUi()
            onConfigApplied()
            Toast.makeText(activity, "Widget colours reset to Default", Toast.LENGTH_SHORT).show()
        }

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(useCustom = true, glassOpacityPct = (30 + p).coerceIn(30, 96))
                lblOpacity.text = "Glass Opacity: ${cfg.glassOpacityPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekGlow.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(useCustom = true, glowPct = p.coerceIn(0, 100))
                lblGlow.text = "Neon Glow: ${cfg.glowPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        // Bottom Action Buttons: Apply Colour + Open Effects Shop
        val actionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val btnApply = TextView(activity).apply {
            text = "APPLY COLOUR"
            setTextColor(Color.parseColor("#030917")); textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#38BDF8"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply { marginEnd = dp(8) }
            setOnClickListener {
                cfg = cfg.copy(useCustom = true)
                saveWidgetColorConfig(activity, cfg)
                onConfigApplied()
                Toast.makeText(activity, "Custom Widget Colour applied!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnEffects = TextView(activity).apply {
            text = "EFFECTS (SNOW / SAKURA)"
            setTextColor(Color.parseColor("#FDE047")); textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#2AF59E0B"))
                setStroke(dp(1), Color.parseColor("#99FDE047"))
            }
            setPadding(dp(8), dp(11), dp(8), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onOpenEffectsSection() }
        }
        actionRow.addView(btnApply); actionRow.addView(btnEffects)
        card.addView(actionRow)

        refreshStudioUi()
        return card
    }
}

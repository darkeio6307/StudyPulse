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
        val glassOpacityPct: Int,          // 0..95 (default 24% Crystal Liquid Glass!)
        val glowPct: Int,                  // 0..100
        val surfaceStyle: String = "liquid_glass" // "liquid_glass" | "frost_white" | "aurora" | "transparent"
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
        // Migrate old v1 default (88% opaque dark box) cleanly to v2 Crystal Liquid Glass (24%)
        val migratedV2 = p.getBoolean("surface_v2_migrated", false)
        if (!migratedV2) {
            p.edit()
                .putBoolean("surface_v2_migrated", true)
                .putString("surface_style", "liquid_glass")
                .putInt("glass_opacity_pct", 24)
                .apply()
        }
        return WidgetColorConfig(
            useCustom = p.getBoolean("use_custom_color", false),
            isGradient = p.getBoolean("is_gradient", true),
            primaryHex = p.getString("primary_hex", "#38BDF8") ?: "#38BDF8",
            secondaryHex = p.getString("secondary_hex", "#A78BFA") ?: "#A78BFA",
            glassOpacityPct = p.getInt("glass_opacity_pct", 24).coerceIn(0, 95),
            glowPct = p.getInt("glow_pct", 65).coerceIn(0, 100),
            surfaceStyle = p.getString("surface_style", "liquid_glass") ?: "liquid_glass"
        )
    }

    fun saveWidgetColorConfig(ctx: Context, cfg: WidgetColorConfig) {
        prefs(ctx).edit()
            .putBoolean("surface_v2_migrated", true)
            .putBoolean("use_custom_color", cfg.useCustom)
            .putBoolean("is_gradient", cfg.isGradient)
            .putString("primary_hex", cfg.primaryHex)
            .putString("secondary_hex", cfg.secondaryHex)
            .putInt("glass_opacity_pct", cfg.glassOpacityPct.coerceIn(0, 95))
            .putInt("glow_pct", cfg.glowPct.coerceIn(0, 100))
            .putString("surface_style", cfg.surfaceStyle)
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
        val a = ((opacityPct.coerceIn(0, 95) * 255) / 100).coerceIn(0, 245)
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
        val m = minOf(w, h)
        // Soft ethereal winter bokeh orbs (depth-of-field snow glow — NO clunky white bar or triangles!)
        val bokehOrbs = arrayOf(
            floatArrayOf(0.08f, 0.16f, 0.065f, 95f),
            floatArrayOf(0.92f, 0.20f, 0.075f, 105f),
            floatArrayOf(0.84f, 0.82f, 0.060f, 90f),
            floatArrayOf(0.14f, 0.84f, 0.055f, 85f),
            floatArrayOf(0.54f, 0.10f, 0.045f, 75f),
            floatArrayOf(0.72f, 0.14f, 0.040f, 70f)
        )
        val bokehP = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((idx, ob) in bokehOrbs.withIndex()) {
            if (!heavy && idx >= 4) break
            val oy = ((ob[1] + animPhase * (0.28f + (idx % 3) * 0.10f)) % 1.08f) - 0.04f
            val ox = ob[0] + sin((animPhase * 2.0 * PI) + idx).toFloat() * 0.02f
            val r = (m * ob[2]).coerceIn(8f, 34f)
            val al = ob[3].toInt()
            bokehP.shader = RadialGradient(
                w * ox, h * oy, r,
                if (isWhite) Color.argb(al, 125, 211, 252) else Color.argb(al, 240, 249, 255),
                Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            c.drawCircle(w * ox, h * oy, r, bokehP)
        }

        // Delicate crisp crystal snowflakes placed neatly near outer perimeter (never blocking center text!)
        val scale = (m / 440f).coerceAtLeast(0.45f)
        val flakeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.8f * scale).coerceIn(1.1f, 2.6f)
            strokeCap = Paint.Cap.ROUND
            color = if (isWhite) Color.argb(135, 2, 132, 199) else Color.argb(if (heavy) 165 else 125, 240, 249, 255)
        }
        val flakes = arrayOf(
            floatArrayOf(0.91f, 0.19f, 13f),
            floatArrayOf(0.08f, 0.78f, 11f),
            floatArrayOf(0.86f, 0.80f, 10f),
            floatArrayOf(0.11f, 0.22f, 9.5f),
            floatArrayOf(0.62f, 0.12f, 8.5f),
            floatArrayOf(0.36f, 0.88f, 9f)
        )
        val cnt = if (heavy) flakes.size else 3
        for (i in 0 until cnt) {
            val fl = flakes[i]
            val dy = (fl[1] + animPhase * (0.36f + (i % 3) * 0.12f)) % 1.0f
            val dx = fl[0] + sin((animPhase * 2.0 * PI + i * 1.4)).toFloat() * 0.015f
            drawCrystalSnowflake(c, w * dx, h * dy, fl[2] * scale, flakeP)
        }

        // Fine sparkling snow micro-dots
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.argb(130, 56, 189, 248) else Color.argb(165, 255, 255, 255)
        }
        val dots = floatArrayOf(
            0.06f, 0.34f, 0.24f, 0.11f, 0.76f, 0.12f, 0.94f, 0.44f,
            0.90f, 0.66f, 0.46f, 0.91f, 0.19f, 0.86f, 0.70f, 0.88f
        )
        var j = 0
        while (j < dots.size) {
            val sy = (dots[j + 1] + animPhase * 0.45f) % 1.0f
            c.drawCircle(w * dots[j], h * sy, (2.0f + (j % 3) * 0.8f) * scale, dotP)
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
    // ================= 1. LUSH SAKURA BLOSSOMS & CHERRY BRANCH (CINEMATIC ATMOSPHERIC!) =================

    private fun drawSakuraPetal(c: Canvas, cx: Float, cy: Float, size: Float, rotDeg: Float, alpha: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotDeg)
        val p = Path().apply {
            moveTo(0f, -size)
            cubicTo(size * 0.92f, -size * 0.55f, size * 0.78f, size * 0.62f, 0f, size)
            cubicTo(-size * 0.78f, size * 0.62f, -size * 0.92f, -size * 0.55f, 0f, -size)
            close()
        }
        val notch = Path().apply {
            moveTo(-size * 0.14f, -size * 0.98f)
            lineTo(0f, -size * 0.68f)
            lineTo(size * 0.14f, -size * 0.98f)
            close()
        }
        try { p.op(notch, Path.Op.DIFFERENCE) } catch (_: Throwable) {}
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, -size, 0f, size,
                Color.argb(alpha.coerceIn(40, 255), 255, 232, 244),
                Color.argb(alpha.coerceIn(40, 255), 244, 114, 182),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(p, fill)
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.08f).coerceAtLeast(0.8f)
            color = Color.argb((alpha * 0.55f).toInt().coerceIn(20, 180), 255, 255, 255)
        })
        c.restore()
    }

    private fun drawSakuraBlossom(c: Canvas, cx: Float, cy: Float, radius: Float, rotOffset: Float, alpha: Int) {
        c.drawCircle(cx, cy, radius * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius * 1.45f,
                Color.argb((alpha * 0.42f).toInt().coerceIn(20, 120), 244, 114, 182),
                Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        })
        for (i in 0 until 5) {
            val ang = rotOffset + i * 72f
            val rad = Math.toRadians(ang.toDouble())
            val px = cx + (radius * 0.56f * cos(rad)).toFloat()
            val py = cy + (radius * 0.56f * sin(rad)).toFloat()
            drawSakuraPetal(c, px, py, radius * 0.54f, ang + 90f, alpha)
        }
        c.drawCircle(cx, cy, (radius * 0.24f).coerceAtLeast(2.4f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha.coerceIn(110, 255), 254, 240, 138)
        })
        val stP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha.coerceIn(120, 255), 251, 146, 60)
        }
        for (k in 0 until 6) {
            val a = k * PI / 3.0
            c.drawCircle(cx + (radius * 0.28f * cos(a)).toFloat(), cy + (radius * 0.28f * sin(a)).toFloat(), (radius * 0.07f).coerceAtLeast(1.1f), stP)
        }
    }

    private fun drawSakuraEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        // Lush Blush-Sakura Top & Corner Atmospheric Glow Wash
        c.drawRect(0f, 0f, w, h * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.48f,
                intArrayOf(Color.argb(95, 251, 207, 232), Color.argb(38, 244, 114, 182), Color.TRANSPARENT),
                floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(w * 0.88f, h * 0.14f, m * 0.85f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.88f, h * 0.14f, m * 0.85f, Color.argb(92, 244, 114, 182), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.12f, h * 0.88f, m * 0.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.12f, h * 0.88f, m * 0.65f, Color.argb(56, 251, 182, 206), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Stylized Cherry Blossom Branch draping from top-right corner
        val branch = Path().apply {
            moveTo(w, h * 0.04f)
            cubicTo(w * 0.86f, h * 0.14f, w * 0.78f, h * 0.08f, w * 0.64f, h * 0.22f)
        }
        val twig = Path().apply {
            moveTo(w * 0.84f, h * 0.11f)
            quadTo(w * 0.78f, h * 0.24f, w * 0.73f, h * 0.30f)
        }
        val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (m * 0.016f).coerceIn(2.2f, 5.5f)
            color = Color.argb(145, 92, 46, 72)
        }
        c.drawPath(branch, bPaint)
        bPaint.strokeWidth *= 0.65f
        c.drawPath(twig, bPaint)

        // Clustered 5-Petal Sakura Blooms along branch + corner
        val br = (m * 0.095f).coerceIn(16f, 40f)
        drawSakuraBlossom(c, w * 0.90f, h * 0.11f, br * 1.15f, animPhase * 22f, 230)
        drawSakuraBlossom(c, w * 0.78f, h * 0.16f, br * 0.92f, -animPhase * 28f + 18f, 215)
        drawSakuraBlossom(c, w * 0.68f, h * 0.22f, br * 0.74f, animPhase * 32f + 42f, 195)
        drawSakuraBlossom(c, w * 0.85f, h * 0.27f, br * 0.68f, -animPhase * 20f + 70f, 185)
        drawSakuraBlossom(c, w * 0.08f, h * 0.86f, br * 0.88f, animPhase * 18f + 12f, 175)

        // 14 Drifting Layered Sakura Petals across full canvas
        val petals = arrayOf(
            floatArrayOf(0.10f, 0.16f, 1.05f, 28f, 195f),
            floatArrayOf(0.24f, 0.28f, 0.78f, 115f, 165f),
            floatArrayOf(0.38f, 0.12f, 0.92f, 62f, 185f),
            floatArrayOf(0.52f, 0.22f, 0.72f, 155f, 160f),
            floatArrayOf(0.61f, 0.42f, 0.86f, 45f, 175f),
            floatArrayOf(0.82f, 0.56f, 1.00f, 130f, 190f),
            floatArrayOf(0.92f, 0.74f, 0.84f, 210f, 170f),
            floatArrayOf(0.72f, 0.82f, 0.95f, 18f, 185f),
            floatArrayOf(0.46f, 0.86f, 0.80f, 92f, 160f),
            floatArrayOf(0.28f, 0.72f, 0.88f, 165f, 175f),
            floatArrayOf(0.16f, 0.52f, 0.70f, 240f, 150f),
            floatArrayOf(0.42f, 0.58f, 0.62f, 80f, 130f),
            floatArrayOf(0.58f, 0.70f, 0.68f, 195f, 145f),
            floatArrayOf(0.94f, 0.42f, 0.74f, 310f, 165f)
        )
        val pBase = (m * 0.036f).coerceIn(7f, 17f)
        for ((idx, pt) in petals.withIndex()) {
            val fall = (pt[1] + animPhase * (0.45f + (idx % 3) * 0.18f)) % 1.14f - 0.07f
            val sway = sin((animPhase * 2f * PI) + idx * 1.15).toFloat() * (w * 0.035f)
            val px = (w * pt[0] + sway).coerceIn(-pBase, w + pBase)
            val py = h * fall
            drawSakuraPetal(c, px, py, pBase * pt[2], pt[3] + animPhase * 260f * (if (idx % 2 == 0) 1f else -1f), pt[4].toInt())
        }

        val bokehP = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((bx, by, brFrac) in arrayOf(
            floatArrayOf(0.22f, 0.18f, 0.045f),
            floatArrayOf(0.56f, 0.14f, 0.035f),
            floatArrayOf(0.78f, 0.66f, 0.050f),
            floatArrayOf(0.32f, 0.88f, 0.040f)
        )) {
            val r = m * brFrac
            bokehP.shader = RadialGradient(w * bx, h * by, r, Color.argb(95, 255, 228, 242), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(w * bx, h * by, r, bokehP)
        }
    }

    // ================= 2. DEEP GALAXY COSMOS & NEBULA (CINEMATIC ATMOSPHERIC!) =================

    private fun drawFourPointStar(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val p = Path().apply {
            moveTo(cx, cy - r); quadTo(cx, cy, cx + r, cy)
            quadTo(cx, cy, cx, cy + r); quadTo(cx, cy, cx - r, cy)
            quadTo(cx, cy, cx, cy - r); close()
        }
        c.drawPath(p, paint)
    }

    private fun drawGalaxyEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        // Rich Multi-Color Cosmic Nebula Clouds
        c.drawOval(RectF(-w * 0.15f, -h * 0.35f, w * 0.78f, h * 0.65f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.25f, h * 0.14f, maxOf(w, h) * 0.55f, Color.argb(105, 99, 102, 241), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawOval(RectF(w * 0.32f, h * 0.18f, w * 1.15f, h * 1.18f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.78f, h * 0.72f, maxOf(w, h) * 0.55f, Color.argb(96, 168, 85, 247), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.86f, h * 0.18f, m * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.86f, h * 0.18f, m * 0.68f, Color.argb(88, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Luminous Ringed Saturn Planet in Top-Right Corner
        val plX = w * 0.88f
        val plY = h * 0.22f
        val plR = (m * 0.115f).coerceIn(18f, 44f)
        c.drawCircle(plX, plY, plR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                plX - plR * 0.3f, plY - plR * 0.3f, plR * 1.3f,
                intArrayOf(Color.argb(175, 196, 181, 253), Color.argb(145, 79, 70, 229), Color.argb(110, 15, 23, 42)),
                floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
            )
        })
        c.save()
        c.rotate(-24f, plX, plY)
        c.drawOval(RectF(plX - plR * 1.95f, plY - plR * 0.42f, plX + plR * 1.95f, plY + plR * 0.42f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (plR * 0.16f).coerceIn(2.4f, 6.5f)
            shader = LinearGradient(plX - plR * 1.95f, plY, plX + plR * 1.95f, plY, Color.argb(40, 56, 189, 248), Color.argb(195, 224, 242, 254), Shader.TileMode.CLAMP)
        })
        c.restore()

        // Dramatic Shooting Star Comets
        val comets = arrayOf(
            floatArrayOf(0.68f, 0.14f, 0.22f, 0.18f),
            floatArrayOf(0.34f, 0.72f, 0.17f, 0.14f),
            floatArrayOf(0.86f, 0.62f, 0.14f, 0.11f)
        )
        for ((ci, cm) in comets.withIndex()) {
            val shift = ((animPhase * 1.4f + ci * 0.33f) % 1f) * 0.18f
            val hx = w * (cm[0] + shift)
            val hy = h * (cm[1] + shift * 0.7f)
            val tx = hx - w * cm[2]
            val ty = hy - h * cm[3]
            c.drawLine(tx, ty, hx, hy, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (m * 0.014f).coerceIn(2.2f, 4.8f)
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(tx, ty, hx, hy, Color.TRANSPARENT, Color.argb(235, 240, 249, 255), Shader.TileMode.CLAMP)
            })
            drawFourPointStar(c, hx, hy, (m * 0.042f).coerceIn(8f, 18f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }

        // Rich Starfield + Glowing 4-Point Starbursts
        val stars = arrayOf(
            floatArrayOf(0.08f, 0.14f, 1.35f), floatArrayOf(0.22f, 0.24f, 0.85f), floatArrayOf(0.42f, 0.12f, 1.15f),
            floatArrayOf(0.58f, 0.28f, 0.90f), floatArrayOf(0.76f, 0.44f, 1.25f), floatArrayOf(0.92f, 0.82f, 1.10f),
            floatArrayOf(0.14f, 0.78f, 1.30f), floatArrayOf(0.48f, 0.86f, 0.95f), floatArrayOf(0.68f, 0.88f, 1.15f),
            floatArrayOf(0.28f, 0.56f, 0.80f)
        )
        val starP = Paint(Paint.ANTI_ALIAS_FLAG)
        val sBase = (m * 0.036f).coerceIn(7f, 16f)
        for ((idx, st) in stars.withIndex()) {
            val tw = 0.58f + 0.42f * sin((animPhase * 2f * PI) + idx * 1.3).toFloat()
            val al = (245 * tw).toInt().coerceIn(80, 255)
            val sx = w * st[0]; val sy = h * st[1]; val sr = sBase * st[2] * (0.82f + 0.22f * tw)
            val col = when (idx % 3) {
                0 -> Color.argb(al, 255, 255, 255)
                1 -> Color.argb(al, 125, 211, 252)
                else -> Color.argb(al, 254, 240, 138)
            }
            c.drawCircle(sx, sy, sr * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(sx, sy, sr * 1.45f, Color.argb((al * 0.42f).toInt(), Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            starP.color = col
            drawFourPointStar(c, sx, sy, sr, starP)
        }
        val dustP = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 26) {
            val dx = w * (((i * 37 + 13) % 97) / 97f)
            val dy = h * (((i * 53 + 7) % 89) / 89f)
            dustP.color = Color.argb(125 + (i * 19) % 115, 224, 242, 254)
            c.drawCircle(dx, dy, (m * 0.0065f).coerceIn(1.3f, 2.9f), dustP)
        }
    }

    // ================= 3. MYSTIC FOREST FIREFLIES (CINEMATIC ATMOSPHERIC!) =================

    private fun drawFirefliesEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        // Enchanted Emerald-Gold Twilight Forest Mist along bottom & edges
        c.drawRect(0f, h * 0.48f, w, h, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.48f, 0f, h,
                intArrayOf(Color.TRANSPARENT, Color.argb(58, 16, 185, 129), Color.argb(115, 6, 78, 59)),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(w * 0.14f, h * 0.85f, m * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.14f, h * 0.85f, m * 0.72f, Color.argb(95, 250, 204, 21), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.86f, h * 0.22f, m * 0.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.86f, h * 0.22f, m * 0.65f, Color.argb(85, 52, 211, 153), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Soft Luminous Floating Flight Arc
        val arcP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (m * 0.008f).coerceIn(1.5f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(w * 0.1f, h * 0.8f, w * 0.9f, h * 0.2f, Color.argb(120, 250, 204, 21), Color.argb(120, 52, 211, 153), Shader.TileMode.CLAMP)
        }
        val trail1 = Path().apply {
            moveTo(w * 0.06f, h * 0.78f)
            cubicTo(w * 0.28f, h * 0.62f, w * 0.56f, h * 0.88f, w * 0.88f, h * 0.54f)
        }
        c.drawPath(trail1, arcP)

        // 14 Rich Layered Glowing Fireflies
        val flies = arrayOf(
            floatArrayOf(0.10f, 0.24f, 1.35f, 0f), floatArrayOf(0.24f, 0.74f, 1.55f, 1f),
            floatArrayOf(0.38f, 0.16f, 1.15f, 0f), floatArrayOf(0.54f, 0.82f, 1.45f, 1f),
            floatArrayOf(0.72f, 0.20f, 1.50f, 0f), floatArrayOf(0.86f, 0.36f, 1.30f, 1f),
            floatArrayOf(0.92f, 0.76f, 1.45f, 0f), floatArrayOf(0.64f, 0.54f, 1.05f, 1f),
            floatArrayOf(0.16f, 0.52f, 1.20f, 0f), floatArrayOf(0.42f, 0.62f, 0.95f, 1f),
            floatArrayOf(0.78f, 0.70f, 1.35f, 0f), floatArrayOf(0.32f, 0.34f, 1.00f, 1f),
            floatArrayOf(0.58f, 0.14f, 1.25f, 0f), floatArrayOf(0.88f, 0.14f, 1.10f, 1f)
        )
        val rBase = (m * 0.092f).coerceIn(18f, 44f)
        val coreP = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((idx, fl) in flies.withIndex()) {
            val pulse = 0.65f + 0.35f * sin((animPhase * 2f * PI) + idx * 1.1).toFloat()
            val fx = w * fl[0] + cos((animPhase * 2f * PI) + idx).toFloat() * (w * 0.025f)
            val fy = h * fl[1] + sin((animPhase * 2f * PI) + idx * 1.4).toFloat() * (h * 0.035f)
            val rad = rBase * fl[2] * pulse
            val isGold = fl[3] < 0.5f
            val rCol = if (isGold) 253 else 52
            val gCol = if (isGold) 224 else 211
            val bCol = if (isGold) 71 else 153

            c.drawCircle(fx, fy, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    fx, fy, rad,
                    intArrayOf(
                        Color.argb((225 * pulse).toInt().coerceIn(90, 255), 255, 255, 240),
                        Color.argb((155 * pulse).toInt().coerceIn(55, 195), rCol, gCol, bCol),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.34f, 1f), Shader.TileMode.CLAMP
                )
            })
            coreP.color = Color.argb((245 * pulse).toInt().coerceIn(140, 255), 255, 255, 255)
            c.drawCircle(fx, fy, (rad * 0.16f).coerceIn(2.6f, 6.2f), coreP)
        }
    }

    // ================= 4. MAGICAL AURORA & SPIRIT BUTTERFLIES (CINEMATIC ATMOSPHERIC!) =================

    private fun drawGlowingButterfly(
        c: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        rotDeg: Float,
        wingSpread: Float,
        cOuter: Int,
        cInner: Int
    ) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotDeg)

        c.drawCircle(0f, 0f, size * 1.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, size * 1.9f,
                Color.argb(145, Color.red(cOuter), Color.green(cOuter), Color.blue(cOuter)),
                Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        })

        val sx = wingSpread.coerceIn(0.45f, 1.0f)
        val wingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(-size, -size, size, size, cOuter, cInner, Shader.TileMode.CLAMP)
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.085f).coerceIn(1.2f, 3.0f)
            color = Color.argb(235, 255, 255, 255)
        }

        val leftUp = Path().apply {
            moveTo(0f, -size * 0.1f)
            cubicTo(-size * 0.5f * sx, -size * 1.1f, -size * 1.38f * sx, -size * 0.72f, -size * 1.15f * sx, size * 0.08f)
            cubicTo(-size * 0.8f * sx, size * 0.34f, -size * 0.25f * sx, size * 0.18f, 0f, size * 0.06f)
            close()
        }
        val rightUp = Path().apply {
            moveTo(0f, -size * 0.1f)
            cubicTo(size * 0.5f * sx, -size * 1.1f, size * 1.38f * sx, -size * 0.72f, size * 1.15f * sx, size * 0.08f)
            cubicTo(size * 0.8f * sx, size * 0.34f, size * 0.25f * sx, size * 0.18f, 0f, size * 0.06f)
            close()
        }
        val leftDown = Path().apply {
            moveTo(0f, size * 0.08f)
            cubicTo(-size * 0.78f * sx, size * 0.24f, -size * 0.94f * sx, size * 0.98f, -size * 0.34f * sx, size * 0.92f)
            cubicTo(-size * 0.12f * sx, size * 0.82f, -size * 0.06f * sx, size * 0.42f, 0f, size * 0.22f)
            close()
        }
        val rightDown = Path().apply {
            moveTo(0f, size * 0.08f)
            cubicTo(size * 0.78f * sx, size * 0.24f, size * 0.94f * sx, size * 0.98f, size * 0.34f * sx, size * 0.92f)
            cubicTo(size * 0.12f * sx, size * 0.82f, size * 0.06f * sx, size * 0.42f, 0f, size * 0.22f)
            close()
        }

        for (wp in arrayOf(leftUp, rightUp, leftDown, rightDown)) {
            c.drawPath(wp, wingPaint)
            c.drawPath(wp, rimPaint)
        }
        c.drawLine(0f, -size * 0.36f, 0f, size * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; strokeWidth = (size * 0.13f).coerceIn(1.8f, 4.2f); strokeCap = Paint.Cap.ROUND
        })
        c.restore()
    }

    private fun drawMagicalGlowEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        // Ethereal Iridescent Aurora Curtain Wash along Top!
        val auroraTop = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.34f)
            cubicTo(w * 0.72f, h * 0.48f, w * 0.34f, h * 0.14f, 0f, h * 0.38f)
            close()
        }
        c.drawPath(auroraTop, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h * 0.42f,
                intArrayOf(
                    Color.argb(115, 0, 229, 255),
                    Color.argb(95, 168, 85, 247),
                    Color.argb(90, 236, 72, 153),
                    Color.argb(72, 250, 204, 21)
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
        })

        // Secondary luminous silk aurora wave ribbon
        val silkRibbon = Path().apply {
            moveTo(0f, h * 0.28f)
            cubicTo(w * 0.28f, h * 0.08f, w * 0.68f, h * 0.42f, w, h * 0.18f)
        }
        c.drawPath(silkRibbon, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (m * 0.042f).coerceIn(10f, 22f)
            shader = LinearGradient(0f, 0f, w, 0f, Color.argb(65, 56, 189, 248), Color.argb(72, 232, 121, 249), Shader.TileMode.CLAMP)
        })
        c.drawPath(silkRibbon, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (m * 0.011f).coerceIn(2.2f, 4.8f)
            shader = LinearGradient(0f, 0f, w, 0f, Color.argb(215, 224, 242, 254), Color.argb(215, 254, 240, 138), Shader.TileMode.CLAMP)
        })

        // Bottom warm magenta-cyan aura glow
        c.drawCircle(w * 0.16f, h * 0.90f, m * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.16f, h * 0.90f, m * 0.72f, Color.argb(88, 232, 121, 249), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.86f, h * 0.84f, m * 0.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.86f, h * 0.84f, m * 0.65f, Color.argb(82, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // Hero Spirit Butterflies (properly scaled, glowing & crisp!)
        val flap1 = 0.62f + 0.38f * sin(animPhase * 4f * PI).toFloat()
        val flap2 = 0.62f + 0.38f * cos(animPhase * 4f * PI).toFloat()
        val bSize = (m * 0.088f).coerceIn(17f, 38f)

        drawGlowingButterfly(
            c, w * 0.87f, h * 0.24f + sin(animPhase * 2f * PI).toFloat() * (h * 0.04f),
            bSize * 1.15f, -20f, flap1,
            Color.parseColor("#00E5FF"), Color.parseColor("#818CF8")
        )
        drawGlowingButterfly(
            c, w * 0.12f, h * 0.80f + cos(animPhase * 2f * PI).toFloat() * (h * 0.03f),
            bSize * 0.95f, 18f, flap2,
            Color.parseColor("#FDE047"), Color.parseColor("#F472B6")
        )
        drawGlowingButterfly(
            c, w * 0.56f, h * 0.14f + sin(animPhase * 2f * PI + 1.4).toFloat() * (h * 0.025f),
            bSize * 0.72f, -12f, flap2,
            Color.parseColor("#C084FC"), Color.parseColor("#38BDF8")
        )

        // Fairy Stardust & Radiant Sparkles
        val spPts = arrayOf(
            floatArrayOf(0.24f, 0.18f, 1.15f), floatArrayOf(0.42f, 0.12f, 0.85f),
            floatArrayOf(0.72f, 0.16f, 1.25f), floatArrayOf(0.80f, 0.46f, 0.90f),
            floatArrayOf(0.26f, 0.86f, 1.10f), floatArrayOf(0.64f, 0.84f, 1.00f),
            floatArrayOf(0.92f, 0.72f, 0.95f), floatArrayOf(0.10f, 0.38f, 0.85f)
        )
        val spP = Paint(Paint.ANTI_ALIAS_FLAG)
        val spR = (m * 0.036f).coerceIn(7f, 16f)
        for ((idx, sp) in spPts.withIndex()) {
            val tw = 0.62f + 0.38f * sin((animPhase * 2f * PI) + idx * 1.2).toFloat()
            spP.color = when (idx % 3) {
                0 -> Color.argb((240 * tw).toInt(), 255, 255, 255)
                1 -> Color.argb((230 * tw).toInt(), 125, 211, 252)
                else -> Color.argb((230 * tw).toInt(), 254, 240, 138)
            }
            drawFourPointStar(c, w * sp[0], h * sp[1], spR * sp[2] * tw, spP)
        }
    }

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

            val surf = previewColorConfig.surfaceStyle
            val isWhite = previewEffectId == "snow_white_frost" || surf == "frost_white"
            val c1 = if (previewColorConfig.useCustom) parseColorSafe(previewColorConfig.primaryHex, Color.parseColor("#38BDF8"))
            else Color.parseColor("#38BDF8")
            val c2 = if (previewColorConfig.useCustom) {
                if (previewColorConfig.isGradient) parseColorSafe(previewColorConfig.secondaryHex, Color.parseColor("#A78BFA")) else c1
            } else Color.parseColor("#A78BFA")

            // Simulated bright dreamy wallpaper behind preview so Liquid Glass transparency is immediately visible!
            canvas.drawRoundRect(RectF(0f, 0f, w, h), 20f * d, 20f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.parseColor("#1E3A5F"), Color.parseColor("#475569"), Color.parseColor("#334155")),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
            })
            canvas.drawCircle(w * 0.22f, h * 0.25f, h * 0.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.22f, h * 0.25f, h * 0.65f, Color.argb(120, 244, 182, 206), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(w * 0.82f, h * 0.78f, h * 0.7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * 0.82f, h * 0.78f, h * 0.7f, Color.argb(115, 125, 211, 252), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })

            val pad = 8f * d
            val rect = RectF(pad, pad, w - pad, h - pad)
            val corner = 18f * d
            val clipPath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }

            // 1. Surface Style Glass Backdrop
            when (surf) {
                "transparent" -> Unit
                "frost_white" -> {
                    val op = previewColorConfig.glassOpacityPct.coerceAtLeast(62)
                    canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            applyGlassAlpha(Color.parseColor("#FFFFFF"), op),
                            applyGlassAlpha(Color.parseColor("#E6F2FF"), op),
                            Shader.TileMode.CLAMP
                        )
                    })
                }
                "aurora" -> {
                    val op = previewColorConfig.glassOpacityPct.coerceAtLeast(52)
                    canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            intArrayOf(
                                applyGlassAlpha(Color.parseColor("#1E1B4B"), op),
                                applyGlassAlpha(Color.parseColor("#0F3460"), op),
                                applyGlassAlpha(Color.parseColor("#3B1D5E"), op)
                            ),
                            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                        )
                    })
                }
                else -> {
                    // Crystal Liquid Glass (translucent iOS 26 dock feel!)
                    val op = previewColorConfig.glassOpacityPct.coerceIn(8, 95)
                    canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            applyGlassAlpha(Color.parseColor("#FFFFFF"), (op * 0.78f).toInt().coerceAtLeast(10)),
                            applyGlassAlpha(Color.parseColor("#0F172A"), op),
                            Shader.TileMode.CLAMP
                        )
                    })
                }
            }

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

        // Surface Style Selector: CLEAR GLASS (iOS 26) | FROST WHITE | AURORA | NO BG
        val lblSurf = TextView(activity).apply {
            text = "GLASS SURFACE STYLE (NO BLACK BOX!)"
            setTextColor(Color.parseColor("#BAE6FD")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(5))
        }
        card.addView(lblSurf)
        val surfRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#CC050E22"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        val surfSpecs = listOf(
            "liquid_glass" to "LIQUID GLASS",
            "frost_white" to "FROST WHITE",
            "aurora" to "AURORA",
            "transparent" to "NO BG"
        )
        val surfBtns = LinkedHashMap<String, TextView>()
        for ((sKey, sLbl) in surfSpecs) {
            val tvS = TextView(activity).apply {
                text = sLbl; textSize = 9.0f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            surfBtns[sKey] = tvS
            surfRow.addView(tvS)
        }
        card.addView(surfRow)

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
            max = 95 // 0..95 (Crystal Transparent to Solid!)
            progress = cfg.glassOpacityPct.coerceIn(0, 95)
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

            for ((sKey, tvS) in surfBtns) {
                val sel = cfg.surfaceStyle == sKey
                tvS.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tvS.background = if (sel) GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#38BDF8")) } else null
            }
            lblOpacity.text = "Glass Opacity: ${cfg.glassOpacityPct}%"
            lblGlow.text = "Accent Glow: ${cfg.glowPct}%"
            livePreview.previewColorConfig = cfg
            livePreview.previewEffectId = NovaSystemEngine.getActiveWidgetEffectId(activity)
        }

        for ((sKey, tvS) in surfBtns) {
            tvS.setOnClickListener {
                val idealOp = when (sKey) {
                    "transparent" -> 0
                    "frost_white" -> 76
                    "aurora" -> 68
                    else -> 24
                }
                cfg = cfg.copy(surfaceStyle = sKey, glassOpacityPct = idealOp)
                seekOpacity.progress = idealOp
                saveWidgetColorConfig(activity, cfg)
                refreshStudioUi()
                onConfigApplied()
            }
        }

        btnNormal.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = false); refreshStudioUi() }
        btnGradient.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = true); refreshStudioUi() }
        btnResetDef.setOnClickListener {
            cfg = WidgetColorConfig(false, true, "#38BDF8", "#A78BFA", 24, 65, "liquid_glass")
            seekOpacity.progress = 24
            seekGlow.progress = 65
            saveWidgetColorConfig(activity, cfg)
            refreshStudioUi()
            onConfigApplied()
            Toast.makeText(activity, "Reset to Crystal Liquid Glass!", Toast.LENGTH_SHORT).show()
        }

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(glassOpacityPct = p.coerceIn(0, 95))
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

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
 * NovaWidgetEffectsEngine v6.0 — Standalone OMEGA-22 Widget Studio (Zero System/Coins Dependency, Zero Emojis!)
 *
 * - Default Preset: Nothing OS (Carbon Jet Black + Pure White + Signature Red #EF4444), Darkness 99%, Snow OFF.
 * - 5 Pro Palettes (1-tap live switch):
 *   Nothing OS, Obsidian Cyan, Monarch Gold, Red Gate, Arctic Frost.
 * - Full Custom Settings: Darkness (45%..100%), Ambient Glow (0%..100%), Specular Rim (0%..100%),
 *   Custom 1-Colour or 2-Colour Gradient + #HEX Picker, and Built-In Free Effects Picker (Snow, Icicles, White Ice,
 *   Sakura, Fireflies, Galaxy, Magical Aurora — all 100% free!).
 */
object NovaWidgetEffectsEngine {

    private const val PREFS_NAME = "novapulse_widget_style_v4"
    private const val KEY_ACTIVE_EFFECT = "active_widget_effect_id"

    data class PalettePreset(
        val id: String,
        val label: String,
        val c1Hex: String,
        val c2Hex: String,
        val bgTopHex: String,
        val bgMidHex: String,
        val bgBotHex: String
    )

    val PALETTES = listOf(
        PalettePreset("nothing_os", "Nothing OS", "#F8FAFC", "#EF4444", "#0C0C0F", "#050507", "#09090C"),
        PalettePreset("obsidian_cyan", "Obsidian Cyan", "#00E5FF", "#6366F1", "#081020", "#030712", "#060D1C"),
        PalettePreset("monarch_gold", "Monarch Gold", "#FACC15", "#F97316", "#140F06", "#080603", "#100B04"),
        PalettePreset("red_gate", "Red Gate", "#F43F5E", "#FB923C", "#18060B", "#0A0205", "#120409"),
        PalettePreset("arctic_frost", "Arctic Frost", "#7DD3FC", "#E0F2FE", "#09182B", "#040C18", "#071424")
    )

    val ALL_FREE_EFFECTS = listOf(
        Triple("none", "Clean Minimal (Off)", "Pure carbon & obsidian glass with zero particles"),
        Triple("snow_free", "Fluffy Snow", "Sculpted snowdrift rim + crisp 6-point crystal flakes"),
        Triple("extra_snow_drifts", "Snow + Icicles", "Thick 3D top snowdrift + hanging crystal icicles"),
        Triple("snow_white_frost", "White Ice Glass", "Bright frosted winter ice card + glacial sparkles"),
        Triple("eff_sakura", "Sakura Blossoms", "Cherry blossom branch + drifting pink petals"),
        Triple("eff_fireflies", "Mystic Fireflies", "Warm golden & emerald glowing forest fireflies"),
        Triple("eff_galaxy", "Deep Galaxy", "Ringed planet, nebula glow & twinkling stars"),
        Triple("eff_magical_glow", "Magical Aurora", "Glowing aurora ribbons & spirit butterflies")
    )

    data class WidgetColorConfig(
        val useCustom: Boolean,
        val isGradient: Boolean,
        val primaryHex: String,
        val secondaryHex: String,
        val glassOpacityPct: Int,            // 45..100 (default 99 = razor-sharp ultra-dark!)
        val glowPct: Int,                    // 0..100
        val borderOpacityPct: Int = 82,      // 0..100 (glass specular rim)
        val snowIntensityPct: Int = 90,      // 25..100 (3D snowdrift & flake density)
        val surfaceStyle: String = "frosted",
        val paletteId: String = "nothing_os"
    )

    val COLOR_SWATCHES = listOf(
        "#F8FAFC" to "Nothing White",
        "#EF4444" to "Nothing Red",
        "#00E5FF" to "Cyber Cyan",
        "#38BDF8" to "Sky Neon",
        "#6366F1" to "Indigo",
        "#C084FC" to "Shadow Violet",
        "#F472B6" to "Sakura Pink",
        "#FACC15" to "Monarch Gold",
        "#34D399" to "Emerald",
        "#FB923C" to "Sunset"
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getActiveEffectId(ctx: Context): String {
        return prefs(ctx).getString(KEY_ACTIVE_EFFECT, "none") ?: "none"
    }

    fun setActiveEffectId(ctx: Context, effectId: String) {
        val clean = effectId.ifBlank { "none" }
        prefs(ctx).edit().putString(KEY_ACTIVE_EFFECT, clean).apply()
        // Quietly mirror to legacy pref so CyberWidgetRenderer stays synced too
        try {
            ctx.applicationContext
                .getSharedPreferences("novapulse_solo_system_v1", Context.MODE_PRIVATE)
                .edit()
                .putString("equipped_widget_effect", clean)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun parseColorSafe(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            val clean = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
            Color.parseColor(clean)
        } catch (_: Throwable) {
            fallback
        }
    }

    /**
     * Auto-Contrast Ink Engine: dark jet ink on bright fills, pure white ink on dark fills.
     */
    fun contrastTextOn(bgColor: Int): Int {
        val lum = (0.299 * Color.red(bgColor) + 0.587 * Color.green(bgColor) + 0.114 * Color.blue(bgColor)) / 255.0
        return if (lum > 0.60) Color.parseColor("#04060A") else Color.WHITE
    }

    fun getPaletteById(id: String?): PalettePreset {
        return PALETTES.firstOrNull { it.id == id } ?: PALETTES.first()
    }

    fun getWidgetColorConfig(ctx: Context): WidgetColorConfig {
        val p = prefs(ctx)
        val palId = p.getString("palette_id", "nothing_os") ?: "nothing_os"
        val pal = getPaletteById(palId)
        return WidgetColorConfig(
            useCustom = p.getBoolean("use_custom_color", false),
            isGradient = p.getBoolean("is_gradient", true),
            primaryHex = p.getString("primary_hex", pal.c1Hex) ?: pal.c1Hex,
            secondaryHex = p.getString("secondary_hex", pal.c2Hex) ?: pal.c2Hex,
            glassOpacityPct = p.getInt("glass_opacity_pct", 99).coerceIn(45, 100),
            glowPct = p.getInt("glow_pct", 70).coerceIn(0, 100),
            borderOpacityPct = p.getInt("border_opacity_pct", 82).coerceIn(0, 100),
            snowIntensityPct = p.getInt("snow_intensity_pct", 90).coerceIn(25, 100),
            surfaceStyle = p.getString("surface_style", "frosted") ?: "frosted",
            paletteId = pal.id
        )
    }

    fun saveWidgetColorConfig(ctx: Context, cfg: WidgetColorConfig) {
        prefs(ctx).edit()
            .putBoolean("use_custom_color", cfg.useCustom)
            .putBoolean("is_gradient", cfg.isGradient)
            .putString("primary_hex", cfg.primaryHex)
            .putString("secondary_hex", cfg.secondaryHex)
            .putInt("glass_opacity_pct", cfg.glassOpacityPct.coerceIn(45, 100))
            .putInt("glow_pct", cfg.glowPct.coerceIn(0, 100))
            .putInt("border_opacity_pct", cfg.borderOpacityPct.coerceIn(0, 100))
            .putInt("snow_intensity_pct", cfg.snowIntensityPct.coerceIn(25, 100))
            .putString("surface_style", cfg.surfaceStyle)
            .putString("palette_id", cfg.paletteId)
            .apply()
    }

    fun resolveAccentPair(ctx: Context, fallbackStart: Int, fallbackEnd: Int): Pair<Int, Int> {
        val cfg = getWidgetColorConfig(ctx)
        val pal = getPaletteById(cfg.paletteId)
        if (!cfg.useCustom) {
            return parseColorSafe(pal.c1Hex, fallbackStart) to parseColorSafe(pal.c2Hex, fallbackEnd)
        }
        val c1 = parseColorSafe(cfg.primaryHex, fallbackStart)
        val c2 = if (cfg.isGradient) parseColorSafe(cfg.secondaryHex, fallbackEnd) else c1
        return c1 to c2
    }

    fun resolveSurfaceStops(ctx: Context, isWhiteFrost: Boolean): Triple<Int, Int, Int> {
        val cfg = getWidgetColorConfig(ctx)
        if (isWhiteFrost) {
            return Triple(
                applyGlassAlpha(Color.parseColor("#F4FAFF"), cfg.glassOpacityPct),
                applyGlassAlpha(Color.parseColor("#E3F2FE"), cfg.glassOpacityPct),
                applyGlassAlpha(Color.parseColor("#D4EBFD"), cfg.glassOpacityPct)
            )
        }
        val pal = getPaletteById(cfg.paletteId)
        return Triple(
            applyGlassAlpha(parseColorSafe(pal.bgTopHex, Color.parseColor("#0C0C0F")), cfg.glassOpacityPct),
            applyGlassAlpha(parseColorSafe(pal.bgMidHex, Color.parseColor("#050507")), cfg.glassOpacityPct),
            applyGlassAlpha(parseColorSafe(pal.bgBotHex, Color.parseColor("#09090C")), cfg.glassOpacityPct)
        )
    }

    fun applyGlassAlpha(color: Int, opacityPct: Int): Int {
        val a = ((opacityPct.coerceIn(30, 100) * 255) / 100).coerceIn(76, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    // ================= FREE EFFECTS PICKER DIALOG (ZERO COINS / ZERO SYSTEM!) =================

    fun showEffectsPickerDialog(activity: Activity, onEffectSelected: () -> Unit) {
        val current = getActiveEffectId(activity)
        val labels = ALL_FREE_EFFECTS.map { (id, title, desc) ->
            val mark = if (id == current) "[ACTIVE] " else ""
            "$mark$title\n$desc"
        }.toTypedArray()

        AlertDialog.Builder(activity)
            .setTitle("Widget Effects (All Free)")
            .setItems(labels) { _, which ->
                val chosen = ALL_FREE_EFFECTS[which]
                setActiveEffectId(activity, chosen.first)
                onEffectSelected()
                Toast.makeText(activity, "${chosen.second} applied!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    // ================= REAL VISUAL PARTICLE EFFECT RENDERERS (CRISP 3D SNOW + CINEMATIC EFFECTS) =================

    fun drawWidgetEffectOverlay(
        c: Canvas,
        w: Float,
        h: Float,
        effectId: String,
        isWhiteBg: Boolean = false,
        animPhase: Float = 0f,
        intensityPct: Int = 90
    ) {
        val inten = (intensityPct.coerceIn(25, 100) / 100f)
        when (effectId) {
            "none", "" -> return
            "snow_free" -> drawOgSnowfallEffect(c, w, h, isWhiteBg, heavy = false, animPhase = animPhase, intensity = inten)
            "extra_snow_drifts" -> drawOgSnowfallEffect(c, w, h, isWhiteBg, heavy = true, animPhase = animPhase, intensity = inten)
            "snow_white_frost" -> {
                drawOgSnowfallEffect(c, w, h, isWhite = true, heavy = false, animPhase = animPhase, intensity = inten * 0.88f)
                drawWhiteFrostSparkles(c, w, h, animPhase)
            }
            "eff_sakura" -> drawSakuraEffect(c, w, h, animPhase)
            "eff_fireflies" -> drawFirefliesEffect(c, w, h, animPhase)
            "eff_galaxy" -> drawGalaxyEffect(c, w, h, animPhase)
            "eff_magical_glow" -> drawMagicalGlowEffect(c, w, h, animPhase)
        }
    }

    fun isSnowStyleEffect(effectId: String): Boolean {
        return effectId == "snow_free" || effectId == "extra_snow_drifts" || effectId == "snow_white_frost"
    }

    private fun drawCrystalSnowflake(c: Canvas, cx: Float, cy: Float, radius: Float, alpha: Int, isWhiteBg: Boolean = false) {
        val safeA = alpha.coerceIn(28, 255)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.14f).coerceIn(1.4f, 3.4f)
            strokeCap = Paint.Cap.ROUND
            color = if (isWhiteBg) Color.argb(safeA, 2, 132, 199) else Color.argb(safeA, 234, 248, 255)
        }
        val piOver3 = PI / 3.0
        for (i in 0 until 6) {
            val ang = piOver3 * i - PI / 2.0
            val ex = cx + (radius * cos(ang)).toFloat()
            val ey = cy + (radius * sin(ang)).toFloat()
            c.drawLine(cx, cy, ex, ey, p)
            val mx = cx + (radius * 0.60f * cos(ang)).toFloat()
            val my = cy + (radius * 0.60f * sin(ang)).toFloat()
            val br = radius * 0.34f
            for (side in intArrayOf(-1, 1)) {
                val bAng = ang + side * (PI / 4.2)
                c.drawLine(mx, my, mx + (br * cos(bAng)).toFloat(), my + (br * sin(bAng)).toFloat(), p)
            }
        }
        c.drawCircle(cx, cy, (radius * 0.16f).coerceAtLeast(1.6f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhiteBg) Color.argb((safeA + 20).coerceAtMost(255), 56, 189, 248) else Color.argb((safeA + 35).coerceAtMost(255), 255, 255, 255)
        })
    }

    private fun drawOgSnowfallEffect(
        c: Canvas,
        w: Float,
        h: Float,
        isWhite: Boolean,
        heavy: Boolean,
        animPhase: Float,
        intensity: Float = 0.90f
    ) {
        if (w <= 20f || h <= 20f) return
        val isSlim = h < 270f
        val mult = intensity.coerceIn(0.30f, 1.15f)

        val capDepth = (h * (if (isSlim) (if (heavy) 0.105f else 0.068f) else (if (heavy) 0.072f else 0.048f)) * (0.75f + 0.32f * mult))
            .coerceIn(8f, if (heavy) 34f else 22f)

        val snowCap = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, capDepth * 0.88f)
            cubicTo(w * 0.82f, capDepth * 1.60f, w * 0.64f, capDepth * 0.42f, w * 0.44f, capDepth * 1.44f)
            cubicTo(w * 0.25f, capDepth * 1.85f, w * 0.11f, capDepth * 0.60f, 0f, capDepth * 1.12f)
            close()
        }

        c.save()
        c.translate(0f, 3.2f)
        c.drawPath(snowCap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(((if (heavy) 92 else 55) * mult).toInt().coerceIn(18, 108), 56, 189, 248)
        })
        c.restore()

        c.drawPath(snowCap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, capDepth * 1.85f,
                intArrayOf(
                    Color.argb(((if (heavy) 252 else 218) * mult).toInt().coerceIn(95, 255), 255, 255, 255),
                    Color.argb(((if (heavy) 232 else 165) * mult).toInt().coerceIn(70, 240), 232, 246, 255),
                    Color.argb(((if (heavy) 145 else 82) * mult).toInt().coerceIn(30, 165), 186, 230, 253)
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        val icPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, capDepth * 2.8f,
                Color.argb((242 * mult).toInt().coerceIn(100, 250), 250, 253, 255),
                Color.argb((110 * mult).toInt().coerceIn(38, 140), 125, 211, 252),
                Shader.TileMode.CLAMP
            )
        }
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((220 * mult).toInt().coerceIn(80, 235), 255, 255, 255)
            strokeWidth = 1.6f
            strokeCap = Paint.Cap.ROUND
        }
        val icicleXs = if (heavy) {
            if (isSlim) floatArrayOf(0.09f, 0.25f, 0.44f, 0.66f, 0.87f)
            else floatArrayOf(0.08f, 0.21f, 0.36f, 0.54f, 0.73f, 0.89f)
        } else {
            floatArrayOf(0.16f, 0.56f, 0.85f)
        }
        icicleXs.forEachIndexed { idx, frac ->
            val ix = w * frac
            val iw = (capDepth * (if (heavy) 0.27f else 0.19f)).coerceIn(3.4f, 8.6f)
            val ih = capDepth * (if (heavy) (if (idx % 2 == 0) 1.52f else 1.05f) else 0.84f)
            val topY = capDepth * 0.76f
            val ic = Path().apply {
                moveTo(ix - iw, topY)
                lineTo(ix + iw, topY)
                lineTo(ix, topY + ih)
                close()
            }
            c.drawPath(ic, icPaint)
            c.drawLine(ix - iw * 0.26f, topY + 2f, ix - 0.4f, topY + ih * 0.75f, glintPaint)
        }

        val flakeR = (minOf(w, h) * (if (isSlim) 0.086f else if (heavy) 0.058f else 0.048f)).coerceIn(9f, 26f)
        val flakes = arrayOf(
            floatArrayOf(0.92f, 0.22f, 1.06f, 215f),
            floatArrayOf(0.07f, 0.24f, 0.84f, 190f),
            floatArrayOf(0.91f, 0.82f, 0.78f, 175f),
            floatArrayOf(0.09f, 0.84f, 0.74f, 165f),
            floatArrayOf(0.49f, 0.14f, 0.68f, 155f),
            floatArrayOf(0.75f, 0.86f, 0.64f, 150f)
        )
        val count = if (heavy) flakes.size else 4
        for (i in 0 until count) {
            val fl = flakes[i]
            val fy = if (animPhase > 0.001f) ((fl[1] + animPhase * (0.42f + (i % 3) * 0.14f)) % 1.0f) else fl[1]
            val fx = fl[0] + sin((animPhase * 2.0 * PI + i).toDouble()).toFloat() * 0.015f
            drawCrystalSnowflake(c, w * fx, h * fy, flakeR * fl[2], (fl[3] * mult).toInt(), isWhiteBg = isWhite)
        }

        val dotP = Paint(Paint.ANTI_ALIAS_FLAG)
        val specks = arrayOf(
            floatArrayOf(0.15f, 0.18f, 3.0f, 190f),
            floatArrayOf(0.34f, 0.12f, 2.5f, 165f),
            floatArrayOf(0.62f, 0.15f, 2.9f, 175f),
            floatArrayOf(0.84f, 0.34f, 2.8f, 155f),
            floatArrayOf(0.06f, 0.62f, 2.6f, 145f),
            floatArrayOf(0.66f, 0.88f, 3.0f, 155f),
            floatArrayOf(0.24f, 0.82f, 2.5f, 145f),
            floatArrayOf(0.94f, 0.64f, 2.7f, 160f)
        )
        val sc = (minOf(w, h) / 420f).coerceIn(0.65f, 1.30f)
        val spCount = if (heavy) specks.size else 6
        for (i in 0 until spCount) {
            val sp = specks[i]
            val sy = if (animPhase > 0.001f) ((sp[1] + animPhase * 0.55f) % 1.0f) else sp[1]
            val al = (sp[3] * mult).toInt().coerceIn(35, 245)
            dotP.color = if (isWhite) Color.argb(al, 56, 189, 248) else Color.argb(al, 245, 251, 255)
            c.drawCircle(w * sp[0], h * sy, sp[2] * sc * (if (heavy) 1.12f else 1.0f), dotP)
        }
    }

    private fun drawWhiteFrostSparkles(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val scale = (minOf(w, h) / 440f).coerceAtLeast(0.45f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(155, 56, 189, 248) }
        val pts = listOf(0.48f to 0.14f, 0.91f to 0.25f, 0.08f to 0.82f, 0.79f to 0.76f)
        pts.forEachIndexed { idx, (px, py) ->
            val pulse = 0.78f + 0.28f * sin((animPhase * 2.0 * PI + idx * 1.3).toDouble()).toFloat()
            drawFourPointStar(c, w * px, h * py, 9f * scale * pulse, p)
        }
    }

    // ================= SAKURA, GALAXY, FIREFLIES, MAGICAL GLOW =================

    private fun drawSakuraPetal(c: Canvas, cx: Float, cy: Float, size: Float, rotDeg: Float, alpha: Int) {
        c.save(); c.translate(cx, cy); c.rotate(rotDeg)
        val p = Path().apply {
            moveTo(0f, -size)
            cubicTo(size * 0.92f, -size * 0.55f, size * 0.78f, size * 0.62f, 0f, size)
            cubicTo(-size * 0.78f, size * 0.62f, -size * 0.92f, -size * 0.55f, 0f, -size)
            close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, -size, 0f, size, Color.argb(alpha.coerceIn(40, 255), 255, 232, 244), Color.argb(alpha.coerceIn(40, 255), 244, 114, 182), Shader.TileMode.CLAMP)
        }
        c.drawPath(p, fill)
        c.restore()
    }

    private fun drawSakuraBlossom(c: Canvas, cx: Float, cy: Float, radius: Float, rotOffset: Float, alpha: Int) {
        for (i in 0 until 5) {
            val ang = rotOffset + i * 72f
            val rad = Math.toRadians(ang.toDouble())
            drawSakuraPetal(c, cx + (radius * 0.56f * cos(rad)).toFloat(), cy + (radius * 0.56f * sin(rad)).toFloat(), radius * 0.54f, ang + 90f, alpha)
        }
        c.drawCircle(cx, cy, (radius * 0.24f).coerceAtLeast(2.4f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha.coerceIn(110, 255), 254, 240, 138) })
    }

    private fun drawSakuraEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        c.drawCircle(w * 0.88f, h * 0.14f, m * 0.82f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.88f, h * 0.14f, m * 0.82f, Color.argb(85, 244, 114, 182), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        val branch = Path().apply { moveTo(w, h * 0.04f); cubicTo(w * 0.86f, h * 0.14f, w * 0.78f, h * 0.08f, w * 0.64f, h * 0.22f) }
        c.drawPath(branch, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = (m * 0.016f).coerceIn(2.2f, 5.5f); color = Color.argb(150, 92, 46, 72) })
        val br = (m * 0.095f).coerceIn(16f, 40f)
        drawSakuraBlossom(c, w * 0.90f, h * 0.11f, br * 1.15f, animPhase * 22f, 230)
        drawSakuraBlossom(c, w * 0.78f, h * 0.16f, br * 0.92f, -animPhase * 28f + 18f, 215)
        drawSakuraBlossom(c, w * 0.08f, h * 0.86f, br * 0.88f, animPhase * 18f + 12f, 175)
        val petals = arrayOf(
            floatArrayOf(0.10f, 0.16f, 1.05f, 28f, 195f), floatArrayOf(0.24f, 0.28f, 0.78f, 115f, 165f),
            floatArrayOf(0.38f, 0.12f, 0.92f, 62f, 185f), floatArrayOf(0.82f, 0.56f, 1.00f, 130f, 190f),
            floatArrayOf(0.72f, 0.82f, 0.95f, 18f, 185f), floatArrayOf(0.28f, 0.72f, 0.88f, 165f, 175f)
        )
        val pBase = (m * 0.036f).coerceIn(7f, 17f)
        for ((idx, pt) in petals.withIndex()) {
            val fall = (pt[1] + animPhase * (0.45f + (idx % 3) * 0.18f)) % 1.14f - 0.07f
            val sway = sin((animPhase * 2f * PI) + idx * 1.15).toFloat() * (w * 0.035f)
            drawSakuraPetal(c, (w * pt[0] + sway).coerceIn(-pBase, w + pBase), h * fall, pBase * pt[2], pt[3] + animPhase * 260f, pt[4].toInt())
        }
    }

    private fun drawFourPointStar(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val p = Path().apply {
            moveTo(cx, cy - r); quadTo(cx, cy, cx + r, cy); quadTo(cx, cy, cx, cy + r)
            quadTo(cx, cy, cx - r, cy); quadTo(cx, cy, cx, cy - r); close()
        }
        c.drawPath(p, paint)
    }

    private fun drawGalaxyEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        c.drawOval(RectF(-w * 0.15f, -h * 0.35f, w * 0.78f, h * 0.65f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.25f, h * 0.14f, maxOf(w, h) * 0.55f, Color.argb(105, 99, 102, 241), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        val plX = w * 0.88f; val plY = h * 0.22f; val plR = (m * 0.115f).coerceIn(18f, 44f)
        c.drawCircle(plX, plY, plR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(plX - plR * 0.3f, plY - plR * 0.3f, plR * 1.3f, intArrayOf(Color.argb(180, 196, 181, 253), Color.argb(145, 79, 70, 229), Color.argb(110, 15, 23, 42)), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        })
        c.save(); c.rotate(-24f, plX, plY)
        c.drawOval(RectF(plX - plR * 1.95f, plY - plR * 0.42f, plX + plR * 1.95f, plY + plR * 0.42f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = (plR * 0.16f).coerceIn(2.4f, 6.5f)
            shader = LinearGradient(plX - plR * 1.95f, plY, plX + plR * 1.95f, plY, Color.argb(40, 56, 189, 248), Color.argb(195, 224, 242, 254), Shader.TileMode.CLAMP)
        })
        c.restore()
        val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for ((sx, sy, sr) in arrayOf(floatArrayOf(0.10f, 0.16f, 0.038f), floatArrayOf(0.45f, 0.14f, 0.032f), floatArrayOf(0.88f, 0.80f, 0.036f), floatArrayOf(0.14f, 0.82f, 0.040f))) {
            drawFourPointStar(c, w * sx, h * sy, m * sr, starP)
        }
    }

    private fun drawFirefliesEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        val flies = arrayOf(
            floatArrayOf(0.10f, 0.24f, 1.35f, 0f), floatArrayOf(0.24f, 0.78f, 1.50f, 1f),
            floatArrayOf(0.56f, 0.84f, 1.45f, 1f), floatArrayOf(0.74f, 0.20f, 1.48f, 0f),
            floatArrayOf(0.92f, 0.78f, 1.45f, 0f), floatArrayOf(0.88f, 0.14f, 1.10f, 1f)
        )
        val rBase = (m * 0.088f).coerceIn(18f, 42f)
        val coreP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for ((idx, fl) in flies.withIndex()) {
            val pulse = 0.65f + 0.35f * sin((animPhase * 2f * PI) + idx * 1.1).toFloat()
            val fx = w * fl[0] + cos((animPhase * 2f * PI) + idx).toFloat() * (w * 0.024f)
            val fy = h * fl[1] + sin((animPhase * 2f * PI) + idx * 1.4).toFloat() * (h * 0.032f)
            val rad = rBase * fl[2] * pulse
            val isGold = fl[3] < 0.5f
            c.drawCircle(fx, fy, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(fx, fy, rad, intArrayOf(Color.argb(220, 255, 255, 240), Color.argb(150, if (isGold) 253 else 52, if (isGold) 224 else 211, if (isGold) 71 else 153), Color.TRANSPARENT), floatArrayOf(0f, 0.34f, 1f), Shader.TileMode.CLAMP)
            })
            c.drawCircle(fx, fy, (rad * 0.16f).coerceIn(2.6f, 6.2f), coreP)
        }
    }

    private fun drawGlowingButterfly(c: Canvas, cx: Float, cy: Float, size: Float, rotDeg: Float, wingSpread: Float, cOuter: Int, cInner: Int) {
        c.save(); c.translate(cx, cy); c.rotate(rotDeg)
        c.drawCircle(0f, 0f, size * 1.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, size * 1.9f, Color.argb(145, Color.red(cOuter), Color.green(cOuter), Color.blue(cOuter)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        val sx = wingSpread.coerceIn(0.45f, 1.0f)
        val wp = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(-size, -size, size, size, cOuter, cInner, Shader.TileMode.CLAMP) }
        val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = (size * 0.085f).coerceIn(1.2f, 3.0f); color = Color.WHITE }
        val lu = Path().apply { moveTo(0f, -size * 0.1f); cubicTo(-size * 0.5f * sx, -size * 1.1f, -size * 1.38f * sx, -size * 0.72f, -size * 1.15f * sx, size * 0.08f); cubicTo(-size * 0.8f * sx, size * 0.34f, -size * 0.25f * sx, size * 0.18f, 0f, size * 0.06f); close() }
        val ru = Path().apply { moveTo(0f, -size * 0.1f); cubicTo(size * 0.5f * sx, -size * 1.1f, size * 1.38f * sx, -size * 0.72f, size * 1.15f * sx, size * 0.08f); cubicTo(size * 0.8f * sx, size * 0.34f, size * 0.25f * sx, size * 0.18f, 0f, size * 0.06f); close() }
        val ld = Path().apply { moveTo(0f, size * 0.08f); cubicTo(-size * 0.78f * sx, size * 0.24f, -size * 0.94f * sx, size * 0.98f, -size * 0.34f * sx, size * 0.92f); cubicTo(-size * 0.12f * sx, size * 0.82f, -size * 0.06f * sx, size * 0.42f, 0f, size * 0.22f); close() }
        val rd = Path().apply { moveTo(0f, size * 0.08f); cubicTo(size * 0.78f * sx, size * 0.24f, size * 0.94f * sx, size * 0.98f, size * 0.34f * sx, size * 0.92f); cubicTo(size * 0.12f * sx, size * 0.82f, size * 0.06f * sx, size * 0.42f, 0f, size * 0.22f); close() }
        for (p in arrayOf(lu, ru, ld, rd)) { c.drawPath(p, wp); c.drawPath(p, rp) }
        c.restore()
    }

    private fun drawMagicalGlowEffect(c: Canvas, w: Float, h: Float, animPhase: Float) {
        val m = minOf(w, h)
        val flap1 = 0.62f + 0.38f * sin(animPhase * 4f * PI).toFloat()
        val flap2 = 0.62f + 0.38f * cos(animPhase * 4f * PI).toFloat()
        val bSize = (m * 0.088f).coerceIn(17f, 38f)
        drawGlowingButterfly(c, w * 0.87f, h * 0.24f, bSize * 1.15f, -20f, flap1, Color.parseColor("#00E5FF"), Color.parseColor("#818CF8"))
        drawGlowingButterfly(c, w * 0.12f, h * 0.80f, bSize * 0.95f, 18f, flap2, Color.parseColor("#FDE047"), Color.parseColor("#F472B6"))
    }

    // ================= LIVE 60FPS ANIMATED EFFECT & PALETTE PREVIEW VIEW =================

    class WidgetEffectPreviewView(context: Context) : View(context) {
        var previewEffectId: String = "none"
            set(value) { field = value; invalidate() }
        var previewColorConfig: WidgetColorConfig = getWidgetColorConfig(context)
            set(value) { field = value; invalidate() }
        var previewPlayerName: String = "NovaPulse"
        var previewRankCode: String = "NP"

        private var animPhase: Float = 0f
        private var animator: ValueAnimator? = null

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 5200L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { animPhase = it.animatedValue as Float; invalidate() }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel(); animator = null; super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val d = resources.displayMetrics.density

            val isWhite = previewEffectId == "snow_white_frost"
            val pal = getPaletteById(previewColorConfig.paletteId)
            val c1 = if (previewColorConfig.useCustom) parseColorSafe(previewColorConfig.primaryHex, parseColorSafe(pal.c1Hex, Color.WHITE))
            else parseColorSafe(pal.c1Hex, Color.WHITE)
            val c2 = if (previewColorConfig.useCustom) {
                if (previewColorConfig.isGradient) parseColorSafe(previewColorConfig.secondaryHex, parseColorSafe(pal.c2Hex, Color.RED)) else c1
            } else parseColorSafe(pal.c2Hex, Color.RED)

            val pad = 4f * d
            val rect = RectF(pad, pad, w - pad, h - pad)
            val corner = 20f * d
            val clipPath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }

            canvas.drawRoundRect(rect, corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, intArrayOf(Color.parseColor("#CBD5E1"), Color.parseColor("#F1F5F9"), Color.parseColor("#94A3B8")), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            })

            val bgTop = if (isWhite) applyGlassAlpha(Color.parseColor("#F4FAFF"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(parseColorSafe(pal.bgTopHex, Color.parseColor("#0C0C0F")), previewColorConfig.glassOpacityPct)
            val bgBot = if (isWhite) applyGlassAlpha(Color.parseColor("#DCEEFF"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(parseColorSafe(pal.bgBotHex, Color.parseColor("#050507")), previewColorConfig.glassOpacityPct)

            canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgTop, bgBot, Shader.TileMode.CLAMP)
            })

            canvas.save(); canvas.clipPath(clipPath)

            val glowAlpha = ((previewColorConfig.glowPct * 72) / 100).coerceIn(0, 82)
            if (glowAlpha > 4) {
                canvas.drawCircle(rect.left + w * 0.20f, rect.centerY(), h * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(rect.left + w * 0.20f, rect.centerY(), h * 0.68f, Color.argb(glowAlpha, Color.red(c2), Color.green(c2), Color.blue(c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
            }

            if (pal.id == "nothing_os" && !isWhite) {
                val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, 255, 255, 255) }
                var dx = rect.left + 12f * d
                while (dx < rect.right - 8f * d) {
                    var dy = rect.top + 12f * d
                    while (dy < rect.bottom - 8f * d) {
                        canvas.drawCircle(dx, dy, 1.0f * d, dotP)
                        dy += 12f * d
                    }
                    dx += 12f * d
                }
            }

            val fgMain = if (isWhite) Color.parseColor("#081326") else Color.WHITE
            val fgSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#94A3B8")

            val cx = rect.left + h * 0.48f; val cy = rect.centerY() + 2f * d; val rad = h * 0.30f
            val ringRect = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
            canvas.drawCircle(cx, cy, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6040508") })
            canvas.drawArc(ringRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f * d; color = Color.argb(46, 255, 255, 255) })
            canvas.drawArc(ringRect, -90f, 255f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.8f * d; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringRect.left, ringRect.top, ringRect.right, ringRect.bottom, c1, c2, Shader.TileMode.CLAMP)
            })
            val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f * d; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER }
            val fmR = rankP.fontMetrics
            canvas.drawText(previewRankCode, cx, cy - (fmR.ascent + fmR.descent) / 2f, rankP)

            val textX = cx + rad + 16f * d
            val timeStr = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date())
            canvas.drawText(timeStr, textX, rect.top + h * 0.37f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgMain; textSize = 18f * d; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
            canvas.drawText(previewPlayerName, textX, rect.top + h * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c1; textSize = 11.5f * d; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
            canvas.drawText("${pal.label}  |  ${previewColorConfig.glassOpacityPct}% Dark", textX, rect.top + h * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgSub; textSize = 10f * d })
            val barRect = RectF(textX, rect.top + h * 0.79f, rect.right - 16f * d, rect.top + h * 0.79f + 5.5f * d)
            canvas.drawRoundRect(barRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 148, 163, 184) })
            val fillRect = RectF(barRect.left, barRect.top, barRect.left + barRect.width() * 0.72f, barRect.bottom)
            canvas.drawRoundRect(fillRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(fillRect.left, fillRect.top, fillRect.right, fillRect.top, c1, c2, Shader.TileMode.CLAMP) })

            drawWidgetEffectOverlay(canvas, w, h, previewEffectId, isWhiteBg = isWhite, animPhase = animPhase, intensityPct = previewColorConfig.snowIntensityPct)
            canvas.restore()

            val rimAlpha = ((previewColorConfig.borderOpacityPct * 225) / 100).coerceIn(0, 235)
            if (rimAlpha > 6) {
                canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.8f * d
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.argb(rimAlpha, 255, 255, 255),
                            Color.argb((rimAlpha * 0.85f).toInt(), Color.red(c1), Color.green(c1), Color.blue(c1)),
                            Color.argb((rimAlpha * 0.80f).toInt(), Color.red(c2), Color.green(c2), Color.blue(c2))
                        ),
                        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                    )
                })
            }
        }
    }

    // ================= IN-APP OMEGA-22 WIDGET STUDIO CARD (ZERO SYSTEM, ZERO COINS, ZERO EMOJIS) =================

    fun buildColorStudioCard(
        activity: Activity,
        onOpenEffectsSection: () -> Unit,
        onConfigApplied: () -> Unit
    ): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        var cfg = getWidgetColorConfig(activity)
        var selectedEffectId = getActiveEffectId(activity)
        val userName = WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity))

        val card = LinearLayout(activity).apply {
            tag = "widget_color_studio_card"
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F40B1120"), Color.parseColor("#FA04050A"))
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#88EF4444"))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply {
            text = "OMEGA-22 Widget Studio"
            setTextColor(Color.WHITE); textSize = 15.8f; setTypeface(null, Typeface.BOLD)
        })
        hCol.addView(TextView(activity).apply {
            text = "Nothing OS + 4 Palettes  |  Darkness 100%  |  All 22 Free"
            setTextColor(Color.parseColor("#94A3B8")); textSize = 10.2f
        })
        val btnResetDef = TextView(activity).apply {
            text = "NOTHING 99%"
            setTextColor(Color.WHITE); textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#33EF4444"))
                setStroke(dp(1), Color.parseColor("#AAEF4444"))
            }
            setPadding(dp(9), dp(5), dp(9), dp(5))
        }
        headRow.addView(hCol); headRow.addView(btnResetDef)
        card.addView(headRow)

        val livePreview = WidgetEffectPreviewView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(134)).apply {
                topMargin = dp(10); bottomMargin = dp(10)
            }
            previewEffectId = selectedEffectId
            previewColorConfig = cfg
            previewPlayerName = userName
            previewRankCode = "NP"
        }
        card.addView(livePreview)

        card.addView(TextView(activity).apply {
            text = "PRO WIDGET PALETTES (1-TAP)"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(2), 0, dp(5))
        })
        val palRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val palBtns = LinkedHashMap<String, TextView>()
        for (pal in PALETTES) {
            val tv = TextView(activity).apply {
                text = pal.label
                textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(7) }
            }
            palBtns[pal.id] = tv
            palRow.addView(tv)
        }
        card.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(palRow)
        })

        card.addView(TextView(activity).apply {
            text = "3D SNOW & ICICLES (OPTIONAL)"
            setTextColor(Color.parseColor("#BAE6FD")); textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(2), 0, dp(5))
        })
        val snowRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#CC050812"))
                setStroke(dp(1), Color.parseColor("#44BAE6FD"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val snowModes = listOf(
            "none" to "OFF",
            "snow_free" to "FLUFFY SNOW",
            "extra_snow_drifts" to "SNOW + ICICLES",
            "snow_white_frost" to "WHITE ICE"
        )
        val snowBtns = LinkedHashMap<String, TextView>()
        for ((mId, mLbl) in snowModes) {
            val tv = TextView(activity).apply {
                text = mLbl; textSize = 9.0f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(3), dp(8), dp(3), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            snowBtns[mId] = tv
            snowRow.addView(tv)
        }
        card.addView(snowRow)

        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#CC050812"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val btnNormal = TextView(activity).apply {
            text = "NORMAL (1 COLOUR)"; textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnGradient = TextView(activity).apply {
            text = "GRADIENT (2 COLOURS)"; textSize = 10.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeRow.addView(btnNormal); modeRow.addView(btnGradient)
        card.addView(modeRow)

        val lblC1 = TextView(activity).apply {
            text = "COLOUR 1 (${cfg.primaryHex})"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        card.addView(lblC1)
        val rowC1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        card.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(rowC1)
        })

        val lblC2 = TextView(activity).apply {
            text = "COLOUR 2 (${cfg.secondaryHex})"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        card.addView(lblC2)
        val rowC2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollC2 = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(rowC2)
        }
        card.addView(scrollC2)

        val lblOpacity = TextView(activity).apply {
            text = "Glass Darkness / Contrast: ${cfg.glassOpacityPct}%"
            setTextColor(Color.parseColor("#E2E8F0")); textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(dp(2), dp(12), 0, dp(2))
        }
        val seekOpacity = SeekBar(activity).apply { max = 55; progress = (cfg.glassOpacityPct - 45).coerceIn(0, 55) }

        val lblGlow = TextView(activity).apply {
            text = "Ambient Neon Glow: ${cfg.glowPct}%"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(dp(2), dp(6), 0, dp(2))
        }
        val seekGlow = SeekBar(activity).apply { max = 100; progress = cfg.glowPct.coerceIn(0, 100) }

        val lblRim = TextView(activity).apply {
            text = "Glass Specular Rim: ${cfg.borderOpacityPct}%"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(dp(2), dp(6), 0, dp(2))
        }
        val seekRim = SeekBar(activity).apply { max = 100; progress = cfg.borderOpacityPct.coerceIn(0, 100) }

        val lblSnowInt = TextView(activity).apply {
            text = "Snow & Icicles Strength: ${cfg.snowIntensityPct}%"
            setTextColor(Color.parseColor("#BAE6FD")); textSize = 11f; setPadding(dp(2), dp(6), 0, dp(2))
        }
        val seekSnowInt = SeekBar(activity).apply { max = 75; progress = (cfg.snowIntensityPct - 25).coerceIn(0, 75) }

        card.addView(lblOpacity); card.addView(seekOpacity)
        card.addView(lblGlow); card.addView(seekGlow)
        card.addView(lblRim); card.addView(seekRim)
        card.addView(lblSnowInt); card.addView(seekSnowInt)

        lateinit var refreshStudioUi: () -> Unit

        fun showHexPickerDialog(isSecond: Boolean) {
            val et = EditText(activity).apply {
                hint = "#EF4444"
                setText(if (isSecond) cfg.secondaryHex else cfg.primaryHex)
                inputType = InputType.TYPE_CLASS_TEXT
            }
            AlertDialog.Builder(activity)
                .setTitle(if (isSecond) "Custom Accent Colour 2 (Hex)" else "Custom Primary Colour (Hex)")
                .setView(et)
                .setPositiveButton("Set") { _, _ ->
                    val raw = et.text.toString().trim().let { if (it.startsWith("#")) it else "#$it" }
                    try {
                        Color.parseColor(raw)
                        cfg = if (isSecond) cfg.copy(useCustom = true, secondaryHex = raw.uppercase(Locale.ENGLISH))
                        else cfg.copy(useCustom = true, primaryHex = raw.uppercase(Locale.ENGLISH))
                        refreshStudioUi()
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Invalid Hex colour! Use format #EF4444", Toast.LENGTH_SHORT).show()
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
            for (pal in PALETTES) {
                val tv = palBtns[pal.id] ?: continue
                val sel = cfg.paletteId == pal.id
                val pc1 = Color.parseColor(pal.c1Hex)
                val pc2 = Color.parseColor(pal.c2Hex)
                tv.setTextColor(if (sel) contrastTextOn(pc1) else Color.parseColor("#E2E8F0"))
                tv.background = if (sel) {
                    GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(pc1, pc2)).apply { cornerRadius = dp(13).toFloat() }
                } else {
                    GradientDrawable().apply {
                        cornerRadius = dp(13).toFloat()
                        setColor(Color.parseColor("#B5060B16"))
                        setStroke(dp(1), Color.argb(120, Color.red(pc2), Color.green(pc2), Color.blue(pc2)))
                    }
                }
            }

            for ((mId, tv) in snowBtns) {
                val sel = selectedEffectId == mId
                tv.setTextColor(if (sel) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
                tv.background = if (sel) GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#BAE6FD"), Color.parseColor("#38BDF8"))
                ).apply { cornerRadius = dp(10).toFloat() } else null
            }

            btnNormal.setTextColor(if (!cfg.isGradient) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
            btnNormal.background = if (!cfg.isGradient) GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(Color.parseColor("#38BDF8")) } else null

            btnGradient.setTextColor(if (cfg.isGradient) Color.parseColor("#030917") else Color.parseColor("#CBD5E1"))
            btnGradient.background = if (cfg.isGradient) GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#818CF8"))
            ).apply { cornerRadius = dp(10).toFloat() } else null

            lblC1.text = if (cfg.isGradient) "COLOUR 1 (${cfg.primaryHex})" else "SOLID COLOUR (${cfg.primaryHex})"
            lblC2.text = "COLOUR 2 (${cfg.secondaryHex})"
            lblC2.visibility = if (cfg.isGradient) View.VISIBLE else View.GONE
            scrollC2.visibility = if (cfg.isGradient) View.VISIBLE else View.GONE

            populateSwatches(rowC1, cfg.primaryHex, isSecond = false)
            if (cfg.isGradient) populateSwatches(rowC2, cfg.secondaryHex, isSecond = true)

            lblOpacity.text = "Glass Darkness / Contrast: ${cfg.glassOpacityPct}%"
            lblGlow.text = "Ambient Neon Glow: ${cfg.glowPct}%"
            lblRim.text = "Glass Specular Rim: ${cfg.borderOpacityPct}%"
            lblSnowInt.text = "Snow & Icicles Strength: ${cfg.snowIntensityPct}%"
            val showSnowSlider = isSnowStyleEffect(selectedEffectId)
            lblSnowInt.visibility = if (showSnowSlider) View.VISIBLE else View.GONE
            seekSnowInt.visibility = if (showSnowSlider) View.VISIBLE else View.GONE

            livePreview.previewColorConfig = cfg
            livePreview.previewEffectId = selectedEffectId
        }

        for (pal in PALETTES) {
            palBtns[pal.id]?.setOnClickListener {
                cfg = cfg.copy(
                    useCustom = false,
                    isGradient = true,
                    paletteId = pal.id,
                    primaryHex = pal.c1Hex,
                    secondaryHex = pal.c2Hex
                )
                saveWidgetColorConfig(activity, cfg)
                refreshStudioUi()
                onConfigApplied()
                Toast.makeText(activity, "${pal.label} applied to all widgets!", Toast.LENGTH_SHORT).show()
            }
        }

        for ((mId, tv) in snowBtns) {
            tv.setOnClickListener {
                selectedEffectId = mId
                setActiveEffectId(activity, mId)
                refreshStudioUi()
                onConfigApplied()
            }
        }

        btnNormal.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = false); refreshStudioUi() }
        btnGradient.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = true); refreshStudioUi() }
        btnResetDef.setOnClickListener {
            cfg = WidgetColorConfig(false, true, "#F8FAFC", "#EF4444", 99, 70, 82, 90, "frosted", "nothing_os")
            selectedEffectId = "none"
            seekOpacity.progress = 54; seekGlow.progress = 70; seekRim.progress = 82; seekSnowInt.progress = 65
            saveWidgetColorConfig(activity, cfg)
            setActiveEffectId(activity, "none")
            refreshStudioUi(); onConfigApplied()
            Toast.makeText(activity, "Nothing OS (99% Dark, Snow OFF) applied!", Toast.LENGTH_SHORT).show()
        }

        seekOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(glassOpacityPct = (45 + p).coerceIn(45, 100))
                lblOpacity.text = "Glass Darkness / Contrast: ${cfg.glassOpacityPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekGlow.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(glowPct = p.coerceIn(0, 100))
                lblGlow.text = "Ambient Neon Glow: ${cfg.glowPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekRim.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(borderOpacityPct = p.coerceIn(0, 100))
                lblRim.text = "Glass Specular Rim: ${cfg.borderOpacityPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekSnowInt.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                cfg = cfg.copy(snowIntensityPct = (25 + p).coerceIn(25, 100))
                lblSnowInt.text = "Snow & Icicles Strength: ${cfg.snowIntensityPct}%"
                livePreview.previewColorConfig = cfg
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        val actionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val btnApply = TextView(activity).apply {
            text = "APPLY TO ALL WIDGETS"
            setTextColor(Color.parseColor("#04060A")); textSize = 11.2f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#F8FAFC"), Color.parseColor("#CBD5E1"))
            ).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f).apply { marginEnd = dp(8) }
            setOnClickListener {
                saveWidgetColorConfig(activity, cfg)
                setActiveEffectId(activity, selectedEffectId)
                onConfigApplied()
                Toast.makeText(activity, "OMEGA-22 Widget settings applied!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnEffects = TextView(activity).apply {
            text = "ALL FX"
            setTextColor(Color.parseColor("#FDE047")); textSize = 10.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#2AF59E0B"))
                setStroke(dp(1), Color.parseColor("#99FDE047"))
            }
            setPadding(dp(8), dp(11), dp(8), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f)
            setOnClickListener {
                showEffectsPickerDialog(activity) {
                    selectedEffectId = getActiveEffectId(activity)
                    refreshStudioUi()
                    onConfigApplied()
                }
                onOpenEffectsSection()
            }
        }
        actionRow.addView(btnApply); actionRow.addView(btnEffects)
        card.addView(actionRow)

        refreshStudioUi()
        return card
    }
}

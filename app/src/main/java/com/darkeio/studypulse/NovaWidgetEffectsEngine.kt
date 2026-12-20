package com.darkeio.studypulse

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * NovaWidgetEffectsEngine v7.0 — OMEGA-MAX Color Wheel & Per-Widget Customization Engine
 *
 * Upgrades in v7.0:
 * - Interactive 360-degree HSV Color Wheel (drag anywhere to pick exact hue + saturation + brightness + #HEX!)
 * - Centralized Per-Widget Customization Store (BG Photo, Photo Scrim 20%..92%, Editable Google Logo 5 Modes,
 *   Custom Monogram/Logo URI, 3-Mode Charging Override, Music Deck Style, Daily Routine Checklist!)
 * - Ultra-Optimized Preview View (auto-pauses when hidden, zero per-frame heavy allocations -> zero app lag!)
 * - 100% Standalone (Zero System/Coins dependency, Zero Emojis!)
 */
object NovaWidgetEffectsEngine {

    private const val PREFS_NAME = "novapulse_widget_style_v4"
    private const val META_PREFS_NAME = "novapulse_widget_meta_v7"
    private const val KEY_ACTIVE_EFFECT = "active_widget_effect_id"

    const val GOOGLE_LOGO_CLASSIC_4C = 0
    const val GOOGLE_LOGO_NOTHING_MONO = 1
    const val GOOGLE_LOGO_NEON_GRAD = 2
    const val GOOGLE_LOGO_MONOGRAM = 3
    const val GOOGLE_LOGO_CUSTOM_PHOTO = 4

    const val MUSIC_STYLE_VINYL = 0
    const val MUSIC_STYLE_RIBBON = 1
    const val MUSIC_STYLE_NOTHING = 2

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
        PalettePreset("snowy_frost", "Snowy Frost", "#F0F9FF", "#7DD3FC", "#2B5178", "#1E3B5C", "#162E4A"),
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

    data class WidgetCustomMeta(
        val bgPhotoUri: String = "",
        val scrimPct: Int = 64,              // 20..92
        val customTitle: String = "",
        val customSubtitle: String = ""
    )

    data class GoogleWidgetConfig(
        val logoMode: Int = GOOGLE_LOGO_CLASSIC_4C,
        val monogram: String = "A",
        val customLogoUri: String = "",
        val promptText: String = "",
        val bgPhotoUri: String = "",
        val scrimPct: Int = 66
    )

    data class RoutineTaskItem(
        val title: String,
        val timeTag: String,
        val done: Boolean
    )

    data class WidgetColorOverride(
        val enabled: Boolean = false,
        val useCustom: Boolean = false,
        val isGradient: Boolean = true,
        val primaryHex: String = "#F8FAFC",
        val secondaryHex: String = "#EF4444",
        val paletteId: String = "nothing_os",
        val glassOpacityPct: Int = 99,
        val glowPct: Int = 70,
        val borderOpacityPct: Int = 82
    )

    private val activeWidgetScopeTL = ThreadLocal<String?>()

    fun getActiveScopedWidgetKey(): String? = activeWidgetScopeTL.get()

    fun <T> withWidgetScope(ctx: Context, widgetKey: String?, block: () -> T): T {
        val prev = activeWidgetScopeTL.get()
        activeWidgetScopeTL.set(widgetKey)
        LiquidGlassWidgetPainter.syncWinterFlags(ctx, widgetKey)
        return try {
            block()
        } finally {
            activeWidgetScopeTL.set(prev)
            LiquidGlassWidgetPainter.syncWinterFlags(ctx, prev)
        }
    }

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

    private fun metaPrefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)

    // ================= PER-WIDGET META, GOOGLE LOGO, CHARGING & ROUTINE STORAGE =================

    fun getWidgetMeta(ctx: Context, widgetKey: String): WidgetCustomMeta {
        val p = metaPrefs(ctx)
        return WidgetCustomMeta(
            bgPhotoUri = p.getString("bg_$widgetKey", "") ?: "",
            scrimPct = p.getInt("scrim_$widgetKey", 64).coerceIn(20, 92),
            customTitle = p.getString("title_$widgetKey", "") ?: "",
            customSubtitle = p.getString("sub_$widgetKey", "") ?: ""
        )
    }

    fun saveWidgetMeta(ctx: Context, widgetKey: String, meta: WidgetCustomMeta) {
        metaPrefs(ctx).edit()
            .putString("bg_$widgetKey", meta.bgPhotoUri.trim())
            .putInt("scrim_$widgetKey", meta.scrimPct.coerceIn(20, 92))
            .putString("title_$widgetKey", meta.customTitle.trim())
            .putString("sub_$widgetKey", meta.customSubtitle.trim())
            .apply()
    }

    fun getGoogleWidgetConfig(ctx: Context): GoogleWidgetConfig {
        val p = metaPrefs(ctx)
        return GoogleWidgetConfig(
            logoMode = p.getInt("g_logo_mode", GOOGLE_LOGO_CLASSIC_4C).coerceIn(0, 4),
            monogram = p.getString("g_monogram", "A")?.takeIf { it.isNotBlank() } ?: "A",
            customLogoUri = p.getString("g_logo_uri", "") ?: "",
            promptText = p.getString("g_prompt", "") ?: "",
            bgPhotoUri = p.getString("g_bg_uri", "") ?: "",
            scrimPct = p.getInt("g_scrim", 66).coerceIn(20, 92)
        )
    }

    fun saveGoogleWidgetConfig(ctx: Context, cfg: GoogleWidgetConfig) {
        metaPrefs(ctx).edit()
            .putInt("g_logo_mode", cfg.logoMode.coerceIn(0, 4))
            .putString("g_monogram", cfg.monogram.trim().take(3).ifBlank { "A" })
            .putString("g_logo_uri", cfg.customLogoUri.trim())
            .putString("g_prompt", cfg.promptText.trim())
            .putString("g_bg_uri", cfg.bgPhotoUri.trim())
            .putInt("g_scrim", cfg.scrimPct.coerceIn(20, 92))
            .apply()
    }

    fun getChargeModeOverride(ctx: Context): String {
        return metaPrefs(ctx).getString("charge_mode_override", "auto") ?: "auto"
    }

    fun setChargeModeOverride(ctx: Context, mode: String) {
        val clean = when (mode.lowercase(Locale.ENGLISH)) {
            "low", "smart", "hyper" -> mode.lowercase(Locale.ENGLISH)
            else -> "auto"
        }
        metaPrefs(ctx).edit().putString("charge_mode_override", clean).apply()
    }

    fun getMusicDeckStyle(ctx: Context): Int {
        return metaPrefs(ctx).getInt("music_deck_style", MUSIC_STYLE_VINYL).coerceIn(0, 2)
    }

    fun setMusicDeckStyle(ctx: Context, styleIdx: Int) {
        metaPrefs(ctx).edit().putInt("music_deck_style", styleIdx.coerceIn(0, 2)).apply()
    }

    fun getRoutineTasks(ctx: Context): MutableList<RoutineTaskItem> {
        val raw = metaPrefs(ctx).getString("routine_tasks_json", "") ?: ""
        val out = mutableListOf<RoutineTaskItem>()
        if (raw.isNotBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val t = o.optString("t", "").trim()
                    if (t.isNotBlank()) {
                        out.add(RoutineTaskItem(t, o.optString("tm", ""), o.optBoolean("d", false)))
                    }
                }
            } catch (_: Throwable) {
            }
        }
        if (out.isEmpty()) {
            out.add(RoutineTaskItem("Morning Revision", "05:30", true))
            out.add(RoutineTaskItem("Physics Numericals", "19:00", false))
            out.add(RoutineTaskItem("Organic Reactions", "20:30", false))
            out.add(RoutineTaskItem("Math PYQ Set", "21:30", false))
        }
        return out
    }

    fun saveRoutineTasks(ctx: Context, list: List<RoutineTaskItem>, sync: Boolean = false) {
        val arr = JSONArray()
        list.take(6).forEach {
            arr.put(JSONObject().apply {
                put("t", it.title.trim())
                put("tm", it.timeTag.trim())
                put("d", it.done)
            })
        }
        val ed = metaPrefs(ctx).edit().putString("routine_tasks_json", arr.toString())
        if (sync) ed.commit() else ed.apply()
    }

    fun toggleRoutineTaskAt(ctx: Context, index: Int, sync: Boolean = false) {
        val list = getRoutineTasks(ctx)
        if (index in list.indices) {
            val old = list[index]
            list[index] = old.copy(done = !old.done)
            saveRoutineTasks(ctx, list, sync = sync)
        }
    }

    /**
     * Ticks the next undone task among the 4 visible rows on the 2x2 Routine Checklist widget,
     * and cleanly resets all 4 rows when all are completed. Commits synchronously so instant
     * Home Screen re-renders NEVER read stale state!
     */
    fun toggleNextVisibleRoutineTask(ctx: Context): Int {
        val list = getRoutineTasks(ctx)
        if (list.isEmpty()) return -1
        val visibleLimit = minOf(4, list.size)
        var targetIdx = -1
        for (i in 0 until visibleLimit) {
            if (!list[i].done) {
                targetIdx = i
                break
            }
        }
        if (targetIdx >= 0) {
            list[targetIdx] = list[targetIdx].copy(done = true)
            saveRoutineTasks(ctx, list, sync = true)
            return targetIdx
        } else {
            val reset = list.mapIndexed { idx, it -> if (idx < visibleLimit) it.copy(done = false) else it }
            saveRoutineTasks(ctx, reset, sync = true)
            return -1
        }
    }

    // ================= PER-WIDGET INDEPENDENT CUSTOM COLOR STORE =================

    fun getWidgetColorOverride(ctx: Context, widgetKey: String?): WidgetColorOverride {
        if (widgetKey.isNullOrBlank()) return WidgetColorOverride(enabled = false)
        val raw = metaPrefs(ctx).getString("wcol_$widgetKey", null) ?: return WidgetColorOverride(enabled = false)
        return try {
            val o = JSONObject(raw)
            WidgetColorOverride(
                enabled = o.optBoolean("en", false),
                useCustom = o.optBoolean("uc", false),
                isGradient = o.optBoolean("gr", true),
                primaryHex = o.optString("c1", "#F8FAFC"),
                secondaryHex = o.optString("c2", "#EF4444"),
                paletteId = o.optString("pal", "nothing_os"),
                glassOpacityPct = o.optInt("op", 99).coerceIn(45, 100),
                glowPct = o.optInt("gl", 70).coerceIn(0, 100),
                borderOpacityPct = o.optInt("bd", 82).coerceIn(0, 100)
            )
        } catch (_: Throwable) {
            WidgetColorOverride(enabled = false)
        }
    }

    fun hasCustomWidgetColor(ctx: Context, widgetKey: String?): Boolean {
        return getWidgetColorOverride(ctx, widgetKey).enabled
    }

    fun saveWidgetColorOverride(ctx: Context, widgetKey: String, ov: WidgetColorOverride) {
        if (widgetKey.isBlank()) return
        val json = JSONObject().apply {
            put("en", ov.enabled)
            put("uc", ov.useCustom)
            put("gr", ov.isGradient)
            put("c1", ov.primaryHex)
            put("c2", ov.secondaryHex)
            put("pal", ov.paletteId)
            put("op", ov.glassOpacityPct.coerceIn(45, 100))
            put("gl", ov.glowPct.coerceIn(0, 100))
            put("bd", ov.borderOpacityPct.coerceIn(0, 100))
        }.toString()
        metaPrefs(ctx).edit()
            .putString("wcol_$widgetKey", json)
            .putLong("wcol_ver", System.currentTimeMillis())
            .apply()
    }

    fun clearWidgetColorOverride(ctx: Context, widgetKey: String) {
        if (widgetKey.isBlank()) return
        metaPrefs(ctx).edit()
            .remove("wcol_$widgetKey")
            .putLong("wcol_ver", System.currentTimeMillis())
            .apply()
    }

    fun getPerWidgetColorVersion(ctx: Context): Long =
        metaPrefs(ctx).getLong("wcol_ver", 0L)

    fun getWidgetColorPreviewDot(ctx: Context, widgetKey: String): Int? {
        val ov = getWidgetColorOverride(ctx, widgetKey)
        if (!ov.enabled) return null
        val pal = getPaletteById(ov.paletteId)
        return if (ov.useCustom) parseColorSafe(ov.primaryHex, Color.parseColor("#38BDF8"))
        else parseColorSafe(pal.c2Hex, Color.parseColor("#EF4444"))
    }

    fun getActiveEffectId(ctx: Context): String {
        return prefs(ctx).getString(KEY_ACTIVE_EFFECT, "none") ?: "none"
    }

    fun setActiveEffectId(ctx: Context, effectId: String) {
        val clean = effectId.ifBlank { "none" }
        prefs(ctx).edit().putString(KEY_ACTIVE_EFFECT, clean).apply()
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

    fun colorToHex(color: Int): String {
        return String.format(Locale.ENGLISH, "#%02X%02X%02X", Color.red(color), Color.green(color), Color.blue(color))
    }

    fun contrastTextOn(bgColor: Int): Int {
        val lum = (0.299 * Color.red(bgColor) + 0.587 * Color.green(bgColor) + 0.114 * Color.blue(bgColor)) / 255.0
        return if (lum > 0.60) Color.parseColor("#04060A") else Color.WHITE
    }

    fun getPaletteById(id: String?): PalettePreset {
        return PALETTES.firstOrNull { it.id == id } ?: PALETTES.first()
    }

    fun getGlobalWidgetColorConfig(ctx: Context): WidgetColorConfig {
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

    fun getWidgetColorConfig(ctx: Context, explicitWidgetKey: String? = null): WidgetColorConfig {
        val base = getGlobalWidgetColorConfig(ctx)
        val scopeKey = explicitWidgetKey ?: activeWidgetScopeTL.get()
        if (scopeKey.isNullOrBlank()) return base
        val ov = getWidgetColorOverride(ctx, scopeKey)
        if (!ov.enabled) return base
        val pal = getPaletteById(ov.paletteId)
        return base.copy(
            useCustom = ov.useCustom,
            isGradient = ov.isGradient,
            primaryHex = if (ov.useCustom) ov.primaryHex else pal.c1Hex,
            secondaryHex = if (ov.useCustom) ov.secondaryHex else pal.c2Hex,
            glassOpacityPct = ov.glassOpacityPct.coerceIn(45, 100),
            glowPct = ov.glowPct.coerceIn(0, 100),
            borderOpacityPct = ov.borderOpacityPct.coerceIn(0, 100),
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

    fun isSnowyFrostConfig(cfg: WidgetColorConfig): Boolean =
        cfg.paletteId == "snowy_frost" && !cfg.useCustom

    /**
     * Draws a pure crystalline Frosted-Snow Glass aesthetic inside ANY widget card:
     * ZERO snowflakes, ZERO snowdrifts, ZERO icicles — only misty frosted winter glass,
     * crystalline specular refraction sheen, soft snow-white edge frost & inner ice hairline!
     */
    fun drawSnowyFrostFinish(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        customClipPath: Path? = null,
        hasWatermark: Boolean = false
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w < 60f || h < 60f) return
        val m = minOf(w, h)
        val isCircle = customClipPath != null && radius >= m * 0.45f

        // 1. Translucent snowy-white frosted top mist veil (like cold frosted window glass)
        canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(
                    Color.argb(96, 240, 249, 255),
                    Color.argb(26, 186, 230, 253),
                    Color.argb(14, 14, 42, 71),
                    Color.argb(58, 224, 242, 254)
                ),
                floatArrayOf(0f, 0.28f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        // 2. Crisp diagonal frosted-crystal glass sheen beam
        if (!isCircle) {
            val sheen = Path().apply {
                moveTo(rect.left + w * 0.14f, rect.top)
                lineTo(rect.left + w * 0.42f, rect.top)
                lineTo(rect.left + w * 0.18f, rect.bottom)
                lineTo(rect.left - w * 0.04f, rect.bottom)
                close()
            }
            canvas.drawPath(sheen, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = LinearGradient(
                    rect.left, rect.top, rect.left + w * 0.45f, rect.bottom,
                    Color.argb(36, 255, 255, 255),
                    Color.argb(8, 186, 230, 253),
                    Shader.TileMode.CLAMP
                )
            })
        }

        // 3. Soft frosty white-ice corner mist blooms
        val bloomR = maxOf(w, h) * 0.42f
        canvas.drawCircle(rect.left + w * 0.12f, rect.top + h * 0.14f, bloomR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                rect.left + w * 0.12f, rect.top + h * 0.14f, bloomR,
                Color.argb(68, 240, 249, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })
        canvas.drawCircle(rect.right - w * 0.10f, rect.bottom - h * 0.12f, bloomR * 0.85f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = RadialGradient(
                rect.right - w * 0.10f, rect.bottom - h * 0.12f, bloomR * 0.85f,
                Color.argb(54, 125, 211, 252),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // 4. Delicate frosted-ice inner hairline bevel (cleanly above watermark)
        val strokeW = (m * 0.0032f).coerceIn(1.2f, 2.0f)
        if (isCircle) {
            val inR = (m / 2f) - (m * 0.032f).coerceIn(6f, 15f)
            if (inR > 20f) {
                canvas.drawCircle(rect.centerX(), rect.centerY(), inR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = strokeW
                    this.color = Color.argb(125, 240, 249, 255)
                })
            }
        } else if (customClipPath == null && w >= 120f && h >= 100f) {
            val ins = (m * 0.034f).coerceIn(6f, 18f)
            val botIns = if (hasWatermark) (m * 0.060f).coerceIn(14f, 32f) else ins
            val innerR = RectF(rect.left + ins, rect.top + ins, rect.right - ins, rect.bottom - botIns)
            if (innerR.width() > 40f && innerR.height() > 40f) {
                val rIn = (radius - ins * 0.6f).coerceAtLeast(8f)
                canvas.drawRoundRect(innerR, rIn, rIn, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    this.strokeWidth = strokeW
                    this.shader = LinearGradient(
                        innerR.left, innerR.top, innerR.right, innerR.bottom,
                        intArrayOf(Color.argb(165, 255, 255, 255), Color.argb(75, 186, 230, 253), Color.argb(135, 240, 249, 255)),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
            }
        }
    }

    fun drawSnowyFrostOuterRim(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        strokeW: Float,
        customClipPath: Path? = null
    ) {
        val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = strokeW.coerceIn(2.0f, 3.8f)
            this.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#BAE6FD"),
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#F0F9FF")
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        if (customClipPath != null) {
            canvas.drawPath(customClipPath, rimP)
        } else {
            canvas.drawRoundRect(rect, radius, radius, rimP)
        }
    }

    fun applyGlassAlpha(color: Int, opacityPct: Int): Int {
        val a = ((opacityPct.coerceIn(30, 100) * 255) / 100).coerceIn(76, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    // ================= INTERACTIVE 360-DEGREE HSV COLOR WHEEL VIEW =================

    class ColorWheelView(context: Context) : View(context) {
        var onColorChanged: ((Int) -> Unit)? = null

        private val hsv = floatArrayOf(0f, 0.85f, 1f)
        private val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val darkMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(120, 255, 255, 255)
        }
        private val knobFill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val knobOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.WHITE
        }
        private val knobInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#AA000000")
        }

        private var cx = 0f
        private var cy = 0f
        private var radius = 0f

        fun setColor(color: Int) {
            Color.colorToHSV(color, hsv)
            invalidate()
        }

        fun setValueBrightness(v: Float) {
            hsv[2] = v.coerceIn(0.08f, 1f)
            invalidate()
            onColorChanged?.invoke(getCurrentColor())
        }

        fun getValueBrightness(): Float = hsv[2]

        fun getCurrentColor(): Int = Color.HSVToColor(hsv)

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            cx = w / 2f
            cy = h / 2f
            radius = (min(w, h) / 2f - 18f).coerceAtLeast(24f)

            val hueColors = intArrayOf(
                Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                Color.BLUE, Color.MAGENTA, Color.RED
            )
            val sweep = SweepGradient(cx, cy, hueColors, null)
            val satRadial = RadialGradient(
                cx, cy, radius,
                Color.WHITE, Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
            wheelPaint.shader = ComposeShader(sweep, satRadial, PorterDuff.Mode.SRC_OVER)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (radius <= 0f) return

            canvas.drawCircle(cx, cy, radius, wheelPaint)
            val darkAlpha = ((1f - hsv[2]) * 230f).toInt().coerceIn(0, 230)
            if (darkAlpha > 2) {
                darkMaskPaint.color = Color.argb(darkAlpha, 0, 0, 0)
                canvas.drawCircle(cx, cy, radius, darkMaskPaint)
            }
            canvas.drawCircle(cx, cy, radius, rimPaint)

            val angRad = Math.toRadians(hsv[0].toDouble())
            val dist = hsv[1].coerceIn(0f, 1f) * radius
            val kx = cx + (cos(angRad) * dist).toFloat()
            val ky = cy + (sin(angRad) * dist).toFloat()

            knobFill.color = getCurrentColor()
            canvas.drawCircle(kx, ky, 16f, knobFill)
            canvas.drawCircle(kx, ky, 16f, knobOuter)
            canvas.drawCircle(kx, ky, 19f, knobInner)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val dx = event.x - cx
                    val dy = event.y - cy
                    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    if (deg < 0f) deg += 360f
                    val sat = (hypot(dx, dy) / radius.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    hsv[0] = deg
                    hsv[1] = sat
                    invalidate()
                    onColorChanged?.invoke(getCurrentColor())
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    /**
     * Opens the Interactive 360-degree Color Wheel + Brightness Slider + Live #HEX Picker Dialog!
     */
    fun showColorWheelPickerDialog(
        activity: Activity,
        title: String,
        initialHex: String,
        onPicked: (String) -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()

        var pickedColor = parseColorSafe(initialHex, Color.parseColor("#EF4444"))

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#080D18"))
            setPadding(px(18), px(14), px(18), px(10))
        }

        val previewRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = px(12)
            }
        }
        val swatchBox = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(46), px(46)).apply { marginEnd = px(12) }
            background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat()
                setColor(pickedColor)
                setStroke(px(2), Color.WHITE)
            }
        }
        val etHex = EditText(activity).apply {
            setText(colorToHex(pickedColor))
            hint = "#EF4444"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            background = GradientDrawable().apply {
                cornerRadius = px(12).toFloat()
                setColor(Color.parseColor("#141E32"))
                setStroke(px(1), Color.parseColor("#4438BDF8"))
            }
            setPadding(px(12), px(10), px(12), px(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        previewRow.addView(swatchBox)
        previewRow.addView(etHex)
        root.addView(previewRow)

        val wheel = ColorWheelView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(px(236), px(236)).apply {
                topMargin = px(2); bottomMargin = px(10)
            }
            setColor(pickedColor)
        }
        root.addView(wheel)

        val lblVal = TextView(activity).apply {
            text = "Brightness: ${(wheel.getValueBrightness() * 100).toInt()}%"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val sbVal = SeekBar(activity).apply {
            max = 92
            progress = ((wheel.getValueBrightness() - 0.08f) * 100f).toInt().coerceIn(0, 92)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = px(4); bottomMargin = px(6)
            }
        }
        root.addView(lblVal)
        root.addView(sbVal)

        fun updateVisuals(col: Int) {
            pickedColor = col
            swatchBox.background = GradientDrawable().apply {
                cornerRadius = px(14).toFloat()
                setColor(col)
                setStroke(px(2), Color.WHITE)
            }
            val hx = colorToHex(col)
            if (etHex.text.toString() != hx) {
                etHex.setText(hx)
                etHex.setSelection(hx.length)
            }
        }

        wheel.onColorChanged = { col -> updateVisuals(col) }
        sbVal.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                val v = (0.08f + p / 100f).coerceIn(0.08f, 1f)
                lblVal.text = "Brightness: ${(v * 100).toInt()}%"
                if (fromUser) wheel.setValueBrightness(v)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(root)
            .setPositiveButton("Use Colour") { _, _ ->
                val typed = etHex.text.toString().trim()
                val finalCol = parseColorSafe(typed, pickedColor)
                onPicked(colorToHex(finalCol))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ================= FREE EFFECTS PICKER DIALOG =================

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

    // ================= REAL VISUAL PARTICLE EFFECT RENDERERS =================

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
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, capDepth * 0.88f)
            cubicTo(w * 0.82f, capDepth * 1.60f, w * 0.64f, capDepth * 0.42f, w * 0.44f, capDepth * 1.44f)
            cubicTo(w * 0.25f, capDepth * 1.85f, w * 0.11f, capDepth * 0.60f, 0f, capDepth * 1.12f); close()
        }

        c.save(); c.translate(0f, 3.2f)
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
                floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
            )
        })

        val icPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, capDepth * 2.8f,
                Color.argb((242 * mult).toInt().coerceIn(100, 250), 250, 253, 255),
                Color.argb((110 * mult).toInt().coerceIn(38, 140), 125, 211, 252), Shader.TileMode.CLAMP
            )
        }
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((220 * mult).toInt().coerceIn(80, 235), 255, 255, 255)
            strokeWidth = 1.6f; strokeCap = Paint.Cap.ROUND
        }
        val icicleXs = if (heavy) {
            if (isSlim) floatArrayOf(0.09f, 0.25f, 0.44f, 0.66f, 0.87f)
            else floatArrayOf(0.08f, 0.21f, 0.36f, 0.54f, 0.73f, 0.89f)
        } else floatArrayOf(0.16f, 0.56f, 0.85f)
        icicleXs.forEachIndexed { idx, frac ->
            val ix = w * frac
            val iw = (capDepth * (if (heavy) 0.27f else 0.19f)).coerceIn(3.4f, 8.6f)
            val ih = capDepth * (if (heavy) (if (idx % 2 == 0) 1.52f else 1.05f) else 0.84f)
            val topY = capDepth * 0.76f
            val ic = Path().apply { moveTo(ix - iw, topY); lineTo(ix + iw, topY); lineTo(ix, topY + ih); close() }
            c.drawPath(ic, icPaint)
            c.drawLine(ix - iw * 0.26f, topY + 2f, ix - 0.4f, topY + ih * 0.75f, glintPaint)
        }

        val flakeR = (minOf(w, h) * (if (isSlim) 0.086f else if (heavy) 0.058f else 0.048f)).coerceIn(9f, 26f)
        val flakes = arrayOf(
            floatArrayOf(0.92f, 0.22f, 1.06f, 215f), floatArrayOf(0.07f, 0.24f, 0.84f, 190f),
            floatArrayOf(0.91f, 0.82f, 0.78f, 175f), floatArrayOf(0.09f, 0.84f, 0.74f, 165f),
            floatArrayOf(0.49f, 0.14f, 0.68f, 155f), floatArrayOf(0.75f, 0.86f, 0.64f, 150f)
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
            floatArrayOf(0.15f, 0.18f, 3.0f, 190f), floatArrayOf(0.34f, 0.12f, 2.5f, 165f),
            floatArrayOf(0.62f, 0.15f, 2.9f, 175f), floatArrayOf(0.84f, 0.34f, 2.8f, 155f),
            floatArrayOf(0.06f, 0.62f, 2.6f, 145f), floatArrayOf(0.66f, 0.88f, 3.0f, 155f),
            floatArrayOf(0.24f, 0.82f, 2.5f, 145f), floatArrayOf(0.94f, 0.64f, 2.7f, 160f)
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

    private fun drawSakuraPetal(c: Canvas, cx: Float, cy: Float, size: Float, rotDeg: Float, alpha: Int) {
        c.save(); c.translate(cx, cy); c.rotate(rotDeg)
        val p = Path().apply {
            moveTo(0f, -size)
            cubicTo(size * 0.92f, -size * 0.55f, size * 0.78f, size * 0.62f, 0f, size)
            cubicTo(-size * 0.78f, size * 0.62f, -size * 0.92f, -size * 0.55f, 0f, -size); close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, -size, 0f, size, Color.argb(alpha.coerceIn(40, 255), 255, 232, 244), Color.argb(alpha.coerceIn(40, 255), 244, 114, 182), Shader.TileMode.CLAMP)
        }
        c.drawPath(p, fill); c.restore()
    }

    private fun drawSakuraBlossom(c: Canvas, cx: Float, cy: Float, radius: Float, rotOffset: Float, alpha: Int) {
        for (i in 0 until 5) {
            val ang = rotOffset + i * 72f; val rad = Math.toRadians(ang.toDouble())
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

    // ================= ULTRA-OPTIMIZED LIVE PREVIEW VIEW (ZERO APP LAG!) =================

    class WidgetEffectPreviewView(context: Context) : View(context) {
        var previewEffectId: String = "none"
            set(value) {
                field = value
                syncAnimatorState()
                invalidate()
            }
        var previewColorConfig: WidgetColorConfig = getWidgetColorConfig(context)
            set(value) { field = value; invalidate() }
        var previewPlayerName: String = "NovaPulse"
        var previewRankCode: String = "NP"

        private var animPhase: Float = 0f
        private var animator: ValueAnimator? = null
        private var lastFrameMs: Long = 0L

        private fun syncAnimatorState() {
            val needsAnim = isAttachedToWindow && isShown && previewEffectId != "none" && previewEffectId.isNotBlank()
            if (needsAnim) {
                if (animator == null) {
                    animator = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 6000L
                        repeatCount = ValueAnimator.INFINITE
                        interpolator = LinearInterpolator()
                        addUpdateListener {
                            val now = System.currentTimeMillis()
                            if (now - lastFrameMs >= 42L) { // Smooth ~24fps cap -> ultra low CPU/GPU usage!
                                lastFrameMs = now
                                animPhase = it.animatedValue as Float
                                invalidate()
                            }
                        }
                        start()
                    }
                }
            } else {
                animator?.cancel()
                animator = null
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            syncAnimatorState()
        }

        override fun onVisibilityChanged(changedView: View, visibility: Int) {
            super.onVisibilityChanged(changedView, visibility)
            syncAnimatorState()
        }

        override fun onDetachedFromWindow() {
            animator?.cancel(); animator = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val d = resources.displayMetrics.density

            val isWhite = previewEffectId == "snow_white_frost"
            val proGoldPrev = NovaPremiumSystem.isProGoldActive(context) && !isWhite
            val snowyFrostPrev = !proGoldPrev && !isWhite && isSnowyFrostConfig(previewColorConfig)
            val pal = getPaletteById(previewColorConfig.paletteId)
            val c1 = if (proGoldPrev) NovaPremiumSystem.GOLD_ACCENT_SOFT
            else if (previewColorConfig.useCustom) parseColorSafe(previewColorConfig.primaryHex, parseColorSafe(pal.c1Hex, Color.WHITE))
            else parseColorSafe(pal.c1Hex, Color.WHITE)
            val c2 = if (proGoldPrev) NovaPremiumSystem.GOLD_MID
            else if (previewColorConfig.useCustom) {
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
            else if (proGoldPrev) applyGlassAlpha(Color.parseColor("#181308"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(parseColorSafe(pal.bgTopHex, Color.parseColor("#0C0C0F")), previewColorConfig.glassOpacityPct)
            val bgBot = if (isWhite) applyGlassAlpha(Color.parseColor("#DCEEFF"), previewColorConfig.glassOpacityPct)
            else if (proGoldPrev) applyGlassAlpha(Color.parseColor("#0A0804"), previewColorConfig.glassOpacityPct)
            else applyGlassAlpha(parseColorSafe(pal.bgBotHex, Color.parseColor("#050507")), previewColorConfig.glassOpacityPct)

            canvas.drawPath(clipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgTop, bgBot, Shader.TileMode.CLAMP)
            })

            canvas.save(); canvas.clipPath(clipPath)
            if (proGoldPrev) {
                NovaPremiumSystem.drawProGoldInnerFinish(canvas, rect, corner, null, hasWatermark = false)
            } else if (snowyFrostPrev) {
                drawSnowyFrostFinish(canvas, rect, corner, null, hasWatermark = false)
            }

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
            canvas.drawText("${if (proGoldPrev) "PRO VIP GOLD" else pal.label}  |  ${previewColorConfig.glassOpacityPct}% Dark", textX, rect.top + h * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (proGoldPrev) Color.parseColor("#FDE68A") else fgSub; textSize = 10f * d })
            val barRect = RectF(textX, rect.top + h * 0.79f, rect.right - 16f * d, rect.top + h * 0.79f + 5.5f * d)
            canvas.drawRoundRect(barRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 148, 163, 184) })
            val fillRect = RectF(barRect.left, barRect.top, barRect.left + barRect.width() * 0.72f, barRect.bottom)
            canvas.drawRoundRect(fillRect, 3f * d, 3f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(fillRect.left, fillRect.top, fillRect.right, fillRect.top, c1, c2, Shader.TileMode.CLAMP) })

            drawWidgetEffectOverlay(canvas, w, h, previewEffectId, isWhiteBg = isWhite, animPhase = animPhase, intensityPct = previewColorConfig.snowIntensityPct)
            canvas.restore()

            if (proGoldPrev) {
                NovaPremiumSystem.drawProGoldOuterRim(canvas, rect, corner, 2.2f * d, null)
            } else if (snowyFrostPrev) {
                drawSnowyFrostOuterRim(canvas, rect, corner, 2.1f * d, null)
            } else {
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
    }

    // ================= REDESIGNED IN-APP OMEGA-MAX STUDIO CARD WITH INTERACTIVE COLOR WHEEL =================

    fun buildColorStudioCard(
        activity: Activity,
        onOpenEffectsSection: () -> Unit,
        onConfigApplied: () -> Unit,
        quickActionsBar: View? = null
    ): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        var cfg = getGlobalWidgetColorConfig(activity)
        var selectedEffectId = getActiveEffectId(activity)
        val userName = WidgetRefreshHelper.resolveFullUserName(activity, PrefsManager(activity))

        val card = LinearLayout(activity).apply {
            tag = "widget_color_studio_card"
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F4141926"), Color.parseColor("#F80A0D15"))
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(15), dp(14), dp(15), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val headRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hCol.addView(TextView(activity).apply {
            text = "Widget Studio"
            setTextColor(Color.WHITE); textSize = 16.5f; setTypeface(null, Typeface.BOLD)
        })
        hCol.addView(TextView(activity).apply {
            text = "36 Widgets  •  Global Theme & Per-Widget Color"
            setTextColor(Color.parseColor("#8B95AC")); textSize = 10.5f
        })
        val btnResetDef = TextView(activity).apply {
            text = "Reset"
            setTextColor(Color.parseColor("#CBD5E1")); textSize = 10.2f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#28FFFFFF"))
            }
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }
        headRow.addView(hCol); headRow.addView(btnResetDef)
        card.addView(headRow)

        val livePreview = WidgetEffectPreviewView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(122)).apply {
                topMargin = dp(10); bottomMargin = dp(10)
            }
            previewEffectId = selectedEffectId
            previewColorConfig = cfg
            previewPlayerName = userName
            previewRankCode = "NP"
        }
        card.addView(livePreview)

        // Integrated Quick Pills Row (Watermark / VIP Gold / VIP Plan — seamless inside Studio Card!)
        if (quickActionsBar != null) {
            card.addView(quickActionsBar)
        }

        // PRO PALETTES
        card.addView(TextView(activity).apply {
            text = "PALETTES"
            setTextColor(Color.parseColor("#8B95AC")); textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(2), dp(2), 0, dp(6))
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

        // COLLAPSIBLE ADVANCED CUSTOMIZE PANEL (Keeps Widgets Tab ultra-clean & fast!)
        var advExpanded = false
        val btnToggleAdv = TextView(activity).apply {
            text = "Color Wheel, Darkness & Snow FX  ▾"
            setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.4f
            setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#16FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        card.addView(btnToggleAdv)

        val advPanel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
        }
        card.addView(advPanel)

        btnToggleAdv.setOnClickListener {
            advExpanded = !advExpanded
            advPanel.visibility = if (advExpanded) View.VISIBLE else View.GONE
            btnToggleAdv.text = if (advExpanded) "Color Wheel, Darkness & Snow FX  ▴" else "Color Wheel, Darkness & Snow FX  ▾"
        }

        // SNOW & ICICLES BAR
        advPanel.addView(TextView(activity).apply {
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
        val snowModes = listOf("none" to "OFF", "snow_free" to "FLUFFY SNOW", "extra_snow_drifts" to "SNOW + ICICLES", "snow_white_frost" to "WHITE ICE")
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
        advPanel.addView(snowRow)

        // COLOR MODE ROW + DEDICATED COLOR WHEEL LAUNCH BUTTONS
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
        advPanel.addView(modeRow)

        val lblC1 = TextView(activity).apply {
            text = "COLOUR 1 (${cfg.primaryHex})"
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        advPanel.addView(lblC1)
        val rowC1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        advPanel.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(rowC1)
        })

        val lblC2 = TextView(activity).apply {
            text = "COLOUR 2 (${cfg.secondaryHex})"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), dp(10), 0, dp(5))
        }
        advPanel.addView(lblC2)
        val rowC2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollC2 = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; addView(rowC2)
        }
        advPanel.addView(scrollC2)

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

        advPanel.addView(lblOpacity); advPanel.addView(seekOpacity)
        advPanel.addView(lblGlow); advPanel.addView(seekGlow)
        advPanel.addView(lblRim); advPanel.addView(seekRim)
        advPanel.addView(lblSnowInt); advPanel.addView(seekSnowInt)

        lateinit var refreshStudioUi: () -> Unit

        fun populateSwatches(container: LinearLayout, selectedHex: String, isSecond: Boolean) {
            container.removeAllViews()
            // FIRST BUTTON: Full 360-degree Interactive Color Wheel Picker!
            container.addView(TextView(activity).apply {
                text = "WHEEL"
                setTextColor(Color.WHITE); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(34)).apply { marginEnd = dp(8) }
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#FACC15"), Color.parseColor("#22C55E"), Color.parseColor("#38BDF8"), Color.parseColor("#A855F7"))
                ).apply {
                    cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), Color.WHITE)
                }
                setOnClickListener {
                    showColorWheelPickerDialog(
                        activity,
                        if (isSecond) "Pick Accent Colour 2 (Color Wheel)" else "Pick Primary Colour 1 (Color Wheel)",
                        selectedHex
                    ) { chosenHex ->
                        cfg = if (isSecond) cfg.copy(useCustom = true, secondaryHex = chosenHex)
                        else cfg.copy(useCustom = true, primaryHex = chosenHex)
                        refreshStudioUi()
                    }
                }
            })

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
        }

        refreshStudioUi = {
            for (pal in PALETTES) {
                val tv = palBtns[pal.id] ?: continue
                val sel = cfg.paletteId == pal.id && !cfg.useCustom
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

            lblC1.text = if (cfg.isGradient) "COLOUR 1 (${cfg.primaryHex}) — TAP WHEEL FOR ANY COLOUR" else "SOLID COLOUR (${cfg.primaryHex})"
            lblC2.text = "COLOUR 2 (${cfg.secondaryHex}) — TAP WHEEL FOR ANY COLOUR"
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

        fun ensureStudioCustomization(featureName: String): Boolean {
            if (NovaPremiumSystem.canCustomizeWidgets(activity)) return true
            NovaPremiumSystem.showUpgradePromptDialog(
                activity = activity,
                featureTitle = featureName,
                reason = "Color Studio palettes, 360° Color Wheel, Glass sliders & Visual FX are protected by Customization Lock. Upgrade to Basic (₹49/mo) or Pro (₹99/mo) to unlock full styling!",
                recommendedTier = NovaPremiumSystem.TIER_BASIC
            ) {
                NovaPremiumSystem.openPremiumPlansDialog(activity) { onConfigApplied() }
            }
            return false
        }

        for (pal in PALETTES) {
            palBtns[pal.id]?.setOnClickListener {
                if (!ensureStudioCustomization("Pro Color Palettes (${pal.label})")) return@setOnClickListener
                if (NovaPremiumSystem.isProGoldEditionEnabled(activity)) {
                    NovaPremiumSystem.setProGoldEditionEnabled(activity, false)
                }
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
                if (mId != "none" && !ensureStudioCustomization("Widget Visual FX")) return@setOnClickListener
                selectedEffectId = mId
                setActiveEffectId(activity, mId)
                refreshStudioUi()
                onConfigApplied()
            }
        }

        btnNormal.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = false); refreshStudioUi() }
        btnGradient.setOnClickListener { cfg = cfg.copy(useCustom = true, isGradient = true); refreshStudioUi() }
        btnResetDef.setOnClickListener {
            if (NovaPremiumSystem.isProGoldEditionEnabled(activity)) {
                NovaPremiumSystem.setProGoldEditionEnabled(activity, false)
            }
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
        val canCust = NovaPremiumSystem.canCustomizeWidgets(activity)
        val btnApply = TextView(activity).apply {
            text = if (canCust) "Apply to All 36" else "Unlock Studio"
            setTextColor(Color.parseColor("#090D16")); textSize = 12f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (canCust) intArrayOf(Color.parseColor("#F8FAFC"), Color.parseColor("#E0F2FE"))
                else intArrayOf(Color.parseColor("#BAE6FD"), Color.parseColor("#FDE68A"))
            ).apply { cornerRadius = dp(15).toFloat() }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f).apply { marginEnd = dp(8) }
            setOnClickListener {
                if (!ensureStudioCustomization("360° Color Studio & Custom Glass")) return@setOnClickListener
                if (NovaPremiumSystem.isProGoldEditionEnabled(activity)) {
                    NovaPremiumSystem.setProGoldEditionEnabled(activity, false)
                }
                saveWidgetColorConfig(activity, cfg)
                setActiveEffectId(activity, selectedEffectId)
                onConfigApplied()
                Toast.makeText(activity, "Widget Studio theme applied!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnEffects = TextView(activity).apply {
            text = if (canCust) "FX Library" else "FX Locked"
            setTextColor(Color.parseColor("#E2E8F0")); textSize = 11.4f; setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(10), dp(11), dp(10), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.75f)
            setOnClickListener {
                if (!ensureStudioCustomization("All Visual FX Library")) return@setOnClickListener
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

    // ================= PER-WIDGET CUSTOM COLOR STUDIO DIALOG (ANY WIDGET, INDEPENDENT COLOR!) =================

    fun showPerWidgetColorDialog(
        activity: Activity,
        widgetKey: String,
        widgetTitle: String,
        onSaved: () -> Unit
    ) {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val globalCfg = getGlobalWidgetColorConfig(activity)
        val existing = getWidgetColorOverride(activity, widgetKey)
        var ov = if (existing.enabled) existing else WidgetColorOverride(
            enabled = true,
            useCustom = globalCfg.useCustom,
            isGradient = globalCfg.isGradient,
            primaryHex = globalCfg.primaryHex,
            secondaryHex = globalCfg.secondaryHex,
            paletteId = globalCfg.paletteId,
            glassOpacityPct = globalCfg.glassOpacityPct,
            glowPct = globalCfg.glowPct,
            borderOpacityPct = globalCfg.borderOpacityPct
        )

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0F19"))
            setPadding(dp(16), dp(14), dp(16), dp(10))
        }

        val livePrev = WidgetEffectPreviewView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(112)).apply { bottomMargin = dp(12) }
            previewEffectId = getActiveEffectId(activity)
            previewPlayerName = widgetTitle.take(20)
            previewRankCode = "CLR"
        }
        root.addView(livePrev)

        root.addView(TextView(activity).apply {
            text = "QUICK PALETTES (THIS WIDGET ONLY)"
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(6))
        })

        val palRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val palBtns = LinkedHashMap<String, TextView>()
        for (pal in PALETTES) {
            val tv = TextView(activity).apply {
                text = pal.label; textSize = 10f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
            }
            palBtns[pal.id] = tv
            palRow.addView(tv)
        }
        root.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            addView(palRow)
        })

        val modeRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#141926")); setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val btnSolid = TextView(activity).apply {
            text = "1 COLOUR"; textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnGrad = TextView(activity).apply {
            text = "2-COLOUR GRADIENT"; textSize = 10f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
            setPadding(dp(8), dp(7), dp(8), dp(7)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeRow.addView(btnSolid); modeRow.addView(btnGrad)
        root.addView(modeRow)

        val lblC1 = TextView(activity).apply {
            setTextColor(Color.parseColor("#7DD3FC")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(5))
        }
        val rowC1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(lblC1)
        root.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(rowC1)
        })

        val lblC2 = TextView(activity).apply {
            setTextColor(Color.parseColor("#FDE047")); textSize = 9.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(2), 0, 0, dp(5))
        }
        val rowC2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val scrollC2 = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
            addView(rowC2)
        }
        root.addView(lblC2); root.addView(scrollC2)

        val lblDark = TextView(activity).apply { text = "Card Darkness: ${ov.glassOpacityPct}%"; setTextColor(Color.WHITE); textSize = 11f }
        val sbDark = SeekBar(activity).apply { max = 55; progress = (ov.glassOpacityPct - 45).coerceIn(0, 55) }
        val lblGlow = TextView(activity).apply { text = "Glow: ${ov.glowPct}%"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(0, dp(4), 0, 0) }
        val sbGlow = SeekBar(activity).apply { max = 100; progress = ov.glowPct.coerceIn(0, 100) }
        val lblRim = TextView(activity).apply { text = "Border Rim: ${ov.borderOpacityPct}%"; setTextColor(Color.parseColor("#CBD5E1")); textSize = 11f; setPadding(0, dp(4), 0, 0) }
        val sbRim = SeekBar(activity).apply { max = 100; progress = ov.borderOpacityPct.coerceIn(0, 100) }
        root.addView(lblDark); root.addView(sbDark); root.addView(lblGlow); root.addView(sbGlow); root.addView(lblRim); root.addView(sbRim)

        lateinit var syncDialogUi: () -> Unit

        fun fillRow(box: LinearLayout, selHex: String, isSecond: Boolean) {
            box.removeAllViews()
            box.addView(TextView(activity).apply {
                text = "WHEEL"; setTextColor(Color.WHITE); textSize = 9.2f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(32)).apply { marginEnd = dp(7) }
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#EF4444"), Color.parseColor("#FACC15"), Color.parseColor("#22C55E"), Color.parseColor("#38BDF8"), Color.parseColor("#A855F7"))
                ).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.WHITE) }
                setOnClickListener {
                    showColorWheelPickerDialog(activity, if (isSecond) "Pick Accent 2" else "Pick Colour 1", selHex) { hex ->
                        ov = if (isSecond) ov.copy(enabled = true, useCustom = true, secondaryHex = hex)
                        else ov.copy(enabled = true, useCustom = true, primaryHex = hex)
                        syncDialogUi()
                    }
                }
            })
            for ((hex, _) in COLOR_SWATCHES) {
                val sel = ov.useCustom && hex.equals(selHex, ignoreCase = true)
                box.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(7) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL; setColor(Color.parseColor(hex))
                        setStroke(dp(if (sel) 3 else 1), if (sel) Color.WHITE else Color.parseColor("#55FFFFFF"))
                    }
                    setOnClickListener {
                        ov = if (isSecond) ov.copy(enabled = true, useCustom = true, secondaryHex = hex)
                        else ov.copy(enabled = true, useCustom = true, primaryHex = hex)
                        syncDialogUi()
                    }
                })
            }
        }

        syncDialogUi = {
            for (pal in PALETTES) {
                val tv = palBtns[pal.id] ?: continue
                val sel = !ov.useCustom && ov.paletteId == pal.id
                val c1 = Color.parseColor(pal.c1Hex); val c2 = Color.parseColor(pal.c2Hex)
                tv.setTextColor(if (sel) contrastTextOn(c1) else Color.WHITE)
                tv.background = if (sel) {
                    GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(c1, c2)).apply { cornerRadius = dp(11).toFloat() }
                } else {
                    GradientDrawable().apply { cornerRadius = dp(11).toFloat(); setColor(Color.parseColor("#161B28")); setStroke(dp(1), Color.parseColor("#30FFFFFF")) }
                }
            }
            btnSolid.setTextColor(if (!ov.isGradient) Color.parseColor("#04060A") else Color.parseColor("#CBD5E1"))
            btnSolid.background = if (!ov.isGradient) GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(Color.parseColor("#38BDF8")) } else null
            btnGrad.setTextColor(if (ov.isGradient) Color.parseColor("#04060A") else Color.parseColor("#CBD5E1"))
            btnGrad.background = if (ov.isGradient) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#818CF8"))).apply { cornerRadius = dp(9).toFloat() } else null

            lblC1.text = if (ov.isGradient) "COLOUR 1 (${ov.primaryHex})" else "SOLID COLOUR (${ov.primaryHex})"
            lblC2.text = "COLOUR 2 (${ov.secondaryHex})"
            lblC2.visibility = if (ov.isGradient) View.VISIBLE else View.GONE
            scrollC2.visibility = if (ov.isGradient) View.VISIBLE else View.GONE
            fillRow(rowC1, ov.primaryHex, false)
            if (ov.isGradient) fillRow(rowC2, ov.secondaryHex, true)

            val pal = getPaletteById(ov.paletteId)
            livePrev.previewColorConfig = globalCfg.copy(
                useCustom = ov.useCustom,
                isGradient = ov.isGradient,
                primaryHex = if (ov.useCustom) ov.primaryHex else pal.c1Hex,
                secondaryHex = if (ov.useCustom) ov.secondaryHex else pal.c2Hex,
                paletteId = pal.id,
                glassOpacityPct = ov.glassOpacityPct,
                glowPct = ov.glowPct,
                borderOpacityPct = ov.borderOpacityPct
            )
        }

        for (pal in PALETTES) {
            palBtns[pal.id]?.setOnClickListener {
                ov = ov.copy(enabled = true, useCustom = false, isGradient = true, paletteId = pal.id, primaryHex = pal.c1Hex, secondaryHex = pal.c2Hex)
                syncDialogUi()
            }
        }
        btnSolid.setOnClickListener { ov = ov.copy(enabled = true, useCustom = true, isGradient = false); syncDialogUi() }
        btnGrad.setOnClickListener { ov = ov.copy(enabled = true, useCustom = true, isGradient = true); syncDialogUi() }
        sbDark.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { ov = ov.copy(enabled = true, glassOpacityPct = (45 + p).coerceIn(45, 100)); lblDark.text = "Card Darkness: ${ov.glassOpacityPct}%"; syncDialogUi() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        sbGlow.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { ov = ov.copy(enabled = true, glowPct = p.coerceIn(0, 100)); lblGlow.text = "Glow: ${ov.glowPct}%"; syncDialogUi() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        sbRim.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { ov = ov.copy(enabled = true, borderOpacityPct = p.coerceIn(0, 100)); lblRim.text = "Border Rim: ${ov.borderOpacityPct}%"; syncDialogUi() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })

        syncDialogUi()
        val scroll = android.widget.ScrollView(activity).apply { addView(root) }
        AlertDialog.Builder(activity)
            .setTitle("Color: $widgetTitle")
            .setView(scroll)
            .setPositiveButton("Save Custom Color") { _, _ ->
                saveWidgetColorOverride(activity, widgetKey, ov.copy(enabled = true))
                onSaved()
                Toast.makeText(activity, "Custom color saved for $widgetTitle!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Reset to Global") { _, _ ->
                clearWidgetColorOverride(activity, widgetKey)
                onSaved()
                Toast.makeText(activity, "$widgetTitle now uses Global Theme", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

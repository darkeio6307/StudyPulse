package com.darkeio.studypulse

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * NovaPremiumWidgets v5.0 — ULTRA FLAGSHIP LIQUID-GLASS EDITION
 *
 * All 10 NEW Premium Widgets upgraded to VisionOS / HyperOS / KWGT-Pro precision:
 * - Zero washed-out glass: rich deep smoked obsidian liquid glass with LIVE Studio Adjust Sliders
 *   (Glass Darkness 20–98%, Ambient Glow 0–100%, Specular Border Rim 0–100%, OG Snow Strength 25–100%).
 * - Auto-Contrast Ink Engine (`contrastTextOn`) -> ZERO invisible white-on-white pills on Calendar, Exam, or Quote!
 * - OG Winter Snowdrifts + Hanging Crystal Icicles layered realistically on top glass rim whenever enabled in Studio!
 * - True Aspect-Ratio Locking via AppWidgetManager.getAppWidgetOptions + onAppWidgetOptionsChanged.
 */
object NovaPremiumWidgetsHub {

    private const val PREFS_NAME = "novapulse_premium_widgets_v3"
    const val ACTION_CYCLE_PHOTO_FOLDER = "com.darkeio.studypulse.ACTION_CYCLE_PHOTO_FOLDER"
    const val ACTION_CYCLE_QUOTE_CARD = "com.darkeio.studypulse.ACTION_CYCLE_QUOTE_CARD"

    data class PremiumWidgetSpec(
        val id: String,
        val title: String,
        val sizeTag: String,
        val desc: String,
        val costCoins: Int,
        val rarity: NovaSystemEngine.RarityTier,
        val supportsPhoto: Boolean,
        val isMultiPhotoFolder: Boolean,
        val supportsCustomText: Boolean,
        val providerClass: Class<*>
    )

    val ALL_SPECS = listOf(
        PremiumWidgetSpec(
            id = "wid_cyber_flip",
            title = "Cyber Flip Clock",
            sizeTag = "4×2",
            desc = "3D mechanical obsidian flip cards + floating frosted weather pod",
            costCoins = 55,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = CyberFlipClockWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_orbital_sky",
            title = "Orbital Sky Clock",
            sizeTag = "4×2",
            desc = "60-tick luxury watch dial + orbiting minute glow + photo backdrop",
            costCoins = 65,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = OrbitalSkyClockWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_royal_greeting",
            title = "Royal Greeting Banner",
            sizeTag = "4×2",
            desc = "3D golden crown crest + glowing calligraphy + photo-over-text",
            costCoins = 70,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = true,
            providerClass = RoyalGreetingBannerWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_weekly_calendar",
            title = "Weekly Calendar Strip",
            sizeTag = "4×1",
            desc = "Precision 7-day strip + glowing auto-contrast today capsule",
            costCoins = 50,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = WeeklyCalendarStripWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_exam_hourglass",
            title = "Exam Hourglass HUD",
            sizeTag = "4×1",
            desc = "24-tick circular countdown gauge + glowing progress bar",
            costCoins = 60,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = ExamHourglassWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_device_monitor",
            title = "Device Monitor HUD",
            sizeTag = "4×1",
            desc = "4 circular cockpit telemetry gauges (Battery, Storage, RAM, 5G)",
            costCoins = 75,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = DeviceMonitorHudWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_battery_pulse",
            title = "Battery Pulse Ring",
            sizeTag = "2×2",
            desc = "36-tick arc-reactor battery gauge + bolt + power waveform",
            costCoins = 45,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = BatteryPulseRingWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_photo_folder",
            title = "Stacked Photos Folder",
            sizeTag = "2×2",
            desc = "Full-bleed 3-layer angled glass photo deck — tap to flip!",
            costCoins = 85,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = true,
            isMultiPhotoFolder = true,
            supportsCustomText = false,
            providerClass = StackedPhotoFolderWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_quote_photo",
            title = "Quote & Photo Card",
            sizeTag = "2×2",
            desc = "Editorial quote poster with frosted tag & custom photo backdrop",
            costCoins = 60,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = true,
            providerClass = QuotePhotoCardWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_profile_rank",
            title = "Hunter Profile & Rank",
            sizeTag = "2×2",
            desc = "Solo Leveling ID card: glowing DP + Crown + Rank Pod + XP bar",
            costCoins = 95,
            rarity = NovaSystemEngine.RarityTier.LEGENDARY,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = ProfileRankCardWidgetProvider::class.java
        )
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isWidgetUnlocked(ctx: Context, widgetIdKey: String): Boolean {
        if (NovaSystemEngine.isDeveloperAccount()) return true
        return NovaSystemEngine.getOwnedItems(ctx).contains(widgetIdKey)
    }

    fun getWidgetPhotoUri(ctx: Context, widgetIdKey: String): String {
        return prefs(ctx).getString("photo_$widgetIdKey", "") ?: ""
    }

    fun setWidgetPhotoUri(ctx: Context, widgetIdKey: String, uriStr: String) {
        prefs(ctx).edit().putString("photo_$widgetIdKey", uriStr).apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun getFolderPhotoUris(ctx: Context): List<String> {
        val raw = prefs(ctx).getString("folder_photos_json", "[]") ?: "[]"
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val u = arr.optString(i, "")
                if (u.isNotBlank()) out.add(u)
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun setFolderPhotoUris(ctx: Context, uris: List<String>) {
        val arr = JSONArray()
        uris.filter { it.isNotBlank() }.distinct().take(24).forEach { arr.put(it) }
        prefs(ctx).edit()
            .putString("folder_photos_json", arr.toString())
            .putInt("folder_photo_index", 0)
            .apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun cycleFolderPhoto(ctx: Context) {
        val list = getFolderPhotoUris(ctx)
        if (list.isEmpty()) return
        val p = prefs(ctx)
        val next = (p.getInt("folder_photo_index", 0) + 1) % list.size
        p.edit().putInt("folder_photo_index", next).apply()
        StackedPhotoFolderWidgetProvider.updateAll(ctx)
    }

    fun getCustomText(ctx: Context, widgetIdKey: String, defaultVal: String): String {
        val v = prefs(ctx).getString("custom_text_$widgetIdKey", "")?.trim().orEmpty()
        return if (v.isNotBlank()) v else defaultVal
    }

    fun setCustomText(ctx: Context, widgetIdKey: String, value: String) {
        prefs(ctx).edit().putString("custom_text_$widgetIdKey", value.trim()).apply()
        refreshAllPremiumWidgets(ctx)
    }

    fun cycleQuoteCard(ctx: Context) {
        val p = prefs(ctx)
        val next = (p.getInt("quote_card_idx", 0) + 1) % DEFAULT_QUOTES.size
        p.edit().putInt("quote_card_idx", next).apply()
        QuotePhotoCardWidgetProvider.updateAll(ctx)
    }

    fun refreshAllPremiumWidgets(ctx: Context) {
        try { CyberFlipClockWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { OrbitalSkyClockWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { RoyalGreetingBannerWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { WeeklyCalendarStripWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { ExamHourglassWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { DeviceMonitorHudWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { BatteryPulseRingWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { StackedPhotoFolderWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { QuotePhotoCardWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
        try { ProfileRankCardWidgetProvider.updateAll(ctx) } catch (_: Throwable) {}
    }

    // ================= EXACT ASPECT-RATIO RESOLVER =================

    internal fun resolveWidgetDims(
        mgr: AppWidgetManager,
        widgetId: Int,
        overrideOpts: Bundle?,
        defaultWDp: Int,
        defaultHDp: Int
    ): Pair<Int, Int> {
        return try {
            val opts = overrideOpts ?: mgr.getAppWidgetOptions(widgetId)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultWDp)
                .let { if (it > 40) it else defaultWDp }
            val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defaultHDp)
                .let { if (it > 40) it else defaultHDp }
            wDp.coerceIn(100, 480) to hDp.coerceIn(64, 480)
        } catch (_: Throwable) {
            defaultWDp to defaultHDp
        }
    }

    private fun computeCanvasSize(wDp: Int, hDp: Int, maxDimPx: Int): Pair<Int, Int> {
        val ratio = (wDp.toFloat() / hDp.coerceAtLeast(1).toFloat()).coerceIn(0.65f, 4.4f)
        return if (ratio >= 1f) {
            val w = maxDimPx
            val h = (maxDimPx / ratio).roundToInt().coerceIn(220, maxDimPx)
            w to h
        } else {
            val h = maxDimPx
            val w = (maxDimPx * ratio).roundToInt().coerceIn(240, maxDimPx)
            w to h
        }
    }

    // ================= SHARED ULTRA LIQUID-GLASS + OG SNOW ENGINE =================

    private val DEFAULT_QUOTES = listOf(
        "Dream. Learn. Achieve.",
        "Discipline Beats Motivation.",
        "Work Quietly. Shock Everyone.",
        "Better Things Are Coming.",
        "Stay Locked In — 85%+ Is Yours.",
        "Small Daily Wins Build S-Rank."
    )

    internal fun loadSampledPhoto(ctx: Context, uriStr: String?, reqW: Int, reqH: Int): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun drawCenterCropPhoto(c: Canvas, photo: Bitmap, dst: RectF, alpha: Int = 255) {
        val srcRatio = photo.width.toFloat() / photo.height.coerceAtLeast(1).toFloat()
        val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val src = if (srcRatio > dstRatio) {
            val cw = (photo.height * dstRatio).roundToInt().coerceIn(1, photo.width)
            val l = (photo.width - cw) / 2
            Rect(l, 0, l + cw, photo.height)
        } else {
            val ch = (photo.width / dstRatio).roundToInt().coerceIn(1, photo.height)
            val t = (photo.height - ch) / 2
            Rect(0, t, photo.width, t + ch)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply { this.alpha = alpha }
        c.drawBitmap(photo, src, dst, p)
    }

    internal data class StylePack(
        val c1: Int,
        val c2: Int,
        val isWhite: Boolean,
        val textMain: Int,
        val textSub: Int,
        val effId: String,
        val cfg: NovaWidgetEffectsEngine.WidgetColorConfig
    )

    internal fun resolveStyle(ctx: Context): StylePack {
        val effId = try { NovaSystemEngine.getActiveWidgetEffectId(ctx) } catch (_: Throwable) { "none" }
        val isWhite = effId == "snow_white_frost"
        val cfg = NovaWidgetEffectsEngine.getWidgetColorConfig(ctx)
        val (c1, c2) = NovaWidgetEffectsEngine.resolveAccentPair(
            ctx,
            Color.parseColor("#38BDF8"),
            Color.parseColor("#818CF8")
        )
        return StylePack(
            c1 = c1,
            c2 = c2,
            isWhite = isWhite,
            textMain = if (isWhite) Color.parseColor("#0B1E3D") else Color.WHITE,
            textSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#CBD5E1"),
            effId = effId,
            cfg = cfg
        )
    }

    /**
     * Draws a high-contrast Frosted Accent Pill (NEVER white-on-white!)
     */
    private fun drawGlassPill(
        c: Canvas,
        rect: RectF,
        text: String,
        textSizePx: Float,
        accentColor: Int,
        isLightCard: Boolean,
        filledAccent: Boolean = false
    ) {
        val r = rect.height() / 2f
        if (filledAccent) {
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        } else {
            val fillCol = if (isLightCard) Color.argb(215, 11, 24, 48) else Color.argb(185, 6, 13, 28)
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillCol })
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (rect.height() * 0.045f).coerceIn(1.3f, 2.2f)
                color = Color.argb(165, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            })
        }
        val inkColor = if (filledAccent) NovaWidgetEffectsEngine.contrastTextOn(accentColor) else Color.WHITE
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = textSizePx
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = tp.fontMetrics
        c.drawText(text, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2f, tp)
    }

    /**
     * ULTRA VisionOS / HyperOS Smoked Liquid-Glass Card Shell:
     * - Deep rich obsidian glass (respects user's Glass Darkness 20%..98% slider!)
     * - 3D glass specular top reflection + inner hairline bevel
     * - Ambient dual-tone neon aura (respects Glow slider)
     * - 2-Pass Effect Engine:
     *     - Sakura / Galaxy / Fireflies / Magic render smoothly behind foreground text
     *     - OG Snowdrifts + Hanging Icicles render ON TOP of top rim like real snow on glass!
     * - Razor-sharp luminous outer specular rim (respects Border Rim slider)
     */
    internal fun drawPremiumCardShell(
        ctx: Context,
        c: Canvas,
        rect: RectF,
        radius: Float,
        sp: StylePack,
        photoUri: String? = null,
        scrimAlpha: Int = 148,
        drawContent: (Canvas) -> Unit
    ) {
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val isSnowEff = NovaWidgetEffectsEngine.isSnowStyleEffect(sp.effId)

        // 1. Deep Multi-Stop Smoked Obsidian Glass Fill (controlled by live Glass Darkness slider!)
        val bg1 = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#F4FAFF"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0D1930"), sp.cfg.glassOpacityPct)
        val bgMid = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#E3F2FE"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#060C1A"), sp.cfg.glassOpacityPct)
        val bg2 = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#D4EBFD"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0A1326"), sp.cfg.glassOpacityPct)

        c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(bg1, bgMid, bg2),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        c.save()
        c.clipPath(clip)

        // 2. Optional Custom Photo Backdrop + Cinematic Adaptive Vignette Scrim
        val bgPhoto = loadSampledPhoto(ctx, photoUri, rect.width().toInt().coerceAtLeast(320), rect.height().toInt().coerceAtLeast(240))
        if (bgPhoto != null) {
            drawCenterCropPhoto(c, bgPhoto, rect, alpha = 246)
            bgPhoto.recycle()
            val scrimScale = (sp.cfg.glassOpacityPct / 82f).coerceIn(0.45f, 1.25f)
            val aTop = ((scrimAlpha - 28) * scrimScale).toInt().coerceIn(50, 215)
            val aMid = ((scrimAlpha - 8) * scrimScale).toInt().coerceIn(65, 225)
            val aBot = ((scrimAlpha + 36) * scrimScale).toInt().coerceIn(85, 240)
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(Color.argb(aTop, 4, 8, 20), Color.argb(aMid, 4, 8, 20), Color.argb(aBot, 2, 6, 16)),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        } else {
            // Soft Dual-Tone Ambient Neon Orbs (controlled by Glow slider)
            val gA = ((sp.cfg.glowPct * 78) / 100).coerceIn(0, 88)
            if (gA > 4) {
                val rGlow = maxOf(rect.width(), rect.height()) * 0.56f
                c.drawCircle(rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow,
                        Color.argb(gA, Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
                c.drawCircle(rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.16f, rGlow * 0.92f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.16f, rGlow * 0.92f,
                        Color.argb((gA * 0.85f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
            }
        }

        // Delicate 3D VisionOS curved top glass reflection sheen
        c.drawRect(RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.36f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.top + rect.height() * 0.36f,
                Color.argb(if (sp.isWhite) 45 else 28, 255, 255, 255),
                Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        })

        // 3a. Non-Snow Atmospheric Effects (Sakura / Galaxy / Fireflies / Magic) draw behind text for razor-sharp readability
        if (sp.effId != "none" && sp.effId.isNotBlank() && !isSnowEff) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = sp.effId,
                isWhiteBg = sp.isWhite && bgPhoto == null,
                animPhase = 0f,
                intensityPct = sp.cfg.snowIntensityPct
            )
            c.restore()
        }

        // 4. Foreground ULTRA Widget Content
        drawContent(c)

        // 3b. OG Winter Snowdrifts + Hanging Icicles draw along top edge OVER content like real snow on glass!
        if (isSnowEff) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = sp.effId,
                isWhiteBg = sp.isWhite && bgPhoto == null,
                animPhase = 0f,
                intensityPct = sp.cfg.snowIntensityPct
            )
            c.restore()
        }

        // Inner 3D Glass Bevel Hairline
        val innerRect = RectF(rect.left + 2.5f, rect.top + 2.5f, rect.right - 2.5f, rect.bottom - 2.5f)
        c.drawRoundRect(innerRect, (radius - 2.5f).coerceAtLeast(8f), (radius - 2.5f).coerceAtLeast(8f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                Color.argb(54, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        })

        c.restore()

        // 5. Specular Glass Outer Rim (controlled live by Border Rim slider!)
        val rimAlpha = ((sp.cfg.borderOpacityPct * 225) / 100).coerceIn(0, 235)
        if (rimAlpha > 6) {
            val rimW = (minOf(rect.width(), rect.height()) * 0.0056f).coerceIn(1.8f, 3.0f)
            c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = rimW
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        Color.argb(rimAlpha, 255, 255, 255),
                        Color.argb((rimAlpha * 0.85f).toInt(), Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                        Color.argb((rimAlpha * 0.80f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2))
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        }
    }

    internal fun pushBitmapWidget(
        ctx: Context,
        mgr: AppWidgetManager,
        widgetId: Int,
        bmp: Bitmap,
        clickPi: PendingIntent
    ) {
        val views = RemoteViews(ctx.packageName, R.layout.widget_greetings)
        views.setImageViewBitmap(R.id.ivGreetingsBg, bmp)
        views.setOnClickPendingIntent(R.id.widgetGreetingsRoot, clickPi)
        WidgetRefreshHelper.safeUpdate(mgr, widgetId, views)
    }

    fun buildLivePreviewRemoteViews(ctx: Context, widgetIdKey: String): RemoteViews {
        val bmp = renderPreviewOrWidgetBitmap(ctx, widgetIdKey)
        return RemoteViews(ctx.packageName, R.layout.widget_greetings).apply {
            setImageViewBitmap(R.id.ivGreetingsBg, bmp)
        }
    }

    private fun readBatteryPctAndCharging(ctx: Context): Pair<Int, Boolean> {
        return try {
            val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (lvl >= 0 && scale > 0) ((lvl * 100) / scale).coerceIn(0, 100) else 85
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        } catch (_: Throwable) {
            85 to false
        }
    }

    private fun readStorageUsedPct(): Int {
        return try {
            val sf = StatFs(Environment.getDataDirectory().path)
            val total = sf.totalBytes.coerceAtLeast(1L)
            val avail = sf.availableBytes.coerceIn(0L, total)
            (((total - avail) * 100L) / total).toInt().coerceIn(0, 100)
        } catch (_: Throwable) {
            45
        }
    }

    private fun readRamUsedPct(ctx: Context): Int {
        return try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 60
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val total = mi.totalMem.coerceAtLeast(1L)
            val avail = mi.availMem.coerceIn(0L, total)
            (((total - avail) * 100L) / total).toInt().coerceIn(0, 100)
        } catch (_: Throwable) {
            60
        }
    }

    private fun readNetworkLabel(ctx: Context): Pair<String, String> {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "OFF" to "Offline"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return "OFF" to "Offline"
                val caps = cm.getNetworkCapabilities(net) ?: return "OFF" to "Offline"
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to "Network"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G" to "Network"
                    else -> "ON" to "Network"
                }
            } else {
                "5G" to "Network"
            }
        } catch (_: Throwable) {
            "5G" to "Network"
        }
    }

    // ================= 10 ULTRA FLAGSHIP WIDGET RENDERERS =================

    fun renderPreviewOrWidgetBitmap(ctx: Context, widgetIdKey: String): Bitmap {
        return when (widgetIdKey) {
            "wid_cyber_flip" -> renderCyberFlipClock(ctx, 320, 160)
            "wid_orbital_sky" -> renderOrbitalSkyClock(ctx, 320, 160)
            "wid_royal_greeting" -> renderRoyalGreetingBanner(ctx, 320, 160)
            "wid_weekly_calendar" -> renderWeeklyCalendarStrip(ctx, 320, 96)
            "wid_exam_hourglass" -> renderExamHourglassHud(ctx, 320, 96)
            "wid_device_monitor" -> renderDeviceMonitorHud(ctx, 320, 96)
            "wid_battery_pulse" -> renderBatteryPulseRing(ctx, 168, 168)
            "wid_photo_folder" -> renderStackedPhotoFolder(ctx, 168, 168)
            "wid_quote_photo" -> renderQuotePhotoCard(ctx, 168, 168)
            else -> renderProfileRankCard(ctx, 168, 168)
        }
    }

    // #1: Cyber Flip Clock ULTRA (4x2 — 3D Mechanical Split Tiles + Floating Frosted Weather Pod)
    fun renderCyberFlipClock(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val now = Date()
        val hrStr = SimpleDateFormat("hh", Locale.ENGLISH).format(now)
        val minStr = SimpleDateFormat("mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateStr = SimpleDateFormat("EEE • d MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 56f * sc, st) { canvas ->
            val leftArea = w * 0.65f
            val tileGap = 20f * sc
            val tileW = ((leftArea - 84f * sc - tileGap) / 2f).coerceAtMost(246f * sc)
            val tileH = (h - pad * 2f - 82f * sc).coerceAtMost(318f * sc)
            val startX = pad + 34f * sc
            val tileTop = (h - tileH) / 2f + 6f * sc

            val t1 = RectF(startX, tileTop, startX + tileW, tileTop + tileH)
            val t2 = RectF(startX + tileW + tileGap, tileTop, startX + tileW * 2f + tileGap, tileTop + tileH)

            for ((idx, pair) in listOf(t1 to hrStr, t2 to minStr).withIndex()) {
                val (tr, numTxt) = pair
                // Deep elevation shadow
                canvas.drawRoundRect(RectF(tr.left, tr.top + 10f * sc, tr.right, tr.bottom + 10f * sc), 32f * sc, 32f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(145, 0, 0, 0)
                })
                // 3D Sculpted Upper + Lower Flip Card Body
                canvas.drawRoundRect(tr, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        tr.left, tr.top, tr.left, tr.bottom,
                        intArrayOf(Color.parseColor("#FA13223D"), Color.parseColor("#FC091427"), Color.parseColor("#FC050B18"), Color.parseColor("#FA0D1A33")),
                        floatArrayOf(0f, 0.49f, 0.51f, 1f), Shader.TileMode.CLAMP
                    )
                })
                // Top glass specular strip on upper flap
                canvas.drawRoundRect(RectF(tr.left + 2f, tr.top + 2f, tr.right - 2f, tr.centerY()), 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, tr.top, 0f, tr.centerY(), Color.argb(26, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                // Crisp accent-tinted card border
                canvas.drawRoundRect(tr, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.0f * sc
                    shader = LinearGradient(tr.left, tr.top, tr.right, tr.bottom, Color.argb(115, 255, 255, 255), Color.argb(85, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Shader.TileMode.CLAMP)
                })

                val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (tileH * 0.56f).coerceAtMost(tileW * 0.68f)
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(12f * sc, 0f, 4f * sc, Color.argb(120, 0, 0, 0))
                }
                val fm = np.fontMetrics
                canvas.drawText(numTxt, tr.centerX(), tr.centerY() - (fm.ascent + fm.descent) / 2f, np)

                // Mechanical flip hinge groove + dual metallic pins
                canvas.drawLine(tr.left + 3f * sc, tr.centerY(), tr.right - 3f * sc, tr.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#EE02050D"); strokeWidth = 5.2f * sc
                })
                canvas.drawLine(tr.left + 3f * sc, tr.centerY() + 3f * sc, tr.right - 3f * sc, tr.centerY() + 3f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(38, 255, 255, 255); strokeWidth = 1.4f * sc
                })
                val pinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 148, 163, 184) }
                canvas.drawRoundRect(RectF(tr.left + 7f * sc, tr.centerY() - 12f * sc, tr.left + 15f * sc, tr.centerY() + 12f * sc), 4f * sc, 4f * sc, pinP)
                canvas.drawRoundRect(RectF(tr.right - 15f * sc, tr.centerY() - 12f * sc, tr.right - 7f * sc, tr.centerY() + 12f * sc), 4f * sc, 4f * sc, pinP)

                if (idx == 1) {
                    canvas.drawText(ampm, tr.right - 18f * sc, tr.bottom - 16f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.c1; textSize = 22f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
                    })
                }
            }

            // Right Floating Frosted Weather Pod
            val podL = t2.right + 26f * sc
            val podR = w - pad - 28f * sc
            val podRect = RectF(podL, tileTop, podR, tileTop + tileH)
            canvas.drawRoundRect(podRect, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isWhite) Color.argb(165, 255, 255, 255) else Color.argb(115, 7, 15, 32)
            })
            canvas.drawRoundRect(podRect, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f * sc; color = Color.argb(55, 255, 255, 255)
            })

            val wxCx = podRect.centerX()
            // Top frosted date pill inside weather pod
            val datePill = RectF(podRect.left + 16f * sc, podRect.top + 18f * sc, podRect.right - 16f * sc, podRect.top + 56f * sc)
            drawGlassPill(canvas, datePill, dateStr, 17f * sc, st.c1, st.isWhite, filledAccent = false)

            // Ambient halo behind weather icon
            val icCy = podRect.top + tileH * 0.42f
            canvas.drawCircle(wxCx, icCy, 54f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(wxCx, icCy, 54f * sc, Color.argb(72, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            val iconSz = 98f * sc
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(wxCx - iconSz / 2f, icCy - iconSz / 2f, wxCx + iconSz / 2f, icCy + iconSz / 2f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            canvas.drawText(if (weather != null) "${weather.tempC}°" else "15°", wxCx, podRect.top + tileH * 0.77f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 58f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Partly Cloudy"
            val dpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 21f * sc; textAlign = Paint.Align.CENTER
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(desc, dpPaint, podRect.width() - 20f * sc), wxCx, podRect.bottom - 22f * sc, dpPaint)
        }
        return bmp
    }

    // #2: Orbital Sky Clock ULTRA (4x2 — 60-Tick Precision Chrono Dial + Orbiting Dot + Frosted Weather Pod)
    fun renderOrbitalSkyClock(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 460f
        val photoUri = getWidgetPhotoUri(ctx, "wid_orbital_sky")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val cal = Calendar.getInstance()
        val now = cal.time
        val timeStr = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dayName = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now)
        val dateStr = SimpleDateFormat("d MMMM", Locale.ENGLISH).format(now)
        val minFrac = (cal.get(Calendar.MINUTE) / 60f).coerceIn(0.03f, 1f)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 58f * sc, st, photoUri = photoUri, scrimAlpha = 132) { canvas ->
            // True Circular 60-Tick Precision Watch Dial
            val r = (h * 0.36f).coerceAtMost(w * 0.195f)
            val cx = pad + r + 48f * sc
            val cy = h / 2f + 4f * sc

            // Recessed translucent obsidian dial backdrop so clock stays crisp even on bright snowy photos
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(155, 4, 10, 22) })

            // 60 Precision Watch Ticks inside outer bezel
            val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
            for (i in 0 until 60) {
                val isMajor = i % 5 == 0
                val ang = Math.toRadians((i * 6.0) - 90.0)
                val rIn = r - (if (isMajor) 16f else 9f) * sc
                val rOut = r - 4f * sc
                tickP.strokeWidth = (if (isMajor) 2.6f else 1.2f) * sc
                tickP.color = if (isMajor) Color.argb(175, 255, 255, 255) else Color.argb(72, 255, 255, 255)
                canvas.drawLine(
                    cx + (rIn * cos(ang)).toFloat(), cy + (rIn * sin(ang)).toFloat(),
                    cx + (rOut * cos(ang)).toFloat(), cy + (rOut * sin(ang)).toFloat(),
                    tickP
                )
            }

            // Outer glowing minute progress sweep + orbiting beacon dot
            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.2f * sc; color = Color.argb(45, 255, 255, 255)
            })
            val sweepDeg = 360f * minFrac
            canvas.drawArc(arcR, -90f, sweepDeg, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 6.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val dotAng = Math.toRadians((sweepDeg - 90f).toDouble())
            val dx = cx + (r * cos(dotAng)).toFloat()
            val dy = cy + (r * sin(dotAng)).toFloat()
            canvas.drawCircle(dx, dy, 12f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(dx, dy, 12f * sc, Color.argb(190, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(dx, dy, 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = r * 0.54f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                setShadowLayer(10f * sc, 0f, 3f * sc, Color.argb(135, 0, 0, 0))
            }
            val fm = tp.fontMetrics
            canvas.drawText(timeStr, cx, (cy - r * 0.08f) - (fm.ascent + fm.descent) / 2f, tp)
            canvas.drawText(ampm, cx, cy + r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = r * 0.19f; letterSpacing = 0.16f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Right Editorial Date + Floating Frosted Weather Capsule
            val rx = cx + r + 52f * sc
            val rightEdge = w - pad - 34f * sc

            canvas.drawText(dayName, rx, h * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 28f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setShadowLayer(8f * sc, 0f, 2f * sc, Color.argb(130, 0, 0, 0))
            })
            canvas.drawText(dateStr, rx, h * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 44f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setShadowLayer(10f * sc, 0f, 3f * sc, Color.argb(145, 0, 0, 0))
            })

            // Floating Frosted Weather Mini-Pod
            val wPod = RectF(rx, h * 0.53f, rightEdge, h - pad - 34f * sc)
            canvas.drawRoundRect(wPod, 26f * sc, 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 6, 13, 28)
            })
            canvas.drawRoundRect(wPod, 26f * sc, 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f * sc; color = Color.argb(72, 255, 255, 255)
            })

            val icS = (wPod.height() * 0.72f).coerceAtMost(92f * sc)
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(
                wIcon, null,
                RectF(wPod.left + 16f * sc, wPod.centerY() - icS / 2f, wPod.left + 16f * sc + icS, wPod.centerY() + icS / 2f),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            val wTx = wPod.left + icS + 28f * sc
            canvas.drawText(if (weather != null) "${weather.tempC}°C" else "15°C", wTx, wPod.centerY() - 2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 38f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Partly Cloudy"
            val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 22f * sc }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(desc, dP, wPod.right - wTx - 14f * sc), wTx, wPod.centerY() + 30f * sc, dP)
        }
        return bmp
    }

    // #3: Royal Greeting Banner ULTRA (4x2 — Sculpted Golden Crown + Frosted Greeting Pill + Glowing Calligraphy)
    fun renderRoyalGreetingBanner(ctx: Context, wDp: Int = 320, hDp: Int = 160): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 960)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.022f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 440f
        val photoUri = getWidgetPhotoUri(ctx, "wid_royal_greeting")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain

        val prefs = PrefsManager(ctx)
        val fullName = WidgetRefreshHelper.resolveFullUserName(ctx, prefs)
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetWord = when (hr) {
            in 5..11 -> "✦  GOOD MORNING  ✦"
            in 12..16 -> "✦  GOOD AFTERNOON  ✦"
            in 17..20 -> "✦  GOOD EVENING  ✦"
            else -> "✦  GOOD NIGHT  ✦"
        }
        val tagline = getCustomText(ctx, "wid_royal_greeting", "DREAM  •  LEARN  •  ACHIEVE").uppercase(Locale.ENGLISH)

        drawPremiumCardShell(ctx, c, rect, 56f * sc, st, photoUri = photoUri, scrimAlpha = 136) { canvas ->
            val cx = w / 2f

            // Top Mini Golden Crown Crest
            val crY = pad + 56f * sc
            val cr = Path().apply {
                moveTo(cx - 20f * sc, crY + 10f * sc); lineTo(cx - 24f * sc, crY - 8f * sc)
                lineTo(cx - 9f * sc, crY + 2f * sc); lineTo(cx, crY - 13f * sc)
                lineTo(cx + 9f * sc, crY + 2f * sc); lineTo(cx + 24f * sc, crY - 8f * sc)
                lineTo(cx + 20f * sc, crY + 10f * sc); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - 24f * sc, crY - 13f * sc, cx + 24f * sc, crY + 10f * sc, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })

            // Frosted Greeting Capsule Pill
            val gpW = 310f * sc; val gpH = 44f * sc
            val gpRect = RectF(cx - gpW / 2f, crY + 24f * sc, cx + gpW / 2f, crY + 24f * sc + gpH)
            drawGlassPill(canvas, gpRect, greetWord, 18.5f * sc, st.c1, st.isWhite, filledAccent = false)

            // Hero Metallic-Glow Calligraphy Name
            val sigTf = CyberWidgetRenderer.loadSafeFont(ctx, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sigTf; textSize = 86f * sc; textAlign = Paint.Align.CENTER
                shader = LinearGradient(w * 0.18f, h * 0.42f, w * 0.82f, h * 0.68f, intArrayOf(fgMain, Color.parseColor("#FEF9C3"), st.c1), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                setShadowLayer(18f * sc, 0f, 4f * sc, Color.argb(180, 0, 0, 0))
            }
            while (nameP.measureText(fullName) > w - 108f * sc && nameP.textSize > 40f * sc) nameP.textSize -= 2f
            canvas.drawText(fullName, cx, h * 0.63f, nameP)

            // Delicate glowing gradient rule below name
            val ruleY = h * 0.72f
            canvas.drawLine(cx - 72f * sc, ruleY, cx + 72f * sc, ruleY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 3.2f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(cx - 72f * sc, ruleY, cx + 72f * sc, ruleY, Color.TRANSPARENT, st.c1, Shader.TileMode.MIRROR)
            })

            // Sleek Motto Tagline
            val tagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0"); textSize = 21f * sc; letterSpacing = 0.22f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                setShadowLayer(8f * sc, 0f, 2f * sc, Color.argb(150, 0, 0, 0))
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(tagline, tagP, w - 120f * sc), cx, h - pad - 42f * sc, tagP)
        }
        return bmp
    }

    // #4: Weekly Calendar Strip ULTRA (4x1 — FIXES ALL WHITE-ON-WHITE PILLS + GLOWING TODAY CAPSULE!)
    fun renderWeeklyCalendarStrip(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 300f
        val photoUri = getWidgetPhotoUri(ctx, "wid_weekly_calendar")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#CBD5E1") else st.textSub

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val monthStr = SimpleDateFormat("MMMM", Locale.ENGLISH).format(cal.time)
        val yearStr = SimpleDateFormat("yyyy", Locale.ENGLISH).format(cal.time)
        val todayPillStr = SimpleDateFormat("EEE • d", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)
        val weekStart = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
        val dayLabels = arrayOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")

        drawPremiumCardShell(ctx, c, rect, 48f * sc, st, photoUri = photoUri, scrimAlpha = 158) { canvas ->
            val headY = pad + 56f * sc
            val mP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 35f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(monthStr, pad + 38f * sc, headY, mP)
            canvas.drawText(" $yearStr", pad + 38f * sc + mP.measureText(monthStr), headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 30f * sc; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            })

            // High-Contrast Frosted Today Tag Pill top-right (ZERO white-on-white!)
            val pillW = 148f * sc; val pillH = 40f * sc
            val topPillR = RectF(w - pad - 34f * sc - pillW, headY - 30f * sc, w - pad - 34f * sc, headY - 30f * sc + pillH)
            drawGlassPill(canvas, topPillR, todayPillStr, 18.5f * sc, st.c1, st.isWhite, filledAccent = false)

            // Gradient Hairline Divider
            canvas.drawLine(pad + 36f * sc, headY + 24f * sc, w - pad - 36f * sc, headY + 24f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.6f * sc
                shader = LinearGradient(pad + 36f * sc, 0f, w - pad - 36f * sc, 0f, Color.argb(115, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.argb(25, 255, 255, 255), Shader.TileMode.CLAMP)
            })

            val colStep = (w - pad * 2f - 56f * sc) / 7f
            val tmp = weekStart.clone() as Calendar
            val dayLblY = headY + 66f * sc
            val numCy = h - pad - 58f * sc

            for (i in 0 until 7) {
                val cx = pad + 28f * sc + colStep * i + colStep / 2f
                val dNum = tmp.get(Calendar.DAY_OF_MONTH)
                val isToday = dNum == todayDay && tmp.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
                val isWeekend = (i == 0 || i == 6)

                if (isToday) {
                    // Glowing Vertical Glass Capsule enclosing BOTH Day & Date with Auto-Contrast Ink!
                    val capR = RectF(cx - 46f * sc, headY + 34f * sc, cx + 46f * sc, h - pad - 18f * sc)
                    canvas.drawCircle(cx, capR.centerY(), 64f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(cx, capR.centerY(), 64f * sc, Color.argb(92, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(capR, 26f * sc, 26f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(capR.left, capR.top, capR.right, capR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
                    })
                    val inkToday = NovaWidgetEffectsEngine.contrastTextOn(st.c1)
                    canvas.drawText(dayLabels[i], cx, dayLblY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = inkToday; textSize = 20f * sc; letterSpacing = 0.08f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                    })
                    val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = inkToday; textSize = 38f * sc
                        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                    }
                    val fm = numP.fontMetrics
                    canvas.drawText(dNum.toString(), cx, numCy - (fm.ascent + fm.descent) / 2f, numP)
                } else {
                    canvas.drawText(dayLabels[i], cx, dayLblY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (isWeekend) st.c2 else fgSub
                        textSize = 19.5f * sc; letterSpacing = 0.08f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                    })
                    val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fgMain; textSize = 35f * sc
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                    }
                    val fm = numP.fontMetrics
                    canvas.drawText(dNum.toString(), cx, numCy - (fm.ascent + fm.descent) / 2f, numP)
                }
                tmp.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return bmp
    }

    // #5: Exam Hourglass HUD ULTRA (4x1 — 24-Tick Countdown Gauge + High-Contrast Badge + Glowing Progress Bar)
    fun renderExamHourglassHud(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 290f
        val prefs = PrefsManager(ctx)
        val daysLeft = prefs.getDaysUntilExam()
        val pct = prefs.getCountdownProgress().coerceIn(0, 100)

        drawPremiumCardShell(ctx, c, rect, 52f * sc, st) { canvas ->
            val r = (h * 0.34f).coerceAtMost(96f * sc)
            val cx = pad + r + 38f * sc
            val cy = h / 2f

            // Ambient aura behind countdown ring
            canvas.drawCircle(cx, cy, r * 1.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, r * 1.24f, Color.argb(82, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DD040A18") })

            // 24 subtle precision ticks inside ring
            val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.8f * sc; color = Color.argb(58, 255, 255, 255) }
            for (i in 0 until 24) {
                val a = Math.toRadians(i * 15.0)
                canvas.drawLine(
                    cx + ((r - 12f * sc) * cos(a)).toFloat(), cy + ((r - 12f * sc) * sin(a)).toFloat(),
                    cx + ((r - 5f * sc) * cos(a)).toFloat(), cy + ((r - 5f * sc) * sin(a)).toFloat(), tP
                )
            }

            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7.5f * sc; color = Color.argb(46, 255, 255, 255)
            })
            canvas.drawArc(arcR, -90f, (360f * pct / 100f).coerceAtLeast(18f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 8.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Giant Crisp Days Counter centered inside ring
            val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = r * 0.68f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fm = dP.fontMetrics
            canvas.drawText(daysLeft.toString(), cx, (cy - r * 0.12f) - (fm.ascent + fm.descent) / 2f, dP)
            canvas.drawText("DAYS", cx, cy + r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = r * 0.21f; letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Right Mission Details
            val tx = cx + r + 38f * sc
            val rightEdge = w - pad - 42f * sc

            // High-Contrast Frosted Pill Badge (NEVER blank white!)
            val pillR = RectF(tx, pad + 34f * sc, tx + 194f * sc, pad + 72f * sc)
            drawGlassPill(canvas, pillR, "NEXT EXAM • LIVE", 16.5f * sc, st.c1, st.isWhite, filledAccent = false)

            // Right-aligned target date
            canvas.drawText(prefs.getFormattedExamDate(), rightEdge, pad + 60f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 23f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
            })

            // Exam Title
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 40f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(prefs.boardExamTitle, titleP, rightEdge - tx), tx, h * 0.57f, titleP)

            // Glowing Progress Bar + Tip Beacon + Percentage
            val barTop = h * 0.72f
            val barH = 14f * sc
            val barRight = rightEdge - 86f * sc
            val barR = RectF(tx, barTop, barRight, barTop + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(52, 255, 255, 255) })
            val fillEnd = barR.left + barR.width() * (pct / 100f).coerceAtLeast(0.05f)
            val fillR = RectF(barR.left, barR.top, fillEnd, barR.bottom)
            canvas.drawRoundRect(fillR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(fillR.left, 0f, fillR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(fillEnd, barR.centerY(), 10f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(fillEnd, barR.centerY(), 10f * sc, Color.argb(210, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(fillEnd, barR.centerY(), 4.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            canvas.drawText("$pct%", rightEdge, barR.centerY() + 9f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 26f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
            })
        }
        return bmp
    }

    // #6: Device Monitor HUD ULTRA (4x1 — 4 Cockpit Circular Telemetry Gauges with Glow & Beacon Dots!)
    fun renderDeviceMonitorHud(ctx: Context, wDp: Int = 320, hDp: Int = 96): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 1040)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val pad = minOf(w, h) * 0.03f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val sc = h / 280f

        val (batPct, charging) = readBatteryPctAndCharging(ctx)
        val storPct = readStorageUsedPct()
        val ramPct = readRamUsedPct(ctx)
        val (netTitle, netSub) = readNetworkLabel(ctx)

        drawPremiumCardShell(ctx, c, rect, 50f * sc, st) { canvas ->
            val cols = listOf(
                Triple("$batPct%", if (charging) "CHARGING" else "BATTERY", Color.parseColor("#34D399") to batPct),
                Triple("$storPct%", "STORAGE", Color.parseColor("#38BDF8") to storPct),
                Triple("$ramPct%", "RAM", Color.parseColor("#A78BFA") to ramPct),
                Triple(netTitle, netSub.uppercase(Locale.ENGLISH), Color.parseColor("#2DD4BF") to (if (netTitle == "OFF") 12 else 100))
            )
            val colW = (w - pad * 2f - 28f * sc) / 4f
            val r = (h * 0.295f).coerceAtMost(colW * 0.34f)
            val cy = h * 0.44f

            cols.forEachIndexed { idx, (bigVal, subLbl, tintPct) ->
                val (colTint, pctVal) = tintPct
                val cx = pad + 14f * sc + colW * idx + colW / 2f

                if (idx > 0) {
                    val divX = pad + 14f * sc + colW * idx
                    canvas.drawLine(divX, pad + 38f * sc, divX, h - pad - 38f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(30, 255, 255, 255); strokeWidth = 1.6f * sc
                    })
                }

                // Soft metric-colored ambient aura behind gauge
                canvas.drawCircle(cx, cy, r * 1.32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx, cy, r * 1.32f, Color.argb(66, Color.red(colTint), Color.green(colTint), Color.blue(colTint)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                // Recessed dark cockpit dial
                canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 4, 10, 22) })

                val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 8.5f * sc; color = Color.argb(42, 255, 255, 255)
                })
                val sweep = (360f * pctVal / 100f).coerceIn(18f, 360f)
                canvas.drawArc(arcR, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 9.2f * sc; strokeCap = Paint.Cap.ROUND; color = colTint
                })

                // Value centered inside ring
                val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = if (bigVal.length > 4) r * 0.44f else r * 0.50f
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = vp.fontMetrics
                canvas.drawText(bigVal, cx, cy - (fm.ascent + fm.descent) / 2f, vp)

                // Tracked uppercase label below ring
                canvas.drawText(subLbl, cx, h - pad - 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (idx == 0 && charging) colTint else st.textSub
                    textSize = 18f * sc; letterSpacing = 0.10f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
            }
        }
        return bmp
    }

    // #7: Battery Pulse Ring ULTRA (2x2 — 36-Tick Arc Reactor Power Gauge + Waveform)
    fun renderBatteryPulseRing(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val (batPct, charging) = readBatteryPctAndCharging(ctx)

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
            val cx = w / 2f
            val cy = h * 0.44f
            val r = m * 0.285f
            val ringR = RectF(cx - r, cy - r, cx + r, cy + r)

            canvas.drawCircle(cx, cy, r * 1.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, r * 1.25f, Color.argb(75, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 4, 10, 22) })

            // 36 precision ticks inside dial
            val tkP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = m * 0.0045f; color = Color.argb(60, 255, 255, 255) }
            for (i in 0 until 36) {
                val a = Math.toRadians(i * 10.0)
                canvas.drawLine(
                    cx + ((r - m * 0.045f) * cos(a)).toFloat(), cy + ((r - m * 0.045f) * sin(a)).toFloat(),
                    cx + ((r - m * 0.024f) * cos(a)).toFloat(), cy + ((r - m * 0.024f) * sin(a)).toFloat(), tkP
                )
            }

            canvas.drawArc(ringR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.036f; color = Color.argb(44, 255, 255, 255)
            })
            val sweep = (360f * batPct / 100f).coerceAtLeast(16f)
            canvas.drawArc(ringR, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.040f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringR.left, ringR.top, ringR.right, ringR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val bScale = r * 0.27f
            val bolt = Path().apply {
                moveTo(cx + bScale * 0.25f, cy - r * 0.56f)
                lineTo(cx - bScale * 0.55f, cy - r * 0.18f)
                lineTo(cx - bScale * 0.05f, cy - r * 0.18f)
                lineTo(cx - bScale * 0.25f, cy + r * 0.08f)
                lineTo(cx + bScale * 0.58f, cy - r * 0.28f)
                lineTo(cx + bScale * 0.10f, cy - r * 0.28f)
                close()
            }
            canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (charging) Color.parseColor("#34D399") else Color.parseColor("#FDE047")
            })

            canvas.drawText("$batPct%", cx, cy + r * 0.50f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = r * 0.48f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Sleek Bottom Frosted Status Pill
            val pillW = w * 0.66f; val pillH = m * 0.105f
            val pRect = RectF(cx - pillW / 2f, h - pad - m * 0.075f - pillH, cx + pillW / 2f, h - pad - m * 0.075f)
            drawGlassPill(canvas, pRect, if (charging) "FAST CHARGING" else "BATTERY OK", m * 0.038f, if (charging) Color.parseColor("#34D399") else st.c1, st.isWhite, filledAccent = false)
        }
        return bmp
    }

    // #8: Stacked Photos Folder ULTRA (2x2 — Full-Bleed 3-Layer Angled Glass Photo Stack + Minimal Counter Pill)
    fun renderStackedPhotoFolder(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 640)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val uris = getFolderPhotoUris(ctx)
        val idx = if (uris.isNotEmpty()) prefs(ctx).getInt("folder_photo_index", 0) % uris.size else 0

        if (uris.isEmpty()) {
            drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
                val cx = w / 2f; val cy = h * 0.44f
                val cw = m * 0.38f; val ch = m * 0.44f
                for ((rot, ox, oy, al) in listOf(
                    floatArrayOf(-10f, -m * 0.06f, 0f, 95f),
                    floatArrayOf(0f, 0f, 0f, 150f),
                    floatArrayOf(9f, m * 0.06f, 0f, 225f)
                )) {
                    canvas.save()
                    canvas.translate(cx + ox, cy + oy)
                    canvas.rotate(rot)
                    val r = RectF(-cw / 2f, -ch / 2f, cw / 2f, ch / 2f)
                    canvas.drawRoundRect(r, m * 0.05f, m * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(al.toInt(), 15, 29, 58) })
                    canvas.drawRoundRect(r, m * 0.05f, m * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.argb(al.toInt(), 255, 255, 255) })
                    canvas.restore()
                }
                val plusP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.c1; strokeWidth = 5.5f; strokeCap = Paint.Cap.ROUND }
                val pr = m * 0.055f
                canvas.drawLine(cx + m * 0.06f - pr, cy, cx + m * 0.06f + pr, cy, plusP)
                canvas.drawLine(cx + m * 0.06f, cy - pr, cx + m * 0.06f, cy + pr, plusP)

                canvas.drawText("Add Photos in App", cx, h - pad - m * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textSub; textSize = m * 0.050f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
            }
            return bmp
        }

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
            val cx = w / 2f
            val cy = h / 2f
            val cardW = w * 0.80f
            val cardH = h * 0.80f
            val cardR = m * 0.10f

            fun drawDeckLayer(rotDeg: Float, offX: Float, offY: Float, photoUri: String?, scale: Float, borderAl: Int, addGloss: Boolean) {
                if (photoUri == null) return
                canvas.save()
                canvas.translate(cx + offX, cy + offY)
                canvas.rotate(rotDeg)
                canvas.scale(scale, scale)
                val cr = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
                val cp = Path().apply { addRoundRect(cr, cardR, cardR, Path.Direction.CW) }

                canvas.drawRoundRect(RectF(cr.left, cr.top + 12f, cr.right, cr.bottom + 12f), cardR, cardR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(155, 0, 0, 0)
                    maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
                })

                canvas.save()
                canvas.clipPath(cp)
                val photo = loadSampledPhoto(ctx, photoUri, cardW.toInt().coerceAtLeast(360), cardH.toInt().coerceAtLeast(360))
                if (photo != null) {
                    drawCenterCropPhoto(canvas, photo, cr, alpha = 255)
                    photo.recycle()
                }
                if (addGloss) {
                    canvas.drawRect(RectF(cr.left, cr.top, cr.right, cr.top + cardH * 0.25f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, cr.top, 0f, cr.top + cardH * 0.25f, Color.argb(34, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    })
                }
                canvas.restore()

                canvas.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 3.2f
                    color = Color.argb(borderAl, 255, 255, 255)
                })
                canvas.restore()
            }

            if (uris.size >= 3) drawDeckLayer(-7.5f, -m * 0.045f, m * 0.015f, uris[(idx + 2) % uris.size], 0.91f, 120, false)
            if (uris.size >= 2) drawDeckLayer(5.8f, m * 0.042f, m * 0.010f, uris[(idx + 1) % uris.size], 0.95f, 170, false)
            drawDeckLayer(0f, 0f, -m * 0.008f, uris[idx], 1.0f, 235, true)

            if (uris.size > 1) {
                val badgeTxt = "${idx + 1}/${uris.size}"
                val bw = m * 0.165f; val bh = m * 0.082f
                val br = RectF(w - pad - m * 0.07f - bw, h - pad - m * 0.07f - bh, w - pad - m * 0.07f, h - pad - m * 0.07f)
                drawGlassPill(canvas, br, badgeTxt, m * 0.040f, st.c1, isLightCard = false, filledAccent = false)
            }
        }
        return bmp
    }

    // #9: Quote & Photo Card ULTRA (2x2 — FIXES BLANK WHITE PILL + EDITORIAL POSTER TYPOGRAPHY!)
    fun renderQuotePhotoCard(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val photoUri = getWidgetPhotoUri(ctx, "wid_quote_photo")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain

        val qIdx = prefs(ctx).getInt("quote_card_idx", 0) % DEFAULT_QUOTES.size
        val customQ = prefs(ctx).getString("custom_text_wid_quote_photo", "")?.trim().orEmpty()
        val quoteTxt = if (customQ.isNotBlank()) customQ else DEFAULT_QUOTES[qIdx]

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = photoUri, scrimAlpha = 148) { canvas ->
            // Top-Left High-Contrast Frosted Pill (NEVER invisible white!)
            val tagR = RectF(pad + m * 0.075f, pad + m * 0.085f, pad + m * 0.44f, pad + m * 0.165f)
            drawGlassPill(canvas, tagR, "✦ QUOTE", m * 0.036f, st.c1, st.isWhite, filledAccent = false)

            // Decorative subtle quote glyph top-right
            canvas.drawText("”", w - pad - m * 0.08f, pad + m * 0.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(72, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
                textSize = m * 0.24f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.RIGHT
            })

            // Left-aligned Bold Modern Editorial Quote Typography
            val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain
                textSize = m * 0.086f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setShadowLayer(12f, 0f, 3f, Color.argb(145, 0, 0, 0))
            }
            val lines = LiquidGlassWidgetPainter.wrapLines(quoteTxt, qPaint, w - m * 0.20f, maxLines = 4)
            val lineH = m * 0.115f
            val totalH = lines.size * lineH
            var y = (h * 0.53f) - (totalH / 2f) + lineH * 0.72f
            for (ln in lines) {
                canvas.drawText(ln, pad + m * 0.085f, y, qPaint)
                y += lineH
            }

            // Bottom Accent Rule + Tap Micro-Label
            val footY = h - pad - m * 0.092f
            canvas.drawLine(pad + m * 0.085f, footY - m * 0.012f, pad + m * 0.22f, footY - m * 0.012f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 4.2f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(pad + m * 0.085f, 0f, pad + m * 0.22f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            canvas.drawText("TAP FOR NEXT", pad + m * 0.255f, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = m * 0.032f; letterSpacing = 0.12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
        }
        return bmp
    }

    // #10: Hunter Profile & Rank ULTRA (2x2 — Solo Leveling Flagship ID Card!)
    fun renderProfileRankCard(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val bgPhotoUri = getWidgetPhotoUri(ctx, "wid_profile_rank")
        val hasBg = bgPhotoUri.isNotBlank()
        val fgMain = if (hasBg) Color.WHITE else st.textMain
        val fgSub = if (hasBg) Color.parseColor("#E2E8F0") else st.textSub

        val snap = NovaSystemEngine.getSnapshot(ctx)
        val prefs = PrefsManager(ctx)
        val dpUri = prefs.devPhotoUri

        val xpSpan = (snap.rank.nextXp - snap.rank.minXp).coerceAtLeast(1)
        val xpFrac = ((snap.totalXp - snap.rank.minXp).toFloat() / xpSpan.toFloat()).coerceIn(0.06f, 1f)

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = bgPhotoUri, scrimAlpha = 152) { canvas ->
            val leftX = pad + m * 0.075f
            val rightX = w - pad - m * 0.075f

            // Top-Left: Circular DP Avatar with Glowing Halo + Sculpted Mini Golden Crown
            val r = m * 0.165f
            val dpCx = leftX + r + m * 0.01f
            val dpCy = pad + m * 0.125f + r

            canvas.drawCircle(dpCx, dpCy, r * 1.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(dpCx, dpCy, r * 1.28f, Color.argb(95, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            val dpPath = Path().apply { addCircle(dpCx, dpCy, r - 3f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(dpPath)
            val dpBmp = loadSampledPhoto(ctx, dpUri, (r * 2.4f).toInt(), (r * 2.4f).toInt())
            if (dpBmp != null) {
                drawCenterCropPhoto(canvas, dpBmp, RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r))
                dpBmp.recycle()
            } else {
                canvas.drawRect(RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(dpCx - r, dpCy - r, dpCx + r, dpCy + r, Color.parseColor("#112D56"), Color.parseColor("#050D1E"), Shader.TileMode.CLAMP)
                })
                val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = r * 0.85f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val fmI = initP.fontMetrics
                canvas.drawText(snap.playerName.take(1).uppercase(Locale.ENGLISH), dpCx, dpCy - (fmI.ascent + fmI.descent) / 2f, initP)
            }
            canvas.restore()

            canvas.drawCircle(dpCx, dpCy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.011f
                shader = LinearGradient(dpCx - r, dpCy - r, dpCx + r, dpCy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Golden Crown perched cleanly above DP
            val crS = m * 0.042f
            val crY = dpCy - r - crS * 0.58f
            val cr = Path().apply {
                moveTo(dpCx - crS * 0.95f, crY + crS * 0.45f); lineTo(dpCx - crS * 1.1f, crY - crS * 0.45f)
                lineTo(dpCx - crS * 0.38f, crY + crS * 0.06f); lineTo(dpCx, crY - crS * 0.72f)
                lineTo(dpCx + crS * 0.38f, crY + crS * 0.06f); lineTo(dpCx + crS * 1.1f, crY - crS * 0.45f)
                lineTo(dpCx + crS * 0.95f, crY + crS * 0.45f); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(dpCx - crS, crY - crS, dpCx + crS, crY + crS, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })

            // Top-Right: Frosted Obsidian Rank Crest Pod (Rank Letter + Coins!)
            val podL = dpCx + r + m * 0.055f
            val podRect = RectF(podL, dpCy - r, rightX, dpCy + r)
            canvas.drawRoundRect(podRect, m * 0.065f, m * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(155, 6, 13, 28)
            })
            canvas.drawRoundRect(podRect, m * 0.065f, m * 0.065f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.0f
                shader = LinearGradient(podRect.left, podRect.top, podRect.right, podRect.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val rkP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = m * 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                setShadowLayer(10f, 0f, 0f, st.c1)
            }
            val fmR = rkP.fontMetrics
            canvas.drawText(snap.rank.code, podRect.centerX(), (podRect.top + podRect.height() * 0.42f) - (fmR.ascent + fmR.descent) / 2f, rkP)
            canvas.drawText("${snap.coins} C", podRect.centerX(), podRect.bottom - m * 0.042f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDE047"); textSize = m * 0.044f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Middle: Bold Player Name + Hunter Title
            val nameY = dpCy + r + m * 0.115f
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = m * 0.072f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(snap.playerName, nameP, rightX - leftX), leftX, nameY, nameP)

            val subTitle = snap.equippedTitle.uppercase(Locale.ENGLISH)
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = m * 0.036f; letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(subTitle, subP, rightX - leftX), leftX, nameY + m * 0.056f, subP)

            // Bottom: Glowing XP Progress Bar + Stats Footer
            val barY = h - pad - m * 0.145f
            val barH = m * 0.022f
            val barR = RectF(leftX, barY, rightX, barY + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) })
            val fillEnd = barR.left + barR.width() * xpFrac
            canvas.drawRoundRect(RectF(barR.left, barR.top, fillEnd, barR.bottom), barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(barR.left, 0f, barR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(fillEnd, barR.centerY(), barH * 0.65f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val footY = h - pad - m * 0.062f
            val footP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = m * 0.040f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("${snap.totalXp} XP", leftX, footY, footP)
            footP.textAlign = Paint.Align.RIGHT
            canvas.drawText("${snap.streakDays}d Streak", rightX, footY, footP)
        }
        return bmp
    }
}

// ================= 10 SEPARATE ASPECT-AWARE ANDROID APP WIDGET PROVIDERS =================

class CyberFlipClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, CyberFlipClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderCyberFlipClock(ctx, wDp, hDp), WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11001 + id))
        }
    }
}

class OrbitalSkyClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, OrbitalSkyClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderOrbitalSkyClock(ctx, wDp, hDp), WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11101 + id))
        }
    }
}

class RoyalGreetingBannerWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, RoyalGreetingBannerWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 160)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderRoyalGreetingBanner(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11201 + id))
        }
    }
}

class WeeklyCalendarStripWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED || a == Intent.ACTION_TIME_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, WeeklyCalendarStripWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderWeeklyCalendarStrip(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11301 + id))
        }
    }
}

class ExamHourglassWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ExamHourglassWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderExamHourglassHud(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11401 + id))
        }
    }
}

class DeviceMonitorHudWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, DeviceMonitorHudWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 320, 96)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderDeviceMonitorHud(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11501 + id))
        }
    }
}

class BatteryPulseRingWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, BatteryPulseRingWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderBatteryPulseRing(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11601 + id))
        }
    }
}

class StackedPhotoFolderWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaPremiumWidgetsHub.ACTION_CYCLE_PHOTO_FOLDER -> NovaPremiumWidgetsHub.cycleFolderPhoto(context)
            BootReceiver.ACTION_REFRESH_WIDGETS -> updateAll(context)
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, StackedPhotoFolderWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
            val pi = if (NovaPremiumWidgetsHub.getFolderPhotoUris(ctx).isEmpty()) {
                WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11701 + id)
            } else {
                PendingIntent.getBroadcast(
                    ctx, 11701 + id,
                    Intent(ctx, StackedPhotoFolderWidgetProvider::class.java).apply { action = NovaPremiumWidgetsHub.ACTION_CYCLE_PHOTO_FOLDER },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderStackedPhotoFolder(ctx, wDp, hDp), pi)
        }
    }
}

class QuotePhotoCardWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            NovaPremiumWidgetsHub.ACTION_CYCLE_QUOTE_CARD -> NovaPremiumWidgetsHub.cycleQuoteCard(context)
            BootReceiver.ACTION_REFRESH_WIDGETS -> updateAll(context)
        }
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, QuotePhotoCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
            val pi = PendingIntent.getBroadcast(
                ctx, 11801 + id,
                Intent(ctx, QuotePhotoCardWidgetProvider::class.java).apply { action = NovaPremiumWidgetsHub.ACTION_CYCLE_QUOTE_CARD },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderQuotePhotoCard(ctx, wDp, hDp), pi)
        }
    }
}

class ProfileRankCardWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ProfileRankCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle? = null) {
            val (wDp, hDp) = NovaPremiumWidgetsHub.resolveWidgetDims(mgr, id, opts, 168, 168)
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderProfileRankCard(ctx, wDp, hDp), WidgetRefreshHelper.buildMainPendingIntent(ctx, NovaSystemEngine.ACTION_OPEN_SYSTEM, 11901 + id))
        }
    }
}

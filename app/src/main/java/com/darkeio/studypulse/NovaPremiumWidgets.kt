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
 * NovaPremiumWidgets v5.0 — True Apple iOS 26 Liquid Glass & Editorial Flagship Edition
 *
 * - ZERO muddy dark-black boxes! Defaults to Crystal Liquid Glass (translucent iOS 26 dock refraction),
 *   plus Frosted White, Vibrant Aurora, and 0% Transparent (NO BG) modes in Widget Colour Studio!
 * - Stacked Photos Folder uses a 100% TRANSPARENT outer canvas — full-bleed fanned photo deck with real shadows!
 * - Device Monitor redesigned with iOS Batteries-style 4 circular mini-gauges!
 * - Weekly Calendar redesigned with Fantastical-style tall glowing active-day capsule!
 * - Quote Card redesigned with Pinterest/Editorial left-aligned typography & accent highlight!
 * - Hunter Profile redesigned with zero empty dead space: DP + Giant Rank Crest + XP Bar!
 * - Exact Aspect-Ratio Locking via AppWidgetManager.getAppWidgetOptions + onAppWidgetOptionsChanged!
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
            desc = "Liquid-glass mechanical split flip tiles + date pill & live weather",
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
            desc = "60-tick precision horology ring + glowing tip orb + weather capsule",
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
            desc = "Editorial magazine greeting + luxury name typography + optional photo",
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
            desc = "iOS Fantastical 7-day strip with tall glowing today capsule",
            costCoins = 50,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = WeeklyCalendarStripWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_exam_hourglass",
            title = "Exam Countdown Ring",
            sizeTag = "4×1",
            desc = "Apple Fitness-style days ring + glowing progress bar & target date",
            costCoins = 60,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = ExamHourglassWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_device_monitor",
            title = "Device Monitor Rings",
            sizeTag = "4×1",
            desc = "iOS Batteries-style 4 circular gauges: Battery, Storage, RAM & 5G",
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
            desc = "WatchOS circular dial with inner ticks, luminous arc & charging status",
            costCoins = 45,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = false,
            isMultiPhotoFolder = false,
            supportsCustomText = false,
            providerClass = BatteryPulseRingWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_photo_folder",
            title = "Floating Photo Stack",
            sizeTag = "2×2",
            desc = "100% transparent floating 3-card photo stack — ZERO black box, tap to flip!",
            costCoins = 85,
            rarity = NovaSystemEngine.RarityTier.EPIC,
            supportsPhoto = true,
            isMultiPhotoFolder = true,
            supportsCustomText = false,
            providerClass = StackedPhotoFolderWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_quote_photo",
            title = "Editorial Quote Card",
            sizeTag = "2×2",
            desc = "Modern poster typography with accent highlight & optional photo backdrop",
            costCoins = 60,
            rarity = NovaSystemEngine.RarityTier.RARE,
            supportsPhoto = true,
            isMultiPhotoFolder = false,
            supportsCustomText = true,
            providerClass = QuotePhotoCardWidgetProvider::class.java
        ),
        PremiumWidgetSpec(
            id = "wid_profile_rank",
            title = "Hunter Profile Card",
            sizeTag = "2×2",
            desc = "Circular DP + Giant Rank Crest + Coins + live XP progress bar",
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

    // ================= EXACT ASPECT-RATIO RESOLVER (ZERO STRETCHING!) =================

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
        val ratio = (wDp.toFloat() / hDp.coerceAtLeast(1).toFloat()).coerceIn(0.68f, 4.4f)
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

    private val DEFAULT_QUOTES = listOf(
        "Discipline Beats Motivation.",
        "Better Things Are Coming.",
        "Work Quietly. Shock Everyone.",
        "Dream. Learn. Achieve.",
        "Stay Locked In — 85%+ Is Yours.",
        "Small Daily Wins Build Greatness."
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
        val isLight: Boolean,
        val surface: String,
        val textMain: Int,
        val textSub: Int,
        val chipBg: Int,
        val chipStroke: Int,
        val shadowCol: Int,
        val effId: String,
        val cfg: NovaWidgetEffectsEngine.WidgetColorConfig
    )

    internal fun resolveStyle(ctx: Context): StylePack {
        val effId = try { NovaSystemEngine.getActiveWidgetEffectId(ctx) } catch (_: Throwable) { "none" }
        val cfg = NovaWidgetEffectsEngine.getWidgetColorConfig(ctx)
        val surface = if (effId == "snow_white_frost") "frost_white" else cfg.surfaceStyle
        val isLight = surface == "frost_white"
        val (c1, c2) = NovaWidgetEffectsEngine.resolveAccentPair(
            ctx,
            Color.parseColor("#38BDF8"),
            Color.parseColor("#A78BFA")
        )
        return StylePack(
            c1 = c1,
            c2 = c2,
            isLight = isLight,
            surface = surface,
            textMain = if (isLight) Color.parseColor("#0F172A") else Color.WHITE,
            textSub = if (isLight) Color.parseColor("#475569") else Color.parseColor("#E2E8F0"),
            chipBg = if (isLight) Color.argb(30, 15, 23, 42) else Color.argb(46, 255, 255, 255),
            chipStroke = if (isLight) Color.argb(42, 15, 23, 42) else Color.argb(85, 255, 255, 255),
            shadowCol = if (isLight) Color.TRANSPARENT else Color.argb(150, 0, 0, 0),
            effId = effId,
            cfg = cfg
        )
    }

    private fun Paint.applyReadableShadow(sp: StylePack, radius: Float = 8f, dy: Float = 2f) {
        if (!sp.isLight) setShadowLayer(radius, 0f, dy, sp.shadowCol)
    }

    /**
     * TRUE iOS 26 LIQUID GLASS SHELL (NO MUDDY BLACK BOX!):
     * - "liquid_glass" (Default): Crystal clear frosted glass matching iOS 26 dock! Soft translucent tint +
     *   optical specular refraction rim (bright white top-left & bottom-right highlights fading at mid-sides).
     * - "frost_white": Airy pearl-white Apple frost glass with deep charcoal ink typography!
     * - "aurora": Rich colorful mesh gradient (Indigo + Electric Blue + Violet/Teal glow — never flat black!).
     * - "transparent": 0% background box! Pure floating design directly over wallpaper!
     */
    internal fun drawLiquidGlassShell(
        ctx: Context,
        c: Canvas,
        rect: RectF,
        radius: Float,
        sp: StylePack,
        photoUri: String? = null,
        scrimAlpha: Int = 128,
        drawContent: (Canvas) -> Unit
    ) {
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val bgPhoto = loadSampledPhoto(ctx, photoUri, rect.width().toInt().coerceAtLeast(320), rect.height().toInt().coerceAtLeast(240))

        // 1. Background Surface Fill (only when not transparent, or when photo is attached)
        if (bgPhoto != null) {
            c.save()
            c.clipPath(clip)
            drawCenterCropPhoto(c, bgPhoto, rect, alpha = 250)
            bgPhoto.recycle()
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(
                        Color.argb((scrimAlpha - 35).coerceAtLeast(45), 6, 10, 22),
                        Color.argb(scrimAlpha.coerceAtMost(185), 6, 10, 22),
                        Color.argb((scrimAlpha + 30).coerceAtMost(215), 4, 8, 18)
                    ),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
            })
            c.restore()
        } else {
            when (sp.surface) {
                "transparent" -> Unit // 100% pure floating over wallpaper!
                "frost_white" -> {
                    val op = sp.cfg.glassOpacityPct.coerceAtLeast(64)
                    c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            intArrayOf(
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#FFFFFF"), op),
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#F1F7FF"), op),
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#E6F0FF"), op)
                            ),
                            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
                        )
                    })
                }
                "aurora" -> {
                    val op = sp.cfg.glassOpacityPct.coerceAtLeast(58)
                    c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            intArrayOf(
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#1E295E"), op),
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#13335C"), op),
                                NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#351D5E"), op)
                            ),
                            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                        )
                    })
                }
                else -> {
                    // iOS 26 CRYSTAL LIQUID GLASS: Translucent smoky-clear frosted glass (NEVER muddy black!)
                    val op = sp.cfg.glassOpacityPct.coerceIn(6, 95)
                    val topWhiteAl = ((op * 0.65f) + 22f).toInt().coerceIn(24, 95)
                    val midTintAl = ((op * 1.45f) + 22f).toInt().coerceIn(30, 178)
                    val botTintAl = ((op * 1.65f) + 26f).toInt().coerceIn(34, 195)
                    c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            intArrayOf(
                                Color.argb(topWhiteAl, 255, 255, 255),
                                Color.argb(midTintAl, 24, 38, 64),
                                Color.argb(botTintAl, 16, 26, 48)
                            ),
                            floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP
                        )
                    })
                }
            }
        }

        c.save()
        c.clipPath(clip)

        // 2. Subtle Chromatic Ambient Glow (soft pastel-luminous corner caustics — never garish)
        if (bgPhoto == null && sp.surface != "transparent") {
            val gA = ((sp.cfg.glowPct * (if (sp.isLight) 42 else 56)) / 100).coerceIn(0, 62)
            if (gA > 4) {
                val rG = maxOf(rect.width(), rect.height()) * 0.56f
                c.drawCircle(rect.left + rect.width() * 0.12f, rect.top + rect.height() * 0.15f, rG, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.12f, rect.top + rect.height() * 0.15f, rG,
                        Color.argb(gA, Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
                c.drawCircle(rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.12f, rG * 0.85f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.12f, rG * 0.85f,
                        Color.argb((gA * 0.85f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
            }

            // Ultra-delicate top optical glass sheen (curved specular reflection, NOT harsh white rectangle!)
            c.drawOval(
                RectF(rect.left - rect.width() * 0.1f, rect.top - rect.height() * 0.55f, rect.right + rect.width() * 0.1f, rect.top + rect.height() * 0.32f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, rect.top, 0f, rect.top + rect.height() * 0.32f,
                        Color.argb(if (sp.isLight) 65 else 34, 255, 255, 255),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                }
            )
        }

        // 3. Universal Particle Effects Layer (drawn softly behind main text!)
        if (sp.effId != "none" && sp.effId.isNotBlank()) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = sp.effId,
                isWhiteBg = sp.isLight && bgPhoto == null,
                animPhase = 0f
            )
            c.restore()
        }

        // 4. Foreground Widget Typography & Graphics
        drawContent(c)
        c.restore()

        // 5. Optical iOS 26 Liquid Glass Specular Refraction Rim (thin bright diagonal highlight!)
        if (sp.surface != "transparent" || bgPhoto != null) {
            val rimW = (minOf(rect.width(), rect.height()) * 0.0046f).coerceIn(1.6f, 2.5f)
            c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = rimW
                this.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        Color.argb(if (sp.isLight) 235 else 210, 255, 255, 255),
                        Color.argb(if (sp.isLight) 70 else 58, 255, 255, 255),
                        Color.argb(if (sp.isLight) 85 else 75, Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                        Color.argb(if (sp.isLight) 200 else 175, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f), Shader.TileMode.CLAMP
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
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to "Fast"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G" to "Active"
                    else -> "NET" to "Active"
                }
            } else {
                "NET" to "Active"
            }
        } catch (_: Throwable) {
            "5G" to "Active"
        }
    }

    // ================= 10 FLAGSHIP iOS 26 LIQUID GLASS & EDITORIAL WIDGETS =================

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

    // #1: Cyber Flip Clock (4x2 — Liquid Glass Dual Mechanical Flip Tiles + Crisp Weather Pill)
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

        drawLiquidGlassShell(ctx, c, rect, 58f * sc, st) { canvas ->
            val leftW = w * 0.66f
            val tileGap = 18f * sc
            val tileW = ((leftW - 76f * sc - tileGap) / 2f).coerceAtMost(254f * sc)
            val tileH = (h - pad * 2f - 72f * sc).coerceAtMost(310f * sc)
            val startX = pad + 34f * sc
            val tileTop = (h - tileH) / 2f

            val t1 = RectF(startX, tileTop, startX + tileW, tileTop + tileH)
            val t2 = RectF(startX + tileW + tileGap, tileTop, startX + tileW * 2f + tileGap, tileTop + tileH)

            for ((idx, pair) in listOf(t1 to hrStr, t2 to minStr).withIndex()) {
                val (tr, numTxt) = pair
                // Soft drop shadow
                canvas.drawRoundRect(RectF(tr.left, tr.top + 8f * sc, tr.right, tr.bottom + 8f * sc), 32f * sc, 32f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(if (st.isLight) 42 else 110, 0, 0, 0)
                })
                // Frosted mechanical card fill (light frosted on Frost White, smoked crystal on Liquid Glass)
                canvas.drawRoundRect(tr, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = if (st.isLight) {
                        LinearGradient(
                            tr.left, tr.top, tr.left, tr.bottom,
                            intArrayOf(Color.parseColor("#FAFFFFFF"), Color.parseColor("#E6EBF5"), Color.parseColor("#F5FFFFFF")),
                            floatArrayOf(0f, 0.50f, 1f), Shader.TileMode.CLAMP
                        )
                    } else {
                        LinearGradient(
                            tr.left, tr.top, tr.left, tr.bottom,
                            intArrayOf(Color.argb(175, 22, 34, 58), Color.argb(195, 10, 18, 34), Color.argb(185, 16, 26, 46)),
                            floatArrayOf(0f, 0.49f, 1f), Shader.TileMode.CLAMP
                        )
                    }
                })
                // Crisp specular glass rim on each tile
                canvas.drawRoundRect(tr, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.8f * sc
                    color = if (st.isLight) Color.argb(120, 148, 163, 184) else Color.argb(115, 255, 255, 255)
                })

                val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textMain
                    textSize = (tileH * 0.62f).coerceAtMost(tileW * 0.74f)
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = np.fontMetrics
                canvas.drawText(numTxt, tr.centerX(), tr.centerY() - (fm.ascent + fm.descent) / 2f, np)

                // Mechanical flip split crease + subtle metallic hinge pins
                canvas.drawLine(tr.left + 3f * sc, tr.centerY(), tr.right - 3f * sc, tr.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (st.isLight) Color.argb(70, 15, 23, 42) else Color.argb(195, 2, 6, 16)
                    strokeWidth = 3.8f * sc
                })
                val pinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 148, 163, 184) }
                canvas.drawRoundRect(RectF(tr.left + 6f * sc, tr.centerY() - 9f * sc, tr.left + 12f * sc, tr.centerY() + 9f * sc), 3f * sc, 3f * sc, pinP)
                canvas.drawRoundRect(RectF(tr.right - 12f * sc, tr.centerY() - 9f * sc, tr.right - 6f * sc, tr.centerY() + 9f * sc), 3f * sc, 3f * sc, pinP)

                if (idx == 1) {
                    canvas.drawText(ampm, tr.right - 18f * sc, tr.bottom - 16f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.c1; textSize = 21f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
                    })
                }
            }

            // Right Weather & Date Editorial Column
            val rx = t2.right + 28f * sc
            val rCenter = (rx + w - pad - 18f * sc) / 2f
            val rightW = (w - pad - 18f * sc) - rx

            // Compact Date Capsule at top
            val dPill = RectF(rx, tileTop, w - pad - 24f * sc, tileTop + 44f * sc)
            canvas.drawRoundRect(dPill, 22f * sc, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.chipBg })
            canvas.drawRoundRect(dPill, 22f * sc, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.2f * sc; color = st.chipStroke
            })
            val dpP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 18.5f * sc; letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                applyReadableShadow(st, 6f, 1.5f)
            }
            val fmD = dpP.fontMetrics
            canvas.drawText(dateStr, dPill.centerX(), dPill.centerY() - (fmD.ascent + fmD.descent) / 2f, dpP)

            // Weather Icon + Big Temperature + Condition cleanly stacked
            val icSz = 104f * sc
            val icTop = dPill.bottom + 14f * sc
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(rCenter - icSz / 2f, icTop, rCenter + icSz / 2f, icTop + icSz), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            canvas.drawText(if (weather != null) "${weather.tempC}°" else "19°", rCenter, icTop + icSz + 52f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 60f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                applyReadableShadow(st, 10f, 3f)
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            val cPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 22f * sc; textAlign = Paint.Align.CENTER
                applyReadableShadow(st, 6f, 2f)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(desc, cPaint, rightW), rCenter, tileTop + tileH - 10f * sc, cPaint)
        }
        return bmp
    }

    // #2: Orbital Sky Clock (4x2 — Precision 60-Tick Horology Dial + Glowing Tip Orb + Frosted Weather Capsule)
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
        val dayWord = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now)
        val dateLong = SimpleDateFormat("d MMMM", Locale.ENGLISH).format(now)
        val minFrac = (cal.get(Calendar.MINUTE) / 60f).coerceIn(0.06f, 1f)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawLiquidGlassShell(ctx, c, rect, 60f * sc, st, photoUri = photoUri, scrimAlpha = 126) { canvas ->
            val r = (h * 0.34f).coerceAtMost(w * 0.19f)
            val cx = pad + r + 48f * sc
            val cy = h / 2f

            // Subtle frosted watch dial disc
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight && !hasPhoto) Color.argb(145, 255, 255, 255) else Color.argb(110, 8, 16, 32)
            })

            // 60 Precision Watch Bezel Ticks around inner perimeter!
            val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
            for (i in 0 until 60) {
                val ang = Math.toRadians(i * 6.0 - 90.0)
                val isMajor = i % 5 == 0
                val rOut = r - 11f * sc
                val rIn = rOut - (if (isMajor) 12f else 6f) * sc
                tickP.strokeWidth = (if (isMajor) 2.6f else 1.3f) * sc
                tickP.color = if (st.isLight && !hasPhoto) {
                    Color.argb(if (isMajor) 140 else 65, 15, 23, 42)
                } else {
                    Color.argb(if (isMajor) 175 else 70, 255, 255, 255)
                }
                canvas.drawLine(
                    cx + (rIn * cos(ang)).toFloat(), cy + (rIn * sin(ang)).toFloat(),
                    cx + (rOut * cos(ang)).toFloat(), cy + (rOut * sin(ang)).toFloat(), tickP
                )
            }

            // Luminous Minute Progress Arc + Glowing Tip Orb
            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 5f * sc
                color = if (st.isLight && !hasPhoto) Color.argb(45, 15, 23, 42) else Color.argb(55, 255, 255, 255)
            })
            val sweepDeg = 360f * minFrac
            canvas.drawArc(arcR, -90f, sweepDeg, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val tipRad = Math.toRadians((sweepDeg - 90f).toDouble())
            val txOrb = cx + (r * cos(tipRad)).toFloat()
            val tyOrb = cy + (r * sin(tipRad)).toFloat()
            canvas.drawCircle(txOrb, tyOrb, 13f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(txOrb, tyOrb, 13f * sc, Color.argb(180, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(txOrb, tyOrb, 5.2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = r * 0.56f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                if (hasPhoto || !st.isLight) setShadowLayer(8f, 0f, 2f, Color.argb(140, 0, 0, 0))
            }
            val fm = tp.fontMetrics
            canvas.drawText(timeStr, cx, (cy - r * 0.08f) - (fm.ascent + fm.descent) / 2f, tp)
            canvas.drawText(ampm, cx, cy + r * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = r * 0.21f; letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Right Editorial Date + Frosted Weather Capsule
            val rx = cx + r + 52f * sc
            val rightEdge = w - pad - 36f * sc

            canvas.drawText(dayWord, rx, h * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 26f * sc; letterSpacing = 0.05f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (hasPhoto || !st.isLight) setShadowLayer(6f, 0f, 2f, Color.argb(130, 0, 0, 0))
            })
            canvas.drawText(dateLong, rx, h * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 44f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (hasPhoto || !st.isLight) setShadowLayer(10f, 0f, 3f, Color.argb(145, 0, 0, 0))
            })

            // Frosted Weather Capsule Card
            val capR = RectF(rx, h * 0.52f, rightEdge, h * 0.80f)
            canvas.drawRoundRect(capR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight && !hasPhoto) Color.argb(120, 255, 255, 255) else Color.argb(58, 255, 255, 255)
            })
            canvas.drawRoundRect(capR, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.4f * sc
                color = if (st.isLight && !hasPhoto) Color.argb(80, 148, 163, 184) else Color.argb(95, 255, 255, 255)
            })

            val icS = (capR.height() * 0.78f)
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(capR.left + 16f * sc, capR.centerY() - icS / 2f, capR.left + 16f * sc + icS, capR.centerY() + icS / 2f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            val wxX = capR.left + icS + 28f * sc
            canvas.drawText(if (weather != null) "${weather.tempC}°C" else "19°C", wxX, capR.centerY() + 2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 40f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgSub; textSize = 22f * sc }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(desc, dP, capR.right - wxX - 14f * sc), wxX, capR.bottom - 18f * sc, dP)
        }
        return bmp
    }

    // #3: Royal Greeting Banner (4x2 — Editorial Lockscreen Poster + Optional Photo!)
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
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val prefs = PrefsManager(ctx)
        val fullName = WidgetRefreshHelper.resolveFullUserName(ctx, prefs)
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetWord = when (hr) {
            in 5..11 -> "GOOD MORNING"
            in 12..16 -> "GOOD AFTERNOON"
            in 17..20 -> "GOOD EVENING"
            else -> "GOOD NIGHT"
        }
        val tagline = getCustomText(ctx, "wid_royal_greeting", "DREAM  •  LEARN  •  ACHIEVE").uppercase(Locale.ENGLISH)

        drawLiquidGlassShell(ctx, c, rect, 58f * sc, st, photoUri = photoUri, scrimAlpha = 130) { canvas ->
            val cx = w / 2f

            // Top Frosted Greeting Capsule with refined mini sparkle-crown
            val greetP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 21f * sc; letterSpacing = 0.22f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val gTxt = "✦  $greetWord  ✦"
            val gw = (greetP.measureText(gTxt) + 54f * sc).coerceIn(220f * sc, w - 120f * sc)
            val gh = 46f * sc
            val gRect = RectF(cx - gw / 2f, pad + 44f * sc, cx + gw / 2f, pad + 44f * sc + gh)
            canvas.drawRoundRect(gRect, gh / 2f, gh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight && !hasPhoto) Color.argb(120, 255, 255, 255) else Color.argb(56, 255, 255, 255)
            })
            canvas.drawRoundRect(gRect, gh / 2f, gh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.4f * sc; color = st.chipStroke
            })
            val fmG = greetP.fontMetrics
            canvas.drawText(gTxt, cx, gRect.centerY() - (fmG.ascent + fmG.descent) / 2f, greetP)

            // Large Expressive Name Typography
            val sigTf = CyberWidgetRenderer.loadSafeFont(ctx, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sigTf; textSize = 94f * sc; textAlign = Paint.Align.CENTER
                if (st.isLight && !hasPhoto) {
                    shader = LinearGradient(w * 0.2f, 0f, w * 0.8f, 0f, Color.parseColor("#0F172A"), st.c1, Shader.TileMode.CLAMP)
                } else {
                    shader = LinearGradient(w * 0.2f, h * 0.35f, w * 0.8f, h * 0.65f, intArrayOf(Color.WHITE, Color.parseColor("#FEF9C3"), Color.WHITE), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                    setShadowLayer(16f * sc, 0f, 4f * sc, Color.argb(175, 0, 0, 0))
                }
            }
            while (nameP.measureText(fullName) > w - 108f * sc && nameP.textSize > 42f * sc) nameP.textSize -= 2f
            val fmN = nameP.fontMetrics
            canvas.drawText(fullName, cx, h * 0.55f - (fmN.ascent + fmN.descent) / 2f, nameP)

            // Minimal Accent Rule + Tracked Tagline
            val ruleW = 110f * sc
            val ruleY = h * 0.72f
            canvas.drawLine(cx - ruleW / 2f, ruleY, cx + ruleW / 2f, ruleY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 3.2f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(cx - ruleW / 2f, 0f, cx + ruleW / 2f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val tagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 21f * sc; letterSpacing = 0.18f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                if (hasPhoto || !st.isLight) setShadowLayer(8f, 0f, 2f, Color.argb(150, 0, 0, 0))
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(tagline, tagP, w - 120f * sc), cx, h - pad - 44f * sc, tagP)
        }
        return bmp
    }

    // #4: Weekly Calendar Strip (4x1 — iOS Fantastical Style with Tall Glowing Today Capsule!)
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
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val monthStr = SimpleDateFormat("MMMM", Locale.ENGLISH).format(cal.time)
        val yearStr = SimpleDateFormat("yyyy", Locale.ENGLISH).format(cal.time)
        val todayTag = SimpleDateFormat("EEE • d", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)
        val weekStart = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
        val dayLabels = arrayOf("S", "M", "T", "W", "T", "F", "S")

        drawLiquidGlassShell(ctx, c, rect, 50f * sc, st, photoUri = photoUri, scrimAlpha = 135) { canvas ->
            // Header: Bold Month + Light Year on Left, Accent Capsule on Right
            val headY = pad + 56f * sc
            val mPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 36f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (hasPhoto || !st.isLight) setShadowLayer(8f, 0f, 2f, Color.argb(140, 0, 0, 0))
            }
            canvas.drawText(monthStr, pad + 40f * sc, headY, mPaint)
            val mW = mPaint.measureText(monthStr)
            canvas.drawText(" $yearStr", pad + 40f * sc + mW, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 32f * sc; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            })

            val pillTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 21f * sc; letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val pw = pillTxtP.measureText(todayTag) + 34f * sc
            val ph = 38f * sc
            val pRect = RectF(w - pad - 38f * sc - pw, headY - 30f * sc, w - pad - 38f * sc, headY - 30f * sc + ph)
            canvas.drawRoundRect(pRect, ph / 2f, ph / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(pRect.left, 0f, pRect.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val fmP = pillTxtP.fontMetrics
            canvas.drawText(todayTag, pRect.centerX(), pRect.centerY() - (fmP.ascent + fmP.descent) / 2f, pillTxtP)

            // 7 Crisp Columns with Tall Vertical Active-Day Capsule (iOS Fantastical Look!)
            val colStep = (w - pad * 2f - 52f * sc) / 7f
            val tmp = weekStart.clone() as Calendar
            val capTop = headY + 26f * sc
            val capBot = h - pad - 22f * sc
            val dayLblY = capTop + 44f * sc
            val numY = capBot - 38f * sc

            for (i in 0 until 7) {
                val cx = pad + 26f * sc + colStep * i + colStep / 2f
                val dNum = tmp.get(Calendar.DAY_OF_MONTH)
                val isToday = dNum == todayDay && tmp.get(Calendar.MONTH) == cal.get(Calendar.MONTH)

                if (isToday) {
                    val capW = (colStep * 0.72f).coerceIn(72f * sc, 96f * sc)
                    val todayCap = RectF(cx - capW / 2f, capTop, cx + capW / 2f, capBot)
                    canvas.drawRoundRect(todayCap, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(todayCap.left, todayCap.top, todayCap.right, todayCap.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
                    })
                    canvas.drawRoundRect(todayCap, 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 2f * sc; color = Color.argb(175, 255, 255, 255)
                    })
                    // Tiny dot beneath today's number
                    canvas.drawCircle(cx, capBot - 15f * sc, 4.2f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }

                canvas.drawText(dayLabels[i], cx, dayLblY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.argb(230, 255, 255, 255) else fgSub
                    textSize = 25f * sc
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    if (!isToday && (hasPhoto || !st.isLight)) setShadowLayer(6f, 0f, 1.5f, Color.argb(120, 0, 0, 0))
                })

                val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.WHITE else fgMain
                    textSize = if (isToday) 42f * sc else 38f * sc
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    if (!isToday && (hasPhoto || !st.isLight)) setShadowLayer(8f, 0f, 2f, Color.argb(145, 0, 0, 0))
                }
                canvas.drawText(dNum.toString(), cx, numY, numP)
                tmp.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return bmp
    }

    // #5: Exam Countdown Ring (4x1 — Apple Fitness Style Ring + Glowing Days Counter + Thick Bar!)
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

        drawLiquidGlassShell(ctx, c, rect, 54f * sc, st) { canvas ->
            // Left Chunky Apple-Fitness Progress Ring with BIG Days Count Inside!
            val r = (h * 0.34f).coerceAtMost(94f * sc)
            val cx = pad + r + 36f * sc
            val cy = h / 2f

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight) Color.argb(140, 255, 255, 255) else Color.argb(85, 8, 16, 32)
            })
            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 11f * sc
                color = if (st.isLight) Color.argb(38, 15, 23, 42) else Color.argb(46, 255, 255, 255)
            })
            val sweep = (360f * pct / 100f).coerceAtLeast(24f)
            canvas.drawArc(arcR, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 11.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val tipRad = Math.toRadians((sweep - 90f).toDouble())
            canvas.drawCircle(cx + (r * cos(tipRad)).toFloat(), cy + (r * sin(tipRad)).toFloat(), 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val bigNumP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = r * 0.72f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                applyReadableShadow(st, 8f, 2f)
            }
            val fmN = bigNumP.fontMetrics
            canvas.drawText(daysLeft.toString(), cx, (cy - r * 0.10f) - (fmN.ascent + fmN.descent) / 2f, bigNumP)
            canvas.drawText("DAYS", cx, cy + r * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = r * 0.22f; letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Right Info Block
            val tx = cx + r + 38f * sc
            val rightEdge = w - pad - 42f * sc

            // Accent Pill Tag
            val tagTxt = "NEXT EXAM"
            val tagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 18f * sc; letterSpacing = 0.12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val tw = tagP.measureText(tagTxt) + 28f * sc
            val th = 32f * sc
            val tagR = RectF(tx, h * 0.16f, tx + tw, h * 0.16f + th)
            canvas.drawRoundRect(tagR, th / 2f, th / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(tagR.left, 0f, tagR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val fmT = tagP.fontMetrics
            canvas.drawText(tagTxt, tagR.centerX(), tagR.centerY() - (fmT.ascent + fmT.descent) / 2f, tagP)

            canvas.drawText(prefs.getFormattedExamDate(), rightEdge, tagR.centerY() + 7f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 22f * sc; textAlign = Paint.Align.RIGHT
                applyReadableShadow(st, 6f, 1.5f)
            })

            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 42f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                applyReadableShadow(st, 10f, 3f)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(prefs.boardExamTitle, titleP, rightEdge - tx), tx, h * 0.56f, titleP)

            // Thick Pill Progress Bar + Right Percentage
            val pctP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 25f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
                applyReadableShadow(st, 6f, 1.5f)
            }
            val pctTxt = "$pct%"
            val pctW = pctP.measureText(pctTxt) + 18f * sc
            val barH = 16f * sc
            val barTop = h * 0.72f
            val barR = RectF(tx, barTop, rightEdge - pctW, barTop + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight) Color.argb(36, 15, 23, 42) else Color.argb(50, 255, 255, 255)
            })
            val fillR = RectF(barR.left, barR.top, barR.left + barR.width() * (pct / 100f).coerceAtLeast(0.06f), barR.bottom)
            canvas.drawRoundRect(fillR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(fillR.left, 0f, fillR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val fmPct = pctP.fontMetrics
            canvas.drawText(pctTxt, rightEdge, barR.centerY() - (fmPct.ascent + fmPct.descent) / 2f, pctP)
        }
        return bmp
    }

    // #6: Device Monitor Rings (4x1 — APPLE BATTERIES WIDGET STYLE: 4 CRISP CIRCULAR MINI-GAUGES!)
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
        val (netTitle, _) = readNetworkLabel(ctx)

        drawLiquidGlassShell(ctx, c, rect, 52f * sc, st) { canvas ->
            val gauges = listOf(
                Triple("$batPct%", if (charging) "Charging" else "Battery", Color.parseColor(if (batPct <= 15 && !charging) "#FB7185" else "#34D399") to batPct),
                Triple("$storPct%", "Storage", Color.parseColor("#38BDF8") to storPct),
                Triple("$ramPct%", "RAM", Color.parseColor("#A78BFA") to ramPct),
                Triple(netTitle, "Network", Color.parseColor("#2DD4BF") to if (netTitle == "OFF") 15 else 92)
            )
            val colW = (w - pad * 2f - 28f * sc) / 4f
            val ringR = (h * 0.25f).coerceAtMost(colW * 0.30f)
            val ringCy = h * 0.42f

            gauges.forEachIndexed { idx, (valStr, lblStr, colAndPct) ->
                val (colTint, pctVal) = colAndPct
                val cx = pad + 14f * sc + colW * idx + colW / 2f
                val arcRect = RectF(cx - ringR, ringCy - ringR, cx + ringR, ringCy + ringR)

                // Soft ring inner frosted disc
                canvas.drawCircle(cx, ringCy, ringR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (st.isLight) Color.argb(135, 255, 255, 255) else Color.argb(72, 8, 16, 32)
                })
                // Track ring
                canvas.drawArc(arcRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 10f * sc
                    color = if (st.isLight) Color.argb(32, 15, 23, 42) else Color.argb(45, 255, 255, 255)
                })
                // Glowing Colored Progress Arc
                canvas.drawArc(arcRect, -90f, (360f * pctVal / 100f).coerceAtLeast(20f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 10.5f * sc; strokeCap = Paint.Cap.ROUND
                    color = colTint
                })

                // Crisp Centered Value inside Ring!
                val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textMain
                    textSize = if (valStr.length > 4) ringR * 0.48f else ringR * 0.58f
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    applyReadableShadow(st, 6f, 1.5f)
                }
                val fmV = vp.fontMetrics
                canvas.drawText(valStr, cx, ringCy - (fmV.ascent + fmV.descent) / 2f, vp)

                // Clean Readable Label Below Ring
                canvas.drawText(lblStr, cx, h - pad - 24f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textSub; textSize = 23f * sc
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    applyReadableShadow(st, 6f, 1.5f)
                })
            }
        }
        return bmp
    }

    // #7: Battery Pulse Ring (2x2 — WatchOS Flagship Circular Dial with Inner Ticks & Tip Orb!)
    fun renderBatteryPulseRing(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 600)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val pad = m * 0.024f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val (batPct, charging) = readBatteryPctAndCharging(ctx)

        drawLiquidGlassShell(ctx, c, rect, m * 0.16f, st) { canvas ->
            val cx = w / 2f
            val cy = h * 0.45f
            val r = m * 0.30f
            val ringR = RectF(cx - r, cy - r, cx + r, cy + r)

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight) Color.argb(145, 255, 255, 255) else Color.argb(80, 8, 16, 32)
            })
            // 36 Inner Dial Micro-Ticks
            val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeWidth = m * 0.0045f }
            for (i in 0 until 36) {
                val a = Math.toRadians(i * 10.0 - 90.0)
                val r1 = r - m * 0.055f; val r2 = r - m * 0.036f
                tP.color = if (st.isLight) Color.argb(55, 15, 23, 42) else Color.argb(72, 255, 255, 255)
                canvas.drawLine(cx + (r1 * cos(a)).toFloat(), cy + (r1 * sin(a)).toFloat(), cx + (r2 * cos(a)).toFloat(), cy + (r2 * sin(a)).toFloat(), tP)
            }

            canvas.drawArc(ringR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.044f
                color = if (st.isLight) Color.argb(35, 15, 23, 42) else Color.argb(46, 255, 255, 255)
            })
            val sweep = (360f * batPct / 100f).coerceAtLeast(18f)
            val arcStartCol = if (charging) Color.parseColor("#34D399") else st.c1
            val arcEndCol = if (charging) Color.parseColor("#38BDF8") else st.c2
            canvas.drawArc(ringR, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.046f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringR.left, ringR.top, ringR.right, ringR.bottom, arcStartCol, arcEndCol, Shader.TileMode.CLAMP)
            })
            val tipRad = Math.toRadians((sweep - 90f).toDouble())
            canvas.drawCircle(cx + (r * cos(tipRad)).toFloat(), cy + (r * sin(tipRad)).toFloat(), m * 0.016f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val bScale = r * 0.25f
            val bolt = Path().apply {
                moveTo(cx + bScale * 0.25f, cy - r * 0.52f); lineTo(cx - bScale * 0.52f, cy - r * 0.16f)
                lineTo(cx - bScale * 0.05f, cy - r * 0.16f); lineTo(cx - bScale * 0.24f, cy + r * 0.08f)
                lineTo(cx + bScale * 0.56f, cy - r * 0.26f); lineTo(cx + bScale * 0.08f, cy - r * 0.26f); close()
            }
            canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (charging) Color.parseColor("#34D399") else Color.parseColor("#FACC15")
            })

            canvas.drawText("$batPct%", cx, cy + r * 0.46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = r * 0.50f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                applyReadableShadow(st, 8f, 2f)
            })

            // Compact Bottom Pill
            val pillW = w * 0.62f; val pillH = m * 0.098f
            val pRect = RectF(cx - pillW / 2f, h - pad - m * 0.065f - pillH, cx + pillW / 2f, h - pad - m * 0.065f)
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.chipBg })
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.5f; color = st.chipStroke
            })
            val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (charging) Color.parseColor("#34D399") else st.textMain
                textSize = m * 0.042f; letterSpacing = 0.12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fm = lblP.fontMetrics
            canvas.drawText(if (charging) "CHARGING" else "BATTERY", cx, pRect.centerY() - (fm.ascent + fm.descent) / 2f, lblP)
        }
        return bmp
    }

    // #8: Floating Photo Stack (2x2 — 100% TRANSPARENT CANVAS! ZERO BLACK BOX BEHIND PHOTOS!)
    fun renderStackedPhotoFolder(ctx: Context, wDp: Int = 168, hDp: Int = 168): Bitmap {
        val (w, h) = computeCanvasSize(wDp, hDp, 640)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val m = minOf(w, h).toFloat()
        val uris = getFolderPhotoUris(ctx)
        val idx = if (uris.isNotEmpty()) prefs(ctx).getInt("folder_photo_index", 0) % uris.size else 0

        if (uris.isEmpty()) {
            // Clean Liquid Glass empty state (NO dark black box!)
            val pad = m * 0.024f
            drawLiquidGlassShell(ctx, c, RectF(pad, pad, w - pad, h - pad), m * 0.16f, st) { canvas ->
                val cx = w / 2f; val cy = h * 0.44f
                val cw = m * 0.36f; val ch = m * 0.42f
                for ((rot, ox, al) in listOf(
                    floatArrayOf(-9f, -m * 0.06f, 80f),
                    floatArrayOf(0f, 0f, 130f),
                    floatArrayOf(8f, m * 0.06f, 195f)
                )) {
                    canvas.save()
                    canvas.translate(cx + ox, cy)
                    canvas.rotate(rot)
                    val r = RectF(-cw / 2f, -ch / 2f, cw / 2f, ch / 2f)
                    canvas.drawRoundRect(r, m * 0.05f, m * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((al * 0.35f).toInt(), 255, 255, 255)
                    })
                    canvas.drawRoundRect(r, m * 0.05f, m * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.argb(al.toInt(), 255, 255, 255)
                    })
                    canvas.restore()
                }
                val plusP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.c1; strokeWidth = 5.5f; strokeCap = Paint.Cap.ROUND }
                val pr = m * 0.055f
                canvas.drawLine(cx + m * 0.06f - pr, cy, cx + m * 0.06f + pr, cy, plusP)
                canvas.drawLine(cx + m * 0.06f, cy - pr, cx + m * 0.06f, cy + pr, plusP)

                canvas.drawText("Add Photos", cx, h - pad - m * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textMain; textSize = m * 0.056f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                    applyReadableShadow(st, 8f, 2f)
                })
            }
            return bmp
        }

        // POPULATED STATE: 100% PURE FLOATING PHOTO STACK (ZERO OUTER BOX — PHOTOS FLOAT DIRECTLY ON WALLPAPER!)
        val cx = w / 2f
        val cy = h / 2f
        val cardW = w * 0.80f
        val cardH = h * 0.80f
        val cardR = m * 0.12f

        fun drawFloatingPhoto(rotDeg: Float, offX: Float, offY: Float, photoUri: String?, scale: Float, borderAl: Int, addGloss: Boolean) {
            if (photoUri == null) return
            c.save()
            c.translate(cx + offX, cy + offY)
            c.rotate(rotDeg)
            c.scale(scale, scale)
            val cr = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
            val cp = Path().apply { addRoundRect(cr, cardR, cardR, Path.Direction.CW) }

            // Real layered soft drop shadow directly onto the wallpaper
            c.drawRoundRect(RectF(cr.left, cr.top + 12f, cr.right, cr.bottom + 12f), cardR, cardR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 0, 0)
                maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
            })

            c.save()
            c.clipPath(cp)
            val photo = loadSampledPhoto(ctx, photoUri, cardW.toInt().coerceAtLeast(420), cardH.toInt().coerceAtLeast(420))
            if (photo != null) {
                drawCenterCropPhoto(c, photo, cr, alpha = 255)
                photo.recycle()
            }
            if (addGloss) {
                // Delicate top-left optical glass reflection on front photo
                c.drawRect(RectF(cr.left, cr.top, cr.right, cr.top + cr.height() * 0.34f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cr.left, cr.top, cr.right * 0.5f, cr.top + cr.height() * 0.34f, Color.argb(38, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
            }
            c.restore()

            // Thin crisp specular glass rim
            c.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.0f
                shader = LinearGradient(cr.left, cr.top, cr.right, cr.bottom, Color.argb(borderAl, 255, 255, 255), Color.argb((borderAl * 0.5f).toInt(), 255, 255, 255), Shader.TileMode.CLAMP)
            })
            c.restore()
        }

        if (uris.size >= 3) drawFloatingPhoto(-7.5f, -m * 0.052f, m * 0.015f, uris[(idx + 2) % uris.size], 0.90f, 155, false)
        if (uris.size >= 2) drawFloatingPhoto(5.5f, m * 0.048f, m * 0.012f, uris[(idx + 1) % uris.size], 0.95f, 195, false)
        drawFloatingPhoto(0f, 0f, -m * 0.008f, uris[idx], 1.0f, 240, true)

        // Tiny sleek frosted glass counter pill tucked cleanly inside front photo's bottom-right corner
        if (uris.size > 1) {
            val badgeTxt = "${idx + 1}/${uris.size}"
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = m * 0.044f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val bw = bp.measureText(badgeTxt) + m * 0.075f
            val bh = m * 0.084f
            val br = RectF(cx + cardW / 2f - m * 0.045f - bw, cy + cardH / 2f - m * 0.045f - bh, cx + cardW / 2f - m * 0.045f, cy + cardH / 2f - m * 0.045f)
            c.drawRoundRect(br, bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(130, 8, 14, 28) })
            c.drawRoundRect(br, bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.5f; color = Color.argb(135, 255, 255, 255)
            })
            val fm = bp.fontMetrics
            c.drawText(badgeTxt, br.centerX(), br.centerY() - (fm.ascent + fm.descent) / 2f, bp)
        }
        return bmp
    }

    // #9: Editorial Quote Card (2x2 — Modern Pinterest Poster Layout: Left-Aligned Bold Typography + Accent Word!)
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
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val qIdx = prefs(ctx).getInt("quote_card_idx", 0) % DEFAULT_QUOTES.size
        val customQ = prefs(ctx).getString("custom_text_wid_quote_photo", "")?.trim().orEmpty()
        val quoteTxt = if (customQ.isNotBlank()) customQ else DEFAULT_QUOTES[qIdx]

        drawLiquidGlassShell(ctx, c, rect, m * 0.16f, st, photoUri = photoUri, scrimAlpha = 136) { canvas ->
            val leftX = pad + m * 0.10f

            // Subtle Oversized Decorative Watermark Quote in Top-Right
            canvas.drawText("”", w - pad - m * 0.08f, pad + m * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(if (st.isLight && !hasPhoto) 38 else 42, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
                textSize = m * 0.38f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.RIGHT
            })

            // Crisp Top Eyebrow Pill ("MINDSET")
            val pillTxt = "MINDSET"
            val pTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = m * 0.036f; letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val pw = pTxtP.measureText(pillTxt) + m * 0.08f
            val ph = m * 0.074f
            val pRect = RectF(leftX, pad + m * 0.095f, leftX + pw, pad + m * 0.095f + ph)
            canvas.drawRoundRect(pRect, ph / 2f, ph / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(pRect.left, 0f, pRect.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val fmP = pTxtP.fontMetrics
            canvas.drawText(pillTxt, pRect.centerX(), pRect.centerY() - (fmP.ascent + fmP.descent) / 2f, pTxtP)

            // Big Bold Left-Aligned Editorial Quote (last line highlighted in Accent!)
            val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain
                textSize = m * 0.105f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (hasPhoto || !st.isLight) setShadowLayer(12f, 0f, 3f, Color.argb(150, 0, 0, 0))
            }
            val lines = LiquidGlassWidgetPainter.wrapLines(quoteTxt, qPaint, w - m * 0.22f, maxLines = 4)
            val lineH = m * 0.128f
            val startY = (h * 0.54f) - ((lines.size - 1) * lineH / 2f) + m * 0.02f
            lines.forEachIndexed { idx, ln ->
                val isLastHighlight = lines.size > 1 && idx == lines.lastIndex
                if (isLastHighlight) {
                    qPaint.shader = LinearGradient(leftX, 0f, w - leftX, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
                } else {
                    qPaint.shader = null
                    qPaint.color = fgMain
                }
                canvas.drawText(ln, leftX, startY + idx * lineH, qPaint)
            }

            // Bottom Accent Rule + Subtle Signature
            val botY = h - pad - m * 0.095f
            canvas.drawLine(leftX, botY - m * 0.012f, leftX + m * 0.14f, botY - m * 0.012f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(leftX, 0f, leftX + m * 0.14f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            canvas.drawText("TAP FOR NEXT", leftX + m * 0.18f, botY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = m * 0.036f; letterSpacing = 0.12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
        }
        return bmp
    }

    // #10: Hunter Profile Card (2x2 — Balanced Collector Card: DP + Giant Rank Crest + Name + XP Bar!)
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

        drawLiquidGlassShell(ctx, c, rect, m * 0.16f, st, photoUri = bgPhotoUri, scrimAlpha = 135) { canvas ->
            val leftX = pad + m * 0.085f
            val rightX = w - pad - m * 0.085f

            // Top-Left: Circular DP Avatar with Glowing Halo Ring + Mini Crown
            val r = m * 0.185f
            val dpCx = leftX + r
            val dpCy = pad + m * 0.125f + r

            val dpPath = Path().apply { addCircle(dpCx, dpCy, r - 4f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(dpPath)
            val dpBmp = loadSampledPhoto(ctx, dpUri, (r * 2.4f).toInt(), (r * 2.4f).toInt())
            if (dpBmp != null) {
                drawCenterCropPhoto(canvas, dpBmp, RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r))
                dpBmp.recycle()
            } else {
                canvas.drawRect(RectF(dpCx - r, dpCy - r, dpCx + r, dpCy + r), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(dpCx - r, dpCy - r, dpCx + r, dpCy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
                })
                val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = r * 0.85f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val fm = initP.fontMetrics
                canvas.drawText(snap.playerName.take(1).uppercase(Locale.ENGLISH), dpCx, dpCy - (fm.ascent + fm.descent) / 2f, initP)
            }
            canvas.restore()

            canvas.drawCircle(dpCx, dpCy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.012f
                shader = LinearGradient(dpCx - r, dpCy - r, dpCx + r, dpCy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Sleek Mini Crown atop DP
            val crS = m * 0.042f
            val crY = dpCy - r - crS * 0.55f
            val cr = Path().apply {
                moveTo(dpCx - crS * 0.9f, crY + crS * 0.45f); lineTo(dpCx - crS * 1.05f, crY - crS * 0.42f)
                lineTo(dpCx - crS * 0.38f, crY + crS * 0.05f); lineTo(dpCx, crY - crS * 0.68f)
                lineTo(dpCx + crS * 0.38f, crY + crS * 0.05f); lineTo(dpCx + crS * 1.05f, crY - crS * 0.42f)
                lineTo(dpCx + crS * 0.9f, crY + crS * 0.45f); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(dpCx - crS, crY - crS, dpCx + crS, crY + crS, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })

            // Top-Right: Giant Stylized Rank Badge + Coins Pill (uses horizontal space cleanly — ZERO empty void!)
            val rankBoxR = RectF(dpCx + r + m * 0.055f, dpCy - r, rightX, dpCy + r)
            canvas.drawRoundRect(rankBoxR, m * 0.07f, m * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight && !hasBg) Color.argb(125, 255, 255, 255) else Color.argb(52, 255, 255, 255)
            })
            canvas.drawRoundRect(rankBoxR, m * 0.07f, m * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f; color = st.chipStroke
            })

            val bigRankP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = r * 0.84f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                shader = LinearGradient(rankBoxR.left, rankBoxR.top, rankBoxR.right, rankBoxR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            }
            val fmRank = bigRankP.fontMetrics
            canvas.drawText(snap.rank.code, rankBoxR.centerX(), (rankBoxR.top + rankBoxR.height() * 0.40f) - (fmRank.ascent + fmRank.descent) / 2f, bigRankP)

            canvas.drawText("${snap.coins} C", rankBoxR.centerX(), rankBoxR.bottom - m * 0.042f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(if (st.isLight && !hasBg) "#B45309" else "#FDE047")
                textSize = m * 0.048f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Middle: Full Bold Player Name + Rank Title
            val nameY = dpCy + r + m * 0.135f
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = m * 0.078f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                if (hasBg || !st.isLight) setShadowLayer(10f, 0f, 3f, Color.argb(145, 0, 0, 0))
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(snap.playerName, nameP, rightX - leftX), leftX, nameY, nameP)

            canvas.drawText(snap.rank.title.uppercase(Locale.ENGLISH), leftX, nameY + m * 0.068f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = m * 0.036f; letterSpacing = 0.10f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            // Bottom: Sleek XP Progress Bar + XP / Streak Footer
            val barH = m * 0.026f
            val barY = h - pad - m * 0.145f
            val barR = RectF(leftX, barY, rightX, barY + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (st.isLight && !hasBg) Color.argb(38, 15, 23, 42) else Color.argb(55, 255, 255, 255)
            })
            canvas.drawRoundRect(RectF(barR.left, barR.top, barR.left + barR.width() * xpFrac, barR.bottom), barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(barR.left, 0f, barR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val footY = h - pad - m * 0.062f
            canvas.drawText("${snap.totalXp} XP", leftX, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = m * 0.044f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                if (hasBg || !st.isLight) setShadowLayer(6f, 0f, 1.5f, Color.argb(130, 0, 0, 0))
            })
            canvas.drawText("${snap.streakDays}d Streak", rightX, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = m * 0.044f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
                if (hasBg || !st.isLight) setShadowLayer(6f, 0f, 1.5f, Color.argb(130, 0, 0, 0))
            })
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

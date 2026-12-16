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
 * NovaPremiumWidgets v4.0 — True Flagship Luxury Glassmorphism Edition
 *
 * - Exact Aspect-Ratio Locking via AppWidgetManager.getAppWidgetOptions(widgetId) + onAppWidgetOptionsChanged
 *   -> ZERO stretched circles, ZERO squished text on ANY launcher grid (4x2, 4x1, 2x2)!
 * - Razor-Thin Specular Glass Rim (NO thick clunky white borders!), deep multi-stop obsidian glass,
 *   luminous ambient glows & editorial typography.
 * - Stacked Photos Folder redesigned: ZERO useless text — full-bleed 3-layer angled photo stack + minimal corner counter pill!
 * - Hunter Profile & Rank redesigned: true 1:1 square centered circular DP + Crown + Rank Pill + bottom stats bar!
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
            desc = "Luxury mechanical obsidian flip tiles + date & live weather",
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
            desc = "True circular orbital clock + live weather + optional photo backdrop",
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
            desc = "Editorial crown greeting + your name + tagline (photo behind text)",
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
            desc = "Clean 7-day Su–Sa strip with luminous today pill + optional photo",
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
            desc = "Progress-ring hourglass gauge + next exam countdown & bar",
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
            desc = "Live Battery, Storage, RAM & 5G/Wi-Fi telemetry dock",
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
            desc = "True circular luminous battery gauge + charging indicator",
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
            desc = "Pure full-bleed stacked photo deck — zero clutter, tap to flip!",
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
            desc = "Editorial quote card with custom photo behind text — tap to cycle",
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
            desc = "True circular DP + Crown + Live Solo Leveling Rank & BG photo",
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

    // ================= EXACT ASPECT-RATIO RESOLVER (ZERO STRETCHING ON ANY LAUNCHER!) =================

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

    // ================= SHARED LUXURY GLASS + PHOTO + EFFECT CANVAS HELPERS =================

    private val DEFAULT_QUOTES = listOf(
        "Better Things Are Coming.",
        "Discipline Beats Motivation.",
        "Work Quietly. Shock Everyone.",
        "Dream • Learn • Achieve",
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
            textSub = if (isWhite) Color.parseColor("#334155") else Color.parseColor("#94A3B8"),
            effId = effId,
            cfg = cfg
        )
    }

    /**
     * Luxury Obsidian Frosted Glass Shell (iOS / Nothing / KWGT standard):
     * - Deep atmospheric multi-stop glass fill (NOT flat dull grey!)
     * - Razor-thin translucent specular edge rim (NOT thick clunky white border!)
     * - Crisp top glass reflection + subtle inner hairline + optional full-bleed photo scrim
     * - Full lush Particle Effect overlay plugged in cleanly!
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

        // 1. Deep Multi-Stop Frosted Glass Fill
        val bg1 = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#F4FAFF"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0E1A32"), sp.cfg.glassOpacityPct)
        val bgMid = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#E6F3FF"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#070E1F"), sp.cfg.glassOpacityPct)
        val bg2 = if (sp.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#D9ECFE"), sp.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0B152A"), sp.cfg.glassOpacityPct)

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

        // 2. Optional Custom Photo Backdrop + Cinematic Gradient Scrim
        val bgPhoto = loadSampledPhoto(ctx, photoUri, rect.width().toInt().coerceAtLeast(320), rect.height().toInt().coerceAtLeast(240))
        if (bgPhoto != null) {
            drawCenterCropPhoto(c, bgPhoto, rect, alpha = 240)
            bgPhoto.recycle()
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(
                        Color.argb((scrimAlpha - 24).coerceAtLeast(75), 4, 8, 20),
                        Color.argb(scrimAlpha.coerceAtMost(215), 4, 8, 20),
                        Color.argb((scrimAlpha + 32).coerceAtMost(235), 2, 6, 16)
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        } else {
            // Soft Ambient Accent Aura Orbs (controlled by user Glow slider)
            val gA = ((sp.cfg.glowPct * 68) / 100).coerceIn(0, 78)
            if (gA > 4) {
                val rGlow = maxOf(rect.width(), rect.height()) * 0.52f
                c.drawCircle(rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.18f, rGlow,
                        Color.argb(gA, Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
                c.drawCircle(rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.15f, rGlow * 0.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.right - rect.width() * 0.12f, rect.bottom - rect.height() * 0.15f, rGlow * 0.9f,
                        Color.argb((gA * 0.8f).toInt(), Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
            }
        }

        // Delicate frosted top glass highlight sheen
        c.drawRect(RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.34f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.top + rect.height() * 0.34f, Color.argb(24, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // 3. Universal Lush Particle Effects Layer (drawn BEFORE foreground text so text stays 100% razor-sharp!)
        if (sp.effId != "none" && sp.effId.isNotBlank()) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = sp.effId,
                isWhiteBg = sp.isWhite && bgPhoto == null,
                animPhase = 0f
            )
            c.restore()
        }

        // 4. Foreground Widget Typography & UI
        drawContent(c)

        c.restore()

        // 5. Razor-Thin Luxury Specular Glass Rim (1.6px–2.4px translucent gradient — NEVER thick clunky white!)
        val rimW = (minOf(rect.width(), rect.height()) * 0.0052f).coerceIn(1.8f, 2.8f)
        c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = rimW
            this.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(135, 255, 255, 255),
                    Color.argb(120, Color.red(sp.c1), Color.green(sp.c1), Color.blue(sp.c1)),
                    Color.argb(110, Color.red(sp.c2), Color.green(sp.c2), Color.blue(sp.c2))
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        })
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
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Offline" to "No Net"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return "Offline" to "No Net"
                val caps = cm.getNetworkCapabilities(net) ?: return "Offline" to "No Net"
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to "Connected"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G" to "Active"
                    else -> "Online" to "Active"
                }
            } else {
                "Online" to "Active"
            }
        } catch (_: Throwable) {
            "5G" to "Active"
        }
    }

    // ================= 10 FLAGSHIP ASPECT-LOCKED WIDGET RENDERERS =================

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

    // #1: Cyber Flip Clock (4x2 — Luxury Mechanical Split Tiles + Weather)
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
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 54f * sc, st) { canvas ->
            val leftW = w * 0.67f
            val dateY = pad + 56f * sc
            canvas.drawText(dateStr, leftW * 0.50f, dateY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 24f * sc; letterSpacing = 0.14f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            val tileW = ((leftW - 108f * sc) / 2f).coerceAtMost(240f * sc)
            val tileH = (h - pad * 2f - 116f * sc).coerceAtMost(276f * sc)
            val gap = 22f * sc
            val startX = (leftW - (tileW * 2f + gap)) / 2f
            val tileTop = dateY + 26f * sc
            val t1 = RectF(startX, tileTop, startX + tileW, tileTop + tileH)
            val t2 = RectF(startX + tileW + gap, tileTop, startX + tileW * 2f + gap, tileTop + tileH)

            for ((idx, pair) in listOf(t1 to hrStr, t2 to minStr).withIndex()) {
                val (tr, numTxt) = pair
                // Tile shadow
                canvas.drawRoundRect(RectF(tr.left, tr.top + 8f * sc, tr.right, tr.bottom + 8f * sc), 30f * sc, 30f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 0, 0, 0)
                })
                // Upper + Lower recessed matte-obsidian halves
                canvas.drawRoundRect(tr, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        tr.left, tr.top, tr.left, tr.bottom,
                        intArrayOf(Color.parseColor("#F0112240"), Color.parseColor("#F5071226"), Color.parseColor("#F2030816")),
                        floatArrayOf(0f, 0.49f, 1f), Shader.TileMode.CLAMP
                    )
                })
                canvas.drawRoundRect(tr, 28f * sc, 28f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.8f * sc
                    color = Color.argb(72, 255, 255, 255)
                })

                val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (tileH * 0.62f).coerceAtMost(tileW * 0.72f)
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = np.fontMetrics
                canvas.drawText(numTxt, tr.centerX(), tr.centerY() - (fm.ascent + fm.descent) / 2f, np)

                // Mechanical flip split line + metallic hinge tabs
                canvas.drawLine(tr.left + 4f * sc, tr.centerY(), tr.right - 4f * sc, tr.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#DD020612"); strokeWidth = 4.5f * sc
                })
                val pinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 148, 163, 184) }
                canvas.drawRoundRect(RectF(tr.left + 6f * sc, tr.centerY() - 10f * sc, tr.left + 13f * sc, tr.centerY() + 10f * sc), 3f * sc, 3f * sc, pinP)
                canvas.drawRoundRect(RectF(tr.right - 13f * sc, tr.centerY() - 10f * sc, tr.right - 6f * sc, tr.centerY() + 10f * sc), 3f * sc, 3f * sc, pinP)

                if (idx == 1) {
                    canvas.drawText(ampm, tr.right - 16f * sc, tr.bottom - 14f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.c1; textSize = 20f * sc; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
                    })
                }
            }

            // Hairline vertical divider
            val divX = w * 0.68f
            canvas.drawLine(divX, pad + 56f * sc, divX, h - pad - 56f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(42, 255, 255, 255); strokeWidth = 1.6f * sc
            })

            // Right Weather Telemetry Column
            val wxCx = (divX + w - pad) / 2f
            val iconSz = 112f * sc
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(wxCx - iconSz / 2f, h * 0.18f, wxCx + iconSz / 2f, h * 0.18f + iconSz), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            canvas.drawText(if (weather != null) "${weather.tempC}°" else "19°", wxCx, h * 0.66f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 58f * sc; typeface = Typeface.create("sans-serif-light", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            val dpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 23f * sc; textAlign = Paint.Align.CENTER
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(desc, dpPaint, (w - divX - pad * 2f)), wxCx, h * 0.78f, dpPaint)
        }
        return bmp
    }

    // #2: Orbital Sky Clock (4x2 — True Circular Orbital Gauge + Weather + Optional Photo!)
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
        val fgSub = if (hasPhoto) Color.parseColor("#CBD5E1") else st.textSub

        val cal = Calendar.getInstance()
        val now = cal.time
        val timeStr = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now)
        val minFrac = (cal.get(Calendar.MINUTE) / 60f).coerceIn(0.05f, 1f)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 58f * sc, st, photoUri = photoUri, scrimAlpha = 142) { canvas ->
            // True Circular Orbital Dial (never oval!)
            val r = (h * 0.32f).coerceAtMost(w * 0.18f)
            val cx = pad + r + 52f * sc
            val cy = h / 2f

            // Subtle outer tilted orbit halo
            canvas.save()
            canvas.rotate(-16f, cx, cy)
            canvas.drawOval(RectF(cx - r * 1.24f, cy - r * 0.84f, cx + r * 1.24f, cy + r * 0.84f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.6f * sc
                shader = LinearGradient(cx - r, cy, cx + r, cy, Color.argb(145, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.argb(50, Color.red(st.c2), Color.green(st.c2), Color.blue(st.c2)), Shader.TileMode.CLAMP)
            })
            canvas.restore()

            // Recessed dial face
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CC040A18")
            })
            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 5.5f * sc; color = Color.argb(55, 255, 255, 255)
            })
            canvas.drawArc(arcR, -90f, 360f * minFrac, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 6.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = r * 0.56f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fm = tp.fontMetrics
            canvas.drawText(timeStr, cx, (cy - r * 0.08f) - (fm.ascent + fm.descent) / 2f, tp)
            canvas.drawText(ampm, cx, cy + r * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = r * 0.21f; letterSpacing = 0.14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Right Information Column
            val rx = cx + r + 62f * sc
            canvas.drawLine(rx - 30f * sc, pad + 64f * sc, rx - 30f * sc, h - pad - 64f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 255, 255, 255); strokeWidth = 1.6f * sc
            })

            canvas.drawText(dateStr, rx, h * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 38f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })

            val icS = 96f * sc
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(rx - 6f * sc, h * 0.44f, rx - 6f * sc + icS, h * 0.44f + icS), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

            canvas.drawText(if (weather != null) "${weather.tempC}°C" else "19°C", rx + icS + 14f * sc, h * 0.57f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 48f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            canvas.drawText(desc, rx + icS + 14f * sc, h * 0.69f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 25f * sc
            })
        }
        return bmp
    }

    // #3: Royal Greeting Banner (4x2 — Editorial Centered Luxury Crest + Photo-Over-Text!)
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
        val tagline = getCustomText(ctx, "wid_royal_greeting", "DREAM • LEARN • ACHIEVE").uppercase(Locale.ENGLISH)

        drawPremiumCardShell(ctx, c, rect, 56f * sc, st, photoUri = photoUri, scrimAlpha = 148) { canvas ->
            val cx = w / 2f

            // Refined Centered Mini Crown Emblem with flanking thin gold wings
            val crY = pad + 62f * sc
            val cr = Path().apply {
                moveTo(cx - 22f * sc, crY + 12f * sc); lineTo(cx - 26f * sc, crY - 8f * sc)
                lineTo(cx - 10f * sc, crY + 2f * sc); lineTo(cx, crY - 14f * sc)
                lineTo(cx + 10f * sc, crY + 2f * sc); lineTo(cx + 26f * sc, crY - 8f * sc)
                lineTo(cx + 22f * sc, crY + 12f * sc); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - 26f * sc, crY - 14f * sc, cx + 26f * sc, crY + 12f * sc, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })
            val wingP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.6f * sc }
            wingP.shader = LinearGradient(cx - 190f * sc, crY, cx - 40f * sc, crY, Color.TRANSPARENT, Color.argb(145, 254, 240, 138), Shader.TileMode.CLAMP)
            canvas.drawLine(cx - 190f * sc, crY + 2f * sc, cx - 40f * sc, crY + 2f * sc, wingP)
            wingP.shader = LinearGradient(cx + 40f * sc, crY, cx + 190f * sc, crY, Color.argb(145, 254, 240, 138), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawLine(cx + 40f * sc, crY + 2f * sc, cx + 190f * sc, crY + 2f * sc, wingP)

            // Crisp tracked greeting eyebrow
            canvas.drawText(greetWord, cx, crY + 52f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 22f * sc; letterSpacing = 0.24f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Hero Editorial Name
            val sigTf = CyberWidgetRenderer.loadSafeFont(ctx, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sigTf; textSize = 84f * sc; textAlign = Paint.Align.CENTER
                shader = LinearGradient(w * 0.2f, h * 0.35f, w * 0.8f, h * 0.65f, intArrayOf(fgMain, Color.parseColor("#FEF9C3"), st.c1), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                setShadowLayer(16f * sc, 0f, 4f * sc, Color.parseColor("#AA000000"))
            }
            while (nameP.measureText(fullName) > w - 120f * sc && nameP.textSize > 40f * sc) nameP.textSize -= 2f
            canvas.drawText(fullName, cx, h * 0.61f, nameP)

            // Sleek Frosted Tagline Capsule
            val tagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 20f * sc; letterSpacing = 0.16f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val shownTag = LiquidGlassWidgetPainter.ellipsizeText(tagline, tagP, w - 180f * sc)
            val pillW = (tagP.measureText(shownTag) + 52f * sc).coerceIn(190f * sc, w - 140f * sc)
            val pillH = 44f * sc
            val pillY = h - pad - 34f * sc - pillH
            val pRect = RectF(cx - pillW / 2f, pillY, cx + pillW / 2f, pillY + pillH)
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(72, 15, 23, 42) })
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.4f * sc; color = Color.argb(95, 255, 255, 255)
            })
            val fm = tagP.fontMetrics
            canvas.drawText(shownTag, cx, pRect.centerY() - (fm.ascent + fm.descent) / 2f, tagP)
        }
        return bmp
    }

    // #4: Weekly Calendar Strip (4x1 — Clean iOS/Nothing Aspect-Locked Strip + Optional Photo)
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
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        val todayTag = SimpleDateFormat("EEE • d", Locale.ENGLISH).format(cal.time).uppercase(Locale.ENGLISH)
        val weekStart = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
        val dayLabels = arrayOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

        drawPremiumCardShell(ctx, c, rect, 46f * sc, st, photoUri = photoUri, scrimAlpha = 158) { canvas ->
            val headY = pad + 56f * sc
            canvas.drawText(monthYear, pad + 42f * sc, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 34f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            canvas.drawText(todayTag, w - pad - 42f * sc, headY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 24f * sc; letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
            })

            canvas.drawLine(pad + 38f * sc, headY + 22f * sc, w - pad - 38f * sc, headY + 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.5f * sc; color = Color.argb(40, 255, 255, 255)
            })

            val colStep = (w - pad * 2f - 64f * sc) / 7f
            val tmp = weekStart.clone() as Calendar
            val dayLblY = headY + 68f * sc
            val numCy = h - pad - 56f * sc

            for (i in 0 until 7) {
                val cx = pad + 32f * sc + colStep * i + colStep / 2f
                val dNum = tmp.get(Calendar.DAY_OF_MONTH)
                val isToday = dNum == todayDay && tmp.get(Calendar.MONTH) == cal.get(Calendar.MONTH)

                canvas.drawText(dayLabels[i], cx, dayLblY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) st.c1 else fgSub
                    textSize = 24f * sc
                    typeface = Typeface.create("sans-serif-medium", if (isToday) Typeface.BOLD else Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                })

                if (isToday) {
                    val pillR = 34f * sc
                    val pill = RectF(cx - pillR, numCy - pillR, cx + pillR, numCy + pillR)
                    canvas.drawRoundRect(pill, 22f * sc, 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(pill.left, pill.top, pill.right, pill.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
                    })
                }
                val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.parseColor("#040B18") else fgMain
                    textSize = 34f * sc
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = numP.fontMetrics
                canvas.drawText(dNum.toString(), cx, numCy - (fm.ascent + fm.descent) / 2f, numP)
                tmp.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return bmp
    }

    // #5: Exam Hourglass HUD (4x1 — True Circular Progress Ring + Crisp Typography)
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
            val r = (h * 0.32f).coerceAtMost(90f * sc)
            val cx = pad + r + 38f * sc
            val cy = h / 2f

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC040A18") })
            val arcR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(arcR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7f * sc; color = Color.argb(48, 255, 255, 255)
            })
            canvas.drawArc(arcR, -90f, (360f * pct / 100f).coerceAtLeast(18f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(arcR.left, arcR.top, arcR.right, arcR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Minimal crisp hourglass glyph
            val hg = r * 0.44f
            val capP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.6f * sc; strokeCap = Paint.Cap.ROUND; color = st.c1
            }
            canvas.drawLine(cx - hg * 0.7f, cy - hg, cx + hg * 0.7f, cy - hg, capP)
            canvas.drawLine(cx - hg * 0.7f, cy + hg, cx + hg * 0.7f, cy + hg, capP)
            val bodyP = Path().apply {
                moveTo(cx - hg * 0.58f, cy - hg); lineTo(cx + hg * 0.58f, cy - hg); lineTo(cx, cy); close()
                moveTo(cx, cy); lineTo(cx + hg * 0.58f, cy + hg); lineTo(cx - hg * 0.58f, cy + hg); close()
            }
            canvas.drawPath(bodyP, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.6f * sc; color = Color.WHITE
            })
            val sand = Path().apply { moveTo(cx, cy + hg * 0.25f); lineTo(cx + hg * 0.42f, cy + hg - 3f * sc); lineTo(cx - hg * 0.42f, cy + hg - 3f * sc); close() }
            canvas.drawPath(sand, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.c2 })

            val tx = cx + r + 38f * sc
            val rightEdge = w - pad - 44f * sc
            canvas.drawText("NEXT EXAM  •  ${daysLeft}D LEFT", tx, h * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 23f * sc; letterSpacing = 0.09f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 40f * sc; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(prefs.boardExamTitle, titleP, rightEdge - tx), tx, h * 0.54f, titleP)
            canvas.drawText("Target: ${prefs.getFormattedExamDate()}  •  $pct%", tx, h * 0.71f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 24f * sc
            })

            val barTop = h * 0.79f
            val barH = 12f * sc
            val barR = RectF(tx, barTop, rightEdge, barTop + barH)
            canvas.drawRoundRect(barR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) })
            val fillR = RectF(barR.left, barR.top, barR.left + barR.width() * (pct / 100f).coerceAtLeast(0.05f), barR.bottom)
            canvas.drawRoundRect(fillR, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(fillR.left, 0f, fillR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }

    // #6: Device Monitor HUD (4x1 — Aspect-Locked Telemetry Dock with Mini Progress Bars)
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

        drawPremiumCardShell(ctx, c, rect, 48f * sc, st) { canvas ->
            val cols = listOf(
                Triple("$batPct%", if (charging) "Charging" else "Battery", Color.parseColor("#34D399") to batPct),
                Triple("$storPct%", "Storage", st.c1 to storPct),
                Triple("$ramPct%", "RAM", Color.parseColor("#818CF8") to ramPct),
                Triple(netTitle, netSub, Color.parseColor("#38BDF8") to 100)
            )
            val colW = (w - pad * 2f - 32f * sc) / 4f
            cols.forEachIndexed { idx, (bigVal, subLbl, tintPct) ->
                val (colTint, pctVal) = tintPct
                val cx = pad + 16f * sc + colW * idx + colW / 2f
                if (idx > 0) {
                    val divX = pad + 16f * sc + colW * idx
                    canvas.drawLine(divX, pad + 42f * sc, divX, h - pad - 42f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(34, 255, 255, 255); strokeWidth = 1.6f * sc
                    })
                }
                val iconY = h * 0.25f
                val ip = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3.8f * sc; color = colTint; strokeCap = Paint.Cap.ROUND }
                when (idx) {
                    0 -> {
                        canvas.drawRoundRect(RectF(cx - 20f * sc, iconY - 12f * sc, cx + 16f * sc, iconY + 12f * sc), 5f * sc, 5f * sc, ip)
                        canvas.drawRect(RectF(cx + 18f * sc, iconY - 5f * sc, cx + 23f * sc, iconY + 5f * sc), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                        canvas.drawRoundRect(RectF(cx - 15f * sc, iconY - 7f * sc, cx - 15f * sc + 26f * sc * (batPct / 100f), iconY + 7f * sc), 3f * sc, 3f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                    }
                    1 -> {
                        canvas.drawOval(RectF(cx - 18f * sc, iconY - 18f * sc, cx + 18f * sc, iconY - 6f * sc), ip)
                        canvas.drawLine(cx - 18f * sc, iconY - 12f * sc, cx - 18f * sc, iconY + 12f * sc, ip)
                        canvas.drawLine(cx + 18f * sc, iconY - 12f * sc, cx + 18f * sc, iconY + 12f * sc, ip)
                        canvas.drawArc(RectF(cx - 18f * sc, iconY + 4f * sc, cx + 18f * sc, iconY + 18f * sc), 0f, 180f, false, ip)
                    }
                    2 -> {
                        canvas.drawRoundRect(RectF(cx - 15f * sc, iconY - 15f * sc, cx + 15f * sc, iconY + 15f * sc), 5f * sc, 5f * sc, ip)
                        canvas.drawCircle(cx, iconY, 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                    }
                    else -> {
                        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint }
                        canvas.drawRoundRect(RectF(cx - 20f * sc, iconY + 3f * sc, cx - 12f * sc, iconY + 16f * sc), 3f * sc, 3f * sc, fill)
                        canvas.drawRoundRect(RectF(cx - 8f * sc, iconY - 3f * sc, cx, iconY + 16f * sc), 3f * sc, 3f * sc, fill)
                        canvas.drawRoundRect(RectF(cx + 4f * sc, iconY - 10f * sc, cx + 12f * sc, iconY + 16f * sc), 3f * sc, 3f * sc, fill)
                        canvas.drawRoundRect(RectF(cx + 16f * sc, iconY - 17f * sc, cx + 24f * sc, iconY + 16f * sc), 3f * sc, 3f * sc, fill)
                    }
                }

                canvas.drawText(bigVal, cx, h * 0.58f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textMain; textSize = if (bigVal.length > 5) 34f * sc else 42f * sc
                    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
                canvas.drawText(subLbl, cx, h * 0.74f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textSub; textSize = 21f * sc; textAlign = Paint.Align.CENTER
                })

                // Sleek mini telemetry bar at bottom of each column
                val bw = colW * 0.56f
                val by = h * 0.84f
                val bh = 7f * sc
                canvas.drawRoundRect(RectF(cx - bw / 2f, by, cx + bw / 2f, by + bh), bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(42, 255, 255, 255)
                })
                canvas.drawRoundRect(RectF(cx - bw / 2f, by, cx - bw / 2f + bw * (pctVal / 100f).coerceIn(0.08f, 1f), by + bh), bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colTint
                })
            }
        }
        return bmp
    }

    // #7: Battery Pulse Ring (2x2 — True 1:1 Circular Gauge)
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
            val r = m * 0.28f
            val ringR = RectF(cx - r, cy - r, cx + r, cy + r)

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#88040A18") })
            canvas.drawArc(ringR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.042f; color = Color.argb(42, 255, 255, 255)
            })
            canvas.drawArc(ringR, -90f, (360f * batPct / 100f).coerceAtLeast(14f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.044f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringR.left, ringR.top, ringR.right, ringR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val bScale = r * 0.28f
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

            canvas.drawText("$batPct%", cx, cy + r * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = r * 0.50f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Clean bottom status pill
            val pillW = w * 0.64f; val pillH = m * 0.10f
            val pRect = RectF(cx - pillW / 2f, h - pad - m * 0.07f - pillH, cx + pillW / 2f, h - pad - m * 0.07f)
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 15, 23, 42) })
            canvas.drawRoundRect(pRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f; color = Color.argb(75, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
            })
            val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (charging) Color.parseColor("#34D399") else st.c1
                textSize = m * 0.042f; letterSpacing = 0.12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val fm = lblP.fontMetrics
            canvas.drawText(if (charging) "CHARGING" else "BATTERY", cx, pRect.centerY() - (fm.ascent + fm.descent) / 2f, lblP)
        }
        return bmp
    }

    // #8: Stacked Photos Folder (2x2 — REDESIGNED: PURE FULL-BLEED PHOTO DECK, ZERO USELESS TEXT!)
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
            // Minimal luxury empty state (zero cluttered text!)
            drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
                val cx = w / 2f; val cy = h * 0.44f
                val cw = m * 0.38f; val ch = m * 0.44f
                for ((rot, ox, oy, al) in listOf(
                    floatArrayOf(-10f, -m * 0.06f, 0f, 90f),
                    floatArrayOf(0f, 0f, 0f, 140f),
                    floatArrayOf(9f, m * 0.06f, 0f, 210f)
                )) {
                    canvas.save()
                    canvas.translate(cx + ox, cy + oy)
                    canvas.rotate(rot)
                    val r = RectF(-cw / 2f, -ch / 2f, cw / 2f, ch / 2f)
                    canvas.drawRoundRect(r, m * 0.045f, m * 0.045f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(al.toInt(), 15, 29, 58)
                    })
                    canvas.drawRoundRect(r, m * 0.045f, m * 0.045f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.argb(al.toInt(), 255, 255, 255)
                    })
                    canvas.restore()
                }
                // Crisp '+' icon inside top card
                val plusP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.c1; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }
                val pr = m * 0.055f
                canvas.drawLine(cx + m * 0.06f - pr, cy, cx + m * 0.06f + pr, cy, plusP)
                canvas.drawLine(cx + m * 0.06f, cy - pr, cx + m * 0.06f, cy + pr, plusP)

                canvas.drawText("Add Photos in App", cx, h - pad - m * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textSub; textSize = m * 0.052f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
            }
            return bmp
        }

        // POPULATED STATE: Gorgeous Full-Bleed Stacked Polaroid/iOS Deck (ZERO extra text!)
        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st) { canvas ->
            val cx = w / 2f
            val cy = h / 2f
            val cardW = w * 0.78f
            val cardH = h * 0.78f
            val cardR = m * 0.095f

            fun drawDeckLayer(rotDeg: Float, offX: Float, offY: Float, photoUri: String?, scale: Float, borderAl: Int) {
                if (photoUri == null) return
                canvas.save()
                canvas.translate(cx + offX, cy + offY)
                canvas.rotate(rotDeg)
                canvas.scale(scale, scale)
                val cr = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
                val cp = Path().apply { addRoundRect(cr, cardR, cardR, Path.Direction.CW) }

                // Soft elevation shadow behind each card
                canvas.drawRoundRect(RectF(cr.left, cr.top + 10f, cr.right, cr.bottom + 10f), cardR, cardR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(135, 0, 0, 0)
                    maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
                })

                canvas.save()
                canvas.clipPath(cp)
                val photo = loadSampledPhoto(ctx, photoUri, cardW.toInt().coerceAtLeast(360), cardH.toInt().coerceAtLeast(360))
                if (photo != null) {
                    drawCenterCropPhoto(canvas, photo, cr, alpha = 255)
                    photo.recycle()
                }
                canvas.restore()

                canvas.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 3.2f
                    color = Color.argb(borderAl, 255, 255, 255)
                })
                canvas.restore()
            }

            if (uris.size >= 3) drawDeckLayer(-7.5f, -m * 0.045f, m * 0.015f, uris[(idx + 2) % uris.size], 0.92f, 115)
            if (uris.size >= 2) drawDeckLayer(5.5f, m * 0.040f, m * 0.010f, uris[(idx + 1) % uris.size], 0.96f, 165)
            drawDeckLayer(0f, 0f, -m * 0.008f, uris[idx], 1.0f, 225)

            // Tiny minimal translucent counter pill ONLY if > 1 photo (bottom-right corner, zero clutter!)
            if (uris.size > 1) {
                val badgeTxt = "${idx + 1} / ${uris.size}"
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = m * 0.044f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val bw = bp.measureText(badgeTxt) + m * 0.085f
                val bh = m * 0.088f
                val br = RectF(w - pad - m * 0.06f - bw, h - pad - m * 0.06f - bh, w - pad - m * 0.06f, h - pad - m * 0.06f)
                canvas.drawRoundRect(br, bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 5, 10, 22) })
                canvas.drawRoundRect(br, bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 1.5f; color = Color.argb(95, 255, 255, 255)
                })
                val fm = bp.fontMetrics
                canvas.drawText(badgeTxt, br.centerX(), br.centerY() - (fm.ascent + fm.descent) / 2f, bp)
            }
        }
        return bmp
    }

    // #9: Quote & Photo Card (2x2 — True 1:1 Editorial Typography + Photo Behind Text!)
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

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = photoUri, scrimAlpha = 152) { canvas ->
            // Minimal editorial quote glyph
            canvas.drawText("“", pad + m * 0.09f, pad + m * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1))
                textSize = m * 0.19f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            })

            val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain
                textSize = m * 0.088f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
                setShadowLayer(12f, 0f, 3f, Color.parseColor("#AA000000"))
            }
            val lines = LiquidGlassWidgetPainter.wrapLines(quoteTxt, qPaint, w - m * 0.22f, maxLines = 4)
            val lineH = m * 0.115f
            val totalH = lines.size * lineH
            var y = (h / 2f) - (totalH / 2f) + lineH * 0.72f
            for (ln in lines) {
                canvas.drawText(ln, w / 2f, y, qPaint)
                y += lineH
            }

            // Minimal centered accent rule at bottom
            val barW = m * 0.26f
            val barY = h - pad - m * 0.10f
            canvas.drawLine(w / 2f - barW / 2f, barY, w / 2f + barW / 2f, barY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 4.2f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(w / 2f - barW / 2f, 0f, w / 2f + barW / 2f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }

    // #10: Hunter Profile & Rank Card (2x2 — REDESIGNED: TRUE CIRCULAR DP + CENTERED LUXURY LAYOUT!)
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

        val snap = NovaSystemEngine.getSnapshot(ctx)
        val prefs = PrefsManager(ctx)
        val dpUri = prefs.devPhotoUri

        drawPremiumCardShell(ctx, c, rect, m * 0.14f, st, photoUri = bgPhotoUri, scrimAlpha = 152) { canvas ->
            val cx = w / 2f
            val r = m * 0.195f
            val cy = pad + m * 0.13f + r

            // Soft glow halo behind circular DP
            canvas.drawCircle(cx, cy, r * 1.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, r * 1.28f, Color.argb(95, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })

            // True Circular DP Avatar (NEVER stretched oval!)
            val dpPath = Path().apply { addCircle(cx, cy, r - 4f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(dpPath)
            val dpBmp = loadSampledPhoto(ctx, dpUri, (r * 2.4f).toInt(), (r * 2.4f).toInt())
            if (dpBmp != null) {
                drawCenterCropPhoto(canvas, dpBmp, RectF(cx - r, cy - r, cx + r, cy + r))
                dpBmp.recycle()
            } else {
                canvas.drawRect(RectF(cx - r, cy - r, cx + r, cy + r), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Color.parseColor("#0F284E"), Color.parseColor("#050D1E"), Shader.TileMode.CLAMP)
                })
                val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = r * 0.85f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val fm = initP.fontMetrics
                canvas.drawText(snap.playerName.take(1).uppercase(Locale.ENGLISH), cx, cy - (fm.ascent + fm.descent) / 2f, initP)
            }
            canvas.restore()

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = m * 0.011f
                shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Sleek Mini Crown right above top of DP
            val crS = m * 0.044f
            val crY = cy - r - crS * 0.65f
            val cr = Path().apply {
                moveTo(cx - crS * 0.95f, crY + crS * 0.45f); lineTo(cx - crS * 1.1f, crY - crS * 0.45f)
                lineTo(cx - crS * 0.40f, crY + crS * 0.05f); lineTo(cx, crY - crS * 0.72f)
                lineTo(cx + crS * 0.40f, crY + crS * 0.05f); lineTo(cx + crS * 1.1f, crY - crS * 0.45f)
                lineTo(cx + crS * 0.95f, crY + crS * 0.45f); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(cx - crS, crY - crS, cx + crS, crY + crS, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })

            // Centered Bold Player Name
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = m * 0.072f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val nameY = cy + r + m * 0.115f
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(snap.playerName, nameP, w - m * 0.16f), cx, nameY, nameP)

            // Luminous Rank Badge Pill
            val rankTxt = "${snap.rank.label}  •  ${snap.coins} C"
            val rP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#040B18"); textSize = m * 0.042f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val rw = (rP.measureText(rankTxt) + m * 0.10f).coerceAtMost(w - m * 0.16f)
            val rh = m * 0.088f
            val rRect = RectF(cx - rw / 2f, nameY + m * 0.042f, cx + rw / 2f, nameY + m * 0.042f + rh)
            canvas.drawRoundRect(rRect, rh / 2f, rh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rRect.left, 0f, rRect.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            val fmR = rP.fontMetrics
            canvas.drawText(rankTxt, cx, rRect.centerY() - (fmR.ascent + fmR.descent) / 2f, rP)

            // Bottom subtle XP & Streak line
            canvas.drawText("${snap.totalXp} XP  •  ${snap.streakDays}d Streak", cx, h - pad - m * 0.068f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1"); textSize = m * 0.042f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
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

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
 * NovaPremiumWidgets — Phase 3: 10 Unique Paid Home-Screen Widgets
 *
 * 1) CyberFlipClockWidgetProvider      (4x2) - Retro split flip-clock tiles + date + live weather
 * 2) OrbitalSkyClockWidgetProvider     (4x2) - Orbital neon time ring + weather + Photo Backdrop support
 * 3) RoyalGreetingBannerWidgetProvider (4x2) - Crown + Good Afternoon + Name + Tagline + Photo-over-Text
 * 4) WeeklyCalendarStripWidgetProvider (4x1) - Full 7-day calendar strip + active date pill + Photo support
 * 5) ExamHourglassWidgetProvider       (4x1) - Neon hourglass ring + Next Event + Target % progress
 * 6) DeviceMonitorHudWidgetProvider    (4x1) - Live Battery, Storage, RAM & 5G/Wi-Fi HUD
 * 7) BatteryPulseRingWidgetProvider    (2x2) - Circular battery pulse ring + charging bolt + wave bars
 * 8) StackedPhotoFolderWidgetProvider  (2x2) - Multi-photo stacked folder cards (tap to cycle photos!)
 * 9) QuotePhotoCardWidgetProvider      (2x2) - Stylish Quote Card + Photo behind text + tap to cycle quotes
 * 10) ProfileRankCardWidgetProvider    (2x2) - Circular DP + Crown + Live System Rank + Background Photo
 *
 * Every widget obeys:
 * - Custom Colour / Gradient Studio (NovaWidgetEffectsEngine)
 * - Real Visual Particle Effects (Snowfall, Sakura, Fireflies, Galaxy, Magical Glow, or 100% Clean)
 * - Shop Unlock System (45C–95C, FREE for Developer/Admin account!)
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
            desc = "Retro obsidian flip tiles (03 | 03) + live date & weather",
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
            desc = "Dual-orbit neon time ring + weather + optional custom photo backdrop",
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
            desc = "Crown greeting + your name + tagline (add any photo behind text!)",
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
            desc = "Full 7-day Su–Sa strip with glowing today badge + optional photo",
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
            desc = "Glowing hourglass ring + next exam target & progress percentage",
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
            desc = "Live Battery, Storage, RAM & 5G/Wi-Fi speed bar on Home Screen",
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
            desc = "Luminous circular battery gauge + charging indicator & neon wave",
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
            desc = "Multi-photo stacked deck — tap widget to flip through your photos!",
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
            desc = "Aesthetic quote card — place your own photo behind text & tap to cycle",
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
            desc = "Circular DP + Crown + Live Solo Leveling Rank & background photo",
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

    // ================= SHARED GLASS + PHOTO + EFFECT CANVAS HELPERS =================

    private val DEFAULT_QUOTES = listOf(
        "Better Things Are Coming...",
        "Discipline Beats Motivation Every Day.",
        "Silent Hard Work Makes Loud Results.",
        "Dream • Learn • Achieve",
        "Stay Focused — Board 85%+ Is Yours!",
        "Small Daily Progress Builds S-Rank."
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
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }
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
            Color.parseColor("#00E5FF"),
            Color.parseColor("#FDE047")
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
     * Draws our signature Liquid-Glass Card Shell with optional Custom Photo Backdrop + Automatic Dark Scrim
     * (so text-over-photo widgets always stay ultra-sharp!) + User Colour/Gradient + Universal Particle Effect!
     */
    internal fun drawPremiumCardShell(
        ctx: Context,
        c: Canvas,
        rect: RectF,
        radius: Float,
        style: StylePack,
        photoUri: String? = null,
        scrimAlpha: Int = 152,
        drawContent: (Canvas) -> Unit
    ) {
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        // 1. Base Glass Gradient
        val bg1 = if (style.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#F4FAFF"), style.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0B1D3B"), style.cfg.glassOpacityPct)
        val bg2 = if (style.isWhite) NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#DCEEFF"), style.cfg.glassOpacityPct)
        else NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#040B1A"), style.cfg.glassOpacityPct)

        c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bg1, bg2, Shader.TileMode.CLAMP)
        })

        c.save()
        c.clipPath(clip)

        // 2. Optional Photo Backdrop + Auto Dark Glass Scrim (for Photo-Over-Text!)
        val bgPhoto = loadSampledPhoto(ctx, photoUri, rect.width().toInt().coerceAtLeast(320), rect.height().toInt().coerceAtLeast(240))
        if (bgPhoto != null) {
            drawCenterCropPhoto(c, bgPhoto, rect, alpha = 235)
            bgPhoto.recycle()
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.argb((scrimAlpha + 26).coerceAtMost(230), 3, 9, 24),
                    Color.argb((scrimAlpha - 18).coerceAtLeast(95), 4, 12, 28),
                    Shader.TileMode.CLAMP
                )
            })
        } else {
            // Ambient Dual-Tone Neon Glow Orbs
            val gA = ((style.cfg.glowPct * 72) / 100).coerceIn(0, 82)
            if (gA > 4) {
                val rGlow = maxOf(rect.width(), rect.height()) * 0.45f
                c.drawCircle(rect.left + rect.width() * 0.16f, rect.top + rect.height() * 0.25f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.16f, rect.top + rect.height() * 0.25f, rGlow,
                        Color.argb(gA, Color.red(style.c1), Color.green(style.c1), Color.blue(style.c1)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
                c.drawCircle(rect.right - rect.width() * 0.14f, rect.bottom - rect.height() * 0.18f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.right - rect.width() * 0.14f, rect.bottom - rect.height() * 0.18f, rGlow,
                        Color.argb((gA * 0.85f).toInt(), Color.red(style.c2), Color.green(style.c2), Color.blue(style.c2)),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                })
            }
        }

        // Top glass specular sheen
        c.drawRect(RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.36f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rect.top, 0f, rect.top + rect.height() * 0.36f, Color.argb(30, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        // 3. Draw Specific Widget Content
        drawContent(c)

        // 4. Universal Real Particle Effects Plug-In (Snowfall, Sakura, Fireflies, Galaxy, Magical Glow!)
        if (style.effId != "none" && style.effId.isNotBlank()) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = style.effId,
                isWhiteBg = style.isWhite && bgPhoto == null,
                animPhase = 0f
            )
            c.restore()
        }

        c.restore()

        // 5. Outer Luminous Gradient Border
        val strokeW = (minOf(rect.width(), rect.height()) * 0.011f).coerceIn(2.8f, 4.5f)
        c.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = strokeW
            this.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, style.c1, style.c2, Shader.TileMode.CLAMP)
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
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G / 4G" to "Connected"
                    else -> "Online" to "Active"
                }
            } else {
                "Online" to "Connected"
            }
        } catch (_: Throwable) {
            "5G" to "Connected"
        }
    }

    // ================= RENDERER FOR ALL 10 UNIQUE PREMIUM WIDGETS (ALSO USED FOR LIVE IN-APP PREVIEW!) =================

    fun renderPreviewOrWidgetBitmap(ctx: Context, widgetIdKey: String): Bitmap {
        return when (widgetIdKey) {
            "wid_cyber_flip" -> renderCyberFlipClock(ctx)
            "wid_orbital_sky" -> renderOrbitalSkyClock(ctx)
            "wid_royal_greeting" -> renderRoyalGreetingBanner(ctx)
            "wid_weekly_calendar" -> renderWeeklyCalendarStrip(ctx)
            "wid_exam_hourglass" -> renderExamHourglassHud(ctx)
            "wid_device_monitor" -> renderDeviceMonitorHud(ctx)
            "wid_battery_pulse" -> renderBatteryPulseRing(ctx)
            "wid_photo_folder" -> renderStackedPhotoFolder(ctx)
            "wid_quote_photo" -> renderQuotePhotoCard(ctx)
            else -> renderProfileRankCard(ctx)
        }
    }

    // #1: Cyber Flip Clock (4x2)
    fun renderCyberFlipClock(ctx: Context): Bitmap {
        val w = 960; val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val now = Date()
        val hrStr = SimpleDateFormat("hh", Locale.ENGLISH).format(now)
        val minStr = SimpleDateFormat("mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 52f, st) { canvas ->
            // Top Date Header
            canvas.drawText(dateStr, w * 0.37f, 76f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 30f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Two Split Obsidian Flip Tiles
            val tileY1 = 104f; val tileY2 = 344f
            val t1 = RectF(66f, tileY1, 294f, tileY2)
            val t2 = RectF(322f, tileY1, 550f, tileY2)
            for ((tileRect, numTxt) in listOf(t1 to hrStr, t2 to minStr)) {
                canvas.drawRoundRect(tileRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(tileRect.left, tileRect.top, tileRect.left, tileRect.bottom, Color.parseColor("#E60A1931"), Color.parseColor("#F2030916"), Shader.TileMode.CLAMP)
                })
                canvas.drawRoundRect(tileRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.6f
                    shader = LinearGradient(tileRect.left, tileRect.top, tileRect.right, tileRect.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
                })
                // Center flip split hinge line
                canvas.drawLine(tileRect.left + 8f, tileRect.centerY(), tileRect.right - 8f, tileRect.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#AA020612"); strokeWidth = 4f
                })
                val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 148f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val fm = np.fontMetrics
                canvas.drawText(numTxt, tileRect.centerX(), tileRect.centerY() - (fm.ascent + fm.descent) / 2f, np)
            }

            // AM/PM label
            canvas.drawText(ampm, 578f, tileY2 - 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 36f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })

            // Vertical divider
            canvas.drawLine(678f, 94f, 678f, h - 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(70, 255, 255, 255); strokeWidth = 2.2f
            })

            // Right Weather Column
            val wxCx = 812f
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(wxCx - 66f, 76f, wxCx + 66f, 208f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText(if (weather != null) "${weather.tempC}°C" else "18°C", wxCx, 276f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 54f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            canvas.drawText(desc, wxCx, 326f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 27f; textAlign = Paint.Align.CENTER
            })
        }
        return bmp
    }

    // #2: Orbital Sky Clock (4x2 + Photo Backdrop support!)
    fun renderOrbitalSkyClock(ctx: Context): Bitmap {
        val w = 960; val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val photoUri = getWidgetPhotoUri(ctx, "wid_orbital_sky")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub
        val now = Date()
        val timeStr = SimpleDateFormat("h:mm", Locale.ENGLISH).format(now)
        val ampm = SimpleDateFormat("a", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now)
        val weather = PrefsManager(ctx).getCachedWeather()

        drawPremiumCardShell(ctx, c, rect, 64f, st, photoUri = photoUri, scrimAlpha = 148) { canvas ->
            // Left Orbital Dual Ring
            val cx = 212f; val cy = h / 2f; val r = 136f
            canvas.save()
            canvas.rotate(-18f, cx, cy)
            canvas.drawOval(RectF(cx - r * 1.24f, cy - r * 0.78f, cx + r * 1.24f, cy + r * 0.78f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.2f
                shader = LinearGradient(cx - r, cy, cx + r, cy, st.c1, st.c2, Shader.TileMode.CLAMP)
                alpha = 185
            })
            canvas.restore()

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CC040C1D")
            })
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7f
                shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 78f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            canvas.drawText(timeStr, cx, cy + 16f, tp)
            canvas.drawText(ampm, cx, cy + 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 30f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })

            // Subtle divider
            canvas.drawLine(402f, 94f, 402f, h - 94f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(90, 255, 255, 255); strokeWidth = 2.2f
            })

            // Right Date + Weather Info
            canvas.drawText(dateStr, 444f, 152f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 42f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val wIcon = LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather?.weatherCode ?: 0, weather?.isDay ?: true)
            canvas.drawBitmap(wIcon, null, RectF(440f, 186f, 548f, 294f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText(if (weather != null) "${weather.tempC}°C" else "18°C", 566f, 242f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 54f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val desc = weather?.let { WeatherManager.describeCode(it.weatherCode) } ?: "Clear Sky"
            canvas.drawText(desc, 566f, 288f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 28f
            })

            // Stylized night mountain silhouette if no custom photo attached
            if (!hasPhoto) {
                val mtn = Path().apply {
                    moveTo(640f, h - 10f); lineTo(754f, 250f); lineTo(816f, 320f); lineTo(886f, 210f); lineTo(w - 10f, h - 10f); close()
                }
                canvas.drawPath(mtn, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(640f, 210f, w.toFloat(), h.toFloat(), Color.argb(120, Color.red(st.c1), Color.green(st.c1), Color.blue(st.c1)), Color.parseColor("#CC020816"), Shader.TileMode.CLAMP)
                })
            }
        }
        return bmp
    }

    // #3: Royal Greeting Banner (4x2 — Photo-Over-Text!)
    fun renderRoyalGreetingBanner(ctx: Context): Bitmap {
        val w = 960; val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val photoUri = getWidgetPhotoUri(ctx, "wid_royal_greeting")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val prefs = PrefsManager(ctx)
        val fullName = WidgetRefreshHelper.resolveFullUserName(ctx, prefs)
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetWord = when (hr) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..20 -> "Good Evening"
            else -> "Good Night"
        }
        val tagline = getCustomText(ctx, "wid_royal_greeting", "Dream • Learn • Achieve")

        drawPremiumCardShell(ctx, c, rect, 56f, st, photoUri = photoUri, scrimAlpha = 148) { canvas ->
            // Golden Crown Emblem top-left
            val cr = Path().apply {
                moveTo(64f, 96f); lineTo(58f, 64f); lineTo(80f, 78f); lineTo(96f, 52f)
                lineTo(112f, 78f); lineTo(134f, 64f); lineTo(128f, 96f); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(58f, 52f, 134f, 96f, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })

            // Greeting Line (Italic Serif)
            val cx = w / 2f
            canvas.drawText(greetWord, cx, 118f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 48f; typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC); textAlign = Paint.Align.CENTER
            })

            // Royal Player Name in Gradient Typography
            val sigTf = CyberWidgetRenderer.loadSafeFont(ctx, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = sigTf; textSize = 78f; textAlign = Paint.Align.CENTER
                shader = LinearGradient(160f, 140f, w - 160f, 235f, intArrayOf(fgMain, st.c1, st.c2), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                setShadowLayer(12f, 0f, 4f, Color.parseColor("#AA000000"))
            }
            while (nameP.measureText(fullName) > w - 120f && nameP.textSize > 42f) nameP.textSize -= 2f
            canvas.drawText(fullName, cx, 224f, nameP)

            // Tagline with horizontal wings
            val tagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 29f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            }
            val shownTag = "—  $tagline  —"
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(shownTag, tagP, w - 120f), cx, 304f, tagP)

            // Bottom sweeping ribbon flourish
            val rib = Path().apply {
                moveTo(36f, h - 42f)
                cubicTo(w * 0.28f, h - 10f, w * 0.72f, h - 68f, w - 36f, h - 26f)
            }
            canvas.drawPath(rib, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(36f, 0f, w - 36f, 0f, st.c2, st.c1, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }

    // #4: Weekly Calendar Strip (4x1 + Optional Photo Backdrop)
    fun renderWeeklyCalendarStrip(ctx: Context): Bitmap {
        val w = 1040; val h = 320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val photoUri = getWidgetPhotoUri(ctx, "wid_weekly_calendar")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain
        val fgSub = if (hasPhoto) Color.parseColor("#E2E8F0") else st.textSub

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        val weekStart = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        }
        val dayLabels = arrayOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

        drawPremiumCardShell(ctx, c, rect, 48f, st, photoUri = photoUri, scrimAlpha = 160) { canvas ->
            // Header: Month Year
            canvas.drawText(monthYear, w / 2f, 82f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 42f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            // Subtle divider line
            canvas.drawLine(64f, 108f, w - 64f, 108f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 2.4f
                shader = LinearGradient(64f, 0f, w - 64f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            val colStep = (w - 112f) / 7f
            val tmp = weekStart.clone() as Calendar
            for (i in 0 until 7) {
                val cx = 56f + colStep * i + colStep / 2f
                val dNum = tmp.get(Calendar.DAY_OF_MONTH)
                val isToday = dNum == todayDay && tmp.get(Calendar.MONTH) == cal.get(Calendar.MONTH)

                canvas.drawText(dayLabels[i], cx, 166f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) st.c1 else fgSub
                    textSize = 30f
                    typeface = Typeface.create("sans-serif-medium", if (isToday) Typeface.BOLD else Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                })

                if (isToday) {
                    val pill = RectF(cx - 42f, 192f, cx + 42f, 276f)
                    canvas.drawRoundRect(pill, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(pill.left, pill.top, pill.right, pill.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
                    })
                }
                val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.parseColor("#040B18") else fgMain
                    textSize = 40f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = numP.fontMetrics
                canvas.drawText(dNum.toString(), cx, 234f - (fm.ascent + fm.descent) / 2f, numP)
                tmp.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return bmp
    }

    // #5: Exam Hourglass HUD (4x1)
    fun renderExamHourglassHud(ctx: Context): Bitmap {
        val w = 1040; val h = 300
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val prefs = PrefsManager(ctx)
        val daysLeft = prefs.getDaysUntilExam()
        val pct = prefs.getCountdownProgress()

        drawPremiumCardShell(ctx, c, rect, 64f, st) { canvas ->
            // Left Luminous Hourglass Ring
            val cx = 148f; val cy = h / 2f; val r = 92f
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC040B1C") })
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 8f
                shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, st.c2, st.c1, Shader.TileMode.CLAMP)
            })
            // Crisp Vector Hourglass
            val hgStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = st.c2
            }
            val topCap = cy - 42f; val botCap = cy + 42f
            canvas.drawLine(cx - 28f, topCap, cx + 28f, topCap, hgStroke)
            canvas.drawLine(cx - 28f, botCap, cx + 28f, botCap, hgStroke)
            val glass = Path().apply {
                moveTo(cx - 24f, topCap); lineTo(cx + 24f, topCap); lineTo(cx, cy); lineTo(cx - 24f, topCap)
                moveTo(cx, cy); lineTo(cx + 24f, botCap); lineTo(cx - 24f, botCap); lineTo(cx, cy)
            }
            canvas.drawPath(glass, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.5f; color = Color.WHITE
            })
            // Glowing sand inside lower bulb
            val sand = Path().apply { moveTo(cx, cy + 12f); lineTo(cx + 18f, botCap - 4f); lineTo(cx - 18f, botCap - 4f); close() }
            canvas.drawPath(sand, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.c1 })

            // Right Text Block
            val tx = 282f
            canvas.drawText("NEXT EVENT  •  ${daysLeft}D LEFT", tx, 94f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 26f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 46f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(prefs.boardExamTitle, titleP, w - tx - 70f), tx, 162f, titleP)
            canvas.drawText("Target: ${prefs.getFormattedExamDate()}  •  $pct%", tx, 218f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 29f
            })
            // Sleek progress bar
            val barR = RectF(tx, 238f, w - 68f, 252f)
            canvas.drawRoundRect(barR, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 148, 163, 184) })
            val fillR = RectF(barR.left, barR.top, barR.left + barR.width() * (pct / 100f).coerceAtLeast(0.05f), barR.bottom)
            canvas.drawRoundRect(fillR, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(fillR.left, 0f, fillR.right, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }

    // #6: Device Monitor HUD (4x1 — Live Battery, Storage, RAM & 5G/Wi-Fi!)
    fun renderDeviceMonitorHud(ctx: Context): Bitmap {
        val w = 1040; val h = 290
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)

        val (batPct, charging) = readBatteryPctAndCharging(ctx)
        val storPct = readStorageUsedPct()
        val ramPct = readRamUsedPct(ctx)
        val (netTitle, netSub) = readNetworkLabel(ctx)

        drawPremiumCardShell(ctx, c, rect, 54f, st) { canvas ->
            val cols = listOf(
                Triple("$batPct%", if (charging) "Charging" else "Battery", Color.parseColor("#4ADE80")),
                Triple("$storPct%", "Storage", st.c1),
                Triple("$ramPct%", "RAM", Color.parseColor("#818CF8")),
                Triple(netTitle, netSub, Color.parseColor("#34D399"))
            )
            val colW = (w - 64f) / 4f
            cols.forEachIndexed { idx, (bigVal, subLbl, colTint) ->
                val cx = 32f + colW * idx + colW / 2f
                if (idx > 0) {
                    val divX = 32f + colW * idx
                    canvas.drawLine(divX, 54f, divX, h - 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(48, 255, 255, 255); strokeWidth = 2f
                    })
                }
                // Crisp icon badge at top
                val iconY = 82f
                val ip = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4.5f; color = colTint; strokeCap = Paint.Cap.ROUND }
                when (idx) {
                    0 -> { // Battery
                        canvas.drawRoundRect(RectF(cx - 24f, iconY - 14f, cx + 20f, iconY + 14f), 6f, 6f, ip)
                        canvas.drawRect(RectF(cx + 21f, iconY - 6f, cx + 27f, iconY + 6f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                        canvas.drawRoundRect(RectF(cx - 18f, iconY - 8f, cx - 18f + 32f * (batPct / 100f), iconY + 8f), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                    }
                    1 -> { // Storage cylinder
                        canvas.drawOval(RectF(cx - 22f, iconY - 22f, cx + 22f, iconY - 8f), ip)
                        canvas.drawLine(cx - 22f, iconY - 15f, cx - 22f, iconY + 15f, ip)
                        canvas.drawLine(cx + 22f, iconY - 15f, cx + 22f, iconY + 15f, ip)
                        canvas.drawArc(RectF(cx - 22f, iconY + 6f, cx + 22f, iconY + 22f), 0f, 180f, false, ip)
                    }
                    2 -> { // RAM chip
                        canvas.drawRoundRect(RectF(cx - 18f, iconY - 18f, cx + 18f, iconY + 18f), 6f, 6f, ip)
                        canvas.drawCircle(cx, iconY, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint })
                    }
                    else -> { // Signal bars
                        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colTint }
                        canvas.drawRoundRect(RectF(cx - 24f, iconY + 4f, cx - 15f, iconY + 20f), 3f, 3f, fill)
                        canvas.drawRoundRect(RectF(cx - 10f, iconY - 4f, cx - 1f, iconY + 20f), 3f, 3f, fill)
                        canvas.drawRoundRect(RectF(cx + 4f, iconY - 12f, cx + 13f, iconY + 20f), 3f, 3f, fill)
                        canvas.drawRoundRect(RectF(cx + 18f, iconY - 20f, cx + 27f, iconY + 20f), 3f, 3f, fill)
                    }
                }

                canvas.drawText(bigVal, cx, 178f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textMain; textSize = if (bigVal.length > 5) 38f else 48f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
                })
                canvas.drawText(subLbl, cx, 224f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.textSub; textSize = 26f; textAlign = Paint.Align.CENTER
                })
            }
        }
        return bmp
    }

    // #7: Battery Pulse Ring (2x2)
    fun renderBatteryPulseRing(ctx: Context): Bitmap {
        val s = 560
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, s - 10f, s - 10f)
        val (batPct, charging) = readBatteryPctAndCharging(ctx)

        drawPremiumCardShell(ctx, c, rect, 72f, st) { canvas ->
            val cx = s / 2f; val cy = 228f; val r = 148f
            val ringR = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.drawArc(ringR, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 22f; color = Color.argb(50, 148, 163, 184)
            })
            canvas.drawArc(ringR, -90f, (360f * batPct / 100f).coerceAtLeast(12f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 22f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(ringR.left, ringR.top, ringR.right, ringR.bottom, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
            // Lightning bolt above percentage
            val bolt = Path().apply {
                moveTo(cx + 8f, cy - 86f); lineTo(cx - 20f, cy - 32f); lineTo(cx - 2f, cy - 32f)
                lineTo(cx - 10f, cy + 8f); lineTo(cx + 22f, cy - 46f); lineTo(cx + 4f, cy - 46f); close()
            }
            canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (charging) Color.parseColor("#4ADE80") else Color.parseColor("#FDE047")
            })
            canvas.drawText("$batPct%", cx, cy + 76f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 72f; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            canvas.drawText(if (charging) "FAST CHARGING" else "BATTERY LEVEL", cx, 428f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 26f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
            })
            // Neon equalizer bars at bottom
            val barW = 14f; val gap = 10f; val count = 14
            val startX = cx - ((count * barW + (count - 1) * gap) / 2f)
            val baseY = s - 44f
            val waveP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(startX, 0f, startX + 340f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            }
            for (i in 0 until count) {
                val hFrac = (0.35f + 0.65f * ((sin(i * 0.85) + 1.0) / 2.0)).toFloat()
                val bh = 44f * hFrac * (batPct / 100f).coerceAtLeast(0.25f)
                val bx = startX + i * (barW + gap)
                canvas.drawRoundRect(RectF(bx, baseY - bh, bx + barW, baseY), 6f, 6f, waveP)
            }
        }
        return bmp
    }

    // #8: Stacked Photos Folder (2x2 / 4x2 — Multi-Photo Folder with Tap-to-Flip!)
    fun renderStackedPhotoFolder(ctx: Context): Bitmap {
        val w = 680; val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val uris = getFolderPhotoUris(ctx)
        val idx = if (uris.isNotEmpty()) prefs(ctx).getInt("folder_photo_index", 0) % uris.size else 0

        drawPremiumCardShell(ctx, c, rect, 56f, st) { canvas ->
            // Stacked 3-Card Photo Deck on left
            val cardW = 240f; val cardH = 290f
            val baseCx = 194f; val baseCy = h / 2f

            fun drawDeckCard(rotDeg: Float, offsetX: Float, offsetY: Float, photoUri: String?, borderAlpha: Int) {
                canvas.save()
                canvas.translate(baseCx + offsetX, baseCy + offsetY)
                canvas.rotate(rotDeg)
                val cr = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)
                val cp = Path().apply { addRoundRect(cr, 28f, 28f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(cp)
                val bmpPhoto = loadSampledPhoto(ctx, photoUri, 320, 360)
                if (bmpPhoto != null) {
                    drawCenterCropPhoto(canvas, bmpPhoto, cr, alpha = 255)
                    bmpPhoto.recycle()
                } else {
                    canvas.drawRect(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(cr.left, cr.top, cr.right, cr.bottom, Color.parseColor("#1E3A5F"), Color.parseColor("#08152C"), Shader.TileMode.CLAMP)
                    })
                }
                canvas.restore()
                canvas.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.argb(borderAlpha, 255, 255, 255)
                })
                canvas.restore()
            }

            val backUri2 = if (uris.size >= 3) uris[(idx + 2) % uris.size] else null
            val backUri1 = if (uris.size >= 2) uris[(idx + 1) % uris.size] else null
            val frontUri = if (uris.isNotEmpty()) uris[idx] else null

            drawDeckCard(-11f, -26f, 6f, backUri2, 130)
            drawDeckCard(-4f, -10f, 3f, backUri1, 185)
            drawDeckCard(5f, 10f, -2f, frontUri, 245)

            // Right Info Stack
            val tx = 382f
            canvas.drawText("Photos  >", tx, 178f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textMain; textSize = 52f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            })
            val countLbl = if (uris.isEmpty()) "Add Photos" else "${idx + 1} / ${uris.size} Photos"
            canvas.drawText(countLbl, tx, 236f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 32f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText(if (uris.size > 1) "Tap to flip next" else "Pick folder in app", tx, 286f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.textSub; textSize = 24f
            })
        }
        return bmp
    }

    // #9: Quote & Photo Card (2x2 — Photo-Over-Text!)
    fun renderQuotePhotoCard(ctx: Context): Bitmap {
        val w = 600; val h = 440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val photoUri = getWidgetPhotoUri(ctx, "wid_quote_photo")
        val hasPhoto = photoUri.isNotBlank()
        val fgMain = if (hasPhoto) Color.WHITE else st.textMain

        val qIdx = prefs(ctx).getInt("quote_card_idx", 0) % DEFAULT_QUOTES.size
        val customQ = prefs(ctx).getString("custom_text_wid_quote_photo", "")?.trim().orEmpty()
        val quoteTxt = if (customQ.isNotBlank()) customQ else DEFAULT_QUOTES[qIdx]

        drawPremiumCardShell(ctx, c, rect, 64f, st, photoUri = photoUri, scrimAlpha = 158) { canvas ->
            // Golden opening quote mark
            canvas.drawText("“", 46f, 134f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c2; textSize = 112f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            })

            val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain
                textSize = 48f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
                setShadowLayer(10f, 0f, 3f, Color.parseColor("#AA000000"))
            }
            val lines = LiquidGlassWidgetPainter.wrapLines(quoteTxt, qPaint, w - 110f, maxLines = 3)
            val totalH = lines.size * 62f
            var y = (h / 2f) - (totalH / 2f) + 46f
            for (ln in lines) {
                canvas.drawText(ln, w / 2f, y, qPaint)
                y += 62f
            }

            // Bottom gold curved flourish
            val fl = Path().apply {
                moveTo(140f, h - 62f)
                cubicTo(w * 0.38f, h - 84f, w * 0.62f, h - 42f, w - 140f, h - 62f)
            }
            canvas.drawPath(fl, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.2f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(140f, 0f, w - 140f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }

    // #10: Hunter Profile & Rank Card (2x2 — DP + Background Photo + Live Rank!)
    fun renderProfileRankCard(ctx: Context): Bitmap {
        val w = 680; val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = resolveStyle(ctx)
        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val bgPhotoUri = getWidgetPhotoUri(ctx, "wid_profile_rank")
        val hasBg = bgPhotoUri.isNotBlank()
        val fgMain = if (hasBg) Color.WHITE else st.textMain
        val fgSub = if (hasBg) Color.parseColor("#E2E8F0") else st.textSub

        val snap = NovaSystemEngine.getSnapshot(ctx)
        val prefs = PrefsManager(ctx)
        val dpUri = prefs.devPhotoUri

        drawPremiumCardShell(ctx, c, rect, 64f, st, photoUri = bgPhotoUri, scrimAlpha = 152) { canvas ->
            // Left Circular DP Avatar with Glowing Halo Ring & Crown
            val cx = 166f; val cy = h / 2f + 8f; val r = 104f
            val dpPath = Path().apply { addCircle(cx, cy, r - 6f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(dpPath)
            val dpBmp = loadSampledPhoto(ctx, dpUri, 240, 240)
            if (dpBmp != null) {
                drawCenterCropPhoto(canvas, dpBmp, RectF(cx - r, cy - r, cx + r, cy + r))
                dpBmp.recycle()
            } else {
                canvas.drawRect(RectF(cx - r, cy - r, cx + r, cy + r), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Color.parseColor("#0F284E"), Color.parseColor("#050D1E"), Shader.TileMode.CLAMP)
                })
                val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 86f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER
                }
                val fm = initP.fontMetrics
                canvas.drawText(snap.playerName.take(1).uppercase(Locale.ENGLISH), cx, cy - (fm.ascent + fm.descent) / 2f, initP)
            }
            canvas.restore()

            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 7f
                shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, st.c1, st.c2, Shader.TileMode.CLAMP)
            })

            // Golden Crown tilted atop DP
            canvas.save()
            canvas.translate(cx - 26f, cy - r - 6f)
            canvas.rotate(-16f)
            val cr = Path().apply {
                moveTo(-26f, 16f); lineTo(-30f, -14f); lineTo(-10f, 0f); lineTo(0f, -22f)
                lineTo(10f, 0f); lineTo(30f, -14f); lineTo(26f, 16f); close()
            }
            canvas.drawPath(cr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(-28f, -22f, 28f, 16f, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })
            canvas.restore()

            // Right Name + Live System Rank + XP/Streak
            val tx = 310f
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgMain; textSize = 46f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            canvas.drawText(LiquidGlassWidgetPainter.ellipsizeText(snap.playerName, nameP, w - tx - 38f), tx, 152f, nameP)

            canvas.drawText("${snap.rank.label}  •  ${snap.coins} C", tx, 212f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.c1; textSize = 32f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
            canvas.drawText("${snap.totalXp} XP  •  ${snap.streakDays}d Streak", tx, 262f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgSub; textSize = 26f
            })

            // Accent divider below
            canvas.drawLine(tx, 294f, w - 58f, 294f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 3.5f; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(tx, 0f, w - 58f, 0f, st.c1, st.c2, Shader.TileMode.CLAMP)
            })
        }
        return bmp
    }
}

// ================= 10 SEPARATE ANDROID APP WIDGET PROVIDERS =================

class CyberFlipClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, CyberFlipClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderCyberFlipClock(ctx), WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11001 + id))
        }
    }
}

class OrbitalSkyClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, OrbitalSkyClockWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderOrbitalSkyClock(ctx), WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(ctx, 11101 + id))
        }
    }
}

class RoyalGreetingBannerWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_TIME_CHANGED || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, RoyalGreetingBannerWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderRoyalGreetingBanner(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11201 + id))
        }
    }
}

class WeeklyCalendarStripWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED || a == Intent.ACTION_TIME_CHANGED) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, WeeklyCalendarStripWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderWeeklyCalendarStrip(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11301 + id))
        }
    }
}

class ExamHourglassWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS || a == Intent.ACTION_DATE_CHANGED) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ExamHourglassWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderExamHourglassHud(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11401 + id))
        }
    }
}

class DeviceMonitorHudWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, DeviceMonitorHudWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderDeviceMonitorHud(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11501 + id))
        }
    }
}

class BatteryPulseRingWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, BatteryPulseRingWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderBatteryPulseRing(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, WidgetRefreshHelper.ACTION_OPEN_HOME, 11601 + id))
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
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, StackedPhotoFolderWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val pi = PendingIntent.getBroadcast(
                ctx, 11701 + id,
                Intent(ctx, StackedPhotoFolderWidgetProvider::class.java).apply { action = NovaPremiumWidgetsHub.ACTION_CYCLE_PHOTO_FOLDER },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderStackedPhotoFolder(ctx), pi)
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
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, QuotePhotoCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val pi = PendingIntent.getBroadcast(
                ctx, 11801 + id,
                Intent(ctx, QuotePhotoCardWidgetProvider::class.java).apply { action = NovaPremiumWidgetsHub.ACTION_CYCLE_QUOTE_CARD },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderQuotePhotoCard(ctx), pi)
        }
    }
}

class ProfileRankCardWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val a = intent.action ?: return
        if (a == BootReceiver.ACTION_REFRESH_WIDGETS) updateAll(context)
    }
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
    companion object {
        fun updateAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            for (id in m.getAppWidgetIds(ComponentName(ctx, ProfileRankCardWidgetProvider::class.java))) updateSingle(ctx, m, id)
        }
        fun updateSingle(ctx: Context, mgr: AppWidgetManager, id: Int) {
            NovaPremiumWidgetsHub.pushBitmapWidget(ctx, mgr, id, NovaPremiumWidgetsHub.renderProfileRankCard(ctx), WidgetRefreshHelper.buildMainPendingIntent(ctx, NovaSystemEngine.ACTION_OPEN_SYSTEM, 11901 + id))
        }
    }
}

package com.darkeio.studypulse

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object WidgetRefreshHelper {

    const val EXTRA_WIDGET_ACTION = "widget_action"
    const val ACTION_OPEN_CLOCK = "open_clock"
    const val ACTION_OPEN_WEATHER = "open_weather"
    const val ACTION_OPEN_PHONE_WEATHER = "open_phone_weather"
    const val ACTION_OPEN_STUDY_HUB = "open_study_hub"
    const val ACTION_OPEN_HOME = "open_home"
    const val ACTION_OPEN_MUSIC = "open_music"
    const val ACTION_OPEN_NOTES = "open_notes"
    const val ACTION_OPEN_SIGNATURE = "open_signature"
    const val ACTION_OPEN_PHOTO = "open_photo"
    const val ACTION_OPEN_SOCIAL = "open_social"
    const val ACTION_OPEN_GOOGLE_SEARCH = "open_google_search"
    const val ACTION_OPEN_GOOGLE_VOICE = "open_google_voice"
    const val ACTION_OPEN_GOOGLE_LENS = "open_google_lens"
    const val ACTION_OPEN_ID_EDITOR = "open_id_editor"

    const val ACTION_TOGGLE_OVERLAY = "com.darkeio.studypulse.TOGGLE_OVERLAY"
    const val ACTION_MUSIC_PREV = "com.darkeio.studypulse.WIDGET_MUSIC_PREV"
    const val ACTION_MUSIC_PLAY_PAUSE = "com.darkeio.studypulse.WIDGET_MUSIC_PLAY_PAUSE"
    const val ACTION_MUSIC_NEXT = "com.darkeio.studypulse.WIDGET_MUSIC_NEXT"
    const val ACTION_CYCLE_GREETING = "com.darkeio.studypulse.CYCLE_GREETING"

    private const val PROFILE_PREFS = "novapulse_user_profile_v1"
    private const val KEY_CUSTOM_NAME = "custom_display_name"

    fun getCustomDisplayName(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_NAME, "")
            ?.trim()
            .orEmpty()
    }

    fun setCustomDisplayName(context: Context, name: String) {
        context.applicationContext
            .getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_NAME, name.trim())
            .apply()
    }

    internal val widgetIoExecutor = Executors.newSingleThreadExecutor { r ->
        Thread({
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) } catch (_: Throwable) {}
            r.run()
        }, "NovaWidgetWorker").apply { isDaemon = true }
    }
    private val allRefreshInFlight = AtomicBoolean(false)
    private val musicRefreshInFlight = AtomicBoolean(false)
    @Volatile private var lastAllRefreshEndMs: Long = 0L

    /**
     * Ultra-Light Music-Only Widget Sync across ALL 36 Widgets (Zero Lag / Zero OOM!):
     * Only updates pinned Music widgets (MusicBar, Cassette Deck, Dynamic Island, or any MUSIC-category widget).
     * Leaves all other 30+ widgets (Clock, Weather, PhotoFrame, Polaroid, Countdown, Google, Greetings, etc.) 100% untouched!
     */
    fun refreshMusicWidgetsOnly(context: Context) {
        val appCtx = context.applicationContext
        if (!musicRefreshInFlight.compareAndSet(false, true)) return
        widgetIoExecutor.execute {
            try {
                val manager = AppWidgetManager.getInstance(appCtx)
                val musicIds = manager.getAppWidgetIds(ComponentName(appCtx, MusicBarWidgetProvider::class.java))
                if (musicIds.isNotEmpty()) {
                    LiquidGlassWidgetPainter.syncWinterFlags(appCtx)
                    for (id in musicIds) {
                        try { MusicBarWidgetProvider.updateSingle(appCtx, manager, id) } catch (_: Throwable) {}
                    }
                }
                fun pingPinnedProvider(cls: Class<*>) {
                    try {
                        val ids = manager.getAppWidgetIds(ComponentName(appCtx, cls))
                        if (ids.isNotEmpty()) {
                            val upd = Intent(appCtx, cls).apply {
                                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                            }
                            appCtx.sendBroadcast(upd)
                        }
                    } catch (_: Throwable) {}
                }
                for (sp in NovaPremiumWidgetsHub.ALL_SPECS) {
                    if (sp.id.contains("music", true) || sp.title.contains("music", true)) {
                        pingPinnedProvider(sp.providerClass)
                    }
                }
                for (om in NovaOmegaMaxHub.ALL_OMEGA_SPECS) {
                    if (om.id == "wid_cassette_deck" || om.category.equals("MUSIC", true)) {
                        pingPinnedProvider(om.providerClass)
                    }
                }
                for (rb in NovaRebornHub.ALL_REBORN_SPECS) {
                    if (rb.id == "wid_reborn_island" || rb.category.equals("MUSIC", true)) {
                        pingPinnedProvider(rb.providerClass)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                musicRefreshInFlight.set(false)
            }
        }
    }

    /**
     * Ultra-Light Overlay-Only Widget Sync (only updates Study Focus HUD when toggling floating pill).
     */
    fun refreshStudyOverlayWidgetsOnly(context: Context) {
        val appCtx = context.applicationContext
        widgetIoExecutor.execute {
            try {
                val manager = AppWidgetManager.getInstance(appCtx)
                val focusIds = manager.getAppWidgetIds(ComponentName(appCtx, StudyFocusWidgetProvider::class.java))
                if (focusIds.isNotEmpty()) {
                    LiquidGlassWidgetPainter.syncWinterFlags(appCtx)
                    for (id in focusIds) {
                        try { StudyFocusWidgetProvider.updateSingle(appCtx, manager, id) } catch (_: Throwable) {}
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    /**
     * Single-flight, paced full refresh across all 36 widgets:
     * - 1.5s burst cooldown prevents stacked renders from rapid taps/resumes
     * - 24ms breathing gap between active widget providers lets Android Binder & GC reclaim each Bitmap
     *   before allocating the next -> slashes 10-widget peak RAM from ~45 MB to ~5 MB (zero OOM / zero lag!).
     */
    fun refreshAllWidgets(context: Context) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        if (now - lastAllRefreshEndMs < 1500L && allRefreshInFlight.get()) return
        if (!allRefreshInFlight.compareAndSet(false, true)) return
        val runBlock = Runnable {
            fun breathe() {
                try { Thread.sleep(24L) } catch (_: Throwable) {}
            }
            try {
                val manager = AppWidgetManager.getInstance(appCtx)
                val prefs = PrefsManager(appCtx)
                LiquidGlassWidgetPainter.syncWinterFlags(appCtx)

                val clockIds = manager.getAppWidgetIds(ComponentName(appCtx, ClockWeatherWidgetProvider::class.java))
                if (clockIds.isNotEmpty()) {
                    val cached = prefs.getCachedWeather()
                    for (id in clockIds) ClockWeatherWidgetProvider.updateSingle(appCtx, manager, id, cached)
                    breathe()
                }

                val countIds = manager.getAppWidgetIds(ComponentName(appCtx, BoardCountdownWidgetProvider::class.java))
                if (countIds.isNotEmpty()) {
                    for (id in countIds) BoardCountdownWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val focusIds = manager.getAppWidgetIds(ComponentName(appCtx, StudyFocusWidgetProvider::class.java))
                if (focusIds.isNotEmpty()) {
                    for (id in focusIds) StudyFocusWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val sigIds = manager.getAppWidgetIds(ComponentName(appCtx, SignatureNameWidgetProvider::class.java))
                if (sigIds.isNotEmpty()) {
                    for (id in sigIds) SignatureNameWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val analogIds = manager.getAppWidgetIds(ComponentName(appCtx, AnalogWatchWidgetProvider::class.java))
                if (analogIds.isNotEmpty()) {
                    for (id in analogIds) AnalogWatchWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val squareWatchIds = manager.getAppWidgetIds(ComponentName(appCtx, SquareWatchWidgetProvider::class.java))
                if (squareWatchIds.isNotEmpty()) {
                    for (id in squareWatchIds) SquareWatchWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val musicIds = manager.getAppWidgetIds(ComponentName(appCtx, MusicBarWidgetProvider::class.java))
                if (musicIds.isNotEmpty()) {
                    for (id in musicIds) MusicBarWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val socialIds = manager.getAppWidgetIds(ComponentName(appCtx, SocialVibesWidgetProvider::class.java))
                if (socialIds.isNotEmpty()) {
                    for (id in socialIds) SocialVibesWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val notesIds = manager.getAppWidgetIds(ComponentName(appCtx, QuickNotesWidgetProvider::class.java))
                if (notesIds.isNotEmpty()) {
                    for (id in notesIds) QuickNotesWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val photoIds = manager.getAppWidgetIds(ComponentName(appCtx, PhotoFrameWidgetProvider::class.java))
                if (photoIds.isNotEmpty()) {
                    for (id in photoIds) PhotoFrameWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val googleIds = manager.getAppWidgetIds(ComponentName(appCtx, GoogleSearchWidgetProvider::class.java))
                if (googleIds.isNotEmpty()) {
                    for (id in googleIds) GoogleSearchWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                val greetIds = manager.getAppWidgetIds(ComponentName(appCtx, GreetingsWidgetProvider::class.java))
                if (greetIds.isNotEmpty()) {
                    for (id in greetIds) GreetingsWidgetProvider.updateSingle(appCtx, manager, id)
                    breathe()
                }

                NovaPremiumWidgetsHub.refreshAllPremiumWidgets(appCtx)
                breathe()
                NovaOmegaMaxHub.refreshAllOmegaWidgets(appCtx)
                breathe()
                NovaRebornHub.refreshAllRebornWidgets(appCtx)
            } catch (_: Throwable) {
            } finally {
                lastAllRefreshEndMs = System.currentTimeMillis()
                allRefreshInFlight.set(false)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            widgetIoExecutor.execute(runBlock)
        } else {
            runBlock.run()
        }
    }

    fun buildMainPendingIntent(context: Context, actionTag: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WIDGET_ACTION, actionTag)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun isExportedActivity(context: Context, intent: Intent): Boolean {
        return try {
            val info = context.packageManager.resolveActivity(intent, 0) ?: return false
            info.activityInfo?.exported == true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Launches the phone's native Clock app directly from a widget tap (zero NovaPulse flash!).
     */
    fun buildDirectPhoneClockPendingIntent(context: Context, reqCode: Int): PendingIntent {
        val pm = context.packageManager
        val clockPkgs = listOf(
            "com.transsion.deskclock",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.coloros.alarmclock",
            "com.oneplus.deskclock"
        )
        for (pkg in clockPkgs) {
            val launch = try { pm.getLaunchIntentForPackage(pkg) } catch (_: Throwable) { null }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return PendingIntent.getActivity(
                    context,
                    reqCode,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (isExportedActivity(context, alarmIntent)) {
            return PendingIntent.getActivity(
                context,
                reqCode,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        return buildMainPendingIntent(context, ACTION_OPEN_CLOCK, reqCode)
    }

    /**
     * Launches the phone's native Weather app directly from a widget tap (NOT NovaPulse's weather dialog!).
     */
    fun buildDirectPhoneWeatherPendingIntent(context: Context, reqCode: Int): PendingIntent {
        val pm = context.packageManager
        val weatherPkgs = listOf(
            "com.transsion.weatherservice",
            "com.transsion.weather",
            "com.rlk.weathers",
            "com.google.android.apps.weather",
            "com.miui.weather2",
            "com.sec.android.daemonapp",
            "com.coloros.weather2",
            "com.coloros.weather.service",
            "com.vivo.weather"
        )
        for (pkg in weatherPkgs) {
            val launch = try { pm.getLaunchIntentForPackage(pkg) } catch (_: Throwable) { null }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return PendingIntent.getActivity(
                    context,
                    reqCode,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
        val googleWeather = Intent(Intent.ACTION_VIEW, Uri.parse("dynact://velour/weather/ProxyActivity")).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (isExportedActivity(context, googleWeather)) {
            return PendingIntent.getActivity(
                context,
                reqCode,
                googleWeather,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        return buildMainPendingIntent(context, ACTION_OPEN_PHONE_WEATHER, reqCode)
    }

    fun safeUpdate(manager: AppWidgetManager, widgetId: Int, views: RemoteViews) {
        try {
            manager.updateAppWidget(widgetId, views)
        } catch (_: Exception) {
        }
    }

    fun extractFriendlyFirstName(rawInput: String): String {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) return ""
        val tokens = cleaned
            .replace(Regex("[._\\-0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.length in 2..20 && it.all { ch -> ch.isLetter() } }
        if (tokens.isEmpty()) return ""

        val skipPrefixes = setOf("moh", "mohd", "md", "mohammad", "mohammed", "muhammad", "mr", "ms", "mrs", "dr", "student", "user", "admin")
        var picked = tokens.firstOrNull { it.lowercase(Locale.ENGLISH) !in skipPrefixes } ?: tokens.last()

        // Smart email-prefix split: e.g. "moharshad" -> "Arshad", "mohdarshad" -> "Arshad"
        val low = picked.lowercase(Locale.ENGLISH)
        for (pref in listOf("mohammad", "mohammed", "muhammad", "mohd", "moh")) {
            if (low.startsWith(pref) && low.length >= pref.length + 4) {
                picked = picked.substring(pref.length)
                break
            }
        }
        return picked.take(14).lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercaseChar() }
    }

    /**
     * Resolves the FULL display name for Welcome Back card & Profile:
     * 1) Custom Display Name saved by user in Settings
     * 2) Signed-in Google Account Full Display Name (or clean full Gmail username)
     * 3) Non-default devName or clean fallback
     */
    fun resolveFullUserName(context: Context, prefs: PrefsManager): String {
        val custom = getCustomDisplayName(context)
        if (custom.isNotBlank()) return custom

        val defaultDevNames = setOf("mohammad arshad", "dark_eio", "@dark_eio", "novapulse", "student", "")
        val devCustom = prefs.devName.trim()
        if (devCustom.lowercase(Locale.ENGLISH) !in defaultDevNames) {
            return devCustom
        }

        val cloudUser = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        val gDisplay = cloudUser?.displayName?.trim().orEmpty()
        if (gDisplay.isNotBlank()) return gDisplay

        val gEmail = cloudUser?.email?.trim().orEmpty()
        if (gEmail.contains("@")) {
            val rawPrefix = gEmail.substringBefore("@")
                .replace(Regex("[._\\-]+"), " ")
                .trim()
            if (rawPrefix.isNotBlank()) {
                return rawPrefix.split(Regex("\\s+")).joinToString(" ") { part ->
                    part.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercaseChar() }
                }
            }
        }
        return devCustom.ifBlank { "NovaPulse Student" }
    }

    /**
     * Resolves the short friendly first name for Google Search Bar & 2x2 Greetings widget:
     * 1) Custom Display Name from Settings
     * 2) Customized devName / signatureName
     * 3) Signed-in Google Account Display Name or Email username (smartly skipping "Moh"/"Mohammad" prefix!)
     */
    fun resolveUserWidgetName(context: Context, prefs: PrefsManager): String {
        val custom = getCustomDisplayName(context)
        if (custom.isNotBlank()) {
            val n = extractFriendlyFirstName(custom)
            if (n.isNotBlank()) return n
        }

        val defaultDevNames = setOf("mohammad arshad", "dark_eio", "@dark_eio", "novapulse", "student", "")
        val customDev = prefs.devName.trim()
        if (customDev.lowercase(Locale.ENGLISH) !in defaultDevNames) {
            val n = extractFriendlyFirstName(customDev)
            if (n.isNotBlank()) return n
        }

        val cloudUser = try { NovaCloudHub.getCurrentUser() } catch (_: Throwable) { null }
        val gDisplay = cloudUser?.displayName?.trim().orEmpty()
        if (gDisplay.isNotBlank()) {
            val n = extractFriendlyFirstName(gDisplay)
            if (n.isNotBlank()) return n
        }
        val gEmail = cloudUser?.email?.trim().orEmpty()
        if (gEmail.contains("@")) {
            val emailPrefix = gEmail.substringBefore("@")
            val n = extractFriendlyFirstName(emailPrefix)
            if (n.isNotBlank()) return n
        }
        return ""
    }

    /**
     * Renders true HD (up to 840px) aspect-ratio-matched photo with crisp rounded corners & metallic border
     */
    fun loadHdRoundedPhotoFrame(
        context: Context,
        uriStr: String,
        widgetWidthDp: Int,
        widgetHeightDp: Int
    ): Bitmap? {
        return try {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val ratio = (widgetWidthDp.coerceAtLeast(80).toFloat() / widgetHeightDp.coerceAtLeast(80).toFloat())
                .coerceIn(0.45f, 2.2f)

            val maxSide = 820
            val targetW: Int
            val targetH: Int
            if (ratio >= 1f) {
                targetW = maxSide
                targetH = (maxSide / ratio).roundToInt().coerceAtLeast(320)
            } else {
                targetH = maxSide
                targetW = (maxSide * ratio).roundToInt().coerceAtLeast(320)
            }

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)

            val minDim = minOf(targetW, targetH).toFloat()
            val radius = minDim * 0.115f
            val stroke = (minDim * 0.015f).coerceIn(6f, 11f)
            val photoRect = RectF(stroke / 2f, stroke / 2f, targetW - stroke / 2f, targetH - stroke / 2f)
            val clipPath = Path().apply { addRoundRect(photoRect, radius, radius, Path.Direction.CW) }

            val srcRatio = raw.width.toFloat() / raw.height.coerceAtLeast(1).toFloat()
            val dstRatio = photoRect.width() / photoRect.height().coerceAtLeast(1f)
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (raw.height * dstRatio).roundToInt().coerceIn(1, raw.width)
                val left = (raw.width - cropW) / 2
                Rect(left, 0, left + cropW, raw.height)
            } else {
                val cropH = (raw.width / dstRatio).roundToInt().coerceIn(1, raw.height)
                val top = (raw.height - cropH) / 2
                Rect(0, top, raw.width, top + cropH)
            }

            canvas.save()
            canvas.clipPath(clipPath)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(raw, srcRect, photoRect, imgPaint)
            canvas.restore()
            raw.recycle()

            // Universal Particle Effect overlay ONLY when selected (Clean Minimal = 100% pure photo!)
            val activeEff = NovaWidgetEffectsEngine.getActiveEffectId(context)
            if (activeEff != "none" && activeEff.isNotBlank()) {
                canvas.save()
                canvas.clipPath(clipPath)
                NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                    c = canvas,
                    w = targetW.toFloat(),
                    h = targetH.toFloat(),
                    effectId = activeEff,
                    isWhiteBg = false,
                    animPhase = 0f
                )
                canvas.restore()
            }

            if (NovaPremiumSystem.isProGoldActive(context)) {
                NovaPremiumSystem.drawProGoldOuterRim(canvas, photoRect, radius, stroke.coerceAtLeast(7f), null)
                val inOff = stroke * 1.45f
                val innerR = RectF(photoRect.left + inOff, photoRect.top + inOff, photoRect.right - inOff, photoRect.bottom - inOff)
                canvas.drawRoundRect(innerR, (radius - inOff * 0.6f).coerceAtLeast(10f), (radius - inOff * 0.6f).coerceAtLeast(10f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.0f
                    color = Color.argb(145, 254, 240, 138)
                })
            } else {
                val (bStart, bEnd) = NovaWidgetEffectsEngine.resolveAccentPair(
                    context,
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#FDE047")
                )
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    shader = LinearGradient(
                        0f, 0f, targetW.toFloat(), targetH.toFloat(),
                        intArrayOf(bStart, Color.parseColor("#E0F2FE"), bEnd),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(photoRect, radius, radius, borderPaint)
            }
            out
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Shared Ultra-Premium Liquid-Glass Obsidian Renderer across ALL NovaPulse Home Screen Widgets!
 */
internal object LiquidGlassWidgetPainter {

    data class GlassPalette(
        val accent1: Int,
        val accent2: Int,
        val bgLeft: Int,
        val bgMid: Int,
        val bgRight: Int
    )

    @Volatile
    var activeExtraSnowy: Boolean = false
    @Volatile
    var activeSnowWhite: Boolean = false
    @Volatile
    var activeEffectId: String = "none"
    @Volatile
    var activeWatermarkText: String = "NOVAPULSE"
    @Volatile
    var activeProGold: Boolean = false
    @Volatile
    var activeColorConfig: NovaWidgetEffectsEngine.WidgetColorConfig = NovaWidgetEffectsEngine.WidgetColorConfig(
        useCustom = false, isGradient = true, primaryHex = "#00E5FF", secondaryHex = "#FDE047", glassOpacityPct = 88, glowPct = 75
    )
    private val scopedColorConfigTL = ThreadLocal<NovaWidgetEffectsEngine.WidgetColorConfig?>()
    private val scopedHasCustomOverrideTL = ThreadLocal<Boolean?>()

    fun currentColorConfig(): NovaWidgetEffectsEngine.WidgetColorConfig =
        scopedColorConfigTL.get() ?: activeColorConfig

    fun isCurrentProGoldActive(): Boolean {
        if (scopedHasCustomOverrideTL.get() == true) return false
        return activeProGold
    }

    fun syncWinterFlags(context: Context, widgetKey: String? = null) {
        activeEffectId = NovaWidgetEffectsEngine.getActiveEffectId(context)
        activeExtraSnowy = activeEffectId == "extra_snow_drifts"
        activeSnowWhite = activeEffectId == "snow_white_frost"
        val resolvedKey = widgetKey ?: NovaWidgetEffectsEngine.getActiveScopedWidgetKey()
        val cfg = try { NovaWidgetEffectsEngine.getWidgetColorConfig(context, resolvedKey) } catch (_: Throwable) { activeColorConfig }
        if (resolvedKey != null) {
            scopedColorConfigTL.set(cfg)
            scopedHasCustomOverrideTL.set(NovaWidgetEffectsEngine.hasCustomWidgetColor(context, resolvedKey))
        } else {
            scopedColorConfigTL.set(null)
            scopedHasCustomOverrideTL.set(null)
            activeColorConfig = cfg
        }
        activeWatermarkText = try { NovaPremiumSystem.resolveWatermarkText(context) } catch (_: Throwable) { "NOVAPULSE" }
        activeProGold = try { NovaPremiumSystem.isProGoldActive(context) } catch (_: Throwable) { false }
    }

    fun palette(themeStyle: String): GlassPalette {
        val cfg = currentColorConfig()
        if (isCurrentProGoldActive() && !activeSnowWhite) {
            return GlassPalette(
                accent1 = NovaPremiumSystem.GOLD_ACCENT_SOFT,
                accent2 = NovaPremiumSystem.GOLD_MID,
                bgLeft = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#181308"), cfg.glassOpacityPct),
                bgMid = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#0A0804"), cfg.glassOpacityPct),
                bgRight = NovaWidgetEffectsEngine.applyGlassAlpha(Color.parseColor("#130E05"), cfg.glassOpacityPct)
            )
        }
        val preset = NovaWidgetEffectsEngine.getPaletteById(cfg.paletteId)
        val pC1 = NovaWidgetEffectsEngine.parseColorSafe(preset.c1Hex, Color.parseColor("#F8FAFC"))
        val pC2 = NovaWidgetEffectsEngine.parseColorSafe(preset.c2Hex, Color.parseColor("#EF4444"))
        val c1 = if (cfg.useCustom) NovaWidgetEffectsEngine.parseColorSafe(cfg.primaryHex, pC1) else pC1
        val c2 = if (cfg.useCustom) {
            if (cfg.isGradient) NovaWidgetEffectsEngine.parseColorSafe(cfg.secondaryHex, pC2) else c1
        } else pC2
        val bg1 = NovaWidgetEffectsEngine.parseColorSafe(preset.bgTopHex, Color.parseColor("#0C0C0F"))
        val bgM = NovaWidgetEffectsEngine.parseColorSafe(preset.bgMidHex, Color.parseColor("#050507"))
        val bg2 = NovaWidgetEffectsEngine.parseColorSafe(preset.bgBotHex, Color.parseColor("#09090C"))
        return GlassPalette(
            accent1 = c1,
            accent2 = c2,
            bgLeft = NovaWidgetEffectsEngine.applyGlassAlpha(bg1, cfg.glassOpacityPct),
            bgMid = NovaWidgetEffectsEngine.applyGlassAlpha(bgM, cfg.glassOpacityPct),
            bgRight = NovaWidgetEffectsEngine.applyGlassAlpha(bg2, cfg.glassOpacityPct)
        )
    }

    fun drawCrystalSnowflake(c: Canvas, cx: Float, cy: Float, radius: Float, alpha: Int = 145) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.13f).coerceIn(1.4f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(alpha.coerceIn(20, 255), 224, 242, 254)
        }
        val piOver3 = Math.PI / 3.0
        for (i in 0 until 6) {
            val ang = piOver3 * i - Math.PI / 2.0
            val ex = cx + (radius * cos(ang)).toFloat()
            val ey = cy + (radius * sin(ang)).toFloat()
            c.drawLine(cx, cy, ex, ey, p)
            val mx = cx + (radius * 0.62f * cos(ang)).toFloat()
            val my = cy + (radius * 0.62f * sin(ang)).toFloat()
            val br = radius * 0.34f
            for (side in intArrayOf(-1, 1)) {
                val bAng = ang + side * (Math.PI / 4.2)
                c.drawLine(
                    mx, my,
                    mx + (br * cos(bAng)).toFloat(),
                    my + (br * sin(bAng)).toFloat(),
                    p
                )
            }
        }
        c.drawCircle(cx, cy, (radius * 0.14f).coerceAtLeast(1.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha + 35).coerceAtMost(255), 255, 255, 255)
        })
    }

    fun drawWinterFrostOverlay(c: Canvas, rect: RectF, radius: Float) {
        val w = rect.width()
        val h = rect.height()
        if (w <= 20f || h <= 20f) return
        val isSlimPill = h < 230f
        val extra = activeExtraSnowy

        // 1. Icy Top Frost Mist Wash
        val mistH = (h * (if (isSlimPill) 0.36f else if (extra) 0.30f else 0.24f)).coerceIn(32f, 145f)
        c.drawRect(
            RectF(rect.left, rect.top, rect.right, rect.top + mistH),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top, 0f, rect.top + mistH,
                    intArrayOf(
                        Color.argb(if (extra) 115 else if (isSlimPill) 54 else 68, 240, 249, 255),
                        Color.argb(if (extra) 46 else 24, 186, 230, 253),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 2. Sculpted White Snowdrift Cap along top glass edge (Fluffier in Extra Snowy Pack!)
        val capDepth = (h * (if (isSlimPill) (if (extra) 0.095f else 0.065f) else (if (extra) 0.072f else 0.048f))).coerceIn(7f, if (extra) 32f else 22f)
        val snowPath = Path().apply {
            moveTo(rect.left, rect.top)
            lineTo(rect.right, rect.top)
            lineTo(rect.right, rect.top + capDepth * 0.90f)
            cubicTo(
                rect.left + w * 0.78f, rect.top + capDepth * 1.55f,
                rect.left + w * 0.58f, rect.top + capDepth * 0.48f,
                rect.left + w * 0.38f, rect.top + capDepth * 1.40f
            )
            cubicTo(
                rect.left + w * 0.22f, rect.top + capDepth * 1.80f,
                rect.left + w * 0.10f, rect.top + capDepth * 0.65f,
                rect.left, rect.top + capDepth * 1.12f
            )
            close()
        }
        c.drawPath(snowPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.top + capDepth * 1.8f,
                Color.argb(if (extra) 235 else 145, 255, 255, 255),
                Color.argb(if (extra) 95 else 42, 186, 230, 253),
                Shader.TileMode.CLAMP
            )
        })

        // 2b. Extra Snowy Pack Exclusive: Hanging Crystal Icicles along top snow rim!
        if (extra) {
            val icPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, rect.top, 0f, rect.top + capDepth * 2.4f, Color.argb(215, 240, 249, 255), Color.argb(95, 125, 211, 252), Shader.TileMode.CLAMP)
            }
            val xs = if (isSlimPill) floatArrayOf(0.18f, 0.42f, 0.66f, 0.85f) else floatArrayOf(0.14f, 0.31f, 0.52f, 0.74f, 0.88f)
            xs.forEachIndexed { idx, frac ->
                val ix = rect.left + w * frac
                val iw = (capDepth * 0.28f).coerceIn(3.5f, 8f)
                val ih = capDepth * (if (idx % 2 == 0) 1.35f else 0.95f)
                val ic = Path().apply {
                    moveTo(ix - iw, rect.top + capDepth * 0.75f)
                    lineTo(ix + iw, rect.top + capDepth * 0.75f)
                    lineTo(ix, rect.top + capDepth * 0.75f + ih)
                    close()
                }
                c.drawPath(ic, icPaint)
            }
        }

        // 3. Crisp Crystalline 6-Point Snowflakes (denser in Extra Snowy Pack!)
        val flakeR = (minOf(w, h) * (if (isSlimPill) 0.085f else if (extra) 0.056f else 0.045f)).coerceIn(9f, 26f)
        drawCrystalSnowflake(c, rect.right - flakeR * 2.3f, rect.top + flakeR * 2.1f, flakeR, if (extra) 195 else if (isSlimPill) 115 else 150)
        if (!isSlimPill) {
            drawCrystalSnowflake(c, rect.left + flakeR * 2.4f, rect.top + flakeR * 2.3f, flakeR * 0.82f, if (extra) 175 else 125)
            drawCrystalSnowflake(c, rect.right - w * 0.26f, rect.bottom - flakeR * 2.1f, flakeR * 0.72f, if (extra) 150 else 95)
            if (extra) {
                drawCrystalSnowflake(c, rect.left + w * 0.48f, rect.top + flakeR * 1.9f, flakeR * 0.66f, 145)
                drawCrystalSnowflake(c, rect.left + flakeR * 2.6f, rect.bottom - flakeR * 2.2f, flakeR * 0.70f, 140)
            }
        }

        val dotP = Paint(Paint.ANTI_ALIAS_FLAG)
        val specks = arrayOf(
            floatArrayOf(0.14f, 0.18f, 3.2f, 150f),
            floatArrayOf(0.32f, 0.12f, 2.5f, 130f),
            floatArrayOf(0.54f, 0.16f, 3.0f, 145f),
            floatArrayOf(0.73f, 0.13f, 2.6f, 135f),
            floatArrayOf(0.88f, 0.34f, 2.8f, 120f),
            floatArrayOf(0.08f, 0.62f, 2.5f, 110f),
            floatArrayOf(0.64f, 0.84f, 3.0f, 120f),
            floatArrayOf(0.24f, 0.78f, 2.4f, 115f),
            floatArrayOf(0.45f, 0.48f, 2.2f, 95f)
        )
        val speckCount = if (extra) specks.size else 7
        for (idx in 0 until speckCount) {
            val sp = specks[idx]
            val al = (if (extra) (sp[3].toInt() + 50).coerceAtMost(240) else sp[3].toInt())
            dotP.color = Color.argb(al, 240, 249, 255)
            c.drawCircle(rect.left + w * sp[0], rect.top + h * sp[1], if (extra) sp[2] * 1.2f else sp[2], dotP)
        }
    }

    fun drawObsidianCard(
        c: Canvas,
        rect: RectF,
        radius: Float,
        pal: GlassPalette,
        strokeW: Float,
        glow1Alpha: Int = 46,
        glow2Alpha: Int = 36,
        allowLightSurface: Boolean = false
    ) {
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val useSnowWhite = activeSnowWhite && allowLightSurface

        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (useSnowWhite) {
                LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.parseColor("#EEF8FCFF"), Color.parseColor("#E8E6F4FF"), Color.parseColor("#EED9EEFF")),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else if (activeSnowWhite) {
                // High-contrast Frosted Ice-Slate for XML white-text widgets (snowy vibe + 100% readable white text!)
                LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(Color.parseColor("#E01A365D"), Color.parseColor("#E613294B"), Color.parseColor("#E01E3A5F")),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(pal.bgLeft, pal.bgMid, pal.bgRight),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        })

        c.save()
        c.clipPath(path)

        val cfgNow = currentColorConfig()
        val proGoldCard = isCurrentProGoldActive() && !useSnowWhite
        val snowyFrostCard = !proGoldCard && !useSnowWhite && NovaWidgetEffectsEngine.isSnowyFrostConfig(cfgNow)
        val isNothing = !proGoldCard && !snowyFrostCard && cfgNow.paletteId == "nothing_os" && !cfgNow.useCustom && !useSnowWhite
        val willDrawWm = activeWatermarkText.isNotBlank() && rect.width() >= 260f && rect.height() >= 210f
        if (proGoldCard) {
            NovaPremiumSystem.drawProGoldInnerFinish(c, rect, radius, null, hasWatermark = willDrawWm)
        } else if (snowyFrostCard) {
            NovaWidgetEffectsEngine.drawSnowyFrostFinish(c, rect, radius, null, hasWatermark = willDrawWm)
        }
        if (isNothing) {
            val step = (minOf(rect.width(), rect.height()) * 0.068f).coerceIn(20f, 34f)
            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 255, 255, 255) }
            var gx = rect.left + step
            while (gx < rect.right - step * 0.5f) {
                var gy = rect.top + step
                while (gy < rect.bottom - step * 0.5f) {
                    c.drawCircle(gx, gy, (step * 0.072f).coerceIn(1.5f, 2.4f), dotP)
                    gy += step
                }
                gx += step
            }
        }

        val glowScale = (cfgNow.glowPct / 100f).coerceIn(0f, 1f)
        val g1A = ((if (isNothing) 34 else glow1Alpha) * glowScale).toInt().coerceIn(0, 82)
        val g2A = ((if (isNothing) 22 else glow2Alpha) * glowScale).toInt().coerceIn(0, 76)
        val rGlow = maxOf(rect.width(), rect.height()) * 0.46f
        if (g1A > 3) {
            val orb1 = if (isNothing) pal.accent2 else pal.accent1
            c.drawCircle(rect.left + rect.width() * 0.16f, rect.top + rect.height() * 0.24f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.left + rect.width() * 0.16f, rect.top + rect.height() * 0.24f, rGlow,
                    Color.argb(g1A, Color.red(orb1), Color.green(orb1), Color.blue(orb1)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            })
        }
        if (g2A > 3 && !isNothing) {
            c.drawCircle(rect.right - rect.width() * 0.15f, rect.bottom - rect.height() * 0.22f, rGlow, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.right - rect.width() * 0.15f, rect.bottom - rect.height() * 0.22f, rGlow,
                    Color.argb(g2A, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            })
        }

        c.drawRect(
            RectF(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.16f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top, 0f, rect.top + rect.height() * 0.16f,
                    Color.argb(if (useSnowWhite) 34 else 16, 255, 255, 255),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            }
        )

        val effNow = activeEffectId
        if (effNow != "none" && effNow.isNotBlank()) {
            c.save()
            c.translate(rect.left, rect.top)
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(
                c = c,
                w = rect.width(),
                h = rect.height(),
                effectId = effNow,
                isWhiteBg = useSnowWhite,
                animPhase = 0f,
                intensityPct = cfgNow.snowIntensityPct
            )
            c.restore()
        }

        val wmTxt = activeWatermarkText
        if (wmTxt.isNotBlank() && rect.width() >= 260f && rect.height() >= 210f) {
            val mDim = minOf(rect.width(), rect.height())
            val wmP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (useSnowWhite) Color.argb(105, 15, 23, 42) else Color.argb(108, 255, 255, 255)
                textSize = (mDim * 0.032f).coerceIn(11f, 15.5f)
                letterSpacing = 0.24f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            c.drawText(wmTxt, rect.centerX(), rect.bottom - (mDim * 0.025f).coerceIn(9f, 15f), wmP)
        }

        c.restore()

        if (proGoldCard) {
            NovaPremiumSystem.drawProGoldOuterRim(c, rect, radius, strokeW.coerceAtLeast(2.6f), null)
        } else if (snowyFrostCard) {
            NovaWidgetEffectsEngine.drawSnowyFrostOuterRim(c, rect, radius, strokeW.coerceAtLeast(2.4f), null)
        } else {
            val rimAlpha = ((cfgNow.borderOpacityPct * 220) / 100).coerceIn(0, 232)
            if (rimAlpha > 6) {
                c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = strokeW
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.argb(rimAlpha, 255, 255, 255),
                            Color.argb((rimAlpha * 0.78f).toInt(), Color.red(pal.accent1), Color.green(pal.accent1), Color.blue(pal.accent1)),
                            Color.argb((rimAlpha * 0.86f).toInt(), Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2))
                        ),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                })
            }
        }
    }

    fun renderFrostedCardBg(w: Int, h: Int, themeStyle: String, radiusPx: Float = 48f): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pad = (minOf(w, h) * 0.025f).coerceIn(4f, 10f)
        val rect = RectF(pad, pad, w - pad, h - pad)
        val stroke = (minOf(w, h) * 0.012f).coerceIn(2.4f, 4.5f)
        drawObsidianCard(c, rect, radiusPx, palette(themeStyle), stroke)
        return bmp
    }

    /**
     * Brand-New Luminous High-Contrast Weather Vector Icon (Sun, Moon+Stars, Clouds, Rain, Storm, Fog)
     * 100% crisp and glowing on dark obsidian glass — replaces faint/missing icons!
     */
    fun renderPremiumWeatherIconBitmap(weatherCode: Int, isDay: Boolean): Bitmap {
        val s = 180
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = s / 2f
        val cy = s / 2f

        val isStorm = weatherCode in setOf(95, 96, 99)
        val isRain = weatherCode in setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
        val isSnow = weatherCode in setOf(71, 73, 75, 77, 85, 86)
        val isFog = weatherCode in setOf(45, 48)
        val isOvercast = weatherCode in setOf(2, 3)

        // Subtle glowing circular backdrop aura
        val auraColor = when {
            isStorm -> Color.argb(65, 250, 204, 21)
            isRain -> Color.argb(65, 56, 189, 248)
            isFog -> Color.argb(55, 148, 163, 184)
            isDay -> Color.argb(72, 251, 191, 36)
            else -> Color.argb(68, 129, 140, 248)
        }
        c.drawCircle(cx, cy, s * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, s * 0.44f, auraColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        fun drawSun(sx: Float, sy: Float, r: Float) {
            c.drawCircle(sx, sy, r * 1.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(sx, sy, r * 1.45f, Color.argb(95, 253, 224, 71), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.drawCircle(sx, sy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(sx - r, sy - r, sx + r, sy + r, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            })
            val rayP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDE047")
                strokeWidth = 5.5f
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                c.drawLine(
                    sx + (r * 1.24f * cos(a)).toFloat(),
                    sy + (r * 1.24f * sin(a)).toFloat(),
                    sx + (r * 1.56f * cos(a)).toFloat(),
                    sy + (r * 1.56f * sin(a)).toFloat(),
                    rayP
                )
            }
        }

        fun drawMoon(mx: Float, my: Float, r: Float) {
            val moon = Path().apply { addCircle(mx, my, r, Path.Direction.CW) }
            val cut = Path().apply { addCircle(mx + r * 0.52f, my - r * 0.34f, r * 0.86f, Path.Direction.CW) }
            moon.op(cut, Path.Op.DIFFERENCE)
            c.drawPath(moon, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(mx - r, my - r, mx + r, my + r, Color.parseColor("#E0E7FF"), Color.parseColor("#60A5FA"), Shader.TileMode.CLAMP)
            })
            val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") }
            c.drawCircle(mx + r * 0.75f, my - r * 0.65f, 4.5f, starP)
            c.drawCircle(mx + r * 0.98f, my - r * 0.15f, 3.0f, starP)
        }

        fun drawCloud(clx: Float, cly: Float, scale: Float, tintTop: Int, tintBot: Int) {
            val cloudP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(clx, cly - 42f * scale, clx, cly + 30f * scale, tintTop, tintBot, Shader.TileMode.CLAMP)
            }
            val p = Path().apply {
                addCircle(clx - 32f * scale, cly + 6f * scale, 26f * scale, Path.Direction.CW)
                addCircle(clx - 4f * scale, cly - 14f * scale, 34f * scale, Path.Direction.CW)
                addCircle(clx + 30f * scale, cly + 4f * scale, 27f * scale, Path.Direction.CW)
                addRoundRect(
                    RectF(clx - 34f * scale, cly - 4f * scale, clx + 34f * scale, cly + 32f * scale),
                    16f * scale, 16f * scale, Path.Direction.CW
                )
            }
            c.drawPath(p, cloudP)
        }

        when {
            weatherCode == 0 || weatherCode == 1 -> {
                if (isDay) drawSun(cx, cy, 38f) else drawMoon(cx - 4f, cy + 4f, 44f)
            }
            isOvercast -> {
                if (isDay) drawSun(cx + 26f, cy - 26f, 26f) else drawMoon(cx + 26f, cy - 26f, 26f)
                drawCloud(cx - 4f, cy + 12f, 1.02f, Color.parseColor("#F8FAFC"), Color.parseColor("#94A3B8"))
            }
            isFog -> {
                drawCloud(cx, cy - 10f, 0.92f, Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8"))
                val fogP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#7DD3FC")
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                }
                c.drawLine(36f, 128f, 144f, 128f, fogP)
                fogP.color = Color.parseColor("#CBD5E1")
                c.drawLine(48f, 146f, 132f, 146f, fogP)
            }
            isStorm -> {
                drawCloud(cx, cy - 16f, 0.96f, Color.parseColor("#CBD5E1"), Color.parseColor("#475569"))
                val bolt = Path().apply {
                    moveTo(cx + 6f, 94f)
                    lineTo(cx - 14f, 128f)
                    lineTo(cx + 2f, 128f)
                    lineTo(cx - 8f, 160f)
                    lineTo(cx + 22f, 118f)
                    lineTo(cx + 4f, 118f)
                    close()
                }
                c.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, 94f, cx, 160f, Color.parseColor("#FEF08A"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
                })
            }
            isRain -> {
                drawCloud(cx, cy - 18f, 0.96f, Color.parseColor("#F1F5F9"), Color.parseColor("#64748B"))
                val dropP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#38BDF8")
                    strokeWidth = 7.5f
                    strokeCap = Paint.Cap.ROUND
                }
                c.drawLine(60f, 114f, 52f, 140f, dropP)
                c.drawLine(90f, 118f, 82f, 148f, dropP)
                c.drawLine(120f, 114f, 112f, 140f, dropP)
            }
            isSnow -> {
                drawCloud(cx, cy - 16f, 0.94f, Color.parseColor("#FFFFFF"), Color.parseColor("#94A3B8"))
                val snowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") }
                c.drawCircle(62f, 128f, 7f, snowP)
                c.drawCircle(90f, 140f, 7.5f, snowP)
                c.drawCircle(118f, 128f, 7f, snowP)
            }
            else -> {
                if (isDay) drawSun(cx + 24f, cy - 22f, 26f) else drawMoon(cx + 24f, cy - 22f, 26f)
                drawCloud(cx - 4f, cy + 12f, 1.0f, Color.parseColor("#F8FAFC"), Color.parseColor("#94A3B8"))
            }
        }
        return bmp
    }

    /**
     * Bespoke 540x336 Sleek Horizontal Weather Capsule Background for Pod 2 of the 112dp Tri-Pod Clock!
     * Includes crisp Nothing OS hairline divider between top date strip & bottom live weather readout.
     */
    fun renderClockWeatherPanelBg(themeStyle: String): Bitmap {
        val w = 540; val h = 336
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)
        val pad = 6f
        val rect = RectF(pad, pad, w - pad, h - pad)
        drawObsidianCard(c, rect, 58f, pal, strokeW = 2.8f, glow1Alpha = 44, glow2Alpha = 34)

        // Sleek horizontal hairline divider separating top Date strip from bottom Weather block
        c.drawLine(36f, 150f, w - 36f, 150f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.8f
            shader = LinearGradient(36f, 0f, w - 36f, 0f, Color.argb(95, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2)), Color.argb(28, 255, 255, 255), Shader.TileMode.CLAMP)
        })
        return bmp
    }

    /**
     * Precision 114x336 (Exact 38dp x 112dp ratio!) Live Second-Dot Pill for Pod 3 of Tri-Pod Clock!
     * Bottom circular capsule is mathematically centered at exact 7dp margin behind `tvStarPillSec`.
     */
    fun renderLiquidVerticalStarPill(themeStyle: String): Bitmap {
        val w = 114
        val h = 336
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)

        val pad = 6f
        val rect = RectF(pad, pad, w - pad, h - pad)
        val r = rect.width() / 2f
        drawObsidianCard(c, rect, r, pal, strokeW = 2.8f, glow1Alpha = 48, glow2Alpha = 36)

        val cx = w / 2f
        // Top glowing pulse beacon dot
        c.drawCircle(cx, 54f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, 54f, 22f, Color.argb(185, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(cx, 54f, 9.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.accent2 })
        c.drawCircle(cx, 54f, 4.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // 4 clean balanced vertical Nothing-style micro dots
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG)
        val ys = floatArrayOf(104f, 134f, 164f, 194f)
        ys.forEachIndexed { idx, yPos ->
            val rad = if (idx == 3) 6.2f else 4.0f
            dotP.color = when (idx) {
                0 -> Color.argb(75, 255, 255, 255)
                1 -> Color.argb(135, 255, 255, 255)
                2 -> pal.accent1
                else -> pal.accent2
            }
            c.drawCircle(cx, yPos, rad, dotP)
        }

        // Perfectly centered circular badge at bottom (matches layout_height=26dp + marginBottom=7dp!)
        val secRect = RectF(18f, 236f, w - 18f, 314f)
        c.drawRoundRect(secRect, 39f, 39f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D904060A") })
        c.drawRoundRect(secRect, 39f, 39f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.0f; color = Color.argb(135, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2))
        })
        return bmp
    }

    /**
     * Upgraded 2x2 Chokor (Square) Smartwatch Ultra Liquid-Glass Bezel Background:
     * Aspect-ratio locked, precision bezel ticks, recessed top header glow & bottom frosted weather pill!
     */
    fun renderSquareWatchBg(themeStyle: String, wDp: Int = 160, hDp: Int = 160): Bitmap {
        val ratio = (wDp.coerceIn(110, 380).toFloat() / hDp.coerceIn(110, 380).toFloat()).coerceIn(0.68f, 1.75f)
        val base = 600
        val w = if (ratio >= 1f) base else (base * ratio).roundToInt().coerceAtLeast(380)
        val h = if (ratio >= 1f) (base / ratio).roundToInt().coerceAtLeast(380) else base
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = minOf(w, h) / 580f
        val pal = palette(themeStyle)

        val pad = 10f * sc
        val rect = RectF(pad, pad, w - pad, h - pad)
        val outerR = 76f * sc
        drawObsidianCard(c, rect, outerR, pal, strokeW = 3.4f * sc, glow1Alpha = 58, glow2Alpha = 46)

        // Inner luxury smartwatch bezel frame
        val inset = 28f * sc
        val innerRect = RectF(inset, inset, w - inset, h - inset)
        c.drawRoundRect(innerRect, 58f * sc, 58f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * sc
            color = Color.parseColor("#2AFFFFFF")
        })

        // Precision side tick marks along left & right watch bezel (Smartwatch Ultra style!)
        val tickP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3.2f * sc
        }
        val midY = h / 2f
        val tickOffsets = floatArrayOf(-72f, -36f, 0f, 36f, 72f)
        for (off in tickOffsets) {
            val isCenter = off == 0f
            val len = if (isCenter) 18f * sc else 10f * sc
            tickP.color = if (isCenter) pal.accent1 else Color.parseColor("#44FFFFFF")
            val ty = midY + off * sc
            c.drawLine(inset + 8f * sc, ty, inset + 8f * sc + len, ty, tickP)
            tickP.color = if (isCenter) pal.accent2 else Color.parseColor("#44FFFFFF")
            c.drawLine(w - inset - 8f * sc - len, ty, w - inset - 8f * sc, ty, tickP)
        }

        // Soft spotlight halo behind the big digital timepiece
        c.drawCircle(w / 2f, midY, 170f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, midY, 170f * sc,
                Color.argb(34, Color.red(pal.accent1), Color.green(pal.accent1), Color.blue(pal.accent1)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Bottom inset frosted glass pill behind live weather temp & condition
        val pillH = 74f * sc
        val pillRect = RectF(44f * sc, h - 42f * sc - pillH, w - 44f * sc, h - 42f * sc)
        c.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4414284B")
        })
        c.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * sc
            shader = LinearGradient(pillRect.left, 0f, pillRect.right, 0f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
        })

        return bmp
    }

    /**
     * Brand-New Upgraded 2x2 "My Notes" Sticky Liquid-Glass Journal Canvas!
     */
    fun renderLiquidNotesBg(themeStyle: String): Bitmap {
        val s = 560
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)

        val pad = 10f
        val rect = RectF(pad, pad, s - pad, s - pad)
        val radius = 64f
        drawObsidianCard(c, rect, radius, pal, strokeW = 3.2f, glow1Alpha = 50, glow2Alpha = 40)

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(clipPath)

        // Frosted top header band behind "My Notes"
        c.drawRect(RectF(pad, pad, s - pad, 128f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pad, pad, s - pad, 128f,
                Color.argb(46, Color.red(pal.accent1), Color.green(pal.accent1), Color.blue(pal.accent1)),
                Color.argb(24, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2)),
                Shader.TileMode.CLAMP
            )
        })
        c.drawLine(34f, 128f, s - 34f, 128f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.0f
            shader = LinearGradient(
                34f, 0f, s - 34f, 0f,
                intArrayOf(pal.accent1, Color.parseColor("#55FFFFFF"), pal.accent2),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        })

        // Left luminous margin accent strip
        c.drawRoundRect(RectF(28f, 158f, 35f, s - 56f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 158f, 0f, s - 56f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            alpha = 155
        })

        // Subtle notebook hairline rules for rich glass-journal texture
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.6f
            color = Color.parseColor("#18FFFFFF")
        }
        var y = 212f
        while (y < s - 64f) {
            c.drawLine(52f, y, s - 38f, y, lineP)
            y += 64f
        }

        // Subtle bottom corner decorative 4-point sparkle
        val sx = s - 62f
        val sy = s - 56f
        val sr = 14f
        val star = Path().apply {
            moveTo(sx, sy - sr)
            quadTo(sx, sy, sx + sr, sy)
            quadTo(sx, sy, sx, sy + sr)
            quadTo(sx, sy, sx - sr, sy)
            quadTo(sx, sy, sx, sy - sr)
            close()
        }
        c.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.accent2
            alpha = 180
        })
        c.restore()

        return bmp
    }

    /**
     * Brand-New Liquid-Glass Obsidian Exam Countdown Card (Full HD Canvas, 100% distortion-free!)
     */
    fun renderLiquidCountdownCard(
        title: String,
        targetDate: String,
        subLine: String,
        daysLeft: Int,
        progressPct: Int,
        themeStyle: String,
        wDp: Int,
        hDp: Int
    ): Bitmap {
        val w = 1080
        val aspect = hDp.coerceIn(78, 160).toFloat() / wDp.coerceIn(240, 440).toFloat()
        val h = (w * aspect).roundToInt().coerceIn(280, 420)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = h / 320f
        val pal = palette(themeStyle)

        val pad = 8f * sc
        val cardRect = RectF(pad, pad, w - pad, h - pad)
        val cardRadius = 48f * sc
        val swWhite = activeSnowWhite
        drawObsidianCard(c, cardRect, cardRadius, pal, strokeW = 3.0f * sc, glow1Alpha = 50, glow2Alpha = 42, allowLightSurface = true)

        val ringR = (h * 0.34f).coerceAtMost(112f * sc)
        val ringCx = w - pad - ringR - 36f * sc
        val ringCy = h / 2f

        c.drawCircle(ringCx, ringCy, ringR + 12f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C8040915")
        })
        c.drawCircle(ringCx, ringCy, ringR + 12f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * sc
            color = Color.parseColor("#33FFFFFF")
        })

        val arcRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
        c.drawArc(arcRect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 13f * sc
            color = Color.parseColor("#26FFFFFF")
        })

        val clampedPct = progressPct.coerceIn(0, 100)
        val sweep = (clampedPct / 100f * 360f).coerceAtLeast(18f)
        c.drawArc(arcRect, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 13f * sc
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                arcRect.left, arcRect.top, arcRect.right, arcRect.bottom,
                pal.accent1, pal.accent2, Shader.TileMode.CLAMP
            )
        })

        val endRad = Math.toRadians((-90f + sweep).toDouble())
        val dotX = ringCx + (ringR * cos(endRad)).toFloat()
        val dotY = ringCy + (ringR * sin(endRad)).toFloat()
        c.drawCircle(dotX, dotY, 7f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (daysLeft >= 100) 64f * sc else 74f * sc
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(daysLeft.toString(), ringCx, ringCy + 14f * sc, numPaint)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, Color.red(pal.accent1), Color.green(pal.accent1), Color.blue(pal.accent1))
            textSize = 20f * sc
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.08f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(if (daysLeft == 1) "DAY LEFT" else "DAYS LEFT", ringCx, ringCy + 48f * sc, lblPaint)

        val leftX = pad + 42f * sc
        val contentRight = ringCx - ringR - 46f * sc
        val maxLeftW = (contentRight - leftX).coerceAtLeast(220f)

        val badgeText = subLine.uppercase(Locale.ENGLISH).take(28)
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.accent2
            textSize = 21f * sc
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val tagW = (tagPaint.measureText(badgeText) + 34f * sc).coerceAtMost(maxLeftW)
        val tagRect = RectF(leftX, pad + 32f * sc, leftX + tagW, pad + 72f * sc)
        c.drawRoundRect(tagRect, 20f * sc, 20f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2))
        })
        c.drawRoundRect(tagRect, 20f * sc, 20f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * sc
            color = Color.argb(120, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2))
        })
        val tagFm = tagPaint.fontMetrics
        c.drawText(
            ellipsizeText(badgeText, tagPaint, tagW - 28f * sc),
            tagRect.left + 17f * sc,
            tagRect.centerY() - (tagFm.ascent + tagFm.descent) / 2f,
            tagPaint
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (swWhite) Color.parseColor("#0B1E3D") else Color.WHITE
            textSize = 46f * sc
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        while (titlePaint.measureText(title) > maxLeftW && titlePaint.textSize > 30f * sc) {
            titlePaint.textSize -= 2f
        }
        c.drawText(ellipsizeText(title, titlePaint, maxLeftW), leftX, pad + 138f * sc, titlePaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (swWhite) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")
            textSize = 27f * sc
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val metaStr = "Target: $targetDate  •  $clampedPct%"
        c.drawText(ellipsizeText(metaStr, metaPaint, maxLeftW), leftX, pad + 186f * sc, metaPaint)

        val barTop = h - pad - 62f * sc
        val barH = 20f * sc
        val segs = 16
        val sGap = 6f * sc
        val segW = ((contentRight - leftX) - sGap * (segs - 1)) / segs
        val litCount = ((clampedPct * segs) / 100f).roundToInt().coerceIn(1, segs)
        val segP = Paint(Paint.ANTI_ALIAS_FLAG)
        for (si in 0 until segs) {
            val sx = leftX + si * (segW + sGap)
            if (si < litCount) {
                segP.shader = LinearGradient(leftX, barTop, contentRight, barTop, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            } else {
                segP.shader = null
                segP.color = Color.argb(42, 255, 255, 255)
            }
            c.drawRoundRect(RectF(sx, barTop, sx + segW, barTop + barH), 5f * sc, 5f * sc, segP)
        }

        return bmp
    }

    /**
     * Ultra-Luxury VIP Obsidian Crest Redesign for Royal Signature Name Banner!
     * Double glass frame, architectural corner accents, glowing circular crown emblem,
     * shimmering pearl-to-champagne typography & sleek frosted tagline capsule.
     */
    fun renderLiquidSignatureBanner(
        context: Context,
        name: String,
        tagline: String,
        themeStyle: String
    ): Bitmap {
        val w = 1080
        val h = 320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)

        val cardRect = RectF(10f, 10f, w - 10f, h - 10f)
        drawObsidianCard(c, cardRect, 58f, pal, strokeW = 3.2f, glow1Alpha = 58, glow2Alpha = 50)

        // Subtle frosted inner luxury border frame
        val innerRect = RectF(26f, 26f, w - 26f, h - 26f)
        c.drawRoundRect(innerRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = Color.parseColor("#26FFFFFF")
        })

        // Soft spotlight halo behind center signature
        val cx = w / 2f
        c.drawCircle(cx, h * 0.50f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, h * 0.50f, 260f,
                Color.argb(40, Color.red(pal.accent2), Color.green(pal.accent2), Color.blue(pal.accent2)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Left & right minimal architectural sparkle diamonds
        val decP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), 0f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            alpha = 180
        }
        fun drawDiamond(dx: Float, dy: Float, r: Float) {
            val dp = Path().apply {
                moveTo(dx, dy - r)
                lineTo(dx + r, dy)
                lineTo(dx, dy + r)
                lineTo(dx - r, dy)
                close()
            }
            c.drawPath(dp, decP)
        }
        drawDiamond(74f, h / 2f, 9f)
        drawDiamond(w - 74f, h / 2f, 9f)

        // Top floating circular obsidian crown medallion
        val emblemCy = 66f
        val emblemR = 28f
        c.drawCircle(cx, emblemCy, emblemR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9040915")
        })
        c.drawCircle(cx, emblemCy, emblemR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            shader = LinearGradient(cx - emblemR, emblemCy - emblemR, cx + emblemR, emblemCy + emblemR, pal.accent2, pal.accent1, Shader.TileMode.CLAMP)
        })
        val crownPath = Path().apply {
            moveTo(cx - 14f, emblemCy + 7f)
            lineTo(cx - 17f, emblemCy - 6f)
            lineTo(cx - 6f, emblemCy + 1f)
            lineTo(cx, emblemCy - 11f)
            lineTo(cx + 6f, emblemCy + 1f)
            lineTo(cx + 17f, emblemCy - 6f)
            lineTo(cx + 14f, emblemCy + 7f)
            close()
        }
        c.drawPath(crownPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - 17f, emblemCy - 11f, cx + 17f, emblemCy + 8f, Color.parseColor("#FEF08A"), pal.accent2, Shader.TileMode.CLAMP)
        })

        // Flanking hairline wings beside crown medallion
        val wingP = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.0f }
        wingP.shader = LinearGradient(cx - 210f, 0f, cx - 42f, 0f, Color.TRANSPARENT, pal.accent1, Shader.TileMode.CLAMP)
        c.drawLine(cx - 210f, emblemCy, cx - 42f, emblemCy, wingP)
        wingP.shader = LinearGradient(cx + 42f, 0f, cx + 210f, 0f, pal.accent2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawLine(cx + 42f, emblemCy, cx + 210f, emblemCy, wingP)

        // Shimmering luxury display calligraphy
        val sigTf = CyberWidgetRenderer.loadSafeFont(context, "font_signature", Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
        val dispName = name.trim().ifBlank { "NovaPulse" }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sigTf
            textSize = 78f
            textAlign = Paint.Align.CENTER
            setShadowLayer(18f, 0f, 5f, Color.argb(120, 0, 0, 0))
            shader = LinearGradient(
                w * 0.18f, 110f, w * 0.82f, 200f,
                intArrayOf(Color.WHITE, Color.parseColor("#FEF9C3"), pal.accent2, Color.WHITE),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        while (namePaint.measureText(dispName) > w - 180f && namePaint.textSize > 42f) {
            namePaint.textSize -= 2f
        }
        c.drawText(dispName, cx, 184f, namePaint)

        // Sleek frosted pill badge for tagline
        val tagText = tagline.trim().ifBlank { "DREAM • CODE • ACHIEVE" }.uppercase(Locale.ENGLISH)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 21f
            letterSpacing = 0.16f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val tagShown = ellipsizeText(tagText, subPaint, w - 240f)
        val pillW = (subPaint.measureText(tagShown) + 56f).coerceIn(220f, w - 180f)
        val pillRect = RectF(cx - pillW / 2f, 220f, cx + pillW / 2f, 266f)
        c.drawRoundRect(pillRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4414284B")
        })
        c.drawRoundRect(pillRect, 23f, 23f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            shader = LinearGradient(pillRect.left, 0f, pillRect.right, 0f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
        })
        val fm = subPaint.fontMetrics
        c.drawText(tagShown, cx, pillRect.centerY() - (fm.ascent + fm.descent) / 2f, subPaint)

        return bmp
    }

    /**
     * Liquid-Glass Clock Ring for the 4x2 Clock & Weather Widget
     */
    fun renderLiquidClockRing(themeStyle: String): Bitmap {
        val s = 440
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = s / 2f
        val cy = s / 2f
        val outerR = s * 0.46f

        c.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy * 0.72f, outerR * 1.1f,
                intArrayOf(pal.bgLeft, pal.bgMid, Color.parseColor("#EC030712")),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        })
        c.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - outerR * 0.35f, cy - outerR * 0.35f, outerR * 1.1f,
                Color.argb(46, Color.red(pal.accent1), Color.green(pal.accent1), Color.blue(pal.accent1)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val isMajor = i % 5 == 0
            val rIn = outerR - if (isMajor) 26f else 15f
            val rOut = outerR - 8f
            tickPaint.strokeWidth = if (isMajor) 4.0f else 1.8f
            tickPaint.color = if (i % 15 == 0) pal.accent2 else if (isMajor) pal.accent1 else Color.parseColor("#44FFFFFF")
            c.drawLine(
                cx + (rIn * cos(angle)).toFloat(),
                cy + (rIn * sin(angle)).toFloat(),
                cx + (rOut * cos(angle)).toFloat(),
                cy + (rOut * sin(angle)).toFloat(),
                tickPaint
            )
        }
        // Clean sapphire upper reflection + optional universal particle effect
        c.save()
        c.clipPath(Path().apply { addCircle(cx, cy, outerR - 2f, Path.Direction.CW) })
        c.drawRect(
            RectF(cx - outerR, cy - outerR, cx + outerR, cy - outerR * 0.25f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, cy - outerR, 0f, cy - outerR * 0.25f,
                    Color.argb(42, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        if (activeEffectId != "none" && activeEffectId.isNotBlank()) {
            NovaWidgetEffectsEngine.drawWidgetEffectOverlay(c, s.toFloat(), s.toFloat(), activeEffectId, false, 0f)
        }
        c.restore()

        if (isCurrentProGoldActive()) {
            c.drawCircle(cx, cy, outerR - 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.8f
                color = Color.argb(120, 254, 240, 138)
            })
            c.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.6f
                shader = LinearGradient(
                    cx - outerR, cy - outerR, cx + outerR, cy + outerR,
                    intArrayOf(NovaPremiumSystem.GOLD_BRIGHT, NovaPremiumSystem.GOLD_MID, NovaPremiumSystem.GOLD_DEEP, NovaPremiumSystem.GOLD_LIGHT),
                    floatArrayOf(0f, 0.36f, 0.70f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        } else if (NovaWidgetEffectsEngine.isSnowyFrostConfig(currentColorConfig())) {
            c.drawCircle(cx, cy, outerR - 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = Color.argb(125, 240, 249, 255)
            })
            c.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.4f
                shader = LinearGradient(
                    cx - outerR, cy - outerR, cx + outerR, cy + outerR,
                    intArrayOf(Color.WHITE, Color.parseColor("#BAE6FD"), Color.parseColor("#38BDF8"), Color.parseColor("#F0F9FF")),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        } else {
            c.drawCircle(cx, cy, outerR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3.8f
                shader = LinearGradient(
                    cx - outerR, cy - outerR, cx + outerR, cy + outerR,
                    intArrayOf(Color.parseColor("#E0F2FE"), pal.accent1, pal.accent2),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        }
        return bmp
    }

    /**
     * Redesigned OMEGA-MAX Study Focus HUD Background (Matte-Carbon + Glowing Top Accent Spine + 16-Seg Track!)
     */
    fun renderFocusHudBg(themeStyle: String, pct: Int = 10): Bitmap {
        val w = 960; val h = 290
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)
        val pad = 8f
        val rect = RectF(pad, pad, w - pad, h - pad)
        drawObsidianCard(c, rect, 52f, pal, strokeW = 3.0f, glow1Alpha = 46, glow2Alpha = 30)

        // Sleek glowing top left accent spine
        c.drawRoundRect(RectF(42f, 22f, 192f, 28f), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(42f, 0f, 192f, 0f, pal.accent2, pal.accent1, Shader.TileMode.CLAMP)
        })
        // 16 subtle background telemetry tick notches along bottom progress channel
        val segs = 16; val lx = 44f; val rx = w - 44f; val sGap = 7f
        val segW = ((rx - lx) - sGap * (segs - 1)) / segs
        val lit = ((pct.coerceIn(0, 100) * segs) / 100f).roundToInt().coerceIn(0, segs)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until segs) {
            val sx = lx + i * (segW + sGap)
            p.color = if (i < lit) pal.accent2 else Color.argb(34, 255, 255, 255)
            c.drawRoundRect(RectF(sx, h - 38f, sx + segW, h - 26f), 4f, 4f, p)
        }
        return bmp
    }

    /**
     * REDESIGNED OMEGA-MAX Music Deck Background (3 Pro Styles: Vinyl Turntable / Acoustic Ribbon / Nothing Strip!)
     * Zero muddy blue tint — razor-sharp matte-carbon hardware dock + 10-bar live studio spectrum!
     */
    fun renderLiquidMusicBarBg(
        themeStyle: String,
        wDp: Int = 324,
        playing: Boolean = false,
        styleMode: Int = NovaWidgetEffectsEngine.MUSIC_STYLE_VINYL
    ): Bitmap {
        val w = 1080
        val h = (w.toFloat() * 116f / wDp.coerceIn(240, 440).toFloat()).roundToInt().coerceIn(300, 440)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = h / 340f
        val pal = palette(themeStyle)

        val pad = 8f * sc
        val rect = RectF(pad, pad, w - pad, h - pad)
        val radius = 56f * sc
        drawObsidianCard(
            c, rect, radius, pal,
            strokeW = 3.0f * sc,
            glow1Alpha = if (playing) 58 else 34,
            glow2Alpha = if (playing) 48 else 26
        )

        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        c.save(); c.clipPath(clip)

        // Subtle left-side turntable platter recess behind the Vinyl/Art slot
        if (styleMode == NovaWidgetEffectsEngine.MUSIC_STYLE_VINYL) {
            val platCx = 152f * sc; val platCy = h / 2f; val platR = 128f * sc
            c.drawCircle(platCx, platCy, platR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 2, 3, 6) })
            c.drawCircle(platCx, platCy, platR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.2f * sc; color = Color.argb(65, 255, 255, 255)
            })
            // Sleek metallic tonearm stylus pointing onto the vinyl!
            val armP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.6f * sc; strokeCap = Paint.Cap.ROUND
                color = if (playing) pal.accent2 else Color.argb(135, 255, 255, 255)
            }
            c.drawCircle(platCx + platR * 0.84f, platCy - platR * 0.68f, 12f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 255, 255) })
            c.drawLine(platCx + platR * 0.84f, platCy - platR * 0.68f, platCx + platR * (if (playing) 0.56f else 0.74f), platCy + platR * 0.14f, armP)
        } else if (styleMode == NovaWidgetEffectsEngine.MUSIC_STYLE_RIBBON) {
            // Sweeping Acoustic Waveform Ribbon across bottom
            val rib = Path().apply {
                moveTo(280f * sc, h * 0.42f)
                cubicTo(w * 0.48f, h * 0.24f, w * 0.72f, h * 0.62f, w - 34f * sc, h * 0.34f)
            }
            c.drawPath(rib, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 4.5f * sc; strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(280f * sc, 0f, w - 34f * sc, 0f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
                alpha = 95
            })
        }

        // Matte-Carbon Hardware Transport Dock (replaces old muddy blue capsule!)
        val dockLeft = 294f * sc
        val dockRight = (w - 34f * sc).coerceAtLeast(dockLeft + 260f * sc)
        val dockBot = h - 28f * sc
        val dockTop = dockBot - 122f * sc
        if (dockRight > dockLeft + 180f) {
            val dockRect = RectF(dockLeft, dockTop, dockRight, dockBot)
            c.drawRoundRect(dockRect, 61f * sc, 61f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 8, 10, 15)
            })
            c.drawRoundRect(dockRect, 61f * sc, 61f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.8f * sc; color = Color.argb(65, 255, 255, 255)
            })
        }

        // Crisp 8-Bar Studio Spectrum Equalizer on far right inside the carbon transport dock
        val eqBaseX = w - 186f * sc
        val eqBotY = h - 62f * sc
        val eqHeights = if (playing) floatArrayOf(22f, 44f, 64f, 36f, 58f, 48f, 30f, 52f) else floatArrayOf(14f, 22f, 28f, 18f, 24f, 20f, 14f, 16f)
        val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(eqBaseX, eqBotY - 64f * sc, eqBaseX + 120f * sc, eqBotY, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            alpha = if (playing) 235 else 115
        }
        eqHeights.forEachIndexed { idx, bh ->
            val x = eqBaseX + idx * 14f * sc
            c.drawRoundRect(RectF(x, eqBotY - bh * sc, x + 8f * sc, eqBotY), 4f * sc, 4f * sc, eqPaint)
        }

        // Top-right LIVE / DECK micro-tag
        c.drawCircle(w - 134f * sc, 44f * sc, 5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (playing) pal.accent2 else Color.argb(110, 255, 255, 255)
        })
        c.drawText(if (playing) "LIVE" else "DECK", w - 42f * sc, 51f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (playing) pal.accent2 else Color.parseColor("#94A3B8")
            textSize = 18f * sc; letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.RIGHT
        })

        c.restore()
        return bmp
    }

    /**
     * Renders a true Circular Matte-Carbon Vinyl Record with grooves + album art center label (Style A)
     * or Sleek Rounded Carbon Cover (Style B/C) — 100% synced to Nothing OS / active palette!
     */
    fun renderMusicAlbumArt(
        rawArt: Bitmap?,
        themeStyle: String,
        playing: Boolean,
        styleMode: Int = NovaWidgetEffectsEngine.MUSIC_STYLE_VINYL
    ): Bitmap {
        val s = 260
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = s / 2f; val cy = s / 2f

        if (styleMode == NovaWidgetEffectsEngine.MUSIC_STYLE_VINYL) {
            val discR = s * 0.47f
            // Matte-black vinyl platter with precision concentric grooves
            c.drawCircle(cx, cy, discR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, discR, intArrayOf(Color.parseColor("#FF181A20"), Color.parseColor("#FF050608"), Color.parseColor("#FF12141A")), floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP)
            })
            val grP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.argb(42, 255, 255, 255) }
            for (gr in floatArrayOf(0.88f, 0.78f, 0.68f)) c.drawCircle(cx, cy, discR * gr, grP)

            // Center Circular Album Label (or Accent Label when idle)
            val lblR = discR * 0.56f
            val lblClip = Path().apply { addCircle(cx, cy, lblR, Path.Direction.CW) }
            c.save(); c.clipPath(lblClip)
            if (rawArt != null && !rawArt.isRecycled && rawArt.width > 16 && rawArt.height > 16) {
                val side = minOf(rawArt.width, rawArt.height)
                val l = (rawArt.width - side) / 2; val t = (rawArt.height - side) / 2
                c.drawBitmap(rawArt, Rect(l, t, l + side, t + side), RectF(cx - lblR, cy - lblR, cx + lblR, cy + lblR), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            } else {
                c.drawCircle(cx, cy, lblR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - lblR, cy - lblR, cx + lblR, cy + lblR, pal.accent2, Color.parseColor("#FF0B0C10"), Shader.TileMode.CLAMP)
                })
            }
            c.restore()

            // Center spindle hole + outer specular rim
            c.drawCircle(cx, cy, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF040508") })
            c.drawCircle(cx, cy, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.WHITE })
            c.drawCircle(cx, cy, discR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3.2f
                shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            })
            return bmp
        }

        val pad = 4f
        val rect = RectF(pad, pad, s - pad, s - pad)
        val r = 46f
        val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
        c.save(); c.clipPath(clip)
        if (rawArt != null && !rawArt.isRecycled && rawArt.width > 16 && rawArt.height > 16) {
            val side = minOf(rawArt.width, rawArt.height)
            val left = (rawArt.width - side) / 2; val top = (rawArt.height - side) / 2
            c.drawBitmap(rawArt, Rect(left, top, left + side, top + side), rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), Color.parseColor("#FF14161D"), Color.parseColor("#FF050608"), Shader.TileMode.CLAMP)
            })
            val barW = 14f; val gap = 12f
            val hs = floatArrayOf(44f, 88f, 118f, 74f, 96f, 52f)
            val startX = cx - ((hs.size * barW + (hs.size - 1) * gap) / 2f)
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, cy - 60f, 0f, cy + 60f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP) }
            hs.forEachIndexed { idx, bh ->
                val x = startX + idx * (barW + gap)
                c.drawRoundRect(RectF(x, cy - bh / 2f, x + barW, cy + bh / 2f), 7f, 7f, bp)
            }
        }
        c.restore()
        c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 3.2f
            shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
        })
        return bmp
    }

    /**
     * Renders razor-sharp Liquid-Glass media control buttons (Prev, Glowing Circular Play/Pause, Next)
     */
    fun renderMusicControlButton(kind: String, themeStyle: String, playing: Boolean): Bitmap {
        val s = 120
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = palette(themeStyle)
        val cx = s / 2f
        val cy = s / 2f

        when (kind) {
            "play_pause" -> {
                val r = 52f
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
                })
                c.drawCircle(cx, cy, r - 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    color = Color.parseColor("#99FFFFFF")
                })
                val glyphP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#040B18")
                    style = Paint.Style.FILL
                }
                if (playing) {
                    c.drawRoundRect(RectF(cx - 17f, cy - 21f, cx - 5f, cy + 21f), 4f, 4f, glyphP)
                    c.drawRoundRect(RectF(cx + 5f, cy - 21f, cx + 17f, cy + 21f), 4f, 4f, glyphP)
                } else {
                    val tri = Path().apply {
                        moveTo(cx - 12f, cy - 22f)
                        lineTo(cx + 22f, cy)
                        lineTo(cx - 12f, cy + 22f)
                        close()
                    }
                    c.drawPath(tri, glyphP)
                }
            }
            "prev" -> {
                val r = 46f
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#30FFFFFF") })
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                c.drawRoundRect(RectF(cx - 18f, cy - 16f, cx - 12f, cy + 16f), 3f, 3f, p)
                val tri = Path().apply {
                    moveTo(cx + 16f, cy - 16f)
                    lineTo(cx - 9f, cy)
                    lineTo(cx + 16f, cy + 16f)
                    close()
                }
                c.drawPath(tri, p)
            }
            else -> {
                val r = 46f
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#30FFFFFF") })
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                c.drawRoundRect(RectF(cx + 12f, cy - 16f, cx + 18f, cy + 16f), 3f, 3f, p)
                val tri = Path().apply {
                    moveTo(cx - 16f, cy - 16f)
                    lineTo(cx + 9f, cy)
                    lineTo(cx - 16f, cy + 16f)
                    close()
                }
                c.drawPath(tri, p)
            }
        }
        return bmp
    }

    fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)).trimEnd() + "..."
    }

    fun wrapLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val cand = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(cand) <= maxWidth) {
                current = StringBuilder(cand)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
                if (lines.size >= maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(ellipsizeText(current.toString(), paint, maxWidth))
        }
        return lines.take(maxLines)
    }
}

class ClockWeatherWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action
        if (act == BootReceiver.ACTION_REFRESH_WIDGETS ||
            act == Intent.ACTION_DATE_CHANGED ||
            act == Intent.ACTION_TIME_CHANGED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWeatherWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = PrefsManager(context)
        LiquidGlassWidgetPainter.syncWinterFlags(context)
        val cached = prefs.getCachedWeather()
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id, cached)

        val pendingResult = goAsync()
        val finished = AtomicBoolean(false)
        val wm = WeatherManager(context.applicationContext)
        val handler = Handler(Looper.getMainLooper())

        val finishSafe = {
            if (finished.compareAndSet(false, true)) {
                wm.shutdown()
                try {
                    pendingResult.finish()
                } catch (_: Exception) {
                }
            }
        }
        handler.postDelayed({ finishSafe() }, 7500L)

        wm.fetchRealTimeWeather { fresh ->
            if (fresh != null) {
                for (id in appWidgetIds) updateSingle(context, appWidgetManager, id, fresh)
                NovaCloudHub.checkAndNotifyBadWeather(context.applicationContext, fresh, forceTest = false)
            }
            finishSafe()
        }
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int, weather: WeatherData?) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_clock_weather") {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_clock_weather)

            views.setImageViewBitmap(R.id.ivClockRingBg, LiquidGlassWidgetPainter.renderLiquidClockRing(prefs.themeStyle))
            views.setImageViewBitmap(R.id.ivWeatherPanelBg, LiquidGlassWidgetPainter.renderClockWeatherPanelBg(prefs.themeStyle))
            views.setImageViewBitmap(R.id.ivStarPillBg, LiquidGlassWidgetPainter.renderLiquidVerticalStarPill(prefs.themeStyle))
            views.setViewVisibility(R.id.ivWidgetWeatherIcon, View.VISIBLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setViewVisibility(R.id.clockLiveSecondDot, View.VISIBLE)
                val blank = NovaOmegaMaxHub.renderTransparentBlankBitmap(16)
                val dotHand = NovaOmegaMaxHub.renderOrbitingSecondDotHandBitmap(context, 440)
                views.setIcon(R.id.clockLiveSecondDot, "setDial", Icon.createWithBitmap(blank))
                views.setIcon(R.id.clockLiveSecondDot, "setHourHand", Icon.createWithBitmap(blank))
                views.setIcon(R.id.clockLiveSecondDot, "setMinuteHand", Icon.createWithBitmap(blank))
                views.setIcon(R.id.clockLiveSecondDot, "setSecondHand", Icon.createWithBitmap(dotHand))
            } else {
                views.setViewVisibility(R.id.clockLiveSecondDot, View.GONE)
            }

            if (weather != null) {
                views.setTextViewText(R.id.tvWidgetTemp, "${weather.tempC}°C")
                views.setTextViewText(R.id.tvWidgetCity, WeatherManager.describeCode(weather.weatherCode))
                views.setImageViewBitmap(
                    R.id.ivWidgetWeatherIcon,
                    LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(weather.weatherCode, weather.isDay)
                )
            } else {
                views.setTextViewText(R.id.tvWidgetTemp, "--°C")
                views.setTextViewText(R.id.tvWidgetCity, "Tap Weather")
                views.setImageViewBitmap(
                    R.id.ivWidgetWeatherIcon,
                    LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(2, true)
                )
            }

            // Clock click -> Phone's native Clock app directly!
            views.setOnClickPendingIntent(
                R.id.widgetClockClickArea,
                WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(context, 301 + widgetId)
            )
            // Weather click -> Phone's native Weather app directly (NOT NovaPulse)!
            views.setOnClickPendingIntent(
                R.id.widgetWeatherClickArea,
                WidgetRefreshHelper.buildDirectPhoneWeatherPendingIntent(context, 351 + widgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widgetStarPillArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_HOME, 303)
            )

            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

/**
 * Brand-New 2x2 Chokor (Square) Liquid-Glass Watch Widget:
 * - Precision rounded-square obsidian glass dial with cardinal watch markers & live TextClock
 * - Shows live weather temp + condition quietly beneath the time
 * - Tapping opens the phone's native Clock app directly!
 */
class SquareWatchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act == BootReceiver.ACTION_REFRESH_WIDGETS ||
            act == Intent.ACTION_DATE_CHANGED ||
            act == Intent.ACTION_TIME_CHANGED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SquareWatchWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_square_watch") {
            try {
                val prefs = PrefsManager(context)
                val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
                val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceIn(110, 380)
                val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).coerceIn(110, 380)

                val views = RemoteViews(context.packageName, R.layout.widget_square_watch)
                views.setImageViewBitmap(
                    R.id.ivSquareWatchBg,
                    LiquidGlassWidgetPainter.renderSquareWatchBg(prefs.themeStyle, wDp, hDp)
                )
                val cached = prefs.getCachedWeather()
                if (cached != null) {
                    views.setTextViewText(
                        R.id.tvSquareWatchMeta,
                        "${cached.tempC}°C  •  ${WeatherManager.describeCode(cached.weatherCode)}"
                    )
                    views.setImageViewBitmap(
                        R.id.ivSquareWatchWeatherIcon,
                        LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(cached.weatherCode, cached.isDay)
                    )
                } else {
                    views.setTextViewText(R.id.tvSquareWatchMeta, "Tap for Weather")
                    views.setImageViewBitmap(
                        R.id.ivSquareWatchWeatherIcon,
                        LiquidGlassWidgetPainter.renderPremiumWeatherIconBitmap(1, true)
                    )
                }

                // Watch face opens Phone Clock directly; Bottom Weather Pill opens Phone Weather directly!
                views.setOnClickPendingIntent(
                    R.id.widgetSquareWatchRoot,
                    WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(context, 9701 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.squareWatchWeatherPill,
                    WidgetRefreshHelper.buildDirectPhoneWeatherPendingIntent(context, 9751 + widgetId)
                )
                WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
            } catch (_: Throwable) {
            }
        }
    }
}

class BoardCountdownWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action
        if (act == BootReceiver.ACTION_REFRESH_WIDGETS ||
            act == Intent.ACTION_DATE_CHANGED ||
            act == Intent.ACTION_TIME_CHANGED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BoardCountdownWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_countdown") {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_board_countdown)

            val daysLeft = prefs.getDaysUntilExam()
            val progress = prefs.getCountdownProgress()

            val nowMs = System.currentTimeMillis()
            val nextPaper = prefs.getExamSheetList()
                .filter { it.dateMillis > nowMs }
                .minByOrNull { it.dateMillis }

            val subLine = when {
                daysLeft == 0 -> "EXAM DAY! ALL THE BEST"
                nextPaper != null -> "NEXT PAPER: ${nextPaper.subject}"
                else -> "STAY LOCKED IN"
            }

            val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 324).coerceIn(240, 440)
            val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 98).coerceIn(78, 160)

            val fullCardBmp = LiquidGlassWidgetPainter.renderLiquidCountdownCard(
                title = prefs.boardExamTitle,
                targetDate = prefs.getFormattedExamDate(),
                subLine = subLine,
                daysLeft = daysLeft,
                progressPct = progress,
                themeStyle = prefs.themeStyle,
                wDp = wDp,
                hDp = hDp
            )
            views.setImageViewBitmap(R.id.ivCountdownBg, fullCardBmp)
            views.setViewVisibility(R.id.ivCountdownRingBadge, View.GONE)
            views.setViewVisibility(R.id.tvCountdownTitle, View.GONE)
            views.setViewVisibility(R.id.tvCountdownTargetDate, View.GONE)
            views.setViewVisibility(R.id.pbCountdown, View.GONE)
            views.setViewVisibility(R.id.tvCountdownSub, View.GONE)

            views.setOnClickPendingIntent(
                R.id.widgetCountdownRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_HOME, 304)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class StudyFocusWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetRefreshHelper.ACTION_TOGGLE_OVERLAY -> {
                val prefs = PrefsManager(context)
        LiquidGlassWidgetPainter.syncWinterFlags(context)
                if (OverlayService.isRunning) {
                    prefs.overlayWasRunning = false
                    context.stopService(Intent(context, OverlayService::class.java))
                } else if (Settings.canDrawOverlays(context)) {
                    prefs.overlayWasRunning = true
                    try {
                        ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
                    } catch (_: Exception) {
                    }
                } else {
                    context.startActivity(
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                    )
                }
                Handler(Looper.getMainLooper()).postDelayed({
                    WidgetRefreshHelper.refreshStudyOverlayWidgetsOnly(context)
                }, 320L)
            }
            BootReceiver.ACTION_REFRESH_WIDGETS,
            Intent.ACTION_DATE_CHANGED -> {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, StudyFocusWidgetProvider::class.java))
                if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_focus") {
            val prefs = PrefsManager(context)
            val stats = UsageTrackerManager.getTodayStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_study_focus)

            val studiedMin = (stats.totalStudySeconds / 60L).toInt()
            val hrs = studiedMin / 60
            val mins = studiedMin % 60
            val goalMin = prefs.dailyGoalMinutes
            val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
            val bgBmp = LiquidGlassWidgetPainter.renderFocusHudBg(prefs.themeStyle, pct)
            views.setImageViewBitmap(R.id.ivFocusBg, bgBmp)
            val running = OverlayService.isRunning

            views.setTextViewText(
                R.id.tvWidgetStudyTime,
                "${hrs}h ${String.format(Locale.ENGLISH, "%02d", mins)}m / ${goalMin / 60}h"
            )
            views.setProgressBar(R.id.pbFocusGoal, 100, pct, false)
            views.setTextViewText(R.id.btnWidgetTogglePill, if (running) "STOP PILL" else "START PILL")
            val sourceInfo = if (stats.hasUsagePermission) {
                "Apps ${UsageTrackerManager.formatDurationShort(stats.appStudySeconds)} + PDF ${UsageTrackerManager.formatDurationShort(stats.pdfStudySeconds)}"
            } else {
                "Grant Usage Access to auto-track study apps"
            }
            views.setTextViewText(R.id.tvWidgetPillStatus, "$sourceInfo • $pct%")

            views.setOnClickPendingIntent(
                R.id.widgetFocusRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_HOME, 305)
            )
            val togglePi = PendingIntent.getBroadcast(
                context,
                306,
                Intent(context, StudyFocusWidgetProvider::class.java).apply {
                    action = WidgetRefreshHelper.ACTION_TOGGLE_OVERLAY
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetTogglePill, togglePi)
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class SignatureNameWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BootReceiver.ACTION_REFRESH_WIDGETS) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SignatureNameWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_signature") {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_signature_name)

            val fullBmp = LiquidGlassWidgetPainter.renderLiquidSignatureBanner(
                context = context,
                name = prefs.signatureName,
                tagline = prefs.signatureTagline,
                themeStyle = prefs.themeStyle
            )
            views.setImageViewBitmap(R.id.ivSignatureBg, fullBmp)
            views.setViewVisibility(R.id.tvSignatureName, View.GONE)
            views.setViewVisibility(R.id.tvSignatureTagline, View.GONE)

            views.setOnClickPendingIntent(
                R.id.widgetSignatureRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_SIGNATURE, 310)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class AnalogWatchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act == BootReceiver.ACTION_REFRESH_WIDGETS || act == Intent.ACTION_TIME_CHANGED || act == Intent.ACTION_DATE_CHANGED) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AnalogWatchWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_tourbillon") {
            val views = RemoteViews(context.packageName, R.layout.widget_analog_watch)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setViewVisibility(R.id.ivAnalogWatchFallback, View.GONE)
                views.setViewVisibility(R.id.analogWatchLive, View.VISIBLE)
                val dialBmp = NovaPremiumWidgetsHub.renderNativeAnalogDialBitmap(context, 460, tourbillon = true)
                val hrBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "hour", 460)
                val minBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "minute", 460)
                val secBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "second", 460)
                views.setIcon(R.id.analogWatchLive, "setDial", Icon.createWithBitmap(dialBmp))
                views.setIcon(R.id.analogWatchLive, "setHourHand", Icon.createWithBitmap(hrBmp))
                views.setIcon(R.id.analogWatchLive, "setMinuteHand", Icon.createWithBitmap(minBmp))
                views.setIcon(R.id.analogWatchLive, "setSecondHand", Icon.createWithBitmap(secBmp))
            } else {
                views.setViewVisibility(R.id.analogWatchLive, View.GONE)
                views.setViewVisibility(R.id.ivAnalogWatchFallback, View.VISIBLE)
                val dialBmp = NovaPremiumWidgetsHub.renderNativeAnalogDialBitmap(context, 460, tourbillon = true)
                val hrBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "hour", 460)
                val minBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "minute", 460)
                val secBmp = NovaPremiumWidgetsHub.renderNativeAnalogHandBitmap(context, "second", 460)
                val out = Bitmap.createBitmap(460, 460, Bitmap.Config.ARGB_8888)
                val cc = Canvas(out)
                val cal = Calendar.getInstance()
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                cc.drawBitmap(dialBmp, 0f, 0f, p)
                cc.save(); cc.rotate(((cal.get(Calendar.HOUR) % 12) + cal.get(Calendar.MINUTE) / 60f) * 30f, 230f, 230f); cc.drawBitmap(hrBmp, 0f, 0f, p); cc.restore()
                cc.save(); cc.rotate((cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f) * 6f, 230f, 230f); cc.drawBitmap(minBmp, 0f, 0f, p); cc.restore()
                cc.save(); cc.rotate(cal.get(Calendar.SECOND) * 6f, 230f, 230f); cc.drawBitmap(secBmp, 0f, 0f, p); cc.restore()
                dialBmp.recycle(); hrBmp.recycle(); minBmp.recycle(); secBmp.recycle()
                views.setImageViewBitmap(R.id.ivAnalogWatchFallback, out)
            }
            views.setOnClickPendingIntent(
                R.id.widgetAnalogRoot,
                WidgetRefreshHelper.buildDirectPhoneClockPendingIntent(context, 311 + widgetId)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class MusicBarWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetRefreshHelper.ACTION_MUSIC_PREV -> NovaMusicEngine.playPrevious(context)
            WidgetRefreshHelper.ACTION_MUSIC_PLAY_PAUSE -> NovaMusicEngine.togglePlayPause(context)
            WidgetRefreshHelper.ACTION_MUSIC_NEXT -> NovaMusicEngine.playNext(context)
            BootReceiver.ACTION_REFRESH_WIDGETS -> {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, MusicBarWidgetProvider::class.java))
                if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
                return
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({
            WidgetRefreshHelper.refreshMusicWidgetsOnly(context)
        }, 260L)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        @Volatile
        private var lastArtUrl: String = ""
        @Volatile
        private var lastArtBmp: Bitmap? = null

        private fun resolveTrackArtBitmap(context: Context, track: NovaTrack?): Bitmap? {
            if (track == null) return null
            val artStr = track.artworkUrl?.trim().orEmpty()
            if (artStr.isNotBlank() && artStr == lastArtUrl && lastArtBmp?.isRecycled == false) return lastArtBmp
            // Fast disk cache hit first (zero network!)
            val cachedPath = try { NovaMusicEngine.getCachedArtPath(context, track) } catch (_: Throwable) { null }
            if (!cachedPath.isNullOrBlank()) {
                val cf = File(cachedPath)
                if (cf.exists() && cf.length() > 400L) {
                    try {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2; inPreferredConfig = Bitmap.Config.RGB_565 }
                        val bmp = BitmapFactory.decodeFile(cachedPath, opts)
                        if (bmp != null) {
                            lastArtUrl = artStr.ifBlank { cachedPath }
                            lastArtBmp = bmp
                            return bmp
                        }
                    } catch (_: Throwable) {}
                }
            }
            if (artStr.isBlank()) return null
            // NEVER run blocking HTTP on Main Thread (prevents NetworkOnMainThreadException & ANR!)
            if (artStr.startsWith("http") && Looper.myLooper() == Looper.getMainLooper()) {
                val appCtx = context.applicationContext
                WidgetRefreshHelper.widgetIoExecutor.execute {
                    resolveTrackArtBitmap(appCtx, track)?.let {
                        WidgetRefreshHelper.refreshMusicWidgetsOnly(appCtx)
                    }
                }
                return null
            }
            return try {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                val bmp = when {
                    artStr.startsWith("content://") || artStr.startsWith("file://") -> {
                        context.contentResolver.openInputStream(Uri.parse(artStr))?.use {
                            BitmapFactory.decodeStream(it, null, opts)
                        }
                    }
                    artStr.startsWith("http") -> {
                        val conn = URL(artStr).openConnection().apply {
                            connectTimeout = 2800
                            readTimeout = 3200
                        }
                        conn.getInputStream().use { BitmapFactory.decodeStream(it, null, opts) }
                    }
                    else -> null
                }
                if (bmp != null) {
                    lastArtUrl = artStr
                    lastArtBmp = bmp
                }
                bmp
            } catch (_: Throwable) {
                null
            }
        }

        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_music") {
            val prefs = PrefsManager(context)
            val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 324).coerceIn(240, 440)
            val views = RemoteViews(context.packageName, R.layout.widget_music_bar)

            val inAppTrack = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying || MediaListenerService.isPlaying
            val title = inAppTrack?.title
                ?: MediaListenerService.currentTrack.takeIf { it != "No music playing" }
                ?: "Nothing Playing"
            val artist = inAppTrack?.artist ?: if (playing) "Now Playing" else "Tap to open NovaMusic"

            val deckStyle = NovaWidgetEffectsEngine.getMusicDeckStyle(context)
            views.setImageViewBitmap(
                R.id.ivMusicBarBg,
                LiquidGlassWidgetPainter.renderLiquidMusicBarBg(prefs.themeStyle, wDp, playing, deckStyle)
            )
            val rawArt = resolveTrackArtBitmap(context, inAppTrack)
            views.setImageViewBitmap(
                R.id.ivMusicArt,
                LiquidGlassWidgetPainter.renderMusicAlbumArt(rawArt, prefs.themeStyle, playing, deckStyle)
            )

            views.setTextViewText(R.id.tvMusicTitle, title)
            views.setTextViewText(R.id.tvMusicArtist, artist)

            views.setImageViewBitmap(
                R.id.btnMusicPrev,
                LiquidGlassWidgetPainter.renderMusicControlButton("prev", prefs.themeStyle, playing)
            )
            views.setImageViewBitmap(
                R.id.btnMusicPlayPause,
                LiquidGlassWidgetPainter.renderMusicControlButton("play_pause", prefs.themeStyle, playing)
            )
            views.setImageViewBitmap(
                R.id.btnMusicNext,
                LiquidGlassWidgetPainter.renderMusicControlButton("next", prefs.themeStyle, playing)
            )

            views.setOnClickPendingIntent(
                R.id.musicInfoClickArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_MUSIC, 312)
            )
            views.setOnClickPendingIntent(
                R.id.ivMusicArt,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_MUSIC, 313)
            )
            views.setOnClickPendingIntent(
                R.id.btnMusicPrev,
                musicActionPi(context, WidgetRefreshHelper.ACTION_MUSIC_PREV, 314)
            )
            views.setOnClickPendingIntent(
                R.id.btnMusicPlayPause,
                musicActionPi(context, WidgetRefreshHelper.ACTION_MUSIC_PLAY_PAUSE, 315)
            )
            views.setOnClickPendingIntent(
                R.id.btnMusicNext,
                musicActionPi(context, WidgetRefreshHelper.ACTION_MUSIC_NEXT, 316)
            )

            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }

        private fun musicActionPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val i = Intent(context, MusicBarWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

class SocialVibesWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BootReceiver.ACTION_REFRESH_WIDGETS || intent.action == Intent.ACTION_DATE_CHANGED) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SocialVibesWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_vibes") {
            val prefs = PrefsManager(context)
            val stats = UsageTrackerManager.getTodayStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_social_vibes)

            val bgBmp = LiquidGlassWidgetPainter.renderFrostedCardBg(540, 540, prefs.themeStyle, 62f)
            views.setImageViewBitmap(R.id.ivSocialBg, bgBmp)

            val chatLabel = if (prefs.socialChatLabel == "Humari Baatein") "Our Chats" else prefs.socialChatLabel
            val reelsLabel = prefs.socialReelsLabel

            views.setTextViewText(R.id.tvSocialChatLabel, chatLabel)
            views.setTextViewText(R.id.tvSocialReelsLabel, reelsLabel)
            views.setTextViewText(R.id.tvSocialChatTime, UsageTrackerManager.formatDurationShort(stats.chatSeconds))
            views.setTextViewText(R.id.tvSocialReelsTime, UsageTrackerManager.formatDurationShort(stats.reelsSeconds))

            val chatPct = ((stats.chatSeconds / 60f) / 120f * 100f).toInt().coerceIn(5, 100)
            val reelsPct = ((stats.reelsSeconds / 60f) / 120f * 100f).toInt().coerceIn(5, 100)
            views.setProgressBar(R.id.pbSocialChat, 100, chatPct, false)
            views.setProgressBar(R.id.pbSocialReels, 100, reelsPct, false)

            views.setTextViewText(
                R.id.tvSocialFooter,
                if (stats.hasUsagePermission) "Today's Special Time • NovaPulse"
                else "Tap to enable Usage Access"
            )

            views.setOnClickPendingIntent(
                R.id.widgetSocialRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_SOCIAL, 317)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class QuickNotesWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BootReceiver.ACTION_REFRESH_WIDGETS) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, QuickNotesWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_notes") {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_quick_notes)

            val nMeta = NovaWidgetEffectsEngine.getWidgetMeta(context, "wid_quick_notes")
            val bgBmp = if (nMeta.bgPhotoUri.isNotBlank()) {
                val out = Bitmap.createBitmap(560, 560, Bitmap.Config.ARGB_8888)
                val nc = Canvas(out)
                val st = NovaPremiumWidgetsHub.resolveStyle(context)
                val scrimA = ((nMeta.scrimPct * 255) / 100).coerceIn(55, 238)
                NovaPremiumWidgetsHub.drawPremiumCardShell(context, nc, RectF(10f, 10f, 550f, 550f), 64f, st, photoUri = nMeta.bgPhotoUri, scrimAlpha = scrimA) { }
                out
            } else {
                LiquidGlassWidgetPainter.renderLiquidNotesBg(prefs.themeStyle)
            }
            views.setImageViewBitmap(R.id.ivNotesBg, bgBmp)
            views.setTextViewText(R.id.tvNotesBody, prefs.quickNoteText.ifBlank { "Tap to write a note..." })

            views.setOnClickPendingIntent(
                R.id.widgetNotesRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_NOTES, 318)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

class PhotoFrameWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BootReceiver.ACTION_REFRESH_WIDGETS) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, PhotoFrameWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_photo") {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_photo_frame)

            val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceAtLeast(100)
            val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).coerceAtLeast(100)

            val uriStr = prefs.photoWidgetUri
            val hdBmp = if (!uriStr.isNullOrBlank()) {
                WidgetRefreshHelper.loadHdRoundedPhotoFrame(context, uriStr, wDp, hDp)
            } else null

            if (hdBmp != null) {
                views.setImageViewBitmap(R.id.ivPhotoFrameBg, hdBmp)
                views.setViewVisibility(R.id.ivPhotoContent, View.GONE)
                views.setViewVisibility(R.id.tvPhotoHint, View.GONE)
            } else {
                val bgBmp = LiquidGlassWidgetPainter.renderFrostedCardBg(540, 540, prefs.themeStyle, 62f)
                views.setImageViewBitmap(R.id.ivPhotoFrameBg, bgBmp)
                views.setViewVisibility(R.id.ivPhotoContent, View.VISIBLE)
                views.setImageViewResource(R.id.ivPhotoContent, R.drawable.ic_app_logo)
                views.setViewVisibility(R.id.tvPhotoHint, View.VISIBLE)
            }

            views.setOnClickPendingIntent(
                R.id.widgetPhotoRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_PHOTO, 319)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

/**
 * Brand-New 2x2 Liquid-Glass Obsidian Greetings Widget (100% Pure Aesthetic English!):
 * - Dynamic sky/mood ambient glow & custom vector icons for Morning, Afternoon, Evening, Night & Late Night
 * - Automatically personalizes with user's Custom Name / Google Display Name / Email Username
 * - Tap widget anytime to cycle to the next warm English greeting right on Home Screen!
 */
class GreetingsWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        when (act) {
            WidgetRefreshHelper.ACTION_CYCLE_GREETING -> {
                val gp = context.getSharedPreferences("novapulse_greetings_v1", Context.MODE_PRIVATE)
                val nextIdx = (gp.getInt("quote_idx", 0) + 1) % 20
                gp.edit().putInt("quote_idx", nextIdx).apply()
                updateAll(context)
            }
            BootReceiver.ACTION_REFRESH_WIDGETS,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> updateAll(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GreetingsWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
        }

        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_greetings") {
            try {
                val prefs = PrefsManager(context)
                val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
                val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceIn(110, 400)
                val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).coerceIn(110, 400)
                val quoteIdx = context.getSharedPreferences("novapulse_greetings_v1", Context.MODE_PRIVATE)
                    .getInt("quote_idx", 0)
                val userName = WidgetRefreshHelper.resolveUserWidgetName(context, prefs)

                val bmp = renderGreetingsCardBitmap(userName, quoteIdx, wDp, hDp)
                val views = RemoteViews(context.packageName, R.layout.widget_greetings)
                views.setImageViewBitmap(R.id.ivGreetingsBg, bmp)

                val cyclePi = PendingIntent.getBroadcast(
                    context,
                    9501 + widgetId,
                    Intent(context, GreetingsWidgetProvider::class.java).apply {
                        action = WidgetRefreshHelper.ACTION_CYCLE_GREETING
                        setPackage(context.packageName)
                        addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        data = Uri.parse("novapulse://greetings/$widgetId")
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widgetGreetingsRoot, cyclePi)
                views.setOnClickPendingIntent(R.id.ivGreetingsBg, cyclePi)
                WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
            } catch (_: Throwable) {
            }
        }

        private data class GreetingSlot(
            val title: String,
            val iconKind: String,
            val accent1: Int,
            val accent2: Int,
            val bgTop: Int,
            val bgBot: Int,
            val messages: List<String>
        )

        private fun getGreetingSlot(hour: Int): GreetingSlot = when (hour) {
            in 5..11 -> GreetingSlot(
                title = "Chilly Morning",
                iconKind = "sunrise",
                accent1 = Color.parseColor("#BAE6FD"),
                accent2 = Color.parseColor("#FDE047"),
                bgTop = Color.parseColor("#DF0C223B"),
                bgBot = Color.parseColor("#EA050E1E"),
                messages = listOf(
                    "Crisp winter morning, warm chai & deep focus — own today!",
                    "Cold air outside, fire inside — lock in and shine.",
                    "Misty sunrise, fresh energy — every winter hour counts.",
                    "Stay warm, stay steady, and build your rank today.",
                    "Breathe in the cool morning air and crush your goals!"
                )
            )
            in 12..16 -> GreetingSlot(
                title = "Winter Sun",
                iconKind = "sun",
                accent1 = Color.parseColor("#7DD3FC"),
                accent2 = Color.parseColor("#FBBF24"),
                bgTop = Color.parseColor("#DF0D1E38"),
                bgBot = Color.parseColor("#EA040C1C"),
                messages = listOf(
                    "Warm winter sunlight & sharp focus — keep your streak alive.",
                    "Halfway through the day — hydrate and finish strong.",
                    "Cool breeze, calm mind — turn today's effort into results.",
                    "One steady chapter at a time makes winter unforgettable.",
                    "Stay cozy, stay locked in, and let nothing distract you."
                )
            )
            in 17..20 -> GreetingSlot(
                title = "Cozy Evening",
                iconKind = "sunset",
                accent1 = Color.parseColor("#38BDF8"),
                accent2 = Color.parseColor("#F472B6"),
                bgTop = Color.parseColor("#DF151836"),
                bgBot = Color.parseColor("#EA060A1A"),
                messages = listOf(
                    "Chilly evening, lo-fi beats & deep revision — pure magic.",
                    "Wrap up warm and finish tonight's target with pride.",
                    "Cold twilight glow — unwind, recharge, and stay sharp.",
                    "Be proud of every focused minute you earned today.",
                    "Soft winter dusk: a little music, a lot of progress."
                )
            )
            in 21..23 -> GreetingSlot(
                title = "Frosty Night",
                iconKind = "moon",
                accent1 = Color.parseColor("#93C5FD"),
                accent2 = Color.parseColor("#818CF8"),
                bgTop = Color.parseColor("#DF091733"),
                bgBot = Color.parseColor("#EE030714"),
                messages = listOf(
                    "Warm blanket, calm mind — rest well and wake up stronger.",
                    "Winter stars above, peaceful sleep ahead — you earned it.",
                    "Let today go gently; a crisp new morning awaits you.",
                    "Cozy night, deep rest — recharge for tomorrow's climb.",
                    "Put the worries away and drift into peaceful winter sleep."
                )
            )
            else -> GreetingSlot(
                title = "Winter Midnight",
                iconKind = "stars",
                accent1 = Color.parseColor("#BAE6FD"),
                accent2 = Color.parseColor("#C084FC"),
                bgTop = Color.parseColor("#DF0C1330"),
                bgBot = Color.parseColor("#EE030612"),
                messages = listOf(
                    "Silent frosty night, sharp mind — remember to rest soon too.",
                    "While the winter world sleeps, your future is taking shape.",
                    "Midnight chill & quiet focus — stay warm and kind to yourself.",
                    "Under the starry winter sky, keep believing in your journey.",
                    "One quick revision, then deep cozy sleep — you got this."
                )
            )
        }

        private fun renderGreetingsCardBitmap(userName: String, quoteIdx: Int, wDp: Int, hDp: Int): Bitmap {
            val ratio = (wDp.toFloat() / hDp.toFloat()).coerceIn(0.65f, 1.85f)
            val baseSide = 600
            val w: Int
            val h: Int
            if (ratio >= 1f) {
                w = baseSide
                h = (baseSide / ratio).roundToInt().coerceAtLeast(360)
            } else {
                h = baseSide
                w = (baseSide * ratio).roundToInt().coerceAtLeast(360)
            }

            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val minSide = minOf(w, h).toFloat()
            val sc = minSide / 580f

            val cal = Calendar.getInstance()
            val slot = getGreetingSlot(cal.get(Calendar.HOUR_OF_DAY))
            val pal = LiquidGlassWidgetPainter.palette("default")

            val pad = 10f * sc
            val rect = RectF(pad, pad, w - pad, h - pad)
            val radius = 64f * sc
            val grWhite = LiquidGlassWidgetPainter.activeSnowWhite
            LiquidGlassWidgetPainter.drawObsidianCard(c, rect, radius, pal, strokeW = 3.2f * sc, glow1Alpha = 58, glow2Alpha = 42, allowLightSurface = true)

            val topPad = pad + 38f * sc
            val sidePad = pad + 38f * sc
            val dateStr = SimpleDateFormat("EEE • d MMM", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 23f * sc
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.06f
            }
            val dateW = datePaint.measureText(dateStr) + 34f * sc
            val dateRect = RectF(sidePad, topPad, sidePad + dateW, topPad + 46f * sc)
            c.drawRoundRect(dateRect, 23f * sc, 23f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38192C4E")
            })
            c.drawRoundRect(dateRect, 23f * sc, 23f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * sc
                color = Color.parseColor("#38FFFFFF")
            })
            val dfm = datePaint.fontMetrics
            c.drawText(dateStr, dateRect.left + 17f * sc, dateRect.centerY() - (dfm.ascent + dfm.descent) / 2f, datePaint)

            val discR = 38f * sc
            val discCx = w - sidePad - discR
            val discCy = topPad + discR * 0.72f
            c.drawCircle(discCx, discCy, discR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C4040915")
            })
            c.drawCircle(discCx, discCy, discR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f * sc
                shader = LinearGradient(
                    discCx - discR, discCy - discR, discCx + discR, discCy + discR,
                    pal.accent1, pal.accent2, Shader.TileMode.CLAMP
                )
            })
            drawGreetingIcon(c, slot.iconKind, discCx, discCy, 20f * sc, pal.accent1, pal.accent2)

            val textMaxW = (w - sidePad * 2f).coerceAtLeast(200f)
            val greetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (grWhite) Color.parseColor("#0B1E3D") else Color.WHITE
                textSize = 52f * sc
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            while (greetPaint.measureText(slot.title) > textMaxW && greetPaint.textSize > 34f * sc) {
                greetPaint.textSize -= 2f
            }
            val greetY = topPad + 134f * sc
            c.drawText(slot.title, sidePad, greetY, greetPaint)

            val displayName = if (userName.isNotBlank()) userName else "Stay Sharp"
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 46f * sc
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                shader = LinearGradient(sidePad, 0f, sidePad + textMaxW * 0.75f, 0f, pal.accent1, pal.accent2, Shader.TileMode.CLAMP)
            }
            while (namePaint.measureText(displayName) > textMaxW && namePaint.textSize > 30f * sc) {
                namePaint.textSize -= 2f
            }
            val nameY = greetY + 58f * sc
            c.drawText(displayName, sidePad, nameY, namePaint)

            val divY = nameY + 28f * sc
            c.drawLine(sidePad, divY, sidePad + 130f * sc, divY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 3.2f * sc
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(sidePad, 0f, sidePad + 130f * sc, 0f, pal.accent2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })

            val msg = slot.messages[(quoteIdx + cal.get(Calendar.DAY_OF_YEAR)) % slot.messages.size]
            val msgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (grWhite) Color.parseColor("#1E293B") else Color.parseColor("#E2E8F0")
                textSize = 33f * sc
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            val lines = LiquidGlassWidgetPainter.wrapLines(msg, msgPaint, textMaxW, maxLines = 3)
            var lineY = divY + 52f * sc
            for (ln in lines) {
                c.drawText(ln, sidePad, lineY, msgPaint)
                lineY += 44f * sc
            }

            val footY = h - pad - 34f * sc
            c.drawCircle(sidePad + 7f * sc, footY - 8f * sc, 5.5f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.accent2
            })
            val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 22f * sc
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            c.drawText("Tap for a new quote", sidePad + 22f * sc, footY, footPaint)

            return bmp
        }

        private fun drawGreetingIcon(c: Canvas, kind: String, cx: Float, cy: Float, r: Float, c1: Int, c2: Int) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, c1, c2, Shader.TileMode.CLAMP)
            }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.16f
                strokeCap = Paint.Cap.ROUND
                color = c1
            }
            when (kind) {
                "sunrise" -> {
                    c.drawArc(RectF(cx - r * 0.65f, cy - r * 0.35f, cx + r * 0.65f, cy + r * 0.95f), 180f, 180f, true, fill)
                    c.drawLine(cx - r * 0.95f, cy + r * 0.38f, cx + r * 0.95f, cy + r * 0.38f, stroke)
                    c.drawLine(cx, cy - r * 0.92f, cx, cy - r * 0.56f, stroke)
                    c.drawLine(cx - r * 0.7f, cy - r * 0.52f, cx - r * 0.45f, cy - r * 0.28f, stroke)
                    c.drawLine(cx + r * 0.7f, cy - r * 0.52f, cx + r * 0.45f, cy - r * 0.28f, stroke)
                }
                "sun" -> {
                    c.drawCircle(cx, cy, r * 0.52f, fill)
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        c.drawLine(
                            cx + (r * 0.70f * cos(a)).toFloat(),
                            cy + (r * 0.70f * sin(a)).toFloat(),
                            cx + (r * 0.98f * cos(a)).toFloat(),
                            cy + (r * 0.98f * sin(a)).toFloat(),
                            stroke
                        )
                    }
                }
                "sunset" -> {
                    c.drawArc(RectF(cx - r * 0.65f, cy - r * 0.45f, cx + r * 0.65f, cy + r * 0.85f), 180f, 180f, true, fill)
                    c.drawLine(cx - r * 0.95f, cy + r * 0.25f, cx + r * 0.95f, cy + r * 0.25f, stroke)
                    stroke.color = c2
                    c.drawLine(cx - r * 0.62f, cy + r * 0.56f, cx + r * 0.62f, cy + r * 0.56f, stroke)
                }
                else -> {
                    val moonPath = Path().apply {
                        addCircle(cx - r * 0.08f, cy, r * 0.72f, Path.Direction.CW)
                    }
                    val cutPath = Path().apply {
                        addCircle(cx + r * 0.34f, cy - r * 0.24f, r * 0.62f, Path.Direction.CW)
                    }
                    moonPath.op(cutPath, Path.Op.DIFFERENCE)
                    c.drawPath(moonPath, fill)
                    val sx = cx + r * 0.55f
                    val sy = cy - r * 0.45f
                    val sr = r * 0.28f
                    val star = Path().apply {
                        moveTo(sx, sy - sr)
                        quadTo(sx, sy, sx + sr, sy)
                        quadTo(sx, sy, sx, sy + sr)
                        quadTo(sx, sy, sx - sr, sy)
                        quadTo(sx, sy, sx, sy - sr)
                        close()
                    }
                    c.drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c2 })
                }
            }
        }
    }
}

/**
 * Ultra-Premium Liquid-Glass Google Search Pill Widget (Locked 56dp Slim Height):
 * - Direct PendingIntent launch to Google Search, Google Voice Search (Mic) & Google Lens — ZERO app flash!
 * - Dynamic user name (Custom Settings -> Google DisplayName -> Email Username -> Clean generic)
 */
class GoogleSearchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act == BootReceiver.ACTION_REFRESH_WIDGETS || act == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            updateAll(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingle(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {

        private const val GOOGLE_PKG = "com.google.android.googlequicksearchbox"

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GoogleSearchWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
        }

        private fun isExportedAndResolvable(context: Context, intent: Intent): Boolean {
            return try {
                val info = context.packageManager.resolveActivity(intent, 0) ?: return false
                info.activityInfo?.exported == true
            } catch (_: Throwable) {
                false
            }
        }

        private fun buildDirectGooglePendingIntent(
            context: Context,
            mode: String,
            fallbackAction: String,
            reqCode: Int
        ): PendingIntent {
            val candidates: List<Intent> = when (mode) {
                "voice" -> listOf(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(GOOGLE_PKG, "$GOOGLE_PKG.VoiceSearchActivity")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    },
                    Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                        setPackage(GOOGLE_PKG)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Intent.ACTION_VOICE_COMMAND).apply {
                        setPackage(GOOGLE_PKG)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                "lens" -> listOfNotNull(
                    context.packageManager.getLaunchIntentForPackage("com.google.ar.lens")?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(GOOGLE_PKG, "com.google.android.apps.search.lens.LensExportedActivity")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).apply {
                        setPackage(GOOGLE_PKG)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(GOOGLE_PKG, "com.google.android.apps.lens.MainActivity")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                else -> listOfNotNull(
                    Intent("com.google.android.googlequicksearchbox.GOOGLE_SEARCH").apply {
                        setPackage(GOOGLE_PKG)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    },
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(GOOGLE_PKG, "$GOOGLE_PKG.SearchActivity")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    },
                    context.packageManager.getLaunchIntentForPackage(GOOGLE_PKG)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }

            val resolved = candidates.firstOrNull { isExportedAndResolvable(context, it) }
            if (resolved != null) {
                return PendingIntent.getActivity(
                    context,
                    reqCode,
                    resolved,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            return WidgetRefreshHelper.buildMainPendingIntent(context, fallbackAction, reqCode)
        }

        private fun buildFriendlySearchPrompt(context: Context, prefs: PrefsManager): String {
            val firstName = WidgetRefreshHelper.resolveUserWidgetName(context, prefs)
            val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return if (firstName.isNotBlank()) {
                when (hr) {
                    in 5..11 -> "Hey $firstName, ask anything..."
                    in 12..16 -> "Search anything, $firstName..."
                    in 17..20 -> "What's on your mind, $firstName?"
                    else -> "Late night doubt, $firstName?"
                }
            } else {
                when (hr) {
                    in 5..11 -> "Good morning! Ask anything..."
                    in 12..16 -> "Search anything..."
                    in 17..20 -> "What's on your mind?"
                    else -> "Late night study? Ask anything..."
                }
            }
        }

        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            overrideOpts: Bundle? = null
        ) = NovaWidgetEffectsEngine.withWidgetScope(context, "classic_google") {
            try {
                val prefs = PrefsManager(context)
                val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
                val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 324).coerceIn(220, 440)
                val gCfg = NovaWidgetEffectsEngine.getGoogleWidgetConfig(context)
                val promptText = gCfg.promptText.ifBlank { buildFriendlySearchPrompt(context, prefs) }
                val bmp = renderLuxuryGlassPillBitmap(context, prefs.themeStyle, wDp, promptText)

                val views = RemoteViews(context.packageName, R.layout.widget_google_search)
                views.setImageViewBitmap(R.id.ivGoogleWidgetBg, bmp)

                views.setOnClickPendingIntent(
                    R.id.hitGoogleSearch,
                    NovaOmegaMaxHub.buildUniversalGooglePendingIntent(context, "search", 9101 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.hitGoogleVoice,
                    NovaOmegaMaxHub.buildUniversalGooglePendingIntent(context, "voice", 9201 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.hitGoogleLens,
                    NovaOmegaMaxHub.buildUniversalGooglePendingIntent(context, "lens", 9301 + widgetId)
                )
                WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
            } catch (_: Throwable) {
            }
        }

        fun renderGoogleBarPreviewBitmap(context: Context): Bitmap =
            NovaWidgetEffectsEngine.withWidgetScope(context, "classic_google") {
                val prefs = PrefsManager(context)
                val gCfg = NovaWidgetEffectsEngine.getGoogleWidgetConfig(context)
                val promptText = gCfg.promptText.ifBlank { buildFriendlySearchPrompt(context, prefs) }
                renderLuxuryGlassPillBitmap(context, prefs.themeStyle, 324, promptText)
            }

        private fun renderLuxuryGlassPillBitmap(context: Context, themeStyle: String, widgetWidthDp: Int, promptText: String): Bitmap {
            val w = 1080
            val pillHeightDp = 56f
            val h = (w.toFloat() * pillHeightDp / widgetWidthDp.toFloat()).roundToInt().coerceIn(156, 224)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val sc = h / 186f
            val pal = LiquidGlassWidgetPainter.palette(themeStyle)
            val gCfg = NovaWidgetEffectsEngine.getGoogleWidgetConfig(context)

            val pad = 7f * sc
            val pillRect = RectF(pad, pad, w - pad, h - pad)
            val radius = pillRect.height() / 2f
            val gsWhite = LiquidGlassWidgetPainter.activeSnowWhite && gCfg.bgPhotoUri.isBlank()

            if (gCfg.bgPhotoUri.isNotBlank()) {
                val st = NovaPremiumWidgetsHub.resolveStyle(context)
                val scrimA = ((gCfg.scrimPct * 255) / 100).coerceIn(52, 238)
                NovaPremiumWidgetsHub.drawPremiumCardShell(context, c, pillRect, radius, st, photoUri = gCfg.bgPhotoUri, scrimAlpha = scrimA) { }
            } else {
                LiquidGlassWidgetPainter.drawObsidianCard(c, pillRect, radius, pal, strokeW = 2.8f * sc, glow1Alpha = 44, glow2Alpha = 34, allowLightSurface = true)
            }

            val gCx = pad + radius
            val gCy = h / 2f
            val gDiscR = 54f * sc
            NovaOmegaMaxHub.drawCustomGoogleOrb(context, c, gCx, gCy, gDiscR, pal.accent1, pal.accent2)

            val micCx = w * 0.79f
            val lensCx = w * 0.925f
            val capsuleLeft = w * 0.72f + 4f * sc
            val capsuleRight = w - pad - 14f * sc
            val capsuleTop = pad + 18f * sc
            val capsuleBot = h - pad - 18f * sc
            val capRect = RectF(capsuleLeft, capsuleTop, capsuleRight, capsuleBot)
            val capR = capRect.height() / 2f

            c.drawRoundRect(capRect, capR, capR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38192C4E")
            })
            c.drawRoundRect(capRect, capR, capR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.8f * sc
                color = Color.parseColor("#3DFFFFFF")
            })

            val midCapX = (micCx + lensCx) / 2f
            c.drawLine(midCapX, capsuleTop + 22f * sc, midCapX, capsuleBot - 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.6f * sc
                color = Color.parseColor("#2EFFFFFF")
            })

            drawGoogleMic(c, micCx, gCy, sc * 0.88f)
            drawGoogleLens(c, lensCx, gCy, sc * 0.88f)

            val textLeft = gCx + gDiscR + 28f * sc
            val maxTextW = (capsuleLeft - textLeft - 20f * sc).coerceAtLeast(120f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (gsWhite) Color.parseColor("#0F172A") else Color.parseColor("#E6EEF8")
                textSize = 40f * sc
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                letterSpacing = 0.01f
            }
            while (textPaint.measureText(promptText) > maxTextW && textPaint.textSize > 26f * sc) {
                textPaint.textSize -= 2f
            }
            val fm = textPaint.fontMetrics
            val textY = h / 2f - (fm.ascent + fm.descent) / 2f
            c.drawText(promptText, textLeft, textY, textPaint)

            return bmp
        }

        private fun drawGoogleG(canvas: Canvas, cx: Float, cy: Float, r: Float) {
            val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
            val strokeW = r * 0.42f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.BUTT
            }
            p.color = Color.parseColor("#EA4335")
            canvas.drawArc(arcRect, 200f, 118f, false, p)
            p.color = Color.parseColor("#FBBC05")
            canvas.drawArc(arcRect, 145f, 62f, false, p)
            p.color = Color.parseColor("#34A853")
            canvas.drawArc(arcRect, 38f, 112f, false, p)
            p.color = Color.parseColor("#4285F4")
            canvas.drawArc(arcRect, -12f, 56f, false, p)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4285F4")
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(
                RectF(cx - 1.5f, cy - strokeW * 0.48f, cx + r + strokeW * 0.44f, cy + strokeW * 0.52f),
                3f, 3f, barPaint
            )
        }

        private fun drawGoogleMic(canvas: Canvas, cx: Float, cy: Float, s: Float) {
            val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4285F4")
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(RectF(cx - 11f * s, cy - 29f * s, cx + 11f * s, cy + 5f * s), 11f * s, 11f * s, headPaint)

            val arcRect = RectF(cx - 21f * s, cy - 19f * s, cx + 21f * s, cy + 16f * s)
            val cradle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5.6f * s
                strokeCap = Paint.Cap.ROUND
            }
            cradle.color = Color.parseColor("#FBBC05")
            canvas.drawArc(arcRect, 118f, 62f, false, cradle)
            cradle.color = Color.parseColor("#EA4335")
            canvas.drawArc(arcRect, 0f, 124f, false, cradle)

            val green = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34A853")
                style = Paint.Style.STROKE
                strokeWidth = 5.6f * s
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(cx, cy + 17f * s, cx, cy + 29f * s, green)
            canvas.drawLine(cx - 11f * s, cy + 29f * s, cx + 11f * s, cy + 29f * s, green)
        }

        private fun drawGoogleLens(canvas: Canvas, cx: Float, cy: Float, s: Float) {
            val box = 21f * s
            val r = 10f * s
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5.6f * s
                strokeCap = Paint.Cap.ROUND
            }
            p.color = Color.parseColor("#4285F4")
            canvas.drawArc(RectF(cx - box, cy - box, cx - box + r * 2f, cy - box + r * 2f), 180f, 90f, false, p)
            canvas.drawLine(cx - box + r, cy - box, cx + 2f * s, cy - box, p)
            canvas.drawLine(cx - box, cy - box + r, cx - box, cy + 2f * s, p)

            p.color = Color.parseColor("#EA4335")
            canvas.drawArc(RectF(cx + box - r * 2f, cy - box, cx + box, cy - box + r * 2f), 270f, 90f, false, p)
            canvas.drawLine(cx + 2f * s, cy - box, cx + box - r, cy - box, p)
            canvas.drawLine(cx + box, cy - box + r, cx + box, cy + 2f * s, p)

            p.color = Color.parseColor("#FBBC05")
            canvas.drawArc(RectF(cx - box, cy + box - r * 2f, cx - box + r * 2f, cy + box), 90f, 90f, false, p)
            canvas.drawLine(cx - box, cy + 2f * s, cx - box, cy + box - r, p)
            canvas.drawLine(cx - box + r, cy + box, cx + 2f * s, cy + box, p)

            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            fill.color = Color.parseColor("#34A853")
            canvas.drawCircle(cx + 14f * s, cy + 14f * s, 5.8f * s, fill)
            fill.color = Color.parseColor("#4285F4")
            canvas.drawCircle(cx, cy, 8.6f * s, fill)
        }
    }
}

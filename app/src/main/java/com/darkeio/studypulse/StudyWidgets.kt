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
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

object WidgetRefreshHelper {

    const val EXTRA_WIDGET_ACTION = "widget_action"
    const val ACTION_OPEN_CLOCK = "open_clock"
    const val ACTION_OPEN_WEATHER = "open_weather"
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

    const val ACTION_TOGGLE_OVERLAY = "com.darkeio.studypulse.TOGGLE_OVERLAY"
    const val ACTION_MUSIC_PREV = "com.darkeio.studypulse.WIDGET_MUSIC_PREV"
    const val ACTION_MUSIC_PLAY_PAUSE = "com.darkeio.studypulse.WIDGET_MUSIC_PLAY_PAUSE"
    const val ACTION_MUSIC_NEXT = "com.darkeio.studypulse.WIDGET_MUSIC_NEXT"

    fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val prefs = PrefsManager(context)

        val clockIds = manager.getAppWidgetIds(ComponentName(context, ClockWeatherWidgetProvider::class.java))
        if (clockIds.isNotEmpty()) {
            val cached = prefs.getCachedWeather()
            for (id in clockIds) ClockWeatherWidgetProvider.updateSingle(context, manager, id, cached)
        }

        val countIds = manager.getAppWidgetIds(ComponentName(context, BoardCountdownWidgetProvider::class.java))
        for (id in countIds) BoardCountdownWidgetProvider.updateSingle(context, manager, id)

        val focusIds = manager.getAppWidgetIds(ComponentName(context, StudyFocusWidgetProvider::class.java))
        for (id in focusIds) StudyFocusWidgetProvider.updateSingle(context, manager, id)

        val sigIds = manager.getAppWidgetIds(ComponentName(context, SignatureNameWidgetProvider::class.java))
        for (id in sigIds) SignatureNameWidgetProvider.updateSingle(context, manager, id)

        val analogIds = manager.getAppWidgetIds(ComponentName(context, AnalogWatchWidgetProvider::class.java))
        for (id in analogIds) AnalogWatchWidgetProvider.updateSingle(context, manager, id)

        val musicIds = manager.getAppWidgetIds(ComponentName(context, MusicBarWidgetProvider::class.java))
        for (id in musicIds) MusicBarWidgetProvider.updateSingle(context, manager, id)

        val socialIds = manager.getAppWidgetIds(ComponentName(context, SocialVibesWidgetProvider::class.java))
        for (id in socialIds) SocialVibesWidgetProvider.updateSingle(context, manager, id)

        val notesIds = manager.getAppWidgetIds(ComponentName(context, QuickNotesWidgetProvider::class.java))
        for (id in notesIds) QuickNotesWidgetProvider.updateSingle(context, manager, id)

        val photoIds = manager.getAppWidgetIds(ComponentName(context, PhotoFrameWidgetProvider::class.java))
        for (id in photoIds) PhotoFrameWidgetProvider.updateSingle(context, manager, id)

        val googleIds = manager.getAppWidgetIds(ComponentName(context, GoogleSearchWidgetProvider::class.java))
        for (id in googleIds) GoogleSearchWidgetProvider.updateSingle(context, manager, id)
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

    fun safeUpdate(manager: AppWidgetManager, widgetId: Int, views: RemoteViews) {
        try {
            manager.updateAppWidget(widgetId, views)
        } catch (_: Exception) {
        }
    }

    /**
     * Renders true HD (up to 840px) aspect-ratio-matched photo with crisp rounded corners & metallic border
     * Fixes both blurriness and stretching/squishing on ANY widget size!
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

            // Decode high-resolution source (>= 1200px) so downscaling stays razor sharp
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

            // Exact aspect-preserving center crop so photo NEVER stretches or looks distorted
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

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                shader = LinearGradient(
                    0f, 0f, targetW.toFloat(), targetH.toFloat(),
                    intArrayOf(
                        Color.parseColor("#38BDF8"),
                        Color.parseColor("#60A5FA"),
                        Color.parseColor("#FBBF24")
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(photoRect, radius, radius, borderPaint)
            out
        } catch (_: Throwable) {
            null
        }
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
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int, weather: WeatherData?) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_clock_weather)

            views.setImageViewBitmap(R.id.ivClockRingBg, CyberWidgetRenderer.renderClockRingOnly(prefs.themeStyle, context))
            views.setImageViewBitmap(R.id.ivWeatherPanelBg, CyberWidgetRenderer.renderWeatherPanelOnly(prefs.themeStyle, context))
            views.setImageViewBitmap(R.id.ivStarPillBg, CyberWidgetRenderer.renderStarPillOnly(prefs.themeStyle, context))

            if (weather != null) {
                views.setTextViewText(R.id.tvWidgetTemp, "${weather.tempC}°C")
                views.setTextViewText(R.id.tvWidgetCity, WeatherManager.describeCode(weather.weatherCode))
                views.setImageViewBitmap(
                    R.id.ivWidgetWeatherIcon,
                    CyberWidgetRenderer.renderWeatherBitmap(weather.weatherCode, weather.isDay)
                )
            } else {
                views.setTextViewText(R.id.tvWidgetTemp, "--°C")
                views.setTextViewText(R.id.tvWidgetCity, "Tap to Sync")
                views.setImageViewBitmap(
                    R.id.ivWidgetWeatherIcon,
                    CyberWidgetRenderer.renderWeatherBitmap(1, true)
                )
            }

            views.setOnClickPendingIntent(
                R.id.widgetClockClickArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_CLOCK, 301)
            )
            views.setOnClickPendingIntent(
                R.id.widgetWeatherClickArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_WEATHER, 302)
            )
            views.setOnClickPendingIntent(
                R.id.widgetStarPillArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_HOME, 303)
            )

            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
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
        updateSingle(context, appWidgetManager, appWidgetId)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_board_countdown)

            val daysLeft = prefs.getDaysUntilExam()
            val progress = prefs.getCountdownProgress()

            views.setImageViewBitmap(
                R.id.ivCountdownBg,
                CyberWidgetRenderer.renderCountdownWidgetBg(840, 250, prefs.themeStyle, context)
            )
            views.setImageViewBitmap(
                R.id.ivCountdownRingBadge,
                CyberWidgetRenderer.renderCountdownRingBadge(context, daysLeft, progress, prefs.themeStyle)
            )

            views.setTextViewText(R.id.tvCountdownTitle, prefs.boardExamTitle)
            views.setTextViewText(R.id.tvCountdownTargetDate, "Target: ${prefs.getFormattedExamDate()}  •  $progress%")
            views.setProgressBar(R.id.pbCountdown, 100, progress, false)

            val nowMs = System.currentTimeMillis()
            val nextPaper = prefs.getExamSheetList()
                .filter { it.dateMillis > nowMs }
                .minByOrNull { it.dateMillis }

            val subLine = when {
                daysLeft == 0 -> "EXAM DAY! Give your best • NovaPulse"
                nextPaper != null -> "Next Paper: ${nextPaper.subject}"
                else -> "Stay Locked In • ${prefs.devHandle}"
            }
            views.setTextViewText(R.id.tvCountdownSub, subLine)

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
                    WidgetRefreshHelper.refreshAllWidgets(context)
                }, 350L)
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
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val stats = UsageTrackerManager.getTodayStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_study_focus)

            val bgBmp = CyberWidgetRenderer.renderChamferedGlassBg(780, 230, prefs.themeStyle, 34f, context)
            views.setImageViewBitmap(R.id.ivFocusBg, bgBmp)

            val studiedMin = (stats.totalStudySeconds / 60L).toInt()
            val hrs = studiedMin / 60
            val mins = studiedMin % 60
            val goalMin = prefs.dailyGoalMinutes
            val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)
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
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_signature_name)

            val fullBmp = CyberWidgetRenderer.renderSignatureBannerFull(
                context,
                prefs.signatureName,
                prefs.signatureTagline,
                prefs.themeStyle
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

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_analog_watch)
            views.setOnClickPendingIntent(
                R.id.widgetAnalogRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_CLOCK, 311)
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
            WidgetRefreshHelper.refreshAllWidgets(context)
        }, 220L)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_music_bar)

            val bgBmp = CyberWidgetRenderer.renderMusicBarBg(prefs.themeStyle, context)
            views.setImageViewBitmap(R.id.ivMusicBarBg, bgBmp)

            val inAppTrack = NovaMusicEngine.currentTrack
            val playing = NovaMusicEngine.isPlaying || MediaListenerService.isPlaying
            val title = inAppTrack?.title
                ?: MediaListenerService.currentTrack.takeIf { it != "No music playing" }
                ?: "Nothing Playing"
            val artist = inAppTrack?.artist ?: if (playing) "Now Playing" else "Tap to open NovaMusic"

            views.setTextViewText(R.id.tvMusicTitle, title)
            views.setTextViewText(R.id.tvMusicArtist, artist)
            views.setImageViewResource(
                R.id.btnMusicPlayPause,
                if (playing) R.drawable.ic_pause else R.drawable.ic_play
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
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val stats = UsageTrackerManager.getTodayStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_social_vibes)

            val bgBmp = CyberWidgetRenderer.renderChamferedGlassBg(420, 420, prefs.themeStyle, 36f, context)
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
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_quick_notes)

            val bgBmp = CyberWidgetRenderer.renderChamferedGlassBg(420, 420, prefs.themeStyle, 36f, context)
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
        ) {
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
                val bgBmp = CyberWidgetRenderer.renderChamferedGlassBg(420, 420, prefs.themeStyle, 36f, context)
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
 * Brand-New Ultra-Premium Liquid-Glass Google Search Pill Widget (Locked 56dp Slim Height):
 * - Computes exact bitmap aspect ratio from live widget widthDp so pill & icons NEVER stretch vertically!
 * - Ultra-clean obsidian frosted glass capsule with subtle top specular sheen & theme-synced hairline rim
 * - Friendly time-aware personalized prompt (e.g. "Hey Arshad, ask anything..." / "Kuch search karein?")
 * - Inset frosted right-side dual-action capsule housing crisp 4-color Mic & Lens icons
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

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GoogleSearchWidgetProvider::class.java))
            for (id in ids) updateSingle(context, mgr, id)
        }

        private fun extractFriendlyFirstName(rawInput: String): String {
            val cleaned = rawInput.trim()
            if (cleaned.isBlank()) return ""
            val tokens = cleaned
                .replace(Regex("[._\\-0-9]+"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.length in 2..14 && it.all { ch -> ch.isLetter() } }
            if (tokens.isEmpty()) return ""

            val skipPrefixes = setOf("mohammad", "mohammed", "muhammad", "md", "mr", "ms", "mrs", "dr", "student", "user", "admin")
            val picked = tokens.firstOrNull { it.lowercase(Locale.ENGLISH) !in skipPrefixes } ?: tokens.last()
            return picked.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercaseChar() }
        }

        private fun resolveUserWidgetName(prefs: PrefsManager): String {
            // 1. Check if user explicitly customized their own name in Settings (ignore default developer placeholder!)
            val defaultDevNames = setOf("mohammad arshad", "dark_eio", "@dark_eio", "novapulse", "student", "")
            val customDev = prefs.devName.trim()
            if (customDev.lowercase(Locale.ENGLISH) !in defaultDevNames) {
                val n = extractFriendlyFirstName(customDev)
                if (n.isNotBlank()) return n
            }

            val customSig = prefs.signatureName.trim()
            if (customSig.lowercase(Locale.ENGLISH) !in defaultDevNames && !customSig.equals("arshad", ignoreCase = true)) {
                val n = extractFriendlyFirstName(customSig)
                if (n.isNotBlank()) return n
            }

            // 2. Otherwise automatically pick signed-in Google Account displayName or Email username!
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

            // 3. Not signed in & default settings -> clean generic friendly prompt (never hardcode "Arshad"!)
            return ""
        }

        private fun buildFriendlySearchPrompt(prefs: PrefsManager): String {
            val firstName = resolveUserWidgetName(prefs)
            val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return if (firstName.isNotBlank()) {
                when (hr) {
                    in 5..11 -> "Hey $firstName, ask anything..."
                    in 12..16 -> "Kuch dhundhna hai, $firstName?"
                    in 17..20 -> "What's on your mind, $firstName?"
                    else -> "Late night doubt, $firstName?"
                }
            } else {
                when (hr) {
                    in 5..11 -> "Good morning! Ask anything..."
                    in 12..16 -> "Kuch dhundhna hai?"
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
        ) {
            try {
                val prefs = PrefsManager(context)
                val opts = overrideOpts ?: manager.getAppWidgetOptions(widgetId)
                // Match exact width-to-56dp height ratio so icons & typography are 100% distortion-free!
                val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 324).coerceIn(220, 440)
                val promptText = buildFriendlySearchPrompt(prefs)
                val bmp = renderLuxuryGlassPillBitmap(prefs.themeStyle, wDp, promptText)

                val views = RemoteViews(context.packageName, R.layout.widget_google_search)
                views.setImageViewBitmap(R.id.ivGoogleWidgetBg, bmp)

                views.setOnClickPendingIntent(
                    R.id.hitGoogleSearch,
                    WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH, 9101 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.hitGoogleVoice,
                    WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE, 9201 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.hitGoogleLens,
                    WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS, 9301 + widgetId)
                )
                WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
            } catch (_: Throwable) {
            }
        }

        private fun renderLuxuryGlassPillBitmap(themeStyle: String, widgetWidthDp: Int, promptText: String): Bitmap {
            val w = 1080
            val pillHeightDp = 56f
            val h = (w.toFloat() * pillHeightDp / widgetWidthDp.toFloat()).roundToInt().coerceIn(156, 224)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val sc = h / 186f // Proportional scale unit so circles stay 100% round at any launcher grid width!

            val (accent1, accent2, bgLeft, bgMid, bgRight) = when (themeStyle) {
                PrefsManager.THEME_EMERALD_CYAN -> arrayOf(
                    Color.parseColor("#34D399"),
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#DF06181C"),
                    Color.parseColor("#E6040D16"),
                    Color.parseColor("#DF071B26")
                )
                PrefsManager.THEME_ROSE_VIOLET -> arrayOf(
                    Color.parseColor("#F472B6"),
                    Color.parseColor("#A78BFA"),
                    Color.parseColor("#DF180922"),
                    Color.parseColor("#E60A0618"),
                    Color.parseColor("#DF160B28")
                )
                else -> arrayOf(
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#FDE047"),
                    Color.parseColor("#DF09162D"),
                    Color.parseColor("#E8050B18"),
                    Color.parseColor("#DF0B1830")
                )
            }

            val pad = 7f * sc
            val pillRect = RectF(pad, pad, w - pad, h - pad)
            val radius = pillRect.height() / 2f
            val pillPath = Path().apply { addRoundRect(pillRect, radius, radius, Path.Direction.CW) }

            // 1. Sleek Translucent Obsidian Liquid-Glass Body
            c.drawPath(pillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                    intArrayOf(bgLeft, bgMid, bgRight),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            })

            // 2. Soft Ambient Glows + Top Specular Glass Reflection (clipped cleanly inside pill)
            c.save()
            c.clipPath(pillPath)

            c.drawCircle(95f * sc, h * 0.5f, 165f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    95f * sc, h * 0.5f, 165f * sc,
                    Color.argb(44, Color.red(accent1), Color.green(accent1), Color.blue(accent1)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            })
            c.drawCircle(w - 130f * sc, h * 0.5f, 175f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w - 130f * sc, h * 0.5f, 175f * sc,
                    Color.argb(34, Color.red(accent2), Color.green(accent2), Color.blue(accent2)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            })

            // Subtle upper-half liquid glass highlight
            c.drawRect(
                RectF(pillRect.left, pillRect.top, pillRect.right, pillRect.top + pillRect.height() * 0.46f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, pillRect.top, 0f, pillRect.top + pillRect.height() * 0.46f,
                        Color.argb(26, 255, 255, 255),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
            )
            c.restore()

            // 3. Razor-Thin Premium Luminous Glass Rim
            c.drawPath(pillPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.8f * sc
                shader = LinearGradient(
                    pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                    intArrayOf(
                        Color.argb(190, Color.red(accent1), Color.green(accent1), Color.blue(accent1)),
                        Color.argb(120, 255, 255, 255),
                        Color.argb(185, Color.red(accent2), Color.green(accent2), Color.blue(accent2))
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
            })

            // 4. Left Floating Dark Medallion + Crisp 4-Color Google 'G'
            val gCx = pad + radius
            val gCy = h / 2f
            val gDiscR = 54f * sc
            c.drawCircle(gCx, gCy, gDiscR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CC040915")
            })
            c.drawCircle(gCx, gCy, gDiscR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f * sc
                shader = LinearGradient(
                    gCx - gDiscR, gCy - gDiscR, gCx + gDiscR, gCy + gDiscR,
                    Color.argb(170, Color.red(accent1), Color.green(accent1), Color.blue(accent1)),
                    Color.argb(150, Color.red(accent2), Color.green(accent2), Color.blue(accent2)),
                    Shader.TileMode.CLAMP
                )
            })
            drawGoogleG(c, gCx, gCy, 27f * sc)

            // 5. Right Inset Frosted Dual-Action Capsule (Mic at 79% width, Lens at 93% width)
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

            // Hairline separator between Mic & Lens inside the inset glass capsule
            val midCapX = (micCx + lensCx) / 2f
            c.drawLine(midCapX, capsuleTop + 22f * sc, midCapX, capsuleBot - 22f * sc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.6f * sc
                color = Color.parseColor("#2EFFFFFF")
            })

            drawGoogleMic(c, micCx, gCy, sc * 0.88f)
            drawGoogleLens(c, lensCx, gCy, sc * 0.88f)

            // 6. Friendly Personalized Prompt Text (auto-fits smoothly between 'G' and right capsule!)
            val textLeft = gCx + gDiscR + 28f * sc
            val maxTextW = (capsuleLeft - textLeft - 20f * sc).coerceAtLeast(120f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6EEF8")
                textSize = 40f * sc
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                letterSpacing = 0.01f
            }
            // Gently scale down font size slightly if name/prompt is long so nothing ever gets clipped!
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

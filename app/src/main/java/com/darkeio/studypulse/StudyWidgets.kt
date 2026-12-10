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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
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
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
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

class GoogleSearchWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BootReceiver.ACTION_REFRESH_WIDGETS) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GoogleSearchWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, mgr, ids)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_google_search)

            val bgBmp = CyberWidgetRenderer.renderChamferedGlassBg(780, 150, prefs.themeStyle, 28f, context)
            views.setImageViewBitmap(R.id.ivGoogleBg, bgBmp)

            views.setOnClickPendingIntent(
                R.id.btnGoogleTextSearch,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_SEARCH, 320)
            )
            views.setOnClickPendingIntent(
                R.id.btnGoogleVoice,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_VOICE, 321)
            )
            views.setOnClickPendingIntent(
                R.id.btnGoogleLens,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_GOOGLE_LENS, 322)
            )
            WidgetRefreshHelper.safeUpdate(manager, widgetId, views)
        }
    }
}

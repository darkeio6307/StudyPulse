package com.darkeio.studypulse

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

object WidgetRefreshHelper {

    const val EXTRA_WIDGET_ACTION = "widget_action"
    const val ACTION_OPEN_CLOCK = "open_clock"
    const val ACTION_OPEN_WEATHER = "open_weather"
    const val ACTION_OPEN_STUDY_HUB = "open_study_hub"
    const val ACTION_OPEN_HOME = "open_home"
    const val ACTION_TOGGLE_OVERLAY = "com.darkeio.studypulse.TOGGLE_OVERLAY"

    fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)

        val clockIds = manager.getAppWidgetIds(
            ComponentName(context, ClockWeatherWidgetProvider::class.java)
        )
        if (clockIds.isNotEmpty()) {
            val prefs = PrefsManager(context)
            val cached = prefs.getCachedWeather()
            for (id in clockIds) {
                ClockWeatherWidgetProvider.updateSingle(context, manager, id, cached)
            }
        }

        val countIds = manager.getAppWidgetIds(
            ComponentName(context, BoardCountdownWidgetProvider::class.java)
        )
        for (id in countIds) {
            BoardCountdownWidgetProvider.updateSingle(context, manager, id)
        }

        val focusIds = manager.getAppWidgetIds(
            ComponentName(context, StudyFocusWidgetProvider::class.java)
        )
        for (id in focusIds) {
            StudyFocusWidgetProvider.updateSingle(context, manager, id)
        }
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

    fun renderWeatherBitmap(code: Int, isDay: Boolean): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val u = size / 100f

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FACC15")
            style = Paint.Style.FILL
        }
        val moonCutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1626")
            style = Paint.Style.FILL
        }
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val cloudShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.FILL
        }
        val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 5f * u
        }

        val isClear = code == 0
        val isRain = code in 51..99

        if (isDay) {
            val sx = if (isClear) 50f * u else 60f * u
            val sy = if (isClear) 50f * u else 34f * u
            val sr = if (isClear) 28f * u else 20f * u
            canvas.drawCircle(sx, sy, sr, sunPaint)
        } else {
            val mx = if (isClear) 50f * u else 60f * u
            val my = if (isClear) 50f * u else 34f * u
            val mr = if (isClear) 26f * u else 20f * u
            canvas.drawCircle(mx, my, mr, sunPaint)
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.28f, mr * 0.78f, moonCutPaint)
        }

        if (!isClear) {
            val cy = if (isRain) 56f * u else 64f * u
            canvas.drawCircle(36f * u, cy - 8f * u, 18f * u, cloudShadow)
            canvas.drawCircle(54f * u, cy - 13f * u, 21f * u, cloudPaint)
            canvas.drawCircle(36f * u, cy - 10f * u, 17f * u, cloudPaint)
            canvas.drawCircle(68f * u, cy - 4f * u, 14f * u, cloudPaint)
            val base = RectF(20f * u, cy - 4f * u, 80f * u, cy + 16f * u)
            canvas.drawRoundRect(base, 12f * u, 12f * u, cloudPaint)
        }

        if (isRain) {
            val topY = 76f * u
            val botY = 92f * u
            canvas.drawLine(34f * u, topY, 29f * u, botY, rainPaint)
            canvas.drawLine(50f * u, topY, 45f * u, botY, rainPaint)
            canvas.drawLine(66f * u, topY, 61f * u, botY, rainPaint)
        }

        return bmp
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
        for (id in appWidgetIds) {
            updateSingle(context, appWidgetManager, id, cached)
        }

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
                for (id in appWidgetIds) {
                    updateSingle(context, appWidgetManager, id, fresh)
                }
            }
            finishSafe()
        }
    }

    companion object {
        fun updateSingle(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            weather: WeatherData?
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_clock_weather)

            if (weather != null) {
                views.setTextViewText(R.id.tvWidgetTemp, "${weather.tempC}°C")
                views.setTextViewText(R.id.tvWidgetCity, weather.cityName)
                val bmp = WidgetRefreshHelper.renderWeatherBitmap(weather.weatherCode, weather.isDay)
                views.setImageViewBitmap(R.id.ivWidgetWeatherIcon, bmp)
            } else {
                views.setTextViewText(R.id.tvWidgetTemp, "--°C")
                views.setTextViewText(R.id.tvWidgetCity, "Tap for Weather")
                val bmp = WidgetRefreshHelper.renderWeatherBitmap(1, true)
                views.setImageViewBitmap(R.id.ivWidgetWeatherIcon, bmp)
            }

            // Clock side opens Phone Clock app; Weather side opens Detailed Weather Card
            views.setOnClickPendingIntent(
                R.id.widgetClockClickArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_CLOCK, 301)
            )
            views.setOnClickPendingIntent(
                R.id.widgetWeatherClickArea,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_WEATHER, 302)
            )

            manager.updateAppWidget(widgetId, views)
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

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateSingle(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_board_countdown)

            val daysLeft = prefs.getDaysUntilExam()
            val progress = prefs.getCountdownProgress()

            views.setTextViewText(R.id.tvCountdownTitle, prefs.boardExamTitle)
            views.setTextViewText(R.id.tvCountdownTargetDate, "Target: ${prefs.getFormattedExamDate()}")
            views.setTextViewText(R.id.tvCountdownDays, daysLeft.toString())
            views.setTextViewText(R.id.tvCountdownUnit, if (daysLeft == 1) "DAY" else "DAYS")
            views.setProgressBar(R.id.pbCountdown, 100, progress, false)
            views.setTextViewText(
                R.id.tvCountdownSub,
                if (daysLeft == 0) "All the best for your exam! • ${prefs.devHandle}"
                else "Stay locked in • ${prefs.devHandle}"
            )

            views.setOnClickPendingIntent(
                R.id.widgetCountdownRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_STUDY_HUB, 303)
            )

            manager.updateAppWidget(widgetId, views)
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
                    val openMain = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    context.startActivity(openMain)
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
        for (id in appWidgetIds) {
            updateSingle(context, appWidgetManager, id)
        }
    }

    companion object {
        fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = PrefsManager(context)
            val views = RemoteViews(context.packageName, R.layout.widget_study_focus)

            val studiedSec = prefs.getTodayStudySeconds()
            val studiedMin = (studiedSec / 60L).toInt()
            val hrs = studiedMin / 60
            val mins = studiedMin % 60
            val goalMin = prefs.dailyGoalMinutes
            val goalHrs = goalMin / 60
            val pct = ((studiedMin * 100f) / goalMin.coerceAtLeast(1)).toInt().coerceIn(0, 100)

            val running = OverlayService.isRunning

            views.setTextViewText(R.id.tvWidgetStudyTime, "${hrs}h ${String.format("%02d", mins)}m / ${goalHrs}h")
            views.setProgressBar(R.id.pbFocusGoal, 100, pct, false)
            views.setTextViewText(R.id.btnWidgetTogglePill, if (running) "STOP PILL" else "START PILL")
            views.setTextViewText(
                R.id.tvWidgetPillStatus,
                if (running) "Floating Pill: ACTIVE • $pct% daily goal"
                else "Floating Pill: OFF • $pct% daily goal"
            )

            views.setOnClickPendingIntent(
                R.id.widgetFocusRoot,
                WidgetRefreshHelper.buildMainPendingIntent(context, WidgetRefreshHelper.ACTION_OPEN_HOME, 304)
            )

            val toggleIntent = Intent(context, StudyFocusWidgetProvider::class.java).apply {
                action = WidgetRefreshHelper.ACTION_TOGGLE_OVERLAY
            }
            val togglePi = PendingIntent.getBroadcast(
                context,
                305,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetTogglePill, togglePi)

            manager.updateAppWidget(widgetId, views)
        }
    }
}

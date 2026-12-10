package com.darkeio.studypulse

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExamAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            ExamAlertService.ACTION_TRIGGER_EXAM_ALERT -> {
                val id = intent.getIntExtra(ExamAlertService.EXTRA_EXAM_ID, 901)
                val subject = intent.getStringExtra(ExamAlertService.EXTRA_EXAM_SUBJECT) ?: "Upcoming Exam"
                val targetMs = intent.getLongExtra(ExamAlertService.EXTRA_EXAM_TARGET_MS, System.currentTimeMillis() + 3600_000L)
                ExamAlertService.startLiveAlert(context, id, subject, targetMs, "")
            }
            ExamAlertService.ACTION_DISMISS_ALERT -> {
                val id = intent.getIntExtra(ExamAlertService.EXTRA_EXAM_ID, 901)
                ExamAlertService.dismissAlert(context, id)
            }
            ExamAlertService.ACTION_RESYNC_SWIPED -> {
                val id = intent.getIntExtra(ExamAlertService.EXTRA_EXAM_ID, 901)
                val subject = intent.getStringExtra(ExamAlertService.EXTRA_EXAM_SUBJECT) ?: "Upcoming Exam"
                val targetMs = intent.getLongExtra(ExamAlertService.EXTRA_EXAM_TARGET_MS, 0L)
                if (targetMs > System.currentTimeMillis() && !ExamAlertService.isExplicitlyDismissed(context, id)) {
                    ExamAlertService.startLiveAlert(context, id, subject, targetMs, "")
                }
            }
        }
    }
}

class ExamAlertService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeId = 901
    private var activeSubject = "Upcoming Exam"
    private var activeTargetMs = 0L

    private val progressTicker = object : Runnable {
        override fun run() {
            val remaining = activeTargetMs - System.currentTimeMillis()
            if (remaining <= 0L) {
                postFinalExamTimeReachedNotification()
                stopCleanly()
                return
            }
            postStickyCountdownNotification()
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS_ALERT -> {
                val id = intent.getIntExtra(EXTRA_EXAM_ID, activeId)
                markDismissed(this, id, true)
                cancelNotif(id)
                stopCleanly()
                return START_NOT_STICKY
            }
            else -> {
                activeId = intent?.getIntExtra(EXTRA_EXAM_ID, 901) ?: 901
                activeSubject = intent?.getStringExtra(EXTRA_EXAM_SUBJECT) ?: "Upcoming Exam"
                activeTargetMs = intent?.getLongExtra(
                    EXTRA_EXAM_TARGET_MS,
                    System.currentTimeMillis() + 24L * 60L * 60L * 1000L
                ) ?: (System.currentTimeMillis() + 24L * 60L * 60L * 1000L)

                markDismissed(this, activeId, false)
                postStickyCountdownNotification()
                handler.removeCallbacks(progressTicker)
                handler.postDelayed(progressTicker, 60_000L)
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun toBoldUnicode(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            when (ch) {
                in 'A'..'Z' -> sb.append(Character.toChars(0x1D5D4 + (ch - 'A')))
                in 'a'..'z' -> sb.append(Character.toChars(0x1D5EE + (ch - 'a')))
                in '0'..'9' -> sb.append(Character.toChars(0x1D7EC + (ch - '0')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun loadAppLogoBitmap(): Bitmap? {
        return try {
            val d = ContextCompat.getDrawable(this, R.drawable.ic_app_logo)
            if (d != null) {
                val sz = 160
                val out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                d.setBounds(0, 0, sz, sz)
                d.draw(c)
                out
            } else {
                BitmapFactory.decodeResource(resources, R.drawable.ic_app_logo)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun renderNeonLogoLargeIcon(): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = 84f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy - 20f, r * 1.2f,
                intArrayOf(Color.parseColor("#0D274D"), Color.parseColor("#030917")),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r, bgPaint)

        val logo = loadAppLogoBitmap()
        if (logo != null) {
            val inset = 24f
            val dst = RectF(cx - r + inset, cy - r + inset, cx + r - inset, cy + r - inset)
            c.save()
            c.clipPath(Path().apply { addCircle(cx, cy, r - 8f, Path.Direction.CW) })
            c.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()
            logo.recycle()
        }

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"), Color.parseColor("#F59E0B")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r - 4f, ringPaint)
        return bmp
    }

    private fun renderExamCountdownBanner(
        subject: String,
        dateStr: String,
        hrs: Long,
        mins: Long,
        progressPct: Int
    ): Bitmap {
        val w = 960
        val h = 340
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val rect = RectF(10f, 10f, w - 10f, h - 10f)
        val radius = 34f
        val cardPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0A1D3D"), Color.parseColor("#040C1E"), Color.parseColor("#141222")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(cardPath, bgPaint)

        c.save()
        c.clipPath(cardPath)

        c.drawCircle(130f, 60f, 240f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(130f, 60f, 240f, Color.parseColor("#4438BDF8"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(w - 110f, h - 40f, 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w - 110f, h - 40f, 260f, Color.parseColor("#3AFBBF24"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 34f, 0f, h - 34f, Color.parseColor("#38BDF8"), Color.parseColor("#FBBF24"), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(28f, 36f, 38f, h - 36f), 6f, 6f, accentPaint)

        val logo = loadAppLogoBitmap()
        val logoBox = RectF(58f, 36f, 118f, 96f)
        if (logo != null) {
            c.save()
            c.clipPath(Path().apply { addCircle(logoBox.centerX(), logoBox.centerY(), 30f, Path.Direction.CW) })
            c.drawBitmap(logo, null, logoBox, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()
            logo.recycle()
        }
        c.drawCircle(logoBox.centerX(), logoBox.centerY(), 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#7DD3FC")
        })

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7DD3FC")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        c.drawText("NOVAPULSE", 134f, 64f, brandPaint)
        c.drawText("24H LIVE EXAM COUNTDOWN", 134f, 91f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        val badgeRect = RectF(w - 252f, 40f, w - 38f, 88f)
        c.drawRoundRect(badgeRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38FBBF24")
        })
        c.drawRoundRect(badgeRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#FDE047")
        })
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE047")
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText("● EXAM ALERT", badgeRect.centerX(), badgeRect.centerY() + 7f, badgeTextPaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val ellipsizedSub = TextUtils.ellipsize(subject, subPaint, 570f, TextUtils.TruncateAt.END).toString()
        c.drawText(ellipsizedSub, 58f, 174f, subPaint)

        c.drawText(dateStr, 58f, 218f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        })

        val timerText = String.format(Locale.ENGLISH, "%02dh %02dm", hrs, mins)
        val timerRect = RectF(w - 270f, 128f, w - 38f, 232f)
        c.drawRoundRect(timerRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC07152C")
        })
        c.drawRoundRect(timerRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            shader = LinearGradient(timerRect.left, timerRect.top, timerRect.right, timerRect.bottom, Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"), Shader.TileMode.CLAMP)
        })
        c.drawText(timerText, timerRect.centerX(), timerRect.top + 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 38f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            shader = LinearGradient(0f, timerRect.top + 14f, 0f, timerRect.top + 60f, Color.WHITE, Color.parseColor("#FDE047"), Shader.TileMode.CLAMP)
        })
        c.drawText("REMAINING", timerRect.centerX(), timerRect.bottom - 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7DD3FC")
            textSize = 16f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        })

        val barLeft = 58f
        val barRight = w - 38f
        val barTop = 266f
        val barBot = 286f
        c.drawRoundRect(RectF(barLeft, barTop, barRight, barBot), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A64748B")
        })
        val fillRight = barLeft + ((barRight - barLeft) * (progressPct.coerceIn(5, 100) / 100f))
        c.drawRoundRect(RectF(barLeft, barTop, fillRight, barBot), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(barLeft, 0f, barRight, 0f, Color.parseColor("#38BDF8"), Color.parseColor("#FDE047"), Shader.TileMode.CLAMP)
        })

        c.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#38BDF8"), Color.parseColor("#FBBF24"), Shader.TileMode.CLAMP)
        }
        c.drawPath(cardPath, borderPaint)
        return bmp
    }

    private fun postStickyCountdownNotification() {
        try {
            val now = System.currentTimeMillis()
            val remainingMs = (activeTargetMs - now).coerceAtLeast(1000L)
            val total24h = 24L * 60L * 60L * 1000L
            val elapsedPct = (((total24h - remainingMs.coerceAtMost(total24h)) * 100L) / total24h).toInt().coerceIn(4, 100)

            val hrs = remainingMs / 3_600_000L
            val mins = (remainingMs % 3_600_000L) / 60_000L
            val dateStr = SimpleDateFormat("EEE, d MMM • h:mm a", Locale.ENGLISH).format(Date(activeTargetMs))
            val timerStr = String.format(Locale.ENGLISH, "%02dh %02dm left", hrs, mins)

            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WidgetRefreshHelper.EXTRA_WIDGET_ACTION, WidgetRefreshHelper.ACTION_OPEN_HOME)
            }
            val openPi = PendingIntent.getActivity(
                this,
                activeId + 2000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val dismissIntent = Intent(this, ExamAlertService::class.java).apply {
                action = ACTION_DISMISS_ALERT
                putExtra(EXTRA_EXAM_ID, activeId)
            }
            val dismissPi = PendingIntent.getService(
                this,
                activeId + 3000,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val swipeGuardIntent = Intent(this, ExamAlertReceiver::class.java).apply {
                action = ACTION_RESYNC_SWIPED
                putExtra(EXTRA_EXAM_ID, activeId)
                putExtra(EXTRA_EXAM_SUBJECT, activeSubject)
                putExtra(EXTRA_EXAM_TARGET_MS, activeTargetMs)
            }
            val deletePi = PendingIntent.getBroadcast(
                this,
                activeId + 4000,
                swipeGuardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val logoIcon = renderNeonLogoLargeIcon()
            val bannerBmp = renderExamCountdownBanner(activeSubject, dateStr, hrs, mins, elapsedPct)

            val boldTitle = toBoldUnicode(activeSubject)
            val compactLine = "$dateStr  •  ⏱ $timerStr"

            val dismissAction = Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "✕ Dismiss",
                dismissPi
            ).build()

            val openAction = Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_clock),
                "Open NovaPulse",
                openPi
            ).build()

            val bigPicStyle = Notification.BigPictureStyle()
                .bigPicture(bannerBmp)
                .setBigContentTitle(boldTitle)
                .setSummaryText(compactLine)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                bigPicStyle.showBigPictureWhenCollapsed(false)
            }

            val builder = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setLargeIcon(logoIcon)
                .setColor(Color.parseColor("#38BDF8"))
                .setContentTitle(boldTitle)
                .setContentText(compactLine)
                .setSubText("● EXAM COUNTDOWN")
                .setStyle(bigPicStyle)
                .setWhen(activeTargetMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openPi)
                .setDeleteIntent(deletePi)
                .addAction(dismissAction)
                .addAction(openAction)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setChronometerCountDown(true)
            }

            val notif = builder.build()
            notif.flags = notif.flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(NOTIF_ID_BASE, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(NOTIF_ID_BASE, notif)
                }
            } catch (_: Throwable) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID_BASE, notif)
            }
        } catch (_: Throwable) {
        }
    }

    private fun postFinalExamTimeReachedNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val logoIcon = renderNeonLogoLargeIcon()
            val notif = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setLargeIcon(logoIcon)
                .setColor(Color.parseColor("#22C55E"))
                .setSubText("● EXAM TIME")
                .setContentTitle(toBoldUnicode("Exam Starting: $activeSubject"))
                .setContentText("All the best! Stay calm and give your best.")
                .setAutoCancel(true)
                .build()
            nm.notify(activeId + 500, notif)
        } catch (_: Throwable) {
        }
    }

    private fun cancelNotif(id: Int) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID_BASE)
            nm.cancel(id + 500)
        } catch (_: Throwable) {
        }
    }

    private fun stopCleanly() {
        handler.removeCallbacks(progressTicker)
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        try {
            stopSelf()
        } catch (_: Throwable) {
        }
    }

    private fun createNotificationChannel() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Exam 24H Live Countdown Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Branded live countdown cards 24 hours before exams"
                enableLights(true)
                lightColor = Color.parseColor("#38BDF8")
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(progressTicker)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "novapulse_exam_24h_live"
        const val NOTIF_ID_BASE = 9091

        const val ACTION_TRIGGER_EXAM_ALERT = "com.darkeio.studypulse.ACTION_TRIGGER_EXAM_ALERT"
        const val ACTION_DISMISS_ALERT = "com.darkeio.studypulse.ACTION_DISMISS_EXAM_ALERT"
        const val ACTION_RESYNC_SWIPED = "com.darkeio.studypulse.ACTION_RESYNC_SWIPED_ALERT"

        const val EXTRA_EXAM_ID = "extra_exam_id"
        const val EXTRA_EXAM_SUBJECT = "extra_exam_subject"
        const val EXTRA_EXAM_TARGET_MS = "extra_exam_target_ms"
        const val EXTRA_EXAM_NOTE = "extra_exam_note"

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences("novapulse_exam_alerts_state", Context.MODE_PRIVATE)

        fun markDismissed(context: Context, examId: Int, dismissed: Boolean) {
            prefs(context).edit().putBoolean("dismissed_$examId", dismissed).apply()
        }

        fun isExplicitlyDismissed(context: Context, examId: Int): Boolean {
            return prefs(context).getBoolean("dismissed_$examId", false)
        }

        fun startLiveAlert(
            context: Context,
            examId: Int,
            subject: String,
            targetMillis: Long,
            note: String = ""
        ) {
            val appCtx = context.applicationContext
            markDismissed(appCtx, examId, false)
            val intent = Intent(appCtx, ExamAlertService::class.java).apply {
                action = ACTION_TRIGGER_EXAM_ALERT
                putExtra(EXTRA_EXAM_ID, examId)
                putExtra(EXTRA_EXAM_SUBJECT, subject)
                putExtra(EXTRA_EXAM_TARGET_MS, targetMillis)
                putExtra(EXTRA_EXAM_NOTE, "")
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (_: Throwable) {
                try {
                    appCtx.startService(intent)
                } catch (_: Throwable) {
                }
            }
        }

        fun dismissAlert(context: Context, examId: Int) {
            val appCtx = context.applicationContext
            markDismissed(appCtx, examId, true)
            val intent = Intent(appCtx, ExamAlertService::class.java).apply {
                action = ACTION_DISMISS_ALERT
                putExtra(EXTRA_EXAM_ID, examId)
            }
            try {
                appCtx.startService(intent)
            } catch (_: Throwable) {
                try {
                    val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(NOTIF_ID_BASE)
                } catch (_: Throwable) {
                }
            }
        }
    }
}

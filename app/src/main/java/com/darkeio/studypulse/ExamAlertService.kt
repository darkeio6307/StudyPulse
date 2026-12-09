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
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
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
                val note = intent.getStringExtra(ExamAlertService.EXTRA_EXAM_NOTE) ?: ""
                ExamAlertService.startLiveAlert(context, id, subject, targetMs, note)
            }
            ExamAlertService.ACTION_DISMISS_ALERT -> {
                val id = intent.getIntExtra(ExamAlertService.EXTRA_EXAM_ID, 901)
                ExamAlertService.dismissAlert(context, id)
            }
            ExamAlertService.ACTION_RESYNC_SWIPED -> {
                val id = intent.getIntExtra(ExamAlertService.EXTRA_EXAM_ID, 901)
                val subject = intent.getStringExtra(ExamAlertService.EXTRA_EXAM_SUBJECT) ?: "Upcoming Exam"
                val targetMs = intent.getLongExtra(ExamAlertService.EXTRA_EXAM_TARGET_MS, 0L)
                val note = intent.getStringExtra(ExamAlertService.EXTRA_EXAM_NOTE) ?: ""
                if (targetMs > System.currentTimeMillis() && !ExamAlertService.isExplicitlyDismissed(context, id)) {
                    ExamAlertService.startLiveAlert(context, id, subject, targetMs, note)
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
    private var activeNote = ""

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
                activeNote = intent?.getStringExtra(EXTRA_EXAM_NOTE) ?: ""

                markDismissed(this, activeId, false)
                postStickyCountdownNotification()
                handler.removeCallbacks(progressTicker)
                handler.postDelayed(progressTicker, 60_000L)
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun postStickyCountdownNotification() {
        try {
            val now = System.currentTimeMillis()
            val remainingMs = (activeTargetMs - now).coerceAtLeast(1000L)
            val total24h = 24L * 60L * 60L * 1000L
            val elapsedPct = (((total24h - remainingMs.coerceAtMost(total24h)) * 100L) / total24h).toInt().coerceIn(2, 100)

            val hrs = remainingMs / 3_600_000L
            val mins = (remainingMs % 3_600_000L) / 60_000L
            val timeStr = SimpleDateFormat("EEE, d MMM • h:mm a", Locale.ENGLISH).format(Date(activeTargetMs))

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

            // Explicit X Dismiss Action Button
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

            // Re-post automatically if accidentally swiped on Android 14/15 without tapping X
            val swipeGuardIntent = Intent(this, ExamAlertReceiver::class.java).apply {
                action = ACTION_RESYNC_SWIPED
                putExtra(EXTRA_EXAM_ID, activeId)
                putExtra(EXTRA_EXAM_SUBJECT, activeSubject)
                putExtra(EXTRA_EXAM_TARGET_MS, activeTargetMs)
                putExtra(EXTRA_EXAM_NOTE, activeNote)
            }
            val deletePi = PendingIntent.getBroadcast(
                this,
                activeId + 4000,
                swipeGuardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val bigText = buildString {
                append("Exam Time: ").append(timeStr)
                if (activeNote.isNotBlank()) {
                    append("\nNote: ").append(activeNote)
                }
                append("\nRemaining: ").append(hrs).append("h ").append(mins).append("m")
                append(" • Tap '✕ Dismiss' to close")
            }

            val dismissAction = Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "✕ Dismiss",
                dismissPi
            ).build()

            val openAction = Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_clock),
                "Study Hub",
                openPi
            ).build()

            val builder = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor("#38BDF8"))
                .setContentTitle("EXAM ALERT: $activeSubject")
                .setContentText("${hrs}h ${mins}m left • $timeStr")
                .setSubText("LIVE 24H COUNTDOWN")
                .setStyle(Notification.BigTextStyle().bigText(bigText))
                .setProgress(100, elapsedPct, false)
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
            val notif = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clock)
                .setColor(Color.parseColor("#22C55E"))
                .setContentTitle("Exam Starting Now: $activeSubject")
                .setContentText("All the best! Stay calm and crush your exam.")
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
                description = "Persistent live countdown notifications 24 hours before exams"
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
            note: String
        ) {
            val appCtx = context.applicationContext
            markDismissed(appCtx, examId, false)
            val intent = Intent(appCtx, ExamAlertService::class.java).apply {
                action = ACTION_TRIGGER_EXAM_ALERT
                putExtra(EXTRA_EXAM_ID, examId)
                putExtra(EXTRA_EXAM_SUBJECT, subject)
                putExtra(EXTRA_EXAM_TARGET_MS, targetMillis)
                putExtra(EXTRA_EXAM_NOTE, note)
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

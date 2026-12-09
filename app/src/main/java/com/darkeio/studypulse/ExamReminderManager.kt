package com.darkeio.studypulse

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object ExamReminderManager {

    private const val WINDOW_24H_MS = 24L * 60L * 60L * 1000L

    fun scheduleExamReminder(context: Context, item: ExamSheetItem) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        if (item.dateMillis <= now) return

        // Trigger exactly 24 hours before exam time
        val triggerAtMs = item.dateMillis - WINDOW_24H_MS

        if (triggerAtMs <= now) {
            // Already inside the 24-hour window -> launch sticky live countdown immediately!
            if (!ExamAlertService.isExplicitlyDismissed(appCtx, item.id)) {
                ExamAlertService.startLiveAlert(appCtx, item.id, item.subject, item.dateMillis, item.note)
            }
            return
        }

        try {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = buildTriggerPendingIntent(appCtx, item)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: Throwable) {
        }
    }

    fun cancelExamReminder(context: Context, examId: Int) {
        val appCtx = context.applicationContext
        try {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(appCtx, ExamAlertReceiver::class.java).apply {
                action = ExamAlertService.ACTION_TRIGGER_EXAM_ALERT
            }
            val pi = PendingIntent.getBroadcast(
                appCtx,
                examId + 1000,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        } catch (_: Throwable) {
        }
        ExamAlertService.dismissAlert(appCtx, examId)
    }

    fun rescheduleAll(context: Context) {
        val appCtx = context.applicationContext
        val prefs = PrefsManager(appCtx)
        val items = prefs.getExamSheetList()
        for (item in items) {
            scheduleExamReminder(appCtx, item)
        }
    }

    /**
     * Instant Test System so user can preview & test the sticky 24H Live Countdown notification anytime
     */
    fun triggerTest24hNotification(
        context: Context,
        subject: String = "Physics Paper 1 (Test Alert)",
        hoursFromNow: Long = 24L
    ) {
        val targetMs = System.currentTimeMillis() + (hoursFromNow * 60L * 60L * 1000L)
        ExamAlertService.startLiveAlert(
            context = context.applicationContext,
            examId = 7777,
            subject = subject,
            targetMillis = targetMs,
            note = "Live 24H Countdown Test • Room 12 • Admit Card Ready"
        )
    }

    private fun buildTriggerPendingIntent(context: Context, item: ExamSheetItem): PendingIntent {
        val intent = Intent(context, ExamAlertReceiver::class.java).apply {
            action = ExamAlertService.ACTION_TRIGGER_EXAM_ALERT
            putExtra(ExamAlertService.EXTRA_EXAM_ID, item.id)
            putExtra(ExamAlertService.EXTRA_EXAM_SUBJECT, item.subject)
            putExtra(ExamAlertService.EXTRA_EXAM_TARGET_MS, item.dateMillis)
            putExtra(ExamAlertService.EXTRA_EXAM_NOTE, item.note)
        }
        return PendingIntent.getBroadcast(
            context,
            item.id + 1000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

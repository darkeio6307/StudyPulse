package com.darkeio.studypulse

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class ExamReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra(ExamReminderManager.EXTRA_SUBJECT) ?: "Upcoming Exam"
        val timeText = intent.getStringExtra(ExamReminderManager.EXTRA_TIME_TEXT) ?: ""
        val note = intent.getStringExtra(ExamReminderManager.EXTRA_NOTE) ?: "Revise key points & stay calm!"
        val examId = intent.getIntExtra(ExamReminderManager.EXTRA_EXAM_ID, 700)

        val channelId = "novapulse_exam_alerts"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "NovaPulse Exam Date-Sheet Alerts",
            NotificationManager.IMPORTANCE_HIGH
        )
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            context,
            examId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = buildString {
            if (timeText.isNotBlank()) append("Time: $timeText")
            if (note.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(note)
            }
        }

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle("Exam Reminder: $subject")
            .setContentText(body.ifBlank { "All the best! Stay focused." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.ifBlank { "All the best! Stay focused." }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        nm.notify(examId, notif)
    }
}

object ExamReminderManager {

    const val EXTRA_EXAM_ID = "exam_id"
    const val EXTRA_SUBJECT = "exam_subject"
    const val EXTRA_TIME_TEXT = "exam_time_text"
    const val EXTRA_NOTE = "exam_note"

    fun scheduleExamReminder(context: Context, item: ExamSheetItem) {
        val triggerAt = item.dateMillis - (item.remindBeforeMinutes * 60_000L)
        if (triggerAt <= System.currentTimeMillis()) return

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ExamReminderReceiver::class.java).apply {
            putExtra(EXTRA_EXAM_ID, item.id)
            putExtra(EXTRA_SUBJECT, item.subject)
            putExtra(EXTRA_TIME_TEXT, item.timeText)
            putExtra(EXTRA_NOTE, item.note)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            item.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: Exception) {
        }
    }

    fun cancelExamReminder(context: Context, examId: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ExamReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            examId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            am.cancel(pi)
        } catch (_: Exception) {
        }
    }

    fun rescheduleAll(context: Context) {
        val list = PrefsManager(context).getExamSheetList()
        for (item in list) {
            scheduleExamReminder(context, item)
        }
    }
}

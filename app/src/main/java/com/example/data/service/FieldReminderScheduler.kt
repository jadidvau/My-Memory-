package com.example.data.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.FieldSession

object FieldReminderScheduler {
    const val CHANNEL_ID = "lfe_session_reminders"
    const val EXTRA_SESSION_ID = "extra_session_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_TIME = "extra_time"
    const val EXTRA_DAY = "extra_day"

    private const val LEAD_TIME_MS = 10L * 60L * 1000L // 10 minutes before session

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "LFE 201 Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Gentle reminders 10 minutes before field sessions"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Schedules an inexact gentle alarm 10 minutes before the session start time.
     * Avoids restricted exact-alarm permissions.
     * Returns true if scheduled for a future time, false if session time already passed.
     */
    fun scheduleReminder(context: Context, session: FieldSession): Boolean {
        ensureChannel(context)
        val triggerMs = LfeScheduleTemplate.sessionTimeMillis(session.dateIso, session.startMinuteOfDay) - LEAD_TIME_MS
        if (triggerMs <= System.currentTimeMillis()) {
            return false
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FieldReminderReceiver::class.java).apply {
            putExtra(EXTRA_SESSION_ID, session.id)
            putExtra(EXTRA_TITLE, session.title)
            putExtra(EXTRA_TIME, session.timeRangeLabel)
            putExtra(EXTRA_DAY, "Day ${session.dayNumber}")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            session.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
        return true
    }

    fun cancelReminder(context: Context, sessionId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FieldReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            sessionId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }
}

class FieldReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getStringExtra(FieldReminderScheduler.EXTRA_SESSION_ID) ?: return
        val title = intent.getStringExtra(FieldReminderScheduler.EXTRA_TITLE) ?: "LFE 201 Session"
        val time = intent.getStringExtra(FieldReminderScheduler.EXTRA_TIME).orEmpty()
        val day = intent.getStringExtra(FieldReminderScheduler.EXTRA_DAY).orEmpty()

        FieldReminderScheduler.ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            sessionId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, FieldReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$day • $title")
            .setContentText(if (time.isNotBlank()) "Starts in 10 min ($time)" else "Starting soon")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(sessionId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission revoked; ignore silently
        }
    }
}

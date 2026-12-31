package com.example.coaching

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DisciplineSettings
import java.util.Calendar

/**
 * Play-Policy compliant study discipline reminder scheduler.
 * Uses AlarmManager.setInexactRepeating (zero SCHEDULE_EXACT_ALARM requirement).
 */
object MentorReminderScheduler {
    const val CHANNEL_ID = "prof_neet_discipline_channel"
    const val EXTRA_KIND = "reminder_kind"

    private const val REQ_MORNING = 4101
    private const val REQ_REVISION = 4102
    private const val REQ_SUNDAY_MOCK = 4103

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily NEET Study Reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Morning target, evening spaced revision, and Sunday mock reminders."
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun applySettings(context: Context, settings: DisciplineSettings) {
        ensureChannel(context)
        if (settings.morningReminderEnabled) {
            scheduleDaily(context, REQ_MORNING, "morning", settings.morningHour, settings.morningMinute)
        } else {
            cancel(context, REQ_MORNING)
        }

        if (settings.revisionReminderEnabled) {
            scheduleDaily(context, REQ_REVISION, "revision", settings.revisionHour, settings.revisionMinute)
        } else {
            cancel(context, REQ_REVISION)
        }

        if (settings.sundayMockReminderEnabled) {
            scheduleSundayMock(context, REQ_SUNDAY_MOCK)
        } else {
            cancel(context, REQ_SUNDAY_MOCK)
        }
    }

    fun postInstantTestNotification(context: Context) {
        ensureChannel(context)
        showNotification(
            context = context,
            id = 4199,
            title = "Prof. NEET Mentor Active",
            body = "Daily study discipline reminders are ready! Aaj ka target miss mat karna.",
        )
    }

    private fun scheduleDaily(context: Context, reqCode: Int, kind: String, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, reqCode, kind)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun scheduleSundayMock(context: Context, reqCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, reqCode, "sunday_mock")
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 7)
            }
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY * 7L, pi)
    }

    private fun cancel(context: Context, reqCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MentorReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
    }

    private fun buildPendingIntent(context: Context, reqCode: Int, kind: String): PendingIntent {
        val intent = Intent(context, MentorReminderReceiver::class.java).apply {
            putExtra(EXTRA_KIND, kind)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showNotification(context: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(id, notif)
    }
}

class MentorReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MentorReminderScheduler.ensureChannel(context)
        when (intent.getStringExtra(MentorReminderScheduler.EXTRA_KIND)) {
            "morning" -> MentorReminderScheduler.showNotification(
                context,
                4101,
                "Morning NEET Target Ready",
                "Open Master Planner: complete today's Biology NCERT + Physics Numericals slots first.",
            )
            "revision" -> MentorReminderScheduler.showNotification(
                context,
                4102,
                "Evening Revision & Mistake Check",
                "Spend 20 mins on your Mistake Diary & due Spaced Repetition cards to cut negative marks!",
            )
            "sunday_mock" -> MentorReminderScheduler.showNotification(
                context,
                4103,
                "Sunday 2:00 PM NTA Mock Test!",
                "Real NEET exam slot is live. Sit distraction-free & attempt the NTA Mock Simulator.",
            )
        }
    }
}

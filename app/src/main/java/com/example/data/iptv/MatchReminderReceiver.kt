package com.example.data.iptv

import android.Manifest
import android.app.ActivityManager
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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MatchReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty().ifBlank { "שידור חי" }
        val programTitle = intent.getStringExtra(EXTRA_PROGRAM_TITLE).orEmpty().ifBlank { "השידור עומד להתחיל" }
        val streamId = intent.getStringExtra(EXTRA_STREAM_ID).orEmpty()
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, programTitle.hashCode())
        val startTimeMs = intent.getLongExtra(EXTRA_START_TIME_MS, 0L)
        val reminder = ReminderEvents.Reminder(
            streamId = streamId,
            channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
            programTitle = programTitle,
            startTimeMs = startTimeMs
        )
        // App on screen: show the in-app card too. Not when it is in the background (or this
        // alarm just started the process), or the card would pop up later on an unrelated open.
        val rangInApp = streamId.isNotBlank() && isAppOnScreen()
        if (rangInApp) ReminderEvents.postDue(reminder)

        MatchReminderManager.ensureNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                if (rangInApp) FiredReminders.mark(context, streamId, startTimeMs)
                return
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = ACTION_OPEN_REMINDER
            putExtra(EXTRA_STREAM_ID, streamId)
            putExtra(EXTRA_CHANNEL_NAME, reminder.channelName)
            putExtra(EXTRA_PROGRAM_TITLE, programTitle)
            putExtra(EXTRA_START_TIME_MS, startTimeMs)
            putExtra(EXTRA_LAUNCH_TOKEN, launchToken(context))
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val startsIn = ReminderEvents.startsInText(startTimeMs, System.currentTimeMillis())
        val notification = NotificationCompat.Builder(context, MatchReminderManager.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("מתחיל $startsIn: $programTitle")
            .setContentText("ערוץ: $channelName • לחץ למעבר מהיר ב-Lumina TV")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("השידור \"$programTitle\" בערוץ $channelName מתחיל $startsIn.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
        FiredReminders.mark(context, streamId, startTimeMs)
    }

    private fun isAppOnScreen(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
            info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    companion object {
        const val EXTRA_CHANNEL_NAME = "extra_channel_name"
        const val EXTRA_PROGRAM_TITLE = "extra_program_title"
        const val EXTRA_STREAM_ID = "extra_stream_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_START_TIME_MS = "extra_start_time_ms"
        const val ACTION_OPEN_REMINDER = "com.example.action.OPEN_REMINDER"

        const val EXTRA_LAUNCH_TOKEN = "extra_launch_token"

        /**
         * Random per-install secret put on the notification's intent. MainActivity is exported
         * (launcher), so without it any other app could make Lumina open and play a channel.
         */
        fun launchToken(context: Context): String {
            val prefs = context.applicationContext.getSharedPreferences("reminder_launch", Context.MODE_PRIVATE)
            prefs.getString("token", null)?.let { return it }
            val token = java.util.UUID.randomUUID().toString()
            prefs.edit().putString("token", token).apply()
            return token
        }

        /** Reads a reminder-notification tap from MainActivity's intent, or null. */
        fun reminderFromLaunchIntent(intent: Intent?, expectedToken: String): ReminderEvents.Reminder? {
            if (intent?.action != ACTION_OPEN_REMINDER) return null
            if (intent.getStringExtra(EXTRA_LAUNCH_TOKEN) != expectedToken) return null
            val streamId = intent.getStringExtra(EXTRA_STREAM_ID).orEmpty()
            if (streamId.isBlank()) return null
            return ReminderEvents.Reminder(
                streamId = streamId,
                channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
                programTitle = intent.getStringExtra(EXTRA_PROGRAM_TITLE).orEmpty(),
                startTimeMs = intent.getLongExtra(EXTRA_START_TIME_MS, 0L)
            )
        }
    }
}

/**
 * Reminders that already rang. Between the ring (5 minutes before the start) and the start itself
 * the saved reminder is still in the future, so without this [MatchReminderManager.rescheduleAll]
 * would ring it again every time the app opens.
 */
internal object FiredReminders {
    private const val KEEP_MS = 24 * 3_600_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("reminder_fired", Context.MODE_PRIVATE)

    fun keys(context: Context): Set<String> = prefs(context).getStringSet("keys", null).orEmpty().toSet()

    /** Remembers the ring, and forgets reminders whose programme started over a day ago. */
    @Synchronized
    fun mark(context: Context, streamId: String, startTimeMs: Long, nowMs: Long = System.currentTimeMillis()) {
        val kept = keys(context).filter { (it.substringAfterLast("::").toLongOrNull() ?: 0L) > nowMs - KEEP_MS }
        val key = MatchReminderManager.reminderKey(streamId, startTimeMs)
        prefs(context).edit().putStringSet("keys", (kept + key).toSet()).apply()
    }

    @Synchronized
    fun clear(context: Context, key: String) {
        val current = keys(context)
        if (key in current) prefs(context).edit().putStringSet("keys", current - key).apply()
    }
}

object MatchReminderManager {
    const val CHANNEL_ID = "lumina_match_reminders"
    internal const val LEAD_TIME_MS = 5 * 60_000L

    fun reminderKey(streamId: String, startTimeMs: Long): String = "${streamId}::${startTimeMs}"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "תזכורות למשחקים ותוכניות",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "התראות 5 דקות לפני תחילת משחקים ותוכניות נבחרות"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Schedules a reminder 5 minutes before [startTimeMs]. Uses an exact alarm when the app may
     * (USE_EXACT_ALARM / SCHEDULE_EXACT_ALARM), so the reminder isn't delayed by Doze; otherwise
     * falls back to an inexact alarm. Alarms are lost on reboot and force-stop, so
     * [rescheduleAll] re-creates them from the saved reminder list.
     */
    fun scheduleReminder(
        context: Context,
        channelName: String,
        programTitle: String,
        streamId: String,
        startTimeMs: Long
    ): Boolean {
        val nowMs = System.currentTimeMillis()
        if (startTimeMs <= nowMs) return false

        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val key = reminderKey(streamId, startTimeMs)
        FiredReminders.clear(context, key) // set (again): it may ring
        val requestCode = key.hashCode()
        val triggerAtMs = (startTimeMs - LEAD_TIME_MS).coerceAtLeast(nowMs + 5_000L)

        val intent = Intent(context, MatchReminderReceiver::class.java).apply {
            putExtra(MatchReminderReceiver.EXTRA_CHANNEL_NAME, channelName)
            putExtra(MatchReminderReceiver.EXTRA_PROGRAM_TITLE, programTitle)
            putExtra(MatchReminderReceiver.EXTRA_STREAM_ID, streamId)
            putExtra(MatchReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(MatchReminderReceiver.EXTRA_START_TIME_MS, startTimeMs)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        val scheduledExact = canExact && runCatching {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }.isSuccess
        if (!scheduledExact) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
        return true
    }

    /**
     * Re-creates the alarms of all saved reminders that haven't started yet. Called after boot,
     * after an app update and on app start (a force-stop also clears alarms). Scheduling is
     * idempotent: the same reminder key maps to the same PendingIntent. A reminder that already
     * rang is skipped, unless the clock was set back since and its time is still ahead.
     */
    suspend fun rescheduleAll(context: Context): Int {
        val appContext = context.applicationContext
        val records = PreferencesRepository(appContext).scheduledReminderRecords.first()
        val now = System.currentTimeMillis()
        val fired = FiredReminders.keys(appContext)
        var count = 0
        records.filter { it.startTimeMs > now }.forEach { record ->
            val ringTimeReached = now >= record.startTimeMs - LEAD_TIME_MS - 60_000L
            if (ringTimeReached && reminderKey(record.streamId, record.startTimeMs) in fired) return@forEach
            val ok = scheduleReminder(
                context = appContext,
                channelName = record.channelName,
                programTitle = record.programTitle,
                streamId = record.streamId,
                startTimeMs = record.startTimeMs
            )
            if (ok) count++
        }
        return count
    }

    fun cancelReminder(context: Context, reminderKey: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = reminderKey.hashCode()
        val intent = Intent(context, MatchReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}

/** Restores reminder alarms after a reboot, an app update or a clock/time-zone change. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.intent.action.QUICKBOOT_POWERON" -> Unit
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MatchReminderManager.rescheduleAll(context)
            } catch (_: Exception) {
                // Locked boot: preferences aren't readable until unlock; BOOT_COMPLETED follows.
            } finally {
                pending.finish()
            }
        }
    }
}

package com.example.data.iptv

import android.Manifest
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

class MatchReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty().ifBlank { "שידור חי" }
        val programTitle = intent.getStringExtra(EXTRA_PROGRAM_TITLE).orEmpty().ifBlank { "השידור עומד להתחיל" }
        val streamId = intent.getStringExtra(EXTRA_STREAM_ID).orEmpty()
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, programTitle.hashCode())

        MatchReminderManager.ensureNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_STREAM_ID, streamId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, MatchReminderManager.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("מתחיל בעוד 5 דקות: $programTitle")
            .setContentText("ערוץ: $channelName • לחץ למעבר מהיר ב-Lumina TV")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("השידור \"$programTitle\" בערוץ $channelName מתחיל בעוד כ-5 דקות.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    companion object {
        const val EXTRA_CHANNEL_NAME = "extra_channel_name"
        const val EXTRA_PROGRAM_TITLE = "extra_program_title"
        const val EXTRA_STREAM_ID = "extra_stream_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}

object MatchReminderManager {
    const val CHANNEL_ID = "lumina_match_reminders"
    private const val LEAD_TIME_MS = 5 * 60_000L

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
     * Schedules a Play-compliant local reminder using setAndAllowWhileIdle (requires zero
     * restricted SCHEDULE_EXACT_ALARM permission).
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
        val requestCode = key.hashCode()
        val triggerAtMs = (startTimeMs - LEAD_TIME_MS).coerceAtLeast(nowMs + 5_000L)

        val intent = Intent(context, MatchReminderReceiver::class.java).apply {
            putExtra(MatchReminderReceiver.EXTRA_CHANNEL_NAME, channelName)
            putExtra(MatchReminderReceiver.EXTRA_PROGRAM_TITLE, programTitle)
            putExtra(MatchReminderReceiver.EXTRA_STREAM_ID, streamId)
            putExtra(MatchReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        return true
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

package com.example.data.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.iptv.MatchReminderManager
import com.example.data.local.CachedEpgEntity
import com.example.data.local.LuminaDatabase
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/** "הערב בטלוויזיה": a morning notification on the phone with tonight's picks on the viewer's channels. */
object MorningSummary {
    const val WORK_NAME = "morning_summary"
    private const val NOTIFICATION_ID = 7_301
    val SEND_AT: LocalTime = LocalTime.of(9, 0)

    data class Channel(val streamId: String, val epgChannelId: String, val name: String)

    /** Tonight, 20:00 until midnight, in the device's zone. */
    fun tonightWindow(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val today = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone).toLocalDate()
        val start = today.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    /** Delay from [nowMs] to the next [SEND_AT]. */
    fun delayToNextSendMs(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone)
        var next = now.toLocalDate().atTime(SEND_AT).atZone(zone)
        if (!next.isAfter(now)) next = LocalDate.from(now).plusDays(1).atTime(SEND_AT).atZone(zone)
        return next.toInstant().toEpochMilli() - nowMs
    }

    /**
     * Up to [max] lines "20:30 · ערוץ · כותרת": one per channel (its first programme that starts
     * in the window), the same title once, in time order.
     */
    fun compose(
        channels: List<Channel>,
        programsByKey: Map<String, List<CachedEpgEntity>>,
        windowStart: Long,
        windowEnd: Long,
        max: Int = 5,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<String> {
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        val seenTitles = HashSet<String>()
        return channels
            .mapNotNull { ch ->
                val progs = programsByKey[ch.streamId].orEmpty() + programsByKey[ch.epgChannelId].orEmpty()
                progs.filter { it.startTimeMs in windowStart until windowEnd && it.title.isNotBlank() }
                    .minByOrNull { it.startTimeMs }
                    ?.let { ch to it }
            }
            .sortedBy { it.second.startTimeMs }
            .filter { seenTitles.add(it.second.title.trim().lowercase()) }
            .take(max)
            .map { (ch, p) ->
                val time = java.time.Instant.ofEpochMilli(p.startTimeMs).atZone(zone).toLocalTime().format(fmt)
                "\u2066$time\u2069 · ${ch.name} · ${p.title}"
            }
    }

    fun encodeChannels(list: List<Channel>): Set<String> =
        list.mapIndexed { i, c -> "${i.toString().padStart(3, '0')}\t${c.streamId}\t${c.epgChannelId}\t${c.name}" }.toSet()

    fun decodeChannels(raw: Set<String>): List<Channel> =
        raw.sorted().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 4) null else Channel(parts[1], parts[2], parts[3])
        }

    /** On when the setting is on, never on a TV (nobody reads TV notifications in the morning). */
    fun apply(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        val isTv = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (!enabled || isTv) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<MorningSummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayToNextSendMs(System.currentTimeMillis()), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    internal fun notify(context: Context, lines: List<String>) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        MatchReminderManager.ensureNotificationChannel(context)
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val style = NotificationCompat.InboxStyle()
        lines.forEach { style.addLine(it) }
        val notification = NotificationCompat.Builder(context, MatchReminderManager.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("הערב בטלוויזיה")
            .setContentText(lines.first())
            .setStyle(style)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }
}

class MorningSummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = PreferencesRepository(ctx)
        if (!prefs.morningSummaryEnabled.first()) return Result.success()
        val (playlistId, channels) = prefs.tonightChannels() ?: return Result.success()
        if (channels.isEmpty()) return Result.success()
        val (start, end) = MorningSummary.tonightWindow(System.currentTimeMillis())
        val keys = channels.flatMap { listOf(it.streamId, it.epgChannelId) }.filter { it.isNotBlank() }.distinct()
        val dao = LuminaDatabase.getInstance(ctx).iptvDao()
        val programs = keys.chunked(500).flatMap { dao.epgForChannelsInRange(playlistId, it, start, end) }
        val lines = MorningSummary.compose(channels, programs.groupBy { it.channelEpgId }, start, end)
        if (lines.isNotEmpty()) MorningSummary.notify(ctx, lines)
        return Result.success()
    }
}

package com.example.data.cloud

import kotlin.math.abs

/**
 * Phone-to-TV messages carried inside the existing synced collections (the Firestore rules can't
 * be changed): "send to TV" is a watch-history entry with a tagged key, and a reminder set on one
 * device is a favourites entry with a tagged key, so every device sets it too.
 */
object RemoteCommands {
    const val CAST_PREFIX = "__cast__:"
    const val REMINDER_PREFIX = "rm::"

    /** A "send to TV" is acted on only while fresh, so an old one never starts playing later. */
    const val CAST_FRESH_MS = 3L * 60_000L
    /** Old commands nobody acted on are removed by any device. */
    const val CAST_STALE_MS = 10L * 60_000L

    fun castDocId(nowMs: Long): String = "cast_$nowMs"

    fun isCast(itemKey: String): Boolean = itemKey.startsWith(CAST_PREFIX)

    fun isFreshCast(sentAtMs: Long, nowMs: Long): Boolean = sentAtMs > 0L && abs(nowMs - sentAtMs) <= CAST_FRESH_MS

    fun isStaleCast(sentAtMs: Long, nowMs: Long): Boolean = sentAtMs > 0L && nowMs - sentAtMs > CAST_STALE_MS

    const val RECORDING_PREFIX = "rec::"

    /** A "recording": the provider's archive keeps the programme; this marks it for the list. */
    data class Recording(
        val streamId: String,
        val startMs: Long,
        val endMs: Long,
        val title: String,
        val channelName: String,
        val docId: String = ""
    ) {
        val key: String get() = recordingItemKey(streamId, startMs, endMs)
    }

    fun recordingItemKey(streamId: String, startMs: Long, endMs: Long): String =
        "$RECORDING_PREFIX$streamId::$startMs::$endMs"

    fun isRecording(itemKey: String): Boolean = itemKey.startsWith(RECORDING_PREFIX)

    fun parseRecording(itemKey: String, title: String, channelName: String, docId: String = ""): Recording? {
        if (!isRecording(itemKey)) return null
        val parts = itemKey.removePrefix(RECORDING_PREFIX).split("::")
        if (parts.size < 3) return null
        val end = parts.last().toLongOrNull() ?: return null
        val start = parts[parts.size - 2].toLongOrNull() ?: return null
        val streamId = parts.dropLast(2).joinToString("::")
        if (streamId.isBlank() || end <= start) return null
        return Recording(streamId, start, end, title, channelName, docId)
    }

    /** Still in the provider's archive (kept [archiveDays] days; 1 when the provider doesn't say). */
    fun isPlayable(rec: Recording, archiveDays: Int, nowMs: Long): Boolean =
        rec.endMs <= nowMs && rec.startMs >= nowMs - (archiveDays.takeIf { it > 0 } ?: 1) * 24L * 3_600_000L

    fun reminderItemKey(streamId: String, startTimeMs: Long): String = "$REMINDER_PREFIX$streamId::$startTimeMs"

    fun isReminder(itemKey: String): Boolean = itemKey.startsWith(REMINDER_PREFIX)

    /** "rm::<streamId>::<start>" -> (streamId, start); streamId may itself hold "::"-free text only. */
    fun parseReminderKey(itemKey: String): Pair<String, Long>? {
        if (!isReminder(itemKey)) return null
        val body = itemKey.removePrefix(REMINDER_PREFIX)
        val start = body.substringAfterLast("::", "").toLongOrNull() ?: return null
        val streamId = body.substringBeforeLast("::")
        if (streamId.isBlank()) return null
        return streamId to start
    }
}

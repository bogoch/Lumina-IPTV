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

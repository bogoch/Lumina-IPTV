package com.example.ui.player

import com.example.data.iptv.SportsMatchDetector
import com.example.data.local.CachedEpgEntity

/** The sleep timer's "until the end of this programme": when to stop, a little after the guide's end time. */
internal object SleepAtProgrammeEnd {
    private const val DAY_MS = 86_400_000L
    private const val PADDING_MS = 5 * 60_000L

    /** Injury time, extra time and the interviews: matches run well past the guide. */
    private const val MATCH_PADDING_MS = 20 * 60_000L

    /** At most a day from now, for a broken end time. Null when the guide has nothing on now for the channel. */
    fun stopAtMs(current: CachedEpgEntity?, nowMs: Long): Long? {
        if (current == null || current.endTimeMs <= nowMs) return null
        val padding = if (SportsMatchDetector.isDirectMatchProgram(current)) MATCH_PADDING_MS else PADDING_MS
        return minOf(current.endTimeMs, nowMs + DAY_MS - padding) + padding
    }

    /** Seconds from now until [stopAtMs], for the countdown; at most a day, also when the guide's end time is broken. */
    fun secondsUntil(stopAtMs: Long, nowMs: Long): Int =
        (((stopAtMs - nowMs).coerceIn(1L, DAY_MS) + 999L) / 1000L).toInt()
}

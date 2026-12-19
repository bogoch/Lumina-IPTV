package com.example.ui.player

/** Pausing live TV on a channel with an archive, then continuing from where it was paused. */
object LivePause {
    /** Shorter pauses just resume live: the gap is not worth a catch-up stream. */
    const val MIN_PAUSE_MS = 20_000L
    /** Starts a few seconds before the pause, so nothing is missed. */
    const val REWIND_MS = 5_000L
    /** Long enough to finish the evening; the provider stops at the live edge anyway. */
    const val TIMESHIFT_LENGTH_MIN = 240

    fun shouldTimeshift(pausedAtMs: Long, nowMs: Long): Boolean =
        pausedAtMs > 0L && nowMs - pausedAtMs >= MIN_PAUSE_MS

    fun behindText(pausedAtMs: Long, nowMs: Long): String {
        val min = ((nowMs - pausedAtMs) / 60_000L).toInt()
        return if (min < 1) "פחות מדקה מאחור" else "$min דק׳ מאחור"
    }
}

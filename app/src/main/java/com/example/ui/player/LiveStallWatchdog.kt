package com.example.ui.player

import androidx.media3.common.Player
import androidx.media3.common.Timeline

/**
 * Notices a live stream that froze without an error: the provider stopped sending (the network
 * layer waits much longer before giving up) or closed the stream as if it had ended. Fed about
 * once a second by the player screen.
 */
internal class LiveStallWatchdog(private val stallMs: Long = STALL_MS) {
    private var hasPlayed = false
    private var lastPositionMs: Long? = null
    private var stillSinceMs = 0L

    /** When the stream was last seen playing (0 = not yet). */
    var lastPlayedMs = 0L
        private set

    /** A new stream: its first load is not a freeze. */
    fun reset() {
        hasPlayed = false
        lastPositionMs = null
        lastPlayedMs = 0L
    }

    /**
     * True once when the stream has stood still for [stallMs] after having played. [shouldPlay] is
     * false while paused, in the background, or while there is nothing loaded (a retry is waiting,
     * an error is showing): that time does not count.
     */
    fun isStalled(shouldPlay: Boolean, isPlaying: Boolean, positionMs: Long, nowMs: Long): Boolean {
        if (!shouldPlay) {
            lastPositionMs = null
            return false
        }
        val previous = lastPositionMs
        if (previous == null || previous != positionMs) {
            if (previous != null && isPlaying) {
                hasPlayed = true
                lastPlayedMs = nowMs
            }
            lastPositionMs = positionMs
            stillSinceMs = nowMs
            return false
        }
        if (!hasPlayed || nowMs - stillSinceMs < stallMs) return false
        lastPositionMs = null
        return true
    }

    companion object {
        const val STALL_MS = 18_000L
    }
}

/**
 * Falling behind the live window is not a broken source: rejoining at the live edge fixes it at
 * once. Bounded, so a stream that keeps falling out goes through the normal retry instead.
 */
internal class LiveWindowRejoins {
    private val recentMs = ArrayDeque<Long>()

    fun reset() = recentMs.clear()

    fun allow(nowMs: Long): Boolean {
        while (recentMs.isNotEmpty() && nowMs - recentMs.first() >= WINDOW_MS) recentMs.removeFirst()
        if (recentMs.size >= MAX_IN_WINDOW) return false
        recentMs.addLast(nowMs)
        return true
    }

    companion object {
        const val WINDOW_MS = 60_000L
        const val MAX_IN_WINDOW = 3
    }
}

/**
 * Position that moves only when playback does. The plain position of a live stream is measured
 * from the start of a sliding window, so it also changes when the playlist refreshes.
 */
internal fun Player.playedPositionMs(): Long {
    val timeline = currentTimeline
    if (timeline.isEmpty) return currentPosition
    return currentPosition - timeline.getPeriod(currentPeriodIndex, Timeline.Period()).positionInWindowMs
}

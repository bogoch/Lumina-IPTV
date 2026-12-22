package com.example.ui.screens

import androidx.lifecycle.Lifecycle
import com.example.data.local.CachedEpgEntity
import com.example.ui.player.PlayerPresence
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Keeps the guide's "now" and its 24-hour window moving with the clock. */
internal object GuideClock {
    private const val MINUTE_MS = 60_000L
    private const val HALF_HOUR_MS = 30L * MINUTE_MS

    /** Where the timeline starts: [hoursBefore] before now, on a round half hour. */
    fun windowStartMs(nowMs: Long, hoursBefore: Int): Long =
        (nowMs - hoursBefore * 3_600_000L) / HALF_HOUR_MS * HALF_HOUR_MS

    /**
     * Calls [onTick] when the guide comes into view and then on every round minute. Nothing runs
     * while the app is in the background or a full-screen player covers the guide.
     */
    suspend fun run(lifecycle: Lifecycle, clock: () -> Long, onTick: suspend (Long) -> Unit) {
        combine(lifecycle.currentStateFlow, PlayerPresence.openCount) { state, players ->
            state.isAtLeast(Lifecycle.State.STARTED) && players == 0
        }.distinctUntilChanged().collectLatest { visible ->
            while (visible) {
                val nowMs = clock()
                onTick(nowMs)
                delay(MINUTE_MS - nowMs.mod(MINUTE_MS))
            }
        }
    }

    /**
     * The last start or end in [programs] up to [nowMs]. Comparing a programme with it gives the same
     * past / on now / future answer as the clock itself, but it only changes when one of them starts
     * or ends, so a guide row isn't rebuilt every minute.
     */
    fun lastChangeMs(programs: List<CachedEpgEntity>, nowMs: Long): Long {
        var last = 0L
        for (p in programs) {
            if (p.startTimeMs in (last + 1)..nowMs) last = p.startTimeMs
            if (p.endTimeMs in (last + 1)..nowMs) last = p.endTimeMs
        }
        return last
    }

    /**
     * Scroll position (px) after the window start moved by [shiftPx]: the same programmes stay in
     * place. When the viewer was looking at "now", or at hours that are gone from the window, and
     * now would be out of view, it goes to now.
     */
    fun scrollAfterWindowMove(
        scrollPx: Float,
        shiftPx: Float,
        oldNowPx: Float,
        newNowPx: Float,
        viewportPx: Float,
        marginPx: Float,
        maxPx: Float
    ): Float {
        val moved = scrollPx - shiftPx
        val kept = moved.coerceIn(0f, maxPx)
        val sawNow = oldNowPx in scrollPx..(scrollPx + viewportPx)
        val allGone = moved + viewportPx <= 0f || moved > maxPx + viewportPx
        val seesNow = newNowPx in kept..(kept + viewportPx)
        return if ((sawNow || allGone) && !seesNow) (newNowPx - marginPx).coerceIn(0f, maxPx) else kept
    }
}

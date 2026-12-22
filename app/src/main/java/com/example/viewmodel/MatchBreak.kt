package com.example.viewmodel

/** The channel a break returns to. */
data class BreakTarget(
    val playlistId: String,
    val streamId: String,
    val channelName: String,
    /** The guide's id of the channel, when it is not kept under the stream id. */
    val epgChannelId: String = "",
    val logoUrl: String = ""
)

/** What is on the screen, as far as a break cares. */
sealed interface Watching {
    /** No player at all. */
    data object Nothing : Watching

    /** A channel, live or from its archive. */
    data class Channel(val streamId: String) : Watching

    /** A film, an episode or split screen. */
    data object Other : Watching
}

/** "מחצית. להחזיר אותך לתחילת המחצית השנייה?" for the match on [streamId]. Never holds a score. */
data class HalfTimeOffer(
    val eventId: String,
    val streamId: String,
    val homeName: String,
    val awayName: String
)

/** What the player and the card show; [secondsLeft] is null while waiting for the second half. */
data class BreakUi(
    val target: BreakTarget,
    /** Set when the break is this match's half-time. */
    val match: HalfTimeOffer?,
    /** True: the return card with its countdown. False: the quiet chip. */
    val returning: Boolean,
    val secondsLeft: Int?,
    /** The whole time chosen (or the card's countdown), for drawing how much of it is left. */
    val totalSeconds: Int,
    /** The viewer is still on the channel the break was started from. */
    val atHome: Boolean
) {
    val halfTime: Boolean get() = match != null
}

/**
 * "הפסקה": the viewer leaves a channel for the ads or for half-time, and is brought back.
 *
 * Away -> (time is up / second half) -> Returning, a [RETURN_COUNTDOWN_MS] card -> the channel.
 *
 * - Coming back by hand or another provider ends it quietly.
 * - Closing the player to pick a channel from the menus keeps it for [CLOSED_KEEP_MS]. Nothing ever
 *   starts by itself with the player closed: a return that comes due then is dropped.
 * - Never leaving the channel ends it quietly too: there is nothing to return from.
 * - In the background the clock goes on but nothing happens; on return the card starts from the top.
 * - While a reminder card is up the return waits, so there are never two cards.
 *
 * Pure: every call gets the time (any monotonic clock) and the caller does the switching.
 */
class MatchBreak {
    private enum class Phase { IDLE, AWAY, RETURNING }

    private var phase = Phase.IDLE
    private var target: BreakTarget? = null
    private var watching: Watching = Watching.Nothing
    private var hasLeft = false
    private var foreground = true

    /** Away: when the return is due. Returning: when the countdown ends. */
    private var deadlineMs = 0L
    private var totalMs = 0L

    /** When the player was closed; null while something plays. */
    private var closedAtMs: Long? = null

    /** When the return became due, to give up on one that is long past. */
    private var dueSinceMs: Long? = null

    // Half-time only.
    private var match: HalfTimeOffer? = null
    private val matchId: String? get() = match?.eventId
    private var halfTimeStartedMs = 0L
    private var halfTimeSeenMs = 0L
    private var secondHalfStarted = false

    val isActive: Boolean get() = phase != Phase.IDLE
    val isReturning: Boolean get() = phase == Phase.RETURNING
    val returnTarget: BreakTarget? get() = target

    /** The match whose half-time we wait for; its status has to be polled. */
    val awaitedMatchId: String? get() = matchId.takeIf { phase == Phase.AWAY }

    fun startTimer(home: BreakTarget, minutes: Int, nowMs: Long) {
        begin(home)
        totalMs = minutes * 60_000L
        deadlineMs = nowMs + totalMs
    }

    fun startHalfTime(home: BreakTarget, offer: HalfTimeOffer, halfTimeStartedAtMs: Long, nowMs: Long) {
        begin(home)
        match = offer
        halfTimeStartedMs = halfTimeStartedAtMs
        halfTimeSeenMs = nowMs
        deadlineMs = halfTimeStartedAtMs + HALF_TIME_FALLBACK_MS
    }

    private fun begin(home: BreakTarget) {
        // A new time picked while already away keeps the original channel and "has left".
        val same = isActive && home == target
        val left = hasLeft
        cancel()
        target = home
        hasLeft = if (same) left else !isHome(watching, home)
        phase = Phase.AWAY
    }

    fun cancel() {
        phase = Phase.IDLE
        target = null
        hasLeft = false
        dueSinceMs = null
        closedAtMs = null
        match = null
        halfTimeStartedMs = 0L
        halfTimeSeenMs = 0L
        secondHalfStarted = false
        deadlineMs = 0L
        totalMs = 0L
    }

    /** What plays now changed. */
    fun onWatching(now: Watching, nowMs: Long) {
        watching = now
        val home = target ?: return
        if (now == Watching.Nothing) {
            if (phase == Phase.RETURNING) cancel() else closedAtMs = closedAtMs ?: nowMs
            return
        }
        // Left closed for long, and the app was in the background so no tick said so.
        if (closedTooLong(nowMs)) return cancel()
        closedAtMs = null
        when {
            !isHome(now, home) -> hasLeft = true
            hasLeft -> cancel()
        }
    }

    /** The channel died and its backup plays instead: before leaving, the backup is where to return. */
    fun onBackupSource(fromStreamId: String, backup: BreakTarget) {
        if (!hasLeft && target?.streamId == fromStreamId) target = backup
    }

    /** [playlistId] is null while the account is still loading, which is not a switch. */
    fun onProvider(playlistId: String?) {
        if (playlistId != null && target != null && playlistId != target?.playlistId) cancel()
    }

    /** A score reading of the awaited match. A failed load brings none, and changes nothing. */
    fun onMatch(eventId: String, halfTime: Boolean, live: Boolean, nowMs: Long) {
        if (phase != Phase.AWAY || eventId != matchId) return
        when {
            halfTime -> halfTimeSeenMs = nowMs
            live -> secondHalfStarted = true
            else -> cancel() // Abandoned or over: no second half to return to.
        }
    }

    fun onBackground() {
        foreground = false
    }

    fun onForeground(nowMs: Long) {
        if (foreground) return
        foreground = true
        // The viewer sees the whole countdown, never a switch the moment the app opens.
        if (phase == Phase.RETURNING) deadlineMs = nowMs + RETURN_COUNTDOWN_MS
    }

    /**
     * Moves on with time. Returns the channel to switch to, once, when the countdown ends.
     * [cardAllowed] is false while another card (a reminder) is on screen. [silenced] is true while
     * a call holds the sound: a new stream would ask for it back, so the return waits.
     */
    fun tick(nowMs: Long, cardAllowed: Boolean = true, silenced: Boolean = false): BreakTarget? {
        if (!foreground) return null
        when (phase) {
            Phase.IDLE -> Unit
            Phase.AWAY -> if (closedAtMs != null) {
                if (isDue(nowMs) || closedTooLong(nowMs)) cancel()
            } else if (isDue(nowMs)) {
                val since = dueSinceMs ?: (if (matchId == null) deadlineMs else minOf(deadlineMs, nowMs)).also { dueSinceMs = it }
                when {
                    !hasLeft || nowMs - since > GIVE_UP_MS -> cancel()
                    cardAllowed && !silenced -> {
                        phase = Phase.RETURNING
                        deadlineMs = nowMs + RETURN_COUNTDOWN_MS
                    }
                }
            }
            Phase.RETURNING -> when {
                silenced -> deadlineMs = nowMs + RETURN_COUNTDOWN_MS
                nowMs >= deadlineMs -> return returnNow()
            }
        }
        return null
    }

    /** "חזור עכשיו", from the card or from the chooser. Ends the break. */
    fun returnNow(): BreakTarget? = target.also { cancel() }

    private fun closedTooLong(nowMs: Long) = closedAtMs?.let { nowMs - it > CLOSED_KEEP_MS } == true

    private fun isDue(nowMs: Long): Boolean {
        if (matchId == null) return nowMs >= deadlineMs
        if (secondHalfStarted) return true
        if (nowMs < deadlineMs) return false
        // Time to be back, but a fresh reading still says half-time: a long break, wait a little.
        val stillHalfTime = nowMs - halfTimeSeenMs <= HALF_TIME_FRESH_MS
        return !stillHalfTime || nowMs >= halfTimeStartedMs + HALF_TIME_LONGEST_MS
    }

    fun ui(nowMs: Long): BreakUi? {
        val home = target ?: return null
        val waitingForSecondHalf = phase == Phase.AWAY && matchId != null
        return BreakUi(
            target = home,
            match = match,
            returning = phase == Phase.RETURNING,
            secondsLeft = if (waitingForSecondHalf) null
            else ((deadlineMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(0),
            totalSeconds = ((if (phase == Phase.RETURNING) RETURN_COUNTDOWN_MS else totalMs) / 1000L).toInt(),
            atHome = !hasLeft
        )
    }

    private fun isHome(now: Watching, home: BreakTarget) =
        now is Watching.Channel && now.streamId == home.streamId

    companion object {
        val MINUTE_CHOICES = listOf(2, 3, 5, 15)
        const val RETURN_COUNTDOWN_MS = 10_000L

        /** Half-time is 15 minutes; one more for the teams to come out. */
        const val HALF_TIME_FALLBACK_MS = 16 * 60_000L
        const val HALF_TIME_LONGEST_MS = 20 * 60_000L
        private const val HALF_TIME_FRESH_MS = 60_000L

        /** Time to pick another channel from the menus. */
        const val CLOSED_KEEP_MS = 3 * 60_000L

        /** Due this long ago (the app was away): the viewer has moved on, no card. */
        const val GIVE_UP_MS = 15 * 60_000L
    }
}

package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchDetection
import com.example.data.football.RecapMoment
import com.example.data.football.RecapTiming
import com.example.data.football.TeamNames
import com.example.data.local.CachedEpgEntity

/** "נכנסת באמצע המשחק. לראות מה פספסת?" for the match on [streamId]. The card never shows a score. */
data class RecapOffer(
    val fixture: FootballFixture,
    val streamId: String,
    /** What the viewer already saw, see [RecapPlayback.keyOf]. */
    val watched: Set<Pair<Int, String>> = emptySet()
)

/**
 * When to offer "מה פספסתי?" by itself: the viewer came to a match after something big happened in
 * it, and was not on that channel then. Each match is offered once. Times are wall-clock.
 */
class RecapOffers {
    private class Stay(val fromMs: Long, var toMs: Long)

    private val stays = HashMap<String, MutableList<Stay>>()
    private val current = HashMap<String, Stay>()
    private val settled = HashSet<String>()
    /** The channels each match was found on, by its id: a goal seen on any of them was seen. */
    private val channelsOf = HashMap<String, MutableSet<String>>()
    /** When each channel or match was last asked about, today. */
    private val asked = HashMap<String, Long>()
    private var asks = 0
    private var asksDay = 0L

    /** The channels on screen now: one, several in split screen, or none. */
    fun onChannels(streamIds: Set<String>, nowMs: Long) {
        (current.keys - streamIds).forEach { current.remove(it)?.toMs = nowMs }
        (streamIds - current.keys).forEach { id ->
            current[id] = Stay(nowMs, Long.MAX_VALUE).also { stays.getOrPut(id) { ArrayList() } += it }
        }
    }

    /** Every channel that was watched since the app started. */
    val visited: Set<String> get() = stays.keys.toSet()

    fun onMatch(eventId: String, streamId: String) {
        channelsOf.getOrPut(eventId) { HashSet() } += streamId
    }

    /** The viewer went on to another copy of [from]: the same match, still being watched. */
    fun onSameMatch(from: String, to: String) {
        channelsOf.values.forEach { if (from in it) it += to }
        // The match may not have been found yet.
        stays[from]?.let { stays.getOrPut(to) { ArrayList() } += it }
    }

    /**
     * What surely happened while the viewer was on none of the match's channels. [delayMs]: how far
     * the channel is behind the pitch, null when it was never measured.
     */
    fun missed(eventId: String, moments: List<RecapMoment>, delayMs: Long? = null): List<RecapMoment> {
        val watched = channelsOf[eventId].orEmpty().flatMap { stays[it].orEmpty() }
        return moments.filter { moment -> watched.none { stay ->
            // A measured delay tells when it was on the channel. A reckoned time is no better for it.
            val delay = delayMs?.takeIf { moment.timing != RecapTiming.GUESSED }
            val shownAt = moment.atMs + (delay ?: 0L)
            shownAt in (stay.fromMs - if (delay != null) MEASURED_MARGIN_MS else marginMs(moment))..stay.toMs
        } }
    }

    /**
     * Whether a look for a match may spend requests of the small daily allowance now. A few a day,
     * so that passing through channels leaves the rest for the football screens.
     */
    fun mayAsk(what: String, nowMs: Long): Boolean {
        val day = nowMs / DAY_MS
        if (day != asksDay) {
            asksDay = day
            asks = 0
            asked.clear()
        }
        if (asks >= ASKS_A_DAY || nowMs - (asked[what] ?: 0L) < ASK_AGAIN_MS) return false
        asks++
        asked[what] = nowMs
        return true
    }

    fun isSettled(eventId: String): Boolean = eventId in settled

    /** The offer was seen, or the viewer opened the recap by themselves. */
    fun settle(eventId: String) {
        settled += eventId
    }

    companion object {
        /** The broadcast runs behind the pitch: a goal of a few seconds before joining is still seen. */
        private const val BROADCAST_DELAY_MS = 20_000L
        private const val MEASURED_MARGIN_MS = 5_000L
        private const val MIN_SCORE = 40
        private const val ASKS_A_DAY = 12
        private const val ASK_AGAIN_MS = 15 * 60_000L
        private const val DAY_MS = 24 * 60 * 60_000L

        /**
         * A goal this close before joining may have been seen. A reckoned time can be minutes off,
         * and offering a goal that was just seen is worse than not offering one.
         */
        private fun marginMs(moment: RecapMoment): Long = when {
            moment.timing != RecapTiming.GUESSED -> BROADCAST_DELAY_MS
            moment.half == 1 -> 90_000L
            else -> 240_000L
        }

        private val COMPETITIONS = mapOf(
            "גביע המדינה" to "isr.cup", "טוטו" to "isr.toto", "אלוף האלופים" to "isr.super",
            "לאומית" to "isr.2", "ליגת העל" to "isr.1"
        ).mapKeys { TeamNames.normalize(it.key) }

        /**
         * The Israeli competitions worth asking about for what the guide shows now: the one it
         * names, or all of them when it only names an Israeli club. None for a studio show or another sport.
         */
        fun competitionsToAsk(programs: List<CachedEpgEntity>, nowMs: Long): Set<String> {
            val now = programs.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs } ?: return emptySet()
            val text = TeamNames.normalize("${now.title} ${now.description}")
            if (MatchDetection.isOtherSport(text) || MatchDetection.isReplay(text)) return emptySet()
            if (TeamNames.clubsMentioned(text).none { it in TeamNames.israeliClubs }) return emptySet()
            return COMPETITIONS.filterKeys { TeamNames.containsTerm(text, it) }.values.toSet().ifEmpty { COMPETITIONS.values.toSet() }
        }

        /**
         * The live match on the channel: the one the viewer chose ([chosenEventId]) unless the guide
         * shows another, or the one the guide names. A channel's name alone ("MUTV") is not enough.
         */
        fun matchOnChannel(
            fixtures: List<FootballFixture>,
            programs: List<CachedEpgEntity>,
            channelName: String,
            chosenEventId: String?,
            nowMs: Long
        ): FootballFixture? {
            val live = fixtures.filter { it.isLive }
            val shown = MatchDetection.detect(live, programs, channelName, nowMs)
                ?.takeIf { fx -> MatchDetection.rank(listOf(fx), programs, channelName, nowMs).any { it.score >= MIN_SCORE } }
            return shown ?: live.firstOrNull { it.eventId == chosenEventId }
        }
    }
}

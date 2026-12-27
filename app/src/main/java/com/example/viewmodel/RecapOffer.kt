package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchDetection
import com.example.data.football.RecapMoment
import com.example.data.local.CachedEpgEntity

/** "נכנסת באמצע המשחק. לראות מה פספסת?" for the match on [streamId]. The card never shows a score. */
data class RecapOffer(val fixture: FootballFixture, val streamId: String)

/**
 * When to offer "מה פספסתי?" by itself: the viewer came to a match after something big happened in
 * it, and was not on that channel then. Each match is offered once. Times are wall-clock.
 */
class RecapOffers {
    private class Stay(val fromMs: Long, var toMs: Long)

    private val stays = HashMap<String, MutableList<Stay>>()
    private var current: Stay? = null
    private val settled = HashSet<String>()

    /** The channel that plays now, or null for anything else. */
    fun onChannel(streamId: String?, nowMs: Long) {
        current?.toMs = nowMs
        current = streamId?.let { id -> Stay(nowMs, Long.MAX_VALUE).also { stays.getOrPut(id) { ArrayList() } += it } }
    }

    /** What happened while the viewer was not on [streamId]. */
    fun missed(streamId: String, moments: List<RecapMoment>): List<RecapMoment> = moments.filter { moment ->
        // The broadcast runs behind the pitch: a goal of a few seconds before joining is still seen.
        stays[streamId].orEmpty().none { moment.atMs in (it.fromMs - BROADCAST_DELAY_MS)..it.toMs }
    }

    fun isSettled(eventId: String): Boolean = eventId in settled

    /** Offered, or the viewer opened the recap by themselves. */
    fun settle(eventId: String) {
        settled += eventId
    }

    companion object {
        private const val BROADCAST_DELAY_MS = 20_000L
        private const val MIN_SCORE = 40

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

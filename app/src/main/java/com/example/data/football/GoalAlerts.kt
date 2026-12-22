package com.example.data.football

/**
 * Goal alerts for other live matches: spotting a new goal between two score readings, telling
 * fresh news from old, and where in the channel's archive to replay the goal from.
 *
 * A reading's time is when its data was fetched from the source (a cached Highlightly answer keeps
 * the time it was fetched), not when the app read it.
 */
object GoalAlerts {
    /** Score sources (ESPN, Highlightly) show a goal up to about this long after it happened. */
    const val SOURCE_LAG_MS = 90_000L

    /**
     * When the last reading with the old score is older than this, the goal could be from long ago:
     * old news, no alert. Normal polling reads every 20 s, so a fresh goal is well inside it.
     */
    const val MAX_UNCERTAIN_MS = 4 * 60_000L

    /** Readings kept this long, so a league whose request failed once does not lose its last score. */
    const val KEEP_MS = 10 * 60_000L

    /** The provider's archive of the last few minutes is always there; further back it may not be. */
    const val MAX_REPLAY_AGE_MS = 20 * 60_000L

    data class Reading(val home: Int, val away: Int, val asOfMs: Long)

    data class Goal(
        val fixture: FootballFixture,
        val homeScored: Boolean,
        /** Archive start that comes before the goal: the last old-score reading, less the source lag. */
        val replayFromMs: Long
    )

    fun reading(fx: FootballFixture, asOfMs: Long) =
        Reading(fx.homeScore.toIntOrNull() ?: 0, fx.awayScore.toIntOrNull() ?: 0, asOfMs)

    /**
     * The first live match in [fixtures] whose score went up since [previous], when the goal is
     * recent. [skip] is checked last (it can be slow), only for matches with a new goal.
     */
    fun findGoal(
        fixtures: List<FootballFixture>,
        previous: Map<String, Reading>,
        asOfMs: (FootballFixture) -> Long,
        nowMs: Long,
        skip: (FootballFixture) -> Boolean = { false }
    ): Goal? {
        for (fx in fixtures) {
            if (!fx.isLive) continue
            val before = previous[fx.eventId] ?: continue
            val now = reading(fx, asOfMs(fx))
            val homeUp = now.home > before.home
            if (!homeUp && now.away <= before.away) continue
            if (now.asOfMs - before.asOfMs > MAX_UNCERTAIN_MS) continue
            if (nowMs - now.asOfMs > MAX_UNCERTAIN_MS) continue
            if (skip(fx)) continue
            return Goal(fx, homeUp, before.asOfMs - SOURCE_LAG_MS)
        }
        return null
    }

    /** Readings to compare with next time: the live matches now, plus recent ones not in this answer. */
    fun nextReadings(
        fixtures: List<FootballFixture>,
        previous: Map<String, Reading>,
        asOfMs: (FootballFixture) -> Long,
        nowMs: Long
    ): Map<String, Reading> {
        val kept = previous.filterValues { nowMs - it.asOfMs <= KEEP_MS }
        val finished = fixtures.filter { !it.isLive }.map { it.eventId }.toSet()
        return (kept - finished) + fixtures.filter { it.isLive }.associate { it.eventId to reading(it, asOfMs(it)) }
    }

    /** [goal] to alert now, if any, and the [readings] to compare with next time. */
    data class Check(val goal: Goal?, val readings: Map<String, Reading>)

    /**
     * One answer against the [previous] readings. A goal found while the app is off screen
     * ([onScreen] false) is neither alerted nor recorded: the first check after coming back finds
     * it again, and alerts it only if it is still recent.
     */
    fun check(
        fixtures: List<FootballFixture>,
        previous: Map<String, Reading>,
        asOfMs: (FootballFixture) -> Long,
        nowMs: Long,
        alertsOn: Boolean,
        onScreen: Boolean,
        skip: (FootballFixture) -> Boolean = { false }
    ): Check {
        val goal = if (alertsOn) findGoal(fixtures, previous, asOfMs, nowMs, skip) else null
        if (goal != null && !onScreen) return Check(null, previous)
        return Check(goal, nextReadings(fixtures, previous, asOfMs, nowMs))
    }

    fun canReplay(replayFromMs: Long, nowMs: Long): Boolean =
        replayFromMs > 0L && replayFromMs < nowMs && nowMs - replayFromMs <= MAX_REPLAY_AGE_MS
}

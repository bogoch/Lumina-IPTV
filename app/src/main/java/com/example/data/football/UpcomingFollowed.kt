package com.example.data.football

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** "My teams" on a day none of them plays: each team's next match in the days ahead. */
object UpcomingFollowed {
    const val DAYS_AHEAD = 6

    /**
     * The first match still to start of every followed team, by kickoff. A match two followed
     * teams play, or one that came from two sources, is listed once; a called-off one never.
     */
    fun nextPerTeam(fixtures: List<FootballFixture>, followedTeams: Set<String>, nowMs: Long): List<FootballFixture> {
        val calledOff = fixtures.filter { it.calledOff }.map(MatchIdentity::of)
        val ahead = fixtures
            .filter { fx ->
                fx.isUpcoming && !fx.calledOff && fx.kickoffMs > nowMs &&
                    calledOff.none { it.isSameMatch(MatchIdentity.of(fx)) }
            }
            .sortedBy { it.kickoffMs }
        val picked = followedTeams
            .mapNotNull { team -> ahead.firstOrNull { FootballDirectory.matchesFollowedTeam(it, setOf(team)) } }
            .sortedBy { it.kickoffMs }
        return picked.fold(emptyList()) { list, fx ->
            if (list.any { it.eventId == fx.eventId || MatchIdentity.of(it).isSameMatch(MatchIdentity.of(fx)) }) list
            else list + fx
        }
    }

    /** The day of a match as a row shows it, in the device's time zone: "מחר", or weekday and date. */
    fun dayLabel(kickoffMs: Long, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): String {
        fun calendar(ms: Long) = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = ms }
        fun dayNumber(c: Calendar) = TimeUnit.MILLISECONDS.toDays(
            // Calendar dates counted in UTC, where every day is 24 hours long.
            Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
                clear()
                set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        )
        val day = calendar(kickoffMs)
        return when (dayNumber(day) - dayNumber(calendar(nowMs))) {
            0L -> "היום"
            1L -> "מחר"
            else -> {
                val weekday = listOf("א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "שבת")[day.get(Calendar.DAY_OF_WEEK) - 1]
                val name = if (weekday == "שבת") weekday else "יום $weekday"
                "$name\n${day.get(Calendar.DAY_OF_MONTH)}.${day.get(Calendar.MONTH) + 1}"
            }
        }
    }
}

/** The matches found ahead; [failed] when some of them could not be read. */
data class UpcomingDays(val fixtures: List<FootballFixture>, val failed: Boolean = false)

/**
 * The matches of the coming [UpcomingFollowed.DAYS_AHEAD] days, kept in memory for a few hours.
 * Days load one after another; a cancelled or partly failed load is not kept.
 */
class UpcomingDaysCache(private val clock: () -> Long = System::currentTimeMillis) {
    private class Entry(val leagues: Set<String>, val day: Int, val atMs: Long, val fixtures: List<FootballFixture>)

    private var entry: Entry? = null

    suspend fun load(leagues: Set<String>, loadDay: suspend (Int) -> FootballApiClient.ScoreboardDay): UpcomingDays {
        val now = clock()
        val today = Calendar.getInstance().apply { timeInMillis = now }
            .let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
        entry?.takeIf { it.leagues == leagues && it.day == today && now - it.atMs in 0 until KEEP_MS }
            ?.let { return UpcomingDays(it.fixtures) }
        val all = ArrayList<FootballFixture>()
        var failed = false
        for (offset in 1..UpcomingFollowed.DAYS_AHEAD) {
            currentCoroutineContext().ensureActive()
            val day = loadDay(offset)
            all += day.fixtures
            failed = failed || day.failed
        }
        if (!failed) entry = Entry(leagues, today, now, all)
        return UpcomingDays(all, failed)
    }

    private companion object {
        const val KEEP_MS = 3 * 60 * 60_000L
    }
}

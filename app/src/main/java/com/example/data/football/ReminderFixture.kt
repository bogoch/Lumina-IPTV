package com.example.data.football

import com.example.data.local.ScheduledReminderRecord
import java.util.Calendar

/** Finds, or rebuilds, the match a reminder is about when the loaded lists don't have it. */
object ReminderFixture {
    private const val MATCH_LENGTH_MS = 150 * 60_000L

    /** The leagues to ask for the match: its own when known, otherwise the followed ones. */
    fun leaguesFor(record: ScheduledReminderRecord, followed: Set<String>): Set<String> =
        leagueSlug(record)?.let { setOf(it) } ?: followed

    private fun leagueSlug(record: ScheduledReminderRecord): String? =
        FootballDirectory.supportedLeagues.firstOrNull { it.nameHe == record.channelName.trim() }?.slug

    /** Calendar days from today to the match. */
    fun dayOffset(startMs: Long, nowMs: Long): Int {
        fun noon(ms: Long) = Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.round((noon(startMs) - noon(nowMs)) / (24 * 3_600_000.0)).toInt()
    }

    /**
     * The match as the reminder itself describes it (teams, competition, kickoff), enough to look
     * for its channel in the guide. Null when the title is not "home - away".
     */
    fun fromRecord(record: ScheduledReminderRecord, nowMs: Long): FootballFixture? {
        if (!record.isFootballFixture) return null
        val teams = record.programTitle.split(" - ").map { it.trim() }
        if (teams.size != 2 || teams.any { it.isEmpty() }) return null
        return FootballFixture(
            eventId = record.streamId.removePrefix("fix_"),
            leagueSlug = leagueSlug(record).orEmpty(),
            leagueNameHe = record.channelName,
            homeTeam = teams[0],
            awayTeam = teams[1],
            homeLogo = "",
            awayLogo = "",
            homeScore = "",
            awayScore = "",
            statusState = when {
                nowMs < record.startTimeMs -> MatchStatusState.PRE
                nowMs < record.startTimeMs + MATCH_LENGTH_MS -> MatchStatusState.IN
                else -> MatchStatusState.POST
            },
            statusDetail = "",
            kickoffMs = record.startTimeMs
        )
    }
}

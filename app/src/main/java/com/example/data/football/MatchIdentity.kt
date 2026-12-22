package com.example.data.football

import com.example.data.local.ScheduledReminderRecord
import kotlin.math.abs

/**
 * What makes two entries the same match when their sources use different event ids (TheSportsDB in
 * the background, Highlightly when the hub is open): competition, kickoff and team names.
 */
class MatchIdentity(league: String, home: String, away: String, val kickoffMs: Long) {
    val league: String = league.trim()
    private val home: String by lazy { teamKey(home) }
    private val away: String by lazy { teamKey(away) }

    /**
     * Same competition, kickoff within a few minutes, and the same teams. One team is enough when
     * the other's spelling is unknown (a team never plays two matches at once), but not when the
     * others are two different known clubs.
     */
    fun isSameMatch(other: MatchIdentity): Boolean {
        if (abs(kickoffMs - other.kickoffMs) > KICKOFF_TOLERANCE_MS || league != other.league) return false
        val sameHome = home == other.home
        val sameAway = away == other.away
        return when {
            sameHome && sameAway -> true
            sameHome -> !(isKnown(away) && isKnown(other.away))
            sameAway -> !(isKnown(home) && isKnown(other.home))
            else -> false
        }
    }

    /** Same competition and both teams, with a kickoff that may have moved by up to [withinMs]. */
    fun isSameTeams(other: MatchIdentity, withinMs: Long): Boolean =
        abs(kickoffMs - other.kickoffMs) <= withinMs && league == other.league && home == other.home && away == other.away

    /** Saved with the reminders the app already set; ends with the start time like the other keys. */
    val seenKey: String get() = "$SEEN_PREFIX$league::$home::$away::$kickoffMs"

    companion object {
        const val KICKOFF_TOLERANCE_MS = 10 * 60_000L
        private const val SEEN_PREFIX = "match::"
        private val knownClubs: Set<String> by lazy { TeamNames.entries.mapTo(HashSet()) { it.hebrew.first() } }

        private fun isKnown(teamKey: String) = teamKey in knownClubs

        /** The club's Hebrew name when it is in the table, otherwise the normalised name itself. */
        private fun teamKey(name: String): String = TeamNames.normalize(name).let { normalized ->
            if (normalized in knownClubs) normalized
            else TeamNames.entriesFor(name).firstOrNull()?.hebrew?.first() ?: normalized
        }

        fun of(fixture: FootballFixture) =
            MatchIdentity(fixture.leagueNameHe, fixture.homeTeam, fixture.awayTeam, fixture.kickoffMs)

        /** From a match reminder ("home - away", competition as the channel). Null for anything else. */
        fun ofReminder(streamId: String, channelName: String, title: String, startMs: Long): MatchIdentity? {
            if (!streamId.startsWith("fix_")) return null
            val teams = title.split(" - ")
            if (teams.size != 2 || teams.any { it.isBlank() }) return null
            return MatchIdentity(channelName, teams[0], teams[1], startMs)
        }

        fun of(record: ScheduledReminderRecord): MatchIdentity? =
            ofReminder(record.streamId, record.channelName, record.programTitle, record.startTimeMs)

        fun fromSeenKey(key: String): MatchIdentity? {
            if (!key.startsWith(SEEN_PREFIX)) return null
            val parts = key.removePrefix(SEEN_PREFIX).split("::")
            if (parts.size != 4) return null
            return MatchIdentity(parts[0], parts[1], parts[2], parts[3].toLongOrNull() ?: return null)
        }
    }
}

/** This reminder is for [fixture], whichever source either of them came from. */
fun ScheduledReminderRecord.isFor(fixture: FootballFixture): Boolean =
    (streamId == "fix_${fixture.eventId}" && startTimeMs == fixture.kickoffMs) ||
        MatchIdentity.of(this)?.isSameMatch(MatchIdentity.of(fixture)) == true

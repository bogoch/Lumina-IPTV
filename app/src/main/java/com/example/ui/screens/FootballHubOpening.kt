package com.example.ui.screens

import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture

/** What the football hub shows first: which tab, and which match the TV remote starts on. */
internal object FootballHubOpening {
    const val TAB_FIXTURES = 0
    const val TAB_MY_TEAMS = 1

    /** "My teams" when one of them plays today, otherwise all the matches. */
    fun tab(myTeamFixtures: List<FootballFixture>, dayOffset: Int): Int =
        if (dayOffset == 0 && myTeamFixtures.any { !it.calledOff }) TAB_MY_TEAMS else TAB_FIXTURES

    /** [shown] in screen order: a followed team's live match, any live match, the next one to start, or none. */
    fun firstFocus(shown: List<FootballFixture>, followedTeams: Set<String>): String? {
        val live = shown.filter { it.isLive }
        val match = live.firstOrNull { FootballDirectory.matchesFollowedTeam(it, followedTeams) }
            ?: live.firstOrNull()
            ?: shown.filter { it.isUpcoming && !it.calledOff }.minByOrNull { it.kickoffMs }
        return match?.eventId
    }

    /** Position of match [eventId] in the "all matches" list, where every league starts with a title row. */
    fun rowInLeagues(leagues: Collection<List<FootballFixture>>, eventId: String): Int {
        var row = 0
        for (matches in leagues) {
            val at = matches.indexOfFirst { it.eventId == eventId }
            if (at >= 0) return row + 1 + at
            row += 1 + matches.size
        }
        return 0
    }
}

package com.example.ui.screens

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchStatusState.IN
import com.example.data.football.MatchStatusState.POST
import com.example.data.football.MatchStatusState.PRE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FootballHubOpeningTest {

    private fun fx(id: String, home: String, state: MatchStatusState, kickoff: Long = 0L, calledOff: Boolean = false) =
        FootballFixture(id, "l", "ליגה", home, "Other", "", "", "", "", state, "", kickoff, calledOff = calledOff)

    private val mine = setOf("Juventus")

    @Test
    fun opensOnMyTeamsOnlyWhenTheyPlayToday() {
        val match = fx("1", "Juventus", PRE)
        assertEquals(FootballHubOpening.TAB_MY_TEAMS, FootballHubOpening.tab(listOf(match), dayOffset = 0))
        assertEquals(FootballHubOpening.TAB_FIXTURES, FootballHubOpening.tab(listOf(match), dayOffset = 1))
        assertEquals(FootballHubOpening.TAB_FIXTURES, FootballHubOpening.tab(emptyList(), dayOffset = 0))
        assertEquals(FootballHubOpening.TAB_FIXTURES, FootballHubOpening.tab(listOf(match.copy(calledOff = true)), dayOffset = 0))
    }

    @Test
    fun remoteStartsOnTheFollowedLiveMatchThenLiveThenNext() {
        val done = fx("done", "A", POST)
        val soon = fx("soon", "Juventus", PRE, 500)
        val sooner = fx("sooner", "B", PRE, 400)
        val off = fx("off", "C", PRE, 100, calledOff = true)
        val live = fx("live", "D", IN)
        val myLive = fx("mylive", "Juventus", IN)
        assertEquals("mylive", FootballHubOpening.firstFocus(listOf(done, live, soon, myLive), mine))
        assertEquals("live", FootballHubOpening.firstFocus(listOf(done, soon, live), mine))
        assertEquals("sooner", FootballHubOpening.firstFocus(listOf(done, off, soon, sooner), mine))
        assertNull(FootballHubOpening.firstFocus(listOf(done, off), mine))
        assertNull(FootballHubOpening.firstFocus(emptyList(), mine))
    }

    @Test
    fun rowCountsTheLeagueTitles() {
        val leagues = listOf(listOf(fx("a", "A", PRE), fx("b", "B", PRE)), listOf(fx("c", "C", PRE)))
        assertEquals(listOf(1, 2, 4), listOf("a", "b", "c").map { FootballHubOpening.rowInLeagues(leagues, it) })
        assertEquals(0, FootballHubOpening.rowInLeagues(leagues, "gone"))
    }
}

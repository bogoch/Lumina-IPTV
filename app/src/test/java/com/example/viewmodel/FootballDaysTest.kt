package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import org.junit.Assert.assertEquals
import org.junit.Test

class FootballDaysTest {
    private fun match(id: String) = FootballFixture(
        eventId = id, leagueSlug = "eng.1", leagueNameHe = "פרמייר ליג", homeTeam = "H$id", awayTeam = "A$id",
        homeLogo = "", awayLogo = "", homeScore = "0", awayScore = "0", statusState = MatchStatusState.IN,
        statusDetail = "", kickoffMs = 0L
    )

    private val today = listOf(match("today"))
    private val tomorrow = listOf(match("tomorrow"))

    @Test
    fun backgroundCheckFollowsTodayWhileTheHubIsOnAnotherDay() {
        val days = FootballDays()
        days.publish(0, today)
        days.select(1)
        days.publish(1, tomorrow)
        assertEquals(today, days.today.value)

        val goal = listOf(match("today").copy(homeScore = "1"))
        days.publish(0, goal)
        assertEquals(goal, days.today.value)
        assertEquals(1, days.selectedDay.value)
        assertEquals(tomorrow, days.shown.value)
    }

    @Test
    fun backgroundCheckAlsoRefreshesTheHubWhenItShowsToday() {
        val days = FootballDays()
        days.publish(0, today)
        assertEquals(today, days.shown.value)
    }
}

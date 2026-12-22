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
    private val yesterday = listOf(match("yesterday"))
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
    fun aLateAnswerForAnotherDayIsNotShownUnderTheSelectedTab() {
        val days = FootballDays()
        days.publish(0, today)
        days.select(1)
        days.select(-1)
        days.publish(-1, yesterday)
        days.publish(1, tomorrow)
        assertEquals(yesterday, days.shown.value)
    }

    @Test
    fun switchingDaysNeverLeavesThePreviousDaysMatchesUnderTheNewTab() {
        val days = FootballDays()
        days.publish(0, today)
        days.select(1)
        assertEquals(emptyList<FootballFixture>(), days.shown.value)
        days.publish(1, tomorrow)
        days.select(1)
        assertEquals(tomorrow, days.shown.value)
        days.select(0)
        assertEquals(today, days.shown.value)
    }

    @Test
    fun yesterdaysListsLeaveAfterMidnight() {
        var now = java.util.Calendar.getInstance().apply { clear(); set(2026, 11, 31, 23, 59) }.timeInMillis
        val days = FootballDays { now }
        days.publish(0, today)
        val startedOn = days.date()
        assertEquals(false, days.dropOld())
        now += 2 * 60_000L
        days.publish(0, tomorrow, loadedOn = startedOn)
        assertEquals("a load that crossed midnight is ignored", today, days.today.value)
        assertEquals(true, days.dropOld())
        assertEquals(emptyList<FootballFixture>(), days.today.value + days.shown.value)
        assertEquals("reported once", false, days.dropOld())
        days.publish(0, tomorrow)
        assertEquals(tomorrow, days.today.value)
    }

    @Test
    fun backgroundCheckAlsoRefreshesTheHubWhenItShowsToday() {
        val days = FootballDays()
        days.publish(0, today)
        assertEquals(today, days.shown.value)
    }
}

package com.example.data.football

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalAlertsTest {

    private val t0 = 1_800_000_000_000L

    private fun fx(
        id: String = "1",
        home: String = "0",
        away: String = "0",
        state: MatchStatusState = MatchStatusState.IN
    ) = FootballFixture(
        eventId = id, leagueSlug = "eng.1", leagueNameHe = "", homeTeam = "A", awayTeam = "B",
        homeLogo = "", awayLogo = "", homeScore = home, awayScore = away, statusState = state,
        statusDetail = "", kickoffMs = t0 - 3_600_000L
    )

    @Test
    fun `goal between two close readings replays from before the last old-score reading`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val goal = GoalAlerts.findGoal(listOf(fx(away = "1")), prev, { t0 + 20_000L }, t0 + 21_000L)
        assertNotNull(goal)
        assertFalse(goal!!.homeScored)
        assertEquals(t0 - GoalAlerts.SOURCE_LAG_MS, goal.replayFromMs)
    }

    @Test
    fun `a score that jumps after a long gap is old news`() {
        // A cached source refreshed only after minutes: the goal could be from any time in between.
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val late = t0 + GoalAlerts.MAX_UNCERTAIN_MS + 1
        assertNull(GoalAlerts.findGoal(listOf(fx(home = "1")), prev, { late }, late))
    }

    @Test
    fun `stale data that only now reaches the app is not alerted`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val goal = GoalAlerts.findGoal(listOf(fx(home = "1")), prev, { t0 + 20_000L }, t0 + 20_000L + GoalAlerts.MAX_UNCERTAIN_MS + 1)
        assertNull(goal)
    }

    @Test
    fun `skipped match (the one being watched) gives no alert, and skip is asked only on a goal`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0), "2" to GoalAlerts.Reading(0, 0, t0))
        val asked = mutableListOf<String>()
        val goal = GoalAlerts.findGoal(
            listOf(fx("1", home = "1"), fx("2")), prev, { t0 + 20_000L }, t0 + 20_000L
        ) { asked += it.eventId; it.eventId == "1" }
        assertNull(goal)
        assertEquals(listOf("1"), asked)
    }

    @Test
    fun `no previous reading, no alert`() {
        assertNull(GoalAlerts.findGoal(listOf(fx(home = "2")), emptyMap(), { t0 }, t0))
    }

    @Test
    fun `a league missing from one answer keeps its last reading`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val next = GoalAlerts.nextReadings(listOf(fx("2", home = "1")), prev, { t0 + 20_000L }, t0 + 20_000L)
        assertEquals(GoalAlerts.Reading(0, 0, t0), next["1"])
        assertEquals(GoalAlerts.Reading(1, 0, t0 + 20_000L), next["2"])
        // So a goal it shows on the next answer is still caught.
        val goal = GoalAlerts.findGoal(listOf(fx("1", home = "1")), next, { t0 + 40_000L }, t0 + 40_000L)
        assertNotNull(goal)
        assertTrue(goal!!.homeScored)
    }

    @Test
    fun `old and finished readings are dropped`() {
        val prev = mapOf(
            "old" to GoalAlerts.Reading(0, 0, t0 - GoalAlerts.KEEP_MS - 1),
            "done" to GoalAlerts.Reading(2, 1, t0)
        )
        val next = GoalAlerts.nextReadings(listOf(fx("done", "2", "1", MatchStatusState.POST)), prev, { t0 }, t0)
        assertTrue(next.isEmpty())
    }

    @Test
    fun `a goal found off screen waits for the return, and only while it is recent`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val scored = listOf(fx(home = "1"))
        fun check(readings: Map<String, GoalAlerts.Reading>, at: Long, onScreen: Boolean) =
            GoalAlerts.check(scored, readings, { at }, at, alertsOn = true, onScreen = onScreen)

        val away = check(prev, t0 + 20_000L, onScreen = false)
        assertNull(away.goal)
        assertEquals(prev, away.readings)
        assertNotNull(check(away.readings, t0 + 60_000L, onScreen = true).goal)

        val late = check(away.readings, t0 + GoalAlerts.MAX_UNCERTAIN_MS + 1, onScreen = true)
        assertNull(late.goal)
        assertEquals(1, late.readings["1"]?.home)
    }

    @Test
    fun `a goal on screen is alerted once, and with alerts off only recorded`() {
        val prev = mapOf("1" to GoalAlerts.Reading(0, 0, t0))
        val scored = listOf(fx(home = "1"))
        val at = t0 + 20_000L
        val first = GoalAlerts.check(scored, prev, { at }, at, alertsOn = true, onScreen = true)
        assertNotNull(first.goal)
        assertNull(GoalAlerts.check(scored, first.readings, { at }, at, alertsOn = true, onScreen = true).goal)
        val off = GoalAlerts.check(scored, prev, { at }, at, alertsOn = false, onScreen = true)
        assertNull(off.goal)
        assertEquals(first.readings, off.readings)
    }

    @Test
    fun `replay only from the recent archive`() {
        assertTrue(GoalAlerts.canReplay(t0 - 120_000L, t0))
        assertFalse(GoalAlerts.canReplay(0L, t0))
        assertFalse(GoalAlerts.canReplay(t0 + 1, t0))
        assertFalse(GoalAlerts.canReplay(t0 - GoalAlerts.MAX_REPLAY_AGE_MS - 1, t0))
    }
}

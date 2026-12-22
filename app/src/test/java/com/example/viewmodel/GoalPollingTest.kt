package com.example.viewmodel

import com.example.data.football.FootballApiClient
import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoalPollingTest {

    @Test
    fun `checks on every tick on screen, stops off screen, and checks at once on return`() = runTest {
        val alert = MutableStateFlow<String?>(null)
        val shown = alert.asStateFlow()
        val loads = mutableListOf<Long>()
        // The way the shell collects it: through the read-only view.
        var shell = launch { shown.collect {} }
        val poll = launch { pollGoals(20_000L, alert.subscriptionCount, { true }) { loads += currentTime } }
        advanceTimeBy(40_001L)
        assertEquals(listOf(20_000L, 40_000L), loads)

        shell.cancel()
        advanceTimeBy(300_000L)
        assertEquals(2, loads.size)

        shell = launch { shown.collect {} }
        runCurrent()
        assertEquals(listOf(20_000L, 40_000L, 340_001L), loads)
        advanceTimeBy(20_001L)
        assertEquals(4, loads.size)
        shell.cancel()
        poll.cancel()
    }

    @Test
    fun `ends when the channel is no longer watched`() = runTest {
        var watching = true
        var loads = 0
        val poll = launch { pollGoals(20_000L, MutableStateFlow(1), { watching }) { loads++; watching = false } }
        advanceTimeBy(100_000L)
        assertEquals(1, loads)
        assertTrue(poll.isCompleted)
    }

    private fun answer(failed: Boolean = false, fixtures: Int = 1) = List(fixtures) {
        FootballFixture(
            eventId = "$it", leagueSlug = "eng.1", leagueNameHe = "", homeTeam = "A", awayTeam = "B", homeLogo = "",
            awayLogo = "", homeScore = "0", awayScore = "0", statusState = MatchStatusState.IN, statusDetail = "", kickoffMs = 0L
        )
    }.let { FootballApiClient.ScoreboardDay(it, it, failed) }

    @Test
    fun `an earlier request answered after a later one is old`() {
        val answers = NewestAnswer()
        val slow = answers.start()
        val quick = answers.start()
        assertFalse(answers.isOld(quick))
        answers.accept(quick, answer())
        assertTrue(answers.isOld(slow))
        answers.accept(slow, answer())
        assertTrue(answers.isOld(slow))
        assertFalse(answers.isOld(answers.start()))
    }

    @Test
    fun `a later answer that is empty or partly failed does not make an earlier one old`() {
        for (later in listOf(null, answer(fixtures = 0), answer(failed = true))) {
            val answers = NewestAnswer()
            val slow = answers.start()
            answers.accept(answers.start(), later)
            assertFalse(answers.isOld(slow))
        }
    }
}

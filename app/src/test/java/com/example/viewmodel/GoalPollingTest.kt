package com.example.viewmodel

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

    @Test
    fun `an earlier request answered after a later one is old`() {
        val answers = NewestAnswer()
        val slow = answers.start()
        val quick = answers.start()
        assertFalse(answers.isOld(quick))
        answers.accept(quick)
        assertTrue(answers.isOld(slow))
        answers.accept(slow)
        assertTrue(answers.isOld(slow))
        assertFalse(answers.isOld(answers.start()))
    }

    @Test
    fun `a later request that brought nothing does not make an earlier answer old`() {
        val answers = NewestAnswer()
        val slow = answers.start()
        answers.start()
        assertFalse(answers.isOld(slow))
    }
}

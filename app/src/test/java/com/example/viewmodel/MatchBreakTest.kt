package com.example.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchBreakTest {
    private val sec = 1_000L
    private val min = 60_000L
    private val sport5 = BreakTarget("p1", "5", "ספורט 5")
    private val home = Watching.Channel("5")
    private val news = Watching.Channel("12")

    /** On sport 5 at time 0, about to leave. */
    private fun atHome() = MatchBreak().apply { onWatching(home) }

    private fun away(minutes: Int = 3) = atHome().apply {
        startTimer(sport5, minutes, 0L)
        onWatching(news)
    }

    private fun awayAtHalfTime(startedAt: Long = 0L) = atHome().apply {
        startHalfTime(sport5, "m1", startedAt, 0L)
        onWatching(news)
    }

    @Test
    fun timeUpShowsTheCardThenReturnsOnce() {
        val b = away()
        assertNull(b.tick(3 * min - 1))
        assertFalse(b.isReturning)
        assertNull(b.tick(3 * min))
        assertTrue(b.isReturning)
        assertEquals(10, b.ui(3 * min)?.secondsLeft)
        assertNull(b.tick(3 * min + 10 * sec - 1))
        assertEquals(sport5, b.tick(3 * min + 10 * sec))
        assertFalse(b.isActive)
        assertNull(b.tick(3 * min + 11 * sec))
    }

    @Test
    fun theChipCountsDown() {
        val b = away()
        assertEquals(BreakUi(sport5, halfTime = false, returning = false, secondsLeft = 160, totalSeconds = 180, atHome = false), b.ui(20 * sec))
        assertEquals("rounded up, so 0:00 is never shown early", 160, b.ui(20 * sec + 1)?.secondsLeft)
        assertNull(MatchBreak().ui(0L))
    }

    @Test
    fun returnNowAndStay() {
        assertEquals(sport5, away().returnNow())
        val b = away()
        b.tick(3 * min)
        b.cancel()
        assertNull(b.tick(4 * min))
        assertNull(b.returnNow())
    }

    @Test
    fun comingBackByHandCancels() {
        val b = away()
        b.onWatching(home)
        assertFalse(b.isActive)
        assertNull(b.tick(10 * min))
    }

    @Test
    fun comingBackByHandWhileTheCardIsUpCancels() {
        val b = away()
        b.tick(3 * min)
        b.onWatching(home)
        assertNull(b.tick(4 * min))
    }

    @Test
    fun zappingOnKeepsTheBreak() {
        val b = away()
        b.onWatching(Watching.Channel("13"))
        b.onWatching(Watching.Other)
        b.tick(3 * min)
        assertEquals(sport5, b.tick(4 * min))
    }

    @Test
    fun neverLeavingEndsQuietly() {
        val b = atHome()
        b.startTimer(sport5, 2, 0L)
        b.onWatching(home)
        assertTrue(b.isActive)
        assertEquals(true, b.ui(0L)?.atHome)
        assertNull(b.tick(2 * min))
        assertFalse(b.isActive)
    }

    @Test
    fun closingThePlayerCancels() {
        val b = away()
        b.onWatching(Watching.Nothing)
        assertFalse(b.isActive)
    }

    @Test
    fun anotherProviderCancelsButALoadingAccountDoesNot() {
        val b = away()
        b.onProvider(null)
        b.onProvider("p1")
        assertTrue(b.isActive)
        b.onProvider("p2")
        assertFalse(b.isActive)
    }

    @Test
    fun aNewTimePickedWhileAwayKeepsTheChannel() {
        val b = away(minutes = 2)
        b.startTimer(sport5, 5, 1 * min)
        assertNull(b.tick(2 * min))
        assertFalse(b.isReturning)
        b.tick(6 * min)
        assertTrue(b.isReturning)
    }

    @Test
    fun backupBeforeLeavingBecomesTheChannelToReturnTo() {
        val backup = BreakTarget("p1", "55", "ספורט 5 גיבוי")
        val b = atHome()
        b.startTimer(sport5, 2, 0L)
        b.onBackupSource("5", backup)
        b.onWatching(Watching.Channel("55"))
        assertEquals(true, b.ui(0L)?.atHome)
        b.onWatching(news)
        assertEquals(backup, b.returnNow())
    }

    @Test
    fun backupOfAnotherChannelWhileAwayChangesNothing() {
        val b = away()
        b.onBackupSource("12", BreakTarget("p1", "121", "קשת גיבוי"))
        b.onWatching(Watching.Channel("121"))
        assertEquals(sport5, b.returnNow())
    }

    @Test
    fun nothingHappensInTheBackgroundAndTheCountdownStartsOnReturn() {
        val b = away()
        b.onBackground()
        assertNull(b.tick(3 * min))
        assertNull(b.tick(5 * min))
        assertFalse(b.isReturning)
        b.onForeground(6 * min)
        assertNull(b.tick(6 * min))
        assertEquals(10, b.ui(6 * min)?.secondsLeft)
        assertEquals(sport5, b.tick(6 * min + 10 * sec))
    }

    @Test
    fun aCountdownCutByTheBackgroundStartsOver() {
        val b = away()
        b.tick(3 * min)
        b.onBackground()
        assertNull(b.tick(4 * min))
        b.onForeground(5 * min)
        assertNull("no switch the moment the app opens", b.tick(5 * min))
        assertEquals(10, b.ui(5 * min)?.secondsLeft)
        assertEquals(sport5, b.tick(5 * min + 10 * sec))
    }

    @Test
    fun aReturnLongPastIsDropped() {
        val b = away()
        b.onBackground()
        b.onForeground(3 * min + MatchBreak.GIVE_UP_MS + 1)
        assertNull(b.tick(3 * min + MatchBreak.GIVE_UP_MS + 1))
        assertFalse(b.isActive)
    }

    @Test
    fun waitsForTheReminderCard() {
        val b = away()
        b.tick(3 * min, cardAllowed = false)
        assertFalse(b.isReturning)
        assertEquals(0, b.ui(3 * min + 5 * sec)?.secondsLeft)
        b.tick(3 * min + 12 * sec, cardAllowed = true)
        assertTrue(b.isReturning)
        assertEquals(10, b.ui(3 * min + 12 * sec)?.secondsLeft)
    }

    @Test
    fun theSecondHalfBringsBack() {
        val b = awayAtHalfTime()
        assertEquals("m1", b.awaitedMatchId)
        assertNull(b.ui(min)?.secondsLeft)
        b.onMatch("m1", halfTime = true, live = true, nowMs = 13 * min)
        b.tick(13 * min)
        assertFalse(b.isReturning)
        b.onMatch("other", halfTime = false, live = true, nowMs = 14 * min)
        b.tick(14 * min)
        assertFalse(b.isReturning)
        b.onMatch("m1", halfTime = false, live = true, nowMs = 14 * min)
        b.tick(14 * min)
        assertTrue(b.isReturning)
        assertNull(b.awaitedMatchId)
        assertEquals(sport5, b.tick(14 * min + 10 * sec))
    }

    @Test
    fun withoutReadingsTheClockBringsBack() {
        val b = awayAtHalfTime(startedAt = -2 * min)
        b.tick(14 * min - 1)
        assertFalse(b.isReturning)
        b.tick(14 * min)
        assertTrue(b.isReturning)
    }

    @Test
    fun aLongHalfTimeIsWaitedForButNotForever() {
        val b = awayAtHalfTime()
        b.onMatch("m1", halfTime = true, live = true, nowMs = 16 * min)
        b.tick(16 * min)
        assertFalse(b.isReturning)
        b.onMatch("m1", halfTime = true, live = true, nowMs = 20 * min)
        b.tick(20 * min)
        assertTrue(b.isReturning)
    }

    @Test
    fun aMatchThatEndsAtTheBreakCancels() {
        val b = awayAtHalfTime()
        b.onMatch("m1", halfTime = false, live = false, nowMs = 5 * min)
        assertFalse(b.isActive)
    }

    @Test
    fun acceptingHalfTimeAndStayingEndsQuietly() {
        val b = atHome()
        b.startHalfTime(sport5, "m1", 0L, 0L)
        b.onMatch("m1", halfTime = false, live = true, nowMs = 15 * min)
        assertNull(b.tick(15 * min))
        assertFalse(b.isActive)
    }

    @Test
    fun switchingFromHalfTimeToATimerForgetsTheMatch() {
        val b = awayAtHalfTime()
        b.startTimer(sport5, 2, min)
        assertNull(b.awaitedMatchId)
        b.onMatch("m1", halfTime = false, live = true, nowMs = min)
        b.tick(min)
        assertFalse(b.isReturning)
        b.tick(3 * min)
        assertTrue(b.isReturning)
    }
}

package com.example.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveStallWatchdogTest {

    private val dog = LiveStallWatchdog(stallMs = 18_000L)
    private var now = 1_000_000L
    private var position = 0L

    /** One look per second. Returns how many times a freeze was reported. */
    private fun watch(seconds: Int, advancing: Boolean, shouldPlay: Boolean = true): Int {
        var reports = 0
        repeat(seconds) {
            now += 1_000L
            if (advancing) position += 1_000L
            if (dog.isStalled(shouldPlay, isPlaying = advancing, positionMs = position, nowMs = now)) reports++
        }
        return reports
    }

    @Test
    fun aFrozenStreamIsReportedOnceAfterTheLimit() {
        assertEquals(0, watch(30, advancing = true))
        assertEquals(0, watch(17, advancing = false))
        assertEquals(1, watch(1, advancing = false))
        // The player is idle until the retry loads again: nothing more is reported.
        assertEquals(0, watch(60, advancing = false, shouldPlay = false))
    }

    @Test
    fun aRetryThatHangsIsReportedAgain() {
        watch(30, advancing = true)
        assertEquals(1, watch(18, advancing = false))
        watch(2, advancing = false, shouldPlay = false)
        assertEquals(0, watch(50, advancing = false))
        assertEquals(1, watch(1, advancing = false))
    }

    @Test
    fun aSlowReloadThatStartsPlayingIsNotCutOff() {
        watch(30, advancing = true)
        assertEquals(1, watch(18, advancing = false))
        watch(2, advancing = false, shouldPlay = false)
        assertEquals(0, watch(25, advancing = false))
        assertEquals(0, watch(5, advancing = true))
        // Playing again: the short limit is back.
        assertEquals(1, watch(18, advancing = false))
    }

    @Test
    fun shortBufferingAndSlowFirstLoadAreNotFreezes() {
        assertEquals(0, watch(60, advancing = false)) // never played yet
        watch(5, advancing = true)
        assertEquals(0, watch(15, advancing = false))
        assertEquals(0, watch(5, advancing = true))
        assertEquals(0, watch(15, advancing = false))
    }

    @Test
    fun pausedOrBackgroundTimeDoesNotCount() {
        watch(10, advancing = true)
        assertEquals(0, watch(600, advancing = false, shouldPlay = false))
        assertEquals(0, watch(17, advancing = false))
    }

    @Test
    fun aNewStreamStartsOver() {
        watch(30, advancing = true)
        dog.reset()
        assertEquals(0L, dog.lastPlayedMs)
        assertEquals(0, watch(60, advancing = false))
    }

    @Test
    fun frozenTimeDoesNotCountAsSteadyPlayback() {
        val readySince = now
        watch(3, advancing = true)
        assertEquals(1, watch(18, advancing = false))
        assertFalse(StreamErrorPolicy.wasSteady(readySince, dog.lastPlayedMs))
        assertTrue(StreamErrorPolicy.wasSteady(readySince, readySince + 10_000L))
        assertFalse(StreamErrorPolicy.wasSteady(0L, now))
    }

    @Test
    fun rejoiningTheLiveWindowIsBounded() {
        val rejoins = LiveWindowRejoins()
        assertTrue(rejoins.allow(0L))
        assertTrue(rejoins.allow(1_000L))
        assertTrue(rejoins.allow(2_000L))
        assertFalse(rejoins.allow(3_000L))
        assertTrue(rejoins.allow(60_000L))
        assertFalse(rejoins.allow(60_500L))
        rejoins.reset()
        assertTrue(rejoins.allow(60_600L))
    }

    private fun retry(
        live: Boolean = true, auto: Boolean = true, permanent: Boolean = false,
        attempts: Int = 0, failures: Int = 1, backup: Boolean = false
    ) = StreamErrorPolicy.shouldRetry(live, auto, permanent, attempts, failures, backup)

    @Test
    fun retryOrGiveUp() {
        assertTrue(retry())
        assertFalse(retry(live = false))
        assertFalse(retry(auto = false))
        assertTrue(retry(permanent = true, attempts = 2))
        assertFalse(retry(permanent = true, attempts = 3))
        assertTrue(retry(attempts = 6, failures = 6, backup = true))
        assertFalse(retry(attempts = 6, failures = 7, backup = true))
        assertTrue(retry(attempts = 500, failures = 500, backup = false))
    }
}

package com.example.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshRateMatchTest {
    private fun hd(id: Int, rate: Float) = RefreshMode(id, 1920, 1080, rate)

    private val hd60 = hd(1, 60f)
    private val hd50 = hd(2, 50f)
    private val hd24 = hd(3, 24f)
    private val modes = listOf(
        hd60, hd50, hd24, hd(4, 25f), hd(5, 30f), hd(6, 59.94f), hd(7, 23.976f),
        RefreshMode(8, 3840, 2160, 50f), RefreshMode(9, 1280, 720, 50f)
    )

    private fun pick(current: RefreshMode, fps: Float, from: List<RefreshMode> = modes) =
        RefreshRateMatch.pick(current, from, fps)?.id

    @Test
    fun goesToAMultipleOfTheStreamsRate() {
        assertEquals(2, pick(hd60, 25f))
        assertEquals(2, pick(hd60, 50f))
        assertEquals(1, pick(hd50, 30f))
        assertEquals(1, pick(hd50, 60f))
        assertEquals(3, pick(hd60, 24f))
        assertEquals(10, pick(hd60, 24f, modes + hd(10, 48f)))
    }

    @Test
    fun theClosestOfTwoNearlyEqualRatesWins() {
        assertEquals(6, pick(hd50, 29.97f))
        assertEquals(7, pick(hd60, 23.976f))
    }

    @Test
    fun staysWhenTheScreenAlreadyFits() {
        assertNull(pick(hd60, 30f))
        assertNull(pick(hd60, 29.97f))
        assertNull(pick(hd50, 25f))
        assertNull(pick(hd(11, 100f), 25f))
    }

    @Test
    fun neverChangesResolutionAndStaysWhenNothingFits() {
        assertNull(pick(hd60, 25f, listOf(hd60, RefreshMode(8, 3840, 2160, 50f))))
        assertNull(pick(hd60, 0f))
        assertEquals(12, pick(hd60, 25f, listOf(hd60, hd(12, 100f))))
    }

    private fun measure(gapsUs: List<Long>): Float? {
        val meter = FrameRateMeter()
        var at = 5_000_000L
        meter.onFrame(at)
        gapsUs.forEach { at += it; meter.onFrame(at) }
        return meter.fps
    }

    @Test
    fun measuresTheRealFrameRate() {
        assertEquals(25f, measure(List(61) { 40_000L })!!, 0.01f)
        assertEquals(59.94f, measure(List(61) { if (it % 3 == 0) 16_684L else 16_683L })!!, 0.05f)
        assertNull(measure(List(30) { 40_000L }))
    }

    /** Frame times rounded to whole milliseconds, as MKV files store them. */
    private fun roundedGaps(fps: Double): List<Long> {
        val times = List(62) { i -> Math.round(i * 1000.0 / fps) * 1000L }
        return times.zipWithNext { a, b -> b - a }
    }

    @Test
    fun timesRoundedToMillisecondsStillGiveTheRealRate() {
        val film = measure(roundedGaps(23.976))!!
        assertEquals(23.976f, film, 0.03f)
        assertEquals(7, pick(hd60, film, modes - hd24))
        assertEquals(60f, measure(roundedGaps(60.0))!!, 0.1f)
        assertNull(pick(hd60, measure(roundedGaps(60.0))!!))
    }

    @Test
    fun droppedFramesAndJumpsDoNotChangeTheMeasure() {
        val gaps = List(80) { i -> if (i % 10 == 0) 80_000L else if (i == 33) -900_000L else if (i == 34) 5_000_000L else 40_000L }
        assertEquals(25f, measure(gaps)!!, 0.01f)
    }
}

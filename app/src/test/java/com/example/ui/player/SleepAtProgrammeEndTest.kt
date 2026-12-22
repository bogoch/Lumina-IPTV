package com.example.ui.player

import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepAtProgrammeEndTest {

    private val min = 60_000L
    private val now = 10_000 * min
    private fun programme(title: String, end: Long = now + 30 * min) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = "", startTimeMs = now - 30 * min, endTimeMs = end)

    @Test
    fun stopsAFewMinutesAfterTheProgramme() =
        assertEquals(now + 35 * min, SleepAtProgrammeEnd.stopAtMs(programme("חדשות הערב"), now))

    @Test
    fun aMatchGetsMoreTime() =
        assertEquals(now + 50 * min, SleepAtProgrammeEnd.stopAtMs(programme("ליגת האלופות: ריאל מדריד - ליברפול"), now))

    @Test
    fun hiddenWithoutGuideDataOrWhenTheProgrammeIsOver() {
        assertNull(SleepAtProgrammeEnd.stopAtMs(null, now))
        assertNull(SleepAtProgrammeEnd.stopAtMs(programme("חדשות הערב", end = now), now))
    }

    @Test
    fun countdownRoundsUpToWholeSeconds() {
        assertEquals(60, SleepAtProgrammeEnd.secondsUntil(now + min, now))
        assertEquals(2, SleepAtProgrammeEnd.secondsUntil(now + 1_001, now))
    }

    @Test
    fun aBrokenEndTimeStillCountsDownToAStop() {
        val day = 86_400_000L
        for (end in listOf(now + 3_000 * day, Long.MAX_VALUE)) {
            val stopAt = SleepAtProgrammeEnd.stopAtMs(programme("חדשות הערב", end = end), now)!!
            assertEquals(86_400, SleepAtProgrammeEnd.secondsUntil(stopAt, now))
            assertEquals(86_400 - 3_600, SleepAtProgrammeEnd.secondsUntil(stopAt, now + 60 * min))
            assertEquals(1, SleepAtProgrammeEnd.secondsUntil(stopAt, now + day))
        }
    }

    @Test
    fun aBrokenEndTimeStaysWithinADay() {
        assertEquals(86_400, SleepAtProgrammeEnd.secondsUntil(now + 3_000_000_000L * 1_000, now))
        assertEquals(86_400, SleepAtProgrammeEnd.secondsUntil(Long.MAX_VALUE, 0L))
        assertEquals(1, SleepAtProgrammeEnd.secondsUntil(now - min, now))
    }
}

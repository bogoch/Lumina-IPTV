package com.example.data.football

import com.example.viewmodel.RecapClipResult
import com.example.viewmodel.RecapReport
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MatchRecapTest {
    private fun ms(utc: String) = java.time.Instant.parse(utc).toEpochMilli()
    private val kickoff = ms("2026-12-19T15:00:00Z")
    private val later = kickoff + 24 * 3_600_000L

    private fun event(type: String, minute: String, at: String?, extra: String = "") =
        """{"type":{"type":"$type"},"clock":{"displayValue":"$minute"}${at?.let { ",\"wallclock\":\"$it\"" }.orEmpty()}$extra}"""

    private fun source(vararg events: String) =
        MatchRecap.parse(JSONObject("""{"keyEvents":[${events.joinToString(",")}]}"""), kickoff)

    /** Fulham at Leeds, 2026-12-19, as ESPN gave it. */
    private val leeds = source(
        event("kickoff", "", "2026-12-19T15:00:18Z"),
        event("yellow-card", "20'", "2026-12-19T15:20:00Z"),
        event("red-card", "45'+3'", "2026-12-19T15:48:19Z"),
        event("halftime", "45'+7'", "2026-12-19T15:51:42Z"),
        event("start-2nd-half", "45'", "2026-12-19T16:08:29Z"),
        event("substitution", "60'", "2026-12-19T16:23:00Z"),
        event("penalty---saved", "78'", "2026-12-19T16:40:36Z"),
        event("goal", "78'", "2026-12-19T16:40:39Z", ""","scoringPlay":true"""),
        event("goal", "86'", "2026-12-19T16:49:15Z"),
        event("goal", "90'+2'", "2026-12-19T16:55:28Z")
    )

    @Test fun keepsOnlyBigMomentsWithTheirRealTime() {
        assertEquals(listOf("45+3", "78", "78", "86", "90+2"), leeds.moments.map { it.minute })
        assertEquals(ms("2026-12-19T15:48:19Z"), leeds.moments.first().atMs)
        assertEquals(ms("2026-12-19T15:00:18Z"), leeds.kickoffAtMs)
    }

    @Test fun ignoresEventsWithoutAUsableTime_andShootouts() {
        val s = source(
            event("goal", "5'", null),
            event("goal", "6'", "not a time"),
            event("goal", "7'", "2026-12-25T15:00:00Z"),
            event("penalty---scored", "120'", "2026-12-19T17:40:00Z", ""","shootout":true,"scoringPlay":true"""),
            event("own-goal", "9'", "2026-12-19T15:09Z")
        )
        assertEquals(listOf("9"), s.moments.map { it.minute })
        assertEquals(RecapSource(), MatchRecap.parse(JSONObject("{}"), kickoff))
    }

    @Test fun savedPenaltyAndItsReboundAreOneClip() {
        val clips = MatchRecap.clips(leeds.moments, later, later, null)
        assertEquals(listOf("45+3", "78", "86", "90+2"), clips.map { it.minute })
    }

    @Test fun clipLoadsFromAWholeMinuteBeforeTheMoment_andCoversUsualDelays() {
        for (clip in MatchRecap.clips(leeds.moments, later, later, null)) {
            assertEquals(0L, clip.archiveStartMs % 60_000L)
            assertTrue(clip.skipMs in 0L until 60_000L)
            assertTrue(clip.startMs <= clip.eventAtMs - 10_000L)
            // 40 s of delay, and then more than a minute for the celebration and the replays.
            assertTrue(clip.endMs >= clip.eventAtMs + 110_000L)
            // Loaded with room to go on when the goal was not seen yet.
            assertTrue(clip.archiveMinutes * 60_000L >= clip.endPositionMs + 120_000L)
        }
    }

    @Test fun markingTheMomentMovesTheNextClipsByTheChannelsDelay() {
        val first = MatchRecap.clips(leeds.moments, later, later, null).first()
        // The goal shows 70 s after it was scored, and the press comes a moment later.
        val position = first.eventAtMs + 70_000L - first.archiveStartMs + 1_500L
        val delay = MatchRecap.measuredDelay(first, position)
        assertEquals(70_000L, delay)
        val next = MatchRecap.clips(leeds.moments, later, later, delay)[2]
        val seenAt = next.eventAtMs + 70_000L
        assertEquals(30_000L, seenAt - next.startMs)
        assertEquals(80_000L, next.endMs - seenAt)
        assertNull(MatchRecap.measuredDelay(first, 20 * 60_000L))
    }

    @Test fun aPressBeforeTheGoalOrOnTwoJoinedMomentsMeasuresNothing() {
        val first = MatchRecap.clips(leeds.moments, later, later, null).first()
        assertNull(MatchRecap.measuredDelay(first, first.eventAtMs - 8_000L - first.archiveStartMs))
        val two = listOf(RecapMoment("78", kickoff), RecapMoment("79", kickoff + 40_000L))
        val joined = MatchRecap.clips(two, later, later, null).single()
        assertNull(MatchRecap.measuredDelay(joined, kickoff + 60_000L - joined.archiveStartMs))
        assertTrue(joined.endMs >= kickoff + 80_000L)
        assertTrue(MatchRecap.widened(joined, later).endMs >= kickoff + 200_000L)
    }

    @Test fun finishedMatchTimelineIsAboutTheMatchNotUntilToday() {
        assertEquals(ms("2026-12-19T16:58:29Z"), MatchRecap.endOfMatch(leeds))
    }

    @Test fun joiningAtMinute64ShowsOnlyWhatHappenedByThen() {
        val at64 = MatchRecap.realTimeOfMinute(leeds, 64)
        assertEquals(ms("2026-12-19T16:27:29Z"), at64)
        assertEquals(listOf("45+3"), MatchRecap.clips(leeds.moments, at64, later, null).map { it.minute })
        assertEquals(0L, MatchRecap.realTimeOfMinute(RecapSource(), 64))
    }

    @Test fun aGoalOfThisMinuteIsNotInTheArchiveYet() {
        val now = ms("2026-12-19T16:49:45Z")
        assertEquals(listOf("45+3", "78"), MatchRecap.clips(leeds.moments, now, now, null).map { it.minute })
    }

    @Test fun aFreshGoalIsShownUntilWhereTheArchiveReaches() {
        val now = ms("2026-12-19T16:51:15Z")
        val last = MatchRecap.clips(leeds.moments, now, now, null).last()
        assertEquals("86", last.minute)
        assertEquals(now - 60_000L, last.endMs)
    }

    @Test fun widenedClipHasRoomForALateBroadcast() {
        val clip = MatchRecap.clips(leeds.moments, later, later, null).first()
        val wide = MatchRecap.widened(clip, later)
        assertTrue(wide.startMs <= clip.eventAtMs - 60_000L && wide.endMs >= clip.eventAtMs + 180_000L)
        assertEquals(clip.eventAtMs, wide.eventAtMs)
    }

    private val byMinute = MatchRecap.fromMinutes(listOf("90+2", "23", "45+6", "46", "121", "", "x"), kickoff)

    @Test fun minutesBecomeReckonedTimes_inTheOrderOfTheMatch() {
        assertEquals(listOf("23", "45+6", "46", "90+2"), byMinute.moments.map { it.minute })
        assertEquals(listOf(1, 1, 2, 2), byMinute.moments.map { it.half })
        assertEquals(kickoff + 50_000L + 22 * 60_000L + 30_000L, byMinute.moments.first().atMs)
        assertEquals(RecapSource(), MatchRecap.fromMinutes(listOf("23"), 0L))
    }

    @Test fun extraTimeHasHalvesOfItsOwn() {
        val source = MatchRecap.fromMinutes(listOf("113", "100", "90+6", "105+1"), kickoff)
        assertEquals(listOf("90+6", "100", "105+1", "113"), source.moments.map { it.minute })
        assertEquals(listOf(2, 3, 3, 4), source.moments.map { it.half })
        assertEquals(kickoff + (120 + 9) * 60_000L + 30_000L, source.moments[1].atMs)
        assertEquals(4, MatchRecap.clips(source.moments, later, later, null).size)

        // 97:30 on the channel, three minutes later than reckoned.
        val at = kickoff + (120 + 3) * 60_000L + 450_000L
        assertEquals(180_000L, MatchRecap.shiftFromClock(source, 3, MatchClock(97, 30), at))
        assertEquals(180_000L, MatchRecap.shiftFromClock(source, 3, MatchClock(105, 0, 20), kickoff + (120 + 3 + 15) * 60_000L + 20_000L))
        assertNull(MatchRecap.shiftFromClock(source, 3, MatchClock(90, 0, 34), at))
        assertNull(MatchRecap.shiftFromClock(source, 3, MatchClock(80, 0), at))
        // The second half of extra time is late by as much, until its own clock is read.
        assertEquals(180_000L, MatchRecap.shiftOf(mapOf(1 to 5_000L, 3 to 180_000L), 4))
        assertEquals(5_000L, MatchRecap.shiftOf(mapOf(1 to 5_000L, 3 to 180_000L), 2))
    }

    @Test fun aReckonedClipHasRoomForTheUsualError() {
        val clips = MatchRecap.clips(byMinute.moments, later, later, 20_000L)
        assertEquals(4, clips.size)
        val (first, second) = clips.first() to clips.last()
        assertTrue(first.startMs <= first.eventAtMs - 60_000L && first.endMs >= first.eventAtMs + 170_000L)
        assertTrue(second.startMs <= second.eventAtMs - 100_000L && second.endMs >= second.eventAtMs + 230_000L)
        // "Didn't see it" really goes further back.
        assertTrue(MatchRecap.widened(second, later).startMs <= second.startMs - 60_000L)
    }

    @Test fun oneMarkMakesTheRestOfTheHalfExact_andTheOtherHalfCloser() {
        val clip = MatchRecap.clips(byMinute.moments, later, later, null).first()
        val shift = MatchRecap.measuredShift(clip, clip.eventAtMs + 100_000L - clip.archiveStartMs + 1_500L)!!
        assertEquals(100_000L, shift)
        val moved = MatchRecap.onAir(byMinute, mapOf(1 to shift))
        assertEquals(byMinute.moments.map { it.atMs + 100_000L }, moved.moments.map { it.atMs })
        assertEquals(
            listOf(RecapTiming.ON_AIR, RecapTiming.ON_AIR, RecapTiming.GUESSED, RecapTiming.GUESSED),
            moved.moments.map { it.timing }
        )
        // A measured channel delay is already inside: it must not be added again.
        val exact = MatchRecap.clips(moved.moments, later, later, 60_000L).first()
        assertEquals(exact, MatchRecap.shifted(clip, shift))
        assertEquals(50_000L, exact.eventAtMs - exact.startMs)
        val both = MatchRecap.onAir(byMinute, mapOf(1 to shift, 2 to -30_000L))
        assertEquals(byMinute.secondHalfAtMs - 30_000L, both.secondHalfAtMs)
    }

    @Test fun aRealTimeIsNeverMovedByAHalf() {
        assertEquals(leeds.moments, MatchRecap.onAir(leeds, mapOf(1 to 60_000L, 2 to 60_000L)).moments)
        assertNull(MatchRecap.measuredShift(MatchRecap.clips(leeds.moments, later, later, null).first(), 60_000L))
    }

    @Test fun theClockOnScreenTellsWhenTheHalfBegan() {
        val began = byMinute.secondHalfAtMs + 200_000L
        val at = began + (22 * 60 + 12) * 1_000L
        assertEquals(200_000L, MatchRecap.shiftFromClock(byMinute, 2, MatchClock(67, 12), at))
        assertEquals(90_000L, MatchRecap.shiftFromClock(byMinute, 1, MatchClock(10, 0), byMinute.kickoffAtMs + 690_000L))
        // Stopped for added time, with the small clock beside it: 45:00 and 0:20, 90:00 and 0:34.
        assertEquals(0L, MatchRecap.shiftFromClock(byMinute, 1, MatchClock(45, 0, 20), byMinute.kickoffAtMs + 2_720_000L))
        assertEquals(0L, MatchRecap.shiftFromClock(byMinute, 2, MatchClock(90, 0, 34), byMinute.secondHalfAtMs + 2_734_000L))
        assertNull(MatchRecap.shiftFromClock(byMinute, 2, MatchClock(45, 0, 20), byMinute.secondHalfAtMs))
        // Stopped without it, the other half, or a time that can't be this match.
        assertNull(MatchRecap.shiftFromClock(byMinute, 1, MatchClock(45, 0), byMinute.kickoffAtMs + 45 * 60_000L))
        assertNull(MatchRecap.shiftFromClock(byMinute, 2, MatchClock(90, 0), at))
        assertNull(MatchRecap.shiftFromClock(byMinute, 2, MatchClock(30, 5), at))
        assertNull(MatchRecap.shiftFromClock(byMinute, 2, MatchClock(67, 12), at + 40 * 60_000L))
    }

    @Test fun aMovedClipPlaysFromTheLoadedStreamOnlyWhenItIsAllThere() {
        val clip = MatchRecap.clips(byMinute.moments, later, later, null).last()
        val near = MatchRecap.shifted(clip, 60_000L)
        val within = clip.withRoomFor(near)!!
        assertEquals(near.startMs, within.archiveStartMs + within.skipMs)
        assertEquals(near.endMs, within.archiveStartMs + within.endPositionMs)
        assertNull(clip.withRoomFor(MatchRecap.shifted(clip, 8 * 60_000L)))
        assertNull(clip.withRoomFor(MatchRecap.shifted(clip, -4 * 60_000L)))
    }

    @Test fun highlightlyBigMinutes() {
        val events = org.json.JSONArray(
            """[{"type":"Goal","time":"12"},{"type":"Yellow Card","time":"20"},{"type":"VAR Goal Cancelled","time":"30"},
               {"type":"Missed Penalty","time":"45+1"},{"type":"Red Card","time":"70"},{"type":"Substitution","time":"71"},
               {"type":"Own Goal","time":"80"},{"type":"Penalty","time":"88"}]"""
        )
        assertEquals(listOf("12", "45+1", "70", "80", "88"), Highlightly.bigMinutes(events))
        assertEquals(emptyList<String>(), Highlightly.bigMinutes(null))
    }

    @Test fun summaryCountsFailuresAndAveragesLoading() {
        val text = RecapReport.summary(
            listOf(RecapClipResult("4", 3000L), RecapClipResult("9", 5000L), RecapClipResult("30", null))
        )
        assertEquals("הוצגו 2 רגעים, 1 לא נטענו. זמן טעינה ממוצע: 4.0 שניות.", text)
        assertEquals("אף רגע לא נטען מהארכיון של הספק.", RecapReport.summary(listOf(RecapClipResult("4", null))))
    }
}

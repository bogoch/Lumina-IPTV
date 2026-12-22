package com.example.data.football

import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class HalfTimeTest {
    private val min = 60_000L
    private fun t(iso: String) = Instant.parse(iso).toEpochMilli()
    private val kickoff = t("2026-12-10T17:45:00Z")
    private val now = t("2026-12-10T18:35:00Z")

    private fun fx(id: String, home: String, away: String, halfTime: Boolean = true, state: MatchStatusState = MatchStatusState.IN) =
        FootballFixture(
            eventId = id, leagueSlug = "uefa.europa", leagueNameHe = "", homeTeam = home, awayTeam = away,
            homeLogo = "", awayLogo = "", homeScore = "1", awayScore = "0", statusState = state, statusDetail = "",
            kickoffMs = kickoff, homeTeamFull = home, awayTeamFull = away, isHalfTime = halfTime
        )

    private fun prog(title: String, start: String = "2026-12-10T17:20:00Z", end: String = "2026-12-10T20:10:00Z") =
        CachedEpgEntity(playlistId = "p", channelEpgId = "c", title = title, description = "", startTimeMs = t(start), endTimeMs = t(end))

    private val juve = fx("1", "Hapoel Be'er Sheva", "Juventus")
    private val celta = fx("3", "Marseille", "Celta Vigo")
    private val juveGuide = listOf(prog("ישיר! הפועל ב''ש - יובנטוס"))

    @Test
    fun onlyWholeWordsMeanHalfTime() {
        listOf("HT", "Halftime", "Half Time", "half-time").forEach { assertTrue(it, HalfTime.isHalfTimeText(it)) }
        listOf("2nd Half", "1st Half", "Lights out", "Night delay", "45'+2'", "").forEach { assertFalse(it, HalfTime.isHalfTimeText(it)) }
    }

    @Test
    fun theStatusNameDecides() {
        assertTrue(HalfTime.isEspnHalfTime("STATUS_HALFTIME", ""))
        assertFalse(HalfTime.isEspnHalfTime("STATUS_SECOND_HALF", "HT"))
        assertFalse("break in extra time", HalfTime.isEspnHalfTime("STATUS_HALFTIME_ET", "HT"))
        assertTrue("no name", HalfTime.isEspnHalfTime("", "HT"))
        assertFalse(HalfTime.isEspnHalfTime("", "ET HT"))
    }

    @Test
    fun theGuideConfirmsTheMatch() {
        val found = HalfTime.confirmedOnChannel(listOf(celta, juve), juveGuide, "Sport 1", null, now)
        assertEquals("1", found?.eventId)
    }

    @Test
    fun aMatchOnAnotherChannelIsNotOffered() {
        assertNull(HalfTime.confirmedOnChannel(listOf(celta), juveGuide, "Sport 1", null, now))
        assertNull("no guide", HalfTime.confirmedOnChannel(listOf(juve), emptyList(), "Sport 1", null, now))
    }

    @Test
    fun oneTeamInTheGuideIsNotEnough() {
        val guide = listOf(prog("ישיר! יובנטוס"))
        assertNull(HalfTime.confirmedOnChannel(listOf(juve), guide, "Sport 1", null, now))
    }

    @Test
    fun aMatchThatOnlyComesUpNextIsNotOnTheChannelYet() {
        val guide = listOf(
            prog("יציע העיתונות", end = "2026-12-10T18:50:00Z"),
            prog("הפועל ב''ש - יובנטוס", start = "2026-12-10T18:50:00Z")
        )
        assertNull(HalfTime.confirmedOnChannel(listOf(juve), guide, "Sport 1", null, now))
    }

    @Test
    fun theViewersChoiceCountsUnlessTheGuideShowsAnotherMatch() {
        assertEquals("1", HalfTime.confirmedOnChannel(listOf(juve), emptyList(), "Sport 1", "1", now)?.eventId)
        val marseilleGuide = listOf(prog("ישיר! מארסיי - סלטה ויגו"))
        val stillPlaying = celta.copy(isHalfTime = false)
        assertNull(HalfTime.confirmedOnChannel(listOf(juve, stillPlaying), marseilleGuide, "Sport 1", "1", now))
    }

    @Test
    fun sourcesThatAreNotLiveInTheBackgroundAreLeftOut() {
        listOf("hl_1", "tsdb_1").forEach { id ->
            assertNull(HalfTime.confirmedOnChannel(listOf(juve.copy(eventId = id)), juveGuide, "Sport 1", id, now))
            val tracker = HalfTimeTracker()
            tracker.read(listOf(juve.copy(eventId = id)), 0L, now)
            assertNull(tracker.startedAtMs(id))
        }
    }

    @Test
    fun theStartIsWhenTheStatusChangedAndItStays() {
        val tracker = HalfTimeTracker()
        tracker.read(listOf(juve.copy(isHalfTime = false)), 1_000L, now)
        tracker.read(listOf(juve), 21_000L, now)
        tracker.read(listOf(juve), 41_000L, now)
        assertEquals(21_000L, tracker.startedAtMs("1"))
        tracker.read(emptyList(), 61_000L, now)
        assertEquals("a failed load changes nothing", 21_000L, tracker.startedAtMs("1"))
        tracker.read(listOf(juve.copy(isHalfTime = false)), 81_000L, now)
        assertNull(tracker.startedAtMs("1"))
    }

    @Test
    fun aSlowOldReadingIsIgnored() {
        val tracker = HalfTimeTracker()
        val playing = listOf(juve.copy(isHalfTime = false))
        assertTrue(tracker.read(listOf(juve), 25_000L, now, askedAtMs = 20_000L))
        assertFalse("asked before, landed after", tracker.read(playing, 30_000L, now, askedAtMs = 0L))
        assertTrue(tracker.startedAtMs("1") != null)
        assertTrue(tracker.read(playing, 45_000L, now, askedAtMs = 40_000L))
        assertNull(tracker.startedAtMs("1"))
    }

    @Test
    fun anOldPlayingReadingDoesNotMeanHalfTimeJustBegan() {
        val clock = 100 * min
        val tracker = HalfTimeTracker()
        tracker.read(listOf(juve.copy(isHalfTime = false)), clock - 20 * min, now)
        tracker.read(listOf(juve), clock, kickoff + 55 * min)
        assertEquals(clock - 8 * min, tracker.startedAtMs("1"))
    }

    @Test
    fun aBreakSeenInTheMiddleIsDatedFromTheKickoff() {
        val clock = 100 * min
        fun startWith(wall: Long, kick: Long = kickoff) = HalfTimeTracker().run {
            read(listOf(juve.copy(kickoffMs = kick)), clock, wall)
            startedAtMs("1")
        }
        assertEquals(clock - 5 * min, startWith(kickoff + 52 * min))
        assertEquals("never in the future", clock, startWith(kickoff + 40 * min))
        assertEquals("a late kickoff", clock - 10 * min, startWith(kickoff + 90 * min))
        assertEquals("unknown kickoff", clock, startWith(now, kick = 0L))
    }
}

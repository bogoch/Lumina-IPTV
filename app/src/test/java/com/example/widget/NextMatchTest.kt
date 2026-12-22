package com.example.widget

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

/** Which match the home-screen widget shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NextMatchTest {
    private val zone = TimeZone.getTimeZone("Asia/Jerusalem")
    private fun at(day: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance(zone).apply {
        clear(); set(2026, Calendar.DECEMBER, day, hour, minute)
    }.timeInMillis

    private val now = at(22, 12)
    private val teams = setOf("Juventus")

    private fun fixture(
        id: String, kickoff: Long, state: MatchStatusState = MatchStatusState.PRE,
        home: String = "Juventus", away: String = "Arsenal", calledOff: Boolean = false
    ) = FootballFixture(
        eventId = id, leagueSlug = "x", leagueNameHe = "x", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "2", awayScore = "1", statusState = state,
        statusDetail = "", kickoffMs = kickoff, calledOff = calledOff
    )

    private fun merge(vararg f: FootballFixture, old: List<WidgetMatch> = emptyList(), at: Long = now) =
        NextMatch.merge(old, f.toList(), teams, emptyMap(), at)

    private fun shownId(state: WidgetState) = when (state) {
        is WidgetState.Live -> "live:" + state.match.eventId
        is WidgetState.Upcoming -> "next:" + state.match.eventId
        else -> state.toString()
    }

    @Test
    fun emptyStates() {
        assertEquals(WidgetState.NotLoaded, NextMatch.pick(null, now))
        assertEquals(WidgetState.NoTeam, NextMatch.pick(NextMatch.merge(emptyList(), listOf(fixture("a", at(23, 20))), emptySet(), emptyMap(), now), now))
        assertEquals(WidgetState.NoMatch, NextMatch.pick(merge(), now))
    }

    @Test
    fun showsTheEarliestMatchOfAFollowedTeam() {
        val s = merge(
            fixture("other", at(22, 13), home = "Chelsea", away = "Liverpool"),
            fixture("later", at(23, 21)),
            fixture("sooner", at(22, 20))
        )
        assertEquals("next:sooner", shownId(NextMatch.pick(s, now)))
    }

    @Test
    fun liveFromKickoffUntilTheMatchIsSurelyOver() {
        val s = merge(fixture("a", at(22, 20)), fixture("b", at(25, 20)))
        assertEquals("live:a", shownId(NextMatch.pick(s, at(22, 20))))
        assertEquals("live:a", shownId(NextMatch.pick(s, at(22, 22, 14))))
        assertEquals("next:b", shownId(NextMatch.pick(s, at(22, 22, 15))))
    }

    @Test
    fun aMatchTheSourceStillCallsLiveGetsExtraTime() {
        val s = merge(fixture("a", at(22, 10), MatchStatusState.IN), at = now)
        assertEquals("live:a", shownId(NextMatch.pick(s, at(22, 12, 30))))
        assertEquals(WidgetState.NoMatch, NextMatch.pick(s, at(22, 13)))
    }

    @Test
    fun finishedAndCalledOffMatchesLeaveAndOldCopiesDoNotReturn() {
        val first = merge(fixture("a", at(22, 11)), fixture("b", at(22, 20)))
        val second = merge(
            fixture("a", at(22, 11), MatchStatusState.POST),
            fixture("b", at(22, 20), MatchStatusState.POST, calledOff = true),
            old = first.matches
        )
        assertEquals(WidgetState.NoMatch, NextMatch.pick(second, now))
    }

    @Test
    fun aDayThatWasNotLoadedKeepsItsMatches() {
        val first = merge(fixture("a", at(23, 20)))
        val second = merge(old = first.matches)
        assertEquals("next:a", shownId(NextMatch.pick(second, now)))
    }

    @Test
    fun aNewKickoffReplacesTheOldOneAndTheChannelStays() {
        val first = NextMatch.merge(emptyList(), listOf(fixture("a", at(23, 20))), teams, mapOf("a" to "ספורט 1"), now)
        val second = merge(fixture("a", at(23, 22)), old = first.matches)
        assertEquals(at(23, 22), second.matches.single().kickoffMs)
        assertEquals("ספורט 1", second.matches.single().channel)
    }

    @Test
    fun aMatchFinishedInOneSourceDoesNotStayFromTheOther() {
        val first = NextMatch.merge(emptyList(), listOf(fixture("tsdb_1", at(22, 11))), teams, mapOf("tsdb_1" to "ספורט 1"), now)
        val second = merge(fixture("hl_9", at(22, 11), MatchStatusState.POST), old = first.matches)
        assertEquals(WidgetState.NoMatch, NextMatch.pick(second, now))
    }

    @Test
    fun aPostponedMatchDoesNotReturnFromTheOtherSource() {
        val first = merge(fixture("tsdb_1", at(22, 20)))
        val second = merge(fixture("hl_9", at(22, 20), MatchStatusState.POST, calledOff = true), old = first.matches)
        val third = merge(fixture("tsdb_1", at(22, 20)), old = second.matches)
        assertEquals(WidgetState.NoMatch, NextMatch.pick(third, now))
    }

    @Test
    fun aMovedMatchShowsOnlyItsNewDateWhicheverSourceComesLast() {
        val moved = fixture("hl_9", at(24, 20))
        val old = fixture("tsdb_1", at(23, 20))
        assertEquals(listOf("hl_9"), merge(moved, old = merge(old).matches).matches.map { it.eventId })
        assertEquals(listOf("hl_9"), merge(old, old = merge(moved).matches).matches.map { it.eventId })
        // The return match and next week's are other matches.
        val others = listOf(fixture("tsdb_2", at(23, 20), home = "Arsenal", away = "Juventus"), fixture("tsdb_3", at(28, 20)))
        assertEquals(3, merge(moved, *others.toTypedArray()).matches.size)
    }

    @Test
    fun theSameMatchFromAnotherSourceKeepsItsChannel() {
        val first = NextMatch.merge(emptyList(), listOf(fixture("tsdb_1", at(23, 20))), teams, mapOf("tsdb_1" to "ספורט 1"), now)
        val second = merge(fixture("hl_9", at(23, 20, 5)), old = first.matches)
        assertEquals("hl_9" to "ספורט 1", second.matches.single().let { it.eventId to it.channel })
    }

    @Test
    fun unfollowingATeamDropsItsMatches() {
        val first = merge(fixture("a", at(23, 20)))
        val second = NextMatch.merge(first.matches, emptyList(), setOf("Chelsea"), emptyMap(), now)
        assertEquals(WidgetState.NoMatch, NextMatch.pick(second, now))
    }

    @Test
    fun redrawsAtMidnightKickoffAndTheEndOfAMatch() {
        val s = merge(fixture("a", at(24, 20)))
        assertEquals(at(23, 0), NextMatch.nextChangeMs(s, now, zone))
        assertEquals(at(24, 20), NextMatch.nextChangeMs(s, at(24, 1), zone))
        assertEquals(at(24, 22, 15), NextMatch.nextChangeMs(s, at(24, 21), zone))
        assertNull(NextMatch.nextChangeMs(merge(), now, zone))
    }

    @Test
    fun dayAndTimeInHebrew() {
        assertEquals("היום", NextMatch.dayText(at(22, 23, 59), now, zone))
        assertEquals("מחר", NextMatch.dayText(at(23, 0), now, zone))
        assertEquals("יום חמישי 24.12", NextMatch.dayText(at(24, 20), now, zone))
        assertEquals("שבת 26.12", NextMatch.dayText(at(26, 20), now, zone))
        assertEquals("09:05", NextMatch.timeText(at(22, 9, 5), zone))
    }

    @Test
    fun snapshotSurvivesStorage() {
        val s = NextMatch.merge(emptyList(), listOf(fixture("a", at(23, 20))), teams, mapOf("a" to "ONE"), now)
        assertEquals(s, NextMatchStore.decode(NextMatchStore.encode(s)))
        assertNull(NextMatchStore.decode("broken"))
    }
}

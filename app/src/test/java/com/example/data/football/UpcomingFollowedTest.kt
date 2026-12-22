package com.example.data.football

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class UpcomingFollowedTest {
    private fun t(iso: String) = Instant.parse(iso).toEpochMilli()
    private val now = t("2026-12-22T10:00:00Z")

    private fun fx(
        id: String, home: String, away: String, kickoff: String,
        state: MatchStatusState = MatchStatusState.PRE, calledOff: Boolean = false
    ) = FootballFixture(
        eventId = id, leagueSlug = "eng.1", leagueNameHe = "פרמייר ליג", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = state, statusDetail = "",
        kickoffMs = t(kickoff), calledOff = calledOff
    )

    private fun next(fixtures: List<FootballFixture>, vararg teams: String) =
        UpcomingFollowed.nextPerTeam(fixtures, teams.toSet(), now).map { it.eventId }

    @Test
    fun `each team gets its first match still to start, in kickoff order`() {
        val fixtures = listOf(
            fx("late", "Arsenal", "Everton", "2026-12-27T15:00:00Z"),
            fx("chelsea", "Fulham", "Chelsea", "2026-12-26T15:00:00Z"),
            fx("first", "Leeds", "Arsenal", "2026-12-24T15:00:00Z"),
            fx("past", "Arsenal", "Chelsea", "2026-12-21T15:00:00Z", MatchStatusState.POST)
        )
        assertEquals(listOf("first", "chelsea"), next(fixtures, "Chelsea", "Arsenal"))
    }

    @Test
    fun `a called-off match is skipped, also under its other source`() {
        val fixtures = listOf(
            fx("off", "Arsenal", "Everton", "2026-12-23T15:00:00Z", calledOff = true),
            fx("off-other-source", "Arsenal", "Everton", "2026-12-23T15:00:00Z"),
            fx("next", "Arsenal", "Leeds", "2026-12-26T15:00:00Z")
        )
        assertEquals(listOf("next"), next(fixtures, "Arsenal"))
    }

    @Test
    fun `one match from two sources or between two followed teams is listed once`() {
        val fixtures = listOf(
            fx("espn", "Arsenal", "Chelsea", "2026-12-23T15:00:00Z"),
            fx("other", "Arsenal", "Chelsea", "2026-12-23T15:05:00Z")
        )
        assertEquals(listOf("espn"), next(fixtures, "Arsenal", "Chelsea"))
        assertEquals(emptyList<String>(), next(fixtures, "Liverpool"))
    }

    @Test
    fun `the day is the device's calendar day`() {
        val israel = TimeZone.getTimeZone("Asia/Jerusalem")
        val utc = TimeZone.getTimeZone("UTC")
        // 22:30 UTC on the 22nd is already the 23rd in Israel.
        val kickoff = t("2026-12-22T22:30:00Z")
        assertEquals("מחר", UpcomingFollowed.dayLabel(kickoff, now, israel))
        assertEquals("היום", UpcomingFollowed.dayLabel(kickoff, now, utc))
        assertEquals("יום ה׳\n24.12", UpcomingFollowed.dayLabel(t("2026-12-24T18:00:00Z"), now, israel))
        assertEquals("שבת\n26.12", UpcomingFollowed.dayLabel(t("2026-12-26T18:00:00Z"), now, israel))
    }

    private fun day(fixtures: List<FootballFixture> = emptyList(), failed: Boolean = false) =
        FootballApiClient.ScoreboardDay(fixtures, emptyList(), failed)

    @Test
    fun `a partly failed load shows what it found and is asked again`() = runBlocking {
        val cache = UpcomingDaysCache { now }
        var offline = true
        var asked = 0
        val load: suspend (Int) -> FootballApiClient.ScoreboardDay = {
            asked++
            if (it == 3 && offline) day(failed = true)
            else day(listOf(fx("$it", "Arsenal", "Everton", "2026-12-23T15:00:00Z")))
        }
        val first = cache.load(setOf("eng.1"), load)
        assertEquals(true, first.failed)
        assertEquals(5, first.fixtures.size)
        offline = false
        assertEquals(false, cache.load(setOf("eng.1"), load).failed)
        cache.load(setOf("eng.1"), load)
        assertEquals(12, asked)
    }

    @Test
    fun `days load in order and are kept for a few hours`() = runBlocking {
        var clock = now
        val cache = UpcomingDaysCache { clock }
        val asked = mutableListOf<Int>()
        val load: suspend (Int) -> FootballApiClient.ScoreboardDay = {
            asked += it
            day(listOf(fx("$it", "Arsenal", "Everton", "2026-12-23T15:00:00Z")))
        }
        cache.load(setOf("eng.1"), load)
        cache.load(setOf("eng.1"), load)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), asked)
        clock += 4 * 60 * 60_000L
        cache.load(setOf("eng.1"), load)
        assertEquals(12, asked.size)
    }
}

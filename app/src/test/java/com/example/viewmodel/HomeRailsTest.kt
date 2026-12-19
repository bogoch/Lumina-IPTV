package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchStreamResolution
import com.example.data.football.RankedStreamCandidate
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeRailsTest {
    private val now = 1_800_000_000_000L
    private val min = 60_000L
    private val hour = 60 * min

    private fun fx(id: String, home: String, kickoff: Long, state: MatchStatusState = MatchStatusState.PRE, homeColor: String = "") =
        FootballFixture(
            eventId = id, leagueSlug = "isr.1", leagueNameHe = "ליגת העל", homeTeam = home, awayTeam = "Ashdod",
            homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = state,
            statusDetail = "", kickoffMs = kickoff, homeColor = homeColor
        )

    private fun ch(id: String, archive: Boolean = true, days: Int = 3) = CachedChannelEntity(
        uid = "p_$id", playlistId = "p", streamId = id, number = 1, name = "ch $id",
        categoryName = "", logoUrl = "", streamUrl = "", epgChannelId = "", tvArchive = archive, tvArchiveDurationDays = days
    )

    private fun prog(title: String, start: Long, end: Long) =
        CachedEpgEntity(playlistId = "p", channelEpgId = "", title = title, description = "", startTimeMs = start, endTimeMs = end)

    @Test
    fun matchdayPrefersLiveThenNextWithinTwelveHours() {
        val followed = setOf("beitar jerusalem")
        val later = fx("1", "Beitar Jerusalem", now + 3 * hour)
        val live = fx("2", "Beitar Jerusalem", now - 30 * min, MatchStatusState.IN)
        assertEquals("2", Matchday.pick(listOf(later, live), followed, now)?.eventId)
        assertEquals("1", Matchday.pick(listOf(later), followed, now)?.eventId)
        assertNull(Matchday.pick(listOf(fx("3", "Beitar Jerusalem", now + 20 * hour)), followed, now))
        assertNull(Matchday.pick(listOf(later), emptySet(), now))
    }

    @Test
    fun countdownText() {
        assertEquals("חי עכשיו", Matchday.countdownText(now - min, now, false))
        assertEquals("בעוד 45 דקות", Matchday.countdownText(now + 45 * min, now, false))
        assertEquals("בעוד 2:05 שעות", Matchday.countdownText(now + 125 * min, now, false))
    }

    @Test
    fun teamColourSkipsNearBlack() {
        val followed = setOf("beitar jerusalem")
        assertEquals(0xFFFDD000, Matchday.teamColorArgb(fx("1", "Beitar Jerusalem", now, homeColor = "fdd000"), followed))
        assertNull(Matchday.teamColorArgb(fx("1", "Beitar Jerusalem", now, homeColor = "000000"), followed))
    }

    @Test
    fun nowForYouKeepsOnAirFreshestFirstAndOnePerTitle() {
        val a = ch("a"); val b = ch("b"); val c = ch("c"); val d = ch("d")
        val current = mapOf(
            "a" to prog("חדשות", now - 40 * min, now + 20 * min),
            "b" to prog("סרט", now - 5 * min, now + 90 * min),
            "c" to prog("חדשות", now - 40 * min, now + 20 * min),
            "d" to prog("עבר", now - 2 * hour, now - hour)
        )
        val result = NowForYou.pick(listOf(a, b, c, d), { current[it.streamId] }, now)
        assertEquals(listOf("b", "a"), result.map { it.channel.streamId })
        assertEquals("התחיל לפני 5 דק׳", NowForYou.startedText(current.getValue("b"), now))
    }

    @Test
    fun replayPicksOnlyConfirmedChannelWithArchiveThatReachesKickoff() {
        val kickoff = now - 5 * hour
        fun cand(c: CachedChannelEntity, exact: Boolean) = RankedStreamCandidate(c, 100, "", "", false, exact)
        val fixture = fx("1", "Beitar Jerusalem", kickoff, MatchStatusState.POST)
        val res = MatchStreamResolution(
            fixture, null,
            listOf(cand(ch("noarc", archive = false), true), cand(ch("unconfirmed"), false), cand(ch("good"), true))
        )
        assertEquals("good", FixtureReplay.pickArchiveChannel(res, kickoff, now)?.streamId)
        val old = now - 3 * 24 * hour
        assertNull(FixtureReplay.pickArchiveChannel(res, old, now))
        val p = FixtureReplay.replayProgram("p", ch("good"), fixture)
        assertEquals(kickoff - FixtureReplay.LEAD_IN_MS, p.startTimeMs)
    }
}

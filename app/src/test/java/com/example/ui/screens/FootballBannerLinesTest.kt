package com.example.ui.screens

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.Bidi
import org.junit.Assert.assertEquals
import org.junit.Test

class FootballBannerLinesTest {

    private val live = FootballFixture(
        eventId = "1", leagueSlug = "uefa.europa", leagueNameHe = "הליגה האירופית",
        homeTeam = "Marseille", awayTeam = "Celta Vigo", homeLogo = "", awayLogo = "",
        homeScore = "0", awayScore = "5", statusState = MatchStatusState.IN, statusDetail = "82'", kickoffMs = 0L
    )

    @Test
    fun `live match keeps teams and score on separate lines`() {
        val (teams, detail) = footballBannerLines(live, liveCount = 3, hideScore = false)
        assertEquals(Bidi.pair(live.homeNameHe, live.awayNameHe), teams)
        assertEquals("${Bidi.pair("0", "5")} · ${Bidi.ltr("82'")} · עוד 2 משחקים חיים", detail)
    }

    @Test
    fun `one other live match is counted in words`() {
        val detail = footballBannerLines(live, liveCount = 2, hideScore = false).second
        assertEquals("${Bidi.pair("0", "5")} · ${Bidi.ltr("82'")} · עוד משחק חי אחד", detail)
    }

    @Test
    fun `hidden score shows neither score nor minute`() {
        assertEquals("בשידור חי", footballBannerLines(live, liveCount = 1, hideScore = true).second)
    }

    @Test
    fun `upcoming match names the league on the second line`() {
        val next = live.copy(statusState = MatchStatusState.PRE)
        val (teams, detail) = footballBannerLines(next, liveCount = 0, hideScore = false)
        assertEquals("${Bidi.isolate(next.homeNameHe)} נגד ${Bidi.isolate(next.awayNameHe)}", teams)
        assertEquals("המשחק הבא · ${Bidi.isolate("הליגה האירופית")}", detail)
    }
}

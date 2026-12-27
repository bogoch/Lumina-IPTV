package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.RecapMoment
import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecapOffersTest {
    private val minute = 60_000L
    private val kickoff = 1_798_394_400_000L
    private fun at(m: Int) = kickoff + m * minute
    private fun goals(vararg m: Int) = m.map { RecapMoment("$it", at(it)) }
    private fun List<RecapMoment>.minutes() = map { it.minute }

    @Test
    fun onlyWhatHappenedWhileAwayIsMissed() {
        val offers = RecapOffers()
        assertEquals(listOf("10"), offers.missed("5", goals(10)).minutes())
        offers.onChannel("5", at(20))
        // Watched from the 20th to the 40th minute, then something else until the 60th.
        offers.onChannel("7", at(40))
        offers.onChannel("5", at(60))
        assertEquals(listOf("10", "50"), offers.missed("5", goals(10, 30, 50, 70)).minutes())
        assertEquals(listOf("10", "30", "70"), offers.missed("7", goals(10, 30, 50, 70)).minutes())
    }

    @Test
    fun watchingFromTheStartMissesNothing_andAGoalAsOneJoinsIsStillSeen() {
        val offers = RecapOffers()
        offers.onChannel("5", kickoff - minute)
        assertTrue(offers.missed("5", goals(1, 45, 90)).isEmpty())
        val late = RecapOffers()
        late.onChannel("5", at(30) + 15_000L)
        assertTrue(late.missed("5", goals(30)).isEmpty())
    }

    @Test
    fun aMatchIsOfferedOnce() {
        val offers = RecapOffers()
        assertFalse(offers.isSettled("m"))
        offers.settle("m")
        assertTrue(offers.isSettled("m"))
    }

    private fun fixture(id: String, home: String, away: String, state: MatchStatusState = MatchStatusState.IN) = FootballFixture(
        eventId = id, leagueSlug = "isr.cup", leagueNameHe = "גביע המדינה", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = state, statusDetail = "", kickoffMs = kickoff
    )

    private fun program(title: String) = CachedEpgEntity(
        playlistId = "p", channelEpgId = "5", title = title, description = "",
        startTimeMs = kickoff - 10 * minute, endTimeMs = at(120)
    )

    private val derby = fixture("derby", "Hapoel Tel Aviv", "Maccabi Tel Aviv")
    private val other = fixture("other", "Maccabi Haifa", "Bnei Sakhnin")
    private fun found(title: String?, chosen: String? = null, name: String = "ספורט 5", fixtures: List<FootballFixture> = listOf(other, derby)) =
        RecapOffers.matchOnChannel(fixtures, listOfNotNull(title?.let { program(it) }), name, chosen, at(60))?.eventId

    @Test
    fun theMatchIsTheOneInTheGuide_orTheOneTheViewerChose() {
        assertEquals("derby", found("גביע המדינה: הפועל ת\"א - מכבי ת\"א, ישיר"))
        assertEquals("the guide knows better", "derby", found("הפועל ת\"א - מכבי ת\"א", chosen = "other"))
        assertEquals("derby", found("גביע המדינה, ישיר", chosen = "derby"))
        assertNull(found("גביע המדינה, ישיר"))
        assertNull(found(null))
        assertNull("a channel's name is not enough", found(null, name = "Maccabi Haifa TV"))
        assertNull(found("הפועל ת\"א - מכבי ת\"א", fixtures = listOf(fixture("derby", "Hapoel Tel Aviv", "Maccabi Tel Aviv", MatchStatusState.POST))))
    }
}

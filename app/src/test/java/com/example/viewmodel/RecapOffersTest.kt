package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.RecapMoment
import com.example.data.football.RecapTiming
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

    private fun offers(vararg channels: String) = RecapOffers().apply { channels.forEach { onMatch("m", it) } }

    @Test
    fun onlyWhatHappenedWhileAwayIsMissed() {
        val offers = offers("5")
        assertEquals(listOf("10"), offers.missed("m", goals(10)).minutes())
        offers.onChannels(setOf("5"), at(20))
        // Watched from the 20th to the 40th minute, then something else until the 60th.
        offers.onChannels(setOf("7"), at(40))
        offers.onChannels(setOf("5"), at(60))
        assertEquals(listOf("10", "50"), offers.missed("m", goals(10, 30, 50, 70)).minutes())
    }

    @Test
    fun aGoalSeenOnAnotherCopyOfTheChannelWasSeen() {
        val offers = offers("5", "5 HD")
        offers.onChannels(setOf("5"), at(20))
        offers.onChannels(setOf("5 HD"), at(40))
        assertEquals(listOf("10"), offers.missed("m", goals(10, 30, 50)).minutes())
        // A backup copy, before the match was even found.
        val backup = RecapOffers()
        backup.onChannels(setOf("5"), at(20))
        backup.onSameMatch("5", "backup")
        backup.onChannels(setOf("backup"), at(40))
        backup.onMatch("m", "backup")
        assertEquals(listOf("10"), backup.missed("m", goals(10, 30, 50)).minutes())
    }

    @Test
    fun watchingFromTheStartMissesNothing_andAGoalAsOneJoinsIsStillSeen() {
        val offers = offers("5")
        offers.onChannels(setOf("5"), kickoff - minute)
        assertTrue(offers.missed("m", goals(1, 45, 90)).isEmpty())
        val late = offers("5")
        late.onChannels(setOf("5"), at(30) + 15_000L)
        assertTrue(late.missed("m", goals(30)).isEmpty())
        assertEquals(1, late.missed("m", goals(29)).size)
    }

    @Test
    fun aGoalSeenInSplitScreenWasSeen_andLeavingTheAppIsLeaving() {
        val offers = offers("5")
        offers.onChannels(setOf("5", "7"), at(20))
        offers.onChannels(setOf("5"), at(40))
        offers.onChannels(emptySet(), at(50))
        offers.onChannels(setOf("5"), at(70))
        assertEquals(listOf("10", "60"), offers.missed("m", goals(10, 30, 45, 60, 80)).minutes())
        assertEquals(setOf("5", "7"), offers.visited)
    }

    @Test
    fun aMeasuredDelayTellsWhenAGoalWasOnTheChannel() {
        val offers = offers("5")
        offers.onChannels(setOf("5"), at(31) - 20_000L)
        offers.onChannels(emptySet(), at(40) + 10_000L)
        // Scored 40 s before joining, shown 20 s after; and scored before leaving, shown after.
        assertEquals(listOf("40"), offers.missed("m", goals(30, 40), delayMs = 60_000L).minutes())
        assertEquals(listOf("30"), offers.missed("m", goals(30, 40)).minutes())
    }

    @Test
    fun aReckonedTimeCloseToJoiningIsNotOffered() {
        fun guessed(m: Int, half: Int) = listOf(RecapMoment("$m", at(m), half, RecapTiming.GUESSED))
        val offers = offers("5")
        offers.onChannels(setOf("5"), at(80))
        assertTrue(offers.missed("m", guessed(79, 1)).isEmpty())
        assertEquals(1, offers.missed("m", guessed(78, 1)).size)
        assertTrue(offers.missed("m", guessed(77, 2)).isEmpty())
        assertEquals(1, offers.missed("m", guessed(75, 2)).size)
    }

    @Test
    fun requestsAreSpentOnlyOnWhatTheGuideShows_andAFewADay() {
        fun ask(title: String) = RecapOffers.competitionsToAsk(listOf(program(title)), at(60))
        assertEquals(setOf("isr.cup"), ask("גביע המדינה: הפועל ת\"א - מכבי ת\"א, ישיר"))
        assertEquals(5, ask("הפועל ת\"א - מכבי ת\"א").size)
        assertTrue(ask("אולפן ליגת העל").isEmpty())
        assertTrue(ask("ברצלונה - יובנטוס").isEmpty())
        assertTrue(ask("הפועל ת\"א - מכבי ת\"א, שידור חוזר").isEmpty())
        assertTrue(ask("NBA: לייקרס - סלטיקס").isEmpty())
        assertTrue(ask("יורוליג: מכבי ת\"א - פנאתינייקוס").isEmpty())
        val offers = RecapOffers()
        assertEquals(12, (1..20).count { offers.mayAsk("$it", at(1)) })
        assertTrue("a new day", offers.mayAsk("1", at(1) + 24 * 60 * minute))
        assertFalse("just asked", offers.mayAsk("1", at(5) + 24 * 60 * minute))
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

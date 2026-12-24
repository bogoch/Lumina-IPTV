package com.example.data.football

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NationalTeamsTest {
    private fun fixture(home: String, away: String) = FootballFixture(
        eventId = "1", leagueSlug = "uefa.nations", leagueNameHe = "ליגת האומות", homeTeam = home, awayTeam = away,
        homeLogo = "", awayLogo = "", homeScore = "", awayScore = "", statusState = MatchStatusState.PRE,
        statusDetail = "", kickoffMs = 1L
    )

    @Test
    fun countriesAreFoundOnlyAsWholeNames() {
        assertEquals("אירלנד", TeamNames.hebrewName("Republic of Ireland"))
        assertEquals("צפון אירלנד", TeamNames.hebrewName("Northern Ireland"))
        assertEquals("טורקיה", TeamNames.hebrewName("Türkiye"))
        assertEquals(null, TeamNames.hebrewName("Israel Select"))
        assertTrue(TeamNames.clubsMentioned(TeamNames.normalize("חדשות ישראל וצרפת")).isEmpty())
    }

    @Test
    fun theNameOfTheCountryAloneIsNoEvidenceOfAMatch() {
        val terms = FixtureTeamTerms.of(fixture("Austria", "Israel"))
        assertEquals(MatchStreamMatcher.Evidence.NONE, terms.evidenceIn("ליגת העל ישראל, מחזור 12"))
        assertEquals(MatchStreamMatcher.Evidence.NONE, terms.evidenceIn("Israel Premier League"))
        assertEquals(MatchStreamMatcher.Evidence.ONE, terms.evidenceIn("ישיר! אוסטריה - ישראל"))
        assertEquals(MatchStreamMatcher.Evidence.BOTH, terms.evidenceIn("נבחרת ישראל מתארחת אצל אוסטריה"))
    }

    @Test
    fun cupAndSecondDivisionClubsHaveHebrewNames() {
        assertEquals("הפועל ירושלים", TeamNames.hebrewName("Hapoel Katamon Jerusalem"))
        assertEquals("מכבי בני ריינה", TeamNames.hebrewName("Maccabi Bnei Raina"))
        assertEquals("הפועל רעננה", TeamNames.hebrewName("Hapoel Ra'anana"))
        assertEquals("הפועל רמת השרון", TeamNames.hebrewName("Hapoel Ramat HaSharon"))
        assertFalse(TeamNames.searchTerms("Hapoel Acre").isEmpty())
    }
}

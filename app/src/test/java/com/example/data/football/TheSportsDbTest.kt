package com.example.data.football

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TheSportsDbTest {

    // Trimmed from the real eventsday.php answer for 12 Dec 2026 (Israeli Premier League, round 14).
    private val body = """
        {"events":[
          {"idEvent":"2493639","idLeague":"4644","strTimestamp":"2026-12-12T17:00:00","strHomeTeam":"Maccabi Tel Aviv","strAwayTeam":"Hapoel Jerusalem","intHomeScore":null,"intAwayScore":null,"strStatus":"Not Started","strHomeTeamBadge":"https://r2.thesportsdb.com/a.png","strAwayTeamBadge":"https://r2.thesportsdb.com/b.png","strVenue":"Bloomfield"},
          {"idEvent":"2493640","idLeague":"4644","strTimestamp":"2026-12-12T14:00:00","strHomeTeam":"Maccabi Haifa","strAwayTeam":"Beitar Jerusalem","intHomeScore":"2","intAwayScore":"1","strStatus":"FT"},
          {"idEvent":"2493641","idLeague":"4644","strTimestamp":"2026-12-12T16:30:00","strHomeTeam":"Hapoel Haifa","strAwayTeam":"Bnei Sakhnin","intHomeScore":null,"intAwayScore":null,"strStatus":""},
          {"idEvent":"2493642","idLeague":"4644","strTimestamp":"2026-12-12T18:00:00","strHomeTeam":"A","strAwayTeam":"B","strStatus":"PST"},
          {"idEvent":"999","idLeague":"4328","strTimestamp":"2026-12-12T15:00:00","strHomeTeam":"Arsenal","strAwayTeam":"Chelsea"}
        ]}
    """.trimIndent()

    private val now = TheSportsDb.parseTimestampUtc("2026-12-12T17:10:00")

    private val fixtures = TheSportsDb.parseEventsDay(body, "isr.1", "ליגת העל", "4644", now)

    @Test
    fun keepsOnlyTheLeagueAndDropsPostponed() {
        assertEquals(listOf("tsdb_2493639", "tsdb_2493640", "tsdb_2493641"), fixtures.map { it.eventId })
    }

    @Test
    fun statesFromStatusAndKickoff() {
        val byId = fixtures.associateBy { it.eventId }
        // Kicked off 10 minutes ago, no live feed on the free tier: shown as live.
        assertEquals(MatchStatusState.IN, byId.getValue("tsdb_2493639").statusState)
        assertEquals(MatchStatusState.POST, byId.getValue("tsdb_2493640").statusState)
        assertEquals("2", byId.getValue("tsdb_2493640").homeScore)
        // Kicked off 40 minutes ago.
        assertEquals(MatchStatusState.IN, byId.getValue("tsdb_2493641").statusState)
    }

    @Test
    fun upcomingMatchHasNoScoreAndUtcKickoff() {
        val upcoming = TheSportsDb.parseEventsDay(body, "isr.1", "ליגת העל", "4644", now - 6 * 3_600_000L)
            .first { it.eventId == "tsdb_2493639" }
        assertEquals(MatchStatusState.PRE, upcoming.statusState)
        assertEquals("", upcoming.homeScore)
        assertEquals(TheSportsDb.parseTimestampUtc("2026-12-12T17:00:00"), upcoming.kickoffMs)
        assertTrue(upcoming.homeLogo.startsWith("https://"))
        assertEquals("מכבי תל אביב", upcoming.homeNameHe)
    }
}

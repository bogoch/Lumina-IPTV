package com.example.data.football

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ESPN summary snippets from Hapoel Be'er Sheva - Juventus, 10 Dec 2026. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EspnParsingTest {

    private val client = FootballApiClient()

    private val fixture = FootballFixture(
        eventId = "1", leagueSlug = "uefa.europa", leagueNameHe = "", homeTeam = "Hapoel Be'er", awayTeam = "Juventus",
        homeLogo = "", awayLogo = "", homeScore = "0", awayScore = "5", statusState = MatchStatusState.IN,
        statusDetail = "82'", kickoffMs = 0L, homeTeamId = "13083", awayTeamId = "111"
    )

    @Test
    fun keyEvents_substitutionAndGoal_sidesFromTeamIds() {
        val json = JSONArray(
            """
            [
              {"type":{"id":"80","text":"Kickoff","type":"kickoff"},"clock":{"value":0.0,"displayValue":""}},
              {"type":{"id":"70","text":"Goal","type":"goal"},"clock":{"value":57.0,"displayValue":"1'"},
               "team":{"id":"111","displayName":"Juventus"},"scoringPlay":true,
               "participants":[{"athlete":{"displayName":"Jeff Ekhator"}},{"athlete":{"displayName":"Randal Kolo Muani"}}]},
              {"type":{"id":"76","text":"Substitution","type":"substitution"},"clock":{"value":2700.0,"displayValue":"45'"},
               "team":{"id":"13083","displayName":"Hapoel Be'er"},
               "participants":[{"athlete":{"displayName":"Yonas Malede"}},{"athlete":{"displayName":"Eliel Peretz"}}]},
              {"type":{"id":"94","text":"Yellow Card","type":"yellow-card"},"clock":{"value":3373.0,"displayValue":"57'"},
               "team":{"id":"13083","displayName":"Hapoel Be'er"},
               "participants":[{"athlete":{"displayName":"Miguel Vítor"}}]}
            ]
            """.trimIndent()
        )
        val events = client.parseKeyEvents(json, fixture)
        assertEquals(listOf("YELLOW", "SUB", "GOAL"), events.map { it.type })
        val sub = events[1]
        assertEquals("Yonas Malede", sub.playerName)
        assertEquals("Eliel Peretz", sub.secondaryPlayer)
        assertTrue(sub.isHomeTeam)
        val goal = events[2]
        assertFalse(goal.isHomeTeam)
        assertEquals("Randal Kolo Muani", goal.secondaryPlayer)
    }

    @Test
    fun roster_readsGoalsCardsAndSubstitutions() {
        val json = JSONArray(
            """
            [
              {"starter":true,"jersey":"18","formationPlace":"9","subbedOut":false,"position":{"abbreviation":"F"},
               "athlete":{"displayName":"Jeff Ekhator","shortName":"J. Ekhator"},
               "plays":[{"clock":{"displayValue":"1'"},"didScore":true},{"clock":{"displayValue":"53'"},"didScore":true}]},
              {"starter":false,"jersey":"14","formationPlace":"0","subbedIn":true,"position":{"abbreviation":"SUB"},
               "athlete":{"displayName":"Yonas Malede","shortName":"Y. Malede"},
               "plays":[{"clock":{"displayValue":"45'"},"substitution":true}]}
            ]
            """.trimIndent()
        )
        val players = client.parseRosterPlayers(json)
        assertEquals(2, players[0].goals)
        assertEquals(9, players[0].formationPlace)
        assertTrue(players[1].subbedIn)
        assertEquals("45'", players[1].subMinute)
    }

    @Test
    fun stats_possessionRoundedAndPassAccuracyComputed() {
        val home = mapOf("possessionPct" to "57.3", "totalShots" to "8", "totalPasses" to "456", "accuratePasses" to "381", "redCards" to "0")
        val away = mapOf("possessionPct" to "42.7", "totalShots" to "17", "totalPasses" to "344", "accuratePasses" to "275", "redCards" to "0")
        val rows = client.buildStatRows(home, away).associateBy { it.labelHe }
        assertEquals("57%", rows.getValue(FootballApiClient.STAT_POSSESSION).homeValue)
        assertEquals("43%", rows.getValue(FootballApiClient.STAT_POSSESSION).awayValue)
        assertEquals("84%", rows.getValue("דיוק מסירות").homeValue)
        assertFalse("no red cards row when both are 0", rows.containsKey("כרטיסים אדומים"))
    }
}

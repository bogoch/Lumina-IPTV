package com.example.data.football

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Shapes taken from ESPN's soccer summary (commentary, standings, seasonseries). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MatchExtrasTest {

    private val fixture = FootballFixture(
        eventId = "1", leagueSlug = "uefa.europa", leagueNameHe = "", homeTeam = "Hapoel Be'er", awayTeam = "Juventus",
        homeLogo = "", awayLogo = "", homeScore = "0", awayScore = "5", statusState = MatchStatusState.IN,
        statusDetail = "82'", kickoffMs = 0L, homeTeamId = "13083", awayTeamId = "111",
        homeTeamFull = "Hapoel Be'er Sheva"
    )

    private val commentary = JSONArray(
        """
        [
          {"sequence":1,"text":"First half begins."},
          {"sequence":2,"play":{"type":{"type":"goal"},"clock":{"value":57.0,"displayValue":"1'"},"period":{"number":1},
            "team":{"displayName":"Juventus"},"fieldPositionX":91.0,"fieldPositionY":44.0,
            "participants":[{"athlete":{"displayName":"Jeff Ekhator"}}]}},
          {"sequence":3,"play":{"type":{"type":"shot-off-target"},"clock":{"value":600.0,"displayValue":"10'"},"period":{"number":1},
            "team":{"displayName":"Hapoel Be'er Sheva"},"fieldPositionX":78.5,"fieldPositionY":61.0,
            "participants":[{"athlete":{"displayName":"Zahi Ahmed"}}]}},
          {"sequence":4,"play":{"type":{"type":"corner-awarded"},"clock":{"value":620.0,"displayValue":"11'"},"period":{"number":1},
            "team":{"displayName":"Hapoel Be'er Sheva"}}},
          {"sequence":5,"play":{"type":{"type":"shot-blocked"},"clock":{"value":3000.0,"displayValue":"50'"},"period":{"number":2},
            "team":{"displayName":"Juventus"},"fieldPositionX":84.0,"fieldPositionY":50.0}},
          {"sequence":6,"play":{"type":{"type":"foul"},"clock":{"value":3100.0,"displayValue":"52'"},"period":{"number":2},
            "team":{"displayName":"Juventus"}}},
          {"sequence":7,"play":{"type":{"type":"shot-on-target"},"clock":{"value":3200.0,"displayValue":"54'"},"period":{"number":2},
            "team":{"displayName":"Somebody Else"},"fieldPositionX":80.0,"fieldPositionY":50.0}}
        ]
        """
    )

    private val sides = MatchExtrasParser.teamSides(JSONObject("{}"), fixture)

    @Test
    fun shots_keepOnlyShotsWithPositionAndKnownTeam() {
        val shots = MatchExtrasParser.parseShots(commentary, sides)
        assertEquals(3, shots.size)
        val goal = shots[0]
        assertEquals(ShotOutcome.GOAL, goal.outcome)
        assertEquals(false, goal.isHome)
        assertEquals(91f, goal.depth)
        assertEquals("Jeff Ekhator", goal.player)
        // "Hapoel Be'er Sheva" in commentary maps to the home side through the full name.
        assertEquals(true, shots[1].isHome)
        assertEquals(ShotOutcome.OFF_TARGET, shots[1].outcome)
        assertEquals(ShotOutcome.BLOCKED, shots[2].outcome)
    }

    @Test
    fun pressure_weightsAttackingPlaysOnly() {
        val pressure = MatchExtrasParser.parsePressure(commentary, sides)
        // goal, shot off target, corner, blocked shot; the foul and the unknown team are left out.
        assertEquals(4, pressure.size)
        assertEquals(6f, pressure[0].weight)
        assertEquals(false, pressure[0].isHome)
        assertEquals(1.5f, pressure[2].weight)
        assertEquals(2, pressure[3].period)
    }

    @Test
    fun momentum_isNormalisedAndSigned() {
        val events = listOf(
            PressureEvent(isHome = true, clockSeconds = 60, period = 1, weight = 3f),
            PressureEvent(isHome = false, clockSeconds = 70 * 60, period = 2, weight = 6f)
        )
        val buckets = Momentum.buckets(events)
        assertEquals(18, buckets.size)
        assertTrue(buckets[0] > 0f)
        assertTrue(buckets[14] < 0f)
        assertEquals(-1f, buckets.minOrNull()!!, 0.0001f)
        assertTrue(buckets.all { it in -1f..1f })
    }

    @Test
    fun momentum_stoppageTimeFoldsIntoItsHalf() {
        val late = Momentum.buckets(listOf(PressureEvent(isHome = true, clockSeconds = 94 * 60, period = 2, weight = 2f)))
        assertEquals(18, late.size)
        assertEquals(1f, late[17], 0.0001f)
        // 45+3' in the first half stays before the half-time line (bucket 8 is 40-45).
        val firstHalf = Momentum.buckets(listOf(PressureEvent(isHome = false, clockSeconds = 48 * 60, period = 1, weight = 2f)))
        assertEquals(-1f, firstHalf[8], 0.0001f)
    }

    @Test
    fun momentum_extraTimeSpans120() {
        val events = listOf(PressureEvent(isHome = true, clockSeconds = 100 * 60, period = 3, weight = 2f))
        assertEquals(24, Momentum.buckets(events).size)
    }

    @Test
    fun shots_fractionPositionsAreScaled() {
        val arr = JSONArray(
            """[{"play":{"type":{"type":"shot-on-target"},"team":{"displayName":"Juventus"},"fieldPositionX":0.9,"fieldPositionY":0.4}}]"""
        )
        val shot = MatchExtrasParser.parseShots(arr, sides).single()
        assertEquals(90f, shot.depth, 0.01f)
        assertEquals(40f, shot.width, 0.01f)
    }

    @Test
    fun sides_ambiguousPartialNameIsSkipped() {
        val derby = fixture.copy(homeTeam = "Hapoel Tel Aviv", homeTeamFull = "", awayTeam = "Hapoel Haifa", awayTeamId = "2")
        val derbySides = MatchExtrasParser.teamSides(JSONObject("{}"), derby)
        val arr = JSONArray(
            """[{"play":{"type":{"type":"corner-awarded"},"team":{"displayName":"Hapoel"}}},
                {"play":{"type":{"type":"corner-awarded"},"team":{"displayName":"Haifa"}}}]"""
        )
        val pressure = MatchExtrasParser.parsePressure(arr, derbySides)
        assertEquals(1, pressure.size)
        assertEquals(false, pressure[0].isHome)
    }

    @Test
    fun momentum_emptyIsFlat() {
        assertTrue(Momentum.buckets(emptyList()).all { it == 0f })
    }

    @Test
    fun standings_readStatsByName() {
        val standings = JSONObject(
            """
            {"header":"Europa League","groups":[{"standings":{"entries":[
              {"team":"Juventus","id":"111","logo":[{"href":"https://a.espncdn.com/juve.png"}],"stats":[
                {"name":"rank","value":2.0},{"name":"gamesPlayed","value":6.0},{"name":"wins","value":5.0},
                {"name":"ties","value":0.0},{"name":"losses","value":1.0},
                {"name":"pointDifferential","value":9.0,"displayValue":"+9"},{"name":"points","value":15.0}]},
              {"team":"Hapoel Be'er Sheva","id":"13083","stats":[
                {"name":"rank","value":20.0},{"name":"gamesPlayed","value":6.0},{"name":"wins","value":2.0},
                {"name":"ties","value":1.0},{"name":"losses","value":3.0},
                {"name":"pointDifferential","value":-3.0,"displayValue":"-3"},{"name":"points","value":7.0}]},
              {"team":"Lyon","id":"167","stats":[
                {"name":"rank","value":1.0},{"name":"gamesPlayed","value":6.0},{"name":"wins","value":5.0},
                {"name":"ties","value":1.0},{"name":"losses","value":0.0},
                {"name":"pointDifferential","value":11.0,"displayValue":"+11"},{"name":"points","value":16.0}]}
            ]}}]}
            """
        )
        val rows = MatchExtrasParser.parseStandings(standings)
        assertEquals(listOf("Lyon", "Juventus", "Hapoel Be'er Sheva"), rows.map { it.teamName })
        val juve = rows[1]
        assertEquals(15, juve.points)
        assertEquals("+9", juve.goalDiff)
        assertEquals(0, juve.draws)
        assertEquals("https://a.espncdn.com/juve.png", juve.logo)
        assertEquals("-3", rows[2].goalDiff)
    }

    @Test
    fun standings_missingIsEmpty() {
        assertTrue(MatchExtrasParser.parseStandings(null).isEmpty())
        assertTrue(MatchExtrasParser.parseStandings(JSONObject("{\"groups\":[]}")).isEmpty())
    }

    @Test
    fun headToHead_countsFromFixtureHomeTeam() {
        val series = JSONArray(
            """
            [{"type":"head-to-head","events":[
              {"status":"post","date":"2016-10-20T19:00Z","competitors":[
                {"homeAway":"home","score":"0","team":{"id":"111","displayName":"Juventus"}},
                {"homeAway":"away","score":"1","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}}]},
              {"status":"post","date":"2017-11-02T20:00Z","competitors":[
                {"homeAway":"home","score":"2","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}},
                {"homeAway":"away","score":"2","team":{"id":"111","displayName":"Juventus"}}]},
              {"status":"post","date":"2026-12-10T17:45Z","competitors":[
                {"homeAway":"home","score":"0","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}},
                {"homeAway":"away","score":"5","team":{"id":"111","displayName":"Juventus"}}]},
              {"status":"pre","date":"2027-01-10T17:45Z","competitors":[
                {"homeAway":"home","score":"","team":{"id":"111","displayName":"Juventus"}},
                {"homeAway":"away","score":"","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}}]}
            ]}]
            """
        )
        val h2h = MatchExtrasParser.parseHeadToHead(series, fixture)
        assertNotNull(h2h)
        h2h!!
        assertEquals(1, h2h.homeWins)
        assertEquals(1, h2h.draws)
        assertEquals(1, h2h.awayWins)
        assertEquals(3, h2h.matches.size)
        // Newest first.
        assertEquals("5", h2h.matches[0].awayScore)
        assertEquals("Juventus", h2h.matches[2].homeName)
    }

    @Test
    fun headToHead_skipsCurrentMatchAndFallsBackToNames() {
        val series = JSONArray(
            """
            [{"type":"head-to-head","events":[
              {"id":"1","status":"post","date":"2026-12-10T17:45Z","competitors":[
                {"homeAway":"home","score":"0","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}},
                {"homeAway":"away","score":"5","team":{"id":"111","displayName":"Juventus"}}]},
              {"id":"9","status":"post","date":"2016-10-20T19:00Z","competitors":[
                {"homeAway":"home","score":"2","team":{"id":"13083","displayName":"Hapoel Be'er Sheva"}},
                {"homeAway":"away","score":"0","team":{"id":"111","displayName":"Juventus"}}]}
            ]}]
            """
        )
        val noIds = fixture.copy(homeTeamId = "", awayTeamId = "")
        val h2h = MatchExtrasParser.parseHeadToHead(series, noIds)!!
        assertEquals(1, h2h.matches.size)
        assertEquals(1, h2h.homeWins)
        assertEquals(0, h2h.awayWins)
    }

    @Test
    fun headToHead_absentIsNull() {
        assertNull(MatchExtrasParser.parseHeadToHead(null, fixture))
        assertNull(MatchExtrasParser.parseHeadToHead(JSONArray("[{\"type\":\"season\",\"events\":[]}]"), fixture))
    }
}

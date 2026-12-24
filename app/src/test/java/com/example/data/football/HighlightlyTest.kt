package com.example.data.football

import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Real Highlightly answers for Maccabi Tel Aviv 2-0 Ironi Tiberias, 5 Dec 2026 (saved in test resources). */
@RunWith(RobolectricTestRunner::class)
class HighlightlyTest {

    private fun resource(name: String): String =
        javaClass.getResource("/highlightly/$name")!!.readText()

    private val matchJson = JSONObject(resource("match.json"))
    private val fixture = Highlightly.parseMatch(matchJson, "isr.1", "ליגת העל")!!
    private val api = FootballApiClient()

    @Test
    fun parsesTheDayList() {
        val list = Highlightly.parseMatchList(resource("matches_day.json"), "isr.1", "ליגת העל", "326717")
        assertEquals(4, list.size)
        assertTrue(list.all { it.eventId.startsWith("hl_") && it.isFinished })
        val haifa = list.first { it.homeTeam == "Hapoel Haifa" }
        assertEquals("0", haifa.homeScore)
        assertEquals("2", haifa.awayScore)
        assertEquals(Highlightly.parseTimestampUtc("2026-12-05T17:30:00"), haifa.kickoffMs)
    }

    @Test
    fun matchStates() {
        assertEquals(MatchStatusState.PRE, Highlightly.stateOf("Not started"))
        assertEquals(MatchStatusState.IN, Highlightly.stateOf("Second half"))
        assertEquals(MatchStatusState.IN, Highlightly.stateOf("Half time"))
        assertEquals(MatchStatusState.POST, Highlightly.stateOf("Finished after penalties"))
        assertNull(Highlightly.stateOf("Postponed"))
        assertEquals("hl_1323788301", fixture.eventId)
        assertEquals("2", fixture.homeScore)
        assertEquals("סיום", fixture.statusDetail)
    }

    @Test
    fun eventsNewestFirstWithSubsAndPenalties() {
        val events = Highlightly.parseEvents(matchJson.optJSONArray("events"), fixture)
        // 17 in the feed, the VAR review is dropped.
        assertEquals(16, events.size)
        assertEquals("90+2'", events.first().minute)
        val goals = events.filter { it.type == "GOAL" }
        assertEquals(listOf("Dor Peretz", "Mohamed Ali Camara"), goals.map { it.playerName })
        assertTrue(goals.first().isPenalty)
        assertEquals("Itamar Noy", goals.last().secondaryPlayer)
        assertTrue(goals.all { it.isHomeTeam })
        // In a substitution the player coming on is the main name, the one going off secondary.
        val firstSub = events.last()
        assertEquals("SUB", firstSub.type)
        assertEquals("Osher Davida", firstSub.playerName)
        assertEquals("Hisham Layous", firstSub.secondaryPlayer)
        assertEquals("RED", events.first { it.playerName == "ofek melika" }.type)
        // The half-time substitution ("45") comes after first-half stoppage time ("45+3").
        val halfTimeSub = events.indexOfFirst { it.playerName == "Mansour Badjie" }
        val stoppageCard = events.indexOfFirst { it.minute == "45+3'" }
        assertTrue(halfTimeSub < stoppageCard)
        assertFalse(events.first { it.playerName == "Mansour Badjie" }.isHomeTeam)
    }

    @Test
    fun statisticsMatchTheEspnRows() {
        val (home, away) = Highlightly.statsMaps(matchJson.optJSONArray("statistics"), fixture)!!
        val rows = api.buildStatRows(home, away).associateBy { it.labelHe }
        assertEquals("56%", rows.getValue(FootballApiClient.STAT_POSSESSION).homeValue)
        assertEquals("44%", rows.getValue(FootballApiClient.STAT_POSSESSION).awayValue)
        assertEquals("3.30", rows.getValue("שערים צפויים").homeValue)
        assertEquals("24", rows.getValue("בעיטות").homeValue)
        assertEquals("16", rows.getValue("בעיטות").awayValue)
        assertEquals("10", rows.getValue("בעיטות למסגרת").homeValue)
        assertEquals("8", rows.getValue("קרנות").homeValue)
        assertEquals("88%", rows.getValue("דיוק מסירות").homeValue)
        assertEquals("84%", rows.getValue("דיוק מסירות").awayValue)
    }

    @Test
    fun lineupsSitOnTheirFormationLines() {
        val (home, away) = Highlightly.parseLineups(resource("lineups.json"))!!
        assertEquals("4-1-4-1", home.formation)
        assertEquals(11, home.starters.size)
        assertEquals(9, home.subs.size)
        assertEquals(listOf(1, 4, 1, 4, 1), LineupLayout.rows(home.starters, home.formation).map { it.size })
        assertEquals("O. Melika", LineupLayout.rows(home.starters, home.formation).first().single().name)
        assertEquals(listOf(1, 4, 2, 3, 1), LineupLayout.rows(away.starters, away.formation).map { it.size })
    }

    @Test
    fun lineupPlayersGetGoalsCardsAndSubsById() {
        val (home, _) = Highlightly.parseLineups(resource("lineups.json"))!!
        val events = matchJson.optJSONArray("events")
        val starters = Highlightly.annotate(home.starters, events).associateBy { it.name }
        assertEquals(1, starters.getValue("M. Camara").goals)
        assertEquals(1, starters.getValue("M. Camara").yellowCards)
        assertEquals(1, starters.getValue("Dor Peretz").goals)
        assertEquals(1, starters.getValue("O. Melika").redCards)
        assertTrue(starters.getValue("H. Layous").subbedOut)
        assertEquals("19'", starters.getValue("H. Layous").subMinute)
    }

    // --- Client: caching and the daily allowance ---

    private class FakeServer(private val code: Int = 200, private val remaining: Int = 90) : Interceptor {
        val paths = mutableListOf<String>()
        val keys = mutableListOf<String?>()
        var matchBody: String = ""
        var dayBody: String = ""
        var lineupBody: String = ""

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            paths += req.url.encodedPath
            keys += req.header("x-rapidapi-key")
            val body = when {
                req.url.encodedPath.startsWith("/lineups/") -> lineupBody
                req.url.encodedPath.startsWith("/matches/") -> matchBody
                else -> dayBody
            }
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("x")
                .header("x-ratelimit-requests-limit", "100")
                .header("x-ratelimit-requests-remaining", remaining.toString())
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun client(server: FakeServer, key: String = "k", now: () -> Long) =
        HighlightlyClient(
            OkHttpClient.Builder().addInterceptor(server).build(),
            keyProvider = { key },
            statRows = { h, a -> api.buildStatRows(h, a) },
            clock = now,
            baseUrl = "https://example.invalid"
        )

    private fun liveMatchBody(): String {
        val m = JSONObject(resource("match.json"))
        m.put("state", JSONObject("""{"clock":60,"score":{"current":"1 - 0"},"description":"Second half"}"""))
        return JSONArray().put(m).toString()
    }

    @Test
    fun liveDetailsAreCachedForThreeMinutesAndLineupsFetchedOnce() = runTest {
        val server = FakeServer().apply {
            matchBody = liveMatchBody()
            lineupBody = resource("lineups.json")
        }
        var now = Highlightly.parseTimestampUtc("2026-12-05T14:00:00")
        val hl = client(server) { now }

        val first = hl.details(fixture, QuotaUse.USER)!!
        assertEquals(listOf("/matches/1323788301", "/lineups/1323788301"), server.paths)
        assertTrue(first.fixture.isLive)
        assertEquals(11, first.homeStarters.size)
        assertEquals("k", server.keys.first())
        assertEquals(90, hl.usage.value.remaining)

        now += 60_000L
        hl.details(fixture, QuotaUse.USER)
        assertEquals(2, server.paths.size)

        now += 3 * 60_000L
        val third = hl.details(fixture, QuotaUse.USER)!!
        assertEquals(3, server.paths.size)
        assertEquals("/matches/1323788301", server.paths.last())
        assertEquals(11, third.homeStarters.size)
    }

    @Test
    fun cacheOnlyNeverCallsTheServer() = runTest {
        val server = FakeServer().apply { dayBody = resource("matches_day.json") }
        val hl = client(server) { Highlightly.parseTimestampUtc("2026-12-06T10:00:00") }
        assertNull(hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.CACHE_ONLY))
        assertNull(hl.details(fixture, QuotaUse.CACHE_ONLY))
        assertTrue(server.paths.isEmpty())

        assertEquals(4, hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.USER)!!.size)
        assertEquals(4, hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.CACHE_ONLY)!!.size)
        // A past day is kept for hours.
        assertEquals(4, hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.USER)!!.size)
        assertEquals(1, server.paths.size)
    }

    @Test
    fun noKeyMeansNoCallsAndOtherLeaguesAreIgnored() = runTest {
        val server = FakeServer()
        val hl = client(server, key = "") { 0L }
        assertNull(hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.USER))
        val withKey = client(server) { 0L }
        assertNull(withKey.scoreboard("eng.1", "פרמייר ליג", "2026-12-05", QuotaUse.USER))
        assertTrue(server.paths.isEmpty())
    }

    @Test
    fun refusedKeyStopsFurtherCalls() = runTest {
        val server = FakeServer(code = 403)
        val hl = client(server) { 0L }
        assertNull(hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.USER))
        assertEquals(HighlightlyUsage.Status.INVALID_KEY, hl.usage.value.status)
        hl.details(fixture, QuotaUse.USER)
        assertEquals(1, server.paths.size)
        hl.resetUsage()
        assertNotNull(hl.usage.value)
    }

    @Test
    fun exhaustedAllowanceStopsUntilTomorrow() = runTest {
        val server = FakeServer(remaining = 0).apply { dayBody = resource("matches_day.json") }
        var now = Highlightly.parseTimestampUtc("2026-12-06T10:00:00")
        val hl = client(server) { now }
        hl.scoreboard("isr.1", "ליגת העל", "2026-12-05", QuotaUse.USER)
        hl.details(fixture, QuotaUse.USER)
        assertEquals(1, server.paths.size)
        now += 24 * 60 * 60_000L
        hl.details(fixture, QuotaUse.USER)
        assertEquals(2, server.paths.size)
    }

    private fun cupMatch(id: Int, date: String, state: String) =
        """{"id":$id,"date":"$date","state":{"description":"$state","score":{"current":"1 - 0"}},"league":{"id":327568},
            "homeTeam":{"id":1,"name":"Hapoel Tel Aviv"},"awayTeam":{"id":2,"name":"Maccabi Tel Aviv"}}"""

    private fun cupSeason(total: Int, vararg matches: String) =
        """{"data":[${matches.joinToString(",")}],"pagination":{"totalCount":$total,"offset":0,"limit":100}}"""

    @Test
    fun aCupSeasonIsOneRequestForAllItsDays() = runTest {
        val server = FakeServer().apply {
            dayBody = cupSeason(2, cupMatch(1, "2026-12-20T12:00:00.000Z", "Finished"), cupMatch(2, "2026-12-27T12:00:00.000Z", "Not started"))
        }
        var now = Highlightly.parseTimestampUtc("2026-12-24T10:00:00")
        val hl = client(server) { now }
        assertNull(hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.CACHE_ONLY))
        assertTrue(server.paths.isEmpty())

        assertEquals(listOf("hl_2"), hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.USER)!!.map { it.eventId })
        assertEquals(listOf("hl_1"), hl.scoreboard("isr.cup", "גביע", "2026-12-20", QuotaUse.USER)!!.map { it.eventId })
        assertTrue(hl.scoreboard("isr.cup", "גביע", "2026-12-24", QuotaUse.USER)!!.isEmpty())
        assertEquals(1, hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.CACHE_ONLY)!!.size)
        assertEquals(1, server.paths.size)
        // An answer from the season's list is as old as the list.
        assertEquals(now, hl.scoreboardFetchedAtMs("isr.cup", "2026-12-27"))

        // The match began: its day is asked for, and again only after three minutes.
        now = Highlightly.parseTimestampUtc("2026-12-24T23:00:00") + 61 * 3_600_000L
        hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.USER)
        val asked = server.paths.size
        now += 60_000L
        server.dayBody = cupSeason(1, cupMatch(2, "2026-12-27T12:00:00.000Z", "Second half"))
        assertFalse(hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.USER)!!.single().isLive)
        now += 3 * 60_000L
        assertTrue(hl.scoreboard("isr.cup", "גביע", "2026-12-27", QuotaUse.USER)!!.single().isLive)
        assertEquals(asked + 1, server.paths.size)
    }

    @Test
    fun aCupSeasonThatIsNotWholeIsNotTrusted() = runTest {
        val server = FakeServer().apply { dayBody = cupSeason(130, cupMatch(1, "2026-12-20T12:00:00.000Z", "Finished")) }
        val hl = client(server) { Highlightly.parseTimestampUtc("2026-12-24T10:00:00") }
        hl.scoreboard("isr.cup", "גביע", "2026-12-20", QuotaUse.USER)
        hl.scoreboard("isr.cup", "גביע", "2026-12-21", QuotaUse.USER)
        // The season once, then each day by itself.
        assertEquals(3, server.paths.size)
    }

    @Test
    fun aScoreFromTheDetailsIsNotReplacedByTheOlderSeasonList() = runTest {
        val server = FakeServer().apply {
            dayBody = cupSeason(1, cupMatch(1323788301, "2026-12-05T13:30:00.000Z", "Not started"))
            matchBody = liveMatchBody()
            lineupBody = resource("lineups.json")
        }
        var now = Highlightly.parseTimestampUtc("2026-12-05T13:20:00")
        val hl = client(server) { now }
        val upcoming = hl.scoreboard("isr.cup", "גביע", "2026-12-05", QuotaUse.USER)!!.single()
        now += 30 * 60_000L
        assertTrue(hl.details(upcoming, QuotaUse.USER)!!.fixture.isLive)
        assertTrue(hl.scoreboard("isr.cup", "גביע", "2026-12-05", QuotaUse.CACHE_ONLY)!!.single().isLive)
    }

    @Test
    fun lookingAheadFetchesTheSeasonOfACupAndNothingElse() = runTest {
        val server = FakeServer().apply { dayBody = cupSeason(1, cupMatch(2, "2026-12-27T12:00:00.000Z", "Not started")) }
        val hl = client(server) { Highlightly.parseTimestampUtc("2026-12-24T10:00:00") }
        val found = (25..30).flatMap { hl.scoreboard("isr.cup", "גביע", "2026-12-$it", QuotaUse.SEASON_ONLY).orEmpty() }
        assertEquals(listOf("hl_2"), found.map { it.eventId })
        assertNull(hl.scoreboard("isr.1", "ליגת העל", "2026-12-26", QuotaUse.SEASON_ONLY))
        assertEquals(1, server.paths.size)
    }

    @Test
    fun aSeasonBeginsInJuly() {
        assertEquals(2026, Highlightly.seasonOf("2026-07-16"))
        assertEquals(2026, Highlightly.seasonOf("2026-12-27"))
        assertEquals(2025, Highlightly.seasonOf("2026-05-26"))
    }
}

package com.example.data.football

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScoreboardDayTest {
    private fun client(key: String = "", body: (host: String) -> String) = FootballApiClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body(chain.request().url.host).toResponseBody("application/json".toMediaType())).build()
        }.build(),
        highlightlyKey = { key }
    )

    private fun espn(id: String, status: String, state: String) = """
        {"id":"$id","date":"2026-12-22T20:00Z","competitions":[{"status":{"type":{"name":"$status","state":"$state"}},
         "competitors":[{"homeAway":"home","team":{"shortDisplayName":"H$id"}},{"homeAway":"away","team":{"shortDisplayName":"A$id"}}]}]}"""

    /** ESPN on 22 and 23 December; matches of the 22nd are in [yesterday], of the 23rd in "today". */
    private fun clientAt(
        hour: Int, yesterday: String, asked: MutableList<String> = mutableListOf(), clock: () -> Long = { localTime(23, hour) }
    ) = FootballApiClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val day = chain.request().url.queryParameter("dates").orEmpty()
            synchronized(asked) { asked += day }
            val events = when (day) {
                "20261222" -> yesterday
                "20261223" -> espn("today", "STATUS_SCHEDULED", "pre")
                else -> ""
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("{\"events\":[$events]}".toResponseBody("application/json".toMediaType())).build()
        }.build(),
        clock = clock
    )

    private fun localTime(day: Int, hour: Int, minute: Int = 30) =
        java.util.Calendar.getInstance().apply { clear(); set(2026, java.util.Calendar.DECEMBER, day, hour, minute) }.timeInMillis

    private fun espnAt(id: String, state: String, kickoffMs: Long): String {
        val iso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(kickoffMs))
        return espn(id, "STATUS", state).replace("2026-12-22T20:00Z", iso)
    }

    private fun failing(respond: (okhttp3.Request) -> Pair<Int, String>) = FootballApiClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val (code, body) = respond(chain.request())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("x")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
    )

    @Test
    fun offlineDayIsMarkedFailed() = runBlocking {
        val day = failing { throw java.io.IOException("offline") }.fetchScoreboardDay(setOf("eng.1"), 1)
        assertEquals(true, day.failed)
        assertEquals(0, day.fixtures.size)
    }

    @Test
    fun errorReplyIsMarkedFailedAndNoMatchesIsNot() = runBlocking {
        assertEquals(true, failing { 500 to "" }.fetchScoreboardDay(setOf("eng.1"), 1).failed)
        assertEquals(false, failing { 200 to "{\"events\":[]}" }.fetchScoreboardDay(setOf("eng.1"), 1).failed)
    }

    @Test
    fun matchStillPlayingAfterMidnightStaysInToday() = runBlocking {
        val events = listOf(
            espnAt("live", "in", localTime(22, 22)),
            espnAt("over", "post", localTime(22, 20)),
            espnAt("stuck", "in", localTime(22, 18))
        ).joinToString(",")
        assertEquals(listOf("live", "today"), clientAt(0, events).fetchToday(setOf("eng.1")).fixtures.map { it.eventId })
    }

    @Test
    fun yesterdayIsNotAskedForDuringTheDay() = runBlocking {
        val asked = mutableListOf<String>()
        val day = clientAt(4, espnAt("live", "in", localTime(22, 22)), asked).fetchToday(setOf("eng.1"))
        assertEquals(listOf("today"), day.fixtures.map { it.eventId })
        assertEquals(listOf("20261223"), asked)
    }

    @Test
    fun yesterdayIsAskedAgainSoonOnlyWhileAMatchIsStillPlaying() = runBlocking {
        val leagues = setOf("eng.1")
        fun MutableList<String>.yesterday() = count { it == "20261222" }

        val quiet = mutableListOf<String>()
        var now = localTime(23, 0)
        val client = clientAt(0, espnAt("over", "post", localTime(22, 20)), quiet) { now }
        repeat(2) { client.fetchToday(leagues) }
        assertEquals(1, quiet.yesterday())
        client.fetchToday(leagues, QuotaUse.USER)
        assertEquals("the viewer always gets it", 2, quiet.yesterday())
        client.fetchToday(setOf("esp.1"))
        assertEquals("other leagues", 3, quiet.yesterday())
        now += 5 * 60_000L
        client.fetchToday(setOf("esp.1"))
        assertEquals("never stops for good", 4, quiet.yesterday())

        val live = mutableListOf<String>()
        val busy = clientAt(0, espnAt("live", "in", localTime(22, 22)), live)
        repeat(2) { busy.fetchToday(leagues) }
        assertEquals(2, live.yesterday())
    }

    @Test
    fun afterMidnightTheBackgroundCheckSpendsNoHighlightlyRequests() = runBlocking {
        val hosts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val client = FootballApiClient(
            OkHttpClient.Builder().addInterceptor { chain ->
                hosts += chain.request().url.host
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("{\"events\":[]}".toResponseBody("application/json".toMediaType())).build()
            }.build(),
            highlightlyKey = { "k" },
            clock = { localTime(23, 0) }
        )
        client.fetchToday(setOf("isr.1"))
        assertEquals(setOf("site.api.espn.com", "www.thesportsdb.com"), hosts.toSet())
    }

    @Test
    fun halfTimeIsReadFromTheStatusAndNotFromLettersInsideWords() = runBlocking {
        fun live(id: String, name: String, detail: String) = espn(id, name, "in")
            .replace(""""state":"in"""", """"state":"in","shortDetail":"$detail"""")
        val events = listOf(
            live("1", "STATUS_HALFTIME", "HT"),
            live("2", "STATUS_SECOND_HALF", "2nd Half"),
            live("3", "STATUS_DELAYED", "Floodlight failure"),
            live("4", "STATUS_SECOND_HALF", "46'")
        )
        val day = client { """{"events":[${events.joinToString(",")}]}""" }.fetchScoreboardDay(setOf("eng.1"))
        assertEquals(listOf("1"), day.fixtures.filter { it.isHalfTime }.map { it.eventId })
        assertEquals(listOf("1"), day.fixtures.filter { it.statusDetail == "מחצית" }.map { it.eventId })
    }

    private fun List<FootballFixture>.off() = filter { it.calledOff }.map { it.eventId }

    @Test
    fun espnPostponedIsNotTakenForFinished() = runBlocking {
        val events = listOf(
            espn("1", "STATUS_POSTPONED", "post"), espn("2", "STATUS_CANCELED", "post"),
            espn("3", "STATUS_FULL_TIME", "post"), espn("4", "STATUS_SCHEDULED", "pre"), espn("5", "STATUS_ABANDONED", "post")
        )
        val day = client { """{"events":[${events.joinToString(",")}]}""" }.fetchScoreboardDay(setOf("eng.1"))
        assertEquals(setOf("1", "2"), day.fresh.off().toSet())
        assertEquals(5, day.fixtures.size)
    }

    @Test
    fun theSportsDbPostponedIsReportedButNotListed() = runBlocking {
        val day = client { host ->
            if ("thesportsdb" !in host) """{"events":[]}"""
            else """{"events":[
              {"idEvent":"1","idLeague":"4644","strTimestamp":"2026-12-22T18:00:00","strHomeTeam":"A","strAwayTeam":"B","strStatus":"PST"},
              {"idEvent":"2","idLeague":"4644","strTimestamp":"2026-12-22T18:00:00","strHomeTeam":"C","strAwayTeam":"D","strStatus":"ABD"}]}"""
        }.fetchScoreboardDay(setOf("isr.1"))
        assertEquals(emptyList<FootballFixture>(), day.fixtures)
        assertEquals(listOf("tsdb_1"), day.fresh.off())
        assertEquals("the widget must hear about it", listOf("tsdb_1"), day.withCalledOff.off())
    }

    @Test
    fun cachedHighlightlyAnswerIsNotFresh() = runBlocking {
        val client = client(key = "k") {
            """{"data":[{"id":7,"date":"2099-12-22T18:00:00.000Z","state":{"description":"Postponed"},
               "homeTeam":{"id":1,"name":"A"},"awayTeam":{"id":2,"name":"B"}}]}"""
        }
        val first = client.fetchScoreboardDay(setOf("isr.1"), 0, QuotaUse.USER)
        assertEquals(listOf("hl_7"), first.fresh.off())
        assertEquals(emptyList<FootballFixture>(), first.fixtures)
        Thread.sleep(20)
        assertEquals(emptyList<FootballFixture>(), client.fetchScoreboardDay(setOf("isr.1"), 0, QuotaUse.USER).fresh)
    }

    @Test
    fun cupsAreAskedOnlyFromHighlightly_andInTheBackgroundFromNobody() = runBlocking {
        val hosts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        fun cups(key: String) = client(key) { hosts += it; """{"data":[],"pagination":{"totalCount":0}}""" }
        val background = cups("k").fetchScoreboardDay(setOf("isr.cup", "isr.toto", "isr.super"))
        assertEquals(emptySet<String>(), hosts.toSet())
        // Goal polling drops an answer that failed.
        assertEquals(false, background.failed)
        assertEquals(false, cups("").fetchScoreboardDay(setOf("isr.cup"), 0, QuotaUse.USER).failed)
        assertEquals(emptySet<String>(), hosts.toSet())
        assertEquals(false, cups("k").fetchScoreboardDay(setOf("isr.cup"), 0, QuotaUse.USER).failed)
        assertEquals(setOf("soccer.highlightly.net"), hosts.toSet())
        assertEquals(true, client("k") { "not json" }.fetchScoreboardDay(setOf("isr.cup"), 0, QuotaUse.USER).failed)
    }

    private fun askedFor(month: Int): Pair<Set<String>, List<FootballFixture>> {
        val asked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val client = FootballApiClient(
            OkHttpClient.Builder().addInterceptor { chain ->
                val league = chain.request().url.pathSegments.let { it[it.size - 2] }
                asked += league
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("""{"events":[${espn(league, "STATUS_SCHEDULED", "pre")}]}""".toResponseBody("application/json".toMediaType())).build()
            }.build(),
            clock = { java.util.Calendar.getInstance().apply { clear(); set(2026, month - 1, 15, 12, 0) }.timeInMillis }
        )
        val day = runBlocking { client.fetchScoreboardDay(setOf("uefa.europa", "eng.1")) }
        return asked.toSet() to day.fixtures
    }

    @Test
    fun qualifiersComeWithTheirCompetition_inTheSummerOnly() {
        assertEquals(setOf("uefa.europa", "eng.1"), askedFor(12).first)
        val (asked, fixtures) = askedFor(7)
        assertEquals(setOf("uefa.europa", "uefa.europa_qual", "eng.1"), asked)
        val qualifier = fixtures.first { it.leagueSlug == "uefa.europa_qual" }
        assertEquals("הליגה האירופית", qualifier.leagueNameHe)
        assertEquals("uefa.europa", FootballDirectory.canonicalLeagueSlug(qualifier.leagueSlug))
    }

    @Test
    fun ofTheNationsLeagueOnlyIsraelIsListed() = runBlocking {
        fun match(id: String, home: String, away: String) =
            espn(id, "STATUS_SCHEDULED", "pre").replace("\"H$id\"", "\"$home\"").replace("\"A$id\"", "\"$away\"")
        val body = """{"events":[${match("1", "Austria", "Israel")},${match("2", "France", "Italy")}]}"""
        val day = client { body }.fetchScoreboardDay(setOf("uefa.nations"))
        assertEquals(listOf("1"), day.fixtures.map { it.eventId })
        assertEquals("אוסטריה" to "ישראל", day.fixtures.single().let { it.homeNameHe to it.awayNameHe })
    }
}

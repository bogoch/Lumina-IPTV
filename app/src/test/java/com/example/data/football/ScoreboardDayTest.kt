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
}

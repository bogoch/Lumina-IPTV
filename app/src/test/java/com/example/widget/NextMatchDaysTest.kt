package com.example.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.football.FootballApiClient
import com.example.data.football.FootballFixture
import com.example.data.football.QuotaUse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

/** Loading the days after tomorrow for the widget. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NextMatchDaysTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val leagues = setOf("eng.1", "isr.1")
    private val teams = setOf("Arsenal")
    private val hour = 3_600_000L
    private val now = System.currentTimeMillis()

    private val hosts: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val published = mutableListOf<FootballFixture>()
    private var online = true

    /** ESPN has one match a day, TheSportsDB one postponed match a day; a Highlightly key is set. */
    private val client = FootballApiClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            hosts += url.host
            val date = url.queryParameter("dates").orEmpty()
            val body = when {
                !online -> "{}"
                "thesportsdb" in url.host -> """{"events":[{"idEvent":"${url.queryParameter("d")}","idLeague":"4644",
                    "strTimestamp":"${url.queryParameter("d")}T18:00:00","strHomeTeam":"A","strAwayTeam":"B","strStatus":"PST"}]}"""
                "eng.1" in url.encodedPath -> """{"events":[{"id":"$date","date":"2026-12-22T20:00Z","competitions":[{
                    "status":{"type":{"name":"STATUS_SCHEDULED","state":"pre"}},"competitors":[
                    {"homeAway":"home","team":{"shortDisplayName":"Arsenal"}},{"homeAway":"away","team":{"shortDisplayName":"Everton"}}]}]}]}"""
                else -> """{"events":[]}"""
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build(),
        highlightlyKey = { "k" }
    )

    private suspend fun load(at: Long = now, teams: Set<String> = this.teams) = NextMatchDays.load(
        leagues, teams, NextMatchStore.daysLog(context), client::fetchScoreboardDay, { published += it }, at
    )

    @Test
    fun loadsFiveDaysAndNeverAsksHighlightly() = runBlocking {
        load()
        assertEquals(setOf("site.api.espn.com", "www.thesportsdb.com"), hosts.toSet())
        assertEquals(15, hosts.size)
        assertEquals(5, published.count { !it.calledOff })
        assertEquals("postponed ones are passed on too", 5, published.count { it.calledOff })
    }

    @Test
    fun loadsAgainOnlyAfterTwelveHoursOrForOtherTeams() = runBlocking {
        load()
        hosts.clear()
        load(now + 11 * hour)
        assertEquals(0, hosts.size)
        load(now + 11 * hour, setOf("Everton"))
        assertEquals(15, hosts.size)
        load(now + 23 * hour, setOf("Everton"))
        assertEquals(30, hosts.size)
        load(now, setOf("Everton"))
        assertEquals("the clock was set back", 45, hosts.size)
    }

    @Test
    fun withoutTeamsNothingIsLoaded() = runBlocking {
        load(teams = emptySet())
        assertEquals(0, hosts.size)
    }

    @Test
    fun anOfflineStartDoesNotBlockTheNextOne() = runBlocking {
        online = false
        load()
        assertTrue(published.isEmpty())
        assertNull(NextMatchStore.daysLog(context).read())
        online = true
        load(now + hour)
        assertEquals(5, published.count { !it.calledOff })
    }

    @Test
    fun aLoadThatWasReplacedStopsAndIsNotRemembered() = runBlocking {
        val asked = mutableListOf<Int>()
        val started = CompletableDeferred<Unit>()
        val job = launch {
            NextMatchDays.load(leagues, teams, NextMatchStore.daysLog(context), { _, day, quota ->
                assertEquals(QuotaUse.CACHE_ONLY, quota)
                asked += day
                started.complete(Unit)
                awaitCancellation()
            }, { published += it })
        }
        started.await()
        job.cancel()
        job.join()
        assertEquals(listOf(2), asked)
        assertNull(NextMatchStore.daysLog(context).read())
    }
}

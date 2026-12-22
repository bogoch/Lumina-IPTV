package com.example.data.iptv

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.LuminaDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** What a guide refresh leaves in the database when some of its feeds could not be downloaded. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EpgRefreshKeepsGuideTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = System.currentTimeMillis()
    private val hour = 3_600_000L
    private val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    /** Host to body; a host that is missing answers 503. */
    private val feeds = HashMap<String, () -> String>()
    private lateinit var db: LuminaDatabase
    private lateinit var repo: IptvCatalogRepository

    private val channels = listOf("1" to "Alpha Docs", "2" to "Beta Docs").map { (id, name) ->
        CachedChannelEntity("u$id", "pl", id, 1, name, "Documentary", "", "", "")
    }
    private val profile = PlaylistProfile(id = "pl", type = PlaylistType.M3U_URL.name, epgUrl = "http://provider.test/guide.xml")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val body = feeds[chain.request().url.host]?.invoke()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (body == null) 503 else 200).message("x").body(body.orEmpty().toResponseBody()).build()
        }.build()
        repo = IptvCatalogRepository(context, db.iptvDao(), XtreamClient(http), memoryBudget = MemoryBudget.NORMAL)
    }

    @After
    fun tearDown() = db.close()

    private fun feed(name: String, title: String): String {
        val start = fmt.format(Date(now - hour))
        val stop = fmt.format(Date(now + hour))
        return """<tv><channel id="$name"><display-name>$name</display-name></channel>""" +
            """<programme channel="$name" start="$start" stop="$stop"><title>$title</title></programme></tv>"""
    }

    private fun stored(channel: String, title: String, startMs: Long, endMs: Long) =
        CachedEpgEntity(playlistId = "pl", channelEpgId = channel, title = title, description = "", startTimeMs = startMs, endTimeMs = endMs)

    private suspend fun seed() = db.iptvDao().insertEpgPrograms(
        listOf(
            stored("1", "old ended", now - 3 * hour, now - 2 * hour),
            stored("1", "old now", now - hour, now + hour),
            stored("2", "old now 2", now - hour, now + hour),
            stored("2", "old later 2", now + hour, now + 2 * hour)
        )
    )

    private suspend fun refresh(wanted: Int = 0, applied: Int = wanted) = repo.refreshEpgOnly(
        profile, channels, extraEpgUrl = "http://extra.test/guide.xml", includeIsraeliEpg = false,
        providerEpgOffsetMinutes = wanted, storedEpgOffsetMinutes = applied
    ) {}

    private suspend fun rows() = db.iptvDao().epgForChannelsInRange("pl", listOf("1", "2"), 0L, Long.MAX_VALUE)
    private suspend fun titles() = rows().map { it.title }.toSet()

    @Test
    fun failedFeedKeepsTheStoredGuideOfUncoveredChannels() = runBlocking {
        seed()
        feeds["extra.test"] = { feed("Alpha Docs", "new now") }
        assertTrue(refresh().isSuccess)
        assertEquals(setOf("new now", "old now 2", "old later 2"), titles())
    }

    @Test
    fun emptyAnswerFromAFeedKeepsTheStoredGuideToo() = runBlocking {
        seed()
        feeds["provider.test"] = { "<tv></tv>" }
        feeds["extra.test"] = { feed("Alpha Docs", "new now") }
        refresh()
        assertEquals(setOf("new now", "old now 2", "old later 2"), titles())
    }

    @Test
    fun whenEveryFeedArrivesTheGuideIsReplaced() = runBlocking {
        seed()
        feeds["provider.test"] = { feed("Alpha Docs", "new now") }
        feeds["extra.test"] = { feed("Beta Docs", "new now 2") }
        refresh()
        assertEquals(setOf("new now", "new now 2"), titles())
    }

    @Test
    fun keptProgrammesAreNeverShifted() = runBlocking {
        seed()
        feeds["extra.test"] = { feed("Alpha Docs", "new now") }
        refresh(wanted = 30, applied = 30)
        assertEquals(now - hour, rows().single { it.title == "old now 2" }.startTimeMs)
        assertEquals((now - hour) / 1000 * 1000 + 30 * 60_000L, rows().single { it.title == "new now" }.startTimeMs)
    }

    @Test
    fun afterACorrectionChangeOldTimesAreNotMixedWithNewOnes() = runBlocking {
        seed()
        feeds["extra.test"] = { feed("Alpha Docs", "new now") }
        refresh(wanted = 30, applied = 0)
        assertEquals(setOf("new now"), titles())
        assertTrue(repo.providerGuideStored("pl"))
    }

    @Test
    fun correctionIsNotMarkedAppliedWhenNoFeedArrived() = runBlocking {
        seed()
        refresh(wanted = 30, applied = 0)
        assertEquals(setOf("old ended", "old now", "old now 2", "old later 2"), titles())
        assertFalse(repo.providerGuideStored("pl"))
    }

    @Test
    fun cancellationStopsTheRefresh() {
        runBlocking { seed() }
        feeds["provider.test"] = { throw CancellationException("stop") }
        feeds["extra.test"] = { feed("Alpha Docs", "new now") }
        assertThrows(CancellationException::class.java) { runBlocking { refresh() } }
        assertTrue(runBlocking { "old now" in titles() })
    }
}

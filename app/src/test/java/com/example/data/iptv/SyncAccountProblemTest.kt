package com.example.data.iptv

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.local.LuminaDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A sync with an ended subscription, or a provider that answers with nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncAccountProblemTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: LuminaDatabase
    private lateinit var repo: IptvCatalogRepository

    private var userInfo = """{"auth":1,"status":"Active"}"""
    private var live = """[{"stream_id":1,"name":"One"}]"""
    private var vod = "[]"
    private var m3u = "<html>account closed</html>"
    private val xtream = PlaylistProfile(
        id = "pl", type = PlaylistType.XTREAM.name, serverUrl = "http://provider.test", username = "u", password = "p"
    )
    private val m3uUrl = PlaylistProfile(id = "m3", type = PlaylistType.M3U_URL.name, serverUrl = "http://provider.test/list.m3u")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            val body = when {
                url.encodedPath == "/list.m3u" -> m3u
                url.encodedPath != "/player_api.php" -> null
                else -> when (url.queryParameter("action").orEmpty()) {
                    "" -> """{"user_info":$userInfo}"""
                    "get_live_streams" -> live
                    "get_vod_streams" -> vod
                    else -> "[]"
                }
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (body == null) 404 else 200).message("x").body(body.orEmpty().toResponseBody()).build()
        }.build()
        repo = IptvCatalogRepository(context, db.iptvDao(), XtreamClient(http), memoryBudget = MemoryBudget.NORMAL)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun sync(profile: PlaylistProfile = xtream) = repo.syncPlaylist(profile, includeIsraeliEpg = false) {}
    private suspend fun channels(id: String = "pl") = db.iptvDao().observeChannels(id).first().map { it.name }
    private fun Result<*>.reason() = SyncErrorText.friendly(exceptionOrNull())

    @Test
    fun anEndedBannedOrDisabledAccountSaysSoAndKeepsTheCatalog() = runBlocking {
        assertTrue(sync().isSuccess)
        live = "[]"
        mapOf("Expired" to "הסתיים", " BANNED" to "חסם", "disabled" to "השבית").forEach { (status, word) ->
            userInfo = """{"auth":1,"status":"$status"}"""
            val result = sync()
            assertTrue(result.isFailure)
            assertTrue(result.reason(), result.reason().contains(word))
            assertEquals(listOf("One"), channels())
        }
    }

    @Test
    fun anOddOrMissingStatusStillSyncs() = runBlocking {
        listOf(""","status":"Trial"""", ""","status":"Pending"""", ""","status":"" """, ""","status":null""", "").forEach { status ->
            userInfo = """{"auth":1$status}"""
            assertTrue(status, sync().isSuccess)
        }
        assertEquals(listOf("One"), channels())
    }

    @Test
    fun aNewProviderWithNothingInItIsNotASuccess() = runBlocking {
        live = "[]"
        val result = sync()
        assertTrue(result.isFailure)
        assertTrue(result.reason(), result.reason().contains("אף ערוץ"))
    }

    @Test
    fun aProviderWithOnlyMoviesIsFine() = runBlocking {
        live = "[]"
        vod = """[{"stream_id":5,"name":"Film"}]"""
        assertTrue(sync().isSuccess)
    }

    @Test
    fun aListAddressThatAnswersWithAPageIsNotASuccess() = runBlocking {
        val result = sync(m3uUrl)
        assertTrue(result.isFailure)
        assertTrue(result.reason(), result.reason().contains("אף ערוץ"))
        m3u = "#EXTM3U\n#EXTINF:-1,One\nhttp://s/1.m3u8\n"
        assertTrue(sync(m3uUrl).isSuccess)
        assertEquals(listOf("One"), channels("m3"))
        m3u = "<html>account closed</html>"
        assertTrue(sync(m3uUrl).isFailure)
        assertEquals(listOf("One"), channels("m3"))
    }
}

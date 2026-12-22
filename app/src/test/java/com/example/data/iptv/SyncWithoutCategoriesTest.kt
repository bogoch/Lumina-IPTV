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

/** A full sync when the provider's category lists fail but its streams arrive. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncWithoutCategoriesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: LuminaDatabase
    private lateinit var repo: IptvCatalogRepository

    /** Action to body; a missing action answers 500. */
    private val answers = hashMapOf(
        "" to """{"user_info":{"auth":1,"status":"Active"}}""",
        "get_live_streams" to """[{"stream_id":1,"name":"One","category_id":"7"}]""",
        "get_vod_streams" to """[{"stream_id":5,"name":"Film","category_id":"8"}]""",
        "get_series" to """[{"series_id":6,"name":"Show","category_id":"9"}]"""
    )
    private val profile = PlaylistProfile(
        id = "pl", type = PlaylistType.XTREAM.name, serverUrl = "http://provider.test", username = "u", password = "p"
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            val body = if (url.encodedPath == "/player_api.php") answers[url.queryParameter("action").orEmpty()] else null
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (body == null) 500 else 200).message("x").body(body.orEmpty().toResponseBody()).build()
        }.build()
        repo = IptvCatalogRepository(context, db.iptvDao(), XtreamClient(http), memoryBudget = MemoryBudget.NORMAL)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun sync() = repo.syncPlaylist(profile, includeIsraeliEpg = false) {}
    private suspend fun live() = db.iptvDao().observeChannels("pl").first().map { it.name to it.categoryName }
    private suspend fun movies() = db.iptvDao().observeVod("pl").first().map { it.name to it.categoryName }
    private suspend fun series() = db.iptvDao().observeSeries("pl").first().map { it.name to it.categoryName }

    @Test
    fun firstSyncSavesEverythingUnderTheDefaultCategories() = runBlocking {
        assertTrue(sync().isSuccess)
        assertEquals(listOf("One" to "כללי"), live())
        assertEquals(listOf("Film" to "סרטים"), movies())
        assertEquals(listOf("Show" to "סדרות"), series())
    }

    @Test
    fun providerWhoseCategoriesNeverWorkKeepsSyncing() = runBlocking {
        assertTrue(sync().isSuccess)
        answers["get_live_streams"] = """[{"stream_id":1,"name":"One"},{"stream_id":2,"name":"Two"}]"""
        answers["get_vod_streams"] = """[{"stream_id":7,"name":"New film"}]"""
        answers["get_series"] = """[{"series_id":8,"name":"New show"}]"""
        assertTrue(sync().isSuccess)
        assertEquals(setOf("One" to "כללי", "Two" to "כללי"), live().toSet())
        assertEquals(listOf("New film" to "סרטים"), movies())
        assertEquals(listOf("New show" to "סדרות"), series())
    }

    @Test
    fun savedChannelCategoriesAreNotLost() = runBlocking {
        answers["get_live_categories"] = """[{"category_id":"7","category_name":"News"}]"""
        assertTrue(sync().isSuccess)
        answers.remove("get_live_categories")
        assertTrue(sync().isFailure)
        assertEquals(listOf("One" to "News"), live())
    }

    @Test
    fun eachSectionIsJudgedOnItsOwn() = runBlocking {
        answers["get_vod_categories"] = """[{"category_id":"8","category_name":"Drama"}]"""
        assertTrue(sync().isSuccess)
        answers.remove("get_vod_categories")
        answers["get_live_streams"] = """[{"stream_id":2,"name":"Two"}]"""
        answers["get_vod_streams"] = """[{"stream_id":7,"name":"New film","category_id":"8"}]"""
        answers["get_series"] = """[{"series_id":8,"name":"New show"}]"""
        assertTrue(sync().isSuccess)
        assertEquals(listOf("Two" to "כללי"), live())
        assertEquals(listOf("Film" to "Drama"), movies())
        assertEquals(listOf("New show" to "סדרות"), series())
    }
}

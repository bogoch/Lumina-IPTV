package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.MemoryBudget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Results in hidden categories must not push visible ones out of the 60 a search shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchHiddenCategoriesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
    private val repo = IptvCatalogRepository(context, db.iptvDao(), memoryBudget = MemoryBudget.NORMAL)

    @After
    fun tearDown() = db.close()

    @Test
    fun visibleMatchesAreFoundBehindManyHiddenOnes() = runBlocking {
        fun category(i: Int) = if (i < 100) "Foreign" else "עברית"
        val vod = List(200) { i ->
            CachedVodEntity(uid = "v%03d".format(i), playlistId = "p", streamId = "$i", name = "Film $i", categoryName = category(i), posterUrl = "", streamUrl = "", containerExtension = "mp4", rating = "", addedTimestamp = 0L)
        }
        val series = List(200) { i ->
            CachedSeriesEntity(uid = "s%03d".format(i), playlistId = "p", seriesId = "$i", name = "Film $i", categoryName = category(i), posterUrl = "", backdropUrl = "", plot = "", genre = "", rating = "", releaseDate = "", directStreamUrl = "")
        }
        db.iptvDao().replaceCatalog("p", emptyList(), vod, series)
        val hidden = setOf("Foreign") + List(1_200) { "other $it" }
        val movies = repo.searchVod("p", "film", hidden).first()
        val shows = repo.searchSeries("p", "film", hidden).first()
        assertEquals(60, movies.size)
        assertEquals(60, shows.size)
        assertEquals(setOf("עברית"), (movies.map { it.categoryName } + shows.map { it.categoryName }).toSet())
        assertEquals(60, repo.searchVod("p", "film").first().size)
    }
}

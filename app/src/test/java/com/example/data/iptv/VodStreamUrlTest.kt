package com.example.data.iptv

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedVodEntity
import com.example.data.local.LuminaDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VodStreamUrlTest {

    private fun movie(playlistId: String, id: String, url: String) =
        CachedVodEntity("${playlistId}_vod_$id", playlistId, id, "סרט", "", "", url, "mp4", "", 0L)

    @Test
    fun linkIsTakenFromTheSameProvider() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LuminaDatabase::class.java).build()
        try {
            runBlocking {
                val dao = db.iptvDao()
                dao.insertVod(listOf(movie("p1", "9", "http://one/9.mp4"), movie("p2", "9", "http://two/9.mp4")))
                assertEquals("http://two/9.mp4", dao.vodStreamUrl("p2", "9"))
                assertNull(dao.vodStreamUrl("p3", "9"))
            }
        } finally {
            db.close()
        }
    }
}

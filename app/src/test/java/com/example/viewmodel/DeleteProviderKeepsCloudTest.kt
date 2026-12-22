package com.example.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.FavoriteItem
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.iptv.AutoReminders
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.MatchReminderManager
import com.example.data.iptv.XtreamClient
import com.example.data.local.CachedChannelEntity
import com.example.data.local.LuminaDatabase
import com.example.data.local.PreferencesRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The real ViewModel and the real Firestore client, offline: deleting a provider must not delete
 * favourites, history or shared reminders in the account, and must not set its reminders again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeleteProviderKeepsCloudTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val start = System.currentTimeMillis() + 5 * 3_600_000L
    private val key = MatchReminderManager.reminderKey("1", start)
    private lateinit var app: FirebaseApp
    private lateinit var firestore: FirebaseFirestore
    private lateinit var room: LuminaDatabase
    private val prefs = PreferencesRepository(context)
    private val scheduled = CopyOnWriteArrayList<String>()
    private val cancelled = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        val options = FirebaseOptions.Builder().setProjectId("test").setApplicationId("1:1:android:1").setApiKey("test").build()
        app = FirebaseApp.initializeApp(context, options, "delete-provider")
        firestore = FirebaseFirestore.getInstance(app)
        firestore.disableNetwork()
        room = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        firestore.terminate()
        app.delete()
        room.close()
    }

    /** Lets the main looper and the background threads work until [condition] holds. */
    private fun waitFor(what: String, timeoutMs: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            assertTrue("timed out: $what", System.currentTimeMillis() < end)
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
            Thread.sleep(20)
        }
    }

    private fun idsIn(collection: String): Set<String> {
        val task = firestore.collection("users/u/$collection").get(Source.CACHE)
        waitFor("read $collection") { task.isComplete }
        return task.result.documents.map { it.id }.toSet()
    }

    @Test
    fun theAccountKeepsEverythingButTheProvider() {
        val user = firestore.document("users/u")
        user.collection("playlists").document("gone").set(PlaylistProfile(id = "gone", name = "A", type = PlaylistType.M3U_LOCAL.name, active = true))
        user.collection("playlists").document("kept").set(PlaylistProfile(id = "kept", name = "B", type = PlaylistType.M3U_LOCAL.name))
        user.collection("favorites").document("f1").set(FavoriteItem(id = "f1", playlistId = "gone", contentType = "LIVE", itemKey = "1", title = "ch"))
        user.collection("favorites").document("r1").set(FavoriteItem(id = "r1", playlistId = "gone", contentType = "LIVE", itemKey = "rm::1::$start", title = "show", category = "ch"))
        user.collection("watchHistory").document("w1").set(mapOf("id" to "w1", "playlistId" to "gone", "itemKey" to "1", "contentType" to "LIVE", "title" to "ch"))
        runBlocking { room.iptvDao().insertChannels(listOf(CachedChannelEntity("u1", "gone", "1", 1, "ch", "c", "", "http://h/1", ""))) }

        val http = OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build()
        val alarms = object : AutoReminders.Alarms {
            override fun canNotify() = true
            override fun schedule(candidate: AutoReminders.Candidate): Boolean = scheduled.add(candidate.key)
            override fun cancel(key: String) { cancelled += key }
        }
        val vm = LuminaViewModel("u", CloudSyncRepository(firestore) { "u" }, IptvCatalogRepository(context, room.iptvDao(), XtreamClient(http)), prefs, alarms)
        waitFor("the shared reminder is set here") { key in scheduled && runBlocking { key in prefs.scheduledReminderKeys.first() } }
        scheduled.clear()

        vm.deleteProvider(vm.playlists.value.first { it.id == "gone" })
        waitFor("the clean-up ends") { vm.statusBanner.value?.contains("נמחק") == true }
        // Another change in the account makes the reminder sync go over the list again.
        user.collection("favorites").document("r2").set(FavoriteItem(id = "r2", playlistId = "kept", contentType = "LIVE", itemKey = "rm::2::$start", title = "show", category = "ch2"))
        waitFor("the sync ran again") { MatchReminderManager.reminderKey("2", start) in scheduled }

        assertEquals(setOf("kept"), idsIn("playlists"))
        assertEquals(setOf("f1", "r1", "r2"), idsIn("favorites"))
        assertEquals(setOf("w1"), idsIn("watchHistory"))
        assertTrue(key in cancelled)
        assertFalse("set again", key in scheduled)
        assertEquals(0, runBlocking { room.iptvDao().countChannels("gone") })
    }
}

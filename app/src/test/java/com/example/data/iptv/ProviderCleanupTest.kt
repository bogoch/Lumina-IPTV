package com.example.data.iptv

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.FavoriteItem
import com.example.data.cloud.RemoteCommands
import com.example.data.cloud.WatchProgress
import com.example.data.local.AudioDelayMemory
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.HiddenChannel
import com.example.data.local.LuminaDatabase
import com.example.data.local.MeasuredQuality
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProviderCleanup
import com.example.data.local.ScheduledReminderRecord
import com.example.data.local.StreamQualityMemory
import com.example.data.sync.MorningSummary
import com.example.data.tv.WatchNextItem
import com.example.data.tv.WatchNextPublisher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Deleting a provider removes what it left on this device, and nothing of the other providers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProviderCleanupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val start = System.currentTimeMillis() + 5 * 3_600_000L
    private val prefs = PreferencesRepository(context)
    private lateinit var db: LuminaDatabase
    private val cancelled = mutableListOf<String>()
    private val cardsRemoved = mutableListOf<String>()
    private lateinit var cleanup: ProviderCleanup

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        val cards = object : WatchNextPublisher {
            override fun publish(item: WatchNextItem) = Unit
            override fun remove(itemKey: String) { cardsRemoved += itemKey }
        }
        cleanup = ProviderCleanup(IptvCatalogRepository(context, db.iptvDao()), prefs, { cancelled += it }, cards)
    }

    @After
    fun tearDown() = runBlocking {
        db.close()
        // The preferences are shared by every test in this process.
        prefs.scheduledReminderKeys.first().forEach { prefs.removeScheduledReminderKey(it) }
    }

    private fun channel(playlist: String, id: String) =
        CachedChannelEntity("$playlist-$id", playlist, id, 1, "ch$id", "", "", "http://h/user/password/$id", "")

    private fun record(id: String) = ScheduledReminderRecord(MatchReminderManager.reminderKey(id, start), id, "ch$id", "show", start)

    private fun entry(playlist: String, id: String) =
        FavoriteItem(id = "$playlist-$id", playlistId = playlist, itemKey = RemoteCommands.reminderItemKey(id, start))

    private fun watched(playlist: String, key: String, type: String) =
        WatchProgress(id = "$playlist$key$type", playlistId = playlist, itemKey = key, contentType = type)

    @Test
    fun removesOnlyTheDeletedProvider() = runBlocking {
        val dao = db.iptvDao()
        // 1: only here. 2: also at the other provider. 3: the account says it is the other provider's.
        dao.insertChannels(listOf(channel("gone", "1"), channel("gone", "2"), channel("gone", "3"), channel("kept", "2")))
        dao.insertEpgPrograms(listOf("gone", "kept").map {
            CachedEpgEntity(playlistId = it, channelEpgId = "2", title = "t", description = "", startTimeMs = start, endTimeMs = start + 1)
        })
        val records = listOf("1", "2", "3", "4", "fix_9").map(::record)
        records.forEach { prefs.addScheduledReminder(it); prefs.addSyncedReminderKey("u", it.key) }
        prefs.hideChannel("gone", HiddenChannel("1", "a"))
        prefs.hideChannel("kept", HiddenChannel("2", "b"))
        prefs.setServerTimezone("gone", "Asia/Jerusalem")
        prefs.setServerTimezone("kept", "Europe/Paris")
        prefs.setTonightChannels("gone", emptyList<MorningSummary.Channel>())
        prefs.rememberLeagueChannel("gone", "isr.1", "1")
        prefs.rememberLeagueChannel("kept", "isr.1", "2")
        AudioDelayMemory.record(context, "gone|1", 200)
        AudioDelayMemory.record(context, "kept|1", 300)
        StreamQualityMemory.attach(context)
        StreamQualityMemory.record(context, StreamQualityMemory.key("gone", "1"), MeasuredQuality(1920, 1080, 50))
        StreamQualityMemory.record(context, StreamQualityMemory.key("kept", "1"), MeasuredQuality(1920, 1080, 50))

        val count = cleanup.run(
            "gone", "u",
            cloud = listOf(entry("kept", "3"), entry("gone", "4")),
            history = listOf(watched("gone", "m1", "MOVIE"), watched("gone", "m2", "MOVIE"), watched("kept", "m2", "MOVIE"), watched("gone", "1", "LIVE"))
        )

        assertEquals(2, count)
        assertEquals(setOf(record("1").key, record("4").key), cancelled.toSet())
        assertEquals(setOf("2", "3", "fix_9"), prefs.scheduledReminderRecords.first().map { it.streamId }.toSet())
        // No longer "shared": the reminder sync cannot take the local removal for a change to pass on.
        assertEquals(setOf("2", "3", "fix_9").map { record(it).key }.toSet(), prefs.syncedReminderKeys("u"))
        assertEquals(0, dao.countChannels("gone"))
        assertEquals(1, dao.countChannels("kept"))
        assertEquals(listOf("m1"), cardsRemoved)
        assertTrue(prefs.hiddenChannels("gone").first().isEmpty())
        assertEquals(1, prefs.hiddenChannels("kept").first().size)
        assertTrue(prefs.leagueChannels("gone").first().isEmpty())
        assertEquals(mapOf("isr.1" to listOf("2")), prefs.leagueChannels("kept").first())
        assertEquals(0, AudioDelayMemory.delayMs(context, "gone|1"))
        assertEquals(300, AudioDelayMemory.delayMs(context, "kept|1"))
        assertEquals("", prefs.serverTimezone("gone"))
        assertEquals("Europe/Paris", prefs.serverTimezone("kept"))
        assertNull(prefs.tonightChannels())
        assertEquals(setOf(StreamQualityMemory.key("kept", "1")), StreamQualityMemory.all.value.keys)
        assertEquals(setOf("gone"), prefs.deletedProviders())
        assertTrue("finished", prefs.unfinishedProviderCleanups().isEmpty())
    }

    @Test
    fun aSharedReminderOfADeletedProviderIsNotSetAgain() {
        val deleted = setOf("gone")
        assertTrue(ProviderCleanup.isOfDeletedProvider(entry("gone", "1"), deleted, setOf("kept")))
        assertFalse(ProviderCleanup.isOfDeletedProvider(entry("kept", "1"), deleted, setOf("kept")))
        assertFalse("football belongs to no provider", ProviderCleanup.isOfDeletedProvider(entry("gone", "fix_9"), deleted, setOf("kept")))
        assertFalse("the deletion was refused", ProviderCleanup.isOfDeletedProvider(entry("gone", "1"), deleted, setOf("gone")))
    }
}

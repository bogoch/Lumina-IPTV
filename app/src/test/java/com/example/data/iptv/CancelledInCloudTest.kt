package com.example.data.iptv

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CancelledInCloudTest {
    private val now = 1_000L
    private val synced = setOf("ch1::2000", "ch2::3000")

    private fun check(
        cloud: Set<String>,
        confirmed: Boolean = true,
        empty: Boolean = false,
        seen: Set<String> = emptySet(),
        nowMs: Long = now
    ) = AutoReminders.cancelledInCloud(synced, cloud, confirmed, empty, seen, nowMs)

    @Test
    fun cancelledOnThePhoneWhileTheTvWasClosed() {
        assertEquals(setOf("ch1::2000"), check(setOf("ch2::3000")))
        // No other reminder left, but the list does have other favourites.
        assertEquals(synced, check(emptySet()))
    }

    @Test
    fun aCachedOrUnansweredListCancelsNothing() {
        assertEquals(emptySet<String>(), check(emptySet(), confirmed = false))
        assertEquals(emptySet<String>(), check(setOf("ch2::3000"), confirmed = false, seen = synced))
    }

    @Test
    fun anEmptyListCancelsOnlyWhatWasSeenInThisRun() {
        assertEquals(emptySet<String>(), check(emptySet(), empty = true))
        assertEquals(setOf("ch1::2000"), check(emptySet(), empty = true, seen = setOf("ch1::2000")))
    }

    @Test
    fun aPastEntryThatWasTidiedUpIsNotCancelled() {
        assertEquals(setOf("ch2::3000"), check(emptySet(), nowMs = 2_000L))
    }

    @Test
    fun remindersThatWereNeverSharedAreNotTouched() {
        assertEquals(emptySet<String>(), AutoReminders.cancelledInCloud(emptySet(), setOf("x::9"), true, false, setOf("auto::5000"), now))
    }

    @Test
    fun aReminderThatIsAlsoInTheCloudBecomesShared() {
        val own = setOf("auto::5000", "ch1::2000", "local::7000")
        val cloud = setOf("auto::5000", "ch1::2000", "other::8000")
        assertEquals(setOf("auto::5000"), AutoReminders.newlyShared(own, synced, cloud, confirmed = true))
        assertEquals(emptySet<String>(), AutoReminders.newlyShared(own, synced, cloud, confirmed = false))
    }

    @Test
    fun sharedKeysBelongToOneAccount() = runBlocking {
        val prefs = PreferencesRepository(ApplicationProvider.getApplicationContext())
        prefs.addSyncedReminderKey("userA", "ch1::2000")
        assertEquals(emptySet<String>(), prefs.syncedReminderKeys("userB"))
        assertEquals(setOf("ch1::2000"), prefs.syncedReminderKeys("userA"))
        prefs.removeSyncedReminderKey("userA", "ch1::2000")
    }
}

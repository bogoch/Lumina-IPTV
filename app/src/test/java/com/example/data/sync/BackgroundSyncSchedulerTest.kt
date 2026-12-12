package com.example.data.sync

import androidx.work.NetworkType
import com.example.data.local.AutoSyncInterval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundSyncSchedulerTest {

    private val now = 1_765_000_000_000L
    private val hour = TimeUnit.HOURS.toMillis(1)

    @Test
    fun offMeansNoJob() {
        assertNull(BackgroundSyncScheduler.buildRequest(AutoSyncInterval.MANUAL, wifiOnly = true, lastSyncMs = 0L, nowMs = now))
    }

    @Test
    fun requestFollowsIntervalAndNetworkChoice() {
        val wifi = BackgroundSyncScheduler.buildRequest(AutoSyncInterval.DAILY, wifiOnly = true, lastSyncMs = 0L, nowMs = now)
        assertNotNull(wifi)
        assertEquals(24 * hour, wifi!!.workSpec.intervalDuration)
        assertEquals(NetworkType.UNMETERED, wifi.workSpec.constraints.requiredNetworkType)
        assertTrue(wifi.workSpec.constraints.requiresBatteryNotLow())

        val any = BackgroundSyncScheduler.buildRequest(AutoSyncInterval.WEEKLY, wifiOnly = false, lastSyncMs = 0L, nowMs = now)
        assertEquals(168 * hour, any!!.workSpec.intervalDuration)
        assertEquals(NetworkType.CONNECTED, any.workSpec.constraints.requiredNetworkType)
    }

    @Test
    fun firstRunIsDueOneIntervalAfterTheLastSync() {
        assertEquals(0L, BackgroundSyncScheduler.initialDelayMs(AutoSyncInterval.DAILY, lastSyncMs = 0L, nowMs = now))
        assertEquals(20 * hour, BackgroundSyncScheduler.initialDelayMs(AutoSyncInterval.DAILY, now - 4 * hour, now))
        assertEquals(0L, BackgroundSyncScheduler.initialDelayMs(AutoSyncInterval.DAILY, now - 30 * hour, now))
        assertEquals(68 * hour, BackgroundSyncScheduler.initialDelayMs(AutoSyncInterval.EVERY_3_DAYS, now - 4 * hour, now))
        // A clock that jumped backwards must not push the first run days away.
        assertEquals(0L, BackgroundSyncScheduler.initialDelayMs(AutoSyncInterval.DAILY, now + 5 * hour, now))
    }

    @Test
    fun pickActivePrefersTheActivePlaylist() {
        val a = com.example.data.cloud.PlaylistProfile(id = "a")
        val b = com.example.data.cloud.PlaylistProfile(id = "b", active = true)
        assertEquals("b", CatalogSync.pickActive(listOf(a, b))?.id)
        assertEquals("a", CatalogSync.pickActive(listOf(a))?.id)
        assertNull(CatalogSync.pickActive(emptyList()))
    }
}

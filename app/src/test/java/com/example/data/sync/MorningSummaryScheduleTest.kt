package com.example.data.sync

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.local.CachedEpgEntity
import com.example.data.local.LuminaDatabase
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.runBlocking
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
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MorningSummaryScheduleTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = PreferencesRepository(context)
    private val israel = ZoneId.of("Asia/Jerusalem")
    private val oldZone = TimeZone.getDefault()
    /** WorkManager's clock. */
    private var clockMs = at(1, 15)

    private fun at(day: Int, hour: Int, minute: Int = 0, zone: ZoneId = israel): Long =
        LocalDateTime.of(2030, 1, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val work: WorkInfo
        get() = WorkManager.getInstance(context).getWorkInfosForUniqueWork(MorningSummary.WORK_NAME).get().single()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(israel))
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setClock { clockMs }.build()
        )
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(oldZone)
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    private fun openApp(nowMs: Long, enabled: Boolean = true) = runBlocking {
        clockMs = nowMs
        MorningSummary.apply(context, enabled, nowMs)
    }

    /** The job as older versions of the app left it: a delay from when it was enqueued. */
    private fun oldJob(enqueuedAt: Long) {
        clockMs = enqueuedAt
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            MorningSummary.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<MorningSummaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(MorningSummary.delayToNextSendMs(enqueuedAt), TimeUnit.MILLISECONDS).build()
        )
    }

    @Test
    fun openingTheAppAgainKeepsNineOClock() {
        openApp(at(1, 15))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
        openApp(at(1, 22, 40))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
        openApp(at(2, 7))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
    }

    @Test
    fun aJobThatDriftedInAnOlderVersionGoesBackToNine() {
        oldJob(at(1, 15))
        // The app opened again at 08:00: "one hour from now" was counted from yesterday 15:00.
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            MorningSummary.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<MorningSummaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(20, TimeUnit.HOURS).build()
        )
        assertEquals("the old way drifts", at(2, 11), work.nextScheduleTimeMillis)
        val id = work.id
        openApp(at(2, 8))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
        assertEquals("still one job", id, work.id)
    }

    @Test
    fun openingTheAppWhenTodaysRunIsDueDoesNotSkipIt() {
        openApp(at(1, 15))
        openApp(at(2, 9, 5))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
    }

    @Test
    fun aNewTimeZoneMovesToItsOwnNine() {
        openApp(at(1, 15))
        val newYork = ZoneId.of("America/New_York")
        TimeZone.setDefault(TimeZone.getTimeZone(newYork))
        openApp(at(1, 20))
        assertEquals(at(2, 9, zone = newYork), work.nextScheduleTimeMillis)
    }

    @Test
    fun offAndTvHaveNoJob() {
        openApp(at(1, 15))
        openApp(at(1, 16), enabled = false)
        assertEquals(WorkInfo.State.CANCELLED, work.state)
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        openApp(at(1, 17))
        assertEquals(WorkInfo.State.CANCELLED, work.state)
    }

    @Test
    fun aRealRunSetsTheNextOneToNine() {
        runBlocking { prefs.setMorningSummaryEnabled(true) }
        val now = System.currentTimeMillis()
        // Enqueued an hour ago: WorkManager keeps 15 minutes between two runs, so with its clock at
        // now, a test that runs between 08:45 and 09:00 would get a few minutes past nine.
        oldJob(now - TimeUnit.HOURS.toMillis(1))
        val wm = WorkManager.getInstance(context)
        val id = work.id
        WorkManagerTestInitHelper.getTestDriver(context)!!.setInitialDelayMet(id)
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
        fun ran() = wm.getWorkInfoById(id).get()!!.let { it.state == WorkInfo.State.ENQUEUED && it.generation > 0 }
        while (!ran() && System.nanoTime() < end) Thread.sleep(50)
        assertTrue("the job ran", ran())
        val next = java.time.Instant.ofEpochMilli(work.nextScheduleTimeMillis).atZone(israel)
        assertEquals(MorningSummary.SEND_AT, next.toLocalTime())
    }

    @Test
    fun oneSummaryADay_andOnlyBetweenNineAndTheEvening() = runBlocking {
        shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        prefs.setMorningSummaryEnabled(true)
        prefs.setTonightChannels("p", listOf(MorningSummary.Channel("1", "", "כאן 11")))
        LuminaDatabase.getInstance(context).iptvDao().insertEpgPrograms(
            listOf(2, 3).map { CachedEpgEntity(0, "p", "1", "סרט", "", at(it, 21), at(it, 22)) }
        )
        openApp(at(1, 15))
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java))
        suspend fun sentAt(nowMs: Long): Boolean {
            clockMs = nowMs
            context.getSystemService(NotificationManager::class.java).cancelAll()
            MorningSummary.run(context, work.id, nowMs)
            return shown.size() > 0
        }
        assertFalse("early: the clock or the zone changed", sentAt(at(2, 7)))
        assertEquals(at(2, 9), work.nextScheduleTimeMillis)
        assertTrue(sentAt(at(2, 9, 10)))
        assertEquals(at(3, 9), work.nextScheduleTimeMillis)
        assertFalse("a second run the same day", sentAt(at(2, 11)))
        assertTrue("late, but the evening is still ahead", sentAt(at(3, 15)))
        assertFalse(MorningSummary.shouldSend(at(4, 21), null, israel))
        prefs.setMorningSummaryEnabled(false)
        assertFalse(sentAt(at(4, 9)))
    }
}

package com.example.data.iptv

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduledReminderRecord
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Kickoff is 3 minutes away: inside the window where a re-armed alarm rings within seconds. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderRescheduleTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = PreferencesRepository(app)
    private val start = System.currentTimeMillis() + 3 * 60_000L
    private val record = ScheduledReminderRecord("ch1::$start", "ch1", "ספורט 5", "דרבי", start)

    private fun alarms() =
        shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms.size

    private fun ring(r: ScheduledReminderRecord = record) = MatchReminderReceiver().onReceive(
        app,
        Intent(app, MatchReminderReceiver::class.java)
            .putExtra(MatchReminderReceiver.EXTRA_STREAM_ID, r.streamId)
            .putExtra(MatchReminderReceiver.EXTRA_PROGRAM_TITLE, r.programTitle)
            .putExtra(MatchReminderReceiver.EXTRA_START_TIME_MS, r.startTimeMs)
    )

    @Before
    fun setUp() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        prefs.addScheduledReminder(record)
    }

    @After
    fun tearDown() = runBlocking { prefs.removeScheduledReminderKey(record.key) }

    @Test
    fun reminderThatRangIsNotArmedAgainWhenTheAppOpens() = runBlocking {
        ring()
        assertEquals(0, MatchReminderManager.rescheduleAll(app))
        assertEquals(0, alarms())
    }

    @Test
    fun reminderThatNeverRangIsArmedAfterARebootInsideTheWindow() = runBlocking {
        assertEquals(1, MatchReminderManager.rescheduleAll(app))
        assertEquals(1, alarms())
    }

    @Test
    fun settingTheSameReminderAgainOnPurposeWorks() = runBlocking {
        ring()
        MatchReminderManager.cancelReminder(app, record.key)
        MatchReminderManager.scheduleReminder(app, record.channelName, record.programTitle, record.streamId, start)
        assertEquals(1, alarms())
        // A restart before it rings must keep it.
        assertEquals(1, MatchReminderManager.rescheduleAll(app))
    }

    @Test
    fun oldRingsAreForgotten() {
        FiredReminders.mark(app, "old", 1_000L, nowMs = 2_000L)
        assertEquals(setOf("old::1000"), FiredReminders.keys(app))
        ring()
        assertEquals(setOf(record.key), FiredReminders.keys(app))
    }
}

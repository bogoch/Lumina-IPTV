package com.example.data.iptv

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderEventsTest {

    @Test
    fun launchTokenIsStablePerInstall() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val first = MatchReminderReceiver.launchToken(ctx)
        assertEquals(first, MatchReminderReceiver.launchToken(ctx))
        assertTrue(first.length >= 32)
    }

    @Test
    fun startsInTextFollowsTheRealTimeLeft() {
        val now = 1_000_000_000L
        assertEquals("בעוד 5 דקות", ReminderEvents.startsInText(now + 5 * 60_000L, now))
        assertEquals("בעוד 2 דקות", ReminderEvents.startsInText(now + 2 * 60_000L, now))
        assertEquals("בעוד דקה", ReminderEvents.startsInText(now + 50_000L, now))
        assertEquals("עכשיו", ReminderEvents.startsInText(now - 10_000L, now))
        assertEquals("בקרוב", ReminderEvents.startsInText(0L, now))
    }

    @Test
    fun dueCardGoesStaleAfterTheGracePeriod() {
        val r = ReminderEvents.Reminder("1", "ספורט 5", "משחק", startTimeMs = 1_000_000L)
        assertTrue(ReminderEvents.isFresh(r, 1_000_000L + 60_000L))
        assertFalse(ReminderEvents.isFresh(r, 1_000_000L + ReminderEvents.DUE_CARD_GRACE_MS + 1))
    }

    @Test
    fun notificationTapIsReadOnceAndClearsTheCard() {
        val r = ReminderEvents.Reminder("fix_123", "ליגת העל", "בית\"ר - מכבי", 5_000L)
        ReminderEvents.postDue(r)
        ReminderEvents.postLaunchTarget(r)
        assertNull(ReminderEvents.due.value)
        assertEquals(r, ReminderEvents.consumeLaunchTarget())
        assertNull(ReminderEvents.consumeLaunchTarget())
    }

    @Test
    fun launchIntentRoundTrip() {
        val intent = Intent(MatchReminderReceiver.ACTION_OPEN_REMINDER).apply {
            putExtra(MatchReminderReceiver.EXTRA_STREAM_ID, "42")
            putExtra(MatchReminderReceiver.EXTRA_CHANNEL_NAME, "כאן 11")
            putExtra(MatchReminderReceiver.EXTRA_PROGRAM_TITLE, "חדשות")
            putExtra(MatchReminderReceiver.EXTRA_START_TIME_MS, 77L)
            putExtra(MatchReminderReceiver.EXTRA_LAUNCH_TOKEN, "secret")
        }
        assertEquals(
            ReminderEvents.Reminder("42", "כאן 11", "חדשות", 77L),
            MatchReminderReceiver.reminderFromLaunchIntent(intent, "secret")
        )
        // Another app can't fake a reminder tap without the per-install token.
        assertNull(MatchReminderReceiver.reminderFromLaunchIntent(intent, "other"))
        // A normal app start is not a reminder tap.
        assertNull(MatchReminderReceiver.reminderFromLaunchIntent(Intent(Intent.ACTION_MAIN), "secret"))
        assertNull(MatchReminderReceiver.reminderFromLaunchIntent(null, "secret"))
    }
}

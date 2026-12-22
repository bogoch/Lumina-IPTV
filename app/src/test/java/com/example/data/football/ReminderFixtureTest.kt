package com.example.data.football

import com.example.data.local.ScheduledReminderRecord
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderFixtureTest {
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute) }.timeInMillis

    private fun record(title: String, streamId: String = "fix_77", league: String = "פרמייר ליג") =
        ScheduledReminderRecord("$streamId::${at(23, 21)}", streamId, league, title, at(23, 21))

    @Test
    fun matchIsRebuiltFromTheReminder() {
        val r = record("Arsenal - Chelsea")
        val fx = ReminderFixture.fromRecord(r, at(22, 12))!!
        assertEquals(listOf("77", "eng.1", "Arsenal", "Chelsea"), listOf(fx.eventId, fx.leagueSlug, fx.homeTeam, fx.awayTeam))
        assertEquals(r.startTimeMs, fx.kickoffMs)
        assertTrue(fx.isUpcoming && r.isFor(fx))
        assertTrue(ReminderFixture.fromRecord(r, at(23, 21, 30))!!.isLive)
    }

    @Test
    fun notRebuiltWhenTheTeamsAreUnclearOrItIsAProgramme() {
        assertNull(ReminderFixture.fromRecord(record("משחק העונה"), at(22, 12)))
        assertNull(ReminderFixture.fromRecord(record("A - B", streamId = "1234"), at(22, 12)))
    }

    @Test
    fun daysAreCountedByTheCalendar() {
        assertEquals(1, ReminderFixture.dayOffset(at(23, 0, 30), at(22, 23, 50)))
        assertEquals(0, ReminderFixture.dayOffset(at(22, 23), at(22, 0, 5)))
        assertEquals(-1, ReminderFixture.dayOffset(at(22, 23, 30), at(23, 0, 20)))
    }

    @Test
    fun asksTheMatchsOwnLeague() {
        assertEquals(setOf("eng.1"), ReminderFixture.leaguesFor(record("A - B"), setOf("isr.1")))
        assertEquals(setOf("isr.1"), ReminderFixture.leaguesFor(record("A - B", league = "גביע"), setOf("isr.1")))
    }
}

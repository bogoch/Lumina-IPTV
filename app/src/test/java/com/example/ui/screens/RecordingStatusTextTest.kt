package com.example.ui.screens

import com.example.data.cloud.RemoteCommands
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class RecordingStatusTextTest {
    /** December 2026: the 22nd is a Tuesday. */
    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute) }.timeInMillis

    private fun text(start: Long, end: Long) =
        recordingStatusText(RemoteCommands.Recording("1", start, end, "סרט", "כאן 11"), at(22, 20))

    @Test
    fun saysTheDay() {
        assertEquals("יוקלט היום ב־21:00", text(at(22, 21), at(22, 22)))
        assertEquals("יוקלט מחר ב־00:30", text(at(23, 0, 30), at(23, 2)))
        assertEquals("יוקלט ביום ו׳ 25.12 ב־21:00", text(at(25, 21), at(25, 22)))
        assertEquals("יוקלט בשבת 26.12 ב־21:00", text(at(26, 21), at(26, 22)))
    }

    @Test
    fun whileItIsOnSaysWhenItCanBeWatched() {
        assertEquals("משודר עכשיו, מוכן ב־20:45", text(at(22, 19), at(22, 20, 45)))
        assertEquals("● מוכן לצפייה", text(at(22, 19), at(22, 20)))
    }
}

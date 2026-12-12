package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The hand-built "HH:mm" must match SimpleDateFormat in every time zone, DST days included. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FormatTimeHmTest {

    private val original = TimeZone.getDefault()

    @After
    fun restore() = TimeZone.setDefault(original)

    @Test
    fun matchesSimpleDateFormat() {
        val zones = listOf("Asia/Jerusalem", "UTC", "America/New_York", "Asia/Kolkata", "Pacific/Chatham")
        // 2026 around both Israeli DST switches, plus midnight edges, minute steps of 7.
        val starts = listOf(1774656000000L, 1792886400000L, 1765497600000L)
        for (zone in zones) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val ref = SimpleDateFormat("HH:mm", Locale.US)
            for (start in starts) {
                var t = start
                while (t < start + 2L * 24 * 3_600_000L) {
                    assertEquals("$zone @ $t", ref.format(Date(t)), formatTimeHm(t))
                    t += 7 * 60_000L
                }
            }
        }
    }

    @Test
    fun emptyForUnknownTime() {
        assertEquals("", formatTimeHm(0L))
        assertEquals("", formatTimeHm(-5L))
    }
}

package com.example.data.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class CatchupTimeZoneTest {

    @Test
    fun archiveStartIsWrittenInTheServersClock() {
        // 2026-12-19 18:00 UTC
        val startMs = 1_797_703_200_000L
        val url = XtreamClient.buildCatchupUrl(
            serverUrl = "http://example.com:8080",
            username = "u",
            password = "p",
            streamId = "7",
            startTimeMs = startMs,
            durationMinutes = 90,
            serverTimeZone = TimeZone.getTimeZone("Europe/Amsterdam")
        )
        assertEquals("http://example.com:8080/timeshift/u/p/90/2026-12-19:19-00/7.ts", url)
    }

    @Test
    fun unknownServerZoneFallsBackToTheDevice() {
        assertNull(XtreamClient.resolveServerTimeZone(""))
        assertNull(XtreamClient.resolveServerTimeZone("Not/AZone"))
        assertEquals("Asia/Jerusalem", XtreamClient.resolveServerTimeZone(" Asia/Jerusalem ")?.id)
    }
}

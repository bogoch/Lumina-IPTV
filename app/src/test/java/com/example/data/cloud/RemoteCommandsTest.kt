package com.example.data.cloud

import com.example.data.cast.CastLinks
import com.example.data.local.CachedEpgEntity
import com.example.data.sync.MorningSummary
import com.example.ui.player.LivePause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class RemoteCommandsTest {
    private val now = 1_800_000_000_000L
    private val min = 60_000L

    @Test
    fun castFreshnessWindow() {
        assertTrue(RemoteCommands.isFreshCast(now - 2 * min, now))
        assertFalse(RemoteCommands.isFreshCast(now - 4 * min, now))
        assertFalse(RemoteCommands.isFreshCast(0L, now))
        assertTrue(RemoteCommands.isStaleCast(now - 11 * min, now))
    }

    @Test
    fun reminderKeyRoundTrip() {
        val key = RemoteCommands.reminderItemKey("fix_123", 5_000L)
        assertEquals("fix_123" to 5_000L, RemoteCommands.parseReminderKey(key))
        assertNull(RemoteCommands.parseReminderKey("wl::x"))
    }

    @Test
    fun recordingKeyRoundTripAndArchiveWindow() {
        val key = RemoteCommands.recordingItemKey("77", now - 3 * 60 * min, now - 60 * min)
        val rec = RemoteCommands.parseRecording(key, "חדשות", "ערוץ 12")!!
        assertEquals("77", rec.streamId)
        assertTrue(RemoteCommands.isPlayable(rec, 2, now))
        assertFalse(RemoteCommands.isPlayable(rec.copy(startMs = now - 3 * 24 * 60 * min), 2, now))
        assertFalse(RemoteCommands.isPlayable(rec.copy(endMs = now + min), 2, now))
    }

    @Test
    fun livePauseNeedsTwentySeconds() {
        assertFalse(LivePause.shouldTimeshift(now - 10_000L, now))
        assertTrue(LivePause.shouldTimeshift(now - 25_000L, now))
        assertEquals("3 דק׳ מאחור", LivePause.behindText(now - 3 * min, now))
    }

    @Test
    fun castLinks() {
        assertEquals("application/x-mpegURL", CastLinks.contentType("http://h/live/u/p/1.m3u8?x=1"))
        assertFalse(CastLinks.isCastable("http://h/timeshift/u/p/60/2026-12-19:20-00/1.ts"))
        assertTrue(CastLinks.isCastable("http://h/movie/u/p/2.mp4"))
    }

    @Test
    fun morningSummaryPicksTonightOnePerChannelInTimeOrder() {
        val zone = ZoneId.of("Asia/Jerusalem")
        val (start, end) = MorningSummary.tonightWindow(now, zone)
        fun p(ch: String, title: String, at: Long) =
            CachedEpgEntity(playlistId = "p", channelEpgId = ch, title = title, description = "", startTimeMs = at, endTimeMs = at + 30 * min)
        val channels = listOf(
            MorningSummary.Channel("a", "", "ערוץ א"),
            MorningSummary.Channel("b", "b.il", "ערוץ ב")
        )
        val programs = mapOf(
            "a" to listOf(p("a", "מוקדם", start - 60 * min), p("a", "סרט", start + 90 * min), p("a", "אחר", start + 150 * min)),
            "b.il" to listOf(p("b.il", "חדשות", start))
        )
        val lines = MorningSummary.compose(channels, programs, start, end, zone = zone)
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("חדשות") && lines[0].contains("20:00"))
        assertTrue(lines[1].contains("סרט") && lines[1].contains("21:30"))
        val decoded = MorningSummary.decodeChannels(MorningSummary.encodeChannels(channels))
        assertEquals(channels, decoded)
    }
}

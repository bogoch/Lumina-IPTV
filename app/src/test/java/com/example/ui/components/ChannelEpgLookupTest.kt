package com.example.ui.components

import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelEpgLookupTest {

    private val now = 1_765_000_000_000L
    private fun prog(key: String, title: String) =
        CachedEpgEntity(playlistId = "p", channelEpgId = key, title = title, description = "", startTimeMs = now - 60_000, endTimeMs = now + 60_000)

    private fun channel(streamId: String, epgId: String) =
        CachedChannelEntity("u$streamId", "p", streamId, 1, "ch", "cat", "", "", epgId)

    private fun lookupIn(map: Map<String, List<CachedEpgEntity>>): (String) -> EpgNowNext = { key ->
        EpgNowNext(map[key]?.firstOrNull(), null)
    }

    @Test
    fun findsProgrammeStoredUnderStreamId() {
        val find = lookupIn(mapOf("10" to listOf(prog("10", "חדשות"))))
        assertEquals("חדשות", find.forChannel(channel("10", "kan11.il")).current?.title)
    }

    @Test
    fun fallsBackToEpgIdWhenStreamIdHasNothing() {
        val find = lookupIn(mapOf("kan11.il" to listOf(prog("kan11.il", "מבט"))))
        assertEquals("מבט", find.forChannel(channel("10", "kan11.il")).current?.title)
    }

    @Test
    fun emptyWhenNeitherKeyHasData() {
        val find = lookupIn(emptyMap())
        assertNull(find.forChannel(channel("10", "")).current)
    }

    @Test
    fun timeLeftInHebrew() {
        val base = 1_000_000_000L
        assertEquals("עוד 23 דק'", formatTimeLeftHe(base + 23 * 60_000L + 5_000, base))
        assertEquals("עוד שעה", formatTimeLeftHe(base + 60 * 60_000L + 5_000, base))
        assertEquals("עוד שעה ו-10 דק'", formatTimeLeftHe(base + 70 * 60_000L + 5_000, base))
        assertEquals("עוד 2 שעות ו-5 דק'", formatTimeLeftHe(base + 125 * 60_000L + 5_000, base))
        assertEquals("", formatTimeLeftHe(base - 1, base))
    }
}

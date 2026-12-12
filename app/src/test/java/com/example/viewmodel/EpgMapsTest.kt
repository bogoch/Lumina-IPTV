package com.example.viewmodel

import com.example.data.local.CachedEpgEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class EpgMapsTest {

    private fun prog(ch: String, start: Long, title: String = "p$start") =
        CachedEpgEntity(playlistId = "pl", channelEpgId = ch, title = title, description = "", startTimeMs = start, endTimeMs = start + 10)

    @Test
    fun groupsPerChannelSortedAndShifted() {
        val map = EpgMaps.group(listOf(prog("a", 30), prog("b", 5), prog("a", 10)), offsetMs = 100)
        assertEquals(listOf(110L, 130L), map.getValue("a").map { it.startTimeMs })
        assertEquals(listOf(105L), map.getValue("b").map { it.startTimeMs })
    }

    @Test
    fun shortGuideThatAddsNothingKeepsTheSameMap() {
        val base = EpgMaps.group(listOf(prog("a", 10)), 0)
        // Channel already has a guide, and an empty short guide: nothing to add.
        val same = EpgMaps.withShortGuides(base, mapOf("a" to listOf(prog("a", 99)), "z" to emptyList()), 0)
        assertSame(base, same)
        assertSame(base, EpgMaps.withShortGuides(base, emptyMap(), 0))
    }

    @Test
    fun shortGuideFillsOnlyChannelsWithoutAGuide() {
        val base = EpgMaps.group(listOf(prog("a", 10)), 0)
        val merged = EpgMaps.withShortGuides(base, mapOf("s1" to listOf(prog("s1", 50), prog("s1", 20))), offsetMs = 5)
        assertNotSame(base, merged)
        assertEquals(listOf(25L, 55L), merged.getValue("s1").map { it.startTimeMs })
        assertEquals(base.getValue("a"), merged.getValue("a"))
        assertEquals(1, base.size) // base untouched
    }
}

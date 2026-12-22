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
        val same = EpgMaps.withShortGuides(base, mapOf("a" to listOf(prog("a", 99)), "z" to emptyList()), 0, nowMs = 15)
        assertSame(base, same)
        assertSame(base, EpgMaps.withShortGuides(base, emptyMap(), 0, nowMs = 15))
    }

    @Test
    fun shortGuideFillsOnlyChannelsWithoutAGuide() {
        val base = EpgMaps.group(listOf(prog("a", 10)), 0)
        val merged = EpgMaps.withShortGuides(base, mapOf("s1" to listOf(prog("s1", 50), prog("s1", 20))), offsetMs = 5, nowMs = 15)
        assertNotSame(base, merged)
        assertEquals(listOf(25L, 55L), merged.getValue("s1").map { it.startTimeMs })
        assertEquals(base.getValue("a"), merged.getValue("a"))
        assertEquals(1, base.size) // base untouched
    }

    @Test
    fun shortGuideShowsWhenTheStoredGuideIsAlreadyOver() {
        val base = EpgMaps.group(listOf(prog("a", 10)), 0)
        val merged = EpgMaps.withShortGuides(base, mapOf("a" to listOf(prog("a", 30), prog("a", 40))), 0, nowMs = 35)
        assertEquals(listOf(10L, 30L, 40L), merged.getValue("a").map { it.startTimeMs })
    }

    @Test
    fun shortGuideFillsAGapWithoutOverlappingTheStoredGuide() {
        val base = EpgMaps.group(listOf(prog("a", 10), prog("a", 45, "stored")), 0)
        val short = listOf(prog("a", 12), prog("a", 30), prog("a", 40), prog("a", 60))
        val merged = EpgMaps.withShortGuides(base, mapOf("a" to short), 0, nowMs = 35)
        assertEquals(listOf(10L, 30L, 45L, 60L), merged.getValue("a").map { it.startTimeMs })
    }

    @Test
    fun programmeOnNowIsCutToTheGapInTheStoredGuide() {
        val base = EpgMaps.group(listOf(prog("a", 22), prog("a", 38)), 0) // 22..32 and 38..48
        val merged = EpgMaps.withShortGuides(base, mapOf("a" to listOf(prog("a", 30))), 0, nowMs = 35) // 30..40
        assertEquals(listOf(22L to 32L, 32L to 38L, 38L to 48L), merged.getValue("a").map { it.startTimeMs to it.endTimeMs })
    }

    @Test
    fun shortGuidesOfTwoPlaylistsStayApart() {
        val one = EpgMaps.addShortGuides(emptyMap(), "p1", mapOf("7" to listOf(prog("7", 10, "one"))))
        val both = EpgMaps.addShortGuides(one, "p2", mapOf("7" to listOf(prog("7", 10, "two"))))
        val more = EpgMaps.addShortGuides(both, "p1", mapOf("8" to listOf(prog("8", 10))))
        assertEquals("one", more.getValue("p1").getValue("7").single().title)
        assertEquals("two", more.getValue("p2").getValue("7").single().title)
        assertEquals(setOf("7", "8"), more.getValue("p1").keys)
    }
}

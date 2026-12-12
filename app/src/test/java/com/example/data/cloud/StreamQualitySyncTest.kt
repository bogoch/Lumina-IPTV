package com.example.data.cloud

import com.example.data.local.MeasuredQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Measured stream qualities ride along in the playlist's hiddenCategories (rules allow it). */
class StreamQualitySyncTest {

    private val fhd = MeasuredQuality(1920, 1080, 50, "HEVC")
    private val hd = MeasuredQuality(1280, 720, 25, "H.264")

    @Test
    fun roundTripsThroughTheAccountEntries() {
        val map = mapOf("101" to fhd, "102" to hd)
        val encoded = PlaylistProfile.encodeStreamQualities(map)
        assertTrue(encoded.all { it.startsWith(PlaylistProfile.STREAM_QUALITY_PREFIX) })
        assertEquals(map, PlaylistProfile.decodeStreamQualities(encoded))
    }

    @Test
    fun keepsTheUsersRealHiddenCategories() {
        val hidden = listOf("Adults", "Radio") + PlaylistProfile.encodeStreamQualities(mapOf("1" to hd))
        val updated = PlaylistProfile.withStreamQualities(hidden, mapOf("1" to hd, "2" to fhd))
        val profile = PlaylistProfile(hiddenCategories = updated)
        assertEquals(listOf("Adults", "Radio"), profile.realHiddenCategories)
        assertEquals(mapOf("1" to hd, "2" to fhd), profile.cloudStreamQualities)
    }

    @Test
    fun staysWithinTheRulesEntryCap() {
        val many = (1..4000).associate { "$it" to fhd }
        val hidden = (1..300).map { "cat$it" }
        val updated = PlaylistProfile.withStreamQualities(hidden, many)
        assertTrue(updated.size <= PlaylistProfile.MAX_HIDDEN_ENTRIES)
        assertEquals(4000, PlaylistProfile.decodeStreamQualities(updated).size)
    }

    @Test
    fun skipsIdsThatWouldBreakTheFormat() {
        val encoded = PlaylistProfile.encodeStreamQualities(mapOf("a;b" to hd, "ok" to hd))
        assertEquals(setOf("ok"), PlaylistProfile.decodeStreamQualities(encoded).keys)
    }

    @Test
    fun labels() {
        assertEquals("1080p50", fhd.shortLabel)
        assertEquals("720p", hd.shortLabel)
        assertEquals("1080p · 50fps · HEVC", fhd.fullLabel)
        assertEquals("4K", MeasuredQuality(3840, 2160, 25).shortLabel)
        assertEquals("HEVC", MeasuredQuality.codecName("video/hevc"))
        assertEquals("H.264", MeasuredQuality.codecName("video/avc"))
    }
}

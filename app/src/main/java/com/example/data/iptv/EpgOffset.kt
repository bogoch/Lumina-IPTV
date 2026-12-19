package com.example.data.iptv

import com.example.data.local.CachedEpgEntity

/** Applies the viewer's guide-time correction to one downloaded XMLTV feed. */
object EpgOffset {
    fun applyToFeed(programs: List<CachedEpgEntity>, feedUrl: String, offsetMinutes: Int): List<CachedEpgEntity> {
        if (offsetMinutes == 0 || programs.isEmpty()) return programs
        // Public Israeli feeds have correct, zoned times.
        if (XmltvEpgParser.isIsraeliEpgUrl(feedUrl)) return programs
        val shiftMs = offsetMinutes * 60_000L
        return programs.map { it.copy(startTimeMs = it.startTimeMs + shiftMs, endTimeMs = it.endTimeMs + shiftMs) }
    }
}

package com.example.data.iptv

import com.example.data.local.CachedEpgEntity

/** Applies the viewer's guide-time correction to one downloaded XMLTV feed. */
object EpgOffset {
    fun applyToFeed(programs: List<CachedEpgEntity>, feedUrl: String, offsetMinutes: Int): List<CachedEpgEntity> {
        if (offsetMinutes == 0 || programs.isEmpty()) return programs
        // The public Israeli feeds never come through here (they are merged before the provider's
        // feed and have correct, zoned times), so every feed here gets the correction.
        val shiftMs = offsetMinutes * 60_000L
        return programs.map { it.copy(startTimeMs = it.startTimeMs + shiftMs, endTimeMs = it.endTimeMs + shiftMs) }
    }
}

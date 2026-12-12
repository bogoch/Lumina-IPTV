package com.example.viewmodel

import com.example.data.local.CachedEpgEntity

/** Builds the per-channel guide maps the view model exposes. Pure functions, run off the main thread. */
internal object EpgMaps {

    private fun shift(list: List<CachedEpgEntity>, offsetMs: Long): List<CachedEpgEntity> =
        if (offsetMs == 0L) list
        else list.map { it.copy(startTimeMs = it.startTimeMs + offsetMs, endTimeMs = it.endTimeMs + offsetMs) }

    /** The downloaded guide grouped by channel EPG id, each channel's programmes by start time. */
    fun group(programs: List<CachedEpgEntity>, offsetMs: Long): Map<String, List<CachedEpgEntity>> =
        shift(programs, offsetMs)
            .groupBy { it.channelEpgId }
            .mapValues { (_, list) -> list.sortedBy { it.startTimeMs } }

    /**
     * [base] plus the short guides of channels that have nothing in [base]. Returns [base] itself
     * (same instance) when no short guide adds anything, so screens and caches that compare by
     * identity see no change.
     */
    fun withShortGuides(
        base: Map<String, List<CachedEpgEntity>>,
        shortEpg: Map<String, List<CachedEpgEntity>>,
        offsetMs: Long
    ): Map<String, List<CachedEpgEntity>> {
        var merged: HashMap<String, List<CachedEpgEntity>>? = null
        for ((key, list) in shortEpg) {
            if (list.isEmpty() || !base[key].isNullOrEmpty()) continue
            val out = merged ?: HashMap(base).also { merged = it }
            out[key] = shift(list, offsetMs).sortedBy { it.startTimeMs }
        }
        return merged ?: base
    }
}

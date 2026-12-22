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
     * [base] plus the short guides of channels with nothing on at [nowMs] in [base]. Where [base]
     * has other programmes (already over, or later on), they stay and the short guide only fills
     * the times around them. Returns [base] itself
     * (same instance) when no short guide adds anything, so screens and caches that compare by
     * identity see no change.
     */
    fun withShortGuides(
        base: Map<String, List<CachedEpgEntity>>,
        shortEpg: Map<String, List<CachedEpgEntity>>,
        offsetMs: Long,
        nowMs: Long
    ): Map<String, List<CachedEpgEntity>> {
        var merged: HashMap<String, List<CachedEpgEntity>>? = null
        for ((key, list) in shortEpg) {
            if (list.isEmpty()) continue
            val stored = base[key].orEmpty()
            if (stored.any { nowMs >= it.startTimeMs && nowMs < it.endTimeMs }) continue
            val short = shift(list, offsetMs)
            val added = if (stored.isEmpty()) short else fitAround(stored, short, nowMs)
            if (added.isEmpty()) continue
            val out = merged ?: HashMap(base).also { merged = it }
            out[key] = (stored + added).sortedBy { it.startTimeMs }
        }
        return merged ?: base
    }

    /**
     * The programmes of [short] that have not ended and do not overlap [stored]. The one on now is
     * cut to the gap instead of dropped: two guides often differ by a minute or two.
     */
    private fun fitAround(stored: List<CachedEpgEntity>, short: List<CachedEpgEntity>, nowMs: Long): List<CachedEpgEntity> {
        val gapStart = stored.filter { it.endTimeMs <= nowMs }.maxOfOrNull { it.endTimeMs } ?: Long.MIN_VALUE
        val gapEnd = stored.filter { it.startTimeMs > nowMs }.minOfOrNull { it.startTimeMs } ?: Long.MAX_VALUE
        return short.mapNotNull { p ->
            when {
                p.endTimeMs <= nowMs -> null
                p.startTimeMs <= nowMs ->
                    p.copy(startTimeMs = maxOf(p.startTimeMs, gapStart), endTimeMs = minOf(p.endTimeMs, gapEnd))
                else -> p.takeIf { stored.none { s -> p.startTimeMs < s.endTimeMs && s.startTimeMs < p.endTimeMs } }
            }
        }
    }

    /** [cache] (short guides by playlist, then stream id) with [fetched] added to [playlistId]'s. */
    fun addShortGuides(
        cache: Map<String, Map<String, List<CachedEpgEntity>>>,
        playlistId: String,
        fetched: Map<String, List<CachedEpgEntity>>
    ): Map<String, Map<String, List<CachedEpgEntity>>> =
        cache + (playlistId to cache[playlistId].orEmpty() + fetched)
}

package com.example.viewmodel

import com.example.data.football.MatchStreamMatcher
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.MeasuredQuality
import com.example.data.local.StreamQualityMemory

/** Searches the guide's programmes. Goes over every channel, so never on the main thread. */
internal object EpgSearch {
    private const val MAX_HITS = 40

    /**
     * Programmes on now first, then by start time. A programme is listed once, not once for each
     * quality of its channel: on the favourite feed, or else the one that played best ([measured],
     * by stream id).
     */
    fun find(
        channels: List<CachedChannelEntity>,
        epgMap: Map<String, List<CachedEpgEntity>>,
        query: String,
        nowMs: Long,
        isFavorite: (streamId: String) -> Boolean = { false },
        measured: Map<String, MeasuredQuality> = emptyMap()
    ): List<EpgSearchHit> {
        val q = query.trim().lowercase()
        if (q.length < 2 || channels.isEmpty() || epgMap.isEmpty()) return emptyList()
        val hits = ArrayList<EpgSearchHit>(32)
        for (ch in channels) {
            val progs = epgMap[ch.streamId]?.takeIf { it.isNotEmpty() }
                ?: epgMap[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
                ?: continue
            for (prog in progs) {
                if (prog.endTimeMs <= nowMs) continue
                if (prog.title.lowercase().contains(q) || prog.description.lowercase().contains(q)) {
                    hits.add(EpgSearchHit(channel = ch, program = prog, isLiveNow = prog.startTimeMs <= nowMs))
                }
            }
        }
        // Both sorts are stable: feeds of one programme stay best first.
        val ordered = StreamQualityMemory.rankByMeasured(hits, { it.channel.streamId }, { measured[it] }).sortedWith(
            compareByDescending<EpgSearchHit> { it.isLiveNow }
                .thenBy { it.program.startTimeMs }
                .thenByDescending { isFavorite(it.channel.streamId) }
        )
        val seenIds = HashSet<Airing>()
        val seenNames = HashSet<Airing>()
        /** Names of the listed channels that have no guide id. */
        val seenNamesWithoutId = HashSet<Airing>()
        val result = ArrayList<EpgSearchHit>(MAX_HITS)
        for (hit in ordered) {
            fun airing(key: String) =
                key.takeIf { it.isNotEmpty() }?.let { Airing(it, hit.program.startTimeMs, hit.program.title.trim().lowercase()) }
            val id = airing(hit.channel.epgChannelId.trim().lowercase())
            val name = airing(channelName(hit.channel))
            // The name decides only when a guide id is missing: two ids are two channels, also when
            // both names clean to the same (Eurosport 1 of the UK and of Germany).
            val isRepeat = id in seenIds || (id == null && name in seenNames) || name in seenNamesWithoutId
            id?.let(seenIds::add)
            name?.let(seenNames::add)
            if (isRepeat) continue
            if (id == null) name?.let(seenNamesWithoutId::add)
            result.add(hit)
            if (result.size == MAX_HITS) break
        }
        return result
    }

    private data class Airing(val channelKey: String, val startMs: Long, val title: String)

    /** The cleaned name, or "" when nothing but digits is left of it: that names no channel. */
    private fun channelName(ch: CachedChannelEntity): String =
        MatchStreamMatcher.normalizeBaseChannelSignature(ch.name).takeUnless { n -> n.all { it.isDigit() } }.orEmpty()
}

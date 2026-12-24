package com.example.viewmodel

import com.example.data.football.MatchStreamMatcher
import com.example.data.football.MatchStreamResolution
import com.example.data.football.RankedStreamCandidate
import com.example.data.iptv.ChannelNameCleaner
import com.example.data.iptv.IsraeliChannelDictionary
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity

/** A match whose archive channel could not be told: the viewer picks it from [resolution]. */
data class ArchivePick(
    val resolution: MatchStreamResolution,
    /** True for "מה פספסתי?", false for the whole match. */
    val isRecap: Boolean,
    val asIfMinute: Int? = null
)

/** Finding the archive channel of a match the stored guide no longer reaches. */
internal object ArchiveSearch {
    /** Different channels whose archive guide is read, and how many of them at once. */
    const val MAX_CHANNELS = 16
    const val AT_ONCE = 6
    /** Copies of one channel tried until one has an archive guide. */
    const val MAX_COPIES = 3

    fun nameOf(channel: CachedChannelEntity): String =
        IsraeliChannelDictionary.resolveCanonicalBucket(channel.name, channel.categoryName)
            ?.let { IsraeliChannelDictionary.hebrewLabelForBucket(it) }
            ?: ChannelNameCleaner.format(channel.name, true)

    private fun sameChannelKey(channel: CachedChannelEntity): String =
        IsraeliChannelDictionary.resolveCanonicalBucket(channel.name, channel.categoryName)
            ?: MatchStreamMatcher.normalizeBaseChannelSignature(channel.name).ifBlank { channel.streamId }

    /**
     * The copies (HD, FHD, backup) of each channel together, best channel first, so that many copies
     * of one channel don't leave the others unasked. [aired]: the channel the guide named when the
     * match was on; it comes first.
     */
    fun channelGroups(ranked: List<RankedStreamCandidate>, aired: String?): List<List<RankedStreamCandidate>> =
        ranked.groupBy { sameChannelKey(it.channel) }.values
            .sortedByDescending { copies -> aired != null && copies.any { nameOf(it.channel) == aired } }
            .take(MAX_CHANNELS)

    /** The guide [ask] gives for the first copy that has one, and that copy. */
    suspend fun firstCopyWithGuide(
        copies: List<RankedStreamCandidate>,
        ask: suspend (CachedChannelEntity) -> List<CachedEpgEntity>
    ): Pair<RankedStreamCandidate, List<CachedEpgEntity>>? {
        for (copy in copies.take(MAX_COPIES)) {
            val guide = ask(copy.channel)
            if (guide.isNotEmpty()) return copy to guide
        }
        return null
    }
}

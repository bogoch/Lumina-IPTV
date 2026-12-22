package com.example.viewmodel

import com.example.data.cloud.WatchProgress
import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity

/**
 * Rules for the "continue watching" row: a movie or episode opened for a moment shouldn't stick
 * there, and a finished one has nothing to continue.
 */
object ContinueWatching {
    /** Less than this and the item doesn't count as started. */
    const val MIN_RESUME_MS = 2 * 60_000L

    /** A movie or episode watched this far plays from the start next time. Stricter than [WATCHED_FRACTION]. */
    private const val FINISHED_FRACTION = 0.95f

    /** Watched this far, it has the "watched" mark, and a series moves on to its next episode. */
    const val WATCHED_FRACTION = 0.88f

    /**
     * An episode marked as watched by hand is stored with exactly this position and length: the
     * history has no other field to tell it from one that was really watched.
     */
    const val MARKED_EPISODE_MS = 2_700_000L

    /** A series left longer than this doesn't offer its next episode any more. */
    private const val NEXT_EPISODE_DAYS_MS = 14 * 24 * 3_600_000L

    /**
     * The next episode starts about 15 s before the end, and the position is saved every 15 s, so
     * the last save can be about 30 s before the end.
     */
    private const val EPISODE_TAIL_MS = 35_000L
    private const val SHORT_EPISODE_MIN_FRACTION = 0.8f

    /**
     * Whether to write progress for an item. Live channels are always recorded (they feed "recent
     * channels" and auto-play). A movie or episode is recorded once it has played [MIN_RESUME_MS],
     * or when it already has an entry (keep that entry current). A finished entry is the
     * exception: it plays from the start, and a short look must not take its "watched" mark away.
     */
    fun shouldSave(contentType: MediaContentType, positionMs: Long, existing: WatchProgress?): Boolean {
        if (contentType == MediaContentType.LIVE) return true
        return (existing != null && !isFinished(existing)) || positionMs >= MIN_RESUME_MS
    }

    /** Watched to the end, or marked as watched (stored with the position equal to the duration). */
    fun isFinished(item: WatchProgress): Boolean {
        if (item.progressFraction >= FINISHED_FRACTION) return true
        // A short episode followed by the next one is left before it reaches that fraction.
        return MediaContentType.fromRaw(item.contentType) == MediaContentType.EPISODE &&
            item.progressFraction >= SHORT_EPISODE_MIN_FRACTION &&
            item.durationMs - item.positionMs <= EPISODE_TAIL_MS
    }

    /** Has the "watched" mark. Between this and [isFinished] it still opens at its saved position. */
    fun isWatched(item: WatchProgress): Boolean = item.progressFraction >= WATCHED_FRACTION || isFinished(item)

    private fun isMarkedByHand(item: WatchProgress): Boolean =
        item.positionMs == MARKED_EPISODE_MS && item.durationMs == MARKED_EPISODE_MS

    /** Where a movie or episode starts: its saved position, or 0 when it is new or finished. */
    fun resumePositionMs(item: WatchProgress?): Long =
        if (item == null || isFinished(item)) 0L else item.positionMs.coerceAtLeast(0L)

    /** Whether an entry shows in the "continue watching" row. */
    fun isShown(item: WatchProgress): Boolean {
        val type = MediaContentType.fromRaw(item.contentType)
        if (type == MediaContentType.LIVE) return false
        if (item.itemKey.startsWith(INTERNAL_KEY_PREFIX)) return false
        if (item.positionMs < MIN_RESUME_MS) return false
        // An episode leaves at the point where the series page moves on to the next one.
        return if (type == MediaContentType.EPISODE) !isWatched(item) else !isFinished(item)
    }

    /** Watch-history entries whose key starts with this are app signals, not something watched. */
    const val INTERNAL_KEY_PREFIX = "__"

    /** Whether a saved provider id means [playlistId]. Blank (saved before it was kept) matches any. */
    fun isOf(savedPlaylistId: String, playlistId: String): Boolean =
        savedPlaylistId.isBlank() || savedPlaylistId == playlistId

    /** The channel auto-play starts with: [lastChannel], else the first. */
    fun autoPlayChannel(
        channels: List<CachedChannelEntity>,
        lastChannelId: String,
        lastPlaylistId: String,
        history: List<WatchProgress>
    ): CachedChannelEntity? = lastChannel(channels, lastChannelId, lastPlaylistId, history) ?: channels.firstOrNull()

    /**
     * The last channel watched on this device, else the newest in the history, else null. The same
     * id at another provider is another channel.
     */
    fun lastChannel(
        channels: List<CachedChannelEntity>,
        lastChannelId: String,
        lastPlaylistId: String,
        history: List<WatchProgress>
    ): CachedChannelEntity? {
        val playlistId = channels.firstOrNull()?.playlistId ?: return null
        val last = if (isOf(lastPlaylistId, playlistId)) channels.firstOrNull { it.streamId == lastChannelId } else null
        return last
            ?: history.firstOrNull { it.contentType == MediaContentType.LIVE.name && isOf(it.playlistId, playlistId) }
                ?.let { seen -> channels.firstOrNull { it.streamId == seen.itemKey } }
    }

    /** The movie or episode a TV launcher card points at; the active provider's one comes first. */
    fun launcherItem(history: List<WatchProgress>, itemKey: String, activePlaylistId: String?): WatchProgress? {
        val matches = history.filter {
            it.itemKey == itemKey && MediaContentType.fromRaw(it.contentType) != MediaContentType.LIVE
        }
        return matches.firstOrNull { it.playlistId == activePlaylistId } ?: matches.firstOrNull()
    }

    /**
     * One card of the row. With [isNext], [item] is the episode that was finished and the card
     * stands for the one after it: it opens the series page and has nothing to resume.
     */
    data class Card(val item: WatchProgress, val isNext: Boolean = false)

    /** How an episode is kept in the set of episodes known to have nothing after them. */
    fun episodeKey(playlistId: String, episodeId: String): String = "$playlistId::$episodeId"

    /**
     * The row, from [history] (newest first). A series has one card, by its newest
     * episode: in progress, or "next episode" when it was really watched to its end lately. When
     * that one gives no card (marked by hand, long ago, the last), its newest episode in progress.
     * [lastEpisodes] holds the [episodeKey]s known to have no episode after them.
     */
    fun rowFor(
        history: List<WatchProgress>,
        playlistId: String,
        nowMs: Long,
        lastEpisodes: Set<String> = emptySet(),
        limit: Int = 15
    ): List<Card> {
        fun cardOf(item: WatchProgress): Card? = when {
            isShown(item) -> Card(item)
            !isEpisodeOfSeries(item) || !isWatched(item) || isMarkedByHand(item) || !isRecent(item, nowMs) -> null
            episodeKey(playlistId, item.itemKey) in lastEpisodes -> null
            else -> Card(item, isNext = true)
        }
        val own = history.filter { it.playlistId == playlistId }
        val cardOfSeries = own.filter { isEpisodeOfSeries(it) && (isShown(it) || isWatched(it)) }
            .groupBy { it.seriesId }
            .mapValues { (_, episodes) -> cardOf(episodes.first()) ?: episodes.firstOrNull(::isShown)?.let { Card(it) } }
        return own.asSequence()
            .mapNotNull { item ->
                if (isEpisodeOfSeries(item)) cardOfSeries[item.seriesId]?.takeIf { it.item === item } else cardOf(item)
            }
            .take(limit)
            .toList()
    }

    /**
     * The finished episode to store as marked by hand when [removed] is taken out of the row, or
     * null. Deleting it instead would bring the card back for the episode before it, and removing
     * an episode in progress would put "next episode" of the same series in its place.
     */
    fun toCloseOnRemove(history: List<WatchProgress>, removed: WatchProgress, nowMs: Long): WatchProgress? {
        if (!isEpisodeOfSeries(removed)) return null
        val rest = if (isWatched(removed)) history else history.filter { it.id != removed.id }
        return rowFor(rest, removed.playlistId, nowMs, limit = Int.MAX_VALUE)
            .firstOrNull { it.isNext && it.item.seriesId == removed.seriesId }
            ?.item
            ?.copy(positionMs = MARKED_EPISODE_MS, durationMs = MARKED_EPISODE_MS)
    }

    private fun isEpisodeOfSeries(item: WatchProgress): Boolean =
        item.contentType == MediaContentType.EPISODE.name && item.seriesId.isNotBlank()

    private fun isRecent(item: WatchProgress, nowMs: Long): Boolean {
        val at = (item.updatedAt ?: item.createdAt)?.toDate()?.time ?: return false
        return nowMs - at <= NEXT_EPISODE_DAYS_MS
    }
}

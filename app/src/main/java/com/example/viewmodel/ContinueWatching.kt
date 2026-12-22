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

    /** A movie or episode watched this far is done (same bar as "watched" elsewhere is 0.88; this one is stricter). */
    private const val FINISHED_FRACTION = 0.95f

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

    /** Where a movie or episode starts: its saved position, or 0 when it is new or finished. */
    fun resumePositionMs(item: WatchProgress?): Long =
        if (item == null || isFinished(item)) 0L else item.positionMs.coerceAtLeast(0L)

    /** Whether an entry shows in the "continue watching" row. */
    fun isShown(item: WatchProgress): Boolean {
        val type = MediaContentType.fromRaw(item.contentType)
        if (type == MediaContentType.LIVE) return false
        if (item.itemKey.startsWith(INTERNAL_KEY_PREFIX)) return false
        if (item.positionMs < MIN_RESUME_MS) return false
        return !isFinished(item)
    }

    /** Watch-history entries whose key starts with this are app signals, not something watched. */
    const val INTERNAL_KEY_PREFIX = "__"

    /** Whether a saved provider id means [playlistId]. Blank (saved before it was kept) matches any. */
    fun isOf(savedPlaylistId: String, playlistId: String): Boolean =
        savedPlaylistId.isBlank() || savedPlaylistId == playlistId

    /**
     * The channel auto-play starts with: the last one watched on this device, else the newest in the
     * history, else the first. The same id at another provider is another channel.
     */
    fun autoPlayChannel(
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
            ?: channels.first()
    }

    /** The movie or episode a TV launcher card points at; the active provider's one comes first. */
    fun launcherItem(history: List<WatchProgress>, itemKey: String, activePlaylistId: String?): WatchProgress? {
        val matches = history.filter {
            it.itemKey == itemKey && MediaContentType.fromRaw(it.contentType) != MediaContentType.LIVE
        }
        return matches.firstOrNull { it.playlistId == activePlaylistId } ?: matches.firstOrNull()
    }

    fun rowFor(history: List<WatchProgress>, playlistId: String, limit: Int = 15): List<WatchProgress> =
        history.asSequence()
            .filter { it.playlistId == playlistId && isShown(it) }
            .take(limit)
            .toList()
}

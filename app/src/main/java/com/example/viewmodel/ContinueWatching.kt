package com.example.viewmodel

import com.example.data.cloud.WatchProgress
import com.example.data.cloud.MediaContentType

/**
 * Rules for the "continue watching" row: a movie or episode opened for a moment shouldn't stick
 * there, and a finished movie has nothing to continue.
 */
object ContinueWatching {
    /** Less than this and the item doesn't count as started. */
    const val MIN_RESUME_MS = 2 * 60_000L

    /** A movie watched this far is done (same bar as "watched" elsewhere is 0.88; this one is stricter). */
    private const val FINISHED_FRACTION = 0.95f

    /**
     * Whether to write progress for an item. Live channels are always recorded (they feed "recent
     * channels" and auto-play). A movie or episode is recorded once it has played [MIN_RESUME_MS],
     * or when it already has an entry (keep that entry current).
     */
    fun shouldSave(contentType: MediaContentType, positionMs: Long, hasExistingEntry: Boolean): Boolean {
        if (contentType == MediaContentType.LIVE) return true
        return hasExistingEntry || positionMs >= MIN_RESUME_MS
    }

    /** Whether an entry shows in the "continue watching" row. */
    fun isShown(item: WatchProgress): Boolean {
        val type = MediaContentType.fromRaw(item.contentType)
        if (type == MediaContentType.LIVE) return false
        if (item.itemKey.startsWith(INTERNAL_KEY_PREFIX)) return false
        if (item.positionMs < MIN_RESUME_MS) return false
        if (type == MediaContentType.MOVIE && item.progressFraction >= FINISHED_FRACTION) return false
        return true
    }

    /** Watch-history entries whose key starts with this are app signals, not something watched. */
    const val INTERNAL_KEY_PREFIX = "__"

    fun rowFor(history: List<WatchProgress>, playlistId: String, limit: Int = 15): List<WatchProgress> =
        history.asSequence()
            .filter { it.playlistId == playlistId && isShown(it) }
            .take(limit)
            .toList()
}

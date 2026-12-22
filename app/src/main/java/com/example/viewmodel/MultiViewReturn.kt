package com.example.viewmodel

/** What was playing when the split screen opened over the player, to go back to on Back. */
internal class MultiViewReturn {
    private var request: PlaybackRequest? = null

    /** [playing] is null when the split screen was opened from a menu: Back then goes to the menu. */
    fun onOpen(playing: PlaybackRequest?) {
        request = playing
    }

    /** The player reports its last position as it closes, just after the split screen opened. */
    fun onPosition(of: PlaybackRequest, positionMs: Long) {
        val saved = request ?: return
        val isLive = of.contentType == com.example.data.cloud.MediaContentType.LIVE && !of.isCatchup
        if (!isLive && saved.isSameItemAs(of)) request = saved.copy(startPositionMs = positionMs.coerceAtLeast(0L))
    }

    /** The playback to return to, once. */
    fun take(): PlaybackRequest? = request.also { request = null }
}

/** The live channel on screen, for the first half of the split screen; null for a film or the archive. */
internal fun PlaybackRequest?.liveChannel(
    find: (String) -> com.example.data.local.CachedChannelEntity?
): com.example.data.local.CachedChannelEntity? =
    this?.takeIf { it.contentType == com.example.data.cloud.MediaContentType.LIVE && !it.isCatchup }?.let { find(it.itemKey) }

package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The live channel watched before this one, for "back to the previous channel". */
internal class PreviousChannel {
    private val _channel = MutableStateFlow<CachedChannelEntity?>(null)
    val channel: StateFlow<CachedChannelEntity?> = _channel.asStateFlow()

    /** What was playing when the player was last closed; only until something live opens again. */
    private var closed: PlaybackRequest? = null

    /** [streamId] opens in place of [active] (null when no player is open). */
    fun onOpen(active: PlaybackRequest?, playlistId: String, streamId: String, find: (String) -> CachedChannelEntity?) {
        val outgoing = (active ?: closed)
            ?.takeIf { it.isLiveBroadcast && it.playlistId == playlistId && it.itemKey != streamId }
        closed = null
        if (outgoing != null) find(outgoing.itemKey)?.let { _channel.value = it }
    }

    /** The player closes while [active] is on. */
    fun onClose(active: PlaybackRequest?) {
        closed = active?.takeIf { it.isLiveBroadcast }
    }

    /** The split screen takes over from [active]. From a menu (null) the player closed before it still counts. */
    fun onSplitScreen(active: PlaybackRequest?) {
        if (active != null) onClose(active)
    }

    /** Runs a switch to another source of the same channel: the source left behind is not "previous". */
    fun keepDuring(switch: () -> Unit) {
        val before = _channel.value
        switch()
        _channel.value = before
    }

    private val PlaybackRequest.isLiveBroadcast: Boolean
        get() = contentType == MediaContentType.LIVE && !isCatchup
}

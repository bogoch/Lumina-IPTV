package com.example.viewmodel

import com.example.data.local.CachedChannelEntity

/** Which channel up/down zapping lands on, wrapping around the list. */
object ZapNavigator {
    fun next(channels: List<CachedChannelEntity>, fromStreamId: String, delta: Int): CachedChannelEntity? {
        if (channels.isEmpty()) return null
        val idx = channels.indexOfFirst { it.streamId == fromStreamId }
        if (idx == -1) return channels.first()
        val n = channels.size
        return channels[((idx + delta) % n + n) % n]
    }
}

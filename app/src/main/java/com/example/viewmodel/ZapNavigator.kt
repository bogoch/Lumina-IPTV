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

    /**
     * Next channel from [playingId] in the zap list [context], or in [all] when the playing channel
     * is not part of that list. [anchorId] is the channel the viewer chose when a backup source is
     * playing in its place: zapping goes on from there. The first step skips the playing backup,
     * which often sits right next to it.
     */
    fun next(
        context: List<CachedChannelEntity>,
        all: List<CachedChannelEntity>,
        playingId: String,
        anchorId: String?,
        delta: Int
    ): CachedChannelEntity? {
        for (list in listOf(context, all)) {
            if (anchorId != null && list.any { it.streamId == anchorId }) {
                val target = next(list, anchorId, delta)
                if (target?.streamId != playingId) return target
                return next(list, anchorId, if (delta < 0) delta - 1 else delta + 1)
            }
            if (list.any { it.streamId == playingId }) return next(list, playingId, delta)
        }
        return next(context.ifEmpty { all }, playingId, delta)
    }

    /** The zap list to keep for [channelId]: none when the channel is not part of it. */
    fun contextFor(context: List<CachedChannelEntity>?, channelId: String): List<CachedChannelEntity>? =
        context?.takeIf { list -> list.any { it.streamId == channelId } }

    /** After a switch to the backup source [backupId]; a chain of backups keeps the first channel. */
    fun anchorAfterSwitch(current: ZapAnchor?, playingId: String?, backupId: String): ZapAnchor? {
        val chosen = current?.chosenFor(playingId) ?: playingId ?: return null
        return ZapAnchor(playingId = backupId, chosenId = chosen).takeIf { chosen != backupId }
    }
}

/** A backup source ([playingId]) is on in place of the channel the viewer chose ([chosenId]). */
data class ZapAnchor(val playingId: String, val chosenId: String) {
    fun chosenFor(playing: String?): String? = chosenId.takeIf { playing == playingId }
}

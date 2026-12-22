package com.example.ui.player

import com.example.data.local.CachedChannelEntity

/**
 * The channel a number typed on the remote means: the one with that number, or else the one at that
 * place in the list. The number of a hidden channel means nothing, rather than some other channel.
 */
internal fun channelForDigits(
    number: Int,
    channels: List<CachedChannelEntity>,
    hidden: List<CachedChannelEntity>
): CachedChannelEntity? =
    channels.firstOrNull { it.number == number }
        ?: if (hidden.any { it.number == number }) null else channels.getOrNull(number - 1)

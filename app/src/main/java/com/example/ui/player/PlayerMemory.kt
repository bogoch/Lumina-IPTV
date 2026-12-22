package com.example.ui.player

import androidx.media3.common.C
import com.example.data.iptv.MemoryBudget

/**
 * How much video the player may hold in memory. Its own limit is about 140 MB per player, more
 * than a TV stick can spare for the whole app; a high-bitrate channel really reaches it.
 * Sizes follow https://developer.android.com/training/tv/playback/memory (1 GB device, 1080p).
 */
internal object PlayerMemory {
    const val SINGLE_BYTES = 50 * 1024 * 1024
    const val PANE_BYTES = 20 * 1024 * 1024

    /** The buffer cap in bytes, or [C.LENGTH_UNSET] for the player's own (a phone with enough memory). */
    fun targetBufferBytes(isTv: Boolean, budget: MemoryBudget, isMultiView: Boolean): Int = when {
        !isTv && budget != MemoryBudget.LOW -> C.LENGTH_UNSET
        isMultiView -> PANE_BYTES
        else -> SINGLE_BYTES
    }
}

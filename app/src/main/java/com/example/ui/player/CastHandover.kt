package com.example.ui.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player

/**
 * While a Chromecast plays this stream the player here is stopped, not paused: a paused player keeps
 * its connection to the provider, and many accounts allow only one.
 */
@Stable
internal class CastHandover(private val player: Player) {
    /** Compose state: starting to cast must also cancel a next-episode countdown already on screen. */
    var isActive by mutableStateOf(false)

    /** Where the Chromecast is, as last heard. */
    var positionMs = 0L

    /** Where the viewer is: on the Chromecast while it plays, otherwise here. */
    fun currentPositionMs(): Long = if (isActive) positionMs else player.currentPosition.coerceAtLeast(0L)

    /** Stops the player here. Casting again (another device) goes on from where the first one was. */
    fun start() {
        positionMs = currentPositionMs()
        player.pause()
        player.stop()
        isActive = true
    }
}

/**
 * Time for the next-episode card. Not while casting: its countdown would start the next episode here,
 * next to the Chromecast.
 */
internal fun isNextEpisodeDue(isCasting: Boolean, ended: Boolean, positionMs: Long, durationMs: Long): Boolean =
    !isCasting && (ended || (durationMs > 60_000L && (durationMs - positionMs) in 1L..25_000L))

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
internal class CastHandover(
    private val player: Player,
    private val stopRemote: () -> Unit = com.example.data.cast.Chromecast::stop
) {
    /** Compose state: starting to cast must also cancel a next-episode countdown already on screen. */
    var isActive by mutableStateOf(false)

    /** Where the Chromecast is, as last heard. */
    var positionMs = 0L

    private var seekToSend: Long? = null

    /** Where the viewer is: on the Chromecast while it plays, otherwise here. */
    fun currentPositionMs(): Long = if (isActive) positionMs else player.currentPosition.coerceAtLeast(0L)

    /** Stops the player here. Casting again (another device) goes on from where the first one was. */
    fun start() {
        positionMs = currentPositionMs()
        player.pause()
        player.stop()
        isActive = true
        seekToSend = null
    }

    /**
     * This device plays from now on: stops the Chromecast, so it lets go of the provider's
     * connection. Not casting first, so nothing here answers to the Chromecast stopping.
     */
    fun takeBack() {
        if (!isActive) return
        isActive = false
        stopRemote()
    }

    /** The player here closes and the Chromecast stops too. Still casting, for the position saved on close. */
    fun stopWithPlayer() {
        if (isActive) stopRemote()
    }

    /** Moves whoever is playing. The Chromecast gets it with the next [sync], not on every step of a drag. */
    fun seekTo(targetMs: Long) {
        player.seekTo(targetMs)
        if (isActive) {
            positionMs = targetMs
            seekToSend = targetMs
        }
    }

    /** Once a second while casting: passes on a seek made here, or else hears where the Chromecast is. */
    fun sync(remotePositionMs: () -> Long?, remoteSeek: (Long) -> Unit) {
        val target = seekToSend
        if (target != null) {
            seekToSend = null
            remoteSeek(target)
        } else {
            remotePositionMs()?.let { positionMs = it }
        }
    }
}

/**
 * Time for the next-episode card. Not while casting: its countdown would start the next episode here,
 * next to the Chromecast.
 */
internal fun isNextEpisodeDue(isCasting: Boolean, ended: Boolean, positionMs: Long, durationMs: Long): Boolean =
    !isCasting && (ended || (durationMs > 60_000L && (durationMs - positionMs) in 1L..25_000L))

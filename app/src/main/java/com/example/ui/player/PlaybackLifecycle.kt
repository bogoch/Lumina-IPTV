package com.example.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pauses [players] when the app leaves the screen (Home on the TV remote, switching apps, screen
 * off) and resumes them when it comes back. Without this a live channel keeps playing, with
 * sound, behind the launcher.
 *
 * Picture-in-picture keeps the activity started, so playback in the PiP window is unaffected.
 * [keepPlayingInBackground] is checked when the app is stopped: audio-only listening returns true.
 * [isLive] rejoins live streams at the live edge on return instead of resuming minutes behind.
 */
@Composable
fun PauseWhenBackgrounded(
    players: List<Player>,
    isLive: Boolean,
    keepPlayingInBackground: () -> Boolean = { false }
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestIsLive by rememberUpdatedState(isLive)
    val latestKeepPlaying by rememberUpdatedState(keepPlayingInBackground)

    DisposableEffect(Unit) {
        PlayerPresence.opened()
        onDispose { PlayerPresence.closed() }
    }

    DisposableEffect(lifecycleOwner, players) {
        val pausedByUs = mutableSetOf<Player>()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!latestKeepPlaying()) {
                        players.forEach { player ->
                            if (player.playWhenReady) {
                                pausedByUs += player
                                player.pause()
                            }
                        }
                    }
                }
                Lifecycle.Event.ON_START -> {
                    pausedByUs.forEach { player ->
                        if (latestIsLive && player.isCurrentMediaItemLive) player.seekToDefaultPosition()
                        player.play()
                    }
                    pausedByUs.clear()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * Loads a dropped live stream again at the live edge, not where it broke off. Leaves
 * playWhenReady alone: a retry must not start sound behind the launcher after Home (coming back
 * resumes it, see [PauseWhenBackgrounded]) or undo the viewer's pause.
 */
internal fun Player.rejoinLive() {
    seekToDefaultPosition()
    prepare()
}

/**
 * Waits while a call or another app holds the sound. Loading again meanwhile would ask for the
 * sound back: refused, the player ends up paused; granted, it talks over a voice message.
 */
internal suspend fun Player.awaitNotSilenced() {
    while (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) delay(500L)
}

/** What the app plays, for the system's audio focus. */
internal val MovieAudioAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

/**
 * Whether a player stops for calls and other apps' sound, and when headphones are unplugged.
 * Phones only: on a TV system sounds or an HDMI hiccup must never pause what is on. In
 * multi-view only the pane that is heard; panes of one app would take the focus from each other.
 */
internal fun handlesAudioFocus(isTv: Boolean, isAudible: Boolean): Boolean = !isTv && isAudible

/**
 * Back on this device after a Chromecast played the stream: a film goes on from [castPositionMs],
 * live from the live edge. The stream was stopped, not paused, so it is loaded again.
 */
internal fun Player.resumeAfterCast(isLive: Boolean, castPositionMs: Long) {
    if (isLive) {
        rejoinLive()
    } else {
        seekTo(castPositionMs)
        prepare()
    }
}

/**
 * Play/pause from the controls or the remote. Goes by what was asked for, not by whether a picture
 * is moving, so a stream that is still loading or reconnecting can be paused too.
 */
internal fun Player.togglePlay(hasError: Boolean) {
    // Silenced by a call or another app: the press asks for the sound back.
    val isSuppressed = playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
    if (playWhenReady && !isSuppressed && !hasError && playbackState != Player.STATE_ENDED) pause() else play()
}

/**
 * Publishes [player] as the app's media session while it is on screen, so the remote's
 * play/pause and media keys, the voice assistant ("pause"), Bluetooth headsets and the system
 * media controls reach the player.
 */
@Composable
fun PlayerMediaSession(player: Player?, sessionId: String) {
    val context = LocalContext.current
    DisposableEffect(player, sessionId) {
        val session = player?.let {
            runCatching { MediaSession.Builder(context, it).setId(sessionId).build() }.getOrNull()
        }
        onDispose { session?.release() }
    }
}

/** Whether a player screen (single or multiview) is open in this process. Read by background work. */
object PlayerPresence {
    private val open = MutableStateFlow(0)
    /** How many player screens are open; the screens under them can stop their clocks. */
    val openCount: StateFlow<Int> = open.asStateFlow()
    val isOpen: Boolean get() = open.value > 0
    fun opened() { open.update { it + 1 } }
    fun closed() { open.update { (it - 1).coerceAtLeast(0) } }
}

/** Tells whether a call or another app holds the sound of [players]; false once they are gone. */
@Composable
internal fun ReportSilenced(players: List<Player>, onSilenced: (Boolean) -> Unit) {
    val latestOnSilenced by rememberUpdatedState(onSilenced)
    DisposableEffect(players) {
        fun report() = latestOnSilenced(
            players.any { it.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE }
        )
        val listener = object : Player.Listener {
            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) = report()
        }
        players.forEach { it.addListener(listener) }
        report()
        onDispose {
            players.forEach { it.removeListener(listener) }
            latestOnSilenced(false)
        }
    }
}

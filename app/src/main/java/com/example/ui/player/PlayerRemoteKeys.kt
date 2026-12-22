package com.example.ui.player

import androidx.compose.ui.input.key.Key

/** What a remote key does in the player when no on-screen button should handle it. */
internal enum class PlayerRemoteAction {
    /** Not ours: let the focused button or the focus system handle the key. */
    PASS,
    ZAP_NEXT,
    ZAP_PREVIOUS,
    OPEN_CHANNEL_DRAWER,
    SHOW_CONTROLS,
    SEEK_BACK,
    SEEK_FORWARD,
    TOGGLE_PLAY,
    PLAY,
    PAUSE,
    CONFIRM_DIGITS
}

/** The player state that decides what a remote key means. */
internal data class PlayerKeyState(
    val isTrueLive: Boolean,
    /** The controls overlay is on screen (its buttons hold the focus). */
    val controlsVisible: Boolean,
    /** A side drawer (channels, match centre) is open and owns the arrows and OK. */
    val drawerOpen: Boolean,
    /** Channel digits typed with the remote, waiting for OK. */
    val hasPendingDigits: Boolean,
    val isRtl: Boolean
)

/**
 * Maps a remote key press to a player action.
 *
 * With the controls hidden the arrows act directly on the video: on live TV up/down change
 * channel and the arrow toward the channel drawer opens it (the drawer sits at the end side,
 * so left in Hebrew); on films and series left/right seek. Any other arrow or OK only brings
 * the controls back, so the first press never lands on a hidden button.
 * With the controls on screen, arrows and OK belong to the focused button.
 * Channel and media keys work in every state except inside a drawer.
 */
internal fun resolvePlayerKey(key: Key, state: PlayerKeyState): PlayerRemoteAction {
    val live = state.isTrueLive

    // Media keys on the remote work whatever is on screen.
    when (key) {
        Key.MediaPlayPause -> return PlayerRemoteAction.TOGGLE_PLAY
        Key.MediaPlay -> return PlayerRemoteAction.PLAY
        Key.MediaPause -> return PlayerRemoteAction.PAUSE
        Key.ChannelUp -> return if (live) PlayerRemoteAction.ZAP_NEXT else PlayerRemoteAction.PASS
        Key.ChannelDown -> return if (live) PlayerRemoteAction.ZAP_PREVIOUS else PlayerRemoteAction.PASS
        Key.MediaFastForward -> return if (live) PlayerRemoteAction.PASS else PlayerRemoteAction.SEEK_FORWARD
        Key.MediaRewind -> return if (live) PlayerRemoteAction.PASS else PlayerRemoteAction.SEEK_BACK
    }

    if (state.drawerOpen) return PlayerRemoteAction.PASS

    if (key.isOkKey() && state.hasPendingDigits && live) return PlayerRemoteAction.CONFIRM_DIGITS

    if (key == Key.MediaNext && live) return PlayerRemoteAction.ZAP_NEXT
    if (key == Key.MediaPrevious && live) return PlayerRemoteAction.ZAP_PREVIOUS
    if (key == Key.Guide && live) return PlayerRemoteAction.OPEN_CHANNEL_DRAWER

    if (state.controlsVisible) return PlayerRemoteAction.PASS

    val towardDrawer = if (state.isRtl) Key.DirectionLeft else Key.DirectionRight
    return when (key) {
        Key.DirectionUp -> if (live) PlayerRemoteAction.ZAP_NEXT else PlayerRemoteAction.SHOW_CONTROLS
        Key.DirectionDown -> if (live) PlayerRemoteAction.ZAP_PREVIOUS else PlayerRemoteAction.SHOW_CONTROLS
        // Films: the timeline always runs left to right (like the seek buttons), also in Hebrew.
        Key.DirectionLeft -> when {
            !live -> PlayerRemoteAction.SEEK_BACK
            key == towardDrawer -> PlayerRemoteAction.OPEN_CHANNEL_DRAWER
            else -> PlayerRemoteAction.SHOW_CONTROLS
        }
        Key.DirectionRight -> when {
            !live -> PlayerRemoteAction.SEEK_FORWARD
            key == towardDrawer -> PlayerRemoteAction.OPEN_CHANNEL_DRAWER
            else -> PlayerRemoteAction.SHOW_CONTROLS
        }
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Menu, Key.Info -> PlayerRemoteAction.SHOW_CONTROLS
        else -> PlayerRemoteAction.PASS
    }
}

/** What OK does in the player, before the ordinary key map ([resolvePlayerKey]). */
internal enum class OkRoute {
    /** A button or a drawer owns OK, or the ordinary key map decides. */
    KEY_MAP,
    RETRY,
    PLAY_NEXT_EPISODE,
    /** A goal banner is up: a short press switches to its match on release. Holding is as in [PRESS_OR_HOLD]. */
    WATCH_GOAL,
    /** The half-time offer is on screen. */
    ACCEPT_OFFER,
    /** Watching live: a short press shows the controls on release, holding goes to the previous channel. */
    PRESS_OR_HOLD,
    /** Auto-repeat of a held OK: only counts for a press that started as [PRESS_OR_HOLD] or [WATCH_GOAL]. */
    HELD
}

internal fun resolveOkKey(
    repeatCount: Int,
    state: PlayerKeyState,
    hasError: Boolean,
    nextEpisodeCard: Boolean,
    /** A goal banner is up with nothing else on screen, long enough for OK to mean it. */
    goalBanner: Boolean = false,
    halfTimeOffer: Boolean = false
): OkRoute = when {
    state.controlsVisible || state.drawerOpen -> OkRoute.KEY_MAP
    repeatCount > 0 -> OkRoute.HELD
    hasError -> OkRoute.RETRY
    nextEpisodeCard -> OkRoute.PLAY_NEXT_EPISODE
    goalBanner && !state.hasPendingDigits -> OkRoute.WATCH_GOAL
    halfTimeOffer && !state.hasPendingDigits -> OkRoute.ACCEPT_OFFER
    state.isTrueLive && !state.hasPendingDigits -> OkRoute.PRESS_OR_HOLD
    else -> OkRoute.KEY_MAP
}

/** How long a goal banner stays. Longer on TV, where it is read from the couch and OK acts on it. */
internal fun goalBannerDurationMs(isTv: Boolean): Long = if (isTv) 15_000L else 8_000L

/**
 * A goal banner takes OK only after this long, so a press meant for the player just as the banner
 * appears keeps its usual meaning and doesn't switch channel.
 */
internal const val GOAL_BANNER_OK_DELAY_MS = 1_000L

internal fun Key.isOkKey(): Boolean = this == Key.DirectionCenter || this == Key.Enter || this == Key.NumPadEnter

/**
 * How far one seek press jumps. Holding the key speeds up: 10 seconds per step at first,
 * 30 after about a second of holding, a minute after about three seconds.
 */
internal fun remoteSeekStepMs(repeatCount: Int): Long = when {
    repeatCount >= 30 -> 60_000L
    repeatCount >= 10 -> 30_000L
    else -> 10_000L
}

/** Which controls button gets the focus when the controls show on TV. */
internal enum class HudFocusTarget { PLAY_PAUSE, MATCH_STATS, CHANNEL_DRAWER, SCHEDULE, BACKUP, MORE, BREAK }

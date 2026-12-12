package com.example.ui.player

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What each remote key does in the player, in every state that changes the answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerRemoteKeysTest {

    private fun state(
        live: Boolean = true,
        controls: Boolean = false,
        drawer: Boolean = false,
        digits: Boolean = false,
        rtl: Boolean = true
    ) = PlayerKeyState(live, controls, drawer, digits, rtl)

    @Test
    fun liveWithControlsHidden_arrowsActOnTheVideo() {
        val s = state()
        assertEquals(PlayerRemoteAction.ZAP_NEXT, resolvePlayerKey(Key.DirectionUp, s))
        assertEquals(PlayerRemoteAction.ZAP_PREVIOUS, resolvePlayerKey(Key.DirectionDown, s))
        // Hebrew: the channel drawer sits on the left, so left opens it and right shows the controls.
        assertEquals(PlayerRemoteAction.OPEN_CHANNEL_DRAWER, resolvePlayerKey(Key.DirectionLeft, s))
        assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.DirectionRight, s))
        assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.DirectionCenter, s))
        assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.Enter, s))
    }

    @Test
    fun leftToRightLayout_drawerKeyFlips() {
        val s = state(rtl = false)
        assertEquals(PlayerRemoteAction.OPEN_CHANNEL_DRAWER, resolvePlayerKey(Key.DirectionRight, s))
        assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.DirectionLeft, s))
    }

    @Test
    fun filmWithControlsHidden_leftRightSeekOnATimelineThatRunsLeftToRight() {
        for (rtl in listOf(true, false)) {
            val s = state(live = false, rtl = rtl)
            assertEquals(PlayerRemoteAction.SEEK_BACK, resolvePlayerKey(Key.DirectionLeft, s))
            assertEquals(PlayerRemoteAction.SEEK_FORWARD, resolvePlayerKey(Key.DirectionRight, s))
            assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.DirectionUp, s))
            assertEquals(PlayerRemoteAction.SHOW_CONTROLS, resolvePlayerKey(Key.DirectionDown, s))
        }
    }

    @Test
    fun controlsOnScreen_arrowsAndOkBelongToTheFocusedButton() {
        val s = state(controls = true)
        listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter)
            .forEach { assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(it, s)) }
        // Channel keys still zap.
        assertEquals(PlayerRemoteAction.ZAP_NEXT, resolvePlayerKey(Key.ChannelUp, s))
        assertEquals(PlayerRemoteAction.ZAP_PREVIOUS, resolvePlayerKey(Key.ChannelDown, s))
    }

    @Test
    fun drawerOpen_onlyMediaAndChannelKeysAreTaken() {
        val s = state(drawer = true)
        listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter, Key.Guide)
            .forEach { assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(it, s)) }
        assertEquals(PlayerRemoteAction.ZAP_NEXT, resolvePlayerKey(Key.ChannelUp, s))
        assertEquals(PlayerRemoteAction.TOGGLE_PLAY, resolvePlayerKey(Key.MediaPlayPause, s))
    }

    @Test
    fun okConfirmsTypedChannelNumber_evenWithControlsOnScreen() {
        assertEquals(PlayerRemoteAction.CONFIRM_DIGITS, resolvePlayerKey(Key.DirectionCenter, state(digits = true)))
        assertEquals(PlayerRemoteAction.CONFIRM_DIGITS, resolvePlayerKey(Key.Enter, state(digits = true, controls = true)))
        assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(Key.DirectionCenter, state(digits = true, drawer = true)))
    }

    @Test
    fun mediaKeys() {
        val live = state()
        val film = state(live = false)
        assertEquals(PlayerRemoteAction.PLAY, resolvePlayerKey(Key.MediaPlay, live))
        assertEquals(PlayerRemoteAction.PAUSE, resolvePlayerKey(Key.MediaPause, film))
        assertEquals(PlayerRemoteAction.SEEK_FORWARD, resolvePlayerKey(Key.MediaFastForward, film))
        assertEquals(PlayerRemoteAction.SEEK_BACK, resolvePlayerKey(Key.MediaRewind, film))
        assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(Key.MediaFastForward, live))
        assertEquals(PlayerRemoteAction.ZAP_NEXT, resolvePlayerKey(Key.MediaNext, live))
        assertEquals(PlayerRemoteAction.ZAP_PREVIOUS, resolvePlayerKey(Key.MediaPrevious, live))
        assertEquals(PlayerRemoteAction.OPEN_CHANNEL_DRAWER, resolvePlayerKey(Key.Guide, live))
        assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(Key.ChannelUp, film))
    }

    @Test
    fun otherKeysAreLeftAlone() {
        assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(Key.Back, state()))
        assertEquals(PlayerRemoteAction.PASS, resolvePlayerKey(Key.VolumeUp, state()))
    }

    @Test
    fun holdingSeekSpeedsUp() {
        assertEquals(10_000L, remoteSeekStepMs(0))
        assertEquals(10_000L, remoteSeekStepMs(9))
        assertEquals(30_000L, remoteSeekStepMs(10))
        assertEquals(60_000L, remoteSeekStepMs(30))
    }
}

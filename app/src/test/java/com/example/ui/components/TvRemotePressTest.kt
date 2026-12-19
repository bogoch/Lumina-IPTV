package com.example.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** OK/Enter on the TV remote: one click per press, hold = long click, no stray clicks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TvRemotePressTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun key(action: Int, repeat: Int = 0) =
        KeyEvent(AndroidKeyEvent(0L, 0L, action, AndroidKeyEvent.KEYCODE_DPAD_CENTER, repeat))

    private var clicks = 0
    private var longClicks = 0
    private val onClick: () -> Unit = { clicks++ }
    private val onLong: () -> Unit = { longClicks++ }

    @Test
    fun shortPressClicksOnceOnRelease() {
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, onLong)
        assertEquals(0, clicks)
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, onLong)
        assertEquals(1, clicks)
        assertEquals(0, longClicks)
    }

    @Test
    fun isDownWhileHeldForPressFeedback() {
        val s = DpadPressState()
        assertEquals(false, s.isDown)
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, onLong)
        assertEquals(true, s.isDown)
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, onLong)
        assertEquals(false, s.isDown)
    }

    @Test
    fun longPressReleasesTheDipWhenItFires() {
        // The long press may open a dialog that takes focus, so the dip must not wait for KeyUp.
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, onLong)
        s.handle(key(AndroidKeyEvent.ACTION_DOWN, repeat = 1), onClick, onLong)
        assertEquals(1, longClicks)
        assertEquals(false, s.isDown)
    }

    @Test
    fun resetClearsAHeldPress() {
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, onLong)
        s.reset()
        assertEquals(false, s.isDown)
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, onLong)
        assertEquals(0, clicks)
    }

    @Test
    fun holdingLongClicksOnceAndSkipsClick() {
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, onLong)
        s.handle(key(AndroidKeyEvent.ACTION_DOWN, repeat = 1), onClick, onLong)
        s.handle(key(AndroidKeyEvent.ACTION_DOWN, repeat = 2), onClick, onLong)
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, onLong)
        assertEquals(0, clicks)
        assertEquals(1, longClicks)
    }

    @Test
    fun holdingWithoutLongClickStillClicks() {
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_DOWN), onClick, null)
        s.handle(key(AndroidKeyEvent.ACTION_DOWN, repeat = 1), onClick, null)
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, null)
        assertEquals(1, clicks)
    }

    @Test
    fun releaseWithoutPressDoesNothing() {
        // The press started on another screen (e.g. the item that opened this one).
        val s = DpadPressState()
        s.handle(key(AndroidKeyEvent.ACTION_UP), onClick, onLong)
        assertEquals(0, clicks)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun remoteOkOnFocusedItemClicksExactlyOnce() {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides true) {
                Box(
                    Modifier
                        .size(100.dp)
                        .testTag("item")
                        .luminaInteractive(onClick = { clicks++ })
                )
            }
        }
        val node = composeRule.onNodeWithTag("item")
        node.requestFocus()
        node.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertEquals(1, clicks)
        node.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertEquals(2, clicks)
    }
}

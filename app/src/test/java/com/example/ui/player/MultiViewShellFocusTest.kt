package com.example.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.FocusReturn
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.rememberShellFocus
import com.example.ui.theme.LuminaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The remote's focus while the split screen is open over the main screens. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class MultiViewShellFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    // No stream links: nothing is played.
    private val channels = List(2) { i -> CachedChannelEntity("c$i", "p1", "$i", i + 1, "ערוץ $i", "חדשות", "", "", "e$i") }
    private var open by mutableStateOf(false)

    @Test
    fun remoteStartsInTheSplitScreenAndNeverReachesTheShell() {
        composeRule.setContent {
            LuminaTheme {
                val focusReturn = remember { FocusReturn() }
                CompositionLocalProvider(LocalIsTvMode provides true) {
                    Box(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxSize().then(rememberShellFocus(true, open, focusReturn))) {
                            repeat(4) { i ->
                                Box(Modifier.size(100.dp).testTag("behind_$i").clickable { }) { Text("$i") }
                            }
                        }
                        if (open) {
                            MultiViewPlayerScreen(
                                channels = channels, allChannels = channels, onReplaceChannel = { _, _ -> },
                                onPromoteToFullscreen = {}, onClose = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("behind_1").requestFocus()
        open = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("multiview_pane_0").assertIsFocused()

        listOf(
            Key.DirectionDown, Key.DirectionLeft, Key.DirectionLeft, Key.DirectionRight, Key.DirectionRight,
            Key.DirectionUp, Key.DirectionUp, Key.DirectionLeft, Key.DirectionRight, Key.DirectionDown, Key.DirectionDown
        ).forEach { key ->
            composeRule.onRoot().performKeyInput { pressKey(key) }
            composeRule.waitForIdle()
            val tags = composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().map { it.config.toString() }
            assertTrue("focus lost or behind the split screen after $key: $tags", tags.isNotEmpty() && tags.none { "behind_" in it })
        }
    }
}

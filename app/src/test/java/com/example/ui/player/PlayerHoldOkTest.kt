package com.example.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.cloud.MediaContentType
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** OK on the TV remote while watching live, in the real player screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class PlayerHoldOkTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val channels = listOf("a", "b").mapIndexed { i, id ->
        CachedChannelEntity(id, "p", id, i + 1, "ערוץ $id", "כללי", "", "", "")
    }
    private var playing by mutableStateOf(channels[0])
    private var previous by mutableStateOf<CachedChannelEntity?>(null)
    private var switches = 0

    private fun openPlayer() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(
                    LocalIsTvMode provides true,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    LuminaPlayerScreen(
                        request = PlaybackRequest("p", playing.streamId, MediaContentType.LIVE, playing.name, "", "", ""),
                        contextChannels = channels, allLiveChannels = channels, favoriteKeys = emptySet(),
                        aspectRatioMode = AspectRatioMode.FIT, isFavorite = false,
                        nowNext = EpgNowNext(null, null), findNowNext = { EpgNowNext(null, null) },
                        onChangeAspectRatio = {}, onToggleFavorite = {}, onSelectChannel = { _, _ -> }, onZapChannel = {},
                        onPlayNextEpisode = {}, onOpenMultiView = {},
                        previousChannel = previous,
                        onSwitchPreviousChannel = {
                            switches++
                            val back = previous!!
                            previous = playing
                            playing = back
                        },
                        onSaveProgress = { _, _, _ -> }, onClose = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    private fun pressOk(holdMs: Long) {
        composeRule.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(holdMs)
            keyUp(Key.DirectionCenter)
        }
        composeRule.mainClock.advanceTimeBy(300)
    }

    @Test
    fun shortPress_opensTheControlsOnPlayPause() {
        previous = channels[1]
        openPlayer()
        pressOk(holdMs = 80)
        assertEquals(0, switches)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsFocused()
    }

    @Test
    fun hold_switchesOnceAndTheReleaseLeavesTheControlsAlone() {
        previous = channels[1]
        openPlayer()
        pressOk(holdMs = 2_000)
        assertEquals(1, switches)
        assertEquals("b", playing.streamId)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsNotFocused()
        // And back again.
        pressOk(holdMs = 2_000)
        assertEquals(2, switches)
        assertEquals("a", playing.streamId)
    }

    @Test
    fun holdWithNoPreviousChannel_saysSo() {
        openPlayer()
        pressOk(holdMs = 1_000)
        assertEquals(0, switches)
        composeRule.onNodeWithText("אין עדיין ערוץ קודם לחזור אליו").assertExists()
    }
}

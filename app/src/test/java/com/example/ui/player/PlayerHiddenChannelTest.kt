package com.example.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.cloud.MediaContentType
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.PlaybackRequest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A channel hidden from the lists plays (from a reminder or the phone), in the real player screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class PlayerHiddenChannelTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun channel(id: String, number: Int) = CachedChannelEntity(id, "p", id, number, "ערוץ $id", "כללי", "", "", "")
    private val shown = listOf(channel("a", 1), channel("b", 2))
    private val hidden = channel("h", 3)

    @Test
    fun itsScheduleOpensAndStaysOpen() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalIsTvMode provides true, LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LuminaPlayerScreen(
                        request = PlaybackRequest("p", hidden.streamId, MediaContentType.LIVE, hidden.name, "", "", ""),
                        contextChannels = shown, allLiveChannels = shown, hiddenChannels = listOf(hidden),
                        favoriteKeys = emptySet(), aspectRatioMode = AspectRatioMode.FIT, isFavorite = false,
                        findNowNext = { EpgNowNext(null, null) }, onChangeAspectRatio = {}, onToggleFavorite = {},
                        onSelectChannel = { _, _ -> }, onZapChannel = {}, onPlayNextEpisode = {}, onOpenMultiView = {},
                        onSaveProgress = { _, _, _ -> }, onClose = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithTag("player_epg_schedule_card").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag("channel_schedule_dialog").assertExists()
    }
}

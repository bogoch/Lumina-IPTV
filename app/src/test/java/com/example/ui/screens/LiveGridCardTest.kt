package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.example.data.cloud.PlaylistProfile
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.viewmodel.EpgNowNext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** TV grid: the card is the only focus target. The phone card keeps its own buttons. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class LiveGridCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var played = 0
    private var menus = 0

    private fun show(isTv: Boolean) {
        val channel = CachedChannelEntity(
            "c1", "p1", "1", 1, "כאן 11", "ישראלי", "", "http://s/1", "e1",
            tvArchive = true, tvArchiveDurationDays = 7
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides isTv) {
                LiveTvScreen(
                    activePlaylist = PlaylistProfile(id = "p1", name = "ספק"),
                    channels = listOf(channel), categories = listOf("ישראלי"), favoriteKeys = emptySet(),
                    epgMap = emptyMap(), isGridModePref = true, findNowNext = { EpgNowNext(null, null) },
                    onAddProvider = {}, onRefreshEpg = {}, onToggleGridMode = {}, onOpenMultiView = {},
                    onOpenCategoryManager = {}, onPlayChannel = { _, _ -> played++ }, onPlayCatchup = { _, _ -> },
                    onOpenArchive = {}, onToggleFavorite = {}, onOpenChannelQuickActions = { menus++ }
                )
            }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun tvCardHasNoInnerButtonsAndTheRemoteWorksOnIt() {
        show(isTv = true)
        composeRule.onAllNodesWithTag("grid_schedule_button_1", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithTag("grid_archive_button_1", useUnmergedTree = true).assertCountEquals(0)

        val card = composeRule.onNodeWithTag("grid_card_1")
        card.requestFocus()
        card.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertEquals(1, played)
        card.performKeyInput { pressKey(Key.Menu) }
        composeRule.waitForIdle()
        assertEquals(1, menus)
    }

    @Test
    fun phoneCardKeepsItsButtons() {
        show(isTv = false)
        composeRule.onAllNodesWithTag("grid_schedule_button_1", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("grid_archive_button_1", useUnmergedTree = true).assertCountEquals(1)
    }
}

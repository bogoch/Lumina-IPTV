package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.KeptTabBox
import com.example.ui.LuminaTab
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.formatTimeHm
import com.example.ui.theme.LuminaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The guide as it was left on the Live tab, opened again hours later. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class KeptGuideTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val hour = 3_600_000L
    private val opened = 1_770_000_000_000L
    private var clockMs = opened
    private var tab by mutableStateOf(LuminaTab.LIVE)
    private var channels by mutableStateOf(List(100) { i -> CachedChannelEntity("u$i", "p", "$i", i + 1, "ערוץ $i", "כללי", "", "", "") })

    // Every second channel is live, in one hour programmes.
    private val guide = (0 until 100 step 2).associate { i ->
        "$i" to List(12) { h ->
            CachedEpgEntity(
                playlistId = "p", channelEpgId = "$i", title = "שידור חי $i-$h", description = "",
                startTimeMs = opened - 30 * 60_000L + h * hour, endTimeMs = opened + 30 * 60_000L + h * hour
            )
        }
    }

    @Test
    fun theFilterAndThePlaceStay_theTimeMovesOn_andAHiddenChannelIsOut() {
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalIsTvMode provides true) {
                    KeptTabBox(tab, "p") {
                        if (tab == LuminaTab.LIVE) {
                            EpgGridView(
                                channels = channels, epgMap = guide, onPlayChannel = {}, onPlayCatchup = { _, _ -> },
                                onOpenArchive = {}, horizontalPadding = 0.dp, isTv = true, clock = { clockMs }
                            )
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("epg_filter_live_broadcasts").performSemanticsAction(SemanticsActions.OnClick)
        waitForCell("0")
        composeRule.waitUntilDoesNotExist(hasTestTag("epg_channel_cell_1"), 5_000)
        rows().performScrollToIndex(20)
        composeRule.onNodeWithTag("epg_channel_cell_40").assertIsDisplayed()

        tab = LuminaTab.HOME
        composeRule.waitForIdle()
        clockMs += 5 * hour
        channels = channels.drop(2)
        tab = LuminaTab.LIVE

        // Row 20 of the live ones, now without channel 0 (hidden, with its neighbour).
        waitForCell("42")
        composeRule.onNodeWithTag("epg_channel_cell_42").assertIsDisplayed()
        composeRule.onNodeWithTag("epg_channel_cell_43").assertDoesNotExist()
        composeRule.onNode(androidx.compose.ui.test.hasText("שידור חי 42-5", substring = true)).assertIsDisplayed()
        composeRule.onNode(androidx.compose.ui.test.hasText("עכשיו (${formatTimeHm(clockMs)})")).assertExists()
        rows().performScrollToIndex(0)
        composeRule.onNodeWithTag("epg_channel_cell_2").assertIsDisplayed()
        composeRule.onNodeWithTag("epg_channel_cell_0").assertDoesNotExist()
    }

    private fun waitForCell(id: String) = composeRule.waitUntilAtLeastOneExists(hasTestTag("epg_channel_cell_$id"), 5_000)

    private fun rows() = composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasTestTag(firstCell())))

    /** Any channel cell on screen: tells the rows from the pill bars, which scroll too. */
    private fun firstCell(): String = (0 until 100).map { "epg_channel_cell_$it" }
        .first { composeRule.onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty() }
}

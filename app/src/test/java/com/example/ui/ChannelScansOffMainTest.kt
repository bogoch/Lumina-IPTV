package com.example.ui

import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.player.MultiViewChannelPickerDialog
import com.example.ui.player.filterChannelsForPicker
import com.example.ui.screens.EpgGridView
import com.example.ui.theme.LuminaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The split-screen channel picker and the guide's live filter go over every channel in the background. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class ChannelScansOffMainTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Notices when somebody goes over the whole list, and on which thread. */
    private class WatchedList(private val items: List<CachedChannelEntity>) : AbstractList<CachedChannelEntity>() {
        @Volatile var scannedOnMain = false
        @Volatile var scans = 0
        override val size get() = items.size
        override fun get(index: Int) = items[index]
        override fun iterator(): Iterator<CachedChannelEntity> {
            scans++
            if (Looper.myLooper() == Looper.getMainLooper()) scannedOnMain = true
            return items.iterator()
        }
        override fun equals(other: Any?) = this === other
        override fun hashCode() = System.identityHashCode(this)
    }

    private val channels = WatchedList(
        List(300) { i -> CachedChannelEntity("u$i", "p", "$i", i + 1, "ערוץ $i", "כללי", "", "", "") }
    )

    private fun waitFor(text: String) = composeRule.waitUntil(10_000) {
        composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun splitScreenPicker_typing() {
        composeRule.setContent {
            LuminaTheme { MultiViewChannelPickerDialog("בחר", channels, "0", onSelect = {}, onDismiss = {}) }
        }
        composeRule.onNodeWithTag("multiview_picker_search").performTextInput("ערוץ 27")
        // The earlier list stays until the answer is ready: never an empty one.
        assertTrue(composeRule.onAllNodes(hasText("כללי")).fetchSemanticsNodes().isNotEmpty())
        waitFor("ערוץ 270")
        assertTrue(channels.scans > 0)
        assertFalse(channels.scannedOnMain)
    }

    @Test
    fun pickerFilter() {
        assertEquals(300, filterChannelsForPicker(channels, " ").size)
        assertEquals(listOf("ערוץ 299"), filterChannelsForPicker(channels, "299").map { it.name })
    }

    @Test
    fun guideLiveFilter() {
        val now = System.currentTimeMillis()
        val guide = listOf("5", "7").associateWith { id ->
            listOf(CachedEpgEntity(playlistId = "p", channelEpgId = id, title = "שידור חי", description = "", startTimeMs = now - 60_000, endTimeMs = now + 3_600_000))
        }
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalIsTvMode provides true) {
                    EpgGridView(
                        channels = channels, epgMap = guide, onPlayChannel = {}, onPlayCatchup = { _, _ -> },
                        onOpenArchive = {}, horizontalPadding = 0.dp, isTv = true
                    )
                }
            }
        }
        waitFor("שידורים ישירים · 2")
        composeRule.onNodeWithTag("epg_filter_live_broadcasts").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNode(hasTestTag("epg_channel_cell_5")).assertExists()
        composeRule.onNode(hasTestTag("epg_channel_cell_6")).assertDoesNotExist()
        composeRule.onNode(hasTestTag("epg_channel_cell_7")).assertExists()
        assertFalse(channels.scannedOnMain)
    }
}

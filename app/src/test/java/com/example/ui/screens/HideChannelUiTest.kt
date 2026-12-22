package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.focusable
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.local.CachedChannelEntity
import com.example.data.local.HiddenChannel
import com.example.ui.components.FocusAfterHide
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.neighbourId
import com.example.ui.components.rememberFocusAfterHide
import com.example.ui.providers.HiddenChannelsDialog
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.favoriteCompositeKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class HideChannelUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** A remote, not a finger: buttons take the focus only then. */
    @Before
    fun remoteMode() = InstrumentationRegistry.getInstrumentation().setInTouchMode(false)

    private val channel = CachedChannelEntity("p1-1", "p1", "1", 1, "כאן 11", "ישראלי", "", "http://s/1", "")

    private fun showMenu(favorite: Boolean, onHide: () -> Unit) = composeRule.setContent {
        ChannelQuickActionsDialog(
            channel = channel, nowNext = EpgNowNext(null, null), isFavorite = favorite, canMultiView = true,
            onWatchLive = {}, onToggleFavorite = {}, onOpenSchedule = {}, onOpenArchive = {}, onOpenMultiView = {},
            onHide = onHide, onDismiss = {}
        )
    }

    @Test
    fun aRegularChannelIsHiddenAtOnce() {
        var hidden = 0
        showMenu(favorite = false) { hidden++ }
        composeRule.onNodeWithTag("quick_action_hide").performScrollTo().performClick()
        assertEquals(1, hidden)
    }

    @Test
    fun aFavouriteIsHiddenOnlyAfterASecondPress() {
        var hidden = 0
        showMenu(favorite = true) { hidden++ }
        composeRule.onNodeWithTag("quick_action_hide").performScrollTo().performClick()
        assertEquals(0, hidden)
        composeRule.onNodeWithText("זה ערוץ מועדף. להסתיר בכל זאת?", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("quick_action_hide").performClick()
        assertEquals(1, hidden)
    }

    @Test
    fun theNeighbourIsTheNextOneOrElseThePrevious() {
        val ids = listOf("a", "b", "b", "c")
        assertEquals("b", neighbourId(ids, "a") { it })
        assertEquals("c", neighbourId(ids, "b") { it })
        assertEquals("b", neighbourId(ids, "c") { it })
        assertNull(neighbourId(listOf("a"), "a") { it })
        assertNull(neighbourId(ids, "x") { it })
    }

    @Test
    fun onTvTheFocusMovesToTheNextRow() {
        var items by mutableStateOf(listOf("a", "b", "c"))
        var hiddenId by mutableStateOf<String?>(null)
        lateinit var focus: FocusAfterHide
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides true) {
                focus = rememberFocusAfterHide(items, hiddenId, { it })
                Column {
                    items.forEach { id ->
                        key(id) { Text(id, focus.modifierFor(id).testTag(id).size(40.dp).focusable()) }
                    }
                }
            }
        }
        composeRule.onNodeWithTag("b").requestFocus()
        composeRule.runOnIdle {
            focus.menuOpened(items, "b") { it }
            hiddenId = "b"
        }
        composeRule.waitForIdle() // the list without it comes a moment later
        composeRule.runOnIdle { items = listOf("a", "c") }
        // The lookup runs off the main thread, which the test clock does not wait for.
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("c") and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun hidingTheLastFavouriteOnTvSaysSoAndFocusesTheButton() {
        val other = channel.copy(uid = "p1-2", streamId = "2", name = "קשת 12")
        var shown by mutableStateOf(listOf(channel, other))
        var hidden by mutableStateOf(emptyList<CachedChannelEntity>())
        var hiddenId by mutableStateOf<String?>(null)
        var listOpened = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides true) {
                LiveTvScreen(
                    activePlaylist = PlaylistProfile(id = "p1", name = "ספק"), channels = shown, categories = listOf("ישראלי"),
                    favoriteKeys = setOf(favoriteCompositeKey(MediaContentType.LIVE, "1")), epgMap = emptyMap(), isGridModePref = false,
                    findNowNext = { EpgNowNext(null, null) }, onAddProvider = {}, onRefreshEpg = {}, onToggleGridMode = {},
                    onOpenMultiView = {}, onOpenCategoryManager = {}, onPlayChannel = { _, _ -> }, onPlayCatchup = { _, _ -> },
                    onOpenArchive = {}, onToggleFavorite = {},
                    onOpenChannelQuickActions = { hiddenId = it.streamId; hidden = listOf(it); shown = shown - it },
                    hiddenChannelId = hiddenId, hiddenChannels = hidden, onOpenHiddenChannels = { listOpened++ }
                )
            }
        }
        composeRule.onNodeWithText("מועדפים").performClick()
        // The "menu" hides at once.
        composeRule.onNodeWithText("כאן 11").performTouchInput { longClick() }
        composeRule.onNodeWithText("כל הערוצים המועדפים מוסתרים").assertExists()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("ערוצים מוסתרים") and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ערוצים מוסתרים").performClick()
        assertEquals(1, listOpened)
    }

    @Test
    fun aHiddenChannelCanBeBroughtBackAloneOrWithAll() {
        val restored = mutableListOf<String>()
        composeRule.setContent {
            HiddenChannelsDialog(
                channels = listOf(HiddenChannel("1", "כאן 11"), HiddenChannel("2", "קשת 12")),
                onRestore = { restored += it }, onRestoreAll = { restored += "all" }, onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("hidden_channel_2").performClick()
        composeRule.onNodeWithTag("hidden_channels_restore_all").performClick()
        assertEquals(listOf("2", "all"), restored)
    }
}

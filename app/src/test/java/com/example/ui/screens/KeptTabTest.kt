package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.example.data.cloud.PlaylistProfile
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.ui.KeptTabBox
import com.example.ui.LuminaTab
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Leaving Live, Movies or Series for another tab and coming back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class KeptTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var tab by mutableStateOf(LuminaTab.LIVE)
    private var provider by mutableStateOf("p1")
    private var categories by mutableStateOf(listOf("א", "ב"))
    private var restoreToken by mutableIntStateOf(0)

    private val channels = List(60) { i ->
        CachedChannelEntity("c$i", "p1", "$i", i + 1, "ערוץ $i", if (i % 2 == 0) "א" else "ב", "", "", "")
    }
    private val movies = List(4) { i ->
        CachedVodEntity("m$i", "p1", "$i", "סרט $i", if (i % 2 == 0) "א" else "ב", "", "", "mp4", "$i", i.toLong())
    }
    private val series = List(4) { i ->
        CachedSeriesEntity("s$i", "p1", "$i", "סדרה $i", if (i % 2 == 0) "א" else "ב", "", "", "", "", "$i", "", "")
    }

    private fun start(isTv: Boolean = false) {
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalIsTvMode provides isTv) {
                    KeptTabBox(tab, provider) { when (tab) {
                        LuminaTab.LIVE -> LiveTvScreen(
                            activePlaylist = PlaylistProfile(id = provider), channels = channels, categories = categories,
                            favoriteKeys = emptySet(), epgMap = emptyMap(), isGridModePref = false,
                            findNowNext = { EpgNowNext(null, null) }, onAddProvider = {}, onRefreshEpg = {},
                            onToggleGridMode = {}, onOpenMultiView = {}, onOpenCategoryManager = {},
                            onPlayChannel = { _, _ -> }, onPlayCatchup = { _, _ -> }, onOpenArchive = {},
                            onToggleFavorite = {}, restoreFocusChannelId = "50", restoreFocusToken = restoreToken
                        )
                        LuminaTab.MOVIES -> MoviesScreen(
                            PlaylistProfile(id = provider), movies, categories, emptySet(),
                            onAddProvider = {}, onOpenCategoryManager = {}, onOpenMovie = {}
                        )
                        LuminaTab.SERIES -> SeriesScreen(
                            PlaylistProfile(id = provider), series, categories, emptySet(),
                            onAddProvider = {}, onOpenCategoryManager = {}, onOpenSeries = {}
                        )
                        else -> Unit
                    } }
                }
            }
        }
    }

    private fun leaveAndReturn(change: () -> Unit = {}) {
        val here = tab
        tab = LuminaTab.HOME
        composeRule.waitForIdle()
        change()
        composeRule.waitForIdle()
        tab = here
        composeRule.waitForIdle()
    }

    private fun click(text: String) {
        composeRule.onNode(hasTextExactly(text) and hasClickAction()).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun live_keepsCategoryAndScroll() {
        start()
        click("ב")
        val list = composeRule.onAllNodes(hasScrollToIndexAction())
        list[list.fetchSemanticsNodes().lastIndex].performScrollToIndex(20)
        leaveAndReturn()
        composeRule.onNodeWithText("30 ערוצים", substring = true).assertExists()
        composeRule.onNodeWithText("ערוץ 41").assertIsDisplayed()
    }

    @Test
    fun live_keepsTheGuideView() {
        start()
        composeRule.onNodeWithTag("live_mode_epg").performClick()
        composeRule.onNodeWithText("ערוץ 0").assertExists()
        leaveAndReturn()
        composeRule.onNodeWithTag("epg_filter_live_broadcasts").assertExists()
    }

    @Test
    fun movies_keepsCategoryAndSort() {
        tab = LuminaTab.MOVIES
        start()
        click("ב")
        composeRule.onNodeWithTag("movies_filter_unwatched").performClick()
        leaveAndReturn()
        composeRule.onNodeWithText("2 סרטים", substring = true).assertExists()
    }

    @Test
    fun series_keepsCategory() {
        tab = LuminaTab.SERIES
        start()
        click("ב")
        leaveAndReturn()
        composeRule.onNodeWithText("2 סדרות", substring = true).assertExists()
    }

    @Test
    fun anotherProvider_startsClean_andTheFirstOneIsRemembered() {
        start()
        click("ב")
        leaveAndReturn { provider = "p2" }
        composeRule.onNodeWithText("60 ערוצים", substring = true).assertExists()
        leaveAndReturn { provider = "p1" }
        composeRule.onNodeWithText("30 ערוצים", substring = true).assertExists()
    }

    @Test
    fun categoryThatIsGone_showsEverything() {
        start()
        click("ב")
        leaveAndReturn { categories = listOf("א") }
        composeRule.onNodeWithText("60 ערוצים", substring = true).assertExists()
    }

    @Test
    fun tv_playerClosedOnAnotherTab_doesNotMoveTheFocusOnReturn() {
        start(isTv = true)
        leaveAndReturn { restoreToken++ }
        composeRule.onNode(isFocused()).assertDoesNotExist()
    }
}

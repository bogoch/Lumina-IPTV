package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class RecentSearchesUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var query by mutableStateOf("")
    private var recent by mutableStateOf(listOf("The Bear", "ספורט"))
    private val remembered = mutableListOf<String>()
    private val channel = CachedChannelEntity("c1", "p1", "1", 1, "ספורט 5", "ספורט", "", "http://s/1", "e1")

    private fun setSearch(isTv: Boolean) {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(!isTv)
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalIsTvMode provides isTv) {
                    SearchScreen(
                        query = query, channelResults = if (query == "ספורט") listOf(channel) else emptyList(),
                        vodResults = emptyList(), seriesResults = emptyList(), favoriteKeys = emptySet(),
                        findNowNext = { EpgNowNext(null, null) }, onQueryChange = { query = it }, onPlayChannel = {},
                        onToggleChannelFavorite = {}, onOpenMovie = {}, onOpenSeries = {},
                        recentSearches = recent, onResultOpened = { remembered += it }, onClearRecentSearches = { recent = emptyList() }
                    )
                }
            }
        }
    }

    @Test
    fun aChipSearches_andOnlyOpeningAResultIsRemembered() {
        setSearch(isTv = false)
        composeRule.onNodeWithTag("recent_search_ספורט").performClick()
        assertEquals("ספורט", query)
        composeRule.onNodeWithTag("recent_search_ספורט").assertDoesNotExist()
        assertEquals(emptyList<String>(), remembered)
        composeRule.onNodeWithText("ספורט 5", substring = true).performClick()
        assertEquals(listOf("ספורט"), remembered)
    }

    @Test
    fun tv_downFromTheFieldReachesTheChips_andOkMovesToTheResults() {
        setSearch(isTv = true)
        composeRule.onNodeWithTag("global_search_input").requestFocus()
        composeRule.onNodeWithTag("global_search_input").performKeyInput { pressKey(Key.DirectionDown) }
        // "Clear all" and the chips are both below the field: one more press at most.
        if (runCatching { composeRule.onNodeWithText("נקה הכל").assertIsFocused() }.isSuccess) {
            composeRule.onNodeWithText("נקה הכל").performKeyInput { pressKey(Key.DirectionDown) }
        }
        val chips = listOf("The Bear", "ספורט").filter {
            runCatching { composeRule.onNodeWithTag("recent_search_$it").assertIsFocused() }.isSuccess
        }
        assertEquals(1, chips.size)

        composeRule.onNodeWithTag("recent_search_ספורט").requestFocus()
        composeRule.onNodeWithTag("recent_search_ספורט").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertEquals("ספורט", query)
        composeRule.onNode(isFocused()).assert(hasText("ספורט 5", substring = true) or hasAnyDescendant(hasText("ספורט 5", substring = true)))
    }

    @Test
    fun clearAllLeavesTheFocusInTheField() {
        setSearch(isTv = true)
        composeRule.onNodeWithText("נקה הכל").performClick()
        composeRule.onNodeWithText("חיפושים אחרונים").assertDoesNotExist()
        composeRule.onNodeWithTag("global_search_input").assertIsFocused()
    }
}

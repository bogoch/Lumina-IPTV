package com.example.ui.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.favoriteCompositeKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class QuickZapDrawerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val all = List(2_000) { i ->
        CachedChannelEntity("u$i", "p", "$i", i + 1, "ערוץ מספר $i", if (i < 100) "ספורט" else "כללי", "", "", "")
    }
    private val sport = all.take(100)
    private val favorites = setOf("5", "1500").map { favoriteCompositeKey(MediaContentType.LIVE, it) }.toSet()

    private fun build(
        chosen: QuickZapFilter? = null, remembered: QuickZapFilter? = null,
        context: List<CachedChannelEntity> = sport, favs: Set<String> = favorites, query: String = ""
    ) = QuickZapList.build(chosen, remembered, context, all, favs, listOf("1500", "5"), query, "1500")

    @Test
    fun defaultFilterIsTheCategoryOrElseAll() {
        assertEquals(QuickZapFilter.CONTEXT, build().filter)
        assertEquals(QuickZapFilter.ALL, build(context = all).filter)
        assertEquals(QuickZapFilter.ALL, build(context = emptyList()).filter)
    }

    @Test
    fun rememberedFilterHoldsWhileItHasSomethingToShow() {
        val fav = build(remembered = QuickZapFilter.FAVORITES)
        assertEquals(listOf("1500", "5"), fav.shown.map { it.streamId })
        assertEquals(0, fav.currentIndex)
        assertEquals(QuickZapFilter.CONTEXT, build(remembered = QuickZapFilter.FAVORITES, favs = emptySet()).filter)
        assertEquals(QuickZapFilter.ALL, build(remembered = QuickZapFilter.CONTEXT, context = all).filter)
        assertEquals(QuickZapFilter.ALL, build(remembered = QuickZapFilter.ALL).filter)
        assertEquals(null, QuickZapFilter.fromRaw(""))
    }

    @Test
    fun aFilterPressedNowHoldsEvenWhenEmpty() {
        val fav = build(chosen = QuickZapFilter.FAVORITES, remembered = QuickZapFilter.ALL, favs = emptySet())
        assertEquals(QuickZapFilter.FAVORITES, fav.filter)
        assertEquals(0, fav.shown.size)
    }

    @Test
    fun searchNarrowsTheShownListButNotTheZapList() {
        val found = build(chosen = QuickZapFilter.ALL, query = " 1500 ")
        assertEquals(listOf("1500"), found.shown.map { it.streamId })
        assertEquals(all.size, found.base.size)
    }

    private fun open(isTv: Boolean, remembered: String = "", onRemember: (String) -> Unit = {}, active: String = "50") {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTvMode provides isTv) {
                SmartQuickZapDrawer(
                    activeChannelId = active, contextChannels = sport, allChannels = all, favoriteKeys = favorites,
                    findNowNext = { EpgNowNext(null, null) }, onSelectChannel = { _, _ -> }, onClose = {},
                    rememberedFilter = remembered, onRememberFilter = onRemember
                )
            }
        }
    }

    private fun waitForText(text: String) = composeRule.waitUntil(10_000) {
        composeRule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun opensOnThePlayingChannelWithTheRemoteOnIt() {
        open(isTv = true)
        waitForText("ערוץ מספר 50")
        composeRule.waitForIdle()
        composeRule.onNode(isFocused()).assert(hasText("ערוץ מספר 50", substring = true))
        composeRule.onNode(isFocused()).assertIsDisplayed()
    }

    @Test
    fun neverSaysNoResultsBeforeTheListIsReady() {
        composeRule.mainClock.autoAdvance = false
        open(isTv = true)
        repeat(20) {
            composeRule.onNodeWithText("לא נמצאו", substring = true).assertDoesNotExist()
            composeRule.mainClock.advanceTimeByFrame()
        }
    }

    @Test
    fun pressingAFilterRemembersIt() {
        val remembered = mutableListOf<String>()
        open(isTv = true, onRemember = { remembered += it })
        composeRule.onNodeWithTag("quick_zap_filter_favorites").performClick()
        waitForText("ערוץ מספר 1500")
        assertEquals(listOf("FAVORITES"), remembered)
    }

    @Test
    fun opensOnTheRememberedFilterAndSearches() {
        open(isTv = false, remembered = "ALL", active = "1500")
        waitForText("זפזופ מהיר (2,000)")
        composeRule.onNodeWithTag("quick_zap_search_input").performTextInput("1999")
        waitForText("זפזופ מהיר (1)")
        composeRule.onNodeWithTag("quick_zap_search_input").performTextInput("99")
        waitForText("לא נמצאו")
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.cloud.PlaylistProfile
import com.example.data.iptv.SeriesDetails
import com.example.data.iptv.SeriesEpisode
import com.example.data.iptv.VodDetails
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.ui.components.FocusReturn
import com.example.ui.components.LocalFocusReturn
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.rememberShellFocus
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.DetailOverlayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The remote's focus while a movie or series page is open over the poster grid. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class DetailFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val movies = List(8) { i ->
        CachedVodEntity("m$i", "p1", "$i", "סרט $i", "חדשים", "", "http://s/m$i", "mp4", "", 100L - i)
    }
    private val series = CachedSeriesEntity("s1", "p1", "1", "סדרה", "דרמה", "", "", "", "", "", "", "")
    private val movieReady = DetailOverlayState.Movie(
        movies[2], VodDetails("2", "סרט 2", "", "", "", "", "", "", "", "", "", "")
    )

    private var overlay by mutableStateOf<DetailOverlayState>(DetailOverlayState.None)
    private var shown by mutableStateOf(movies)
    private var opened = 0
    private var retried = 0

    private fun setScreen(isTv: Boolean = true) {
        composeRule.setContent {
            LuminaTheme {
                val focusReturn = remember { FocusReturn() }
                CompositionLocalProvider(
                    LocalIsTvMode provides isTv,
                    LocalFocusReturn provides focusReturn,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    val covered = overlay != DetailOverlayState.None
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().then(rememberShellFocus(isTv, covered, focusReturn))) {
                            MoviesScreen(
                                PlaylistProfile(id = "p1"), shown, listOf("חדשים"), emptySet(),
                                onAddProvider = {}, onOpenCategoryManager = {}, onOpenMovie = { opened++ }
                            )
                        }
                        if (covered) {
                            DetailOverlayScreen(
                                state = overlay, watchHistory = emptyList(), favoriteKeys = emptySet(),
                                onBack = { overlay = DetailOverlayState.None }, onPlayMovie = { _, _ -> },
                                onPlayEpisode = { _, _, _ -> }, onToggleMovieFavorite = {}, onToggleSeriesFavorite = {},
                                onRetrySeries = { retried++; overlay = DetailOverlayState.Loading(it.name, it.uid) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun poster(i: Int) =
        composeRule.onNode(hasClickAction() and (hasText("סרט $i") or hasAnyDescendant(hasText("סרט $i"))))

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    private fun show(state: DetailOverlayState) {
        overlay = state
        composeRule.waitForIdle()
    }

    private fun openFromPoster() {
        setScreen()
        poster(2).requestFocus()
        show(DetailOverlayState.Loading("סרט 2", "m2"))
    }

    @Test
    fun whileLoading_okDoesNotReopenThePosterBehind() {
        openFromPoster()
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)
        assertEquals(0, opened)
    }

    @Test
    fun ready_focusesThePlayButton() {
        openFromPoster()
        show(movieReady)
        composeRule.onNodeWithTag("movie_detail_play_button").assertIsFocused()
    }

    @Test
    fun seriesReady_focusesThePlayButton() {
        openFromPoster()
        val ep = SeriesEpisode("e1", 1, 1, "פרק", "", "", "", "mp4", "http://s/e1")
        show(DetailOverlayState.Series(series, SeriesDetails("1", "סדרה", "", "", "", "", "", "", "", "", mapOf(1 to listOf(ep)))))
        composeRule.onNodeWithTag("series_detail_play_button").assertIsFocused()
    }

    @Test
    fun error_focusesTheBackButton() {
        openFromPoster()
        show(DetailOverlayState.Error("אין חיבור"))
        composeRule.onNode(hasClickAction() and hasText("חזרה")).assertIsFocused()
    }

    @Test
    fun aSeriesThatFailedToLoad_focusesTryAgain_everyTime() {
        openFromPoster()
        repeat(2) { round ->
            show(DetailOverlayState.Error("הספק לא עונה כרגע.", series))
            composeRule.onNode(hasClickAction() and hasText("נסה שוב")).assertIsFocused()
            press(Key.DirectionCenter)
            assertEquals(round + 1, retried)
        }
        show(DetailOverlayState.Error("הספק לא עונה כרגע.", series))
        press(Key.DirectionDown)
        composeRule.onNode(hasClickAction() and hasText("חזרה")).assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(DetailOverlayState.None, overlay)
    }

    @Test
    fun arrowsNeverReachTheScreenBehind() {
        openFromPoster()
        show(movieReady)
        val behind = SemanticsMatcher("poster behind") { node ->
            movies.any { m -> hasText(m.name).matches(node) } && hasClickAction().matches(node)
        }
        listOf(
            Key.DirectionUp, Key.DirectionUp, Key.DirectionRight, Key.DirectionLeft, Key.DirectionLeft, Key.DirectionLeft,
            Key.DirectionLeft, Key.DirectionLeft, Key.DirectionDown, Key.DirectionDown, Key.DirectionRight, Key.DirectionRight,
            Key.DirectionRight, Key.DirectionRight, Key.DirectionRight, Key.DirectionDown
        ).forEach { key ->
            press(key)
            val focused = composeRule.onAllNodes(isFocused()).fetchSemanticsNodes()
            assertTrue("focus lost or behind the page after $key", focused.isNotEmpty() && focused.none { behind.matches(it) })
        }
    }

    @Test
    fun back_returnsToTheSamePoster() {
        openFromPoster()
        show(movieReady)
        show(DetailOverlayState.None)
        poster(2).assertIsFocused()
    }

    @Test
    fun seriesWithoutEpisodes_keepsTheFocusOnThePage() {
        openFromPoster()
        show(DetailOverlayState.Series(series, SeriesDetails("1", "סדרה", "", "", "", "", "", "", "", "", emptyMap())))
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(0, opened)
        composeRule.onNode(isFocused()).assertExists()
    }

    @Test
    fun posterGone_backStillFocusesSomething() {
        openFromPoster()
        show(movieReady)
        shown = movies - movies[2]
        composeRule.waitForIdle()
        show(DetailOverlayState.None)
        composeRule.onNode(isFocused()).assertExists()
    }

    @Test
    fun phone_leavesTheFocusAlone() {
        setScreen(isTv = false)
        show(movieReady)
        composeRule.onNode(isFocused()).assertDoesNotExist()
    }
}

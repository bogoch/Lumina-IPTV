package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SyncProgress
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedVodEntity
import com.example.screenshots.SampleFootball
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.favoriteCompositeKey
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** TV home on a 960x540dp screen: the first rows must be visible without scrolling. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class HomeTvLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val pl = PlaylistProfile(id = "p1", name = "הספק שלי", active = true)
    private val channels = List(6) { i ->
        CachedChannelEntity("c$i", "p1", "$i", i + 1, "ערוץ $i", "ספורט", "", "http://s/$i", "e$i")
    }
    private val movies = List(4) { i ->
        CachedVodEntity("m$i", "p1", "$i", "סרט $i", "סרטים חדשים", "", "http://s/m$i", "mp4", "7.0", 0L)
    }
    private val history = listOf(
        WatchProgress(id = "w1", playlistId = "p1", itemKey = "0", contentType = "MOVIE", title = "סרט 0",
            // A subtitle, so the card doesn't fall back to the text "המשך צפייה" (same as the row title).
            subtitle = "חלק ראשון", positionMs = 1_000_000, durationMs = 6_000_000),
        WatchProgress(id = "w2", playlistId = "p1", itemKey = "2", contentType = "LIVE", title = "ערוץ 2")
    )
    private val favKeys = setOf(0, 1, 3).map { favoriteCompositeKey(MediaContentType.LIVE, "$it") }.toSet()

    private fun setHome(isTv: Boolean) {
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalIsTvMode provides isTv
                ) {
                    HomeScreen(
                        activePlaylist = pl, syncProgress = SyncProgress(), channels = channels, vodMovies = movies,
                        seriesList = emptyList(), favoriteKeys = favKeys, watchHistory = history, epgMap = emptyMap(),
                        findNowNext = { EpgNowNext(null, null) }, onAddProvider = {}, onPlayChannel = {},
                        onOpenMovie = {}, onOpenSeries = {}, onResumeProgress = {},
                        onToggleFavorite = { _, _, _, _, _, _ -> }, onNavigateToLive = {}, onNavigateToMovies = {},
                        onNavigateToSeries = {}, footballFixtures = SampleFootball.fixtures, scheduledRemindersCount = 2
                    )
                }
            }
        }
    }

    @Test
    fun tv_continueWatchingAndFavouritesOnFirstScreen() {
        setHome(isTv = true)
        composeRule.onNodeWithText("המשך צפייה").assertIsDisplayed()
        composeRule.onNodeWithText("ערוצים מועדפים").assertIsDisplayed()
    }

    @Test
    fun tv_footballAndRemindersSitInsideTheHero() {
        setHome(isTv = true)
        val hero = composeRule.onNodeWithTag("hero_play_button").getUnclippedBoundsInRoot()
        val football = composeRule.onNodeWithTag("home_football_banner").getUnclippedBoundsInRoot()
        val reminders = composeRule.onNodeWithTag("home_my_reminders_banner").getUnclippedBoundsInRoot()
        // Same band as the hero's play button, above "continue watching".
        val cw = composeRule.onNodeWithText("המשך צפייה").getUnclippedBoundsInRoot()
        assertTrue(football.bottom <= cw.top && reminders.bottom <= cw.top)
        assertTrue(reminders.bottom >= hero.top)
    }

    @Test
    fun phone_keepsBannersAsSeparateRows() {
        setHome(isTv = false)
        val play = composeRule.onNodeWithTag("hero_play_button").getUnclippedBoundsInRoot()
        val football = composeRule.onNodeWithTag("home_football_banner").getUnclippedBoundsInRoot()
        assertTrue(football.top >= play.bottom)
    }
}

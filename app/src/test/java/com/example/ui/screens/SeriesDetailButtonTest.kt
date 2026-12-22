package com.example.ui.screens

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SeriesDetails
import com.example.data.iptv.SeriesEpisode
import com.example.data.local.CachedSeriesEntity
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.DetailOverlayState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The main button of a series page follows what was watched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class SeriesDetailButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val played = mutableListOf<String>()

    private fun open(watchedIds: Set<String>, vararg history: WatchProgress) {
        val seasons = (1..3).associateWith { s ->
            (1..2).map { SeriesEpisode("s${s}e$it", it, s, "", "", "", "", "mp4", "http://new/s${s}e$it") }
        }
        composeRule.setContent {
            LuminaTheme {
                DetailOverlayScreen(
                    state = DetailOverlayState.Series(
                        CachedSeriesEntity("s", "p", "7", "סדרה", "", "", "", "", "", "", "", ""),
                        SeriesDetails("7", "סדרה", "", "", "", "", "", "", "", "", seasons)
                    ),
                    watchHistory = history.toList(), favoriteKeys = emptySet(), watchedEpisodeKeys = watchedIds,
                    onBack = {}, onPlayMovie = { _, _ -> },
                    onPlayEpisode = { _, ep, _ -> played += ep.streamUrl },
                    onPlayEpisodeFromStart = { _, ep, _ -> played += "start " + ep.streamUrl },
                    onToggleMovieFavorite = {}, onToggleSeriesFavorite = {}
                )
            }
        }
        composeRule.onNodeWithTag("series_detail_play_button", useUnmergedTree = false).performClick()
    }

    private fun seen(id: String, minutes: Int) = WatchProgress(
        playlistId = "p", itemKey = id, contentType = "EPISODE", streamUrl = "http://old/$id",
        positionMs = minutes * 60_000L, durationMs = 40 * 60_000L
    )

    @Test
    fun continuesTheEpisodeInProgressWithItsCurrentLink() {
        open(emptySet(), seen("s3e2", 10))
        composeRule.onNodeWithTag("series_detail_play_button").assertTextContains("המשך עונה 3 פרק 2")
        composeRule.onNodeWithTag("episode_watched_toggle_s3e1").assertExists() // its season is the one listed
        assertEquals(listOf("http://new/s3e2"), played)
    }

    @Test
    fun allWatched_playsTheFirstFromTheStart() {
        val ids = (1..3).flatMap { s -> (1..2).map { "s${s}e$it" } }
        open(ids.toSet(), *ids.reversed().map { seen(it, 36) }.toTypedArray())
        composeRule.onNodeWithTag("series_detail_play_button").assertTextContains("מההתחלה: עונה 1 פרק 1")
        assertEquals(listOf("start http://new/s1e1"), played)
    }
}

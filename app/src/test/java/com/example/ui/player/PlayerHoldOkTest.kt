package com.example.ui.player

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.MediaContentType
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.HoldOkHint
import com.example.ui.components.LocalIsTvMode
import com.example.screenshots.SampleFootball
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.LiveGoalAlert
import com.example.viewmodel.PlaybackRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** OK on the TV remote while watching live, in the real player screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class PlayerHoldOkTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val channels = listOf("a", "b").mapIndexed { i, id ->
        CachedChannelEntity(id, "p", id, i + 1, "ערוץ $id", "כללי", "", "", "")
    }
    private var playing by mutableStateOf(channels[0])
    private var previous by mutableStateOf<CachedChannelEntity?>(null)
    private var switches = 0
    private var goal by mutableStateOf<LiveGoalAlert?>(null)
    private var spoilersHidden by mutableStateOf(false)
    private val watched = mutableListOf<LiveGoalAlert>()
    private val goalAlert = LiveGoalAlert(SampleFootball.main, "Juventus", "0 - 5", timestampMs = 7L)
    private var guide = EpgNowNext(null, null)

    private fun openPlayer() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(
                    LocalIsTvMode provides true,
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    LuminaPlayerScreen(
                        request = PlaybackRequest("p", playing.streamId, MediaContentType.LIVE, playing.name, "", "", ""),
                        contextChannels = channels, allLiveChannels = channels, favoriteKeys = emptySet(),
                        aspectRatioMode = AspectRatioMode.FIT, isFavorite = false,
                        findNowNext = { guide },
                        onChangeAspectRatio = {}, onToggleFavorite = {}, onSelectChannel = { _, _ -> }, onZapChannel = {},
                        onPlayNextEpisode = {}, onOpenMultiView = {},
                        previousChannel = previous,
                        onSwitchPreviousChannel = {
                            switches++
                            val back = previous!!
                            previous = playing
                            playing = back
                        },
                        activeGoalAlert = goal, antiSpoilerMode = spoilersHidden,
                        onDismissGoalAlert = { goal = null }, onWatchGoal = { watched += it },
                        onSaveProgress = { _, _, _ -> }, onClose = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    private fun pressOk(holdMs: Long) {
        composeRule.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(holdMs)
            keyUp(Key.DirectionCenter)
        }
        composeRule.mainClock.advanceTimeBy(300)
    }

    @Test
    fun shortPress_opensTheControlsOnPlayPause() {
        previous = channels[1]
        openPlayer()
        pressOk(holdMs = 80)
        assertEquals(0, switches)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsFocused()
    }

    @Test
    fun hold_switchesOnceAndTheReleaseLeavesTheControlsAlone() {
        previous = channels[1]
        openPlayer()
        pressOk(holdMs = 2_000)
        assertEquals(1, switches)
        assertEquals("b", playing.streamId)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsNotFocused()
        // And back again.
        pressOk(holdMs = 2_000)
        assertEquals(2, switches)
        assertEquals("a", playing.streamId)
    }

    private fun programme(title: String, startMs: Long) = CachedEpgEntity(
        playlistId = "p", channelEpgId = "a", title = title, description = "", startTimeMs = startMs, endTimeMs = startMs + 3_600_000L
    )

    /** The counter is read off the main thread, so give it real time as well as clock time. */
    private fun hintShown(): Boolean {
        repeat(40) {
            Thread.sleep(10)
            composeRule.mainClock.advanceTimeBy(20)
            if (composeRule.onAllNodesWithTag("player_hold_ok_hint", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) return true
        }
        return false
    }

    private fun withGuide() {
        val now = System.currentTimeMillis()
        guide = EpgNowNext(programme("עכשיו", now - 60_000L), programme("הבא", now + 3_540_000L))
    }

    @Test
    fun guideCard_mentionsHoldingOk_andCountsIt() {
        withGuide()
        previous = channels[1]
        openPlayer()
        assertTrue(hintShown())
        composeRule.mainClock.advanceTimeBy(HoldOkHint.READ_MS)
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("player_hints", Context.MODE_PRIVATE)
        repeat(100) { if (prefs.getInt("hold_ok_shown", 0) == 0) Thread.sleep(10) }
        assertEquals(1, prefs.getInt("hold_ok_shown", 0))
    }

    @Test
    fun guideCard_staysQuietWithoutAPreviousChannel() {
        withGuide()
        openPlayer()
        assertFalse(hintShown())
    }

    @Test
    fun guideCard_staysQuietAfterTheFirstTimes() {
        withGuide()
        previous = channels[1]
        runBlocking { repeat(HoldOkHint.MAX_TIMES) { HoldOkHint.recordShown(ApplicationProvider.getApplicationContext()) } }
        openPlayer()
        assertFalse(hintShown())
    }

    @Test
    fun holdWithNoPreviousChannel_saysSo() {
        openPlayer()
        pressOk(holdMs = 1_000)
        assertEquals(0, switches)
        composeRule.onNodeWithText("אין עדיין ערוץ קודם לחזור אליו").assertExists()
    }

    /** A goal in another match, [msAgo] before the press, with the controls already hidden. */
    private fun goalWithControlsHidden(msAgo: Long) {
        openPlayer()
        composeRule.mainClock.advanceTimeBy(5_000)
        goal = goalAlert
        composeRule.mainClock.advanceTimeBy(msAgo)
    }

    @Test
    fun okOnAGoalBanner_switchesToTheMatch() {
        goalWithControlsHidden(msAgo = 1_500)
        composeRule.onNodeWithTag("goal_banner_ok_hint", useUnmergedTree = true).assertExists()
        pressOk(holdMs = 80)
        assertEquals(listOf(goalAlert), watched)
        assertEquals(null, goal)
    }

    @Test
    fun okJustAsTheBannerAppears_opensTheControlsInstead() {
        goalWithControlsHidden(msAgo = 300)
        pressOk(holdMs = 80)
        assertEquals(emptyList<LiveGoalAlert>(), watched)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsFocused()
        // The controls are up now, so OK is theirs also later.
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithTag("goal_banner_ok_hint", useUnmergedTree = true).assertDoesNotExist()
        pressOk(holdMs = 80)
        assertEquals(emptyList<LiveGoalAlert>(), watched)
    }

    @Test
    fun holdingOkOnAGoalBanner_stillGoesToThePreviousChannel() {
        previous = channels[1]
        goalWithControlsHidden(msAgo = 1_500)
        pressOk(holdMs = 2_000)
        assertEquals(1, switches)
        assertEquals(emptyList<LiveGoalAlert>(), watched)
    }

    @Test
    fun hiddenSpoilers_noBannerAndOkIsForTheControls() {
        spoilersHidden = true
        goalWithControlsHidden(msAgo = 1_500)
        composeRule.onNodeWithTag("player_live_goal_banner").assertDoesNotExist()
        pressOk(holdMs = 80)
        assertEquals(emptyList<LiveGoalAlert>(), watched)
        composeRule.onNodeWithTag("player_play_pause_button").assertIsFocused()
    }

    @Test
    fun goalBannerStaysLongerOnTv() {
        goalWithControlsHidden(msAgo = 13_000)
        assertEquals(goalAlert, goal)
        composeRule.mainClock.advanceTimeBy(3_000)
        assertEquals(null, goal)
    }
}

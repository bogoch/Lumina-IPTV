package com.example.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import com.example.data.cloud.MediaContentType
import com.example.data.iptv.ReminderEvents
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.ReminderCardHost
import com.example.screenshots.SampleFootball
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.BreakTarget
import com.example.viewmodel.BreakUi
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.HalfTimeOffer
import com.example.viewmodel.LiveGoalAlert
import com.example.viewmodel.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "הפסקה" with the remote only, on a TV-sized screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class MatchBreakRemoteTest {
    @get:Rule
    val rule = createComposeRule()

    private val ui = mutableStateOf<BreakUi?>(null)
    private val offer = mutableStateOf<HalfTimeOffer?>(null)
    private val previous = mutableStateOf<CachedChannelEntity?>(null)
    private val goal = mutableStateOf<LiveGoalAlert?>(null)
    private val recapOffer = mutableStateOf<com.example.viewmodel.RecapOffer?>(null)
    private val log = mutableListOf<String>()

    private fun returning() = BreakUi(BreakTarget("p", "5", "ספורט 5"), null, true, 7, 10, false)

    @Composable
    private fun Tv(content: @Composable () -> Unit) = LuminaTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalIsTvMode provides true, content = content)
    }

    @Composable
    private fun Player() = Box(Modifier.fillMaxSize()) {
        LuminaPlayerScreen(
            request = PlaybackRequest("p", "5", MediaContentType.LIVE, "ספורט 5", "", "", ""),
            contextChannels = emptyList(), allLiveChannels = emptyList(), favoriteKeys = emptySet(),
            aspectRatioMode = AspectRatioMode.values().first(), isFavorite = false,
            findNowNext = { EpgNowNext(null, null) }, onChangeAspectRatio = {},
            onToggleFavorite = {}, onSelectChannel = { _, _ -> }, onZapChannel = { log += "zap $it" },
            onPlayNextEpisode = {}, onOpenMultiView = {}, onSaveProgress = { _, _, _ -> }, onClose = { log += "close" },
            breakUi = ui, previousChannel = previous.value, onSwitchPreviousChannel = { log += "previous" }, onStartBreak = { log += "start $it" }, halfTimeOffer = offer.value,
            activeGoalAlert = goal.value, onDismissGoalAlert = { goal.value = null }, onWatchGoal = { log += "goal" },
            onAcceptHalfTimeOffer = { log += "accept"; offer.value = null },
            onDismissHalfTimeOffer = { log += "dismiss"; offer.value = null },
            recapOffer = recapOffer.value,
            onAcceptRecapOffer = { log += "recap"; recapOffer.value = null },
            onDismissRecapOffer = { log += "no recap"; recapOffer.value = null }
        )
        if (ui.value?.returning == true) {
            BreakReturnCard(ui, { null }, onReturnNow = { log += "return"; ui.value = null }, onStay = { log += "stay"; ui.value = null })
        }
    }

    private fun show(content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { Tv(content) }
        rule.mainClock.advanceTimeBy(800)
    }

    private fun press(keys: List<Key>) = keys.forEach { key ->
        rule.onRoot().performKeyInput { pressKey(key) }
        rule.mainClock.advanceTimeBy(500)
    }

    /** A tap on the picture, clear of the buttons. */
    private fun hideControls() {
        rule.onRoot().performTouchInput { click(Offset(width * 0.3f, height * 0.7f)) }
        rule.mainClock.advanceTimeBy(500)
    }

    private fun <T> MutableState<T>.change(to: T) {
        value = to
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(500)
    }

    @Test
    fun downAndOkOpenTheChooserAndOkStarts() {
        show { Player() }
        press(listOf(Key.DirectionCenter)) // The controls get the remote, on play/pause.
        press(listOf(Key.DirectionDown))
        rule.onNodeWithTag("player_break_pill").assertIsFocused()
        press(listOf(Key.DirectionCenter))
        rule.onNodeWithTag("break_minutes_3").assertIsFocused()
        press(listOf(Key.DirectionLeft, Key.DirectionCenter))
        assertEquals(listOf("start 5"), log)
        rule.onAllNodesWithTag("break_chooser").assertCountEquals(0)
        press(listOf(Key.DirectionUp))
        assertEquals("free to change channels at once", listOf("start 5", "zap 1"), log)
    }

    @Test
    fun theReturnCardTakesTheRemoteAndGivesItBack() {
        show { Player() }
        press(listOf(Key.DirectionCenter)) // Controls open; the card closes them.
        ui.change(returning())
        rule.onNodeWithTag("break_return_now").assertIsFocused()
        press(listOf(Key.DirectionUp, Key.DirectionRight))
        rule.onNodeWithTag("break_return_now").assertIsFocused()
        press(listOf(Key.DirectionLeft))
        rule.onNodeWithTag("break_stay").assertIsFocused()
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("stay"), log)
        press(listOf(Key.DirectionUp))
        assertEquals("the player has the remote again", listOf("stay", "zap 1"), log)
    }

    @Test
    fun okAcceptsTheHalfTimeOfferWithoutOpeningTheControls() {
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        rule.mainClock.advanceTimeBy(300)
        rule.onAllNodesWithTag("half_time_offer").assertCountEquals(1)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("accept"), log)
        rule.onAllNodesWithTag("player_break_pill").assertCountEquals(0)
    }

    @Test
    fun whatWasMissedIsOfferedFirst_andTheHalfTimeOfferAfterIt() {
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        recapOffer.change(com.example.viewmodel.RecapOffer(SampleFootball.main, "5"))
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithTag("half_time_offer").assertCountEquals(0)
        rule.onAllNodesWithTag("recap_offer").assertCountEquals(1)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("recap"), log)
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithTag("half_time_offer").assertCountEquals(1)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("recap", "accept"), log)
    }

    @Test
    fun theRecapOfferLeavesByItselfAndIsNotShownOnAnotherChannel() {
        show { Player() }
        hideControls()
        recapOffer.change(com.example.viewmodel.RecapOffer(SampleFootball.main, "7"))
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithTag("recap_offer").assertCountEquals(0)
        recapOffer.change(com.example.viewmodel.RecapOffer(SampleFootball.main, "5"))
        rule.mainClock.advanceTimeBy(21_000)
        assertEquals(listOf("no recap"), log)
    }

    private fun holdOk() {
        rule.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(2_000)
            keyUp(Key.DirectionCenter)
        }
        rule.mainClock.advanceTimeBy(500)
    }

    private fun previousIsKnown() {
        previous.value = CachedChannelEntity("u7", "p", "7", 7, "ערוץ 7", "", "", "", "")
    }

    @Test
    fun holdingOkOnTheOfferAcceptsItAndNothingElse() {
        previousIsKnown()
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        rule.mainClock.advanceTimeBy(300)
        holdOk()
        assertEquals("not the previous channel, not twice", listOf("accept"), log)
        rule.onAllNodesWithTag("player_break_pill").assertCountEquals(0)
    }

    @Test
    fun holdingOkWithoutAnOfferGoesToThePreviousChannel() {
        previousIsKnown()
        show { Player() }
        hideControls()
        holdOk()
        assertEquals(listOf("previous"), log)
    }

    @Test
    fun okPressedJustAsTheOfferAppearsOpensTheControls() {
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        press(listOf(Key.DirectionCenter))
        assertTrue(log.isEmpty())
        rule.onAllNodesWithTag("player_break_pill").assertCountEquals(1)
    }

    @Test
    fun okPressedJustAsTheReturnCardAppearsDoesNothing() {
        show { Player() }
        ui.change(returning())
        press(listOf(Key.DirectionCenter))
        assertTrue(log.isEmpty())
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("return"), log)
    }

    @Test
    fun awayFromThePreviousChannelOnePillLeadsBack() {
        previousIsKnown()
        show { Player() }
        rule.onAllNodesWithTag("player_previous_channel_recall").assertCountEquals(1)
        ui.change(BreakUi(BreakTarget("p", "7", "ערוץ 7"), null, false, 100, 120, atHome = false))
        rule.onAllNodesWithTag("player_previous_channel_recall").assertCountEquals(0)
        rule.onAllNodesWithTag("player_break_pill").assertCountEquals(1)
    }

    @Test
    fun aGoalTakesTheOffersPlaceAndOkGoesToTheGoal() {
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        rule.mainClock.advanceTimeBy(1_500)
        goal.change(LiveGoalAlert(SampleFootball.main, "Juventus", "0 - 5", timestampMs = 7L))
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithTag("half_time_offer").assertCountEquals(0)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("goal"), log)
        rule.onAllNodesWithTag("half_time_offer").assertCountEquals(1)
        rule.mainClock.advanceTimeBy(1_500)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("goal", "accept"), log)
    }

    @Test
    fun aGoalWaitsForTheReturnCard() {
        show { Player() }
        hideControls()
        ui.change(returning())
        goal.change(LiveGoalAlert(SampleFootball.main, "Juventus", "0 - 5", timestampMs = 7L))
        rule.mainClock.advanceTimeBy(16_000)
        rule.onAllNodesWithTag("player_live_goal_banner").assertCountEquals(0)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("return"), log)
        rule.onAllNodesWithTag("player_live_goal_banner").assertCountEquals(1)
    }

    @Test
    fun theHalfTimeOfferLeavesByItself() {
        show { Player() }
        hideControls()
        offer.change(HalfTimeOffer("m", "5", "א", "ב"))
        rule.mainClock.advanceTimeBy(18_000)
        assertTrue(log.isEmpty())
        rule.mainClock.advanceTimeBy(2_500)
        assertEquals(listOf("dismiss"), log)
    }

    @Test
    fun aReminderCardWaitsForTheReturnCard() {
        val held = mutableStateOf(true)
        val showing = mutableListOf<Boolean>()
        show {
            ReminderCardHost(
                ReminderEvents.Reminder("7", "ערוץ", "חדשות", System.currentTimeMillis()),
                onWatchNow = { log += "watch" }, onCancel = {}, held = held.value, onShowingChange = { showing += it }
            )
        }
        rule.mainClock.advanceTimeBy(20_000)
        assertTrue("its countdown did not run while hidden", log.isEmpty())
        rule.onAllNodesWithText("עבור עכשיו").assertCountEquals(0)
        assertEquals(false, showing.last())
        held.change(false)
        rule.onAllNodesWithText("עבור עכשיו").assertCountEquals(1)
        assertEquals(true, showing.last())
    }

    @Test
    fun channelNamesReadWellAfterLamed() {
        assertEquals("ל\u2068ספורט 5\u2069", toChannelText("ספורט 5"))
        assertEquals("ל־\u2068Sky Sports\u2069", toChannelText("Sky Sports"))
        assertEquals("0:09", breakClockText(9))
        assertEquals("15:00", breakClockText(900))
    }
}

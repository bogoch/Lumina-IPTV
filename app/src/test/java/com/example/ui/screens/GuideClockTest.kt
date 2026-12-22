package com.example.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.player.PlayerPresence
import com.example.ui.theme.LuminaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The guide's "now" follows the clock while the guide is on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class GuideClockTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val minute = 60_000L
    private val hour = 60 * minute
    /** 10 minutes past a round half hour. */
    private val opened = 1_770_000_000_000L / (30 * minute) * (30 * minute) + 10 * minute
    private var clockMs = opened
    private val calls = mutableListOf<String>()

    private val channel = CachedChannelEntity("u1", "p", "1", 1, "ערוץ", "כללי", "", "", "e1", tvArchive = true)
    private fun programme(title: String, fromMin: Long, toMin: Long) = CachedEpgEntity(
        playlistId = "p", channelEpgId = "1", title = title, description = "",
        startTimeMs = opened + fromMin * minute, endTimeMs = opened + toMin * minute
    )
    private val guide = mapOf(
        "1" to listOf(programme("ישנה", -120, -30), programme("חדשות", -30, 30), programme("סרט", 30, 150), programme("לילה", 150, 400), programme("מחר", 400, 1500))
    )

    @After
    fun closePlayer() = PlayerPresence.closed()

    private fun open() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalIsTvMode provides true, LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EpgGridView(
                        channels = listOf(channel), epgMap = guide,
                        onPlayChannel = { calls += "live" },
                        onPlayCatchup = { _, p -> calls += "archive ${p.title}" },
                        onOpenArchive = {},
                        onToggleReminder = { _, p -> calls += "remind ${p.title}" },
                        horizontalPadding = 0.dp, isTv = true, clock = { clockMs }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
    }

    private fun pass(ms: Long) {
        clockMs += ms
        composeRule.mainClock.advanceTimeBy(minute + 500)
    }

    private fun click(title: String) =
        composeRule.onNode(hasText(title, substring = true)).performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun aProgrammeThatEndedWhileTheGuideWasOpen_playsFromTheArchive() {
        open()
        click("חדשות")
        pass(40 * minute)
        click("חדשות")
        click("סרט")
        assertEquals(listOf("live", "archive חדשות", "live"), calls)
    }

    @Test
    fun theNowButtonShowsTheTime() {
        open()
        val before = com.example.ui.components.formatTimeHm(opened)
        composeRule.onNodeWithText("עכשיו ($before)").assertExists()
        pass(3 * minute)
        composeRule.onNodeWithText("עכשיו (${com.example.ui.components.formatTimeHm(clockMs)})").assertExists()
    }

    @Test
    fun theWindowMovesWithoutMovingTheProgrammesOrTheFocus() {
        open()
        composeRule.onNode(hasText("סרט", substring = true)).requestFocus()
        composeRule.mainClock.advanceTimeBy(1_000)
        val left = composeRule.onNode(hasText("סרט", substring = true)).getUnclippedBoundsInRoot().left
        pass(25 * minute)
        assertEquals(left.value, composeRule.onNode(hasText("סרט", substring = true)).getUnclippedBoundsInRoot().left.value, 1f)
        composeRule.onNode(hasText("סרט", substring = true)).assertIsFocused()
    }

    @Test
    fun overnight_theFocusGoesToWhatIsOnNow() {
        open()
        composeRule.onNode(hasText("חדשות", substring = true)).requestFocus()
        composeRule.mainClock.advanceTimeBy(1_000)
        pass(8 * hour)
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNode(hasText("חדשות", substring = true)).assertDoesNotExist()
        composeRule.onNode(isFocused()).assert(hasText("מחר", substring = true))
    }

    @Test
    fun underAPlayer_theClockStopsAndCatchesUpWhenItCloses() {
        open()
        PlayerPresence.opened()
        composeRule.mainClock.advanceTimeBy(100)
        pass(40 * minute)
        click("חדשות")
        PlayerPresence.closed()
        composeRule.mainClock.advanceTimeBy(100)
        click("חדשות")
        assertEquals(listOf("live", "archive חדשות"), calls)
    }

    // ---- the pure parts ----

    @Test
    fun lastChange_answersLikeTheClock() {
        val list = guide.getValue("1")
        for (m in -150L..450L step 7) {
            val now = opened + m * minute
            val last = GuideClock.lastChangeMs(list, now)
            list.forEach {
                assertEquals(it.startTimeMs <= now, it.startTimeMs <= last)
                assertEquals(it.endTimeMs > now, it.endTimeMs > last)
            }
        }
        assertEquals(
            GuideClock.lastChangeMs(list, opened), GuideClock.lastChangeMs(list, opened + 20 * minute)
        )
    }

    private fun move(scroll: Float, shift: Float, oldNow: Float, newNow: Float) = GuideClock.scrollAfterWindowMove(
        scrollPx = scroll, shiftPx = shift, oldNowPx = oldNow, newNowPx = newNow, viewportPx = 300f, marginPx = 24f, maxPx = 5_000f
    )

    @Test
    fun scrollAfterAWindowMove() {
        // Half an hour: same programmes in place.
        assertEquals(350f, move(476f, 126f, 500f, 500f))
        // Looking at this evening for two hours: still this evening.
        assertEquals(2_000f, move(2_500f, 500f, 500f, 500f))
        // Was on now, and now would be off screen: go to it.
        assertEquals(476f, move(476f, 504f, 500f, 500f))
        // Overnight: what was on screen is gone.
        assertEquals(476f, move(1_500f, 3_000f, 500f, 500f))
        assertTrue(move(0f, 126f, 700f, 700f) == 0f)
    }
}

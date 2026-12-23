package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.MatchStreamResolution
import com.example.data.football.RankedStreamCandidate
import com.example.data.football.UpcomingDays
import com.example.data.iptv.SportsHubData
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.providers.CatchupArchiveDialog
import com.example.ui.providers.CategoryManagerDialog
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.CatchupDialogState
import com.example.viewmodel.EpgNowNext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On TV every dialog opens with the remote on something, so the first press counts. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class DialogFirstFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val channel = CachedChannelEntity("c1", "p", "1", 1, "ערוץ", "ספורט", "", "", "", tvArchive = true)

    private fun show(isTv: Boolean = true, content: @Composable () -> Unit) {
        composeRule.setContent {
            LuminaTheme { CompositionLocalProvider(LocalIsTvMode provides isTv, content = content) }
        }
        composeRule.waitForIdle()
    }

    private fun press(key: Key) {
        composeRule.onNode(isDialog()).performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    // ---------- football hub ----------

    private fun fx(id: String, home: String, state: MatchStatusState, kickoff: Long = 0L, league: String = "ליגה") = FootballFixture(
        eventId = id, leagueSlug = league, leagueNameHe = league, homeTeam = home, awayTeam = "Other $id", homeLogo = "",
        awayLogo = "", homeScore = "0", awayScore = "0", statusState = state, statusDetail = "", kickoffMs = kickoff
    )

    private var fixtures by mutableStateOf(emptyList<FootballFixture>())
    private var loading by mutableStateOf(false)

    @Composable
    private fun Hub(
        followed: Set<String> = emptySet(),
        pickedTab: Int? = null,
        onPickTab: (Int) -> Unit = {},
        onWatchFixture: (FootballFixture) -> Unit = {},
        loadUpcoming: suspend () -> UpcomingDays = { UpcomingDays(emptyList()) }
    ) = FootballCenterDialog(
        sportsHub = SportsHubData(), fixtures = fixtures, fixturesLoading = loading, dayOffset = 0,
        followedLeagues = emptySet(), followedTeams = followed, antiSpoilerMode = false, preferIsraeliStreams = true,
        scheduledReminderKeys = emptySet(), onSelectDayOffset = {}, onRefreshFixtures = {}, onToggleLeague = {},
        onToggleTeam = {}, onSetAntiSpoilerMode = {}, onSetPreferIsraeliStreams = {}, onWatchFixture = onWatchFixture,
        onToggleFixtureReminder = {}, onPlayChannel = { _, _ -> }, onOpenSportsMultiView = {}, onDismiss = {},
        pickedTab = pickedTab, onPickTab = onPickTab, loadUpcoming = loadUpcoming
    )

    private val finished = List(12) { fx("f$it", "Done $it", MatchStatusState.POST, league = "א") }

    @Test
    fun hub_opensOnTheFirstLiveMatch_evenFarDownTheList() {
        fixtures = finished + fx("up", "Soon", MatchStatusState.PRE, 5L) + fx("live", "Now", MatchStatusState.IN)
        show { Hub() }
        composeRule.onNodeWithTag("fixture_watch_live").assertIsFocused()
    }

    @Test
    fun hub_withoutLive_opensOnTheNextMatch() {
        fixtures = finished + fx("late", "Late", MatchStatusState.PRE, 900L) + fx("soon", "Soon", MatchStatusState.PRE, 500L)
        show { Hub() }
        composeRule.onNodeWithTag("fixture_watch_soon").assertIsFocused()
    }

    @Test
    fun hub_aFinishedMatchLeadsToTheArchive_notToALiveChannel() {
        val live = mutableListOf<String>()
        fixtures = listOf(fx("done", "Done", MatchStatusState.POST, 500L), fx("now", "Now", MatchStatusState.IN, 500L))
        show(isTv = false) { Hub(pickedTab = 0, onWatchFixture = { live += it.eventId }) }
        composeRule.onNodeWithTag("fixture_watch_now").performClick()
        assertEquals(listOf("now"), live)
        composeRule.onNodeWithTag("fixture_watch_done").performClick()
        composeRule.onNodeWithTag("replay_choice_dialog").assertExists()
        assertEquals(listOf("now"), live)
    }

    @Test
    fun hub_withNothingToWatch_opensOnTheTabs() {
        fixtures = finished
        show { Hub() }
        composeRule.onNodeWithTag("football_tab_fixtures").assertIsFocused()
    }

    @Test
    fun hub_followedTeamToday_opensOnMyTeams() {
        fixtures = listOf(fx("live", "Now", MatchStatusState.IN), fx("mine", "Juventus", MatchStatusState.IN))
        show { Hub(followed = setOf("Juventus")) }
        composeRule.onNodeWithTag("fixture_watch_live").assertDoesNotExist()
        composeRule.onNodeWithTag("fixture_watch_mine").assertIsFocused()
    }

    @Test
    fun hub_matchesArriveLater_focusMovesToThem() {
        loading = true
        show { Hub(followed = setOf("Juventus")) }
        composeRule.onNodeWithTag("football_tab_fixtures").assertIsFocused()
        fixtures = listOf(fx("live", "Now", MatchStatusState.IN), fx("mine", "Juventus", MatchStatusState.IN))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fixture_watch_mine").assertIsFocused()
    }

    @Test
    fun hub_matchesArriveAfterTheUserMoved_focusStays() {
        loading = true
        show { Hub(followed = setOf("Juventus")) }
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("football_tab_my_teams").assertIsFocused()
        fixtures = listOf(fx("mine", "Juventus", MatchStatusState.IN))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("football_tab_my_teams").assertIsFocused()
        composeRule.onNodeWithTag("fixture_watch_mine").assertIsNotFocused()
    }

    @Test
    fun hub_tabPickedByHandWins() {
        fixtures = listOf(fx("live", "Now", MatchStatusState.IN), fx("mine", "Juventus", MatchStatusState.IN))
        var tab by mutableStateOf<Int?>(null)
        var open by mutableStateOf(true)
        show { if (open) Hub(followed = setOf("Juventus"), pickedTab = tab, onPickTab = { tab = it }) }
        composeRule.onNodeWithTag("football_tab_fixtures").performClick()
        open = false
        composeRule.waitForIdle()
        open = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fixture_watch_live").assertExists()
        composeRule.onNodeWithTag("fixture_watch_mine").assertIsFocused()
    }

    @Test
    fun hub_refreshRetriesAFailedLookAhead_andOnlyThen() {
        fixtures = listOf(fx("other", "Now", MatchStatusState.IN))
        var loads = 0
        val next = fx("next", "Juventus", MatchStatusState.PRE, System.currentTimeMillis() + 86_400_000L)
        show {
            Hub(followed = setOf("Juventus"), pickedTab = FootballHubOpening.TAB_MY_TEAMS, loadUpcoming = {
                loads++
                if (loads < 3) UpcomingDays(emptyList(), failed = true) else UpcomingDays(listOf(next))
            })
        }
        assertEquals("a failure is not retried by itself", 1, loads)
        fun refresh() {
            composeRule.onNodeWithTag("football_center_refresh").performClick()
            composeRule.waitForIdle()
        }
        refresh()
        assertEquals(2, loads)
        refresh()
        assertEquals(3, loads)
        composeRule.onNodeWithTag("fixture_watch_next").assertExists()
        refresh()
        assertEquals("a good answer is kept", 3, loads)
    }

    // ---------- the others ----------

    @Test
    fun matchChannelPicker_opensOnTheFirstCandidate() {
        val candidates = listOf("ראשון", "שני").mapIndexed { i, name ->
            RankedStreamCandidate(channel.copy(uid = "u$i", name = name), 100 - i, "", "", false, false)
        }
        show { MatchStreamPickerDialog(MatchStreamResolution(fx("1", "A", MatchStatusState.IN), null, candidates), {}, {}) }
        composeRule.onNode(hasText("ראשון") and hasClickAction()).assertIsFocused()
    }

    @Test
    fun matchChannelPicker_withoutCandidates_opensOnClose() {
        show { MatchStreamPickerDialog(MatchStreamResolution(fx("1", "A", MatchStatusState.IN), null, emptyList()), {}, {}) }
        composeRule.onNodeWithTag("stream_picker_close").assertIsFocused()
    }

    @Test
    fun channelMenu_opensOnWatch() {
        var watched = 0
        show {
            ChannelQuickActionsDialog(channel, EpgNowNext(null, null), false, true, { watched++ }, {}, {}, {}, {}, {}, {})
        }
        composeRule.onNodeWithTag("quick_action_watch_live").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, watched)
    }

    @Test
    fun categoryManager_opensOnTheFirstCategory() {
        show { CategoryManagerDialog(listOf("ב", "א"), emptyList(), emptySet(), {}, {}, {}, {}) }
        composeRule.onNodeWithTag("cat_pin_${"א".hashCode()}").assertIsFocused()
    }

    @Test
    fun categoryManager_withoutCategories_opensOnDone() {
        show { CategoryManagerDialog(emptyList(), emptyList(), emptySet(), {}, {}, {}, {}) }
        composeRule.onNodeWithTag("category_manager_done").assertIsFocused()
    }

    @Test
    fun archive_waitsOnCloseAndThenMovesToTheFirstAction() {
        var state by mutableStateOf<CatchupDialogState>(CatchupDialogState.Loading(channel))
        show { CatchupArchiveDialog(state, { _, _ -> }, { _, _ -> }, {}) }
        composeRule.onNodeWithTag("catchup_dialog_close").assertIsFocused()
        state = CatchupDialogState.Ready(channel, emptyList())
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("catchup_offset_1h").assertIsFocused()
    }

    @Test
    fun phone_opensOnMyTeamsAndLeavesTheFocusAlone() {
        fixtures = listOf(fx("mine", "Juventus", MatchStatusState.IN), fx("live", "Now", MatchStatusState.IN))
        show(isTv = false) { Hub(followed = setOf("Juventus")) }
        composeRule.onNodeWithTag("fixture_watch_mine").assertIsNotFocused()
        // The tab is the same on both.
        composeRule.onNodeWithTag("fixture_watch_live").assertDoesNotExist()
        composeRule.onNodeWithTag("football_tab_fixtures").performClick()
        composeRule.onNodeWithTag("fixture_watch_live").assertExists()
    }
}

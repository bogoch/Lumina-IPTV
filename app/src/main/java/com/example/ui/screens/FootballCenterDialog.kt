package com.example.ui.screens

import com.example.ui.components.phoneTouchTarget
import com.example.ui.components.formatCount
import com.example.ui.components.heCount
import com.example.ui.components.Bidi
import androidx.compose.foundation.BorderStroke
import com.example.ui.player.paletteFor
import com.example.ui.player.ltr
import com.example.ui.player.formatKickoff
import com.example.ui.player.NumberStyle
import com.example.ui.player.Crest
import com.example.ui.components.LocalIsTvMode
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.iptv.MatchReminderManager
import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.football.MatchRecap
import com.example.data.football.MatchStreamResolution
import com.example.data.football.UpcomingDays
import com.example.data.football.UpcomingFollowed
import com.example.data.football.RankedStreamCandidate
import com.example.data.iptv.SportsHubData
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.formatTimeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.ui.components.luminaSwitchColors


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FootballCenterDialog(
    sportsHub: SportsHubData,
    fixtures: List<FootballFixture>,
    fixturesLoading: Boolean,
    dayOffset: Int,
    followedLeagues: Set<String>,
    followedTeams: Set<String>,
    antiSpoilerMode: Boolean,
    preferIsraeliStreams: Boolean,
    scheduledReminderKeys: Set<String>,
    onSelectDayOffset: (Int) -> Unit,
    onRefreshFixtures: () -> Unit,
    onToggleLeague: (String) -> Unit,
    onToggleTeam: (String) -> Unit,
    onSetAntiSpoilerMode: (Boolean) -> Unit,
    onSetPreferIsraeliStreams: (Boolean) -> Unit,
    onWatchFixture: (FootballFixture) -> Unit,
    onWatchFromKickoff: (FootballFixture) -> Unit = {},
    /** "מה פספסתי?"; with a minute: a trial on a finished match, as if it were on now. */
    onMatchRecap: (FootballFixture, Int?) -> Unit = { _, _ -> },
    onToggleFixtureReminder: (FootballFixture) -> Unit,
    onPlayChannel: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit,
    onOpenSportsMultiView: () -> Unit,
    onDismiss: () -> Unit,
    fixtureBroadcasters: Map<String, String> = emptyMap(),
    /** Why the hub opened by itself, e.g. a reminder's match without a channel. */
    notice: String? = null,
    /** The tab the user picked last time since the app started; null = the hub chooses. */
    pickedTab: Int? = null,
    onPickTab: (Int) -> Unit = {},
    loadUpcoming: suspend () -> UpcomingDays = { UpcomingDays(emptyList()) }
) {
    // 0 = All Fixtures, 1 = My Teams, 2 = Leagues & Teams Setup, 3 = Sports Channels
    var revealedScoreIds by remember { mutableStateOf(emptySet<String>()) }
    var replayChoice by remember { mutableStateOf<FootballFixture?>(null) }
    // TheSportsDB doesn't tell when the goals were: its matches replay from kickoff right away.
    fun openReplay(fx: FootballFixture) {
        if (MatchRecap.hasMoments(fx)) replayChoice = fx else onWatchFromKickoff(fx)
    }

    val myTeamFixtures = remember(fixtures, followedTeams) {
        if (followedTeams.isEmpty()) emptyList()
        else fixtures.filter { FootballDirectory.matchesFollowedTeam(it, followedTeams) }
    }
    val liveCount = remember(fixtures) { fixtures.count { it.isLive } }

    var picked by remember { mutableStateOf(pickedTab) }
    // Decided once, on the first matches: a later refresh must not switch the tab.
    var openingTab by remember { mutableIntStateOf(FootballHubOpening.tab(myTeamFixtures, dayOffset)) }
    var openingTabDecided by remember { mutableStateOf(fixtures.isNotEmpty()) }
    val selectedTab = picked ?: openingTab

    val leagues = remember(fixtures) { fixtures.groupBy { it.leagueNameHe } }
    // "My teams" with nothing on the shown day: look ahead, only while that tab is open. Leaving
    // the tab or closing the hub cancels the load.
    var upcomingLoaded by remember { mutableStateOf<UpcomingDays?>(null) }
    val lookAhead = selectedTab == FootballHubOpening.TAB_MY_TEAMS && followedTeams.isNotEmpty() &&
        myTeamFixtures.isEmpty() && !(fixturesLoading && fixtures.isEmpty())
    var upcomingRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(lookAhead, followedLeagues, upcomingRetry) {
        if (lookAhead) upcomingLoaded = loadUpcoming()
    }
    val upcoming = remember(upcomingLoaded, followedTeams) {
        upcomingLoaded?.let { UpcomingFollowed.nextPerTeam(it.fixtures, followedTeams, System.currentTimeMillis()) }
    }
    val myTeamRows = if (myTeamFixtures.isEmpty()) upcoming.orEmpty() else myTeamFixtures
    val focusFixtureId = remember(leagues, myTeamRows, followedTeams, selectedTab) {
        when (selectedTab) {
            FootballHubOpening.TAB_FIXTURES -> FootballHubOpening.firstFocus(leagues.values.flatten(), followedTeams)
            FootballHubOpening.TAB_MY_TEAMS -> FootballHubOpening.firstFocus(myTeamRows, followedTeams)
            else -> null
        }
    }
    val listState = rememberLazyListState()
    val initialFocus = rememberTvInitialFocus(selectedTab to focusFixtureId) {
        val id = focusFixtureId ?: return@rememberTvInitialFocus
        val row = if (selectedTab == FootballHubOpening.TAB_FIXTURES) FootballHubOpening.rowInLeagues(leagues.values, id)
        // Upcoming matches have a title row above them.
        else myTeamRows.indexOfFirst { it.eventId == id } + if (myTeamFixtures.isEmpty()) 1 else 0
        // One row above it stays in view: its league title, or the match before.
        listState.scrollToItem((row - 1).coerceAtLeast(0))
    }
    LaunchedEffect(fixtures) {
        if (openingTabDecided || fixtures.isEmpty()) return@LaunchedEffect
        openingTabDecided = true
        if (!initialFocus.userMoved) openingTab = FootballHubOpening.tab(myTeamFixtures, dayOffset)
    }
    fun selectTab(tab: Int) {
        initialFocus.userMoved = true
        picked = tab
        // Setup (2) is a visit, not the tab to open on next time.
        if (tab != 2) onPickTab(tab)
    }
    fun selectDay(day: Int) {
        initialFocus.userMoved = true
        onSelectDayOffset(day)
    }
    fun refresh() {
        onRefreshFixtures()
        val last = upcomingLoaded
        if (last?.failed == true) {
            // Shows "searching" again; matches that did load stay on screen meanwhile.
            if (upcoming.isNullOrEmpty()) upcomingLoaded = null
            upcomingRetry++
        }
    }
    fun tabFocus(tab: Int): Modifier =
        if (focusFixtureId == null && tab == selectedTab) Modifier.focusRequester(initialFocus.requester) else Modifier
    fun fixtureFocus(id: String): Modifier =
        if (id == focusFixtureId) Modifier.focusRequester(initialFocus.requester) else Modifier

    replayChoice?.let { fx ->
        ReplayChoiceDialog(
            fixture = fx,
            onRecap = { replayChoice = null; onMatchRecap(fx, null) },
            onRecapTrial = { replayChoice = null; onMatchRecap(fx, RECAP_TRIAL_MINUTE) },
            onFromKickoff = { replayChoice = null; onWatchFromKickoff(fx) },
            onDismiss = { replayChoice = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(initialFocus.container)
                .background(ObsidianCanvas.copy(alpha = 0.86f))
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 780.dp)
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(PitchGreen.copy(alpha = 0.2f))
                                    .border(1.dp, PitchGreen.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SportsSoccer,
                                    contentDescription = null,
                                    tint = PitchGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "מרכז כדורגל חי",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PlatinumText,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$liveCount בשידור חי • ${heCount(fixtures.size, "משחק אחד", "משחקים")} • ${heCount(followedLeagues.size, "ליגה אחת", "ליגות")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                color = ObsidianSurfaceHighest,
                                shape = CircleShape,
                                modifier = Modifier
                                    .phoneTouchTarget()
                                    .size(40.dp)
                                    .testTag("football_center_refresh")
                                    .luminaInteractive(shape = CircleShape, onClick = ::refresh)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (fixturesLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = PitchGreen
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "רענן תוצאות ומשחקים",
                                            tint = PitchGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = ObsidianSurfaceHighest,
                                shape = CircleShape,
                                modifier = Modifier
                                    .phoneTouchTarget()
                                    .size(40.dp)
                                    .testTag("football_center_close")
                                    .luminaInteractive(shape = CircleShape, onClick = onDismiss)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "סגור",
                                        tint = PlatinumText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Portrait-safe horizontally scrollable tabs
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                Box(tabFocus(0)) {
                                    LuminaFilterPill(
                                        label = "משחקים (${fixtures.size})",
                                        selected = selectedTab == 0,
                                        onClick = { selectTab(0) },
                                        testTag = "football_tab_fixtures"
                                    )
                                }
                            }
                            item {
                                Box(tabFocus(1)) {
                                    LuminaFilterPill(
                                        label = "הקבוצות שלי (${myTeamFixtures.size})",
                                        selected = selectedTab == 1,
                                        onClick = { selectTab(1) },
                                        testTag = "football_tab_my_teams"
                                    )
                                }
                            }
                            item {
                                Box(tabFocus(2)) {
                                    LuminaFilterPill(
                                        label = "ליגות וקבוצות",
                                        selected = selectedTab == 2,
                                        onClick = { selectTab(2) },
                                        testTag = "football_tab_customize"
                                    )
                                }
                            }
                            item {
                                Box(tabFocus(3)) {
                                    LuminaFilterPill(
                                        label = "ערוצי ספורט (${formatCount(sportsHub.sportsChannels.size)})",
                                        selected = selectedTab == 3,
                                        onClick = { selectTab(3) },
                                        testTag = "football_tab_channels"
                                    )
                                }
                            }
                        }

                        // Day picker + Quick Multi-View bar when viewing fixtures
                        if (selectedTab == 0 || selectedTab == 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DayOffsetChip("אתמול", dayOffset == -1) { selectDay(-1) }
                                    DayOffsetChip("היום", dayOffset == 0) { selectDay(0) }
                                    DayOffsetChip("מחר", dayOffset == 1) { selectDay(1) }
                                    // Further back: matches the provider's archive still has.
                                    DayOffsetChip("לפני יומיים", dayOffset == -2) { selectDay(-2) }
                                    DayOffsetChip("לפני 3 ימים", dayOffset == -3) { selectDay(-3) }
                                }

                                if (sportsHub.sportsChannels.size >= 2) {
                                    Surface(
                                        color = PitchGreen.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PitchGreen.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .testTag("football_split_screen_button")
                                            .luminaInteractive(
                                                shape = RoundedCornerShape(10.dp),
                                                onClick = {
                                                    onDismiss()
                                                    onOpenSportsMultiView()
                                                }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Splitscreen,
                                                contentDescription = "2 משחקים במקביל",
                                                tint = PitchGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "2 במקביל",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PlatinumText,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (notice != null) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CinemaGold.copy(alpha = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("football_center_notice")
                    )
                }

                // Body
                val sportsChannelList = sportsHub.sportsChannels
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (selectedTab <= 1) 6.dp else 10.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (fixturesLoading && fixtures.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(color = PitchGreen)
                                            Text(
                                                text = "טוען לוח משחקים ותוצאות בזמן אמת...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SlateMutedText
                                            )
                                        }
                                    }
                                }
                            } else if (fixtures.isEmpty()) {
                                item {
                                    FootballEmptyHint(
                                        title = "אין משחקים בליגות שנבחרו ליום זה",
                                        subtitle = "נסה להחליף יום (אתמול / מחר) או להוסיף עוד ליגות בלשונית \"ליגות וקבוצות\"."
                                    )
                                }
                            } else {
                                leagues.forEach { (leagueTitle, leagueMatches) ->
                                    item(key = "hdr_$leagueTitle") {
                                        LeagueHeader(leagueTitle, leagueMatches.size, leagueMatches.count { it.isLive })
                                    }
                                    items(leagueMatches, key = { "fix_${it.eventId}" }) { fx ->
                                        val remKey = MatchReminderManager.reminderKey("fix_${fx.eventId}", fx.kickoffMs)
                                        val isReminded = remKey in scheduledReminderKeys
                                        val hideScore = antiSpoilerMode && fx.eventId !in revealedScoreIds
                                        FixtureMatchCard(
                                            modifier = fixtureFocus(fx.eventId),
                                            fixture = fx,
                                            followedTeams = followedTeams,
                                            hideScore = hideScore,
                                            isReminded = isReminded,
                                            broadcasterLabel = fixtureBroadcasters[fx.eventId],
                                            onRevealScore = { revealedScoreIds = revealedScoreIds + fx.eventId },
                                            onWatch = { onWatchFixture(fx) },
                                            onWatchFromStart = { openReplay(fx) },
                                            onToggleReminder = { onToggleFixtureReminder(fx) }
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            if (followedTeams.isEmpty()) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ObsidianSurfaceElevated)
                                            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "עדיין לא בחרת קבוצות למעקב",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PlatinumText,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "סמן את הקבוצות האהובות עליך (מכבי ת\"א, מכבי חיפה, ריאל מדריד, ארסנל ועוד) כדי לקבל לוח משחקים אישי בלחיצה אחת.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMutedText
                                        )
                                        Button(
                                            onClick = { selectTab(2) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = PitchGreen,
                                                contentColor = Color(0xFF04140D)
                                            ),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text("בחר ליגות וקבוצות", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (myTeamFixtures.isEmpty()) {
                                if (upcoming != null && upcoming.isEmpty()) {
                                    item {
                                        FootballEmptyHint(
                                            title = if (upcomingLoaded?.failed == true) "לא הצלחתי לטעון את המשחקים הקרובים"
                                            else "אין משחק בששת הימים הקרובים",
                                            subtitle = "אפשר לראות את כל המשחקים בלשונית \"משחקים\"."
                                        )
                                    }
                                } else {
                                    item(key = "next_title") {
                                        Text(
                                            text = if (upcoming == null) "מחפש את המשחקים הקרובים של הקבוצות שלך…"
                                            else "אין להן משחק ביום זה. המשחקים הבאים:",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SlateMutedText,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                        )
                                    }
                                    items(upcoming.orEmpty(), key = { "next_${it.eventId}" }) { fx ->
                                        FixtureMatchCard(
                                            modifier = fixtureFocus(fx.eventId),
                                            fixture = fx,
                                            followedTeams = followedTeams,
                                            hideScore = false,
                                            isReminded = MatchReminderManager.reminderKey("fix_${fx.eventId}", fx.kickoffMs) in scheduledReminderKeys,
                                            day = UpcomingFollowed.dayLabel(fx.kickoffMs, System.currentTimeMillis()),
                                            onRevealScore = {},
                                            onWatch = { onWatchFixture(fx) },
                                            onToggleReminder = { onToggleFixtureReminder(fx) }
                                        )
                                    }
                                }
                            } else {
                                items(myTeamFixtures, key = { "my_${it.eventId}" }) { fx ->
                                    val remKey = MatchReminderManager.reminderKey("fix_${fx.eventId}", fx.kickoffMs)
                                    val isReminded = remKey in scheduledReminderKeys
                                    val hideScore = antiSpoilerMode && fx.eventId !in revealedScoreIds
                                    FixtureMatchCard(
                                        modifier = fixtureFocus(fx.eventId),
                                        fixture = fx,
                                        followedTeams = followedTeams,
                                        hideScore = hideScore,
                                        isReminded = isReminded,
                                        broadcasterLabel = fixtureBroadcasters[fx.eventId],
                                        onRevealScore = { revealedScoreIds = revealedScoreIds + fx.eventId },
                                        onWatch = { onWatchFixture(fx) },
                                        onWatchFromStart = { openReplay(fx) },
                                        onToggleReminder = { onToggleFixtureReminder(fx) }
                                    )
                                }
                            }
                        }

                        2 -> {
                            item(key = "prefs_switches") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianSurfaceElevated)
                                        .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onSetAntiSpoilerMode(!antiSpoilerMode) }),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = "מצב מניעת ספוילרים",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PlatinumText,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "מסתיר תוצאות וגולים עד שתלחץ לחשיפה (מעולה לדיליי של שידורי IPTV)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMutedText
                                            )
                                        }
                                        Switch(
                                            checked = antiSpoilerMode,
                                            onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                            colors = luminaSwitchColors(
                                                checkedThumbColor = PlatinumText,
                                                checkedTrackColor = PitchGreen
                                            )
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onSetPreferIsraeliStreams(!preferIsraeliStreams) }),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = "העדפת ערוצים ישראליים 🇮🇱",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PlatinumText,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "מדורג גבוה יותר בבחירת שידור (ספורט 5, ספורט 1-4, ONE)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMutedText
                                            )
                                        }
                                        Switch(
                                            checked = preferIsraeliStreams,
                                            onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                            colors = luminaSwitchColors(
                                                checkedThumbColor = PlatinumText,
                                                checkedTrackColor = ElectricSapphire
                                            )
                                        )
                                    }
                                }
                            }

                            item(key = "leagues_picker") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianSurfaceElevated)
                                        .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "ליגות ותחרויות במעקב",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FootballDirectory.supportedLeagues.forEach { league ->
                                            val selected = league.slug in followedLeagues
                                            SelectableFollowChip(
                                                label = "${league.nameHe} (${league.countryTag})",
                                                selected = selected,
                                                accentColor = PitchGreen,
                                                onClick = { onToggleLeague(league.slug) }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "teams_picker") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianSurfaceElevated)
                                        .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "הקבוצות שלי",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FootballDirectory.popularTeams.forEach { team ->
                                            val selected = team.idKey in followedTeams
                                            SelectableFollowChip(
                                                label = team.nameHe,
                                                selected = selected,
                                                accentColor = CinemaGold,
                                                onClick = { onToggleTeam(team.idKey) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            if (sportsHub.sportsChannels.isEmpty()) {
                                item {
                                    FootballEmptyHint(
                                        title = "לא נמצאו ערוצי ספורט בקטלוג הפעיל",
                                        subtitle = "בדוק אם קטגוריית הספורט מוסתרת במנהל הקטגוריות."
                                    )
                                }
                            } else {
                                items(sportsHub.sportsChannels, key = { "ch_${it.uid}" }) { channel ->
                                    SportsChannelQuickRow(
                                        channel = channel,
                                        onClick = {
                                            onDismiss()
                                            onPlayChannel(channel, sportsChannelList)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One match as a compact score line, in the same style as the in-player match centre:
 * status on one side, both clubs (Hebrew names, club colour bars, crests) with their scores,
 * and the channel and actions on the other side. The whole row opens the stream.
 */
@Composable
private fun FixtureMatchCard(
    fixture: FootballFixture,
    followedTeams: Set<String>,
    hideScore: Boolean,
    isReminded: Boolean,
    broadcasterLabel: String? = null,
    /** For a match that is not on the shown day. */
    day: String? = null,
    onRevealScore: () -> Unit,
    onWatch: () -> Unit,
    onToggleReminder: () -> Unit,
    onWatchFromStart: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    val palette = remember(fixture.eventId, fixture.homeColor, fixture.awayColor) { paletteFor(fixture) }
    val shape = RoundedCornerShape(14.dp)
    val showScores = !fixture.isUpcoming && !hideScore
    // A match that ended has no live broadcast: its row leads to the archive too.
    val opensReplay = fixture.isFinished && fixture.kickoffMs > 0L
    val canRemind = fixture.isUpcoming && fixture.kickoffMs > System.currentTimeMillis()
    val homeFollowed = remember(fixture.eventId, followedTeams) {
        FootballDirectory.matchesFollowedTeam(fixture.copy(awayTeam = ""), followedTeams)
    }
    val awayFollowed = remember(fixture.eventId, followedTeams) {
        FootballDirectory.matchesFollowedTeam(fixture.copy(homeTeam = ""), followedTeams)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .luminaInteractive(shape = shape, tvScale = 1.02f, onClick = if (opensReplay) onWatchFromStart else onWatch)
            .background(ObsidianSurfaceElevated)
            .testTag("fixture_watch_${fixture.eventId}")
            // Says what a tap does: the play cue that said it is not on every phone row.
            .semantics {
                val label = when {
                    fixture.isLive -> "צפה בשידור חי"
                    opensReplay -> "מה פספסתי, או צפייה מההתחלה"
                    else -> "מצא שידור למשחק"
                }
                onClick(label = label, action = null)
            }
            .padding(horizontal = 12.dp, vertical = if (isTv) 10.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FixtureStatus(fixture, channel = if (isTv) null else broadcasterLabel, day = day, modifier = Modifier.width(if (isTv) 64.dp else 60.dp))

        Box(
            Modifier
                .width(1.dp)
                .height(if (isTv) 44.dp else 40.dp)
                .background(ObsidianGlassBorder)
        )

        Box(Modifier.weight(1f)) {
        Column(Modifier.widthIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FixtureTeamLine(
                name = fixture.homeNameHe,
                logoUrl = fixture.homeLogo,
                abbr = fixture.homeAbbr,
                color = palette.home,
                score = if (showScores) fixture.homeScore else "",
                followed = homeFollowed,
                winning = showScores && fixture.isFinished && (fixture.homeScore.toIntOrNull() ?: 0) > (fixture.awayScore.toIntOrNull() ?: 0),
                isTv = isTv
            )
            FixtureTeamLine(
                name = fixture.awayNameHe,
                logoUrl = fixture.awayLogo,
                abbr = fixture.awayAbbr,
                color = palette.away,
                score = if (showScores) fixture.awayScore else "",
                followed = awayFollowed,
                winning = showScores && fixture.isFinished && (fixture.awayScore.toIntOrNull() ?: 0) > (fixture.homeScore.toIntOrNull() ?: 0),
                isTv = isTv
            )
        }
        }

        if (hideScore && !fixture.isUpcoming) {
            RowAction(
                icon = Icons.Filled.Visibility,
                description = "הצג תוצאה",
                tint = CinemaGold,
                onClick = onRevealScore
            )
        }

        // Fixed-width channel slot so the score column lines up on every row (TV). On phones the
        // channel goes under the match status to leave room for club names.
        if (isTv) Box(Modifier.width(150.dp)) {
            if (!broadcasterLabel.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = null,
                        tint = SlateMutedText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = broadcasterLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Live or just played: replay it from kickoff from the archive, scores hidden.
        val canReplay = !fixture.isUpcoming && fixture.kickoffMs > 0L
        if (canReplay) {
            RowAction(
                icon = Icons.Filled.Replay,
                description = "מה פספסתי, או צפייה מההתחלה",
                tint = PlatinumText,
                onClick = onWatchFromStart
            )
        }

        if (canRemind) {
            RowAction(
                icon = if (isReminded) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                description = if (isReminded) "בטל תזכורת" else "תזכורת למשחק",
                tint = if (isReminded) CinemaGold else PlatinumText,
                onClick = onToggleReminder
            )
        }

        // Watch cue: filled for a live match, quiet otherwise. The row itself is the button.
        // On a phone it gives its width to the club names when the replay button is there.
        if (isTv || !canReplay) Box(
            modifier = Modifier
                .size(if (isTv) 38.dp else 34.dp)
                .clip(CircleShape)
                .background(if (fixture.isLive) PlatinumText else ObsidianSurfaceHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = when {
                    fixture.isLive -> "צפה בשידור חי"
                    // The replay button beside it already says it.
                    opensReplay -> null
                    else -> "מצא שידור למשחק"
                },
                tint = if (fixture.isLive) ObsidianCanvas else PlatinumText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FixtureStatus(fixture: FootballFixture, channel: String? = null, day: String? = null, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            fixture.isLive -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(LiveCrimson))
                    val minute = fixture.statusDetail.ifBlank { "חי" }
                    Text(
                        text = ltr(minute),
                        style = NumberStyle,
                        // Stoppage time in extra time ("120'+3'") is too wide for the 60dp column at 14sp.
                        fontSize = if (minute.length > 4) 12.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LiveCrimsonText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            fixture.isFinished -> {
                Text(
                    text = "סיום",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateMutedText
                )
            }
            else -> {
                if (day != null) {
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMutedText,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = if (fixture.kickoffMs > 0L) ltr(formatKickoff(fixture.kickoffMs)) else "בהמשך",
                    style = NumberStyle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PlatinumText,
                    maxLines = 1
                )
            }
        }
        if (!channel.isNullOrBlank()) {
            Text(
                text = channel,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FixtureTeamLine(
    name: String,
    logoUrl: String,
    abbr: String,
    color: Color,
    score: String,
    followed: Boolean,
    winning: Boolean,
    isTv: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(width = 3.dp, height = if (isTv) 18.dp else 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Crest(name = name, logoUrl = logoUrl, color = color, size = if (isTv) 22.dp else 20.dp, abbr = abbr)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = name,
                style = if (isTv) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = PlatinumText,
                fontWeight = if (winning) FontWeight.Bold else FontWeight.Medium,
                // A phone row is narrow: a long club name wraps instead of losing its end.
                maxLines = if (isTv) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (followed) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "קבוצה שאתה עוקב אחריה",
                    tint = CinemaGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        // Fixed-width score column so both scores line up under each other.
        // A hidden score leaves its width to the name on a phone.
        if (isTv || score.isNotEmpty()) {
            Text(
                text = score,
                style = NumberStyle,
                fontSize = if (isTv) 18.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                color = PlatinumText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                // Min width keeps the column aligned; "10" at a large font may grow it instead of wrapping.
                modifier = Modifier.widthIn(min = if (isTv) 28.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun RowAction(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .phoneTouchTarget()
            .size(36.dp)
            .luminaInteractive(shape = CircleShape, onClick = onClick)
            .background(ObsidianSurfaceHighest),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun TeamBadgeColumn(
    name: String,
    logoUrl: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(ObsidianCanvas),
            contentAlignment = Alignment.Center
        ) {
            if (logoUrl.isNotBlank()) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.SportsSoccer,
                    contentDescription = null,
                    tint = SlateMutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = PlatinumText,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LeagueHeader(title: String, count: Int, liveCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (liveCount > 0) "$count משחקים • $liveCount בשידור חי" else "$count משחקים",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(ObsidianGlassBorder)
        )
    }
}

@Composable
private fun DayOffsetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ElectricSapphire else ObsidianSurfaceHighest,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) ElectricSapphire else ObsidianGlassBorder),
        modifier = Modifier.luminaInteractive(shape = RoundedCornerShape(10.dp), onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else PlatinumText,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SelectableFollowChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.22f) else ObsidianCanvas,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selected) accentColor else ObsidianGlassBorder),
        modifier = Modifier.luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) PlatinumText else SlateMutedText,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/**
 * Smart Ranked Stream Picker shown when tapping a football match that has multiple candidate
 * streams in the user's IPTV catalog. Selecting any stream launches the player AND loads all
 * remaining candidates as 1-tap Backup Streams!
 */
@Composable
fun MatchStreamPickerDialog(
    resolution: MatchStreamResolution,
    onSelectChannel: (CachedChannelEntity) -> Unit,
    onDismiss: () -> Unit,
    /** Choosing where a past match is in the archive, not what to watch live. */
    fromArchive: Boolean = false
) {
    // TV: the remote starts on the best candidate, or on "close" when there is none.
    val firstUid = resolution.candidates.firstOrNull()?.channel?.uid
    val initialFocus = rememberTvInitialFocus(firstUid)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(initialFocus.container)
                .background(ObsidianCanvas.copy(alpha = 0.85f))
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.8f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, PitchGreen.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsSoccer,
                        contentDescription = null,
                        tint = PitchGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${Bidi.isolate(resolution.fixture.homeNameHe)} נגד ${Bidi.isolate(resolution.fixture.awayNameHe)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (fromArchive) {
                                "לא זיהיתי איפה המשחק שודר. בחר את הערוץ, והוא ינוגן מהארכיון"
                            } else if (resolution.exactBroadcasterLabelHe.isNotBlank()) {
                                "זוהה בלוח השידורים: ${Bidi.isolate(resolution.exactBroadcasterLabelHe)} • שאר המקורות כגיבוי"
                            } else {
                                "בחר ערוץ לשידור • שאר הערוצים ייטענו כגיבוי בנגן"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (resolution.exactBroadcasterLabelHe.isNotBlank()) PitchGreen else SlateMutedText,
                            maxLines = 2
                        )
                    }
                    Surface(
                        color = ObsidianSurfaceHighest,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("stream_picker_close")
                            .then(if (firstUid == null) Modifier.focusRequester(initialFocus.requester) else Modifier)
                            .luminaInteractive(shape = CircleShape, onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "סגור",
                                tint = PlatinumText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (resolution.candidates.isEmpty()) {
                        item {
                            FootballEmptyHint(
                                title = "לא נמצאו ערוצי ספורט מתאימים ברשימה",
                                subtitle = "ודא שיש לך פלייליסט פעיל עם ערוצי ספורט לא מוסתרים."
                            )
                        }
                    } else {
                        items(resolution.candidates, key = { "cand_${it.channel.uid}" }) { cand ->
                            RankedCandidateRow(
                                modifier = if (cand.channel.uid == firstUid) Modifier.focusRequester(initialFocus.requester) else Modifier,
                                candidate = cand,
                                onClick = { onSelectChannel(cand.channel) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedCandidateRow(
    candidate: RankedStreamCandidate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.02f,
                unfocusedBorderColor = if (candidate.isExactEpgMatch) PitchGreen.copy(alpha = 0.6f) else ObsidianGlassBorder,
                onClick = onClick
            )
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianCanvas),
            contentAlignment = Alignment.Center
        ) {
            if (candidate.channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = candidate.channel.logoUrl,
                    contentDescription = candidate.channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.SportsSoccer,
                    contentDescription = null,
                    tint = PitchGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = candidate.channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (candidate.pickedLastTime) {
                Text(
                    text = "בחרת בו בפעם הקודמת",
                    style = MaterialTheme.typography.labelSmall,
                    color = PlatinumText,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = candidate.matchReasonHe,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (candidate.isExactEpgMatch) PitchGreen else SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (candidate.isIsraeli) {
                    Text(
                        text = "🇮🇱",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (candidate.qualityTag.isNotBlank()) {
                    Surface(
                        color = ElectricSapphire.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = candidate.qualityTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricSapphire,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        Surface(
            color = if (candidate.isExactEpgMatch) PitchGreen else ElectricSapphire,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "נגן ערוץ",
                    tint = if (candidate.isExactEpgMatch) Color(0xFF04140D) else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SportsChannelQuickRow(
    channel: CachedChannelEntity,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianCanvas),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.SportsSoccer,
                    contentDescription = null,
                    tint = PitchGreen,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = channel.categoryName,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "נגן ערוץ",
            tint = ElectricSapphire,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FootballEmptyHint(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PlatinumText
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = SlateMutedText
        )
    }
}

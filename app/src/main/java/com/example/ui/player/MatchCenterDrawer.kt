package com.example.ui.player

import androidx.compose.ui.unit.TextUnit
import com.example.ui.components.phoneTouchTarget
import com.example.ui.theme.EaseOutStrong
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import kotlinx.coroutines.Job
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.football.FootballApiClient
import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.FixtureWatchTarget
import com.example.data.football.LineupLayout
import com.example.data.football.LineupPlayer
import com.example.data.football.MatchStatRow
import com.example.data.football.MatchTimelineEvent
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.FocusGlowRing
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.ui.theme.SubtleDivider
import kotlinx.coroutines.launch

internal val PitchDark = Color(0xFF173A26)
internal val PitchLight = Color(0xFF1B4330)
private val CardYellow = Color(0xFFFACC15)
private val CardRed = Color(0xFFEF4444)
private val SubIn = Color(0xFF34D399)

/** Tabular figures so scores and minutes don't jump around as they change. */
internal val NumberStyle = TextStyle(fontFamily = OutfitFontFamily, fontFeatureSettings = "tnum")

/** Small fixed sizes in the match centre, +2sp on TV like the theme's own TV text bump. */
@Composable
internal fun matchSp(base: Int): TextUnit = if (LocalIsTvMode.current) (base + 2).sp else base.sp

/** The two clubs' colours, made readable on the dark panel and kept apart from each other. */
internal data class TeamPalette(val home: Color, val away: Color)

private fun parseHex(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return null
    return clean.toLongOrNull(16)?.let { Color(0xFF000000 or it) }
}

private fun readable(hex: String, alt: String, fallback: Color): Color {
    val main = parseHex(hex) ?: parseHex(alt) ?: return fallback
    if (main.luminance() >= 0.07f) return main
    // Black kits (Juventus, Newcastle) read as white on a dark panel, like on a TV score bug.
    return Color(0xFFE8EBF0)
}

private fun colorDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return dr * dr + dg * dg + db * db
}

internal fun paletteFor(fx: FootballFixture?): TeamPalette {
    if (fx == null) return TeamPalette(Color(0xFF34D399), ElectricSapphire)
    val home = readable(fx.homeColor, fx.homeAltColor, Color(0xFF34D399))
    var away = readable(fx.awayColor, fx.awayAltColor, ElectricSapphire)
    if (colorDistance(home, away) < 0.08f) {
        val alt = parseHex(fx.awayAltColor)?.takeIf { it.luminance() >= 0.07f && colorDistance(home, it) >= 0.08f }
        away = alt ?: if (colorDistance(home, ElectricSapphire) >= 0.08f) ElectricSapphire else CinemaGold
    }
    return TeamPalette(home, away)
}

internal fun onColor(bg: Color): Color = if (bg.luminance() > 0.45f) Color(0xFF0B1020) else Color.White

internal fun formatKickoff(kickoffMs: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(kickoffMs))

private fun statusLabel(fx: FootballFixture): String = when {
    fx.isLive -> fx.statusDetail.ifBlank { "חי" }
    fx.isFinished -> fx.statusDetail.ifBlank { "סיום" }
    else -> formatKickoff(fx.kickoffMs)
}

/** Keeps Latin names and minutes like 81' in left-to-right order inside the RTL layout. */
internal fun ltr(text: String): String = "\u2066$text\u2069"

/** "Jeff Ekhator" -> "Ekhator", for compact scorer lines and pitch labels. */
private fun surname(name: String): String {
    val parts = name.trim().split(' ').filter { it.isNotBlank() }
    return if (parts.size <= 1) name.trim() else parts.drop(1).joinToString(" ")
}

/**
 * In-player match centre: score, stats, events, lineups and other matches. A bottom sheet on
 * portrait phones (video stays visible above) and a side panel on landscape and TV.
 */
@Composable
fun PlayerMatchStatsDrawer(
    isPortrait: Boolean,
    liveFixtures: List<FootballFixture>,
    activeFixture: FootballFixture?,
    details: FootballMatchDetails?,
    loading: Boolean,
    antiSpoilerMode: Boolean,
    onToggleAntiSpoilerMode: (Boolean) -> Unit = {},
    onSelectFixture: (FootballFixture) -> Unit,
    onRefresh: () -> Unit,
    onSwitchToParallelFixture: (FootballFixture) -> Unit,
    onAddParallelToMultiView: (FootballFixture) -> Unit,
    onClose: () -> Unit,
    suggestedFixtureIds: List<String> = emptyList(),
    initialTab: Int = 0,
    watchTarget: FixtureWatchTarget? = null,
    onWatchShownFixture: () -> Unit = {}
) {
    // 0 = stats, 1 = events, 2 = lineups, 3 = table, 4 = other matches
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var lineupHomeSide by remember { mutableStateOf(true) }
    var showPicker by remember { mutableStateOf(false) }
    val isTv = LocalIsTvMode.current
    var revealed by remember(activeFixture?.eventId, antiSpoilerMode) { mutableStateOf(!antiSpoilerMode) }

    val fixture = activeFixture?.let { fx -> details?.fixture?.takeIf { it.eventId == fx.eventId } ?: fx }
    val matchDetails = details?.takeIf { it.fixture.eventId == fixture?.eventId }
    val palette = remember(fixture?.eventId, fixture?.homeColor, fixture?.awayColor) { paletteFor(fixture) }
    val otherLive = remember(liveFixtures, fixture?.eventId) {
        liveFixtures.filter { it.isLive && it.eventId != fixture?.eventId }
    }

    // TV remote: the drawer takes the focus when it opens (on the selected tab, or on the close
    // button while the match picker shows), so the first press on the remote works.
    val tabFocusRequester = remember { FocusRequester() }
    val closeFocusRequester = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (!isTv) return@LaunchedEffect
        withFrameNanos { }
        if (runCatching { tabFocusRequester.requestFocus() }.isFailure) {
            runCatching { closeFocusRequester.requestFocus() }
        }
    }
    // Picking a match removes the list item that had the focus, so the remote went dead until
    // the drawer was reopened. Put the focus back on the tabs whenever the shown match changes
    // or the match list closes.
    var lastShownMatch by remember { mutableStateOf<Pair<String?, Boolean>?>(null) }
    LaunchedEffect(isTv, showPicker, activeFixture?.eventId) {
        if (!isTv) return@LaunchedEffect
        val shown = activeFixture?.eventId to showPicker
        val previous = lastShownMatch
        lastShownMatch = shown
        if (previous == null || showPicker || activeFixture == null) return@LaunchedEffect
        withFrameNanos { }
        if (runCatching { tabFocusRequester.requestFocus() }.isFailure) {
            runCatching { closeFocusRequester.requestFocus() }
        }
    }

    // Stats, events, lineups and the table are mostly text with few or no buttons, so the
    // remote had nothing to move to and could not scroll them. On TV the list itself takes
    // the focus there and the arrows scroll it; OK steps into its buttons (shot map filter,
    // home/away switch).
    val listState = rememberLazyListState()
    val readingPane = isTv && fixture != null && !showPicker && selectedTab in 0..3
    var paneFocused by remember { mutableStateOf(false) }
    val paneFocusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    // Quick presses add up: each press adds a step to what is still left to scroll, instead of
    // cancelling the running animation and losing the rest of its distance.
    val pendingScroll = remember { floatArrayOf(0f) }
    val scrollJob = remember { arrayOfNulls<Job>(1) }
    fun scrollPane(down: Boolean): Boolean {
        val canScroll = if (down) listState.canScrollForward else listState.canScrollBackward
        if (!canScroll) return false
        val step = listState.layoutInfo.viewportSize.height * 0.6f
        pendingScroll[0] += if (down) step else -step
        scrollJob[0]?.cancel()
        val job = scope.launch {
            try {
                listState.scroll {
                    val total = pendingScroll[0]
                    var prev = 0f
                    animate(0f, total, animationSpec = tween(180, easing = EaseOutStrong)) { v, _ ->
                        val consumed = scrollBy(v - prev)
                        pendingScroll[0] -= consumed
                        prev = v
                    }
                }
            } finally {
                // Finished, or stopped by anything other than our own next press (a finger drag,
                // a bring-into-view scroll): drop the leftover so it never adds to a later step.
                if (scrollJob[0] === coroutineContext[Job]) pendingScroll[0] = 0f
            }
        }
        scrollJob[0] = job
        return true
    }

    val shape = if (isPortrait) RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    else RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    val panelModifier = if (isPortrait) {
        Modifier.fillMaxWidth().fillMaxHeight(0.64f)
    } else {
        Modifier.width(if (isTv) 460.dp else 390.dp).fillMaxHeight()
    }

    Column(
        modifier = panelModifier
            .clip(shape)
            .background(ObsidianSurface.copy(alpha = 0.97f))
            .border(1.dp, ObsidianGlassBorder, shape)
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DrawerTopBar(
            title = fixture?.leagueNameHe?.takeIf { it.isNotBlank() } ?: "מרכז המשחק",
            canSwitch = fixture != null && liveFixtures.size > 1,
            pickerOpen = showPicker,
            antiSpoilerMode = antiSpoilerMode,
            loading = loading,
            onTogglePicker = { showPicker = !showPicker },
            onToggleSpoilers = { onToggleAntiSpoilerMode(!antiSpoilerMode) },
            onRefresh = onRefresh,
            onClose = onClose,
            closeFocusRequester = closeFocusRequester
        )

        if (fixture != null && !showPicker) {
            ScoreBug(
                fixture = fixture,
                events = matchDetails?.events.orEmpty(),
                palette = palette,
                revealed = revealed,
                spoilerGuard = antiSpoilerMode,
                compact = isPortrait || selectedTab == 2,
                onReveal = { revealed = !revealed }
            )
            // Browsing another match's stats never changes the stream; this button does, on request.
            watchTarget?.takeIf { it.eventId == fixture.eventId }?.let { target ->
                WatchMatchButton(channelLabel = target.labelHe, onClick = onWatchShownFixture)
            }
            DrawerTabs(
                selected = selectedTab,
                selectedFocusRequester = tabFocusRequester,
                labels = listOf("נתונים", "אירועים", "הרכבים", "טבלה", if (otherLive.isEmpty()) "משחקים" else "משחקים ${otherLive.size}"),
                onSelect = { selectedTab = it }
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (readingPane) {
                        Modifier
                            .focusRequester(paneFocusRequester)
                            .onFocusChanged { paneFocused = it.isFocused }
                            .border(
                                width = 2.dp,
                                color = if (paneFocused) FocusGlowRing.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .onKeyEvent { ev ->
                                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                                when (ev.key) {
                                    Key.DirectionDown -> when {
                                        paneFocused -> scrollPane(down = true)
                                        // A button inside the list: go to the next one, or
                                        // past the last one, keep reading downward.
                                        focusManager.moveFocus(FocusDirection.Down) -> true
                                        listState.canScrollForward -> {
                                            runCatching { paneFocusRequester.requestFocus() }
                                            scrollPane(down = true)
                                        }
                                        else -> false
                                    }
                                    Key.DirectionUp -> if (paneFocused) scrollPane(down = false) else false
                                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter ->
                                        if (paneFocused) {
                                            focusManager.moveFocus(FocusDirection.Next)
                                            true
                                        } else false
                                    else -> false
                                }
                            }
                            .focusable()
                    } else Modifier
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            when {
                fixture == null || showPicker -> matchPicker(
                    fixtures = liveFixtures,
                    suggestedIds = suggestedFixtureIds,
                    selectedId = fixture?.eventId,
                    detected = fixture != null,
                    hideScores = antiSpoilerMode,
                    onPick = {
                        showPicker = false
                        onSelectFixture(it)
                    }
                )

                selectedTab == 0 -> statsTab(fixture, matchDetails, loading, palette, revealed)
                selectedTab == 1 -> eventsTab(fixture, matchDetails, palette, revealed) { revealed = true }
                selectedTab == 2 -> lineupsTab(
                    fixture = fixture,
                    details = matchDetails,
                    palette = palette,
                    homeSide = lineupHomeSide,
                    revealed = revealed,
                    onSide = { lineupHomeSide = it }
                )
                selectedTab == 3 -> tableTab(fixture, matchDetails, palette, loading, revealed)
                else -> otherMatchesTab(
                    fixtures = otherLive,
                    hideScores = !revealed,
                    onJump = onSwitchToParallelFixture,
                    onSplit = onAddParallelToMultiView
                )
            }
        }
    }
}

@Composable
private fun DrawerTopBar(
    title: String,
    canSwitch: Boolean,
    pickerOpen: Boolean,
    antiSpoilerMode: Boolean,
    loading: Boolean,
    onTogglePicker: () -> Unit,
    onToggleSpoilers: () -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    closeFocusRequester: FocusRequester? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = SlateMutedText,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (canSwitch) {
            TopBarIcon(Icons.Filled.SwapHoriz, "החלף משחק", selected = pickerOpen, onClick = onTogglePicker)
        }
        TopBarIcon(
            icon = if (antiSpoilerMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            description = if (antiSpoilerMode) "כבה הסתרת תוצאות" else "הסתר תוצאות",
            selected = antiSpoilerMode,
            selectedTint = CinemaGold,
            modifier = Modifier.testTag("player_drawer_toggle_anti_spoiler"),
            onClick = onToggleSpoilers
        )
        TopBarIcon(Icons.Filled.Refresh, "רענן", loading = loading, onClick = onRefresh)
        TopBarIcon(
            Icons.Filled.Close,
            "סגור",
            modifier = Modifier
                .testTag("player_stats_drawer_close")
                .then(if (closeFocusRequester != null) Modifier.focusRequester(closeFocusRequester) else Modifier),
            onClick = onClose
        )
    }
}

@Composable
private fun TopBarIcon(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectedTint: Color = PlatinumText,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    Box(
        modifier = modifier
            .size(if (isTv) 40.dp else 36.dp)
            .luminaInteractive(shape = CircleShape, onClick = onClick)
            .background(if (selected) selectedTint.copy(alpha = 0.16f) else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SlateMutedText)
        } else {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (selected) selectedTint else SlateMutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Score bug

@Composable
private fun ScoreBug(
    fixture: FootballFixture,
    events: List<MatchTimelineEvent>,
    palette: TeamPalette,
    revealed: Boolean,
    spoilerGuard: Boolean,
    compact: Boolean,
    onReveal: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                // Each club's colour glows faintly from its own side (home on the right in RTL).
                Brush.horizontalGradient(
                    listOf(palette.away.copy(alpha = 0.16f), ObsidianCanvas, ObsidianCanvas, palette.home.copy(alpha = 0.16f))
                )
            )
            .border(1.dp, ObsidianGlassBorder, shape)
            .padding(horizontal = 12.dp, vertical = if (isTv) 14.dp else if (compact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamBadgeColumn(fixture.homeNameHe, fixture.homeLogo, palette.home, Modifier.weight(1f), fixture.homeAbbr, compact)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(min = 112.dp)
                    .let { if (spoilerGuard && !fixture.isUpcoming) it.luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onReveal) else it }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                if (fixture.isUpcoming) {
                    Text(
                        text = formatKickoff(fixture.kickoffMs),
                        style = NumberStyle,
                        fontSize = if (isTv) 34.sp else 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = PlatinumText
                    )
                } else if (!revealed) {
                    Text(
                        text = "הצג תוצאה",
                        style = MaterialTheme.typography.labelLarge,
                        color = CinemaGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                } else {
                    // In RTL the first child sits on the right, under the home team.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreDigit(fixture.homeScore, isTv)
                        Text(
                            text = "–",
                            style = NumberStyle,
                            fontSize = if (isTv) 34.sp else 30.sp,
                            color = SlateMutedText,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        ScoreDigit(fixture.awayScore, isTv)
                    }
                }
                Spacer(Modifier.height(4.dp))
                StatusPill(fixture)
            }
            TeamBadgeColumn(fixture.awayNameHe, fixture.awayLogo, palette.away, Modifier.weight(1f), fixture.awayAbbr, compact)
        }

        if (revealed && !compact) {
            val goals = events.filter { it.type == "GOAL" }
            if (goals.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ScorerList(goals.filter { it.isHomeTeam }, Modifier.weight(1f), TextAlign.Start)
                    Icon(
                        Icons.Filled.SportsSoccer,
                        contentDescription = null,
                        tint = SlateMutedText.copy(alpha = 0.6f),
                        modifier = Modifier.size(14.dp).padding(top = 1.dp)
                    )
                    ScorerList(goals.filter { !it.isHomeTeam }, Modifier.weight(1f), TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun ScoreDigit(value: String, isTv: Boolean) {
    Text(
        text = value,
        style = NumberStyle,
        fontSize = if (isTv) 44.sp else 38.sp,
        lineHeight = if (isTv) 46.sp else 40.sp,
        fontWeight = FontWeight.Bold,
        color = PlatinumText
    )
}

/** "Ekhator 1', 53'" lines under each team, like a broadcast score caption. */
@Composable
private fun ScorerList(goals: List<MatchTimelineEvent>, modifier: Modifier, align: TextAlign) {
    val lines = goals
        .sortedBy { it.clockSeconds }
        .groupBy { it.playerName }
        .map { (player, list) ->
            val minutes = list.joinToString(", ") { ev ->
                ev.minute + when {
                    ev.isPenalty -> " (פנ׳)"
                    ev.isOwnGoal -> " (ע׳)"
                    else -> ""
                }
            }
            ltr("${surname(player)} $minutes")
        }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.labelMedium,
                color = SlateMutedText,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TeamBadgeColumn(name: String, logoUrl: String, color: Color, modifier: Modifier, abbr: String = "", compact: Boolean = false) {
    val isTv = LocalIsTvMode.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Crest(name, logoUrl, color, if (isTv) 52.dp else if (compact) 38.dp else 46.dp, abbr)
        Text(
            text = name,
            style = if (isTv) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            color = PlatinumText,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            Modifier
                .width(22.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
    }
}

/** Initials on a badge without a crest image: a light tint of the club colour, readable on [crestFill]. */
internal fun crestTextColor(club: Color): Color = lerp(club, Color.White, 0.65f)

internal fun crestFill(club: Color): Color = club.copy(alpha = 0.28f)

/** The provider's abbreviation, else the first letters of two words, or two letters of a single word. */
internal fun crestInitials(name: String, abbr: String = ""): String {
    if (abbr.isNotBlank()) return abbr
    val words = name.trim().split(' ').filter { it.isNotBlank() }
    return if (words.size == 1) words[0].filter { it.isLetterOrDigit() }.take(2) else words.take(2).joinToString("") { it.take(1) }
}

@Composable
internal fun Crest(name: String, logoUrl: String, color: Color, size: Dp, abbr: String = "") {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (logoUrl.isBlank()) crestFill(color) else Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size * 0.74f)
            )
        } else {
            // A list badge is too small for a three-letter abbreviation.
            val initials = crestInitials(name, if (size < 32.dp) "" else abbr)
            // Sized from the badge, not the font setting, so the letters always fit the circle.
            val textSize = with(LocalDensity.current) { (size * if (initials.length > 2) 0.34f else 0.45f).toSp() }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontSize = textSize,
                lineHeight = textSize,
                color = crestTextColor(color),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StatusPill(fixture: FootballFixture) {
    val label = when {
        fixture.isLive -> fixture.statusDetail.ifBlank { "חי" }
        fixture.isFinished -> fixture.statusDetail.ifBlank { "סיום" }
        else -> "טרם החל"
    }
    val bg = if (fixture.isLive) LiveCrimson.copy(alpha = 0.16f) else ObsidianSurfaceHighest
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (fixture.isLive) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(LiveCrimson))
        }
        Text(
            text = ltr(label),
            style = NumberStyle,
            fontSize = matchSp(13),
            color = if (fixture.isLive) LiveCrimsonText else SlateMutedText,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DrawerTabs(
    selected: Int,
    labels: List<String>,
    selectedFocusRequester: FocusRequester? = null,
    onSelect: (Int) -> Unit
) {
    val isTv = LocalIsTvMode.current
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                val isSelected = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (isSelected && selectedFocusRequester != null) {
                                Modifier.focusRequester(selectedFocusRequester)
                            } else Modifier
                        )
                        .luminaInteractive(shape = RoundedCornerShape(10.dp), tvScale = 1.02f, onClick = { onSelect(index) })
                        .padding(top = if (isTv) 8.dp else 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) PlatinumText else SlateMutedText,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(7.dp))
                    Box(
                        Modifier
                            .width(28.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isSelected) PlatinumText else Color.Transparent)
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SubtleDivider))
    }
}

// ---------------------------------------------------------------------------------------------
// Stats

private fun LazyListScope.statsTab(fixture: FootballFixture, details: FootballMatchDetails?, loading: Boolean, palette: TeamPalette, revealed: Boolean) {
    val stats = details?.stats.orEmpty()
    val extras = details?.extras
    if (revealed && extras != null && extras.pressure.isNotEmpty()) {
        item(key = "momentum") { MomentumBlock(extras.pressure, palette) }
    }
    if (stats.isEmpty()) {
        item {
            if (loading) LoadingBlock()
            else HintBlock("הנתונים יופיעו כשהמשחק יתחיל", "החזקת כדור, בעיטות וקרנות מתעדכנים כל חצי דקה.")
        }
        return
    }
    val possession = stats.firstOrNull { it.labelHe == FootballApiClient.STAT_POSSESSION }
    if (possession != null) {
        item(key = "possession") { PossessionBlock(possession, palette) }
    }
    if (revealed && extras != null && extras.shots.isNotEmpty()) {
        item(key = "shotmap") { ShotMapBlock(extras.shots, palette, fixture.homeNameHe, fixture.awayNameHe) }
    }
    items(stats.filter { it !== possession }, key = { "stat_${it.labelHe}" }) { row ->
        StatRow(row, palette)
    }
}

@Composable
private fun PossessionBlock(row: MatchStatRow, palette: TeamPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(row.homeValue, style = NumberStyle, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.home)
            Text(
                text = row.labelHe,
                style = MaterialTheme.typography.labelLarge,
                color = SlateMutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(bottom = 4.dp)
            )
            Text(row.awayValue, style = NumberStyle, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = palette.away)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            Box(Modifier.fillMaxHeight().weight(row.homeFraction.coerceIn(0.02f, 0.98f)).background(palette.home))
            Spacer(Modifier.width(3.dp))
            Box(Modifier.fillMaxHeight().weight((1f - row.homeFraction).coerceIn(0.02f, 0.98f)).background(palette.away))
        }
    }
}

@Composable
private fun StatRow(row: MatchStatRow, palette: TeamPalette) {
    val homeLeads = row.homeFraction > 0.5f
    val awayLeads = row.homeFraction < 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatValue(row.homeValue, palette.home, homeLeads)
            Text(
                text = row.labelHe,
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumText.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            StatValue(row.awayValue, palette.away, awayLeads)
        }
        // Two bars that grow outwards from the middle, each in its club's colour.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HalfBar(row.homeFraction, palette.home, homeLeads, growsTowardEnd = false, modifier = Modifier.weight(1f))
            HalfBar(1f - row.homeFraction, palette.away, awayLeads, growsTowardEnd = true, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatValue(value: String, color: Color, leads: Boolean) {
    Box(
        modifier = Modifier
            .widthIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (leads) color else Color.Transparent)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value,
            style = NumberStyle,
            fontSize = 15.sp,
            fontWeight = if (leads) FontWeight.Bold else FontWeight.Medium,
            color = if (leads) onColor(color) else PlatinumText.copy(alpha = 0.8f)
        )
    }
}

/**
 * Half of a stat bar. In RTL the home half is on the right and fills from the middle (its end
 * edge) to the right; the away half fills from the middle (its start edge) to the left.
 */
@Composable
private fun HalfBar(fraction: Float, color: Color, leads: Boolean, growsTowardEnd: Boolean, modifier: Modifier) {
    Box(
        modifier = modifier
            .height(5.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(ObsidianSurfaceHighest),
        contentAlignment = if (growsTowardEnd) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(2.dp))
                .background(if (leads) color else color.copy(alpha = 0.45f))
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Events

private fun LazyListScope.eventsTab(
    fixture: FootballFixture,
    details: FootballMatchDetails?,
    palette: TeamPalette,
    revealed: Boolean,
    onReveal: () -> Unit
) {
    if (!revealed) {
        item { SpoilerBlock(onReveal) }
        return
    }
    val events = details?.events.orEmpty()
    if (events.isEmpty()) {
        item { HintBlock("עוד אין אירועים", "שערים, כרטיסים וחילופים יופיעו כאן ברגע שיקרו.") }
        return
    }
    // Running score after each goal, computed oldest to newest.
    val scoreAfter = HashMap<MatchTimelineEvent, String>()
    var h = 0
    var a = 0
    events.sortedBy { it.clockSeconds }.forEach { ev ->
        if (ev.type == "GOAL") {
            if (ev.isHomeTeam) h++ else a++
            scoreAfter[ev] = "$a–$h" // shown left to right: away on the left, home on the right
        }
    }
    if (fixture.isFinished) item(key = "ev_end") { TimelineMarker("סיום המשחק") }
    var shownHalfTime = false
    events.forEachIndexed { index, ev ->
        val firstHalf = if (ev.period > 0) ev.period == 1 else ev.clockSeconds < 45 * 60
        if (firstHalf && !shownHalfTime && events.take(index).any { prev ->
                if (prev.period > 0) prev.period >= 2 else prev.clockSeconds >= 45 * 60
            }
        ) {
            shownHalfTime = true
            item(key = "ev_ht") { TimelineMarker("מחצית") }
        }
        item(key = "ev_$index") { EventRow(ev, scoreAfter[ev], palette) }
    }
    item(key = "ev_ko") { TimelineMarker("שריקת פתיחה") }
}

@Composable
private fun TimelineMarker(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(SubtleDivider))
        Text(label, style = MaterialTheme.typography.labelMedium, color = SlateMutedText, fontWeight = FontWeight.SemiBold)
        Box(Modifier.weight(1f).height(1.dp).background(SubtleDivider))
    }
}

/** One event: home events on the right half, away on the left, the minute in the middle. */
@Composable
private fun EventRow(ev: MatchTimelineEvent, scoreAfter: String?, palette: TeamPalette) {
    val isGoal = ev.type == "GOAL"
    val teamColor = if (ev.isHomeTeam) palette.home else palette.away
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isGoal) teamColor.copy(alpha = 0.10f) else Color.Transparent)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (ev.isHomeTeam) EventContent(ev, alignEnd = true)
        }
        Column(
            modifier = Modifier.width(64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EventIcon(ev)
            Text(
                text = ltr(ev.minute.ifBlank { "—" }),
                style = NumberStyle,
                fontSize = matchSp(13),
                fontWeight = FontWeight.SemiBold,
                color = SlateMutedText
            )
            if (scoreAfter != null) {
                Text(
                    text = "⁦$scoreAfter⁩",
                    style = NumberStyle,
                    fontSize = matchSp(13),
                    fontWeight = FontWeight.Bold,
                    color = PlatinumText
                )
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (!ev.isHomeTeam) EventContent(ev, alignEnd = false)
        }
    }
}

@Composable
private fun EventContent(ev: MatchTimelineEvent, alignEnd: Boolean) {
    val align = if (alignEnd) TextAlign.End else TextAlign.Start
    val horizontal = if (alignEnd) Alignment.End else Alignment.Start
    Column(horizontalAlignment = horizontal, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (ev.type == "SUB") {
            SubLine(Icons.Filled.ArrowUpward, SubIn, ev.playerName, align, primary = true, alignEnd = alignEnd)
            if (ev.secondaryPlayer.isNotBlank()) {
                SubLine(Icons.Filled.ArrowDownward, CardRed, ev.secondaryPlayer, align, primary = false, alignEnd = alignEnd)
            }
        } else {
            Text(
                text = ev.playerName,
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumText,
                fontWeight = if (ev.type == "GOAL") FontWeight.Bold else FontWeight.Medium,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val note = when {
                ev.type == "GOAL" && ev.isOwnGoal -> "שער עצמי"
                ev.type == "GOAL" && ev.isPenalty -> "פנדל"
                ev.type == "GOAL" && ev.secondaryPlayer.isNotBlank() -> "בישול: ${ev.secondaryPlayer}"
                ev.type == "YELLOW" -> "כרטיס צהוב"
                ev.type == "RED" -> "כרטיס אדום"
                else -> ""
            }
            if (note.isNotBlank()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMutedText,
                    textAlign = align,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SubLine(icon: ImageVector, tint: Color, name: String, align: TextAlign, primary: Boolean, alignEnd: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val iconView: @Composable () -> Unit = {
            Icon(icon, contentDescription = if (primary) "נכנס" else "יצא", tint = tint, modifier = Modifier.size(13.dp))
        }
        if (!alignEnd) iconView()
        Text(
            text = name,
            style = if (primary) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
            color = if (primary) PlatinumText else SlateMutedText,
            fontWeight = if (primary) FontWeight.Medium else FontWeight.Normal,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
        if (alignEnd) iconView()
    }
}

@Composable
private fun EventIcon(ev: MatchTimelineEvent) {
    when (ev.type) {
        "GOAL" -> Icon(Icons.Filled.SportsSoccer, contentDescription = "שער", tint = PlatinumText, modifier = Modifier.size(18.dp))
        "YELLOW" -> CardShape(CardYellow)
        "RED" -> CardShape(CardRed)
        else -> Icon(Icons.Filled.SwapHoriz, contentDescription = "חילוף", tint = SlateMutedText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CardShape(color: Color, width: Dp = 11.dp, height: Dp = 15.dp) {
    Box(
        Modifier
            .padding(vertical = 1.5.dp)
            .size(width, height)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
    )
}

// ---------------------------------------------------------------------------------------------
// Lineups

private fun LazyListScope.lineupsTab(
    fixture: FootballFixture,
    details: FootballMatchDetails?,
    palette: TeamPalette,
    homeSide: Boolean,
    revealed: Boolean,
    onSide: (Boolean) -> Unit
) {
    val homeStarters = details?.homeStarters.orEmpty()
    val awayStarters = details?.awayStarters.orEmpty()
    if (homeStarters.isEmpty() && awayStarters.isEmpty()) {
        item { HintBlock("ההרכבים עוד לא פורסמו", "בדרך כלל הם מתפרסמים כשעה לפני שריקת הפתיחה.") }
        return
    }
    item(key = "lineup_switch") {
        TeamSwitch(
            homeLabel = fixture.homeNameHe,
            awayLabel = fixture.awayNameHe,
            homeFormation = details?.homeFormation.orEmpty(),
            awayFormation = details?.awayFormation.orEmpty(),
            palette = palette,
            homeSelected = homeSide,
            onSelect = onSide
        )
    }
    val starters = if (homeSide) homeStarters else awayStarters
    val formation = if (homeSide) details?.homeFormation.orEmpty() else details?.awayFormation.orEmpty()
    val color = if (homeSide) palette.home else palette.away
    item(key = "pitch_$homeSide") { Pitch(LineupLayout.rows(starters, formation), color, revealed) }

    val subs = (if (homeSide) details?.homeSubs else details?.awaySubs).orEmpty()
        .sortedWith(compareByDescending<LineupPlayer> { it.subbedIn }.thenBy { it.jersey.toIntOrNull() ?: 99 })
    if (subs.isNotEmpty()) {
        item(key = "bench_title") {
            Text(
                text = "ספסל",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
            )
        }
        items(subs, key = { "bench_${homeSide}_${it.jersey}_${it.name}" }) { BenchRow(it, color, revealed) }
    }
}

@Composable
private fun TeamSwitch(
    homeLabel: String,
    awayLabel: String,
    homeFormation: String,
    awayFormation: String,
    palette: TeamPalette,
    homeSelected: Boolean,
    onSelect: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianCanvas)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(true, false).forEach { isHome ->
            val selected = isHome == homeSelected
            val color = if (isHome) palette.home else palette.away
            Row(
                modifier = Modifier
                    .weight(1f)
                    .luminaInteractive(shape = RoundedCornerShape(10.dp), tvScale = 1.02f, onClick = { onSelect(isHome) })
                    .background(if (selected) ObsidianSurfaceHighest else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Text(
                    text = if (isHome) homeLabel else awayLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) PlatinumText else SlateMutedText,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val formation = if (isHome) homeFormation else awayFormation
                if (formation.isNotBlank()) {
                    Text(
                        text = "⁦$formation⁩",
                        style = NumberStyle,
                        fontSize = matchSp(12),
                        color = SlateMutedText
                    )
                }
            }
        }
    }
}

/** Half a pitch, own goal at the bottom, players placed by formation line. */
@Composable
private fun Pitch(rows: List<List<LineupPlayer>>, color: Color, revealed: Boolean) {
    // Positions are left/right from the team's own view, so lay the pitch out left to right.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.18f)
                .clip(RoundedCornerShape(14.dp))
                .background(PitchDark)
        ) {
            val w = maxWidth
            val h = maxHeight
            Canvas(Modifier.matchParentSize()) {
                val stripes = 8
                val stripeH = size.height / stripes
                for (i in 0 until stripes step 2) {
                    drawRect(PitchLight, topLeft = Offset(0f, i * stripeH), size = Size(size.width, stripeH))
                }
                val line = Color.White.copy(alpha = 0.22f)
                val stroke = Stroke(width = 1.5.dp.toPx())
                val inset = 8.dp.toPx()
                drawRoundRect(line, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset), cornerRadius = CornerRadius(4f), style = stroke)
                // Halfway line with the centre circle at the top.
                drawCircle(line, radius = size.width * 0.14f, center = Offset(size.width / 2, inset), style = stroke)
                // Penalty area and goal area at the bottom.
                val boxW = size.width * 0.58f
                val boxH = size.height * 0.22f
                drawRect(line, topLeft = Offset((size.width - boxW) / 2, size.height - inset - boxH), size = Size(boxW, boxH), style = stroke)
                val smallW = size.width * 0.28f
                val smallH = size.height * 0.09f
                drawRect(line, topLeft = Offset((size.width - smallW) / 2, size.height - inset - smallH), size = Size(smallW, smallH), style = stroke)
                drawArc(
                    line,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(size.width / 2 - size.width * 0.12f, size.height - inset - boxH - size.width * 0.12f),
                    size = Size(size.width * 0.24f, size.width * 0.24f),
                    style = stroke
                )
            }
            val markerW = 76.dp
            val count = rows.size
            rows.forEachIndexed { rowIndex, players ->
                // Keeper near the bottom, attack near the halfway line.
                val y = if (count <= 1) 0.86f else 0.86f - rowIndex * (0.74f / (count - 1))
                players.forEachIndexed { i, player ->
                    val x = (i + 1f) / (players.size + 1f)
                    Box(
                        modifier = Modifier
                            .width(markerW)
                            .offset(x = w * x - markerW / 2, y = h * y - 24.dp)
                    ) {
                        PlayerMarker(player, color, revealed)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerMarker(player: LineupPlayer, color: Color, revealed: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = player.jersey.ifBlank { "•" },
                    style = NumberStyle,
                    fontSize = matchSp(13),
                    fontWeight = FontWeight.Bold,
                    color = onColor(color)
                )
            }
            if (revealed && (player.yellowCards > 0 || player.redCards > 0)) {
                Box(Modifier.align(Alignment.TopStart).offset(x = (-9).dp, y = (-2).dp)) {
                    CardShape(if (player.redCards > 0) CardRed else CardYellow, 8.dp, 11.dp)
                }
            }
            if (revealed && player.goals > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 9.dp, y = (-4).dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.SportsSoccer, contentDescription = "שער", tint = Color(0xFF111827), modifier = Modifier.size(13.dp))
                }
            }
            if (revealed && player.subbedOut) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 9.dp, y = 2.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(ObsidianCanvas),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "הוחלף", tint = CardRed, modifier = Modifier.size(11.dp))
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = surname(player.shortName.ifBlank { player.name }).ifBlank { player.name },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun BenchRow(player: LineupPlayer, color: Color, revealed: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = player.jersey,
            style = NumberStyle,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(26.dp)
        )
        Text(
            text = player.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (revealed && player.subbedIn) PlatinumText else PlatinumText.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (revealed && player.goals > 0) {
            Icon(Icons.Filled.SportsSoccer, contentDescription = "שער", tint = PlatinumText, modifier = Modifier.size(14.dp))
        }
        if (revealed && (player.yellowCards > 0 || player.redCards > 0)) {
            CardShape(if (player.redCards > 0) CardRed else CardYellow, 8.dp, 11.dp)
        }
        if (revealed && player.subbedIn) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "נכנס", tint = SubIn, modifier = Modifier.size(13.dp))
                Text(ltr(player.subMinute), style = NumberStyle, fontSize = matchSp(12), color = SubIn)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Other matches and the match picker

private fun LazyListScope.otherMatchesTab(
    fixtures: List<FootballFixture>,
    hideScores: Boolean,
    onJump: (FootballFixture) -> Unit,
    onSplit: (FootballFixture) -> Unit
) {
    if (fixtures.isEmpty()) {
        item { HintBlock("אין עכשיו משחקים נוספים בשידור חי", "כשיהיו משחקים במקביל, תוכל לעבור אליהם או לפתוח אותם במסך מפוצל.") }
        return
    }
    items(fixtures, key = { "other_${it.eventId}" }) { fx ->
        FixtureRow(
            fixture = fx,
            hideScore = hideScores,
            highlighted = false,
            onClick = { onJump(fx) },
            trailing = {
                SmallAction(Icons.Filled.PlayArrow, "עבור למשחק") { onJump(fx) }
                SmallAction(Icons.Filled.Splitscreen, "מסך מפוצל") { onSplit(fx) }
            }
        )
    }
}

private fun LazyListScope.matchPicker(
    fixtures: List<FootballFixture>,
    suggestedIds: List<String>,
    selectedId: String?,
    detected: Boolean,
    hideScores: Boolean,
    onPick: (FootballFixture) -> Unit
) {
    item(key = "picker_head") {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (detected) "בחר משחק אחר" else "באיזה משחק אתה צופה?",
                style = MaterialTheme.typography.titleMedium,
                color = PlatinumText,
                fontWeight = FontWeight.Bold
            )
            if (!detected) {
                Text(
                    text = "לא מצאנו את המשחק בלוח השידורים של הערוץ. בחירה תישמר כל עוד תישאר בערוץ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )
            }
        }
    }
    if (fixtures.isEmpty()) {
        item { HintBlock("אין היום משחקים בליגות שאנחנו עוקבים אחריהן", "נסה לרענן בעוד כמה דקות.") }
        return
    }
    val byId = fixtures.associateBy { it.eventId }
    val suggested = suggestedIds.mapNotNull { byId[it] }
    val rest = fixtures.filter { it.eventId !in suggestedIds }
    val groups = listOf(
        "לפי לוח השידורים" to suggested,
        "בשידור חי" to rest.filter { it.isLive },
        "בהמשך היום" to rest.filter { it.isUpcoming },
        "הסתיימו" to rest.filter { it.isFinished }
    ).filter { it.second.isNotEmpty() }
    groups.forEach { (title, list) ->
        item(key = "pick_title_$title") { GroupTitle(title) }
        items(list, key = { "pick_${title}_${it.eventId}" }) { fx ->
            FixtureRow(
                fixture = fx,
                hideScore = hideScores,
                highlighted = fx.eventId == selectedId,
                onClick = { onPick(fx) },
                trailing = {}
            )
        }
    }
}

@Composable
internal fun GroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = SlateMutedText,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun FixtureRow(
    fixture: FootballFixture,
    hideScore: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    val palette = remember(fixture.eventId) { paletteFor(fixture) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(shape = shape, tvScale = 1.02f, onClick = onClick)
            .background(if (highlighted) ObsidianSurfaceHighest else ObsidianSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TeamLine(fixture.homeNameHe, if (hideScore || fixture.isUpcoming) "" else fixture.homeScore, palette.home)
            TeamLine(fixture.awayNameHe, if (hideScore || fixture.isUpcoming) "" else fixture.awayScore, palette.away)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 48.dp)) {
            Text(
                text = ltr(statusLabel(fixture)),
                style = NumberStyle,
                fontSize = matchSp(13),
                fontWeight = FontWeight.SemiBold,
                color = if (fixture.isLive) LiveCrimsonText else SlateMutedText
            )
            Text(
                text = fixture.leagueNameHe,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 90.dp)
            )
        }
        trailing()
    }
}

@Composable
private fun TeamLine(name: String, score: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width = 3.dp, height = 14.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = PlatinumText,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (score.isNotBlank()) {
            Text(score, style = NumberStyle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PlatinumText)
        }
    }
}

@Composable
private fun WatchMatchButton(channelLabel: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(shape = shape, tvScale = 1.02f, onClick = onClick)
            .background(LiveCrimson.copy(alpha = 0.16f))
            .border(1.dp, LiveCrimson.copy(alpha = 0.45f), shape)
            .testTag("player_drawer_watch_shown_match")
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(20.dp))
        Text(
            text = "עבור לשידור של המשחק",
            style = MaterialTheme.typography.labelLarge,
            color = PlatinumText,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = channelLabel,
            style = MaterialTheme.typography.labelMedium,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
    }
}

@Composable
private fun SmallAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .phoneTouchTarget()
            .size(36.dp)
            .luminaInteractive(shape = CircleShape, onClick = onClick)
            .background(ObsidianSurfaceHighest),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = PlatinumText, modifier = Modifier.size(18.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// Empty and loading states

@Composable
internal fun HintBlock(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = PlatinumText, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMutedText, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun LoadingBlock() {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = SlateMutedText, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun SpoilerBlock(onReveal: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onReveal)
            .background(CinemaGold.copy(alpha = 0.08f))
            .border(1.dp, CinemaGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("האירועים מוסתרים", style = MaterialTheme.typography.titleSmall, color = CinemaGold, fontWeight = FontWeight.SemiBold)
        Text("לחץ כאן כדי לראות שערים, כרטיסים וחילופים במשחק הזה.", style = MaterialTheme.typography.bodySmall, color = SlateMutedText)
    }
}

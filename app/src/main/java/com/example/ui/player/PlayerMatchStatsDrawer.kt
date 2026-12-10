package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.LineupPlayer
import com.example.data.football.MatchStatRow
import com.example.data.football.MatchStreamMatcher
import com.example.data.football.MatchTimelineEvent
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

private val HudEmerald = Color(0xFF10B981)

/**
 * In-player Live Match Stats, Events, Lineups & Parallel Matches overlay drawer.
 * Adapts to Portrait phones (bottom half sheet so video stays visible above) and
 * Landscape / Android TV (sleek side panel).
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
    onClose: () -> Unit
) {
    // 0 = Stats, 1 = Events, 2 = Lineups, 3 = Parallel Live Matches
    var selectedTab by remember { mutableIntStateOf(0) }
    var lineupHomeSide by remember { mutableStateOf(true) }
    var showPicker by remember { mutableStateOf(false) }
    val isTv = LocalIsTvMode.current
    var revealedLocal by remember(activeFixture?.eventId, antiSpoilerMode) {
        mutableStateOf(!antiSpoilerMode)
    }

    val displayedFixture = activeFixture?.let { fx -> details?.fixture?.takeIf { it.eventId == fx.eventId } ?: fx }
    val parallelMatches = remember(liveFixtures, displayedFixture?.eventId) {
        liveFixtures.filter { it.isLive && it.eventId != displayedFixture?.eventId }
    }

    val panelModifier = if (isPortrait) {
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.55f)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    } else {
        Modifier
            .width(if (isTv) 440.dp else 380.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
    }

    Column(
        modifier = panelModifier
            .background(ObsidianSurface.copy(alpha = 0.96f))
            .border(
                1.dp,
                HudEmerald.copy(alpha = 0.4f),
                if (isPortrait) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                else RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
            )
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: league + status, then icon-only actions (switch match, spoilers, refresh, close)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SportsSoccer,
                contentDescription = null,
                tint = HudEmerald,
                modifier = Modifier.size(if (isTv) 22.dp else 18.dp)
            )
            Text(
                text = displayedFixture?.leagueNameHe?.takeIf { it.isNotBlank() } ?: "סטטיסטיקה ונתוני משחק",
                style = if (isTv) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (liveFixtures.size > 1 && displayedFixture != null) {
                DrawerIconButton(
                    icon = Icons.Filled.SwapHoriz,
                    description = "החלף משחק",
                    tint = if (showPicker) HudEmerald else SlateMutedText,
                    selected = showPicker,
                    onClick = { showPicker = !showPicker }
                )
            }
            DrawerIconButton(
                icon = if (antiSpoilerMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                description = if (antiSpoilerMode) "כבה מניעת ספוילרים" else "הפעל מניעת ספוילרים",
                tint = if (antiSpoilerMode) CinemaGold else SlateMutedText,
                selected = antiSpoilerMode,
                modifier = Modifier.testTag("player_drawer_toggle_anti_spoiler"),
                onClick = { onToggleAntiSpoilerMode(!antiSpoilerMode) }
            )
            DrawerIconButton(
                icon = Icons.Filled.Refresh,
                description = "רענן נתוני משחק",
                tint = HudEmerald,
                loading = loading,
                onClick = onRefresh
            )
            DrawerIconButton(
                icon = Icons.Filled.Close,
                description = "סגור מגירת סטטיסטיקה",
                tint = PlatinumText,
                modifier = Modifier.testTag("player_stats_drawer_close"),
                onClick = onClose
            )
        }

        // Match picker: shown when the match wasn't detected, or on demand from the header
        if (liveFixtures.isNotEmpty() && (displayedFixture == null || showPicker)) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(liveFixtures.take(12), key = { "pick_${it.eventId}" }) { fx ->
                    val isSelected = fx.eventId == displayedFixture?.eventId
                    Surface(
                        color = if (isSelected) HudEmerald.copy(alpha = 0.22f) else ObsidianCanvas,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSelected) HudEmerald else ObsidianGlassBorder),
                        modifier = Modifier.luminaInteractive(
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                showPicker = false
                                onSelectFixture(fx)
                            }
                        )
                    ) {
                        Text(
                            text = "${fx.homeTeam} - ${fx.awayTeam}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) PlatinumText else SlateMutedText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Scoreboard: the score is the most important thing on this panel
        if (displayedFixture != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCanvas)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = if (isTv) 14.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactTeamColumn(displayedFixture.homeTeam, displayedFixture.homeLogo, isTv, Modifier.weight(1f))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .let { mod ->
                            if (antiSpoilerMode && !displayedFixture.isUpcoming) {
                                mod.luminaInteractive(
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = { revealedLocal = !revealedLocal }
                                )
                            } else mod
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            displayedFixture.isUpcoming -> formatKickoff(displayedFixture.kickoffMs)
                            !revealedLocal -> "• : •"
                            // Score in visual order: home team sits on the right in RTL.
                            else -> "\u2066${displayedFixture.awayScore} : ${displayedFixture.homeScore}\u2069"
                        },
                        style = if (isTv) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                        color = PlatinumText,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    if (!revealedLocal && !displayedFixture.isUpcoming) {
                        Text(
                            text = "לחץ לחשיפה",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaGold
                        )
                    } else {
                        MatchStatusChip(displayedFixture)
                    }
                }

                CompactTeamColumn(displayedFixture.awayTeam, displayedFixture.awayLogo, isTv, Modifier.weight(1f))
            }

            // Tabs: one compact segmented control that always fits the panel width
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianCanvas)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val tabs = listOf(
                    "נתונים",
                    "אירועים" + (details?.events?.size?.takeIf { it > 0 && revealedLocal }?.let { " $it" } ?: ""),
                    "הרכבים",
                    "במקביל" + (parallelMatches.size.takeIf { it > 0 }?.let { " $it" } ?: "")
                )
                tabs.forEachIndexed { index, label ->
                    val selected = selectedTab == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isTv) 38.dp else 34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) ObsidianSurfaceHighest else Color.Transparent)
                            .luminaInteractive(
                                shape = RoundedCornerShape(9.dp),
                                tvScale = 1.02f,
                                onClick = { selectedTab = index }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) PlatinumText else SlateMutedText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Tab Body
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            if (displayedFixture == null) {
                item {
                    DrawerHintBox(
                        title = "לא זיהינו איזה משחק משודר בערוץ הזה",
                        subtitle = if (liveFixtures.isNotEmpty()) {
                            "בחר את המשחק מהרשימה למעלה, והוא יישמר כל עוד תישאר בערוץ."
                        } else {
                            "אין כרגע משחקים חיים. אפשר לרענן או להיכנס דרך \"מרכז כדורגל חי\"."
                        }
                    )
                }
            } else {
                when (selectedTab) {
                    0 -> {
                        val stats = details?.stats.orEmpty()
                        if (loading && stats.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = HudEmerald)
                                }
                            }
                        } else if (stats.isEmpty()) {
                            item {
                                DrawerHintBox(
                                    title = "הסטטיסטיקה טרם פורסמה",
                                    subtitle = "נתוני החזקת כדור, בעיטות וקרנות מתעדכנים אוטומטית מהרגע שהמשחק מתחיל."
                                )
                            }
                        } else {
                            items(stats) { row ->
                                StatComparisonRow(row)
                            }
                        }
                    }

                    1 -> {
                        val events = details?.events.orEmpty()
                        if (!revealedLocal) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianSurfaceElevated)
                                        .border(1.dp, CinemaGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .luminaInteractive(
                                            shape = RoundedCornerShape(14.dp),
                                            onClick = { revealedLocal = true }
                                        )
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "ציר האירועים מוסתר (מניעת ספוילרים)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CinemaGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "הקש כאן כדי לחשוף שערים וכרטיסים למשחק זה, או כבה את מניעת הספוילרים למעלה.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMutedText
                                    )
                                }
                            }
                        } else if (events.isEmpty()) {
                            item {
                                DrawerHintBox(
                                    title = "אין אירועים מיוחדים עדיין",
                                    subtitle = "שערים, כרטיסים וחילופים יופיעו כאן בזמן אמת."
                                )
                            }
                        } else {
                            items(events) { ev ->
                                EventTimelineRow(ev)
                            }
                        }
                    }

                    2 -> {
                        val homeStarters = details?.homeStarters.orEmpty()
                        val awayStarters = details?.awayStarters.orEmpty()
                        if (homeStarters.isEmpty() && awayStarters.isEmpty()) {
                            item {
                                DrawerHintBox(
                                    title = "ההרכבים טרם פורסמו",
                                    subtitle = "ההרכבים הפותחים מתפרסמים בדרך כלל כ-45–60 דקות לפני שריקת הפתיחה."
                                )
                            }
                        } else {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LuminaFilterPill(
                                        label = displayedFixture.homeTeam +
                                            if (!details?.homeFormation.isNullOrBlank()) " (${details?.homeFormation})" else "",
                                        selected = lineupHomeSide,
                                        onClick = { lineupHomeSide = true }
                                    )
                                    LuminaFilterPill(
                                        label = displayedFixture.awayTeam +
                                            if (!details?.awayFormation.isNullOrBlank()) " (${details?.awayFormation})" else "",
                                        selected = !lineupHomeSide,
                                        onClick = { lineupHomeSide = false }
                                    )
                                }
                            }
                            val starters = if (lineupHomeSide) homeStarters else awayStarters
                            val subs = if (lineupHomeSide) details?.homeSubs.orEmpty() else details?.awaySubs.orEmpty()

                            item {
                                Text(
                                    text = "הרכב פותח (${starters.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HudEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(starters) { player ->
                                LineupPlayerRow(player, isStarter = true)
                            }
                            if (subs.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "ספסל ומחליפים (${subs.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SlateMutedText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                items(subs) { player ->
                                    LineupPlayerRow(player, isStarter = false)
                                }
                            }
                        }
                    }

                    else -> {
                        if (parallelMatches.isEmpty()) {
                            item {
                                DrawerHintBox(
                                    title = "אין משחקים נוספים בשידור חי כרגע",
                                    subtitle = "כשיתקיימו משחקים במקביל תוכל לעבור אליהם או לפתוח אותם במסך מפוצל בלחיצה."
                                )
                            }
                        } else {
                            items(parallelMatches, key = { "par_${it.eventId}" }) { fx ->
                                ParallelMatchRow(
                                    fixture = fx,
                                    hideScore = !revealedLocal,
                                    onJump = { onSwitchToParallelFixture(fx) },
                                    onSplit = { onAddParallelToMultiView(fx) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTeamColumn(name: String, logoUrl: String, isTv: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val logoSize = if (isTv) 48.dp else 40.dp
        Box(
            modifier = Modifier
                .size(logoSize)
                .clip(CircleShape)
                .background(ObsidianSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (logoUrl.isNotBlank()) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(logoSize - 10.dp)
                )
            } else {
                Text(
                    text = name.trim().take(1),
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateMutedText,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = name,
            style = if (isTv) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            color = PlatinumText,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MatchStatusChip(fixture: FootballFixture) {
    val (label, color) = when {
        fixture.isLive -> (fixture.statusDetail.ifBlank { "חי" }) to LiveCrimson
        fixture.isFinished -> "הסתיים" to SlateMutedText
        else -> fixture.statusDetail.ifBlank { "טרם החל" } to SlateMutedText
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (fixture.isLive) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(LiveCrimson)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatKickoff(kickoffMs: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(kickoffMs))

@Composable
private fun DrawerIconButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    loading: Boolean = false
) {
    val isTv = LocalIsTvMode.current
    Surface(
        color = if (selected) tint.copy(alpha = 0.18f) else ObsidianSurfaceHighest,
        shape = CircleShape,
        modifier = modifier
            .size(if (isTv) 38.dp else 34.dp)
            .luminaInteractive(shape = CircleShape, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = tint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StatComparisonRow(row: MatchStatRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.homeValue,
                style = MaterialTheme.typography.labelLarge,
                color = HudEmerald,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = row.labelHe,
                style = MaterialTheme.typography.labelMedium,
                color = SlateMutedText
            )
            Text(
                text = row.awayValue,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricSapphire,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianCanvas)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(row.homeFraction.coerceIn(0.04f, 0.96f))
                    .background(HudEmerald)
            )
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight((1f - row.homeFraction).coerceIn(0.04f, 0.96f))
                    .background(ElectricSapphire)
            )
        }
    }
}

@Composable
private fun EventTimelineRow(ev: MatchTimelineEvent) {
    val iconLabel = when (ev.type) {
        "GOAL" -> "⚽"
        "YELLOW" -> "🟨"
        "RED" -> "🟥"
        "SUB" -> "🔁"
        else -> "•"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = ev.minute.ifBlank { "—" },
            style = MaterialTheme.typography.labelMedium,
            color = CinemaGold,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp)
        )
        Text(text = iconLabel, style = MaterialTheme.typography.titleSmall)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ev.playerName,
                style = MaterialTheme.typography.labelLarge,
                color = PlatinumText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (ev.teamName.isNotBlank()) {
                Text(
                    text = ev.teamName,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LineupPlayerRow(player: LineupPlayer, isStarter: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isStarter) ObsidianSurfaceElevated else ObsidianCanvas)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isStarter) HudEmerald.copy(alpha = 0.22f) else ObsidianSurfaceHighest),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = player.jersey.ifBlank { "•" },
                style = MaterialTheme.typography.labelSmall,
                color = if (isStarter) HudEmerald else SlateMutedText,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = player.name,
            style = MaterialTheme.typography.bodyMedium,
            color = PlatinumText,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (player.position.isNotBlank()) {
            Text(
                text = player.position,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMutedText
            )
        }
    }
}

@Composable
private fun ParallelMatchRow(
    fixture: FootballFixture,
    hideScore: Boolean,
    onJump: () -> Unit,
    onSplit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${fixture.homeTeam} - ${fixture.awayTeam}",
                style = MaterialTheme.typography.labelLarge,
                color = PlatinumText,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hideScore) "• - •" else "${fixture.homeScore}-${fixture.awayScore} (${fixture.statusDetail})",
                style = MaterialTheme.typography.labelMedium,
                color = HudEmerald,
                fontWeight = FontWeight.Bold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = ElectricSapphire,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .luminaInteractive(shape = RoundedCornerShape(10.dp), onClick = onJump)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("עבור למשחק", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                }
            }
            Surface(
                color = ObsidianSurfaceHighest,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HudEmerald.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .luminaInteractive(shape = RoundedCornerShape(10.dp), onClick = onSplit)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Splitscreen, contentDescription = null, tint = HudEmerald, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("מסך מפוצל", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                }
            }
        }
    }
}

@Composable
private fun DrawerHintBox(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = PlatinumText, fontWeight = FontWeight.SemiBold)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMutedText)
    }
}

/**
 * Clean Obsidian Glass "More Options" sheet for the player so Portrait phones NEVER overflow
 * or clip top-bar buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerMoreOptionsDialog(
    isTrueLive: Boolean,
    isCatchup: Boolean,
    isTv: Boolean,
    isFavorite: Boolean,
    isForcedLandscape: Boolean,
    aspectRatioMode: AspectRatioMode,
    supportsCatchup: Boolean,
    canStartOver: Boolean = false,
    canMultiView: Boolean,
    canPiP: Boolean,
    isAudioOnlyMode: Boolean = false,
    audioDelayMs: Int = 0,
    backupCount: Int,
    sleepTimerRemainingSec: Int?,
    antiSpoilerMode: Boolean = false,
    onToggleAntiSpoilerMode: (Boolean) -> Unit = {},
    onToggleFavorite: () -> Unit,
    onToggleOrientation: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenAudioSync: () -> Unit = {},
    onToggleAudioOnlyMode: () -> Unit = {},
    onCycleAspectRatio: () -> Unit,
    onStartOver: () -> Unit = {},
    onOpenCatchup: () -> Unit,
    onOpenMultiView: () -> Unit,
    onOpenBackupStreams: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onLockScreen: () -> Unit,
    onEnterPiP: () -> Unit,
    onOpenExternalPlayer: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas.copy(alpha = 0.72f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "אפשרויות נגן",
                        style = MaterialTheme.typography.titleMedium,
                        color = PlatinumText,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = ObsidianSurfaceHighest,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(36.dp)
                            .luminaInteractive(shape = CircleShape, onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    val tileMod = Modifier.weight(1f)
                    if (!isCatchup) {
                        MoreOptionTile(
                            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            label = if (isFavorite) "הסר ממועדפים" else "הוסף למועדפים",
                            tint = if (isFavorite) CinemaGold else PlatinumText,
                            modifier = tileMod,
                            onClick = { onToggleFavorite(); onDismiss() }
                        )
                    }
                    if (!isTv) {
                        MoreOptionTile(
                            icon = Icons.Filled.ScreenRotation,
                            label = if (isForcedLandscape) "חזור למצב אוטומטי" else "סובב למסך רחב",
                            tint = if (isForcedLandscape) ElectricSapphire else PlatinumText,
                            modifier = tileMod,
                            onClick = { onToggleOrientation(); onDismiss() }
                        )
                    }
                    MoreOptionTile(
                        icon = Icons.Filled.ClosedCaption,
                        label = "שמע וכתוביות",
                        modifier = tileMod,
                        onClick = { onDismiss(); onOpenTracks() }
                    )
                    MoreOptionTile(
                        icon = Icons.Filled.GraphicEq,
                        label = if (audioDelayMs > 0) "סנכרון שמע (+${audioDelayMs} מ״ש)" else "תיקון סנכרון שמע",
                        tint = if (audioDelayMs > 0) CinemaGold else PlatinumText,
                        modifier = tileMod.testTag("player_more_audio_sync"),
                        onClick = { onDismiss(); onOpenAudioSync() }
                    )
                    if (!isTv) {
                        MoreOptionTile(
                            icon = Icons.Filled.Headphones,
                            label = if (isAudioOnlyMode) "חזור לווידאו" else "שמע ברקע (מסך כבוי)",
                            tint = if (isAudioOnlyMode) HudEmerald else ElectricSapphire,
                            modifier = tileMod.testTag("player_more_audio_only"),
                            onClick = { onDismiss(); onToggleAudioOnlyMode() }
                        )
                    }
                    MoreOptionTile(
                        icon = Icons.Filled.AspectRatio,
                        label = "יחס מסך: ${aspectRatioMode.labelHe}",
                        modifier = tileMod,
                        onClick = { onCycleAspectRatio() }
                    )
                    MoreOptionTile(
                        icon = if (antiSpoilerMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        label = if (antiSpoilerMode) "ספוילרים: מוסתר" else "ספוילרים: גלוי",
                        tint = if (antiSpoilerMode) CinemaGold else PlatinumText,
                        modifier = tileMod.testTag("player_more_toggle_anti_spoiler"),
                        onClick = { onToggleAntiSpoilerMode(!antiSpoilerMode) }
                    )
                    if (backupCount > 0) {
                        MoreOptionTile(
                            icon = Icons.Filled.SwapHoriz,
                            label = "החלף מקור ($backupCount)",
                            tint = HudEmerald,
                            modifier = tileMod,
                            onClick = { onDismiss(); onOpenBackupStreams() }
                        )
                    }
                    if (isTrueLive && supportsCatchup && canStartOver) {
                        MoreOptionTile(
                            icon = Icons.Filled.Replay,
                            label = "התחל מהתחלה",
                            tint = CinemaGold,
                            modifier = tileMod.testTag("player_more_start_over"),
                            onClick = { onDismiss(); onStartOver() }
                        )
                    }
                    if (isTrueLive && supportsCatchup) {
                        MoreOptionTile(
                            icon = Icons.Filled.History,
                            label = "ארכיון Catch-Up",
                            tint = CinemaGold,
                            modifier = tileMod,
                            onClick = { onDismiss(); onOpenCatchup() }
                        )
                    }
                    if (isTrueLive && canMultiView) {
                        MoreOptionTile(
                            icon = Icons.Filled.Splitscreen,
                            label = "מסך מפוצל",
                            tint = HudEmerald,
                            modifier = tileMod,
                            onClick = { onDismiss(); onOpenMultiView() }
                        )
                    }
                    MoreOptionTile(
                        icon = Icons.Filled.Bedtime,
                        label = if (sleepTimerRemainingSec != null) "טיימר (${sleepTimerRemainingSec / 60} דק׳)" else "טיימר שינה",
                        tint = if (sleepTimerRemainingSec != null) CinemaGold else PlatinumText,
                        modifier = tileMod,
                        onClick = { onDismiss(); onOpenSleepTimer() }
                    )
                    if (!isTv) {
                        MoreOptionTile(
                            icon = Icons.Filled.LockOpen,
                            label = "נעילת מסך",
                            modifier = tileMod,
                            onClick = { onDismiss(); onLockScreen() }
                        )
                    }
                    if (canPiP) {
                        MoreOptionTile(
                            icon = Icons.Filled.PictureInPictureAlt,
                            label = "תמונה בתוך תמונה",
                            modifier = tileMod,
                            onClick = { onDismiss(); onEnterPiP() }
                        )
                    }
                    MoreOptionTile(
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        label = "פתח בנגן חיצוני",
                        modifier = tileMod,
                        onClick = { onDismiss(); onOpenExternalPlayer() }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreOptionTile(
    icon: ImageVector,
    label: String,
    tint: Color = PlatinumText,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PlatinumText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 1-Tap Backup / Alternate Quality Stream Switcher Dialog inside the player.
 */
@Composable
fun PlayerBackupStreamDialog(
    currentChannelTitle: String,
    backupChannels: List<CachedChannelEntity>,
    onSelectBackup: (CachedChannelEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas.copy(alpha = 0.78f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .fillMaxHeight(0.7f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, HudEmerald.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = HudEmerald, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "החלף מקור / גיבוי",
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "פעיל כעת: $currentChannelTitle",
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
                            .size(36.dp)
                            .luminaInteractive(shape = CircleShape, onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(backupChannels, key = { "bak_${it.uid}" }) { ch ->
                        val qTag = MatchStreamMatcher.detectQualityTagAndScore(ch.name).first
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = {
                                        onDismiss()
                                        onSelectBackup(ch)
                                    }
                                )
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ch.categoryName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (qTag.isNotBlank()) {
                                Surface(
                                    color = ElectricSapphire.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = qTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricSapphire,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "עבור למקור זה",
                                tint = HudEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

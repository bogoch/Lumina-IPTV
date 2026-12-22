package com.example.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.HeadToHead
import com.example.data.football.MatchShot
import com.example.data.football.Momentum
import com.example.data.football.PressureEvent
import com.example.data.football.ShotOutcome
import com.example.data.football.StandingRow
import com.example.data.football.TeamNames
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.ui.theme.SubtleDivider

@Composable
private fun SectionTitle(title: String, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

@Composable
private fun LegendDot(color: Color, label: String, hollow: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(9.dp)) {
            if (hollow) drawCircle(color, radius = size.minDimension / 2 - 1f, style = Stroke(1.5.dp.toPx()))
            else drawCircle(color)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMutedText)
    }
}

// ---------------------------------------------------------------------------------------------
// Momentum

/** Who is on top, in five-minute steps: home bars up, away bars down; time runs right to left. */
@Composable
internal fun MomentumBlock(pressure: List<PressureEvent>, palette: TeamPalette) {
    val buckets = remember(pressure) { Momentum.buckets(pressure) }
    if (buckets.isEmpty()) return
    val span = buckets.size * 5f
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("מומנטום")
        Box(
            Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianCanvas)
        ) {
            Canvas(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 6.dp, vertical = 6.dp)) {
                val mid = size.height / 2
                val slot = size.width / buckets.size
                val gap = slot * 0.18f
                // Half-time line.
                val halfX = size.width - (45f / span) * size.width
                drawLine(SubtleDivider, Offset(halfX, 0f), Offset(halfX, size.height), strokeWidth = 1.dp.toPx())
                buckets.forEachIndexed { i, v ->
                    if (v == 0f) return@forEachIndexed
                    val left = size.width - (i + 1) * slot + gap / 2
                    val h = kotlin.math.abs(v) * (mid - 2f)
                    val color = if (v > 0) palette.home else palette.away
                    val top = if (v > 0) mid - h else mid
                    drawRoundRect(color, topLeft = Offset(left, top), size = Size(slot - gap, h), cornerRadius = CornerRadius(3f))
                }
                drawLine(SlateMutedText.copy(alpha = 0.5f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1f)
            }
        }
        // Labels sit where their minute is on the graph (time runs from the right, like the text).
        val marks = listOf(0, 45, 90, 120).filter { it < span }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 6.dp, end = 6.dp)) {
            marks.forEachIndexed { i, m ->
                val next = marks.getOrNull(i + 1)?.toFloat() ?: span
                Text(ltr("$m'"), style = NumberStyle, fontSize = matchSp(11), color = SlateMutedText, modifier = Modifier.weight(next - m))
            }
            Text(ltr("${span.toInt()}'"), style = NumberStyle, fontSize = matchSp(11), color = SlateMutedText)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Shot map

/** Every shot on one half pitch, both teams attacking upwards, filterable by team. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShotMapBlock(shots: List<MatchShot>, palette: TeamPalette, homeName: String = "", awayName: String = "") {
    var filter by remember { mutableIntStateOf(0) } // 0 all, 1 home, 2 away
    val visible = shots.filter {
        when (filter) {
            1 -> it.isHome
            2 -> !it.isHome
            else -> true
        }
    }
    Column(Modifier.fillMaxWidth()) {
        // Not SectionTitle: where two long team names don't fit beside the title, they go below it.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "מפת בעיטות",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip("הכל", filter == 0) { filter = 0 }
                FilterChip(homeName.ifBlank { "בית" }, filter == 1, palette.home) { filter = 1 }
                FilterChip(awayName.ifBlank { "חוץ" }, filter == 2, palette.away) { filter = 2 }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.45f)
                .clip(RoundedCornerShape(14.dp))
                .background(PitchDark)
        ) {
            Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                drawAttackingHalf()
                // Draw misses first so goals stay on top.
                visible.sortedBy { it.outcome == ShotOutcome.GOAL }.forEach { shot ->
                    val color = if (shot.isHome) palette.home else palette.away
                    val x = size.width * (shot.width / 100f)
                    val y = size.height * (1f - ((shot.depth - 50f) / 50f)).coerceIn(0.03f, 0.97f)
                    val c = Offset(x, y)
                    val r = 5.dp.toPx()
                    when (shot.outcome) {
                        ShotOutcome.GOAL -> {
                            drawCircle(Color.White, radius = r + 3.dp.toPx(), center = c)
                            drawCircle(color, radius = r + 1.5.dp.toPx(), center = c)
                        }
                        ShotOutcome.ON_TARGET -> drawCircle(color, radius = r, center = c)
                        ShotOutcome.WOODWORK -> {
                            drawCircle(color, radius = r, center = c)
                            drawCircle(CinemaGold, radius = r + 1.dp.toPx(), center = c, style = Stroke(1.5.dp.toPx()))
                        }
                        ShotOutcome.OFF_TARGET -> drawCircle(color, radius = r, center = c, style = Stroke(1.8.dp.toPx()))
                        ShotOutcome.BLOCKED -> drawCircle(color.copy(alpha = 0.45f), radius = r - 1.dp.toPx(), center = c)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendDot(PlatinumText, "שער ${visible.count { it.outcome == ShotOutcome.GOAL }}")
            LegendDot(PlatinumText.copy(alpha = 0.85f), "למסגרת ${visible.count { it.outcome == ShotOutcome.ON_TARGET || it.outcome == ShotOutcome.WOODWORK }}")
            LegendDot(PlatinumText, "החוצה ${visible.count { it.outcome == ShotOutcome.OFF_TARGET }}", hollow = true)
            LegendDot(PlatinumText.copy(alpha = 0.45f), "נחסמו ${visible.count { it.outcome == ShotOutcome.BLOCKED }}")
        }
    }
}

private fun DrawScope.drawAttackingHalf() {
    val line = Color.White.copy(alpha = 0.22f)
    val stroke = Stroke(width = 1.5.dp.toPx())
    val inset = 6.dp.toPx()
    drawRect(line, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset), style = stroke)
    // Goal at the top: penalty area, goal area, penalty arc; centre circle at the bottom.
    val boxW = size.width * 0.6f
    val boxH = size.height * 0.32f
    drawRect(line, topLeft = Offset((size.width - boxW) / 2, inset), size = Size(boxW, boxH), style = stroke)
    val smallW = size.width * 0.28f
    val smallH = size.height * 0.11f
    drawRect(line, topLeft = Offset((size.width - smallW) / 2, inset), size = Size(smallW, smallH), style = stroke)
    val goalW = size.width * 0.12f
    drawLine(Color.White.copy(alpha = 0.6f), Offset((size.width - goalW) / 2, inset), Offset((size.width + goalW) / 2, inset), strokeWidth = 3.dp.toPx())
    val arcR = size.width * 0.1f
    drawArc(line, 20f, 140f, false, topLeft = Offset(size.width / 2 - arcR, inset + boxH - arcR * 1.25f), size = Size(arcR * 2, arcR * 2), style = stroke)
    val centreR = size.width * 0.14f
    drawArc(line, 180f, 180f, false, topLeft = Offset(size.width / 2 - centreR, size.height - inset - centreR), size = Size(centreR * 2, centreR * 2), style = stroke)
}

@Composable
private fun FilterChip(label: String, selected: Boolean, dot: Color? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .luminaInteractive(shape = RoundedCornerShape(50), tvScale = 1.03f, onClick = onClick)
            .background(if (selected) ObsidianSurfaceHighest else Color.Transparent)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (dot != null) Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PlatinumText else SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp)
        )
    }
}


// ---------------------------------------------------------------------------------------------
// Table tab: head-to-head and league table

internal fun LazyListScope.tableTab(
    fixture: FootballFixture,
    details: FootballMatchDetails?,
    palette: TeamPalette,
    loading: Boolean,
    revealed: Boolean
) {
    val extras = details?.extras
    val h2h = extras?.headToHead
    val table = extras?.standings.orEmpty()
    if (h2h == null && table.isEmpty()) {
        item { if (loading) LoadingBlock() else HintBlock("אין עדיין טבלה או מפגשים קודמים", "לא כל הליגות והמפעלים מפרסמים אותם.") }
        return
    }
    if (h2h != null) {
        item(key = "h2h_head") { HeadToHeadSummary(h2h, fixture, palette) }
        itemsIndexed(h2h.matches.take(5), key = { i, m -> "h2h_${i}_${m.dateMs}" }) { _, m ->
            PastMatchRow(m.dateMs, TeamNames.hebrewName(m.homeName) ?: m.homeName, TeamNames.hebrewName(m.awayName) ?: m.awayName, m.homeScore, m.awayScore)
        }
    }
    // A live table already counts this match, so it waits for the score to be revealed.
    if (table.isNotEmpty() && !revealed && !fixture.isUpcoming) {
        item(key = "table_hidden") { HintBlock("הטבלה מוסתרת", "היא כוללת את תוצאת המשחק. חשפו את התוצאה כדי לראות אותה.") }
    } else if (table.isNotEmpty()) {
        item(key = "table_title") { SectionTitle("טבלת ${fixture.leagueNameHe}".trim()) }
        item(key = "table_header") { StandingsHeader() }
        itemsIndexed(table, key = { i, r -> "row_${i}_${r.teamId}" }) { _, row ->
            val highlight = when (row.teamId) {
                fixture.homeTeamId -> palette.home
                fixture.awayTeamId -> palette.away
                else -> null
            }
            StandingsRow(row, highlight)
        }
    }
}

@Composable
private fun HeadToHeadSummary(h2h: HeadToHead, fixture: FootballFixture, palette: TeamPalette) {
    val total = (h2h.homeWins + h2h.draws + h2h.awayWins).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("מפגשים קודמים")
        Row(verticalAlignment = Alignment.CenterVertically) {
            H2HCount(h2h.homeWins, "ניצחונות ${fixture.homeNameHe}", palette.home, Modifier.weight(1f))
            H2HCount(h2h.draws, "תיקו", SlateMutedText, Modifier.weight(1f))
            H2HCount(h2h.awayWins, "ניצחונות ${fixture.awayNameHe}", palette.away, Modifier.weight(1f))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(2.dp))
        ) {
            if (h2h.homeWins > 0) Box(Modifier.fillMaxHeight().weight(h2h.homeWins.toFloat() / total).background(palette.home))
            if (h2h.draws > 0) Box(Modifier.fillMaxHeight().weight(h2h.draws.toFloat() / total).background(SlateMutedText.copy(alpha = 0.5f)))
            if (h2h.awayWins > 0) Box(Modifier.fillMaxHeight().weight(h2h.awayWins.toFloat() / total).background(palette.away))
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun H2HCount(count: Int, label: String, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = NumberStyle, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PastMatchRow(dateMs: Long, home: String, away: String, homeScore: String, awayScore: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(home, style = MaterialTheme.typography.bodySmall, color = PlatinumText, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(78.dp)) {
            // Home score under the home name (right), as in the header.
            Text(ltr("$awayScore – $homeScore"), style = NumberStyle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PlatinumText)
            if (dateMs > 0) {
                Text(
                    java.text.SimpleDateFormat("dd.MM.yy", java.util.Locale.getDefault()).format(java.util.Date(dateMs)),
                    style = NumberStyle,
                    fontSize = matchSp(11),
                    color = SlateMutedText
                )
            }
        }
        Text(away, style = MaterialTheme.typography.bodySmall, color = PlatinumText, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StandingsHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderCell("#", 26)
        Text("קבוצה", style = MaterialTheme.typography.labelSmall, color = SlateMutedText, modifier = Modifier.weight(1f))
        HeaderCell("מש׳", 32)
        HeaderCell("הפרש", 40)
        HeaderCell("נק׳", 34)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SubtleDivider))
}

@Composable
private fun HeaderCell(text: String, widthDp: Int) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = SlateMutedText, textAlign = TextAlign.Center, modifier = Modifier.width(widthDp.dp))
}

@Composable
private fun StandingsRow(row: StandingRow, highlight: Color?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(highlight?.copy(alpha = 0.14f) ?: Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${row.rank}",
            style = NumberStyle,
            fontSize = matchSp(13),
            color = if (highlight != null) PlatinumText else SlateMutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(26.dp)
        )
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val name = TeamNames.hebrewName(row.teamName) ?: row.teamName
            Crest(name, row.logo, highlight ?: SlateMutedText, 20.dp)
            Text(
                name,
                style = MaterialTheme.typography.bodySmall,
                color = PlatinumText,
                fontWeight = if (highlight != null) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text("${row.played}", style = NumberStyle, fontSize = matchSp(13), color = SlateMutedText, textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
        Text(ltr(row.goalDiff), style = NumberStyle, fontSize = matchSp(13), color = SlateMutedText, textAlign = TextAlign.Center, modifier = Modifier.width(40.dp))
        Text("${row.points}", style = NumberStyle, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PlatinumText, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
    }
}

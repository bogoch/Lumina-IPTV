package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.football.FootballFixture
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.Matchday
import kotlinx.coroutines.delay

/**
 * Matchday mode: a followed team plays today, so Home leads with that match in the club's colour,
 * a countdown, the channel when the guide already found it, and one press to watch.
 */
@Composable
fun MatchdayCard(
    fixture: FootballFixture,
    followedTeams: Set<String>,
    antiSpoilerMode: Boolean,
    broadcasterLabel: String?,
    isReminded: Boolean,
    onWatch: () -> Unit,
    onToggleReminder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(fixture.eventId) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val accent = remember(fixture.eventId, fixture.homeColor, fixture.awayColor, followedTeams) {
        Matchday.teamColorArgb(fixture, followedTeams)?.let { Color(it) } ?: CinemaGold
    }
    val live = fixture.isLive || fixture.kickoffMs <= nowMs
    val shape = RoundedCornerShape(18.dp)
    val statusLine = buildString {
        append(Matchday.countdownText(fixture.kickoffMs, nowMs, fixture.isLive))
        if (fixture.isLive && !antiSpoilerMode && fixture.homeScore.isNotBlank()) {
            append(" • \u2066${fixture.homeScore}-${fixture.awayScore}\u2069")
        }
        if (!broadcasterLabel.isNullOrBlank()) append(" • ").append(broadcasterLabel)
        else append(" • ").append(fixture.leagueNameHe)
    }

    Row(
        modifier = modifier
            .luminaInteractive(
                shape = shape,
                tvScale = 1.03f,
                unfocusedBorderColor = accent.copy(alpha = 0.6f),
                onClick = onWatch
            )
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.32f), Color.Black.copy(alpha = 0.55f), ObsidianSurface)))
            .padding(horizontal = 16.dp, vertical = if (isTv) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "יום משחק",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TeamLogo(fixture.homeLogo)
                Text(
                    text = "${fixture.homeNameHe} - ${fixture.awayNameHe}",
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TeamLogo(fixture.awayLogo)
            }
            Text(
                text = statusLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (live) LiveCrimson else SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!live) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .luminaInteractive(shape = CircleShape, onClick = onToggleReminder)
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                    contentDescription = if (isReminded) "בטל תזכורת" else "תזכורת למשחק",
                    tint = if (isReminded) CinemaGold else PlatinumText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(if (live) accent else Color.Black.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = if (live) "צפה עכשיו" else "מצא שידור",
                tint = if (live) Color.Black else PlatinumText,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun TeamLogo(url: String) {
    if (url.isBlank()) return
    AsyncImage(model = url, contentDescription = null, modifier = Modifier.size(22.dp))
}

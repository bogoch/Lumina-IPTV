package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.iptv.ReminderEvents
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import kotlinx.coroutines.delay

/** Seconds the "starting now" card waits before switching to the channel by itself. */
const val REMINDER_AUTO_SWITCH_SECONDS = 15

/**
 * "Starting now" card for a reminder that fired while the app is open. Counts down and then opens
 * the channel; Back (or "ביטול") cancels. It never takes the remote's focus, so the player keeps
 * its keys: on TV the viewer only has to wait, or press Back to stay.
 */
@Composable
fun ReminderStartingCard(
    reminder: ReminderEvents.Reminder,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    var secondsLeft by remember(reminder) { mutableIntStateOf(REMINDER_AUTO_SWITCH_SECONDS) }
    val latestWatch by rememberUpdatedState(onWatchNow)
    LaunchedEffect(reminder) {
        while (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft -= 1
        }
        latestWatch()
    }
    BackHandler(onBack = onCancel)

    Column(
        modifier = modifier
            .widthIn(max = if (isTv) 560.dp else 420.dp)
            .background(ObsidianSurface.copy(alpha = 0.96f), RoundedCornerShape(18.dp))
            .border(1.dp, CinemaGold.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "מתחיל עכשיו: ${reminder.programTitle.ifBlank { reminder.channelName }}",
            style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PlatinumText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = buildString {
                if (reminder.channelName.isNotBlank()) append(reminder.channelName).append(" • ")
                append("עובר לשידור בעוד $secondsLeft שניות")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { secondsLeft / REMINDER_AUTO_SWITCH_SECONDS.toFloat() },
            color = CinemaGold,
            trackColor = ObsidianGlassBorder
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardButton(text = "עבור עכשיו", primary = true, onClick = onWatchNow)
            CardButton(text = "ביטול", primary = false, onClick = onCancel)
            if (isTv) {
                Text(
                    text = "חזור = ביטול",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMutedText
                )
            }
        }
    }
}

@Composable
private fun CardButton(text: String, primary: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (primary) Color.Black else PlatinumText,
        modifier = Modifier
            .luminaInteractive(shape = RoundedCornerShape(12.dp), onClick = onClick)
            .background(if (primary) CinemaGold else ObsidianGlassBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

private enum class ReminderCardPhase { SOON, WAITING, NOW }

/**
 * In-app side of a reminder that fired while the app is open (alarms fire 5 minutes early):
 * 1. "מתחיל בעוד 5 דקות" card for a few seconds, with "עבור עכשיו" and "ביטול";
 * 2. nothing on screen until the start time;
 * 3. "מתחיל עכשיו" card that counts down and then opens the channel.
 * Back or "ביטול" at any step cancels the switch. The card never takes the remote's focus, so
 * the player keeps its keys; on TV the viewer only has to wait, or press Back to stay.
 */
@Composable
fun ReminderCardHost(
    reminder: ReminderEvents.Reminder,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** Another card is on screen: this one waits for it, so there are never two. */
    held: Boolean = false,
    /** Whether a card of this reminder is on screen now (it hides between "soon" and "now"). */
    onShowingChange: (Boolean) -> Unit = {}
) {
    var phase by remember(reminder) {
        mutableStateOf(
            if (reminder.startTimeMs - System.currentTimeMillis() > NOW_WINDOW_MS) ReminderCardPhase.SOON
            else ReminderCardPhase.NOW
        )
    }
    LaunchedEffect(reminder, phase, held) {
        when (phase) {
            ReminderCardPhase.SOON -> {
                if (held) return@LaunchedEffect
                delay(SOON_CARD_MS)
                phase = ReminderCardPhase.WAITING
            }
            ReminderCardPhase.WAITING -> {
                delay((reminder.startTimeMs - System.currentTimeMillis()).coerceAtLeast(0L))
                phase = ReminderCardPhase.NOW
            }
            ReminderCardPhase.NOW -> Unit
        }
    }
    val showing = !held && phase != ReminderCardPhase.WAITING
    val latestShowingChange by rememberUpdatedState(onShowingChange)
    DisposableEffect(showing) {
        latestShowingChange(showing)
        onDispose { latestShowingChange(false) }
    }
    if (held) return
    BackHandler(enabled = showing, onBack = onCancel)
    when (phase) {
        ReminderCardPhase.SOON -> ReminderCard(
            title = "מתחיל ${ReminderEvents.startsInText(reminder.startTimeMs, System.currentTimeMillis())}: " +
                reminder.programTitle.ifBlank { reminder.channelName },
            detail = buildString {
                if (reminder.channelName.isNotBlank()) append(reminder.channelName).append(" • ")
                append("נעבור לשידור לבד כשיתחיל")
            },
            progress = null,
            onWatchNow = onWatchNow,
            onCancel = onCancel,
            modifier = modifier
        )
        ReminderCardPhase.WAITING -> Unit
        ReminderCardPhase.NOW -> ReminderStartingCard(reminder, onWatchNow, onCancel, modifier)
    }
}

/** "Starting now": counts down [REMINDER_AUTO_SWITCH_SECONDS] and then opens the channel. */
@Composable
private fun ReminderStartingCard(
    reminder: ReminderEvents.Reminder,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var secondsLeft by remember(reminder) { mutableIntStateOf(REMINDER_AUTO_SWITCH_SECONDS) }
    val latestWatch by rememberUpdatedState(onWatchNow)
    LaunchedEffect(reminder) {
        while (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft -= 1
        }
        latestWatch()
    }
    ReminderCard(
        title = "מתחיל עכשיו: ${Bidi.isolate(reminder.programTitle.ifBlank { reminder.channelName })}",
        detail = buildString {
            if (reminder.channelName.isNotBlank()) append(reminder.channelName).append(" • ")
            append("עובר לשידור בעוד $secondsLeft שניות")
        },
        progress = secondsLeft / REMINDER_AUTO_SWITCH_SECONDS.toFloat(),
        onWatchNow = onWatchNow,
        onCancel = onCancel,
        modifier = modifier
    )
}

@Composable
private fun ReminderCard(
    title: String,
    detail: String,
    progress: Float?,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    Column(
        modifier = modifier
            .widthIn(max = if (isTv) 560.dp else 420.dp)
            .background(ObsidianSurface.copy(alpha = 0.96f), RoundedCornerShape(20.dp))
            .border(1.dp, CinemaGold.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = PlatinumText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (progress != null) {
            LuminaProgressBar(
                progress = { progress },
                color = CinemaGold,
                trackColor = ObsidianGlassBorder
            )
        }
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

private const val NOW_WINDOW_MS = 30_000L
private const val SOON_CARD_MS = 12_000L

@Composable
private fun CardButton(text: String, primary: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (primary) Color.Black else PlatinumText,
        modifier = Modifier
            .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .background(if (primary) CinemaGold else ObsidianGlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

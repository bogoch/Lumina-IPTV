package com.example.ui.screens

import com.example.ui.components.phoneTouchTarget
import com.example.ui.components.heCount
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ScheduledReminderRecord
import com.example.ui.components.formatTimeHm
import com.example.ui.components.luminaInteractive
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun MyRemindersDialog(
    reminders: List<ScheduledReminderRecord>,
    onWatchNow: (ScheduledReminderRecord) -> Unit,
    onCancelReminder: (ScheduledReminderRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas.copy(alpha = 0.80f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 640.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CinemaGold.copy(alpha = 0.18f))
                                .border(1.dp, CinemaGold.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "התזכורות שלי",
                                tint = CinemaGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "התזכורות שלי",
                                style = MaterialTheme.typography.titleLarge,
                                color = PlatinumText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (reminders.isEmpty()) {
                                    "אין תזכורות פעילות כרגע"
                                } else {
                                    "${heCount(reminders.size, "תזכורת אחת מתוזמנת", "תזכורות מתוזמנות")} (התראה 5 דק׳ לפני)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMutedText
                            )
                        }
                    }

                    Surface(
                        color = ObsidianSurfaceHighest,
                        shape = CircleShape,
                        modifier = Modifier
                            .phoneTouchTarget()
                            .size(40.dp)
                            .testTag("my_reminders_close_button")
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

                if (reminders.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(ObsidianSurfaceElevated)
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = SlateMutedText,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "עדיין לא קבעת תזכורות",
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText
                        )
                        Text(
                            text = "לחץ על סמל הפעמון בלוח השידורים, בשורת הערב בטלוויזיה או במרכז הכדורגל כדי לקבל התראה לפני השידור.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMutedText
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(reminders, key = { it.key }) { record ->
                            ReminderItemCard(
                                record = record,
                                nowMs = nowMs,
                                onWatchNow = {
                                    onDismiss()
                                    onWatchNow(record)
                                },
                                onCancel = { onCancelReminder(record) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderItemCard(
    record: ScheduledReminderRecord,
    nowMs: Long,
    onWatchNow: () -> Unit,
    onCancel: () -> Unit
) {
    val diffMs = record.startTimeMs - nowMs
    val isLiveNow = diffMs <= 0L
    val countdownText = when {
        isLiveNow -> "משודר עכשיו"
        diffMs < 60 * 60_000L -> {
            val mins = ((diffMs / 60_000L).coerceAtLeast(1L))
            "מתחיל בעוד $mins דקות"
        }
        diffMs < 24 * 3_600_000L -> {
            val hours = diffMs / 3_600_000L
            val mins = (diffMs % 3_600_000L) / 60_000L
            if (mins > 0) "מתחיל בעוד $hours ש׳ ו-$mins דק׳" else "מתחיל בעוד $hours שעות"
        }
        else -> {
            val days = diffMs / (24 * 3_600_000L)
            "בעוד $days ימים"
        }
    }

    val accentColor = when {
        isLiveNow -> LiveCrimson
        record.isFootballFixture -> PitchGreen
        else -> ElectricSapphire
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accentColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (record.isFootballFixture) Icons.Filled.SportsSoccer else Icons.Filled.Tv,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = record.programTitle,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.channelName} • ${formatReminderDateHe(record.startTimeMs, nowMs)} ${formatTimeHm(record.startTimeMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countdownText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isLiveNow) LiveCrimsonText else CinemaGold,
                fontWeight = FontWeight.Medium
            )
        }

        Surface(
            color = accentColor.copy(alpha = 0.22f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .testTag("reminder_watch_${record.key}")
                .luminaInteractive(
                    shape = RoundedCornerShape(10.dp),
                    unfocusedBorderColor = accentColor.copy(alpha = 0.55f),
                    onClick = onWatchNow
                )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "עבור לשידור",
                    tint = PlatinumText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Surface(
            color = ObsidianSurfaceHighest,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .testTag("reminder_cancel_${record.key}")
                .luminaInteractive(
                    shape = RoundedCornerShape(10.dp),
                    onClick = onCancel
                )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "בטל תזכורת",
                    tint = LiveCrimson,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun formatReminderDateHe(epochMs: Long, nowMs: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = epochMs }
    val today = Calendar.getInstance().apply { timeInMillis = nowMs }
    val tomorrow = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
    }
    return when {
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "היום"
        target.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR) -> "מחר"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(epochMs))
    }
}

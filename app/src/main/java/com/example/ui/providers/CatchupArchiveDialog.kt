package com.example.ui.providers

import com.example.ui.components.Bidi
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.components.formatTimeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.CatchupDialogState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatchupArchiveDialog(
    state: CatchupDialogState,
    onPlayProgram: (CachedChannelEntity, CachedEpgEntity) -> Unit,
    onPlayManualOffset: (CachedChannelEntity, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val channel = when (state) {
        CatchupDialogState.None -> return
        is CatchupDialogState.Loading -> state.channel
        is CatchupDialogState.Ready -> state.channel
    }

    // TV: the remote starts on the first time jump; while the archive loads, on "close".
    val isReady = state is CatchupDialogState.Ready
    val initialFocus = rememberTvInitialFocus(isReady)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .then(initialFocus.container)
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianCanvas)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianSurfaceElevated),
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
                        Icon(Icons.Filled.LiveTv, contentDescription = null, tint = ElectricSapphire)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ארכיון • ${Bidi.isolate(channel.name)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val daysText = if (channel.tvArchiveDurationDays > 0) {
                        "צפייה בשידורים מהעבר (עד ${channel.tvArchiveDurationDays} ימים אחורה)"
                    } else {
                        "צפייה בשידורים ששודרו בעבר"
                    }
                    Text(
                        text = daysText,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("catchup_dialog_close")
                        .then(if (!isReady) Modifier.focusRequester(initialFocus.requester) else Modifier)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText)
                }
            }

            when (state) {
                is CatchupDialogState.Loading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = CinemaGold)
                            Text(
                                text = "טוען תוכניות מהארכיון...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMutedText
                            )
                        }
                    }
                }

                is CatchupDialogState.Ready -> {
                    val programs = state.programs
                    val groupedByDay = remember(programs) {
                        programs.groupBy { formatDayKey(it.startTimeMs) }
                    }
                    val dayKeys = remember(groupedByDay) { groupedByDay.keys.toList() }
                    var selectedDay by remember(dayKeys) { mutableStateOf(dayKeys.firstOrNull()) }

                    // Quick Time Jump (always available even if provider EPG is sparse)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "קפיצה מהירה אחורה בזמן (Timeshift):",
                            style = MaterialTheme.typography.labelMedium,
                            color = CinemaGold
                        )
                        val offsets = listOf(
                            1 to "לפני שעה",
                            2 to "לפני שעתיים",
                            3 to "לפני 3 שעות",
                            6 to "לפני 6 שעות",
                            24 to "אתמול בשעה זו"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            offsets.forEach { (hoursAgo, label) ->
                                Surface(
                                    color = ObsidianSurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .then(
                                            if (hoursAgo == offsets.first().first) Modifier.focusRequester(initialFocus.requester)
                                            else Modifier
                                        )
                                        .luminaInteractive(
                                            shape = RoundedCornerShape(10.dp),
                                            unfocusedBorderColor = CinemaGold.copy(alpha = 0.4f),
                                            onClick = { onPlayManualOffset(channel, hoursAgo) }
                                        )
                                        .testTag("catchup_offset_${hoursAgo}h")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = CinemaGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlatinumText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (programs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "לערוץ זה אין שמות תוכניות במדריך (EPG)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "אפשר להשתמש בכפתורי \"קפיצה מהירה אחורה בזמן\" למעלה כדי לחזור לכל שעה אחורה ולנגן מההקלטה.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMutedText
                                )
                            }
                        }
                    } else {
                        // Day filter tabs
                        if (dayKeys.size > 1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(dayKeys, key = { "day_$it" }) { dayKey ->
                                    LuminaFilterPill(
                                        label = dayKey,
                                        selected = selectedDay == dayKey,
                                        onClick = { selectedDay = dayKey }
                                    )
                                }
                            }
                        }

                        val dayPrograms = groupedByDay[selectedDay].orEmpty()
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(dayPrograms, key = { "arch_${it.startTimeMs}_${it.title.hashCode()}" }) { prog ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .luminaInteractive(
                                            shape = RoundedCornerShape(14.dp),
                                            unfocusedBorderColor = ObsidianGlassBorder,
                                            onClick = { onPlayProgram(channel, prog) }
                                        )
                                        .background(ObsidianSurfaceElevated)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(CinemaGold.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "נגן מהארכיון",
                                            tint = CinemaGold,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${formatTimeHm(prog.startTimeMs)} – ${formatTimeHm(prog.endTimeMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = CinemaGold
                                        )
                                        Text(
                                            text = prog.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PlatinumText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (prog.description.isNotBlank()) {
                                            Text(
                                                text = prog.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMutedText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                CatchupDialogState.None -> Unit
            }
        }
    }
}

private fun formatDayKey(timeMs: Long): String {
    val today = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timeMs }
    val sameYear = today.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val dayDiff = if (sameYear) {
        today.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
    } else {
        -1
    }
    return when (dayDiff) {
        0 -> "היום"
        1 -> "אתמול"
        else -> SimpleDateFormat("dd/MM", Locale.US).format(Date(timeMs))
    }
}

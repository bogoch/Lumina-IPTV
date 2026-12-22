package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.iptv.MatchReminderManager
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.LuminaProgressBar
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.formatTimeHm
import com.example.ui.components.formatTimeRangeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

/**
 * Returns true if an EPG program represents a live broadcast (live sports match,
 * live studio/news event, or explicitly tagged "ישיר"/"שידור חי"/"live").
 */
internal fun isLiveBroadcastProgram(
    program: CachedEpgEntity,
    channel: CachedChannelEntity? = null
): Boolean {
    val combined = "${program.title} ${program.description}".lowercase()
    if (combined.contains("שידור ישיר") ||
        combined.contains("שידור חי") ||
        combined.contains("(ישיר)") ||
        combined.contains(" ישיר") ||
        combined.startsWith("ישיר") ||
        combined.contains("live:") ||
        combined.contains("(live)") ||
        combined.contains(" live ") ||
        combined.endsWith(" live") ||
        combined.contains("משחק חי")
    ) {
        return true
    }
    // On sports channels, detect live match matchups like "מכבי תל אביב - הפועל באר שבע" or "A נגד B"
    val chText = "${channel?.name.orEmpty()} ${channel?.categoryName.orEmpty()}".lowercase()
    val isSportsChannel = chText.contains("ספורט") || chText.contains("sport") ||
        chText.contains("one") || chText.contains("5 ") || chText.contains("5+") ||
        chText.contains("live") || chText.contains("gold") || chText.contains("stars")
    if (isSportsChannel) {
        val title = program.title.lowercase()
        val isReplay = title.contains("ש.ח") || title.contains("שידור חוזר") ||
            title.contains("תקציר") || title.contains("מגזין") || title.contains("replay")
        if (!isReplay && (title.contains(" נגד ") || title.contains(" מול ") || title.contains(" vs "))) {
            return true
        }
    }
    return false
}

internal fun channelHasLiveBroadcastNowOrSoon(
    channel: CachedChannelEntity,
    programs: List<CachedEpgEntity>,
    nowMs: Long
): Boolean {
    val soonCutoffMs = nowMs + 2L * 3_600_000L
    return programs.any { prog ->
        val relevant = (prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs) ||
            (prog.startTimeMs in nowMs..soonCutoffMs)
        relevant && isLiveBroadcastProgram(prog, channel)
    }
}

/** The guide's "live broadcasts" filter. Goes over every channel: call it off the main thread. */
internal fun channelsLiveNowOrSoon(
    channels: List<CachedChannelEntity>,
    epgMap: Map<String, List<CachedEpgEntity>>,
    nowMs: Long
): List<CachedChannelEntity> = channels.filter { ch ->
    val progs = epgMap[ch.streamId]?.takeIf { it.isNotEmpty() }
        ?: epgMap[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
        ?: emptyList()
    channelHasLiveBroadcastNowOrSoon(ch, progs, nowMs)
}

/**
 * Phone-first spacious vertical EPG cards:
 * Shows each channel's currently airing show (with progress bar) + next 2 upcoming shows
 * with 1-tap reminder toggle, prominent Play button, and full 24h schedule button.
 */
@Composable
internal fun MobileEpgCardsList(
    channels: List<CachedChannelEntity>,
    epgMap: Map<String, List<CachedEpgEntity>>,
    scheduledReminderKeys: Set<String>,
    /** The guide's clock. Read through derived values: a card changes when its programme does. */
    now: () -> Long,
    isLiveFilterActive: Boolean,
    isTv: Boolean,
    onPlayChannel: (CachedChannelEntity) -> Unit,
    onOpenChannelSchedule: (CachedChannelEntity) -> Unit,
    onLongClickChannel: (CachedChannelEntity) -> Unit,
    rowFocusModifier: (String) -> Modifier = { Modifier },
    onToggleReminder: (CachedChannelEntity, CachedEpgEntity) -> Unit
) {
    if (channels.isEmpty()) {
        SimpleEmptyState(
            title = if (isLiveFilterActive) "אין כרגע שידורים ישירים מתויגים" else "אין ערוצים להצגה",
            description = if (isLiveFilterActive) {
                "כבה את סינון 'שידורים ישירים' כדי לראות את כל לוח השידורים."
            } else {
                "בחר קטגוריה אחרת או רענן את לוח השידורים."
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 6.dp,
            bottom = if (isTv) 48.dp else 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(channels, key = { "epg_card_${it.uid}" }) { channel ->
            val programs = remember(epgMap, channel.streamId, channel.epgChannelId) {
                (epgMap[channel.streamId]?.takeIf { it.isNotEmpty() }
                    ?: epgMap[channel.epgChannelId]?.takeIf { channel.epgChannelId.isNotBlank() && it.isNotEmpty() }
                    ?: emptyList()).sortedBy { it.startTimeMs }
            }
            val cardNowMs by remember(programs) {
                derivedStateOf { GuideClock.lastChangeMs(programs, now()) }
            }
            val nowMs = cardNowMs
            val currentProg = remember(programs, nowMs) {
                programs.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
            }
            val upcomingProgs = remember(programs, nowMs) {
                programs.filter { it.startTimeMs > nowMs }.take(2)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("epg_mobile_card_${channel.streamId}")
                    .then(rowFocusModifier(channel.streamId))
                    .luminaInteractive(
                        shape = RoundedCornerShape(20.dp),
                        tvScale = 1.02f,
                        unfocusedBorderColor = ObsidianGlassBorder,
                        onClick = { onOpenChannelSchedule(channel) },
                        onLongClick = { onLongClickChannel(channel) }
                    )
                    .background(ObsidianSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: Logo + Channel Name + Play button + Full Schedule pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurfaceElevated)
                            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp)),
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
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = channel.name,
                                tint = ElectricSapphire,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = channel.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Prominent "ללוח המלא" pill
                    Surface(
                        color = ElectricSapphire.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("epg_card_schedule_btn_${channel.streamId}")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                unfocusedBorderColor = ElectricSapphire.copy(alpha = 0.55f),
                                onClick = { onOpenChannelSchedule(channel) }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "לוח שידורים מלא",
                                tint = ElectricSapphire,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "לוח מלא",
                                style = MaterialTheme.typography.labelMedium,
                                color = PlatinumText
                            )
                        }
                    }

                    // Play Live button (44dp+ touch target)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("epg_card_play_btn_${channel.streamId}")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                unfocusedBorderColor = ElectricSapphire,
                                onClick = { onPlayChannel(channel) }
                            )
                            .background(ElectricSapphire),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "צפה בערוץ ${channel.name}",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Now Playing Block
                if (currentProg != null) {
                    val isLiveTagged = isLiveBroadcastProgram(currentProg, channel)
                    val span = (currentProg.endTimeMs - currentProg.startTimeMs).coerceAtLeast(1L)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isLiveTagged) LiveCrimson.copy(alpha = 0.14f)
                                else ElectricSapphire.copy(alpha = 0.12f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isLiveTagged) LiveCrimson.copy(alpha = 0.5f)
                                else ElectricSapphire.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiveBadge()
                                Text(
                                    text = if (isLiveTagged) "שידור ישיר" else "משודר כעת",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiveTagged) LiveCrimsonText else ElectricSapphire,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = formatTimeRangeHm(currentProg.startTimeMs, currentProg.endTimeMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = PlatinumText
                            )
                        }
                        Text(
                            text = currentProg.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        LuminaProgressBar(
                            progress = { ((now() - currentProg.startTimeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = LiveCrimson,
                            trackColor = ObsidianSurfaceElevated
                        )
                    }
                } else {
                    Text(
                        text = "אין כרגע תוכנית מתוזמנת בלוח השידורים — הקש לצפייה או לבדיקת הלוח המלא",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText
                    )
                }

                // Next 2 Upcoming Shows with 1-tap reminder toggle
                if (upcomingProgs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        upcomingProgs.forEach { nextProg ->
                            val remKey = MatchReminderManager.reminderKey(channel.streamId, nextProg.startTimeMs)
                            val isReminded = remKey in scheduledReminderKeys
                            val isNextLive = isLiveBroadcastProgram(nextProg, channel)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .luminaInteractive(
                                        shape = RoundedCornerShape(10.dp),
                                        tvScale = 1.02f,
                                        unfocusedBorderColor = if (isReminded) CinemaGold.copy(alpha = 0.65f) else ObsidianGlassBorder.copy(alpha = 0.6f),
                                        onClick = { onToggleReminder(channel, nextProg) }
                                    )
                                    .background(
                                        if (isReminded) CinemaGold.copy(alpha = 0.12f)
                                        else ObsidianSurfaceElevated.copy(alpha = 0.72f)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatTimeHm(nextProg.startTimeMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isNextLive) LiveCrimsonText else CinemaGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = nextProg.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlatinumText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                    contentDescription = if (isReminded) "בטל תזכורת" else "קבע תזכורת",
                                    tint = if (isReminded) CinemaGold else SlateMutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

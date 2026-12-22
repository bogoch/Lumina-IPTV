package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.Bidi
import com.example.ui.components.formatTimeRangeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.EpgNowNext

/**
 * Long-press / Android TV Menu-key quick actions sheet for any live TV channel.
 * Provides large, D-Pad & thumb-friendly actions without hunting for tiny icons.
 */
@Composable
fun ChannelQuickActionsDialog(
    channel: CachedChannelEntity,
    nowNext: EpgNowNext,
    isFavorite: Boolean,
    canMultiView: Boolean,
    onWatchLive: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenArchive: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMultiView: () -> Unit,
    onHide: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmHideFavorite by remember(channel.uid) { mutableStateOf(false) }
    val isTv = LocalIsTvMode.current
    val currentProg = nowNext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianCanvas,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(if (isTv) 0.56f else 0.92f)
                .widthIn(max = 520.dp)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .testTag("channel_quick_actions_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 8.dp else 12.dp)
            ) {
                // Header: Channel logo + name + currently airing show
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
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
                                    .padding(6.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = channel.name,
                                tint = ElectricSapphire,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (currentProg != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiveBadge()
                                Text(
                                    text = menuNowPlayingLine(currentProg),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = channel.categoryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_quick_actions_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "סגור", tint = SlateMutedText)
                    }
                }

                // Action 1: Watch Live (Primary)
                QuickActionRowButton(
                    icon = Icons.Filled.PlayArrow,
                    title = "צפה עכשיו בשידור חי",
                    subtitle = currentProg?.title ?: "פתח את הערוץ במסך מלא",
                    accentColor = ElectricSapphire,
                    highlightFill = true,
                    testTag = "quick_action_watch_live",
                    onClick = {
                        onDismiss()
                        onWatchLive()
                    }
                )

                // Action 2: Full 24h Schedule
                QuickActionRowButton(
                    icon = Icons.Filled.CalendarMonth,
                    title = "לוח שידורים מלא (24 שעות)",
                    subtitle = "כל התוכניות של היום ומחר כולל תזכורות",
                    accentColor = ElectricSapphire,
                    highlightFill = false,
                    testTag = "quick_action_schedule",
                    onClick = {
                        onDismiss()
                        onOpenSchedule()
                    }
                )

                // Action 3: Catch-Up Archive (when supported)
                if (channel.tvArchive) {
                    QuickActionRowButton(
                        icon = Icons.Filled.History,
                        title = "פתח ארכיון (Catch-Up)",
                        subtitle = "צפה בשידורים מהימים האחרונים",
                        accentColor = CinemaGold,
                        highlightFill = false,
                        testTag = "quick_action_archive",
                        onClick = {
                            onDismiss()
                            onOpenArchive()
                        }
                    )
                }

                // Action 4: Toggle Favorite
                QuickActionRowButton(
                    icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    title = if (isFavorite) "הסר ממועדפים" else "הוסף למועדפים",
                    subtitle = if (isFavorite) "הערוץ שמור ברשימת המועדפים שלך" else "גישה מהירה מהמסך הראשי והזפזופ",
                    accentColor = CinemaGold,
                    highlightFill = false,
                    testTag = "quick_action_favorite",
                    onClick = {
                        onToggleFavorite()
                        onDismiss()
                    }
                )

                // Action 5: Multi-View
                if (canMultiView) {
                    QuickActionRowButton(
                        icon = Icons.Filled.Splitscreen,
                        title = "פתח במסך מפוצל (Multi-View)",
                        subtitle = "צפה ב-2 ערוצים במקביל על אותו מסך",
                        accentColor = ElectricSapphire,
                        highlightFill = false,
                        testTag = "quick_action_multiview",
                        onClick = {
                            onDismiss()
                            onOpenMultiView()
                        }
                    )
                }

                // Action 6: Hide (a favourite asks once more, in the same place)
                QuickActionRowButton(
                    icon = Icons.Filled.VisibilityOff,
                    title = if (confirmHideFavorite) "זה ערוץ מועדף. להסתיר בכל זאת?" else "הסתרת הערוץ",
                    subtitle = when {
                        confirmHideFavorite -> "לחץ שוב לאישור. הוא יישאר שמור במועדפים"
                        else -> "אפשר להחזיר בהגדרות, תחת ערוצים וסנכרון"
                    },
                    accentColor = if (confirmHideFavorite) CinemaGold else SlateMutedText,
                    highlightFill = confirmHideFavorite,
                    testTag = "quick_action_hide",
                    onClick = {
                        if (isFavorite && !confirmHideFavorite) {
                            confirmHideFavorite = true
                        } else {
                            onDismiss()
                            onHide()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickActionRowButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    highlightFill: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.03f,
                unfocusedBorderColor = if (highlightFill) accentColor.copy(alpha = 0.7f) else ObsidianGlassBorder,
                onClick = onClick
            )
            .background(
                if (highlightFill) accentColor.copy(alpha = 0.22f) else ObsidianSurface
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The header's "now" line: the time comes first, so a narrow menu only ever cuts the title. */
internal fun menuNowPlayingLine(prog: CachedEpgEntity): String = listOf(
    formatTimeRangeHm(prog.startTimeMs, prog.endTimeMs),
    Bidi.isolate(prog.title)
).filter { it.isNotEmpty() }.joinToString(" • ")

package com.example.ui.player

import com.example.ui.components.phoneTouchTarget
import com.example.ui.components.Bidi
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
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Cast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.ui.components.StreamQualityChip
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
import coil.compose.AsyncImage
import com.example.data.football.FootballFixture
import com.example.data.football.FootballMatchDetails
import com.example.data.football.LineupPlayer
import com.example.data.football.MatchStatRow
import com.example.data.football.MatchTimelineEvent
import com.example.data.local.AspectRatioMode
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.ElectricSapphireBright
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
    onSendToTv: (() -> Unit)? = null,
    onCast: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    PlayerInlineDialog(onDismiss = onDismiss, maxWidth = 520.dp) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                    // On a TV the tiles may not all fit: scroll instead of cutting the last row.
                    .verticalScroll(rememberScrollState())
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
                            .phoneTouchTarget()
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
                        label = if (audioDelayMs > 0) "סנכרון שמע (${Bidi.signed(audioDelayMs)} מ״ש)" else "תיקון סנכרון שמע",
                        tint = if (audioDelayMs > 0) CinemaGold else PlatinumText,
                        modifier = tileMod.testTag("player_more_audio_sync"),
                        onClick = { onDismiss(); onOpenAudioSync() }
                    )
                    if (!isTv) {
                        MoreOptionTile(
                            icon = Icons.Filled.Headphones,
                            label = if (isAudioOnlyMode) "חזור לווידאו" else "שמע ברקע (מסך כבוי)",
                            tint = if (isAudioOnlyMode) ElectricSapphireBright else ElectricSapphire,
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
                            tint = ElectricSapphire,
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
                            tint = ElectricSapphire,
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
                    if (!isTv && onCast != null) {
                        MoreOptionTile(
                            icon = Icons.Filled.Cast,
                            label = "Chromecast",
                            modifier = tileMod,
                            onClick = { onDismiss(); onCast() }
                        )
                    }
                    if (!isTv && onSendToTv != null) {
                        MoreOptionTile(
                            icon = Icons.Filled.Tv,
                            label = "שלח לטלוויזיה",
                            tint = CinemaGold,
                            modifier = tileMod,
                            onClick = { onDismiss(); onSendToTv() }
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
            .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = onClick)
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
    onDismiss: () -> Unit,
    /** What the player measured for the stream playing now, e.g. "1080p · 50fps · HEVC". */
    currentQualityLabel: String? = null
) {
    val firstRowFocus = remember { FocusRequester() }
    PlayerInlineDialog(onDismiss = onDismiss, maxWidth = 520.dp, initialFocus = firstRowFocus) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .fillMaxHeight(0.7f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = ElectricSapphire, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "החלף מקור / גיבוי",
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "פעיל כעת: ${Bidi.isolate(currentChannelTitle)}" +
                                (currentQualityLabel?.let { "  •  \u2066$it\u2069" } ?: ""),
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
                            .phoneTouchTarget()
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (ch === backupChannels.first()) Modifier.focusRequester(firstRowFocus)
                                    else Modifier
                                )
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    // No zoom: a zoomed full-width row stuck out of the panel on TV.
                                    tvScale = 1f,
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
                            // Only quality measured when this stream was actually watched;
                            // nothing for streams never played (names are often wrong).
                            StreamQualityChip(ch)
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "עבור למקור זה",
                                tint = ElectricSapphire,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.player

import com.example.ui.components.LuminaProgressBar
import com.example.ui.theme.ElectricSapphireBright
import com.example.ui.components.Bidi
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.ui.components.forChannel
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimeHm
import com.example.ui.components.formatTimeLeftHe
import com.example.ui.components.upNextLabel
import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.NextEpisodeInfo
import com.example.viewmodel.favoriteCompositeKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

internal data class StreamQualityInfo(
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val audioChannels: Int = 0,
    val codec: String = ""
) {
    /** The real picture size, e.g. "1080p" or "4K" (measured by the player, not the name). */
    val resolutionBadge: String?
        get() = when {
            height <= 0 || width <= 0 -> null
            height >= 2000 || width >= 3800 -> "4K"
            else -> "${minOf(width, height)}p"
        }

    val codecBadge: String? get() = codec.takeIf { it.isNotBlank() }

    fun toMeasured(): com.example.data.local.MeasuredQuality =
        com.example.data.local.MeasuredQuality(width, height, frameRate.roundToInt(), codec)

    val fpsBadge: String?
        get() = if (frameRate >= 48f) "${frameRate.roundToInt()}fps" else null

    val audioBadge: String?
        get() = when {
            audioChannels >= 6 -> "5.1"
            audioChannels == 2 -> "Stereo"
            else -> null
        }
}

internal sealed interface GestureHudState {
    data object None : GestureHudState
    data class Brightness(val fraction: Float) : GestureHudState
    data class Volume(val fraction: Float) : GestureHudState
    data class SeekDelta(val deltaSeconds: Int) : GestureHudState
}

internal data class SelectableTrack(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val isSelected: Boolean
)

@Composable
internal fun PlayerHudIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = PlatinumText,
    size: Dp = 48.dp,
    testTag: String? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .size(size)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .luminaInteractive(
                shape = CircleShape,
                tvScale = 1.12f,
                unfocusedBorderColor = ObsidianGlassBorder.copy(alpha = 0.8f),
                onClick = onClick
            )
            .background(ObsidianSurface.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
internal fun StreamQualityBadgeRow(
    quality: StreamQualityInfo,
    sleepTimerRemainingSec: Int?,
    isCatchup: Boolean
) {
    val badges = buildList {
        if (isCatchup) add("ארכיון" to CinemaGold)
        quality.resolutionBadge?.let {
            add(it to if (it == "4K") CinemaGold else ElectricSapphire)
        }
        quality.fpsBadge?.let { add(it to PlatinumText) }
        quality.codecBadge?.let { add(it to SlateMutedText) }
        quality.audioBadge?.let { add(it to SlateMutedText) }
        if (sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0) {
            val mins = ((sleepTimerRemainingSec + 59) / 60).coerceAtLeast(1)
            add("שינה ${mins}ד׳" to CinemaGold)
        }
    }
    if (badges.isEmpty()) return

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        badges.forEach { (label, tint) ->
            Surface(
                color = ObsidianSurfaceElevated.copy(alpha = 0.84f),
                shape = RoundedCornerShape(6.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    tint.copy(alpha = 0.45f)
                )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun GestureHudOverlay(
    state: GestureHudState,
    modifier: Modifier = Modifier
) {
    if (state is GestureHudState.None) return

    Surface(
        color = ObsidianSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianGlassBorder),
        modifier = modifier
    ) {
        when (state) {
            is GestureHudState.Brightness -> {
                val pct = (state.fraction * 100f).roundToInt().coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(176.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Brightness6,
                            contentDescription = "בהירות",
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "בהירות $pct%",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText
                        )
                    }
                    LuminaProgressBar(
                        progress = { state.fraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = CinemaGold,
                        trackColor = ObsidianSurfaceElevated
                    )
                }
            }
            is GestureHudState.Volume -> {
                val pct = (state.fraction * 100f).roundToInt().coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(176.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "עוצמת שמע",
                            tint = ElectricSapphire,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "שמע $pct%",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText
                        )
                    }
                    LuminaProgressBar(
                        progress = { state.fraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = ElectricSapphire,
                        trackColor = ObsidianSurfaceElevated
                    )
                }
            }
            is GestureHudState.SeekDelta -> {
                val forward = state.deltaSeconds > 0
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (forward) Icons.Filled.Forward10 else Icons.Filled.Replay10,
                        contentDescription = null,
                        tint = PlatinumText,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "${Bidi.signed(state.deltaSeconds)} שניות",
                        style = MaterialTheme.typography.titleMedium,
                        color = PlatinumText
                    )
                }
            }
            GestureHudState.None -> Unit
        }
    }
}

/** The guide lines of the zap banner; an empty string is a line with nothing to say. */
internal data class ZapBannerGuide(
    val now: String,
    val timeLeft: String,
    val progress: Float?,
    val next: String,
    /** False: nothing is known about the channel, and [now] says that. */
    val hasGuide: Boolean = true
)

internal fun zapBannerGuide(nowNext: EpgNowNext, nowMs: Long): ZapBannerGuide {
    val current = nowNext.current?.takeIf { it.title.isNotBlank() }
    val next = nowNext.next?.takeIf { it.title.isNotBlank() }
    if (current == null && next == null) {
        return ZapBannerGuide(now = "אין מידע בלוח השידורים", timeLeft = "", progress = null, next = "", hasGuide = false)
    }
    return ZapBannerGuide(
        now = current?.title.orEmpty(),
        timeLeft = current?.let { formatTimeLeftHe(it.endTimeMs, nowMs) }.orEmpty(),
        progress = current?.let { nowNext.progressFraction(nowMs) },
        next = next?.let { upNextLabel(isTv = true, formatTimeHm(it.startTimeMs), it.title) }.orEmpty()
    )
}

/**
 * The channel being zapped to: number, name, what is on now and next. Every line keeps its place
 * when the guide has nothing for it, so the banner stays the same size from channel to channel.
 */
@Composable
internal fun ZapBanner(
    channel: CachedChannelEntity,
    nowNext: EpgNowNext,
    modifier: Modifier = Modifier
) {
    val guide = remember(channel, nowNext) { zapBannerGuide(nowNext, System.currentTimeMillis()) }
    Surface(
        color = ObsidianSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.7f)),
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .testTag("player_zap_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.zapLine(MaterialTheme.typography.headlineSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (channel.number > 0) {
                    Text(
                        text = channel.number.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = CinemaGold
                    )
                }
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.zapLine(MaterialTheme.typography.bodyMedium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = guide.now,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (guide.hasGuide) PlatinumText else SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = guide.timeLeft,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText,
                    maxLines = 1
                )
            }
            if (guide.progress != null) {
                LuminaProgressBar(
                    progress = { guide.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = LiveCrimson,
                    trackColor = ObsidianSurfaceElevated
                )
            } else {
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = guide.next,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.zapLine(MaterialTheme.typography.bodySmall)
            )
        }
    }
}

/** One line of [style], the same height for Hebrew, Latin and empty text (their fonts differ by a pixel or two). */
@Composable
private fun Modifier.zapLine(style: TextStyle): Modifier =
    height(with(LocalDensity.current) { style.lineHeight.toDp() } + 2.dp)

private const val SEARCH_DEBOUNCE_MS = 200L

@Composable
internal fun SmartQuickZapDrawer(
    activeChannelId: String,
    contextChannels: List<CachedChannelEntity>,
    allChannels: List<CachedChannelEntity>,
    favoriteKeys: Set<String>,
    favoriteChannelOrder: List<String> = emptyList(),
    findNowNext: (String) -> EpgNowNext,
    onSelectChannel: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit,
    onClose: () -> Unit,
    /** Name of the filter last picked on this device ("" = none yet). */
    rememberedFilter: String = "",
    onRememberFilter: (String) -> Unit = {}
) {
    val isTv = LocalIsTvMode.current
    val hasDistinctContext = QuickZapList.hasDistinctContext(contextChannels, allChannels)
    var chosenFilter by remember { mutableStateOf<QuickZapFilter?>(null) }
    val filterAtOpen = remember { QuickZapFilter.fromRaw(rememberedFilter) }
    var searchQuery by remember { mutableStateOf("") }
    fun chooseFilter(filter: QuickZapFilter) {
        chosenFilter = filter
        onRememberFilter(filter.name)
    }

    // Built off the main thread (the catalog holds thousands of channels). Null only until the
    // first list is ready; after that the last list stays up while the next one is built.
    val zapList by produceState<QuickZapList?>(
        null,
        chosenFilter, searchQuery, contextChannels, allChannels, favoriteKeys, favoriteChannelOrder, activeChannelId
    ) {
        if (searchQuery.isNotBlank()) delay(SEARCH_DEBOUNCE_MS)
        value = withContext(Dispatchers.Default) {
            QuickZapList.build(
                chosen = chosenFilter,
                remembered = filterAtOpen,
                context = contextChannels,
                all = allChannels,
                favoriteKeys = favoriteKeys,
                favoriteOrder = favoriteChannelOrder,
                query = searchQuery,
                activeChannelId = activeChannelId
            )
        }
    }
    val activeFilter = chosenFilter ?: zapList?.filter
    val shownFilter = zapList?.filter
    val displayedChannels = zapList?.shown.orEmpty()
    val currentChannelIndex = zapList?.currentIndex ?: -1

    // Created again with the first list, so it opens on the playing channel.
    val isListReady = zapList != null
    val drawerListState = remember(isListReady) {
        LazyListState(firstVisibleItemIndex = (currentChannelIndex - 3).coerceAtLeast(0))
    }
    val activeChannelFocusRequester = remember { FocusRequester() }
    val firstChannelFocusRequester = remember { FocusRequester() }

    LaunchedEffect(shownFilter, currentChannelIndex, displayedChannels.size) {
        if (currentChannelIndex < 0 && displayedChannels.isNotEmpty() && isTv) {
            // The playing channel is not in this list (e.g. favourites without it): start at
            // the top instead of leaving the remote with nothing focused.
            drawerListState.scrollToItem(0)
            withFrameNanos { }
            runCatching { firstChannelFocusRequester.requestFocus() }
        }
        if (currentChannelIndex >= 0 && displayedChannels.isNotEmpty()) {
            val layoutInfo = snapshotFlow { drawerListState.layoutInfo }
                .first {
                    it.visibleItemsInfo.isNotEmpty() &&
                        (it.viewportEndOffset - it.viewportStartOffset) > 0
                }
            val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
            val avgItemHeight = layoutInfo.visibleItemsInfo
                .firstOrNull()?.size
                ?.let { it + layoutInfo.mainAxisItemSpacing }
                ?: 0
            if (viewportHeight > 0 && avgItemHeight > 0) {
                val desiredTopPx =
                    currentChannelIndex * avgItemHeight - (viewportHeight - avgItemHeight) / 2
                if (desiredTopPx <= 0) {
                    drawerListState.scrollToItem(0, 0)
                } else {
                    val topIndex = (desiredTopPx / avgItemHeight).coerceIn(0, displayedChannels.lastIndex)
                    val topOffset = (desiredTopPx % avgItemHeight).coerceAtLeast(0)
                    drawerListState.scrollToItem(topIndex, topOffset)
                }
            }
            if (isTv) {
                withFrameNanos { }
                runCatching { activeChannelFocusRequester.requestFocus() }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(if (isTv) 400.dp else 330.dp)
            .background(ObsidianSurface.copy(alpha = 0.95f))
            .border(1.dp, ObsidianGlassBorder)
            .safeDrawingPadding()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isListReady) "זפזופ מהיר (${formatCount(displayedChannels.size)})" else "זפזופ מהיר",
                style = MaterialTheme.typography.titleLarge,
                color = PlatinumText
            )
            PlayerHudIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "סגור מגירת ערוצים",
                onClick = onClose,
                testTag = "quick_zap_close_button"
            )
        }

        // Smart Filter Pills: Category / Favorites / All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasDistinctContext) {
                LuminaFilterPill(
                    label = QuickZapFilter.CONTEXT.label,
                    selected = activeFilter == QuickZapFilter.CONTEXT,
                    onClick = { chooseFilter(QuickZapFilter.CONTEXT) },
                    testTag = "quick_zap_filter_context"
                )
            }
            LuminaFilterPill(
                label = zapList?.let { "${QuickZapFilter.FAVORITES.label} (${it.favoriteCount})" }
                    ?: QuickZapFilter.FAVORITES.label,
                selected = activeFilter == QuickZapFilter.FAVORITES,
                onClick = { chooseFilter(QuickZapFilter.FAVORITES) },
                testTag = "quick_zap_filter_favorites"
            )
            LuminaFilterPill(
                label = QuickZapFilter.ALL.label,
                selected = activeFilter == QuickZapFilter.ALL,
                onClick = { chooseFilter(QuickZapFilter.ALL) },
                testTag = "quick_zap_filter_all"
            )
        }

        // Inline Quick Search
        if (!isTv) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("חיפוש ערוץ מהיר...", color = SlateMutedText) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = SlateMutedText, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "נקה", tint = SlateMutedText, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricSapphire,
                    unfocusedBorderColor = ObsidianGlassBorder,
                    focusedContainerColor = ObsidianSurfaceElevated,
                    unfocusedContainerColor = ObsidianSurfaceElevated,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_zap_search_input")
            )
        }

        if (!isListReady) {
            Spacer(Modifier.weight(1f))
        } else if (displayedChannels.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (shownFilter == QuickZapFilter.FAVORITES && searchQuery.isBlank()) {
                        "אין עדיין ערוצים במועדפים."
                    } else {
                        "לא נמצאו ערוצים תואמים."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMutedText
                )
            }
        } else {
            LazyColumn(
                state = drawerListState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(displayedChannels, key = { "zap_${it.uid}" }) { ch ->
                    val isCurrent = ch.streamId == activeChannelId
                    val nowTitle = findNowNext.forChannel(ch).current?.title
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isCurrent) Modifier.focusRequester(activeChannelFocusRequester)
                                else if (currentChannelIndex < 0 && ch === displayedChannels.first()) {
                                    Modifier.focusRequester(firstChannelFocusRequester)
                                } else Modifier
                            )
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.03f,
                                unfocusedBorderColor = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    ObsidianGlassBorder
                                },
                                onClick = {
                                    onSelectChannel(ch, zapList?.base.orEmpty())
                                    onClose()
                                }
                            )
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                else ObsidianSurfaceElevated
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (ch.logoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ch.logoUrl,
                                    contentDescription = ch.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                )
                            } else {
                                Icon(
                                    Icons.Filled.LiveTv,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ch.number}. ${ch.name}",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = nowTitle ?: ch.categoryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        com.example.ui.components.StreamQualityChip(ch)
                        if (isCurrent) {
                            LiveBadge()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SleepTimerDialog(
    remainingSeconds: Int?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit,
    /** When "until the end of the programme" would stop; null hides it (no guide data). */
    programmeStopAtMs: Long? = null,
    /** The stop time chosen that way, while such a timer is running. */
    chosenStopAtMs: Long? = null,
    onSelectProgrammeEnd: (Long) -> Unit = {}
) {
    val options = listOf(null to "כבוי", 15 to "15 דקות", 30 to "30 דקות", 45 to "45 דקות", 60 to "60 דקות", 90 to "90 דקות")
    PlayerInlineDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                // Taller than a phone held sideways.
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Bedtime, contentDescription = null, tint = CinemaGold)
                Column {
                    Text(
                        text = "טיימר שינה",
                        style = MaterialTheme.typography.titleLarge,
                        color = PlatinumText
                    )
                    if (remainingSeconds != null && remainingSeconds > 0) {
                        val m = remainingSeconds / 60
                        val s = remainingSeconds % 60
                        Text(
                            text = String.format(Locale.US, "נותרו %02d:%02d לסגירת הנגן", m, s),
                            style = MaterialTheme.typography.bodySmall,
                            color = CinemaGold
                        )
                    } else {
                        Text(
                            text = "הנגן ייעצר וייסגר אוטומטית בתום הזמן",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMutedText
                        )
                    }
                }
            }

            options.forEach { (minutes, label) ->
                val isSelected = if (minutes == null) {
                    remainingSeconds == null
                } else {
                    chosenStopAtMs == null && remainingSeconds != null && ((remainingSeconds + 59) / 60) == minutes
                }
                TrackOptionRow(
                    label = label,
                    selected = isSelected,
                    onClick = {
                        onSelectMinutes(minutes)
                        onDismiss()
                    }
                )
                // Right after "off": close to the first focus on the remote.
                if (minutes == null && programmeStopAtMs != null) {
                    TrackOptionRow(
                        label = "עד סוף התוכנית · הנגן ייסגר ב־${Bidi.ltr(formatTimeHm(programmeStopAtMs))}",
                        selected = remainingSeconds != null && chosenStopAtMs == programmeStopAtMs,
                        onClick = {
                            onSelectProgrammeEnd(programmeStopAtMs)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun NextEpisodeCountdownCard(
    nextEpisode: NextEpisodeInfo,
    secondsRemaining: Int,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricSapphire.copy(alpha = 0.6f)),
        modifier = modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth(0.9f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "הפרק הבא בעוד $secondsRemaining שניות",
                    style = MaterialTheme.typography.labelLarge,
                    color = CinemaGold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("next_episode_cancel_icon")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "בטל", tint = SlateMutedText)
                }
            }

            Text(
                text = "עונה ${nextEpisode.episode.seasonNum} • פרק ${nextEpisode.episode.episodeNum} — ${Bidi.isolate(nextEpisode.episode.title)}",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LuminaProgressBar(
                progress = { ((10 - secondsRemaining) / 10f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = ElectricSapphire,
                trackColor = ObsidianSurfaceElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayNow,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricSapphire,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("next_episode_play_now")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("נגן עכשיו")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("next_episode_dismiss")
                ) {
                    Text("ביטול")
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun TracksSelectionDialog(
    player: ExoPlayer,
    onDismiss: () -> Unit
) {
    val tracks = player.currentTracks
    val audioTracks = remember(tracks) { extractTracks(tracks, C.TRACK_TYPE_AUDIO) }
    val subtitleTracks = remember(tracks) { extractTracks(tracks, C.TRACK_TYPE_TEXT) }

    PlayerInlineDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "שמע וכתוביות",
                style = MaterialTheme.typography.headlineSmall,
                color = PlatinumText
            )

            Text(
                text = "פסי קול (${audioTracks.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (audioTracks.isEmpty()) {
                Text(
                    text = "ברירת מחדל של השידור",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )
            } else {
                audioTracks.forEach { tr ->
                    TrackOptionRow(
                        label = tr.label,
                        selected = tr.isSelected,
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setOverrideForType(
                                    TrackSelectionOverride(tr.group.mediaTrackGroup, tr.trackIndex)
                                )
                                .build()
                            onDismiss()
                        }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "כתוביות (${subtitleTracks.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            TrackOptionRow(
                label = "כבוי (ללא כתוביות)",
                selected = subtitleTracks.none { it.isSelected },
                onClick = {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    onDismiss()
                }
            )

            subtitleTracks.forEach { tr ->
                TrackOptionRow(
                    label = tr.label,
                    selected = tr.isSelected,
                    onClick = {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(
                                TrackSelectionOverride(tr.group.mediaTrackGroup, tr.trackIndex)
                            )
                            .build()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
internal fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                unfocusedBorderColor = if (selected) MaterialTheme.colorScheme.primary else ObsidianGlassBorder,
                onClick = onClick
            )
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else ObsidianSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = PlatinumText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (selected) {
            Text("פעיל", style = MaterialTheme.typography.labelSmall, color = ElectricSapphireBright)
        }
    }
}

@OptIn(UnstableApi::class)
private fun extractTracks(tracks: Tracks, trackType: Int): List<SelectableTrack> {
    val result = mutableListOf<SelectableTrack>()
    for (group in tracks.groups) {
        if (group.type != trackType) continue
        for (i in 0 until group.length) {
            val fmt = group.getTrackFormat(i)
            val lang = trackLanguageHe(fmt.language)
            val name = listOfNotNull(fmt.label?.takeIf { it.isNotBlank() }, lang)
                .distinct()
                .joinToString(" • ")
                .ifBlank { "מסלול ${result.size + 1}" }
            result.add(
                SelectableTrack(
                    label = name,
                    group = group,
                    trackIndex = i,
                    isSelected = group.isTrackSelected(i)
                )
            )
        }
    }
    return disambiguateTrackLabels(result)
}

/** Language name in Hebrew ("אנגלית"); null for "und"/"mul"/unknown codes. */
internal fun trackLanguageHe(code: String?): String? {
    val c = code?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    if (c == "und" || c == "mul" || c == "zxx" || c == "mis") return null
    val name = Locale.forLanguageTag(c).getDisplayLanguage(Locale.forLanguageTag("he"))
    return name.takeIf { it.isNotBlank() && !it.equals(c, ignoreCase = true) }
}

/** Two tracks both called "אנגלית" get their channel layout added: "אנגלית • 5.1". */
@OptIn(UnstableApi::class)
private fun disambiguateTrackLabels(list: List<SelectableTrack>): List<SelectableTrack> {
    val dupes = list.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
    if (dupes.isEmpty()) return list
    return list.map { t ->
        if (t.label !in dupes) return@map t
        val fmt = t.group.getTrackFormat(t.trackIndex)
        val extra = when (fmt.channelCount) {
            1 -> "מונו"
            2 -> "סטריאו"
            6 -> "5.1"
            8 -> "7.1"
            else -> fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.ROOT)
        }
        if (extra.isNullOrBlank()) t else t.copy(label = "${t.label} • ${Bidi.ltr(extra)}")
    }
}

internal fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

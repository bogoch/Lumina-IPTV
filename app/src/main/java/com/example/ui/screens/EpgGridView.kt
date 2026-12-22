package com.example.ui.screens

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import com.example.ui.components.LuminaProgressBar
import com.example.ui.components.formatCount
import com.example.ui.components.heCount
import com.example.ui.theme.ElectricSapphireBright
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.iptv.MatchReminderManager
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.formatTimeHm
import com.example.ui.components.formatTimeRangeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val HOURS_BEFORE_NOW = 2
private const val HOURS_AFTER_NOW = 24
private const val TOTAL_HOURS = HOURS_BEFORE_NOW + HOURS_AFTER_NOW
private const val TOTAL_MINUTES = TOTAL_HOURS * 60
private const val DP_PER_MINUTE = 4.2f

private enum class EpgPresentationMode(val labelHe: String) {
    CARDS("כרטיסים"),
    TIMELINE("ציר זמן 24ש")
}

@Composable
fun EpgGridView(
    channels: List<CachedChannelEntity>,
    epgMap: Map<String, List<CachedEpgEntity>>,
    scheduledReminderKeys: Set<String> = emptySet(),
    onPlayChannel: (CachedChannelEntity) -> Unit,
    onPlayCatchup: (CachedChannelEntity, CachedEpgEntity) -> Unit,
    onOpenArchive: (CachedChannelEntity) -> Unit,
    onOpenChannelSchedule: (CachedChannelEntity) -> Unit = {},
    /** The channel, and the rows as shown here (its neighbours). */
    onLongClickChannel: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit = { _, _ -> },
    rowFocusModifier: (String) -> Modifier = { Modifier },
    onToggleReminder: (CachedChannelEntity, CachedEpgEntity) -> Unit = { _, _ -> },
    horizontalPadding: Dp,
    isTv: Boolean,
    clock: () -> Long = System::currentTimeMillis
) {
    val isTvGrid = isTv
    // Ticks every minute. Don't read it directly in this function's body: that rebuilds the whole
    // guide on each tick. Rows read it through derived values and drawing/placement lambdas.
    val openedAtMs = remember { clock() }
    val now = remember { mutableLongStateOf(openedAtMs) }
    var presentationMode by rememberSaveable(isTv) {
        mutableStateOf(if (isTv) EpgPresentationMode.TIMELINE else EpgPresentationMode.CARDS)
    }
    var liveBroadcastsOnly by rememberSaveable { mutableStateOf(false) }

    var windowStartMs by remember { mutableLongStateOf(GuideClock.windowStartMs(openedAtMs, HOURS_BEFORE_NOW)) }
    // Reads the guide of every channel, so it runs off the main thread, when the channels or the
    // guide change and on each tick of the clock. Null until the first answer.
    val liveChannelsFiltered by produceState<List<CachedChannelEntity>?>(null, channels, epgMap) {
        snapshotFlow { now.longValue }.collectLatest { nowMs ->
            value = withContext(Dispatchers.Default) { channelsLiveNowOrSoon(channels, epgMap, nowMs) }
        }
    }
    val displayedChannels = if (liveBroadcastsOnly) liveChannelsFiltered.orEmpty() else channels
    // Coming back to the tab with the filter on: no rows until its first answer. Showing every channel
    // meanwhile would also lose the place in the list.
    val isWaitingForFilter = liveBroadcastsOnly && liveChannelsFiltered == null
    val halfHourMs = 30L * 60_000L
    val windowEndMs = windowStartMs + TOTAL_MINUTES * 60_000L

    val totalTimelineWidth = (TOTAL_MINUTES * DP_PER_MINUTE).dp
    fun nowOffsetDp(nowMs: Long = now.longValue, startMs: Long = windowStartMs): Dp =
        (((nowMs - startMs) / 60_000f).coerceIn(0f, TOTAL_MINUTES.toFloat()) * DP_PER_MINUTE).dp

    val channelColWidth = if (isTv) 168.dp else 124.dp
    val rowHeight = if (isTv) 78.dp else 72.dp
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val totalTimelineWidthPx = remember(totalTimelineWidth, density) {
        with(density) { totalTimelineWidth.toPx() }
    }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val maxScrollPx = (totalTimelineWidthPx - viewportWidthPx.toFloat()).coerceAtLeast(0f)

    // Single source of truth for synchronized horizontal scrolling across ruler + every LazyColumn row
    val scrollOffset = remember { Animatable(0f) }
    var hasInitializedScroll by remember { mutableStateOf(false) }
    val decaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 1.6f) }

    LaunchedEffect(maxScrollPx) {
        scrollOffset.updateBounds(lowerBound = 0f, upperBound = maxScrollPx)
        if (!hasInitializedScroll && viewportWidthPx > 0) {
            hasInitializedScroll = true
            val nowTargetPx = with(density) { (nowOffsetDp() - 24.dp).coerceAtLeast(0.dp).toPx() }
            scrollOffset.snapTo(nowTargetPx.coerceIn(0f, maxScrollPx))
        }
    }

    // The programme the remote is on, as channel uid to end time (null: not on a programme).
    val focusedProgramme = remember { arrayOfNulls<Pair<String, Long>>(1) }
    val gridHasFocus = remember { booleanArrayOf(false) }
    // The focused programme left the window: its row's programme on now takes the focus.
    var refocusChannelUid by remember { mutableStateOf<String?>(null) }
    val refocusRequester = remember { FocusRequester() }
    LaunchedEffect(refocusChannelUid) {
        if (refocusChannelUid != null) {
            withFrameNanos { }
            runCatching { refocusRequester.requestFocus() }
            refocusChannelUid = null
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestMaxScrollPx by rememberUpdatedState(maxScrollPx)
    val latestClock by rememberUpdatedState(clock)
    LaunchedEffect(lifecycle, density) {
        GuideClock.run(lifecycle, { latestClock() }) { nowMs ->
            val newStart = GuideClock.windowStartMs(nowMs, HOURS_BEFORE_NOW)
            if (newStart != windowStartMs) {
                val target = with(density) {
                    GuideClock.scrollAfterWindowMove(
                        scrollPx = scrollOffset.value,
                        shiftPx = ((newStart - windowStartMs) / 60_000f * DP_PER_MINUTE).dp.toPx(),
                        oldNowPx = nowOffsetDp().toPx(),
                        newNowPx = nowOffsetDp(nowMs, newStart).toPx(),
                        viewportPx = viewportWidthPx.toFloat(),
                        marginPx = 24.dp.toPx(),
                        maxPx = latestMaxScrollPx
                    )
                }
                // Scroll and window change in the same frame, so the picture doesn't jump.
                scrollOffset.snapTo(target)
                windowStartMs = newStart
                focusedProgramme[0]?.let { (uid, endMs) ->
                    if (gridHasFocus[0] && endMs <= newStart) refocusChannelUid = uid
                }
            }
            now.longValue = nowMs
        }
    }

    fun jumpToTimestamp(targetMs: Long) {
        val targetMin = ((targetMs - windowStartMs) / 60_000f).coerceIn(0f, TOTAL_MINUTES.toFloat())
        val targetPx = with(density) {
            ((targetMin * DP_PER_MINUTE).dp - 24.dp).coerceAtLeast(0.dp).toPx()
        }.coerceIn(0f, maxScrollPx)
        scope.launch {
            scrollOffset.animateTo(targetPx, animationSpec = tween(durationMillis = 280))
        }
    }

    // TV remote: the timeline moves by translation, not by a scroll container, so focusing
    // a programme outside the visible window would not bring it into view by itself.
    fun revealOnTimeline(startDp: Dp, widthDp: Dp) {
        if (viewportWidthPx <= 0) return
        val margin = with(density) { 24.dp.toPx() }
        val start = with(density) { startDp.toPx() }
        val end = start + with(density) { widthDp.toPx() }
        val current = scrollOffset.value
        val target = when {
            start < current + margin -> start - margin
            end > current + viewportWidthPx - margin -> minOf(start - margin, end - viewportWidthPx + margin)
            else -> return
        }.coerceIn(0f, maxScrollPx)
        // A spring keeps its speed when redirected, so holding Right/Left glides instead of
        // restarting a slow-start tween on every step.
        scope.launch {
            scrollOffset.animateTo(
                target,
                animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.5f)
            )
        }
    }

    val timelineDragState = rememberDraggableState { delta ->
        val next = (scrollOffset.value - delta).coerceIn(0f, maxScrollPx)
        scope.launch { scrollOffset.snapTo(next) }
    }

    fun eveningTargetMs(): Long {
        val nowMs = now.longValue
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis < nowMs - 2L * 3_600_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis.coerceIn(windowStartMs, windowEndMs - 3_600_000L)
    }

    val midnightSlotIndices = remember(windowStartMs) {
        val slots = TOTAL_MINUTES / 30
        val set = HashSet<Int>()
        val cal = Calendar.getInstance()
        for (slot in 0 until slots) {
            cal.timeInMillis = windowStartMs + slot * halfHourMs
            if (cal.get(Calendar.HOUR_OF_DAY) == 0 && cal.get(Calendar.MINUTE) < 30) {
                set.add(slot)
            }
        }
        set
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding)
    ) {
        // Presentation Switcher (Phone Cards vs 24h Horizontal Timeline) + Live Broadcasts Now Filter
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "epg_mode_cards") {
                LuminaFilterPill(
                    label = EpgPresentationMode.CARDS.labelHe,
                    selected = presentationMode == EpgPresentationMode.CARDS,
                    onClick = { presentationMode = EpgPresentationMode.CARDS },
                    testTag = "epg_mode_cards"
                )
            }
            item(key = "epg_mode_timeline") {
                LuminaFilterPill(
                    label = EpgPresentationMode.TIMELINE.labelHe,
                    selected = presentationMode == EpgPresentationMode.TIMELINE,
                    onClick = { presentationMode = EpgPresentationMode.TIMELINE },
                    testTag = "epg_mode_timeline"
                )
            }
            item(key = "epg_filter_live_now") {
                val liveCount = liveChannelsFiltered?.size ?: 0
                val liveLabel = if (liveCount > 0) {
                    "שידורים ישירים · ${formatCount(liveCount)}"
                } else {
                    "שידורים ישירים"
                }
                LuminaFilterPill(
                    label = liveLabel,
                    liveDot = true,
                    selected = liveBroadcastsOnly,
                    onClick = { liveBroadcastsOnly = !liveBroadcastsOnly },
                    testTag = "epg_filter_live_broadcasts"
                )
            }
        }

        if (presentationMode == EpgPresentationMode.CARDS) {
            if (isWaitingForFilter) return
            MobileEpgCardsList(
                channels = displayedChannels,
                epgMap = epgMap,
                scheduledReminderKeys = scheduledReminderKeys,
                now = { now.longValue },
                isLiveFilterActive = liveBroadcastsOnly,
                isTv = isTv,
                onPlayChannel = onPlayChannel,
                onOpenChannelSchedule = onOpenChannelSchedule,
                onLongClickChannel = { onLongClickChannel(it, displayedChannels) },
                rowFocusModifier = rowFocusModifier,
                onToggleReminder = onToggleReminder
            )
            return
        }

        // Quick Time Jump Bar (24-hour navigation)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "jump_now") {
                LuminaFilterPill(
                    label = "עכשיו (${formatTimeHm(now.longValue)})",
                    selected = true,
                    onClick = { jumpToTimestamp(now.longValue) },
                    testTag = "epg_quick_now"
                )
            }
            item(key = "jump_plus3") {
                LuminaFilterPill(
                    label = "+3 שעות",
                    selected = false,
                    onClick = { jumpToTimestamp(now.longValue + 3L * 3_600_000L) },
                    testTag = "epg_quick_plus3"
                )
            }
            item(key = "jump_plus6") {
                LuminaFilterPill(
                    label = "+6 שעות",
                    selected = false,
                    onClick = { jumpToTimestamp(now.longValue + 6L * 3_600_000L) },
                    testTag = "epg_quick_plus6"
                )
            }
            item(key = "jump_evening") {
                LuminaFilterPill(
                    label = "הערב 20:00",
                    selected = false,
                    onClick = { jumpToTimestamp(eveningTargetMs()) },
                    testTag = "epg_quick_evening"
                )
            }
            item(key = "jump_plus12") {
                LuminaFilterPill(
                    label = "+12 שעות",
                    selected = false,
                    onClick = { jumpToTimestamp(now.longValue + 12L * 3_600_000L) },
                    testTag = "epg_quick_plus12"
                )
            }
            item(key = "jump_plus18") {
                LuminaFilterPill(
                    label = "+18 שעות",
                    selected = false,
                    onClick = { jumpToTimestamp(now.longValue + 18L * 3_600_000L) },
                    testTag = "epg_quick_plus18"
                )
            }
        }

        // Sticky Time Ruler Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // "Jump to Now" corner cell
            Box(
                modifier = Modifier
                    .width(channelColWidth)
                    .fillMaxHeight()
                    .luminaInteractive(shape = RoundedCornerShape(10.dp), tvScale = 1f, onClick = { jumpToTimestamp(now.longValue) })
                    .padding(horizontal = 10.dp)
                    .testTag("epg_jump_to_now"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LiveCrimson)
                    )
                    Text(
                        text = "לוח מלא • 24ש",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PlatinumText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Synchronized LTR Time Ruler driven by single scrollOffset
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds()
                        .onSizeChanged { viewportWidthPx = it.width }
                        .draggable(
                            state = timelineDragState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = { velocity ->
                                scope.launch {
                                    scrollOffset.animateDecay(-velocity, decaySpec)
                                }
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .width(totalTimelineWidth)
                            .fillMaxHeight()
                            .graphicsLayer { translationX = -scrollOffset.value }
                    ) {
                        val slotCount = TOTAL_MINUTES / 30
                        for (slot in 0 until slotCount) {
                            val slotTimeMs = windowStartMs + slot * halfHourMs
                            val xDp = (slot * 30 * DP_PER_MINUTE).dp
                            val isMidnight = slot in midnightSlotIndices
                            val midnightDay by remember(slotTimeMs) {
                                derivedStateOf { formatDayShortHe(slotTimeMs, now.longValue) }
                            }
                            Row(
                                modifier = Modifier
                                    .absoluteOffset(x = xDp)
                                    .width((30 * DP_PER_MINUTE).dp)
                                    .fillMaxHeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (isMidnight) 2.dp else 1.dp)
                                        .fillMaxHeight(if (isMidnight) 0.85f else 0.55f)
                                        .background(if (isMidnight) CinemaGold else ObsidianGlassBorder)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isMidnight) {
                                        "$midnightDay 00:00"
                                    } else {
                                        formatTimeHm(slotTimeMs)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isMidnight) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isMidnight) CinemaGold else SlateMutedText,
                                    maxLines = 1
                                )
                            }
                        }

                        // Glowing red "Now" marker on ruler
                        Box(
                            modifier = Modifier
                                .absoluteOffset { IntOffset(nowOffsetDp().roundToPx(), 0) }
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(LiveCrimson)
                        )
                    }
                }
            }
        }

        if (isWaitingForFilter) return

        // Scrollable Channel Rows
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { gridHasFocus[0] = it.hasFocus },
            contentPadding = PaddingValues(
                top = 6.dp,
                bottom = if (isTv) 48.dp else 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(displayedChannels, key = { "epg_grid_${it.uid}" }) { channel ->
                val programs = remember(epgMap, channel.epgChannelId, channel.streamId, windowStartMs, windowEndMs) {
                    val raw = epgMap[channel.streamId]?.takeIf { it.isNotEmpty() }
                        ?: epgMap[channel.epgChannelId]?.takeIf { channel.epgChannelId.isNotBlank() && it.isNotEmpty() }
                        ?: emptyList()
                    raw.filter { it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs }
                        .sortedBy { it.startTimeMs }
                }
                // Changes only when a programme of this row starts or ends, not every minute.
                val rowNowMs by remember(programs) {
                    derivedStateOf { GuideClock.lastChangeMs(programs, now.longValue) }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianSurface)
                        .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sticky Channel Info Cell (tap opens full-day schedule, long-press opens Quick Menu!)
                    Row(
                        modifier = Modifier
                            .width(channelColWidth)
                            .fillMaxHeight()
                            .then(rowFocusModifier(channel.streamId))
                            .luminaInteractive(
                                shape = RoundedCornerShape(10.dp),
                                tvScale = 1.02f,
                                onFocused = { focusedProgramme[0] = null },
                                onClick = { onOpenChannelSchedule(channel) },
                                onLongClick = { onLongClickChannel(channel, displayedChannels) }
                            )
                            .background(ObsidianSurfaceElevated.copy(alpha = 0.65f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("epg_channel_cell_${channel.streamId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianSurface)
                                // Phone: tap the logo to play straight away. TV: no extra remote stop
                                // inside the cell (OK opens the schedule, long press the actions).
                                .then(if (isTvGrid) Modifier else Modifier.clickable { onPlayChannel(channel) }),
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
                                    Icons.Filled.LiveTv,
                                    contentDescription = null,
                                    tint = ElectricSapphire,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = PlatinumText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Hint only: the whole cell already opens the schedule.
                                Surface(
                                    color = ElectricSapphire.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "לוח",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricSapphireBright,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                if (channel.tvArchive) {
                                    // Phone: tap target for the archive. TV: archive is in the long-press menu.
                                    Surface(
                                        color = CinemaGold.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = if (isTvGrid) {
                                            Modifier.semantics { contentDescription = "יש ארכיון" }
                                        } else {
                                            Modifier
                                                .semantics { contentDescription = "ארכיון" }
                                                .clickable { onOpenArchive(channel) }
                                        }
                                    ) {
                                        Text(
                                            text = "↺",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CinemaGold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Synchronized Horizontal Timeline Programs — pixel-locked via graphicsLayer
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clipToBounds()
                                .draggable(
                                    state = timelineDragState,
                                    orientation = Orientation.Horizontal,
                                    onDragStopped = { velocity ->
                                        scope.launch {
                                            scrollOffset.animateDecay(-velocity, decaySpec)
                                        }
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(totalTimelineWidth)
                                    .fillMaxHeight()
                                    .graphicsLayer { translationX = -scrollOffset.value }
                            ) {
                                if (programs.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .absoluteOffset { IntOffset((nowOffsetDp() - 12.dp).coerceAtLeast(0.dp).roundToPx(), 0) }
                                            .width(260.dp)
                                            .fillMaxHeight()
                                            .then(if (channel.uid == refocusChannelUid) Modifier.focusRequester(refocusRequester) else Modifier)
                                            .padding(4.dp)
                                            .luminaInteractive(
                                                shape = RoundedCornerShape(10.dp),
                                                tvScale = 1f,
                                                onFocused = {
                                                    focusedProgramme[0] = null
                                                    revealOnTimeline((nowOffsetDp() - 12.dp).coerceAtLeast(0.dp), 260.dp)
                                                },
                                                onClick = { onPlayChannel(channel) }
                                            )
                                            .background(ObsidianSurfaceElevated.copy(alpha = 0.5f))
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                            Text(
                                                text = "אין לוח שידורים — לחץ לצפייה ישירה",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    val refocusProgramme = if (channel.uid == refocusChannelUid) {
                                        programs.firstOrNull { it.endTimeMs > rowNowMs } ?: programs.last()
                                    } else null
                                    // key: a programme that leaves the window must not hand its box
                                    // (and the remote's focus) to the next one.
                                    programs.forEachIndexed { index, prog -> key(prog.startTimeMs) {
                                        val clampedStart = prog.startTimeMs.coerceAtLeast(windowStartMs)
                                        val clampedEnd = prog.endTimeMs.coerceAtMost(windowEndMs)
                                        val startMin = (clampedStart - windowStartMs) / 60_000f
                                        // Short fillers (2-5 min) get a minimum width so they stay reachable,
                                        // but never reach into the next programme (that gave two overlapping
                                        // focus targets).
                                        val nextStart = programs.getOrNull(index + 1)?.startTimeMs ?: windowEndMs
                                        val roomMin = ((nextStart.coerceAtMost(windowEndMs) - clampedStart) / 60_000f)
                                            .coerceAtLeast((clampedEnd - clampedStart) / 60_000f)
                                        val durMin = ((clampedEnd - clampedStart) / 60_000f)
                                            .coerceAtLeast(12f)
                                            .coerceAtMost(roomMin)
                                        val offsetX = (startMin * DP_PER_MINUTE).dp
                                        val blockW = (durMin * DP_PER_MINUTE).dp
                                        val showMetaRow = blockW >= 72.dp

                                        val isNow = prog.startTimeMs <= rowNowMs && prog.endTimeMs > rowNowMs
                                        val isPast = prog.endTimeMs <= rowNowMs
                                        val isFuture = prog.startTimeMs > rowNowMs
                                        val isCatchupAvailable = isPast && channel.tvArchive
                                        val remKey = MatchReminderManager.reminderKey(channel.streamId, prog.startTimeMs)
                                        val isReminded = isFuture && remKey in scheduledReminderKeys

                                        // CRITICAL: position using absoluteOffset in LTR first,
                                        // then switch to RTL ONLY for the inner Hebrew text layout!
                                        Box(
                                            modifier = Modifier
                                                .absoluteOffset(x = offsetX)
                                                .width(blockW)
                                                .fillMaxHeight()
                                                .then(if (prog === refocusProgramme) Modifier.focusRequester(refocusRequester) else Modifier)
                                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                                .luminaInteractive(
                                                    shape = RoundedCornerShape(10.dp),
                                                    tvScale = 1f,
                                                    onFocused = {
                                                        focusedProgramme[0] = channel.uid to prog.endTimeMs
                                                        revealOnTimeline(offsetX, blockW)
                                                    },
                                                    onClick = {
                                                        when {
                                                            isCatchupAvailable -> onPlayCatchup(channel, prog)
                                                            isFuture -> onToggleReminder(channel, prog)
                                                            else -> onPlayChannel(channel)
                                                        }
                                                    }
                                                )
                                                .background(
                                                    when {
                                                        isNow -> ElectricSapphire.copy(alpha = 0.24f)
                                                        isReminded -> CinemaGold.copy(alpha = 0.18f)
                                                        isCatchupAvailable -> CinemaGold.copy(alpha = 0.12f)
                                                        isPast -> ObsidianSurfaceElevated.copy(alpha = 0.45f)
                                                        else -> ObsidianSurfaceElevated
                                                    }
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = when {
                                                        isNow -> ElectricSapphire.copy(alpha = 0.78f)
                                                        isReminded -> CinemaGold
                                                        isCatchupAvailable -> CinemaGold.copy(alpha = 0.45f)
                                                        else -> ObsidianGlassBorder
                                                    },
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = prog.title,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isPast && !isCatchupAvailable) {
                                                            SlateMutedText
                                                        } else {
                                                            PlatinumText
                                                        },
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (showMetaRow) Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = formatTimeRangeHm(prog.startTimeMs, prog.endTimeMs),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isNow) ElectricSapphireBright else SlateMutedText,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (isNow) {
                                                            Surface(
                                                                color = LiveCrimson.copy(alpha = 0.24f),
                                                                shape = RoundedCornerShape(6.dp)
                                                            ) {
                                                                Text(
                                                                    text = "משודר",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = LiveCrimsonText,
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                        } else if (isCatchupAvailable) {
                                                            Surface(
                                                                color = CinemaGold.copy(alpha = 0.2f),
                                                                shape = RoundedCornerShape(6.dp)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Filled.History,
                                                                        contentDescription = null,
                                                                        tint = CinemaGold,
                                                                        modifier = Modifier.size(11.dp)
                                                                    )
                                                                    Text(
                                                                        text = "ארכיון",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = CinemaGold
                                                                    )
                                                                }
                                                            }
                                                        } else if (isReminded) {
                                                            Surface(
                                                                color = CinemaGold.copy(alpha = 0.22f),
                                                                shape = RoundedCornerShape(6.dp)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Filled.NotificationsActive,
                                                                        contentDescription = "תזכורת פעילה",
                                                                        tint = CinemaGold,
                                                                        modifier = Modifier.size(11.dp)
                                                                    )
                                                                    Text(
                                                                        text = "תזכורת",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = CinemaGold
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } }
                                }

                                // Glowing Red "Now" Line across every channel row
                                Box(
                                    modifier = Modifier
                                        .absoluteOffset { IntOffset(nowOffsetDp().roundToPx(), 0) }
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(LiveCrimson)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-day vertical schedule dialog for any single channel:
 * shows every loaded program chronologically with exact day + date + hour, live progress bar,
 * catch-up replay for past programs, and 1-tap reminder toggle for upcoming programs.
 */
@Composable
fun ChannelScheduleDialog(
    channel: CachedChannelEntity,
    programs: List<CachedEpgEntity>,
    scheduledReminderKeys: Set<String>,
    onPlayLive: () -> Unit,
    onPlayCatchup: (CachedEpgEntity) -> Unit,
    onToggleReminder: (CachedEpgEntity) -> Unit,
    onDismiss: () -> Unit,
    /** Keys (RemoteCommands.recordingItemKey) of programmes marked for recording. */
    recordingKeys: Set<String> = emptySet(),
    /** Long press on a future programme of an archive channel marks it for recording. */
    onToggleRecording: ((CachedEpgEntity) -> Unit)? = null,
    /**
     * Draw inside the current screen instead of in a separate dialog window. The player uses
     * this: on some TV boxes a dialog window over the playing video made the video flicker
     * and go black behind it (the sound stayed fine).
     */
    inline: Boolean = false
) {
    val isTv = LocalIsTvMode.current
    val nowMs = remember { System.currentTimeMillis() }
    val allSorted = remember(programs) { programs.sortedBy { it.startTimeMs } }
    val liveOnlyList = remember(allSorted, channel) {
        allSorted.filter { isLiveBroadcastProgram(it, channel) }
    }
    var filterLiveOnly by remember(channel.streamId) { mutableStateOf(false) }
    val sortedPrograms = if (filterLiveOnly && liveOnlyList.isNotEmpty()) liveOnlyList else allSorted
    val currentIndex = remember(sortedPrograms, nowMs) {
        val liveIdx = sortedPrograms.indexOfFirst { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
        if (liveIdx >= 0) liveIdx else sortedPrograms.indexOfFirst { it.startTimeMs >= nowMs }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(currentIndex, sortedPrograms.size, filterLiveOnly) {
        if (sortedPrograms.isNotEmpty() && currentIndex in sortedPrograms.indices) {
            listState.scrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    // Remote: start on the programme that is on now (or the "watch live" button), so the
    // first press works. Needed for the inline panel; harmless in the dialog.
    val nowRowFocusRequester = remember { FocusRequester() }
    val playLiveFocusRequester = remember { FocusRequester() }
    // Only once, when it opens (retried until the list has items): never pull the focus away
    // later, e.g. from the live-only filter or while the guide fills in.
    var initialFocusDone by remember { mutableStateOf(false) }
    LaunchedEffect(isTv, sortedPrograms.isNotEmpty()) {
        if (!isTv || initialFocusDone) return@LaunchedEffect
        withFrameNanos { }
        val onRow = runCatching { nowRowFocusRequester.requestFocus() }.isSuccess
        if (onRow) {
            initialFocusDone = true
        } else if (runCatching { playLiveFocusRequester.requestFocus() }.isSuccess && sortedPrograms.isEmpty()) {
            initialFocusDone = true
        }
    }

    val card: @Composable () -> Unit = {
        Surface(
            color = ObsidianCanvas,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                // Taps on the card itself must not reach the scrim behind it (inline mode).
                .pointerInput(Unit) { detectTapGestures { } }
                .fillMaxWidth(if (isTv) 0.72f else 0.94f)
                .heightIn(max = if (isTv) 620.dp else 660.dp)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .testTag("channel_schedule_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isTv) 20.dp else 16.dp),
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
                                Icons.Filled.LiveTv,
                                contentDescription = null,
                                tint = ElectricSapphire,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (sortedPrograms.isNotEmpty()) {
                                "לוח שידורים מלא • ${heCount(sortedPrograms.size, "תוכנית אחת", "תוכניות")}"
                            } else {
                                "אין לוח שידורים זמין לערוץ זה"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMutedText
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("close_channel_schedule_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "סגור", tint = SlateMutedText)
                    }
                }

                // Direct Play Live button + Optional Live Broadcasts filter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onPlayLive()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricSapphire,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .focusRequester(playLiveFocusRequester)
                            .testTag("schedule_play_live_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("צפה עכשיו בשידור חי", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (liveOnlyList.isNotEmpty()) {
                        LuminaFilterPill(
                            label = "ישירים · ${formatCount(liveOnlyList.size)}",
                            liveDot = true,
                            selected = filterLiveOnly,
                            onClick = { filterLiveOnly = !filterLiveOnly },
                            testTag = "schedule_filter_live_only"
                        )
                    }
                }

                // Program List
                if (sortedPrograms.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = SlateMutedText,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "לא נמצאו תוכניות ללוח השידורים של ערוץ זה כרגע.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMutedText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = sortedPrograms,
                            key = { "sched_${it.channelEpgId}_${it.startTimeMs}" }
                        ) { prog ->
                            val isNow = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                            val isPast = prog.endTimeMs <= nowMs
                            val isFuture = prog.startTimeMs > nowMs
                            val canCatchup = isPast && channel.tvArchive
                            val remKey = MatchReminderManager.reminderKey(channel.streamId, prog.startTimeMs)
                            val isReminded = isFuture && remKey in scheduledReminderKeys
                            val canRecord = !isPast && channel.tvArchive && onToggleRecording != null
                            val isRecorded = com.example.data.cloud.RemoteCommands
                                .recordingItemKey(channel.streamId, prog.startTimeMs, prog.endTimeMs) in recordingKeys

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (prog === sortedPrograms.getOrNull(currentIndex)) {
                                            Modifier.focusRequester(nowRowFocusRequester)
                                        } else Modifier
                                    )
                                    .luminaInteractive(
                                        shape = RoundedCornerShape(14.dp),
                                        tvScale = 1.02f,
                                        unfocusedBorderColor = if (isNow) ElectricSapphire.copy(alpha = 0.7f) else ObsidianGlassBorder,
                                        onClick = {
                                            when {
                                                isNow -> {
                                                    onDismiss()
                                                    onPlayLive()
                                                }
                                                canCatchup -> {
                                                    onDismiss()
                                                    onPlayCatchup(prog)
                                                }
                                                isFuture -> onToggleReminder(prog)
                                            }
                                        },
                                        onLongClick = if (canRecord) ({ onToggleRecording?.invoke(prog) }) else null
                                    )
                                    .background(
                                        when {
                                            isNow -> ElectricSapphire.copy(alpha = 0.16f)
                                            isPast -> ObsidianSurface.copy(alpha = 0.65f)
                                            else -> ObsidianSurfaceElevated
                                        }
                                    )
                                    .padding(horizontal = if (isTv) 16.dp else 12.dp, vertical = if (isTv) 12.dp else 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${formatDayAndDateHe(prog.startTimeMs, nowMs)} • ${formatTimeRangeHm(prog.startTimeMs, prog.endTimeMs)}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isNow) ElectricSapphire else CinemaGold
                                        )
                                        if (isNow) {
                                            LiveBadge()
                                        }
                                    }

                                    if (canCatchup) {
                                        Surface(
                                            color = CinemaGold.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.History,
                                                    contentDescription = "נגן מהארכיון",
                                                    tint = CinemaGold,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "ארכיון",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CinemaGold
                                                )
                                            }
                                        }
                                    } else if (isFuture) {
                                        Surface(
                                            color = if (isReminded) CinemaGold.copy(alpha = 0.22f) else ObsidianSurface,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    if (isReminded) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                                    contentDescription = "תזכורת",
                                                    tint = if (isReminded) CinemaGold else SlateMutedText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (isReminded) "תזכורת פעילה" else "תזכורת",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isReminded) CinemaGold else SlateMutedText
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = prog.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isPast && !canCatchup) SlateMutedText else PlatinumText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isRecorded) {
                                    Text(
                                        text = "● יוקלט (לחיצה ארוכה לביטול)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiveCrimsonText
                                    )
                                } else if (canRecord && isFuture && prog === sortedPrograms.firstOrNull { it.startTimeMs > nowMs }) {
                                    Text(
                                        text = "לחיצה ארוכה על תוכנית: הקלטה",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMutedText
                                    )
                                }

                                if (prog.description.isNotBlank()) {
                                    Text(
                                        text = prog.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isNow) {
                                    val span = (prog.endTimeMs - prog.startTimeMs).coerceAtLeast(1L)
                                    val progress = ((nowMs - prog.startTimeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                                    LuminaProgressBar(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = LiveCrimson,
                                        trackColor = ObsidianSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (inline) {
        // No dialog window to catch Back, so close on Back here (the player also handles it).
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center
        ) {
            card()
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            card()
        }
    }
}

private fun formatDayShortHe(epochMs: Long, nowMs: Long): String {
    val targetCal = Calendar.getInstance().apply { timeInMillis = epochMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val diffDays = dayIndex(targetCal) - dayIndex(nowCal)
    return when (diffDays) {
        -1 -> "אתמול"
        0 -> "היום"
        1 -> "מחר"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(epochMs))
    }
}

internal fun formatDayAndDateHe(epochMs: Long, nowMs: Long): String {
    val dateStr = SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(epochMs))
    val targetCal = Calendar.getInstance().apply { timeInMillis = epochMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val diffDays = dayIndex(targetCal) - dayIndex(nowCal)
    val label = when (diffDays) {
        -1 -> "אתמול"
        0 -> "היום"
        1 -> "מחר"
        else -> SimpleDateFormat("EEE", Locale("he", "IL")).format(Date(epochMs))
    }
    return "$label ($dateStr)"
}

private fun dayIndex(cal: Calendar): Int {
    return cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)
}

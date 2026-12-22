package com.example.ui.components

import com.example.ui.theme.EaseOutStrong
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import com.example.ui.theme.ObsidianSurfaceHighest
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SyncProgress
import com.example.data.local.CachedChannelEntity
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonStrong
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.EpgNowNext

/**
 * "HH:mm" in the device time zone. Built by hand: this runs for every visible channel row and
 * guide cell, and creating a SimpleDateFormat each time was a real cost while scrolling on a TV
 * stick. Same output as SimpleDateFormat("HH:mm") (FormatTimeHmTest checks it).
 */
fun formatTimeHm(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val local = epochMs + java.util.TimeZone.getDefault().getOffset(epochMs)
    val minuteOfDay = Math.floorMod(Math.floorDiv(local, 60_000L), 1_440L).toInt()
    val h = minuteOfDay / 60
    val m = minuteOfDay % 60
    return charArrayOf('0' + h / 10, '0' + h % 10, ':', '0' + m / 10, '0' + m % 10).concatToString()
}

fun formatTimeRangeHm(startMs: Long, endMs: Long): String {
    if (startMs <= 0L || endMs <= 0L) return ""
    // Wrap with Unicode LRI..PDI so RTL Hebrew layouts render "14:00–15:00" instead of reversed "15:00–14:00"
    return "\u2066${formatTimeHm(startMs)}–${formatTimeHm(endMs)}\u2069"
}

/**
 * Sorts a list of favorite channels according to the user's persisted custom order,
 * preserving natural channel number ordering for any newly added favorites.
 */
fun sortChannelsByFavoriteOrder(
    channels: List<CachedChannelEntity>,
    orderIds: List<String>
): List<CachedChannelEntity> {
    if (orderIds.isEmpty() || channels.size <= 1) return channels
    val rankMap = orderIds.withIndex().associate { (idx, id) -> id to idx }
    return channels.sortedWith(
        compareBy<CachedChannelEntity> { rankMap[it.streamId] ?: Int.MAX_VALUE }
            .thenBy { it.number }
    )
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LiveCrimsonStrong)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(PlatinumText)
        )
        Text(
            text = "חי",
            style = MaterialTheme.typography.labelSmall,
            color = PlatinumText
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (LocalIsTvMode.current) 32.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (LocalIsTvMode.current) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .luminaInteractive(
                        shape = RoundedCornerShape(14.dp),
                        tvScale = 1.06f,
                        onClick = onActionClick
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CategoryChipRow(
    categories: List<String>,
    selectedCategory: String?,
    showFavoritesChip: Boolean = true,
    favoritesSelected: Boolean = false,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    val horizontalPad = if (isTv) 32.dp else 16.dp
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "cat_all") {
            LuminaFilterPill(
                label = "הכל",
                selected = selectedCategory == null && !favoritesSelected,
                onClick = onSelectAll,
                testTag = "category_chip_all"
            )
        }
        if (showFavoritesChip) {
            item(key = "cat_fav") {
                LuminaFilterPill(
                    label = "מועדפים",
                    selected = favoritesSelected,
                    accentGold = true,
                    icon = Icons.Filled.Favorite,
                    onClick = onSelectFavorites,
                    testTag = "category_chip_favorites"
                )
            }
        }
        items(categories.filter { it.isNotBlank() }.distinct(), key = { "cat_name_$it" }) { category ->
            LuminaFilterPill(
                label = category,
                selected = selectedCategory == category && !favoritesSelected,
                onClick = { onSelectCategory(category) }
            )
        }
    }
}

@Composable
fun LuminaFilterPill(
    label: String,
    selected: Boolean,
    accentGold: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null,
    liveDot: Boolean = false,
    icon: ImageVector? = null
) {
    val bg = when {
        selected && accentGold -> CinemaGold.copy(alpha = 0.22f)
        selected -> MaterialTheme.colorScheme.primary
        else -> ObsidianSurfaceElevated
    }
    val fg = when {
        selected && accentGold -> CinemaGold
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> SlateMutedText
    }
    val border = when {
        selected && accentGold -> CinemaGold.copy(alpha = 0.6f)
        selected -> MaterialTheme.colorScheme.primary
        else -> ObsidianGlassBorder
    }

    Row(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .height(40.dp)
            .luminaInteractive(
                shape = RoundedCornerShape(20.dp),
                tvScale = 1.07f,
                unfocusedBorderColor = border,
                onClick = onClick
            )
            .background(bg)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (liveDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected && !accentGold) MaterialTheme.colorScheme.onPrimary else LiveCrimson)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // Provider categories can be 60+ characters: never wider than a phone screen.
            modifier = Modifier.widthIn(max = if (LocalIsTvMode.current) 280.dp else 200.dp)
        )
    }
}

@Composable
fun HeroSpotlightBanner(
    title: String,
    subtitle: String,
    badgeText: String,
    isLive: Boolean,
    backdropUrl: String,
    isFavorite: Boolean,
    onPlayClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Optional cards shown beside the title (TV home: football centre, reminders).
    sideContent: (@Composable () -> Unit)? = null,
    // TV home: lets the screen put the remote's focus on "צפה עכשיו" when it opens.
    playFocusRequester: FocusRequester? = null
) {
    val isTv = LocalIsTvMode.current
    // TV: short enough that the first content rows fit on a 540dp-high screen.
    val bannerHeight: Dp = if (isTv) 220.dp else 300.dp
    // Phone, live: there is no artwork to show off, so the banner only takes what its text needs.
    val compact = !isTv && isLive

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.heightIn(min = 240.dp) else Modifier.height(bannerHeight))
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(ObsidianSurface)
    ) {
        val defaultBackdrop = painterResource(id = R.drawable.img_cinema_backdrop_1796849847517)
        if (backdropUrl.isNotBlank() && !isLive) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                error = defaultBackdrop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            // Live channels only have a small logo: blowing it up to the whole banner gave a
            // blurry slice, so they get the default backdrop and the logo at its own size.
            Image(
                painter = defaultBackdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }

        // Cinematic directional & bottom gradient scrims
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianCanvas.copy(alpha = 0.25f),
                        0.45f to ObsidianCanvas.copy(alpha = 0.55f),
                        1.0f to ObsidianCanvas
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to ObsidianCanvas.copy(alpha = 0.78f),
                        0.65f to Color.Transparent
                    )
                )
        )

        // TV, live: the channel logo at its real size in the empty top corner (with side cards: before the title).
        if (isTv && isLive && backdropUrl.isNotBlank() && sideContent == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
                    .size(96.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianSurfaceElevated.copy(alpha = 0.7f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = if (isTv) 32.dp else 20.dp, vertical = if (isTv) 18.dp else 22.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 8.dp else 10.dp)
            ) {
                val badges: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLive) {
                            LiveBadge()
                        }
                        if (badgeText.isNotBlank()) {
                            Surface(
                                color = ObsidianSurfaceElevated.copy(alpha = 0.82f),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianGlassBorder)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlatinumText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .widthIn(max = if (isTv) 320.dp else 240.dp)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                val titleRow: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // TV with side cards: the logo can't go in the corner, so it sits before the name.
                        if (isLive && isTv && sideContent != null && backdropUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianSurfaceElevated.copy(alpha = 0.7f))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = backdropUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall,
                            color = PlatinumText,
                            maxLines = if (isTv) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (compact && backdropUrl.isNotBlank()) {
                    // Phone, live: the channel logo sits beside its name, not alone in a corner.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianSurfaceElevated.copy(alpha = 0.7f))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = backdropUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            badges()
                            titleRow()
                        }
                    }
                } else {
                    badges()
                    titleRow()
                }

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText,
                        maxLines = if (isTv) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .testTag("hero_play_button")
                            .then(if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester) else Modifier)
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                onClick = onPlayClick
                            )
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "צפה עכשיו",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .testTag("hero_favorite_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = ObsidianGlassBorder,
                                onClick = onFavoriteClick
                            )
                            .background(ObsidianSurfaceElevated.copy(alpha = 0.85f))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "מועדפים",
                                tint = if (isFavorite) CinemaGold else PlatinumText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isFavorite) "במועדפים" else "שמור",
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumText
                            )
                        }
                    }
                }
            }
            if (sideContent != null) {
                Box(modifier = Modifier.width(if (isTv) 340.dp else 280.dp)) {
                    sideContent()
                }
            }
        }
    }
}

/** "עוד 23 דק'" / "עוד שעה ו-10 דק'" until [endMs]; empty when unknown or over. */
internal fun formatTimeLeftHe(endMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val mins = ((endMs - nowMs) / 60_000L).toInt()
    if (endMs <= 0L || mins < 1) return ""
    val h = mins / 60
    val m = mins % 60
    return when {
        h == 0 -> "עוד $m דק'"
        m == 0 -> if (h == 1) "עוד שעה" else "עוד $h שעות"
        h == 1 -> "עוד שעה ו-$m דק'"
        else -> "עוד $h שעות ו-$m דק'"
    }
}

/**
 * Looks up now/next for a channel by stream id first, then by its EPG id. EPG rows are stored
 * under either key depending on where they came from (Xtream short EPG or XMLTV), so a lookup
 * by one key alone misses programmes for some channels.
 */
fun ((String) -> EpgNowNext).forChannel(channel: CachedChannelEntity): EpgNowNext {
    val byStream = this(channel.streamId)
    if (byStream.current != null || byStream.next != null) return byStream
    val epgId = channel.epgChannelId
    if (epgId.isBlank() || epgId == channel.streamId) return byStream
    return this(epgId)
}

/** A row's "up next": a phone has no room for a readable title, so it shows the time alone. */
internal fun upNextLabel(isTv: Boolean, startTime: String, title: String): String {
    val time = "הבא ${Bidi.ltr(startTime)}"
    return if (isTv) "$time  ${Bidi.isolate(title)}" else time
}

/**
 * A channel in the live list: logo, number and name, what is on now with a progress bar and
 * time left, and what is on next. Schedule, archive and favourites live in the channel menu
 * (long press, or the menu button at the end of the row), so each row is one focus stop on TV.
 */
@Composable
fun ChannelCard(
    channel: CachedChannelEntity,
    nowNext: EpgNowNext?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenArchive: (() -> Unit)? = null,
    onOpenSchedule: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    isReordering: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    val currentProg = nowNext?.current
    val nextProg = nowNext?.next
    val progress = nowNext?.progressFraction() ?: 0f
    val shape = RoundedCornerShape(14.dp)
    val menuAction: (() -> Unit)? = onLongClick ?: onOpenSchedule
    // On TV the focused row also shows what the current programme is about (from the guide).
    var rowFocused by remember { mutableStateOf(false) }
    val nowDescription = currentProg?.description?.trim().orEmpty()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .luminaInteractive(
                shape = shape,
                tvScale = 1.02f,
                unfocusedBorderColor = Color.Transparent,
                onFocused = onFocused,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(ObsidianSurface)
            .padding(horizontal = 12.dp, vertical = if (isTv) 8.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Channel logo
        Box(
            modifier = Modifier
                .size(width = if (isTv) 64.dp else 56.dp, height = if (isTv) 44.dp else 40.dp)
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
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = channel.name,
                    tint = SlateMutedText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Line 1: number, name, small markers
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = channel.number.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMutedText,
                    modifier = Modifier.widthIn(min = 22.dp)
                )
                // TV: name + markers get 60% of the row after the number, "next" at most 40%,
                // so neither the name nor the markers are squeezed out by the other.
                // Phone: "next" is only a time, so the name gets everything it leaves.
                Row(
                    modifier = Modifier.weight(3f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = if (isTv) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = PlatinumText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Weighted: the markers beside it are measured first, so a long name
                        // ellipsizes instead of pushing the heart, archive icon and quality chip out.
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "במועדפים",
                            tint = CinemaGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (channel.tvArchive) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "יש ארכיון",
                            tint = SlateMutedText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    StreamQualityChip(channel)
                }
                // Up next, on the far side of the first line to keep rows two lines tall.
                if (nextProg != null && currentProg != null) {
                    Text(
                        text = upNextLabel(isTv, formatTimeHm(nextProg.startTimeMs), nextProg.title),
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = if (isTv) Modifier.weight(2f, fill = false) else Modifier
                    )
                }
            }

            if (currentProg != null) {
                // Line 2: now playing + time left
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = currentProg.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumText.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val left = formatTimeLeftHe(currentProg.endTimeMs)
                    if (left.isNotBlank()) {
                        Text(
                            text = left,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMutedText,
                            maxLines = 1
                        )
                    }
                }
                LuminaProgressBar(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = LiveCrimson,
                    trackColor = ObsidianSurfaceHighest
                )
                if (isTv && rowFocused && nowDescription.isNotEmpty()) {
                    Text(
                        text = nowDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("channel_now_description_${channel.streamId}")
                    )
                }
            } else {
                Text(
                    text = channel.categoryName.ifBlank { "אין מידע על התוכנית" },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isReordering) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { onMoveUp?.invoke() },
                    enabled = canMoveUp,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("fav_move_up_${channel.streamId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = "העלה למעלה",
                        tint = if (canMoveUp) MaterialTheme.colorScheme.primary else SlateMutedText.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = { onMoveDown?.invoke() },
                    enabled = canMoveDown,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("fav_move_down_${channel.streamId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "הורד למטה",
                        tint = if (canMoveDown) MaterialTheme.colorScheme.primary else SlateMutedText.copy(alpha = 0.35f)
                    )
                }
            }
        } else if (menuAction != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .luminaInteractive(shape = CircleShape, onClick = menuAction)
                    .testTag("channel_menu_button_${channel.streamId}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "אפשרויות ערוץ",
                    tint = SlateMutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "הסר ממועדפים" else "הוסף למועדפים",
                    tint = if (isFavorite) CinemaGold else SlateMutedText
                )
            }
        }
    }
}

@Composable
fun CompactChannelTile(
    channel: CachedChannelEntity,
    nowTitle: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTvMode.current
    val width = if (isTv) 210.dp else 168.dp

    Column(
        modifier = modifier
            .width(width)
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.07f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onFocused = onFocused,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(ObsidianSurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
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
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = channel.name,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            LiveBadge()
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = nowTitle?.ifBlank { null } ?: channel.categoryName,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PosterCard(
    title: String,
    subtitle: String,
    posterUrl: String,
    rating: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFocused: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    isWatched: Boolean = false
) {
    val isTv = LocalIsTvMode.current
    val resolvedModifier = if (cardWidth != null) {
        modifier.width(cardWidth)
    } else {
        modifier.fillMaxWidth()
    }

    Column(
        modifier = resolvedModifier
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.07f,
                unfocusedBorderColor = ObsidianGlassBorder.copy(alpha = 0.6f),
                onFocused = onFocused,
                onClick = onClick
            )
            .background(ObsidianSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .background(ObsidianSurfaceElevated)
        ) {
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = title,
                    tint = SlateMutedText.copy(alpha = 0.5f),
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                )
            }

            val ratingText = formatRating(rating)
            if (ratingText != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianCanvas.copy(alpha = 0.82f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = ratingText,
                        style = MaterialTheme.typography.labelSmall,
                        color = PlatinumText
                    )
                }
            }

            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "מועדף",
                    tint = CinemaGold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(18.dp)
                )
            }

            if (isWatched) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianCanvas.copy(alpha = 0.88f))
                        .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = PlatinumText,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "נצפה",
                        style = MaterialTheme.typography.labelSmall,
                        color = PlatinumText
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isTv) 10.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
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

@Composable
fun ContinueWatchingCard(
    item: WatchProgress,
    onClick: () -> Unit,
    onFocused: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    removeMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    /** [item] was finished: the card offers the episode after it, whose number isn't known here. */
    isNext: Boolean = false
) {
    val isTv = LocalIsTvMode.current
    val width = if (isTv) 260.dp else 216.dp
    val isLive = MediaContentType.fromRaw(item.contentType) == MediaContentType.LIVE

    Column(
        modifier = modifier
            .width(width)
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.07f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onFocused = onFocused,
                onLongClick = onLongClick,
                onClick = onClick
            )
            .background(ObsidianSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ObsidianSurfaceElevated)
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_cinema_backdrop_1796849847517),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.3f to Color.Transparent,
                            1.0f to ObsidianCanvas.copy(alpha = 0.88f)
                        )
                    )
            )

            if (isLive) {
                LiveBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCanvas.copy(alpha = 0.65f))
                    .border(1.dp, PlatinumText.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        removeMode -> Icons.Filled.Close
                        isNext -> Icons.Filled.SkipNext
                        else -> Icons.Filled.PlayArrow
                    },
                    contentDescription = when {
                        removeMode -> "הסר מהמשך צפייה: ${item.title}"
                        isNext -> null // The text under the picture says it.
                        else -> "המשך צפייה"
                    },
                    tint = PlatinumText
                )
            }

            if (removeMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFB91C1C).copy(alpha = 0.35f))
                )
                Text(
                    text = "הסר",
                    style = MaterialTheme.typography.labelLarge,
                    color = PlatinumText,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFB91C1C))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            if (!isLive && !isNext && item.durationMs > 0L) {
                LuminaProgressBar(
                    progress = { item.progressFraction },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ObsidianSurfaceHighestAlpha
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isNext) "הפרק הבא" else item.subtitle.ifBlank { if (isLive) "שידור חי" else "המשך צפייה" },
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val ObsidianSurfaceHighestAlpha = Color(0x66232B3F)

@Composable
fun SyncProgressBanner(
    syncProgress: SyncProgress,
    modifier: Modifier = Modifier
) {
    // Fade only: animating the height pushed the whole home screen down frame by frame
    // exactly while the catalog parse was using the CPU.
    AnimatedVisibility(
        visible = syncProgress.isSyncing,
        modifier = modifier,
        enter = fadeIn(tween(150, easing = EaseOutStrong)),
        exit = fadeOut(tween(150))
    ) {
        Surface(
            color = ObsidianSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (LocalIsTvMode.current) 32.dp else 16.dp, vertical = 6.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = syncProgress.stageMessage.ifBlank { "מסנכרן קטלוג IPTV..." },
                        style = MaterialTheme.typography.titleSmall,
                        color = PlatinumText
                    )
                    Text(
                        text = "${(syncProgress.fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LuminaProgressBar(
                    progress = { syncProgress.fraction.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ObsidianSurface
                )
            }
        }
    }
}

@Composable
fun EmptyProviderHero(
    onAddProviderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(if (LocalIsTvMode.current) 40.dp else 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Tv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
            }
            Text(
                text = "חבר את שירות ה-IPTV שלך",
                style = MaterialTheme.typography.headlineSmall,
                color = PlatinumText,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "הזן פרטי Xtream Codes או קישור/קובץ M3U כדי לצפות בשידורים חיים, לוח שידורים EPG, סרטים וסדרות. הספק יסתנכרן אוטומטית בין הטלפון לטלוויזיה.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMutedText
            )
            Button(
                onClick = onAddProviderClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .testTag("empty_add_provider_button")
                    .height(52.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("הוסף ספק IPTV", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun SimpleEmptyState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.LiveTv,
            contentDescription = null,
            tint = SlateMutedText.copy(alpha = 0.6f),
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PlatinumText
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMutedText
        )
        if (actionLabel != null && onAction != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = actionModifier
            ) {
                Text(actionLabel)
            }
        }
        if (secondaryLabel != null) {
            TextButton(onClick = onSecondary) { Text(secondaryLabel) }
        }
    }
}

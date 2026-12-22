package com.example.ui.screens

import com.example.ui.components.LuminaProgressBar
import com.example.ui.components.heCount
import com.example.ui.components.Bidi
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.forChannel
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.iptv.SportsHubData
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.ChannelCard
import com.example.ui.components.EmptyProviderHero
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.SyncErrorCard
import com.example.ui.components.SyncProgressBanner
import com.example.data.iptv.SyncProgress
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberFocusAfterHide
import com.example.ui.components.sortChannelsByFavoriteOrder
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.favoriteCompositeKey

private enum class LiveViewMode(val label: String) {
    LIST("רשימה"),
    GRID("גריד"),
    EPG("לוח שידורים")
}

@Composable
fun LiveTvScreen(
    activePlaylist: PlaylistProfile?,
    channels: List<CachedChannelEntity>,
    categories: List<String>,
    favoriteKeys: Set<String>,
    epgMap: Map<String, List<CachedEpgEntity>>,
    isGridModePref: Boolean,
    findNowNext: (String) -> EpgNowNext,
    onAddProvider: () -> Unit,
    onRefreshEpg: () -> Unit,
    onToggleGridMode: (Boolean) -> Unit,
    onOpenMultiView: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onPlayChannel: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit,
    onPlayCatchup: (CachedChannelEntity, CachedEpgEntity) -> Unit,
    onOpenArchive: (CachedChannelEntity) -> Unit,
    onToggleFavorite: (CachedChannelEntity) -> Unit,
    sportsHub: SportsHubData = SportsHubData(),
    scheduledReminderKeys: Set<String> = emptySet(),
    favoriteChannelOrder: List<String> = emptyList(),
    onMoveFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onResetFavoriteOrder: () -> Unit = {},
    onOpenChannelSchedule: (CachedChannelEntity) -> Unit = {},
    onOpenChannelQuickActions: (CachedChannelEntity) -> Unit = {},
    onOpenFootballCenter: () -> Unit = {},
    scheduledRemindersCount: Int = 0,
    onOpenMyReminders: () -> Unit = {},
    onToggleReminder: (CachedChannelEntity, CachedEpgEntity) -> Unit = { _, _ -> },
    syncProgress: SyncProgress = SyncProgress(),
    lastSyncError: String? = null,
    onRetrySync: () -> Unit = {},
    // TV: after the player closes, put the remote's focus back on the channel just watched.
    restoreFocusChannelId: String? = null,
    restoreFocusToken: Int = 0,
    /** The channel hidden last from its menu: TV moves the focus to its neighbour. */
    hiddenChannelId: String? = null,
    /** The channels hidden one by one, to say so when nothing else is left in a list. */
    hiddenChannels: List<CachedChannelEntity> = emptyList(),
    onOpenHiddenChannels: () -> Unit = {}
) {
    if (activePlaylist == null) {
        EmptyProviderHero(onAddProviderClick = onAddProvider)
        return
    }

    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 32.dp else 16.dp
    var pickedCategory by rememberSaveable(activePlaylist.id) { mutableStateOf<String?>(null) }
    // A category the provider dropped (or that was hidden) since: show everything.
    val selectedCategory = pickedCategory?.takeIf { it in categories }
    var favoritesOnly by rememberSaveable(activePlaylist.id) { mutableStateOf(false) }
    var isReorderingFavorites by remember(activePlaylist.id) { mutableStateOf(false) }
    var showEpgGrid by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val restoreFocusRequester = remember { FocusRequester() }
    fun restoreTargetModifier(streamId: String): Modifier =
        if (isTv && streamId == restoreFocusChannelId) Modifier.focusRequester(restoreFocusRequester) else Modifier
    // Acts once per player close (token change), not every time this screen or a view opens. Not
    // saveable: coming back to this tab would then act on a player closed on another one.
    var handledRestoreToken by remember { mutableIntStateOf(restoreFocusToken) }

    val activeViewMode = when {
        favoritesOnly && isReorderingFavorites -> LiveViewMode.LIST
        showEpgGrid -> LiveViewMode.EPG
        isGridModePref -> LiveViewMode.GRID
        else -> LiveViewMode.LIST
    }

    fun isInFilter(ch: CachedChannelEntity): Boolean = when {
        favoritesOnly -> favoriteCompositeKey(MediaContentType.LIVE, ch.streamId) in favoriteKeys
        selectedCategory != null -> ch.categoryName == selectedCategory
        else -> true
    }
    val filteredChannels = remember(channels, selectedCategory, favoritesOnly, favoriteKeys, favoriteChannelOrder) {
        val base = channels.filter(::isInFilter)
        if (favoritesOnly) sortChannelsByFavoriteOrder(base, favoriteChannelOrder) else base
    }

    val focusAfterHide = rememberFocusAfterHide(filteredChannels, hiddenChannelId, { it.streamId }) { idx ->
        when (activeViewMode) {
            LiveViewMode.LIST -> if (listState.layoutInfo.visibleItemsInfo.none { it.index == idx }) listState.scrollToItem(idx)
            LiveViewMode.GRID -> if (gridState.layoutInfo.visibleItemsInfo.none { it.index == idx }) gridState.scrollToItem(idx)
            LiveViewMode.EPG -> Unit // the neighbouring row is already on screen
        }
    }
    val openQuickActions: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit = { ch, list ->
        focusAfterHide.menuOpened(list, ch.streamId) { it.streamId }
        onOpenChannelQuickActions(ch)
    }

    LaunchedEffect(restoreFocusToken) {
        if (restoreFocusToken == handledRestoreToken) return@LaunchedEffect
        handledRestoreToken = restoreFocusToken
        if (!isTv || activeViewMode == LiveViewMode.EPG) return@LaunchedEffect
        val idx = filteredChannels.indexOfFirst { it.streamId == restoreFocusChannelId }
        if (idx < 0) return@LaunchedEffect
        if (activeViewMode == LiveViewMode.GRID) gridState.scrollToItem(idx) else listState.scrollToItem(idx)
        withFrameNanos { }
        runCatching { restoreFocusRequester.requestFocus() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Bar with Multi-View, Category Manager & Refresh EPG actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "שידור חי",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PlatinumText
                )
                Text(
                    text = "${heCount(filteredChannels.size, "ערוץ אחד", "ערוצים")} • ${Bidi.isolate(activePlaylist.name)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LiveToolbarAction(
                    icon = Icons.Filled.NotificationsActive,
                    label = "התזכורות שלי",
                    tint = if (scheduledRemindersCount > 0) CinemaGold else SlateMutedText,
                    testTag = "live_my_reminders_button",
                    onClick = onOpenMyReminders
                )
                LiveToolbarAction(
                    icon = Icons.Filled.SportsSoccer,
                    label = "מרכז כדורגל",
                    tint = SlateMutedText,
                    testTag = "live_football_center_button",
                    onClick = onOpenFootballCenter
                )
                if (channels.size >= 2) {
                    LiveToolbarAction(
                        icon = Icons.Filled.Splitscreen,
                        label = "מסך מפוצל",
                        tint = SlateMutedText,
                        testTag = "live_multiview_button",
                        onClick = onOpenMultiView
                    )
                }
                LiveToolbarAction(
                    icon = Icons.Filled.Tune,
                    label = "ניהול קטגוריות",
                    tint = SlateMutedText,
                    testTag = "live_category_manager_button",
                    onClick = onOpenCategoryManager
                )
                LiveToolbarAction(
                    icon = Icons.Filled.Refresh,
                    label = "רענן לוח שידורים",
                    tint = SlateMutedText,
                    testTag = "refresh_epg_button",
                    onClick = onRefreshEpg
                )
            }
        }

        // 3-Way View Switcher: List / Visual Logo Grid / Classic EPG Time-Grid (Portrait-safe LazyRow)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = hPad, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LiveViewMode.entries) { mode ->
                LuminaFilterPill(
                    label = mode.label,
                    selected = activeViewMode == mode,
                    onClick = {
                        when (mode) {
                            LiveViewMode.LIST -> {
                                showEpgGrid = false
                                onToggleGridMode(false)
                            }
                            LiveViewMode.GRID -> {
                                showEpgGrid = false
                                onToggleGridMode(true)
                            }
                            LiveViewMode.EPG -> {
                                showEpgGrid = true
                            }
                        }
                    },
                    testTag = "live_mode_${mode.name.lowercase()}"
                )
            }
        }

        CategoryChipRow(
            categories = categories,
            selectedCategory = selectedCategory,
            favoritesSelected = favoritesOnly,
            onSelectAll = { pickedCategory = null; favoritesOnly = false; isReorderingFavorites = false },
            onSelectFavorites = { favoritesOnly = true; pickedCategory = null },
            onSelectCategory = { cat -> pickedCategory = cat; favoritesOnly = false; isReorderingFavorites = false }
        )

        if (favoritesOnly && filteredChannels.size >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LuminaFilterPill(
                    label = if (isReorderingFavorites) "סיום סידור" else "סדר מועדפים",
                    selected = isReorderingFavorites,
                    accentGold = true,
                    icon = if (isReorderingFavorites) Icons.Filled.Check else Icons.Filled.SwapVert,
                    onClick = { isReorderingFavorites = !isReorderingFavorites },
                    testTag = "live_reorder_favorites_toggle"
                )
                if (favoriteChannelOrder.isNotEmpty()) {
                    LuminaFilterPill(
                        label = "איפוס סדר",
                        selected = false,
                        onClick = onResetFavoriteOrder,
                        testTag = "live_reset_favorites_order"
                    )
                }
            }
        }

        if (filteredChannels.isEmpty()) {
            when {
                // First sync still running: say so instead of "no channels".
                channels.isEmpty() && syncProgress.isSyncing -> {
                    SyncProgressBanner(syncProgress = syncProgress, modifier = Modifier.padding(horizontal = hPad))
                    SimpleEmptyState(
                        title = "טוען ערוצים...",
                        description = "הרשימה מהספק בדרך. זה לוקח עד דקה בפעם הראשונה."
                    )
                }
                hiddenChannels.any(::isInFilter) -> SimpleEmptyState(
                    title = when {
                        favoritesOnly -> "כל הערוצים המועדפים מוסתרים"
                        selectedCategory != null -> "כל הערוצים בקטגוריה הזו מוסתרים"
                        else -> "כל הערוצים מוסתרים"
                    },
                    description = "אפשר להחזיר אותם ברשימת הערוצים המוסתרים.",
                    actionLabel = "ערוצים מוסתרים",
                    onAction = onOpenHiddenChannels,
                    actionModifier = focusAfterHide.emptyModifier
                )
                favoritesOnly -> SimpleEmptyState(
                    title = "אין עדיין ערוצים מועדפים",
                    description = "לחץ על סמל הלב ליד כל ערוץ כדי לשמור אותו לגישה מהירה בכל המכשירים.",
                    actionLabel = "הצג את כל הערוצים",
                    onAction = { favoritesOnly = false }
                )
                selectedCategory != null && channels.isNotEmpty() -> SimpleEmptyState(
                    title = "אין ערוצים בקטגוריה הזו",
                    description = "ייתכן שהספק הזיז את הערוצים לקטגוריה אחרת.",
                    actionLabel = "הצג את כל הקטגוריות",
                    onAction = { pickedCategory = null }
                )
                else -> {
                    if (lastSyncError != null) {
                        SyncErrorCard(
                            message = lastSyncError,
                            onRetry = onRetrySync,
                            modifier = Modifier.padding(horizontal = hPad)
                        )
                    }
                    SimpleEmptyState(
                        title = "לא נמצאו ערוצים",
                        description = "אפשר לסנכרן שוב את הספק, או לבדוק את הקטגוריות המוסתרות.",
                        actionLabel = "סנכרן את הספק",
                        onAction = onRetrySync
                    )
                }
            }
            return
        }

        when (activeViewMode) {
            LiveViewMode.EPG -> {
                EpgGridView(
                    channels = filteredChannels,
                    epgMap = epgMap,
                    scheduledReminderKeys = scheduledReminderKeys,
                    onPlayChannel = { ch -> onPlayChannel(ch, filteredChannels) },
                    onPlayCatchup = onPlayCatchup,
                    onOpenArchive = onOpenArchive,
                    onOpenChannelSchedule = onOpenChannelSchedule,
                    onLongClickChannel = openQuickActions,
                    rowFocusModifier = focusAfterHide::modifierFor,
                    onToggleReminder = onToggleReminder,
                    horizontalPadding = hPad,
                    isTv = isTv
                )
            }

            LiveViewMode.GRID -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isTv) 154.dp else 148.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = hPad,
                        end = hPad,
                        top = 8.dp,
                        bottom = if (isTv) 48.dp else 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredChannels, key = { "grid_${it.uid}" }) { channel ->
                        val nowNext = findNowNext.forChannel(channel)
                        val isFavorite = favoriteCompositeKey(MediaContentType.LIVE, channel.streamId) in favoriteKeys
                        Box(restoreTargetModifier(channel.streamId).then(focusAfterHide.modifierFor(channel.streamId))) {
                        if (isTv) {
                            // One focus target per card: the schedule, archive and favourite
                            // actions are in the long-press / Menu-key sheet.
                            ChannelTvGridCard(
                                channel = channel,
                                nowNext = nowNext,
                                isFavorite = isFavorite,
                                onClick = { onPlayChannel(channel, filteredChannels) },
                                onLongClick = { openQuickActions(channel, filteredChannels) }
                            )
                        } else {
                            ChannelLogoGridCard(
                                channel = channel,
                                nowNext = nowNext,
                                isFavorite = isFavorite,
                                onClick = { onPlayChannel(channel, filteredChannels) },
                                onLongClick = { openQuickActions(channel, filteredChannels) },
                                onOpenSchedule = { onOpenChannelSchedule(channel) },
                                onOpenArchive = { onOpenArchive(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) }
                            )
                        }
                        }
                    }
                }
            }

            LiveViewMode.LIST -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = hPad,
                        end = hPad,
                        top = 8.dp,
                        bottom = if (isTv) 48.dp else 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(filteredChannels, key = { _, ch -> ch.uid }) { idx, channel ->
                        Box(restoreTargetModifier(channel.streamId).then(focusAfterHide.modifierFor(channel.streamId))) {
                        ChannelCard(
                            channel = channel,
                            nowNext = findNowNext.forChannel(channel),
                            isFavorite = favoriteCompositeKey(MediaContentType.LIVE, channel.streamId) in favoriteKeys,
                            onClick = { onPlayChannel(channel, filteredChannels) },
                            onLongClick = { openQuickActions(channel, filteredChannels) },
                            onOpenArchive = { onOpenArchive(channel) },
                            onOpenSchedule = { onOpenChannelSchedule(channel) },
                            onToggleFavorite = { onToggleFavorite(channel) },
                            isReordering = favoritesOnly && isReorderingFavorites,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < filteredChannels.lastIndex,
                            onMoveUp = { onMoveFavorite(channel.streamId, true) },
                            onMoveDown = { onMoveFavorite(channel.streamId, false) }
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelLogoGridCard(
    channel: CachedChannelEntity,
    nowNext: EpgNowNext,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenArchive: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val curProg = nowNext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .luminaInteractive(
                shape = RoundedCornerShape(20.dp),
                tvScale = 1.05f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(ObsidianSurface)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSurfaceElevated)
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = channel.name,
                    tint = ElectricSapphire,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            }

            com.example.ui.components.StreamQualityChip(
                channel,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )

            if (channel.tvArchive) {
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .luminaInteractive(
                            shape = RoundedCornerShape(10.dp),
                            unfocusedBorderColor = CinemaGold.copy(alpha = 0.6f),
                            onClick = onOpenArchive
                        )
                        .testTag("grid_archive_button_${channel.streamId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = "פתח ארכיון",
                            tint = CinemaGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "ארכיון",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaGold
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ObsidianSurface.copy(alpha = 0.72f))
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "מועדפים",
                    tint = if (isFavorite) CinemaGold else PlatinumText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = curProg?.title ?: channel.categoryName,
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (curProg != null) {
            LuminaProgressBar(
                progress = { nowNext.progressFraction() },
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

        // Clear, thumb-friendly Schedule button directly on every Grid card
        Surface(
            color = if (curProg != null) ElectricSapphire.copy(alpha = 0.16f) else ObsidianSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .testTag("grid_schedule_button_${channel.streamId}")
                .luminaInteractive(
                    shape = RoundedCornerShape(10.dp),
                    unfocusedBorderColor = if (curProg != null) ElectricSapphire.copy(alpha = 0.5f) else ObsidianGlassBorder,
                    onClick = onOpenSchedule
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = "לוח שידורים מלא",
                    tint = if (curProg != null) ElectricSapphire else SlateMutedText,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    text = "לוח שידורים",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (curProg != null) PlatinumText else SlateMutedText,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * The TV grid card: short, so two rows fit under the header, and a single focus target (OK plays).
 * The heart and archive marks are only marks here; their actions are in the long-press sheet.
 */
@Composable
private fun ChannelTvGridCard(
    channel: CachedChannelEntity,
    nowNext: EpgNowNext,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val curProg = nowNext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grid_card_${channel.streamId}")
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.05f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(ObsidianSurface)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurfaceElevated)
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = null,
                    tint = ElectricSapphire,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            }

            com.example.ui.components.StreamQualityChip(
                channel,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )

            if (isFavorite) {
                TvGridMark(Icons.Filled.Favorite, "במועדפים", CinemaGold, Modifier.align(Alignment.TopEnd))
            }
            if (channel.tvArchive) {
                TvGridMark(Icons.Filled.History, "יש ארכיון", PlatinumText, Modifier.align(Alignment.TopStart))
            }
        }

        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleMedium,
            color = PlatinumText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = curProg?.title ?: channel.categoryName,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (curProg != null) {
            LuminaProgressBar(
                progress = { nowNext.progressFraction() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = LiveCrimson,
                trackColor = ObsidianSurfaceElevated
            )
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun TvGridMark(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .size(26.dp)
            .clip(CircleShape)
            .background(ObsidianSurface.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(16.dp))
    }
}

/**
 * Live-screen toolbar button. On a phone it is a plain icon button (as before); on TV the focused
 * button also shows its name, so the remote user doesn't have to guess what each icon does.
 */
@Composable
private fun LiveToolbarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    if (!isTv) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag).size(46.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint)
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag(testTag)
    ) {
        IconButton(
            onClick = onClick,
            interactionSource = interaction,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint)
        }
        // No width animation: it re-laid out the row every frame and slid the neighbouring
        // buttons sideways while the remote moved focus across them.
        if (focused) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = PlatinumText,
                maxLines = 1,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.filled.Mic
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.forChannel
import com.example.data.cloud.MediaContentType
import com.example.data.iptv.MatchReminderManager
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.ui.components.Bidi
import com.example.ui.components.ChannelCard
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.formatTimeRangeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberFocusAfterHide
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.EpgSearchHit
import com.example.viewmodel.favoriteCompositeKey

@Composable
fun SearchScreen(
    query: String,
    channelResults: List<CachedChannelEntity>,
    epgResults: List<EpgSearchHit> = emptyList(),
    vodResults: List<CachedVodEntity>,
    seriesResults: List<CachedSeriesEntity>,
    favoriteKeys: Set<String>,
    scheduledReminderKeys: Set<String> = emptySet(),
    findNowNext: (String) -> EpgNowNext,
    onQueryChange: (String) -> Unit,
    onPlayChannel: (CachedChannelEntity) -> Unit,
    onToggleChannelFavorite: (CachedChannelEntity) -> Unit,
    onOpenChannelSchedule: (CachedChannelEntity) -> Unit = {},
    onOpenChannelQuickActions: (CachedChannelEntity) -> Unit = {},
    onToggleProgramReminder: (CachedChannelEntity, CachedEpgEntity) -> Unit = { _, _ -> },
    onOpenMovie: (CachedVodEntity) -> Unit,
    onOpenSeries: (CachedSeriesEntity) -> Unit,
    /** The channel hidden last from its menu: TV moves the focus to the next result. */
    hiddenChannelId: String? = null,
    recentSearches: List<String> = emptyList(),
    /** Gets the search that led to the result that was just opened. */
    onResultOpened: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {}
) {
    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 32.dp else 16.dp
    val posterWidth = if (isTv) 164.dp else 132.dp
    val nowMs = remember(epgResults.size) { System.currentTimeMillis() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val resultIds = remember(channelResults, epgResults) {
        channelResults.map { it.streamId } + epgResults.map { it.channel.streamId }
    }
    val focusAfterHide = rememberFocusAfterHide(resultIds, hiddenChannelId, { it })
    val openQuickActions: (CachedChannelEntity) -> Unit = { ch ->
        focusAfterHide.menuOpened(resultIds, ch.streamId) { it }
        onOpenChannelQuickActions(ch)
    }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val total = channelResults.size + epgResults.size + vodResults.size + seriesResults.size

    // A recent search chip goes away when it is pressed: the remote's focus goes on to its results.
    val inputFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
    var pickedRecent by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pickedRecent, query, total > 0) {
        val picked = pickedRecent ?: return@LaunchedEffect
        if (picked != query) {
            pickedRecent = null
        } else if (isTv && total > 0) {
            withFrameNanos { }
            runCatching { resultsFocus.requestFocus() }
            pickedRecent = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = hPad, vertical = 14.dp)) {
            Text(
                text = "חיפוש גלובלי",
                style = MaterialTheme.typography.headlineMedium,
                color = PlatinumText
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("חפש ערוץ, קבוצה, תוכנית, סרט או סדרה...") },
                singleLine = true,
                // TV: the keyboard's search key closes it and moves the remote's focus to the results.
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                    keyboard?.hide()
                    focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                }),
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "נקה חיפוש", tint = SlateMutedText)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ObsidianGlassBorder,
                    focusedContainerColor = ObsidianSurfaceElevated,
                    unfocusedContainerColor = ObsidianSurfaceElevated,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(inputFocus)
                    // Remotes that Android sees as a virtual device (HDMI-CEC) don't leave a text field by themselves.
                    .onPreviewKeyEvent {
                        isTv && it.key == Key.DirectionDown && it.type == KeyEventType.KeyDown &&
                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                    }
                    .testTag("global_search_input")
            )
            VoiceSearchButton(onResult = onQueryChange)
            }
        }

        if (query.isBlank() && recentSearches.isNotEmpty()) {
            RecentSearchChips(
                searches = recentSearches,
                onPick = {
                    keyboard?.hide()
                    pickedRecent = it
                    onQueryChange(it)
                },
                onClear = {
                    // The button goes away with the chips.
                    if (isTv) runCatching { inputFocus.requestFocus() }
                    onClearRecentSearches()
                }
            )
        }

        if (query.trim().length < 2) {
            SimpleEmptyState(
                title = "הקלד לפחות 2 תווים לחיפוש",
                description = "חפש שמות ערוצים, קבוצות ספורט או תוכניות מתוך לוח השידורים (היום ומחר), סרטים וסדרות."
            )
            return
        }

        if (total == 0) {
            SimpleEmptyState(
                title = "לא נמצאו תוצאות עבור \"$query\"",
                description = "נסה מילת חיפוש אחרת באנגלית או בעברית."
            )
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().focusRequester(resultsFocus).focusGroup(),
            contentPadding = PaddingValues(bottom = if (isTv) 48.dp else 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (channelResults.isNotEmpty()) {
                item(key = "search_live_hdr") {
                    SectionHeader(title = "ערוצים חיים (${channelResults.size})")
                }
                items(channelResults, key = { "s_ch_${it.uid}" }) { ch ->
                    ChannelCard(
                        channel = ch,
                        nowNext = findNowNext.forChannel(ch),
                        isFavorite = favoriteCompositeKey(MediaContentType.LIVE, ch.streamId) in favoriteKeys,
                        onClick = { onResultOpened(query); onPlayChannel(ch) },
                        onLongClick = { openQuickActions(ch) },
                        onOpenSchedule = { onResultOpened(query); onOpenChannelSchedule(ch) },
                        onToggleFavorite = { onToggleChannelFavorite(ch) },
                        modifier = Modifier.padding(horizontal = hPad).then(focusAfterHide.modifierFor(ch.streamId))
                    )
                }
            }

            if (epgResults.isNotEmpty()) {
                item(key = "search_epg_hdr") {
                    SectionHeader(
                        title = "תוכניות ומשחקים בלוח השידורים (${epgResults.size})",
                        subtitle = "משודר עכשיו או בקרוב בערוצים שלך"
                    )
                }
                items(
                    items = epgResults,
                    key = { "s_epg_${it.channel.streamId}_${it.program.startTimeMs}" }
                ) { hit ->
                    val remKey = MatchReminderManager.reminderKey(hit.channel.streamId, hit.program.startTimeMs)
                    EpgSearchHitCard(
                        hit = hit,
                        nowMs = nowMs,
                        isReminded = !hit.isLiveNow && remKey in scheduledReminderKeys,
                        onWatchNow = { onResultOpened(query); onPlayChannel(hit.channel) },
                        onToggleReminder = { onToggleProgramReminder(hit.channel, hit.program) },
                        onOpenSchedule = { onResultOpened(query); onOpenChannelSchedule(hit.channel) },
                        onLongClick = { openQuickActions(hit.channel) },
                        modifier = Modifier.padding(horizontal = hPad).then(focusAfterHide.modifierFor(hit.channel.streamId))
                    )
                }
            }

            if (vodResults.isNotEmpty()) {
                item(key = "search_vod_section") {
                    SectionHeader(title = "סרטים (${vodResults.size})")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(vodResults, key = { "s_vod_${it.uid}" }) { movie ->
                            PosterCard(
                                title = movie.name,
                                subtitle = movie.categoryName,
                                posterUrl = movie.posterUrl,
                                rating = movie.rating,
                                isFavorite = favoriteCompositeKey(MediaContentType.MOVIE, movie.streamId) in favoriteKeys,
                                cardWidth = posterWidth,
                                onClick = { onResultOpened(query); onOpenMovie(movie) }
                            )
                        }
                    }
                }
            }

            if (seriesResults.isNotEmpty()) {
                item(key = "search_series_section") {
                    SectionHeader(title = "סדרות (${seriesResults.size})")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(seriesResults, key = { "s_ser_${it.uid}" }) { show ->
                            PosterCard(
                                title = show.name,
                                subtitle = show.categoryName,
                                posterUrl = show.posterUrl,
                                rating = show.rating,
                                isFavorite = favoriteCompositeKey(MediaContentType.SERIES, show.seriesId) in favoriteKeys,
                                cardWidth = posterWidth,
                                onClick = { onResultOpened(query); onOpenSeries(show) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearchChips(searches: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val isTv = LocalIsTvMode.current
    SectionHeader(title = "חיפושים אחרונים", actionLabel = "נקה הכל", onActionClick = onClear)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (isTv) 32.dp else 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        searches.forEach { search ->
            LuminaFilterPill(
                label = Bidi.isolate(search),
                selected = false,
                onClick = { onPick(search) },
                testTag = "recent_search_$search",
                icon = Icons.Filled.History
            )
        }
    }
}

@Composable
private fun EpgSearchHitCard(
    hit: EpgSearchHit,
    nowMs: Long,
    isReminded: Boolean,
    onWatchNow: () -> Unit,
    onToggleReminder: () -> Unit,
    onOpenSchedule: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ch = hit.channel
    val prog = hit.program
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_epg_hit_${ch.streamId}_${prog.startTimeMs}")
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.02f,
                unfocusedBorderColor = if (hit.isLiveNow) ElectricSapphire.copy(alpha = 0.65f) else ObsidianGlassBorder,
                onClick = { if (hit.isLiveNow) onWatchNow() else onOpenSchedule() },
                onLongClick = onLongClick
            )
            .background(
                if (hit.isLiveNow) ElectricSapphire.copy(alpha = 0.14f) else ObsidianSurface
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianSurfaceElevated)
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(10.dp)),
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
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = ch.name,
                        tint = ElectricSapphire,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hit.isLiveNow) LiveBadge()
                    Text(
                        text = ch.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = PlatinumText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${formatDayAndDateHe(prog.startTimeMs, nowMs)} • ${formatTimeRangeHm(prog.startTimeMs, prog.endTimeMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hit.isLiveNow) ElectricSapphire else CinemaGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Text(
            text = prog.title,
            style = MaterialTheme.typography.titleMedium,
            color = PlatinumText,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hit.isLiveNow) {
                Surface(
                    color = ElectricSapphire,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .luminaInteractive(
                            shape = RoundedCornerShape(14.dp),
                            unfocusedBorderColor = ElectricSapphire,
                            onClick = onWatchNow
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("צפה עכשיו", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            } else {
                Surface(
                    color = if (isReminded) CinemaGold.copy(alpha = 0.22f) else ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .luminaInteractive(
                            shape = RoundedCornerShape(14.dp),
                            unfocusedBorderColor = if (isReminded) CinemaGold else ObsidianGlassBorder,
                            onClick = onToggleReminder
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                            contentDescription = "תזכורת",
                            tint = if (isReminded) CinemaGold else PlatinumText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isReminded) "תזכורת פעילה" else "קבע תזכורת",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isReminded) CinemaGold else PlatinumText
                        )
                    }
                }
            }

            Surface(
                color = ObsidianSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .luminaInteractive(
                        shape = RoundedCornerShape(14.dp),
                        unfocusedBorderColor = ElectricSapphire.copy(alpha = 0.5f),
                        onClick = onOpenSchedule
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = "לוח שידורים מלא",
                        tint = ElectricSapphire,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("לוח מלא", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                }
            }
        }
    }
}

/**
 * Mic button: free Google speech recognition (Hebrew first), the text goes into the search box.
 * A separate button rather than an icon inside the field, so the TV remote can reach it. Hidden
 * when the device has no speech recognizer.
 */
@Composable
private fun VoiceSearchButton(onResult: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val intent = remember {
        android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "he-IL")
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "מה לחפש?")
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }
    val available = remember { intent.resolveActivity(context.packageManager) != null }
    if (!available) return
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
        if (!text.isNullOrEmpty()) onResult(text)
    }
    Spacer(Modifier.width(8.dp))
    IconButton(
        onClick = { runCatching { launcher.launch(intent) } },
        modifier = Modifier.size(52.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = "חיפוש קולי",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

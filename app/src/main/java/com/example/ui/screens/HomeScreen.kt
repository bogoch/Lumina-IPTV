package com.example.ui.screens

import com.example.ui.components.formatRating
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.heCount
import com.example.ui.components.Bidi
import com.example.data.cloud.RemoteCommands
import com.example.ui.components.MatchdayCard
import com.example.viewmodel.NowForYou
import com.example.viewmodel.Matchday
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.forChannel
import com.example.data.cloud.FavoriteItem
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.WatchProgress
import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.football.UpcomingFollowed
import com.example.data.iptv.MatchReminderManager
import com.example.data.iptv.SportsHubData
import com.example.data.iptv.SyncProgress
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.ui.components.CompactChannelTile
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.SyncErrorCard
import com.example.ui.components.EmptyProviderHero
import com.example.ui.components.HeroSpotlightBanner
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncProgressBanner
import com.example.ui.components.formatTimeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.components.sortChannelsByFavoriteOrder
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.ContinueWatching
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.favoriteCompositeKey
import java.util.Calendar

private data class HeroSpotlightModel(
    val contentType: MediaContentType,
    val itemKey: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val isLive: Boolean,
    val backdropUrl: String,
    val onPlay: () -> Unit,
    val onToggleFavorite: () -> Unit
)

@Composable
fun HomeScreen(
    activePlaylist: PlaylistProfile?,
    syncProgress: SyncProgress,
    channels: List<CachedChannelEntity>,
    vodMovies: List<CachedVodEntity>,
    seriesList: List<CachedSeriesEntity>,
    favoriteKeys: Set<String>,
    watchHistory: List<WatchProgress>,
    epgMap: Map<String, List<CachedEpgEntity>>,
    findNowNext: (String) -> EpgNowNext,
    onAddProvider: () -> Unit,
    onPlayChannel: (CachedChannelEntity) -> Unit,
    onOpenMovie: (CachedVodEntity) -> Unit,
    onOpenSeries: (CachedSeriesEntity) -> Unit,
    onResumeProgress: (WatchProgress) -> Unit,
    onRemoveFromHistory: (WatchProgress) -> Unit = {},
    /** Episodes known to have none after them (see ContinueWatching.episodeKey). */
    lastEpisodes: Set<String> = emptySet(),
    /** "Next episode": opens the page of the series this finished episode belongs to. */
    onOpenNextEpisode: (WatchProgress) -> Unit = {},
    onToggleFavorite: (MediaContentType, String, String, String, String, String) -> Unit,
    onNavigateToLive: () -> Unit,
    onNavigateToMovies: () -> Unit,
    onNavigateToSeries: () -> Unit,
    sportsHub: SportsHubData = SportsHubData(),
    footballFixtures: List<FootballFixture> = emptyList(),
    followedTeams: Set<String> = emptySet(),
    antiSpoilerMode: Boolean = false,
    watchedMovieKeys: Set<String> = emptySet(),
    favoriteChannelOrder: List<String> = emptyList(),
    watchlistItems: List<FavoriteItem> = emptyList(),
    scheduledReminderKeys: Set<String> = emptySet(),
    scheduledRemindersCount: Int = 0,
    onOpenMyReminders: () -> Unit = {},
    onToggleProgramReminder: (CachedChannelEntity, CachedEpgEntity) -> Unit = { _, _ -> },
    onOpenChannelQuickActions: (CachedChannelEntity) -> Unit = {},
    onOpenFootballCenter: () -> Unit = {},
    onOpenSportsMultiView: () -> Unit = {},
    lastSyncError: String? = null,
    onRetrySync: () -> Unit = {},
    /** Bumped when the player closes: TV puts the focus back on "צפה עכשיו". */
    restoreFocusToken: Int = 0,
    fixtureBroadcasters: Map<String, String> = emptyMap(),
    onWatchFixture: (FootballFixture) -> Unit = {},
    onToggleFixtureReminder: (FootballFixture) -> Unit = {},
    recordings: List<RemoteCommands.Recording> = emptyList(),
    onPlayRecording: (RemoteCommands.Recording) -> Unit = {},
    onDeleteRecording: (RemoteCommands.Recording) -> Unit = {}
) {
    if (activePlaylist == null) {
        EmptyProviderHero(onAddProviderClick = onAddProvider)
        return
    }

    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 32.dp else 20.dp
    val posterWidth = if (isTv) 168.dp else 136.dp

    val favoriteChannels = remember(channels, favoriteKeys, favoriteChannelOrder) {
        sortChannelsByFavoriteOrder(
            channels.filter { favoriteCompositeKey(MediaContentType.LIVE, it.streamId) in favoriteKeys },
            favoriteChannelOrder
        )
    }
    val recentLiveChannels = remember(watchHistory, channels, activePlaylist.id) {
        val byId = channels.associateBy { it.streamId }
        watchHistory
            .asSequence()
            .filter {
                it.playlistId == activePlaylist.id &&
                    MediaContentType.fromRaw(it.contentType) == MediaContentType.LIVE
            }
            .mapNotNull { byId[it.itemKey] }
            .distinctBy { it.streamId }
            .take(15)
            .toList()
    }
    var editingHistory by remember(activePlaylist.id) { mutableStateOf(false) }
    var confirmRemoveItem by remember { mutableStateOf<WatchProgress?>(null) }
    confirmRemoveItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmRemoveItem = null },
            title = { Text("להסיר מהמשך צפייה?") },
            text = { Text(item.title) },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveFromHistory(item)
                    confirmRemoveItem = null
                }) { Text("הסר") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveItem = null }) { Text("ביטול") }
            }
        )
    }
    var confirmDeleteRecording by remember { mutableStateOf<RemoteCommands.Recording?>(null) }
    confirmDeleteRecording?.let { rec ->
        AlertDialog(
            onDismissRequest = { confirmDeleteRecording = null },
            title = { Text("למחוק את ההקלטה?") },
            text = { Text(rec.title) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteRecording(rec)
                    confirmDeleteRecording = null
                }) { Text("מחק") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteRecording = null }) { Text("ביטול") }
            }
        )
    }
    val activeHistory = remember(watchHistory, activePlaylist.id, lastEpisodes) {
        ContinueWatching.rowFor(watchHistory, activePlaylist.id, System.currentTimeMillis(), lastEpisodes)
    }
    LaunchedEffect(activeHistory.isEmpty()) {
        if (activeHistory.isEmpty()) editingHistory = false
    }

    // "הערב בטלוויזיה" (Prime Time 20:00–23:59 tonight across Favorite channels, falling back to top Live channels)
    val primeTimeItems = remember(channels, favoriteChannels, epgMap) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 20)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val primeStartMs = cal.timeInMillis
        val primeEndMs = primeStartMs + 4 * 3_600_000L
        val nowMs = System.currentTimeMillis()
        val sourceChannels = (favoriteChannels.ifEmpty { channels }).take(35)
        val results = ArrayList<Pair<CachedChannelEntity, CachedEpgEntity>>(24)
        for (ch in sourceChannels) {
            val progs = epgMap[ch.streamId]?.takeIf { it.isNotEmpty() }
                ?: epgMap[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
                ?: continue
            val tonightProgs = progs.filter { prog ->
                prog.endTimeMs > nowMs &&
                    prog.startTimeMs < primeEndMs &&
                    prog.endTimeMs > primeStartMs
            }.take(2)
            tonightProgs.forEach { prog -> results.add(ch to prog) }
        }
        results.sortedBy { it.second.startTimeMs }.take(20)
    }

    val watchlistResolved = remember(watchlistItems, vodMovies, seriesList) {
        val vodById = vodMovies.associateBy { it.streamId }
        val seriesById = seriesList.associateBy { it.seriesId }
        watchlistItems.mapNotNull { item ->
            when (MediaContentType.fromRaw(item.contentType)) {
                MediaContentType.MOVIE -> vodById[item.itemKey]?.let { item to it }
                MediaContentType.SERIES -> seriesById[item.itemKey]?.let { item to it }
                else -> null
            }
        }
    }

    // Dynamic focus-driven hero spotlight (updates smoothly as user navigates with Android TV D-Pad!)
    // Order: the channel watched last (one press back to it), then a favourite, then a movie.
    val defaultHero: HeroSpotlightModel? = remember(vodMovies, channels, favoriteChannels, recentLiveChannels, epgMap) {
        val firstVod = vodMovies.firstOrNull { it.posterUrl.isNotBlank() } ?: vodMovies.firstOrNull()
        val lastChannel = recentLiveChannels.firstOrNull()
        val firstChannel = lastChannel ?: favoriteChannels.firstOrNull() ?: channels.firstOrNull()
        val preferChannel = lastChannel != null || favoriteChannels.isNotEmpty() || firstVod == null
        when {
            firstChannel != null && preferChannel -> {
                val now = findNowNext.forChannel(firstChannel).current
                HeroSpotlightModel(
                    contentType = MediaContentType.LIVE,
                    itemKey = firstChannel.streamId,
                    title = firstChannel.name,
                    subtitle = now?.title ?: firstChannel.categoryName,
                    badge = if (firstChannel == lastChannel) "ערוץ אחרון" else firstChannel.categoryName,
                    isLive = true,
                    backdropUrl = firstChannel.logoUrl,
                    onPlay = { onPlayChannel(firstChannel) },
                    onToggleFavorite = {
                        onToggleFavorite(
                            MediaContentType.LIVE,
                            firstChannel.streamId,
                            firstChannel.name,
                            firstChannel.categoryName,
                            firstChannel.logoUrl,
                            firstChannel.streamUrl
                        )
                    }
                )
            }
            firstVod != null -> HeroSpotlightModel(
                contentType = MediaContentType.MOVIE,
                itemKey = firstVod.streamId,
                title = firstVod.name,
                subtitle = firstVod.categoryName,
                badge = formatRating(firstVod.rating)?.let { "★ $it · סרט" } ?: "סרט מומלץ",
                isLive = false,
                backdropUrl = firstVod.posterUrl,
                onPlay = { onOpenMovie(firstVod) },
                onToggleFavorite = {
                    onToggleFavorite(
                        MediaContentType.MOVIE,
                        firstVod.streamId,
                        firstVod.name,
                        firstVod.categoryName,
                        firstVod.posterUrl,
                        firstVod.streamUrl
                    )
                }
            )
            firstChannel != null -> {
                val now = findNowNext.forChannel(firstChannel).current
                HeroSpotlightModel(
                    contentType = MediaContentType.LIVE,
                    itemKey = firstChannel.streamId,
                    title = firstChannel.name,
                    subtitle = now?.title ?: firstChannel.categoryName,
                    badge = firstChannel.categoryName,
                    isLive = true,
                    backdropUrl = firstChannel.logoUrl,
                    onPlay = { onPlayChannel(firstChannel) },
                    onToggleFavorite = {
                        onToggleFavorite(
                            MediaContentType.LIVE,
                            firstChannel.streamId,
                            firstChannel.name,
                            firstChannel.categoryName,
                            firstChannel.logoUrl,
                            firstChannel.streamUrl
                        )
                    }
                )
            }
            else -> null
        }
    }

    var focusedHero by remember(activePlaylist.id) { mutableStateOf<HeroSpotlightModel?>(null) }
    val hero = focusedHero ?: defaultHero

    // TV: when Home opens, the remote starts on "צפה עכשיו" instead of nowhere.
    val heroPlayFocus = remember { FocusRequester() }
    val hasHero = hero != null
    LaunchedEffect(isTv, hasHero, restoreFocusToken) {
        if (isTv && hasHero) {
            withFrameNanos { }
            runCatching { heroPlayFocus.requestFocus() }
        }
    }

    val showFootballBanner = sportsHub.hasAnySportsContent || footballFixtures.isNotEmpty()
    // Matchday mode: a followed team plays today, so the football card becomes that match.
    val matchdayFixture = remember(footballFixtures, followedTeams) {
        Matchday.pick(footballFixtures, followedTeams, System.currentTimeMillis())
    }
    val nowForYou = remember(favoriteChannels, recentLiveChannels, epgMap) {
        NowForYou.pick(favoriteChannels + recentLiveChannels, { findNowNext.forChannel(it).current }, System.currentTimeMillis())
    }
    val showRemindersPill = scheduledRemindersCount > 0
    // On TV the football card and the reminders pill sit inside the hero, beside the title, so the
    // hero stays short and "continue watching" and favourites show on the first screen.
    val bannersInHero = isTv && hero != null && (showFootballBanner || showRemindersPill)

    // Football & Sports Match Center Quick Banner
    val footballBanner: @Composable (Modifier) -> Unit = { modifier ->
        if (matchdayFixture != null) {
            MatchdayCard(
                fixture = matchdayFixture,
                followedTeams = followedTeams,
                antiSpoilerMode = antiSpoilerMode,
                broadcasterLabel = fixtureBroadcasters[matchdayFixture.eventId],
                isReminded = MatchReminderManager.reminderKey("fix_${matchdayFixture.eventId}", matchdayFixture.kickoffMs) in scheduledReminderKeys,
                onWatch = { onWatchFixture(matchdayFixture) },
                onToggleReminder = { onToggleFixtureReminder(matchdayFixture) },
                modifier = modifier.testTag("home_matchday_card")
            )
        } else {
        val liveFixtures = remember(footballFixtures) { footballFixtures.filter { it.isLive } }
        val featuredFixture = remember(footballFixtures, followedTeams) {
            footballFixtures.firstOrNull { it.isLive && FootballDirectory.matchesFollowedTeam(it, followedTeams) }
                ?: footballFixtures.firstOrNull { it.isLive }
                ?: footballFixtures.firstOrNull { it.isUpcoming && FootballDirectory.matchesFollowedTeam(it, followedTeams) }
                ?: footballFixtures.firstOrNull { it.isUpcoming }
        }
        val firstLiveEpg = sportsHub.liveMatches.firstOrNull()
        val (headline, detail) = when {
            featuredFixture != null -> footballBannerLines(featuredFixture, liveFixtures.size, antiSpoilerMode)
            firstLiveEpg != null ->
                "עכשיו בשידור: ${Bidi.isolate(firstLiveEpg.program.title)} • ${Bidi.isolate(firstLiveEpg.channel.name)}" to null
            else ->
                "${heCount(sportsHub.sportsChannels.size, "ערוץ ספורט אחד", "ערוצי ספורט")} • לוח משחקים, הרכבים וסטטיסטיקה בזמן אמת" to null
        }

        Column(
            modifier = modifier
                .testTag("home_football_banner")
                .luminaInteractive(
                    shape = RoundedCornerShape(20.dp),
                    tvScale = 1.03f,
                    unfocusedBorderColor = PitchGreen.copy(alpha = 0.35f),
                    onClick = onOpenFootballCenter
                )
                .background(ObsidianSurfaceElevated)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // The narrow TV card gives the ball's width to the team names when it shows a match.
                if (!isTv || detail == null) Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PitchGreen.copy(alpha = 0.2f))
                        .border(1.dp, PitchGreen.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsSoccer,
                        contentDescription = "מרכז כדורגל",
                        tint = PitchGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "מרכז כדורגל חי",
                        style = MaterialTheme.typography.titleMedium,
                        color = PlatinumText
                    )
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText,
                        // The score has its own line below a match. A phone lets long team names wrap;
                        // the TV card stays at one line so it does not grow inside the hero.
                        maxLines = if (detail == null || !isTv) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail != null) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMutedText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (sportsHub.sportsChannels.size >= 2) {
                    Surface(
                        color = ObsidianSurfaceElevated.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .testTag("home_sports_multiview_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                unfocusedBorderColor = ObsidianGlassBorder,
                                onClick = onOpenSportsMultiView
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Splitscreen,
                                contentDescription = "2 משחקים במקביל",
                                tint = PitchGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "2 במקביל",
                                style = MaterialTheme.typography.labelMedium,
                                color = PlatinumText
                            )
                        }
                    }
                }
            }
        }
        }
    }

    // Quick "התזכורות שלי" strip when user has active reminders
    val remindersPill: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier = modifier
                .testTag("home_my_reminders_banner")
                .luminaInteractive(
                    shape = RoundedCornerShape(14.dp),
                    tvScale = 1.03f,
                    unfocusedBorderColor = CinemaGold.copy(alpha = 0.5f),
                    onClick = onOpenMyReminders
                )
                .background(CinemaGold.copy(alpha = 0.14f))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = "התזכורות שלי",
                tint = CinemaGold,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "התזכורות שלי ($scheduledRemindersCount שידורים מתוזמנים)",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "צפה ונהל",
                style = MaterialTheme.typography.labelMedium,
                color = CinemaGold,
                fontWeight = FontWeight.Bold
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (isTv) 48.dp else 96.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 22.dp)
    ) {
        if (hero != null) {
            item(key = "home_hero") {
                val heroIsFavorite = favoriteCompositeKey(hero.contentType, hero.itemKey) in favoriteKeys
                HeroSpotlightBanner(
                    title = hero.title,
                    subtitle = hero.subtitle,
                    badgeText = hero.badge,
                    isLive = hero.isLive,
                    backdropUrl = hero.backdropUrl,
                    isFavorite = heroIsFavorite,
                    onPlayClick = hero.onPlay,
                    onFavoriteClick = hero.onToggleFavorite,
                    playFocusRequester = if (isTv) heroPlayFocus else null,
                    sideContent = if (bannersInHero) {
                        {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (showFootballBanner) footballBanner(Modifier.fillMaxWidth())
                                if (showRemindersPill) remindersPill(Modifier.fillMaxWidth())
                            }
                        }
                    } else null
                )
            }
        }

        if (lastSyncError != null && !syncProgress.isSyncing) {
            item(key = "home_sync_error") {
                SyncErrorCard(
                    message = lastSyncError,
                    onRetry = onRetrySync,
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }
        }

        // Only while syncing: an always-present empty item still adds a row gap under the hero.
        if (syncProgress.isSyncing) {
            item(key = "home_sync_banner") {
                SyncProgressBanner(syncProgress = syncProgress)
            }
        }

        if (showFootballBanner && !bannersInHero) {
            item(key = "home_football_center_banner") {
                footballBanner(Modifier.fillMaxWidth().padding(horizontal = hPad))
            }
        }

        if (showRemindersPill && !bannersInHero) {
            item(key = "home_my_reminders_pill") {
                remindersPill(Modifier.fillMaxWidth().padding(horizontal = hPad))
            }
        }

        // 1. Continue Watching (VOD & Series synced across phone & Android TV!)
        // Edit mode: a visible "ערוך" button (no long-press menu), then OK/tap on a card removes it.
        if (activeHistory.isNotEmpty()) {
            item(key = "home_continue_watching") {
                SectionHeader(
                    title = "המשך צפייה",
                    subtitle = when {
                        editingHistory -> "בחר פריט כדי להסיר אותו"
                        isTv -> null
                        else -> "מסונכרן אוטומטית בין כל המכשירים שלך"
                    },
                    actionLabel = if (editingHistory) "סיום" else "ערוך",
                    onActionClick = { editingHistory = !editingHistory }
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(activeHistory, key = { "hist_${it.item.id}" }) { (progress, isNext) ->
                        val open = { if (isNext) onOpenNextEpisode(progress) else onResumeProgress(progress) }
                        ContinueWatchingCard(
                            item = progress,
                            isNext = isNext,
                            modifier = if (isNext) Modifier.testTag("continue_next_${progress.itemKey}") else Modifier,
                            removeMode = editingHistory,
                            onLongClick = { confirmRemoveItem = progress },
                            onClick = {
                                if (editingHistory) confirmRemoveItem = progress else open()
                            },
                            onFocused = {
                                if (isTv && !editingHistory) {
                                    val rawType = MediaContentType.fromRaw(progress.contentType)
                                    val isLive = rawType == MediaContentType.LIVE
                                    val favType = if (rawType == MediaContentType.EPISODE) {
                                        MediaContentType.SERIES
                                    } else {
                                        rawType
                                    }
                                    val favKey = if (rawType == MediaContentType.EPISODE) {
                                        progress.seriesId.ifBlank { progress.itemKey }
                                    } else {
                                        progress.itemKey
                                    }
                                    focusedHero = HeroSpotlightModel(
                                        contentType = favType,
                                        itemKey = favKey,
                                        title = progress.title,
                                        // Its subtitle names the episode that was finished.
                                        subtitle = if (isNext) "" else progress.subtitle,
                                        badge = if (isLive) "ערוץ אחרון" else if (isNext) "הפרק הבא" else "המשך צפייה",
                                        isLive = isLive,
                                        backdropUrl = progress.posterUrl,
                                        onPlay = open,
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                favType,
                                                favKey,
                                                progress.title,
                                                progress.subtitle,
                                                progress.posterUrl,
                                                progress.streamUrl
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Recordings: programmes marked "record", played from the provider's archive.
        val shownRecordings = recordings.filter { rec ->
            val days = channels.firstOrNull { it.streamId == rec.streamId }?.tvArchiveDurationDays ?: 1
            val now = System.currentTimeMillis()
            rec.endMs > now || RemoteCommands.isPlayable(rec, days, now)
        }
        if (shownRecordings.isNotEmpty()) {
            item(key = "home_recordings") {
                SectionHeader(
                    title = "הקלטות",
                    subtitle = if (isTv) null else "מהארכיון של הספק. לחיצה ארוכה מוחקת"
                )
                Spacer(Modifier.height(10.dp))
                val nowMs = System.currentTimeMillis()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(shownRecordings, key = { "rec_${it.key}" }) { rec ->
                        val ready = rec.endMs <= nowMs
                        Column(
                            modifier = Modifier
                                .width(if (isTv) 240.dp else 200.dp)
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1.04f,
                                    unfocusedBorderColor = if (ready) LiveCrimson.copy(alpha = 0.45f) else ObsidianGlassBorder,
                                    onClick = { onPlayRecording(rec) },
                                    onLongClick = { confirmDeleteRecording = rec }
                                )
                                .background(ObsidianSurface)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(rec.channelName, style = MaterialTheme.typography.labelMedium, color = SlateMutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(rec.title, style = MaterialTheme.typography.titleSmall, color = PlatinumText, fontWeight = FontWeight.Bold, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = recordingStatusText(rec, nowMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ready) LiveCrimsonText else CinemaGold
                            )
                        }
                    }
                }
            }
        }

        // "עכשיו בשבילך": what is on now on the channels the viewer actually watches.
        if (nowForYou.isNotEmpty()) {
            item(key = "home_now_for_you") {
                SectionHeader(
                    title = "עכשיו בשבילך",
                    subtitle = if (isTv) null else "מה משודר עכשיו בערוצים שאתה רואה"
                )
                Spacer(Modifier.height(10.dp))
                val nowMs = System.currentTimeMillis()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(nowForYou, key = { "nfy_${it.channel.uid}" }) { entry ->
                        NowForYouCard(
                            entry = entry,
                            nowMs = nowMs,
                            onClick = { onPlayChannel(entry.channel) },
                            onLongClick = { onOpenChannelQuickActions(entry.channel) }
                        )
                    }
                }
            }
        }

        // 2. Favorite Live Channels
        if (favoriteChannels.isNotEmpty()) {
            item(key = "home_fav_channels") {
                SectionHeader(
                    title = "ערוצים מועדפים",
                    actionLabel = "כל הערוצים",
                    onActionClick = onNavigateToLive
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(favoriteChannels.take(20), key = { "fav_ch_${it.uid}" }) { ch ->
                        val nowTitle = findNowNext.forChannel(ch).current?.title
                        CompactChannelTile(
                            channel = ch,
                            nowTitle = nowTitle,
                            onClick = { onPlayChannel(ch) },
                            onLongClick = { onOpenChannelQuickActions(ch) },
                            onFocused = {
                                if (isTv) {
                                    focusedHero = HeroSpotlightModel(
                                        contentType = MediaContentType.LIVE,
                                        itemKey = ch.streamId,
                                        title = ch.name,
                                        subtitle = nowTitle ?: ch.categoryName,
                                        badge = ch.categoryName,
                                        isLive = true,
                                        backdropUrl = ch.logoUrl,
                                        onPlay = { onPlayChannel(ch) },
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                MediaContentType.LIVE,
                                                ch.streamId,
                                                ch.name,
                                                ch.categoryName,
                                                ch.logoUrl,
                                                ch.streamUrl
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 3. Recent Live Channels (Instant 1-Tap Return to Recently Watched Channels!)
        if (recentLiveChannels.isNotEmpty()) {
            item(key = "home_recent_channels") {
                SectionHeader(
                    title = "ערוצים אחרונים",
                    subtitle = "חזרה מיידית לערוצים שצפית בהם לאחרונה",
                    actionLabel = "כל הערוצים",
                    onActionClick = onNavigateToLive
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recentLiveChannels, key = { "recent_ch_${it.uid}" }) { ch ->
                        val nowTitle = findNowNext.forChannel(ch).current?.title
                        CompactChannelTile(
                            channel = ch,
                            nowTitle = nowTitle,
                            onClick = { onPlayChannel(ch) },
                            onLongClick = { onOpenChannelQuickActions(ch) },
                            onFocused = {
                                if (isTv) {
                                    focusedHero = HeroSpotlightModel(
                                        contentType = MediaContentType.LIVE,
                                        itemKey = ch.streamId,
                                        title = ch.name,
                                        subtitle = nowTitle ?: ch.categoryName,
                                        badge = "ערוץ אחרון • ${Bidi.isolate(ch.categoryName)}",
                                        isLive = true,
                                        backdropUrl = ch.logoUrl,
                                        onPlay = { onPlayChannel(ch) },
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                MediaContentType.LIVE,
                                                ch.streamId,
                                                ch.name,
                                                ch.categoryName,
                                                ch.logoUrl,
                                                ch.streamUrl
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 2b. "הערב בטלוויזיה" (Prime Time Tonight 20:00–00:00)
        if (primeTimeItems.isNotEmpty()) {
            item(key = "home_prime_time_tonight") {
                SectionHeader(
                    title = "הערב בטלוויזיה (20:00–00:00)",
                    subtitle = if (favoriteChannels.isNotEmpty()) {
                        "תוכניות הערב בערוצים המועדפים שלך"
                    } else {
                        "השידורים הבולטים הערב בלוח השידורים"
                    },
                    actionLabel = "לוח מלא",
                    onActionClick = onNavigateToLive
                )
                Spacer(Modifier.height(10.dp))
                val nowMs = System.currentTimeMillis()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        primeTimeItems,
                        key = { (ch, prog) -> "pt_${ch.streamId}_${prog.startTimeMs}" }
                    ) { (ch, prog) ->
                        val isLiveNow = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                        val reminderKey = MatchReminderManager.reminderKey(ch.streamId, prog.startTimeMs)
                        val isReminded = reminderKey in scheduledReminderKeys
                        Column(
                            modifier = Modifier
                                .width(if (isTv) 240.dp else 210.dp)
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1.04f,
                                    unfocusedBorderColor = if (isLiveNow) LiveCrimson.copy(alpha = 0.5f) else ObsidianGlassBorder,
                                    onClick = {
                                        if (isLiveNow) onPlayChannel(ch)
                                        else onToggleProgramReminder(ch, prog)
                                    },
                                    onLongClick = { onOpenChannelQuickActions(ch) }
                                )
                                .background(ObsidianSurface)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (ch.logoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ch.logoUrl,
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(ObsidianSurfaceElevated)
                                    )
                                }
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = if (isLiveNow) LiveCrimson else ElectricSapphire.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isLiveNow) "חי" else formatTimeHm(prog.startTimeMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlatinumText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = prog.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isLiveNow -> Icons.Filled.PlayArrow
                                        isReminded -> Icons.Filled.NotificationsActive
                                        else -> Icons.Filled.NotificationsNone
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isLiveNow -> LiveCrimson
                                        isReminded -> CinemaGold
                                        else -> SlateMutedText
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when {
                                        isLiveNow -> "צפה עכשיו"
                                        isReminded -> "תזכורת פעילה"
                                        else -> "קבע תזכורת"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isLiveNow -> PlatinumText
                                        isReminded -> CinemaGold
                                        else -> SlateMutedText
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2c. Cloud-Synced Watchlist ("לצפייה מאוחר יותר")
        if (watchlistResolved.isNotEmpty()) {
            item(key = "home_watchlist_strip") {
                SectionHeader(
                    title = "לצפייה מאוחר יותר",
                    subtitle = "${heCount(watchlistResolved.size, "פריט אחד", "סרטים וסדרות")} שמורים בענן"
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(watchlistResolved, key = { (item, _) -> "wl_${item.contentType}_${item.itemKey}" }) { (item, entity) ->
                        when (entity) {
                            is CachedVodEntity -> PosterCard(
                                title = entity.name,
                                subtitle = "סרט • ${entity.categoryName}",
                                posterUrl = entity.posterUrl,
                                rating = entity.rating,
                                isFavorite = favoriteCompositeKey(MediaContentType.MOVIE, entity.streamId) in favoriteKeys,
                                isWatched = entity.streamId in watchedMovieKeys,
                                cardWidth = posterWidth,
                                onClick = { onOpenMovie(entity) }
                            )
                            is CachedSeriesEntity -> PosterCard(
                                title = entity.name,
                                subtitle = "סדרה • ${entity.categoryName}",
                                posterUrl = entity.posterUrl,
                                rating = entity.rating,
                                isFavorite = favoriteCompositeKey(MediaContentType.SERIES, entity.seriesId) in favoriteKeys,
                                cardWidth = posterWidth,
                                onClick = { onOpenSeries(entity) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Live TV Quick Strip
        if (channels.isNotEmpty()) {
            item(key = "home_live_strip") {
                SectionHeader(
                    title = "שידור חי עכשיו",
                    subtitle = "${heCount(channels.size, "ערוץ אחד", "ערוצים")} זמינים",
                    actionLabel = "לוח שידורים",
                    onActionClick = onNavigateToLive
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(channels.take(24), key = { "live_strip_${it.uid}" }) { ch ->
                        val nowTitle = findNowNext.forChannel(ch).current?.title
                        CompactChannelTile(
                            channel = ch,
                            nowTitle = nowTitle,
                            onClick = { onPlayChannel(ch) },
                            onLongClick = { onOpenChannelQuickActions(ch) },
                            onFocused = {
                                if (isTv) {
                                    focusedHero = HeroSpotlightModel(
                                        contentType = MediaContentType.LIVE,
                                        itemKey = ch.streamId,
                                        title = ch.name,
                                        subtitle = nowTitle ?: ch.categoryName,
                                        badge = ch.categoryName,
                                        isLive = true,
                                        backdropUrl = ch.logoUrl,
                                        onPlay = { onPlayChannel(ch) },
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                MediaContentType.LIVE,
                                                ch.streamId,
                                                ch.name,
                                                ch.categoryName,
                                                ch.logoUrl,
                                                ch.streamUrl
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 4. Latest Movies Carousel
        if (vodMovies.isNotEmpty()) {
            item(key = "home_movies_strip") {
                SectionHeader(
                    title = "סרטים שנוספו לאחרונה",
                    subtitle = "${heCount(vodMovies.size, "סרט אחד", "סרטים")} בספרייה",
                    actionLabel = "לכל הסרטים",
                    onActionClick = onNavigateToMovies
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(vodMovies.take(25), key = { "vod_strip_${it.uid}" }) { movie ->
                        PosterCard(
                            title = movie.name,
                            subtitle = movie.categoryName,
                            posterUrl = movie.posterUrl,
                            rating = movie.rating,
                            isFavorite = favoriteCompositeKey(MediaContentType.MOVIE, movie.streamId) in favoriteKeys,
                            isWatched = movie.streamId in watchedMovieKeys,
                            cardWidth = posterWidth,
                            onClick = { onOpenMovie(movie) },
                            onFocused = {
                                if (isTv) {
                                    focusedHero = HeroSpotlightModel(
                                        contentType = MediaContentType.MOVIE,
                                        itemKey = movie.streamId,
                                        title = movie.name,
                                        subtitle = movie.categoryName,
                                        badge = formatRating(movie.rating)?.let { "★ $it · סרט" } ?: "סרט",
                                        isLive = false,
                                        backdropUrl = movie.posterUrl,
                                        onPlay = { onOpenMovie(movie) },
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                MediaContentType.MOVIE,
                                                movie.streamId,
                                                movie.name,
                                                movie.categoryName,
                                                movie.posterUrl,
                                                movie.streamUrl
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // 5. Series Carousel
        if (seriesList.isNotEmpty()) {
            item(key = "home_series_strip") {
                SectionHeader(
                    title = "סדרות נבחרות",
                    subtitle = "${heCount(seriesList.size, "סדרה אחת", "סדרות")} בספרייה",
                    actionLabel = "לכל הסדרות",
                    onActionClick = onNavigateToSeries
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(seriesList.take(25), key = { "series_strip_${it.uid}" }) { show ->
                        PosterCard(
                            title = show.name,
                            subtitle = show.categoryName,
                            posterUrl = show.posterUrl,
                            rating = show.rating,
                            isFavorite = favoriteCompositeKey(MediaContentType.SERIES, show.seriesId) in favoriteKeys,
                            cardWidth = posterWidth,
                            onClick = { onOpenSeries(show) },
                            onFocused = {
                                if (isTv) {
                                    focusedHero = HeroSpotlightModel(
                                        contentType = MediaContentType.SERIES,
                                        itemKey = show.seriesId,
                                        title = show.name,
                                        subtitle = show.plot.ifBlank { show.categoryName },
                                        badge = formatRating(show.rating)?.let { "★ $it · סדרה" } ?: "סדרה",
                                        isLive = false,
                                        backdropUrl = show.backdropUrl.ifBlank { show.posterUrl },
                                        onPlay = { onOpenSeries(show) },
                                        onToggleFavorite = {
                                            onToggleFavorite(
                                                MediaContentType.SERIES,
                                                show.seriesId,
                                                show.name,
                                                show.categoryName,
                                                show.posterUrl,
                                                ""
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun NowForYouCard(
    entry: NowForYou.Entry,
    nowMs: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val p = entry.program
    val fraction = ((nowMs - p.startTimeMs).toFloat() / (p.endTimeMs - p.startTimeMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .width(if (isTv) 240.dp else 200.dp)
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.04f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .background(ObsidianSurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = entry.channel.name,
            style = MaterialTheme.typography.labelMedium,
            color = SlateMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = p.title,
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ObsidianSurfaceElevated)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(LiveCrimson)
            )
        }
        Text(
            text = NowForYou.startedText(p, nowMs),
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText
        )
    }
}

/**
 * The two lines of the home football card: the teams, then score · minute · other live games.
 * The score comes first on its line, so a narrow card only ever cuts what follows it.
 */
internal fun footballBannerLines(fixture: FootballFixture, liveCount: Int, hideScore: Boolean): Pair<String, String> {
    if (!fixture.isLive) {
        val teams = "${Bidi.isolate(fixture.homeNameHe)} נגד ${Bidi.isolate(fixture.awayNameHe)}"
        return teams to "המשחק הבא · ${Bidi.isolate(fixture.leagueNameHe)}"
    }
    val others = liveCount - 1
    val detail = listOfNotNull(
        if (hideScore) "בשידור חי" else Bidi.pair(fixture.homeScore, fixture.awayScore),
        fixture.statusDetail.takeIf { !hideScore && it.isNotBlank() }?.let { Bidi.ltr(it) },
        // In words: "+2 חיים" reads as two more lives.
        if (others > 0) "עוד ${heCount(others, "משחק חי אחד", "משחקים חיים")}" else null
    ).joinToString(" · ")
    return Bidi.pair(fixture.homeNameHe, fixture.awayNameHe) to detail
}

/**
 * When a recording airs, or that it can be watched. Nothing is recorded here: the provider's archive
 * plays the programme once it ended, so while it is on the card says when that is.
 */
internal fun recordingStatusText(rec: RemoteCommands.Recording, nowMs: Long): String = when {
    rec.endMs <= nowMs -> "● מוכן לצפייה"
    rec.startMs <= nowMs -> "משודר עכשיו, מוכן ב־${formatTimeHm(rec.endMs)}"
    else -> {
        val day = UpcomingFollowed.dayLabel(rec.startMs, nowMs).replace('\n', ' ')
        // "יוקלט היום", "יוקלט מחר", but "יוקלט ביום ב׳ 25.12".
        val onDay = if (day == "היום" || day == "מחר") day else "ב$day"
        "יוקלט $onDay ב־${formatTimeHm(rec.startMs)}"
    }
}

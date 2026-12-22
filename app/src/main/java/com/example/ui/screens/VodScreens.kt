package com.example.ui.screens

import com.example.ui.components.LuminaProgressBar
import com.example.ui.components.heCount
import com.example.ui.theme.ElectricSapphireBright
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextStyle
import com.example.ui.components.Bidi
import com.example.ui.components.formatRating
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SeriesDetails
import com.example.data.iptv.SeriesEpisode
import com.example.data.iptv.VodDetails
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyProviderHero
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.PosterCard
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.ContinueWatching
import com.example.viewmodel.DetailOverlayState
import com.example.viewmodel.SeriesResume
import com.example.viewmodel.favoriteCompositeKey

private enum class MovieSortOption(val label: String) {
    RECENT("נוספו לאחרונה"),
    RATING("דירוג גבוה"),
    ALPHA("א–ת")
}

private enum class SeriesSortOption(val label: String) {
    ALPHA("א–ת"),
    RATING("דירוג גבוה"),
    NEWEST("חדש ביותר")
}

@Composable
fun MoviesScreen(
    activePlaylist: PlaylistProfile?,
    movies: List<CachedVodEntity>,
    categories: List<String>,
    favoriteKeys: Set<String>,
    watchedMovieKeys: Set<String> = emptySet(),
    watchlistKeys: Set<String> = emptySet(),
    onAddProvider: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onOpenMovie: (CachedVodEntity) -> Unit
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
    var watchlistOnly by rememberSaveable(activePlaylist.id) { mutableStateOf(false) }
    var unwatchedOnly by rememberSaveable(activePlaylist.id) { mutableStateOf(false) }
    var sortOption by rememberSaveable { mutableStateOf(MovieSortOption.RECENT) }

    val filtered = remember(
        movies,
        selectedCategory,
        favoritesOnly,
        watchlistOnly,
        unwatchedOnly,
        favoriteKeys,
        watchlistKeys,
        watchedMovieKeys,
        sortOption
    ) {
        val base = movies.filter { m ->
            val catMatch = when {
                watchlistOnly -> favoriteCompositeKey(MediaContentType.MOVIE, m.streamId) in watchlistKeys
                favoritesOnly -> favoriteCompositeKey(MediaContentType.MOVIE, m.streamId) in favoriteKeys
                selectedCategory != null -> m.categoryName == selectedCategory
                else -> true
            }
            val watchedMatch = !unwatchedOnly || m.streamId !in watchedMovieKeys
            catMatch && watchedMatch
        }
        when (sortOption) {
            MovieSortOption.RECENT -> base.sortedByDescending { it.addedTimestamp }
            MovieSortOption.RATING -> base.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            MovieSortOption.ALPHA -> base.sortedBy { it.name.lowercase() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "סרטים (VOD)",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PlatinumText
                )
                Text(
                    text = "${heCount(filtered.size, "סרט אחד", "סרטים")} זמינים",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )
            }
            IconButton(
                onClick = onOpenCategoryManager,
                modifier = Modifier
                    .testTag("movies_category_manager_button")
                    .size(48.dp)
            ) {
                Icon(Icons.Filled.Tune, contentDescription = "ניהול קטגוריות", tint = SlateMutedText)
            }
        }

        // Smart Sort, Unwatched & Watchlist Pills Row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = hPad, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MovieSortOption.entries) { opt ->
                LuminaFilterPill(
                    label = opt.label,
                    selected = sortOption == opt,
                    onClick = { sortOption = opt },
                    testTag = "movies_sort_${opt.name.lowercase()}"
                )
            }
            item(key = "movies_filter_unwatched") {
                LuminaFilterPill(
                    label = "טרם נצפו",
                    selected = unwatchedOnly,
                    icon = Icons.Filled.VisibilityOff,
                    onClick = { unwatchedOnly = !unwatchedOnly },
                    testTag = "movies_filter_unwatched"
                )
            }
            item(key = "movies_filter_watchlist") {
                LuminaFilterPill(
                    label = "לצפייה מאוחר יותר",
                    selected = watchlistOnly,
                    icon = if (watchlistOnly) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    onClick = {
                        watchlistOnly = !watchlistOnly
                        if (watchlistOnly) {
                            favoritesOnly = false
                            pickedCategory = null
                        }
                    },
                    testTag = "movies_filter_watchlist"
                )
            }
        }

        CategoryChipRow(
            categories = categories,
            selectedCategory = selectedCategory,
            favoritesSelected = favoritesOnly,
            onSelectAll = { pickedCategory = null; favoritesOnly = false; watchlistOnly = false },
            onSelectFavorites = { favoritesOnly = true; pickedCategory = null; watchlistOnly = false },
            onSelectCategory = { cat -> pickedCategory = cat; favoritesOnly = false; watchlistOnly = false }
        )

        if (filtered.isEmpty()) {
            SimpleEmptyState(
                title = when {
                    watchlistOnly -> "רשימת הצפייה מאוחר יותר ריקה"
                    favoritesOnly -> "אין עדיין סרטים מועדפים"
                    unwatchedOnly -> "צפית בכל הסרטים בקטגוריה זו"
                    else -> "אין סרטים להצגה"
                },
                description = when {
                    watchlistOnly -> "פתח כל סרט ולחץ על סמל הסימנייה כדי לשמור אותו לצפייה מאוחר יותר."
                    favoritesOnly -> "פתח כל סרט ולחץ על סמל הלב כדי לשמור אותו למועדפים."
                    unwatchedOnly -> "בטל את המסנן \"טרם נצפו\" כדי לראות גם סרטים שכבר צפית בהם."
                    else -> "אם ספק ה-IPTV שלך כולל ספריית VOD, רענן את הקטלוג בהגדרות."
                }
            )
            return
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = posterGridMinSize(isTv)),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = hPad,
                end = hPad,
                top = 10.dp,
                bottom = if (isTv) 48.dp else 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(posterGridSpacing(isTv)),
            verticalArrangement = Arrangement.spacedBy(posterGridSpacing(isTv))
        ) {
            items(filtered, key = { it.uid }) { movie ->
                PosterCard(
                    title = movie.name,
                    subtitle = movie.categoryName,
                    posterUrl = movie.posterUrl,
                    rating = movie.rating,
                    isFavorite = favoriteCompositeKey(MediaContentType.MOVIE, movie.streamId) in favoriteKeys,
                    isWatched = movie.streamId in watchedMovieKeys,
                    onClick = { onOpenMovie(movie) }
                )
            }
        }
    }
}

@Composable
fun SeriesScreen(
    activePlaylist: PlaylistProfile?,
    seriesList: List<CachedSeriesEntity>,
    categories: List<String>,
    favoriteKeys: Set<String>,
    watchlistKeys: Set<String> = emptySet(),
    onAddProvider: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onOpenSeries: (CachedSeriesEntity) -> Unit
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
    var watchlistOnly by rememberSaveable(activePlaylist.id) { mutableStateOf(false) }
    var sortOption by rememberSaveable { mutableStateOf(SeriesSortOption.ALPHA) }

    val filtered = remember(seriesList, selectedCategory, favoritesOnly, watchlistOnly, favoriteKeys, watchlistKeys, sortOption) {
        val base = seriesList.filter { s ->
            when {
                watchlistOnly -> favoriteCompositeKey(MediaContentType.SERIES, s.seriesId) in watchlistKeys
                favoritesOnly -> favoriteCompositeKey(MediaContentType.SERIES, s.seriesId) in favoriteKeys
                selectedCategory != null -> s.categoryName == selectedCategory
                else -> true
            }
        }
        when (sortOption) {
            SeriesSortOption.ALPHA -> base.sortedBy { it.name.lowercase() }
            SeriesSortOption.RATING -> base.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            SeriesSortOption.NEWEST -> base.sortedByDescending { it.releaseDate }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "סדרות",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PlatinumText
                )
                Text(
                    text = "${heCount(filtered.size, "סדרה אחת", "סדרות")} זמינות",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )
            }
            IconButton(
                onClick = onOpenCategoryManager,
                modifier = Modifier
                    .testTag("series_category_manager_button")
                    .size(48.dp)
            ) {
                Icon(Icons.Filled.Tune, contentDescription = "ניהול קטגוריות", tint = SlateMutedText)
            }
        }

        // Smart Sort & Watchlist Pills Row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = hPad, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SeriesSortOption.entries) { opt ->
                LuminaFilterPill(
                    label = opt.label,
                    selected = sortOption == opt,
                    onClick = { sortOption = opt },
                    testTag = "series_sort_${opt.name.lowercase()}"
                )
            }
            item(key = "series_filter_watchlist") {
                LuminaFilterPill(
                    label = "לצפייה מאוחר יותר",
                    selected = watchlistOnly,
                    icon = if (watchlistOnly) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    onClick = {
                        watchlistOnly = !watchlistOnly
                        if (watchlistOnly) {
                            favoritesOnly = false
                            pickedCategory = null
                        }
                    },
                    testTag = "series_filter_watchlist"
                )
            }
        }

        CategoryChipRow(
            categories = categories,
            selectedCategory = selectedCategory,
            favoritesSelected = favoritesOnly,
            onSelectAll = { pickedCategory = null; favoritesOnly = false; watchlistOnly = false },
            onSelectFavorites = { favoritesOnly = true; pickedCategory = null; watchlistOnly = false },
            onSelectCategory = { cat -> pickedCategory = cat; favoritesOnly = false; watchlistOnly = false }
        )

        if (filtered.isEmpty()) {
            SimpleEmptyState(
                title = when {
                    watchlistOnly -> "אין סדרות ברשימת הצפייה מאוחר יותר"
                    favoritesOnly -> "אין עדיין סדרות מועדפות"
                    else -> "אין סדרות להצגה"
                },
                description = when {
                    watchlistOnly -> "פתח כל סדרה ולחץ על סמל הסימנייה כדי לשמור אותה לצפייה מאוחר יותר."
                    favoritesOnly -> "פתח כל סדרה ולחץ על סמל הלב כדי לשמור אותה למועדפים."
                    else -> "אם ספק ה-IPTV שלך כולל סדרות, רענן את הקטלוג בהגדרות."
                }
            )
            return
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = posterGridMinSize(isTv)),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = hPad,
                end = hPad,
                top = 10.dp,
                bottom = if (isTv) 48.dp else 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(posterGridSpacing(isTv)),
            verticalArrangement = Arrangement.spacedBy(posterGridSpacing(isTv))
        ) {
            items(filtered, key = { it.uid }) { show ->
                PosterCard(
                    title = show.name,
                    subtitle = show.categoryName,
                    posterUrl = show.posterUrl,
                    rating = show.rating,
                    isFavorite = favoriteCompositeKey(MediaContentType.SERIES, show.seriesId) in favoriteKeys,
                    onClick = { onOpenSeries(show) }
                )
            }
        }
    }
}

@Composable
fun DetailOverlayScreen(
    state: DetailOverlayState,
    watchHistory: List<WatchProgress>,
    favoriteKeys: Set<String>,
    watchlistKeys: Set<String> = emptySet(),
    watchedMovieKeys: Set<String> = emptySet(),
    watchedEpisodeKeys: Set<String> = emptySet(),
    onBack: () -> Unit,
    onPlayMovie: (CachedVodEntity, Long?) -> Unit,
    onPlayEpisode: (CachedSeriesEntity, SeriesEpisode, Map<Int, List<SeriesEpisode>>) -> Unit,
    onPlayEpisodeFromStart: (CachedSeriesEntity, SeriesEpisode, Map<Int, List<SeriesEpisode>>) -> Unit = onPlayEpisode,
    onToggleMovieFavorite: (CachedVodEntity) -> Unit,
    onToggleSeriesFavorite: (CachedSeriesEntity) -> Unit,
    onToggleMovieWatchlist: (CachedVodEntity) -> Unit = {},
    onToggleSeriesWatchlist: (CachedSeriesEntity) -> Unit = {},
    onToggleMovieWatched: (CachedVodEntity) -> Unit = {},
    onToggleEpisodeWatched: (CachedSeriesEntity, SeriesEpisode) -> Unit = { _, _ -> },
    onRetrySeries: (CachedSeriesEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    // TV: the remote waits on the page itself while it loads, then moves to its main button.
    val isTv = LocalIsTvMode.current
    val pageFocus = remember { FocusRequester() }
    val mainButtonFocus = remember { FocusRequester() }
    val isReady = state !is DetailOverlayState.Loading && state != DetailOverlayState.None
    LaunchedEffect(isTv, isReady) {
        if (!isTv) return@LaunchedEffect
        withFrameNanos { }
        val onButton = isReady && runCatching { mainButtonFocus.requestFocus(FocusDirection.Enter) }.getOrDefault(false)
        if (!onButton) runCatching { pageFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .then(if (isTv) Modifier.focusRequester(pageFocus).focusable() else Modifier)
    ) {
        when (state) {
            DetailOverlayState.None -> Unit
            is DetailOverlayState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "טוען פרטים עבור ${state.title}...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SlateMutedText
                    )
                }
            }
            is DetailOverlayState.Error -> {
                val series = state.series
                SimpleEmptyState(
                    title = if (series != null) "הסדרה לא נטענה" else "הפרטים לא נטענו",
                    description = state.message,
                    actionLabel = if (series != null) "נסה שוב" else "חזרה",
                    onAction = { if (series != null) onRetrySeries(series) else onBack() },
                    secondaryLabel = "חזרה".takeIf { series != null },
                    onSecondary = onBack,
                    actionModifier = Modifier.testTag("detail_error_button"),
                    modifier = Modifier.align(Alignment.Center).focusRequester(mainButtonFocus)
                )
            }
            is DetailOverlayState.Movie -> {
                MovieDetailContent(
                    vod = state.vod,
                    details = state.details,
                    savedProgress = watchHistory.firstOrNull {
                        it.playlistId == state.vod.playlistId &&
                            it.contentType == MediaContentType.MOVIE.name && it.itemKey == state.vod.streamId
                    },
                    isFav = favoriteCompositeKey(MediaContentType.MOVIE, state.vod.streamId) in favoriteKeys,
                    isInWatchlist = favoriteCompositeKey(MediaContentType.MOVIE, state.vod.streamId) in watchlistKeys,
                    isWatched = state.vod.streamId in watchedMovieKeys,
                    mainButtonFocus = mainButtonFocus,
                    onBack = onBack,
                    onPlay = { resumeMs -> onPlayMovie(state.vod, resumeMs) },
                    onToggleFav = { onToggleMovieFavorite(state.vod) },
                    onToggleWatchlist = { onToggleMovieWatchlist(state.vod) },
                    onToggleWatched = { onToggleMovieWatched(state.vod) }
                )
            }
            is DetailOverlayState.Series -> {
                SeriesDetailContent(
                    series = state.series,
                    details = state.details,
                    watchHistory = watchHistory,
                    watchedEpisodeKeys = watchedEpisodeKeys,
                    isFav = favoriteCompositeKey(MediaContentType.SERIES, state.series.seriesId) in favoriteKeys,
                    isInWatchlist = favoriteCompositeKey(MediaContentType.SERIES, state.series.seriesId) in watchlistKeys,
                    mainButtonFocus = mainButtonFocus,
                    onBack = onBack,
                    onPlayEpisode = { ep -> onPlayEpisode(state.series, ep, state.details.seasons) },
                    onPlayEpisodeFromStart = { ep -> onPlayEpisodeFromStart(state.series, ep, state.details.seasons) },
                    onToggleFav = { onToggleSeriesFavorite(state.series) },
                    onToggleWatchlist = { onToggleSeriesWatchlist(state.series) },
                    onToggleEpisodeWatched = { ep -> onToggleEpisodeWatched(state.series, ep) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailContent(
    vod: CachedVodEntity,
    details: VodDetails,
    savedProgress: WatchProgress?,
    isFav: Boolean,
    isInWatchlist: Boolean,
    isWatched: Boolean,
    mainButtonFocus: FocusRequester,
    onBack: () -> Unit,
    onPlay: (Long?) -> Unit,
    onToggleFav: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onToggleWatched: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 40.dp else 20.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp)
    ) {
        item {
            DetailHeroBackdrop(
                backdropUrl = details.backdropUrl,
                title = details.title,
                metaLine = listOfNotNull(
                    details.releaseDate.take(4).takeIf { it.isNotBlank() },
                    details.duration.takeIf { it.isNotBlank() },
                    details.genre.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                rating = details.rating,
                onBack = onBack
            )
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = hPad, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val resumeMs = ContinueWatching.resumePositionMs(savedProgress)
                    val hasResume = resumeMs > 15_000L
                    Box(
                        modifier = Modifier
                            .testTag("movie_detail_play_button")
                            .focusRequester(mainButtonFocus)
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                onClick = { onPlay(if (hasResume) resumeMs else 0L) }
                            )
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 24.dp, vertical = 13.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                            Text(
                                text = if (hasResume) "המשך צפייה" else "נגן סרט",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    if (hasResume) {
                        Box(
                            modifier = Modifier
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1.05f,
                                    unfocusedBorderColor = ObsidianGlassBorder,
                                    onClick = { onPlay(0L) }
                                )
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Text(
                                text = "מההתחלה",
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumText
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .testTag("movie_detail_fav_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = ObsidianGlassBorder,
                                onClick = onToggleFav
                            )
                            .background(ObsidianSurfaceElevated)
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "מועדפים",
                            tint = if (isFav) CinemaGold else PlatinumText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .testTag("movie_detail_watchlist_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = if (isInWatchlist) CinemaGold else ObsidianGlassBorder,
                                onClick = onToggleWatchlist
                            )
                            .background(
                                if (isInWatchlist) CinemaGold.copy(alpha = 0.16f) else ObsidianSurfaceElevated
                            )
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isInWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "לצפייה מאוחר יותר",
                                tint = if (isInWatchlist) CinemaGold else PlatinumText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isInWatchlist) "ברשימת הצפייה" else "לצפייה מאוחר יותר",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isInWatchlist) CinemaGold else PlatinumText
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .testTag("movie_detail_watched_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = ObsidianGlassBorder,
                                onClick = onToggleWatched
                            )
                            .background(
                                if (isWatched) ObsidianSurfaceHighest else ObsidianSurfaceElevated
                            )
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isWatched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isWatched) "נצפה" else "סמן כנצפה",
                                tint = PlatinumText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isWatched) "נצפה" else "סמן כנצפה",
                                style = MaterialTheme.typography.labelLarge,
                                color = PlatinumText
                            )
                        }
                    }
                }

                if (details.plot.isNotBlank()) {
                    ExpandablePlot(
                        text = details.plot,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PlatinumText.copy(alpha = 0.9f)
                    )
                }

                if (details.director.isNotBlank()) {
                    Text(
                        text = "בימוי: ${details.director}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (details.cast.isNotBlank()) {
                    Text(
                        text = "שחקנים: ${details.cast}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesDetailContent(
    series: CachedSeriesEntity,
    details: SeriesDetails,
    watchHistory: List<WatchProgress>,
    watchedEpisodeKeys: Set<String>,
    isFav: Boolean,
    isInWatchlist: Boolean,
    mainButtonFocus: FocusRequester,
    onBack: () -> Unit,
    onPlayEpisode: (SeriesEpisode) -> Unit,
    onPlayEpisodeFromStart: (SeriesEpisode) -> Unit,
    onToggleFav: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onToggleEpisodeWatched: (SeriesEpisode) -> Unit
) {
    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 40.dp else 20.dp
    val seasonNumbers = remember(details.seasons) { details.seasons.keys.toList() }
    val mainPick = remember(details.seasons, watchHistory, watchedEpisodeKeys) {
        SeriesResume.pick(series.playlistId, details.seasons, watchHistory, watchedEpisodeKeys)
    }
    // Chosen once, when the page opens: marking an episode as watched must not switch the list.
    var selectedSeason by remember(details.seriesId) {
        mutableStateOf(mainPick?.season ?: seasonNumbers.firstOrNull() ?: 1)
    }
    val episodes = details.seasons[selectedSeason].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "series_hero") {
            DetailHeroBackdrop(
                backdropUrl = details.backdropUrl,
                title = details.title,
                metaLine = listOfNotNull(
                    details.releaseDate.take(4).takeIf { it.isNotBlank() },
                    heCount(seasonNumbers.size, "עונה אחת", "עונות").takeIf { seasonNumbers.isNotEmpty() },
                    details.genre.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                rating = details.rating,
                onBack = onBack
            )
        }

        item(key = "series_actions") {
            Column(
                modifier = Modifier.padding(horizontal = hPad),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (mainPick != null) {
                        Box(
                            modifier = Modifier
                                .testTag("series_detail_play_button")
                                .focusRequester(mainButtonFocus)
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1.06f,
                                    onClick = {
                                        if (mainPick.kind == SeriesResume.Kind.REWATCH) onPlayEpisodeFromStart(mainPick.episode)
                                        else onPlayEpisode(mainPick.episode)
                                    }
                                )
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 24.dp, vertical = 13.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                                Text(
                                    text = mainPick.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = ObsidianGlassBorder,
                                onClick = onToggleFav
                            )
                            .background(ObsidianSurfaceElevated)
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "מועדפים",
                            tint = if (isFav) CinemaGold else PlatinumText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .testTag("series_detail_watchlist_button")
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.06f,
                                unfocusedBorderColor = if (isInWatchlist) CinemaGold else ObsidianGlassBorder,
                                onClick = onToggleWatchlist
                            )
                            .background(
                                if (isInWatchlist) CinemaGold.copy(alpha = 0.16f) else ObsidianSurfaceElevated
                            )
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isInWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "לצפייה מאוחר יותר",
                                tint = if (isInWatchlist) CinemaGold else PlatinumText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isInWatchlist) "ברשימת הצפייה" else "לצפייה מאוחר יותר",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isInWatchlist) CinemaGold else PlatinumText
                            )
                        }
                    }
                }

                if (details.plot.isNotBlank()) {
                    ExpandablePlot(
                        text = details.plot,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText
                    )
                }
            }
        }

        // Season Selector Tabs
        if (seasonNumbers.isNotEmpty()) {
            item(key = "season_tabs") {
                LazyRow(
                    state = rememberLazyListState((seasonNumbers.indexOf(selectedSeason) - 1).coerceAtLeast(0)),
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(seasonNumbers, key = { "season_$it" }) { seasonNum ->
                        LuminaFilterPill(
                            label = "עונה $seasonNum",
                            selected = seasonNum == selectedSeason,
                            onClick = { selectedSeason = seasonNum }
                        )
                    }
                }
            }
        }

        if (episodes.isEmpty()) {
            item {
                SimpleEmptyState(
                    title = "לא נמצאו פרקים זמינים",
                    description = "השרת לא החזיר פרקים עבור סדרה זו."
                )
            }
        } else {
            items(episodes, key = { "ep_${it.id}" }) { ep ->
                val epProgress = watchHistory.firstOrNull {
                    it.playlistId == series.playlistId &&
                        it.contentType == MediaContentType.EPISODE.name && it.itemKey == ep.id
                }
                val isEpWatched = ep.id in watchedEpisodeKeys
                EpisodeCardRow(
                    episode = ep,
                    progress = epProgress,
                    isWatched = isEpWatched,
                    onClick = { onPlayEpisode(ep) },
                    onToggleWatched = { onToggleEpisodeWatched(ep) },
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }
        }
    }
}

@Composable
private fun EpisodeCardRow(
    episode: SeriesEpisode,
    progress: WatchProgress?,
    isWatched: Boolean,
    onClick: () -> Unit,
    onToggleWatched: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .luminaInteractive(
                shape = RoundedCornerShape(14.dp),
                tvScale = 1.03f,
                unfocusedBorderColor = ObsidianGlassBorder,
                onClick = onClick
            )
            .background(ObsidianSurface)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (episode.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = episode.thumbnailUrl,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ObsidianCanvas.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "נגן פרק",
                    tint = PlatinumText,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (progress != null && progress.durationMs > 0L) {
                LuminaProgressBar(
                    progress = { progress.progressFraction },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = ObsidianSurface
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "פרק ${episode.episodeNum} • ${Bidi.isolate(episode.title)}",
                style = MaterialTheme.typography.titleSmall,
                color = PlatinumText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.duration.isNotBlank()) {
                Text(
                    text = episode.duration,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (episode.plot.isNotBlank()) {
                Text(
                    text = episode.plot,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onToggleWatched,
            modifier = Modifier
                .size(44.dp)
                .testTag("episode_watched_toggle_${episode.id}")
        ) {
            Icon(
                imageVector = if (isWatched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                contentDescription = if (isWatched) "נצפה — לחץ לביטול" else "סמן פרק כנצפה",
                tint = if (isWatched) PlatinumText else SlateMutedText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DetailHeroBackdrop(
    backdropUrl: String,
    title: String,
    metaLine: String,
    rating: String,
    onBack: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isTv) 320.dp else 280.dp)
    ) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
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
                        0.0f to ObsidianCanvas.copy(alpha = 0.35f),
                        0.5f to ObsidianCanvas.copy(alpha = 0.65f),
                        1.0f to ObsidianCanvas
                    )
                )
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .safeDrawingPadding()
                .padding(12.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(ObsidianSurface.copy(alpha = 0.72f))
                .border(1.dp, ObsidianGlassBorder, CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "חזרה",
                tint = PlatinumText
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = if (isTv) 40.dp else 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val ratingText = formatRating(rating)
            if (ratingText != null) {
                Surface(
                    color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = ratingText,
                            style = MaterialTheme.typography.labelMedium,
                            color = PlatinumText
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = PlatinumText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Smallest poster width in the Movies and Series grids. Smaller than before so more posters fit
 * in a row: about 5 on a TV (960dp wide with the side rail) and 3 on a typical phone (411dp).
 */
internal fun posterGridMinSize(isTv: Boolean): Dp = if (isTv) 108.dp else 100.dp

internal fun posterGridSpacing(isTv: Boolean): Dp = if (isTv) 12.dp else 10.dp


/**
 * Long provider plots (up to ~2000 characters) are cut to four lines with a focusable
 * "עוד" / "פחות" toggle, so the remote can still reach the episodes below.
 */
@Composable
private fun ExpandablePlot(text: String, style: TextStyle, color: Color) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow }
        )
        if (overflows || expanded) {
            Text(
                text = if (expanded) "פחות" else "עוד",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricSapphireBright,
                modifier = Modifier
                    .luminaInteractive(shape = RoundedCornerShape(10.dp), onClick = { expanded = !expanded })
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

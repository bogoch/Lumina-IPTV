package com.example.screenshots

import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil.Coil
import coil.ImageLoader
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.decode.DataSource
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.WatchProgress
import com.example.data.football.MatchStreamResolution
import com.example.data.football.MatchStatusState
import com.example.data.football.FootballFixture
import com.example.data.football.RankedStreamCandidate
import com.example.data.iptv.SeriesDetails
import com.example.data.iptv.SeriesEpisode
import com.example.data.iptv.SportsHubData
import com.example.data.iptv.SportsMatchItem
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.VodDetails
import com.example.data.iptv.XtreamAccountInfo
import com.example.data.local.AutoSyncInterval
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.data.local.DisplayModePreference
import com.example.data.local.HiddenChannel
import com.example.ui.LuminaBottomNavigationBar
import com.example.ui.LuminaSideNavigationRail
import com.example.ui.LuminaTab
import com.example.ui.PhoneTopBrandBar
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.ProvideTvFocusIndication
import com.example.ui.components.forChannel
import com.example.ui.player.LuminaPlayerScreen
import com.example.ui.player.MultiViewPlayerScreen
import com.example.ui.player.SleepTimerDialog
import com.example.ui.providers.DeleteProviderDialog
import com.example.ui.providers.HiddenChannelsDialog
import com.example.ui.screens.ChannelQuickActionsDialog
import com.example.ui.screens.DetailOverlayScreen
import com.example.ui.components.NotificationsOffDialog
import com.example.ui.providers.CatchupArchiveDialog
import com.example.ui.providers.CategoryManagerDialog
import com.example.ui.screens.FootballCenterDialog
import com.example.ui.screens.MatchStreamPickerDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsCategory
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LuminaTheme
import com.example.ui.theme.ObsidianCanvas
import com.example.viewmodel.CatchupDialogState
import com.example.viewmodel.DetailOverlayState
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.EpgSearchHit
import com.example.viewmodel.LiveGoalAlert
import com.example.viewmodel.PlaybackRequest
import com.example.viewmodel.ProviderSaveResult
import com.example.viewmodel.favoriteCompositeKey
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Renders the app's main screens with sample data (phone and TV sizes) for a design review.
 * Images are replaced by coloured placeholders so no network is needed.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AppScreensScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** A made-up channel logo in the usual shape: wide, with a see-through background. */
    private fun wideLogo(ctx: android.content.Context): android.graphics.drawable.Drawable {
        val b = android.graphics.Bitmap.createBitmap(400, 200, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(b)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFE5322D.toInt()
        canvas.drawRoundRect(0f, 20f, 160f, 180f, 36f, 36f, paint)
        paint.color = android.graphics.Color.WHITE
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.textSize = 140f
        canvas.drawText("5", 80f, 150f, paint)
        paint.textSize = 84f
        canvas.drawText("ספורט", 285f, 130f, paint)
        return android.graphics.drawable.BitmapDrawable(ctx.resources, b)
    }

    @Before
    fun fakeImages() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val palette = intArrayOf(
            0xFF3B2A5C.toInt(), 0xFF1F4E79.toInt(), 0xFF7A2E2E.toInt(), 0xFF2E6B4F.toInt(),
            0xFF8A5A1C.toInt(), 0xFF4A4A6A.toInt(), 0xFF6B2E5C.toInt(), 0xFF235A6B.toInt()
        )
        val loader = ImageLoader.Builder(ctx)
            .dispatcher(Dispatchers.Unconfined)
            .components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                        val key = chain.request.data.toString()
                        if (key == WIDE_LOGO) {
                            return SuccessResult(wideLogo(ctx), chain.request, DataSource.MEMORY)
                        }
                        val c = palette[abs(key.hashCode()) % palette.size]
                        val d = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(c, 0xFF111118.toInt())
                        ).apply { setSize(300, 450) }
                        return SuccessResult(d, chain.request, DataSource.MEMORY)
                    }
                })
            }
            .build()
        Coil.setImageLoader(loader)
    }

    private fun capture(name: String, focusTag: String? = null, beforeCapture: () -> Unit = {}, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        val tv = name.contains("_tv")
        // A remote on TV and a finger on the phone: buttons show their focus only for a remote.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(!tv)
        composeRule.setContent {
            LuminaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    // Same TV look as the app (focus highlight for Material controls, larger small text).
                    CompositionLocalProvider(LocalIsTvMode provides tv) { ProvideTvFocusIndication(tv) { content() } }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1200)
        if (focusTag != null) {
            // Shows the TV focus style on a real item, as when the remote is on it.
            composeRule.onNodeWithTag(focusTag, useUnmergedTree = true).requestFocus()
            composeRule.mainClock.advanceTimeBy(600)
        }
        beforeCapture()
        captureScreenRoboImage("build/screenshots/$name.png")
    }

    // ---------- sample data ----------
    private val now = System.currentTimeMillis()
    private val pl = PlaylistProfile(id = "p1", name = "הספק שלי", active = true, lastSyncedAtMs = now - 3_600_000)

    private val channelNames = listOf(
        "כאן 11" to "ישראלי", "קשת 12" to "ישראלי", "רשת 13" to "ישראלי", "i24 News" to "חדשות",
        "ספורט 1" to "ספורט", "ספורט 2" to "ספורט", "ספורט 5" to "ספורט", "ספורט 5 פלוס" to "ספורט",
        "ONE" to "ספורט", "הוט 3" to "ישראלי", "ערוץ הילדים" to "ילדים", "ניקלודיאון" to "ילדים",
        "BBC News" to "חדשות", "Sky Sports Main Event" to "ספורט", "Nat Geo" to "תיעודי", "Discovery" to "תיעודי"
    )
    private val channels = channelNames.mapIndexed { i, (n, c) ->
        CachedChannelEntity("c$i", "p1", "$i", i + 1, n, c, "http://logo/$i", "http://s/$i", "e$i", tvArchive = i % 3 == 0, tvArchiveDurationDays = 7)
    }
    private val showTitles = listOf(
        "חדשות הערב", "האח הגדול", "גב האומה", "World News", "שידור חי: מכבי תל אביב - הפועל באר שבע",
        "ליגת האלופות: ריאל מדריד - ליברפול", "הליגה האירופית: הפועל באר שבע - יובנטוס", "תקציר המחזור",
        "פרמייר ליג: ארסנל - צ'לסי", "סדרת דרמה", "בלי סודות", "ספוג בוב", "BBC World News", "Premier League Live",
        "חיות הבר של אפריקה", "Gold Rush"
    )
    private val epg: Map<String, List<CachedEpgEntity>> = channels.mapIndexed { i, ch ->
        val start = now - (10 + i * 4) * 60_000L
        // Half the channels keep their EPG under the stream id and half under the EPG id, as in real data.
        val key = if (i % 2 == 0) ch.streamId else ch.epgChannelId
        key to List(8) { k ->
            val s = start + k * 50 * 60_000L
            CachedEpgEntity(id = (i * 100 + k).toLong(), playlistId = "p1", channelEpgId = key,
                title = if (k == 0) showTitles[i] else showTitles[(i + k) % showTitles.size],
                description = "תיאור התוכנית לדוגמה", startTimeMs = s, endTimeMs = s + 50 * 60_000L)
        }
    }.toMap()
    private val findNowNext: (String) -> EpgNowNext = { id ->
        val list = epg[id].orEmpty()
        val cur = list.firstOrNull { it.startTimeMs <= now && it.endTimeMs > now }
        EpgNowNext(cur, list.firstOrNull { it.startTimeMs >= (cur?.endTimeMs ?: now) })
    }
    private val movieNames = listOf("אופנהיימר", "דיון: חלק שני", "האיש מאחורי הכסא", "Inside Out 2", "גלדיאטור 2",
        "מבצע סבתא", "Top Gun: Maverick", "הסנדק", "אוואטר", "פסטיבל", "ג'וקר", "Interstellar")
    private val movies = movieNames.mapIndexed { i, n ->
        CachedVodEntity("m$i", "p1", "$i", n, if (i % 2 == 0) "סרטים חדשים" else "סרטים ישראליים",
            "http://poster/m$i", "http://s/m$i", "mp4", "${6 + i % 4}.${i % 10}", now - i * 86_400_000L)
    }
    private val seriesNames = listOf("פאודה", "שטיסל", "האח הגדול", "The Bear", "Severance", "טהרן", "Shogun", "בית הנייר")
    private val series = seriesNames.mapIndexed { i, n ->
        CachedSeriesEntity("s$i", "p1", "$i", n, if (i % 2 == 0) "סדרות ישראליות" else "סדרות זרות",
            "http://poster/s$i", "http://bd/s$i", "תקציר לדוגמה", "דרמה", "8.${i}", "2024", "")
    }
    private val favKeys = setOf(0, 1, 4, 6).map { favoriteCompositeKey(MediaContentType.LIVE, "$it") }.toSet()
    private val history = listOf(
        WatchProgress(id = "w1", playlistId = "p1", itemKey = "0", contentType = "MOVIE", title = "אופנהיימר",
            posterUrl = "http://poster/m0", positionMs = 3_200_000, durationMs = 10_800_000),
        WatchProgress(id = "w2", playlistId = "p1", itemKey = "s0e3", contentType = "EPISODE", title = "פאודה",
            subtitle = "עונה 4 פרק 3", posterUrl = "http://poster/s0", positionMs = 1_200_000, durationMs = 2_700_000, seriesId = "0", seasonNumber = 4, episodeNumber = 3),
        WatchProgress(id = "w3", playlistId = "p1", itemKey = "4", contentType = "LIVE", title = "ספורט 1", posterUrl = "http://logo/4"),
        WatchProgress(id = "w4", playlistId = "p1", itemKey = "s1e5", contentType = "EPISODE", title = "שטיסל",
            subtitle = "עונה 1 פרק 5", posterUrl = "http://poster/s1", positionMs = 2_600_000, durationMs = 2_800_000, seriesId = "1",
            updatedAt = com.google.firebase.Timestamp.now())
    )
    private val sportsHub by lazy {
        fun item(i: Int, live: Boolean) = SportsMatchItem(channels[i], epg.getValue(if (i % 2 == 0) channels[i].streamId else channels[i].epgChannelId)[if (live) 0 else 1], live, true, "r$i")
        SportsHubData(
            liveMatches = listOf(item(4, true), item(5, true), item(6, true)),
            upcomingMatches = listOf(item(8, false), item(13, false)),
            sportsChannels = channels.filter { it.categoryName == "ספורט" }
        )
    }

    // ---------- app shell ----------
    @Composable
    private fun Shell(isTv: Boolean, tab: LuminaTab, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalIsTvMode provides isTv) {
            Scaffold(
                containerColor = ObsidianCanvas,
                bottomBar = { if (!isTv) LuminaBottomNavigationBar(currentTab = tab, onSelectTab = {}) }
            ) { pad ->
                Row(Modifier.fillMaxSize().background(ObsidianCanvas).then(Modifier.fillMaxSize())) {
                    if (isTv) LuminaSideNavigationRail(currentTab = tab, isTvMode = true, onSelectTab = {})
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        if (!isTv && tab != LuminaTab.SEARCH && tab != LuminaTab.SETTINGS) {
                            PhoneTopBrandBar("הספק שלי", 2, {}, {}, {})
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                    }
                }
            }
        }
    }

    @Composable private fun Home(recordings: List<com.example.data.cloud.RemoteCommands.Recording> = emptyList()) = HomeScreen(
        activePlaylist = pl, syncProgress = SyncProgress(), channels = channels, vodMovies = movies,
        seriesList = series, favoriteKeys = favKeys, watchHistory = history, epgMap = epg, findNowNext = findNowNext,
        onAddProvider = {}, onPlayChannel = {}, onOpenMovie = {}, onOpenSeries = {}, onResumeProgress = {},
        onToggleFavorite = { _, _, _, _, _, _ -> }, onNavigateToLive = {}, onNavigateToMovies = {}, onNavigateToSeries = {},
        sportsHub = sportsHub, footballFixtures = SampleFootball.fixtures, scheduledRemindersCount = 2,
        recordings = recordings
    )

    /** Home with one recording of each kind, scrolled to them. */
    private fun homeRecordings(name: String, isTv: Boolean) = capture(name, beforeCapture = {
        // By key: performScrollToNode waits for ever while the test's clock is stopped.
        val list = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        val index = list.fetchSemanticsNode().config[SemanticsProperties.IndexForKey]("home_recordings")
        list.performSemanticsAction(SemanticsActions.ScrollToIndex) { it(index) }
        composeRule.mainClock.advanceTimeBy(600)
    }) {
        val hour = 3_600_000L
        Shell(isTv, LuminaTab.HOME) {
            Home(listOf(-3 * hour to -hour, -hour to hour, 26 * hour to 27 * hour, 74 * hour to 75 * hour).mapIndexed { i, (from, to) ->
                com.example.data.cloud.RemoteCommands.Recording("$i", now + from, now + to, showTitles[i], channelNames[i].first)
            })
        }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun home_recordings_phone() = homeRecordings("home_recordings_phone", false)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun home_recordings_tv() = homeRecordings("home_recordings_tv", true)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun home_next_episode_tv() = capture("home_next_episode_tv", focusTag = "continue_next_s1e5") {
        Shell(true, LuminaTab.HOME) { Home() }
    }

    @Composable private fun Live(grid: Boolean) = LiveTvScreen(
        activePlaylist = pl, channels = channels, categories = channelNames.map { it.second }.distinct(),
        favoriteKeys = favKeys, epgMap = epg, isGridModePref = grid, findNowNext = findNowNext, onAddProvider = {},
        onRefreshEpg = {}, onToggleGridMode = {}, onOpenMultiView = {}, onOpenCategoryManager = {},
        onPlayChannel = { _, _ -> }, onPlayCatchup = { _, _ -> }, onOpenArchive = {}, onToggleFavorite = {},
        sportsHub = sportsHub, scheduledRemindersCount = 2
    )

    @Composable private fun Movies() = MoviesScreen(pl, movies, movies.map { it.categoryName }.distinct(), emptySet(),
        onAddProvider = {}, onOpenCategoryManager = {}, onOpenMovie = {})

    @Composable private fun Series() = SeriesScreen(pl, series, series.map { it.categoryName }.distinct(), emptySet(),
        onAddProvider = {}, onOpenCategoryManager = {}, onOpenSeries = {})

    @Composable private fun EmptySearch() = SearchScreen(
        query = "", channelResults = emptyList(), vodResults = emptyList(), seriesResults = emptyList(), favoriteKeys = emptySet(),
        findNowNext = findNowNext, onQueryChange = {}, onPlayChannel = {}, onToggleChannelFavorite = {}, onOpenMovie = {}, onOpenSeries = {},
        recentSearches = listOf("ספורט 5", "The Bear", "כאן 11 HD", "מכבי תל אביב", "HBO", "Real Madrid - ברצלונה")
    )

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun search_recent_tv() = capture("search_recent_tv", focusTag = "recent_search_The Bear") { Shell(true, LuminaTab.SEARCH) { EmptySearch() } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun search_recent_phone() = capture("search_recent_phone") { Shell(false, LuminaTab.SEARCH) { EmptySearch() } }

    @Composable private fun Search() = SearchScreen(
        query = "ספורט", channelResults = channels.filter { it.categoryName == "ספורט" },
        epgResults = listOf(4, 5, 6).map { EpgSearchHit(channels[it], epg.getValue(if (it % 2 == 0) "$it" else "e$it")[0], true) },
        vodResults = movies.take(3), seriesResults = series.take(2), favoriteKeys = favKeys, findNowNext = findNowNext,
        onQueryChange = {}, onPlayChannel = {}, onToggleChannelFavorite = {}, onOpenMovie = {}, onOpenSeries = {}
    )

    @Composable private fun Settings(isTv: Boolean, category: SettingsCategory = SettingsCategory.PROVIDERS) = SettingsScreen(
        userEmail = "user@example.com", userDisplayName = "יונתן", playlists = listOf(pl), activePlaylist = pl,
        accountInfo = XtreamAccountInfo("Active", "01/06/2027", "1", "2", "Asia/Jerusalem"), syncProgress = SyncProgress(),
        displayModePref = DisplayModePreference.AUTO, isHardwareTv = isTv, cleanChannelNames = true,
        autoSyncInterval = AutoSyncInterval.DAILY, autoSyncWifiOnly = true, lastLocalSyncMs = now - 3_600_000,
        pinnedCategoriesCount = 3, hiddenCategoriesCount = 12, hiddenChannelsCount = 5, channelCount = 4210, vodCount = 18342, seriesCount = 2210,
        onAddProvider = {}, onEditProvider = {}, onSelectProvider = {}, onDeleteProvider = {}, onSyncNow = {},
        onRefreshEpg = {}, onChangeDisplayMode = {}, onToggleCleanChannelNames = {}, onChangeAutoSyncInterval = {},
        onToggleAutoSyncWifiOnly = {}, onOpenCategoryManager = {}, onSignOut = {}, initialCategory = category
    )

    @Composable private fun Football(
        isTv: Boolean, notice: String? = null, pickedTab: Int? = null,
        followedTeams: Set<String> = setOf("Juventus"), upcoming: List<FootballFixture> = emptyList()
    ) = CompositionLocalProvider(LocalIsTvMode provides isTv) {
        FootballCenterDialog(
            sportsHub = sportsHub, fixtures = SampleFootball.fixtures, fixturesLoading = false, dayOffset = 0,
            followedLeagues = setOf("uefa.europa"), followedTeams = followedTeams, antiSpoilerMode = false,
            preferIsraeliStreams = true, scheduledReminderKeys = emptySet(), onSelectDayOffset = {}, onRefreshFixtures = {},
            onToggleLeague = {}, onToggleTeam = {}, onSetAntiSpoilerMode = {}, onSetPreferIsraeliStreams = {},
            onWatchFixture = {}, onToggleFixtureReminder = {}, onPlayChannel = { _, _ -> }, onOpenSportsMultiView = {},
            onDismiss = {}, fixtureBroadcasters = mapOf("1" to "ספורט 5", "2" to "ספורט 1"), notice = notice, pickedTab = pickedTab, loadUpcoming = { com.example.data.football.UpcomingDays(upcoming) }
        )
    }

    private fun nextMatches() = listOf("Arsenal" to "Chelsea", "Liverpool" to "Everton").mapIndexed { i, (home, away) ->
        SampleFootball.main.copy(
            eventId = "n$i", homeTeam = home, awayTeam = away, statusState = MatchStatusState.PRE,
            statusDetail = "", homeScore = "", awayScore = "", kickoffMs = now + (i * 3 + 1) * 86_400_000L
        )
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_next_matches_tv() = capture("football_next_matches_tv") {
        Football(true, pickedTab = 1, followedTeams = setOf("arsenal", "liverpool"), upcoming = nextMatches())
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun football_next_matches_phone() = capture("football_next_matches_phone") {
        Football(false, pickedTab = 1, followedTeams = setOf("arsenal", "liverpool"), upcoming = nextMatches())
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun football_next_none_phone() = capture("football_next_none_phone") {
        Football(false, pickedTab = 1, followedTeams = setOf("liverpool"))
    }

    @Composable private fun MovieDetail() = DetailOverlayScreen(
        state = DetailOverlayState.Movie(movies[0], VodDetails("0", "אופנהיימר",
            "סיפורו של ג'יי רוברט אופנהיימר, המדען שהוביל את פרויקט מנהטן ופיתוח פצצת האטום הראשונה.",
            "קיליאן מרפי, אמילי בלאנט, מאט דיימון", "כריסטופר נולאן", "דרמה, היסטוריה", "2023", "180 דק'", "8.3",
            "http://poster/m0", "http://bd/m0", "http://s/m0")),
        watchHistory = history, favoriteKeys = emptySet(), onBack = {}, onPlayMovie = { _, _ -> },
        onPlayEpisode = { _, _, _ -> }, onToggleMovieFavorite = {}, onToggleSeriesFavorite = {}
    )

    @Composable private fun SeriesFailed() = DetailOverlayScreen(
        state = DetailOverlayState.Error(com.example.data.iptv.SyncErrorText.seriesDetails(java.io.InterruptedIOException()), series[0]),
        watchHistory = emptyList(), favoriteKeys = emptySet(), onBack = {}, onPlayMovie = { _, _ -> },
        onPlayEpisode = { _, _, _ -> }, onToggleMovieFavorite = {}, onToggleSeriesFavorite = {}
    )

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun series_failed_phone() = capture("series_failed_phone") { SeriesFailed() }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun series_failed_tv() = capture("series_failed_tv", focusTag = "detail_error_button") {
        // The test's window starts in touch mode, where a Material button doesn't take the focus.
        val input = androidx.compose.ui.platform.LocalInputModeManager.current
        androidx.compose.runtime.LaunchedEffect(Unit) { input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        SeriesFailed()
    }

    @Composable private fun SeriesDetail(isTv: Boolean) = CompositionLocalProvider(LocalIsTvMode provides isTv) {
        val seasons = (1..4).associateWith { season ->
            (1..6).map { e ->
                SeriesEpisode("s${season}e$e", e, season, "שם הפרק", "תקציר קצר של הפרק.", "45:00", "http://ep/$season/$e", "mp4", "http://s/$season/$e")
            }
        }
        DetailOverlayScreen(
            state = DetailOverlayState.Series(series[0], SeriesDetails("0", "פאודה",
                "יחידת מסתערבים יוצאת למרדף אחרי מבוקש שחזר לפעילות.", "ליאור רז", "אסף ברנשטיין", "דרמה, מתח", "2015",
                "8.2", "http://poster/s0", "http://bd/s0", seasons)),
            watchHistory = history.map { if (it.itemKey == "s0e3") it.copy(itemKey = "s3e4") else it },
            favoriteKeys = emptySet(), onBack = {}, onPlayMovie = { _, _ -> },
            onPlayEpisode = { _, _, _ -> }, onToggleMovieFavorite = {}, onToggleSeriesFavorite = {}
        )
    }

    @Composable private fun Player(
        isTv: Boolean,
        zapTo: CachedChannelEntity? = null,
        findNowNext: (String) -> EpgNowNext = this.findNowNext,
        goal: LiveGoalAlert? = null,
        previous: CachedChannelEntity? = null
    ) = CompositionLocalProvider(LocalIsTvMode provides isTv) {
        val ch = channels[6]
        LuminaPlayerScreen(
            request = PlaybackRequest("p1", ch.streamId, MediaContentType.LIVE, ch.name, ch.categoryName, ch.logoUrl, "", epgChannelId = ch.epgChannelId),
            contextChannels = channels, allLiveChannels = channels, favoriteKeys = favKeys,
            aspectRatioMode = com.example.data.local.AspectRatioMode.values().first(), isFavorite = true,
            findNowNext = findNowNext, onChangeAspectRatio = {},
            onToggleFavorite = {}, onSelectChannel = { _, _ -> }, onZapChannel = {}, zapPreview = zapTo, onPlayNextEpisode = {},
            onOpenMultiView = {}, liveFixtures = SampleFootball.fixtures, activeMatchFixture = SampleFootball.main,
            activeGoalAlert = goal,
            previousChannel = previous,
            onSaveProgress = { _, _, _ -> }, onClose = {}
        )
    }

    /** The controls have faded out and the next programme of the guide starts. */
    private fun programmeStarted(name: String, isTv: Boolean) {
        val programmes = epg.getValue(channels[6].streamId)
        var guide by mutableStateOf(EpgNowNext(programmes[0], programmes[1]))
        capture(name, beforeCapture = {
            composeRule.mainClock.advanceTimeBy(5_000)
            guide = EpgNowNext(programmes[1].copy(startTimeMs = System.currentTimeMillis() - 1_000), programmes[2])
            composeRule.mainClock.advanceTimeBy(600)
        }) { val shown = guide; Player(isTv, findNowNext = { shown }) }
    }

    /** The controls have faded out and a goal is scored in another match. */
    private fun goalBanner(name: String, isTv: Boolean) {
        var goal by mutableStateOf<LiveGoalAlert?>(null)
        capture(name, beforeCapture = {
            composeRule.mainClock.advanceTimeBy(5_000)
            goal = LiveGoalAlert(SampleFootball.fixtures[1], "C Palace", "1 - 2")
            composeRule.mainClock.advanceTimeBy(1_600)
        }) { Player(isTv, goal = goal) }
    }

    @Composable private fun SleepTimer(isTv: Boolean) = CompositionLocalProvider(LocalIsTvMode provides isTv) {
        val stopAt = now + 55 * 60_000L
        SleepTimerDialog(remainingSeconds = 55 * 60, onSelectMinutes = {}, onDismiss = {},
            programmeStopAtMs = stopAt, chosenStopAtMs = stopAt)
    }

    @Composable private fun Guide(isTv: Boolean) = com.example.ui.screens.EpgGridView(
        channels = channels, epgMap = epg, onPlayChannel = {}, onPlayCatchup = { _, _ -> }, onOpenArchive = {},
        horizontalPadding = if (isTv) 24.dp else 16.dp, isTv = isTv
    )

    /** Adding a provider: waiting for the answer ([failed] false), or the login couldn't be checked. */
    private fun providerDialog(name: String, failed: Boolean) = capture(name, beforeCapture = {
        composeRule.onNodeWithTag("save_provider_button").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(300)
        // Not performScrollTo: it waits for ever while the test's clock is stopped.
        composeRule.onNode(hasTestTag("provider_dialog_content")).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 5_000f) }
        composeRule.mainClock.advanceTimeBy(1_000)
    }) {
        CompositionLocalProvider(LocalIsTvMode provides name.contains("_tv")) {
            com.example.ui.providers.ProviderSetupDialog(
                initialProfile = PlaylistProfile(name = "סלון", serverUrl = "http://line.test", username = "user", password = "pass"),
                onDismiss = {},
                onSubmit = { _, _, _, _, _, _, _, _, _, onResult ->
                    if (failed) onResult(ProviderSaveResult.NotSaved("אין חיבור לשרת הזה. בדוק את כתובת השרת ואת האינטרנט.", true))
                    null
                }
            )
        }
    }

    @Composable private fun ChannelMenu(isTv: Boolean) = Shell(isTv, LuminaTab.LIVE) {
        Live(grid = false)
        ChannelQuickActionsDialog(
            channel = channels[6], nowNext = findNowNext.forChannel(channels[6]), isFavorite = true, canMultiView = true,
            onWatchLive = {}, onToggleFavorite = {}, onOpenSchedule = {}, onOpenArchive = {}, onOpenMultiView = {},
            onHide = {}, onDismiss = {}
        )
    }

    @Composable private fun HiddenChannels(isTv: Boolean, count: Int = 5) = Shell(isTv, LuminaTab.SETTINGS) {
        HiddenChannelsDialog(channels.take(count).map { HiddenChannel(it.streamId, it.name) }, {}, {}, {})
    }

    // ---------- TV (960x540dp) ----------
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun provider_unverified_tv() = providerDialog("provider_unverified_tv", failed = true)

    @Test @Config(qualifiers = "w392dp-h850dp-port-xhdpi")
    fun provider_unverified_phone() = providerDialog("provider_unverified_phone", failed = true)

    @Test @Config(qualifiers = "w392dp-h850dp-port-xhdpi")
    fun provider_saving_phone() = providerDialog("provider_saving_phone", failed = false)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun guide_tv() = capture("guide_tv") { Shell(true, LuminaTab.LIVE) { Guide(true) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_goal_tv() = goalBanner("player_goal_tv", isTv = true)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun channel_menu_tv() = capture("channel_menu_tv", focusTag = "quick_action_hide") { ChannelMenu(true) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun channel_menu_phone() = capture("channel_menu_phone") { ChannelMenu(false) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun hidden_channels_tv() = capture("hidden_channels_tv", focusTag = "hidden_channel_1") { HiddenChannels(true) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun hidden_channels_phone() = capture("hidden_channels_phone") { HiddenChannels(false) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun delete_provider_phone() = capture("delete_provider_phone") {
        Shell(false, LuminaTab.SETTINGS) { Settings(false); DeleteProviderDialog("הספק שלי", {}, {}) }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun delete_provider_tv() = capture("delete_provider_tv", focusTag = "delete_provider_cancel") {
        Shell(true, LuminaTab.SETTINGS) { Settings(true); DeleteProviderDialog("Best IPTV", {}, {}) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun sign_out_phone() = capture("sign_out_phone") {
        Shell(false, LuminaTab.SETTINGS) { Settings(false); com.example.ui.components.SignOutDialog({}, {}) }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun sign_out_tv() = capture("sign_out_tv", focusTag = "sign_out_cancel") {
        Shell(true, LuminaTab.SETTINGS) { Settings(true, SettingsCategory.ACCOUNT); com.example.ui.components.SignOutDialog({}, {}) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun hidden_channels_empty_phone() = capture("hidden_channels_empty_phone") { HiddenChannels(false, count = 0) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun home_tv() = capture("home_tv") { Shell(true, LuminaTab.HOME) { Home() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun live_list_tv() = capture("live_list_tv") { Shell(true, LuminaTab.LIVE) { Live(grid = false) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun live_grid_tv() = capture("live_grid_tv") { Shell(true, LuminaTab.LIVE) { Live(grid = true) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun live_grid_tv_focused() = capture("live_grid_tv_focused", focusTag = "grid_card_0") {
        Shell(true, LuminaTab.LIVE) { Live(grid = true) }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun movies_tv() = capture("movies_tv") { Shell(true, LuminaTab.MOVIES) { Movies() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun series_tv() = capture("series_tv") { Shell(true, LuminaTab.SERIES) { Series() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun movie_detail_tv() = capture("movie_detail_tv") { CompositionLocalProvider(LocalIsTvMode provides true) { MovieDetail() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun series_detail_tv() = capture("series_detail_tv") { SeriesDetail(true) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun search_tv() = capture("search_tv") { Shell(true, LuminaTab.SEARCH) { Search() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun settings_tv() = capture("settings_tv") { Shell(true, LuminaTab.SETTINGS) { Settings(true) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun settings_catalog_tv() = capture("settings_catalog_tv") { Shell(true, LuminaTab.SETTINGS) { Settings(true, SettingsCategory.CATALOG) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun settings_player_tv() = capture("settings_player_tv") { Shell(true, LuminaTab.SETTINGS) { Settings(true, SettingsCategory.PLAYER) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun settings_general_tv() = capture("settings_general_tv") { Shell(true, LuminaTab.SETTINGS) { Settings(true, SettingsCategory.GENERAL) } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_tv() = capture("football_tv") { Football(true) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_all_matches_tv() = capture("football_all_matches_tv") { Football(true, pickedTab = 0) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_channel_picker_tv() = capture("football_channel_picker_tv") {
        MatchStreamPickerDialog(
            MatchStreamResolution(SampleFootball.main, null, listOf(6, 7, 4).mapIndexed { i, c ->
                RankedStreamCandidate(channels[c], 100 - i, if (i == 0) "מופיע בלוח השידורים" else "ערוץ ספורט", "FHD", true, i == 0, pickedLastTime = i == 0)
            }), {}, {}
        )
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun category_manager_tv() = capture("category_manager_tv") {
        CategoryManagerDialog(channelNames.map { it.second }.distinct(), listOf("ספורט"), emptySet(), {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun catchup_archive_tv() = capture("catchup_archive_tv") {
        CatchupArchiveDialog(CatchupDialogState.Ready(channels[0], epg.getValue("0")), { _, _ -> }, { _, _ -> }, {})
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun notifications_off_tv() = capture("notifications_off_tv") { NotificationsOffDialog({}, {}) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun notifications_off_phone() = capture("notifications_off_phone") { NotificationsOffDialog({}, {}) }

    private val noChannelNotice = "לא נמצא ערוץ שמשדר את \u2068Arsenal - Chelsea\u2069. אפשר לחפש את המשחק ברשימה כאן."

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_notice_tv() = capture("football_notice_tv") { Football(true, noChannelNotice) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun football_notice_phone() = capture("football_notice_phone") { Football(false, noChannelNotice) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun football_tv_focused() = capture("football_tv_focused", focusTag = "fixture_watch_2") { Football(true, pickedTab = 0) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun settings_catalog_tv_focused() = capture("settings_catalog_tv_focused", focusTag = "settings_category_catalog") {
        Shell(true, LuminaTab.SETTINGS) { Settings(true, SettingsCategory.CATALOG) }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun home_tv_rail_focused() = capture("home_tv_rail_focused", focusTag = LuminaTab.LIVE.tag) { Shell(true, LuminaTab.HOME) { Home() } }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_tv() = capture("player_tv") { Player(true) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_hold_ok_hint_tv() = capture("player_hold_ok_hint_tv", beforeCapture = {
        // The counter is read off the main thread.
        repeat(40) { Thread.sleep(10); composeRule.mainClock.advanceTimeBy(20) }
    }) { Player(true, previous = channels[0]) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_zap_tv() = capture("player_zap_tv") { Player(true, zapTo = channels[5]) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_zap_no_guide_tv() = capture("player_zap_no_guide_tv") {
        Player(true, zapTo = channels[5].copy(streamId = "none", epgChannelId = ""))
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun multiview_tv() = capture("multiview_tv") {
        CompositionLocalProvider(LocalIsTvMode provides true) {
            MultiViewPlayerScreen(channels = channels.subList(4, 8), allChannels = channels, onReplaceChannel = { _, _ -> },
                onPromoteToFullscreen = {}, onClose = {})
        }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_no_guide_tv() = capture("player_no_guide_tv") { Player(true, findNowNext = { EpgNowNext(null, null) }) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_programme_started_tv() = programmeStarted("player_programme_started_tv", isTv = true)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun player_sleep_timer_tv() = capture("player_sleep_timer_tv") { SleepTimer(true) }

    // ---------- "מה פספסתי?" ----------
    private fun recap(ending: com.example.viewmodel.RecapEnding, measured: Boolean = false): com.example.viewmodel.RecapPlayback {
        val kickoff = 1_766_150_000_000L
        val moments = listOf("4" to 4, "31" to 30, "34" to 33, "57" to 77).map { (m, at) ->
            com.example.data.football.RecapMoment(m, kickoff + at * 60_000L)
        }
        val until = kickoff + 84 * 60_000L
        return com.example.viewmodel.RecapPlayback(
            id = 1L, timelineEndMs = until, fixture = SampleFootball.main, channel = channels[1], playlistId = "p1", serverTimeZone = null, moments = moments,
            untilMs = until, kickoffAtMs = kickoff,
            clips = com.example.data.football.MatchRecap.clips(moments, until, until, null), ending = ending, measured = measured
        )
    }

    @Composable private fun RecapControls(isTv: Boolean, isLoading: Boolean = false) {
        val recap = recap(com.example.viewmodel.RecapEnding.Live)
        CompositionLocalProvider(LocalIsTvMode provides isTv) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF1D5A33))) {
                com.example.ui.player.RecapOverlay(recap, recap.clips[2], isLoading, onNext = {}, onMark = {}, onNotSeen = {}, onSkipAll = {})
            }
        }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun recap_tv() = capture("recap_tv") { RecapControls(true) }

    /** After a few seconds only the minute stays on the picture: the arrows then seek, OK brings the controls back. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    @kotlin.OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    fun recap_watching_tv() {
        val seeks = mutableListOf<Long>()
        var pauses = 0
        val recap = recap(com.example.viewmodel.RecapEnding.Live)
        capture("recap_watching_tv", beforeCapture = {
            composeRule.mainClock.advanceTimeBy(6000)
        }) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF1D5A33))) {
                com.example.ui.player.RecapOverlay(
                    recap, recap.clips[2], false, onNext = {}, onMark = {}, onNotSeen = {}, onSkipAll = {},
                    onTogglePause = { pauses++ }, onSeek = { seeks += it }
                )
            }
        }
        fun press(key: androidx.compose.ui.input.key.Key) {
            composeRule.onNodeWithTag("recap_pause").performKeyInput { pressKey(key) }
            composeRule.mainClock.advanceTimeBy(300)
        }
        press(androidx.compose.ui.input.key.Key.DirectionLeft)
        press(androidx.compose.ui.input.key.Key.DirectionRight)
        org.junit.Assert.assertEquals(listOf(-10_000L, 10_000L), seeks)
        press(androidx.compose.ui.input.key.Key.DirectionCenter)
        org.junit.Assert.assertEquals("only shows the controls", 0, pauses)
        press(androidx.compose.ui.input.key.Key.DirectionCenter)
        org.junit.Assert.assertEquals(1, pauses)
    }

    /** The remote's arrows go where the buttons are: right is onward, left is back, also in Hebrew. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    @kotlin.OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    fun recap_arrows_tv() {
        val pressed = mutableListOf<String>()
        fun press(key: androidx.compose.ui.input.key.Key) {
            composeRule.onNodeWithTag("recap_root").performKeyInput { pressKey(key) }
            composeRule.mainClock.advanceTimeBy(200)
        }
        // Each arrow, then OK: the button that answers is the one the remote is on.
        fun go(key: androidx.compose.ui.input.key.Key, to: String) {
            press(key)
            press(androidx.compose.ui.input.key.Key.DirectionCenter)
            org.junit.Assert.assertEquals(to, pressed.last())
        }
        val right = androidx.compose.ui.input.key.Key.DirectionRight
        val left = androidx.compose.ui.input.key.Key.DirectionLeft
        val recap = recap(com.example.viewmodel.RecapEnding.Live)
        capture("recap_arrows_tv", beforeCapture = {
            press(androidx.compose.ui.input.key.Key.DirectionCenter)
            org.junit.Assert.assertEquals(listOf("pause"), pressed)
            go(right, "+10"); go(right, "next")
            go(left, "+10"); go(left, "pause"); go(left, "-10"); go(left, "previous")
            go(right, "-10"); go(right, "pause")
            go(androidx.compose.ui.input.key.Key.DirectionDown, "notSeen")
            go(right, "mark"); go(left, "notSeen"); go(left, "skip"); go(right, "notSeen")
            go(androidx.compose.ui.input.key.Key.DirectionUp, "pause")
        }) {
            com.example.ui.player.RecapOverlay(
                recap, recap.clips[2], false,
                onNext = { pressed += "next" }, onPrevious = { pressed += "previous" },
                onSeek = { pressed += if (it < 0) "-10" else "+10" }, onTogglePause = { pressed += "pause" },
                onMark = { pressed += "mark" }, onNotSeen = { pressed += "notSeen" }, onSkipAll = { pressed += "skip" }
            )
        }
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun recap_loading_tv() = capture("recap_loading_tv") { RecapControls(true, isLoading = true) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun recap_phone() = capture("recap_phone") { RecapControls(false) }

    /** Every control stays whole on the narrowest phones, with enlarged text too. */
    @Test @Config(qualifiers = "w320dp-h640dp-port-xxhdpi", fontScale = 1.3f)
    fun recap_phone_narrow() {
        capture("recap_phone_narrow") { RecapControls(false) }
        val root = composeRule.onNodeWithTag("recap_root").fetchSemanticsNode().boundsInRoot
        val minPx = 40 * 3
        for (tag in listOf("recap_previous", "recap_back", "recap_pause", "recap_forward", "recap_next", "recap_mark", "recap_not_seen", "recap_skip_all")) {
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertTrue("$tag $b in $root", b.left >= root.left && b.right <= root.right && b.bottom <= root.bottom && b.width >= minPx && b.height >= minPx)
        }
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun recap_phone_land() = capture("recap_phone_land") { RecapControls(false) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun recap_done_tv() = capture("recap_done_tv") {
        com.example.ui.player.RecapDoneCard(
            recap(com.example.viewmodel.RecapEnding.Card),
            listOf(
                com.example.viewmodel.RecapClipResult("4", 3200L, marked = true), com.example.viewmodel.RecapClipResult("45+3", 4100L),
                com.example.viewmodel.RecapClipResult("57", null)
            ), {}, {}
        )
    }

    /** The whole screen with its own player: it starts, and nothing plays without a link. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun recap_screen_tv() = capture("recap_screen_tv") {
        com.example.ui.player.MatchRecapScreen(
            recap(com.example.viewmodel.RecapEnding.Card), clipUrl = { "" }, onMark = { _, _ -> true }, onFinish = { _, _ -> }, onClose = {}
        )
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun replay_choice_tv() = capture("replay_choice_tv") {
        com.example.ui.screens.ReplayChoiceDialog(SampleFootball.main.copy(statusState = MatchStatusState.POST), {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun replay_choice_phone() = capture("replay_choice_phone") {
        com.example.ui.screens.ReplayChoiceDialog(SampleFootball.main, {}, {}, {}, {})
    }

    // ---------- "הפסקה" ----------
    private val halfTimeOffer = com.example.viewmodel.HalfTimeOffer("1", "6", "הפועל באר שבע", "יובנטוס")
    private val awayChip = com.example.viewmodel.BreakUi(
        com.example.viewmodel.BreakTarget("p1", "6", "ספורט 5", logoUrl = WIDE_LOGO), match = null, returning = false,
        secondsLeft = 160, totalSeconds = 300, atHome = false
    )
    private val waitingForHalf = awayChip.copy(match = halfTimeOffer, secondsLeft = null)
    private val returning = awayChip.copy(returning = true, secondsLeft = 7, totalSeconds = 10)
    private val returningHalf = returning.copy(match = halfTimeOffer)

    /** The player's controls with a break; the test player has no picture, so the video is black. */
    @Composable private fun BreakPlayer(
        isTv: Boolean, ui: com.example.viewmodel.BreakUi?, channel: CachedChannelEntity = channels[1]
    ) = CompositionLocalProvider(LocalIsTvMode provides isTv) {
        val state = androidx.compose.runtime.remember { mutableStateOf(ui) }
        LuminaPlayerScreen(
            request = PlaybackRequest("p1", channel.streamId, MediaContentType.LIVE, channel.name, channel.categoryName, channel.logoUrl, "", epgChannelId = channel.epgChannelId),
            contextChannels = channels, allLiveChannels = channels, favoriteKeys = favKeys,
            aspectRatioMode = com.example.data.local.AspectRatioMode.values().first(), isFavorite = true,
            findNowNext = findNowNext, onChangeAspectRatio = {},
            onToggleFavorite = {}, onSelectChannel = { _, _ -> }, onZapChannel = {}, onPlayNextEpisode = {},
            onOpenMultiView = {}, onSaveProgress = { _, _, _ -> }, onClose = {}, supportsCatchup = true,
            previousChannel = channels[6], breakUi = state
        )
    }

    /**
     * What stands over the video, on a bright pitch in daylight: the hardest picture for it. Placed
     * as in the player and the shell.
     */
    private fun overPitch(
        name: String,
        ui: com.example.viewmodel.BreakUi? = null,
        offer: com.example.viewmodel.HalfTimeOffer? = null,
        recapOffer: com.example.viewmodel.RecapOffer? = null
    ) = capture(name) {
        val tv = name.contains("_tv")
        CompositionLocalProvider(LocalIsTvMode provides tv) {
            val state = androidx.compose.runtime.remember { mutableStateOf(ui) }
            Box(Modifier.fillMaxSize().drawBehind {
                val stripe = size.width / 9f
                repeat(9) { i ->
                    drawRect(
                        if (i % 2 == 0) Color(0xFF6FBF4B) else Color(0xFF85D45E),
                        Offset(i * stripe, 0f), Size(stripe + 1f, size.height)
                    )
                }
                val line = Stroke(size.minDimension * 0.008f)
                drawRect(Color.White, Offset(size.width * 0.03f, size.height * 0.05f), Size(size.width * 0.94f, size.height * 0.9f), style = line)
                drawLine(Color.White, Offset(size.width / 2f, size.height * 0.05f), Offset(size.width / 2f, size.height * 0.95f), line.width)
                drawCircle(Color.White, size.minDimension * 0.22f, style = line)
            }) {
                val top = Modifier.align(Alignment.TopCenter).padding(top = 24.dp, start = 16.dp, end = 16.dp)
                when {
                    recapOffer != null -> com.example.ui.player.RecapOfferCard(recapOffer, {}, {}, top)
                    offer != null -> com.example.ui.player.HalfTimeOfferCard(offer, {}, {}, top)
                    ui?.returning == true -> com.example.ui.player.BreakReturnCard(
                        state, { "הליגה האירופית: הפועל באר שבע - יובנטוס" }, {}, {}, top
                    )
                    else -> com.example.ui.player.BreakChip(
                        state,
                        Modifier.align(Alignment.TopEnd).padding(top = if (tv) 24.dp else 12.dp, end = if (tv) 36.dp else 12.dp)
                    )
                }
            }
        }
    }

    private fun chooser(name: String, isTv: Boolean, ui: com.example.viewmodel.BreakUi?, channel: CachedChannelEntity) =
        capture(name, beforeCapture = {
            composeRule.onNodeWithTag("player_break_pill", useUnmergedTree = true).performClick()
            composeRule.mainClock.advanceTimeBy(1200)
        }) { BreakPlayer(isTv, ui, channel) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_controls_tv() = capture("break_controls_tv") { BreakPlayer(true, null, channels[6]) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_controls_away_tv() = capture("break_controls_away_tv") { BreakPlayer(true, awayChip) }

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_chooser_tv() = chooser("break_chooser_tv", true, null, channels[6])

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_chooser_away_tv() = chooser("break_chooser_away_tv", true, awayChip, channels[1])

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_chip_tv() = overPitch("break_chip_tv", awayChip)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_return_tv() = overPitch("break_return_tv", returning)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_return_half_tv() = overPitch("break_return_half_tv", returningHalf)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun break_half_time_tv() = overPitch("break_half_time_tv", offer = halfTimeOffer)

    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    fun recap_offer_tv() =
        overPitch("recap_offer_tv", recapOffer = com.example.viewmodel.RecapOffer(com.example.screenshots.SampleFootball.main, "6"))

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun recap_offer_phone() =
        overPitch("recap_offer_phone", recapOffer = com.example.viewmodel.RecapOffer(com.example.screenshots.SampleFootball.main, "6"))

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_controls_phone() = capture("break_controls_phone") { BreakPlayer(false, awayChip) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_chooser_phone() = chooser("break_chooser_phone", false, null, channels[6])

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_chip_phone() = overPitch("break_chip_phone", waitingForHalf)

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_return_phone() = overPitch(
        "break_return_phone",
        returning.copy(target = com.example.viewmodel.BreakTarget("p1", "13", "Sky Sports Main Event UHD"))
    )

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_return_half_phone() = overPitch("break_return_half_phone", returningHalf)

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun break_half_time_phone() = overPitch("break_half_time_phone", offer = halfTimeOffer)

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun break_return_half_phone_land() = overPitch("break_return_half_phone_land", returningHalf)

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun break_controls_phone_land() = capture("break_controls_phone_land") { BreakPlayer(false, awayChip) }

    // ---------- Phone portrait ----------
    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun home_phone() = capture("home_phone") { Shell(false, LuminaTab.HOME) { Home() } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun live_phone() = capture("live_phone") { Shell(false, LuminaTab.LIVE) { Live(grid = false) } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun live_grid_phone() = capture("live_grid_phone") { Shell(false, LuminaTab.LIVE) { Live(grid = true) } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun movies_phone() = capture("movies_phone") { Shell(false, LuminaTab.MOVIES) { Movies() } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun series_phone() = capture("series_phone") { Shell(false, LuminaTab.SERIES) { Series() } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun football_phone() = capture("football_phone") { Football(false) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun settings_phone() = capture("settings_phone") { Shell(false, LuminaTab.SETTINGS) { Settings(false) } }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun series_detail_phone() = capture("series_detail_phone") { SeriesDetail(false) }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun player_phone_land() = capture("player_phone_land") { Player(false) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun player_programme_started_phone() = programmeStarted("player_programme_started_phone", isTv = false)

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun player_sleep_timer_phone() = capture("player_sleep_timer_phone") { SleepTimer(false) }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun player_zap_phone() = capture("player_zap_phone") { Player(false, zapTo = channels[5]) }
}

private const val WIDE_LOGO = "http://logo/wide"

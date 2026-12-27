package com.example.ui

import com.example.ui.theme.EaseOutStrong
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ui.components.NotificationsOffDialog
import com.example.data.iptv.NotificationAccess
import com.example.data.iptv.MatchReminderManager
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.signOutGoogle
import com.example.data.football.FootballFixture
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.DisplayModePreference
import com.example.ui.components.rememberShellFocus
import com.example.ui.components.skipDrawWhen
import com.example.ui.components.FocusReturn
import com.example.ui.components.LocalFocusReturn
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.ProvideTvFocusIndication
import com.example.ui.components.luminaInteractive
import com.example.ui.player.BreakReturnCard
import com.example.ui.player.LuminaPlayerScreen
import com.example.ui.player.MatchRecapScreen
import com.example.ui.player.MultiViewPlayerScreen
import com.example.ui.providers.CatchupArchiveDialog
import com.example.ui.providers.CategoryManagerDialog
import com.example.ui.providers.HiddenChannelsDialog
import com.example.ui.providers.ProviderSetupDialog
import com.example.ui.update.AppUpdateHost
import com.example.ui.components.ReminderCardHost
import com.example.data.iptv.ReminderEvents
import com.example.ui.screens.ChannelQuickActionsDialog
import com.example.ui.screens.ChannelScheduleDialog
import com.example.ui.screens.DetailOverlayScreen
import com.example.ui.screens.FootballCenterDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MatchStreamPickerDialog
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.MyRemindersDialog
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.CatchupDialogState
import com.example.viewmodel.DetailOverlayState
import com.example.viewmodel.LuminaViewModel
import com.example.viewmodel.favoriteCompositeKey
import com.google.firebase.auth.FirebaseUser

enum class LuminaTab(
    val labelHe: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("בית", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    LIVE("שידור חי", Icons.Filled.LiveTv, Icons.Outlined.LiveTv, "nav_live"),
    MOVIES("סרטים", Icons.Filled.Movie, Icons.Outlined.Movie, "nav_movies"),
    SERIES("סדרות", Icons.Filled.Tv, Icons.Outlined.Tv, "nav_series"),
    SEARCH("חיפוש", Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    SETTINGS("הגדרות", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

/** Tabs hidden in "live TV only" mode. */
internal val LIVE_ONLY_HIDDEN_TABS: Set<LuminaTab> = setOf(LuminaTab.MOVIES, LuminaTab.SERIES)

@Composable
fun LuminaAuthenticatedRoot(
    currentUser: FirebaseUser,
    isHardwareTv: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val luminaViewModel: LuminaViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                LuminaViewModel.create(app, databaseId, currentUser.uid)
            }
        }
    )

    val displayModePref by luminaViewModel.displayModePref.collectAsStateWithLifecycle()
    val quickZapFilterPref by luminaViewModel.quickZapFilterPref.collectAsStateWithLifecycle()
    val aspectRatioPref by luminaViewModel.aspectRatioPref.collectAsStateWithLifecycle()
    val cleanChannelNamesPref by luminaViewModel.cleanChannelNamesPref.collectAsStateWithLifecycle()
    val hebrewChannelNamesPref by luminaViewModel.hebrewChannelNamesPref.collectAsStateWithLifecycle()
    val autoIsraeliEpgPref by luminaViewModel.autoIsraeliEpgPref.collectAsStateWithLifecycle()
    val liveChannelGridModePref by luminaViewModel.liveChannelGridModePref.collectAsStateWithLifecycle()
    val autoSyncIntervalPref by luminaViewModel.autoSyncIntervalPref.collectAsStateWithLifecycle()
    val autoSyncWifiOnlyPref by luminaViewModel.autoSyncWifiOnlyPref.collectAsStateWithLifecycle()
    val lastLocalSyncMsPref by luminaViewModel.lastLocalSyncMsPref.collectAsStateWithLifecycle()
    val bufferProfilePref by luminaViewModel.bufferProfilePref.collectAsStateWithLifecycle()
    val matchRefreshRatePref by luminaViewModel.matchRefreshRatePref.collectAsStateWithLifecycle()
    val autoReconnectPref by luminaViewModel.autoReconnectPref.collectAsStateWithLifecycle()
    val autoPlayLastChannelPref by luminaViewModel.autoPlayLastChannelPref.collectAsStateWithLifecycle()
    val subtitleStylePref by luminaViewModel.subtitleStylePref.collectAsStateWithLifecycle()
    val epgTimeOffsetMinutesPref by luminaViewModel.epgTimeOffsetMinutesPref.collectAsStateWithLifecycle()
    val extraEpgUrlPref by luminaViewModel.extraEpgUrlPref.collectAsStateWithLifecycle()
    val lastEpgSourcesPref by luminaViewModel.lastEpgSourcesPref.collectAsStateWithLifecycle()
    val scheduledReminderKeys by luminaViewModel.scheduledReminderKeys.collectAsStateWithLifecycle()
    val epgMatchedCount by luminaViewModel.epgMatchedChannelCount.collectAsStateWithLifecycle()
    val sportsHub by luminaViewModel.sportsHubData.collectAsStateWithLifecycle()
    val fixtureBroadcasters by luminaViewModel.fixtureBroadcasters.collectAsStateWithLifecycle()
    val followedLeaguesPref by luminaViewModel.followedLeaguesPref.collectAsStateWithLifecycle()
    val followedTeamsPref by luminaViewModel.followedTeamsPref.collectAsStateWithLifecycle()
    val antiSpoilerModePref by luminaViewModel.antiSpoilerModePref.collectAsStateWithLifecycle()
    val autoRemindFollowedTeamsPref by luminaViewModel.autoRemindFollowedTeams.collectAsStateWithLifecycle()
    val epgKeywordsPref by luminaViewModel.epgKeywordsPref.collectAsStateWithLifecycle()
    val morningSummaryPref by luminaViewModel.morningSummaryEnabled.collectAsStateWithLifecycle()
    val recordings by luminaViewModel.recordings.collectAsStateWithLifecycle()
    val recordingKeys = remember(recordings) { recordings.map { it.key }.toSet() }
    val preferIsraeliStreamsPref by luminaViewModel.preferIsraeliStreamsPref.collectAsStateWithLifecycle()
    val highlightlyKeyPref by luminaViewModel.highlightlyKeyPref.collectAsStateWithLifecycle()
    val liveOnlyModePref by luminaViewModel.liveOnlyModePref.collectAsStateWithLifecycle()
    val highlightlyUsage by luminaViewModel.highlightlyUsage.collectAsStateWithLifecycle()
    val footballDayOffset by luminaViewModel.footballDayOffset.collectAsStateWithLifecycle()
    val footballFixtures by luminaViewModel.footballFixtures.collectAsStateWithLifecycle()
    val todayFootballFixtures by luminaViewModel.todayFootballFixtures.collectAsStateWithLifecycle()
    val footballLoading by luminaViewModel.footballLoading.collectAsStateWithLifecycle()
    val archivePick by luminaViewModel.archivePick.collectAsStateWithLifecycle()
    val pendingStreamPicker by luminaViewModel.pendingStreamPicker.collectAsStateWithLifecycle()
    val shownFixtureWatchTarget by luminaViewModel.shownFixtureWatchTarget.collectAsStateWithLifecycle()
    val activeMatchFixture by luminaViewModel.activeMatchFixture.collectAsStateWithLifecycle()
    val matchCenterFixtures by luminaViewModel.matchCenterFixtures.collectAsStateWithLifecycle()
    val suggestedMatchIds by luminaViewModel.suggestedMatchIds.collectAsStateWithLifecycle()
    val activeMatchDetails by luminaViewModel.activeMatchDetails.collectAsStateWithLifecycle()
    val activeMatchDetailsLoading by luminaViewModel.activeMatchDetailsLoading.collectAsStateWithLifecycle()
    val currentBackupChannels by luminaViewModel.currentBackupChannels.collectAsStateWithLifecycle()
    val watchedMovieKeys by luminaViewModel.watchedMovieKeys.collectAsStateWithLifecycle()
    val lastEpisodes by luminaViewModel.lastEpisodes.collectAsStateWithLifecycle()
    val watchedEpisodeKeys by luminaViewModel.watchedEpisodeKeys.collectAsStateWithLifecycle()
    val playlists by luminaViewModel.playlists.collectAsStateWithLifecycle()
    val activePlaylist by luminaViewModel.activePlaylist.collectAsStateWithLifecycle()
    val pinnedCategories by luminaViewModel.pinnedCategories.collectAsStateWithLifecycle()
    val hiddenLiveChannels by luminaViewModel.hiddenLiveChannels.collectAsStateWithLifecycle()
    val hiddenChannels by luminaViewModel.hiddenChannels.collectAsStateWithLifecycle()
    val hiddenCategories by luminaViewModel.hiddenCategories.collectAsStateWithLifecycle()
    val allCatalogCategories by luminaViewModel.allCatalogCategories.collectAsStateWithLifecycle()
    val favoriteKeys by luminaViewModel.favoriteKeys.collectAsStateWithLifecycle()
    val watchHistory by luminaViewModel.watchHistory.collectAsStateWithLifecycle()
    val liveChannels by luminaViewModel.liveChannels.collectAsStateWithLifecycle()
    val zapChannelList by luminaViewModel.zapChannelList.collectAsStateWithLifecycle()
    val liveCategories by luminaViewModel.liveCategories.collectAsStateWithLifecycle()
    val vodMovies by luminaViewModel.vodMovies.collectAsStateWithLifecycle()
    val vodCategories by luminaViewModel.vodCategories.collectAsStateWithLifecycle()
    val seriesList by luminaViewModel.seriesList.collectAsStateWithLifecycle()
    val seriesCategories by luminaViewModel.seriesCategories.collectAsStateWithLifecycle()
    val epgByChannel by luminaViewModel.epgByChannelId.collectAsStateWithLifecycle()
    val syncProgress by luminaViewModel.syncProgress.collectAsStateWithLifecycle()
    val accountInfo by luminaViewModel.accountInfo.collectAsStateWithLifecycle()
    val activePlayback by luminaViewModel.activePlayback.collectAsStateWithLifecycle()
    val zapPreview by luminaViewModel.zapPreview.collectAsStateWithLifecycle()
    val lastSyncError by luminaViewModel.lastSyncError.collectAsStateWithLifecycle()
    val multiViewChannels by luminaViewModel.multiViewChannels.collectAsStateWithLifecycle()
    val matchRecap by luminaViewModel.matchRecap.collectAsStateWithLifecycle()
    // When the player closes, the screen underneath gets the remote's focus back (TV): the live
    // list on the channel just watched (after zapping too), Home on "צפה עכשיו".
    var lastPlayedChannelId by remember { mutableStateOf<String?>(null) }
    var restoreFocusToken by remember { mutableIntStateOf(0) }
    var wasPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(activePlayback) {
        val playback = activePlayback
        if (playback != null && playback.contentType == MediaContentType.LIVE && !playback.isCatchup) {
            lastPlayedChannelId = playback.itemKey
        }
    }
    // Only when no player is left at all: going from the player to split screen is not a close.
    val anyPlayerOpen = activePlayback != null || multiViewChannels.isNotEmpty() || matchRecap != null
    LaunchedEffect(anyPlayerOpen) {
        if (anyPlayerOpen) {
            wasPlaying = true
        } else if (wasPlaying) {
            wasPlaying = false
            restoreFocusToken++
        }
    }
    val detailOverlay by luminaViewModel.detailOverlay.collectAsStateWithLifecycle()
    val catchupDialogState by luminaViewModel.catchupDialogState.collectAsStateWithLifecycle()
    val searchQuery by luminaViewModel.searchQuery.collectAsStateWithLifecycle()
    val recentSearches by luminaViewModel.recentSearches.collectAsStateWithLifecycle()
    val searchChannels by luminaViewModel.searchChannelResults.collectAsStateWithLifecycle()
    val searchEpg by luminaViewModel.searchEpgResults.collectAsStateWithLifecycle()
    val searchVod by luminaViewModel.searchVodResults.collectAsStateWithLifecycle()
    val searchSeries by luminaViewModel.searchSeriesResults.collectAsStateWithLifecycle()
    val previousLiveChannel by luminaViewModel.previousLiveChannel.collectAsStateWithLifecycle()
    val favoriteChannelOrderPref by luminaViewModel.favoriteChannelOrderPref.collectAsStateWithLifecycle()
    val watchlistKeys by luminaViewModel.watchlistKeys.collectAsStateWithLifecycle()
    val watchlistItems by luminaViewModel.watchlistItems.collectAsStateWithLifecycle()
    val scheduledReminders by luminaViewModel.scheduledReminders.collectAsStateWithLifecycle()
    val preferredAudioLangPref by luminaViewModel.preferredAudioLangPref.collectAsStateWithLifecycle()
    val preferredSubtitleLangPref by luminaViewModel.preferredSubtitleLangPref.collectAsStateWithLifecycle()
    val activeGoalAlert by luminaViewModel.activeGoalAlert.collectAsStateWithLifecycle()
    // Not "by": it changes every second, and only the small parts that show it may recompose.
    val breakUi = luminaViewModel.breakUi.collectAsStateWithLifecycle()
    val breakActive by remember { derivedStateOf { breakUi.value != null } }
    val breakReturning by remember { derivedStateOf { breakUi.value?.returning == true } }
    val halfTimeOffer by luminaViewModel.halfTimeOffer.collectAsStateWithLifecycle()
    val recapOffer by luminaViewModel.recapOffer.collectAsStateWithLifecycle()
    var reminderCardShowing by remember { mutableStateOf(false) }
    var isPlayerSilenced by remember { mutableStateOf(false) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            luminaViewModel.setAppOnScreen(true)
            try {
                kotlinx.coroutines.awaitCancellation()
            } finally {
                luminaViewModel.setAppOnScreen(false)
            }
        }
    }
    LaunchedEffect(breakActive, lifecycleOwner) {
        if (!breakActive) return@LaunchedEffect
        // Runs while the app is on screen, picture-in-picture included; stops behind the launcher.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            luminaViewModel.setBreakOnScreen(true)
            try {
                while (true) {
                    luminaViewModel.tickBreak(otherCardShowing = reminderCardShowing, silenced = isPlayerSilenced)
                    kotlinx.coroutines.delay(250L)
                }
            } finally {
                luminaViewModel.setBreakOnScreen(false)
            }
        }
    }
    val cloudError by luminaViewModel.cloudError.collectAsStateWithLifecycle()
    val statusBanner by luminaViewModel.statusBanner.collectAsStateWithLifecycle()

    val effectiveTvMode = when (displayModePref) {
        DisplayModePreference.AUTO -> isHardwareTv
        DisplayModePreference.TV -> true
        DisplayModePreference.TOUCH -> false
    }

    var currentTab by rememberSaveable { mutableStateOf(LuminaTab.HOME) }
    // "Live TV only" (weak devices): no movies or series tabs, and never stay on one of them.
    val hiddenTabs = if (liveOnlyModePref) LIVE_ONLY_HIDDEN_TABS else emptySet()
    LaunchedEffect(liveOnlyModePref) {
        if (currentTab in hiddenTabs) currentTab = LuminaTab.HOME
    }
    // Live-only: "continue watching" keeps only channels, no movie or episode cards.
    val homeWatchHistory = remember(watchHistory, liveOnlyModePref) {
        if (!liveOnlyModePref) watchHistory
        else watchHistory.filter { MediaContentType.fromRaw(it.contentType) == MediaContentType.LIVE }
    }
    var showProviderDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<PlaylistProfile?>(null) }
    var showHiddenChannels by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showFootballCenter by remember { mutableStateOf(false) }
    // The hub tab picked by hand stays for the next openings, until the app closes.
    var footballTab by remember { mutableStateOf<Int?>(null) }
    var showMyReminders by remember { mutableStateOf(false) }
    var scheduleDialogChannel by remember { mutableStateOf<CachedChannelEntity?>(null) }
    var quickActionsChannel by remember { mutableStateOf<CachedChannelEntity?>(null) }
    var pendingReminder by remember { mutableStateOf<Pair<CachedChannelEntity, CachedEpgEntity>?>(null) }
    var showNotificationsOff by remember { mutableStateOf(false) }
    var pendingFixtureReminder by remember { mutableStateOf<FootballFixture?>(null) }

    // A reminder's match without a channel: the hub opens by itself and says why.
    var footballCenterNotice by remember { mutableStateOf<String?>(null) }
    val footballHubNotice by luminaViewModel.footballHubNotice.collectAsStateWithLifecycle()
    LaunchedEffect(footballHubNotice) {
        val notice = footballHubNotice ?: return@LaunchedEffect
        footballCenterNotice = notice
        showFootballCenter = true
        luminaViewModel.consumeFootballHubNotice()
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingReminder
        val pendingFx = pendingFixtureReminder
        pendingReminder = null
        pendingFixtureReminder = null
        if (granted) {
            if (pending != null) {
                luminaViewModel.toggleMatchReminder(context, pending.first, pending.second)
            }
            if (pendingFx != null) {
                luminaViewModel.toggleFixtureReminder(context, pendingFx)
            }
        } else if (pending != null || pendingFx != null) {
            showNotificationsOff = true
        }
    }

    fun mustAskForNotifications(reminderIsSet: Boolean): Boolean = NotificationAccess.mustAsk(
        reminderIsSet = reminderIsSet,
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    )

    fun requestOrToggleMatchReminder(channel: CachedChannelEntity, program: CachedEpgEntity) {
        val isSet = MatchReminderManager.reminderKey(channel.streamId, program.startTimeMs) in scheduledReminderKeys
        if (mustAskForNotifications(isSet)) {
            pendingReminder = channel to program
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        luminaViewModel.toggleMatchReminder(context, channel, program)
    }

    fun requestOrToggleFixtureReminder(fixture: FootballFixture) {
        val isSet = MatchReminderManager.reminderKey("fix_${fixture.eventId}", fixture.kickoffMs) in scheduledReminderKeys
        if (mustAskForNotifications(isSet)) {
            pendingFixtureReminder = fixture
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        luminaViewModel.toggleFixtureReminder(context, fixture)
    }

    LaunchedEffect(cloudError, statusBanner) {
        val msg = cloudError ?: statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            luminaViewModel.clearBanners()
        }
    }

    // A hidden channel: a phone gets an undo button. With a remote it would be out of reach at the
    // bottom of the screen, so TV says where the channel can be brought back.
    val hiddenNotice by luminaViewModel.hiddenNotice.collectAsStateWithLifecycle()
    var lastHiddenChannelId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hiddenNotice) {
        val channel = hiddenNotice ?: return@LaunchedEffect
        val name = Bidi.isolate(channel.name)
        val result = snackbarHostState.showSnackbar(
            message = if (effectiveTvMode) "הערוץ $name הוסתר. להחזרה: הגדרות, ערוצים וסנכרון." else "הערוץ $name הוסתר",
            actionLabel = if (effectiveTvMode) null else "ביטול",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) luminaViewModel.undoHideChannel(channel)
        luminaViewModel.consumeHiddenNotice()
    }

    // Back press on secondary tabs returns cleanly to HOME
    BackHandler(
        enabled = activePlayback == null &&
            multiViewChannels.isEmpty() &&
            matchRecap == null &&
            detailOverlay == DetailOverlayState.None &&
            currentTab != LuminaTab.HOME
    ) {
        currentTab = LuminaTab.HOME
    }

    // TV: one Back too many on Home (common right after leaving the player) used to close the app.
    // Now the first press only warns; a second press within a few seconds exits.
    var lastHomeBackMs by remember { mutableStateOf(0L) }
    BackHandler(
        enabled = effectiveTvMode &&
            activePlayback == null &&
            multiViewChannels.isEmpty() &&
            matchRecap == null &&
            detailOverlay == DetailOverlayState.None &&
            currentTab == LuminaTab.HOME
    ) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastHomeBackMs <= EXIT_CONFIRM_WINDOW_MS) {
            context.findActivity()?.finish()
        } else {
            lastHomeBackMs = now
            luminaViewModel.showStatus("לחץ שוב על חזור כדי לצאת")
        }
    }

    // The TV plays what the phone sends ("שלח לטלוויזיה").
    // Real TV hardware only: a phone switched to the TV layout must not take the commands.
    LaunchedEffect(isHardwareTv) {
        if (isHardwareTv) luminaViewModel.startCastReceiver()
    }
    val focusReturn = remember { FocusReturn() }
    CompositionLocalProvider(LocalIsTvMode provides effectiveTvMode, LocalFocusReturn provides focusReturn) {
    ProvideTvFocusIndication(effectiveTvMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas)
        ) {
            // 1. Main Adaptive Shell (Phone BottomBar / Tablet Rail / Android TV 10-Foot Side Rail)
            // While a full-screen player covers it, the shell stays composed (scroll position and
            // focus are kept for when the player closes) but is not drawn: drawing the home or
            // channel list under the video every frame costs a weak TV stick dearly.
            val playerCoversShell = activePlayback != null || multiViewChannels.size >= 2 || matchRecap != null
            // TV: neither can the remote reach it while the player or a details page is on top. Closing
            // gives the focus back to the item it was on. After a player, Home chooses its own
            // (restoreFocusToken); the live list does too, a few frames later, when it has the channel.
            val detailsOpen = detailOverlay != DetailOverlayState.None
            var playerWasOnTop by remember { mutableStateOf(false) }
            SideEffect { if (playerCoversShell || detailsOpen) playerWasOnTop = playerCoversShell }
            val shellFocus = rememberShellFocus(
                isTv = effectiveTvMode,
                covered = playerCoversShell || detailsOpen,
                focusReturn = focusReturn,
                returnFocus = { !playerWasOnTop || currentTab != LuminaTab.HOME }
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .skipDrawWhen(playerCoversShell)
                    .then(shellFocus)
            ) {
                val useSideRail = effectiveTvMode || maxWidth >= 700.dp

                Scaffold(
                    containerColor = ObsidianCanvas,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useSideRail) {
                            LuminaBottomNavigationBar(
                                currentTab = currentTab,
                                onSelectTab = { currentTab = it },
                                hiddenTabs = hiddenTabs
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useSideRail) {
                            LuminaSideNavigationRail(
                                currentTab = currentTab,
                                isTvMode = effectiveTvMode,
                                onSelectTab = { currentTab = it },
                                hiddenTabs = hiddenTabs
                            )
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            // Compact Phone Top Bar (Reminders, Search & Settings quick buttons)
                            if (!useSideRail && currentTab != LuminaTab.SEARCH && currentTab != LuminaTab.SETTINGS) {
                                PhoneTopBrandBar(
                                    activeProviderName = activePlaylist?.name,
                                    scheduledRemindersCount = scheduledReminders.size,
                                    onRemindersClick = { showMyReminders = true },
                                    onSearchClick = { currentTab = LuminaTab.SEARCH },
                                    onSettingsClick = { currentTab = LuminaTab.SETTINGS }
                                )
                            }

                            // Phone only: the new tab fades in over 150ms (one screen composed, no
                            // crossfade). TV keeps the hard cut: it's a remote action done all day.
                            val tabAlpha = remember { Animatable(1f) }
                            LaunchedEffect(currentTab) {
                                if (!useSideRail) {
                                    tabAlpha.snapTo(0f)
                                    tabAlpha.animateTo(1f, tween(150, easing = EaseOutStrong))
                                }
                            }
                            KeptTabBox(
                                tab = currentTab,
                                playlistId = activePlaylist?.id,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = tabAlpha.value }
                            ) {
                                when (currentTab) {
                                    LuminaTab.HOME -> HomeScreen(
                                        activePlaylist = activePlaylist,
                                        syncProgress = syncProgress,
                                        channels = liveChannels,
                                        vodMovies = vodMovies,
                                        seriesList = seriesList,
                                        favoriteKeys = favoriteKeys,
                                        watchHistory = homeWatchHistory,
                                        epgMap = epgByChannel,
                                        findNowNext = { epgId -> luminaViewModel.findNowNextForChannel(epgId, epgByChannel) },
                                        onAddProvider = {
                                            editingProvider = null
                                            showProviderDialog = true
                                        },
                                        onPlayChannel = { ch -> luminaViewModel.playLiveChannel(ch) },
                                        onOpenMovie = luminaViewModel::openMovieDetails,
                                        onOpenSeries = luminaViewModel::openSeriesDetails,
                                        onResumeProgress = luminaViewModel::resumeWatchProgress,
                                        onRemoveFromHistory = luminaViewModel::removeFromWatchHistory,
                                        lastEpisodes = lastEpisodes,
                                        onOpenNextEpisode = luminaViewModel::openSeriesOf,
                                        lastSyncError = lastSyncError,
                                        onRetrySync = { luminaViewModel.syncProvider() },
                                        restoreFocusToken = restoreFocusToken,
                                        fixtureBroadcasters = fixtureBroadcasters,
                                        onWatchFixture = luminaViewModel::onFixtureWatchClicked,
                                        onToggleFixtureReminder = ::requestOrToggleFixtureReminder,
                                        recordings = recordings,
                                        onPlayRecording = luminaViewModel::playRecording,
                                        onDeleteRecording = luminaViewModel::deleteRecording,
                                        onToggleFavorite = luminaViewModel::toggleFavorite,
                                        onNavigateToLive = { currentTab = LuminaTab.LIVE },
                                        onNavigateToMovies = { currentTab = LuminaTab.MOVIES },
                                        onNavigateToSeries = { currentTab = LuminaTab.SERIES },
                                        sportsHub = sportsHub,
                                        footballFixtures = todayFootballFixtures,
                                        followedTeams = followedTeamsPref,
                                        antiSpoilerMode = antiSpoilerModePref,
                                        watchedMovieKeys = watchedMovieKeys,
                                        favoriteChannelOrder = favoriteChannelOrderPref,
                                        watchlistItems = watchlistItems,
                                        scheduledReminderKeys = scheduledReminderKeys,
                                        scheduledRemindersCount = scheduledReminders.size,
                                        onOpenMyReminders = { showMyReminders = true },
                                        onToggleProgramReminder = ::requestOrToggleMatchReminder,
                                        onOpenChannelQuickActions = { ch -> quickActionsChannel = ch },
                                        onOpenFootballCenter = {
                                            showFootballCenter = true
                                            luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true)
                                        },
                                        onOpenSportsMultiView = luminaViewModel::openSportsMultiView
                                    )

                                    LuminaTab.LIVE -> LiveTvScreen(
                                        activePlaylist = activePlaylist,
                                        syncProgress = syncProgress,
                                        lastSyncError = lastSyncError,
                                        onRetrySync = { luminaViewModel.syncProvider() },
                                        restoreFocusChannelId = lastPlayedChannelId,
                                        restoreFocusToken = restoreFocusToken,
                                        channels = liveChannels,
                                        categories = liveCategories,
                                        favoriteKeys = favoriteKeys,
                                        epgMap = epgByChannel,
                                        isGridModePref = liveChannelGridModePref,
                                        findNowNext = { epgId -> luminaViewModel.findNowNextForChannel(epgId, epgByChannel) },
                                        onAddProvider = {
                                            editingProvider = null
                                            showProviderDialog = true
                                        },
                                        onRefreshEpg = luminaViewModel::refreshEpg,
                                        onToggleGridMode = luminaViewModel::setLiveChannelGridMode,
                                        onOpenMultiView = { luminaViewModel.openMultiView() },
                                        onOpenCategoryManager = { showCategoryManager = true },
                                        onPlayChannel = { ch, contextList ->
                                            luminaViewModel.playLiveChannel(ch, contextList)
                                        },
                                        onPlayCatchup = luminaViewModel::playCatchupProgram,
                                        onOpenArchive = luminaViewModel::openCatchupArchive,
                                        onToggleFavorite = { ch ->
                                            luminaViewModel.toggleFavorite(
                                                MediaContentType.LIVE,
                                                ch.streamId,
                                                ch.name,
                                                ch.categoryName,
                                                ch.logoUrl,
                                                ch.streamUrl
                                            )
                                        },
                                        sportsHub = sportsHub,
                                        scheduledReminderKeys = scheduledReminderKeys,
                                        favoriteChannelOrder = favoriteChannelOrderPref,
                                        onMoveFavorite = luminaViewModel::moveFavoriteChannel,
                                        onResetFavoriteOrder = luminaViewModel::resetFavoriteChannelOrder,
                                        onOpenChannelSchedule = { ch -> scheduleDialogChannel = ch },
                                        onOpenChannelQuickActions = { ch -> quickActionsChannel = ch },
                                        onOpenFootballCenter = {
                                            showFootballCenter = true
                                            luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true)
                                        },
                                        scheduledRemindersCount = scheduledReminders.size,
                                        onOpenMyReminders = { showMyReminders = true },
                                        onToggleReminder = ::requestOrToggleMatchReminder,
                                        hiddenChannelId = lastHiddenChannelId,
                                        hiddenChannels = hiddenLiveChannels,
                                        onOpenHiddenChannels = { showHiddenChannels = true }
                                    )

                                    LuminaTab.MOVIES -> MoviesScreen(
                                        activePlaylist = activePlaylist,
                                        movies = vodMovies,
                                        categories = vodCategories,
                                        favoriteKeys = favoriteKeys,
                                        watchedMovieKeys = watchedMovieKeys,
                                        watchlistKeys = watchlistKeys,
                                        onAddProvider = {
                                            editingProvider = null
                                            showProviderDialog = true
                                        },
                                        onOpenCategoryManager = { showCategoryManager = true },
                                        onOpenMovie = luminaViewModel::openMovieDetails
                                    )

                                    LuminaTab.SERIES -> SeriesScreen(
                                        activePlaylist = activePlaylist,
                                        seriesList = seriesList,
                                        categories = seriesCategories,
                                        favoriteKeys = favoriteKeys,
                                        watchlistKeys = watchlistKeys,
                                        onAddProvider = {
                                            editingProvider = null
                                            showProviderDialog = true
                                        },
                                        onOpenCategoryManager = { showCategoryManager = true },
                                        onOpenSeries = luminaViewModel::openSeriesDetails
                                    )

                                    LuminaTab.SEARCH -> SearchScreen(
                                        query = searchQuery,
                                        channelResults = searchChannels,
                                        epgResults = searchEpg,
                                        vodResults = searchVod,
                                        seriesResults = searchSeries,
                                        favoriteKeys = favoriteKeys,
                                        scheduledReminderKeys = scheduledReminderKeys,
                                        findNowNext = { epgId -> luminaViewModel.findNowNextForChannel(epgId, epgByChannel) },
                                        onQueryChange = luminaViewModel::updateSearchQuery,
                                        recentSearches = recentSearches,
                                        onResultOpened = luminaViewModel::rememberSearch,
                                        onClearRecentSearches = luminaViewModel::clearRecentSearches,
                                        onPlayChannel = { ch -> luminaViewModel.playLiveChannel(ch) },
                                        onToggleChannelFavorite = { ch ->
                                            luminaViewModel.toggleFavorite(
                                                MediaContentType.LIVE,
                                                ch.streamId,
                                                ch.name,
                                                ch.categoryName,
                                                ch.logoUrl,
                                                ch.streamUrl
                                            )
                                        },
                                        onOpenChannelSchedule = { ch -> scheduleDialogChannel = ch },
                                        onOpenChannelQuickActions = { ch -> quickActionsChannel = ch },
                                        onToggleProgramReminder = ::requestOrToggleMatchReminder,
                                        onOpenMovie = luminaViewModel::openMovieDetails,
                                        onOpenSeries = luminaViewModel::openSeriesDetails,
                                        hiddenChannelId = lastHiddenChannelId
                                    )

                                    LuminaTab.SETTINGS -> SettingsScreen(
                                        userEmail = currentUser.email.orEmpty(),
                                        userDisplayName = currentUser.displayName.orEmpty(),
                                        playlists = playlists,
                                        activePlaylist = activePlaylist,
                                        accountInfo = accountInfo,
                                        syncProgress = syncProgress,
                                        displayModePref = displayModePref,
                                        isHardwareTv = isHardwareTv,
                                        cleanChannelNames = cleanChannelNamesPref,
                                        autoSyncInterval = autoSyncIntervalPref,
                                        autoSyncWifiOnly = autoSyncWifiOnlyPref,
                                        lastLocalSyncMs = lastLocalSyncMsPref,
                                        pinnedCategoriesCount = pinnedCategories.size,
                                        hiddenCategoriesCount = hiddenCategories.size,
                                        channelCount = liveChannels.size,
                                        vodCount = vodMovies.size,
                                        seriesCount = seriesList.size,
                                        onAddProvider = {
                                            editingProvider = null
                                            showProviderDialog = true
                                        },
                                        onEditProvider = { pl ->
                                            editingProvider = pl
                                            showProviderDialog = true
                                        },
                                        onSelectProvider = luminaViewModel::selectActiveProvider,
                                        onDeleteProvider = luminaViewModel::deleteProvider,
                                        onSyncNow = { luminaViewModel.syncProvider() },
                                        onToggleBackgroundSync = luminaViewModel::setBackgroundSyncEnabled,
                                        onRefreshEpg = luminaViewModel::refreshEpg,
                                        onChangeDisplayMode = luminaViewModel::setDisplayMode,
                                        onToggleCleanChannelNames = luminaViewModel::setCleanChannelNames,
                                        onChangeAutoSyncInterval = luminaViewModel::setAutoSyncInterval,
                                        onToggleAutoSyncWifiOnly = luminaViewModel::setAutoSyncWifiOnly,
                                        onOpenCategoryManager = { showCategoryManager = true },
                                        hiddenChannelsCount = hiddenChannels.size,
                                        onOpenHiddenChannels = { showHiddenChannels = true },
                                        onSignOut = {
                                            // Kept on the device, not per account.
                                            luminaViewModel.clearRecentSearches()
                                            signOutGoogle(credentialManager, scope)
                                        },
                                        bufferProfile = bufferProfilePref,
                                        autoReconnect = autoReconnectPref,
                                        matchRefreshRate = matchRefreshRatePref,
                                        onToggleMatchRefreshRate = luminaViewModel::setMatchRefreshRate,
                                        autoPlayLastChannel = autoPlayLastChannelPref,
                                        subtitleStyle = subtitleStylePref,
                                        epgTimeOffsetMinutes = epgTimeOffsetMinutesPref,
                                        extraEpgUrl = extraEpgUrlPref,
                                        epgMatchedCount = epgMatchedCount,
                                        onChangeBufferProfile = luminaViewModel::setBufferProfile,
                                        onToggleAutoReconnect = luminaViewModel::setAutoReconnect,
                                        onToggleAutoPlayLastChannel = luminaViewModel::setAutoPlayLastChannel,
                                        onChangeSubtitleSize = luminaViewModel::setSubtitleSize,
                                        onChangeSubtitleColor = luminaViewModel::setSubtitleColor,
                                        onToggleSubtitleDarkBg = luminaViewModel::setSubtitleDarkBackground,
                                        onChangeEpgTimeOffset = luminaViewModel::setEpgTimeOffsetMinutes,
                                        onSaveExtraEpgUrl = luminaViewModel::setExtraEpgUrlAndRefresh,
                                        antiSpoilerMode = antiSpoilerModePref,
                                        preferIsraeliStreams = preferIsraeliStreamsPref,
                                        followedLeaguesCount = followedLeaguesPref.size,
                                        followedTeamsCount = followedTeamsPref.size,
                                        onToggleAntiSpoilerMode = luminaViewModel::setAntiSpoilerMode,
                                        onTogglePreferIsraeliStreams = luminaViewModel::setPreferIsraeliStreams,
                                        highlightlyKey = highlightlyKeyPref,
                                        highlightlyUsage = highlightlyUsage,
                                        onSaveHighlightlyKey = luminaViewModel::setHighlightlyKey,
                                        morningSummary = morningSummaryPref,
                                        onToggleMorningSummary = luminaViewModel::setMorningSummaryEnabled,
                                        autoRemindFollowedTeams = autoRemindFollowedTeamsPref,
                                        onToggleAutoRemindFollowedTeams = luminaViewModel::setAutoRemindFollowedTeams,
                                        epgKeywords = epgKeywordsPref,
                                        onSaveEpgKeywords = luminaViewModel::setEpgKeywords,
                                        onOpenFootballCenter = {
                                            showFootballCenter = true
                                            luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true)
                                        },
                                        hebrewChannelNames = hebrewChannelNamesPref,
                                        autoIsraeliEpg = autoIsraeliEpgPref,
                                        lastEpgSources = lastEpgSourcesPref,
                                        onToggleHebrewChannelNames = luminaViewModel::setHebrewChannelNames,
                                        onToggleAutoIsraeliEpg = luminaViewModel::setAutoIsraeliEpg,
                                        liveOnlyMode = liveOnlyModePref,
                                        liveOnlyRecommended = luminaViewModel.isLowMemoryDevice,
                                        onToggleLiveOnlyMode = luminaViewModel::setLiveOnlyMode,
                                        preferredAudioLang = preferredAudioLangPref,
                                        preferredSubtitleLang = preferredSubtitleLangPref,
                                        onChangePreferredAudioLang = luminaViewModel::setPreferredAudioLanguage,
                                        onChangePreferredSubtitleLang = luminaViewModel::setPreferredSubtitleLanguage
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Movie / Series Detail Fullscreen Overlay
            if (detailOverlay != DetailOverlayState.None) {
                DetailOverlayScreen(
                    state = detailOverlay,
                    watchHistory = watchHistory,
                    favoriteKeys = favoriteKeys,
                    watchlistKeys = watchlistKeys,
                    watchedMovieKeys = watchedMovieKeys,
                    watchedEpisodeKeys = watchedEpisodeKeys,
                    onBack = luminaViewModel::dismissDetails,
                    onRetrySeries = luminaViewModel::openSeriesDetails,
                    onPlayMovie = luminaViewModel::playMovie,
                    onPlayEpisode = { series, ep, seasons ->
                        luminaViewModel.playSeriesEpisode(series, ep, seasons)
                    },
                    onPlayEpisodeFromStart = { series, ep, seasons ->
                        luminaViewModel.playSeriesEpisode(series, ep, seasons, fromStart = true)
                    },
                    onToggleMovieFavorite = { vod ->
                        luminaViewModel.toggleFavorite(
                            MediaContentType.MOVIE,
                            vod.streamId,
                            vod.name,
                            vod.categoryName,
                            vod.posterUrl,
                            vod.streamUrl
                        )
                    },
                    onToggleSeriesFavorite = { show ->
                        luminaViewModel.toggleFavorite(
                            MediaContentType.SERIES,
                            show.seriesId,
                            show.name,
                            show.categoryName,
                            show.posterUrl,
                            ""
                        )
                    },
                    onToggleMovieWatchlist = { vod ->
                        luminaViewModel.toggleWatchlist(
                            MediaContentType.MOVIE,
                            vod.streamId,
                            vod.name,
                            vod.categoryName,
                            vod.posterUrl,
                            vod.streamUrl
                        )
                    },
                    onToggleSeriesWatchlist = { show ->
                        luminaViewModel.toggleWatchlist(
                            MediaContentType.SERIES,
                            show.seriesId,
                            show.name,
                            show.categoryName,
                            show.posterUrl,
                            ""
                        )
                    },
                    onToggleMovieWatched = luminaViewModel::toggleMovieWatched,
                    onToggleEpisodeWatched = luminaViewModel::toggleEpisodeWatched
                )
            }

            // 3. Fullscreen Media3 Cinema Player Overlay
            val playback = activePlayback
            if (playback != null) {
                val favType = if (playback.contentType == MediaContentType.EPISODE) {
                    MediaContentType.SERIES
                } else {
                    playback.contentType
                }
                val favKey = if (playback.contentType == MediaContentType.EPISODE) {
                    playback.seriesId.ifBlank { playback.itemKey }
                } else {
                    playback.itemKey
                }
                LuminaPlayerScreen(
                    request = playback,
                    onSilenced = { isPlayerSilenced = it },
                    contextChannels = zapChannelList,
                    allLiveChannels = liveChannels,
                    hiddenChannels = hiddenLiveChannels,
                    favoriteKeys = favoriteKeys,
                    aspectRatioMode = aspectRatioPref,
                    isFavorite = favoriteCompositeKey(favType, favKey) in favoriteKeys,
                    findNowNext = { epgId -> luminaViewModel.findNowNextForChannel(epgId, epgByChannel) },
                    onChangeAspectRatio = luminaViewModel::setAspectRatio,
                    onToggleFavorite = {
                        luminaViewModel.toggleFavorite(
                            favType,
                            favKey,
                            playback.title,
                            playback.subtitle,
                            playback.posterUrl,
                            playback.streamUrl
                        )
                    },
                    onSelectChannel = { ch, contextList ->
                        luminaViewModel.playLiveChannel(ch, contextList)
                    },
                    onZapChannel = luminaViewModel::zapChannel,
                    zapPreview = zapPreview,
                    onPlayNextEpisode = luminaViewModel::playNextEpisode,
                    onOpenMultiView = { luminaViewModel.openMultiView() },
                    supportsCatchup = remember(liveChannels, playback) {
                        playback.contentType == MediaContentType.LIVE &&
                            !playback.isCatchup &&
                            luminaViewModel.channelById(playback.itemKey)?.tvArchive == true
                    },
                    onOpenCatchupArchive = {
                        luminaViewModel.openCatchupArchiveByStreamId(playback.itemKey)
                    },
                    bufferProfile = bufferProfilePref,
                    autoReconnectEnabled = autoReconnectPref,
                    matchRefreshRate = matchRefreshRatePref,
                    subtitleStyle = subtitleStylePref,
                    backupChannels = currentBackupChannels,
                    liveFixtures = matchCenterFixtures,
                    suggestedFixtureIds = suggestedMatchIds,
                    activeMatchFixture = activeMatchFixture,
                    activeMatchDetails = activeMatchDetails,
                    activeMatchDetailsLoading = activeMatchDetailsLoading,
                    antiSpoilerMode = antiSpoilerModePref,
                    onToggleAntiSpoilerMode = luminaViewModel::setAntiSpoilerMode,
                    onSwitchBackupChannel = luminaViewModel::switchToBackupChannel,
                    onSelectMatchForStats = luminaViewModel::selectActiveMatchForPlayer,
                    onRefreshMatchStats = luminaViewModel::refreshActiveMatchDetails,
                    onOpenParallelFixture = luminaViewModel::onFixtureWatchClicked,
                    shownFixtureWatchTarget = shownFixtureWatchTarget,
                    onWatchShownFixture = luminaViewModel::watchShownFixture,
                    onAddParallelToMultiView = luminaViewModel::addParallelMatchToMultiView,
                    previousChannel = previousLiveChannel,
                    onSwitchPreviousChannel = luminaViewModel::switchToPreviousChannel,
                    favoriteChannelOrder = favoriteChannelOrderPref,
                    quickZapFilter = quickZapFilterPref,
                    onChangeQuickZapFilter = luminaViewModel::setQuickZapFilter,
                    channelSchedulePrograms = remember(epgByChannel, playback.itemKey, playback.epgChannelId) {
                        epgByChannel[playback.itemKey]?.takeIf { it.isNotEmpty() }
                            ?: epgByChannel[playback.epgChannelId]?.takeIf { playback.epgChannelId.isNotBlank() && it.isNotEmpty() }
                            ?: emptyList()
                    },
                    scheduledReminderKeys = scheduledReminderKeys,
                    onPlayCatchupProgram = { prog ->
                        val activeCh = luminaViewModel.channelById(playback.itemKey)
                        if (activeCh != null) {
                            luminaViewModel.playCatchupProgram(activeCh, prog)
                        }
                    },
                    onToggleProgramReminder = { prog ->
                        val activeCh = luminaViewModel.channelById(playback.itemKey)
                        if (activeCh != null) {
                            requestOrToggleMatchReminder(activeCh, prog)
                        }
                    },
                    onStartOverCurrentProgram = luminaViewModel::playStartOverForActiveChannel,
                    onSendToTv = { pos, casting -> luminaViewModel.sendToTv(playback, pos, casting) },
                    onResumeLiveFromPause = luminaViewModel::resumeLiveFromPause,
                    onReturnToLive = luminaViewModel::returnToLive,
                    recordingKeys = recordingKeys,
                    onToggleRecording = { prog ->
                        luminaViewModel.channelById(playback.itemKey)
                            ?.let { luminaViewModel.toggleRecording(it, prog) }
                    },
                    preferredAudioLang = preferredAudioLangPref,
                    preferredSubtitleLang = preferredSubtitleLangPref,
                    activeGoalAlert = activeGoalAlert,
                    onDismissGoalAlert = luminaViewModel::dismissGoalAlert,
                    onWatchGoal = luminaViewModel::watchGoalFromAlert,
                    breakUi = breakUi,
                    onStartBreak = luminaViewModel::startBreak,
                    onReturnFromBreak = luminaViewModel::returnFromBreakNow,
                    onCancelBreak = luminaViewModel::cancelBreak,
                    halfTimeOffer = halfTimeOffer,
                    onAcceptHalfTimeOffer = luminaViewModel::acceptHalfTimeOffer,
                    onDismissHalfTimeOffer = luminaViewModel::dismissHalfTimeOffer,
                    recapOffer = recapOffer,
                    onRecapOfferShown = luminaViewModel::onRecapOfferShown,
                    onAcceptRecapOffer = luminaViewModel::acceptRecapOffer,
                    onDismissRecapOffer = luminaViewModel::dismissRecapOffer,
                    holdOffers = reminderCardShowing,
                    onSaveProgress = luminaViewModel::savePlaybackProgress,
                    onClose = luminaViewModel::closePlayer
                )
            }

            // 4. Multi-View Split-Screen Live Player Overlay (2 or 4 channels)
            if (multiViewChannels.size >= 2) {
                MultiViewPlayerScreen(
                    channels = multiViewChannels,
                    onSilenced = { isPlayerSilenced = it },
                    allChannels = liveChannels,
                    onReplaceChannel = luminaViewModel::setMultiViewSlot,
                    onChangeSlotCount = luminaViewModel::setMultiViewSlotCount,
                    onPromoteToFullscreen = luminaViewModel::promoteMultiViewChannel,
                    onClose = luminaViewModel::closeMultiView
                )
            }

            // 4b. "מה פספסתי?": a match's big moments from the archive
            matchRecap?.let { recap ->
                androidx.compose.runtime.key(recap.id) { MatchRecapScreen(
                    recap = recap,
                    clipUrl = { luminaViewModel.recapClipUrl(recap, it) },
                    onMark = luminaViewModel::markRecapMoment,
                    readClock = luminaViewModel::readRecapClock,
                    onFinish = luminaViewModel::finishMatchRecap,
                    onSilenced = { isPlayerSilenced = it },
                    onClose = luminaViewModel::closeMatchRecap
                ) }
            }

            // In-app update prompt (waits while a player is open)
            AppUpdateHost(suppressAutoPrompt = activePlayback != null || multiViewChannels.size >= 2 || matchRecap != null)

            // Reminders: a notification tap opens its channel; an alarm while the app is open shows
            // a card, and at the start time switches to the channel after a short countdown.
            val watchNextKey by com.example.data.tv.WatchNextEvents.resumeKey.collectAsStateWithLifecycle()
            LaunchedEffect(watchNextKey) {
                val key = watchNextKey ?: return@LaunchedEffect
                com.example.data.tv.WatchNextEvents.consume()
                luminaViewModel.resumeHistoryItemByKey(key)
            }
            // Only the screen in front: an older one, still in picture-in-picture, must not take it.
            val shortcut by AppShortcutEvents.pending.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
            LaunchedEffect(shortcut) {
                val chosen = shortcut ?: return@LaunchedEffect
                luminaViewModel.onShortcutOpened()
                AppShortcutEvents.consume()
                when (chosen) {
                    AppShortcut.LAST_CHANNEL -> luminaViewModel.playLastChannel()
                    AppShortcut.FOOTBALL -> {
                        showFootballCenter = true
                        luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true)
                    }
                    AppShortcut.SEARCH -> currentTab = LuminaTab.SEARCH
                }
            }
            val reminderLaunchTarget by ReminderEvents.launchTarget.collectAsStateWithLifecycle()
            LaunchedEffect(reminderLaunchTarget) {
                if (reminderLaunchTarget != null) {
                    ReminderEvents.consumeLaunchTarget()?.let(luminaViewModel::openReminderFromNotification)
                }
            }
            val openFootball by com.example.widget.FootballLaunch.requested.collectAsStateWithLifecycle()
            LaunchedEffect(openFootball) {
                if (openFootball) {
                    luminaViewModel.onShortcutOpened()
                    com.example.widget.FootballLaunch.consume()
                    showFootballCenter = true
                    luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true)
                }
            }
            // The home-screen widget draws from what was loaded here; a TV has no widgets.
            val widgetContext = LocalContext.current.applicationContext
            LaunchedEffect(footballFixtures, todayFootballFixtures, fixtureBroadcasters, followedTeamsPref) {
                if (!isHardwareTv) {
                    com.example.widget.NextMatchWidget.publish(
                        widgetContext, todayFootballFixtures + footballFixtures, fixtureBroadcasters
                    )
                }
            }
            val dueReminder by ReminderEvents.due.collectAsStateWithLifecycle()
            dueReminder?.let { reminder ->
                val alreadyWatching = activePlayback?.itemKey == reminder.streamId
                if (alreadyWatching || !ReminderEvents.isFresh(reminder, System.currentTimeMillis())) {
                    LaunchedEffect(reminder) { ReminderEvents.clearDue() }
                } else {
                    ReminderCardHost(
                        reminder = reminder,
                        // Never beside the return card: whichever came first is answered first.
                        held = breakReturning,
                        onShowingChange = { reminderCardShowing = it },
                        onWatchNow = {
                            ReminderEvents.clearDue()
                            luminaViewModel.openReminderFromNotification(reminder)
                        },
                        onCancel = ReminderEvents::clearDue,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 24.dp, start = 16.dp, end = 16.dp)
                    )
                }
            }

            // "הפסקה" is over: a ten second card, then back to the channel. In picture-in-picture
            // there is no room to answer, so it just returns.
            if (breakReturning && !com.example.ui.components.LocalIsInPipMode.current) {
                BreakReturnCard(
                    state = breakUi,
                    findNowTitle = { home ->
                        luminaViewModel.findNowNextForChannel(home.streamId, epgByChannel, fallbackKey = home.epgChannelId)
                            .current?.title
                    },
                    onReturnNow = luminaViewModel::returnFromBreakNow,
                    onStay = luminaViewModel::cancelBreak,
                    // Split screen has its own focus and nothing to give it back: OK stays its key.
                    takesFocus = multiViewChannels.isEmpty() && matchRecap == null,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(top = 24.dp, start = 16.dp, end = 16.dp)
                )
            }

            // 5. Cloud-Synced Category Manager Dialog
            if (showCategoryManager) {
                CategoryManagerDialog(
                    allCategories = allCatalogCategories,
                    pinnedCategories = pinnedCategories,
                    hiddenCategories = hiddenCategories,
                    onTogglePin = luminaViewModel::togglePinCategory,
                    onToggleHide = luminaViewModel::toggleHideCategory,
                    onResetAll = luminaViewModel::resetCategoryPreferences,
                    onDismiss = { showCategoryManager = false }
                )
            }

            if (showHiddenChannels) {
                HiddenChannelsDialog(
                    channels = hiddenChannels,
                    onRestore = { luminaViewModel.restoreHiddenChannel(it) },
                    onRestoreAll = { luminaViewModel.restoreHiddenChannel(null) },
                    onDismiss = { showHiddenChannels = false }
                )
            }

            // 5b. Catch-Up Archive Picker Dialog
            if (catchupDialogState != CatchupDialogState.None) {
                CatchupArchiveDialog(
                    state = catchupDialogState,
                    onPlayProgram = luminaViewModel::playCatchupProgram,
                    onPlayManualOffset = { ch, hours ->
                        luminaViewModel.playManualCatchupOffset(ch, hours)
                    },
                    onDismiss = luminaViewModel::dismissCatchupArchive
                )
            }

            // 5c. Football & Sports Match Center Modal
            if (showFootballCenter) {
                // Look up the channels of live and soon-starting matches while the hub is open
                // (again when the day's fixtures or the catalog arrive), so a press plays at once.
                LaunchedEffect(footballFixtures, liveChannels) {
                    luminaViewModel.prefetchHubWatchTargets()
                }
                DisposableEffect(Unit) {
                    onDispose {
                        luminaViewModel.cancelHubWatchPrefetch()
                        footballCenterNotice = null
                    }
                }
                FootballCenterDialog(
                    sportsHub = sportsHub,
                    fixtures = footballFixtures,
                    fixturesLoading = footballLoading,
                    dayOffset = footballDayOffset,
                    followedLeagues = followedLeaguesPref,
                    followedTeams = followedTeamsPref,
                    antiSpoilerMode = antiSpoilerModePref,
                    preferIsraeliStreams = preferIsraeliStreamsPref,
                    scheduledReminderKeys = scheduledReminderKeys,
                    onSelectDayOffset = { luminaViewModel.refreshFootballFixtures(it, userInitiated = true) },
                    onRefreshFixtures = { luminaViewModel.refreshFootballFixtures(footballDayOffset, userInitiated = true) },
                    onToggleLeague = luminaViewModel::toggleFollowedLeague,
                    onToggleTeam = luminaViewModel::toggleFollowedTeam,
                    onSetAntiSpoilerMode = luminaViewModel::setAntiSpoilerMode,
                    onSetPreferIsraeliStreams = luminaViewModel::setPreferIsraeliStreams,
                    onWatchFixture = { fx ->
                        showFootballCenter = false
                        luminaViewModel.onFixtureWatchClicked(fx)
                    },
                    onWatchFromKickoff = { fx ->
                        showFootballCenter = false
                        luminaViewModel.watchFixtureFromKickoff(fx)
                    },
                    onMatchRecap = { fx, asIfMinute ->
                        showFootballCenter = false
                        luminaViewModel.startMatchRecap(fx, asIfMinute)
                    },
                    onToggleFixtureReminder = ::requestOrToggleFixtureReminder,
                    onPlayChannel = { ch, sportsList ->
                        luminaViewModel.playLiveChannel(ch, sportsList)
                    },
                    onOpenSportsMultiView = luminaViewModel::openSportsMultiView,
                    onDismiss = { showFootballCenter = false },
                    fixtureBroadcasters = fixtureBroadcasters,
                    notice = footballCenterNotice,
                    loadUpcoming = luminaViewModel::loadUpcomingFixtures,
                    pickedTab = footballTab,
                    onPickTab = { footballTab = it }
                )
            }

            // 5d. Ranked Football Stream Picker Dialog (when a match has multiple candidate streams)
            val streamPicker = pendingStreamPicker
            if (streamPicker != null) {
                MatchStreamPickerDialog(
                    resolution = streamPicker,
                    onSelectChannel = { ch ->
                        luminaViewModel.playFixtureOnChannel(streamPicker.fixture, ch, streamPicker, pickedByHand = true)
                    },
                    onDismiss = luminaViewModel::dismissStreamPicker
                )
            }

            archivePick?.let { pick ->
                MatchStreamPickerDialog(
                    resolution = pick.resolution,
                    onSelectChannel = luminaViewModel::onArchiveChannelPicked,
                    onDismiss = { luminaViewModel.onArchiveChannelPicked(null) },
                    fromArchive = true
                )
            }

            // 5e. Shared Full 24h Channel Schedule Dialog (accessible from Live TV, Search, Quick Menu)
            scheduleDialogChannel?.let { ch ->
                val chPrograms = remember(epgByChannel, ch.streamId, ch.epgChannelId) {
                    epgByChannel[ch.streamId]?.takeIf { it.isNotEmpty() }
                        ?: epgByChannel[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
                        ?: emptyList()
                }
                ChannelScheduleDialog(
                    channel = ch,
                    programs = chPrograms,
                    scheduledReminderKeys = scheduledReminderKeys,
                    onPlayLive = { luminaViewModel.playLiveChannel(ch) },
                    onPlayCatchup = { prog -> luminaViewModel.playCatchupProgram(ch, prog) },
                    onToggleReminder = { prog -> requestOrToggleMatchReminder(ch, prog) },
                    onDismiss = { scheduleDialogChannel = null },
                    recordingKeys = recordingKeys,
                    onToggleRecording = { prog -> luminaViewModel.toggleRecording(ch, prog) }
                )
            }

            // 5f. Shared Long-Press / TV-Menu Quick Actions Dialog (accessible from Home, Live TV, Search)
            quickActionsChannel?.let { ch ->
                ChannelQuickActionsDialog(
                    channel = ch,
                    nowNext = luminaViewModel.findNowNextForChannel(
                        epgChannelId = ch.streamId,
                        epgMap = epgByChannel,
                        fallbackKey = ch.epgChannelId
                    ),
                    isFavorite = favoriteCompositeKey(MediaContentType.LIVE, ch.streamId) in favoriteKeys,
                    canMultiView = liveChannels.size >= 2,
                    onWatchLive = { luminaViewModel.playLiveChannel(ch) },
                    onOpenSchedule = { scheduleDialogChannel = ch },
                    onOpenArchive = { luminaViewModel.openCatchupArchive(ch) },
                    onToggleFavorite = {
                        luminaViewModel.toggleFavorite(
                            MediaContentType.LIVE,
                            ch.streamId,
                            ch.name,
                            ch.categoryName,
                            ch.logoUrl,
                            ch.streamUrl
                        )
                    },
                    onOpenMultiView = { luminaViewModel.openMultiView(ch) },
                    onHide = {
                        lastHiddenChannelId = ch.streamId
                        luminaViewModel.hideChannel(ch)
                        // Home has no single list to stay in: back to its first button.
                        if (currentTab == LuminaTab.HOME) restoreFocusToken++
                    },
                    onDismiss = { quickActionsChannel = null }
                )
            }

            // 5g. My Scheduled Reminders Central Dialog
            if (showMyReminders) {
                MyRemindersDialog(
                    reminders = scheduledReminders,
                    onWatchNow = luminaViewModel::openReminderTarget,
                    onCancelReminder = { record ->
                        luminaViewModel.cancelReminderByKey(context, record)
                    },
                    onDismiss = { showMyReminders = false }
                )
            }

            // 5h. The bell was pressed while notifications are blocked. After the dialogs that have bells.
            if (showNotificationsOff) {
                NotificationsOffDialog(
                    onOpenSettings = {
                        showNotificationsOff = false
                        if (!NotificationAccess.openSettings(context)) {
                            luminaViewModel.showStatus("לא נמצא מסך הגדרות במכשיר הזה.")
                        }
                    },
                    onDismiss = { showNotificationsOff = false }
                )
            }

            // 6. Add / Edit IPTV Provider Modal
            if (showProviderDialog) {
                ProviderSetupDialog(
                    initialProfile = editingProvider,
                    onDismiss = { showProviderDialog = false },
                    onSubmit = { name, type, serverUrl, username, password, epgUrl, localUri, editingId, skipCheck, onResult ->
                        luminaViewModel.addOrUpdateProvider(
                            name = name,
                            type = type,
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            epgUrl = epgUrl,
                            localFileUri = localUri,
                            editingId = editingId,
                            skipCheck = skipCheck,
                            onComplete = onResult
                        )
                    }
                )
            }
        }
        }
    }
}

@Composable
internal fun PhoneTopBrandBar(
    activeProviderName: String?,
    scheduledRemindersCount: Int,
    onRemindersClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_icon_lumina_1796849843762),
                contentDescription = "Lumina TV",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column {
                Text(
                    text = "Lumina TV",
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumText
                )
                if (!activeProviderName.isNullOrBlank()) {
                    Text(
                        text = activeProviderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onRemindersClick,
                modifier = Modifier
                    .testTag("top_reminders_button")
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (scheduledRemindersCount > 0) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.NotificationsNone
                        },
                        contentDescription = "התזכורות שלי",
                        tint = PlatinumText
                    )
                    if (scheduledRemindersCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(CinemaGold)
                        )
                    }
                }
            }
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .testTag("top_search_button")
                    .size(48.dp)
            ) {
                Icon(Icons.Filled.Search, contentDescription = "חיפוש", tint = PlatinumText)
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .testTag("top_settings_button")
                    .size(48.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "הגדרות", tint = PlatinumText)
            }
        }
    }
}

@Composable
internal fun LuminaBottomNavigationBar(
    currentTab: LuminaTab,
    onSelectTab: (LuminaTab) -> Unit,
    hiddenTabs: Set<LuminaTab> = emptySet()
) {
    val primaryTabs = listOf(LuminaTab.HOME, LuminaTab.LIVE, LuminaTab.MOVIES, LuminaTab.SERIES) - hiddenTabs
    NavigationBar(
        containerColor = ObsidianSurface.copy(alpha = 0.96f),
        contentColor = PlatinumText,
        tonalElevation = 8.dp,
        modifier = Modifier
            .border(width = 0.5.dp, color = ObsidianGlassBorder)
            .navigationBarsPadding()
    ) {
        primaryTabs.forEach { tab ->
            val selected = currentTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.labelHe
                    )
                },
                label = {
                    Text(
                        text = tab.labelHe,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = SlateMutedText,
                    unselectedTextColor = SlateMutedText
                ),
                modifier = Modifier.testTag(tab.tag)
            )
        }
    }
}

@Composable
internal fun LuminaSideNavigationRail(
    currentTab: LuminaTab,
    isTvMode: Boolean,
    onSelectTab: (LuminaTab) -> Unit,
    hiddenTabs: Set<LuminaTab> = emptySet()
) {
    val railWidth = if (isTvMode) 210.dp else 92.dp
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(railWidth)
            .background(ObsidianSurface)
            .border(width = 1.dp, color = ObsidianGlassBorder)
            .padding(
                horizontal = if (isTvMode) 18.dp else 10.dp,
                vertical = if (isTvMode) 28.dp else 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = if (isTvMode) Alignment.Start else Alignment.CenterHorizontally
    ) {
        // Brand Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_icon_lumina_1796849843762),
                contentDescription = "Lumina TV",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            if (isTvMode) {
                Text(
                    text = "Lumina TV",
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumText
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LuminaTab.entries.filter { it !in hiddenTabs }.forEach { tab ->
            val selected = currentTab == tab
            var focused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .testTag(tab.tag)
                    .fillMaxWidth()
                    .height(50.dp)
                    .onFocusChanged { focused = it.hasFocus }
                    // One look for "selected" (filled pill) and one for "focused"
                    // (white ring + light fill). No zoom or shadow: on TV they drew a
                    // dark, mis-sized box inside the ring.
                    .luminaInteractive(
                        shape = RoundedCornerShape(14.dp),
                        tvScale = 1f,
                        onClick = { onSelectTab(tab) }
                    )
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isTvMode) Arrangement.spacedBy(14.dp) else Arrangement.Center
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.labelHe,
                    tint = when {
                        selected -> MaterialTheme.colorScheme.primary
                        focused -> PlatinumText
                        else -> SlateMutedText
                    },
                    modifier = Modifier.size(24.dp)
                )
                if (isTvMode) {
                    Text(
                        text = tab.labelHe,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected || focused) PlatinumText else SlateMutedText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private const val EXIT_CONFIRM_WINDOW_MS = 2_500L

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

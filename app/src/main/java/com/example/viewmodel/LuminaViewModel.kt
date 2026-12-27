package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.diagnostics.CrashLog
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.FavoriteItem
import com.example.data.cloud.FavoritesSnapshot
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.cloud.WatchProgress
import com.example.data.cloud.RemoteCommands
import com.example.data.sync.MorningSummary
import com.example.data.tv.AndroidWatchNextPublisher
import com.example.data.tv.WatchNextItem
import com.example.data.tv.WatchNextPublisher
import com.example.data.football.FootballApiClient
import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.widget.NextMatchDays
import com.example.widget.FootballLaunch
import com.example.widget.NextMatchStore
import com.example.widget.NextMatchWidget
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.data.football.FootballMatchDetails
import com.example.data.football.HighlightlyUsage
import com.example.data.cloud.HighlightlyKeySync
import com.example.data.cloud.HighlightlyKeySyncAction
import com.example.data.football.QuotaUse
import com.example.data.football.ReminderFixture
import com.example.data.local.ProviderCleanup
import com.example.data.local.StreamQualityMemory
import com.example.data.iptv.ReminderEvents
import com.example.data.iptv.ProviderCheck
import com.example.data.iptv.ProviderRefusedException
import com.example.data.iptv.SyncErrorText
import com.example.data.football.MatchDetection
import com.example.data.football.ClockReading
import com.example.data.football.MatchClockClient
import com.example.data.football.MatchRecap
import com.example.data.football.MatchStreamMatcher
import com.example.data.football.RankedStreamCandidate
import com.example.data.football.RecapClip
import com.example.data.football.RecapSource
import com.example.data.football.RecapTiming
import com.example.data.football.FixtureWatchTarget
import com.example.data.football.FixtureWatchTargets
import com.example.data.football.MatchStreamResolution
import com.example.data.iptv.ChannelNameCleaner
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.MemoryBudget
import com.example.data.iptv.IsraeliChannelDictionary
import com.example.data.iptv.MatchReminderManager
import com.example.data.iptv.SeriesDetails
import com.example.data.iptv.SeriesEpisode
import com.example.data.iptv.SportsHubData
import com.example.data.iptv.SportsMatchDetector
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.VodDetails
import com.example.data.iptv.XtreamAccountInfo
import com.example.data.iptv.XtreamClient
import com.example.data.local.AspectRatioMode
import com.example.data.local.AutoSyncInterval
import com.example.data.local.BufferProfile
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.data.local.DisplayModePreference
import com.example.data.local.HiddenChannel
import com.example.data.local.HiddenChannelSet
import com.example.data.local.LuminaDatabase
import com.example.data.local.PreferredLanguagePref
import com.example.data.local.PreferencesRepository
import com.example.ui.AppShortcutEvents
import com.example.data.local.ScheduledReminderRecord
import com.example.data.local.SubtitleColorPref
import com.example.data.local.SubtitleSizePref
import com.example.data.local.SubtitleStylePrefs
import com.example.data.sync.BackgroundSyncScheduler
import com.example.data.sync.CatalogSync
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.data.football.MatchIdentity
import com.example.data.football.isFor
import com.example.data.iptv.AutoReminders
import com.example.data.iptv.M3uParser
import com.example.data.iptv.M3uKeyMigration
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

fun favoriteCompositeKey(contentType: MediaContentType, itemKey: String): String =
    "${contentType.name}::$itemKey"

fun favoriteCompositeKey(contentTypeRaw: String, itemKey: String): String =
    "${contentTypeRaw}::$itemKey"

data class NextEpisodeInfo(
    val series: CachedSeriesEntity,
    val episode: SeriesEpisode,
    val allSeasons: Map<Int, List<SeriesEpisode>>
)

data class PlaybackRequest(
    val playlistId: String,
    val itemKey: String,
    val contentType: MediaContentType,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val streamUrl: String,
    val startPositionMs: Long = 0L,
    val epgChannelId: String = "",
    val seriesId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val isCatchup: Boolean = false,
    val nextEpisode: NextEpisodeInfo? = null
) {
    /** The same thing playing, whatever was added to the request since (e.g. the next episode). */
    fun isSameItemAs(other: PlaybackRequest?): Boolean =
        other != null && playlistId == other.playlistId && contentType == other.contentType && itemKey == other.itemKey
}

data class EpgNowNext(
    val current: CachedEpgEntity?,
    val next: CachedEpgEntity?
) {
    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float {
        val cur = current ?: return 0f
        val span = (cur.endTimeMs - cur.startTimeMs).coerceAtLeast(1L)
        return ((nowMs - cur.startTimeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}

data class EpgSearchHit(
    val channel: CachedChannelEntity,
    val program: CachedEpgEntity,
    val isLiveNow: Boolean
)

data class LiveGoalAlert(
    val fixture: FootballFixture,
    val scoringTeam: String,
    val scoreText: String,
    /** Archive start just before the goal, for "watch the goal"; 0 when unknown. */
    val replayFromMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

/** What happened to a provider sent from the add/edit dialog. */
sealed interface ProviderSaveResult {
    data object Saved : ProviderSaveResult
    /** Nothing was saved. [canSaveAnyway]: the login couldn't be checked, but it wasn't refused either. */
    data class NotSaved(val message: String, val canSaveAnyway: Boolean) : ProviderSaveResult
}

sealed interface DetailOverlayState {
    data object None : DetailOverlayState
    data class Loading(val title: String, val itemUid: String) : DetailOverlayState
    data class Movie(val vod: CachedVodEntity, val details: VodDetails) : DetailOverlayState
    data class Series(val series: CachedSeriesEntity, val details: SeriesDetails) : DetailOverlayState
    /** [series]: the page to load again on "try again". */
    data class Error(val message: String, val series: CachedSeriesEntity? = null) : DetailOverlayState
}

sealed interface CatchupDialogState {
    data object None : CatchupDialogState
    data class Loading(val channel: CachedChannelEntity) : CatchupDialogState
    data class Ready(
        val channel: CachedChannelEntity,
        val programs: List<CachedEpgEntity>
    ) : CatchupDialogState
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class LuminaViewModel(
    private val currentUserId: String,
    private val cloudRepo: CloudSyncRepository,
    val catalogRepo: IptvCatalogRepository,
    private val prefsRepo: PreferencesRepository,
    /** Sets and cancels alarms for auto reminders. */
    private val reminderAlarms: AutoReminders.Alarms = AutoReminders.Alarms.None,
    /** Android TV home screen "continue watching" row. */
    private val watchNext: WatchNextPublisher = WatchNextPublisher.None,
    /** Turns the morning summary job on or off. */
    private val applyMorningSummary: suspend (Boolean) -> Unit = {},
    /** The home-screen widget: whether one is placed, and matches loaded outside the screens. */
    private val widgetPlaced: () -> Boolean = { false },
    private val publishToWidget: suspend (List<FootballFixture>) -> Unit = {},
    private val widgetDaysLog: NextMatchDays.Log = NextMatchDays.Log.None,
    private val forgetWidgetChannels: suspend () -> Unit = {},
    /** Applies the background-sync setting to WorkManager (interval, Wi-Fi only, last sync time). */
    private val scheduleBackgroundSync: (AutoSyncInterval, Boolean, Long) -> Unit = { _, _, _ -> }
) : ViewModel() {

    /**
     * viewModelScope plus a last-resort handler: an unexpected error in one background job (a
     * network timeout, a bad server reply, a full disk) is logged and the app keeps running,
     * instead of the whole app closing. Every launch in this class goes through it.
     */
    private val safeScope = CoroutineScope(
        viewModelScope.coroutineContext + CoroutineExceptionHandler { _, error ->
            CrashLog.recordNonFatal(error, "LuminaViewModel")
        }
    )

    companion object {
        private const val TAG = "LuminaViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
        private const val CATALOG_WAIT_MS = 30_000L
        private const val GUIDE_WAIT_MS = 5_000L
        private const val REMINDER_FIXTURE_WAIT_MS = 8_000L
        private const val PROFILE_WAIT_MS = 5_000L
        private const val PROVIDER_DELETE_WAIT_MS = 4_000L
        private const val PLAYLISTS_READ_WAIT_MS = 15_000L
        private const val CAST_HANDOVER_MS = 20_000L
        private const val ZAP_SETTLE_MS = 400L
        private const val CLOUD_OUTAGE_MESSAGE = "אין חיבור לחשבון כרגע. מנסה שוב ברקע..."
        private const val SEARCHING_BROADCAST_MESSAGE = "מאתר את השידור של המשחק…"
        private const val WATCH_LOOKUP_TTL_MS = 5L * 60_000L
        private const val GOAL_POLL_INTERVAL_MS = 20_000L
        /** Waits between the looks for a missed match: past a zap, then for a guide or an archive that is late. */
        private val RECAP_OFFER_LOOKS_MS = listOf(3_000L, 20_000L, 60_000L, 90_000L)
        private const val HALF_TIME_OFFER_WINDOW_MS = 9L * 60_000L
        /** A goal replay still applies when the channel is picked from the list within this time. */
        private const val RECAP_REFRESH_WAIT_MS = 6_000L
        private const val TOO_RECENT_MOMENT_MESSAGE = "היה רגע גדול ממש עכשיו, והוא עוד לא בארכיון."
        private const val GOAL_REPLAY_PICK_WINDOW_MS = 2L * 60_000L
        private const val EPG_WINDOW_REFRESH_MS = 30L * 60_000L
        private const val CURRENT_EPG_PARSER_VERSION = 2
        private const val BACKGROUND_SYNC_RUNNING_MESSAGE = "סנכרון כבר רץ ברקע. הנתונים יתעדכנו כשיסתיים."

        fun create(context: Context, databaseId: String, currentUserId: String): LuminaViewModel {
            val appCtx = context.applicationContext
            val db = FirebaseFirestore.getInstance(databaseId)
            val cloudRepo = CloudSyncRepository(db)
            val localDb = LuminaDatabase.getInstance(appCtx)
            val catalogRepo = IptvCatalogRepository(appCtx, localDb.iptvDao())
            val prefsRepo = PreferencesRepository(appCtx)
            val alarms = object : AutoReminders.Alarms {
                override fun canNotify(): Boolean =
                    androidx.core.app.NotificationManagerCompat.from(appCtx).areNotificationsEnabled()
                override fun schedule(candidate: AutoReminders.Candidate): Boolean =
                    MatchReminderManager.scheduleReminder(
                        appCtx, candidate.channelName, candidate.title, candidate.streamId, candidate.startMs
                    )
                override fun cancel(key: String) = MatchReminderManager.cancelReminder(appCtx, key)
            }
            val watchNext = AndroidWatchNextPublisher.createIfTv(appCtx)
            val morning: suspend (Boolean) -> Unit = { on -> MorningSummary.apply(appCtx, on) }
            return LuminaViewModel(
                currentUserId, cloudRepo, catalogRepo, prefsRepo, alarms, watchNext, morning,
                widgetPlaced = { NextMatchWidget.isPlaced(appCtx) },
                publishToWidget = { NextMatchWidget.publish(appCtx, it, emptyMap()) },
                widgetDaysLog = NextMatchStore.daysLog(appCtx),
                forgetWidgetChannels = { NextMatchWidget.forgetChannels(appCtx) }
            ) { interval, wifiOnly, lastSyncMs ->
                BackgroundSyncScheduler.apply(appCtx, interval, wifiOnly, lastSyncMs)
            }
        }
    }

    private val providerCleanup = ProviderCleanup(catalogRepo, prefsRepo, reminderAlarms::cancel, watchNext)

    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    private val _accountInfo = MutableStateFlow<XtreamAccountInfo?>(null)
    val accountInfo: StateFlow<XtreamAccountInfo?> = _accountInfo.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    private val _detailOverlay = MutableStateFlow<DetailOverlayState>(DetailOverlayState.None)
    val detailOverlay: StateFlow<DetailOverlayState> = _detailOverlay.asStateFlow()

    private val _catchupDialogState = MutableStateFlow<CatchupDialogState>(CatchupDialogState.None)
    val catchupDialogState: StateFlow<CatchupDialogState> = _catchupDialogState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _optimisticFavorites = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val _optimisticWatchlist = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    /** By playlist id, then stream id: two providers can use the same stream id for different channels. */
    private val _shortEpgByPlaylist = MutableStateFlow<Map<String, Map<String, List<CachedEpgEntity>>>>(emptyMap())
    private val _zapContextChannels = MutableStateFlow<List<CachedChannelEntity>?>(null)
    /** Set while a backup source plays in place of the chosen channel; see [ZapNavigator.next]. */
    private var zapAnchor: ZapAnchor? = null
    private val previousChannel = PreviousChannel()
    private val _multiViewChannels = MutableStateFlow<List<CachedChannelEntity>>(emptyList())
    val multiViewChannels: StateFlow<List<CachedChannelEntity>> = _multiViewChannels.asStateFlow()

    private val multiViewReturn = MultiViewReturn()

    private val _matchRecap = MutableStateFlow<RecapPlayback?>(null)
    /** "מה פספסתי?" while it plays; it has a player of its own. */
    val matchRecap: StateFlow<RecapPlayback?> = _matchRecap.asStateFlow()
    private var recapJob: Job? = null
    // Main thread only. Declared before init, like the break below.
    private val recapOffers = RecapOffers()
    private val appOnScreen = MutableStateFlow(true)
    private val _recapOffer = MutableStateFlow<RecapOffer?>(null)
    /** Joined a match late: the player offers "מה פספסתי?". */
    val recapOffer: StateFlow<RecapOffer?> = _recapOffer.asStateFlow()

    private val _activeGoalAlert = MutableStateFlow<LiveGoalAlert?>(null)
    val activeGoalAlert: StateFlow<LiveGoalAlert?> = _activeGoalAlert.asStateFlow()
    private var lastKnownFixtureScores: Map<String, com.example.data.football.GoalAlerts.Reading> = emptyMap()

    /** "Watch the goal" pressed on a goal alert: the match and where its archive replay starts. */
    private data class PendingGoalReplay(val eventId: String, val replayFromMs: Long, val atMs: Long)
    @Volatile private var pendingGoalReplay: PendingGoalReplay? = null

    // "הפסקה": leave a channel for the ads or half-time and be brought back. Main thread only.
    // Declared before init, whose first coroutine already reads it.
    private val matchBreak = MatchBreak()
    private val halfTimeTracker = com.example.data.football.HalfTimeTracker()
    /** The zap list and backup anchor of the channel left, restored on return. */
    private var breakZapContext: List<CachedChannelEntity>? = null
    private var breakZapAnchor: ZapAnchor? = null
    private var breakPollJob: Job? = null
    private var breakOnScreen = false
    private val offeredHalfTimes = HashSet<String>()
    private val _breakUi = MutableStateFlow<BreakUi?>(null)
    /** The running break, once a second; null when there is none. */
    val breakUi: StateFlow<BreakUi?> = _breakUi.asStateFlow()
    private val _halfTimeOffer = MutableStateFlow<HalfTimeOffer?>(null)
    val halfTimeOffer: StateFlow<HalfTimeOffer?> = _halfTimeOffer.asStateFlow()

    val displayModePref: StateFlow<DisplayModePreference> = prefsRepo.displayMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DisplayModePreference.AUTO)

    val aspectRatioPref: StateFlow<AspectRatioMode> = prefsRepo.aspectRatio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AspectRatioMode.FIT)

    val quickZapFilterPref: StateFlow<String> = prefsRepo.quickZapFilter
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val cleanChannelNamesPref: StateFlow<Boolean> = prefsRepo.cleanChannelNames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val hebrewChannelNamesPref: StateFlow<Boolean> = prefsRepo.hebrewChannelNames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val autoIsraeliEpgPref: StateFlow<Boolean> = prefsRepo.autoIsraeliEpg
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    /** A weak device (small app heap), where "live TV only" is suggested in settings. */
    val isLowMemoryDevice: Boolean get() = catalogRepo.memoryBudget == MemoryBudget.LOW

    /** "Live TV only" on this device: movies and series are not loaded, kept or shown. */
    val liveOnlyModePref: StateFlow<Boolean> = prefsRepo.liveOnlyMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val liveChannelGridModePref: StateFlow<Boolean> = prefsRepo.liveChannelGridMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val autoSyncIntervalPref: StateFlow<AutoSyncInterval> = prefsRepo.autoSyncInterval
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AutoSyncInterval.MANUAL)

    val autoSyncWifiOnlyPref: StateFlow<Boolean> = prefsRepo.autoSyncWifiOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val lastLocalSyncMsPref: StateFlow<Long> = prefsRepo.lastLocalSyncMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0L)

    val bufferProfilePref: StateFlow<BufferProfile> = prefsRepo.bufferProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BufferProfile.BALANCED)

    val matchRefreshRatePref: StateFlow<Boolean> = prefsRepo.matchRefreshRate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val autoReconnectPref: StateFlow<Boolean> = prefsRepo.autoReconnect
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val autoPlayLastChannelPref: StateFlow<Boolean> = prefsRepo.autoPlayLastChannel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val subtitleStylePref: StateFlow<SubtitleStylePrefs> = prefsRepo.subtitleStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SubtitleStylePrefs())

    val epgTimeOffsetMinutesPref: StateFlow<Int> = prefsRepo.epgTimeOffsetMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val extraEpgUrlPref: StateFlow<String> = prefsRepo.extraEpgUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val lastEpgSourcesPref: StateFlow<String> = prefsRepo.lastEpgSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    private val localFavoriteChannelOrderPref: StateFlow<List<String>> = prefsRepo.favoriteChannelOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val preferredAudioLangPref: StateFlow<PreferredLanguagePref> = prefsRepo.preferredAudioLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PreferredLanguagePref.AUTO)

    val preferredSubtitleLangPref: StateFlow<PreferredLanguagePref> = prefsRepo.preferredSubtitleLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PreferredLanguagePref.AUTO)

    val scheduledReminders: StateFlow<List<ScheduledReminderRecord>> = prefsRepo.scheduledReminderRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- FOOTBALL MATCHDAY HUB, LIVE STATS & BACKUP STREAMS ---

    /** The viewer's Highlightly key (Israeli Premier League live data), read on every call. */
    val highlightlyKeyPref: StateFlow<String> = prefsRepo.highlightlyApiKey
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val footballApiClient = FootballApiClient(
        catalogRepo.xtreamClient.okHttpClient,
        highlightlyKey = { highlightlyKeyPref.value }
    )

    private val matchClockClient = MatchClockClient(
        catalogRepo.xtreamClient.okHttpClient,
        idToken = { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token }
    )

    /** Requests left today on the Highlightly free plan, as the server last reported. */
    val highlightlyUsage: StateFlow<HighlightlyUsage> = footballApiClient.highlightly.usage

    fun setHighlightlyKey(key: String) {
        safeScope.launch {
            prefsRepo.setHighlightlyApiKey(key)
            footballApiClient.highlightly.resetUsage()
            _statusBanner.value = if (key.isBlank()) "מפתח הנתונים לליגת העל נמחק" else "מפתח הנתונים לליגת העל נשמר"
            // Account copy, so the viewer's other devices get it after sign-in. Failure keeps the device key.
            if (currentUserId.isNotBlank()) cloudRepo.saveHighlightlyKey(currentUserId, key)
        }
    }

    /**
     * Keeps the measured stream qualities (what each stream really played at) in step with the
     * account, so the TV and the phone share them. Account values fill streams this device has
     * not measured; this device's measurements are uploaded a little after they change.
     */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun startStreamQualitySync() {
        if (currentUserId.isBlank()) return
        safeScope.launch {
            playlists.collect { list ->
                list.forEach { pl ->
                    com.example.data.local.StreamQualityMemory.mergeFromAccount(pl.id, pl.cloudStreamQualities)
                }
            }
        }
        safeScope.launch {
            combine(com.example.data.local.StreamQualityMemory.all, playlists) { entries, list -> entries to list }
                .debounce(20_000L)
                .collect { (entries, list) ->
                    list.forEach { pl ->
                        val local = com.example.data.local.StreamQualityMemory.forPlaylist(entries, pl.id)
                        if (local.isEmpty()) return@forEach
                        val cloud = pl.cloudStreamQualities
                        // Newest measurement per stream wins, on every device the same way,
                        // so two devices never keep overwriting each other.
                        val merged = PlaylistProfile.newestStreamQualities(cloud, local)
                        // Compare what would be stored (capped), so a full list can't loop writes.
                        if (PlaylistProfile.encodeStreamQualities(merged) != PlaylistProfile.encodeStreamQualities(cloud)) {
                            cloudRepo.saveStreamQualities(currentUserId, pl.id, merged)
                        }
                    }
                }
        }
    }

    /** Keeps the device Highlightly key in step with the account copy (kept in the playlist documents). */
    private fun startHighlightlyKeySync() {
        if (currentUserId.isBlank()) return
        safeScope.launch {
            cloudRepo.observeHighlightlyKey(currentUserId).collect { remote ->
                val local = prefsRepo.highlightlyApiKey.first()
                when (val action = HighlightlyKeySync.decide(local, remote)) {
                    HighlightlyKeySyncAction.None -> Unit
                    is HighlightlyKeySyncAction.ApplyToDevice -> {
                        prefsRepo.setHighlightlyApiKey(action.key)
                        footballApiClient.highlightly.resetUsage()
                    }
                    is HighlightlyKeySyncAction.UploadToAccount ->
                        cloudRepo.saveHighlightlyKey(currentUserId, action.key)
                }
            }
        }
    }

    val followedLeaguesPref: StateFlow<Set<String>> = prefsRepo.followedLeagues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FootballDirectory.defaultFollowedLeagueSlugs)

    val followedTeamsPref: StateFlow<Set<String>> = prefsRepo.followedTeams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val antiSpoilerModePref: StateFlow<Boolean> = prefsRepo.antiSpoilerMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val preferIsraeliStreamsPref: StateFlow<Boolean> = prefsRepo.preferIsraeliStreams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val footballDays = FootballDays()

    /** The football hub's day tab and that day's matches. */
    val footballDayOffset: StateFlow<Int> = footballDays.selectedDay
    val footballFixtures: StateFlow<List<FootballFixture>> = footballDays.shown

    /** Today's matches, for the home screen and the goal check, whatever day the hub is on. */
    val todayFootballFixtures: StateFlow<List<FootballFixture>> = footballDays.today

    /** Keys of the set reminders. A match on screen counts also when it was set from another source. */
    val scheduledReminderKeys: StateFlow<Set<String>> =
        combine(prefsRepo.scheduledReminderKeys, prefsRepo.scheduledReminderRecords, footballDays.withBell) { keys, records, fixtures ->
            AutoReminders.keysWithMatchAliases(keys, records, fixtures)
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private val _footballLoading = MutableStateFlow(false)
    val footballLoading: StateFlow<Boolean> = _footballLoading.asStateFlow()

    private val _pendingStreamPicker = MutableStateFlow<MatchStreamResolution?>(null)
    val pendingStreamPicker: StateFlow<MatchStreamResolution?> = _pendingStreamPicker.asStateFlow()

    private val _archivePick = MutableStateFlow<ArchivePick?>(null)
    /** The viewer is asked which channel's archive has the match. */
    val archivePick: StateFlow<ArchivePick?> = _archivePick.asStateFlow()

    private val _activeMatchFixture = MutableStateFlow<FootballFixture?>(null)
    /** Channels (main + backups) the active match was chosen for. */
    private var activeMatchChannelIds: Set<String> = emptySet()
    /** True when the match was detected from the EPG (not chosen by the viewer), so it may be re-detected. */
    private var activeMatchAutoDetected: Boolean = false

    /**
     * Today's matches in every supported league (not only the followed ones), for detecting the
     * match on the channel being watched and for the match picker in the player.
     */
    private val _matchCenterFixtures = MutableStateFlow<List<FootballFixture>>(emptyList())
    val matchCenterFixtures: StateFlow<List<FootballFixture>> = _matchCenterFixtures.asStateFlow()
    private var matchCenterFetchedAtMs: Long = 0L

    /** Matches the EPG hints at but couldn't confirm, shown first in the picker. */
    private val _suggestedMatchIds = MutableStateFlow<List<String>>(emptyList())
    val suggestedMatchIds: StateFlow<List<String>> = _suggestedMatchIds.asStateFlow()
    val activeMatchFixture: StateFlow<FootballFixture?> = _activeMatchFixture.asStateFlow()

    /**
     * Channel airing the match the stats drawer shows, when the EPG confirms it and the viewer is
     * on another channel. Drives the drawer's "watch this match" button; never switches by itself.
     */
    private val _shownFixtureWatchTarget = MutableStateFlow<FixtureWatchTarget?>(null)
    val shownFixtureWatchTarget: StateFlow<FixtureWatchTarget?> = _shownFixtureWatchTarget.asStateFlow()
    private var watchTargetJob: Job? = null

    private val _activeMatchDetails = MutableStateFlow<FootballMatchDetails?>(null)
    val activeMatchDetails: StateFlow<FootballMatchDetails?> = _activeMatchDetails.asStateFlow()

    private val _activeMatchDetailsLoading = MutableStateFlow(false)
    val activeMatchDetailsLoading: StateFlow<Boolean> = _activeMatchDetailsLoading.asStateFlow()

    private val _matchBackupChannels = MutableStateFlow<List<CachedChannelEntity>>(emptyList())

    // --- CLOUD STREAMS (TWO-TIER CANCELLATION UNWRAPPING) ---

    // Cloud listeners: on an error keep the last good value (the app must not fall back to "add a
    // provider" while Room still holds the catalog) and listen again with growing back-off.
    val playlists: StateFlow<List<PlaylistProfile>> = cloudRepo.observePlaylists(currentUserId)
        .retryCloudListener(
            label = "playlists",
            onRecovered = { if (_cloudError.value == CLOUD_OUTAGE_MESSAGE) _cloudError.value = null }
        ) { root ->
            _cloudError.value = CLOUD_OUTAGE_MESSAGE
            Log.w(TAG, "Failed to observe playlists", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activePlaylist: StateFlow<PlaylistProfile?> = playlists
        .map { list -> list.firstOrNull { it.active } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val favoriteChannelOrderPref: StateFlow<List<String>> =
        combine(activePlaylist, localFavoriteChannelOrderPref) { pl, localOrder ->
            val cloudOrder = pl?.cloudFavoriteOrder.orEmpty()
            cloudOrder.ifEmpty { localOrder }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val cloudFavorites: StateFlow<FavoritesSnapshot> = cloudRepo.observeFavorites(currentUserId)
        .retryCloudListener("favorites") { root -> Log.w(TAG, "Failed to observe favorites", root) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FavoritesSnapshot())

    private val rawCloudFavorites: StateFlow<List<FavoriteItem>> = cloudFavorites
        .map { it.items }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val favorites: StateFlow<List<FavoriteItem>> = rawCloudFavorites
        .map { list ->
            list.filterNot {
                it.itemKey.startsWith(PlaylistProfile.WATCHLIST_KEY_PREFIX) ||
                    RemoteCommands.isReminder(it.itemKey) || RemoteCommands.isRecording(it.itemKey)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchlistItems: StateFlow<List<FavoriteItem>> =
        combine(activePlaylist, rawCloudFavorites) { pl, list ->
            val plId = pl?.id ?: return@combine emptyList()
            list.filter {
                it.playlistId == plId && it.itemKey.startsWith(PlaylistProfile.WATCHLIST_KEY_PREFIX)
            }.map {
                it.copy(itemKey = it.itemKey.removePrefix(PlaylistProfile.WATCHLIST_KEY_PREFIX))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchlistKeys: StateFlow<Set<String>> =
        combine(activePlaylist, watchlistItems, _optimisticWatchlist) { pl, cloudWl, overrides ->
            val plId = pl?.id ?: return@combine emptySet()
            val result = cloudWl
                .map { favoriteCompositeKey(it.contentType, it.itemKey) }
                .toMutableSet()
            overrides.forEach { (scopedKey, desiredState) ->
                val prefix = "$plId::"
                if (scopedKey.startsWith(prefix)) {
                    val compositeKey = scopedKey.removePrefix(prefix)
                    if (desiredState) result.add(compositeKey) else result.remove(compositeKey)
                }
            }
            result.toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    /**
     * Reactive set of composite favorite keys ("TYPE::itemKey") for the active playlist,
     * combining Firestore snapshots with immediate optimistic UI overrides so heart icons
     * and favorite tabs update instantaneously on tap across every screen.
     */
    val favoriteKeys: StateFlow<Set<String>> =
        combine(activePlaylist, favorites, _optimisticFavorites) { pl, cloudFavs, overrides ->
            val plId = pl?.id ?: return@combine emptySet()
            val result = cloudFavs
                .filter { it.playlistId == plId }
                .map { favoriteCompositeKey(it.contentType, it.itemKey) }
                .toMutableSet()
            overrides.forEach { (scopedKey, desiredState) ->
                val prefix = "$plId::"
                if (scopedKey.startsWith(prefix)) {
                    val compositeKey = scopedKey.removePrefix(prefix)
                    if (desiredState) result.add(compositeKey) else result.remove(compositeKey)
                }
            }
            result.toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    /** Watch history plus "send to TV" commands, which ride in the same collection. */
    private val rawWatchHistory: StateFlow<List<WatchProgress>> = cloudRepo.observeWatchHistory(currentUserId)
        .retryCloudListener("watch history") { root -> Log.w(TAG, "Failed to observe watch history", root) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchHistory: StateFlow<List<WatchProgress>> = rawWatchHistory
        .map { list -> list.filterNot { RemoteCommands.isCast(it.itemKey) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- LOCAL ROOM CACHE STREAMS SCOPED TO ACTIVE PLAYLIST ---

    /**
     * Only the active playlist's id. The cloud profile changes often (sync time, favourite order,
     * pinned categories), and keying the Room queries on the whole profile re-read every channel,
     * movie and series into memory on each of those changes.
     */
    private val activePlaylistId: Flow<String?> = activePlaylist
        .map { it?.id }
        .distinctUntilChanged()

    /** Channels picked by hand for matches, per league, of the active provider. */
    private val leagueChannelMemory: StateFlow<Map<String, List<String>>> = activePlaylistId
        .flatMapLatest { id -> if (id == null) flowOf(emptyMap()) else prefsRepo.leagueChannels(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The channel each match was seen on in the guide, also after the guide forgot it. */
    private val matchBroadcastMemory: StateFlow<Map<String, String>> = activePlaylistId
        .flatMapLatest { id -> if (id == null) flowOf(emptyMap()) else prefsRepo.matchBroadcasts(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /**
     * The playlist whose movies and series should be read, or null in live-only mode. Built on the
     * DataStore flow (not [liveOnlyModePref], which starts as false) so a weak device never loads the
     * full movie/series lists for even a moment while the setting is being read.
     */
    private val vodPlaylistId: Flow<String?> =
        combine(activePlaylistId, prefsRepo.liveOnlyMode) { id, liveOnly -> if (liveOnly) null else id }
            .distinctUntilChanged()

    private val rawLiveChannels: StateFlow<List<CachedChannelEntity>> = activePlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeChannels(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawLiveCategories: StateFlow<List<String>> = activePlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeChannelCategories(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawVodMovies: StateFlow<List<CachedVodEntity>> = vodPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeVod(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawVodCategories: StateFlow<List<String>> = vodPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeVodCategories(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawSeriesList: StateFlow<List<CachedSeriesEntity>> = vodPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeSeries(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawSeriesCategories: StateFlow<List<String>> = vodPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else catalogRepo.observeSeriesCategories(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- CLOUD-SYNCED PINNED & HIDDEN CATEGORIES + CLEAN CHANNEL NAMES ---

    val pinnedCategories: StateFlow<List<String>> = activePlaylist
        .map { it?.realPinnedCategories.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val hiddenCategories: StateFlow<Set<String>> = activePlaylist
        .map { it?.realHiddenCategories.orEmpty().toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val allCatalogCategories: StateFlow<List<String>> =
        combine(rawLiveCategories, rawVodCategories, rawSeriesCategories) { live, vod, ser ->
            (live + vod + ser).distinct().sorted()
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private fun orderAndFilterCategories(
        raw: List<String>,
        pinned: List<String>,
        hidden: Set<String>
    ): List<String> {
        // distinct(): the lists are shown with the category name as the item key, and a repeated
        // key (a category pinned twice from two devices) closes the app.
        val visible = raw.filter { it !in hidden }.distinct()
        val pinnedSet = pinned.toSet()
        val pinnedOrdered = pinned.distinct().filter { it in visible }
        val rest = visible.filter { it !in pinnedSet }
        return pinnedOrdered + rest
    }

    val liveCategories: StateFlow<List<String>> =
        combine(rawLiveCategories, pinnedCategories, hiddenCategories, ::orderAndFilterCategories)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val vodCategories: StateFlow<List<String>> =
        combine(rawVodCategories, pinnedCategories, hiddenCategories, ::orderAndFilterCategories)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val seriesCategories: StateFlow<List<String>> =
        combine(rawSeriesCategories, pinnedCategories, hiddenCategories, ::orderAndFilterCategories)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Channels hidden one by one on this device, of the active provider. Null until read. */
    private val hiddenChannelSet: StateFlow<HiddenChannelSet?> = activePlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(HiddenChannelSet(null))
            else prefsRepo.hiddenChannels(id).map { HiddenChannelSet(id, it) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val hiddenChannels: StateFlow<List<HiddenChannel>> = hiddenChannelSet
        .map { it?.channels.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The channel watched before this one; not one of another provider, nor one hidden since. */
    val previousLiveChannel: StateFlow<CachedChannelEntity?> =
        combine(previousChannel.channel, hiddenChannelSet) { prev, hidden ->
            prev?.takeIf { hidden?.shows(it) == true }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * Channels with their display names, including those hidden one by one. Kept apart from
     * [liveChannels] so hiding a channel does not format thousands of names again.
     */
    private val namedLiveChannels: StateFlow<List<CachedChannelEntity>> =
        combine(
            rawLiveChannels,
            hiddenCategories,
            cleanChannelNamesPref,
            hebrewChannelNamesPref
        ) { channels, hidden, cleanNames, hebrewNames ->
            channels
                .filter { it.categoryName !in hidden }
                .map { ch ->
                    val formatted = IsraeliChannelDictionary.formatDisplayName(
                        rawName = ch.name,
                        categoryName = ch.categoryName,
                        cleanNames = cleanNames,
                        hebrewIsraeliNames = hebrewNames
                    )
                    if (formatted != ch.name) ch.copy(name = formatted) else ch
                }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** What every list, the guide, zapping and the match lookups use: no hidden channels. */
    val liveChannels: StateFlow<List<CachedChannelEntity>> =
        combine(namedLiveChannels, hiddenChannelSet.filterNotNull()) { all, hidden -> hidden.visible(all) }
            .filterNotNull()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The channels missing from [liveChannels] because the viewer hid them one by one. */
    val hiddenLiveChannels: StateFlow<List<CachedChannelEntity>> =
        combine(namedLiveChannels, hiddenChannelSet.filterNotNull()) { all, hidden -> hidden.hiddenOf(all) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * A channel the viewer asked for by name (a reminder, a recording, "send to TV") or that is
     * playing: found also when it is hidden from the lists.
     */
    fun channelById(streamId: String): CachedChannelEntity? =
        liveChannels.value.firstOrNull { it.streamId == streamId }
            ?: namedLiveChannels.value.firstOrNull { it.streamId == streamId }

    val vodMovies: StateFlow<List<CachedVodEntity>> =
        combine(rawVodMovies, hiddenCategories) { movies, hidden ->
            movies.filter { it.categoryName !in hidden }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val seriesList: StateFlow<List<CachedSeriesEntity>> =
        combine(rawSeriesList, hiddenCategories) { series, hidden ->
            series.filter { it.categoryName !in hidden }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * Re-runs the EPG window query every 30 minutes. The window (3h back, 28h ahead) is computed
     * from the clock when the query starts, so without this a TV left on for a day kept the
     * window of the moment the app opened.
     */
    private val epgWindowTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(EPG_WINDOW_REFRESH_MS)
        }
    }

    // Keyed on the playlist id, not the whole cloud profile: the profile changes on every favourite
    // reorder and every stream-quality sync (seconds after a channel starts), and each change used
    // to re-read the whole guide and regroup it while the player was starting.
    val epgPrograms: StateFlow<List<CachedEpgEntity>> =
        // The guide-time offset is applied when the provider's feed is downloaded (EpgOffset), so
        // stored times are already correct and nothing is shifted here.
        combine(activePlaylistId, epgWindowTicker) { id, _ -> id }
            .flatMapLatest { id ->
                if (id == null) flowOf(emptyList()) else catalogRepo.observeEpgWindow(id, 0)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * The downloaded guide (XMLTV / provider EPG) grouped per channel. Rebuilt only when the guide
     * itself or the time offset changes, not when one channel's short guide arrives.
     */
    private val baseEpgByChannelId: StateFlow<Map<String, List<CachedEpgEntity>>> =
        epgPrograms.map { programs -> EpgMaps.group(programs, 0L) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    /**
     * The guide plus the short guides fetched for channels with nothing on now (fetched when such a
     * channel is opened). Before, every such channel change regrouped the whole guide (tens of
     * thousands of programmes) and re-ran the sports hub over every channel while the player was
     * starting. Now a short guide only adds its own channel, and nothing changes when it adds nothing.
     */
    val epgByChannelId: StateFlow<Map<String, List<CachedEpgEntity>>> =
        combine(baseEpgByChannelId, _shortEpgByPlaylist, activePlaylistId) { base, shortEpg, playlistId ->
            // Short guides carry absolute times: never shifted.
            EpgMaps.withShortGuides(base, shortEpg[playlistId].orEmpty(), 0L, System.currentTimeMillis())
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    // The heavy all-channel views below read the downloaded guide only, so opening a channel (which
    // may fetch that channel's short guide) does not make them rescan every channel.
    val epgMatchedChannelCount: StateFlow<Int> =
        combine(liveChannels, baseEpgByChannelId) { channels, epgMap ->
            if (channels.isEmpty() || epgMap.isEmpty()) 0
            else channels.count { ch ->
                !epgMap[ch.streamId].isNullOrEmpty() ||
                    (ch.epgChannelId.isNotBlank() && !epgMap[ch.epgChannelId].isNullOrEmpty())
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val sportsHubData: StateFlow<SportsHubData> =
        combine(liveChannels, baseEpgByChannelId) { channels, epgMap ->
            SportsMatchDetector.buildHub(channels, epgMap)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SportsHubData())

    /**
     * Maps fixture eventId -> confirmed Hebrew broadcaster label (e.g. "ספורט 5 פלוס" / "ספורט 1")
     * detected in the user's loaded Israeli/provider EPG, computed off the main thread. A match the
     * guide no longer reaches keeps the label it had.
     */
    val fixtureBroadcasters: StateFlow<Map<String, String>> =
        combine(
            combine(footballDays.listed, sportsHubData, baseEpgByChannelId) { fixtures, hub, epgMap ->
                if (fixtures.isEmpty() || hub.sportsChannels.isEmpty() || epgMap.isEmpty()) {
                    emptyMap()
                } else {
                    val nowMs = System.currentTimeMillis()
                    buildMap {
                        for (fx in fixtures) {
                            val label = MatchStreamMatcher.detectExactBroadcasterLabel(
                                fixture = fx,
                                sportsChannels = hub.sportsChannels,
                                epgByChannelId = epgMap,
                                nowMs = nowMs
                            )
                            if (!label.isNullOrBlank()) {
                                put(fx.eventId, label)
                            }
                        }
                    }
                }
            }.onEach { shown ->
                val playlistId = activePlaylist.value?.id
                if (shown.isNotEmpty() && playlistId != null) {
                    // A full disk must not take the labels off the screen.
                    try { prefsRepo.rememberMatchBroadcasts(playlistId, shown) } catch (_: java.io.IOException) {}
                }
            },
            matchBroadcastMemory
        ) { shown, remembered -> remembered + shown }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val watchedMovieKeys: StateFlow<Set<String>> =
        combine(activePlaylist, watchHistory) { pl, history ->
            val plId = pl?.id ?: return@combine emptySet()
            history.asSequence()
                .filter {
                    it.playlistId == plId &&
                        it.contentType == MediaContentType.MOVIE.name &&
                        it.progressFraction >= ContinueWatching.WATCHED_FRACTION
                }
                .map { it.itemKey }
                .toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val watchedEpisodeKeys: StateFlow<Set<String>> =
        combine(activePlaylist, watchHistory) { pl, history ->
            val plId = pl?.id ?: return@combine emptySet()
            history.asSequence()
                .filter {
                    it.playlistId == plId &&
                        it.contentType == MediaContentType.EPISODE.name &&
                        ContinueWatching.isWatched(it)
                }
                .map { it.itemKey }
                .toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    /** The series whose episodes were loaded last (its page, or its episode playing): provider id and seasons. */
    private val loadedSeries = MutableStateFlow<Pair<String, Map<Int, List<SeriesEpisode>>>?>(null)

    /** Episodes known to have none after them: Home doesn't offer a next one. Learned without extra requests. */
    val lastEpisodes: StateFlow<Set<String>> =
        combine(prefsRepo.lastEpisodes, loadedSeries, watchHistory) { known, loaded, history ->
            if (loaded == null || history.isEmpty()) return@combine known
            val updated = SeriesResume.updateLastEpisodes(known, loaded.first, loaded.second, history)
            if (updated != known) prefsRepo.setLastEpisodes(updated)
            updated
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    // --- GLOBAL SEARCH (BIDIRECTIONAL HEBREW <-> ENGLISH FOR ISRAELI CHANNELS) ---

    val searchChannelResults: StateFlow<List<CachedChannelEntity>> =
        combine(
            combine(rawLiveChannels, hiddenChannelSet.filterNotNull()) { all, hidden -> hidden.visible(all) }.filterNotNull(),
            _searchQuery,
            hiddenCategories,
            cleanChannelNamesPref,
            hebrewChannelNamesPref
        ) { channels, rawQuery, hidden, cleanNames, hebrewNames ->
            val q = rawQuery.trim()
            if (q.length < 2 || channels.isEmpty()) return@combine emptyList()
            val expandedTerms = IsraeliChannelDictionary.expandSearchTerms(q)
            channels.asSequence()
                .filter { it.categoryName !in hidden }
                .mapNotNull { ch ->
                    val displayName = IsraeliChannelDictionary.formatDisplayName(
                        rawName = ch.name,
                        categoryName = ch.categoryName,
                        cleanNames = cleanNames,
                        hebrewIsraeliNames = hebrewNames
                    )
                    if (IsraeliChannelDictionary.matchesSearch(ch.name, displayName, ch.categoryName, expandedTerms)) {
                        if (displayName != ch.name) ch.copy(name = displayName) else ch
                    } else {
                        null
                    }
                }
                .take(60)
                .toList()
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * Live & upcoming EPG program search across all visible channels (e.g., searching a team,
     * show name, or movie airing on TV finds exact channel + airtime + reminder/watch actions).
     */
    val searchEpgResults: StateFlow<List<EpgSearchHit>> =
        combine(liveChannels, epgByChannelId, _searchQuery) { channels, epgMap, rawQuery ->
            val playlistId = channels.firstOrNull()?.playlistId ?: return@combine emptyList()
            val favourites = favoriteKeys.value
            EpgSearch.find(
                channels, epgMap, rawQuery, System.currentTimeMillis(),
                isFavorite = { favoriteCompositeKey(MediaContentType.LIVE, it) in favourites },
                measured = StreamQualityMemory.forPlaylist(StreamQualityMemory.all.value, playlistId)
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val searchVodResults: StateFlow<List<CachedVodEntity>> =
        combine(vodPlaylistId, _searchQuery, hiddenCategories) { id, q, hidden ->
            Triple(id, q.trim(), hidden)
        }.flatMapLatest { (id, q, hidden) ->
            if (id == null || q.length < 2) flowOf(emptyList())
            else catalogRepo.searchVod(id, q, hidden)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val searchSeriesResults: StateFlow<List<CachedSeriesEntity>> =
        combine(vodPlaylistId, _searchQuery, hiddenCategories) { id, q, hidden ->
            Triple(id, q.trim(), hidden)
        }.flatMapLatest { (id, q, hidden) ->
            if (id == null || q.length < 2) flowOf(emptyList())
            else catalogRepo.searchSeries(id, q, hidden)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val currentBackupChannels: StateFlow<List<CachedChannelEntity>> =
        combine(_activePlayback, liveChannels, _matchBackupChannels, hiddenChannelSet) { req, all, explicitBackups, hidden ->
            if (req == null || req.contentType != MediaContentType.LIVE || req.isCatchup) {
                emptyList()
            } else {
                val cur = channelById(req.itemKey)
                val autoSameChannel = if (cur != null) {
                    // Same-channel feeds: best measured quality first (the automatic failover and
                    // the "switch source" list both take them in this order).
                    val qualities = StreamQualityMemory.all.value
                    StreamQualityMemory.rankByMeasured(
                        MatchStreamMatcher.findBackupStreamsForChannel(cur, all),
                        streamIdOf = { it.streamId },
                        measured = { id -> qualities[StreamQualityMemory.key(req.playlistId, id)] }
                    )
                } else {
                    emptyList()
                }
                (explicitBackups.filterNot { hidden?.hides(it) == true } + autoSameChannel)
                    .distinctBy { it.streamId }
                    .filter { it.streamId != req.itemKey }
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private var lastAutoSyncedPlaylistId: String? = null
    private var lastBackgroundEpgEnrichedPlaylistId: String? = null
    private var hasTriggeredAutoPlay: Boolean = false

    init {
        // Update from a version that shifted the guide on screen: the stored provider guide is
        // unshifted, so fetch it once with the offset applied at download.
        startEpgOffsetReconciler()
        startReminderSync()
        startMorningSummarySnapshot()
        startM3uKeyMigration()
        // Closed during a "from kickoff" replay: its temporary spoiler mode ends now.
        safeScope.launch { if (_activePlayback.value == null) endTemporaryAntiSpoiler() }
        startHighlightlyKeySync()
        startStreamQualitySync()
        startAutoReminders()

        // Stagger football fixtures load so cold launch stays instantaneous and responsive
        safeScope.launch {
            delay(1200L)
            loadFootballDay(0, silent = true)
            // Open past midnight: yesterday's lists leave, and the new day's are loaded.
            // The network may not be back yet (a TV waking up), so an empty answer is asked again.
            var retries = 0
            while (isActive) {
                delay(60_000L)
                if (footballDays.dropOld()) retries = 5 else if (todayFootballFixtures.value.isNotEmpty()) retries = 0
                if (retries > 0) {
                    retries--
                    refreshFootballFixtures()
                }
            }
        }

        // Staggered background EPG enrichment (public Israeli XMLTV + capped Short-EPG)
        safeScope.launch {
            combine(activePlaylist, rawLiveChannels) { pl, chs -> pl to chs }.collect { (pl, chs) ->
                if (pl != null &&
                    chs.isNotEmpty() &&
                    pl.id != lastBackgroundEpgEnrichedPlaylistId &&
                    !_syncProgress.value.isSyncing
                ) {
                    lastBackgroundEpgEnrichedPlaylistId = pl.id
                    launch {
                        delay(2500L)
                        if (!_syncProgress.value.isSyncing && prefsRepo.autoIsraeliEpg.first()) {
                            val needsParserUpgrade = prefsRepo.epgParserVersion.first() < CURRENT_EPG_PARSER_VERSION
                            val currentMap = epgByChannelId.value
                            // Scanning every channel (14k+ on big providers) on the main thread froze
                            // weak TV sticks (ANR in isCharltonSportChannel), so this runs on Default.
                            val (activeStreamIds, hasMissingCharlton) = withContext(Dispatchers.Default) {
                                val nowMs = System.currentTimeMillis()
                                val active = chs.asSequence()
                                    .filter { ch -> currentMap[ch.streamId]?.any { it.endTimeMs > nowMs } == true }
                                    .map { it.streamId }
                                    .toSet()
                                active to chs.any { ch ->
                                    ch.streamId !in active &&
                                        IsraeliChannelDictionary.isCharltonSportChannel(ch.name, ch.categoryName)
                                }
                            }
                            val hasLegacyNonStreamIdCache = currentMap.isNotEmpty() && activeStreamIds.isEmpty()
                            if (hasLegacyNonStreamIdCache || needsParserUpgrade) {
                                // Upgrade legacy/Eurosport-polluted cache to clean v2.6 EPG once automatically
                                refreshEpg()
                            } else if (activeStreamIds.size < 12 || hasMissingCharlton) {
                                runCatching {
                                    withContext(Dispatchers.Default) {
                                        catalogRepo.enrichIsraeliEpgQuick(pl.id, chs, activeStreamIds)
                                    }
                                }
                            }
                        }
                        delay(1500L)
                        if (pl.playlistType == PlaylistType.XTREAM && !_syncProgress.value.isSyncing) {
                            prefetchMissingShortEpg(pl, liveChannels.value.ifEmpty { chs })
                        }
                    }
                }
            }
        }
        // Keep the WorkManager job in step with the background-sync setting (also re-applied on launch).
        safeScope.launch {
            combine(prefsRepo.autoSyncInterval, prefsRepo.autoSyncWifiOnly) { interval, wifiOnly -> interval to wifiOnly }
                .distinctUntilChanged()
                .collect { (interval, wifiOnly) ->
                    runCatching { scheduleBackgroundSync(interval, wifiOnly, prefsRepo.lastLocalSyncMs.first()) }
                        .onFailure { Log.w(TAG, "Could not schedule background sync", it) }
                }
        }

        // Auto-sync policy:
        // 1. If local cache is completely empty (e.g., new device), populate once automatically.
        // 2. Otherwise, ONLY auto-refresh when user configured an AutoSyncInterval != MANUAL,
        //    the chosen interval has elapsed, and (if enabled) device is on Wi-Fi / Ethernet.
        safeScope.launch {
            activePlaylist.collect { pl ->
                if (pl != null &&
                    pl.id != lastAutoSyncedPlaylistId &&
                    pl.playlistType != PlaylistType.M3U_LOCAL &&
                    !_syncProgress.value.isSyncing
                ) {
                    lastAutoSyncedPlaylistId = pl.id
                    val hasCache = catalogRepo.hasCachedCatalog(pl.id)
                    if (!hasCache) {
                        syncProvider(pl)
                    } else {
                        val interval = prefsRepo.autoSyncInterval.first()
                        if (interval != AutoSyncInterval.MANUAL) {
                            val wifiOnly = prefsRepo.autoSyncWifiOnly.first()
                            val lastSyncMs = prefsRepo.lastLocalSyncMs.first()
                            val elapsedMs = System.currentTimeMillis() - lastSyncMs
                            val thresholdMs = interval.intervalHours * 3_600_000L
                            val networkAllowed = !wifiOnly || prefsRepo.isOnWifiOrEthernet()
                            if (elapsedMs >= thresholdMs && networkAllowed) {
                                syncProvider(pl)
                            }
                        }
                    }
                }
            }
        }

        // A provider deleted just before the app was closed: finish removing it from this device.
        safeScope.launch {
            val unfinished = prefsRepo.unfinishedProviderCleanups()
            if (unfinished.isEmpty()) return@launch
            // Read here, not from [playlists]: that one starts empty, which looks the same as "gone".
            val present = withTimeoutOrNull(PLAYLISTS_READ_WAIT_MS) {
                try {
                    cloudRepo.fetchPlaylistsOnce(currentUserId).map { it.id }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            } ?: return@launch // not known: the next start tries again
            val (refused, gone) = unfinished.partition { it in present }
            refused.forEach { prefsRepo.unmarkProviderDeleted(it) }
            if (gone.isEmpty()) return@launch
            // The account's entries say whose a reminder is.
            val cloud = withTimeoutOrNull(PROFILE_WAIT_MS) {
                cloudFavorites.first { it.confirmed || it.items.isNotEmpty() }
            }?.items.orEmpty()
            gone.forEach { providerCleanup.run(it, currentUserId, cloud, watchHistory.value) }
        }

        // Auto-play last watched live channel on launch ("מצב ממיר") if enabled in Settings
        safeScope.launch {
            liveChannels.collect { channels ->
                if (!hasTriggeredAutoPlay && channels.isNotEmpty()) {
                    hasTriggeredAutoPlay = true
                    val autoPlayEnabled = prefsRepo.autoPlayLastChannel.first()
                    if (autoPlayEnabled && !openedByShortcut && AppShortcutEvents.pending.value == null && !FootballLaunch.requested.value && _activePlayback.value == null && _multiViewChannels.value.isEmpty()) {
                        val targetChannel = ContinueWatching.autoPlayChannel(
                            channels = channels,
                            lastChannelId = prefsRepo.lastWatchedChannelId.first(),
                            lastPlaylistId = prefsRepo.lastWatchedPlaylistId.first(),
                            history = watchHistory.value
                        )
                        if (targetChannel != null) {
                            playLiveChannel(targetChannel)
                        }
                    }
                }
            }
        }

        // Reconcile optimistic favorite overrides once Firestore snapshots reflect them
        safeScope.launch {
            favorites.collect { cloudFavs ->
                val currentOverrides = _optimisticFavorites.value
                if (currentOverrides.isEmpty()) return@collect
                val cloudScopedKeys = cloudFavs
                    .map { "${it.playlistId}::${favoriteCompositeKey(it.contentType, it.itemKey)}" }
                    .toSet()
                val remaining = currentOverrides.filter { (scopedKey, desired) ->
                    (scopedKey in cloudScopedKeys) != desired
                }
                if (remaining.size != currentOverrides.size) {
                    _optimisticFavorites.value = remaining
                }
            }
        }

        // Reconcile optimistic watchlist overrides once Firestore snapshots reflect them
        safeScope.launch {
            watchlistItems.collect { cloudWl ->
                val currentOverrides = _optimisticWatchlist.value
                if (currentOverrides.isEmpty()) return@collect
                val cloudScopedKeys = cloudWl
                    .map { "${it.playlistId}::${favoriteCompositeKey(it.contentType, it.itemKey)}" }
                    .toSet()
                val remaining = currentOverrides.filter { (scopedKey, desired) ->
                    (scopedKey in cloudScopedKeys) != desired
                }
                if (remaining.size != currentOverrides.size) {
                    _optimisticWatchlist.value = remaining
                }
            }
        }

        startBreakTracking()
        startRecapOffers()
        // Anything else that starts playing takes over: most subscriptions allow one connection.
        safeScope.launch {
            combine(_activePlayback, _multiViewChannels) { req, multi -> req != null || multi.isNotEmpty() }
                .collect { playing -> if (playing) _matchRecap.value = null }
        }

        // Goal polling while watching live TV, only when spoiler mode is off. Every 20 s: with the
        // sources' own delay, a goal used to reach the viewer a minute or two late.
        safeScope.launch {
            _activePlayback.collect { req ->
                if (req != null && req.contentType == MediaContentType.LIVE && !req.isCatchup) {
                    // The shell collects the alert while the app is on screen, picture-in-picture included.
                    pollGoals(
                        GOAL_POLL_INTERVAL_MS,
                        viewers = _activeGoalAlert.subscriptionCount,
                        watching = { _activePlayback.value?.streamUrl == req.streamUrl }
                    ) {
                        // Waiting for a second half has its own, steadier poll of the same matches.
                        if (!antiSpoilerModePref.value && matchBreak.awaitedMatchId == null) {
                            safeScope.launch { loadFootballDay(0, silent = true) }
                        }
                    }
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val recentSearches: StateFlow<List<String>> = prefsRepo.recentSearches
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** A result was opened: its search is worth offering again. */
    fun rememberSearch(query: String) {
        safeScope.launch { prefsRepo.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        safeScope.launch { prefsRepo.clearRecentSearches() }
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun clearBanners() {
        _cloudError.value = null
        _statusBanner.value = null
        if (!_syncProgress.value.isSyncing && _syncProgress.value.errorMessage != null) {
            _syncProgress.value = SyncProgress()
        }
    }

    fun setDisplayMode(mode: DisplayModePreference) {
        safeScope.launch { prefsRepo.setDisplayMode(mode) }
    }

    fun setQuickZapFilter(filter: String) {
        safeScope.launch { prefsRepo.setQuickZapFilter(filter) }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        safeScope.launch { prefsRepo.setAspectRatio(mode) }
    }

    fun setCleanChannelNames(enabled: Boolean) {
        safeScope.launch { prefsRepo.setCleanChannelNames(enabled) }
    }

    fun setHebrewChannelNames(enabled: Boolean) {
        safeScope.launch { prefsRepo.setHebrewChannelNames(enabled) }
    }

    fun setAutoIsraeliEpg(enabled: Boolean) {
        safeScope.launch {
            prefsRepo.setAutoIsraeliEpg(enabled)
            if (enabled && activePlaylist.value != null && !_syncProgress.value.isSyncing) {
                refreshEpg()
            }
        }
    }

    /**
     * Turning "live TV only" on deletes the cached movies and series right away (frees memory and
     * storage); turning it off runs a full sync so they come back.
     */
    fun setLiveOnlyMode(enabled: Boolean) {
        safeScope.launch {
            prefsRepo.setLiveOnlyMode(enabled)
            val pl = activePlaylist.value ?: return@launch
            if (enabled) {
                // A sync already running read the old setting and may write movies back when it ends,
                // so clear only after it, under the same lock.
                try {
                    CatalogSync.runAfterSync { catalogRepo.clearVodAndSeries(pl.id) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not clear movies/series", e)
                }
            } else if (!_syncProgress.value.isSyncing) {
                syncProvider(pl)
            }
        }
    }

    fun setLiveChannelGridMode(enabled: Boolean) {
        safeScope.launch { prefsRepo.setLiveChannelGridMode(enabled) }
    }

    fun setAutoSyncInterval(interval: AutoSyncInterval) {
        safeScope.launch { prefsRepo.setAutoSyncInterval(interval) }
    }

    /** The background-sync switch: on picks a daily refresh (unless an interval is already set), off stops it. */
    fun setBackgroundSyncEnabled(enabled: Boolean) {
        safeScope.launch {
            val current = prefsRepo.autoSyncInterval.first()
            val next = when {
                !enabled -> AutoSyncInterval.MANUAL
                current == AutoSyncInterval.MANUAL -> AutoSyncInterval.DAILY
                else -> current
            }
            prefsRepo.setAutoSyncInterval(next)
        }
    }

    fun setAutoSyncWifiOnly(wifiOnly: Boolean) {
        safeScope.launch { prefsRepo.setAutoSyncWifiOnly(wifiOnly) }
    }

    fun setBufferProfile(profile: BufferProfile) {
        safeScope.launch { prefsRepo.setBufferProfile(profile) }
    }

    fun setMatchRefreshRate(enabled: Boolean) {
        safeScope.launch { prefsRepo.setMatchRefreshRate(enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        safeScope.launch { prefsRepo.setAutoReconnect(enabled) }
    }

    fun setAutoPlayLastChannel(enabled: Boolean) {
        safeScope.launch { prefsRepo.setAutoPlayLastChannel(enabled) }
    }

    fun setSubtitleSize(size: SubtitleSizePref) {
        safeScope.launch { prefsRepo.setSubtitleSize(size) }
    }

    fun setSubtitleColor(color: SubtitleColorPref) {
        safeScope.launch { prefsRepo.setSubtitleColor(color) }
    }

    fun setSubtitleDarkBackground(enabled: Boolean) {
        safeScope.launch { prefsRepo.setSubtitleDarkBackground(enabled) }
    }

    fun setEpgTimeOffsetMinutes(offsetMin: Int) {
        // The offset is applied while the provider's guide downloads; the reconciler below fetches
        // it again once the presses settle.
        safeScope.launch { prefsRepo.setEpgTimeOffsetMinutes(offsetMin) }
    }

    /**
     * Keeps the stored guide downloaded with the offset the setting shows: after several quick
     * presses, a press during a running sync, or an update from the version that shifted on
     * screen. One try per (setting, stored) pair, so a failing download is not retried in a loop.
     */
    /**
     * M3U favourites and history saved with the old position-based keys ("m3u_12") are moved to
     * the new stable keys, found by their link. Runs whenever such keys show up; moved keys are
     * remembered so a slow cloud echo does not move them twice.
     */
    private fun startM3uKeyMigration() {
        val moved = HashSet<String>()
        safeScope.launch {
            combine(
                combine(activePlaylist, rawLiveChannels, rawVodMovies, rawSeriesList) { pl, chs, vods, series -> listOf(pl, chs, vods, series) },
                rawCloudFavorites,
                watchHistory
            ) { catalog, favs, hist ->
                val pl = catalog[0] as PlaylistProfile?
                if (pl == null || pl.playlistType == PlaylistType.XTREAM || (catalog[1] as List<*>).isEmpty()) null
                else listOf(pl, catalog[1], catalog[2], favs, hist, catalog[3])
            }
                .debounce(4_000L)
                .filterNotNull()
                .collect { parts ->
                    @Suppress("UNCHECKED_CAST")
                    val pl = parts[0] as PlaylistProfile
                    val favs = (parts[3] as List<FavoriteItem>).filter {
                        it.playlistId == pl.id && it.id !in moved && M3uParser.LEGACY_KEY.matches(it.itemKey)
                    }
                    val hist = (parts[4] as List<WatchProgress>).filter {
                        it.playlistId == pl.id && it.id !in moved && M3uParser.LEGACY_KEY.matches(it.itemKey)
                    }
                    if (favs.isEmpty() && hist.isEmpty()) return@collect
                    val byUrl = withContext(Dispatchers.Default) {
                        val m = HashMap<String, String>()
                        (parts[1] as List<CachedChannelEntity>).forEach { m[it.streamUrl.trim()] = it.streamId }
                        (parts[2] as List<CachedVodEntity>).forEach { m[it.streamUrl.trim()] = it.streamId }
                        (parts[5] as List<CachedSeriesEntity>).forEach {
                            if (it.directStreamUrl.isNotBlank()) m[it.directStreamUrl.trim()] = it.seriesId
                        }
                        m
                    }
                    for (f in favs) {
                        val newKey = M3uKeyMigration.plan(listOf(f.itemKey to f.streamUrl), byUrl)[f.itemKey] ?: continue
                        moved += f.id
                        val alreadyThere = (parts[3] as List<FavoriteItem>).any {
                            it.playlistId == f.playlistId && it.contentType == f.contentType && it.itemKey == newKey
                        }
                        val created = if (alreadyThere) Result.success(true)
                        else cloudRepo.toggleFavorite(currentUserId, f.copy(id = "", itemKey = newKey), null)
                        if (created.isSuccess) cloudRepo.toggleFavorite(currentUserId, f, f.id)
                    }
                    val allHistory = parts[4] as List<WatchProgress>
                    for (h in hist) {
                        val newKey = M3uKeyMigration.plan(listOf(h.itemKey to h.streamUrl), byUrl)[h.itemKey] ?: continue
                        moved += h.id
                        // Already watched under the new key since the update: that entry is newer.
                        val hasNewer = allHistory.any {
                            it.playlistId == h.playlistId && it.contentType == h.contentType && it.itemKey == newKey
                        }
                        val created = if (hasNewer) Result.success(Unit)
                        else cloudRepo.upsertWatchProgress(currentUserId, h.copy(id = "", itemKey = newKey), null)
                        if (created.isSuccess) cloudRepo.deleteWatchHistoryItem(currentUserId, h.id)
                    }
                }
        }
    }

    // --- Phone and TV together ---

    /** Phone: the TV (app open, same account) starts this, at [positionMs] for a movie/episode. */
    fun sendToTv(request: PlaybackRequest, positionMs: Long, isCasting: Boolean = false) {
        safeScope.launch {
            val nowMs = System.currentTimeMillis()
            val type = when (request.contentType) {
                MediaContentType.MOVIE -> "MOVIE"
                MediaContentType.EPISODE, MediaContentType.SERIES -> "EPISODE"
                else -> "LIVE"
            }
            val progress = WatchProgress(
                userId = currentUserId,
                playlistId = request.playlistId,
                itemKey = (RemoteCommands.CAST_PREFIX + request.itemKey).take(200),
                contentType = type,
                title = request.title.ifBlank { "Lumina" },
                subtitle = request.subtitle,
                posterUrl = request.posterUrl,
                streamUrl = request.streamUrl,
                positionMs = if (type == "LIVE" && !request.isCatchup) 0L else positionMs.coerceAtLeast(0L),
                durationMs = 0L,
                seriesId = request.seriesId,
                seasonNumber = request.seasonNumber.toLong(),
                episodeNumber = request.episodeNumber.toLong()
            )
            val res = cloudRepo.sendCastCommand(currentUserId, progress, RemoteCommands.castDocId(nowMs))
            _statusBanner.value = if (res.isSuccess) "נשלח לטלוויזיה. האפליקציה צריכה להיות פתוחה שם."
            else "השליחה לטלוויזיה נכשלה. בדוק חיבור לאינטרנט."
            // The TV takes over: closing the player here saves the position and frees the provider's
            // connection. Not when the viewer moved on, or the send waited for a lost network.
            if (res.isSuccess && request.isSameItemAs(_activePlayback.value) &&
                System.currentTimeMillis() - nowMs < CAST_HANDOVER_MS
            ) {
                closePlayer()
                // Watching goes on at the TV: a break must not bring a channel back here.
                cancelBreak()
                if (isCasting) com.example.data.cast.Chromecast.stop()
            }
        }
    }

    private var castReceiverStarted = false

    /** TV: plays what the phone sent, once, while it is fresh; removes handled and stale commands. */
    fun startCastReceiver() {
        if (castReceiverStarted) return
        castReceiverStarted = true
        val handled = HashSet<String>()
        safeScope.launch {
            rawWatchHistory.collect { list ->
                val nowMs = System.currentTimeMillis()
                val casts = list.filter { RemoteCommands.isCast(it.itemKey) && it.id !in handled }
                if (casts.isEmpty()) return@collect
                val sentAt: (WatchProgress) -> Long = { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                val newest = casts.filter { RemoteCommands.isFreshCast(sentAt(it), nowMs) }.maxByOrNull(sentAt)
                for (c in casts) {
                    val t = sentAt(c)
                    // Not yet stamped by the server (t == 0): wait for the next snapshot.
                    if (c === newest || RemoteCommands.isStaleCast(t, nowMs) || (newest != null && t in 1 until sentAt(newest))) {
                        handled += c.id
                        cloudRepo.deleteWatchHistoryItem(currentUserId, c.id)
                    }
                }
                if (newest != null) playCastCommand(newest)
            }
        }
    }

    private suspend fun playCastCommand(cmd: WatchProgress) {
        val pl = activePlaylist.value
        if (pl == null || pl.id != cmd.playlistId) {
            _statusBanner.value = "התקבל שידור מהטלפון, אבל בטלוויזיה פעיל ספק אחר."
            return
        }
        // Sent on purpose: a break from before must not switch away from it.
        cancelBreak()
        val key = cmd.itemKey.removePrefix(RemoteCommands.CAST_PREFIX)
        if (cmd.contentType == "LIVE" && !key.startsWith("catchup_")) {
            val channels = withTimeoutOrNull(CATALOG_WAIT_MS) { liveChannels.first { it.isNotEmpty() } }.orEmpty()
            val ch = channels.firstOrNull { it.streamId == key } ?: channelById(key)
            if (ch != null) {
                playLiveChannel(ch)
                _statusBanner.value = "מנגן מהטלפון: ${ch.name}"
                return
            }
        }
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        val request = PlaybackRequest(
            playlistId = cmd.playlistId,
            itemKey = key,
            contentType = when (cmd.contentType) {
                "MOVIE" -> MediaContentType.MOVIE
                "EPISODE" -> MediaContentType.EPISODE
                else -> MediaContentType.LIVE
            },
            title = cmd.title,
            subtitle = cmd.subtitle,
            posterUrl = cmd.posterUrl,
            streamUrl = cmd.streamUrl,
            startPositionMs = cmd.positionMs,
            seriesId = cmd.seriesId,
            seasonNumber = cmd.seasonNumber.toInt(),
            episodeNumber = cmd.episodeNumber.toInt(),
            isCatchup = key.startsWith("catchup_")
        )
        _activePlayback.value = request
        loadNextEpisodeFor(request)
        _statusBanner.value = "מנגן מהטלפון: ${cmd.title}"
    }

    /** A reminder set by hand is shared, so the other devices (TV and phone) ring too. */
    private suspend fun publishReminder(streamId: String, channelName: String, title: String, startMs: Long) {
        val key = MatchReminderManager.reminderKey(streamId, startMs)
        // Not known to be in the cloud until the write below succeeds: a mark left from before would
        // make the sync take the missing entry for "cancelled on another device".
        prefsRepo.removeSyncedReminderKey(currentUserId, key)
        val pl = activePlaylist.value ?: return
        val fullItemKey = RemoteCommands.reminderItemKey(streamId, startMs)
        val item = FavoriteItem(
            userId = currentUserId,
            playlistId = pl.id,
            itemKey = fullItemKey.take(200),
            contentType = MediaContentType.LIVE.name,
            title = title.ifBlank { channelName }.take(200),
            category = channelName.take(120)
        )
        val cloud = cloudFavorites.value
        val inCloud = if (cloud.items.any { it.itemKey == item.itemKey }) cloud.confirmed
        else cloudRepo.toggleFavorite(currentUserId, item, null).isSuccess
        // Shared now: if another device cancels it, the sync below may cancel it here too.
        if (inCloud && item.itemKey == fullItemKey) prefsRepo.addSyncedReminderKey(currentUserId, key)
    }

    private suspend fun unpublishReminder(reminderKey: String) {
        val streamId = reminderKey.substringBeforeLast("::")
        val start = reminderKey.substringAfterLast("::").toLongOrNull() ?: return
        val itemKey = RemoteCommands.reminderItemKey(streamId, start)
        rawCloudFavorites.value.filter { it.itemKey == itemKey }.forEach { doc ->
            cloudRepo.toggleFavorite(currentUserId, doc, doc.id)
        }
        prefsRepo.removeSyncedReminderKey(currentUserId, reminderKey)
    }

    /**
     * Sets here the reminders set by hand on another device, and cancels them here when they are
     * cancelled there, also when that happened while this app was closed. What counts as
     * "cancelled there" is decided by [AutoReminders.cancelledInCloud].
     */
    private fun startReminderSync() {
        val seenInCloud = HashSet<String>()
        fun keysOf(items: List<FavoriteItem>): Set<String> = items.mapNotNullTo(HashSet()) { e ->
            RemoteCommands.parseReminderKey(e.itemKey)?.let { (id, start) -> MatchReminderManager.reminderKey(id, start) }
        }
        safeScope.launch {
            cloudFavorites
                .map { cloud -> cloud.copy(items = cloud.items.filter { RemoteCommands.isReminder(it.itemKey) }) }
                .distinctUntilChanged()
                // Before the debounce: the device's cache may show an entry the server drops a moment later.
                .onEach { seenInCloud += keysOf(it.items) }
                .debounce(2_000L)
                .collect { (entries, confirmed) ->
                    val nowMs = System.currentTimeMillis()
                    val cloudKeys = HashMap<String, FavoriteItem>()
                    for (e in entries) {
                        val (streamId, start) = RemoteCommands.parseReminderKey(e.itemKey) ?: continue
                        if (start < nowMs - 2 * 3_600_000L) {
                            cloudRepo.toggleFavorite(currentUserId, e, e.id) // long past: tidy up
                            continue
                        }
                        cloudKeys[MatchReminderManager.reminderKey(streamId, start)] = e
                    }
                    if (confirmed) prefsRepo.adoptOldSyncedReminderKeys(currentUserId, cloudKeys.keys)
                    val scheduled = prefsRepo.scheduledReminderKeys.first()
                    AutoReminders.newlyShared(scheduled, prefsRepo.syncedReminderKeys(currentUserId), cloudKeys.keys, confirmed)
                        .forEach { prefsRepo.addSyncedReminderKey(currentUserId, it) }
                    val synced = prefsRepo.syncedReminderKeys(currentUserId)
                    if (reminderAlarms.canNotify()) {
                        val deletedProviders = prefsRepo.deletedProviders()
                        val present = playlists.value.mapTo(HashSet()) { it.id }
                        for ((key, e) in cloudKeys) {
                            if (key in scheduled) continue
                            if (ProviderCleanup.isOfDeletedProvider(e, deletedProviders, present)) continue
                            val (streamId, start) = RemoteCommands.parseReminderKey(e.itemKey) ?: continue
                            if (start <= nowMs || key in replacedReminderKeys) continue
                            val c = AutoReminders.Candidate(streamId, e.category, e.title, start)
                            if (reminderAlarms.schedule(c)) {
                                val record = ScheduledReminderRecord(key, streamId, e.category, e.title, start)
                                // This device may have set the same match by itself from another source:
                                // the shared one replaces it, so it rings once and cancels everywhere.
                                val match = MatchIdentity.of(record)
                                if (match != null) prefsRepo.scheduledReminderRecords.first()
                                    .filter { it.key !in cloudKeys && it.key !in synced && MatchIdentity.of(it)?.isSameMatch(match) == true }
                                    .forEach {
                                        reminderAlarms.cancel(it.key)
                                        prefsRepo.removeScheduledReminderKey(it.key)
                                    }
                                prefsRepo.addScheduledReminder(record)
                                prefsRepo.addSyncedReminderKey(currentUserId, key)
                            }
                        }
                    }
                    // Cancelled on another device: its shared entry was here and is gone now.
                    // Only shared reminders; ones that exist on this device alone are never touched.
                    // The keys are read first and the cloud after them: time has passed since [entries],
                    // and a reminder shared meanwhile is in the newer list.
                    val shared = prefsRepo.syncedReminderKeys(currentUserId)
                    val latest = cloudFavorites.value
                    val cancelled = AutoReminders.cancelledInCloud(
                        synced = shared,
                        cloudKeys = keysOf(latest.items),
                        confirmed = latest.confirmed,
                        cloudIsEmpty = latest.items.isEmpty(),
                        seenThisRun = seenInCloud,
                        nowMs = System.currentTimeMillis()
                    )
                    for (key in cancelled) {
                        seenInCloud -= key
                        prefsRepo.scheduledReminderRecords.first().firstOrNull { it.key == key }
                            // Not "cancelled by the viewer": the other device may have moved or dropped the match.
                            ?.let { prefsRepo.addAutoReminderSeen(AutoReminders.seenKeys(it.streamId, it.channelName, it.programTitle, it.startTimeMs), nowMs) }
                        reminderAlarms.cancel(key)
                        prefsRepo.removeScheduledReminderKey(key)
                        prefsRepo.removeSyncedReminderKey(currentUserId, key)
                    }
                    // Long past: nothing left to follow.
                    shared.filter { (it.substringAfterLast("::").toLongOrNull() ?: 0L) < nowMs - 2 * 3_600_000L }
                        .forEach { prefsRepo.removeSyncedReminderKey(currentUserId, it) }
                }
        }
    }

    /** Recordings of the active provider (kept in the favourites collection, so every device has them). */
    val recordings: StateFlow<List<RemoteCommands.Recording>> =
        combine(activePlaylistId, rawCloudFavorites) { id, list ->
            if (id == null) emptyList()
            else list.filter { it.playlistId == id }
                .mapNotNull { RemoteCommands.parseRecording(it.itemKey, it.title, it.category, it.id) }
                .sortedByDescending { it.startMs }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * "Record" a programme on a channel with an archive: after it ends it shows under "הקלטות"
     * and plays from the provider's archive (nothing is downloaded to the device).
     */
    fun toggleRecording(channel: CachedChannelEntity, program: CachedEpgEntity) {
        val pl = activePlaylist.value ?: return
        if (pl.playlistType != PlaylistType.XTREAM || !channel.tvArchive) {
            _statusBanner.value = "הקלטה אפשרית רק בערוצים עם ארכיון אצל ספק Xtream."
            return
        }
        val key = RemoteCommands.recordingItemKey(channel.streamId, program.startTimeMs, program.endTimeMs)
        safeScope.launch {
            val existing = rawCloudFavorites.value.firstOrNull { it.itemKey == key }
            if (existing != null) {
                cloudRepo.toggleFavorite(currentUserId, existing, existing.id)
                _statusBanner.value = "ההקלטה של \"${program.title}\" בוטלה."
            } else {
                val item = FavoriteItem(
                    userId = currentUserId,
                    playlistId = pl.id,
                    itemKey = key.take(200),
                    contentType = MediaContentType.LIVE.name,
                    title = program.title.ifBlank { channel.name }.take(200),
                    category = channel.name.take(120)
                )
                val res = cloudRepo.toggleFavorite(currentUserId, item, null)
                _statusBanner.value = if (res.isSuccess) {
                    "\"${program.title}\" יוקלט. אחרי שייגמר הוא יופיע בדף הבית תחת הקלטות."
                } else "ההקלטה לא נשמרה. בדוק חיבור לאינטרנט."
            }
        }
    }

    fun playRecording(rec: RemoteCommands.Recording) {
        val ch = channelById(rec.streamId)
        if (ch == null) {
            _statusBanner.value = "הערוץ של ההקלטה כבר לא נמצא אצל הספק."
            return
        }
        val nowMs = System.currentTimeMillis()
        if (!RemoteCommands.isPlayable(rec, ch.tvArchiveDurationDays, nowMs)) {
            _statusBanner.value = if (rec.endMs > nowMs) "התוכנית עוד לא נגמרה." else "ההקלטה כבר יצאה מהארכיון של הספק."
            return
        }
        playCatchupProgram(
            ch,
            CachedEpgEntity(
                playlistId = activePlaylist.value?.id.orEmpty(),
                channelEpgId = ch.epgChannelId,
                title = rec.title,
                description = "",
                startTimeMs = rec.startMs,
                endTimeMs = rec.endMs
            )
        )
    }

    fun deleteRecording(rec: RemoteCommands.Recording) {
        safeScope.launch {
            rawCloudFavorites.value.filter { it.itemKey == rec.key }.forEach {
                cloudRepo.toggleFavorite(currentUserId, it, it.id)
            }
        }
    }

    val morningSummaryEnabled: StateFlow<Boolean> = prefsRepo.morningSummaryEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setMorningSummaryEnabled(enabled: Boolean) {
        safeScope.launch {
            prefsRepo.setMorningSummaryEnabled(enabled)
            applyMorningSummary(enabled)
            _statusBanner.value = if (enabled) "כל בוקר ב־9:00 תקבל את מה ששווה לראות הערב." else "סיכום הבוקר כבוי."
        }
    }

    /** Saves the channels the morning summary reads (favourites first, then recent ones). */
    private fun startMorningSummarySnapshot() {
        safeScope.launch {
            applyMorningSummary(prefsRepo.morningSummaryEnabled.first())
            combine(activePlaylistId, liveChannels, favorites, watchHistory) { id, chs, favs, hist ->
                if (id == null || chs.isEmpty()) null else listOf(id, chs, favs, hist)
            }
                .debounce(10_000L)
                .filterNotNull()
                .collectLatest { parts ->
                    val id = parts[0] as String
                    @Suppress("UNCHECKED_CAST")
                    val picked = withContext(Dispatchers.Default) {
                        val byId = (parts[1] as List<CachedChannelEntity>).associateBy { it.streamId }
                        val favIds = (parts[2] as List<FavoriteItem>)
                            .filter { it.playlistId == id && it.contentType == MediaContentType.LIVE.name }
                            .map { it.itemKey }
                        val recentIds = (parts[3] as List<WatchProgress>)
                            .filter { it.playlistId == id && it.contentType == MediaContentType.LIVE.name }
                            .map { it.itemKey }
                        (favIds + recentIds).distinct().mapNotNull { byId[it] }.take(30)
                            .map { MorningSummary.Channel(it.streamId, it.epgChannelId, it.name) }
                    }
                    if (picked.isNotEmpty()) prefsRepo.setTonightChannels(id, picked)
                }
        }
    }

    private fun startEpgOffsetReconciler() {
        safeScope.launch {
            var lastTried: Triple<String, Int, Int>? = null
            activePlaylistId
                .flatMapLatest { id ->
                    if (id == null) flowOf(null)
                    else combine(
                        prefsRepo.epgTimeOffsetMinutes,
                        prefsRepo.epgAppliedOffset(id),
                        _syncProgress.map { it.isSyncing }.distinctUntilChanged(),
                        rawLiveChannels.map { it.isNotEmpty() }.distinctUntilChanged()
                    ) { wanted, applied, syncing, hasChannels ->
                        if (syncing || !hasChannels) null else Triple(id, wanted, applied)
                    }
                }
                .debounce(3_000L)
                .filterNotNull()
                .collect { state ->
                    val (_, wanted, applied) = state
                    if (wanted != applied && state != lastTried && !CatalogSync.isRunning) {
                        lastTried = state
                        refreshEpg()
                    }
                }
        }
    }

    fun setExtraEpgUrlAndRefresh(url: String) {
        safeScope.launch {
            prefsRepo.setExtraEpgUrl(url)
            if (activePlaylist.value != null && !_syncProgress.value.isSyncing) {
                refreshEpg()
            } else {
                _statusBanner.value = "כתובת ה-EPG המשלים נשמרה."
            }
        }
    }

    fun setPreferredAudioLanguage(lang: PreferredLanguagePref) {
        safeScope.launch { prefsRepo.setPreferredAudioLanguage(lang) }
    }

    fun setPreferredSubtitleLanguage(lang: PreferredLanguagePref) {
        safeScope.launch { prefsRepo.setPreferredSubtitleLanguage(lang) }
    }

    /** A reminder the viewer cancelled is not set again by itself, also when its match moves. */
    private suspend fun rememberCancelledReminder(streamId: String, channelName: String, title: String, startMs: Long) {
        prefsRepo.addAutoReminderSeen(
            AutoReminders.cancelledKeys(streamId, channelName, title, startMs), System.currentTimeMillis()
        )
    }

    fun toggleMatchReminder(
        context: Context,
        channel: CachedChannelEntity,
        program: CachedEpgEntity
    ) {
        val key = MatchReminderManager.reminderKey(channel.streamId, program.startTimeMs)
        val currentlyScheduled = key in scheduledReminderKeys.value
        safeScope.launch {
            if (currentlyScheduled) {
                rememberCancelledReminder(channel.streamId, channel.name, program.title, program.startTimeMs)
                MatchReminderManager.cancelReminder(context, key)
                prefsRepo.removeScheduledReminderKey(key)
                unpublishReminder(key)
                _statusBanner.value = "התזכורת עבור \"${program.title}\" בוטלה."
            } else {
                val scheduled = MatchReminderManager.scheduleReminder(
                    context = context,
                    channelName = channel.name,
                    programTitle = program.title,
                    streamId = channel.streamId,
                    startTimeMs = program.startTimeMs
                )
                if (scheduled) {
                    prefsRepo.addScheduledReminder(
                        ScheduledReminderRecord(
                            key = key,
                            streamId = channel.streamId,
                            channelName = channel.name,
                            programTitle = program.title,
                            startTimeMs = program.startTimeMs
                        )
                    )
                    publishReminder(channel.streamId, channel.name, program.title, program.startTimeMs)
                    _statusBanner.value = "נקבעה תזכורת 5 דקות לפני \"${program.title}\"."
                } else {
                    _statusBanner.value = "השידור כבר התחיל או הסתיים."
                }
            }
        }
    }

    fun cancelReminderByKey(context: Context, record: ScheduledReminderRecord) {
        safeScope.launch {
            rememberCancelledReminder(record.streamId, record.channelName, record.programTitle, record.startTimeMs)
            MatchReminderManager.cancelReminder(context, record.key)
            prefsRepo.removeScheduledReminderKey(record.key)
            unpublishReminder(record.key)
            _statusBanner.value = "התזכורת עבור \"${record.programTitle}\" בוטלה."
        }
    }

    /** The reminded match in [fixtures]: by id, or the same match from another source. */
    private fun fixtureOf(record: ScheduledReminderRecord, fixtures: List<FootballFixture>): FootballFixture? =
        fixtures.firstOrNull { "fix_${it.eventId}" == record.streamId } ?: fixtures.firstOrNull { record.isFor(it) }

    /** The football hub should open by itself, with this line at its top. Null when there is no such request. */
    private val _footballHubNotice = MutableStateFlow<String?>(null)
    val footballHubNotice: StateFlow<String?> = _footballHubNotice.asStateFlow()

    fun consumeFootballHubNotice() {
        _footballHubNotice.value = null
    }

    fun openReminderTarget(record: ScheduledReminderRecord) {
        safeScope.launch { openReminder(record) }
    }

    /** A match reminder's channel field holds the competition's name, so it is never looked up as a channel. */
    private suspend fun openReminder(record: ScheduledReminderRecord) {
        if (record.isFootballFixture) {
            val fixture = findReminderFixture(record) ?: ReminderFixture.fromRecord(record, System.currentTimeMillis())
            if (fixture != null) {
                startFixtureWatch(fixture, goalReplay = null) { openHubForReminder(record) }
            } else {
                openHubForReminder(record)
            }
            return
        }
        val ch = channelById(record.streamId)
            ?: liveChannels.value.firstOrNull { it.name.equals(record.channelName, ignoreCase = true) }
        if (ch != null) {
            playLiveChannel(ch)
        } else {
            _statusBanner.value = "הערוץ \"${record.channelName}\" לא נמצא בקטלוג הפעיל."
        }
    }

    /**
     * The reminded match from the loaded lists, or else from its own day and league (free
     * scoreboard sources only, Highlightly from cache only). Null when it isn't found in time.
     */
    private suspend fun findReminderFixture(record: ScheduledReminderRecord): FootballFixture? {
        val loaded = footballDays.today.value + footballDays.shown.value + _matchCenterFixtures.value
        fixtureOf(record, loaded)?.let { return it }
        val leagues = ReminderFixture.leaguesFor(record, prefsRepo.followedLeagues.first())
        val day = ReminderFixture.dayOffset(record.startTimeMs, System.currentTimeMillis())
        if (_statusBanner.value == null) _statusBanner.value = SEARCHING_BROADCAST_MESSAGE
        // Its own job, so a hanging network call can't hold the press beyond the wait.
        val search = safeScope.async {
            runCatching {
                // The day before too: ESPN lists a match that starts after midnight here under the previous day.
                listOf(day, day - 1).firstNotNullOfOrNull { offset ->
                    fixtureOf(record, footballApiClient.fetchScoreboards(leagues, offset, QuotaUse.CACHE_ONLY))
                }
            }.getOrNull()
        }
        return withTimeoutOrNull(REMINDER_FIXTURE_WAIT_MS) { search.await() }
    }

    private fun openHubForReminder(record: ScheduledReminderRecord) {
        if (_statusBanner.value == SEARCHING_BROADCAST_MESSAGE) _statusBanner.value = null
        val day = ReminderFixture.dayOffset(record.startTimeMs, System.currentTimeMillis())
        refreshFootballFixtures(if (day in -1..1) day else 0, userInitiated = true)
        val notFound = "לא נמצא ערוץ שמשדר את ${com.example.ui.components.Bidi.isolate(record.programTitle)}."
        // The hub has only yesterday, today and tomorrow.
        _footballHubNotice.value = if (day in -1..1) "$notFound אפשר לחפש את המשחק ברשימה כאן." else notFound
    }

    /**
     * Opens what a reminder points at: from a notification tap (possibly a cold start, so wait for
     * the catalog, and a little for the guide) or from the in-app "starting now" card.
     */
    fun openReminderFromNotification(reminder: ReminderEvents.Reminder) {
        // On to the reminder's programme: no pulling back from it.
        cancelBreak()
        safeScope.launch {
            withTimeoutOrNull(CATALOG_WAIT_MS) { liveChannels.first { it.isNotEmpty() } }
            val record = prefsRepo.scheduledReminderRecords.first()
                .firstOrNull { it.streamId == reminder.streamId }
                ?: ScheduledReminderRecord(
                    key = MatchReminderManager.reminderKey(reminder.streamId, reminder.startTimeMs),
                    streamId = reminder.streamId,
                    channelName = reminder.channelName,
                    programTitle = reminder.programTitle,
                    startTimeMs = reminder.startTimeMs
                )
            // The match's channel is found through the guide, which loads after the channels.
            if (record.isFootballFixture) withTimeoutOrNull(GUIDE_WAIT_MS) { epgByChannelId.first { it.isNotEmpty() } }
            openReminder(record)
        }
    }

    fun toggleMovieWatched(vod: CachedVodEntity) {
        val pl = activePlaylist.value ?: return
        val isWatched = vod.streamId in watchedMovieKeys.value
        safeScope.launch {
            val existing = watchHistory.value.firstOrNull {
                it.playlistId == pl.id &&
                    it.contentType == MediaContentType.MOVIE.name &&
                    it.itemKey == vod.streamId
            }
            if (isWatched) {
                if (existing != null) {
                    cloudRepo.deleteWatchHistoryItem(currentUserId, existing.id)
                }
                _statusBanner.value = "הסרט \"${vod.name}\" סומן כלא נצפה."
            } else {
                val progress = WatchProgress(
                    userId = currentUserId,
                    playlistId = pl.id,
                    itemKey = vod.streamId,
                    contentType = MediaContentType.MOVIE.name,
                    title = vod.name,
                    subtitle = vod.categoryName,
                    posterUrl = vod.posterUrl,
                    streamUrl = vod.streamUrl,
                    positionMs = 3_600_000L,
                    durationMs = 3_600_000L
                )
                cloudRepo.upsertWatchProgress(currentUserId, progress, existing?.id)
                withContext(Dispatchers.IO) { watchNext.remove(progress.itemKey) }
                _statusBanner.value = "הסרט \"${vod.name}\" סומן כנצפה ✓"
            }
        }
    }

    fun toggleEpisodeWatched(series: CachedSeriesEntity, episode: SeriesEpisode) {
        val pl = activePlaylist.value ?: return
        val isWatched = episode.id in watchedEpisodeKeys.value
        safeScope.launch {
            val existing = watchHistory.value.firstOrNull {
                it.playlistId == pl.id &&
                    it.contentType == MediaContentType.EPISODE.name &&
                    it.itemKey == episode.id
            }
            if (isWatched) {
                if (existing != null) {
                    cloudRepo.deleteWatchHistoryItem(currentUserId, existing.id)
                }
            } else {
                val seasonLabel = "עונה ${episode.seasonNum} • פרק ${episode.episodeNum}"
                val progress = WatchProgress(
                    userId = currentUserId,
                    playlistId = pl.id,
                    itemKey = episode.id,
                    contentType = MediaContentType.EPISODE.name,
                    title = series.name,
                    subtitle = "$seasonLabel — ${episode.title}",
                    posterUrl = episode.thumbnailUrl.ifBlank { series.posterUrl },
                    streamUrl = episode.streamUrl,
                    positionMs = ContinueWatching.MARKED_EPISODE_MS,
                    durationMs = ContinueWatching.MARKED_EPISODE_MS,
                    seriesId = series.seriesId,
                    seasonNumber = episode.seasonNum.toLong(),
                    episodeNumber = episode.episodeNum.toLong()
                )
                cloudRepo.upsertWatchProgress(currentUserId, progress, existing?.id)
                withContext(Dispatchers.IO) { watchNext.remove(progress.itemKey) }
            }
        }
    }

    fun togglePinCategory(category: String) {
        val pl = activePlaylist.value ?: return
        val currentPinned = pl.realPinnedCategories.toMutableList()
        val currentHidden = pl.hiddenCategories.toMutableList()
        if (category in currentPinned) {
            currentPinned.remove(category)
        } else {
            currentPinned.add(0, category)
            currentHidden.remove(category) // Pinning unhides automatically
        }
        val mergedPinned = pl.encodePinnedKeepingSettings(currentPinned, pl.cloudFavoriteOrder)
        saveCategoryPrefs(pl.id, mergedPinned, currentHidden)
    }

    fun toggleHideCategory(category: String) {
        val pl = activePlaylist.value ?: return
        val currentPinned = pl.realPinnedCategories.toMutableList()
        val currentHidden = pl.hiddenCategories.toMutableList()
        if (category in currentHidden) {
            currentHidden.remove(category)
        } else {
            currentHidden.add(category)
            currentPinned.remove(category)
        }
        val mergedPinned = pl.encodePinnedKeepingSettings(currentPinned, pl.cloudFavoriteOrder)
        saveCategoryPrefs(pl.id, mergedPinned, currentHidden)
    }

    fun resetCategoryPreferences() {
        val pl = activePlaylist.value ?: return
        val mergedPinned = pl.encodePinnedKeepingSettings(emptyList(), pl.cloudFavoriteOrder)
        // Keep the measured stream qualities that ride along in hiddenCategories.
        val keepTagged = pl.hiddenCategories.filter { it.startsWith(PlaylistProfile.STREAM_QUALITY_PREFIX) }
        saveCategoryPrefs(pl.id, mergedPinned, keepTagged)
        _statusBanner.value = "כל הקטגוריות אופסו להצגה מלאה."
    }

    private fun saveCategoryPrefs(
        playlistId: String,
        pinned: List<String>,
        hidden: List<String>
    ) {
        safeScope.launch {
            // Real hidden categories first, so the rules' 300-entry cap never cuts one of them
            // in favour of the stream-quality entries that ride along in the same list.
            val ordered = hidden.sortedBy { it.startsWith(PlaylistProfile.STREAM_QUALITY_PREFIX) }
            val res = cloudRepo.updateCategoryPreferences(currentUserId, playlistId, pinned, ordered)
            if (res.isFailure) {
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "שמירת העדפות הקטגוריות נכשלה."
            }
        }
    }

    /** A channel was just hidden: the shell says so and offers a way back. */
    private val _hiddenNotice = MutableStateFlow<CachedChannelEntity?>(null)
    val hiddenNotice: StateFlow<CachedChannelEntity?> = _hiddenNotice.asStateFlow()

    fun consumeHiddenNotice() {
        _hiddenNotice.value = null
    }

    /**
     * Takes [channel] out of the lists, the guide, zapping, search and match suggestions on this
     * device. Its favourite and its reminders stay: a reminder still rings and opens the channel, and
     * the favourite shows again once the channel does.
     */
    fun hideChannel(channel: CachedChannelEntity) {
        safeScope.launch {
            prefsRepo.hideChannel(channel.playlistId, HiddenChannel(channel.streamId, channel.name))
            _hiddenNotice.value = channel
        }
    }

    /** Undo right after hiding (perhaps after switching provider meanwhile). */
    fun undoHideChannel(channel: CachedChannelEntity) {
        safeScope.launch { prefsRepo.unhideChannel(channel.playlistId, channel.streamId) }
    }

    /** Shows a hidden channel of the active provider again, or all of them when [streamId] is null. */
    fun restoreHiddenChannel(streamId: String?) {
        val playlistId = hiddenChannelSet.value?.playlistId ?: return
        safeScope.launch { prefsRepo.unhideChannel(playlistId, streamId) }
    }

    /**
     * Saves the provider, makes it the active one and syncs it. A new or changed Xtream login is tried first
     * (unless [skipCheck]), so a typo doesn't replace a working provider. Cancelling the returned
     * job stops the check; once saving has begun it runs to the end.
     */
    fun addOrUpdateProvider(
        name: String,
        type: PlaylistType,
        serverUrl: String,
        username: String,
        password: String,
        epgUrl: String,
        localFileUri: Uri? = null,
        editingId: String = "",
        skipCheck: Boolean = false,
        onComplete: (ProviderSaveResult) -> Unit = {}
    ): Job = safeScope.launch {
        val saved = playlists.value.firstOrNull { it.id == editingId && editingId.isNotBlank() }
        if (!skipCheck && ProviderCheck.isNeeded(saved, type, serverUrl, username, password)) {
            val check = ProviderCheck.xtream(catalogRepo.xtreamClient.okHttpClient, serverUrl, username, password)
            val problem = when (check) {
                ProviderCheck.Ok -> null
                is ProviderCheck.Refused -> ProviderSaveResult.NotSaved(check.message, canSaveAnyway = false)
                is ProviderCheck.Unverified -> ProviderSaveResult.NotSaved(check.message, canSaveAnyway = true)
            }
            if (problem != null) {
                onComplete(problem)
                return@launch
            }
        }
        withContext(NonCancellable) {
            val profile = PlaylistProfile(
                id = editingId,
                userId = currentUserId,
                name = name.trim(),
                type = type.name,
                serverUrl = if (type == PlaylistType.M3U_LOCAL && localFileUri != null) {
                    localFileUri.toString()
                } else {
                    serverUrl.trim()
                },
                username = username.trim(),
                password = password.trim(),
                epgUrl = epgUrl.trim(),
                active = true
            )
            val saveRes = cloudRepo.savePlaylist(currentUserId, profile, playlists.value)
            if (saveRes.isFailure) {
                val message = saveRes.exceptionOrNull()?.localizedMessage ?: "שמירת הספק בענן נכשלה."
                _cloudError.value = message
                val shown = message.takeIf { m -> m.any { it in '\u0590'..'\u05FF' } } ?: "שמירת הספק בענן נכשלה. נסה שוב."
                onComplete(ProviderSaveResult.NotSaved(shown, canSaveAnyway = false))
                return@withContext
            }
            val savedId = saveRes.getOrThrow()
            val savedProfile = profile.copy(id = savedId)
            lastAutoSyncedPlaylistId = savedId
            onComplete(ProviderSaveResult.Saved)
            syncProvider(savedProfile, localFileUri)
        }
    }

    fun selectActiveProvider(playlist: PlaylistProfile) {
        safeScope.launch {
            val res = cloudRepo.setActivePlaylist(currentUserId, playlist.id, playlists.value)
            if (res.isFailure) {
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "החלפת ספק נכשלה."
            } else {
                _statusBanner.value = "הספק \"${playlist.name}\" הופעל."
            }
        }
    }

    fun deleteProvider(playlist: PlaylistProfile) {
        safeScope.launch {
            val cloud = rawCloudFavorites.value
            val history = watchHistory.value
            val wasActive = activePlaylist.value?.id == playlist.id
            // Before the wait: if the app is closed meanwhile, the next start finishes the clean-up.
            prefsRepo.markProviderDeleted(playlist.id)
            // The widget's channel names came from its guide. Before the next provider's names arrive.
            if (wasActive) forgetWidgetChannels()
            // Offline the deletion waits in Firestore's queue and never answers: a few seconds are
            // enough to hear that it was refused, and then nothing is removed here either.
            val deletion = safeScope.async { cloudRepo.deletePlaylist(currentUserId, playlist.id) }
            val res = withTimeoutOrNull(PROVIDER_DELETE_WAIT_MS) { deletion.await() }
            if (res?.isFailure == true) {
                prefsRepo.unmarkProviderDeleted(playlist.id)
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "מחיקת הספק נכשלה."
                return@launch
            }
            val reminders = providerCleanup.run(playlist.id, currentUserId, cloud, history)
            _shortEpgByPlaylist.update { it - playlist.id }
            _statusBanner.value = "הספק \"${playlist.name}\" נמחק." + when (reminders) {
                0 -> ""
                1 -> " תזכורת אחת שלו בוטלה."
                else -> " $reminders תזכורות שלו בוטלו."
            }
            // After the clean-up, so a late refusal never syncs channels that are then wiped.
            if (res == null) safeScope.launch {
                // Refused only now: the provider is back in the list, so bring its channels back too.
                val late = deletion.await()
                if (late.isFailure) {
                    prefsRepo.unmarkProviderDeleted(playlist.id)
                    _cloudError.value = late.exceptionOrNull()?.localizedMessage ?: "מחיקת הספק נכשלה."
                    syncProvider(playlist)
                }
            }
        }
    }

    private data class SyncFailure(val playlistId: String, val message: String, val atMs: Long)
    private val _lastSyncError = MutableStateFlow<SyncFailure?>(null)
    /**
     * Plain-Hebrew reason the last manual sync of the ACTIVE provider failed; stays on screen (with
     * "נסה שוב") until any sync of it succeeds (button, background job) or another provider is active.
     */
    val lastSyncError: StateFlow<String?> =
        combine(_lastSyncError, activePlaylist, prefsRepo.lastLocalSyncMs) { failure, pl, lastOkMs ->
            failure?.takeIf { it.playlistId == pl?.id && lastOkMs < it.atMs }?.message
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun syncProvider(profile: PlaylistProfile? = activePlaylist.value, localUri: Uri? = null) {
        val target = profile ?: return
        if (_syncProgress.value.isSyncing) return
        if (CatalogSync.isSyncing(target.id)) {
            _statusBanner.value = BACKGROUND_SYNC_RUNNING_MESSAGE
            return
        }
        if (CatalogSync.isRunning) {
            _syncProgress.value = SyncProgress(true, "ממתין לסיום הסנכרון שרץ ברקע...", 0f)
        }
        safeScope.launch {
            val outcome = CatalogSync.run(
                profile = target,
                userId = currentUserId,
                catalogRepo = catalogRepo,
                prefsRepo = prefsRepo,
                cloudRepo = cloudRepo,
                localFileUri = localUri,
                waitIfBusy = true
            ) { progress ->
                _syncProgress.value = progress
            }
            when (outcome) {
                is CatalogSync.Outcome.Success -> {
                    outcome.accountInfo?.let { _accountInfo.value = it }
                    _lastSyncError.value = null
                    _statusBanner.value = "הקטלוג של \"${target.name}\" סונכרן בהצלחה."
                }
                is CatalogSync.Outcome.Failure -> {
                    // An ended account still shows its status and date in the settings.
                    (outcome.error as? ProviderRefusedException)?.accountInfo?.let { _accountInfo.value = it }
                    val friendly = SyncErrorText.friendly(outcome.error)
                    _lastSyncError.value = SyncFailure(target.id, friendly, System.currentTimeMillis())
                    _cloudError.value = friendly
                }
                CatalogSync.Outcome.AlreadyRunning -> {
                    _syncProgress.value = SyncProgress()
                    _statusBanner.value = BACKGROUND_SYNC_RUNNING_MESSAGE
                }
            }
        }
    }

    fun refreshEpg() {
        val target = activePlaylist.value ?: return
        if (_syncProgress.value.isSyncing) return
        if (CatalogSync.isRunning) {
            _statusBanner.value = BACKGROUND_SYNC_RUNNING_MESSAGE
            return
        }
        safeScope.launch {
            val backupEpgUrl = prefsRepo.extraEpgUrl.first()
            val includeIsraeli = prefsRepo.autoIsraeliEpg.first()
            val channelsForEpg = rawLiveChannels.value.ifEmpty { liveChannels.value }
            val offsetUsed = prefsRepo.epgTimeOffsetMinutes.first()
            val res = CatalogSync.tryExclusive {
                withContext(Dispatchers.Default) {
                    catalogRepo.refreshEpgOnly(
                        profile = target,
                        channels = channelsForEpg,
                        extraEpgUrl = backupEpgUrl,
                        includeIsraeliEpg = includeIsraeli,
                        providerEpgOffsetMinutes = offsetUsed,
                        storedEpgOffsetMinutes = prefsRepo.epgAppliedOffset(target.id).first()
                    ) { progress ->
                        _syncProgress.value = progress
                    }
                }
            }
            if (res == null) {
                _statusBanner.value = BACKGROUND_SYNC_RUNNING_MESSAGE
            } else if (res.isSuccess) {
                if (catalogRepo.providerGuideStored(target.id)) prefsRepo.setEpgAppliedOffset(target.id, offsetUsed)
                val summary = res.getOrNull()
                val count = summary?.totalPrograms ?: 0
                val charltonPart = if (summary != null && summary.charltonBucketsTotal > 0) {
                    " • ספורט 1–4: ${summary.charltonBucketsCovered}/${summary.charltonBucketsTotal}"
                } else {
                    ""
                }
                val sourcesBreakdown = summary?.sourceBreakdown.orEmpty()
                if (sourcesBreakdown.isNotBlank()) {
                    prefsRepo.setLastEpgSources("$sourcesBreakdown$charltonPart")
                }
                if (count > 0) {
                    prefsRepo.setEpgParserVersion(CURRENT_EPG_PARSER_VERSION)
                }
                val sourcesPart = if (sourcesBreakdown.isNotBlank()) {
                    " ($sourcesBreakdown)"
                } else {
                    ""
                }
                _statusBanner.value = if (count > 0) {
                    "לוח השידורים עודכן: $count תוכניות$charltonPart$sourcesPart"
                } else {
                    "לא נמצאו תוכניות חדשות במדריך השידורים."
                }
            } else {
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "עדכון לוח השידורים נכשל."
            }
        }
    }

    // --- FAVORITES ---

    fun isFavorite(contentType: MediaContentType, itemKey: String): Boolean {
        return favoriteCompositeKey(contentType, itemKey) in favoriteKeys.value
    }

    fun toggleFavorite(
        contentType: MediaContentType,
        itemKey: String,
        title: String,
        category: String,
        posterUrl: String,
        streamUrl: String
    ) {
        val pl = activePlaylist.value ?: return
        val normalizedType = if (contentType == MediaContentType.EPISODE) {
            MediaContentType.SERIES
        } else {
            contentType
        }
        val compositeKey = favoriteCompositeKey(normalizedType, itemKey)
        val scopedKey = "${pl.id}::$compositeKey"
        val currentlyFav = compositeKey in favoriteKeys.value
        val desiredFav = !currentlyFav

        // Immediate optimistic UI update (0ms feedback across all screens)
        _optimisticFavorites.value = _optimisticFavorites.value + (scopedKey to desiredFav)

        val existingDocId = if (currentlyFav) {
            favorites.value.firstOrNull {
                it.playlistId == pl.id &&
                    it.contentType == normalizedType.name &&
                    it.itemKey == itemKey
            }?.id ?: com.example.data.cloud.sanitizeFirestoreDocId(
                "${normalizedType.name.lowercase()}_${pl.id}_$itemKey"
            )
        } else {
            null
        }

        safeScope.launch {
            val item = FavoriteItem(
                userId = currentUserId,
                playlistId = pl.id,
                itemKey = itemKey,
                contentType = normalizedType.name,
                title = title,
                category = category,
                posterUrl = posterUrl,
                streamUrl = streamUrl
            )
            val res = cloudRepo.toggleFavorite(currentUserId, item, existingDocId)
            if (res.isFailure) {
                // Revert optimistic override on failure
                _optimisticFavorites.value = _optimisticFavorites.value - scopedKey
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "עדכון מועדפים נכשל."
            }
        }
    }

    fun toggleWatchlist(
        contentType: MediaContentType,
        itemKey: String,
        title: String,
        category: String,
        posterUrl: String,
        streamUrl: String
    ) {
        val pl = activePlaylist.value ?: return
        val normalizedType = if (contentType == MediaContentType.EPISODE) {
            MediaContentType.SERIES
        } else {
            contentType
        }
        val compositeKey = favoriteCompositeKey(normalizedType, itemKey)
        val scopedKey = "${pl.id}::$compositeKey"
        val currentlyInWatchlist = compositeKey in watchlistKeys.value
        val desiredState = !currentlyInWatchlist

        _optimisticWatchlist.value = _optimisticWatchlist.value + (scopedKey to desiredState)

        val prefixedKey = "${PlaylistProfile.WATCHLIST_KEY_PREFIX}$itemKey"
        val existingDocId = if (currentlyInWatchlist) {
            rawCloudFavorites.value.firstOrNull {
                it.playlistId == pl.id &&
                    it.contentType == normalizedType.name &&
                    it.itemKey == prefixedKey
            }?.id ?: com.example.data.cloud.sanitizeFirestoreDocId(
                "${normalizedType.name.lowercase()}_${pl.id}_$prefixedKey"
            )
        } else {
            null
        }

        safeScope.launch {
            val item = FavoriteItem(
                userId = currentUserId,
                playlistId = pl.id,
                itemKey = prefixedKey,
                contentType = normalizedType.name,
                title = title,
                category = category,
                posterUrl = posterUrl,
                streamUrl = streamUrl
            )
            val res = cloudRepo.toggleFavorite(currentUserId, item, existingDocId)
            if (res.isFailure) {
                _optimisticWatchlist.value = _optimisticWatchlist.value - scopedKey
                _cloudError.value = res.exceptionOrNull()?.localizedMessage ?: "עדכון רשימת הצפייה נכשל."
            } else {
                _statusBanner.value = if (desiredState) {
                    "\"$title\" נוסף לרשימת הצפייה מאוחר יותר."
                } else {
                    "\"$title\" הוסר מרשימת הצפייה מאוחר יותר."
                }
            }
        }
    }

    // --- DETAILS OVERLAYS ---

    fun openMovieDetails(vod: CachedVodEntity) {
        val pl = activePlaylist.value ?: return
        safeScope.launch {
            _detailOverlay.showLoaded(DetailOverlayState.Loading(vod.name, vod.uid)) {
                DetailOverlayState.Movie(vod, catalogRepo.loadVodDetails(pl, vod))
            }
        }
    }

    fun openSeriesDetails(series: CachedSeriesEntity) {
        val pl = activePlaylist.value ?: return
        safeScope.launch {
            _detailOverlay.showLoaded(DetailOverlayState.Loading(series.name, series.uid)) {
                try {
                    val details = catalogRepo.loadSeriesDetails(pl, series)
                    loadedSeries.value = pl.id to details.seasons
                    DetailOverlayState.Series(series, details)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    DetailOverlayState.Error(SyncErrorText.seriesDetails(e), series)
                }
            }
        }
    }

    /** "Next episode" on Home: the series page picks which one, from the episodes as they are now. */
    fun openSeriesOf(progress: WatchProgress) {
        safeScope.launch {
            openSeriesDetails(withContext(Dispatchers.Default) {
                seriesOf(progress.playlistId, progress.seriesId, progress.title, progress.posterUrl)
            })
        }
    }

    /** The series of an episode: from the catalog, else (hidden, not synced yet) from what is known about the episode. */
    private fun seriesOf(playlistId: String, seriesId: String, title: String, posterUrl: String): CachedSeriesEntity =
        rawSeriesList.value.firstOrNull { it.playlistId == playlistId && it.seriesId == seriesId }
            ?: CachedSeriesEntity(
                uid = "${playlistId}_series_$seriesId",
                playlistId = playlistId,
                seriesId = seriesId,
                name = title,
                categoryName = "",
                posterUrl = posterUrl,
                backdropUrl = "",
                plot = "",
                genre = "",
                rating = "",
                releaseDate = "",
                directStreamUrl = ""
            )

    fun dismissDetails() {
        _detailOverlay.value = DetailOverlayState.None
    }

    // --- PLAYBACK, SMART ZAPPING, CATCH-UP & MULTI-VIEW ---

    val zapChannelList: StateFlow<List<CachedChannelEntity>> = combine(
        _zapContextChannels,
        liveChannels
    ) { ctx, all ->
        if (ctx.isNullOrEmpty()) {
            all
        } else {
            val allById = all.associateBy { it.streamId }
            ctx.mapNotNull { allById[it.streamId] }.distinctBy { it.uid }.ifEmpty { all }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun playLiveChannel(
        channel: CachedChannelEntity,
        contextChannels: List<CachedChannelEntity>? = null,
        preserveContext: Boolean = false
    ) {
        val pl = activePlaylist.value ?: return
        previousChannel.onOpen(_activePlayback.value, pl.id, channel.streamId) { id ->
            liveChannels.value.firstOrNull { it.streamId == id }
        }
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        if (channel.streamId !in activeMatchChannelIds) {
            // Different channel than the one picked for the current match: forget that match so
            // the stats drawer re-detects it from what this channel is airing.
            _activeMatchFixture.value = null
            _activeMatchDetails.value = null
            _suggestedMatchIds.value = emptyList()
            activeMatchChannelIds = emptySet()
            activeMatchAutoDetected = false
        }
        watchTargetJob?.cancel()
        _shownFixtureWatchTarget.value = null
        zapAnchor = null
        if (!preserveContext) {
            _zapContextChannels.value = contextChannels?.takeIf { it.isNotEmpty() }
        }
        val req = PlaybackRequest(
            playlistId = pl.id,
            itemKey = channel.streamId,
            contentType = MediaContentType.LIVE,
            title = channel.name,
            subtitle = channel.categoryName,
            posterUrl = channel.logoUrl,
            streamUrl = channel.streamUrl,
            startPositionMs = 0L,
            epgChannelId = channel.epgChannelId,
            isCatchup = false
        )
        _activePlayback.value = req
        safeScope.launch { prefsRepo.setLastWatchedChannel(channel.playlistId, channel.streamId) }
        savePlaybackProgress(
            request = req,
            positionMs = 0L,
            durationMs = 0L
        )
        loadShortEpgIfNeeded(pl, channel)
    }

    fun switchToPreviousChannel() {
        val prev = previousLiveChannel.value ?: return
        playLiveChannel(prev, preserveContext = true)
    }

    fun moveFavoriteChannel(streamId: String, moveUp: Boolean) {
        safeScope.launch {
            val favSet = favoriteKeys.value
            val currentFavs = namedLiveChannels.value
                .filter { favoriteCompositeKey(MediaContentType.LIVE, it.streamId) in favSet }
            if (currentFavs.size < 2) return@launch
            val savedOrder = favoriteChannelOrderPref.value
            val rankMap = savedOrder.withIndex().associate { (i, id) -> id to i }
            val orderedIds = currentFavs
                .sortedWith(compareBy<CachedChannelEntity> { rankMap[it.streamId] ?: Int.MAX_VALUE }.thenBy { it.number })
                .map { it.streamId }
                .let { all ->
                    val visible = all.filterTo(HashSet()) { hiddenChannelSet.value?.contains(it) != true }
                    FavoriteOrder.move(all, visible, streamId, moveUp)
                } ?: return@launch
            prefsRepo.setFavoriteChannelOrder(orderedIds)
            // Sync favorite order to Firestore across Phone & Android TV
            val pl = activePlaylist.value
            if (pl != null) {
                val mergedPinned = pl.encodePinnedKeepingSettings(pl.realPinnedCategories, orderedIds)
                cloudRepo.updateCategoryPreferences(currentUserId, pl.id, mergedPinned, pl.hiddenCategories)
            }
        }
    }

    fun resetFavoriteChannelOrder() {
        safeScope.launch {
            prefsRepo.setFavoriteChannelOrder(emptyList())
            val pl = activePlaylist.value
            if (pl != null) {
                val mergedPinned = pl.encodePinnedKeepingSettings(pl.realPinnedCategories, emptyList())
                cloudRepo.updateCategoryPreferences(currentUserId, pl.id, mergedPinned, pl.hiddenCategories)
            }
            _statusBanner.value = "סדר המועדפים אופס לברירת המחדל."
        }
    }

    fun playStartOverForActiveChannel() {
        val req = _activePlayback.value ?: return
        if (req.contentType != MediaContentType.LIVE || req.isCatchup) return
        val ch = channelById(req.itemKey) ?: return
        val currentProg = findNowNextForChannel(
            epgChannelId = ch.streamId,
            epgMap = epgByChannelId.value,
            fallbackKey = ch.epgChannelId
        ).current
        if (currentProg == null) {
            _statusBanner.value = "אין מידע על התוכנית הנוכחית להפעלה מהתחלה."
            return
        }
        playCatchupProgram(ch, currentProg)
    }

    fun openCatchupArchive(channel: CachedChannelEntity) {
        val pl = activePlaylist.value ?: return
        if (pl.playlistType != PlaylistType.XTREAM) {
            _statusBanner.value = "הפעלת ארכיון (Catch-Up) נתמכת בספקי Xtream Codes בלבד."
            return
        }
        if (!channel.tvArchive) {
            _statusBanner.value = "לערוץ ${channel.name} אין ארכיון אצל הספק."
            return
        }
        safeScope.launch {
            _catchupDialogState.showLoaded(CatchupDialogState.Loading(channel)) {
                val nowMs = System.currentTimeMillis()
                val remotePrograms = catalogRepo.xtreamClient.fetchChannelArchiveEpg(
                    playlistId = pl.id,
                    channel = channel,
                    serverUrl = pl.serverUrl,
                    username = pl.username,
                    password = pl.password
                )
                val cachedPast = (epgByChannelId.value[channel.epgChannelId].orEmpty() +
                    epgByChannelId.value[channel.streamId].orEmpty())
                    .filter { it.endTimeMs <= nowMs }

                val merged = (remotePrograms + cachedPast)
                    .distinctBy { it.startTimeMs }
                    .sortedByDescending { it.startTimeMs }

                CatchupDialogState.Ready(channel, merged)
            }
        }
    }

    fun openCatchupArchiveByStreamId(streamId: String) {
        val ch = channelById(streamId) ?: return
        openCatchupArchive(ch)
    }

    fun dismissCatchupArchive() {
        _catchupDialogState.value = CatchupDialogState.None
    }

    fun playManualCatchupOffset(channel: CachedChannelEntity, hoursAgo: Int, durationMinutes: Int = 60) {
        val nowMs = System.currentTimeMillis()
        val startMs = nowMs - hoursAgo * 3_600_000L
        val syntheticProg = CachedEpgEntity(
            playlistId = channel.playlistId,
            channelEpgId = channel.epgChannelId.ifBlank { channel.streamId },
            title = if (hoursAgo == 24) "אתמול באותה שעה" else "לפני $hoursAgo שעות",
            description = "",
            startTimeMs = startMs,
            endTimeMs = startMs + durationMinutes * 60_000L
        )
        _catchupDialogState.value = CatchupDialogState.None
        playCatchupProgram(channel, syntheticProg)
    }

    /** Live paused for a while: continue from the pause point through the archive. */
    fun resumeLiveFromPause(pausedAtMs: Long) {
        val req = _activePlayback.value ?: return
        if (req.contentType != MediaContentType.LIVE || req.isCatchup) return
        val ch = channelById(req.itemKey) ?: return
        val start = pausedAtMs - com.example.ui.player.LivePause.REWIND_MS
        val program = CachedEpgEntity(
            playlistId = req.playlistId,
            channelEpgId = ch.epgChannelId,
            title = req.title,
            description = "",
            startTimeMs = start,
            endTimeMs = start + com.example.ui.player.LivePause.TIMESHIFT_LENGTH_MIN * 60_000L
        )
        playCatchupProgram(ch, program)
        _statusBanner.value = "ממשיך מהרגע שעצרת (" +
            com.example.ui.player.LivePause.behindText(pausedAtMs, System.currentTimeMillis()) + ")"
    }

    /** From catch-up or a paused live stream back to the live broadcast of the same channel. */
    fun returnToLive() {
        val req = _activePlayback.value ?: return
        val streamId = req.itemKey.removePrefix("catchup_").substringBeforeLast('_')
        val ch = channelById(streamId) ?: return
        // Same channel as before: up/down stay in the list it was opened from.
        val anchor = zapAnchor?.takeIf { it.playingId == streamId }
        playLiveChannel(ch, contextChannels = ZapNavigator.contextFor(_zapContextChannels.value, anchor?.chosenId ?: streamId))
        zapAnchor = anchor
    }

    fun playCatchupProgram(channel: CachedChannelEntity, program: CachedEpgEntity) {
        val pl = activePlaylist.value ?: return
        if (pl.playlistType != PlaylistType.XTREAM) {
            _statusBanner.value = "הפעלת ארכיון (Catch-Up) נתמכת בספקי Xtream Codes בלבד."
            return
        }
        if (!channel.tvArchive) {
            _statusBanner.value = "לערוץ ${channel.name} אין ארכיון (Catch-Up) אצל הספק."
            return
        }
        _catchupDialogState.value = CatchupDialogState.None
        safeScope.launch {
        val durationMin = (((program.endTimeMs - program.startTimeMs) / 60_000L).toInt()).coerceAtLeast(5)
        val catchupUrl = XtreamClient.buildCatchupUrl(
            serverUrl = pl.serverUrl,
            username = pl.username,
            password = pl.password,
            streamId = channel.streamId,
            startTimeMs = program.startTimeMs,
            durationMinutes = durationMin,
            serverTimeZone = XtreamClient.resolveServerTimeZone(prefsRepo.serverTimezone(pl.id))
        )
        previousChannel.onOpen(_activePlayback.value, pl.id, channel.streamId) { id ->
            liveChannels.value.firstOrNull { it.streamId == id }
        }
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        _activePlayback.value = PlaybackRequest(
            playlistId = pl.id,
            itemKey = "catchup_${channel.streamId}_${program.startTimeMs}",
            contentType = MediaContentType.LIVE,
            title = program.title.ifBlank { channel.name },
            subtitle = "${channel.name} • ארכיון (Catch-Up)",
            posterUrl = channel.logoUrl,
            streamUrl = catchupUrl,
            startPositionMs = 0L,
            epgChannelId = channel.epgChannelId,
            isCatchup = true
        )
        }
    }

    private fun loadShortEpgIfNeeded(pl: PlaylistProfile, channel: CachedChannelEntity) {
        if (pl.playlistType != PlaylistType.XTREAM) return
        val existing = findNowNextForChannel(channel.streamId, epgByChannelId.value, fallbackKey = channel.epgChannelId)
        if (existing.current != null) return
        safeScope.launch {
            val fetched = catalogRepo.xtreamClient.fetchShortEpgForChannel(
                playlistId = pl.id,
                channel = channel,
                serverUrl = pl.serverUrl,
                username = pl.username,
                password = pl.password
            )
            if (fetched.isNotEmpty()) {
                _shortEpgByPlaylist.update { EpgMaps.addShortGuides(it, pl.id, mapOf(channel.streamId to fetched)) }
            }
        }
    }

    fun playMovie(vod: CachedVodEntity, resumeMs: Long? = null) {
        val pl = activePlaylist.value ?: return
        val saved = watchHistory.value.firstOrNull {
            it.playlistId == pl.id &&
                it.contentType == MediaContentType.MOVIE.name &&
                it.itemKey == vod.streamId
        }
        val startMs = resumeMs ?: ContinueWatching.resumePositionMs(saved)
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        _activePlayback.value = PlaybackRequest(
            playlistId = pl.id,
            itemKey = vod.streamId,
            contentType = MediaContentType.MOVIE,
            title = vod.name,
            subtitle = vod.categoryName,
            posterUrl = vod.posterUrl,
            streamUrl = vod.streamUrl,
            startPositionMs = startMs
        )
    }

    fun playSeriesEpisode(
        series: CachedSeriesEntity,
        episode: SeriesEpisode,
        allSeasons: Map<Int, List<SeriesEpisode>> = emptyMap(),
        fromStart: Boolean = false
    ) {
        val saved = watchHistory.value.firstOrNull {
            it.playlistId == series.playlistId &&
                it.contentType == MediaContentType.EPISODE.name &&
                it.itemKey == episode.id
        }
        val nextInfo = NextEpisode.after(series, episode.id, episode.seasonNum, allSeasons)
        val seasonLabel = "עונה ${episode.seasonNum} • פרק ${episode.episodeNum}"
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        _activePlayback.value = PlaybackRequest(
            playlistId = series.playlistId,
            itemKey = episode.id,
            contentType = MediaContentType.EPISODE,
            title = series.name,
            subtitle = "$seasonLabel — ${episode.title}",
            posterUrl = episode.thumbnailUrl.ifBlank { series.posterUrl },
            streamUrl = episode.streamUrl,
            startPositionMs = if (fromStart) 0L else ContinueWatching.resumePositionMs(saved),
            seriesId = series.seriesId,
            seasonNumber = episode.seasonNum,
            episodeNumber = episode.episodeNum,
            nextEpisode = nextInfo
        )
    }

    /**
     * An episode resumed from the history knows its series only by id. Loads the series in the
     * background and adds the next episode, if that episode is still the one playing.
     */
    private fun loadNextEpisodeFor(request: PlaybackRequest) {
        if (request.contentType != MediaContentType.EPISODE || request.seriesId.isBlank()) return
        val pl = playlists.value.firstOrNull { it.id == request.playlistId } ?: return
        if (pl.playlistType != PlaylistType.XTREAM) return
        safeScope.launch {
            val next = withContext(Dispatchers.Default) {
                val series = seriesOf(request.playlistId, request.seriesId, request.title, request.posterUrl)
                try {
                    val seasons = catalogRepo.loadSeriesDetails(pl, series).seasons
                    loadedSeries.value = pl.id to seasons
                    NextEpisode.afterId(series, request.itemKey, seasons)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null // The episode plays on, just without a next one.
                }
            } ?: return@launch
            _activePlayback.update { NextEpisode.attach(it, request.playlistId, request.itemKey, next) }
        }
    }

    fun playNextEpisode() {
        val next = _activePlayback.value?.nextEpisode ?: return
        playSeriesEpisode(next.series, next.episode, next.allSeasons)
    }

    fun resumeWatchProgress(progress: WatchProgress) {
        if (MediaContentType.fromRaw(progress.contentType) == MediaContentType.LIVE) {
            startResumed(progress)
            return
        }
        val before = _activePlayback.value
        safeScope.launch {
            val current = progress.copy(streamUrl = currentStreamUrl(progress))
            // Something else was started (or closed) during the lookup.
            if (_activePlayback.value === before) startResumed(current)
        }
    }

    /**
     * The link of a movie or episode from the history. The saved one holds the provider address
     * and login of the day it was watched, so it stops working when they change.
     */
    private suspend fun currentStreamUrl(progress: WatchProgress): String {
        val isMovie = MediaContentType.fromRaw(progress.contentType) == MediaContentType.MOVIE
        // From a launcher card the app may have just started: wait for the profile.
        val pl = withTimeoutOrNull(PROFILE_WAIT_MS) { playlists.first { it.isNotEmpty() } }
            ?.firstOrNull { it.id == progress.playlistId }
        if (pl?.playlistType == PlaylistType.XTREAM) {
            XtreamClient.refreshStreamUrl(
                kind = if (isMovie) "movie" else "series",
                savedUrl = progress.streamUrl,
                id = progress.itemKey,
                serverUrl = pl.serverUrl,
                username = pl.username,
                password = pl.password
            )?.let { return it }
        }
        if (!isMovie) return progress.streamUrl
        // The catalog is only as fresh as this device's last sync, so it comes after the profile.
        val cached = try {
            catalogRepo.vodStreamUrl(progress.playlistId, progress.itemKey)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return cached ?: progress.streamUrl
    }

    /** Opened from an icon shortcut: that is what the viewer wants to see, not auto-play. */
    private var openedByShortcut = false

    fun onShortcutOpened() {
        openedByShortcut = true
    }

    /** The "last channel" icon shortcut. On a cold start it waits for the channels. */
    fun playLastChannel() {
        val before = _activePlayback.value
        safeScope.launch {
            val channels = withTimeoutOrNull(CATALOG_WAIT_MS) { liveChannels.first { it.isNotEmpty() } }.orEmpty()
            val lastId = prefsRepo.lastWatchedChannelId.first()
            val lastPlaylistId = prefsRepo.lastWatchedPlaylistId.first()
            val target = ContinueWatching.lastChannel(channels, lastId, lastPlaylistId, emptyList())
                // Not watched on this device yet: the account's history, which may still be loading.
                ?: withTimeoutOrNull(PROFILE_WAIT_MS) { watchHistory.first { it.isNotEmpty() } }
                    ?.let { ContinueWatching.lastChannel(channels, lastId, lastPlaylistId, it) }
            // Something else was started during the wait.
            if (_activePlayback.value !== before || _multiViewChannels.value.isNotEmpty()) return@launch
            when {
                target != null -> playLiveChannel(target)
                activePlaylist.value == null -> Unit // Home already asks to add a provider.
                channels.isEmpty() -> _statusBanner.value = "רשימת הערוצים עוד לא נטענה. נסה שוב בעוד רגע."
                else -> _statusBanner.value = "עוד לא צפית בערוץ, אז אין ערוץ אחרון לפתוח."
            }
        }
    }

    private fun startResumed(progress: WatchProgress) {
        val type = MediaContentType.fromRaw(progress.contentType)
        val matchedChannel = if (type == MediaContentType.LIVE) {
            channelById(progress.itemKey)?.takeIf { ContinueWatching.isOf(progress.playlistId, it.playlistId) }
        } else {
            null
        }
        if (type == MediaContentType.LIVE) {
            // Not opened from a channel list: up/down go through all the channels.
            _zapContextChannels.value = null
            zapAnchor = null
            previousChannel.onOpen(_activePlayback.value, progress.playlistId, progress.itemKey) { id ->
                liveChannels.value.firstOrNull { it.streamId == id }
            }
        }
        val epgId = matchedChannel?.epgChannelId.orEmpty()
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = emptyList()
        val request = PlaybackRequest(
            playlistId = progress.playlistId,
            itemKey = progress.itemKey,
            contentType = type,
            title = matchedChannel?.name ?: progress.title,
            subtitle = matchedChannel?.categoryName ?: progress.subtitle,
            posterUrl = matchedChannel?.logoUrl?.ifBlank { progress.posterUrl } ?: progress.posterUrl,
            streamUrl = matchedChannel?.streamUrl?.ifBlank { progress.streamUrl } ?: progress.streamUrl,
            startPositionMs = if (type == MediaContentType.LIVE) 0L else ContinueWatching.resumePositionMs(progress),
            epgChannelId = epgId,
            seriesId = progress.seriesId,
            seasonNumber = progress.seasonNumber.toInt(),
            episodeNumber = progress.episodeNumber.toInt()
        )
        _activePlayback.value = request
        loadNextEpisodeFor(request)
        val pl = activePlaylist.value
        if (pl != null && matchedChannel != null) {
            loadShortEpgIfNeeded(pl, matchedChannel)
        }
    }

    private val _zapPreview = MutableStateFlow<CachedChannelEntity?>(null)
    /** Channel the viewer is zapping to (shown at once); it starts playing once the presses stop. */
    val zapPreview: StateFlow<CachedChannelEntity?> = _zapPreview.asStateFlow()
    private var zapJob: Job? = null
    private var zapBase: PlaybackRequest? = null

    /**
     * Up/down zapping. Each press moves the preview at once, but the stream only starts once the
     * presses stop for [ZAP_SETTLE_MS]: pressing up three times loads one stream, not three (and
     * writes history once), which matters a lot on a weak TV box.
     */
    fun zapChannel(delta: Int) {
        val current = _activePlayback.value ?: return
        if (current.contentType != MediaContentType.LIVE || current.isCatchup) return
        val channels = zapChannelList.value.ifEmpty { liveChannels.value }
        if (channels.isEmpty()) return
        // A preview from before another play/close no longer applies.
        if (zapBase !== current) _zapPreview.value = null
        if (_zapPreview.value == null) zapBase = current
        val preview = _zapPreview.value?.streamId
        val target = ZapNavigator.next(
            context = channels,
            all = liveChannels.value,
            playingId = preview ?: current.itemKey,
            anchorId = if (preview == null) zapAnchor?.chosenFor(current.itemKey) else null,
            delta = delta
        ) ?: return
        _zapPreview.value = target
        zapJob?.cancel()
        zapJob = safeScope.launch {
            delay(ZAP_SETTLE_MS)
            _zapPreview.value = null
            // Only if nothing else happened meanwhile (another channel picked, multiview, closed).
            val stillSame = _activePlayback.value === zapBase
            zapBase = null
            if (stillSame && target.streamId != current.itemKey) {
                playLiveChannel(target, preserveContext = true)
            }
        }
    }

    // --- "הפסקה": LEAVE FOR THE ADS OR HALF-TIME AND COME BACK ---

    private fun watching(): Flow<Watching> = combine(_activePlayback, _multiViewChannels) { req, multi ->
        when {
            multi.isNotEmpty() -> Watching.Other
            req == null -> Watching.Nothing
            req.contentType != MediaContentType.LIVE -> Watching.Other
            // Its archive ("start over", a long pause) is still that channel.
            else -> Watching.Channel(
                if (req.isCatchup) req.itemKey.removePrefix("catchup_").substringBeforeLast('_') else req.itemKey
            )
        }
    }.distinctUntilChanged()

    private fun startBreakTracking() {
        safeScope.launch {
            watching().collectLatest { now ->
                // Going to split screen empties the player a moment before the channels are set.
                if (now == Watching.Nothing) delay(100L)
                matchBreak.onWatching(now, SystemClock.elapsedRealtime())
                _halfTimeOffer.update { offer -> offer?.takeIf { now == Watching.Channel(it.streamId) } }
                publishBreak()
            }
        }
        safeScope.launch {
            activePlaylist.collect {
                matchBreak.onProvider(it?.id)
                publishBreak()
            }
        }
    }

    private fun publishBreak() {
        _breakUi.value = matchBreak.ui(SystemClock.elapsedRealtime())
    }

    private fun breakTargetNow(): BreakTarget? {
        // Already away: a new choice only changes the time, not where to return.
        matchBreak.returnTarget?.takeIf { matchBreak.ui(0L)?.atHome == false }?.let { return it }
        val req = _activePlayback.value?.takeIf { it.contentType == MediaContentType.LIVE && !it.isCatchup } ?: return null
        breakZapContext = _zapContextChannels.value
        breakZapAnchor = zapAnchor
        return BreakTarget(req.playlistId, req.itemKey, req.title, req.epgChannelId, req.posterUrl)
    }

    /** "חזור לכאן בעוד…" */
    fun startBreak(minutes: Int) {
        val target = breakTargetNow() ?: return
        _halfTimeOffer.value = null
        matchBreak.startTimer(target, minutes, SystemClock.elapsedRealtime())
        publishBreak()
    }

    fun acceptHalfTimeOffer() {
        val offer = _halfTimeOffer.value ?: return
        _halfTimeOffer.value = null
        val target = breakTargetNow()?.takeIf { it.streamId == offer.streamId } ?: return
        val now = SystemClock.elapsedRealtime()
        matchBreak.startHalfTime(target, offer, halfTimeTracker.startedAtMs(offer.eventId) ?: now, now)
        publishBreak()
        breakPollJob?.cancel()
        breakPollJob = safeScope.launch {
            while (matchBreak.awaitedMatchId != null) {
                delay(GOAL_POLL_INTERVAL_MS)
                if (breakOnScreen && matchBreak.awaitedMatchId != null) loadFootballDay(0, silent = true)
            }
        }
    }

    fun dismissHalfTimeOffer() {
        _halfTimeOffer.value = null
    }

    fun cancelBreak() {
        matchBreak.cancel()
        publishBreak()
    }

    fun returnFromBreakNow() {
        val target = matchBreak.returnNow()
        publishBreak()
        if (target != null) returnToBreakChannel(target)
    }

    /** Whether the app is on screen, picture-in-picture included. */
    fun setAppOnScreen(onScreen: Boolean) {
        appOnScreen.value = onScreen
    }

    /** The app came to the screen or left it. Off screen the clock goes on, but nothing starts. */
    fun setBreakOnScreen(onScreen: Boolean) {
        breakOnScreen = onScreen
        if (onScreen) {
            matchBreak.onForeground(SystemClock.elapsedRealtime())
            if (matchBreak.awaitedMatchId != null) safeScope.launch { loadFootballDay(0, silent = true) }
        } else {
            matchBreak.onBackground()
        }
    }

    /** Called a few times a second while a break runs and the app is on screen. */
    fun tickBreak(otherCardShowing: Boolean, silenced: Boolean = false) {
        val wasReturning = matchBreak.isReturning
        val target = matchBreak.tick(SystemClock.elapsedRealtime(), cardAllowed = !otherCardShowing, silenced = silenced)
        publishBreak()
        if (target != null) {
            returnToBreakChannel(target)
        } else if (matchBreak.isReturning && !wasReturning) {
            // A channel that is gone from the provider: say so now, not after a countdown to nothing.
            val home = matchBreak.returnTarget ?: return
            safeScope.launch {
                if (findBreakChannel(home) == null && matchBreak.returnTarget == home) {
                    cancelBreak()
                    showBreakChannelGone(home)
                }
            }
        }
    }

    private suspend fun findBreakChannel(target: BreakTarget): CachedChannelEntity? {
        // The catalog can be empty for a moment while it is being replaced.
        val channels = withTimeoutOrNull(GUIDE_WAIT_MS) { liveChannels.first { it.isNotEmpty() } }.orEmpty()
        return withContext(Dispatchers.Default) {
            channels.firstOrNull { it.streamId == target.streamId }
                // Hidden from the lists, but it was playing (a reminder, "send to TV").
                ?: channelById(target.streamId)
        }
    }

    private fun showBreakChannelGone(target: BreakTarget) {
        _statusBanner.value = "הערוץ ${com.example.ui.components.Bidi.isolate(target.channelName)} כבר לא ברשימה, נשארים כאן."
    }

    private fun returnToBreakChannel(target: BreakTarget) {
        val context = breakZapContext
        val anchor = breakZapAnchor?.takeIf { it.playingId == target.streamId }
        val leaving = _activePlayback.value
        val leavingMulti = _multiViewChannels.value
        safeScope.launch {
            val channel = findBreakChannel(target)
            // The lookup can wait for the catalog. Closed, or another channel chosen meanwhile: the
            // viewer's last word counts.
            if (_activePlayback.value !== leaving || _multiViewChannels.value != leavingMulti) return@launch
            if (leaving == null && leavingMulti.isEmpty()) return@launch
            if (activePlaylist.value?.id != target.playlistId) return@launch
            if (channel == null) {
                showBreakChannelGone(target)
                return@launch
            }
            playLiveChannel(channel, contextChannels = context)
            zapAnchor = anchor
        }
    }

    /** New readings of today's matches: the second half we wait for, or half-time on this channel. */
    private suspend fun updateHalfTime(fixtures: List<FootballFixture>, askedAtMs: Long) {
        val clock = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        if (!halfTimeTracker.read(fixtures, clock, wall, askedAtMs)) return
        matchBreak.awaitedMatchId?.let { id ->
            fixtures.firstOrNull { it.eventId == id }?.let { matchBreak.onMatch(id, it.isHalfTime, it.isLive, clock) }
            publishBreak()
        }
        _halfTimeOffer.update { offer -> offer?.takeIf { halfTimeTracker.startedAtMs(it.eventId) != null } }

        if (matchBreak.isActive || _halfTimeOffer.value != null || fixtures.none { it.isHalfTime }) return
        val req = _activePlayback.value?.takeIf { it.contentType == MediaContentType.LIVE && !it.isCatchup } ?: return
        val programs = currentPlaybackPrograms()
        val chosenId = _activeMatchFixture.value?.eventId
            ?.takeIf { !activeMatchAutoDetected && req.itemKey in activeMatchChannelIds }
        val match = withContext(Dispatchers.Default) {
            com.example.data.football.HalfTime.confirmedOnChannel(fixtures, programs, req.title, chosenId, wall)
        } ?: return
        if (_activePlayback.value !== req || matchBreak.isActive) return
        val startedAt = halfTimeTracker.startedAtMs(match.eventId) ?: return
        // Too close to the second half to be worth leaving; and each match is offered once.
        if (clock - startedAt > HALF_TIME_OFFER_WINDOW_MS || !offeredHalfTimes.add(match.eventId)) return
        _halfTimeOffer.value = HalfTimeOffer(match.eventId, req.itemKey, match.homeNameHe, match.awayNameHe)
    }

    // --- MULTI-VIEW SPLIT-SCREEN PLAYER ---

    private fun leavePlayerForSplitScreen() {
        multiViewReturn.onOpen(_activePlayback.value)
        previousChannel.onSplitScreen(_activePlayback.value)
        _activePlayback.value = null
    }

    fun openMultiView(primaryChannel: CachedChannelEntity? = null) {
        val all = liveChannels.value
        if (all.size < 2) {
            _statusBanner.value = "נדרשים לפחות 2 ערוצים זמינים למצב מסך מפוצל."
            return
        }
        val currentLive = primaryChannel ?: _activePlayback.value.liveChannel(::channelById)
        val first = currentLive ?: all[0]
        val second = all.firstOrNull { it.streamId != first.streamId && it.categoryName == first.categoryName }
            ?: all.firstOrNull { it.streamId != first.streamId }
            ?: all[1]
        leavePlayerForSplitScreen()
        _detailOverlay.value = DetailOverlayState.None
        _multiViewChannels.value = listOf(first, second)
    }

    fun openSportsMultiView() {
        val hub = sportsHubData.value
        val candidates = (hub.liveMatches.map { it.channel } + hub.sportsChannels)
            .distinctBy { it.streamId }
        if (candidates.size >= 2) {
            leavePlayerForSplitScreen()
            _detailOverlay.value = DetailOverlayState.None
            _multiViewChannels.value = listOf(candidates[0], candidates[1])
        } else {
            openMultiView(candidates.firstOrNull())
        }
    }

    fun setMultiViewSlot(slotIndex: Int, channel: CachedChannelEntity) {
        val current = _multiViewChannels.value.toMutableList()
        if (slotIndex !in current.indices) return
        current[slotIndex] = channel
        _multiViewChannels.value = current.toList()
    }

    fun setMultiViewSlotCount(targetCount: Int) {
        val desired = targetCount.coerceIn(2, 4)
        val current = _multiViewChannels.value
        if (current.size == desired) return
        if (current.size > desired) {
            _multiViewChannels.value = current.take(desired)
            return
        }
        val all = liveChannels.value
        if (all.size < desired) {
            _statusBanner.value = "נדרשים לפחות $desired ערוצים בקטלוג למצב זה."
            return
        }
        val chosen = current.toMutableList()
        val usedIds = chosen.map { it.streamId }.toMutableSet()
        val preferredPool = (sportsHubData.value.sportsChannels + all).distinctBy { it.streamId }
        for (ch in preferredPool) {
            if (chosen.size >= desired) break
            if (ch.streamId !in usedIds) {
                chosen.add(ch)
                usedIds.add(ch.streamId)
            }
        }
        _multiViewChannels.value = chosen.toList()
    }

    fun promoteMultiViewChannel(channel: CachedChannelEntity) {
        multiViewReturn.onOpen(null)
        _multiViewChannels.value = emptyList()
        playLiveChannel(channel)
    }

    fun closeMultiView() {
        _multiViewChannels.value = emptyList()
        // The channel list for up/down and the match on screen were left as they were.
        val back = multiViewReturn.take()
        if (back != null && _activePlayback.value == null) _activePlayback.value = back
    }

    fun savePlaybackProgress(
        request: PlaybackRequest,
        positionMs: Long,
        durationMs: Long
    ) {
        multiViewReturn.onPosition(request, positionMs)
        if (request.isCatchup) return
        safeScope.launch {
            val existing = watchHistory.value.firstOrNull {
                it.playlistId == request.playlistId &&
                    it.contentType == request.contentType.name &&
                    it.itemKey == request.itemKey
            }
            // A movie or episode opened for a moment doesn't go into "continue watching".
            if (!ContinueWatching.shouldSave(request.contentType, positionMs, existing)) return@launch
            val progress = WatchProgress(
                userId = currentUserId,
                playlistId = request.playlistId,
                itemKey = request.itemKey,
                contentType = request.contentType.name,
                title = request.title,
                subtitle = request.subtitle,
                posterUrl = request.posterUrl,
                streamUrl = request.streamUrl,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                seriesId = request.seriesId,
                seasonNumber = request.seasonNumber.toLong(),
                episodeNumber = request.episodeNumber.toLong()
            )
            cloudRepo.upsertWatchProgress(currentUserId, progress, existing?.id)
            if (request.contentType != MediaContentType.LIVE) {
                withContext(Dispatchers.IO) {
                    if (ContinueWatching.isShown(progress)) {
                        watchNext.publish(
                            WatchNextItem(
                                itemKey = progress.itemKey,
                                isEpisode = request.contentType == MediaContentType.EPISODE,
                                title = progress.title,
                                subtitle = progress.subtitle,
                                posterUrl = progress.posterUrl,
                                positionMs = progress.positionMs,
                                durationMs = progress.durationMs
                            )
                        )
                    } else {
                        watchNext.remove(progress.itemKey)
                    }
                }
            }
        }
    }

    fun removeFromWatchHistory(item: WatchProgress) {
        safeScope.launch {
            // Each write shows in the history at once but returns only when the server answers, which
            // offline is much later: both are started here, in this order, and not waited for.
            // First this one, so "next episode" doesn't show up in place of the episode that goes away.
            ContinueWatching.toCloseOnRemove(watchHistory.value, item, System.currentTimeMillis())?.let {
                launch(start = CoroutineStart.UNDISPATCHED) { cloudRepo.upsertWatchProgress(currentUserId, it, it.id) }
            }
            // A finished episode stays in the history: it keeps its "watched" mark on the series page.
            val isNextCard = MediaContentType.fromRaw(item.contentType) == MediaContentType.EPISODE &&
                ContinueWatching.isWatched(item)
            if (!isNextCard) {
                launch(start = CoroutineStart.UNDISPATCHED) { cloudRepo.deleteWatchHistoryItem(currentUserId, item.id) }
            }
            withContext(Dispatchers.IO) { watchNext.remove(item.itemKey) }
        }
    }

    /** A TV launcher card: resume that movie or episode once the history has loaded. */
    fun resumeHistoryItemByKey(itemKey: String) {
        safeScope.launch {
            val history = withTimeoutOrNull(CATALOG_WAIT_MS) {
                watchHistory.first { ContinueWatching.launcherItem(it, itemKey, null) != null }
            }.orEmpty()
            val activeId = withTimeoutOrNull(PROFILE_WAIT_MS) { activePlaylist.filterNotNull().first() }?.id
            val item = ContinueWatching.launcherItem(history, itemKey, activeId)
            if (item == null) {
                _statusBanner.value = "הפריט כבר לא נמצא בהמשך צפייה."
                return@launch
            }
            resumeWatchProgress(item)
        }
    }

    fun closePlayer() {
        safeScope.launch { endTemporaryAntiSpoiler() }
        zapJob?.cancel()
        _zapPreview.value = null
        previousChannel.onClose(_activePlayback.value)
        _activePlayback.value = null
        _matchBackupChannels.value = emptyList()
        // An archive programme opened later must not return to live in this session's channel list.
        zapAnchor = null
        _zapContextChannels.value = null
    }

    // --- FOOTBALL MATCHDAY HUB, LIVE STATS & STREAM MATCHING ACTIONS ---

    private fun prefetchMissingShortEpg(pl: PlaylistProfile, channels: List<CachedChannelEntity>) {
        safeScope.launch {
            val prioritized = withContext(Dispatchers.Default) {
                val currentMap = epgByChannelId.value
                val favs = favoriteKeys.value
                val nowMs = System.currentTimeMillis()
                channels.asSequence()
                    .filter { ch ->
                        val hasActive = currentMap[ch.streamId]?.any { it.endTimeMs > nowMs } == true
                        !hasActive
                    }
                    .sortedWith(
                        compareByDescending<CachedChannelEntity> {
                            IsraeliChannelDictionary.isCharltonSportChannel(it.name, it.categoryName)
                        }.thenByDescending {
                            favoriteCompositeKey(MediaContentType.LIVE, it.streamId) in favs
                        }.thenByDescending {
                            SportsMatchDetector.isSportsChannel(it)
                        }.thenBy { it.number }
                    )
                    .take(14)
                    .toList()
            }
            if (prioritized.isEmpty()) return@launch
            val fetched = runCatching { withContext(Dispatchers.Default) { catalogRepo.fetchShortEpgBatch(pl, prioritized) } }
                .getOrDefault(emptyMap())
            if (fetched.isNotEmpty()) {
                _shortEpgByPlaylist.update { EpgMaps.addShortGuides(it, pl.id, fetched) }
            }
        }
    }

    fun dismissGoalAlert() {
        _activeGoalAlert.value = null
    }

    private fun isFixtureCurrentlyWatched(fixture: FootballFixture): Boolean {
        if (_activeMatchFixture.value?.eventId == fixture.eventId) return true
        return rankFixturesForCurrentPlayback(listOf(fixture)).isNotEmpty()
    }

    /** Ranks [fixtures] by how likely the live channel being watched is showing them (EPG + channel name). */
    private fun rankFixturesForCurrentPlayback(fixtures: List<FootballFixture>): List<MatchDetection.Candidate> {
        val req = _activePlayback.value ?: return emptyList()
        if (req.contentType != MediaContentType.LIVE || req.isCatchup) return emptyList()
        return MatchDetection.rank(fixtures, currentPlaybackPrograms(), req.title, System.currentTimeMillis())
    }

    /**
     * Loads today's matches in every supported league (and yesterday's, for matches that started
     * before midnight), at most once every two minutes unless [force] is set.
     */
    private suspend fun loadMatchCenterFixtures(force: Boolean = false): List<FootballFixture> {
        val now = System.currentTimeMillis()
        if (!force && _matchCenterFixtures.value.isNotEmpty() && now - matchCenterFetchedAtMs < 2 * 60_000L) {
            return _matchCenterFixtures.value
        }
        val slugs = FootballDirectory.supportedLeagues.map { it.slug }.toSet()
        val fetched = runCatching {
            coroutineScope {
                // Only called from the stats screen, so it may spend Highlightly requests.
                val today = async { footballApiClient.fetchScoreboardDay(slugs, 0, QuotaUse.USER) }
                val yesterday = async { footballApiClient.fetchScoreboardDay(slugs, -1, QuotaUse.USER) }
                val days = listOf(today.await(), yesterday.await())
                safeScope.launch {
                    val fresh = days.flatMap { it.fresh }
                    applyMatchChanges(fresh)
                    publishCalledOffToWidget(fresh)
                }
                days.flatMap { it.fixtures }
            }
        }.getOrNull()
        if (fetched.isNullOrEmpty()) return _matchCenterFixtures.value
        val relevant = fetched
            .distinctBy { it.eventId }
            .filter { fx -> fx.isLive || kotlin.math.abs(fx.kickoffMs - now) <= 14 * 60 * 60 * 1000L }
            .sortedWith(
                compareBy<FootballFixture> {
                    when {
                        it.isLive -> 0
                        it.isUpcoming -> 1
                        else -> 2
                    }
                }.thenBy { if (it.isFinished) -it.kickoffMs else it.kickoffMs }
            )
        _matchCenterFixtures.value = relevant
        matchCenterFetchedAtMs = now
        return relevant
    }

    private val upcomingDays = com.example.data.football.UpcomingDaysCache()

    /**
     * Today's matches and those of the coming days, for "my teams" on an empty day. Of Highlightly
     * only the cups' season lists may be fetched. Nothing here reaches the shown day, goal alerts or reminders. Runs in
     * the caller's scope, so closing the hub stops it.
     */
    suspend fun loadUpcomingFixtures(): com.example.data.football.UpcomingDays {
        val leagues = prefsRepo.followedLeagues.first()
        val ahead = upcomingDays.load(leagues) { offset ->
            footballApiClient.fetchScoreboardDay(leagues, offset, QuotaUse.SEASON_ONLY)
        }
        footballDays.publishUpcoming(ahead.fixtures)
        // Today's are already held; fetching them again would restamp what goal alerts read.
        return ahead.copy(fixtures = footballDays.today.value + ahead.fixtures)
    }

    /** Selects the football hub's day tab and loads its matches. */
    fun refreshFootballFixtures(
        dayOffset: Int = footballDays.selectedDay.value,
        userInitiated: Boolean = false
    ) {
        footballDays.select(dayOffset)
        safeScope.launch { loadFootballDay(dayOffset, userInitiated = userInitiated) }
        // The home card follows today also while the hub is left on another day.
        if (dayOffset != 0) safeScope.launch { loadFootballDay(0, silent = true) }
    }

    private val todayAnswers = NewestAnswer()

    /**
     * Loads one day's matches; never changes the day selected in the hub.
     *
     * [userInitiated]: the viewer opened or refreshed the football hub, so Highlightly (Israeli
     * Premier League) may be called. Anything else, including the background goal check, reads
     * Highlightly from cache only, to keep within its free daily allowance.
     */
    private suspend fun loadFootballDay(
        dayOffset: Int,
        silent: Boolean = false,
        userInitiated: Boolean = false
    ) {
        if (!silent) _footballLoading.value = true
        val askedAt = SystemClock.elapsedRealtime()
        val loadedOn = footballDays.date()
        val todayRequest = if (dayOffset == 0) todayAnswers.start() else null
        val leagues = prefsRepo.followedLeagues.first()
        val day = runCatching {
            val quota = if (userInitiated) QuotaUse.USER else QuotaUse.CACHE_ONLY
            if (dayOffset == 0) footballApiClient.fetchToday(leagues, quota)
            else footballApiClient.fetchScoreboardDay(leagues, dayOffset, quota)
        }.getOrNull()
        val list = day?.fixtures.orEmpty()
        // A later request was answered first: these scores must not replace the newer ones.
        val old = todayRequest != null && todayAnswers.isOld(todayRequest)
        if (todayRequest != null) todayAnswers.accept(todayRequest, day)

        // Goals in OTHER live matches (never the one being watched). Each score reading keeps
        // the time its data was fetched: a cached answer that only now shows a goal from minutes
        // ago is old news, and a fresh goal can be replayed from just before it.
        if (dayOffset == 0 && !old && list.isNotEmpty()) {
            val nowMs = System.currentTimeMillis()
            val asOf: (FootballFixture) -> Long = { footballApiClient.dataAsOfMs(it.eventId) ?: nowMs }
            val check = com.example.data.football.GoalAlerts.check(
                list, lastKnownFixtureScores, asOf, nowMs,
                alertsOn = _activePlayback.value != null && !antiSpoilerModePref.value,
                // The app may have left the screen while this answer was on its way.
                onScreen = _activeGoalAlert.subscriptionCount.value > 0
            ) { isFixtureCurrentlyWatched(it) }
            check.goal?.let { goal ->
                val fx = goal.fixture
                _activeGoalAlert.value = LiveGoalAlert(
                    fixture = fx,
                    scoringTeam = if (goal.homeScored) fx.homeTeam else fx.awayTeam,
                    scoreText = "${fx.homeScore} - ${fx.awayScore}",
                    replayFromMs = goal.replayFromMs
                )
            }
            lastKnownFixtureScores = check.readings
        }

        // First, so an older answer can't be published while the half-time check waits.
        if (!old) footballDays.publish(dayOffset, list, loadedOn)
        if (dayOffset == 0 && !old && list.isNotEmpty()) updateHalfTime(list, askedAt)
        // Another tab pressed meanwhile is still loading; its own load turns this off.
        if (!silent && dayOffset == footballDays.selectedDay.value) _footballLoading.value = false
        applyMatchChanges(day?.fresh.orEmpty())
        publishCalledOffToWidget(day?.fresh.orEmpty())
        if (dayOffset == 0 || dayOffset == 1) scheduleFixtureAutoReminders(list)
    }

    /** The widget gets the listed matches from the screen; most called-off ones are never listed. */
    private suspend fun publishCalledOffToWidget(fresh: List<FootballFixture>) {
        val off = fresh.filter { it.calledOff }
        if (off.isNotEmpty()) publishToWidget(off)
    }

    /** Followed teams' matches today/tomorrow, and guide keyword hits, get reminders by themselves. */
    private fun startAutoReminders() {
        // Tomorrow's fixtures once per app start, from free sources only (Highlightly cache only).
        safeScope.launch {
            delay(20_000L)
            // Also with auto reminders off, when there is a match reminder that may have moved.
            if (!widgetPlaced() && !prefsRepo.autoRemindFollowedTeams.first() &&
                prefsRepo.scheduledReminderRecords.first().none { it.isFootballFixture }
            ) return@launch
            val leagues = prefsRepo.followedLeagues.first()
            val tomorrow = runCatching {
                footballApiClient.fetchScoreboardDay(leagues, 1, QuotaUse.CACHE_ONLY)
            }.getOrNull() ?: return@launch
            applyMatchChanges(tomorrow.fresh)
            scheduleFixtureAutoReminders(tomorrow.fixtures)
            publishToWidget(tomorrow.withCalledOff)
        }
        // The rest of the week, for the widget only. Again when a team or league is followed or
        // dropped, because the widget keeps only matches of followed teams.
        safeScope.launch {
            delay(40_000L)
            combine(prefsRepo.followedLeagues, prefsRepo.followedTeams, ::Pair)
                .distinctUntilChanged()
                .debounce(5_000L)
                .collectLatest { (leagues, teams) ->
                    if (!widgetPlaced()) return@collectLatest
                    NextMatchDays.load(leagues, teams, widgetDaysLog, footballApiClient::fetchScoreboardDay, publishToWidget)
                }
        }
        // Guide keywords: rescanned when the guide, the channels or the words change.
        safeScope.launch {
            prefsRepo.epgKeywords
                .map { AutoReminders.parseKeywords(it) }
                .distinctUntilChanged()
                .flatMapLatest { words ->
                    if (words.isEmpty()) flowOf(null)
                    else combine(baseEpgByChannelId, liveChannels, favorites) { epg, chs, favs ->
                        Triple(words, epg to chs, favs)
                    }.debounce(5_000L)
                }
                .filterNotNull()
                .collectLatest { (words, data, favs) ->
                    val (epg, chs) = data
                    if (epg.isEmpty() || chs.isEmpty()) return@collectLatest
                    val favIds = favs.filter { it.contentType == MediaContentType.LIVE.name }
                        .map { it.itemKey }.toSet()
                    val candidates = withContext(Dispatchers.Default) {
                        AutoReminders.keywordCandidates(epg, chs, words, System.currentTimeMillis(), favIds)
                    }
                    scheduleAutoReminders(candidates)
                }
        }
    }

    private suspend fun scheduleFixtureAutoReminders(fixtures: List<FootballFixture>) {
        if (fixtures.isEmpty() || !prefsRepo.autoRemindFollowedTeams.first()) return
        val candidates = AutoReminders.fixtureCandidates(
            fixtures, prefsRepo.followedTeams.first(), System.currentTimeMillis()
        )
        scheduleAutoReminders(candidates)
    }

    private val autoReminderMutex = Mutex()

    /**
     * Match reminders moved or dropped by [applyMatchChanges] in this run. Their shared entry can
     * stay in the cloud for a moment longer; the reminder sync must not set them again from it.
     */
    private val replacedReminderKeys: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * Cancels the reminders of matches that [fresh] shows as postponed or cancelled, and moves the
     * reminders of matches with a new kickoff, those set by hand too. A shared reminder's cloud
     * entry moves with it, so the other devices follow.
     */
    private suspend fun applyMatchChanges(fresh: List<FootballFixture>) {
        if (fresh.isEmpty()) return
        suspend fun pending() = AutoReminders.matchChanges(
            prefsRepo.scheduledReminderRecords.first(), fresh, System.currentTimeMillis()
        )
        val expected = pending()
        if (expected.isEmpty()) return
        // Right after the app starts the shared entries may not be here yet, or only as this device
        // last saw them; give the server's answer (perhaps "cancelled on the phone") time to arrive.
        if (expected.any { it.record.key in prefsRepo.syncedReminderKeys(currentUserId) }) {
            withTimeoutOrNull(CATALOG_WAIT_MS) { cloudFavorites.first { it.confirmed } }
        }
        withContext(NonCancellable) { autoReminderMutex.withLock {
            for (change in pending()) {
                val old = change.record
                val (cloud, cloudConfirmed) = cloudFavorites.value
                val synced = prefsRepo.syncedReminderKeys(currentUserId)
                val oldEntries = cloud.filter { it.itemKey == RemoteCommands.REMINDER_PREFIX + old.key }
                val shared = old.key in synced || oldEntries.isNotEmpty()
                val to = change.to?.takeUnless { c ->
                    cloudConfirmed && AutoReminders.cancelledElsewhere(
                        old.key, c.key, synced, cloud.mapTo(HashSet()) { it.itemKey }, old.startTimeMs, System.currentTimeMillis()
                    )
                }
                var newEntry: FavoriteItem? = null
                if (to != null) {
                    val record = ScheduledReminderRecord(to.key, to.streamId, to.channelName, to.title, to.startMs)
                    val match = MatchIdentity.of(record)
                    val twin = prefsRepo.scheduledReminderRecords.first().firstOrNull {
                        it.key != old.key &&
                            (it.key == to.key || (match != null && MatchIdentity.of(it)?.isSameMatch(match) == true))
                    }
                    // Already reminded at the new time: keep that one, unless only this one is shared.
                    val keepTwin = twin != null && (twin.key == to.key || !shared || twin.key in synced)
                    if (!keepTwin) {
                        if (!reminderAlarms.schedule(to)) continue
                        prefsRepo.addScheduledReminder(record)
                        if (twin != null) {
                            reminderAlarms.cancel(twin.key)
                            prefsRepo.removeScheduledReminderKey(twin.key)
                        }
                    }
                    if (shared && (!keepTwin || twin.key == to.key)) {
                        replacedReminderKeys -= to.key
                        val itemKey = RemoteCommands.REMINDER_PREFIX + to.key
                        if (cloud.any { it.itemKey == itemKey }) {
                            if (cloudConfirmed) prefsRepo.addSyncedReminderKey(currentUserId, to.key)
                        } else {
                            // Marked as shared below, once it is really in the cloud.
                            newEntry = oldEntries.firstOrNull()?.copy(
                                id = "", itemKey = itemKey, title = to.title.take(200), category = to.channelName.take(120)
                            )
                        }
                    }
                }
                replacedReminderKeys += old.key
                if (change.to != null && to == null) {
                    rememberCancelledReminder(old.streamId, old.channelName, old.programTitle, old.startTimeMs)
                }
                prefsRepo.addAutoReminderSeen(
                    AutoReminders.seenKeys(old.streamId, old.channelName, old.programTitle, old.startTimeMs) +
                        change.to?.let { AutoReminders.seenKeys(it.streamId, it.channelName, it.title, it.startMs) }.orEmpty(),
                    System.currentTimeMillis()
                )
                reminderAlarms.cancel(old.key)
                prefsRepo.removeScheduledReminderKey(old.key)
                prefsRepo.removeSyncedReminderKey(currentUserId, old.key)
                // Outside the lock: offline, a cloud write waits until the network is back. The new
                // entry goes first, so a failure in between never loses the shared reminder.
                if (oldEntries.isNotEmpty()) safeScope.launch {
                    val written = newEntry?.let { cloudRepo.toggleFavorite(currentUserId, it, null).isSuccess } ?: true
                    if (written && newEntry != null && to != null) prefsRepo.addSyncedReminderKey(currentUserId, to.key)
                    if (written) oldEntries.forEach { cloudRepo.toggleFavorite(currentUserId, it, it.id) }
                }
                if (change.to == null) {
                    _statusBanner.value = "המשחק ${old.programTitle} נדחה או בוטל. התזכורת הוסרה."
                } else if (to != null) {
                    _statusBanner.value = "מועד המשחק ${to.title} השתנה. התזכורת עודכנה."
                }
            }
        } }
    }

    private suspend fun scheduleAutoReminders(candidates: List<AutoReminders.Candidate>) {
        if (candidates.isEmpty()) return
        // Without notification permission the alarm would ring silently: set nothing and keep the
        // candidates unseen, so they are set once permission is given.
        if (!reminderAlarms.canNotify()) return
        // Not cut off halfway by a newer guide (collectLatest): alarms and "seen" stay in step.
        withContext(NonCancellable) { autoReminderMutex.withLock {
            val seen = prefsRepo.autoReminderSeen()
            val fresh = AutoReminders.newOnly(
                candidates, seen, prefsRepo.scheduledReminderKeys.first(), prefsRepo.scheduledReminderRecords.first()
            )
            if (fresh.isEmpty()) return@withContext
            val set = fresh.filter { c ->
                reminderAlarms.schedule(c).also { ok ->
                    if (ok) prefsRepo.addScheduledReminder(
                        ScheduledReminderRecord(c.key, c.streamId, c.channelName, c.title, c.startMs)
                    )
                }
            }
            if (set.isNotEmpty()) prefsRepo.addAutoReminderSeen(
                set.flatMap { AutoReminders.seenKeys(it.streamId, it.channelName, it.title, it.startMs) }, System.currentTimeMillis()
            )
            if (set.isNotEmpty()) {
                _statusBanner.value = if (set.size == 1) "נקבעה תזכורת אוטומטית: ${set.first().title}"
                else "נקבעו ${set.size} תזכורות אוטומטיות. אפשר לבטל במסך התזכורות."
            }
        } }
    }


    fun setAutoRemindFollowedTeams(enabled: Boolean) {
        safeScope.launch {
            prefsRepo.setAutoRemindFollowedTeams(enabled)
            if (enabled) scheduleFixtureAutoReminders((footballDays.today.value + footballDays.shown.value).distinctBy { it.eventId })
        }
    }

    fun setEpgKeywords(raw: String) {
        safeScope.launch {
            prefsRepo.setEpgKeywords(raw)
            val words = AutoReminders.parseKeywords(raw)
            _statusBanner.value = if (words.isEmpty()) "התראות לפי מילים כבויות."
            else "נשמר. תקבל תזכורת לתוכניות עם: ${words.joinToString(", ")}"
        }
    }

    val autoRemindFollowedTeams: StateFlow<Boolean> = prefsRepo.autoRemindFollowedTeams
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val epgKeywordsPref: StateFlow<String> = prefsRepo.epgKeywords
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    fun toggleFollowedLeague(slug: String) {
        safeScope.launch {
            prefsRepo.toggleFollowedLeague(slug)
            refreshFootballFixtures()
        }
    }

    fun toggleFollowedTeam(teamKey: String) {
        safeScope.launch { prefsRepo.toggleFollowedTeam(teamKey) }
    }

    fun setAntiSpoilerMode(enabled: Boolean) {
        safeScope.launch {
            // The viewer chose it themselves: no longer "only for this replay".
            prefsRepo.setAntiSpoilerTemporary(false)
            prefsRepo.setAntiSpoilerMode(enabled)
        }
    }

    fun setPreferIsraeliStreams(enabled: Boolean) {
        safeScope.launch { prefsRepo.setPreferIsraeliStreams(enabled) }
    }

    /**
     * "Switch to the match" on a goal alert. By the time the alert shows, the goal is a minute or
     * more in the past, so on a channel with an archive the match plays from just before the goal
     * (the player's "back to live" button returns to the live broadcast). Otherwise it plays live.
     */
    fun watchGoalFromAlert(alert: LiveGoalAlert) {
        dismissGoalAlert()
        val replay = alert.replayFromMs.takeIf { it > 0L }?.let {
            PendingGoalReplay(alert.fixture.eventId, it, System.currentTimeMillis())
        }
        startFixtureWatch(alert.fixture, replay)
    }

    fun onFixtureWatchClicked(fixture: FootballFixture) {
        startFixtureWatch(fixture, goalReplay = null)
    }

    /** [onNoChannel]: what to do instead of the short message when no channel fits. */
    private fun startFixtureWatch(
        fixture: FootballFixture,
        goalReplay: PendingGoalReplay?,
        onNoChannel: (() -> Unit)? = null
    ) {
        // Set before the lookup starts: playFixtureOnChannel (now or from the picker) reads it.
        pendingGoalReplay = goalReplay
        safeScope.launch {
            val allChannels = liveChannels.value
            if (allChannels.isEmpty()) {
                _statusBanner.value = "הקטלוג עדיין נטען — נסה שוב בעוד רגע."
                return@launch
            }
            // On a big catalog and a weak TV stick the lookup can take a moment: say so, instead of
            // a screen that seems to ignore the press. Quick lookups show nothing.
            val searchingNotice = launch {
                delay(400L)
                if (_statusBanner.value == null) _statusBanner.value = SEARCHING_BROADCAST_MESSAGE
            }
            // Usually already looked up while the football hub was open (see prefetchHubWatchTargets),
            // so the player opens at once. Stop looking up other matches: this one comes first.
            watchPrefetchJob?.cancel()
            val stamp = currentWatchLookupStamp()
            val resolution = watchResolutionForPress(fixture, stamp)
            searchingNotice.cancel()
            // Found (or not): take the notice down, the player or the picker opens now.
            if (_statusBanner.value == SEARCHING_BROADCAST_MESSAGE) _statusBanner.value = null
            if (onNoChannel != null && resolution?.candidates.isNullOrEmpty() && resolution?.directMatch == null) {
                onNoChannel()
                return@launch
            }
            if (resolution == null) {
                _statusBanner.value = "לא ניתן היה לאתר ערוץ שידור כרגע."
                return@launch
            }
            if (resolution.directMatch != null) {
                playFixtureOnChannel(
                    fixture = fixture,
                    channel = resolution.directMatch.channel,
                    resolution = resolution
                )
            } else if (resolution.candidates.isNotEmpty()) {
                _pendingStreamPicker.value = resolution
            } else {
                _statusBanner.value = "לא נמצא ערוץ ספורט תואם בקטלוג הפעיל."
            }
        }
    }

    /**
     * Spoiler mode turned on only for a "from kickoff" replay goes off when the player closes, or
     * at the next start if the app was closed during the replay. Saved, so it survives that.
     */
    private suspend fun endTemporaryAntiSpoiler() = spoilerMutex.withLock {
        if (prefsRepo.isAntiSpoilerTemporary()) {
            prefsRepo.setAntiSpoilerTemporary(false)
            prefsRepo.setAntiSpoilerMode(false)
        }
    }

    /** Keeps "end the replay's spoiler mode" and "start a replay" from interleaving. */
    private val spoilerMutex = Mutex()

    /**
     * "Missed the match?": plays it from the provider's archive, from just before kickoff, with
     * scores hidden until the player closes. Looks for a channel with an archive whose guide shows
     * the match at kickoff (read from the stored guide, which keeps past programmes).
     */
    fun watchFixtureFromKickoff(fixture: FootballFixture, channel: CachedChannelEntity? = null) {
        val pl = archivePlaylistFor(fixture) ?: return
        recapJob?.cancel()
        recapJob = safeScope.launch {
            val pick = channel ?: findArchiveChannel(pl, fixture, isRecap = false) ?: return@launch
            startTemporaryAntiSpoiler()
            _activeMatchFixture.value = fixture
            activeMatchAutoDetected = false
            val program = FixtureReplay.replayProgram(pl.id, pick, fixture)
            playCatchupProgram(pick, program)
            _statusBanner.value = "מתחיל מהשריקה. התוצאות מוסתרות עד שתצא מהנגן."
        }
    }

    /** The provider, when it can have an archive of [fixture]; otherwise says why not. */
    private fun archivePlaylistFor(fixture: FootballFixture): PlaylistProfile? {
        val pl = activePlaylist.value ?: return null
        if (pl.playlistType != PlaylistType.XTREAM) {
            _statusBanner.value = "צפייה מהארכיון זמינה רק בספקי Xtream Codes."
            return null
        }
        if (fixture.kickoffMs <= 0L || fixture.kickoffMs > System.currentTimeMillis()) {
            _statusBanner.value = "המשחק עוד לא התחיל."
            return null
        }
        return pl
    }

    private suspend fun startTemporaryAntiSpoiler() = spoilerMutex.withLock {
        // Also when the previous replay's temporary mode is still on: keep it temporary.
        if (!prefsRepo.antiSpoilerMode.first() || prefsRepo.isAntiSpoilerTemporary()) {
            prefsRepo.setAntiSpoilerTemporary(true)
            prefsRepo.setAntiSpoilerMode(true)
        }
    }

    /**
     * The archive channel whose guide shows [fixture] at kickoff. When there is none it asks the
     * viewer (see [archivePick]), or says why it can't.
     */
    private suspend fun findArchiveChannel(
        pl: PlaylistProfile,
        fixture: FootballFixture,
        isRecap: Boolean,
        asIfMinute: Int? = null
    ): CachedChannelEntity? {
        val nowMs = System.currentTimeMillis()
        val playingBefore = _activePlayback.value
        // Every archive channel, not only sports ones: a national-team match can be on Kan 11.
        val archived = withContext(Dispatchers.Default) { liveChannels.value.filter { it.tvArchive } }
        if (archived.isEmpty()) {
            _statusBanner.value = "אצל הספק אין ערוצים עם ארכיון."
            return null
        }
        val inReach = archived.filter { FixtureReplay.archiveReaches(it, fixture.kickoffMs, nowMs) }
        if (inReach.isEmpty()) {
            _statusBanner.value = "הארכיון של הספק לא מגיע עד למשחק הזה."
            return null
        }
        _statusBanner.value = SEARCHING_BROADCAST_MESSAGE
        val windowStart = fixture.kickoffMs - 2 * 3_600_000L
        val windowEnd = fixture.kickoffMs + 2 * 3_600_000L
        fun resolve(channels: List<CachedChannelEntity>, epgMap: Map<String, List<CachedEpgEntity>>) =
            MatchStreamMatcher.resolveStreamsForFixture(
                fixture = fixture,
                channels = channels,
                epgByChannelId = epgMap,
                favoriteKeys = favoriteKeys.value,
                preferIsraeliStreams = preferIsraeliStreamsPref.value,
                nowMs = fixture.kickoffMs,
                rememberedIds = leagueChannelMemory.value[
                    FootballDirectory.canonicalLeagueSlug(fixture.leagueSlug)
                ].orEmpty(),
                maxUnconfirmed = Int.MAX_VALUE
            )
        val firstTry = withContext(Dispatchers.Default) {
            val programs = catalogRepo.epgForChannelsInRange(
                pl.id, inReach.flatMap { listOf(it.streamId, it.epgChannelId) }, windowStart, windowEnd
            )
            resolve(inReach, EpgMaps.group(programs, 0L))
        }
        var pick = FixtureReplay.pickArchiveChannel(firstTry, fixture.kickoffMs, nowMs)
        if (pick != null) {
            if (_statusBanner.value == SEARCHING_BROADCAST_MESSAGE) _statusBanner.value = null
            return pick
        }
        // The stored guide keeps only a few hours of the past: ask the provider's archive guide of
        // the likeliest channels instead, a few at a time.
        val aired = matchBroadcastMemory.value[fixture.eventId]
        val groups = withContext(Dispatchers.Default) { ArchiveSearch.channelGroups(firstTry.candidates, aired) }
        // The copy of each channel whose archive has something, for the viewer's list.
        val withGuide = HashMap<Int, RankedStreamCandidate>()
        for (batch in groups.withIndex().chunked(ArchiveSearch.AT_ONCE)) {
            val found = coroutineScope {
                batch.map { (i, copies) ->
                    async(Dispatchers.IO) {
                        i to ArchiveSearch.firstCopyWithGuide(copies) { ch ->
                            catalogRepo.xtreamClient.fetchChannelArchiveEpg(
                                pl.id, ch, pl.serverUrl, pl.username, pl.password
                            ).filter { it.endTimeMs >= windowStart && it.startTimeMs <= windowEnd }
                        }
                    }
                }.map { it.await() }
            }
            val epgMap = HashMap<String, List<CachedEpgEntity>>()
            found.forEach { (i, hit) ->
                if (hit != null) {
                    withGuide[i] = hit.first
                    epgMap[hit.first.channel.streamId] = hit.second
                }
            }
            if (epgMap.isEmpty()) continue
            pick = withContext(Dispatchers.Default) {
                val asked = found.mapNotNull { it.second?.first?.channel }
                FixtureReplay.pickArchiveChannel(resolve(asked, epgMap), fixture.kickoffMs, nowMs)
            }
            if (pick != null) break
        }
        if (_statusBanner.value == SEARCHING_BROADCAST_MESSAGE) _statusBanner.value = null
        if (pick != null) return pick
        // The guide named this channel when the match was on.
        val airedAt = groups.indexOfFirst { copies -> aired != null && copies.any { ArchiveSearch.nameOf(it.channel) == aired } }
        if (airedAt >= 0) return (withGuide[airedAt] ?: groups[airedAt].first()).channel
        if (groups.isEmpty()) {
            _statusBanner.value = "לא מצאתי ערוץ ספורט עם ארכיון."
            return null
        }
        // Something else was started during the search.
        if (_activePlayback.value !== playingBefore || activePlaylist.value?.id != pl.id) return null
        _archivePick.value = ArchivePick(
            resolution = MatchStreamResolution(
                fixture = fixture,
                directMatch = null,
                candidates = groups.mapIndexed { i, copies -> withGuide[i] ?: copies.first() }
            ),
            isRecap = isRecap,
            asIfMinute = asIfMinute
        )
        return null
    }

    /** The viewer said which channel's archive has the match; null closes the list. */
    fun onArchiveChannelPicked(channel: CachedChannelEntity?) {
        val pick = _archivePick.value ?: return
        _archivePick.value = null
        // The provider may have been switched while the list was open.
        if (channel == null || channel.playlistId != activePlaylist.value?.id) return
        val fixture = pick.resolution.fixture
        if (pick.isRecap) startMatchRecap(fixture, pick.asIfMinute, channel)
        else watchFixtureFromKickoff(fixture, channel)
    }

    /**
     * "מה פספסתי?": the goals, red cards and penalties of [fixture] so far, one after the other from
     * the channel's archive, and then the live match. After the match: all of them.
     *
     * [asIfMinute] tries it on a finished match as if it were on now, in that minute of the second half.
     */
    fun startMatchRecap(
        fixture: FootballFixture, asIfMinute: Int? = null, pickedChannel: CachedChannelEntity? = null,
        /** What the viewer already saw live, when this came from the offer in the player. */
        watched: Set<Pair<Int, String>> = emptySet()
    ) {
        val pl = archivePlaylistFor(fixture) ?: return
        settleRecapOffer(fixture.eventId)
        _recapOffer.value = null
        recapJob?.cancel()
        val before = _activePlayback.value
        val beforeMulti = _multiViewChannels.value
        recapJob = safeScope.launch {
            val channel = pickedChannel ?: findArchiveChannel(pl, fixture, isRecap = true, asIfMinute) ?: return@launch
            val details = runCatching { footballApiClient.fetchMatchDetails(fixture, QuotaUse.USER) }
                .getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else null }
            if (details == null || details.recap.kickoffAtMs <= 0L) {
                _statusBanner.value = "לא הצלחתי לקבל את זמני האירועים של המשחק. נסה שוב בעוד רגע."
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val joinAtMs = asIfMinute?.let { MatchRecap.realTimeOfMinute(details.recap, it) }?.takeIf { it in 1 until nowMs }
            if (asIfMinute != null && joinAtMs == null) {
                _statusBanner.value = "אין למשחק הזה את הזמן של המחצית השנייה."
                return@launch
            }
            val delayMs = prefsRepo.broadcastDelayMs(pl.id, channel.streamId)
            val untilMs = joinAtMs ?: nowMs
            val toShow = details.recap.moments.filter { RecapPlayback.keyOf(it) !in watched }
            val clips = MatchRecap.clips(toShow, untilMs, nowMs, delayMs)
            val recap = RecapPlayback(
                id = SystemClock.elapsedRealtimeNanos(),
                fixture = fixture,
                channel = channel,
                playlistId = pl.id,
                serverTimeZone = XtreamClient.resolveServerTimeZone(prefsRepo.serverTimezone(pl.id)),
                moments = details.recap.moments,
                untilMs = untilMs,
                kickoffAtMs = details.recap.kickoffAtMs,
                timelineEndMs = if (joinAtMs == null && details.fixture.isFinished) MatchRecap.endOfMatch(details.recap) else untilMs,
                clips = clips,
                ending = when {
                    joinAtMs != null -> RecapEnding.JoinAt(joinAtMs)
                    details.fixture.isFinished -> RecapEnding.Card
                    else -> RecapEnding.Live
                },
                measured = delayMs != null,
                guessed = details.recap.takeIf { r -> r.moments.any { it.timing == RecapTiming.GUESSED } } ?: RecapSource(),
                watched = watched
            )
            // Something else was started during the search.
            if (_activePlayback.value !== before || _multiViewChannels.value != beforeMulti || activePlaylist.value?.id != pl.id) return@launch
            // Left over from a "from kickoff" replay that this takes over from.
            endTemporaryAntiSpoiler()
            if (recap.clips.isEmpty()) {
                if (recap.ending != RecapEnding.Card) landAfterRecap(recap)
                _statusBanner.value = if (recap.moments.any { it.atMs <= untilMs }) TOO_RECENT_MOMENT_MESSAGE
                else "לא היו שערים, אדומים או פנדלים."
                return@launch
            }
            cancelBreak()
            previousChannel.onSplitScreen(_activePlayback.value)
            _activePlayback.value = null
            _multiViewChannels.value = emptyList()
            _matchBackupChannels.value = emptyList()
            _detailOverlay.value = DetailOverlayState.None
            _matchRecap.value = recap
        }
    }

    /** Coming to a live match after its goals: offers "מה פספסתי?" in the player. */
    private fun startRecapOffers() {
        safeScope.launch {
            prefsRepo.settledRecapOffers().forEach(recapOffers::settle)
            combine(watching(), _multiViewChannels, appOnScreen) { now, multi, onScreen ->
                when {
                    // The player only waits then: a goal scored meanwhile was not seen.
                    !onScreen -> emptySet<String>() to null
                    multi.isNotEmpty() -> multi.mapTo(HashSet()) { it.streamId } to null
                    else -> (now as? Watching.Channel)?.streamId.let { setOfNotNull(it) to it }
                }
            }.distinctUntilChanged().collectLatest { (channels, streamId) ->
                if (appOnScreen.value) _recapOffer.update { offer -> offer?.takeIf { it.streamId == streamId } }
                recapOffers.onChannels(channels, System.currentTimeMillis())
                if (streamId == null) return@collectLatest
                for (waitMs in RECAP_OFFER_LOOKS_MS) {
                    delay(waitMs)
                    // "Start over" and a long pause play the channel's archive: looks on once it is live again.
                    _activePlayback.first { it != null && !it.isCatchup }
                    val done = try {
                        lookForMissedMatch(streamId)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        false
                    }
                    if (done) break
                }
            }
        }
    }

    private fun settleRecapOffer(eventId: String) {
        if (recapOffers.isSettled(eventId)) return
        recapOffers.settle(eventId)
        safeScope.launch { prefsRepo.recordRecapOffer(eventId) }
    }

    /** Links [match] to every channel already watched whose guide shows it: other copies of the same channel. */
    private suspend fun linkWatchedChannels(match: FootballFixture, nowMs: Long) {
        val epg = epgByChannelId.value
        val visited = recapOffers.visited.mapNotNull { channelById(it) }
        val showing = withContext(Dispatchers.Default) {
            visited.filter { ch ->
                val programs = epg[ch.streamId]?.takeIf { it.isNotEmpty() } ?: epg[ch.epgChannelId].orEmpty()
                RecapOffers.matchOnChannel(listOf(match), programs, ch.name, null, nowMs) != null
            }
        }
        showing.forEach { recapOffers.onMatch(match.eventId, it.streamId) }
    }

    /** False when it is worth looking again a little later. */
    private suspend fun lookForMissedMatch(streamId: String): Boolean {
        val req = _activePlayback.value?.takeIf { !it.isCatchup && it.itemKey == streamId } ?: return true
        if (activePlaylist.value?.playlistType != PlaylistType.XTREAM) return true
        val channel = channelById(streamId) ?: return false
        val chosenId = _activeMatchFixture.value?.eventId?.takeIf { !activeMatchAutoDetected && streamId in activeMatchChannelIds }
        val programs = currentPlaybackPrograms()
        val nowMs = System.currentTimeMillis()
        suspend fun matchIn(fixtures: List<FootballFixture>) = withContext(Dispatchers.Default) {
            RecapOffers.matchOnChannel(fixtures, programs, req.title, chosenId, nowMs)
        }
        // A list read long ago may still call a match live, or not yet.
        val known = (footballDays.today.value + _matchCenterFixtures.value + listOfNotNull(_activeMatchFixture.value))
            .filter { it.isLive && nowMs - it.kickoffMs < 4 * 60 * 60_000L }.distinctBy { it.eventId }
        val match = matchIn(known) ?: run {
            // Not among what is already here. Asks only when the guide shows a match, and first the free source.
            val israeli = withContext(Dispatchers.Default) { RecapOffers.competitionsToAsk(programs, nowMs) }
            if (israeli.isEmpty() || !SportsMatchDetector.isSportsChannel(channel)) return false
            val supported = FootballDirectory.supportedLeagues.map { it.slug }.toSet()
            matchIn(footballApiClient.fetchToday(supported, QuotaUse.CACHE_ONLY).fixtures)
                ?: israeli.takeIf { recapOffers.mayAsk(streamId, nowMs) }?.let { matchIn(footballApiClient.fetchToday(it, QuotaUse.USER).fixtures) }
        } ?: return false
        recapOffers.onMatch(match.eventId, streamId)
        linkWatchedChannels(match, nowMs)
        if (recapOffers.isSettled(match.eventId) || !MatchRecap.hasMoments(match)) return true
        val hasArchive = withContext(Dispatchers.Default) {
            liveChannels.value.any { it.tvArchive && FixtureReplay.archiveReaches(it, match.kickoffMs, nowMs) }
        }
        if (!hasArchive) return true
        // Coming back again and again to a match without goals must not use up the day's requests.
        val quota = if (recapOffers.mayAsk(match.eventId, nowMs)) QuotaUse.USER else QuotaUse.CACHE_ONLY
        val moments = footballApiClient.fetchMatchDetails(match, quota).recap.moments
        val delayMs = prefsRepo.broadcastDelayMs(req.playlistId, streamId)
        val missed = recapOffers.missed(match.eventId, moments, delayMs)
        // Nothing yet, or so fresh that the archive doesn't have it.
        if (MatchRecap.clips(missed, nowMs, nowMs, delayMs).isEmpty()) return false
        _recapOffer.value = RecapOffer(match, streamId, (moments - missed.toSet()).mapTo(HashSet()) { RecapPlayback.keyOf(it) })
        return true
    }

    /** Only now it counts as offered: zapping on before the card came up doesn't lose it. */
    fun onRecapOfferShown() {
        _recapOffer.value?.let { settleRecapOffer(it.fixture.eventId) }
    }

    fun acceptRecapOffer() {
        val offer = _recapOffer.value ?: return
        _recapOffer.value = null
        startMatchRecap(offer.fixture, watched = offer.watched)
    }

    fun dismissRecapOffer() {
        _recapOffer.value?.let { settleRecapOffer(it.fixture.eventId) }
        _recapOffer.value = null
    }

    /** The archive link of [clip]. It holds the provider password: never log it. */
    fun recapClipUrl(recap: RecapPlayback, clip: RecapClip): String {
        val pl = activePlaylist.value?.takeIf { it.id == recap.playlistId } ?: return ""
        return XtreamClient.buildCatchupUrl(
            serverUrl = pl.serverUrl,
            username = pl.username,
            password = pl.password,
            streamId = recap.channel.streamId,
            startTimeMs = clip.archiveStartMs,
            durationMinutes = clip.archiveMinutes,
            serverTimeZone = recap.serverTimeZone
        )
    }

    /**
     * The viewer sees the moment of [clip] now, [positionMs] into it: that is the channel's delay
     * behind the pitch. Remembered, and the next clips are cut by it. False when it can't be right.
     */
    fun markRecapMoment(clip: RecapClip, positionMs: Long): Boolean {
        val recap = _matchRecap.value ?: return false
        if (clip.timing != RecapTiming.PITCH) return markRecapHalf(recap, clip, positionMs)
        val delayMs = MatchRecap.measuredDelay(clip, positionMs) ?: return false
        _matchRecap.value = recap.copy(
            // Only what comes after this clip changes.
            clips = recap.clips.filter { it.eventAtMs <= clip.eventAtMs } +
                MatchRecap.clips(recap.notWatched(recap.moments), recap.untilMs, System.currentTimeMillis(), delayMs)
                    .filter { it.eventAtMs > clip.eventAtMs },
            measured = true
        )
        safeScope.launch { prefsRepo.recordBroadcastDelay(recap.playlistId, recap.channel.streamId, delayMs) }
        return true
    }

    /** The same when only the match minute is known: tells when this half was on, so the rest of it is exact. */
    private fun markRecapHalf(recap: RecapPlayback, clip: RecapClip, positionMs: Long): Boolean {
        val moreMs = MatchRecap.measuredShift(clip, positionMs) ?: return false
        return shiftRecapHalf(recap, clip, MatchRecap.shiftOf(recap.halfShifts, clip.half) + moreMs) != null
    }

    /**
     * Reads the match clock in a frame of [clip] shown at [positionMs]. When it can be read, this half
     * is known exactly from here on, and the clip comes back cut close to its moment.
     */
    suspend fun readRecapClock(clip: RecapClip, positionMs: Long, jpeg: ByteArray): RecapClockResult {
        val clock = when (val reading = matchClockClient.read(jpeg)) {
            is ClockReading.Read -> reading.clock
            ClockReading.NotVisible -> return RecapClockResult.TryAnother
            ClockReading.Unavailable -> return RecapClockResult.GiveUp
        }
        val recap = _matchRecap.value ?: return RecapClockResult.GiveUp
        val shiftMs = MatchRecap.shiftFromClock(recap.guessed, clip.half, clock, clip.archiveStartMs + positionMs)
            ?: return RecapClockResult.TryAnother
        return shiftRecapHalf(recap, clip, shiftMs)?.let { RecapClockResult.Moved(it) } ?: RecapClockResult.GiveUp
    }

    /** Moves the half of [clip] to [shiftMs] from the reckoned time. Returns the clip as it is now. */
    private fun shiftRecapHalf(recap: RecapPlayback, clip: RecapClip, shiftMs: Long): RecapClip? {
        val shifts = recap.halfShifts + (clip.half to shiftMs)
        val at = recap.clips.indexOfFirst { it.half == clip.half && it.eventAtMs == clip.eventAtMs }
        if (at < 0) return null
        val movedClip = MatchRecap.shifted(clip, shiftMs - MatchRecap.shiftOf(recap.halfShifts, clip.half))
        val source = MatchRecap.onAir(recap.guessed, shifts)
        val moved = source.moments
        // A trial stops at a match minute, which is now known better too.
        val joinAtMs = (recap.ending as? RecapEnding.JoinAt)
            ?.let { it.atMs + source.secondHalfAtMs - MatchRecap.onAir(recap.guessed, recap.halfShifts).secondHalfAtMs }
        val untilMs = joinAtMs ?: recap.untilMs
        val after = recap.moments.withIndex()
            .filter { (_, m) -> m.half > clip.half || (m.half == clip.half && m.atMs > clip.lastEventAtMs) }
            .map { (i, _) -> moved[i] }
        _matchRecap.value = recap.copy(
            moments = moved,
            clips = recap.clips.take(at) + movedClip +
                MatchRecap.clips(recap.notWatched(after), untilMs, System.currentTimeMillis(), null),
            untilMs = untilMs,
            timelineEndMs = joinAtMs ?: recap.timelineEndMs,
            ending = joinAtMs?.let { RecapEnding.JoinAt(it) } ?: recap.ending,
            measured = true,
            halfShifts = shifts
        )
        return movedClip
    }

    /**
     * After the last clip, or when the viewer [skipped] the rest. A live match went on meanwhile:
     * what happened since is added to the clips first, and the screen goes on with it.
     */
    fun finishMatchRecap(results: List<RecapClipResult>, skipped: Boolean) {
        val recap = _matchRecap.value ?: return
        if (recap.ending == RecapEnding.Card) return closeMatchRecap()
        recapJob?.cancel()
        recapJob = safeScope.launch {
            var missedNow = false
            if (!skipped && recap.ending == RecapEnding.Live) {
                val fresh = withTimeoutOrNull(RECAP_REFRESH_WAIT_MS) {
                    runCatching { footballApiClient.fetchMatchDetails(recap.fixture, QuotaUse.USER).recap }
                        .getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else RecapSource() }
                } ?: RecapSource()
                val moments = MatchRecap.onAir(fresh, recap.halfShifts).moments
                val nowMs = System.currentTimeMillis()
                val delayMs = prefsRepo.broadcastDelayMs(recap.playlistId, recap.channel.streamId)
                val last = recap.clips.last()
                val since = recap.notWatched(moments).filter { it.half > last.half || (it.half == last.half && it.atMs > last.lastEventAtMs) }
                val more = MatchRecap.clips(since, nowMs, nowMs, delayMs)
                if (_matchRecap.value?.id != recap.id) return@launch
                if (more.isNotEmpty()) {
                    _matchRecap.value = recap.copy(
                        moments = moments, untilMs = nowMs, timelineEndMs = nowMs, clips = recap.clips + more,
                        guessed = if (recap.guessed.moments.isEmpty()) recap.guessed else fresh
                    )
                    return@launch
                }
                missedNow = since.isNotEmpty()
            }
            if (_matchRecap.value?.id != recap.id) return@launch
            landAfterRecap(recap)
            if (missedNow) _statusBanner.value = TOO_RECENT_MOMENT_MESSAGE
            else if (results.isNotEmpty()) _statusBanner.value = RecapReport.summary(results)
        }
    }

    fun closeMatchRecap() {
        recapJob?.cancel()
        _matchRecap.value = null
    }

    private suspend fun landAfterRecap(recap: RecapPlayback) {
        // The channel belongs to the provider the recap started with.
        if (activePlaylist.value?.id != recap.playlistId) {
            _matchRecap.value = null
            _statusBanner.value = "הספק הוחלף, אז אי אפשר להמשיך למשחק."
            return
        }
        _matchBackupChannels.value = emptyList()
        _activeMatchFixture.value = recap.fixture
        activeMatchAutoDetected = false
        activeMatchChannelIds = setOf(recap.channel.streamId)
        when (val ending = recap.ending) {
            RecapEnding.Live -> playLiveChannel(recap.channel)
            is RecapEnding.JoinAt -> {
                startTemporaryAntiSpoiler()
                playCatchupProgram(
                    recap.channel,
                    FixtureReplay.replayProgram(recap.playlistId, recap.channel, recap.fixture).copy(
                        title = "${recap.fixture.homeNameHe} - ${recap.fixture.awayNameHe}",
                        startTimeMs = ending.atMs
                    )
                )
            }
            RecapEnding.Card -> Unit
        }
    }

    fun dismissStreamPicker() {
        _pendingStreamPicker.value = null
        pendingGoalReplay = null
    }

    fun playFixtureOnChannel(
        fixture: FootballFixture,
        channel: CachedChannelEntity,
        resolution: MatchStreamResolution,
        /** The viewer chose this channel from the list: remember it for the league. */
        pickedByHand: Boolean = false
    ) {
        _pendingStreamPicker.value = null
        if (pickedByHand) safeScope.launch {
            prefsRepo.rememberLeagueChannel(
                channel.playlistId, FootballDirectory.canonicalLeagueSlug(fixture.leagueSlug), channel.streamId
            )
        }
        val allChannels = liveChannels.value
        safeScope.launch {
            // "Switch source" offers only channels the guide confirms plus other feeds of this channel,
            // not every sports channel from the picker. Off the main thread: it compares against
            // every channel in the catalog.
            val backupCandidates = withContext(Dispatchers.Default) {
                MatchStreamMatcher.backupsForChosenStream(resolution, channel, allChannels)
            }
            _matchBackupChannels.value = backupCandidates
            _activeMatchFixture.value = fixture
            // Picked from the list without guide confirmation: let the stats screen switch to the
            // match the channel's guide actually shows.
            activeMatchAutoDetected = !MatchStreamMatcher.isConfirmedStream(resolution, channel)
            activeMatchChannelIds = (backupCandidates.map { it.streamId } + channel.streamId).toSet()
            val replay = takeGoalReplay(fixture, channel)
            if (replay != null) {
                playGoalReplay(fixture, channel, replay.replayFromMs)
            } else {
                // The match's channels, starting with the one playing.
                playLiveChannel(channel, contextChannels = (listOf(channel) + backupCandidates).takeIf { it.size > 1 })
            }
            loadMatchDetails(fixture, fromStatsScreen = false)
        }
    }

    /** The pending goal replay for [fixture], when [channel] can play it from the provider's archive. */
    private fun takeGoalReplay(fixture: FootballFixture, channel: CachedChannelEntity): PendingGoalReplay? {
        val pending = pendingGoalReplay ?: return null
        pendingGoalReplay = null
        val nowMs = System.currentTimeMillis()
        if (pending.eventId != fixture.eventId) return null
        // A picker left open for long: the goal is old, the viewer wants the match as it is now.
        if (nowMs - pending.atMs > GOAL_REPLAY_PICK_WINDOW_MS) return null
        if (!com.example.data.football.GoalAlerts.canReplay(pending.replayFromMs, nowMs)) return null
        if (!channel.tvArchive || activePlaylist.value?.playlistType != PlaylistType.XTREAM) return null
        return pending
    }

    private fun playGoalReplay(fixture: FootballFixture, channel: CachedChannelEntity, fromMs: Long) {
        val program = CachedEpgEntity(
            playlistId = channel.playlistId,
            channelEpgId = channel.epgChannelId,
            title = "${fixture.homeNameHe} - ${fixture.awayNameHe}",
            description = "",
            startTimeMs = fromMs,
            endTimeMs = fromMs + com.example.ui.player.LivePause.TIMESHIFT_LENGTH_MIN * 60_000L
        )
        playCatchupProgram(channel, program)
        _statusBanner.value = "מתחיל רגע לפני השער. לשידור החי: \"חזרה לשידור החי\" בנגן."
    }

    fun switchToBackupChannel(channel: CachedChannelEntity) {
        val existingBackups = currentBackupChannels.value
        val anchor = ZapNavigator.anchorAfterSwitch(zapAnchor, _activePlayback.value?.itemKey, channel.streamId)
        _activePlayback.value?.itemKey?.let { from ->
            matchBreak.onBackupSource(from, BreakTarget(channel.playlistId, channel.streamId, channel.name, channel.epgChannelId, channel.logoUrl))
            _halfTimeOffer.update { if (it?.streamId == from) it.copy(streamId = channel.streamId) else it }
            recapOffers.onSameMatch(from, channel.streamId)
            _recapOffer.update { if (it?.streamId == from) it.copy(streamId = channel.streamId) else it }
        }
        previousChannel.keepDuring { playLiveChannel(channel, preserveContext = true) }
        zapAnchor = anchor
        // The backup is where the break returns to now: up/down goes on from the same place in the list.
        if (matchBreak.returnTarget?.streamId == channel.streamId) breakZapAnchor = anchor
        _matchBackupChannels.value = existingBackups
    }

    fun selectActiveMatchForPlayer(fixture: FootballFixture) {
        _activeMatchFixture.value = fixture
        _activeMatchDetails.value = null
        activeMatchAutoDetected = false
        // The viewer chose this match for what they are watching: keep it while they stay here.
        _activePlayback.value?.itemKey?.let { activeMatchChannelIds = activeMatchChannelIds + it }
        loadMatchDetails(fixture)
        updateShownFixtureWatchTarget(fixture)
    }

    /**
     * Channel lookups for matches, kept while the catalog, guide and settings they came from stay
     * the same. Scanning ~14k channels takes seconds on a TV stick, so the drawer's button used to
     * appear late; now each match is looked up once (and the drawer's other matches ahead of time).
     */
    private data class WatchLookupStamp(val channels: Int, val epg: Int, val favorites: Int, val preferIsraeli: Boolean, val picks: Int)
    private class CachedWatchLookup(
        val stamp: WatchLookupStamp,
        val atMs: Long,
        val resolution: MatchStreamResolution?,
        /** The match's live state at lookup time: a result from before kickoff is redone after it. */
        val wasLive: Boolean
    )
    /** Lookups running right now, so a press waits for a background lookup of the same match instead of repeating it. */
    private val inFlightWatchLookups =
        java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.CompletableDeferred<MatchStreamResolution?>>()
    private var watchPrefetchIsHub = false
    private val watchLookupCache = java.util.concurrent.ConcurrentHashMap<String, CachedWatchLookup>()
    private var watchPrefetchJob: Job? = null
    private var watchTargetEventId: String? = null

    private fun currentWatchLookupStamp() = WatchLookupStamp(
        channels = System.identityHashCode(liveChannels.value),
        epg = System.identityHashCode(epgByChannelId.value),
        favorites = System.identityHashCode(favoriteKeys.value),
        preferIsraeli = preferIsraeliStreamsPref.value,
        picks = System.identityHashCode(leagueChannelMemory.value)
    )

    private fun cachedWatchLookup(fixture: FootballFixture, stamp: WatchLookupStamp, nowMs: Long): CachedWatchLookup? =
        watchLookupCache[fixture.eventId]?.takeIf {
            it.stamp == stamp && nowMs - it.atMs < WATCH_LOOKUP_TTL_MS && it.wasLive == fixture.isLive
        }

    /** Runs on a background thread. */
    private fun lookUpWatchResolution(
        fixture: FootballFixture,
        stamp: WatchLookupStamp,
        reuseEmpty: Boolean = true
    ): MatchStreamResolution? {
        val now = System.currentTimeMillis()
        cachedWatchLookup(fixture, stamp, now)?.let { hit ->
            val empty = hit.resolution == null || hit.resolution.candidates.isEmpty()
            if (reuseEmpty || !empty) return hit.resolution
        }
        val channels = liveChannels.value
        if (channels.isEmpty()) return null
        val pending = kotlinx.coroutines.CompletableDeferred<MatchStreamResolution?>()
        inFlightWatchLookups[fixture.eventId] = pending
        val resolution = try {
            runCatching {
                MatchStreamMatcher.resolveStreamsForFixture(
                    fixture = fixture,
                    channels = channels,
                    epgByChannelId = epgByChannelId.value,
                    favoriteKeys = favoriteKeys.value,
                    preferIsraeliStreams = preferIsraeliStreamsPref.value,
                    rememberedIds = leagueChannelMemory.value[
                        FootballDirectory.canonicalLeagueSlug(fixture.leagueSlug)
                    ].orEmpty()
                )
            }.getOrNull()
        } finally {
            inFlightWatchLookups.remove(fixture.eventId, pending)
        }
        pending.complete(resolution)
        if (watchLookupCache.size > 64) watchLookupCache.clear()
        watchLookupCache[fixture.eventId] = CachedWatchLookup(stamp, now, resolution, fixture.isLive)
        return resolution
    }

    /**
     * Lookup for a press: waits for a background lookup of the same match that is already running
     * (instead of scanning every channel a second time beside it), else uses the cache, else scans.
     * A cached "nothing found" is not trusted for a press; it is looked up again.
     */
    private suspend fun watchResolutionForPress(fixture: FootballFixture, stamp: WatchLookupStamp): MatchStreamResolution? {
        inFlightWatchLookups[fixture.eventId]?.let { running ->
            val shared = running.await()
            if (shared != null && shared.candidates.isNotEmpty()) return shared
        }
        return withContext(Dispatchers.Default) { lookUpWatchResolution(fixture, stamp, reuseEmpty = false) }
    }

    /** Finds the channel for the match shown in the stats drawer. Only looks, never switches. */
    private fun updateShownFixtureWatchTarget(fixture: FootballFixture?) {
        // The same match is being looked up right now: let that lookup finish.
        if (fixture != null && watchTargetJob?.isActive == true && watchTargetEventId == fixture.eventId) return
        watchTargetJob?.cancel()
        watchTargetEventId = fixture?.eventId
        if (fixture == null) {
            _shownFixtureWatchTarget.value = null
            return
        }
        if (_shownFixtureWatchTarget.value?.eventId != fixture.eventId) _shownFixtureWatchTarget.value = null
        val currentId = _activePlayback.value?.itemKey
        if (liveChannels.value.isEmpty()) return
        val stamp = currentWatchLookupStamp()
        // Looked up already (when the drawer opened): show the button right away.
        cachedWatchLookup(fixture, stamp, System.currentTimeMillis())?.let { hit ->
            _shownFixtureWatchTarget.value = FixtureWatchTargets.from(hit.resolution, currentId)
            prefetchDrawerWatchTargets(stamp)
            return
        }
        watchTargetJob = safeScope.launch {
            val resolution = withContext(Dispatchers.Default) { lookUpWatchResolution(fixture, stamp) }
            if (!isActive || _activeMatchFixture.value?.eventId != fixture.eventId) return@launch
            _shownFixtureWatchTarget.value = FixtureWatchTargets.from(resolution, currentId)
            prefetchDrawerWatchTargets(stamp)
        }
    }

    /**
     * After the shown match, looks up the drawer's other live or soon-starting matches one by one
     * in the background, so switching to one of them shows its button at once.
     */
    private fun prefetchDrawerWatchTargets(stamp: WatchLookupStamp) {
        if (watchPrefetchJob?.isActive == true) return
        prefetchWatchTargets(_matchCenterFixtures.value, stamp, limit = 24, forHub = false)
    }

    /**
     * While the football hub is open, looks up today's live and soon-starting matches in the
     * background (live first), so pressing one opens its channel without the multi-second scan
     * over every channel. Results share the drawer's cache.
     */
    fun prefetchHubWatchTargets() {
        if (liveChannels.value.isEmpty()) return
        // The hub is what's on screen now: its matches replace a drawer prefetch still running.
        if (watchPrefetchJob?.isActive == true && watchPrefetchIsHub) return
        watchPrefetchJob?.cancel()
        val fixtures = footballDays.shown.value.sortedByDescending { it.isLive }
        prefetchWatchTargets(fixtures, currentWatchLookupStamp(), limit = 12, forHub = true)
    }

    /** The hub closed: stop its background lookups so they don't slow down what comes next (the player). */
    fun cancelHubWatchPrefetch() {
        if (watchPrefetchIsHub) watchPrefetchJob?.cancel()
    }

    private fun prefetchWatchTargets(fixtures: List<FootballFixture>, stamp: WatchLookupStamp, limit: Int, forHub: Boolean) {
        val now = System.currentTimeMillis()
        val todo = fixtures
            .filter { fx ->
                !fx.isFinished && (fx.isLive || (fx.kickoffMs > 0 && kotlin.math.abs(fx.kickoffMs - now) < 3 * 60 * 60_000L))
            }
            .filter { cachedWatchLookup(it, stamp, now) == null }
            .take(limit)
        if (todo.isEmpty()) return
        watchPrefetchIsHub = forHub
        watchPrefetchJob = safeScope.launch(Dispatchers.Default) {
            for (fx in todo) {
                if (!isActive || currentWatchLookupStamp() != stamp) return@launch
                lookUpWatchResolution(fx, stamp)
                yield()
            }
        }
    }

    /** The viewer tapped "watch this match" in the stats drawer. */
    fun watchShownFixture() {
        val fixture = _activeMatchFixture.value ?: return
        val target = _shownFixtureWatchTarget.value?.takeIf { it.eventId == fixture.eventId } ?: return
        _shownFixtureWatchTarget.value = null
        playFixtureOnChannel(fixture = fixture, channel = target.channel, resolution = target.resolution)
    }

    /**
     * Called when the stats drawer opens and every 35 seconds while it's open. Detects the match on
     * the channel (unless the viewer picked one), then refreshes its score, events and lineups.
     */
    fun refreshActiveMatchDetails() {
        safeScope.launch {
            val chosen = _activeMatchFixture.value
            // Start the channel lookup for the match already shown, without waiting for the
            // fixtures download below (the result is cached, so the second call is free).
            if (chosen != null) updateShownFixtureWatchTarget(chosen)
            if (chosen == null || activeMatchAutoDetected) {
                val fixtures = loadMatchCenterFixtures()
                val ranked = rankFixturesForCurrentPlayback(fixtures)
                val detected = MatchDetection.detect(
                    fixtures = fixtures,
                    programs = currentPlaybackPrograms(),
                    channelName = _activePlayback.value?.title.orEmpty(),
                    nowMs = System.currentTimeMillis()
                )
                _suggestedMatchIds.value = ranked.map { it.fixture.eventId }
                if (detected != null && detected.eventId != chosen?.eventId) {
                    // Same channel, next match (e.g. a double header on ספורט 1).
                    _activeMatchFixture.value = detected
                    _activeMatchDetails.value = null
                    activeMatchAutoDetected = true
                    _activePlayback.value?.itemKey?.let { activeMatchChannelIds = activeMatchChannelIds + it }
                }
            } else if (_matchCenterFixtures.value.isEmpty()) {
                loadMatchCenterFixtures()
            }
            _activeMatchFixture.value?.let { loadMatchDetails(it) }
            updateShownFixtureWatchTarget(_activeMatchFixture.value)
        }
    }

    private fun currentPlaybackPrograms(): List<CachedEpgEntity> {
        val req = _activePlayback.value ?: return emptyList()
        val epgMap = epgByChannelId.value
        return epgMap[req.itemKey]?.takeIf { it.isNotEmpty() }
            ?: epgMap[req.epgChannelId]?.takeIf { req.epgChannelId.isNotBlank() && it.isNotEmpty() }
            ?: emptyList()
    }

    /** [fromStatsScreen]: the stats screen is open, so Highlightly requests may be spent. */
    private fun loadMatchDetails(fixture: FootballFixture, fromStatsScreen: Boolean = true) {
        safeScope.launch {
            _activeMatchDetailsLoading.value = true
            val details = runCatching {
                footballApiClient.fetchMatchDetails(
                    fixture,
                    if (fromStatsScreen) QuotaUse.USER else QuotaUse.CACHE_ONLY
                )
            }.getOrElse { FootballMatchDetails(fixture) }
            _activeMatchDetails.value = details
            _activeMatchDetailsLoading.value = false
        }
    }

    fun addParallelMatchToMultiView(fixture: FootballFixture, isCasting: Boolean = false) {
        safeScope.launch {
            val all = liveChannels.value
            if (all.size < 2) {
                _statusBanner.value = "הקטלוג עדיין נטען — נסה שוב בעוד רגע."
                return@launch
            }
            // Also a hidden channel, when it is the one playing.
            val curLive = _activePlayback.value.liveChannel(::channelById)
            val resolution = watchResolutionForPress(fixture, currentWatchLookupStamp())
            val second = resolution?.candidates?.firstOrNull { it.channel.streamId != curLive?.streamId }?.channel
            if (curLive != null && second != null) {
                leavePlayerForSplitScreen()
                _detailOverlay.value = DetailOverlayState.None
                _multiViewChannels.value = listOf(curLive, second)
            } else if (second != null) {
                openMultiView(second)
            } else {
                openSportsMultiView()
            }
            // The split screen took over from the player that was casting: free the provider's connection.
            if (isCasting && _multiViewChannels.value.isNotEmpty()) com.example.data.cast.Chromecast.stop()
        }
    }

    fun toggleFixtureReminder(context: Context, fixture: FootballFixture) {
        val key = MatchReminderManager.reminderKey("fix_${fixture.eventId}", fixture.kickoffMs)
        safeScope.launch {
            // Also the same match set from another source (its bell shows as set).
            val records = prefsRepo.scheduledReminderRecords.first().filter { it.isFor(fixture) }
            val current = records.map { it.key }.toSet() +
                prefsRepo.scheduledReminderKeys.first().filter { it == key }
            if (current.isNotEmpty()) {
                rememberCancelledReminder(
                    "fix_${fixture.eventId}", fixture.leagueNameHe,
                    "${fixture.homeTeam} - ${fixture.awayTeam}", fixture.kickoffMs
                )
                records.forEach { rememberCancelledReminder(it.streamId, it.channelName, it.programTitle, it.startTimeMs) }
                current.forEach {
                    MatchReminderManager.cancelReminder(context, it)
                    prefsRepo.removeScheduledReminderKey(it)
                }
                current.forEach { unpublishReminder(it) }
                _statusBanner.value = "התזכורת עבור ${fixture.homeTeam} נגד ${fixture.awayTeam} בוטלה."
            } else {
                val scheduled = MatchReminderManager.scheduleReminder(
                    context = context,
                    channelName = fixture.leagueNameHe,
                    programTitle = "${fixture.homeTeam} - ${fixture.awayTeam}",
                    streamId = "fix_${fixture.eventId}",
                    startTimeMs = fixture.kickoffMs
                )
                if (scheduled) {
                    prefsRepo.addScheduledReminder(
                        ScheduledReminderRecord(
                            key = key,
                            streamId = "fix_${fixture.eventId}",
                            channelName = fixture.leagueNameHe,
                            programTitle = "${fixture.homeTeam} - ${fixture.awayTeam}",
                            startTimeMs = fixture.kickoffMs
                        )
                    )
                    publishReminder(
                        "fix_${fixture.eventId}", fixture.leagueNameHe,
                        "${fixture.homeTeam} - ${fixture.awayTeam}", fixture.kickoffMs
                    )
                    _statusBanner.value = "נקבעה תזכורת 5 דקות לפני ${fixture.homeTeam} נגד ${fixture.awayTeam}."
                } else {
                    _statusBanner.value = "המשחק כבר התחיל או הסתיים."
                }
            }
        }
    }

    fun findNowNextForChannel(
        epgChannelId: String,
        epgMap: Map<String, List<CachedEpgEntity>>,
        nowMs: Long = System.currentTimeMillis(),
        fallbackKey: String = ""
    ): EpgNowNext {
        val list = epgMap[epgChannelId]?.takeIf { epgChannelId.isNotBlank() && it.isNotEmpty() }
            ?: epgMap[fallbackKey]?.takeIf { fallbackKey.isNotBlank() && it.isNotEmpty() }
            ?: return EpgNowNext(null, null)
        val current = list.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
        val next = list.firstOrNull { it.startTimeMs >= (current?.endTimeMs ?: nowMs) }
        return EpgNowNext(current, next)
    }
}

/**
 * Re-subscribes a Firestore snapshot flow after an error, with back-off (2 s doubling to 60 s),
 * instead of ending it. [onOutage] runs on the first error of each outage, [onRecovered] when data
 * arrives again after one; the back-off starts over after each recovery. Cancellation passes through.
 */
private fun <T> kotlinx.coroutines.flow.Flow<T>.retryCloudListener(
    label: String,
    onRecovered: () -> Unit = {},
    onOutage: (Throwable) -> Unit
): kotlinx.coroutines.flow.Flow<T> {
    val failures = java.util.concurrent.atomic.AtomicLong(0L)
    return this
        .onEach { if (failures.getAndSet(0L) > 0L) onRecovered() }
        .retryWhen { error, _ ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) return@retryWhen false
            val n = failures.getAndIncrement()
            if (n == 0L) onOutage(firestoreError ?: error)
            kotlinx.coroutines.delay(cloudRetryDelayMs(n))
            true
        }
}

internal fun cloudRetryDelayMs(attempt: Long): Long =
    (2_000L shl attempt.coerceAtMost(5L).toInt()).coerceAtMost(60_000L)

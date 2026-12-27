package com.example.ui.player

import com.example.ui.components.LuminaProgressBar
import com.example.ui.theme.EaseDrawer
import com.example.ui.theme.EaseOutStrong
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.EnterTransition
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.Bidi
import android.os.SystemClock
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Rational
import android.util.TypedValue
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.State
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.findActivity
import com.example.data.football.FootballFixture
import com.example.data.football.FixtureWatchTarget
import com.example.data.football.FootballMatchDetails
import com.example.data.iptv.XtreamClient
import com.example.data.local.HoldOkHint
import com.example.data.local.MeasuredQuality
import com.example.data.local.StreamQualityMemory
import com.example.data.local.AudioDelayMemory
import com.example.data.local.AspectRatioMode
import com.example.data.local.BufferProfile
import com.example.data.iptv.MemoryBudget
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.PreferredLanguagePref
import com.example.data.local.SubtitleStylePrefs
import com.example.ui.components.DpadPressState
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalAutoPipSetter
import com.example.ui.components.LocalIsInPipMode
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.forChannel
import com.example.ui.components.formatTimeHm
import com.example.ui.components.formatTimeRangeHm
import com.example.ui.components.luminaInteractive
import com.example.ui.screens.ChannelScheduleDialog
import com.example.ui.theme.ElectricSapphireBright
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.BreakUi
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.HalfTimeOffer
import com.example.viewmodel.RecapOffer
import com.example.viewmodel.LiveGoalAlert
import com.example.viewmodel.PlaybackRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt

@OptIn(UnstableApi::class, ExperimentalLayoutApi::class)
@Composable
fun LuminaPlayerScreen(
    request: PlaybackRequest,
    contextChannels: List<CachedChannelEntity>,
    allLiveChannels: List<CachedChannelEntity>,
    /** Hidden from the lists, but one of them can be playing (a reminder, "send to TV"). */
    hiddenChannels: List<CachedChannelEntity> = emptyList(),
    favoriteKeys: Set<String>,
    aspectRatioMode: AspectRatioMode,
    isFavorite: Boolean,
    findNowNext: (String) -> EpgNowNext,
    onChangeAspectRatio: (AspectRatioMode) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectChannel: (CachedChannelEntity, List<CachedChannelEntity>) -> Unit,
    onZapChannel: (Int) -> Unit,
    zapPreview: CachedChannelEntity? = null,
    onPlayNextEpisode: () -> Unit,
    onSilenced: (Boolean) -> Unit = {},
    onOpenMultiView: () -> Unit,
    supportsCatchup: Boolean = false,
    onOpenCatchupArchive: () -> Unit = {},
    bufferProfile: BufferProfile = BufferProfile.BALANCED,
    autoReconnectEnabled: Boolean = true,
    /** TV: switch the screen to a refresh rate that fits the stream. */
    matchRefreshRate: Boolean = false,
    subtitleStyle: SubtitleStylePrefs = SubtitleStylePrefs(),
    backupChannels: List<CachedChannelEntity> = emptyList(),
    liveFixtures: List<FootballFixture> = emptyList(),
    suggestedFixtureIds: List<String> = emptyList(),
    activeMatchFixture: FootballFixture? = null,
    activeMatchDetails: FootballMatchDetails? = null,
    activeMatchDetailsLoading: Boolean = false,
    antiSpoilerMode: Boolean = false,
    onToggleAntiSpoilerMode: (Boolean) -> Unit = {},
    onSwitchBackupChannel: (CachedChannelEntity) -> Unit = {},
    onSelectMatchForStats: (FootballFixture) -> Unit = {},
    onRefreshMatchStats: () -> Unit = {},
    onOpenParallelFixture: (FootballFixture) -> Unit = {},
    shownFixtureWatchTarget: FixtureWatchTarget? = null,
    onWatchShownFixture: () -> Unit = {},
    /** The match, and whether a Chromecast plays this stream (it stops when the split screen opens). */
    onAddParallelToMultiView: (FootballFixture, Boolean) -> Unit = { _, _ -> },
    previousChannel: CachedChannelEntity? = null,
    onSwitchPreviousChannel: () -> Unit = {},
    favoriteChannelOrder: List<String> = emptyList(),
    /** The channel drawer's filter, remembered on this device. */
    quickZapFilter: String = "",
    onChangeQuickZapFilter: (String) -> Unit = {},
    channelSchedulePrograms: List<CachedEpgEntity> = emptyList(),
    scheduledReminderKeys: Set<String> = emptySet(),
    onPlayCatchupProgram: (CachedEpgEntity) -> Unit = {},
    onToggleProgramReminder: (CachedEpgEntity) -> Unit = {},
    onStartOverCurrentProgram: () -> Unit = {},
    /** Phone: hand what is playing to the TV, at the current position. */
    /** The position, and whether a Chromecast is playing this now. */
    onSendToTv: (Long, Boolean) -> Unit = { _, _ -> },
    /** Live paused for a while on an archive channel: continue from the pause point (catch-up). */
    onResumeLiveFromPause: (Long) -> Unit = {},
    /** In catch-up / paused live: jump back to the live broadcast. */
    onReturnToLive: () -> Unit = {},
    recordingKeys: Set<String> = emptySet(),
    onToggleRecording: ((CachedEpgEntity) -> Unit)? = null,
    preferredAudioLang: PreferredLanguagePref = PreferredLanguagePref.AUTO,
    preferredSubtitleLang: PreferredLanguagePref = PreferredLanguagePref.AUTO,
    activeGoalAlert: LiveGoalAlert? = null,
    onDismissGoalAlert: () -> Unit = {},
    /** "Switch to the match" on a goal alert: plays from just before the goal where it can. */
    onWatchGoal: (LiveGoalAlert) -> Unit = { onOpenParallelFixture(it.fixture) },
    /** "הפסקה" (see MatchBreak). A State, read only by the small parts that count down. */
    breakUi: State<BreakUi?> = NO_BREAK,
    onStartBreak: (Int) -> Unit = {},
    onReturnFromBreak: () -> Unit = {},
    onCancelBreak: () -> Unit = {},
    halfTimeOffer: HalfTimeOffer? = null,
    onAcceptHalfTimeOffer: () -> Unit = {},
    onDismissHalfTimeOffer: () -> Unit = {},
    recapOffer: RecapOffer? = null,
    onRecapOfferShown: () -> Unit = {},
    onAcceptRecapOffer: () -> Unit = {},
    onDismissRecapOffer: () -> Unit = {},
    /** Another card (a reminder) is on screen: the half-time offer waits. */
    holdOffers: Boolean = false,
    onSaveProgress: (PlaybackRequest, Long, Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTv = LocalIsTvMode.current
    val isInPipMode = LocalIsInPipMode.current
    val setAutoPip = LocalAutoPipSetter.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isTrueLive = request.contentType == MediaContentType.LIVE && !request.isCatchup
    val nowNext = rememberNowNext(request, findNowNext)
    // Read by the long-lived player listener: one holder, reset when the stream changes.
    val livePausedAt = remember { mutableLongStateOf(0L) }
    // Set right before a pause the viewer didn't ask for (cast, sleep timer, external player),
    // so it doesn't count as a live pause.
    val skipLivePause = remember { booleanArrayOf(false) }
    LaunchedEffect(request.streamUrl) { livePausedAt.longValue = 0L }
    val latestCanTimeshift by rememberUpdatedState(isTrueLive && supportsCatchup)
    val latestOnResumeLiveFromPause by rememberUpdatedState(onResumeLiveFromPause)
    val isSeekable = !isTrueLive
    val latestRequest by rememberUpdatedState(request)
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnPlayNextEpisode by rememberUpdatedState(onPlayNextEpisode)
    val latestAutoReconnect by rememberUpdatedState(autoReconnectEnabled)
    val latestIsTrueLive by rememberUpdatedState(isTrueLive)

    var showControls by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showMatchStatsDrawer by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var showAudioSyncDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showBreakDialog by remember { mutableStateOf(false) }
    val breakActive by remember(breakUi) { derivedStateOf { breakUi.value != null } }
    // Where it returns, when the viewer is away from it. Both change only with the channel.
    val breakAwayFrom by remember(breakUi) { derivedStateOf { breakUi.value?.takeIf { !it.atHome }?.target?.streamId } }
    // The return card (drawn by the shell, over the player) is up and holds the remote.
    val breakReturning by remember(breakUi) { derivedStateOf { breakUi.value?.returning == true } }
    var showCastPicker by remember { mutableStateOf(false) }
    val castAvailable by com.example.data.cast.Chromecast.available.collectAsStateWithLifecycle()
    var isAudioOnlyMode by remember { mutableStateOf(false) }
    var audioDelayMs by remember { mutableIntStateOf(0) }
    var channelDigitBuffer by remember { mutableStateOf("") }
    var isForcedLandscape by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    // Playing, or will as soon as the stream is loaded (false = paused).
    var playRequested by remember { mutableStateOf(true) }

    // Enable automatic Picture-in-Picture on phone when actively playing video (disabled in Audio-Only mode!)
    LaunchedEffect(isTv, isPlaying, isAudioOnlyMode) {
        setAutoPip(!isTv && isPlaying && !isAudioOnlyMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            setAutoPip(false)
            BackgroundAudioService.stop(context)
        }
    }
    var isBuffering by remember { mutableStateOf(true) }
    // These are written by the player listener, which is created once per player. They must
    // not be keyed on the stream URL: a keyed state is replaced on every channel change while
    // the listener keeps writing to the old one, so after the first zap errors, reconnects and
    // the quality badges silently stopped reaching the screen. The load effect resets them.
    var playbackEnded by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var reconnectAttempts by remember { mutableIntStateOf(0) }
    // When the current stream became ready (0 = not playing). See StreamErrorPolicy.STEADY_PLAYBACK_MS.
    var readySinceMs by remember { mutableLongStateOf(0L) }
    // Sources already tried by automatic failover since playback was last healthy.
    val failoverTried = remember { mutableSetOf<String>() }
    var playerNotice by remember { mutableStateOf<String?>(null) }
    // Technical code of the last error, shown small under the plain Hebrew reason.
    var errorCodeText by remember { mutableStateOf("") }
    // Errors since the stream last became ready (any kind).
    var attemptsSinceReady by remember { mutableIntStateOf(0) }
    // The source automatic failover just switched to; any other new source starts a fresh chain.
    var autoFailoverTarget by remember { mutableStateOf<String?>(null) }
    val latestBackupChannels by rememberUpdatedState(backupChannels)
    val latestOnSwitchBackup by rememberUpdatedState(onSwitchBackupChannel)
    val stallWatchdog = remember { LiveStallWatchdog() }
    val liveWindowRejoins = remember { LiveWindowRejoins() }
    var isReconnecting by remember { mutableStateOf(false) }
    // What a press on play/pause would do now: while a channel loads, it pauses.
    val showsPause = isPlaying || (playRequested && errorText == null && (isBuffering || isReconnecting))
    var currentPosMs by remember(request.streamUrl) { mutableLongStateOf(request.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var interactionCounter by remember { mutableLongStateOf(0L) }
    var streamQuality by remember { mutableStateOf(StreamQualityInfo()) }
    var gestureHud by remember { mutableStateOf<GestureHudState>(GestureHudState.None) }
    var gestureTick by remember { mutableLongStateOf(0L) }
    var sleepTimerRemainingSec by remember { mutableStateOf<Int?>(null) }
    // Set when the timer was chosen as "until the end of the programme".
    var sleepProgrammeStopAtMs by remember { mutableStateOf<Long?>(null) }
    var nextEpisodeDismissed by remember(request.streamUrl) { mutableStateOf(false) }
    var nextEpisodeCountdown by remember(request.streamUrl) { mutableIntStateOf(10) }

    val rootFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val playPauseFocusRequester = remember { FocusRequester() }
    val matchStatsButtonFocusRequester = remember { FocusRequester() }
    val channelDrawerButtonFocusRequester = remember { FocusRequester() }
    val scheduleCardFocusRequester = remember { FocusRequester() }
    val backupButtonFocusRequester = remember { FocusRequester() }
    val moreButtonFocusRequester = remember { FocusRequester() }
    val breakPillFocusRequester = remember { FocusRequester() }
    var hudFocusTarget by remember { mutableStateOf(HudFocusTarget.PLAY_PAUSE) }
    // On TV the controls can show "passively" (after a channel change or when a stream starts):
    // the remote then still acts on the video (up/down keep zapping) until OK moves the focus
    // into the buttons. Pressing a key while the controls are hidden shows them "active".
    var hudInteractive by remember { mutableStateOf(false) }

    // True immersive fullscreen: keep screen awake and hide status bar (battery/notifications) & nav bar
    DisposableEffect(activity, view, lifecycleOwner) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prevCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window?.attributes?.layoutInDisplayCutoutMode
        } else null
        val prevBrightness = window?.attributes?.screenBrightness

        fun applyImmersiveMode() {
            if (window == null) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        applyImmersiveMode()

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applyImmersiveMode()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isForcedLandscape) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                window.attributes = window.attributes.apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && prevCutoutMode != null) {
                        layoutInDisplayCutoutMode = prevCutoutMode
                    }
                    if (prevBrightness != null) {
                        screenBrightness = prevBrightness
                    }
                }
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Re-assert immersive fullscreen whenever dialogs close
    LaunchedEffect(
        showTracksDialog,
        showSleepTimerDialog,
        showChannelDrawer,
        showMatchStatsDrawer,
        showMoreMenu,
        showBackupDialog
    ) {
        val window = activity?.window ?: return@LaunchedEffect
        if (!showTracksDialog && !showSleepTimerDialog && !showMoreMenu && !showBackupDialog) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-refresh live match stats every 35s while the Match Stats drawer is open
    val latestMatchFixture = rememberUpdatedState(activeMatchFixture)
    LaunchedEffect(showMatchStatsDrawer, activeMatchFixture?.eventId) {
        if (showMatchStatsDrawer) {
            // Detects the match airing on this channel (or refreshes the chosen one). If nothing
            // matches, the drawer asks the viewer to pick a match instead of guessing.
            onRefreshMatchStats()
            while (showMatchStatsDrawer) {
                delay(35_000L)
                // Keep detecting until a match is found, and keep a found match fresh until it ends.
                if (latestMatchFixture.value?.isFinished != true) {
                    onRefreshMatchStats()
                }
            }
        }
    }

    val okHttpClient = XtreamClient.playbackOkHttpClient
    val audioSyncProcessor = remember { AudioSyncProcessor() }
    val exoPlayer = remember(context, bufferProfile) {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferProfile.minBufferMs,
                bufferProfile.maxBufferMs,
                bufferProfile.bufferForPlaybackMs,
                bufferProfile.bufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(
                PlayerMemory.targetBufferBytes(isTv, MemoryBudget.forDevice(context), isMultiView = false)
            )
            .build()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioSyncProcessor))
                    .build()
            }
        }.apply {
            // A video decoder that fails to start: try the device's next one before giving up.
            setEnableDecoderFallback(true)
        }
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .apply {
                if (handlesAudioFocus(isTv, isAudible = true)) {
                    setAudioAttributes(MovieAudioAttributes, /* handleAudioFocus = */ true)
                    setHandleAudioBecomingNoisy(true)
                }
            }
            .build()
    }
    val cast = remember(exoPlayer) { CastHandover(exoPlayer) }
    // A stopped player has no length: while casting, the one it had counts.
    fun currentDurationMs(): Long = if (cast.isActive) durationMs else exoPlayer.duration.coerceAtLeast(0L)

    // Each live channel keeps its own audio sync offset. A film or a series starts at 0; the next
    // episode of the same series keeps what was set.
    val audioDelayKey = AudioDelayMemory.key(
        request.playlistId, request.contentType, request.itemKey, request.isCatchup
    )
    LaunchedEffect(audioDelayKey ?: request.seriesId.ifBlank { request.itemKey }) {
        audioDelayMs = audioDelayKey?.let { AudioDelayMemory.delayMs(context, it) } ?: 0
    }

    // Apply real-time audio sync delay
    LaunchedEffect(audioDelayMs) {
        audioSyncProcessor.delayMs = audioDelayMs
    }

    // Apply preferred default audio/subtitle languages and audio-only video track toggle
    LaunchedEffect(exoPlayer, preferredAudioLang, preferredSubtitleLang, isAudioOnlyMode) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, isAudioOnlyMode)
        if (preferredAudioLang.isoCode != null) {
            builder.setPreferredAudioLanguage(preferredAudioLang.isoCode)
        } else {
            builder.setPreferredAudioLanguages()
        }
        if (preferredSubtitleLang.isoCode != null) {
            builder.setPreferredTextLanguage(preferredSubtitleLang.isoCode)
        } else {
            builder.setPreferredTextLanguages()
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    // Keep Foreground mediaPlayback service active during Background Audio-Only Mode on phone
    LaunchedEffect(isAudioOnlyMode, request.title, nowNext.current?.title, showsPause) {
        if (isAudioOnlyMode && !isTv) {
            val subtitle = nowNext.current?.title?.takeIf { it.isNotBlank() }
                ?: request.subtitle.ifBlank { "האזנה ברקע פעילה" }
            BackgroundAudioService.startOrUpdate(
                context = context,
                title = request.title,
                subtitle = subtitle,
                isPlaying = showsPause
            )
        } else {
            BackgroundAudioService.stop(context)
        }
    }

    // React to Play/Pause & Stop controls tapped in the Background Audio notification
    LaunchedEffect(exoPlayer) {
        BackgroundAudioService.commands.collect { cmd ->
            when (cmd) {
                BackgroundAudioCommand.TOGGLE_PLAY_PAUSE -> {
                    exoPlayer.togglePlay(hasError = errorText != null)
                }
                BackgroundAudioCommand.STOP_AUDIO_MODE -> {
                    isAudioOnlyMode = false
                    exoPlayer.pause()
                    BackgroundAudioService.stop(context)
                }
            }
        }
    }

    // TV Numeric Channel Keypad auto-tune timer (1.3s after last digit)
    val matchedDigitChannel = remember(channelDigitBuffer, allLiveChannels, hiddenChannels) {
        val num = channelDigitBuffer.toIntOrNull() ?: return@remember null
        channelForDigits(num, allLiveChannels, hiddenChannels)
    }

    LaunchedEffect(channelDigitBuffer) {
        if (channelDigitBuffer.isNotEmpty() && isTrueLive) {
            delay(1300L)
            val target = matchedDigitChannel
            channelDigitBuffer = ""
            if (target != null && target.streamId != request.itemKey) {
                onSelectChannel(target, allLiveChannels)
            }
        }
    }

    // Auto-dismiss live goal alert banner
    LaunchedEffect(activeGoalAlert?.timestampMs, breakReturning) {
        // One card at a time: a goal waits for the return card, then gets its full time.
        if (activeGoalAlert != null && !breakReturning) {
            delay(goalBannerDurationMs(isTv))
            onDismissGoalAlert()
        }
    }

    // [error] is null when the stream froze without one (see LiveStallWatchdog).
    fun onStreamDropped(error: PlaybackException?, playedUntilMs: Long) {
        // Network drops and stalls are retried for as long as the viewer stays on the
        // channel. Errors that won't fix themselves (stream gone, no access, unplayable
        // format) get a few tries, then show the error.
        if (StreamErrorPolicy.wasSteady(readySinceMs, playedUntilMs)) {
            reconnectAttempts = 0
            failoverTried.clear()
        }
        readySinceMs = 0L
        attemptsSinceReady += 1
        val status = error?.let { StreamErrorPolicy.httpStatusOf(it) }
        val retry = StreamErrorPolicy.shouldRetry(
            isLive = latestIsTrueLive,
            autoReconnect = latestAutoReconnect,
            permanent = error != null && StreamErrorPolicy.isPermanent(error.errorCode, status),
            attempts = reconnectAttempts,
            // A source that loads and freezes again each time counts as failing too, although
            // it does become ready.
            failuresInARow = if (error == null) maxOf(attemptsSinceReady, reconnectAttempts + 1) else attemptsSinceReady,
            hasUntriedBackup = latestBackupChannels.any { it.streamId !in failoverTried && it.streamId != latestRequest.itemKey }
        )
        if (retry) {
            reconnectAttempts += 1
            isReconnecting = true
            isBuffering = true
            errorText = null
            return
        }
        // This source is dead: move to the best backup source of the same channel
        // once, before showing an error.
        val backup = if (latestIsTrueLive && latestAutoReconnect) {
            failoverTried.add(latestRequest.itemKey)
            StreamErrorPolicy.pickFailover(latestBackupChannels, failoverTried)
        } else null
        if (backup != null) {
            failoverTried.add(backup.streamId)
            autoFailoverTarget = backup.streamId
            playerNotice = "המקור לא עובד. עברתי אל ${Bidi.isolate(backup.name)}"
            isReconnecting = false
            isBuffering = true
            errorText = null
            latestOnSwitchBackup(backup)
            return
        }
        isReconnecting = false
        isBuffering = false
        val code = error?.errorCode ?: PlaybackException.ERROR_CODE_TIMEOUT
        val codeName = PlaybackException.getErrorCodeName(code)
        errorText = StreamErrorPolicy.hebrewReason(code, status)
        errorCodeText = status?.let { "$codeName · HTTP $it" } ?: codeName
    }

    // Bind playback listener, stream quality telemetry, and lifecycle cleanup
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                playbackEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    errorText = null
                    isReconnecting = false
                    // The retry counter only starts over after real playback (see onPlayerError):
                    // a dead channel whose playlist loads but whose video doesn't would otherwise
                    // reset it on every attempt and spin forever.
                    if (readySinceMs == 0L) readySinceMs = SystemClock.elapsedRealtime()
                    attemptsSinceReady = 0
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            // Live pause: remember when the viewer paused live; on resume after a while, continue
            // from that moment through the provider's archive instead of jumping to live.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playRequested = playWhenReady
                if (playWhenReady && cast.isActive) {
                    // Play here takes the stream back from the Chromecast.
                    cast.takeBack()
                    exoPlayer.resumeAfterCast(latestIsTrueLive, cast.positionMs)
                    return
                }
                if (!latestCanTimeshift) return
                val now = System.currentTimeMillis()
                if (!playWhenReady) {
                    val skip = skipLivePause[0]
                    skipLivePause[0] = false
                    // Only a pause from the controls, the remote or a media key while the player is
                    // on screen. Leaving the app (ON_STOP: state already below STARTED) rejoins live.
                    if (!skip && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                        lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    ) livePausedAt.longValue = now
                } else if (playWhenReady && livePausedAt.longValue > 0L) {
                    val pausedAt = livePausedAt.longValue
                    livePausedAt.longValue = 0L
                    if (LivePause.shouldTimeshift(pausedAt, now)) latestOnResumeLiveFromPause(pausedAt)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    streamQuality = streamQuality.copy(
                        width = videoSize.width,
                        height = videoSize.height
                    )
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                var fps = streamQuality.frameRate
                var channels = streamQuality.audioChannels
                var width = streamQuality.width
                var height = streamQuality.height
                var codec = streamQuality.codec
                for (group in tracks.groups) {
                    if (!group.isSelected) continue
                    for (i in 0 until group.length) {
                        if (!group.isTrackSelected(i)) continue
                        val fmt = group.getTrackFormat(i)
                        if (group.type == C.TRACK_TYPE_VIDEO) {
                            if (fmt.frameRate > 0f) fps = fmt.frameRate
                            if (fmt.width > 0) width = fmt.width
                            if (fmt.height > 0) height = fmt.height
                            MeasuredQuality.codecName(fmt.sampleMimeType).takeIf { it.isNotBlank() }?.let { codec = it }
                        } else if (group.type == C.TRACK_TYPE_AUDIO) {
                            if (fmt.channelCount > 0) channels = fmt.channelCount
                        }
                    }
                }
                streamQuality = StreamQualityInfo(width, height, fps, channels, codec)
            }

            override fun onPlayerError(error: PlaybackException) {
                val now = SystemClock.elapsedRealtime()
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW &&
                    latestIsTrueLive &&
                    exoPlayer.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
                    liveWindowRejoins.allow(now)
                ) {
                    exoPlayer.rejoinLive()
                    return
                }
                onStreamDropped(error, playedUntilMs = now)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = cast.currentPositionMs()
            val dur = currentDurationMs()
            latestOnSaveProgress(latestRequest, pos, dur)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    PlayerMediaSession(player = exoPlayer, sessionId = "lumina_player")

    MatchTvRefreshRate(
        enabled = isTv && matchRefreshRate,
        player = exoPlayer,
        window = activity?.window,
        view = view,
        streamUrl = request.streamUrl,
        isZapping = zapPreview != null
    )

    PauseWhenBackgrounded(
        players = remember(exoPlayer) { listOf(exoPlayer) },
        isLive = isTrueLive,
        keepPlayingInBackground = { isAudioOnlyMode }
    )
    ReportSilenced(players = remember(exoPlayer) { listOf(exoPlayer) }, onSilenced = onSilenced)

    // Silent Auto-Reconnect loop for live stream hiccups
    LaunchedEffect(isReconnecting, reconnectAttempts, request.streamUrl) {
        if (isReconnecting && reconnectAttempts >= 1) {
            delay((reconnectAttempts * 1500L).coerceAtMost(15_000L))
            exoPlayer.awaitNotSilenced()
            if (isReconnecting) {
                exoPlayer.rejoinLive()
            }
        }
    }

    // A live stream that freezes without an error is a dropped stream too.
    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(1000L)
            val now = SystemClock.elapsedRealtime()
            val stalled = stallWatchdog.isStalled(
                shouldPlay = latestIsTrueLive && latestAutoReconnect && exoPlayer.playWhenReady &&
                    exoPlayer.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
                    // Idle: a retry is waiting its turn, or the error is on screen.
                    exoPlayer.playbackState != Player.STATE_IDLE &&
                    lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                isPlaying = exoPlayer.isPlaying,
                positionMs = exoPlayer.playedPositionMs(),
                nowMs = now
            )
            if (stalled) {
                exoPlayer.stop() // prepare() does nothing unless the player is idle
                onStreamDropped(error = null, playedUntilMs = stallWatchdog.lastPlayedMs)
            }
        }
    }

    // Load media whenever streamUrl or exoPlayer changes (including fast channel zapping & Next Episode!)
    LaunchedEffect(exoPlayer, request.streamUrl) {
        // Another item opens here while casting: the Chromecast must not hold the connection.
        cast.takeBack()
        errorText = null
        isReconnecting = false
        reconnectAttempts = 0
        readySinceMs = 0L
        attemptsSinceReady = 0
        stallWatchdog.reset()
        liveWindowRejoins.reset()
        // A zap or a source picked by hand: earlier failover attempts no longer apply.
        val isAutoFailover = request.itemKey == autoFailoverTarget
        if (!isAutoFailover) failoverTried.clear()
        autoFailoverTarget = null
        isBuffering = true
        playbackEnded = false
        durationMs = 0L
        streamQuality = StreamQualityInfo()
        val mediaItem = MediaItem.fromUri(request.streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        if (isSeekable && request.startPositionMs > 5_000L) {
            exoPlayer.seekTo(request.startPositionMs)
        }
        exoPlayer.playWhenReady = StreamErrorPolicy.playAfterLoad(isAutoFailover, exoPlayer.playWhenReady)
        if (!isLocked) {
            showControls = true
            interactionCounter++
        }
    }

    // Remember the real picture quality of each live stream you watch, for the channel lists
    // and the source switcher (only measured values, never guesses from the channel name).
    // Within one viewing only the best variant counts: adaptive streams start low and can dip
    // on a slow network for a moment; neither should be saved over the real quality.
    var bestQualityThisViewing by remember(request.streamUrl) { mutableStateOf<MeasuredQuality?>(null) }
    LaunchedEffect(streamQuality, request.streamUrl) {
        val measured = streamQuality.toMeasured()
        if (!isTrueLive || !measured.isKnown) return@LaunchedEffect
        val best = bestQualityThisViewing
        if (best != null && measured.rank <= best.rank) return@LaunchedEffect
        delay(3000L) // a variant must play steadily for a few seconds to count
        val stamped = measured.copy(measuredAtMin = MeasuredQuality.nowMin())
        bestQualityThisViewing = stamped
        StreamQualityMemory.record(
            context,
            StreamQualityMemory.key(request.playlistId, request.itemKey),
            stamped
        )
    }

    // Periodic UI progress update & cloud progress sync for VOD/Episodes
    LaunchedEffect(exoPlayer, request.streamUrl) {
        var tick = 0
        while (true) {
            delay(1000L)
            if (cast.isActive) {
                cast.sync(
                    remotePositionMs = { com.example.data.cast.Chromecast.positionMs(request.streamUrl) },
                    remoteSeek = { com.example.data.cast.Chromecast.seekTo(request.streamUrl, it) }
                )
                currentPosMs = cast.positionMs
                continue
            }
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (isSeekable && !request.isCatchup && tick % 15 == 0 && isPlaying && durationMs > 0L) {
                onSaveProgress(request, currentPosMs, durationMs)
            }
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerRemainingSec != null) {
        while (sleepTimerRemainingSec != null) {
            delay(1000L)
            val counted = sleepTimerRemainingSec ?: break
            // "Until the end of the programme" follows the clock, so it can't drift from its time.
            val rem = sleepProgrammeStopAtMs
                ?.let { SleepAtProgrammeEnd.secondsUntil(it, System.currentTimeMillis()) }
                ?: counted
            if (rem <= 1) {
                sleepTimerRemainingSec = null
                sleepProgrammeStopAtMs = null
                skipLivePause[0] = exoPlayer.playWhenReady
                exoPlayer.pause()
                latestOnSaveProgress(
                    latestRequest,
                    cast.currentPositionMs(),
                    currentDurationMs()
                )
                latestOnClose()
                cast.stopWithPlayer()
                break
            } else {
                sleepTimerRemainingSec = rem - 1
            }
        }
    }

    // Next-Episode countdown trigger & auto-advance
    // derivedStateOf: the position ticks every second, and reading it here directly would
    // recompose the whole player screen each second. Now only a change of the result does.
    val showNextEpisodeCard by remember(request, cast) {
        derivedStateOf {
            request.nextEpisode != null &&
                !nextEpisodeDismissed &&
                !isLocked &&
                isNextEpisodeDue(cast.isActive, playbackEnded, currentPosMs, durationMs)
        }
    }

    LaunchedEffect(showNextEpisodeCard, request.streamUrl) {
        if (showNextEpisodeCard) {
            nextEpisodeCountdown = 10
            while (nextEpisodeCountdown > 0) {
                delay(1000L)
                nextEpisodeCountdown--
            }
            if (!nextEpisodeDismissed) {
                latestOnPlayNextEpisode()
            }
        }
    }

    // Auto-hide gesture HUD pill
    LaunchedEffect(gestureTick) {
        if (gestureHud !is GestureHudState.None) {
            delay(950L)
            gestureHud = GestureHudState.None
        }
    }

    // Auto-hide unlock pill when locked
    LaunchedEffect(isLocked, showUnlockButton) {
        if (isLocked && showUnlockButton) {
            delay(3000L)
            showUnlockButton = false
        }
    }

    // Auto-hide main HUD after 4.5s idle
    LaunchedEffect(
        showControls,
        showChannelDrawer,
        showMatchStatsDrawer,
        showScheduleDialog,
        showMoreMenu,
        showBackupDialog,
        showTracksDialog,
        showSleepTimerDialog,
        showAudioSyncDialog,
        showBreakDialog,
        interactionCounter
    ) {
        if (showControls &&
            !showBreakDialog &&
            !showAudioSyncDialog &&
            !showChannelDrawer &&
            !showMatchStatsDrawer &&
            !showScheduleDialog &&
            !showMoreMenu &&
            !showBackupDialog &&
            !showTracksDialog &&
            !showSleepTimerDialog &&
            isPlaying
        ) {
            delay(4500L)
            showControls = false
        }
    }

    // ---- TV remote focus -------------------------------------------------------------
    // The root box takes the remote keys while the controls are hidden or passive. When the
    // controls become active, focus goes straight to a button (play/pause, or the button that
    // opened the drawer that just closed). Otherwise focus goes back to the root at once: if the
    // focused button just disappears, focus is lost and the next press on the remote does nothing.
    // Menus and dialogs are drawn inside the player (a dialog window over the video made it
    // flicker on the TV box), so while one is open it owns the remote and the controls step
    // aside: otherwise the arrows could wander from the menu onto the buttons behind it.
    val isMenuOpen = showMoreMenu || showBackupDialog || showTracksDialog || showSleepTimerDialog ||
        showAudioSyncDialog || showBreakDialog || (showScheduleDialog && isTrueLive)
    val isHudVisible = showControls && !isAudioOnlyMode && !showChannelDrawer && !showMatchStatsDrawer &&
        !showScheduleDialog && !isMenuOpen && !isLocked && !isInPipMode
    val isDrawerOpen = (showChannelDrawer || showMatchStatsDrawer || isMenuOpen) && !isLocked && !isInPipMode
    val hudHoldsFocus = isHudVisible && (hudInteractive || !isTv)

    LaunchedEffect(showControls) {
        if (!showControls) hudInteractive = false
    }

    // The return card replaces whatever was open: one thing to answer, and the remote has a clear
    // place to go back to when the card is gone.
    LaunchedEffect(breakReturning) {
        if (breakReturning && !isInPipMode) {
            showControls = false
            showChannelDrawer = false
            showMatchStatsDrawer = false
            showScheduleDialog = false
            showMoreMenu = false
            showBackupDialog = false
            showTracksDialog = false
            showSleepTimerDialog = false
            showAudioSyncDialog = false
            showBreakDialog = false
        }
    }

    // The offers: only over a clear picture. They wait behind anything else on screen, and their
    // 20 seconds count only while they are seen. What was missed comes before the half-time break.
    val canShowOffer = isTrueLive &&
        !isHudVisible && !isDrawerOpen && !isLocked && !isInPipMode && !isAudioOnlyMode && !showCastPicker &&
        !breakReturning && !cast.isActive && errorText == null && !isReconnecting && playerNotice == null &&
        zapPreview == null && (activeGoalAlert == null || antiSpoilerMode) && !holdOffers
    val showRecapOffer = canShowOffer && recapOffer != null && recapOffer.streamId == request.itemKey
    val showHalfTimeOffer = canShowOffer && !showRecapOffer && halfTimeOffer != null && halfTimeOffer.streamId == request.itemKey
    val showOffer = showRecapOffer || showHalfTimeOffer
    val offerKey = if (showRecapOffer) recapOffer?.fixture?.eventId else halfTimeOffer?.eventId
    // An OK pressed just as it appears was meant for the controls, and still opens them.
    var offerTakesOk by remember(showRecapOffer, showHalfTimeOffer, offerKey) { mutableStateOf(false) }
    LaunchedEffect(showRecapOffer, showHalfTimeOffer, offerKey) {
        if (showOffer) {
            delay(STRAY_OK_MS)
            if (showRecapOffer) onRecapOfferShown()
            offerTakesOk = true
            delay(20_000L - STRAY_OK_MS)
            if (showRecapOffer) onDismissRecapOffer() else onDismissHalfTimeOffer()
        }
    }

    // TV: with nothing else on screen, OK switches to the match of the goal banner.
    val isGoalBannerVisible = activeGoalAlert != null && !isInPipMode && !antiSpoilerMode && !breakReturning
    val isGoalBannerAlone = isTv && isGoalBannerVisible && !isHudVisible && !isDrawerOpen && !isLocked &&
        errorText == null && !showNextEpisodeCard
    var goalBannerTakesOk by remember { mutableStateOf(false) }
    LaunchedEffect(isGoalBannerAlone, activeGoalAlert?.timestampMs) {
        goalBannerTakesOk = false
        if (isGoalBannerAlone) {
            delay(GOAL_BANNER_OK_DELAY_MS)
            goalBannerTakesOk = true
        }
    }

    // TV: the first few times the controls are up, they say that holding OK goes back a channel.
    var showHoldOkHint by remember { mutableStateOf(false) }
    val canHintHoldOk = isTv && isTrueLive && isHudVisible && nowNext.next != null &&
        previousChannel != null && previousChannel.streamId != request.itemKey
    LaunchedEffect(canHintHoldOk) {
        if (!canHintHoldOk) return@LaunchedEffect
        showHoldOkHint = HoldOkHint.isNeeded(context)
        if (showHoldOkHint) {
            delay(HoldOkHint.READ_MS)
            HoldOkHint.recordShown(context)
        }
    }

    LaunchedEffect(isTv, hudHoldsFocus, isDrawerOpen, isLocked, isInPipMode, breakReturning) {
        if (breakReturning) return@LaunchedEffect
        if (hudHoldsFocus && isTv) {
            withFrameNanos { }
            val wanted = when (hudFocusTarget) {
                HudFocusTarget.PLAY_PAUSE -> playPauseFocusRequester
                HudFocusTarget.MATCH_STATS -> matchStatsButtonFocusRequester
                HudFocusTarget.CHANNEL_DRAWER -> channelDrawerButtonFocusRequester
                HudFocusTarget.SCHEDULE -> scheduleCardFocusRequester
                HudFocusTarget.BACKUP -> backupButtonFocusRequester
                HudFocusTarget.MORE -> moreButtonFocusRequester
                HudFocusTarget.BREAK -> breakPillFocusRequester
            }
            hudFocusTarget = HudFocusTarget.PLAY_PAUSE
            if (runCatching { wanted.requestFocus() }.isFailure) {
                runCatching { playPauseFocusRequester.requestFocus() }
            }
        } else if (!isDrawerOpen) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    fun stopForCast() {
        if (isSeekable) onSaveProgress(request, cast.currentPositionMs(), currentDurationMs())
        skipLivePause[0] = exoPlayer.playWhenReady
        cast.start()
        livePausedAt.longValue = 0L
        isReconnecting = false
        errorText = null
        playerNotice = "משודר ב־Chromecast. ניגון יחזיר לטלפון"
    }

    // The device couldn't be reached: go on here.
    LaunchedEffect(exoPlayer) {
        com.example.data.cast.Chromecast.startFailures.drop(1).collect {
            if (cast.isActive) {
                exoPlayer.play()
                playerNotice = "אין חיבור ל־Chromecast. ממשיך כאן"
            }
        }
    }

    fun retryPlayback() {
        errorText = null
        reconnectAttempts = 0
        isReconnecting = false
        isBuffering = true
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun seekByRemote(forward: Boolean, repeatCount: Int) {
        val step = remoteSeekStepMs(repeatCount)
        val maxPos = durationMs.coerceAtLeast(cast.currentPositionMs())
        val target = (cast.currentPositionMs() + if (forward) step else -step).coerceIn(0L, maxPos.coerceAtLeast(0L))
        cast.seekTo(target)
        currentPosMs = target
        val stepSec = (step / 1000L).toInt() * if (forward) 1 else -1
        val previous = gestureHud as? GestureHudState.SeekDelta
        gestureHud = GestureHudState.SeekDelta(
            if (previous != null && (previous.deltaSeconds > 0) == forward) previous.deltaSeconds + stepSec else stepSec
        )
        gestureTick++
    }

    fun handleBackAction() {
        when {
            isLocked -> {
                showUnlockButton = true
            }
            showScheduleDialog -> showScheduleDialog = false
            showMoreMenu -> showMoreMenu = false
            showBackupDialog -> showBackupDialog = false
            showTracksDialog -> showTracksDialog = false
            showAudioSyncDialog -> showAudioSyncDialog = false
            showSleepTimerDialog -> showSleepTimerDialog = false
            showBreakDialog -> showBreakDialog = false
            showMatchStatsDrawer -> showMatchStatsDrawer = false
            showChannelDrawer -> showChannelDrawer = false
            isAudioOnlyMode -> isAudioOnlyMode = false
            showControls && isTv -> showControls = false
            else -> {
                BackgroundAudioService.stop(context)
                val pos = cast.currentPositionMs()
                val dur = currentDurationMs()
                onSaveProgress(request, pos, dur)
                onClose()
            }
        }
    }

    BackHandler(onBack = ::handleBackAction)
    BackHandler(enabled = showOffer) { if (showRecapOffer) onDismissRecapOffer() else onDismissHalfTimeOffer() }

    val okPress = remember { DpadPressState() }
    // The goal banner that was up when OK went down (null = the press is for the player).
    val okPressGoal = remember { arrayOfNulls<LiveGoalAlert>(1) }

    fun showControlsActive() {
        hudFocusTarget = HudFocusTarget.PLAY_PAUSE
        hudInteractive = true
        showControls = true
    }

    fun recallPreviousChannel() {
        if (previousChannel != null && previousChannel.streamId != request.itemKey) {
            onSwitchPreviousChannel()
        } else {
            playerNotice = "אין עדיין ערוץ קודם לחזור אליו"
        }
    }

    fun onOkShortPress() {
        val goal = okPressGoal[0]
        if (goal != null) {
            onDismissGoalAlert()
            onWatchGoal(goal)
        } else {
            showControlsActive()
        }
    }

    val resizeMode = when (aspectRatioMode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key.isOkKey()) {
                    val startedHere = okPress.isDown
                    if (isLocked || isDrawerOpen) okPress.reset()
                    else okPress.handle(keyEvent, ::onOkShortPress, ::recallPreviousChannel)
                    return@onPreviewKeyEvent startedHere
                }
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (isLocked) {
                    showUnlockButton = true
                    return@onPreviewKeyEvent true
                }
                interactionCounter++
                // A menu is open inside the player: every key is the menu's (no channel digits,
                // CH+/- or media keys acting on the video behind it).
                if (isMenuOpen) return@onPreviewKeyEvent false
                val typedDigit: String? = when (keyEvent.key) {
                    Key.Zero, Key.NumPad0 -> "0"
                    Key.One, Key.NumPad1 -> "1"
                    Key.Two, Key.NumPad2 -> "2"
                    Key.Three, Key.NumPad3 -> "3"
                    Key.Four, Key.NumPad4 -> "4"
                    Key.Five, Key.NumPad5 -> "5"
                    Key.Six, Key.NumPad6 -> "6"
                    Key.Seven, Key.NumPad7 -> "7"
                    Key.Eight, Key.NumPad8 -> "8"
                    Key.Nine, Key.NumPad9 -> "9"
                    else -> null
                }
                if (typedDigit != null && isTrueLive) {
                    if (channelDigitBuffer.length < 4) {
                        channelDigitBuffer += typedDigit
                    }
                    return@onPreviewKeyEvent true
                }
                val keyState = PlayerKeyState(
                    isTrueLive = isTrueLive,
                    controlsVisible = hudHoldsFocus,
                    drawerOpen = isDrawerOpen,
                    hasPendingDigits = channelDigitBuffer.isNotEmpty(),
                    isRtl = isRtl
                )
                if (keyEvent.key.isOkKey()) {
                    val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                    if (repeatCount == 0) {
                        okPress.reset()
                        okPressGoal[0] = null
                    }
                    val goalBanner = goalBannerTakesOk && isGoalBannerAlone
                    when (resolveOkKey(repeatCount, keyState, errorText != null, showNextEpisodeCard, goalBanner, offerTakesOk)) {
                        // A playback error is on screen and the controls are not: OK retries.
                        OkRoute.RETRY -> {
                            retryPlayback()
                            return@onPreviewKeyEvent true
                        }
                        // The "next episode" card is up and the controls are not: OK plays it now.
                        OkRoute.PLAY_NEXT_EPISODE -> {
                            onPlayNextEpisode()
                            return@onPreviewKeyEvent true
                        }
                        // An offer is up: OK accepts it, also when held.
                        OkRoute.ACCEPT_OFFER -> {
                            if (showRecapOffer) onAcceptRecapOffer() else onAcceptHalfTimeOffer()
                            return@onPreviewKeyEvent true
                        }
                        OkRoute.WATCH_GOAL -> {
                            okPressGoal[0] = activeGoalAlert
                            okPress.handle(keyEvent, ::onOkShortPress, null)
                            return@onPreviewKeyEvent true
                        }
                        OkRoute.PRESS_OR_HOLD, OkRoute.HELD -> {
                            // Holding OK is "previous channel" only on live TV.
                            okPress.handle(keyEvent, ::onOkShortPress, if (isTrueLive) ::recallPreviousChannel else null)
                            return@onPreviewKeyEvent true
                        }
                        OkRoute.KEY_MAP -> Unit
                    }
                }
                val action = resolvePlayerKey(keyEvent.key, keyState)
                when (action) {
                    PlayerRemoteAction.PASS -> false
                    PlayerRemoteAction.ZAP_NEXT -> {
                        onZapChannel(1)
                        true
                    }
                    PlayerRemoteAction.ZAP_PREVIOUS -> {
                        onZapChannel(-1)
                        true
                    }
                    PlayerRemoteAction.OPEN_CHANNEL_DRAWER -> {
                        if (allLiveChannels.isNotEmpty()) showChannelDrawer = true else showControls = true
                        true
                    }
                    PlayerRemoteAction.SHOW_CONTROLS -> {
                        showControlsActive()
                        true
                    }
                    PlayerRemoteAction.SEEK_BACK, PlayerRemoteAction.SEEK_FORWARD -> {
                        val forward = action == PlayerRemoteAction.SEEK_FORWARD
                        seekByRemote(forward, keyEvent.nativeKeyEvent.repeatCount)
                        true
                    }
                    PlayerRemoteAction.TOGGLE_PLAY -> {
                        exoPlayer.togglePlay(hasError = errorText != null)
                        showControls = true
                        true
                    }
                    PlayerRemoteAction.PLAY -> {
                        exoPlayer.play()
                        showControls = true
                        true
                    }
                    PlayerRemoteAction.PAUSE -> {
                        exoPlayer.pause()
                        showControls = true
                        true
                    }
                    PlayerRemoteAction.CONFIRM_DIGITS -> {
                        val target = matchedDigitChannel
                        channelDigitBuffer = ""
                        if (target != null && target.streamId != request.itemKey) {
                            onSelectChannel(target, allLiveChannels)
                        }
                        true
                    }
                }
            }
            // Touch Gestures: tap to toggle HUD, double-tap left/right to seek ±10s, vertical drag left/right for brightness/volume
            .pointerInput(isLocked, isSeekable, showChannelDrawer, isTv) {
                detectTapGestures(
                    onTap = {
                        if (isLocked) {
                            showUnlockButton = !showUnlockButton
                        } else if (showChannelDrawer) {
                            showChannelDrawer = false
                        } else {
                            showControls = !showControls
                            interactionCounter++
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked || isTv || showChannelDrawer || !isSeekable) return@detectTapGestures
                        val isLeftSide = offset.x < (size.width / 2f)
                        val deltaMs = if (isLeftSide) -10_000L else 10_000L
                        val maxPos = durationMs.coerceAtLeast(cast.currentPositionMs())
                        val target = (cast.currentPositionMs() + deltaMs).coerceIn(0L, maxPos)
                        cast.seekTo(target)
                        currentPosMs = target
                        gestureHud = GestureHudState.SeekDelta(if (isLeftSide) -10 else 10)
                        gestureTick++
                    }
                )
            }
            .pointerInput(isLocked, showChannelDrawer, isTv) {
                if (isTv) return@pointerInput
                var draggingBrightness = false
                var currentBrightness = 0.5f
                var currentVolumeFrac = 0.5f

                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        if (isLocked || showChannelDrawer) return@detectVerticalDragGestures
                        draggingBrightness = startOffset.x < (size.width / 2f)
                        if (draggingBrightness) {
                            val winBright = activity?.window?.attributes?.screenBrightness ?: -1f
                            currentBrightness = if (winBright in 0f..1f) {
                                winBright
                            } else {
                                runCatching {
                                    Settings.System.getInt(
                                        context.contentResolver,
                                        Settings.System.SCREEN_BRIGHTNESS
                                    ) / 255f
                                }.getOrDefault(0.5f)
                            }
                        } else if (audioManager != null) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            currentVolumeFrac = curVol.toFloat() / maxVol.toFloat()
                        }
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (isLocked || showChannelDrawer) return@detectVerticalDragGestures
                        val sensitivity = (size.height * 0.65f).coerceAtLeast(240f)
                        val delta = -dragAmount / sensitivity
                        if (draggingBrightness) {
                            currentBrightness = (currentBrightness + delta).coerceIn(0.03f, 1f)
                            activity?.window?.let { win ->
                                win.attributes = win.attributes.apply {
                                    screenBrightness = currentBrightness
                                }
                            }
                            gestureHud = GestureHudState.Brightness(currentBrightness)
                            gestureTick++
                        } else if (audioManager != null) {
                            currentVolumeFrac = (currentVolumeFrac + delta).coerceIn(0f, 1f)
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val targetVol = (currentVolumeFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            gestureHud = GestureHudState.Volume(currentVolumeFrac)
                            gestureTick++
                        }
                    }
                )
            }
    ) {
        val isPortraitLayout = maxHeight > maxWidth
        val isWidePlayerBar = maxWidth >= 600.dp

        fun toggleOrientation() {
            val next = !isForcedLandscape
            isForcedLandscape = next
            activity?.requestedOrientation = if (next) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        fun applySubtitleStyle(playerView: PlayerView, style: SubtitleStylePrefs) {
            playerView.subtitleView?.apply {
                setApplyEmbeddedStyles(false)
                setApplyEmbeddedFontSizes(false)
                setStyle(
                    CaptionStyleCompat(
                        style.color.argb,
                        if (style.darkBackground) android.graphics.Color.argb(180, 0, 0, 0)
                        else android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                        android.graphics.Color.BLACK,
                        null
                    )
                )
                setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, style.size.spSize)
            }
        }

        fun openInExternalPlayer() {
            skipLivePause[0] = exoPlayer.playWhenReady
            exoPlayer.pause()
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(request.streamUrl), "video/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "בחר נגן חיצוני (VLC / MX)"))
            }
        }

        // Media3 Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                    applySubtitleStyle(this, subtitleStyle)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.resizeMode = resizeMode
                applySubtitleStyle(playerView, subtitleStyle)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator (with the controls up, the play/pause button shows it instead)
        if (isBuffering && errorText == null && !isReconnecting && !isHudVisible) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(54.dp)
                    .align(Alignment.Center)
            )
        }

        // Subtle Auto-Reconnect Glass Pill
        AnimatedVisibility(
            visible = isReconnecting && errorText == null && !isInPipMode,
            enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 24.dp)
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = CinemaGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "השידור נקטע. מתחבר מחדש (ניסיון $reconnectAttempts)...",
                        style = MaterialTheme.typography.labelLarge,
                        color = PlatinumText
                    )
                }
            }
        }

        // Zapping: the channel being zapped to shows at once; it starts when the presses stop.
        if (zapPreview != null && !isInPipMode) {
            // One lookup in this channel's own programmes; nothing is fetched per press.
            val zapNowNext by remember(zapPreview, findNowNext) {
                derivedStateOf { findNowNext.forChannel(zapPreview) }
            }
            ZapBanner(
                channel = zapPreview,
                nowNext = zapNowNext,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    // Above the controls, which can still be on from the channel before.
                    .zIndex(1f)
                    .safeDrawingPadding()
                    .padding(24.dp)
            )
        }

        // Short messages (automatic switch to a backup source, no previous channel): a few seconds.
        LaunchedEffect(playerNotice) {
            if (playerNotice != null) {
                delay(5_000L)
                playerNotice = null
            }
        }
        PlayerNotice(
            text = playerNotice,
            visible = playerNotice != null && !isInPipMode,
            borderColor = CinemaGold.copy(alpha = 0.65f)
        )

        // A new programme started on this channel: a quiet line for 4 seconds, only over a clean picture.
        val isPictureClean = !showControls && !isDrawerOpen && !showCastPicker && !isAudioOnlyMode && !isInPipMode &&
            zapPreview == null && errorText == null && !isReconnecting && playerNotice == null &&
            !breakReturning && !showOffer && (activeGoalAlert == null || antiSpoilerMode)
        val programmeStarts = remember { ProgrammeStartTracker() }
        var startedProgramme by remember(request.itemKey) { mutableStateOf<String?>(null) }
        LaunchedEffect(request.itemKey, nowNext.current) {
            val started = programmeStarts.onGuide(
                "${request.playlistId}|${request.itemKey}",
                nowNext.current.takeIf { isTrueLive },
                System.currentTimeMillis()
            ) ?: return@LaunchedEffect
            if (isPictureClean) startedProgramme = started
        }
        LaunchedEffect(startedProgramme) {
            if (startedProgramme != null) {
                delay(4_000L)
                startedProgramme = null
            }
        }
        PlayerNotice(
            text = startedProgramme?.let { "התחיל: ${Bidi.isolate(it)}" },
            visible = startedProgramme != null && isPictureClean,
            borderColor = ObsidianGlassBorder
        )

        // Audio-Only Background Listening Overlay (Phone)
        if (isAudioOnlyMode && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(ObsidianCanvas, ObsidianSurface, ObsidianCanvas)
                        )
                    )
                    .safeDrawingPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(ObsidianSurfaceElevated.copy(alpha = 0.92f))
                        .border(1.dp, ElectricSapphire.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(ElectricSapphire.copy(alpha = 0.16f))
                            .border(2.dp, ElectricSapphire.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (request.posterUrl.isNotBlank()) {
                            AsyncImage(
                                model = request.posterUrl,
                                contentDescription = request.title,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = "מצב האזנה ברקע",
                                tint = ElectricSapphire,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Text(
                        text = "מצב האזנה ברקע (מסך כבוי)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricSapphireBright
                    )
                    Text(
                        text = request.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PlatinumText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val curSubtitle = nowNext.current?.title ?: request.subtitle
                    if (curSubtitle.isNotBlank()) {
                        Text(
                            text = curSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "אפשר לכבות את המסך או לצאת מהאפליקציה — השמע ימשיך לנגן ברקע.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMutedText
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTrueLive) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = "ערוץ קודם",
                                size = 50.dp,
                                onClick = { onZapChannel(-1) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .luminaInteractive(
                                    shape = CircleShape,
                                    onClick = { exoPlayer.togglePlay(hasError = errorText != null) }
                                )
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showsPause) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (showsPause) "השהה" else "נגן",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        if (isTrueLive) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "ערוץ הבא",
                                size = 50.dp,
                                onClick = { onZapChannel(1) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { isAudioOnlyMode = false },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricSapphire,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_restore_video_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("חזור לווידאו")
                        }
                        Button(
                            onClick = {
                                isAudioOnlyMode = false
                                BackgroundAudioService.stop(context)
                                onClose()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ObsidianSurface,
                                contentColor = PlatinumText
                            )
                        ) {
                            Text("סגור")
                        }
                    }
                }
            }
        }

        // TV Numeric Channel Keypad OSD (e.g. "12" + channel name preview)
        AnimatedVisibility(
            visible = channelDigitBuffer.isNotEmpty() && isTrueLive && !isInPipMode,
            enter = EnterTransition.None,
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 24.dp, end = 24.dp)
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, ElectricSapphire)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = channelDigitBuffer,
                        style = MaterialTheme.typography.displaySmall,
                        color = CinemaGold
                    )
                    Text(
                        text = matchedDigitChannel?.name ?: "מחפש ערוץ...",
                        style = MaterialTheme.typography.labelMedium,
                        color = PlatinumText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Smart Live Goal Alert Banner (only for OTHER parallel matches; active match is auto-silenced!)
        AnimatedVisibility(
            visible = isGoalBannerVisible,
            enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
        ) {
            activeGoalAlert?.let { alert ->
                Surface(
                    color = ObsidianSurface.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, PitchGreen),
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .testTag("player_live_goal_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsSoccer,
                                contentDescription = "שער",
                                tint = PitchGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "שער! ${Bidi.isolate(alert.scoringTeam)} (${alert.scoreText})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CinemaGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Bidi.pair(alert.fixture.homeNameHe, alert.fixture.awayNameHe)} • ${alert.fixture.leagueNameHe}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PlatinumText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // 48dp tap area around the small 30dp circle.
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .luminaInteractive(shape = CircleShape, onClick = onDismissGoalAlert),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "סגור", tint = SlateMutedText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = PitchGreen.copy(alpha = 0.24f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .testTag("goal_banner_switch_button")
                                    .luminaInteractive(
                                        shape = RoundedCornerShape(10.dp),
                                        unfocusedBorderColor = PitchGreen.copy(alpha = 0.6f),
                                        onClick = {
                                            onDismissGoalAlert()
                                            onWatchGoal(alert)
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "עבור למשחק",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PlatinumText
                                    )
                                    // TV: the remote's OK does this while nothing else is on screen.
                                    if (isGoalBannerAlone) {
                                        Text(
                                            text = "OK",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianCanvas,
                                            modifier = Modifier
                                                .testTag("goal_banner_ok_hint")
                                                .graphicsLayer { alpha = if (goalBannerTakesOk) 1f else 0.4f }
                                                .background(PlatinumText, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = ElectricSapphire.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .testTag("goal_banner_multiview_button")
                                    .luminaInteractive(
                                        shape = RoundedCornerShape(10.dp),
                                        unfocusedBorderColor = ElectricSapphire.copy(alpha = 0.6f),
                                        onClick = {
                                            onDismissGoalAlert()
                                            onAddParallelToMultiView(alert.fixture, cast.isActive)
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Splitscreen, contentDescription = null, tint = ElectricSapphire, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "מסך מפוצל",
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

        // "הפסקה": where the viewer returns and when. With the controls up the pill there says it.
        val chipVisible = breakActive && !breakReturning && !isHudVisible && !isDrawerOpen && !isLocked &&
            !isInPipMode && !isAudioOnlyMode && channelDigitBuffer.isEmpty() &&
            // On a phone the top banners take the whole width.
            (isTv || (!showOffer && !isReconnecting && playerNotice == null &&
                activeGoalAlert == null && zapPreview == null))
        AnimatedVisibility(
            visible = chipVisible,
            enter = fadeIn(tween(200, easing = EaseOutStrong)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = if (isTv) 24.dp else 12.dp, end = if (isTv) 36.dp else 12.dp)
        ) { BreakChip(breakUi) }

        val lastRecapOffer = remember { mutableStateOf<RecapOffer?>(null) }
        if (recapOffer != null) lastRecapOffer.value = recapOffer
        AnimatedVisibility(
            visible = showRecapOffer,
            enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 24.dp, start = 16.dp, end = 16.dp)
        ) {
            lastRecapOffer.value?.let { RecapOfferCard(it, onAcceptRecapOffer, onDismissRecapOffer) }
        }

        // Kept while it fades out, after the offer itself is already gone.
        val lastOffer = remember { mutableStateOf<HalfTimeOffer?>(null) }
        if (halfTimeOffer != null) lastOffer.value = halfTimeOffer
        AnimatedVisibility(
            visible = showHalfTimeOffer,
            enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 24.dp, start = 16.dp, end = 16.dp)
        ) {
            lastOffer.value?.let { HalfTimeOfferCard(it, onAcceptHalfTimeOffer, onDismissHalfTimeOffer) }
        }

        // Gesture Feedback HUD (Brightness / Volume / Double-Tap ±10s)
        if (!isInPipMode) {
            GestureHudOverlay(
                state = gestureHud,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Stream Error Overlay with Retry & External Player Fallback
        if (errorText != null && !isInPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 440.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianSurface.copy(alpha = 0.94f))
                    .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "לא מצליח לנגן את ${Bidi.isolate(request.title.ifBlank { "השידור" })}",
                    style = MaterialTheme.typography.titleLarge,
                    color = PlatinumText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMutedText,
                    textAlign = TextAlign.Center
                )
                if (isTv) {
                    Text(
                        text = "לחיצה על OK = נסה שוב  ·  למעלה / למטה = ערוץ אחר",
                        style = MaterialTheme.typography.labelMedium,
                        color = CinemaGold,
                        textAlign = TextAlign.Center
                    )
                }
                if (errorCodeText.isNotBlank()) {
                    // Left-to-right island so the English code doesn't scramble the Hebrew line.
                    Text(
                        text = "\u2066$errorCodeText\u2069",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMutedText.copy(alpha = 0.7f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = ::retryPlayback,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("נסה שוב")
                    }
                    Button(
                        onClick = { openInExternalPlayer() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ObsidianSurfaceElevated,
                            contentColor = PlatinumText
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("נגן חיצוני")
                    }
                }
            }
        }

        // Screen Lock Floating Unlock Pill
        AnimatedVisibility(
            visible = isLocked && showUnlockButton && !isInPipMode,
            enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 20.dp)
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .testTag("player_unlock_button")
                    .luminaInteractive(
                        shape = RoundedCornerShape(50),
                        onClick = {
                            isLocked = false
                            showUnlockButton = false
                            showControls = true
                            interactionCounter++
                        }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "שחרר נעילת מסך",
                        tint = CinemaGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "המסך נעול • הקש לשחרור",
                        style = MaterialTheme.typography.labelLarge,
                        color = PlatinumText
                    )
                }
            }
        }

        // Auto-Hiding Cinema Glass HUD (completely hidden in PiP or Audio-Only Mode)
        AnimatedVisibility(
            visible = isHudVisible,
            enter = fadeIn(tween(140, easing = EaseOutStrong)),
            exit = fadeOut(tween(220, easing = EaseOutStrong)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to ObsidianCanvas.copy(alpha = 0.92f),
                            0.36f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1.0f to ObsidianCanvas.copy(alpha = 0.94f)
                        )
                    )
                    .safeDrawingPadding()
                    .padding(horizontal = if (isTv) 36.dp else 12.dp, vertical = 12.dp)
            ) {
                // CLEAN PORTRAIT-SAFE TOP BAR (Max 4-5 concise icons + More Menu sheet!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        // The zap banner takes this place while zapping (keeps the buttons' focus).
                        .graphicsLayer { alpha = if (zapPreview != null) 0f else 1f },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlayerHudIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "חזרה",
                            onClick = {
                                val pos = cast.currentPositionMs()
                                val dur = currentDurationMs()
                                onSaveProgress(request, pos, dur)
                                onClose()
                            },
                            testTag = "player_back_button"
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isTrueLive) LiveBadge()
                                Text(
                                    text = request.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PlatinumText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (request.subtitle.isNotBlank()) {
                                Text(
                                    text = request.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 1. Live Match Stats & Lineups Drawer Trigger (⚽)
                        if (isTrueLive) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SportsSoccer,
                                contentDescription = "סטטיסטיקה והרכבים בזמן אמת",
                                tint = Color(0xFF10B981),
                                onClick = {
                                    interactionCounter++
                                    hudFocusTarget = HudFocusTarget.MATCH_STATS
                                    hudInteractive = true
                                    showMatchStatsDrawer = true
                                },
                                testTag = "player_match_stats_button",
                                focusRequester = matchStatsButtonFocusRequester
                            )
                        }

                        // 2. Quick Backup Stream Failover Switcher (when alternates exist)
                        if (isTrueLive && backupChannels.isNotEmpty()) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SwapHoriz,
                                contentDescription = "החלף מקור / גיבוי",
                                tint = CinemaGold,
                                onClick = {
                                    interactionCounter++
                                    hudFocusTarget = HudFocusTarget.BACKUP
                                    hudInteractive = true
                                    showBackupDialog = true
                                },
                                testTag = "player_backup_stream_button",
                                focusRequester = backupButtonFocusRequester
                            )
                        }

                        // 3. On wide landscape/TV, keep Favorite & Rotate right on top bar
                        if (isWidePlayerBar && !request.isCatchup) {
                            PlayerHudIconButton(
                                icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "מועדפים",
                                tint = if (isFavorite) CinemaGold else PlatinumText,
                                onClick = {
                                    interactionCounter++
                                    onToggleFavorite()
                                },
                                testTag = "player_favorite_button"
                            )
                        }

                        if (!isTv && isWidePlayerBar) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.ScreenRotation,
                                contentDescription = "סובב מסך",
                                tint = if (isForcedLandscape) MaterialTheme.colorScheme.primary else PlatinumText,
                                onClick = {
                                    interactionCounter++
                                    toggleOrientation()
                                },
                                testTag = "player_rotate_button"
                            )
                        }

                        // 4. Quick Zap Channels Drawer (on Live)
                        if (isTrueLive && allLiveChannels.isNotEmpty()) {
                            PlayerHudIconButton(
                                icon = Icons.AutoMirrored.Filled.List,
                                contentDescription = "מגירת ערוצים מהירה",
                                onClick = {
                                    interactionCounter++
                                    hudFocusTarget = HudFocusTarget.CHANNEL_DRAWER
                                    hudInteractive = true
                                    showChannelDrawer = true
                                },
                                testTag = "player_quick_zap_button",
                                focusRequester = channelDrawerButtonFocusRequester
                            )
                        }

                        // 5. Sleek More Options Menu (holds Rotate, Favorite, Tracks, Aspect, Catch-Up, Multi-View, Sleep, Lock, PiP, External)
                        PlayerHudIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = "עוד אפשרויות נגן",
                            onClick = {
                                interactionCounter++
                                hudFocusTarget = HudFocusTarget.MORE
                                hudInteractive = true
                                showMoreMenu = true
                            },
                            testTag = "player_more_options_button",
                            focusRequester = moreButtonFocusRequester
                        )
                    }

                    // Stream Quality & Sleep Timer Badges
                    StreamQualityBadgeRow(
                        quality = streamQuality,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        isCatchup = request.isCatchup
                    )
                }

                // CENTER PLAYBACK CONTROLS (Always LTR so Previous/Rewind is left and Next/Forward is right)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            // They stay while one of them does the zapping (touch, or focus on TV).
                            .graphicsLayer { alpha = if (zapPreview != null && !hudHoldsFocus) 0f else 1f },
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTrueLive) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = "ערוץ קודם",
                                size = 56.dp,
                                testTag = "player_prev_channel_button",
                                onClick = {
                                    interactionCounter++
                                    onZapChannel(-1)
                                }
                            )
                        } else {
                            PlayerHudIconButton(
                                icon = Icons.Filled.Replay10,
                                contentDescription = "אחורה 10 שניות",
                                size = 56.dp,
                                onClick = {
                                    interactionCounter++
                                    cast.seekTo((cast.currentPositionMs() - 10_000L).coerceAtLeast(0L))
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .testTag("player_play_pause_button")
                                .size(68.dp)
                                .focusRequester(playPauseFocusRequester)
                                // Down, OK: leaving for the ads takes two presses.
                                .focusProperties { if (isTrueLive) down = breakPillFocusRequester }
                                .luminaInteractive(
                                    shape = CircleShape,
                                    tvScale = 1.12f,
                                    unfocusedBorderColor = PlatinumText.copy(alpha = 0.45f),
                                    onClick = {
                                        interactionCounter++
                                        exoPlayer.togglePlay(hasError = errorText != null)
                                    }
                                )
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (playRequested && errorText == null && (isBuffering || isReconnecting)) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .semantics { contentDescription = "טוען" }
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "השהה" else "נגן",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        if (isTrueLive) {
                            PlayerHudIconButton(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "ערוץ הבא",
                                size = 56.dp,
                                testTag = "player_next_channel_button",
                                onClick = {
                                    interactionCounter++
                                    onZapChannel(1)
                                }
                            )
                        } else {
                            PlayerHudIconButton(
                                icon = Icons.Filled.Forward10,
                                contentDescription = "קדימה 10 שניות",
                                size = 56.dp,
                                onClick = {
                                    interactionCounter++
                                    val target = (cast.currentPositionMs() + 10_000L)
                                        .coerceAtMost(durationMs.coerceAtLeast(cast.currentPositionMs()))
                                    cast.seekTo(target)
                                }
                            )
                        }
                    }
                }

                // BOTTOM BAR: Live EPG Now/Next OR VOD/Catch-Up Timeline Slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        // Still about the channel being left: hidden while zapping.
                        .graphicsLayer { alpha = if (zapPreview != null) 0f else 1f },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (request.isCatchup && request.itemKey.startsWith("catchup_")) {
                        Surface(
                            color = ObsidianSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .testTag("player_return_to_live")
                                .luminaInteractive(
                                    shape = RoundedCornerShape(50),
                                    tvScale = 1.06f,
                                    unfocusedBorderColor = LiveCrimson.copy(alpha = 0.75f),
                                    onClick = {
                                        interactionCounter++
                                        onReturnToLive()
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(LiveCrimson))
                                Text(
                                    text = "חזרה לשידור החי",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PlatinumText
                                )
                            }
                        }
                    }
                    if (!isTrueLive && breakActive) {
                        BreakPill(breakUi, breakPillFocusRequester) {
                            interactionCounter++
                            hudFocusTarget = HudFocusTarget.BREAK
                            hudInteractive = true
                            showBreakDialog = true
                        }
                    }
                    if (isTrueLive) {
                        val curProg = nowNext.current
                        val nextProg = nowNext.next

                        // Instant 1-Tap Previous Channel Recall + 1-Tap "התחל מהתחלה" (Start Over) shortcut row
                        // Not while the break's own pill already leads to that channel.
                        val showPrevPill = previousChannel != null && previousChannel.streamId != request.itemKey &&
                            previousChannel.streamId != breakAwayFrom
                        val showStartOverPill = supportsCatchup && curProg != null
                        // Wraps on a narrow phone instead of cutting names.
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BreakPill(breakUi, breakPillFocusRequester) {
                                interactionCounter++
                                hudFocusTarget = HudFocusTarget.BREAK
                                hudInteractive = true
                                showBreakDialog = true
                            }
                            if (showPrevPill && previousChannel != null) {
                                Surface(
                                    color = ObsidianSurface.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .testTag("player_previous_channel_recall")
                                        .luminaInteractive(
                                            shape = RoundedCornerShape(50),
                                            tvScale = 1.06f,
                                            unfocusedBorderColor = CinemaGold.copy(alpha = 0.7f),
                                            onClick = {
                                                interactionCounter++
                                                onSwitchPreviousChannel()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = "חזרה לערוץ הקודם",
                                            tint = CinemaGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "חזור אל ${Bidi.isolate(previousChannel.name)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = PlatinumText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (showStartOverPill) {
                                Surface(
                                    color = ObsidianSurface.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .testTag("player_start_over_pill")
                                        .luminaInteractive(
                                            shape = RoundedCornerShape(50),
                                            tvScale = 1.06f,
                                            unfocusedBorderColor = ElectricSapphire.copy(alpha = 0.75f),
                                            onClick = {
                                                interactionCounter++
                                                onStartOverCurrentProgram()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Replay,
                                            contentDescription = "התחל מהתחלה",
                                            tint = ElectricSapphire,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "התחל מהתחלה",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = PlatinumText
                                        )
                                    }
                                }
                            }
                        }

                        // Tapping the Live EPG card opens the Full 24h Schedule right over the stream!
                        Surface(
                            color = ObsidianSurface.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_epg_schedule_card")
                                .focusRequester(scheduleCardFocusRequester)
                                .luminaInteractive(
                                    shape = RoundedCornerShape(14.dp),
                                    tvScale = 1.02f,
                                    unfocusedBorderColor = ObsidianGlassBorder,
                                    onClick = {
                                        interactionCounter++
                                        hudFocusTarget = HudFocusTarget.SCHEDULE
                                        hudInteractive = true
                                        showScheduleDialog = true
                                    }
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (curProg != null) {
                                            "משודר כעת: ${Bidi.isolate(curProg.title)}"
                                        } else {
                                            "שידור חי פעיל • ${aspectRatioMode.labelHe}"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (curProg != null) {
                                        Text(
                                            text = formatTimeRangeHm(curProg.startTimeMs, curProg.endTimeMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Surface(
                                        color = ElectricSapphire.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CalendarMonth,
                                                contentDescription = "לוח שידורים מלא",
                                                tint = ElectricSapphire,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "לוח מלא",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PlatinumText
                                            )
                                        }
                                    }
                                }
                                val curDescription = curProg?.description?.trim().orEmpty()
                                if (curDescription.isNotEmpty()) {
                                    Text(
                                        text = curDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PlatinumText.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("player_now_description")
                                    )
                                }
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
                                }
                                if (nextProg != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        Text(
                                            text = "הבא בתור (${Bidi.ltr(formatTimeHm(nextProg.startTimeMs))}): ${Bidi.isolate(nextProg.title)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canHintHoldOk && showHoldOkHint) {
                                            Text(
                                                text = "לחיצה ארוכה על OK: לערוץ הקודם",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMutedText,
                                                maxLines = 1,
                                                modifier = Modifier.testTag("player_hold_ok_hint")
                                            )
                                        }
                                    }
                                } else if (isTv) {
                                    Text(
                                        text = "שלט: למעלה ולמטה מחליפים ערוץ • שמאלה לרשימת הערוצים • לחיצה ארוכה על OK לערוץ הקודם • לחיצה על OK כאן ללוח שידורים מלא",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMutedText
                                    )
                                } else {
                                    Text(
                                        text = "הקש כאן ללוח שידורים מלא • החלק לבהירות/שמע",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMutedText
                                    )
                                }
                            }
                        }
                    } else {
                        // VOD / Catch-Up Scrub Bar + Playback Speed
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatDurationMs(currentPosMs)} / ${formatDurationMs(durationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PlatinumText
                            )
                            Surface(
                                color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.luminaInteractive(
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = {
                                        interactionCounter++
                                        val nextSpeed = when (playbackSpeed) {
                                            1f -> 1.25f
                                            1.25f -> 1.5f
                                            1.5f -> 2f
                                            else -> 1f
                                        }
                                        playbackSpeed = nextSpeed
                                        exoPlayer.playbackParameters = PlaybackParameters(nextSpeed)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Speed,
                                        contentDescription = "מהירות ניגון",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${playbackSpeed}x",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PlatinumText
                                    )
                                }
                            }
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Slider(
                                value = if (durationMs > 0L) {
                                    (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                } else 0f,
                                onValueChange = { frac ->
                                    interactionCounter++
                                    val target = (frac * durationMs).toLong()
                                    currentPosMs = target
                                    cast.seekTo(target)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = ObsidianSurfaceElevated
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // The slider's own keys move 1% per press and also take
                                    // up/down, so focus got stuck on it. Left/right seek like
                                    // the rest of the player; up/down just move the focus.
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type != KeyEventType.KeyDown) {
                                            return@onPreviewKeyEvent ev.key in SLIDER_REMOTE_KEYS
                                        }
                                        when (ev.key) {
                                            Key.DirectionLeft, Key.DirectionRight -> {
                                                interactionCounter++
                                                seekByRemote(ev.key == Key.DirectionRight, ev.nativeKeyEvent.repeatCount)
                                                true
                                            }
                                            Key.DirectionUp -> {
                                                focusManager.moveFocus(FocusDirection.Up)
                                                true
                                            }
                                            Key.DirectionDown -> {
                                                focusManager.moveFocus(FocusDirection.Down)
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }

        // NEXT-EPISODE AUTO-PLAY OVERLAY CARD
        val nextCardLift = animateDpAsState(if (showControls) 88.dp else 0.dp, tween(200, easing = EaseOutStrong), label = "nextCardLift")
        AnimatedVisibility(
            visible = showNextEpisodeCard && !isInPipMode,
            enter = fadeIn(tween(200, easing = EaseOutStrong)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(end = 20.dp, bottom = 24.dp)
                // Lift above the controls smoothly instead of snapping 88dp; read at placement only.
                .offset { IntOffset(0, -nextCardLift.value.roundToPx()) }
        ) {
            request.nextEpisode?.let { nextInfo ->
                NextEpisodeCountdownCard(
                    nextEpisode = nextInfo,
                    secondsRemaining = nextEpisodeCountdown,
                    onPlayNow = { onPlayNextEpisode() },
                    onDismiss = { nextEpisodeDismissed = true }
                )
            }
        }

        // SMART QUICK-ZAP CHANNEL DRAWER OVERLAY
        AnimatedVisibility(
            visible = showChannelDrawer && isTrueLive && !isLocked && !isInPipMode,
            enter = slideInHorizontally(tween(260, easing = EaseDrawer)) { if (isRtl) -it else it } + fadeIn(tween(160)),
            exit = slideOutHorizontally(tween(200, easing = EaseOutStrong)) { if (isRtl) -it else it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SmartQuickZapDrawer(
                activeChannelId = request.itemKey,
                contextChannels = contextChannels,
                allChannels = allLiveChannels,
                favoriteKeys = favoriteKeys,
                favoriteChannelOrder = favoriteChannelOrder,
                findNowNext = findNowNext,
                onSelectChannel = { channel, list ->
                    // A new channel was picked: come back to the video, not to the controls.
                    hudInteractive = false
                    hudFocusTarget = HudFocusTarget.PLAY_PAUSE
                    onSelectChannel(channel, list)
                },
                onClose = { showChannelDrawer = false },
                rememberedFilter = quickZapFilter,
                onRememberFilter = onChangeQuickZapFilter
            )
        }

        // LIVE MATCH STATS, EVENTS, LINEUPS & PARALLEL MATCHES DRAWER
        AnimatedVisibility(
            visible = showMatchStatsDrawer && isTrueLive && !isLocked && !isInPipMode,
            enter = if (isPortraitLayout) slideInVertically(tween(260, easing = EaseDrawer)) { it } + fadeIn(tween(160)) else slideInHorizontally(tween(260, easing = EaseDrawer)) { if (isRtl) -it else it } + fadeIn(tween(160)),
            exit = if (isPortraitLayout) slideOutVertically(tween(200, easing = EaseOutStrong)) { it } + fadeOut(tween(160)) else slideOutHorizontally(tween(200, easing = EaseOutStrong)) { if (isRtl) -it else it } + fadeOut(tween(160)),
            modifier = Modifier.align(if (isPortraitLayout) Alignment.BottomCenter else Alignment.CenterEnd)
        ) {
            PlayerMatchStatsDrawer(
                isPortrait = isPortraitLayout,
                liveFixtures = liveFixtures,
                suggestedFixtureIds = suggestedFixtureIds,
                activeFixture = activeMatchFixture,
                details = activeMatchDetails,
                loading = activeMatchDetailsLoading,
                antiSpoilerMode = antiSpoilerMode,
                onToggleAntiSpoilerMode = onToggleAntiSpoilerMode,
                onSelectFixture = onSelectMatchForStats,
                onRefresh = onRefreshMatchStats,
                onSwitchToParallelFixture = { fx ->
                    hudInteractive = false
                    showMatchStatsDrawer = false
                    onOpenParallelFixture(fx)
                },
                onAddParallelToMultiView = { fx ->
                    showMatchStatsDrawer = false
                    onAddParallelToMultiView(fx, cast.isActive)
                },
                onClose = { showMatchStatsDrawer = false },
                watchTarget = shownFixtureWatchTarget,
                onWatchShownFixture = {
                    hudInteractive = false
                    showMatchStatsDrawer = false
                    onWatchShownFixture()
                }
            )
        }

        // IN-PLAYER FULL 24H CHANNEL SCHEDULE OVERLAY (playback keeps running seamlessly!)
        if (showScheduleDialog && isTrueLive && !isInPipMode) {
            val activeChannel = remember(allLiveChannels, hiddenChannels, request.itemKey) {
                allLiveChannels.firstOrNull { it.streamId == request.itemKey }
                    ?: hiddenChannels.firstOrNull { it.streamId == request.itemKey }
            }
            if (activeChannel == null) {
                // Nothing to show for this stream: don't leave an invisible menu holding the remote.
                LaunchedEffect(Unit) { showScheduleDialog = false }
            } else {
                ChannelScheduleDialog(
                    channel = activeChannel,
                    programs = channelSchedulePrograms,
                    scheduledReminderKeys = scheduledReminderKeys,
                    onPlayLive = { showScheduleDialog = false },
                    onPlayCatchup = { prog ->
                        showScheduleDialog = false
                        onPlayCatchupProgram(prog)
                    },
                    onToggleReminder = onToggleProgramReminder,
                    onDismiss = { showScheduleDialog = false },
                    recordingKeys = recordingKeys,
                    onToggleRecording = onToggleRecording,
                    inline = true
                )
            }
        }

        if (showCastPicker) {
            run {
                CastPickerDialog(
                    media = com.example.data.cast.CastMedia(
                        url = request.streamUrl,
                        title = request.title,
                        subtitle = request.subtitle,
                        posterUrl = request.posterUrl,
                        isLive = isTrueLive,
                        positionMs = cast.currentPositionMs()
                    ),
                    onCastStarted = {
                        stopForCast()
                        // Watching goes on at the TV: nothing may start playing here by itself.
                        onCancelBreak()
                    },
                    onDismiss = { showCastPicker = false }
                )
            }
        }

        // PLAYER MORE OPTIONS SHEET (Portrait-safe clean menu)
        if (showMoreMenu) {
            PlayerMoreOptionsDialog(
                isTrueLive = isTrueLive,
                isCatchup = request.isCatchup,
                isTv = isTv,
                isFavorite = isFavorite,
                isForcedLandscape = isForcedLandscape,
                aspectRatioMode = aspectRatioMode,
                supportsCatchup = supportsCatchup,
                canStartOver = nowNext.current != null,
                canMultiView = allLiveChannels.size >= 2,
                canPiP = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null && !isTv && !isAudioOnlyMode,
                isAudioOnlyMode = isAudioOnlyMode,
                audioDelayMs = audioDelayMs,
                backupCount = backupChannels.size,
                sleepTimerRemainingSec = sleepTimerRemainingSec,
                antiSpoilerMode = antiSpoilerMode,
                onToggleAntiSpoilerMode = onToggleAntiSpoilerMode,
                onToggleFavorite = onToggleFavorite,
                onToggleOrientation = ::toggleOrientation,
                onOpenTracks = { showTracksDialog = true },
                onOpenAudioSync = { showAudioSyncDialog = true },
                onToggleAudioOnlyMode = { isAudioOnlyMode = !isAudioOnlyMode },
                onCycleAspectRatio = { onChangeAspectRatio(aspectRatioMode.next()) },
                onStartOver = onStartOverCurrentProgram,
                onSendToTv = { onSendToTv(cast.currentPositionMs(), cast.isActive) },
                onCast = if (castAvailable) ({
                    if (com.example.data.cast.CastLinks.isCastable(request.streamUrl)) showCastPicker = true
                    else android.widget.Toast.makeText(
                        context, "את השידור הזה אי אפשר להעביר ל־Chromecast.", android.widget.Toast.LENGTH_SHORT
                    ).show()
                }) else null,
                onOpenCatchup = onOpenCatchupArchive,
                onOpenMultiView = {
                    // The split screen closes this player: the Chromecast must not hold the connection.
                    onOpenMultiView()
                    cast.stopWithPlayer()
                },
                onOpenBackupStreams = { showBackupDialog = true },
                onOpenSleepTimer = { showSleepTimerDialog = true },
                onLockScreen = {
                    isLocked = true
                    showControls = false
                    showUnlockButton = true
                },
                onEnterPiP = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                        runCatching {
                            activity.enterPictureInPictureMode(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                            )
                        }
                    }
                },
                onOpenExternalPlayer = ::openInExternalPlayer,
                onDismiss = { showMoreMenu = false }
            )
        }

        // BACKUP STREAM SWITCHER DIALOG
        if (showBackupDialog && backupChannels.isNotEmpty()) {
            PlayerBackupStreamDialog(
                currentChannelTitle = request.title,
                backupChannels = backupChannels,
                onSelectBackup = { ch ->
                    // A new source was picked: back to the video, not to the controls.
                    hudInteractive = false
                    hudFocusTarget = HudFocusTarget.PLAY_PAUSE
                    onSwitchBackupChannel(ch)
                },
                onDismiss = { showBackupDialog = false },
                currentQualityLabel = streamQuality.toMeasured().takeIf { it.isKnown }?.fullLabel
            )
        }

        // "חזור לכאן בעוד…"
        if (showBreakDialog) {
            // Back to the video, free to change channels at once.
            fun closeToVideo() {
                showBreakDialog = false
                hudInteractive = false
                hudFocusTarget = HudFocusTarget.PLAY_PAUSE
                showControls = false
            }
            BreakChooserDialog(
                state = breakUi,
                channelName = request.title,
                onChoose = { closeToVideo(); onStartBreak(it) },
                onReturnNow = { closeToVideo(); onReturnFromBreak() },
                onCancelBreak = { closeToVideo(); onCancelBreak() },
                onDismiss = { showBreakDialog = false }
            )
        }

        // SLEEP TIMER DIALOG
        if (showSleepTimerDialog) {
            SleepTimerDialog(
                remainingSeconds = sleepTimerRemainingSec,
                onSelectMinutes = { mins ->
                    sleepProgrammeStopAtMs = null
                    sleepTimerRemainingSec = mins?.let { it * 60 }
                },
                programmeStopAtMs = if (isTrueLive) {
                    remember(nowNext.current) { SleepAtProgrammeEnd.stopAtMs(nowNext.current, System.currentTimeMillis()) }
                } else null,
                chosenStopAtMs = sleepProgrammeStopAtMs,
                onSelectProgrammeEnd = { stopAt ->
                    sleepProgrammeStopAtMs = stopAt
                    sleepTimerRemainingSec = SleepAtProgrammeEnd.secondsUntil(stopAt, System.currentTimeMillis())
                },
                onDismiss = { showSleepTimerDialog = false }
            )
        }

        // AUDIO SYNC OFFSET DIALOG
        if (showAudioSyncDialog) {
            AudioSyncDialog(
                audioDelayMs = audioDelayMs,
                onChangeAudioDelayMs = { delay ->
                    audioDelayMs = delay
                    audioDelayKey?.let { AudioDelayMemory.record(context, it, delay) }
                },
                onDismiss = { showAudioSyncDialog = false }
            )
        }

        // AUDIO & SUBTITLE TRACKS DIALOG
        if (showTracksDialog) {
            TracksSelectionDialog(
                player = exoPlayer,
                onDismiss = { showTracksDialog = false }
            )
        }
    }
}

private val NO_BREAK: State<BreakUi?> = mutableStateOf(null)

/** A short message at the top of the picture. Keeps its text while fading out. */
@Composable
private fun BoxScope.PlayerNotice(text: String?, visible: Boolean, borderColor: Color) {
    var shownText by remember { mutableStateOf("") }
    if (text != null) shownText = text
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200, easing = EaseOutStrong)) + slideInVertically(tween(200, easing = EaseOutStrong)) { -it / 3 },
        exit = fadeOut(tween(150)),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .safeDrawingPadding()
            .padding(top = 24.dp, start = 24.dp, end = 24.dp)
    ) {
        Surface(
            color = ObsidianSurface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Text(
                text = shownText,
                style = MaterialTheme.typography.labelLarge,
                color = PlatinumText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    }
}

/** Arrow keys the timeline handles itself on the remote (their key-up is swallowed too). */
private val SLIDER_REMOTE_KEYS = setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)


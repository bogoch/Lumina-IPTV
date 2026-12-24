package com.example.ui.player

import android.os.SystemClock
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import com.example.ui.theme.EaseOutStrong
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.cloud.findActivity
import com.example.data.football.MatchRecap
import com.example.data.football.RecapClip
import com.example.data.football.RecapTiming
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.data.iptv.MemoryBudget
import com.example.data.iptv.XtreamClient
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.ElectricSapphireBright
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.RecapClipResult
import com.example.viewmodel.RecapClockResult
import com.example.viewmodel.RecapEnding
import com.example.viewmodel.RecapPlayback
import com.example.viewmodel.RecapReport
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val LOAD_TIMEOUT_MS = 25_000L
private const val STALL_TIMEOUT_MS = 20_000L
private const val LOAD_TRIES = 2
/** Before asking again: the provider may still count the last connection. */
private const val RETRY_PAUSE_MS = 1_500L
/** A jump shorter than this costs more waiting than it saves. */
private const val MIN_SKIP_MS = 3_000L
private const val CONTROLS_VISIBLE_MS = 5_000L
private const val SEEK_STEP_MS = 10_000L
private val okKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private val screenKeys = okKeys + setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
/** Frames to look at for the match clock: a replay or a close-up may hide it for some seconds. */
private const val CLOCK_TRIES = 3
private const val CLOCK_STEP_MS = 20_000L
/** The viewer waits meanwhile; after this the clip starts at its reckoned time. */
private const val CLOCK_TIMEOUT_MS = 20_000L
private const val NOTE_MS = 4_000L
/** After the viewer marked the moment there is still time for the celebration and the replays. */
private const val AFTER_MARK_MS = 80_000L

/**
 * "מה פספסתי?": plays the clips of [recap] one after the other from the provider's archive, then
 * [onFinish]. One connection at a time: each clip's stream is closed before the next one opens.
 */
@OptIn(UnstableApi::class)
@Composable
fun MatchRecapScreen(
    recap: RecapPlayback,
    clipUrl: (RecapClip) -> String,
    /** The moment of the clip is on screen now, at this position; false when that can't be right. */
    onMark: (RecapClip, Long) -> Boolean,
    /** Reads the match clock in a JPEG of this position of the clip, when its time is only reckoned. */
    readClock: suspend (RecapClip, Long, ByteArray) -> RecapClockResult = { _, _, _ -> RecapClockResult.GiveUp },
    /** With true when the viewer skipped the rest. May add clips to [recap] instead of ending it. */
    onFinish: (List<RecapClipResult>, Boolean) -> Unit,
    onSilenced: (Boolean) -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isTv = LocalIsTvMode.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestClips by rememberUpdatedState(recap.clips)
    val latestUrl by rememberUpdatedState(clipUrl)
    val latestReadClock by rememberUpdatedState(readClock)
    val videoView = remember { mutableStateOf<SurfaceView?>(null) }
    /** False once the clock service said it can't help: then every clip starts right away. */
    var canReadClock by remember { mutableStateOf(true) }
    val latestFinish by rememberUpdatedState(onFinish)

    var index by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var widened by remember { mutableStateOf(false) }
    /** The clip already goes on past its end, looking for the goal. */
    var isLonger by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(recap.clips.first()) }
    var isLoading by remember { mutableStateOf(true) }
    var isDone by remember { mutableStateOf(false) }
    var endPositionMs by remember { mutableStateOf(0L) }
    var results by remember { mutableStateOf(emptyMap<Int, RecapClipResult>()) }

    val player = remember(context) {
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(XtreamClient.playbackOkHttpClient)))
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setTargetBufferBytes(PlayerMemory.targetBufferBytes(isTv, MemoryBudget.forDevice(context), isMultiView = false))
                    .build()
            )
            .apply {
                if (handlesAudioFocus(isTv, isAudible = true)) {
                    setAudioAttributes(MovieAudioAttributes, true)
                    setHandleAudioBecomingNoisy(true)
                }
            }
            .build()
    }
    DisposableEffect(player) { onDispose { player.release() } }
    PauseWhenBackgrounded(players = remember(player) { listOf(player) }, isLive = false)
    ReportSilenced(players = remember(player) { listOf(player) }, onSilenced = onSilenced)
    PlayerMediaSession(player = player, sessionId = "lumina_recap")
    KeepScreenOnFullscreen()
    BackHandler(onBack = onClose)

    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var noteJob by remember { mutableStateOf<Job?>(null) }
    fun showNote(text: String) {
        noteJob?.cancel()
        noteJob = scope.launch { note = text; delay(NOTE_MS); note = null }
    }

    // isLoading at once: a second press must not act on the clip that is on its way out.
    fun advance() {
        widened = false
        isLoading = true
        if (index + 1 < latestClips.size) index++ else isDone = true
    }

    fun previous() {
        if (isDone) return
        widened = false
        isLoading = true
        if (index > 0) index-- else attempt++
    }

    fun seekBy(deltaMs: Long) {
        if (isLoading || isDone) return
        if (!player.isCurrentMediaItemSeekable) {
            // This provider only sends the archive from a whole minute on.
            if (deltaMs < 0) {
                isLoading = true
                attempt++
                showNote("הספק לא מאפשר להריץ, אז הקטע מתחיל מחדש.")
            } else showNote("הספק לא מאפשר להריץ קדימה בתוך הקטע.")
            return
        }
        val target = player.currentPosition + deltaMs
        if (target >= endPositionMs) return advance()
        if (target < 0L && !widened) {
            // Before what was loaded: the same moment again, from a minute before it.
            widened = true
            isLoading = true
            attempt++
            return
        }
        player.seekTo(target.coerceAtLeast(0L))
        showNote(if (deltaMs < 0) "10 שניות אחורה" else "10 שניות קדימה")
    }

    var isPaused by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { isPaused = !playWhenReady }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // isDone too: "next" on the last clip must also stop a load that is still running.
    LaunchedEffect(index, attempt, isDone) {
        if (isDone) return@LaunchedEffect
        var clipShown: RecapClip
        val clip = latestClips.getOrNull(index)?.let {
            if (widened) MatchRecap.widened(it, System.currentTimeMillis()) else it
        } ?: run { isDone = true; return@LaunchedEffect }
        current = clip
        clipShown = clip
        endPositionMs = clip.endPositionMs
        isLonger = false
        isLoading = true
        val askedAt = SystemClock.elapsedRealtime()
        var loaded = player.loadClip(latestUrl(clip), clip)
        if (loaded && clip.timing == RecapTiming.GUESSED && !widened && canReadClock) {
            val moved = withTimeoutOrNull(CLOCK_TIMEOUT_MS) {
                player.findClock(clip, { videoView.value }, latestReadClock) { canReadClock = false }
            }
            if (moved != null) {
                val within = clip.withRoomFor(moved)
                if (within != null && player.isCurrentMediaItemSeekable) {
                    clipShown = within
                    player.seekTo(within.skipMs)
                    loaded = player.awaitReady()
                } else {
                    clipShown = moved
                    loaded = player.loadClip(latestUrl(moved), moved)
                }
            } else if (player.isCurrentMediaItemSeekable) {
                player.seekTo(clip.skipMs)
                loaded = player.awaitReady()
            }
            current = clipShown
            endPositionMs = clipShown.endPositionMs
        }
        // Not behind the launcher: coming back shows the clip from its start.
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
        val result = RecapClipResult(clip.minute, (SystemClock.elapsedRealtime() - askedAt).takeIf { loaded })
        results = results + (index to result)
        if (loaded) {
            isLoading = false
            player.play()
            if (clipShown.timing == RecapTiming.GUESSED && clipShown.canMeasure) showNote("הזמן משוער. כשרואים את הרגע, לחץ \"זה קרה עכשיו\".")
            player.awaitClipEnd { endPositionMs }
        }
        advance()
    }

    LaunchedEffect(isDone) {
        if (!isDone) return@LaunchedEffect
        // Frees the provider's connection, for the live channel too.
        player.stop()
        player.clearMediaItems()
        isLoading = true
        if (recap.ending != RecapEnding.Card) latestFinish(results.values.toList(), false)
    }
    // Something happened in the live match while its earlier moments were shown.
    LaunchedEffect(recap.clips.size) {
        if (isDone && index + 1 < recap.clips.size) {
            index++
            isDone = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("match_recap")) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    videoView.value = videoSurfaceView as? SurfaceView
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (isDone && recap.ending == RecapEnding.Card) {
            RecapDoneCard(
                recap = recap,
                results = results.values.toList(),
                onAgain = {
                    results = emptyMap()
                    isDone = false
                    index = 0
                    attempt++
                },
                onClose = onClose
            )
        } else {
            RecapOverlay(
                recap = recap,
                clip = current,
                isLoading = isLoading,
                note = note,
                onNext = ::advance,
                onPrevious = ::previous,
                onSeek = ::seekBy,
                onMark = {
                    val at = player.currentPosition
                    if (!isLoading && onMark(current, at)) {
                        results[index]?.let { results = results + (index to it.copy(marked = true)) }
                        endPositionMs = maxOf(endPositionMs, at + AFTER_MARK_MS)
                        showNote(
                            if (current.timing == RecapTiming.PITCH) "מעכשיו הקטעים בערוץ הזה יתחילו קצת לפני הגול."
                            else "מעכשיו הקטעים במחצית הזאת יתחילו קצת לפני הגול."
                        )
                    } else if (!isLoading) {
                        showNote("מוקדם מדי. לחץ ברגע שרואים את הגול.")
                    }
                },
                onNotSeen = {
                    if (!isLoading && !isLonger) {
                        // Usually the broadcast is just later than expected: go on from here.
                        isLonger = true
                        endPositionMs = maxOf(endPositionMs, player.currentPosition) + MatchRecap.GO_ON_MS
                        showNote("ממשיך לחפש עוד שתי דקות. לחיצה נוספת תתחיל מדקה לפני.")
                    } else {
                        widened = true
                        isLoading = true
                        attempt++
                    }
                },
                isPaused = isPaused && !isLoading,
                onTogglePause = { player.togglePlay(hasError = false) },
                onSkipAll = {
                    // Frees the provider's connection before the next player asks for one.
                    player.stop()
                    player.clearMediaItems()
                    onFinish(results.values.toList(), true)
                }
            )
        }
    }
}

/** Opens [url] and waits until it can play from where [clip] begins. False when it could not. */
private suspend fun Player.loadClip(url: String, clip: RecapClip): Boolean {
    playWhenReady = false
    if (url.isBlank()) return false
    repeat(LOAD_TRIES) { attempt ->
        stop()
        clearMediaItems()
        if (attempt > 0) delay(RETRY_PAUSE_MS)
        setMediaItem(MediaItem.fromUri(url))
        prepare()
        if (awaitReady()) {
            // An archive that can't be seeked starts at the whole minute: a longer build-up, no gap.
            // The same when jumping failed the first time (a provider that refuses part requests).
            if (attempt > 0 || clip.skipMs < MIN_SKIP_MS || !isCurrentMediaItemSeekable) return true
            seekTo(clip.skipMs)
            if (awaitReady()) return true
        }
    }
    stop()
    return false
}

/**
 * Looks for a frame of the loaded [clip] with a readable match clock, and returns the clip moved to
 * its real time. Null when there was none; the position is then wherever the search ended.
 */
private suspend fun Player.findClock(
    clip: RecapClip,
    videoView: () -> SurfaceView?,
    readClock: suspend (RecapClip, Long, ByteArray) -> RecapClockResult,
    onGiveUp: () -> Unit
): RecapClip? {
    repeat(CLOCK_TRIES) { attempt ->
        if (attempt > 0) {
            if (!isCurrentMediaItemSeekable) return null
            seekTo(currentPosition + CLOCK_STEP_MS)
            if (!awaitReady()) return null
        }
        val position = currentPosition
        val frame = videoView()?.let { VideoFrame.jpeg(it) } ?: return null
        when (val result = readClock(clip, position, frame)) {
            is RecapClockResult.Moved -> return result.clip
            RecapClockResult.TryAnother -> Unit
            RecapClockResult.GiveUp -> { onGiveUp(); return null }
        }
    }
    return null
}

private suspend fun Player.awaitReady(): Boolean = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
    while (true) {
        if (playerError != null) return@withTimeoutOrNull false
        when (playbackState) {
            Player.STATE_READY -> return@withTimeoutOrNull true
            Player.STATE_ENDED -> return@withTimeoutOrNull false
        }
        delay(50L)
    }
    @Suppress("UNREACHABLE_CODE") false
} ?: false

/** Returns when the clip was watched to its end, or broke off. A pause waits. */
private suspend fun Player.awaitClipEnd(endPositionMs: () -> Long) {
    var stalledSince = 0L
    while (true) {
        if (playerError != null || playbackState == Player.STATE_ENDED || currentPosition >= endPositionMs()) return
        val now = SystemClock.elapsedRealtime()
        when {
            playbackState != Player.STATE_BUFFERING || !playWhenReady -> stalledSince = 0L
            stalledSince == 0L -> stalledSince = now
            now - stalledSince > STALL_TIMEOUT_MS -> return
        }
        delay(200L)
    }
}

@Composable
private fun KeepScreenOnFullscreen() {
    val view = LocalView.current
    val activity = LocalContext.current.findActivity()
    DisposableEffect(view, activity) {
        view.keepScreenOn = true
        val bars = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private fun minuteLabel(minute: String): String =
    if (minute.isBlank()) "עוד רגע גדול" else "דקה ${Bidi.ltr(minute)}"

/**
 * The controls over a clip. Never says how many clips there are or what is coming: that gives away
 * the score.
 */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecapOverlay(
    recap: RecapPlayback,
    clip: RecapClip,
    isLoading: Boolean,
    isPaused: Boolean = false,
    note: String? = null,
    onTogglePause: () -> Unit = {},
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    onSeek: (Long) -> Unit = {},
    onMark: () -> Unit,
    onNotSeen: () -> Unit,
    onSkipAll: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val initialFocus = rememberTvInitialFocus(Unit)
    val edge = if (isTv) 40.dp else 16.dp
    val canMark = clip.canMeasure
    val latestSeek by rememberUpdatedState(onSeek)
    // The controls leave the picture after a few seconds. They stay composed, so the remote's
    // focus stays where it was.
    var touched by remember { mutableIntStateOf(0) }
    var isShown by remember { mutableStateOf(true) }
    LaunchedEffect(clip.eventAtMs, isLoading, isPaused, touched) {
        isShown = true
        if (!isLoading && !isPaused) {
            delay(CONTROLS_VISIBLE_MS)
            isShown = false
        }
    }
    val controlsAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(200, easing = EaseOutStrong), label = "recapControls")
    // The press that brought the controls back, until it is let go: it must not reach a button.
    var swallowed by remember { mutableStateOf<Key?>(null) }
    Box(
        Modifier
            .fillMaxSize()
            .testTag("recap_root")
            .then(initialFocus.container)
            .onPreviewKeyEvent { event ->
                // The timeline runs left to right, like in the main player, also in Hebrew.
                val seekMs = when (event.key) {
                    Key.MediaRewind -> -SEEK_STEP_MS
                    Key.MediaFastForward -> SEEK_STEP_MS
                    Key.DirectionLeft -> if (isShown) 0L else -SEEK_STEP_MS
                    Key.DirectionRight -> if (isShown) 0L else SEEK_STEP_MS
                    else -> 0L
                }
                when {
                    event.key == Key.Back -> false
                    seekMs != 0L && event.type == KeyEventType.KeyDown -> { onSeek(seekMs); true }
                    event.type == KeyEventType.KeyUp && swallowed == event.key -> { swallowed = null; true }
                    // Pause and volume keys go on to the system.
                    event.type != KeyEventType.KeyDown || event.key !in screenKeys -> false
                    swallowed == event.key -> true
                    isShown -> { touched++; false }
                    else -> {
                        swallowed = event.key
                        isShown = true
                        touched++
                        true
                    }
                }
            }
            .pointerInput(isTv) {
                detectTapGestures(
                    onDoubleTap = if (isTv) null else { at -> latestSeek(if (at.x < size.width / 2f) -SEEK_STEP_MS else SEEK_STEP_MS) },
                    onTap = { touched++ }
                )
            }
    ) {
        if (isLoading) {
            Column(
                Modifier.fillMaxSize().background(ObsidianCanvas),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(minuteLabel(clip.minute), style = MaterialTheme.typography.displaySmall, color = PlatinumText)
                CircularProgressIndicator(color = ElectricSapphire)
            }
        }
        if (!isShown) {
            Text(
                note ?: minuteLabel(clip.minute),
                style = MaterialTheme.typography.titleMedium,
                color = PlatinumText,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .safeDrawingPadding()
                    .padding(horizontal = edge, vertical = if (isTv) 28.dp else 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCanvas.copy(alpha = 0.75f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer { alpha = controlsAlpha }
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .safeDrawingPadding()
                .padding(horizontal = edge, vertical = if (isTv) 24.dp else 12.dp)
        ) {
            Text("מה פספסתי?", style = MaterialTheme.typography.headlineSmall, color = PlatinumText)
            Text(
                "${Bidi.isolate(recap.fixture.homeNameHe)} נגד ${Bidi.isolate(recap.fixture.awayNameHe)}",
                style = MaterialTheme.typography.bodyLarge,
                color = PlatinumText
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = controlsAlpha }
                // A finger on a button that can't be seen only brings the controls back.
                .pointerInput(isShown) {
                    if (!isShown) awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                            if (it.changedToDown()) touched++
                            it.consume()
                        }
                    }
                }
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .safeDrawingPadding()
                .padding(horizontal = edge)
                .padding(top = 40.dp, bottom = if (isTv) 28.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isLoading) {
                Text(minuteLabel(clip.minute), style = MaterialTheme.typography.headlineMedium, color = PlatinumText)
            }
            // Everything that moves through the match in one place, back on the left and on on the
            // right like the remote's arrows. The words stay: a bare "next" icon was not found.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 560.dp
                    val seeking: @Composable () -> Unit = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RecapIconButton(Icons.Filled.Replay10, "10 שניות אחורה", Modifier.testTag("recap_back")) { touched++; onSeek(-SEEK_STEP_MS) }
                            RecapIconButton(
                                if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, if (isPaused) "המשך" else "השהה",
                                Modifier.focusRequester(initialFocus.requester).testTag("recap_pause"), isLarge = true
                            ) { touched++; onTogglePause() }
                            RecapIconButton(Icons.Filled.Forward10, "10 שניות קדימה", Modifier.testTag("recap_forward")) { touched++; onSeek(SEEK_STEP_MS) }
                        }
                    }
                    val previous: @Composable (Modifier) -> Unit = {
                        RecapButton("הרגע הקודם", modifier = it.testTag("recap_previous"), onClick = onPrevious)
                    }
                    val next: @Composable (Modifier) -> Unit = {
                        RecapButton("הרגע הבא", modifier = it.testTag("recap_next"), isPrimary = true, onClick = onNext)
                    }
                    if (isWide) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            previous(Modifier.width(170.dp))
                            seeking()
                            next(Modifier.width(170.dp))
                        }
                    } else {
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            seeking()
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                previous(Modifier.weight(1f))
                                next(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Optional: the clips are long enough without it. Again on a measured channel corrects it.
                if (canMark) RecapButton("זה קרה עכשיו", modifier = Modifier.testTag("recap_mark"), isQuiet = true, onClick = onMark)
                RecapButton("לא ראיתי את זה", modifier = Modifier.testTag("recap_not_seen"), isQuiet = true, onClick = onNotSeen)
                if (recap.ending != RecapEnding.Card) {
                    RecapButton(
                        if (recap.ending == RecapEnding.Live) "דלג לשידור החי" else "דלג להמשך המשחק",
                        modifier = Modifier.testTag("recap_skip_all"), isQuiet = true, onClick = onSkipAll
                    )
                }
            }
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = PlatinumText)
            RecapTimeline(recap, clip)
        }
    }
}

/** From kickoff (left) to now (right), as every timeline in the app: only the moments already shown. */
@Composable
private fun RecapTimeline(recap: RecapPlayback, clip: RecapClip) {
    val span = (recap.timelineEndMs - recap.kickoffAtMs).coerceAtLeast(1L).toFloat()
    fun at(ms: Long) = ((ms - recap.kickoffAtMs) / span).coerceIn(0f, 1f)
    val shown = recap.clips.map { it.eventAtMs }.filter { it < clip.eventAtMs }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val bar = 5.dp.toPx()
            val top = (size.height - bar) / 2
            val x = size.width * at(clip.eventAtMs)
            drawRoundRect(PlatinumText.copy(alpha = 0.25f), Offset(0f, top), Size(size.width, bar), CornerRadius(bar))
            drawRoundRect(ElectricSapphireBright, Offset(0f, top), Size(x, bar), CornerRadius(bar))
            shown.forEach { drawCircle(ElectricSapphireBright, 6.dp.toPx(), Offset(size.width * at(it), size.height / 2)) }
            drawCircle(PlatinumText, 9.dp.toPx(), Offset(x.coerceIn(9.dp.toPx(), size.width - 9.dp.toPx()), size.height / 2))
        }
        // A match that is over has nothing to land in, and its length would hint at extra time.
        if (recap.ending != RecapEnding.Card) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("פתיחה", style = MaterialTheme.typography.labelMedium, color = SlateMutedText)
                    Text(
                        if (recap.ending == RecapEnding.Live) "שידור חי" else "המשך המשחק",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (recap.ending == RecapEnding.Live) LiveCrimsonText else SlateMutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    isLarge: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier
            .size(if (isLarge) 60.dp else 52.dp)
            .luminaInteractive(shape = CircleShape, unfocusedBorderColor = ObsidianGlassBorder, onClick = onClick)
            .background(ObsidianSurfaceElevated.copy(alpha = 0.9f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = description,
            tint = PlatinumText,
            modifier = Modifier.size(if (isLarge) 34.dp else 28.dp)
        )
    }
}

@Composable
private fun RecapButton(
    label: String,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    /** Smaller, for what is needed once in a while. */
    isQuiet: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text = label,
        style = if (isQuiet) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
        color = if (isPrimary) MaterialTheme.colorScheme.onPrimary else PlatinumText,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .luminaInteractive(shape = shape, unfocusedBorderColor = if (isPrimary) Color.Transparent else ObsidianGlassBorder, onClick = onClick)
            .background(if (isPrimary) ElectricSapphireBright else ObsidianSurfaceElevated.copy(alpha = if (isQuiet) 0.6f else 0.9f))
            .padding(horizontal = if (isQuiet) 14.dp else 12.dp, vertical = if (isQuiet) 11.dp else 15.dp)
    )
}

/** After the whole match: how the trial went on this provider and this device. */
@Composable
internal fun RecapDoneCard(recap: RecapPlayback, results: List<RecapClipResult>, onAgain: () -> Unit, onClose: () -> Unit) {
    val initialFocus = rememberTvInitialFocus(Unit)
    Box(
        Modifier.fillMaxSize().background(ObsidianCanvas).then(initialFocus.container).safeDrawingPadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("אלה היו הרגעים הגדולים", style = MaterialTheme.typography.headlineMedium, color = PlatinumText)
            Text(
                "${Bidi.isolate(recap.fixture.homeNameHe)} נגד ${Bidi.isolate(recap.fixture.awayNameHe)}, ${Bidi.isolate(recap.channel.name)}",
                style = MaterialTheme.typography.bodyLarge, color = SlateMutedText
            )
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                results.forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(minuteLabel(r.minute), style = MaterialTheme.typography.bodyLarge, color = PlatinumText)
                        Text(
                            when {
                                r.loadMs == null -> "לא נטען"
                                r.marked -> "${RecapReport.averageLoadSeconds(listOf(r))} שניות, סומן"
                                else -> "${RecapReport.averageLoadSeconds(listOf(r))} שניות"
                            },
                            style = MaterialTheme.typography.bodyLarge, color = SlateMutedText
                        )
                    }
                }
            }
            Text(RecapReport.summary(results), style = MaterialTheme.typography.bodyLarge, color = PlatinumText)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RecapButton("סגור", isPrimary = true, modifier = Modifier.focusRequester(initialFocus.requester), onClick = onClose)
                RecapButton("שוב מההתחלה", onClick = onAgain)
            }
        }
    }
}

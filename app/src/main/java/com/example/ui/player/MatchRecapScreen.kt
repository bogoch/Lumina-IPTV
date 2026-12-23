package com.example.ui.player

import android.os.SystemClock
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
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
private val okKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
private val screenKeys = okKeys + setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
private const val NOTE_MS = 4_000L
/** After the viewer marked the moment, its replays and joy are enough. */
private const val AFTER_MARK_MS = 12_000L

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
    val latestFinish by rememberUpdatedState(onFinish)

    var index by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    var widened by remember { mutableStateOf(false) }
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

    fun advance() {
        widened = false
        if (index + 1 < latestClips.size) index++ else isDone = true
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
        val clip = latestClips.getOrNull(index)?.let {
            if (widened) MatchRecap.widened(it, System.currentTimeMillis()) else it
        } ?: run { isDone = true; return@LaunchedEffect }
        current = clip
        endPositionMs = clip.endPositionMs
        isLoading = true
        val askedAt = SystemClock.elapsedRealtime()
        val loaded = player.loadClip(latestUrl(clip), clip)
        // Not behind the launcher: coming back shows the clip from its start.
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
        val result = RecapClipResult(clip.minute, (SystemClock.elapsedRealtime() - askedAt).takeIf { loaded })
        results = results + (index to result)
        if (loaded) {
            isLoading = false
            player.play()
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
                onMark = {
                    val at = player.currentPosition
                    if (!isLoading && onMark(current, at)) {
                        results[index]?.let { results = results + (index to it.copy(marked = true)) }
                        endPositionMs = minOf(endPositionMs, at + AFTER_MARK_MS)
                        showNote("סומן. הקטעים הבאים יתאימו לערוץ הזה.")
                    } else if (!isLoading) {
                        showNote("לא סומן: מוקדם מדי. לחץ כשרואים את השער.")
                    }
                },
                onNotSeen = {
                    widened = true
                    attempt++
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
    onMark: () -> Unit,
    onNotSeen: () -> Unit,
    onSkipAll: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val initialFocus = rememberTvInitialFocus(Unit)
    val edge = if (isTv) 40.dp else 16.dp
    val canMark = clip.canMeasure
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
            .then(initialFocus.container)
            .onPreviewKeyEvent { event ->
                when {
                    event.key == Key.Back -> false
                    event.type == KeyEventType.KeyUp && swallowed == event.key -> { swallowed = null; true }
                    // Pause and volume keys go on to the system.
                    event.type != KeyEventType.KeyDown || event.key !in screenKeys -> false
                    swallowed == event.key -> true
                    isShown -> { touched++; false }
                    else -> {
                        swallowed = event.key
                        isShown = true
                        touched++
                        // One press at the right moment, without looking for the button.
                        if (event.key in okKeys) {
                            if (isPaused) onTogglePause() else if (canMark && !recap.measured) onMark()
                        }
                        true
                    }
                }
            }
            .pointerInput(Unit) { detectTapGestures { touched++ } }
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
                if (note != null) note else if (isTv && canMark && !recap.measured) "${minuteLabel(clip.minute)}, רואים את השער? לחץ OK" else minuteLabel(clip.minute),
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecapButton(
                    "הרגע הבא", isPrimary = true,
                    modifier = Modifier.focusRequester(initialFocus.requester).testTag("recap_next"), onClick = onNext
                )
                RecapButton(if (isPaused) "המשך" else "השהה", modifier = Modifier.testTag("recap_pause"), onClick = onTogglePause)
                if (canMark) RecapButton("זה קרה עכשיו", modifier = Modifier.testTag("recap_mark"), onClick = onMark)
                RecapButton("לא ראיתי את זה", modifier = Modifier.testTag("recap_not_seen"), onClick = onNotSeen)
                if (recap.ending != RecapEnding.Card) {
                    RecapButton(
                        if (recap.ending == RecapEnding.Live) "דלג לשידור החי" else "דלג להמשך המשחק",
                        modifier = Modifier.testTag("recap_skip_all"), onClick = onSkipAll
                    )
                }
            }
            if (note != null || (canMark && !recap.measured)) {
                Text(
                    note ?: "כשרואים את השער, לחיצה על \"זה קרה עכשיו\" מכוונת את הקטעים הבאים בערוץ הזה.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMutedText
                )
            }
            RecapTimeline(recap, clip)
        }
    }
}

/** From kickoff (right) to now (left): only the moments already shown. */
@Composable
private fun RecapTimeline(recap: RecapPlayback, clip: RecapClip) {
    val span = (recap.timelineEndMs - recap.kickoffAtMs).coerceAtLeast(1L).toFloat()
    fun at(ms: Long) = ((ms - recap.kickoffAtMs) / span).coerceIn(0f, 1f)
    val shown = recap.clips.map { it.eventAtMs }.filter { it < clip.eventAtMs }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val bar = 5.dp.toPx()
            val top = (size.height - bar) / 2
            val x = size.width * (1f - at(clip.eventAtMs))
            drawRoundRect(PlatinumText.copy(alpha = 0.25f), Offset(0f, top), Size(size.width, bar), CornerRadius(bar))
            drawRoundRect(ElectricSapphireBright, Offset(x, top), Size(size.width - x, bar), CornerRadius(bar))
            shown.forEach { drawCircle(ElectricSapphireBright, 6.dp.toPx(), Offset(size.width * (1f - at(it)), size.height / 2)) }
            drawCircle(PlatinumText, 9.dp.toPx(), Offset(x.coerceIn(9.dp.toPx(), size.width - 9.dp.toPx()), size.height / 2))
        }
        // A match that is over has nothing to land in, and its length would hint at extra time.
        if (recap.ending != RecapEnding.Card) {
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

@Composable
private fun RecapButton(label: String, modifier: Modifier = Modifier, isPrimary: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = if (isPrimary) MaterialTheme.colorScheme.onPrimary else PlatinumText,
        modifier = modifier
            .luminaInteractive(shape = shape, unfocusedBorderColor = if (isPrimary) Color.Transparent else ObsidianGlassBorder, onClick = onClick)
            .background(if (isPrimary) ElectricSapphireBright else ObsidianSurfaceElevated.copy(alpha = 0.9f))
            .padding(horizontal = 18.dp, vertical = 13.dp)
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

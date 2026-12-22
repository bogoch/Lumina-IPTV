package com.example.ui.player

import com.example.ui.components.Bidi
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableLongStateOf
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.cloud.findActivity
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.MemoryBudget
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.SlateMutedText

@OptIn(UnstableApi::class)
@Composable
fun MultiViewPlayerScreen(
    channels: List<CachedChannelEntity>,
    allChannels: List<CachedChannelEntity>,
    onReplaceChannel: (Int, CachedChannelEntity) -> Unit,
    onChangeSlotCount: (Int) -> Unit = {},
    onPromoteToFullscreen: (CachedChannelEntity) -> Unit,
    onSilenced: (Boolean) -> Unit = {},
    onClose: () -> Unit
) {
    if (channels.size < 2) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTv = LocalIsTvMode.current

    var activeAudioSlot by remember { mutableIntStateOf(0) }
    var pickerSlot by remember { mutableStateOf<Int?>(null) }

    // True immersive fullscreen + keep screen on
    DisposableEffect(activity, lifecycleOwner) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prevCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window?.attributes?.layoutInDisplayCutoutMode
        } else null

        fun applyImmersive() {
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

        applyImmersive()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) applyImmersive()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && prevCutoutMode != null) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = prevCutoutMode
                    }
                }
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (pickerSlot != null) {
            pickerSlot = null
        } else {
            onClose()
        }
    }

    // Weak devices: two panes at most (each pane needs its own video decoder and buffers).
    val maxPanes = remember(context) {
        if (MemoryBudget.forDevice(context) == MemoryBudget.LOW) 2 else 4
    }
    val slotCount = channels.size.coerceIn(2, maxPanes)
    val isQuad = slotCount >= 4
    LaunchedEffect(slotCount) {
        if (activeAudioSlot >= slotCount) {
            activeAudioSlot = 0
        }
    }

    val okHttpClient = XtreamClient.playbackOkHttpClient
    val players = remember(context) {
        val dsFactory = OkHttpDataSource.Factory(okHttpClient)
        val targetBufferBytes = PlayerMemory.targetBufferBytes(isTv, MemoryBudget.forDevice(context), isMultiView = true)
        List(4) {
            // Phone: a pane whose decoder fails to start tries the device's next one. Not on a TV:
            // there it would be a software decoder, too slow next to the other panes.
            ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(!isTv))
                .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
                .setLoadControl(DefaultLoadControl.Builder().setTargetBufferBytes(targetBufferBytes).build())
                .build()
        }
    }

    DisposableEffect(players) {
        onDispose {
            players.forEach { it.release() }
        }
    }

    PauseWhenBackgrounded(players = players, isLive = true)
    ReportSilenced(players = players, onSilenced = onSilenced)
    // Media keys control the slot whose audio is on.
    PlayerMediaSession(player = players.getOrNull(activeAudioSlot), sessionId = "lumina_multiview")

    // Bind active streams to players 0..(slotCount-1) and stop/clear unused slots so no extra bandwidth is used
    for (idx in 0 until 4) {
        val streamUrl = channels.getOrNull(idx)?.streamUrl
        LaunchedEffect(idx, streamUrl) {
            val player = players[idx]
            if (!streamUrl.isNullOrBlank()) {
                player.setMediaItem(MediaItem.fromUri(streamUrl))
                player.prepare()
                player.playWhenReady = true
            } else {
                player.stop()
                player.clearMediaItems()
            }
        }
    }

    // Each pane is small: cap the picture size so the player picks a lighter stream variant and
    // the TV box's decoders can run several panes at once.
    LaunchedEffect(slotCount) {
        val (w, h) = if (slotCount >= 4) 960 to 540 else 1280 to 720
        players.forEach { p ->
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(w, h)
                .build()
        }
    }

    fun activatePane(slot: Int) {
        activeAudioSlot = slot
        // Phone: a call or unplugged headphones may have paused the pane, and panes have no play button.
        if (!isTv) players[slot].play()
    }

    // Sync audio focus across all active panes
    LaunchedEffect(activeAudioSlot, slotCount) {
        players.forEachIndexed { idx, p ->
            p.volume = if (idx == activeAudioSlot && idx < slotCount) 1f else 0f
        }
        if (!isTv) {
            // Let go of the focus first, then take it for the pane that is heard.
            players.indices.sortedBy { it == activeAudioSlot }.forEach { idx ->
                val handles = handlesAudioFocus(isTv, isAudible = idx == activeAudioSlot && idx < slotCount)
                players[idx].setAudioAttributes(MovieAudioAttributes, handles)
                players[idx].setHandleAudioBecomingNoisy(handles)
            }
        }
    }

    // TV: the remote starts on the first pane. The screens behind stay composed, and focus left on
    // them would stay there.
    val initialFocus = rememberTvInitialFocus(Unit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(initialFocus.container)
            .background(Color.Black)
            .safeDrawingPadding()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Top Control Bar with 2 / 4 Screen Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSurface.copy(alpha = 0.88f))
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                LiveBadge()
                Text(
                    text = "מסך מפוצל ($slotCount)",
                    style = MaterialTheme.typography.titleSmall,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (allChannels.size >= 4 && maxPanes >= 4) {
                    Surface(
                        color = if (!isQuad) ElectricSapphire.copy(alpha = 0.25f) else ObsidianSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("multiview_mode_2")
                            .luminaInteractive(
                                shape = RoundedCornerShape(10.dp),
                                unfocusedBorderColor = if (!isQuad) ElectricSapphire else ObsidianGlassBorder,
                                onClick = { onChangeSlotCount(2) }
                            )
                    ) {
                        Text(
                            text = "2 מסכים",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlatinumText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        color = if (isQuad) ElectricSapphire.copy(alpha = 0.25f) else ObsidianSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("multiview_mode_4")
                            .luminaInteractive(
                                shape = RoundedCornerShape(10.dp),
                                unfocusedBorderColor = if (isQuad) ElectricSapphire else ObsidianGlassBorder,
                                onClick = { onChangeSlotCount(4) }
                            )
                    ) {
                        Text(
                            text = "4 מסכים",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlatinumText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("multiview_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "סגור מסך מפוצל", tint = PlatinumText)
                }
            }
        }

        // Responsive 2-Pane Split View OR 4-Pane 2x2 Grid
        BoxWithConstraints(
            modifier = Modifier
                .focusRequester(initialFocus.requester)
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth > maxHeight
            if (isQuad) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MultiViewPane(
                            channel = channels[0],
                            player = players[0],
                            isAudioActive = activeAudioSlot == 0,
                            slotIndex = 0,
                            isCompact = true,
                            onActivateAudio = { activatePane(0) },
                            onSwapChannel = { pickerSlot = 0 },
                            onPromoteFullscreen = { onPromoteToFullscreen(channels[0]) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        MultiViewPane(
                            channel = channels[1],
                            player = players[1],
                            isAudioActive = activeAudioSlot == 1,
                            slotIndex = 1,
                            isCompact = true,
                            onActivateAudio = { activatePane(1) },
                            onSwapChannel = { pickerSlot = 1 },
                            onPromoteFullscreen = { onPromoteToFullscreen(channels[1]) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MultiViewPane(
                            channel = channels[2],
                            player = players[2],
                            isAudioActive = activeAudioSlot == 2,
                            slotIndex = 2,
                            isCompact = true,
                            onActivateAudio = { activatePane(2) },
                            onSwapChannel = { pickerSlot = 2 },
                            onPromoteFullscreen = { onPromoteToFullscreen(channels[2]) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        MultiViewPane(
                            channel = channels[3],
                            player = players[3],
                            isAudioActive = activeAudioSlot == 3,
                            slotIndex = 3,
                            isCompact = true,
                            onActivateAudio = { activatePane(3) },
                            onSwapChannel = { pickerSlot = 3 },
                            onPromoteFullscreen = { onPromoteToFullscreen(channels[3]) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MultiViewPane(
                        channel = channels[0],
                        player = players[0],
                        isAudioActive = activeAudioSlot == 0,
                        slotIndex = 0,
                        isCompact = false,
                        onActivateAudio = { activatePane(0) },
                        onSwapChannel = { pickerSlot = 0 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[0]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    MultiViewPane(
                        channel = channels[1],
                        player = players[1],
                        isAudioActive = activeAudioSlot == 1,
                        slotIndex = 1,
                        isCompact = false,
                        onActivateAudio = { activatePane(1) },
                        onSwapChannel = { pickerSlot = 1 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[1]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MultiViewPane(
                        channel = channels[0],
                        player = players[0],
                        isAudioActive = activeAudioSlot == 0,
                        slotIndex = 0,
                        isCompact = false,
                        onActivateAudio = { activatePane(0) },
                        onSwapChannel = { pickerSlot = 0 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[0]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    MultiViewPane(
                        channel = channels[1],
                        player = players[1],
                        isAudioActive = activeAudioSlot == 1,
                        slotIndex = 1,
                        isCompact = false,
                        onActivateAudio = { activatePane(1) },
                        onSwapChannel = { pickerSlot = 1 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[1]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    // Channel Picker Modal for any active slot (0..3)
    val activeSlot = pickerSlot
    if (activeSlot != null && activeSlot in channels.indices) {
        MultiViewChannelPickerDialog(
            title = "בחר ערוץ למסך ${activeSlot + 1}",
            channels = allChannels,
            currentStreamId = channels[activeSlot].streamId,
            onSelect = { selected ->
                onReplaceChannel(activeSlot, selected)
                pickerSlot = null
            },
            onDismiss = { pickerSlot = null }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MultiViewPane(
    channel: CachedChannelEntity,
    player: ExoPlayer,
    isAudioActive: Boolean,
    slotIndex: Int,
    isCompact: Boolean = false,
    onActivateAudio: () -> Unit,
    onSwapChannel: () -> Unit,
    onPromoteFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isBuffering by remember(channel.streamUrl) { mutableStateOf(true) }
    var hasError by remember(channel.streamUrl) { mutableStateOf(false) }
    // Same rules as the full-screen player: passing errors are retried (growing delay), a dead
    // link gets a few tries, then the pane shows the error.
    var retries by remember(channel.streamUrl) { mutableIntStateOf(0) }
    var readySinceMs by remember(channel.streamUrl) { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()

    DisposableEffect(player, channel.streamUrl) {
        var retryJob: kotlinx.coroutines.Job? = null
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    hasError = false
                    if (readySinceMs == 0L) readySinceMs = android.os.SystemClock.elapsedRealtime()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val now = android.os.SystemClock.elapsedRealtime()
                if (readySinceMs > 0L && now - readySinceMs >= StreamErrorPolicy.STEADY_PLAYBACK_MS) retries = 0
                readySinceMs = 0L
                val permanent = StreamErrorPolicy.isPermanent(error.errorCode, StreamErrorPolicy.httpStatusOf(error))
                if (retries < (if (permanent) 3 else Int.MAX_VALUE)) {
                    retries += 1
                    isBuffering = true
                    retryJob?.cancel()
                    retryJob = scope.launch {
                        kotlinx.coroutines.delay((retries * 1_500L).coerceAtMost(15_000L))
                        player.awaitNotSilenced()
                        player.rejoinLive()
                    }
                } else {
                    isBuffering = false
                    hasError = true
                }
            }
        }
        player.addListener(listener)
        onDispose {
            retryJob?.cancel()
            player.removeListener(listener)
        }
    }

    val shape = RoundedCornerShape(if (isCompact) 10.dp else 14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(
                width = if (isAudioActive) 2.5.dp else 1.dp,
                color = if (isAudioActive) ElectricSapphire else ObsidianGlassBorder,
                shape = shape
            )
            .clickable(onClick = onActivateAudio)
            .testTag("multiview_pane_$slotIndex")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && !hasError) {
            CircularProgressIndicator(
                color = ElectricSapphire,
                modifier = Modifier
                    .size(if (isCompact) 28.dp else 38.dp)
                    .align(Alignment.Center)
            )
        }

        if (hasError) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "שגיאה בטעינת ${Bidi.isolate(channel.name)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PlatinumText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom Glass Bar per pane
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to ObsidianCanvas.copy(alpha = 0.94f)
                    )
                )
                .padding(horizontal = if (isCompact) 6.dp else 10.dp, vertical = if (isCompact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
        ) {
            Icon(
                imageVector = if (isAudioActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = if (isAudioActive) "שמע פעיל" else "מושתק",
                tint = if (isAudioActive) CinemaGold else SlateMutedText,
                modifier = Modifier.size(if (isCompact) 16.dp else 20.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isCompact) {
                    Text(
                        text = if (isAudioActive) "שמע פעיל" else "מושתק • הקש לשמע",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAudioActive) ElectricSapphire else SlateMutedText
                    )
                }
            }

            PlayerHudIconButton(
                icon = Icons.Filled.SwapHoriz,
                contentDescription = "החלף ערוץ",
                size = if (isCompact) 34.dp else 42.dp,
                testTag = "multiview_swap_$slotIndex",
                onClick = onSwapChannel
            )

            PlayerHudIconButton(
                icon = Icons.Filled.Fullscreen,
                contentDescription = "מסך מלא",
                size = if (isCompact) 34.dp else 42.dp,
                testTag = "multiview_fullscreen_$slotIndex",
                onClick = onPromoteFullscreen
            )
        }
    }
}

internal fun filterChannelsForPicker(channels: List<CachedChannelEntity>, query: String): List<CachedChannelEntity> {
    val q = query.trim()
    if (q.isEmpty()) return channels
    val expanded = com.example.data.iptv.IsraeliChannelDictionary.expandSearchTerms(q)
    if (expanded.isEmpty()) {
        val lower = q.lowercase()
        return channels.filter { it.name.lowercase().contains(lower) || it.categoryName.lowercase().contains(lower) }
    }
    return channels.filter {
        com.example.data.iptv.IsraeliChannelDictionary.matchesSearch(it.name, it.name, it.categoryName, expanded)
    }
}

@Composable
internal fun MultiViewChannelPickerDialog(
    title: String,
    channels: List<CachedChannelEntity>,
    currentStreamId: String,
    onSelect: (CachedChannelEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    // Off the main thread: thousands of channels on every typed letter. The list on screen stays
    // until the next one is ready.
    val filtered by produceState(channels, channels, query) {
        value = withContext(Dispatchers.Default) { filterChannelsForPicker(channels, query) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .fillMaxHeight(0.8f)
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianCanvas)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = PlatinumText)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("חפש ערוץ...", color = SlateMutedText) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SlateMutedText) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricSapphire,
                    unfocusedBorderColor = ObsidianGlassBorder,
                    focusedContainerColor = ObsidianSurface,
                    unfocusedContainerColor = ObsidianSurface,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText
                ),
                modifier = Modifier.fillMaxWidth().testTag("multiview_picker_search")
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { "mv_pick_${it.uid}" }) { ch ->
                    val isCurrent = ch.streamId == currentStreamId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                unfocusedBorderColor = if (isCurrent) ElectricSapphire else ObsidianGlassBorder,
                                onClick = { onSelect(ch) }
                            )
                            .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else ObsidianSurfaceElevated)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianSurface),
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
                                Icon(Icons.Filled.LiveTv, contentDescription = null, tint = ElectricSapphire)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ch.categoryName,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

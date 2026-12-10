package com.example.ui.player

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.cloud.findActivity
import com.example.data.iptv.XtreamClient
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.LiveBadge
import com.example.ui.components.luminaInteractive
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
    onPromoteToFullscreen: (CachedChannelEntity) -> Unit,
    onClose: () -> Unit
) {
    if (channels.size < 2) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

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

    val okHttpClient = remember { XtreamClient.defaultIptvOkHttpClient() }
    val player0 = remember(context) {
        val dsFactory = OkHttpDataSource.Factory(okHttpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
    }
    val player1 = remember(context) {
        val dsFactory = OkHttpDataSource.Factory(okHttpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
    }

    DisposableEffect(player0, player1) {
        onDispose {
            player0.release()
            player1.release()
        }
    }

    // Load stream for slot 0
    LaunchedEffect(channels[0].streamUrl) {
        player0.setMediaItem(MediaItem.fromUri(channels[0].streamUrl))
        player0.prepare()
        player0.playWhenReady = true
    }

    // Load stream for slot 1
    LaunchedEffect(channels[1].streamUrl) {
        player1.setMediaItem(MediaItem.fromUri(channels[1].streamUrl))
        player1.prepare()
        player1.playWhenReady = true
    }

    // Sync audio focus between the two panes
    LaunchedEffect(activeAudioSlot) {
        player0.volume = if (activeAudioSlot == 0) 1f else 0f
        player1.volume = if (activeAudioSlot == 1) 1f else 0f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Top Control Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSurface.copy(alpha = 0.88f))
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiveBadge()
                Text(
                    text = "מסך מפוצל (Multi-View)",
                    style = MaterialTheme.typography.titleSmall,
                    color = PlatinumText
                )
                Text(
                    text = "• הקש על שידור להעברת השמע",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("multiview_close_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "סגור מסך מפוצל", tint = PlatinumText)
            }
        }

        // Responsive Dual-Pane Split View
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth > maxHeight
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MultiViewPane(
                        channel = channels[0],
                        player = player0,
                        isAudioActive = activeAudioSlot == 0,
                        slotIndex = 0,
                        onActivateAudio = { activeAudioSlot = 0 },
                        onSwapChannel = { pickerSlot = 0 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[0]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    MultiViewPane(
                        channel = channels[1],
                        player = player1,
                        isAudioActive = activeAudioSlot == 1,
                        slotIndex = 1,
                        onActivateAudio = { activeAudioSlot = 1 },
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
                        player = player0,
                        isAudioActive = activeAudioSlot == 0,
                        slotIndex = 0,
                        onActivateAudio = { activeAudioSlot = 0 },
                        onSwapChannel = { pickerSlot = 0 },
                        onPromoteFullscreen = { onPromoteToFullscreen(channels[0]) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                    MultiViewPane(
                        channel = channels[1],
                        player = player1,
                        isAudioActive = activeAudioSlot == 1,
                        slotIndex = 1,
                        onActivateAudio = { activeAudioSlot = 1 },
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

    // Channel Picker Modal for either slot
    val activeSlot = pickerSlot
    if (activeSlot != null) {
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
    onActivateAudio: () -> Unit,
    onSwapChannel: () -> Unit,
    onPromoteFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isBuffering by remember(channel.streamUrl) { mutableStateOf(true) }
    var hasError by remember(channel.streamUrl) { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) hasError = false
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                hasError = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val shape = RoundedCornerShape(16.dp)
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
                    .size(38.dp)
                    .align(Alignment.Center)
            )
        }

        if (hasError) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "שגיאה בטעינת ${channel.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlatinumText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isAudioActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = if (isAudioActive) "שמע פעיל" else "מושתק",
                tint = if (isAudioActive) CinemaGold else SlateMutedText,
                modifier = Modifier.size(20.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isAudioActive) "שמע פעיל" else "מושתק • הקש לשמע",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAudioActive) ElectricSapphire else SlateMutedText
                )
            }

            PlayerHudIconButton(
                icon = Icons.Filled.SwapHoriz,
                contentDescription = "החלף ערוץ",
                size = 42.dp,
                testTag = "multiview_swap_$slotIndex",
                onClick = onSwapChannel
            )

            PlayerHudIconButton(
                icon = Icons.Filled.Fullscreen,
                contentDescription = "מסך מלא",
                size = 42.dp,
                testTag = "multiview_fullscreen_$slotIndex",
                onClick = onPromoteFullscreen
            )
        }
    }
}

@Composable
private fun MultiViewChannelPickerDialog(
    title: String,
    channels: List<CachedChannelEntity>,
    currentStreamId: String,
    onSelect: (CachedChannelEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(channels, query) {
        val q = query.trim()
        if (q.isEmpty()) channels
        else {
            val expanded = com.example.data.iptv.IsraeliChannelDictionary.expandSearchTerms(q)
            if (expanded.isEmpty()) {
                val lower = q.lowercase()
                channels.filter { it.name.lowercase().contains(lower) || it.categoryName.lowercase().contains(lower) }
            } else {
                channels.filter {
                    com.example.data.iptv.IsraeliChannelDictionary.matchesSearch(it.name, it.name, it.categoryName, expanded)
                }
            }
        }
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
                .clip(RoundedCornerShape(22.dp))
                .background(ObsidianCanvas)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(22.dp))
                .padding(18.dp),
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
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricSapphire,
                    unfocusedBorderColor = ObsidianGlassBorder,
                    focusedContainerColor = ObsidianSurface,
                    unfocusedContainerColor = ObsidianSurface,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText
                ),
                modifier = Modifier.fillMaxWidth()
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
                                .clip(RoundedCornerShape(8.dp))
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

package com.example.ui.player

import android.view.View
import android.view.Window
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** A picture mode the TV offers. */
internal data class RefreshMode(val id: Int, val width: Int, val height: Int, val rate: Float)

internal object RefreshRateMatch {
    /** Covers 23.976 / 24 and 29.97 / 30: one repeated frame in a while is not worth a black screen. */
    private const val TOLERANCE = 0.003f

    /** Above this only when nothing lower fits. */
    private const val USUAL_MAX_RATE = 60

    /** How far [rate] is from showing every frame of [fps] for the same time (0 = exactly). */
    private fun mismatch(rate: Float, fps: Float): Float {
        val times = (rate / fps).roundToInt()
        return if (times < 1) Float.MAX_VALUE else abs(rate / (fps * times) - 1f)
    }

    /**
     * The mode to switch to for a stream of [fps], or null to stay: the current one already fits, or
     * the TV has no better one at this resolution. 25 goes to 50, 24 to 48 or 24, 30 to 60.
     */
    fun pick(current: RefreshMode, modes: List<RefreshMode>, fps: Float): RefreshMode? {
        if (fps <= 0f || mismatch(current.rate, fps) <= TOLERANCE) return null
        val fitting = modes.filter {
            it.width == current.width && it.height == current.height && mismatch(it.rate, fps) <= TOLERANCE
        }
        val usual = fitting.filter { it.rate.roundToInt() <= USUAL_MAX_RATE }
        val rate = usual.maxOfOrNull { it.rate.roundToInt() }
            ?: fitting.minOfOrNull { it.rate.roundToInt() }
            ?: return null
        return fitting.filter { it.rate.roundToInt() == rate }.minByOrNull { mismatch(it.rate, fps) }
    }
}

/**
 * The real frame rate, from the times of the frames shown. Live channels (MPEG-TS) don't declare
 * one. Averages the gaps close to the median: dropped frames are left out, and times rounded to
 * whole milliseconds (MKV) even out. Written by the playback thread.
 */
internal class FrameRateMeter {
    private val gapsUs = ArrayList<Long>(FRAMES)
    private var lastUs = -1L

    @Volatile
    var fps: Float? = null
        private set

    fun onFrame(presentationTimeUs: Long) {
        if (fps != null) return
        val gap = presentationTimeUs - lastUs
        val isFirst = lastUs < 0L
        lastUs = presentationTimeUs
        if (isFirst || gap !in 1L..MAX_GAP_US) return
        gapsUs += gap
        if (gapsUs.size == FRAMES) {
            val median = gapsUs.sorted()[FRAMES / 2]
            val usual = gapsUs.filter { abs(it - median) <= median / 4 }
            fps = 1_000_000f * usual.size / usual.sum()
        }
    }

    private companion object {
        const val FRAMES = 61
        const val MAX_GAP_US = 200_000L
    }
}

/** Quick zapping passes through channels: only one that stays on is worth switching the TV for. */
private const val SETTLE_MS = 4_000L

/**
 * Switches the TV to a refresh rate that fits the stream, at most once per [streamUrl], and gives
 * the TV its own mode back when the player closes.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun MatchTvRefreshRate(enabled: Boolean, player: ExoPlayer, window: Window?, view: View, streamUrl: String, isZapping: Boolean) {
    if (!enabled || window == null) return
    DisposableEffect(window) {
        val before = window.attributes.preferredDisplayModeId
        onDispose { window.setDisplayMode(before) }
    }
    var switchedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(player, streamUrl, isZapping) {
        if (isZapping || switchedFor == streamUrl) return@LaunchedEffect
        delay(SETTLE_MS)
        val meter = FrameRateMeter()
        val listener = VideoFrameMetadataListener { presentationTimeUs, _, _, _ -> meter.onFrame(presentationTimeUs) }
        player.setVideoFrameMetadataListener(listener)
        val fps = try {
            while (meter.fps == null) delay(500L)
            meter.fps ?: return@LaunchedEffect
        } finally {
            player.clearVideoFrameMetadataListener(listener)
        }
        val display = view.display ?: return@LaunchedEffect
        val current = display.mode
        val target = RefreshRateMatch.pick(
            current = RefreshMode(current.modeId, current.physicalWidth, current.physicalHeight, current.refreshRate),
            modes = display.supportedModes.map { RefreshMode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) },
            fps = fps
        ) ?: return@LaunchedEffect
        switchedFor = streamUrl
        window.setDisplayMode(target.id)
    }
}

private fun Window.setDisplayMode(modeId: Int) {
    if (attributes.preferredDisplayModeId == modeId) return
    attributes = attributes.apply { preferredDisplayModeId = modeId }
}

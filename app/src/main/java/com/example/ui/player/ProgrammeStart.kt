package com.example.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.cloud.MediaContentType
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.EpgNowNext
import com.example.viewmodel.PlaybackRequest
import kotlinx.coroutines.delay

/**
 * What is on now and next on the channel being watched. Looked up again when a programme ends,
 * so a player left open for hours keeps up with the guide (nothing else recomposes it then).
 */
@Composable
internal fun rememberNowNext(request: PlaybackRequest, findNowNext: (String) -> EpgNowNext): EpgNowNext {
    var changedAtMs by remember { mutableLongStateOf(0L) }
    // derivedStateOf: findNowNext stays the same object when the guide changes and reads the
    // guide's state when called, so a guide that loads later must be noticed through that read.
    val nowNext by remember(request, findNowNext, changedAtMs) {
        derivedStateOf { nowNextFor(request, findNowNext) }
    }
    LaunchedEffect(nowNext) {
        val changeAt = nowNext.nextChangeMs() ?: return@LaunchedEffect
        while (true) {
            val left = changeAt - System.currentTimeMillis()
            if (left <= 0L) break
            // In steps, so a corrected device clock is noticed.
            delay(left.coerceAtMost(30_000L))
        }
        changedAtMs = System.currentTimeMillis()
    }
    return nowNext
}

/** By stream id first, then by the channel's guide id. A film's id can equal a channel's, so films have none. */
internal fun nowNextFor(request: PlaybackRequest, findNowNext: (String) -> EpgNowNext): EpgNowNext {
    if (request.contentType != MediaContentType.LIVE) return EpgNowNext(null, null)
    val byStream = findNowNext(request.itemKey)
    if (byStream.current != null || byStream.next != null || request.epgChannelId.isBlank()) return byStream
    return findNowNext(request.epgChannelId)
}

/** When this now/next stops being right: the current programme ends, or the next one starts after a gap. */
internal fun EpgNowNext.nextChangeMs(): Long? = current?.endTimeMs ?: next?.startTimeMs

/**
 * Decides when to say that a new programme started on the channel being watched: only for a
 * programme that follows one already seen on this channel and really started just now. Opening a
 * channel, or a guide reload that renames or moves the programme that is on, says nothing.
 */
internal class ProgrammeStartTracker {
    private var channelKey: String? = null
    private var last: CachedEpgEntity? = null

    /** The title to announce, or null. */
    fun onGuide(channel: String, current: CachedEpgEntity?, nowMs: Long): String? {
        if (channel != channelKey) {
            channelKey = channel
            last = current
            return null
        }
        if (current == null) return null // a gap in the guide, or a reload in progress
        val previous = last
        // An older programme (the guide was corrected backwards) must not be announced over again later.
        if (previous != null && current.startTimeMs <= previous.startTimeMs) return null
        last = current
        val justStarted = nowMs - current.startTimeMs in 0L..JUST_STARTED_MS
        return current.title.takeIf {
            previous != null && justStarted && it.isNotBlank() && it.trim() != previous.title.trim()
        }
    }

    private companion object {
        const val JUST_STARTED_MS = 3 * 60_000L
    }
}

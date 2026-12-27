package com.example.viewmodel

import com.example.data.football.FootballFixture
import com.example.data.football.RecapClip
import com.example.data.football.RecapMoment
import com.example.data.football.RecapSource
import com.example.data.local.CachedChannelEntity
import java.util.TimeZone

/** Where "מה פספסתי?" lands after its last clip. */
sealed interface RecapEnding {
    /** The match is on now: the live channel. */
    data object Live : RecapEnding
    /** A trial on a finished match, as if it were on now: the archive from [atMs]. */
    data class JoinAt(val atMs: Long) : RecapEnding
    /** The whole match was shown: a closing card. */
    data object Card : RecapEnding
}

data class RecapPlayback(
    /** One per started recap; marking a moment keeps it. */
    val id: Long,
    val fixture: FootballFixture,
    val channel: CachedChannelEntity,
    val playlistId: String,
    val serverTimeZone: TimeZone?,
    val moments: List<RecapMoment>,
    /** Moments after this are left out: now, or the minute a trial pretends it is. */
    val untilMs: Long,
    val kickoffAtMs: Long,
    /** The left end of the timeline. */
    val timelineEndMs: Long,
    val clips: List<RecapClip>,
    val ending: RecapEnding,
    /** The channel's broadcast delay is known, so the clips are cut close. */
    val measured: Boolean,
    /** For a source with match minutes only: how far each half was found to be from the reckoned time. */
    val halfShifts: Map<Int, Long> = emptyMap(),
    /** What [moments] were before [halfShifts], in the same order; empty when their times are real. */
    val guessed: RecapSource = RecapSource(),
    /** What the viewer already saw live, see [keyOf]: gets no clip. */
    val watched: Set<Pair<Int, String>> = emptySet()
) {
    fun notWatched(from: List<RecapMoment>): List<RecapMoment> = from.filter { keyOf(it) !in watched }

    companion object {
        /** The same moment in every answer of the source, whatever time it is reckoned to be. */
        fun keyOf(moment: RecapMoment): Pair<Int, String> = moment.half to moment.minute
    }
}

/** What reading the match clock in a frame led to. */
sealed interface RecapClockResult {
    /** The clip, now cut close to its moment. */
    data class Moved(val clip: RecapClip) : RecapClockResult
    data object TryAnother : RecapClockResult
    data object GiveUp : RecapClockResult
}

/** How one clip went, for judging the trial on a real provider and a real TV stick. */
data class RecapClipResult(val minute: String, val loadMs: Long?, val marked: Boolean = false)

internal object RecapReport {
    fun averageLoadSeconds(results: List<RecapClipResult>): String? =
        results.mapNotNull { it.loadMs }.takeIf { it.isNotEmpty() }?.average()
            ?.let { String.format(java.util.Locale.US, "%.1f", it / 1000.0) }

    fun summary(results: List<RecapClipResult>): String {
        val played = results.count { it.loadMs != null }
        val load = averageLoadSeconds(results) ?: return "אף רגע לא נטען מהארכיון של הספק."
        val failed = (results.size - played).takeIf { it > 0 }?.let { ", $it לא נטענו" }.orEmpty()
        return "הוצגו $played רגעים$failed. זמן טעינה ממוצע: $load שניות."
    }
}

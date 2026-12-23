package com.example.data.football

import org.json.JSONObject
import java.util.Locale

/** A big moment of a match and the real time it happened (ESPN's "wallclock"). */
data class RecapMoment(val minute: String, val atMs: Long)

/** The moments of a match with real times, oldest first, and when its halves really began. */
data class RecapSource(
    val moments: List<RecapMoment> = emptyList(),
    val kickoffAtMs: Long = 0L,
    val secondHalfAtMs: Long = 0L
)

/**
 * One stretch of a channel's archive: loaded from [archiveStartMs] (a whole minute, all that the
 * provider's links can say), watched from [startMs] to [endMs].
 */
data class RecapClip(
    val minute: String,
    val eventAtMs: Long,
    val archiveStartMs: Long,
    val startMs: Long,
    val endMs: Long,
    /** The last moment in the clip; later than [eventAtMs] when several were joined. */
    val lastEventAtMs: Long = eventAtMs
) {
    /** One moment only: a press on it tells the channel's delay. With two, which one was meant is unknown. */
    val canMeasure: Boolean get() = lastEventAtMs - eventAtMs <= 5_000L

    /** Where the viewing starts inside the loaded stream, when the stream can be seeked. */
    val skipMs: Long get() = startMs - archiveStartMs
    val endPositionMs: Long get() = endMs - archiveStartMs
    /** With room to go on after the clip's end, when the goal was not in it. */
    val archiveMinutes: Int get() = ((endPositionMs + MatchRecap.GO_ON_MS + MatchRecap.MINUTE - 1) / MatchRecap.MINUTE).toInt() + 1
}

/**
 * "מה פספסתי?": turns the goals, red cards and penalties of a match into short clips of the
 * provider's archive. Pure logic.
 *
 * A clip shows the build-up, the goal, the celebration and the replays. A broadcast runs behind the
 * pitch, by a delay that differs between channels: the clips are wide enough for the usual delays,
 * and start closer to the goal on a channel whose delay the viewer marked.
 */
object MatchRecap {
    const val MINUTE = 60_000L
    /** How much longer a clip plays when the viewer has not seen the goal yet. */
    const val GO_ON_MS = 120_000L

    /** Moments this close are one story (a saved penalty and its rebound): one clip. */
    private const val MERGE_MS = 100_000L

    /** The source's clock can be some seconds late too, so the goal may come early in the clip. */
    private const val LEAD_MS = 30_000L
    /** Replays come after the celebration, about a minute after the goal. */
    private const val TAIL_MS = 80_000L
    private const val UNMEASURED_LEAD_MS = 30_000L
    private const val UNMEASURED_TAIL_MS = 115_000L
    /** A fresh clip may be cut short, but not before the goal itself was surely seen. */
    private const val MIN_TAIL_MS = 20_000L
    private const val UNMEASURED_MIN_TAIL_MS = 45_000L
    private const val WIDE_LEAD_MS = 60_000L
    private const val WIDE_TAIL_MS = 180_000L

    /** Archives are written with a lag; a clip that ends later than this before now may be missing. */
    private const val ARCHIVE_LAG_MS = 60_000L

    /** From seeing the goal to pressing the button. */
    private const val REACTION_MS = 1_500L

    /** A broadcast can't run ahead of the pitch; a little below zero is the source's clock. */
    private val DELAY_RANGE_MS = -5_000L..240_000L

    fun parse(root: JSONObject, kickoffMs: Long): RecapSource {
        val events = root.optJSONArray("keyEvents") ?: return RecapSource()
        val moments = ArrayList<RecapMoment>()
        var kickoffAt = 0L
        var secondHalfAt = 0L
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val at = parseTime(ev.optString("wallclock"))
            // A wrong time would play a random piece of the channel.
            if (at <= 0L || (kickoffMs > 0L && at !in (kickoffMs - 15 * MINUTE)..(kickoffMs + 240 * MINUTE))) continue
            val type = ev.optJSONObject("type")?.optString("type").orEmpty().lowercase(Locale.ROOT)
            when {
                type == "kickoff" -> if (kickoffAt == 0L) kickoffAt = at
                type == "start-2nd-half" -> secondHalfAt = at
                ev.optBoolean("shootout", false) -> Unit
                isBigMoment(type, ev.optBoolean("scoringPlay", false)) -> moments += RecapMoment(
                    ev.optJSONObject("clock")?.optString("displayValue").orEmpty().replace("'", ""), at
                )
            }
        }
        return RecapSource(moments.sortedBy { it.atMs }, kickoffAt, secondHalfAt)
    }

    private fun isBigMoment(type: String, scoring: Boolean): Boolean =
        scoring || type.startsWith("goal") || type.contains("own-goal") ||
            type.startsWith("penalty---") || type.contains("red-card")

    private val timeFormats = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm'Z'")

    private fun parseTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        for (pattern in timeFormats) {
            val format = java.text.SimpleDateFormat(pattern, Locale.US)
            format.timeZone = java.util.TimeZone.getTimeZone("UTC")
            format.isLenient = false
            runCatching { format.parse(raw)?.time }.getOrNull()?.let { return it }
        }
        return 0L
    }

    /** When match minute [minute] of the second half was really played; 0 when the source doesn't tell. */
    fun realTimeOfMinute(source: RecapSource, minute: Int): Long =
        if (source.secondHalfAtMs <= 0L) 0L else source.secondHalfAtMs + (minute - 45) * MINUTE

    /** About when a finished match ended, for the length of its timeline. */
    fun endOfMatch(source: RecapSource): Long = maxOf(
        if (source.secondHalfAtMs > 0L) source.secondHalfAtMs + 50 * MINUTE else source.kickoffAtMs + 112 * MINUTE,
        source.moments.lastOrNull()?.atMs ?: 0L
    )

    /**
     * The clips of [moments] up to [untilMs] (now, or the minute a trial run pretends it is).
     * [delayMs]: the channel's measured broadcast delay, null when it was never measured.
     */
    fun clips(moments: List<RecapMoment>, untilMs: Long, nowMs: Long, delayMs: Long?): List<RecapClip> {
        val groups = ArrayList<MutableList<RecapMoment>>()
        for (m in moments.filter { it.atMs <= untilMs }.sortedBy { it.atMs }) {
            val last = groups.lastOrNull()
            if (last != null && m.atMs - last.last().atMs <= MERGE_MS) last += m else groups += mutableListOf(m)
        }
        val archivedUntil = nowMs - ARCHIVE_LAG_MS
        val minTail = if (delayMs == null) UNMEASURED_MIN_TAIL_MS else delayMs + MIN_TAIL_MS
        return groups
            .filter { it.last().atMs + minTail <= archivedUntil }
            .map { g ->
                if (delayMs == null) clip(g.first(), g.last().atMs, 0L, UNMEASURED_LEAD_MS, UNMEASURED_TAIL_MS)
                else clip(g.first(), g.last().atMs, delayMs, LEAD_MS, TAIL_MS)
            }
            .map { it.copy(endMs = minOf(it.endMs, archivedUntil)) }
    }

    /** The same moment with a lot of room around it, for when it was not in the clip. */
    fun widened(clip: RecapClip, nowMs: Long): RecapClip {
        val wide = clip(RecapMoment(clip.minute, clip.eventAtMs), clip.lastEventAtMs, 0L, WIDE_LEAD_MS, WIDE_TAIL_MS)
        return wide.copy(endMs = minOf(wide.endMs, nowMs - ARCHIVE_LAG_MS).coerceAtLeast(clip.endMs))
    }

    private fun clip(m: RecapMoment, lastAtMs: Long, delayMs: Long, leadMs: Long, tailMs: Long): RecapClip {
        val start = m.atMs + delayMs - leadMs
        return RecapClip(m.minute, m.atMs, Math.floorDiv(start, MINUTE) * MINUTE, start, lastAtMs + delayMs + tailMs, lastAtMs)
    }

    /** The channel's delay when the viewer sees the moment at [positionMs] of [clip]; null when it can't be right. */
    fun measuredDelay(clip: RecapClip, positionMs: Long): Long? =
        (clip.archiveStartMs + positionMs - REACTION_MS - clip.eventAtMs)
            .takeIf { clip.canMeasure && it in DELAY_RANGE_MS }
}

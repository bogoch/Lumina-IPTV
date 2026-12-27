package com.example.data.football

import org.json.JSONObject
import java.util.Locale

/** Where the time of a moment comes from. It decides how much room its clip needs. */
enum class RecapTiming {
    /** The real time on the pitch (ESPN's "wallclock"). */
    PITCH,

    /** Only the match minute is known; the time is reckoned from the scheduled kickoff. */
    GUESSED,

    /** The match minute, and when that half began on the channel itself: its delay is already in. */
    ON_AIR
}

/** A big moment of a match and when it happened. [half] is 0 when the time doesn't depend on it. */
data class RecapMoment(
    val minute: String,
    val atMs: Long,
    val half: Int = 0,
    val timing: RecapTiming = RecapTiming.PITCH
)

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
    val lastEventAtMs: Long = eventAtMs,
    val half: Int = 0,
    val timing: RecapTiming = RecapTiming.PITCH
) {
    /** One moment only: a press on it tells the channel's delay. With two, which one was meant is unknown. */
    val canMeasure: Boolean get() = lastEventAtMs - eventAtMs <= 5_000L

    /** Where the viewing starts inside the loaded stream. */
    val skipMs: Long get() = startMs - archiveStartMs

    /** [moved] played from the stream that was loaded for this clip, or null when it is not all in it. */
    fun withRoomFor(moved: RecapClip): RecapClip? = moved.copy(archiveStartMs = archiveStartMs)
        .takeIf { moved.startMs >= archiveStartMs && it.endPositionMs <= archiveMinutes * MatchRecap.MINUTE }

    /** The same clip watched from [atMs] on, loaded from the whole minute before it. */
    fun watchedFrom(atMs: Long, untilMs: Long = endMs): RecapClip =
        copy(archiveStartMs = Math.floorDiv(atMs, MatchRecap.MINUTE) * MatchRecap.MINUTE, startMs = atMs, endMs = untilMs)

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

    /** A match minute is a whole minute long: half a minute more on each side. */
    private const val ON_AIR_LEAD_MS = 50_000L
    private const val ON_AIR_TAIL_MS = 110_000L

    /**
     * Measured on 164 matches: kickoff is usually 50 s late, and the second half begins about 65
     * minutes after the scheduled time, give or take minutes. So its clips need a lot more room.
     */
    private const val USUAL_KICKOFF_LATE_MS = 50_000L
    private const val USUAL_SECOND_HALF_MS = 65 * MINUTE
    /** The two halves of extra time, measured on 49 matches. They vary by minutes, like the second half. */
    private const val USUAL_EXTRA_TIME_MS = 120 * MINUTE
    private const val USUAL_EXTRA_TIME_2_MS = 139 * MINUTE + MINUTE / 2
    private fun guessedLeadMs(half: Int) = if (half == 1) 70_000L else 110_000L
    private fun guessedTailMs(half: Int) = if (half == 1) 180_000L else 240_000L

    /** The match clock when each half begins, and the one it is meant to end at. 3 and 4 are extra time. */
    private val HALF_MINUTES = mapOf(1 to 0..45, 2 to 45..90, 3 to 90..105, 4 to 105..120)

    /** When [half] began, as [fromMinutes] reckoned it. */
    private fun reckonedStart(guessed: RecapSource, half: Int): Long = when (half) {
        1 -> guessed.kickoffAtMs
        2 -> guessed.secondHalfAtMs
        else -> guessed.kickoffAtMs - USUAL_KICKOFF_LATE_MS + if (half == 3) USUAL_EXTRA_TIME_MS else USUAL_EXTRA_TIME_2_MS
    }

    /** Archives are written with a lag; a clip that ends later than this before now may be missing. */
    private const val ARCHIVE_LAG_MS = 60_000L

    /** From seeing the goal to pressing the button. */
    private const val REACTION_MS = 1_500L

    /** A broadcast can't run ahead of the pitch; a little below zero is the source's clock. */
    private val DELAY_RANGE_MS = -5_000L..240_000L
    private val SHIFT_RANGE_MS = -10 * MINUTE..15 * MINUTE

    /** Whether the source of [fixture] tells when its goals were. */
    fun hasMoments(fixture: FootballFixture): Boolean = !fixture.eventId.startsWith(TheSportsDb.ID_PREFIX)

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

    /**
     * For a source that tells only the match minute ("23", "45+2"), like the Israeli league's.
     * A goal of extra time is at "100"; "90+6" is still the second half.
     */
    fun fromMinutes(minutes: List<String>, kickoffMs: Long): RecapSource {
        if (kickoffMs <= 0L) return RecapSource()
        val source = RecapSource(emptyList(), kickoffMs + USUAL_KICKOFF_LATE_MS, kickoffMs + USUAL_SECOND_HALF_MS)
        val moments = minutes.mapNotNull { raw ->
            val clean = raw.replace("'", "").replace(" ", "")
            val parts = clean.split('+').map { it.toIntOrNull() ?: return@mapNotNull null }
            val base = parts.first()
            if (base < 1 || parts.size > 2) return@mapNotNull null
            val half = HALF_MINUTES.entries.firstOrNull { base <= it.value.last }?.key ?: return@mapNotNull null
            // Goals of "the 23rd minute" fall between 22:00 and 23:00.
            val intoHalfMs = (parts.sum() - HALF_MINUTES.getValue(half).first) * MINUTE - MINUTE / 2
            RecapMoment(clean, reckonedStart(source, half) + intoHalfMs, half, RecapTiming.GUESSED)
        }
        // By half first: 45+6 comes before 46, whatever the reckoned times say.
        return source.copy(moments = moments.sortedWith(compareBy({ it.half }, { it.atMs })))
    }

    /** How far to move what [fromMinutes] reckoned for [half]. A half that began late makes the next ones late too. */
    fun shiftOf(shifts: Map<Int, Long>, half: Int): Long = (half downTo 1).firstNotNullOfOrNull { shifts[it] } ?: 0L

    /** [source] with each half of [shifts] moved to when it was on the channel. */
    fun onAir(source: RecapSource, shifts: Map<Int, Long>): RecapSource = source.copy(
        moments = source.moments.map { m ->
            if (m.timing != RecapTiming.GUESSED) m
            else m.copy(
                atMs = m.atMs + shiftOf(shifts, m.half),
                timing = if (m.half in shifts) RecapTiming.ON_AIR else RecapTiming.GUESSED
            )
        },
        kickoffAtMs = source.kickoffAtMs + shiftOf(shifts, 1),
        secondHalfAtMs = source.secondHalfAtMs + shiftOf(shifts, 2)
    )

    /**
     * How far off [clip]'s half was, when the viewer sees the moment at [positionMs]; null when that
     * can't be right. Counts from where the clip is now, on top of [shiftOf].
     */
    fun measuredShift(clip: RecapClip, positionMs: Long): Long? =
        (clip.archiveStartMs + positionMs - REACTION_MS - clip.eventAtMs)
            .takeIf { clip.canMeasure && clip.timing != RecapTiming.PITCH && it in SHIFT_RANGE_MS }

    /**
     * The shift of [half] when the channel showed [clock] at [atMs]; null when that clock can't be used.
     * [guessed] is the source as [fromMinutes] gave it.
     */
    fun shiftFromClock(guessed: RecapSource, half: Int, clock: MatchClock, atMs: Long): Long? {
        val minutes = HALF_MINUTES[half] ?: return null
        val halfBeginsAt = minutes.first
        // The Israeli channels stop the clock at 45:00 and 90:00 and run a small one for the added time.
        val isStopped = clock.seconds == 0 && HALF_MINUTES.values.any { it.last == clock.minutes }
        if (isStopped && (clock.addedSeconds == 0 || clock.minutes != minutes.last)) return null
        val addedSeconds = if (isStopped) clock.addedSeconds else 0
        if (clock.minutes !in halfBeginsAt..(minutes.last + 15)) return null
        val began = atMs - ((clock.minutes - halfBeginsAt) * 60L + clock.seconds + addedSeconds) * 1_000L
        return (began - reckonedStart(guessed, half)).takeIf { it in SHIFT_RANGE_MS }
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
        for (m in moments.filter { it.atMs <= untilMs }.sortedWith(compareBy({ it.half }, { it.atMs }))) {
            val last = groups.lastOrNull()
            if (last != null && m.half == last.last().half && m.atMs - last.last().atMs <= MERGE_MS) last += m else groups += mutableListOf(m)
        }
        val archivedUntil = nowMs - ARCHIVE_LAG_MS
        return groups
            .filter { it.last().atMs + minTailMs(it.last(), delayMs) <= archivedUntil }
            .map { clipOf(it.first(), it.last().atMs, delayMs) }
            .map { it.copy(endMs = minOf(it.endMs, archivedUntil)) }
    }

    private fun minTailMs(last: RecapMoment, delayMs: Long?): Long = when {
        last.timing == RecapTiming.ON_AIR -> MIN_TAIL_MS + MINUTE / 2
        last.timing == RecapTiming.GUESSED || delayMs == null -> UNMEASURED_MIN_TAIL_MS
        else -> delayMs + MIN_TAIL_MS
    }

    private fun clipOf(first: RecapMoment, lastAtMs: Long, delayMs: Long?): RecapClip = when {
        first.timing == RecapTiming.ON_AIR -> clip(first, lastAtMs, 0L, ON_AIR_LEAD_MS, ON_AIR_TAIL_MS)
        first.timing == RecapTiming.GUESSED ->
            clip(first, lastAtMs, 0L, guessedLeadMs(first.half), guessedTailMs(first.half))
        delayMs == null -> clip(first, lastAtMs, 0L, UNMEASURED_LEAD_MS, UNMEASURED_TAIL_MS)
        else -> clip(first, lastAtMs, delayMs, LEAD_MS, TAIL_MS)
    }

    /** [clip] itself after its half was moved by [shiftMs]. */
    fun shifted(clip: RecapClip, shiftMs: Long): RecapClip =
        clipOf(RecapMoment(clip.minute, clip.eventAtMs + shiftMs, clip.half, RecapTiming.ON_AIR), clip.lastEventAtMs + shiftMs, null)

    /** The same moment with a lot of room around it, for when it was not in the clip. */
    fun widened(clip: RecapClip, nowMs: Long): RecapClip {
        // A guessed clip already begins early: only going further back helps.
        val lead = if (clip.timing == RecapTiming.PITCH) WIDE_LEAD_MS else clip.eventAtMs - clip.startMs + 2 * MINUTE
        val wide = clip(
            RecapMoment(clip.minute, clip.eventAtMs, clip.half, clip.timing), clip.lastEventAtMs, 0L,
            lead, WIDE_TAIL_MS
        )
        return wide.copy(endMs = minOf(wide.endMs, nowMs - ARCHIVE_LAG_MS).coerceAtLeast(clip.endMs))
    }

    private fun clip(m: RecapMoment, lastAtMs: Long, delayMs: Long, leadMs: Long, tailMs: Long): RecapClip {
        val start = m.atMs + delayMs - leadMs
        return RecapClip(m.minute, m.atMs, Math.floorDiv(start, MINUTE) * MINUTE, start, lastAtMs + delayMs + tailMs, lastAtMs, m.half, m.timing)
    }

    /** The channel's delay when the viewer sees the moment at [positionMs] of [clip]; null when it can't be right. */
    fun measuredDelay(clip: RecapClip, positionMs: Long): Long? =
        (clip.archiveStartMs + positionMs - REACTION_MS - clip.eventAtMs)
            .takeIf { clip.canMeasure && it in DELAY_RANGE_MS }
}

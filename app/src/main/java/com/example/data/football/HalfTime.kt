package com.example.data.football

import com.example.data.local.CachedEpgEntity
import java.util.Locale

/**
 * Half-time of the match on screen: reading it from the source without guessing, knowing roughly
 * when it began, and being sure that this is the match the channel shows. Pure logic.
 */
object HalfTime {
    private const val MINUTE = 60_000L

    /** Kickoff to half-time: 45 minutes and a little stoppage. */
    private const val FIRST_HALF_MS = 47 * MINUTE

    /** A break first seen in the middle is never taken for older than this (kickoff may have been late). */
    private const val MAX_GUESSED_AGE_MS = 10 * MINUTE

    /** Both teams named in the programme airing now (100), or in a slot the match has just overrun (80). */
    private const val CONFIRMED_SCORE = 80

    private val halfTimeWords = Regex("""\bht\b|\bhalf[ -]?time\b""")

    /** "HT" / "Halftime" as words. A plain contains("ht") also found it in "Lights", and "half" in "2nd Half". */
    fun isHalfTimeText(shortDetail: String): Boolean =
        halfTimeWords.containsMatchIn(shortDetail.lowercase(Locale.ROOT))

    /** ESPN's status name decides; the text only when there is no name. Not the break in extra time. */
    fun isEspnHalfTime(statusName: String, shortDetail: String): Boolean =
        if (statusName.isNotBlank()) statusName.equals("STATUS_HALFTIME", ignoreCase = true)
        else shortDetail.trim().lowercase(Locale.ROOT) in setOf("ht", "halftime", "half-time", "half time")

    /**
     * Only ESPN is read live in the background. Highlightly may not be called there (what we have
     * of it can be an old cached answer), and TheSportsDB's free tier has no live status.
     */
    fun hasLiveStatus(fixture: FootballFixture): Boolean =
        !fixture.eventId.startsWith(Highlightly.ID_PREFIX) && !fixture.eventId.startsWith(TheSportsDb.ID_PREFIX)

    /**
     * The match in [fixtures] that is at half-time and is surely the one on the channel: the guide
     * names both teams now, or the viewer chose it ([chosenEventId]) and the guide shows no other.
     */
    fun confirmedOnChannel(
        fixtures: List<FootballFixture>,
        programs: List<CachedEpgEntity>,
        channelName: String,
        chosenEventId: String?,
        nowMs: Long
    ): FootballFixture? {
        val atBreak = fixtures.filter { it.isHalfTime && hasLiveStatus(it) }
        if (atBreak.isEmpty()) return null
        MatchDetection.rank(atBreak, programs, channelName, nowMs)
            .firstOrNull { it.bothTeams && it.score >= CONFIRMED_SCORE }
            ?.let { return it.fixture }
        val chosen = atBreak.firstOrNull { it.eventId == chosenEventId } ?: return null
        val shown = MatchDetection.detect(fixtures.filter { it.isLive }, programs, channelName, nowMs)
        return chosen.takeIf { shown == null || shown.eventId == chosen.eventId }
    }

    /** How long half-time has lasted when we did not see it begin, from the kickoff time. */
    internal fun guessedAgeMs(kickoffMs: Long, nowMs: Long): Long =
        if (kickoffMs <= 0L) 0L else (nowMs - kickoffMs - FIRST_HALF_MS).coerceIn(0L, MAX_GUESSED_AGE_MS)
}

/**
 * Follows the matches from one score reading to the next, to know when half-time began. Times are
 * on the caller's monotonic clock; [read] also needs the wall clock, to compare with the kickoff.
 */
class HalfTimeTracker {
    private val playing = HashSet<String>()
    private val startedAt = HashMap<String, Long>()

    fun read(fixtures: List<FootballFixture>, clockMs: Long, wallMs: Long) {
        for (fx in fixtures) {
            if (!HalfTime.hasLiveStatus(fx)) continue
            when {
                fx.isHalfTime -> startedAt.getOrPut(fx.eventId) {
                    if (fx.eventId in playing) clockMs else clockMs - HalfTime.guessedAgeMs(fx.kickoffMs, wallMs)
                }
                fx.isLive -> {
                    playing += fx.eventId
                    startedAt -= fx.eventId
                }
                else -> {
                    playing -= fx.eventId
                    startedAt -= fx.eventId
                }
            }
        }
    }

    /** When half-time of [eventId] began; null when it is not at half-time. */
    fun startedAtMs(eventId: String): Long? = startedAt[eventId]
}

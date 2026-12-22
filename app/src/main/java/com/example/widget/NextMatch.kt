package com.example.widget

import com.example.data.football.FootballDirectory
import com.example.data.football.FootballFixture
import com.example.data.football.MatchStatusState
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import java.util.Calendar
import java.util.TimeZone

/** What the home-screen widget keeps of a followed team's match. No score: the widget never shows one. */
data class WidgetMatch(
    val eventId: String,
    /** Source names, to drop the match when its team is no longer followed. */
    val homeTeam: String,
    val awayTeam: String,
    val homeName: String,
    val awayName: String,
    val kickoffMs: Long,
    /** The source said it is being played when the app last looked. */
    val inPlay: Boolean,
    /** Finished, postponed or cancelled: kept so an older copy doesn't bring it back. */
    val over: Boolean,
    val channel: String = ""
)

data class WidgetSnapshot(val hasTeams: Boolean, val matches: List<WidgetMatch>)

sealed interface WidgetState {
    /** The app hasn't written anything yet. */
    data object NotLoaded : WidgetState
    data object NoTeam : WidgetState
    data object NoMatch : WidgetState
    data class Live(val match: WidgetMatch) : WidgetState
    data class Upcoming(val match: WidgetMatch) : WidgetState
}

/** Which match the widget shows, and when that answer next changes. Pure, so it is unit tested. */
object NextMatch {
    /** 90 minutes, the break and stoppage time: after this an unfinished-looking match is taken as over. */
    private const val PLAY_MS = 135L * 60_000L
    /** While the source still says "in play": extra time and penalties. */
    private const val LONG_PLAY_MS = 180L * 60_000L
    private const val MAX_STORED = 30

    private fun endMs(m: WidgetMatch): Long = m.kickoffMs + if (m.inPlay) LONG_PLAY_MS else PLAY_MS

    fun pick(snapshot: WidgetSnapshot?, nowMs: Long): WidgetState {
        if (snapshot == null) return WidgetState.NotLoaded
        if (!snapshot.hasTeams) return WidgetState.NoTeam
        val open = snapshot.matches.filter { !it.over && nowMs < endMs(it) }.sortedBy { it.kickoffMs }
        open.firstOrNull { it.kickoffMs <= nowMs }?.let { return WidgetState.Live(it) }
        return open.firstOrNull()?.let { WidgetState.Upcoming(it) } ?: WidgetState.NoMatch
    }

    /**
     * The stored matches after the app has [loaded] some days' fixtures. A day that wasn't loaded
     * (or a failed load) takes nothing away; old matches and unfollowed teams drop out.
     * [channels] maps eventId to the channel found in the guide.
     */
    fun merge(
        old: List<WidgetMatch>,
        loaded: List<FootballFixture>,
        followedTeams: Set<String>,
        channels: Map<String, String>,
        nowMs: Long
    ): WidgetSnapshot {
        val byId = LinkedHashMap<String, WidgetMatch>()
        old.forEach { byId[it.eventId] = it }
        loaded.forEach { fx ->
            byId[fx.eventId] = WidgetMatch(
                eventId = fx.eventId,
                homeTeam = fx.homeTeam,
                awayTeam = fx.awayTeam,
                homeName = fx.homeNameHe,
                awayName = fx.awayNameHe,
                kickoffMs = fx.kickoffMs,
                inPlay = fx.statusState == MatchStatusState.IN,
                over = fx.isFinished || fx.calledOff,
                channel = channels[fx.eventId] ?: byId[fx.eventId]?.channel.orEmpty()
            )
        }
        val kept = byId.values
            .filter { nowMs < it.kickoffMs + LONG_PLAY_MS && isFollowed(it, followedTeams) }
            .sortedBy { it.kickoffMs }
            .take(MAX_STORED)
        return WidgetSnapshot(followedTeams.isNotEmpty(), kept)
    }

    private fun isFollowed(m: WidgetMatch, teams: Set<String>): Boolean =
        FootballDirectory.matchesFollowedTeam(
            FootballFixture(
                eventId = m.eventId, leagueSlug = "", leagueNameHe = "", homeTeam = m.homeTeam,
                awayTeam = m.awayTeam, homeLogo = "", awayLogo = "", homeScore = "", awayScore = "",
                statusState = MatchStatusState.PRE, statusDetail = "", kickoffMs = m.kickoffMs
            ),
            teams
        )

    /**
     * The next moment the widget's text changes without new data: a kickoff, the end of a match,
     * or midnight ("מחר" becomes "היום"). Null when nothing is coming.
     */
    fun nextChangeMs(snapshot: WidgetSnapshot?, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Long? =
        when (val state = pick(snapshot, nowMs)) {
            is WidgetState.Live -> endMs(state.match)
            is WidgetState.Upcoming -> minOf(state.match.kickoffMs, startOfDay(nowMs, zone, 1))
            else -> null
        }

    private fun startOfDay(ms: Long, zone: TimeZone, daysLater: Int): Long =
        Calendar.getInstance(zone).apply {
            timeInMillis = ms
            add(Calendar.DAY_OF_YEAR, daysLater)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private val dayNames = listOf("ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת")

    /** "היום", "מחר" or "יום שלישי 24.12". */
    fun dayText(kickoffMs: Long, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val day = startOfDay(kickoffMs, zone, 0)
        if (day == startOfDay(nowMs, zone, 0)) return "היום"
        if (day == startOfDay(nowMs, zone, 1)) return "מחר"
        val c = Calendar.getInstance(zone).apply { timeInMillis = kickoffMs }
        val name = dayNames[c.get(Calendar.DAY_OF_WEEK) - 1]
        val prefix = if (name == "שבת") name else "יום $name"
        return "$prefix ${c.get(Calendar.DAY_OF_MONTH)}.${c.get(Calendar.MONTH) + 1}"
    }

    fun timeText(ms: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(zone).apply { timeInMillis = ms }
        return "%02d:%02d".format(java.util.Locale.ROOT, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }
}

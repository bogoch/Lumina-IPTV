package com.example.data.football

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Fixtures from TheSportsDB (free public key, no sign-up) for leagues ESPN no longer updates.
 * The free tier has fixtures, kickoff times, badges and final scores, but no live minute,
 * stats or lineups.
 */
object TheSportsDb {
    /** TheSportsDB's public free key. */
    const val FREE_KEY = "123"

    /** Prefix for event ids, so they never clash with ESPN ids. */
    const val ID_PREFIX = "tsdb_"

    /** Our league slug to TheSportsDB league id. */
    val leagueIds: Map<String, String> = mapOf(
        "isr.1" to "4644",
        "isr.2" to "4966"
    )

    private const val MATCH_LENGTH_MS = 115L * 60_000L

    private val finishedStatuses = setOf("FT", "AET", "PEN", "AP", "MATCH FINISHED", "FINISHED", "AWD", "WO")
    private val liveStatuses = setOf("1H", "2H", "HT", "ET", "BT", "P", "LIVE", "IN PLAY")
    /** Not played yet and not on time. The other [cancelledStatuses] stopped a match that had begun. */
    private val calledOffStatuses = setOf("PST", "CANC", "POSTPONED", "CANCELLED", "MATCH POSTPONED")
    private val cancelledStatuses = setOf("PST", "CANC", "ABD", "SUSP", "INT", "POSTPONED", "CANCELLED", "MATCH POSTPONED")

    internal fun parseTimestampUtc(raw: String): Long {
        if (raw.isBlank()) return 0L
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return runCatching { fmt.parse(raw.take(19))?.time ?: 0L }.getOrDefault(0L)
    }

    internal fun parseEventsDay(
        body: String,
        leagueSlug: String,
        leagueHe: String,
        tsdbLeagueId: String,
        nowMs: Long = System.currentTimeMillis(),
        includeCalledOff: Boolean = false
    ): List<FootballFixture> {
        val events = JSONObject(body).optJSONArray("events") ?: return emptyList()
        val out = ArrayList<FootballFixture>(events.length())
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            if (ev.optString("idLeague") != tsdbLeagueId) continue
            val id = ev.optString("idEvent").takeIf { it.isNotBlank() } ?: continue
            val home = ev.optString("strHomeTeam").trim()
            val away = ev.optString("strAwayTeam").trim()
            if (home.isBlank() || away.isBlank()) continue

            val kickoff = parseTimestampUtc(ev.optString("strTimestamp"))
            val status = ev.optString("strStatus").trim().uppercase(Locale.ROOT)
            val calledOff = includeCalledOff && status in calledOffStatuses
            if (status in cancelledStatuses && !calledOff) continue
            val homeScore = ev.optString("intHomeScore").takeIf { it.isNotBlank() && it != "null" }
            val awayScore = ev.optString("intAwayScore").takeIf { it.isNotBlank() && it != "null" }
            val progress = ev.optString("strProgress").takeIf { it.isNotBlank() && it != "null" }

            val state = when {
                calledOff -> MatchStatusState.POST
                status in finishedStatuses -> MatchStatusState.POST
                status in liveStatuses -> MatchStatusState.IN
                kickoff > 0L && nowMs >= kickoff + MATCH_LENGTH_MS && homeScore != null -> MatchStatusState.POST
                // The free tier has no live feed: treat the match as live during its usual window.
                kickoff > 0L && nowMs >= kickoff && nowMs < kickoff + MATCH_LENGTH_MS -> MatchStatusState.IN
                kickoff > 0L && nowMs >= kickoff + MATCH_LENGTH_MS -> MatchStatusState.POST
                else -> MatchStatusState.PRE
            }
            val detail = when (state) {
                MatchStatusState.IN -> when {
                    status == "HT" -> "מחצית"
                    progress != null -> "$progress'"
                    else -> ""
                }
                MatchStatusState.POST -> if (homeScore == null) "" else "סיום"
                MatchStatusState.PRE -> ""
            }

            out.add(
                FootballFixture(
                    eventId = ID_PREFIX + id,
                    leagueSlug = leagueSlug,
                    leagueNameHe = leagueHe,
                    homeTeam = home,
                    awayTeam = away,
                    homeLogo = ev.optString("strHomeTeamBadge").takeIf { it.startsWith("https://") }.orEmpty(),
                    awayLogo = ev.optString("strAwayTeamBadge").takeIf { it.startsWith("https://") }.orEmpty(),
                    homeScore = if (state == MatchStatusState.PRE) "" else homeScore.orEmpty(),
                    awayScore = if (state == MatchStatusState.PRE) "" else awayScore.orEmpty(),
                    statusState = state,
                    statusDetail = detail,
                    kickoffMs = kickoff,
                    venue = ev.optString("strVenue").takeIf { it != "null" }.orEmpty(),
                    calledOff = calledOff
                )
            )
        }
        return out
    }
}

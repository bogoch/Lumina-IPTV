package com.example.data.football

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** A shot from ESPN's play-by-play, in the shooting team's frame (attacking towards x = 100). */
data class MatchShot(
    val isHome: Boolean,
    /** 0 = own goal line, 100 = the goal being attacked. */
    val depth: Float,
    /** 0..100 across the pitch. */
    val width: Float,
    val outcome: ShotOutcome,
    val minute: String,
    val player: String
)

enum class ShotOutcome { GOAL, ON_TARGET, OFF_TARGET, BLOCKED, WOODWORK }

/** An attacking action used for the momentum graph. */
data class PressureEvent(val isHome: Boolean, val clockSeconds: Int, val period: Int, val weight: Float)

data class StandingRow(
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val logo: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalDiff: String,
    val points: Int
)

data class HeadToHeadMatch(
    val dateMs: Long,
    val homeTeamId: String,
    val homeName: String,
    val awayName: String,
    val homeScore: String,
    val awayScore: String
)

/** Past meetings, counted from the current fixture's home team point of view. */
data class HeadToHead(
    val homeWins: Int,
    val draws: Int,
    val awayWins: Int,
    val matches: List<HeadToHeadMatch>
)

data class MatchExtras(
    val shots: List<MatchShot> = emptyList(),
    val pressure: List<PressureEvent> = emptyList(),
    val standingsTitle: String = "",
    val standings: List<StandingRow> = emptyList(),
    val headToHead: HeadToHead? = null
)

/** Reads the parts of ESPN's match summary used by the momentum graph, shot map, table and H2H. */
object MatchExtrasParser {

    fun parse(root: JSONObject, fixture: FootballFixture): MatchExtras {
        val sides = teamSides(root, fixture)
        val commentary = root.optJSONArray("commentary")
        return MatchExtras(
            shots = parseShots(commentary, sides),
            pressure = parsePressure(commentary, sides),
            standingsTitle = root.optJSONObject("standings")?.optString("header").orEmpty(),
            standings = parseStandings(root.optJSONObject("standings")),
            headToHead = parseHeadToHead(root.optJSONArray("seasonseries"), fixture)
        )
    }

    /** Commentary names teams only by display name; map those to home/away. */
    internal fun teamSides(root: JSONObject, fixture: FootballFixture): Map<String, Boolean> {
        val out = HashMap<String, Boolean>()
        fun put(name: String, home: Boolean) {
            if (name.isNotBlank()) out[name.lowercase(Locale.ROOT)] = home
        }
        put(fixture.homeTeam, true); put(fixture.homeTeamFull, true)
        put(fixture.awayTeam, false); put(fixture.awayTeamFull, false)
        val competitors = root.optJSONObject("header")?.optJSONArray("competitions")?.optJSONObject(0)?.optJSONArray("competitors")
        if (competitors != null) {
            for (i in 0 until competitors.length()) {
                val c = competitors.optJSONObject(i) ?: continue
                val home = c.optString("homeAway").equals("home", ignoreCase = true)
                val team = c.optJSONObject("team") ?: continue
                put(team.optString("displayName"), home)
                put(team.optString("shortDisplayName"), home)
                put(team.optString("name"), home)
            }
        }
        return out
    }

    private fun sideOf(play: JSONObject, sides: Map<String, Boolean>): Boolean? {
        val name = play.optJSONObject("team")?.optString("displayName").orEmpty().lowercase(Locale.ROOT)
        if (name.isBlank()) return null
        sides[name]?.let { return it }
        // Fall back to a partial match only when it points at one side ("Hapoel" alone could be either).
        val partial = sides.filterKeys { k -> k.contains(name) || name.contains(k) }.values.toSet()
        return partial.singleOrNull()
    }

    private fun plays(commentary: JSONArray?): List<JSONObject> {
        if (commentary == null) return emptyList()
        return (0 until commentary.length()).mapNotNull { commentary.optJSONObject(it)?.optJSONObject("play") }
    }

    private fun typeOf(play: JSONObject) = play.optJSONObject("type")?.optString("type").orEmpty().lowercase(Locale.ROOT)

    internal fun parseShots(commentary: JSONArray?, sides: Map<String, Boolean>): List<MatchShot> =
        plays(commentary).mapNotNull { play ->
            val type = typeOf(play)
            val outcome = when {
                type.startsWith("goal") && !type.contains("own") -> ShotOutcome.GOAL
                type == "shot-on-target" -> ShotOutcome.ON_TARGET
                type == "shot-off-target" -> ShotOutcome.OFF_TARGET
                type == "shot-blocked" -> ShotOutcome.BLOCKED
                type == "shot-hit-woodwork" -> ShotOutcome.WOODWORK
                else -> return@mapNotNull null
            }
            if (!play.has("fieldPositionX")) return@mapNotNull null
            val isHome = sideOf(play, sides) ?: return@mapNotNull null
            var x = play.optDouble("fieldPositionX", 0.0).toFloat()
            var y = play.optDouble("fieldPositionY", 0.5).toFloat()
            // Some feeds give positions as 0..1 rather than 0..100.
            if (x <= 1f && y <= 1f) { x *= 100f; y *= 100f }
            MatchShot(
                isHome = isHome,
                depth = x.coerceIn(0f, 100f),
                width = y.coerceIn(0f, 100f),
                outcome = outcome,
                minute = play.optJSONObject("clock")?.optString("displayValue").orEmpty(),
                player = play.optJSONArray("participants")?.optJSONObject(0)?.optJSONObject("athlete")?.optString("displayName").orEmpty()
            )
        }

    /** How much each kind of play says about which team is on top. */
    private fun pressureWeight(type: String): Float = when {
        type.startsWith("goal") && !type.contains("own") -> 6f
        type == "shot-on-target" || type == "shot-hit-woodwork" -> 3f
        type == "shot-off-target" -> 2f
        type == "shot-blocked" -> 1.5f
        type == "corner-awarded" -> 1.5f
        type == "offside" -> 0.5f
        else -> 0f
    }

    internal fun parsePressure(commentary: JSONArray?, sides: Map<String, Boolean>): List<PressureEvent> =
        plays(commentary).mapNotNull { play ->
            val weight = pressureWeight(typeOf(play))
            if (weight <= 0f) return@mapNotNull null
            val isHome = sideOf(play, sides) ?: return@mapNotNull null
            PressureEvent(
                isHome = isHome,
                clockSeconds = play.optJSONObject("clock")?.optDouble("value", 0.0)?.toInt() ?: 0,
                period = play.optJSONObject("period")?.optInt("number", 0) ?: 0,
                weight = weight
            )
        }

    internal fun parseStandings(standings: JSONObject?): List<StandingRow> {
        val entries = standings?.optJSONArray("groups")?.optJSONObject(0)
            ?.optJSONObject("standings")?.optJSONArray("entries") ?: return emptyList()
        val rows = ArrayList<StandingRow>(entries.length())
        for (i in 0 until entries.length()) {
            val e = entries.optJSONObject(i) ?: continue
            val stats = HashMap<String, JSONObject>()
            e.optJSONArray("stats")?.let { arr ->
                for (k in 0 until arr.length()) arr.optJSONObject(k)?.let { stats[it.optString("name")] = it }
            }
            fun int(name: String) = stats[name]?.optDouble("value", 0.0)?.toInt() ?: 0
            rows += StandingRow(
                rank = int("rank").takeIf { it > 0 } ?: (i + 1),
                teamId = e.optString("id"),
                teamName = e.optString("team"),
                logo = e.optJSONArray("logo")?.optJSONObject(0)?.optString("href").orEmpty(),
                played = int("gamesPlayed"),
                wins = int("wins"),
                draws = int("ties"),
                losses = int("losses"),
                goalDiff = stats["pointDifferential"]?.optString("displayValue").orEmpty(),
                points = int("points")
            )
        }
        return rows.sortedBy { it.rank }
    }

    private val isoDate = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }

    internal fun parseHeadToHead(series: JSONArray?, fixture: FootballFixture): HeadToHead? {
        if (series == null) return null
        val h2h = (0 until series.length()).mapNotNull { series.optJSONObject(it) }
            .firstOrNull { it.optString("type") == "head-to-head" } ?: return null
        val events = h2h.optJSONArray("events") ?: return null
        val matches = ArrayList<HeadToHeadMatch>()
        var homeWins = 0
        var draws = 0
        var awayWins = 0
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            if (!ev.optString("status").equals("post", ignoreCase = true)) continue
            // The match being watched is listed once it ends; leave it out (it would spoil the score).
            if (fixture.eventId.isNotBlank() && ev.optString("id") == fixture.eventId) continue
            val comps = ev.optJSONArray("competitors") ?: continue
            var home: JSONObject? = null
            var away: JSONObject? = null
            for (k in 0 until comps.length()) {
                val c = comps.optJSONObject(k) ?: continue
                if (c.optString("homeAway") == "home") home = c else away = c
            }
            if (home == null || away == null) continue
            val hs = home.optString("score")
            val aws = away.optString("score")
            val hTeam = home.optJSONObject("team")
            val aTeam = away.optJSONObject("team")
            val homeId = hTeam?.optString("id").orEmpty()
            val dateMs = runCatching {
                synchronized(isoDate) { isoDate.parse(ev.optString("date").take(16))?.time }
            }.getOrNull() ?: 0L
            matches += HeadToHeadMatch(
                dateMs = dateMs,
                homeTeamId = homeId,
                homeName = hTeam?.optString("displayName").orEmpty(),
                awayName = aTeam?.optString("displayName").orEmpty(),
                homeScore = hs,
                awayScore = aws
            )
            val h = hs.toIntOrNull() ?: continue
            val a = aws.toIntOrNull() ?: continue
            // Count from the current fixture's home team point of view.
            val fixtureHomeWasHome = if (fixture.homeTeamId.isNotBlank()) {
                homeId == fixture.homeTeamId
            } else {
                val name = hTeam?.optString("displayName").orEmpty()
                name.isNotBlank() && (name.equals(fixture.homeTeam, true) || name.equals(fixture.homeTeamFull, true))
            }
            val fixtureHomeGoals = if (fixtureHomeWasHome) h else a
            val fixtureAwayGoals = if (fixtureHomeWasHome) a else h
            when {
                fixtureHomeGoals > fixtureAwayGoals -> homeWins++
                fixtureHomeGoals < fixtureAwayGoals -> awayWins++
                else -> draws++
            }
        }
        if (matches.isEmpty()) return null
        return HeadToHead(homeWins, draws, awayWins, matches.sortedByDescending { it.dateMs })
    }
}

/** Turns attacking actions into a momentum curve: one value per [bucketMinutes], -1 (away) .. 1 (home). */
object Momentum {
    fun buckets(events: List<PressureEvent>, bucketMinutes: Int = 5, upToMinute: Int = 90): List<Float> {
        val count = (spanMinutes(events, upToMinute) + bucketMinutes - 1) / bucketMinutes
        if (count <= 0) return emptyList()
        val raw = FloatArray(count)
        for (e in events) {
            val idx = (minuteOf(e) / bucketMinutes).coerceIn(0, count - 1)
            raw[idx] += if (e.isHome) e.weight else -e.weight
        }
        // Light smoothing so one corner doesn't look like a swing.
        val smooth = FloatArray(count) { i ->
            val prev = if (i > 0) raw[i - 1] else raw[i]
            val next = if (i < count - 1) raw[i + 1] else raw[i]
            0.25f * prev + 0.5f * raw[i] + 0.25f * next
        }
        val peak = smooth.maxOfOrNull { kotlin.math.abs(it) }?.takeIf { it > 0f } ?: return List(count) { 0f }
        return smooth.map { it / peak }
    }

    /** 90 minutes, or 120 once extra time is played. Stoppage time folds into the last step. */
    fun spanMinutes(events: List<PressureEvent>, upToMinute: Int = 90): Int =
        if (events.any { it.period >= 3 }) maxOf(upToMinute, 120) else upToMinute

    /**
     * Second-half clocks restart at 45:00 in ESPN data, so the clock gives the minute; first-half
     * stoppage time is kept in the first half so it stays left of the half-time line.
     */
    private fun minuteOf(e: PressureEvent): Int {
        val m = e.clockSeconds / 60
        return if (e.period == 1) m.coerceAtMost(44) else m
    }
}

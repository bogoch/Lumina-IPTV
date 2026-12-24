package com.example.data.football

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Parses Highlightly's football API (soccer.highlightly.net). Its free plan (100 requests a day,
 * key entered by the user in Settings) has the current season of the Israeli leagues and cups with
 * live scores, events, statistics and lineups, which ESPN and TheSportsDB do not.
 */
object Highlightly {
    const val BASE_URL = "https://soccer.highlightly.net"

    /** Prefix for event ids, so they never clash with ESPN or TheSportsDB ids. */
    const val ID_PREFIX = "hl_"

    /** Our league slug to Highlightly league id. */
    val leagueIds: Map<String, String> = mapOf(
        "isr.1" to "326717",
        "isr.2" to "325866",
        "isr.cup" to "327568",
        "isr.toto" to "328419",
        "isr.super" to "561593"
    )

    /** ESPN answers these with an error. */
    val notOnEspn: Set<String> = setOf("isr.2", "isr.cup", "isr.toto", "isr.super")

    /** Cups with a few match days a year: their whole season fits in one request, see [HighlightlyClient]. */
    val seasonInOneRequest: Set<String> = setOf("isr.cup", "isr.toto", "isr.super")

    /** The most matches one request returns. */
    const val PAGE_SIZE = 100

    /** The season that [day] (yyyy-MM-dd) belongs to, by the year it began in. It opens in July with the Super Cup. */
    internal fun seasonOf(day: String): Int =
        day.substring(0, 4).toInt() - if (day.substring(5, 7).toInt() < 7) 1 else 0

    /** Whether the answer of a /matches request has all the matches there are. */
    internal fun isWholeList(body: String): Boolean {
        val root = JSONObject(body)
        val total = root.optJSONObject("pagination")?.optInt("totalCount", -1) ?: -1
        return total in 0..(root.optJSONArray("data")?.length() ?: 0)
    }

    private val dropped = listOf("postponed", "cancel", "abandon", "suspend", "interrupt")

    internal fun parseTimestampUtc(raw: String): Long {
        if (raw.isBlank()) return 0L
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return runCatching { fmt.parse(raw.take(19))?.time ?: 0L }.getOrDefault(0L)
    }

    internal fun stateOf(description: String): MatchStatusState? {
        val d = description.lowercase(Locale.ROOT)
        return when {
            dropped.any { d.contains(it) } -> null
            d.contains("finished") || d.contains("awarded") || d.contains("walk") -> MatchStatusState.POST
            d.isBlank() || d.contains("not started") || d.contains("announced") -> MatchStatusState.PRE
            else -> MatchStatusState.IN
        }
    }

    private fun detailOf(state: MatchStatusState, description: String, clock: Int?): String {
        val d = description.lowercase(Locale.ROOT)
        return when (state) {
            MatchStatusState.IN -> when {
                d.contains("half time") || d.contains("break") -> "מחצית"
                d.contains("penalt") -> "פנדלים"
                clock != null && clock > 0 -> "$clock'"
                else -> "חי"
            }
            MatchStatusState.POST -> when {
                d.contains("penalt") -> "סיום (פנדלים)"
                d.contains("extra") -> "סיום (הארכה)"
                else -> "סיום"
            }
            MatchStatusState.PRE -> ""
        }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (isNull(key) || !has(key)) null else optInt(key, 0)

    private fun JSONObject.optStringOrEmpty(key: String): String =
        if (isNull(key)) "" else optString(key).trim()

    /** "2 - 0" to ("2", "0"). */
    internal fun splitScore(raw: String): Pair<String, String>? {
        val parts = raw.split('-').map { it.trim() }
        if (parts.size != 2 || parts.any { it.toIntOrNull() == null }) return null
        return parts[0] to parts[1]
    }

    /** Not played yet and not on time (the rest of [dropped] stopped a match that had begun). */
    internal fun isCalledOff(description: String): Boolean =
        description.lowercase(Locale.ROOT).let { it.contains("postponed") || it.contains("cancel") }

    /**
     * One match object (from /matches or /matches/{id}) to a fixture. Null when it was called off,
     * unless [includeCalledOff]: then a postponed or cancelled one is returned, marked as such.
     */
    internal fun parseMatch(
        m: JSONObject,
        leagueSlug: String,
        leagueHe: String,
        includeCalledOff: Boolean = false
    ): FootballFixture? {
        val id = m.opt("id")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val home = m.optJSONObject("homeTeam") ?: return null
        val away = m.optJSONObject("awayTeam") ?: return null
        val homeName = home.optStringOrEmpty("name")
        val awayName = away.optStringOrEmpty("name")
        if (homeName.isBlank() || awayName.isBlank()) return null
        val stateObj = m.optJSONObject("state")
        val description = stateObj?.optStringOrEmpty("description").orEmpty()
        val calledOff = includeCalledOff && isCalledOff(description)
        val state = if (calledOff) MatchStatusState.POST else stateOf(description) ?: return null
        val clock = stateObj?.optIntOrNull("clock")
        val score = stateObj?.optJSONObject("score")?.optStringOrEmpty("current")?.let { splitScore(it) }
        return FootballFixture(
            eventId = ID_PREFIX + id,
            leagueSlug = leagueSlug,
            leagueNameHe = leagueHe,
            homeTeam = homeName,
            awayTeam = awayName,
            homeLogo = home.optStringOrEmpty("logo").takeIf { it.startsWith("https://") }.orEmpty(),
            awayLogo = away.optStringOrEmpty("logo").takeIf { it.startsWith("https://") }.orEmpty(),
            homeScore = if (state == MatchStatusState.PRE) "" else score?.first ?: "0",
            awayScore = if (state == MatchStatusState.PRE) "" else score?.second ?: "0",
            statusState = state,
            statusDetail = detailOf(state, description, clock),
            kickoffMs = parseTimestampUtc(m.optStringOrEmpty("date")),
            venue = m.optJSONObject("venue")?.optStringOrEmpty("name").orEmpty(),
            homeTeamId = home.opt("id")?.toString().orEmpty(),
            awayTeamId = away.opt("id")?.toString().orEmpty(),
            calledOff = calledOff
        )
    }

    /** Body of GET /matches?leagueId=..&date=.. */
    fun parseMatchList(
        body: String,
        leagueSlug: String,
        leagueHe: String,
        leagueId: String,
        includeCalledOff: Boolean = false
    ): List<FootballFixture> {
        val data = JSONObject(body).optJSONArray("data") ?: return emptyList()
        val out = ArrayList<FootballFixture>(data.length())
        for (i in 0 until data.length()) {
            val m = data.optJSONObject(i) ?: continue
            val lid = m.optJSONObject("league")?.opt("id")?.toString()
            if (lid != null && lid != leagueId) continue
            parseMatch(m, leagueSlug, leagueHe, includeCalledOff)?.let { out.add(it) }
        }
        return out
    }

    /** "45+3" to seconds on the match clock (48 minutes). */
    internal fun minuteToSeconds(raw: String): Int {
        val parts = raw.replace("'", "").split('+').map { it.trim().toIntOrNull() ?: 0 }
        return parts.sum() * 60
    }

    /** "45+3" to "45+3'". */
    private fun minuteLabel(raw: String): String {
        val clean = raw.replace("'", "").replace(" ", "")
        return if (clean.isBlank()) "" else "$clean'"
    }

    /** The minutes of the goals, red cards and penalties, for "מה פספסתי?". Not a shootout, not a goal the VAR took back. */
    fun bigMinutes(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val ev = arr.optJSONObject(i) ?: return@mapNotNull null
            val type = ev.optStringOrEmpty("type").lowercase(Locale.ROOT)
            val isBig = !type.contains("var") && !type.contains("shootout") &&
                (type.contains("goal") || type.contains("penalty") || type.contains("red") || type.contains("second yellow"))
            if (isBig) ev.optStringOrEmpty("time") else null
        }
    }

    /**
     * Events, newest first. In a substitution Highlightly's "player" goes off and "substituted"
     * comes on; ours shows the player coming on, with the one going off as the secondary player.
     */
    fun parseEvents(arr: JSONArray?, fixture: FootballFixture): List<MatchTimelineEvent> {
        if (arr == null) return emptyList()
        val out = ArrayList<MatchTimelineEvent>()
        for (i in 0 until arr.length()) {
            val ev = arr.optJSONObject(i) ?: continue
            val type = ev.optStringOrEmpty("type").lowercase(Locale.ROOT)
            val mapped = when {
                type.contains("var") || type.contains("missed") -> continue
                type.contains("own goal") -> "GOAL"
                type == "goal" || type == "penalty" || type.contains("penalty goal") -> "GOAL"
                type.contains("red") || type.contains("second yellow") -> "RED"
                type.contains("yellow") -> "YELLOW"
                type.contains("substitution") -> "SUB"
                else -> continue
            }
            val teamObj = ev.optJSONObject("team")
            val teamId = teamObj?.opt("id")?.toString().orEmpty()
            val teamName = teamObj?.optStringOrEmpty("name").orEmpty()
            val isHome = when {
                teamId.isNotBlank() && fixture.homeTeamId.isNotBlank() -> teamId == fixture.homeTeamId
                else -> teamName.equals(fixture.homeTeam, ignoreCase = true)
            }
            val player = ev.optStringOrEmpty("player")
            val (primary, secondary) = if (mapped == "SUB") {
                ev.optStringOrEmpty("substituted") to player
            } else {
                player to ev.optStringOrEmpty("assist")
            }
            val rawMinute = ev.optStringOrEmpty("time")
            val seconds = minuteToSeconds(rawMinute)
            val base = rawMinute.split('+').firstOrNull()?.trim()?.toIntOrNull() ?: 0
            out.add(
                MatchTimelineEvent(
                    minute = minuteLabel(rawMinute),
                    type = mapped,
                    playerName = primary.take(64),
                    teamName = teamName,
                    isHomeTeam = isHome,
                    secondaryPlayer = secondary.take(64),
                    isPenalty = mapped == "GOAL" && type.contains("penalty"),
                    isOwnGoal = mapped == "GOAL" && type.contains("own goal"),
                    clockSeconds = seconds,
                    period = when {
                        // Half-time substitutions are listed at "45": they come after first-half stoppage time.
                        base == 45 && mapped == "SUB" && !rawMinute.contains('+') -> 2
                        base <= 45 -> 1
                        base <= 90 -> 2
                        else -> 3
                    }
                )
            )
        }
        return out.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<MatchTimelineEvent>> { it.value.period }
                    .thenByDescending { it.value.clockSeconds }
                    .thenByDescending { it.index }
            )
            .map { it.value }
    }

    /**
     * Team statistics mapped to the ESPN stat names that [FootballApiClient.buildStatRows] reads,
     * so both sources show the same rows.
     */
    fun statsMaps(arr: JSONArray?, fixture: FootballFixture): Pair<Map<String, String>, Map<String, String>>? {
        if (arr == null || arr.length() < 2) return null
        var home: Map<String, String>? = null
        var away: Map<String, String>? = null
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val teamId = t.optJSONObject("team")?.opt("id")?.toString().orEmpty()
            val map = espnStyle(t.optJSONArray("statistics"))
            val isHome = if (fixture.homeTeamId.isNotBlank() && teamId.isNotBlank()) teamId == fixture.homeTeamId else i == 0
            if (isHome) home = map else away = map
        }
        return if (home != null && away != null) home to away else null
    }

    private fun espnStyle(stats: JSONArray?): Map<String, String> {
        if (stats == null) return emptyMap()
        val raw = HashMap<String, Double>()
        for (i in 0 until stats.length()) {
            val s = stats.optJSONObject(i) ?: continue
            val name = s.optStringOrEmpty("displayName").lowercase(Locale.ROOT)
            if (name.isBlank() || s.isNull("value")) continue
            val v = s.optDouble("value", Double.NaN)
            if (!v.isNaN()) raw[name] = v
        }
        fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.2f", v)
        val out = LinkedHashMap<String, String>()
        raw["possession"]?.let { out["possessionPct"] = fmt(if (it <= 1.0) it * 100.0 else it) }
        raw["expected goals"]?.let { out["expectedGoals"] = fmt(it) }
        val on = raw["shots on target"]
        val off = raw["shots off target"]
        val blocked = raw["blocked shots"]
        if (on != null || off != null || blocked != null) {
            out["totalShots"] = fmt((on ?: 0.0) + (off ?: 0.0) + (blocked ?: 0.0))
        }
        on?.let { out["shotsOnTarget"] = fmt(it) }
        raw["corners"]?.let { out["wonCorners"] = fmt(it) }
        raw["goalkeeper saves"]?.let { out["saves"] = fmt(it) }
        raw["offsides"]?.let { out["offsides"] = fmt(it) }
        raw["fouls"]?.let { out["foulsCommitted"] = fmt(it) }
        raw["yellow cards"]?.let { out["yellowCards"] = fmt(it) }
        raw["red cards"]?.let { out["redCards"] = fmt(it) }
        raw["total passes"]?.let { out["totalPasses"] = fmt(it) }
        raw["successful passes"]?.let { out["accuratePasses"] = fmt(it) }
        return out
    }

    data class TeamLineup(
        val formation: String,
        val starters: List<LineupPlayer>,
        val subs: List<LineupPlayer>
    )

    /**
     * Body of GET /lineups/{id}. "initialLineup" lists the XI as rows from the keeper forward;
     * each row gets a position code that [LineupLayout] puts on the same line of the pitch.
     */
    fun parseLineups(body: String): Pair<TeamLineup, TeamLineup>? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val home = root.optJSONObject("homeTeam")?.let { parseTeamLineup(it) } ?: return null
        val away = root.optJSONObject("awayTeam")?.let { parseTeamLineup(it) } ?: return null
        if (home.starters.isEmpty() && away.starters.isEmpty()) return null
        return home to away
    }

    private fun rowCodes(outfieldRows: Int): List<String> = when (outfieldRows) {
        0 -> emptyList()
        1 -> listOf("CM")
        2 -> listOf("CD", "F")
        3 -> listOf("CD", "CM", "F")
        4 -> listOf("CD", "DM", "AM", "F")
        else -> listOf("CD", "DM") + List(outfieldRows - 4) { "CM" } + listOf("AM", "F")
    }

    private fun parseTeamLineup(team: JSONObject): TeamLineup {
        val formation = team.optStringOrEmpty("formation")
        val rows = team.optJSONArray("initialLineup") ?: JSONArray()
        val codes = rowCodes((rows.length() - 1).coerceAtLeast(0))
        val starters = ArrayList<LineupPlayer>()
        var place = 1
        for (r in 0 until rows.length()) {
            val row = rows.optJSONArray(r) ?: continue
            val code = if (r == 0) "G" else codes.getOrElse(r - 1) { "CM" }
            for (k in 0 until row.length()) {
                val p = row.optJSONObject(k) ?: continue
                player(p, code, true, place++)?.let { starters.add(it) }
            }
        }
        val subsArr = team.optJSONArray("substitutes") ?: JSONArray()
        val subs = (0 until subsArr.length()).mapNotNull { i ->
            subsArr.optJSONObject(i)?.let { p -> player(p, benchCode(p.optStringOrEmpty("position")), false, 0) }
        }
        return TeamLineup(formation, starters, subs)
    }

    private fun benchCode(position: String): String = when (position.lowercase(Locale.ROOT)) {
        "goalkeeper" -> "G"
        "defender" -> "D"
        "midfielder" -> "M"
        "forward", "attacker" -> "F"
        else -> ""
    }

    private fun player(p: JSONObject, code: String, starter: Boolean, place: Int): LineupPlayer? {
        val name = p.optStringOrEmpty("name")
        if (name.isBlank()) return null
        val number = if (p.isNull("number")) "" else p.opt("number")?.toString().orEmpty()
        return LineupPlayer(
            name = name,
            jersey = number,
            position = code,
            isStarter = starter,
            shortName = name,
            formationPlace = place,
            playerId = if (p.isNull("id")) "" else p.opt("id")?.toString().orEmpty()
        )
    }

    /**
     * Marks goals, cards and substitutions on lineup players from the match events, by player id
     * (names differ: lineups use "Y. Gerafi", events the full name).
     */
    fun annotate(players: List<LineupPlayer>, events: JSONArray?): List<LineupPlayer> {
        if (events == null || players.isEmpty()) return players
        val goals = HashMap<String, Int>()
        val yellows = HashMap<String, Int>()
        val reds = HashMap<String, Int>()
        val subOut = HashMap<String, String>()
        val subIn = HashMap<String, String>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val type = ev.optStringOrEmpty("type").lowercase(Locale.ROOT)
            val pid = if (ev.isNull("playerId")) "" else ev.opt("playerId")?.toString().orEmpty()
            val other = if (ev.isNull("assistingPlayerId")) "" else ev.opt("assistingPlayerId")?.toString().orEmpty()
            val minute = minuteLabel(ev.optStringOrEmpty("time"))
            when {
                type.contains("var") || type.contains("missed") -> Unit
                type == "goal" || type == "penalty" -> if (pid.isNotBlank()) goals[pid] = (goals[pid] ?: 0) + 1
                type.contains("red") || type.contains("second yellow") -> if (pid.isNotBlank()) reds[pid] = (reds[pid] ?: 0) + 1
                type.contains("yellow") -> if (pid.isNotBlank()) yellows[pid] = (yellows[pid] ?: 0) + 1
                type.contains("substitution") -> {
                    if (pid.isNotBlank()) subOut[pid] = minute
                    if (other.isNotBlank()) subIn[other] = minute
                }
            }
        }
        return players.map { pl ->
            val id = pl.playerId
            if (id.isBlank()) return@map pl
            pl.copy(
                goals = goals[id] ?: 0,
                yellowCards = yellows[id] ?: 0,
                redCards = reds[id] ?: 0,
                subbedOut = id in subOut,
                subbedIn = id in subIn,
                subMinute = subOut[id] ?: subIn[id] ?: ""
            )
        }
    }
}

package com.example.data.football

import com.example.data.iptv.XtreamClient
import com.example.data.net.stringLimited
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class FootballLeague(
    val slug: String,
    val nameHe: String,
    val countryTag: String
)

data class PopularTeamPreset(
    val idKey: String,
    val nameHe: String,
    val matchTerms: List<String>
)

enum class MatchStatusState {
    PRE,
    IN,
    POST
}

data class FootballFixture(
    val eventId: String,
    val leagueSlug: String,
    val leagueNameHe: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeLogo: String,
    val awayLogo: String,
    val homeScore: String,
    val awayScore: String,
    val statusState: MatchStatusState,
    val statusDetail: String,
    val kickoffMs: Long,
    val venue: String = "",
    val broadcasts: List<String> = emptyList(),
    /** ESPN team ids, used to tell which side an event belongs to. */
    val homeTeamId: String = "",
    val awayTeamId: String = "",
    /** Longer English names (ESPN shortens some, e.g. "Hapoel Be'er"), used for matching. */
    val homeTeamFull: String = "",
    val awayTeamFull: String = "",
    val homeAbbr: String = "",
    val awayAbbr: String = "",
    /** Club colours as hex without '#', e.g. "fd0000". Empty when unknown. */
    val homeColor: String = "",
    val awayColor: String = "",
    val homeAltColor: String = "",
    val awayAltColor: String = "",
    /** Postponed or cancelled before it began. */
    val calledOff: Boolean = false,
    /** The break between the two halves, as reported by a live source (ESPN). See [HalfTime]. */
    val isHalfTime: Boolean = false
) {
    val isLive: Boolean get() = statusState == MatchStatusState.IN
    val isFinished: Boolean get() = statusState == MatchStatusState.POST
    val isUpcoming: Boolean get() = statusState == MatchStatusState.PRE
}

data class MatchTimelineEvent(
    val minute: String,
    val type: String, // "GOAL", "YELLOW", "RED", "SUB", "OTHER"
    val playerName: String,
    val teamName: String,
    val isHomeTeam: Boolean,
    /** Assist for a goal, or the player going off for a substitution. */
    val secondaryPlayer: String = "",
    val isPenalty: Boolean = false,
    val isOwnGoal: Boolean = false,
    /** Match clock in seconds, for ordering and the half-time divider. */
    val clockSeconds: Int = 0,
    val period: Int = 0
)

data class MatchStatRow(
    val labelHe: String,
    val homeValue: String,
    val awayValue: String,
    val homeFraction: Float
)

data class LineupPlayer(
    val name: String,
    val jersey: String,
    val position: String,
    val isStarter: Boolean,
    val shortName: String = "",
    val formationPlace: Int = 0,
    val goals: Int = 0,
    val yellowCards: Int = 0,
    val redCards: Int = 0,
    val subbedIn: Boolean = false,
    val subbedOut: Boolean = false,
    /** Minute of the substitution, e.g. "60'". */
    val subMinute: String = "",
    /** Source player id, to match events to players (Highlightly only). */
    val playerId: String = ""
)

data class FootballMatchDetails(
    val fixture: FootballFixture,
    val events: List<MatchTimelineEvent> = emptyList(),
    val stats: List<MatchStatRow> = emptyList(),
    val homeFormation: String = "",
    val awayFormation: String = "",
    val homeStarters: List<LineupPlayer> = emptyList(),
    val homeSubs: List<LineupPlayer> = emptyList(),
    val awayStarters: List<LineupPlayer> = emptyList(),
    val awaySubs: List<LineupPlayer> = emptyList(),
    /** Momentum, shot map, league table and head-to-head. */
    val extras: MatchExtras = MatchExtras(),
    /** Real times of the big moments, for "מה פספסתי?". */
    val recap: RecapSource = RecapSource()
)

object FootballDirectory {
    /** ESPN's slug for the Conference League ("uefa.europa.conference" returns HTTP 400). */
    const val CONFERENCE_LEAGUE_SLUG = "uefa.europa.conf"

    /** ESPN keeps the qualifying rounds apart; to the viewer they belong to the competition itself. */
    private val qualifiers: Map<String, String> = mapOf(
        "uefa.champions" to "uefa.champions_qual",
        "uefa.europa" to "uefa.europa_qual",
        CONFERENCE_LEAGUE_SLUG to "uefa.europa.conf_qual"
    )
    private val competitionOfQualifier = qualifiers.entries.associate { (competition, qualifier) -> qualifier to competition }

    /** The league the viewer follows: slugs saved by older versions, and qualifying rounds, to their competition. */
    fun canonicalLeagueSlug(slug: String): String =
        if (slug == "uefa.europa.conference") CONFERENCE_LEAGUE_SLUG else competitionOfQualifier[slug] ?: slug

    /** What to ask the sources for when [slug] is followed in [month] (1-12): qualifiers are played June to August. */
    internal fun sourceSlugs(slug: String, month: Int): List<String> =
        listOfNotNull(slug, qualifiers[slug]?.takeIf { month in 6..8 })

    /** Followed for the Israeli national team only: the rest of its matches are left out. */
    private val israelOnlySlugs = setOf("uefa.nations")

    internal fun isListed(fixture: FootballFixture): Boolean = fixture.leagueSlug !in israelOnlySlugs ||
        listOf(fixture.homeTeam, fixture.homeTeamFull, fixture.awayTeam, fixture.awayTeamFull)
            .any { it.equals("Israel", ignoreCase = true) }

    val supportedLeagues: List<FootballLeague> = listOf(
        FootballLeague("isr.1", "ליגת העל", "ישראל"),
        FootballLeague("isr.cup", "גביע המדינה", "ישראל"),
        FootballLeague("isr.toto", "גביע הטוטו", "ישראל"),
        FootballLeague("isr.super", "אלוף האלופים", "ישראל"),
        FootballLeague("isr.2", "ליגה לאומית", "ישראל"),
        FootballLeague("uefa.nations", "ליגת האומות", "נבחרת ישראל"),
        FootballLeague("uefa.champions", "ליגת האלופות", "אירופה"),
        FootballLeague("eng.1", "פרמייר ליג", "אנגליה"),
        FootballLeague("esp.1", "לה ליגה", "ספרד"),
        FootballLeague("ita.1", "סרייה א׳", "איטליה"),
        FootballLeague("ger.1", "בונדסליגה", "גרמניה"),
        FootballLeague("uefa.europa", "הליגה האירופית", "אירופה"),
        FootballLeague(CONFERENCE_LEAGUE_SLUG, "הקונפרנס ליג", "אירופה"),
        FootballLeague("fra.1", "ליגה צרפתית", "צרפת")
    )

    val defaultFollowedLeagueSlugs: Set<String> = setOf(
        "isr.1",
        "isr.cup",
        "isr.toto",
        "isr.super",
        "uefa.nations",
        "uefa.champions",
        "eng.1",
        "esp.1",
        "ita.1",
        "ger.1"
    )

    val popularTeams: List<PopularTeamPreset> = listOf(
        PopularTeamPreset("maccabi tel aviv", "מכבי ת\"א", listOf("maccabi tel aviv", "מכבי תל אביב", "מכבי ת\"א")),
        PopularTeamPreset("maccabi haifa", "מכבי חיפה", listOf("maccabi haifa", "מכבי חיפה")),
        PopularTeamPreset("hapoel beer sheva", "הפועל ב\"ש", listOf("beer sheva", "be'er sheva", "באר שבע", "הפועל ב\"ש")),
        PopularTeamPreset("beitar jerusalem", "בית\"ר ירושלים", listOf("beitar", "בית\"ר", "ביתר")),
        PopularTeamPreset("hapoel tel aviv", "הפועל ת\"א", listOf("hapoel tel aviv", "הפועל תל אביב", "הפועל ת\"א")),
        PopularTeamPreset("real madrid", "ריאל מדריד", listOf("real madrid", "ריאל מדריד", "ריאל")),
        PopularTeamPreset("barcelona", "ברצלונה", listOf("barcelona", "barca", "ברצלונה")),
        PopularTeamPreset("arsenal", "ארסנל", listOf("arsenal", "ארסנל")),
        PopularTeamPreset("liverpool", "ליברפול", listOf("liverpool", "ליברפול")),
        PopularTeamPreset("manchester city", "מנצ׳סטר סיטי", listOf("manchester city", "man city", "מנצ'סטר סיטי", "סיטי")),
        PopularTeamPreset("manchester united", "מנצ׳סטר יונייטד", listOf("manchester united", "man utd", "מנצ'סטר יונייטד", "יונייטד")),
        PopularTeamPreset("chelsea", "צ׳לסי", listOf("chelsea", "צ'לסי")),
        PopularTeamPreset("tottenham", "טוטנהאם", listOf("tottenham", "spurs", "טוטנהאם")),
        PopularTeamPreset("bayern munich", "באיירן מינכן", listOf("bayern", "באיירן")),
        PopularTeamPreset("inter", "אינטר", listOf("inter milan", "internazionale", "inter", "אינטר")),
        PopularTeamPreset("ac milan", "מילאן", listOf("ac milan", "milan", "מילאן")),
        PopularTeamPreset("juventus", "יובנטוס", listOf("juventus", "יובנטוס")),
        PopularTeamPreset("paris saint-germain", "פ.ס.ז׳", listOf("paris saint", "psg", "פריז", "פ.ס.ז")),
        PopularTeamPreset("atletico madrid", "אתלטיקו מדריד", listOf("atletico", "atlético", "אתלטיקו")),
        PopularTeamPreset("borussia dortmund", "דורטמונד", listOf("dortmund", "דורטמונד"))
    )

    fun leagueNameHe(slug: String): String =
        canonicalLeagueSlug(slug).let { own -> supportedLeagues.firstOrNull { it.slug == own }?.nameHe } ?: slug

    fun matchesFollowedTeam(fixture: FootballFixture, followedTeamKeys: Set<String>): Boolean {
        if (followedTeamKeys.isEmpty()) return false
        val hay = "${fixture.homeTeam} ${fixture.awayTeam}".lowercase(Locale.ROOT)
        return followedTeamKeys.any { key ->
            val normKey = key.trim().lowercase(Locale.ROOT)
            if (normKey.isBlank()) false
            else {
                val preset = popularTeams.firstOrNull { it.idKey == normKey }
                if (preset != null) {
                    preset.matchTerms.any { hay.contains(it.lowercase(Locale.ROOT)) }
                } else {
                    hay.contains(normKey)
                }
            }
        }
    }

    private val extendedTeamAliases: List<Pair<List<String>, List<String>>> = listOf(
        // Israeli Premier League (all clubs)
        listOf("maccabi tel aviv", "maccabi tel-aviv") to listOf("מכבי תל אביב", "מכבי ת\"א", "מכבי ת'א"),
        listOf("maccabi haifa") to listOf("מכבי חיפה"),
        listOf("hapoel beer sheva", "hapoel be'er sheva", "hapoel be'er", "beer sheva", "be'er sheva") to listOf("הפועל באר שבע", "הפועל ב\"ש", "באר שבע"),
        listOf("beitar jerusalem", "beitar") to listOf("בית\"ר ירושלים", "ביתר ירושלים", "בית\"ר"),
        listOf("hapoel haifa") to listOf("הפועל חיפה"),
        listOf("maccabi netanya", "netanya") to listOf("מכבי נתניה", "נתניה"),
        listOf("bnei sakhnin", "sakhnin") to listOf("בני סכנין", "סכנין"),
        listOf("hapoel jerusalem") to listOf("הפועל ירושלים"),
        listOf("maccabi bnei reineh", "bnei reineh", "reineh") to listOf("בני ריינה", "ריינה"),
        listOf("fc ashdod", "ashdod") to listOf("מ.ס. אשדוד", "אשדוד"),
        listOf("ironi kiryat shmona", "kiryat shmona") to listOf("קריית שמונה", "קרית שמונה", "ק\"ש"),
        listOf("ironi tiberias", "tiberias") to listOf("עירוני טבריה", "טבריה"),
        listOf("hapoel hadera", "hadera") to listOf("הפועל חדרה", "חדרה"),
        listOf("maccabi petah tikva") to listOf("מכבי פתח תקווה", "מכבי פ\"ת"),
        listOf("hapoel petah tikva") to listOf("הפועל פתח תקווה", "הפועל פ\"ת"),
        listOf("hapoel tel aviv", "hapoel tel-aviv") to listOf("הפועל תל אביב", "הפועל ת\"א"),
        // Premier League
        listOf("arsenal") to listOf("ארסנל"),
        listOf("liverpool") to listOf("ליברפול"),
        listOf("manchester city", "man city") to listOf("מנצ'סטר סיטי", "מנצ׳סטר סיטי"),
        listOf("manchester united", "man utd", "man united") to listOf("מנצ'סטר יונייטד", "מנצ׳סטר יונייטד"),
        listOf("chelsea") to listOf("צ'לסי", "צ׳לסי"),
        listOf("tottenham", "spurs") to listOf("טוטנהאם"),
        listOf("aston villa") to listOf("אסטון וילה", "וילה"),
        listOf("newcastle") to listOf("ניוקאסל"),
        listOf("brighton") to listOf("ברייטון"),
        listOf("west ham") to listOf("ווסטהאם", "ווסט האם"),
        listOf("everton") to listOf("אברטון"),
        listOf("fulham") to listOf("פולהאם"),
        listOf("nottingham forest", "nottm forest") to listOf("נוטינגהאם", "פורסט"),
        listOf("crystal palace") to listOf("קריסטל פאלאס", "פאלאס"),
        listOf("brentford") to listOf("ברנטפורד"),
        listOf("bournemouth") to listOf("בורנמות'"),
        listOf("wolverhampton", "wolves") to listOf("וולבס"),
        // La Liga
        listOf("real madrid") to listOf("ריאל מדריד"),
        listOf("barcelona", "barca") to listOf("ברצלונה"),
        listOf("atletico madrid", "atlético madrid", "atletico") to listOf("אתלטיקו מדריד", "אתלטיקו"),
        listOf("sevilla") to listOf("סביליה"),
        listOf("villarreal") to listOf("ויאריאל"),
        listOf("real sociedad") to listOf("ריאל סוסיאדד", "סוסיאדד"),
        listOf("athletic club", "athletic bilbao", "bilbao") to listOf("אתלטיק בילבאו", "בילבאו"),
        listOf("real betis", "betis") to listOf("בטיס"),
        listOf("valencia") to listOf("ולנסיה"),
        listOf("girona") to listOf("ג'ירונה", "גירונה"),
        // Serie A
        listOf("inter milan", "internazionale", "inter") to listOf("אינטר"),
        listOf("ac milan", "milan") to listOf("מילאן"),
        listOf("juventus") to listOf("יובנטוס"),
        listOf("napoli") to listOf("נאפולי"),
        listOf("as roma", "roma") to listOf("רומא"),
        listOf("lazio") to listOf("לאציו"),
        listOf("atalanta") to listOf("אטאלנטה", "אטלאנטה"),
        listOf("fiorentina") to listOf("פיורנטינה"),
        listOf("bologna") to listOf("בולוניה"),
        // Bundesliga
        listOf("bayern munich", "bayern") to listOf("באיירן מינכן", "באיירן"),
        listOf("borussia dortmund", "dortmund") to listOf("בורוסיה דורטמונד", "דורטמונד"),
        listOf("bayer leverkusen", "leverkusen") to listOf("לברקוזן"),
        listOf("rb leipzig", "leipzig") to listOf("לייפציג"),
        listOf("eintracht frankfurt", "frankfurt") to listOf("פרנקפורט"),
        listOf("stuttgart") to listOf("שטוטגרט"),
        // Ligue 1 & Champions League
        listOf("paris saint-germain", "paris saint", "psg") to listOf("פריז סן ז'רמן", "פ.ס.ז'", "פ.ס.ז", "פריז"),
        listOf("monaco") to listOf("מונאקו"),
        listOf("marseille") to listOf("מארסיי"),
        listOf("lyon") to listOf("ליון"),
        listOf("lille") to listOf("ליל"),
        listOf("ajax") to listOf("אייאקס"),
        listOf("psv") to listOf("פ.ס.וו", "איינדהובן"),
        listOf("feyenoord") to listOf("פיינורד"),
        listOf("benfica") to listOf("בנפיקה"),
        listOf("porto") to listOf("פורטו"),
        listOf("sporting cp", "sporting lisbon", "sporting") to listOf("ספורטינג"),
        listOf("celtic") to listOf("סלטיק"),
        listOf("rangers") to listOf("ריינג'רס"),
        listOf("galatasaray") to listOf("גלאטסראיי"),
        listOf("fenerbahce", "fenerbahçe") to listOf("פנרבחצ'ה")
    )

    fun hebrewAliasesForTeam(englishName: String): List<String> {
        val lower = englishName.lowercase(Locale.ROOT)
        val matched = popularTeams.firstOrNull { preset ->
            preset.matchTerms.any { lower.contains(it.lowercase(Locale.ROOT)) }
        }
        return buildList {
            add(englishName)
            val shortToken = englishName.split(" ").lastOrNull { it.length >= 4 }
            if (!shortToken.isNullOrBlank()) add(shortToken)
            if (matched != null) {
                add(matched.nameHe)
                addAll(matched.matchTerms)
            }
            for ((enKeys, heValues) in extendedTeamAliases) {
                if (enKeys.any { lower.contains(it) }) {
                    addAll(heValues)
                    addAll(enKeys)
                }
            }
        }.distinct()
    }
}

/**
 * Real-time football scoreboard, match events, statistics & lineups client backed by ESPN's
 * public soccer API (no API key required).
 */
class FootballApiClient(
    private val okHttpClient: OkHttpClient = XtreamClient.defaultIptvOkHttpClient(),
    highlightlyKey: () -> String = { "" },
    private val clock: () -> Long = System::currentTimeMillis
) {
    /** Live data of the Israeli leagues and cups, with the viewer's own free key (see [HighlightlyClient]). */
    val highlightly = HighlightlyClient(okHttpClient, highlightlyKey, { h, a -> buildStatRows(h, a) })

    private val isoUtcFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") },
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    )
    private val dateParamFormat = SimpleDateFormat("yyyyMMdd", Locale.US)

    companion object {
        const val STAT_POSSESSION = "החזקת כדור"

        /** Until this hour yesterday's late matches may still be playing. */
        private const val LATE_MATCH_UNTIL_HOUR = 4
        /** A match "live" for longer than this is an old cached answer. */
        private const val LONGEST_MATCH_MS = 4 * 3_600_000L
        private const val LATE_CHECK_MS = 5 * 60_000L
    }

    /** When yesterday's matches were last asked for after midnight, and when one was last seen live. */
    private data class LateCheck(val night: String, val leagues: Set<String>, val askedAtMs: Long, val liveSeenAtMs: Long)
    @Volatile private var lateCheck: LateCheck? = null

    /** Per match: when the score last read for it was fetched from its source (see [dataAsOfMs]). */
    private val dataAsOf = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * When the score last returned for [eventId] was fetched from its source. A cached Highlightly
     * answer keeps the time it was fetched, so a goal alert can tell fresh news from old.
     */
    fun dataAsOfMs(eventId: String): Long? = dataAsOf[eventId]

    private fun stampDataTime(fixtures: List<FootballFixture>, atMs: Long) {
        if (dataAsOf.size > 2_000) dataAsOf.clear()
        fixtures.forEach { dataAsOf[it.eventId] = atMs }
    }

    /**
     * Fetches real fixtures across the user's selected leagues for today & upcoming days.
     */
    suspend fun fetchScoreboards(
        leagueSlugs: Set<String>,
        dayOffset: Int = 0,
        quota: QuotaUse = QuotaUse.CACHE_ONLY
    ): List<FootballFixture> = fetchScoreboardDay(leagueSlugs, dayOffset, quota).fixtures

    /**
     * One day's matches. [fixtures] is what the screens show. [fresh] is only what this call read
     * from a source just now (not from a cache), including postponed and cancelled matches.
     */
    data class ScoreboardDay(
        val fixtures: List<FootballFixture>,
        val fresh: List<FootballFixture>,
        /** Some league could not be read, so a missing match proves nothing. */
        val failed: Boolean = false
    ) {
        /** For the home-screen widget: [fixtures] and the called-off matches that are not listed there. */
        val withCalledOff: List<FootballFixture> get() = (fixtures + fresh).distinctBy { it.eventId }
    }

    /**
     * Today's matches, and in the first hours after midnight also the ones from yesterday that are
     * still being played. They come from the same sources and under the same [quota].
     *
     * The background check runs every 20 seconds, so when no late match was seen in the last few
     * minutes it asks for yesterday only every [LATE_CHECK_MS]. Never "no more tonight": a league
     * that failed to load also looks like one without matches.
     */
    suspend fun fetchToday(leagueSlugs: Set<String>, quota: QuotaUse = QuotaUse.CACHE_ONLY): ScoreboardDay {
        val now = clock()
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        if (hour >= LATE_MATCH_UNTIL_HOUR) return fetchScoreboardDay(leagueSlugs, 0, quota)
        return coroutineScope {
            val today = async { fetchScoreboardDay(leagueSlugs, 0, quota) }
            val night = synchronized(dateParamFormat) { dateParamFormat.format(Date(now)) }
            val last = lateCheck?.takeIf { it.night == night && it.leagues == leagueSlugs }
            val due = quota == QuotaUse.USER || last == null ||
                now - last.askedAtMs !in 0 until LATE_CHECK_MS || now - last.liveSeenAtMs in 0 until LATE_CHECK_MS
            if (!due) return@coroutineScope today.await()
            val yesterday = async { fetchScoreboardDay(leagueSlugs, -1, quota) }
            fun List<FootballFixture>.stillPlaying() = filter { it.isLive && now - it.kickoffMs < LONGEST_MATCH_MS }
            val day = today.await()
            val late = yesterday.await()
            lateCheck = LateCheck(
                night, leagueSlugs, askedAtMs = now,
                liveSeenAtMs = if (late.fixtures.stillPlaying().isNotEmpty()) now else last?.liveSeenAtMs ?: 0L
            )
            ScoreboardDay(
                fixtures = (late.fixtures.stillPlaying() + day.fixtures).distinctBy { it.eventId }.sortedBy { !it.isLive },
                fresh = (late.fresh.stillPlaying() + day.fresh).distinctBy { it.eventId },
                failed = day.failed || late.failed
            )
        }
    }

    suspend fun fetchScoreboardDay(
        leagueSlugs: Set<String>,
        dayOffset: Int = 0,
        quota: QuotaUse = QuotaUse.CACHE_ONLY
    ): ScoreboardDay = withContext(Dispatchers.IO) {
        val startedAtMs = System.currentTimeMillis()
        val targetSlugs = leagueSlugs.ifEmpty { FootballDirectory.defaultFollowedLeagueSlugs }
            .map { FootballDirectory.canonicalLeagueSlug(it) }
            .toSet()
        // By calendar day: just after midnight on a clock-change night, 24 hours back is not yesterday.
        val targetDate = Calendar.getInstance().apply {
            timeInMillis = clock()
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }.time
        val dateStr = synchronized(dateParamFormat) { dateParamFormat.format(targetDate) }
        val month = dateStr.substring(4, 6).toInt()

        val failed = java.util.concurrent.atomic.AtomicBoolean()
        val all = coroutineScope {
            targetSlugs.flatMap { FootballDirectory.sourceSlugs(it, month) }.map { slug ->
                async {
                    runCatching { fetchLeagueScoreboard(slug, dateStr, quota) { failed.set(true) } }
                        .getOrElse { failed.set(true); emptyList() }
                }
            }.awaitAll()
                .flatten()
                .distinctBy { it.eventId }
                .sortedWith(
                    compareBy<FootballFixture> {
                        when (it.statusState) {
                            MatchStatusState.IN -> 0
                            MatchStatusState.PRE -> 1
                            MatchStatusState.POST -> 2
                        }
                    }.thenBy { it.kickoffMs }
                )
        }
        ScoreboardDay(
            // ESPN's called-off matches stay on the list, the other sources' were never on it.
            fixtures = all.filterNot {
                it.calledOff && (it.eventId.startsWith(Highlightly.ID_PREFIX) || it.eventId.startsWith(TheSportsDb.ID_PREFIX))
            },
            fresh = all.filter { (dataAsOfMs(it.eventId) ?: 0L) >= startedAtMs },
            failed = failed.get()
        )
    }

    /** [onFailed]: nothing came back, and a source answered with an error instead of "no matches". */
    private suspend fun fetchLeagueScoreboard(
        leagueSlug: String,
        dateStr: String,
        quota: QuotaUse,
        onFailed: () -> Unit
    ): List<FootballFixture> {
        if (leagueSlug in Highlightly.leagueIds && dateStr.length == 8) {
            val day = "${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}-${dateStr.substring(6, 8)}"
            val hl = runCatching {
                highlightly.scoreboard(leagueSlug, FootballDirectory.leagueNameHe(leagueSlug), day, quota)
            }.getOrNull()
            if (hl != null) {
                val at = highlightly.scoreboardFetchedAtMs(leagueSlug, day) ?: System.currentTimeMillis()
                stampDataTime(hl, at)
                return hl
            }
        }
        val isOnEspn = leagueSlug !in Highlightly.notOnEspn
        if (!isOnEspn && leagueSlug !in TheSportsDb.leagueIds) {
            // Highlightly is the only source. In the background it is not asked, which is no failure.
            if (quota != QuotaUse.CACHE_ONLY && highlightly.hasKey) onFailed()
            return emptyList()
        }
        val espn = if (isOnEspn) fetchEspnScoreboard(leagueSlug, dateStr)?.filter { FootballDirectory.isListed(it) } else emptyList()
        if (!espn.isNullOrEmpty()) {
            stampDataTime(espn, System.currentTimeMillis())
            return espn
        }
        // ESPN stopped updating some leagues (the Israeli Premier League is stuck on 2024-25),
        // so those come from TheSportsDB's free API instead.
        val tsdbLeagueId = TheSportsDb.leagueIds[leagueSlug]
        if (tsdbLeagueId == null) {
            if (espn == null) onFailed()
            return emptyList()
        }
        val answer = runCatching { fetchTheSportsDbDay(leagueSlug, tsdbLeagueId, dateStr) }.getOrNull()
        val tsdb = answer.orEmpty()
        if (tsdb.isEmpty() && (espn == null || answer == null)) onFailed()
        stampDataTime(tsdb, System.currentTimeMillis())
        return tsdb
    }

    /** Null when the server answered with an error. */
    private fun fetchTheSportsDbDay(leagueSlug: String, tsdbLeagueId: String, dateStr: String): List<FootballFixture>? {
        // dateStr is yyyyMMdd; TheSportsDB wants yyyy-MM-dd.
        if (dateStr.length != 8) return emptyList()
        val day = "${dateStr.substring(0, 4)}-${dateStr.substring(4, 6)}-${dateStr.substring(6, 8)}"
        val url = "https://www.thesportsdb.com/api/v1/json/${TheSportsDb.FREE_KEY}/eventsday.php?d=$day&s=Soccer&l=$tsdbLeagueId"
        val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.stringLimited().orEmpty()
            if (body.isBlank()) return null
            return TheSportsDb.parseEventsDay(body, leagueSlug, FootballDirectory.leagueNameHe(leagueSlug), tsdbLeagueId, includeCalledOff = true)
        }
    }

    private fun fetchEspnScoreboard(leagueSlug: String, dateStr: String): List<FootballFixture>? {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$leagueSlug/scoreboard?dates=$dateStr"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.stringLimited().orEmpty()
            if (body.isBlank()) return null
            val root = JSONObject(body)
            val events = root.optJSONArray("events") ?: return emptyList()
            val leagueHe = FootballDirectory.leagueNameHe(leagueSlug)
            val result = ArrayList<FootballFixture>(events.length())
            for (i in 0 until events.length()) {
                val ev = events.optJSONObject(i) ?: continue
                parseFixtureObject(ev, leagueSlug, leagueHe)?.let { result.add(it) }
            }
            return result
        }
    }

    /**
     * Fetches real-time match summary: live stats (possession, shots, corners, fouls),
     * match timeline events (goals, cards, subs), and starting XI + bench lineups.
     */
    suspend fun fetchMatchDetails(
        fixture: FootballFixture,
        quota: QuotaUse = QuotaUse.CACHE_ONLY
    ): FootballMatchDetails = withContext(Dispatchers.IO) {
        if (fixture.eventId.startsWith(Highlightly.ID_PREFIX)) {
            return@withContext runCatching { highlightly.details(fixture, quota) }.getOrNull() ?: FootballMatchDetails(fixture)
        }
        // Fixtures from TheSportsDB have no ESPN summary (stats, lineups).
        if (fixture.eventId.startsWith(TheSportsDb.ID_PREFIX)) return@withContext FootballMatchDetails(fixture)
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/${fixture.leagueSlug}/summary?event=${fixture.eventId}"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext FootballMatchDetails(fixture)
            val body = resp.body?.stringLimited().orEmpty()
            if (body.isBlank()) return@withContext FootballMatchDetails(fixture)
            val root = JSONObject(body)

            // Refresh live score & clock from header if present
            val updatedFixture = parseHeaderFixture(root, fixture) ?: fixture

            val boxscore = root.optJSONObject("boxscore")
            val teamsArr = boxscore?.optJSONArray("teams")
            val stats = parseTeamStats(teamsArr)

            val rostersArr = root.optJSONArray("rosters")
            var homeFormation = ""
            var awayFormation = ""
            var homeStarters = emptyList<LineupPlayer>()
            var homeSubs = emptyList<LineupPlayer>()
            var awayStarters = emptyList<LineupPlayer>()
            var awaySubs = emptyList<LineupPlayer>()

            if (rostersArr != null) {
                for (i in 0 until rostersArr.length()) {
                    val rosterObj = rostersArr.optJSONObject(i) ?: continue
                    val homeAway = rosterObj.optString("homeAway")
                    val formation = rosterObj.optString("formation")
                    val players = parseRosterPlayers(rosterObj.optJSONArray("roster"))
                    val starters = players.filter { it.isStarter }
                    val subs = players.filter { !it.isStarter }
                    if (homeAway.equals("home", ignoreCase = true) || (homeAway.isBlank() && i == 0)) {
                        homeFormation = formation
                        homeStarters = starters
                        homeSubs = subs
                    } else {
                        awayFormation = formation
                        awayStarters = starters
                        awaySubs = subs
                    }
                }
            }

            val events = parseKeyEvents(root.optJSONArray("keyEvents"), updatedFixture)

            FootballMatchDetails(
                fixture = updatedFixture,
                events = events,
                stats = stats,
                homeFormation = homeFormation,
                awayFormation = awayFormation,
                homeStarters = homeStarters,
                homeSubs = homeSubs,
                awayStarters = awayStarters,
                awaySubs = awaySubs,
                extras = runCatching { MatchExtrasParser.parse(root, updatedFixture) }.getOrDefault(MatchExtras()),
                recap = runCatching { MatchRecap.parse(root, updatedFixture.kickoffMs) }.getOrDefault(RecapSource())
            )
        }
    }

    private fun parseFixtureObject(
        ev: JSONObject,
        leagueSlug: String,
        leagueHe: String
    ): FootballFixture? {
        val eventId = ev.optString("id").takeIf { it.isNotBlank() } ?: return null
        val comps = ev.optJSONArray("competitions") ?: return null
        val comp = comps.optJSONObject(0) ?: return null
        val competitors = comp.optJSONArray("competitors") ?: return null
        if (competitors.length() < 2) return null

        var homeObj: JSONObject? = null
        var awayObj: JSONObject? = null
        for (i in 0 until competitors.length()) {
            val c = competitors.optJSONObject(i) ?: continue
            if (c.optString("homeAway").equals("home", ignoreCase = true)) homeObj = c
            else awayObj = c
        }
        val home = homeObj ?: competitors.optJSONObject(0) ?: return null
        val away = awayObj ?: competitors.optJSONObject(1) ?: return null

        val homeTeamObj = home.optJSONObject("team")
        val awayTeamObj = away.optJSONObject("team")
        val homeName = homeTeamObj?.optString("shortDisplayName").orEmpty()
            .ifBlank { homeTeamObj?.optString("displayName").orEmpty() }.trim()
        val awayName = awayTeamObj?.optString("shortDisplayName").orEmpty()
            .ifBlank { awayTeamObj?.optString("displayName").orEmpty() }.trim()
        if (homeName.isBlank() || awayName.isBlank()) return null

        val statusObj = comp.optJSONObject("status") ?: ev.optJSONObject("status")
        val statusType = statusObj?.optJSONObject("type")
        val stateRaw = statusType?.optString("state").orEmpty().lowercase(Locale.ROOT)
        val statusState = when (stateRaw) {
            "in" -> MatchStatusState.IN
            "post" -> MatchStatusState.POST
            else -> MatchStatusState.PRE
        }
        // ESPN reports these as "post", like a finished match.
        val statusName = statusType?.optString("name").orEmpty().uppercase(Locale.ROOT)
        val calledOff = statusState != MatchStatusState.IN &&
            (statusName.contains("POSTPONED") || statusName.contains("CANCEL"))
        val shortDetail = statusType?.optString("shortDetail").orEmpty()
        val displayClock = statusObj?.optString("displayClock").orEmpty()
        val translatedDetail = translateStatusHe(statusState, shortDetail, displayClock)

        val kickoffMs = parseIsoDate(ev.optString("date"))
        val venue = comp.optJSONObject("venue")?.optString("fullName").orEmpty()

        val broadcasts = mutableListOf<String>()
        val broadcastsArr = comp.optJSONArray("broadcasts")
        if (broadcastsArr != null) {
            for (b in 0 until broadcastsArr.length()) {
                val names = broadcastsArr.optJSONObject(b)?.optJSONArray("names") ?: continue
                for (n in 0 until names.length()) {
                    names.optString(n).takeIf { it.isNotBlank() }?.let { broadcasts.add(it) }
                }
            }
        }

        return FootballFixture(
            eventId = eventId,
            leagueSlug = leagueSlug,
            leagueNameHe = leagueHe,
            homeTeam = homeName,
            awayTeam = awayName,
            homeLogo = homeTeamObj?.optString("logo").orEmpty(),
            awayLogo = awayTeamObj?.optString("logo").orEmpty(),
            homeScore = home.optString("score", "0").ifBlank { "0" },
            awayScore = away.optString("score", "0").ifBlank { "0" },
            statusState = statusState,
            statusDetail = translatedDetail,
            kickoffMs = kickoffMs,
            venue = venue,
            broadcasts = broadcasts.distinct(),
            homeTeamId = homeTeamObj?.optString("id").orEmpty(),
            awayTeamId = awayTeamObj?.optString("id").orEmpty(),
            homeTeamFull = homeTeamObj?.optString("displayName").orEmpty().trim(),
            awayTeamFull = awayTeamObj?.optString("displayName").orEmpty().trim(),
            homeAbbr = homeTeamObj?.optString("abbreviation").orEmpty(),
            awayAbbr = awayTeamObj?.optString("abbreviation").orEmpty(),
            homeColor = homeTeamObj?.optString("color").orEmpty(),
            awayColor = awayTeamObj?.optString("color").orEmpty(),
            homeAltColor = homeTeamObj?.optString("alternateColor").orEmpty(),
            awayAltColor = awayTeamObj?.optString("alternateColor").orEmpty(),
            calledOff = calledOff,
            isHalfTime = statusState == MatchStatusState.IN && HalfTime.isEspnHalfTime(statusName, shortDetail)
        )
    }

    private fun parseHeaderFixture(root: JSONObject, fallback: FootballFixture): FootballFixture? {
        val header = root.optJSONObject("header") ?: return null
        val comps = header.optJSONArray("competitions") ?: return null
        val comp = comps.optJSONObject(0) ?: return null
        val competitors = comp.optJSONArray("competitors") ?: return null
        var homeScore = fallback.homeScore
        var awayScore = fallback.awayScore
        for (i in 0 until competitors.length()) {
            val c = competitors.optJSONObject(i) ?: continue
            val sc = c.optString("score").takeIf { it.isNotBlank() } ?: continue
            if (c.optString("homeAway").equals("home", ignoreCase = true)) homeScore = sc
            else awayScore = sc
        }
        val statusObj = comp.optJSONObject("status")
        val statusType = statusObj?.optJSONObject("type")
        val stateRaw = statusType?.optString("state").orEmpty().lowercase(Locale.ROOT)
        val statusState = when (stateRaw) {
            "in" -> MatchStatusState.IN
            "post" -> MatchStatusState.POST
            else -> fallback.statusState
        }
        val detail = translateStatusHe(
            statusState,
            statusType?.optString("shortDetail").orEmpty(),
            statusObj?.optString("displayClock").orEmpty()
        )
        return fallback.copy(
            homeScore = homeScore,
            awayScore = awayScore,
            statusState = statusState,
            statusDetail = detail,
            isHalfTime = statusState == MatchStatusState.IN && HalfTime.isEspnHalfTime(
                statusType?.optString("name").orEmpty(),
                statusType?.optString("shortDetail").orEmpty()
            )
        )
    }

    internal fun parseTeamStats(teamsArr: JSONArray?): List<MatchStatRow> {
        if (teamsArr == null || teamsArr.length() < 2) return emptyList()
        val t0 = teamsArr.optJSONObject(0) ?: return emptyList()
        val t1 = teamsArr.optJSONObject(1) ?: return emptyList()
        val (homeObj, awayObj) = if (t0.optString("homeAway").equals("away", ignoreCase = true)) {
            t1 to t0
        } else {
            t0 to t1
        }
        val homeStats = extractStatsMap(homeObj.optJSONArray("statistics"))
        val awayStats = extractStatsMap(awayObj.optJSONArray("statistics"))
        return buildStatRows(homeStats, awayStats)
    }

    internal fun buildStatRows(homeStats: Map<String, String>, awayStats: Map<String, String>): List<MatchStatRow> {
        fun num(v: String?): Float? = v?.replace("%", "")?.trim()?.toFloatOrNull()
        fun fmt(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
        fun row(label: String, h: Float, a: Float, suffix: String = ""): MatchStatRow {
            val sum = h + a
            return MatchStatRow(
                labelHe = label,
                homeValue = fmt(h) + suffix,
                awayValue = fmt(a) + suffix,
                homeFraction = if (sum <= 0f) 0.5f else (h / sum)
            )
        }
        val out = mutableListOf<MatchStatRow>()
        val hPos = num(homeStats["possessionPct"])
        val aPos = num(awayStats["possessionPct"])
        if (hPos != null) {
            val h = kotlin.math.round(hPos)
            val a = aPos?.let { kotlin.math.round(it) } ?: (100f - h)
            out += row(STAT_POSSESSION, h, a, "%")
        }
        val hXg = num(homeStats["expectedGoals"])
        val aXg = num(awayStats["expectedGoals"])
        if (hXg != null && aXg != null) {
            out += MatchStatRow(
                labelHe = "שערים צפויים",
                homeValue = String.format(Locale.US, "%.2f", hXg),
                awayValue = String.format(Locale.US, "%.2f", aXg),
                homeFraction = if (hXg + aXg <= 0f) 0.5f else hXg / (hXg + aXg)
            )
        }
        val counted = listOf(
            "totalShots" to "בעיטות",
            "shotsOnTarget" to "בעיטות למסגרת",
            "wonCorners" to "קרנות",
            "saves" to "הצלות",
            "offsides" to "נבדלים",
            "foulsCommitted" to "עבירות",
            "yellowCards" to "כרטיסים צהובים",
            "redCards" to "כרטיסים אדומים"
        )
        for ((key, label) in counted) {
            val h = num(homeStats[key]) ?: continue
            val a = num(awayStats[key]) ?: 0f
            if (key == "redCards" && h == 0f && a == 0f) continue
            out += row(label, h, a)
        }
        val hPasses = num(homeStats["totalPasses"])
        val aPasses = num(awayStats["totalPasses"])
        if (hPasses != null && aPasses != null && hPasses + aPasses > 0f) {
            out += row("מסירות", hPasses, aPasses)
            val hAcc = num(homeStats["accuratePasses"])
            val aAcc = num(awayStats["accuratePasses"])
            if (hAcc != null && aAcc != null && hPasses > 0f && aPasses > 0f) {
                out += row(
                    "דיוק מסירות",
                    kotlin.math.round(hAcc * 100f / hPasses),
                    kotlin.math.round(aAcc * 100f / aPasses),
                    "%"
                )
            }
        }
        return out
    }

    internal fun extractStatsMap(arr: JSONArray?): Map<String, String> {
        if (arr == null) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name")
            val display = obj.optString("displayValue")
            if (name.isNotBlank() && display.isNotBlank()) {
                map[name] = display
            }
        }
        return map
    }

    internal fun parseRosterPlayers(arr: JSONArray?): List<LineupPlayer> {
        if (arr == null) return emptyList()
        val out = ArrayList<LineupPlayer>(arr.length())
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val athlete = p.optJSONObject("athlete") ?: continue
            val name = athlete.optString("displayName").ifBlank { athlete.optString("shortName") }
            if (name.isBlank()) continue
            val jersey = p.optString("jersey").ifBlank { athlete.optString("jersey") }
            val pos = p.optJSONObject("position")?.optString("abbreviation").orEmpty()
            val isStarter = p.optBoolean("starter", false)
            var goals = 0
            var yellows = 0
            var reds = 0
            var subMinute = ""
            val plays = p.optJSONArray("plays")
            if (plays != null) {
                for (k in 0 until plays.length()) {
                    val play = plays.optJSONObject(k) ?: continue
                    val minute = play.optJSONObject("clock")?.optString("displayValue").orEmpty()
                    if (play.optBoolean("didScore", false) && !play.optBoolean("ownGoal", false)) goals++
                    if (play.optBoolean("yellowCard", false)) yellows++
                    if (play.optBoolean("redCard", false)) reds++
                    if (play.optBoolean("substitution", false)) subMinute = minute
                }
            }
            out.add(
                LineupPlayer(
                    name = name,
                    jersey = jersey,
                    position = pos,
                    isStarter = isStarter,
                    shortName = athlete.optString("shortName"),
                    formationPlace = p.optString("formationPlace").toIntOrNull() ?: 0,
                    goals = goals,
                    yellowCards = yellows,
                    redCards = reds,
                    subbedIn = p.optBoolean("subbedIn", false),
                    subbedOut = p.optBoolean("subbedOut", false),
                    subMinute = subMinute
                )
            )
        }
        return out
    }

    internal fun parseKeyEvents(arr: JSONArray?, fixture: FootballFixture): List<MatchTimelineEvent> {
        if (arr == null) return emptyList()
        val out = ArrayList<MatchTimelineEvent>()
        for (i in 0 until arr.length()) {
            val ev = arr.optJSONObject(i) ?: continue
            val typeObj = ev.optJSONObject("type")
            val typeText = typeObj?.optString("text").orEmpty().lowercase(Locale.ROOT)
            val typeKey = typeObj?.optString("type").orEmpty().lowercase(Locale.ROOT)
            val mappedType = when {
                typeText.contains("own goal") || typeKey.contains("own-goal") -> "GOAL"
                typeText.contains("goal") || typeKey.startsWith("goal") || ev.optBoolean("scoringPlay", false) -> "GOAL"
                typeText.contains("penalty") && typeText.contains("scored") -> "GOAL"
                typeText.contains("red card") || typeKey.contains("red-card") -> "RED"
                typeText.contains("yellow card") || typeKey.contains("yellow-card") -> "YELLOW"
                typeText.contains("substitution") || typeKey == "substitution" -> "SUB"
                else -> continue
            }
            val clock = ev.optJSONObject("clock")
            val minute = clock?.optString("displayValue").orEmpty()
            val seconds = clock?.optDouble("value", 0.0)?.toInt() ?: 0
            val teamObj = ev.optJSONObject("team")
            val teamId = teamObj?.optString("id").orEmpty()
            val teamName = teamObj?.optString("displayName").orEmpty()
            val participants = ev.optJSONArray("participants")
            fun participant(idx: Int): String = participants?.optJSONObject(idx)
                ?.optJSONObject("athlete")
                ?.optString("displayName")
                .orEmpty()
            val playerName = participant(0)
                .ifBlank { ev.optString("shortText").ifBlank { ev.optString("text") } }
            val isHome = when {
                teamId.isNotBlank() && fixture.homeTeamId.isNotBlank() -> teamId == fixture.homeTeamId
                teamId.isNotBlank() && fixture.awayTeamId.isNotBlank() -> teamId != fixture.awayTeamId
                else -> teamName.isNotBlank() && listOf(fixture.homeTeam, fixture.homeTeamFull)
                    .filter { it.isNotBlank() }
                    .any { teamName.contains(it, ignoreCase = true) || it.contains(teamName, ignoreCase = true) }
            }
            out.add(
                MatchTimelineEvent(
                    minute = minute,
                    type = mappedType,
                    playerName = playerName.take(64),
                    teamName = teamName,
                    isHomeTeam = isHome,
                    secondaryPlayer = participant(1).take(64),
                    isPenalty = mappedType == "GOAL" && (typeText.contains("penalty") || typeKey.contains("penalty")),
                    isOwnGoal = mappedType == "GOAL" && (typeText.contains("own goal") || typeKey.contains("own-goal")),
                    clockSeconds = seconds,
                    period = ev.optJSONObject("period")?.optInt("number", 0) ?: 0
                )
            )
        }
        // Newest first: while the match is live the latest event is what matters. ESPN lists events
        // oldest first, so the feed order breaks ties (stoppage time keeps the clock at 45:00).
        return out.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<MatchTimelineEvent>> { it.value.period }
                    .thenByDescending { it.value.clockSeconds }
                    .thenByDescending { it.index }
            )
            .map { it.value }
    }

    private fun translateStatusHe(
        state: MatchStatusState,
        shortDetail: String,
        clock: String
    ): String {
        val lower = shortDetail.lowercase(Locale.ROOT)
        return when (state) {
            MatchStatusState.IN -> when {
                HalfTime.isHalfTimeText(shortDetail) -> "מחצית"
                clock.isNotBlank() -> clock
                shortDetail.isNotBlank() -> shortDetail
                else -> "חי"
            }
            MatchStatusState.POST -> when {
                lower.contains("pen") -> "סיום (פנדלים)"
                lower.contains("aet") -> "סיום (הארכה)"
                else -> "סיום"
            }
            MatchStatusState.PRE -> ""
        }
    }

    private fun parseIsoDate(raw: String): Long {
        if (raw.isBlank()) return 0L
        for (fmt in isoUtcFormats) {
            val parsed = runCatching { synchronized(fmt) { fmt.parse(raw)?.time } }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }
}

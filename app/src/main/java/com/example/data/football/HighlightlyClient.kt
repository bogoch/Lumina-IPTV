package com.example.data.football

import com.example.data.net.stringLimited
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** How much of the daily Highlightly allowance (100 requests on the free plan) a call may spend. */
enum class QuotaUse {
    /** Never call the API: answer from what is already cached. */
    CACHE_ONLY,

    /** Looking days ahead: only a cup's season may be fetched, one request for all the days. */
    SEASON_ONLY,

    /** The viewer opened the football hub or the stats screen. */
    USER
}

data class HighlightlyUsage(
    val limit: Int? = null,
    val remaining: Int? = null,
    val updatedAtMs: Long = 0L,
    val status: Status = Status.UNKNOWN
) {
    enum class Status { UNKNOWN, OK, INVALID_KEY, EXHAUSTED, ERROR }
}

/**
 * Highlightly calls with caching, so a day of use fits the free plan:
 * fixtures for a day are one request, kept 3 minutes while a match is live and longer otherwise;
 * match details (score, events, statistics) are one request, kept 3 minutes while live and for
 * good once finished; lineups are fetched once. A cup's season is one request, twice a day at most,
 * and a day without cup matches costs nothing more.
 */
class HighlightlyClient(
    private val okHttpClient: OkHttpClient,
    private val keyProvider: () -> String,
    private val statRows: (Map<String, String>, Map<String, String>) -> List<MatchStatRow>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val baseUrl: String = Highlightly.BASE_URL
) {
    companion object {
        const val LIVE_TTL_MS = 3 * 60_000L
        const val TODAY_TTL_MS = 30 * 60_000L
        const val OTHER_DAY_TTL_MS = 6 * 60 * 60_000L
        const val SEASON_TTL_MS = 12 * 60 * 60_000L
        const val UPCOMING_DETAIL_TTL_MS = 10 * 60_000L

        private const val LIVE_WINDOW_MS = 3 * 60 * 60_000L
        private const val LINEUP_LEAD_MS = 90 * 60_000L
    }

    private val _usage = MutableStateFlow(HighlightlyUsage())
    val usage: StateFlow<HighlightlyUsage> = _usage.asStateFlow()

    val hasKey: Boolean get() = keyProvider().isNotBlank()

    private val mutex = Mutex()

    private data class DayEntry(val fetchedAtMs: Long, val fixtures: List<FootballFixture>)
    /** [fixtures] is null when the season didn't fit in one answer, so it can't tell which days are free. */
    private data class SeasonEntry(val fetchedAtMs: Long, val fixtures: List<FootballFixture>?)
    private data class DetailEntry(val fetchedAtMs: Long, val details: FootballMatchDetails)

    private val dayCache = HashMap<String, DayEntry>()
    private val seasonCache = HashMap<String, SeasonEntry>()
    private val detailCache = HashMap<String, DetailEntry>()
    private val lineupCache = HashMap<String, Pair<Highlightly.TeamLineup, Highlightly.TeamLineup>>()

    /** Forgets the usage status, e.g. after the viewer enters a new key. */
    fun resetUsage() {
        _usage.value = HighlightlyUsage()
    }

    private fun isLiveIsh(f: FootballFixture, now: Long): Boolean =
        f.isLive || (f.isUpcoming && f.kickoffMs in 1..now && now - f.kickoffMs < LIVE_WINDOW_MS)

    private fun localDay(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))

    /** False when the allowance ran out today, or the key was refused. */
    private fun canSpend(): Boolean {
        val u = _usage.value
        if (u.status == HighlightlyUsage.Status.INVALID_KEY) return false
        val sameDay = u.updatedAtMs > 0 && localDay(u.updatedAtMs) == localDay(clock())
        if (sameDay && u.status == HighlightlyUsage.Status.EXHAUSTED) return false
        return !(sameDay && u.remaining != null && u.remaining <= 0)
    }

    /**
     * Fixtures of one league on [day] (yyyy-MM-dd, device time zone). Null when Highlightly has no
     * answer (no key, nothing cached, or the call failed), so the caller can use another source.
     * Postponed and cancelled matches are included, marked [FootballFixture.calledOff].
     */
    suspend fun scoreboard(leagueSlug: String, leagueHe: String, day: String, use: QuotaUse): List<FootballFixture>? {
        val leagueId = Highlightly.leagueIds[leagueSlug] ?: return null
        if (!hasKey) return null
        return mutex.withLock {
            val cacheKey = "$leagueSlug|$day"
            val now = clock()
            if (leagueSlug in Highlightly.seasonInOneRequest) {
                val season = seasonOf(leagueSlug, leagueHe, leagueId, day, use) ?: return@withLock dayCache[cacheKey]?.fixtures
                val fromSeason = season.fixtures?.let { all -> DayEntry(season.fetchedAtMs, all.filter { localDay(it.kickoffMs) == day }) }
                // At equal times the day's entry came from this list, and may hold a newer score (see details).
                val held = dayCache[cacheKey]
                if (fromSeason != null && (held == null || fromSeason.fetchedAtMs > held.fetchedAtMs)) dayCache[cacheKey] = fromSeason
                // The list knows the day as long as none of its matches began since.
                if (fromSeason != null && fromSeason.fixtures.none { !it.isFinished && it.kickoffMs <= now }) {
                    return@withLock dayCache[cacheKey]?.fixtures
                }
            }
            val entry = dayCache[cacheKey]
            val age = entry?.let { now - it.fetchedAtMs } ?: Long.MAX_VALUE
            val live = entry?.fixtures?.any { isLiveIsh(it, now) } == true
            val shouldFetch = when (use) {
                QuotaUse.CACHE_ONLY, QuotaUse.SEASON_ONLY -> false
                QuotaUse.USER -> {
                    val ttl = when {
                        live -> LIVE_TTL_MS
                        day == localDay(now) -> TODAY_TTL_MS
                        else -> OTHER_DAY_TTL_MS
                    }
                    age >= ttl
                }
            }
            if (!shouldFetch || !canSpend()) return@withLock entry?.fixtures
            val url = "$baseUrl/matches".toHttpUrl().newBuilder()
                .addQueryParameter("leagueId", leagueId)
                .addQueryParameter("date", day)
                .addQueryParameter("timezone", TimeZone.getDefault().id)
                .build()
                .toString()
            val body = get(url) ?: return@withLock entry?.fixtures
            val parsed = runCatching { Highlightly.parseMatchList(body, leagueSlug, leagueHe, leagueId, includeCalledOff = true) }.getOrNull()
                ?: return@withLock entry?.fixtures
            dayCache[cacheKey] = DayEntry(now, parsed)
            parsed
        }
    }

    /** All the matches of a cup in the season of [day]. Null when it was never fetched. */
    private suspend fun seasonOf(leagueSlug: String, leagueHe: String, leagueId: String, day: String, use: QuotaUse): SeasonEntry? {
        val year = Highlightly.seasonOf(day)
        val cacheKey = "$leagueSlug|$year"
        val entry = seasonCache[cacheKey]
        val now = clock()
        if (entry != null && now - entry.fetchedAtMs < SEASON_TTL_MS) return entry
        if (use == QuotaUse.CACHE_ONLY || !canSpend()) return entry
        val url = "$baseUrl/matches".toHttpUrl().newBuilder()
            .addQueryParameter("leagueId", leagueId)
            .addQueryParameter("season", year.toString())
            .addQueryParameter("limit", Highlightly.PAGE_SIZE.toString())
            .build()
            .toString()
        val body = get(url) ?: return entry
        val fresh = runCatching {
            val all = Highlightly.parseMatchList(body, leagueSlug, leagueHe, leagueId, includeCalledOff = true)
            SeasonEntry(now, all.takeIf { Highlightly.isWholeList(body) })
        }.getOrNull() ?: return entry
        seasonCache[cacheKey] = fresh
        return fresh
    }

    /** When the cached fixtures of [leagueSlug] on [day] were fetched from Highlightly. Null when none are cached. */
    suspend fun scoreboardFetchedAtMs(leagueSlug: String, day: String): Long? =
        mutex.withLock { dayCache["$leagueSlug|$day"]?.fetchedAtMs }

    /** Score, events, statistics and lineups of a Highlightly fixture. Null when not available. */
    suspend fun details(fixture: FootballFixture, use: QuotaUse): FootballMatchDetails? {
        if (!fixture.eventId.startsWith(Highlightly.ID_PREFIX)) return null
        val id = fixture.eventId.removePrefix(Highlightly.ID_PREFIX)
        if (!hasKey) return detailCache[id]?.details
        return mutex.withLock {
            val entry = detailCache[id]
            val now = clock()
            val known = entry?.details?.fixture ?: fixture
            val ttl = when {
                known.isFinished && entry != null && entry.details.events.isNotEmpty() -> Long.MAX_VALUE
                known.isFinished -> OTHER_DAY_TTL_MS
                isLiveIsh(known, now) -> LIVE_TTL_MS
                else -> UPCOMING_DETAIL_TTL_MS
            }
            val age = entry?.let { now - it.fetchedAtMs } ?: Long.MAX_VALUE
            if (use != QuotaUse.USER || age < ttl || !canSpend()) return@withLock entry?.details

            val matchBody = get("$baseUrl/matches/$id") ?: return@withLock entry?.details
            val match = runCatching {
                val arr = JSONArray(matchBody)
                arr.optJSONObject(0)
            }.getOrNull() ?: return@withLock entry?.details
            val fresh = Highlightly.parseMatch(match, fixture.leagueSlug, fixture.leagueNameHe)
                ?.copy(broadcasts = fixture.broadcasts)
                ?: fixture
            val eventsArr = match.optJSONArray("events")

            var lineups = lineupCache[id]
            val lineupsDue = !fresh.isUpcoming || (fresh.kickoffMs > 0 && fresh.kickoffMs - now < LINEUP_LEAD_MS)
            if (lineups == null && lineupsDue && canSpend()) {
                lineups = get("$baseUrl/lineups/$id")?.let { Highlightly.parseLineups(it) }
                if (lineups != null) lineupCache[id] = lineups
            }

            val stats = Highlightly.statsMaps(match.optJSONArray("statistics"), fresh)
                ?.let { (h, a) -> statRows(h, a) }
                .orEmpty()
            val details = FootballMatchDetails(
                fixture = fresh,
                events = Highlightly.parseEvents(eventsArr, fresh),
                recap = MatchRecap.fromMinutes(Highlightly.bigMinutes(eventsArr), fresh.kickoffMs),
                stats = stats,
                homeFormation = lineups?.first?.formation.orEmpty(),
                awayFormation = lineups?.second?.formation.orEmpty(),
                homeStarters = Highlightly.annotate(lineups?.first?.starters.orEmpty(), eventsArr),
                homeSubs = Highlightly.annotate(lineups?.first?.subs.orEmpty(), eventsArr),
                awayStarters = Highlightly.annotate(lineups?.second?.starters.orEmpty(), eventsArr),
                awaySubs = Highlightly.annotate(lineups?.second?.subs.orEmpty(), eventsArr)
            )
            detailCache[id] = DetailEntry(now, details)
            // Keep the day's list in step, so the hub shows the fresh score without another request.
            for ((k, day) in dayCache) {
                if (day.fixtures.any { it.eventId == fresh.eventId }) {
                    dayCache[k] = day.copy(fixtures = day.fixtures.map { if (it.eventId == fresh.eventId) fresh else it })
                }
            }
            details
        }
    }

    private suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
        val key = keyProvider().trim()
        if (key.isBlank()) return@withContext null
        val req = Request.Builder()
            .url(url)
            .header("x-rapidapi-key", key)
            .header("Accept", "application/json")
            .get()
            .build()
        runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                val now = clock()
                val limit = resp.header("x-ratelimit-requests-limit")?.trim()?.toIntOrNull()
                val remaining = resp.header("x-ratelimit-requests-remaining")?.trim()?.toIntOrNull()
                val status = when {
                    resp.code == 401 || resp.code == 403 -> HighlightlyUsage.Status.INVALID_KEY
                    resp.code == 429 -> HighlightlyUsage.Status.EXHAUSTED
                    resp.isSuccessful -> HighlightlyUsage.Status.OK
                    else -> HighlightlyUsage.Status.ERROR
                }
                val prev = _usage.value
                _usage.value = HighlightlyUsage(
                    limit = limit ?: prev.limit,
                    remaining = if (status == HighlightlyUsage.Status.EXHAUSTED) 0 else remaining ?: prev.remaining,
                    updatedAtMs = now,
                    status = status
                )
                if (!resp.isSuccessful) return@use null
                resp.body?.stringLimited()?.takeIf { it.isNotBlank() }
            }
        }.getOrElse {
            _usage.value = _usage.value.copy(status = HighlightlyUsage.Status.ERROR, updatedAtMs = clock())
            null
        }
    }
}

package com.example.widget

import com.example.data.football.FootballApiClient.ScoreboardDay
import com.example.data.football.FootballFixture
import com.example.data.football.QuotaUse
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The days after tomorrow, for the widget only: a followed team often has no match today or
 * tomorrow. Free sources only (Highlightly from cache), one day after another, and at most once
 * in [MIN_GAP_MS] for the same leagues and teams.
 */
object NextMatchDays {
    private val DAYS = 2..6
    private const val MIN_GAP_MS = 12 * 3_600_000L

    /** The last load that found matches: when, and for which leagues and teams. */
    data class LastLoad(val atMs: Long, val followed: String)

    /** Where [LastLoad] is kept. */
    interface Log {
        suspend fun read(): LastLoad?
        suspend fun write(load: LastLoad)

        object None : Log {
            override suspend fun read(): LastLoad? = null
            override suspend fun write(load: LastLoad) = Unit
        }
    }

    suspend fun load(
        leagues: Set<String>,
        teams: Set<String>,
        log: Log,
        fetch: suspend (leagues: Set<String>, dayOffset: Int, quota: QuotaUse) -> ScoreboardDay,
        publish: suspend (List<FootballFixture>) -> Unit,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (teams.isEmpty()) return
        val followed = "${leagues.sorted()} ${teams.sorted()}"
        val last = log.read()
        if (last != null && last.followed == followed && nowMs - last.atMs in 0 until MIN_GAP_MS) return
        var found = false
        for (day in DAYS) {
            val matches = runCatching { fetch(leagues, day, QuotaUse.CACHE_ONLY) }.getOrNull()?.withCalledOff.orEmpty()
            // The teams changed meanwhile: the next load takes over.
            currentCoroutineContext().ensureActive()
            if (matches.isEmpty()) continue
            found = true
            publish(matches)
        }
        // A failed load looks like an empty one, so an offline start must not block the next.
        if (found) log.write(LastLoad(nowMs, followed))
    }
}

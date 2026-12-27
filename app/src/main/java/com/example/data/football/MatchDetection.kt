package com.example.data.football

import com.example.data.local.CachedEpgEntity

/**
 * Works out which football match a live channel is showing, from the channel's EPG
 * (Israeli guides write "ישיר! הפועל ב''ש - יובנטוס", descriptions use full names) and
 * the day's ESPN fixtures. Pure logic, so it can be unit tested with real guide text.
 */
object MatchDetection {

    data class Candidate(
        val fixture: FootballFixture,
        /** 100 = both teams named in the program airing now; lower = weaker evidence. */
        val score: Int,
        val bothTeams: Boolean
    )

    const val STRONG = 100
    private const val ONE_TEAM = 45

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE

    private val replayMarkers = listOf(
        "שידור חוזר", "חוזר:", "תקציר", "תקצירים", "המיטב", "סיכום המחזור", "highlights", "replay", "rerun", "classic"
    ).map { TeamNames.normalize(it) }

    private val otherSportMarkers = listOf(
        "כדורסל", "יורוליג", "יורוקאפ", "nba", "euroleague", "basketball", "כדוריד", "handball", "כדורעף", "volleyball", "טניס", "tennis"
    ).map { TeamNames.normalize(it) }

    /** [text] as [TeamNames.normalize] gives it. Clubs share their names with basketball teams. */
    fun isOtherSport(text: String): Boolean = otherSportMarkers.any { TeamNames.containsTerm(text, it) }

    fun isReplay(text: String): Boolean =
        replayMarkers.any { TeamNames.containsTerm(text, it) } && !TeamNames.containsTerm(text, "ישיר")

    private fun programText(p: CachedEpgEntity) = TeamNames.normalize("${p.title} ${p.description}")

    /**
     * Ranks [fixtures] by how likely they are to be on the channel, best first. Only fixtures with
     * some evidence are returned.
     */
    fun rank(
        fixtures: List<FootballFixture>,
        programs: List<CachedEpgEntity>,
        channelName: String,
        nowMs: Long
    ): List<Candidate> {
        if (fixtures.isEmpty()) return emptyList()
        val current = programs.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
        val upcoming = programs.firstOrNull { it.startTimeMs > nowMs && it.startTimeMs <= nowMs + 30 * MINUTE }
        val justEnded = programs.lastOrNull { it.endTimeMs <= nowMs && it.endTimeMs >= nowMs - 20 * MINUTE }

        // Program to look at, and how much to trust it.
        val windows = buildList {
            current?.let { add(it to 1.0) }
            // A match often overruns its EPG slot, so the slot that just ended still counts.
            justEnded?.let { add(it to 0.8) }
            upcoming?.let { add(it to 0.6) }
        }
        val channelText = TeamNames.normalize(channelName)

        val out = mutableListOf<Candidate>()
        for (fx in fixtures) {
            if (fx.isFinished && nowMs - fx.kickoffMs > 3 * HOUR) continue
            val homeTerms = TeamNames.searchTerms(fx.homeTeamFull, fx.homeTeam)
            val awayTerms = TeamNames.searchTerms(fx.awayTeamFull, fx.awayTeam)
            val fixtureClubs = TeamNames.entriesFor(fx.homeTeamFull, fx.homeTeam) +
                TeamNames.entriesFor(fx.awayTeamFull, fx.awayTeam)

            var best = 0
            var both = false
            for ((prog, weight) in windows) {
                if (!timesFit(fx, prog, nowMs)) continue
                val text = programText(prog)
                if (isOtherSport(text)) continue
                val isReplay = isReplay(text)
                if (isReplay && !fx.isLive) continue
                val home = homeTerms.any { TeamNames.containsTerm(text, it) }
                val away = awayTerms.any { TeamNames.containsTerm(text, it) }
                val score = when {
                    home && away -> STRONG
                    home || away -> {
                        // One team named, but the program also names a club that isn't playing in
                        // this fixture: it's a different match (e.g. "יובנטוס מארחת את אודינזה").
                        val strangers = TeamNames.clubsMentioned(text).filter { it !in fixtureClubs }
                        if (strangers.isNotEmpty() || isReplay) 0 else ONE_TEAM
                    }
                    else -> 0
                }
                val weighted = (score * weight).toInt()
                if (weighted > best) {
                    best = weighted
                    both = home && away
                }
            }
            // Club channels ("Juventus TV", "MUTV") show their own team.
            if (best == 0 && (fx.isLive || kotlin.math.abs(fx.kickoffMs - nowMs) <= HOUR)) {
                val home = homeTerms.any { it.length >= 4 && TeamNames.containsTerm(channelText, it) }
                val away = awayTerms.any { it.length >= 4 && TeamNames.containsTerm(channelText, it) }
                if (home xor away) best = 30
            }
            if (best > 0) out += Candidate(fx, best, both)
        }
        return out.sortedWith(
            compareByDescending<Candidate> { it.score }
                .thenByDescending { it.fixture.isLive }
                .thenBy { kotlin.math.abs(it.fixture.kickoffMs - nowMs) }
        )
    }

    /** The match on the channel, or null when the evidence is missing or ambiguous. */
    fun detect(
        fixtures: List<FootballFixture>,
        programs: List<CachedEpgEntity>,
        channelName: String,
        nowMs: Long
    ): FootballFixture? {
        val ranked = rank(fixtures, programs, channelName, nowMs)
        val top = ranked.firstOrNull() ?: return null
        val second = ranked.getOrNull(1)
        if (top.score < 30) return null
        if (second != null && second.score == top.score && !top.bothTeams) return null
        return top.fixture
    }

    /** A live match airs inside its program slot; the slot can start up to an hour before kickoff. */
    private fun timesFit(fx: FootballFixture, prog: CachedEpgEntity, nowMs: Long): Boolean {
        if (fx.kickoffMs <= 0L) return fx.isLive
        val startsBeforeSlotEnds = fx.kickoffMs <= prog.endTimeMs + 15 * MINUTE
        val notLongBeforeSlot = fx.kickoffMs >= prog.startTimeMs - 75 * MINUTE
        if (!startsBeforeSlotEnds || !notLongBeforeSlot) return false
        return fx.isLive || fx.isUpcoming || nowMs - fx.kickoffMs <= 3 * HOUR
    }
}

package com.example.data.football

/**
 * The names both teams of a fixture can appear under in guide text, and the test of how
 * strongly a program's title + description point at the fixture.
 *
 * Names come from [TeamNames] (Hebrew + English, normalised). Matching is on whole words
 * after [TeamNames.normalize], so accents ("Alavés"), quotes ("ב''ש") and Hebrew prefix letters
 * ("לבאנטה מארחת את דפורטיבו אלאבס") don't get in the way, and short names don't match
 * inside longer words. Hebrew spelling variants ("לאבנטה") match through skeletons, but only
 * count when both teams are found.
 */
internal class FixtureTeamTerms private constructor(
    val homeTerms: Set<String>,
    val awayTerms: Set<String>
) {
    val isEmpty: Boolean get() = homeTerms.isEmpty() || awayTerms.isEmpty()

    fun evidenceIn(rawText: String): MatchStreamMatcher.Evidence {
        if (isEmpty || rawText.isBlank()) return MatchStreamMatcher.Evidence.NONE
        val text = TeamNames.normalize(rawText)
        val homeExact = homeTerms.any { TeamNames.containsTerm(text, it) }
        val awayExact = awayTerms.any { TeamNames.containsTerm(text, it) }
        if (homeExact && awayExact) return MatchStreamMatcher.Evidence.BOTH
        val sk = TeamNames.skeleton(text)
        val homeAny = homeExact || homeTerms.any { TeamNames.containsTermLoose(sk, it) }
        val awayAny = awayExact || awayTerms.any { TeamNames.containsTermLoose(sk, it) }
        return when {
            homeAny && awayAny -> MatchStreamMatcher.Evidence.BOTH
            homeExact || awayExact -> MatchStreamMatcher.Evidence.ONE
            else -> MatchStreamMatcher.Evidence.NONE
        }
    }

    companion object {
        fun of(fixture: FootballFixture): FixtureTeamTerms {
            val home = termsFor(fixture.homeTeamFull, fixture.homeTeam)
            val away = termsFor(fixture.awayTeamFull, fixture.awayTeam)
            // A word both sides share ("real", "united") says nothing about which match it is.
            val shared = home intersect away
            return FixtureTeamTerms(home - shared, away - shared)
        }

        private fun termsFor(full: String, short: String): Set<String> {
            val fromTable = TeamNames.searchTerms(full, short)
            if (TeamNames.entriesFor(full, short).isNotEmpty()) return fromTable
            // Club not in the table: fall back to the older alias list (exact substring rules there
            // are looser, so only whole normalised words of 3+ letters are kept).
            val legacy = (FootballDirectory.hebrewAliasesForTeam(short) + FootballDirectory.hebrewAliasesForTeam(full))
                .map { TeamNames.normalize(it) }
                .filter { it.length >= 3 }
            return fromTable + legacy
        }
    }
}

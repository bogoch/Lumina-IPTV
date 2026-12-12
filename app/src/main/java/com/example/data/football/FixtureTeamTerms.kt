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

    // Skeletons of the Hebrew names, for spelling variants; built once per fixture.
    private val homeLoose = homeTerms.mapNotNull { looseForm(it) }
    private val awayLoose = awayTerms.mapNotNull { looseForm(it) }

    fun evidenceIn(rawText: String): MatchStreamMatcher.Evidence {
        if (isEmpty || rawText.isBlank()) return MatchStreamMatcher.Evidence.NONE
        val text = GuideText.of(rawText)
        val homeExact = homeTerms.any { text.has(it) }
        val awayExact = awayTerms.any { text.has(it) }
        if (homeExact && awayExact) return MatchStreamMatcher.Evidence.BOTH
        val homeAny = homeExact || homeLoose.any { text.hasLoose(it) }
        val awayAny = awayExact || awayLoose.any { text.hasLoose(it) }
        return when {
            homeAny && awayAny -> MatchStreamMatcher.Evidence.BOTH
            homeExact || awayExact -> MatchStreamMatcher.Evidence.ONE
            else -> MatchStreamMatcher.Evidence.NONE
        }
    }

    companion object {
        /** Skeleton of a Hebrew term for [TeamNames.containsTermLoose]-style matching, or null. */
        private fun looseForm(term: String): String? {
            if (term.none { it in '\u0590'..'\u05FF' }) return null
            val sk = TeamNames.skeleton(term)
            return sk.takeIf { it.replace(" ", "").length >= 3 }
        }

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

/**
 * One program's title + description, normalised once and kept with a word index, so checking it
 * against many fixtures is mostly hash lookups. Big catalogs have thousands of sports channels and
 * the same text repeats across feeds of a channel, so instances are memoized (bounded).
 */
internal class GuideText private constructor(val normalized: String) {

    /** Every word, plus the word without one leading Hebrew prefix letter ("ולבאנטה" gives "לבאנטה"). */
    private val words: Set<String> = indexWords(normalized)

    private val skeleton: String by lazy { TeamNames.skeleton(normalized) }
    private val skeletonWords: Set<String> by lazy { indexWords(skeleton) }

    /** Exact whole-word match, as [TeamNames.containsTerm]. */
    fun has(term: String): Boolean =
        firstWord(term) in words && TeamNames.containsTerm(normalized, term)

    /** Match on skeletons; [looseTerm] is already a skeleton. */
    fun hasLoose(looseTerm: String): Boolean =
        firstWord(looseTerm) in skeletonWords && TeamNames.containsTerm(skeleton, looseTerm)

    companion object {
        private const val MAX_CACHE = 20_000
        private val cache = java.util.concurrent.ConcurrentHashMap<String, GuideText>()
        private val prefixLetters = setOf('ו', 'ה', 'ב', 'ל', 'מ', 'ש', 'כ')

        fun of(raw: String): GuideText {
            cache[raw]?.let { return it }
            val v = GuideText(TeamNames.normalize(raw))
            if (cache.size >= MAX_CACHE) cache.clear()
            cache[raw] = v
            return v
        }

        private fun firstWord(term: String): String = term.substringBefore(' ')

        private fun indexWords(text: String): Set<String> {
            val out = HashSet<String>()
            for (w in text.split(' ')) {
                if (w.isEmpty()) continue
                out += w
                if (w.length > 2 && w[0] in prefixLetters) out += w.substring(1)
            }
            return out
        }
    }
}

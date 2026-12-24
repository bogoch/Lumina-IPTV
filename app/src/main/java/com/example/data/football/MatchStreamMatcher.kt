package com.example.data.football

import com.example.data.cloud.MediaContentType
import com.example.data.iptv.ChannelNameCleaner
import com.example.data.iptv.IsraeliChannelDictionary
import com.example.data.iptv.SportsMatchDetector
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.viewmodel.favoriteCompositeKey
import java.util.Locale

data class RankedStreamCandidate(
    val channel: CachedChannelEntity,
    val score: Int,
    val matchReasonHe: String,
    val qualityTag: String,
    val isIsraeli: Boolean,
    val isExactEpgMatch: Boolean,
    /** The guide names both teams on this channel (stronger than one team on a sports channel). */
    val bothTeamsInEpg: Boolean = false,
    /** The viewer picked this channel by hand for the last match of this league. */
    val pickedLastTime: Boolean = false
)

data class MatchStreamResolution(
    val fixture: FootballFixture,
    val directMatch: RankedStreamCandidate?,
    val candidates: List<RankedStreamCandidate>,
    val exactBroadcasterLabelHe: String = ""
)

/**
 * Smart ranked stream matcher that maps a real-time football fixture onto the best channels
 * in the user's IPTV playlist, and finds backup/alternate-quality streams for any live channel.
 */
object MatchStreamMatcher {

    // Compiled once: this runs for every channel on each channel switch.
    private val qualityWordsRegex =
        Regex("""\b(4k|uhd|fhd|hd|sd|raw|vip|hevc|h265|backup|bak|alt|1080p|720p|50fps|60fps|low|high|il|he|heb|israel|yes|hot)\b""")
    private val nonAlnumRegex = Regex("""[^a-z0-9\u0590-\u05FF]""")
    private val ilWordRegex = Regex("""(?<![a-z])il(?![a-z])""")


    private val israeliSportChannels =
        listOf("ספורט 5", "sport 5", "5plus", "5 plus", "5live", "5 live", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "kan 11", "כאן 11")

    private val leagueChannelHints: Map<String, List<String>> = mapOf(
        "isr.1" to israeliSportChannels,
        "isr.2" to israeliSportChannels,
        "isr.cup" to israeliSportChannels,
        "isr.toto" to israeliSportChannels,
        "isr.super" to israeliSportChannels,
        "uefa.nations" to israeliSportChannels,
        "uefa.champions" to listOf("ספורט 5", "sport 5", "5plus", "5 plus", "5live", "5 live", "5stars", "5 stars", "5gold", "tnt sport", "bt sport", "bein", "cbs", "paramount", "dazn", "canal+"),
        "uefa.europa" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "tnt sport", "bein", "dazn"),
        FootballDirectory.CONFERENCE_LEAGUE_SLUG to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "tnt sport", "bein"),
        "eng.1" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "charlton", "sky sports premier", "sky sports main", "tnt sport", "usa", "peacock", "bein"),
        "esp.1" to listOf("one", "וואן", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "la liga", "laliga", "movistar", "espn", "premier sports", "bein", "dazn"),
        "ita.1" to listOf("one", "וואן", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "tnt sport", "dazn", "sky sport", "cbs", "bein"),
        "ger.1" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "sky sport", "dazn", "espn", "bein"),
        "fra.1" to listOf("ספורט 5", "sport 5", "5plus", "5live", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "bein", "dazn", "canal+")
    )

    fun resolveStreamsForFixture(
        fixture: FootballFixture,
        channels: List<CachedChannelEntity>,
        epgByChannelId: Map<String, List<CachedEpgEntity>>,
        favoriteKeys: Set<String>,
        preferIsraeliStreams: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        /** Channels picked by hand for earlier matches of this league, the latest first. */
        rememberedIds: List<String> = emptyList(),
        /** How many channels to list when the guide confirms none. */
        maxUnconfirmed: Int = 16
    ): MatchStreamResolution {
        if (channels.isEmpty()) return MatchStreamResolution(fixture, null, emptyList())

        val teams = FixtureTeamTerms.of(fixture)
        val leagueHints = leagueChannelHints[FootballDirectory.canonicalLeagueSlug(fixture.leagueSlug)].orEmpty()

        val scored = mutableListOf<RankedStreamCandidate>()

        for (ch in channels) {
            val isSportCh = SportsMatchDetector.isSportsChannel(ch)
            val hay = "${ch.name} ${ch.categoryName}".lowercase(Locale.ROOT)

            // Look at every program around kickoff (or around now), not only the first one:
            // a pre-match magazine often sits right before the match slot.
            val progs = programsFor(ch, epgByChannelId)
            // Same window as the fixtures screen label, so both pick from the same programs.
            val evidence = bestEvidence(teams, progs, fixture, nowMs, kickoffSlackMs = 60 * 60_000L)
            val homeInEpg = evidence == Evidence.BOTH || evidence == Evidence.ONE
            val awayInEpg = evidence == Evidence.BOTH
            val exactEpg = (homeInEpg && awayInEpg) || (isSportCh && (homeInEpg || awayInEpg))

            val matchesLeagueBroadcaster = leagueHints.any { hay.contains(it) }
            val matchesBroadcastHint = fixture.broadcasts.any { bc ->
                bc.length >= 3 && hay.contains(bc.lowercase(Locale.ROOT))
            }

            if (!exactEpg && !matchesLeagueBroadcaster && !matchesBroadcastHint && !isSportCh) continue

            var score = 0
            val reason = when {
                homeInEpg && awayInEpg -> "זוהה בלוח השידורים"
                exactEpg -> "התאמה ב-EPG"
                matchesBroadcastHint -> "ערוץ שידור רשמי"
                matchesLeagueBroadcaster -> "ערוץ שמשדר ${fixture.leagueNameHe}"
                else -> "ערוץ ספורט"
            }

            if (homeInEpg && awayInEpg) score += 140
            else if (exactEpg) score += 105

            if (matchesBroadcastHint) score += 50
            if (matchesLeagueBroadcaster) score += 45
            if (isSportCh) score += 15

            val isFav = favoriteCompositeKey(MediaContentType.LIVE, ch.streamId) in favoriteKeys
            if (isFav) score += 26

            val isIsraeli = isIsraeliChannel(hay)
            if (preferIsraeliStreams && isIsraeli) score += 28
            else if (!preferIsraeliStreams && !isIsraeli) score += 18

            val (qualityTag, qualityPts) = detectQualityTagAndScore(ch.name)
            score += qualityPts

            scored.add(
                RankedStreamCandidate(
                    channel = ch,
                    score = score,
                    matchReasonHe = reason,
                    qualityTag = qualityTag,
                    isIsraeli = isIsraeli,
                    isExactEpgMatch = exactEpg,
                    bothTeamsInEpg = homeInEpg && awayInEpg,
                    pickedLastTime = ch.streamId == rememberedIds.firstOrNull()
                )
            )
        }

        fun rememberedRank(c: RankedStreamCandidate): Int =
            rememberedIds.indexOf(c.channel.streamId).let { if (it < 0) Int.MAX_VALUE else it }

        val byScore = compareByDescending<RankedStreamCandidate> { it.score }.thenBy { it.channel.number }
        // With no guide confirmation the viewer's own picks come first. Broadcaster names match
        // by substring ("TNT", "ESPN"), so on a big list they must not push a pick off the end.
        val sortedAll = scored.sortedWith(compareBy<RankedStreamCandidate> { rememberedRank(it) }.then(byScore))

        // When exact EPG confirmation exists (e.g. Israeli EPG specifically shows this game on "ספורט 5 פלוס"),
        // narrow down to ONLY those exact-confirmed streams (plus their FHD/HD/Backup variants) instead of showing all 8 sports channels!
        // Among confirmed channels the viewer's preference for Israeli channels comes first, as on
        // the fixtures screen label ("ספורט 4"), then both teams named beats one team. A team plays
        // one match at a time, so one team named on a sports channel at kickoff is this match
        // (Hebrew guides often name a club we don't know, e.g. "ריאל בטיס מארחת את ראסינג סנטנדר").
        // League hints and quality only order channels of the same kind, so play opens the channel
        // the label shows, and the others stay as alternates.
        val exactOnly = sortedAll.filter { it.isExactEpgMatch }.sortedWith(
            compareByDescending<RankedStreamCandidate> { if (preferIsraeliStreams) israeliRank(it) else -israeliRank(it) }
                .thenByDescending { it.bothTeamsInEpg }
                .thenBy { rememberedRank(it) }
                .thenByDescending { it.score }
                .thenBy { it.channel.number }
        )
        val finalCandidates = if (exactOnly.isNotEmpty()) {
            exactOnly.take(12)
        } else {
            sortedAll.take(maxUnconfirmed)
        }

        val top = finalCandidates.firstOrNull()
        val directMatch = if (top != null && top.isExactEpgMatch) top else null
        val exactBroadcasterLabel = if (directMatch != null) {
            IsraeliChannelDictionary.resolveCanonicalBucket(directMatch.channel.name, directMatch.channel.categoryName)
                ?.let { IsraeliChannelDictionary.hebrewLabelForBucket(it) }
                ?: ChannelNameCleaner.format(directMatch.channel.name, true)
        } else {
            ""
        }

        return MatchStreamResolution(
            fixture = fixture,
            directMatch = directMatch,
            candidates = finalCandidates,
            exactBroadcasterLabelHe = exactBroadcasterLabel
        )
    }

    /**
     * Fast lookup used on Football Center match cards to display a live broadcaster badge
     * (e.g. "ספורט 5 פלוס" / "ספורט 1") when the exact match is confirmed in the user's EPG!
     */
    fun detectExactBroadcasterLabel(
        fixture: FootballFixture,
        sportsChannels: List<CachedChannelEntity>,
        epgByChannelId: Map<String, List<CachedEpgEntity>>,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (sportsChannels.isEmpty() || epgByChannelId.isEmpty()) return null
        val teams = FixtureTeamTerms.of(fixture)
        if (teams.isEmpty) return null

        // An Israeli channel beats a foreign one (the same order the watch button uses); within
        // each, a channel naming both teams beats one naming a single team.
        var bestIsraeli: Pair<Evidence, String>? = null
        var bestFallback: Pair<Evidence, String>? = null

        for (ch in sportsChannels) {
            val progs = programsFor(ch, epgByChannelId)
            if (progs.isEmpty()) continue
            val evidence = bestEvidence(teams, progs, fixture, nowMs, kickoffSlackMs = 60 * 60_000L)
            if (evidence == Evidence.NONE) continue
            val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(ch.name, ch.categoryName)
            val heLabel = bucket?.let { IsraeliChannelDictionary.hebrewLabelForBucket(it) }
            if (heLabel != null) {
                if (bestIsraeli == null || evidence.ordinal > bestIsraeli.first.ordinal) bestIsraeli = evidence to heLabel
            } else if (bestFallback == null || evidence.ordinal > bestFallback.first.ordinal) {
                bestFallback = evidence to ChannelNameCleaner.format(ch.name, true)
            }
            if (bestIsraeli?.first == Evidence.BOTH) break
        }
        val israeli = bestIsraeli
        val fallback = bestFallback
        return when {
            israeli != null -> israeli.second
            fallback != null -> fallback.second
            else -> null
        }
    }

    /** 2 = a known Israeli channel (what the label names, e.g. "ספורט 4"), 1 = looks Israeli, 0 = foreign. */
    private fun israeliRank(c: RankedStreamCandidate): Int {
        val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(c.channel.name, c.channel.categoryName)
        return when {
            bucket != null && IsraeliChannelDictionary.hebrewLabelForBucket(bucket) != null -> 2
            c.isIsraeli -> 1
            else -> 0
        }
    }

    /** How strongly a channel's guide points at a fixture. Order matters: stronger is later. */
    internal enum class Evidence { NONE, ONE, BOTH }

    private fun programsFor(
        ch: CachedChannelEntity,
        epgByChannelId: Map<String, List<CachedEpgEntity>>
    ): List<CachedEpgEntity> =
        epgByChannelId[ch.streamId]?.takeIf { it.isNotEmpty() }
            ?: epgByChannelId[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
            ?: emptyList()

    /**
     * Strongest evidence among the programs that could be this fixture's broadcast. With a known
     * kickoff, a program counts when it starts within [kickoffSlackMs] of kickoff or is on air at
     * kickoff; without one, programs on air now or starting soon count.
     */
    internal fun bestEvidence(
        teams: FixtureTeamTerms,
        programs: List<CachedEpgEntity>,
        fixture: FootballFixture,
        nowMs: Long,
        kickoffSlackMs: Long
    ): Evidence {
        if (teams.isEmpty) return Evidence.NONE
        var best = Evidence.NONE
        for (p in programs) {
            val fits = if (fixture.kickoffMs > 0L) {
                kotlin.math.abs(p.startTimeMs - fixture.kickoffMs) <= kickoffSlackMs ||
                    (p.startTimeMs <= fixture.kickoffMs && p.endTimeMs > fixture.kickoffMs + 10 * 60_000L)
            } else {
                p.startTimeMs <= nowMs + 90 * 60_000L && p.endTimeMs >= nowMs - 15 * 60_000L
            }
            if (!fits) continue
            val e = teams.evidenceIn("${p.title} ${p.description}")
            if (e.ordinal > best.ordinal) best = e
            if (best == Evidence.BOTH) break
        }
        return best
    }

    /**
     * Streams offered under "switch source" after the viewer starts [chosen] for a fixture: the
     * channels the guide confirms are showing the match, and other qualities / feeds of [chosen]
     * itself. Unconfirmed sports channels (the rest of the picker list) are left out.
     */
    fun backupsForChosenStream(
        resolution: MatchStreamResolution,
        chosen: CachedChannelEntity,
        allChannels: List<CachedChannelEntity>
    ): List<CachedChannelEntity> {
        val confirmed = resolution.candidates.filter { it.isExactEpgMatch }.map { it.channel }
        return (confirmed + findBackupStreamsForChannel(chosen, allChannels))
            .distinctBy { it.streamId }
            .filter { it.streamId != chosen.streamId }
    }

    /** True when the guide confirms [chosen] is showing the resolved fixture. */
    fun isConfirmedStream(resolution: MatchStreamResolution, chosen: CachedChannelEntity): Boolean =
        resolution.candidates.any { it.isExactEpgMatch && it.channel.streamId == chosen.streamId }

    /**
     * Finds alternate quality / backup streams for the same live channel
     * (e.g., `Sport 5 FHD`, `Sport 5 HD`, `Sport 5 RAW`, `Sport 5 Backup`).
     */
    fun findBackupStreamsForChannel(
        current: CachedChannelEntity,
        allChannels: List<CachedChannelEntity>
    ): List<CachedChannelEntity> {
        val baseKey = normalizeBaseChannelSignature(current.name)
        if (baseKey.length < 3) return emptyList()
        // Israeli channels carry many provider spellings ("IL | ONE", "וואן FHD"); the canonical
        // bucket ties them together where the cleaned names differ.
        val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(current.name, current.categoryName)
        // Cheap pre-check before cleaning each name: a same-name feed holds the start of the
        // signature somewhere in its raw name.
        val probe = baseKey.take(3)
        return allChannels
            .filter { ch ->
                ch.streamId != current.streamId &&
                    (
                        (rawHasProbe(ch.name, probe) && normalizeBaseChannelSignature(ch.name) == baseKey) ||
                            (bucket != null && IsraeliChannelDictionary.resolveCanonicalBucket(ch.name, ch.categoryName) == bucket) ||
                            (current.epgChannelId.isNotBlank() && ch.epgChannelId.equals(current.epgChannelId, ignoreCase = true))
                        )
            }
            .sortedByDescending { detectQualityTagAndScore(it.name).second }
            .take(10)
    }

    /** [probe] appears in [raw] once spaces and punctuation are dropped ("5 Plus" holds "5pl"). */
    private fun rawHasProbe(raw: String, probe: String): Boolean {
        val sb = StringBuilder(raw.length)
        for (c in raw) if (c.isLetterOrDigit()) sb.append(c.lowercaseChar())
        return sb.contains(probe)
    }

    // Memoized: "switch source" compares the chosen channel against every channel in the catalog
    // (14k+ on big providers), and cleaning a name runs several regexes.
    private val signatureCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** The channel's name without provider prefixes, quality words and punctuation: the same for its HD, FHD and 4K feeds. */
    internal fun normalizeBaseChannelSignature(raw: String): String {
        signatureCache[raw]?.let { return it }
        val sig = computeBaseChannelSignature(raw)
        if (signatureCache.size >= IsraeliChannelDictionary.MAX_CACHE_ENTRIES) signatureCache.clear()
        signatureCache[raw] = sig
        return sig
    }

    private fun computeBaseChannelSignature(raw: String): String {
        val cleaned = ChannelNameCleaner.format(raw, true).lowercase(Locale.ROOT)
        return cleaned
            .replace(qualityWordsRegex, "")
            .replace(nonAlnumRegex, "")
    }

    private fun isIsraeliChannel(lowerHaystack: String): Boolean {
        // "il" as a word ("IL: Sport 4", "il|one"), not inside "Brazil" or "Chile".
        return ilWordRegex.containsMatchIn(lowerHaystack) ||
            lowerHaystack.contains("israel") ||
            lowerHaystack.contains("hebrew") ||
            lowerHaystack.contains("ספורט") ||
            lowerHaystack.contains("כאן") ||
            lowerHaystack.contains("קשת") ||
            lowerHaystack.contains("רשת") ||
            lowerHaystack.contains("וואן") ||
            lowerHaystack.contains("5plus") ||
            lowerHaystack.contains("5 plus") ||
            lowerHaystack.contains("5live") ||
            lowerHaystack.contains("5 live") ||
            lowerHaystack.contains("5gold") ||
            lowerHaystack.contains("5stars") ||
            lowerHaystack.contains("sport 5") ||
            lowerHaystack.contains("sport5") ||
            lowerHaystack.contains("charlton") ||
            lowerHaystack.contains("yes ")
    }

    fun detectQualityTagAndScore(channelName: String): Pair<String, Int> {
        val up = channelName.uppercase(Locale.ROOT)
        return when {
            up.contains("4K") || up.contains("UHD") -> "4K" to 16
            up.contains("FHD") || up.contains("1080") -> "FHD" to 13
            up.contains("RAW") || up.contains("HEVC") || up.contains("H265") -> "RAW" to 11
            up.contains("HD") || up.contains("720") -> "HD" to 8
            up.contains("SD") -> "SD" to 2
            else -> "" to 5
        }
    }
}

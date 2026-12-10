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
    val isExactEpgMatch: Boolean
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

    private val leagueChannelHints: Map<String, List<String>> = mapOf(
        "isr.1" to listOf("ספורט 5", "sport 5", "5plus", "5 plus", "5live", "5 live", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "kan 11", "כאן 11"),
        "uefa.champions" to listOf("ספורט 5", "sport 5", "5plus", "5 plus", "5live", "5 live", "5stars", "5 stars", "5gold", "tnt sport", "bt sport", "bein", "cbs", "paramount", "dazn", "canal+"),
        "uefa.europa" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "tnt sport", "bein", "dazn"),
        FootballDirectory.CONFERENCE_LEAGUE_SLUG to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "tnt sport", "bein"),
        "eng.1" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "charlton", "sky sports premier", "sky sports main", "tnt sport", "usa", "peacock", "bein"),
        "esp.1" to listOf("one", "וואן", "la liga", "laliga", "movistar", "espn", "premier sports", "bein", "dazn"),
        "ita.1" to listOf("one", "וואן", "ספורט 1", "sport 1", "ספורט 2", "sport 2", "tnt sport", "dazn", "sky sport", "cbs", "bein"),
        "ger.1" to listOf("ספורט 1", "sport 1", "ספורט 2", "sport 2", "ספורט 3", "sport 3", "ספורט 4", "sport 4", "sky sport", "dazn", "espn", "bein"),
        "fra.1" to listOf("ספורט 5", "sport 5", "5plus", "5live", "bein", "dazn", "canal+")
    )

    fun resolveStreamsForFixture(
        fixture: FootballFixture,
        channels: List<CachedChannelEntity>,
        epgByChannelId: Map<String, List<CachedEpgEntity>>,
        favoriteKeys: Set<String>,
        preferIsraeliStreams: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): MatchStreamResolution {
        if (channels.isEmpty()) return MatchStreamResolution(fixture, null, emptyList())

        val homeTerms = FootballDirectory.hebrewAliasesForTeam(fixture.homeTeam)
            .map { it.lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }
        val awayTerms = FootballDirectory.hebrewAliasesForTeam(fixture.awayTeam)
            .map { it.lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }
        val leagueHints = leagueChannelHints[fixture.leagueSlug].orEmpty()

        val scored = mutableListOf<RankedStreamCandidate>()

        for (ch in channels) {
            val isSportCh = SportsMatchDetector.isSportsChannel(ch)
            val hay = "${ch.name} ${ch.categoryName}".lowercase(Locale.ROOT)

            // Inspect current & near-kickoff EPG programs
            val progs = epgByChannelId[ch.streamId]?.takeIf { it.isNotEmpty() }
                ?: epgByChannelId[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
                ?: emptyList()
            val relevantProg = progs.firstOrNull { p ->
                val nearNow = p.startTimeMs <= nowMs + 90 * 60_000L && p.endTimeMs >= nowMs - 15 * 60_000L
                val nearKickoff = fixture.kickoffMs > 0L &&
                    kotlin.math.abs(p.startTimeMs - fixture.kickoffMs) <= 45 * 60_000L
                nearNow || nearKickoff
            }
            val epgText = "${relevantProg?.title.orEmpty()} ${relevantProg?.description.orEmpty()}".lowercase(Locale.ROOT)

            val homeInEpg = epgText.isNotBlank() && homeTerms.any { epgText.contains(it) }
            val awayInEpg = epgText.isNotBlank() && awayTerms.any { epgText.contains(it) }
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
                    isExactEpgMatch = exactEpg
                )
            )
        }

        val sortedAll = scored
            .sortedWith(
                compareByDescending<RankedStreamCandidate> { it.score }
                    .thenBy { it.channel.number }
            )

        // When exact EPG confirmation exists (e.g. Israeli EPG specifically shows this game on "ספורט 5 פלוס"),
        // narrow down to ONLY those exact-confirmed streams (plus their FHD/HD/Backup variants) instead of showing all 8 sports channels!
        val exactOnly = sortedAll.filter { it.isExactEpgMatch }
        val finalCandidates = if (exactOnly.isNotEmpty()) {
            exactOnly.take(12)
        } else {
            sortedAll.take(16)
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
        val homeTerms = FootballDirectory.hebrewAliasesForTeam(fixture.homeTeam)
            .map { it.lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }
        val awayTerms = FootballDirectory.hebrewAliasesForTeam(fixture.awayTeam)
            .map { it.lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }

        var bestIsraeliLabel: String? = null
        var bestFallbackLabel: String? = null

        for (ch in sportsChannels) {
            val progs = epgByChannelId[ch.streamId]?.takeIf { it.isNotEmpty() }
                ?: epgByChannelId[ch.epgChannelId]?.takeIf { ch.epgChannelId.isNotBlank() && it.isNotEmpty() }
                ?: continue
            val hit = progs.any { p ->
                val nearNow = p.startTimeMs <= nowMs + 90 * 60_000L && p.endTimeMs >= nowMs - 15 * 60_000L
                val nearKickoff = fixture.kickoffMs > 0L &&
                    kotlin.math.abs(p.startTimeMs - fixture.kickoffMs) <= 60 * 60_000L
                if (!nearNow && !nearKickoff) return@any false
                val text = "${p.title} ${p.description}".lowercase(Locale.ROOT)
                val h = homeTerms.any { text.contains(it) }
                val a = awayTerms.any { text.contains(it) }
                (h && a) || (h || a)
            }
            if (hit) {
                val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(ch.name, ch.categoryName)
                val heLabel = bucket?.let { IsraeliChannelDictionary.hebrewLabelForBucket(it) }
                if (heLabel != null) {
                    bestIsraeliLabel = heLabel
                    break
                } else if (bestFallbackLabel == null) {
                    bestFallbackLabel = ChannelNameCleaner.format(ch.name, true)
                }
            }
        }
        return bestIsraeliLabel ?: bestFallbackLabel
    }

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
        return allChannels
            .filter { ch ->
                ch.streamId != current.streamId &&
                    (
                        normalizeBaseChannelSignature(ch.name) == baseKey ||
                            (current.epgChannelId.isNotBlank() && ch.epgChannelId.equals(current.epgChannelId, ignoreCase = true))
                        )
            }
            .sortedByDescending { detectQualityTagAndScore(it.name).second }
            .take(10)
    }

    private fun normalizeBaseChannelSignature(raw: String): String {
        val cleaned = ChannelNameCleaner.format(raw, true).lowercase(Locale.ROOT)
        return cleaned
            .replace(Regex("""\b(4k|uhd|fhd|hd|sd|raw|vip|hevc|h265|backup|bak|alt|1080p|720p|50fps|60fps|low|high|il|he|heb|israel|yes|hot)\b"""), "")
            .replace(Regex("""[^a-z0-9\u0590-\u05FF]"""), "")
    }

    private fun isIsraeliChannel(lowerHaystack: String): Boolean {
        return lowerHaystack.contains("il") ||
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

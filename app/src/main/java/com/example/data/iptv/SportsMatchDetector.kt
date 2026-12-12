package com.example.data.iptv

import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity

data class SportsMatchItem(
    val channel: CachedChannelEntity,
    val program: CachedEpgEntity,
    val isLive: Boolean,
    val isDirectMatchTitle: Boolean,
    val reminderKey: String
)

data class SportsHubData(
    val liveMatches: List<SportsMatchItem> = emptyList(),
    val upcomingMatches: List<SportsMatchItem> = emptyList(),
    val sportsChannels: List<CachedChannelEntity> = emptyList()
) {
    val hasAnySportsContent: Boolean
        get() = sportsChannels.isNotEmpty() || liveMatches.isNotEmpty() || upcomingMatches.isNotEmpty()
}

/**
 * Smart Hebrew & International Football/Sports channel & match detector.
 * Identifies sports channels and live/upcoming football matches directly from the user's
 * IPTV catalog and EPG without external API dependencies.
 */
object SportsMatchDetector {

    private val sportsCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private val sportsChannelKeywords = listOf(
        "ספורט", "sport", "כדורגל", "football", "soccer", "futbol", "fussball", "calcio",
        "sport 1", "sport 2", "sport 3", "sport 4", "sport 5", "5plus", "5 plus", "5live",
        "5 live", "5gold", "5 gold", "5stars", "5 stars", "5sport", "one hd", "one2", "one 2",
        "charlton", "צ'רלטון", "bein", "sky sports", "tnt sport", "bt sport", "dazn", "espn",
        "eurosport", "arena sport", "supersport", "movistar", "la liga", "laliga", "premier",
        "champions", "uefa", "fifa", "bundesliga", "serie a", "ligue 1", "canal+ sport",
        "eleven sports", "polsat sport", "viaplay", "optus", "fox sports", "nbc sports",
        "cbs sports", "mutv", "lfctv", "chelsea tv", "real madrid tv", "barca"
    )

    private val footballProgramKeywords = listOf(
        "כדורגל", "ליגת האלופות", "ליגת העל", "פרמייר ליג", "פרמיירליג", "לה ליגה",
        "סרייה א", "בונדסליגה", "ליגה אירופית", "קונפרנס ליג", "מונדיאל", "יורו",
        "גביע המדינה", "גביע הטוטו", "גביע", "דרבי", "שידור ישיר", "משחק",
        "מכבי", "הפועל", "בית\"ר", "ביתר", "חיפה", "תל אביב", "באר שבע", "נתניה",
        "ריאל מדריד", "ברצלונה", "ארסנל", "ליברפול", "מנצ'סטר", "צ'לסי", "סיטי",
        "באיירן", "יובנטוס", "מילאן", "אינטר", "פריז", "פ.ס.ז", "אתלטיקו", "דורטמונד",
        "football", "soccer", "champions league", "premier league", "la liga", "serie a",
        "bundesliga", "europa league", "conference league", "fa cup", "copa del rey",
        "arsenal", "real madrid", "barcelona", "liverpool", "manchester", "chelsea",
        "tottenham", "bayern", "juventus", "milan", "inter", "psg", "atletico", "dortmund",
        "napoli", "benfica", "porto", "ajax", "celtic", "rangers", "live match", "kickoff"
    )

    private val matchSeparatorRegex = Regex(
        """(?:\s+vs\.?\s+|\s+v\.?\s+|\s+נגד\s+|\s+מול\s+|\s+-\s+|\s+–\s+)""",
        RegexOption.IGNORE_CASE
    )

    /** Memoized per name + category: asked for every channel on each hub rebuild and fixture lookup. */
    fun isSportsChannel(channel: CachedChannelEntity): Boolean {
        val key = channel.name + '\u0001' + channel.categoryName
        sportsCache[key]?.let { return it }
        val result = computeIsSportsChannel(channel)
        if (sportsCache.size >= IsraeliChannelDictionary.MAX_CACHE_ENTRIES) sportsCache.clear()
        sportsCache[key] = result
        return result
    }

    private fun computeIsSportsChannel(channel: CachedChannelEntity): Boolean {
        val haystack = "${channel.name} ${channel.categoryName}".lowercase()
        if (sportsChannelKeywords.any { kw -> haystack.contains(kw) }) return true
        // Israeli sports channels the keywords miss, e.g. "IL: ONE" or "וואן" (La Liga, Serie A).
        val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(channel.name, channel.categoryName)
        return bucket != null && bucket in IsraeliChannelDictionary.SPORTS_BUCKETS
    }

    fun isDirectMatchProgram(program: CachedEpgEntity): Boolean {
        val text = "${program.title} ${program.description}"
        val lower = text.lowercase()
        val hasMatchSeparator = matchSeparatorRegex.containsMatchIn(program.title)
        val hasFootballKeyword = footballProgramKeywords.any { lower.contains(it) }
        return hasMatchSeparator || hasFootballKeyword
    }

    fun buildHub(
        channels: List<CachedChannelEntity>,
        epgByChannelId: Map<String, List<CachedEpgEntity>>,
        nowMs: Long = System.currentTimeMillis()
    ): SportsHubData {
        if (channels.isEmpty()) return SportsHubData()

        val sportsChannels = channels
            .filter { isSportsChannel(it) }
            .sortedWith(
                compareByDescending<CachedChannelEntity> { isIsraeliOrPrimarySports(it) }
                    .thenBy { it.number }
            )

        val liveMatches = mutableListOf<SportsMatchItem>()
        val upcomingMatches = mutableListOf<SportsMatchItem>()
        val horizonMs = nowMs + 24 * 3_600_000L

        val sportsChannelIds = sportsChannels.map { it.streamId }.toSet()

        for (channel in channels) {
            val isSportCh = channel.streamId in sportsChannelIds
            val programs = epgByChannelId[channel.streamId]?.takeIf { it.isNotEmpty() }
                ?: epgByChannelId[channel.epgChannelId]?.takeIf { channel.epgChannelId.isNotBlank() && it.isNotEmpty() }
                ?: continue

            for (prog in programs) {
                val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                val isUpcoming = prog.startTimeMs > nowMs && prog.startTimeMs <= horizonMs
                if (!isLive && !isUpcoming) continue

                val directMatch = isDirectMatchProgram(prog)
                // Include everything airing on a sports channel, plus direct football matches on general channels
                if (!isSportCh && !directMatch) continue

                val item = SportsMatchItem(
                    channel = channel,
                    program = prog,
                    isLive = isLive,
                    isDirectMatchTitle = directMatch,
                    reminderKey = MatchReminderManager.reminderKey(channel.streamId, prog.startTimeMs)
                )
                if (isLive) {
                    liveMatches.add(item)
                } else {
                    upcomingMatches.add(item)
                }
            }
        }

        val sortedLive = liveMatches
            .distinctBy { it.channel.streamId }
            .sortedWith(
                compareByDescending<SportsMatchItem> { it.isDirectMatchTitle }
                    .thenByDescending { isIsraeliOrPrimarySports(it.channel) }
                    .thenBy { it.channel.number }
            )

        val sortedUpcoming = upcomingMatches
            .distinctBy { "${it.channel.streamId}::${it.program.startTimeMs}" }
            .sortedWith(
                compareBy<SportsMatchItem> { it.program.startTimeMs }
                    .thenByDescending { it.isDirectMatchTitle }
                    .thenByDescending { isIsraeliOrPrimarySports(it.channel) }
            )
            .take(60)

        return SportsHubData(
            liveMatches = sortedLive,
            upcomingMatches = sortedUpcoming,
            sportsChannels = sportsChannels
        )
    }

    private fun isIsraeliOrPrimarySports(channel: CachedChannelEntity): Boolean {
        val hay = "${channel.name} ${channel.categoryName}".lowercase()
        return hay.contains("ספורט") ||
            hay.contains("sport 5") ||
            hay.contains("5plus") ||
            hay.contains("5 plus") ||
            hay.contains("5live") ||
            hay.contains("5 live") ||
            hay.contains("5gold") ||
            hay.contains("5 stars") ||
            hay.contains("sport 1") ||
            hay.contains("sport 2") ||
            hay.contains("sport 3") ||
            hay.contains("sport 4") ||
            hay.contains("one") ||
            hay.contains("il") ||
            hay.contains("israel") ||
            hay.contains("hebrew")
    }
}

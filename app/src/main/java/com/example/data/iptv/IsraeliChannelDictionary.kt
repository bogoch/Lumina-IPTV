package com.example.data.iptv

import java.util.Locale

/**
 * Bidirectional Hebrew <-> English dictionary for Israeli TV & Sports channels.
 * Powers:
 * 1. Hebrew search against English-named IPTV playlists (e.g. searching "קשת 12" or "ספורט 5" finds "IL: KESHET 12 FHD" / "YES SPORT 5 HD").
 * 2. Optional clean Hebrew display names for Israeli channels while preserving 4K/FHD/HD/Backup tags.
 * 3. Canonical alias buckets for high-accuracy XMLTV EPG matching (especially epgshare01 IL1.xml.gz).
 */
object IsraeliChannelDictionary {

    private const val NO_BUCKET = "\u0000"
    internal const val MAX_CACHE_ENTRIES = 40_000
    private val bucketCache = java.util.concurrent.ConcurrentHashMap<String, String>()


    data class ChannelRule(
        val bucket: String,
        val hebrewDisplayName: String,
        val requiresIsraeliContext: Boolean = false,
        val patterns: List<String>,
        val regexes: List<Regex> = emptyList()
    )

    // Ordered from MOST SPECIFIC to LEAST SPECIFIC (e.g., Sport 5 Plus BEFORE Sport 5!)
    val rules: List<ChannelRule> = listOf(
        // --- SPORT 5 FAMILY ---
        ChannelRule(
            bucket = "il_sport5_4k",
            hebrewDisplayName = "ספורט 5 4K",
            patterns = listOf("sport 5 4k", "sport5 4k", "5 sport 4k", "5sport 4k", "ספורט 5 4k", "5 4k")
        ),
        ChannelRule(
            bucket = "il_sport5_plus",
            hebrewDisplayName = "ספורט 5 פלוס",
            patterns = listOf("5 plus", "5plus", "5+", "5 פלוס", "ספורט 5 פלוס", "sport 5+", "sport5+")
        ),
        ChannelRule(
            bucket = "il_sport5_live",
            hebrewDisplayName = "ספורט 5 לייב",
            patterns = listOf("5 live", "5live", "5 לייב", "ספורט 5 לייב", "sport 5 live")
        ),
        ChannelRule(
            bucket = "il_sport5_gold",
            hebrewDisplayName = "ספורט 5 גולד",
            patterns = listOf("5 gold", "5gold", "5 גולד", "ספורט 5 גולד", "sport 5 gold")
        ),
        ChannelRule(
            bucket = "il_sport5_stars",
            hebrewDisplayName = "ספורט 5 סטארס",
            patterns = listOf("5 stars", "5stars", "5 סטארס", "ספורט 5 סטארס", "sport 5 stars")
        ),
        ChannelRule(
            bucket = "il_sport5_main",
            hebrewDisplayName = "ספורט 5",
            patterns = listOf("5 sport", "5sport", "sport 5", "sport5", "ספורט 5", "ערוץ הספורט")
        ),

        // --- EUROSPORT (MUST come BEFORE Charlton Sport 1-4 so "יורוספורט 1/2" never hijacks "ספורט 1/2"!) ---
        ChannelRule(
            bucket = "il_eurosport2",
            hebrewDisplayName = "יורוספורט 2",
            requiresIsraeliContext = true,
            patterns = listOf("eurosport 2", "eurosport2", "euro sport 2", "יורוספורט 2", "יורוספורט2")
        ),
        ChannelRule(
            bucket = "il_eurosport1",
            hebrewDisplayName = "יורוספורט 1",
            requiresIsraeliContext = true,
            patterns = listOf("eurosport 1", "eurosport1", "euro sport 1", "יורוספורט 1", "יורוספורט1"),
            regexes = listOf(Regex("""(?:eurosport|euro\s*sport|יורוספורט)(?:\s*(?:hd|fhd|il|1))?(?!\s*2)"""))
        ),

        // --- CHARLTON SPORT 1-4 (strict word-boundary matching; never matches inside "יורוספורט" or "eurosport") ---
        ChannelRule(
            bucket = "il_sport1",
            hebrewDisplayName = "ספורט 1",
            requiresIsraeliContext = true,
            patterns = listOf("צ'רלטון 1", "צרלטון 1", "charlton 1", "charlton sport 1"),
            regexes = listOf(
                Regex("""(?<![a-z\u0590-\u05FF])(?:sport|sports|ספורט|charlton|צ['׳]?רלטון)\s*1(?![0-9])"""),
                Regex("""(?<![a-z\u0590-\u05FF0-9])1\s*(?:sport|ספורט)(?![a-z\u0590-\u05FF0-9])""")
            )
        ),
        ChannelRule(
            bucket = "il_sport2",
            hebrewDisplayName = "ספורט 2",
            requiresIsraeliContext = true,
            patterns = listOf("צ'רלטון 2", "צרלטון 2", "charlton 2", "charlton sport 2"),
            regexes = listOf(
                Regex("""(?<![a-z\u0590-\u05FF])(?:sport|sports|ספורט|charlton|צ['׳]?רלטון)\s*2(?![0-9])"""),
                Regex("""(?<![a-z\u0590-\u05FF0-9])2\s*(?:sport|ספורט)(?![a-z\u0590-\u05FF0-9])""")
            )
        ),
        ChannelRule(
            bucket = "il_sport3",
            hebrewDisplayName = "ספורט 3",
            requiresIsraeliContext = true,
            patterns = listOf("צ'רלטון 3", "צרלטון 3", "charlton 3", "charlton sport 3"),
            regexes = listOf(
                Regex("""(?<![a-z\u0590-\u05FF])(?:sport|sports|ספורט|charlton|צ['׳]?רלטון)\s*3(?![0-9])"""),
                Regex("""(?<![a-z\u0590-\u05FF0-9])3\s*(?:sport|ספורט)(?![a-z\u0590-\u05FF0-9])""")
            )
        ),
        ChannelRule(
            bucket = "il_sport4",
            hebrewDisplayName = "ספורט 4",
            requiresIsraeliContext = true,
            patterns = listOf("צ'רלטון 4", "צרלטון 4", "charlton 4", "charlton sport 4"),
            regexes = listOf(
                Regex("""(?<![a-z\u0590-\u05FF])(?:sport|sports|ספורט|charlton|צ['׳]?רלטון)\s*4(?![0-9])"""),
                Regex("""(?<![a-z\u0590-\u05FF0-9])4\s*(?:sport|ספורט)(?![a-z\u0590-\u05FF0-9])""")
            )
        ),

        // --- ONE SPORT (ONE DOCO first so ONE.DOCO.il never hijacks ONE!) ---
        ChannelRule(
            bucket = "il_one_doco",
            hebrewDisplayName = "ONE דוקו",
            requiresIsraeliContext = true,
            patterns = listOf("one doco", "one docu", "וואן דוקו")
        ),
        ChannelRule(
            bucket = "il_one2",
            hebrewDisplayName = "ONE 2 (וואן 2)",
            requiresIsraeliContext = true,
            patterns = listOf("וואן 2", "one 2", "one2", "sport one 2"),
            regexes = listOf(Regex("""\bone\s*2\b"""))
        ),
        ChannelRule(
            bucket = "il_one1",
            hebrewDisplayName = "ONE (וואן)",
            requiresIsraeliContext = true,
            patterns = listOf("וואן", "one sport", "sport one", "one hd", "one 4k", "one fhd", "il one", "il: one", "il | one"),
            regexes = listOf(Regex("""\bone\b"""))
        ),

        // --- MAIN ISRAELI NATIONAL CHANNELS ---
        ChannelRule(
            bucket = "il_kan11",
            hebrewDisplayName = "כאן 11",
            patterns = listOf("kan 11", "kan11", "כאן 11", "ערוץ 11", "channel 11 il", "kan 11 hd")
        ),
        ChannelRule(
            bucket = "il_kan_hinuchit",
            hebrewDisplayName = "כאן חינוכית",
            patterns = listOf("kan hinuchit", "kan educational", "כאן חינוכית", "חינוכית")
        ),
        ChannelRule(
            bucket = "il_makan33",
            hebrewDisplayName = "מכאן 33",
            patterns = listOf("makan 33", "makan33", "מכאן 33")
        ),
        ChannelRule(
            bucket = "il_keshet12",
            hebrewDisplayName = "קשת 12",
            patterns = listOf("keshet 12", "keshet12", "קשת 12", "ערוץ 12", "keshet", "channel 12 il", "il 12")
        ),
        ChannelRule(
            bucket = "il_reshet13",
            hebrewDisplayName = "רשת 13",
            patterns = listOf("reshet 13", "reshet13", "רשת 13", "ערוץ 13", "reshet", "channel 13 il", "il 13")
        ),
        ChannelRule(
            bucket = "il_ch14",
            hebrewDisplayName = "עכשיו 14",
            patterns = listOf("now 14", "now14", "עכשיו 14", "ערוץ 14", "achshav 14", "channel 14 il", "il 14", "14 il")
        ),
        ChannelRule(
            bucket = "il_ch9",
            hebrewDisplayName = "ערוץ 9",
            requiresIsraeliContext = true,
            patterns = listOf("channel 9", "ערוץ 9", "israel 9", "9 il", "il 9")
        ),
        ChannelRule(
            bucket = "il_i24",
            hebrewDisplayName = "i24NEWS עברית",
            patterns = listOf("i24news", "i24 news", "i24")
        ),
        ChannelRule(
            bucket = "il_knesset",
            hebrewDisplayName = "ערוץ הכנסת",
            patterns = listOf("knesset", "כנסת", "ערוץ הכנסת", "channel 99")
        ),
        ChannelRule(
            bucket = "il_ch24",
            hebrewDisplayName = "ערוץ 24",
            requiresIsraeliContext = true,
            patterns = listOf("channel 24", "ערוץ 24", "music 24", "24 il")
        ),

        // --- YES & HOT MOVIES / DRAMA / ACTION ---
        ChannelRule(
            bucket = "il_yes_movies_action",
            hebrewDisplayName = "yes סרטים אקשן",
            patterns = listOf("yes movies action", "yes action movies", "יס אקשן סרטים")
        ),
        ChannelRule(
            bucket = "il_yes_movies_drama",
            hebrewDisplayName = "yes סרטים דרמה",
            patterns = listOf("yes movies drama", "yes drama movies", "יס דרמה סרטים")
        ),
        ChannelRule(
            bucket = "il_yes_movies_comedy",
            hebrewDisplayName = "yes סרטים קומדיה",
            patterns = listOf("yes movies comedy", "yes comedy movies", "יס קומדיה סרטים")
        ),
        ChannelRule(
            bucket = "il_yes_movies_kids",
            hebrewDisplayName = "yes סרטים ילדים",
            patterns = listOf("yes movies kids", "yes kids movies")
        ),
        ChannelRule(
            bucket = "il_yes_action",
            hebrewDisplayName = "yes אקשן",
            patterns = listOf("yes tv action", "yes action", "יס אקשן")
        ),
        ChannelRule(
            bucket = "il_yes_drama",
            hebrewDisplayName = "yes דרמה",
            patterns = listOf("yes tv drama", "yes drama", "יס דרמה")
        ),
        ChannelRule(
            bucket = "il_yes_comedy",
            hebrewDisplayName = "yes קומדיה",
            patterns = listOf("yes tv comedy", "yes comedy", "יס קומדיה")
        ),
        ChannelRule(
            bucket = "il_yes_docu",
            hebrewDisplayName = "yes דוקו",
            patterns = listOf("yes docu", "yes doco", "יס דוקו")
        ),
        ChannelRule(
            bucket = "il_yes_israeli",
            hebrewDisplayName = "yes קולנוע ישראלי",
            patterns = listOf("yes israeli", "yes kolnoa", "קולנוע ישראלי")
        ),
        ChannelRule(
            bucket = "il_hot3",
            hebrewDisplayName = "HOT 3",
            patterns = listOf("hot 3", "hot3", "הוט 3")
        ),
        ChannelRule(
            bucket = "il_hot_hbo",
            hebrewDisplayName = "HOT HBO",
            patterns = listOf("hot hbo", "הוט hbo")
        ),
        ChannelRule(
            bucket = "il_hot_zone",
            hebrewDisplayName = "HOT Zone",
            patterns = listOf("hot zone", "הוט זון")
        ),
        ChannelRule(
            bucket = "il_hot_cinema1",
            hebrewDisplayName = "HOT סינמה 1",
            patterns = listOf("hot cinema 1", "hot cinema1", "הוט סינמה 1", "hot gold")
        ),
        ChannelRule(
            bucket = "il_hot_cinema2",
            hebrewDisplayName = "HOT סינמה 2",
            patterns = listOf("hot cinema 2", "hot cinema2", "הוט סינמה 2", "hot action")
        ),
        ChannelRule(
            bucket = "il_hot_cinema3",
            hebrewDisplayName = "HOT סינמה 3",
            patterns = listOf("hot cinema 3", "hot cinema3", "הוט סינמה 3", "hot fun")
        ),
        ChannelRule(
            bucket = "il_hot_cinema4",
            hebrewDisplayName = "HOT סינמה 4",
            patterns = listOf("hot cinema 4", "hot cinema4", "הוט סינמה 4", "hot drama")
        ),
        ChannelRule(
            bucket = "il_hot_bidur",
            hebrewDisplayName = "HOT בידור",
            patterns = listOf("hot bidur", "hot entertainment", "הוט בידור")
        ),
        ChannelRule(
            bucket = "il_hot8",
            hebrewDisplayName = "HOT 8",
            patterns = listOf("hot 8", "hot8", "הוט 8")
        ),

        // --- KIDS, DOCU & LIFESTYLE ---
        ChannelRule(
            bucket = "il_hop",
            hebrewDisplayName = "הופ!",
            requiresIsraeliContext = true,
            patterns = listOf("hop!", "hop ", "הופ", "hop tv", "hop il")
        ),
        ChannelRule(
            bucket = "il_arutz_yeladim",
            hebrewDisplayName = "ערוץ הילדים",
            patterns = listOf("arutz hayeladim", "yeladim", "ערוץ הילדים", "kids channel il")
        ),
        ChannelRule(
            bucket = "il_logi",
            hebrewDisplayName = "לוגי",
            requiresIsraeliContext = true,
            patterns = listOf("logi", "לוגי")
        ),
        ChannelRule(
            bucket = "il_nick_jr",
            hebrewDisplayName = "ניק ג׳וניור",
            requiresIsraeliContext = true,
            patterns = listOf("nick jr", "nickjr", "ניק ג'וניור", "ניק גוניור")
        ),
        ChannelRule(
            bucket = "il_nickelodeon",
            hebrewDisplayName = "ניקלודיאון",
            requiresIsraeliContext = true,
            patterns = listOf("nickelodeon", "ניקלודיאון")
        ),
        ChannelRule(
            bucket = "il_disney",
            hebrewDisplayName = "דיסני",
            requiresIsraeliContext = true,
            patterns = listOf("disney channel", "disney junior", "דיסני")
        ),
        ChannelRule(
            bucket = "il_viva_plus",
            hebrewDisplayName = "ויוה פלוס",
            patterns = listOf("viva plus", "viva+", "ויוה פלוס")
        ),
        ChannelRule(
            bucket = "il_viva",
            hebrewDisplayName = "ויוה",
            requiresIsraeliContext = true,
            patterns = listOf("viva", "ויוה")
        ),
        ChannelRule(
            bucket = "il_food",
            hebrewDisplayName = "ערוץ האוכל",
            patterns = listOf("food channel il", "arutz haochel", "ערוץ האוכל", "האוכל")
        ),
        ChannelRule(
            bucket = "il_natgeo",
            hebrewDisplayName = "נשיונל ג׳יאוגרפיק",
            requiresIsraeliContext = true,
            patterns = listOf("national geographic", "nat geo", "natgeo", "נשיונל ג'יאוגרפיק", "נשיונל גיאוגרפיק")
        ),
        ChannelRule(
            bucket = "il_discovery",
            hebrewDisplayName = "דיסקברי",
            requiresIsraeliContext = true,
            patterns = listOf("discovery", "דיסקברי")
        ),
        ChannelRule(
            bucket = "il_history",
            hebrewDisplayName = "ערוץ ההיסטוריה",
            requiresIsraeliContext = true,
            patterns = listOf("history", "היסטוריה", "ערוץ ההיסטוריה")
        )
    )

    // Hebrew -> English search synonyms so Hebrew search finds English IPTV names instantly
    private val hebrewToEnglishTokens: List<Pair<String, List<String>>> = listOf(
        "ספורט 5 פלוס" to listOf("5 plus", "5plus", "5+", "sport 5+", "sport5+"),
        "ספורט 5 לייב" to listOf("5 live", "5live", "sport 5 live"),
        "ספורט 5 גולד" to listOf("5 gold", "5gold", "sport 5 gold"),
        "ספורט 5 סטארס" to listOf("5 stars", "5stars", "sport 5 stars"),
        "ספורט 5" to listOf("sport 5", "sport5", "5 sport", "5sport", "5 plus", "5 live", "5 gold", "5 stars"),
        "ספורט 1" to listOf("sport 1", "sport1", "charlton 1"),
        "ספורט 2" to listOf("sport 2", "sport2", "charlton 2"),
        "ספורט 3" to listOf("sport 3", "sport3", "charlton 3"),
        "ספורט 4" to listOf("sport 4", "sport4", "charlton 4"),
        "ספורט" to listOf("sport", "sports", "5plus", "5live", "one", "charlton", "eurosport"),
        "צ'רלטון" to listOf("charlton", "sport 1", "sport 2", "sport 3", "sport 4"),
        "צרלטון" to listOf("charlton", "sport 1", "sport 2", "sport 3", "sport 4"),
        "וואן" to listOf("one", "one 2", "one2"),
        "יורוספורט" to listOf("eurosport"),
        "כאן 11" to listOf("kan 11", "kan11"),
        "כאן" to listOf("kan", "kan 11", "hinuchit"),
        "קשת 12" to listOf("keshet 12", "keshet12", "keshet", "channel 12"),
        "קשת" to listOf("keshet", "keshet 12"),
        "ערוץ 12" to listOf("keshet 12", "keshet", "channel 12", "12"),
        "רשת 13" to listOf("reshet 13", "reshet13", "reshet", "channel 13"),
        "רשת" to listOf("reshet", "reshet 13"),
        "ערוץ 13" to listOf("reshet 13", "reshet", "channel 13", "13"),
        "עכשיו 14" to listOf("now 14", "now14", "channel 14", "14"),
        "ערוץ 14" to listOf("now 14", "now14", "channel 14", "14"),
        "ערוץ 11" to listOf("kan 11", "kan11", "channel 11"),
        "ערוץ 9" to listOf("channel 9", "israel 9"),
        "ערוץ 24" to listOf("channel 24", "music 24"),
        "כנסת" to listOf("knesset", "channel 99"),
        "חדשות" to listOf("news", "keshet", "reshet", "kan", "i24", "now 14"),
        "הוט" to listOf("hot", "hot 3", "hot cinema", "hot hbo", "hot zone", "hot bidur"),
        "יס" to listOf("yes", "yes action", "yes drama", "yes comedy", "yes movies", "yes docu"),
        "סינמה" to listOf("cinema", "hot cinema"),
        "אקשן" to listOf("action"),
        "דרמה" to listOf("drama"),
        "קומדיה" to listOf("comedy"),
        "דוקו" to listOf("docu", "doco", "documentary"),
        "ילדים" to listOf("kids", "yeladim", "hop", "disney", "nick", "logi"),
        "הופ" to listOf("hop"),
        "דיסני" to listOf("disney"),
        "ניקלודיאון" to listOf("nickelodeon", "nick"),
        "לוגי" to listOf("logi"),
        "ויוה" to listOf("viva"),
        "אוכל" to listOf("food", "ochel"),
        "היסטוריה" to listOf("history"),
        "דיסקברי" to listOf("discovery"),
        "נשיונל" to listOf("national geographic", "nat geo", "natgeo"),
        "ישראלי" to listOf("il", "israel", "israeli", "heb", "hebrew"),
        "ישראל" to listOf("il", "israel", "israeli", "heb", "hebrew"),
        "סרטים" to listOf("movies", "cinema", "yes movies", "hot cinema")
    )

    private val qualitySuffixRegex = Regex("""\b(4K|UHD|FHD|1080P|HD|720P|RAW|HEVC|H265|VIP|BACKUP|BAK)\b""", RegexOption.IGNORE_CASE)
    private val ilContextTokenRegex = Regex("""(?:^|[\s|:_\-\[\(])(il|isr|heb)(?:$|[\s|:_\-\]\)])""")
    private val tnt1Regex = Regex("""(?:tnt|bt)\s*sports?\s*1\b""")
    private val tnt2Regex = Regex("""(?:tnt|bt)\s*sports?\s*2\b""")
    private val tnt3Regex = Regex("""(?:tnt|bt)\s*sports?\s*3\b""")
    private val tnt4Regex = Regex("""(?:tnt|bt)\s*sports?\s*4\b""")
    private val bein1Regex = Regex("""bein\s*sports?\s*(?:english\s*)?1\b""")
    private val bein2Regex = Regex("""bein\s*sports?\s*(?:english\s*)?2\b""")
    private val bein3Regex = Regex("""bein\s*sports?\s*(?:english\s*)?3\b""")

    fun hasIsraeliContext(rawName: String, categoryName: String = ""): Boolean {
        val hay = "$rawName $categoryName".lowercase(Locale.ROOT)
        if (hay.any { it in '\u0590'..'\u05FF' }) return true
        return hay.contains("israel") ||
            hay.contains("israeli") ||
            hay.contains("hebrew") ||
            hay.contains("yes ") ||
            hay.contains("hot ") ||
            hay.contains("charlton") ||
            hay.contains("keshet") ||
            hay.contains("reshet") ||
            hay.contains("kan ") ||
            hay.contains("kan11") ||
            hay.contains("5plus") ||
            hay.contains("5live") ||
            hay.contains("5gold") ||
            hay.contains("5stars") ||
            hay.contains("sport 5") ||
            hay.contains("sport5") ||
            hay.contains(".il") ||
            ilContextTokenRegex.containsMatchIn(hay)
    }

    /**
     * Resolves a channel name or XMLTV id into a canonical alias bucket shared across
     * XmltvEpgParser (for IL1.xml.gz & provider XMLTV), Hebrew display translation, and MatchStreamMatcher.
     */
    fun resolveCanonicalBucket(rawNameOrId: String, categoryName: String = "", assumeIsraeliFeed: Boolean = false): String? {
        // Memoized: callers ask about every channel (14k+ on big providers) on each guide refresh,
        // channel switch and fixture lookup, and one answer costs ~100 rule checks. Doing that
        // over and over froze weak TV sticks (ANR).
        val key = (if (assumeIsraeliFeed) "1" else "0") + rawNameOrId + '\u0001' + categoryName
        bucketCache[key]?.let { return if (it == NO_BUCKET) null else it }
        val result = computeCanonicalBucket(rawNameOrId, categoryName, assumeIsraeliFeed)
        if (bucketCache.size >= MAX_CACHE_ENTRIES) bucketCache.clear()
        bucketCache[key] = result ?: NO_BUCKET
        return result
    }

    private fun computeCanonicalBucket(rawNameOrId: String, categoryName: String, assumeIsraeliFeed: Boolean): String? {
        val s = rawNameOrId.lowercase(Locale.ROOT)
            .replace('_', ' ')
            .replace('-', ' ')
            .replace('.', ' ')
            .replace('|', ' ')
            .replace(':', ' ')
        val isIl = assumeIsraeliFeed || hasIsraeliContext(rawNameOrId, categoryName)
        val isForeignNetwork = s.contains("sky ") ||
            s.contains("bein") ||
            s.contains("tnt ") ||
            s.contains("bt sport") ||
            s.contains("dazn") ||
            s.contains("espn") ||
            s.contains("eurosport") ||
            s.contains("euro sport") ||
            s.contains("יורוספורט") ||
            s.contains("arena sport") ||
            s.contains("supersport") ||
            s.contains("super sport") ||
            s.contains("fox sport") ||
            s.contains("nova sport") ||
            s.contains("digi sport") ||
            s.contains("sport klub") ||
            s.contains("sportklub") ||
            s.contains("sport edge") ||
            s.contains("to go") ||
            s.contains("setanta") ||
            s.contains("polsat") ||
            s.contains("eleven sport")

        for (rule in rules) {
            if (rule.requiresIsraeliContext && !isIl) continue
            if (isForeignNetwork && rule.bucket in CHARLTON_BUCKETS) continue
            if (rule.patterns.any { s.contains(it) }) return rule.bucket
            if (rule.regexes.any { it.containsMatchIn(s) }) return rule.bucket
        }

        // International Sports Giants (always checked regardless of Israeli context)
        return when {
            s.contains("sky sports premier") || s.contains("sky sport premier") -> "uk_sky_pl"
            s.contains("sky sports football") || s.contains("sky sport football") -> "uk_sky_football"
            s.contains("sky sports main") || s.contains("sky sport main") -> "uk_sky_main"
            tnt1Regex.containsMatchIn(s) -> "uk_tnt1"
            tnt2Regex.containsMatchIn(s) -> "uk_tnt2"
            tnt3Regex.containsMatchIn(s) -> "uk_tnt3"
            tnt4Regex.containsMatchIn(s) -> "uk_tnt4"
            bein1Regex.containsMatchIn(s) -> "intl_bein1"
            bein2Regex.containsMatchIn(s) -> "intl_bein2"
            bein3Regex.containsMatchIn(s) -> "intl_bein3"
            else -> null
        }
    }

    val CHARLTON_BUCKETS: Set<String> = setOf("il_sport1", "il_sport2", "il_sport3", "il_sport4")

    /** Buckets of sports channels (football is shown on them), Israeli and international. */
    val SPORTS_BUCKETS: Set<String> = setOf(
        "il_sport5_4k", "il_sport5_plus", "il_sport5_live", "il_sport5_gold", "il_sport5_stars", "il_sport5_main",
        "il_eurosport1", "il_eurosport2", "il_sport1", "il_sport2", "il_sport3", "il_sport4", "il_one1", "il_one2",
        "uk_sky_pl", "uk_sky_football", "uk_sky_main", "uk_tnt1", "uk_tnt2", "uk_tnt3", "uk_tnt4",
        "intl_bein1", "intl_bein2", "intl_bein3"
    )

    fun isCharltonSportChannel(rawName: String, categoryName: String = ""): Boolean {
        return resolveCanonicalBucket(rawName, categoryName, assumeIsraeliFeed = false) in CHARLTON_BUCKETS
    }

    /**
     * Returns the friendly Hebrew display name for a canonical Israeli bucket (e.g. "il_sport5_plus" -> "ספורט 5 פלוס").
     */
    fun hebrewLabelForBucket(bucket: String): String? =
        rules.firstOrNull { it.bucket == bucket }?.hebrewDisplayName

    /**
     * Formats a channel name cleanly, optionally translating recognized Israeli channels into clean Hebrew
     * while preserving quality badges (4K / FHD / HD / RAW / גיבוי).
     */
    fun formatDisplayName(
        rawName: String,
        categoryName: String,
        cleanNames: Boolean,
        hebrewIsraeliNames: Boolean
    ): String {
        if (hebrewIsraeliNames) {
            val bucket = resolveCanonicalBucket(rawName, categoryName, assumeIsraeliFeed = false)
            val heBase = bucket?.let { hebrewLabelForBucket(it) }
            if (heBase != null) {
                val qualityTags = qualitySuffixRegex.findAll(rawName)
                    .map { it.value.uppercase(Locale.ROOT) }
                    .map {
                        when (it) {
                            "UHD" -> "4K"
                            "1080P" -> "FHD"
                            "720P" -> "HD"
                            "BAK", "BACKUP" -> "גיבוי"
                            "H265" -> "HEVC"
                            else -> it
                        }
                    }
                    .distinct()
                    .filter { tag -> !(tag == "4K" && heBase.contains("4K")) }
                    .take(2)
                    .toList()
                return if (qualityTags.isNotEmpty()) {
                    "$heBase ${qualityTags.joinToString(" ")}"
                } else {
                    heBase
                }
            }
        }
        return ChannelNameCleaner.format(rawName, cleanNames)
    }

    /**
     * Expands a Hebrew or English search query into matching terms across BOTH languages.
     */
    fun expandSearchTerms(rawQuery: String): List<String> {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.length < 2) return emptyList()
        val out = LinkedHashSet<String>()
        out.add(q)

        for ((heKey, enList) in hebrewToEnglishTokens) {
            if (q.contains(heKey) || heKey.contains(q)) {
                out.addAll(enList)
                out.add(heKey)
            }
        }

        // Also map English queries to their Hebrew display names (in case Hebrew display mode is ON!)
        for (rule in rules) {
            if (rule.hebrewDisplayName.lowercase(Locale.ROOT).contains(q) ||
                rule.patterns.any { it.contains(q) || q.contains(it) }
            ) {
                out.add(rule.hebrewDisplayName.lowercase(Locale.ROOT))
                out.addAll(rule.patterns.take(4))
            }
        }
        return out.toList()
    }

    fun matchesSearch(
        rawName: String,
        displayName: String,
        categoryName: String,
        expandedTerms: List<String>
    ): Boolean {
        if (expandedTerms.isEmpty()) return false
        val hay = "$rawName $displayName $categoryName".lowercase(Locale.ROOT)
        return expandedTerms.any { term -> term.length >= 2 && hay.contains(term) }
    }
}

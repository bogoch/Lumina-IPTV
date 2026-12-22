package com.example.data.iptv

import android.util.Log
import android.util.Xml
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

class XmltvEpgParser(
    private val okHttpClient: OkHttpClient = XtreamClient.defaultIptvOkHttpClient(),
    private val budget: MemoryBudget = MemoryBudget.NORMAL,
    private val maxFeedBytes: Long = MAX_FEED_BYTES
) {
    companion object {
        fun isIsraeliEpgUrl(url: String): Boolean {
            val low = url.lowercase(Locale.ROOT)
            return low.contains("il1.xml") ||
                low.contains("/il.xml") ||
                low.contains("epg_il") ||
                low.contains("epg-il") ||
                low.contains("israel")
        }

        /** Most bytes read from one feed after decompression. */
        internal const val MAX_FEED_BYTES = 300L * 1024 * 1024
        private const val EVENTS_PER_CANCEL_CHECK = 512

        private const val TAG = "LuminaEPG"
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private const val MIN_PROGRAM_DURATION_MS = 60_000L
        private const val MAX_PROGRAM_DURATION_MS = 16L * 3_600_000L

        private val isoDateRegex = Regex(
            """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?(?:\.\d+)?\s*(Z|[+-]\d{2}:?\d{2})?$""",
            RegexOption.IGNORE_CASE
        )
        private val xmltvCompactDateRegex = Regex(
            """^(\d{12,14})\s*(Z|[+-]\d{2}:?\d{2})?$""",
            RegexOption.IGNORE_CASE
        )
        private val normStripTokensRegex = Regex(
            """\b(hd|fhd|uhd|4k|sd|il|he|heb|israel|hebrew|tv|raw|vip|hevc|h265|backup|yes|hot)\b"""
        )
        private val normNonAlphaNumRegex = Regex("""[^a-z0-9\u0590-\u05FF]""")
    }

    private val fmtWithZone = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
    private val fmtUtc = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val fmtIsrael = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jerusalem")
    }

    suspend fun fetchAndParse(
        playlistId: String,
        epgUrl: String,
        channels: List<CachedChannelEntity>,
        assumeIsraeliFeed: Boolean = isIsraeliEpgUrl(epgUrl)
    ): List<CachedEpgEntity> = withContext(Dispatchers.IO) {
        val normalized = XtreamClient.normalizeServerUrl(epgUrl)
        if (normalized.isBlank()) return@withContext emptyList()
        val request = Request.Builder()
            .url(normalized)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/xml, text/xml, application/gzip, */*")
            .get()
            .build()
        // Only the host goes to the log: a provider's guide link holds the user name and password.
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "EPG HTTP ${response.code} for ${request.url.host}")
                throw IOException("לא ניתן לטעון מדריך שידורים (קוד ${response.code}).")
            }
            val rawStream = response.body?.byteStream() ?: return@withContext emptyList()
            val buffered = BufferedInputStream(rawStream, 32 * 1024)
            buffered.mark(2)
            val b1 = buffered.read()
            val b2 = buffered.read()
            buffered.reset()
            // Inspect GZIP magic bytes ONLY — OkHttp transparently decompresses Content-Encoding: gzip,
            // so checking `.endsWith(".gz")` would crash with ZipException on already-decompressed XML!
            val isGzip = (b1 == 0x1F && b2 == 0x8B)
            val stream: InputStream = if (isGzip) GZIPInputStream(buffered) else buffered
            val parsed = stream.use { parseStream(playlistId, it, channels, assumeIsraeliFeed) { ensureActive() } }
            Log.d(TAG, "Parsed ${parsed.size} EPG rows from ${request.url.host} (assumeIl=$assumeIsraeliFeed, gzip=$isGzip)")
            parsed
        }
    }

    private fun isIsraeliEpgUrl(url: String): Boolean = Companion.isIsraeliEpgUrl(url)

    /**
     * Parses XMLTV streams with strict per-channel `streamId` isolation:
     * 1. Emits EPG keyed strictly by `ch.streamId` (never `ch.epgChannelId`) so swapped or duplicate
     *    provider `epg_channel_id` values can NEVER cross-wire Sport 3 and Sport 4 or mix two channels.
     * 2. Recognized Israeli/Sports channels bind exclusively by their channel-name canonical bucket
     *    so a mislabeled provider `epg_channel_id` cannot hijack them into another channel's schedule.
     * 3. Resolves each XMLTV `<channel>` atomically at `</channel>` with bucket-first isolation.
     * 4. Prefers Hebrew `<title>` / `<desc>` when multilingual tags exist.
     */
    fun parseStream(
        playlistId: String,
        inputStream: InputStream,
        channels: List<CachedChannelEntity>,
        assumeIsraeliFeed: Boolean = false,
        /** Called every so often while parsing; throws to stop (a cancelled sync). */
        checkActive: () -> Unit = {}
    ): List<CachedEpgEntity> {
        val now = System.currentTimeMillis()
        // For Israeli feeds (compact ~60 channels), keep a wide window (-26h..+52h on normal devices)
        // so full 24h+ timeline browsing and ±24h Time-Shift corrections have complete schedule data.
        // Low-memory devices get a narrower window (see MemoryBudget).
        val lookbackHours = if (assumeIsraeliFeed) budget.israeliLookbackHours else budget.providerLookbackHours
        val lookaheadHours = if (assumeIsraeliFeed) budget.israeliLookaheadHours else budget.providerLookaheadHours
        // Fair share per XMLTV channel. Feeds usually list one channel's whole schedule before the
        // next, so a single global cap used to fill up on the first channels and leave later ones
        // (often the ones the user watches) with no guide at all. The share is worked out when the
        // first <programme> arrives, from the <channel> entries that matched one of ours.
        var perChannelCap = -1
        val maxPrograms = budget.epgMaxPrograms
        val descMaxChars = budget.epgDescMaxChars
        val windowStart = now - lookbackHours * 60L * 60L * 1000L
        val windowEnd = now + lookaheadHours * 60L * 60L * 1000L
        val programs = ArrayList<CachedEpgEntity>(1024)

        val exactIdToStreamIds = HashMap<String, MutableSet<String>>(channels.size * 2)
        val normNameToStreamIds = HashMap<String, MutableSet<String>>(channels.size * 2)
        val aliasToStreamIds = HashMap<String, MutableSet<String>>(channels.size)

        fun addMapping(map: HashMap<String, MutableSet<String>>, key: String, streamId: String) {
            if (key.isBlank() || streamId.isBlank()) return
            map.getOrPut(key) { LinkedHashSet(2) }.add(streamId)
        }

        channels.forEach { ch ->
            val streamId = ch.streamId
            val nameBucket = IsraeliChannelDictionary.resolveCanonicalBucket(
                rawNameOrId = ch.name,
                categoryName = ch.categoryName,
                assumeIsraeliFeed = false
            )
            if (nameBucket != null) {
                // Recognized Israeli/Sports channel: bind STRICTLY to its name's canonical bucket
                // so a swapped/duplicate provider epg_channel_id can NEVER cross-wire it!
                addMapping(aliasToStreamIds, nameBucket, streamId)
            } else {
                if (ch.epgChannelId.isNotBlank()) {
                    addMapping(exactIdToStreamIds, ch.epgChannelId.trim().lowercase(Locale.ROOT), streamId)
                    val normId = normalizeMatchKey(ch.epgChannelId)
                    if (normId.length >= 3) {
                        addMapping(exactIdToStreamIds, normId, streamId)
                    }
                    IsraeliChannelDictionary.resolveCanonicalBucket(
                        rawNameOrId = ch.epgChannelId,
                        categoryName = ch.categoryName,
                        assumeIsraeliFeed = false
                    )?.let { idBucket ->
                        addMapping(aliasToStreamIds, idBucket, streamId)
                    }
                }
                val cleanedName = ChannelNameCleaner.format(ch.name, true)
                val cleanedKey = normalizeMatchKey(cleanedName)
                if (cleanedKey.length >= 3) {
                    addMapping(normNameToStreamIds, cleanedKey, streamId)
                }
                val rawNameKey = normalizeMatchKey(ch.name)
                if (rawNameKey.length >= 3) {
                    addMapping(normNameToStreamIds, rawNameKey, streamId)
                }
            }
        }

        // XMLTV `<channel id="...">` -> resolved target streamIds (present key even if empty = resolved!)
        val xmlIdToStreamIds = HashMap<String, Set<String>>(channels.size)

        fun resolveXmlChannel(xmlChannelId: String, displayNames: List<String>): Set<String> {
            if (channels.isEmpty()) return setOf(xmlChannelId)

            // 1. Prefer canonical bucket from <display-name> (human-readable title is most reliable)
            for (dn in displayNames) {
                val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(dn, "", assumeIsraeliFeed)
                if (bucket != null) {
                    return aliasToStreamIds[bucket]?.toSet().orEmpty()
                }
            }
            // 2. Next check canonical bucket from <channel id="...">
            val idBucket = IsraeliChannelDictionary.resolveCanonicalBucket(xmlChannelId, "", assumeIsraeliFeed)
            if (idBucket != null) {
                return aliasToStreamIds[idBucket]?.toSet().orEmpty()
            }

            // 3. Exact ID match for non-bucketed channels
            val lower = xmlChannelId.trim().lowercase(Locale.ROOT)
            exactIdToStreamIds[lower]?.let { if (it.isNotEmpty()) return it.toSet() }
            val normId = normalizeMatchKey(xmlChannelId)
            if (normId.length >= 3) {
                exactIdToStreamIds[normId]?.let { if (it.isNotEmpty()) return it.toSet() }
            }

            // 4. Normalized display-name / id match for general channels
            val matched = LinkedHashSet<String>()
            for (dn in displayNames) {
                val cleanedDisp = normalizeMatchKey(ChannelNameCleaner.format(dn, true))
                val rawDisp = normalizeMatchKey(dn)
                if (cleanedDisp.length >= 3) normNameToStreamIds[cleanedDisp]?.let { matched.addAll(it) }
                if (rawDisp.length >= 3) normNameToStreamIds[rawDisp]?.let { matched.addAll(it) }
            }
            if (matched.isEmpty() && normId.length >= 3) {
                normNameToStreamIds[normId]?.let { matched.addAll(it) }
            }
            return matched
        }

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        // XMLTV needs nothing from its DOCTYPE line: skip it without processing its declarations.
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(FeedLimitInputStream(inputStream, maxFeedBytes), null)

        data class RawParsedProgram(
            val startMs: Long,
            val endMs: Long,
            val title: String,
            val desc: String,
            val isHebrew: Boolean
        )

        val programsByXmlId = HashMap<String, MutableList<RawParsedProgram>>(64)
        val targetsByXmlId = HashMap<String, Set<String>>(64)
        val lastEndMsByXmlId = HashMap<String, Long>(64)
        var parsedProgramCount = 0

        var eventType = parser.eventType
        var inChannel = false
        var currentXmlChannelId = ""
        val currentDisplayNames = ArrayList<String>(3)
        var inProgramme = false
        var currentProgXmlId = ""
        var currentStart = 0L
        var currentEnd = 0L
        var currentTitle = ""
        var currentTitleIsHebrew = false
        var currentDesc = ""
        var currentDescIsHebrew = false

        var eventCount = 0
        while (eventType != XmlPullParser.END_DOCUMENT && parsedProgramCount < maxPrograms) {
            if (eventCount++ % EVENTS_PER_CANCEL_CHECK == 0) checkActive()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            currentXmlChannelId = parser.getAttributeValue(null, "id")?.trim().orEmpty()
                            currentDisplayNames.clear()
                            inChannel = currentXmlChannelId.isNotBlank()
                        }
                        "display-name" -> if (inChannel) {
                            val displayName = runCatching { parser.nextText().trim() }.getOrDefault("")
                            if (displayName.isNotBlank()) {
                                currentDisplayNames.add(displayName)
                            }
                        }
                        "programme" -> {
                            val ch = parser.getAttributeValue(null, "channel")?.trim().orEmpty()
                            val targets = if (ch.isNotBlank()) {
                                xmlIdToStreamIds.getOrPut(ch) { resolveXmlChannel(ch, emptyList()) }
                            } else {
                                emptySet()
                            }
                            if (targets.isNotEmpty()) {
                                val rawStart = parseXmltvDate(parser.getAttributeValue(null, "start"), assumeIsraeliFeed)
                                val rawEnd = parseXmltvDate(parser.getAttributeValue(null, "stop"), assumeIsraeliFeed)
                                val durationMs = rawEnd - rawStart
                                if (rawStart > 0L && durationMs in MIN_PROGRAM_DURATION_MS..MAX_PROGRAM_DURATION_MS) {
                                    var startMs = rawStart
                                    var endMs = rawEnd
                                    if (assumeIsraeliFeed) {
                                        val prevEnd = lastEndMsByXmlId[ch] ?: 0L
                                        if (prevEnd > 0L) {
                                            val backwardGap = prevEnd - startMs
                                            // Repair Israeli broadcast-day (06:00->05:59) scraper bug where
                                            // 00:00-05:59 entries forget to roll date forward +1 day after 23:59.
                                            if (backwardGap in (15L * 3_600_000L)..(25L * 3_600_000L)) {
                                                val shiftedStart = startMs + 24L * 3_600_000L
                                                val shiftedEnd = endMs + 24L * 3_600_000L
                                                if (shiftedStart >= prevEnd - 30L * 60_000L &&
                                                    shiftedStart <= prevEnd + 8L * 3_600_000L
                                                ) {
                                                    startMs = shiftedStart
                                                    endMs = shiftedEnd
                                                }
                                            }
                                        }
                                        if (endMs > prevEnd) {
                                            lastEndMsByXmlId[ch] = endMs
                                        }
                                    }

                                    if (perChannelCap < 0) {
                                        val matchedXmlChannels = xmlIdToStreamIds.values.count { it.isNotEmpty() }
                                        perChannelCap = budget.perChannelCap(
                                            if (matchedXmlChannels > 0) matchedXmlChannels else channels.size
                                        )
                                    }
                                    // When a channel is full, a programme that has already ended makes
                                    // room for this one; otherwise this one is beyond the channel's share.
                                    val kept = programsByXmlId[ch]
                                    val hasRoom = kept == null || kept.size < perChannelCap || kept[0].endMs < now
                                    if (endMs >= windowStart && startMs <= windowEnd && hasRoom) {
                                        inProgramme = true
                                        currentProgXmlId = ch
                                        targetsByXmlId.putIfAbsent(ch, targets)
                                        currentStart = startMs
                                        currentEnd = endMs
                                        currentTitle = ""
                                        currentTitleIsHebrew = false
                                        currentDesc = ""
                                        currentDescIsHebrew = false
                                    } else {
                                        inProgramme = false
                                    }
                                } else {
                                    inProgramme = false
                                }
                            } else {
                                inProgramme = false
                            }
                        }
                        "title" -> if (inProgramme && !currentTitleIsHebrew) {
                            val lang = parser.getAttributeValue(null, "lang")?.lowercase(Locale.ROOT).orEmpty()
                            val candidate = runCatching { parser.nextText().trim() }.getOrDefault("")
                            if (candidate.isNotBlank()) {
                                val isHeb = lang == "he" || lang == "iw" || candidate.any { it in '\u0590'..'\u05FF' }
                                if (currentTitle.isBlank() || isHeb) {
                                    currentTitle = candidate
                                    currentTitleIsHebrew = isHeb
                                }
                            }
                        }
                        "desc" -> if (inProgramme && !currentDescIsHebrew) {
                            val lang = parser.getAttributeValue(null, "lang")?.lowercase(Locale.ROOT).orEmpty()
                            val candidate = runCatching { parser.nextText().trim() }.getOrDefault("")
                            if (candidate.isNotBlank()) {
                                val isHeb = lang == "he" || lang == "iw" || candidate.any { it in '\u0590'..'\u05FF' }
                                if (currentDesc.isBlank() || isHeb) {
                                    currentDesc = candidate
                                    currentDescIsHebrew = isHeb
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            if (inChannel && currentXmlChannelId.isNotBlank()) {
                                xmlIdToStreamIds[currentXmlChannelId] =
                                    resolveXmlChannel(currentXmlChannelId, currentDisplayNames)
                            }
                            inChannel = false
                            currentXmlChannelId = ""
                            currentDisplayNames.clear()
                        }
                        "programme" -> if (inProgramme) {
                            if (currentTitle.isNotBlank() && currentProgXmlId.isNotBlank()) {
                                val cleanTitle = currentTitle.take(180)
                                val cleanDesc = currentDesc.take(descMaxChars)
                                val kept = programsByXmlId.getOrPut(currentProgXmlId) { ArrayList(32) }
                                val replacesEnded = kept.size >= perChannelCap && kept.isNotEmpty()
                                if (replacesEnded) kept.removeAt(0)
                                kept.add(
                                    RawParsedProgram(
                                        startMs = currentStart,
                                        endMs = currentEnd,
                                        title = cleanTitle,
                                        desc = cleanDesc,
                                        isHebrew = currentTitleIsHebrew
                                    )
                                )
                                if (!replacesEnded) parsedProgramCount++
                            }
                            inProgramme = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        // Strict 1-to-1 XML channel ownership per target streamId:
        // If multiple <channel id="..."> aliases in the same feed mapped to the same streamId
        // (e.g., "5SPORT.HD.il" and "ספורט.5.שידור.חי.il"), pick ONLY the single richest coherent XML channel
        // so two feeds can NEVER interleave on one channel.
        val candidatesByStreamId = HashMap<String, MutableList<String>>(channels.size)
        for ((xmlId, streamIds) in targetsByXmlId) {
            if (programsByXmlId[xmlId].isNullOrEmpty()) continue
            for (sid in streamIds) {
                candidatesByStreamId.getOrPut(sid) { ArrayList(2) }.add(xmlId)
            }
        }

        val scoreEnd = now + 24L * 3_600_000L
        fun scoreXmlChannel(xmlId: String): Long {
            val list = programsByXmlId[xmlId] ?: return 0L
            val activeNowOrSoon = list.count { it.endMs > now && it.startMs < scoreEnd }
            val hasLiveNow = list.any { it.startMs <= now && it.endMs > now }
            val hebCount = list.count { it.isHebrew }
            return (if (hasLiveNow) 10_000L else 0L) +
                (if (activeNowOrSoon > 0) 2_000L else 0L) +
                (if (assumeIsraeliFeed) hebCount * 20L else 0L) +
                activeNowOrSoon * 10L +
                list.size.toLong()
        }

        for ((targetStreamId, xmlIds) in candidatesByStreamId) {
            val winningXmlId = if (xmlIds.size == 1) {
                xmlIds[0]
            } else {
                xmlIds.maxByOrNull { scoreXmlChannel(it) } ?: continue
            }
            val list = programsByXmlId[winningXmlId] ?: continue
            for (p in list) {
                programs.add(
                    CachedEpgEntity(
                        playlistId = playlistId,
                        channelEpgId = targetStreamId,
                        title = p.title,
                        description = p.desc,
                        startTimeMs = p.startMs,
                        endTimeMs = p.endMs
                    )
                )
            }
        }
        return programs
    }

    private fun normalizeMatchKey(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(normStripTokensRegex, "")
            .replace(normNonAlphaNumRegex, "")
    }

    /**
     * Parses XMLTV and ISO-8601 date strings including:
     * - `20261209180000 +0200` / `+0300` / `+0000`
     * - `20261209180000 +02:00` (colon timezone)
     * - `20261209180000+0200` / `20261209180000Z`
     * - `202612091800 +0200` (12-digit without seconds)
     * - `2026-12-09T18:00:00+02:00` / `2026-12-09T18:00:00Z`
     * - Timezone-less timestamps in Israeli feeds default to `Asia/Jerusalem` rather than UTC.
     */
    internal fun parseXmltvDate(raw: String?, assumeIsraeliFeed: Boolean = false): Long {
        if (raw.isNullOrBlank()) return 0L
        val trimmed = raw.trim()
        return try {
            val isoMatch = isoDateRegex.matchEntire(trimmed)
            if (isoMatch != null) {
                val (y, mo, d, h, mi, secRaw, tzRaw) = isoMatch.destructured
                val sec = secRaw.ifBlank { "00" }
                val digits14 = "$y$mo$d$h$mi$sec"
                return parseNormalized14AndZone(digits14, tzRaw, assumeIsraeliFeed)
            }
            val compactMatch = xmltvCompactDateRegex.matchEntire(trimmed)
            if (compactMatch != null) {
                val (digitsRaw, tzRaw) = compactMatch.destructured
                val digits14 = digitsRaw.padEnd(14, '0').take(14)
                return parseNormalized14AndZone(digits14, tzRaw, assumeIsraeliFeed)
            }
            val digitsOnly = trimmed.take(14)
            if (digitsOnly.length == 14 && digitsOnly.all { it.isDigit() }) {
                val fmt = if (assumeIsraeliFeed) fmtIsrael else fmtUtc
                synchronized(fmt) { fmt.parse(digitsOnly)?.time ?: 0L }
            } else {
                0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun parseNormalized14AndZone(
        digits14: String,
        tzRaw: String,
        assumeIsraeliFeed: Boolean
    ): Long {
        if (tzRaw.equals("Z", ignoreCase = true)) {
            return synchronized(fmtUtc) { fmtUtc.parse(digits14)?.time ?: 0L }
        }
        if (tzRaw.isBlank()) {
            val fmt = if (assumeIsraeliFeed) fmtIsrael else fmtUtc
            return synchronized(fmt) { fmt.parse(digits14)?.time ?: 0L }
        }
        val cleanTz = tzRaw.replace(":", "")
        return synchronized(fmtWithZone) {
            fmtWithZone.parse("$digits14 $cleanTz")?.time ?: 0L
        }
    }
}

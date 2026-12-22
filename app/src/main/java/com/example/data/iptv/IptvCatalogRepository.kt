package com.example.data.iptv

import android.content.Context
import android.net.Uri
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedEpgEntity
import com.example.data.local.CachedSeriesEntity
import com.example.data.local.CachedVodEntity
import com.example.data.local.IptvDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException

class IptvCatalogRepository(
    private val context: Context,
    private val dao: IptvDao,
    val xtreamClient: XtreamClient = XtreamClient(),
    private val m3uParser: M3uParser = M3uParser(xtreamClient.okHttpClient),
    val memoryBudget: MemoryBudget = MemoryBudget.forDevice(context),
    private val epgParser: XmltvEpgParser = XmltvEpgParser(xtreamClient.okHttpClient, memoryBudget)
) {
    companion object {
        /** SQLite takes at most 999 values in one query. The cloud keeps at most 300 hidden categories. */
        private const val MAX_HIDDEN_IN_QUERY = 900

        private const val EMPTY_PROVIDER_MESSAGE =
            "הספק לא החזיר אף ערוץ. בדוק את הכתובת, ואם היא נכונה בדוק מול הספק שהמנוי בתוקף."
        const val PUBLIC_ISRAEL_EPG_PRIMARY = "https://epgshare01.online/epgshare01/epg_ripper_IL1.xml.gz"
        val PUBLIC_ISRAEL_EPG_SUPPLEMENTS = listOf(
            "iptv-epg" to "https://iptv-epg.org/files/epg-il.xml.gz",
            "open-epg" to "https://www.open-epg.com/files/israel.xml.gz",
            "epg.pw" to "https://epg.pw/xmltv/epg_IL.xml.gz",
            "epg.lat" to "https://epg.lat/files/il.xml.gz",
            "israel-tv-plus" to "https://dor2500.github.io/israel-tv-plus/epg.xml"
        )
    }

    data class EpgRefreshSummary(
        val totalPrograms: Int,
        val charltonBucketsCovered: Int,
        val charltonBucketsTotal: Int,
        val sourceBreakdown: String = ""
    )
    fun observeChannels(playlistId: String): Flow<List<CachedChannelEntity>> =
        dao.observeChannels(playlistId)

    fun observeChannelCategories(playlistId: String): Flow<List<String>> =
        dao.observeChannelCategories(playlistId)

    fun observeVod(playlistId: String): Flow<List<CachedVodEntity>> =
        dao.observeVod(playlistId)

    /** The movie's link in the synced catalog, or null when it isn't there. */
    suspend fun vodStreamUrl(playlistId: String, streamId: String): String? =
        dao.vodStreamUrl(playlistId, streamId)?.takeIf { it.isNotBlank() }

    fun observeVodCategories(playlistId: String): Flow<List<String>> =
        dao.observeVodCategories(playlistId)

    fun observeSeries(playlistId: String): Flow<List<CachedSeriesEntity>> =
        dao.observeSeries(playlistId)

    fun observeSeriesCategories(playlistId: String): Flow<List<String>> =
        dao.observeSeriesCategories(playlistId)

    /**
     * Guide programmes of [channelKeys] (stream or guide ids) between [startMs] and [endMs], e.g.
     * around a past kickoff. Asked in chunks: SQLite takes at most 999 values in one query.
     */
    suspend fun epgForChannelsInRange(
        playlistId: String,
        channelKeys: Collection<String>,
        startMs: Long,
        endMs: Long
    ): List<CachedEpgEntity> =
        channelKeys.filter { it.isNotBlank() }.distinct().chunked(500).flatMap { chunk ->
            dao.epgForChannelsInRange(playlistId, chunk, startMs, endMs)
        }

    fun observeEpgWindow(
        playlistId: String,
        timeOffsetMinutes: Int = 0
    ): Flow<List<CachedEpgEntity>> {
        val now = System.currentTimeMillis()
        // Shift raw DB query window opposite to the display offset so ±24h Time-Shift always loads
        // the exact matching programs (3h lookback + 28h ahead around the effective now).
        val effectiveRawNow = now - timeOffsetMinutes * 60_000L
        return dao.observeEpgWindow(
            playlistId = playlistId,
            windowStartMs = effectiveRawNow - 3L * 60L * 60L * 1000L,
            windowEndMs = effectiveRawNow + 28L * 60L * 60L * 1000L,
            rowLimit = memoryBudget.epgWindowRowLimit
        )
    }

    fun searchChannels(playlistId: String, query: String): Flow<List<CachedChannelEntity>> =
        dao.searchChannels(playlistId, query)

    fun searchVod(playlistId: String, query: String, hidden: Set<String> = emptySet()): Flow<List<CachedVodEntity>> =
        dao.searchVod(playlistId, query, hidden.take(MAX_HIDDEN_IN_QUERY)).map { list -> list.filter { it.categoryName !in hidden } }

    fun searchSeries(playlistId: String, query: String, hidden: Set<String> = emptySet()): Flow<List<CachedSeriesEntity>> =
        dao.searchSeries(playlistId, query, hidden.take(MAX_HIDDEN_IN_QUERY)).map { list -> list.filter { it.categoryName !in hidden } }

    suspend fun hasCachedCatalog(playlistId: String): Boolean =
        dao.countChannels(playlistId) > 0

    /** Frees the space and memory movies and series take, for "live TV only" mode. */
    suspend fun clearVodAndSeries(playlistId: String) {
        dao.clearVodAndSeries(playlistId)
    }

    /** For each of these channel ids, the cached providers that have it. */
    suspend fun channelOwners(streamIds: List<String>): Map<String, Set<String>> =
        dao.channelOwners(streamIds).groupBy({ it.streamId }, { it.playlistId }).mapValues { it.value.toSet() }

    suspend fun deleteLocalCache(playlistId: String) {
        dao.deleteAllForPlaylist(playlistId)
    }

    suspend fun syncPlaylist(
        profile: PlaylistProfile,
        localFileUri: Uri? = null,
        extraEpgUrl: String = "",
        includeIsraeliEpg: Boolean = true,
        /** "Live TV only": skip movies and series, and clear any that are cached. */
        liveOnly: Boolean = false,
        /** The viewer's guide-time correction; applies to the provider's own XMLTV only. */
        providerEpgOffsetMinutes: Int = 0,
        /** The correction the stored provider guide was downloaded with. */
        storedEpgOffsetMinutes: Int = providerEpgOffsetMinutes,
        onProgress: (SyncProgress) -> Unit
    ): Result<XtreamAccountInfo?> {
        return try {
            when (profile.playlistType) {
                PlaylistType.XTREAM -> {
                    onProgress(SyncProgress(true, "מתחבר לשרת Xtream Codes...", 0.12f))
                    val accountInfo = xtreamClient.authenticate(
                        profile.serverUrl,
                        profile.username,
                        profile.password
                    ).requireUsable()

                    onProgress(SyncProgress(true, "טוען ערוצי שידור חי...", 0.30f))
                    // A failed category list only fails a section that has category names to lose.
                    val liveChannels = xtreamClient.fetchLiveChannels(
                        profile.id,
                        profile.serverUrl,
                        profile.username,
                        profile.password,
                        requireCategories = dao.hasNamedChannelCategories(profile.id, XtreamClient.DEFAULT_LIVE_CATEGORY)
                    )

                    // Live-only: an empty list (not null) also clears movies/series cached before.
                    val vodMovies: List<CachedVodEntity>? = if (liveOnly) emptyList() else runCatching {
                        onProgress(SyncProgress(true, "טוען ספריית סרטים (VOD)...", 0.52f))
                        xtreamClient.fetchVodMovies(
                            profile.id,
                            profile.serverUrl,
                            profile.username,
                            profile.password,
                            requireCategories = dao.hasNamedVodCategories(profile.id, XtreamClient.DEFAULT_VOD_CATEGORY)
                        )
                    }.onFailure { rethrowIfCancelled(it) }.getOrNull()

                    val seriesList: List<CachedSeriesEntity>? = if (liveOnly) emptyList() else runCatching {
                        onProgress(SyncProgress(true, "טוען ספריית סדרות...", 0.72f))
                        xtreamClient.fetchSeriesList(
                            profile.id,
                            profile.serverUrl,
                            profile.username,
                            profile.password,
                            requireCategories = dao.hasNamedSeriesCategories(profile.id, XtreamClient.DEFAULT_SERIES_CATEGORY)
                        )
                    }.onFailure { rethrowIfCancelled(it) }.getOrNull()

                    // A server that suddenly answers with no live channels is far more likely to be
                    // having a bad moment than to have emptied the subscription: keep the cache.
                    if (liveChannels.isEmpty() && hasCachedCatalog(profile.id)) {
                        throw IOException("השרת החזיר רשימת ערוצים ריקה. הקטלוג הקיים נשמר.")
                    }
                    if (liveChannels.isEmpty() && vodMovies.isNullOrEmpty() && seriesList.isNullOrEmpty()) {
                        throw IOException(EMPTY_PROVIDER_MESSAGE)
                    }

                    onProgress(SyncProgress(true, "שומר קטלוג במטמון המהיר...", 0.84f))
                    dao.replaceCatalog(profile.id, liveChannels, vodMovies, seriesList)

                    val epgTarget = profile.epgUrl.ifBlank {
                        XtreamClient.defaultXmltvUrl(
                            profile.serverUrl,
                            profile.username,
                            profile.password
                        )
                    }
                    syncEpgBestEffort(profile.id, listOf(epgTarget, extraEpgUrl), liveChannels, includeIsraeliEpg, onProgress, providerEpgOffsetMinutes, storedEpgOffsetMinutes)
                    onProgress(SyncProgress(false, "", 1f))
                    Result.success(accountInfo)
                }

                PlaylistType.M3U_URL -> {
                    onProgress(SyncProgress(true, "מוריד ומנתח רשימת M3U...", 0.35f))
                    val parsed = m3uParser.parseFromUrl(profile.id, profile.serverUrl, liveOnly)
                    // An expired account or an error page parses to nothing: keep the cached catalog.
                    if (parsed.channels.isEmpty() && parsed.vod.isEmpty() && parsed.series.isEmpty()) {
                        throw IOException(
                            if (hasCachedCatalog(profile.id)) "הרשימה מהספק הגיעה ריקה. הקטלוג הקיים נשמר."
                            else EMPTY_PROVIDER_MESSAGE
                        )
                    }
                    onProgress(SyncProgress(true, "שומר ${parsed.channels.size} ערוצים במטמון...", 0.75f))
                    dao.replaceCatalog(profile.id, parsed.channels, parsed.vod, parsed.series)

                    val epgTarget = profile.epgUrl.ifBlank { parsed.discoveredEpgUrl }
                    syncEpgBestEffort(profile.id, listOf(epgTarget, extraEpgUrl), parsed.channels, includeIsraeliEpg, onProgress, providerEpgOffsetMinutes, storedEpgOffsetMinutes)
                    onProgress(SyncProgress(false, "", 1f))
                    Result.success(null)
                }

                PlaylistType.M3U_LOCAL -> {
                    val uri = localFileUri ?: profile.serverUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                        ?: return Result.failure(IllegalArgumentException("יש לבחור קובץ M3U מהמכשיר."))
                    onProgress(SyncProgress(true, "מנתח קובץ M3U מקומי...", 0.40f))
                    val parsed = m3uParser.parseFromContentUri(context, profile.id, uri, liveOnly)
                    if (parsed.channels.isEmpty() && parsed.vod.isEmpty() && parsed.series.isEmpty()) {
                        throw IOException(
                            if (hasCachedCatalog(profile.id)) "הקובץ לא הכיל ערוצים. הקטלוג הקיים נשמר."
                            else "לא נמצאו ערוצים בקובץ. בדוק שזה קובץ M3U."
                        )
                    }
                    onProgress(SyncProgress(true, "שומר ${parsed.channels.size} ערוצים...", 0.78f))
                    dao.replaceCatalog(profile.id, parsed.channels, parsed.vod, parsed.series)

                    val epgTarget = profile.epgUrl.ifBlank { parsed.discoveredEpgUrl }
                    syncEpgBestEffort(profile.id, listOf(epgTarget, extraEpgUrl), parsed.channels, includeIsraeliEpg, onProgress, providerEpgOffsetMinutes, storedEpgOffsetMinutes)
                    onProgress(SyncProgress(false, "", 1f))
                    Result.success(null)
                }
            }
        } catch (e: CancellationException) {
            onProgress(SyncProgress())
            throw e
        } catch (e: Exception) {
            onProgress(
                SyncProgress(
                    isSyncing = false,
                    stageMessage = "",
                    fraction = 0f,
                    errorMessage = e.localizedMessage ?: "סנכרון הספק נכשל."
                )
            )
            Result.failure(e)
        }
    }

    suspend fun refreshEpgOnly(
        profile: PlaylistProfile,
        channels: List<CachedChannelEntity>,
        extraEpgUrl: String = "",
        includeIsraeliEpg: Boolean = true,
        providerEpgOffsetMinutes: Int = 0,
        /** The correction the stored provider guide was downloaded with. */
        storedEpgOffsetMinutes: Int = providerEpgOffsetMinutes,
        onProgress: (SyncProgress) -> Unit
    ): Result<EpgRefreshSummary> {
        val primaryTarget = when {
            profile.epgUrl.isNotBlank() -> profile.epgUrl
            profile.playlistType == PlaylistType.XTREAM -> XtreamClient.defaultXmltvUrl(
                profile.serverUrl,
                profile.username,
                profile.password
            )
            else -> ""
        }
        val extraList = extraEpgUrl.split('\n', ',').map { it.trim() }.filter { it.isNotBlank() }
        val urls = (listOf(primaryTarget) + extraList).map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (urls.isEmpty() && !includeIsraeliEpg) {
            return Result.failure(IllegalStateException("לא הוגדרה כתובת EPG לספק זה."))
        }
        return try {
            val summary = syncEpgBestEffort(profile.id, urls, channels, includeIsraeliEpg, onProgress, providerEpgOffsetMinutes, storedEpgOffsetMinutes)
            onProgress(SyncProgress(false, "", 1f))
            Result.success(summary)
        } catch (e: CancellationException) {
            onProgress(SyncProgress())
            throw e
        } catch (e: Exception) {
            onProgress(SyncProgress(false, "", 0f, e.localizedMessage))
            Result.failure(e)
        }
    }

    /**
     * Lightweight background Israeli EPG enrichment that appends public Israeli XMLTV schedules
     * ONLY for uncovered channels (strict per-channel ownership — never overlaps existing schedules).
     */
    suspend fun enrichIsraeliEpgQuick(
        playlistId: String,
        channels: List<CachedChannelEntity>,
        existingActiveStreamIds: Set<String> = emptySet()
    ): Int {
        if (channels.isEmpty()) return 0
        val nowMs = System.currentTimeMillis()
        val claimedStreamIds = existingActiveStreamIds.toMutableSet()
        val added = linkedMapOf<String, CachedEpgEntity>()

        fun acceptSourceBatch(batch: List<CachedEpgEntity>): Int {
            val newlyActive = HashSet<String>()
            for (prog in batch) {
                if (prog.channelEpgId in claimedStreamIds) continue
                val dedupKey = "${prog.channelEpgId}::${prog.startTimeMs}"
                if (added.putIfAbsent(dedupKey, prog) == null && prog.endTimeMs > nowMs) {
                    newlyActive.add(prog.channelEpgId)
                }
            }
            claimedStreamIds.addAll(newlyActive)
            return newlyActive.size
        }

        if (claimedStreamIds.size < 12) {
            val uncovered = channels.filter { it.streamId !in claimedStreamIds }
            val primary = runCatching {
                epgParser.fetchAndParse(playlistId, PUBLIC_ISRAEL_EPG_PRIMARY, uncovered, assumeIsraeliFeed = true)
            }.onFailure { rethrowIfCancelled(it) }.getOrDefault(emptyList())
            acceptSourceBatch(primary)
        }

        var stillMissing = findMissingIsraeliChannels(channels, claimedStreamIds)
        if (stillMissing.isNotEmpty()) {
            for ((_, suppUrl) in PUBLIC_ISRAEL_EPG_SUPPLEMENTS) {
                val suppBatch = runCatching {
                    epgParser.fetchAndParse(playlistId, suppUrl, stillMissing, assumeIsraeliFeed = true)
                }.onFailure { rethrowIfCancelled(it) }.getOrDefault(emptyList())
                if (suppBatch.isNotEmpty()) {
                    acceptSourceBatch(suppBatch)
                    stillMissing = findMissingIsraeliChannels(channels, claimedStreamIds)
                    val charltonStillMissing = stillMissing.any {
                        IsraeliChannelDictionary.isCharltonSportChannel(it.name, it.categoryName)
                    }
                    if (stillMissing.isEmpty() || (!charltonStillMissing && stillMissing.size <= 4)) {
                        break
                    }
                }
            }
        }

        val toInsert = added.values.toList()
        if (toInsert.isNotEmpty()) {
            toInsert.chunked(500).forEach { dao.insertEpgPrograms(it) }
        }
        return toInsert.size
    }

    private fun rethrowIfCancelled(error: Throwable) {
        if (error is CancellationException) throw error
    }

    private fun findMissingIsraeliChannels(
        channels: List<CachedChannelEntity>,
        claimedStreamIds: Set<String>
    ): List<CachedChannelEntity> {
        return channels.filter { ch ->
            ch.streamId !in claimedStreamIds &&
                IsraeliChannelDictionary.hasIsraeliContext(ch.name, ch.categoryName)
        }
    }

    /**
     * Fetches Xtream Short-EPG concurrently (max 4 in-flight) for priority channels
     * that did not receive schedule data from XMLTV (e.g., favorites and sports channels).
     */
    suspend fun fetchShortEpgBatch(
        profile: PlaylistProfile,
        channels: List<CachedChannelEntity>
    ): Map<String, List<CachedEpgEntity>> {
        if (profile.playlistType != PlaylistType.XTREAM || channels.isEmpty()) return emptyMap()
        val semaphore = Semaphore(4)
        return coroutineScope {
            channels.take(28).map { ch ->
                async {
                    semaphore.withPermit {
                        val fetched = runCatching {
                            xtreamClient.fetchShortEpgForChannel(
                                playlistId = profile.id,
                                channel = ch,
                                serverUrl = profile.serverUrl,
                                username = profile.username,
                                password = profile.password
                            )
                        }.getOrDefault(emptyList())
                        ch to fetched
                    }
                }
            }.awaitAll()
                .filter { it.second.isNotEmpty() }
                .associate { (ch, list) -> ch.streamId to list }
        }
    }

    /**
     * Whether the last guide download for a playlist stored programmes from a provider or extra
     * XMLTV feed (the ones the guide-time offset applies to). False when every feed failed and
     * the old guide was kept.
     */
    private val providerGuideStored = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun providerGuideStored(playlistId: String): Boolean = providerGuideStored[playlistId] == true

    private suspend fun syncEpgBestEffort(
        playlistId: String,
        epgUrls: List<String>,
        channels: List<CachedChannelEntity>,
        includeIsraeliEpg: Boolean,
        onProgress: (SyncProgress) -> Unit,
        providerEpgOffsetMinutes: Int = 0,
        storedEpgOffsetMinutes: Int = providerEpgOffsetMinutes
    ): EpgRefreshSummary {
        val validUrls = epgUrls
            .flatMap { it.split('\n', ',') }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (validUrls.isEmpty() && !includeIsraeliEpg) {
            return EpgRefreshSummary(0, 0, 0)
        }

        val nowMs = System.currentTimeMillis()
        onProgress(SyncProgress(true, "מעדכן מדריך שידורים (EPG)...", 0.88f))
        val merged = linkedMapOf<String, CachedEpgEntity>()
        // Strict per-channel ownership: once a channel receives valid active/upcoming programs from
        // one coherent source, NO later source can inject overlapping/conflicting programs onto it!
        val claimedStreamIds = HashSet<String>()
        val sourceStats = mutableListOf<String>()
        // A feed that could not be read: channels no other feed covers keep their stored guide.
        var feedFailed = false

        fun onFeedFailure(error: Throwable) {
            rethrowIfCancelled(error)
            feedFailed = true
        }

        fun acceptSourceBatch(sourceName: String, batch: List<CachedEpgEntity>) {
            val newlyClaimed = HashSet<String>()
            for (prog in batch) {
                if (prog.channelEpgId in claimedStreamIds) continue
                val dedupKey = "${prog.channelEpgId}::${prog.startTimeMs}"
                merged.putIfAbsent(dedupKey, prog)
                if (prog.endTimeMs > nowMs) {
                    newlyClaimed.add(prog.channelEpgId)
                }
            }
            if (newlyClaimed.isNotEmpty()) {
                claimedStreamIds.addAll(newlyClaimed)
                sourceStats.add("$sourceName: ${newlyClaimed.size}")
            }
        }

        // 1. Built-in Public Israeli XMLTV Feeds (Primary + Gap-Fill Supplements for Sport 1-4 & missing IL)
        if (includeIsraeliEpg && channels.isNotEmpty()) {
            onProgress(SyncProgress(true, "מוריד לוח שידורים ישראלי (ספורט וערוצי ישראל)...", 0.89f))
            val ilPrimary = runCatching {
                epgParser.fetchAndParse(playlistId, PUBLIC_ISRAEL_EPG_PRIMARY, channels, assumeIsraeliFeed = true)
            }.onFailure(::onFeedFailure).getOrDefault(emptyList())
            acceptSourceBatch("epgshare01", ilPrimary)

            var stillMissing = findMissingIsraeliChannels(channels, claimedStreamIds)
            if (stillMissing.isNotEmpty()) {
                onProgress(SyncProgress(true, "משלים לוח שידורים לספורט 1–4 וערוצים ישראליים חסרים...", 0.92f))
                for ((sourceLabel, suppUrl) in PUBLIC_ISRAEL_EPG_SUPPLEMENTS) {
                    val suppPrograms = runCatching {
                        epgParser.fetchAndParse(playlistId, suppUrl, stillMissing, assumeIsraeliFeed = true)
                    }.onFailure(::onFeedFailure).getOrDefault(emptyList())
                    if (suppPrograms.isNotEmpty()) {
                        acceptSourceBatch(sourceLabel, suppPrograms)
                        stillMissing = findMissingIsraeliChannels(channels, claimedStreamIds)
                        val charltonStillMissing = stillMissing.any {
                            IsraeliChannelDictionary.isCharltonSportChannel(it.name, it.categoryName)
                        }
                        if (stillMissing.isEmpty() || (!charltonStillMissing && stillMissing.size <= 4)) {
                            break
                        }
                    }
                }
            }
        }

        // 2. Provider XMLTV + User Extra XMLTV Feeds — ONLY for channels not yet claimed!
        var providerFeedParsed = false
        validUrls.forEachIndexed { idx, url ->
            val remainingChannels = channels.filter { it.streamId !in claimedStreamIds }
            if (remainingChannels.isEmpty()) return@forEachIndexed
            onProgress(
                SyncProgress(
                    true,
                    if (idx == 0) "משלב לוח שידורים מהספק..." else "משלב מקור EPG חיצוני נוסף...",
                    0.95f
                )
            )
            val parsed = runCatching {
                epgParser.fetchAndParse(playlistId, url, remainingChannels)
            }.onFailure(::onFeedFailure).getOrDefault(emptyList()).let { list ->
                // The "guide time offset" setting fixes a provider feed that is hours off. It is
                // applied here, to that feed only: the Israeli public guides and the Xtream short
                // guide already carry correct times.
                EpgOffset.applyToFeed(list, url, providerEpgOffsetMinutes)
            }
            // A busy server may also answer with an empty guide: treated like a failed download.
            if (parsed.isNotEmpty()) providerFeedParsed = true else feedFailed = true
            acceptSourceBatch(if (idx == 0) "ספק" else "חיצוני", parsed)
        }

        val finalPrograms = trimToBudget(
            programs = merged.values.toList(),
            nowMs = nowMs,
            maxPrograms = memoryBudget.epgMaxPrograms,
            startOf = { it.startTimeMs },
            endOf = { it.endTimeMs }
        )
        merged.clear()
        if (finalPrograms.isNotEmpty()) {
            // Stored times already include the correction they were downloaded with. When the viewer
            // changed it and a provider feed arrived with the new one, old rows are dropped rather
            // than kept hours off; when no provider feed arrived they stay, and the new correction
            // is not marked as applied (providerGuideStored), so it is tried again later.
            val storedTimesStillFit = storedEpgOffsetMinutes == providerEpgOffsetMinutes || !providerFeedParsed
            if (feedFailed && storedTimesStillFit) {
                dao.replaceEpgKeepingUncovered(playlistId, finalPrograms, nowMs)
            } else {
                dao.replaceEpg(playlistId, finalPrograms)
            }
        }
        providerGuideStored[playlistId] = providerFeedParsed && finalPrograms.isNotEmpty()

        val charltonBucketsPresent = HashSet<String>()
        val charltonBucketsCovered = HashSet<String>()
        for (ch in channels) {
            val bucket = IsraeliChannelDictionary.resolveCanonicalBucket(ch.name, ch.categoryName, assumeIsraeliFeed = false)
            if (bucket != null && bucket in IsraeliChannelDictionary.CHARLTON_BUCKETS) {
                charltonBucketsPresent.add(bucket)
                if (ch.streamId in claimedStreamIds) {
                    charltonBucketsCovered.add(bucket)
                }
            }
        }

        return EpgRefreshSummary(
            totalPrograms = finalPrograms.size,
            charltonBucketsCovered = charltonBucketsCovered.size,
            charltonBucketsTotal = charltonBucketsPresent.size,
            sourceBreakdown = sourceStats.joinToString(" • ")
        )
    }

    suspend fun loadVodDetails(profile: PlaylistProfile, vod: CachedVodEntity): VodDetails {
        return if (profile.playlistType == PlaylistType.XTREAM) {
            xtreamClient.fetchVodDetails(vod, profile.serverUrl, profile.username, profile.password)
        } else {
            VodDetails(
                streamId = vod.streamId,
                title = vod.name,
                plot = "",
                cast = "",
                director = "",
                genre = vod.categoryName,
                releaseDate = "",
                duration = "",
                rating = vod.rating,
                posterUrl = vod.posterUrl,
                backdropUrl = vod.posterUrl,
                streamUrl = vod.streamUrl
            )
        }
    }

    suspend fun loadSeriesDetails(profile: PlaylistProfile, series: CachedSeriesEntity): SeriesDetails {
        return if (profile.playlistType == PlaylistType.XTREAM) {
            xtreamClient.fetchSeriesDetails(series, profile.serverUrl, profile.username, profile.password)
        } else {
            val singleEpisode = if (series.directStreamUrl.isNotBlank()) {
                mapOf(
                    1 to listOf(
                        SeriesEpisode(
                            id = series.seriesId,
                            episodeNum = 1,
                            seasonNum = 1,
                            title = series.name,
                            plot = series.plot,
                            duration = "",
                            thumbnailUrl = series.posterUrl,
                            containerExtension = "mp4",
                            streamUrl = series.directStreamUrl
                        )
                    )
                )
            } else {
                emptyMap()
            }
            SeriesDetails(
                seriesId = series.seriesId,
                title = series.name,
                plot = series.plot,
                cast = "",
                director = "",
                genre = series.genre.ifBlank { series.categoryName },
                releaseDate = series.releaseDate,
                rating = series.rating,
                posterUrl = series.posterUrl,
                backdropUrl = series.backdropUrl.ifBlank { series.posterUrl },
                seasons = singleEpisode
            )
        }
    }
}

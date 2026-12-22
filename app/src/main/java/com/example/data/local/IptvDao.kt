package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class ChannelOwner(val playlistId: String, val streamId: String)

@Dao
interface IptvDao {

    // --- LIVE CHANNELS ---
    @Query("SELECT * FROM cached_channels WHERE playlistId = :playlistId ORDER BY number ASC, name ASC")
    fun observeChannels(playlistId: String): Flow<List<CachedChannelEntity>>

    @Query("SELECT DISTINCT categoryName FROM cached_channels WHERE playlistId = :playlistId ORDER BY categoryName ASC")
    fun observeChannelCategories(playlistId: String): Flow<List<String>>

    /** Which cached providers have each of these channel ids. */
    @Query("SELECT DISTINCT playlistId, streamId FROM cached_channels WHERE streamId IN (:streamIds)")
    suspend fun channelOwners(streamIds: List<String>): List<ChannelOwner>

    @Query("SELECT COUNT(*) FROM cached_channels WHERE playlistId = :playlistId")
    suspend fun countChannels(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<CachedChannelEntity>)

    @Query("DELETE FROM cached_channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsForPlaylist(playlistId: String)

    // --- VOD MOVIES ---
    @Query("SELECT * FROM cached_vod WHERE playlistId = :playlistId ORDER BY addedTimestamp DESC, name ASC")
    fun observeVod(playlistId: String): Flow<List<CachedVodEntity>>

    @Query("SELECT streamUrl FROM cached_vod WHERE playlistId = :playlistId AND streamId = :streamId LIMIT 1")
    suspend fun vodStreamUrl(playlistId: String, streamId: String): String?

    @Query("SELECT DISTINCT categoryName FROM cached_vod WHERE playlistId = :playlistId ORDER BY categoryName ASC")
    fun observeVodCategories(playlistId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVod(items: List<CachedVodEntity>)

    @Query("DELETE FROM cached_vod WHERE playlistId = :playlistId")
    suspend fun deleteVodForPlaylist(playlistId: String)

    // --- SERIES ---
    @Query("SELECT * FROM cached_series WHERE playlistId = :playlistId ORDER BY name ASC")
    fun observeSeries(playlistId: String): Flow<List<CachedSeriesEntity>>

    @Query("SELECT DISTINCT categoryName FROM cached_series WHERE playlistId = :playlistId ORDER BY categoryName ASC")
    fun observeSeriesCategories(playlistId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(items: List<CachedSeriesEntity>)

    @Query("DELETE FROM cached_series WHERE playlistId = :playlistId")
    suspend fun deleteSeriesForPlaylist(playlistId: String)

    // --- REAL CATEGORY NAMES (anything but the default one) ---
    @Query("SELECT EXISTS(SELECT 1 FROM cached_channels WHERE playlistId = :playlistId AND categoryName != :defaultName)")
    suspend fun hasNamedChannelCategories(playlistId: String, defaultName: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM cached_vod WHERE playlistId = :playlistId AND categoryName != :defaultName)")
    suspend fun hasNamedVodCategories(playlistId: String, defaultName: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM cached_series WHERE playlistId = :playlistId AND categoryName != :defaultName)")
    suspend fun hasNamedSeriesCategories(playlistId: String, defaultName: String): Boolean

    // --- EPG PROGRAMS ---
    @Query(
        """
        SELECT * FROM cached_epg
        WHERE playlistId = :playlistId AND endTimeMs >= :windowStartMs AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs ASC
        LIMIT :rowLimit
        """
    )
    fun observeEpgWindow(
        playlistId: String,
        windowStartMs: Long,
        windowEndMs: Long,
        rowLimit: Int
    ): Flow<List<CachedEpgEntity>>

    /** One-off read of some channels' guide around a past moment (a match's kickoff). */
    @Query(
        """
        SELECT * FROM cached_epg
        WHERE playlistId = :playlistId AND channelEpgId IN (:channelKeys)
          AND endTimeMs >= :startMs AND startTimeMs <= :endMs
        ORDER BY startTimeMs ASC
        """
    )
    suspend fun epgForChannelsInRange(
        playlistId: String,
        channelKeys: List<String>,
        startMs: Long,
        endMs: Long
    ): List<CachedEpgEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<CachedEpgEntity>)

    @Query("DELETE FROM cached_epg WHERE playlistId = :playlistId")
    suspend fun deleteEpgForPlaylist(playlistId: String)

    @Query("DELETE FROM cached_epg WHERE playlistId = :playlistId AND endTimeMs <= :nowMs")
    suspend fun deleteEndedEpg(playlistId: String, nowMs: Long)

    @Query("DELETE FROM cached_epg WHERE playlistId = :playlistId AND channelEpgId IN (:channelKeys)")
    suspend fun deleteEpgForChannels(playlistId: String, channelKeys: List<String>)

    // --- GLOBAL LOCAL SEARCH ---
    @Query("SELECT * FROM cached_channels WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') LIMIT 60")
    fun searchChannels(playlistId: String, query: String): Flow<List<CachedChannelEntity>>

    /** [hidden] categories are left out before the limit, so they can't use up the results. At most 999 values. */
    @Query("SELECT * FROM cached_vod WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') AND categoryName NOT IN (:hidden) LIMIT 60")
    fun searchVod(playlistId: String, query: String, hidden: List<String>): Flow<List<CachedVodEntity>>

    /** [hidden] categories are left out before the limit, so they can't use up the results. At most 999 values. */
    @Query("SELECT * FROM cached_series WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') AND categoryName NOT IN (:hidden) LIMIT 60")
    fun searchSeries(playlistId: String, query: String, hidden: List<String>): Flow<List<CachedSeriesEntity>>

    // --- ATOMIC REPLACE HELPERS ---
    /** Replaces the cached catalog. A null [vod] or [series] list keeps what is cached (fetch failed). */
    @Transaction
    suspend fun replaceCatalog(
        playlistId: String,
        channels: List<CachedChannelEntity>,
        vod: List<CachedVodEntity>?,
        series: List<CachedSeriesEntity>?
    ) {
        deleteChannelsForPlaylist(playlistId)
        channels.chunked(500).forEach { insertChannels(it) }
        if (vod != null) {
            deleteVodForPlaylist(playlistId)
            vod.chunked(500).forEach { insertVod(it) }
        }
        if (series != null) {
            deleteSeriesForPlaylist(playlistId)
            series.chunked(500).forEach { insertSeries(it) }
        }
    }

    @Transaction
    suspend fun replaceEpg(playlistId: String, programs: List<CachedEpgEntity>) {
        deleteEpgForPlaylist(playlistId)
        programs.chunked(500).forEach { insertEpgPrograms(it) }
    }

    /**
     * Like [replaceEpg], but a channel with nothing on now or later in [programs] keeps its stored
     * programmes that have not ended yet. Used when a guide feed could not be downloaded. Works in
     * SQL only: the stored guide is never read into memory.
     */
    @Transaction
    suspend fun replaceEpgKeepingUncovered(playlistId: String, programs: List<CachedEpgEntity>, nowMs: Long) {
        deleteEndedEpg(playlistId, nowMs)
        val covered = programs.asSequence().filter { it.endTimeMs > nowMs }.mapTo(HashSet()) { it.channelEpgId }
        // SQLite takes at most 999 values in one query.
        covered.chunked(500).forEach { deleteEpgForChannels(playlistId, it) }
        programs.chunked(500).forEach { insertEpgPrograms(it) }
    }

    @Transaction
    suspend fun clearVodAndSeries(playlistId: String) {
        deleteVodForPlaylist(playlistId)
        deleteSeriesForPlaylist(playlistId)
    }

    @Transaction
    suspend fun deleteAllForPlaylist(playlistId: String) {
        deleteChannelsForPlaylist(playlistId)
        deleteVodForPlaylist(playlistId)
        deleteSeriesForPlaylist(playlistId)
        deleteEpgForPlaylist(playlistId)
    }
}

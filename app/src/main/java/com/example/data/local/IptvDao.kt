package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface IptvDao {

    // --- LIVE CHANNELS ---
    @Query("SELECT * FROM cached_channels WHERE playlistId = :playlistId ORDER BY number ASC, name ASC")
    fun observeChannels(playlistId: String): Flow<List<CachedChannelEntity>>

    @Query("SELECT DISTINCT categoryName FROM cached_channels WHERE playlistId = :playlistId ORDER BY categoryName ASC")
    fun observeChannelCategories(playlistId: String): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM cached_channels WHERE playlistId = :playlistId")
    suspend fun countChannels(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<CachedChannelEntity>)

    @Query("DELETE FROM cached_channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsForPlaylist(playlistId: String)

    // --- VOD MOVIES ---
    @Query("SELECT * FROM cached_vod WHERE playlistId = :playlistId ORDER BY addedTimestamp DESC, name ASC")
    fun observeVod(playlistId: String): Flow<List<CachedVodEntity>>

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

    // --- EPG PROGRAMS ---
    @Query(
        """
        SELECT * FROM cached_epg
        WHERE playlistId = :playlistId AND endTimeMs >= :windowStartMs AND startTimeMs <= :windowEndMs
        ORDER BY startTimeMs ASC
        LIMIT 25000
        """
    )
    fun observeEpgWindow(
        playlistId: String,
        windowStartMs: Long,
        windowEndMs: Long
    ): Flow<List<CachedEpgEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<CachedEpgEntity>)

    @Query("DELETE FROM cached_epg WHERE playlistId = :playlistId")
    suspend fun deleteEpgForPlaylist(playlistId: String)

    // --- GLOBAL LOCAL SEARCH ---
    @Query("SELECT * FROM cached_channels WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') LIMIT 60")
    fun searchChannels(playlistId: String, query: String): Flow<List<CachedChannelEntity>>

    @Query("SELECT * FROM cached_vod WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') LIMIT 60")
    fun searchVod(playlistId: String, query: String): Flow<List<CachedVodEntity>>

    @Query("SELECT * FROM cached_series WHERE playlistId = :playlistId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') LIMIT 60")
    fun searchSeries(playlistId: String, query: String): Flow<List<CachedSeriesEntity>>

    // --- ATOMIC REPLACE HELPERS ---
    @Transaction
    suspend fun replaceCatalog(
        playlistId: String,
        channels: List<CachedChannelEntity>,
        vod: List<CachedVodEntity>,
        series: List<CachedSeriesEntity>
    ) {
        deleteChannelsForPlaylist(playlistId)
        deleteVodForPlaylist(playlistId)
        deleteSeriesForPlaylist(playlistId)
        channels.chunked(500).forEach { insertChannels(it) }
        vod.chunked(500).forEach { insertVod(it) }
        series.chunked(500).forEach { insertSeries(it) }
    }

    @Transaction
    suspend fun replaceEpg(playlistId: String, programs: List<CachedEpgEntity>) {
        deleteEpgForPlaylist(playlistId)
        programs.chunked(500).forEach { insertEpgPrograms(it) }
    }

    @Transaction
    suspend fun deleteAllForPlaylist(playlistId: String) {
        deleteChannelsForPlaylist(playlistId)
        deleteVodForPlaylist(playlistId)
        deleteSeriesForPlaylist(playlistId)
        deleteEpgForPlaylist(playlistId)
    }
}

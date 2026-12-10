package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_channels",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "categoryName"]),
        Index(value = ["playlistId", "epgChannelId"])
    ]
)
data class CachedChannelEntity(
    @PrimaryKey val uid: String,
    val playlistId: String,
    val streamId: String,
    val number: Int,
    val name: String,
    val categoryName: String,
    val logoUrl: String,
    val streamUrl: String,
    val epgChannelId: String,
    val tvArchive: Boolean = false,
    val tvArchiveDurationDays: Int = 0
)

@Entity(
    tableName = "cached_vod",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "categoryName"])
    ]
)
data class CachedVodEntity(
    @PrimaryKey val uid: String,
    val playlistId: String,
    val streamId: String,
    val name: String,
    val categoryName: String,
    val posterUrl: String,
    val streamUrl: String,
    val containerExtension: String,
    val rating: String,
    val addedTimestamp: Long
)

@Entity(
    tableName = "cached_series",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "categoryName"])
    ]
)
data class CachedSeriesEntity(
    @PrimaryKey val uid: String,
    val playlistId: String,
    val seriesId: String,
    val name: String,
    val categoryName: String,
    val posterUrl: String,
    val backdropUrl: String,
    val plot: String,
    val genre: String,
    val rating: String,
    val releaseDate: String,
    val directStreamUrl: String
)

@Entity(
    tableName = "cached_epg",
    indices = [
        Index(value = ["playlistId", "channelEpgId", "startTimeMs"]),
        Index(value = ["playlistId", "endTimeMs"])
    ]
)
data class CachedEpgEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: String,
    val channelEpgId: String,
    val title: String,
    val description: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)

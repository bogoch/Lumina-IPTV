package com.example.data.iptv

data class XtreamAccountInfo(
    val status: String,
    val expiryDateFormatted: String,
    val activeConnections: String,
    val maxConnections: String,
    val serverTimezone: String
)

data class VodDetails(
    val streamId: String,
    val title: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val duration: String,
    val rating: String,
    val posterUrl: String,
    val backdropUrl: String,
    val streamUrl: String
)

data class SeriesEpisode(
    val id: String,
    val episodeNum: Int,
    val seasonNum: Int,
    val title: String,
    val plot: String,
    val duration: String,
    val thumbnailUrl: String,
    val containerExtension: String,
    val streamUrl: String
)

data class SeriesDetails(
    val seriesId: String,
    val title: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val posterUrl: String,
    val backdropUrl: String,
    val seasons: Map<Int, List<SeriesEpisode>>
)

data class SyncProgress(
    val isSyncing: Boolean = false,
    val stageMessage: String = "",
    val fraction: Float = 0f,
    val errorMessage: String? = null
)

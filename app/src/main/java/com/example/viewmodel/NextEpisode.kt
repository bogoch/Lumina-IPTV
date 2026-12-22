package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.iptv.SeriesEpisode
import com.example.data.local.CachedSeriesEntity

/** Which episode follows the one playing. */
object NextEpisode {

    fun after(
        series: CachedSeriesEntity,
        episodeId: String,
        seasonNum: Int,
        allSeasons: Map<Int, List<SeriesEpisode>>
    ): NextEpisodeInfo? {
        if (allSeasons.isEmpty()) return null
        val sortedSeasonKeys = allSeasons.keys.sorted()
        val currentSeasonEpisodes = allSeasons[seasonNum].orEmpty()
        val curIdx = currentSeasonEpisodes.indexOfFirst { it.id == episodeId }
        if (curIdx >= 0 && curIdx + 1 < currentSeasonEpisodes.size) {
            return NextEpisodeInfo(series, currentSeasonEpisodes[curIdx + 1], allSeasons)
        }
        val nextSeasonKey = sortedSeasonKeys.firstOrNull { it > seasonNum } ?: return null
        val nextFirstEp = allSeasons[nextSeasonKey]?.firstOrNull() ?: return null
        return NextEpisodeInfo(series, nextFirstEp, allSeasons)
    }

    /** Same, for an episode known only by its id (resumed from the history); null when it's not in the series. */
    fun afterId(
        series: CachedSeriesEntity,
        episodeId: String,
        allSeasons: Map<Int, List<SeriesEpisode>>
    ): NextEpisodeInfo? {
        val seasonNum = allSeasons.entries.firstOrNull { (_, eps) -> eps.any { it.id == episodeId } }?.key ?: return null
        return after(series, episodeId, seasonNum, allSeasons)
    }

    /**
     * [active] with [next] attached, if it is still the episode [next] was looked up for. Nothing
     * else changes: the player restarts only when the stream link does.
     */
    fun attach(active: PlaybackRequest?, playlistId: String, episodeId: String, next: NextEpisodeInfo): PlaybackRequest? =
        if (active != null && active.contentType == MediaContentType.EPISODE &&
            active.playlistId == playlistId && active.itemKey == episodeId && active.nextEpisode == null
        ) {
            active.copy(nextEpisode = next)
        } else {
            active
        }
}

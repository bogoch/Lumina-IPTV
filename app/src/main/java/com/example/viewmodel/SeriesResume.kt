package com.example.viewmodel

import com.example.data.cloud.MediaContentType
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.SeriesEpisode

/** Which episode the main button of a series page plays. */
object SeriesResume {

    enum class Kind {
        /** Nothing of this series was watched yet. */
        START,

        /** The episode in progress, or the next one to watch. */
        CONTINUE,

        /** Everything was watched: the episode after the last one (the first after the finale), from its beginning. */
        REWATCH
    }

    /** [episode] is always the one in the series as loaded now, so its link is the current one. */
    data class Pick(
        val episode: SeriesEpisode,
        val season: Int,
        val kind: Kind,
        /** The last episode watched, when nothing comes after it and nothing was skipped. */
        val finaleId: String? = null
    ) {
        val label: String
            get() {
                val which = "עונה $season פרק ${episode.episodeNum}"
                return when (kind) {
                    Kind.START -> "נגן $which"
                    Kind.CONTINUE -> "המשך $which"
                    Kind.REWATCH -> "מההתחלה: $which"
                }
            }
    }

    /**
     * [history] is newest first. The last episode watched decides: still in progress, it goes on;
     * finished, the next one not watched yet comes, in the next season if needed. When there is none,
     * an episode that was skipped. With everything watched it is a rewatch: the one after the last one
     * watched, or the first again. Specials (season 0) come up only when a
     * special was the last one watched, or when the series has nothing else.
     */
    fun pick(
        playlistId: String,
        seasons: Map<Int, List<SeriesEpisode>>,
        history: List<WatchProgress>,
        watchedIds: Set<String>
    ): Pick? {
        val all = seasons.toSortedMap().flatMap { (season, episodes) -> episodes.map { season to it } }
        val (regular, specials) = all.partition { (season, _) -> season > 0 }
        val main = regular.ifEmpty { specials }
        val first = main.firstOrNull() ?: return null
        fun pickOf(item: Pair<Int, SeriesEpisode>, kind: Kind) = Pick(item.second, item.first, kind)

        val byId = all.associateBy { it.second.id }
        val last = history.firstOrNull {
            it.playlistId == playlistId && it.contentType == MediaContentType.EPISODE.name && it.itemKey in byId &&
                (it.itemKey in watchedIds || ContinueWatching.isShown(it))
        } ?: return pickOf(first, Kind.START)
        val current = byId.getValue(last.itemKey)
        if (last.itemKey !in watchedIds) return pickOf(current, Kind.CONTINUE)

        val sameKind = if (current in main) main else specials
        val next = sameKind.drop(sameKind.indexOf(current) + 1).firstOrNull { it.second.id !in watchedIds }
            ?: main.firstOrNull { it.second.id !in watchedIds }
        if (next != null) return pickOf(next, Kind.CONTINUE)
        val after = sameKind.getOrNull(sameKind.indexOf(current) + 1)
        return pickOf(after ?: first, Kind.REWATCH).copy(finaleId = last.itemKey.takeIf { after == null })
    }

    /**
     * [known] (see [ContinueWatching.episodeKey]) brought up to date with a series whose episodes
     * were just loaded: its last watched episode is added when none follows, and taken out when one
     * does (a new season). Episodes no longer in the history are dropped.
     */
    fun updateLastEpisodes(
        known: Set<String>,
        playlistId: String,
        seasons: Map<Int, List<SeriesEpisode>>,
        history: List<WatchProgress>
    ): Set<String> {
        val watchedIds = history.filter {
            it.playlistId == playlistId && it.contentType == MediaContentType.EPISODE.name && ContinueWatching.isWatched(it)
        }.map { it.itemKey }.toSet()
        val pick = pick(playlistId, seasons, history, watchedIds) ?: return known
        val ofSeries = seasons.values.flatten().map { ContinueWatching.episodeKey(playlistId, it.id) }.toSet()
        val finale = pick.finaleId?.let { ContinueWatching.episodeKey(playlistId, it) }
        if (finale == null) return known - ofSeries
        val inHistory = history.map { ContinueWatching.episodeKey(it.playlistId, it.itemKey) }.toSet()
        return known.filter { it in inHistory && it !in ofSeries }.toSet() + finale
    }
}

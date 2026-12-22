package com.example.ui.player

import com.example.data.cloud.MediaContentType
import com.example.data.iptv.IsraeliChannelDictionary
import com.example.data.local.CachedChannelEntity
import com.example.ui.components.sortChannelsByFavoriteOrder
import com.example.viewmodel.favoriteCompositeKey

internal enum class QuickZapFilter(val label: String) {
    CONTEXT("הקטגוריה"),
    FAVORITES("מועדפים"),
    ALL("הכל");

    companion object {
        fun fromRaw(raw: String?): QuickZapFilter? = entries.firstOrNull { it.name == raw }
    }
}

/** What the player's channel drawer shows. */
internal data class QuickZapList(
    val filter: QuickZapFilter,
    /** The whole list of the filter: the zap list once a channel is picked. */
    val base: List<CachedChannelEntity>,
    /** [base] after the search. */
    val shown: List<CachedChannelEntity>,
    /** The playing channel in [shown], or -1. */
    val currentIndex: Int,
    val favoriteCount: Int
) {
    companion object {
        fun hasDistinctContext(context: List<CachedChannelEntity>, all: List<CachedChannelEntity>): Boolean =
            context.isNotEmpty() && context.size < all.size

        /**
         * [chosen] was pressed in this opening of the drawer and always holds; [remembered] is from
         * an earlier one and gives way to the default when it has nothing to show here.
         */
        fun resolveFilter(
            chosen: QuickZapFilter?,
            remembered: QuickZapFilter?,
            hasContext: Boolean,
            hasFavorites: Boolean
        ): QuickZapFilter {
            val default = if (hasContext) QuickZapFilter.CONTEXT else QuickZapFilter.ALL
            return when (val wanted = chosen ?: remembered) {
                QuickZapFilter.CONTEXT, null -> default
                QuickZapFilter.FAVORITES -> if (chosen != null || hasFavorites) wanted else default
                QuickZapFilter.ALL -> wanted
            }
        }

        /** Goes over the whole catalog: never on the main thread. */
        fun build(
            chosen: QuickZapFilter?,
            remembered: QuickZapFilter?,
            context: List<CachedChannelEntity>,
            all: List<CachedChannelEntity>,
            favoriteKeys: Set<String>,
            favoriteOrder: List<String>,
            query: String,
            activeChannelId: String
        ): QuickZapList {
            val favorites = sortChannelsByFavoriteOrder(
                all.filter { favoriteCompositeKey(MediaContentType.LIVE, it.streamId) in favoriteKeys },
                favoriteOrder
            )
            val filter = resolveFilter(chosen, remembered, hasDistinctContext(context, all), favorites.isNotEmpty())
            val base = when (filter) {
                QuickZapFilter.CONTEXT -> context
                QuickZapFilter.FAVORITES -> favorites
                QuickZapFilter.ALL -> all
            }
            val shown = search(base, query.trim())
            return QuickZapList(
                filter = filter,
                base = base,
                shown = shown,
                currentIndex = shown.indexOfFirst { it.streamId == activeChannelId },
                favoriteCount = favorites.size
            )
        }

        private fun search(channels: List<CachedChannelEntity>, query: String): List<CachedChannelEntity> {
            if (query.isEmpty()) return channels
            val expanded = IsraeliChannelDictionary.expandSearchTerms(query)
            if (expanded.isEmpty()) {
                val lower = query.lowercase()
                return channels.filter { it.name.lowercase().contains(lower) || it.categoryName.lowercase().contains(lower) }
            }
            return channels.filter { IsraeliChannelDictionary.matchesSearch(it.name, it.name, it.categoryName, expanded) }
        }
    }
}

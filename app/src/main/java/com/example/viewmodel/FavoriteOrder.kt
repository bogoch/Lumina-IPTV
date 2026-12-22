package com.example.viewmodel

internal object FavoriteOrder {
    /**
     * [ordered] favourites with [id] moved one step past its nearest neighbour in [visible], or null
     * when there is none. Favourites hidden on this device keep their place: the order is shared
     * with the other devices.
     */
    fun move(ordered: List<String>, visible: Set<String>, id: String, up: Boolean): List<String>? {
        val from = ordered.indexOf(id)
        if (from < 0) return null
        val step = if (up) -1 else 1
        var to = from + step
        while (to in ordered.indices && ordered[to] !in visible) to += step
        if (to !in ordered.indices) return null
        return ordered.toMutableList().apply { add(to, removeAt(from)) }
    }
}

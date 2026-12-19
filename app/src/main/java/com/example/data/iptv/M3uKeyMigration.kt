package com.example.data.iptv

/**
 * M3U items used to be keyed by their position in the list ("m3u_12"). Saved favourites and
 * watch history still carry those keys, plus the item's link, so the link finds the new key.
 */
object M3uKeyMigration {
    /** Old key -> new key, for saved items whose link is in the current catalog. */
    fun plan(saved: List<Pair<String, String>>, newKeyByUrl: Map<String, String>): Map<String, String> =
        saved.asSequence()
            .filter { (key, url) -> M3uParser.LEGACY_KEY.matches(key) && url.isNotBlank() }
            .mapNotNull { (key, url) -> newKeyByUrl[url.trim()]?.let { key to it } }
            .filter { (old, new) -> old != new }
            .toMap()
}

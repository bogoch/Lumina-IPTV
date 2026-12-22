package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlaylistType {
    XTREAM,
    M3U_URL,
    M3U_LOCAL;

    companion object {
        fun fromRaw(raw: String): PlaylistType =
            entries.firstOrNull { it.name == raw } ?: M3U_URL
    }
}

enum class MediaContentType {
    LIVE,
    MOVIE,
    SERIES,
    EPISODE;

    companion object {
        fun fromRaw(raw: String): MediaContentType =
            entries.firstOrNull { it.name == raw } ?: LIVE
    }
}

fun sanitizeFirestoreDocId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .trim('_')
        .take(100)
    return cleaned.ifBlank { "item_${raw.hashCode().toUInt()}" }
}

@Keep
@IgnoreExtraProperties
data class PlaylistProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = PlaylistType.XTREAM.name,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val epgUrl: String = "",
    val active: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val pinnedCategories: List<String> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val playlistType: PlaylistType
        get() = PlaylistType.fromRaw(type)

    val realPinnedCategories: List<String>
        get() = pinnedCategories.filterNot { it.startsWith(FAV_ORDER_PREFIX) || it.startsWith(HIGHLIGHTLY_KEY_PREFIX) }

    /**
     * The account copy of the Highlightly key, kept as a tagged entry in [pinnedCategories] (the
     * deployed Firestore rules already allow that field, so no rules change is needed). Null when
     * this playlist carries no entry; an empty string means the key was deleted on purpose.
     */
    val cloudHighlightlyKey: String?
        get() = pinnedCategories.firstOrNull { it.startsWith(HIGHLIGHTLY_KEY_PREFIX) }
            ?.removePrefix(HIGHLIGHTLY_KEY_PREFIX)

    /** Hidden categories chosen by the user, without the tagged stream-quality entries. */
    val realHiddenCategories: List<String>
        get() = hiddenCategories.filterNot { it.startsWith(STREAM_QUALITY_PREFIX) }

    /**
     * The account copy of the measured stream qualities of this provider, keyed by stream id.
     * Kept as tagged entries in [hiddenCategories]: the deployed Firestore rules already allow
     * that field (and cap only the number of entries), so no rules change is needed.
     */
    val cloudStreamQualities: Map<String, com.example.data.local.MeasuredQuality>
        get() = decodeStreamQualities(hiddenCategories)

    /** [encodePinnedAndFavOrder] that keeps this playlist's Highlightly key entry. */
    fun encodePinnedKeepingSettings(realPinned: List<String>, favOrder: List<String>): List<String> =
        encodePinnedAndFavOrder(realPinned, favOrder, cloudHighlightlyKey)

    val cloudFavoriteOrder: List<String>
        get() = pinnedCategories.mapNotNull { entry ->
            if (entry.startsWith(FAV_ORDER_PREFIX)) {
                entry.removePrefix(FAV_ORDER_PREFIX).takeIf { it.isNotBlank() }
            } else {
                null
            }
        }

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to name.trim().take(80),
            "type" to PlaylistType.fromRaw(type).name,
            "serverUrl" to serverUrl.trim().take(1000),
            "active" to active,
            "lastSyncedAtMs" to lastSyncedAtMs.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (username.isNotBlank()) raw["username"] = username.trim().take(160)
        if (password.isNotBlank()) raw["password"] = password.trim().take(160)
        if (epgUrl.isNotBlank()) raw["epgUrl"] = epgUrl.trim().take(1000)
        if (pinnedCategories.isNotEmpty()) raw["pinnedCategories"] = pinnedCategories.distinct().take(200)
        if (hiddenCategories.isNotEmpty()) raw["hiddenCategories"] = hiddenCategories.distinct().take(300)
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        const val FAV_ORDER_PREFIX = "__favord__:"
        const val WATCHLIST_KEY_PREFIX = "wl::"
        const val HIGHLIGHTLY_KEY_PREFIX = "__hlkey__:"

        const val STREAM_QUALITY_PREFIX = "__sq__:"
        private const val STREAM_QUALITY_CHUNK_CHARS = 20_000
        const val MAX_STREAM_QUALITIES = 4000

        /** Firestore rules cap hiddenCategories at 300 entries. */
        const val MAX_HIDDEN_ENTRIES = 300

        /** "id=w,h,fps,codec,measuredAtMin;id=..." split into a few long entries. */
        fun encodeStreamQualities(byStreamId: Map<String, com.example.data.local.MeasuredQuality>): List<String> {
            val items = byStreamId.entries
                .filter { (id, q) -> q.isKnown && id.isNotBlank() && id.none { it in ";=,\n" } }
                .sortedBy { it.key }
                .take(MAX_STREAM_QUALITIES)
                .map { (id, q) -> "$id=${q.width},${q.height},${q.frameRate},${q.codec.filter { it !in ";=,\n" }},${q.measuredAtMin}" }
            val chunks = mutableListOf<String>()
            val current = StringBuilder()
            for (item in items) {
                if (current.isNotEmpty() && current.length + item.length + 1 > STREAM_QUALITY_CHUNK_CHARS) {
                    chunks += STREAM_QUALITY_PREFIX + current
                    current.clear()
                }
                if (current.isNotEmpty()) current.append(';')
                current.append(item)
            }
            if (current.isNotEmpty()) chunks += STREAM_QUALITY_PREFIX + current
            return chunks
        }

        fun decodeStreamQualities(hidden: List<String>): Map<String, com.example.data.local.MeasuredQuality> {
            val out = mutableMapOf<String, com.example.data.local.MeasuredQuality>()
            hidden.filter { it.startsWith(STREAM_QUALITY_PREFIX) }.forEach { entry ->
                entry.removePrefix(STREAM_QUALITY_PREFIX).split(';').forEach { item ->
                    val eq = item.indexOf('=')
                    if (eq <= 0) return@forEach
                    val parts = item.substring(eq + 1).split(',')
                    val w = parts.getOrNull(0)?.toIntOrNull() ?: return@forEach
                    val h = parts.getOrNull(1)?.toIntOrNull() ?: return@forEach
                    val q = com.example.data.local.MeasuredQuality(
                        w, h, parts.getOrNull(2)?.toIntOrNull() ?: 0, parts.getOrNull(3).orEmpty(),
                        parts.getOrNull(4)?.toLongOrNull() ?: 0L
                    )
                    if (q.isKnown) out[item.substring(0, eq)] = q
                }
            }
            return out
        }

        /**
         * [hidden] with its stream-quality entries replaced. The user's real hidden categories
         * always come first and are never cut; quality entries only use the room that is left.
         */
        fun withStreamQualities(
            hidden: List<String>,
            byStreamId: Map<String, com.example.data.local.MeasuredQuality>
        ): List<String> {
            val real = hidden.filterNot { it.startsWith(STREAM_QUALITY_PREFIX) }.distinct()
            val room = (MAX_HIDDEN_ENTRIES - real.size).coerceAtLeast(0)
            return real + encodeStreamQualities(byStreamId).take(room)
        }

        /** Per stream, the newer of two measurements (ties keep [base]). */
        fun newestStreamQualities(
            base: Map<String, com.example.data.local.MeasuredQuality>,
            other: Map<String, com.example.data.local.MeasuredQuality>
        ): Map<String, com.example.data.local.MeasuredQuality> {
            val out = base.toMutableMap()
            other.forEach { (id, q) ->
                val b = out[id]
                if (b == null || q.measuredAtMin > b.measuredAtMin) out[id] = q
            }
            return out
        }

        /** Firestore rules cap pinnedCategories at 200 entries. */
        const val MAX_PINNED_ENTRIES = 200

        fun encodePinnedAndFavOrder(
            realPinned: List<String>,
            favOrder: List<String>,
            highlightlyKey: String? = null
        ): List<String> {
            val keyEntry = highlightlyKey?.let { listOf(HIGHLIGHTLY_KEY_PREFIX + CloudAppSettings.cleanKey(it)) }.orEmpty()
            val cleanPinned = realPinned
                .filterNot { it.startsWith(FAV_ORDER_PREFIX) || it.startsWith(HIGHLIGHTLY_KEY_PREFIX) }
                .distinct()
                .take(80)
            val encodedFavs = favOrder
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_PINNED_ENTRIES - 80 - keyEntry.size)
                .map { "$FAV_ORDER_PREFIX$it" }
            return keyEntry + cleanPinned + encodedFavs
        }

        /** [pinned] with its Highlightly key entry replaced by [key], within the rules' size cap. */
        fun withHighlightlyKey(pinned: List<String>, key: String): List<String> {
            val rest = pinned.filterNot { it.startsWith(HIGHLIGHTLY_KEY_PREFIX) }.distinct()
            return (listOf(HIGHLIGHTLY_KEY_PREFIX + CloudAppSettings.cleanKey(key)) + rest).take(MAX_PINNED_ENTRIES)
        }
    }
}

/**
 * The account's favourites as last seen. [confirmed]: the server answered, so an entry missing from
 * [items] is really gone and one in it is really saved. False for the device's own cache, which may
 * be old or not loaded yet, and while a change made here is still on its way to the server.
 */
data class FavoritesSnapshot(val items: List<FavoriteItem> = emptyList(), val confirmed: Boolean = false)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playlistId: String = "",
    val itemKey: String = "",
    val contentType: String = MediaContentType.LIVE.name,
    val title: String = "",
    val category: String = "",
    val posterUrl: String = "",
    val streamUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val validType = when (contentType) {
            "LIVE", "MOVIE", "SERIES" -> contentType
            else -> "LIVE"
        }
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "playlistId" to playlistId.take(128),
            "itemKey" to itemKey.take(200),
            "contentType" to validType,
            "title" to title.trim().ifBlank { "Untitled" }.take(200),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (category.isNotBlank()) raw["category"] = category.trim().take(120)
        if (posterUrl.isNotBlank()) raw["posterUrl"] = posterUrl.trim().take(1000)
        if (streamUrl.isNotBlank()) raw["streamUrl"] = streamUrl.trim().take(1200)
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class WatchProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playlistId: String = "",
    val itemKey: String = "",
    val contentType: String = MediaContentType.LIVE.name,
    val title: String = "",
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val seriesId: String = "",
    val seasonNumber: Long = 0L,
    val episodeNumber: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun toCreateMap(uid: String): Map<String, Any> {
        val validType = when (contentType) {
            "LIVE", "MOVIE", "EPISODE" -> contentType
            else -> "LIVE"
        }
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "playlistId" to playlistId.take(128),
            "itemKey" to itemKey.take(200),
            "contentType" to validType,
            "title" to title.trim().ifBlank { "Untitled" }.take(200),
            "streamUrl" to streamUrl.trim().take(1200),
            "positionMs" to positionMs.coerceAtLeast(0L),
            "durationMs" to durationMs.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (subtitle.isNotBlank()) raw["subtitle"] = subtitle.trim().take(200)
        if (posterUrl.isNotBlank()) raw["posterUrl"] = posterUrl.trim().take(1000)
        if (seriesId.isNotBlank()) raw["seriesId"] = seriesId.trim().take(128)
        if (seasonNumber > 0L) raw["seasonNumber"] = seasonNumber
        if (episodeNumber > 0L) raw["episodeNumber"] = episodeNumber
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

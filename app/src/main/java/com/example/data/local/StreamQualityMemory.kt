package com.example.data.local

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The picture quality each live stream really had when it was last watched, read from the
 * player (not guessed from the channel name, which is often wrong). Streams that were never
 * watched have no entry, and the lists show nothing for them. Nothing is probed in the
 * background: only what was actually played gets remembered. Each entry carries the time it
 * was measured; between devices (account sync) the newest measurement wins.
 */
object StreamQualityMemory {

    private const val PREFS = "stream_quality_memory"
    private const val MAX_ENTRIES = 3000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadStarted = AtomicBoolean(false)
    private val loaded = CompletableDeferred<Unit>()
    private val _entries = MutableStateFlow<Map<String, MeasuredQuality>>(emptyMap())
    @Volatile private var appContext: Context? = null

    /** Call once at app start so the store is loaded and the account sync can use it. */
    fun attach(context: Context) {
        ensureLoaded(context)
    }

    /** All remembered qualities (empty until loaded). */
    val all: StateFlow<Map<String, MeasuredQuality>> get() = _entries.asStateFlow()

    /** Remembered qualities by [key]. Loads from disk off the main thread the first time. */
    fun entries(context: Context): StateFlow<Map<String, MeasuredQuality>> {
        ensureLoaded(context)
        return _entries.asStateFlow()
    }

    fun key(playlistId: String, streamId: String): String = "$playlistId|$streamId"

    /**
     * Orders backup sources by what was really measured: streams that played at 720p or better
     * first (more lines, then higher frame rate), then never-played ones in their given order,
     * then streams that measured below 720p. Stable, so equal entries keep the caller's order.
     */
    fun <T> rankByMeasured(items: List<T>, streamIdOf: (T) -> String, measured: (String) -> MeasuredQuality?): List<T> {
        fun tier(q: MeasuredQuality?): Int = when {
            q == null || !q.isKnown -> 1
            minOf(q.width, q.height) >= 720 -> 0
            else -> 2
        }
        return items.sortedWith(
            compareBy<T> { tier(measured(streamIdOf(it))) }
                .thenByDescending { measured(streamIdOf(it))?.let { q -> if (q.isKnown) minOf(q.width, q.height) else 0 } ?: 0 }
                .thenByDescending { measured(streamIdOf(it))?.frameRate ?: 0 }
        )
    }

    /** Remembered qualities of one provider, keyed by stream id. */
    fun forPlaylist(entries: Map<String, MeasuredQuality>, playlistId: String): Map<String, MeasuredQuality> {
        val prefix = "$playlistId|"
        return entries.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }

    /** Store what the player measured for this stream (skips rewriting an unchanged value). */
    fun record(context: Context, key: String, quality: MeasuredQuality) {
        if (!quality.isKnown) return
        ensureLoaded(context)
        val old = _entries.value[key]
        // Same quality measured again within a day: keep the stored entry, no write.
        if (old != null && old.sameQualityAs(quality) && quality.measuredAtMin - old.measuredAtMin < 60 * 24) return
        _entries.update { it + (key to quality) }
        persist(mapOf(key to quality))
    }

    /**
     * Takes in what other devices measured (from the account): a stream this device has no
     * value for, or a newer measurement than this device's. Waits for the disk load first, so
     * the device's own saved values are compared, not overwritten.
     */
    suspend fun mergeFromAccount(playlistId: String, byStreamId: Map<String, MeasuredQuality>) {
        if (byStreamId.isEmpty()) return
        loaded.await()
        val current = _entries.value
        val newer = byStreamId
            .mapKeys { key(playlistId, it.key) }
            .filter { (k, v) -> v.isKnown && current[k].let { it == null || v.measuredAtMin > it.measuredAtMin } }
        if (newer.isEmpty()) return
        _entries.update { it + newer }
        persist(newer)
    }

    /** Drops what was measured at a provider that was deleted. */
    fun forgetPlaylist(playlistId: String) {
        val prefix = key(playlistId, "")
        _entries.update { all -> all.filterKeys { !it.startsWith(prefix) } }
        val app = appContext ?: return
        scope.launch {
            // From disk, not from memory: it may not be loaded yet.
            loaded.await()
            _entries.update { all -> all.filterKeys { !it.startsWith(prefix) } }
            val stored = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = stored.edit()
            stored.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
            editor.apply()
        }
    }

    private fun persist(changes: Map<String, MeasuredQuality>) {
        val app = appContext ?: return
        scope.launch {
            val editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            changes.forEach { (k, v) -> editor.putString(k, v.encode()) }
            // Keep the file small: past the cap, drop the oldest measurements.
            val all = _entries.value
            if (all.size > MAX_ENTRIES) {
                val drop = all.entries.sortedBy { it.value.measuredAtMin }
                    .take(all.size - MAX_ENTRIES).map { it.key }.toSet()
                drop.forEach { editor.remove(it) }
                _entries.update { it - drop }
            }
            editor.apply()
        }
    }

    private fun ensureLoaded(context: Context) {
        if (appContext == null) appContext = context.applicationContext
        if (!loadStarted.compareAndSet(false, true)) return
        val app = context.applicationContext
        scope.launch {
            try {
                val stored = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
                    .mapNotNull { (k, v) -> (v as? String)?.let(MeasuredQuality::decode)?.let { k to it } }
                    .toMap()
                // Anything recorded while loading is newer than what was on disk.
                _entries.update { stored + it }
            } finally {
                loaded.complete(Unit)
            }
        }
    }
}

/** Picture quality the player reported for a stream. */
data class MeasuredQuality(
    val width: Int,
    val height: Int,
    val frameRate: Int = 0,
    /** Short codec name, e.g. "HEVC", "H.264", or "" when unknown. */
    val codec: String = "",
    /** When it was measured, in minutes since 1970 (0 = unknown, older than anything). */
    val measuredAtMin: Long = 0L
) {
    val isKnown: Boolean get() = height > 0 && width > 0

    /** Lines of picture: uses the shorter side, so a 1920x1080 stream is 1080p. */
    private val lines: Int get() = minOf(width, height)

    private val is4k: Boolean get() = lines >= 2000 || maxOf(width, height) >= 3800

    /** For comparing measurements within one viewing: more pixels, then more frames. */
    val rank: Long get() = width.toLong() * height * 1000 + frameRate

    fun sameQualityAs(other: MeasuredQuality): Boolean =
        width == other.width && height == other.height && frameRate == other.frameRate && codec == other.codec

    /** e.g. "4K", "1080p", "720p", "576p"; with 50/60 fps appended like "1080p50". */
    val shortLabel: String
        get() {
            val res = if (is4k) "4K" else "${lines}p"
            return if (frameRate >= 48) "$res$frameRate" else res
        }

    /** Full label for the player, e.g. "1080p · 50fps · HEVC". */
    val fullLabel: String
        get() = buildList {
            add(if (is4k) "4K ${lines}p" else "${lines}p")
            if (frameRate > 0) add("${frameRate}fps")
            if (codec.isNotBlank()) add(codec)
        }.joinToString(" · ")

    internal fun encode(): String = "$width|$height|$frameRate|$codec|$measuredAtMin"

    companion object {
        fun nowMin(): Long = System.currentTimeMillis() / 60_000L

        internal fun decode(raw: String): MeasuredQuality? {
            val p = raw.split('|')
            if (p.size < 2) return null
            val w = p[0].toIntOrNull() ?: return null
            val h = p[1].toIntOrNull() ?: return null
            val q = MeasuredQuality(
                w, h,
                p.getOrNull(2)?.toIntOrNull() ?: 0,
                p.getOrNull(3).orEmpty(),
                p.getOrNull(4)?.toLongOrNull() ?: 0L
            )
            return q.takeIf { it.isKnown }
        }

        /** Short codec name from a Media3 sample MIME type. */
        fun codecName(mimeType: String?): String = when {
            mimeType == null -> ""
            mimeType.contains("hevc", true) || mimeType.contains("h265", true) -> "HEVC"
            mimeType.contains("avc", true) || mimeType.contains("h264", true) -> "H.264"
            mimeType.contains("av01", true) -> "AV1"
            mimeType.contains("vp9", true) -> "VP9"
            mimeType.contains("mpeg2", true) -> "MPEG-2"
            else -> ""
        }
    }
}

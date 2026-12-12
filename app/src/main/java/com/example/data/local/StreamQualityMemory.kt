package com.example.data.local

import android.content.Context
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
 * The picture quality each live stream really had when it was last watched on this device,
 * read from the player (not guessed from the channel name, which is often wrong).
 * Streams that were never watched have no entry, and the lists show nothing for them.
 * Nothing is probed in the background: only what you actually played gets remembered.
 */
object StreamQualityMemory {

    private const val PREFS = "stream_quality_memory"
    private const val MAX_ENTRIES = 3000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadStarted = AtomicBoolean(false)
    private val _entries = MutableStateFlow<Map<String, MeasuredQuality>>(emptyMap())
    @Volatile private var appContext: Context? = null

    /** Call once at app start so the account sync can read and write the store. */
    fun attach(context: Context) {
        ensureLoaded(context)
    }

    /** All remembered qualities (empty until [attach] or another call loaded them). */
    val all: StateFlow<Map<String, MeasuredQuality>> get() = _entries.asStateFlow()

    /** Remembered qualities of one provider, keyed by stream id. */
    fun forPlaylist(entries: Map<String, MeasuredQuality>, playlistId: String): Map<String, MeasuredQuality> {
        val prefix = "$playlistId|"
        return entries.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }

    /**
     * Adds what other devices measured (from the account) for streams this device has no
     * value for. This device's own measurements are kept.
     */
    fun mergeFromAccount(playlistId: String, byStreamId: Map<String, MeasuredQuality>) {
        if (byStreamId.isEmpty()) return
        val current = _entries.value
        val missing = byStreamId
            .mapKeys { key(playlistId, it.key) }
            .filter { (k, v) -> v.isKnown && k !in current }
        if (missing.isEmpty()) return
        _entries.update { missing + it }
        val app = appContext ?: return
        scope.launch {
            val editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            missing.forEach { (k, v) -> editor.putString(k, v.encode()) }
            editor.apply()
        }
    }

    /** Remembered qualities by [key]. Loads from disk off the main thread the first time. */
    fun entries(context: Context): StateFlow<Map<String, MeasuredQuality>> {
        ensureLoaded(context)
        return _entries.asStateFlow()
    }

    fun key(playlistId: String, streamId: String): String = "$playlistId|$streamId"

    /** Store what the player measured for this stream (no-op if nothing changed). */
    fun record(context: Context, key: String, quality: MeasuredQuality) {
        if (!quality.isKnown) return
        ensureLoaded(context)
        if (_entries.value[key] == quality) return
        _entries.update { it + (key to quality) }
        val app = context.applicationContext
        scope.launch {
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = prefs.edit().putString(key, quality.encode())
            // Keep the file small: drop arbitrary old entries past the cap.
            val all = prefs.all
            if (all.size > MAX_ENTRIES) {
                all.keys.filter { it != key }.take(all.size - MAX_ENTRIES).forEach { editor.remove(it) }
            }
            editor.apply()
        }
    }

    private fun ensureLoaded(context: Context) {
        if (appContext == null) appContext = context.applicationContext
        if (!loadStarted.compareAndSet(false, true)) return
        val app = context.applicationContext
        scope.launch {
            val stored = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
                .mapNotNull { (k, v) -> (v as? String)?.let(MeasuredQuality::decode)?.let { k to it } }
                .toMap()
            // Anything recorded while loading wins over what was on disk.
            _entries.update { stored + it }
        }
    }
}

/** Picture quality the player reported for a stream. */
data class MeasuredQuality(
    val width: Int,
    val height: Int,
    val frameRate: Int = 0,
    /** Short codec name, e.g. "HEVC", "H.264", or "" when unknown. */
    val codec: String = ""
) {
    val isKnown: Boolean get() = height > 0 && width > 0

    /** Lines of picture: uses the shorter side, so a 1920x1080 stream is 1080p. */
    private val lines: Int get() = minOf(width, height)

    /** e.g. "4K", "1080p", "720p", "576p"; with 50/60 fps appended like "1080p50". */
    val shortLabel: String
        get() {
            val res = if (lines >= 2000 || maxOf(width, height) >= 3800) "4K" else "${lines}p"
            return if (frameRate >= 48) "$res$frameRate" else res
        }

    /** Full label for the player, e.g. "1080p · 50fps · HEVC". */
    val fullLabel: String
        get() = buildList {
            add(if (lines >= 2000 || maxOf(width, height) >= 3800) "4K ${lines}p" else "${lines}p")
            if (frameRate > 0) add("${frameRate}fps")
            if (codec.isNotBlank()) add(codec)
        }.joinToString(" · ")

    internal fun encode(): String = "$width|$height|$frameRate|$codec"

    companion object {
        internal fun decode(raw: String): MeasuredQuality? {
            val p = raw.split('|')
            if (p.size < 2) return null
            val w = p[0].toIntOrNull() ?: return null
            val h = p[1].toIntOrNull() ?: return null
            val q = MeasuredQuality(w, h, p.getOrNull(2)?.toIntOrNull() ?: 0, p.getOrNull(3).orEmpty())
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

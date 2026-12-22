package com.example.data.local

import android.content.Context
import com.example.data.cloud.MediaContentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The audio sync offset the viewer set for each live channel. Kept on this device only: the
 * offset depends on its TV or speakers. Films and episodes are not remembered.
 *
 * Everything runs one at a time on [io], in the order it was asked for, so a channel opened right
 * after a change reads the new value and the disk is never read on the main thread.
 */
object AudioDelayMemory {

    private const val PREFS = "audio_delay_memory"
    internal const val MAX_ENTRIES = 300

    internal data class Entry(val delayMs: Int, val savedAtMs: Long) {
        fun encode(): String = "$delayMs|$savedAtMs"

        companion object {
            fun decode(raw: String): Entry? {
                val p = raw.split('|')
                val delay = p[0].toIntOrNull()?.takeIf { it > 0 } ?: return null
                return Entry(delay, p.getOrNull(1)?.toLongOrNull() ?: 0L)
            }
        }
    }

    private val io = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + io)
    private var entries: Map<String, Entry>? = null

    /** The key of the live channel being watched (its archive counts as the same channel); null for films and episodes. */
    fun key(playlistId: String, contentType: MediaContentType, itemKey: String, isCatchup: Boolean): String? {
        if (contentType != MediaContentType.LIVE) return null
        val streamId = if (isCatchup && itemKey.startsWith("catchup_")) {
            itemKey.removePrefix("catchup_").substringBeforeLast('_')
        } else itemKey
        return "$playlistId|$streamId"
    }

    /** The offset saved for [key], 0 when there is none. */
    suspend fun delayMs(context: Context, key: String): Int =
        withContext(io) { load(context)[key]?.delayMs ?: 0 }

    /** Saves the offset for [key]; zero removes it. */
    fun record(context: Context, key: String, delayMs: Int) {
        val app = context.applicationContext
        scope.launch {
            val old = load(app)
            val new = updated(old, key, delayMs, System.currentTimeMillis())
            entries = new
            val editor = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            (old.keys - new.keys).forEach { editor.remove(it) }
            new[key]?.let { editor.putString(key, it.encode()) }
            editor.apply()
        }
    }

    /** Drops the offsets of a provider that was deleted. */
    suspend fun forgetPlaylist(context: Context, playlistId: String) = withContext(io) {
        val old = load(context)
        val gone = old.keys.filter { it.startsWith("$playlistId|") }
        if (gone.isEmpty()) return@withContext
        entries = old - gone.toSet()
        val editor = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        gone.forEach { editor.remove(it) }
        editor.apply()
    }

    /** [entries] with the change made; past [MAX_ENTRIES] the ones set longest ago go. */
    internal fun updated(entries: Map<String, Entry>, key: String, delayMs: Int, nowMs: Long): Map<String, Entry> {
        if (delayMs <= 0) return entries - key
        val all = entries + (key to Entry(delayMs, nowMs))
        if (all.size <= MAX_ENTRIES) return all
        val drop = (all - key).entries.sortedBy { it.value.savedAtMs }.take(all.size - MAX_ENTRIES).map { it.key }
        return all - drop.toSet()
    }

    private fun load(context: Context): Map<String, Entry> = entries
        ?: context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            .mapNotNull { (k, v) -> (v as? String)?.let(Entry::decode)?.let { k to it } }
            .toMap()
            .also { entries = it }
}

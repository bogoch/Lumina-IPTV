package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How far each channel's archive runs behind the pitch, as the viewer marked it. On this device only. */
object BroadcastDelayMemory {
    private const val PREFS = "broadcast_delay_memory"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(playlistId: String, streamId: String) = "$playlistId|$streamId"

    /** Null when it was never marked for this channel. */
    suspend fun delayMs(context: Context, playlistId: String, streamId: String): Long? = withContext(Dispatchers.IO) {
        val key = key(playlistId, streamId)
        prefs(context).takeIf { it.contains(key) }?.getLong(key, 0L)
    }

    suspend fun record(context: Context, playlistId: String, streamId: String, delayMs: Long) = withContext(Dispatchers.IO) {
        prefs(context).edit().putLong(key(playlistId, streamId), delayMs).apply()
    }

    /** Drops what was marked for a provider that was deleted. */
    suspend fun forgetPlaylist(context: Context, playlistId: String) = withContext(Dispatchers.IO) {
        val gone = prefs(context).all.keys.filter { it.startsWith("$playlistId|") }
        if (gone.isNotEmpty()) prefs(context).edit().apply { gone.forEach { remove(it) } }.apply()
    }
}

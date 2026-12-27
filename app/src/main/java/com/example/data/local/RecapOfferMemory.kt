package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The matches "מה פספסתי?" was already offered for, so a restart doesn't offer them again. Per device. */
object RecapOfferMemory {
    private const val PREFS = "recap_offer_memory"
    private const val KEEP_MS = 24 * 60 * 60_000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    suspend fun settled(context: Context): Set<String> = withContext(Dispatchers.IO) { prefs(context).all.keys.toSet() }

    suspend fun record(context: Context, eventId: String, nowMs: Long) = withContext(Dispatchers.IO) {
        val old = prefs(context).all.filterValues { it !is Long || nowMs - it > KEEP_MS }.keys
        prefs(context).edit().apply { old.forEach { remove(it) } }.putLong(eventId, nowMs).apply()
    }
}

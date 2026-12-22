package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Counts on this device how many times the "hold OK = previous channel" hint was shown. */
internal object HoldOkHint {
    private const val PREFS = "player_hints"
    private const val KEY = "hold_ok_shown"
    internal const val MAX_TIMES = 5

    /** On screen this long it counts as read; controls that only flash by don't use it up. */
    const val READ_MS = 2_000L

    suspend fun isNeeded(context: Context): Boolean =
        withContext(Dispatchers.IO) { prefs(context).getInt(KEY, 0) < MAX_TIMES }

    suspend fun recordShown(context: Context) = withContext(Dispatchers.IO) {
        val prefs = prefs(context)
        prefs.edit().putInt(KEY, prefs.getInt(KEY, 0) + 1).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

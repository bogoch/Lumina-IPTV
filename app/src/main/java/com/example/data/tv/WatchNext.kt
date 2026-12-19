package com.example.data.tv

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import com.example.data.iptv.MatchReminderReceiver
import android.content.pm.PackageManager
import android.net.Uri
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import com.example.MainActivity
import com.example.data.diagnostics.CrashLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One movie or episode for the TV launcher's "continue watching" (Watch Next) row. */
data class WatchNextItem(
    val itemKey: String,
    val isEpisode: Boolean,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
    val positionMs: Long,
    val durationMs: Long
)

/** Puts the app's unfinished movies and episodes in the Android TV home screen row. */
interface WatchNextPublisher {
    fun publish(item: WatchNextItem)
    fun remove(itemKey: String)

    object None : WatchNextPublisher {
        override fun publish(item: WatchNextItem) = Unit
        override fun remove(itemKey: String) = Unit
    }
}

/** A launcher card was pressed: the shell resumes that history item. */
object WatchNextEvents {
    const val ACTION_RESUME = "com.example.action.RESUME_WATCH_NEXT"
    const val EXTRA_ITEM_KEY = "watch_next_item_key"
    const val EXTRA_LAUNCH_TOKEN = "watch_next_launch_token"

    private val _resumeKey = MutableStateFlow<String?>(null)
    val resumeKey: StateFlow<String?> = _resumeKey.asStateFlow()

    fun post(itemKey: String) { _resumeKey.value = itemKey }
    fun consume() { _resumeKey.value = null }

    /**
     * The item key of a launcher card's intent, or null for any other intent. MainActivity is
     * exported, so the card carries the app's private launch token and nothing else is accepted.
     */
    fun itemKeyFrom(intent: Intent?, expectedToken: String): String? =
        intent?.takeIf { it.action == ACTION_RESUME && it.getStringExtra(EXTRA_LAUNCH_TOKEN) == expectedToken }
            ?.getStringExtra(EXTRA_ITEM_KEY)
            ?.takeIf { it.isNotBlank() && it.length <= 200 }
}

class AndroidWatchNextPublisher private constructor(private val context: Context) : WatchNextPublisher {
    companion object {
        private const val PREFS = "watch_next_ids"

        /** Only on Android TV (the row exists nowhere else). */
        fun createIfTv(context: Context): WatchNextPublisher {
            val app = context.applicationContext
            val isTv = app.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
            return if (isTv) AndroidWatchNextPublisher(app) else WatchNextPublisher.None
        }
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @SuppressLint("RestrictedApi")
    override fun publish(item: WatchNextItem) {
        runCatching {
            val intent = Intent(context, MainActivity::class.java)
                .setAction(WatchNextEvents.ACTION_RESUME)
                .putExtra(WatchNextEvents.EXTRA_ITEM_KEY, item.itemKey)
                .putExtra(WatchNextEvents.EXTRA_LAUNCH_TOKEN, MatchReminderReceiver.launchToken(context))
                // Reuse the open app instead of stacking a second copy of it.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val builder = WatchNextProgram.Builder()
                .setType(
                    if (item.isEpisode) TvContractCompat.WatchNextPrograms.TYPE_TV_EPISODE
                    else TvContractCompat.WatchNextPrograms.TYPE_MOVIE
                )
                .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
                .setLastEngagementTimeUtcMillis(System.currentTimeMillis())
                .setTitle(item.title)
                .setDescription(item.subtitle)
                .setLastPlaybackPositionMillis(item.positionMs.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
                .setDurationMillis(item.durationMs.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
                .setInternalProviderId(item.itemKey)
                .setIntentUri(Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME)))
            if (item.posterUrl.startsWith("http")) builder.setPosterArtUri(Uri.parse(item.posterUrl))
            val values = builder.build().toContentValues()
            val existing = prefs.getLong(item.itemKey, -1L)
            val updated = existing > 0L && context.contentResolver.update(
                TvContractCompat.buildWatchNextProgramUri(existing), values, null, null
            ) > 0
            if (!updated) {
                val uri = context.contentResolver.insert(TvContractCompat.WatchNextPrograms.CONTENT_URI, values)
                if (uri != null) prefs.edit().putLong(item.itemKey, ContentUris.parseId(uri)).apply()
            }
        }.onFailure { CrashLog.recordNonFatal(it, "WatchNext.publish") }
    }

    override fun remove(itemKey: String) {
        val id = prefs.getLong(itemKey, -1L)
        if (id <= 0L) return
        runCatching {
            context.contentResolver.delete(TvContractCompat.buildWatchNextProgramUri(id), null, null)
        }
        prefs.edit().remove(itemKey).apply()
    }
}

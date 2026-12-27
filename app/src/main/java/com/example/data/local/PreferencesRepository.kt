package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.football.FootballDirectory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.luminaDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumina_prefs")

enum class DisplayModePreference(val labelHe: String) {
    AUTO("אוטומטי (זיהוי מכשיר)"),
    TV("מצב טלוויזיה (Android TV)"),
    TOUCH("מצב טלפון / טאבלט");

    companion object {
        fun fromRaw(raw: String?): DisplayModePreference =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class AspectRatioMode(val labelHe: String) {
    FIT("התאמה"),
    FILL("מילוי מסך"),
    ZOOM("זום");

    fun next(): AspectRatioMode = when (this) {
        FIT -> FILL
        FILL -> ZOOM
        ZOOM -> FIT
    }

    companion object {
        fun fromRaw(raw: String?): AspectRatioMode =
            entries.firstOrNull { it.name == raw } ?: FIT
    }
}

enum class AutoSyncInterval(val labelHe: String, val intervalHours: Long) {
    MANUAL("ידני בלבד", 0L),
    DAILY("כל 24 שעות", 24L),
    EVERY_3_DAYS("כל 3 ימים", 72L),
    WEEKLY("פעם בשבוע", 168L);

    companion object {
        fun fromRaw(raw: String?): AutoSyncInterval =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class BufferProfile(
    val labelHe: String,
    val descriptionHe: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int
) {
    FAST_ZAP(
        labelHe = "זפזופ מהיר",
        descriptionHe = "מעבר ערוצים מיידי (לרשת יציבה)",
        minBufferMs = 4_000,
        maxBufferMs = 12_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_000
    ),
    BALANCED(
        labelHe = "מאוזן",
        descriptionHe = "איזון מומלץ בין מהירות ליציבות",
        minBufferMs = 12_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 2_000,
        bufferForPlaybackAfterRebufferMs = 4_000
    ),
    STABLE_SPORTS(
        labelHe = "יציב (ספורט)",
        descriptionHe = "באפר גדול נגד תקיעות במשחקים עמוסים",
        minBufferMs = 25_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 3_500,
        bufferForPlaybackAfterRebufferMs = 6_000
    );

    companion object {
        fun fromRaw(raw: String?): BufferProfile =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class SubtitleSizePref(val labelHe: String, val spSize: Float) {
    SMALL("קטן", 15f),
    MEDIUM("בינוני", 20f),
    LARGE("גדול (TV)", 26f);

    companion object {
        fun fromRaw(raw: String?): SubtitleSizePref =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class SubtitleColorPref(val labelHe: String, val argb: Int) {
    WHITE("לבן", 0xFFFFFFFF.toInt()),
    YELLOW("צהוב קולנועי", 0xFFFFE066.toInt());

    companion object {
        fun fromRaw(raw: String?): SubtitleColorPref =
            entries.firstOrNull { it.name == raw } ?: WHITE
    }
}

data class SubtitleStylePrefs(
    val size: SubtitleSizePref = SubtitleSizePref.MEDIUM,
    val color: SubtitleColorPref = SubtitleColorPref.WHITE,
    val darkBackground: Boolean = true
)

enum class PreferredLanguagePref(val labelHe: String, val isoCode: String?) {
    AUTO("אוטומטי", null),
    HEBREW("עברית", "he"),
    ENGLISH("אנגלית", "en");

    companion object {
        fun fromRaw(raw: String?): PreferredLanguagePref =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

data class ScheduledReminderRecord(
    val key: String,
    val streamId: String,
    val channelName: String,
    val programTitle: String,
    val startTimeMs: Long
) {
    val isFootballFixture: Boolean
        get() = streamId.startsWith("fix_")

    fun serialize(): String {
        fun esc(s: String): String = s.replace("|", "/").replace("\n", " ").trim()
        return listOf(
            esc(key),
            esc(streamId),
            esc(channelName),
            esc(programTitle),
            startTimeMs.toString()
        ).joinToString("|")
    }

    companion object {
        fun deserialize(raw: String): ScheduledReminderRecord? {
            val parts = raw.split("|")
            if (parts.size < 5) return null
            val startMs = parts[4].toLongOrNull() ?: return null
            return ScheduledReminderRecord(
                key = parts[0],
                streamId = parts[1],
                channelName = parts[2],
                programTitle = parts[3],
                startTimeMs = startMs
            )
        }
    }
}

class PreferencesRepository(private val context: Context) {
    private val keyDisplayMode = stringPreferencesKey("display_mode")
    private val keyAspectRatio = stringPreferencesKey("aspect_ratio")
    private val keyQuickZapFilter = stringPreferencesKey("quick_zap_filter")
    private val keyCleanChannelNames = booleanPreferencesKey("clean_channel_names")
    private val keyLiveGridMode = booleanPreferencesKey("live_grid_mode")
    private val keyAutoSyncInterval = stringPreferencesKey("auto_sync_interval")
    private val keyAutoSyncWifiOnly = booleanPreferencesKey("auto_sync_wifi_only")
    private val keyLastLocalSyncMs = longPreferencesKey("last_local_sync_ms")

    // New Player, Stability, Subtitles, EPG & Reminders Preferences
    private val keyBufferProfile = stringPreferencesKey("buffer_profile")
    private val keyMatchRefreshRate = booleanPreferencesKey("match_refresh_rate")
    private val keyAutoReconnect = booleanPreferencesKey("auto_reconnect")
    private val keyAutoPlayLastChannel = booleanPreferencesKey("auto_play_last_channel")
    private val keyLastWatchedChannelId = stringPreferencesKey("last_watched_channel_id")
    private val keySubtitleSize = stringPreferencesKey("subtitle_size")
    private val keySubtitleColor = stringPreferencesKey("subtitle_color")
    private val keySubtitleDarkBg = booleanPreferencesKey("subtitle_dark_bg")
    private val keyEpgTimeOffsetMin = intPreferencesKey("epg_time_offset_min")
    private val keyExtraEpgUrl = stringPreferencesKey("extra_epg_url")
    private val keyScheduledReminders = stringSetPreferencesKey("scheduled_reminders")

    // Football Matchday & Israeli Enrichment Preferences
    private val keyFollowedLeagues = stringSetPreferencesKey("football_followed_leagues")
    private val keyFollowedTeams = stringSetPreferencesKey("football_followed_teams")
    private val keyAntiSpoilerMode = booleanPreferencesKey("football_anti_spoiler")
    private val keyPreferIsraeliStreams = booleanPreferencesKey("football_prefer_israeli")
    private val keyHighlightlyApiKey = stringPreferencesKey("football_highlightly_key")
    private val keyHebrewChannelNames = booleanPreferencesKey("hebrew_channel_names")
    private val keyAutoIsraeliEpg = booleanPreferencesKey("auto_israeli_epg")
    private val keyLiveOnlyMode = booleanPreferencesKey("live_only_mode")
    private val keyLastEpgSources = stringPreferencesKey("last_epg_sources")
    private val keyEpgParserVersion = intPreferencesKey("epg_parser_version")
    private val keyFavoriteChannelOrder = stringPreferencesKey("favorite_channel_order")
    private val keyPreferredAudioLang = stringPreferencesKey("preferred_audio_lang")
    private val keyPreferredSubtitleLang = stringPreferencesKey("preferred_subtitle_lang")
    private val keyScheduledReminderEntries = stringSetPreferencesKey("scheduled_reminder_entries")

    val displayMode: Flow<DisplayModePreference> = context.luminaDataStore.data.map { prefs ->
        DisplayModePreference.fromRaw(prefs[keyDisplayMode])
    }

    val aspectRatio: Flow<AspectRatioMode> = context.luminaDataStore.data.map { prefs ->
        AspectRatioMode.fromRaw(prefs[keyAspectRatio])
    }

    /** The filter last picked in the player's channel drawer ("" = none yet). Per device, not synced. */
    val quickZapFilter: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[keyQuickZapFilter] ?: ""
    }

    val cleanChannelNames: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyCleanChannelNames] ?: true
    }

    val liveChannelGridMode: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyLiveGridMode] ?: false
    }

    val autoSyncInterval: Flow<AutoSyncInterval> = context.luminaDataStore.data.map { prefs ->
        AutoSyncInterval.fromRaw(prefs[keyAutoSyncInterval])
    }

    val autoSyncWifiOnly: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyAutoSyncWifiOnly] ?: true
    }

    val lastLocalSyncMs: Flow<Long> = context.luminaDataStore.data.map { prefs ->
        prefs[keyLastLocalSyncMs] ?: 0L
    }

    val bufferProfile: Flow<BufferProfile> = context.luminaDataStore.data.map { prefs ->
        BufferProfile.fromRaw(prefs[keyBufferProfile])
    }

    /** TV: match the screen's refresh rate to the stream. Off by default, per device. */
    val matchRefreshRate: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyMatchRefreshRate] ?: false
    }

    val autoReconnect: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyAutoReconnect] ?: true
    }

    val autoPlayLastChannel: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyAutoPlayLastChannel] ?: false
    }

    val lastWatchedChannelId: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[keyLastWatchedChannelId] ?: ""
    }

    val subtitleStyle: Flow<SubtitleStylePrefs> = context.luminaDataStore.data.map { prefs ->
        SubtitleStylePrefs(
            size = SubtitleSizePref.fromRaw(prefs[keySubtitleSize]),
            color = SubtitleColorPref.fromRaw(prefs[keySubtitleColor]),
            darkBackground = prefs[keySubtitleDarkBg] ?: true
        )
    }

    val epgTimeOffsetMinutes: Flow<Int> = context.luminaDataStore.data.map { prefs ->
        prefs[keyEpgTimeOffsetMin] ?: 0
    }

    val extraEpgUrl: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[keyExtraEpgUrl] ?: ""
    }

    val scheduledReminderKeys: Flow<Set<String>> = context.luminaDataStore.data.map { prefs ->
        prefs[keyScheduledReminders] ?: emptySet()
    }

    val followedLeagues: Flow<Set<String>> = context.luminaDataStore.data.map { prefs ->
        prefs[keyFollowedLeagues] ?: FootballDirectory.defaultFollowedLeagueSlugs
    }

    val followedTeams: Flow<Set<String>> = context.luminaDataStore.data.map { prefs ->
        prefs[keyFollowedTeams] ?: emptySet()
    }

    val antiSpoilerMode: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyAntiSpoilerMode] ?: false
    }

    val preferIsraeliStreams: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyPreferIsraeliStreams] ?: true
    }

    /** The viewer's own Highlightly key (free plan). Device copy; the account copy syncs it (never committed). */
    val highlightlyApiKey: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[keyHighlightlyApiKey] ?: ""
    }

    val hebrewChannelNames: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyHebrewChannelNames] ?: true
    }

    val autoIsraeliEpg: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyAutoIsraeliEpg] ?: true
    }

    /**
     * "Live TV only" for weak devices: movies and series are not fetched, stored or shown.
     * Kept per device on purpose (a weak TV stick wants it, the phone may not), so it is not synced.
     */
    val liveOnlyMode: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[keyLiveOnlyMode] ?: false
    }

    val lastEpgSources: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[keyLastEpgSources] ?: ""
    }

    val epgParserVersion: Flow<Int> = context.luminaDataStore.data.map { prefs ->
        prefs[keyEpgParserVersion] ?: 0
    }

    val favoriteChannelOrder: Flow<List<String>> = context.luminaDataStore.data.map { prefs ->
        val raw = prefs[keyFavoriteChannelOrder].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split(',').map { it.trim() }.filter { it.isNotBlank() }
    }

    val preferredAudioLanguage: Flow<PreferredLanguagePref> = context.luminaDataStore.data.map { prefs ->
        PreferredLanguagePref.fromRaw(prefs[keyPreferredAudioLang])
    }

    val preferredSubtitleLanguage: Flow<PreferredLanguagePref> = context.luminaDataStore.data.map { prefs ->
        PreferredLanguagePref.fromRaw(prefs[keyPreferredSubtitleLang])
    }

    val scheduledReminderRecords: Flow<List<ScheduledReminderRecord>> = context.luminaDataStore.data.map { prefs ->
        val rawEntries = prefs[keyScheduledReminderEntries].orEmpty()
        val cutoff = System.currentTimeMillis() - 2 * 3_600_000L
        rawEntries.mapNotNull { ScheduledReminderRecord.deserialize(it) }
            .filter { it.startTimeMs >= cutoff }
            .sortedBy { it.startTimeMs }
    }

    fun isOnWifiOrEthernet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNet = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNet) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    suspend fun setDisplayMode(mode: DisplayModePreference) {
        context.luminaDataStore.edit { it[keyDisplayMode] = mode.name }
    }

    suspend fun setAspectRatio(mode: AspectRatioMode) {
        context.luminaDataStore.edit { it[keyAspectRatio] = mode.name }
    }

    suspend fun setQuickZapFilter(filter: String) {
        context.luminaDataStore.edit { it[keyQuickZapFilter] = filter }
    }

    suspend fun setCleanChannelNames(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyCleanChannelNames] = enabled }
    }

    suspend fun setLiveChannelGridMode(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyLiveGridMode] = enabled }
    }

    suspend fun setAutoSyncInterval(interval: AutoSyncInterval) {
        context.luminaDataStore.edit { it[keyAutoSyncInterval] = interval.name }
    }

    suspend fun setAutoSyncWifiOnly(wifiOnly: Boolean) {
        context.luminaDataStore.edit { it[keyAutoSyncWifiOnly] = wifiOnly }
    }

    suspend fun setLastLocalSyncMs(timestampMs: Long) {
        context.luminaDataStore.edit { it[keyLastLocalSyncMs] = timestampMs }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.luminaDataStore.edit { it[keyBufferProfile] = profile.name }
    }

    suspend fun setMatchRefreshRate(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyMatchRefreshRate] = enabled }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyAutoReconnect] = enabled }
    }

    suspend fun setAutoPlayLastChannel(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyAutoPlayLastChannel] = enabled }
    }

    /** The provider of [lastWatchedChannelId]; blank when it was saved by an older version. */
    val lastWatchedPlaylistId: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[stringPreferencesKey("last_watched_playlist_id")] ?: ""
    }

    suspend fun setLastWatchedChannel(playlistId: String, streamId: String) {
        context.luminaDataStore.edit {
            it[keyLastWatchedChannelId] = streamId
            it[stringPreferencesKey("last_watched_playlist_id")] = playlistId
        }
    }

    /** Episodes known to have nothing after them (see ContinueWatching.episodeKey). Per device. */
    val lastEpisodes: Flow<Set<String>> = context.luminaDataStore.data.map { prefs ->
        prefs[stringSetPreferencesKey("last_episodes")] ?: emptySet()
    }

    suspend fun setLastEpisodes(keys: Set<String>) {
        context.luminaDataStore.edit { it[stringSetPreferencesKey("last_episodes")] = keys }
    }

    /** See [RecentSearches]. Per device, not synced. */
    val recentSearches: Flow<List<String>> = context.luminaDataStore.data.map { prefs ->
        RecentSearches.decode(prefs[stringPreferencesKey("recent_searches")])
    }

    suspend fun addRecentSearch(query: String) {
        val key = stringPreferencesKey("recent_searches")
        context.luminaDataStore.edit {
            it[key] = RecentSearches.encode(RecentSearches.add(RecentSearches.decode(it[key]), query))
        }
    }

    suspend fun clearRecentSearches() {
        context.luminaDataStore.edit { it.remove(stringPreferencesKey("recent_searches")) }
    }

    suspend fun setSubtitleSize(size: SubtitleSizePref) {
        context.luminaDataStore.edit { it[keySubtitleSize] = size.name }
    }

    suspend fun setSubtitleColor(color: SubtitleColorPref) {
        context.luminaDataStore.edit { it[keySubtitleColor] = color.name }
    }

    suspend fun setSubtitleDarkBackground(enabled: Boolean) {
        context.luminaDataStore.edit { it[keySubtitleDarkBg] = enabled }
    }

    suspend fun setEpgTimeOffsetMinutes(offsetMin: Int) {
        context.luminaDataStore.edit { it[keyEpgTimeOffsetMin] = offsetMin.coerceIn(-1440, 1440) }
    }

    /**
     * The guide-time offset the provider guide stored for [playlistId] was downloaded with. 0 for
     * guides from versions that shifted on screen instead (stored unshifted).
     */
    fun epgAppliedOffset(playlistId: String): Flow<Int> = context.luminaDataStore.data.map { prefs ->
        prefs[intPreferencesKey("epg_applied_offset_$playlistId")] ?: 0
    }

    suspend fun setEpgAppliedOffset(playlistId: String, offsetMin: Int) {
        context.luminaDataStore.edit { it[intPreferencesKey("epg_applied_offset_$playlistId")] = offsetMin }
    }

    /** Spoiler mode is on only for a "from kickoff" replay (turned off again afterwards). */
    suspend fun isAntiSpoilerTemporary(): Boolean =
        context.luminaDataStore.data.first()[booleanPreferencesKey("anti_spoiler_temporary")] == true

    suspend fun setAntiSpoilerTemporary(value: Boolean) {
        context.luminaDataStore.edit { it[booleanPreferencesKey("anti_spoiler_temporary")] = value }
    }

    /** Reminders this device set because another device shared them (cancelled with them). */
    /** Per account: after switching accounts, the other account's reminders are not "missing" here. */
    private fun syncedRemindersKey(userId: String) = stringSetPreferencesKey("synced_reminder_keys_$userId")

    suspend fun syncedReminderKeys(userId: String): Set<String> =
        context.luminaDataStore.data.first()[syncedRemindersKey(userId)] ?: emptySet()

    suspend fun addSyncedReminderKey(userId: String, key: String) {
        context.luminaDataStore.edit { prefs ->
            val k = syncedRemindersKey(userId)
            prefs[k] = (prefs[k] ?: emptySet()) + key
        }
    }

    suspend fun removeSyncedReminderKey(userId: String, key: String) {
        context.luminaDataStore.edit { prefs ->
            val k = syncedRemindersKey(userId)
            prefs[k] = (prefs[k] ?: emptySet()) - key
        }
    }

    /**
     * Older versions kept one list for all accounts, with keys whose upload may have failed. Only
     * those really in this account's cloud ([cloudKeys]) are taken over.
     */
    suspend fun adoptOldSyncedReminderKeys(userId: String, cloudKeys: Set<String>) {
        val oldKey = stringSetPreferencesKey("synced_reminder_keys")
        if (context.luminaDataStore.data.first()[oldKey] == null) return
        context.luminaDataStore.edit { prefs ->
            val k = syncedRemindersKey(userId)
            prefs[k] = (prefs[k] ?: emptySet()) + prefs[oldKey].orEmpty().intersect(cloudKeys)
            prefs.remove(oldKey)
        }
    }

    /** Morning "tonight on TV" notification on the phone (off by default). */
    val morningSummaryEnabled: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[booleanPreferencesKey("morning_summary")] ?: false
    }

    suspend fun setMorningSummaryEnabled(enabled: Boolean) {
        context.luminaDataStore.edit { it[booleanPreferencesKey("morning_summary")] = enabled }
    }

    /** The day (days since 1970) the last morning summary was shown, so a day never gets two. */
    suspend fun morningSummarySentDay(): Long? =
        context.luminaDataStore.data.first()[longPreferencesKey("morning_summary_sent_day")]

    suspend fun setMorningSummarySentDay(epochDay: Long) {
        context.luminaDataStore.edit { it[longPreferencesKey("morning_summary_sent_day")] = epochDay }
    }

    /** The channels the morning summary looks at (favourites, then recent), saved by the app. */
    suspend fun tonightChannels(): Pair<String, List<com.example.data.sync.MorningSummary.Channel>>? {
        val prefs = context.luminaDataStore.data.first()
        val playlistId = prefs[stringPreferencesKey("tonight_playlist")] ?: return null
        val raw = prefs[stringSetPreferencesKey("tonight_channels")] ?: return null
        return playlistId to com.example.data.sync.MorningSummary.decodeChannels(raw)
    }

    suspend fun setTonightChannels(playlistId: String, channels: List<com.example.data.sync.MorningSummary.Channel>) {
        context.luminaDataStore.edit {
            it[stringPreferencesKey("tonight_playlist")] = playlistId
            it[stringSetPreferencesKey("tonight_channels")] = com.example.data.sync.MorningSummary.encodeChannels(channels)
        }
    }

    /** Auto reminders for the followed teams' matches (on by default). */
    val autoRemindFollowedTeams: Flow<Boolean> = context.luminaDataStore.data.map { prefs ->
        prefs[booleanPreferencesKey("auto_remind_followed_teams")] ?: true
    }

    suspend fun setAutoRemindFollowedTeams(enabled: Boolean) {
        context.luminaDataStore.edit { it[booleanPreferencesKey("auto_remind_followed_teams")] = enabled }
    }

    /** Guide keywords ("ביתר, דרבי"): a programme whose title has one gets a reminder. */
    val epgKeywords: Flow<String> = context.luminaDataStore.data.map { prefs ->
        prefs[stringPreferencesKey("epg_keywords")] ?: ""
    }

    suspend fun setEpgKeywords(raw: String) {
        context.luminaDataStore.edit { it[stringPreferencesKey("epg_keywords")] = raw.trim() }
    }

    /**
     * Reminder keys the app already set by itself. Never set again, so a reminder the viewer
     * cancelled stays cancelled. Old entries (by start time in the key) are dropped.
     */
    suspend fun autoReminderSeen(): Set<String> =
        context.luminaDataStore.data.first()[stringSetPreferencesKey("auto_reminder_seen")] ?: emptySet()

    suspend fun addAutoReminderSeen(keys: Collection<String>, nowMs: Long) {
        context.luminaDataStore.edit { prefs ->
            val k = stringSetPreferencesKey("auto_reminder_seen")
            val kept = (prefs[k] ?: emptySet()).filter { key ->
                val start = key.substringAfterLast("::").toLongOrNull() ?: 0L
                start > nowMs - 2 * 24 * 3_600_000L
            }
            prefs[k] = (kept + keys).toSet()
        }
    }

    /**
     * Channels hidden in a provider's lists. On this device only: the synced category fields have no
     * room for it, and older app versions would show such entries as category names.
     */
    fun hiddenChannels(playlistId: String): Flow<List<HiddenChannel>> = context.luminaDataStore.data
        .map { it[hiddenChannelsKey(playlistId)] ?: emptySet() }
        .distinctUntilChanged()
        .map { raw -> raw.mapNotNull(HiddenChannel::decode).sortedBy { it.name.lowercase() } }

    private fun hiddenChannelsKey(playlistId: String) = stringSetPreferencesKey("hidden_channels_$playlistId")

    suspend fun hideChannel(playlistId: String, channel: HiddenChannel) {
        context.luminaDataStore.edit { prefs ->
            val k = hiddenChannelsKey(playlistId)
            val others = (prefs[k] ?: emptySet()).filterNot { HiddenChannel.decode(it)?.streamId == channel.streamId }
            prefs[k] = (others + channel.encode()).toSet()
        }
    }

    /** Shows [streamId] again, or every hidden channel of the provider when it is null. */
    suspend fun unhideChannel(playlistId: String, streamId: String?) {
        context.luminaDataStore.edit { prefs ->
            val k = hiddenChannelsKey(playlistId)
            val left = if (streamId == null) emptyList()
            else (prefs[k] ?: emptySet()).filterNot { HiddenChannel.decode(it)?.streamId == streamId }
            if (left.isEmpty()) prefs.remove(k) else prefs[k] = left.toSet()
        }
    }

    /**
     * Providers deleted on this device. A reminder of theirs that is still in the account must not
     * be set here again. Ids are never reused.
     */
    suspend fun deletedProviders(): Set<String> =
        context.luminaDataStore.data.first()[keyDeletedProviders] ?: emptySet()

    /** Deleted providers whose clean-up was cut short (the app was closed). */
    suspend fun unfinishedProviderCleanups(): Set<String> =
        context.luminaDataStore.data.first()[keyUnfinishedCleanups] ?: emptySet()

    suspend fun markProviderDeleted(playlistId: String) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyDeletedProviders] = (prefs[keyDeletedProviders] ?: emptySet()) + playlistId
            prefs[keyUnfinishedCleanups] = (prefs[keyUnfinishedCleanups] ?: emptySet()) + playlistId
        }
    }

    /** The provider is still there after all (the account refused to delete it). */
    suspend fun unmarkProviderDeleted(playlistId: String) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyDeletedProviders] = (prefs[keyDeletedProviders] ?: emptySet()) - playlistId
            prefs[keyUnfinishedCleanups] = (prefs[keyUnfinishedCleanups] ?: emptySet()) - playlistId
        }
    }

    private val keyDeletedProviders = stringSetPreferencesKey("deleted_providers")
    private val keyUnfinishedCleanups = stringSetPreferencesKey("unfinished_provider_cleanups")

    /** How far [streamId]'s archive runs behind the pitch; null when it was never marked. */
    suspend fun broadcastDelayMs(playlistId: String, streamId: String): Long? =
        BroadcastDelayMemory.delayMs(context, playlistId, streamId)

    suspend fun recordBroadcastDelay(playlistId: String, streamId: String, delayMs: Long) =
        BroadcastDelayMemory.record(context, playlistId, streamId, delayMs)

    suspend fun settledRecapOffers(): Set<String> = RecapOfferMemory.settled(context)

    suspend fun recordRecapOffer(eventId: String) = RecapOfferMemory.record(context, eventId, System.currentTimeMillis())

    /** Forgets what this device kept about a deleted provider; the last step of its clean-up. */
    suspend fun clearProvider(playlistId: String) {
        AudioDelayMemory.forgetPlaylist(context, playlistId)
        BroadcastDelayMemory.forgetPlaylist(context, playlistId)
        context.luminaDataStore.edit { prefs ->
            prefs.remove(intPreferencesKey("epg_applied_offset_$playlistId"))
            prefs.remove(stringPreferencesKey("server_tz_$playlistId"))
            prefs.remove(hiddenChannelsKey(playlistId))
            prefs.remove(leagueChannelsKey(playlistId))
            prefs.remove(matchBroadcastsKey(playlistId))
            if (prefs[stringPreferencesKey("last_watched_playlist_id")] == playlistId) {
                prefs.remove(stringPreferencesKey("last_watched_playlist_id"))
                prefs.remove(keyLastWatchedChannelId)
            }
            if (prefs[stringPreferencesKey("tonight_playlist")] == playlistId) {
                prefs.remove(stringPreferencesKey("tonight_playlist"))
                prefs.remove(stringSetPreferencesKey("tonight_channels"))
            }
            prefs[keyUnfinishedCleanups] = (prefs[keyUnfinishedCleanups] ?: emptySet()) - playlistId
        }
    }

    /** League slug to the channels picked by hand for its matches, see [LeagueChannelMemory]. */
    fun leagueChannels(playlistId: String): Flow<Map<String, List<String>>> = context.luminaDataStore.data
        .map { it[leagueChannelsKey(playlistId)].orEmpty() }
        .distinctUntilChanged()
        .map(LeagueChannelMemory::decode)

    private fun leagueChannelsKey(playlistId: String) = stringPreferencesKey("league_channels_$playlistId")

    suspend fun rememberLeagueChannel(playlistId: String, league: String, streamId: String) {
        context.luminaDataStore.edit { prefs ->
            val k = leagueChannelsKey(playlistId)
            val memory = LeagueChannelMemory.decode(prefs[k].orEmpty())
            prefs[k] = LeagueChannelMemory.encode(LeagueChannelMemory.remember(memory, league, streamId))
        }
    }

    /** Match id to the channel its guide showed, see [MatchBroadcastMemory]. */
    fun matchBroadcasts(playlistId: String): Flow<Map<String, String>> = context.luminaDataStore.data
        .map { it[matchBroadcastsKey(playlistId)].orEmpty() }
        .distinctUntilChanged()
        .map(MatchBroadcastMemory::decode)

    private fun matchBroadcastsKey(playlistId: String) = stringPreferencesKey("match_broadcasts_$playlistId")

    suspend fun rememberMatchBroadcasts(playlistId: String, shown: Map<String, String>) {
        context.luminaDataStore.edit { prefs ->
            val k = matchBroadcastsKey(playlistId)
            val memory = MatchBroadcastMemory.decode(prefs[k].orEmpty())
            val updated = MatchBroadcastMemory.remember(memory, shown)
            if (updated !== memory) prefs[k] = MatchBroadcastMemory.encode(updated)
        }
    }

    /** One-time markers (data migrations and the like). */
    suspend fun isOneTimeDone(name: String): Boolean =
        context.luminaDataStore.data.first()[booleanPreferencesKey("once_$name")] == true

    suspend fun markOneTimeDone(name: String) {
        context.luminaDataStore.edit { it[booleanPreferencesKey("once_$name")] = true }
    }

    /** The provider server's time zone (Xtream server_info.timezone), for archive links. */
    suspend fun serverTimezone(playlistId: String): String =
        context.luminaDataStore.data.first()[stringPreferencesKey("server_tz_$playlistId")] ?: ""

    suspend fun setServerTimezone(playlistId: String, timezone: String) {
        context.luminaDataStore.edit { it[stringPreferencesKey("server_tz_$playlistId")] = timezone.trim() }
    }

    suspend fun setExtraEpgUrl(url: String) {
        context.luminaDataStore.edit { it[keyExtraEpgUrl] = url.trim() }
    }

    suspend fun addScheduledReminderKey(key: String) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyScheduledReminders] = (prefs[keyScheduledReminders] ?: emptySet()) + key
        }
    }

    suspend fun addScheduledReminder(record: ScheduledReminderRecord) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyScheduledReminders] = (prefs[keyScheduledReminders] ?: emptySet()) + record.key
            val existing = (prefs[keyScheduledReminderEntries] ?: emptySet())
                .filterNot { it.startsWith("${record.key}|") }
                .toSet()
            prefs[keyScheduledReminderEntries] = existing + record.serialize()
        }
    }

    suspend fun removeScheduledReminderKey(key: String) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyScheduledReminders] = (prefs[keyScheduledReminders] ?: emptySet()) - key
            prefs[keyScheduledReminderEntries] = (prefs[keyScheduledReminderEntries] ?: emptySet())
                .filterNot { it.startsWith("$key|") }
                .toSet()
        }
    }

    suspend fun toggleFollowedLeague(slug: String) {
        context.luminaDataStore.edit { prefs ->
            val current = prefs[keyFollowedLeagues] ?: FootballDirectory.defaultFollowedLeagueSlugs
            val updated = if (slug in current) {
                (current - slug).ifEmpty { current }
            } else {
                current + slug
            }
            prefs[keyFollowedLeagues] = updated
        }
    }

    suspend fun toggleFollowedTeam(teamKey: String) {
        val norm = teamKey.trim().lowercase()
        if (norm.isBlank()) return
        context.luminaDataStore.edit { prefs ->
            val current = prefs[keyFollowedTeams] ?: emptySet()
            prefs[keyFollowedTeams] = if (norm in current) current - norm else current + norm
        }
    }

    suspend fun setAntiSpoilerMode(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyAntiSpoilerMode] = enabled }
    }

    suspend fun setPreferIsraeliStreams(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyPreferIsraeliStreams] = enabled }
    }

    suspend fun setHighlightlyApiKey(key: String) {
        context.luminaDataStore.edit { prefs ->
            val clean = key.trim()
            if (clean.isEmpty()) prefs.remove(keyHighlightlyApiKey) else prefs[keyHighlightlyApiKey] = clean
        }
    }

    suspend fun setHebrewChannelNames(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyHebrewChannelNames] = enabled }
    }

    suspend fun setAutoIsraeliEpg(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyAutoIsraeliEpg] = enabled }
    }

    suspend fun setLiveOnlyMode(enabled: Boolean) {
        context.luminaDataStore.edit { it[keyLiveOnlyMode] = enabled }
    }

    suspend fun setLastEpgSources(summary: String) {
        context.luminaDataStore.edit { it[keyLastEpgSources] = summary.trim() }
    }

    suspend fun setEpgParserVersion(version: Int) {
        context.luminaDataStore.edit { it[keyEpgParserVersion] = version }
    }

    suspend fun setFavoriteChannelOrder(order: List<String>) {
        context.luminaDataStore.edit { prefs ->
            prefs[keyFavoriteChannelOrder] = order.distinct().joinToString(",")
        }
    }

    suspend fun setPreferredAudioLanguage(lang: PreferredLanguagePref) {
        context.luminaDataStore.edit { it[keyPreferredAudioLang] = lang.name }
    }

    suspend fun setPreferredSubtitleLanguage(lang: PreferredLanguagePref) {
        context.luminaDataStore.edit { it[keyPreferredSubtitleLang] = lang.name }
    }
}

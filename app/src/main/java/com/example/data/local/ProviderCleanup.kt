package com.example.data.local

import com.example.data.cloud.FavoriteItem
import com.example.data.cloud.MediaContentType
import com.example.data.cloud.RemoteCommands
import com.example.data.cloud.WatchProgress
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.MatchReminderManager
import com.example.data.sync.CatalogSync
import com.example.data.tv.WatchNextPublisher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Removes what a deleted provider left on this device: catalog and guide (their links hold its
 * password), its settings, reminders and launcher cards. It has no access to the cloud on purpose:
 * favourites and history in the account are not deleted, here or on other devices.
 */
class ProviderCleanup(
    private val catalog: IptvCatalogRepository,
    private val prefs: PreferencesRepository,
    private val cancelAlarm: (key: String) -> Unit,
    private val watchNext: WatchNextPublisher
) {
    /** Returns how many reminders were cancelled. Safe to run again after it was cut short. */
    suspend fun run(playlistId: String, userId: String, cloud: List<FavoriteItem>, history: List<WatchProgress>): Int {
        if (playlistId.isBlank()) return 0
        // First, so a reminder still in the account is not set here again, and a run cut short is finished later.
        prefs.markProviderDeleted(playlistId)
        withContext(Dispatchers.IO) { launcherKeysOf(playlistId, history).forEach(watchNext::remove) }
        // Waits for a running sync: it would write the catalog back.
        return CatalogSync.runAfterSync {
            val records = prefs.scheduledReminderRecords.first()
            val owners = catalog.channelOwners(records.map { it.streamId }.distinct())
            val cancelled = remindersOf(playlistId, records, cloud, owners)
            for (record in cancelled) {
                cancelAlarm(record.key)
                prefs.removeScheduledReminderKey(record.key)
                prefs.removeSyncedReminderKey(userId, record.key)
            }
            catalog.deleteLocalCache(playlistId)
            StreamQualityMemory.forgetPlaylist(playlistId)
            prefs.clearProvider(playlistId)
            cancelled.size
        }
    }

    companion object {
        /**
         * The reminders that surely belong to [playlistId]. A record does not name its provider: the
         * account's entry does, and otherwise the one provider that has the channel. In doubt it stays.
         */
        internal fun remindersOf(
            playlistId: String,
            records: List<ScheduledReminderRecord>,
            cloud: List<FavoriteItem>,
            owners: Map<String, Set<String>>
        ): List<ScheduledReminderRecord> {
            val cloudOwners = HashMap<String, MutableSet<String>>()
            for (e in cloud) {
                val (id, start) = RemoteCommands.parseReminderKey(e.itemKey) ?: continue
                cloudOwners.getOrPut(MatchReminderManager.reminderKey(id, start)) { HashSet() } += e.playlistId
            }
            return records.filter { r ->
                // Football matches are looked up in whichever provider is active.
                !r.isFootballFixture && (cloudOwners[r.key] ?: owners[r.streamId]) == setOf(playlistId)
            }
        }

        /** Launcher cards are known by item id only: one that another provider also has stays. */
        internal fun launcherKeysOf(playlistId: String, history: List<WatchProgress>): Set<String> {
            val (own, others) = history
                .filter { it.contentType == MediaContentType.MOVIE.name || it.contentType == MediaContentType.EPISODE.name }
                .partition { it.playlistId == playlistId }
            return own.mapTo(HashSet()) { it.itemKey } - others.mapTo(HashSet()) { it.itemKey }
        }

        /**
         * Whether a shared reminder must not be set here: its provider was deleted on this device.
         * One that is in the account's list again (the deletion was refused) counts as usual.
         */
        internal fun isOfDeletedProvider(entry: FavoriteItem, deleted: Set<String>, present: Set<String>): Boolean {
            val streamId = RemoteCommands.parseReminderKey(entry.itemKey)?.first ?: return false
            return !streamId.startsWith("fix_") && entry.playlistId in deleted && entry.playlistId !in present
        }
    }
}

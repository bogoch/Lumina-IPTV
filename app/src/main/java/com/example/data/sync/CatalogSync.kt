package com.example.data.sync

import android.net.Uri
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.PlaylistProfile
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.XtreamAccountInfo
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One full catalog + EPG sync of a provider, shared by the "sync now" button and the
 * background worker. A process-wide lock makes sure the two never run at the same time
 * (two parallel syncs would double the memory use and fight over the same tables).
 */
object CatalogSync {

    private val lock = Mutex()

    @Volatile
    private var runningProfileId: String? = null

    val isRunning: Boolean get() = lock.isLocked

    /** True while a full sync of [profileId] is in progress. */
    fun isSyncing(profileId: String): Boolean = lock.isLocked && runningProfileId == profileId

    sealed interface Outcome {
        data class Success(val accountInfo: XtreamAccountInfo?) : Outcome
        data class Failure(val error: Throwable) : Outcome
        /** Another sync was already running; nothing was done. */
        data object AlreadyRunning : Outcome
    }

    suspend fun run(
        profile: PlaylistProfile,
        userId: String,
        catalogRepo: IptvCatalogRepository,
        prefsRepo: PreferencesRepository,
        cloudRepo: CloudSyncRepository,
        localFileUri: Uri? = null,
        /** Wait for a running sync of another provider instead of giving up (e.g. a newly added one). */
        waitIfBusy: Boolean = false,
        onProgress: (SyncProgress) -> Unit = {}
    ): Outcome {
        if (!lock.tryLock()) {
            if (!waitIfBusy || isSyncing(profile.id)) return Outcome.AlreadyRunning
            lock.lock()
        }
        runningProfileId = profile.id
        try {
            // Parsing, matching and trimming tens of thousands of channels and programmes is heavy
            // CPU work: keep it off the main thread when the sync is started from the screen.
            val offsetUsed = prefsRepo.epgTimeOffsetMinutes.first()
            val result = withContext(Dispatchers.Default) {
                catalogRepo.syncPlaylist(
                    profile = profile,
                    localFileUri = localFileUri,
                    extraEpgUrl = prefsRepo.extraEpgUrl.first(),
                    includeIsraeliEpg = prefsRepo.autoIsraeliEpg.first(),
                    liveOnly = prefsRepo.liveOnlyMode.first(),
                    providerEpgOffsetMinutes = offsetUsed,
                    storedEpgOffsetMinutes = prefsRepo.epgAppliedOffset(profile.id).first(),
                    onProgress = onProgress
                )
            }
            return if (result.isSuccess) {
                prefsRepo.setLastLocalSyncMs(System.currentTimeMillis())
                if (catalogRepo.providerGuideStored(profile.id)) prefsRepo.setEpgAppliedOffset(profile.id, offsetUsed)
                cloudRepo.markPlaylistSynced(userId, profile.id)
                result.getOrNull()?.serverTimezone?.takeIf { it.isNotBlank() }?.let {
                    prefsRepo.setServerTimezone(profile.id, it)
                }
                Outcome.Success(result.getOrNull())
            } else {
                Outcome.Failure(result.exceptionOrNull() ?: IllegalStateException("סנכרון הספק נכשל."))
            }
        } finally {
            runningProfileId = null
            lock.unlock()
        }
    }

    /**
     * Runs [block] (for example an EPG-only refresh) under the same lock, or returns null
     * without running it when a sync is already in progress.
     */
    suspend fun <T> tryExclusive(block: suspend () -> T): T? {
        if (!lock.tryLock()) return null
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }

    /**
     * Runs [block] under the same lock, waiting for a running sync to finish first. Used to clear
     * movies and series for "live TV only" so a sync that read the old setting cannot write them back.
     */
    suspend fun <T> runAfterSync(block: suspend () -> T): T = lock.withLock { block() }

    /** Same rule the app uses on screen: the playlist marked active, else the newest one. */
    fun pickActive(playlists: List<PlaylistProfile>): PlaylistProfile? =
        playlists.firstOrNull { it.active } ?: playlists.firstOrNull()
}

package com.example.data.sync

import android.net.Uri
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.PlaylistProfile
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.XtreamAccountInfo
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex

/**
 * One full catalog + EPG sync of a provider, shared by the "sync now" button and the
 * background worker. A process-wide lock makes sure the two never run at the same time
 * (two parallel syncs would double the memory use and fight over the same tables).
 */
object CatalogSync {

    private val lock = Mutex()

    val isRunning: Boolean get() = lock.isLocked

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
        onProgress: (SyncProgress) -> Unit = {}
    ): Outcome {
        if (!lock.tryLock()) return Outcome.AlreadyRunning
        try {
            val result = catalogRepo.syncPlaylist(
                profile = profile,
                localFileUri = localFileUri,
                extraEpgUrl = prefsRepo.extraEpgUrl.first(),
                includeIsraeliEpg = prefsRepo.autoIsraeliEpg.first(),
                onProgress = onProgress
            )
            return if (result.isSuccess) {
                prefsRepo.setLastLocalSyncMs(System.currentTimeMillis())
                cloudRepo.markPlaylistSynced(userId, profile.id)
                Outcome.Success(result.getOrNull())
            } else {
                Outcome.Failure(result.exceptionOrNull() ?: IllegalStateException("סנכרון הספק נכשל."))
            }
        } finally {
            lock.unlock()
        }
    }

    /** Same rule the app uses on screen: the playlist marked active, else the newest one. */
    fun pickActive(playlists: List<PlaylistProfile>): PlaylistProfile? =
        playlists.firstOrNull { it.active } ?: playlists.firstOrNull()
}

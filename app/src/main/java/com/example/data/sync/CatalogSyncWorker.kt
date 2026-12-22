package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.PlaylistType
import com.example.data.diagnostics.CrashLog
import com.example.data.iptv.IptvCatalogRepository
import com.example.data.iptv.MemoryBudget
import com.example.data.local.AutoSyncInterval
import com.example.data.local.LuminaDatabase
import com.example.data.local.PreferencesRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Background refresh of the active provider's catalog and EPG, scheduled by
 * [BackgroundSyncScheduler] according to the "background sync" setting.
 */
class CatalogSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val appCtx = applicationContext
        val prefsRepo = PreferencesRepository(appCtx)
        if (prefsRepo.autoSyncInterval.first() == AutoSyncInterval.MANUAL) return Result.success()

        // On a weak box a full sync next to a playing stream can run the app out of memory: while a
        // player is open, try again later in a separate job (never forced). Only playback counts,
        // so a box that just sits on the home screen all day still syncs.
        val budget = MemoryBudget.forDevice(appCtx)
        if (budget == MemoryBudget.LOW && isPlaying()) {
            BackgroundSyncScheduler.postpone(appCtx, prefsRepo.autoSyncWifiOnly.first())
            return Result.success()
        }

        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val cloudRepo = CloudSyncRepository(appCtx)
        val playlists = try {
            cloudRepo.fetchPlaylistsOnce(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not load playlists for background sync", e)
            return retryOrFail()
        }
        val profile = CatalogSync.pickActive(playlists) ?: return Result.success()
        // A local M3U file can only be re-read with the picker's permission; refresh it by hand.
        if (profile.playlistType == PlaylistType.M3U_LOCAL) return Result.success()

        val catalogRepo = IptvCatalogRepository(appCtx, LuminaDatabase.getInstance(appCtx).iptvDao(), memoryBudget = budget)
        return when (
            val outcome = CatalogSync.run(
                profile = profile,
                userId = userId,
                catalogRepo = catalogRepo,
                prefsRepo = prefsRepo,
                cloudRepo = cloudRepo
            )
        ) {
            is CatalogSync.Outcome.Success, CatalogSync.Outcome.AlreadyRunning -> Result.success()
            is CatalogSync.Outcome.Failure -> {
                Log.w(TAG, "Background sync failed", CrashLog.redacted(outcome.error))
                retryOrFail()
            }
        }
    }

    /** A player screen is open in this process (WorkManager runs in the app's own process). */
    private fun isPlaying(): Boolean = com.example.ui.player.PlayerPresence.isOpen

    private fun retryOrFail(): Result =
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()

    companion object {
        private const val TAG = "LuminaBgSync"
        private const val MAX_RETRIES = 2
    }
}

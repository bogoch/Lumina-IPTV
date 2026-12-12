package com.example.data.sync

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.PlaylistType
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

        // On a weak box a full sync next to a playing stream can run the app out of memory, so wait
        // (with growing back-off) while the app is on screen or playing, but not forever.
        val budget = MemoryBudget.forDevice(appCtx)
        if (budget == MemoryBudget.LOW && isAppInUse() && runAttemptCount < MAX_POSTPONES) {
            return Result.retry()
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
                Log.w(TAG, "Background sync failed", outcome.error)
                retryOrFail()
            }
        }
    }

    /** Visible on screen, or playing in the background (foreground media service). */
    private fun isAppInUse(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    private fun retryOrFail(): Result =
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()

    companion object {
        private const val TAG = "LuminaBgSync"
        private const val MAX_RETRIES = 2
        private const val MAX_POSTPONES = 6
    }
}

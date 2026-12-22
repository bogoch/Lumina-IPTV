package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private companion object {
        const val WRITE_WAIT_MS = 10_000L
    }

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("יש להתחבר עם חשבון Google לפני גישה לענן.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("המשתמש המחובר השתנה.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    /** One-shot read of the user's playlists (used by background sync; falls back to Firestore's cache). */
    suspend fun fetchPlaylistsOnce(userId: String): List<PlaylistProfile> {
        if (userId.isBlank()) return emptyList()
        return userDoc(userId).collection("playlists").get().await()
            .toObjects(PlaylistProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    }

    fun observePlaylists(userId: String): Flow<List<PlaylistProfile>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/playlists"
        emitAll(
            userDoc(userId).collection("playlists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PlaylistProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFavorites(userId: String): Flow<FavoritesSnapshot> = flow {
        if (userId.isBlank()) {
            emit(FavoritesSnapshot())
            return@flow
        }
        val path = "users/$userId/favorites"
        emitAll(
            userDoc(userId).collection("favorites")
                // Metadata too: otherwise "the server confirmed the cached list" is never reported.
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    FavoritesSnapshot(
                        items = snapshot.toObjects(
                            FavoriteItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                        confirmed = !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchProgress>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/watchHistory"
        emitAll(
            userDoc(userId).collection("watchHistory")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * The account Highlightly key, read from the owner's playlist documents. Emits null only when
     * the server confirms playlists exist and none carries a key entry. Answers that come only from
     * the local cache without an entry are skipped, so a device with a stale cache never overwrites
     * a key another device saved. Errors end the flow quietly: the device key keeps working.
     */
    fun observeHighlightlyKey(userId: String): Flow<CloudAppSettings?> = flow {
        if (userId.isBlank()) return@flow
        emitAll(
            userDoc(userId).collection("playlists").snapshots()
                .map { snap ->
                    val playlists = snap.toObjects(
                        PlaylistProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    Triple(playlists, accountHighlightlyKey(playlists), snap.metadata.isFromCache)
                }
                .filter { (playlists, remote, fromCache) -> remote != null || (playlists.isNotEmpty() && !fromCache) }
                .map { (_, remote, _) -> remote }
                .catch { error ->
                    if (error is CancellationException &&
                        generateSequence(error.cause) { it.cause }.none { it is FirebaseFirestoreException }
                    ) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, "users/$userId/playlists")
                    }
                }
        )
    }

    /**
     * Saves the Highlightly key into every playlist of the owner. An empty key is saved too, so a
     * deletion syncs. Only pinnedCategories and updatedAt change, which the rules already allow.
     */
    suspend fun saveHighlightlyKey(userId: String, key: String): Result<Unit> {
        val path = "users/$userId/playlists"
        return try {
            val uid = requireUserId(userId)
            val col = userDoc(uid).collection("playlists")
            col.get().await().documents.forEach { doc ->
                val pinned = (doc.get("pinnedCategories") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val updated = PlaylistProfile.withHighlightlyKey(pinned, key)
                if (updated != pinned) {
                    col.document(doc.id).update(
                        mapOf(
                            "pinnedCategories" to updated,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Saves measured stream qualities into one playlist document, as tagged entries of
     * hiddenCategories. Reads the document first so the user's real hidden categories are kept,
     * and writes only hiddenCategories and updatedAt, which the deployed rules allow.
     */
    suspend fun saveStreamQualities(
        userId: String,
        playlistId: String,
        byStreamId: Map<String, com.example.data.local.MeasuredQuality>
    ): Result<Unit> {
        val path = "users/$userId/playlists/$playlistId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid).collection("playlists").document(playlistId)
            // A transaction, so a category hidden at the same moment is not lost.
            db.runTransaction { tx ->
                val doc = tx.get(docRef)
                if (doc.exists()) {
                    val hidden = (doc.get("hiddenCategories") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val updated = PlaylistProfile.withStreamQualities(
                        hidden,
                        PlaylistProfile.newestStreamQualities(PlaylistProfile.decodeStreamQualities(hidden), byStreamId)
                    )
                    if (updated != hidden) {
                        tx.update(
                            docRef,
                            mapOf(
                                "hiddenCategories" to updated,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Waits for the server, but not for ever: with no connection Firestore keeps the write on the
     * device (the app sees it at once) and sends it later, and the wait would never end.
     */
    private suspend fun Task<Void>.awaitOrQueue() {
        withTimeoutOrNull(WRITE_WAIT_MS) { await() }
    }

    suspend fun savePlaylist(
        userId: String,
        profile: PlaylistProfile,
        existingPlaylists: List<PlaylistProfile>
    ): Result<String> {
        val docId = if (profile.id.isNotBlank()) {
            sanitizeFirestoreDocId(profile.id)
        } else {
            "pl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        val path = "users/$userId/playlists/$docId"
        return try {
            val uid = requireUserId(userId)
            val trimmedName = profile.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "שם הספק חייב להכיל בין 1 ל-80 תווים."
            }
            val collection = userDoc(uid).collection("playlists")
            val docRef = collection.document(docId)

            if (profile.id.isNotBlank()) {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to trimmedName,
                    "type" to PlaylistType.fromRaw(profile.type).name,
                    "serverUrl" to profile.serverUrl.trim().take(1000),
                    "username" to profile.username.trim().take(160),
                    "password" to profile.password.trim().take(160),
                    "epgUrl" to profile.epgUrl.trim().take(1000),
                    "active" to profile.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).awaitOrQueue()
            } else {
                docRef.set(profile.toCreateMap(uid)).awaitOrQueue()
            }

            // Only now, with the new one written, switch off the one that was active: if the write
            // fails, the provider that works stays active.
            if (profile.active) {
                existingPlaylists
                    .filter { it.id != docId && it.active }
                    .map { other ->
                        collection.document(other.id).update(
                            mapOf(
                                "active" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    .forEach { update ->
                        try {
                            update.awaitOrQueue()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Best effort: the new one is newer, so it is the one the app picks.
                        }
                    }
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setActivePlaylist(
        userId: String,
        targetPlaylistId: String,
        allPlaylists: List<PlaylistProfile>
    ): Result<Unit> {
        val path = "users/$userId/playlists/$targetPlaylistId"
        return try {
            val uid = requireUserId(userId)
            val col = userDoc(uid).collection("playlists")
            allPlaylists.forEach { playlist ->
                val shouldBeActive = playlist.id == targetPlaylistId
                if (playlist.active != shouldBeActive) {
                    col.document(playlist.id).update(
                        mapOf(
                            "active" to shouldBeActive,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markPlaylistSynced(userId: String, playlistId: String): Result<Unit> {
        val path = "users/$userId/playlists/$playlistId"
        return try {
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank())
            userDoc(uid).collection("playlists").document(playlistId).update(
                mapOf(
                    "lastSyncedAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCategoryPreferences(
        userId: String,
        playlistId: String,
        pinnedCategories: List<String>,
        hiddenCategories: List<String>
    ): Result<Unit> {
        val path = "users/$userId/playlists/$playlistId"
        return try {
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank())
            userDoc(uid).collection("playlists").document(playlistId).update(
                mapOf(
                    "pinnedCategories" to pinnedCategories.distinct().take(200),
                    "hiddenCategories" to hiddenCategories.distinct().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> {
        val path = "users/$userId/playlists/$playlistId"
        return try {
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank())
            userDoc(uid).collection("playlists").document(playlistId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(
        userId: String,
        item: FavoriteItem,
        currentlyFavoriteDocId: String?
    ): Result<Boolean> {
        val docId = currentlyFavoriteDocId
            ?: sanitizeFirestoreDocId("${item.contentType.lowercase()}_${item.playlistId}_${item.itemKey}")
        val path = "users/$userId/favorites/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid).collection("favorites").document(docId)
            if (currentlyFavoriteDocId != null) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(item.toCreateMap(uid)).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertWatchProgress(
        userId: String,
        progress: WatchProgress,
        existingHistoryDocId: String?
    ): Result<Unit> {
        val docId = existingHistoryDocId
            ?: sanitizeFirestoreDocId("${progress.contentType.lowercase()}_${progress.playlistId}_${progress.itemKey}")
        val path = "users/$userId/watchHistory/$docId"
        return try {
            val uid = requireUserId(userId)
            if (progress.streamUrl.isBlank()) return Result.success(Unit)
            val docRef = userDoc(uid).collection("watchHistory").document(docId)
            if (existingHistoryDocId != null) {
                val updateMap = mutableMapOf<String, Any>(
                    "title" to progress.title.trim().ifBlank { "Untitled" }.take(200),
                    "streamUrl" to progress.streamUrl.trim().take(1200),
                    "positionMs" to progress.positionMs.coerceAtLeast(0L),
                    "durationMs" to progress.durationMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (progress.subtitle.isNotBlank()) updateMap["subtitle"] = progress.subtitle.take(200)
                if (progress.posterUrl.isNotBlank()) updateMap["posterUrl"] = progress.posterUrl.take(1000)
                if (progress.seriesId.isNotBlank()) updateMap["seriesId"] = progress.seriesId.take(128)
                if (progress.seasonNumber > 0L) updateMap["seasonNumber"] = progress.seasonNumber
                if (progress.episodeNumber > 0L) updateMap["episodeNumber"] = progress.episodeNumber
                docRef.update(updateMap).await()
            } else {
                docRef.set(progress.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** "Send to TV": a new watch-history entry with its own id each time (see RemoteCommands). */
    suspend fun sendCastCommand(userId: String, progress: WatchProgress, docId: String): Result<Unit> {
        val path = "users/$userId/watchHistory/$docId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("watchHistory").document(docId).set(progress.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchHistoryItem(userId: String, historyId: String): Result<Unit> {
        val path = "users/$userId/watchHistory/$historyId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("watchHistory").document(historyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

package com.example.data.cloud

/**
 * Account-wide settings, so a new device gets them after sign-in. Stored inside the owner's
 * playlist documents (see PlaylistProfile.cloudHighlightlyKey): the Firestore rules of this
 * project can't be republished from the owner's console, and that field is already allowed.
 */
data class CloudAppSettings(
    val highlightlyKey: String = ""
) {
    companion object {
        const val MAX_KEY_LENGTH = 200

        fun cleanKey(raw: String): String = raw.trim().take(MAX_KEY_LENGTH)
    }
}

/** What to do when the device key and the account copy of the Highlightly key are compared. */
sealed interface HighlightlyKeySyncAction {
    /** Both sides agree: nothing to do. */
    data object None : HighlightlyKeySyncAction

    /** The account holds a different key (or a deliberate deletion): store it on this device. */
    data class ApplyToDevice(val key: String) : HighlightlyKeySyncAction

    /** The account has no key entry yet: upload this device's key (first device after the update). */
    data class UploadToAccount(val key: String) : HighlightlyKeySyncAction
}

object HighlightlyKeySync {
    /**
     * [remote] is null when the account has no key entry yet. An entry with an empty key
     * means the key was deleted on purpose on another device, so the deletion is applied here too.
     */
    fun decide(localKey: String, remote: CloudAppSettings?): HighlightlyKeySyncAction {
        val local = CloudAppSettings.cleanKey(localKey)
        if (remote == null) {
            return if (local.isNotEmpty()) HighlightlyKeySyncAction.UploadToAccount(local)
            else HighlightlyKeySyncAction.None
        }
        val remoteKey = CloudAppSettings.cleanKey(remote.highlightlyKey)
        return if (remoteKey == local) HighlightlyKeySyncAction.None
        else HighlightlyKeySyncAction.ApplyToDevice(remoteKey)
    }
}

/**
 * The account key as seen across the owner's playlists: the active playlist's entry wins, then any
 * playlist that has one. Null when no playlist carries an entry yet.
 */
fun accountHighlightlyKey(playlists: List<PlaylistProfile>): CloudAppSettings? {
    val entry = playlists.firstOrNull { it.active }?.cloudHighlightlyKey
        ?: playlists.firstNotNullOfOrNull { it.cloudHighlightlyKey }
    return entry?.let { CloudAppSettings(it) }
}

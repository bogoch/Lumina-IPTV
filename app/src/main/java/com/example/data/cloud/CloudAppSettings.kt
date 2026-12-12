package com.example.data.cloud

/**
 * Account-wide settings kept in users/{uid}/settings/app, so a new device gets them after sign-in.
 * Owner-only in firestore.rules. Holds the Highlightly key (the viewer's own free key).
 */
data class CloudAppSettings(
    val highlightlyKey: String = ""
) {
    companion object {
        const val COLLECTION = "settings"
        const val DOC_ID = "app"
        const val FIELD_HIGHLIGHTLY_KEY = "highlightlyKey"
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

    /** The account has no settings yet: upload this device's key (first device after the update). */
    data class UploadToAccount(val key: String) : HighlightlyKeySyncAction
}

object HighlightlyKeySync {
    /**
     * [remote] is null when the account has no settings document yet. A document with an empty key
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

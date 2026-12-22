package com.example.ui

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The shortcuts shown by a long press on the app's icon (res/xml/shortcuts.xml). */
enum class AppShortcut(val action: String) {
    LAST_CHANNEL("com.example.action.SHORTCUT_LAST_CHANNEL"),
    FOOTBALL("com.example.action.SHORTCUT_FOOTBALL"),
    SEARCH("com.example.action.SHORTCUT_SEARCH");

    companion object {
        /**
         * MainActivity is exported, so any app can send these: only the action is read, never the
         * extras or the data. Opened again from the recent apps list, the old intent comes back
         * and doesn't count.
         */
        fun from(intent: Intent?): AppShortcut? {
            if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            return entries.firstOrNull { it.action == intent.action }
        }
    }
}

/** From MainActivity to the shell, which runs the shortcut once and takes it off. */
object AppShortcutEvents {
    private val _pending = MutableStateFlow<AppShortcut?>(null)
    val pending: StateFlow<AppShortcut?> = _pending.asStateFlow()

    fun post(shortcut: AppShortcut) { _pending.value = shortcut }
    fun consume() { _pending.value = null }
}

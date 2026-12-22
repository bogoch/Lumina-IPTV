package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier

/**
 * Tabs that come back as they were left (rememberSaveable: category, view, filters, sort, scroll).
 * Home, Search and Settings open from the top: on TV Home puts the remote on its first button,
 * which must be on screen.
 */
private val KEPT_TABS = setOf(LuminaTab.LIVE, LuminaTab.MOVIES, LuminaTab.SERIES)

/** The box of the open tab. What a kept tab remembers belongs to one provider ([playlistId]). */
@Composable
internal fun KeptTabBox(
    tab: LuminaTab,
    playlistId: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val states = rememberSaveableStateHolder()
    Box(modifier) {
        if (tab in KEPT_TABS) {
            states.SaveableStateProvider("${tab.name}|${playlistId.orEmpty()}", content)
        } else {
            content()
        }
    }
}

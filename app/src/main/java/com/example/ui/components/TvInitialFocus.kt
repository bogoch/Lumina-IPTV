package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** Where the remote starts in a dialog. See [rememberTvInitialFocus]. */
internal class TvInitialFocus {
    /** For the item to start on. */
    val requester = FocusRequester()

    /** The user pressed something in this dialog: from here on the focus is theirs. */
    var userMoved = false

    /** For the dialog's outer box. */
    val container: Modifier = Modifier.onPreviewKeyEvent { event ->
        // A repeat is the held OK that opened the dialog, not a press in it.
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) userMoved = true
        false
    }
}

/**
 * TV: puts the remote on the item that has [TvInitialFocus.requester] when a dialog opens, and again
 * when [target] changes (what to start on arrived later), but never after the user moved.
 * [reveal] scrolls to the item first when it may be out of the visible part of a list.
 */
@Composable
internal fun rememberTvInitialFocus(target: Any?, reveal: suspend () -> Unit = {}): TvInitialFocus {
    val isTv = LocalIsTvMode.current
    val focus = remember { TvInitialFocus() }
    LaunchedEffect(isTv, target) {
        if (!isTv || focus.userMoved) return@LaunchedEffect
        withFrameNanos { }
        reveal()
        withFrameNanos { }
        if (!focus.userMoved) runCatching { focus.requester.requestFocus() }
    }
    return focus
}

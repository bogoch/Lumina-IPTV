package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The item after the one(s) of [id], or else the one before; null when nothing else is there. */
internal fun <T> neighbourId(items: List<T>, id: String, idOf: (T) -> String): String? {
    val at = items.indexOfFirst { idOf(it) == id }
    if (at < 0) return null
    for (i in at + 1 until items.size) if (idOf(items[i]) != id) return idOf(items[i])
    return if (at > 0) idOf(items[at - 1]) else null
}

/**
 * TV: the row that had the remote's focus leaves the list when its channel is hidden, and the focus
 * would jump to the top of the screen. This puts it on the neighbouring row instead.
 */
@Stable
internal class FocusAfterHide {
    private val requester = FocusRequester()
    private var targetId by mutableStateOf<String?>(null)
    internal var pending: Pair<String, String?>? = null

    /** The menu of [id] opened from [items]: remember its neighbour while it is still in the list. */
    fun <T> menuOpened(items: List<T>, id: String, idOf: (T) -> String) {
        pending = id to neighbourId(items, id, idOf)
    }

    /** For the row (or the box around it) of channel [id]. */
    fun modifierFor(id: String): Modifier =
        if (id == targetId) Modifier.focusRequester(requester) else Modifier

    /** For the button shown in place of the list when its last channel was hidden. */
    val emptyModifier: Modifier get() = modifierFor(EMPTY_LIST)

    internal suspend fun focus(id: String) {
        targetId = id
        // One frame to attach the requester, one more for a row that just scrolled in.
        withFrameNanos { }
        withFrameNanos { }
        // The row or button can also come a moment later, with the next update of the screen.
        repeat(ATTACH_FRAMES) {
            if (runCatching { requester.requestFocus() }.isSuccess) {
                targetId = null
                return
            }
            withFrameNanos { }
        }
        targetId = null
    }

    internal companion object {
        const val EMPTY_LIST = "\u0000empty"
        const val ATTACH_FRAMES = 30
    }
}

/** [items]: the list as shown now; [hiddenId]: the channel hidden last. [reveal] scrolls to a row. */
@Composable
internal fun <T> rememberFocusAfterHide(
    items: List<T>,
    hiddenId: String?,
    idOf: (T) -> String,
    reveal: suspend (Int) -> Unit = {}
): FocusAfterHide {
    val state = remember { FocusAfterHide() }
    val isTv = LocalIsTvMode.current
    LaunchedEffect(items, hiddenId) {
        val (gone, target) = state.pending ?: return@LaunchedEffect
        if (!isTv || gone != hiddenId) return@LaunchedEffect
        if (target == null) {
            if (items.isNotEmpty()) return@LaunchedEffect
            state.pending = null
            state.focus(FocusAfterHide.EMPTY_LIST)
            return@LaunchedEffect
        }
        val index = withContext(Dispatchers.Default) {
            if (items.any { idOf(it) == gone }) -1 else items.indexOfFirst { idOf(it) == target }
        }
        if (index < 0) return@LaunchedEffect // still listed: the list without it is on its way
        state.pending = null
        reveal(index)
        state.focus(target)
    }
    return state
}

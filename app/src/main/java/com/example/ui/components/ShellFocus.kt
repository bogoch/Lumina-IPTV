package com.example.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo

/**
 * TV: the item the remote was on last, so a page that opened from it can give the focus back.
 * The screens behind stay composed, so the item itself is remembered and no screen has to know
 * which of its rows (Home shows the same film in several) the page was opened from.
 */
internal class FocusReturn {
    internal var last: FocusReturnNode? = null
    private var saved: FocusReturnNode? = null

    fun save() {
        saved = last
    }

    /** False when the item is no longer on screen. */
    fun restore(): Boolean {
        val node = saved
        saved = null
        return node != null && node.isAttached && node.requestFocus()
    }

    internal fun forget(node: FocusReturnNode) {
        if (last === node) last = null
        if (saved === node) saved = null
    }
}

internal val LocalFocusReturn = staticCompositionLocalOf<FocusReturn?> { null }

/** Reports to [focusReturn] when the item gets the focus. Put it before the item's focusable. */
internal fun Modifier.remembersFocus(focusReturn: FocusReturn?): Modifier =
    if (focusReturn == null) this else this then FocusReturnElement(focusReturn)

private data class FocusReturnElement(val focusReturn: FocusReturn) : ModifierNodeElement<FocusReturnNode>() {
    override fun create() = FocusReturnNode(focusReturn)
    override fun update(node: FocusReturnNode) {
        node.focusReturn = focusReturn
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "remembersFocus"
    }
}

internal class FocusReturnNode(var focusReturn: FocusReturn) :
    Modifier.Node(), FocusEventModifierNode, FocusRequesterModifierNode {
    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused) focusReturn.last = this
    }

    override fun onDetach() = focusReturn.forget(this)
}

/**
 * For the main screens on TV. While a full-screen page (details, player) covers them they stay
 * composed, and the remote could walk around in them unseen: [covered] keeps the focus out. When
 * the page closes, the item it was opened from gets the focus back if [returnFocus] says so.
 */
@Composable
internal fun rememberShellFocus(
    isTv: Boolean,
    covered: Boolean,
    focusReturn: FocusReturn,
    returnFocus: () -> Boolean = { true }
): Modifier {
    val shell = remember { FocusRequester() }
    val latestReturnFocus by rememberUpdatedState(returnFocus)
    var wasCovered by remember { mutableStateOf(false) }
    if (covered) {
        // Runs before the page asks for the focus (that waits for a frame).
        DisposableEffect(Unit) {
            focusReturn.save()
            onDispose { }
        }
    }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
        } else if (wasCovered) {
            wasCovered = false
            if (isTv && latestReturnFocus()) {
                withFrameNanos { }
                if (!focusReturn.restore()) runCatching { shell.requestFocus() }
            }
        }
    }
    if (!isTv) return Modifier
    return Modifier
        .focusRequester(shell)
        .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
        .focusGroup()
}

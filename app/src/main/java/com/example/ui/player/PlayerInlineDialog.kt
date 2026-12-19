package com.example.ui.player

import com.example.ui.theme.EaseOutStrong
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A dialog drawn inside the player's own window, over the video.
 *
 * The player used to open its menus as separate dialog windows; on the TV box a window on
 * top of the playing video made the video flicker and go black behind it. Drawn here
 * instead: a dimmed backdrop (tap to close), Back closes, and on open the remote focus goes
 * to [initialFocus] or else to the first button inside, so the first press always works.
 *
 * Must be called from inside the player's full-screen box (it fills its parent).
 */
@Composable
internal fun PlayerInlineDialog(
    onDismiss: () -> Unit,
    maxWidth: Dp = 560.dp,
    initialFocus: FocusRequester? = null,
    content: @Composable () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val containerFocus = remember { FocusRequester() }
    // Entrance only (160ms fade + 96%→100% scale), read in the draw phase; closing stays instant.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(160, easing = EaseOutStrong)) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        val focusedTarget = initialFocus != null && runCatching { initialFocus.requestFocus() }.isSuccess
        if (!focusedTarget) {
            runCatching {
                containerFocus.requestFocus()
                // From the focused container, "next" enters its first focusable child.
                focusManager.moveFocus(FocusDirection.Next)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value }
            .background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = maxWidth)
                .graphicsLayer {
                    val sc = 0.96f + 0.04f * appear.value
                    scaleX = sc
                    scaleY = sc
                }
                // Taps inside the dialog must not reach the backdrop.
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(containerFocus)
                .focusable()
        ) {
            content()
        }
    }
}
